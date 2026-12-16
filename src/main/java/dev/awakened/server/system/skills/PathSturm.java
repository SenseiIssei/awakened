package dev.awakened.server.system.skills;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Pfad des Sturms: Wind, Blitz und ein Stern. */
final class PathSturm {
    private PathSturm() {}

    private static final int SPARK = 0xBFE8FF;

    static void register() {
        SkillPath k = SkillPath.STURM;
        SkillBook.schub(k, 1, "wolkentritt", "Wolkentritt", Items.FEATHER, 8, 3, PathSturm::wolkentritt,
                "Ein Tritt auf die Luft trägt dich weiter.", "Gedacht für den Doppelsprung (Platz 4).");
        SkillBook.aktiv(k, 1, "kettenblitz", "Kettenblitz", Items.COPPER_INGOT, 16, 8, PathSturm::kettenblitz,
                "Ein Blitz springt von Gegner zu Gegner", "und verliert dabei an Kraft.");
        SkillBook.aktiv(k, 2, "sogkugel", "Sogkugel", Items.ENDER_EYE, 26, 16, PathSturm::sogkugel,
                "Eine Kugel zieht Gegner zu sich", "und fällt am Ende in sich zusammen.");
        SkillBook.aktiv(k, 2, "boenwand", "Böenwand", Items.WIND_CHARGE, 16, 10, PathSturm::boenwand,
                "Eine Wand aus Wind rollt nach vorn,", "wirft Gegner um und Geschosse zurück.");
        SkillBook.aktiv(k, 3, "sturmauge", "Sturmauge", Items.HEAVY_CORE, 28, 20, PathSturm::sturmauge,
                "Eine Gewitterwolke am anvisierten Ort", "schlägt immer wieder in Gegner ein.");
        SkillBook.aktiv(k, 3, "sternensturz", "Sternensturz", Items.MAGMA_BLOCK, 36, 24, PathSturm::sternensturz,
                "Ein Meteor stürzt auf den anvisierten Ort.", "Je näher am Einschlag, desto schlimmer.");
        SkillBook.kombo(k, "donnerschritt", "Donnerschritt", Items.GOLDEN_BOOTS, 24, 12, true, List.of(SkillKey.R, SkillKey.R, SkillKey.F), PathSturm::donnerschritt,
                "Im Zickzack von Gegner zu Gegner,", "jeder Schritt ein Donnerschlag.");
        SkillBook.ultimativ(k, "zornderhoehe", "Zorn der Höhe", Items.TRIDENT, 45, 70, PathSturm::zornDerHoehe,
                "Fünf Wellen aus Blitzen gehen auf alle", "Feinde im weiten Umkreis nieder.");
    }

    private static boolean wolkentritt(Cast c) {
        Vec3 f = c.p.getLastClientInput().forward() || c.p.getLastClientInput().backward() ? c.flat().scale(c.p.getLastClientInput().backward() ? -0.45 : 0.55) : Vec3.ZERO;
        Vec3 look = c.look();
        double up = 0.56 + c.stage * 0.02 + Math.max(0, look.y) * 0.12;
        if (!Kit.launch(c.p, new Vec3(f.x, up, f.z))) return false;
        c.p.fallDistance = 0;
        Kit.ring(c, c.pos(), 0.7, ParticleTypes.CLOUD, 14);
        Kit.burst(c, c.pos(), ParticleTypes.GUST, 1, 0, 0);
        c.snd(SoundEvents.WIND_CHARGE_BURST, 0.6f, 1.5f);
        return true;
    }

    private static boolean kettenblitz(Cast c) {
        LivingEntity t = Kit.aim(c, 16);
        if (t == null) {
            Msg.actionbar(c.p, Msg.t("Kein Ziel im Blick", ChatFormatting.GRAY));
            return false;
        }
        Set<UUID> hit = new HashSet<>();
        int max = 3 + c.stage;
        Vec3[] from = {c.eye().add(0, -0.3, 0)};
        LivingEntity[] cur = {t};
        double[] f = {1};
        c.snd(SoundEvents.TRIDENT_THUNDER, 0.5f, 1.8f);
        Kit.run(c, max * 3, 3, n -> {
            LivingEntity e = cur[0];
            if (e == null || !Kit.valid(c.p, e)) return false;
            hit.add(e.getUUID());
            Vec3 m = Kit.mid(e);
            jag(c, from[0], m);
            Kit.mag(c, e, c.dmg(5, "int", 0.12) * f[0]);
            c.snd(m, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.35f, 1.7f);
            Kit.burst(c, m, ParticleTypes.ELECTRIC_SPARK, 12, 0.3, 0.2);
            f[0] *= 0.85;
            from[0] = m;
            cur[0] = Kit.nearest(c, e.position(), 6.5, hit);
            return cur[0] != null;
        }, null);
        return true;
    }

    /** Gezackte Linie. */
    private static void jag(Cast c, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a), last = a;
        int n = Math.max(2, (int) (d.length() / 1.2));
        for (int i = 1; i <= n; i++) {
            Vec3 q = i == n ? b : a.add(d.scale(i / (double) n)).add((c.rnd().nextDouble() - 0.5) * 0.7, (c.rnd().nextDouble() - 0.5) * 0.7, (c.rnd().nextDouble() - 0.5) * 0.7);
            Kit.line(c, last, q, ParticleTypes.ELECTRIC_SPARK, 0.22);
            last = q;
        }
    }

    private static boolean sogkugel(Cast c) {
        Vec3 dir = c.look();
        Vec3[] at = {c.eye().add(dir.scale(1))};
        int life = c.dur(60);
        Display d = Deko.block(c.p, c.l, at[0].add(0, -0.4, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 0.7f, 0.7f, 0.7f, life + 10);
        Display h = Deko.item(c.p, c.l, at[0], Items.ENDER_EYE, 0.9f, life + 10);
        c.snd(SoundEvents.BREEZE_INHALE, 1.2f, 0.6f);
        double r = 5.5 + c.stage * 0.2;
        Kit.run(c, life, 1, t -> {
            if (t < 16) at[0] = Kit.reach(c, at[0], dir, 0.45);
            Deko.move(d, at[0].add(0, -0.35, 0));
            Deko.move(h, at[0]);
            if (t % 2 == 0) {
                Deko.shape(d, 0.7f, 0.7f, 0.7f, new Quaternionf().rotateY(t * 0.2f), 2);
                for (int i = 0; i < 5; i++) {
                    double a = c.rnd().nextDouble() * Math.PI * 2, q = r * (0.5 + c.rnd().nextDouble() * 0.5);
                    Vec3 o = at[0].add(Math.cos(a) * q, (c.rnd().nextDouble() - 0.5) * 2, Math.sin(a) * q);
                    Vec3 v = at[0].subtract(o).normalize();
                    c.l.sendParticles(ParticleTypes.REVERSE_PORTAL, o.x, o.y, o.z, 0, v.x, v.y, v.z, 0.35);
                }
                for (LivingEntity e : Kit.area(c, at[0], r)) Kit.pull(c, e, at[0], 0.38);
            }
            if (t % 12 == 0) {
                for (LivingEntity e : Kit.area(c, at[0], 2)) Kit.mag(c, e, c.dmg(1.2, "int", 0.03));
                c.snd(at[0], SoundEvents.CONDUIT_AMBIENT_SHORT, 1f, 0.7f);
            }
            return true;
        }, () -> {
            Deko.remove(d);
            Deko.remove(h);
            if (!c.ok()) return;
            Kit.burst(c, at[0], ParticleTypes.GUST_EMITTER_SMALL, 1, 0, 0);
            Kit.burst(c, at[0], ParticleTypes.REVERSE_PORTAL, 60, 0.4, 0.4);
            c.snd(at[0], SoundEvents.WIND_CHARGE_BURST, 1.2f, 0.5f);
            for (LivingEntity e : Kit.area(c, at[0], 3.2)) {
                Kit.mag(c, e, c.dmg(6, "int", 0.14));
                Kit.away(c, e, at[0], 0.6, 0.35);
            }
        });
        return true;
    }

    private static boolean boenwand(Cast c) {
        Vec3 f = c.flat(), side = new Vec3(-f.z, 0, f.x), start = c.pos();
        Set<UUID> hit = new HashSet<>();
        c.snd(SoundEvents.BREEZE_SHOOT, 1.2f, 0.8f);
        Kit.run(c, 14, 1, t -> {
            double s = 1 + t * 0.75, w = 1.4 + t * 0.12;
            Vec3 o = start.add(f.scale(s));
            for (double q = -w; q <= w; q += 0.7) {
                Vec3 x = o.add(side.scale(q));
                c.l.sendParticles(ParticleTypes.CLOUD, x.x, x.y + 0.3 + (t % 3) * 0.5, x.z, 1, 0.1, 0.3, 0.1, 0.02);
            }
            if (t % 3 == 0) Kit.burst(c, o.add(0, 1, 0), ParticleTypes.GUST, 1, 0.3, 0);
            for (LivingEntity e : Kit.along(c, o.add(side.scale(-w)).add(0, 0.8, 0), o.add(side.scale(w)).add(0, 0.8, 0), 0.9)) {
                if (!hit.add(e.getUUID())) continue;
                Kit.mag(c, e, c.dmg(3.4, "int", 0.08));
                Kit.push(c, e, f.scale(1.15).add(0, 0.38, 0));
            }
            for (Projectile pr : Kit.shots(c, o.add(0, 1, 0), w + 0.6)) Kit.bounce(c, pr, c.dmg(2.5, "int", 0.06));
            return true;
        }, null);
        return true;
    }

    private static boolean sturmauge(Cast c) {
        Vec3 at = Kit.ground(c, 18);
        int life = c.dur(110);
        double r = 4.5;
        List<Display> cloud = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * 2 * i / 9, q = i % 3 == 0 ? 0.6 : 1.8;
            float s = 1f + (i % 4) * 0.3f;
            cloud.add(Deko.block(c.p, c.l, at.add(Math.cos(a) * q, 4.2 + (i % 2) * 0.3, Math.sin(a) * q),
                    (i % 2 == 0 ? Blocks.WOOL.pick(DyeColor.GRAY) : Blocks.WOOL.pick(DyeColor.LIGHT_GRAY)).defaultBlockState(), s, 0.6f, s, life + 10));
        }
        c.snd(at, SoundEvents.BREEZE_WHIRL, 1.2f, 0.7f);
        Kit.run(c, life, 1, t -> {
            if (t % 4 == 0) Kit.burst(c, at.add(0, 4, 0), ParticleTypes.FALLING_WATER, 8, 1.8, 0);
            if (t % 20 == 0) Kit.ring(c, at, r, Effects.dust(SPARK, 1.1f), 28);
            if (t % 14 != 10) return true;
            List<LivingEntity> in = Kit.area(c, at, r);
            if (in.isEmpty()) return true;
            LivingEntity e = in.get(c.rnd().nextInt(in.size()));
            jag(c, at.add(0, 4.2, 0), e.position());
            Kit.burst(c, Kit.mid(e), ParticleTypes.ELECTRIC_SPARK, 18, 0.4, 0.3);
            c.snd(Kit.mid(e), SoundEvents.TRIDENT_THUNDER, 0.6f, 1.5f);
            for (LivingEntity x : Kit.area(c, e.position(), 1.8)) Kit.mag(c, x, c.dmg(x == e ? 4 : 2, "int", x == e ? 0.09 : 0.045));
            return true;
        }, () -> Deko.remove(cloud));
        return true;
    }

    private static boolean sternensturz(Cast c) {
        Vec3 at = Kit.ground(c, 20);
        int fall = 26;
        Vec3 from = at.add(6, 15, 4);
        Display core = Deko.block(c.p, c.l, from, Blocks.MAGMA_BLOCK.defaultBlockState(), 1.8f, 1.8f, 1.8f, 60);
        Display shell = Deko.block(c.p, c.l, from, Blocks.BLACKSTONE.defaultBlockState(), 1.2f, 2.2f, 1.2f, 60);
        c.snd(at, SoundEvents.FIRECHARGE_USE, 1.2f, 0.5f);
        c.snd(SoundEvents.EVOKER_PREPARE_ATTACK, 0.7f, 0.6f);
        Kit.run(c, fall, 1, t -> {
            double q = (t + 1) / (double) fall;
            Vec3 x = from.add(at.subtract(from).scale(q * q));
            Deko.move(core, x);
            Deko.move(shell, x.add(0, -0.2, 0));
            if (t % 2 == 0) {
                Deko.shape(core, 1.8f, 1.8f, 1.8f, new Quaternionf().rotateXYZ(t * 0.15f, t * 0.2f, 0), 2);
                Deko.shape(shell, 1.2f, 2.2f, 1.2f, new Quaternionf().rotateXYZ(0, -t * 0.2f, t * 0.15f), 2);
                Kit.ring(c, at, 4.5 * (1 - q * 0.8), ParticleTypes.FLAME, 22);
                Kit.ring(c, at, 4.5, Effects.dust(0xFF5A1A, 1.2f), 26);
            }
            Kit.burst(c, x.add(0, 0.9, 0), ParticleTypes.FLAME, 14, 0.5, 0.03);
            Kit.burst(c, x.add(0, 1.4, 0), ParticleTypes.LARGE_SMOKE, 5, 0.4, 0.01);
            return true;
        }, () -> {
            Deko.remove(core);
            Deko.remove(shell);
            if (!c.ok()) return;
            // Nur Anzeige und Schaden, kein Block wird veraendert.
            Kit.burst(c, at.add(0, 0.6, 0), ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
            Kit.burst(c, at.add(0, 0.5, 0), ParticleTypes.LAVA, 26, 1.2, 0);
            Kit.burst(c, at.add(0, 0.5, 0), ParticleTypes.FLAME, 60, 1.4, 0.12);
            c.snd(at, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.7f);
            for (LivingEntity e : Kit.area(c, at, 4.6)) {
                double d = Math.sqrt(e.distanceToSqr(at));
                Kit.mag(c, e, c.dmg(13, "int", 0.3) * Math.max(0.4, 1 - d / 7));
                Kit.away(c, e, at, 0.8, 0.45);
                if (!Kit.boss(e)) e.igniteForSeconds(3);
            }
        });
        return true;
    }

    private static boolean donnerschritt(Cast c) {
        LivingEntity first = Kit.aim(c, 10);
        if (first == null || !Kit.hostile(c.p, first)) first = Kit.nearest(c, c.pos(), 7, null);
        if (first == null) {
            Msg.actionbar(c.p, Msg.t("Kein Gegner in Reichweite", ChatFormatting.GRAY));
            return false;
        }
        Set<UUID> hit = new HashSet<>();
        LivingEntity[] cur = {first};
        Kit.run(c, 4 * (3 + c.stage / 3), 4, n -> {
            LivingEntity e = cur[0];
            if (e == null || !Kit.valid(c.p, e)) return false;
            hit.add(e.getUUID());
            Vec3 a = c.pos();
            Vec3 d = e.position().subtract(a).multiply(1, 0, 1);
            Vec3 dir = d.lengthSqr() < 1e-4 ? c.flat() : d.normalize();
            Vec3 spot = e.position().subtract(dir.scale(0.9 + e.getBbWidth() * 0.5));
            // Ist dort kein Platz (oder verbietet es das Gate), trifft der Donner trotzdem.
            if (Kit.canStepTo(c.p, spot)) {
                Kit.teleport(c.p, spot, (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)), c.p.getXRot());
                jag(c, a.add(0, 1, 0), spot.add(0, 1, 0));
            } else jag(c, a.add(0, 1.2, 0), Kit.mid(e));
            Kit.burst(c, Kit.mid(e), ParticleTypes.ELECTRIC_SPARK, 20, 0.4, 0.3);
            c.snd(e.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.2f + n * 0.15f);
            for (LivingEntity x : Kit.area(c, e.position(), 1.6)) Kit.mag(c, x, c.dmg(4.2, "int", 0.1));
            cur[0] = Kit.nearest(c, c.pos(), 6, hit);
            return cur[0] != null;
        }, null);
        return true;
    }

    private static boolean zornDerHoehe(Cast c) {
        Msg.privateSound(c.p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 0.6f);
        double r = 13;
        for (int i = 0; i < 5; i++) {
            int wave = i;
            Tasks.later(8 + i * 14, () -> {
                if (!c.ok()) return;
                Kit.ring(c, c.pos(), 3 + wave * 2.4, ParticleTypes.ELECTRIC_SPARK, 30 + wave * 8);
                List<LivingEntity> in = Kit.area(c, c.pos(), r);
                int bolts = 0;
                for (LivingEntity e : in) {
                    // Keine Blitz-Entity: auch eine rein sichtbare kratzt Kupfer frei und schaltet Blitzableiter.
                    Vec3 top = e.position().add((c.rnd().nextDouble() - 0.5) * 3, bolts++ < 6 ? 11 : 6, (c.rnd().nextDouble() - 0.5) * 3);
                    jag(c, top, e.position());
                    Kit.burst(c, e.position().add(0, 0.2, 0), ParticleTypes.END_ROD, 6, 0.3, 0.08);
                    Kit.mag(c, e, c.dmg(3.6, "int", 0.085));
                    Kit.slow(c, e, 20, 0);
                }
                c.snd(SoundEvents.TRIDENT_THUNDER, 0.8f, 0.8f + wave * 0.1f);
                if (wave == 4) {
                    for (LivingEntity e : in) if (e.isAlive()) Kit.away(c, e, c.pos(), 0.7, 0.35);
                    Kit.burst(c, c.pos().add(0, 1, 0), ParticleTypes.GUST_EMITTER_LARGE, 1, 0, 0);
                }
            });
        }
        return true;
    }
}
