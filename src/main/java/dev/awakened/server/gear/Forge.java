package dev.awakened.server.gear;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Schmiede: Verstaerken, Aufwerten, Umschmieden, Zerlegen. Gearbeitet wird am
 * Item im Inventar; ueber Fach und Kennung wird bei jedem Klick geprueft, dass
 * es noch dasselbe ist.
 */
public final class Forge {
    private Forge() {}

    public static final int MAX_PLUS = 10;
    /** Erfolgschance in Prozent fuer die Stufen 7, 8, 9 und 10. */
    private static final int[] CHANCE = {80, 65, 50, 35};

    /** Kosten: Material (null = beliebige Reichs-Splitter) und Level. */
    private record Cost(Map<Mat, Integer> mats, int shards, Mat shard, int levels) {
        boolean paid(ServerPlayer p) {
            if (p.isCreative()) return true;
            if (p.experienceLevel < levels) return false;
            for (var e : mats.entrySet()) if (Mat.count(p, e.getKey()) < e.getValue()) return false;
            return Mat.count(p, shard) >= shards;
        }

        void take(ServerPlayer p) {
            if (p.isCreative()) return;
            p.giveExperienceLevels(-levels);
            for (var e : mats.entrySet()) Mat.take(p, e.getKey(), e.getValue());
            Mat.take(p, shard, shards);
        }

        void lore(ItemB b, ServerPlayer p) {
            b.blank().lore("Kosten:", ChatFormatting.GRAY);
            if (shards > 0) b.lore(Mat.amount(shard, Mat.count(p, shard), shards));
            for (var e : mats.entrySet()) b.lore(Mat.amount(e.getKey(), Mat.count(p, e.getKey()), e.getValue()));
            boolean ok = p.experienceLevel >= levels;
            b.lore(Component.empty().append(Msg.t(ok ? " ✔ " : " ✘ ", ok ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .append(Msg.t("Level ", ChatFormatting.GREEN)).append(Msg.t(p.experienceLevel + "/" + levels, ok ? ChatFormatting.GRAY : ChatFormatting.RED)));
        }
    }

    private static Cost cost(GearItem g, int shards, int levels, Object... mats) {
        Map<Mat, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < mats.length; i += 2) if ((int) mats[i + 1] > 0) m.put((Mat) mats[i], (int) mats[i + 1]);
        return new Cost(m, shards, g.def().realm == null ? null : g.def().realm.shard, levels);
    }

    private static Cost plusCost(GearItem g) {
        int to = g.plus() + 1;
        return cost(g, 1 + to, 2 + to, Mat.SCHMIEDESTAUB, 2 + 3 * to, Mat.TITANENSTAHL, Math.max(0, to - 4),
                Mat.SEELENKERN, Math.max(0, to - 7), Mat.MYTHISCHE_ESSENZ, to == 10 ? 1 : 0);
    }

    private static Cost rarityCost(GearItem g) {
        return switch (g.rarity()) {
            case GEWOEHNLICH -> cost(g, 4, 3, Mat.SCHMIEDESTAUB, 6);
            case UNGEWOEHNLICH -> cost(g, 8, 6, Mat.SCHMIEDESTAUB, 12);
            case SELTEN -> cost(g, 18, 12, Mat.SCHMIEDESTAUB, 20, Mat.TITANENSTAHL, 4);
            case EPISCH -> cost(g, 40, 25, Mat.SCHMIEDESTAUB, 40, Mat.TITANENSTAHL, 10, Mat.SEELENKERN, 4);
            case LEGENDAER -> cost(g, 80, 40, Mat.SCHMIEDESTAUB, 64, Mat.TITANENSTAHL, 20, Mat.SEELENKERN, 12, Mat.MYTHISCHE_ESSENZ, 3);
            case MYTHISCH -> cost(g, 120, 60, Mat.SCHMIEDESTAUB, 96, Mat.TITANENSTAHL, 32, Mat.SEELENKERN, 24, Mat.MYTHISCHE_ESSENZ, 8, Mat.GOETTERFUNKE, 1);
            default -> cost(g, 160, 90, Mat.SCHMIEDESTAUB, 128, Mat.TITANENSTAHL, 48, Mat.SEELENKERN, 40, Mat.MYTHISCHE_ESSENZ, 16, Mat.URKERN, 1);
        };
    }

    /** Warum sich die Seltenheit nicht heben laesst, null = moeglich. */
    private static String noUpgrade(GearItem g) {
        if (g.def().unique()) return "Unikate behalten ihre Seltenheit.";
        if (g.rarity() == Rarity.URZEITLICH) return "Höchste Seltenheit erreicht.";
        if (g.rarity() == Rarity.GOETTLICH && g.rank().ordinal() < Rank.SS.ordinal()) return "Urzeitlich nur mit Rang SS oder SSS.";
        return null;
    }

    private static Cost rerollCost(GearItem g) {
        return cost(g, 2 + g.rarity().ordinal(), 3 + g.rarity().ordinal(), Mat.WANDELSTEIN, 1, Mat.SCHMIEDESTAUB, 4 + 3 * g.rarity().ordinal());
    }

    /** Erfolgschance der naechsten Stufe in Prozent. */
    static int chance(int plus) { return plus + 1 < 7 ? 100 : CHANCE[Math.min(3, plus + 1 - 7)]; }

    // ---------------------------------------------------------------- Uebersicht

    private static ItemStack pane(DyeColor c) { return ItemB.of(Items.STAINED_GLASS_PANE.pick(c)).name(Component.literal(" ")).build(); }

    private static void back(Gui g, int slot, java.util.function.Consumer<ServerPlayer> go) {
        g.set(slot, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.YELLOW).build(), c -> Tasks.later(1, () -> { if (!c.player().hasDisconnected()) go.accept(c.player()); }));
    }

    public static void open(ServerPlayer p) {
        Gui g = new Gui(6, Msg.t("Schmiede", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        for (int i = 0; i < 9; i++) g.set(i, pane(DyeColor.GRAY));
        for (int i = 45; i < 54; i++) g.set(i, pane(DyeColor.GRAY));
        g.set(4, ItemB.of(Items.ANVIL).name("Schmiede", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Wähle ein Teil aus deinem Inventar.").blank()
                .lore("Verstärken bis +10, Seltenheit heben,", ChatFormatting.GRAY)
                .lore("Werte neu würfeln oder zerlegen.", ChatFormatting.GRAY)
                .lore("Ein Teil geht dabei nie kaputt.", ChatFormatting.GREEN).build());
        ItemB bag = ItemB.of(Items.CHEST).name("Dein Material", ChatFormatting.YELLOW, ChatFormatting.BOLD);
        boolean has = false;
        for (Mat m : Mat.values()) {
            int n = Mat.count(p, m);
            if (n == 0) continue;
            has = true;
            bag.lore(Component.empty().append(Msg.t(n + "x ", ChatFormatting.WHITE)).append(m.label()));
        }
        if (!has) bag.lore("Noch nichts. Zerlege Beute oder besiege Bosse.");
        g.set(47, bag.build());
        int slot = 9;
        Inventory inv = p.getInventory();
        // Getragenes zuerst, dann das Inventar.
        for (int k = 0; k < 41 && slot < 45; k++) {
            int i = k < 5 ? 40 - k : k - 5;
            ItemStack s = inv.getItem(i);
            GearItem it = s.isEmpty() ? null : GearData.read(s);
            if (it == null) continue;
            ItemStack icon = ItemB.of(s).lore(s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()).blank()
                    .lore(i >= 36 ? "Getragen. Klick zum Schmieden" : "Klick zum Schmieden", ChatFormatting.YELLOW).build();
            g.set(slot++, icon, c -> Tasks.later(1, () -> { if (!c.player().hasDisconnected()) detail(c.player(), i, it.uid(), false); }));
        }
        if (slot == 9) g.set(22, ItemB.of(Items.BARRIER).name("Keine Ausrüstung gefunden", ChatFormatting.RED)
                .lore("Besondere Teile findest du in Gates.").build());
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.set(51, ItemB.of(Items.BOOK).name("Sammlung", ChatFormatting.AQUA).lore("Alle Sets, Waffen und Relikte").build(),
                c -> Tasks.later(1, () -> { if (!c.player().hasDisconnected()) GearMenu.open(c.player()); }));
        g.open(p);
    }

    /** Das gemeinte Teil oder null, wenn es inzwischen woanders liegt. */
    private static GearItem same(ServerPlayer p, int slot, long uid) {
        GearItem g = GearData.read(p.getInventory().getItem(slot));
        return g != null && g.uid() == uid ? g : null;
    }

    // ---------------------------------------------------------------- Ein Teil

    private static void detail(ServerPlayer p, int slot, long uid, boolean seal) {
        GearItem it = same(p, slot, uid);
        if (it == null) { open(p); return; }
        ItemStack stack = p.getInventory().getItem(slot);
        Gui g = new Gui(5, Msg.t("Schmiede: " + it.def().name, ChatFormatting.DARK_RED));
        g.set(13, ItemB.of(stack).lore(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()).build());

        // Verstaerken
        if (it.plus() >= MAX_PLUS) {
            g.set(28, ItemB.of(Items.ANVIL).name("Verstärken", ChatFormatting.GOLD, ChatFormatting.BOLD).lore("Höchste Stufe erreicht.", ChatFormatting.GREEN).build());
        } else {
            int ch = chance(it.plus());
            ItemB b = ItemB.of(Items.ANVIL).name("Verstärken auf +" + (it.plus() + 1), ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .lore(Component.empty().append(Msg.t("Erfolgschance: ", ChatFormatting.GRAY)).append(Msg.t(ch + " %", ch >= 80 ? ChatFormatting.GREEN : ch >= 50 ? ChatFormatting.YELLOW : ChatFormatting.RED)));
            if (ch < 100) {
                b.lore("Misslingt es, sinkt die Stufe um 1.", ChatFormatting.GRAY);
                if (seal) b.lore("Ein Glutsiegel hält die Stufe.", ChatFormatting.GOLD);
            }
            Cost c = plusCost(it);
            c.lore(b, p);
            b.blank().lore("Klick zum Verstärken", ChatFormatting.YELLOW);
            g.set(28, b.build(), k -> plus(k.player(), slot, uid, seal));
            if (ch < 100) {
                int n = Mat.count(p, Mat.GLUTSIEGEL);
                g.set(37, ItemB.of(Mat.GLUTSIEGEL.stack(1)).lore(seal ? "Wird eingesetzt" : "Wird nicht eingesetzt", seal ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                        .lore("Vorrat: " + n, n > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)
                        .lore("Klick zum Umschalten", ChatFormatting.YELLOW).build(),
                        k -> again(k.player(), slot, uid, !seal && Mat.count(k.player(), Mat.GLUTSIEGEL) > 0));
            }
        }

        // Aufwerten
        if (noUpgrade(it) != null) {
            g.set(30, ItemB.of(Items.NETHER_STAR).name("Aufwerten", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD).lore(noUpgrade(it), ChatFormatting.GOLD).build());
        } else {
            ItemB b = ItemB.of(Items.NETHER_STAR).name(Component.empty().append(Msg.t("Aufwerten: ", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)).append(it.rarity().next().text(it.rarity().next().title)))
                    .lore(it.rarity().next().affixes() > it.rarity().affixes() && !it.def().type.relic() ? "Höhere Seltenheit, ein Wert mehr." : "Höhere Seltenheit, stärkere Wirkung.")
                    .lore("Gelingt immer.", ChatFormatting.GREEN);
            rarityCost(it).lore(b, p);
            b.blank().lore("Klick zum Aufwerten", ChatFormatting.YELLOW);
            g.set(30, b.build(), k -> upgrade(k.player(), slot, uid, seal));
        }

        // Umschmieden
        if (it.def().type.relic()) {
            g.set(32, ItemB.of(Items.EMERALD).name("Umschmieden", ChatFormatting.GREEN, ChatFormatting.BOLD).lore("Relikte haben keine Zufallswerte.").build());
        } else {
            ItemB b = ItemB.of(Items.EMERALD).name("Umschmieden", ChatFormatting.GREEN, ChatFormatting.BOLD)
                    .lore("Würfelt alle Zufallswerte neu.").lore("Stufe und Verzauberungen bleiben.", ChatFormatting.GRAY);
            rerollCost(it).lore(b, p);
            b.blank().lore("Klick zum Umschmieden", ChatFormatting.YELLOW);
            g.set(32, b.build(), k -> reroll(k.player(), slot, uid, seal));
        }

        // Zerlegen
        ItemB b = ItemB.of(Items.GRINDSTONE).name("Zerlegen", ChatFormatting.RED, ChatFormatting.BOLD)
                .lore("Macht aus dem Teil Material.").lore("Verzauberungen gehen verloren.", ChatFormatting.DARK_RED).blank().lore("Du bekommst:", ChatFormatting.GRAY);
        for (var e : salvage(it).entrySet()) b.lore(Component.empty().append(Msg.t(" " + e.getValue() + "x ", ChatFormatting.WHITE)).append(e.getKey().label()));
        if (slot >= 36) b.blank().lore("Erst ablegen.", ChatFormatting.RED);
        else b.blank().lore("Klick zum Zerlegen", ChatFormatting.YELLOW);
        g.set(34, b.build(), k -> { if (slot < 36) Tasks.later(1, () -> confirm(k.player(), slot, uid)); });

        back(g, 40, Forge::open);
        g.fillDefault();
        g.open(p);
    }

    private static void again(ServerPlayer p, int slot, long uid, boolean seal) {
        Tasks.later(1, () -> { if (!p.hasDisconnected()) detail(p, slot, uid, seal); });
    }

    private static boolean pay(ServerPlayer p, Cost c) {
        if (!c.paid(p)) {
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.8f, 1f);
            Msg.actionbar(p, Msg.t("Dir fehlt Material oder Erfahrung.", ChatFormatting.RED));
            return false;
        }
        c.take(p);
        return true;
    }

    private static void plus(ServerPlayer p, int slot, long uid, boolean seal) {
        GearItem g = same(p, slot, uid);
        if (g == null || g.plus() >= MAX_PLUS) { open(p); return; }
        int ch = chance(g.plus());
        boolean useSeal = seal && ch < 100 && Mat.count(p, Mat.GLUTSIEGEL) > 0;
        if (!pay(p, plusCost(g))) return;
        ItemStack s = p.getInventory().getItem(slot);
        if (p.getRandom().nextInt(100) < ch) {
            int to = g.plus() + 1;
            GearData.write(s, g.with(g.rarity(), to, g.affixes()));
            good(p, "+" + to + " gelungen", to >= 7);
            GearPlayer.get(p).count("plus");
            dev.awakened.server.core.Hooks.act(p, "forge_plus");
            if (to == MAX_PLUS) Msg.broadcast(p.level().getServer(), Msg.sys("").append(Msg.t(p.getGameProfile().name(), ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Msg.t(" hat ", ChatFormatting.GRAY)).append(s.getDisplayName()).append(Msg.t(" vollendet.", ChatFormatting.GRAY)));
        } else if (useSeal) {
            if (!p.isCreative()) Mat.take(p, Mat.GLUTSIEGEL, 1);
            bad(p, "Misslungen, das Glutsiegel hält die Stufe");
        } else {
            GearData.write(s, g.with(g.rarity(), Math.max(0, g.plus() - 1), g.affixes()));
            bad(p, "Misslungen, Stufe sinkt auf +" + Math.max(0, g.plus() - 1));
        }
        p.getInventory().setChanged();
        again(p, slot, uid, seal && Mat.count(p, Mat.GLUTSIEGEL) > 0);
    }

    private static void upgrade(ServerPlayer p, int slot, long uid, boolean seal) {
        GearItem g = same(p, slot, uid);
        if (g == null || noUpgrade(g) != null) { open(p); return; }
        if (!pay(p, rarityCost(g))) return;
        Rarity q = g.rarity().next();
        GearItem n = g.with(q, g.plus(), Affix.fill(g.affixes(), g.def().type, q, p.getRandom()));
        ItemStack s = p.getInventory().getItem(slot);
        GearData.write(s, n);
        p.getInventory().setChanged();
        good(p, g.def().name + " ist jetzt " + q.title, true);
        GearPlayer.get(p).count("upgrade");
        again(p, slot, uid, seal);
    }

    private static void reroll(ServerPlayer p, int slot, long uid, boolean seal) {
        GearItem g = same(p, slot, uid);
        if (g == null) { open(p); return; }
        if (!pay(p, rerollCost(g))) return;
        GearItem n = g.with(g.rarity(), g.plus(), Affix.fill(new EnumMap<>(Affix.class), g.def().type, g.rarity(), p.getRandom()));
        GearData.write(p.getInventory().getItem(slot), n);
        p.getInventory().setChanged();
        good(p, "Neue Werte", false);
        GearPlayer.get(p).count("reroll");
        again(p, slot, uid, seal);
    }

    // ---------------------------------------------------------------- Zerlegen

    static Map<Mat, Integer> salvage(GearItem g) {
        Map<Mat, Integer> m = new LinkedHashMap<>();
        int q = g.rarity().ordinal();
        m.put(Mat.SCHMIEDESTAUB, new int[]{1, 2, 4, 8, 14, 22, 34, 50}[q] + 2 * g.plus());
        int shard = new int[]{0, 1, 2, 5, 9, 16, 26, 40}[q];
        if (g.def().realm != null && shard > 0) m.put(g.def().realm.shard, shard);
        int titan = new int[]{0, 0, 0, 1, 3, 6, 10, 16}[q] + Math.max(0, g.plus() - 6);
        if (titan > 0) m.put(Mat.TITANENSTAHL, titan);
        int soul = new int[]{0, 0, 0, 0, 1, 3, 6, 10}[q];
        if (soul > 0) m.put(Mat.SEELENKERN, soul);
        int ess = new int[]{0, 0, 0, 0, 0, 1, 3, 6}[q];
        if (ess > 0) m.put(Mat.MYTHISCHE_ESSENZ, ess);
        return m;
    }

    private static void confirm(ServerPlayer p, int slot, long uid) {
        GearItem it = same(p, slot, uid);
        if (it == null || p.hasDisconnected()) return;
        Gui g = new Gui(3, Msg.t("Wirklich zerlegen?", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        ItemStack s = p.getInventory().getItem(slot);
        g.set(13, ItemB.of(s).lore(s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()).build());
        g.set(11, ItemB.of(Items.DYE.pick(DyeColor.LIME)).name("Ja, zerlegen", ChatFormatting.GREEN, ChatFormatting.BOLD).lore("Das Teil ist dann weg.", ChatFormatting.RED).build(), c -> {
            ServerPlayer q = c.player();
            GearItem now = same(q, slot, uid);
            if (now == null || slot >= 36) { open(q); return; }
            q.getInventory().setItem(slot, ItemStack.EMPTY);
            for (var e : salvage(now).entrySet()) Mat.give(q, e.getKey(), e.getValue());
            Msg.privateSound(q, SoundEvents.GRINDSTONE_USE, 1f, 0.9f);
            Msg.sys(q, Msg.t("Zerlegt: ", ChatFormatting.GRAY).append(now.rarity().text(now.def().name)));
            GearPlayer.get(q).count("salvage");
            Tasks.later(1, () -> { if (!q.hasDisconnected()) open(q); });
        });
        g.set(15, ItemB.of(Items.DYE.pick(DyeColor.RED)).name("Nein, behalten", ChatFormatting.RED, ChatFormatting.BOLD).build(), c -> again(c.player(), slot, uid, false));
        g.fillDefault();
        g.open(p);
    }

    // ---------------------------------------------------------------- Meldungen

    private static void good(ServerPlayer p, String s, boolean big) {
        Msg.actionbar(p, Msg.t(s, ChatFormatting.GREEN, ChatFormatting.BOLD));
        Msg.privateSound(p, SoundEvents.SMITHING_TABLE_USE, 1f, 1f);
        Msg.privateSound(p, big ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ANVIL_USE, 0.7f, 1.5f);
        p.level().sendParticles(big ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1.2, p.getZ(), 25, 0.5, 0.6, 0.5, 0.2);
    }

    private static void bad(ServerPlayer p, String s) {
        Msg.actionbar(p, Msg.t(s, ChatFormatting.RED, ChatFormatting.BOLD));
        Msg.privateSound(p, SoundEvents.ANVIL_LAND, 0.7f, 0.6f);
        p.level().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.4, 0.5, 0.4, 0.02);
    }

    /** Fuer Tests und Befehle: alle Materialien aufzaehlen. */
    static List<Mat> all() { return List.of(Mat.values()); }
}
