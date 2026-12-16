package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Himmelsturm: hohler Turm ohne Zwischenboeden. Jede Etage ist eine andere
 * Sprungstrecke entlang der Innenwand, auf jedem Absatz liegt ein Kontrollpunkt.
 * Ganz oben wartet die Schatzkammer, keine Gegner.
 */
final class SkyTower extends Special {
    private static final int R = 13, STOREY = 20;
    enum Course { SPIRALE, BRUECHIG, TAKT, GLAUBE, SCHLEIM, LEITERN, SPROSSEN, NADEL, GRAT }

    private record Beat(BlockPos pos, boolean a) {}

    private final int cx, cz, y;
    private final int storeys;
    private final List<Course> courses = new ArrayList<>();
    private final List<BlockPos> pads = new ArrayList<>();
    final List<List<BlockPos>> paths = new ArrayList<>();
    private final List<BlockPos> fragile = new ArrayList<>();
    private final Map<BlockPos, Long> broken = new HashMap<>();
    private final List<Beat> beats = new ArrayList<>();
    private final List<BlockPos> faith = new ArrayList<>();
    private final Map<UUID, Integer> reached = new HashMap<>();
    private BlockPos goal;
    private int best;
    private boolean won;
    private VoidFloor pit;
    /** Etagen, deren Strecke geplant ist (Etage -> Strecke). */
    final Map<Integer, Laufband> bands = new HashMap<>();

    SkyTower(Instance in) {
        super(in);
        cx = o.getX() + 40;
        cz = o.getZ() + 40;
        y = o.getY() - 44;
        storeys = Math.min(10, (tier() == 0 ? 4 : 5) + tier() / 2 + (in.kind == Gate.Kind.PARKOUR ? 1 : 0));
        Course[] c = Course.values();
        List<Course> bag = new ArrayList<>();
        for (int i = 0; i < storeys; i++) {
            if (bag.isEmpty()) { bag.addAll(List.of(c)); java.util.Collections.shuffle(bag, new java.util.Random(r.nextLong())); }
            Course k = i == 0 ? Course.SPIRALE : bag.remove(0);
            // Ganz oben kreuzt die Bruecke zur Schatzkammer, dort bleibt es bei den einfachen Wegen
            if (i == storeys - 1 && k.ordinal() >= Course.SPROSSEN.ordinal()) k = Course.BRUECHIG;
            // Saeulen stuenden in den Flugbahnen der geplanten Etage darunter
            if (k == Course.LEITERN && i > 0 && courses.get(i - 1).ordinal() >= Course.SPROSSEN.ordinal()) k = Course.SPIRALE;
            courses.add(k);
        }
    }

    private int top() { return y + storeys * STOREY; }

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> p.disc(cx, y, cz, R, p::floor));
        jobs.add(() -> p.disc(cx, y - 1, cz, R, () -> th.wall));
        for (int h = 0; h <= storeys * STOREY + 4; h += 3) {
            int hh = h;
            jobs.add(() -> {
                for (int k = 0; k < 3; k++) {
                    int yy = y + hh + k, f = hh + k;
                    int n = R + 2;
                    for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d <= R || d > R + 1.2) continue;
                        double a = Math.atan2(dz, dx);
                        int seg = (int) Math.floor((a + Math.PI) / (Math.PI / 6));
                        boolean rib = f % STOREY < 2;
                        boolean glass = seg % 2 == 0 && f % STOREY > 3 && f % STOREY < STOREY - 2;
                        p.set(cx + dx, yy, cz + dz, rib ? th.wallAlt : glass ? Blocks.STAINED_GLASS.pick(DyeColor.byId((seg + f / STOREY * 3) % 16)) : p.wall());
                    }
                    if (f % 5 == 2) for (int i = 0; i < 6; i++) {
                        double a = Math.PI * 2 * i / 6 + f * 0.1;
                        p.light(cx + (int) Math.round(Math.cos(a) * 6), yy, cz + (int) Math.round(Math.sin(a) * 6), 13);
                    }
                }
            });
        }
        jobs.add(() -> {
            pads.add(new BlockPos(cx + 8, y, cz));
            // Fest bleiben: Einstieg, erster Absatz und der Weg dazwischen
            pit = new VoidFloor(l, th, r, tier(), y, 2, cx - R, cz - R, cx + R, cz + R,
                    (x, z) -> (x - cx) * (x - cx) + (z - cz) * (z - cz) <= R * R,
                    (x, z) -> Math.abs(z - cz) <= 2 && x >= cx - 9 && x <= cx + 11);
        });
        // Jede Etage fuer sich, geplante Strecken kosten etwas Rechenzeit
        double[] ang = {0};
        for (int s = 0; s < storeys; s++) { int ss = s; jobs.add(() -> ang[0] = storey(ss, ang[0])); }
        jobs.add(() -> {
            crown(ang[0]);
            headroom();
        });
        jobs.add(() -> {
            for (int i = 0; i < 16; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = R + 8 + r.nextInt(18);
                debris(new Vec3(cx + Math.cos(a) * d, y + r.nextInt(storeys * STOREY), cz + Math.sin(a) * d), r.nextBoolean() ? th.wall : th.light, 1f + r.nextFloat() * 3);
            }
        });
    }

    private BlockPos at(double a, double rad, int yy) {
        return new BlockPos(cx + (int) Math.round(Math.cos(a) * rad), yy, cz + (int) Math.round(Math.sin(a) * rad));
    }

    private static double gap(BlockPos a, BlockPos b) {
        int gx = Math.max(0, Math.abs(a.getX() - b.getX()) - 1), gz = Math.max(0, Math.abs(a.getZ() - b.getZ()) - 1);
        return Math.sqrt(gx * gx + gz * gz);
    }

    private static boolean jump(BlockPos a, BlockPos b, double flat) {
        int dy = b.getY() - a.getY();
        double g = gap(a, b);
        return dy <= 0 ? g <= flat : dy == 1 && g <= Math.min(2.6, flat);
    }

    /** Absatz (3x3) an der Innenwand mit Kontrollpunkt. */
    private BlockPos pad(double a, int yy, int index) {
        BlockPos c = at(a, 9.4, yy);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(c.offset(dx, 0, dz), th.floorAlt);
        p.set(c, th.light);
        return c;
    }

    /** Baut eine Etage; liefert den Winkel des naechsten Absatzes. */
    private double storey(int s, double a0) {
        Course k = courses.get(s);
        int y0 = y + s * STOREY, y1 = y0 + STOREY;
        BlockPos cur = s == 0 ? new BlockPos(cx + 8, y, cz) : pads.get(s);
        List<BlockPos> path = new ArrayList<>();
        path.add(cur);
        int hard = tier();
        double a = a0;
        int yy = cur.getY();
        int n = 0;
        if (k == Course.SPROSSEN || k == Course.NADEL || k == Course.GRAT) return geplant(s, k, cur, a0, y1);
        if (k == Course.LEITERN) {
            // Saeulen mit Leitern, dazwischen Spruenge
            while (yy < y1 - 1 && n++ < 20) {
                a += 0.36;
                BlockPos foot = at(a, 9, yy);
                for (int t = 0; t < 8 && (gap(cur, foot) > 2.9 || gap(cur, foot) < 1); t++) { a += gap(cur, foot) < 1 ? 0.06 : -0.05; foot = at(a, 9, yy); }
                int up = Math.min(5, y1 - yy);
                for (int h = 0; h <= up; h++) p.set(foot.above(h), h == up ? th.floorAlt : p.wall());
                // Leiter auf der Seite zum Spieler hin
                net.minecraft.core.Direction side = net.minecraft.core.Direction.getApproximateNearest(cur.getX() - foot.getX(), 0, cur.getZ() - foot.getZ());
                BlockPos lad = foot.relative(side);
                for (int h = 1; h <= up; h++) p.set(lad.above(h), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, side));
                p.set(lad, th.floor);
                path.add(lad);
                path.add(foot.above(up));
                cur = foot.above(up);
                yy = cur.getY();
            }
        } else {
            while (yy < y1 - 1 && n++ < 60) {
                boolean up = n % 2 == 1 || r.nextFloat() < 0.35f;
                int ny = yy + (up ? 1 : 0);
                double step = up ? 0.32 + Math.min(0.05, hard * 0.008) : 0.42 + Math.min(0.1, hard * 0.02);
                double rad = 8.5 + r.nextDouble() * 2;
                BlockPos nx = null;
                for (int t = 0; t < 14; t++) {
                    BlockPos c = at(a + step, rad, ny);
                    if (jump(cur, c, hard >= 5 ? 3.6 : hard >= 2 ? 3.3 : 3.0) && gap(cur, c) >= 1.4 && !belegt(c)) { nx = c; break; }
                    if (gap(cur, c) < 1.4) step += 0.03; else step -= 0.03;
                }
                // Ist dort die Flugbahn der Etage darunter, dann daran vorbei
                for (int t = 0; t < 60 && nx == null; t++) {
                    double st = 0.2 + r.nextDouble() * 0.4;
                    BlockPos c = at(a + st, 7.5 + r.nextDouble() * 3.5, ny);
                    if (jump(cur, c, hard >= 2 ? 3.3 : 3.0) && gap(cur, c) >= 1.4 && !belegt(c)) { nx = c; step = st; }
                }
                if (nx == null && n <= 4 && bands.containsKey(s - 1)) {
                    // Kein Platz fuer den einfachen Weg: auch diese Etage planen
                    for (int i = 1; i < path.size(); i++) { p.set(path.get(i), Blocks.AIR); fragile.remove(path.get(i)); faith.remove(path.get(i)); BlockPos w = path.get(i); beats.removeIf(b -> b.pos.equals(w)); }
                    courses.set(s, Course.SPROSSEN);
                    return geplant(s, Course.SPROSSEN, path.get(0), a0, y1);
                }
                if (nx == null) { step = 0.2; nx = at(a + step, 9, ny); }
                a += step;
                put(k, nx, n, hard);
                path.add(nx);
                cur = nx;
                yy = ny;
            }
        }
        // Abschluss: Absatz auf Hoehe y1
        double pa = a + 0.34;
        BlockPos c = at(pa, 9.4, y1);
        for (int t = 0; t < 10 && !nearPad(cur, c); t++) { pa -= 0.03; c = at(pa, 9.4, y1); }
        if (!nearPad(cur, c)) {
            // Zwischenstein zur Sicherheit
            BlockPos mid = new BlockPos((cur.getX() + c.getX()) / 2, Math.min(y1, cur.getY() + 1), (cur.getZ() + c.getZ()) / 2);
            p.set(mid, th.wall);
            path.add(mid);
        }
        BlockPos done = pad(pa, y1, s + 1);
        pads.add(done);
        path.add(done);
        paths.add(path);
        return pa;
    }

    /** Etage mit nachgerechneter Strecke: Leitern, Nadeloehr oder Grat. */
    private double geplant(int s, Course k, BlockPos cur, double a0, int y1) {
        Strecke.Auftrag o = new Strecke.Auftrag();
        o.th = th;
        o.seed = r.nextLong();
        o.stufe = Math.min(8, tier() + (in.kind == Gate.Kind.PARKOUR ? 1 : 0));
        o.pruefung = in.kind == Gate.Kind.PARKOUR;
        o.schritte = 8;
        o.steigen = true;
        o.zielY = y1;
        o.nur = k == Course.SPROSSEN ? Strecke.LEITERN : k == Course.NADEL ? Strecke.NADELTURM : Strecke.GRATTURM;
        int y0 = cur.getY();
        o.x0 = cx - R - 2; o.x1 = cx + R + 2; o.z0 = cz - R - 2; o.z1 = cz + R + 2;
        o.y0 = y0 - 5; o.y1 = y1 + 6;
        // Ueber den letzten Schritten der Etage darunter bleibt es frei
        java.util.Set<BlockPos> zu = new java.util.HashSet<>();
        for (List<BlockPos> l0 : paths) for (BlockPos b : l0) if (b.getY() > y0 - 8) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 0; h <= 4; h++) zu.add(b.offset(dx, h, dz));
        o.mauer = (x, y, z) -> Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)) > R;
        o.frei = (x, y, z) -> { double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)); return d > 4.5 && d <= 12.3 && !zu.contains(new BlockPos(x, y, z)) && y >= (s == 0 ? y0 + 1 : y0 - 2) && y <= y1 + 2; };
        o.unten = (x, z) -> y0 - 1;
        o.oben = (x, z) -> y1;
        BlockPos[] start = new BlockPos[9];
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) start[n++] = cur.offset(dx, 0, dz);
        o.start = start;
        // Der Absatz davor muss griffig sein
        for (BlockPos b : start) if (s > 0) p.set(b, b.equals(cur) ? Strecke.lampe(th) : Strecke.tritte(th)[0]);
        else if (!Sprung.form(l.getBlockState(b)).ganz()) p.set(b, Strecke.tritte(th)[0]);
        o.blick = net.minecraft.core.Direction.SOUTH;
        double w0 = Math.atan2(cur.getZ() - cz, cur.getX() - cx);
        for (int i = 1; i <= 60; i++) { double w = w0 + i * .45, rad = 8 + r.nextDouble() * 2; o.marken.add(new double[]{cx + .5 + Math.cos(w) * rad, cz + .5 + Math.sin(w) * rad}); }
        Laufband b = new Laufband(o);
        b.streng = false;
        Strecke q = b.strecke();
        b.setzen(p);
        bands.put(s, b);
        List<BlockPos> path = new ArrayList<>();
        for (Strecke.Punkt t : q.punkte) path.add(t.zellen[t.zellen.length / 2]);
        paths.add(path);
        BlockPos[] z = b.ziel().zellen;
        BlockPos done = z[z.length / 2];
        pads.add(done);
        return Math.atan2(done.getZ() - cz, done.getX() - cx);
    }

    /** Liegt hier die Flugbahn einer geplanten Etage? */
    private boolean belegt(BlockPos b) {
        for (Laufband t : bands.values()) {
            if (t.strecke().haelt(b)) return true;
            // Auch der Kopf braucht Platz, hier und auf dem Weg dorthin
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 0; h <= 3; h++) if (t.strecke().bau.containsKey(b.offset(dx, h, dz))) return true;
        }
        return false;
    }

    private static boolean nearPad(BlockPos cur, BlockPos pad) {
        int ex = Math.max(0, Math.abs(pad.getX() - cur.getX()) - 2), ez = Math.max(0, Math.abs(pad.getZ() - cur.getZ()) - 2);
        return pad.getY() - cur.getY() <= 1 && Math.sqrt(ex * ex + ez * ez) <= 2.2;
    }

    private void put(Course k, BlockPos b, int n, int hard) {
        Block main = n % 3 == 0 ? th.wallAlt : th.wall;
        switch (k) {
            case BRUECHIG -> {
                if (n % 6 != 0) { p.set(b, Blocks.AMETHYST_BLOCK); fragile.add(b); } else p.set(b, main);
            }
            case TAKT -> {
                if (n % 5 == 0) p.set(b, main);
                else { boolean g = n % 2 == 1; beats.add(new Beat(b, g)); p.set(b, beatBlock(g)); }
            }
            case GLAUBE -> {
                if (n % 5 == 0) p.set(b, main);
                else { p.set(b, Blocks.BARRIER); faith.add(b); }
            }
            case SCHLEIM -> p.set(b, n % 4 == 2 ? Blocks.SLIME_BLOCK : n % 4 == 0 ? Blocks.PACKED_ICE : main);
            default -> {
                p.set(b, main);
            }
        }
        if (n % 6 == 0) p.light(b.getX(), b.getY() + 3, b.getZ(), 13);
    }

    /** Kopffreiheit ueber jedem Schritt: was nicht selbst Schritt ist, kommt weg. */
    private void headroom() {
        java.util.Set<BlockPos> keep = new java.util.HashSet<>();
        for (List<BlockPos> l0 : paths) keep.addAll(l0);
        // Geplante Etagen haben ihre Kopffreiheit schon; dort gehoeren Decken und Pfosten dazu
        for (int s = 0; s < paths.size(); s++) if (bands.containsKey(s)) for (BlockPos b : bands.get(s).strecke().bau.keySet()) keep.add(b);
        for (int s = 0; s < paths.size(); s++) if (!bands.containsKey(s)) for (BlockPos b : paths.get(s)) for (int h = 1; h <= 3; h++) {
            BlockPos q = b.above(h);
            BlockState st = l.getBlockState(q);
            if (keep.contains(q) || st.isAir() || st.is(Blocks.LADDER) || st.is(Blocks.LIGHT) || st.is(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE)) continue;
            boolean column = false; // Saeule mit Leiter daneben gehoert zur Strecke
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) if (l.getBlockState(q.relative(d)).is(Blocks.LADDER)) column = true;
            if (!column) p.set(q, Blocks.AIR);
        }
    }

    private static Block beatBlock(boolean a) { return Blocks.CONCRETE.pick(a ? DyeColor.RED : DyeColor.LIGHT_BLUE); }

    private void crown(double a) {
        int yy = top();
        BlockPos pad = pads.get(pads.size() - 1);
        // Bruecke vom letzten Absatz zur Schatzkammer in der Mitte
        p.disc(cx, yy, cz, 5, () -> r.nextFloat() < 0.3f ? th.floorAlt : th.floor);
        int n = 12;
        for (int i = 0; i <= n; i++) {
            int x = (int) Math.round(pad.getX() + (cx - pad.getX()) * i / (double) n), z = (int) Math.round(pad.getZ() + (cz - pad.getZ()) * i / (double) n);
            p.set(x, yy, z, th.floorAlt);
        }
        for (int i = 0; i < 8; i++) {
            double b = Math.PI * 2 * i / 8;
            int x = cx + (int) Math.round(Math.cos(b) * 4), z = cz + (int) Math.round(Math.sin(b) * 4);
            if (Math.abs(x - pad.getX()) + Math.abs(z - pad.getZ()) < 4) continue;
            p.pillar(x, yy + 1, yy + 3, z, () -> th.wallAlt);
            p.set(x, yy + 4, z, th.light);
        }
        goal = new BlockPos(cx, yy + 1, cz);
        p.set(goal, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
    }

    @Override Vec3 start() { return new Vec3(cx - 5.5, y + 1, cz + 0.5); }
    @Override float startYaw() { return -90f; }
    @Override int minutes() { return 6 + storeys * 3 + bands.size() * 3; }
    @Override String info() { return "Etage " + best + "/" + storeys; }
    @Override float fallDamage() { return 1f + tier() * 0.3f; }
    /** Nach dem Tod beginnt der Aufstieg von unten. */
    @Override void onFall(ServerPlayer q) { reached.remove(q.getUUID()); for (Laufband b : bands.values()) b.vergessen(q.getUUID()); }

    private BlockPos checkpoint(ServerPlayer q) {
        int i = reached.getOrDefault(q.getUUID(), 0);
        return i <= 0 || i >= pads.size() ? null : pads.get(i);
    }

    @Override
    boolean fallen(ServerPlayer q) {
        return q.getY() < y - 10;
    }

    @Override VoidFloor pit(ServerPlayer q) { return pit; }
    @Override boolean pitWalkable() { return true; }
    @Override boolean jumpArea(ServerPlayer q) { return !won; }
    @Override void close() { for (Laufband b : bands.values()) b.schliessen(); }

    @Override
    Vec3 back(ServerPlayer q) {
        BlockPos c = checkpoint(q);
        // In einer geplanten Etage zaehlen auch die Absaetze unterwegs
        Laufband b = bands.get(reached.getOrDefault(q.getUUID(), 0));
        Vec3 v = b == null ? null : b.zurueck(q);
        if (v != null) return v;
        return c == null ? start() : Special.at(c.above());
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (won) return;
        if (pit != null) pit.tick();
        for (ServerPlayer q : inside) {
            BlockPos b = q.blockPosition(), u = b.below();
            int i = reached.getOrDefault(q.getUUID(), 0);
            for (int k = i + 1; k < pads.size(); k++) {
                BlockPos c = pads.get(k);
                if (Math.abs(b.getX() - c.getX()) <= 1 && Math.abs(b.getZ() - c.getZ()) <= 1 && b.getY() >= c.getY() + 1 && b.getY() <= c.getY() + 2) {
                    reached.put(q.getUUID(), k);
                    if (k > best) { best = k; xp(inside, 14, "Etage"); }
                    Msg.title(q, Msg.t(k >= storeys ? "Spitze erreicht" : "Etage " + k, ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Msg.t(k >= storeys ? "" : name(courses.get(k)), ChatFormatting.GRAY), 5, 40, 10);
                    Msg.privateSound(q, SoundEvents.UI_TOAST_IN, 1f, 1.2f);
                    Effects.ring(l, Special.at(c).add(0, 1, 0), 1.6, ParticleTypes.END_ROD, 24);
                    q.heal(4);
                }
            }
            if (fragile.contains(u) && !broken.containsKey(u)) {
                broken.put(u, Tasks.tick + 100);
                l.playSound(null, u, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 0.6f);
                Effects.burst(l, Vec3.atCenterOf(u), ParticleTypes.CRIT, 10, 0.3, 0.05);
                Tasks.later(14, () -> { if (!in.closed) p.live(u, Blocks.AIR.defaultBlockState()); });
            }
            if (goal != null && b.equals(goal)) { win(inside); return; }
        }
        broken.entrySet().removeIf(e -> {
            if (Tasks.tick < e.getValue()) return false;
            p.live(e.getKey(), Blocks.AMETHYST_BLOCK.defaultBlockState());
            return true;
        });
        beat();
        for (var e : bands.entrySet()) {
            int lo = y + e.getKey() * STOREY - 6, hi = y + (e.getKey() + 1) * STOREY + 5;
            List<ServerPlayer> hier = new ArrayList<>();
            for (ServerPlayer q : inside) if (q.getY() >= lo && q.getY() <= hi) hier.add(q);
            if (!hier.isEmpty()) e.getValue().tick(l, hier, th, start(), () -> in.closed);
        }
        if (age % 5 == 0) for (BlockPos f : faith) for (ServerPlayer q : inside) if (q.position().distanceToSqr(Vec3.atCenterOf(f)) < 100) { l.sendParticles(ParticleTypes.GLOW, f.getX() + 0.5, f.getY() + 1.05, f.getZ() + 0.5, 2, 0.3, 0, 0.3, 0); break; }
        // Boeen in hohen Raengen: sichtbar angekuendigt
        if (tier() >= 5 && age % 260 == 200 && !inside.isEmpty()) {
            double w = r.nextDouble() * Math.PI * 2;
            bar(inside, Msg.t("Eine Böe zieht auf ...", ChatFormatting.WHITE));
            sound(inside, SoundEvents.ELYTRA_FLYING, 0.3f, 1.6f);
            Tasks.later(40, () -> {
                if (in.closed) return;
                for (ServerPlayer q : inside) if (!q.isShiftKeyDown()) push(q, q.getDeltaMovement().add(Math.cos(w) * 0.35, 0.05, Math.sin(w) * 0.35));
                for (ServerPlayer q : inside) l.sendParticles(ParticleTypes.CLOUD, q.getX(), q.getY() + 1, q.getZ(), 20, 1, 1, 1, 0.1);
            });
        }
    }

    private static String name(Course c) {
        return switch (c) {
            case SPIRALE -> "Die Spirale"; case BRUECHIG -> "Brüchiger Kristall"; case TAKT -> "Rot und Blau im Takt";
            case GLAUBE -> "Pfad des Glaubens"; case SCHLEIM -> "Glatt und federnd"; case LEITERN -> "Die Säulen";
            case SPROSSEN -> "Sprosse um Sprosse"; case NADEL -> "Das Nadelöhr"; case GRAT -> "Auf Messers Schneide";
        };
    }

    /** Takt-Platten: rote und blaue wechseln sich ab, vorher blinken sie weiss. */
    private void beat() {
        if (beats.isEmpty()) return;
        int period = Math.max(50, 80 - tier() * 3);
        long t = age % (period * 2L);
        boolean aOn = t < period;
        long in0 = t % period;
        if (in0 == 0) {
            for (Beat b : beats) p.live(b.pos, (b.a == aOn ? beatBlock(b.a) : Blocks.AIR).defaultBlockState());
            if (!beats.isEmpty()) l.playSound(null, beats.get(0).pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 2f, aOn ? 1f : 1.4f);
        } else if (in0 == period - 14) {
            BlockState warn = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
            for (Beat b : beats) if (b.a == aOn) p.live(b.pos, warn);
        } else if (in0 == period - 18) {
            // Die andere Farbe erscheint kurz vorher, so gibt es immer einen Weg
            for (Beat b : beats) if (b.a != aOn) p.live(b.pos, beatBlock(b.a).defaultBlockState());
        }
    }

    private void win(List<ServerPlayer> inside) {
        won = true;
        p.live(goal, Blocks.AIR.defaultBlockState());
        for (int i = 0; i < 2 + tier() / 3; i++) {
            double a = Math.PI * 2 * i / (2 + tier() / 3.0);
            chest(new BlockPos(cx + (int) Math.round(Math.cos(a) * 2.6), top() + 1, cz + (int) Math.round(Math.sin(a) * 2.6)), 0);
        }
        title(inside, "SPITZE ERREICHT", ChatFormatting.GOLD, "");
        beam(Special.at(goal), ParticleTypes.END_ROD, 24);
        in.finish(new BlockPos(cx, top() + 1, cz - 4));
    }
}
