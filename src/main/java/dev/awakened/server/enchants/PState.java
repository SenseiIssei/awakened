package dev.awakened.server.enchants;

import dev.awakened.server.core.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Fluechtiger Zustand eines Spielers: Ladungen, gespeicherter Schaden, Tasten und Stillstand. */
public final class PState {
    private static final Map<UUID, PState> ALL = new HashMap<>();

    private final EnumMap<Ench, Integer> charge = new EnumMap<>(Ench.class);
    private final EnumMap<Ench, Float> store = new EnumMap<>(Ench.class);
    private final EnumMap<Ench, Long> time = new EnumMap<>(Ench.class);

    /** Bewegung und Tasten, gepflegt in Auras. */
    Vec3 last;
    int still, running, gear, air;
    boolean jump, jumpUsed, shift;
    final long[] taps = new long[3];
    /** Serie der Raserei. */
    UUID streak;
    /** Heilung in der laufenden Sekunde. */
    double healed;
    long healWindow;
    /** Ende des Arbeitsrauschs (Eile). */
    long rush;

    static PState of(ServerPlayer p) { return ALL.computeIfAbsent(p.getUUID(), k -> new PState()); }

    static PState peek(UUID id) { return ALL.get(id); }

    /** Fuer Tests: Stand einer Ladung. */
    public static int charge(UUID id, Ench e) {
        PState s = ALL.get(id);
        return s == null ? 0 : s.get(e);
    }

    /** Fuer Tests: gespeicherter Wert (Schaden, Wucht). */
    public static float stored(UUID id, Ench e) {
        PState s = ALL.get(id);
        return s == null ? 0 : s.stored(e);
    }

    int get(Ench e) { return charge.getOrDefault(e, 0); }

    void set(Ench e, int v) {
        if (v <= 0) charge.remove(e); else charge.put(e, v);
    }

    /** Eine Ladung mehr; true und wieder leer, sobald `full` erreicht ist. */
    boolean charged(Ench e, int full) {
        int c = get(e) + 1;
        if (c >= full) { charge.remove(e); return true; }
        charge.put(e, c);
        return false;
    }

    float stored(Ench e) { return store.getOrDefault(e, 0f); }

    void store(Ench e, float v) {
        if (v <= 0) store.remove(e); else store.put(e, v);
    }

    /** Gespeicherten Wert nehmen und leeren. */
    float take(Ench e) {
        Float f = store.remove(e);
        return f == null ? 0 : f;
    }

    long t(Ench e) { return time.getOrDefault(e, 0L); }

    void t(Ench e, long v) { time.put(e, v); }

    /** Laeuft die Zeit noch? */
    boolean until(Ench e) { return t(e) > Tasks.tick; }

    static void forget(UUID id) { ALL.remove(id); }
}
