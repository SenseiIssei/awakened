package dev.awakened.server.gear;

import dev.awakened.server.core.Rank;

/**
 * Zahlen an einer Stelle. Vergleich: Eisenschwert 6, Netheritschwert 8 (mit
 * Schaerfe V 11). Rang F liegt bei Eisen, SSS deutlich ueber Netherit.
 */
public final class Balance {
    private Balance() {}

    /** Hoechste Schadensminderung aus Ausruestung, alles zusammen. */
    public static final double MAX_REDUCTION = 0.35;
    /** Hoechster Faktor auf einen Treffer aus Werten, Sets und Passiven zusammen. */
    public static final double MAX_DAMAGE = 2.75;

    /**
     * Stand der Item-Werte. Teile mit aelterem Stand bekommen beim naechsten
     * Blick ins Inventar ihre Attribute neu (GearData.stale).
     * 1 = bis 0.3.0, 2 = neue Ruestungskurve (Dezember 2026), 3 = Goetterwerte und kompakte Beschreibung.
     */
    public static final int VERSION = 3;

    // Ruestung je vollem Set, Grundteil (Gewoehnlich, +0). Bezug Vanilla:
    // Eisen 15/0, Diamant 20/8, Netherit 20/12. Rang C liegt bei Diamant,
    // B ueber Netherit, ab S traegt vor allem das Leben (Ruestung deckelt bei 80 %).
    //                                      F    E     D    C     B    A    S     SS    SSS
    private static final double[] WEAPON = {6.0, 6.5, 7.2, 8.0, 8.8, 9.8, 11.5, 13.5, 16.0};
    private static final double[] ARROW = {1.00, 1.06, 1.13, 1.22, 1.32, 1.45, 1.62, 1.82, 2.10};
    private static final double[] ARMOR = {15, 16.5, 18, 19.5, 20, 21, 22, 23, 24};
    private static final double[] TOUGH = {0, 2, 4, 6, 8, 10, 12, 14, 16};
    private static final double[] HEALTH = {0, 1.2, 2.4, 3.2, 6.5, 8.2, 9.2, 14.5, 24};

    /** Anteil eines Ruestungsteils: Helm, Brust, Beine, Schuhe. */
    private static final double[] PART = {0.15, 0.40, 0.30, 0.15};

    /** Vanilla deckelt Haerte bei 20, also 5 je Teil. */
    private static final double TOUGH_PIECE_MAX = 5;

    static double share(int part) { return PART[part]; }

    /** Werte eines vollen Grund-Sets, fuer die Gear-Score-Leiter. */
    static double setArmor(Rank r) { return ARMOR[r.ordinal()]; }

    static double setTough(Rank r) { return TOUGH[r.ordinal()]; }

    static double setHealth(Rank r) { return HEALTH[r.ordinal()]; }

    public static double scale(Rarity r, int plus) { return r.mult * (1 + 0.03 * plus); }

    /** Grundschaden eines Schwerts dieses Rangs, Mass fuer alle Faehigkeiten. */
    public static double weapon(Rank r) { return WEAPON[r.ordinal()]; }

    /** Faktor auf Pfeilschaden. */
    public static double arrow(GearItem g) {
        return ARROW[g.rank().ordinal()] * (1 + (scale(g.rarity(), g.plus()) - 1) * 0.8) * g.def().god;
    }

    /** Ruestungspunkte wachsen kaum mit der Seltenheit, Vanilla deckelt sie ohnehin. */
    static double armor(GearItem g, int part) { return armor(g.rank(), g.plus(), part); }

    static double armor(Rank r, int plus, int part) {
        return round(ARMOR[r.ordinal()] * PART[part] * (1 + 0.005 * plus));
    }

    static double tough(GearItem g) { return tough(g.rank(), g.rarity(), g.plus()); }

    /** Haerte je Teil (alle Teile gleich viel). */
    static double tough(Rank r, Rarity q, int plus) {
        return round(Math.min(TOUGH_PIECE_MAX, TOUGH[r.ordinal()] * 0.25 * Math.min(1.35, scale(q, plus))));
    }

    static double health(GearItem g, int part) { return round(health(g.rank(), g.rarity(), g.plus(), part) * g.def().god); }

    static double health(Rank r, Rarity q, int plus, int part) {
        return round(HEALTH[r.ordinal()] * PART[part] * scale(q, plus));
    }

    /** Rueckstossfestigkeit je Ruestungsteil ab Rang A. */
    static double knock(GearItem g) {
        int k = g.rank().ordinal() - Rank.A.ordinal();
        return k < 0 ? 0 : round(0.05 + 0.015 * k);
    }

    static double attack(GearItem g) {
        return round(weapon(g.rank()) * g.def().type.damage * scale(g.rarity(), g.plus()) * g.def().god);
    }

    static double round(double v) { return Math.round(v * 100) / 100.0; }
}
