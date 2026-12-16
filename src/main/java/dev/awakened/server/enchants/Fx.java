package dev.awakened.server.enchants;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Formen aus Partikeln, Klaenge und wandernde Wellen fuer die Verzauberungen. */
final class Fx {
    private Fx() {}

    static Vec3 mid(Entity e) { return e.getBoundingBox().getCenter(); }

    static Vec3 head(Entity e) { return e.position().add(0, e.getBbHeight() + 0.6, 0); }

    /** Blickrichtung ohne Hoehe. */
    static Vec3 flat(Entity e) {
        Vec3 d = e.getLookAngle().multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, e.getYRot()) : d.normalize();
    }

    static void at(ServerLevel l, ParticleOptions p, Vec3 c, int n, double spread, double speed) {
        l.sendParticles(p, c.x, c.y, c.z, n, spread, spread, spread, speed);
    }

    static void snd(ServerLevel l, Vec3 c, SoundEvent s, float vol, float pitch) {
        l.playSound(null, c.x, c.y, c.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    static void snd(ServerLevel l, Vec3 c, Holder<SoundEvent> s, float vol, float pitch) { snd(l, c, s.value(), vol, pitch); }

    static ParticleOptions dust(int rgb, float size) { return Effects.dust(rgb, size); }

    static ParticleOptions fade(int from, int to, float size) { return new DustColorTransitionOptions(from, to, size); }

    static ParticleOptions crack(Block b) { return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState()); }

    static ParticleOptions pillarDust(Block b) { return new BlockParticleOption(ParticleTypes.DUST_PILLAR, b.defaultBlockState()); }

    static ParticleOptions item(Item i) { return new ItemParticleOption(ParticleTypes.ITEM, i); }

    static void flash(ServerLevel l, Vec3 c, int rgb) {
        at(l, ColorParticleOption.create(ParticleTypes.FLASH, 0xFF000000 | rgb), c, 1, 0, 0);
    }

    static void ring(ServerLevel l, Vec3 c, double r, ParticleOptions p, int n) {
        for (int i = 0; i < n; i++) {
            double w = Math.PI * 2 * i / n;
            l.sendParticles(p, c.x + Math.cos(w) * r, c.y, c.z + Math.sin(w) * r, 1, 0, 0, 0, 0);
        }
    }

    static void sphere(ServerLevel l, Vec3 c, double r, ParticleOptions p, int n) {
        double g = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < n; i++) {
            double y = 1 - 2.0 * (i + 0.5) / n, q = Math.sqrt(1 - y * y), w = g * i;
            l.sendParticles(p, c.x + Math.cos(w) * q * r, c.y + y * r, c.z + Math.sin(w) * q * r, 1, 0, 0, 0, 0);
        }
    }

    static void helix(ServerLevel l, Vec3 c, double r, double h, ParticleOptions p, int n, double phase) {
        for (int i = 0; i < n; i++) {
            double w = phase + Math.PI * 4 * i / n;
            l.sendParticles(p, c.x + Math.cos(w) * r, c.y + h * i / n, c.z + Math.sin(w) * r, 1, 0, 0, 0, 0);
        }
    }

    static void pillar(ServerLevel l, Vec3 c, double h, ParticleOptions p, double step) {
        for (double y = 0; y < h; y += step) l.sendParticles(p, c.x, c.y + y, c.z, 1, 0.05, 0, 0.05, 0);
    }

    /** Stern am Boden: jede Spitze mit der uebernaechsten verbunden. */
    static void star(ServerLevel l, Vec3 c, double r, int points, ParticleOptions p, double step) {
        int skip = points >= 5 ? 2 : 1;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points, b = Math.PI * 2 * ((i + skip) % points) / points;
            Effects.line(l, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), c.add(Math.cos(b) * r, 0, Math.sin(b) * r), p, step);
        }
    }

    /** Stehende Sichel quer zur Richtung `dir`. */
    static void crescent(ServerLevel l, Vec3 c, Vec3 dir, double r, ParticleOptions p, int n) {
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (int i = 0; i < n; i++) {
            double w = -1.1 + 2.2 * i / (n - 1.0);
            Vec3 q = c.add(side.scale(Math.sin(w) * r)).add(dir.scale((Math.cos(w) - 1) * r));
            l.sendParticles(p, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    /** Gezackter Blitzbogen. */
    static void arc(ServerLevel l, Vec3 a, Vec3 b, int rgb) {
        RandomSource r = l.getRandom();
        double len = a.distanceTo(b);
        int seg = Math.max(3, (int) (len * 1.5));
        Vec3 last = a;
        ParticleOptions glow = dust(rgb, 0.7f);
        for (int i = 1; i <= seg; i++) {
            Vec3 q = a.lerp(b, i / (double) seg);
            if (i < seg) q = q.add(r.nextGaussian() * 0.18, r.nextGaussian() * 0.18, r.nextGaussian() * 0.18);
            Effects.line(l, last, q, ParticleTypes.ELECTRIC_SPARK, 0.2);
            l.sendParticles(glow, q.x, q.y, q.z, 2, 0.03, 0.03, 0.03, 0);
            last = q;
        }
    }

    /**
     * Wandernde Welle: laeuft `ticks` Ticks mit `speed` Bloecken je Tick und
     * trifft jeden Gegner des Spielers im Umkreis `r` hoechstens einmal.
     * `look` zeichnet, `hit` trifft; liefert hit false, endet die Welle.
     */
    static void wave(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 dir, double speed, int ticks, double r, boolean walls,
                     BiConsumer<Vec3, Integer> look, Predicate<LivingEntity> hit) {
        final Vec3[] pos = {from};
        final int[] t = {0};
        Set<UUID> seen = new HashSet<>();
        Tasks.repeat(1, 1, s -> {
            if (p.isRemoved() || p.level() != l || t[0] >= ticks) return false;
            pos[0] = pos[0].add(dir.scale(speed));
            if (walls && !Combat.open(l, pos[0])) return false;
            look.accept(pos[0], t[0]++);
            for (LivingEntity e : Combat.around(l, pos[0], r + 1, p)) {
                if (e.getBoundingBox().inflate(r).contains(pos[0]) && seen.add(e.getUUID()) && !hit.test(e)) return false;
            }
            return true;
        });
    }

    /** `n`-mal alle `every` Ticks, mit Nummer ab 0. */
    static void times(int delay, int every, int n, Consumer<Integer> run) {
        final int[] i = {0};
        Tasks.repeat(delay, every, s -> {
            run.accept(i[0]++);
            return i[0] < n;
        });
    }
}
