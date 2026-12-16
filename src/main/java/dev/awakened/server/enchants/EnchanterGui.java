package dev.awakened.server.enchants;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Verzauberer, Tinkerer, Erklaerung und Verzeichnis als Truhen-Menues. */
public final class EnchanterGui {
    private EnchanterGui() {}

    private static final Item[] TIER_ICON = {
            Items.BOOK, Items.ENCHANTED_BOOK, Items.ENCHANTED_BOOK, Items.ENCHANTED_BOOK, Items.ENCHANTED_BOOK, Items.ENCHANTED_BOOK
    };

    /** So viele Namen einer Stufe stehen im Laden-Tooltip, der Rest im Verzeichnis. */
    private static final int SHOWN = 10;

    public static void open(ServerPlayer p) {
        if (!Cfg.I.enchants.enabled || !Cfg.I.enchants.enchanterEnabled) {
            Msg.sys(p, "Der Verzauberer ist gerade geschlossen.");
            return;
        }
        Gui g = new Gui(5, Msg.t("Verzauberer", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        g.set(4, ItemB.of(Items.ENCHANTING_TABLE)
                .name("Verzauberer", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Kaufe zufällige Bücher gegen Erfahrungslevel.")
                .lore("Ziehe sie im Inventar auf ein Item.")
                .blank()
                .lore(Component.empty().append(Msg.t("Deine Level: ", ChatFormatting.GRAY)).append(Msg.t(String.valueOf(p.experienceLevel), ChatFormatting.GREEN)))
                .build());

        Tier[] tiers = Tier.values();
        for (int i = 0; i < tiers.length; i++) {
            Tier t = tiers[i];
            int cost = EnchantConfig.at(EnchantConfig.I.enchanterCost, i, 5 + 8 * i);
            ItemB b = ItemB.of(TIER_ICON[i]).name(t.text(t.label + "-Buch"))
                    .lore("Ein zufälliges Buch der Stufe " + t.label + ".")
                    .lore("Level und Chancen sind zufällig.")
                    .blank();
            List<Ench> of = Ench.of(t);
            for (int k = 0; k < Math.min(SHOWN, of.size()); k++) b.lore(Msg.t(" " + of.get(k).title, t.color));
            if (of.size() > SHOWN) b.lore(" ... und " + (of.size() - SHOWN) + " weitere", ChatFormatting.DARK_GRAY);
            b.blank().lore(Component.empty().append(Msg.t("Preis: ", ChatFormatting.GRAY)).append(Msg.t(cost + " Level", ChatFormatting.GREEN)))
                    .lore("Klick zum Kaufen", ChatFormatting.YELLOW);
            if (i > 0) b.glow();
            g.set(10 + i, b.build(), c -> buyBook(c.player(), t, cost));
        }
        g.set(16, ItemB.of(Items.ANVIL)
                .name("Tinkerer", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Tausche Bücher gegen Erfahrung.")
                .blank().lore("Klick zum Öffnen", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> tinkerer(c.player())));

        shopSlot(g, 20, EData.WHITE, EnchantConfig.I.whiteScrollCost);
        shopSlot(g, 21, EData.BLACK, EnchantConfig.I.blackScrollCost);
        shopSlot(g, 22, EData.MYSTERY_DUST, EnchantConfig.I.dustCost);
        shopSlot(g, 23, EData.TRANSMOG, EnchantConfig.I.transmogCost);
        shopSlot(g, 28, "orb10", EnchantConfig.I.orb10Cost);
        shopSlot(g, 29, "orb11", EnchantConfig.I.orb11Cost);
        shopSlot(g, 30, "orb12", EnchantConfig.I.orb12Cost);

        g.set(24, ItemB.of(Items.WRITABLE_BOOK)
                .name("Erklärung", ChatFormatting.AQUA, ChatFormatting.BOLD)
                .lore("So funktionieren Bücher und Rollen.")
                .blank().lore("Klick zum Öffnen", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> help(c.player())));
        g.set(31, ItemB.of(Items.BOOKSHELF)
                .name("Alle Verzauberungen", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore(Ench.values().length + " Verzauberungen in 6 Stufen.")
                .blank().lore("Klick zum Öffnen", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> list(c.player(), 0)));
        g.set(40, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }

    private static void shopSlot(Gui g, int slot, String id, int cost) {
        if (cost <= 0) return;
        ItemStack icon = EData.special(id, net.minecraft.util.RandomSource.create());
        if (id.equals(EData.MYSTERY_DUST)) {
            icon = ItemB.of(Items.GLOWSTONE_DUST).name("Mystery Dust", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                    .lore(Component.empty().append(Msg.t("Erfolgschance +", ChatFormatting.GRAY))
                            .append(Msg.t(EnchantConfig.I.dustMin + " bis " + EnchantConfig.I.dustMax + " %", ChatFormatting.GREEN)))
                    .glow().build();
        }
        ItemStack shown = ItemB.of(icon)
                .lore(icon.getOrDefault(net.minecraft.core.component.DataComponents.LORE, net.minecraft.world.item.component.ItemLore.EMPTY).lines())
                .blank()
                .lore(Component.empty().append(Msg.t("Preis: ", ChatFormatting.GRAY)).append(Msg.t(cost + " Level", ChatFormatting.GREEN)))
                .lore("Klick zum Kaufen", ChatFormatting.YELLOW).build();
        g.set(slot, shown, c -> {
            ServerPlayer p = c.player();
            if (!pay(p, cost)) return;
            Apply.give(p, EData.special(id, p.getRandom()));
            Msg.privateSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1f);
        });
    }

    private static boolean pay(ServerPlayer p, int cost) {
        if (p.isCreative()) return true;
        if (p.experienceLevel < cost) {
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.8f, 1f);
            Msg.actionbar(p, Msg.t("Dir fehlen " + (cost - p.experienceLevel) + " Level.", ChatFormatting.RED));
            return false;
        }
        p.giveExperienceLevels(-cost);
        return true;
    }

    private static void buyBook(ServerPlayer p, Tier t, int cost) {
        if (Ench.of(t).isEmpty() || !pay(p, cost)) return;
        ItemStack book = EData.randomBook(t, p.getRandom());
        Component name = book.getHoverName(); // give() leert den Stapel
        Apply.give(p, book);
        Msg.privateSound(p, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1f + t.ordinal() * 0.1f);
        Msg.sys(p, Component.empty().append(Msg.t("Du erhältst ", ChatFormatting.WHITE)).append(name));
        if (t == Tier.HEROIC) Msg.title(p, t.text("Heroic"), name, 4, 30, 10);
    }

    // ---------------------------------------------------------------- Tinkerer

    private static void tinkerer(ServerPlayer p) {
        Gui g = new Gui(3, Msg.t("Tinkerer", ChatFormatting.GOLD, ChatFormatting.BOLD));
        ItemB info = ItemB.of(Items.EXPERIENCE_BOTTLE).name("Tinkerer", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Gibt dir für Bücher Erfahrungslevel.").blank();
        for (Tier t : Tier.values()) {
            info.lore(Component.empty().append(t.text(t.label)).append(Msg.t(": " + EnchantConfig.at(EnchantConfig.I.tinkererReturn, t.ordinal(), 1) + " Level", ChatFormatting.GRAY)));
        }
        g.set(13, info.build());
        g.set(11, ItemB.of(Items.ENCHANTED_BOOK).name("Buch in der Hand", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore("Tauscht das Buch in deiner Haupthand.")
                .blank().lore("Klick zum Tauschen", ChatFormatting.YELLOW).build(), c -> {
            ServerPlayer pl = c.player();
            ItemStack hand = pl.getMainHandItem();
            EData.Book b = EData.book(hand);
            if (b == null) {
                Msg.actionbar(pl, Msg.t("Du hältst kein Buch.", ChatFormatting.RED));
                return;
            }
            int lv = EnchantConfig.at(EnchantConfig.I.tinkererReturn, b.e().tier.ordinal(), 1) * hand.getCount();
            pl.getInventory().setItem(pl.getInventory().getSelectedSlot(), ItemStack.EMPTY);
            reward(pl, lv, 1);
        });
        g.set(15, ItemB.of(Items.CHEST).name("Alle Bücher", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore("Tauscht alle Bücher im Inventar.")
                .blank().lore("Klick zum Tauschen", ChatFormatting.YELLOW).build(), c -> {
            ServerPlayer pl = c.player();
            int lv = 0, n = 0;
            for (int i = 0; i < pl.getInventory().getContainerSize(); i++) {
                ItemStack s = pl.getInventory().getItem(i);
                EData.Book b = EData.book(s);
                if (b == null) continue;
                lv += EnchantConfig.at(EnchantConfig.I.tinkererReturn, b.e().tier.ordinal(), 1) * s.getCount();
                n += s.getCount();
                pl.getInventory().setItem(i, ItemStack.EMPTY);
            }
            if (n == 0) {
                Msg.actionbar(pl, Msg.t("Keine Bücher im Inventar.", ChatFormatting.RED));
                return;
            }
            reward(pl, lv, n);
        });
        g.set(22, back(), c -> Tasks.later(1, () -> open(c.player())));
        g.fillDefault();
        g.open(p);
    }

    private static void reward(ServerPlayer p, int levels, int books) {
        p.giveExperienceLevels(levels);
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.2f);
        Msg.sys(p, Component.empty().append(Msg.t(books + (books == 1 ? " Buch" : " Bücher") + " getauscht: ", ChatFormatting.WHITE))
                .append(Msg.t("+" + levels + " Level", ChatFormatting.GREEN)));
    }

    // ---------------------------------------------------------------- Erklaerung

    private static void help(ServerPlayer p) {
        Gui g = new Gui(3, Msg.t("Erklärung", ChatFormatting.AQUA, ChatFormatting.BOLD));
        g.set(10, ItemB.of(Items.ENCHANTED_BOOK).name("Bücher", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore("Nimm ein Buch auf den Cursor und")
                .lore("klicke im Inventar auf ein Item.")
                .blank()
                .lore("Erfolg: die Verzauberung kommt dazu.", ChatFormatting.GREEN)
                .lore("Fehlschlag: das Buch ist weg.", ChatFormatting.RED)
                .lore("Zerstörung: auch das Item ist weg.", ChatFormatting.DARK_RED)
                .blank()
                .lore("Gleiche Stufe noch einmal: Level +1.")
                .lore("Höhere Stufe ersetzt die niedrigere.")
                .lore("Höchstens " + EnchantConfig.I.maxEnchantsPerItem + " Verzauberungen pro Item.")
                .build());
        g.set(11, ItemB.of(Items.NETHER_STAR).name("Stufen", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore(Tier.SIMPLE.text("Simple")).lore(Tier.UNIQUE.text("Unique")).lore(Tier.ELITE.text("Elite"))
                .lore(Tier.ULTIMATE.text("Ultimate")).lore(Tier.LEGENDARY.text("Legendary")).lore(Tier.HEROIC.text("Heroic"))
                .blank().lore("Höhere Stufen sind stärker und teurer.").build());
        g.set(12, ItemB.of(EData.special(EData.WHITE, p.getRandom())).build());
        g.set(13, ItemB.of(EData.special(EData.BLACK, p.getRandom())).build());
        g.set(14, ItemB.of(Items.GLOWSTONE_DUST).name("Mystery Dust", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore("Auf ein Buch ziehen: die Erfolgschance")
                .lore("steigt um den Wert des Staubs.").glow().build());
        g.set(15, ItemB.of(EData.special(EData.TRANSMOG, p.getRandom())).build());
        g.set(16, ItemB.of(Items.ANVIL).name("Tinkerer", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Bücher, die du nicht brauchst,")
                .lore("gibt es als Erfahrung zurück.").build());
        g.set(22, back(), c -> Tasks.later(1, () -> open(c.player())));
        g.fillDefault();
        g.open(p);
    }

    // ---------------------------------------------------------------- Verzeichnis

    private static void list(ServerPlayer p, int page) {
        Ench[] all = Ench.values();
        int per = 45, pages = (all.length + per - 1) / per;
        int pg = Math.max(0, Math.min(pages - 1, page));
        Gui g = new Gui(6, Msg.t("Verzauberungen " + (pg + 1) + "/" + pages, ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        for (int i = 0; i < per && pg * per + i < all.length; i++) {
            Ench e = all[pg * per + i];
            ItemB b = ItemB.of(e.tier == Tier.SIMPLE ? Items.BOOK : Items.ENCHANTED_BOOK)
                    .name(e.tier.text(e.title))
                    .lore(e.tier.text(e.tier.label));
            for (String line : EData.wrap(e.desc, 34)) b.lore(line, ChatFormatting.GRAY);
            b.blank()
                    .lore(Component.empty().append(Msg.t("Für: ", ChatFormatting.GRAY)).append(Msg.t(e.kind.label, ChatFormatting.WHITE)))
                    .lore(Component.empty().append(Msg.t("Höchste Stufe: ", ChatFormatting.GRAY)).append(Msg.t(Msg.roman(e.max), ChatFormatting.WHITE)));
            if (!e.enabled()) b.lore("Abgeschaltet", ChatFormatting.RED);
            g.set(i, b.build());
        }
        if (pg > 0) g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> list(c.player(), pg - 1)));
        g.set(49, back(), c -> Tasks.later(1, () -> open(c.player())));
        if (pg < pages - 1) g.set(53, ItemB.of(Items.ARROW).name("Weiter", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> list(c.player(), pg + 1)));
        g.fill(ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.PURPLE)).name(Component.literal(" ")).build());
        g.open(p);
    }

    private static ItemStack back() {
        return ItemB.of(Items.OAK_DOOR).name("Zurück", ChatFormatting.YELLOW).build();
    }
}
