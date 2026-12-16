package dev.awakened.server.system.skills;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import dev.awakened.server.system.SysData;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Gelernte Faehigkeiten, Belegung und Punkte: world/awakened/faehigkeiten/<uuid>.json.
 * Platz 1 bleibt in SysData.skillOnF, damit alte Spielstaende gueltig bleiben.
 */
public final class SkillData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, SkillData> DATA = new HashMap<>();

    /** Id -> Stufe 1 bis 5. */
    public Map<String, Integer> stages = new HashMap<>();
    /** Platz "2" bis "5" -> Id. */
    public Map<String, String> slots = new HashMap<>();
    /** Reiche, deren Boss zum ersten Mal besiegt wurde. */
    public Set<String> realms = new LinkedHashSet<>();
    /** Punkte vom Admin (auch Gegenwert verschenkter Faehigkeiten). */
    public int bonus;
    public int resets;
    /** Ladung der Ultimativen, 0 bis 100. */
    public double charge;

    // ---------------- Punkte ----------------

    public int total(ServerPlayer p) {
        return Store.get(p).level / SkillCfg.I.levelsPerPoint + realms.size() * SkillCfg.I.pointsPerRealm + bonus;
    }

    public int spent() {
        int n = 0;
        for (var e : stages.entrySet()) {
            SkillDef s = SkillBook.ALL.get(e.getKey());
            if (s != null) n += s.cost(e.getValue());
        }
        return n;
    }

    public int free(ServerPlayer p) { return Math.max(0, total(p) - spent()); }

    public int inPath(SkillPath path) {
        int n = 0;
        for (var e : stages.entrySet()) {
            SkillDef s = SkillBook.ALL.get(e.getKey());
            if (s != null && s.path == path) n += s.cost(e.getValue());
        }
        return n;
    }

    public boolean master(SkillPath path) { return inPath(path) >= SkillCfg.I.masterPoints; }

    /** 2nd Life pausiert: nichts wirkt. */
    private transient boolean asleep;

    public int stage(String id) { return asleep ? 0 : Math.max(0, Math.min(SkillDef.MAX_STAGE, stages.getOrDefault(id, 0))); }

    // ---------------- Plaetze ----------------

    public static int slotLevel(int slot) { return SkillCfg.I.slotLevels[slot - 1]; }

    public static boolean slotOpen(ServerPlayer p, int slot) { return Store.get(p).level >= slotLevel(slot); }

    public static String slot(ServerPlayer p, int slot) {
        String id = slot == 1 ? SysData.get(p).skillOnF : get(p).slots.get(String.valueOf(slot));
        return id == null ? "" : id;
    }

    public static void setSlot(ServerPlayer p, int slot, String id) {
        if (slot == 1) SysData.get(p).skillOnF = id == null ? "" : id;
        else if (id == null || id.isEmpty()) get(p).slots.remove(String.valueOf(slot));
        else get(p).slots.put(String.valueOf(slot), id);
    }

    // ---------------- Ablage ----------------

    public static SkillData get(ServerPlayer p) {
        SkillData d = DATA.computeIfAbsent(p.getUUID(), SkillData::load);
        var pd = Store.get(p);
        d.asleep = pd.started && !pd.awakened;
        return d;
    }

    private static Path file(UUID id) { return Store.dir().resolve("faehigkeiten").resolve(id + ".json"); }

    private static SkillData load(UUID id) {
        try {
            Path f = file(id);
            if (Files.exists(f)) {
                SkillData d = GSON.fromJson(Files.readString(f), SkillData.class);
                if (d != null) {
                    if (d.stages == null) d.stages = new HashMap<>();
                    if (d.slots == null) d.slots = new HashMap<>();
                    if (d.realms == null) d.realms = new LinkedHashSet<>();
                    return d;
                }
            }
        } catch (Exception e) {
            // Kaputte Datei nicht ueberschreiben, sondern beiseite legen.
            Awakened.LOG.error("Faehigkeiten " + id, e);
            try { Files.move(file(id), file(id).resolveSibling(id + ".kaputt"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
        }
        return new SkillData();
    }

    public static void save(UUID id) {
        SkillData d = DATA.get(id);
        if (d == null) return;
        try {
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { Awakened.LOG.error("Faehigkeiten speichern " + id, e); }
    }

    public static void unload(UUID id) {
        save(id);
        DATA.remove(id);
    }

    public static void saveAll() { for (UUID id : DATA.keySet()) save(id); }
}
