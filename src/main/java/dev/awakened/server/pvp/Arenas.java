package dev.awakened.server.pvp;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/**
 * Duell-Arenen in der Dungeon-Dimension, je Art mehrere Kopien nebeneinander.
 * Gebaut wird erst beim ersten Gebrauch (die Dimension wird beim Start geleert).
 */
final class Arenas {
    private Arenas() {}

    static final int Y = 100, HALF = 16, COPIES = 4;
    private static final int BASE_Z = -41000, STEP = 120;

    enum Arena {
        SAEULENHOF("Säulenhof", "Marmor, Säulen, Deckung", Items.QUARTZ_PILLAR),
        GLUTGRUBE("Glutgrube", "Basalt und Lavarinnen am Rand", Items.MAGMA_BLOCK),
        EISSPIEGEL("Eisspiegel", "Glattes Eis, kalte Kristalle", Items.PACKED_ICE),
        STERNENDECK("Sternendeck", "Deck eines Wracks im All", Items.SEA_LANTERN),
        LICHTUNG("Waldlichtung", "Gras, Bäume, Büsche", Items.OAK_SAPLING),
        HIMMELSRING("Himmelsring", "Schmaler Ring über dem Nichts", Items.END_ROD);

        final String title, desc;
        final Item icon;
        Arena(String title, String desc, Item icon) { this.title = title; this.desc = desc; this.icon = icon; }
    }

    /** Eine gebaute Kopie. */
    static final class Slot {
        final Arena arena;
        final BlockPos c;
        boolean built, busy;
        Slot(Arena a, BlockPos c) { this.arena = a; this.c = c; }

        Vec3 spawn(int side) { return new Vec3(c.getX() + 0.5, Y + 1, c.getZ() + 0.5 + side * (HALF - 4)); }
        float yaw(int side) { return side < 0 ? 0f : 180f; }
        Vec3 stand() { return new Vec3(c.getX() + 0.5, Y + 8, c.getZ() + 0.5 - HALF - 4.5); }
        AABB box() { return new AABB(c.getX() - HALF - 8, Y - 30, c.getZ() - HALF - 8, c.getX() + HALF + 9, Y + 30, c.getZ() + HALF + 9); }
        boolean inFight(Vec3 p) { return Math.abs(p.x - c.getX() - 0.5) <= HALF + 1 && Math.abs(p.z - c.getZ() - 0.5) <= HALF + 1 && p.y > Y - 6; }
    }

    private static final EnumMap<Arena, List<Slot>> SLOTS = new EnumMap<>(Arena.class);

    static {
        for (Arena a : Arena.values()) {
            List<Slot> l = new ArrayList<>();
            for (int k = 0; k < COPIES; k++) l.add(new Slot(a, new BlockPos(a.ordinal() * STEP, Y, BASE_Z - k * STEP)));
            SLOTS.put(a, l);
        }
    }

    static List<Slot> all() {
        List<Slot> l = new ArrayList<>();
        for (List<Slot> x : SLOTS.values()) l.addAll(x);
        return l;
    }

    /** Freie Kopie der gewuenschten Art (null = irgendeine), sonst null. */
    static Slot take(ServerLevel l, Arena want, RandomSource r) {
        List<Arena> order = new ArrayList<>();
        if (want != null) order.add(want);
        else {
            List<Arena> all = new ArrayList<>(List.of(Arena.values()));
            java.util.Collections.shuffle(all, new java.util.Random(r.nextLong()));
            order.addAll(all);
        }
        for (Arena a : order) for (Slot s : SLOTS.get(a)) {
            if (s.busy) continue;
            if (!s.built) build(l, s);
            s.busy = true;
            return s;
        }
        return null;
    }

    static int free(Arena a) { int n = 0; for (Slot s : SLOTS.get(a)) if (!s.busy) n++; return n; }

    static void reset() { for (Slot s : all()) { s.built = false; s.busy = false; } }

    // ---------------------------------------------------------------- Bau

    private static void put(ServerLevel l, int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), s, 2); }
    private static BlockState b(Block b) { return b.defaultBlockState(); }

    static void build(ServerLevel l, Slot s) {
        int cx = s.c.getX(), cz = s.c.getZ();
        RandomSource r = RandomSource.create(s.arena.ordinal() * 31L + cz);
        BlockState barrier = b(Blocks.BARRIER), light = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
        boolean ring = s.arena == Arena.HIMMELSRING;
        for (int x = -HALF - 1; x <= HALF + 1; x++)
            for (int z = -HALF - 1; z <= HALF + 1; z++) {
                boolean edge = Math.abs(x) == HALF + 1 || Math.abs(z) == HALF + 1;
                if (edge) { for (int y = 1; y <= 14; y++) put(l, cx + x, Y + y, cz + z, barrier); continue; }
                put(l, cx + x, Y + 15, cz + z, barrier);
                double d = Math.sqrt(x * x + z * z);
                if (ring) {
                    // Ring mit Bruecke in der Mitte, sonst Leere (Sturz = Runde verloren)
                    if ((d > 9 && d < 15) || (Math.abs(x) <= 1 && d <= 15)) put(l, cx + x, Y, cz + z, d > 14 || Math.abs(x) == 1 && d <= 9 ? b(Blocks.PURPUR_PILLAR) : b(Blocks.END_STONE_BRICKS));
                    continue;
                }
                put(l, cx + x, Y, cz + z, floor(s.arena, x, z, r));
                put(l, cx + x, Y - 1, cz + z, b(Blocks.BEDROCK));
            }
        for (int x = -HALF + 2; x <= HALF - 2; x += 5) for (int z = -HALF + 2; z <= HALF - 2; z += 5) put(l, cx + x, Y + 9, cz + z, light);
        deco(l, s, cx, cz, r);
        // Tribuene hinter der Nordwand
        for (int x = -6; x <= 6; x++) for (int z = -HALF - 7; z <= -HALF - 3; z++) {
            put(l, cx + x, Y + 7, cz + z, b(Blocks.SMOOTH_QUARTZ));
            if (Math.abs(x) == 6 || z == -HALF - 7) for (int y = 8; y <= 9; y++) put(l, cx + x, Y + y, cz + z, b(Blocks.GLASS));
        }
        for (int x = -6; x <= 6; x++) put(l, cx + x, Y + 8, cz - HALF - 2, b(Blocks.GLASS_PANE));
        s.built = true;
    }

    private static BlockState floor(Arena a, int x, int z, RandomSource r) {
        return switch (a) {
            case SAEULENHOF -> (x + z) % 2 == 0 ? b(Blocks.SMOOTH_QUARTZ) : b(Blocks.POLISHED_DIORITE);
            case GLUTGRUBE -> Math.abs(x) >= HALF - 1 || Math.abs(z) >= HALF - 1 ? b(Blocks.MAGMA_BLOCK) : r.nextInt(6) == 0 ? b(Blocks.BLACKSTONE) : b(Blocks.POLISHED_BASALT);
            case EISSPIEGEL -> r.nextInt(5) == 0 ? b(Blocks.BLUE_ICE) : b(Blocks.PACKED_ICE);
            case STERNENDECK -> x % 4 == 0 && z % 4 == 0 ? b(Blocks.SEA_LANTERN) : (Math.abs(x) + Math.abs(z)) % 7 == 0 ? b(Blocks.DYED_TERRACOTTA.pick(DyeColor.CYAN)) : b(Blocks.POLISHED_DEEPSLATE);
            case LICHTUNG -> r.nextInt(7) == 0 ? b(Blocks.MOSS_BLOCK) : b(Blocks.GRASS_BLOCK);
            case HIMMELSRING -> b(Blocks.END_STONE_BRICKS);
        };
    }

    private static void deco(ServerLevel l, Slot s, int cx, int cz, RandomSource r) {
        switch (s.arena) {
            case SAEULENHOF -> {
                for (int[] q : new int[][]{{-7, -4}, {7, -4}, {-7, 4}, {7, 4}, {0, 0}})
                    for (int y = 1; y <= 5; y++) put(l, cx + q[0], Y + y, cz + q[1], y == 5 ? b(Blocks.CHISELED_QUARTZ_BLOCK) : b(Blocks.QUARTZ_PILLAR));
                for (int[] q : new int[][]{{-11, 0}, {11, 0}}) for (int x = -1; x <= 1; x++) put(l, cx + q[0] + x, Y + 1, cz + q[1], b(Blocks.QUARTZ_STAIRS));
            }
            case GLUTGRUBE -> {
                for (int i = 0; i < 6; i++) {
                    int x = r.nextInt(HALF * 2 - 8) - HALF + 4, z = r.nextInt(9) - 4;
                    for (int y = 1; y <= 2 + r.nextInt(3); y++) put(l, cx + x, Y + y, cz + z, b(Blocks.BASALT));
                }
                for (int x = -HALF; x <= HALF; x += 4) { put(l, cx + x, Y + 1, cz - HALF, b(Blocks.CAMPFIRE)); put(l, cx + x, Y + 1, cz + HALF, b(Blocks.SOUL_CAMPFIRE)); }
            }
            case EISSPIEGEL -> {
                for (int i = 0; i < 7; i++) {
                    int x = r.nextInt(HALF * 2 - 6) - HALF + 3, z = r.nextInt(11) - 5;
                    int h = 2 + r.nextInt(4);
                    for (int y = 1; y <= h; y++) put(l, cx + x, Y + y, cz + z, y == h ? b(Blocks.AMETHYST_CLUSTER) : b(Blocks.PACKED_ICE));
                }
            }
            case STERNENDECK -> {
                for (int[] q : new int[][]{{-8, 0}, {8, 0}}) for (int z = -3; z <= 3; z++) for (int y = 1; y <= 2; y++) put(l, cx + q[0], Y + y, cz + z, b(Blocks.IRON_BLOCK));
                for (int x = -2; x <= 2; x++) put(l, cx + x, Y + 1, cz, b(Blocks.IRON_BARS));
                put(l, cx, Y + 1, cz, b(Blocks.BEACON));
            }
            case LICHTUNG -> {
                for (int i = 0; i < 5; i++) {
                    int x = r.nextInt(HALF * 2 - 8) - HALF + 4, z = r.nextInt(13) - 6;
                    for (int y = 1; y <= 4; y++) put(l, cx + x, Y + y, cz + z, b(Blocks.OAK_LOG));
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 4; y <= 6; y++)
                        if (Math.abs(dx) + Math.abs(dz) + (y - 4) < 4 && l.getBlockState(new BlockPos(cx + x + dx, Y + y, cz + z + dz)).isAir())
                            put(l, cx + x + dx, Y + y, cz + z + dz, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                }
                for (int i = 0; i < 18; i++) put(l, cx + r.nextInt(HALF * 2) - HALF, Y + 1, cz + r.nextInt(HALF * 2) - HALF, r.nextBoolean() ? b(Blocks.SHORT_GRASS) : b(Blocks.POPPY));
            }
            case HIMMELSRING -> {
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    int x = (int) Math.round(Math.cos(a) * 14.5), z = (int) Math.round(Math.sin(a) * 14.5);
                    for (int y = 1; y <= 3; y++) put(l, cx + x, Y + y, cz + z, y == 3 ? b(Blocks.END_ROD) : b(Blocks.PURPUR_PILLAR));
                }
            }
        }
        // Spawn-Markierungen
        for (int side : new int[]{-1, 1}) put(l, cx, Y, cz + side * (HALF - 4), b(Blocks.STAINED_GLASS.pick(side < 0 ? DyeColor.RED : DyeColor.BLUE)));
    }
}
