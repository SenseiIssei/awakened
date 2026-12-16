package dev.awakened.server.gear;

import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.system.StatEffects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Kleine, dauerhafte Wirkungen der Relikte. Reine Werte fliessen in Loadout ein. */
final class Relics {
    private Relics() {}

    private static void add(Loadout lo, double[] s, String id, Affix a, double v) {
        double r = lo.relic(id);
        if (r > 0) s[a.ordinal()] += v * r;
    }

    /** Werte der wirkenden Relikte aufaddieren. */
    static void stats(Loadout lo, double[] s) {
        add(lo, s, "zahnkranz", Affix.EILE, 0.08);
        add(lo, s, "messingauge", Affix.FERNE, 0.08);
        add(lo, s, "rubinscherbe", Affix.PRAEZISION, 0.03);
        add(lo, s, "skarabaeusauge", Affix.EINSICHT, 0.05);
        add(lo, s, "titanenknochen", Affix.LEBEN, 4);
        add(lo, s, "glueckspfennig", Affix.FUND, 0.10);
        add(lo, s, "torsiegel", Affix.WUCHT, 0.06);
        add(lo, s, "torsiegel", Affix.LEBEN, 2);
        add(lo, s, "torsiegel", Affix.EILE, 0.04);
    }

    /** Anteil weniger Schaden (zaehlt in die Obergrenze). */
    static double reduction(ServerPlayer p, Loadout lo) {
        double r = lo.relic("dornenkranz");
        return r > 0 && p.getHealth() < p.getMaxHealth() * 0.35f ? 0.08 * r : 0;
    }

    static float absorb(ServerPlayer p, GearState st, Loadout lo, float a) {
        double r = lo.relic("stundensand");
        if (r <= 0 || a < 1 || !st.ready("stundensand", 300)) return a;
        Effects.burst(p.level(), p.position().add(0, 1, 0), Effects.dust(0xE0C878, 1.1f), 14, 0.4, 0);
        return (float) Math.max(0, a - 3 * r);
    }

    static void hit(ServerPlayer p, GearState st, Loadout lo, LivingEntity v, float taken) {
        double r = lo.relic("funkenspule");
        if (r > 0 && WeaponFx.roll(p, 0.06 * st.tempo) && st.ready("funke", 20)) {
            Ctx c = Ctx.of(p, 1);
            double dmg = (2 + taken * 0.25) * r;
            Tasks.later(1, () -> {
                if (!c.ok()) return;
                Moves.chain(c, v, 2, 5, dmg, ParticleTypes.ELECTRIC_SPARK, false);
                Moves.sound(c.l(), v.position(), SoundEvents.COPPER_BULB_TURN_ON, 0.7f, 1.8f);
            });
        }
    }

    static void kill(ServerPlayer p, Loadout lo, LivingEntity v) {
        double b = lo.relic("blutphiole");
        if (b > 0) GearCombat.heal(p, b);
        double s = lo.relic("seelenlaterne");
        if (s > 0 && Mobs.get(v) != null && Moves.elite(v) && Mobs.ownerTag(v) == null) {
            if (WeaponFx.roll(p, (Moves.boss(v) ? 0.12 : 0.02) * s)) {
                v.spawnAtLocation(p.level(), Mat.SEELENKERN.stack(1));
                Moves.sound(p.level(), v.position(), SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.7f);
            }
        }
    }

    /** Alle 10 Takte. */
    static void tick(ServerPlayer p, GearState st, Loadout lo) {
        if (lo.relics().isEmpty()) return;
        double k = lo.relic("sternenkern");
        if (k > 0 && GearCombat.systemOn()) {
            PlayerData d = Store.get(p);
            double max = StatEffects.maxMana(p);
            if (d.mana < max) d.mana = Math.min(max, d.mana + 0.35 * k);
        }
        if (lo.relic("perlauge") > 0 && p.isUnderWater()) give(p, MobEffects.WATER_BREATHING, 100);
        if (lo.relic("irrlicht") > 0 && Tasks.tick % 100 < 10) give(p, MobEffects.NIGHT_VISION, 400);
        double g = lo.relic("gezeitenglas");
        if (g > 0 && Tasks.tick - st.lastHurtTick > 160) GearCombat.heal(p, 0.25 * g);
    }

    private static void give(ServerPlayer p, Holder<MobEffect> e, int ticks) {
        MobEffectInstance cur = p.getEffect(e);
        if (cur != null && cur.getDuration() > ticks) return;
        p.addEffect(new MobEffectInstance(e, ticks, 0, true, false, true));
    }
}
