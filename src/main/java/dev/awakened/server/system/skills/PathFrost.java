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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Pfad des Frosts: Raum, Zeit und Eis. */
final class PathFrost {
    private PathFrost() {}

    private static final int ICE = 0x9FE0FF;

    static void register() {
        SkillPath k = SkillPath.FROST;
        SkillBook.aktiv(k, 1, "eislanzen", "Eislanzen", Items.ICE, 14, 7, PathFrost::eislanzen,
                "Lanzen aus Eis schweben über dir und", "schießen nacheinander dorthin, wohin du blickst.");
        SkillBook.aktiv(k, 1, "frostspur", "Frostspur", Items.SNOWBALL, 14, 14, PathFrost::frostspur,
                "Du läufst schneller und lässt Reif zurück,", "der Verfolger bremst und beißt.");
        SkillBook.aktiv(k, 2, "frostmauer", "Frostmauer", Items.PACKED_ICE, 22, 18, PathFrost::frostmauer,
                "Eine Mauer aus Eis hält Gegner auf", "und fängt Geschosse ab.");
        SkillBook.aktiv(k, 2, "reifwelle", "Reifwelle", Items.POWDER_SNOW_BUCKET, 20, 13, PathFrost::reifwelle,
                "Drei Wellen aus Kälte laufen von dir weg.", "Die dritte friert kurz fest.");
        SkillBook.aktiv(k, 3, "zeitlupe", "Zeitlupe", Items.CLOCK, 30, 26, PathFrost::zeitlupe,
                "In einer Kuppel fließt die Zeit zäh:", "Gegner und ihre Geschosse werden langsam.");
        SkillBook.aktiv(k, 3, "gletscherpanzer", "Gletscherpanzer", Items.DIAMOND_CHESTPLATE, 26, 24, PathFrost::gletscherpanzer,
                "Eisplatten kreisen um dich. Jede mildert", "einen Treffer und zersplittert zum Angreifer.");
        SkillBook.kombo(k, "splitterbruch", "Splitterbruch", Items.PRISMARINE_SHARD, 20, 9, false, List.of(SkillKey.F, SkillKey.R), PathFrost::splitterbruch,
                "Verlangsamte Gegner um dich zerbersten,", "die Splitter treffen ihre Nachbarn.");
        SkillBook.ultimativ(k, "weissestille", "Weiße Stille", Items.SNOW_BLOCK, 45, 75, PathFrost::weisseStille,
                "Ein Schneesturm begräbt alles um dich,", "bis am Ende das Eis zerspringt.");
    }

    private static boolean eislanzen(Cast c) {
        int n = 3 + c.stage / 2;
        List<Display> lances = new ArrayList<>();
        for (int i = 0; i < n; i++) lances.add(Deko.block(c.p, c.l, c.eye().add(0, 0.8, 0), Blocks.BLUE_ICE.defaultBlockState(), 0.16f, 0.9f, 0.16f, 80));
        boolean[] shot = new boolean[n];
        c.snd(SoundEvents.GLASS_PLACE, 1f, 1.6f);
        Kit.run(c, 10 + n * 5, 1, t -> {
            Vec3 side = new Vec3(-c.flat().z, 0, c.flat().x);
            for (int i = 0; i < n; i++) {
                if (shot[i]) continue;
                Vec3 at = c.eye().add(0, 0.55 + 0.12 * Math.abs(i - (n - 1) / 2.0) * -1, 0).add(side.scale((i - (n - 1) / 2.0) * 0.55));
                Deko.move(lances.get(i), at);
                if (t == 8 + i * 5) {
                    shot[i] = true;
                    shoot(c, lances.get(i), at);
                }
            }
            return true;
        }, () -> {
            for (int i = 0; i < n; i++) if (!shot[i]) Deko.remove(lances.get(i));
        });
        return true;
    }

    private static void shoot(Cast c, Display d, Vec3 from) {
        LivingEntity t = Kit.aim(c, 20);
        Vec3 goal = t != null ? Kit.mid(t) : c.eye().add(c.look().scale(18));
        Vec3 dir = goal.subtract(from).normalize();
        Vec3[] at = {from};
        Deko.shape(d, 0.16f, 0.9f, 0.16f, new Quaternionf().rotateTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z), 1);
        c.snd(from, SoundEvents.SNOWBALL_THROW, 0.9f, 1.4f);
        Kit.run(c, 16, 1, k -> {
            Vec3 a = at[0], b = Kit.reach(c, a, dir, 1.4);
            at[0] = b;
            Deko.move(d, b);
            Kit.line(c, a, b, ParticleTypes.SNOWFLAKE, 0.35);
            List<LivingEntity> hit = Kit.along(c, a, b, 0.5);
            if (!hit.isEmpty()) {
                LivingEntity e = hit.getFirst();
                Kit.mag(c, e, c.dmg(2.8, "int", 0.065));
                Kit.slow(c, e, 40, 0);
                Kit.burst(c, Kit.mid(e), ParticleTypes.ITEM_SNOWBALL, 12, 0.3, 0.1);
                c.snd(b, SoundEvents.GLASS_BREAK, 0.7f, 1.6f);
                return false;
            }
            return b.distanceTo(a) > 1.1;
        }, () -> Deko.remove(d));
    }

    private static boolean frostspur(Cast c) {
        int life = c.dur(100);
        c.p.addEffect(new MobEffectInstance(MobEffects.SPEED, life, Kit.inDungeon(c.p) ? 0 : 1, true, false, true));
        c.snd(SoundEvents.POWDER_SNOW_PLACE, 1f, 1.2f);
        List<Vec3> trail = new ArrayList<>();
        List<Long> age = new ArrayList<>();
        Kit.run(c, life + 60, 1, t -> {
            if (t < life && t % 4 == 0 && Kit.grounded(c.p) && (trail.isEmpty() || trail.getLast().distanceToSqr(c.pos()) > 0.8)) {
                trail.add(c.pos());
                age.add((long) t);
            }
            while (!age.isEmpty() && age.getFirst() < t - 60) { age.removeFirst(); trail.removeFirst(); }
            if (t % 4 == 0) for (Vec3 q : trail) c.l.sendParticles(ParticleTypes.SNOWFLAKE, q.x, q.y + 0.1, q.z, 1, 0.4, 0.05, 0.4, 0);
            if (t % 10 == 0) {
                Set<UUID> hit = new HashSet<>();
                for (Vec3 q : trail) for (LivingEntity e : Kit.area(c, q, 1.3)) {
                    if (!hit.add(e.getUUID())) continue;
                    Kit.mag(c, e, c.dmg(1.1, "int", 0.026));
                    Kit.slow(c, e, 30, 1);
                }
            }
            return true;
        }, null);
        return true;
    }

    /** Keine echten Bloecke: Anzeige plus Kraftfeld, also kein Rueckbau und kein Trittstein. */
    private static boolean frostmauer(Cast c) {
        Vec3 f = c.flat(), side = new Vec3(-f.z, 0, f.x);
        Vec3 o = c.pos().add(f.scale(2.6));
        int life = c.dur(120);
        double half = 3;
        List<Display> wall = new ArrayList<>();
        float yaw = (float) Math.atan2(f.x, f.z);
        for (int i = -3; i <= 3; i++) {
            float h = 2.4f + (i % 2 == 0 ? 0.35f : 0) + c.rnd().nextFloat() * 0.3f;
            Display d = Deko.block(c.p, c.l, o.add(side.scale(i * 0.95)).add(0, -0.1, 0), (i % 2 == 0 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(), 0.95f, 0.1f, 0.6f, life + 20);
            Deko.shape(d, 0.95f, h, 0.6f, new Quaternionf().rotateY(yaw), 6);
            wall.add(d);
        }
        c.snd(o, SoundEvents.GLASS_PLACE, 1.2f, 0.5f);
        c.snd(o, SoundEvents.POWDER_SNOW_BREAK, 1f, 0.6f);
        Kit.run(c, life, 1, t -> {
            if (t % 2 == 0) {
                for (LivingEntity e : Kit.along(c, o.add(side.scale(-half)).add(0, 0.9, 0), o.add(side.scale(half)).add(0, 0.9, 0), 1.1)) {
                    if (Kit.boss(e)) continue;
                    // Auf die Seite zurueck, auf der das Wesen gerade steht.
                    double s = e.position().subtract(o).dot(f) >= -0.1 ? 1 : -1;
                    Kit.push(c, e, f.scale(0.42 * s).add(0, 0.02, 0));
                    if (t % 20 == 0) {
                        Kit.mag(c, e, c.dmg(1.2, "int", 0.03));
                        Kit.slow(c, e, 30, 1);
                    }
                }
            }
            for (int i = -2; i <= 2; i += 2) {
                for (Projectile pr : Kit.shots(c, o.add(side.scale(i)).add(0, 1.2, 0), 1.5)) {
                    if (Math.abs(pr.position().subtract(o).dot(f)) > 0.9) continue;
                    Kit.burst(c, pr.position(), ParticleTypes.ITEM_SNOWBALL, 8, 0.1, 0.05);
                    c.snd(pr.position(), SoundEvents.GLASS_HIT, 0.8f, 1.4f);
                    pr.discard();
                }
            }
            if (t % 8 == 0) Kit.burst(c, o.add(0, 1.2, 0), ParticleTypes.SNOWFLAKE, 6, 1.4, 0.01);
            return true;
        }, () -> {
            if (c.ok()) {
                c.snd(o, SoundEvents.GLASS_BREAK, 1f, 0.7f);
                Kit.burst(c, o.add(0, 1, 0), ParticleTypes.ITEM_SNOWBALL, 40, 1.4, 0.1);
            }
            Deko.remove(wall);
        });
        return true;
    }

    private static boolean reifwelle(Cast c) {
        Vec3 at = c.pos();
        for (int w = 0; w < 3; w++) {
            int wave = w;
            Kit.later(c, 1 + w * 9, () -> {
                Set<UUID> hit = new HashSet<>();
                c.snd(at, SoundEvents.POWDER_SNOW_STEP, 1.2f, 0.7f + wave * 0.2f);
                Kit.run(c, 9, 1, t -> {
                    double r = 1 + t * 0.65;
                    Kit.ring(c, at, r, ParticleTypes.SNOWFLAKE, 14 + t * 4);
                    if (wave == 2) Kit.ring(c, at, r, Effects.dust(ICE, 1.4f), 14 + t * 3);
                    for (LivingEntity e : Kit.area(c, at, r)) {
                        if (!hit.add(e.getUUID())) continue;
                        Kit.mag(c, e, c.dmg(1.8 + wave * 0.8, "int", 0.04 + wave * 0.02));
                        if (wave == 2) {
                            if (Kit.root(c, e, 24)) Kit.burst(c, Kit.mid(e), ParticleTypes.ITEM_SNOWBALL, 14, 0.3, 0.05);
                        } else Kit.slow(c, e, 40, wave);
                    }
                    return true;
                }, null);
            });
        }
        return true;
    }

    private static boolean zeitlupe(Cast c) {
        Vec3 at = c.pos();
        int life = c.dur(110);
        double r = 6.5 + c.stage * 0.2;
        Map<UUID, Vec3> slowed = new HashMap<>();
        Set<UUID> bosses = new HashSet<>();
        c.snd(SoundEvents.BELL_RESONATE, 1.2f, 0.5f);
        List<Display> hands = new ArrayList<>();
        hands.add(Deko.block(c.p, c.l, at.add(0, 0.06, 0), Blocks.GOLD_BLOCK.defaultBlockState(), 0.12f, 0.04f, 5f, life + 10));
        hands.add(Deko.block(c.p, c.l, at.add(0, 0.08, 0), Blocks.IRON_BLOCK.defaultBlockState(), 0.08f, 0.04f, 8f, life + 10));
        Kit.run(c, life, 1, t -> {
            if (t % 4 == 0) {
                Deko.shape(hands.get(0), 0.12f, 0.04f, 5f, new Quaternionf().rotateY(-t * 0.01f), 4);
                Deko.shape(hands.get(1), 0.08f, 0.04f, 8f, new Quaternionf().rotateY(-t * 0.06f), 4);
            }
            if (t % 6 == 0) {
                Kit.ring(c, at, r, Effects.dust(0xE8D9A0, 1.2f), 48);
                Kit.ring(c, at.add(0, r * 0.6, 0), r * 0.8, Effects.dust(0xE8D9A0, 0.9f), 30);
                for (LivingEntity e : Kit.area(c, at, r)) {
                    if (Kit.boss(e)) {
                        // Bosse stocken nur beim Betreten.
                        if (bosses.add(e.getUUID())) Kit.slow(c, e, 30, 0);
                    } else {
                        Kit.slow(c, e, 12, 3);
                        Kit.effect(c, e, MobEffects.MINING_FATIGUE, 12, 1);
                    }
                }
            }
            Set<UUID> now = new HashSet<>();
            for (Projectile pr : Kit.shots(c, at.add(0, 1, 0), r)) {
                now.add(pr.getUUID());
                if (slowed.containsKey(pr.getUUID())) continue;
                slowed.put(pr.getUUID(), pr.getDeltaMovement());
                pr.setDeltaMovement(pr.getDeltaMovement().scale(0.25));
                pr.needsSync = true;
            }
            // Wer die Kuppel verlaesst, bekommt sein Tempo zurueck.
            for (Iterator<Map.Entry<UUID, Vec3>> it = slowed.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                if (now.contains(e.getKey())) continue;
                restore(c, e.getKey(), e.getValue());
                it.remove();
            }
            if (t % 20 == 0) c.snd(at, SoundEvents.NOTE_BLOCK_HAT, 0.9f, 0.6f + t % 40 * 0.01f);
            return true;
        }, () -> {
            slowed.forEach((id, v) -> restore(c, id, v));
            Deko.remove(hands);
        });
        return true;
    }

    private static void restore(Cast c, UUID id, Vec3 v) {
        if (!(c.l.getEntity(id) instanceof Projectile pr) || pr.isRemoved()) return;
        Vec3 cur = pr.getDeltaMovement();
        if (cur.lengthSqr() < 1e-5) return;
        pr.setDeltaMovement(cur.normalize().scale(v.length()));
        pr.needsSync = true;
    }

    private static boolean gletscherpanzer(Cast c) {
        int n = 2 + (c.stage + 1) / 2;
        int life = c.dur(240);
        Rt rt = Rt.of(c.p);
        rt.shards = n;
        rt.set("panzer", life, c);
        List<Display> plates = new ArrayList<>();
        for (int i = 0; i < n; i++) plates.add(Deko.block(c.p, c.l, c.pos().add(0, 0.6, 0), Blocks.BLUE_ICE.defaultBlockState(), 0.5f, 0.9f, 0.1f, life + 10));
        c.snd(SoundEvents.GLASS_PLACE, 1f, 0.7f);
        Kit.run(c, life, 1, t -> {
            if (!rt.has("panzer") || rt.by("panzer") != c || rt.shards <= 0) return false;
            while (plates.size() > rt.shards) Deko.remove(plates.removeLast());
            for (int i = 0; i < plates.size(); i++) {
                double a = t * 0.09 + Math.PI * 2 * i / plates.size();
                Deko.move(plates.get(i), c.pos().add(Math.cos(a) * 0.95, 0.5, Math.sin(a) * 0.95));
                if (t % 3 == 0) Deko.shape(plates.get(i), 0.5f, 0.9f, 0.1f, new Quaternionf().rotateY((float) (-a + Math.PI / 2)), 3);
            }
            return true;
        }, () -> {
            Deko.remove(plates);
            if (rt.by("panzer") == c) {
                rt.shards = 0;
                rt.end("panzer");
            }
        });
        return true;
    }

    /** Vom Schadenshaken: eine Platte faengt einen Treffer ab. */
    static void shardBreak(Cast c, LivingEntity a) {
        Kit.later(c, 1, () -> {
            c.snd(SoundEvents.GLASS_BREAK, 1f, 1.1f);
            Kit.burst(c, c.pos().add(0, 1, 0), ParticleTypes.ITEM_SNOWBALL, 18, 0.5, 0.1);
            if (!Kit.valid(c.p, a) || a.distanceTo(c.p) > 14) return;
            Kit.bolt(c, c.pos().add(0, 1.2, 0), a, ParticleTypes.SNOWFLAKE, 1.1, () -> {
                Kit.mag(c, a, c.dmg(3, "int", 0.07));
                Kit.slow(c, a, 50, 1);
            });
        });
    }

    private static boolean splitterbruch(Cast c) {
        List<LivingEntity> cold = new ArrayList<>();
        for (LivingEntity e : Kit.area(c, c.pos(), 8)) if (e.hasEffect(MobEffects.SLOWNESS)) cold.add(e);
        if (cold.isEmpty()) {
            Msg.actionbar(c.p, Msg.t("Kein verlangsamter Gegner in der Nähe", ChatFormatting.GRAY));
            return false;
        }
        c.snd(SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
        for (LivingEntity e : cold) {
            Vec3 m = Kit.mid(e);
            Kit.burst(c, m, ParticleTypes.ITEM_SNOWBALL, 24, 0.4, 0.2);
            Kit.burst(c, m, Effects.dust(ICE, 1.5f), 14, 0.5, 0);
            // Der Bruch verbraucht die Kaelte.
            e.removeEffect(MobEffects.SLOWNESS);
            Kit.mag(c, e, c.dmg(5.5, "int", 0.13));
            int n = 0;
            for (LivingEntity x : Kit.area(c, m, 3)) {
                if (x == e || n++ >= 3) continue;
                Kit.bolt(c, m, x, ParticleTypes.SNOWFLAKE, 0.8, () -> Kit.mag(c, x, c.dmg(1.6, "int", 0.04)));
            }
        }
        return true;
    }

    private static boolean weisseStille(Cast c) {
        int life = c.dur(140);
        double r = 11;
        c.snd(SoundEvents.BREEZE_WHIRL, 1.4f, 0.5f);
        Kit.run(c, life, 1, t -> {
            for (int i = 0; i < 5; i++) {
                double a = t * 0.12 + i * 1.257 + c.rnd().nextDouble() * 0.5, q = r * Math.sqrt(c.rnd().nextDouble());
                Vec3 o = c.pos().add(Math.cos(a) * q, 0.5 + c.rnd().nextDouble() * 3, Math.sin(a) * q);
                c.l.sendParticles(ParticleTypes.SNOWFLAKE, o.x, o.y, o.z, 0, -Math.sin(a), -0.1, Math.cos(a), 0.35);
                c.l.sendParticles(ParticleTypes.WHITE_ASH, o.x, o.y, o.z, 2, 0.6, 0.6, 0.6, 0);
            }
            if (t % 15 == 8) {
                for (LivingEntity e : Kit.area(c, c.pos(), r)) {
                    Kit.mag(c, e, c.dmg(2, "int", 0.048));
                    Kit.slow(c, e, 30, 1);
                }
                c.snd(SoundEvents.POWDER_SNOW_STEP, 1.2f, 0.6f);
            }
            return true;
        }, () -> {
            if (!c.ok()) return;
            c.snd(SoundEvents.GLASS_BREAK, 1.6f, 0.5f);
            Kit.ring(c, c.pos().add(0, 0.6, 0), r * 0.7, ParticleTypes.ITEM_SNOWBALL, 60);
            for (LivingEntity e : Kit.area(c, c.pos(), r)) {
                Kit.root(c, e, 30);
                Kit.mag(c, e, c.dmg(7, "int", 0.17));
                Kit.burst(c, Kit.mid(e), ParticleTypes.ITEM_SNOWBALL, 20, 0.4, 0.15);
            }
        });
        return true;
    }
}
