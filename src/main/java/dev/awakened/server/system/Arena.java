package dev.awakened.server.system;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Arenen in der Dungeon-Dimension: die Strafzone (Wueste mit
 * Riesenhundertfuessern, ueberleben bis die Zeit um ist) und die Pruefung des
 * Jobwechsels (Steinritter, danach Igris).
 */
public final class Arena {
    private Arena() {}

    public enum Kind { PENALTY, TRIAL }

    private static final class Run {
        final UUID player;
        final Kind kind;
        final BlockPos origin;
        final long start, end;
        final ServerBossEvent bar;
        final List<Mob> mobs = new ArrayList<>();
        int wave;
        long nextWave;
        Mob boss;
        long finishAt = -1;
        boolean won;

        Run(UUID player, Kind kind, BlockPos origin, long start, long end, ServerBossEvent bar) {
            this.player = player; this.kind = kind; this.origin = origin; this.start = start; this.end = end; this.bar = bar;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    public static boolean inArena(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    public static boolean isTrialBoss(String specId) { return SysMobs.IGRIS.equals(specId); }

    // ---------------- Aufbau ----------------

    private static void build(ServerLevel l, BlockPos o, int r, Kind kind) {
        BlockState base = kind == Kind.PENALTY ? Blocks.SANDSTONE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
        BlockState floor = kind == Kind.PENALTY ? Blocks.SAND.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState wall = kind == Kind.PENALTY ? Blocks.CUT_SANDSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState crown = kind == Kind.PENALTY ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState light = Blocks.LIGHT.defaultBlockState();
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        RandomSource rnd = l.getRandom();
        int y = o.getY();
        int flags = Block.UPDATE_CLIENTS;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                boolean edge = Math.abs(x) == r || Math.abs(z) == r;
                l.setBlock(o.offset(x, -2, z), base, flags);
                l.setBlock(o.offset(x, -1, z), edge ? wall : floor, flags);
                if (edge) {
                    for (int h = 0; h < 6; h++) l.setBlock(o.offset(x, h, z), h == 5 ? crown : wall, flags);
                    for (int h = 6; h < 16; h++) l.setBlock(o.offset(x, h, z), barrier, flags);
                } else {
                    if (x % 5 == 0 && z % 5 == 0) l.setBlock(o.offset(x, 3, z), light, flags);
                    if (kind == Kind.PENALTY && rnd.nextFloat() < 0.04 && (Math.abs(x) > 2 || Math.abs(z) > 2)) {
                        l.setBlock(o.offset(x, 0, z), Blocks.DEAD_BUSH.defaultBlockState(), flags);
                    }
                    if (kind == Kind.TRIAL && (Math.abs(x) == r - 3 && Math.abs(z) == r - 3)) {
                        for (int h = 0; h < 5; h++) l.setBlock(o.offset(x, h, z), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), flags);
                        l.setBlock(o.offset(x, 5, z), Blocks.SOUL_LANTERN.defaultBlockState(), flags);
                    }
                }
            }
        }
        // Decke aus Barrieren, damit niemand herausbaut.
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) l.setBlock(o.offset(x, 16, z), barrier, flags);
    }

    private static Run begin(ServerPlayer p, Kind kind, int seconds, Component barName, BossEvent.BossBarColor color) {
        MinecraftServer s = p.level().getServer();
        ServerLevel l = Instances.level(s);
        if (l == null) {
            Msg.sys(p, "Die Dungeon-Dimension fehlt. Bitte einem Admin melden.");
            Awakened.LOG.error("[System] Dungeon-Dimension nicht gefunden");
            return null;
        }
        BlockPos o = Instances.allocate();
        build(l, o, SystemConfig.I.penalty.arenaRadius, kind);
        ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), barName, color, BossEvent.BossBarOverlay.PROGRESS);
        Run run = new Run(p.getUUID(), kind, o, Tasks.tick, Tasks.tick + seconds * 20L, bar);
        run.nextWave = Tasks.tick + 60;
        RUNS.put(p.getUUID(), run);
        Skills.endStealth(p);
        Shadows.dismissAll(p);
        Instances.enter(p, l, new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 0.5), 0f);
        bar.addPlayer(p);
        return run;
    }

    public static void startPenalty(ServerPlayer p) {
        if (inArena(p)) return;
        int secs = Cfg.I.system.penaltyZoneSeconds;
        Run run = begin(p, Kind.PENALTY, secs, Msg.t("Strafzone", ChatFormatting.RED, ChatFormatting.BOLD), BossEvent.BossBarColor.YELLOW);
        if (run == null) { Store.get(p).penaltyPending = false; return; }
        Msg.title(p, Msg.t("STRAFQUEST", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Msg.t("Überlebe " + secs + " Sekunden.", ChatFormatting.GOLD), 10, 60, 20);
        Msg.sys(p, Msg.t("Strafquest: ", ChatFormatting.RED).append(Msg.t("Überlebe in der Strafzone, bis die Zeit abgelaufen ist.", ChatFormatting.WHITE)));
        Msg.privateSound(p, SoundEvents.ELDER_GUARDIAN_CURSE, 1f, 0.8f);
    }

    public static boolean startTrial(ServerPlayer p) {
        if (inArena(p) || Instances.inInstance(p) || p.level().dimension() == Instances.DUNGEON) {
            Msg.sys(p, "Du bist bereits in einer Instanz.");
            return false;
        }
        SysData s = SysData.get(p);
        if (s.trialCooldownUntil > Tasks.tick) {
            Msg.sys(p, "Die Prüfung ist noch versiegelt (" + (s.trialCooldownUntil - Tasks.tick + 19) / 20 + " s).");
            return false;
        }
        Run run = begin(p, Kind.TRIAL, 300, Msg.t("Prüfung des Jobwechsels", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), BossEvent.BossBarColor.PURPLE);
        if (run == null) return false;
        Msg.title(p, Msg.t("PRÜFUNG", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                Msg.t("Besiege die Ritter und ihren Kommandanten.", ChatFormatting.GRAY), 10, 60, 20);
        Msg.privateSound(p, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.6f);
        return true;
    }

    // ---------------- Ablauf ----------------

    private static Vec3 edgeSpot(Run run, RandomSource rnd) {
        int r = SystemConfig.I.penalty.arenaRadius - 2;
        int side = rnd.nextInt(4);
        int t = rnd.nextInt(2 * r + 1) - r;
        int x = switch (side) { case 0 -> -r; case 1 -> r; default -> t; };
        int z = switch (side) { case 2 -> -r; case 3 -> r; default -> t; };
        return new Vec3(run.origin.getX() + x + 0.5, run.origin.getY(), run.origin.getZ() + z + 0.5);
    }

    private static Mob spawn(ServerPlayer p, Run run, String spec, Rank rank, double mult, Vec3 at) {
        ServerLevel l = Instances.level(p.level().getServer());
        Mob m = Mobs.spawn(l, at.x, at.y, at.z, spec, rank, mult);
        if (m == null) return null;
        m.setTarget(p);
        run.mobs.add(m);
        Effects.burst(l, at.add(0, 0.5, 0), ParticleTypes.LARGE_SMOKE, 10, 0.4, 0.02);
        return m;
    }

    /** Alle 10 Ticks. */
    public static void tick(MinecraftServer s) {
        for (Iterator<Run> it = RUNS.values().iterator(); it.hasNext(); ) {
            Run run = it.next();
            ServerPlayer p = s.getPlayerList().getPlayer(run.player);
            if (p == null) { cleanup(run); it.remove(); continue; }
            run.mobs.removeIf(m -> !m.isAlive() || m.isRemoved());
            if (run.finishAt >= 0) {
                if (Tasks.tick >= run.finishAt) {
                    cleanup(run);
                    it.remove();
                    if (p.level().dimension() == Instances.DUNGEON) Instances.leave(p);
                }
                continue;
            }
            long left = Math.max(0, run.end - Tasks.tick);
            run.bar.setProgress((float) left / Math.max(1, run.end - run.start));
            String time = String.format("%d:%02d", left / 20 / 60, left / 20 % 60);
            if (run.kind == Kind.PENALTY) {
                run.bar.setName(Msg.t("Strafzone  ", ChatFormatting.RED, ChatFormatting.BOLD).append(Msg.t("Überleben " + time, ChatFormatting.GOLD)));
                if (left == 0) { finishPenalty(p, run); continue; }
                penaltyWaves(p, run);
            } else {
                run.bar.setName(Msg.t("Prüfung  ", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD).append(Msg.t(time, ChatFormatting.GRAY)));
                if (run.boss != null && (!run.boss.isAlive() || run.boss.isRemoved())) { finishTrial(p, run, true); continue; }
                if (left == 0) { finishTrial(p, run, false); continue; }
                trialWaves(p, run);
            }
        }
    }

    private static void penaltyWaves(ServerPlayer p, Run run) {
        if (Tasks.tick < run.nextWave) return;
        SystemConfig.Penalty c = SystemConfig.I.penalty;
        run.wave++;
        run.nextWave = Tasks.tick + c.waveSeconds * 20L;
        Rank rank = Store.get(p).rank();
        int count = Math.min(c.maxAlive - run.mobs.size(), 2 + run.wave);
        for (int i = 0; i < count; i++) spawn(p, run, SysMobs.CENTIPEDE, rank, c.mobMultiplier, edgeSpot(run, p.getRandom()));
        if (count > 0) {
            Msg.actionbar(p, Msg.t("Welle " + run.wave + ": Der Sand bebt...", ChatFormatting.GOLD));
            Msg.privateSound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 1.8f);
        }
    }

    private static void trialWaves(ServerPlayer p, Run run) {
        if (run.boss != null) return;
        boolean cleared = run.mobs.isEmpty() && run.wave > 0;
        if (!cleared && Tasks.tick < run.nextWave) return;
        if (run.wave < 2) {
            run.wave++;
            run.nextWave = Tasks.tick + 30 * 20L;
            for (int i = 0; i < 3 + run.wave; i++) spawn(p, run, SysMobs.KNIGHT, Rank.A, 1.0, edgeSpot(run, p.getRandom()));
            Msg.actionbar(p, Msg.t("Die Ritter erwachen (" + run.wave + "/2)", ChatFormatting.GRAY));
            Msg.privateSound(p, SoundEvents.ANVIL_LAND, 0.5f, 0.5f);
            return;
        }
        if (!run.mobs.isEmpty()) return;
        Vec3 at = new Vec3(run.origin.getX() + 0.5, run.origin.getY(), run.origin.getZ() - SystemConfig.I.penalty.arenaRadius + 4.5);
        run.boss = spawn(p, run, SysMobs.IGRIS, Rank.A, 1.0, at);
        Msg.title(p, Msg.t("Igris der Bluthund", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Msg.t("Der Ritterkommandant erhebt sich.", ChatFormatting.GRAY), 10, 50, 15);
        Msg.privateSound(p, SoundEvents.WITHER_SPAWN, 0.6f, 0.7f);
    }

    private static void finishPenalty(ServerPlayer p, Run run) {
        killMobs(run);
        PlayerData d = Store.get(p);
        d.penaltyPending = false;
        SysData s = SysData.get(p);
        s.penaltiesServed++;
        run.won = true;
        run.finishAt = Tasks.tick + 60;
        run.bar.setProgress(0);
        Msg.title(p, Msg.t("Strafe verbüßt", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Vergiss deine Dailies nicht.", ChatFormatting.GRAY), 10, 50, 15);
        Msg.sys(p, "Die Strafquest ist abgeschlossen. Du wirst zurückgebracht.");
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        Titles.check(p);
    }

    private static void finishTrial(ServerPlayer p, Run run, boolean won) {
        killMobs(run);
        run.won = won;
        run.finishAt = Tasks.tick + (won ? 140 : 40);
        if (won) {
            Quests.completeJob(p, run.boss != null ? run.boss.position() : p.position());
        } else {
            SysData.get(p).trialCooldownUntil = Tasks.tick + 20 * 300;
            Msg.title(p, Msg.t("Prüfung gescheitert", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Die Zeit ist abgelaufen.", ChatFormatting.GRAY), 10, 50, 15);
        }
    }

    private static void killMobs(Run run) {
        for (Mob m : run.mobs) if (!m.isRemoved()) m.discard();
        run.mobs.clear();
    }

    private static void cleanup(Run run) {
        killMobs(run);
        if (run.boss != null && !run.boss.isRemoved() && run.boss.isAlive()) run.boss.discard();
        run.bar.removeAllPlayers();
    }

    /** In der Instanz gefallen (Instances holt den Spieler selbst heraus). */
    public static void onFall(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run == null) return;
        cleanup(run);
        if (run.finishAt >= 0) return;
        if (run.kind == Kind.PENALTY) {
            // Fair: Wer faellt, hat die Strafe trotzdem erlitten.
            Store.get(p).penaltyPending = false;
            Tasks.later(40, () -> Msg.sys(p, "Du bist in der Strafzone gefallen. Die Strafe gilt als verbüßt."));
        } else {
            SysData.get(p).trialCooldownUntil = Tasks.tick + 20 * 300;
            Tasks.later(40, () -> Msg.sys(p, "Du bist in der Prüfung gefallen. In 5 Minuten darfst du es erneut versuchen."));
        }
    }

    /** Ausloggen: Arena aufraeumen. Eine offene Strafe bleibt faellig. */
    public static void onDisconnect(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run != null) cleanup(run);
    }

    /** Admin: Strafzone als verbuesst werten bzw. Pruefung als bestanden. Liefert die Antwort. */
    public static String release(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null || run.finishAt >= 0) {
            PlayerData d = Store.get(p);
            if (!d.penaltyPending) return p.getGameProfile().name() + " ist weder in der Strafzone noch in einer Prüfung.";
            d.penaltyPending = false;
            return "Offene Strafe von " + p.getGameProfile().name() + " erlassen.";
        }
        if (run.kind == Kind.PENALTY) { finishPenalty(p, run); return "Strafzone für " + p.getGameProfile().name() + " beendet."; }
        finishTrial(p, run, true);
        return "Prüfung für " + p.getGameProfile().name() + " bestanden.";
    }

    /** Admin oder Abschaltung. */
    public static void stopAll() {
        for (Run r : RUNS.values()) cleanup(r);
        RUNS.clear();
    }
}
