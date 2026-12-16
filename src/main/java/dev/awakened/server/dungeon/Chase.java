package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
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
 * Die Wand: von hinten rollt eine wachsende Wand heran und toetet, was sie
 * erreicht. Die Fluchtstrecke windet sich durch Spruenge, Schalttore,
 * Abzweige, einstuerzende Bruecken und Gegner. Am Ende schliesst sich die
 * Wand zum Ring um eine schrumpfende Bossarena.
 */
final class Chase extends Special implements Werkzeug.Touch {
    private static final int LEN = 30, HALF = 7, ARENA = 26;

    enum Kind { LAUF, SPRUNG, SCHALTER, ABZWEIG, BRUECKE, GEGNER, RIEGEL }

    final class Seg {
        final Kind kind;
        final int i, x;
        boolean entered, open;
        final List<BlockPos> bars = new ArrayList<>();
        final List<BlockPos> switches = new ArrayList<>();
        int pressed;
        Werkzeug.Troop guard;
        /** Sprungsteine je Bahn (fuer Proben). */
        final List<List<BlockPos>> paths = new ArrayList<>();
        Seg(Kind kind, int i) { this.kind = kind; this.i = i; this.x = x0 + i * LEN; }
        int end() { return x + LEN; }
    }

    final int x0, zMid;
    private final double s1, s2;
    final List<Seg> segs = new ArrayList<>();
    final List<Deque<Runnable>> queues = new ArrayList<>();
    private final Map<BlockPos, Long> crumble = new HashMap<>();
    private final java.util.Set<BlockPos> brittle = new java.util.HashSet<>();
    final Werkzeug.Troop foes = new Werkzeug.Troop(this);
    private final Werkzeug.Model shade = new Werkzeug.Model();
    private final Map<UUID, Long> click = new HashMap<>();
    double wall;
    boolean run, over, bossPhase;
    int maxSeg;
    private long startAt, pause;
    private Werkzeug.Boss boss;
    private double ring = ARENA - 2;
    private long shrinkAt;
    final int ax, az, ay, xe;

    Chase(Instance in) {
        super(in);
        Werkzeug.init();
        x0 = o.getX() + 44;
        zMid = o.getZ() + 60;
        s1 = r.nextDouble() * 6.28;
        s2 = r.nextDouble() * 6.28;
        int n = 9 + tier() + tier() / 2 + (in.kind == Gate.Kind.RED ? 2 : 0);
        List<Kind> pool = new ArrayList<>();
        Kind last = Kind.LAUF;
        for (int i = 0; i < n; i++) {
            if (pool.isEmpty()) {
                pool.addAll(List.of(Kind.SPRUNG, Kind.SCHALTER, Kind.ABZWEIG, Kind.BRUECKE, Kind.GEGNER, Kind.RIEGEL, Kind.LAUF));
                if (in.kind == Gate.Kind.PARKOUR) { pool.removeAll(List.of(Kind.GEGNER, Kind.RIEGEL)); pool.addAll(List.of(Kind.SPRUNG, Kind.BRUECKE)); }
                java.util.Collections.shuffle(pool, new java.util.Random(r.nextLong()));
            }
            Kind k = i == 0 ? Kind.LAUF : pool.remove(0);
            if (k == last && i > 0 && !pool.isEmpty()) { Kind sw = pool.remove(0); pool.add(k); k = sw; }
            segs.add(new Seg(k, i));
            last = k;
        }
        xe = x0 + n * LEN;
        ax = xe + ARENA + 3;
        az = cz(xe);
        ay = h(xe);
        wall = x0 - 34;
        for (int a = -2; a <= 2; a++) for (int b = 0; b < 3; b++) shade.box((a + b) % 2 == 0 ? Blocks.CONCRETE.pick(DyeColor.BLACK) : Blocks.SCULK, a * 5, -7 + b * 8, 0, 5.2, 8.2, 2.5 + (a * a + b) % 3);
        for (int k = 0; k < 6; k++) shade.box(th.wallAlt, r.nextInt(17) - 8, r.nextInt(14) - 2, 1.5, 1.6, 1.6, 2.2);
    }

    // ── Strecke ─────────────────────────────────────────────────────────

    int cz(int x) {
        // Am Ende und am Anfang gerade, dazwischen gewunden
        double f = Math.max(0, Math.min(1, (x - x0) / 14.0)), g = Math.max(0, Math.min(1, (x0 + segs.size() * LEN - x) / 14.0 + 0.2));
        return zMid + (int) Math.round(f * Math.min(1, g) * (9 * Math.sin(x / 48.0 + s1) + 3 * Math.sin(x / 24.0 + s2)));
    }
    int h(int x) { return o.getY() + (int) Math.round(5 * Math.sin(x / 52.0 + s2)); }
    /** Keine Stufe an dieser Stelle (sonst wuerde eine Huerde zu hoch). */
    private boolean level(int x) { return h(x) == h(x - 1) && h(x) == h(x + 1); }
    BlockPos spot(int x, int w, int up) { return new BlockPos(x, h(x) + up, cz(x) + w); }

    @Override
    void plan(Deque<Runnable> jobs) {
        for (Seg g : segs) {
            Deque<Runnable> q = new ArrayDeque<>();
            int from = g.i == 0 ? x0 - 14 : g.x;
            chunks(q, from, g.end(), zMid - 28, zMid + 28);
            for (int x = from; x < g.end(); x += 4) { int xx = x; q.add(() -> { for (int k = xx; k < Math.min(g.end(), xx + 4); k++) slice(g, k); }); }
            q.add(() -> fill(g));
            queues.add(q);
        }
        Deque<Runnable> q = new ArrayDeque<>();
        chunks(q, ax - ARENA - 3, ax + ARENA + 3, az - ARENA - 3, az + ARENA + 3);
        for (int dx = -ARENA - 3; dx <= ARENA + 3; dx += 3) { int d = dx; q.add(() -> { for (int k = d; k < d + 3; k++) arena(k); }); }
        q.add(this::arenaDeko);
        queues.add(q);
        for (int i = 0; i < 4; i++) { jobs.addAll(queues.get(i)); queues.get(i).clear(); }
    }

    private void chunks(Deque<Runnable> q, int xa, int xb, int za, int zb) {
        for (int cx = xa >> 4; cx <= xb >> 4; cx++) for (int c = za >> 4; c <= zb >> 4; c++) { int fx = cx, fz = c; q.add(() -> l.getChunk(fx, fz)); }
    }

    private boolean gap(Seg g, int x) {
        int u = x - g.x;
        return (g.kind == Kind.SPRUNG || g.kind == Kind.BRUECKE) && u >= 4 && u < LEN - 4;
    }

    /** Querschnitt: Boden (wo keiner fehlt), Schluchtwaende, Rippen. */
    private void slice(Seg g, int x) {
        int c = cz(x), y = h(x);
        boolean gap = gap(g, x) && x >= g.x, rib = Math.floorMod(x, 15) == 7, back = x <= x0 - 13;
        int lo = gap ? -12 : -2;
        for (int w = -HALF - 4; w <= HALF + 4; w++) {
            boolean side = Math.abs(w) > HALF;
            if (side || back) {
                int top = side ? 8 + (int) Math.round((Math.abs(w) - HALF) * 2.2 + 2 * Math.sin(x * 0.4 + w)) : 8;
                for (int k = lo; k <= top; k++) p.set(x, y + k, c + w, side && k == 3 && Math.floorMod(x, 8) == 2 && Math.abs(w) == HALF + 1 ? th.light : k == 7 && side ? th.wallAlt : p.wall());
                continue;
            }
            if (!gap) {
                p.set(x, y, c + w, Math.abs(w) <= 1 ? (x % 5 == 0 ? th.wallAlt : th.floorAlt) : p.floor());
                p.set(x, y - 1, c + w, th.wall);
            } else if (x % 6 == 0 && w % 5 == 0) p.light(x, y - 7, c + w, 11);
            if (rib) { int top = 9 + (int) Math.round(2.5 * Math.cos(w / (double) HALF * Math.PI / 2)); p.set(x, y + top, c + w, w == 0 ? th.light : th.wallAlt); p.set(x, y + top + 1, c + w, th.wall); }
            if (Math.floorMod(x, 6) == 0 && Math.abs(w) % 6 == 0) p.light(x, y + 5, c + w, 14);
        }
    }

    private void fill(Seg g) {
        switch (g.kind) {
            case LAUF -> {
                for (int u = 5; u < LEN - 4; u += 5 + r.nextInt(2)) {
                    int x = g.x + u, hole = r.nextInt(9) - 4, type = level(x) ? r.nextInt(3) : 2;
                    for (int w = -HALF; w <= HALF; w++) {
                        if (type == 0) p.set(spot(x, w, 1), th.wallAlt); // Huerde
                        else if (type == 1 && Math.abs(w - hole) > 1) for (int k = 1; k <= 3; k++) p.set(spot(x, w, k), p.wall()); // Wand mit Luecke
                        else if (type == 2 && Math.abs(w) % 3 == 0) for (int k = 1; k <= 4; k++) p.set(spot(x, w, k), k == 3 ? th.light : th.wallAlt); // Saeulen
                    }
                }
            }
            case SPRUNG -> { stones(g, -3); stones(g, 3); }
            case BRUECKE -> {
                for (int side : new int[]{-3, 3}) for (int x = g.x + 4; x < g.end() - 4; x++) for (int w = -1; w <= 1; w++) {
                    BlockPos b = new BlockPos(x, h(x), cz(x) + side + w);
                    p.set(b, w == 0 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS);
                    brittle.add(b);
                }
            }
            case SCHALTER -> {
                gate(g);
                int n = 2 + (tier() >= 4 ? 1 : 0);
                for (int i = 0; i < n; i++) {
                    int x = g.x + 8 + i * 6, w = (i % 2 == 0 ? 1 : -1) * 5;
                    // Der zweite liegt hoeher, mit Stufen
                    int up = i == 1 ? 3 : 1;
                    for (int k = 1; k < up; k++) p.set(spot(x, w, k), th.wallAlt);
                    if (up > 1) { p.set(spot(x - 1, w, 1), th.wallAlt); p.set(spot(x, w + 1, 1), th.wallAlt); p.set(spot(x, w + 1, 2), th.wallAlt); p.set(spot(x - 1, w + 1, 1), th.wallAlt); }
                    BlockPos b = spot(x, w + (w > 0 ? 2 : -2), up + 1);
                    p.set(b, Blocks.TARGET);
                    g.switches.add(b);
                }
            }
            case RIEGEL -> gate(g);
            case ABZWEIG -> {
                // Zwei Wege: links Gegner und Beute, rechts Huerden
                for (int x = g.x + 5; x < g.end() - 4; x++) for (int k = 1; k <= 6; k++) p.set(spot(x, 0, k), k == 3 && x % 6 == 0 ? th.light : p.wall());
                p.set(spot(g.x + 4, -2, 1), Blocks.REDSTONE_BLOCK);
                p.set(spot(g.x + 4, 2, 1), Blocks.EMERALD_BLOCK);
                for (int u = 8; u < LEN - 5; u += 4) {
                    if (!level(g.x + u)) continue;
                    boolean two = u % 8 == 0;
                    for (int w = 1; w <= HALF; w++) {
                        p.set(spot(g.x + u, w, 1), th.wallAlt);
                        if (two && w != 1 + (u / 4) % HALF && w != 2 + (u / 4) % HALF) p.set(spot(g.x + u, w, 2), p.wall());
                    }
                }
                p.set(spot(g.x + 6, -4, 5), th.light);
            }
            default -> {
                for (int i = 0; i < 5; i++) { int x = g.x + 5 + i * 5, w = r.nextInt(11) - 5; for (int k = 1; k <= 2; k++) p.set(spot(x, w, k), k == 2 ? th.accent : p.wall()); }
            }
        }
        if (g.kind == Kind.SPRUNG || g.kind == Kind.BRUECKE) for (int w = -HALF; w <= HALF; w++) { p.set(spot(g.x + 3, w, 0), th.wallAlt); p.set(spot(g.end() - 4, w, 0), th.wallAlt); }
    }

    /** Eine Bahn Sprungsteine: Luecke hoechstens 3 (aufwaerts 2), seitlich hoechstens 1 Versatz am Rand. */
    private void stones(Seg g, int lane) {
        int size = tier() >= 6 ? 1 : tier() >= 3 ? 2 : 3, x = g.x + 3, z = cz(g.x + 3) + lane;
        int y = h(x);
        List<BlockPos> path = new ArrayList<>();
        while (true) {
            int left = g.end() - 4 - x;
            if (left <= 3) break;
            int gp = 2 + (r.nextInt(3) < (tier() >= 2 ? 2 : 1) ? 1 : 0);
            int nx = x + gp + 1;
            int dy = r.nextInt(3) - 1;
            // Zum Ende hin auf die Hoehe des Absatzes zurueck
            int goal = h(g.end() - 4);
            if (y - goal >= 2) dy = -1;
            if (y - goal <= -2 || left < 14 && y < goal) dy = 1;
            else if (left < 14 && y > goal) dy = -1;
            if (dy > 0 && gp > 2) { gp = 2; nx = x + 3; }
            if (nx + size - 1 > g.end() - 6) break;
            int shift = size == 3 ? r.nextInt(5) - 2 : r.nextInt(3) - 1;
            // Die Bahn folgt der Schlucht, seitlich hoechstens so viel, wie ein Sprung hergibt
            int room = size == 3 ? 1 : 2, mid = cz(nx) + lane, nz = Math.max(mid - room, Math.min(mid + room, z + shift));
            nz = Math.max(z - 2, Math.min(z + 2, nz));
            y += dy;
            for (int a = 0; a < size; a++) for (int b = 0; b < size; b++) {
                BlockPos q = new BlockPos(nx + a, y, nz + b - size / 2);
                p.set(q, a == 0 && b == size / 2 ? th.floorAlt : th.wallAlt);
                path.add(q);
            }
            p.light(nx, y + 3, nz, 13);
            x = nx + size - 1;
            z = nz;
        }
        // Letzter Stein dicht am Absatz
        int gp = g.end() - 4 - x - 1;
        if (gp > 2 || y < h(g.end() - 4) - 1) {
            int nx = Math.min(g.end() - 6, x + 3);
            y += Integer.compare(h(g.end() - 4), y);
            BlockPos q = new BlockPos(nx, y, z);
            p.set(q, th.wallAlt);
            path.add(q);
            int far = g.end() - 4 - nx - 1;
            if (far > 2) { BlockPos q2 = new BlockPos(nx + 3, y + Integer.compare(h(g.end() - 4), y), z); p.set(q2, th.wallAlt); path.add(q2); }
        }
        g.paths.add(path);
    }

    /** Fallgitter quer am Ende des Abschnitts. */
    private void gate(Seg g) {
        int x = g.end() - 3;
        for (int w = -HALF; w <= HALF; w++) for (int k = 1; k <= 7; k++) {
            boolean frame = Math.abs(w) > 3 || k > 5;
            BlockPos b = spot(x, w, k);
            p.set(b, frame ? (k == 6 ? th.wallAlt : p.wall()) : Blocks.IRON_BARS);
            if (!frame) g.bars.add(b);
        }
        p.set(spot(x - 1, 4, 4), th.light);
        p.set(spot(x - 1, -4, 4), th.light);
    }

    private void arena(int dx) {
        for (int dz = -ARENA - 3; dz <= ARENA + 3; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d <= ARENA) {
                p.set(ax + dx, ay, az + dz, (int) d % 6 == 0 ? th.wallAlt : p.floor());
                p.set(ax + dx, ay - 1, az + dz, th.wall);
                if (Math.floorMod(dx, 8) == 0 && Math.floorMod(dz, 8) == 0) p.light(ax + dx, ay + 6, az + dz, 14);
            } else if (d <= ARENA + 3) {
                boolean mouth = dx < 0 && Math.abs(dz) <= HALF && Math.abs(dz) <= 3;
                for (int k = mouth ? 8 : 0; k <= 13; k++) p.set(ax + dx, ay + k, az + dz, k == 5 && dz % 4 == 0 ? th.light : k == 9 ? th.wallAlt : p.wall());
                if (mouth) { p.set(ax + dx, ay, az + dz, th.floorAlt); p.set(ax + dx, ay - 1, az + dz, th.wall); for (int k = 1; k < 8; k++) if (!l.getBlockState(new BlockPos(ax + dx, ay + k, az + dz)).isAir()) p.set(ax + dx, ay + k, az + dz, Blocks.AIR); }
            }
        }
    }

    private void arenaDeko() {
        // Uebergang: Schlauch bis zur Arena
        for (int x = xe; x <= ax - ARENA + 3; x++) for (int w = -3; w <= 3; w++) {
            p.set(x, ay, az + w, th.floorAlt);
            for (int k = 1; k <= 6; k++) if (!l.getBlockState(new BlockPos(x, ay + k, az + w)).isAir()) p.set(x, ay + k, az + w, Blocks.AIR);
        }
        p.disc(ax, ay, az, 3, () -> th.floorAlt);
        p.set(ax, ay, az, th.light);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8 + 0.2;
            int x = ax + (int) Math.round(Math.cos(a) * 22), z = az + (int) Math.round(Math.sin(a) * 22);
            p.pillar(x, ay + 1, ay + 6, z, () -> th.wallAlt);
            p.set(x, ay + 7, z, th.light);
        }
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    Vec3 entry(int i) { int x = segs.get(i).x + 1; return i == 0 ? new Vec3(x0 - 8.5, h(x0 - 9) + 1, cz(x0 - 9) + 0.5) : at(spot(x, 0, 1)); }
    private Vec3 lobby() { return new Vec3(ax + 0.5 - (ring - 4), ay + 1, az + 0.5); }

    @Override
    Vec3 start() {
        if (bossPhase) return lobby();
        for (int i = maxSeg; i >= 0; i--) if (in.players.isEmpty() || segs.get(i).x > wall + 8 || i == maxSeg && segs.get(i).x > wall + 3) return entry(i);
        // Der Anfang des Abschnitts ist schon verschlungen: zu dem, der vorn laeuft
        ServerPlayer lead = null;
        for (ServerPlayer q : l.getPlayers(q -> in.players.contains(q.getUUID()) && q.isAlive() && !q.isSpectator())) if (lead == null || q.getX() > lead.getX()) lead = q;
        if (lead != null && lead.onGround()) return lead.position();
        return entry(maxSeg);
    }
    @Override float startYaw() { return -90f; }
    @Override int span() { return segs.size() * LEN + 150; }
    @Override int minutes() { return 6 + segs.size() * 6 / 5; }
    @Override int emptySeconds() { return 60; }
    @Override String info() { return bossPhase ? "Endkampf" : "Abschnitt " + (maxSeg + 1) + "/" + segs.size(); }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < (bossPhase || q.getX() > xe ? ay : h(Math.max(x0 - 12, q.getBlockX()))) - 9; }
    @Override boolean deadlyFall() { return false; }
    @Override float fallDamage() { return 3f + tier(); }

    private int segAt(double x) { return Math.max(0, Math.min(segs.size() - 1, (int) Math.floor((x - x0) / LEN))); }

    /** Nach einem Sturz: vor die Sprungstrecke. */
    @Override Vec3 back(ServerPlayer q) {
        if (bossPhase) return lobby();
        // Ist die Wand schon ueber den Anfang des Abschnitts hinweg, nicht hinter sie setzen
        Vec3 e = entry(segAt(q.getX()));
        return e.x > wall + 8 ? e : start();
    }

    @Override
    void onJoin(ServerPlayer q) {
        boolean alone = true;
        for (UUID id : in.players) if (!id.equals(q.getUUID()) && l.getServer().getPlayerList().getPlayer(id) != null) alone = false;
        // Wer allein neu beginnt, bekommt wieder Vorsprung.
        if (alone && !bossPhase) { wall = Math.min(wall, segs.get(maxSeg).x - 30); pause = Tasks.tick + 60; }
    }

    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        if (bossPhase) { out.add("Endkampf"); return out; }
        out.add("Abschnitt " + (maxSeg + 1) + "/" + segs.size());
        out.add("Wand " + Math.max(0, (int) (q.getX() - wall)) + " m");
        Seg g = segs.get(segAt(q.getX()));
        if (g.kind == Kind.SCHALTER && !g.open) out.add("Schalter " + g.pressed + "/" + g.switches.size());
        if (g.kind == Kind.RIEGEL && g.entered && !g.open) out.add("Wächter " + g.guard.alive.size());
        return out;
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (over) return;
        build();
        restore();
        foes.update();
        if (bossPhase) { bossTick(inside); return; }
        double hind = 1e9;
        ServerPlayer lead = null;
        for (ServerPlayer q : inside) {
            if (q.isSpectator()) continue;
            hind = Math.min(hind, q.getX());
            if (lead == null || q.getX() > lead.getX()) lead = q;
        }
        if (lead == null) return;
        if (!run) {
            if (startAt == 0) startAt = Tasks.tick + 160;
            if (lead.getX() > x0 + 4 || Tasks.tick > startAt) {
                run = true;
                pause = Tasks.tick + 30;
                title(inside, "LAUF", ChatFormatting.DARK_RED, "");
                sound(inside, SoundEvents.WARDEN_ROAR, 1.5f, 0.5f);
            }
        }
        if (run && Tasks.tick >= pause) advance(hind);
        for (ServerPlayer q : inside) player(q, inside);
        segments(inside);
        drive(inside);
        if (age % 2 == 0) shade.move(this, new Vec3(wall - 1.6, h((int) wall) + 1, cz((int) wall) + 0.5), -90f, 0);
        mist(inside);
        if (lead.getX() > ax - ARENA + 4) arrive(inside);
    }

    /** Naechste Abschnitte entstehen, waehrend man laeuft. */
    private void build() {
        for (int i = 0; i < queues.size(); i++) {
            Deque<Runnable> q = queues.get(i);
            if (q.isEmpty()) continue;
            if (i > maxSeg + 4) break;
            q.poll().run();
            for (int k = 0; k < (i <= maxSeg + 1 ? 4 : 1) && !q.isEmpty(); k++) q.poll().run();
            break;
        }
    }

    private void advance(double hind) {
        double gap = hind - wall;
        double v = (0.105 + 0.005 * tier()) * (in.kind == Gate.Kind.TIMED ? 1.06 : 1);
        if (gap > 30) v *= Math.min(3, 1 + (gap - 30) / 16);
        else if (gap < 8) v *= 0.62;
        else if (gap < 16) v *= 0.8;
        Seg g = segs.get(segAt(hind));
        if (!g.open && (g.kind == Kind.SCHALTER || g.kind == Kind.RIEGEL) && hind < g.end() - 2 && gap < 34) v *= g.kind == Kind.RIEGEL ? 0.16 : 0.35;
        else if (g.kind == Kind.SPRUNG && gap < 30) v *= 0.8;
        // Wird vorne noch gebaut, wartet die Wand.
        if (maxSeg + 1 < queues.size() && !queues.get(maxSeg + 1).isEmpty()) v *= 0.3;
        wall = Math.min(wall + v, xe - 1);
    }

    private void player(ServerPlayer q, List<ServerPlayer> inside) {
        if (q.isSpectator()) return;
        int i = segAt(q.getX());
        if (i > maxSeg && q.getX() < xe) {
            maxSeg = i;
            xp(inside, 12, "Abschnitt");
            for (ServerPlayer v : inside) v.heal(v.getMaxHealth() * 0.12f);
            Msg.privateSound(q, SoundEvents.UI_TOAST_IN, 1f, 1.2f);
        }
        if (!q.isCreative() && q.getX() < wall + 0.2 && run) {
            Effects.burst(l, q.position().add(0, 1, 0), ParticleTypes.SQUID_INK, 40, 0.6, 0.1);
            q.hurtServer(l, l.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            return;
        }
        double gap = q.getX() - wall;
        int every = gap < 10 ? 8 : gap < 20 ? 14 : gap < 32 ? 26 : 0;
        if (run && every > 0 && age % every == 0) Msg.privateSound(q, SoundEvents.WARDEN_HEARTBEAT, 1.3f, gap < 10 ? 1.2f : 0.9f);
        if (run && gap < 7 && age % 20 == 0) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false));
        // Einstuerzende Bruecke
        BlockPos u = q.blockPosition().below();
        for (int w = -1; w <= 1; w++) {
            BlockPos b = u.offset(0, 0, w);
            if (!q.onGround() || !brittle.contains(b) || crumble.containsKey(b)) continue;
            crumble.put(b, Tasks.tick + 110);
            l.sendParticles(ParticleTypes.CRIT, b.getX() + 0.5, b.getY() + 1.1, b.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.03);
            if (w == 0) l.playSound(null, b, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8f, 0.7f);
            Tasks.later(Math.max(14, 26 - tier()), () -> {
                if (in.closed) return;
                p.live(b, Blocks.AIR.defaultBlockState());
                l.sendParticles(ParticleTypes.POOF, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
            });
        }
    }

    private void restore() {
        crumble.entrySet().removeIf(e -> {
            if (Tasks.tick < e.getValue()) return false;
            BlockPos b = e.getKey();
            p.live(b, (b.getZ() == cz(b.getX()) - 3 || b.getZ() == cz(b.getX()) + 3 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS).defaultBlockState());
            return true;
        });
    }

    private void segments(List<ServerPlayer> inside) {
        for (Seg g : segs) {
            if (g.i > maxSeg || g.i < maxSeg - 2) continue;
            if (!g.entered) {
                boolean in0 = false;
                for (ServerPlayer q : inside) if (q.getX() > g.x + 2) in0 = true;
                if (!in0) continue;
                g.entered = true;
                int extra = (players() - 1) * 2;
                switch (g.kind) {
                    case GEGNER -> { for (int i = 0; i < 4 + tier() / 2 + extra; i++) foes.add(foe(g, mob(), 8 + r.nextInt(18), r.nextInt(11) - 5, 0.6)); }
                    case ABZWEIG -> {
                        for (int i = 0; i < 3 + tier() / 3 + extra / 2; i++) foes.add(foe(g, mob(), 10 + i * 4 % 14, -2 - r.nextInt(5), 0.6));
                        BlockPos c = spot(g.end() - 6, -5, 1);
                        if (l.getBlockState(c).isAir()) chest(c, 0);
                    }
                    case RIEGEL -> {
                        g.guard = new Werkzeug.Troop(this);
                        g.guard.add(foes.add(foe(g, elite(), 20, 0, 0.55)));
                        for (int i = 0; i < 2 + tier() / 3 + extra; i++) g.guard.add(foes.add(foe(g, mob(), 16 + r.nextInt(8), r.nextInt(9) - 4, 0.6)));
                        if (g.i >= segs.size() / 2 && tier() >= 4) g.guard.add(foes.add(foe(g, elite(), 22, 3, 0.55)));
                    }
                    case LAUF -> { if (g.i > 0) for (int i = 0; i < 2 + tier() / 3; i++) foes.add(foe(g, mob(), 12 + r.nextInt(14), r.nextInt(9) - 4, 0.55)); }
                    default -> {}
                }
            }
            if (g.open || g.bars.isEmpty()) continue;
            if (g.kind == Kind.SCHALTER && age % 8 == 0) for (BlockPos b : g.switches) if (l.getBlockState(b).is(Blocks.TARGET)) l.sendParticles(ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 0.8, b.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.01);
            boolean done = g.kind == Kind.RIEGEL ? g.guard != null && g.guard.done() : g.pressed >= g.switches.size();
            if (done) open(g);
        }
    }

    private Mob foe(Seg g, String id, int u, int w, double extra) {
        BlockPos b = spot(g.x + Math.min(LEN - 5, u), w, 1);
        for (int k = 0; k < 4 && !l.getBlockState(b).getCollisionShape(l, b).isEmpty(); k++) b = b.above();
        return spawn(id, at(b), extra, 1);
    }

    private void open(Seg g) {
        g.open = true;
        for (BlockPos b : g.bars) p.live(b, Blocks.AIR.defaultBlockState());
        l.playSound(null, spot(g.end() - 3, 0, 2), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.7f);
        Effects.burst(l, at(spot(g.end() - 3, 0, 3)), ParticleTypes.END_ROD, 20, 1.5, 0.05);
    }

    /** Gegner, die die Wand erreicht, sind verloren; niemand bleibt in Gruben. */
    private void drive(List<ServerPlayer> inside) {
        if (age % 5 != 0) return;
        for (Mob m : foes.mobs()) {
            if (m.getX() < wall + 0.5) {
                Effects.burst(l, m.position().add(0, 1, 0), ParticleTypes.SQUID_INK, 14, 0.4, 0.05);
                for (Seg g : segs) if (g.guard != null) g.guard.alive.remove(m.getUUID());
                foes.drop(m);
                continue;
            }
            int x = m.getBlockX();
            if (x >= x0 && x < xe && (m.getY() < h(x) - 4 || m.getY() > h(x) + 12 || Math.abs(m.getZ() - cz(x)) > HALF + 2)) {
                Seg g = segs.get(segAt(x));
                for (Seg s : segs) if (s.guard != null && s.guard.alive.contains(m.getUUID())) g = s;
                BlockPos b = spot(g.x + (g.guard != null ? 20 : 2), 0, 1);
                m.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
                m.setDeltaMovement(Vec3.ZERO);
            }
            // Waechter verlassen ihr Tor nicht
            for (Seg g : segs) if (g.guard != null && !g.open && g.guard.alive.contains(m.getUUID()) && (x < g.x - 2 || x > g.end())) { BlockPos b = spot(g.x + 20, 0, 1); m.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5); }
        }
    }

    private void mist(List<ServerPlayer> inside) {
        if (age % 3 != 0 || !run) return;
        int y = h((int) wall), c = cz((int) wall);
        for (int k = 0; k < 14; k++) {
            double w = r.nextDouble() * 18 - 9, up = r.nextDouble() * 14;
            l.sendParticles(k % 3 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SQUID_INK, true, true, wall + 0.6, y + up, c + w, 1, 0.4, 0.3, 0.3, 0.02, net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
        }
        if (age % 45 == 0) l.playSound(null, new BlockPos((int) wall, y + 2, c), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
    }

    @Override
    public boolean touch(ServerPlayer q, BlockPos b, boolean hit) {
        if (over) return false;
        for (Seg g : segs) if (g.switches.contains(b)) {
            if (click.getOrDefault(q.getUUID(), 0L) > Tasks.tick) return true;
            click.put(q.getUUID(), Tasks.tick + 5);
            if (!l.getBlockState(b).is(Blocks.TARGET)) return true;
            p.live(b, Blocks.EMERALD_BLOCK.defaultBlockState());
            g.pressed++;
            l.playSound(null, b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.5f, 0.8f);
            return true;
        }
        return false;
    }

    // ── Endkampf ────────────────────────────────────────────────────────

    private void arrive(List<ServerPlayer> inside) {
        bossPhase = true;
        while (!queues.get(queues.size() - 1).isEmpty()) queues.get(queues.size() - 1).poll().run();
        for (ServerPlayer q : inside) if (q.getX() < ax - ARENA + 2) { Vec3 v = lobby(); q.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), -90f, 0, true); }
        foes.vanish();
        shade.discard();
        for (int w = -3; w <= 3; w++) for (int k = 1; k <= 8; k++) p.live(new BlockPos(ax - ARENA - 1, ay + k, az + w), Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
        title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        boss = new Werkzeug.Boss(this, th.boss, () -> new Vec3(ax + 0.5, ay + 1, az + 0.5), 1.0, 1.1);
        Tasks.later(50, () -> { if (!in.closed && !over) boss.spawn(); });
        shrinkAt = Tasks.tick + 400;
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        double d = Math.hypot(e.getX() - ax - 0.5, e.getZ() - az - 0.5);
        return d > ring + 0.5 || e.getY() < ay - 1 || e.getY() > ay + 14 ? new Vec3(ax + 0.5 + r.nextInt(5) - 2, ay + 1, az + 0.5 + r.nextInt(5) - 2) : null;
    }

    private void bossTick(List<ServerPlayer> inside) {
        Vec3 c = new Vec3(ax + 0.5, ay + 1, az + 0.5);
        if (Tasks.tick >= shrinkAt && ring > 10) {
            shrinkAt = Tasks.tick + Math.max(120, 260 - tier() * 12);
            ring -= 1;
            Block dark = Blocks.SCULK;
            for (int dx = -ARENA; dx <= ARENA; dx++) for (int dz = -ARENA; dz <= ARENA; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > ring && d <= ring + 2 + (ring > ARENA - 4 ? 4 : 0) && d <= ARENA) p.live(new BlockPos(ax + dx, ay, az + dz), dark.defaultBlockState());
            }
            sound(inside, SoundEvents.DEEPSLATE_BREAK, 1.2f, 0.5f);
        }
        if (age % 4 == 0) Effects.ring(l, c.add(0, 0.2 + (age % 16) * 0.12, 0), ring + 0.6, ParticleTypes.SQUID_INK, 70);
        if (age % 10 == 0) for (ServerPlayer q : inside) {
            if (q.isSpectator() || q.isCreative()) continue;
            double d = Math.hypot(q.getX() - c.x, q.getZ() - c.z);
            if (d > ARENA + 2) { Vec3 v = lobby(); q.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), q.getYRot(), 0, true); }
            else if (d > ring + 0.8) { hurt(q, 2 + rank.power * 0.9); push(q, c.subtract(q.position()).multiply(1, 0, 1).normalize().scale(0.35).add(0, 0.12, 0)); }
        }
        if (boss.dead()) { win(); return; }
        Mob m = boss.mob();
        if (m == null) return;
        if (age % 15 == 0) { Vec3 home = stray(m); if (home != null) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); } }
        Hazard.arena(l, c, Math.max(8, ring - 1), tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
    }

    private void win() {
        over = true;
        foes.vanish();
        chest(new BlockPos(ax - 4, ay + 1, az), 0);
        chest(new BlockPos(ax + 4, ay + 1, az), 0);
        in.finish(new BlockPos(ax, ay + 1, az - 6));
    }

    @Override void close() { shade.discard(); }
}
