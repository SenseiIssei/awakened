package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Grosse Jagd: ein weites Revier mit Wald, Ruinen und Hoehlen. Erst die
 * Spuren der Bestie lesen (sie jagt derweil zurueck), dann Koeder sammeln und
 * sie stellen, zuletzt der Blutspur bis in ihren Bau folgen.
 */
final class Hunt extends Special implements Werkzeug.Touch {
    enum Site { LAGER, BAU, KOEDER, RUINE, HOEHLE }

    final class Place {
        final Site kind;
        final int x, z, rad;
        /** Blickrichtung des Eingangs (zur Mitte). */
        final double a;
        Werkzeug.Troop guard;
        Gem bait;
        Place(Site kind, double px, double pz, int rad) { this.kind = kind; x = (int) Math.round(px); z = (int) Math.round(pz); this.rad = rad; a = Math.atan2(cz - z, cx - x); }
        Vec3 v() { return new Vec3(x + 0.5, y + 1, z + 0.5); }
    }

    private static boolean guarded;
    /** In der freien Wildbahn stirbt die Bestie nicht, sie flieht. */
    private static void protect() {
        if (guarded) return;
        guarded = true;
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
            if (!(e instanceof Mob m) || !m.entityTags().contains("fs_beute")) return true;
            m.setHealth(Math.max(1, m.getMaxHealth() * 0.3f));
            m.setPermanentlyInvulnerable(true);
            return false;
        });
    }

    final int cx, cz, y, rad;
    private final double s1, s2, s3;
    final List<Place> places = new ArrayList<>();
    final Place camp, den, altar;
    final String beastId;
    final List<Vec3> traces = new ArrayList<>();
    final Werkzeug.Troop foes = new Werkzeug.Troop(this);
    final int baits;
    BlockPos target;
    final List<Place> baitSites = new ArrayList<>();
    private Gem trace;
    int found, got, act;
    boolean lured, over, countered, sealed;
    UUID beast;
    double frac = 1;
    long leaveAt, fleeUntil, nextRaid, missing = -1, denAt;
    private Vec3 fleeFrom;
    private final Deque<Werkzeug.Boss> finals = new java.util.ArrayDeque<>();
    private Werkzeug.Boss boss;
    private int adds;

    Hunt(Instance in) {
        super(in);
        Werkzeug.init();
        protect();
        rad = 62 + 4 * tier();
        cx = o.getX() + rad + 22;
        cz = o.getZ() + rad + 22;
        y = o.getY();
        s1 = r.nextDouble() * 6.28;
        s2 = r.nextDouble() * 6.28;
        s3 = r.nextDouble() * 6.28;
        double a = r.nextDouble() * Math.PI * 2;
        camp = place(Site.LAGER, a, rad - 14, 11);
        den = place(Site.BAU, a + Math.PI, rad - 26, 25);
        altar = place(Site.KOEDER, a + 0.9, rad * 0.22, 9);
        int n = 5 + tier() / 3;
        for (int i = 0; i < n; i++) {
            double b = a + 0.75 + (Math.PI * 2 - 1.5) * i / (n - 1.0);
            // Um den Bau herum naeher zur Mitte bleiben
            boolean back = Math.cos(b - a) < -0.45;
            place(i % 2 == 0 ? Site.RUINE : Site.HOEHLE, b, rad * (back ? 0.36 : 0.52 + 0.2 * r.nextDouble()), i % 2 == 0 ? 9 : 11);
        }
        beastId = wild();
        baits = Math.min(5, 3 + tier() / 4);
        int want = 5 + tier() / 3;
        List<Place> pool = new ArrayList<>();
        for (Place p0 : places) if (p0.kind == Site.RUINE || p0.kind == Site.HOEHLE) pool.add(p0);
        java.util.Collections.shuffle(pool, new java.util.Random(r.nextLong()));
        for (int i = 0; i < want; i++) {
            if (i % 2 == 0 && !pool.isEmpty()) { Place p0 = pool.remove(0); traces.add(p0.v().add(0, 0.6, 0)); continue; }
            for (int t = 0; t < 60; t++) {
                Vec3 v = wildSpot(0.8);
                boolean ok = v.distanceTo(traces.isEmpty() ? camp.v() : traces.get(traces.size() - 1)) > rad * 0.55;
                for (Place p0 : places) if (Math.hypot(v.x - p0.x, v.z - p0.z) < p0.rad + 3) ok = false;
                if (!ok && t < 59) continue;
                traces.add(v.add(0, 0.6, 0));
                break;
            }
        }
        pool.clear();
        for (Place p0 : places) if (p0.kind == Site.RUINE || p0.kind == Site.HOEHLE) pool.add(p0);
        java.util.Collections.shuffle(pool, new java.util.Random(r.nextLong()));
        for (int i = 0; i < baits; i++) baitSites.add(pool.get(i));
        nextRaid = 0;
    }

    private Place place(Site k, double a, double d, int rad0) {
        Place p0 = new Place(k, cx + Math.cos(a) * d, cz + Math.sin(a) * d, rad0);
        places.add(p0);
        return p0;
    }

    /** Eine Bestie, die laufen kann (manche Bosse sind festgewachsen). */
    private String wild() {
        List<String> ids = new ArrayList<>(List.of(th.boss));
        ids.addAll(th.minis());
        for (String id : ids) { MobSpec s = Mobs.SPECS.get(id); if (s != null && s.speed > 0 && s.type != net.minecraft.world.entity.EntityTypes.BLAZE) return id; }
        return th.boss;
    }

    // ── Gelaende ────────────────────────────────────────────────────────

    /** Hoehe des Bodens (Oberkante) an dieser Stelle. */
    int ground(double x, double z) {
        double dx = x - cx, dz = z - cz;
        double v = 3.4 * Math.sin(dx / 17 + s1) * Math.cos(dz / 19 + s2) + 1.5 * Math.sin(dx / 9 + dz / 12 + s3);
        for (Place p0 : places) v *= Math.max(0, Math.min(1, (Math.hypot(x - p0.x - 0.5, z - p0.z - 0.5) - p0.rad) / 8));
        return y + (int) Math.round(v);
    }

    private Vec3 wildSpot(double part) {
        double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * rad * part;
        double x = Math.floor(cx + Math.cos(a) * d) + 0.5, z = Math.floor(cz + Math.sin(a) * d) + 0.5;
        return new Vec3(x, ground(x, z) + 1, z);
    }

    /** Freie Stelle nahe einem Punkt. */
    private Vec3 near(Vec3 c, double lo, double hi) {
        for (int t = 0; t < 40; t++) {
            double a = r.nextDouble() * Math.PI * 2, d = lo + r.nextDouble() * (hi - lo);
            double x = Math.floor(c.x + Math.cos(a) * d) + 0.5, z = Math.floor(c.z + Math.sin(a) * d) + 0.5;
            if (Math.hypot(x - cx, z - cz) > rad - 4 || Math.hypot(x - den.x, z - den.z) < 24) continue;
            BlockPos b = BlockPos.containing(x, ground(x, z) + 1, z);
            boolean ok = true;
            for (int h = 0; h < 3; h++) if (!l.getBlockState(b.above(h)).getCollisionShape(l, b.above(h)).isEmpty()) ok = false;
            if (ok) return Vec3.atBottomCenterOf(b);
        }
        return new Vec3(altar.x + 4.5, y + 1, altar.z + 0.5);
    }

    private Block trunk() {
        return switch (th) {
            case GOBLIN -> Blocks.DARK_OAK_LOG; case SPIDER -> Blocks.COBBLED_DEEPSLATE; case ICE -> Blocks.SPRUCE_LOG; case PILZ -> Blocks.MUSHROOM_STEM;
            case INFERNO -> Blocks.BASALT; case VOID -> Blocks.OBSIDIAN; case WAL -> Blocks.BONE_BLOCK; case DORN -> Blocks.OAK_LOG; case CRYPT -> Blocks.DARK_OAK_WOOD; case TIDE -> Blocks.DARK_PRISMARINE;
            default -> th.wallAlt;
        };
    }

    private BlockState leaf() {
        Block b = switch (th) {
            case GOBLIN -> Blocks.DARK_OAK_LEAVES; case SPIDER -> Blocks.COBWEB; case ICE -> Blocks.SNOW_BLOCK; case CRYPT -> Blocks.PALE_OAK_LEAVES; case INFERNO -> Blocks.NETHER_WART_BLOCK; case VOID -> Blocks.AMETHYST_BLOCK;
            default -> th.accent;
        };
        BlockState st = b.defaultBlockState();
        return st.hasProperty(BlockStateProperties.PERSISTENT) ? st.setValue(BlockStateProperties.PERSISTENT, true) : st;
    }

    @Override
    void plan(Deque<Runnable> jobs) {
        int e = rad + 5;
        for (int x = (cx - e) >> 4; x <= (cx + e) >> 4; x++) for (int z = (cz - e) >> 4; z <= (cz + e) >> 4; z++) {
            if (Math.hypot((x << 4) + 8 - cx, (z << 4) + 8 - cz) > e + 12) continue;
            int fx = x, fz = z;
            jobs.add(() -> l.getChunk(fx, fz));
        }
        for (int dx = -e; dx <= e; dx += 3) {
            int d = dx;
            for (int half = 0; half < 2; half++) { int hh = half; jobs.add(() -> { for (int k = d; k < d + 3; k++) for (int dz = hh == 0 ? -e : 0; dz < (hh == 0 ? 0 : e + 1); dz++) column(k, dz); }); }
        }
        int trees = rad * rad / 34;
        for (int i = 0; i < trees; i += 5) jobs.add(() -> { for (int k = 0; k < 5; k++) tree(); });
        for (Place p0 : places) switch (p0.kind) {
            case RUINE -> jobs.add(() -> ruin(p0));
            case HOEHLE -> jobs.add(() -> { mound(p0, 9, 6.4, 9, 5, 2, 4, -9, 9); furnish(p0); });
            case BAU -> {
                for (int k = -22; k <= 22; k += 4) { int kk = k; jobs.add(() -> mound(p0, 22, 16.5, 15, 10, 4, 6, kk, Math.min(22, kk + 3))); }
                jobs.add(() -> furnishDen(p0));
            }
            case KOEDER -> jobs.add(() -> altarSite(p0));
            case LAGER -> jobs.add(() -> campSite(p0));
        }
        jobs.add(() -> {
            for (int i = 0; i < 14; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = rad + 8 + r.nextInt(14);
                debris(new Vec3(cx + Math.cos(a) * d, y + 16 + r.nextInt(18), cz + Math.sin(a) * d), r.nextBoolean() ? th.wall : th.wallAlt, 2f + r.nextFloat() * 3);
            }
        });
    }

    private boolean onPath(int x, int z) {
        for (Place p0 : places) {
            if (p0.kind == Site.KOEDER) continue;
            // Gewundener Pfad von der Koederstelle zu jedem Ort
            double ax = altar.x, az = altar.z, bx = p0.x - ax, bz = p0.z - az, len = Math.hypot(bx, bz), t = ((x - ax) * bx + (z - az) * bz) / (len * len);
            if (t < 0 || t > 1) continue;
            double off = ((x - ax) * -bz + (z - az) * bx) / len + 4 * Math.sin(t * len / 9) * Math.sin(t * Math.PI);
            if (Math.abs(off) < 1.6) return true;
        }
        return false;
    }

    private void column(int dx, int dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > rad + 4) return;
        int x = cx + dx, z = cz + dz;
        int g = ground(x, z);
        if (d > rad) {
            int top = 11 + (int) Math.round((d - rad) * 2.4 + 3 * Math.sin(Math.atan2(dz, dx) * 13 + s1) + 2 * Math.sin(Math.atan2(dz, dx) * 29));
            for (int h = -4; h <= top; h++) p.set(x, y + h, z, p.wall());
            return;
        }
        p.set(x, g, z, onPath(x, z) ? th.floorAlt : p.floor());
        p.set(x, g - 1, z, th.wall);
        p.set(x, g - 2, z, th.wall);
        if (Math.floorMod(dx, 7) == 0 && Math.floorMod(dz, 7) == 0) p.set(x, g + 5, z, Paint.light(11));
    }

    private boolean free(int x, int z, double margin) {
        if (Math.hypot(x - cx, z - cz) > rad - 5) return false;
        for (Place p0 : places) if (Math.hypot(x - p0.x, z - p0.z) < p0.rad + margin) return false;
        return true;
    }

    private void tree() {
        Vec3 v = wildSpot(0.98);
        int x = (int) Math.floor(v.x), z = (int) Math.floor(v.z), g = (int) v.y - 1;
        if (!free(x, z, 4) || onPath(x, z) || onPath(x + 1, z) || onPath(x, z + 1)) return;
        for (Vec3 t : traces) if (t.distanceToSqr(v) < 36) return;
        for (int k = -2; k <= 2; k++) if (l.getBlockState(new BlockPos(x + k, g + 2, z)).is(trunk()) || l.getBlockState(new BlockPos(x, g + 2, z + k)).is(trunk())) return;
        Block tr = trunk();
        BlockState lf = leaf();
        int type = r.nextInt(4), top = 6 + r.nextInt(6);
        if (type == 3) {
            // Felsen oder Stumpf
            int n = 1 + r.nextInt(3);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { int hh = n - Math.abs(a) - Math.abs(b); for (int k = 1; k <= hh; k++) p.set(x + a, g + k, z + b, r.nextInt(4) == 0 ? th.accent : p.wall()); }
            p.set(x, g + n, z, r.nextInt(3) == 0 ? th.light : th.wallAlt);
            return;
        }
        for (int k = 0; k <= top; k++) p.set(x, g + k, z, tr);
        for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (r.nextBoolean()) p.set(x + q[0], g + 1, z + q[1], tr);
        if (type == 0) {
            // Nadelbaum: nach oben schmaler
            for (int k = 3; k <= top + 1; k++) { double w = (top + 2 - k) * 0.42 * (k % 2 == 0 ? 1 : 0.65); crown(x, g + k, z, w, lf, tr); }
        } else {
            double w = 2.2 + r.nextDouble() * 1.3;
            for (int k = -2; k <= 2; k++) crown(x, g + top + k, z, Math.sqrt(Math.max(0, w * w - k * k * 1.4)), lf, tr);
        }
        if (r.nextInt(4) == 0) p.set(x + 1, g + top - 3, z, th.light);
    }

    private void crown(int x, int yy, int z, double w, BlockState lf, Block tr) {
        int n = (int) Math.ceil(w);
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) {
            if (a * a + b * b > w * w + 0.3 || r.nextInt(8) == 0) continue;
            BlockPos q = new BlockPos(x + a, yy, z + b);
            BlockState s = l.getBlockState(q);
            if (s.isAir() || s.is(Blocks.LIGHT)) p.set(q, lf);
        }
    }

    private void ruin(Place p0) {
        for (int i = 0; i < 64; i++) {
            double a = Math.PI * 2 * i / 64;
            int x = p0.x + (int) Math.round(Math.cos(a) * 7), z = p0.z + (int) Math.round(Math.sin(a) * 7);
            int hh = (int) Math.round(2.6 + 2.6 * Math.sin(a * 3 + s1) + r.nextInt(2));
            for (int k = 1; k <= hh; k++) p.set(x, y + k, z, k == 3 && i % 9 == 0 ? th.light : p.wall());
        }
        p.disc(p0.x, y, p0.z, 6, () -> r.nextInt(3) == 0 ? th.wallAlt : th.floorAlt);
        // Zwei Oeffnungen bleiben immer frei
        for (double a : new double[]{p0.a, p0.a + Math.PI}) for (int d = 5; d <= 9; d++) for (int w = -2; w <= 2; w++) for (int k = 1; k <= 7; k++) {
            BlockPos b = new BlockPos(p0.x + (int) Math.round(Math.cos(a) * d - Math.sin(a) * w), y + k, p0.z + (int) Math.round(Math.sin(a) * d + Math.cos(a) * w));
            if (!l.getBlockState(b).isAir()) p.set(b, Blocks.AIR);
        }
        for (int[] q : new int[][]{{4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) { int hh = 2 + r.nextInt(5); p.pillar(p0.x + q[0], y + 1, y + hh, p0.z + q[1], () -> th.wallAlt); if (hh > 3) p.set(p0.x + q[0], y + hh + 1, p0.z + q[1], th.light); }
        p.light(p0.x, y + 4, p0.z, 13);
    }

    /** Huegel mit Hohlraum und Eingang zur Mitte des Reviers. */
    private void mound(Place p0, double out, double inner, double top, double hollow, int half, int door, int fromX, int toX) {
        int n = (int) Math.ceil(out);
        double ca = Math.cos(p0.a), sa = Math.sin(p0.a);
        for (int dx = fromX; dx <= toX; dx++) for (int dz = -n; dz <= n; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > out) continue;
            int roof = (int) Math.round(top * Math.sqrt(1 - d * d / (out * out + 2)) + Math.sin(dx * 0.7 + dz * 0.5));
            int air = d < inner ? (int) Math.round(hollow * Math.sqrt(1 - d * d / (inner * inner))) + 1 : 0;
            double al = dx * ca + dz * sa, la = -dx * sa + dz * ca;
            boolean mouth = al > 0 && Math.abs(la) <= half;
            if (mouth) air = Math.max(air, door);
            p.set(p0.x + dx, y, p0.z + dz, p.floor());
            for (int k = air + 1; k <= Math.max(roof, mouth && d < out - 2 ? door + 2 : 0); k++) p.set(p0.x + dx, y + k, p0.z + dz, r.nextInt(9) == 0 ? th.wallAlt : p.wall());
            if (air > 3 && Math.floorMod(dx, 6) == 0 && Math.floorMod(dz, 6) == 0) p.set(p0.x + dx, y + Math.min(air - 1, 5), p0.z + dz, Paint.light(p0.kind == Site.BAU ? 12 : 10));
        }
    }

    private void furnish(Place p0) {
        for (int k = 0; k < 5; k++) { double a = p0.a + 1.4 + r.nextDouble() * 3.4; int x = p0.x + (int) Math.round(Math.cos(a) * 4.6), z = p0.z + (int) Math.round(Math.sin(a) * 4.6); p.set(x, y + 1, z, th.accent); }
    }

    private void furnishDen(Place p0) {
        for (int k = 0; k < 18; k++) {
            double a = r.nextDouble() * 6.28, d = 11 + r.nextDouble() * 4;
            int x = p0.x + (int) Math.round(Math.cos(a) * d), z = p0.z + (int) Math.round(Math.sin(a) * d);
            double da = Math.abs(Math.IEEEremainder(a - p0.a, Math.PI * 2));
            if (da < 0.5) continue;
            for (int h = 1; h <= 1 + r.nextInt(3); h++) p.set(x, y + h, z, r.nextBoolean() ? Blocks.BONE_BLOCK : th.accent);
        }
        // Rippen eines alten Opfers
        for (int k = -6; k <= 6; k += 4) for (int i = 4; i <= 22; i++) {
            double t = Math.PI * i / 26;
            p.set(p0.x + (int) Math.round(Math.cos(t) * 13), y + (int) Math.round(Math.sin(t) * 8), p0.z + k, Blocks.BONE_BLOCK);
        }
        p.disc(p0.x, y, p0.z, 5, () -> r.nextInt(3) == 0 ? th.accent == Blocks.COBWEB ? th.wallAlt : th.accent : th.floorAlt);
        // Wegmarken vor dem Eingang
        for (int w : new int[]{-6, 6}) {
            int x = p0.x + (int) Math.round(Math.cos(p0.a) * 25 - Math.sin(p0.a) * w), z = p0.z + (int) Math.round(Math.sin(p0.a) * 25 + Math.cos(p0.a) * w);
            int g = ground(x, z);
            p.pillar(x, g + 1, g + 5, z, () -> Blocks.BONE_BLOCK);
            p.set(x, g + 6, z, th.light);
        }
    }

    private void altarSite(Place p0) {
        p.disc(p0.x, y, p0.z, 6, () -> th.floorAlt);
        p.ring(p0.x, y, p0.z, 6, 7, () -> th.wallAlt);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6;
            int x = p0.x + (int) Math.round(Math.cos(a) * 7), z = p0.z + (int) Math.round(Math.sin(a) * 7);
            p.pillar(x, y + 1, y + 4, z, () -> th.wallAlt);
            p.set(x, y + 5, z, th.light);
        }
        p.set(p0.x, y + 1, p0.z, th.wallAlt);
        target = new BlockPos(p0.x, y + 2, p0.z);
        p.set(target, Blocks.TARGET);
    }

    private void campSite(Place p0) {
        p.disc(p0.x, y, p0.z, 5, () -> th.floorAlt);
        p.set(p0.x, y + 1, p0.z, Blocks.CAMPFIRE);
        for (int i = 0; i < 4; i++) {
            double a = p0.a + 0.8 + i * Math.PI / 2;
            int x = p0.x + (int) Math.round(Math.cos(a) * 7), z = p0.z + (int) Math.round(Math.sin(a) * 7);
            for (int w = -2; w <= 2; w++) for (int k = 0; k <= 2; k++) p.set(x + w, y + 3 - Math.abs(w), z + k - 1, th.wallAlt);
            p.set(x, y + 1, z - 1, th.light);
        }
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override Vec3 start() { return act == 3 ? denSpot(10) : new Vec3(camp.x + 0.5 + Math.round(Math.cos(camp.a) * 4), y + 1, camp.z + 0.5 + Math.round(Math.sin(camp.a) * 4)); }
    @Override float startYaw() { return Werkzeug.yaw(Math.cos(camp.a), Math.sin(camp.a)); }
    Vec3 denSpot(double d) { return new Vec3(den.x + 0.5 + Math.cos(den.a) * d, y + 1, den.z + 0.5 + Math.sin(den.a) * d); }
    @Override int span() { return 2 * rad + 46; }
    @Override int minutes() { return 18 + 2 * tier(); }
    @Override int emptySeconds() { return 90; }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 16; }
    @Override boolean deadlyFall() { return false; }
    @Override String info() { return act == 0 ? "Spuren " + found + "/" + traces.size() : act == 1 ? lured ? "Die Bestie kommt" : "Köder " + got + "/" + baits : act == 2 ? "Folgt der Blutspur" : "Endkampf"; }

    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add(info());
        Vec3 to = switch (act) {
            case 0 -> found < traces.size() ? traces.get(found) : null;
            case 1 -> lured ? null : nextBait(q);
            case 2 -> denSpot(24);
            default -> null;
        };
        if (to != null && act != 0) out.add(Werkzeug.arrow(q, to));
        // Spuren: nur die grobe Entfernung, den Weg zeigen die Faehrten
        if (to != null && act == 0) { double d = Math.hypot(to.x - q.getX(), to.z - q.getZ()); out.add(d < 10 ? "ganz nah" : d < 25 ? "warm" : d < 50 ? "kühl" : "kalt"); }
        if (act == 1 && !lured) for (Place p0 : baitSites) if (p0.guard != null && !p0.guard.alive.isEmpty()) { out.add(p0.guard.alive.size() + " Gegner"); break; }
        return out;
    }

    private Vec3 nextBait(ServerPlayer q) {
        if (got >= baits) return altar.v();
        Vec3 best = null;
        for (Place p0 : baitSites) {
            if (p0.bait != null && p0.bait.taken) continue;
            Vec3 v = p0.v();
            // Entkommene Waechter zeigen, sonst den Ort
            if (p0.guard != null && p0.bait == null) for (Vec3 w : where(p0.guard)) if (w.distanceTo(p0.v()) > 14) v = w;
            if (best == null || v.distanceToSqr(q.position()) < best.distanceToSqr(q.position())) best = v;
        }
        return best;
    }

    private List<Vec3> where(Werkzeug.Troop t) {
        List<Vec3> out = new ArrayList<>(t.lost());
        for (Mob m : t.mobs()) out.add(m.position());
        return out;
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (over) return;
        if (nextRaid == 0) {
            nextRaid = Tasks.tick + 900;
            title(inside, "DIE JAGD BEGINNT", ChatFormatting.DARK_GREEN, "");
            sound(inside, SoundEvents.ENDER_DRAGON_GROWL, 0.5f, 0.6f);
        }
        foes.update();
        drive(inside);
        if (act < 3) beast(inside);
        switch (act) {
            case 0 -> traces(inside);
            case 1 -> lure(inside);
            case 2 -> trail(inside);
            default -> fight(inside);
        }
    }

    private void drive(List<ServerPlayer> inside) {
        for (Mob m : foes.mobs()) {
            if (age % 20 != m.getId() % 20) continue;
            double d = Math.hypot(m.getX() - cx, m.getZ() - cz);
            int g = ground(m.getX(), m.getZ());
            if (d > rad - 0.5 || m.getY() < g - 2 || m.getY() > g + 22) {
                Vec3 v = near(new Vec3(m.getX() + (cx - m.getX()) * 0.15, g, m.getZ() + (cz - m.getZ()) * 0.15), 0, 8);
                m.teleportTo(v.x, v.y, v.z);
                m.setDeltaMovement(Vec3.ZERO);
            }
        }
        // Waechter, die sich verlaufen haben, kehren an ihren Ort zurueck
        if (age % 40 == 0) for (Place p0 : baitSites) if (p0.guard != null) for (Mob m : p0.guard.mobs()) {
            if (m.position().distanceTo(p0.v()) > 45 && Werkzeug.near(m, 14, inside) == null) { Vec3 v = near(p0.v(), 2, 10); m.teleportTo(v.x, v.y, v.z); }
            if (p0.guard.alive.size() <= 3) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 90, 0, false, false));
        }
    }

    private void pack(Vec3 c, int n, double lo, double hi, Werkzeug.Troop t) {
        for (int i = 0; i < n && foes.alive.size() < 30; i++) {
            Mob m = spawn(mob(), near(c, lo, hi), 0.8, 1);
            foes.add(m);
            if (t != null) t.add(m);
        }
    }

    // ── Akt 1: Spuren ───────────────────────────────────────────────────

    private void traces(List<ServerPlayer> inside) {
        if (found >= traces.size()) { act = 1; frac = Math.max(frac, 0.85); title(inside, "KÖDER", ChatFormatting.GOLD, ""); sound(inside, SoundEvents.RAID_HORN.value(), 0.8f, 0.7f); return; }
        Vec3 at = traces.get(found);
        if (trace == null) trace = new Gem(at.add(0, 0.6, 0), Items.BONE, 0xff4040);
        trace.tick();
        if (age % 10 == 0) {
            l.sendParticles(Effects.dust(0xC02020, 1.6f), at.x, at.y + 0.2, at.z, 6, 0.7, 0.1, 0.7, 0);
            paws(found == 0 ? camp.v() : traces.get(found - 1), at, inside, 0x7A1010);
        }
        for (ServerPlayer q : inside) {
            if (q.isSpectator() || q.position().distanceToSqr(at) > 7) continue;
            trace.take();
            trace = null;
            found++;
            xp(inside, 16, "Spur");
            sound(inside, SoundEvents.UI_TOAST_IN, 1f, 0.9f);
            Effects.burst(l, at, Effects.dust(0xC02020, 2f), 30, 0.8, 0);
            l.playSound(null, BlockPos.containing(at), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.7f);
            pack(at, few(3 + tier() / 2 + (players() - 1) * 2 + found / 2), 7, 14, null);
            if (found % 2 == 0 || tier() >= 4) foes.add(spawn(elite(), near(at, 8, 14), 0.8, 1));
            return;
        }
    }

    /** Pfotenabdruecke am Boden entlang des Wegs, nahe bei den Spielern sichtbar. */
    private void paws(Vec3 a, Vec3 b, List<ServerPlayer> inside, int color) {
        double len = Math.hypot(b.x - a.x, b.z - a.z), dx = (b.x - a.x) / len, dz = (b.z - a.z) / len;
        int k = 0;
        for (double t = 2; t < len; t += 2.2) {
            double side = k++ % 2 == 0 ? 0.6 : -0.6, w = 3 * Math.sin(t / 8);
            double x = a.x + dx * t - dz * (side + w), z = a.z + dz * t + dx * (side + w);
            boolean near = false;
            for (ServerPlayer q : inside) if (Math.hypot(q.getX() - x, q.getZ() - z) < 22) near = true;
            if (near) l.sendParticles(Effects.dust(color, 1.4f), x, ground(x, z) + 1.1, z, 3, 0.15, 0.02, 0.15, 0);
        }
    }

    // ── Akt 2: Koeder ───────────────────────────────────────────────────

    private void lure(List<ServerPlayer> inside) {
        if (lured) return;
        for (Place p0 : baitSites) {
            if (p0.bait != null) {
                p0.bait.tick();
                if (!p0.bait.taken) for (ServerPlayer q : inside) if (!q.isSpectator() && p0.bait.near(q)) {
                    p0.bait.take();
                    got++;
                    Msg.privateSound(q, SoundEvents.ITEM_PICKUP, 1f, 0.7f);
                    xp(inside, 14, "Köder");
                    break;
                }
                continue;
            }
            if (p0.guard == null) {
                if (age % 10 == 0) beam(p0.v(), ParticleTypes.CAMPFIRE_COSY_SMOKE, 12);
                for (ServerPlayer q : inside) if (!q.isSpectator() && q.position().distanceTo(p0.v()) < 26) {
                    p0.guard = new Werkzeug.Troop(this);
                    for (int i = 0; i < 1 + tier() / 4; i++) p0.guard.add(foes.add(spawn(elite(), near(p0.v(), 2, 8), 0.9, 1)));
                    pack(p0.v(), 3 + tier() / 2 + (players() - 1) * 2, 2, 9, p0.guard);
                    break;
                }
                continue;
            }
            if (p0.guard.done()) { p0.bait = new Gem(p0.v().add(0, 0.8, 0), Items.BEEF, 0xff8040); sound(inside, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.4f); }
        }
        if (got >= baits && target != null && age % 8 == 0) { l.sendParticles(ParticleTypes.END_ROD, target.getX() + 0.5, target.getY() + 1.2, target.getZ() + 0.5, 4, 0.3, 0.5, 0.3, 0.01); if (age % 24 == 0) beam(Vec3.atCenterOf(target), ParticleTypes.END_ROD, 16); }
    }

    @Override
    public boolean touch(ServerPlayer q, BlockPos b, boolean hit) {
        if (over || target == null || !b.equals(target) && !b.equals(target.below())) return false;
        if (act != 1 || lured) return true;
        if (got < baits) { Msg.actionbar(q, Msg.t("Köder " + got + "/" + baits, ChatFormatting.GOLD)); return true; }
        lured = true;
        frac = Math.max(frac, 0.9);
        if (beast != null && l.getEntity(beast) instanceof Mob m) m.discard();
        beast = null;
        fleeUntil = 0;
        p.live(target, Blocks.NETHER_WART_BLOCK.defaultBlockState());
        l.playSound(null, target, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3f, 0.5f);
        Tasks.later(60, () -> {
            if (in.closed || over || act != 1) return;
            double a = Math.atan2(den.z - altar.z, den.x - altar.x);
            appear(near(altar.v().add(Math.cos(a) * 14, 0, Math.sin(a) * 14), 0, 4));
            pack(altar.v(), 2 + tier() / 2, 12, 18, null);
        });
        return true;
    }

    // ── Die Bestie ──────────────────────────────────────────────────────

    private void appear(Vec3 at) {
        Mob m = spawn(beastId, at, 1.0, 1.15);
        if (m == null) return;
        m.addTag("fs_beute");
        m.setHealth((float) Math.max(1, m.getMaxHealth() * frac));
        beast = m.getUUID();
        missing = -1;
        leaveAt = Tasks.tick + 220 + tier() * 14;
        Effects.burst(l, at.add(0, 1, 0), ParticleTypes.LARGE_SMOKE, 60, 1.2, 0.05);
        l.playSound(null, BlockPos.containing(at), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3f, 0.6f);
    }

    private void beast(List<ServerPlayer> inside) {
        if (beast == null) {
            boolean roam = act == 0 || act == 1 && !lured;
            if (act == 1 && lured && missing >= 0 && Tasks.tick - missing > 60) { missing = -1; appear(near(altar.v(), 10, 16)); return; }
            if (!roam || Tasks.tick < nextRaid) { if (roam && age % 260 == 0) sound(inside, SoundEvents.RAVAGER_ROAR, 0.35f, 0.5f); return; }
            // Sie hat jemanden gewittert
            List<ServerPlayer> prey = new ArrayList<>();
            for (ServerPlayer q : inside) if (Hits.fighter(q)) prey.add(q);
            if (prey.isEmpty()) { nextRaid = Tasks.tick + 100; return; }
            ServerPlayer q = prey.get(r.nextInt(prey.size()));
            nextRaid = Tasks.tick + 2000;
            bar(inside, Msg.t("Etwas beobachtet dich.", ChatFormatting.DARK_RED));
            sound(inside, SoundEvents.WARDEN_STEP, 2f, 0.6f);
            Tasks.later(50, () -> { if (!in.closed && !over && beast == null && act < 2 && !lured && in.players.contains(q.getUUID()) && q.level() == l) appear(near(q.position(), 11, 17)); });
            return;
        }
        Mob m = l.getEntity(beast) instanceof Mob e && !e.isRemoved() ? e : null;
        if (m == null) {
            // Entladen oder verschwunden: sie streift ungesehen weiter
            if (missing < 0) missing = Tasks.tick;
            if (Tasks.tick - missing > 60) { beast = null; missing = Tasks.tick - 61; fleeUntil = 0; nextRaid = Tasks.tick + 700; if (act == 2) countered = true; }
            return;
        }
        missing = -1;
        Dungeons.DEAD.remove(beast);
        frac = Math.max(0.2, Math.min(1, m.getHealth() / m.getMaxHealth()));
        if (fleeUntil > 0) { flee(m); return; }
        if (age % 20 == 0 && (Math.hypot(m.getX() - cx, m.getZ() - cz) > rad - 1 || m.getY() < ground(m.getX(), m.getZ()) - 3)) { Vec3 v = near(altar.v(), 4, 10); m.teleportTo(v.x, v.y, v.z); }
        if (age % 6 == 0 && frac < 0.7) l.sendParticles(Effects.dust(0xB00000, 1.5f), m.getX(), m.getY() + 0.2, m.getZ(), 3, 0.4, 0.1, 0.4, 0);
        boolean hurt = m.isPermanentlyInvulnerable();
        double limit = act == 0 || !lured ? 0.6 : act == 1 ? 0.5 : 0.35;
        boolean timed = act != 1 || !lured;
        if (hurt || frac <= limit || timed && Tasks.tick > leaveAt) {
            m.setPermanentlyInvulnerable(true);
            m.setNoAi(true);
            fleeUntil = Tasks.tick + 70;
            l.playSound(null, m.blockPosition(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 3f, 0.6f);
            if (act == 1 && lured) title(inside, "SIE FLIEHT", ChatFormatting.RED, "");
        }
    }

    /** Sichtbare Flucht Richtung Bau, dann ist sie verschwunden. */
    private void flee(Mob m) {
        Vec3 to = denSpot(24), d = to.subtract(m.position()).multiply(1, 0, 1);
        double len = d.length();
        if (len > 1.5 && Tasks.tick < fleeUntil) {
            Vec3 n = m.position().add(d.scale(0.85 / len));
            m.teleportTo(n.x, ground(n.x, n.z) + 1.05, n.z);
            m.setYRot(Werkzeug.yaw(d.x, d.z));
            m.setYBodyRot(m.getYRot());
            m.setYHeadRot(m.getYRot());
            if (age % 2 == 0) l.sendParticles(Effects.dust(0xB00000, 1.8f), m.getX(), m.getY() + 0.3, m.getZ(), 4, 0.4, 0.1, 0.4, 0);
            return;
        }
        Effects.burst(l, m.position().add(0, 1, 0), ParticleTypes.LARGE_SMOKE, 50, 1, 0.05);
        fleeFrom = m.position();
        m.discard();
        beast = null;
        missing = -1;
        fleeUntil = 0;
        nextRaid = Tasks.tick + Math.max(700, 1300 - tier() * 60);
        if (act == 1 && lured) act = 2;
        else if (act == 2) countered = true;
        else frac = Math.max(frac, 0.8); // sie leckt ihre Wunden
    }

    // ── Akt 3: Blutspur und Bau ─────────────────────────────────────────

    private void trail(List<ServerPlayer> inside) {
        Vec3 mouth = denSpot(24);
        if (age % 8 == 0) paws(altar.v(), mouth, inside, 0xD00000);
        if (age % 60 == 0) beam(mouth, Effects.dust(0xD00000, 2f), 14);
        if (!countered && beast == null) for (ServerPlayer q : inside) if (Hits.fighter(q) && q.position().distanceTo(mouth) < 34) {
            // Kurz vor dem Bau schlaegt sie noch einmal zurueck
            bar(inside, Msg.t("Etwas beobachtet dich.", ChatFormatting.DARK_RED));
            frac = Math.max(frac, 0.5);
            appear(near(q.position(), 9, 14));
            pack(q.position(), 2 + tier() / 2 + players(), 9, 15, null);
            leaveAt = Tasks.tick + 260;
            return;
        }
        if (beast != null) { denAt = 0; return; }
        boolean in0 = false;
        for (ServerPlayer q : inside) if (!q.isSpectator() && Math.hypot(q.getX() - den.x - 0.5, q.getZ() - den.z - 0.5) < 13 && q.getY() > y - 1 && q.getY() < y + 8) in0 = true;
        if (!in0) { denAt = 0; return; }
        if (denAt == 0) { denAt = Tasks.tick + 40; sound(inside, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.7f); }
        if (Tasks.tick >= denAt) enterDen(inside);
    }

    private void seal(boolean on) {
        sealed = on;
        for (int d = 17; d <= 18; d++) for (double w = -5; w <= 5; w += 0.5) for (int k = 1; k <= 8; k++) {
            BlockPos b = new BlockPos(den.x + (int) Math.round(Math.cos(den.a) * d - Math.sin(den.a) * w), y + k, den.z + (int) Math.round(Math.sin(den.a) * d + Math.cos(den.a) * w));
            BlockState s = l.getBlockState(b);
            if (on ? s.isAir() || s.is(Blocks.LIGHT) : s.is(Blocks.IRON_BARS)) p.live(b, (on ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState());
        }
        l.playSound(null, BlockPos.containing(denSpot(17)), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.6f);
    }

    private void enterDen(List<ServerPlayer> inside) {
        act = 3;
        foes.vanish();
        for (ServerPlayer q : inside) if (Math.hypot(q.getX() - den.x - 0.5, q.getZ() - den.z - 0.5) > 14 && !q.isSpectator()) { Vec3 v = denSpot(10); q.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), q.getYRot(), 0, true); }
        seal(true);
        Werkzeug.Boss b = new Werkzeug.Boss(this, beastId, () -> new Vec3(den.x + 0.5, y + 1, den.z + 0.5), 1.1, 1.25);
        b.frac = beastId.equals(th.boss) ? 0.75 : 0.4;
        finals.add(b);
        // Manche Reiche haben ein festgewachsenes Herz: es erwacht nach der Bestie.
        if (!beastId.equals(th.boss)) finals.add(new Werkzeug.Boss(this, th.boss, () -> new Vec3(den.x + 0.5, y + 1, den.z + 0.5), 1.0, 1));
        next(inside);
    }

    private void next(List<ServerPlayer> inside) {
        boss = finals.poll();
        Werkzeug.Boss b = boss;
        adds = 0;
        title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(b.id).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        Tasks.later(40, () -> { if (!in.closed && !over) b.spawn(); });
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        double d = Math.hypot(e.getX() - den.x - 0.5, e.getZ() - den.z - 0.5);
        return d > 16 || e.getY() < y - 0.5 || e.getY() > y + 11 ? new Vec3(den.x + 0.5 + r.nextInt(7) - 3, y + 1, den.z + 0.5 + r.nextInt(7) - 3) : null;
    }

    private void fight(List<ServerPlayer> inside) {
        if (age % 10 == 0) for (ServerPlayer q : inside) if (!q.isSpectator() && Math.hypot(q.getX() - den.x - 0.5, q.getZ() - den.z - 0.5) > 18) { Vec3 v = denSpot(10); q.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), q.getYRot(), 0, true); }
        if (age % 20 == 0) for (Mob m : foes.mobs()) { Vec3 home = stray(m); if (home != null) m.teleportTo(home.x, home.y, home.z); }
        if (boss.dead()) {
            if (!finals.isEmpty()) { next(inside); return; }
            win();
            return;
        }
        Mob m = boss.mob();
        if (m == null) return;
        float f = m.getHealth() / m.getMaxHealth();
        if (age % 20 == 0) { Vec3 home = stray(m); if (home != null) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); } }
        if (f < 0.5 && adds == 0 || f < 0.25 && adds == 1) {
            adds++;
            for (int i = 0; i < 3 + tier() / 2 + players(); i++) { double a = r.nextDouble() * 6.28; foes.add(spawn(mob(), new Vec3(den.x + 0.5 + Math.cos(a) * 8, y + 1, den.z + 0.5 + Math.sin(a) * 8), 0.65, 1)); }
        }
        Hazard.arena(l, new Vec3(den.x + 0.5, y + 1, den.z + 0.5), 14, tier(), rank.power, f, inside, r, age);
    }

    private void win() {
        over = true;
        foes.vanish();
        seal(false);
        BlockPos c = new BlockPos(den.x, y + 1, den.z);
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-7, 0, -7), c.offset(7, 3, 7))) { BlockState s = l.getBlockState(b); if (!s.isAir() && !s.is(Blocks.LIGHT) && Math.hypot(b.getX() - c.getX(), b.getZ() - c.getZ()) < 8) p.live(b.immutable(), Blocks.AIR.defaultBlockState()); }
        chest(c.offset(-4, 0, 0), 0);
        chest(c.offset(4, 0, 0), 0);
        if (tier() >= 4) chest(c.offset(0, 0, -4), 0);
        in.finish(c.offset(0, 0, 5));
    }
}
