package dev.awakened.server.gear;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Foes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Passive Faehigkeiten der Waffen. Eigener Schaden kommt immer erst im naechsten Takt. */
final class WeaponFx {
    private WeaponFx() {}

    /** Zusaetzlicher Schadensanteil dieses Treffers (0.2 = +20 %), ohne Nebenwirkungen. */
    static double bonus(ServerPlayer p, GearState st, GearItem g, LivingEntity v, boolean ranged) {
        double hp = v.getHealth() / Math.max(1f, v.getMaxHealth());
        return switch (g.def().id) {
            case "sternensplitter" -> hp >= 0.999 ? 0.20 : 0;
            case "ionendolch" -> behind(p, v) ? 0.25 : 0;
            case "bugspeer" -> p.isSprinting() ? 0.15 : 0;
            case "ankeraxt" -> v.hasEffect(MobEffects.SLOWNESS) ? 0.20 : 0;
            case "tiefenzorn" -> p.isInWaterOrRain() ? 0.25 : 0;
            case "sekundenzeiger" -> v.getUUID().equals(st.lastTarget) && Tasks.tick - st.lastHitTick < 60 ? Math.min(0.15, 0.03 * (st.streak + 1)) : 0;
            case "federarmbrust" -> ranged && p.distanceToSqr(v) > 144 ? 0.20 : 0;
            case "pendelklinge" -> st.swings % 2 == 1 ? 0.25 : 0;
            case "letzte_messe" -> hp <= 0.30 ? 0.25 : 0;
            case "beichtaxt" -> hp < 0.50 ? 0.15 : 0;
            case "sandkoenig" -> v.hasEffect(MobEffects.SLOWNESS) ? 0.15 : 0;
            case "obeliskenstab" -> st.stillTicks >= 20 ? 0.30 : 0;
            case "titanenkeil" -> Moves.elite(v) ? 0.20 : 0;
            case "sonnenarmbrust" -> v.isOnFire() ? 0.15 : 0;
            case "grenzklinge" -> Foes.foe(v) ? 0.05 : 0;
            default -> 0;
        };
    }

    private static boolean behind(ServerPlayer p, LivingEntity v) {
        Vec3 look = Vec3.directionFromRotation(0, v.getYHeadRot());
        Vec3 d = p.position().subtract(v.position()).multiply(1, 0, 1);
        return d.lengthSqr() > 1e-4 && d.normalize().dot(look) < -0.25;
    }

    /** Nach einem Treffer (einmal je Takt). */
    static void hit(ServerPlayer p, GearState st, GearItem g, LivingEntity v, float taken, boolean ranged) {
        Ctx c = Ctx.of(p, g.power());
        ServerLevel l = c.l();
        double pow = c.pow();
        switch (g.def().id) {
            case "kometenfaust" -> {
                if (p.fallDistance > 1.5 && st.ready("sternenring", 20)) Tasks.later(1, () -> {
                    if (!c.ok()) return;
                    Moves.nova(c, v.position(), 3.2, pow * 0.5, 0.4, ParticleTypes.END_ROD);
                    Moves.sound(l, v.position(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7f, 0.8f);
                });
            }
            case "plasmasehne" -> {
                if (ranged && st.add("plasma", 1, 99) >= 3 && st.ready("plasma#", 10)) Tasks.later(1, () -> {
                    st.put("plasma", 0);
                    if (c.ok()) Moves.chain(c, v, 2, 6, pow * 0.4, ParticleTypes.ELECTRIC_SPARK, false);
                });
            }
            case "orbitstab" -> {
                if (!Moves.boss(v) && st.add("orbit", 1, 99) >= 5 && st.ready("orbit#", 40)) {
                    st.put("orbit", 0);
                    v.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 18, 2), p);
                    Effects.burst(l, Moves.mid(v), ParticleTypes.REVERSE_PORTAL, 16, 0.3, 0.05);
                }
            }
            case "gezeitenklinge" -> Moves.slow(c, v, 40, 0);
            case "korallenspeer" -> { if (roll(p, 0.20 * st.tempo)) Moves.effect(c, v, MobEffects.POISON, 70, 0); }
            case "tintendolch" -> { if (roll(p, 0.15 * st.tempo)) Moves.effect(c, v, MobEffects.WEAKNESS, 70, 0); }
            case "dampfhammer" -> {
                if (st.add("dampf", 1, 99) >= 4 && st.ready("dampf#", 30)) Tasks.later(1, () -> {
                    st.put("dampf", 0);
                    if (!c.ok()) return;
                    Moves.nova(c, v.position(), 2.8, pow * 0.45, 0.3, ParticleTypes.WHITE_SMOKE);
                    Moves.sound(l, v.position(), SoundEvents.FIRE_EXTINGUISH, 0.6f, 0.7f);
                });
            }
            case "ventilstab" -> v.igniteForSeconds(2);
            case "rosendorn" -> {
                if (ranged && roll(p, 0.20 * st.tempo)) gnaw(c, st, v, 4, pow * 0.12, 0xB00020);
            }
            case "skarabaeenbogen" -> { if (ranged) gnaw(c, st, v, 4, pow * 0.10, 0x3B2A14); }
            case "obeliskenstab" -> st.stillTicks = 0;
            case "grabwaechter" -> Moves.slow(c, v, 30, 0);
            case "bindenklinge" -> { if (roll(p, 0.10 * st.tempo)) Moves.slow(c, v, 30, 3); }
            default -> {}
        }
    }

    /** Schaden je Sekunde, je Ziel nur einmal gleichzeitig. */
    static void gnaw(Ctx c, GearState st, LivingEntity v, int seconds, double dmg, int rgb) {
        if (!st.ready("gnaw:" + v.getUUID(), seconds * 20)) return;
        Moves.steps(c, 20, 20, seconds, i -> {
            if (!v.isAlive()) return false;
            Effects.burst(c.l(), Moves.mid(v), Effects.dust(rgb, 1.1f), 10, 0.3, 0);
            Moves.hit(c, v, dmg);
            return true;
        });
    }

    static boolean roll(ServerPlayer p, double chance) { return p.getRandom().nextDouble() < chance; }

    /** Treffer mit dem Schild abgefangen. */
    static void blocked(ServerPlayer p, LivingEntity att) {
        GearItem g = GearCombat.shield(p);
        if (g == null) return;
        GearState st = GearState.of(p);
        if (!st.ready("block", 10)) return;
        Ctx c = Ctx.of(p, g.power());
        switch (g.def().id) {
            case "rumpfplatte" -> {
                st.nextHitUntil = Tasks.tick + 60;
                st.nextHitBonus = 0.30;
                Effects.ring(c.l(), p.position().add(0, 0.8, 0), 0.8, ParticleTypes.ELECTRIC_SPARK, 12);
            }
            case "muschelschild" -> GearCombat.heal(p, 0.8 + 0.1 * g.rank().ordinal());
            case "uhrwerkschild" -> Moves.slow(c, att, 50, 1);
            case "buntglasschild" -> Tasks.later(1, () -> {
                if (!c.ok()) return;
                Effects.burst(c.l(), Moves.mid(att), Effects.dust(0xD84FA0, 1f), 12, 0.3, 0);
                Moves.sound(c.l(), att.position(), SoundEvents.GLASS_BREAK, 0.5f, 1.4f);
                Moves.hit(c, att, c.pow() * 0.25);
            });
            default -> { if (g.def().fx.block != null) g.def().fx.block.run(c, st, att, 0); }
        }
    }

    /** quiet = durch Zusatzschaden besiegt: dann keine neuen Flaechen. */
    static void kill(ServerPlayer p, GearState st, GearItem g, LivingEntity v, boolean quiet) {
        switch (g.def().id) {
            case "perlenbogen" -> GearCombat.heal(p, 1 + 0.1 * g.rank().ordinal());
            case "zahnradaxt" -> Actives.shorten(p, g.def(), 20);
            case "totenglocke" -> p.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, true, false, true));
            case "orgelpfeife" -> {
                if (quiet || !st.ready("nachklang", 20)) return;
                Ctx c = Ctx.of(p, g.power());
                Vec3 from = Moves.mid(v);
                Tasks.later(2, () -> {
                    if (!c.ok()) return;
                    LivingEntity n = Moves.nearest(p, from, 7, Set.of(v));
                    if (n == null) return;
                    Effects.line(c.l(), from, Moves.mid(n), ParticleTypes.NOTE, 0.6);
                    Moves.sound(c.l(), from, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.8f, 0.6f);
                    Moves.hit(c, n, c.pow() * 0.4);
                });
            }
            default -> {}
        }
    }
}
