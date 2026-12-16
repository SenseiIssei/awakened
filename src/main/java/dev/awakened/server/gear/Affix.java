package dev.awakened.server.gear;

import dev.awakened.server.core.Rank;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Zufallswerte. Gespeichert wird nur der Wurf (0 bis 100), der Wert kommt aus
 * Spanne und Rang. Werte mit attr = true stecken als Attribut im Item, die
 * uebrigen sammelt Loadout ein (dort gelten auch die Obergrenzen).
 */
public enum Affix {
    WUCHT("wucht", "Schaden", true, 0.03, 0.08, "WB", false, 0.60),
    PRAEZISION("praezision", "Krit-Chance", true, 0.015, 0.04, "WBA", false, 0.35),
    KRITWUCHT("kritwucht", "Krit-Schaden", true, 0.06, 0.15, "WB", false, 0.75),
    LEBENSRAUB("lebensraub", "Lebensraub", true, 0.005, 0.015, "W", false, 0.08),
    HAERTE("haerte", "weniger Schaden", true, 0.008, 0.022, "AS", false, Balance.MAX_REDUCTION),
    DORNEN("dornen", "Dornen", false, 0.5, 1.8, "AS", false, 8),
    EILE("eile", "kürzere Abklingzeit", true, 0.02, 0.05, "WBAS", false, 0.35),
    JAGD("jagd", "Schaden an Bossen", true, 0.03, 0.08, "WBA", false, 0.50),
    FERNE("ferne", "Geschoss-Schaden", true, 0.03, 0.08, "BA", false, 0.50),
    EINSICHT("einsicht", "EXP", true, 0.01, 0.03, "A", false, 0.25),
    FUND("fund", "Fundglück", true, 0.02, 0.06, "A", false, 0.60),
    LEBEN("leben", "Leben", false, 1, 3, "AS", false, 40),
    ZAEHIGKEIT("zaehigkeit", "Rüstungshärte", false, 0.4, 1.2, "AS", true, 99),
    STANDFEST("standfest", "Standfestigkeit", true, 0.03, 0.06, "AS", true, 99),
    LAUF("lauf", "Lauftempo", true, 0.01, 0.03, "A", true, 99),
    HIEBTEMPO("hiebtempo", "Angriffstempo", true, 0.03, 0.07, "W", true, 99);

    public final String id, label;
    public final boolean percent, attr;
    final double min, max, cap;
    private final String on;

    Affix(String id, String label, boolean percent, double min, double max, String on, boolean attr, double cap) {
        this.id = id;
        this.label = label;
        this.percent = percent;
        this.min = min;
        this.max = max;
        this.on = on;
        this.attr = attr;
        this.cap = cap;
    }

    public double value(int roll, Rank rank) {
        double q = Math.max(0, Math.min(100, roll)) / 100.0;
        return (min + (max - min) * q) * (0.35 + 0.65 * rank.ordinal() / 8.0);
    }

    /** Beispiel: "+5,2 % Schaden". */
    public String text(double v) {
        return "+" + num(percent ? v * 100 : v) + (percent ? " % " : " ") + label;
    }

    public boolean fits(GearType t) { return on.indexOf(t.affixGroup) >= 0; }

    public static Affix byId(String id) {
        for (Affix a : values()) if (a.id.equals(id)) return a;
        return null;
    }

    /** Neuer Wurf, hohe Seltenheiten wuerfeln etwas besser. */
    static int roll(Rarity r, RandomSource rnd) {
        int x = rnd.nextInt(101);
        if (r.atLeast(Rarity.LEGENDAER)) x = Math.max(x, rnd.nextInt(101));
        if (r.atLeast(Rarity.GOETTLICH)) x = Math.max(x, rnd.nextInt(101));
        if (r == Rarity.URZEITLICH) x = Math.max(x, 50);
        return x;
    }

    /** Auffuellen auf die Anzahl der Seltenheit, Vorhandenes bleibt erhalten. */
    static EnumMap<Affix, Integer> fill(EnumMap<Affix, Integer> have, GearType t, Rarity r, RandomSource rnd) {
        EnumMap<Affix, Integer> out = new EnumMap<>(Affix.class);
        out.putAll(have);
        List<Affix> pool = new ArrayList<>();
        for (Affix a : values()) if (a.fits(t) && !out.containsKey(a)) pool.add(a);
        while (out.size() < r.affixes() && !pool.isEmpty()) {
            Affix a = pool.remove(rnd.nextInt(pool.size()));
            out.put(a, roll(r, rnd));
        }
        return out;
    }

    /** Zahl mit hoechstens einer Nachkommastelle und Komma. */
    public static String num(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return s.replace('.', ',');
    }
}
