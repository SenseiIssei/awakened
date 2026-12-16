package dev.awakened.server.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Ein Raum im Dungeon-Raster mit Typ, Lage und Zustand. */
public final class Room {
    public enum Type { START, COMBAT, ELITE, TREASURE, PARKOUR, SHRINE, TRAP, MINIBOSS, HORDE, BOSS }
    public enum Dir { N, S, E, W }

    public final int gx, gz;
    public Type type;
    public final EnumSet<Dir> doors = EnumSet.noneOf(Dir.class);
    /** Untere Ecke (Boden) und Groesse. */
    public BlockPos min;
    public int size = Layout.ROOM, height = 9;
    public int depth; // Abstand zum Start (Graph)
    /** Zwischenboss: Kennung aus einem anderen Thema. */
    public String miniboss;

    // Laufzeit
    public boolean entered, cleared;
    public int wave, waves;
    public final List<java.util.UUID> alive = new ArrayList<>();
    /** Parkour: Kontrollpunkt (Eingang) und zerbrechliche Plattformen. */
    public BlockPos checkpoint;
    public final List<BlockPos> fragile = new ArrayList<>();
    public final List<BlockPos> sealed = new ArrayList<>();
    public BlockPos shrine;
    /** Boden mit Void-Feldern unter der Sprungstrecke. */
    VoidFloor pit;
    /** Sprungstrecke dieses Raums. */
    Laufband band;
    public boolean shrineUsed;

    public Room(int gx, int gz, Type type) {
        this.gx = gx;
        this.gz = gz;
        this.type = type;
    }

    public AABB box() {
        return new AABB(min.getX(), min.getY() - 12, min.getZ(), min.getX() + size, min.getY() + height + 2, min.getZ() + size);
    }

    /** Innenbereich (ohne Waende), zum Pruefen ob ein Spieler drin ist. */
    public boolean inside(double x, double y, double z) {
        return x > min.getX() + 1 && x < min.getX() + size - 1 && z > min.getZ() + 1 && z < min.getZ() + size - 1
                && y > min.getY() - 20 && y < min.getY() + height + 1;
    }

    public BlockPos center() { return min.offset(size / 2, 1, size / 2); }
}
