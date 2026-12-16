package dev.awakened.server.system;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Zusatzdaten des System-Moduls, die nicht in PlayerData stehen:
 * world/awakened/system/<uuid>.json.
 */
public final class SysData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, SysData> DATA = new HashMap<>();

    /** Freigeschaltete Titel (Ids). */
    public Set<String> titles = new LinkedHashSet<>();
    /** Faehigkeit auf Schleichen + F. */
    public String skillOnF = "sprint";
    /** Seitenleiste an? */
    public boolean board = true;
    /** Zaehler fuer Titel und Statistik. */
    public Map<String, Long> counters = new HashMap<>();
    /** Wie oft die Strafzone ueberstanden wurde. */
    public int penaltiesServed;
    /** Letzter Hunter-Rang, um Aufstiege zu melden. */
    public String lastRank = "F";

    // Fluechtig: Zustand der laufenden Sitzung.
    public transient Map<String, Integer> lastStat = new HashMap<>();
    public transient int walkCm;
    public transient boolean wasSneaking;
    public transient long lastXpTick;
    public transient long lastXpAmount;
    public transient long stealthUntil;
    public transient long penaltyWarnAt = -1;
    public transient long trialCooldownUntil;

    public long count(String k) { return counters.getOrDefault(k, 0L); }
    public long add(String k, long n) { long v = count(k) + n; counters.put(k, v); return v; }

    public static SysData get(ServerPlayer p) {
        return DATA.computeIfAbsent(p.getUUID(), SysData::load);
    }

    private static Path file(UUID id) {
        return Store.dir().resolve("system").resolve(id + ".json");
    }

    private static SysData load(UUID id) {
        try {
            Path f = file(id);
            if (Files.exists(f)) {
                SysData d = GSON.fromJson(Files.readString(f), SysData.class);
                if (d != null) {
                    if (d.titles == null) d.titles = new LinkedHashSet<>();
                    if (d.counters == null) d.counters = new HashMap<>();
                    d.lastStat = new HashMap<>();
                    d.penaltyWarnAt = -1;
                    return d;
                }
            }
        } catch (Exception e) { Awakened.LOG.error("System-Daten " + id, e); }
        return new SysData();
    }

    public static void save(UUID id) {
        SysData d = DATA.get(id);
        if (d == null) return;
        try {
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { Awakened.LOG.error("System-Daten speichern " + id, e); }
    }

    public static void unload(UUID id) {
        save(id);
        DATA.remove(id);
    }

    public static void saveAll() {
        for (UUID id : DATA.keySet()) save(id);
    }
}
