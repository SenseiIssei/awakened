package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Getragene Verzauberungen, die dauernd etwas tun: Doppelsprung, Gaenge,
 * Splitter, Runenkreis, Irrlicht, Titan, Sturmreiter. Laeuft jeden Tick aus
 * Walkers; Gegner werden nur selten und nur im kleinen Umkreis gesucht, und
 * Auren treffen nur Feindseliges, nie Vieh.
 */
public final class Auras {
    private Auras() {}

    public static final Identifier GEARS = id("ench_gears"), TITAN_SCALE = id("ench_titan_scale"), DRUNK = id("ench_drunk");
    private static final int CIRCLE = 40, ANCHOR = 30;

    private static Identifier id(String s) { return Identifier.fromNamespaceAndPath(Awakened.ID, s); }

    /** Irrlicht: nur beim Client gesetztes Licht. */
    private static final Map<UUID, BlockPos> LIGHT = new HashMap<>();

    static void tick(ServerPlayer p, EnumMap<Ench, Integer> m) {
        PState s = PState.of(p);
        boolean shift = p.isShiftKeyDown(), tap = shift && !s.shift, let = !shift && s.shift;
        s.shift = shift;
        boolean jump = p.getLastClientInput().jump(), jumped = jump && !s.jump;
        s.jump = jump;
        boolean ground = p.onGround();
        s.air = ground ? 0 : s.air + 1;
        if (ground) s.jumpUsed = false;
        Vec3 now = p.position();
        double step = s.last == null ? 0 : now.subtract(s.last).horizontalDistance();
        s.still = s.last != null && now.distanceToSqr(s.last) < 4e-4 ? s.still + 1 : 0;
        s.last = now;
        if (tap) {
            s.taps[2] = s.taps[1];
            s.taps[1] = s.taps[0];
            s.taps[0] = Tasks.tick;
        }
        if (s.until(Ench.TITAN) || p.getAttribute(Attributes.SCALE) != null && p.getAttribute(Attributes.SCALE).hasModifier(TITAN_SCALE)) titanTick(p, s, step);
        if (m.isEmpty()) {
            if (Tasks.tick % 10 == 0) off(p, s, m);
            return;
        }
        ServerLevel l = p.level();
        int v;

        if ((v = m.getOrDefault(Ench.SPRINGS, 0)) > 0 && jumped && s.air >= 3 && !s.jumpUsed && l.dimension() != dev.awakened.server.core.Instances.DUNGEON && freeAir(p)) doubleJump(p, v);
        if (tap) {
            if (m.containsKey(Ench.GHOST_STEED) && Tasks.tick - s.taps[2] <= 24 && s.taps[2] > 0) {
                s.taps[0] = s.taps[1] = s.taps[2] = 0;
                Summons.steed(p);
            }
            if ((v = m.getOrDefault(Ench.SHADOW_STEP, 0)) > 0 && s.taps[1] > 0 && Tasks.tick - s.taps[1] <= 10) shadowStep(p, v);
            if ((v = m.getOrDefault(Ench.STORM_RIDER, 0)) > 0 && p.isFallFlying()) gust(p, v);
        }
        gears(p, s, m.getOrDefault(Ench.GEARS, 0), step);
        Passive.modifier(p, p.getAttribute(Attributes.ATTACK_DAMAGE), DRUNK, 0.05 * m.getOrDefault(Ench.DRUNK, 0), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if ((v = m.getOrDefault(Ench.SPRINTER, 0)) > 0) {
            s.running = p.isSprinting() ? s.running + 1 : 0;
            if (s.running >= 40 && Tasks.tick % 15 == 0) whirl(l, p, v);
        }
        if ((v = m.getOrDefault(Ench.BULWARK, 0)) > 0) bulwark(l, p, s, v, shift, let);
        if (m.containsKey(Ench.AQUATIC) && p.isEyeInFluid(FluidTags.WATER)) bubble(l, p);
        if ((v = m.getOrDefault(Ench.FROST_STEP, 0)) > 0 && ground && step > 0.05 && Tasks.tick % 8 == 0) frostTrail(l, p, v);
        runeCircle(l, p, s, m.getOrDefault(Ench.RUNE_CIRCLE, 0));
        if ((v = m.getOrDefault(Ench.STORM_RIDER, 0)) > 0 && p.isFallFlying()) rider(l, p, v);

        if (Tasks.tick % 5 == 0 && (v = m.getOrDefault(Ench.STEADY, 0)) > 0) steady(l, p, s, v);
        if ((Tasks.tick + p.getId()) % 10 == 0) tenth(l, p, s, m);
    }

    /** Alle 10 Ticks. */
    private static void tenth(ServerLevel l, ServerPlayer p, PState s, EnumMap<Ench, Integer> m) {
        off(p, s, m);
        int v;
        if (m.containsKey(Ench.GLOWING)) wisp(l, p);
        if ((v = m.getOrDefault(Ench.ARMORED, 0)) > 0) {
            if (s.get(Ench.ARMORED) < Aegis.shardMax(Ench.ARMORED, v) && !s.until(Ench.ARMORED)) {
                s.set(Ench.ARMORED, s.get(Ench.ARMORED) + 1);
                s.t(Ench.ARMORED, Tasks.tick + 160);
                Fx.snd(l, p.position(), SoundEvents.ARMOR_EQUIP_CHAIN, 0.4f, 1.6f);
            }
            show(p, s, Ench.ARMORED, Items.IRON_SWORD, Aegis.shardMax(Ench.ARMORED, v), 1.0, 0.9, 0.07, 0.5f);
        }
        if (m.containsKey(Ench.OBSIDIAN_SHIELD)) show(p, s, Ench.OBSIDIAN_SHIELD, Items.OBSIDIAN, 3, 1.2, 0.6, -0.06, 0.3f);
        if ((v = m.getOrDefault(Ench.STORM_HEART, 0)) > 0) {
            show(p, s, Ench.STORM_HEART, Items.PRISMARINE_CRYSTALS, Aegis.shardMax(Ench.STORM_HEART, v), 1.3, 1.5, 0.12, 0.45f);
            if (s.get(Ench.STORM_HEART) > 0 && Tasks.tick - s.t(Ench.STORM_HEART) >= 30) stormHeart(l, p, s, v);
        }
        if (m.containsKey(Ench.GODLY_OVERLOAD) && !s.until(Ench.GODLY_OVERLOAD)) Fx.ring(l, p.position().add(0, p.getBbHeight() + 0.35, 0), 0.35, Fx.dust(0xFFE070, 0.6f), 8);
        if (m.containsKey(Ench.OVERLOAD)) {
            if (p.getHealth() >= p.getMaxHealth() - 0.01f && s.get(Ench.OVERLOAD) == 0 && Combat.ready(p, "overcharge", 100)) s.set(Ench.OVERLOAD, 1);
            if (s.get(Ench.OVERLOAD) > 0) Fx.at(l, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 2, 0.4, 0.05);
        }
        if (m.containsKey(Ench.BERSERK) && p.getHealth() < p.getMaxHealth() * 0.5f) {
            Fx.at(l, Fx.dust(0xD01010, 1.2f), p.position().add(0, 1, 0), 5, 0.4, 0);
            if (Combat.ready(p, "heartbeat", 30)) Fx.snd(l, p.position(), SoundEvents.WARDEN_HEARTBEAT, 0.6f, 1.4f);
        }
        if ((v = m.getOrDefault(Ench.ETERNAL_WINTER, 0)) > 0 && Combat.free(p, "winter")) winter(l, p, s, v);
        if (m.containsKey(Ench.MAGNET) && !p.isShiftKeyDown() && Combat.free(p, "pole")) pole(l, p, m.get(Ench.MAGNET));
    }

    /** Was abgelegt wurde, verliert Ladungen und Modifier. */
    private static void off(ServerPlayer p, PState s, EnumMap<Ench, Integer> m) {
        for (Ench e : new Ench[]{Ench.ARMORED, Ench.OBSIDIAN_SHIELD, Ench.STORM_HEART, Ench.OVERLOAD, Ench.SOUL_SIPHON, Ench.RUNE_CIRCLE}) {
            if (s.get(e) > 0 && !m.containsKey(e)) s.set(e, 0);
        }
        if (!m.containsKey(Ench.BULWARK)) s.take(Ench.BULWARK);
        if (!m.containsKey(Ench.GEARS)) gears(p, s, 0, 0);
        if (!m.containsKey(Ench.DRUNK)) Passive.modifier(p, p.getAttribute(Attributes.ATTACK_DAMAGE), DRUNK, 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (!m.containsKey(Ench.STEADY)) Passive.modifier(p, p.getAttribute(Attributes.KNOCKBACK_RESISTANCE), Passive.STEADY, 0, AttributeModifier.Operation.ADD_VALUE);
        if (!m.containsKey(Ench.GLOWING)) dark(p);
    }

    /** Kreisende Teile an den Stand der Ladung angleichen. Nummern sind immer lueckenlos 0..n-1. */
    private static void show(ServerPlayer p, PState s, Ench e, Item look, int max, double r, double h, double speed, float scale) {
        int n = s.get(e), have = Deko.count(p.getUUID(), e);
        for (int i = have; i < n; i++) {
            int id = i;
            Deko.D d = Deko.orbit(p, e, new ItemStack(look), i, max, r, h, speed, scale, 72000, q -> PState.of(p).get(e) > id);
            if (d == null) return;
        }
    }

    /** Feindselig: Monster, eigene Mobs oder was den Spieler angreift. */
    private static List<LivingEntity> hostile(ServerLevel l, ServerPlayer p, Vec3 c, double r) {
        List<LivingEntity> list = Combat.around(l, c, r, p);
        list.removeIf(e -> !Arrows.hostile(e, p));
        return list;
    }

    // ---------------------------------------------------------------- Schuhe

    private static boolean freeAir(ServerPlayer p) {
        return !p.isPassenger() && !p.getAbilities().mayfly && !p.isFallFlying() && !p.isInWater() && !p.isInLava() && !p.onClimbable();
    }

    /** Doppelsprung mit Druckwelle (Tests rufen ihn direkt). */
    public static void doubleJump(ServerPlayer p, int lv) {
        PState s = PState.of(p);
        s.jumpUsed = true;
        Procs.hit(p, Ench.SPRINGS);
        ServerLevel l = p.level();
        Vec3 k = p.getKnownMovement(), c = p.position();
        Strikes.launch(p, new Vec3(k.x * 1.15, 0.5 + 0.08 * lv, k.z * 1.15));
        Fx.ring(l, c.add(0, 0.1, 0), 0.8, ParticleTypes.CLOUD, 16);
        Fx.ring(l, c.add(0, 0.1, 0), 1.5 + 0.4 * lv, ParticleTypes.SMALL_GUST, 12);
        Fx.snd(l, c, SoundEvents.BREEZE_JUMP, 0.8f, 1.2f);
        for (LivingEntity e : hostile(l, p, c, 1.8 + 0.5 * lv)) {
            Combat.zap(l, p, e, 0.5f + 0.5f * lv);
            Strikes.push(e, c, 0.5, 0.2);
        }
    }

    private static void gears(ServerPlayer p, PState s, int lv, double step) {
        int before = s.gear;
        if (lv <= 0) s.gear = 0;
        else if (p.isPassenger() || step < 0.08 && s.still > 4) s.gear = 0;
        else if (step >= 0.08 && s.gear < lv && Combat.ready(p, "gear", 30)) s.gear++;
        ServerLevel l = p.level();
        if (s.gear > before) {
            Fx.snd(l, p.position(), SoundEvents.COPPER_BULB_TURN_ON, 0.8f, 0.7f + 0.2f * s.gear);
            Fx.at(l, ParticleTypes.WAX_ON, p.position().add(0, 0.2, 0), 6 + 4 * s.gear, 0.3, 0.1);
        }
        Passive.modifier(p, p.getAttribute(Attributes.MOVEMENT_SPEED), GEARS, 0.07 * s.gear, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (lv <= 0 || s.gear < lv || Tasks.tick % 3 != 0) return;
        if (Tasks.tick % 6 == 0) Fx.at(l, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 0.1, 0), 3, 0.2, 0.05);
        for (LivingEntity e : hostile(l, p, p.position(), 1.6)) {
            Procs.hit(p, Ench.GEARS);
            s.gear = 0;
            Combat.zap(l, p, e, 1 + 1.2f * lv);
            Strikes.push(e, p.position(), 0.7 + 0.1 * lv, 0.3);
            Fx.snd(l, p.position(), SoundEvents.GOAT_RAM_IMPACT, 1f, 1f);
            Fx.at(l, ParticleTypes.CRIT, Fx.mid(e), 12, 0.3, 0.2);
            break;
        }
    }

    private static void frostTrail(ServerLevel l, ServerPlayer p, int lv) {
        Vec3 c = p.position();
        Procs.hit(p, Ench.FROST_STEP);
        Zones.add(l, p, Ench.FROST_STEP, c, 1.2, 30 + 15 * lv, 10, z -> {
            Fx.at(l, ParticleTypes.SNOWFLAKE, z.pos.add(0, 0.1, 0), 4, 0.5, 0.005);
            Fx.at(l, Fx.dust(0xDDF4FF, 1.2f), z.pos.add(0, 0.05, 0), 4, 0.5, 0);
        }, (z, e) -> {
            if (!Arrows.hostile(e, p)) return;
            e.setTicksFrozen(Math.min(180, e.getTicksFrozen() + 50));
            if (!Strikes.boss(e)) e.setDeltaMovement(e.getDeltaMovement().multiply(0.35, 1, 0.35));
            Fx.at(l, ParticleTypes.SNOWFLAKE, Fx.mid(e), 6, 0.3, 0.02);
        });
    }

    /** Hinter den naechsten Gegner im Blick treten. */
    private static void shadowStep(ServerPlayer p, int lv) {
        if (p.isPassenger() || !p.isAlive() || !Combat.free(p, "shadow")) return;
        ServerLevel l = p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double bd = 0.75;
        for (LivingEntity e : Combat.around(l, p.position(), 6 + 2 * lv, p)) {
            double dot = Fx.mid(e).subtract(eye).normalize().dot(look);
            if (dot > bd && p.hasLineOfSight(e)) { bd = dot; best = e; }
        }
        if (best == null) return;
        Vec3 back = best.position().subtract(p.position()).multiply(1, 0, 1);
        back = back.lengthSqr() < 1e-4 ? Fx.flat(p) : back.normalize();
        Vec3 want = best.position().add(back.scale(1.2 + best.getBbWidth() * 0.5)).add(0, 0.35, 0);
        Vec3 spot = Arrows.safeSpot(p, l, want);
        if (spot == null || !Arrows.clear(l, Fx.mid(best), want, p) || !floor(l, spot)) return;
        Combat.ready(p, "shadow", 20 * (10 - 2 * lv));
        Procs.hit(p, Ench.SHADOW_STEP);
        Vec3 from = p.position();
        LivingEntity target = best;
        Fx.at(l, ParticleTypes.LARGE_SMOKE, from.add(0, 1, 0), 30, 0.3, 0.02);
        Fx.at(l, Fx.dust(0x150A20, 1.8f), from.add(0, 1, 0), 30, 0.35, 0);
        Vec3 d = Fx.mid(target).subtract(spot.add(0, p.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        p.teleportTo(l, spot.x, spot.y, spot.z, Set.of(), yaw, pitch, true);
        p.resetFallDistance();
        Fx.at(l, ParticleTypes.LARGE_SMOKE, spot.add(0, 1, 0), 20, 0.3, 0.02);
        Fx.snd(l, spot, SoundEvents.ENDERMAN_TELEPORT, 0.7f, 0.6f);
        Tasks.later(1, () -> {
            Combat.zap(l, p, target, 1 + lv);
            Hold.bind(p, target, Hold.Style.DAZE, 10 + 3 * lv, null);
        });
    }

    /** Fester Boden hoechstens zwei Bloecke tiefer? */
    private static boolean floor(ServerLevel l, Vec3 spot) {
        for (int i = 0; i <= 2; i++) if (!Combat.open(l, spot.add(0, -0.1 - i, 0))) return true;
        return false;
    }

    private static void winter(ServerLevel l, ServerPlayer p, PState s, int lv) {
        List<LivingEntity> near = hostile(l, p, p.position(), 5);
        if (near.isEmpty()) { Combat.ready(p, "winter", 20); return; }
        Combat.ready(p, "winter", 60);
        Procs.hit(p, Ench.ETERNAL_WINTER);
        boolean freeze = s.charged(Ench.ETERNAL_WINTER, 3);
        Vec3 c = p.position();
        Fx.times(1, 2, 5, i -> {
            Fx.ring(l, c.add(0, 0.2 + 0.3 * i, 0), 1 + i, ParticleTypes.SNOWFLAKE, 16 + 8 * i);
            Fx.at(l, Fx.dust(0xE8F8FF, 1.6f), c.add(0, 1, 0), 10, 2, 0);
        });
        Fx.snd(l, c, freeze ? SoundEvents.PLAYER_HURT_FREEZE : SoundEvents.POWDER_SNOW_BREAK, 1.2f, 0.6f);
        for (LivingEntity e : near) {
            Combat.zap(l, p, e, 0.7f + 0.6f * lv);
            e.setTicksFrozen(Math.min(200, e.getTicksFrozen() + 60));
            if (freeze) Hold.bind(p, e, Hold.Style.ICE, 10 + 5 * lv, null);
        }
    }

    /** Magnet: alle paar Sekunden ein Ruck an Gegnern mit Ruestung. */
    private static void pole(ServerLevel l, ServerPlayer p, int lv) {
        Combat.ready(p, "pole", 100);
        for (LivingEntity e : hostile(l, p, p.position(), 3 + 1.5 * lv)) {
            if (e.getArmorValue() <= 0 || Strikes.boss(e) || e.distanceToSqr(p) < 4) continue;
            Procs.hit(p, Ench.MAGNET);
            Effects.line(l, Fx.mid(e), p.position().add(0, 0.3, 0), ParticleTypes.ELECTRIC_SPARK, 0.35);
            Fx.snd(l, e.position(), SoundEvents.LODESTONE_COMPASS_LOCK, 0.8f, 0.8f);
            Vec3 d = p.position().subtract(e.position()).normalize().scale(0.35 * (1 - Math.min(1, Strikes.kbResist(e))));
            Strikes.move(e, d.add(0, 0.12, 0));
        }
    }

    // ---------------------------------------------------------------- Hose

    private static void whirl(ServerLevel l, ServerPlayer p, int lv) {
        Procs.hit(p, Ench.SPRINTER);
        Vec3 c = p.position().subtract(Fx.flat(p).scale(1.2));
        Zones.add(l, p, Ench.SPRINTER, c, 1.5, 30 + 10 * lv, 10, z -> Fx.helix(l, z.pos, 0.9, 2, ParticleTypes.CLOUD, 10, z.age * 0.4), (z, e) -> {
            if (!Arrows.hostile(e, p)) return;
            Combat.zap(l, p, e, 0.3f + 0.2f * lv);
            Strikes.push(e, z.pos, 0.25, 0.4);
        });
    }

    private static void steady(ServerLevel l, ServerPlayer p, PState s, int lv) {
        boolean on = s.still >= ANCHOR;
        Passive.modifier(p, p.getAttribute(Attributes.KNOCKBACK_RESISTANCE), Passive.STEADY, on ? 1 : 0.1 * lv, AttributeModifier.Operation.ADD_VALUE);
        if (on && Tasks.tick % 20 == 0) Fx.ring(l, p.position().add(0, 0.1, 0), 0.6, Fx.crack(Blocks.STONE), 10);
    }

    static boolean circle(PState s) { return s.get(Ench.RUNE_CIRCLE) > 0; }

    private static void runeCircle(ServerLevel l, ServerPlayer p, PState s, int lv) {
        boolean on = lv > 0 && s.still >= CIRCLE && p.onGround();
        if (!on) { if (circle(s)) s.set(Ench.RUNE_CIRCLE, 0); return; }
        if (!circle(s)) {
            s.set(Ench.RUNE_CIRCLE, 1);
            Procs.hit(p, Ench.RUNE_CIRCLE);
            Fx.snd(l, p.position(), SoundEvents.BEACON_ACTIVATE, 0.5f, 1.6f);
        }
        if (s.still % 20 != 0) return;
        Vec3 c = p.position().add(0, 0.1, 0);
        Fx.ring(l, c, 3, Fx.dust(0x7CD0FF, 1f), 40);
        Fx.star(l, c, 2.8, 5 + lv % 2 * 2, Fx.dust(0xB58CFF, 0.8f), 0.3);
        Fx.ring(l, c, 1, ParticleTypes.ENCHANT, 16);
        for (LivingEntity e : hostile(l, p, p.position(), 3.2)) {
            Fx.pillar(l, e.position(), 1.6, Fx.dust(0xB58CFF, 1f), 0.25);
            Combat.zap(l, p, e, 0.5f + 0.5f * lv);
        }
    }

    private static void bulwark(ServerLevel l, ServerPlayer p, PState s, int lv, boolean shift, boolean let) {
        if (shift && Deko.count(p.getUUID(), Ench.BULWARK) == 0 && Tasks.tick % 5 == 0) {
            for (int i = -1; i <= 1; i++) {
                float a = i * 0.75f;
                Deko.item(l, p, Ench.BULWARK, new ItemStack(Items.SHIELD), wall(p, a), 0.9f, 72000, true, d -> {
                    if (!p.isShiftKeyDown() || Worn.lvl(p, Ench.BULWARK) <= 0) return false;
                    if (d.age % 2 == 0) {
                        d.to(wall(p, a));
                        d.turn(p.getYRot());
                    }
                    return true;
                });
            }
        }
        if (!let) return;
        float f = s.take(Ench.BULWARK);
        if (f < 1) return;
        Vec3 c = p.position().add(0, 1, 0), dir = Fx.flat(p);
        Fx.snd(l, c, SoundEvents.SHIELD_BREAK, 0.8f, 0.6f);
        for (int i = 1; i <= 3; i++) Fx.crescent(l, c.add(dir.scale(i)), dir, 1 + 0.3 * i, Fx.dust(0xD8E8FF, 1.3f), 16);
        for (LivingEntity e : Combat.around(l, c, 4, p)) {
            if (e.position().subtract(p.position()).normalize().dot(dir) < 0.3) continue;
            Combat.zap(l, p, e, 1 + f * 0.5f);
            Strikes.push(e, p.position(), 0.6 + 0.1 * lv, 0.25);
        }
    }

    private static Vec3 wall(ServerPlayer p, float a) { return p.position().add(Fx.flat(p).yRot(a).scale(1.1)).add(0, 0.9, 0); }

    // ---------------------------------------------------------------- Helm

    private static void bubble(ServerLevel l, ServerPlayer p) {
        if (Tasks.tick % 10 == 0) {
            p.setAirSupply(p.getMaxAirSupply());
            Fx.sphere(l, p.getEyePosition(), 0.7, ParticleTypes.BUBBLE, 10);
        }
        if (p.isSwimming() && Combat.ready(p, "dolphin", 50)) {
            Procs.hit(p, Ench.AQUATIC);
            Strikes.launch(p, p.getLookAngle().scale(0.85));
            Fx.at(l, ParticleTypes.DOLPHIN, p.position(), 20, 0.4, 0.1);
            Fx.snd(l, p.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.8f, 1.4f);
        }
        if (Tasks.tick % 20 != 0 || !Combat.free(p, "bubble")) return;
        List<LivingEntity> near = hostile(l, p, p.position(), 4);
        if (near.isEmpty()) return;
        Combat.ready(p, "bubble", 100);
        Procs.hit(p, Ench.AQUATIC);
        Fx.sphere(l, p.position().add(0, 0.8, 0), 2.5, ParticleTypes.BUBBLE_POP, 60);
        Fx.snd(l, p.position(), SoundEvents.BUBBLE_POP, 1.4f, 0.6f);
        for (LivingEntity e : near) {
            Combat.zap(l, p, e, 2);
            Strikes.push(e, p.position(), 0.8, 0.2);
        }
    }

    /** Irrlicht: schwebende Fackel und ein Lichtblock, den nur dieser Client sieht. */
    private static void wisp(ServerLevel l, ServerPlayer p) {
        if (Deko.count(p.getUUID(), Ench.GLOWING) == 0) {
            Deko.item(l, p, Ench.GLOWING, new ItemStack(Items.GLOWSTONE), p.position().add(0, 2.1, 0), 0.22f, 72000, true, d -> {
                if (Worn.lvl(p, Ench.GLOWING) <= 0) return false;
                if (d.age % 3 == 0) {
                    Vec3 side = Fx.flat(p).yRot(1.2f).scale(0.9);
                    d.to(p.getX() + side.x, p.getY() + 1.9 + Math.sin(d.age * 0.1) * 0.15, p.getZ() + side.z);
                    d.turn(d.age * 6);
                }
                if (d.age % 12 == 0) Fx.at(l, ParticleTypes.END_ROD, d.pos(), 1, 0.05, 0.005);
                return true;
            });
        }
        BlockPos at = BlockPos.containing(p.getX(), p.getY() + 1.6, p.getZ()), old = LIGHT.get(p.getUUID());
        if (at.equals(old) && Tasks.tick % 40 >= 10) return;
        if (old != null && !old.equals(at)) dark(p);
        if (!l.getBlockState(at).isAir()) return;
        LIGHT.put(p.getUUID(), at);
        p.connection.send(new ClientboundBlockUpdatePacket(at, Blocks.LIGHT.defaultBlockState()));
        if (Tasks.tick % 40 >= 10) return;
        Procs.hit(p, Ench.GLOWING);
        // Was im Dunkeln lauert, verraet sich durch ein Glimmen.
        for (LivingEntity e : Combat.around(l, p.position(), 12, p)) {
            if (!(e instanceof Enemy) || l.getMaxLocalRawBrightness(e.blockPosition()) > 7) continue;
            Vec3 h = Fx.head(e);
            l.sendParticles(p, ParticleTypes.GLOW, true, true, h.x, h.y, h.z, 3, 0.1, 0.1, 0.1, 0);
        }
    }

    /** Wo leuchtet das Irrlicht gerade? (fuer Tests) */
    public static BlockPos light(UUID id) { return LIGHT.get(id); }

    private static void dark(ServerPlayer p) {
        BlockPos old = LIGHT.remove(p.getUUID());
        if (old != null && p.connection != null && p.level().isLoaded(old)) p.connection.send(new ClientboundBlockUpdatePacket(p.level(), old));
    }

    // ---------------------------------------------------------------- Brust

    private static void stormHeart(ServerLevel l, ServerPlayer p, PState s, int lv) {
        LivingEntity t = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : hostile(l, p, p.position(), 6)) {
            double d = e.distanceToSqr(p);
            if (d < bd) { bd = d; t = e; }
        }
        if (t == null) return;
        s.t(Ench.STORM_HEART, Tasks.tick);
        s.set(Ench.STORM_HEART, s.get(Ench.STORM_HEART) - 1);
        Procs.hit(p, Ench.STORM_HEART);
        Fx.arc(l, p.position().add(0, 1.5, 0), Fx.mid(t), 0x9AF0FF);
        Fx.snd(l, t.position(), SoundEvents.TRIDENT_THUNDER, 0.3f, 1.8f);
        Combat.zap(l, p, t, 1.5f + 0.8f * lv);
    }

    /** Titan: sechs Sekunden gross, jeder Schritt bebt. Nur so gross, wie Platz ist. */
    static void titan(ServerPlayer p, int lv) {
        ServerLevel l = p.level();
        PState s = PState.of(p);
        s.t(Ench.TITAN, Tasks.tick + 120);
        Procs.hit(p, Ench.TITAN);
        double k = 0.2 * lv;
        AABB box = p.getBoundingBox();
        AABB big = box.inflate(box.getXsize() * k * 0.5, 0, box.getZsize() * k * 0.5).expandTowards(0, box.getYsize() * k, 0).move(0, 0.02, 0);
        if (!p.isPassenger() && l.noCollision(p, big)) Passive.modifier(p, p.getAttribute(Attributes.SCALE), TITAN_SCALE, k, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        for (int i = 0; i < 3; i++) Deko.orbit(p, Ench.TITAN, new ItemStack(Items.COBBLESTONE), i, 3, 1.5, 0.7, 0.05, 0.35f, 120, d -> true);
        Fx.ring(l, p.position().add(0, 0.2, 0), 2, Fx.pillarDust(Blocks.STONE), 30);
        Fx.snd(l, p.position(), SoundEvents.RAVAGER_STUNNED, 1f, 0.6f);
        Msg.actionbar(p, Msg.t("Titan!", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
    }

    private static void titanTick(ServerPlayer p, PState s, double step) {
        if (!s.until(Ench.TITAN) || !p.isAlive()) {
            Passive.modifier(p, p.getAttribute(Attributes.SCALE), TITAN_SCALE, 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            return;
        }
        if (step < 0.05 || !p.onGround() || Tasks.tick % 8 != 0) return;
        ServerLevel l = p.level();
        Vec3 c = p.position();
        Fx.ring(l, c.add(0, 0.1, 0), 1.6, Fx.crack(Blocks.STONE), 14);
        Fx.snd(l, c, SoundEvents.RAVAGER_STEP, 1f, 0.6f);
        for (LivingEntity e : hostile(l, p, c, 2.8)) {
            Combat.zap(l, p, e, 1);
            Strikes.push(e, c, 0.2, 0.25);
        }
    }

    // ---------------------------------------------------------------- Elytra

    private static void gust(ServerPlayer p, int lv) {
        if (!Combat.ready(p, "gust", 20 * (7 - lv))) return;
        Procs.hit(p, Ench.STORM_RIDER);
        ServerLevel l = p.level();
        Vec3 c = p.position(), dir = p.getLookAngle();
        Strikes.launch(p, p.getKnownMovement().scale(0.4).add(dir.scale(1.1 + 0.25 * lv)));
        Fx.ring(l, c, 1.5, ParticleTypes.CLOUD, 20);
        Fx.at(l, ParticleTypes.GUST, c.subtract(dir), 2, 0.3, 0);
        Fx.snd(l, c, SoundEvents.BREEZE_SHOOT, 1f, 0.8f);
        Fx.snd(l, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.3f, 1.8f);
        strike(l, p, 6, 2 + lv);
    }

    private static void rider(ServerLevel l, ServerPlayer p, int lv) {
        if (Tasks.tick % 2 == 0) Fx.at(l, ParticleTypes.ELECTRIC_SPARK, p.position(), 2, 0.6, 0.02);
        if ((Tasks.tick + p.getId()) % 20 == 0) strike(l, p, 6, 1 + 0.5f * lv);
    }

    private static void strike(ServerLevel l, ServerPlayer p, double r, float dmg) {
        Vec3 c = p.position().add(0, -3, 0);
        int n = 0;
        for (LivingEntity e : hostile(l, p, c, r)) {
            if (n++ >= 3) return;
            Fx.arc(l, p.position(), Fx.mid(e), 0xBFE8FF);
            Combat.zap(l, p, e, dmg);
        }
    }

    static void forget(UUID id) { LIGHT.remove(id); }
}
