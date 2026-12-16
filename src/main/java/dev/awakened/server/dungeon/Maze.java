package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Labyrinth: dunkle Gaenge, verteilte Seelenkristalle und ein unverwundbarer
 * Jaeger. Sind alle Kristalle gefunden, wird er sterblich und stellt sich in
 * der Mitte. Wer einen Kristall nimmt, laehmt ihn kurz.
 */
final class Maze extends Special {
    private static final int CELL = 4; // 3 Gang + 1 Wand
    private final int n, x0, z0, y;
    private final boolean[][][] open; // [x][z][0=O,1=S]
    private final List<Gem> gems = new ArrayList<>();
    private final List<BlockPos> gemPos = new ArrayList<>();
    private int total, found;
    private Mob hunter;
    private UUID bossId;
    private long stunUntil, lastJump, gone = -1;
    private boolean started, fight, done;
    private final Map<UUID, Long> touched = new HashMap<>();

    Maze(Instance in) {
        super(in);
        int k = 13 + Math.min(10, tier());
        n = k % 2 == 0 ? k + 1 : k;
        x0 = o.getX() + 10;
        z0 = o.getZ() + 10;
        y = o.getY();
        open = new boolean[n][n][2];
        carve();
    }

    private boolean room(int x, int z) { int m = n / 2; return Math.abs(x - m) <= 1 && Math.abs(z - m) <= 1; }

    private void carve() {
        boolean[][] seen = new boolean[n][n];
        Deque<int[]> st = new ArrayDeque<>();
        st.push(new int[]{n / 2, n - 1});
        seen[n / 2][n - 1] = true;
        int[][] dir = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!st.isEmpty()) {
            int[] c = st.peek();
            List<int[]> opt = new ArrayList<>();
            for (int[] d : dir) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (x >= 0 && z >= 0 && x < n && z < n && !seen[x][z]) opt.add(d);
            }
            if (opt.isEmpty()) { st.pop(); continue; }
            int[] d = opt.get(r.nextInt(opt.size()));
            link(c[0], c[1], d[0], d[1]);
            seen[c[0] + d[0]][c[1] + d[1]] = true;
            st.push(new int[]{c[0] + d[0], c[1] + d[1]});
        }
        // Extra Durchgaenge, damit man entkommen kann; Mitte als Kammer
        for (int i = 0; i < n * n / 5; i++) {
            int x = r.nextInt(n - 1), z = r.nextInt(n - 1);
            open[x][z][r.nextInt(2)] = true;
        }
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            if (room(x, z) && x + 1 < n && room(x + 1, z)) open[x][z][0] = true;
            if (room(x, z) && z + 1 < n && room(x, z + 1)) open[x][z][1] = true;
        }
    }

    private void link(int x, int z, int dx, int dz) {
        if (dx == 1) open[x][z][0] = true;
        else if (dx == -1) open[x - 1][z][0] = true;
        else if (dz == 1) open[x][z][1] = true;
        else open[x][z - 1][1] = true;
    }

    private BlockPos cell(int x, int z) { return new BlockPos(x0 + x * CELL + 2, y + 1, z0 + z * CELL + 2); }
    private BlockPos mid() { return cell(n / 2, n / 2); }

    @Override
    void plan(Deque<Runnable> jobs) {
        int size = n * CELL;
        for (int z = 0; z <= size; z++) {
            int zz = z;
            jobs.add(() -> {
                for (int x = 0; x <= size; x++) {
                    p.set(x0 + x, y, z0 + zz, p.floor());
                    p.set(x0 + x, y + 6, z0 + zz, th.wall);
                    boolean wx = x % CELL == 0, wz = zz % CELL == 0;
                    boolean wall;
                    int cx = Math.min(n - 1, x / CELL), cz = Math.min(n - 1, zz / CELL);
                    if (x == 0 || zz == 0 || x == size || zz == size) wall = true;
                    else if (wx && wz) wall = !(room(cx, cz) && room(cx - 1, cz) && room(cx, cz - 1) && room(cx - 1, cz - 1));
                    else if (wx) wall = !open[cx - 1][cz][0];
                    else if (wz) wall = !open[cx][cz - 1][1];
                    else wall = false;
                    if (wall) for (int h = 1; h <= 5; h++) p.set(x0 + x, y + h, z0 + zz, h == 3 && r.nextFloat() < 0.012f ? th.light : p.wall());
                    else if (x % 8 == 2 && zz % 8 == 2) p.light(x0 + x, y + 5, z0 + zz, 5);
                }
            });
        }
        jobs.add(() -> {
            BlockPos m = mid();
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) p.set(m.getX() + dx, y, m.getZ() + dz, (dx + dz) % 2 == 0 ? th.wallAlt : th.floorAlt);
            p.set(m.getX(), y, m.getZ(), th.light);
            p.light(m.getX(), y + 4, m.getZ(), 12);
            // Kristalle in Sackgassen und entfernten Zellen
            List<int[]> cand = new ArrayList<>();
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) if (!room(x, z) && Math.abs(x - n / 2) + Math.abs(z - (n - 1)) > 4) cand.add(new int[]{x, z});
            Collections.shuffle(cand, new java.util.Random(r.nextLong()));
            cand.sort((a, b) -> Integer.compare(doors(a[0], a[1]), doors(b[0], b[1])));
            total = Math.min(10, 5 + tier() / 2);
            for (int[] c : cand) {
                if (gemPos.size() >= total) break;
                BlockPos b = cell(c[0], c[1]);
                boolean far = true;
                for (BlockPos g : gemPos) if (g.distManhattan(b) < CELL * 3) far = false;
                if (!far) continue;
                gemPos.add(b);
            }
            total = gemPos.size();
            for (BlockPos b : gemPos) { p.set(b.below(), Blocks.AMETHYST_BLOCK); p.light(b.getX(), b.getY() + 2, b.getZ(), 9); }
            // Ein paar Truhen
            for (int i = 0; i < 2 + tier() / 3 && i < cand.size(); i++) {
                int[] c = cand.get(cand.size() - 1 - i);
                BlockPos b = cell(c[0], c[1]);
                if (!gemPos.contains(b)) in.builder.chest(b, Rewards.treasure(rank, th, r), net.minecraft.core.Direction.SOUTH);
            }
        });
    }

    private int doors(int x, int z) {
        int k = 0;
        if (x + 1 < n && open[x][z][0]) k++;
        if (x > 0 && open[x - 1][z][0]) k++;
        if (z + 1 < n && open[x][z][1]) k++;
        if (z > 0 && open[x][z - 1][1]) k++;
        return k;
    }

    List<BlockPos> crystals() { return gemPos; }

    @Override Vec3 start() { return Special.at(cell(n / 2, n - 1)); }
    @Override float startYaw() { return 180f; }
    @Override int minutes() { return 8 + total * 2; }
    @Override boolean earned(BlockPos chest) { return false; }
    @Override String info() { return fight ? "Der Jäger ist sterblich" : "Seelenkristalle " + found + "/" + total; }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (done || inside.isEmpty()) return;
        if (!started) {
            started = true;
            for (BlockPos b : gemPos) {
                gems.add(new Gem(new Vec3(b.getX() + 0.5, b.getY() + 1, b.getZ() + 0.5), Items.AMETHYST_SHARD, 0xc080ff));
            }
            title(inside, "LABYRINTH", ChatFormatting.DARK_PURPLE, "");
            sound(inside, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
            lastJump = Tasks.tick;
            Tasks.later(160, () -> { if (!in.closed && !fight && hunter == null) spawnHunter(); });
        }
        if (!fight) {
            for (int i = 0; i < gems.size(); i++) {
                Gem g = gems.get(i);
                if (g.taken) continue;
                g.tick();
                if (age % 8 == 0) l.sendParticles(ParticleTypes.SOUL, g.pos.x, g.pos.y, g.pos.z, 1, 0.3, 0.3, 0.3, 0.01);
                for (ServerPlayer q : inside) if (g.near(q)) { take(inside, q, g); break; }
            }
            hunt(inside);
            if (age % 20 == 0) for (ServerPlayer q : inside) compass(q);
            return;
        }
        bossTick(inside);
    }

    /** Hinweis: Entfernung zum naechsten Kristall (warm/kalt). */
    private void compass(ServerPlayer q) {
        double best = 1e9;
        for (Gem g : gems) if (!g.taken) best = Math.min(best, g.pos.distanceTo(q.position()));
        if (best > 1e8) return;
        Msg.actionbar(q, Msg.t("Kristalle " + found + "/" + total + "  ", ChatFormatting.LIGHT_PURPLE)
                .append(best < 8 ? Msg.t("ganz nah", ChatFormatting.RED) : best < 16 ? Msg.t("warm", ChatFormatting.GOLD) : best < 28 ? Msg.t("kühl", ChatFormatting.AQUA) : Msg.t("kalt", ChatFormatting.BLUE)));
    }

    private void take(List<ServerPlayer> inside, ServerPlayer q, Gem g) {
        g.take();
        found++;
        xp(inside, 16, "Seelenkristall");
        stunUntil = Tasks.tick + 160;
        if (hunter != null) { hunter.setNoAi(true); Effects.burst(l, hunter.position().add(0, 1, 0), ParticleTypes.SOUL_FIRE_FLAME, 40, 0.5, 0.1); }
        q.heal(6);
        title(inside, "Kristall " + found + "/" + total, ChatFormatting.LIGHT_PURPLE, "");
        sound(inside, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 0.8f);
        if (found >= total) {
            fight = true;
            if (hunter != null) hunter.discard();
            hunter = null;
            for (ServerPlayer v : inside) v.removeEffect(MobEffects.DARKNESS);
            Tasks.later(80, () -> { if (!in.closed) boss(); });
            p.light(mid().getX(), y + 5, mid().getZ(), 15);
        }
    }

    private void spawnHunter() {
        BlockPos m = mid();
        Mob b = Mobs.spawn(l, m.getX() + 0.5, y + 1, m.getZ() + 0.5, "maze_hunter", rank, 1);
        if (b == null) return;
        b.setPermanentlyInvulnerable(true);
        b.addTag("fs_hunter");
        hunter = b;
    }

    private void hunt(List<ServerPlayer> inside) {
        if (hunter == null) return;
        if (hunter.isRemoved()) { hunter = null; Tasks.later(60, () -> { if (!in.closed && !fight && hunter == null) spawnHunter(); }); return; }
        if (Tasks.tick < stunUntil) return;
        if (hunter.isNoAi()) hunter.setNoAi(false);
        ServerPlayer near = null;
        double bd = 1e9;
        for (ServerPlayer q : inside) {
            double d = q.distanceToSqr(hunter);
            if (d < bd) { bd = d; near = q; }
            // Herzschlag je naeher desto schneller
            double dist = Math.sqrt(d);
            int every = dist < 8 ? 10 : dist < 16 ? 18 : dist < 28 ? 30 : 0;
            if (every > 0 && age % every == 0) Msg.privateSound(q, SoundEvents.WARDEN_HEARTBEAT, 1.2f, dist < 8 ? 1.2f : 0.9f);
            if (dist < 10 && age % 40 == 0) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, false, false));
            if (dist < 2.2 && touched.getOrDefault(q.getUUID(), 0L) < Tasks.tick) {
                touched.put(q.getUUID(), Tasks.tick + 50);
                q.hurtServer(l, l.damageSources().mobAttack(hunter), (float) (q.getMaxHealth() * 0.35 + rank.power));
                push(q, q.position().subtract(hunter.position()).normalize().scale(1.4).add(0, 0.4, 0));
                l.playSound(null, hunter.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 1.5f, 0.7f);
            }
        }
        if (near == null) return;
        hunter.setTarget(near);
        if (age % 4 == 0) l.sendParticles(ParticleTypes.SQUID_INK, hunter.getX(), hunter.getY() + 1, hunter.getZ(), 3, 0.3, 0.6, 0.3, 0.01);
        // Bleibt er zu weit zurueck, taucht er naeher auf (angekuendigt)
        if (bd > 30 * 30 && Tasks.tick - lastJump > 500) {
            lastJump = Tasks.tick;
            ServerPlayer tgt = near;
            bar(inside, Msg.t("Du hörst Schritte.", ChatFormatting.DARK_RED));
            sound(inside, SoundEvents.WARDEN_STEP, 2f, 0.6f);
            Tasks.later(40, () -> {
                if (in.closed || hunter == null || fight) return;
                int gx = Math.max(0, Math.min(n - 1, (tgt.getBlockX() - x0) / CELL)), gz = Math.max(0, Math.min(n - 1, (tgt.getBlockZ() - z0) / CELL));
                for (int t = 0; t < 30; t++) {
                    int ax = gx + r.nextInt(9) - 4, az = gz + r.nextInt(9) - 4;
                    if (ax < 0 || az < 0 || ax >= n || az >= n || Math.abs(ax - gx) + Math.abs(az - gz) < 4) continue;
                    BlockPos b = cell(ax, az);
                    hunter.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
                    break;
                }
            });
        }
    }

    private void boss() {
        BlockPos m = mid();
        Mob b = spawn("maze_hunter", Special.at(m), 1, 1);
        if (b == null) return;
        bossId = b.getUUID();
        var hp = b.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(Math.min(1024, hp.getBaseValue())); b.setHealth(b.getMaxHealth()); }
        Effects.burst(l, Special.at(m).add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 0.5, 0);
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (bossId == null) return;
        if (!Dungeons.DEAD.remove(bossId)) {
            if (l.getEntity(bossId) != null) { gone = -1; return; }
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; boss(); }
            return;
        }
        done = true;
        BlockPos m = mid();
        chest(m.offset(2, 0, 0), 0);
        chest(m.offset(-2, 0, 0), 0);
        in.finish(m.offset(0, 0, 3));
    }
}
