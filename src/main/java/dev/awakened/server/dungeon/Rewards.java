package dev.awakened.server.dungeon;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Rank;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Beute nach Rang: Schatztruhen und die persoenliche Belohnung beim Schliessen. */
public final class Rewards {
    private Rewards() {}

    private static void add(List<ItemStack> out, Item i, int min, int max, RandomSource r) {
        int n = min + (max > min ? r.nextInt(max - min + 1) : 0);
        if (n > 0) out.add(new ItemStack(i, n));
    }

    private static void book(List<ItemStack> out, int tier, RandomSource r) {
        ItemStack b = Hooks.randomBook.apply(Math.max(0, Math.min(5, tier)), r);
        if (b != null && !b.isEmpty()) out.add(b);
    }

    /** Eigene Ausruestung und Schmiedematerial. */
    private static void gear(List<ItemStack> out, Rank rank, Theme theme, double luck, RandomSource r, boolean boss) {
        try {
            for (ItemStack s : Hooks.rollGear.roll(rank, theme.name(), luck, r, boss)) if (s != null && !s.isEmpty()) out.add(s);
        } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Ausruestungs-Beute", e); }
    }

    private static void special(List<ItemStack> out, String id) {
        ItemStack s = Hooks.specialItem.apply(id);
        if (s != null && !s.isEmpty()) out.add(s);
    }

    /** Inhalt einer Schatztruhe im Dungeon. */
    public static List<ItemStack> treasure(Rank rank, Theme theme, RandomSource r) {
        List<ItemStack> out = new ArrayList<>();
        int k = rank.ordinal();
        add(out, Items.IRON_INGOT, 2, 5 + k, r);
        add(out, Items.GOLD_INGOT, 1, 3 + k, r);
        add(out, Items.EXPERIENCE_BOTTLE, 2, 4 + k * 2, r);
        if (k >= 2) add(out, Items.DIAMOND, 0, 1 + k / 2, r);
        if (k >= 4 && r.nextFloat() < 0.4f) add(out, Items.NETHERITE_SCRAP, 1, 1, r);
        if (r.nextFloat() < 0.35f + k * 0.05f) book(out, Math.min(5, k / 2 + r.nextInt(2)), r);
        if (k >= 3 && r.nextFloat() < 0.15f) special(out, "white_scroll");
        add(out, Items.GOLDEN_APPLE, 0, 1 + k / 3, r);
        gear(out, rank, theme, 1, r, false);
        return out;
    }

    /** Persoenliche Belohnung fuer jeden Teilnehmer beim Schliessen des Gates. */
    public static List<ItemStack> clear(Rank rank, Gate.Kind kind, Style style, Theme theme, RandomSource r, boolean turnedRed) {
        List<ItemStack> out = new ArrayList<>();
        int k = rank.ordinal() + (kind == Gate.Kind.RED ? 1 : 0) + (turnedRed ? 1 : 0) + style.loot;
        if (turnedRed) {
            book(out, Math.min(5, k / 2 + 1), r);
            special(out, "white_scroll");
            if (r.nextFloat() < 0.5f) out.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        }
        add(out, Items.EMERALD, 2, 4 + k * 2, r);
        add(out, Items.DIAMOND, k >= 2 ? 1 : 0, 1 + k, r);
        if (k >= 3) add(out, Items.NETHERITE_SCRAP, 0, 1 + (k - 3) / 2, r);
        if (k >= 6) add(out, Items.NETHERITE_INGOT, r.nextFloat() < 0.5f ? 1 : 0, 1 + (k - 6), r);
        if (k >= 5 && r.nextFloat() < 0.3f) out.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        if (k >= 6 && r.nextFloat() < 0.25f) out.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        if (k >= 8) out.add(new ItemStack(Items.NETHER_STAR));
        book(out, Math.min(5, k / 2), r);
        if (k >= 4) book(out, Math.min(5, k / 2 + 1), r);
        if (k >= 8) book(out, 5, r);
        if (k >= 3 && r.nextFloat() < 0.25f) special(out, "white_scroll");
        if (k >= 5 && r.nextFloat() < 0.25f) special(out, "black_scroll");
        double luck = (1 + 0.35 * style.loot) * (kind == Gate.Kind.RED ? 1.4 : 1) * (turnedRed ? 1.4 : 1);
        for (int i = 0; i < (style == Style.EXPEDITION ? 3 : style.loot > 0 ? 2 : 1); i++) gear(out, rank, theme, luck, r, true);
        if (r.nextFloat() < 0.2f) special(out, "mystery_dust");
        if (r.nextFloat() < 0.12f + (kind == Gate.Kind.RED ? 0.2f : 0)) {
            ItemStack key = Hooks.gateKey.apply(rank.next());
            if (key != null && !key.isEmpty()) out.add(key);
        }
        return out;
    }

    /** Sehr seltener Wesen-Fund (Begleiter-Modul), meist EMPTY. */
    static ItemStack pet(Rank rank, double luck, RandomSource r) {
        try {
            ItemStack egg = Hooks.rollPet.roll(rank, luck, r);
            return egg == null ? ItemStack.EMPTY : egg;
        } catch (Exception e) {
            dev.awakened.server.Awakened.LOG.error("Wesen-Fund", e);
            return ItemStack.EMPTY;
        }
    }

    /** EXP fuer das Schliessen. */
    public static long xp(Rank rank, Gate.Kind kind, int players) {
        double base = 180 * Math.pow(rank.power, 1.7);
        double kindMult = switch (kind) { case TIMED -> 1.4; case PARKOUR -> 1.25; case RED -> 2.2; default -> 1.0; };
        return Math.round(base * kindMult * (players > 1 ? 0.85 : 1.0));
    }
}
