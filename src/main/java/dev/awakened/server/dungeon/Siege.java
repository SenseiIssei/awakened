package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Belagerung: eine Festungsmauer mit einem Tor, davor ein halbrundes Feld mit
 * mehreren Heerstrassen. Wellen stuermen Barrikaden und Tor, Rammen und
 * Belagerungstuerme kommen dazu. Ballisten, Oel und Alarmfeuer helfen. Faellt
 * das Tor, ist alles verloren; zuletzt kommt der Boss selbst.
 */
final class Siege extends Special implements Werkzeug.Touch {
    private static final int R = 48, H = 10, YARD = 34, YW = 27, BAR = 25;

    /** Barrikade quer ueber eine Strasse. */
    final class Barricade {
        final int lane;
        final Vec3 c;
        final List<BlockPos> blocks = new ArrayList<>();
        BlockPos post;
        int hp;

        Barricade(int lane) { this.lane = lane; c = road(lane, BAR); }

        void build() {
            double a = angle(lane);
            post = BlockPos.containing(c);
            for (int w = -7; w <= 7; w++) for (int h = 1; h <= 2; h++) {
                int x = cx + (int) Math.round(Math.cos(a) * BAR - Math.sin(a) * w), z = wz + (int) Math.round(Math.sin(a) * BAR + Math.cos(a) * w);
                BlockPos b = new BlockPos(x, y + h, z);
                if (!b.equals(post) && !b.equals(post.above()) && !blocks.contains(b)) blocks.add(b);
            }
            for (int h = 0; h < 2; h++) p.set(post.above(h), Blocks.STRIPPED_DARK_OAK_LOG);
            p.set(post.above(2), th.light);
            hp = maxBar;
            show();
        }

        void show() {
            int n = hp <= 0 ? 0 : Math.max(2, (int) Math.ceil(blocks.size() * hp / (double) maxBar));
            for (int i = 0; i < blocks.size(); i++) {
                BlockState want = (i >= n ? Blocks.AIR : i % 5 == 0 ? th.wallAlt : blocks.get(i).getY() == y + 2 ? Blocks.DARK_OAK_FENCE : Blocks.DARK_OAK_LOG).defaultBlockState();
                if (l.getBlockState(blocks.get(i)) != want) p.live(blocks.get(i), want);
            }
        }

        void damage(int d) {
            if (hp <= 0) return;
            hp = Math.max(0, hp - d);
            l.playSound(null, post, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.5f, 0.8f + r.nextFloat() * 0.3f);
            if (hp == 0) { Effects.burst(l, c.add(0, 1, 0), ParticleTypes.EXPLOSION, 6, 2, 0); l.playSound(null, post, SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 2f, 0.6f); }
            show();
        }

        boolean at(BlockPos b) { return blocks.contains(b) || b.getX() == post.getX() && b.getZ() == post.getZ() && b.getY() >= post.getY() && b.getY() <= post.getY() + 2; }
    }

    /** Ramme oder Belagerungsturm: wird von einem starken Gegner geschoben. */
    final class Engine {
        final boolean tower;
        final int lane, side;
        final Mob carrier;
        final Werkzeug.Model model = new Werkzeug.Model();
        Vec3 at;
        float yaw;
        boolean docked;
        int left;
        long nextDrop;

        Engine(boolean tower, int lane, Mob carrier) {
            this.tower = tower;
            this.lane = lane;
            this.carrier = carrier;
            side = r.nextBoolean() ? 1 : -1;
            left = 5 + tier();
            at = carrier.position();
            if (tower) {
                model.box(Blocks.DARK_OAK_PLANKS, 0, 0.6, 0, 3.4, 0.5, 3.4);
                for (int k = 0; k < 4; k++) model.box(k % 2 == 0 ? Blocks.SPRUCE_LOG : Blocks.DARK_OAK_LOG, k < 2 ? -1.4 : 1.4, 1, k % 2 == 0 ? -1.4 : 1.4, 0.5, 9, 0.5);
                for (int k = 1; k <= 3; k++) model.box(Blocks.DARK_OAK_PLANKS, 0, 1 + k * 2.8, 0, 3.4, 0.4, 3.4);
                model.box(th.wallAlt, 0, 2, 1.5, 3, 6.5, 0.4).box(th.accent, 0, 10, 0, 0.5, 2.2, 0.5);
            } else {
                model.box(Blocks.STRIPPED_DARK_OAK_LOG, 0, 1.1, 1.2, 1, 1, 5).box(Blocks.IRON_BLOCK, 0, 0.95, 3.9, 1.3, 1.3, 1);
                model.box(Blocks.DARK_OAK_PLANKS, 0, 2.7, 0, 3, 0.3, 4.4).box(th.accent, 0, 3, 0, 1.6, 0.3, 4.4);
                for (int k = 0; k < 4; k++) model.box(Blocks.SPRUCE_LOG, k < 2 ? -1.2 : 1.2, 0.5, k % 2 == 0 ? -1.8 : 1.8, 0.3, 2.3, 0.3);
            }
            for (int k = 0; k < 4; k++) model.wheel(Blocks.SPRUCE_LOG, k < 2 ? -1.6 : 1.6, 0.6, k % 2 == 0 ? -1.4 : 1.4, 1.2);
        }

        Vec3 goal() { return tower ? new Vec3(cx + 0.5 + side * 21, y + 1, wz - 2.5) : new Vec3(cx + 0.5, y + 1, wz - 2); }
    }

    final int cx, wz, y, waves, lanes, maxBar;
    private final Scene scene;
    final List<Barricade> bars = new ArrayList<>();
    final List<BlockPos> ballistas = new ArrayList<>();
    private final Map<BlockPos, Long> loaded = new HashMap<>();
    final List<BlockPos> benches = new ArrayList<>();
    private final List<BlockPos> gateBlocks = new ArrayList<>();
    BlockPos oil, alarm;
    private long oilAt, alarmAt;
    final List<Engine> engines = new ArrayList<>();
    final Werkzeug.Troop foes = new Werkzeug.Troop(this);
    private final Map<UUID, Integer> laneOf = new HashMap<>();
    private final Map<UUID, Long> click = new HashMap<>();
    private final Deque<String> queue = new ArrayDeque<>();
    int wave, planned, material;
    double gate, gateMax;
    private long nextAt = -1;
    private boolean begun, over, bossPhase;
    private Werkzeug.Boss boss;
    private ServerBossEvent barEv;

    Siege(Instance in) {
        super(in);
        Werkzeug.init();
        scene = new Scene(p, th, r);
        cx = o.getX() + R + 22;
        wz = o.getZ() + R + 22;
        y = o.getY();
        waves = Math.min(13, 4 + tier() + (in.kind == Gate.Kind.RED ? 1 : 0));
        lanes = Math.min(5, 3 + tier() / 3);
        maxBar = 30 + 7 * tier();
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private double angle(int lane) { return Math.PI + Math.PI * (lane + 1) / (lanes + 1.0); }
    /** Punkt auf einer Heerstrasse, so weit vom Tor entfernt. */
    private Vec3 road(int lane, double d) { double a = angle(lane); return new Vec3(cx + 0.5 + Math.cos(a) * d, y + 1, wz + 0.5 + Math.sin(a) * d); }
    private boolean field(double x, double z) { double dx = x - cx, dz = z - wz; return dz < 0 && dx * dx + dz * dz <= R * R; }

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int x = (cx - R - 4) >> 4; x <= (cx + R + 4) >> 4; x++) for (int z = (wz - R - 4) >> 4; z <= (wz + YARD + 2) >> 4; z++) {
            int fx = x, fz = z;
            jobs.add(() -> l.getChunk(fx, fz));
        }
        for (int z0 = wz - R - 3; z0 <= wz + YARD; z0 += 3) { int zz = z0; jobs.add(() -> { for (int z = zz; z < zz + 3; z++) ground(z); }); }
        for (int x0 = -R - 2; x0 <= R + 2; x0 += 6) { int xx = x0; jobs.add(() -> { for (int x = xx; x < xx + 6 && x <= R + 2; x++) wallSlice(x); }); }
        for (int i = 0; i < 6; i++) { int k = i; jobs.add(() -> yard(k)); }
        for (int i = 0; i < lanes; i++) { int k = i; jobs.add(() -> portal(k)); }
        jobs.add(this::gatehouse);
        jobs.add(this::stairsAndLadders);
        jobs.add(this::defences);
        jobs.add(() -> { for (int i = 0; i < lanes; i++) { Barricade b = new Barricade(i); b.build(); bars.add(b); } });
        jobs.add(this::dressField);
        jobs.add(() -> {
            for (int i = 0; i < 12; i++) {
                double a = Math.PI + r.nextDouble() * Math.PI, d = R + 8 + r.nextInt(14);
                debris(new Vec3(cx + Math.cos(a) * d, y + 14 + r.nextInt(18), wz + Math.sin(a) * d), r.nextBoolean() ? th.wall : th.wallAlt, 1.5f + r.nextFloat() * 3);
            }
        });
    }

    private void ground(int z) {
        for (int x = cx - R - 4; x <= cx + R + 4; x++) {
            int dx = x - cx, dz = z - wz;
            double d = Math.sqrt(dx * dx + dz * dz);
            boolean inField = dz < 0 && d <= R, under = dz >= 0 && dz <= 4 && Math.abs(dx) <= R + 2, court = dz > 4 && Math.abs(dx) <= YW && dz <= YARD;
            if (inField || under || court) {
                boolean way = court && Math.abs(dx) <= 3;
                if (inField) for (int i = 0; i < lanes; i++) {
                    double a = angle(i), along = dx * Math.cos(a) + dz * Math.sin(a), off = Math.abs(-dx * Math.sin(a) + dz * Math.cos(a));
                    if (along > 0 && off < 2.6 + Math.sin(along * 0.4) * 0.5) way = true;
                }
                p.set(x, y, z, way ? (r.nextInt(5) == 0 ? th.wallAlt : th.floorAlt) : p.floor());
                p.set(x, y - 1, z, th.wall);
                if (Math.floorMod(dx, 8) == 0 && Math.floorMod(dz, 8) == 0) p.light(x, y + (inField ? 6 : 5), z, 14);
            } else if (dz < 0 && d <= R + 3) {
                // Felsrand, aussen immer hoeher
                int top = 12 + (int) Math.round((d - R) * 2 + 3 * Math.sin(Math.atan2(dz, dx) * 9) + r.nextInt(2));
                for (int h = 0; h <= top; h++) p.set(x, y + h, z, r.nextInt(40) == 0 ? th.light : p.wall());
            }
        }
    }

    private void wallSlice(int dx) {
        boolean tower = Math.floorMod(dx + 2, 16) < 5 && Math.abs(dx) > 10;
        for (int dz = 0; dz <= 4; dz++) {
            for (int h = 1; h <= H; h++) {
                boolean band = h == 4 || h == H;
                p.set(cx + dx, y + h, wz + dz, band ? th.wallAlt : p.wall());
            }
            if (dz == 0) { p.set(cx + dx, y + H + 1, wz, tower ? th.wallAlt : Math.floorMod(dx, 2) == 0 ? th.wall : Blocks.AIR); }
        }
        if (Math.floorMod(dx, 12) == 5) p.set(cx + dx, y + 6, wz, th.light);
        if (Math.floorMod(dx, 10) == 0) p.light(cx + dx, y + H + 3, wz + 2, 14);
    }

    private void yard(int part) {
        // Hofmauern und Rueckseite
        for (int dz = 5; dz <= YARD; dz++) {
            if (part != dz % 6) continue;
            for (int s : new int[]{-YW, YW}) for (int w = 0; w < 2; w++) for (int h = 0; h <= 9; h++) p.set(cx + s + Integer.signum(s) * w, y + h, wz + dz, h == 5 ? th.wallAlt : p.wall());
            if (dz % 5 == 0) for (int s : new int[]{-YW, YW}) p.set(cx + s, y + 4, wz + dz, th.light);
        }
        for (int dx = -YW - 1; dx <= YW + 1; dx++) if (Math.floorMod(dx, 6) == part) for (int h = 0; h <= 12; h++) p.set(cx + dx, y + h, wz + YARD, h == 5 || h == 11 ? th.wallAlt : Math.abs(dx) < 6 && h > 2 && h < 10 && dx % 2 == 0 ? th.light : p.wall());
        if (part == 5) {
            // Burgfried im Hof
            for (int s : new int[]{-16, 16}) { p.statue(cx + s, y, wz + YARD - 5, 0, -1); }
            for (int s : new int[]{-8, 8}) for (int dz = 12; dz <= 26; dz += 7) { p.pillar(cx + s, y + 1, y + 4, wz + dz, () -> th.wallAlt); p.set(cx + s, y + 5, wz + dz, th.light); }
        }
    }

    private void portal(int lane) {
        double a = angle(lane);
        for (int w = -4; w <= 4; w++) for (int h = 1; h <= 8; h++) for (int d = R - 2; d <= R + 3; d++) {
            int x = cx + (int) Math.round(Math.cos(a) * d - Math.sin(a) * w), z = wz + (int) Math.round(Math.sin(a) * d + Math.cos(a) * w);
            if (z >= wz) continue;
            boolean frame = Math.abs(w) == 4 || h == 8;
            p.set(x, y + h, z, frame ? th.wallAlt : d >= R ? Blocks.CONCRETE.pick(DyeColor.BLACK) : Blocks.AIR);
        }
        for (int d = 8; d < R - 4; d += 9) for (int s : new int[]{-4, 4}) {
            int x = cx + (int) Math.round(Math.cos(a) * d - Math.sin(a) * s), z = wz + (int) Math.round(Math.sin(a) * d + Math.cos(a) * s);
            if (z > wz - 6 || Math.abs(d - BAR) < 5) continue;
            p.set(x, y + 1, z, th.wallAlt);
            p.set(x, y + 2, z, th.light);
        }
    }

    private void gatehouse() {
        // Zwei Tortuerme
        for (int s : new int[]{-1, 1}) for (int a = 5; a <= 9; a++) for (int dz = -2; dz <= 6; dz++) for (int h = 1; h <= 17; h++) {
            boolean shell = a == 5 || a == 9 || dz == -2 || dz == 6 || h <= H || h == 17;
            boolean door = dz >= 1 && dz <= 3 && h > H && h <= H + 3;
            if (!shell) continue;
            p.set(cx + s * a, y + h, wz + dz, door ? Blocks.AIR : h == 17 && (a + dz) % 2 != 0 ? Blocks.AIR : h == 6 || h == 13 ? th.wallAlt : h == 9 && dz == -2 && a == 7 ? th.light : p.wall());
        }
        for (int dz = 0; dz <= 4; dz++) for (int dx = -3; dx <= 3; dx++) for (int h = 1; h <= 7; h++) {
            boolean leaf = dz == 1 || dz == 2;
            p.set(cx + dx, y + h, wz + dz, leaf ? plank(dx, h) : Blocks.AIR);
            if (leaf) gateBlocks.add(new BlockPos(cx + dx, y + h, wz + dz));
        }
        for (int dz = 0; dz <= 4; dz++) p.set(cx, y + 8, wz + dz, th.light);
        java.util.Collections.shuffle(gateBlocks, new java.util.Random(r.nextLong()));
    }

    private Block plank(int dx, int h) { return Math.abs(dx) == 3 || h == 7 || h == 4 ? Blocks.IRON_BLOCK : dx == 0 ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS; }

    private void stairsAndLadders() {
        Block st = scene.stairs();
        for (int s : new int[]{-1, 1}) {
            // Treppe im Hof hinauf zum Wehrgang
            for (int k = 1; k <= H; k++) for (int w = 5; w <= 7; w++) {
                int x = cx + s * (YW - k - 1);
                for (int h = 1; h < k; h++) p.set(x, y + h, wz + w, p.wall());
                p.set(x, y + k, wz + w, st.defaultBlockState().setValue(StairBlock.FACING, s > 0 ? Direction.WEST : Direction.EAST));
            }
            for (int x = YW - H - 4; x <= YW - H - 2; x++) for (int w = 5; w <= 7; w++) p.set(cx + s * x, y + H, wz + w, th.floorAlt);
            // Leiter vom Feld zurueck auf die Mauer
            for (int at : new int[]{16, 32}) {
                int x = cx + s * at;
                for (int h = 1; h <= H; h++) p.set(x, y + h, wz - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
                for (int w = -1; w <= 1; w++) p.set(x + w, y + H + 1, wz, Blocks.AIR);
                p.set(x, y + H, wz, th.light);
            }
        }
    }

    private void defences() {
        List<Integer> xs = new ArrayList<>(List.of(-13, 13));
        if (tier() >= 4) xs.addAll(List.of(-26, 26));
        for (int dx : xs) {
            BlockPos b = new BlockPos(cx + dx, y + H + 1, wz + 1);
            p.set(b, Blocks.STRIPPED_DARK_OAK_LOG);
            p.set(b.above(), Blocks.DISPENSER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
            p.set(b.above().west(), Blocks.DARK_OAK_FENCE);
            p.set(b.above().east(), Blocks.DARK_OAK_FENCE);
            p.set(b.north(), Blocks.AIR);
            ballistas.add(b.above());
        }
        oil = new BlockPos(cx, y + H + 1, wz + 1);
        p.set(oil, Blocks.LAVA_CAULDRON);
        p.set(oil.north(), Blocks.AIR);
        alarm = new BlockPos(cx - 2, y + H + 1, wz + 4);
        p.set(alarm, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        for (int s : new int[]{-5, 5}) {
            BlockPos b = new BlockPos(cx + s, y + 1, wz + 8);
            p.set(b, Blocks.SMITHING_TABLE);
            p.set(b.east(), Blocks.IRON_BLOCK);
            benches.add(b);
        }
    }

    /** Deckung im Feld, abseits der Strassen. */
    private void dressField() {
        int want = 16;
        for (int t = 0; t < 200 && want > 0; t++) {
            double a = Math.PI + r.nextDouble() * Math.PI, d = 10 + r.nextDouble() * (R - 18);
            int x = cx + (int) Math.round(Math.cos(a) * d), z = wz + (int) Math.round(Math.sin(a) * d);
            if (z > wz - 8 || Math.abs(d - BAR) < 4) continue;
            boolean free = true;
            for (int i = 0; i < lanes; i++) { double b = angle(i); if (Math.cos(a - b) > 0 && Math.abs(Math.sin(a - b)) * d < 6.5) free = false; }
            if (!free) continue;
            want--;
            switch (r.nextInt(3)) {
                case 0 -> { for (int k = -2; k <= 2; k++) for (int h = 1; h <= 1 + r.nextInt(3); h++) p.set(x + k, y + h, z, p.wall()); }
                case 1 -> { p.pillar(x, y + 1, y + 3 + r.nextInt(4), z, () -> th.wallAlt); p.set(x + 1, y + 1, z, p.wall()); p.set(x, y + 1, z + 1, p.wall()); }
                default -> { for (int k = 0; k < 9; k++) p.set(x + r.nextInt(4) - 2, y + 1, z + r.nextInt(4) - 2, r.nextBoolean() ? th.accent : th.wall); }
            }
        }
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, wz + 20.5); }
    @Override float startYaw() { return 180f; }
    @Override int span() { return 2 * R + 50; }
    @Override int minutes() { return 6 + waves * 3; }
    @Override int emptySeconds() { return 60; }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 10; }
    private int percent() { return gateMax <= 0 ? 100 : (int) Math.ceil(100 * gate / gateMax); }
    @Override String info() { return bossPhase ? "Endkampf, Tor " + percent() + "%" : "Welle " + wave + "/" + waves + ", Tor " + percent() + "%"; }

    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add(bossPhase ? "Endkampf" : "Welle " + wave + "/" + waves);
        out.add("Tor " + percent() + "%");
        if (!bossPhase && !foes.alive.isEmpty()) out.add(foes.alive.size() + queue.size() + " Gegner");
        out.add("Material " + material);
        return out;
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        double dx = e.getX() - cx - 0.5, dz = e.getZ() - wz;
        boolean high = e.getY() > y + 20 || e.getY() < y - 1;
        boolean ok = dz < 0.5 ? dx * dx + dz * dz <= (R + 0.5) * (R + 0.5) : dz <= 5 ? Math.abs(dx) <= R : Math.abs(dx) <= YW && dz <= YARD;
        return ok && !high ? null : road(laneOf.getOrDefault(e.getUUID(), 0), R - 6);
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (over) return;
        if (!begun) {
            begun = true;
            gateMax = gate = (240 + 48 * tier()) * (1 + 0.3 * (players() - 1));
            material = 10 + 2 * tier();
            barEv = new ServerBossEvent(UUID.randomUUID(), Component.literal("Tor"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
            nextAt = Tasks.tick + 300;
            title(inside, "HALTET DAS TOR", ChatFormatting.GOLD, "");
            sound(inside, SoundEvents.RAID_HORN.value(), 1f, 0.7f);
        }
        for (ServerPlayer q : inside) barEv.addPlayer(q);
        barEv.setProgress((float) Math.max(0, Math.min(1, gate / gateMax)));
        if (age % 20 == 0) {
            int pc = percent();
            barEv.setName(Msg.t("Tor " + pc + "%", pc > 50 ? ChatFormatting.GREEN : pc > 20 ? ChatFormatting.YELLOW : ChatFormatting.RED, ChatFormatting.BOLD));
            barEv.setColor(pc > 50 ? BossEvent.BossBarColor.GREEN : pc > 20 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
            holes();
        }
        hints();
        foes.update();
        drive(inside);
        engines(inside);
        if (gate <= 0) { lose(inside); return; }
        if (bossPhase) { bossTick(inside); return; }
        if (nextAt >= 0) {
            long left = nextAt - Tasks.tick;
            if (left > 0) { if (left % 20 == 0) bar(inside, Msg.t("Nächste Welle in " + left / 20, ChatFormatting.YELLOW)); return; }
            nextAt = -1;
            if (wave >= waves) { startBoss(inside); return; }
            startWave(inside);
        }
        if (!queue.isEmpty() && age % 8 == 0 && foes.alive.size() < 36) {
            int lane = r.nextInt(lanes);
            for (int i = 0; i < 2 + tier() / 4 && !queue.isEmpty(); i++) one(queue.poll(), lane);
        }
        if (foes.alive.isEmpty() && queue.isEmpty()) waveDone(inside);
    }

    /** Sichtbare Schaeden: je weniger Leben, desto mehr Loecher im Tor. */
    private void holes() {
        int broken = (int) Math.round(gateBlocks.size() * 0.75 * (1 - gate / gateMax));
        for (int i = 0; i < gateBlocks.size(); i++) {
            BlockPos b = gateBlocks.get(i);
            BlockState want = (i < broken ? Blocks.IRON_BARS : plank(b.getX() - cx, b.getY() - y)).defaultBlockState();
            if (!l.getBlockState(b).is(want.getBlock())) p.live(b, want);
        }
    }

    /** Bereite Geschuetze glimmen, so findet man sie ohne Worte. */
    private void hints() {
        if (age % 10 != 0) return;
        for (BlockPos b : ballistas) if (loaded.getOrDefault(b, 0L) <= Tasks.tick) l.sendParticles(ParticleTypes.CRIT, b.getX() + 0.5, b.getY() + 1.2, b.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.01);
        if (oilAt <= Tasks.tick) l.sendParticles(ParticleTypes.LAVA, oil.getX() + 0.5, oil.getY() + 1.1, oil.getZ() + 0.5, 1, 0.1, 0, 0.1, 0);
        boolean lit = alarmAt - Tasks.tick > 1000;
        if (l.getBlockState(alarm).is(Blocks.CAMPFIRE) && l.getBlockState(alarm).getValue(BlockStateProperties.LIT) != lit) p.live(alarm, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, lit));
        if (alarmAt <= Tasks.tick) l.sendParticles(ParticleTypes.SMALL_FLAME, alarm.getX() + 0.5, alarm.getY() + 0.6, alarm.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.01);
        if (material > 0 && gate < gateMax) for (BlockPos b : benches) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.getX() + 0.5, b.getY() + 1.2, b.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0);
        for (Barricade b : bars) if (b.hp < maxBar && material > 0) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.c.x, y + 4, b.c.z, 2, 0.5, 0.3, 0.5, 0);
    }

    private void startWave(List<ServerPlayer> inside) {
        wave++;
        int n = Math.min(105, few(9 + tier() * 1.8 + wave * 2.2 + (players() - 1) * 6));
        for (int i = 0; i < n; i++) queue.add(mob());
        for (int i = 0; i < (wave % 2 == 0 ? 1 + tier() / 3 : tier() / 4); i++) queue.add(elite());
        int rams = wave >= 2 && wave % 2 == 0 ? 1 + tier() / 4 : 0, towers = wave >= 3 && wave % 3 == 0 ? 1 + tier() / 5 : 0;
        for (int i = 0; i < rams; i++) engine(false, 60 + i * 120);
        for (int i = 0; i < towers; i++) engine(true, 140 + i * 160);
        if (wave == (waves + 1) / 2 || tier() >= 5 && wave == waves - 1) {
            String id = th.minis().get(r.nextInt(th.minis().size()));
            int lane = r.nextInt(lanes);
            Mob m = spawn(id, road(lane, R - 6), 0.5, 1);
            if (m != null) { m.addTag("fs_midboss"); foes.add(m); laneOf.put(m.getUUID(), lane); }
        }
        planned = queue.size();
        title(inside, "WELLE " + wave, ChatFormatting.RED, "");
        sound(inside, SoundEvents.RAID_HORN.value(), 0.9f, 1f + wave * 0.04f);
        for (int i = 0; i < lanes; i++) beam(road(i, R - 4), ParticleTypes.FLAME, 16);
    }

    private void one(String id, int lane) {
        Vec3 c = road(lane, R - 4);
        Mob m = spawn(id, c.add(r.nextDouble() * 4 - 2, 0, r.nextDouble() * 3 - 1.5), 0.6 + wave * 0.02, 1);
        if (m == null) return;
        foes.add(m);
        laneOf.put(m.getUUID(), lane);
    }

    private int pending;

    private void engine(boolean tower, int delay) {
        pending++;
        Tasks.later(delay, () -> {
            pending--;
            if (in.closed || in.cleared || over) return;
            int lane = r.nextInt(lanes);
            Mob m = spawn(elite(), road(lane, R - 5), 1.2, 1);
            if (m == null) return;
            foes.add(m);
            laneOf.put(m.getUUID(), lane);
            m.setCustomName(Component.empty().append(Msg.rank(rank)).append(Msg.t(" ", ChatFormatting.GRAY)).append(Msg.t(tower ? "Belagerungsturm" : "Ramme", ChatFormatting.GOLD)));
            m.setCustomNameVisible(true);
            engines.add(new Engine(tower, lane, m));
            for (ServerPlayer q : l.getPlayers(q -> in.players.contains(q.getUUID()))) Msg.privateSound(q, SoundEvents.RAVAGER_ROAR, 1.2f, 0.6f);
        });
    }

    private void waveDone(List<ServerPlayer> inside) {
        if (pending > 0) return;
        xp(inside, 20, "Welle");
        sound(inside, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.3f);
        material += 8 + tier() / 2;
        gate = Math.min(gateMax, gate + gateMax * 0.06);
        laneOf.clear();
        for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.25f);
        Vec3 c = new Vec3(cx + 0.5, y + 1.5, wz + 13.5);
        beam(c, ParticleTypes.END_ROD, 12);
        drop(new ItemStack(Items.COOKED_BEEF, 2 + players()), c);
        drop(new ItemStack(Items.ARROW, 12), c);
        if (r.nextFloat() < 0.5f) drop(new ItemStack(Items.GOLDEN_APPLE), c);
        if (wave % 3 == 0) { BlockPos b = new BlockPos(cx + (wave / 3 % 2 == 0 ? 10 : -10), y + 1, wz + 10 + wave); if (l.getBlockState(b).isAir()) chest(b, 0); }
        nextAt = Tasks.tick + (wave >= waves ? 160 : 220);
        title(inside, wave >= waves ? "STILLE ..." : "Welle " + wave + " geschafft", wave >= waves ? ChatFormatting.DARK_PURPLE : ChatFormatting.GREEN, "");
    }

    private void drop(ItemStack s, Vec3 at) {
        ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, s);
        e.setGlowingTag(true);
        l.addFreshEntity(e);
    }

    // ── Gegner ──────────────────────────────────────────────────────────

    private void drive(List<ServerPlayer> inside) {
        for (Mob m : foes.mobs()) {
            Engine e = engineOf(m);
            if (age % 40 == m.getId() % 40) { Vec3 home = stray(m); if (home != null) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); } }
            if (foes.total > 4 && foes.alive.size() <= 3 && queue.isEmpty() && age % 60 == 0) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 90, 0, false, false));
            if (e != null) { push(e, inside); continue; }
            boolean top = m.getY() > y + H - 1, boss2 = m.entityTags().contains("fs_midboss");
            double notice = boss2 ? 16 : 8;
            int hit = boss2 ? 5 : Werkzeug.elite(m) ? 2 : 1;
            if (top && m.getZ() >= wz - 1 && m.getZ() < wz + 6) {
                // Auf der Mauer: zur Torwinde
                if (Werkzeug.march(m, new Vec3(cx + 0.5, y + H + 1, wz + 2.5), 2.6, notice, 1, inside) && Werkzeug.strike(m, 34)) hitGate(m, hit);
                continue;
            }
            if (m.getZ() > wz + 3) {
                if (Werkzeug.march(m, new Vec3(cx + 0.5, y + 1, wz + 4.5), 2.4, notice, 1, inside) && Werkzeug.strike(m, 34)) hitGate(m, hit);
                continue;
            }
            int lane = laneOf.getOrDefault(m.getUUID(), 0);
            Barricade b = bars.get(lane);
            double d = Math.hypot(m.getX() - cx - 0.5, m.getZ() - wz - 0.5);
            if (b.hp > 0 && d > BAR - 1) {
                if (Werkzeug.march(m, b.c, 2.6, notice, 1, inside) && Werkzeug.strike(m, 34)) b.damage(hit);
            } else if (Werkzeug.march(m, new Vec3(cx + 0.5, y + 1, wz - 0.5), 2.8, notice, 1, inside) && Werkzeug.strike(m, 34)) hitGate(m, hit);
        }
    }

    private Engine engineOf(Mob m) { for (Engine e : engines) if (e.carrier == m) return e; return null; }

    private void push(Engine e, List<ServerPlayer> inside) {
        Mob m = e.carrier;
        Barricade b = bars.get(e.lane);
        double d = Math.hypot(m.getX() - cx - 0.5, m.getZ() - wz - 0.5);
        if (b.hp > 0 && d > BAR - 1) {
            if (Werkzeug.march(m, b.c, 3.2, 0, 0.7, inside) && Werkzeug.strike(m, 40)) b.damage(8);
            return;
        }
        boolean there = Werkzeug.march(m, e.tower && e.left <= 0 ? new Vec3(cx + 0.5, y + 1, wz - 2) : e.goal(), 2.2, 0, 0.7, inside);
        if (!there) return;
        if (!e.tower || e.left <= 0) { if (Werkzeug.strike(m, 50)) { hitGate(m, e.tower ? 3 : 10); l.playSound(null, m.blockPosition(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 1.4f, 0.6f); } return; }
        if (!e.docked) { e.docked = true; e.nextDrop = Tasks.tick + 30; l.playSound(null, m.blockPosition(), SoundEvents.CHAIN_FALL, SoundSource.HOSTILE, 2f, 0.6f); }
        if (Tasks.tick >= e.nextDrop && foes.alive.size() < 44) {
            e.nextDrop = Tasks.tick + 60;
            e.left--;
            Mob q = spawn(mob(), new Vec3(cx + 0.5 + e.side * 21, y + H + 1, wz + 2.5), 0.6 + wave * 0.02, 1);
            if (q != null) { foes.add(q); laneOf.put(q.getUUID(), e.lane); }
        }
    }

    /** Modelle fahren mit ihren Traegern. */
    private void engines(List<ServerPlayer> inside) {
        for (var it = engines.iterator(); it.hasNext(); ) {
            Engine e = it.next();
            if (!e.carrier.isAlive() || e.carrier.isRemoved()) {
                e.model.discard();
                it.remove();
                material += 6;
                Effects.burst(l, e.at.add(0, 2, 0), ParticleTypes.EXPLOSION_EMITTER, 1, 0.5, 0);
                l.playSound(null, BlockPos.containing(e.at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5f, 0.8f);
                continue;
            }
            if (age % 2 != 0) continue;
            Vec3 now = e.carrier.position(), d = now.subtract(e.at);
            double len = Math.hypot(d.x, d.z);
            if (len > 0.03) e.yaw = Werkzeug.yaw(d.x, d.z);
            if (e.docked) e.yaw = 0;
            e.at = now;
            e.model.move(this, new Vec3(now.x, y + 1, now.z), e.yaw, (float) (len * 1.6));
        }
    }

    private void hitGate(Mob m, int d) {
        gate -= d;
        BlockPos b = new BlockPos(cx, y + 3, wz);
        if (r.nextInt(3) == 0) l.playSound(null, b, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.7f, 0.7f + r.nextFloat() * 0.3f);
        l.sendParticles(ParticleTypes.CRIT, cx + 0.5 + r.nextInt(5) - 2, y + 2 + r.nextInt(4), wz + 0.8, 4, 0.3, 0.3, 0.1, 0.05);
    }

    private void lose(List<ServerPlayer> inside) {
        over = true;
        for (BlockPos b : gateBlocks) p.live(b, Blocks.AIR.defaultBlockState());
        Effects.burst(l, new Vec3(cx + 0.5, y + 4, wz + 2), ParticleTypes.EXPLOSION_EMITTER, 6, 2, 0);
        Werkzeug.fail(this, inside, "Das Tor ist gefallen.");
    }

    // ── Bedienen ────────────────────────────────────────────────────────

    @Override
    public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        if (over) return false;
        boolean mine = pos.equals(oil) || pos.equals(alarm) || benches.contains(pos);
        BlockPos gun = null;
        for (BlockPos b : ballistas) if (pos.equals(b) || pos.equals(b.below()) || pos.equals(b.east()) || pos.equals(b.west())) gun = b;
        Barricade br = null;
        for (Barricade b : bars) if (b.at(pos)) br = b;
        if (!mine && gun == null && br == null) return false;
        if (click.getOrDefault(q.getUUID(), 0L) > Tasks.tick) return true;
        click.put(q.getUUID(), Tasks.tick + 7);
        if (gun != null) shoot(q, gun);
        else if (br != null) repair(q, br);
        else if (pos.equals(oil)) pour(q);
        else if (pos.equals(alarm)) alarm(q);
        else mend(q);
        return true;
    }

    private void nope(ServerPlayer q, long until) {
        Msg.privateSound(q, SoundEvents.LEVER_CLICK, 0.6f, 0.6f);
        if (until > Tasks.tick) Msg.actionbar(q, Msg.t("Bereit in " + (until - Tasks.tick + 19) / 20 + " s", ChatFormatting.GRAY));
    }

    private void shoot(ServerPlayer q, BlockPos gun) {
        long ready = loaded.getOrDefault(gun, 0L);
        if (ready > Tasks.tick) { nope(q, ready); return; }
        loaded.put(gun, Tasks.tick + 50);
        Vec3 from = q.getEyePosition(), dir = q.getLookAngle();
        // Der Bolzen geht durch die Reihe, bis zu vier Ziele auf 70 Bloecken
        int n = 0;
        Vec3 end = from.add(dir.scale(70));
        List<Mob> line = new ArrayList<>();
        for (Mob m : targets()) {
            Vec3 c = m.position().add(0, m.getBbHeight() * 0.5, 0), v = c.subtract(from);
            double t = v.dot(dir);
            if (t < 2 || t > 70 || v.subtract(dir.scale(t)).length() > m.getBbWidth() * 0.5 + 1.1) continue;
            line.add(m);
        }
        line.sort(java.util.Comparator.comparingDouble(m -> m.position().distanceToSqr(from)));
        for (Mob m : line) {
            if (n++ >= 4) break;
            end = m.position().add(0, m.getBbHeight() * 0.5, 0);
            Werkzeug.blast(l, m, 0.9, q);
            Effects.burst(l, end, ParticleTypes.EXPLOSION, 1, 0, 0);
        }
        Effects.line(l, Vec3.atCenterOf(gun).add(dir), end, ParticleTypes.CRIT, 0.5);
        l.playSound(null, gun, SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 2f, 0.6f);
    }

    private List<Mob> targets() {
        List<Mob> out = foes.mobs();
        if (boss != null && boss.mob() != null) out.add(boss.mob());
        return out;
    }

    private void pour(ServerPlayer q) {
        if (oilAt > Tasks.tick) { nope(q, oilAt); return; }
        oilAt = Tasks.tick + 500;
        Vec3 c = new Vec3(cx + 0.5, y + 1, wz - 3);
        for (int k = 0; k < 5; k++) Tasks.later(1 + k * 10, () -> {
            if (in.closed) return;
            l.sendParticles(ParticleTypes.FALLING_LAVA, c.x, y + 9, c.z + 2, 40, 3, 0.5, 1.5, 0);
            l.sendParticles(ParticleTypes.FLAME, c.x, y + 1.3, c.z, 60, 3.5, 0.2, 2.5, 0.02);
        });
        l.playSound(null, oil, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 2f, 0.6f);
        for (Mob m : targets()) if (m.getY() < y + H - 2 && m.getZ() < wz + 1 && Math.hypot(m.getX() - c.x, m.getZ() - c.z) < 8) {
            Werkzeug.blast(l, m, 0.75, q);
            m.igniteForSeconds(6);
            m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 2));
        }
    }

    private void alarm(ServerPlayer q) {
        if (alarmAt > Tasks.tick) { nope(q, alarmAt); return; }
        alarmAt = Tasks.tick + 1500;
        Vec3 c = Vec3.atCenterOf(alarm);
        beam(c, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, 26);
        l.playSound(null, alarm, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3f, 0.7f);
        for (ServerPlayer v : l.getPlayers(v -> in.players.contains(v.getUUID()))) {
            v.heal(v.getMaxHealth() * 0.4f);
            v.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 300, 1));
            v.addEffect(new MobEffectInstance(MobEffects.SPEED, 300, 0));
        }
        for (Mob m : targets()) { m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 3)); m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0, false, false)); }
    }

    private void mend(ServerPlayer q) {
        if (material < 2 || gate >= gateMax) { nope(q, 0); return; }
        material -= 2;
        gate = Math.min(gateMax, gate + gateMax * 0.04);
        l.playSound(null, q.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx + 0.5, y + 4, wz + 4, 16, 2, 2, 0.5, 0);
        Msg.actionbar(q, Msg.t("Tor " + percent() + "%", ChatFormatting.GREEN));
    }

    private void repair(ServerPlayer q, Barricade b) {
        if (material < 1 || b.hp >= maxBar) { nope(q, 0); return; }
        material--;
        b.hp = Math.min(maxBar, b.hp + Math.max(1, maxBar / 5));
        b.show();
        // Niemand wird eingemauert
        for (ServerPlayer v : l.getPlayers(v -> in.players.contains(v.getUUID()))) if (b.blocks.contains(v.blockPosition()) && !l.getBlockState(v.blockPosition()).isAir()) v.teleportTo(v.getX(), y + 3, v.getZ());
        l.playSound(null, b.post, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.5f);
        Msg.actionbar(q, Msg.t("Material " + material, ChatFormatting.YELLOW));
    }

    // ── Endkampf ────────────────────────────────────────────────────────

    private void startBoss(List<ServerPlayer> inside) {
        bossPhase = true;
        title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        boss = new Werkzeug.Boss(this, th.boss, () -> new Vec3(cx + 0.5, y + 1, wz - 30.5), 1.15, 1.15);
        Tasks.later(60, () -> { if (!in.closed && !over) boss.spawn(); });
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (boss.dead()) { win(); return; }
        Mob m = boss.mob();
        if (m == null) return;
        Hazard.arena(l, new Vec3(cx + 0.5, y + 1, wz - 22.5), 22, tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
        if (age % 20 == 0) { Vec3 home = stray(m); if (home != null) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); } }
        if (Werkzeug.march(m, new Vec3(cx + 0.5, y + 1, wz - 2), 3, 26, 1, inside) && Werkzeug.strike(m, 60)) { hitGate(m, 8); Effects.burst(l, new Vec3(cx + 0.5, y + 4, wz), ParticleTypes.EXPLOSION, 2, 1, 0); }
        if (age % 400 == 0 && foes.alive.size() < 12 + tier()) {
            int lane = r.nextInt(lanes);
            for (int i = 0; i < 3 + tier() / 2 + players(); i++) one(mob(), lane);
            sound(inside, SoundEvents.RAID_HORN.value(), 0.6f, 1.4f);
        }
    }

    private void win() {
        over = true;
        foes.vanish();
        for (Engine e : engines) e.model.discard();
        engines.clear();
        for (BlockPos b : gateBlocks) p.live(b, Blocks.AIR.defaultBlockState());
        barEv.removeAllPlayers();
        chest(new BlockPos(cx - 3, y + 1, wz - 8), 0);
        chest(new BlockPos(cx + 3, y + 1, wz - 8), 0);
        if (tier() >= 4) chest(new BlockPos(cx, y + 1, wz - 10), 0);
        clearSpot(new BlockPos(cx, y + 1, wz - 14));
        in.finish(new BlockPos(cx, y + 1, wz - 14));
    }

    /** Platz fuer Truhe und Portal. */
    private void clearSpot(BlockPos c) {
        Set<Block> keep = new HashSet<>(List.of(Blocks.CHEST));
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-5, 0, -5), c.offset(5, 4, 5))) if (!keep.contains(l.getBlockState(b).getBlock()) && !l.getBlockState(b).isAir() && !l.getBlockState(b).is(Blocks.LIGHT)) p.live(b.immutable(), Blocks.AIR.defaultBlockState());
    }

    @Override
    void close() {
        if (barEv != null) barEv.removeAllPlayers();
        for (Engine e : engines) e.model.discard();
    }
}
