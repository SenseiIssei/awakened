package dev.awakened.server.mobs;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Moves.Act;
import dev.awakened.server.mobs.Moves.Move;
import dev.awakened.server.mobs.Powers.Elem;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Angriffe und Eigenschaften der Reiche Himmelswerft, Pilzgruft,
 * Dornenglashaus und Kettengefaengnis. Regeln wie in Powers: alles wird
 * angekuendigt, trifft nur Spieler und deren Helfer, veraendert keine Bloecke.
 */
public final class PowersNeuA {
    private PowersNeuA() {}

    private static final Vec3 X = new Vec3(1, 0, 0);

    private static Move move(int cd, int windup, double min, double max, int rgb) { return new Move(cd, windup, min, max).rgb(rgb); }

    private static void zap(ServerLevel l, Vec3 a, Vec3 b, ParticleOptions p) { Effects.line(l, a, b, p, 0.45); }

    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    private static double flat(Vec3 a, Vec3 b) { return a.subtract(b).horizontalDistance(); }

    private static Quaternionf yaw(Vec3 dir) { return new Quaternionf().rotationY((float) Math.atan2(dir.x, dir.z)); }

    /** Wie Hits.over, raeumt die Anzeigen aber auch beim Tod des Mobs weg. */
    private static void loop(Tracked t, int every, int times, List<Parts.Prop> ps, IntPredicate body) {
        int[] i = {0};
        Tasks.repeat(1, every, s -> {
            boolean go = t.mob.isAlive() && !t.mob.isRemoved() && i[0] < times && body.test(i[0]++);
            if (!go) for (Parts.Prop p : ps) p.remove();
            return go;
        });
    }

    /** Anzeigen eines laufenden Angriffs auch dann wegraeumen, wenn der Mob mittendrin stirbt. */
    private static void tidy(Act a, int ticks) {
        List<Parts.Prop> ps = List.copyOf(a.props);
        loop(a.t, 4, ticks / 4 + 1, ps, i -> true);
    }

    private static void vanish(Tracked t, boolean on) {
        if (!t.mem.containsKey("ghost")) {
            if (on) t.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false));
            else t.mob.removeEffect(MobEffects.INVISIBILITY);
        }
        Parts.hide(t, on);
    }

    /** Herr eines Dieners oder null. */
    private static Tracked master(Tracked t) {
        String id = Mobs.tagValue(t.mob, "fs_minion:");
        if (id == null) return null;
        for (Tracked o : Mobs.all()) if (o.mob.getUUID().toString().equals(id)) return o;
        return null;
    }

    /** Zugehoerigkeit (Instanz, Herr) weitergeben. */
    private static void inherit(Tracked from, Mob to) {
        String inst = Mobs.tagValue(from.mob, "fs_inst:"), m = Mobs.tagValue(from.mob, "fs_minion:");
        if (inst != null) to.addTag("fs_inst:" + inst);
        if (m != null) { to.addTag("fs_minion:" + m); to.addTag("fs_bound"); }
        to.addTag("fs_split");
    }

    /** Etwas faellt von oben auf eine angezeigte Stelle. */
    private static void drop(Tracked t, Vec3 c, BlockState look, float size, int ticks, double r, double f, Elem el, Consumer<Vec3> then) {
        Parts.Prop p = Parts.prop(t.level(), c.add(0, 9, 0), look, size, ticks + 12).spin(0.5f);
        loop(t, 1, ticks + 2, List.of(p), i -> {
            ServerLevel l = t.level();
            if (i % 4 == 0) { Hits.circle(l, c, r, el.dust()); Hits.circle(l, c, r * Math.min(1, i / (double) ticks), ParticleTypes.SMOKE); }
            // Haengt lange oben und stuerzt am Ende.
            double q = Math.max(0, (i - ticks + 8) / 8.0);
            p.move(c.add(0, 9 - 8.6 * q * q, 0));
            if (i < ticks) return true;
            Effects.burst(l, c.add(0, 0.4, 0), el.part(), 16, r / 2, 0.06);
            Effects.burst(l, c.add(0, 0.2, 0), ParticleTypes.POOF, 10, r / 2, 0.03);
            Hits.sound(l, c, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
            for (LivingEntity e : Hits.round(t, c, r, 3)) if (Hits.hit(t, e, f)) { el.touch(e); Hits.knock(e, c, 0.5, 0.35); }
            if (then != null) then.accept(c);
            return false;
        });
    }

    // ════════════════════════ Himmelswerft ════════════════════════

    /** Boe: Wind schiebt in eine Richtung und schneidet. Hinter einem Segel oder einer Wand ist Windschatten. */
    public static Move gale(int cd, int sails, int ticks, double r) {
        return move(cd, 32, 0, 40, 0xBFE3FF).dmg(0.5).rest(16).still().blind()
                .begin(a -> {
                    a.dir = Hits.turn(X, a.rnd().nextInt(360));
                    a.foe = null;
                    a.sound(SoundEvents.BREEZE_INHALE, 1.6f, 0.5f);
                    double off = a.rnd().nextInt(360);
                    for (int i = 0; i < sails; i++) {
                        Vec3 p = Hits.free(a.l(), a.pos(), a.pos().add(Hits.turn(X, off + 360.0 * i / sails).scale(4 + a.rnd().nextDouble() * r * 0.4)));
                        a.pts.add(p);
                        Parts.Prop s = Parts.prop(a.l(), p.add(0, 1.6, 0), Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState(), 1, 60 + ticks);
                        s.shape(yaw(a.dir), 3.0f, 2.8f, 0.14f, 1);
                        Parts.Prop m = Parts.prop(a.l(), p.add(0, 1.7, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 1, 60 + ticks);
                        m.shape(yaw(a.dir), 0.2f, 3.4f, 0.2f, 1);
                        a.props.add(s);
                        a.props.add(m);
                    }
                    tidy(a, 60 + ticks);
                })
                .wind((a, k) -> {
                    if (k % 4 == 0) {
                        streaks(a, r, 8, 0.35);
                        for (Vec3 p : a.pts) Hits.circle(a.l(), p.add(a.dir.scale(1.7)), 1.4, ParticleTypes.HAPPY_VILLAGER);
                    }
                    if (k % 10 == 0) a.sound(SoundEvents.PHANTOM_FLAP, 1.2f, 0.5f + k * 0.01f);
                })
                .strike((a, k) -> {
                    if (k >= ticks) return false;
                    if (k % 2 != 0) return true;
                    streaks(a, r, 10, 1.0);
                    if (k % 12 == 0) a.sound(SoundEvents.BREEZE_WHIRL, 1.2f, 0.5f);
                    for (ServerPlayer p : Hits.players(a.t, r * 1.8)) {
                        if (lee(a, p)) continue;
                        Hits.tug(p, a.dir.scale(0.15));
                        if (k > 12 && k % 18 == 0 && a.hit(p)) Effects.burst(a.l(), mid(p), ParticleTypes.CLOUD, 12, 0.4, 0.1);
                    }
                    return true;
                });
    }

    private static void streaks(Act a, double r, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double q = a.rnd().nextDouble() * Math.PI * 2, d = Math.sqrt(a.rnd().nextDouble()) * r;
            a.l().sendParticles(ParticleTypes.CLOUD, a.pos().x + Math.cos(q) * d, a.pos().y + 0.3 + a.rnd().nextDouble() * 2.4, a.pos().z + Math.sin(q) * d, 0, a.dir.x, 0, a.dir.z, speed);
        }
    }

    private static boolean lee(Act a, ServerPlayer p) {
        for (Vec3 s : a.pts) {
            Vec3 d = p.position().subtract(s);
            double along = d.x * a.dir.x + d.z * a.dir.z, side = Math.abs(d.x * a.dir.z - d.z * a.dir.x);
            if (along > -0.4 && along < 3.6 && side < 1.7) return true;
        }
        Vec3 e = p.position().add(0, 1, 0);
        return Hits.ray(a.l(), e, a.dir.scale(-1), 3).distanceToSqr(e) < 2.8 * 2.8;
    }

    /** Anker schlagen ein und werden danach an ihren Ketten zum Werfer zurueckgerissen. */
    public static Move anchors(int cd, int n) {
        return move(cd, 14, 0, 26, 0x8FA3B5).dmg(1.2).rest(12).blind()
                .begin(a -> {
                    a.sound(SoundEvents.CHAIN_PLACE, 1.5f, 0.5f);
                    List<ServerPlayer> ps = Hits.players(a.t, 28);
                    for (int i = 0; i < n; i++) {
                        Vec3 b = ps.isEmpty() ? a.aim : ps.get(i % ps.size()).position();
                        a.pts.add(i < ps.size() ? b : Hits.free(a.l(), b, b.add((a.rnd().nextDouble() - 0.5) * 10, 0, (a.rnd().nextDouble() - 0.5) * 10)));
                    }
                })
                .wind((a, k) -> { if (k % 4 == 0) for (Vec3 c : a.pts) Hits.circle(a.l(), c, 2.1, a.dust()); })
                .once(a -> {
                    double f = a.m.f;
                    for (Vec3 c : a.pts) drop(a.t, c, Blocks.ANVIL.defaultBlockState(), 1.1f, 14, 2.1, f, Elem.IRON, v -> drag(a.t, v, f * 0.8));
                });
    }

    private static void drag(Tracked t, Vec3 c, double f) {
        Parts.Prop p = Parts.prop(t.level(), c.add(0, 0.6, 0), Blocks.ANVIL.defaultBlockState(), 1.1f, 70);
        Vec3[] end = {null, null};
        loop(t, 1, 46, List.of(p), i -> {
            ServerLevel l = t.level();
            Vec3 m = t.mob.position();
            if (i < 26) {
                if (i % 4 == 0) Effects.line(l, c.add(0, 0.4, 0), mid(t.mob), i < 14 ? Effects.dust(0x8FA3B5, 0.9f) : ParticleTypes.CRIT, 0.8);
                if (i == 14) Hits.sound(l, c, SoundEvents.CHAIN_HIT, 1.4f, 0.6f);
                return true;
            }
            if (end[0] == null) { end[0] = m; Hits.sound(l, c, SoundEvents.CHAIN_BREAK, 1.4f, 0.5f); }
            double q = (i - 26) / 18.0;
            Vec3 at = c.add(end[0].subtract(c).scale(q));
            p.move(at.add(0, 0.6, 0));
            l.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.4, at.z, 3, 0.3, 0.2, 0.3, 0.05);
            if (i % 2 == 0) for (LivingEntity e : Hits.round(t, at, 1.2, 1.8)) {
                if (t.ready("drag" + e.getId(), 16) && Hits.hit(t, e, f)) Hits.push(e, Hits.flat(c, end[0]).scale(0.7).add(0, 0.25, 0));
            }
            return i < 44;
        });
    }

    /** Blitzableiter: wer beim Einschlag neben keinem Mast steht, wird getroffen. Jeder Mast faengt nur einen Blitz. */
    public static Move rods(int cd, String rod, int n, double r) {
        return move(cd, 54, 0, 30, 0x7FE9FF).dmg(1.9).rest(22).still().blind()
                .begin(a -> {
                    int c = Math.max(n, Hits.players(a.t, 34).size()) - Hits.minions(a.t, rod);
                    double off = a.rnd().nextInt(360);
                    for (int i = 0; i < c; i++) Hits.call(a.t, rod, a.pos().add(Hits.turn(X, off + 360.0 * i / Math.max(1, c)).scale(r)), 0.45);
                    a.sound(SoundEvents.TRIDENT_THUNDER.value(), 0.9f, 1.4f);
                })
                .wind((a, k) -> {
                    if (k % 5 == 0) {
                        for (Tracked o : Hits.minionList(a.t, rod)) {
                            Hits.circle(a.l(), o.mob.position(), 2.6, ParticleTypes.HAPPY_VILLAGER);
                            a.l().sendParticles(ParticleTypes.ELECTRIC_SPARK, o.mob.getX(), o.mob.getY() + 2.4, o.mob.getZ(), 4, 0.1, 0.4, 0.1, 0.05);
                        }
                        for (ServerPlayer p : Hits.players(a.t, 34)) {
                            Hits.circle(a.l(), p.position(), 1.6 - k * 0.02, a.dust());
                            a.l().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 2.6, p.getZ(), 3, 0.2, 0.1, 0.2, 0.02);
                        }
                    }
                    if (k % 12 == 0) a.sound(SoundEvents.BREEZE_CHARGE, 1.3f, 0.8f + k * 0.015f);
                })
                .once(a -> {
                    List<Tracked> left = Hits.minionList(a.t, rod);
                    a.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4f, 1f);
                    for (ServerPlayer p : Hits.players(a.t, 34)) {
                        Tracked best = null;
                        for (Tracked o : left) if (flat(o.mob.position(), p.position()) < 2.8 && (best == null || o.mob.distanceToSqr(p) < best.mob.distanceToSqr(p))) best = o;
                        if (best != null) {
                            left.remove(best);
                            bolt(a.l(), best.mob.position());
                            best.mob.kill(a.l());
                        } else {
                            bolt(a.l(), p.position());
                            if (a.hit(p)) Elem.SPARK.touch(p);
                        }
                    }
                });
    }

    private static void bolt(ServerLevel l, Vec3 c) {
        Vec3 p = c.add(0, 10, 0);
        for (int i = 0; i < 5; i++) {
            Vec3 q = c.add((l.getRandom().nextDouble() - 0.5) * 1.6 * (4 - i) / 4, 8 - 2 * i, (l.getRandom().nextDouble() - 0.5) * 1.6 * (4 - i) / 4);
            Effects.line(l, p, q, ParticleTypes.ELECTRIC_SPARK, 0.3);
            p = q;
        }
        Effects.burst(l, c.add(0, 0.4, 0), ParticleTypes.ELECTRIC_SPARK, 24, 0.5, 0.2);
        Hits.sound(l, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.3f);
    }

    /** Breitseite: parallele Bahnen ueber den ganzen Platz, jede Salve die anderen. */
    public static Move broadside(int cd, int rounds, int lanes, double r) {
        return move(cd, 14, 0, r, 0xFF8A3A).dmg(1.2).rest(18).blind()
                .begin(a -> { a.o = a.dir; a.foe = null; a.n = a.rnd().nextInt(2); a.aim = a.pos(); a.sound(SoundEvents.RAID_HORN.value(), 1.2f, 1.2f); })
                .strike((a, k) -> {
                    int per = 26, s = k % per, round = k / per;
                    if (round >= rounds) return false;
                    Vec3 dir = (Vec3) a.o, side = Hits.turn(dir, 90), c = a.aim;
                    ServerLevel l = a.l();
                    for (int i = 0; i < lanes; i++) {
                        if (Math.floorMod(i + round + (int) a.n, 2) != 0) continue;
                        Vec3 from = c.add(side.scale((i - (lanes - 1) / 2.0) * 2.6)).subtract(dir.scale(r));
                        if (s < 16 && s % 5 == 0) Hits.track(l, from, dir, r * 2, 1.15, a.dust());
                        if (s == 16) { l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, from.x, from.y + 1, from.z, 4, 0.3, 0.3, 0.3, 0.01); }
                        if (s >= 16 && s < 24) {
                            Vec3 b = from.add(dir.scale((s - 16) * r * 2 / 8));
                            l.sendParticles(ParticleTypes.EXPLOSION, b.x, b.y + 0.8, b.z, 1, 0, 0, 0, 0);
                            l.sendParticles(ParticleTypes.SMOKE, b.x, b.y + 0.8, b.z, 5, 0.5, 0.2, 0.5, 0.02);
                        }
                        if (s == 20) for (LivingEntity e : Hits.lane(a.t, from, dir, r * 2, 1.1, 3)) {
                            if (a.t.ready("broad" + e.getId(), 10) && a.hit(e)) Hits.push(e, dir.scale(0.7).add(0, 0.3, 0));
                        }
                    }
                    if (s == 16) a.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.6f, 0.5f);
                    return true;
                });
    }

    /** Kanonenkugel, die von Waenden abprallt. */
    public static Move cannonball(int cd, int bounces) {
        return move(cd, 16, 3, 22, 0x6A6A6A).dmg(1.2).late(3)
                .begin(a -> a.sound(SoundEvents.TNT_PRIMED, 1f, 1.4f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, 12, 0.6, a.dust()); })
                .once(a -> {
                    a.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 0.6f);
                    Vec3 m = Moves.muzzle(a);
                    Effects.burst(a.l(), m, ParticleTypes.CAMPFIRE_COSY_SMOKE, 5, 0.2, 0.02);
                    Vec3[] p = {a.pos().add(0, 0.7, 0).add(a.dir.scale(a.reach() + 0.5))}, v = {a.dir.scale(0.62)};
                    int[] left = {bounces};
                    double f = a.m.f;
                    Parts.Prop ball = Parts.prop(a.l(), p[0], Blocks.COAL_BLOCK.defaultBlockState(), 0.7f, 90).spin(0.8f);
                    loop(a.t, 1, 76, List.of(ball), i -> {
                        ServerLevel l = a.l();
                        Vec3 nx = p[0].add(v[0]);
                        if (!Hits.clear(l, p[0], nx.add(v[0].scale(0.6)))) {
                            if (left[0]-- <= 0) { Effects.burst(l, p[0], ParticleTypes.POOF, 8, 0.3, 0.03); return false; }
                            boolean bx = !Hits.clear(l, p[0], p[0].add(v[0].x * 2.2, 0, 0)), bz = !Hits.clear(l, p[0], p[0].add(0, 0, v[0].z * 2.2));
                            if (!bx && !bz) { bx = true; bz = true; }
                            v[0] = new Vec3(bx ? -v[0].x : v[0].x, 0, bz ? -v[0].z : v[0].z);
                            Hits.sound(l, p[0], SoundEvents.IRON_GOLEM_DAMAGE, 1f, 0.8f);
                            nx = p[0].add(v[0]);
                        }
                        p[0] = nx;
                        ball.move(nx);
                        l.sendParticles(ParticleTypes.SMOKE, nx.x, nx.y, nx.z, 1, 0.1, 0.1, 0.1, 0);
                        for (LivingEntity e : Hits.round(a.t, nx.add(0, -0.6, 0), 0.8, 1.6)) {
                            if (a.t.ready("ball" + e.getId(), 14) && Hits.hit(a.t, e, f)) Hits.push(e, v[0].scale(1.2).add(0, 0.3, 0));
                        }
                        return true;
                    });
                });
    }

    /** Rollende Faesser: flach, also ueberspringbar; am Ende platzen sie. */
    public static Move barrels(int cd, int n, Block look) {
        return move(cd, 14, 3, 16, 0xB07A3A).dmg(1.0).late(3)
                .begin(a -> a.sound(SoundEvents.WOOD_BREAK, 1.2f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) for (int i = 0; i < n; i++) Hits.track(a.l(), a.pos(), Hits.turn(a.dir, n == 1 ? 0 : -24 + 48.0 * i / (n - 1)), 10, 0.5, a.dust()); })
                .once(a -> {
                    double f = a.m.f;
                    for (int j = 0; j < n; j++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -24 + 48.0 * j / (n - 1));
                        Vec3[] c = {a.pos().add(d.scale(a.reach() + 0.6))};
                        Parts.Prop p = Parts.prop(a.l(), c[0].add(0, 0.4, 0), look.defaultBlockState(), 0.8f, 70);
                        p.shape(yaw(d).rotateX((float) Math.PI / 2), 0.8f, 1.0f, 0.8f, 1);
                        loop(a.t, 1, 46, List.of(p), i -> {
                            ServerLevel l = a.l();
                            Vec3 nx = c[0].add(d.scale(0.34));
                            boolean wall = !Hits.clear(l, c[0].add(0, 0.5, 0), nx.add(d.scale(0.5)).add(0, 0.5, 0));
                            if (!wall) c[0] = i % 5 == 0 ? Hits.ground(l, nx) : nx;
                            p.move(c[0].add(0, 0.4, 0));
                            if (i % 3 == 0) l.sendParticles(ParticleTypes.POOF, c[0].x, c[0].y + 0.1, c[0].z, 1, 0.2, 0, 0.2, 0);
                            if (i % 8 == 0) Hits.sound(l, c[0], SoundEvents.WOOD_STEP, 1f, 0.5f);
                            boolean touch = !Hits.round(a.t, c[0], 0.7, 0.6).isEmpty();
                            if (!wall && !touch && i < 44) return true;
                            Hits.blast(a.t, c[0], 1.8, f, 0.6);
                            return false;
                        });
                    }
                });
    }

    /** Seilschwung: am Tau durch das Ziel hindurch auf die andere Seite. */
    public static Move ropeSwing(int cd) {
        return move(cd, 14, 4, 14, 0xC8A46A).dmg(1.2).rest(10).late(4)
                .begin(a -> a.sound(SoundEvents.LEAD_TIED, 1.2f, 0.7f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, flat(a.pos(), a.aim) + 4, 0.8, a.dust()); })
                .strike((a, k) -> {
                    int len = 18;
                    if (k == 0) { a.from = a.pos(); a.n = flat(a.from, a.aim) + 4; a.sound(SoundEvents.PHANTOM_SWOOP, 1f, 1.2f); }
                    if (k >= len) return false;
                    double q = (k + 1.0) / len, h = 2.6 * Math.pow(2 * q - 1, 2) * (k < 4 ? k / 4.0 : 1);
                    Vec3 want = new Vec3(a.from.x + a.dir.x * a.n * q, a.aim.y + h, a.from.z + a.dir.z * a.n * q);
                    Vec3 d = want.subtract(a.pos());
                    a.mob().setDeltaMovement(Vec3.ZERO);
                    a.mob().resetFallDistance();
                    a.mob().move(MoverType.SELF, d.length() > 1.6 ? d.normalize().scale(1.6) : d);
                    a.mob().needsSync = true;
                    Vec3 top = new Vec3(a.aim.x, a.aim.y + 7, a.aim.z);
                    if (k % 2 == 0) Effects.line(a.l(), mid(a.mob()).add(0, 0.6, 0), top, Effects.dust(0xC8A46A, 0.7f), 0.5);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), 1 + a.reach(), a.mob().getBbHeight())) {
                        if (a.t.ready("swing" + e.getId(), 20) && a.hit(e)) Hits.push(e, a.dir.scale(0.9).add(0, 0.4, 0));
                    }
                    return true;
                });
    }

    /** Sturzflug: packt zu, traegt das Opfer hoch und laesst es fallen. */
    public static Move snatch(int cd) {
        return move(cd, 14, 2, 14, 0xE8F2FF).dmg(0.9).late(3)
                .begin(a -> a.sound(SoundEvents.PARROT_IMITATE_PHANTOM, 1.2f, 1.2f))
                .wind((a, k) -> { if (k % 3 == 0) { Hits.circle(a.l(), a.aim, 1.3, a.dust()); Effects.line(a.l(), mid(a.mob()), a.aim.add(0, 1, 0), a.dust(), 0.9); } })
                .strike((a, k) -> {
                    if (k == 0) { a.n = 0; a.sound(SoundEvents.PHANTOM_SWOOP, 1.2f, 1f); }
                    if (a.n == 0) {
                        Vec3 d = a.aim.add(0, 0.9, 0).subtract(a.pos());
                        a.mob().move(MoverType.SELF, d.length() > 0.75 ? d.normalize().scale(0.75) : d);
                        for (LivingEntity e : Hits.round(a.t, a.pos().add(0, -0.8, 0), 1.1, 2)) {
                            if (!a.hit(e)) continue;
                            a.foe = e;
                            a.n = k + 1;
                            a.sound(SoundEvents.PHANTOM_BITE, 1f, 1.2f);
                            break;
                        }
                        return a.n > 0 || k < 14 && d.length() > 0.8;
                    }
                    int s = k - (int) a.n;
                    if (!a.alive() || s > 16) return false;
                    a.mob().move(MoverType.SELF, new Vec3(a.dir.x * 0.08, 0.26, a.dir.z * 0.08));
                    Vec3 hang = a.pos().add(0, -a.foe.getBbHeight() * 0.8, 0).subtract(a.foe.position());
                    Hits.push(a.foe, hang.length() > 0.5 ? hang.normalize().scale(0.5) : hang);
                    a.foe.resetFallDistance();
                    return true;
                });
    }

    /** Rueckenwind: Verbuendete werden schneller und staerker, Spieler fortgeblasen. */
    public static Move tailwind(int cd, double r) {
        return move(cd, 18, 0, 22, 0xCFEFFF).dmg(0.5).rest(8).blind()
                .begin(a -> a.sound(SoundEvents.BREEZE_INHALE, 1.1f, 1f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), 3.6, a.dust()); for (Tracked o : Hits.allies(a.t, r)) zap(a.l(), mid(a.mob()), mid(o.mob), a.dust()); } })
                .once(a -> {
                    a.sound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2f, 0.9f);
                    a.l().sendParticles(ParticleTypes.GUST, a.pos().x, a.pos().y + 0.5, a.pos().z, 3, 1, 0.3, 1, 0);
                    for (Tracked o : Hits.allies(a.t, r)) {
                        o.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 1, false, false));
                        o.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 120, 0, false, false));
                        o.mob.heal(o.mob.getMaxHealth() * 0.06f);
                    }
                    Vec3 g = new Vec3(a.pos().x, Hits.floor(a.l(), a.pos().x, a.pos().y, a.pos().z), a.pos().z);
                    for (LivingEntity e : Hits.round(a.t, g, 3.6, 4.5)) { a.hit(e); Hits.knock(e, a.pos(), 1.3, 0.45); }
                });
    }

    /** Gekappte Taue: Fracht stuerzt herab. */
    public static Move cargo(int cd, int n, Block look) {
        return move(cd, 10, 0, 22, 0xC08A4A).dmg(1.1).blind().free()
                .begin(a -> a.sound(SoundEvents.SHEARS_SNIP, 1.4f, 0.6f))
                .once(a -> {
                    List<ServerPlayer> ps = Hits.players(a.t, 24);
                    double f = a.m.f;
                    for (int i = 0; i < n; i++) {
                        Vec3 b = ps.isEmpty() ? a.aim : ps.get(i % ps.size()).position();
                        Vec3 c = i < ps.size() ? b : Hits.free(a.l(), b, b.add((a.rnd().nextDouble() - 0.5) * 7, 0, (a.rnd().nextDouble() - 0.5) * 7));
                        drop(a.t, c, look.defaultBlockState(), 1.2f, 24 + i * 4, 1.8, f, Elem.IRON, v -> a.l().sendParticles(ParticleTypes.POOF, v.x, v.y + 0.3, v.z, 14, 0.8, 0.2, 0.8, 0.05));
                    }
                });
    }

    /** Schwere Last an der Kette: trifft nur im Ring, ganz nah dran ist man sicher. */
    public static Move anchorSwing(int cd, double in, double out, int ticks, Block look) {
        return move(cd, 20, 0, out, 0xA0A8B0).dmg(1.2).rest(18).still()
                .begin(a -> { a.sound(SoundEvents.CHAIN_PLACE, 1.4f, 0.6f); a.n = a.rnd().nextInt(360); a.o = a.rnd().nextBoolean() ? 1.0 : -1.0; })
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), in, ParticleTypes.HAPPY_VILLAGER); Hits.circle(a.l(), a.pos(), out, a.dust()); } })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    double r = (in + out) / 2, half = (out - in) / 2;
                    if (k == 0) { a.props.add(Parts.prop(l, a.pos(), look.defaultBlockState(), 1.1f, ticks + 20).spin(0.5f)); tidy(a, ticks + 10); }
                    if (k >= ticks) return false;
                    a.n += 13 * (double) a.o;
                    Vec3 d = Hits.turn(X, a.n), p = a.pos().add(d.scale(r));
                    for (Parts.Prop q : a.props) q.move(p.add(0, 0.8, 0));
                    if (k % 2 == 0) Effects.line(l, mid(a.mob()), p.add(0, 0.8, 0), Effects.dust(0x808890, 0.8f), 0.5);
                    if (k % 8 == 0) { a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f); Hits.circle(l, a.pos(), in, ParticleTypes.HAPPY_VILLAGER); }
                    for (LivingEntity e : Hits.round(a.t, p, half + 0.2, 2.2)) {
                        double dist = flat(e.position(), a.pos());
                        if (dist > in && a.t.ready("asw" + e.getId(), 16) && a.hit(e)) Hits.push(e, Hits.turn(d, 90 * (double) a.o).scale(0.9).add(0, 0.35, 0));
                    }
                    return true;
                });
    }

    /** Blitzspur: schlaegt dort ein, wo das Ziel eben noch stand. Nicht umkehren. */
    public static Move trail(int cd, Elem el, int n) {
        return move(cd, 14, 0, 24, el.rgb).dmg(0.9).blind()
                .begin(a -> a.sound(SoundEvents.TRIDENT_THUNDER.value(), 0.7f, 1.6f))
                .wind((a, k) -> { if (k % 4 == 0 && a.alive()) Hits.circle(a.l(), a.foe.position(), 1.7, a.dust()); })
                .once(a -> {
                    LivingEntity e = a.foe;
                    if (e == null) return;
                    ArrayDeque<Vec3> q = new ArrayDeque<>();
                    double f = a.m.f;
                    loop(a.t, 5, n + 4, List.of(), i -> {
                        if (!Hits.prey(e) || e.level() != a.mob().level()) return false;
                        q.add(e.position());
                        for (Vec3 v : q) Hits.circle(a.l(), v, 1.6, el.dust());
                        if (q.size() <= 3) return true;
                        Vec3 c = q.poll();
                        bolt(a.l(), c);
                        for (LivingEntity x : Hits.round(a.t, c, 1.6, 3)) if (Hits.hit(a.t, x, f)) el.touch(x);
                        return true;
                    });
                });
    }

    /** Kielholen: Haken, dann Kreise um den Werfer, bis er selbst genug einsteckt. */
    public static Move keelhaul(int cd, double len, int ticks) {
        return move(cd, 15, 3, len * 0.9, 0x6F8FA8).dmg(0.8).rest(16).late(4)
                .begin(a -> a.sound(SoundEvents.CHAIN_PLACE, 1.3f, 0.5f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.6, a.dust()); })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k == 0) {
                        Vec3 s = mid(a.mob()), e = Hits.ray(l, s, a.dir, len);
                        Effects.line(l, s, e, ParticleTypes.CRIT, 0.4);
                        LivingEntity best = null;
                        for (LivingEntity v : Hits.lane(a.t, a.pos(), a.dir, e.distanceTo(s), 0.6, 2.5)) if (best == null || v.distanceToSqr(a.mob()) < best.distanceToSqr(a.mob())) best = v;
                        if (best == null || !a.hit(best)) return false;
                        a.foe = best;
                        a.n = a.t.hpFrac();
                        Vec3 d = best.position().subtract(a.pos());
                        a.o = Math.atan2(d.z, d.x);
                        a.sound(SoundEvents.CHAIN_HIT, 1.4f, 0.6f);
                        return true;
                    }
                    if (!a.alive() || a.n - a.t.hpFrac() > 0.03 || a.foe.distanceToSqr(a.mob()) > 15 * 15 || k > ticks) return false;
                    double ang = (double) a.o + k * 0.14;
                    Vec3 v = a.pos().add(Math.cos(ang) * 4.2, 0.3, Math.sin(ang) * 4.2).subtract(a.foe.position()).scale(0.4);
                    if (k % 2 == 0) { Hits.push(a.foe, v.length() > 0.9 ? v.normalize().scale(0.9) : v); zap(l, mid(a.mob()), mid(a.foe), a.dust()); }
                    if (k % 10 == 0) { Hits.magic(a.t, a.foe, a.m.f * 0.5); a.sound(SoundEvents.CHAIN_STEP, 1.2f, 0.6f); }
                    return true;
                });
    }

    /** Leuchtfeuer: Nebel ueber allem, nur im kreisenden Lichtkegel ist man sicher. */
    public static Move lighthouse(int cd, int ticks, double deg, double r) {
        return move(cd, 34, 0, r, 0xFFF0B0).dmg(0.45).rest(20).still().blind()
                .begin(a -> { a.n = a.alive() ? Math.toDegrees(Math.atan2(a.dir.z, a.dir.x)) : a.rnd().nextInt(360); a.o = a.rnd().nextBoolean() ? 1.1 : -1.1; a.sound(SoundEvents.BEACON_ACTIVATE, 1.5f, 0.6f); })
                .wind((a, k) -> { if (k % 4 == 0) cone(a, deg, r); if (k % 6 == 0) Hits.fill(a.l(), a.pos(), r, ParticleTypes.WHITE_SMOKE, 12 + k); })
                .strike((a, k) -> {
                    if (k >= ticks) return false;
                    a.n += (double) a.o;
                    if (k % 4 == 0) { cone(a, deg, r); Hits.fill(a.l(), a.pos(), r, ParticleTypes.WHITE_SMOKE, 12); }
                    if (k % 30 == 0) a.sound(SoundEvents.BEACON_AMBIENT, 1.4f, 0.8f);
                    if (k % 16 == 0 && k > 0) {
                        Vec3 d = Hits.turn(X, a.n);
                        for (ServerPlayer p : Hits.players(a.t, r * 1.4)) {
                            Vec3 to = p.position().subtract(a.pos()).multiply(1, 0, 1);
                            if (Hits.angle(d, to) < deg / 2 + 4) continue;
                            if (a.hit(p)) { Hits.effect(p, MobEffects.DARKNESS, 50, 0); Effects.burst(a.l(), mid(p), ParticleTypes.SQUID_INK, 8, 0.4, 0.02); }
                        }
                    }
                    return true;
                });
    }

    private static void cone(Act a, double deg, double r) {
        Vec3 d = Hits.turn(X, a.n), h = a.pos().add(0, a.mob().getBbHeight() * 0.8, 0);
        Hits.wedge(a.l(), a.pos(), d, r, deg, ParticleTypes.END_ROD);
        Effects.line(a.l(), h, a.pos().add(d.scale(r)), Effects.dust(0xFFF0B0, 1.4f), 0.8);
    }

    /** Zaehlt herunter und zerplatzt, wenn man es nicht vorher zerschlaegt. */
    public static Ability countdown(int ticks, Elem el, double r, double f) {
        return t -> {
            if (t.age % 5 != 0) return;
            double q = t.age / (double) ticks;
            Hits.circle(t.level(), t.mob.position(), r * Math.min(1, q), el.dust());
            if (t.age % 20 == 0) Hits.circle(t.level(), t.mob.position(), r, Effects.dust(0xFF3030, 0.9f));
            if (t.age % Math.max(5, (int) (20 - q * 15) / 5 * 5) == 0) Effects.sound(t.level(), t.mob, SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 0.7f + (float) q);
            if (t.age < ticks) return;
            Hits.blast(t, t.mob.position(), r, f, 0.9);
            for (LivingEntity e : Hits.round(t, t.mob.position(), r, 3)) el.touch(e);
            t.mob.kill(t.level());
        };
    }

    // ════════════════════════ Pilzgruft ════════════════════════

    private record Spore(double n, long at) {}

    private static final Map<UUID, Spore> SPORES = new HashMap<>();
    private static boolean hooked;

    private static void hook() {
        if (hooked) return;
        hooked = true;
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> SPORES.clear());
    }

    /** Sporen eines Spielers; vergehen von selbst (eine je zweieinhalb Sekunden). */
    public static double spores(LivingEntity e) {
        Spore s = SPORES.get(e.getUUID());
        return s == null ? 0 : Math.max(0, s.n - (Tasks.tick - s.at) / 50.0);
    }

    public static void addSpores(LivingEntity e, double n) {
        if (!(e instanceof ServerPlayer)) return;
        hook();
        double v = Math.max(0, spores(e) + n);
        if (v <= 0) SPORES.remove(e.getUUID());
        else SPORES.put(e.getUUID(), new Spore(v, Tasks.tick));
        if (n > 0 && e.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.CRIMSON_SPORE, e.getX(), e.getY() + 1.2, e.getZ(), 6, 0.3, 0.5, 0.3, 0);
    }

    /** Jeder Treffer saet Sporen. */
    public static Ability sporeHit(double n) { return Powers.onHit((t, e) -> addSpores(e, n)); }

    /** Zeigt die Sporen ueber den Koepfen; wer zu viele hat, verwandelt sich fuer ein paar Sekunden in einen Pilz. */
    public static Ability sporeWatch(int limit, String young, int max) {
        return t -> {
            if (t.age % 10 != 0) return;
            ServerLevel l = t.level();
            for (ServerPlayer p : Hits.players(t, 40)) {
                int c = (int) spores(p);
                if (c <= 0) continue;
                for (int i = 0; i < limit; i++) {
                    double q = Math.PI * 2 * i / limit + t.age * 0.02;
                    Hits.dot(l, Effects.dust(i < c ? c >= limit - 2 ? 0xFF3A2A : 0xD08A4A : 0x4A3A32, i < c ? 1.1f : 0.5f), p.getX() + Math.cos(q) * 0.55, p.getY() + 2.25, p.getZ() + Math.sin(q) * 0.55);
                }
                if (c >= limit) transform(t, p, young, max);
            }
        };
    }

    private static void transform(Tracked t, ServerPlayer p, String young, int max) {
        SPORES.remove(p.getUUID());
        ServerLevel l = t.level();
        Hits.hit(t, p, 1.0);
        Hits.effect(p, MobEffects.SLOWNESS, 90, 3);
        Hits.effect(p, MobEffects.WEAKNESS, 110, 1);
        Hits.effect(p, MobEffects.NAUSEA, 100, 0);
        Hits.effect(p, MobEffects.MINING_FATIGUE, 90, 1);
        Hits.sound(l, p.position(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1f, 1.3f);
        Effects.burst(l, mid(p), ParticleTypes.CRIMSON_SPORE, 40, 0.6, 0.1);
        Parts.Prop cap = Parts.prop(l, p.position().add(0, 2.1, 0), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 0.8f, 100);
        Parts.Prop stem = Parts.prop(l, p.position().add(0, 1.2, 0), Blocks.MUSHROOM_STEM.defaultBlockState(), 0.55f, 100);
        cap.shape(new Quaternionf(), 1.2f, 0.7f, 1.2f, 4);
        loop(t, 2, 45, List.of(cap, stem), i -> {
            if (!Hits.fighter(p) || p.level() != l) return false;
            cap.move(p.position().add(0, 2.1, 0));
            stem.move(p.position().add(0, 1.5, 0));
            return true;
        });
        if (young != null) for (int i = 0; i < 2 && Hits.minions(t, young) < max; i++) Hits.call(t, young, p.position().add(Hits.turn(X, 180 * i + 40).scale(1.8)), 0.45);
    }

    /** Sporenwolke nach dem Tod. */
    public static Ability sporeDeath(double n, double r, double f) {
        return new OnEnd() {
            @Override public void died(Tracked t) {
                Vec3 c = t.mob.position();
                ServerLevel l = t.level();
                Hits.sound(l, c, SoundEvents.FUNGUS_BREAK, 1.3f, 0.6f);
                int[] i = {0};
                Tasks.repeat(1, 4, s -> {
                    Hits.circle(l, c, r, Effects.dust(0xC87A5A, 1f));
                    if (i[0]++ < 4) return true;
                    Effects.burst(l, c.add(0, 0.6, 0), ParticleTypes.CRIMSON_SPORE, 60, r / 2, 0.05);
                    Hits.sound(l, c, SoundEvents.SLIME_SQUISH, 1.2f, 0.6f);
                    for (LivingEntity e : Hits.round(t, c, r, 2.5)) { if (f > 0) Hits.hit(t, e, f); addSpores(e, n); }
                    return false;
                });
            }
        };
    }

    private abstract static class OnEnd implements Hits.OnDeath {
        private boolean seen;
        @Override public void tick(Tracked t) { if (!seen) { seen = true; Hits.know(t); } }
    }

    /** Treibende Sporenwolken, die langsam nachziehen. */
    public static Move clouds(int cd, int n) {
        return move(cd, 14, 2, 24, 0xC87A5A).dmg(0.25).blind()
                .begin(a -> a.sound(SoundEvents.SLIME_SQUISH, 1.3f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 1.8, ParticleTypes.CRIMSON_SPORE); })
                .once(a -> {
                    double f = a.m.f;
                    for (int j = 0; j < n; j++) {
                        Vec3[] c = {a.pos().add(Hits.turn(a.dir, n == 1 ? 0 : -50 + 100.0 * j / (n - 1)).scale(2 + a.reach()))};
                        int s = j;
                        loop(a.t, 2, 80, List.of(), i -> {
                            ServerLevel l = a.l();
                            ServerPlayer p = near(a.t, c[0]);
                            Vec3 d = p == null ? Vec3.ZERO : Hits.turn(Hits.flat(c[0], p.position()), Math.sin(i * 0.12 + s) * 35).scale(0.24);
                            c[0] = Hits.free(l, c[0], c[0].add(d));
                            l.sendParticles(ParticleTypes.CRIMSON_SPORE, c[0].x, c[0].y + 1, c[0].z, 8, 0.8, 0.6, 0.8, 0);
                            if (i % 4 == 0) Hits.circle(l, c[0], 1.7, Effects.dust(0xC87A5A, 1.3f));
                            if (i % 6 == 0 && i > 3) for (LivingEntity e : Hits.round(a.t, c[0], 1.7, 2.2)) { Hits.hit(a.t, e, f); addSpores(e, 1); }
                            return true;
                        });
                    }
                });
    }

    private static ServerPlayer near(Tracked t, Vec3 c) {
        ServerPlayer best = null;
        for (ServerPlayer q : Hits.players(t, 34)) if (best == null || q.position().distanceToSqr(c) < best.position().distanceToSqr(c)) best = q;
        return best;
    }

    /** Myzelfeld: heilt den Herrn, wenn er darin steht, und saet Sporen auf Spieler. */
    public static Ability node(double r, double heal) {
        return t -> {
            if (t.age % 10 == 0) { Hits.fill(t.level(), t.mob.position(), r, ParticleTypes.MYCELIUM, 10); if (t.age % 20 == 0) Hits.circle(t.level(), t.mob.position(), r, Effects.dust(0x9A6AC8, 1.1f)); }
            if (t.age % 20 != 10) return;
            for (LivingEntity e : Hits.round(t, t.mob.position(), r, 2)) addSpores(e, 1);
            Tracked m = master(t);
            if (m == null || m.hpFrac() >= 1 || flat(m.mob.position(), t.mob.position()) > r + m.mob.getBbWidth() * 0.5) return;
            m.mob.heal((float) (m.mob.getMaxHealth() * heal));
            zap(t.level(), mid(t.mob), mid(m.mob), Effects.dust(0x9A6AC8, 1f));
            Effects.burst(t.level(), mid(m.mob), ParticleTypes.HEART, 2, 0.5, 0);
        };
    }

    /** Kapsel: schluepft nach einer Weile, wenn man sie nicht zerschlaegt. */
    public static Ability hatch(int ticks, String young, int n) {
        return t -> {
            if (t.age % 10 != 0) return;
            double q = t.age / (double) ticks;
            Hits.circle(t.level(), t.mob.position(), 1.6 - 1.2 * Math.min(1, q), Effects.dust(0xE0C060, 1f));
            if (t.age > ticks - 30) Effects.sound(t.level(), t.mob, SoundEvents.SNIFFER_EGG_CRACK, 1f, 0.8f);
            if (t.age < ticks) return;
            Vec3 c = t.mob.position();
            Tracked m = master(t);
            Effects.sound(t.level(), t.mob, SoundEvents.SNIFFER_EGG_HATCH, 1.2f, 0.7f);
            for (int i = 0; i < n; i++) {
                Vec3 p = Hits.free(t.level(), c, c.add(Hits.turn(X, 360.0 * i / n).scale(1)));
                if (m != null) { Hits.call(m, young, p, 0.45); continue; }
                Mob y = Mobs.spawn(t.level(), p.x, p.y, p.z, young, t.rank, 0.45);
                if (y != null) inherit(t, y);
            }
            t.mob.discard();
        };
    }

    /** Verkleidung: wird zu einem von mehreren Pilzen und bricht aus einem hervor (der echte zittert vorher). */
    public static Move decoys(int cd, int n) {
        return move(cd, 10, 2, 16, 0xB05A3A).dmg(1.5).rest(14).blind()
                .begin(a -> { a.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.2f); Effects.burst(a.l(), mid(a.mob()), ParticleTypes.CRIMSON_SPORE, 30, 0.5, 0.05); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    ServerLevel l = a.l();
                    if (k == 0) {
                        vanish(a.t, true);
                        double off = a.rnd().nextInt(360);
                        for (int i = 0; i < n; i++) {
                            Vec3 p = Hits.free(l, a.foe.position(), a.foe.position().add(Hits.turn(X, off + 360.0 * i / n).scale(2.4)));
                            a.pts.add(p);
                            a.props.add(Parts.prop(l, p.add(0, 0.75, 0), (i % 2 == 0 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState(), 0.9f, 70));
                            a.props.add(Parts.prop(l, p.add(0, 0.2, 0), Blocks.MUSHROOM_STEM.defaultBlockState(), 0.4f, 70));
                        }
                        tidy(a, 70);
                        a.n = a.rnd().nextInt(n);
                        Vec3 p = a.pts.get((int) a.n);
                        a.mob().teleportTo(p.x, p.y, p.z);
                        return true;
                    }
                    Vec3 c = a.pts.get((int) a.n);
                    if (k < 40) {
                        a.mob().setDeltaMovement(Vec3.ZERO);
                        if (k > 18) {
                            a.props.get((int) a.n * 2).move(c.add((a.rnd().nextDouble() - 0.5) * 0.3, 0.75, (a.rnd().nextDouble() - 0.5) * 0.3));
                            if (k % 4 == 0) { l.sendParticles(ParticleTypes.CRIMSON_SPORE, c.x, c.y + 1.2, c.z, 6, 0.3, 0.2, 0.3, 0); Hits.sound(l, c, SoundEvents.FUNGUS_HIT, 1f, 0.8f); }
                            if (k > 26 && k % 4 == 0) Hits.circle(l, c, 2.8, a.dust());
                        }
                        return true;
                    }
                    vanish(a.t, false);
                    a.sound(SoundEvents.FUNGUS_BREAK, 1.4f, 0.6f);
                    Effects.burst(l, c.add(0, 0.8, 0), ParticleTypes.CRIMSON_SPORE, 40, 1, 0.1);
                    for (LivingEntity e : Hits.round(a.t, c, 2.8, 2.5)) if (a.hit(e)) { addSpores(e, 1); Hits.knock(e, c, 0.6, 0.35); }
                    return false;
                })
                .end(a -> vanish(a.t, false));
    }

    /** Wurzel: laeuft auf das Ziel zu und verzweigt sich dort. */
    public static Move roots(int cd, Elem el, int forks) {
        return move(cd, 16, 2, 20, el.rgb).dmg(1.0).late(3)
                .begin(a -> a.sound(SoundEvents.ROOTED_DIRT_BREAK, 1.4f, 0.5f))
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    double len = Math.max(2, flat(a.pos(), a.aim) - 2);
                    Vec3 s = a.pos().add(0, 0.15, 0), v = s.add(a.dir.scale(len));
                    Effects.line(a.l(), s, v, a.dust(), 0.6);
                    for (int i = 0; i < forks; i++) Effects.line(a.l(), v, v.add(Hits.turn(a.dir, fork(i, forks)).scale(6)), a.dust(), 0.8);
                })
                .once(a -> {
                    double len = Math.max(2, flat(a.pos(), a.aim) - 2), f = a.m.f;
                    Vec3 s = a.pos(), dir = a.dir, v = s.add(dir.scale(len));
                    a.sound(SoundEvents.EVOKER_FANGS_ATTACK, 1f, 0.6f);
                    int first = (int) Math.ceil(len / 0.8);
                    Hits.over(a.t, 1, first + 8, i -> {
                        if (i < first) burrowHit(a.t, s.add(dir.scale(i * 0.8)), el, f, i);
                        else for (int j = 0; j < forks; j++) burrowHit(a.t, v.add(Hits.turn(dir, fork(j, forks)).scale((i - first) * 0.8)), el, f, i);
                        return true;
                    });
                });
    }

    private static double fork(int i, int n) { return n == 1 ? 0 : -42 + 84.0 * i / (n - 1); }

    private static void burrowHit(Tracked t, Vec3 c, Elem el, double f, int i) {
        ServerLevel l = t.level();
        l.sendParticles(el.part(), c.x, c.y + 0.5, c.z, 4, 0.15, 0.5, 0.15, 0.02);
        l.sendParticles(ParticleTypes.POOF, c.x, c.y + 0.2, c.z, 1, 0.1, 0.1, 0.1, 0.01);
        if (i % 4 == 0) Hits.sound(l, c, SoundEvents.ROOTED_DIRT_BREAK, 0.9f, 0.7f);
        for (LivingEntity e : Hits.round(t, c, 0.9, 1.6)) if (t.ready("root" + e.getId(), 14) && Hits.hit(t, e, f)) { el.touch(e); Hits.push(e, new Vec3(0, 0.5, 0)); }
    }

    /** Aussaat: Reihen gehen nacheinander auf, jede mit einer anderen Luecke. */
    public static Move rows(int cd, Elem el, int rows, double width) {
        return move(cd, 22, 0, 16, el.rgb).dmg(1.1).rest(14).blind()
                .begin(a -> {
                    a.sound(SoundEvents.HOE_TILL.value(), 1.3f, 0.6f);
                    boolean left = a.rnd().nextBoolean();
                    for (int i = 0; i < rows; i++) { a.pts.add(new Vec3((left ? 1 : -1) * width * 0.28 + (a.rnd().nextDouble() - 0.5), 0, 0)); left = !left; }
                })
                .wind((a, k) -> {
                    if (k % 5 != 0) return;
                    Vec3 side = Hits.turn(a.dir, 90);
                    for (int i = 0; i < rows; i++) for (double w = -width / 2; w <= width / 2; w += 0.8) {
                        Vec3 p = a.pos().add(a.dir.scale(1.5 + i * 2.2)).add(side.scale(w));
                        Hits.dot(a.l(), Math.abs(w - a.pts.get(i).x) < 1.3 ? ParticleTypes.HAPPY_VILLAGER : a.dust(), p.x, p.y + 0.2, p.z);
                    }
                })
                .strike((a, k) -> {
                    if (k == 0) a.from = a.pos();
                    if (k % 9 != 0) return true;
                    int i = k / 9;
                    if (i >= rows) return false;
                    Vec3 side = Hits.turn(a.dir, 90), c = a.from.add(a.dir.scale(1.5 + i * 2.2));
                    double open = a.pts.get(i).x;
                    for (double w = -width / 2; w <= width / 2; w += 1) if (Math.abs(w - open) >= 1.3) {
                        Vec3 p = c.add(side.scale(w));
                        a.l().sendParticles(el.part(), p.x, p.y + 0.6, p.z, 4, 0.2, 0.5, 0.2, 0.03);
                    }
                    Hits.sound(a.l(), c, SoundEvents.FUNGUS_BREAK, 1.3f, 0.6f + i * 0.1f);
                    for (LivingEntity e : Hits.lane(a.t, c.subtract(side.scale(width / 2)), side, width, 1.0, 2.2)) {
                        double w = e.position().subtract(c).dot(side);
                        if (Math.abs(w - open) >= 1.3 && a.hit(e)) { el.touch(e); Hits.push(e, new Vec3(0, 0.45, 0)); }
                    }
                    return true;
                });
    }

    /** Broeckelt bei zwei Dritteln und einem Drittel: Schockring, danach schneller. */
    public static Ability crumble(Elem el, double r, double f) {
        int[] step = {0};
        return t -> {
            if (t.age % 5 != 0 || step[0] >= 2 || t.hpFrac() > (step[0] == 0 ? 0.66 : 0.33)) return;
            step[0]++;
            Effects.sound(t.level(), t.mob, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.6f);
            t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, step[0] - 1, false, false));
            Vec3 c = t.mob.position();
            loop(t, 2, 10, List.of(), i -> {
                Hits.circle(t.level(), c, r, i % 2 == 0 ? el.dust() : el.part());
                if (i < 8) return true;
                Hits.blast(t, c, r, f, 1);
                for (LivingEntity e : Hits.round(t, c, r, 3)) el.touch(e);
                return false;
            });
        };
    }

    /** Zwillingskappen: immer eine ist geschlossen (unverwundbar, funkelt), die andere offen. Faellt der Partner, ist der Herr betaeubt. */
    public static Ability caps(String partner, int period) {
        long[] gone = {-1};
        return t -> {
            if (t.age % 5 != 0) return;
            List<Tracked> l = Hits.minionList(t, partner);
            if (l.isEmpty()) {
                Hits.shield(t, "cap", false);
                if (gone[0] < 0) { gone[0] = t.age; if (t.age > 20) Hits.stun(t, 90); }
                if (t.age <= 20 || t.age - gone[0] > 340) { gone[0] = -1; Hits.call(t, partner, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 90).scale(3)), 1.0); }
                return;
            }
            gone[0] = -1;
            Tracked o = l.get(0);
            boolean me = t.age / period % 2 == 1;
            Hits.shield(t, "cap", me);
            Hits.shield(o, "cap", !me);
            if (t.age % period < 5) { Effects.sound(t.level(), t.mob, SoundEvents.FUNGUS_PLACE, 1.4f, 0.6f); Vec3 c = (me ? o : t).mob.position(); for (LivingEntity e : Hits.round(t, c, 3, 2.5)) Hits.knock(e, c, 0.8, 0.3); }
            if (t.age % 10 != 0) return;
            Tracked shut = me ? t : o, open = me ? o : t;
            for (int i = 0; i < 2; i++) Hits.circle(t.level(), shut.mob.position().add(0, 0.6 + i * 1.2, 0), shut.mob.getBbWidth() * 0.5 + 0.5, ParticleTypes.ENCHANTED_HIT);
            Effects.burst(t.level(), open.mob.position().add(0, open.mob.getBbHeight() + 0.4, 0), ParticleTypes.CRIMSON_SPORE, 6, 0.5, 0);
        };
    }

    /** Prophezeiung: zeigt eine Reihenfolge von Vierteln und laesst sie danach genau so zuschlagen. */
    public static Move prophecy(int cd, int n, double r) {
        return move(cd, 8, 0, r, 0xB084FF).dmg(1.3).rest(24).still().blind()
                .begin(a -> {
                    a.n = a.rnd().nextInt(90);
                    int[] seq = new int[n];
                    for (int i = 0; i < n; i++) do seq[i] = a.rnd().nextInt(4); while (i > 0 && seq[i] == seq[i - 1]);
                    a.o = seq;
                    a.aim = a.pos();
                    a.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.4f, 0.6f);
                })
                .strike((a, k) -> {
                    int[] seq = (int[]) a.o;
                    int show = 18, hit = 24, all = n * show + 16;
                    ServerLevel l = a.l();
                    if (k < n * show) {
                        int q = seq[k / show];
                        if (k % show == 0) a.sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.6f, 0.6f + q * 0.3f);
                        if (k % 5 == 0 && k % show < 14) quarter(l, a.aim, a.n + 90 * q, r, Effects.dust(0xB084FF, 1.5f));
                        return true;
                    }
                    if (k < all) { if (k % 5 == 0) Hits.circle(l, a.aim, 1.5, ParticleTypes.WITCH); return true; }
                    int j = (k - all) / hit, s = (k - all) % hit;
                    if (j >= n) return false;
                    if (s == 0) a.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4f, 0.8f);
                    if (s == hit - 1) {
                        int q = seq[j];
                        quarter(l, a.aim, a.n + 90 * q, r, ParticleTypes.CRIMSON_SPORE);
                        quarter(l, a.aim, a.n + 90 * q, r, ParticleTypes.SMOKE);
                        a.sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.6f, 0.6f + q * 0.3f);
                        a.sound(SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.8f);
                        for (LivingEntity e : Hits.sector(a.t, a.aim, Hits.turn(X, a.n + 90 * q), r, 90, 4)) if (a.hit(e)) { addSpores(e, 2); Hits.push(e, new Vec3(0, 0.4, 0)); }
                    }
                    return true;
                });
    }

    private static void quarter(ServerLevel l, Vec3 c, double deg, double r, ParticleOptions p) {
        Hits.wedge(l, c, Hits.turn(X, deg), r, 88, p);
        for (int i = 0; i < 26; i++) {
            Vec3 d = Hits.turn(X, deg + (l.getRandom().nextDouble() - 0.5) * 86).scale(Math.sqrt(l.getRandom().nextDouble()) * r);
            Hits.dot(l, p, c.x + d.x, c.y + 0.2, c.z + d.z);
        }
    }

    /** Sprungkappen: wer darauftritt, wird hochgeworfen und Sporen los. */
    public static Move bounce(int cd, int n, double r) {
        return move(cd, 12, 0, 26, 0x7CFF6B).rest(4).blind().free()
                .begin(a -> a.sound(SoundEvents.FUNGUS_PLACE, 1.4f, 1.2f))
                .once(a -> {
                    double off = a.rnd().nextInt(360);
                    for (int i = 0; i < n; i++) {
                        Vec3 c = Hits.free(a.l(), a.pos(), a.pos().add(Hits.turn(X, off + 360.0 * i / n).scale(r * (0.5 + a.rnd().nextDouble() * 0.5))));
                        Parts.Prop p = Parts.prop(a.l(), c.add(0, 0.3, 0), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 1, 220);
                        p.shape(new Quaternionf(), 1.7f, 0.5f, 1.7f, 4);
                        loop(a.t, 2, 100, List.of(p), k -> {
                            if (k % 10 == 0) Hits.circle(a.l(), c, 1.1, ParticleTypes.HAPPY_VILLAGER);
                            for (ServerPlayer q : Hits.players(a.t, 40)) {
                                if (flat(q.position(), c) > 1.1 || Math.abs(q.getY() - c.y) > 0.8 || !a.t.ready("cap" + q.getId(), 14)) continue;
                                Hits.push(q, new Vec3(0, 0.85, 0));
                                q.resetFallDistance();
                                Hits.effect(q, MobEffects.SLOW_FALLING, 30, 0);
                                addSpores(q, -4);
                                Hits.sound(a.l(), c, SoundEvents.SLIME_JUMP, 1f, 1.3f);
                            }
                            return true;
                        });
                    }
                });
    }

    /** Blaeht sich auf und platzt. */
    public static Move puff(double r, double n) {
        return move(40, 24, 0, 2.2, 0xC8A07A).dmg(1.3).free().blind()
                .begin(a -> {
                    a.sound(SoundEvents.PUFFER_FISH_BLOW_UP, 1.2f, 0.7f);
                    Hits.effect(a.mob(), MobEffects.SLOWNESS, 40, 2);
                    Parts.Prop p = Parts.prop(a.l(), mid(a.mob()), Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState(), 0.6f, 40);
                    a.props.add(p);
                    tidy(a, 36);
                })
                .wind((a, k) -> {
                    for (Parts.Prop p : a.props) { p.move(mid(a.mob())); if (k % 4 == 0) p.size(0.6f + 1.5f * k / a.total, 4); }
                    if (k % 3 == 0) Hits.circle(a.l(), a.pos(), r, a.dust());
                })
                .once(a -> {
                    Effects.burst(a.l(), mid(a.mob()), ParticleTypes.CRIMSON_SPORE, 80, r / 2, 0.1);
                    Hits.blast(a.t, a.pos(), r, a.m.f, 0.9);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), r, 2.5)) addSpores(e, n);
                    a.mob().kill(a.l());
                });
    }

    /** Heilbeet: Verbuendete darin heilen, Spieler darin sammeln Sporen. */
    public static Move bed(int cd, double r, double frac) {
        return move(cd, 16, 0, 24, 0x8AE07A).dmg(0.25).rest(8).blind()
                .when((t, e) -> !Hits.allies(t, 14).isEmpty())
                .begin(a -> {
                    Tracked best = null;
                    for (Tracked o : Hits.allies(a.t, 14)) if (best == null || o.hpFrac() < best.hpFrac()) best = o;
                    a.aim = best == null ? a.pos() : best.mob.position();
                    a.foe = null;
                    a.sound(SoundEvents.BONE_MEAL_USE, 1.2f, 0.7f);
                })
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 c = a.aim;
                    double f = a.m.f;
                    loop(a.t, 10, 12, List.of(), i -> {
                        Hits.circle(a.l(), c, r, a.dust());
                        Hits.fill(a.l(), c, r, ParticleTypes.COMPOSTER, 10);
                        for (Tracked o : Hits.allies(a.t, 24)) if (o.mob.position().distanceToSqr(c) < r * r && o.hpFrac() < 1) o.mob.heal((float) (o.mob.getMaxHealth() * frac));
                        if (i % 2 == 0) for (LivingEntity e : Hits.round(a.t, c, r, 2)) { Hits.hit(a.t, e, f); addSpores(e, 1); }
                        return true;
                    });
                });
    }

    // ════════════════════════ Dornenglashaus ════════════════════════

    /** Waechst nach: laesst einen Trieb zurueck, aus dem er einmal neu entsteht. */
    public static Ability regrow(String stump) {
        return new OnEnd() {
            @Override public void died(Tracked t) {
                if (t.mob.entityTags().contains("fs_regrown")) return;
                Vec3 p = Hits.ground(t.level(), t.mob.position());
                Mob m = Mobs.spawn(t.level(), p.x, p.y, p.z, stump, t.rank, 0.3);
                if (m == null) return;
                inherit(t, m);
                m.addTag("fs_grow:" + t.spec.id);
                Effects.burst(t.level(), p.add(0, 0.4, 0), ParticleTypes.COMPOSTER, 14, 0.4, 0);
            }
        };
    }

    /** Trieb: waechst nach so vielen Ticks wieder zum alten Gegner heran. */
    public static Ability stump(int ticks) {
        return t -> {
            if (t.age % 10 != 0) return;
            String id = Mobs.tagValue(t.mob, "fs_grow:");
            double q = t.age / (double) ticks;
            t.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, t.mob.getX(), t.mob.getY() + 0.3 + q, t.mob.getZ(), 3, 0.3, 0.2, 0.3, 0);
            Hits.circle(t.level(), t.mob.position(), 1.3 * Math.min(1, q), Effects.dust(0x5FBF5F, 1f));
            if (t.age < ticks) return;
            if (id != null) {
                Mob m = Mobs.spawn(t.level(), t.mob.getX(), t.mob.getY(), t.mob.getZ(), id, t.rank, 0.5);
                if (m != null) { inherit(t, m); m.addTag("fs_regrown"); LivingEntity e = Hits.nearest(t, 30); if (e != null) m.setTarget(e); }
                Effects.sound(t.level(), t.mob, SoundEvents.AZALEA_LEAVES_PLACE, 1.4f, 0.6f);
            }
            t.mob.discard();
        };
    }

    /** Dornenring: schliesst sich, hinaus geht es nur durch die Luecken. */
    public static Move thornRing(int cd, double r, int gaps, Block look) {
        return move(cd, 20, 0, r + 6, 0x5FBF5F).dmg(0.9).rest(14).blind().late(0)
                .begin(a -> { a.n = a.rnd().nextInt(360); a.sound(SoundEvents.AZALEA_LEAVES_BREAK, 1.5f, 0.5f); })
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.aim, r, a.dust()); gapLines(a.l(), a.aim, a.n, gaps, r); } })
                .once(a -> {
                    Vec3 c = a.aim;
                    double f = a.m.f, off = a.n, turn = a.rnd().nextBoolean() ? 0.5 : -0.5;
                    int parts = 20;
                    double half = 24;
                    List<Parts.Prop> ps = new ArrayList<>();
                    List<Double> at = new ArrayList<>();
                    for (int i = 0; i < parts; i++) {
                        double g = 360.0 * i / parts;
                        if (inGap(g, gaps, half)) continue;
                        at.add(g);
                        ps.add(Parts.prop(a.l(), c.add(Hits.turn(X, off + g).scale(r)).add(0, 0.8, 0), look.defaultBlockState(), 1.1f, 110).spin(0.3f));
                    }
                    loop(a.t, 1, 60, ps, i -> {
                        ServerLevel l = a.l();
                        double rad = Math.max(1.2, r - (r - 1.2) * i / 54.0), o = off + turn * i;
                        for (int j = 0; j < ps.size(); j++) if (i % 2 == 0) ps.get(j).move(c.add(Hits.turn(X, o + at.get(j)).scale(rad)).add(0, 0.8, 0));
                        if (i % 5 == 0) { gapLines(l, c, o, gaps, rad); Hits.circle(l, c, rad, Effects.dust(0x8A1F3A, 0.9f)); }
                        if (i % 10 == 0) Hits.sound(l, c, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.4f, 0.6f);
                        if (i % 2 == 0) for (LivingEntity e : Hits.round(a.t, c, rad + 0.8, 2.2)) {
                            Vec3 d = e.position().subtract(c);
                            double dist = d.horizontalDistance();
                            if (dist < rad - 0.7 || inGap(Math.toDegrees(Math.atan2(d.z, d.x)) - o, gaps, half + 4)) continue;
                            if (a.t.ready("ring" + e.getId(), 16) && Hits.hit(a.t, e, f)) { Elem.ACID.touch(e); if (dist > 0.6) Hits.push(e, d.multiply(1, 0, 1).normalize().scale(-0.5).add(0, 0.2, 0)); }
                        }
                        if (i < 58) return true;
                        Effects.burst(l, c.add(0, 0.8, 0), ParticleTypes.COMPOSTER, 40, 1, 0.1);
                        Hits.blast(a.t, c, 2.4, f * 1.6, 0.9);
                        return false;
                    });
                });
    }

    private static boolean inGap(double deg, int gaps, double half) {
        double step = 360.0 / gaps, g = ((deg % step) + step) % step;
        return g < half || g > step - half;
    }

    private static void gapLines(ServerLevel l, Vec3 c, double off, int gaps, double r) {
        for (int i = 0; i < gaps; i++) { Vec3 d = Hits.turn(X, off + 360.0 * i / gaps); Effects.line(l, c.add(d.scale(Math.max(0.5, r - 1.5))).add(0, 0.3, 0), c.add(d.scale(r + 1.5)).add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 0.6); }
    }

    /** Knospe: blueht nach einer Weile auf, schleudert Dornen und heilt die Herrin. Zurueckschneiden verhindert es. */
    public static Ability bloom(int ticks, double heal, double f) {
        return t -> {
            if (t.age % 10 != 0) return;
            long g = t.age % ticks;
            double q = g / (double) ticks;
            Hits.circle(t.level(), t.mob.position(), 2.2 - 1.9 * q, Effects.dust(q > 0.7 ? 0xFF3050 : 0xC06080, 1f));
            if (q > 0.75) Effects.sound(t.level(), t.mob, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.9f, 0.6f + (float) q);
            if (g != 0) return;
            Vec3 c = t.mob.position().add(0, 0.9, 0);
            for (int i = 0; i < 12; i++) {
                Vec3 d = Hits.turn(X, 30.0 * i);
                new Hits.Shot(t, c.add(d.scale(0.5)), d.scale(0.45), f).trail(Effects.dust(0xD03058, 1f)).life(44).on((x, e) -> Elem.ACID.touch(e)).go();
            }
            Effects.sound(t.level(), t.mob, SoundEvents.AZALEA_LEAVES_PLACE, 1.4f, 1.2f);
            Tracked m = master(t);
            if (m == null || heal <= 0) return;
            m.mob.heal((float) (m.mob.getMaxHealth() * heal));
            zap(t.level(), c, mid(m.mob), Effects.dust(0xFF5080, 1f));
            Effects.burst(t.level(), mid(m.mob), ParticleTypes.HEART, 4, 0.5, 0);
        };
    }

    /** Haelt ein Opfer an einem Pfosten fest, bis der Pfosten faellt. */
    private static void bind(Tracked t, LivingEntity e, String post, double leash, Elem el, double f, int ticks) {
        Vec3 at = Hits.free(t.level(), e.position(), e.position().add(Hits.turn(X, t.level().getRandom().nextInt(360)).scale(leash > 2 ? 1.6 : 0.9)));
        Mob m = Hits.call(t, post, at, 0.4);
        if (m == null) return;
        Effects.sound(t.level(), e, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
        loop(t, 2, ticks / 2, List.of(), i -> {
            if (!m.isAlive() || m.isRemoved()) { if (e.isAlive()) Hits.sound(t.level(), e.position(), SoundEvents.CHAIN_BREAK, 1.2f, 1f); return false; }
            if (!Hits.prey(e) || e.level() != m.level() || i >= ticks / 2 - 1 || e.distanceToSqr(m) > 26 * 26) { m.discard(); return false; }
            if (i % 3 == 0) zap(t.level(), mid(m), mid(e), el.dust());
            double d = flat(m.position(), e.position());
            if (d > leash) {
                Hits.tug(e, Hits.flat(e.position(), m.position()).scale(Math.min(0.5, 0.16 + (d - leash) * 0.12)));
                if (i % 8 == 0) Hits.magic(t, e, f);
            }
            if (leash < 2) {
                Hits.effect(e, MobEffects.SLOWNESS, 8, 4);
                if (i % 10 == 5 && Hits.magic(t, e, f)) el.touch(e);
            }
            return true;
        });
    }

    /** Fangranken: wer stehen bleibt, haengt fest, bis die Ranke zerschlagen ist. */
    public static Move snare(int cd, String post, int n) { return binder(cd, post, n, 1.1, Elem.ACID, 0x4FA84F, 120); }

    /** Eisenkugel: kettet Spieler an, die Kugel muss zerschlagen werden (auch von anderen). */
    public static Move shackle(int cd, String post, int n) { return binder(cd, post, n, 4.2, Elem.IRON, 0x9AA0AA, 200); }

    private static Move binder(int cd, String post, int n, double leash, Elem el, int rgb, int ticks) {
        return move(cd, 20, 0, 20, rgb).dmg(0.45).blind()
                .begin(a -> {
                    a.sound(leash > 2 ? SoundEvents.CHAIN_PLACE : SoundEvents.VINE_PLACE, 1.4f, 0.6f);
                    List<ServerPlayer> ps = new ArrayList<>(Hits.players(a.t, 22));
                    for (int i = 0; i < n && !ps.isEmpty(); i++) a.pts.add(ps.remove(a.rnd().nextInt(ps.size())).position());
                })
                .wind((a, k) -> { if (k % 4 == 0) for (Vec3 c : a.pts) { Hits.circle(a.l(), c, 1.7, a.dust()); Hits.circle(a.l(), c, 1.7 * k / a.total, el.part()); } })
                .once(a -> {
                    for (Vec3 c : a.pts) for (LivingEntity e : Hits.round(a.t, c, 1.6, 2.5)) {
                        if (!(e instanceof ServerPlayer)) { a.hit(e); continue; }
                        a.hit(e);
                        if (a.t.ready("bind" + e.getId(), ticks + 20)) bind(a.t, e, post, leash, el, a.m.f, ticks);
                    }
                });
    }

    /** Bienenschwarm: folgt Bewegung. Wer kurz stillsteht, wird verloren. */
    public static Move swarm(int cd, int n) {
        return move(cd, 14, 2, 24, 0xF2C23A).dmg(0.3).blind()
                .begin(a -> a.sound(SoundEvents.BEE_LOOP_AGGRESSIVE, 1.4f, 1f))
                .wind((a, k) -> { if (k % 3 == 0) a.l().sendParticles(Effects.dust(0xF2C23A, 0.8f), a.pos().x, a.pos().y + 1.6, a.pos().z, 8, 0.6, 0.4, 0.6, 0); })
                .once(a -> {
                    List<ServerPlayer> ps = Hits.players(a.t, 26);
                    double f = a.m.f;
                    for (int j = 0; j < n; j++) {
                        LivingEntity e = ps.isEmpty() ? a.foe : ps.get(j % ps.size());
                        if (e == null) return;
                        Vec3[] c = {Moves.muzzle(a).add(0, 0.4, 0).add(Hits.turn(a.dir, 60 * j).scale(0.6)), e.position()};
                        int[] calm = {0};
                        List<Parts.Prop> ps2 = new ArrayList<>();
                        for (int q = 0; q < 3; q++) ps2.add(Parts.prop(a.l(), c[0], Blocks.HONEYCOMB_BLOCK.defaultBlockState(), 0.16f, 170).spin(1.2f));
                        loop(a.t, 2, 72, ps2, i -> {
                            if (!Hits.prey(e) || e.level() != a.mob().level()) return false;
                            ServerLevel l = a.l();
                            boolean moved = e.position().distanceToSqr(c[1]) > 0.0025;
                            c[1] = e.position();
                            calm[0] = moved ? 0 : calm[0] + 1;
                            Vec3 d = mid(e).subtract(c[0]);
                            // Zehn Pruefungen Ruhe (eine Sekunde): der Schwarm irrt ab.
                            if (calm[0] > 10) d = new Vec3(Math.sin(i * 0.7), 0.4, Math.cos(i * 0.5));
                            c[0] = c[0].add(d.length() > 0.46 ? d.normalize().scale(0.46) : d);
                            for (int q = 0; q < 3; q++) ps2.get(q).move(c[0].add(Math.sin(i * 0.9 + q * 2) * 0.5, Math.cos(i * 0.7 + q) * 0.3, Math.cos(i * 0.9 + q * 2) * 0.5));
                            l.sendParticles(Effects.dust(0xF2C23A, 0.7f), c[0].x, c[0].y, c[0].z, 4, 0.35, 0.3, 0.35, 0);
                            if (i % 8 == 0) Hits.sound(l, c[0], SoundEvents.BEE_LOOP, 0.8f, 1.3f);
                            if (i % 5 == 0 && calm[0] <= 10 && mid(e).distanceToSqr(c[0]) < 1.7) { if (Hits.hit(a.t, e, f)) Elem.ACID.touch(e); Hits.sound(l, c[0], SoundEvents.BEE_STING, 1f, 1f); }
                            return calm[0] < 40;
                        });
                    }
                });
    }

    /** Schere: zwei Schneiden klappen von aussen zusammen. */
    public static Move shears(int cd, double len) {
        return move(cd, 14, 0, len * 0.85, 0xD8E0E6).dmg(1.2).late(3)
                .begin(a -> a.sound(SoundEvents.SHEARS_SNIP, 1.2f, 0.5f))
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    for (int s = -1; s <= 1; s += 2) Effects.line(a.l(), a.pos().add(0, 0.3, 0), a.pos().add(Hits.turn(a.dir, 62 * s).scale(len)).add(0, 0.3, 0), a.dust(), 0.4);
                    Hits.arc(a.l(), a.pos(), a.dir, len, 124, a.dust());
                })
                .strike((a, k) -> {
                    if (k > 10) return false;
                    double deg = 62 * (1 - k / 10.0);
                    for (int s = -1; s <= 1; s += 2) {
                        Vec3 d = Hits.turn(a.dir, deg * s);
                        Effects.line(a.l(), a.pos().add(0, 0.9, 0), a.pos().add(d.scale(len)).add(0, 0.9, 0), ParticleTypes.CRIT, 0.4);
                        for (LivingEntity e : Hits.lane(a.t, a.pos(), d, len, 0.45, 2.4)) if (a.t.ready("shear" + e.getId(), 16) && a.hit(e)) Hits.push(e, Hits.turn(a.dir, -90 * s).scale(0.35).add(0, 0.25, 0));
                    }
                    if (k == 10) a.sound(SoundEvents.SHEARS_SNIP, 1.6f, 0.8f);
                    return true;
                });
    }

    /** Wagt sich nur vor, wenn niemand hinsieht; erstarrt sonst und haelt viel aus, reisst sich nach einer Weile los. */
    public static Ability shy() {
        int[] held = {0}, loose = {0};
        boolean[] was = {false};
        return t -> {
            if (t.age % 4 != 0) return;
            if (loose[0] > 0) { loose[0]--; was[0] = false; return; }
            boolean seen = false;
            for (ServerPlayer p : Hits.players(t, 24)) {
                Vec3 to = mid(t.mob).subtract(p.getEyePosition()).normalize();
                if (p.getLookAngle().dot(to) > 0.6 && Hits.clear(t.level(), p.getEyePosition(), mid(t.mob))) seen = true;
            }
            if (!seen) { held[0] = Math.max(0, held[0] - 1); was[0] = false; return; }
            if (!was[0]) Effects.sound(t.level(), t.mob, SoundEvents.CREAKING_FREEZE, 1.2f, 1f);
            was[0] = true;
            t.mem.put("stun", t.age + 6);
            t.mob.getNavigation().stop();
            t.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12, 2, false, false));
            if (++held[0] >= 25) {
                held[0] = 0;
                loose[0] = 20;
                t.mem.remove("stun");
                Effects.sound(t.level(), t.mob, SoundEvents.CREAKING_ACTIVATE, 1.4f, 0.8f);
                Effects.burst(t.level(), mid(t.mob), ParticleTypes.ANGRY_VILLAGER, 6, 0.5, 0);
            }
        };
    }

    /** Blutenstaub: heilt Verbuendete, blendet und laehmt Spieler darunter. */
    public static Move pollen(int cd, double r, double frac) {
        return move(cd, 18, 0, 18, 0xF2D88A).dmg(0.5).rest(8).blind().late(0)
                .begin(a -> a.sound(SoundEvents.BEE_POLLINATE, 1.2f, 0.8f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 c = a.aim;
                    a.l().sendParticles(ParticleTypes.FALLING_NECTAR, c.x, c.y + 2.5, c.z, 40, r / 2, 0.4, r / 2, 0);
                    Hits.fill(a.l(), c, r, a.dust(), 40);
                    for (LivingEntity e : Hits.round(a.t, c, r, 3)) if (a.hit(e)) { Hits.effect(e, MobEffects.BLINDNESS, 40, 0); Hits.effect(e, MobEffects.SLOWNESS, 60, 1); }
                    for (Tracked o : Hits.allies(a.t, 14)) if (o.hpFrac() < 1) { o.mob.heal((float) (o.mob.getMaxHealth() * frac)); Effects.burst(a.l(), mid(o.mob), ParticleTypes.HEART, 2, 0.4, 0); }
                });
    }

    /** Scheiben fallen aus dem Dach, die Splitter bleiben kurz liegen. */
    public static Move glassfall(int cd, int n, BlockState pane) {
        return move(cd, 12, 0, 26, 0xBFE8E0).dmg(0.9).rest(12).blind()
                .begin(a -> a.sound(SoundEvents.GLASS_BREAK, 1.2f, 0.5f))
                .strike((a, k) -> {
                    if (k % 5 == 0) {
                        List<ServerPlayer> ps = Hits.players(a.t, 26);
                        if (!ps.isEmpty()) {
                            Vec3 b = ps.get(k / 5 % ps.size()).position();
                            Vec3 c = k % 15 == 0 ? b : Hits.free(a.l(), b, b.add((a.rnd().nextDouble() - 0.5) * 8, 0, (a.rnd().nextDouble() - 0.5) * 8));
                            double f = a.m.f;
                            drop(a.t, c, pane, 0.9f, 18, 1.5, f, Elem.IRON, v -> {
                                Hits.sound(a.l(), v, SoundEvents.GLASS_BREAK, 1f, 1f);
                                shards(a.t, v, f * 0.3);
                            });
                        }
                    }
                    return k < n * 5;
                });
    }

    private static void shards(Tracked t, Vec3 c, double f) {
        loop(t, 5, 12, List.of(), i -> {
            Hits.fill(t.level(), c, 1.4, ParticleTypes.WHITE_ASH, 4);
            Hits.circle(t.level(), c, 1.4, Effects.dust(0xBFE8E0, 0.7f));
            if (i % 2 == 1) for (LivingEntity e : Hits.round(t, c, 1.4, 1.2)) if (t.ready("shard" + e.getId(), 10) && Hits.hit(t, e, f)) Hits.effect(e, MobEffects.SLOWNESS, 20, 1);
            return true;
        });
    }

    /** Klappfallen am Boden: schnappen zu und halten kurz fest. */
    public static Move jaws(int cd, int n) {
        return move(cd, 14, 0, 18, 0x9AC84A).dmg(0.9).blind()
                .begin(a -> a.sound(SoundEvents.VINE_PLACE, 1.3f, 0.6f))
                .once(a -> {
                    double f = a.m.f;
                    for (int i = 0; i < n; i++) {
                        Vec3 c = i == 0 ? Hits.ground(a.l(), a.aim) : Hits.free(a.l(), a.pos(), a.aim.add((a.rnd().nextDouble() - 0.5) * 8, 0, (a.rnd().nextDouble() - 0.5) * 8));
                        Parts.Prop x = Parts.prop(a.l(), c.add(0.4, 0.2, 0), Blocks.MOSS_BLOCK.defaultBlockState(), 0.6f, 240);
                        Parts.Prop y = Parts.prop(a.l(), c.add(-0.4, 0.2, 0), Blocks.MOSS_BLOCK.defaultBlockState(), 0.6f, 240);
                        x.shape(new Quaternionf().rotationZ(0.5f), 0.2f, 0.9f, 1.1f, 6);
                        y.shape(new Quaternionf().rotationZ(-0.5f), 0.2f, 0.9f, 1.1f, 6);
                        int[] lit = {-1};
                        loop(a.t, 3, 74, List.of(x, y), k -> {
                            ServerLevel l = a.l();
                            if (lit[0] < 0) {
                                if (k % 4 == 0) Hits.circle(l, c, 1.3, a.dust());
                                if (k > 4 && !Hits.round(a.t, c, 1.2, 1.5).isEmpty()) { lit[0] = k; Hits.sound(l, c, SoundEvents.SCULK_CLICKING, 1.4f, 1.4f); }
                                return true;
                            }
                            if (k - lit[0] < 3) return true;
                            if (k - lit[0] == 3) {
                                x.shape(new Quaternionf(), 0.2f, 0.9f, 1.1f, 2);
                                y.shape(new Quaternionf(), 0.2f, 0.9f, 1.1f, 2);
                                Hits.sound(l, c, SoundEvents.EVOKER_FANGS_ATTACK, 1.2f, 0.8f);
                                for (LivingEntity e : Hits.round(a.t, c, 1.3, 1.8)) if (Hits.hit(a.t, e, f)) { Hits.effect(e, MobEffects.SLOWNESS, 30, 6); Elem.ACID.touch(e); }
                            }
                            return k - lit[0] < 10;
                        });
                    }
                });
    }

    /** Sturm in mehreren Saetzen, hinter dem eine Spur liegen bleibt. */
    public static Move trailDash(int cd, int runs, double len, Elem el) {
        return move(cd, 15, 3, len, el.rgb).dmg(1.3).rest(12).late(4)
                .begin(a -> a.sound(SoundEvents.GOAT_PREPARE_RAM, 1.3f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.6 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    int go = (int) (len / 0.7), per = go + 12, s = k % per;
                    if (k >= runs * per - 12) return false;
                    if (s >= go) {
                        if (a.alive() && s < per - 4) { a.aimAt(); Moves.face(a.t, a.dir); }
                        if (s % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.6 + a.reach(), a.dust());
                        return true;
                    }
                    if (s == 0) a.sound(SoundEvents.HORSE_GALLOP, 1.4f, 0.8f);
                    Hits.push(a.mob(), new Vec3(a.dir.x * 0.78, Math.min(0.05, a.mob().getDeltaMovement().y), a.dir.z * 0.78));
                    Moves.face(a.t, a.dir);
                    if (s % 4 == 1) Powers.field(a.t, a.pos(), 1.1, el, a.m.f * 0.2, 70);
                    if (s % 3 == 0) for (LivingEntity e : Hits.round(a.t, a.pos(), 0.9 + a.reach(), a.mob().getBbHeight())) {
                        if (a.t.ready("run" + e.getId(), 14) && a.hit(e)) Hits.push(e, a.dir.scale(1.0).add(0, 0.5, 0));
                    }
                    return true;
                });
    }

    /** Bluetenrad: Keile schlagen im Takt reihum ein, man muss mitlaufen. */
    public static Move petals(int cd, Elem el, int n, int turns, int arms, double r) {
        return move(cd, 20, 0, r, el.rgb).dmg(0.9).rest(18).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(360); a.o = a.rnd().nextBoolean() ? 1.0 : -1.0; a.aim = a.pos(); a.foe = null; a.sound(SoundEvents.NOTE_BLOCK_HARP.value(), 1.5f, 0.6f); })
                .wind((a, k) -> { if (k % 5 == 0) for (int i = 0; i < arms; i++) Hits.wedge(a.l(), a.aim, Hits.turn(X, a.n + 360.0 * i / arms), r, 360.0 / n, a.dust()); })
                .strike((a, k) -> {
                    int per = 9, b = k / per, s = k % per;
                    if (b >= n * turns) return false;
                    for (int i = 0; i < arms; i++) {
                        Vec3 d = Hits.turn(X, a.n + 360.0 * i / arms + (double) a.o * 360.0 / n * b), nx = Hits.turn(d, (double) a.o * 360.0 / n);
                        if (s % 4 == 0) Hits.wedge(a.l(), a.aim, nx, r, 360.0 / n, a.dust());
                        if (s != 0) continue;
                        Hits.wedge(a.l(), a.aim, d, r, 360.0 / n - 4, el.part());
                        for (double q = 2; q < r; q += 2) { Vec3 p = a.aim.add(d.scale(q)); a.l().sendParticles(ParticleTypes.CHERRY_LEAVES, p.x, p.y + 0.8, p.z, 3, 0.5, 0.4, 0.5, 0.02); }
                        for (LivingEntity e : Hits.sector(a.t, a.aim, d, r, 360.0 / n - 4, 4)) if (a.t.ready("petal" + e.getId(), 12) && a.hit(e)) { el.touch(e); Hits.push(e, new Vec3(0, 0.3, 0)); }
                    }
                    if (s == 0) a.sound(SoundEvents.NOTE_BLOCK_HARP.value(), 1.4f, 0.7f + b % n * 0.1f);
                    return true;
                });
    }

    /** Heckenpresse: zwei Waende ruecken von beiden Seiten zusammen, die Luecken liegen versetzt. */
    public static Move press(int cd, double width, double gap, double far, Block look) {
        return move(cd, 24, 0, far + 4, 0x3F8F3F).dmg(1.3).rest(18).blind()
                .begin(a -> {
                    a.sound(SoundEvents.AZALEA_LEAVES_BREAK, 1.6f, 0.4f);
                    a.foe = null;
                    double g = a.rnd().nextDouble() * (width - gap) / 2;
                    a.pts.add(new Vec3(g, 0, 0));
                    a.pts.add(new Vec3(-g, 0, 0));
                    a.o = a.dir;
                })
                .wind((a, k) -> {
                    if (k % 5 != 0) return;
                    Vec3 dir = (Vec3) a.o, side = Hits.turn(dir, 90);
                    for (int s = 0; s < 2; s++) {
                        Vec3 c = a.pos().add(dir.scale(s == 0 ? far : -far));
                        for (double w = -width / 2; w <= width / 2; w += 0.8) Hits.dot(a.l(), Math.abs(w - a.pts.get(s).x) < gap / 2 ? ParticleTypes.HAPPY_VILLAGER : a.dust(), c.x + side.x * w, c.y + 0.3, c.z + side.z * w);
                        Vec3 g = c.add(side.scale(a.pts.get(s).x));
                        Effects.line(a.l(), g.add(0, 0.3, 0), a.pos().add(side.scale(a.pts.get(s).x)).add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 1.6);
                    }
                })
                .once(a -> {
                    Vec3 dir = (Vec3) a.o, side = Hits.turn(dir, 90), mid = a.pos();
                    double f = a.m.f, o0 = a.pts.get(0).x, o1 = a.pts.get(1).x;
                    List<Parts.Prop> ps = new ArrayList<>();
                    List<double[]> at = new ArrayList<>();
                    for (int s = 0; s < 2; s++) for (double w = -width / 2; w <= width / 2; w += 1.8) {
                        if (Math.abs(w - (s == 0 ? o0 : o1)) < gap / 2) continue;
                        ps.add(Parts.prop(a.l(), mid.add(dir.scale(s == 0 ? far : -far)).add(side.scale(w)).add(0, 1, 0), look.defaultBlockState(), 1.6f, 80));
                        at.add(new double[]{s, w});
                    }
                    int len = 52;
                    loop(a.t, 1, len, ps, i -> {
                        ServerLevel l = a.l();
                        double d = far - (far + 3) * i / len;
                        for (int j = 0; j < ps.size(); j++) ps.get(j).move(mid.add(dir.scale(at.get(j)[0] == 0 ? d : -d)).add(side.scale(at.get(j)[1])).add(0, 1, 0));
                        if (i % 8 == 0) Hits.sound(l, mid, SoundEvents.AZALEA_LEAVES_STEP, 1.5f, 0.5f);
                        if (i % 2 == 0) for (int s = 0; s < 2; s++) {
                            Vec3 c = mid.add(dir.scale(s == 0 ? d : -d));
                            double open = s == 0 ? o0 : o1;
                            for (LivingEntity e : Hits.lane(a.t, c.subtract(side.scale(width / 2)), side, width, 0.8, 3)) {
                                double w = e.position().subtract(c).dot(side);
                                if (Math.abs(w - open) < gap / 2 || !a.t.ready("press" + e.getId(), 20)) continue;
                                if (Hits.hit(a.t, e, f)) { Elem.ACID.touch(e); Hits.push(e, dir.scale(s == 0 ? -0.8 : 0.8).add(0, 0.35, 0)); }
                            }
                        }
                        return true;
                    });
                });
    }

    /** Todesstich: trifft er, stirbt die Biene daran. */
    public static Move sting(int cd) {
        return move(cd, 16, 2, 12, 0xF2C23A).dmg(2.0).late(2)
                .begin(a -> a.sound(SoundEvents.BEE_LOOP_AGGRESSIVE, 1.2f, 1.5f))
                .wind((a, k) -> { if (k % 2 == 0) Effects.line(a.l(), mid(a.mob()), a.aim.add(0, 1, 0), a.dust(), 0.7); })
                .strike((a, k) -> {
                    Vec3 d = a.aim.add(0, 0.9, 0).subtract(a.pos());
                    if (k == 0) a.dir = d.lengthSqr() < 0.01 ? a.dir : d.normalize();
                    if (k > 12) return false;
                    a.mob().move(MoverType.SELF, a.dir.scale(0.85));
                    for (LivingEntity e : Hits.round(a.t, a.pos().add(0, -0.8, 0), 0.9, 1.8)) {
                        if (!a.hit(e)) continue;
                        Elem.ACID.touch(e);
                        a.sound(SoundEvents.BEE_STING, 1.4f, 0.8f);
                        a.mob().kill(a.l());
                        return false;
                    }
                    return true;
                });
    }

    // ════════════════════════ Kettengefaengnis ════════════════════════

    /** Suchlichter: wer zu lange im Kegel steht, loest Alarm aus. Hinter Saeulen sieht es nichts. */
    public static Move searchlight(int cd, int n, int ticks, String call, int max) {
        return move(cd, 14, 0, 40, 0xFFF6C0).dmg(1.3).rest(8).blind()
                .begin(a -> a.sound(SoundEvents.BEACON_ACTIVATE, 1.5f, 1.4f))
                .once(a -> {
                    double f = a.m.f, r = 2.3;
                    for (int j = 0; j < n; j++) {
                        Vec3[] c = {Hits.free(a.l(), a.pos(), a.pos().add(Hits.turn(a.dir, 360.0 * j / n + 70).scale(9)))};
                        Map<UUID, Integer> seen = new HashMap<>();
                        int s = j;
                        loop(a.t, 2, ticks / 2, List.of(), i -> {
                            ServerLevel l = a.l();
                            ServerPlayer p = near(a.t, c[0]);
                            if (p != null) {
                                Vec3 d = Hits.turn(Hits.flat(c[0], p.position()), Math.sin(i * 0.08 + s * 2) * 40);
                                double dist = flat(c[0], p.position());
                                c[0] = Hits.ground(l, c[0].add(d.scale(Math.min(0.36, dist))));
                            }
                            Vec3 head = a.pos().add(0, a.mob().getBbHeight() + 0.4, 0);
                            if (i % 3 == 0) { Hits.circle(l, c[0], r, ParticleTypes.END_ROD); Hits.fill(l, c[0], r, Effects.dust(0xFFF6C0, 1.2f), 5); }
                            if (i % 5 == 0) Effects.line(l, head, c[0], Effects.dust(0xFFF6C0, 0.7f), 1.5);
                            if (i % 4 != 0) return true;
                            for (ServerPlayer q : Hits.players(a.t, 40)) {
                                boolean in = flat(q.position(), c[0]) < r && Hits.clear(l, head, mid(q));
                                int v = in ? seen.getOrDefault(q.getUUID(), 0) + 1 : 0;
                                seen.put(q.getUUID(), v);
                                if (v > 0) Hits.sound(l, q.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 0.9f, 0.8f + v * 0.25f);
                                if (v < 4) continue;
                                seen.put(q.getUUID(), -4);
                                Hits.sound(l, q.position(), SoundEvents.BELL_BLOCK, 1.6f, 1.4f);
                                Vec3 at = q.position();
                                Hits.over(a.t, 3, 5, k -> {
                                    Hits.circle(l, at, 2.2, Effects.dust(0xFF2020, 1.3f));
                                    if (k < 4) return true;
                                    Effects.line(l, head, at, ParticleTypes.CRIT, 0.4);
                                    Hits.blast(a.t, at, 2.2, f, 0.5);
                                    return false;
                                });
                                if (call != null && Hits.minions(a.t, call) < max) Hits.call(a.t, call, at.add(Hits.turn(X, l.getRandom().nextInt(360)).scale(4)), 0.45);
                            }
                            return true;
                        });
                    }
                });
    }

    /** Fallbeile im Takt: jede dritte Bahn faellt, der Takt wandert weiter. */
    public static Move guillotines(int cd, int beats, int strips, double r) {
        return move(cd, 18, 0, r, 0xD8DCE6).dmg(1.5).rest(18).still().blind()
                .begin(a -> { a.dir = Hits.turn(X, 45 * a.rnd().nextInt(8)); a.foe = null; a.aim = a.pos(); a.n = a.rnd().nextInt(3); a.sound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.4f, 0.5f); })
                .wind((a, k) -> { if (k % 5 == 0) for (int j = 0; j < strips; j++) if (Math.floorMod(j + (int) a.n, 3) == 0) strip(a, j, strips, r, a.dust()); })
                .strike((a, k) -> {
                    int per = 16, beat = k / per, s = k % per;
                    if (beat >= beats) return false;
                    Vec3 side = Hits.turn(a.dir, 90);
                    if (s == 0) a.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6f, 0.7f + 0.25f * (beat % 3));
                    for (int j = 0; j < strips; j++) {
                        if (Math.floorMod(j + (int) a.n + beat, 3) != 0) continue;
                        Vec3 c = a.aim.add(a.dir.scale((j - (strips - 1) / 2.0) * 2.7));
                        if (s % 5 == 0 && s < 12) strip(a, j, strips, r, a.dust());
                        if (s == 0) for (int b = -1; b <= 1; b++) {
                            Parts.Prop p = Parts.prop(a.l(), c.add(side.scale(b * r * 0.62)).add(0, 5.5, 0), Blocks.IRON_BLOCK.defaultBlockState(), 1, per + 6);
                            p.shape(yaw(a.dir), (float) (r * 0.6), 1.3f, 0.14f, 1);
                            a.props.add(p);
                            a.pts.add(c.add(side.scale(b * r * 0.62)));
                        }
                        if (s == 12) {
                            strip(a, j, strips, r, ParticleTypes.CRIT);
                            for (LivingEntity e : Hits.lane(a.t, c.subtract(side.scale(r)), side, r * 2, 1.15, 3)) if (a.t.ready("guil" + e.getId(), 8) && a.hit(e)) Powers.breakArmor(e, 60);
                        }
                    }
                    if (s == 0) tidy(a, per + 4);
                    // Die Beile stuerzen gemeinsam.
                    if (s >= 9 && s <= 12) for (int j = 0; j < a.props.size(); j++) a.props.get(j).move(a.pts.get(j).add(0, 5.5 - 4.8 * (s - 9) / 3.0, 0));
                    if (s == 12) a.sound(SoundEvents.ANVIL_LAND, 1f, 1.2f);
                    if (s == per - 1) { for (Parts.Prop p : a.props) p.remove(); a.props.clear(); a.pts.clear(); }
                    return true;
                });
    }

    private static void strip(Act a, int j, int strips, double r, ParticleOptions p) {
        Vec3 side = Hits.turn(a.dir, 90), c = a.aim.add(a.dir.scale((j - (strips - 1) / 2.0) * 2.7));
        Hits.track(a.l(), c.subtract(side.scale(r)), side, r * 2, 1.2, p);
    }

    /** Kaefig: Gitter um einen Spieler, hinaus nur durch die Tuer, dann schliesst sie sich. */
    public static Move cage(int cd, int n, double r) {
        return move(cd, 12, 0, 22, 0xB8BEC8).dmg(1.2).rest(8).blind()
                .begin(a -> a.sound(SoundEvents.IRON_DOOR_OPEN, 1.4f, 0.5f))
                .once(a -> {
                    List<ServerPlayer> ps = new ArrayList<>(Hits.players(a.t, 24));
                    for (int i = 0; i < n && !ps.isEmpty(); i++) bars(a.t, ps.remove(a.rnd().nextInt(ps.size())).position(), r, a.m.f);
                });
    }

    private static void bars(Tracked t, Vec3 c, double r, double f) {
        ServerLevel l = t.level();
        double door = l.getRandom().nextInt(360), half = 32;
        List<Parts.Prop> ps = new ArrayList<>();
        List<Vec3> at = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            double g = 30.0 * i;
            if (g < half || g > 360 - half) continue;
            Vec3 p = c.add(Hits.turn(X, door + g).scale(r)).add(0, 1.2, 0);
            at.add(p);
            Parts.Prop q = Parts.prop(l, p, Blocks.IRON_BLOCK.defaultBlockState(), 1, 120);
            q.shape(new Quaternionf(), 0.14f, 2.4f, 0.14f, 4);
            ps.add(q);
        }
        Vec3 d = Hits.turn(X, door);
        loop(t, 2, 34, ps, i -> {
            if (i < 18) {
                if (i % 2 == 0) { Hits.circle(l, c, r, Effects.dust(0xB8BEC8, 0.8f)); Effects.line(l, c.add(d.scale(r - 0.6)).add(0, 0.3, 0), c.add(d.scale(r + 1.6)).add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 0.5); }
                if (i % 5 == 0) Hits.sound(l, c, SoundEvents.CHAIN_STEP, 1.2f, 0.6f + i * 0.04f);
                // Gegen die Staebe laufen hilft nicht.
                for (LivingEntity e : Hits.round(t, c, r + 0.4, 2)) {
                    Vec3 v = e.position().subtract(c);
                    if (v.horizontalDistance() < r - 0.5 || Hits.angle(d, v) < half + 6) continue;
                    Hits.tug(e, Hits.flat(e.position(), c).scale(0.3));
                }
                return true;
            }
            if (i == 18) {
                Hits.sound(l, c, SoundEvents.IRON_DOOR_CLOSE, 1.6f, 0.5f);
                for (LivingEntity e : Hits.round(t, c, r, 2.5)) Hits.effect(e, MobEffects.SLOWNESS, 30, 5);
            }
            double q = Math.min(1, (i - 18) / 10.0);
            for (int j = 0; j < ps.size(); j++) ps.get(j).move(at.get(j).add(c.subtract(at.get(j)).multiply(q * 0.8, 0, q * 0.8)));
            if (i % 2 == 0) Hits.circle(l, c, r, Effects.dust(0xFF3030, 1f));
            if (i < 29) return true;
            Effects.burst(l, c.add(0, 1, 0), ParticleTypes.CRIT, 30, 0.6, 0.3);
            Hits.sound(l, c, SoundEvents.ANVIL_LAND, 1.2f, 0.8f);
            for (LivingEntity e : Hits.round(t, c, r * 0.85, 2.5)) Hits.hit(t, e, f);
            return false;
        });
    }

    private static final int[] BOX = {0xFF4040, 0x40A0FF, 0x50E060, 0xFFD040, 0xD060FF, 0xFFFFFF};

    /** Zeugenstand: jeder Spieler muss rechtzeitig in seinen eigenen farbigen Kreis. */
    public static Move witness(int cd, int ticks, double far) {
        return move(cd, ticks, 0, 30, 0xE8E0C8).dmg(1.8).rest(20).still().blind()
                .begin(a -> {
                    Map<UUID, Object[]> who = new HashMap<>();
                    double off = a.rnd().nextInt(360);
                    List<ServerPlayer> ps = Hits.players(a.t, 34);
                    for (int i = 0; i < ps.size(); i++) {
                        Vec3 z = null;
                        for (int k = 0; k < 8; k++) {
                            z = Hits.free(a.l(), a.pos(), a.pos().add(Hits.turn(X, off + 360.0 * i / ps.size() + 45 * k).scale(far)));
                            if (flat(z, ps.get(i).position()) > 5) break;
                        }
                        who.put(ps.get(i).getUUID(), new Object[]{z, BOX[i % BOX.length]});
                    }
                    a.o = who;
                    a.sound(SoundEvents.MACE_SMASH_GROUND, 1.4f, 0.6f);
                })
                .wind((a, k) -> {
                    if (k % 4 == 0) for (ServerPlayer p : Hits.players(a.t, 40)) {
                        if (!(((Map<?, ?>) a.o).get(p.getUUID()) instanceof Object[] b)) continue;
                        Vec3 z = (Vec3) b[0];
                        ParticleOptions d = Effects.dust((int) b[1], 1.3f);
                        Hits.circle(a.l(), z, 1.8, d);
                        Hits.circle(a.l(), z, 1.8 * (1 - k / (double) a.total), d);
                        for (int i = 0; i < 4; i++) Hits.dot(a.l(), d, p.getX(), p.getY() + 2.2 + i * 0.12, p.getZ());
                        if (k % 12 == 0) Effects.line(a.l(), p.position().add(0, 0.4, 0), z.add(0, 0.4, 0), d, 0.9);
                    }
                    if (k % 14 == 0) a.sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.8f, 0.6f + k * 0.01f);
                })
                .once(a -> {
                    a.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.8f);
                    for (ServerPlayer p : Hits.players(a.t, 40)) {
                        if (!(((Map<?, ?>) a.o).get(p.getUUID()) instanceof Object[] b)) continue;
                        if (flat((Vec3) b[0], p.position()) < 2.2) { Effects.burst(a.l(), mid(p), ParticleTypes.HAPPY_VILLAGER, 10, 0.4, 0); continue; }
                        if (a.hit(p)) { Effects.burst(a.l(), mid(p), ParticleTypes.CRIT, 30, 0.4, 0.3); Hits.effect(p, MobEffects.SLOWNESS, 50, 2); }
                    }
                });
    }

    /** Liegt an der Kette: kommt nicht weiter als r, bis sie bricht (halbes Leben oder zu lange gewartet). */
    public static Ability tether(double r) {
        Vec3[] home = {null};
        boolean[] loose = {false};
        int[] idle = {0};
        return t -> {
            if (home[0] == null) { if (t.age > 5) home[0] = t.mob.position(); return; }
            if (loose[0]) return;
            if (t.age % 4 == 0) zap(t.level(), home[0].add(0, 0.2, 0), mid(t.mob), Effects.dust(0x80868E, 0.7f));
            LivingEntity e = t.target();
            if (t.age % 10 == 0) idle[0] = e != null && flat(e.position(), home[0]) > r + 3 ? idle[0] + 1 : 0;
            if (t.hpFrac() < 0.5 || idle[0] > 12) {
                loose[0] = true;
                Effects.sound(t.level(), t.mob, SoundEvents.CHAIN_BREAK, 1.5f, 0.6f);
                Effects.burst(t.level(), mid(t.mob), ParticleTypes.CRIT, 20, 0.5, 0.2);
                t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, 1, false, false));
                t.mem.put("zeal", 1.25);
                return;
            }
            if (flat(t.mob.position(), home[0]) > r) Hits.push(t.mob, Hits.flat(t.mob.position(), home[0]).scale(0.45).add(0, Math.min(0.1, t.mob.getDeltaMovement().y), 0));
        };
    }

    /** Peitscht einen Verbuendeten auf: kostet ihn Leben, macht ihn schnell und stark. */
    public static Move lash(int cd) {
        return move(cd, 14, 0, 26, 0xC04040).rest(8).blind()
                .when((t, e) -> !Hits.allies(t, 10).isEmpty())
                .begin(a -> {
                    Tracked best = null;
                    for (Tracked o : Hits.allies(a.t, 10)) if (best == null || o.hpFrac() > best.hpFrac()) best = o;
                    a.o = best;
                    a.sound(SoundEvents.CHAIN_HIT, 1.2f, 0.8f);
                })
                .wind((a, k) -> { if (k % 4 == 0 && a.o instanceof Tracked o) zap(a.l(), mid(a.mob()), mid(o.mob), a.dust()); })
                .once(a -> {
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) return;
                    if (o.hpFrac() > 0.2) o.mob.setHealth(o.mob.getHealth() - o.mob.getMaxHealth() * 0.08f);
                    o.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1, false, false));
                    o.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 1, false, false));
                    Effects.burst(a.l(), mid(o.mob), ParticleTypes.ANGRY_VILLAGER, 6, 0.4, 0);
                    a.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.6f);
                });
    }

    /** Richtschlag: Sprung und langer, schmaler Hieb; wer wenig Leben hat, wird schwerer getroffen. */
    public static Move behead(int cd, double len) {
        return move(cd, 20, 0, len, 0x9A0A14).dmg(1.4).rest(18).late(5)
                .begin(a -> a.sound(SoundEvents.ANVIL_USE, 1f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) { Hits.track(a.l(), a.pos(), a.dir, len, 0.7, a.dust()); if (k == 6) Hits.push(a.mob(), new Vec3(0, 0.35, 0)); } })
                .once(a -> {
                    a.sound(SoundEvents.MACE_SMASH_GROUND, 1.3f, 0.7f);
                    Effects.line(a.l(), a.pos().add(0, 0.4, 0), a.pos().add(a.dir.scale(len)).add(0, 0.4, 0), ParticleTypes.SWEEP_ATTACK, 1);
                    for (LivingEntity e : Hits.lane(a.t, a.pos(), a.dir, len, 0.7, 3)) {
                        boolean weak = e.getHealth() < e.getMaxHealth() * 0.35f;
                        if (a.hit(e, weak ? 1.7 : 1) && weak) Effects.burst(a.l(), mid(e), ParticleTypes.DAMAGE_INDICATOR, 20, 0.4, 0.2);
                    }
                });
    }

    /** Eiserne Jungfrau: oeffnet sich, saugt alles davor heran und schlaegt zu. Nur offen ist sie verwundbar. */
    public static Move maiden(int cd, double r) {
        return move(cd, 22, 0, r, 0x8A8F9A).dmg(1.9).rest(34)
                .begin(a -> a.sound(SoundEvents.IRON_DOOR_OPEN, 1.5f, 0.4f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.wedge(a.l(), a.pos(), a.dir, r, 80, a.dust()); Hits.wedge(a.l(), a.pos(), a.dir, 2.4 + a.reach(), 100, Effects.dust(0xFF3030, 1f)); } })
                .strike((a, k) -> {
                    if (k < 26) {
                        if (k % 3 == 0) for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r, 80, 3)) Hits.tug(e, Hits.flat(e.position(), a.pos()).scale(0.22));
                        if (k % 6 == 0) { Hits.wedge(a.l(), a.pos(), a.dir, r, 80, ParticleTypes.SMOKE); a.sound(SoundEvents.CHAIN_STEP, 1.2f, 0.5f); }
                        return true;
                    }
                    a.sound(SoundEvents.IRON_DOOR_CLOSE, 1.8f, 0.4f);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, 2.4 + a.reach(), 100, 3)) if (a.hit(e)) { Powers.breakArmor(e, 120); Elem.BLOOD.touch(e); Hits.push(e, a.dir.scale(1.0).add(0, 0.4, 0)); }
                    return false;
                });
    }

    /** Gefesselter Riese: solange Kettenanker stehen, steckt er kaum etwas ein und kommt nicht weit. Jede gebrochene Kette macht ihn wilder. */
    public static Ability chained(String anchor, int n, double r) {
        Vec3[] home = {null};
        int[] left = {-1};
        return t -> {
            if (home[0] == null) {
                if (t.age < 12) return;
                home[0] = t.mob.position();
                for (int i = 0; i < n; i++) Hits.call(t, anchor, home[0].add(Hits.turn(X, 45 + 360.0 * i / n).scale(r)), 0.45);
                left[0] = Hits.minions(t, anchor);
                return;
            }
            if (t.age % 10 != 0) return;
            List<Tracked> l = Hits.minionList(t, anchor);
            int c = l.size();
            if (c < left[0]) {
                t.mem.put("zeal", 1 + 0.09 * (n - c));
                Effects.sound(t.level(), t.mob, SoundEvents.CHAIN_BREAK, 1.8f, 0.5f);
                Effects.burst(t.level(), mid(t.mob), ParticleTypes.CRIT, 40, 0.8, 0.3);
                Hits.stun(t, 50);
                left[0] = c;
            }
            if (c == 0) return;
            t.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 14, Math.min(2, c - 1), false, false));
            for (Tracked o : l) zap(t.level(), mid(o.mob), mid(t.mob), Effects.dust(0x8A8F9A, 1f));
            if (flat(t.mob.position(), home[0]) > r + 1) Hits.push(t.mob, Hits.flat(t.mob.position(), home[0]).scale(0.5).add(0, 0.1, 0));
        };
    }

    /** Wirft eine Waffe, die am Boden stecken bleibt und danach zurueckgezogen wird. */
    public static Move recall(int cd, Item look, int n) {
        return move(cd, 14, 3, 16, 0xC0C6D0).dmg(1.0).late(3)
                .begin(a -> a.sound(SoundEvents.CHAIN_PLACE, 1.2f, 0.9f))
                .wind((a, k) -> { if (k % 4 == 0) for (int i = 0; i < n; i++) Hits.track(a.l(), a.pos(), Hits.turn(a.dir, n == 1 ? 0 : -30 + 60.0 * i / (n - 1)), 12, 0.5, a.dust()); })
                .once(a -> {
                    a.sound(SoundEvents.TRIDENT_THROW.value(), 1f, 0.6f);
                    double f = a.m.f;
                    for (int j = 0; j < n; j++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -30 + 60.0 * j / (n - 1)), s = a.pos().add(0, 1, 0);
                        double far = Math.max(2, Hits.ray(a.l(), s, d, 12).distanceTo(s) - 0.5);
                        Parts.Prop p = Parts.prop(a.l(), s, look, 1f, 80);
                        Vec3 end = s.add(d.scale(far));
                        loop(a.t, 1, 52, List.of(p), i -> {
                            Vec3 c;
                            if (i < 10) c = s.add(d.scale(far * i / 10.0));
                            else if (i < 34) { c = end; if (i % 6 == 0) Effects.line(a.l(), mid(a.mob()), end, Effects.dust(0xC0C6D0, 0.7f), 0.8); }
                            else c = end.add(mid(a.mob()).subtract(end).scale((i - 34) / 16.0));
                            p.move(c);
                            if (i == 34) Hits.sound(a.l(), end, SoundEvents.CHAIN_HIT, 1.2f, 0.7f);
                            if (i % 2 == 0 && (i < 10 || i >= 34)) for (LivingEntity e : Hits.round(a.t, c.add(0, -1, 0), 0.9, 2)) if (a.t.ready("rec" + e.getId() + (i < 10), 14)) Hits.hit(a.t, e, f);
                            return i < 50;
                        });
                    }
                });
    }
}
