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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Pfad des Bluts: eigenes Leben gegen Kraft. */
final class PathBlut {
    private PathBlut() {}

    private static final int RED = 0xA00018;

    static void register() {
        SkillPath k = SkillPath.BLUT;
        SkillBook.aktiv(k, 1, "aderlass", "Aderlass", Items.REDSTONE, 10, 7, PathBlut::aderlass,
                "Opfere 10 % deines Lebens: Speere aus Blut", "fächern vor dir auf.");
        SkillBook.aktiv(k, 1, "blutmal", "Blutmal", Items.DYE.pick(net.minecraft.world.item.DyeColor.RED), 14, 12, PathBlut::blutmal,
                "Das Ziel merkt sich 6 Sekunden lang deinen", "Schaden. Dann platzt das Mal auf.");
        SkillBook.aktiv(k, 2, "blutbande", "Blutbande", Items.LEAD, 20, 15, PathBlut::blutbande,
                "Fäden binden bis zu fünf Gegner an dich", "und saugen Leben. Abstand reißt sie ab.");
        SkillBook.aktiv(k, 2, "karmesinregen", "Karmesinregen", Items.CRIMSON_FUNGUS, 22, 16, PathBlut::karmesinregen,
                "Blutiger Regen am anvisierten Ort. Wer", "darin bleibt, blutet immer stärker.");
        SkillBook.aktiv(k, 3, "blutrausch", "Blutrausch", Items.NETHER_WART, 24, 28, PathBlut::blutrausch,
                "Opfere 15 % deines Lebens: stärker, schneller,", "deine Hiebe heilen. Du steckst mehr ein.");
        SkillBook.aktiv(k, 3, "blutdorn", "Blutdorn", Items.WITHER_ROSE, 22, 20, PathBlut::blutdorn,
                "Dornen aus Blut: wer dich trifft,", "wird gestochen und blutet.");
        SkillBook.kombo(k, "herzschlag", "Herzschlag", Items.HEART_OF_THE_SEA, 22, 13, false, List.of(SkillKey.Q, SkillKey.Q, SkillKey.R), PathBlut::herzschlag,
                "Drei Schläge, drei Wellen. Je mehr Gegner", "sie treffen, desto mehr heilst du.");
        SkillBook.ultimativ(k, "scharlachstunde", "Scharlachstunde", Items.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED), 45, 75, PathBlut::scharlachstunde,
                "Ein roter Mond steht über dir. Sterbende", "Gegner bersten und reißen andere mit.");
    }

    private static boolean aderlass(Cast c) {
        if (!Kit.sacrifice(c, 0.10)) return false;
        c.snd(SoundEvents.HONEY_BLOCK_BREAK, 1f, 0.6f);
        c.snd(SoundEvents.TRIDENT_THROW, 0.9f, 0.8f);
        int n = 5;
        Set<UUID> hit = new HashSet<>();
        for (int i = 0; i < n; i++) {
            Vec3 dir = c.look().yRot((float) Math.toRadians((i - (n - 1) / 2.0) * 11)).normalize();
            Vec3[] at = {c.eye().add(0, -0.4, 0)};
            Display d = Deko.block(c.p, c.l, at[0], Blocks.REDSTONE_BLOCK.defaultBlockState(), 0.12f, 1f, 0.12f, 30);
            Deko.shape(d, 0.12f, 1f, 0.12f, new Quaternionf().rotateTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z), 1);
            Kit.run(c, 10, 1, t -> {
                Vec3 a = at[0], b = Kit.reach(c, a, dir, 1.1);
                at[0] = b;
                Deko.move(d, b);
                Kit.line(c, a, b, Effects.dust(RED, 1f), 0.4);
                for (LivingEntity e : Kit.along(c, a, b, 0.6)) {
                    if (!hit.add(e.getUUID())) continue;
                    Kit.phys(c, e, c.dmg(6, "vit", 0.13));
                    Kit.burst(c, Kit.mid(e), ParticleTypes.DAMAGE_INDICATOR, 5, 0.2, 0.1);
                }
                return b.distanceTo(a) > 0.7;
            }, () -> Deko.remove(d));
        }
        return true;
    }

    private static boolean blutmal(Cast c) {
        LivingEntity t = Kit.aim(c, 16);
        if (t == null) {
            Msg.actionbar(c.p, Msg.t("Kein Ziel im Blick", ChatFormatting.GRAY));
            return false;
        }
        Rt rt = Rt.of(c.p);
        UUID id = t.getUUID();
        rt.markTarget = id;
        rt.markStored = c.dmg(3, "vit", 0.06);
        Display d = Deko.item(c.p, c.l, Kit.mid(t), Items.REDSTONE, 0.7f, 150);
        c.snd(Kit.mid(t), SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1.2f);
        Kit.mag(c, t, c.dmg(1, "vit", 0.02));
        Vec3[] last = {t.position()};
        Kit.run(c, 120, 2, n -> {
            if (!id.equals(rt.markTarget)) return false;
            if (!t.isAlive() || t.level() != c.l) return false;
            last[0] = t.position();
            Deko.move(d, t.position().add(0, t.getBbHeight() + 0.5, 0));
            Deko.turn(d, new Quaternionf().rotateY(n * 0.25f), 0.7f);
            if (n % 10 == 0) {
                Kit.burst(c, Kit.mid(t), Effects.dust(RED, 1f), 6, 0.3, 0);
                c.snd(Kit.mid(t), SoundEvents.WARDEN_HEARTBEAT, 0.6f, 1.4f);
            }
            return true;
        }, () -> {
            Deko.remove(d);
            if (!id.equals(rt.markTarget)) return;
            rt.markTarget = null;
            double stored = Math.min(rt.markStored, c.dmg(14, "vit", 0.35));
            rt.markStored = 0;
            if (!c.ok()) return;
            Vec3 at = last[0].add(0, 0.9, 0);
            Kit.burst(c, at, Effects.dust(RED, 2f), 50, 0.7, 0);
            Kit.burst(c, at, ParticleTypes.EXPLOSION, 1, 0, 0);
            c.snd(at, SoundEvents.HONEY_BLOCK_BREAK, 1.4f, 0.5f);
            for (LivingEntity e : Kit.area(c, last[0], 2.6)) Kit.mag(c, e, e == t ? stored : stored * 0.35);
        });
        return true;
    }

    private static boolean blutbande(Cast c) {
        List<LivingEntity> bound = new ArrayList<>();
        for (LivingEntity e : Kit.area(c, c.pos(), 8)) if (bound.size() < 5) bound.add(e);
        if (bound.isEmpty()) {
            Msg.actionbar(c.p, Msg.t("Kein Gegner in Reichweite", ChatFormatting.GRAY));
            return false;
        }
        c.snd(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 1.4f);
        Kit.run(c, c.dur(80), 2, t -> {
            bound.removeIf(e -> !Kit.valid(c.p, e) || e.distanceToSqr(c.p) > 100 || !c.p.hasLineOfSight(e));
            if (bound.isEmpty()) return false;
            for (LivingEntity e : bound) {
                Vec3 a = c.pos().add(0, 1, 0), b = Kit.mid(e);
                Vec3 q = a.add(b.subtract(a).scale(1 - (t * 0.13) % 1));
                if (t % 2 == 0) Kit.line(c, a, b, Effects.dust(RED, 0.6f), 0.6);
                c.l.sendParticles(Effects.dust(0xFF3048, 1.3f), q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0);
                if (t % 5 == 4) {
                    float dealt = Kit.mag(c, e, c.dmg(1.5, "vit", 0.034));
                    Kit.heal(c.p, dealt * 0.12);
                    Kit.slow(c, e, 14, 0);
                }
            }
            return true;
        }, null);
        return true;
    }

    private static boolean karmesinregen(Cast c) {
        Vec3 at = Kit.ground(c, 16);
        double r = 4;
        Map<UUID, Integer> stacks = new HashMap<>();
        c.snd(at, SoundEvents.TRIDENT_RIPTIDE_1, 0.5f, 0.5f);
        Kit.run(c, c.dur(100), 1, t -> {
            for (int i = 0; i < 4; i++) {
                double a = c.rnd().nextDouble() * Math.PI * 2, q = Math.sqrt(c.rnd().nextDouble()) * r;
                Vec3 o = at.add(Math.cos(a) * q, 3.5, Math.sin(a) * q);
                c.l.sendParticles(ParticleTypes.FALLING_LAVA, o.x, o.y, o.z, 1, 0, 0, 0, 0);
                c.l.sendParticles(Effects.dust(RED, 0.9f), o.x, at.y + c.rnd().nextDouble() * 3, o.z, 1, 0, 0.3, 0, 0);
            }
            if (t % 20 == 0) Kit.ring(c, at, r, Effects.dust(RED, 1.3f), 26);
            if (t % 10 != 5) return true;
            Set<UUID> in = new HashSet<>();
            for (LivingEntity e : Kit.area(c, at, r)) {
                in.add(e.getUUID());
                int n = Math.min(6, stacks.merge(e.getUUID(), 1, Integer::sum));
                Kit.mag(c, e, c.dmg(0.8, "vit", 0.018) * (1 + 0.25 * n));
                if (n >= 4) Kit.burst(c, Kit.mid(e), ParticleTypes.DAMAGE_INDICATOR, 2, 0.2, 0.05);
            }
            stacks.keySet().retainAll(in);
            return true;
        }, null);
        return true;
    }

    private static boolean blutrausch(Cast c) {
        if (!Kit.sacrifice(c, 0.15)) return false;
        int life = c.dur(160);
        Rt.of(c.p).set("rausch", life, c);
        c.p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, life, 0, true, false, true));
        c.p.addEffect(new MobEffectInstance(MobEffects.HASTE, life, 1, true, false, true));
        c.p.addEffect(new MobEffectInstance(MobEffects.SPEED, life, 0, true, false, true));
        c.snd(SoundEvents.RAVAGER_ROAR, 0.7f, 1.3f);
        Kit.run(c, life, 5, t -> {
            Kit.burst(c, c.pos().add(0, 1, 0), Effects.dust(0xD01028, 1.1f), 5, 0.35, 0);
            if (t % 4 == 0) c.snd(SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1.5f);
            return Rt.of(c.p).has("rausch");
        }, null);
        return true;
    }

    private static boolean blutdorn(Cast c) {
        int life = c.dur(130);
        Rt.of(c.p).set("dorn", life, c);
        c.snd(SoundEvents.THORNS_HIT, 1f, 0.6f);
        List<Display> thorns = new ArrayList<>();
        for (int i = 0; i < 6; i++) thorns.add(Deko.block(c.p, c.l, c.pos(), Blocks.NETHER_WART_BLOCK.defaultBlockState(), 0.1f, 0.7f, 0.1f, life + 10));
        Kit.run(c, life, 1, t -> {
            for (int i = 0; i < thorns.size(); i++) {
                double a = t * 0.05 + Math.PI * 2 * i / thorns.size();
                Deko.move(thorns.get(i), c.pos().add(Math.cos(a) * 0.6, 0.6 + (i % 2) * 0.4, Math.sin(a) * 0.6));
                if (t % 4 == 0) Deko.shape(thorns.get(i), 0.1f, 0.7f, 0.1f, new Quaternionf().rotateY((float) -a).rotateZ(-1.1f), 4);
            }
            return Rt.of(c.p).has("dorn");
        }, () -> Deko.remove(thorns));
        return true;
    }

    /** Vom Schadenshaken (einen Tick spaeter): Angreifer stechen. */
    static void thorn(Cast c, LivingEntity a, float taken) {
        if (!Kit.valid(c.p, a) || a.distanceTo(c.p) > 8) return;
        Kit.phys(c, a, Math.min(taken * 0.35, c.dmg(6, "vit", 0.15)) + c.dmg(1.2, "vit", 0.03));
        Kit.line(c, c.pos().add(0, 1, 0), Kit.mid(a), Effects.dust(RED, 0.9f), 0.3);
        c.snd(Kit.mid(a), SoundEvents.THORNS_HIT, 0.7f, 1.2f);
        int[] n = {0};
        Kit.run(c, 60, 20, t -> {
            if (!Kit.valid(c.p, a)) return false;
            if (n[0]++ > 0) {
                Kit.mag(c, a, c.dmg(0.7, "vit", 0.016));
                Kit.burst(c, Kit.mid(a), Effects.dust(RED, 1f), 6, 0.25, 0);
            }
            return true;
        }, null);
    }

    private static boolean herzschlag(Cast c) {
        for (int i = 0; i < 3; i++) {
            int n = i;
            Kit.later(c, 1 + i * 10, () -> {
                double r = 3 + n * 1.1;
                c.snd(SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.8f + n * 0.15f);
                for (int q = 1; q <= 3; q++) Kit.ring(c, c.pos().add(0, 0.3, 0), r * q / 3, Effects.dust(RED, 1.6f), 10 * q);
                int hit = 0;
                for (LivingEntity e : Kit.area(c, c.pos(), r)) {
                    Kit.mag(c, e, c.dmg(2.4 + n * 0.6, "vit", 0.055 + n * 0.01));
                    Kit.away(c, e, c.pos(), 0.35, 0.12);
                    hit++;
                }
                Kit.heal(c.p, Math.min(5, hit) * 0.5);
            });
        }
        return true;
    }

    private static boolean scharlachstunde(Cast c) {
        int life = c.dur(160);
        Rt.of(c.p).set("mond", life, c);
        Display moon = Deko.block(c.p, c.l, c.pos().add(0, 6, 0), Blocks.SHROOMLIGHT.defaultBlockState(), 1.6f, 1.6f, 1.6f, life + 10);
        Display veil = Deko.block(c.p, c.l, c.pos().add(0, 6, 0), Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState(), 1.9f, 1.9f, 1.9f, life + 10);
        c.snd(SoundEvents.WITHER_SPAWN, 0.5f, 1.4f);
        c.snd(SoundEvents.BELL_RESONATE, 1f, 0.5f);
        Kit.run(c, life, 1, t -> {
            Vec3 at = c.pos().add(0, 5.6, 0);
            Deko.move(moon, at);
            Deko.move(veil, at.add(0, -0.15, 0));
            if (t % 4 == 0) {
                Deko.shape(moon, 1.6f, 1.6f, 1.6f, new Quaternionf().rotateY(t * 0.03f), 4);
                Deko.shape(veil, 1.9f, 1.9f, 1.9f, new Quaternionf().rotateY(-t * 0.02f), 4);
                Kit.ring(c, c.pos(), 8, Effects.dust(RED, 1.2f), 30);
            }
            if (t % 20 == 15) {
                for (LivingEntity e : Kit.area(c, c.pos(), 8)) {
                    float dealt = Kit.mag(c, e, c.dmg(2.4, "vit", 0.055));
                    Kit.heal(c.p, dealt * 0.08);
                    Kit.line(c, at, Kit.mid(e), Effects.dust(0xFF3048, 0.7f), 0.7);
                }
            }
            return Rt.of(c.p).has("mond");
        }, () -> {
            Deko.remove(moon);
            Deko.remove(veil);
        });
        return true;
    }

    /** Ein Gegner fiel unter dem roten Mond: hoechstens alle 4 Ticks eine Explosion. */
    static void moonBurst(Cast c, Vec3 at) {
        Rt rt = Rt.of(c.p);
        if (rt.has("mondpause")) return;
        rt.set("mondpause", 4, null);
        Kit.burst(c, at.add(0, 0.9, 0), Effects.dust(RED, 2f), 40, 0.8, 0);
        Kit.burst(c, at.add(0, 0.6, 0), ParticleTypes.EXPLOSION, 1, 0, 0);
        c.snd(at, SoundEvents.HONEY_BLOCK_BREAK, 1.2f, 0.6f);
        for (LivingEntity e : Kit.area(c, at, 3)) Kit.mag(c, e, c.dmg(4, "vit", 0.09));
        Kit.heal(c.p, 1);
    }
}
