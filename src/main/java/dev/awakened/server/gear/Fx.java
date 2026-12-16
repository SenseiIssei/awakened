package dev.awakened.server.gear;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Wirkung eines Teils als Bausteine: was ein Set, eine Waffe, ein Relikt oder
 * ein Unikat an welcher Stelle tut. Felder ohne Wirkung bleiben null. Bei
 * Relikten ist pow der Wirkungsfaktor (etwa 1 bis 2), sonst die Zauberkraft.
 */
final class Fx {
    interface Bonus { double of(ServerPlayer p, GearState st, LivingEntity v, boolean ranged); }
    interface OnHit { void run(Hit h); }
    interface OnKill { void run(Ctx c, GearState st, LivingEntity v, boolean quiet); }
    interface OnHurt { void run(Ctx c, GearState st, LivingEntity att, float taken); }
    interface Reduce { double of(ServerPlayer p, GearState st); }
    interface Absorb { float of(Ctx c, GearState st, DamageSource src, float a); }
    interface Tick { void run(Ctx c, GearState st); }
    interface Cast { boolean run(Ctx c, GearState st); }

    Bonus bonus;
    OnHit hit;
    OnKill kill;
    OnHurt hurt, block;
    Reduce reduce;
    Absorb absorb;
    /** slow laeuft alle 10 Takte, fast jeden Takt. */
    Tick slow, fast;
    Cast cast;

    Fx bonus(Bonus b) { bonus = b; return this; }
    Fx hit(OnHit h) { hit = h; return this; }
    Fx kill(OnKill k) { kill = k; return this; }
    Fx hurt(OnHurt h) { hurt = h; return this; }
    Fx block(OnHurt h) { block = h; return this; }
    Fx reduce(Reduce r) { reduce = r; return this; }
    Fx absorb(Absorb a) { absorb = a; return this; }
    Fx slow(Tick t) { slow = t; return this; }
    Fx fast(Tick t) { fast = t; return this; }

    /** Eine gerade wirkende Wirkung mit ihrer Staerke. */
    record Live(Fx fx, double pow) {}

    /**
     * Ein Treffer. tempo ist der Anteil eines normalen Schwertschlags (0.3 bis
     * 1): in Dungeons sind mehr Schlaege je Sekunde moeglich, Chancen werden
     * damit verkleinert, damit je Zeit gleich viel ausgeloest wird.
     */
    record Hit(Ctx c, GearState st, Loadout lo, LivingEntity v, float taken, boolean ranged, double tempo) {
        ServerPlayer p() { return c.p(); }
        ServerLevel l() { return c.l(); }
        double pow() { return c.pow(); }
        boolean roll(double chance) { return c.p().getRandom().nextDouble() < chance * tempo; }

        /** Jeder n-te Treffer, aber hoechstens alle minTicks. */
        boolean every(String key, int n, int minTicks) {
            if (st.add(key, 1, 1000) < n || !st.ready(key + "#", minTicks)) return false;
            st.put(key, 0);
            return true;
        }

        void later(int ticks, Runnable r) { Moves.later(c, ticks, r); }
    }

    static double tempo(long gap) { return Math.max(0.3, Math.min(1, gap / 12.0)); }

    static long now() { return Tasks.tick; }
}
