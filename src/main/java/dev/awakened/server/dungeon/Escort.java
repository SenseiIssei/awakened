package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Geleitzug: ein Wagen faehrt durch eine lange, gewundene Schlucht. Er rollt
 * nur, wenn jemand bei ihm ist, haelt an Sperren und Gabelungen, wird
 * ueberfallen, braucht Brennstoff und Ersatzteile vom Wegesrand. Am Ziel
 * wartet der Boss.
 */
final class Escort extends Special implements Werkzeug.Touch {
    private static final int W = 108, ROW = 54;
    private static final double STEP = 0.5;

    enum Kind { UEBERFALL, WACHE, KURBEL, TRAEGER, VORRAT }

    final class Event {
        final Kind kind;
        final int at;
        boolean started, done;
        final List<BlockPos> bars = new ArrayList<>();
        final List<BlockPos> cranks = new ArrayList<>();
        int turned;
        final List<Gem> parts = new ArrayList<>();
        Werkzeug.Troop guard;
        boolean mini;
        Event(Kind kind, int at) { this.kind = kind; this.at = at; }
        boolean stops() { return kind == Kind.WACHE || kind == Kind.KURBEL || kind == Kind.TRAEGER; }
    }

    /** Stueck der Strecke; bei einer Gabelung mit zweitem Weg. */
    final class Piece {
        final List<Vec3> a, b;
        final int row;
        final List<Event> events = new ArrayList<>(), eventsB = new ArrayList<>();
        /** Wegweiser einer Gabelung. */
        BlockPos signA, signB;
        Piece(List<Vec3> a, List<Vec3> b, int row) { this.a = a; this.b = b; this.row = row; }
    }

    /** Vorrat am Wegesrand. */
    record Supply(Gem gem, boolean fuel) {}

    private final int x0, z0, rows, gx0, gz0, gw, gh;
    final List<Piece> pieces = new ArrayList<>();
    /** Je Feld: Abstand zum Rand der Strecke (unter 0 = begehbar) und Bodenhoehe. */
    private final float[] edge;
    private final short[] ground;
    private final boolean[] road;
    final List<Deque<Runnable>> queues = new ArrayList<>();
    final Werkzeug.Troop foes = new Werkzeug.Troop(this);
    private final Werkzeug.Model cart = new Werkzeug.Model();
    final List<Supply> supplies = new ArrayList<>();
    private final Map<UUID, List<Boolean>> carried = new HashMap<>();
    private final Map<UUID, Long> click = new HashMap<>();
    int cur;
    boolean onB;
    double s;
    double hp, hpMax, fuel = 100;
    boolean begun, over, forkWait, bossPhase;
    Event stop;
    Vec3 pos;
    private float yaw;
    private Werkzeug.Boss boss;
    private ServerBossEvent barEv;
    private Vec3 plaza;
    private long hitAt;

    Escort(Instance in) {
        super(in);
        Werkzeug.init();
        x0 = o.getX() + 46;
        z0 = o.getZ() + 32;
        rows = 2 + tier() / 2;
        gx0 = o.getX() - 4;
        gz0 = o.getZ();
        gw = W + 100;
        gh = rows * ROW + 24;
        edge = new float[gw * gh];
        java.util.Arrays.fill(edge, 99);
        ground = new short[gw * gh];
        road = new boolean[gw * gh];
        route();
        pos = pieces.get(0).a.get(0);
        plaza = pieces.get(pieces.size() - 1).a.get(pieces.get(pieces.size() - 1).a.size() - 1);
        yaw = heading();
        cart.box(Blocks.SPRUCE_PLANKS, 0, 0.75, 0, 2.6, 0.35, 4.4);
        for (int k = 0; k < 4; k++) cart.wheel(Blocks.DARK_OAK_LOG, k < 2 ? -1.45 : 1.45, 0.65, k % 2 == 0 ? -1.4 : 1.4, 1.3);
        cart.box(Blocks.SPRUCE_LOG, -1.2, 1.1, 0, 0.2, 0.7, 4.4).box(Blocks.SPRUCE_LOG, 1.2, 1.1, 0, 0.2, 0.7, 4.4).box(Blocks.SPRUCE_LOG, 0, 1.1, -2.1, 2.6, 0.7, 0.2);
        cart.box(Blocks.BARREL, -0.5, 1.1, -1.2, 1, 1, 1).box(Blocks.BARREL, 0.55, 1.1, -1, 0.9, 0.9, 0.9).box(th.light, 0, 1.1, 0.6, 1.3, 1.3, 1.3).box(th.wallAlt, 0, 1.1, 1.8, 2.2, 0.8, 0.4);
        cart.box(Blocks.DARK_OAK_FENCE, -1.1, 1.8, 1.9, 0.6, 1.6, 0.6).box(th.light, -1.1, 3.3, 1.9, 0.5, 0.5, 0.5).box(Blocks.STRIPPED_DARK_OAK_LOG, 0, 0.8, 3.2, 0.25, 0.25, 2.4);
    }

    // ── Strecke ─────────────────────────────────────────────────────────

    private static double hill(double x, double z) { return 3.4 * Math.sin(x / 26.0) + 2.6 * Math.cos(z / 31.0); }

    /** Sanft gewellt, am Ziel eben. */
    private double height(double x, double z) {
        double px = x0 + (rows % 2 == 1 ? W + 22 : -22), pz = z0 + (rows - 1) * ROW, flat = hill(px, pz);
        double f = Math.max(0, Math.min(1, (Math.hypot(x - px, z - pz) - 23) / 20));
        return o.getY() + Math.round(flat + (hill(x, z) - flat) * f);
    }

    private Vec3 pt(double x, double z) { return new Vec3(x + 0.5, height(x, z) + 1, z + 0.5); }

    /** Gleichmaessige Abstaende, damit der Wagen ueberall gleich schnell faehrt. */
    private List<Vec3> even(List<Vec3> in) {
        List<Vec3> out = new ArrayList<>();
        out.add(in.get(0));
        double left = STEP;
        for (int i = 1; i < in.size(); i++) {
            Vec3 a = in.get(i - 1), b = in.get(i);
            double len = Math.hypot(b.x - a.x, b.z - a.z), at = 0;
            while (len - at >= left) {
                at += left;
                double f = at / len;
                out.add(new Vec3(a.x + (b.x - a.x) * f, f < 0.5 ? a.y : b.y, a.z + (b.z - a.z) * f));
                left = STEP;
            }
            left -= len - at;
        }
        out.add(in.get(in.size() - 1));
        return out;
    }

    private void route() {
        for (int row = 0; row < rows; row++) {
            boolean right = row % 2 == 0, fork = row % 2 == 1;
            double phase = r.nextDouble() * 6.28, waves = 1.5 + r.nextDouble();
            List<Vec3> lead = new ArrayList<>(), a = new ArrayList<>(), b = new ArrayList<>(), tail = new ArrayList<>();
            for (int t = 0; t <= W; t++) {
                double x = x0 + (right ? t : W - t), z = z0 + row * ROW, f = t / (double) W;
                if (!fork) { lead.add(pt(x, z + 8 * Math.sin(f * Math.PI * 2 * waves + phase) * Math.sin(f * Math.PI))); continue; }
                int f0 = 22, f1 = W - 26;
                if (t <= f0) lead.add(pt(x, z));
                if (t >= f0 && t <= f1) {
                    double u = (t - f0) / (double) (f1 - f0), off = 15.5 * Math.pow(Math.sin(u * Math.PI), 1.3);
                    a.add(pt(x, z - off));
                    b.add(pt(x, z + off * (1 - 0.25 * Math.sin(u * Math.PI * 3) * Math.sin(u * Math.PI))));
                }
                if (t >= f1) tail.add(pt(x, z));
            }
            if (fork) {
                pieces.add(new Piece(even(lead), null, row));
                pieces.add(new Piece(even(a), even(b), row));
            }
            List<Vec3> rest = fork ? tail : lead;
            if (row < rows - 1) {
                // Kehre in die naechste Reihe
                double ex = x0 + (right ? W : 0), ez = z0 + row * ROW + ROW / 2.0;
                for (int k = 1; k <= 40; k++) {
                    double an = -Math.PI / 2 + Math.PI * k / 40, rad = ROW / 2.0;
                    rest.add(pt(ex + (right ? 1 : -1) * Math.cos(an) * rad, ez + Math.sin(an) * rad));
                }
            } else for (int k = 1; k <= 22; k++) rest.add(pt(x0 + (right ? W + k : -k), z0 + row * ROW));
            pieces.add(new Piece(even(rest), null, row));
        }
        // Ereignisse
        int last = pieces.size() - 1;
        int blocks = 0;
        List<Event> stops = new ArrayList<>();
        for (int i = 0; i <= last; i++) {
            Piece pc = pieces.get(i);
            int n = pc.a.size();
            if (pc.b != null) {
                // Gefaehrlicher Weg mit Beute, langer Weg ohne Ueberfall
                pc.events.add(new Event(Kind.UEBERFALL, n / 4));
                pc.events.add(new Event(Kind.UEBERFALL, n * 3 / 5));
                if (pc.b.size() > 80) pc.eventsB.add(new Event(Kind.UEBERFALL, pc.b.size() / 2));
                continue;
            }
            int end = i == last ? n - 70 : n - 12;
            int first = i == 0 ? 60 : 24;
            boolean stopHere = n > 70 && !(i + 1 <= last && pieces.get(i + 1).b != null);
            int at = first + (int) ((end - first) * (0.5 + 0.25 * r.nextDouble()));
            for (int k = first; k < end; k += 90 + r.nextInt(30)) if (!stopHere || Math.abs(k - at) > 30) pc.events.add(new Event(Kind.UEBERFALL, k));
            if (stopHere) {
                Kind k = new Kind[]{Kind.KURBEL, Kind.WACHE, Kind.TRAEGER}[(blocks++ + (int) (in.seed & 3)) % 3];
                if (n > 280) { Event e2 = new Event(Kind.WACHE, first + 20); pc.events.add(e2); stops.add(e2); pc.events.removeIf(e -> e.kind == Kind.UEBERFALL && Math.abs(e.at - e2.at) < 30); }
                Event e = new Event(k, at);
                pc.events.add(e);
                stops.add(e);
            }
            pc.events.sort(java.util.Comparator.comparingInt(e -> e.at));
        }
        // In der Mitte der Reise bewacht ein Zwischenboss die Sperre
        if (!stops.isEmpty()) stops.get(stops.size() / 2).mini = true;
        for (Piece pc : pieces) { mark(pc.a, pc.b == null ? pc.events : List.of()); if (pc.b != null) mark(pc.b, List.of()); }
        Vec3 st = pieces.get(0).a.get(0), en = pieces.get(last).a.get(pieces.get(last).a.size() - 1);
        stamp(st, 11, false);
        stamp(en, 20, true);
    }

    private void mark(List<Vec3> l0, List<Event> ev) {
        for (int i = 0; i < l0.size(); i += 2) {
            double w = 6.2;
            for (Event e : ev) if (e.stops()) w = Math.max(w, 11 - Math.max(0, Math.abs(e.at - 4 - i) - 8) * 0.35);
            stamp(l0.get(i), w, false);
        }
    }

    private void stamp(Vec3 c, double w, boolean flat) {
        int n = (int) Math.ceil(w) + 4, cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
        for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
            int k = cell(cx + dx, cz + dz);
            if (k < 0) continue;
            float e = (float) (Math.sqrt(dx * dx + dz * dz) - w);
            if (Math.sqrt(dx * dx + dz * dz) < 2.1) road[k] = true;
            if (e >= edge[k] && !(flat && e < 0)) continue;
            edge[k] = Math.min(e, edge[k]);
            ground[k] = (short) (flat ? c.y - 1 : height(cx + dx, cz + dz));
        }
    }

    private int cell(int x, int z) {
        int a = x - gx0, b = z - gz0;
        return a < 0 || b < 0 || a >= gw || b >= gh ? -1 : b * gw + a;
    }
    private boolean open(double x, double z) { int k = cell((int) Math.floor(x), (int) Math.floor(z)); return k >= 0 && edge[k] <= 0; }
    private int floorAt(double x, double z) { int k = cell((int) Math.floor(x), (int) Math.floor(z)); return k < 0 || edge[k] > 3 ? (int) pos.y - 1 : ground[k]; }

    private List<Vec3> path() { Piece pc = pieces.get(cur); return onB && pc.b != null ? pc.b : pc.a; }
    private List<Event> events() { Piece pc = pieces.get(cur); return onB && pc.b != null ? pc.eventsB : pc.events; }

    private Vec3 along(double at) {
        List<Vec3> l0 = path();
        int i = (int) Math.floor(at);
        if (i < 0) return back(-i);
        if (i >= l0.size() - 1) {
            int over = i - (l0.size() - 1);
            if (cur + 1 < pieces.size()) { List<Vec3> nx = pieces.get(cur + 1).a; return nx.get(Math.min(nx.size() - 1, over)); }
            return l0.get(l0.size() - 1);
        }
        double f = at - i;
        Vec3 a = l0.get(i), b = l0.get(i + 1);
        return new Vec3(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, a.z + (b.z - a.z) * f);
    }

    /** Stelle hinter dem Anfang des jetzigen Stuecks. */
    private Vec3 back(int n) {
        if (cur == 0) return pieces.get(0).a.get(0);
        Piece pv = pieces.get(cur - 1);
        List<Vec3> l0 = pv.b != null && onB ? pv.b : pv.a;
        return l0.get(Math.max(0, l0.size() - 1 - n));
    }

    private float heading() {
        Vec3 a = along(s - 2), b = along(s + 4);
        return Werkzeug.yaw(b.x - a.x, b.z - a.z);
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int row = 0; row < rows; row++) {
            Deque<Runnable> q = new ArrayDeque<>();
            int zA = row == 0 ? 0 : row * ROW + 5, zB = row == rows - 1 ? gh : (row + 1) * ROW + 5;
            for (int cx = gx0 >> 4; cx <= (gx0 + gw) >> 4; cx++) for (int cz = (gz0 + zA) >> 4; cz <= (gz0 + zB) >> 4; cz++) {
                int fx = cx, fz = cz;
                boolean any = false;
                for (int dx = 0; dx < 16 && !any; dx += 2) for (int dz = 0; dz < 16 && !any; dz += 2) { int k = cell((fx << 4) + dx, (fz << 4) + dz); any = k >= 0 && edge[k] < 4; }
                if (any) q.add(() -> l.getChunk(fx, fz));
            }
            for (int x = 0; x < gw; x += 5) {
                int xx = x;
                q.add(() -> { for (int k = xx; k < Math.min(gw, xx + 5); k++) for (int z = zA; z < zB; z++) column(gx0 + k, gz0 + z); });
            }
            queues.add(q);
        }
        // Ausstattung kommt in die Reihe, in der die Stelle liegt: dort sind Boden und Chunks schon da
        for (Piece pc : pieces) {
            for (int i = 0; i < pc.a.size(); i += 60) { int f = i; queues.get(rowOf(pc.a.get(i))).add(() -> dress(pc.a, f, f + 60, pc.events)); }
            if (pc.b != null) for (int i = 0; i < pc.b.size(); i += 60) { int f = i; queues.get(rowOf(pc.b.get(i))).add(() -> dress(pc.b, f, f + 60, pc.eventsB)); }
            for (Event e : pc.events) if (e.stops()) queues.get(rowOf(pc.a.get(e.at))).add(() -> barrier(pc, e));
            if (pc.b != null) queues.get(pc.row).add(() -> signs(pc));
        }
        queues.get(rows - 1).add(this::plaza);
        for (int row = 0; row < Math.min(2, rows); row++) { jobs.addAll(queues.get(row)); queues.get(row).clear(); }
    }

    private int rowOf(Vec3 v) { return Math.max(0, Math.min(rows - 1, (int) Math.floor((v.z - gz0 - 5) / ROW))); }

    private void column(int x, int z) {
        int k = cell(x, z);
        if (k < 0) return;
        float e = edge[k];
        if (e > 3) return;
        int y = ground[k];
        if (e <= 0) {
            p.set(x, y, z, road[k] ? (Math.floorMod(x * 3 + z * 5, 7) == 0 ? th.wallAlt : th.floorAlt) : p.floor());
            p.set(x, y - 1, z, th.wall);
            p.set(x, y - 2, z, th.wall);
            if (Math.floorMod(x, 7) == 0 && Math.floorMod(z, 7) == 0) p.set(x, y + 5, z, Paint.light(13));
            return;
        }
        // Schluchtwand, nach aussen hoeher
        int top = 6 + (int) Math.round(e * 2.4 + 2.5 * Math.sin(x * 0.31 + z * 0.17) + 1.5 * Math.cos(z * 0.43));
        for (int h = -4; h <= top; h++) p.set(x, y + h, z, h == 3 && Math.floorMod(x * 7 + z * 11, 37) == 0 ? th.light : p.wall());
    }

    private void dress(List<Vec3> l0, int from, int to, List<Event> ev) {
        for (int i = Math.max(4, from); i < Math.min(l0.size() - 4, to); i++) {
            Vec3 c = l0.get(i), d = l0.get(Math.min(l0.size() - 1, i + 3)).subtract(l0.get(Math.max(0, i - 3)));
            double len = Math.max(0.01, Math.hypot(d.x, d.z)), sx = -d.z / len, sz = d.x / len;
            boolean near = false;
            for (Event e : ev) if (e.stops() && Math.abs(e.at - i) < 14) near = true;
            if (i % 60 == 30 && !near) {
                // Bogen ueber der Strecke
                for (int w = -8; w <= 8; w++) {
                    int x = (int) Math.floor(c.x + sx * w), z = (int) Math.floor(c.z + sz * w);
                    int top = 8 + (int) Math.round(2 * Math.cos(w / 8.0 * Math.PI / 2));
                    for (int h = 0; h < 2; h++) p.set(x, (int) c.y + top + h, z, w == 0 ? th.light : th.wallAlt);
                }
            }
            if (i % 14 == 7 && !near && r.nextFloat() < 0.6f) {
                int side = r.nextBoolean() ? 1 : -1;
                int x = (int) Math.floor(c.x + sx * 5.2 * side), z = (int) Math.floor(c.z + sz * 5.2 * side);
                if (!open(x + 0.5, z + 0.5)) continue;
                int y = floorAt(x, z);
                switch (r.nextInt(4)) {
                    case 0 -> { for (int h = 1; h <= 2 + r.nextInt(3); h++) p.set(x, y + h, z, th.wallAlt); p.set(x, y + 1, z, th.light); }
                    case 1 -> { p.set(x, y + 1, z, p.wall()); p.set(x, y + 2, z, th.accent); }
                    case 2 -> { p.set(x, y + 1, z, Blocks.BARREL); if (open(x + 1.5, z + 0.5)) p.set(x + 1, floorAt(x + 1, z) + 1, z, th.wallAlt); }
                    default -> p.set(x, y + 1, z, th.accent);
                }
            }
            if (i % 64 == 20 && i > 30) {
                int side = i / 64 % 2 == 0 ? 1 : -1;
                Vec3 v = new Vec3(c.x + sx * 4.2 * side, c.y + 1, c.z + sz * 4.2 * side);
                v = new Vec3(v.x, floorAt(v.x, v.z) + 2, v.z);
                boolean fuelKind = supplies.size() % 3 != 2;
                supplies.add(new Supply(new Gem(v, fuelKind ? Items.COAL_BLOCK : Items.IRON_BLOCK, fuelKind ? 0xffb040 : 0x60d0ff), fuelKind));
            }
        }
    }

    private void barrier(Piece pc, Event e) {
        Vec3 c = pc.a.get(e.at), d = pc.a.get(Math.min(pc.a.size() - 1, e.at + 3)).subtract(pc.a.get(Math.max(0, e.at - 3)));
        double len = Math.max(0.01, Math.hypot(d.x, d.z)), sx = -d.z / len, sz = d.x / len;
        for (double w = -13; w <= 13; w += 0.35) for (int k = 0; k <= 1; k++) {
            int x = (int) Math.floor(c.x + sx * w + d.x / len * k * 0.7), z = (int) Math.floor(c.z + sz * w + d.z / len * k * 0.7);
            if (!open(x + 0.5, z + 0.5)) continue;
            int y = floorAt(x, z);
            for (int h = 1; h <= 6; h++) {
                BlockPos b = new BlockPos(x, y + h, z);
                if (e.bars.contains(b)) continue;
                boolean frame = Math.abs(w) > 5 || h == 6;
                p.set(b, frame ? th.wallAlt : e.kind == Kind.TRAEGER ? p.wall() : Blocks.IRON_BARS);
                e.bars.add(b);
            }
        }
        if (e.kind == Kind.KURBEL) {
            int n = 2 + (tier() >= 4 ? 1 : 0);
            for (int i = 0; i < n; i++) {
                Vec3 q = pc.a.get(Math.max(0, e.at - 10 - i * 7));
                int side = i % 2 == 0 ? 1 : -1;
                for (double w = 8.5; w > 2; w -= 0.5) {
                    int x = (int) Math.floor(q.x + sx * w * side), z = (int) Math.floor(q.z + sz * w * side);
                    if (!open(x + 0.5, z + 0.5)) continue;
                    BlockPos b = new BlockPos(x, floorAt(x, z) + 1, z);
                    p.set(b, Blocks.REDSTONE_BLOCK);
                    p.set(b.above(), Blocks.TARGET);
                    e.cranks.add(b.above());
                    break;
                }
            }
        }
        if (e.kind == Kind.TRAEGER) for (int i = 0; i < 3 + tier() / 3; i++) {
            Vec3 q = pc.a.get(Math.max(0, e.at - 12 - i * 9));
            double w = (i % 2 == 0 ? 1 : -1) * 4.6;
            Vec3 v = new Vec3(q.x + sx * w, q.y, q.z + sz * w);
            e.parts.add(new Gem(new Vec3(v.x, floorAt(v.x, v.z) + 2, v.z), Items.STRIPPED_SPRUCE_LOG, 0x80ff80));
        }
    }

    private void signs(Piece pc) {
        Vec3 f = pc.a.get(0);
        double dir = Math.signum(pc.a.get(pc.a.size() - 1).x - f.x);
        int x = (int) Math.floor(f.x + dir * 3);
        pc.signA = new BlockPos(x, floorAt(x, f.z - 4) + 2, (int) Math.floor(f.z - 4));
        pc.signB = new BlockPos(x, floorAt(x, f.z + 4) + 2, (int) Math.floor(f.z + 4));
        for (BlockPos b : new BlockPos[]{pc.signA, pc.signB}) {
            p.set(b.below(), Blocks.STRIPPED_DARK_OAK_LOG);
            p.set(b, b == pc.signA ? Blocks.REDSTONE_BLOCK : Blocks.EMERALD_BLOCK);
            p.set(b.above(), b == pc.signA ? Blocks.SKELETON_SKULL : Blocks.HAY_BLOCK);
        }
    }

    private void plaza() {
        int cx = (int) Math.floor(plaza.x), cz = (int) Math.floor(plaza.z), y = (int) plaza.y - 1;
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10 + 0.3;
            int x = cx + (int) Math.round(Math.cos(a) * 16), z = cz + (int) Math.round(Math.sin(a) * 16);
            int k = cell(x, z);
            if (k < 0 || edge[k] > -2) continue;
            p.pillar(x, y + 1, y + 7, z, () -> th.wallAlt);
            p.set(x, y + 8, z, th.light);
            p.set(x, y + 4, z, th.light);
        }
        p.ring(cx, y, cz, 9, 10, () -> th.wallAlt);
        p.ring(cx, y, cz, 15, 16, () -> th.wallAlt);
        p.disc(cx, y, cz, 3, () -> th.floorAlt);
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override Vec3 start() { Vec3 v = bossPhase ? plaza : along(Math.max(0, s - 6)); return new Vec3(v.x, floorAt(v.x, v.z) + 1.1, v.z); }
    @Override float startYaw() { return yaw; }
    @Override int span() { return Math.max(gw, gh) + 10; }
    @Override int minutes() { return 8 + rows * 6; }
    @Override int emptySeconds() { return 90; }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < o.getY() - 16; }
    @Override Vec3 back(ServerPlayer q) { return start(); }
    @Override boolean deadlyFall() { return false; }

    /** Zurueckgelegter Anteil der ganzen Strecke. */
    private int percent() {
        double all = 0, done = 0;
        for (int i = 0; i < pieces.size(); i++) {
            double n = pieces.get(i).a.size();
            all += n;
            if (i < cur) done += n; else if (i == cur) done += Math.min(n, s * n / path().size());
        }
        return bossPhase ? 100 : (int) Math.floor(100 * done / all);
    }
    private int health() { return hpMax <= 0 ? 100 : (int) Math.ceil(100 * hp / hpMax); }
    @Override String info() { return bossPhase ? "Endkampf" : "Strecke " + percent() + "%, Wagen " + health() + "%"; }

    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add(bossPhase ? "Endkampf" : "Strecke " + percent() + "%");
        out.add("Wagen " + health() + "%");
        if (!bossPhase) {
            if (q.position().distanceToSqr(pos) > 144) out.add(Werkzeug.arrow(q, pos));
            else out.add("Brennstoff " + (int) Math.ceil(fuel) + "%");
            if (stop != null && stop.kind == Kind.KURBEL) out.add("Kurbeln " + stop.turned + "/" + stop.cranks.size());
            else if (stop != null && stop.kind == Kind.TRAEGER) out.add("Balken " + stop.parts.stream().filter(g -> g.taken).count() + "/" + stop.parts.size());
            else if (!foes.alive.isEmpty()) out.add(foes.alive.size() + " Gegner");
        }
        return out;
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (over) return;
        build();
        if (!begun) {
            begun = true;
            hp = hpMax = (120 + 26 * tier()) * (1 + 0.3 * (players() - 1));
            barEv = new ServerBossEvent(UUID.randomUUID(), Component.literal("Wagen"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
            title(inside, "GELEITET DEN WAGEN", ChatFormatting.GOLD, "");
        }
        for (ServerPlayer q : inside) barEv.addPlayer(q);
        if (age % 10 == 0) {
            // Wer gestorben und draussen ist, sieht die Leiste nicht mehr
            for (ServerPlayer q : new ArrayList<>(barEv.getPlayers())) if (!inside.contains(q)) barEv.removePlayer(q);
            barEv.setProgress((float) Math.max(0, Math.min(1, hp / hpMax)));
            int pc = health();
            barEv.setName(Msg.t("Wagen " + pc + "%", pc > 40 ? ChatFormatting.WHITE : ChatFormatting.RED, ChatFormatting.BOLD));
        }
        foes.update();
        drive(inside);
        goods(inside);
        if (hp <= 0) {
            over = true;
            Effects.burst(l, pos.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 4, 1, 0);
            cart.discard();
            Werkzeug.fail(this, inside, "Der Wagen ist zerstört.");
            return;
        }
        if (bossPhase) { bossTick(inside); return; }
        roll(inside);
        if (age % 2 == 0 && !over) cart.move(this, pos, yaw, speedNow > 0 ? 0.28f : 0);
        if (fuel < 25 && age % 12 == 0) l.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 2, pos.z, 3, 0.4, 0.2, 0.4, 0.01);
    }

    /** Spaetere Reihen entstehen unterwegs. */
    private void build() {
        int row = pieces.get(cur).row;
        for (int i = 0; i < rows; i++) {
            Deque<Runnable> q = queues.get(i);
            if (q.isEmpty()) continue;
            if (i > row + 2) break;
            q.poll().run();
            if (i <= row + 1 && !q.isEmpty()) q.poll().run();
            break;
        }
    }

    private double speedNow;

    private void roll(List<ServerPlayer> inside) {
        speedNow = 0;
        if (stop != null) { stopTick(inside); return; }
        if (forkWait) { forkTick(); return; }
        for (Event e : events()) {
            if (e.done) continue;
            if (e.stops() && s >= e.at - 9) { begin(e, inside); return; }
            if (!e.stops() && s >= e.at) { e.done = true; ambush(inside, 1); }
        }
        boolean near = false, blocked = false;
        for (ServerPlayer q : inside) if (!q.isSpectator() && q.position().distanceToSqr(pos) < 169) near = true;
        for (Mob m : foes.mobs()) if (m.position().distanceToSqr(pos) < 20) blocked = true;
        if (!near || blocked) return;
        int next = Math.min(pieces.size() - 1, cur + 1);
        if (!queues.get(pieces.get(cur).row).isEmpty() || s > path().size() - 200 && !queues.get(pieces.get(next).row).isEmpty()) return;
        boolean mud = onB && pieces.get(cur).b != null;
        speedNow = (fuel > 0 ? 0.082 : 0.03) * (mud ? 0.8 : 1);
        s += speedNow / STEP;
        fuel = Math.max(0, fuel - speedNow * (mud ? 0.5 : 0.36) * (1 + 0.04 * tier()));
        pos = along(s);
        yaw = heading();
        if (age % 14 == 0) l.playSound(null, BlockPos.containing(pos), SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, 0.25f, 0.6f);
        if (mud && age % 5 == 0) l.sendParticles(ParticleTypes.DUST_PLUME, pos.x, pos.y + 0.2, pos.z, 4, 1, 0.1, 1.5, 0.01);
        if (s < path().size() - 1) return;
        // Naechstes Stueck
        if (cur == pieces.size() - 1) { arrive(inside); return; }
        boolean wasA = pieces.get(cur).b != null && !onB;
        if (wasA) { Vec3 v = along(s); chest(free(v, 3), 0); sound(inside, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.2f); }
        xp(inside, 18, "Wegstück");
        cur++;
        s = 0;
        if (pieces.get(cur).b != null) {
            forkWait = true;
            onB = false;
            sound(inside, SoundEvents.BELL_BLOCK, 1f, 1.2f);
            bar(inside, Msg.t("Wählt den Weg", ChatFormatting.YELLOW));
        } else onB = false;
    }

    /** Freie Stelle auf dem Boden nahe der Strecke. */
    private BlockPos free(Vec3 v, int rad) {
        for (int t = 0; t < 30; t++) {
            double x = v.x + r.nextInt(2 * rad + 1) - rad, z = v.z + r.nextInt(2 * rad + 1) - rad;
            if (!open(x, z)) continue;
            BlockPos b = BlockPos.containing(x, floorAt(x, z) + 1, z);
            if (l.getBlockState(b).isAir() && l.getBlockState(b.above()).isAir()) return b;
        }
        return BlockPos.containing(v.x, floorAt(v.x, v.z) + 1, v.z);
    }

    private void forkTick() {
        Piece pc = pieces.get(cur);
        if (pc.signA == null || age % 8 != 0) return;
        l.sendParticles(ParticleTypes.FLAME, pc.signA.getX() + 0.5, pc.signA.getY() + 2, pc.signA.getZ() + 0.5, 4, 0.2, 0.3, 0.2, 0.01);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, pc.signB.getX() + 0.5, pc.signB.getY() + 2, pc.signB.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
    }

    // ── Ueberfaelle und Sperren ─────────────────────────────────────────

    /** Gegner brechen vorn und hinten aus der Schlucht. */
    private void ambush(List<ServerPlayer> inside, double size) {
        int n = Math.min(26, few((4 + tier() * 0.9 + cur * 0.5 + (players() - 1) * 3) * size));
        for (int i = 0; i < n; i++) raider(mob(), i % 3 == 0 ? -1 : 1, 0.75);
        if (tier() >= 2 && r.nextInt(3) == 0 || tier() >= 5) raider(elite(), 1, 0.85);
        sound(inside, SoundEvents.RAID_HORN.value(), 0.8f, 1.2f);
        title(inside, "ÜBERFALL", ChatFormatting.RED, "");
    }

    private Mob raider(String id, int dir, double extra) {
        Vec3 v = null;
        for (int t = 0; t < 20; t++) {
            Vec3 c = along(s + dir * (30 + r.nextInt(26)));
            double x = c.x + r.nextInt(9) - 4, z = c.z + r.nextInt(9) - 4;
            BlockPos b = BlockPos.containing(x, floorAt(x, z) + 1, z);
            if (!open(x, z) || !l.getBlockState(b).getCollisionShape(l, b).isEmpty()) continue;
            v = Vec3.atBottomCenterOf(b);
            break;
        }
        if (v == null) { Vec3 c = along(s + dir * 24); v = new Vec3(c.x, floorAt(c.x, c.z) + 1, c.z); }
        Mob m = spawn(id, v, extra, 1);
        foes.add(m);
        return m;
    }

    private void begin(Event e, List<ServerPlayer> inside) {
        e.started = true;
        stop = e;
        e.guard = new Werkzeug.Troop(this);
        sound(inside, SoundEvents.IRON_DOOR_CLOSE, 1f, 0.6f);
        int n = e.kind == Kind.WACHE ? 5 + tier() : 2 + tier() / 2;
        for (int i = 0; i < n + (players() - 1) * 2; i++) e.guard.add(raider(mob(), -1, 0.8));
        if (e.kind == Kind.WACHE) for (int i = 0; i < 1 + tier() / 3; i++) e.guard.add(raider(elite(), -1, 0.9));
        if (e.mini) {
            String id = th.minis().get(r.nextInt(th.minis().size()));
            Vec3 c = along(Math.max(0, e.at - 14));
            Mob m = spawn(id, new Vec3(c.x, floorAt(c.x, c.z) + 1, c.z), 0.5, 1);
            if (m != null) {
                m.addTag("fs_midboss");
                foes.add(m);
                e.guard.add(m);
                title(inside, "ZWISCHENBOSS", ChatFormatting.GOLD, Mobs.SPECS.get(id).name);
            }
        }
    }

    private void stopTick(List<ServerPlayer> inside) {
        Event e = stop;
        e.guard.update();
        boolean open = switch (e.kind) {
            case WACHE -> e.guard.alive.isEmpty();
            case KURBEL -> e.turned >= e.cranks.size();
            default -> e.parts.stream().allMatch(g -> g.taken);
        };
        if (e.kind == Kind.KURBEL && age % 8 == 0) for (BlockPos b : e.cranks) if (l.getBlockState(b).is(Blocks.TARGET)) l.sendParticles(ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 1.2, b.getZ() + 0.5, 3, 0.2, 0.4, 0.2, 0.01);
        if (e.kind == Kind.TRAEGER) for (Gem g : e.parts) {
            g.tick();
            for (ServerPlayer q : inside) if (!q.isSpectator() && g.near(q)) { g.take(); Msg.privateSound(q, SoundEvents.ITEM_PICKUP, 1f, 0.8f); break; }
        }
        if (e.mini && !e.guard.alive.isEmpty()) open &= e.guard.mobs().stream().noneMatch(m -> m.entityTags().contains("fs_midboss")) && e.guard.lost().isEmpty();
        // Solange die Sperre steht, kommen immer neue Gegner.
        if (!open && e.kind != Kind.WACHE && age % Math.max(120, 260 - tier() * 14) == 0 && foes.alive.size() < 10 + tier()) for (int i = 0; i < 2 + tier() / 3; i++) raider(mob(), -1, 0.7);
        if (!open) return;
        e.done = true;
        stop = null;
        for (BlockPos b : e.bars) {
            int h = b.getY() - floorAt(b.getX(), b.getZ());
            Tasks.later(1 + h * 3 + r.nextInt(4), () -> { if (!in.closed) { p.live(b, Blocks.AIR.defaultBlockState()); l.sendParticles(ParticleTypes.POOF, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01); } });
        }
        hp = Math.min(hpMax, hp + hpMax * 0.12);
        xp(inside, 22, "Sperre");
        for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.25f);
        sound(inside, SoundEvents.IRON_DOOR_OPEN, 1f, 0.7f);
        if (e.mini) chest(free(along(s), 4), 0);
    }

    @Override
    public boolean touch(ServerPlayer q, BlockPos b, boolean hit) {
        if (over) return false;
        if (forkWait) {
            Piece pc = pieces.get(cur);
            if (pc.signA != null && (b.equals(pc.signA) || b.equals(pc.signA.above()) || b.equals(pc.signA.below()))) { choose(false); return true; }
            if (pc.signB != null && (b.equals(pc.signB) || b.equals(pc.signB.above()) || b.equals(pc.signB.below()))) { choose(true); return true; }
        }
        if (stop == null || stop.kind != Kind.KURBEL) return false;
        for (BlockPos c : stop.cranks) if (b.equals(c) || b.equals(c.below())) {
            if (click.getOrDefault(q.getUUID(), 0L) > Tasks.tick) return true;
            click.put(q.getUUID(), Tasks.tick + 6);
            if (!l.getBlockState(c).is(Blocks.TARGET)) return true;
            p.live(c, Blocks.EMERALD_BLOCK.defaultBlockState());
            stop.turned++;
            l.playSound(null, c, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
            return true;
        }
        return false;
    }

    private void choose(boolean b) {
        forkWait = false;
        onB = b;
        Piece pc = pieces.get(cur);
        for (BlockPos c : new BlockPos[]{pc.signA, pc.signB}) for (int h = -1; h <= 1; h++) p.live(c.above(h), Blocks.AIR.defaultBlockState());
        l.playSound(null, pc.signA, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1f, 1f);
        List<ServerPlayer> ps = l.getPlayers(q -> in.players.contains(q.getUUID()));
        title(ps, b ? "UMWEG" : "GEFAHR", b ? ChatFormatting.GREEN : ChatFormatting.RED, "");
    }

    // ── Gegner und Wagen ────────────────────────────────────────────────

    private void drive(List<ServerPlayer> inside) {
        for (Mob m : foes.mobs()) {
            if (age % 20 == m.getId() % 20) {
                double y = floorAt(m.getX(), m.getZ());
                boolean off = !open(m.getX(), m.getZ()) && !open(m.getX() + 1, m.getZ()) && !open(m.getX() - 1, m.getZ()) && !open(m.getX(), m.getZ() + 1) && !open(m.getX(), m.getZ() - 1);
                if (off || m.getY() < y - 2 || m.getY() > y + 10 || m.position().distanceToSqr(pos) > 75 * 75) {
                    Vec3 c = along(bossPhase ? s : s + (r.nextBoolean() ? 20 : -20));
                    m.teleportTo(c.x + r.nextInt(3) - 1, floorAt(c.x, c.z) + 1.1, c.z + r.nextInt(3) - 1);
                    m.setDeltaMovement(Vec3.ZERO);
                }
            }
            if (foes.alive.size() <= 2 && age % 60 == 0) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 90, 0, false, false));
            boolean big = m.entityTags().contains("fs_midboss");
            if (bossPhase) continue;
            if (Werkzeug.march(m, pos, 2.6, big ? 18 : 6.5, 1.05, inside) && Werkzeug.strike(m, 32)) {
                hp -= big ? 5 : Werkzeug.elite(m) ? 2 : 1;
                l.sendParticles(ParticleTypes.CRIT, pos.x, pos.y + 1.3, pos.z, 6, 0.9, 0.4, 0.9, 0.05);
                if (Tasks.tick > hitAt) { hitAt = Tasks.tick + 8; l.playSound(null, BlockPos.containing(pos), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8f, 1f); }
            }
        }
    }

    /** Vorraete einsammeln (bis zu zwei) und am Wagen abliefern. */
    private void goods(List<ServerPlayer> inside) {
        for (Supply u : supplies) {
            u.gem.tick();
            if (u.gem.taken) continue;
            for (ServerPlayer q : inside) {
                List<Boolean> bag = carried.computeIfAbsent(q.getUUID(), k -> new ArrayList<>());
                if (q.isSpectator() || bag.size() >= 2 || !u.gem.near(q)) continue;
                u.gem.take();
                bag.add(u.fuel);
                Msg.privateSound(q, SoundEvents.ITEM_PICKUP, 1f, 0.7f);
                break;
            }
        }
        if (age % 5 != 0 || bossPhase) return;
        for (ServerPlayer q : inside) {
            List<Boolean> bag = carried.get(q.getUUID());
            if (bag == null || bag.isEmpty() || !Hits.fighter(q) && !q.isCreative()) continue;
            if (age % 10 == 0) l.sendParticles(bag.get(0) ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK, q.getX(), q.getY() + 2.2, q.getZ(), 3, 0.2, 0.1, 0.2, 0.01);
            if (q.position().distanceToSqr(pos) > 14) continue;
            for (boolean f : bag) { if (f) fuel = Math.min(100, fuel + 32); else hp = Math.min(hpMax, hp + hpMax * 0.15); }
            bag.clear();
            l.playSound(null, BlockPos.containing(pos), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y + 1.5, pos.z, 16, 1, 0.6, 1, 0);
        }
    }

    @Override void onFall(ServerPlayer q) { carried.remove(q.getUUID()); }

    // ── Endkampf ────────────────────────────────────────────────────────

    private void arrive(List<ServerPlayer> inside) {
        bossPhase = true;
        pos = plaza;
        cart.move(this, pos, yaw, 0);
        for (ServerPlayer q : inside) if (q.position().distanceToSqr(plaza) > 18 * 18) q.teleportTo(l, plaza.x - 4, plaza.y + 0.1, plaza.z, java.util.Set.of(), yaw, 0, true);
        title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        hp = Math.max(hp, hpMax * 0.3);
        boss = new Werkzeug.Boss(this, th.boss, () -> new Vec3(plaza.x, plaza.y, plaza.z + 9), 1.1, 1.1);
        Tasks.later(50, () -> { if (!in.closed && !over) boss.spawn(); });
        seal(true);
    }

    /** Zugang zum Platz. */
    private void seal(boolean on) {
        List<Vec3> l0 = pieces.get(pieces.size() - 1).a;
        Vec3 c = null;
        for (int i = l0.size() - 1; i >= 0; i--) if (l0.get(i).distanceToSqr(plaza) > 20.5 * 20.5) { c = l0.get(i); break; }
        if (c == null) return;
        for (int dz = -9; dz <= 9; dz++) {
            int x = (int) Math.floor(c.x), z = (int) Math.floor(c.z) + dz;
            if (!open(x + 0.5, z + 0.5)) continue;
            for (int h = 0; h <= 8; h++) { BlockPos b = new BlockPos(x, floorAt(x, z) + 1 + h, z); if (on ? l.getBlockState(b).getCollisionShape(l, b).isEmpty() : l.getBlockState(b).is(Blocks.IRON_BARS)) p.live(b, (on ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState()); }
        }
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        double d = Math.hypot(e.getX() - plaza.x, e.getZ() - plaza.z);
        return d > 19 || e.getY() < plaza.y - 2 || e.getY() > plaza.y + 14 ? new Vec3(plaza.x + r.nextInt(7) - 3, plaza.y, plaza.z + 6) : null;
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (age % 10 == 0) for (ServerPlayer q : inside) if (Math.hypot(q.getX() - plaza.x, q.getZ() - plaza.z) > 24 && !q.isSpectator()) q.teleportTo(l, plaza.x - 4, plaza.y + 0.1, plaza.z, java.util.Set.of(), yaw, 0, true);
        if (boss.dead()) { win(); return; }
        Mob m = boss.mob();
        if (m == null) return;
        if (age % 20 == 0) { Vec3 home = stray(m); if (home != null) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); } }
        Hazard.arena(l, plaza, 18, tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
    }

    private void win() {
        over = true;
        foes.vanish();
        seal(false);
        barEv.removeAllPlayers();
        BlockPos c = BlockPos.containing(plaza);
        chest(c.offset(-5, 0, 4), 0);
        chest(c.offset(5, 0, 4), 0);
        if (health() >= 60) chest(c.offset(0, 0, 7), 0);
        in.finish(c.offset(0, 0, -8));
    }

    @Override
    void close() {
        if (barEv != null) barEv.removeAllPlayers();
        cart.discard();
    }
}
