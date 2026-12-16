package dev.awakened.server.dungeon;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Ein einzelner grosser Gegner auf seinem Kampfplatz: wer verschwindet, kommt
 * mit seinem alten Lebensstand zurueck, wer hinauslaeuft, wird zurueckgeholt.
 */
final class Duel {
    private final Special s;
    final String id;
    private final double extra, scale, rad, up;
    private final Vec3 home;
    private UUID boss;
    private long gone = -1;
    private float frac = 1;
    private boolean shield;
    boolean dead;

    /** home = Mitte des Platzes, rad = waagerechte Reichweite, up = Hoehe, bis zu der er steigen darf. */
    Duel(Special s, String id, double extra, double scale, Vec3 home, double rad, double up) {
        this.s = s;
        this.id = Mobs.SPECS.containsKey(id) ? id : s.th.boss;
        this.extra = extra;
        this.scale = scale;
        this.home = home;
        this.rad = rad;
        this.up = up;
    }

    /**
     * Nach dem Schliessen einer langgezogenen Anlage: beim Bergen der Truhen
     * laden entfernte Chunks nach, was darin noch lag, verschwindet hier.
     */
    static void sweep(Special s) {
        for (int t : new int[]{20, 60}) Tasks.later(t, () -> {
            var box = s.in.region();
            java.util.List<net.minecraft.world.entity.Entity> rest = new java.util.ArrayList<>();
            for (var e : s.l.getAllEntities()) if (e != null && !(e instanceof net.minecraft.world.entity.player.Player) && e.getX() >= box.minX && e.getX() <= box.maxX && e.getZ() >= box.minZ && e.getZ() <= box.maxZ) rest.add(e);
            rest.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    void spawn() {
        Effects.burst(s.l, home.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 0.6, 0);
        Mob m = s.spawn(id, home, extra, scale);
        if (m == null) { dead = true; return; }
        boss = m.getUUID();
        if (frac < 1) m.setHealth(Math.max(1, m.getMaxHealth() * frac));
    }

    Mob mob() { return boss != null && s.l.getEntity(boss) instanceof Mob m ? m : null; }
    float frac() { return frac; }
    boolean shielded() { return shield; }

    /** Solange der Schild steht, geht kein Schaden durch. */
    void shield(boolean on) {
        shield = on;
        Mob m = mob();
        if (!on && m != null) m.removeEffect(MobEffects.RESISTANCE);
    }

    /** Ein Tick; liefert true, sobald der Gegner besiegt ist. */
    boolean tick() {
        if (dead) return true;
        if (boss == null) return false;
        if (Dungeons.DEAD.remove(boss)) return dead = true;
        Mob m = mob();
        if (m == null) {
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawn(); }
            return false;
        }
        gone = -1;
        frac = m.getHealth() / m.getMaxHealth();
        if (shield && s.age % 5 == 0) {
            m.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20, 4, false, false));
            Effects.ring(s.l, m.position().add(0, 0.9, 0), m.getBbWidth() * 0.8 + 0.8, ParticleTypes.END_ROD, 14);
        }
        if (s.age % 20 == 0) {
            double dx = m.getX() - home.x, dz = m.getZ() - home.z;
            if (dx * dx + dz * dz > rad * rad || m.getY() < home.y - 3 || m.getY() > home.y + up) {
                m.teleportTo(home.x, home.y, home.z);
                m.setDeltaMovement(Vec3.ZERO);
            }
            if (m.getTarget() == null) m.setTarget(s.l.getNearestPlayer(m, 64));
        }
        return false;
    }
}
