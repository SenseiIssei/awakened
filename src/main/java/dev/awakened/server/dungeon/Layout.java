package dev.awakened.server.dungeon;

import dev.awakened.server.core.Rank;
import net.minecraft.util.RandomSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Raster-Grundriss: Raeume auf einem Gitter, verbunden zu einem Baum mit ein
 * paar Querverbindungen. Der Bossraum liegt am weitesten vom Start entfernt.
 */
public final class Layout {
    public static final int ROOM = 21;
    public static final int GAP = 7;
    public static final int STRIDE = ROOM + GAP;
    public static final int MAX = 6;
    /** Raster dieser Anlage (Koloss hat groessere Zellen). */
    public int stride = STRIDE, cell = ROOM, cells = MAX;

    public static Layout empty() { return new Layout(); }

    public final List<Room> rooms = new ArrayList<>();
    private final Map<Long, Room> grid = new HashMap<>();

    private static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    public Room at(int x, int z) { return grid.get(key(x, z)); }

    public static Layout generate(Rank rank, Gate.Kind kind, RandomSource r) { return generate(rank, kind, Style.KLASSISCH, r); }

    /**
     * Tutorial: eine gerade Reihe, jede Raumart einmal. Start, Kampf, Schrein,
     * Sprung, Schatz, Boss (davor das Siegel-Raetsel).
     */
    public static Layout tutorial() {
        Layout l = new Layout();
        l.cell = 35; l.stride = 44; l.cells = 6;
        Room.Type[] order = {Room.Type.START, Room.Type.COMBAT, Room.Type.SHRINE, Room.Type.PARKOUR, Room.Type.TREASURE, Room.Type.BOSS};
        Room prev = null;
        for (int i = 0; i < order.length; i++) {
            Room x = new Room(i, 2, order[i]);
            x.depth = i;
            switch (order[i]) {
                case COMBAT -> { x.size = 21; x.height = 11; }
                case PARKOUR -> jumpRoom(x, Gate.Kind.NORMAL);
                case BOSS -> { x.size = 35; x.height = 18; }
                default -> {}
            }
            l.add(x);
            if (prev != null) connect(prev, x, Room.Dir.E);
            prev = x;
        }
        return l;
    }

    public static Layout generate(Rank rank, Gate.Kind kind, Style style, RandomSource r) {
        Layout l = new Layout();
        boolean big = style == Style.KOLOSS;
        if (big) { l.cell = 51; l.stride = 60; l.cells = 6; }
        else { l.cell = 35; l.stride = 44; l.cells = 6; }
        int count = 9 + rank.ordinal() + (kind == Gate.Kind.PARKOUR ? 1 : 0) + r.nextInt(3);
        count = Math.min(count, 20);
        if (big) count = Math.min(26, 13 + rank.ordinal() + r.nextInt(4));
        int sx = l.cells / 2, sz = l.cells / 2;
        Room start = new Room(sx, sz, Room.Type.START);
        l.add(start);
        List<Room> frontier = new ArrayList<>(List.of(start));
        int guard = 0;
        while (l.rooms.size() < count && guard++ < 500) {
            Room from = frontier.get(r.nextInt(frontier.size()));
            Room.Dir d = Room.Dir.values()[r.nextInt(4)];
            int nx = from.gx + (d == Room.Dir.E ? 1 : d == Room.Dir.W ? -1 : 0);
            int nz = from.gz + (d == Room.Dir.S ? 1 : d == Room.Dir.N ? -1 : 0);
            if (nx < 0 || nz < 0 || nx >= l.cells || nz >= l.cells || l.at(nx, nz) != null) continue;
            Room n = new Room(nx, nz, Room.Type.COMBAT);
            l.add(n);
            connect(from, n, d);
            frontier.add(n);
        }
        // Eine Querverbindung fuer Abwechslung
        for (Room a : l.rooms) {
            if (r.nextFloat() > 0.2f) continue;
            Room b = l.at(a.gx + 1, a.gz);
            if (b != null && !a.doors.contains(Room.Dir.E)) connect(a, b, Room.Dir.E);
        }
        // Abstaende
        ArrayDeque<Room> q = new ArrayDeque<>();
        for (Room x : l.rooms) x.depth = -1;
        start.depth = 0;
        q.add(start);
        while (!q.isEmpty()) {
            Room c = q.poll();
            for (Room.Dir d : c.doors) {
                Room n = l.neighbor(c, d);
                if (n != null && n.depth < 0) { n.depth = c.depth + 1; q.add(n); }
            }
        }
        Room boss = start;
        for (Room x : l.rooms) if (x.depth > boss.depth || (x.depth == boss.depth && x.doors.size() < boss.doors.size())) boss = x;
        boss.type = Room.Type.BOSS;
        boss.height = 16;
        // Raumtypen verteilen
        for (Room x : l.rooms) {
            if (x.type != Room.Type.COMBAT) continue;
            float f = r.nextFloat();
            if (kind == Gate.Kind.PARKOUR) {
                x.type = f < 0.6f ? Room.Type.PARKOUR : f < 0.85f ? Room.Type.COMBAT : Room.Type.TREASURE;
            } else if (kind == Gate.Kind.TIMED) {
                x.type = f < 0.7f ? Room.Type.COMBAT : f < 0.85f ? Room.Type.ELITE : Room.Type.TRAP;
            } else {
                x.type = f < 0.45f ? Room.Type.COMBAT : f < 0.6f ? Room.Type.ELITE : f < 0.72f ? Room.Type.PARKOUR
                        : f < 0.84f ? Room.Type.TREASURE : f < 0.93f ? Room.Type.TRAP : Room.Type.SHRINE;
            }
        }
        if (big) sizes(l, boss, rank, r);
        else for (Room x : l.rooms) {
            float f = r.nextFloat();
            if (x == boss) { x.size = 35; x.height = 18; }
            else if (x.type == Room.Type.PARKOUR) jumpRoom(x, kind);
            else if (x.type == Room.Type.COMBAT || x.type == Room.Type.ELITE || x.type == Room.Type.TRAP) { x.size = f < 0.35f ? 21 : f < 0.75f ? 27 : 35; x.height = x.size >= 35 ? 14 : x.size >= 27 ? 11 : 9; }
        }
        if (!big && kind != Gate.Kind.PARKOUR && l.rooms.size() >= 6) {
            // Ein Zwischenboss in groesseren klassischen Dungeons
            for (Room x : l.rooms) if (x.type == Room.Type.ELITE && rank.ordinal() >= 2) { x.type = Room.Type.MINIBOSS; x.miniboss = miniboss(rank, r); break; }
        }
        // Mindestens ein Kampfraum
        if (l.rooms.stream().noneMatch(x -> x.type == Room.Type.COMBAT || x.type == Room.Type.ELITE)) {
            for (Room x : l.rooms) if (x.type != Room.Type.START && x.type != Room.Type.BOSS) { x.type = Room.Type.COMBAT; break; }
        }
        return l;
    }

    /** Zwischenboss: Boss eines Themas, das zum Rang passt. */
    static String miniboss(Rank rank, RandomSource r) {
        List<String> l = new ArrayList<>();
        for (Theme t : Theme.values()) if (t.min.ordinal() <= rank.ordinal() && t.max.ordinal() >= rank.ordinal() && t != Theme.VOID && dev.awakened.server.mobs.Mobs.SPECS.containsKey(t.boss)) l.add(t.boss);
        return l.get(r.nextInt(l.size()));
    }

    /** Koloss: sehr unterschiedliche Hallengroessen, mehrere Zwischenbosse, Hordenhallen. */
    private static void sizes(Layout l, Room boss, Rank rank, RandomSource r) {
        int mini = 0, horde = 0;
        for (Room x : l.rooms) {
            float f = r.nextFloat();
            if (x == boss) { x.size = 51; x.height = 26; continue; }
            if (x.type == Room.Type.START) { x.size = 25; x.height = 14; continue; }
            if (x.type == Room.Type.PARKOUR) { jumpRoom(x, Gate.Kind.NORMAL); continue; }
            if (x.type == Room.Type.SHRINE || x.type == Room.Type.TREASURE) { x.size = f < 0.5f ? 21 : 27; x.height = 11; continue; }
            x.size = f < 0.25f ? 27 : f < 0.65f ? 35 : 45;
            x.height = x.size >= 45 ? 18 : x.size >= 35 ? 15 : 11;
            if (x.size >= 35 && mini < 1 + rank.ordinal() / 3 && x.type == Room.Type.ELITE) { x.type = Room.Type.MINIBOSS; x.miniboss = miniboss(rank, r); mini++; }
            else if (x.size >= 45 && horde < 2) { x.type = Room.Type.HORDE; horde++; }
        }
        if (mini == 0) for (Room x : l.rooms) if (x.type == Room.Type.COMBAT && x.size >= 35) { x.type = Room.Type.MINIBOSS; x.miniboss = miniboss(rank, r); break; }
    }

    /** Sprungraeume sind hoch, in Pruefungs-Gates noch groesser (drei Abschnitte). */
    private static void jumpRoom(Room x, Gate.Kind kind) {
        x.size = kind == Gate.Kind.PARKOUR ? 35 : 27;
        x.height = kind == Gate.Kind.PARKOUR ? 32 : 24;
    }

    private void add(Room r) {
        rooms.add(r);
        grid.put(key(r.gx, r.gz), r);
    }

    private static void connect(Room a, Room b, Room.Dir d) {
        a.doors.add(d);
        b.doors.add(opposite(d));
    }

    public static Room.Dir opposite(Room.Dir d) {
        return switch (d) { case N -> Room.Dir.S; case S -> Room.Dir.N; case E -> Room.Dir.W; case W -> Room.Dir.E; };
    }

    public Room neighbor(Room c, Room.Dir d) {
        return at(c.gx + (d == Room.Dir.E ? 1 : d == Room.Dir.W ? -1 : 0), c.gz + (d == Room.Dir.S ? 1 : d == Room.Dir.N ? -1 : 0));
    }
}
