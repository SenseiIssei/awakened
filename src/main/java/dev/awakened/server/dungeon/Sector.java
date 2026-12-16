package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ein Abschnitt einer Expedition. Die Aufgaben stehen als Unterklassen in dieser Datei. */
abstract class Sector {
    interface Cleanup { void run(); }

    final Expedition ex;
    final int idx;
    final Scene.Area a;
    final Direction inDir, outDir;
    final BlockPos inPort, outPort;
    final RandomSource r;
    final List<Cleanup> cleanup = new ArrayList<>();
    boolean entered, done;
    long age;

    Sector(Expedition ex, int idx, Scene.Area a, Direction inDir, Direction outDir) {
        this.ex = ex;
        this.idx = idx;
        this.a = a;
        this.inDir = inDir;
        this.outDir = outDir;
        this.r = ex.r;
        inPort = inDir == null ? new BlockPos(a.cx, a.y, a.cz) : a.port(inDir.getOpposite());
        outPort = outDir == null ? null : a.port(outDir).above(a.hub);
    }

    static Sector create(String t, Expedition ex, int i, BlockPos c, Direction in, Direction out) {
        RandomSource r = ex.r;
        int x = c.getX(), y = c.getY(), z = c.getZ();
        // Lange Abschnitte liegen nur auf gerader Strecke
        boolean straight = in != null && in == out;
        boolean ew = in == Direction.EAST || in == Direction.WEST;
        if (!straight && (t.equals("FALLEN") || t.equals("SCHLUCHT") || t.equals("GRAT") || t.equals("FLUCHT"))) t = List.of("STURM", "HALTEN", "SIEGEL").get(r.nextInt(3));
        return switch (t) {
            case "VORHALLE" -> new Vestibule(ex, i, new Scene.Area(x, y, z, 16, 16, 14, Scene.Form.OKTOGON, r), in, out);
            case "STURM" -> new Assault(ex, i, hall(x, y, z, 26, 34, r), in, out);
            case "NESTER" -> new Nests(ex, i, hall(x, y, z, 28, 36, r), in, out);
            case "SIEGEL" -> new Seals(ex, i, new Scene.Area(x, y, z, 36, 36, 16, Scene.Form.HALLE, r), in, out);
            case "FALLEN" -> new Gauntlet(ex, i, new Scene.Area(x, y, z, ew ? 40 : 8, ew ? 8 : 40, 10, Scene.Form.HALLE, r), in, out);
            case "SCHLUCHT" -> {
                Scene.Area s = new Scene.Area(x, y, z, ew ? 40 : 14, ew ? 14 : 40, 24, Scene.Form.HALLE, r);
                s.pit = 26;
                yield new Jumps.Chasm(ex, i, s, in, out);
            }
            case "GRAT" -> {
                Scene.Area s = new Scene.Area(x, y, z, ew ? 42 : 11, ew ? 11 : 42, 20, Scene.Form.HALLE, r);
                s.pit = 26;
                yield new Jumps.Ridge(ex, i, s, in, out);
            }
            case "LEITERN" -> {
                int hub = shaft(ex.tier());
                Scene.Area s = new Scene.Area(x, y, z, 13, 13, hub + 10, Scene.Form.HALLE, r);
                s.pit = 12;
                s.hub = hub;
                yield new Jumps.Shaft(ex, i, s, in, out);
            }
            case "HALTEN" -> new Hold(ex, i, hall(x, y, z, 26, 34, r), in, out);
            case "LICHTER" -> new Lights(ex, i, new Scene.Area(x, y, z, 22, 22, 15, Scene.Form.OKTOGON, r), in, out);
            case "FINSTER" -> new Dark(ex, i, new Scene.Area(x, y, z, 34, 34, 13, Scene.Form.HOEHLE, r), in, out);
            case "FLUCHT" -> new Escape(ex, i, new Scene.Area(x, y, z, ew ? 42 : 7, ew ? 7 : 42, 11, Scene.Form.HALLE, r), in, out);
            case "WAECHTER" -> new Guardian(ex, i, new Scene.Area(x, y, z, 26, 26, 20, r.nextBoolean() ? Scene.Form.ROTUNDE : Scene.Form.OKTOGON, r), in, out);
            default -> new Boss(ex, i, new Scene.Area(x, y, z, 36, 36, 30, Scene.Form.ROTUNDE, r), in, out);
        };
    }

    /** Hoehe des Leiterschachts. */
    static int shaft(int tier) { return 30 + Math.min(15, tier * 2); }

    private static Scene.Area hall(int x, int y, int z, int min, int max, RandomSource r) {
        Scene.Form[] f = {Scene.Form.HALLE, Scene.Form.ROTUNDE, Scene.Form.KREUZ, Scene.Form.OKTOGON, Scene.Form.SCHIFF, Scene.Form.HOEHLE, Scene.Form.RAUTE};
        return new Scene.Area(x, y, z, min + r.nextInt(max - min + 1), min + r.nextInt(max - min + 1), 14 + r.nextInt(9), f[r.nextInt(f.length)], r);
    }

    // ── Von der Unterklasse ─────────────────────────────────────────────

    void plan(Deque<Runnable> jobs) { ex.scene.dress(jobs, a, (a.rx * a.rz) / 20); }
    void enter(List<ServerPlayer> here) {}
    abstract void tick(List<ServerPlayer> here);
    /** Faellt das Tor hinter der Gruppe zu? */
    boolean seals() { return false; }
    String status() { return ""; }
    boolean touch(ServerPlayer q, BlockPos pos, boolean hit) { return false; }
    /** Wurde diese Truhe im laufenden Abschnitt schon erreicht? */
    boolean opened(BlockPos chest) { return true; }
    /** Weit genug drin, dass der Abschnitt beginnt. */
    boolean deep(ServerPlayer q) { return inDir == null || along(q) > 5; }
    boolean fallen(ServerPlayer q) { return q.getY() < a.y - Math.max(5, a.pit - 6); }
    Vec3 back(ServerPlayer q) { return checkpoint(); }
    /** Boden mit Void-Feldern unter diesem Abschnitt. */
    VoidFloor pit() { return null; }
    /** Sprungstrecke, an der Traenke und Bewegungskuenste nichts nuetzen? */
    boolean jump() { return false; }
    /** Hier verirren sich keine Gegner. */
    boolean stays() { return false; }
    Vec3 checkpoint() { return inDir == null ? new Vec3(a.cx + 0.5, a.y + 1, a.cz + 0.5) : Vec3.atBottomCenterOf(inPort.relative(inDir, 2).above()); }

    // ── Werkzeuge ───────────────────────────────────────────────────────

    int tier() { return ex.tier(); }

    /** Schritte vom Eingang in Laufrichtung. */
    double along(ServerPlayer q) {
        if (inDir == null) return 0;
        return (q.getX() - inPort.getX() - 0.5) * inDir.getStepX() + (q.getZ() - inPort.getZ() - 0.5) * inDir.getStepZ();
    }

    /** Stelle: f Schritte vom Eingang, s seitlich. */
    Vec3 spot(double f, double s, double h) {
        Direction side = inDir.getClockWise();
        return new Vec3(inPort.getX() + 0.5 + inDir.getStepX() * f + side.getStepX() * s, a.y + h, inPort.getZ() + 0.5 + inDir.getStepZ() * f + side.getStepZ() * s);
    }

    int length() { return inDir.getAxis() == Direction.Axis.X ? a.rx * 2 : a.rz * 2; }
    int width() { return inDir.getAxis() == Direction.Axis.X ? a.rz : a.rx; }

    void at(Vec3 v, ParticleOptions o, int n) { ex.l.sendParticles(o, v.x, v.y, v.z, n, 0.15, 0.15, 0.15, 0.01); }

    /** Wie viele Gegner ungefaehr zugleich. */
    int cap() { return 12 + tier() + ex.players() * 3; }

    static final class Vestibule extends Sector {
        Vestibule(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override void tick(List<ServerPlayer> here) { if (age > 30) done = true; }
    }

    // ── Sturmhalle: Wellen, die sich ueberlappen ────────────────────────

    static final class Assault extends Sector {
        private Special.Pack pack;
        private int wave, waves;
        private long last;
        Assault(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override boolean seals() { return true; }
        @Override String status() { return entered ? ", Welle " + wave + "/" + waves + ", " + (pack == null ? 0 : pack.alive.size()) + " Gegner" : ""; }
        @Override void enter(List<ServerPlayer> here) {
            pack = ex.new Pack();
            waves = 3 + tier() / 3;
            ex.sound(here, SoundEvents.RAID_HORN.value(), 0.8f, 0.8f);
            next();
            cleanup.add(() -> {});
        }
        private void next() {
            wave++;
            last = Tasks.tick;
            int n = ex.few(7 + tier() + (ex.players() - 1) * 3);
            for (int i = 0; i < n; i++) pack.add(ex.place(this, ex.mob(), 1));
            int e = wave >= 2 ? 1 + tier() / 4 : tier() / 5;
            if (wave == waves) e++;
            for (int i = 0; i < e; i++) pack.add(ex.place(this, ex.elite(), 1));
        }
        @Override void tick(List<ServerPlayer> here) {
            int alive = pack.update();
            if (wave < waves) { if (alive <= 2 || Tasks.tick - last > 20 * 35) next(); return; }
            if (alive == 0) done = true;
        }
    }

    // ── Brutkerne: solange sie stehen, kommt Nachschub ──────────────────

    static final class Nests extends Sector {
        private final List<Expedition.Core> cores = new ArrayList<>();
        private Special.Pack pack;
        Nests(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override boolean seals() { return true; }
        @Override String status() { return entered ? ", " + cores.stream().filter(c -> !c.dead).count() + " Kerne, " + (pack == null ? 0 : pack.alive.size()) + " Gegner" : ""; }
        @Override void plan(Deque<Runnable> jobs) {
            super.plan(jobs);
            int n = Math.min(7, 4 + tier() / 3);
            jobs.add(() -> {
                for (int k = 0; k < n; k++) {
                    double ang = Math.PI * 2 * k / n + 0.5;
                    int x = a.cx + (int) (Math.cos(ang) * a.rx * 0.62), z = a.cz + (int) (Math.sin(ang) * a.rz * 0.62);
                    for (int t = 0; t < 12 && !a.in(x, z); t++) { x += Integer.signum(a.cx - x) * 2; z += Integer.signum(a.cz - z) * 2; }
                    BlockPos b = new BlockPos(x, a.y + 1, z);
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int h = 0; h <= 4; h++) ex.p.set(b.offset(dx, h, dz), Blocks.AIR);
                    Expedition.Core c = ex.new Core(b, Blocks.CRYING_OBSIDIAN, 12 + tier() * 2);
                    c.raise();
                    cores.add(c);
                }
            });
        }
        @Override void enter(List<ServerPlayer> here) {
            pack = ex.new Pack();
            for (int i = 0; i < ex.few(6 + tier() / 2); i++) pack.add(ex.place(this, ex.mob(), 0.9));
        }
        @Override boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
            for (Expedition.Core c : cores) if (c.at(pos)) { if (hit && entered) c.hit(q); return true; }
            return false;
        }
        @Override void tick(List<ServerPlayer> here) {
            int alive = pack.update();
            int left = 0;
            for (Expedition.Core c : cores) {
                if (c.dead) continue;
                left++;
                if (age % 8 == 0) Effects.ring(ex.l, Vec3.atBottomCenterOf(c.pos).add(0, 1.2, 0), 1.3, ParticleTypes.SOUL_FIRE_FLAME, 10);
                if ((age + c.pos.getX()) % Math.max(60, 120 - tier() * 6) == 0 && alive < cap()) {
                    boolean el = r.nextInt(6) == 0 && tier() >= 2;
                    Mob m = ex.spawn(el ? ex.elite() : ex.mob(), Vec3.atBottomCenterOf(c.pos).add(r.nextBoolean() ? 1.5 : -1.5, 0, r.nextBoolean() ? 1.5 : -1.5), 0.8, 1);
                    pack.add(m);
                    alive++;
                }
            }
            if (left == 0 && alive == 0) done = true;
        }
    }

    // ── Siegeltraeger: versteckt in Kammern ─────────────────────────────

    static final class Seals extends Sector {
        private final List<BlockPos> rooms = new ArrayList<>();
        private final List<Integer> kind = new ArrayList<>(); // 0 Traeger, 1 Hinterhalt, 2 Schatz, 3 Falle
        private final List<Boolean> open = new ArrayList<>();
        private final Map<Integer, Special.Pack> guards = new HashMap<>();
        private final List<Special.Gem> gems = new ArrayList<>();
        private final List<Special.Pack> rest = new ArrayList<>();
        private int need, got;
        Seals(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override String status() { return ", Siegel " + got + "/" + need; }
        @Override boolean opened(BlockPos b) { for (int i = 0; i < rooms.size(); i++) if (Math.abs(b.getX() - rooms.get(i).getX()) < 6 && Math.abs(b.getZ() - rooms.get(i).getZ()) < 6) return open.get(i); return true; }
        @Override void plan(Deque<Runnable> jobs) {
            int[][] pos = {{-24, -24}, {0, -25}, {24, -24}, {-25, 8}, {25, 8}, {-24, 25}, {24, 25}, {-12, 14}, {12, -12}};
            List<Integer> k = new ArrayList<>();
            need = Math.min(5, 2 + tier() / 2);
            for (int i = 0; i < pos.length; i++) k.add(i < need ? 0 : 1 + (i % 3));
            java.util.Collections.shuffle(k, new java.util.Random(r.nextLong()));
            for (int i = 0; i < pos.length; i++) {
                int x = a.cx + pos[i][0], z = a.cz + pos[i][1];
                // Kammern nicht auf die Laufachsen setzen
                if (Math.abs(x - a.cx) < 11 && Math.abs(z - a.cz) > 10 && (inDir == null || inDir.getAxis() == Direction.Axis.Z || outDir == Direction.SOUTH)) x += 14;
                if (Math.abs(z - a.cz) < 11 && Math.abs(x - a.cx) > 10 && inDir != null && inDir.getAxis() == Direction.Axis.X) z += 14;
                BlockPos c = new BlockPos(x, a.y, z);
                rooms.add(c);
                kind.add(k.get(i));
                open.add(false);
                int kk = k.get(i);
                jobs.add(() -> chamber(c, kk));
            }
            jobs.add(() -> { for (int i = 0; i < 30; i++) { BlockPos b = a.random(r, 0.9); boolean hit = false; for (BlockPos c : rooms) if (Math.abs(b.getX() - c.getX()) < 9 && Math.abs(b.getZ() - c.getZ()) < 9) hit = true; if (!hit) for (int h = 0; h < 2; h++) ex.p.set(b.above(h), ex.th.wallAlt); } });
        }
        private void chamber(BlockPos c, int k) {
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                boolean edge = Math.abs(dx) == 6 || Math.abs(dz) == 6;
                for (int h = 1; h <= 7; h++) {
                    boolean door = edge && h <= 3 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
                    ex.p.set(c.getX() + dx, c.getY() + h, c.getZ() + dz, h == 7 ? ex.th.wall : edge && !door ? ex.p.wall() : Blocks.AIR);
                }
            }
            ex.p.light(c.getX(), c.getY() + 6, c.getZ(), 10);
            if (k == 2) ex.chest(c.offset(0, 1, 0), 0);
            if (k == 3) for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) ex.p.set(c.getX() + dx, c.getY(), c.getZ() + dz, Blocks.MAGMA_BLOCK);
        }
        @Override void enter(List<ServerPlayer> here) {
            Special.Pack out = ex.new Pack();
            for (int i = 0; i < ex.few(6 + tier()); i++) out.add(ex.place(this, ex.mob(), 0.9));
            rest.add(out);
        }
        @Override void tick(List<ServerPlayer> here) {
            for (Special.Pack p : rest) p.update();
            for (int i = 0; i < rooms.size(); i++) {
                BlockPos c = rooms.get(i);
                if (!open.get(i)) {
                    for (ServerPlayer q : here) if (Math.abs(q.getX() - c.getX() - 0.5) < 5.5 && Math.abs(q.getZ() - c.getZ() - 0.5) < 5.5) { open.set(i, true); trigger(i, c); break; }
                    continue;
                }
                if (kind.get(i) == 0 && guards.containsKey(i) && guards.get(i).done()) {
                    guards.remove(i);
                    gems.add(ex.new Gem(Vec3.atBottomCenterOf(c).add(0, 2, 0), Items.HEAVY_CORE, 0xffc040));
                }
                if (kind.get(i) == 3 && age % 60 == 0) for (ServerPlayer q : here) if (Math.abs(q.getX() - c.getX() - 0.5) < 6 && Math.abs(q.getZ() - c.getZ() - 0.5) < 6) {
                    Vec3 at = q.position();
                    Effects.ring(ex.l, at, 2, ParticleTypes.FLAME, 24);
                    Tasks.later(20, () -> { for (ServerPlayer v : ex.l.getPlayers(v -> v.position().distanceToSqr(at) < 5)) { ex.hurt(v, 3 + ex.rank.power * 1.3); v.igniteForSeconds(4); } });
                }
            }
            for (Special.Gem g : gems) {
                g.tick();
                for (ServerPlayer q : here) if (g.near(q)) {
                    g.take();
                    got++;
                    ex.sound(here, SoundEvents.BEACON_POWER_SELECT, 1f, 0.8f + 0.1f * got);
                    Effects.burst(ex.l, g.pos, ParticleTypes.TOTEM_OF_UNDYING, 30, 0.4, 0.3);
                    break;
                }
            }
            if (got >= need) done = true;
        }
        private void trigger(int i, BlockPos c) {
            Vec3 m = Vec3.atBottomCenterOf(c.above());
            switch (kind.get(i)) {
                case 0 -> {
                    Special.Pack p = ex.new Pack();
                    Mob b = ex.spawn(ex.elite(), m, 1.25, 1.15);
                    if (b != null) b.setGlowingTag(true);
                    p.add(b);
                    for (int k = 0; k < 2 + tier() / 3; k++) p.add(ex.spawn(ex.mob(), m.add(r.nextInt(5) - 2, 0, r.nextInt(5) - 2), 0.9, 1));
                    guards.put(i, p);
                }
                case 1 -> {
                    Special.Pack p = ex.new Pack();
                    for (int k = 0; k < ex.few(5 + tier() / 2); k++) p.add(ex.spawn(ex.mob(), m.add(r.nextInt(7) - 3, 0, r.nextInt(7) - 3), 0.9, 1));
                    ex.l.playSound(null, c, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1f, 0.7f);
                    rest.add(p);
                }
                default -> {}
            }
        }
    }

    // ── Fallenstrasse: Strahlen, Wellen, Feuerfelder im Takt ────────────

    static final class Gauntlet extends Sector {
        private record Trap(int at, int type, int period, int shift) {}
        private final List<Trap> traps = new ArrayList<>();
        private final Map<UUID, Double> best = new HashMap<>();
        private final Map<UUID, Long> hurtAt = new HashMap<>();
        Gauntlet(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override void plan(Deque<Runnable> jobs) {
            int at = 8;
            while (at < length() - 5) {
                traps.add(new Trap(at, r.nextInt(5), Math.max(34, 62 - tier() * 3) + r.nextInt(14), r.nextInt(60)));
                at += Math.max(3, 6 - tier() / 3) + r.nextInt(3);
            }
            jobs.add(() -> {
                for (Trap t : traps) for (int s = -width(); s <= width(); s++) {
                    Vec3 v = spot(t.at, s, 0);
                    BlockPos b = BlockPos.containing(v);
                    if (a.in(b.getX(), b.getZ())) ex.p.set(b, t.type == 3 ? Blocks.MAGMA_BLOCK : ex.th.wallAlt);
                }
            });
        }
        @Override String status() { return ""; }
        @Override Vec3 back(ServerPlayer q) { return checkpoint(); }
        private void hit(ServerPlayer q, double f) {
            Long t = hurtAt.get(q.getUUID());
            if (t != null && Tasks.tick - t < 12) return;
            hurtAt.put(q.getUUID(), Tasks.tick);
            ex.hurt(q, (3 + ex.rank.power * 1.1) * f);
            Special.push(q, new Vec3(-inDir.getStepX() * 0.5, 0.25, -inDir.getStepZ() * 0.5));
        }
        @Override void tick(List<ServerPlayer> here) {
            for (Trap t : traps) {
                long k = Math.floorMod(Tasks.tick + t.shift, t.period);
                int on = t.period * 2 / 5;
                boolean active = k < on, warn = k >= t.period - 12;
                double w = width();
                switch (t.type) {
                    case 0, 3 -> { // Wand aus Energie
                        if (Tasks.tick % 3 == 0 && (active || warn)) for (double s = -w; s <= w; s += active ? 0.7 : 1.6) for (double h = 1.2; h < (active ? 4.5 : 1.5); h += 1) at(spot(t.at, s, h), active ? (t.type == 3 ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK) : ParticleTypes.SMOKE, 1);
                        if (active) for (ServerPlayer q : here) if (Math.abs(along(q) - t.at) < 0.8) hit(q, 1);
                    }
                    case 1 -> { // niedriger Strahl: darueber springen
                        if (Tasks.tick % 3 == 0) for (double s = -w; s <= w; s += 0.6) at(spot(t.at, s, 1.6), ParticleTypes.END_ROD, 1);
                        for (ServerPlayer q : here) if (Math.abs(along(q) - t.at) < 0.45 && q.getY() < a.y + 1.75) hit(q, 1);
                    }
                    case 2 -> { // wandernde Saege quer durch den Gang
                        double s = Math.sin((Tasks.tick + t.shift * 3) * (0.06 + tier() * 0.004)) * (w - 1.5);
                        Vec3 c = spot(t.at, s, 1.4);
                        if (Tasks.tick % 2 == 0) Effects.ring(ex.l, c, 1.5, ParticleTypes.CRIT, 12);
                        for (ServerPlayer q : here) if (q.position().distanceToSqr(c.x, a.y + 1, c.z) < 3.6) hit(q, 1.2);
                    }
                    default -> { // Feld: nur eine Seite ist sicher, wechselnd
                        boolean left = Math.floorMod((Tasks.tick + t.shift) / t.period, 2) == 0;
                        if (Tasks.tick % 4 == 0) for (double s = 0.5; s <= w; s += 1) at(spot(t.at + 0.5, left ? -s : s, 1.3), ParticleTypes.SOUL_FIRE_FLAME, 1);
                        for (ServerPlayer q : here) {
                            if (Math.abs(along(q) - t.at - 0.5) > 1.2) continue;
                            Vec3 m = spot(t.at, 0, 1);
                            Direction side = inDir.getClockWise();
                            double s = (q.getX() - m.x) * side.getStepX() + (q.getZ() - m.z) * side.getStepZ();
                            if (left == s < 0 && Math.abs(s) > 0.4) hit(q, 0.9);
                        }
                    }
                }
            }
            for (ServerPlayer q : here) {
                best.merge(q.getUUID(), along(q), Math::max);
                if (along(q) > length() - 4) done = true;
            }
        }
    }

    // ── Bannkreise halten, waehrend alles angreift ──────────────────────

    static final class Hold extends Sector {
        private final List<Vec3> zones = new ArrayList<>();
        private double[] prog;
        private Special.Pack pack;
        private int at;
        Hold(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override boolean seals() { return true; }
        @Override String status() { return entered ? ", Kreis " + Math.min(at + 1, zones.size()) + "/" + zones.size() + ", " + (prog == null || at >= zones.size() ? 100 : (int) (prog[at] * 100)) + " %" : ""; }
        @Override void plan(Deque<Runnable> jobs) {
            super.plan(jobs);
            int n = 2 + tier() / 3;
            for (int k = 0; k < n; k++) {
                double ang = Math.PI * 2 * k / n + r.nextDouble();
                int x = a.cx + (int) (Math.cos(ang) * a.rx * 0.45), z = a.cz + (int) (Math.sin(ang) * a.rz * 0.45);
                for (int t = 0; t < 10 && !a.in(x, z); t++) { x += Integer.signum(a.cx - x) * 2; z += Integer.signum(a.cz - z) * 2; }
                zones.add(new Vec3(x + 0.5, a.y + 1, z + 0.5));
                int fx = x, fz = z;
                jobs.add(() -> {
                    for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d > 4.4) continue;
                        for (int h = 1; h <= 4; h++) ex.p.set(fx + dx, a.y + h, fz + dz, Blocks.AIR);
                        ex.p.set(fx + dx, a.y, fz + dz, d > 3.4 ? Blocks.CRYING_OBSIDIAN : ex.th.wallAlt);
                    }
                });
            }
        }
        @Override void enter(List<ServerPlayer> here) { prog = new double[zones.size()]; pack = ex.new Pack(); }
        @Override void tick(List<ServerPlayer> here) {
            int alive = pack.update();
            if (at >= zones.size()) { done = true; return; }
            Vec3 c = zones.get(at);
            int on = 0;
            for (ServerPlayer q : here) if (q.position().multiply(1, 0, 1).distanceToSqr(c.x, 0, c.z) < 16 && Math.abs(q.getY() - a.y - 1) < 3) on++;
            double need = 20 * (22 + tier() * 2);
            prog[at] = Math.max(0, Math.min(1, prog[at] + (on > 0 ? (1 + 0.25 * (on - 1)) / need : -0.6 / need)));
            if (age % 5 == 0) {
                int pts = (int) (prog[at] * 40);
                for (int k = 0; k < 40; k++) { double g = Math.PI * 2 * k / 40; at(new Vec3(c.x + Math.cos(g) * 4, a.y + 1.2, c.z + Math.sin(g) * 4), k < pts ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SOUL_FIRE_FLAME, 1); }
                ex.beam(c, ParticleTypes.END_ROD, 10);
            }
            if (age % Math.max(24, 60 - tier() * 4) == 0 && alive < cap()) {
                pack.add(ex.place(this, r.nextInt(7) == 0 && tier() >= 1 ? ex.elite() : ex.mob(), 0.95));
            }
            if (prog[at] >= 1) {
                at++;
                ex.sound(here, SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
                Effects.burst(ex.l, c.add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 60, 1, 0.4);
                if (at >= zones.size()) { done = true; Special.Pack pk = pack; cleanup.add(() -> { for (UUID id : pk.alive) if (ex.l.getEntity(id) instanceof Mob m) { Effects.burst(ex.l, m.position().add(0, 1, 0), ParticleTypes.POOF, 10, 0.3, 0.02); m.discard(); } }); }
            }
        }
    }

    // ── Lichter: jeder Schlag schaltet auch die Nachbarn ────────────────

    static final class Lights extends Sector {
        private int n;
        private boolean[][] lit;
        private BlockPos[][] pos;
        private final Map<UUID, Long> last = new HashMap<>();
        private Special.Pack pack;
        Lights(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override void plan(Deque<Runnable> jobs) {
            n = tier() < 2 ? 3 : tier() < 6 ? 4 : 5;
            lit = new boolean[n][n];
            pos = new BlockPos[n][n];
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
                pos[x][z] = new BlockPos(a.cx + x * 4 - (n - 1) * 2, a.y + 1, a.cz + z * 4 - (n - 1) * 2);
                lit[x][z] = true;
            }
            // Rueckwaerts gemischt: immer loesbar
            for (int k = 0; k < 4 + n * 2; k++) press(r.nextInt(n), r.nextInt(n));
            boolean all = true;
            for (boolean[] row : lit) for (boolean b : row) all &= b;
            if (all) press(0, 0);
            jobs.add(() -> { for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) { ex.p.set(pos[x][z], ex.th.wallAlt); ex.p.set(pos[x][z].above(), lamp(lit[x][z])); } });
            jobs.add(() -> { for (int k = 0; k < 10; k++) { double g = Math.PI * 2 * k / 10; int x = a.cx + (int) (Math.cos(g) * 18), z = a.cz + (int) (Math.sin(g) * 18); if (a.in(x, z) && Math.abs(x - a.cx) > 4 && Math.abs(z - a.cz) > 4) ex.p.pillar(x, a.y + 1, a.y + 7, z, ex.p::wall); } });
        }
        private Block lamp(boolean on) { return on ? Blocks.SEA_LANTERN : Blocks.CONCRETE.pick(DyeColor.BLACK); }
        private void press(int x, int z) {
            int[][] d = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] q : d) { int nx = x + q[0], nz = z + q[1]; if (nx >= 0 && nz >= 0 && nx < n && nz < n) lit[nx][nz] = !lit[nx][nz]; }
        }
        @Override void enter(List<ServerPlayer> here) { pack = ex.new Pack(); }
        @Override boolean touch(ServerPlayer q, BlockPos b, boolean hit) {
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
                if (!pos[x][z].above().equals(b)) continue;
                Long t = last.get(q.getUUID());
                if (done || !entered || t != null && Tasks.tick - t < 6) return true;
                last.put(q.getUUID(), Tasks.tick);
                press(x, z);
                for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) ex.p.live(pos[i][k].above(), lamp(lit[i][k]).defaultBlockState());
                ex.l.playSound(null, b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1f, lit[x][z] ? 1.4f : 0.8f);
                return true;
            }
            return false;
        }
        @Override void tick(List<ServerPlayer> here) {
            int alive = pack.update();
            if (age % Math.max(300, 620 - tier() * 30) == 200 && alive < cap()) {
                for (int k = 0; k < ex.few(4 + tier() / 2); k++) pack.add(ex.place(this, k == 0 && tier() >= 3 ? ex.elite() : ex.mob(), 0.9));
                ex.sound(here, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
            }
            boolean all = true;
            for (boolean[] row : lit) for (boolean b : row) all &= b;
            if (all) { done = true; ex.sound(here, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f); }
        }
    }

    // ── Finsternis: Feuer entzuenden, etwas schleicht hinter dir ────────

    static final class Dark extends Sector {
        private final List<BlockPos> fires = new ArrayList<>();
        private final List<Boolean> lit = new ArrayList<>();
        private Special.Pack pack;
        Dark(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override String status() { return entered ? ", Feuer " + lit.stream().filter(b -> b).count() + "/" + fires.size() : ""; }
        @Override void plan(Deque<Runnable> jobs) {
            super.plan(jobs);
            int n = Math.min(8, 4 + tier() / 2);
            for (int k = 0; k < n; k++) {
                double ang = Math.PI * 2 * k / n + r.nextDouble() * 0.5, f = 0.35 + r.nextDouble() * 0.3;
                int x = a.cx + (int) (Math.cos(ang) * a.rx * f), z = a.cz + (int) (Math.sin(ang) * a.rz * f);
                fires.add(new BlockPos(x, a.y + 1, z));
                lit.add(false);
            }
            jobs.add(() -> { for (BlockPos b : fires) { for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 0; h <= 3; h++) ex.p.set(b.offset(dx, h, dz), Blocks.AIR); ex.p.set(b.below(), ex.th.wallAlt); ex.p.set(b, Blocks.CHISELED_POLISHED_BLACKSTONE); } });
        }
        @Override void enter(List<ServerPlayer> here) { pack = ex.new Pack(); ex.sound(here, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f); }
        @Override void tick(List<ServerPlayer> here) {
            int alive = pack.update();
            if (age % 40 == 0) for (ServerPlayer q : here) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            boolean all = true;
            for (int k = 0; k < fires.size(); k++) {
                BlockPos b = fires.get(k);
                if (lit.get(k)) { if (age % 10 == 0) at(Vec3.atCenterOf(b.above()), ParticleTypes.SOUL_FIRE_FLAME, 6); continue; }
                all = false;
                for (ServerPlayer q : here) if (q.position().distanceToSqr(Vec3.atBottomCenterOf(b)) < 4.5) {
                    lit.set(k, true);
                    ex.p.live(b.above(), Blocks.SOUL_FIRE.defaultBlockState());
                    ex.p.live(b, Blocks.SOUL_SOIL.defaultBlockState());
                    ex.p.live(b.above(), Blocks.SOUL_FIRE.defaultBlockState());
                    ex.l.playSound(null, b, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1f, 0.8f);
                    for (int m = 0; m < 2 + tier() / 3; m++) pack.add(ex.spawn(ex.mob(), Vec3.atBottomCenterOf(b.offset(r.nextInt(9) - 4, 0, r.nextInt(9) - 4)), 0.9, 1));
                    break;
                }
            }
            if (!here.isEmpty() && age % Math.max(60, 150 - tier() * 9) == 0 && alive < cap() / 2) {
                // Aus dem Ruecken
                ServerPlayer q = here.get(r.nextInt(here.size()));
                Vec3 back = q.position().subtract(q.getLookAngle().multiply(1, 0, 1).normalize().scale(7));
                if (a.in((int) back.x, (int) back.z)) {
                    pack.add(ex.spawn(r.nextInt(5) == 0 ? ex.elite() : ex.mob(), new Vec3(back.x, a.y + 1, back.z), 0.9, 1));
                    ex.l.playSound(null, BlockPos.containing(back), SoundEvents.SCULK_CLICKING, SoundSource.HOSTILE, 1.2f, 0.6f);
                }
            }
            if (all) {
                done = true;
                for (ServerPlayer q : here) q.removeEffect(MobEffects.DARKNESS);
            }
        }
    }

    // ── Flucht: eine Wand aus Leere rollt heran ─────────────────────────

    static final class Escape extends Sector {
        private double wall = -14;
        private boolean run;
        private Special.Pack pack;
        Escape(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override void plan(Deque<Runnable> jobs) {
            jobs.add(() -> {
                for (int f = 8; f < length() - 6; f += 4 + r.nextInt(3)) {
                    int kind = r.nextInt(3), w = width();
                    for (int s = -w; s <= w; s++) {
                        BlockPos b = BlockPos.containing(spot(f, s, 1));
                        if (!a.in(b.getX(), b.getZ())) continue;
                        if (kind == 0) ex.p.set(b, ex.th.wallAlt); // Huerde
                        else if (kind == 1 && s != (f % 3 - 1) * 3 && Math.abs(s - (f % 3 - 1) * 3) > 1) for (int h = 0; h < 3; h++) ex.p.set(b.above(h), ex.p.wall()); // Wand mit Luecke
                        else if (kind == 2 && (s + f) % 3 == 0) ex.p.set(b.below(), Blocks.SOUL_SAND);
                    }
                }
            });
        }
        @Override boolean deep(ServerPlayer q) { return along(q) > 6; }
        @Override void enter(List<ServerPlayer> here) { pack = ex.new Pack(); reset(here); }
        private void reset(List<ServerPlayer> here) { wall = -14; run = true; ex.sound(here, SoundEvents.WARDEN_ROAR, 1.2f, 0.5f); }
        @Override void tick(List<ServerPlayer> here) {
            pack.update();
            wall += 0.115 + tier() * 0.006;
            if (age % 3 == 0) for (double s = -width(); s <= width(); s += 1) for (double h = 1; h < 8; h += 1.5) at(spot(Math.max(0, wall), s, h), h % 3 < 1.5 ? ParticleTypes.SQUID_INK : ParticleTypes.REVERSE_PORTAL, 1);
            if (age % 30 == 0) ex.sound(here, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 1f);
            for (ServerPlayer q : here) {
                if (along(q) < wall && age % 6 == 0) { ex.hurt(q, 3 + ex.rank.power); Special.push(q, new Vec3(inDir.getStepX() * 0.5, 0.2, inDir.getStepZ() * 0.5)); }
                if (along(q) > length() - 4) done = true;
            }
            if (age % 90 == 0 && !here.isEmpty() && pack.alive.size() < 6 + tier()) {
                double f = Math.min(length() - 8, along(here.get(0)) + 12);
                pack.add(ex.spawn(ex.mob(), spot(f, r.nextInt(5) - 2, 1), 0.7, 1));
            }
            if (wall > length() + 4) reset(here);
        }
    }

    // ── Waechter: Zwischenboss mit kreisenden Strahlen ──────────────────

    static class Guardian extends Sector {
        UUID boss;
        private long gone = -1;
        Guardian(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override boolean seals() { return true; }
        @Override void plan(Deque<Runnable> jobs) { ex.scene.dress(jobs, a, (a.rx * a.rz) / 60); }
        String id() { List<String> m = ex.th.minis(); return m.get(r.nextInt(m.size())); }
        double extra() { return ex.th.minis().get(0).equals(ex.th.boss) ? 0.55 : 1; }
        private String chosen;
        @Override void enter(List<ServerPlayer> here) {
            chosen = id();
            ex.title(here, Mobs.SPECS.containsKey(chosen) ? Mobs.SPECS.get(chosen).name : "?", ChatFormatting.DARK_RED, "");
            ex.sound(here, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
            Tasks.later(40, () -> { if (!ex.in.closed) summon(); });
        }
        private void summon() {
            Mob m = ex.spawn(chosen, new Vec3(a.cx + 0.5, a.y + 1, a.cz + 0.5), extra(), 1);
            boss = m == null ? null : m.getUUID();
            if (m != null && !(this instanceof Boss)) m.addTag("fs_midboss");
            Effects.burst(ex.l, new Vec3(a.cx + 0.5, a.y + 2, a.cz + 0.5), ParticleTypes.EXPLOSION_EMITTER, 2, 0.6, 0);
        }
        @Override void tick(List<ServerPlayer> here) {
            if (boss == null) return;
            if (Dungeons.DEAD.remove(boss)) { fallenBoss(here); return; }
            if (ex.l.getEntity(boss) == null) {
                if (gone < 0) gone = Tasks.tick;
                if (Tasks.tick - gone > 100) { gone = -1; summon(); }
                return;
            }
            gone = -1;
            hazard(here);
        }
        void fallenBoss(List<ServerPlayer> here) { done = true; ex.chest(new BlockPos(a.cx, a.y + 1, a.cz), 0); }
        /** Gefahren der Halle waehrend des Kampfs. */
        void hazard(List<ServerPlayer> here) {
            Tracked t = Mobs.get(ex.l.getEntity(boss));
            if (t == null) return;
            Hazard.arena(ex.l, new Vec3(a.cx + 0.5, a.y + 1, a.cz + 0.5), Math.min(a.rx, a.rz) - 1, tier(), ex.rank.power, t.hpFrac(), here, r, age);
        }
    }

    // ── Endboss: Bannkerne, die ihn schuetzen ───────────────────────────

    static final class Boss extends Guardian {
        private final List<Expedition.Core> cores = new ArrayList<>();
        private int stage;
        private Special.Pack pack;
        Boss(Expedition ex, int i, Scene.Area a, Direction in, Direction out) { super(ex, i, a, in, out); }
        @Override String id() { return ex.th.boss; }
        @Override double extra() { return 1.15; }
        @Override String status() { long c = cores.stream().filter(x -> !x.dead).count(); return entered ? ", Endkampf" + (c > 0 ? ", " + c + " Kerne" : "") : ""; }
        @Override void enter(List<ServerPlayer> here) { pack = ex.new Pack(); super.enter(here); }
        @Override boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
            for (Expedition.Core c : cores) if (c.at(pos)) { if (hit) c.hit(q); return true; }
            return false;
        }
        @Override void hazard(List<ServerPlayer> here) {
            Mob m = (Mob) ex.l.getEntity(boss);
            Tracked t = Mobs.get(m);
            if (t == null) return;
            int alive = pack.update();
            long left = cores.stream().filter(c -> !c.dead).count();
            t.mem.put("ward", left > 0);
            if (left > 0) {
                for (Expedition.Core c : cores) if (!c.dead) {
                    if (age % 4 == 0) Effects.line(ex.l, Vec3.atCenterOf(c.pos.above()), m.position().add(0, m.getBbHeight() / 2, 0), ParticleTypes.END_ROD, 1.2);
                    if (age % 8 == 0) Effects.ring(ex.l, Vec3.atBottomCenterOf(c.pos).add(0, 1.2, 0), 1.3, ParticleTypes.SOUL_FIRE_FLAME, 10);
                }
                if (age % Math.max(40, 90 - tier() * 5) == 0 && alive < cap()) pack.add(ex.place(this, r.nextInt(6) == 0 ? ex.elite() : ex.mob(), 0.85));
            }
            int want = t.hpFrac() < 0.25 ? 3 : t.hpFrac() < 0.5 ? 2 : t.hpFrac() < 0.75 ? 1 : 0;
            if (want > stage && left == 0) {
                stage++;
                cores.clear();
                int n = 2 + stage + tier() / 4;
                for (int k = 0; k < n; k++) {
                    double g = Math.PI * 2 * k / n + stage;
                    BlockPos b = new BlockPos(a.cx + (int) (Math.cos(g) * 24), a.y + 1, a.cz + (int) (Math.sin(g) * 24));
                    Expedition.Core c = ex.new Core(b, Blocks.CRYING_OBSIDIAN, 10 + tier() * 2);
                    c.raise();
                    cores.add(c);
                }
                ex.sound(here, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.6f);
                // Druckwelle: alle weg von der Mitte
                for (ServerPlayer q : here) Special.push(q, q.position().subtract(m.position()).normalize().scale(1.8).add(0, 0.6, 0));
            }
            super.hazard(here);
        }
        @Override void fallenBoss(List<ServerPlayer> here) {
            done = true;
            for (UUID id : pack.alive) if (ex.l.getEntity(id) instanceof Mob m) m.discard();
            ex.chest(new BlockPos(a.cx - 4, a.y + 1, a.cz), 0);
            ex.chest(new BlockPos(a.cx + 4, a.y + 1, a.cz), 0);
            if (tier() >= 3) ex.chest(new BlockPos(a.cx, a.y + 1, a.cz + 4), 0);
            ex.in.finish(new BlockPos(a.cx, a.y + 1, a.cz - 6));
        }
    }
}
