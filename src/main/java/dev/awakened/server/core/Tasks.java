package dev.awakened.server.core;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Kleiner Planer auf dem Server-Takt. */
public final class Tasks {
    private Tasks() {}

    private record Job(long at, int every, Predicate<MinecraftServer> run) {}

    private static final List<Job> JOBS = new ArrayList<>();
    private static final List<Job> ADD = new ArrayList<>();
    private static final List<Consumer<MinecraftServer>> EVERY_TICK = new ArrayList<>();
    public static long tick;
    public static MinecraftServer server;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            server = s;
            tick++;
            for (Consumer<MinecraftServer> c : EVERY_TICK) {
                try { c.accept(s); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Tick-Fehler", e); }
            }
            synchronized (ADD) { JOBS.addAll(ADD); ADD.clear(); }
            List<Job> again = new ArrayList<>();
            for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
                Job j = it.next();
                if (j.at > tick) continue;
                it.remove();
                boolean keep;
                try { keep = j.run.test(s); } catch (Exception e) {
                    dev.awakened.server.Awakened.LOG.error("Aufgabe fehlgeschlagen", e);
                    keep = false;
                }
                if (keep && j.every > 0) again.add(new Job(tick + j.every, j.every, j.run));
            }
            JOBS.addAll(again);
        });
    }

    /** Einmal nach `delay` Ticks. */
    public static void later(int delay, Runnable r) {
        boolean quiet = Vanilla.hiding();
        synchronized (ADD) { ADD.add(new Job(tick + Math.max(1, delay), 0, s -> { Vanilla.quiet(quiet, r); return false; })); }
    }

    /** Alle `every` Ticks, solange `run` true liefert. */
    public static void repeat(int delay, int every, Predicate<MinecraftServer> run) {
        boolean quiet = Vanilla.hiding();
        Predicate<MinecraftServer> go = !quiet ? run : s -> {
            Vanilla.push();
            try { return run.test(s); } finally { Vanilla.pop(); }
        };
        synchronized (ADD) { ADD.add(new Job(tick + Math.max(1, delay), Math.max(1, every), go)); }
    }

    public static void everyTick(Consumer<MinecraftServer> c) {
        EVERY_TICK.add(c);
    }
}
