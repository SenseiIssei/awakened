package dev.awakened.server.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vanilla-Bewegung zum Nachrechnen: Laufen, Sprint-Sprung, Leitern, Kollision
 * mit echten Blockformen. Dazu ein "Mensch", der jeden Sprung mehrfach mit
 * Fehlern versucht. Dieselbe Rechnung steht in tools/sprung.py; dort entstehen
 * auch die Tabellen.
 */
final class Sprung {
    private Sprung() {}

    // ── Tabellen aus tools/sprung.py ────────────────────────────────────

    /** Groesste Luecke Block zu Block ohne Anlauf, je Hoehenunterschied -3 bis +1 und seitlichem Versatz 0 bis 2. */
    private static final int[][] LUECKE = {{4, 4, 4}, {4, 4, 4}, {4, 4, 3}, {3, 3, 3}, {2, 2, 2}};
    /** Block zu Leiter: groesste Luecke je unterster Sprosse (Fusshoehe = 1), Stellen -2 bis +2. */
    private static final int[] LEITER_VORN = {4, 4, 3, 3, 2};
    /** Seitlich stehende Leiter (man fliegt daran vorbei): groesste Luecke, Stellen wie oben. */
    private static final int[] LEITER_QUER = {4, 4, 3, 3, 2};
    /** Leiter zu Leiter gegenueber: unterste Zielsprosse liegt mindestens so viele Sprossen unter der obersten Startsprosse. */
    static final int[] GEGENUEBER = {0, 2, 5};
    /** Leiter zu Leiter an derselben Wand: dasselbe je Wandbloecke dazwischen. */
    static final int[] QUER = {0, 3, 5};
    /** Leiter um die Ecke: 2 = schwer (53 %), 3 = mittel (83 %), 4 = leicht (93 %). */
    static final int ECKE_SCHWER = 2, ECKE_LEICHT = 4;
    /** Einzelne Sprossen an einer Wand: {seitlich, hoch, Anteil}. */
    static final int[][] SPROSSEN = {{1, 1, 98}, {1, 2, 97}, {2, 2, 95}, {2, 1, 83}, {2, 0, 100}, {3, 1, 100}, {3, 2, 85}, {3, 0, 78}, {4, 0, 97}, {4, 1, 65}};
    /** Neo: {Pfostentiefe, Anlauf, Landung tiefer, Luft hinter dem Pfosten, Anteil}. */
    static final int[][] NEO = {{1, 2, 0, 0, 85}, {1, 2, 1, 0, 96}, {1, 2, 2, 0, 99}, {1, 1, 0, 0, 62}, {1, 1, 1, 0, 77}, {1, 3, 0, 0, 68}};
    static final int[][] NEO2 = {{2, 2, 2, 0, 83}, {2, 2, 1, 0, 64}, {2, 1, 2, 0, 53}, {2, 3, 2, 0, 59}, {2, 3, 1, 0, 49}};
    /** Neo auf eine Leiter: {Art (0 Rueckseite des Pfostens, 1 Saeule dahinter), unterste Sprosse gegen die Fuesse, Luft dahinter, Anteil}. */
    static final int[][] NEOLEITER = {{0, -3, 0, 95}, {0, -2, 0, 74}, {0, -1, 0, 51}, {1, -2, 1, 92}, {1, -1, 1, 77}, {1, -1, 0, 51}};
    /** Schleim: {Fall, Luecke, hinauf, Luecke}. */
    static final int[][] SCHLEIM = {{2, 1, 1, 1}, {3, 2, 2, 1}, {4, 2, 3, 1}};
    /** So oft muss ein Sprung je Stufe gelingen (Anteil der Versuche). */
    static final double[] QUOTE = {.93, .90, .85, .78, .66, .56, .47, .41, .36};
    /** Und so oft ein ganzer Abschnitt zwischen zwei Kontrollpunkten. */
    static final double[] ABSCHNITT = {.62, .55, .45, .36, .27, .2, .16, .13, .11};

    static int luecke(int dy, int seit) { return dy > 1 ? -1 : LUECKE[Math.max(0, dy + 3)][Math.min(2, Math.abs(seit))]; }
    static int leiterVorn(int unten) { return unten > 2 ? -1 : LEITER_VORN[Math.max(0, unten + 2)]; }
    static int leiterQuer(int unten) { return unten > 2 ? -1 : LEITER_QUER[Math.max(0, unten + 2)]; }

    /** Abstand zweier Trittflaechen hoechstens, je Hoehenunterschied (Tabelle LUECKE, seitlich gerundet). */
    static double weite(double dy) { return dy > 1.26 ? -1 : dy > .6 ? 2.3 : dy > .01 ? 3.0 : dy > -.6 ? 3.3 : 4.3; }

    /** Abstand von der Trittflaeche zur Leiterzelle hoechstens; u = unterste Sprosse gegen die Fuesse. */
    static double leiterWeite(double u) { return u > 1.3 ? -1 : u > .3 ? 2.3 : u > -1.5 ? 3.3 : 4.3; }

    private static double abstand(double[] a, double[] b) {
        double gx = Math.max(0, Math.max(b[0] - a[3], a[0] - b[3])), gz = Math.max(0, Math.max(b[2] - a[5], a[2] - b[5]));
        return Math.hypot(gx, gz);
    }

    /** Liesse sich b von a aus geometrisch erreichen (egal was dazwischen steht)? */
    static boolean nahe(Ort a, Ort b) {
        if (a.leiter != null) return false;
        if (b.leiter == null) {
            double dy = b.hoch - a.hoch;
            return dy > -3 && abstand(a.box, b.box) <= weite(dy);
        }
        double u = b.unten() - a.hoch;
        return b.oben() >= a.hoch - 2 && abstand(a.box, kasten(b.leiter[0])) <= leiterWeite(u);
    }

    private static double[] kasten(BlockPos c) { return new double[]{c.getX(), c.getY(), c.getZ(), c.getX() + 1, c.getY() + 1, c.getZ() + 1}; }

    /** Liegt dieser Schritt in den Tabellen? null = ja, sonst die Begruendung. */
    static String grenze(Ort a, Ort b, Strecke.Punkt p) {
        if (p.schleim != null) {
            int fall = (int) Math.round(a.hoch) - p.schleim.getY() - 1, rauf = (int) Math.round(b.hoch) - p.schleim.getY() - 1;
            for (int[] m : SCHLEIM) if (m[0] == fall && m[2] == rauf && abstand(a.box, kasten(p.schleim)) <= m[1] + .01 && abstand(kasten(p.schleim), b.box) <= m[3] + .01) return null;
            return "Schleim " + fall + "/" + rauf;
        }
        if (a.leiter == null && b.leiter == null) {
            double d = abstand(a.box, b.box), dy = b.hoch - a.hoch, lang = Math.max(a.box[3] - a.box[0], a.box[5] - a.box[2]);
            double lim = p.art == Strecke.Elem.EIS && lang >= 4 && dy < .1 ? 4.05 : weite(dy);
            return d <= lim ? null : "Luecke " + Math.round(d * 10) / 10.0 + " bei Hoehe " + Math.round(dy * 10) / 10.0;
        }
        if (a.leiter == null) {
            double d = abstand(a.box, kasten(b.leiter[0])), u = b.unten() - a.hoch;
            return d <= leiterWeite(u) ? null : "Leiter zu weit " + Math.round(d * 10) / 10.0 + " bei Sprosse " + u;
        }
        int ax = a.leiter[0].getX(), az = a.leiter[0].getZ(), top = a.oben();
        if (b.leiter == null) {
            if (dran(a, b)) return null;
            double d = abstand(kasten(a.leiter[0]), b.box);
            return d <= 1.05 && b.hoch <= top - 1 + .01 ? null : "Leiter zu Block " + d;
        }
        int dx = b.leiter[0].getX() - ax, dz = b.leiter[0].getZ() - az, ov = top - b.unten();
        boolean xAchse = a.face >= 2;
        int laengs = Math.abs(xAchse ? dx : dz), quer = Math.abs(xAchse ? dz : dx);
        if (a.face == b.face && laengs == 0 && quer >= 2 && quer - 1 < QUER.length) return ov >= QUER[quer - 1] ? null : "Leiter quer " + (quer - 1) + " ueberlappt " + ov;
        if (a.face / 2 == b.face / 2 && a.face != b.face && quer <= 1 && laengs >= 2 && laengs - 1 < GEGENUEBER.length) return ov >= GEGENUEBER[laengs - 1] ? null : "Leiter gegenueber " + (laengs - 1) + " ueberlappt " + ov;
        if (a.face / 2 != b.face / 2 && laengs == 1 && quer == 1) return ov >= ECKE_SCHWER ? null : "Ecke ueberlappt " + ov;
        return "Leiter zu Leiter " + dx + "," + dz;
    }

    // ── Formen ──────────────────────────────────────────────────────────

    /** Kollisionsform einer Zelle (Boxen mit je 6 Werten). */
    static final class Form {
        static final Form LUFT = new Form(new double[0], -1, 0.6, 1, false);
        static final Form VOLL = new Form(new double[]{0, 0, 0, 1, 1, 1}, -1, 0.6, 1, false);
        final double[] b;
        /** Blickrichtung der Leiter: 0 -z, 1 +z, 2 -x, 3 +x; sonst -1. */
        final int leiter;
        final double reibung, tempo, hoch;
        final boolean schleim;

        Form(double[] b, int leiter, double reibung, double tempo, boolean schleim) {
            this.b = b;
            this.leiter = leiter;
            this.reibung = reibung;
            this.tempo = tempo;
            this.schleim = schleim;
            double h = 0;
            for (int i = 4; i < b.length; i += 6) h = Math.max(h, b[i]);
            hoch = h;
        }

        /** Ganzer, griffiger Block: darauf laeuft und springt es sich gewoehnlich. */
        boolean ganz() { return b.length == 6 && b[0] == 0 && b[1] == 0 && b[2] == 0 && b[3] == 1 && b[4] == 1 && b[5] == 1; }
    }

    private static final Map<BlockState, Form> FORMEN = new ConcurrentHashMap<>();

    static Form form(BlockState st) {
        if (st.isAir()) return Form.LUFT;
        return FORMEN.computeIfAbsent(st, s -> {
            VoxelShape v = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            List<AABB> l = v.toAabbs();
            double[] b = new double[l.size() * 6];
            for (int i = 0; i < l.size(); i++) {
                AABB a = l.get(i);
                b[i * 6] = a.minX; b[i * 6 + 1] = a.minY; b[i * 6 + 2] = a.minZ; b[i * 6 + 3] = a.maxX; b[i * 6 + 4] = a.maxY; b[i * 6 + 5] = a.maxZ;
            }
            int lt = s.is(Blocks.LADDER) ? seite(s.getValue(LadderBlock.FACING)) : -1;
            return new Form(b, lt, s.getBlock().getFriction(), s.getBlock().getSpeedFactor(), s.is(Blocks.SLIME_BLOCK));
        });
    }

    static int seite(Direction d) { return switch (d) { case NORTH -> 0; case SOUTH -> 1; case WEST -> 2; default -> 3; }; }
    static Direction richtung(int s) { return switch (s) { case 0 -> Direction.NORTH; case 1 -> Direction.SOUTH; case 2 -> Direction.WEST; default -> Direction.EAST; }; }

    /** Rechteckiger Ausschnitt der Welt. */
    static final class Feld {
        final int x0, y0, z0, nx, ny, nz;
        private final Form[] c;

        Feld(int x0, int y0, int z0, int x1, int y1, int z1) {
            this.x0 = x0; this.y0 = y0; this.z0 = z0;
            nx = x1 - x0 + 1; ny = y1 - y0 + 1; nz = z1 - z0 + 1;
            c = new Form[nx * ny * nz];
        }

        private int i(int x, int y, int z) {
            int a = x - x0, b = y - y0, d = z - z0;
            return a < 0 || b < 0 || d < 0 || a >= nx || b >= ny || d >= nz ? -1 : (a * nz + d) * ny + b;
        }

        Form get(int x, int y, int z) { int k = i(x, y, z); return k < 0 || c[k] == null ? Form.LUFT : c[k]; }
        void set(int x, int y, int z, Form f) { int k = i(x, y, z); if (k >= 0) c[k] = f; }
    }

    // ── Koerper ─────────────────────────────────────────────────────────

    private static final double W = 0.3, H = 1.8, EPS = 1e-7;

    private static int fl(double v) { return (int) Math.floor(v); }

    static final class Koerper {
        final Feld f;
        double x, y, z, vx, vy, vz;
        boolean boden = true, wand;
        private int pause;
        private final double[] bx = new double[6], m = new double[3], s = new double[3], g = new double[6];
        private double[] buf = new double[240];
        private int nb;

        Koerper(Feld f, double x, double y, double z) { this.f = f; this.x = x; this.y = y; this.z = z; }

        Form hier() { return f.get(fl(x), fl(y), fl(z)); }
        boolean klettert() { return hier().leiter >= 0; }

        private void boxen(double ax, double ay, double az, double ex, double ey, double ez) {
            nb = 0;
            int x1 = fl(ex), y1 = fl(ey), z1 = fl(ez);
            for (int i = fl(ax); i <= x1; i++) for (int k = fl(az); k <= z1; k++) for (int j = fl(ay) - 1; j <= y1; j++) {
                double[] b = f.get(i, j, k).b;
                for (int q = 0; q < b.length; q += 6) {
                    if (j + b[q + 4] < ay) continue;
                    if (nb + 6 > buf.length) buf = java.util.Arrays.copyOf(buf, buf.length * 2);
                    buf[nb++] = i + b[q]; buf[nb++] = j + b[q + 1]; buf[nb++] = k + b[q + 2];
                    buf[nb++] = i + b[q + 3]; buf[nb++] = j + b[q + 4]; buf[nb++] = k + b[q + 5];
                }
            }
        }

        private double achse(double[] b, int a, double d) {
            if (Math.abs(d) < EPS) return 0;
            int o1 = a == 0 ? 1 : 0, o2 = a == 2 ? 1 : 2;
            for (int q = 0; q < nb; q += 6) {
                if (b[o1 + 3] - EPS <= buf[q + o1] || b[o1] + EPS >= buf[q + o1 + 3] || b[o2 + 3] - EPS <= buf[q + o2] || b[o2] + EPS >= buf[q + o2 + 3]) continue;
                if (d > 0 && b[a + 3] <= buf[q + a] + EPS) d = Math.min(d, buf[q + a] - b[a + 3]);
                else if (d < 0 && b[a] >= buf[q + a + 3] - EPS) d = Math.max(d, buf[q + a + 3] - b[a]);
                if (Math.abs(d) < EPS) return 0;
            }
            return d;
        }

        private void fahren(double[] von, double dx, double dy, double dz, double[] out) {
            double[] b = von.clone();
            out[0] = out[1] = out[2] = 0;
            boolean zErst = Math.abs(dx) < Math.abs(dz);
            for (int n = 0; n < 3; n++) {
                int a = n == 0 ? 1 : (n == 1) == zErst ? 2 : 0;
                double v = achse(b, a, a == 0 ? dx : a == 1 ? dy : dz);
                out[a] = v;
                b[a] += v;
                b[a + 3] += v;
            }
        }

        private void stoss(double dx, double dy, double dz) {
            bx[0] = x - W; bx[1] = y; bx[2] = z - W; bx[3] = x + W; bx[4] = y + H; bx[5] = z + W;
            boxen(Math.min(bx[0], bx[0] + dx) - .01, Math.min(bx[1], bx[1] + dy) - .01, Math.min(bx[2], bx[2] + dz) - .01,
                    Math.max(bx[3], bx[3] + dx) + .01, Math.max(bx[4], bx[4] + dy) + .61, Math.max(bx[5], bx[5] + dz) + .01);
            if (nb == 0) { m[0] = dx; m[1] = dy; m[2] = dz; return; }
            fahren(bx, dx, dy, dz, m);
            boolean auf = m[1] != dy && dy < 0;
            if ((auf || boden) && (m[0] != dx || m[2] != dz)) {
                System.arraycopy(bx, 0, g, 0, 6);
                if (auf) { g[1] += m[1]; g[4] += m[1]; }
                // Stufe bis 0,6: alle Boxkanten der Hoehe nach
                double letzte = -1;
                while (true) {
                    double h = 9;
                    for (int q = 0; q < nb; q += 6) for (int e = 1; e <= 4; e += 3) {
                        double v = buf[q + e] - g[1];
                        if (v > letzte + 1e-9 && v >= 0 && v <= 0.6 && v < h) h = v;
                    }
                    if (h > 1) break;
                    letzte = h;
                    if (h == m[1]) continue;
                    fahren(g, dx, h, dz, s);
                    if (s[0] * s[0] + s[2] * s[2] > m[0] * m[0] + m[2] * m[2] + 1e-12) {
                        m[0] = s[0];
                        m[1] = s[1] + g[1] - bx[1];
                        m[2] = s[2];
                        break;
                    }
                }
            }
        }

        void tick(double yaw, double vor, boolean sprung, boolean sprint, boolean schleich) {
            if (pause > 0) pause--;
            if (vx * vx + vz * vz < 9e-6) vx = vz = 0;
            if (Math.abs(vy) < 0.003) vy = 0;
            double si = Math.sin(Math.toRadians(yaw)), co = Math.cos(Math.toRadians(yaw));
            if (sprung) {
                if (boden && pause == 0) {
                    vy = Math.max(0.42, vy);
                    if (sprint) { vx -= si * 0.2; vz += co * 0.2; }
                    pause = 10;
                }
            } else pause = 0;
            double fr = boden ? f.get(fl(x), fl(y - 0.500001), fl(z)).reibung : 1;
            double tempo = boden ? (sprint ? 0.13 : 0.1) * (fr > 0.6001 ? 0.21600002 / (fr * fr * fr) : 1) : sprint ? 0.026 : 0.02;
            double v = vor * 0.98 * (schleich ? 0.3 : 1) * tempo;
            vx -= si * v;
            vz += co * v;
            if (klettert()) {
                vx = Math.max(-.15, Math.min(.15, vx));
                vz = Math.max(-.15, Math.min(.15, vz));
                vy = Math.max(-.15, vy);
                if (vy < 0 && schleich) vy = 0;
            }
            stoss(vx, vy, vz);
            x += m[0]; y += m[1]; z += m[2];
            boolean kx = Math.abs(vx - m[0]) > 1e-5, kz = Math.abs(vz - m[2]) > 1e-5, ky = vy != m[1];
            wand = kx || kz;
            boden = ky && vy < 0;
            boolean feder = boden && f.get(fl(x), fl(y - 0.2), fl(z)).schleim;
            if (kx) vx = 0;
            if (kz) vz = 0;
            if (ky) {
                if (feder && -vy > 0.08 && !schleich) { double t = m[1] / vy; vy = (t * 0.08 - vy) * (1 + t * (0.98 - 1)); }
                else vy = 0;
            }
            double sf = hier().tempo;
            if (sf == 1) sf = f.get(fl(x), fl(y - 0.500001), fl(z)).tempo;
            vx *= sf;
            vz *= sf;
            if ((wand || sprung) && klettert()) vy = 0.2;
            vy = (vy - 0.08) * 0.98;
            vx *= fr * 0.91;
            vz *= fr * 0.91;
            if (feder && Math.abs(vy) < 0.1 && !schleich) { double q = 0.4 + Math.abs(vy) * 0.2; vx *= q; vz *= q; }
        }
    }

    // ── Ziele ───────────────────────────────────────────────────────────

    /** Trittflaeche (Box, Oberkante box[4]) oder Leiterzellen. */
    static final class Ort {
        final double[] box;
        final BlockPos[] leiter;
        final int face;
        double px, pz;
        final double hoch;

        private Ort(double[] box, BlockPos[] leiter, int face) {
            this.box = box;
            this.leiter = leiter;
            this.face = face;
            if (box != null) {
                px = (box[0] + box[3]) / 2;
                pz = (box[2] + box[5]) / 2;
                hoch = box[4];
            } else {
                int lo = Integer.MAX_VALUE;
                for (BlockPos b : leiter) lo = Math.min(lo, b.getY());
                px = leiter[0].getX() + .5 - ox(face) * 0.2;
                pz = leiter[0].getZ() + .5 - oz(face) * 0.2;
                hoch = lo + .5;
            }
        }

        static Ort tritt(double[] box) { return new Ort(box, null, -1); }
        static Ort leiter(BlockPos[] z, int face) { return new Ort(null, z, face); }

        boolean drin(double x, double y, double z) {
            int a = fl(x), b = fl(y), d = fl(z);
            for (BlockPos q : leiter) if (q.getX() == a && q.getY() == b && q.getZ() == d) return true;
            return false;
        }

        boolean da(Koerper k) {
            if (leiter != null) return drin(k.x, k.y, k.z);
            return k.boden && Math.abs(k.y - box[4]) < .01 && k.x > box[0] - W && k.x < box[3] + W && k.z > box[2] - W && k.z < box[5] + W;
        }

        int oben() { int h = Integer.MIN_VALUE; for (BlockPos b : leiter) h = Math.max(h, b.getY()); return h; }
        int unten() { int h = Integer.MAX_VALUE; for (BlockPos b : leiter) h = Math.min(h, b.getY()); return h; }
    }

    static int ox(int face) { return face == 2 ? -1 : face == 3 ? 1 : 0; }
    static int oz(int face) { return face == 0 ? -1 : face == 1 ? 1 : 0; }

    // ── Der "Mensch" ────────────────────────────────────────────────────

    private static double blick(double dx, double dz) { return Math.toDegrees(Math.atan2(-dx, dz)); }

    private static double kante(double[] b, double px, double pz, double rx, double rz) {
        double t = 1e9;
        if (rx > 1e-6) t = Math.min(t, (b[3] + W - px) / rx); else if (rx < -1e-6) t = Math.min(t, (b[0] - W - px) / rx);
        if (rz > 1e-6) t = Math.min(t, (b[5] + W - pz) / rz); else if (rz < -1e-6) t = Math.min(t, (b[2] - W - pz) / rz);
        return t;
    }

    private static double ueber(Koerper k, double hoch, double dx, double dz, double dist) {
        double y = k.y, vy = k.vy, fx = 0, fz = 0, vx = k.vx, vz = k.vz;
        for (int n = 0; (vy > 0 || y > hoch) && n < 40; n++) {
            y += vy;
            vy = (vy - .08) * .98;
            fx += vx;
            fz += vz;
            vx *= .91;
            vz *= .91;
        }
        return (fx * dx + fz * dz) / (dist == 0 ? 1 : dist) - dist;
    }

    private static void fangen(Koerper k, Ort o) {
        double px = o.px - k.x, pz = o.pz - k.z, zur = Math.hypot(px, pz), v = Math.hypot(k.vx, k.vz);
        if (v > 0.06 && (k.vx * px + k.vz * pz <= 0 || zur < 0.3)) k.tick(blick(-k.vx, -k.vz), 1, false, false, false);
        else if (zur > 0.25) k.tick(blick(px, pz), 0.4, false, false, false);
        else k.tick(0, 0, false, false, false);
    }

    /** Bekommt jede Position einer Bahn (zum Freihalten). */
    interface Spur { void an(double x, double y, double z); }

    /** Sprung von einer Trittflaeche; Plan: Startversatz, Laufwinkel, Luftwinkel, Ticks davon, Zielversatz, Absprung vor der Kante. */
    static boolean flug(Feld f, double[] s, Ort z, double[] p, Random r, double noise, Spur spur) {
        double mx = (s[0] + s[3]) / 2, mz = (s[2] + s[5]) / 2, zx = z.px, zz = z.pz;
        double bx = zx - mx, bz = zz - mz, l = Math.hypot(bx, bz);
        if (l < 1e-6) l = 1;
        bx /= l;
        bz /= l;
        double grund = blick(bx, bz), nx = -bz, nz = bx;
        zx += nx * p[4];
        zz += nz * p[4];
        double lx = -Math.sin(Math.toRadians(grund + p[1])), lz = Math.cos(Math.toRadians(grund + p[1]));
        double breit = Math.min(kante(s, mx, mz, nx, nz), kante(s, mx, mz, -nx, -nz));
        double quer = Math.max(-breit + .03, Math.min(breit - .03, p[0] * breit + r.nextGaussian() * 0.06 * noise));
        double sx = mx + nx * quer, sz = mz + nz * quer;
        // Anlauf hoechstens 5 Bloecke: auf grossen Absaetzen steht sonst niemand so weit hinten
        double hinten = Math.max(0, Math.min(5, kante(s, sx, sz, -lx, -lz) - 0.1 - r.nextDouble() * 0.15 * noise));
        double px = sx - lx * hinten, pz = sz - lz * hinten;
        if (s[3] - s[0] > 1.5 && s[5] - s[2] > 1.5) {
            // Auf Absaetzen steht niemand in der Wand dahinter
            px = Math.max(s[0] + .3, Math.min(s[3] - .3, px));
            pz = Math.max(s[2] + .3, Math.min(s[5] - .3, pz));
        }
        Koerper k = new Koerper(f, px, s[4], pz);
        double ab = Math.max(0.015, p[5] + r.nextGaussian() * 0.09 * noise);
        double s1 = r.nextGaussian() * 2.4 * noise, s2 = r.nextGaussian() * 2.4 * noise;
        int n1 = (int) p[3];
        if (noise > 0 && n1 > 0) n1 += r.nextInt(4) == 0 ? 1 : r.nextInt(3) == 0 ? -1 : 0;
        double irr = 1 + r.nextGaussian() * 0.07 * noise;
        boolean ges = false;
        int luft = 0, stand = 0;
        for (int t = 0; t < 140; t++) {
            if (spur != null) spur.an(k.x, k.y, k.z);
            if (!ges) {
                double rest = kante(s, k.x, k.z, lx, lz), v = Math.hypot(k.vx, k.vz);
                ges = rest - v * .6 <= ab + .12 || rest <= ab + .05;
                k.tick(grund + p[1] + s1, 1, ges, !k.wand, false);
                if (!k.boden && !ges && t > 2) return false;
                continue;
            }
            luft++;
            double dx = zx - k.x, dz = zz - k.z, dist = Math.hypot(dx, dz);
            if (z.da(k)) {
                if (z.leiter != null || ++stand >= 8) return true;
                fangen(k, z);
                continue;
            }
            stand = 0;
            if (k.boden && luft > 1) return false;
            if (luft <= n1) { k.tick(grund + p[2] + s1, 1, false, !k.wand, false); continue; }
            double vor = 1;
            if (z.box != null && luft >= 3) {
                double u = ueber(k, z.hoch, dx, dz, dist) * irr;
                vor = u > .3 ? -1 : u > 0 ? 0 : 1;
            }
            k.tick((dist > .05 ? blick(dx, dz) : grund) + s2, vor, false, vor > 0 && !k.wand, false);
            if (k.y < Math.min(s[4], z.hoch) - 7) return false;
        }
        return false;
    }

    /** Sprung von der obersten Sprosse; Plan: Winkel gegen die Wand, Ticks davon, Sprungtaste in der Luft, Sprint, Zielversatz. */
    static boolean leiterflug(Feld f, Ort a, Ort z, double[] p, Random r, double noise, Spur spur) {
        BlockPos c = a.leiter[0];
        double hoehe = a.oben() + .75;
        Koerper k = new Koerper(f, c.getX() + .5 - ox(a.face) * .0125, hoehe - Math.abs(r.nextGaussian() * .07) * noise, c.getZ() + .5 - oz(a.face) * .0125);
        k.boden = false;
        double zx = z.px, zz = z.pz, l = Math.hypot(zx - k.x, zz - k.z);
        if (l < 1e-6) l = 1;
        double nx = -(zz - k.z) / l, nz = (zx - k.x) / l;
        zx += nx * p[4];
        zz += nz * p[4];
        double grund = blick(ox(a.face), oz(a.face));
        double s1 = r.nextGaussian() * 3 * noise, s2 = r.nextGaussian() * 3 * noise;
        int n1 = (int) p[1];
        if (noise > 0 && n1 > 0) n1 += r.nextInt(4) == 0 ? 1 : r.nextInt(3) == 0 ? -1 : 0;
        boolean sprint = p[3] > 0;
        for (int i = 0; i < 1 + (int) (r.nextDouble() * 2 * noise); i++) k.tick(grund, 0, false, false, true);
        boolean weg = false;
        int luft = 0, stand = 0;
        for (int t = 0; t < 150; t++) {
            if (spur != null) spur.an(k.x, k.y, k.z);
            weg = weg || !a.drin(k.x, k.y, k.z);
            if (weg) luft++;
            double dx = zx - k.x, dz = zz - k.z, dist = Math.hypot(dx, dz);
            if (z.da(k)) {
                if (z.leiter != null || ++stand >= 8) return true;
                fangen(k, z);
                continue;
            }
            stand = 0;
            if (weg && k.boden && luft > 1) return false;
            boolean sp = !weg || luft < p[2];
            if (t < n1) k.tick(grund + p[0] + s1, 1, sp, sprint && !k.wand, false);
            else {
                double vor = 1;
                if (z.box != null && weg) { double u = ueber(k, z.hoch, dx, dz, dist); vor = u > .35 ? -1 : u > .05 ? 0 : 1; }
                k.tick(blick(dx, dz) + s2, vor, sp, sprint && vor > 0 && !k.wand, false);
            }
            if (k.y < hoehe - 9) return false;
        }
        return false;
    }

    /** Von der Leiter auf ihre eigene Oberkante (Saeule oder die Sprosse selbst). */
    static boolean klettern(Feld f, Ort a, Ort z, Spur spur) {
        BlockPos c = a.leiter[0];
        Koerper k = new Koerper(f, c.getX() + .5 - ox(a.face) * .0125, a.unten() + .05, c.getZ() + .5 - oz(a.face) * .0125);
        k.boden = false;
        double wall = blick(-ox(a.face), -oz(a.face));
        int stand = 0;
        for (int t = 0; t < 40 + (a.oben() - a.unten() + 1) * 14; t++) {
            if (spur != null) spur.an(k.x, k.y, k.z);
            if (z.da(k)) { if (++stand >= 4) return true; fangen(k, z); continue; }
            stand = 0;
            k.tick(wall, 1, false, false, false);
        }
        return false;
    }

    /** Laesst sich dieses Leiterstueck von unten bis oben klettern? */
    static boolean hinauf(Feld f, Ort a) {
        BlockPos c = a.leiter[0];
        Koerper k = new Koerper(f, c.getX() + .5 - ox(a.face) * .0125, a.unten() + .05, c.getZ() + .5 - oz(a.face) * .0125);
        k.boden = false;
        double wall = blick(-ox(a.face), -oz(a.face));
        for (int t = 0; t < 30 + a.leiter.length * 11; t++) {
            if (k.y >= a.oben() + .75) return true;
            k.tick(wall, 1, false, false, false);
        }
        return false;
    }

    /** Hinunter auf Schleim, zurueckfedern, auf z landen. */
    static boolean schleimflug(Feld f, double[] s, BlockPos sch, Ort z, double[] p, Random r, double noise, Spur spur) {
        double mx = (s[0] + s[3]) / 2, mz = (s[2] + s[5]) / 2, tx = sch.getX() + .5, tz = sch.getZ() + .5;
        double l = Math.hypot(tx - mx, tz - mz), bx = (tx - mx) / l, bz = (tz - mz) / l, grund = blick(bx, bz);
        double nx = -bz, nz = bx, quer = r.nextGaussian() * .06 * noise;
        double hinten = Math.max(0, Math.min(1.2, kante(s, mx, mz, -bx, -bz) - .3));
        Koerper k = new Koerper(f, mx - bx * hinten + nx * quer, s[4], mz - bz * hinten + nz * quer);
        double ab = Math.max(.015, .17 + r.nextGaussian() * .09 * noise), schief = r.nextGaussian() * 2.4 * noise;
        boolean ges = false, feder = false;
        int stand = 0;
        for (int t = 0; t < 180; t++) {
            if (spur != null) spur.an(k.x, k.y, k.z);
            if (feder && z.da(k)) { if (++stand >= 8) return true; fangen(k, z); continue; }
            stand = 0;
            if (!ges) {
                ges = kante(s, k.x, k.z, bx, bz) - Math.hypot(k.vx, k.vz) * .6 <= ab + .12;
                k.tick(grund + schief, 1, ges && p[0] == 0, true, false);
                continue;
            }
            double vorher = k.vy, gx = (feder ? z.px : tx) - k.x, gz = (feder ? z.pz : tz) - k.z, d = Math.hypot(gx, gz);
            double u = ueber(k, feder ? z.hoch : sch.getY() + 1, gx, gz, d);
            double vor = u > .3 ? -1 : u > 0 ? 0 : 1;
            k.tick(blick(gx, gz) + schief * .5, d < .05 ? 0 : vor, false, feder && vor > 0, false);
            if (vorher < -.2 && k.vy > .2) feder = true;
            if (k.y < sch.getY() - 3 || k.boden && t > 14 && Math.abs(k.vy) < .1 && k.y < s[4] - .5) return false;
        }
        return false;
    }

    // ── Plaene ──────────────────────────────────────────────────────────

    private static final double[][] PLAN_BLOCK, PLAN_NEO, PLAN_LEITER;
    static {
        List<double[]> l = new ArrayList<>();
        l.add(new double[]{0, 0, 0, 0, 0, .17});
        for (double v : new double[]{.2, -.2}) l.add(new double[]{0, 0, 0, 0, v, .17});
        for (int s = -1; s <= 1; s += 2) {
            l.add(new double[]{0, s * 12, s * -25, 6, 0, .17});
            l.add(new double[]{s * .9, s * 25, s * -45, 6, 0, .17});
            l.add(new double[]{s * .45, 0, s * -25, 6, s * -.25, .17});
            l.add(new double[]{s * .45, s * 25, s * -45, 4, s * -.25, .17});
            l.add(new double[]{s * .9, 0, s * -25, 6, s * -.25, .17});
            l.add(new double[]{0, s * 12, 0, 2, s * -.45, .17});
            l.add(new double[]{s * .9, s * -25, s * 12, 2, s * -.25, .17});
            l.add(new double[]{s * .45, s * -25, 0, 2, s * .25, .17});
            l.add(new double[]{0, 0, s * 25, 4, 0, .17});
            l.add(new double[]{0, s * 25, s * -45, 8, 0, .17});
        }
        Random r = new Random(3);
        for (int i = 0; i < 30; i++) {
            int s = r.nextBoolean() ? 1 : -1;
            l.add(new double[]{(r.nextDouble() * 2 - 1) * .9, s * r.nextInt(28), (r.nextDouble() * 2 - 1) * 50, r.nextInt(11), (r.nextDouble() - .5) * .9, .1 + r.nextDouble() * .3});
        }
        PLAN_BLOCK = l.toArray(new double[0][]);
        // Beste Plaene der freien Suche in tools/sprung.py (verfeinern), je gespiegelt
        double[][] neo = {{1.21, 27.07, -65.31, 2, -.45, .34}, {1.08, 18.14, -64.8, 2, -.3, .06}, {.81, 13.17, -34.39, 5, .05, .32}, {.3, 30.91, -18.45, 2, .22, .05},
                {1.14, 19.95, -24, 1, 0, .32}, {.92, 16.52, -47.07, 3, .23, .22}, {.29, 34.46, -11.64, 1, .28, .05}, {1.1, 28.84, -57.64, 4, .13, .18},
                {.82, 6.08, 6.96, 0, -.04, .05}, {1.29, 24.83, -40.78, 7, -.37, .28}, {1.12, 10.21, -27.06, 7, .21, .05}, {.76, 15.51, -39.51, 4, .07, .1},
                {1.06, 28.48, -46.42, 12, -.14, .33}, {1.07, 16.39, -34.96, 8, -.17, .08}, {.97, 11.11, -23.05, 12, .31, .11},
                {1.33, 10.36, -33.17, 4, -.51, .09}, {1.21, 9.2, -34.69, 5, -.59, .13}, {1.1, 24.49, -48.9, 2, -.56, .23}, {1.04, 22.25, -1.45, 0, -.3, .05},
                {.94, 27.29, -55.93, 3, -.01, .1}, {1.32, 26.6, -55.15, 2, -.14, .27}, {1.23, 10.37, -33.53, 5, -.35, .11}, {1.09, 12.77, -35.83, 3, -.34, .05},
                {1.27, 20.2, -49.98, 10, -.31, .18}, {1.19, 27.42, -51.51, 3, -.27, .06}, {1.02, 32.33, -59.57, 7, -.15, .05}, {1.13, 17.3, -42.33, 7, .33, .5},
                {1.25, 28.38, -53.9, 10, -.15, .34}, {1.06, 22.31, -57.24, 10, .33, .31}};
        List<double[]> n = new ArrayList<>();
        for (double[] q : neo) for (int s = 1; s >= -1; s -= 2) n.add(new double[]{s * q[0], s * q[1], s * q[2], q[3], s * q[4], q[5]});
        PLAN_NEO = n.toArray(new double[0][]);
        List<double[]> p = new ArrayList<>();
        p.add(new double[]{0, 0, 0, 0, 0});
        p.add(new double[]{0, 0, 3, 1, 0});
        for (int s = 1; s >= -1; s -= 2) {
            p.add(new double[]{s * 30, 3, 3, 1, s * -.25});
            p.add(new double[]{s * 30, 7, 0, 1, 0});
            p.add(new double[]{s * 60, 5, 3, 1, s * .25});
            p.add(new double[]{s * 30, 5, 3, 0, 0});
            p.add(new double[]{s * 60, 5, 0, 1, s * .25});
            p.add(new double[]{s * 85, 7, 3, 1, 0});
            p.add(new double[]{s * 60, 5, 3, 1, s * -.25});
            p.add(new double[]{s * 30, 0, 3, 1, s * -.25});
            p.add(new double[]{0, 12, 3, 1, s * .25});
        }
        for (int i = 0; i < 40; i++) p.add(new double[]{(r.nextDouble() * 2 - 1) * 90, r.nextInt(17), r.nextBoolean() ? 3 : 0, r.nextBoolean() ? 1 : 0, (r.nextDouble() - .5) * .6});
        PLAN_LEITER = p.toArray(new double[0][]);
    }

    // ── Pruefen ─────────────────────────────────────────────────────────

    private interface Lauf { boolean an(double[] plan, Random r, double noise, Spur s); }

    /** Anteil gelungener Versuche mit dem besten Plan; die Bahnen gehen an spur. */
    private static double beste(Lauf lauf, double[][] plaene, int grenze, int spalte, double genug, Spur spur, double[][] wahl) {
        // Der beim Entwurf gewaehlte Plan zuerst
        if (wahl[0] != null) {
            double q = bahn(lauf, wahl[0], spur);
            if (q >= genug) return q;
        }
        List<double[]> gut = new ArrayList<>();
        Random fest = new Random(1);
        for (int i = 0; i < Math.min(grenze, plaene.length) && gut.size() < spalte; i++) if (lauf.an(plaene[i], fest, 0, null)) {
            gut.add(plaene[i]);
            if (i < 3 && gut.size() == 1) {
                // Meist reicht der gerade Weg
                if (probe(lauf, plaene[i], 11, 14) >= 13) { wahl[0] = plaene[i]; return bahn(lauf, plaene[i], spur); }
            }
        }
        double best = -1;
        double[] bp = null;
        for (double[] p : gut) {
            int ok = probe(lauf, p, 11, 16);
            if (ok > best) { best = ok; bp = p; }
            if (ok >= 15) break;
        }
        if (bp == null || best / 16 < genug - .2) return 0;
        wahl[0] = bp;
        return bahn(lauf, bp, spur);
    }

    private static int probe(Lauf lauf, double[] p, long seed, int n) {
        Random r = new Random(seed);
        int ok = 0;
        for (int i = 0; i < n; i++) if (lauf.an(p, r, 1, null)) ok++;
        return ok;
    }

    private static final int PROBEN = 40;

    private static double bahn(Lauf lauf, double[] p, Spur spur) {
        int ok = 0;
        Random r = new Random(5);
        List<double[]> alle = spur == null ? null : new ArrayList<>();
        for (int i = 0; i < PROBEN; i++) {
            List<double[]> weg = spur == null ? null : new ArrayList<>();
            if (!lauf.an(p, r, 1, weg == null ? null : (x, y, z) -> weg.add(new double[]{x, y, z}))) continue;
            ok++;
            if (alle != null) alle.addAll(weg);
        }
        if (alle != null) {
            for (double[] q : alle) spur.an(q[0], q[1], q[2]);
            // Auch der fehlerfreie Weg bleibt frei
            lauf.an(p, new Random(1), 0, spur);
        }
        return ok / (double) PROBEN;
    }

    /** Vom Ort a zum Ort b: Anteil gelungener Versuche. neo: auch die Plaene um Pfosten herum. */
    static double quote(Feld f, Ort a, Ort b, BlockPos schleim, boolean neo, double genug, Spur spur, double[][] wahl) {
        if (schleim != null) return beste((p, r, n, s) -> schleimflug(f, a.box, schleim, b, p, r, n, s), new double[][]{{0}, {1}}, 2, 2, genug, spur, wahl);
        if (a.leiter != null) {
            if (b.box != null && dran(a, b)) return klettern(f, a, b, spur) ? 1 : 0;
            return beste((p, r, n, s) -> leiterflug(f, a, b, p, r, n, s), PLAN_LEITER, 60, 8, genug, spur, wahl);
        }
        if (neo) return beste((p, r, n, s) -> flug(f, a.box, b, p, r, n, s), PLAN_NEO, PLAN_NEO.length, 14, genug, spur, wahl);
        return beste((p, r, n, s) -> flug(f, a.box, b, p, r, n, s), PLAN_BLOCK, PLAN_BLOCK.length, 8, genug, spur, wahl);
    }

    /** Liegt die Trittflaeche direkt an der Oberkante dieser Leiter? */
    static boolean dran(Ort a, Ort b) {
        BlockPos c = a.leiter[0];
        double top = a.oben() + 1;
        if (Math.abs(b.box[4] - top) > .01) return false;
        double wx = c.getX() + .5 - ox(a.face), wz = c.getZ() + .5 - oz(a.face);
        boolean saeule = wx > b.box[0] - .01 && wx < b.box[3] + .01 && wz > b.box[2] - .01 && wz < b.box[5] + .01;
        boolean selbst = c.getX() + .5 > b.box[0] - .51 && c.getX() + .5 < b.box[3] + .51 && c.getZ() + .5 > b.box[2] - .51 && c.getZ() + .5 < b.box[5] + .51
                && (b.box[3] - b.box[0]) * (b.box[5] - b.box[2]) < .25;
        return saeule || selbst;
    }

    /** Zellen, die der Koerper zwischen zwei Stellen beruehrt, samt der Schicht unter den Fuessen. */
    static void zellen(Set<BlockPos> out, double x0, double y0, double z0, double x1, double y1, double z1) {
        for (int i = fl(x0 - W - .05); i <= fl(x1 + W + .05); i++) for (int k = fl(z0 - W - .05); k <= fl(z1 + W + .05); k++) for (int j = fl(y0 - .05); j <= fl(y1 + H - .01); j++) out.add(new BlockPos(i, j, k));
    }

    /** Vergleichsbahnen mit tools/sprung.py (bahn): {Lauf-Sprung, Leiter}. */
    static double[][] vergleich() {
        Feld f = new Feld(-2, -2, -8, 2, 8, 8);
        for (int z = -6; z <= 0; z++) f.set(0, 0, z, Form.VOLL);
        Koerper k = new Koerper(f, .5, 1, -4.5);
        double[] a = new double[40], b = new double[40];
        for (int t = 0; t < 28; t++) {
            k.tick(0, 1, t == 12, true, false);
            if (t >= 8) { a[(t - 8) * 2] = k.y; a[(t - 8) * 2 + 1] = k.z; }
        }
        Feld q = new Feld(-2, -2, -8, 2, 12, 8);
        for (int y = 0; y < 6; y++) { q.set(0, y, -1, Form.VOLL); q.set(0, y, 0, form(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH))); }
        k = new Koerper(q, .5, 0, .4875);
        k.boden = false;
        for (int t = 0; t < 45; t++) {
            k.tick(t < 30 ? 180 : 0, 1, t >= 30, false, false);
            if (t >= 25) { b[(t - 25) * 2] = k.y; b[(t - 25) * 2 + 1] = k.z; }
        }
        return new double[][]{a, b};
    }
}
