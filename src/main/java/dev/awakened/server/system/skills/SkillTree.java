package dev.awakened.server.system.skills;

import dev.awakened.server.core.Store;
import net.minecraft.server.level.ServerPlayer;

/** Regeln des Baums: lernen, steigern, zuruecksetzen. */
public final class SkillTree {
    private SkillTree() {}

    /** Punkte fuer die naechste Stufe, 0 wenn voll. */
    static int nextCost(SkillData d, SkillDef s) {
        int st = d.stage(s.id);
        return st >= SkillDef.MAX_STAGE ? 0 : s.cost(st + 1) - s.cost(st);
    }

    /** Warum geht es nicht? null = geht. */
    static String blocked(ServerPlayer p, SkillDef s) {
        SkillData d = SkillData.get(p);
        int st = d.stage(s.id);
        if (st >= SkillDef.MAX_STAGE) return "Höchste Stufe erreicht";
        if (Store.get(p).level < s.level()) return "Gesperrt: ab Level " + s.level();
        if (st == 0 && d.inPath(s.path) < s.gate()) return "Gesperrt: " + s.gate() + " Punkte im Pfad " + s.path.title + " (" + d.inPath(s.path) + ")";
        int cost = nextCost(d, s);
        if (d.free(p) < cost) return "Es fehlen Punkte (" + d.free(p) + "/" + cost + ")";
        return null;
    }

    static boolean upgrade(ServerPlayer p, SkillDef s) {
        if (blocked(p, s) != null) return false;
        SkillData d = SkillData.get(p);
        int st = d.stage(s.id);
        d.stages.put(s.id, st + 1);
        // Die erste Ultimative legt sich selbst auf ihren Platz.
        if (st == 0 && s.kind == SkillDef.Kind.ULTIMATIV && SkillData.slot(p, 5).isEmpty()) SkillData.setSlot(p, 5, s.id);
        return true;
    }

    static int resetCost(ServerPlayer p) {
        SkillCfg c = SkillCfg.I;
        return Math.min(c.resetLevelsMax, c.resetLevels + SkillData.get(p).resets * c.resetLevelsStep);
    }

    /** Alles verlernen; Belegung mit verlernten Faehigkeiten leeren. Punkte gibt es vollstaendig zurueck. */
    static void reset(ServerPlayer p) {
        SkillData d = SkillData.get(p);
        d.stages.clear();
        for (int i = 1; i <= 5; i++) if (SkillBook.get(SkillData.slot(p, i)) != null) SkillData.setSlot(p, i, i == 1 ? "sprint" : "");
        Rt.of(p).reset();
        Deko.clear(p.getUUID());
    }

    /** Passt diese Faehigkeit auf den Platz? Kombos haben keinen, Ultimative nur Platz 5. */
    static boolean fits(SkillDef s, int slot) {
        if (s == null) return slot != 5;
        return switch (s.kind) {
            case KOMBO -> false;
            case ULTIMATIV -> slot == 5;
            case AKTIV -> slot != 5;
        };
    }
}
