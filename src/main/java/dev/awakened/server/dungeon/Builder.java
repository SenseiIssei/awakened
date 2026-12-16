package dev.awakened.server.dungeon;

import dev.awakened.server.core.Rank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Baut einen Dungeon Raum fuer Raum, verteilt auf mehrere Ticks (ein Raum
 * oder Gang pro Schritt), damit der Server nicht stockt.
 */
public final class Builder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ServerLevel l;
    private final Instance inst;
    private final Theme th;
    private final RandomSource r;
    private final Deque<Runnable> jobs = new ArrayDeque<>();

    public Builder(ServerLevel level, Instance inst) {
        this.l = level;
        this.inst = inst;
        this.th = inst.theme;
        this.r = RandomSource.create(inst.seed);
        for (Room room : inst.layout.rooms) {
            int off = (inst.layout.cell - room.size) / 2;
            room.min = inst.origin.offset(room.gx * inst.layout.stride + off, 0, room.gz * inst.layout.stride + off);
        }
        for (Room room : inst.layout.rooms) if (room.type == Room.Type.PARKOUR) room.band = new Laufband(auftrag(room));
        for (Room room : inst.layout.rooms) {
            jobs.add(() -> room(room));
            if (room.type != Room.Type.PARKOUR) continue;
            jobs.add(() -> pit(room));
            jobs.add(() -> parkour(room));
        }
        for (Room room : inst.layout.rooms) {
            if (room.doors.contains(Room.Dir.E)) jobs.add(() -> corridor(room, Room.Dir.E));
            if (room.doors.contains(Room.Dir.S)) jobs.add(() -> corridor(room, Room.Dir.S));
        }
        inst.harder.plan(jobs);
    }

    /** Auftraege eines Sonder-Dungeons anhaengen. */
    void plan(Special s) { s.plan(jobs); }

    /** Ein Schritt; true, wenn fertig. */
    public boolean step(int n) {
        for (int i = 0; i < n && !jobs.isEmpty(); i++) jobs.poll().run();
        return jobs.isEmpty();
    }

    private void set(BlockPos p, BlockState s) { l.setBlock(p, Paint.keep(s), FLAGS); }
    private void set(int x, int y, int z, Block b) { l.setBlock(new BlockPos(x, y, z), Paint.keep(b.defaultBlockState()), FLAGS); }
    private void set(int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), Paint.keep(s), FLAGS); }

    private Block floorBlock() { return r.nextFloat() < 0.12f ? th.floorAlt : th.floor; }
    private Block wallBlock() { return r.nextFloat() < 0.22f ? th.wallAlt : th.wall; }

    private BlockState light(int level) {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level);
    }

    // ── Raeume ──────────────────────────────────────────────────────────

    private void room(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ();
        int s = room.size, h = room.height;
        boolean pit = room.type == Room.Type.PARKOUR;
        for (int dx = 0; dx < s; dx++) {
            for (int dz = 0; dz < s; dz++) {
                boolean edge = dx == 0 || dz == 0 || dx == s - 1 || dz == s - 1;
                int x = x0 + dx, z = z0 + dz;
                if (!pit || edge) set(x, y0, z, floorBlock());
                if (edge) for (int y = 1; y < h; y++) set(x, y0 + y, z, wallBlock());
                set(x, y0 + h, z, th.wall);
            }
        }
        // Saeulen in den Ecken und Licht
        int[] posts = {2, s - 3};
        for (int px : posts) for (int pz : posts) {
            if (pit) continue;
            for (int y = 1; y < h; y++) set(x0 + px, y0 + y, z0 + pz, th.wallAlt);
            set(x0 + px, y0 + 3, z0 + pz, th.light);
        }
        for (int dx = 3; dx < s - 2; dx += 5) for (int dz = 3; dz < s - 2; dz += 5) {
            set(new BlockPos(x0 + dx, y0 + h - 1, z0 + dz), light(13));
            if (h > 12) for (int y = 6; y < Math.max(7, h - 5); y += 7) set(new BlockPos(x0 + dx, y0 + y, z0 + dz), light(12));
        }
        for (int i = 4; i < s - 3; i += 6) {
            set(x0 + i, y0 + 3, z0, th.light);
            set(x0 + i, y0 + 3, z0 + s - 1, th.light);
            set(x0, y0 + 3, z0 + i, th.light);
            set(x0 + s - 1, y0 + 3, z0 + i, th.light);
        }
        // Tueroeffnungen
        for (Room.Dir d : room.doors) for (BlockPos p : doorBlocks(room, d)) set(p, Blocks.AIR.defaultBlockState());

        switch (room.type) {
            case START -> start(room);
            case PARKOUR -> {}
            case TREASURE -> treasure(room);
            case SHRINE -> shrine(room);
            case BOSS -> boss(room);
            case TRAP -> trap(room);
            case MINIBOSS -> { boss(room); decorate(room); }
            default -> decorate(room);
        }
    }

    /** Die Bloecke einer Tueroeffnung in der Wand (5 breit, 5 hoch). */
    public static java.util.List<BlockPos> doorBlocks(Room room, Room.Dir d) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size, mid = s / 2;
        for (int w = -2; w <= 2; w++) for (int y = 1; y <= 5; y++) {
            switch (d) {
                case N -> out.add(new BlockPos(x0 + mid + w, y0 + y, z0));
                case S -> out.add(new BlockPos(x0 + mid + w, y0 + y, z0 + s - 1));
                case W -> out.add(new BlockPos(x0, y0 + y, z0 + mid + w));
                case E -> out.add(new BlockPos(x0 + s - 1, y0 + y, z0 + mid + w));
            }
        }
        return out;
    }

    private void decorate(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size;
        for (int i = 0; i < s / 2; i++) {
            int dx = 2 + r.nextInt(s - 4), dz = 2 + r.nextInt(s - 4);
            if (Math.abs(dx - s / 2) < 3 && Math.abs(dz - s / 2) < 3) continue;
            Block a = th.accent;
            if (a == Blocks.COBWEB) set(x0 + dx, y0 + room.height - 1, z0 + dz, a);
            else if (r.nextBoolean()) set(x0 + dx, y0, z0 + dz, a);
        }
        if (s >= 27) grand(room);
        // Ein paar Deckungen
        for (int i = 0; i < 3; i++) {
            int dx = 4 + r.nextInt(s - 8), dz = 4 + r.nextInt(s - 8);
            if (Math.abs(dx - s / 2) < 2 && Math.abs(dz - s / 2) < 2) continue;
            for (int y = 1; y <= 2; y++) set(x0 + dx, y0 + y, z0 + dz, th.wallAlt);
        }
    }

    /** Grosse Hallen: Saeulenreihen, Galerie, Kronleuchter, Statuen. */
    private void grand(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size, h = room.height, mid = s / 2;
        int kind = r.nextInt(3);
        if (kind != 1) {
            for (int dx = 6; dx < s - 5; dx += 8) for (int dz = 6; dz < s - 5; dz += 8) {
                if (Math.abs(dx - mid) < 4 && Math.abs(dz - mid) < 4) continue;
                for (int y = 1; y < h; y++) {
                    set(x0 + dx, y0 + y, z0 + dz, y % 5 == 0 ? th.light : wallBlock());
                    if (y <= 1 || y >= h - 2) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) set(x0 + dx + q[0], y0 + y, z0 + dz + q[1], th.wallAlt);
                }
            }
        }
        if (kind == 1 && s >= 35) {
            Paint p = new Paint(l, th, r);
            for (int i = 0; i < 4; i++) {
                int sx = i < 2 ? 5 : s - 6, sz = i % 2 == 0 ? mid - 8 : mid + 8;
                p.statue(x0 + sx, y0, z0 + sz, i < 2 ? 1 : -1, 0);
            }
        }
        // Kronleuchter
        for (int i = 0; i < (s >= 45 ? 4 : 1); i++) {
            int cx = x0 + (s >= 45 ? (i < 2 ? s / 3 : 2 * s / 3) : mid), cz = z0 + (s >= 45 ? (i % 2 == 0 ? s / 3 : 2 * s / 3) : mid);
            for (int y = h - 1; y > h - 5 && y > 5; y--) set(cx, y0 + y, cz, Blocks.IRON_CHAIN);
            int y = Math.max(5, h - 5);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(cx + dx, y0 + y, cz + dz, dx == 0 && dz == 0 ? th.wallAlt : th.light);
        }
        // Rinnsal quer durch die Halle (Magma oder blaues Eis), begehbar
        if (s >= 35) for (int d = 2; d < s - 2; d++) {
            int w = mid + (int) Math.round(Math.sin(d * 0.35) * 5) + (kind - 1) * 9;
            if (w > 2 && w < s - 3) set(x0 + d, y0, z0 + w, th == Theme.ICE ? Blocks.BLUE_ICE : th == Theme.INFERNO ? Blocks.MAGMA_BLOCK : th.accent == Blocks.COBWEB ? Blocks.SCULK : th.accent);
        }
    }

    private void start(Room room) {
        BlockPos c = room.center();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) set(c.getX() + dx, room.min.getY(), c.getZ() + dz, th.wallAlt);
        set(c.getX(), room.min.getY(), c.getZ(), th.light);
    }

    private void boss(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size;
        for (int i = 0; i < 4; i++) {
            int px = i < 2 ? 5 : s - 6, pz = i % 2 == 0 ? 5 : s - 6;
            for (int y = 1; y < room.height; y++) set(x0 + px, y0 + y, z0 + pz, y % 4 == 0 ? th.light : th.wallAlt);
        }
        BlockPos c = room.center();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (dx * dx + dz * dz <= 16) set(c.getX() + dx, y0, c.getZ() + dz, (dx + dz) % 2 == 0 ? th.wallAlt : th.floorAlt);
        }
    }

    private void shrine(Room room) {
        BlockPos c = room.center();
        int y0 = room.min.getY();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(c.getX() + dx, y0, c.getZ() + dz, Blocks.GOLD_BLOCK);
        set(c.getX(), y0 + 1, c.getZ(), Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
        for (int[] o : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            set(c.getX() + o[0], y0 + 1, c.getZ() + o[1], th.wallAlt);
            set(c.getX() + o[0], y0 + 2, c.getZ() + o[1], th.light);
        }
        room.shrine = new BlockPos(c.getX(), y0 + 1, c.getZ());
    }

    private void trap(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size;
        for (int dx = 2; dx < s - 2; dx += 4) for (int dz = 1; dz < s - 1; dz++) {
            if (Math.abs(dz - s / 2) <= 2) continue;
            set(x0 + dx, y0, z0 + dz, th == Theme.ICE ? Blocks.BLUE_ICE : Blocks.MAGMA_BLOCK);
        }
        decorate(room);
    }

    private void treasure(Room room) {
        decorate(room);
        BlockPos c = room.center();
        int n = 1 + r.nextInt(2) + (inst.rank.ordinal() >= Rank.B.ordinal() ? 1 : 0);
        for (int i = 0; i < n; i++) {
            BlockPos p = c.offset(i * 2 - n + 1, 0, 0);
            chest(p, Rewards.treasure(inst.rank, inst.theme, r), Direction.SOUTH);
        }
        set(c.getX(), room.min.getY() + room.height - 2, c.getZ(), th.light);
    }

    void chest(BlockPos p, java.util.List<net.minecraft.world.item.ItemStack> items, Direction facing) {
        inst.chests.add(p.immutable());
        set(p, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing));
        if (l.getBlockEntity(p) instanceof Container c) {
            for (net.minecraft.world.item.ItemStack it : items) {
                for (int tries = 0; tries < 30; tries++) {
                    int slot = r.nextInt(c.getContainerSize());
                    if (c.getItem(slot).isEmpty()) { c.setItem(slot, it); break; }
                }
            }
        }
    }

    // ── Jump and Run ────────────────────────────────────────────────────

    /** Durch diese Tuer kommt man zuerst: die mit dem kuerzesten Weg zum Start. */
    private Room.Dir eingang(Room room) {
        Room.Dir best = null;
        int tief = Integer.MAX_VALUE;
        for (Room.Dir d : room.doors) {
            Room n = inst.layout.neighbor(room, d);
            if (n != null && n.depth < tief) { tief = n.depth; best = d; }
        }
        return best == null ? Room.Dir.N : best;
    }

    static Direction hinein(Room.Dir d) { return switch (d) { case N -> Direction.SOUTH; case S -> Direction.NORTH; case W -> Direction.EAST; case E -> Direction.WEST; }; }

    /** Absatz an einer Tuer (3 tief, 5 breit). */
    private static BlockPos[] absatz(Room room, Room.Dir d) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size, mid = s / 2, n = 0;
        BlockPos[] out = new BlockPos[15];
        for (int w = -2; w <= 2; w++) for (int k = 1; k <= 3; k++) {
            int x = switch (d) { case W -> x0 + k; case E -> x0 + s - 1 - k; default -> x0 + mid + w; };
            int z = switch (d) { case N -> z0 + k; case S -> z0 + s - 1 - k; default -> z0 + mid + w; };
            out[n++] = new BlockPos(x, y0, z);
        }
        return out;
    }

    /** Was im Sprungraum gebaut werden soll: von der Eingangstuer rundherum und hinauf zum Ziel. */
    private Strecke.Auftrag auftrag(Room room) {
        boolean exam = inst.kind == Gate.Kind.PARKOUR;
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size, h = room.height;
        Room.Dir in = eingang(room);
        Strecke.Auftrag a = new Strecke.Auftrag();
        a.th = th;
        a.seed = inst.seed ^ room.min.asLong();
        a.stufe = Math.min(8, inst.rank.ordinal() + (exam ? 1 : 0));
        a.pruefung = exam;
        a.abschnitte = exam ? 3 : inst.rank.ordinal() >= 2 ? 2 : 1;
        a.zielMin = y0 + 5;
        a.schritte = exam ? 7 + Math.min(2, inst.rank.ordinal() / 3) : 6 + Math.min(2, inst.rank.ordinal() / 3);
        a.x0 = x0; a.y0 = y0 - 4; a.z0 = z0; a.x1 = x0 + s - 1; a.y1 = y0 + h; a.z1 = z0 + s - 1;
        int mid = s / 2;
        a.frei = (x, y, z) -> {
            int dx = x - x0, dz = z - z0;
            if (dx < 2 || dz < 2 || dx > s - 3 || dz > s - 3 || y < y0 - 3 || y > y0 + h - 4) return false;
            // Vor den Tueren bleibt es frei
            for (Room.Dir d : room.doors) {
                int w = switch (d) { case W, E -> dz - mid; default -> dx - mid; }, k = switch (d) { case N -> dz; case S -> s - 1 - dz; case W -> dx; case E -> s - 1 - dx; };
                if (Math.abs(w) <= 7 && k <= 4 && y <= y0 + 5) return false;
            }
            return true;
        };
        a.start = absatz(room, in);
        java.util.Set<BlockPos> andere = new java.util.HashSet<>();
        for (Room.Dir d : room.doors) if (d != in) andere.addAll(java.util.List.of(absatz(room, d)));
        a.mauer = (x, y, z) -> x <= x0 || z <= z0 || x >= x0 + s - 1 || z >= z0 + s - 1 || y >= y0 + h || y == y0 && andere.contains(new BlockPos(x, y, z));
        a.blick = hinein(in);
        a.unten = (x, z) -> y0 - 2;
        a.oben = (x, z) -> y0 + h - 7;
        double cx = x0 + s / 2.0, cz = z0 + s / 2.0, w0 = Math.atan2(-a.blick.getStepZ(), -a.blick.getStepX());
        java.util.Random q = new java.util.Random(a.seed);
        int dreh = q.nextBoolean() ? 1 : -1;
        for (int k = 1; k <= 30; k++) {
            double w = w0 + dreh * k * 0.8, rad = (s / 2.0 - 4) * (0.6 + q.nextDouble() * 0.4);
            a.marken.add(new double[]{cx + Math.cos(w) * rad, cz + Math.sin(w) * rad});
        }
        return a;
    }

    private void parkour(Room room) {
        for (Room.Dir d : room.doors) for (BlockPos b : absatz(room, d)) set(b, Strecke.tritte(th)[0].defaultBlockState());
        // Die anderen Tueren oeffnet erst das Ziel, sonst liesse sich die Strecke umgehen
        for (Room.Dir d : room.doors) if (d != eingang(room)) for (BlockPos b : doorBlocks(room, d)) set(b, Blocks.IRON_BARS.defaultBlockState());
        room.checkpoint = absatz(room, eingang(room))[7].above();
        Paint p = new Paint(l, th, r);
        Strecke s = room.band.strecke();
        room.band.setzen(p);
        for (Strecke.Punkt k : s.punkte) if (k.bruechig) room.fragile.add(k.zellen[0]);
        BlockPos[] ziel = room.band.ziel().zellen;
        BlockPos c = ziel[ziel.length / 2].above();
        set(c, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
        room.shrine = c;
    }

    /** Grube: Waende hinunter und ein Boden, in dem Void-Felder aufreissen. */
    private void pit(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size;
        int py = y0 - 12;
        for (int dx = 0; dx < s; dx++) for (int dz = 0; dz < s; dz++) {
            boolean edge = dx == 0 || dz == 0 || dx == s - 1 || dz == s - 1;
            if (edge) for (int y = py; y < y0; y++) set(x0 + dx, y, z0 + dz, wallBlock());
            else set(x0 + dx, py, z0 + dz, Math.floorMod(dx * 7 + dz * 13, 23) == 0 ? th.light : floorBlock());
        }
        for (int dx = 3; dx < s - 2; dx += 5) for (int dz = 3; dz < s - 2; dz += 5) set(new BlockPos(x0 + dx, py + 3, z0 + dz), light(11));
        room.pit = new VoidFloor(l, th, r, inst.rank.ordinal(), py, 1, x0 + 1, z0 + 1, x0 + s - 2, z0 + s - 2, (x, z) -> true, (x, z) -> false);
    }

    /** Geschafft: Stege verbinden alle Tueren, vom Ziel fuehrt eine Leiter hinunter. */
    void bruecke(Room room) {
        int x0 = room.min.getX(), y0 = room.min.getY(), z0 = room.min.getZ(), s = room.size, mid = s / 2;
        BlockPos m = new BlockPos(x0 + mid, y0, z0 + mid), g = room.shrine.below();
        steg(m, m);
        for (Room.Dir d : room.doors) {
            for (BlockPos b : doorBlocks(room, d)) set(b, Blocks.AIR.defaultBlockState());
            Direction in = hinein(d);
            steg(new BlockPos(m.getX() - in.getStepX() * (mid - 3), y0, m.getZ() - in.getStepZ() * (mid - 3)), m);
        }
        if (g.getY() <= y0) return;
        // Leiter an der Seite, an der es zur Mitte geht
        Direction d = Math.abs(g.getX() - m.getX()) > Math.abs(g.getZ() - m.getZ()) ? (g.getX() > m.getX() ? Direction.WEST : Direction.EAST) : g.getZ() > m.getZ() ? Direction.NORTH : Direction.SOUTH;
        BlockPos w = g.relative(d), lt = g.relative(d, 2);
        BlockPos fuss = new BlockPos(lt.getX(), y0, lt.getZ());
        BlockPos ecke = d.getAxis() == Direction.Axis.X ? new BlockPos(m.getX(), y0, lt.getZ()) : new BlockPos(lt.getX(), y0, m.getZ());
        steg(fuss, ecke);
        steg(ecke, m);
        for (int y = y0; y <= g.getY(); y++) {
            set(new BlockPos(w.getX(), y, w.getZ()), (y == g.getY() || !Sprung.form(th.wall.defaultBlockState()).ganz() ? Strecke.tritte(th)[0] : th.wall).defaultBlockState());
            if (y > y0) set(new BlockPos(lt.getX(), y, lt.getZ()), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, d));
        }
        for (int y = g.getY() + 1; y <= g.getY() + 3; y++) set(new BlockPos(lt.getX(), y, lt.getZ()), Blocks.AIR.defaultBlockState());
    }

    /** Drei breiter Steg mit freiem Raum darueber. */
    private void steg(BlockPos a, BlockPos b) {
        int n = Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
        Block[] t = Strecke.tritte(th);
        Block boden = t[t.length - 1];
        int sx = Integer.signum(b.getX() - a.getX()), sz = Integer.signum(b.getZ() - a.getZ());
        for (int k = 0; k <= n; k++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos q = new BlockPos(a.getX() + sx * k + dx, a.getY(), a.getZ() + sz * k + dz);
            set(q, (dx == 0 && dz == 0 && k % 5 == 0 ? Strecke.lampe(th) : boden).defaultBlockState());
            for (int y = 1; y <= 3; y++) if (!l.getBlockState(q.above(y)).is(Blocks.LIGHT)) set(q.above(y), Blocks.AIR.defaultBlockState());
        }
    }

    // ── Gaenge ──────────────────────────────────────────────────────────

    private void corridor(Room a, Room.Dir d) {
        int s = a.size, mid = s / 2, y0 = a.min.getY();
        Room b = inst.layout.neighbor(a, d);
        int gap = b == null ? Layout.GAP : d == Room.Dir.E ? b.min.getX() - a.min.getX() - s : b.min.getZ() - a.min.getZ() - s;
        for (int k = 0; k < gap; k++) {
            for (int w = -3; w <= 3; w++) {
                int x, z;
                if (d == Room.Dir.E) { x = a.min.getX() + s + k; z = a.min.getZ() + mid + w; }
                else { x = a.min.getX() + mid + w; z = a.min.getZ() + s + k; }
                boolean wall = Math.abs(w) == 3;
                set(x, y0, z, floorBlock());
                for (int y = 1; y <= 5; y++) set(x, y0 + y, z, wall ? wallBlock() : Blocks.AIR);
                set(x, y0 + 6, z, th.wall);
                if (!wall && w == 0 && k % 7 == 3) set(new BlockPos(x, y0 + 5, z), light(12));
            }
        }
    }
}
