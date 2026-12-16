package dev.awakened.server.dungeon;

import dev.awakened.server.core.Tasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.Deque;
import java.util.List;

/** Sprungabschnitte der Expeditionen: Schlucht, Leiterschacht und Grat. */
final class Jumps {
    private Jumps() {}

    /** Gemeinsames: Strecke ueber einer Grube mit Void-Feldern. */
    abstract static class Base extends Sector {
        final VoidFloor floor;
        Laufband band;

        Base(Expedition ex, int i, Scene.Area a, Direction in, Direction out) {
            super(ex, i, a, in, out);
            floor = new VoidFloor(ex.l, ex.th, ex.r, ex.tier(), a.y - a.pit, 1, a.cx - a.rx, a.cz - a.rz, a.cx + a.rx, a.cz + a.rz, a::in, (x, z) -> false);
        }

        /** Grundgeruest eines Auftrags fuer diesen Abschnitt. */
        final Strecke.Auftrag auftrag() {
            Strecke.Auftrag o = new Strecke.Auftrag();
            boolean exam = ex.in.kind == Gate.Kind.PARKOUR;
            o.th = ex.th;
            o.seed = r.nextLong();
            o.stufe = Math.min(8, tier() + (exam ? 1 : 0));
            o.pruefung = exam;
            o.x0 = a.cx - a.rx - 1; o.x1 = a.cx + a.rx + 1; o.z0 = a.cz - a.rz - 1; o.z1 = a.cz + a.rz + 1;
            o.y0 = a.y - 10; o.y1 = a.y + a.h + 1;
            o.mauer = (x, y, z) -> !a.in(x, z) || y >= a.ceil(x, z);
            // Neben den Absaetzen am Tor bleibt es frei, der Weg geht nach vorn
            o.frei = (x, y, z) -> (y > a.y + 6 || laengs(x + .5, z + .5) > 4.6) && y >= a.y - 8 && a.in(x, z) && a.in(x + 1, z) && a.in(x - 1, z) && a.in(x, z + 1) && a.in(x, z - 1) && y < a.ceil(x, z) - 3;
            o.blick = inDir;
            return o;
        }

        /** Absatz: Schritte f0 bis f1, seitlich bis w. */
        final BlockPos[] absatz(int f0, int f1, int w, int h) {
            BlockPos[] out = new BlockPos[(f1 - f0 + 1) * (2 * w + 1)];
            int n = 0;
            for (int f = f0; f <= f1; f++) for (int s = -w; s <= w; s++) out[n++] = BlockPos.containing(spot(f, s, h));
            return out;
        }

        double laengs(double x, double z) { return (x - inPort.getX() - .5) * inDir.getStepX() + (z - inPort.getZ() - .5) * inDir.getStepZ(); }

        final void bauen(Deque<Runnable> jobs, BlockPos[]... absaetze) {
            jobs.add(() -> { for (BlockPos[] l : absaetze) for (BlockPos b : l) ex.p.set(b, Strecke.tritte(ex.th)[0]); });
            jobs.add(() -> band.setzen(ex.p));
            // Gut beleuchtet, auch in der Tiefe
            for (int x = a.cx - a.rx; x <= a.cx + a.rx; x += 7) {
                int xx = x;
                jobs.add(() -> {
                    for (int z = a.cz - a.rz; z <= a.cz + a.rz; z += 7) {
                        if (!a.in(xx, z)) continue;
                        for (int y = a.y - a.pit + 4; y < a.ceil(xx, z) - 2; y += 7) ex.p.light(xx, y, z, 12);
                    }
                });
            }
        }

        @Override VoidFloor pit() { return floor; }
        @Override boolean jump() { return !done; }
        @Override boolean deep(ServerPlayer q) { return along(q) > 1; }
        @Override Vec3 back(ServerPlayer q) { Vec3 v = band.zurueck(q); return v != null ? v : checkpoint(); }
        @Override boolean fallen(ServerPlayer q) { return q.getY() < a.y - a.pit - 4; }
        @Override boolean stays() { return true; }

        abstract boolean amZiel(ServerPlayer q);

        @Override
        void tick(List<ServerPlayer> here) {
            floor.tick();
            band.tick(ex.l, here, ex.th, checkpoint(), () -> ex.in.closed);
            for (ServerPlayer q : here) if (amZiel(q) && (q.isCreative() || band.geschafft(q))) done = true;
            if (done) { band.offen = true; band.schliessen(); }
        }

        /** Boee von der Seite: 40 Ticks vorher zu hoeren und zu sehen, Schleichen haelt fest. */
        final void wind(List<ServerPlayer> here, int alle, double kraft) {
            long t = Tasks.tick % alle;
            boolean links = (Tasks.tick / alle) % 2 == 0;
            Direction side = links ? inDir.getClockWise() : inDir.getCounterClockWise();
            if (t == alle - 40) ex.sound(here, SoundEvents.BREEZE_INHALE, 1f, .7f);
            if (t >= alle - 40 && t % 4 == 0) for (ServerPlayer q : here) ex.l.sendParticles(ParticleTypes.CLOUD, q.getX() - side.getStepX() * 3, q.getY() + 1, q.getZ() - side.getStepZ() * 3, 0, side.getStepX(), 0, side.getStepZ(), .5);
            if (t == 0) {
                ex.sound(here, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8f, .8f);
                for (ServerPlayer q : here) {
                    if (q.isCreative() || q.isSpectator() || along(q) < 4 || along(q) > length() - 4 || q.isShiftKeyDown() && (q.onGround() || q.onClimbable())) continue;
                    Vec3 v = q.getKnownMovement();
                    Special.push(q, new Vec3(v.x + side.getStepX() * kraft, Math.max(v.y, .02), v.z + side.getStepZ() * kraft));
                }
            }
        }
    }

    // ── Schlucht: gemischte Spruenge ueber den Abgrund ──────────────────

    static final class Chasm extends Base {
        Chasm(Expedition ex, int i, Scene.Area a, Direction in, Direction out) {
            super(ex, i, a, in, out);
            band = new Laufband(quer(this, 5 + Math.min(2, tier() / 3), Strecke.ALLE, 7, 11));
        }
        @Override void plan(Deque<Runnable> jobs) { bauen(jobs, absatz(0, 4, 4, 0), absatz(length() - 4, length(), 4, 0)); }
        @Override boolean amZiel(ServerPlayer q) { return along(q) > length() - 4 && q.getY() > a.y - 1; }
        @Override void tick(List<ServerPlayer> here) {
            super.tick(here);
            if (tier() >= 3) wind(here, 220, 0.12 + tier() * 0.012);
        }
    }

    /** Auftrag laengs durch eine Halle, vom Eingang zum Absatz gegenueber. */
    private static Strecke.Auftrag quer(Base b, int schritte, java.util.EnumSet<Strecke.Elem> nur, int breit, int hoch) {
        Strecke.Auftrag o = b.auftrag();
        int len = b.length();
        o.start = b.absatz(0, 4, 4, 0);
        o.ziel = b.absatz(len - 4, len, 4, 0);
        o.schritte = schritte;
        o.nur = nur;
        for (int f = 14; f < len - 8; f += 9) {
            Vec3 v = b.spot(f, b.r.nextInt(breit * 2 + 1) - breit, 0);
            o.marken.add(new double[]{v.x, v.z});
        }
        Vec3 v = b.spot(len - 2, 0, 0);
        o.marken.add(new double[]{v.x, v.z});
        int y = b.a.y;
        o.unten = (x, z) -> y - 4;
        o.oben = (x, z) -> { double rest = len - 5 - b.laengs(x, z); return y + (int) Math.max(1, Math.min(hoch, rest * .55)); };
        return o;
    }

    // ── Grat: schmale Tritte im Seitenwind ──────────────────────────────

    static final class Ridge extends Base {
        Ridge(Expedition ex, int i, Scene.Area a, Direction in, Direction out) {
            super(ex, i, a, in, out);
            band = new Laufband(quer(this, 6 + Math.min(2, tier() / 3), Strecke.GRAT, 4, 8));
        }
        @Override void plan(Deque<Runnable> jobs) { bauen(jobs, absatz(0, 4, 4, 0), absatz(length() - 4, length(), 4, 0)); }
        @Override boolean amZiel(ServerPlayer q) { return along(q) > length() - 4 && q.getY() > a.y - 1; }
        @Override void tick(List<ServerPlayer> here) {
            super.tick(here);
            wind(here, Math.max(110, 190 - tier() * 9), 0.13 + tier() * 0.014);
        }
    }

    // ── Schacht: senkrecht hinauf, nur Leitern und Saeulen ──────────────

    static final class Shaft extends Base {
        private final BlockPos[] oben;

        Shaft(Expedition ex, int i, Scene.Area a, Direction in, Direction out) {
            super(ex, i, a, in, out);
            Direction q = out.getClockWise();
            oben = new BlockPos[21];
            int n = 0;
            for (int k = 0; k <= 2; k++) for (int w = -3; w <= 3; w++) oben[n++] = outPort.relative(out, -k).relative(q, w);
            Strecke.Auftrag o = auftrag();
            o.start = absatz(0, 3, 3, 0);
            o.ziel = oben;
            o.schritte = 4 + Math.min(1, tier() / 4);
            o.nur = Strecke.LEITERN;
            o.steigen = true;
            double w0 = Math.atan2(-in.getStepZ(), -in.getStepX());
            int dreh = r.nextBoolean() ? 1 : -1;
            for (int k = 1; k <= 60; k++) {
                double w = w0 + dreh * k * .7, rad = 5.5 + r.nextDouble() * 3.5;
                o.marken.add(new double[]{a.cx + .5 + Math.cos(w) * rad, a.cz + .5 + Math.sin(w) * rad});
            }
            o.unten = (x, z) -> a.y - 2;
            o.oben = (x, z) -> outPort.getY();
            band = new Laufband(o);
        }
        @Override void plan(Deque<Runnable> jobs) {
            bauen(jobs, absatz(0, 3, 3, 0), oben);
            jobs.add(() -> {
                // Baender in den Waenden zeigen die Hoehe
                for (int y = a.y + 6; y < outPort.getY(); y += 8) for (int x = a.cx - a.rx - 1; x <= a.cx + a.rx + 1; x++) for (int z = a.cz - a.rz - 1; z <= a.cz + a.rz + 1; z++) {
                    if (a.in(x, z) || !(a.in(x + 1, z) || a.in(x - 1, z) || a.in(x, z + 1) || a.in(x, z - 1))) continue;
                    ex.p.set(x, y, z, Math.floorMod(x + z, 4) == 0 ? ex.th.light : ex.th.wallAlt);
                }
            });
        }
        @Override String status() { return ", " + Math.max(0, outPort.getY() - hoch) + " hinauf"; }
        private int hoch;
        @Override boolean amZiel(ServerPlayer q) { return q.getY() > outPort.getY() && q.onGround() && q.position().distanceToSqr(Vec3.atBottomCenterOf(outPort.above())) < 20; }
        @Override void tick(List<ServerPlayer> here) {
            super.tick(here);
            hoch = a.y;
            for (ServerPlayer q : here) hoch = Math.max(hoch, q.getBlockY() - 1);
        }
    }
}
