package dev.awakened.server.system.skills;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pfad der Klinge: Nahkampf, Staerke. */
final class PathKlinge {
    private PathKlinge() {}

    static void register() {
        SkillPath k = SkillPath.KLINGE;
        SkillBook.aktiv(k, 1, "klingensturm", "Klingensturm", Items.IRON_SWORD, 18, 14, PathKlinge::klingensturm,
                "Schwebende Klingen kreisen um dich und", "schneiden alles in deiner Nähe.");
        SkillBook.aktiv(k, 1, "sichelwurf", "Sichelwurf", Items.IRON_HOE, 12, 7, PathKlinge::sichelwurf,
                "Eine Sichel fliegt geradeaus, kehrt zu dir", "zurück und trifft auf beiden Wegen.");
        SkillBook.schub(k, 2, "sprunghieb", "Sprunghieb", Items.IRON_AXE, 20, 10, PathKlinge::sprunghieb,
                "Spring ab und schlag bei der Landung", "den Boden unter dir auf.");
        SkillBook.aktiv(k, 2, "kontermoment", "Kontermoment", Items.AMETHYST_SHARD, 10, 9, PathKlinge::kontermoment,
                "Kurze Abwehrhaltung: der nächste Angriff", "im richtigen Moment wird pariert", "und hart beantwortet.");
        SkillBook.aktiv(k, 3, "spannungshieb", "Spannungshieb", Items.BLAZE_ROD, 24, 12, PathKlinge::spannungshieb,
                "Schleichen halten lädt den Hieb auf,", "loslassen schlägt zu. Voll geladen reicht", "er am weitesten.");
        SkillBook.schub(k, 3, "klingenpfad", "Klingenpfad", Items.DIAMOND_SWORD, 26, 13, PathKlinge::klingenpfad,
                "Du gleitest durch deine Gegner. Einen", "Herzschlag später klaffen die Schnitte auf.");
        SkillBook.kombo(k, "dreiklang", "Dreiklang", Items.NOTE_BLOCK, 22, 10, false, List.of(SkillKey.F, SkillKey.Q, SkillKey.R), PathKlinge::dreiklang,
                "Drei Hiebe, jeder weiter und schwerer", "als der vorige.");
        SkillBook.ultimativ(k, "schnittreigen", "Schnittreigen", Items.NETHERITE_SWORD, 40, 60, PathKlinge::schnittreigen,
                "Drei Sekunden lang schneiden unsichtbare", "Klingen rings um dich, am Ende alle zugleich.");
    }

    private static void slash(Cast c, LivingEntity t) {
        Vec3 m = Kit.mid(t);
        c.l.sendParticles(ParticleTypes.SWEEP_ATTACK, m.x, m.y, m.z, 1, 0.2, 0.2, 0.2, 0);
        c.l.sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 5, 0.25, 0.3, 0.25, 0.2);
    }

    private static boolean klingensturm(Cast c) {
        int n = 4 + c.stage / 2;
        int life = c.dur(70);
        List<Display> blades = new ArrayList<>();
        for (int i = 0; i < n; i++) blades.add(Deko.item(c.p, c.l, c.pos().add(0, 1, 0), Items.IRON_SWORD, 0.9f, life + 10));
        c.snd(SoundEvents.TRIDENT_RIPTIDE_1, 0.8f, 1.4f);
        Kit.run(c, life, 1, t -> {
            double r = Math.min(2.4, 0.8 + t * 0.12);
            for (int i = 0; i < n; i++) {
                double a = t * 0.34 + Math.PI * 2 * i / n;
                Vec3 at = c.pos().add(Math.cos(a) * r, 0.95 + Math.sin(t * 0.2 + i) * 0.15, Math.sin(a) * r);
                Deko.move(blades.get(i), at);
                if (t % 2 == 0) Deko.turn(blades.get(i), new Quaternionf().rotateY((float) -a).rotateX(1.5708f).rotateZ(0.785f), 0.9f);
                if (t % 4 == 0) c.l.sendParticles(Effects.dust(0xDDE6F0, 0.8f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            if (t % 8 == 4) {
                List<LivingEntity> hit = Kit.area(c, c.pos(), 3.1);
                for (LivingEntity e : hit) {
                    Kit.phys(c, e, c.dmg(2.0, "str", 0.045));
                    slash(c, e);
                }
                c.snd(SoundEvents.PLAYER_ATTACK_SWEEP, hit.isEmpty() ? 0.3f : 0.8f, 1.5f);
            }
            return true;
        }, () -> Deko.remove(blades));
        return true;
    }

    private static boolean sichelwurf(Cast c) {
        Vec3 dir = c.look();
        Vec3[] at = {c.eye().add(0, -0.4, 0).add(dir.scale(0.6))};
        Display d = Deko.item(c.p, c.l, at[0], Items.IRON_HOE, 1.1f, 80);
        Set<Entity> out = new HashSet<>(), back = new HashSet<>();
        boolean[] home = {false};
        c.snd(SoundEvents.TRIDENT_THROW, 0.9f, 1.5f);
        Kit.run(c, 60, 1, t -> {
            Vec3 from = at[0];
            if (!home[0]) {
                Vec3 to = Kit.reach(c, from, dir, 1.1);
                at[0] = to;
                if (t >= 10 + c.stage || to.distanceTo(from) < 0.8) {
                    home[0] = true;
                    c.snd(at[0], SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.8f);
                }
            } else {
                Vec3 v = c.pos().add(0, 1.1, 0).subtract(from);
                double len = v.length();
                if (len < 1.4) {
                    c.snd(SoundEvents.TRIDENT_RETURN, 0.7f, 1.6f);
                    return false;
                }
                at[0] = from.add(v.scale(1.25 / len));
            }
            Deko.move(d, at[0]);
            Deko.turn(d, new Quaternionf().rotateX(1.5708f).rotateZ(t * 1.1f), 1.1f);
            Kit.burst(c, at[0], ParticleTypes.CRIT, 2, 0.1, 0.02);
            for (LivingEntity e : Kit.along(c, from, at[0], 0.9)) {
                if (!(home[0] ? back : out).add(e)) continue;
                Kit.phys(c, e, c.dmg(3.6, "str", 0.09));
                slash(c, e);
            }
            return true;
        }, () -> Deko.remove(d));
        return true;
    }

    private static boolean sprunghieb(Cast c) {
        Vec3 f = c.flat();
        if (!Kit.launch(c.p, new Vec3(f.x * 1.05, 0.72, f.z * 1.05))) return false;
        c.snd(SoundEvents.BREEZE_JUMP, 0.8f, 0.9f);
        Kit.burst(c, c.pos(), ParticleTypes.CLOUD, 10, 0.3, 0.05);
        Kit.run(c, 45, 1, t -> {
            c.p.fallDistance = 0;
            Kit.burst(c, c.pos().add(0, 0.6, 0), ParticleTypes.CRIT, 2, 0.2, 0.05);
            if (t < 5 || !Kit.grounded(c.p)) return true;
            Vec3 at = c.pos();
            for (int i = 1; i <= 3; i++) {
                int ring = i;
                Kit.later(c, i, () -> Kit.ring(c, at, ring * 1.15, ParticleTypes.CLOUD, 14 * ring));
            }
            Kit.burst(c, at.add(0, 0.3, 0), ParticleTypes.EXPLOSION, 2, 0.6, 0);
            c.snd(SoundEvents.MACE_SMASH_GROUND, 1f, 0.9f);
            for (LivingEntity e : Kit.area(c, at, 3.5)) {
                Kit.phys(c, e, c.dmg(6, "str", 0.14));
                Kit.away(c, e, at, 0.55, 0.42);
            }
            return false;
        }, null);
        return true;
    }

    private static boolean kontermoment(Cast c) {
        int window = 11 + c.stage;
        Rt.of(c.p).set("konter", window, c);
        c.snd(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.7f);
        Kit.run(c, window, 2, t -> {
            if (!Rt.of(c.p).has("konter")) return false;
            Vec3 at = c.eye().add(c.look().scale(0.9)).add(0, -0.3, 0);
            Kit.burst(c, at, ParticleTypes.ENCHANTED_HIT, 3, 0.25, 0.02);
            return true;
        }, null);
        return true;
    }

    /** Vom Schadenshaken: ein Angriff fiel ins Zeitfenster. */
    static void counter(Cast c, LivingEntity a) {
        Msg.actionbar(c.p, Msg.t("Pariert!", ChatFormatting.WHITE, ChatFormatting.BOLD));
        c.snd(SoundEvents.ANVIL_LAND, 0.5f, 1.9f);
        c.snd(SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.8f);
        Kit.ring(c, c.pos().add(0, 0.9, 0), 1.2, ParticleTypes.ENCHANTED_HIT, 20);
        if (!a.isAlive() || a.distanceTo(c.p) > 7) return;
        Kit.phys(c, a, c.dmg(8, "str", 0.2));
        slash(c, a);
        Kit.root(c, a, 16);
        Kit.away(c, a, c.pos(), 0.6, 0.25);
    }

    private static boolean spannungshieb(Cast c) {
        Rt rt = Rt.of(c.p);
        if (rt.charging >= 0) return false;
        rt.charging = 0;
        int full = 36;
        c.snd(SoundEvents.BEACON_AMBIENT, 1f, 1.6f);
        Kit.run(c, 70, 1, t -> {
            boolean hold = c.p.isShiftKeyDown();
            if (hold && t < 60) {
                rt.charging = Math.min(1, t / (double) full);
                double r = 1.6 - rt.charging;
                if (t % 2 == 0) Kit.ring(c, c.pos().add(0, 0.8, 0), r, Effects.dust(rt.charging >= 1 ? 0xFFD24A : 0xDDE6F0, 1f), 10);
                if (t == full) c.snd(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.8f);
                return true;
            }
            double q = Math.max(0.15, rt.charging);
            double len = 3 + 5 * q;
            Vec3 a = c.eye().add(0, -0.4, 0), b = Kit.reach(c, a, c.look(), len);
            for (int i = 0; i < 3; i++) Kit.arc(c, 1.5 + (len - 1.5) * i / 2, (i - 1) * 0.35, i == 2 ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK);
            Kit.line(c, a, b, Effects.dust(0xFFE9A8, 1.6f), 0.25);
            c.snd(SoundEvents.PLAYER_ATTACK_STRONG, 1f, (float) (1.2 - q * 0.6));
            if (q > 0.9) c.snd(SoundEvents.MACE_SMASH_AIR, 1f, 0.8f);
            double dmg = c.dmg(3 + 8 * q, "str", 0.08 + 0.2 * q);
            for (LivingEntity e : Kit.along(c, a, b, 1.1 + q)) {
                Kit.phys(c, e, dmg);
                slash(c, e);
                Kit.push(c, e, c.flat().scale(0.5 + q * 0.6).add(0, 0.2 + q * 0.15, 0));
            }
            return false;
        }, () -> rt.charging = -1);
        return true;
    }

    private static boolean klingenpfad(Cast c) {
        Vec3 look = c.look();
        Vec3 dir = new Vec3(look.x, Math.max(-0.3, Math.min(0.3, look.y)), look.z).normalize();
        Vec3 a = c.pos(), b = Kit.blinkTarget(c.p, dir, 6.5 + c.stage * 0.3);
        if (b == null) {
            Msg.actionbar(c.p, Msg.t("Kein Platz vor dir", ChatFormatting.GRAY));
            return false;
        }
        List<LivingEntity> marked = Kit.along(c, a.add(0, 1, 0), b.add(0, 1, 0), 1.5);
        Kit.teleport(c.p, b, c.p.getYRot(), c.p.getXRot());
        Kit.line(c, a.add(0, 1, 0), b.add(0, 1, 0), ParticleTypes.SWEEP_ATTACK, 1.2);
        Kit.line(c, a.add(0, 0.9, 0), b.add(0, 0.9, 0), Effects.dust(0xF0F4FF, 1.2f), 0.2);
        c.snd(b, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
        Kit.later(c, 11, () -> {
            for (LivingEntity e : marked) {
                if (!Kit.valid(c.p, e)) continue;
                Vec3 m = Kit.mid(e);
                for (int i = 0; i < 3; i++) {
                    Vec3 v = new Vec3(c.rnd().nextDouble() - 0.5, c.rnd().nextDouble() - 0.5, c.rnd().nextDouble() - 0.5).normalize();
                    Kit.line(c, m.subtract(v), m.add(v), ParticleTypes.CRIT, 0.3);
                }
                Kit.phys(c, e, c.dmg(6.5, "str", 0.16));
                slash(c, e);
            }
            if (!marked.isEmpty()) c.snd(SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.7f);
        });
        return true;
    }

    private static boolean dreiklang(Cast c) {
        double[] range = {3.2, 4.2, 5.4}, base = {2.6, 3.6, 5.6}, per = {0.06, 0.08, 0.13};
        for (int i = 0; i < 3; i++) {
            int n = i;
            Tasks.later(1 + i * 5, () -> {
                if (!c.ok()) return;
                Kit.arc(c, range[n] - 0.6, n == 0 ? 0.5 : n == 1 ? -0.5 : 0, ParticleTypes.SWEEP_ATTACK);
                Kit.arc(c, range[n], n == 0 ? 0.5 : n == 1 ? -0.5 : 0, ParticleTypes.CRIT);
                c.snd(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.4f - n * 0.3f);
                c.snd(SoundEvents.NOTE_BLOCK_CHIME, 0.8f, 0.8f + n * 0.4f);
                for (LivingEntity e : Kit.cone(c, range[n], 0.35)) {
                    Kit.phys(c, e, c.dmg(base[n], "str", per[n]));
                    if (n == 2) Kit.away(c, e, c.pos(), 0.8, 0.3);
                }
            });
        }
        return true;
    }

    private static boolean schnittreigen(Cast c) {
        c.snd(SoundEvents.BELL_RESONATE, 1f, 1.8f);
        List<Display> blades = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            Display d = Deko.item(c.p, c.l, c.pos().add(Math.cos(a) * 1.8, 2.6, Math.sin(a) * 1.8), Items.NETHERITE_SWORD, 1.2f, 90);
            Deko.turn(d, new Quaternionf().rotateY((float) -a).rotateZ(2.356f), 1.2f);
            blades.add(d);
        }
        double r = 7 + c.stage * 0.3;
        Kit.run(c, 60, 1, t -> {
            for (int i = 0; i < blades.size(); i++) {
                double a = t * 0.2 + Math.PI * 2 * i / 8;
                Deko.move(blades.get(i), c.pos().add(Math.cos(a) * 1.8, 2.4, Math.sin(a) * 1.8));
            }
            if (t % 2 != 0) return true;
            List<LivingEntity> in = Kit.area(c, c.pos(), r);
            if (in.isEmpty()) return true;
            LivingEntity e = in.get(c.rnd().nextInt(in.size()));
            Vec3 m = Kit.mid(e);
            Vec3 v = new Vec3(c.rnd().nextDouble() - 0.5, (c.rnd().nextDouble() - 0.5) * 0.6, c.rnd().nextDouble() - 0.5).normalize().scale(1.4);
            Kit.line(c, m.subtract(v), m.add(v), Effects.dust(0xF4F8FF, 1f), 0.15);
            Kit.phys(c, e, c.dmg(2.2, "str", 0.05));
            slash(c, e);
            if (t % 4 == 0) c.snd(m, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.6f + c.rnd().nextFloat() * 0.3f);
            return true;
        }, () -> {
            Deko.remove(blades);
            if (!c.ok()) return;
            c.snd(SoundEvents.TRIDENT_THUNDER, 0.6f, 1.6f);
            Kit.ring(c, c.pos().add(0, 0.8, 0), r * 0.6, ParticleTypes.SWEEP_ATTACK, 24);
            for (LivingEntity e : Kit.area(c, c.pos(), r)) {
                Kit.phys(c, e, c.dmg(8, "str", 0.2));
                slash(c, e);
            }
        });
        return true;
    }
}
