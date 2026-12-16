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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/** Abgrund: Kampfboeden uebereinander. Ist einer gesaeubert, zerfaellt er und alle schweben auf den naechsten. Unten der Boss. */
final class Abyss extends Special {
    private static final int R = 21, GAP = 19;
    private final int cx, cz, n, topY;
    private int floor; // 0 = oberster
    private Pack pack = new Pack();
    private int state; // 0 warten, 1 kampf, 2 zerfall, 3 fallen, 4 boss
    private long until;
    private int round, rounds;
    private UUID boss;
    private long gone = -1;

    Abyss(Instance in) {
        super(in);
        cx = o.getX() + 40;
        cz = o.getZ() + 40;
        n = Math.min(11, 6 + tier() / 2);
        topY = o.getY() - 36 + (n - 1) * GAP;
    }

    private int fy(int f) { return topY - f * GAP; }

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int f = 0; f < n; f++) {
            int ff = f;
            jobs.add(() -> {
                int y = fy(ff);
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > R + 0.4) continue;
                    boolean rune = Math.abs(d - 8) < 0.6 || Math.abs(d - 13) < 0.5 || (ff % 2 == 0 && (dx == 0 || dz == 0)) || (ff % 2 == 1 && Math.abs(dx) == Math.abs(dz));
                    p.set(cx + dx, y, cz + dz, rune ? th.wallAlt : p.floor());
                }
                // Deckung: je Boden andere Anordnung
                int k = 3 + ff % 4;
                for (int i = 0; i < k; i++) {
                    double a = Math.PI * 2 * i / k + ff * 0.4;
                    int x = cx + (int) Math.round(Math.cos(a) * 9), z = cz + (int) Math.round(Math.sin(a) * 9);
                    p.pillar(x, y + 1, y + 3 + ff % 3, z, p::wall);
                    p.set(x, y + 4 + ff % 3, z, th.light);
                }
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    p.light(cx + (int) Math.round(Math.cos(a) * 6), y + 5, cz + (int) Math.round(Math.sin(a) * 6), 14);
                    p.light(cx + (int) Math.round(Math.cos(a + 0.4) * 15), y + 5, cz + (int) Math.round(Math.sin(a + 0.4) * 15), 13);
                }
            });
        }
        int h0 = fy(n - 1) - 1, h1 = topY + 14;
        for (int h = h0; h <= h1; h += 3) {
            int hh = h;
            jobs.add(() -> {
                for (int y = hh; y < hh + 3 && y <= h1; y++) {
                    int band = Math.floorMod(y - topY, GAP);
                    p.ring(cx, y, cz, R + 0.4, R + 1.7, () -> band == 0 ? th.wallAlt : r.nextFloat() < 0.03f ? th.light : p.wall());
                }
            });
        }
        jobs.add(() -> p.disc(cx, h1 + 1, cz, R + 1, () -> r.nextFloat() < 0.1f ? th.light : th.wall));
        jobs.add(() -> p.disc(cx, fy(n - 1) - 1, cz, R, () -> th.wall));
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        if (state == 3) return null;
        double dx = e.getX() - cx - 0.5, dz = e.getZ() - cz - 0.5;
        return dx * dx + dz * dz > (R + 0.5) * (R + 0.5) || e.getY() > fy(floor) + 15 || e.getY() < fy(floor) - 1 ? new Vec3(cx + 0.5 + r.nextInt(9) - 4, fy(floor) + 1, cz + 0.5 + r.nextInt(9) - 4) : null;
    }
    @Override Vec3 start() { return new Vec3(cx + 0.5, topY + 1, cz + 0.5); }
    @Override int minutes() { return 4 + n * 2; }
    @Override String info() { return state == 4 ? "Grund des Abgrunds: Boss" : "Boden " + (floor + 1) + "/" + n + (state == 1 ? ", Welle " + round + "/" + rounds + ", " + pack.alive.size() + " Gegner" : state == 0 ? ", Gleich geht es los" : ", Der Boden zerfällt"); }
    /** Niemand ueberspringt einen Boden: wer darunter landet, kommt zurueck nach oben. */
    @Override
    boolean fallen(ServerPlayer q) {
        if (q.isSpectator()) return false;
        int f = state == 3 && floor < n - 1 ? floor + 1 : floor;
        return q.getY() < fy(f) - 4;
    }
    @Override Vec3 back(ServerPlayer q) { return new Vec3(cx + 0.5, fy(floor) + 1, cz + 0.5); }
    @Override float fallDamage() { return 0; }
    @Override boolean deadlyFall() { return false; }

    @Override
    void tick(List<ServerPlayer> inside) {
        // Nachzuegler (neu hereingekommen) auf den aktuellen Boden
        for (ServerPlayer q : inside) if (state != 3 && q.getY() > fy(floor) + GAP - 1 && q.onGround()) q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
        switch (state) {
            case 0 -> {
                if (until == 0) { until = Tasks.tick + 60; title(inside, floor == n - 1 ? "DER GRUND" : "BODEN " + (floor + 1), ChatFormatting.RED, ""); }
                if (Tasks.tick < until) return;
                until = 0;
                if (floor == n - 1) { boss(inside); return; }
                round = 0;
                rounds = 2 + (tier() >= 3 ? 1 : 0) + (floor % 3 == 2 ? 1 : 0);
                pack = new Pack();
                wave();
                state = 1;
            }
            case 1 -> {
                if (!pack.done()) { mark(); return; }
                if (round < rounds) { wave(); bar(inside, Msg.t("Noch eine Welle!", ChatFormatting.RED, ChatFormatting.BOLD)); return; }
                xp(inside, 16, "Boden");
                sound(inside, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.7f);
                title(inside, "DER BODEN BEBT", ChatFormatting.GOLD, "");
                for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.25f);
                state = 2;
                until = Tasks.tick + 70;
            }
            case 2 -> {
                if (age % 5 == 0) for (int i = 0; i < 6; i++) l.sendParticles(ParticleTypes.LARGE_SMOKE, cx + r.nextInt(2 * R) - R, fy(floor) + 1, cz + r.nextInt(2 * R) - R, 3, 0.4, 0.2, 0.4, 0.01);
                if (Tasks.tick < until) return;
                state = 3;
                until = Tasks.tick;
            }
            case 3 -> {
                // Ringfoermiger Zerfall von innen nach aussen
                int ring = (int) (Tasks.tick - until);
                if (ring <= R + 1) {
                    for (ServerPlayer q : inside) q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 140, 0, false, false));
                    int y = fy(floor);
                    for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d < ring - 0.5 || d >= ring + 0.5) continue;
                        BlockPos b = new BlockPos(cx + dx, y, cz + dz);
                        for (int h = 0; h <= 7; h++) if (!l.getBlockState(b.above(h)).isAir()) p.live(b.above(h), Blocks.AIR.defaultBlockState());
                        if (r.nextInt(5) == 0) l.sendParticles(ParticleTypes.POOF, b.getX() + 0.5, y + 0.5, b.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
                    }
                    if (ring % 3 == 0) l.playSound(null, new BlockPos(cx, y, cz), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2f, 0.6f);
                    if (ring == R + 1) floor++;
                    return;
                }
                boolean landed = true;
                for (ServerPlayer q : inside) if (q.getY() > fy(floor) + 4) landed = false;
                if (landed || Tasks.tick - until > 260) {
                    for (ServerPlayer q : inside) {
                        q.removeEffect(MobEffects.SLOW_FALLING);
                        q.fallDistance = 0;
                        if (q.getY() > fy(floor) + 6) q.teleportTo(l, cx + 0.5, fy(floor) + 1, cz + 0.5, java.util.Set.of(), q.getYRot(), 0, true);
                    }
                    Effects.ring(l, new Vec3(cx + 0.5, fy(floor) + 1, cz + 0.5), 5, ParticleTypes.SOUL_FIRE_FLAME, 40);
                    state = 0;
                    until = 0;
                }
            }
            case 4 -> bossTick(inside);
            default -> {}
        }
    }

    /** Die letzten beiden Gegner leuchten, damit niemand suchen muss. */
    private void mark() {
        if (age % 20 != 0 || pack.alive.size() > 2) return;
        for (UUID id : pack.alive) if (l.getEntity(id) instanceof Mob m) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
    }

    private void wave() {
        round++;
        int y = fy(floor) + 1;
        int c = few(6 + tier() / 2 + floor + (players() - 1) * 3);
        for (int i = 0; i < c; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 7 + r.nextDouble() * 11;
            pack.add(spawn(mob(), new Vec3(cx + 0.5 + Math.cos(a) * d, y, cz + 0.5 + Math.sin(a) * d), 0.8, 1));
        }
        if (floor % 2 == 1 || tier() >= 5) pack.add(spawn(elite(), new Vec3(cx + 0.5 + r.nextInt(8) - 4, y, cz + 0.5 + r.nextInt(8) - 4), 0.9, 1));
    }

    private void boss(List<ServerPlayer> inside) {
        state = 4;
        title(inside, "BOSS", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        Tasks.later(40, () -> { if (!in.closed) spawnBoss(); });
    }

    private void spawnBoss() {
        Mob b = spawn(th.boss, new Vec3(cx + 0.5, fy(n - 1) + 1, cz + 5.5), 1.1, 1);
        boss = b == null ? null : b.getUUID();
        Effects.burst(l, new Vec3(cx + 0.5, fy(n - 1) + 2, cz + 5.5), ParticleTypes.EXPLOSION_EMITTER, 2, 0.6, 0);
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (boss == null) return;
        if (!Dungeons.DEAD.remove(boss)) {
            if (l.getEntity(boss) instanceof Mob m) {
                gone = -1;
                Hazard.arena(l, new Vec3(cx + 0.5, fy(n - 1) + 1, cz + 0.5), R - 1, tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
                return;
            }
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawnBoss(); }
            return;
        }
        int y = fy(n - 1) + 1;
        chest(new BlockPos(cx - 3, y, cz), 0);
        if (tier() >= 3) chest(new BlockPos(cx + 3, y, cz), 0);
        in.finish(new BlockPos(cx, y, cz - 5));
    }
}
