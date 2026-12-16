package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Der Zeitbruch: eine Uhrwerkfestung, in der die Zeit zerbrochen ist. Im Gang
 * bleibt die Zeit immer wieder stehen (nur auf den goldenen Feldern ist man
 * sicher), in der Uhrenhalle muessen alle vier Sanduhren gleichzeitig laufen,
 * und der Stundenfresser spult seine Wunden zurueck, wenn niemand den Anker setzt.
 */
final class Zeitbruch extends PfadSpecial {
    static final String BOSS = "zeit_fresser";

    private static final int GANG_W = 6, GANG_L = 72, HALL_W = 18, HALL_L = 34, BOSS_R = 18, BOSS_L = 44;
    final int zDock, zGang, zHall, zBoss, zEnd;

    /** Stillstand im Gang: Warnung, dann Stillstand. */
    long freezeAt, freezeEnd;
    final List<BlockPos> glasses = new ArrayList<>();
    private final long[] running = new long[4];
    final List<BlockPos> anchors = new ArrayList<>();
    int litAnchor = -1;
    long anchorSetAt = -9999, nextLightAt, rewindAt, frozeBoss = -1;
    private final float[] history = new float[16];
    private int histPos;
    private boolean stilled;
    private final Pack mobs = new Pack();
    private long spawnAt;

    Zeitbruch(Instance in) {
        super(in);
        zDock = z0;
        zGang = zDock + 14;
        zHall = zGang + GANG_L + 1;
        zBoss = zHall + HALL_L + 1;
        zEnd = zBoss + BOSS_L;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private BlockState wall() {
        int k = r.nextInt(9);
        return (k < 4 ? Blocks.BRICKS : k < 6 ? Blocks.CUT_COPPER.waxed().exposed() : k < 8 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.COPPER_GRATE.waxed().weathered()).defaultBlockState();
    }

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> {
            room(zDock, zGang - 1, 7, 8, () -> Blocks.POLISHED_BLACKSTONE, this::wall, () -> Blocks.CUT_COPPER.waxed().weathered().defaultBlockState());
            // grosses Zifferblatt an der Rueckwand
            for (int a = 0; a < 12; a++) {
                double ang = Math.toRadians(a * 30);
                p.set(cx + (int) Math.round(Math.cos(ang) * 4), y + 4 + (int) Math.round(Math.sin(ang) * 3), zDock + 1, a % 3 == 0 ? Blocks.GOLD_BLOCK : Blocks.OCHRE_FROGLIGHT);
            }
            lights(zDock, zGang - 1, 6, 3);
            door(zGang - 1, true, Blocks.COPPER_BLOCK.waxed().weathered());
        });
        jobs.add(() -> {
            room(zGang, zHall - 1, GANG_W, 7, () -> r.nextInt(6) == 0 ? Blocks.CUT_COPPER.waxed().weathered() : Blocks.POLISHED_BLACKSTONE_BRICKS, this::wall, () -> Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            // Goldene Felder: sicher im Stillstand, alle 9 Bloecke eines, abwechselnd links und rechts
            int k = 0;
            for (int z = zGang + 6; z < zHall - 4; z += 9, k++) {
                int x = cx + (k % 2 == 0 ? -3 : 3);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(x + dx, y, z + dz, Blocks.GOLD_BLOCK);
                p.set(x, y + 6, z, Blocks.OCHRE_FROGLIGHT);
            }
            // Pendel und Zahnraeder an den Waenden
            for (int z = zGang + 3; z < zHall - 2; z += 6) { p.set(cx - GANG_W + 1, y + 4, z, Blocks.COPPER_BULB.waxed().unaffected().defaultBlockState().setValue(net.minecraft.world.level.block.CopperBulbBlock.LIT, true)); p.set(cx + GANG_W - 1, y + 4, z, Blocks.COPPER_BULB.waxed().unaffected().defaultBlockState().setValue(net.minecraft.world.level.block.CopperBulbBlock.LIT, true)); }
            lights(zGang, zHall - 1, 5, 4);
            door(zHall - 1, true, Blocks.COPPER_BLOCK.waxed().weathered());
        });
        jobs.add(() -> {
            room(zHall, zBoss - 1, HALL_W, 10, () -> (r.nextInt(5) == 0 ? Blocks.CUT_COPPER.waxed().exposed() : Blocks.POLISHED_BLACKSTONE), this::wall, () -> Blocks.CUT_COPPER.waxed().weathered().defaultBlockState());
            glasses.clear();
            int[][] at = {{-HALL_W + 3, 4}, {HALL_W - 3, 4}, {-HALL_W + 3, HALL_L - 4}, {HALL_W - 3, HALL_L - 4}};
            for (int[] a : at) {
                BlockPos g = new BlockPos(cx + a[0], y + 2, zHall + a[1]);
                p.set(g.getX(), y + 1, g.getZ(), Blocks.GOLD_BLOCK);
                p.set(g.getX(), y + 2, g.getZ(), Blocks.STAINED_GLASS.pick(DyeColor.YELLOW));
                p.set(g.getX(), y + 3, g.getZ(), Blocks.STAINED_GLASS.pick(DyeColor.YELLOW));
                p.set(g.getX(), y + 4, g.getZ(), Blocks.GOLD_BLOCK);
                glasses.add(g);
            }
            for (int x = -HALL_W + 4; x <= HALL_W - 4; x += 6) for (int z = zHall + 3; z < zBoss - 2; z += 6) p.light(cx + x, y + 6, z, 15);
            door(zBoss - 1, true, Blocks.COPPER_BLOCK.waxed().weathered());
        });
        jobs.add(() -> {
            room(zBoss, zEnd, BOSS_R, 14, () -> r.nextInt(7) == 0 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS, this::wall, () -> Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            // Ziffernring im Boden
            int mz = zBoss + BOSS_L / 2;
            p.ring(cx, y, mz, 11.5, 12.5, () -> Blocks.CUT_COPPER.waxed().unaffected());
            anchors.clear();
            for (int i = 0; i < 3; i++) {
                double a = Math.toRadians(90 + i * 120);
                BlockPos b = new BlockPos(cx + (int) Math.round(Math.cos(a) * 13), y + 1, mz + (int) Math.round(Math.sin(a) * 13));
                p.set(b.below(), Blocks.GOLD_BLOCK);
                p.set(b, Blocks.LODESTONE);
                anchors.add(b);
            }
            for (int x = -BOSS_R + 3; x <= BOSS_R - 3; x += 5) for (int z = zBoss + 3; z < zEnd - 2; z += 5) p.light(cx + x, y + 8, z, 15);
        });
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, zDock + 3.5); }
    @Override String info() {
        return switch (step) {
            case 0 -> "Uhrenkammer";
            case 1 -> "Der stehende Gang";
            case 2 -> "Sanduhren: " + runningCount() + "/4 laufen";
            case 3 -> "Der Stundenfresser";
            default -> "Die Zeit läuft wieder";
        };
    }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 8; }

    @Override
    Vec3 back(ServerPlayer q) {
        return switch (step) {
            case 0, 1 -> step == 0 ? start() : new Vec3(cx + 0.5, y + 1, zGang + 2.5);
            case 2 -> new Vec3(cx + 0.5, y + 1, zHall + 2.5);
            default -> new Vec3(cx + 0.5, y + 1, zBoss + 3.5);
        };
    }

    @Override
    Vec3 stray(Entity e) {
        if (boss == null || !e.getUUID().equals(boss)) return null;
        if (Math.abs(e.getX() - cx) > BOSS_R - 2 || e.getZ() < zBoss + 2 || e.getZ() > zEnd - 2) return new Vec3(cx + 0.5, y + 1, zBoss + BOSS_L / 2.0);
        return null;
    }

    @Override
    String hint(int s) {
        return switch (s) {
            case 0 -> "Die Zeit ist hier zerbrochen. Achtet auf das Läuten.";
            case 1 -> "Wenn die Glocke schlägt, bleibt die Zeit stehen. Steht dann auf einem goldenen Feld, sonst zerreißt sie euch.";
            case 2 -> "Alle vier Sanduhren müssen gleichzeitig laufen. Rechtsklick dreht eine um, sie läuft 20 Sekunden.";
            case 3 -> "Der Stundenfresser spult seine Wunden zurück. Setzt den Anker (der leuchtende Stein), bevor er es tut.";
            default -> "";
        };
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        switch (step) {
            case 0 -> { if (dockReady(inside, "DER ZEITBRUCH", ChatFormatting.GOLD, "Hier vergeht nichts, wie es soll.", zDock + 2)) { door(zGang - 1, false, Blocks.AIR); sound(inside, SoundEvents.BELL_BLOCK, 1f, 0.5f); freezeAt = Tasks.tick + 160; spawnAt = Tasks.tick + 60; next(1); } }
            case 1 -> gangTick(inside);
            case 2 -> hallTick(inside);
            case 3 -> bossTick(inside);
            default -> {}
        }
        hints(inside);
    }

    private void gangTick(List<ServerPlayer> inside) {
        long t = Tasks.tick;
        if (t >= spawnAt && mobs.update() < 4 + 2 * players()) {
            spawnAt = t + 200 - Math.min(80, 15 * players());
            ServerPlayer q = inside.get(r.nextInt(inside.size()));
            double z = Math.min(zHall - 3, q.getZ() + 10);
            for (int k = 0; k < 1 + players() / 2; k++) mobs.add(spawn(r.nextBoolean() ? "zeit_rest" : "cog_soldier", new Vec3(cx + r.nextInt(7) - 3 + 0.5, y + 1, z), 0.9, 1));
        }
        if (freezeEnd > t) {
            // Stillstand: alle ausserhalb der Felder stecken fest und bluten Zeit
            if ((freezeEnd - t) % 20 == 0) for (ServerPlayer q : inside) if (!on(q, Blocks.GOLD_BLOCK)) {
                hurt(q, 2 + rank.power * 0.6);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), q.getX(), q.getY() + 1, q.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
            }
            for (ServerPlayer q : inside) if (!on(q, Blocks.GOLD_BLOCK)) q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 5, false, false));
            freeze(10);
            if (freezeEnd - t == 1) { sound(inside, SoundEvents.BEACON_DEACTIVATE, 0.6f, 1.6f); freezeAt = t + 160 + r.nextInt(60); }
        } else if (t >= freezeAt - 40 && t < freezeAt) {
            if ((freezeAt - t) % 20 == 0) { sound(inside, SoundEvents.BELL_BLOCK, 1f, 0.6f); bar(inside, Msg.t("Die Glocke schlägt: auf ein goldenes Feld!", ChatFormatting.GOLD, ChatFormatting.BOLD)); }
        } else if (t >= freezeAt) {
            freezeEnd = t + 60;
            title(inside, "STILLSTAND", ChatFormatting.GOLD, "");
            sound(inside, SoundEvents.BEACON_ACTIVATE, 0.8f, 0.5f);
        }
        if (inside.stream().allMatch(q -> q.getZ() > zHall - 4)) {
            xp(inside, 80, "Der stehende Gang");
            door(zHall - 1, false, Blocks.AIR);
            freezeEnd = 0;
            title(inside, "DIE UHRENHALLE", ChatFormatting.GOLD, "Vier Sanduhren, eine Zeit.");
            spawnAt = Tasks.tick + 100;
            next(2);
        }
    }

    /** Gegner dieser Instanz in der Naehe der Spieler einfrieren. */
    private void freeze(int ticks) {
        for (java.util.UUID id : mobs.alive) if (l.getEntity(id) instanceof Mob m) m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false));
    }

    private int runningCount() { int n = 0; for (long x : running) if (x > Tasks.tick) n++; return n; }

    private void hallTick(List<ServerPlayer> inside) {
        long t = Tasks.tick;
        if (t >= spawnAt && mobs.update() < 5 + 2 * players()) {
            spawnAt = t + 180 - Math.min(80, 15 * players());
            for (int k = 0; k < 1 + players() / 2; k++) mobs.add(spawn(r.nextInt(3) == 0 ? "cog_drone" : "zeit_rest", new Vec3(cx + r.nextInt(2 * HALL_W - 6) - HALL_W + 3 + 0.5, y + 1, zHall + 6 + r.nextInt(HALL_L - 12)), 0.9, 1));
        }
        if (age % 10 == 0) for (int i = 0; i < 4; i++) if (running[i] > t) {
            BlockPos g = glasses.get(i);
            l.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), g.getX() + 0.5, y + 3.6, g.getZ() + 0.5, 4, 0.15, 0.1, 0.15, 0);
            if (running[i] - t <= 60 && (running[i] - t) % 20 == 0) sound(inside, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8f, 1.6f);
        }
        if (age % 20 == 0) {
            StringBuilder sb = new StringBuilder("Sanduhren: ");
            for (int i = 0; i < 4; i++) sb.append(running[i] > t ? (running[i] - t) / 20 + "s " : "steht ");
            bar(inside, Msg.t(sb.toString().trim(), ChatFormatting.GOLD));
        }
        if (runningCount() == 4) {
            xp(inside, 80, "Sanduhren");
            chest(new BlockPos(cx, y + 1, zBoss - 4), 0);
            title(inside, "DIE ZEIT LÄUFT", ChatFormatting.GOLD, "Der Stundenfresser erwacht.");
            sound(inside, SoundEvents.BELL_RESONATE, 1f, 0.6f);
            door(zBoss - 1, false, Blocks.AIR);
            next(3);
            Tasks.later(60, () -> { if (!in.closed) spawnBoss(); });
        }
    }

    private void spawnBoss() {
        int mz = zBoss + BOSS_L / 2;
        Vec3 at = new Vec3(cx + 0.5, y + 1, mz + 0.5);
        Mob b = spawn(BOSS, at, 2.3, 1);
        if (b == null) return;
        boss = b.getUUID();
        java.util.Arrays.fill(history, b.getHealth());
        rewindAt = Tasks.tick + 500;
        nextLightAt = Tasks.tick + 60;
        litAnchor = -1;
        Effects.burst(l, at.add(0, 2, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 1, 0);
        List<ServerPlayer> inside = l.getPlayers(q -> Dungeons.of(q) == in);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.7f, 1.3f);
        title(inside, "DER STUNDENFRESSER", ChatFormatting.GOLD, "Was ihr ihm nehmt, holt er sich zurück.");
    }

    private void lamp(int i, boolean on) {
        if (i < 0 || i >= anchors.size()) return;
        p.live(anchors.get(i).below(), (on ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK).defaultBlockState());
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (bossDown(this::spawnBoss)) { won(inside); return; }
        Mob b = boss();
        if (b == null) return;
        long t = Tasks.tick;
        if (age % 20 == 0) { history[histPos] = b.getHealth(); histPos = (histPos + 1) % history.length; }
        // Anker: einer leuchtet, wer ihn trifft, schuetzt den Fortschritt fuer 10 s
        if (litAnchor < 0 && t >= nextLightAt) { litAnchor = r.nextInt(anchors.size()); lamp(litAnchor, true); sound(inside, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f); }
        if (litAnchor >= 0 && age % 10 == 0) { BlockPos a = anchors.get(litAnchor); l.sendParticles(ParticleTypes.WAX_OFF, a.getX() + 0.5, a.getY() + 1.4, a.getZ() + 0.5, 8, 0.3, 0.6, 0.3, 0.05); }
        boolean safe = t - anchorSetAt < 200;
        if (t >= rewindAt) {
            rewindAt = t + 500;
            if (!safe) {
                // 10 s zurueck: der Wert von vor zehn Messungen
                float back = history[(histPos - 10 + history.length * 2) % history.length];
                if (back > b.getHealth()) {
                    b.setHealth(Math.min(b.getMaxHealth(), back));
                    title(inside, "ZURÜCKGESPULT", ChatFormatting.RED, "Setzt den Anker, bevor er es wieder tut.");
                    sound(inside, SoundEvents.ZOMBIE_VILLAGER_CURE, 0.8f, 1.6f);
                    Effects.burst(l, b.position().add(0, 1.5, 0), ParticleTypes.REVERSE_PORTAL, 60, 1.2, 0.3);
                }
            } else {
                bar(inside, Msg.t("Der Anker hält: er kann nicht zurückspulen.", ChatFormatting.GREEN, ChatFormatting.BOLD));
                sound(inside, SoundEvents.ANVIL_LAND, 0.5f, 1.4f);
            }
        }
        // Einmal bei der Haelfte: die Zeit bleibt fuer alle stehen, er sammelt Kraft
        if (!stilled && b.getHealth() <= b.getMaxHealth() * 0.5f) {
            stilled = true;
            frozeBoss = t + 50;
            title(inside, "DIE ZEIT STEHT", ChatFormatting.GOLD, "Nur er bewegt sich.");
            for (ServerPlayer q : inside) q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 6, false, true));
            b.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 2, false, false));
            sound(inside, SoundEvents.BEACON_ACTIVATE, 1f, 0.4f);
        }
        if (age % 20 == 0) {
            long s = Math.max(0, (rewindAt - t) / 20);
            bar(inside, Component.empty().append(Msg.t("Rückspulen in " + s + " s", ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Msg.t(safe ? "   Anker gesetzt" : "   Anker offen", safe ? ChatFormatting.GREEN : ChatFormatting.RED)));
        }
    }

    private void won(List<ServerPlayer> inside) {
        step = 4;
        lamp(litAnchor, false);
        title(inside, "DER STUNDENFRESSER ZERFÄLLT", ChatFormatting.GOLD, "Die Zeit heilt.");
        xp(inside, 180, "Stundenfresser bezwungen");
        int mz = zBoss + BOSS_L / 2;
        chest(new BlockPos(cx - 4, y + 1, mz), 0);
        chest(new BlockPos(cx + 4, y + 1, mz), 0);
        in.finish(new BlockPos(cx, y + 1, mz + 3));
    }

    // ── Klicks: Sanduhren und Anker ─────────────────────────────────────

    @Override
    public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        List<ServerPlayer> inside = l.getPlayers(x -> Dungeons.of(x) == in);
        if (step == 2) {
            for (int i = 0; i < glasses.size(); i++) {
                BlockPos g = glasses.get(i);
                if (pos.getX() != g.getX() || pos.getZ() != g.getZ() || pos.getY() < y + 1 || pos.getY() > y + 4) continue;
                running[i] = Tasks.tick + 400;
                sound(inside, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 0.6f + i * 0.2f);
                Msg.actionbar(q, Msg.t("Sanduhr " + (i + 1) + " läuft (20 s).", ChatFormatting.GOLD));
                return true;
            }
            return false;
        }
        if (step == 3 && litAnchor >= 0) {
            int i = anchors.indexOf(pos);
            if (i < 0 && !pos.equals(anchors.get(litAnchor).below())) return false;
            if (i >= 0 && i != litAnchor) { Msg.actionbar(q, Msg.t("Dieser Anker schläft. Der leuchtende zählt.", ChatFormatting.YELLOW)); return true; }
            anchorSetAt = Tasks.tick;
            lamp(litAnchor, false);
            litAnchor = -1;
            nextLightAt = Tasks.tick + 140;
            title(inside, "ANKER GESETZT", ChatFormatting.GREEN, q.getGameProfile().name() + " hält die Zeit fest.");
            sound(inside, SoundEvents.ANVIL_USE, 0.7f, 1.2f);
            return true;
        }
        return false;
    }

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        switch (step) {
            case 0 -> { stepAt = Tasks.tick - 400; return "Tor geöffnet."; }
            case 1 -> { for (ServerPlayer q : inside) q.teleportTo(l, cx + 0.5, y + 1, zHall - 2.5, java.util.Set.of(), 0f, 0f, true); return "Ans Ende des Gangs."; }
            case 2 -> { java.util.Arrays.fill(running, Tasks.tick + 400); return "Alle Sanduhren laufen."; }
            case 3 -> { Mob b = boss(); if (b != null) b.kill(l); return "Stundenfresser bezwungen."; }
            default -> { return null; }
        }
    }

    @Override String adminSolve(ServerPlayer target, List<ServerPlayer> inside) { return step == 2 ? adminSkip(target, inside) : null; }
    @Override int minutes() { return 40; }
}
