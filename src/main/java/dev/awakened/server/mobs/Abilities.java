package dev.awakened.server.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Baukasten fuer Faehigkeiten. Jede Fabrik liefert eine Ability mit eigener
 * Abklingzeit; Werte skalieren mit dem Rang (t.power()).
 */
public final class Abilities {
    private Abilities() {}

    private static List<ServerPlayer> playersNear(Tracked t, double r) {
        return t.level().getPlayers(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(t.mob) < r * r && !dev.awakened.server.core.Vanilla.spared(t.mob, p));
    }

    private static void push(net.minecraft.world.entity.Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.needsSync = true;
    }

    /** Sprung auf das Ziel, Schaden und Rueckstoss bei der Landung. */
    public static Ability leap(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null) return;
            if (t.mem.containsKey("leap") && t.mob.onGround() && t.age - (long) t.mem.get("leap") > 5) {
                t.mem.remove("leap");
                ServerLevel l = t.level();
                Effects.burst(l, t.mob.position(), ParticleTypes.EXPLOSION, 3, 1, 0);
                Effects.sound(l, t.mob, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, t.mob.getBoundingBox().inflate(3), e -> e instanceof ServerPlayer && !dev.awakened.server.core.Vanilla.spared(t.mob, e))) {
                    e.hurtServer(l, l.damageSources().mobAttack(t.mob), (float) (4 + 2 * t.power()));
                    push(e, e.position().subtract(t.mob.position()).normalize().scale(1.2).add(0, 0.5, 0));
                }
                return;
            }
            double d = t.mob.distanceTo(tg);
            if (d > 4 && d < 16 && t.mob.onGround() && t.ready("leap", cd)) {
                Vec3 dir = tg.position().subtract(t.mob.position());
                push(t.mob, new Vec3(dir.x * 0.18, 0.9, dir.z * 0.18));
                t.mem.put("leap", t.age);
                Effects.sound(t.level(), t.mob, SoundEvents.RAVAGER_ROAR, 0.7f, 1.5f);
            }
        };
    }

    /** Sturmangriff: kurz sehr schnell in gerader Linie. */
    public static Ability charge(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null) return;
            if (t.mem.containsKey("charge")) {
                long start = (long) t.mem.get("charge");
                if (t.age - start > 14) { t.mem.remove("charge"); return; }
                Vec3 dir = (Vec3) t.mem.get("chargeDir");
                push(t.mob, new Vec3(dir.x * 0.9, t.mob.getDeltaMovement().y, dir.z * 0.9));
                Effects.burst(t.level(), t.mob.position(), ParticleTypes.CLOUD, 2, 0.3, 0.01);
                for (ServerPlayer p : playersNear(t, 2.2)) {
                    if (t.ready("chargeHit" + p.getId(), 15)) {
                        p.hurtServer(t.level(), t.level().damageSources().mobAttack(t.mob), (float) (5 + 2.5 * t.power()));
                        push(p, dir.scale(1.6).add(0, 0.6, 0));
                    }
                }
                return;
            }
            double d = t.mob.distanceTo(tg);
            if (d > 5 && d < 20 && t.ready("charge", cd)) {
                Vec3 dir = tg.position().subtract(t.mob.position()).normalize();
                t.mem.put("charge", t.age);
                t.mem.put("chargeDir", dir);
                Effects.sound(t.level(), t.mob, SoundEvents.RAVAGER_ROAR, 1f, 0.8f);
            }
        };
    }

    /** Druckwelle um den Mob. */
    public static Ability shockwave(int cd, double radius) {
        return t -> {
            if (playersNear(t, radius).isEmpty() || !t.ready("shock", cd)) return;
            ServerLevel l = t.level();
            for (int r = 1; r <= (int) radius; r++) {
                final double rr = r;
                dev.awakened.server.core.Tasks.later(r * 2, () -> Effects.ring(l, t.mob.position(), rr, ParticleTypes.SWEEP_ATTACK, (int) (8 + rr * 6)));
            }
            Effects.sound(l, t.mob, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.7f);
            for (ServerPlayer p : playersNear(t, radius)) {
                p.hurtServer(l, l.damageSources().mobAttack(t.mob), (float) (3 + 2 * t.power()));
                push(p, p.position().subtract(t.mob.position()).normalize().scale(1.5).add(0, 0.7, 0));
            }
        };
    }

    /** Diener beschwoeren (andere eigene Mobs), hoechstens `max` gleichzeitig. */
    public static Ability summon(int cd, String minion, int count, int max) {
        return t -> {
            if (t.target() == null || !t.ready("summon", cd)) return;
            ServerLevel l = t.level();
            long alive = l.getEntitiesOfClass(Mob.class, t.mob.getBoundingBox().inflate(32),
                    m -> m.entityTags().contains("fs_minion:" + t.mob.getUUID())).size();
            int n = (int) Math.min(count, max - alive);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / Math.max(1, n);
                Vec3 p = t.mob.position().add(Math.cos(a) * 2.5, 0.2, Math.sin(a) * 2.5);
                Mob m = Mobs.spawn(l, p.x, p.y, p.z, minion, t.rank, 0.45);
                if (m != null) {
                    m.addTag("fs_minion:" + t.mob.getUUID());
                    m.setTarget(t.target());
                    Effects.burst(l, p, ParticleTypes.LARGE_SMOKE, 15, 0.4, 0.02);
                }
            }
            if (n > 0) Effects.sound(l, t.mob, SoundEvents.EVOKER_PREPARE_SUMMON, 1f, 0.8f);
        };
    }

    /** Feuerbaelle; `big` = explosiv (zerstoert in Dungeons nichts, siehe Dungeon-Regeln). */
    public static Ability fireballs(int cd, int count, boolean big) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || t.mob.distanceTo(tg) > 32 || !t.ready("fire", cd)) return;
            ServerLevel l = t.level();
            for (int i = 0; i < count; i++) {
                final int k = i;
                dev.awakened.server.core.Tasks.later(1 + i * 6, () -> {
                    if (!t.mob.isAlive() || !tg.isAlive()) return;
                    Vec3 from = t.mob.getEyePosition();
                    Vec3 dir = tg.getEyePosition().subtract(from).normalize().add((k - count / 2.0) * 0.05, 0, 0);
                    if (big) {
                        LargeFireball f = new LargeFireball(l, t.mob, dir, 1);
                        f.setPos(from.x, from.y, from.z);
                        l.addFreshEntity(f);
                    } else {
                        SmallFireball f = new SmallFireball(l, t.mob, dir);
                        f.setPos(from.x, from.y, from.z);
                        l.addFreshEntity(f);
                    }
                    Effects.sound(l, t.mob, SoundEvents.BLAZE_SHOOT, 1f, 1f);
                });
            }
        };
    }

    /** Pfeilregen ueber dem Ziel. */
    public static Ability arrowRain(int cd, int arrows) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || !t.ready("rain", cd)) return;
            ServerLevel l = t.level();
            Vec3 c = tg.position();
            Effects.ring(l, c, 3, ParticleTypes.CRIT, 30);
            Effects.sound(l, tg, SoundEvents.ARROW_SHOOT, 1.5f, 0.6f);
            for (int i = 0; i < arrows; i++) {
                final int k = i;
                dev.awakened.server.core.Tasks.later(10 + k, () -> {
                    double x = c.x + (l.getRandom().nextDouble() - 0.5) * 7;
                    double z = c.z + (l.getRandom().nextDouble() - 0.5) * 7;
                    Arrow a = new Arrow(l, x, c.y + 14, z, new ItemStack(Items.ARROW), null);
                    if (dev.awakened.server.core.Vanilla.night(t.mob)) a.addTag(dev.awakened.server.core.Vanilla.FX);
                    a.setOwner(t.mob);
                    a.setBaseDamage(1.5 + t.power() * 0.6);
                    a.setDeltaMovement(0, -1.6, 0);
                    a.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
                    l.addFreshEntity(a);
                });
            }
        };
    }

    /** Giftwolke am Ziel. */
    public static Ability poisonCloud(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || !t.ready("cloud", cd)) return;
            ServerLevel l = t.level();
            AreaEffectCloud c = new AreaEffectCloud(l, tg.getX(), tg.getY(), tg.getZ());
            c.setOwner(t.mob);
            c.setRadius(3.5f);
            c.setDuration(120);
            c.setRadiusPerTick(-0.01f);
            c.addEffect(new MobEffectInstance(MobEffects.POISON, 80, Math.min(2, t.rank.ordinal() / 3)));
            l.addFreshEntity(c);
            Effects.sound(l, tg, SoundEvents.SPLASH_POTION_BREAK, 1f, 0.7f);
        };
    }

    /** Teleport hinter das Ziel. */
    public static Ability blink(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || t.mob.distanceTo(tg) < 4 || !t.ready("blink", cd)) return;
            ServerLevel l = t.level();
            Vec3 behind = tg.position().subtract(tg.getLookAngle().multiply(1, 0, 1).normalize().scale(2));
            Effects.burst(l, t.mob.position().add(0, 1, 0), ParticleTypes.PORTAL, 40, 0.5, 0.5);
            t.mob.teleportTo(behind.x, tg.getY(), behind.z);
            Effects.burst(l, t.mob.position().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40, 0.5, 0.2);
            Effects.sound(l, t.mob, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.8f);
        };
    }

    /** Blitze auf Spieler in der Naehe (Warnung eine Sekunde vorher). */
    public static Ability lightning(int cd, int strikes) {
        return t -> {
            List<ServerPlayer> ps = playersNear(t, 24);
            if (ps.isEmpty() || !t.ready("bolt", cd)) return;
            ServerLevel l = t.level();
            for (int i = 0; i < strikes; i++) {
                ServerPlayer p = ps.get(l.getRandom().nextInt(ps.size()));
                Vec3 at = p.position();
                Effects.ring(l, at, 1.5, ParticleTypes.ELECTRIC_SPARK, 20);
                dev.awakened.server.core.Tasks.later(20 + i * 8, () -> {
                    LightningBolt b = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
                    if (b == null) return;
                    b.setVisualOnly(true);
                    if (dev.awakened.server.core.Vanilla.night(t.mob)) b.addTag(dev.awakened.server.core.Vanilla.FX);
                    b.snapTo(at.x, at.y, at.z, 0, 0);
                    l.addFreshEntity(b);
                    for (ServerPlayer q : l.getPlayers(q -> q.position().distanceToSqr(at) < 4 && !dev.awakened.server.core.Vanilla.spared(t.mob, q))) {
                        q.hurtServer(l, l.damageSources().lightningBolt(), (float) (4 + 1.5 * t.power()));
                        q.igniteForSeconds(3);
                    }
                });
            }
        };
    }

    /** Spinnennetze rund um das Ziel (verschwinden nach 6 Sekunden). */
    public static Ability webs(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || !t.ready("webs", cd)) return;
            ServerLevel l = t.level();
            BlockPos c = tg.blockPosition();
            for (int i = 0; i < 5; i++) {
                BlockPos p = c.offset(l.getRandom().nextInt(3) - 1, 0, l.getRandom().nextInt(3) - 1);
                if (l.getBlockState(p).isAir()) {
                    l.setBlockAndUpdate(p, Blocks.COBWEB.defaultBlockState());
                    dev.awakened.server.core.Tasks.later(120, () -> {
                        if (l.getBlockState(p).is(Blocks.COBWEB)) l.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    });
                }
            }
            Effects.sound(l, tg, SoundEvents.SPIDER_AMBIENT, 1f, 0.5f);
        };
    }

    /** Heilt sich, wenn wenig Leben, mit sichtbaren Herzen. */
    public static Ability heal(int cd, double frac) {
        return t -> {
            if (t.hpFrac() > 0.5 || !t.ready("heal", cd)) return;
            t.mob.heal((float) (t.mob.getMaxHealth() * frac));
            Effects.burst(t.level(), t.mob.position().add(0, 1.5, 0), ParticleTypes.HEART, 12, 0.6, 0);
            Effects.sound(t.level(), t.mob, SoundEvents.ZOMBIE_VILLAGER_CURE, 0.8f, 1.4f);
        };
    }

    /** Raserei unter 35 % Leben: schneller und staerker. */
    public static Ability enrage() {
        return t -> {
            if (t.mem.containsKey("enraged") || t.hpFrac() > 0.35) return;
            t.mem.put("enraged", true);
            t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 600, 1));
            t.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 600, 1));
            Effects.burst(t.level(), t.mob.position().add(0, 1, 0), ParticleTypes.ANGRY_VILLAGER, 20, 0.8, 0);
            Effects.sound(t.level(), t.mob, SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
        };
    }

    /** Frost-Aura: Verlangsamung in der Naehe. */
    public static Ability frostAura(double radius) {
        return t -> {
            if (t.age % 20 != 0) return;
            Effects.ring(t.level(), t.mob.position(), radius, ParticleTypes.SNOWFLAKE, 24);
            for (ServerPlayer p : playersNear(t, radius)) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
                p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 40, p.getTicksFrozen() + 30));
            }
        };
    }

    /** Zieht Spieler zu sich heran. */
    public static Ability pull(int cd) {
        return t -> {
            List<ServerPlayer> ps = playersNear(t, 18);
            if (ps.isEmpty() || !t.ready("pull", cd)) return;
            for (ServerPlayer p : ps) {
                Vec3 v = t.mob.position().subtract(p.position()).normalize().scale(1.4).add(0, 0.4, 0);
                push(p, v);
                Effects.line(t.level(), p.position().add(0, 1, 0), t.mob.position().add(0, 1, 0), ParticleTypes.SCULK_SOUL, 0.6);
            }
            Effects.sound(t.level(), t.mob, SoundEvents.WARDEN_ROAR, 1f, 1.2f);
        };
    }

    /** Schreckensbruellen: Dunkelheit und Schwaeche. */
    public static Ability roar(int cd) {
        return t -> {
            List<ServerPlayer> ps = playersNear(t, 16);
            if (ps.isEmpty() || !t.ready("roar", cd)) return;
            for (ServerPlayer p : ps) {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            }
            Effects.sound(t.level(), t.mob, SoundEvents.WARDEN_ROAR, 1.5f, 0.6f);
            Effects.ring(t.level(), t.mob.position(), 4, ParticleTypes.SQUID_INK, 40);
        };
    }

    /** Fangzaehne aus dem Boden in einer Linie zum Ziel. */
    public static Ability fangs(int cd) {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || !t.ready("fangs", cd)) return;
            ServerLevel l = t.level();
            Vec3 from = t.mob.position();
            Vec3 dir = tg.position().subtract(from).multiply(1, 0, 1).normalize();
            float yaw = (float) Math.atan2(dir.z, dir.x);
            for (int i = 1; i <= 12; i++) {
                Vec3 p = from.add(dir.scale(i * 1.2));
                l.addFreshEntity(new EvokerFangs(l, p.x, from.y, p.z, yaw, i, t.mob));
            }
            Effects.sound(l, t.mob, SoundEvents.EVOKER_CAST_SPELL, 1f, 0.8f);
        };
    }

    /** Meteore: brennende Bloecke fallen auf Spieler (nur Schaden, keine Bloecke). */
    public static Ability meteors(int cd, int count) {
        return t -> {
            List<ServerPlayer> ps = playersNear(t, 30);
            if (ps.isEmpty() || !t.ready("meteor", cd)) return;
            ServerLevel l = t.level();
            for (int i = 0; i < count; i++) {
                ServerPlayer p = ps.get(l.getRandom().nextInt(ps.size()));
                Vec3 at = p.position().add((l.getRandom().nextDouble() - 0.5) * 6, 0, (l.getRandom().nextDouble() - 0.5) * 6);
                Effects.ring(l, at, 2, ParticleTypes.FLAME, 24);
                dev.awakened.server.core.Tasks.later(25 + i * 5, () -> {
                    Effects.line(l, at.add(4, 18, 4), at, ParticleTypes.LAVA, 0.8);
                    Effects.burst(l, at, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
                    Effects.sound(l, p, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.7f);
                    for (ServerPlayer q : l.getPlayers(q -> q.position().distanceToSqr(at) < 9 && !dev.awakened.server.core.Vanilla.spared(t.mob, q))) {
                        q.hurtServer(l, l.damageSources().mobAttack(t.mob), (float) (5 + 2 * t.power()));
                        q.igniteForSeconds(4);
                    }
                });
            }
        };
    }

    /** Schild: unverwundbar, solange Diener leben (Phase 2+). */
    public static Ability minionShield(int fromPhase) {
        return new Ability() {
            @Override public void tick(Tracked t) {
                if (t.phase < fromPhase) return;
                boolean minions = !t.level().getEntitiesOfClass(Mob.class, t.mob.getBoundingBox().inflate(40),
                        m -> m.entityTags().contains("fs_minion:" + t.mob.getUUID())).isEmpty();
                t.mem.put("shield", minions);
                if (minions && t.age % 10 == 0) Effects.ring(t.level(), t.mob.position().add(0, 1, 0), 1.6, ParticleTypes.END_ROD, 16);
            }
        };
    }

    /** Verfolgt Ziel durch Waende nicht: einfache Hilfe gegen Haengenbleiben. */
    public static Ability unstuck() {
        return t -> {
            LivingEntity tg = t.target();
            if (tg == null || t.age % 100 != 0) return;
            Vec3 last = (Vec3) t.mem.get("lastPos");
            t.mem.put("lastPos", t.mob.position());
            if (last != null && last.distanceToSqr(t.mob.position()) < 1 && t.mob.distanceTo(tg) > 6) {
                Vec3 p = tg.position().add((t.level().getRandom().nextDouble() - 0.5) * 4, 0, (t.level().getRandom().nextDouble() - 0.5) * 4);
                t.mob.teleportTo(p.x, tg.getY(), p.z);
                Effects.burst(t.level(), t.mob.position(), ParticleTypes.PORTAL, 30, 0.5, 0.3);
            }
        };
    }

    /** Haelt neutrale Mobs (Enderman, Eisbaer, Wolf ...) auf den naechsten Spieler angesetzt. */
    public static Ability aggro(double range) {
        return t -> {
            if (t.age % 20 != 0) return;
            LivingEntity cur = t.mob.getTarget();
            if (cur instanceof ServerPlayer p && p.isAlive() && !p.isCreative() && !p.isSpectator()) return;
            ServerPlayer best = null;
            double bd = range * range;
            for (ServerPlayer p : playersNear(t, range)) {
                double d = p.distanceToSqr(t.mob);
                if (d < bd) { bd = d; best = p; }
            }
            if (best != null) t.mob.setTarget(best);
        };
    }

    /** Hilfsfunktion fuer Spezialfaelle. */
    public static AABB around(Tracked t, double r) { return t.mob.getBoundingBox().inflate(r); }
}
