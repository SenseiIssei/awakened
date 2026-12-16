package dev.awakened.server.dungeon;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Rank;
import net.minecraft.util.RandomSource;

/** Bauart eines Dungeons: bestimmt Grundriss und Spielablauf (unabhaengig vom Thema). */
public enum Style {
    KLASSISCH("Dungeon", "Räume, Wellen, Fallen und ein Boss.", Rank.F, 1.0, 0),
    KOLOSS("Koloss", "Riesige Hallen, viele Wege, mehrere Zwischenbosse.", Rank.D, 1.7, 1),
    HORDE("Kolosseum", "Welle um Welle stürmt in die Arena.", Rank.F, 1.3, 1),
    TURM("Himmelsturm", "Fast nur Springen: hinauf bis über die Wolken.", Rank.F, 1.15, 0),
    TRAUM("Traumriss", "Eine Welt ohne feste Regeln.", Rank.E, 1.35, 1),
    TEMPEL("Tempel der Gebote", "Gehorche den Gesetzen des Tempels oder fall.", Rank.D, 1.45, 1),
    LABYRINTH("Labyrinth", "Etwas jagt dich im Dunkeln.", Rank.E, 1.3, 0),
    SCHACHT("Abgrund", "Jeder Boden hält nur, bis er gesäubert ist.", Rank.F, 1.3, 0),
    EXPEDITION("Expedition", "Ein langer Weg durch ein ganzes Reich.", Rank.F, 3.2, 2),
    BELAGERUNG("Belagerung", "Haltet das Tor, Welle um Welle.", Rank.E, 1.5, 1),
    ESKORTE("Geleitzug", "Bringt den Wagen ans Ziel.", Rank.E, 1.4, 1),
    WAND("Die Wand", "Lauf, sie holt dich ein.", Rank.F, 1.25, 0),
    JAGD("Große Jagd", "Findet die Bestie, bevor sie euch findet.", Rank.D, 1.5, 1),
    ENDLOS("Endloser Turm", "Wie hoch kommst du diese Woche?", Rank.D, 1.4, 1),
    SCHLACHTZUG("Schlachtzug", "Drei Bosse, ein Trupp.", Rank.C, 3.4, 3),
    BLIND("Blindflug", "Nur was leuchtet, ist sicher.", Rank.E, 1.3, 0),
    REAKTION("Kettenreaktion", "Jeder Fehler verändert den Weg.", Rank.D, 1.4, 1),
    /** Nur per Befehl (/fa endlos): Wellen ohne Ende, bis niemand mehr steht. */
    WELLEN("Endlose Wellen", "Es hört nicht auf. Wie lange hältst du durch?", Rank.SSS, 1.6, 1),
    /** Nur per /kagerou: der letzte Kampf. */
    KAGEROU("Kagerou", "Der Kaiserdrache wartet.", Rank.SSS, 1.0, 0),
    /** Nur aus der Goetterhalle: das tote Sternenschiff mit dem Archenwaechter. */
    ARCHE("Die verlassene Arche", "Etwas ist an Bord geblieben.", Rank.SSS, 2.4, 2),
    /** Sternenpfad, zweite Station. */
    AUSSENPOSTEN("Der zerstörte Außenposten", "Der Riss hat alle genommen.", Rank.SSS, 2.6, 2),
    /** Sternenpfad, dritte Station. */
    NULLMOND("Der Nullmond", "Hier fällt nichts. Außer dir.", Rank.SSS, 2.8, 2),
    /** Sternenpfad, vierte Station. */
    ZEITBRUCH("Der Zeitbruch", "Hier vergeht nichts, wie es soll.", Rank.SSS, 3.0, 3),
    /** Nur per /pruefung: Raumkette mit Angebot nach jedem Raum. */
    PRUEFUNG("Prüfungen", "Raum um Raum, und nach jedem die Wahl.", Rank.C, 1.5, 1);

    public final String title, text;
    public final Rank min;
    /** EXP-Faktor und zusaetzliche Beutestufe. */
    public final double xp;
    public final int loot;

    Style(String title, String text, Rank min, double xp, int loot) {
        this.title = title;
        this.text = text;
        this.min = min;
        this.xp = xp;
        this.loot = loot;
    }

    public static Style parse(String s) {
        for (Style t : values()) if (t.name().equalsIgnoreCase(s)) return t;
        return null;
    }

    /** Gewichte je Gate-Art: KLASSISCH, KOLOSS, HORDE, TURM, TRAUM, TEMPEL, LABYRINTH, SCHACHT, EXPEDITION, BELAGERUNG, ESKORTE, WAND, JAGD, ENDLOS, SCHLACHTZUG, BLIND, REAKTION. */
    private static int[] weights(Gate.Kind k) {
        return switch (k) {
            case PARKOUR -> new int[]{18, 0, 0, 40, 14, 0, 0, 0, 18, 0, 0, 16, 0, 0, 0, 0, 10};
            case TIMED -> new int[]{18, 0, 16, 0, 0, 0, 4, 16, 16, 0, 14, 18, 0, 0, 0, 0, 8};
            case RED -> new int[]{4, 12, 10, 0, 0, 8, 0, 8, 26, 14, 0, 0, 14, 0, 18, 0, 0};
            default -> new int[]{6, 8, 8, 5, 7, 6, 6, 6, 22, 9, 7, 6, 8, 7, 6, 6, 7};
        };
    }

    /** Bauarten, die noch keinen Ablauf haben, kommen nicht von selbst vor. */
    private static boolean ready(Style s) { return s.ordinal() <= EXPEDITION.ordinal() || Special.READY.contains(s); }

    /** Kommt nie von selbst vor, nur per Befehl. */
    public boolean command() { return this == WELLEN || this == KAGEROU || this == ARCHE || this == AUSSENPOSTEN || this == NULLMOND || this == ZEITBRUCH || this == PRUEFUNG; }

    static Style random(Rank rank, Gate.Kind kind, RandomSource r) {
        if (!Cfg.I.gates.specialDungeons) return KLASSISCH;
        int[] w = weights(kind);
        int sum = 0;
        for (Style s : values()) if (rank.ordinal() >= s.min.ordinal() && ready(s)) sum += w[s.ordinal()];
        int x = r.nextInt(Math.max(1, sum));
        for (Style s : values()) {
            if (rank.ordinal() < s.min.ordinal() || !ready(s)) continue;
            x -= w[s.ordinal()];
            if (x < 0) return s;
        }
        return KLASSISCH;
    }
}
