package dev.awakened.server.system.skills;

import dev.awakened.server.core.Msg;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Pfad des Schattens: Taeuschung und Zugriff. */
final class PathSchatten {
    private PathSchatten() {}

    private static final int DARK = 0x22082E;

    static void register() {
        SkillPath k = SkillPath.SCHATTEN;
        SkillBook.schub(k, 1, "schattenriss", "Schattenriss", Items.ENDER_PEARL, 16, 8, PathSchatten::schattenriss,
                "Du springst durch einen Riss nach vorn.", "Der Riss hinter dir stürzt kurz darauf ein.");
        SkillBook.aktiv(k, 1, "schattenkette", "Kettenhaken", Items.IRON_CHAIN, 14, 9, PathSchatten::schattenkette,
                "Eine Kette packt den anvisierten Gegner", "und zerrt ihn zu dir.");
        SkillBook.aktiv(k, 2, "nachtschleier", "Nachtschleier", Items.INK_SAC, 22, 20, PathSchatten::nachtschleier,
                "Eine Wolke aus Nacht: Gegner darin sind", "blind, langsam und verlieren dich.");
        SkillBook.aktiv(k, 2, "spiegelbild", "Spiegelbild", Items.GLASS_PANE, 24, 22, PathSchatten::spiegelbild,
                "Ein Trugbild von dir zieht die Gegner auf", "sich und zerplatzt, wenn es fällt.");
        SkillBook.aktiv(k, 3, "greifer", "Greifende Hände", Items.SCULK, 22, 14, PathSchatten::greifer,
                "Hände aus dem Boden halten Gegner am", "anvisierten Ort kurz fest.");
        SkillBook.aktiv(k, 3, "geisterarmee", "Geisterarmee", Items.WITHER_SKELETON_SKULL, 34, 30, PathSchatten::geisterarmee,
                "Geister schwärmen aus und fallen", "von selbst über deine Feinde her.");
        SkillBook.kombo(k, "hinterhalt", "Hinterhalt", Items.ENDER_EYE, 18, 10, true, List.of(SkillKey.Q, SkillKey.F), PathSchatten::hinterhalt,
                "Du erscheinst hinter dem anvisierten", "Gegner und triffst ihn in den Rücken.");
        SkillBook.ultimativ(k, "schwarzestunde", "Schwarze Stunde", Items.ECHO_SHARD, 45, 75, PathSchatten::schwarzeStunde,
                "Finsternis breitet sich aus. Feinde darin", "welken, geschwächte fallen ihr zum Opfer.", "Bosse und Elite fallen so nicht.");
    }

    private static boolean schattenriss(Cast c) {
        Vec3 look = c.look();
        Vec3 dir = new Vec3(look.x, Math.max(-0.5, Math.min(0.5, look.y)), look.z).normalize();
        Vec3 a = c.pos(), b = Kit.blinkTarget(c.p, dir, 7.5 + c.stage * 0.4);
        if (b == null) {
            Msg.actionbar(c.p, Msg.t("Kein Platz für einen Riss", ChatFormatting.GRAY));
            return false;
        }
        Kit.burst(c, a.add(0, 1, 0), ParticleTypes.SQUID_INK, 25, 0.3, 0.03);
        Kit.teleport(c.p, b, c.p.getYRot(), c.p.getXRot());
        Kit.burst(c, b.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 30, 0.3, 0.05);
        c.snd(b, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.7f);
        Display rift = Deko.block(c.p, c.l, a, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState(), 0.12f, 2f, 0.9f, 30);
        Deko.shape(rift, 0.12f, 2f, 0.9f, new Quaternionf().rotateY((float) Math.toRadians(-c.p.getYRot())), 1);
        Kit.run(c, 20, 1, t -> {
            Kit.burst(c, a.add(0, 1, 0), ParticleTypes.PORTAL, 6, 0.2, 0.6);
            if (t % 4 == 0) Kit.ring(c, a, 3 - t * 0.12, Effects.dust(DARK, 1.2f), 18);
            return true;
        }, () -> {
            Deko.remove(rift);
            if (!c.ok()) return;
            Kit.burst(c, a.add(0, 1, 0), ParticleTypes.SQUID_INK, 60, 0.9, 0.15);
            Kit.burst(c, a.add(0, 1, 0), ParticleTypes.SONIC_BOOM, 1, 0, 0);
            c.snd(a, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.7f);
            for (LivingEntity e : Kit.area(c, a, 3)) Kit.mag(c, e, c.dmg(5, "int", 0.12));
        });
        return true;
    }

    private static boolean schattenkette(Cast c) {
        LivingEntity t = Kit.aim(c, 15);
        if (t == null) {
            Msg.actionbar(c.p, Msg.t("Kein Ziel im Blick", ChatFormatting.GRAY));
            return false;
        }
        c.snd(SoundEvents.CHAIN_PLACE, 1f, 0.6f);
        c.snd(Kit.mid(t), SoundEvents.CHAIN_HIT, 1f, 0.8f);
        List<Display> links = new ArrayList<>();
        int n = 9;
        for (int i = 0; i < n; i++) links.add(Deko.item(c.p, c.l, c.eye(), Items.IRON_CHAIN, 0.5f, 40));
        Kit.phys(c, t, c.dmg(3.5, "agi", 0.09));
        Kit.run(c, 16, 1, k -> {
            if (!t.isAlive() || t.level() != c.l) return false;
            Vec3 a = c.eye().add(0, -0.5, 0), b = Kit.mid(t);
            Vec3 d = b.subtract(a);
            for (int i = 0; i < n; i++) {
                Deko.move(links.get(i), a.add(d.scale((i + 0.5) / n)));
                if (k % 3 == 0) Deko.turn(links.get(i), new Quaternionf().rotateTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z), 0.6f);
            }
            if (k < 2) return true;
            if (d.length() < 2.4 || Kit.boss(t)) {
                if (Kit.boss(t)) return k < 8;
                Kit.root(c, t, 14);
                return false;
            }
            Kit.pull(c, t, c.pos().add(c.flat().scale(1.6)), 1.15);
            return true;
        }, () -> {
            Deko.remove(links);
            if (c.ok()) {
                c.snd(SoundEvents.CHAIN_BREAK, 0.8f, 0.9f);
                Kit.slow(c, t, 40, 1);
            }
        });
        return true;
    }

    private static boolean nachtschleier(Cast c) {
        Vec3 at = c.pos();
        int life = c.dur(100);
        c.snd(SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 0.6f);
        Kit.run(c, life, 1, t -> {
            if (t % 2 == 0) {
                double a = c.rnd().nextDouble() * Math.PI * 2, r = Math.sqrt(c.rnd().nextDouble()) * 5;
                Kit.burst(c, at.add(Math.cos(a) * r, 0.6 + c.rnd().nextDouble() * 1.4, Math.sin(a) * r), ParticleTypes.SQUID_INK, 4, 0.5, 0.01);
                Kit.burst(c, at.add(-Math.cos(a) * r, 0.4, -Math.sin(a) * r), ParticleTypes.LARGE_SMOKE, 3, 0.4, 0.01);
            }
            if (t % 20 == 0) Kit.ring(c, at, 5, Effects.dust(DARK, 1.6f), 34);
            if (t % 10 == 0) {
                for (LivingEntity e : Kit.area(c, at, 5)) {
                    Kit.slow(c, e, 30, 1);
                    if (Kit.boss(e)) continue;
                    Kit.effect(c, e, MobEffects.BLINDNESS, 30, 0);
                    // Wer den Spieler jagt, verliert ihn, solange dieser nicht direkt davor steht.
                    if (e instanceof Mob m && m.getTarget() == c.p && m.distanceToSqr(c.p) > 4) m.setTarget(null);
                }
            }
            return true;
        }, null);
        return true;
    }

    private static boolean spiegelbild(Cast c) {
        int life = c.dur(110);
        Vec3 at = c.pos();
        Spiegel m = Spiegel.spawn(c, at, life + 5);
        if (m == null) return false;
        c.snd(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        Kit.burst(c, at.add(0, 1, 0), ParticleTypes.POOF, 14, 0.3, 0.03);
        c.p.addEffect(new MobEffectInstance(MobEffects.SPEED, 50, 0, true, false, true));
        boolean[] done = {false};
        Kit.run(c, life, 5, t -> {
            if (m.isRemoved() || !m.isAlive()) return false;
            for (LivingEntity e : Kit.area(c, m.position(), 12)) {
                if (e instanceof Mob mob && !Kit.boss(e) && (mob.getTarget() == c.p || mob.getTarget() == null)) mob.setTarget(m);
            }
            Kit.burst(c, m.position().add(0, 1, 0), Effects.dust(DARK, 1f), 3, 0.3, 0);
            return true;
        }, () -> {
            if (!done[0]) burst(c, m);
            done[0] = true;
        });
        return true;
    }

    /** Trugbild zerplatzt. */
    private static void burst(Cast c, Spiegel m) {
        Vec3 at = m.position();
        Deko.remove(m);
        if (!c.ok()) return;
        Kit.burst(c, at.add(0, 1, 0), ParticleTypes.SQUID_INK, 70, 0.5, 0.2);
        Kit.burst(c, at.add(0, 1, 0), ParticleTypes.EXPLOSION, 1, 0, 0);
        c.snd(at, SoundEvents.GLASS_BREAK, 1f, 0.6f);
        c.snd(at, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.8f, 1.2f);
        for (LivingEntity e : Kit.area(c, at, 3.6)) {
            Kit.mag(c, e, c.dmg(5.5, "int", 0.12));
            Kit.away(c, e, at, 0.5, 0.25);
        }
    }

    /** Trugbild wurde zerschlagen (ALLOW_DEATH): der Takt oben bemerkt es und laesst es platzen. */
    static void fallen(Spiegel m) {
        m.setHealth(1f);
        dev.awakened.server.core.Tasks.later(1, () -> Deko.remove(m));
    }

    private static boolean greifer(Cast c) {
        Vec3 at = Kit.ground(c, 14);
        int life = 30;
        c.snd(at, SoundEvents.SCULK_CATALYST_BLOOM, 1f, 0.7f);
        Kit.ring(c, at, 3.2, Effects.dust(DARK, 1.6f), 30);
        List<Display> hands = new ArrayList<>();
        for (LivingEntity e : Kit.area(c, at, 3.2)) {
            Kit.root(c, e, life);
            for (int i = 0; i < 3 && hands.size() < 24; i++) {
                double a = Math.PI * 2 * i / 3 + c.rnd().nextDouble();
                Vec3 q = e.position().add(Math.cos(a) * (0.3 + e.getBbWidth() * 0.5), -0.1, Math.sin(a) * (0.3 + e.getBbWidth() * 0.5));
                Display d = Deko.block(c.p, c.l, q, Blocks.SCULK.defaultBlockState(), 0.16f, 0.1f, 0.16f, life + 20);
                Deko.shape(d, 0.16f, 1.1f, 0.16f, new Quaternionf().rotateY((float) a).rotateZ(0.35f), 5);
                hands.add(d);
            }
        }
        if (hands.isEmpty()) {
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * 2 * i / 6;
                Display d = Deko.block(c.p, c.l, at.add(Math.cos(a) * 2, -0.1, Math.sin(a) * 2), Blocks.SCULK.defaultBlockState(), 0.16f, 0.1f, 0.16f, life + 20);
                Deko.shape(d, 0.16f, 0.9f, 0.16f, new Quaternionf().rotateY((float) a).rotateZ(0.5f), 5);
                hands.add(d);
            }
        }
        Kit.run(c, life, 8, t -> {
            for (LivingEntity e : Kit.area(c, at, 3.4)) {
                Kit.mag(c, e, c.dmg(1.7, "int", 0.04));
                Kit.burst(c, e.position().add(0, 0.3, 0), ParticleTypes.SCULK_SOUL, 3, 0.2, 0.02);
            }
            c.snd(at, SoundEvents.SCULK_BLOCK_SPREAD, 0.7f, 0.8f);
            return true;
        }, () -> Deko.remove(hands));
        return true;
    }

    private static final class Ghost {
        Vec3 at;
        Display d;
        UUID target;
        int wait;
    }

    private static boolean geisterarmee(Cast c) {
        int n = 4 + c.stage / 2;
        int life = c.dur(150);
        List<Ghost> ghosts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Ghost g = new Ghost();
            double a = Math.PI * 2 * i / n;
            g.at = c.pos().add(Math.cos(a) * 1.5, 1.4, Math.sin(a) * 1.5);
            g.d = Deko.item(c.p, c.l, g.at, Items.WITHER_SKELETON_SKULL, 0.8f, life + 10);
            g.wait = i * 4;
            ghosts.add(g);
        }
        c.snd(SoundEvents.SOUL_ESCAPE, 1.4f, 0.6f);
        c.snd(SoundEvents.WITHER_AMBIENT, 0.4f, 1.6f);
        Kit.run(c, life, 1, t -> {
            for (int i = 0; i < n; i++) {
                Ghost g = ghosts.get(i);
                LivingEntity e = g.target != null && c.l.getEntity(g.target) instanceof LivingEntity x && Kit.valid(c.p, x) && x.distanceToSqr(c.p) < 20 * 20 ? x : null;
                if (e == null) {
                    g.target = null;
                    if (t % 6 == i % 6) {
                        LivingEntity near = Kit.nearest(c, c.pos(), 13, null);
                        if (near != null) {
                            List<LivingEntity> all = Kit.area(c, c.pos(), 13);
                            g.target = all.get(c.rnd().nextInt(Math.min(all.size(), 5))).getUUID();
                        }
                    }
                }
                double a = t * 0.09 + Math.PI * 2 * i / n;
                Vec3 goal = e == null || g.wait > 8 ? c.pos().add(Math.cos(a) * 2, 1.7 + Math.sin(t * 0.15 + i) * 0.2, Math.sin(a) * 2) : Kit.mid(e);
                Vec3 v = goal.subtract(g.at);
                double len = v.length(), step = Math.min(len, e == null ? 0.35 : 0.55);
                if (len > 1e-3) g.at = g.at.add(v.scale(step / len));
                Deko.move(g.d, g.at);
                if (t % 3 == 0) {
                    Deko.turn(g.d, new Quaternionf().rotateY((float) Math.atan2(v.x, v.z)), 0.8f);
                    c.l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, g.at.x, g.at.y, g.at.z, 1, 0.08, 0.08, 0.08, 0);
                }
                if (g.wait > 0) g.wait--;
                else if (e != null && len < 0.9) {
                    Kit.mag(c, e, c.dmg(2.2, "int", 0.05));
                    Kit.burst(c, Kit.mid(e), ParticleTypes.SOUL, 4, 0.2, 0.03);
                    c.snd(g.at, SoundEvents.WITHER_SKELETON_HURT, 0.4f, 1.5f);
                    g.wait = 22;
                }
            }
            return true;
        }, () -> {
            for (Ghost g : ghosts) {
                if (c.ok()) Kit.burst(c, g.at, ParticleTypes.SOUL, 6, 0.2, 0.03);
                Deko.remove(g.d);
            }
        });
        return true;
    }

    private static boolean hinterhalt(Cast c) {
        LivingEntity t = Kit.aim(c, 12);
        if (t == null) {
            Msg.actionbar(c.p, Msg.t("Kein Ziel im Blick", ChatFormatting.GRAY));
            return false;
        }
        Vec3 face = Vec3.directionFromRotation(0, t.getYRot());
        double gap = 0.9 + t.getBbWidth() * 0.5;
        Vec3 spot = null;
        // Erst der Ruecken, sonst die Seiten, sonst davor.
        for (double turn : new double[]{Math.PI, Math.PI * 0.75, -Math.PI * 0.75, Math.PI / 2, -Math.PI / 2, 0}) {
            Vec3 q = t.position().add(face.yRot((float) turn).scale(gap));
            if (Kit.canStepTo(c.p, q)) { spot = q; break; }
        }
        if (spot == null) {
            Msg.actionbar(c.p, Msg.t("Kein freier Platz beim Ziel", ChatFormatting.GRAY));
            return false;
        }
        boolean behind = spot.subtract(t.position()).normalize().dot(face) < -0.3;
        Kit.burst(c, c.pos().add(0, 1, 0), ParticleTypes.SQUID_INK, 25, 0.3, 0.03);
        Vec3 d = t.position().subtract(spot);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        Kit.teleport(c.p, spot, yaw, 8f);
        c.snd(spot, SoundEvents.ENDERMAN_TELEPORT, 0.7f, 1.2f);
        Kit.later(c, 3, () -> {
            if (!Kit.valid(c.p, t)) return;
            Kit.phys(c, t, c.dmg(7, "agi", 0.17) * (behind ? 1.4 : 1));
            Kit.burst(c, Kit.mid(t), ParticleTypes.DAMAGE_INDICATOR, behind ? 14 : 6, 0.3, 0.2);
            Kit.burst(c, Kit.mid(t), Effects.dust(DARK, 1.6f), 16, 0.4, 0);
            c.snd(SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.6f);
        });
        return true;
    }

    private static boolean schwarzeStunde(Cast c) {
        int life = c.dur(120);
        double r = 10.5 + c.stage * 0.3;
        Vec3 at = c.pos();
        c.snd(SoundEvents.WARDEN_ROAR, 0.9f, 0.6f);
        c.snd(SoundEvents.WITHER_SPAWN, 0.4f, 0.5f);
        Kit.run(c, life, 1, t -> {
            if (t < 12) Kit.ring(c, at, r * t / 12, Effects.dust(DARK, 2.2f), 40);
            else if (t % 10 == 0) Kit.ring(c, at.add(0, (t % 30) * 0.06, 0), r, Effects.dust(DARK, 2f), 60);
            double a = c.rnd().nextDouble() * Math.PI * 2, q = Math.sqrt(c.rnd().nextDouble()) * r;
            Kit.burst(c, at.add(Math.cos(a) * q, 0.4 + c.rnd().nextDouble() * 2, Math.sin(a) * q), ParticleTypes.SQUID_INK, 5, 0.5, 0.01);
            if (t % 15 != 10) return true;
            for (LivingEntity e : Kit.area(c, at, r)) {
                boolean big = Kit.boss(e) || Kit.elite(e);
                if (!big && e.getHealth() < e.getMaxHealth() * 0.15f) {
                    Kit.mag(c, e, e.getMaxHealth() * 2.5);
                    Kit.burst(c, Kit.mid(e), ParticleTypes.SCULK_SOUL, 16, 0.3, 0.06);
                    c.snd(Kit.mid(e), SoundEvents.SOUL_ESCAPE, 1f, 0.8f);
                    continue;
                }
                Kit.mag(c, e, c.dmg(2.6, "int", 0.065));
                Kit.effect(c, e, MobEffects.WEAKNESS, 40, 0);
                Kit.slow(c, e, 30, 0);
            }
            if (c.p.distanceToSqr(at) < r * r) c.p.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 0, true, false, true));
            c.snd(at, SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.7f);
            return true;
        }, null);
        return true;
    }
}
