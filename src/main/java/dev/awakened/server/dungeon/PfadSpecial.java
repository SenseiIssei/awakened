package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Gemeinsames fuer die Dungeons des Sternenpfads (nach der Arche): Abschnitte
 * entlang z, Tore, Hinweise je Abschnitt und ein Boss, der nach dem Verschwinden
 * neu erscheint. Die Unterklasse baut und spielt, hier liegt nur Handwerk.
 */
abstract class PfadSpecial extends Special implements Werkzeug.Touch {
    final int cx, y, z0;
    int step;
    long stepAt;
    UUID boss;
    private long gone = -1;
    private final Map<UUID, Integer> seen = new HashMap<>();

    PfadSpecial(Instance in) {
        super(in);
        Werkzeug.init();
        cx = o.getX() + 40;
        y = o.getY();
        z0 = o.getZ() + 10;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    /** Raum mit Boden, Waenden und Decke; Waende und Decke aus dem Lieferanten. */
    void room(int za, int zb, int w, int h, Supplier<Block> floor, Supplier<BlockState> wall, Supplier<BlockState> roof) {
        for (int z = za; z <= zb; z++)
            for (int dx = -w; dx <= w; dx++) {
                boolean side = Math.abs(dx) == w, end = z == za || z == zb;
                if (floor != null) p.set(cx + dx, y, z, floor.get());
                if (side) for (int k = 1; k < h; k++) p.set(cx + dx, y + k, z, wall.get());
                if (end) for (int k = 1; k < h; k++) if (Math.abs(dx) > 2 || k > 4) p.set(cx + dx, y + k, z, wall.get());
                if (roof != null) p.set(cx + dx, y + h, z, roof.get());
            }
    }

    /** Tor (5 breit, 4 hoch) zu oder offen. */
    void door(int z, boolean shut, Block look) {
        for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 4; k++) {
            if (shut) p.set(cx + dx, y + k, z, look);
            else p.live(new BlockPos(cx + dx, y + k, z), Blocks.AIR.defaultBlockState());
        }
    }

    void lights(int za, int zb, int h, int every) { for (int z = za + 1; z < zb; z += every) p.light(cx, y + h, z, 15); }

    // ── Ablauf ──────────────────────────────────────────────────────────

    void next(int s) { step = s; stepAt = Tasks.tick; }

    /** Hinweis fuer diesen Abschnitt, einmal je Spieler. */
    abstract String hint(int step);

    void hints(List<ServerPlayer> inside) {
        for (ServerPlayer q : inside) {
            int was = seen.getOrDefault(q.getUUID(), -1);
            if (was == step) continue;
            seen.put(q.getUUID(), step);
            String t = hint(step);
            if (t != null && !t.isEmpty()) Msg.sys(q, Msg.t(t, ChatFormatting.GRAY));
        }
    }

    /** Wartezeit am Start: Tor geht nach 15 s auf oder sobald alle drin sind. */
    boolean dockReady(List<ServerPlayer> inside, String title, ChatFormatting c, String sub, int zLine) {
        if (stepAt == 0) { stepAt = Tasks.tick; title(inside, title, c, sub); }
        long left = stepAt + 300 - Tasks.tick;
        boolean all = inside.stream().allMatch(q -> q.getZ() > zLine);
        if (left > 100 && all && players() == inside.size() && Tasks.tick - stepAt > 100) left = 0;
        if (age % 20 == 0 && left > 0) bar(inside, Msg.t("Das Tor öffnet sich in " + (left / 20 + 1) + " s", ChatFormatting.AQUA));
        return left <= 0;
    }

    Mob boss() { return boss != null && l.getEntity(boss) instanceof Mob m && m.isAlive() ? m : null; }

    /**
     * Bossstand: true = besiegt (einmal). Verschwindet der Boss ohne Sieg,
     * erscheint er nach 5 s neu ueber respawn.
     */
    boolean bossDown(Runnable respawn) {
        if (boss == null) return false;
        if (Dungeons.DEAD.remove(boss)) { boss = null; return true; }
        if (boss() == null) {
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; respawn.run(); }
            return false;
        }
        gone = -1;
        return false;
    }

    /** Steht dieser Spieler auf einem Block dieser Art (oder knapp darueber)? */
    boolean on(ServerPlayer q, Block b) {
        BlockPos at = q.blockPosition();
        return l.getBlockState(at.below()).is(b) || l.getBlockState(at).is(b) || l.getBlockState(at.below(2)).is(b) && !q.onGround();
    }

    static double flat(Vec3 a, Vec3 b) { double dx = a.x - b.x, dz = a.z - b.z; return Math.sqrt(dx * dx + dz * dz); }

    @Override boolean deadlyFall() { return false; }
    @Override float fallDamage() { return 3f; }
    @Override int span() { return 320; }
    @Override int minutes() { return 35; }
}
