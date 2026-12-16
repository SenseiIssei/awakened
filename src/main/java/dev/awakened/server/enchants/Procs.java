package dev.awakened.server.enchants;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Zaehlt je Spieler, wie oft eine Verzauberung wirklich ausgeloest hat (Nachweis fuer Tests). */
public final class Procs {
    private Procs() {}

    private static final Map<UUID, int[]> COUNT = new HashMap<>();

    static void hit(ServerPlayer p, Ench e) {
        COUNT.computeIfAbsent(p.getUUID(), k -> new int[Ench.values().length])[e.ordinal()]++;
    }

    public static int count(UUID id, Ench e) {
        int[] a = COUNT.get(id);
        return a == null ? 0 : a[e.ordinal()];
    }

    public static void clear(UUID id) { COUNT.remove(id); }
}
