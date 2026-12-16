package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Kettenreaktion: Raeume mit Schaltern, Platten, Lasern und Folgen. Jeder
 * Fehler veraendert den Rest des Weges fuer immer: mehr Gegner, zerbrochene
 * Bruecken, Fluten oder umgedrehte Regeln. Wer wenige macht, findet am Ende
 * die Schatzkammer offen.
 */
final class Chain extends Special {
    private static final int PITCH = 46, H = 12, RA = 22;

    enum Kind { FOLGE, FELD, LASER, SCHALTER, PLATTEN, FARBE }

    private static final DyeColor[] COL = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.LIME};
    private static final String[] COLN = {"ROT", "BLAU", "GELB", "GRÜN"};
    private static final ChatFormatting[] COLF = {ChatFormatting.RED, ChatFormatting.BLUE, ChatFormatting.YELLOW, ChatFormatting.GREEN};
    private static final int[] RGB = {0xff3030, 0x3050ff, 0xffe030, 0x50ff50};
    private static final int[][] EIGHT = {{6, 0}, {6, 6}, {0, 6}, {-6, 6}, {-6, 0}, {-6, -6}, {0, -6}, {6, -6}};

    /** Ein Raum mit seiner Aufgabe. */
    final class Room {
        final int i, zc;
        final Kind kind;
        final Deque<Runnable> q = new ArrayDeque<>();
        int state; // 0 wartet, 1 Aufgabe, 2 Kampf, 3 offen
        boolean flip;
        int water;
        // FOLGE, SCHALTER
        final List<Integer> song = new ArrayList<>();
        // FELD
        final boolean[] bad = new boolean[25], got = new boolean[25];
        Room(int i, Kind kind) { this.i = i; this.kind = kind; zc = z0 + 26 + i * PITCH; }
        BlockPos mid() { return new BlockPos(cx, y - 2, zc); }
    }

    private final int cx, y, z0;
    final List<Room> rooms = new ArrayList<>();
    int cur;
    /** Folgen der Fehler. */
    int errors, more, bridge, flood;
    boolean flip;
    private long lastError = -100, t0;
    private Pack pack = new Pack();
    private boolean begun, hall, fight, rich, won;
    private Duel duel;
    private long bossAt = -1;
    private int calls;
    private final Deque<Runnable> end = new ArrayDeque<>();
    // Zustand der laufenden Aufgabe
    private int step, plate = -1, round, color, phase;
    private boolean show;
    private final boolean[] held = new boolean[8];
    private final Map<UUID, Integer> tile = new HashMap<>();
    private record Beam(int dz, int type, int period, int shift) {}
    private final List<Beam> beams = new ArrayList<>();
    private final Map<UUID, Long> thrown = new HashMap<>();

    Chain(Instance in) {
        super(in);
        cx = o.getX() + 60;
        y = o.getY() + 4;
        z0 = o.getZ() + 6;
        int n = 4 + tier();
        List<Kind> bag = new ArrayList<>();
        Kind last = null;
        for (int i = 0; i < n; i++) {
            if (bag.isEmpty()) { bag.addAll(List.of(Kind.values())); if (in.kind == Gate.Kind.PARKOUR) bag.add(Kind.LASER); Collections.shuffle(bag, new java.util.Random(r.nextLong())); if (bag.get(0) == last) Collections.reverse(bag); }
            last = bag.remove(0);
            rooms.add(new Room(i, last));
        }
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        for (Room v : rooms) blueprint(v);
        finale();
        for (int z = z0; z < rooms.get(0).zc - 14; z += 5) { int from = z; jobs.add(() -> { for (int k = from; k < Math.min(from + 5, rooms.get(0).zc - 14); k++) corridor(k, k == z0); }); }
        for (int i = 0; i < 2; i++) { jobs.addAll(rooms.get(i).q); rooms.get(i).q.clear(); }
    }

    private void chunks(Deque<Runnable> q, int za, int zb, int rx) {
        for (int x = (cx - rx) >> 4; x <= (cx + rx) >> 4; x++) for (int z = za >> 4; z <= zb >> 4; z++) { int fx = x, fz = z; q.add(() -> l.getChunk(fx, fz)); }
    }

    private void blueprint(Room v) {
        chunks(v.q, v.zc - 15, v.zc + 32, 16);
        for (int d = -14; d <= 14; d += 2) {
            int from = d;
            v.q.add(() -> { for (int dz = from; dz < from + 2 && dz <= 14; dz++) for (int dx = -14; dx <= 14; dx++) cell(v, dx, dz); });
        }
        v.q.add(() -> {
            for (int dx = -10; dx <= 10; dx += 5) for (int dz = -10; dz <= 10; dz += 5) { p.light(cx + dx, y + 8, v.zc + dz, 14); if (Math.abs(dx) < 9 && Math.abs(dz) < 9) p.light(cx + dx, y + 3, v.zc + dz, 13); }
            for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) { p.pillar(cx + s * 12, y + 1, y + H - 1, v.zc + e * 12, () -> th.wallAlt); p.set(cx + s * 12, y + 5, v.zc + e * 12, th.light); }
            for (BlockPos b : door(v.zc + 14)) p.set(b, Blocks.STAINED_GLASS.pick(DyeColor.RED));
            for (BlockPos b : door(v.zc - 14)) p.set(b, Blocks.AIR);
        });
        v.q.add(() -> dress(v));
        for (int z = v.zc + 15; z <= v.zc + 31; z += 6) { int from = z; v.q.add(() -> { for (int k = from; k < from + 6 && k <= v.zc + 31; k++) corridor(k, false); }); }
        v.q.add(() -> chasm(v, false));
    }

    private void cell(Room v, int dx, int dz) {
        int d = Math.max(Math.abs(dx), Math.abs(dz)), x = cx + dx, z = v.zc + dz;
        if (d == 14) { for (int h = -3; h <= H; h++) p.set(x, y + h, z, h == 4 && Math.floorMod(dx + dz, 6) == 0 ? th.light : h == 1 || h == 8 ? th.wallAlt : p.wall()); return; }
        int f = d >= 10 ? 0 : d == 9 ? -1 : -2;
        for (int h = -3; h <= f; h++) p.set(x, y + h, z, h == f ? d >= 10 ? d == 10 ? th.wallAlt : p.floor() : d == 9 ? th.wallAlt : th.floorAlt : th.wall);
        p.set(x, y + H, z, Math.floorMod(dx, 5) == 0 && Math.floorMod(dz, 5) == 0 ? th.light : p.wall());
    }

    private void corridor(int z, boolean shut) {
        for (int dx = -4; dx <= 4; dx++) {
            boolean w = Math.abs(dx) == 4;
            p.set(cx + dx, y, z, Math.abs(dx) == 2 ? th.wallAlt : p.floor());
            p.set(cx + dx, y - 1, z, th.wall);
            for (int h = 1; h <= 7; h++) p.set(cx + dx, y + h, z, w || h == 7 || shut ? h == 3 && Math.floorMod(z, 5) == 0 ? th.light : p.wall() : Blocks.AIR);
        }
        if (!shut && Math.floorMod(z, 4) == 0) p.light(cx, y + 5, z, 13);
    }

    private List<BlockPos> door(int z) {
        List<BlockPos> out = new ArrayList<>();
        for (int h = 1; h <= 5; h++) for (int dx = -3; dx <= 3; dx++) out.add(new BlockPos(cx + dx, y + h, z));
        return out;
    }

    /** Steht dieses Feld der Bruecke noch? k laeuft von 0 bis 8. */
    private boolean stands(int dx, int k) {
        if (Math.abs(dx) > (bridge >= 3 ? 0 : 1)) return false;
        return switch (bridge) {
            case 0 -> true;
            case 1 -> k != 3 && k != 4;
            case 2 -> k != 2 && k != 3 && k != 6 && k != 7;
            default -> k < 1 || k > 3 && k < 6 || k > 7;
        };
    }

    /** Schlucht im Gang hinter Raum v; live = waehrend des Spiels zerbrechend. */
    private void chasm(Room v, boolean live) {
        for (int k = 0; k <= 8; k++) {
            int z = v.zc + 19 + k;
            for (int dx = -4; dx <= 4; dx++) {
                BlockPos b = new BlockPos(cx + dx, y, z);
                if (Math.abs(dx) == 4) { if (!live) for (int h = -12; h <= 0; h++) p.set(b.above(h), p.wall()); continue; }
                boolean on = stands(dx, k);
                if (!live) { p.set(b, on ? th.wallAlt : Blocks.AIR); p.set(b.below(), Blocks.AIR); continue; }
                if (on || l.getBlockState(b).isAir()) continue;
                p.live(b, Blocks.AIR.defaultBlockState());
                l.sendParticles(ParticleTypes.LARGE_SMOKE, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
            }
        }
        if (!live) for (int dx = -3; dx <= 3; dx++) for (int h = -12; h <= -1; h++) { p.set(cx + dx, y + h, v.zc + 18, p.wall()); p.set(cx + dx, y + h, v.zc + 28, p.wall()); }
    }

    private BlockPos lever(Room v, int k) {
        double a = Math.PI * 2 * k / 5 - Math.PI / 2;
        return new BlockPos(cx + (int) Math.round(Math.cos(a) * 6), y + 2, v.zc + (int) Math.round(Math.sin(a) * 6));
    }
    private static BlockState leverState(boolean on) { return Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR).setValue(BlockStateProperties.POWERED, on); }

    private void patch(Room v, int dx, int dz, int rad, Block b) { for (int a = -rad; a <= rad; a++) for (int e = -rad; e <= rad; e++) p.set(cx + dx + a, y - 2, v.zc + dz + e, b); }
    private static int[] four(int k) { return new int[][]{{6, 0}, {-6, 0}, {0, 6}, {0, -6}}[k]; }
    private static int colorAt(int dx, int dz) { return Math.floorMod(Math.floorDiv(dx, 3) * 3 + Math.floorDiv(dz, 3) * 5 + (dx + dz > 3 ? 1 : 0), 4); }

    private void dress(Room v) {
        switch (v.kind) {
            case FOLGE -> { for (int k = 0; k < 4; k++) patch(v, four(k)[0], four(k)[1], 1, Blocks.CONCRETE.pick(COL[k])); }
            case FELD -> {
                int n = Math.min(11, 7 + tier() / 2);
                do {
                    java.util.Arrays.fill(v.bad, false);
                    for (int k = 0; k < n; k++) v.bad[r.nextInt(25)] = true;
                } while (!solvable(v.bad));
                for (int k = 0; k < 25; k++) field(v, k, Blocks.CONCRETE.pick(DyeColor.GRAY));
            }
            case SCHALTER -> {
                for (int k = 1; k <= 5; k++) v.song.add(k);
                Collections.shuffle(v.song, new java.util.Random(r.nextLong()));
                for (int k = 0; k < 5; k++) {
                    BlockPos b = lever(v, k);
                    p.pillar(b.getX(), y - 1, y + 1, b.getZ(), () -> th.wallAlt);
                    p.set(b, leverState(false));
                    for (int h = 0; h < v.song.get(k); h++) p.set(b.getX(), y + H - 1 - h, b.getZ(), th.light);
                }
            }
            case PLATTEN -> { for (int[] q : EIGHT) patch(v, q[0], q[1], 1, Blocks.CONCRETE.pick(DyeColor.GRAY)); }
            case FARBE -> { for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) p.set(cx + dx, y - 2, v.zc + dz, Blocks.CONCRETE.pick(COL[colorAt(dx, dz)])); }
            case LASER -> { for (int dx = -13; dx <= 13; dx++) for (int s = -1; s <= 1; s += 2) { p.set(cx + dx, y, v.zc + s * 11, Blocks.REDSTONE_BLOCK); } }
        }
    }

    private void field(Room v, int k, Block b) { patch(v, (k % 5 - 2) * 3, (k / 5 - 2) * 3, 1, b); }

    /** Jedes erlaubte Feld ist vom Rand aus ueber erlaubte Felder erreichbar. */
    private static boolean solvable(boolean[] bad) {
        boolean[] seen = new boolean[25];
        Deque<Integer> st = new ArrayDeque<>();
        for (int k = 0; k < 25; k++) if (!bad[k] && (k % 5 == 0 || k % 5 == 4 || k < 5 || k >= 20)) { seen[k] = true; st.add(k); }
        while (!st.isEmpty()) {
            int k = st.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = k % 5 + d[0], z = k / 5 + d[1];
                if (x < 0 || z < 0 || x > 4 || z > 4 || bad[z * 5 + x] || seen[z * 5 + x]) continue;
                seen[z * 5 + x] = true;
                st.add(z * 5 + x);
            }
        }
        for (int k = 0; k < 25; k++) if (!bad[k] && !seen[k]) return false;
        return true;
    }

    // Vorhalle mit Schatzkammer, dann die Arena
    private int hallZ() { return rooms.get(rooms.size() - 1).zc + PITCH - 4; }
    private int arenaZ() { return hallZ() + 10 + 4 + RA; }
    private BlockPos vault() { return new BlockPos(cx - 20, y + 1, hallZ()); }
    private List<BlockPos> vaultDoor() { List<BlockPos> out = new ArrayList<>(); for (int h = 1; h <= 4; h++) for (int dz = -2; dz <= 2; dz++) for (int x = 10; x <= 13; x++) out.add(new BlockPos(cx - x, y + h, hallZ() + dz)); return out; }

    private void finale() {
        int hz = hallZ(), az = arenaZ();
        chunks(end, hz - 12, az + RA + 4, 30);
        for (int d = -10; d <= 10; d += 3) {
            int from = d;
            end.add(() -> {
                for (int dz = from; dz < from + 3 && dz <= 10; dz++) for (int dx = -10; dx <= 10; dx++) {
                    boolean w = Math.abs(dx) == 10 || Math.abs(dz) == 10;
                    p.set(cx + dx, y, hz + dz, Math.abs(dx) == Math.abs(dz) ? th.wallAlt : p.floor());
                    if (w) for (int h = 1; h <= 10; h++) p.set(cx + dx, y + h, hz + dz, h == 4 && Math.floorMod(dx + dz, 5) == 0 ? th.light : p.wall());
                    p.set(cx + dx, y + 10, hz + dz, th.wall);
                }
            });
        }
        end.add(() -> {
            p.light(cx, y + 5, hz, 14); p.light(cx + 6, y + 5, hz + 6, 13); p.light(cx - 6, y + 5, hz - 6, 13);
            // Schatzkammer hinter Gittern
            BlockPos v = vault();
            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
                boolean w = Math.abs(dx) == 7 || Math.abs(dz) == 7;
                p.set(v.getX() + dx, y, v.getZ() + dz, (dx + dz) % 2 == 0 ? Blocks.GOLD_BLOCK : th.floorAlt);
                for (int h = 1; h <= 7; h++) if (w || h == 7) p.set(v.getX() + dx, y + h, v.getZ() + dz, h == 7 ? th.light : p.wall());
            }
            for (int h = 0; h <= 5; h++) for (int dz = -3; dz <= 3; dz++) for (int x = 10; x <= 13; x++) p.set(cx - x, y + h, hz + dz, h == 0 ? th.floorAlt : Math.abs(dz) == 3 || h == 5 ? th.wallAlt : x == 11 || x == 12 ? Blocks.IRON_BARS : Blocks.AIR);
        });
        for (int d = -RA; d <= RA; d += 2) {
            int from = d;
            end.add(() -> {
                for (int dz = from; dz < from + 2 && dz <= RA; dz++) for (int dx = -RA; dx <= RA; dx++) {
                    double dd = Math.sqrt(dx * dx + dz * dz);
                    if (dd > RA + 0.5) continue;
                    p.set(cx + dx, y, az + dz, Math.floorMod((int) dd, 7) == 0 ? th.wallAlt : Math.abs(dx) == Math.abs(dz) ? th.floorAlt : p.floor());
                    p.set(cx + dx, y - 1, az + dz, th.wall);
                    p.set(cx + dx, y + 19, az + dz, r.nextFloat() < 0.06f ? th.light : th.wall);
                }
            });
        }
        for (int h = 1; h <= 17; h += 3) {
            int hh = h;
            end.add(() -> { for (int e = 0; e < 3; e++) { int yy = hh + e; p.ring(cx, y + yy, az, RA + 0.4, RA + 1.7, () -> yy % 6 == 0 ? th.wallAlt : r.nextFloat() < 0.03f ? th.light : p.wall()); } });
        }
        end.add(() -> p.ring(cx, y + 19, az, RA, RA + 1.7, () -> th.wall));
        end.add(() -> {
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * (i + 0.5) / 10;
                int x = cx + (int) Math.round(Math.cos(a) * (RA - 2)), z = az + (int) Math.round(Math.sin(a) * (RA - 2));
                if (Math.abs(x - cx) < 5) continue;
                p.pillar(x, y + 1, y + 12, z, p::wall);
                p.set(x, y + 5, z, th.light);
            }
            for (int dx = -18; dx <= 18; dx += 6) for (int dz = -18; dz <= 18; dz += 6) if (dx * dx + dz * dz < 400) p.light(cx + dx, y + 8, az + dz, 14);
            // Gaenge zwischen letztem Raum, Vorhalle und Arena
            for (int z = rooms.get(rooms.size() - 1).zc + 32; z <= hz - 11; z++) corridor(z, false);
            for (BlockPos b : door(hz - 10)) p.set(b, Blocks.AIR);
            for (BlockPos b : door(hz + 10)) p.set(b, Blocks.AIR);
            for (int z = hz + 11; z <= az - RA + 1; z++) corridor(z, false);
        });
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    private int limit() { return 1 + tier() / 4; }
    Room room() { return cur < rooms.size() ? rooms.get(cur) : null; }

    @Override
    Vec3 start() {
        if (fight) return new Vec3(cx + 0.5, y + 1, arenaZ() - RA + 4.5);
        Room v = room();
        if (v == null) return new Vec3(cx + 0.5, y + 1, hallZ() - 7.5);
        return cur == 0 && v.state == 0 ? new Vec3(cx + 0.5, y + 1, z0 + 3.5) : new Vec3(cx + 0.5, y + 1, v.zc - 11.5);
    }
    @Override int minutes() { return 8 + rooms.size() * 2; }
    @Override int span() { return arenaZ() + RA + 10 - o.getZ(); }
    @Override boolean fallen(ServerPlayer q) { return !q.isSpectator() && q.getY() < y - 7; }
    @Override float fallDamage() { return 3f + tier(); }
    @Override boolean deadlyFall() { return false; }
    @Override
    Vec3 back(ServerPlayer q) {
        for (Room v : rooms) if (v.i < cur && q.getZ() > v.zc + 15 && q.getZ() < v.zc + 32) return new Vec3(cx + 0.5, y + 1, v.zc + 16.5);
        return start();
    }
    @Override
    Vec3 stray(Entity e) {
        if (fight) {
            double dx = e.getX() - cx - 0.5, dz = e.getZ() - arenaZ() - 0.5;
            return dx * dx + dz * dz > (RA + 0.5) * (RA + 0.5) || e.getY() < y - 1 || e.getY() > y + 18 ? new Vec3(cx + 0.5 + r.nextInt(9) - 4, y + 1, arenaZ() + 0.5 + r.nextInt(9) - 4) : null;
        }
        Room v = room();
        if (v == null || Math.abs(e.getX() - cx - 0.5) < 14 && Math.abs(e.getZ() - v.zc - 0.5) < 14 && e.getY() > y - 3 && e.getY() < y + H) return null;
        return spot(v);
    }
    @Override String info() { return fight ? "Endkampf" : "Raum " + Math.min(rooms.size(), cur + 1) + "/" + rooms.size() + ", Fehler " + errors; }
    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add(fight ? "Endkampf" : "Raum " + Math.min(rooms.size(), cur + 1) + "/" + rooms.size());
        out.add("Fehler " + errors + ", Schatz bis " + limit());
        if (more > 0) out.add("Mehr Feinde " + Msg.roman(Math.min(10, more)));
        if (bridge > 0) out.add("Brüche " + Msg.roman(bridge));
        if (flood > 0) out.add("Flut " + Msg.roman(flood));
        if (flip) out.add("Umgedrehte Regeln");
        return out;
    }

    /** Freie Stelle auf dem Rand oder im Becken des Raums. */
    private Vec3 spot(Room v) {
        for (int t = 0; t < 30; t++) {
            int dx = r.nextInt(23) - 11, dz = r.nextInt(23) - 11, d = Math.max(Math.abs(dx), Math.abs(dz));
            BlockPos b = new BlockPos(cx + dx, y + (d >= 10 ? 1 : d == 9 ? 0 : -1), v.zc + dz);
            if (l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()) return Special.at(b);
        }
        return new Vec3(cx + 0.5, y + 1, v.zc - 11.5);
    }

    // ── Fehler und ihre Folgen ──────────────────────────────────────────

    private void error(List<ServerPlayer> inside, ServerPlayer who) {
        if (Tasks.tick - lastError < 25) return;
        lastError = Tasks.tick;
        errors++;
        List<Integer> can = new ArrayList<>();
        if (more < 6) { can.add(0); can.add(0); }
        if (bridge < 3) can.add(1);
        if (flood < 2) can.add(2);
        if (!flip && errors > 1) can.add(3);
        int k = can.isEmpty() ? 0 : can.get(r.nextInt(can.size()));
        String t = switch (k) {
            case 1 -> { bridge++; for (Room v : rooms) if (v.i >= cur && v.q.isEmpty()) chasm(v, true); yield "Die Brücken brechen"; }
            case 2 -> { flood++; yield "Die Flut steigt"; }
            case 3 -> { flip = true; yield "Die Regeln kehren sich um"; }
            default -> { more = Math.min(12, more + 1); yield "Mehr Feinde"; }
        };
        title(inside, "✘", ChatFormatting.RED, t);
        sound(inside, switch (k) { case 1 -> SoundEvents.DEEPSLATE_BREAK; case 2 -> SoundEvents.GENERIC_SPLASH; case 3 -> SoundEvents.ELDER_GUARDIAN_CURSE; default -> SoundEvents.RAVAGER_ROAR; }, 1f, 0.6f);
        if (who != null) { who.hurtServer(l, l.damageSources().magic(), who.getMaxHealth() * 0.1f); Effects.burst(l, who.position().add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 20, 0.4, 0.2); }
    }

    private void water(Room v, int level) {
        v.water = level;
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) for (int h = -1; h <= 0; h++) {
            int d = Math.max(Math.abs(dx), Math.abs(dz));
            if (h == -1 && d == 9) continue;
            BlockPos b = new BlockPos(cx + dx, y + h, v.zc + dz);
            BlockState s = l.getBlockState(b);
            if (h + 2 <= level) { if (s.isAir() || s.is(Blocks.LIGHT)) p.live(b, Blocks.WATER.defaultBlockState()); }
            else if (s.is(Blocks.WATER)) p.live(b, Blocks.AIR.defaultBlockState());
        }
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (won) return;
        build();
        if (!begun) { begun = true; title(inside, "KETTENREAKTION", ChatFormatting.GOLD, ""); }
        Room v = room();
        if (v == null) { last(inside); return; }
        switch (v.state) {
            case 0 -> { for (ServerPlayer q : inside) if (!q.isSpectator() && q.getZ() > v.zc - 12.5) { begin(v, inside); break; } }
            case 1 -> play(v, inside);
            case 2 -> {
                if (!pack.done()) return;
                xp(inside, 18, "Raum");
                for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.2f);
                v.state = 3;
            }
            default -> {
                Room nx = cur + 1 < rooms.size() ? rooms.get(cur + 1) : null;
                if (nx != null ? !nx.q.isEmpty() : !end.isEmpty()) return;
                for (BlockPos b : door(v.zc + 14)) { p.live(b, Blocks.AIR.defaultBlockState()); if (r.nextInt(3) == 0) l.sendParticles(ParticleTypes.CRIMSON_SPORE, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02); }
                l.playSound(null, new BlockPos(cx, y + 3, v.zc + 14), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
                cur++;
            }
        }
    }

    private void build() {
        for (int i = 0; i <= Math.min(cur + 2, rooms.size() - 1); i++) if (!rooms.get(i).q.isEmpty()) { rooms.get(i).q.poll().run(); return; }
        if (cur + 2 >= rooms.size() && !end.isEmpty()) end.poll().run();
    }

    private void begin(Room v, List<ServerPlayer> inside) {
        v.state = 1;
        v.flip = flip;
        t0 = Tasks.tick;
        step = 0;
        plate = -1;
        round = 0;
        phase = 0;
        show = true;
        tile.clear();
        java.util.Arrays.fill(held, false);
        if (flood > 0) water(v, flood);
        // Nachzuegler mitnehmen
        for (ServerPlayer q : inside) if (q.getZ() < v.zc - 15) { Vec3 s = start(); q.teleportTo(l, s.x, s.y, s.z, Set.of(), q.getYRot(), q.getXRot(), true); q.fallDistance = 0; }
        title(inside, Msg.roman(v.i + 1), ChatFormatting.GOLD, v.flip ? "Umgedreht" : "");
        sound(inside, SoundEvents.BELL_BLOCK, 1f, v.flip ? 0.5f : 0.9f);
        switch (v.kind) {
            case FOLGE -> { for (int i = 0; i < Math.min(9, 4 + tier() / 2); i++) v.song.add(r.nextInt(4)); t0 = Tasks.tick + 30; }
            case LASER -> {
                beams.clear();
                int k = Math.min(8, 4 + tier() / 2);
                for (int i = 0; i < k; i++) beams.add(new Beam(-8 + 16 * i / (k - 1), i % 3 == 2 ? 1 : 0, Math.max(40, 64 - tier() * 3) + r.nextInt(10), r.nextInt(80)));
            }
            default -> {}
        }
    }

    private void play(Room v, List<ServerPlayer> inside) {
        if (v.flip && age % 4 == 0) beam(new Vec3(cx + 0.5, y + 6, v.zc + 0.5), Effects.dust(0xff2020, 1.6f), 5);
        switch (v.kind) {
            case FOLGE -> song(v, inside);
            case FELD -> mines(v, inside);
            case LASER -> lasers(v, inside);
            case SCHALTER -> levers(v, inside);
            case PLATTEN -> plates(v, inside);
            case FARBE -> colors(v, inside);
        }
    }

    @Override
    String adminSolve(ServerPlayer target, List<ServerPlayer> inside) {
        Room v = room();
        if (v == null || v.state >= 2) return null;
        if (v.state == 0) begin(v, inside);
        solved(v, inside);
        return "Kettenraum " + (v.i + 1) + " gelöst (jetzt kommt der Kampf)";
    }

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        Room v = room();
        if (v == null || v.state == 3) return null;
        if (v.state < 2) { if (v.state == 0) begin(v, inside); solved(v, inside); }
        AdminGate.kill(l, pack.alive);
        return "Kettenraum " + (v.i + 1) + " übersprungen";
    }

    private void solved(Room v, List<ServerPlayer> inside) {
        v.state = 2;
        if (v.water > 0) water(v, 0);
        sound(inside, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.4f);
        xp(inside, 14, "Rätsel");
        pack = new Pack();
        int n = Math.min(36, few(4 + tier() + v.i / 2 + more * 3 + (players() - 1) * 3));
        for (int i = 0; i < n; i++) pack.add(spawn(mob(), spot(v), 0.85 + 0.02 * v.i, 1));
        for (int i = 0; i < (tier() + more) / 4 + (v.i % 3 == 2 ? 1 : 0); i++) pack.add(spawn(elite(), spot(v), 0.9, 1));
    }

    private boolean on(Room v, ServerPlayer q, int dx, int dz) {
        return !q.isSpectator() && Math.abs(q.getX() - cx - dx - 0.5) < 1.5 && Math.abs(q.getZ() - v.zc - dz - 0.5) < 1.5 && q.getY() < y + 1.4;
    }

    // ── Aufgaben ────────────────────────────────────────────────────────

    private void tone(Room v, int k) {
        BlockPos b = new BlockPos(cx + four(k)[0], y, v.zc + four(k)[1]);
        l.playSound(null, b, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 3f, new float[]{0.7f, 0.94f, 1.19f, 1.5f}[k]);
        beam(Special.at(b), Effects.dust(RGB[k], 2f), 7);
    }

    /** Was als Naechstes kommen muss. */
    int want(Room v) { return v.song.get(v.flip ? v.song.size() - 1 - step : step); }

    private final java.util.Map<java.util.UUID, Integer> stand = new java.util.HashMap<>();

    private void song(Room v, List<ServerPlayer> inside) {
        // Nur Drauftreten zaehlt, je Spieler: wer stehen bleibt oder wartet, drueckt nicht erneut
        int at = -1;
        ServerPlayer who = null;
        for (ServerPlayer q : inside) {
            int k = -1;
            for (int j = 0; j < 4; j++) if (on(v, q, four(j)[0], four(j)[1])) k = j;
            Integer was = stand.put(q.getUUID(), k);
            if (k >= 0 && was != null && was != k && at < 0) { at = k; who = q; }
        }
        if (show) {
            long t = Tasks.tick - t0;
            int gap = Math.max(11, 22 - tier());
            if (t < 0 || t % gap != 0) return;
            int i = (int) (t / gap);
            if (i < v.song.size()) tone(v, v.song.get(i));
            else { show = false; step = 0; sound(inside, SoundEvents.UI_TOAST_IN, 0.8f, 0.8f); }
            return;
        }
        if (at < 0) return;
        tone(v, at);
        if (want(v) == at) { if (++step >= v.song.size()) solved(v, inside); return; }
        error(inside, who);
        show = true;
        t0 = Tasks.tick + 40;
    }

    private void marks(Room v, boolean on) {
        for (int k = 0; k < 25; k++) field(v, k, v.got[k] ? Blocks.VERDANT_FROGLIGHT : on ? Blocks.CONCRETE.pick(v.bad[k] == v.flip ? DyeColor.LIME : DyeColor.RED) : Blocks.CONCRETE.pick(DyeColor.GRAY));
    }

    private void mines(Room v, List<ServerPlayer> inside) {
        long t = Tasks.tick - t0;
        if (t == 1) marks(v, true);
        int hold = round == 0 ? Math.max(70, 130 - tier() * 6) : 35;
        if (t == hold) { show = false; marks(v, false); sound(inside, SoundEvents.UI_TOAST_IN, 0.8f, 0.8f); }
        for (ServerPlayer q : inside) {
            int at = -1;
            double fx = q.getX() - cx + 7, fz = q.getZ() - v.zc + 7;
            if (!q.isSpectator() && q.getY() < y + 1.4 && fx >= 0 && fz >= 0 && fx < 15 && fz < 15) at = (int) (fz / 3) * 5 + (int) (fx / 3);
            Integer was = tile.put(q.getUUID(), at);
            if (at < 0 || was != null && was == at || t < hold) continue;
            if (v.bad[at]) { error(inside, q); round++; t0 = Tasks.tick; show = true; return; }
            if (v.got[at]) continue;
            v.got[at] = true;
            field(v, at, Blocks.VERDANT_FROGLIGHT);
            l.playSound(null, q.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1.2f);
            boolean all = true;
            for (int k = 0; k < 25; k++) if (!v.bad[k] && !v.got[k]) all = false;
            if (all) { solved(v, inside); return; }
        }
    }

    private void part(double x, double yy, double z, ParticleOptions o) { l.sendParticles(o, x, yy, z, 1, 0.05, 0.05, 0.05, 0); }

    boolean active(Room v, Beam b) { return b.type == 1 || Math.floorMod(Tasks.tick + b.shift, b.period) < b.period * (v.flip ? 3 : 2) / 5; }

    private void lasers(Room v, List<ServerPlayer> inside) {
        for (Beam b : beams) {
            double z = v.zc + b.dz + 0.5;
            boolean act = active(v, b), warn = !act && Math.floorMod(Tasks.tick + b.shift, b.period) >= b.period - 12;
            if (age % 3 == 0 && (act || warn)) for (double dx = -13; dx <= 13; dx += act ? 0.8 : 1.8) {
                int d = (int) Math.max(Math.abs(dx), Math.abs(b.dz));
                double g = d >= 10 ? y + 1 : d == 9 ? y : y - 1;
                if (b.type == 1) part(cx + 0.5 + dx, g + 0.45, z, ParticleTypes.END_ROD);
                else for (double h = 0.3; h < (act ? 3.6 : 0.5); h += 1.1) part(cx + 0.5 + dx, g + h, z, act ? Effects.dust(0xff2030, 1.2f) : ParticleTypes.SMOKE);
            }
            if (!act) continue;
            for (ServerPlayer q : inside) {
                if (q.isSpectator() || Math.abs(q.getZ() - z) > 0.55 || Math.abs(q.getX() - cx - 0.5) > 14 || q.getY() > y + 6) continue;
                if (thrown.getOrDefault(q.getUUID(), 0L) > Tasks.tick) continue;
                if (b.type == 1) {
                    int d = (int) Math.max(Math.abs(q.getX() - cx - 0.5), Math.abs(b.dz));
                    double g = d >= 10 ? y + 1 : d == 9 ? y : y - 1;
                    if (q.getY() > g + 0.55) continue;
                }
                thrown.put(q.getUUID(), Tasks.tick + 15);
                error(inside, q);
                q.teleportTo(l, cx + 0.5, y + 1, v.zc - 11.5, Set.of(), q.getYRot(), q.getXRot(), true);
                q.setDeltaMovement(Vec3.ZERO);
                l.playSound(null, q.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1f, 1.4f);
            }
        }
        for (ServerPlayer q : inside) if (!q.isSpectator() && q.getZ() > v.zc + 10.5 && Math.abs(q.getX() - cx) < 14) { beams.clear(); solved(v, inside); return; }
    }

    private void levers(Room v, List<ServerPlayer> inside) {
        for (int k = 0; k < 5; k++) {
            BlockPos b = lever(v, k);
            BlockState s = l.getBlockState(b);
            if (!s.is(Blocks.LEVER)) { p.live(b, leverState(held[k])); continue; }
            boolean on = s.getValue(BlockStateProperties.POWERED);
            if (on == held[k]) continue;
            if (!on) { p.live(b, leverState(true)); continue; } // gezogen bleibt gezogen
            if (v.song.get(k) == (v.flip ? 5 - step : step + 1)) {
                held[k] = true;
                step++;
                Effects.ring(l, Vec3.atCenterOf(b), 1, ParticleTypes.HAPPY_VILLAGER, 12);
                l.playSound(null, b, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 2f, 0.6f + 0.15f * step);
                if (step >= 5) { solved(v, inside); return; }
                continue;
            }
            for (int e = 0; e < 5; e++) { held[e] = false; p.live(lever(v, e), leverState(false)); }
            step = 0;
            ServerPlayer near = null;
            for (ServerPlayer q : inside) if (near == null || q.distanceToSqr(Vec3.atCenterOf(b)) < near.distanceToSqr(Vec3.atCenterOf(b))) near = q;
            error(inside, near);
            return;
        }
    }

    boolean green(int k) { return (k + phase) % 2 == 0; }

    private void plates(Room v, List<ServerPlayer> inside) {
        int gap = Math.max(26, 52 - tier() * 3);
        long t = Tasks.tick - t0;
        if (t % gap == 1) {
            phase++;
            for (int k = 0; k < 8; k++) patch(v, EIGHT[k][0], EIGHT[k][1], 1, held[k] ? Blocks.SEA_LANTERN : Blocks.CONCRETE.pick(green(k) ? DyeColor.LIME : DyeColor.RED));
            l.playSound(null, v.mid(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 1.5f, phase % 2 == 0 ? 1f : 1.3f);
        }
        for (ServerPlayer q : inside) {
            int at = -1;
            for (int k = 0; k < 8; k++) if (on(v, q, EIGHT[k][0], EIGHT[k][1])) at = k;
            Integer was = tile.put(q.getUUID(), at);
            // Kurz nach dem Umspringen gilt noch nichts, niemand wird ueberrascht
            if (at < 0 || held[at] || was != null && was == at || t % gap < 5) { if (at >= 0 && t % gap < 5 && (was == null || was != at)) tile.put(q.getUUID(), -1); continue; }
            if (green(at) == v.flip) { error(inside, q); continue; }
            held[at] = true;
            patch(v, EIGHT[at][0], EIGHT[at][1], 1, Blocks.SEA_LANTERN);
            l.playSound(null, q.blockPosition(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1f, 1f);
            boolean all = true;
            for (boolean h : held) all &= h;
            if (all) { solved(v, inside); return; }
        }
    }

    private void colors(Room v, List<ServerPlayer> inside) {
        int think = Math.max(34, 80 - tier() * 5), rest = 40, rounds = 4 + tier() / 2;
        long t = (Tasks.tick - t0) % (think + rest);
        if (t == 1) {
            if (round >= rounds) { solved(v, inside); return; }
            round++;
            color = r.nextInt(4);
            for (ServerPlayer q : inside) Msg.title(q, Msg.t(COLN[color], COLF[color], ChatFormatting.BOLD), v.flip ? Msg.t("Umgedreht", ChatFormatting.RED) : Component.empty(), 0, think, 4);
            sound(inside, SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.8f + color * 0.2f);
        } else if (t == 1 + think && round > 0) {
            sound(inside, SoundEvents.GLASS_BREAK, 0.8f, 0.8f);
            // Gewertet wird, wer im Becken steht (wer gerade am Eingang wiederkommt, nicht).
            // Steht niemand drin, zaehlt das auch als Fehler, sonst liesse sich der Raum aussitzen.
            ServerPlayer wrong = null;
            boolean any = false;
            for (ServerPlayer q : inside) {
                if (q.isSpectator()) continue;
                int dx = q.getBlockX() - cx, dz = q.getBlockZ() - v.zc;
                if (Math.abs(dx) > 8 || Math.abs(dz) > 8) continue;
                any = true;
                if ((colorAt(dx, dz) == color) == v.flip) { wrong = q; break; }
            }
            if (wrong != null) error(inside, wrong);
            else if (!any) for (ServerPlayer q : inside) if (!q.isSpectator()) { error(inside, q); break; }
        }
    }

    // ── Schluss ─────────────────────────────────────────────────────────

    private void last(List<ServerPlayer> inside) {
        if (!hall) {
            for (ServerPlayer q : inside) if (q.getZ() > hallZ() - 9) hall = true;
            if (!hall) return;
            rich = errors <= limit();
            if (rich) {
                for (BlockPos b : vaultDoor()) p.live(b, Blocks.AIR.defaultBlockState());
                int n = 2 + tier() / 3 + (errors == 0 ? 2 : 0);
                for (int i = 0; i < n; i++) { double a = Math.PI * 2 * i / n; chest(vault().offset((int) Math.round(Math.cos(a) * 4), 0, (int) Math.round(Math.sin(a) * 4)), 0); }
                title(inside, "SCHATZKAMMER", ChatFormatting.GOLD, "");
                sound(inside, SoundEvents.END_PORTAL_SPAWN, 0.5f, 1.6f);
                beam(Special.at(vault()), ParticleTypes.END_ROD, 6);
            } else sound(inside, SoundEvents.IRON_DOOR_CLOSE, 1f, 0.6f);
            return;
        }
        int az = arenaZ();
        Vec3 c = new Vec3(cx + 0.5, y + 1, az + 0.5);
        if (!fight) {
            for (ServerPlayer q : inside) if (!q.isSpectator() && q.distanceToSqr(c) < (RA - 5) * (RA - 5)) fight = true;
            if (!fight) return;
            for (ServerPlayer q : inside) if (q.distanceToSqr(c) > (RA + 1) * (RA + 1)) pull(q);
            for (BlockPos b : door(az - RA - 1)) p.live(b, Blocks.IRON_BARS.defaultBlockState());
            title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
            sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
            bossAt = Tasks.tick + 50;
            pack = new Pack();
            return;
        }
        if (age % 20 == 0) for (ServerPlayer q : inside) if (!q.isSpectator() && q.distanceToSqr(c) > (RA + 2) * (RA + 2)) pull(q);
        if (duel == null) {
            if (Tasks.tick < bossAt) return;
            duel = new Duel(this, th.boss, 1.1 + 0.04 * Math.min(10, errors), 1.1, c, RA, 16);
            duel.spawn();
            return;
        }
        pack.update();
        if (duel.tick()) {
            won = true;
            for (UUID u : pack.alive) if (l.getEntity(u) instanceof Mob m) m.discard();
            chest(new BlockPos(cx - 3, y + 1, az), 0);
            chest(new BlockPos(cx + 3, y + 1, az), 0);
            if (rich) chest(new BlockPos(cx, y + 1, az + 3), 0);
            for (BlockPos b : door(az - RA - 1)) p.live(b, Blocks.AIR.defaultBlockState());
            in.finish(new BlockPos(cx, y + 1, az - 7));
            return;
        }
        Hazard.arena(l, c, RA - 2, tier(), rank.power, duel.frac(), inside, r, age);
        if (flip) Hazard.beams(l, c, 6, RA - 2, 1, -0.012, 2 + rank.power, inside);
        if (duel.frac() < (calls == 0 ? 0.66f : 0.33f) && calls < 2) {
            calls++;
            for (int i = 0; i < 2 + more * 2 + (players() - 1) * 2; i++) { double a = r.nextDouble() * Math.PI * 2; pack.add(spawn(mob(), c.add(Math.cos(a) * 13, 0, Math.sin(a) * 13), 0.8, 1)); }
        }
    }

    @Override void close() { Duel.sweep(this); }

    private void pull(ServerPlayer q) {
        Vec3 s = start();
        q.teleportTo(l, s.x, s.y, s.z, Set.of(), 0f, 0f, true);
        q.fallDistance = 0;
    }
}
