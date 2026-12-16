package dev.awakened.server.gear;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Wirkung der zehn Ruestungssets (2 und 4 Teile). */
final class SetFx {
    private SetFx() {}

    // ---------------------------------------------------------------- Schadenshoehe (ohne Nebenwirkungen)

    static double bonus(ServerPlayer p, GearState st, Loadout lo, LivingEntity v, boolean ranged) {
        if (!lo.anySet()) return 0;
        double m = 0;
        if (lo.set("tiefengaenger") >= 2 && p.isInWaterOrRain()) m += 0.10;
        if (lo.set("salzkoenig") >= 2) m += 0.03 * salt(st, v);
        if (lo.set("taktgeber") >= 2 && Tasks.tick - st.taktTick < 40) m += 0.03 * st.takt;
        if (lo.set("federwerk") >= 2 && !ranged) m += 0.50 * st.spring / 100;
        if (lo.set("blutpakt") >= 2 && !ranged && p.getHealth() > p.getMaxHealth() * 0.35f) m += 0.15;
        return m;
    }

    private static int salt(GearState st, LivingEntity v) {
        long[] s = st.salt.get(v.getUUID());
        return s == null || s[1] < Tasks.tick ? 0 : (int) s[0];
    }

    /** Anteil weniger Schaden (zaehlt in die Obergrenze). */
    static double reduction(GearState st, Loadout lo) {
        return st.stone && lo.set("titanenhaut") >= 2 ? 0.12 : 0;
    }

    /** Schildladung: frisst einen festen Teil eines Treffers. */
    static float absorb(ServerPlayer p, GearState st, Loadout lo, DamageSource src, float a) {
        int n = lo.set("huellenbrecher");
        if (n < 2 || st.charges <= 0 || a < 1) return a;
        st.charges--;
        st.ready("ladung", 240);
        double pow = lo.power("huellenbrecher");
        float eaten = (float) Math.min(a, 2 + pow * 0.30);
        ServerLevel l = p.level();
        Effects.ring(l, p.position().add(0, 0.9, 0), 1.0, ParticleTypes.ELECTRIC_SPARK, 20);
        Moves.sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.7f);
        showCharges(p, st, n);
        if (n >= 4 && src.getEntity() instanceof LivingEntity att && Moves.valid(p, att)) {
            Ctx c = Ctx.of(p, pow);
            Tasks.later(1, () -> {
                if (!c.ok()) return;
                Effects.line(l, p.position().add(0, 1, 0), Moves.mid(att), ParticleTypes.ELECTRIC_SPARK, 0.25);
                Moves.sound(l, p.position(), SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.6f);
                Moves.chain(c, att, 3, 6, pow * 0.45, ParticleTypes.ELECTRIC_SPARK, true);
            });
        }
        return a - eaten;
    }

    private static void showCharges(ServerPlayer p, GearState st, int n) {
        int max = n >= 4 ? 3 : 2;
        Moves.say(p, "Schildladung " + "◆".repeat(st.charges) + "◇".repeat(Math.max(0, max - st.charges)), ChatFormatting.AQUA);
    }

    /** Grosser Sandsturm lenkt jedes vierte Geschoss ab. */
    static boolean deflect(ServerPlayer p, DamageSource src) {
        Loadout lo = Loadout.of(p);
        if (lo.set("duenenruf") < 4) return false;
        GearState st = GearState.of(p);
        if (st.sand < 6 || !WeaponFx.roll(p, 0.25)) return false;
        Effects.burst(p.level(), p.position().add(0, 1, 0), sand(), 20, 0.7, 0.05);
        Moves.sound(p.level(), p.position(), SoundEvents.SAND_BREAK, 1f, 0.8f);
        return true;
    }

    private static ParticleOptions sand() { return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()); }

    // ---------------------------------------------------------------- Treffer

    static void hit(ServerPlayer p, GearState st, Loadout lo, LivingEntity v, float taken, boolean ranged, long gap) {
        if (!lo.anySet()) return;
        ServerLevel l = p.level();

        if (lo.set("tiefengaenger") >= 2) Moves.slow(Ctx.of(p, 1), v, 40, 0);

        int sk = lo.set("salzkoenig");
        if (sk >= 2) {
            int n = salt(st, v) + (st.ready("salzgabe", 9) ? 1 : 0);
            if (n >= 5 && sk >= 4 && st.ready("salz:" + v.getUUID(), 60)) {
                st.salt.remove(v.getUUID());
                double pow = lo.power("salzkoenig");
                Ctx c = Ctx.of(p, pow);
                Tasks.later(1, () -> {
                    if (!c.ok()) return;
                    Effects.burst(l, Moves.mid(v), Effects.dust(0xFFFFFF, 1.6f), 30, 0.6, 0);
                    Effects.burst(l, Moves.mid(v), ParticleTypes.ITEM_SNOWBALL, 20, 0.5, 0.1);
                    Moves.sound(l, v.position(), SoundEvents.GLASS_BREAK, 1f, 0.6f);
                    Moves.hit(c, v, pow * 0.8);
                    for (LivingEntity e : Moves.foes(p, v.position(), 3.5)) if (e != v) Moves.hit(c, e, pow * 0.4);
                });
            } else {
                st.salt.put(v.getUUID(), new long[]{Math.min(5, n), Tasks.tick + 120});
                Effects.burst(l, Moves.mid(v), Effects.dust(0xF2F2F2, 0.9f), 4 + n, 0.35, 0);
                if (st.salt.size() > 24) st.salt.values().removeIf(s -> s[1] < Tasks.tick);
            }
        }

        int tg = lo.set("taktgeber");
        if (tg >= 2) {
            // Ein Takt je halbe Sekunde, egal wie schnell geklickt wird; eine Pause ueber 26 Takte bricht ab.
            long since = Tasks.tick - st.taktTick;
            boolean beat = since > 26 || since >= 10;
            if (beat) {
                st.takt = since > 26 ? 1 : Math.min(8, st.takt + 1);
                st.taktTick = Tasks.tick;
                Moves.sound(l, p.position(), SoundEvents.NOTE_BLOCK_HAT.value(), 0.5f, 0.8f + 0.1f * st.takt);
                if (st.takt >= 2) Moves.say(p, "Takt " + st.takt, ChatFormatting.GOLD);
            }
            if (st.takt >= 8 && tg >= 4 && st.ready("dehnung", 600)) {
                st.takt = 0;
                dilate(p);
            }
        }

        int fw = lo.set("federwerk");
        if (fw >= 2 && !ranged && st.spring >= 20) {
            boolean full = st.spring >= 99;
            Moves.push(v, p.position(), 0.4 + st.spring * 0.006, 0.2);
            Moves.sound(l, p.position(), SoundEvents.PISTON_EXTEND, 0.8f, 1.6f);
            st.spring = 0;
            if (full && fw >= 4 && st.ready("zahnkreis", 120)) gears(p, lo.power("federwerk"));
        }

        int bp = lo.set("blutpakt");
        if (bp >= 2 && !ranged && p.getHealth() > p.getMaxHealth() * 0.35f && st.ready("zoll", 12)) {
            float cost = p.getMaxHealth() * 0.03f;
            p.setHealth(Math.max(1, p.getHealth() - cost));
            st.pact = Math.min(20, st.pact + cost);
            Effects.burst(l, p.position().add(0, 1, 0), Effects.dust(0x9E0020, 0.9f), 5, 0.3, 0);
            if (bp >= 4 && st.pact >= 10 && st.ready("blutnova", 40)) {
                st.pact = 0;
                double pow = lo.power("blutpakt");
                Ctx c = Ctx.of(p, pow);
                Tasks.later(1, () -> {
                    if (!c.ok()) return;
                    Moves.nova(c, p.position(), 5, pow * 1.2, 0.5, Effects.dust(0xC2102E, 1.6f));
                    Moves.sound(l, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.8f);
                });
            }
        }

        if (lo.set("schattenchor") >= 2 && WeaponFx.roll(p, 0.15 * st.tempo) && st.ready("schatten", 16)) {
            double pow = lo.power("schattenchor");
            double dmg = Math.min(taken * 0.45, pow * 1.2);
            Ctx c = Ctx.of(p, pow);
            Vec3 from = p.position();
            Tasks.later(20, () -> {
                if (!c.ok() || !Moves.valid(p, v) || v.distanceToSqr(from) > 400) return;
                Vec3 at = v.position().add(from.subtract(v.position()).multiply(1, 0, 1).normalize().scale(1.2));
                ghost(l, at);
                Moves.sound(l, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.5f);
                Moves.hit(c, v, dmg);
            });
        }

        if (st.stored > 0 && !ranged && lo.set("titanenhaut") >= 4 && st.ready("beben", 40)) {
            double pow = lo.power("titanenhaut");
            double dmg = Math.min(pow * 3, st.stored);
            st.stored = 0;
            Ctx c = Ctx.of(p, pow);
            Tasks.later(1, () -> {
                if (!c.ok()) return;
                Moves.nova(c, v.position(), 4, dmg, 0.6, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()));
                Moves.sound(l, v.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.7f);
            });
        }
    }

    /** Umrisse aus Rauch, kein Wesen. */
    private static void ghost(ServerLevel l, Vec3 at) {
        for (int i = 0; i < 8; i++) l.sendParticles(Effects.dust(0x151020, 1.8f), at.x, at.y + 0.2 + i * 0.22, at.z, 3, 0.16, 0.05, 0.16, 0);
        l.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 6, 0.2, 0.5, 0.2, 0.01);
    }

    private static void dilate(ServerPlayer p) {
        Ctx c = Ctx.of(p, 1);
        ServerLevel l = p.level();
        Moves.say(p, "Zeitdehnung!", ChatFormatting.GOLD);
        Moves.sound(l, p.position(), SoundEvents.BELL_RESONATE, 1.2f, 0.5f);
        p.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.HASTE, 80, 1, true, false, true));
        Moves.steps(c, 1, 10, 8, i -> {
            Effects.ring(l, p.position().add(0, 0.3, 0), 7, Effects.dust(0xFFD86B, 1.2f), 44);
            for (LivingEntity e : Moves.foes(p, p.position(), 7)) Moves.slow(c, e, 25, 2);
            return true;
        });
    }

    private static void gears(ServerPlayer p, double pow) {
        Ctx c = Ctx.of(p, pow);
        ServerLevel l = p.level();
        Moves.sound(l, p.position(), SoundEvents.COPPER_GOLEM_SPIN, 1f, 1f);
        Moves.steps(c, 1, 1, 60, i -> {
            Vec3 at = p.position().add(0, 0.9, 0);
            for (int k = 0; k < 3; k++) {
                double a = i * 0.28 + k * Math.PI * 2 / 3;
                l.sendParticles(ParticleTypes.WAX_ON, at.x + Math.cos(a) * 2.6, at.y, at.z + Math.sin(a) * 2.6, 2, 0.12, 0.12, 0.12, 0);
            }
            if (i % 10 == 0) for (LivingEntity e : Moves.foes(p, at, 3.2)) Moves.hit(c, e, pow * 0.22);
            return true;
        });
    }

    // ---------------------------------------------------------------- Getroffen

    static void hurt(ServerPlayer p, GearState st, Loadout lo, LivingEntity att, float taken) {
        if (st.stone && lo.set("titanenhaut") >= 4) {
            st.stored = Math.min(lo.power("titanenhaut") * 3, st.stored + taken * 0.40);
            Moves.say(p, "Gespeichert: " + Math.round(st.stored), ChatFormatting.YELLOW);
        }
        if (lo.set("schattenchor") >= 4 && p.isAlive() && p.getHealth() <= p.getMaxHealth() * 0.40f && st.ready("zerfall", 800)) {
            ServerLevel l = p.level();
            Moves.say(p, "Schattenchor!", ChatFormatting.DARK_PURPLE);
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false, true));
            Skills.clearAggro(p);
            Moves.sound(l, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.7f);
            Vec3 at = p.position();
            Ctx c = Ctx.of(p, 1);
            Moves.steps(c, 1, 5, 12, i -> {
                for (int k = 0; k < 3; k++) {
                    double a = k * Math.PI * 2 / 3 + i * 0.1;
                    ghost(l, at.add(Math.cos(a) * 2.4, 0, Math.sin(a) * 2.4));
                }
                if (i % 4 == 0) Skills.clearAggro(p);
                return true;
            });
        }
    }

    // ---------------------------------------------------------------- Siege

    static void kill(ServerPlayer p, GearState st, Loadout lo, LivingEntity v, boolean quiet) {
        if (!lo.anySet()) return;
        if (lo.set("blutpakt") >= 4 && st.pact > 0) {
            float back = (float) (st.pact * 0.40);
            st.pact -= back;
            p.heal(back);
        }
        if (lo.set("duenenruf") >= 4) st.sand = Math.min(7, st.sand + 0.5);
        st.salt.remove(v.getUUID());
    }

    // ---------------------------------------------------------------- Takt

    /** Jeder Takt, nur fuer Spieler mit Set oder passender Waffe. */
    static void tick(ServerPlayer p, GearState st, Loadout lo) {
        long t = Tasks.tick;
        ServerLevel l = p.level();
        Vec3 pos = p.position();
        double moved = st.lastPos == null ? 0 : pos.subtract(st.lastPos).horizontalDistanceSqr();
        st.lastPos = pos;
        st.moving = moved > 0.0016;
        st.stillTicks = st.moving || !p.onGround() ? 0 : st.stillTicks + 1;

        GearItem m = lo.main();
        if (m != null && m.def().id.equals("sekundenzeiger") && t % 5 == 0) {
            st.past.addLast(new GearState.Past(l.dimension(), pos, p.getYRot(), p.getXRot(), p.getHealth()));
            while (st.past.size() > 12) st.past.removeFirst();
        }
        if (lo.anyFast()) for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().fast != null) x.fx().fast.run(Ctx.of(p, x.pow()), st);
        if (!lo.anySet()) { clear(p, st); return; }

        if (lo.set("sternentreiber") >= 2) thrust(p, st, lo);

        int hb = lo.set("huellenbrecher");
        if (hb >= 2) {
            int max = hb >= 4 ? 3 : 2;
            if (st.charges > max) st.charges = max;
            if (st.charges < max && st.ready("ladung", 240)) {
                st.charges++;
                showCharges(p, st, hb);
                Moves.sound(l, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.2f + 0.2f * st.charges);
            }
        } else st.charges = 0;

        int tg = lo.set("tiefengaenger");
        if (tg >= 2) {
            if (t % 40 == 0 && p.isUnderWater()) p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100, 0, true, false, true));
            if (tg >= 4) tide(p, st, lo);
        }

        if (lo.set("federwerk") >= 2) {
            double old = st.spring;
            if (p.isSprinting() && st.moving) st.spring = Math.min(100, st.spring + 2.5);
            else if (t % 4 == 0) st.spring = Math.max(0, st.spring - 1);
            if (old < 99 && st.spring >= 99) {
                Moves.say(p, "Feder gespannt", ChatFormatting.GOLD);
                Moves.sound(l, pos, SoundEvents.COPPER_BULB_TURN_ON, 0.8f, 1.4f);
            }
        } else st.spring = 0;

        boolean stone = lo.set("titanenhaut") >= 2 && st.stillTicks >= 20;
        if (stone != st.stone) {
            st.stone = stone;
            if (stone) {
                Effects.ring(l, pos.add(0, 0.1, 0), 0.9, Effects.dust(0x8C8272, 1.4f), 16);
                Moves.sound(l, pos, SoundEvents.STONE_PLACE, 0.8f, 0.6f);
            }
        }
        // Bei jedem Takt gleich: kostet nur einen Vergleich.
        Loadout.set(p, Attributes.KNOCKBACK_RESISTANCE, "gear_stone", stone ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);

        int dr = lo.set("duenenruf");
        if (dr >= 2) {
            if (t % 200 == 0 && st.sand > 3.5) st.sand -= 0.5;
            if (dr < 4) st.sand = 3.5;
            if (st.moving && t % 4 == 0) {
                double a = t * 0.35;
                for (int k = 0; k < 3; k++) {
                    double b = a + k * Math.PI * 2 / 3;
                    l.sendParticles(sand(), pos.x + Math.cos(b) * st.sand * 0.8, pos.y + 0.4 + k * 0.5, pos.z + Math.sin(b) * st.sand * 0.8, 3, 0.2, 0.2, 0.2, 0);
                }
            }
            if (st.moving && st.ready("sandsturm", 20)) {
                double pow = lo.power("duenenruf");
                Ctx c = Ctx.of(p, pow);
                for (LivingEntity e : Moves.foes(p, pos, st.sand)) {
                    Moves.slow(c, e, 30, 0);
                    Moves.hit(c, e, pow * 0.10);
                }
            }
        }
    }

    /** Aufraeumen, wenn kein Set mehr getragen wird. */
    static void clear(ServerPlayer p, GearState st) {
        st.charges = 0;
        st.spring = 0;
        st.stored = 0;
        if (st.stone) {
            st.stone = false;
            Loadout.set(p, Attributes.KNOCKBACK_RESISTANCE, "gear_stone", 0, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    /** Zweiter Sprung: Springtaste in der Luft neu gedrueckt. */
    private static void thrust(ServerPlayer p, GearState st, Loadout lo) {
        boolean jump = p.getLastClientInput().jump();
        boolean air = !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.onClimbable();
        st.airTicks = air ? st.airTicks + 1 : 0;
        if (air && jump && !st.jumpWas && st.airTicks > 3 && st.free("schub")) {
            if (!Moves.mobility(p)) {
                if (st.ready("schubmeldung", 100)) Moves.noMobility(p);
            } else {
                st.ready("schub", 80);
                st.hopped = true;
                Vec3 look = p.getLookAngle();
                Vec3 v = p.getDeltaMovement();
                Moves.fling(p, new Vec3(v.x * 0.6 + look.x * 0.45, 0.72, v.z * 0.6 + look.z * 0.45));
                Effects.burst(p.level(), p.position(), ParticleTypes.SOUL_FIRE_FLAME, 18, 0.2, 0.06);
                Effects.burst(p.level(), p.position(), ParticleTypes.CLOUD, 10, 0.3, 0.05);
                Moves.sound(p.level(), p.position(), SoundEvents.FIREWORK_ROCKET_SHOOT, 0.8f, 1.5f);
            }
        }
        st.jumpWas = jump;
        if (!air && st.hopped) {
            st.hopped = false;
            if (lo.set("sternentreiber") < 4 || !p.onGround()) return;
            double pow = lo.power("sternentreiber");
            Ctx c = Ctx.of(p, pow);
            Vec3 at = p.position();
            for (LivingEntity e : Moves.foes(p, at, 6)) Moves.pull(e, at, 0.9, 0.15);
            Moves.nova(c, at, 4.5, pow * 0.9, 0, ParticleTypes.REVERSE_PORTAL);
            Moves.sound(p.level(), at, SoundEvents.MACE_SMASH_GROUND, 0.9f, 0.8f);
        }
    }

    /** Schleichen laden, loslassen: Flutwelle. */
    private static void tide(ServerPlayer p, GearState st, Loadout lo) {
        boolean sneak = p.isShiftKeyDown();
        if (sneak) {
            st.sneakTicks++;
            if (st.sneakTicks == 30 && st.free("flut")) {
                Effects.ring(p.level(), p.position().add(0, 0.3, 0), 1.2, ParticleTypes.SPLASH, 24);
                Moves.sound(p.level(), p.position(), SoundEvents.CONDUIT_AMBIENT_SHORT, 0.8f, 1.2f);
            }
            return;
        }
        boolean go = st.sneakTicks >= 30;
        st.sneakTicks = 0;
        if (!go || !st.ready("flut", 200)) return;
        double pow = lo.power("tiefengaenger");
        Actives.wave(Ctx.of(p, pow), 12, 1.4, pow * 1.0);
        Moves.sound(p.level(), p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.6f);
    }
}
