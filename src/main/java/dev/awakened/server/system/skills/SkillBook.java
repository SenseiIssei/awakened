package dev.awakened.server.system.skills;

import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Verzeichnis aller Faehigkeiten des Baums. */
public final class SkillBook {
    private SkillBook() {}

    public static final Map<String, SkillDef> ALL = new LinkedHashMap<>();

    static {
        PathKlinge.register();
        PathSchatten.register();
        PathSturm.register();
        PathFrost.register();
        PathBlut.register();
        PathWaechter.register();
    }

    public static SkillDef get(String id) { return id == null ? null : ALL.get(id); }

    public static List<SkillDef> of(SkillPath path) {
        List<SkillDef> out = new ArrayList<>();
        for (SkillDef s : ALL.values()) if (s.path == path) out.add(s);
        return out;
    }

    private static void add(SkillDef s) {
        if (ALL.put(s.id, s) != null) throw new IllegalStateException("Doppelte Faehigkeit " + s.id);
    }

    static void aktiv(SkillPath p, int tier, String id, String name, Item icon, int mana, int cd, SkillDef.Run run, String... desc) {
        add(new SkillDef(id, name, p, SkillDef.Kind.AKTIV, tier, mana, cd, icon, false, List.of(), run, desc));
    }

    /** Aktiv und bewegt den Spieler. */
    static void schub(SkillPath p, int tier, String id, String name, Item icon, int mana, int cd, SkillDef.Run run, String... desc) {
        add(new SkillDef(id, name, p, SkillDef.Kind.AKTIV, tier, mana, cd, icon, true, List.of(), run, desc));
    }

    static void kombo(SkillPath p, String id, String name, Item icon, int mana, int cd, boolean mobility, List<SkillKey> keys, SkillDef.Run run, String... desc) {
        add(new SkillDef(id, name, p, SkillDef.Kind.KOMBO, 3, mana, cd, icon, mobility, keys, run, desc));
    }

    static void ultimativ(SkillPath p, String id, String name, Item icon, int mana, int cd, SkillDef.Run run, String... desc) {
        add(new SkillDef(id, name, p, SkillDef.Kind.ULTIMATIV, 3, mana, cd, icon, false, List.of(), run, desc));
    }
}
