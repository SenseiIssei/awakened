package dev.awakened.server.gear;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.enchants.EData;
import dev.awakened.server.enchants.Ench;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.Map;

/**
 * Gear Score: wie stark ein Teil wirklich ist, gemessen an der Rang-Leiter.
 *
 * Jedes Teil wird auf eine Kennzahl gebracht, eigene Ausruestung und Vanilla
 * mit derselben Rechnung:
 * <ul>
 *   <li>Ruestung: effektives Leben (Ruestung, Haerte, Leben, weniger Schaden),
 *       hochgerechnet auf ein volles Set, gegen einen Bezugstreffer.</li>
 *   <li>Waffen, Relikte, Schilde: Schaden je Schlag auf ein Schwert umgerechnet.</li>
 * </ul>
 * Die Leiter sind die Grundteile jedes Rangs (Gewoehnlich, +0, ohne
 * Zufallswerte): ein solches Teil von Rang F hat 120, von Rang E 220 und so
 * weiter bis SSS mit 920. Dazwischen wird logarithmisch geteilt, weil jeder
 * Rang um einen Faktor staerker ist, nicht um einen festen Betrag. Netherit
 * landet so dort, wo es von den Werten her hingehoert (etwa Rang C), und eine
 * Seltenheit oder +10 zaehlt genau so viel, wie sie wirklich bringt.
 *
 * Verzauberungen geben feste Punkte (hoechstens {@link #ENCH_CAP} je Teil):
 * Eigene Teile und Vanilla lassen sich gleich verzaubern, der Score soll vor
 * allem den Stand der Ausruestung zeigen.
 */
public final class GearScore {
    private GearScore() {}

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Helm, Brust, Beine, Schuhe, Waffe, Relikt oder Schild. */
    private static final double[] WEIGHT = {1, 1, 1, 1, 1.5, 0.5};
    /** Bezugstreffer fuer die Ruestungsrechnung (nach Gate-Faktor, mittlere Raenge). */
    private static final double HIT = 12;
    /** Grundteil eines Rangs sitzt bei 100 * (Rang + 1) + BASE. */
    private static final int BASE = 20;
    /** Punkte fuer Zufallswerte ohne eigene Kennzahl (Lauftempo, Dornen ...), je Wert bei 100 %. */
    private static final int FLAT_AFFIX = 8;
    private static final int ENCH_CAP = 60, MAX = 999;

    /** Die sechs Plaetze eines Spielers: Helm, Brust, Beine, Schuhe, Waffe, Relikt oder Schild. */
    public record Sheet(int[] slots, int total) {}

    // ---------------------------------------------------------------- Leitern

    private static double[] armorLadder, weaponLadder;

    /** Kennzahl des Grundteils je Rang, aus denselben Zahlen wie die Items (Balance). */
    private static double[] armorLadder() {
        if (armorLadder == null) {
            double[] l = new double[Rank.values().length];
            for (Rank r : Rank.values()) l[r.ordinal()] = ehp(Balance.setArmor(r), Balance.setTough(r), Balance.setHealth(r), 0);
            armorLadder = l;
        }
        return armorLadder;
    }

    private static double[] weaponLadder() {
        if (weaponLadder == null) {
            double[] l = new double[Rank.values().length];
            for (Rank r : Rank.values()) l[r.ordinal()] = Balance.weapon(r);
            weaponLadder = l;
        }
        return weaponLadder;
    }

    /** Kennzahl auf die Leiter legen: Grundteil von Rang r = 100 * (r + 1) + BASE. */
    static int place(double[] ladder, double x) {
        if (x <= 0) return 0;
        double lx = Math.log(x);
        int n = ladder.length;
        double l0 = Math.log(ladder[0]);
        if (lx <= l0) {
            // Unter F: linear bis 0 bei der Haelfte der F-Kennzahl.
            double f = (x - ladder[0] / 2) / (ladder[0] / 2);
            return (int) Math.round(Math.max(0, (100 + BASE) * f));
        }
        for (int i = 0; i < n - 1; i++) {
            double a = Math.log(ladder[i]), b = Math.log(ladder[i + 1]);
            if (lx <= b) return (int) Math.round(100 * (i + 1) + BASE + 100 * (lx - a) / (b - a));
        }
        double a = Math.log(ladder[n - 2]), b = Math.log(ladder[n - 1]);
        return (int) Math.min(MAX, Math.round(100 * n + BASE + 100 * (lx - b) / (b - a)));
    }

    /** Effektives Leben eines vollen Sets im Verhaeltnis zu 20 Leben ohne Ruestung. */
    static double ehp(double armor, double tough, double health, double reduction) {
        double a = Math.min(30, armor), t = Math.min(20, tough);
        double red = Math.min(20, Math.max(a * 0.2, a - HIT / (2 + t / 4))) / 25;
        double dr = Math.min(Balance.MAX_REDUCTION, reduction);
        return (20 + health) / 20 / ((1 - red) * (1 - dr));
    }

    // ---------------------------------------------------------------- Teile

    /** Gear Score eines eigenen Teils ohne Verzauberungen. */
    public static int of(GearItem g) {
        GearType t = g.def().type;
        int flat = flatAffixes(g);
        if (t.armor()) {
            int part = t.ordinal() - GearType.HELM.ordinal();
            double share = Balance.share(part);
            // Hochrechnen auf ein volles Set: Grundwerte nach Anteil, Zufallswerte je Teil mal vier.
            double armor = Balance.armor(g, part) / share;
            double tough = Balance.tough(g) * 4 + g.affix(Affix.ZAEHIGKEIT) * 4;
            double health = Balance.health(g, part) / share + g.affix(Affix.LEBEN) * 4;
            double dr = g.affix(Affix.HAERTE) * 4;
            return Math.min(MAX, place(armorLadder(), ehp(armor, tough, health, dr)) + flat);
        }
        // Waffen, Boegen, Schilde, Relikte: Guete wie ein Schwert, Schadenswerte als Faktor.
        double hit = g.power();
        if (t.weapon() && t != GearType.SCHILD) {
            hit *= 1 + g.affix(Affix.WUCHT);
            hit *= 1 + g.affix(Affix.PRAEZISION) * (0.5 + g.affix(Affix.KRITWUCHT));
        }
        return Math.min(MAX, place(weaponLadder(), hit) + flat);
    }

    /** Zufallswerte, die in keiner Kennzahl stecken, geben ein paar feste Punkte. */
    private static int flatAffixes(GearItem g) {
        double n = 0;
        for (Map.Entry<Affix, Integer> e : g.affixes().entrySet()) {
            Affix a = e.getKey();
            boolean counted = switch (a) {
                case ZAEHIGKEIT, LEBEN, HAERTE -> g.def().type.armor();
                case WUCHT, PRAEZISION, KRITWUCHT -> g.def().type.weapon() && g.def().type != GearType.SCHILD;
                default -> false;
            };
            if (!counted) n += Math.max(0, Math.min(100, e.getValue())) / 100.0;
        }
        return (int) Math.round(n * FLAT_AFFIX);
    }

    /** Gear Score eines beliebigen Stapels samt Verzauberungen, 0 wenn er keinen hat. */
    public static int of(ItemStack s, EquipmentSlot slot) {
        if (s == null || s.isEmpty()) return 0;
        GearItem g = GearData.read(s);
        int base = g != null ? of(g) : vanilla(s, slot);
        return base == 0 ? 0 : Math.min(MAX, base + enchants(s, slot));
    }

    /** Vanilla nach denselben Leitern: Eisen ~F, Diamant ~C, Netherit knapp darueber. */
    private static int vanilla(ItemStack s, EquipmentSlot slot) {
        if (slot == EquipmentSlot.OFFHAND) return s.is(Items.SHIELD) ? place(weaponLadder(), 6) : 0;
        ItemAttributeModifiers m = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        double armor = 0, tough = 0, dmg = 0, speed = 4;
        for (ItemAttributeModifiers.Entry e : m.modifiers()) {
            if (!e.slot().test(slot)) continue;
            if (e.attribute().equals(Attributes.ARMOR)) armor += e.modifier().amount();
            else if (e.attribute().equals(Attributes.ARMOR_TOUGHNESS)) tough += e.modifier().amount();
            else if (e.attribute().equals(Attributes.ATTACK_DAMAGE)) dmg += e.modifier().amount();
            else if (e.attribute().equals(Attributes.ATTACK_SPEED)) speed += e.modifier().amount();
        }
        if (slot == EquipmentSlot.MAINHAND) {
            double hit;
            if (s.is(Items.BOW)) hit = 6;
            else if (s.is(Items.CROSSBOW)) hit = 6.5;
            else if (s.is(Items.MACE)) hit = 8;
            else {
                if (dmg <= 0) return 0;
                // Langsame Waffen treffen haerter: auf Schwerttempo (1,6) umrechnen.
                hit = (dmg + 1) * Math.sqrt(Math.max(0.3, speed) / 1.6);
                if (s.has(DataComponents.KINETIC_WEAPON) || s.has(DataComponents.PIERCING_WEAPON)) hit = Math.max(hit, 5);
            }
            return hit < 3 ? 0 : place(weaponLadder(), hit);
        }
        int part = switch (slot) { case HEAD -> 0; case CHEST -> 1; case LEGS -> 2; case FEET -> 3; default -> -1; };
        if (part < 0 || armor <= 0) return 0;
        return place(armorLadder(), ehp(armor / Balance.share(part), tough * 4, 0, 0));
    }

    /** Feste Punkte je Stufe; Haltbarkeit, Reparatur, Glueck und Werkzeug zaehlen nicht. */
    private static int enchants(ItemStack s, EquipmentSlot slot) {
        int n = 0;
        ItemEnchantments v = s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var e : v.entrySet()) n += points(e.getKey()) * e.getIntValue();
        for (Map.Entry<Ench, Integer> e : EData.read(s).entrySet()) n += 3 * e.getValue() + e.getKey().tier.ordinal();
        return Math.min(ENCH_CAP, n);
    }

    private static int points(Holder<Enchantment> h) {
        if (is(h, Enchantments.PROTECTION)) return 8;
        if (is(h, Enchantments.SHARPNESS) || is(h, Enchantments.POWER)) return 10;
        if (is(h, Enchantments.FIRE_ASPECT) || is(h, Enchantments.FLAME) || is(h, Enchantments.IMPALING)
                || is(h, Enchantments.DENSITY) || is(h, Enchantments.BREACH)) return 6;
        if (is(h, Enchantments.MULTISHOT) || is(h, Enchantments.PIERCING)) return 5;
        if (is(h, Enchantments.SMITE) || is(h, Enchantments.BANE_OF_ARTHROPODS)) return 4;
        if (is(h, Enchantments.FIRE_PROTECTION) || is(h, Enchantments.BLAST_PROTECTION) || is(h, Enchantments.PROJECTILE_PROTECTION)
                || is(h, Enchantments.THORNS) || is(h, Enchantments.SWEEPING_EDGE) || is(h, Enchantments.QUICK_CHARGE)) return 3;
        if (is(h, Enchantments.FEATHER_FALLING)) return 2;
        return 0;
    }

    private static boolean is(Holder<Enchantment> h, ResourceKey<Enchantment> k) { return h.is(k); }

    // ---------------------------------------------------------------- Spieler

    public static Sheet sheet(ServerPlayer p) {
        int[] v = new int[6];
        // In Gates zaehlt die Ruestkammer, sonst das normale Inventar.
        ItemStack[] k = Armory.view(p);
        for (int i = 0; i < 4; i++) v[i] = of(k == null ? p.getItemBySlot(ARMOR[i]) : k[39 - i], ARMOR[i]);
        for (int i = 0; i < 9; i++) {
            ItemStack s = k == null ? p.getInventory().getItem(i) : k[i];
            GearItem g = GearData.read(s);
            if (g != null && (g.def().type.armor() || g.def().type.relic() || g.def().type == GearType.SCHILD)) continue;
            v[4] = Math.max(v[4], of(s, EquipmentSlot.MAINHAND));
        }
        ItemStack hand = k == null ? p.getOffhandItem() : k[Armory.OFF];
        if (k == null) {
            Loadout lo = Loadout.of(p);
            for (GearItem r : lo.relics()) v[5] = Math.max(v[5], of(r));
            if (lo.off() != null) v[5] = Math.max(v[5], of(lo.off()));
        } else for (int i = 9; i <= Armory.OFF; i = i == 35 ? Armory.OFF : i + 1) {
            GearItem g = GearData.read(k[i]);
            if (g != null && (g.def().type.relic() || i == Armory.OFF && g.def().type == GearType.SCHILD)) v[5] = Math.max(v[5], of(g));
        }
        if (v[5] == 0 && hand.is(Items.SHIELD)) v[5] = of(hand, EquipmentSlot.OFFHAND);
        double sum = 0, w = 0;
        for (int i = 0; i < 6; i++) { sum += v[i] * WEIGHT[i]; w += WEIGHT[i]; }
        return new Sheet(v, (int) Math.round(sum / w));
    }

    public static int of(ServerPlayer p) { return sheet(p).total(); }

    /** Platz mit dem niedrigsten Wert (fuer Beute, die passt). */
    static int weakest(ServerPlayer p) {
        int[] v = sheet(p).slots();
        int best = 0;
        for (int i = 1; i < 6; i++) if (v[i] < v[best]) best = i;
        return best;
    }

    /** Auf welchen der sechs Plaetze gehoert dieses Teil? */
    static int slot(GearType t) {
        if (t.armor()) return t.ordinal() - GearType.HELM.ordinal();
        return t.relic() || t == GearType.SCHILD ? 5 : 4;
    }

    // ---------------------------------------------------------------- Gates

    public static int need(Rank r) {
        int[] n = Cfg.I.gates.scoreNeed;
        return !Cfg.I.gates.scoreGate || n == null || n.length <= r.ordinal() ? 0 : n[r.ordinal()];
    }

    /**
     * Bestes Ruestungsteil, das ein Gate dieses Rangs hergibt: Urzeitlich, +0,
     * alle Schutzwerte voll gewuerfelt (Anzeige "Beute bis"). Waffen koennen
     * darueber liegen, weil die Seltenheit dort staerker wirkt.
     */
    public static int cap(Rank r) {
        Rarity q = Rarity.URZEITLICH;
        double armor = Balance.setArmor(r);
        double tough = Balance.tough(r, q, 0) * 4 + Affix.ZAEHIGKEIT.value(100, r) * 4;
        double health = Balance.setHealth(r) * q.mult + Affix.LEBEN.value(100, r) * 4;
        int flat = (q.affixes() - 3) * FLAT_AFFIX;
        return Math.min(MAX, place(armorLadder(), ehp(armor, tough, health, Affix.HAERTE.value(100, r) * 4)) + flat);
    }

    /** Grundteil des Rangs. */
    public static int min(Rank r) { return PER_RANK * (r.ordinal() + 1); }

    private static final int PER_RANK = 100;

    // ---------------------------------------------------------------- Anzeige

    /** Farbe nach Hunderter. */
    public static int color(int score) {
        int[] c = {0x9A9A9A, 0xE8E8E8, 0x6FD66A, 0x4FD0D6, 0x5AA9FF, 0xB866FF, 0xFFAA2B, 0xFF5A4B, 0xFF3BB0, 0xFFF3B0};
        return c[Math.max(0, Math.min(c.length - 1, score / 100))];
    }

    public static MutableComponent text(int score) { return Component.literal(String.valueOf(score)).withStyle(st -> st.withColor(color(score)).withBold(true)); }

    static MutableComponent line(GearItem g) {
        return Component.empty().append(Msg.t("Gear Score ", ChatFormatting.GRAY)).append(text(of(g)))
                .append(g.plus() >= Forge.MAX_PLUS ? Msg.t(" (Höchstwert)", ChatFormatting.GOLD) : Component.empty());
    }

    /** Beim Aufheben: wie viel besser als das Getragene? */
    static void compare(ServerPlayer p, GearItem g) {
        int s = slot(g.def().type), have = sheet(p).slots()[s], now = of(g), d = now - have;
        if (d <= 0) return;
        Msg.actionbar(p, Component.empty().append(Msg.t("▲ +" + d + " ", ChatFormatting.GREEN, ChatFormatting.BOLD)).append(g.rarity().text(g.def().name)).append(Msg.t("  Gear Score ", ChatFormatting.GRAY)).append(text(now)));
    }
}
