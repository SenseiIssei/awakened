package dev.awakened.server.gear;

import dev.awakened.server.core.Tasks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Fluechtiger Kampfzustand je Spieler (Zaehler, Ladungen, innere Abklingzeiten). */
final class GearState {
    private static final Map<UUID, GearState> ALL = new HashMap<>();

    static GearState of(ServerPlayer p) { return ALL.computeIfAbsent(p.getUUID(), k -> new GearState()); }
    static void forget(UUID id) { ALL.remove(id); }

    private final Map<String, Long> ready = new HashMap<>();

    /** true, wenn die innere Abklingzeit vorbei ist; setzt sie dann neu. */
    boolean ready(String key, int ticks) {
        Long until = ready.get(key);
        if (until != null && until > Tasks.tick) return false;
        ready.put(key, Tasks.tick + ticks);
        return true;
    }

    boolean free(String key) {
        Long until = ready.get(key);
        return until == null || until <= Tasks.tick;
    }

    long until(String key) { return ready.getOrDefault(key, 0L); }
    void hold(String key, int ticks) { ready.put(key, Tasks.tick + ticks); }
    /** Laeuft ein Zustand noch? (Gegenstueck zu hold) */
    boolean on(String key) { return until(key) > Tasks.tick; }

    private final Map<String, Double> num = new HashMap<>();

    double get(String key) { return num.getOrDefault(key, 0.0); }
    void put(String key, double v) { if (v == 0) num.remove(key); else num.put(key, v); }
    double add(String key, double v, double max) {
        double x = Math.min(max, get(key) + v);
        put(key, x);
        return x;
    }

    // Stapel auf Zielen: "key:uuid" -> {Anzahl, gueltig bis, letzter Zuwachs}
    private final Map<String, long[]> stacks = new HashMap<>();

    int stack(String key, java.util.UUID id) {
        long[] s = stacks.get(key + ":" + id);
        return s == null || s[1] < Tasks.tick ? 0 : (int) s[0];
    }

    /** Einen Stapel dazu, hoechstens alle minGap Takte. Liefert die neue Anzahl. */
    int addStack(String key, java.util.UUID id, int max, int ticks, int minGap) {
        if (stacks.size() > 80) stacks.values().removeIf(s -> s[1] < Tasks.tick);
        long[] s = stacks.computeIfAbsent(key + ":" + id, k -> new long[]{0, 0, -1000});
        if (s[1] < Tasks.tick) s[0] = 0;
        s[1] = Tasks.tick + ticks;
        if (Tasks.tick - s[2] >= minGap) {
            s[2] = Tasks.tick;
            s[0] = Math.min(max, s[0] + 1);
        }
        return (int) s[0];
    }

    void clearStack(String key, java.util.UUID id) { stacks.remove(key + ":" + id); }

    /** Letzter Takt, in dem der Spieler getroffen wurde oder getroffen hat. */
    long lastFight = -1000;
    boolean sneakWas;

    // Heilung aus Ausruestung: fester Vorrat je Sekunde.
    double healPool = 1;
    long healTick;

    /** Letzte Faehigkeit der Haupthand, damit ein Klick nicht auch noch den Schild ausloest. */
    long fireTick = -100;

    // Treffer
    long lastHitTick = -100;
    UUID lastTarget;
    int streak;
    /** Anteil eines normalen Schlags beim letzten Treffer (siehe Fx.Hit). */
    double tempo = 1;
    int swings;
    long nextHitUntil;
    double nextHitBonus;
    long buffUntil;
    double buffDamage, buffLeech;

    // Bewegung
    Vec3 lastPos;
    int stillTicks;
    boolean moving;

    // Sternentreiber
    boolean jumpWas, hopped;
    int airTicks;
    // Huellenbrecher
    int charges;
    // Tiefengaenger
    int sneakTicks;
    // Salzkoenig: Ziel -> {Kruste, gueltig bis}
    final Map<UUID, long[]> salt = new HashMap<>();
    // Taktgeber
    int takt;
    long taktTick;
    // Federwerk
    double spring;
    // Blutpakt
    double pact;
    // Titanenhaut
    boolean stone;
    double stored;
    // Duenenruf
    double sand = 3.5;

    // Beichtaxt
    UUID marked;
    double markedDamage;

    // Gezeitenglas
    long lastHurtTick;

    record Past(ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch, float health) {}

    /** Spur fuer den Sekundenzeiger, alle 5 Takte ein Eintrag. */
    final ArrayDeque<Past> past = new ArrayDeque<>();
}
