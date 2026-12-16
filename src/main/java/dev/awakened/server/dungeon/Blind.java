package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Blindflug: gewundene Hoehlen in fast voelliger Finsternis. Nur Leuchtpilze,
 * Kerzen und eigene Lichtkugeln (schleichen) zeigen den Weg, jede Kugel kostet
 * Docht. Was im Dunkeln lebt, ist unsichtbar, zu hoeren und greift nur dort an.
 */
final class Blind extends Special {
    private static final int COLS = 5, PITCH = 34, EDGE = 26, BOSS = 19;

    /** Eine feste Lichtquelle. */
    private static final class Lamp {
        final Vec3 pos;
        final double rad;
        boolean on;
        Lamp(Vec3 pos, double rad, boolean on) { this.pos = pos; this.rad = rad; this.on = on; }
    }

    /** Geworfene Lichtkugel. */
    private final class Orb {
        Vec3 pos, vel;
        final long until = Tasks.tick + 260;
        BlockPos light;
        Display.ItemDisplay show;

        void tick() {
            if (vel != null) {
                Vec3 n = pos.add(vel);
                BlockPos b = BlockPos.containing(n);
                if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) vel = null;
                else {
                    pos = n;
                    vel = vel.scale(0.965).add(0, -0.012, 0);
                    if (vel.lengthSqr() < 0.02) vel = null;
                }
                if (show != null) show.setPos(pos.x, pos.y, pos.z);
            }
            if (Tasks.tick % 3 == 0) {
                BlockPos b = BlockPos.containing(pos);
                if (!b.equals(light) && l.getBlockState(b).isAir()) { unlight(); light = b; p.live(b, Paint.light(15)); }
                l.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 1, 0.1, 0.1, 0.1, 0.005);
            }
        }
        void unlight() { if (light != null && l.getBlockState(light).is(Blocks.LIGHT)) p.live(light, Blocks.AIR.defaultBlockState()); light = null; }
        void end() { unlight(); if (show != null) show.discard(); Effects.burst(l, pos, ParticleTypes.SMOKE, 6, 0.1, 0.01); }
    }

    /** Sackgasse mit Beute. */
    private final class Nook {
        final BlockPos c;
        Pack pack;
        boolean done;
        Nook(BlockPos c) { this.c = c; }
    }

    final int n, gw, gd, x0, z0, y;
    private final byte[][] high;
    private final List<int[]> node = new ArrayList<>(); // x, z, Radius (im Raster)
    private final List<List<int[]>> way = new ArrayList<>();
    private final List<Lamp> lamps = new ArrayList<>();
    private final List<Lamp> fire = new ArrayList<>(); // Feuerschale je Kammer
    private final List<Lamp> lantern = new ArrayList<>(); // Laternen beim Boss
    private final long[] burn = new long[6];
    private final List<Set<BlockPos>> doors = new ArrayList<>();
    private final List<Nook> nooks = new ArrayList<>();
    private final List<Orb> orbs = new ArrayList<>();
    private final List<int[]> mushrooms = new ArrayList<>();
    private final Map<UUID, Boolean> sneak = new HashMap<>();
    private final Map<UUID, Long> thrown = new HashMap<>();
    private final Map<UUID, Integer> gloom = new HashMap<>();
    /** Kammer, deren Feuer als naechstes brennen muss; n = Boss. */
    int next = 1;
    private boolean started, ambush, fight;
    private Pack pack = new Pack();
    private final Pack hunters = new Pack();
    long wick;
    private Duel duel;
    private long bossAt = -1;
    private int summons;

    Blind(Instance in) {
        super(in);
        n = 5 + tier() + (in.kind == Gate.Kind.RED ? 1 : 0);
        int rows = (n + COLS - 1) / COLS;
        gw = EDGE * 2 + PITCH * (COLS - 1);
        gd = EDGE + rows * PITCH + BOSS * 2 + 14;
        x0 = o.getX() + 8;
        z0 = o.getZ() + 8;
        y = o.getY();
        high = new byte[gw][gd];
        wick = 20L * (220 + 40 * n);
        // Nur Grundrisse, in denen jede Kammer erreichbar ist, aber keine zu frueh
        for (int t = 0; t < 60; t++) { dig(); if (sound()) break; }
    }

    // ── Grundriss ───────────────────────────────────────────────────────

    private void dig() {
        for (byte[] row : high) java.util.Arrays.fill(row, (byte) 0);
        node.clear();
        way.clear();
        doors.clear();
        nooks.clear();
        mushrooms.clear();
        for (int i = 0; i < n; i++) {
            int row = i / COLS, k = i % COLS, col = row % 2 == 0 ? k : COLS - 1 - k;
            node.add(new int[]{EDGE + col * PITCH + r.nextInt(7) - 3, EDGE + row * PITCH + r.nextInt(7) - 3, 6 + r.nextInt(4)});
        }
        int[] e = node.get(n - 1);
        int bx = Math.max(BOSS + 5, Math.min(gw - BOSS - 6, e[0] + r.nextInt(9) - 4));
        node.add(new int[]{bx, EDGE + ((n - 1) / COLS) * PITCH + PITCH - 4 + BOSS, BOSS});
        for (int i = 0; i <= n; i++) disc(node.get(i)[0], node.get(i)[1], node.get(i)[2], i == n ? 13 : 7);
        for (int i = 0; i < n; i++) {
            int[] a = node.get(i), b = node.get(i + 1);
            way.add(tunnel(a, b, Math.abs(a[0] - b[0]) > Math.abs(a[1] - b[1])));
        }
        // Sackgassen dorthin, wo noch Fels ist
        int want = 2 + tier() / 3;
        for (int t = 0; t < 120 && nooks.size() < want; t++) {
            int[] a = node.get(1 + r.nextInt(n - 1));
            double g = r.nextDouble() * Math.PI * 2;
            int d = a[2] + 11 + r.nextInt(4), tx = a[0] + (int) (Math.cos(g) * d), tz = a[1] + (int) (Math.sin(g) * d);
            if (tx < 8 || tz < 8 || tx > gw - 9 || tz > gd - 9) continue;
            boolean solid = true;
            for (int dx = -8; dx <= 8 && solid; dx++) for (int dz = -8; dz <= 8; dz++) if (tx + dx >= 0 && tz + dz >= 0 && tx + dx < gw && tz + dz < gd && dx * dx + dz * dz <= 64 && high[tx + dx][tz + dz] > 0) { solid = false; break; }
            // Der Gang dorthin darf keinen anderen Gang streifen
            for (int s = a[2] + 3; s < d - 4 && solid; s++) for (int w = -4; w <= 4; w++) {
                int px = a[0] + (int) Math.round(Math.cos(g) * s - Math.sin(g) * w), pz = a[1] + (int) Math.round(Math.sin(g) * s + Math.cos(g) * w);
                if (px < 1 || pz < 1 || px >= gw - 1 || pz >= gd - 1 || high[px][pz] > 0) { solid = false; break; }
            }
            if (!solid) continue;
            for (int s = a[2] - 2; s <= d; s++) disc(a[0] + (int) Math.round(Math.cos(g) * s), a[1] + (int) Math.round(Math.sin(g) * s), 1.6, 4);
            disc(tx, tz, 4, 5);
            nooks.add(new Nook(new BlockPos(x0 + tx, y + 1, z0 + tz)));
        }
        for (int i = 0; i < n; i++) doors.add(doorOf(i));
    }

    private boolean sound() {
        for (int k = 1; k <= n; k++) {
            boolean[][] no = new boolean[gw][gd];
            for (int[] m : mushrooms) no[m[0]][m[1]] = true;
            for (int d = k; d < n; d++) for (BlockPos b : doors.get(d)) no[b.getX() - x0][b.getZ() - z0] = true;
            Deque<int[]> q = new java.util.ArrayDeque<>();
            int[] from = node.get(k - 1), to = node.get(k);
            q.add(new int[]{from[0] + 2, from[1] + 1});
            no[from[0] + 2][from[1] + 1] = true;
            boolean hit = false;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                if (c[0] == to[0] + 2 && c[1] == to[1] + 1) hit = true;
                if (k < n && c[0] == node.get(k + 1)[0] + 2 && c[1] == node.get(k + 1)[1] + 1) return false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], z = c[1] + d[1];
                    if (x < 0 || z < 0 || x >= gw || z >= gd || high[x][z] == 0 || no[x][z]) continue;
                    no[x][z] = true;
                    q.add(new int[]{x, z});
                }
            }
            if (!hit) return false;
        }
        return true;
    }

    private void disc(int cx, int cz, double rad, int h) {
        int k = (int) Math.ceil(rad);
        for (int dx = -k; dx <= k; dx++) for (int dz = -k; dz <= k; dz++) {
            if (dx * dx + dz * dz > rad * rad + 0.5) continue;
            int x = cx + dx, z = cz + dz;
            if (x < 2 || z < 2 || x >= gw - 2 || z >= gd - 2) continue;
            high[x][z] = (byte) Math.max(high[x][z], h);
        }
    }

    /** Gewundener Gang; liefert seine Mittellinie. */
    private List<int[]> tunnel(int[] a, int[] b, boolean alongX) {
        List<int[]> out = new ArrayList<>();
        double sway = (4 + r.nextInt(5)) * (r.nextBoolean() ? 1 : -1);
        int steps = 2 * Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]));
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps, w = Math.sin(f * Math.PI * 2) * sway * Math.sin(f * Math.PI);
            int x = (int) Math.round(a[0] + (b[0] - a[0]) * f + (alongX ? 0 : w)), z = (int) Math.round(a[1] + (b[1] - a[1]) * f + (alongX ? w : 0));
            x = Math.max(5, Math.min(gw - 6, x));
            z = Math.max(5, Math.min(gd - 6, z));
            if (!out.isEmpty() && out.get(out.size() - 1)[0] == x && out.get(out.size() - 1)[1] == z) continue;
            out.add(new int[]{x, z});
            disc(x, z, 2.3, 4);
        }
        // Leuchtpilze am Wegrand, gerade weit genug auseinander, dass der naechste kaum zu sehen ist
        int gap = 11 + Math.min(4, tier() / 2), side = 1;
        for (int i = a[2] + 3; i < out.size() - b[2] - 2; i += gap) {
            int[] q = out.get(i), q2 = out.get(Math.min(out.size() - 1, i + 1));
            int nx = -(q2[1] - q[1]), nz = q2[0] - q[0];
            side = -side;
            int off = high[q[0] + nx * 2 * side][q[1] + nz * 2 * side] > 0 ? 2 : 1;
            mushrooms.add(new int[]{q[0] + nx * off * side, q[1] + nz * off * side});
        }
        return out;
    }

    /** Ausgang der Kammer i: geschlossen, bis das Feuer sicher brennt. */
    private Set<BlockPos> doorOf(int i) {
        int[] a = node.get(i);
        int[] at = null;
        for (int[] q : way.get(i)) { double d = Math.hypot(q[0] - a[0], q[1] - a[1]); if (d >= a[2] + 4.6) { at = q; break; } }
        Set<BlockPos> out = new HashSet<>();
        double far = Math.hypot(at[0] - a[0], at[1] - a[1]);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int x = at[0] + dx, z = at[1] + dz;
            if (x < 0 || z < 0 || x >= gw || z >= gd || high[x][z] == 0) continue;
            double d = Math.hypot(x - a[0], z - a[1]);
            if (Math.abs(d - far) <= 0.9) for (int h = 1; h <= high[x][z]; h++) out.add(new BlockPos(x0 + x, y + h, z0 + z));
        }
        return out;
    }

    private BlockPos at(int[] q) { return new BlockPos(x0 + q[0], y + 1, z0 + q[1]); }
    private boolean open(double wx, double wz) {
        int x = (int) Math.floor(wx) - x0, z = (int) Math.floor(wz) - z0;
        return x >= 0 && z >= 0 && x < gw && z < gd && high[x][z] > 0;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int x = x0 >> 4; x <= (x0 + gw) >> 4; x++) for (int z = z0 >> 4; z <= (z0 + gd) >> 4; z++) {
            int fx = x, fz = z;
            jobs.add(() -> l.getChunk(fx, fz));
        }
        for (int gx = 0; gx < gw; gx += 2) {
            int from = gx;
            jobs.add(() -> { for (int x = from; x < Math.min(gw, from + 2); x++) column(x); });
        }
        jobs.add(() -> {
            for (int[] m : mushrooms) {
                int x = m[0], z = m[1];
                if (high[x][z] == 0) continue;
                BlockPos b = at(m);
                boolean shut = false;
                for (Set<BlockPos> d : doors) if (d.contains(b)) shut = true;
                if (shut) continue;
                p.set(b, Blocks.MUSHROOM_STEM);
                p.set(b.above(), Blocks.SHROOMLIGHT);
                lamps.add(new Lamp(Special.at(b), 4, true));
            }
        });
        for (int i = 0; i <= n; i++) {
            int k = i;
            jobs.add(() -> chamber(k));
        }
        jobs.add(() -> { for (int i = 1; i < n; i++) for (BlockPos b : doors.get(i)) p.set(b, Blocks.CONCRETE.pick(DyeColor.BLACK)); });
    }

    private void column(int x) {
        for (int z = 0; z < gd; z++) {
            int h = high[x][z];
            if (h > 0) {
                p.set(x0 + x, y, z0 + z, p.floor());
                int top = h + (Math.floorMod(x * 31 + z * 17, 5) == 0 ? 2 : 1);
                for (int k = h + 1; k <= h + 2; k++) if (k >= top || k == h + 2) p.set(x0 + x, y + k, z0 + z, p.wall());
                continue;
            }
            int top = -1;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (x + dx >= 0 && z + dz >= 0 && x + dx < gw && z + dz < gd) top = Math.max(top, high[x + dx][z + dz]);
            if (top > 0) for (int k = 0; k <= top + 2; k++) p.set(x0 + x, y + k, z0 + z, p.wall());
        }
    }

    private void chamber(int i) {
        BlockPos c = at(node.get(i));
        int rad = node.get(i)[2];
        if (i == n) {
            for (int k = 0; k < 6; k++) {
                BlockPos b = lanternPos(k);
                p.set(b, th.wallAlt);
                p.set(b.above(), th.wallAlt);
                p.set(b.above(2), Blocks.LANTERN.defaultBlockState());
                lantern.add(new Lamp(Special.at(b), 6.5, false));
                p.set(b.above(2), Blocks.IRON_BLOCK);
            }
            p.disc(c.getX(), y, c.getZ(), 3, () -> th.wallAlt);
            return;
        }
        p.set(c, th.wallAlt);
        p.set(c.above(), bowl(i == 0));
        fire.add(new Lamp(Special.at(c), 8.5, i == 0));
        // Kerzen am Rand der Kammer weisen auf die Schale
        for (int k = 0; k < 3; k++) {
            double g = Math.PI * 2 * k / 3 + i;
            BlockPos b = c.offset((int) Math.round(Math.cos(g) * (rad - 1.5)), 0, (int) Math.round(Math.sin(g) * (rad - 1.5)));
            if (!l.getBlockState(b).isAir()) continue;
            p.set(b, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 2).setValue(BlockStateProperties.LIT, true));
            lamps.add(new Lamp(Special.at(b), 3, true));
        }
    }

    private static BlockState bowl(boolean on) { return Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, on); }
    BlockPos lanternPos(int k) {
        BlockPos c = at(node.get(n));
        double g = Math.PI * 2 * k / 6 + 0.5;
        return c.offset((int) Math.round(Math.cos(g) * 12), 0, (int) Math.round(Math.sin(g) * 12));
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override Vec3 start() { return fight ? Special.at(at(node.get(n))).add(0, 0, -BOSS + 3.0) : Special.at(at(node.get(Math.max(0, next - 1)))).add(2, 0, 1); }
    @Override int minutes() { return 8 + n * 2; }
    @Override int span() { return Math.max(gw, gd) + 20; }
    @Override boolean fallen(ServerPlayer q) { return !q.isSpectator() && q.getY() < y - 6; }
    @Override Vec3 back(ServerPlayer q) { return start(); }
    @Override boolean deadlyFall() { return false; }
    @Override boolean earned(BlockPos chest) { return true; }
    @Override
    Vec3 stray(Entity e) {
        if (open(e.getX(), e.getZ()) && e.getY() > y - 1 && e.getY() < y + 16) {
            if (!fight || Math.hypot(e.getX() - x0 - node.get(n)[0], e.getZ() - z0 - node.get(n)[1]) < BOSS + 1) return null;
        }
        return in(Math.min(next, n));
    }
    @Override String info() { return fight ? "Boss" : "Feuer " + (next - 1) + "/" + (n - 1); }
    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add(info());
        long s = Math.max(0, wick / 20);
        out.add(wick > 0 ? "Docht " + s / 60 + ":" + String.format("%02d", s % 60) : "Der Docht ist verbrannt");
        if (ambush) out.add(pack.alive.size() + " Gegner");
        return out;
    }

    /** Steht diese Stelle im Licht? */
    boolean lit(Vec3 v) {
        for (Lamp a : lamps) if (a.on && within(a.pos, v, a.rad)) return true;
        for (Lamp a : fire) if (a.on && within(a.pos, v, a.rad)) return true;
        for (Lamp a : lantern) if (a.on && within(a.pos, v, a.rad)) return true;
        for (Orb b : orbs) if (within(b.pos, v, 6.5)) return true;
        return false;
    }
    private static boolean within(Vec3 a, Vec3 b, double d) { double x = a.x - b.x, z = a.z - b.z; return x * x + z * z < d * d && Math.abs(a.y - b.y) < 10; }

    /** Freie Stelle in Kammer i. */
    private Vec3 in(int i) {
        int[] a = node.get(i);
        for (int t = 0; t < 40; t++) {
            double g = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * (a[2] - 2.5);
            BlockPos b = new BlockPos(x0 + a[0] + (int) Math.round(Math.cos(g) * d), y + 1, z0 + a[1] + (int) Math.round(Math.sin(g) * d));
            if (open(b.getX(), b.getZ()) && l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()) return Special.at(b);
        }
        return Special.at(at(a)).add(1, 0, 1);
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (!started) {
            started = true;
            title(inside, "BLINDFLUG", ChatFormatting.DARK_GRAY, "Schleichen wirft Licht");
            sound(inside, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
        }
        if (wick > 0) wick--;
        if (wick == 1) { title(inside, "", ChatFormatting.DARK_RED, "Der Docht ist verbrannt"); sound(inside, SoundEvents.WARDEN_EMERGE, 1f, 0.6f); }
        for (ServerPlayer q : inside) {
            if (age % 30 == 0) { q.removeEffect(MobEffects.NIGHT_VISION); q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false)); }
            throwing(q);
        }
        for (Orb b : new ArrayList<>(orbs)) { b.tick(); if (Tasks.tick >= b.until) { b.end(); orbs.remove(b); } }
        if (age % 20 == 0) for (Lamp a : lamps) if (r.nextInt(3) == 0) l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, a.pos.x, a.pos.y + 1.5, a.pos.z, 1, 0.6, 0.4, 0.6, 0);
        dark(inside);
        nooks(inside);
        if (fight) { boss(inside); return; }
        if (next >= n) {
            // Alle Feuer brennen: der Weg zum Boss ist frei
            int[] b = node.get(n);
            for (ServerPlayer q : inside) if (Math.hypot(q.getX() - x0 - b[0] - 0.5, q.getZ() - z0 - b[1] - 0.5) < BOSS - 4) { startBoss(inside); return; }
            return;
        }
        Lamp f = fire.get(next);
        if (!ambush) {
            for (ServerPlayer q : inside) if (!q.isSpectator() && within(q.position(), f.pos, 3)) { kindle(inside, f); break; }
            return;
        }
        // Im Hinterhalt flackert das Feuer
        boolean on = age % 130 < 85;
        if (on != f.on) glow(next, on);
        if (!pack.done()) return;
        ambush = false;
        glow(next, true);
        xp(inside, 20, "Feuer");
        sound(inside, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.2f);
        for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.25f);
        door(next, false);
        next++;
    }

    private void glow(int i, boolean on) {
        fire.get(i).on = on;
        p.live(at(node.get(i)).above(), bowl(on));
        l.playSound(null, at(node.get(i)), on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.8f);
    }

    private void door(int i, boolean shut) {
        for (BlockPos b : doors.get(i)) {
            p.live(b, (shut ? Blocks.CONCRETE.pick(DyeColor.BLACK) : Blocks.AIR).defaultBlockState());
            if (!shut && r.nextInt(3) == 0) l.sendParticles(ParticleTypes.SQUID_INK, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private void kindle(List<ServerPlayer> inside, Lamp f) {
        ambush = true;
        glow(next, true);
        wick += 20 * 30;
        pack = new Pack();
        int k = few(4 + tier() + (players() - 1) * 3);
        for (int i = 0; i < k; i++) pack.add(spawn(mob(), in(next), 0.9, 1));
        for (int i = 0; i < 1 + tier() / 4; i++) if (next % 2 == 0 || tier() > 3) pack.add(spawn(elite(), in(next), 0.9, 1));
        sound(inside, SoundEvents.WARDEN_ROAR, 0.6f, 1.2f);
    }

    // ── Lichtkugeln ─────────────────────────────────────────────────────

    private void throwing(ServerPlayer q) {
        boolean now = q.isShiftKeyDown(), was = Boolean.TRUE.equals(sneak.put(q.getUUID(), now));
        if (!now || was || q.isSpectator() || thrown.getOrDefault(q.getUUID(), 0L) > Tasks.tick) return;
        thrown.put(q.getUUID(), Tasks.tick + 16);
        cost(q, 20L * (6 + tier() / 3));
        Orb b = new Orb();
        b.pos = q.getEyePosition();
        b.vel = q.getLookAngle().scale(0.85);
        b.show = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (b.show != null) {
            b.show.setItemStack(new ItemStack(Items.GLOWSTONE_DUST));
            b.show.setPos(b.pos.x, b.pos.y, b.pos.z);
            b.show.setBrightnessOverride(new Brightness(15, 15));
            b.show.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            b.show.setGlowingTag(true);
            b.show.setGlowColorOverride(0xffe8a0);
            b.show.addTag("fs_deko");
            l.addFreshEntity(b.show);
        }
        orbs.add(b);
        while (orbs.size() > 8 + players() * 4) orbs.remove(0).end();
        l.playSound(null, q.blockPosition(), SoundEvents.ALLAY_ITEM_TAKEN, SoundSource.PLAYERS, 0.7f, 1.4f);
    }

    /** Licht kostet Docht; ist er verbrannt, kostet es Blut. */
    private void cost(ServerPlayer q, long ticks) {
        if (in.timeLimitTicks > 0) in.timeLimitTicks -= ticks / 2;
        if (wick > 0) wick = Math.max(2, wick - ticks);
        else q.hurtServer(l, l.damageSources().magic(), Math.min(q.getHealth() - 1, q.getMaxHealth() * 0.08f));
    }

    // ── Wesen der Finsternis ────────────────────────────────────────────

    private static final SoundEvent[] VOICE = {SoundEvents.WARDEN_STEP, SoundEvents.SPIDER_STEP, SoundEvents.WARDEN_SNIFF, SoundEvents.SILVERFISH_STEP, SoundEvents.SCULK_CLICKING};

    private void dark(List<ServerPlayer> inside) {
        hunters.update();
        // Wer lange im Dunkeln steht, lockt sie an
        int cap = 2 + tier() / 2 + players() + (wick == 0 ? 6 : 0);
        if (age % 20 == 0) for (ServerPlayer q : inside) {
            if (q.isSpectator()) continue;
            int g = lit(q.position()) ? Math.max(0, gloom.getOrDefault(q.getUUID(), 0) - 2) : gloom.getOrDefault(q.getUUID(), 0) + 1;
            gloom.put(q.getUUID(), g);
            if (g >= Math.max(5, 11 - tier() / 2) && hunters.alive.size() < cap && !ambush) {
                Vec3 v = lurk(q);
                if (v == null) continue;
                gloom.put(q.getUUID(), 0);
                hunters.add(spawn(mob(), v, 0.85, 1.05));
                Msg.privateSound(q, SoundEvents.WARDEN_SNIFF, 0.8f, 0.6f);
            }
        }
        if (wick == 0 && age % 140 == 0 && !inside.isEmpty() && hunters.alive.size() < 18) {
            ServerPlayer q = inside.get(r.nextInt(inside.size()));
            Vec3 v = lurk(q);
            if (v != null) hunters.add(spawn(r.nextInt(5) == 0 ? elite() : mob(), v, 1.1, 1.1));
        }
        if (age % 5 == 0) {
            for (UUID id : hunters.alive) if (l.getEntity(id) instanceof Mob m) creature(m, inside, true);
            for (UUID id : pack.alive) if (l.getEntity(id) instanceof Mob m) creature(m, inside, false);
        }
    }

    private void creature(Mob m, List<ServerPlayer> inside, boolean hunter) {
        boolean light = lit(m.position());
        if (!light) {
            if (!m.isInvisible()) m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20 * 60, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 0, false, false));
        } else {
            m.removeEffect(MobEffects.INVISIBILITY);
            m.removeEffect(MobEffects.SPEED);
        }
        // Die Jaeger kommen nur dorthin, wo kein Licht ist
        if (hunter) {
            ServerPlayer prey = null;
            double bd = 1e9;
            for (ServerPlayer q : inside) if (!q.isSpectator() && !q.isCreative() && !lit(q.position()) && q.distanceToSqr(m) < bd) { bd = q.distanceToSqr(m); prey = q; }
            m.setTarget(prey);
            if (light) {
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 3, false, false));
                m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, false));
                l.sendParticles(ParticleTypes.SMOKE, m.getX(), m.getY() + 1, m.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
                if (age % 40 == 0) m.hurtServer(l, l.damageSources().magic(), m.getMaxHealth() * 0.03f);
            }
        }
        if (age % 25 == 0) l.playSound(null, m.blockPosition(), VOICE[Math.floorMod(m.getId(), VOICE.length)], SoundSource.HOSTILE, 1.1f, 0.7f + Math.floorMod(m.getId(), 5) * 0.12f);
    }

    /** Dunkle Stelle in der Naehe eines Spielers, vom Spieler aus erreichbar. */
    private Vec3 lurk(ServerPlayer q) {
        int sx = q.getBlockX() - x0, sz = q.getBlockZ() - z0;
        List<int[]> found = new ArrayList<>();
        Deque<int[]> st = new java.util.ArrayDeque<>();
        Set<Integer> seen = new HashSet<>();
        st.add(new int[]{sx, sz, 0});
        seen.add(sx * 1000 + sz);
        while (!st.isEmpty()) {
            int[] c = st.poll();
            if (c[2] >= 9) found.add(c);
            if (c[2] >= 15) continue;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (x < 0 || z < 0 || x >= gw || z >= gd || high[x][z] == 0 || !seen.add(x * 1000 + z)) continue;
                BlockPos b = new BlockPos(x0 + x, y + 1, z0 + z);
                if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) continue;
                st.add(new int[]{x, z, c[2] + 1});
            }
        }
        for (int t = 0; t < 20 && !found.isEmpty(); t++) {
            int[] c = found.get(r.nextInt(found.size()));
            Vec3 v = Special.at(new BlockPos(x0 + c[0], y + 1, z0 + c[1]));
            if (!lit(v)) return v;
        }
        return null;
    }

    private void nooks(List<ServerPlayer> inside) {
        for (Nook k : nooks) {
            if (k.done) continue;
            if (k.pack == null) {
                for (ServerPlayer q : inside) if (q.distanceToSqr(Special.at(k.c)) < 20) {
                    k.pack = new Pack();
                    for (int i = 0; i < 3 + tier() / 2 + players() - 1; i++) k.pack.add(spawn(i == 0 ? elite() : mob(), Special.at(k.c).add(r.nextInt(3) - 1, 0, r.nextInt(3) - 1), 0.85, 1));
                    sound(inside, SoundEvents.SCULK_CLICKING, 1f, 0.6f);
                    break;
                }
                continue;
            }
            if (!k.pack.done()) continue;
            k.done = true;
            chest(k.c, 0);
            lamps.add(new Lamp(Special.at(k.c), 4, true));
            p.light(k.c.getX(), k.c.getY() + 2, k.c.getZ(), 11);
        }
    }

    // ── Boss ────────────────────────────────────────────────────────────

    private void startBoss(List<ServerPlayer> inside) {
        fight = true;
        door(n - 1, true);
        Vec3 s = start();
        int[] b = node.get(n);
        for (ServerPlayer q : inside) if (Math.hypot(q.getX() - x0 - b[0] - 0.5, q.getZ() - z0 - b[1] - 0.5) > BOSS) pull(q, s);
        title(inside, "IM DUNKELN", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WARDEN_EMERGE, 1f, 0.7f);
        for (int k = 0; k < 6; k += 2) lamp(k, true);
        bossAt = Tasks.tick + 60;
    }

    private void pull(ServerPlayer q, Vec3 s) {
        q.teleportTo(l, s.x, s.y, s.z, Set.of(), q.getYRot(), q.getXRot(), true);
        q.fallDistance = 0;
    }

    private void lamp(int k, boolean on) {
        lantern.get(k).on = on;
        burn[k] = Tasks.tick + Math.max(180, 340 - tier() * 14);
        p.live(lanternPos(k).above(2), (on ? Blocks.SHROOMLIGHT : Blocks.IRON_BLOCK).defaultBlockState());
        l.playSound(null, lanternPos(k), on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.8f);
    }

    private void boss(List<ServerPlayer> inside) {
        Vec3 c = Special.at(at(node.get(n)));
        if (age % 20 == 0) for (ServerPlayer q : inside) if (!q.isSpectator() && !within(q.position(), c, BOSS + 1.5)) pull(q, start());
        for (int k = 0; k < 6; k++) {
            Lamp a = lantern.get(k);
            if (a.on && Tasks.tick >= burn[k]) lamp(k, false);
            else if (!a.on && age % 5 == 0) for (ServerPlayer q : inside) if (!q.isSpectator() && within(q.position(), a.pos, 2.4)) { lamp(k, true); wick = wick > 0 ? Math.max(2, wick - 60) : 0; break; }
        }
        if (duel == null) {
            if (Tasks.tick < bossAt) return;
            duel = new Duel(this, th.boss, 1.1, 1.1, c, BOSS, 12);
            duel.spawn();
            return;
        }
        if (duel.tick()) {
            for (UUID id : hunters.alive) if (l.getEntity(id) instanceof Mob m) m.discard();
            for (int k = 0; k < 6; k++) lamp(k, true);
            for (ServerPlayer q : inside) q.removeEffect(MobEffects.DARKNESS);
            BlockPos b = at(node.get(n));
            for (int dx = -12; dx <= 12; dx += 6) for (int dz = -12; dz <= 12; dz += 6) p.light(b.getX() + dx, y + 6, b.getZ() + dz, 14);
            chest(b.offset(-3, 0, 0), 0);
            chest(b.offset(3, 0, 0), 0);
            if (wick > 0 || tier() >= 4) chest(b.offset(0, 0, 3), 0);
            in.finish(b.offset(0, 0, -6));
            return;
        }
        Mob m = duel.mob();
        if (m == null) return;
        boolean light = lit(m.position());
        if (age % 5 == 0) {
            if (light) { m.removeEffect(MobEffects.RESISTANCE); m.removeEffect(MobEffects.INVISIBILITY); m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 0, false, false)); }
            else { m.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20, 3, false, false)); m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false)); }
        }
        if (!light && age % 18 == 0) l.playSound(null, m.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 0.8f);
        // Er blaest Laternen aus, neben denen er steht
        if (age % Math.max(80, 170 - tier() * 8) == 0) for (int k = 0; k < 6; k++) if (lantern.get(k).on && within(m.position(), lantern.get(k).pos, 4)) { lamp(k, false); break; }
        if (duel.frac() < (summons == 0 ? 0.66f : 0.33f) && summons < 2) {
            summons++;
            for (int i = 0; i < 3 + tier() / 2 + players(); i++) hunters.add(spawn(mob(), in(n), 0.8, 1));
            sound(inside, SoundEvents.WARDEN_ROAR, 1f, 0.8f);
        }
        if (duel.frac() < 0.5f && age % Math.max(50, 110 - tier() * 6) == 0 && !inside.isEmpty()) Hazard.strike(l, inside.get(r.nextInt(inside.size())), r, 2.4, 2.5 + rank.power, 26);
    }

    @Override void close() { for (Orb b : orbs) b.end(); orbs.clear(); Duel.sweep(this); }
}
