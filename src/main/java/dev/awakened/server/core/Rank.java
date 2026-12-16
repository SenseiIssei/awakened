package dev.awakened.server.core;

/**
 * Rangstufen fuer Hunter, Gates und Dungeons. `power` ist der grobe
 * Staerke-Faktor fuer Mobs (Leben und Schaden), `level` das empfohlene Level.
 */
public enum Rank {
    F(1.0, 1), E(1.35, 5), D(1.8, 10), C(2.5, 18), B(3.4, 27), A(4.6, 38), S(6.5, 50), SS(9.0, 65), SSS(13.0, 80);

    public final double power;
    public final int level;

    Rank(double power, int level) {
        this.power = power;
        this.level = level;
    }

    public Rank next() {
        return this == SSS ? SSS : values()[ordinal() + 1];
    }

    public static Rank parse(String s, Rank fallback) {
        try { return valueOf(s.toUpperCase()); } catch (Exception e) { return fallback; }
    }

    /** Stufe, die zu einem Level passt (Staerke von Gegnern); der Hunter-Rang steht in HunterRank. */
    public static Rank forLevel(int level) {
        Rank best = F;
        for (Rank r : values()) if (level >= r.level) best = r;
        return best;
    }
}
