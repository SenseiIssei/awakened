package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.system.Weekly;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Endloser Turm: Ebene um Ebene, jede mit einer anderen Aufgabe, immer
 * schwerer. Nach jeder fuenften Ebene entscheidet die Gruppe: weiter hinauf
 * oder mit der Beute gehen. Gebaut wird immer nur die naechste Ebene.
 */
final class Endless extends Special {
    private static final int R = 19, H = 20, PER = 9, PITCH = 58, GRID = 6;

    enum Task {
        KAMPF("Kampf"), ELITE("Elite"), SPRUNG("Sprung"), FALLEN("Fallen"), RAETSEL("Rätsel"), BOSS("Zwischenboss");
        final String t;
        Task(String t) { this.t = t; }
    }

    /** Eine Ebene mit allem, was ihr Bau festlegt. */
    final class Level {
        final int n, cx, cz, y;
        final Task task;
        /** 0 Folge, 1 Lichter, 2 Reihe. */
        final int riddle;
        final Deque<Runnable> q = new ArrayDeque<>();
        final List<BlockPos> path = new ArrayList<>();
        final Set<BlockPos> brittle = new HashSet<>();
        /** Reihe: Hoehe je Platte. */
        final List<Integer> value = new ArrayList<>();
        BlockPos pad;

        Level(int n, Task task) {
            this.n = n;
            this.task = task;
            int k = n - 1, col = (k / PER) % (GRID * GRID);
            cx = o.getX() + 34 + col % GRID * PITCH;
            cz = o.getZ() + 34 + col / GRID * PITCH;
            y = o.getY() - 34 + k % PER * H;
            riddle = r.nextInt(3);
            pad = new BlockPos(cx, y, cz + 9);
        }

        boolean in(int dx, int dz) {
            return n % 3 == 1 ? Math.abs(dx) + Math.abs(dz) <= R * 1.4 && Math.abs(dx) <= R && Math.abs(dz) <= R : dx * dx + dz * dz <= R * R + 4;
        }
        Vec3 mid() { return new Vec3(cx + 0.5, y + 1, cz + 0.5); }
        Vec3 arrive() { return task == Task.SPRUNG ? Special.at(pad.above()) : new Vec3(cx + 0.5, y + 1, cz + 9.5); }
    }

    private int floor = 1, state; // 0 Ankunft, 1 laeuft, 2 Aufstieg, 3 Wahl, 4 Ende
    private Level cur, next;
    private long until;
    private Task last;
    private Pack pack = new Pack();
    private final Pack strays = new Pack();
    private int round, rounds;
    private Duel duel;
    // Sprung, Fallen
    private final Map<BlockPos, Long> broken = new HashMap<>();
    private Gem gem;
    // Raetsel
    private final List<Integer> song = new ArrayList<>();
    private int songAt, plate = -1;
    private boolean show, down;
    private final boolean[] lit = new boolean[9];
    private final Map<UUID, Integer> tile = new HashMap<>();
    private final Set<Integer> hit = new HashSet<>();
    // Aufstieg und Wahl
    private long liftAt = -1, voteAt = -1;
    private String vote = "";
    private final List<Display.TextDisplay> signs = new ArrayList<>();

    Endless(Instance in) {
        super(in);
        cur = make(1);
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private Level make(int n) {
        Task t;
        if (n % 5 == 0) t = Task.BOSS;
        else if (n == 1) t = Task.KAMPF;
        else do {
            int k = r.nextInt(10);
            t = k < 3 ? Task.KAMPF : k < 5 ? Task.ELITE : k < 7 ? Task.SPRUNG : k < 8 ? Task.FALLEN : Task.RAETSEL;
            if (in.kind == Gate.Kind.PARKOUR && r.nextInt(3) == 0) t = Task.SPRUNG;
        } while (t == last);
        last = t;
        Level v = new Level(n, t);
        blueprint(v);
        return v;
    }

    private void blueprint(Level v) {
        Deque<Runnable> q = v.q;
        for (int x = (v.cx - R - 3) >> 4; x <= (v.cx + R + 3) >> 4; x++) for (int z = (v.cz - R - 3) >> 4; z <= (v.cz + R + 3) >> 4; z++) {
            int fx = x, fz = z;
            q.add(() -> l.getChunk(fx, fz));
        }
        // Nach sehr vielen Ebenen wird ein alter Platz wieder benutzt
        if (v.n > PER * GRID * GRID) for (int h = 1; h < H; h++) {
            int hh = h;
            q.add(() -> p.disc(v.cx, v.y + hh, v.cz, R + 1, () -> Blocks.AIR));
        }
        for (int part = 0; part < 2; part++) {
            int pp = part;
            q.add(() -> {
                for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = pp == 0 ? -R - 1 : 0; dz <= (pp == 0 ? -1 : R + 1); dz++) {
                    if (!v.in(dx, dz)) continue;
                    p.set(v.cx + dx, v.y, v.cz + dz, floorAt(v, dx, dz));
                    if (v.n % PER == 1) p.set(v.cx + dx, v.y - 1, v.cz + dz, th.wall);
                }
            });
        }
        for (int h = 0; h <= H; h += 3) {
            int from = h, to = Math.min(H, h + 2);
            q.add(() -> {
                for (int k = from; k <= to; k++) for (int dx = -R - 2; dx <= R + 2; dx++) for (int dz = -R - 2; dz <= R + 2; dz++) {
                    if (v.in(dx, dz)) continue;
                    if (!v.in(dx - 1, dz) && !v.in(dx + 1, dz) && !v.in(dx, dz - 1) && !v.in(dx, dz + 1) && !v.in(dx - 1, dz - 1) && !v.in(dx + 1, dz + 1) && !v.in(dx - 1, dz + 1) && !v.in(dx + 1, dz - 1)) continue;
                    int seg = Math.floorMod((int) Math.floor(Math.atan2(dz, dx) / (Math.PI / 12)), 3);
                    Block b = k == 0 || k == H - 1 ? th.wallAlt : k == 5 && seg == 1 && Math.floorMod(dx + dz, 4) == 0 ? th.light
                            : seg == 0 && k > 6 && k < H - 4 ? Blocks.STAINED_GLASS.pick(DyeColor.byId(Math.floorMod(v.n * 3 + k / 5, 16))) : p.wall();
                    p.set(v.cx + dx, v.y + k, v.cz + dz, b);
                }
            });
        }
        q.add(() -> {
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) if (v.in(dx, dz))
                p.set(v.cx + dx, v.y + H, v.cz + dz, Math.floorMod(dx, 6) == 0 && Math.floorMod(dz, 6) == 0 ? th.light : dx * dx + dz * dz <= 6 ? Blocks.TINTED_GLASS : p.floor());
            for (int dx = -12; dx <= 12; dx += 8) for (int dz = -12; dz <= 12; dz += 8) { p.light(v.cx + dx, v.y + 5, v.cz + dz, 14); p.light(v.cx + dx, v.y + 13, v.cz + dz, 13); }
        });
        switch (v.task) {
            case KAMPF, ELITE -> q.add(() -> {
                int k = 4 + v.n % 4;
                for (int i = 0; i < k; i++) {
                    double a = Math.PI * 2 * i / k + v.n;
                    int x = v.cx + (int) Math.round(Math.cos(a) * 12), z = v.cz + (int) Math.round(Math.sin(a) * 12);
                    if (Math.abs(z - v.pad.getZ()) < 3 && Math.abs(x - v.cx) < 3) continue;
                    int hh = 3 + (i + v.n) % 4;
                    for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) p.pillar(x + dx, v.y + 1, v.y + hh, z + dz, p::wall);
                    p.set(x, v.y + hh + 1, z, th.light);
                }
            });
            case SPRUNG -> q.add(() -> course(v));
            case FALLEN -> q.add(() -> {
                p.pillar(v.cx, v.y + 1, v.y + 4, v.cz, () -> th.wallAlt);
                p.set(v.cx, v.y + 5, v.cz, Blocks.REDSTONE_BLOCK);
            });
            case RAETSEL -> q.add(() -> riddle(v));
            case BOSS -> q.add(() -> {
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8 + 0.4;
                    int x = v.cx + (int) Math.round(Math.cos(a) * 15.5), z = v.cz + (int) Math.round(Math.sin(a) * 15.5);
                    p.pillar(x, v.y + 1, v.y + 9, z, () -> r.nextFloat() < 0.15f ? th.light : th.wallAlt);
                }
            });
        }
    }

    private Block floorAt(Level v, int dx, int dz) {
        if (v.task == Task.SPRUNG) return Math.floorMod(dx * 3 + dz * 5, 7) == 0 ? th.wallAlt : Blocks.MAGMA_BLOCK;
        double d = Math.sqrt(dx * dx + dz * dz);
        boolean mark = switch (v.n % 4) {
            case 0 -> Math.abs(d % 6 - 3) < 0.6;
            case 1 -> dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz);
            case 2 -> Math.floorMod(dx, 6) == 0 || Math.floorMod(dz, 6) == 0;
            default -> Math.abs(d - 10) < 0.7 || Math.abs(dx) + Math.abs(dz) == 14;
        };
        if (d <= 2.5) return d < 0.5 ? th.light : th.floorAlt;
        return mark ? th.wallAlt : p.floor();
    }

    private static double gap(BlockPos a, BlockPos b) {
        int gx = Math.max(0, Math.abs(a.getX() - b.getX()) - 1), gz = Math.max(0, Math.abs(a.getZ() - b.getZ()) - 1);
        return Math.sqrt(gx * gx + gz * gz);
    }

    /** Sprungspirale an der Wand entlang, oben eine goldene Platte. */
    private void course(Level v) {
        v.pad = new BlockPos(v.cx + 13, v.y + 1, v.cz);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) p.set(v.pad.offset(dx, 0, dz), th.floorAlt);
        p.set(v.pad, th.light);
        int steps = 14 + tier() + Math.min(8, v.n / 3), yy = v.y + 1;
        double a = 0.16;
        BlockPos from = v.pad.offset(0, 0, 2);
        for (int i = 1; i <= steps; i++) {
            boolean up = i % 2 == 1 && yy < v.y + 14;
            int ny = yy + (up ? 1 : 0);
            double lim = up ? 2.4 : tier() >= 5 ? 3.4 : 3.0, rad = 12 + r.nextDouble() * 3.4, step = up ? 0.26 : 0.31;
            BlockPos nx = null;
            for (int t = 0; t < 40 && nx == null; t++) {
                BlockPos c = new BlockPos(v.cx + (int) Math.round(Math.cos(a + step) * rad), ny, v.cz + (int) Math.round(Math.sin(a + step) * rad));
                double g = gap(from, c);
                if (g >= 1 && g <= lim) nx = c;
                else if (g < 1) step += 0.02;
                else { step -= 0.015; rad += (13.5 - rad) * 0.2; }
            }
            if (nx == null) nx = new BlockPos(v.cx + (int) Math.round(Math.cos(a + 0.16) * 13), ny, v.cz + (int) Math.round(Math.sin(a + 0.16) * 13));
            a = Math.atan2(nx.getZ() - v.cz, nx.getX() - v.cx);
            boolean rest = i % 7 == 0, weak = !rest && i < steps && r.nextInt(12) < 2 + Math.min(5, tier() / 2 + v.n / 8);
            p.set(nx, i == steps ? Blocks.GOLD_BLOCK : weak ? Blocks.AMETHYST_BLOCK : rest ? th.light : th.wallAlt);
            if (weak) v.brittle.add(nx);
            if (i % 4 == 0) p.light(nx.getX(), nx.getY() + 3, nx.getZ(), 13);
            v.path.add(nx);
            from = nx;
            yy = ny;
        }
    }

    private static final DyeColor[] COL = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.LIME, DyeColor.PURPLE};
    private static final int[] RGB = {0xff3030, 0x3050ff, 0xffe030, 0x50ff50, 0xb050ff};

    private void riddle(Level v) {
        switch (v.riddle) {
            case 0 -> { for (int k = 0; k < 5; k++) block(spot(v, k, 5, 9), 1, Blocks.CONCRETE.pick(COL[k])); }
            case 1 -> {
                do { java.util.Arrays.fill(lit, true); for (int i = 0; i < 5 + tier() / 2; i++) toggle(r.nextInt(9)); } while (solved());
                for (int k = 0; k < 9; k++) paint(v, k, lit[k]);
            }
            default -> {
                v.value.clear();
                for (int k = 1; k <= 6; k++) v.value.add(k);
                Collections.shuffle(v.value, new java.util.Random(r.nextLong()));
                for (int k = 0; k < 6; k++) {
                    block(spot(v, k, 6, 9), 1, Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY));
                    BlockPos b = spot(v, k, 6, 14);
                    for (int h = 1; h <= v.value.get(k); h++) p.set(b.above(h), th.light);
                }
            }
        }
    }

    private BlockPos spot(Level v, int k, int of, double rad) {
        // Sechs Platten leicht verdreht, damit keine auf dem Ankunftsplatz liegt
        double a = Math.PI * 2 * k / of - Math.PI / 2 + (of == 6 ? Math.PI / 6 : 0);
        return new BlockPos(v.cx + (int) Math.round(Math.cos(a) * rad), v.y, v.cz + (int) Math.round(Math.sin(a) * rad));
    }
    private BlockPos tileAt(Level v, int k) { return new BlockPos(v.cx + (k % 3 - 1) * 7, v.y, v.cz + (k / 3 - 1) * 7); }
    private void block(BlockPos c, int rad, Block b) { for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) p.set(c.offset(dx, 0, dz), b); }
    private void paint(Level v, int k, boolean on) { block(tileAt(v, k), 1, on ? Blocks.VERDANT_FROGLIGHT : Blocks.CONCRETE.pick(DyeColor.BLACK)); }
    private void toggle(int k) {
        int x = k % 3, z = k / 3;
        int[][] d = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] q : d) { int a = x + q[0], b = z + q[1]; if (a >= 0 && b >= 0 && a < 3 && b < 3) lit[b * 3 + a] ^= true; }
    }
    private boolean solved() { for (boolean b : lit) if (!b) return false; return true; }

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.addAll(cur.q);
        cur.q.clear();
    }

    @Override void close() { Duel.sweep(this); }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override Vec3 start() { return cur.arrive(); }
    @Override float startYaw() { return cur.task == Task.SPRUNG ? 0f : 180f; }
    @Override int minutes() { return 16 + tier() * 2; }
    @Override int span() { return 34 * 2 + PITCH * GRID; }
    @Override boolean fallen(ServerPlayer q) { return !q.isSpectator() && q.getY() < cur.y - 5; }
    @Override Vec3 back(ServerPlayer q) { return cur.arrive(); }
    @Override boolean deadlyFall() { return false; }
    @Override boolean earned(BlockPos chest) { return false; }
    @Override
    Vec3 stray(Entity e) {
        return !cur.in(e.getBlockX() - cur.cx, e.getBlockZ() - cur.cz) && !cur.in((e.getBlockX() - cur.cx) * 19 / 20, (e.getBlockZ() - cur.cz) * 19 / 20) || e.getY() > cur.y + H - 1 || e.getY() < cur.y - 1
                ? cur.mid().add(r.nextInt(9) - 4, 0, r.nextInt(9) - 4) : null;
    }

    @Override String info() { return "Ebene " + floor + ", " + cur.task.t; }
    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add("Ebene " + floor);
        if (state == 1) out.add(cur.task == Task.KAMPF ? "Welle " + round + "/" + rounds + ", " + pack.alive.size() + " Gegner" : cur.task == Task.FALLEN ? "Splitter " + round + "/" + rounds : cur.task.t);
        else out.add(state == 3 ? "Weiter oder Beute?" : state == 2 ? "Das Licht trägt hinauf" : cur.task.t);
        out.add("Rekord: " + Store.get(q).bestTimes.getOrDefault("ENDLOS:EBENE", 0));
        return out;
    }

    /** Staerke der Gegner auf dieser Ebene. */
    private double force() { return 0.72 * Math.pow(1.055, floor - 1); }

    @Override
    void tick(List<ServerPlayer> inside) {
        // Naechste Ebene nebenbei bauen
        if (next == null && state >= 1 && state < 4) next = make(floor + 1);
        if (next != null && !next.q.isEmpty()) next.q.poll().run();
        strays.update();
        mend();
        switch (state) {
            case 0 -> {
                if (until == 0) {
                    until = Tasks.tick + 45;
                    title(inside, "EBENE " + floor, cur.task == Task.BOSS ? ChatFormatting.DARK_RED : ChatFormatting.AQUA, cur.task.t);
                    sound(inside, SoundEvents.BELL_BLOCK, 1f, 0.7f + floor % 5 * 0.1f);
                }
                if (Tasks.tick >= until) { state = 1; begin(inside); }
            }
            case 1 -> play(inside);
            case 2 -> lift(inside);
            case 3 -> choose(inside);
            default -> {}
        }
    }

    private void begin(List<ServerPlayer> inside) {
        round = 0;
        pack = new Pack();
        switch (cur.task) {
            case KAMPF -> { rounds = Math.min(6, 2 + tier() / 3 + floor / 12); wave(); }
            case ELITE -> {
                int n = Math.min(12, 2 + tier() / 4 + floor / 8 + (players() - 1));
                for (int i = 0; i < n; i++) pack.add(spawn(elite(), around(), force() * 1.15, 1.1));
                for (int i = 0; i < 2 + tier() / 3; i++) pack.add(spawn(mob(), around(), force(), 1));
            }
            case FALLEN -> { rounds = Math.min(16, 5 + tier() / 2 + floor / 6); gem = null; }
            case RAETSEL -> {
                songAt = 0;
                plate = -1;
                hit.clear();
                tile.clear();
                down = r.nextBoolean();
                show = true;
                until = Tasks.tick + 30;
                song.clear();
                if (cur.riddle == 0) for (int i = 0; i < Math.min(9, 4 + tier() / 3 + floor / 10); i++) song.add(r.nextInt(5));
                if (cur.riddle == 2) {
                    p.live(new BlockPos(cur.cx, cur.y, cur.cz), (down ? Blocks.REDSTONE_BLOCK : Blocks.EMERALD_BLOCK).defaultBlockState());
                    bar(inside, Msg.t(down ? "▼" : "▲", down ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD));
                }
            }
            case BOSS -> {
                boolean big = floor % 10 == 0;
                String id = big ? th.boss : th.minis().get(r.nextInt(th.minis().size()));
                double f = big ? 0.95 : id.equals(th.boss) ? 0.5 : 0.65;
                duel = new Duel(this, id, force() * f, big ? 1.15 : 1, cur.mid(), R, H - 2);
                sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.8f);
                duel.spawn();
                for (int i = 0; i < 2 + tier() / 3; i++) pack.add(spawn(mob(), around(), force() * 0.8, 1));
            }
            default -> {}
        }
    }

    /** Freie Stelle auf der Ebene. */
    private Vec3 around() {
        for (int t = 0; t < 20; t++) {
            double a = r.nextDouble() * Math.PI * 2, d = 5 + r.nextDouble() * 10;
            BlockPos b = new BlockPos(cur.cx + (int) Math.round(Math.cos(a) * d), cur.y + 1, cur.cz + (int) Math.round(Math.sin(a) * d));
            if (l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()) return Special.at(b);
        }
        return cur.mid();
    }

    private void wave() {
        round++;
        int n = Math.min(32, few(6 + tier() + floor / 2 + (players() - 1) * 3));
        for (int i = 0; i < n; i++) pack.add(spawn(mob(), around(), force(), 1));
        if (round == rounds || floor > 8) for (int i = 0; i <= Math.min(4, floor / 10); i++) pack.add(spawn(elite(), around(), force(), 1));
    }

    private void play(List<ServerPlayer> inside) {
        switch (cur.task) {
            case KAMPF -> {
                if (!pack.done()) return;
                if (round < rounds) { wave(); bar(inside, Msg.t("Welle " + round + "/" + rounds, ChatFormatting.RED, ChatFormatting.BOLD)); return; }
                solved(inside);
            }
            case ELITE -> { if (pack.done()) solved(inside); }
            case SPRUNG -> jump(inside);
            case FALLEN -> traps(inside);
            case RAETSEL -> { switch (cur.riddle) { case 0 -> melody(inside); case 1 -> lamps(inside); default -> row(inside); } }
            case BOSS -> {
                pack.update();
                if (duel.tick() && pack.done()) { solved(inside); return; }
                if (duel.dead) return;
                Mob m = duel.mob();
                if (m != null) Hazard.arena(l, cur.mid(), R - 2, Math.min(8, tier() + floor / 10), rank.power * (0.8 + floor * 0.01), duel.frac(), inside, r, age);
            }
        }
    }

    // ── Aufgaben ────────────────────────────────────────────────────────

    private void jump(List<ServerPlayer> inside) {
        BlockPos goal = cur.path.get(cur.path.size() - 1);
        for (ServerPlayer q : inside) {
            if (q.isSpectator()) continue;
            if (q.getY() < cur.y + 1.6) {
                q.hurtServer(l, l.damageSources().magic(), q.getMaxHealth() * 0.08f);
                Vec3 b = cur.arrive();
                q.teleportTo(l, b.x, b.y, b.z, Set.of(), q.getYRot(), q.getXRot(), true);
                q.setDeltaMovement(Vec3.ZERO);
                q.fallDistance = 0;
                q.clearFire();
                Msg.privateSound(q, SoundEvents.LAVA_EXTINGUISH, 0.7f, 1f);
                continue;
            }
            BlockPos u = q.blockPosition().below();
            if (cur.brittle.contains(u) && !broken.containsKey(u)) {
                broken.put(u, Tasks.tick + 90);
                Effects.burst(l, Vec3.atCenterOf(u), ParticleTypes.CRIT, 10, 0.3, 0.05);
                l.playSound(null, u, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 0.6f);
                Tasks.later(Math.max(9, 16 - tier()), () -> { if (!in.closed) p.live(u, Blocks.AIR.defaultBlockState()); });
            }
            if (u.equals(goal)) { solved(inside); return; }
        }
        if (age % 10 == 0) Effects.ring(l, Special.at(goal).add(0, 1.2, 0), 1, ParticleTypes.END_ROD, 8);
    }

    private void mend() {
        broken.entrySet().removeIf(e -> {
            if (Tasks.tick < e.getValue()) return false;
            p.live(e.getKey(), Blocks.AMETHYST_BLOCK.defaultBlockState());
            return true;
        });
    }

    /** Kreisende Strahlen, dazwischen Splitter einsammeln. */
    private void traps(List<ServerPlayer> inside) {
        double dmg = (2 + rank.power) * Math.min(2.5, 1 + floor * 0.03);
        Hazard.beams(l, cur.mid(), 2, R - 1, Math.min(5, 2 + floor / 12), 0.014 + tier() * 0.0012, dmg, inside);
        if (age % Math.max(30, 80 - tier() * 4 - floor) == 0 && !inside.isEmpty()) Hazard.strike(l, inside.get(r.nextInt(inside.size())), r, 2.4, dmg, 24);
        if (floor > 7 && age % 160 == 0) Hazard.ring(l, cur.mid(), R - 2, dmg);
        if (gem == null) {
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 10;
            gem = new Gem(new Vec3(cur.cx + 0.5 + Math.cos(a) * d, cur.y + 2, cur.cz + 0.5 + Math.sin(a) * d), Items.AMETHYST_SHARD, 0xff60ff);
        }
        gem.tick();
        if (age % 8 == 0) l.sendParticles(ParticleTypes.END_ROD, gem.pos.x, gem.pos.y, gem.pos.z, 2, 0.2, 0.5, 0.2, 0.01);
        for (ServerPlayer q : inside) if (gem.near(q)) {
            gem.take();
            gem = null;
            round++;
            sound(inside, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 0.8f + 0.05f * round);
            if (round >= rounds) solved(inside);
            return;
        }
    }

    private void wrong(List<ServerPlayer> inside) {
        bar(inside, Msg.t("✘", ChatFormatting.RED));
        sound(inside, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.5f);
        for (ServerPlayer q : inside) q.hurtServer(l, l.damageSources().magic(), q.getMaxHealth() * 0.1f);
        if (strays.alive.size() < 10 + tier()) for (int i = 0; i < 2; i++) strays.add(spawn(mob(), around(), force() * 0.8, 1));
    }

    private boolean on(ServerPlayer q, BlockPos c) {
        return Math.abs(q.getX() - c.getX() - 0.5) < 1.5 && Math.abs(q.getZ() - c.getZ() - 0.5) < 1.5 && q.getY() < cur.y + 2.6;
    }

    private void tone(int k) {
        BlockPos c = spot(cur, k, 5, 9);
        l.playSound(null, c, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 3f, new float[]{0.6f, 0.8f, 1f, 1.25f, 1.5f}[k]);
        beam(Special.at(c.above()), Effects.dust(RGB[k], 2f), 8);
    }

    private void melody(List<ServerPlayer> inside) {
        if (show) {
            long t = Tasks.tick - until;
            int gap = Math.max(10, 20 - tier());
            if (t < 0 || t % gap != 0) return;
            int i = (int) (t / gap);
            if (i < song.size()) tone(song.get(i));
            else { show = false; songAt = 0; plate = -1; sound(inside, SoundEvents.UI_TOAST_IN, 0.8f, 0.8f); }
            return;
        }
        int at = -1;
        for (ServerPlayer q : inside) for (int k = 0; k < 5; k++) if (on(q, spot(cur, k, 5, 9))) at = k;
        if (at == plate) return;
        plate = at;
        if (at < 0) return;
        tone(at);
        if (song.get(songAt) == at) {
            if (++songAt >= song.size()) solved(inside);
            return;
        }
        wrong(inside);
        show = true;
        until = Tasks.tick + 40;
    }

    private void lamps(List<ServerPlayer> inside) {
        for (ServerPlayer q : inside) {
            int at = -1;
            for (int k = 0; k < 9; k++) if (on(q, tileAt(cur, k))) at = k;
            Integer was = tile.put(q.getUUID(), at);
            if (at < 0 || was != null && was == at) continue;
            toggle(at);
            for (int k = 0; k < 9; k++) paint(cur, k, lit[k]);
            l.playSound(null, tileAt(cur, at), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1f, 1f);
            if (solved()) { solved(inside); return; }
        }
    }

    private void row(List<ServerPlayer> inside) {
        int at = -1;
        for (ServerPlayer q : inside) for (int k = 0; k < 6; k++) if (on(q, spot(cur, k, 6, 9))) at = k;
        if (at == plate) return;
        plate = at;
        if (at < 0 || hit.contains(at)) return;
        int want = down ? 6 - hit.size() : hit.size() + 1;
        if (cur.value.get(at) == want) {
            hit.add(at);
            block(spot(cur, at, 6, 9), 1, Blocks.VERDANT_FROGLIGHT);
            l.playSound(null, spot(cur, at, 6, 9), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 2f, 0.6f + 0.15f * hit.size());
            if (hit.size() == 6) solved(inside);
            return;
        }
        for (int k : hit) block(spot(cur, k, 6, 9), 1, Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY));
        hit.clear();
        wrong(inside);
    }

    // ── Geschafft, Wahl, Aufstieg ───────────────────────────────────────

    @Override
    String adminSolve(ServerPlayer target, List<ServerPlayer> inside) {
        if (state != 1 || cur.task != Task.RAETSEL) return null;
        solved(inside);
        return "Rätsel auf Ebene " + floor + " gelöst";
    }

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        if (state == 0) { state = 1; begin(inside); }
        if (state != 1) return null;
        AdminGate.kill(l, pack.alive);
        AdminGate.kill(l, strays.alive);
        if (duel != null && duel.mob() != null) duel.mob().kill(l);
        solved(inside);
        return "Ebene " + floor + " übersprungen";
    }

    private void solved(List<ServerPlayer> inside) {
        xp(inside, 10 + floor, "Ebene");
        sound(inside, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.4f);
        for (ServerPlayer q : inside) {
            q.heal(q.getMaxHealth() * 0.2f);
            PlayerData d = Store.get(q);
            int old = d.bestTimes.getOrDefault("ENDLOS:EBENE", 0);
            d.bestTimes.merge("ENDLOS:EBENE", floor, Math::max);
            d.bestTimes.merge("ENDLOS:EBENE:" + Weekly.week(), floor, Math::max);
            if (floor > old && old > 0) Msg.actionbar(q, Msg.t("Neuer Rekord: Ebene " + floor, ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        for (UUID id : strays.alive) if (l.getEntity(id) instanceof Mob m) m.discard();
        strays.alive.clear();
        if (gem != null) { gem.take(); gem = null; }
        if (cur.task == Task.SPRUNG) {
            // Die Glut erlischt, unten ist es jetzt sicher
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) if (cur.in(dx, dz)) p.set(cur.cx + dx, cur.y, cur.cz + dz, p.floor());
            p.set(cur.cx, cur.y, cur.cz, th.light);
        }
        if (cur.task == Task.FALLEN) for (int h = 1; h <= 5; h++) p.live(new BlockPos(cur.cx, cur.y + h, cur.cz), Blocks.AIR.defaultBlockState());
        liftAt = voteAt = -1;
        if (floor % 5 == 0) {
            state = 3;
            block(new BlockPos(cur.cx - 9, cur.y, cur.cz), 3, Blocks.VERDANT_FROGLIGHT);
            block(new BlockPos(cur.cx + 9, cur.y, cur.cz), 3, Blocks.GOLD_BLOCK);
            sign(new Vec3(cur.cx - 8.5, cur.y + 3.6, cur.cz + 0.5), Msg.t("WEITER", ChatFormatting.GREEN, ChatFormatting.BOLD));
            sign(new Vec3(cur.cx + 9.5, cur.y + 3.6, cur.cz + 0.5), Msg.t("BEUTE", ChatFormatting.GOLD, ChatFormatting.BOLD));
            title(inside, "EBENE " + floor + " BEZWUNGEN", ChatFormatting.GOLD, "");
        } else state = 2;
    }

    private void sign(Vec3 v, Component c) {
        Display.TextDisplay t = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (t == null) return;
        t.setText(c);
        t.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        t.setBackgroundColor(0x50000000);
        t.setBrightnessOverride(new Brightness(15, 15));
        t.setPos(v.x, v.y, v.z);
        t.addTag("fs_deko");
        l.addFreshEntity(t);
        signs.add(t);
    }

    /** Jeder stellt sich auf eine der beiden Flaechen, die Mehrheit gilt; bei Gleichstand gewinnt die sichere Beute. */
    private void choose(List<ServerPlayer> inside) {
        if (age % 10 == 0) { Effects.ring(l, new Vec3(cur.cx - 8.5, cur.y + 1, cur.cz + 0.5), 3, ParticleTypes.HAPPY_VILLAGER, 20); Effects.ring(l, new Vec3(cur.cx + 9.5, cur.y + 1, cur.cz + 0.5), 3, ParticleTypes.WAX_ON, 20); }
        int up = 0, take = 0, open = 0;
        for (ServerPlayer q : inside) {
            if (q.isSpectator()) continue;
            double dx = q.getX() - cur.cx - 0.5, dz = Math.abs(q.getZ() - cur.cz - 0.5);
            if (dz < 3.6 && Math.abs(dx + 9) < 3.6) up++;
            else if (dz < 3.6 && Math.abs(dx - 9) < 3.6) take++;
            else open++;
        }
        // Wer sich gar nicht entscheidet, haelt die anderen nur kurz auf.
        String now = up + take == 0 ? "" : up > take ? "W" : "B";
        if (!now.equals(vote)) { vote = now; voteAt = Tasks.tick + (open > 0 ? 400 : 50); }
        if (now.isEmpty()) return;
        if (open == 0) voteAt = Math.min(voteAt, Tasks.tick + 50);
        long left = voteAt - Tasks.tick;
        if (left > 0) {
            if (left % 10 == 0) sound(inside, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8f, now.equals("W") ? 1.4f : 0.8f);
            return;
        }
        for (Display.TextDisplay t : signs) t.discard();
        signs.clear();
        vote = "";
        if (now.equals("W")) { state = 2; return; }
        state = 4;
        int n = Math.min(12, 1 + floor / 5 + floor / 10 + tier() / 4);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            chest(new BlockPos(cur.cx + (int) Math.round(Math.cos(a) * 5), cur.y + 1, cur.cz + (int) Math.round(Math.sin(a) * 5)), 0);
        }
        title(inside, "EBENE " + floor, ChatFormatting.GOLD, "");
        in.finish(new BlockPos(cur.cx, cur.y + 1, cur.cz - 11));
    }

    /** Lichtsaeule in der Mitte: wer hineintritt, steigt auf, kurz darauf folgt die ganze Gruppe. */
    private void lift(List<ServerPlayer> inside) {
        if (next == null || !next.q.isEmpty()) return;
        Vec3 c = cur.mid();
        if (age % 4 == 0) beam(c, ParticleTypes.END_ROD, H - 2);
        int up = 0;
        for (ServerPlayer q : inside) {
            double dx = q.getX() - c.x, dz = q.getZ() - c.z;
            if (dx * dx + dz * dz > 5) continue;
            up++;
            if (q.getY() < cur.y + H - 5) push(q, new Vec3(-dx * 0.2, 0.75, -dz * 0.2));
            q.fallDistance = 0;
        }
        if (up > 0 && liftAt < 0) {
            liftAt = Tasks.tick + (up == inside.size() ? 24 : 120);
            sound(inside, SoundEvents.BEACON_ACTIVATE, 1f, 1.3f);
        }
        if (liftAt >= 0 && up == inside.size()) liftAt = Math.min(liftAt, Tasks.tick + 24);
        if (liftAt < 0 || Tasks.tick < liftAt) return;
        floor++;
        cur = next;
        next = null;
        Vec3 a = cur.arrive();
        for (ServerPlayer q : inside) {
            q.teleportTo(l, a.x, a.y, a.z, Set.of(), startYaw(), 0f, true);
            q.setDeltaMovement(Vec3.ZERO);
            q.fallDistance = 0;
            Msg.privateSound(q, SoundEvents.PORTAL_TRAVEL, 0.25f, 1.6f);
        }
        Effects.ring(l, a, 3, ParticleTypes.END_ROD, 30);
        duel = null;
        state = 0;
        until = 0;
    }
}
