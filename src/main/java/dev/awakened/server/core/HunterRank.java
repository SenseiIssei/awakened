package dev.awakened.server.core;

/**
 * Hunter-Rang aus allem, was jemand geleistet hat (Ruhm): bezwungene Gates nach
 * ihrer Stufe, Level, Bosse, Monster, Quests, Titel, Schatten. Zusaetzlich
 * braucht jeder Rang ein paar Gates, die hoechstens eine Stufe darunter liegen:
 * viele leichte Gates allein bringen niemanden nach oben.
 */
public final class HunterRank {
    private HunterRank() {}

    /** Ruhm je bezwungenem Gate, F bis SSS. */
    private static final int[] GATE = {10, 18, 30, 48, 75, 115, 175, 260, 400};
    /** Ruhm, den ein Rang braucht, F bis SSS. */
    private static final int[] NEED = {0, 60, 160, 340, 640, 1100, 1800, 2900, 4500};
    /** So viele Gates (hoechstens eine Stufe unter dem Rang) braucht er. */
    private static final int[] COUNT = {0, 1, 2, 3, 3, 3, 3, 3, 3};

    private static int clears(PlayerData d, int rank) {
        String k = Rank.values()[rank].name();
        return Math.max(0, d.clears.getOrDefault(k, 0) - d.resetClears.getOrDefault(k, 0));
    }

    /** Die ersten 12 Gates einer Stufe zaehlen voll, bis 30 halb, danach noch ein Zehntel. */
    private static double worth(int rank, int n) {
        return GATE[rank] * (Math.min(n, 12) + Math.min(18, Math.max(0, n - 12)) * 0.5 + Math.max(0, n - 30) * 0.1);
    }

    public static int gates(PlayerData d) {
        double s = 0;
        for (int i = 0; i < GATE.length; i++) s += worth(i, clears(d, i));
        // Lange Expeditionen und jede neue Bauart sind ein Extra wert.
        s += Math.min(40, d.styleClears.getOrDefault("EXPEDITION", 0)) * 10 + d.styleClears.size() * 8;
        return (int) Math.round(s);
    }

    public static int level(PlayerData d) { return d.level * 4; }

    public static int bosses(PlayerData d) { return (int) (Math.min(d.bossKills, 50) * 4 + Math.max(0, d.bossKills - 50)); }

    public static int kills(PlayerData d) { return (int) Math.min(120, d.kills / 25); }

    public static int quests(PlayerData d) { return Math.min(60, d.dailiesDone) * 3 + Math.min(20, d.weekliesDone) * 10; }

    public static int other(PlayerData d) { return d.titleCount * 6 + Math.min(10, d.shadows.size()) * 4 + (d.job == null || d.job.isEmpty() ? 0 : 60); }

    /** Ruhm ohne Abzug (Gates zaehlen schon nur seit dem letzten Zuruecksetzen). */
    public static int raw(PlayerData d) { return gates(d) + level(d) + bosses(d) + kills(d) + quests(d) + other(d); }

    public static int score(PlayerData d) { return Math.max(0, raw(d) - d.resetFame); }

    /** Niederlage gegen Kagerou: alles bisher Erreichte zaehlt nicht mehr, der Rang beginnt bei E. */
    public static void reset(PlayerData d) {
        d.resetClears = new java.util.HashMap<>(d.clears);
        d.resetFame = 0;
        d.resetFame = raw(d);
        d.rankFloorE = true;
        d.god = 0;
    }

    public static int need(Rank r) { return NEED[r.ordinal()]; }

    /** So viele Gates ab dieser Stufe verlangt der Rang. */
    public static int gateNeed(Rank r) { return COUNT[r.ordinal()]; }

    public static Rank gateRank(Rank r) { return Rank.values()[Math.max(0, r.ordinal() - 1)]; }

    public static int gateHave(PlayerData d, Rank r) {
        int n = 0;
        for (int i = gateRank(r).ordinal(); i < GATE.length; i++) n += clears(d, i);
        return n;
    }

    public static Rank of(PlayerData d) {
        int s = score(d);
        Rank best = Rank.F;
        for (Rank r : Rank.values()) {
            if (s < need(r) || gateHave(d, r) < gateNeed(r)) break;
            best = r;
        }
        if (d.rankFloorE && best.ordinal() < Rank.E.ordinal()) best = Rank.E;
        return best;
    }

    /** Was das letzte Gate dieser Stufe gebracht hat. */
    public static int gain(PlayerData d, Rank r) {
        int n = clears(d, r.ordinal());
        return (int) Math.round(worth(r.ordinal(), n) - worth(r.ordinal(), Math.max(0, n - 1)));
    }
}
