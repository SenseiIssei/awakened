package dev.awakened.server.bloodmoon;

import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.mixin.MobAccess;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Gemeinsame Helfer: sichere Spawnplaetze, Rang aus Spielerlevel, eigene Faehigkeiten. */
final class Kit {
    private Kit() {}

    static final int BLOOD_RED = 0x9E1010;

    /** Gefaerbtes Lederteil (Blutmond-Ruestung). */
    static ItemStack red(Item leather) {
        ItemStack s = new ItemStack(leather);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(BLOOD_RED));
        return s;
    }

    /** Ueberlebende Spieler (keine Zuschauer, kein Kreativ). */
    static boolean fighter(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !dev.awakened.server.core.Vanilla.is(p);
    }

    /** Durchschnittslevel der Spieler im Umkreis (mindestens 1). */
    static int avgLevel(List<ServerPlayer> players) {
        if (players.isEmpty()) return 1;
        long sum = 0;
        for (ServerPlayer p : players) sum += Math.max(1, Store.get(p).level);
        return (int) Math.round((double) sum / players.size());
    }

    static Rank rankNear(ServerLevel l, Vec3 at, double radius) {
        List<ServerPlayer> ps = l.getPlayers(p -> fighter(p) && p.position().distanceToSqr(at) < radius * radius);
        return Rank.forLevel(avgLevel(ps));
    }

    /**
     * Sucht einen Platz im Abstand minD..maxD um den Spieler: fester Boden,
     * genug Luft fuer die (skalierte) Groesse, keine Fluessigkeit, kein anderer
     * Spieler naeher als minD. `maxBlockLight` < 0 = Licht egal.
     */
    static BlockPos findSpot(ServerLevel l, ServerPlayer p, double minD, double maxD, EntityType<?> type, double scale, int maxBlockLight, RandomSource r) {
        boolean surface = l.canSeeSky(p.blockPosition().above());
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = minD + r.nextDouble() * (maxD - minD);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            BlockPos probe = BlockPos.containing(x, p.getY(), z);
            if (!l.isPositionEntityTicking(probe)) continue;
            if (surface) {
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (ok(l, pos, type, scale, maxBlockLight, minD)) return pos;
            } else {
                int py = p.getBlockY();
                for (int dy = 6; dy >= -6; dy--) {
                    BlockPos pos = new BlockPos(x, py + dy, z);
                    if (ok(l, pos, type, scale, maxBlockLight, minD)) return pos;
                }
            }
        }
        return null;
    }

    private static boolean ok(ServerLevel l, BlockPos pos, EntityType<?> type, double scale, int maxBlockLight, double minD) {
        if (pos.getY() <= l.getMinY() + 1 || pos.getY() >= l.getMaxY() - 4) return false;
        BlockState below = l.getBlockState(pos.below());
        if (!below.isFaceSturdy(l, pos.below(), Direction.UP)) return false;
        if (!l.getFluidState(pos).isEmpty() || !l.getFluidState(pos.below()).isEmpty()) return false;
        EntityType<?> rule = type == net.minecraft.world.entity.EntityTypes.DROWNED ? net.minecraft.world.entity.EntityTypes.ZOMBIE : type;
        if (!SpawnPlacements.isSpawnPositionOk(rule, l, pos)) return false;
        if (maxBlockLight >= 0 && l.getBrightness(LightLayer.BLOCK, pos) > maxBlockLight) return false;
        EntityDimensions dim = type.getDimensions();
        double w = Math.max(0.6, dim.width() * scale) / 2, h = Math.max(1, dim.height() * scale);
        AABB box = new AABB(pos.getX() + 0.5 - w, pos.getY() + 0.01, pos.getZ() + 0.5 - w, pos.getX() + 0.5 + w, pos.getY() + h, pos.getZ() + 0.5 + w);
        if (!l.noCollision(box)) return false;
        if (l.containsAnyLiquid(box)) return false;
        Vec3 c = Vec3.atBottomCenterOf(pos);
        for (ServerPlayer q : l.players()) if (q.position().distanceToSqr(c) < minD * minD) return false;
        return true;
    }

    /** Entfernt Ziele, die Bloecke veraendern oder ungewollt explodieren lassen (auch nach Neuladen noetig). */
    static void fixGoals(Mob m) {
        if (m instanceof Creeper) {
            ((MobAccess) m).fs$goals().removeAllGoals(g -> g instanceof SwellGoal);
        }
        if (m instanceof Enderman) {
            ((MobAccess) m).fs$goals().removeAllGoals(g -> {
                String n = g.getClass().getSimpleName();
                return n.contains("TakeBlock") || n.contains("LeaveBlock") || n.contains("FreezeWhenLookedAt");
            });
        }
    }

    /** Huckepack-Reiter und Mitreiter entfernen (Spinnenjockey, Huhnjockey aus finalizeSpawn). */
    static void noJockey(Mob m) {
        for (Entity e : new ArrayList<>(m.getPassengers())) e.discard();
        Entity v = m.getVehicle();
        if (v != null) { m.stopRiding(); if (!(v instanceof net.minecraft.world.entity.player.Player)) v.discard(); }
    }

    // ------------------------------------------------------------ Faehigkeiten

    /** Faehigkeit erst ab einer Phase. */
    static Ability from(int phase, Ability a) {
        return new Ability() {
            @Override public void tick(Tracked t) { if (t.phase >= phase) a.tick(t); }
            @Override public void phase(Tracked t, int p) { a.phase(t, p); }
        };
    }

    /**
     * Explosion ohne Blockschaden: nur Partikel, Sound, Schaden und Rueckstoss
     * an Spielern. Es wird nie eine echte Explosion ausgeloest.
     */
    static void blast(ServerLevel l, Mob src, Vec3 c, double radius, double damage) {
        Effects.burst(l, c, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
        Effects.burst(l, c, ParticleTypes.EXPLOSION, 8, radius / 3, 0);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 0.8f);
        for (ServerPlayer p : l.getPlayers(p -> fighter(p) && p.position().distanceToSqr(c) < radius * radius)) {
            double f = 1 - Math.sqrt(p.position().distanceToSqr(c)) / radius;
            p.hurtServer(l, l.damageSources().mobAttack(src), (float) (damage * (0.4 + 0.6 * f)));
            Vec3 v = p.position().subtract(c).normalize().scale(0.8 + f).add(0, 0.5, 0);
            p.setDeltaMovement(v);
            p.needsSync = true;
        }
    }

    /** Mini-Creeper: zuendet nahe am Ziel und zerfaellt in einer harmlosen (blockschonenden) Explosion. */
    static Ability miniFuse() {
        return t -> {
            LivingEntity tg = t.target();
            if (t.mem.containsKey("fuse")) {
                long start = (long) t.mem.get("fuse");
                if (t.age % 4 == 0) Effects.burst(t.level(), t.mob.position().add(0, 0.6, 0), ParticleTypes.SMOKE, 4, 0.2, 0.01);
                if (t.age - start >= 28) {
                    blast(t.level(), t.mob, t.mob.position().add(0, 0.5, 0), 3.2, 3 + 1.5 * t.power());
                    t.mob.discard();
                }
                return;
            }
            if (tg != null && t.mob.distanceTo(tg) < 2.6) {
                t.mem.put("fuse", t.age);
                Effects.sound(t.level(), t.mob, SoundEvents.CREEPER_PRIMED, 1f, 1.4f);
            }
        };
    }

    /** Titan-Zuendung: lange Vorwarnung, dann grosse Druckwelle ohne Blockschaden. */
    static Ability titanFuse(int cd) {
        return t -> {
            if (t.mem.containsKey("tfuse")) {
                long start = (long) t.mem.get("tfuse");
                long k = t.age - start;
                if (k % 5 == 0) {
                    Effects.ring(t.level(), t.mob.position(), 2 + k / 10.0, ParticleTypes.SMOKE, 30);
                    Effects.burst(t.level(), t.mob.position().add(0, 2, 0), ParticleTypes.FLAME, 6, 1, 0.02);
                }
                if (k >= 50) {
                    t.mem.remove("tfuse");
                    blast(t.level(), t.mob, t.mob.position().add(0, 1, 0), 8, 6 + 2.5 * t.power());
                }
                return;
            }
            if (t.targetPlayer() == null || t.mob.distanceTo(t.targetPlayer()) > 10 || !t.ready("tfuse", cd)) return;
            t.mem.put("tfuse", t.age);
            t.mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 55, 0));
            t.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 55, 3));
            Effects.sound(t.level(), t.mob, SoundEvents.CREEPER_PRIMED, 2f, 0.5f);
        };
    }

    /** Erstes Ziel nach dem Spawnen festhalten, damit Bosse sofort angreifen. */
    static Ability hunt() {
        return t -> {
            if (t.age % 40 != 0 || t.target() != null) return;
            ServerPlayer best = null;
            double bd = 48 * 48;
            for (ServerPlayer p : t.level().players()) {
                if (!fighter(p)) continue;
                double d = p.distanceToSqr(t.mob);
                if (d < bd) { bd = d; best = p; }
            }
            if (best != null) t.mob.setTarget(best);
        };
    }
}
