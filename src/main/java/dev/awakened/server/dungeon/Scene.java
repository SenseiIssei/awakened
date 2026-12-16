package dev.awakened.server.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * Baut die grossen Hallen der Expeditionen: freie Grundrisse (Rotunde, Kreuz,
 * Schiff, Hoehle ...) mit Gewoelbe, Ausstattung je Reich und Gaenge dazwischen.
 */
final class Scene {
    enum Form { HALLE, ROTUNDE, KREUZ, OKTOGON, SCHIFF, HOEHLE, RAUTE }

    /** Eine Halle: Mitte, Boden, Halbachsen, Hoehe und Form. */
    static final class Area {
        final int cx, cz, y, rx, rz, h;
        final Form form;
        final double s1, s2;
        /** Ohne Boden (Schlucht): so tief reichen die Waende hinunter. */
        int pit;
        /** So viel hoeher liegt der Ausgang (Schacht). */
        int hub;

        Area(int cx, int y, int cz, int rx, int rz, int h, Form form, RandomSource r) {
            this.cx = cx; this.cz = cz; this.y = y; this.rx = rx; this.rz = rz; this.h = h;
            this.form = form;
            s1 = r.nextDouble() * 6.28;
            s2 = r.nextDouble() * 6.28;
        }

        boolean in(int x, int z) {
            int dx = x - cx, dz = z - cz;
            int ax = Math.abs(dx), az = Math.abs(dz);
            if (ax > rx || az > rz) return false;
            // Die Achsen bleiben frei, dort liegen die Tore.
            if (az <= 3 && ax <= rx * 0.8 || ax <= 3 && az <= rz * 0.8) return true;
            double fx = dx / (double) rx, fz = dz / (double) rz;
            return switch (form) {
                case HALLE -> ax + az <= rx + rz - 4;
                case ROTUNDE -> fx * fx + fz * fz <= 1;
                case KREUZ -> az <= rz * 0.42 || ax <= rx * 0.42;
                case OKTOGON -> Math.abs(fx) + Math.abs(fz) <= 1.42;
                case SCHIFF -> az <= rz * (0.55 + 0.45 * Math.abs(Math.cos(fx * Math.PI * 1.5)));
                case RAUTE -> Math.abs(fx) + Math.abs(fz) <= 1.12;
                case HOEHLE -> {
                    double a = Math.atan2(fz, fx);
                    double lim = 0.82 + 0.10 * Math.sin(3 * a + s1) + 0.08 * Math.sin(5 * a + s2);
                    yield Math.sqrt(fx * fx + fz * fz) <= lim;
                }
            };
        }

        int ceil(int x, int z) {
            double fx = (x - cx) / (double) rx, fz = (z - cz) / (double) rz;
            double d = Math.min(1, Math.sqrt(fx * fx + fz * fz));
            return y + switch (form) {
                case ROTUNDE, OKTOGON -> (int) Math.round(h * (0.55 + 0.45 * Math.sqrt(1 - d * d)));
                case SCHIFF -> (int) Math.round(h * (1 - 0.4 * fz * fz));
                case HOEHLE -> (int) Math.round(h * (0.62 + 0.2 * Math.sin(x * 0.21 + s1) * Math.cos(z * 0.17 + s2) + 0.18 * (1 - d)));
                case RAUTE -> (int) Math.round(h * (1 - 0.35 * (Math.abs(fx) + Math.abs(fz)) / 1.12));
                default -> h;
            };
        }

        /** Zufaellige Stelle im Innern mit Abstand zum Rand. */
        BlockPos random(RandomSource r, double part) {
            for (int t = 0; t < 60; t++) {
                int x = cx + (int) ((r.nextDouble() * 2 - 1) * rx * part), z = cz + (int) ((r.nextDouble() * 2 - 1) * rz * part);
                if (in(x, z) && in(x + 2, z) && in(x - 2, z) && in(x, z + 2) && in(x, z - 2)) return new BlockPos(x, y + 1, z);
            }
            return new BlockPos(cx, y + 1, cz);
        }

        boolean contains(double px, double py, double pz) {
            return Math.abs(px - cx) <= rx + 1 && Math.abs(pz - cz) <= rz + 1 && py > y - Math.max(6, pit + 4) && py < y + h + 3;
        }

        /** Letzte Innenspalte von der Mitte aus in diese Richtung. */
        BlockPos port(Direction d) {
            int x = cx, z = cz;
            while (in(x + d.getStepX(), z + d.getStepZ())) { x += d.getStepX(); z += d.getStepZ(); }
            return new BlockPos(x, y, z);
        }
    }

    final Paint p;
    final Theme th;
    final RandomSource r;

    Scene(Paint p, Theme th, RandomSource r) { this.p = p; this.th = th; this.r = r; }

    Block stairs() {
        return switch (th) {
            case GOBLIN -> Blocks.COBBLESTONE_STAIRS; case SPIDER -> Blocks.COBBLED_DEEPSLATE_STAIRS; case CRYPT -> Blocks.STONE_BRICK_STAIRS;
            case ICE -> Blocks.POLISHED_DIORITE_STAIRS; case INSECT -> Blocks.MUD_BRICK_STAIRS; case INFERNO -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
            case VOID -> Blocks.END_STONE_BRICK_STAIRS; case WRACK -> Blocks.POLISHED_ANDESITE_STAIRS; case TIDE -> Blocks.PRISMARINE_BRICK_STAIRS;
            case COG -> Blocks.BRICK_STAIRS; case BLOOD -> Blocks.RED_NETHER_BRICK_STAIRS; case TOMB -> Blocks.SMOOTH_SANDSTONE_STAIRS;
            case WERFT -> Blocks.SPRUCE_STAIRS; case PILZ -> Blocks.MANGROVE_STAIRS; case DORN -> Blocks.MOSSY_STONE_BRICK_STAIRS; case KETTE -> Blocks.DEEPSLATE_TILE_STAIRS; case DUENE -> Blocks.SMOOTH_RED_SANDSTONE_STAIRS; case SPIEGEL -> Blocks.SMOOTH_QUARTZ_STAIRS; case MASKE -> Blocks.CRIMSON_STAIRS; case WAL -> Blocks.CRIMSON_STAIRS;
        };
    }

    // ── Huelle ──────────────────────────────────────────────────────────

    void shell(Deque<Runnable> jobs, Area a) {
        int x0 = a.cx - a.rx - 2, x1 = a.cx + a.rx + 2;
        // Chunks einzeln vorladen, sonst stockt der erste Block in jedem neuen Chunk
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = (a.cz - a.rz - 2) >> 4; cz <= (a.cz + a.rz + 2) >> 4; cz++) {
            int fx = cx, fz = cz;
            jobs.add(() -> p.l.getChunk(fx, fz));
        }
        for (int x = x0; x <= x1; x += 2) {
            int from = x, to = Math.min(x1, x + 1);
            jobs.add(() -> { for (int k = from; k <= to; k++) slice(a, k); });
        }
    }

    private void slice(Area a, int x) {
        for (int z = a.cz - a.rz - 2; z <= a.cz + a.rz + 2; z++) {
            if (a.in(x, z)) {
                if (a.pit == 0) p.set(x, a.y, z, floor(a, x, z));
                else p.set(x, a.y - a.pit, z, Math.floorMod(x * 7 + z * 13, 23) == 0 ? th.light : p.floor());
                int c = a.ceil(x, z), top = c;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (a.in(x + dx, z + dz)) top = Math.max(top, a.ceil(x + dx, z + dz));
                for (int y = c; y <= top; y++) p.set(x, y, z, p.wall());
                if (Math.floorMod(x - a.cx, 7) == 0 && Math.floorMod(z - a.cz, 7) == 0) {
                    p.set(x, c - 2, z, Paint.light(13));
                    if (c - a.y > 11) p.set(x, a.y + 6, z, Paint.light(13));
                }
            } else {
                int top = -1;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (a.in(x + dx, z + dz)) top = Math.max(top, a.ceil(x + dx, z + dz));
                if (top < 0) continue;
                for (int y = a.y - a.pit; y <= top; y++) p.set(x, y, z, wallAt(a, x, y, z));
            }
        }
    }

    private Block floor(Area a, int x, int z) {
        int dx = x - a.cx, dz = z - a.cz;
        double d = Math.sqrt(dx * dx + dz * dz);
        // Muster im Boden je nach Form
        if (a.form == Form.ROTUNDE || a.form == Form.OKTOGON) { if (Math.abs(d % 9 - 4.5) < 0.6) return th.wallAlt; }
        else if (a.form == Form.SCHIFF || a.form == Form.KREUZ) { if (Math.abs(dz) == 3 || Math.abs(dx) == 3) return th.wallAlt; }
        else if (a.form != Form.HOEHLE && Math.floorMod(dx, 8) == 0 && Math.floorMod(dz, 8) == 0) return th.wallAlt;
        return p.floor();
    }

    private Block wallAt(Area a, int x, int y, int z) {
        int k = y - a.y;
        if (k == 4 && Math.floorMod(x + z, 6) == 0) return th.light;
        if (a.form != Form.HOEHLE && (k == 1 || k == 8 || Math.floorMod(x + z, 9) == 0)) return th.wallAlt;
        if (th == Theme.BLOOD && k >= 5 && k <= 11 && Math.floorMod(x + z, 9) >= 3 && Math.floorMod(x + z, 9) <= 5) return Blocks.STAINED_GLASS.pick(DyeColor.RED);
        if (th == Theme.WERFT) { int m = Math.floorMod(x + z, 8); if (k >= 5 && k <= 6 && m >= 3 && m <= 4) return Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE); if (k % 4 == 3) return Blocks.STRIPPED_SPRUCE_LOG; }
        if (th == Theme.PILZ) { int m = Math.floorMod(x * 3 + z * 5 + y * 7, 29); if (m == 0 && k >= 2) return Blocks.SHROOMLIGHT; if (k <= 2) return Blocks.MYCELIUM; if (m >= 24 && k >= 4) return Blocks.RED_MUSHROOM_BLOCK; }
        if (th == Theme.DORN) { int m = Math.floorMod(x + z, 7); if (k >= 3 && k <= 10) return m == 0 || k == 6 ? Blocks.CUT_COPPER.waxed().oxidized() : Blocks.STAINED_GLASS.pick(m % 3 == 1 ? DyeColor.LIGHT_BLUE : DyeColor.LIME); }
        if (th == Theme.KETTE) { int m = Math.floorMod(x + z, 10); if (k >= 2 && k <= 5 && m >= 3 && m <= 5) return k == 5 ? Blocks.CHISELED_DEEPSLATE : Blocks.TINTED_GLASS; if (k >= 2 && k <= 5 && (m == 2 || m == 6)) return Blocks.IRON_BLOCK; }
        if (th.ordinal() >= Theme.DUENE.ordinal()) { Block b = SceneNeuB.wall(th, x, y, z, k); if (b != null) return b; }
        if (th == Theme.WRACK && k >= 3 && k <= 5 && Math.floorMod(x + z, 14) >= 9) return Blocks.TINTED_GLASS;
        if (th == Theme.TIDE && k >= 6 && k <= 9 && Math.floorMod(x + z, 11) >= 7) return Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE);
        return p.wall();
    }

    // ── Gaenge ──────────────────────────────────────────────────────────

    /** Gang von einem Tor zum anderen (gleiche Achse), 7 breit, mit Treppe bei Hoehenunterschied. */
    void tunnel(Deque<Runnable> jobs, BlockPos from, BlockPos to, Direction d) {
        int n = Math.abs(to.getX() - from.getX()) + Math.abs(to.getZ() - from.getZ());
        for (int i = 1; i < n; i += 8) {
            int a = i, b = Math.min(n - 1, i + 7);
            jobs.add(() -> { for (int k = a; k <= b; k++) tunnelSlice(from, to, d, k, n); });
        }
    }

    /** Hoehe des Gangbodens an Schritt k. */
    static int stepY(BlockPos from, BlockPos to, int k, int n) {
        int dy = to.getY() - from.getY();
        if (dy == 0) return from.getY();
        int run = Math.abs(dy), lead = Math.max(2, (n - run) / 2);
        int s = Math.max(0, Math.min(run, k - lead));
        return from.getY() + Integer.signum(dy) * s;
    }

    private void tunnelSlice(BlockPos from, BlockPos to, Direction d, int k, int n) {
        int y = stepY(from, to, k, n), py = stepY(from, to, k - 1, n), ny = stepY(from, to, Math.min(n, k + 1), n);
        Direction side = d.getClockWise();
        for (int w = -4; w <= 4; w++) {
            int x = from.getX() + d.getStepX() * k + side.getStepX() * w, z = from.getZ() + d.getStepZ() * k + side.getStepZ() * w;
            boolean wall = Math.abs(w) == 4;
            if (wall) { for (int h = -1; h <= 8; h++) p.set(x, y + h, z, h == 3 && k % 6 == 0 ? th.light : p.wall()); continue; }
            p.set(x, y - 1, z, p.wall());
            p.set(x, y, z, p.floor());
            for (int h = 1; h <= 7; h++) p.set(x, y + h, z, Blocks.AIR);
            p.set(x, y + 8, z, th.wall);
            if (y != py || y != ny) p.set(x, y + 9, z, th.wall);
            // Treppenstufen: aufwaerts in Laufrichtung oder dagegen
            if (y > py) p.set(x, y, z, stairs().defaultBlockState().setValue(StairBlock.FACING, d));
            else if (ny < y) p.set(x, y, z, stairs().defaultBlockState().setValue(StairBlock.FACING, d.getOpposite()));
        }
        if (k % 6 == 0) p.set(from.getX() + d.getStepX() * k, y + 6, from.getZ() + d.getStepZ() * k, Paint.light(11));
        if (k % 8 == 4) for (int w : new int[]{-3, 3}) {
            int x = from.getX() + d.getStepX() * k + side.getStepX() * w, z = from.getZ() + d.getStepZ() * k + side.getStepZ() * w;
            for (int h = 1; h <= 7; h++) p.set(x, y + h, z, th.wallAlt);
        }
    }

    /** Alle Bloecke eines Tors: Querschnitt am Gang direkt hinter dem Portal einer Halle. */
    static Set<BlockPos> door(BlockPos port, Direction d, int off) {
        Set<BlockPos> out = new HashSet<>();
        Direction side = d.getClockWise();
        for (int w = -3; w <= 3; w++) for (int h = 1; h <= 7; h++) out.add(port.relative(d, off).relative(side, w).above(h));
        return out;
    }

    // ── Ausstattung ─────────────────────────────────────────────────────

    private boolean clear(Area a, int x, int z, int rad) {
        // Achsen und Mitte freihalten
        if (Math.abs(x - a.cx) < 4 + rad || Math.abs(z - a.cz) < 4 + rad) return false;
        return a.in(x + rad, z) && a.in(x - rad, z) && a.in(x, z + rad) && a.in(x, z - rad);
    }

    /** Verteilt Aufbauten: Saeulen, Reichs-Requisiten, Deckungen. */
    void dress(Deque<Runnable> jobs, Area a, int amount) {
        for (int x = pillarStart(a); x <= a.cx + a.rx - 6; x += pillarStep(a)) { int xx = x; jobs.add(() -> pillars(a, xx)); }
        for (int i = 0; i < amount; i += 4) {
            int n = Math.min(4, amount - i);
            jobs.add(() -> {
                for (int k = 0; k < n; k++) {
                    BlockPos b = a.random(r, 0.9);
                    if (clear(a, b.getX(), b.getZ(), 3)) prop(a, b.getX(), b.getZ());
                }
            });
        }
        jobs.add(() -> hanging(a));
        // Vier grosse Schaustuecke, in jedem Viertel eins
        if (Math.min(a.rx, a.rz) >= 16) for (int q = 0; q < 4; q++) {
            int sx = q < 2 ? 1 : -1, sz = q % 2 == 0 ? 1 : -1;
            jobs.add(() -> {
                int x = a.cx + sx * (int) (a.rx * 0.5), z = a.cz + sz * (int) (a.rz * 0.5);
                for (int t = 0; t < 8 && !clear(a, x, z, 5); t++) { x -= sx; z -= sz; if (Math.abs(x - a.cx) < 10 || Math.abs(z - a.cz) < 10) break; }
                if (clear(a, x, z, 5)) showpiece(a, x, z);
            });
        }
    }

    /** Grosses Schaustueck des Reichs (Grundflaeche etwa 9 x 9). */
    private void showpiece(Area a, int x, int z) {
        int y = a.y, top = Math.min(a.ceil(x, z) - 2, y + 18);
        switch (th) {
            case WERFT -> showWerft(x, y, z, top);
            case PILZ -> showPilz(x, y, z, top);
            case DORN -> showDorn(x, y, z, top);
            case KETTE -> showKette(x, y, z, top);
            case DUENE, SPIEGEL, MASKE, WAL -> SceneNeuB.show(this, x, y, z, top);
            case WRACK -> { // Reaktorsaeule mit Ringen
                for (int h = y + 1; h <= top; h++) {
                    p.set(x, h, z, h % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.STAINED_GLASS.pick(DyeColor.CYAN));
                    for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], h, z + q[1], Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE));
                    if ((h - y) % 5 == 2) p.ring(x, h, z, 2.2, 3.4, () -> Blocks.IRON_BLOCK);
                }
                p.disc(x, y, z, 4, () -> r.nextInt(3) == 0 ? th.accent : Blocks.IRON_BLOCK);
            }
            case TIDE -> { // Brunnen mit Wassersaeule und Korallen
                p.ring(x, y + 1, z, 2.6, 3.7, () -> th.wallAlt);
                p.disc(x, y + 1, z, 2.6, () -> Blocks.WATER);
                for (int h = y + 1; h <= top; h++) { for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], h, z + q[1], Blocks.STAINED_GLASS.pick(DyeColor.BLUE)); p.set(x, h, z, Blocks.WATER); }
                p.disc(x, top + 1, z, 2, () -> Blocks.SEA_LANTERN);
                for (int k = 0; k < 26; k++) { double t = r.nextDouble() * 6.28, d = 4 + r.nextDouble() * 1.5; p.set(x + (int) Math.round(Math.cos(t) * d), y + 1 + r.nextInt(3), z + (int) Math.round(Math.sin(t) * d), th.accent); }
            }
            case COG -> { // Getriebe: drei verzahnte Raeder auf einem Sockel
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int h = 1; h <= 2; h++) p.set(x + dx, y + h, z + dz, Blocks.CUT_COPPER.waxed().weathered());
                for (int h = 3; h <= 12 && y + h < top; h++) p.set(x, y + h, z, Blocks.COPPER_BLOCK.waxed().oxidized());
                gear(x, y + 8, z, 5, true);
                gear(x, y + 8, z, 4, false);
                p.set(x, y + 13, z, th.light);
            }
            case BLOOD -> { // Hochaltar mit Glasturm
                for (int k = 0; k < 3; k++) { int kk = k; p.disc(x, y + 1 + k, z, 4.4 - k * 1.3, () -> kk == 2 ? Blocks.CHISELED_NETHER_BRICKS : th.wall); }
                for (int h = y + 4; h <= top; h++) for (int[] q : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) p.set(x + q[0], h, z + q[1], (h - y) % 4 == 0 ? Blocks.SHROOMLIGHT : Blocks.STAINED_GLASS.pick(DyeColor.RED));
                p.set(x, y + 4, z, Blocks.REDSTONE_BLOCK);
                for (int[] q : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) p.set(x + q[0], y + 2, z + q[1], Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, 4));
            }
            case TOMB -> { // Brustkorb eines Titanen
                for (int k = -4; k <= 4; k += 2) for (int i = 0; i <= 26; i++) {
                    double t = Math.PI * i / 26;
                    p.set(x + (int) Math.round(Math.cos(t) * 5), y + (int) Math.round(Math.sin(t) * Math.min(11, top - y - 1)), z + k, Blocks.BONE_BLOCK);
                }
                for (int k = -5; k <= 5; k++) p.set(x, Math.min(y + 11, top - 1), z + k, Blocks.BONE_BLOCK);
                p.set(x, y + 1, z, Blocks.GOLD_BLOCK);
                p.set(x, y + 2, z, th.light);
            }
            default -> {
                p.disc(x, y + 1, z, 3.4, () -> th.wallAlt);
                p.disc(x, y + 2, z, 2.2, () -> th.wallAlt);
                p.statue(x, y + 2, z, x < a.cx ? 1 : -1, 0);
                for (int[] q : new int[][]{{4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) { p.pillar(x + q[0], y + 1, y + 4, z + q[1], () -> th.wall); p.set(x + q[0], y + 5, z + q[1], th.light); }
            }
        }
    }

    private static int pillarStep(Area a) { return a.form == Form.SCHIFF ? 10 : a.form == Form.HOEHLE ? 13 : 12; }
    private static int pillarStart(Area a) { return a.cx - a.rx + 6; }

    private void pillars(Area a, int x) {
        int step = pillarStep(a);
        for (int z = a.cz - a.rz + 6; z <= a.cz + a.rz - 6; z += step) {
            if (!clear(a, x, z, 2) || r.nextFloat() < 0.25f) continue;
            int top = a.ceil(x, z);
            if (a.form == Form.HOEHLE) {
                // Tropfstein: unten und oben dick
                for (int y = a.y + 1; y < top; y++) {
                    double f = Math.abs((y - a.y) / (double) (top - a.y) * 2 - 1);
                    if (f > 0.75) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], y, z + q[1], p.wall());
                    p.set(x, y, z, p.wall());
                }
                continue;
            }
            for (int y = a.y + 1; y < top; y++) {
                p.set(x, y, z, (y - a.y) % 6 == 4 ? th.light : th.wallAlt);
                if (y <= a.y + 2 || y >= top - 2) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], y, z + q[1], p.wall());
            }
        }
    }

    private void hanging(Area a) {
        for (int i = 0; i < (a.rx * a.rz) / 180; i++) {
            BlockPos b = a.random(r, 0.85);
            int top = a.ceil(b.getX(), b.getZ());
            int len = 2 + r.nextInt(Math.max(1, Math.min(7, (top - a.y) / 2)));
            for (int k = 1; k <= len; k++) p.set(b.getX(), top - k, b.getZ(), th == Theme.TOMB || th == Theme.GOBLIN ? th.wallAlt : Blocks.IRON_CHAIN);
            p.set(b.getX(), top - len - 1, b.getZ(), th.light);
        }
    }

    private void prop(Area a, int x, int z) {
        int y = a.y;
        switch (th) {
            case WERFT -> propWerft(a, x, z);
            case PILZ -> propPilz(a, x, z);
            case DORN -> propDorn(a, x, z);
            case KETTE -> propKette(a, x, z);
            case DUENE, SPIEGEL, MASKE, WAL -> SceneNeuB.prop(this, a, x, z);
            case WRACK -> {
                switch (r.nextInt(5)) {
                    case 0 -> { // Kaelteschlafkapsel
                        for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int h = 1; h <= 3; h++) p.set(x + q[0], y + h, z + q[1], Blocks.STAINED_GLASS.pick(r.nextInt(4) == 0 ? DyeColor.RED : DyeColor.CYAN));
                        p.set(x, y + 1, z, Blocks.SEA_LANTERN);
                        p.set(x, y + 4, z, Blocks.IRON_BLOCK);
                    }
                    case 1 -> { for (int dx = -1; dx <= 1; dx++) { p.set(x + dx, y + 1, z, Blocks.IRON_BLOCK); p.set(x + dx, y + 2, z, dx == 0 ? Blocks.SEA_LANTERN : Blocks.STAINED_GLASS.pick(DyeColor.LIME)); } }
                    case 2 -> { for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 1; dz++) for (int h = 1; h <= 1 + r.nextInt(3); h++) p.set(x + dx, y + h, z + dz, Blocks.BARREL); }
                    case 3 -> { // gebrochener Traeger
                        int len = 5 + r.nextInt(5);
                        for (int k = 0; k < len; k++) if (a.in(x + k, z)) p.set(x + k, y + 1 + k / 2, z, Blocks.IRON_BLOCK);
                    }
                    default -> { for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (a.in(x + dx, z + dz)) p.set(x + dx, y, z + dz, (dx + dz & 1) == 0 ? th.accent : Blocks.CONCRETE.pick(DyeColor.BLACK)); }
                }
            }
            case TIDE -> {
                switch (r.nextInt(4)) {
                    case 0 -> { // Wassersaeule
                        int top = Math.min(a.ceil(x, z) - 2, y + 12);
                        for (int h = y + 1; h <= top; h++) { for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], h, z + q[1], Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)); p.set(x, h, z, Blocks.WATER); }
                        p.set(x, top + 1, z, th.light);
                    }
                    case 1 -> { for (int k = 0; k < 14; k++) { int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2; p.set(x + dx, y + 1 + r.nextInt(2), z + dz, th.accent); } }
                    case 2 -> p.statue(x, y, z, r.nextBoolean() ? 1 : -1, 0);
                    default -> { for (int h = 1; h <= 3 + r.nextInt(4); h++) p.set(x, y + h, z, th.wallAlt); p.set(x + 1, y + 1, z, th.wallAlt); }
                }
            }
            case COG -> {
                switch (r.nextInt(4)) {
                    case 0 -> gear(x, y + 6, z, 4, r.nextBoolean());
                    case 1 -> { for (int h = 1; h <= 4; h++) p.set(x, y + h, z, h % 2 == 0 ? Blocks.COPPER_GRATE.waxed().unaffected() : Blocks.COPPER_BLOCK.waxed().exposed()); p.set(x, y + 5, z, th.light); }
                    case 2 -> { for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 1; h <= 3; h++) p.set(x + dx, y + h, z + dz, dx == 0 && dz == 0 ? th.light : Blocks.CUT_COPPER.waxed().weathered()); }
                    default -> { for (int k = -3; k <= 3; k++) if (a.in(x + k, z)) p.set(x + k, y + 1, z, Blocks.COPPER_BLOCK.waxed().oxidized()); }
                }
            }
            case BLOOD -> {
                switch (r.nextInt(4)) {
                    case 0 -> { for (int row = 0; row < 3; row++) for (int dx = -2; dx <= 2; dx++) if (a.in(x + dx, z + row * 2)) p.set(x + dx, y + 1, z + row * 2, stairs().defaultBlockState()); }
                    case 1 -> { for (int dx = -1; dx <= 1; dx++) p.set(x + dx, y + 1, z, Blocks.CHISELED_NETHER_BRICKS); p.set(x, y + 2, z, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, 4)); }
                    case 2 -> { int top = a.ceil(x, z); for (int k = 1; k <= 7; k++) p.set(x, top - k, z, Blocks.WOOL.pick(DyeColor.RED)); }
                    default -> p.statue(x, y, z, 0, r.nextBoolean() ? 1 : -1);
                }
            }
            case TOMB -> {
                switch (r.nextInt(4)) {
                    case 0 -> { // Rippenbogen eines Titanen
                        int rad = 5;
                        for (int k = 0; k <= 24; k++) {
                            double t = Math.PI * k / 24;
                            p.set(x + (int) Math.round(Math.cos(t) * rad), y + (int) Math.round(Math.sin(t) * rad * 1.5), z, Blocks.BONE_BLOCK);
                        }
                    }
                    case 1 -> { int h = 5 + r.nextInt(5); for (int k = 1; k <= h; k++) p.set(x, y + k, z, k == h ? th.light : k % 3 == 0 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE); }
                    case 2 -> { for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) p.set(x + dx, y + 1, z + dz, Math.abs(dz) == 2 || dx != 0 ? Blocks.CUT_SANDSTONE : Blocks.GOLD_BLOCK); }
                    default -> { for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) { int hh = 3 - (int) Math.round(Math.sqrt(dx * dx + dz * dz)); for (int h = 1; h <= hh; h++) if (a.in(x + dx, z + dz)) p.set(x + dx, y + h, z + dz, Blocks.SANDSTONE); } }
                }
            }
            default -> {
                switch (r.nextInt(4)) {
                    case 0 -> p.statue(x, y, z, r.nextBoolean() ? 1 : -1, 0);
                    case 1 -> { for (int h = 1; h <= 2 + r.nextInt(3); h++) p.set(x, y + h, z, th.wallAlt); }
                    case 2 -> { for (int k = 0; k < 8; k++) { int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2; p.set(x + dx, y + (th.accent == Blocks.COBWEB ? 3 : 1), z + dz, th.accent); } }
                    default -> { for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(x + dx, y + 1, z + dz, p.wall()); p.set(x, y + 2, z, th.light); }
                }
            }
        }
    }

    // ── Himmelswerft, Pilzgruft, Dornenglashaus, Kettengefaengnis ───────

    private static BlockState leaf(Block b) { return b.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true); }

    /** Gitter, mit den Nachbarn verbunden (laengs X oder Z). */
    private static BlockState bars(boolean alongX) {
        BlockState s = Blocks.IRON_BARS.defaultBlockState();
        return alongX ? s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true) : s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
    }

    /** Luftschiff auf der Helling: Rumpf auf Stuetzen, darueber die Huelle. */
    private void showWerft(int x, int y, int z, int top) {
        for (int dx = -4; dx <= 4; dx++) {
            int w = Math.abs(dx) == 4 ? 0 : Math.abs(dx) == 3 ? 1 : 2;
            for (int dz = -w; dz <= w; dz++) {
                p.set(x + dx, y + 4, z + dz, Blocks.DARK_OAK_PLANKS);
                if (Math.abs(dz) == w) { p.set(x + dx, y + 5, z + dz, Blocks.SPRUCE_PLANKS); p.set(x + dx, y + 6, z + dz, Math.abs(dx) % 2 == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_FENCE); }
            }
            if (Math.abs(dx) <= 3) p.set(x + dx, y + 3, z, Blocks.STRIPPED_SPRUCE_LOG);
        }
        p.set(x, y + 5, z, th.light);
        for (int[] q : new int[][]{{3, 1}, {-3, 1}, {3, -1}, {-3, -1}}) for (int h = 1; h <= 3; h++) p.set(x + q[0], y + h, z + q[1], Blocks.SPRUCE_LOG);
        // Huelle
        int my = Math.min(y + 12, top - 2);
        if (my < y + 10) return;
        for (int dx = -4; dx <= 4; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            double d = dx * dx / 18.0 + dy * dy / 5.0 + dz * dz / 5.0;
            if (d <= 1) p.set(x + dx, my + dy, z + dz, Math.floorMod(dx, 3) == 0 ? Blocks.WOOL.pick(DyeColor.LIGHT_BLUE) : Blocks.WOOL.pick(DyeColor.WHITE));
        }
        for (int[] q : new int[][]{{3, 1}, {-3, 1}, {3, -1}, {-3, -1}}) for (int h = y + 7; h < my; h++) if (p.l.getBlockState(new BlockPos(x + q[0], h, z + q[1])).isAir()) p.set(x + q[0], h, z + q[1], Blocks.IRON_CHAIN);
        p.set(x, my - 3, z, th.light);
    }

    private void propWerft(Area a, int x, int z) {
        int y = a.y;
        switch (r.nextInt(6)) {
            case 0 -> { // Mast mit Segel
                int h = Math.min(8, a.ceil(x, z) - y - 3);
                for (int k = 1; k <= h; k++) p.set(x, y + k, z, Blocks.STRIPPED_SPRUCE_LOG);
                for (int dx = -2; dx <= 2; dx++) for (int k = 3; k < h; k++) if (a.in(x + dx, z + 1)) p.set(x + dx, y + k, z + 1, k == h - 1 ? Blocks.DARK_OAK_PLANKS : Blocks.WOOL.pick(DyeColor.WHITE));
                p.set(x, y + h + 1, z, th.light);
            }
            case 1 -> { // Anker
                for (int k = 1; k <= 5; k++) p.set(x, y + k, z, Blocks.IRON_BLOCK);
                for (int dx = -2; dx <= 2; dx++) p.set(x + dx, y + (Math.abs(dx) == 2 ? 2 : 1), z, Blocks.IRON_BLOCK);
                for (int dx = -1; dx <= 1; dx++) p.set(x + dx, y + 4, z, Blocks.STRIPPED_DARK_OAK_LOG);
                for (int k = y + 6; k < a.ceil(x, z); k++) p.set(x, k, z, Blocks.IRON_CHAIN);
            }
            case 2 -> { // Kanone
                int s = r.nextBoolean() ? 1 : -1;
                for (int k = -1; k <= 2; k++) p.set(x + s * k, y + 2, z, k == 2 ? Blocks.POLISHED_BLACKSTONE : Blocks.COAL_BLOCK);
                for (int k = -1; k <= 1; k += 2) { p.set(x + k, y + 1, z, Blocks.DARK_OAK_PLANKS); p.set(x + k, y + 1, z + 1, Blocks.STRIPPED_DARK_OAK_LOG); p.set(x + k, y + 1, z - 1, Blocks.STRIPPED_DARK_OAK_LOG); }
            }
            case 3 -> { for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 1; dz++) { int n = 1 + r.nextInt(3); for (int h = 1; h <= n; h++) p.set(x + dx, y + h, z + dz, r.nextInt(3) == 0 ? Blocks.HAY_BLOCK : Blocks.BARREL); } }
            case 4 -> { // Seilrolle
                p.ring(x, y + 1, z, 0.8, 1.6, () -> Blocks.HAY_BLOCK);
                p.set(x, y + 1, z, Blocks.STRIPPED_SPRUCE_LOG);
                p.set(x, y + 2, z, th.light);
            }
            default -> { // Propeller auf dem Pruefstand
                for (int k = 1; k <= 3; k++) p.set(x, y + k, z, Blocks.CUT_COPPER.waxed().unaffected());
                for (int k = -3; k <= 3; k++) if (k != 0 && a.in(x + k, z)) { p.set(x + k, y + 4, z, Blocks.DARK_OAK_PLANKS); if (k >= 2) p.set(x, y + 4 + k, z, Blocks.DARK_OAK_PLANKS); }
                p.set(x, y + 5, z, Blocks.DARK_OAK_PLANKS);
                p.set(x, y + 4, z, Blocks.IRON_BLOCK);
            }
        }
    }

    /** Riesenpilz mit leuchtender Unterseite. */
    private void showPilz(int x, int y, int z, int top) {
        int cap = Math.min(y + 9, top - 4);
        for (int h = y + 1; h < cap; h++) p.disc(x, h, z, h <= y + 2 ? 2.2 : 1.5, () -> Blocks.MUSHROOM_STEM);
        for (int k = 0; k <= 3; k++) {
            double rad = 4.6 * Math.sqrt(1 - k * k / 13.0);
            p.disc(x, cap + k, z, rad, () -> r.nextInt(7) == 0 ? Blocks.MUSHROOM_STEM : Blocks.RED_MUSHROOM_BLOCK);
        }
        p.ring(x, cap - 1, z, 3.7, 4.6, () -> Blocks.RED_MUSHROOM_BLOCK);
        p.ring(x, cap - 1, z, 1.6, 3.0, () -> r.nextInt(3) == 0 ? Blocks.SHROOMLIGHT : Blocks.MUSHROOM_STEM);
        for (int k = 0; k < 7; k++) {
            double t = r.nextDouble() * 6.28;
            int px = x + (int) Math.round(Math.cos(t) * 4), pz = z + (int) Math.round(Math.sin(t) * 4);
            p.set(px, y, pz, Blocks.MYCELIUM);
            p.set(px, y + 1, pz, r.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM);
        }
    }

    private void propPilz(Area a, int x, int z) {
        int y = a.y;
        switch (r.nextInt(6)) {
            case 0, 1 -> { // Pilz
                boolean red = r.nextBoolean();
                int h = 2 + r.nextInt(4);
                for (int k = 1; k <= h; k++) p.set(x, y + k, z, Blocks.MUSHROOM_STEM);
                Block c = red ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
                p.disc(x, y + h + 1, z, red ? 1.5 : 2.5, () -> c);
                if (red) { p.ring(x, y + h, z, 1.5, 2.3, () -> c); p.set(x, y + h + 2, z, c); }
                p.set(x, y + h, z, Blocks.SHROOMLIGHT);
            }
            case 2 -> { // umgestuerzter Stamm mit Kappe
                int len = 4 + r.nextInt(3);
                for (int k = 0; k < len; k++) if (a.in(x + k, z)) p.set(x + k, y + 1, z, Blocks.MUSHROOM_STEM);
                for (int dy = 1; dy <= 3; dy++) for (int dz = -1; dz <= 1; dz++) if (a.in(x - 1, z + dz)) p.set(x - 1, y + dy, z + dz, Blocks.BROWN_MUSHROOM_BLOCK);
            }
            case 3 -> { // Myzelhuegel
                p.disc(x, y + 1, z, 2.4, () -> r.nextInt(4) == 0 ? Blocks.PODZOL : Blocks.MYCELIUM);
                p.disc(x, y + 2, z, 1.2, () -> Blocks.MYCELIUM);
                p.set(x, y + 3, z, r.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM);
            }
            case 4 -> { // Faeden von der Decke
                int top = a.ceil(x, z);
                for (int k = 0; k < 5; k++) { int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2, len = 2 + r.nextInt(5); for (int h = 1; h <= len; h++) p.set(x + dx, top - h, z + dz, h == len ? Blocks.SHROOMLIGHT : Blocks.MUSHROOM_STEM); }
            }
            default -> { // Hexenring
                for (int k = 0; k < 10; k++) {
                    int px = x + (int) Math.round(Math.cos(k * 0.628) * 2.6), pz = z + (int) Math.round(Math.sin(k * 0.628) * 2.6);
                    if (!a.in(px, pz)) continue;
                    p.set(px, y, pz, Blocks.MYCELIUM);
                    p.set(px, y + 1, pz, k % 2 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM);
                }
                p.set(x, y, z, Blocks.SHROOMLIGHT);
            }
        }
    }

    /** Glaspavillon mit einem Rosenbaum darin, vier offene Boegen. */
    private void showDorn(int x, int y, int z, int top) {
        int h = Math.min(7, top - y - 5);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != 4) continue;
            boolean post = Math.abs(dx) == Math.abs(dz) || Math.abs(dx) == 2 || Math.abs(dz) == 2;
            boolean arch = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
            for (int k = 1; k <= h; k++) {
                if (arch && k <= 3) continue;
                p.set(x + dx, y + k, z + dz, post || k == 4 || k == h ? Blocks.CUT_COPPER.waxed().oxidized() : Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE));
            }
        }
        for (int k = 1; k <= 4; k++) for (int dx = -4 + k; dx <= 4 - k; dx++) for (int dz = -4 + k; dz <= 4 - k; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != 4 - k) continue;
            p.set(x + dx, y + h + k, z + dz, Math.abs(dx) == Math.abs(dz) || k == 4 ? Blocks.CUT_COPPER.waxed().oxidized() : Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE));
        }
        p.disc(x, y, z, 2.4, () -> Blocks.MOSS_BLOCK);
        for (int k = 1; k <= 4; k++) p.set(x, y + k, z, Blocks.DARK_OAK_LOG);
        for (int dx = -2; dx <= 2; dx++) for (int dy = 3; dy <= 6; dy++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz + (dy - 4) * (dy - 4) > 5 || dx == 0 && dz == 0 && dy <= 4) continue;
            if (r.nextInt(6) == 0) p.set(x + dx, y + dy, z + dz, Blocks.WOOL.pick(DyeColor.RED));
            else p.set(x + dx, y + dy, z + dz, leaf(Blocks.FLOWERING_AZALEA_LEAVES));
        }
        p.set(x, y + 4, z, th.light);
    }

    private void propDorn(Area a, int x, int z) {
        int y = a.y;
        switch (r.nextInt(6)) {
            case 0 -> { // Heckenstueck
                boolean along = r.nextBoolean();
                for (int k = -2; k <= 2; k++) { int px = x + (along ? k : 0), pz = z + (along ? 0 : k); if (a.in(px, pz)) for (int h = 1; h <= 3; h++) p.set(px, y + h, pz, leaf(r.nextInt(4) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES)); }
            }
            case 1 -> { // Rosensaeule
                for (int h = 1; h <= 4; h++) p.set(x, y + h, z, Blocks.DARK_OAK_LOG);
                for (int k = 0; k < 9; k++) { int dx = r.nextInt(3) - 1, dz = r.nextInt(3) - 1; if (dx != 0 || dz != 0) p.set(x + dx, y + 2 + r.nextInt(4), z + dz, r.nextInt(3) == 0 ? Blocks.WOOL.pick(DyeColor.RED).defaultBlockState() : leaf(Blocks.AZALEA_LEAVES)); }
                p.set(x, y + 5, z, th.light);
            }
            case 2 -> { // Vitrine
                for (int h = 1; h <= 3; h++) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(x + q[0], y + h, z + q[1], Blocks.STAINED_GLASS.pick(DyeColor.LIME));
                p.set(x, y + 1, z, Blocks.MOSS_BLOCK);
                p.set(x, y + 2, z, Blocks.FLOWERING_AZALEA);
                p.set(x, y + 4, z, Blocks.CUT_COPPER.waxed().oxidized());
            }
            case 3 -> { // Dornenbogen
                for (int k = 0; k <= 16; k++) {
                    double t = Math.PI * k / 16;
                    int px = x + (int) Math.round(Math.cos(t) * 4), py = y + (int) Math.round(Math.sin(t) * 6);
                    if (py > y && a.in(px, z)) p.set(px, py, z, k % 4 == 2 ? leaf(Blocks.FLOWERING_AZALEA_LEAVES) : Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                }
            }
            case 4 -> { // Pflanztisch
                for (int dx = -2; dx <= 2; dx++) if (a.in(x + dx, z)) { p.set(x + dx, y + 1, z, Blocks.CUT_COPPER.waxed().oxidized()); p.set(x + dx, y + 2, z, dx % 2 == 0 ? Blocks.MOSS_BLOCK : Blocks.MOSS_CARPET); }
            }
            default -> { // Beet
                p.disc(x, y, z, 2.6, () -> r.nextInt(4) == 0 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK);
                for (int k = 0; k < 6; k++) { int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2; if (!a.in(x + dx, z + dz)) continue; p.set(x + dx, y, z + dz, Blocks.MOSS_BLOCK); p.set(x + dx, y + 1, z + dz, r.nextBoolean() ? Blocks.POPPY : Blocks.FLOWERING_AZALEA); }
            }
        }
    }

    /** Richtplatz: Podest, zwei Pfosten, ein grosses Fallbeil und Kaefige an Ketten. */
    private void showKette(int x, int y, int z, int top) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -2; dz <= 2; dz++) p.set(x + dx, y + 1, z + dz, Math.abs(dx) == 3 || Math.abs(dz) == 2 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE);
        for (int s = -1; s <= 1; s++) p.set(x + s, y + 1, z + 3, Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        int h = Math.min(10, top - y - 1);
        for (int k = 2; k <= h; k++) for (int s = -2; s <= 2; s += 4) p.set(x + s, y + k, z, Blocks.DARK_OAK_LOG);
        for (int s = -2; s <= 2; s++) p.set(x + s, y + h, z, Blocks.DARK_OAK_PLANKS);
        for (int s = -1; s <= 1; s++) { p.set(x + s, y + h - 2, z, Blocks.IRON_BLOCK); if (s >= 0) p.set(x + s, y + h - 3, z, Blocks.IRON_BLOCK); }
        p.set(x, y + h - 1, z, Blocks.IRON_CHAIN);
        p.set(x, y + 2, z, Blocks.CHISELED_DEEPSLATE);
        for (int[] q : new int[][]{{4, 3}, {-4, 3}, {4, -3}, {-4, -3}}) {
            int c = y + 6;
            for (int k = c + 1; k <= top; k++) p.set(x + q[0], k, z + q[1], Blocks.IRON_CHAIN);
            p.set(x + q[0], c, z + q[1], Blocks.POLISHED_DEEPSLATE);
            p.set(x + q[0], c - 1, z + q[1], Blocks.COPPER_GRATE.waxed().oxidized());
            p.set(x + q[0], c - 2, z + q[1], th.light);
        }
    }

    private void propKette(Area a, int x, int z) {
        int y = a.y;
        switch (r.nextInt(6)) {
            case 0 -> { // Zelle mit offener Tuer
                for (int k = -2; k <= 2; k++) for (int h = 1; h <= 3; h++) {
                    if (a.in(x + k, z - 2)) p.set(x + k, y + h, z - 2, p.wall());
                    if (k == -1 && a.in(x + k, z + 2)) p.set(x + k, y + h, z + 2, bars(true));
                    if (Math.abs(k) < 2) for (int s = -2; s <= 2; s += 4) if (a.in(x + s, z + k)) p.set(x + s, y + h, z + k, bars(false));
                }
                for (int s = -2; s <= 2; s += 4) for (int h = 1; h <= 4; h++) { p.set(x + s, y + h, z + 2, Blocks.POLISHED_DEEPSLATE); p.set(x + s, y + h, z - 2, Blocks.POLISHED_DEEPSLATE); }
                p.set(x, y + 1, z - 1, Blocks.HAY_BLOCK);
            }
            case 1 -> { // Pranger
                for (int s = -1; s <= 1; s += 2) for (int h = 1; h <= 3; h++) p.set(x + s, y + h, z, Blocks.DARK_OAK_LOG);
                p.set(x, y + 3, z, Blocks.DARK_OAK_PLANKS);
            }
            case 2 -> { // Kugel an der Kette
                int top = a.ceil(x, z), low = y + 5;
                for (int k = low + 2; k < top; k++) p.set(x, k, z, Blocks.IRON_CHAIN);
                p.sphere(x, low, z, 1.4, () -> Blocks.POLISHED_BLACKSTONE);
            }
            case 3 -> { // Wachturm mit Suchlicht
                for (int h = 1; h <= 6; h++) for (int[] q : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) p.set(x + q[0], y + h, z + q[1], Blocks.POLISHED_DEEPSLATE);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(x + dx, y + 7, z + dz, Blocks.DEEPSLATE_TILES);
                p.set(x, y + 8, z, Blocks.OCHRE_FROGLIGHT);
                p.set(x, y + 9, z, Blocks.IRON_BLOCK);
            }
            case 4 -> { // Pritschen
                for (int dx = -1; dx <= 1; dx++) for (int h = 1; h <= 3; h += 2) { p.set(x + dx, y + h, z, Blocks.DEEPSLATE_TILES); if (dx != 0) p.set(x + dx, y + h + 1, z, Blocks.POLISHED_DEEPSLATE); }
            }
            default -> { for (int k = -3; k <= 3; k++) if (a.in(x + k, z)) for (int h = 1; h <= 2; h++) p.set(x + k, y + h, z, bars(true)); }
        }
    }

    /** Stehendes Zahnrad. */
    private void gear(int x, int y, int z, int rad, boolean alongX) {
        for (int a = -rad - 1; a <= rad + 1; a++) for (int b = -rad - 1; b <= rad + 1; b++) {
            double d = Math.sqrt(a * a + b * b);
            boolean rim = d > rad - 1.2 && d <= rad + 0.2, spoke = d <= rad && (a == 0 || b == 0), tooth = d > rad && d < rad + 1.3 && Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(b, a)) / 45), 2) == 0;
            if (!rim && !spoke && !tooth || y + b < y - 5) continue;
            BlockState s = (rim || tooth ? Blocks.COPPER_BLOCK.waxed().exposed() : Blocks.CUT_COPPER.waxed().unaffected()).defaultBlockState();
            p.set(x + (alongX ? a : 0), y + b, z + (alongX ? 0 : a), s);
        }
    }
}
