package dev.awakened.server.dungeon;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Gefahren in Bosskaempfen: kreisende Strahlen, Einschlaege, wandernde Ringe. */
final class Hazard {
    private Hazard() {}

    private static boolean target(ServerPlayer q) { return !q.isCreative() && !q.isSpectator(); }

    /** Strahlen, die sich um die Mitte drehen (darueber springen oder mitlaufen). */
    static void beams(ServerLevel l, Vec3 c, double inner, double outer, int arms, double speed, double dmg, List<ServerPlayer> ps) {
        double ang = Tasks.tick * speed;
        for (int k = 0; k < arms; k++) {
            double g = ang + Math.PI * 2 * k / arms, cos = Math.cos(g), sin = Math.sin(g);
            if (Tasks.tick % 3 == 0) for (double d = inner; d < outer; d += 0.9) l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x + cos * d, c.y + 0.5, c.z + sin * d, 1, 0.1, 0.1, 0.1, 0.005);
            if (Tasks.tick % 4 == 0) for (ServerPlayer q : ps) {
                double dx = q.getX() - c.x, dz = q.getZ() - c.z, d = Math.sqrt(dx * dx + dz * dz);
                if (!target(q) || d < inner || d > outer || dx * cos + dz * sin < 0 || q.getY() > c.y + 1.25) continue;
                if (Math.abs(dx * sin - dz * cos) < 0.8) { q.hurtServer(l, l.damageSources().magic(), (float) dmg); q.igniteForSeconds(2); }
            }
        }
    }

    /** Einschlag unter einem Spieler, eine Sekunde vorher sichtbar. */
    static void strike(ServerLevel l, ServerPlayer q, RandomSource r, double rad, double dmg, int delay) {
        if (!target(q)) return;
        Vec3 at = q.position().add((r.nextDouble() - 0.5) * 2, 0, (r.nextDouble() - 0.5) * 2);
        for (int i = 0; i < delay; i += 5) Tasks.later(Math.max(1, i), () -> Effects.ring(l, at.add(0, 0.1, 0), rad, ParticleTypes.FLAME, 26));
        Tasks.later(delay, () -> {
            Effects.burst(l, at.add(0, 0.5, 0), ParticleTypes.EXPLOSION, 3, rad / 3, 0);
            l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9f, 1.2f);
            for (ServerPlayer v : l.getPlayers(v -> target(v) && v.position().distanceToSqr(at) < rad * rad)) v.hurtServer(l, l.damageSources().magic(), (float) dmg);
        });
    }

    /** Ring, der von der Mitte nach aussen laeuft: hinein springen. */
    static void ring(ServerLevel l, Vec3 c, double outer, double dmg) {
        l.playSound(null, BlockPos.containing(c), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.5f, 0.8f);
        int steps = (int) (outer / 0.45);
        for (int i = 0; i < steps; i++) {
            double rad = 2 + i * 0.45;
            Tasks.later(20 + i, () -> {
                Effects.ring(l, c.add(0, 0.3, 0), rad, ParticleTypes.CRIT, (int) (rad * 5));
                for (ServerPlayer v : l.getPlayers(v -> target(v))) {
                    double dx = v.getX() - c.x, dz = v.getZ() - c.z, d = Math.sqrt(dx * dx + dz * dz);
                    if (Math.abs(d - rad) < 0.6 && v.getY() < c.y + 0.6 && v.getY() > c.y - 2) v.hurtServer(l, l.damageSources().magic(), (float) dmg);
                }
            });
        }
    }

    /** Gemischtes Programm eines Endkampfs; frac = Leben des Bosses. */
    static void arena(ServerLevel l, Vec3 c, double rad, int tier, double power, float frac, List<ServerPlayer> ps, RandomSource r, long age) {
        double dmg = 2.5 + power * 1.1;
        if (frac < 0.8 && age % Math.max(60, 150 - tier * 9) == 0) for (ServerPlayer q : ps) strike(l, q, r, 2.6, dmg * 1.3, 24);
        if (frac < 0.6) beams(l, c, 5, rad, 1 + tier / 4, 0.008 + tier * 0.0006, dmg * 0.8, ps);
        if (frac < 0.4 && age % Math.max(110, 220 - tier * 12) == 0) ring(l, c, rad, dmg * 1.2);
        if (frac < 0.2 && age % 40 == 0 && !ps.isEmpty()) strike(l, ps.get(r.nextInt(ps.size())), r, 2.2, dmg, 18);
    }
}
