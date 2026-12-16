package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Kisten;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Die Pruefungen: eine Kette zufaelliger Raeume, am Ende der Pruefungsherr.
 * Nach jedem Raum wartet die Waagekammer mit einem Angebot: Goldblock nehmen
 * und gehen, Redstone weiter um mehr. Wer faellt, verliert alles, was er
 * nicht genommen hat. Jeder Raum bringt Ruhm, Ruhm oeffnet die Stufen.
 */
final class Pruefung extends PfadSpecial {

    enum Art {
        GEMETZEL("Gemetzel", "Besiegt alle Wellen.", "Gemetzel: Welle um Welle, bis keiner mehr steht."),
        WAECHTER("Wächter", "Ein Wächter versperrt den Weg.", "Wächter: ein starker Gegner, der Rest ist Beiwerk."),
        AUSHARREN("Ausharren", "Überlebt 30 Sekunden.", "Ausharren: der Boden glüht auf, wo es zuerst flackert. Bleibt in Bewegung."),
        ZIELE("Zielscheiben", "Trefft die leuchtende Scheibe.", "Zielscheiben: schlag auf die leuchtende Scheibe an der Wand, bevor sie wechselt."),
        STEGE("Stege", "Springt über den Abgrund.", "Stege: über den Abgrund springen. Rissige Stege brechen kurz nach dem Betreten."),
        KREIS("Lichtkreis", "Haltet euch im wandernden Licht.", "Lichtkreis: steht im Kreis aus Licht, dann füllt er sich. Er wandert."),
        HERR("Prüfungsherr", "Der letzte Raum.", "Der Prüfungsherr: besiegt ihn, dann ist die Prüfung bestanden.");

        final String title, text, hint;
        Art(String t, String x, String h) { title = t; text = x; hint = h; }
    }

    static final int L = 24, W = 9, H = 8, VEST = 9, SEG = L + VEST;

    final int tier, count;
    final List<Art> arts = new ArrayList<>();
    int cur = -1;
    final Pack mobs = new Pack();
    final Set<UUID> banked = new HashSet<>(), onward = new HashSet<>();

    // Raumzustand (immer nur einer laeuft)
    int waves;
    long nextAt, until;
    final List<BlockPos> targets = new ArrayList<>();
    private final Map<BlockPos, BlockState> saved = new HashMap<>();
    int active = -1, hits, need;
    long switchAt;
    Vec3 ring;
    double prog;
    final List<Hot> hot = new ArrayList<>();
    final Map<Integer, List<BlockPos>> brittle = new HashMap<>();
    final Map<BlockPos, Long> crumble = new HashMap<>(), restore = new HashMap<>();

    static final class Hot { final BlockPos b; final BlockState was; final long at; boolean on; Hot(BlockPos b, BlockState w, long at) { this.b = b; was = w; this.at = at; } }

    Pruefung(Instance in) {
        super(in);
        tier = Math.max(0, Math.min(Pruefungen.NAME.length - 1, in.gate.trial - 1));
        List<Art> force = Pruefungen.FORCE;
        Pruefungen.FORCE = null;
        if (force != null && !force.isEmpty()) arts.addAll(force);
        else {
            int n = in.gate.trialRooms > 0 ? in.gate.trialRooms : Pruefungen.ROOMS[tier];
            Art[] pool = {Art.GEMETZEL, Art.WAECHTER, Art.AUSHARREN, Art.ZIELE, Art.STEGE, Art.KREIS};
            Art last = null;
            for (int k = 0; k < n - 1; k++) {
                Art a;
                do a = pool[r.nextInt(pool.length)]; while (a == last);
                arts.add(a);
                last = a;
            }
            arts.add(Art.HERR);
        }
        count = arts.size();
    }

    int zR(int k) { return z0 + 14 + k * SEG; }
    BlockPos bankPos(int k) { return new BlockPos(cx - 3, y + 1, zR(k) + L + 4); }
    BlockPos onPos(int k) { return new BlockPos(cx + 3, y + 1, zR(k) + L + 4); }
    Art art() { return cur >= 0 && cur < count ? arts.get(cur) : null; }
    ChatFormatting color() { return Pruefungen.COLOR[tier]; }

    // ── Bau ─────────────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> {
            room(z0, zR(0), 7, H, p::floor, () -> p.wall().defaultBlockState(), () -> th.wall.defaultBlockState());
            lights(z0, zR(0), H - 2, 4);
            door(zR(0), true, th.accent);
            // Tafel der Stufe: zwei Saeulen mit Licht
            for (int dx : new int[]{-5, 5}) { for (int k = 1; k <= 3; k++) p.set(cx + dx, y + k, z0 + 6, th.accent); p.set(cx + dx, y + 4, z0 + 6, th.light); }
        });
        for (int k = 0; k < count; k++) {
            int kk = k;
            jobs.add(() -> buildRoom(kk));
        }
    }

    private void buildRoom(int k) {
        int za = zR(k), zb = za + L;
        Art a = arts.get(k);
        room(za, zb, W, H, p::floor, () -> p.wall().defaultBlockState(), () -> th.wall.defaultBlockState());
        lights(za, zb, H - 2, 4);
        for (int dx : new int[]{-W + 2, W - 2}) for (int z = za + 3; z < zb - 1; z += 6) p.light(cx + dx, y + H - 2, z, 15);
        if (a == Art.STEGE) {
            for (int z = za + 4; z <= zb - 5; z++) for (int dx = -W + 1; dx <= W - 1; dx++) p.set(cx + dx, y, z, Blocks.AIR);
            List<BlockPos> weak = new ArrayList<>();
            int x = 0;
            boolean prevWeak = false;
            for (int z = za + 5; z + 1 <= zb - 6; z += 4) {
                x = Math.max(-W + 2, Math.min(W - 3, x + r.nextInt(5) - 2));
                boolean w = !prevWeak && r.nextInt(3) == 0;
                prevWeak = w;
                Block b = w ? Blocks.CRACKED_STONE_BRICKS : th.floor;
                for (int ix = 0; ix < 2; ix++) for (int iz = 0; iz < 2; iz++) p.set(cx + x + ix, y, z + iz, b);
                if (w) weak.add(new BlockPos(cx + x, y, z));
            }
            brittle.put(k, weak);
        }
        if (a == Art.HERR) for (int dx : new int[]{-W + 1, W - 1}) for (int z = za + 4; z < zb - 2; z += 5) {
            for (int h = 1; h <= 4; h++) p.set(cx + dx, y + h, z, th.accent);
            p.set(cx + dx, y + 5, z, th.light);
        }
        door(za + L, true, th.accent);
        if (k < count - 1) {
            // Waagekammer: links Gold (nehmen), rechts Redstone (weiter)
            room(zb, zR(k + 1), 5, 6, () -> Blocks.POLISHED_DEEPSLATE, () -> Blocks.DEEPSLATE_TILES.defaultBlockState(), () -> Blocks.DEEPSLATE_TILES.defaultBlockState());
            p.light(cx, y + 4, zb + 4, 15);
            BlockPos g = bankPos(k), w = onPos(k);
            p.set(g.below(), Blocks.CHISELED_DEEPSLATE);
            p.set(g, Blocks.GOLD_BLOCK);
            p.set(g.above(), Blocks.END_ROD);
            p.set(w.below(), Blocks.CHISELED_DEEPSLATE);
            p.set(w, Blocks.REDSTONE_BLOCK);
            p.set(w.above(), Blocks.REDSTONE_TORCH);
        }
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, z0 + 3.5); }

    @Override
    Vec3 back(ServerPlayer q) {
        if (step <= 0 || cur < 0) return start();
        if (step == 3) return new Vec3(cx + 0.5, y + 1, zR(cur) + L + 2.5);
        return new Vec3(cx + 0.5, y + 1, zR(cur) + 2.5);
    }

    @Override
    String info() {
        String head = "Prüfung: " + Pruefungen.NAME[tier];
        if (step == 0 || cur < 0) return head + ", Vorraum";
        if (step == 3) return head + ", Waagekammer nach Raum " + (cur + 1);
        return head + ", Raum " + (cur + 1) + "/" + count + ": " + arts.get(cur).title;
    }

    @Override
    String hint(int s) {
        return switch (s) {
            case 0 -> "Prüfung: Raum um Raum. Nach jedem wartet die Waagekammer: Goldblock = Angebot nehmen und gehen, Redstone = weiter. Wer fällt, verliert alles Ungenommene.";
            case 2 -> art() != null ? art().hint : null;
            case 3 -> "Waagekammer: Goldblock nehmen und gehen, Redstone weiter. Nach 20 Sekunden geht es von selbst weiter.";
            default -> null;
        };
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        switch (step) {
            case 0 -> {
                if (dockReady(inside, "PRÜFUNG: " + Pruefungen.NAME[tier].toUpperCase(), color(), count + " Räume, nach jedem darfst du gehen.", z0 + 2)) {
                    cur = 0;
                    door(zR(0), false, Blocks.AIR);
                    sound(inside, SoundEvents.IRON_DOOR_OPEN, 1f, 0.6f);
                    next(1);
                }
            }
            case 1 -> { if (inside.stream().anyMatch(q -> q.getZ() > zR(cur) + 2) || Tasks.tick - stepAt > 600) begin(inside); }
            case 2 -> run(inside);
            case 3 -> waage(inside);
            default -> {}
        }
        tickBrittle(inside);
        hints(inside);
    }

    private void begin(List<ServerPlayer> inside) {
        Vec3 at = new Vec3(cx + 0.5, y + 1, zR(cur) + 3.5);
        for (ServerPlayer q : inside) if (q.getZ() < zR(cur) + 1.5) q.teleportTo(l, at.x, at.y, at.z, Set.of(), 0f, 0f, true);
        door(zR(cur), true, th.accent);
        Art a = art();
        title(inside, "RAUM " + (cur + 1) + " VON " + count, color(), a.title + ": " + a.text);
        sound(inside, SoundEvents.TRIAL_SPAWNER_OPEN_SHUTTER, 1f, 0.8f);
        long t = Tasks.tick;
        switch (a) {
            case GEMETZEL -> { waves = 2 + (tier >= 3 ? 1 : 0); nextAt = t + 30; }
            case WAECHTER -> {
                mobs.add(spawn(elite(), center(), 2.0 + 0.4 * tier, 1.35));
                if (tier >= 2) for (int k = 0; k < 2; k++) mobs.add(spawn(mob(), somewhere(), 1, 1));
            }
            case AUSHARREN -> { until = t + 600; nextAt = t + 40; }
            case ZIELE -> { need = 6 + tier / 2; hits = 0; until = t + 600 + 60L * tier; nextAt = t + 120; placeTargets(); }
            case STEGE -> {}
            case KREIS -> { prog = 0; ring = center(); switchAt = t + ringTime(); nextAt = t + 60; }
            case HERR -> { spawnBoss(); nextAt = t + 300; }
        }
        next(2);
    }

    private void run(List<ServerPlayer> inside) {
        long t = Tasks.tick;
        Art a = art();
        boolean done = switch (a) {
            case GEMETZEL -> {
                int left = mobs.update();
                if (left > 0) { if (age % 20 == 0) bar(inside, Msg.t("Gemetzel: noch " + left + " Gegner, " + waves + " Wellen danach", color())); yield false; }
                if (waves <= 0) yield true;
                if (nextAt < 0) nextAt = t + 40;
                if (t >= nextAt) { spawnWave(); waves--; nextAt = -1; }
                yield false;
            }
            case WAECHTER -> {
                int left = mobs.update();
                if (age % 20 == 0) bar(inside, Msg.t("Wächter: noch " + left + " Gegner", color()));
                yield left == 0 && t - stepAt > 20;
            }
            case AUSHARREN -> {
                if (t >= nextAt && mobs.update() < cap()) {
                    nextAt = t + 50 - 4L * tier;
                    for (int k = 0; k < 1 + players() / 2; k++) mobs.add(spawn(mob(), near(inside), 1, 1));
                }
                tickHot(inside);
                if (age % 20 == 0) bar(inside, Msg.t("Ausharren: " + Math.max(0, (until - t) / 20) + " s", color()));
                yield t >= until;
            }
            case ZIELE -> {
                if (t >= switchAt) light(-1);
                if (t >= nextAt && mobs.update() < cap()) { nextAt = t + 100; mobs.add(spawn(mob(), somewhere(), 1, 1)); }
                if (age % 5 == 0 && active >= 0) {
                    Vec3 c = Vec3.atCenterOf(targets.get(active));
                    l.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 4, 0.4, 0.4, 0.4, 0.01);
                }
                if (t >= until) {
                    hits = 0;
                    until = t + 600 + 60L * tier;
                    title(inside, "ZU LANGSAM", ChatFormatting.RED, "Von vorn. Und sie kommen.");
                    for (int k = 0; k < 2 + players(); k++) mobs.add(spawn(mob(), somewhere(), 1, 1));
                }
                if (age % 20 == 0) bar(inside, Msg.t("Zielscheiben: " + hits + "/" + need + "  (" + Math.max(0, (until - t) / 20) + " s)", color()));
                yield hits >= need;
            }
            case STEGE -> {
                int end = zR(cur) + L - 3;
                if (age % 20 == 0) bar(inside, Msg.t("Stege: alle ans andere Ende (" + inside.stream().filter(q -> q.getZ() >= end).count() + "/" + inside.size() + ")", color()));
                yield inside.stream().allMatch(q -> q.getZ() >= end && q.getY() > y - 0.5);
            }
            case KREIS -> {
                if (t >= switchAt) { ring = somewhere(); switchAt = t + ringTime(); sound(inside, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f); }
                int on = 0;
                for (ServerPlayer q : inside) if (flat(q.position(), ring) < 3.2 && Math.abs(q.getY() - y - 1) < 2.5) on++;
                if (on > 0) prog = Math.min(100, prog + (0.36 + 0.14 * (on - 1)) / (1 + 0.1 * tier));
                if (age % 4 == 0) for (int k = 0; k < 18; k++) {
                    double ang = Math.PI * 2 * k / 18 + age * 0.05;
                    l.sendParticles(ParticleTypes.END_ROD, ring.x + Math.cos(ang) * 3.2, y + 1.15, ring.z + Math.sin(ang) * 3.2, 1, 0, 0, 0, 0);
                }
                if (t >= nextAt && mobs.update() < cap()) { nextAt = t + 70 - 5L * tier; mobs.add(spawn(mob(), somewhere(), 1, 1)); }
                if (age % 10 == 0) bar(inside, Msg.t("Lichtkreis: " + (int) prog + " %" + (on == 0 ? "  (niemand im Licht)" : ""), color()));
                yield prog >= 100;
            }
            case HERR -> {
                if (t >= nextAt && mobs.update() < cap()) { nextAt = t + 300 - 20L * tier; for (int k = 0; k < 1 + players() / 2; k++) mobs.add(spawn(mob(), somewhere(), 1, 1)); }
                yield bossDown(this::spawnBoss);
            }
        };
        if (done) roomDone(inside);
    }

    private void roomDone(List<ServerPlayer> inside) {
        clearRoom();
        int k = cur + 1;
        sound(inside, SoundEvents.TRIAL_SPAWNER_EJECT_ITEM, 1f, 0.9f);
        xp(inside, 40 + 12 * tier, "Prüfungsraum");
        for (ServerPlayer q : inside) {
            Pruefungen.fame(q, tier + 1);
            Store.get(q).trialBest.merge("pruefung:" + tier, k, Math::max);
        }
        if (cur == count - 1) {
            title(inside, "PRÜFUNG BESTANDEN", ChatFormatting.GOLD, Pruefungen.NAME[tier]);
            for (ServerPlayer q : inside) bank(q, true);
            next(4);
            in.finish(new BlockPos(cx, y + 1, zR(cur) + L / 2));
            return;
        }
        door(zR(cur) + L, false, Blocks.AIR);
        onward.clear();
        String now = Pruefungen.text(Pruefungen.offer(tier, k, false)), then = Pruefungen.text(Pruefungen.offer(tier, k + 1, false));
        title(inside, "RAUM GESCHAFFT", ChatFormatting.GOLD, "Angebot: " + now);
        for (ServerPlayer q : inside) Msg.sys(q, Component.empty()
                .append(Msg.t("Angebot nach Raum " + k + ": ", ChatFormatting.GRAY)).append(Msg.t(now, ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Msg.t(k + 1 < count ? "  |  nach dem nächsten: " + then : "  |  ganz geschafft: " + Pruefungen.text(Pruefungen.offer(tier, count, true)), ChatFormatting.DARK_GRAY)));
        next(3);
    }

    private void waage(List<ServerPlayer> inside) {
        long left = stepAt + 400 - Tasks.tick;
        boolean all = inside.stream().allMatch(q -> onward.contains(q.getUUID()));
        if (age % 20 == 0) bar(inside, Component.empty().append(Msg.t("Gold: nehmen", ChatFormatting.GOLD, ChatFormatting.BOLD)).append(Msg.t("   ", ChatFormatting.GRAY))
                .append(Msg.t("Redstone: weiter", ChatFormatting.RED, ChatFormatting.BOLD)).append(Msg.t("   (" + Math.max(0, left / 20) + " s)", ChatFormatting.GRAY)));
        if (left > 0 && !all) return;
        cur++;
        onward.clear();
        door(zR(cur), false, Blocks.AIR);
        sound(inside, SoundEvents.IRON_DOOR_OPEN, 1f, 0.6f);
        next(1);
    }

    /** Angebot nehmen. full = ganze Pruefung geschafft (dann bleibt man fuer die Siegerkiste). */
    void bank(ServerPlayer q, boolean full) {
        if (!banked.add(q.getUUID())) return;
        int k = full ? count : cur + 1;
        List<Kisten.Tier> got = Pruefungen.offer(tier, k, full);
        for (Kisten.Tier t : got) give(q, Kisten.of(t));
        PlayerData d = Store.get(q);
        if (full) {
            d.trialBest.merge("pruefung_sieg:" + tier, 1, Integer::sum);
            Pruefungen.fame(q, 5 * (tier + 1));
            if (tier >= 3) Msg.broadcast(l.getServer(), Msg.t(q.getGameProfile().name() + " hat die Prüfung " + Pruefungen.NAME[tier] + " bestanden.", color(), ChatFormatting.BOLD));
        }
        Msg.sys(q, Component.empty().append(Msg.t(full ? "Prüfung bestanden: " : "Angebot genommen: ", ChatFormatting.GOLD)).append(Msg.t(Pruefungen.text(got), ChatFormatting.YELLOW, ChatFormatting.BOLD)));
        Msg.privateSound(q, SoundEvents.PLAYER_LEVELUP, 1f, 1.2f);
        if (!full) {
            in.leave(q, true);
            Dungeons.cooldown(q);
        }
    }

    private static void give(ServerPlayer q, ItemStack s) {
        if (!q.getInventory().add(s) && !s.isEmpty()) dev.awakened.server.core.Collect.add(q.getUUID(), List.of(s));
    }

    @Override
    public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        if (step == 3) {
            if (close(pos, bankPos(cur))) { bank(q, false); return true; }
            if (close(pos, onPos(cur))) {
                if (onward.add(q.getUUID())) {
                    Msg.actionbar(q, Msg.t("Du gehst weiter.", ChatFormatting.RED, ChatFormatting.BOLD));
                    Msg.privateSound(q, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.6f);
                }
                return true;
            }
            return false;
        }
        if (step == 2 && art() == Art.ZIELE && active >= 0) {
            int i = targets.indexOf(pos);
            if (i < 0) return false;
            if (i == active) {
                hits++;
                Effects.burst(l, Vec3.atCenterOf(pos), ParticleTypes.CRIT, 14, 0.3, 0.2);
                Msg.privateSound(q, SoundEvents.ARROW_HIT_PLAYER, 1f, 0.8f + hits * 0.08f);
                light(i);
            } else Msg.privateSound(q, SoundEvents.VILLAGER_NO, 0.5f, 1f);
            return true;
        }
        return false;
    }

    private static boolean close(BlockPos a, BlockPos b) { return a.getX() == b.getX() && a.getZ() == b.getZ() && a.getY() >= b.getY() - 1 && a.getY() <= b.getY() + 1; }

    // ── Raeume im Einzelnen ─────────────────────────────────────────────

    private int cap() { return 5 + 2 * players() + tier; }
    private long ringTime() { return Math.max(100, 180 - 12L * tier); }
    private Vec3 center() { return new Vec3(cx + 0.5, y + 1, zR(cur) + L / 2 + 0.5); }
    private Vec3 somewhere() { return new Vec3(cx + r.nextInt(2 * W - 5) - (W - 3) + 0.5, y + 1, zR(cur) + 4 + r.nextInt(L - 7) + 0.5); }

    private Vec3 near(List<ServerPlayer> inside) {
        ServerPlayer q = inside.get(r.nextInt(inside.size()));
        double x = Math.max(cx - W + 2, Math.min(cx + W - 2, q.getX() + r.nextInt(9) - 4));
        double z = Math.max(zR(cur) + 2, Math.min(zR(cur) + L - 2, q.getZ() + r.nextInt(9) - 4));
        return new Vec3(Math.floor(x) + 0.5, y + 1, Math.floor(z) + 0.5);
    }

    private void spawnWave() {
        int n = Math.max(3, few(3 + tier));
        for (int k = 0; k < n; k++) mobs.add(spawn(mob(), somewhere(), 1, 1));
        if (tier >= 2 && waves == 1) mobs.add(spawn(elite(), center(), 1.2, 1.15));
    }

    private void spawnBoss() {
        Mob m = spawn(th.boss, center(), 1.0 + 0.3 * tier, 1);
        if (m == null) m = spawn(elite(), center(), 3 + tier, 1.6);
        if (m != null) {
            boss = m.getUUID();
            m.setCustomName(Msg.t("Prüfungsherr", color(), ChatFormatting.BOLD));
        }
    }

    private void placeTargets() {
        targets.clear();
        Set<Long> used = new HashSet<>();
        while (targets.size() < 8) {
            int side = targets.size() % 2 == 0 ? -W : W;
            int z = zR(cur) + 3 + r.nextInt(L - 5), h = 2 + r.nextInt(3);
            BlockPos b = new BlockPos(cx + side, y + h, z);
            if (!used.add(b.asLong())) continue;
            saved.put(b, l.getBlockState(b));
            p.live(b, Blocks.TARGET.defaultBlockState());
            targets.add(b);
        }
        light(-1);
    }

    /** Neue Scheibe leuchten lassen (nicht dieselbe wie skip). */
    private void light(int skip) {
        if (targets.isEmpty()) return;
        if (active >= 0) p.live(targets.get(active), Blocks.TARGET.defaultBlockState());
        int n;
        do n = r.nextInt(targets.size()); while (targets.size() > 1 && (n == skip || n == active));
        active = n;
        p.live(targets.get(n), Blocks.SHROOMLIGHT.defaultBlockState());
        switchAt = Tasks.tick + Math.max(30, 70 - 7L * tier);
    }

    private void tickHot(List<ServerPlayer> inside) {
        long t = Tasks.tick;
        if (age % 25 == 0) for (int k = 0; k < 2 + tier / 2; k++) {
            Vec3 v = near(inside);
            BlockPos b = BlockPos.containing(v.x, y, v.z);
            if (hot.stream().anyMatch(h -> h.b.equals(b))) continue;
            BlockState s = l.getBlockState(b);
            if (s.isAir() || s.is(Blocks.MAGMA_BLOCK)) continue;
            hot.add(new Hot(b, s, t));
        }
        hot.removeIf(h -> {
            if (!h.on && t - h.at >= 30) { h.on = true; p.live(h.b, Blocks.MAGMA_BLOCK.defaultBlockState()); }
            if (!h.on && age % 5 == 0) l.sendParticles(ParticleTypes.FLAME, h.b.getX() + 0.5, y + 1.05, h.b.getZ() + 0.5, 3, 0.3, 0, 0.3, 0.01);
            if (h.on && t - h.at >= 110) { p.live(h.b, h.was); return true; }
            return false;
        });
        if (age % 10 == 0) for (ServerPlayer q : inside) if (on(q, Blocks.MAGMA_BLOCK) && !q.isCreative()) hurt(q, 1.5 + 0.5 * tier);
    }

    private void tickBrittle(List<ServerPlayer> inside) {
        long t = Tasks.tick;
        if (cur >= 0 && art() == Art.STEGE && step == 2) {
            for (BlockPos b : brittle.getOrDefault(cur, List.of())) {
                if (crumble.containsKey(b) || restore.containsKey(b)) continue;
                for (ServerPlayer q : inside) {
                    BlockPos at = q.blockPosition().below();
                    if (at.getY() == y && at.getX() >= b.getX() && at.getX() <= b.getX() + 1 && at.getZ() >= b.getZ() && at.getZ() <= b.getZ() + 1) { crumble.put(b, t + 14); break; }
                }
            }
        }
        crumble.entrySet().removeIf(e -> {
            if (t < e.getValue()) { if (age % 3 == 0) l.sendParticles(ParticleTypes.SMOKE, e.getKey().getX() + 1, y + 1, e.getKey().getZ() + 1, 3, 0.5, 0.05, 0.5, 0.01); return false; }
            pad(e.getKey(), Blocks.AIR);
            restore.put(e.getKey(), t + 100);
            return true;
        });
        restore.entrySet().removeIf(e -> { if (t < e.getValue()) return false; pad(e.getKey(), Blocks.CRACKED_STONE_BRICKS); return true; });
    }

    private void pad(BlockPos b, Block s) { for (int ix = 0; ix < 2; ix++) for (int iz = 0; iz < 2; iz++) p.live(b.offset(ix, 0, iz), s.defaultBlockState()); }

    /** Raum aufraeumen: Gegner weg, Boden und Scheiben zurueck. */
    private void clearRoom() {
        for (UUID id : new ArrayList<>(mobs.alive)) { Entity e = l.getEntity(id); if (e != null) e.discard(); Dungeons.DEAD.remove(id); }
        mobs.alive.clear();
        Mob b = boss();
        if (b != null && b.isAlive()) b.discard();
        for (Hot h : hot) p.live(h.b, h.was);
        hot.clear();
        if (active >= 0 && active < targets.size()) p.live(targets.get(active), Blocks.TARGET.defaultBlockState());
        for (BlockPos t : targets) { BlockState s = saved.remove(t); if (s != null) p.live(t, s); }
        targets.clear();
        active = -1;
        for (BlockPos c : crumble.keySet()) pad(c, Blocks.CRACKED_STONE_BRICKS);
        for (BlockPos c : restore.keySet()) pad(c, Blocks.CRACKED_STONE_BRICKS);
        crumble.clear();
        restore.clear();
    }

    // ── Admin ───────────────────────────────────────────────────────────

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        switch (step) {
            case 0 -> { stepAt = Tasks.tick - 400; return "Tor geöffnet."; }
            case 1 -> { begin(inside); return "Raum " + (cur + 1) + " gestartet."; }
            case 2 -> { roomDone(inside); return "Raum " + cur + " geschafft."; }
            case 3 -> { stepAt = Tasks.tick - 400; return "Weiter zum nächsten Raum."; }
            default -> { return null; }
        }
    }

    @Override String adminSolve(ServerPlayer target, List<ServerPlayer> inside) { return step == 2 ? adminSkip(target, inside) : null; }

    @Override void close() { clearRoom(); }
    @Override int span() { return 460; }
    @Override int minutes() { return 45; }
}
