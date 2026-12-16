package dev.awakened.server.system.skills;

import dev.awakened.server.mobs.Effects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Pfad des Waechters: Schutz fuer sich und andere. */
final class PathWaechter {
    private PathWaechter() {}

    private static final int GOLD = 0xFFC24A;

    static void register() {
        SkillPath k = SkillPath.WAECHTER;
        SkillBook.aktiv(k, 1, "flugschild", "Fliegender Schild", Items.SHIELD, 14, 9, PathWaechter::flugschild,
                "Dein Schild prallt von Gegner zu Gegner", "und bringt Schutz mit zurück.");
        SkillBook.aktiv(k, 1, "erdstoss", "Erdstoß", Items.POINTED_DRIPSTONE, 14, 9, PathWaechter::erdstoss,
                "Eine Reihe Steinzacken bricht vor dir", "aus dem Boden und hebt Gegner an.");
        SkillBook.aktiv(k, 2, "lebenssiegel", "Lebenssiegel", Items.GLISTERING_MELON_SLICE, 24, 24, PathWaechter::lebenssiegel,
                "Ein Siegel am Boden heilt dich und", "Verbündete, die darauf stehen.");
        SkillBook.aktiv(k, 2, "spottruf", "Spottruf", Items.GOAT_HORN, 18, 18, PathWaechter::spottruf,
                "Gegner stürzen sich auf dich. Du steckst", "weniger ein und wirfst Schaden zurück.");
        SkillBook.aktiv(k, 3, "bannkreis", "Bannkreis", Items.HONEYCOMB, 30, 26, PathWaechter::bannkreis,
                "Ein Kreis, den gewöhnliche Gegner und", "ihre Geschosse nicht betreten.");
        SkillBook.aktiv(k, 3, "runenturm", "Runenturm", Items.LODESTONE, 28, 24, PathWaechter::runenturm,
                "Ein schwebender Stein beschießt", "selbstständig Gegner in der Nähe.");
        SkillBook.kombo(k, "bollwerkstoss", "Bollwerkstoß", Items.IRON_CHESTPLATE, 20, 11, true, List.of(SkillKey.R, SkillKey.Q), PathWaechter::bollwerkstoss,
                "Stürm vor und reiß Gegner mit. Wer gegen", "eine Wand prallt, nimmt mehr Schaden.");
        SkillBook.ultimativ(k, "letztewacht", "Letzte Wacht", Items.BEACON, 45, 80, PathWaechter::letzteWacht,
                "Eine Kuppel: alle Spieler darin nehmen", "35 % weniger Schaden, Wellen aus Licht", "drängen Gegner hinaus.");
    }

    private static boolean flugschild(Cast c) {
        Vec3[] at = {c.eye().add(c.look())};
        Display d = Deko.item(c.p, c.l, at[0], Items.SHIELD, 1f, 120);
        Set<UUID> hit = new HashSet<>();
        int max = 2 + c.stage;
        Vec3[] dir = {c.look()};
        LivingEntity[] goal = {Kit.aim(c, 14)};
        boolean[] home = {false};
        c.snd(SoundEvents.TRIDENT_THROW, 1f, 0.7f);
        Kit.run(c, 90, 1, t -> {
            Vec3 from = at[0];
            Vec3 to;
            if (home[0]) {
                to = c.pos().add(0, 1.1, 0);
                if (to.distanceTo(from) < 1.3) {
                    c.snd(SoundEvents.SHIELD_BLOCK, 0.8f, 1.3f);
                    if (!hit.isEmpty()) c.p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, Math.min(1, hit.size() / 3), true, false, true));
                    return false;
                }
            } else if (goal[0] != null && goal[0].isAlive()) to = Kit.mid(goal[0]);
            else to = from.add(dir[0].scale(3));
            Vec3 v = to.subtract(from).normalize();
            dir[0] = v;
            Vec3 next = home[0] ? from.add(v.scale(Math.min(1.2, to.distanceTo(from)))) : Kit.reach(c, from, v, 1.1);
            at[0] = next;
            Deko.move(d, next);
            Deko.turn(d, new Quaternionf().rotateX(1.5708f).rotateZ(t * 0.9f), 1f);
            Kit.burst(c, next, Effects.dust(GOLD, 0.9f), 2, 0.1, 0);
            if (home[0]) return true;
            LivingEntity e = null;
            for (LivingEntity x : Kit.along(c, from, next, 0.8)) if (!hit.contains(x.getUUID())) { e = x; break; }
            if (e != null) {
                hit.add(e.getUUID());
                Kit.phys(c, e, c.dmg(3.6, "vit", 0.09));
                Kit.away(c, e, c.pos(), 0.4, 0.18);
                c.snd(next, SoundEvents.SHIELD_BLOCK, 1f, 1f);
                goal[0] = hit.size() >= max ? null : Kit.nearest(c, next, 7, hit);
                if (goal[0] == null) home[0] = true;
            } else if (goal[0] == null && t > 12 || next.distanceTo(from) < 0.7 || t > 60 || goal[0] != null && !goal[0].isAlive()) home[0] = true;
            return true;
        }, () -> Deko.remove(d));
        return true;
    }

    private static boolean erdstoss(Cast c) {
        Vec3 f = c.flat(), start = c.pos();
        int n = 7 + c.stage / 2;
        List<Display> spikes = new ArrayList<>();
        Set<UUID> hit = new HashSet<>();
        double[] y = {start.y};
        boolean[] over = {false};
        c.snd(SoundEvents.DRIPSTONE_BLOCK_BREAK, 1.2f, 0.6f);
        Kit.run(c, n * 2 + 20, 1, t -> {
            if (!over[0] && t % 2 == 0 && t / 2 < n) {
                Vec3 q = start.add(f.scale(1.2 + t / 2));
                Double g = floor(c, q, y[0]);
                // Abgrund oder Wand: die Reihe endet hier.
                if (g == null) over[0] = true;
                else {
                    y[0] = g;
                    Vec3 at = new Vec3(q.x, g - 0.1, q.z);
                    BlockState under = c.l.getBlockState(BlockPos.containing(q.x, g - 0.4, q.z));
                    BlockState st = under.isAir() || !under.getFluidState().isEmpty() ? Blocks.STONE.defaultBlockState() : under;
                    Display d = Deko.block(c.p, c.l, at, st.hasBlockEntity() ? Blocks.STONE.defaultBlockState() : st, 0.45f, 0.1f, 0.45f, 60);
                    Deko.shape(d, 0.45f, 1.5f, 0.45f, new Quaternionf().rotateY(t * 0.7f).rotateX(0.25f), 3);
                    if (d != null) spikes.add(d);
                    Kit.burst(c, at.add(0, 0.3, 0), ParticleTypes.POOF, 5, 0.3, 0.03);
                    c.snd(at, SoundEvents.DRIPSTONE_BLOCK_PLACE, 0.9f, 0.7f + t * 0.02f);
                    for (LivingEntity e : Kit.area(c, at, 1.4)) {
                        if (!hit.add(e.getUUID())) continue;
                        Kit.phys(c, e, c.dmg(4.6, "vit", 0.11));
                        Kit.push(c, e, f.scale(0.15).add(0, 0.6, 0));
                    }
                }
            }
            return true;
        }, () -> Deko.remove(spikes));
        return true;
    }

    /** Bodenhoehe in der Naehe von y (hoechstens 1,3 hoch oder 2 tief), sonst null. */
    private static Double floor(Cast c, Vec3 q, double y) {
        for (double h = y + 1.2; h >= y - 2; h -= 0.25) {
            BlockPos b = BlockPos.containing(q.x, h - 0.05, q.z);
            var shape = c.l.getBlockState(b).getCollisionShape(c.l, b);
            if (shape.isEmpty()) continue;
            double top = b.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            return top <= y + 1.3 ? top : null;
        }
        return null;
    }

    private static List<ServerPlayer> friends(Cast c, Vec3 at, double r) {
        return c.l.getPlayers(q -> q.isAlive() && !q.isSpectator() && q.position().distanceToSqr(at) <= r * r);
    }

    private static boolean lebenssiegel(Cast c) {
        Vec3 at = Kit.grounded(c.p) ? c.pos() : Kit.ground(c, 2);
        int life = c.dur(120);
        double r = 4;
        List<Display> runes = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Display d = Deko.block(c.p, c.l, at.add(0, 0.03 + i * 0.005, 0), Blocks.GOLD_BLOCK.defaultBlockState(), 0.15f, 0.03f, (float) r * 1.6f, life + 10);
            Deko.shape(d, 0.15f, 0.03f, (float) r * 1.6f, new Quaternionf().rotateY((float) (Math.PI / 4 * i)), 5);
            runes.add(d);
        }
        c.snd(at, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
        Kit.run(c, life, 1, t -> {
            if (t % 10 == 0) {
                Kit.ring(c, at, r, Effects.dust(GOLD, 1.1f), 30);
                for (int i = 0; i < 4; i++) Deko.shape(runes.get(i), 0.15f, 0.03f, (float) r * 1.6f, new Quaternionf().rotateY((float) (Math.PI / 4 * i + t * 0.01)), 10);
            }
            if (t % 20 == 10) {
                for (ServerPlayer q : friends(c, at, r)) Kit.heal(q, 0.9 + c.stage * 0.15 + c.p.getMaxHealth() * 0.01);
                c.snd(at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
            }
            return true;
        }, () -> Deko.remove(runes));
        return true;
    }

    private static boolean spottruf(Cast c) {
        int life = c.dur(100);
        Rt.of(c.p).set("spott", life, c);
        c.snd(SoundEvents.RAVAGER_ROAR, 1f, 0.8f);
        for (int i = 1; i <= 3; i++) Kit.ring(c, c.pos().add(0, 0.3, 0), i * 3, Effects.dust(GOLD, 1.5f), 16 * i);
        Kit.run(c, life, 10, t -> {
            for (LivingEntity e : Kit.area(c, c.pos(), 10)) {
                if (!(e instanceof Mob m)) continue;
                // Bosse hoeren den Ruf nur einmal.
                if (Kit.boss(e) && t > 0) continue;
                m.setTarget(c.p);
                if (t % 2 == 0) Kit.burst(c, e.position().add(0, e.getBbHeight() + 0.3, 0), ParticleTypes.ANGRY_VILLAGER, 1, 0.1, 0);
            }
            return Rt.of(c.p).has("spott");
        }, null);
        return true;
    }

    private static boolean bannkreis(Cast c) {
        Vec3 at = c.pos();
        int life = c.dur(140);
        double r = 4.6;
        List<Display> posts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            posts.add(Deko.item(c.p, c.l, at.add(Math.cos(a) * r, 0.9, Math.sin(a) * r), Items.HONEYCOMB, 0.6f, life + 10));
        }
        c.snd(SoundEvents.CONDUIT_ACTIVATE, 1f, 1.2f);
        Kit.run(c, life, 1, t -> {
            if (t % 3 == 0) {
                for (int i = 0; i < posts.size(); i++) Deko.turn(posts.get(i), new Quaternionf().rotateY(t * 0.08f), 0.6f);
            }
            if (t % 5 == 0) {
                Kit.ring(c, at, r, Effects.dust(GOLD, 1.3f), 40);
                Kit.ring(c, at.add(0, 1.4, 0), r, Effects.dust(0xFFE9A8, 0.7f), 30);
            }
            if (t % 2 == 0) {
                for (LivingEntity e : Kit.area(c, at, r + 0.6)) {
                    // Bosse gehen hindurch, Elite wird nur gebremst.
                    if (Kit.boss(e)) continue;
                    if (Kit.elite(e)) { if (t % 20 == 0) Kit.slow(c, e, 20, 1); continue; }
                    double in = 1 - Math.sqrt(e.position().multiply(1, 0, 1).distanceToSqr(at.multiply(1, 0, 1))) / (r + 0.6);
                    Kit.away(c, e, at, 0.3 + in * 0.35, 0.05);
                    if (t % 20 == 0) Kit.mag(c, e, c.dmg(1.1, "vit", 0.025));
                }
            }
            for (Projectile pr : Kit.shots(c, at.add(0, 1, 0), r + 0.3)) {
                Kit.burst(c, pr.position(), ParticleTypes.ENCHANTED_HIT, 6, 0.1, 0.05);
                c.snd(pr.position(), SoundEvents.SHIELD_BLOCK, 0.5f, 1.8f);
                pr.discard();
            }
            if (t % 30 == 0) c.snd(at, SoundEvents.CONDUIT_AMBIENT, 0.8f, 1.3f);
            return true;
        }, () -> Deko.remove(posts));
        return true;
    }

    private static boolean runenturm(Cast c) {
        Vec3 at = c.pos().add(c.flat().scale(1.2)).add(0, 1.7, 0);
        if (!c.l.noCollision(new net.minecraft.world.phys.AABB(at.x - 0.4, at.y - 0.4, at.z - 0.4, at.x + 0.4, at.y + 0.4, at.z + 0.4))) at = c.pos().add(0, 2.3, 0);
        Vec3 o = at;
        int life = c.dur(200);
        Display stone = Deko.block(c.p, c.l, o.add(0, -0.4, 0), Blocks.LODESTONE.defaultBlockState(), 0.8f, 0.8f, 0.8f, life + 10);
        Display ring = Deko.block(c.p, c.l, o.add(0, -0.1, 0), Blocks.GOLD_BLOCK.defaultBlockState(), 1.2f, 0.1f, 1.2f, life + 10);
        c.snd(o, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 0.8f, 1.3f);
        Kit.run(c, life, 1, t -> {
            if (t % 4 == 0) {
                Deko.shape(stone, 0.8f, 0.8f, 0.8f, new Quaternionf().rotateY(t * 0.04f), 4);
                Deko.shape(ring, 1.2f, 0.1f, 1.2f, new Quaternionf().rotateY(-t * 0.06f).rotateX(0.3f), 4);
                Kit.burst(c, o, ParticleTypes.ENCHANT, 3, 0.4, 0.3);
            }
            if (t % 16 != 8) return true;
            LivingEntity e = Kit.nearest(c, o.add(0, -1, 0), 10, null);
            if (e == null) return true;
            c.snd(o, SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.5f);
            Kit.bolt(c, o, e, ParticleTypes.END_ROD, 0.9, () -> {
                Kit.mag(c, e, c.dmg(2.2, "vit", 0.055));
                Kit.burst(c, Kit.mid(e), ParticleTypes.ENCHANTED_HIT, 6, 0.2, 0.1);
            });
            return true;
        }, () -> {
            Deko.remove(stone);
            Deko.remove(ring);
            if (c.ok()) Kit.burst(c, o, ParticleTypes.POOF, 10, 0.3, 0.03);
        });
        return true;
    }

    private static boolean bollwerkstoss(Cast c) {
        Vec3 f = c.flat();
        if (!Kit.launch(c.p, f.scale(1.35).add(0, 0.12, 0))) return false;
        Display d = Deko.item(c.p, c.l, c.eye().add(f), Items.SHIELD, 1.2f, 30);
        Set<UUID> hit = new HashSet<>();
        List<LivingEntity> caught = new ArrayList<>();
        c.snd(SoundEvents.SHIELD_BLOCK, 1f, 0.6f);
        Kit.run(c, 12, 1, t -> {
            Vec3 front = c.pos().add(f.scale(1)).add(0, 1, 0);
            Deko.move(d, front);
            if (t == 0) Deko.turn(d, new Quaternionf().rotateY((float) Math.atan2(f.x, f.z)), 1.2f);
            Kit.burst(c, front, Effects.dust(GOLD, 1.2f), 5, 0.4, 0);
            for (LivingEntity e : Kit.area(c, front.add(0, -1, 0), 1.7)) {
                if (!hit.add(e.getUUID())) continue;
                Kit.phys(c, e, c.dmg(4.4, "vit", 0.1));
                Kit.push(c, e, f.scale(1.2).add(0, 0.28, 0));
                caught.add(e);
                c.snd(SoundEvents.ANVIL_LAND, 0.35f, 1.4f);
            }
            for (var it = caught.iterator(); it.hasNext(); ) {
                LivingEntity e = it.next();
                if (!Kit.valid(c.p, e) || !e.horizontalCollision) continue;
                it.remove();
                Kit.phys(c, e, c.dmg(4, "vit", 0.1));
                Kit.root(c, e, 18);
                Kit.burst(c, Kit.mid(e), ParticleTypes.CRIT, 14, 0.4, 0.3);
                c.snd(e.position(), SoundEvents.MACE_SMASH_GROUND, 0.8f, 1.1f);
            }
            return true;
        }, () -> Deko.remove(d));
        return true;
    }

    private static boolean letzteWacht(Cast c) {
        Vec3 at = c.pos();
        int life = c.dur(180);
        double r = 7;
        c.snd(SoundEvents.BEACON_ACTIVATE, 1.4f, 0.8f);
        c.snd(SoundEvents.BELL_BLOCK, 1.2f, 0.6f);
        List<Display> pillars = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6;
            Display d = Deko.block(c.p, c.l, at.add(Math.cos(a) * r, -0.1, Math.sin(a) * r), Blocks.SEA_LANTERN.defaultBlockState(), 0.3f, 0.1f, 0.3f, life + 10);
            Deko.shape(d, 0.3f, 3.2f, 0.3f, new Quaternionf().rotateY((float) a), 10);
            pillars.add(d);
        }
        for (ServerPlayer q : friends(c, at, r)) q.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, life, 1, true, false, true));
        Kit.run(c, life, 1, t -> {
            if (t % 5 == 0) {
                for (ServerPlayer q : friends(c, at, r)) Rt.of(q).set("wacht", 10, null);
            }
            if (t % 8 == 0) for (int i = 0; i < 4; i++) {
                double h = i / 4.0;
                Kit.ring(c, at.add(0, h * r * 0.8, 0), r * Math.sqrt(1 - h * h), Effects.dust(0xFFE9A8, 1f), 34 - i * 6);
            }
            if (t % 40 == 20) {
                for (int i = 1; i <= 4; i++) Kit.ring(c, at.add(0, 0.4, 0), r * i / 4, ParticleTypes.END_ROD, 10 * i);
                c.snd(at, SoundEvents.BELL_BLOCK, 1f, 1.1f);
                for (LivingEntity e : Kit.area(c, at, r + 0.5)) {
                    Kit.mag(c, e, c.dmg(3.2, "vit", 0.075));
                    Kit.away(c, e, at, 0.75, 0.25);
                }
            }
            return true;
        }, () -> Deko.remove(pillars));
        return true;
    }
}
