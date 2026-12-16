package dev.awakened.server.dungeon;

import dev.awakened.server.core.Tasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Boden unter einer Sprungstrecke. Wer auf festen Boden faellt, wird
 * zurueckgesetzt. Immer wieder reissen aber Void-Felder auf (kurz vorher
 * schwarz); wer dort hineinfaellt, stirbt.
 */
final class VoidFloor {
    interface Inside { boolean test(int x, int z); }

    enum Fall { NONE, RESET, VOID }

    static final int CELL = 3;
    private static final int SOLID = 0, WARN = 1, OPEN = 2;

    private static final class Cell {
        final List<BlockPos> blocks = new ArrayList<>();
        int state;
        long until;
    }

    private final ServerLevel l;
    private final Theme th;
    private final RandomSource r;
    private final int y, tier, layers;
    private final int x0, z0, x1, z1;
    private final Map<Long, Cell> cells = new HashMap<>();
    private final List<Cell> all = new ArrayList<>();
    private boolean begun;

    /** Boden auf Hoehe y (und layers - 1 Schichten darunter); safe bleibt immer fest. */
    VoidFloor(ServerLevel l, Theme th, RandomSource r, int tier, int y, int layers, int x0, int z0, int x1, int z1, Inside area, Inside safe) {
        this.l = l;
        this.th = th;
        this.r = r;
        this.tier = tier;
        this.y = y;
        this.layers = layers;
        this.x0 = x0; this.z0 = z0; this.x1 = x1; this.z1 = z1;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!area.test(x, z) || safe.test(x, z)) continue;
            Cell c = cells.computeIfAbsent(key(x, z), k -> { Cell n = new Cell(); all.add(n); return n; });
            c.blocks.add(new BlockPos(x, y, z));
        }
    }

    private static long key(int x, int z) { return ((long) Math.floorDiv(x, CELL) << 32) ^ (Math.floorDiv(z, CELL) & 0xffffffffL); }

    /** Anteil offener Felder: F 35 %, SSS etwa 70 %. */
    private double share() { return Math.min(0.72, 0.35 + tier * 0.045); }

    private BlockState look(int state, BlockPos b) {
        return switch (state) {
            case OPEN -> Blocks.AIR.defaultBlockState();
            case WARN -> Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
            default -> (Math.floorMod(b.getX() * 7 + b.getZ() * 13, 23) == 0 ? th.light : Math.floorMod(b.getX() + b.getZ(), 5) == 0 ? th.floorAlt : th.floor).defaultBlockState();
        };
    }

    private void set(Cell c, int state) {
        c.state = state;
        for (BlockPos b : c.blocks) for (int k = 0; k < layers; k++) l.setBlock(b.below(k), look(state, b), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Alle paar Ticks einige Felder wechseln. */
    void tick() {
        if (all.isEmpty()) return;
        long now = Tasks.tick;
        if (!begun) {
            begun = true;
            for (Cell c : all) if (r.nextDouble() < share()) { set(c, OPEN); c.until = now + 40 + r.nextInt(120); }
            return;
        }
        if (now % 5 == 0) {
            int open = 0;
            for (Cell c : all) if (c.state != SOLID) open++;
            int want = (int) Math.round(all.size() * share());
            int budget = Math.max(2, all.size() / 24);
            for (int k = 0; k < budget * 3 && budget > 0; k++) {
                Cell c = all.get(r.nextInt(all.size()));
                if (now < c.until) continue;
                if (c.state == OPEN) { set(c, SOLID); c.until = now + 20 + r.nextInt(40); open--; budget--; }
                else if (c.state == SOLID && open < want) {
                    set(c, WARN);
                    c.until = now + 22;
                    open++;
                    budget--;
                }
            }
            for (Cell c : all) if (c.state == WARN && now >= c.until) {
                set(c, OPEN);
                c.until = now + Math.max(40, 110 - tier * 6) + r.nextInt(60);
                BlockPos b = c.blocks.get(0);
                if (r.nextInt(4) == 0) l.playSound(null, b, SoundEvents.SCULK_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 0.5f);
            }
            for (int k = 0; k < Math.min(10, all.size()); k++) {
                Cell c = all.get(r.nextInt(all.size()));
                if (c.state != OPEN) continue;
                BlockPos b = c.blocks.get(r.nextInt(c.blocks.size()));
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, b.getX() + 0.5, y + 0.4, b.getZ() + 0.5, 5, 0.8, 0.3, 0.8, 0.03);
                l.sendParticles(ParticleTypes.SQUID_INK, b.getX() + 0.5, y - 0.5, b.getZ() + 0.5, 2, 0.7, 0.2, 0.7, 0.01);
            }
        }
    }

    boolean over(double px, double pz) { return px >= x0 - 1 && px <= x1 + 2 && pz >= z0 - 1 && pz <= z1 + 2; }

    boolean isVoid(int x, int z) {
        Cell c = cells.get(key(x, z));
        // Randfelder: nur die eigenen Saeulen zaehlen, feste daneben nicht.
        return c != null && c.state == OPEN && c.blocks.contains(new BlockPos(x, y, z));
    }

    /**
     * Was passiert mit einem Fallenden? mustFall: nur werten, wenn er wirklich
     * gestuerzt ist (Boden ist sonst begehbar).
     */
    Fall check(ServerPlayer q, boolean mustFall) {
        if (q.isSpectator() || !over(q.getX(), q.getZ())) return Fall.NONE;
        if (q.getY() < y - layers - 1.5) return Fall.VOID;
        if (mustFall && q.fallDistance < 3) return Fall.NONE;
        double v = Math.max(0, -q.getKnownMovement().y);
        if (q.getY() > y + 1.6 + v * 2) return Fall.NONE;
        // Ueber einem offenen Feld geht es weiter hinunter.
        return isVoid(q.getBlockX(), q.getBlockZ()) ? Fall.NONE : Fall.RESET;
    }
}
