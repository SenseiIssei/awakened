package dev.awakened.server.dungeon;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.Direction;

/** Kulissen fuer Sturmkarawane, Spiegelarchiv, Maskenzirkus und Walkadaver (aufgerufen aus Scene). */
final class SceneNeuB {
    private SceneNeuB() {}

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static Block glass(DyeColor c) { return Blocks.STAINED_GLASS.pick(c); }
    private static Block wool(DyeColor c) { return Blocks.WOOL.pick(c); }
    private static Block conc(DyeColor c) { return Blocks.CONCRETE.pick(c); }
    private static BlockState along(Block b, Direction.Axis a) { return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a); }
    private static BlockState candles(int n) { return Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, n); }

    // ── Wandmuster ─────────────────────────────────────────────────────

    /** Muster der Wand oder null fuer die gewoehnliche Wand. */
    static Block wall(Theme th, int x, int y, int z, int k) {
        int m = Math.floorMod(x + z, 12);
        switch (th) {
            case DUENE -> { // Schichten aus Terrakotta, dazwischen Fensterboegen mit Teppich
                if (k >= 4 && k <= 7 && m >= 4 && m <= 6) return k == 7 ? Blocks.CHISELED_RED_SANDSTONE : m == 5 ? glass(DyeColor.ORANGE) : Blocks.ACACIA_PLANKS;
                int s = Math.floorMod(y * 3 + (x + z) / 9, 11);
                if (s == 0) return Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE);
                if (s == 4) return Blocks.TERRACOTTA;
            }
            case SPIEGEL -> { // Regale mit Spiegelnischen
                if (k >= 2 && k <= 7 && m >= 7 && m <= 9) return m == 8 && k <= 6 ? glass(DyeColor.LIGHT_GRAY) : Blocks.QUARTZ_BRICKS;
                if (k % 4 == 0) return Blocks.SMOOTH_QUARTZ;
                if (k >= 1 && Math.floorMod(x * 5 + z * 3 + y, 37) == 0) return Blocks.AMETHYST_BLOCK;
            }
            case MASKE -> { // Zeltbahnen, oben ein Rautenfries
                if (k == 9) return m % 2 == 0 ? conc(DyeColor.YELLOW) : conc(DyeColor.PURPLE);
                if (k == 3 && m == 0) return Blocks.SHROOMLIGHT;
                return Math.floorMod(x + z, 6) < 3 ? conc(DyeColor.RED) : conc(DyeColor.WHITE);
            }
            case WAL -> { // Rippen mit Gewebe dazwischen, darin leuchtende Adern
                if (Math.floorMod(x + z, 8) == 0) return Blocks.BONE_BLOCK;
                int v = Math.floorMod(x * 7 + z * 11 + y * 5, 31);
                if (v == 0) return Blocks.SEA_LANTERN;
                if (v == 1 || v == 2) return glass(DyeColor.PINK);
                return v < 14 ? Blocks.NETHER_WART_BLOCK : v < 20 ? Blocks.CRIMSON_HYPHAE : Blocks.CRIMSON_NYLIUM;
            }
            default -> {}
        }
        return null;
    }

    // ── Schaustuecke ───────────────────────────────────────────────────

    static void show(Scene s, int x, int y, int z, int top) {
        Paint p = s.p;
        RandomSource r = s.r;
        boolean second = r.nextBoolean();
        switch (s.th) {
            case DUENE -> { if (second) camel(p, x, y, z); else tent(p, x, y, z, top); }
            case SPIEGEL -> { if (second) bookTower(p, x, y, z, top); else lens(p, x, y, z, top); }
            case MASKE -> { if (second) face(p, x, y, z, top); else carousel(p, x, y, z, top); }
            case WAL -> { if (second) anemone(p, x, y, z, top); else sac(p, x, y, z, top); }
            default -> {}
        }
    }

    /** Haendlerzelt mit gestreiftem Dach und Auslage. */
    private static void tent(Paint p, int x, int y, int z, int top) {
        int peak = Math.min(y + 9, top);
        p.disc(x, y, z, 4.3, () -> Blocks.ACACIA_PLANKS);
        for (int h = y + 1; h <= peak; h++) p.set(x, h, z, Blocks.ACACIA_LOG);
        p.set(x, peak + 1, z, Blocks.OCHRE_FROGLIGHT);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 0.9 || d > 4.4) continue;
            int h = peak - 1 - (int) Math.round(d * (peak - y - 4) / 4.4);
            int slice = Math.floorMod((int) Math.floor(Math.toDegrees(Math.atan2(dz, dx)) / 30), 2);
            p.set(x + dx, h, z + dz, slice == 0 ? wool(DyeColor.ORANGE) : wool(DyeColor.WHITE));
            if (d > 3.9 && Math.floorMod(dx + dz, 3) == 0) for (int k = y + 1; k < h; k++) p.set(x + dx, k, z + dz, Blocks.ACACIA_FENCE);
        }
        for (int dx = -2; dx <= 2; dx++) { p.set(x + dx, y + 1, z + 2, dx % 2 == 0 ? Blocks.BARREL : Blocks.ACACIA_PLANKS); }
        p.set(x - 1, y + 2, z + 2, Blocks.DECORATED_POT);
        p.set(x + 2, y + 2, z + 2, candles(3));
        p.set(x + 2, y + 1, z - 1, Blocks.HAY_BLOCK);
        p.set(x - 2, y + 1, z - 1, Blocks.LOOM);
    }

    /** Steinernes Kamel mit Packsattel, liegend. */
    private static void camel(Paint p, int x, int y, int z) {
        for (int dx = -3; dx <= 2; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 1; h <= 3; h++)
            if (h < 3 || Math.abs(dz) < 1 || Math.abs(dx) < 2) p.set(x + dx, y + h, z + dz, h == 1 ? Blocks.RED_SANDSTONE : Blocks.SMOOTH_RED_SANDSTONE);
        for (int h = 2; h <= 5; h++) p.set(x + 3, y + h, z, Blocks.SMOOTH_RED_SANDSTONE);
        p.set(x + 4, y + 5, z, Blocks.CUT_RED_SANDSTONE);
        p.set(x + 4, y + 6, z, Blocks.SMOOTH_RED_SANDSTONE);
        p.set(x + 3, y + 6, z, Blocks.SMOOTH_RED_SANDSTONE);
        for (int dz = -2; dz <= 2; dz += 4) for (int dx = -3; dx <= 2; dx += 5) p.set(x + dx, y + 1, z + dz, Blocks.CUT_RED_SANDSTONE);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -2; dx <= 0; dx++) p.set(x + dx, y + 4, z + dz, dz == 0 ? wool(DyeColor.RED) : wool(DyeColor.YELLOW));
        for (int dz = -2; dz <= 2; dz += 4) { p.set(x - 1, y + 3, z + dz, Blocks.BARREL); p.set(x - 1, y + 2, z + dz, wool(DyeColor.RED)); p.set(x, y + 3, z + dz, Blocks.HAY_BLOCK); }
        p.set(x - 1, y + 5, z, Blocks.ACACIA_FENCE);
        p.set(x - 1, y + 6, z, Blocks.OCHRE_FROGLIGHT);
    }

    /** Grosse Linse in einem Ring, darunter der Lichtfleck. */
    private static void lens(Paint p, int x, int y, int z, int top) {
        p.disc(x, y, z, 4.2, () -> Blocks.POLISHED_BLACKSTONE);
        p.ring(x, y, z, 2.2, 3.1, () -> Blocks.AMETHYST_BLOCK);
        p.disc(x, y + 1, z, 1.2, () -> Blocks.SMOOTH_QUARTZ);
        p.set(x, y + 2, z, Blocks.PEARLESCENT_FROGLIGHT);
        int c = Math.min(y + 8, top - 4);
        if (c < y + 6) return;
        for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
            double d = Math.sqrt(a * a + b * b);
            if (d > 4.3) continue;
            p.set(x + a, c + b, z, d > 3.4 ? Blocks.GOLD_BLOCK : d < 1.2 ? Blocks.PEARLESCENT_FROGLIGHT : glass(DyeColor.LIGHT_BLUE));
            if (d < 2.4) { p.set(x + a, c + b, z + 1, glass(DyeColor.WHITE)); p.set(x + a, c + b, z - 1, glass(DyeColor.WHITE)); }
        }
        for (int dx = -4; dx <= 4; dx += 8) for (int h = y + 1; h <= c; h++) p.set(x + dx, h, z, Blocks.QUARTZ_PILLAR);
        for (int h = c + 5; h <= top; h++) p.set(x, h, z, Blocks.IRON_CHAIN);
    }

    /** Buecherturm mit umlaufendem Sims und Leselichtern. */
    private static void bookTower(Paint p, int x, int y, int z, int top) {
        p.disc(x, y + 1, z, 3.2, () -> Blocks.SMOOTH_QUARTZ);
        int end = Math.min(y + 12, top);
        for (int h = y + 2; h <= end; h++) {
            int hh = h - y;
            boolean sill = hh % 4 == 1;
            p.ring(x, h, z, 1.2, sill ? 3.2 : 2.4, () -> sill ? Blocks.QUARTZ_BRICKS : Blocks.BOOKSHELF);
            p.disc(x, h, z, 1.2, () -> Blocks.CHISELED_QUARTZ_BLOCK);
            double t = hh * 0.9;
            p.set(x + (int) Math.round(Math.cos(t) * 3.4), h, z + (int) Math.round(Math.sin(t) * 3.4), Blocks.PEARLESCENT_FROGLIGHT);
            p.set(x + (int) Math.round(Math.cos(t + 3.1) * 4), h, z + (int) Math.round(Math.sin(t + 3.1) * 4), Blocks.BOOKSHELF);
        }
        for (int[] q : SIDES) { p.set(x + q[0] * 3, y + 2, z + q[1] * 3, Blocks.LECTERN); p.set(x + q[0] * 4, y + 1, z + q[1] * 4, Blocks.AMETHYST_BLOCK); }
    }

    /** Karussell mit Kegeldach. */
    private static void carousel(Paint p, int x, int y, int z, int top) {
        p.disc(x, y + 1, z, 4.2, () -> conc(DyeColor.PURPLE));
        p.ring(x, y + 1, z, 3.4, 4.3, () -> Blocks.GOLD_BLOCK);
        int roof = Math.min(y + 7, top - 4);
        if (roof < y + 5) roof = y + 5;
        for (int h = y + 2; h <= roof + 3; h++) p.set(x, h, z, h % 3 == 0 ? Blocks.SHROOMLIGHT : conc(DyeColor.RED));
        for (int k = 0; k <= 3; k++) {
            int kk = k;
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 4.4 - kk * 1.2 || d < 4.4 - (kk + 1) * 1.2 - 0.3) continue;
                int slice = Math.floorMod((int) Math.floor(Math.toDegrees(Math.atan2(dz, dx)) / 30), 2);
                p.set(x + dx, roof + k, z + dz, slice == 0 ? conc(DyeColor.RED) : conc(DyeColor.WHITE));
            }
        }
        DyeColor[] coat = {DyeColor.BLACK, DyeColor.WHITE, DyeColor.BROWN, DyeColor.PINK, DyeColor.LIGHT_BLUE, DyeColor.YELLOW};
        for (int i = 0; i < 6; i++) {
            double t = Math.PI * 2 * i / 6;
            int hx = x + (int) Math.round(Math.cos(t) * 3), hz = z + (int) Math.round(Math.sin(t) * 3), up = y + 3 + i % 2;
            for (int h = y + 2; h < roof; h++) p.set(hx, h, hz, Blocks.COPPER_BARS.waxed().unaffected());
            p.set(hx, up, hz, wool(coat[i]));
        }
    }

    /** Riesenmaske: eine Haelfte lacht, die andere weint. */
    private static void face(Paint p, int x, int y, int z, int top) {
        int c = y + 6;
        if (c + 5 > top) c = Math.max(y + 5, top - 5);
        for (int a = -4; a <= 4; a++) for (int b = -5; b <= 5; b++) {
            if (a * a / 17.0 + b * b / 26.0 > 1.02) continue;
            p.set(x + a, c + b, z, a < 0 ? conc(DyeColor.WHITE) : a == 0 ? conc(DyeColor.YELLOW) : conc(DyeColor.PURPLE));
            p.set(x + a, c + b, z - 1, conc(DyeColor.BLACK));
        }
        for (int s = -1; s <= 1; s += 2) { p.set(x + s * 2, c + 1, z, Blocks.SHROOMLIGHT); p.set(x + s * 2, c + 2, z, conc(DyeColor.BLACK)); p.set(x + s, c + 1, z, conc(DyeColor.BLACK)); }
        for (int a = -3; a <= 0; a++) p.set(x + a, c - 2 - (a == -3 ? -1 : a == 0 ? 1 : 0), z, conc(DyeColor.RED));
        for (int a = 1; a <= 3; a++) p.set(x + a, c - 3 - (a == 3 ? 1 : 0), z, conc(DyeColor.BLACK));
        for (int h = 0; h < 3; h++) p.set(x + 2, c - h, z, conc(DyeColor.LIGHT_BLUE));
        for (int a = -2; a <= 2; a++) p.set(x + a, y + 1, z, Blocks.GOLD_BLOCK);
        for (int a = -4; a <= 4; a += 8) for (int h = y + 1; h <= c + 2; h++) p.set(x + a, h, z - 2, wool(DyeColor.RED));
    }

    /** Rippenbogen mit haengender Organblase. */
    private static void sac(Paint p, int x, int y, int z, int top) {
        int high = Math.min(11, top - y - 1);
        for (int k = -3; k <= 3; k += 3) for (int i = 0; i <= 26; i++) {
            double t = Math.PI * i / 26;
            p.set(x + (int) Math.round(Math.cos(t) * 5), y + (int) Math.round(Math.sin(t) * high), z + k, Blocks.BONE_BLOCK);
        }
        int c = Math.max(y + 4, y + high - 4);
        p.sphere(x, c, z, 2.6, () -> glass(DyeColor.PINK));
        p.sphere(x, c, z, 1.4, () -> Blocks.SHROOMLIGHT);
        for (int h = c + 3; h < y + high; h++) p.set(x, h, z, Blocks.CRIMSON_STEM);
        for (int[] q : SIDES) { p.set(x + q[0] * 3, y + 1, z + q[1] * 2, Blocks.NETHER_WART_BLOCK); p.set(x + q[0] * 4, y + 1, z + q[1] * 2, Blocks.SEA_LANTERN); }
        p.disc(x, y, z, 2.6, () -> Blocks.NETHER_WART_BLOCK);
    }

    /** Leuchtende Riesenanemone. */
    private static void anemone(Paint p, int x, int y, int z, int top) {
        int h = Math.min(6, top - y - 5);
        if (h < 3) h = 3;
        for (int k = 1; k <= h; k++) p.disc(x, y + k, z, k == 1 ? 2.3 : 1.3, () -> Blocks.BUBBLE_CORAL_BLOCK);
        p.disc(x, y + h + 1, z, 3.2, () -> glass(DyeColor.CYAN));
        p.disc(x, y + h + 2, z, 2.2, () -> glass(DyeColor.CYAN));
        p.disc(x, y + h + 1, z, 1.2, () -> Blocks.SEA_LANTERN);
        for (int i = 0; i < 8; i++) {
            double t = Math.PI * 2 * i / 8;
            int tx = x + (int) Math.round(Math.cos(t) * 3.4), tz = z + (int) Math.round(Math.sin(t) * 3.4);
            for (int k = 0; k < 3; k++) p.set(tx, y + h + 1 + k, tz, k == 2 ? Blocks.SEA_LANTERN : Blocks.TUBE_CORAL_BLOCK);
        }
        p.ring(x, y, z, 2.4, 4.2, () -> p.r.nextInt(3) == 0 ? Blocks.SEA_LANTERN : Blocks.CRIMSON_NYLIUM);
    }

    // ── Kleinteile ─────────────────────────────────────────────────────

    static void prop(Scene s, Scene.Area a, int x, int z) {
        Paint p = s.p;
        RandomSource r = s.r;
        int y = a.y, k = r.nextInt(5);
        switch (s.th) {
            case DUENE -> {
                switch (k) {
                    case 0 -> { // Umgestuerzter Karren
                        for (int dx = -1; dx <= 1; dx++) { p.set(x + dx, y + 1, z, Blocks.ACACIA_PLANKS); p.set(x + dx, y + 2, z, dx == 0 ? Blocks.BARREL : Blocks.ACACIA_FENCE); }
                        p.set(x + 2, y + 1, z, along(Blocks.STRIPPED_ACACIA_LOG, Direction.Axis.X));
                        p.set(x - 2, y + 1, z + 1, Blocks.HAY_BLOCK);
                    }
                    case 1 -> { // Krugstapel
                        for (int[] q : SIDES) p.set(x + q[0], y + 1, z + q[1], Blocks.DECORATED_POT);
                        p.set(x, y + 1, z, Blocks.TERRACOTTA);
                        p.set(x, y + 2, z, Blocks.DECORATED_POT);
                    }
                    case 2 -> { // Duene
                        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) { int hh = 2 - (int) Math.round(Math.sqrt(dx * dx * 0.6 + dz * dz * 1.4)); for (int h = 1; h <= hh; h++) if (a.in(x + dx, z + dz)) p.set(x + dx, y + h, z + dz, Blocks.RED_SANDSTONE); }
                        p.set(x, y + 2, z, Blocks.SMOOTH_RED_SANDSTONE);
                        p.set(x, y + 3, z, r.nextBoolean() ? Blocks.BONE_BLOCK : Blocks.ACACIA_FENCE);
                    }
                    case 3 -> { // Sonnensegel
                        int h = 4;
                        for (int[] q : new int[][]{{2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) for (int i = 1; i <= h; i++) if (a.in(x + q[0], z + q[1])) p.set(x + q[0], y + i, z + q[1], Blocks.ACACIA_FENCE);
                        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (a.in(x + dx, z + dz)) p.set(x + dx, y + h + 1, z + dz, dx % 2 == 0 ? wool(DyeColor.RED) : wool(DyeColor.ORANGE));
                        p.set(x, y + 1, z, Blocks.OCHRE_FROGLIGHT);
                    }
                    default -> { // Wegzeichen
                        for (int i = 1; i <= 5; i++) p.set(x, y + i, z, i == 5 ? Blocks.OCHRE_FROGLIGHT : i == 3 ? Blocks.CHISELED_RED_SANDSTONE : Blocks.CUT_RED_SANDSTONE);
                        p.set(x + 1, y + 1, z, Blocks.CUT_RED_SANDSTONE);
                        p.set(x - 1, y + 1, z, Blocks.CUT_RED_SANDSTONE);
                    }
                }
            }
            case SPIEGEL -> {
                switch (k) {
                    case 0 -> { // Stehspiegel
                        for (int dx = -1; dx <= 1; dx++) for (int i = 1; i <= 4; i++) p.set(x + dx, y + i, z, dx == 0 && i > 1 && i < 4 ? glass(DyeColor.LIGHT_BLUE) : Blocks.GOLD_BLOCK);
                    }
                    case 1 -> { // Regalreihe
                        for (int dx = -2; dx <= 2; dx++) for (int i = 1; i <= 3; i++) if (a.in(x + dx, z)) p.set(x + dx, y + i, z, r.nextInt(6) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                        p.set(x, y + 4, z, candles(4));
                    }
                    case 2 -> { // Prisma
                        p.set(x, y + 1, z, Blocks.SMOOTH_QUARTZ);
                        p.set(x, y + 2, z, Blocks.AMETHYST_BLOCK);
                        p.set(x, y + 3, z, Blocks.PEARLESCENT_FROGLIGHT);
                        p.set(x, y + 4, z, glass(DyeColor.WHITE));
                        DyeColor[] c = {DyeColor.RED, DyeColor.LIME, DyeColor.BLUE};
                        for (int i = 0; i < 3; i++) if (a.in(x + 2 + i, z + i - 1)) p.set(x + 2, y, z + i - 1, conc(c[i]));
                    }
                    case 3 -> { // Buecherstapel
                        for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 1; dz++) for (int i = 1; i <= 1 + r.nextInt(3); i++) p.set(x + dx, y + i, z + dz, r.nextInt(4) == 0 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN) : Blocks.BOOKSHELF);
                    }
                    default -> { // Schreibpult
                        p.set(x, y + 1, z, Blocks.LECTERN);
                        p.set(x + 1, y + 1, z, Blocks.CARTOGRAPHY_TABLE);
                        p.set(x + 1, y + 2, z, candles(2));
                        p.set(x - 1, y + 1, z, s.stairs().defaultBlockState());
                    }
                }
            }
            case MASKE -> {
                switch (k) {
                    case 0 -> { // Podest des Dompteurs
                        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(x + dx, y + 1, z + dz, (dx + dz & 1) == 0 ? conc(DyeColor.RED) : conc(DyeColor.YELLOW));
                        p.set(x, y + 2, z, Blocks.GOLD_BLOCK);
                    }
                    case 1 -> { // Feuerreifen
                        for (int i = 0; i < 16; i++) { double t = Math.PI * 2 * i / 16; p.set(x + (int) Math.round(Math.cos(t) * 2), y + 4 + (int) Math.round(Math.sin(t) * 2), z, i % 4 == 0 ? Blocks.SHROOMLIGHT : conc(DyeColor.ORANGE)); }
                        p.set(x, y + 1, z, Blocks.POLISHED_BLACKSTONE);
                    }
                    case 2 -> { // Kanone fuer Artisten
                        int d = r.nextBoolean() ? 1 : -1;
                        for (int i = -1; i <= 2; i++) p.set(x + d * i, y + 2 + (i > 0 ? i - 1 : 0), z, i == 2 ? conc(DyeColor.YELLOW) : conc(DyeColor.RED));
                        for (int dz = -1; dz <= 1; dz += 2) p.set(x, y + 1, z + dz, Blocks.DARK_OAK_PLANKS);
                        p.set(x, y + 1, z, Blocks.DARK_OAK_PLANKS);
                    }
                    case 3 -> { // Ballons
                        DyeColor[] c = {DyeColor.RED, DyeColor.LIGHT_BLUE, DyeColor.LIME, DyeColor.YELLOW};
                        for (int i = 0; i < 3; i++) { int dx = r.nextInt(3) - 1, dz = r.nextInt(3) - 1, h = 3 + r.nextInt(3); for (int j = 1; j < h; j++) p.set(x + dx, y + j, z + dz, Blocks.IRON_CHAIN); p.set(x + dx, y + h, z + dz, conc(c[r.nextInt(4)])); p.set(x + dx, y + h + 1, z + dz, conc(c[r.nextInt(4)])); }
                    }
                    default -> { // Sitzreihen
                        for (int row = 0; row < 2; row++) for (int dx = -2; dx <= 2; dx++) if (a.in(x + dx, z + row)) { if (row == 1) p.set(x + dx, y + 1, z + row, conc(DyeColor.PURPLE)); p.set(x + dx, y + 1 + row, z + row, s.stairs().defaultBlockState()); }
                        if (r.nextBoolean()) p.set(x, y + 3, z + 1, Blocks.GLAZED_TERRACOTTA.pick(DyeColor.YELLOW));
                    }
                }
            }
            case WAL -> {
                switch (k) {
                    case 0 -> { // Einzelne Rippe
                        int h = 5 + r.nextInt(4), d = r.nextBoolean() ? 1 : -1;
                        for (int i = 1; i <= h; i++) p.set(x + d * (int) Math.round(Math.pow(i / (double) h, 2.2) * 3), y + i, z, Blocks.BONE_BLOCK);
                        p.set(x, y + 1, z + 1, Blocks.NETHER_WART_BLOCK);
                        p.set(x, y + 1, z - 1, Blocks.NETHER_WART_BLOCK);
                    }
                    case 1 -> { // Polypengruppe
                        for (int i = 0; i < 4; i++) { int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2, h = 1 + r.nextInt(3); for (int j = 1; j <= h; j++) p.set(x + dx, y + j, z + dz, Blocks.BUBBLE_CORAL_BLOCK); p.set(x + dx, y + h + 1, z + dz, Blocks.SEA_LANTERN); }
                    }
                    case 2 -> { // Parasitenei
                        for (int[] q : SIDES) for (int i = 1; i <= 2; i++) p.set(x + q[0], y + i, z + q[1], i == 1 ? Blocks.NETHER_WART_BLOCK : glass(DyeColor.PINK));
                        p.set(x, y + 1, z, Blocks.SHROOMLIGHT);
                        p.set(x, y + 2, z, Blocks.SHROOMLIGHT);
                        p.set(x, y + 3, z, glass(DyeColor.PINK));
                    }
                    case 3 -> { // Verschlucktes Boot
                        for (int dx = -2; dx <= 2; dx++) { p.set(x + dx, y + 1, z, Blocks.SPRUCE_PLANKS); if (Math.abs(dx) < 2) for (int dz = -1; dz <= 1; dz += 2) p.set(x + dx, y + 1 + (r.nextInt(4) == 0 ? 0 : 1), z + dz, Blocks.DARK_OAK_PLANKS); }
                        for (int i = 2; i <= 4; i++) p.set(x, y + i, z, Blocks.STRIPPED_SPRUCE_LOG);
                        p.set(x + 1, y + 2, z, Blocks.BARREL);
                    }
                    default -> { // Aderstrang zur Decke
                        int top = a.ceil(x, z);
                        for (int i = 1; y + i < top; i++) p.set(x, y + i, z, i % 5 == 3 ? Blocks.SEA_LANTERN : Blocks.CRIMSON_STEM);
                        for (int[] q : SIDES) { p.set(x + q[0], y + 1, z + q[1], Blocks.CRIMSON_HYPHAE); if (top - y > 6) p.set(x + q[0], top - 1, z + q[1], Blocks.NETHER_WART_BLOCK); }
                    }
                }
            }
            default -> {}
        }
    }
}
