package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Drag and Drop im eigenen Inventar: Buch oder Schriftrolle auf dem Cursor,
 * Klick auf ein Item im Spielerinventar. Aufgerufen vom Mixin auf
 * AbstractContainerMenu.clicked; true bricht den normalen Klick ab.
 */
public final class Apply {
    private Apply() {}

    public static boolean click(AbstractContainerMenu menu, int slotIndex, int button, ContainerInput input, Player player) {
        if (!(player instanceof ServerPlayer p)) return false;
        if (input != ContainerInput.PICKUP || (button != 0 && button != 1)) return false;
        if (!Cfg.I.enchants.enabled || !EnchantConfig.I.dragAndDrop) return false;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return false;
        try {
            Slot slot = menu.getSlot(slotIndex);
            if (slot.container != p.getInventory() || !slot.mayPickup(p)) return false;
            ItemStack cursor = menu.getCarried();
            ItemStack target = slot.getItem();
            if (cursor.isEmpty() || target.isEmpty()) return false;

            EData.Book book = EData.book(cursor);
            if (book != null) return applyBook(menu, slot, p, cursor, target, book);
            return switch (EData.special(cursor)) {
                case EData.WHITE -> white(menu, slot, p, cursor, target);
                case EData.BLACK -> black(menu, slot, p, cursor, target);
                case EData.MYSTERY_DUST -> dust(menu, slot, p, cursor, target);
                case EData.TRANSMOG -> transmog(menu, slot, p, cursor, target);
                case EData.ORB -> orb(menu, slot, p, cursor, target);
                default -> false;
            };
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung anwenden", e);
            return false;
        }
    }

    // ---------------------------------------------------------------- Buch

    private static boolean applyBook(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target, EData.Book b) {
        if (EData.book(target) != null || !EData.special(target).isEmpty()) return false;
        if (!b.e().kind.matches(target)) {
            // Nur melden, wenn das Ziel ueberhaupt verzauberbar ist, sonst normal tauschen.
            if (Kind.any(target)) {
                fail(p, "Passt nicht. " + b.e().title + " ist für: " + b.e().kind.label + ".");
                return true;
            }
            return false;
        }
        if (target.getCount() != 1) return false;
        if (!b.e().enabled()) {
            fail(p, "Diese Verzauberung ist abgeschaltet.");
            return true;
        }

        EnumMap<Ench, Integer> m = EData.read(target);
        int have = m.getOrDefault(b.e(), 0);
        int newLvl = b.lvl();
        if (have >= b.lvl()) {
            if (have == b.lvl() && have < b.e().max) newLvl = have + 1;
            else {
                fail(p, "Das Item hat schon " + b.e().title + " " + Msg.roman(have) + ".");
                return true;
            }
        }
        int cap = EData.slots(target);
        if (have == 0 && m.size() >= cap) {
            fail(p, "Höchstens " + cap + " Verzauberungen auf diesem Item." + (cap < EData.ORB_MAX ? " Ein Lore-Orb gibt mehr Platz." : ""));
            return true;
        }

        consume(menu, cursor);
        RandomSource r = p.getRandom();
        Component name = b.e().tier.text(b.e().title + " " + Msg.roman(newLvl));
        if (r.nextInt(100) < b.success()) {
            ItemStack out = target.copy();
            m.put(b.e(), newLvl);
            EData.write(out, m);
            slot.set(out);
            success(p, Component.empty().append(name).append(Msg.t(" hinzugefügt.", ChatFormatting.GREEN)));
            dev.awakened.server.core.Hooks.act(p, "enchant");
        } else if (r.nextInt(100) < b.destroy() && !dev.awakened.server.gear.GearData.is(target)) {
            if (EData.hasWhiteScroll(target)) {
                ItemStack out = target.copy();
                EData.setFlag(out, EData.WS, false);
                slot.set(out);
                broke(p, Msg.t("Geschützt", ChatFormatting.WHITE, ChatFormatting.BOLD),
                        Msg.t("Die White Scroll hat dein Item gerettet.", ChatFormatting.GRAY));
            } else {
                slot.set(ItemStack.EMPTY);
                broke(p, Msg.t("Zerstört", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        Msg.t("Das Buch hat dein Item zerstört.", ChatFormatting.RED));
                Msg.sound(p, SoundEvents.ITEM_BREAK.value(), 1f, 0.8f);
            }
        } else {
            broke(p, Msg.t("Fehlschlag", ChatFormatting.RED, ChatFormatting.BOLD),
                    Msg.t("Das Buch ist verbrannt, dein Item ist heil.", ChatFormatting.GRAY));
        }
        slot.setChanged();
        return true;
    }

    // ---------------------------------------------------------------- Schriftrollen

    private static boolean white(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target) {
        if (!Kind.any(target) || target.getCount() != 1) return false;
        if (EData.hasWhiteScroll(target)) {
            fail(p, "Das Item ist schon geschützt.");
            return true;
        }
        consume(menu, cursor);
        ItemStack out = target.copy();
        EData.setFlag(out, EData.WS, true);
        slot.set(out);
        slot.setChanged();
        success(p, Msg.t("Item geschützt.", ChatFormatting.WHITE));
        return true;
    }

    private static boolean black(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target) {
        EnumMap<Ench, Integer> m = EData.read(target);
        if (m.isEmpty()) {
            if (Kind.any(target)) { fail(p, "Das Item hat keine eigenen Verzauberungen."); return true; }
            return false;
        }
        List<Map.Entry<Ench, Integer>> l = new ArrayList<>(m.entrySet());
        Map.Entry<Ench, Integer> pick = l.get(p.getRandom().nextInt(l.size()));
        m.remove(pick.getKey());
        ItemStack out = target.copy();
        EData.write(out, m);
        slot.set(out);
        slot.setChanged();

        EnchantConfig c = EnchantConfig.I;
        ItemStack book = EData.book(pick.getKey(), pick.getValue(), EData.range(p.getRandom(), c.blackScrollMin, c.blackScrollMax), 0);
        consume(menu, cursor);
        if (menu.getCarried().isEmpty()) menu.setCarried(book);
        else give(p, book);
        success(p, Component.empty().append(Msg.t("Herausgezogen: ", ChatFormatting.GRAY))
                .append(pick.getKey().tier.text(pick.getKey().title + " " + Msg.roman(pick.getValue()))));
        return true;
    }

    private static boolean dust(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target) {
        EData.Book b = EData.book(target);
        if (b == null) return false;
        if (b.success() >= 100) {
            fail(p, "Das Buch hat schon 100 % Erfolgschance.");
            return true;
        }
        int add = Math.max(1, ItemB.tag(cursor).getIntOr(EData.DUST, 1));
        int ns = Math.min(100, b.success() + add);
        consume(menu, cursor);
        ItemStack out = EData.book(b.e(), b.lvl(), ns, b.destroy());
        out.setCount(1);
        slot.set(out);
        slot.setChanged();
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.4f);
        Msg.sys(p, Component.empty().append(Msg.t("Erfolgschance jetzt ", ChatFormatting.WHITE)).append(Msg.t(ns + " %", ChatFormatting.GREEN)));
        return true;
    }

    private static boolean transmog(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target) {
        EnumMap<Ench, Integer> m = EData.read(target);
        if (m.isEmpty()) {
            if (Kind.any(target)) { fail(p, "Das Item hat keine eigenen Verzauberungen."); return true; }
            return false;
        }
        if (ItemB.tag(target).getBooleanOr(EData.TM, false)) {
            fail(p, "Das Item ist schon sortiert.");
            return true;
        }
        consume(menu, cursor);
        ItemStack out = target.copy();
        EData.setFlag(out, EData.TM, true);
        slot.set(out);
        slot.setChanged();
        success(p, Msg.t("Verzauberungen sortiert.", ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    /** Lore-Orb: Grenze auf n heben, nur Stufe fuer Stufe (9 -> 10 -> 11 -> 12). */
    private static boolean orb(AbstractContainerMenu menu, Slot slot, ServerPlayer p, ItemStack cursor, ItemStack target) {
        if (!Kind.any(target) || target.getCount() != 1 || EData.book(target) != null || !EData.special(target).isEmpty()) return false;
        int n = ItemB.tag(cursor).getIntOr(EData.ORB_N, 0), now = EData.slots(target);
        if (n <= now) { fail(p, "Das Item hat schon " + now + " Plätze."); return true; }
        if (n > now + 1) { fail(p, "Erst den Orb für " + (now + 1) + " Plätze anwenden."); return true; }
        consume(menu, cursor);
        ItemStack out = target.copy();
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, out, t -> t.putInt(EData.SLOTS, n));
        EData.refresh(out);
        slot.set(out);
        slot.setChanged();
        success(p, Msg.t("Lore-Plätze jetzt " + n + ".", ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    // ---------------------------------------------------------------- Helfer

    private static void consume(AbstractContainerMenu menu, ItemStack cursor) {
        ItemStack c = cursor.copy();
        c.shrink(1);
        menu.setCarried(c.isEmpty() ? ItemStack.EMPTY : c);
    }

    public static void give(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false, Prediction.SERVER_ONLY);
    }

    private static void success(ServerPlayer p, Component msg) {
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.6f);
        Msg.privateSound(p, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1.2f);
        p.level().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 40, 0.5, 0.7, 0.5, 0.6);
        p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.4, 0.5, 0.4, 0.1);
        Msg.title(p, Msg.t("Erfolg", ChatFormatting.GREEN, ChatFormatting.BOLD), msg, 4, 30, 10);
        Msg.sys(p, msg);
    }

    private static void broke(ServerPlayer p, Component title, Component sub) {
        Msg.privateSound(p, SoundEvents.ANVIL_DESTROY, 0.7f, 1.2f);
        Msg.privateSound(p, SoundEvents.FIRE_EXTINGUISH, 0.8f, 1f);
        p.level().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.4, 0.5, 0.4, 0.02);
        Msg.title(p, title, sub, 4, 30, 10);
        Msg.sys(p, sub);
    }

    private static void fail(ServerPlayer p, String s) {
        Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.8f, 1f);
        Msg.sys(p, Msg.t(s, ChatFormatting.RED));
    }
}
