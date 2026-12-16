package dev.awakened.server.system.skills;

import net.minecraft.world.item.Item;

import java.util.List;

/** Eine Faehigkeit des Baums: Daten plus Ausfuehrung. */
public final class SkillDef {
    public enum Kind {
        AKTIV("Aktiv"), KOMBO("Kombo"), ULTIMATIV("Ultimativ");
        public final String title;
        Kind(String t) { title = t; }
    }

    /** false = nicht ausgeloest (kein Ziel, kein Platz): kostet nichts. */
    public interface Run { boolean cast(Cast c); }

    public static final int MAX_STAGE = 5;

    public final String id, name;
    public final SkillPath path;
    public final Kind kind;
    /** 1 bis 3 bei aktiven Faehigkeiten. */
    public final int tier;
    public final int mana, cooldown;
    public final Item icon;
    /** Bewegt den Spieler: in Dungeons begrenzt. */
    public final boolean mobility;
    /** Tastenfolge einer Kombo, sonst leer. */
    public final List<SkillKey> keys;
    public final Run run;
    public final String[] desc;

    SkillDef(String id, String name, SkillPath path, Kind kind, int tier, int mana, int cooldown, Item icon,
             boolean mobility, List<SkillKey> keys, Run run, String... desc) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.kind = kind;
        this.tier = tier;
        this.mana = mana;
        this.cooldown = cooldown;
        this.icon = icon;
        this.mobility = mobility;
        this.keys = keys;
        this.run = run;
        this.desc = desc;
    }

    /** Mindestlevel zum Lernen. */
    public int level() {
        return switch (kind) {
            case ULTIMATIV -> 40;
            case KOMBO -> 15;
            default -> tier == 1 ? 1 : tier == 2 ? 10 : 20;
        };
    }

    /** Punkte, die vorher im selben Pfad stecken muessen. */
    public int gate() {
        return switch (kind) {
            case ULTIMATIV -> 12;
            case KOMBO -> 8;
            default -> tier == 1 ? 0 : tier == 2 ? 3 : 6;
        };
    }

    public int unlockCost() { return kind == Kind.ULTIMATIV ? 3 : kind == Kind.KOMBO ? 2 : 1; }

    /** Punkte, die in dieser Stufe insgesamt stecken. */
    public int cost(int stage) { return stage <= 0 ? 0 : unlockCost() + Math.min(MAX_STAGE, stage) - 1; }

    public String keyText() {
        StringBuilder b = new StringBuilder();
        for (SkillKey k : keys) b.append(b.isEmpty() ? "" : " > ").append(k.brief);
        return b.toString();
    }
}
