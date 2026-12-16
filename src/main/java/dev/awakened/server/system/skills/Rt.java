package dev.awakened.server.system.skills;

import dev.awakened.server.core.Tasks;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Fluechtiger Kampfzustand eines Spielers (nie gespeichert). */
public final class Rt {
    private static final Map<UUID, Rt> ALL = new HashMap<>();

    public static Rt of(ServerPlayer p) { return ALL.computeIfAbsent(p.getUUID(), k -> new Rt()); }
    public static void forget(UUID id) { ALL.remove(id); }
    public static void clear() { ALL.clear(); }

    // Zustaende mit Ende (Tick).
    private final Map<String, Long> until = new HashMap<>();
    /** Stufe, mit der ein Zustand ausgeloest wurde. */
    private final Map<String, Cast> by = new HashMap<>();

    public boolean has(String key) {
        Long t = until.get(key);
        return t != null && t > Tasks.tick;
    }

    public long left(String key) {
        Long t = until.get(key);
        return t == null ? 0 : Math.max(0, t - Tasks.tick);
    }

    public void set(String key, int ticks, Cast c) {
        until.put(key, Tasks.tick + ticks);
        if (c != null) by.put(key, c);
    }

    public void end(String key) { until.remove(key); }

    public Cast by(String key) { return by.get(key); }

    /** Alles abbrechen (Tod, Weltwechsel). */
    public void reset() {
        until.clear();
        by.clear();
        shards = 0;
        markTarget = null;
        markStored = 0;
        history.clear();
        charging = -1;
    }

    // Gletscherpanzer
    public int shards;
    // Blutmal
    public UUID markTarget;
    public double markStored;
    // Aufladeschlag: 0 bis 1 oder -1
    public double charging = -1;

    // Tasten
    public record Press(SkillKey key, long tick) {}
    public final List<Press> history = new ArrayList<>();
    public long lastAttack = -100, lastDig = -100, lastUse = -100, lastCast = -100, lastMessage = -100;
    public long chargeShown = -1000;
    public int airTicks;
    public boolean airUsed;
    /** Fliegen nur fuer die Erkennung des Doppelsprungs erlaubt (Modus "flug"). */
    public boolean gaveFlight;

    // Heilung: Vorrat dieser Sekunde
    private double healed;
    private long healTick;

    /** Wie viel darf jetzt noch geheilt werden? */
    public double takeHeal(double want) {
        long sec = Tasks.tick / 20;
        if (sec != healTick) { healTick = sec; healed = 0; }
        double n = Math.max(0, Math.min(want, SkillCfg.I.healPerSecond - healed));
        healed += n;
        return n;
    }

    // Meisterbonus Klinge
    public int bladeHits;
}
