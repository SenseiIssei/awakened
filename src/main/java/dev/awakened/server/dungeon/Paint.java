package dev.awakened.server.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/** Zeichenhilfe fuer die Sonder-Dungeons: Formen in der leeren Dungeon-Welt. */
final class Paint {
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    final ServerLevel l;
    final Theme th;
    final RandomSource r;

    Paint(ServerLevel l, Theme th, RandomSource r) {
        this.l = l;
        this.th = th;
        this.r = r;
    }

    /** Laub darf nicht zerfallen. */
    static BlockState keep(BlockState s) {
        return s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT) ? s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true) : s;
    }
    void set(int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), keep(s), FLAGS); }
    void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }
    void set(BlockPos p, Block b) { l.setBlock(p, keep(b.defaultBlockState()), FLAGS); }
    void set(BlockPos p, BlockState s) { l.setBlock(p, keep(s), FLAGS); }
    /** Sichtbar geaenderter Block waehrend des Spiels (mit Nachbar-Updates). */
    void live(BlockPos p, BlockState s) { l.setBlock(p, s, Block.UPDATE_CLIENTS); }

    Block floor() { return r.nextFloat() < 0.14f ? th.floorAlt : th.floor; }
    Block wall() { return r.nextFloat() < 0.24f ? th.wallAlt : th.wall; }
    static BlockState light(int level) { return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level); }
    void light(int x, int y, int z, int level) { if (l.getBlockState(new BlockPos(x, y, z)).isAir()) set(x, y, z, light(level)); }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, Supplier<Block> b) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, b.get());
    }

    /** Gefuellte Scheibe. */
    void disc(int cx, int y, int cz, double rad, Supplier<Block> b) {
        int n = (int) Math.ceil(rad);
        for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) if (dx * dx + dz * dz <= rad * rad) set(cx + dx, y, cz + dz, b.get());
    }

    /** Ring (Zylinderwand eine Schicht) zwischen den Radien. */
    void ring(int cx, int y, int cz, double in, double out, Supplier<Block> b) {
        int n = (int) Math.ceil(out);
        for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
            int d = dx * dx + dz * dz;
            if (d > in * in && d <= out * out) set(cx + dx, y, cz + dz, b.get());
        }
    }

    void sphere(int cx, int cy, int cz, double rad, Supplier<Block> b) {
        int n = (int) Math.ceil(rad);
        for (int dx = -n; dx <= n; dx++) for (int dy = -n; dy <= n; dy++) for (int dz = -n; dz <= n; dz++)
            if (dx * dx + dy * dy + dz * dz <= rad * rad) set(cx + dx, cy + dy, cz + dz, b.get());
    }

    void pillar(int x, int y0, int y1, int z, Supplier<Block> b) { for (int y = y0; y <= y1; y++) set(x, y, z, b.get()); }

    /** Schwebende Insel: flache Oberseite, nach unten spitz. */
    void island(int cx, int y, int cz, double rad, Supplier<Block> top, Supplier<Block> body) {
        int depth = (int) Math.max(2, rad * 0.9);
        for (int k = 0; k <= depth; k++) {
            double rr = rad * (1 - Math.pow(k / (double) (depth + 1), 1.4)) - (k > 0 ? r.nextDouble() * 0.6 : 0);
            disc(cx, y - k, cz, Math.max(0.6, rr), k == 0 ? top : body);
        }
    }

    /** Grosse Waechterstatue (5 breit, 11 hoch) auf Sockel; liefert die beiden Augen. */
    BlockPos[] statue(int x, int y, int z, int faceX, int faceZ) {
        Supplier<Block> stone = () -> r.nextFloat() < 0.2f ? th.wallAlt : th.wall;
        boolean alongZ = faceX != 0; // Schulterachse
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) set(x + a, y, z + b, th.floorAlt);
        for (int s = -2; s <= 2; s++) for (int yy = 1; yy <= 10; yy++) {
            int as = Math.abs(s);
            boolean leg = yy <= 4 && as == 1, body = yy >= 5 && yy <= 7 && as <= 1, arm = yy >= 4 && yy <= 7 && as == 2, head = yy >= 8 && yy <= 10 && as <= 1;
            if (!(leg || body || arm || head)) continue;
            set(x + (alongZ ? 0 : s), y + yy, z + (alongZ ? s : 0), stone.get());
            if (body || head && yy < 10) set(x + (alongZ ? -faceX : s), y + yy, z + (alongZ ? s : -faceZ), stone.get());
        }
        // Waffe
        int wx = x + (alongZ ? faceX : 2), wz = z + (alongZ ? 2 : faceZ);
        for (int yy = 1; yy <= 8; yy++) set(wx, y + yy, wz, yy == 8 ? th.light : th.accent == Blocks.COBWEB ? th.wallAlt : th.wallAlt);
        BlockPos e1 = new BlockPos(x + (alongZ ? 0 : -1), y + 9, z + (alongZ ? -1 : 0));
        BlockPos e2 = new BlockPos(x + (alongZ ? 0 : 1), y + 9, z + (alongZ ? 1 : 0));
        return new BlockPos[]{e1, e2};
    }
}
