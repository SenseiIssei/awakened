package dev.awakened.server.mobs;

import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Partikel- und Sound-Helfer fuer Faehigkeiten und Ereignisse. */
public final class Effects {
    private Effects() {}

    public static void ring(ServerLevel l, Vec3 c, double radius, ParticleOptions p, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            l.sendParticles(p, c.x + Math.cos(a) * radius, c.y + 0.2, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    public static void burst(ServerLevel l, Vec3 c, ParticleOptions p, int count, double spread, double speed) {
        l.sendParticles(p, c.x, c.y, c.z, count, spread, spread, spread, speed);
    }

    public static void line(ServerLevel l, Vec3 a, Vec3 b, ParticleOptions p, double step) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        Vec3 n = d.normalize();
        for (double s = 0; s < len; s += step) {
            Vec3 q = a.add(n.scale(s));
            l.sendParticles(p, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    public static DustParticleOptions dust(int rgb, float size) { return new DustParticleOptions(rgb, size); }

    public static void sound(ServerLevel l, Entity at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    /** Phasenwechsel: Druckwelle, Sound, Meldung an alle in der Naehe. */
    public static void phaseBurst(Tracked t) {
        ServerLevel l = t.level();
        Vec3 c = t.mob.position().add(0, 1, 0);
        burst(l, c, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
        ring(l, c, 3, ParticleTypes.SOUL_FIRE_FLAME, 40);
        sound(l, t.mob, SoundEvents.WITHER_SPAWN, 1.2f, 0.8f + t.phase * 0.1f);
        Component msg = Component.empty().append(t.mob.getDisplayName()).append(Msg.t(" erreicht Phase " + t.phase + "!", ChatFormatting.RED, ChatFormatting.BOLD));
        for (ServerPlayer p : l.getPlayers(p -> p.distanceToSqr(t.mob) < 64 * 64 && !dev.awakened.server.core.Vanilla.spared(t.mob, p))) {
            Msg.title(p, Msg.t("Phase " + t.phase, ChatFormatting.DARK_RED, ChatFormatting.BOLD), msg, 5, 30, 10);
        }
    }
}
