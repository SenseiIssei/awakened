package dev.awakened.server.dungeon;

import dev.awakened.server.core.Rank;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Ein offenes Gate in der Welt (gespeichert in gates.json). */
public final class Gate {
    public enum Kind {
        NORMAL("Gate"), TIMED("Zeit-Gate"), PARKOUR("Prüfungs-Gate"), RED("Rotes Gate");
        public final String title;
        Kind(String t) { title = t; }
    }

    public long id;
    public String rank;
    public String theme;
    public String kind;
    /** Bauart (Style); bei alten Gates leer = klassisch. */
    public String style;
    public String dim;
    public double x, y, z;
    public long ticksLeft;
    public boolean personal;
    /** Hat sich beim Betreten rot gefaerbt. */
    public boolean turnedRed;
    /** Bezwungen: schliesst sich, sobald alle draussen sind. */
    public boolean cleared;
    public String opener;
    /** Tutorial-Gate: klein, sicher, nur fuer den Oeffner. */
    public boolean tutorial;
    /** Tode je Spieler in diesem Gate (bleiben ueber Neustarts und neue Laeufe). */
    public java.util.Map<String, Integer> deaths = new java.util.HashMap<>();
    /** Spieler, deren Versuch vorbei ist. */
    public java.util.Set<String> over = new java.util.HashSet<>();
    /** God-Dungeon 1 bis 5 (0 = normales Gate). */
    public int god;
    /** Heldenmodus des Sternenpfads: Fluch-Bits (0 = normal). */
    public int heroic;
    /** Pruefung: Stufe 1 bis 6 (0 = keine) und Zahl der Raeume (0 = Standard). */
    public int trial, trialRooms;

    // Laufzeit
    public transient Instance instance;
    public transient List<UUID> visuals = new ArrayList<>();
    public transient boolean closing;
    /** Hoehe am echten Gelaende ausgerichtet. */
    public transient boolean settled;

    public int maxLives() { var c = dev.awakened.server.core.Cfg.I.gates; if (style() == Style.KAGEROU) return 1;
        return Math.max(1, style() == Style.EXPEDITION ? c.expeditionLives : c.lives); }
    public int livesLeft(UUID id) { if (tutorial) return 99; return over.contains(id.toString()) ? 0 : maxLives() - deaths.getOrDefault(id.toString(), 0); }
    /** Darf dieser Spieler keinen neuen Versuch mehr beginnen? */
    public boolean locked(UUID id) { return dev.awakened.server.core.Cfg.I.gates.oneTry && livesLeft(id) <= 0; }

    /** Reicht der Gear Score dieses Spielers? */
    public boolean strong(net.minecraft.server.level.ServerPlayer p) { return dev.awakened.server.gear.GearScore.of(p) >= dev.awakened.server.gear.GearScore.need(rank()); }
    /** Kann dieser Spieler hier ueberhaupt noch hinein? */
    public boolean open(net.minecraft.server.level.ServerPlayer p) {
        return !cleared && !closing && ticksLeft > 0 && (p.isCreative() || !locked(p.getUUID()) && strong(p) && !(turnedRed && instance != null && !instance.closed));
    }

    public Rank rank() { return Rank.parse(rank, Rank.F); }
    public Theme theme() { Theme t = Theme.parse(theme); return t == null ? Theme.GOBLIN : t; }
    public Style style() { Style s = style == null ? null : Style.parse(style); return s == null ? Style.KLASSISCH : s; }
    public Kind kind() { try { return Kind.valueOf(kind); } catch (Exception e) { return Kind.NORMAL; } }

    public String label() {
        if (god > 0) return "God-Dungeon " + God.roman(god) + ": " + God.def(god).name();
        if (style() == Style.KAGEROU) return "Kampf gegen Kagerou";
        return (tutorial ? "Tutorial-Gate" : turnedRed ? "Verwandeltes Rotes Gate" : kind().title) + " [" + rank + "] " + theme().title
                + (style() == Style.KLASSISCH ? "" : ", " + style().title);
    }
}
