package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Traumriss: schwebende Inseln in der Leere, jede mit eigener, surrealer Regel.
 * Ist eine geschafft, waechst eine Lichtbruecke zur naechsten. Die letzte Insel
 * traegt den Boss (kleine Raenge: den Traumkern mit Beute).
 */
final class DreamRift extends Special {
    enum Dream {
        STERNE("Schwerelos", "Sammle alle Sternsplitter. Hier wiegt nichts etwas."),
        SCHACH("Das Schachbrett", "Rote Felder stürzen ein. Überlebe."),
        FARBEN("Meer der Farben", "Stell dich auf die genannte Farbe."),
        PFAD("Pfad der Erinnerung", "Merk dir den Weg. Er zeigt sich nur kurz."),
        ZERRBILD("Zerrspiegel", "Nichts hat hier die richtige Größe."),
        KLANG("Lied der Glocken", "Wiederhole die Melodie auf den Platten.");
        final String t, sub;
        Dream(String t, String sub) { this.t = t; this.sub = sub; }
    }

    private static final int STEP = 58, RAD = 17;
    private static final DyeColor[] COL = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.LIME};
    private static final String[] COLN = {"ROT", "BLAU", "GELB", "GRÜN"};
    private static final ChatFormatting[] COLF = {ChatFormatting.RED, ChatFormatting.BLUE, ChatFormatting.YELLOW, ChatFormatting.GREEN};

    private final List<Dream> list = new ArrayList<>();
    private final int z0, y;
    private int cur = 0;       // aktuelle Insel (0 = Start)
    private int state;         // 0 unterwegs, 1 laeuft, 2 Bruecke, 3 Boss, 4 Ende
    private long t0;
    // Zustand der Spiele
    private final List<Gem> stars = new ArrayList<>();
    private final List<Vec3> starPos = new ArrayList<>();
    private int round;
    private final Set<Long> falling = new HashSet<>();
    private final List<int[]> memo = new ArrayList<>();
    private final List<Integer> song = new ArrayList<>();
    private int songAt;
    private boolean songShow;
    private int plate = -1;
    private Pack pack;
    private UUID boss;
    private long gone = -1;

    DreamRift(Instance in) {
        super(in);
        y = o.getY() + 30;
        z0 = o.getZ() + 40;
        int n = Math.min(6, 4 + tier() / 2);
        List<Dream> bag = new ArrayList<>(List.of(Dream.values()));
        Collections.shuffle(bag, new java.util.Random(r.nextLong()));
        for (int i = 0; i < n; i++) list.add(bag.get(i % bag.size()));
    }

    List<Dream> dreams() { return list; }
    int current() { return cur; }

    /** Mitte der Insel i (0 = Start, 1..n Traeume, n+1 Ende). */
    private BlockPos c(int i) {
        int bend = (int) Math.round(Math.sin(i * 1.1) * 12);
        return new BlockPos(o.getX() + 20 + i * STEP, y + (i % 2) * 4, z0 + bend);
    }
    private int last() { return list.size() + 1; }
    private static Block glass(DyeColor d) { return Blocks.STAINED_GLASS.pick(d); }
    private static Block conc(DyeColor d) { return Blocks.CONCRETE.pick(d); }

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> { BlockPos b = c(0); p.island(b.getX(), b.getY(), b.getZ(), 7, p::floor, () -> th.wall); p.light(b.getX(), b.getY() + 4, b.getZ(), 15); p.set(b, th.light); });
        for (int i = 1; i <= list.size(); i++) {
            int k = i;
            jobs.add(() -> build(k));
        }
        jobs.add(() -> {
            BlockPos b = c(last());
            p.island(b.getX(), b.getY(), b.getZ(), 20, () -> r.nextFloat() < 0.2f ? th.wallAlt : p.floor(), () -> th.wall);
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10;
                int x = b.getX() + (int) Math.round(Math.cos(a) * 17), z = b.getZ() + (int) Math.round(Math.sin(a) * 17);
                if (Math.abs(x - (b.getX() - 17)) < 5 && Math.abs(z - b.getZ()) < 5) continue;
                int h = 5 + r.nextInt(9);
                p.pillar(x, b.getY() + 1, b.getY() + h, z, () -> r.nextFloat() < 0.15f ? th.light : th.wallAlt);
            }
            for (int dx = -15; dx <= 15; dx += 6) for (int dz = -15; dz <= 15; dz += 6) p.light(b.getX() + dx, b.getY() + 6, b.getZ() + dz, 14);
        });
        // Surreale Kulisse: Riesenaugen, schwebende Tueren, Wuerfel, umgedrehte Baeume
        jobs.add(() -> {
            for (int i = 0; i < list.size() + 2; i++) {
                BlockPos b = c(i);
                for (int k = 0; k < 7; k++) {
                    double a = r.nextDouble() * Math.PI * 2, d = 24 + r.nextInt(16);
                    debris(new Vec3(b.getX() + Math.cos(a) * d, b.getY() - 8 + r.nextInt(30), b.getZ() + Math.sin(a) * d),
                            switch (r.nextInt(5)) { case 0 -> th.wallAlt; case 1 -> glass(DyeColor.byId(r.nextInt(16))); case 2 -> Blocks.BOOKSHELF; case 3 -> Blocks.CRYING_OBSIDIAN; default -> th.light; }, 1f + r.nextFloat() * 4);
                }
                int side = i % 2 == 0 ? 1 : -1;
                if (i % 2 == 0) eye(b.getX() + 10, b.getY() + 22, b.getZ() + side * 36, side);
                else tree(b.getX() - 4, b.getY() + 26, b.getZ() + side * 30);
            }
        });
    }

    private void eye(int x, int yy, int z, int side) {
        p.sphere(x, yy, z, 7, () -> conc(DyeColor.WHITE));
        for (int dx = -4; dx <= 4; dx++) for (int dy = -4; dy <= 4; dy++) {
            int d = dx * dx + dy * dy;
            if (d > 16) continue;
            for (int k = 4; k <= 7; k++) if (dx * dx + dy * dy + k * k <= 50) p.set(x + dx, yy + dy, z - side * k, d <= 3 ? conc(DyeColor.BLACK) : d <= 10 ? conc(DyeColor.PURPLE) : Blocks.AMETHYST_BLOCK);
        }
    }

    private void tree(int x, int yy, int z) {
        for (int h = 0; h < 9; h++) p.set(x, yy - h, z, Blocks.OAK_LOG);
        p.sphere(x, yy - 11, z, 4, () -> Blocks.WOOL.pick(r.nextBoolean() ? DyeColor.PINK : DyeColor.MAGENTA));
        p.disc(x, yy + 1, z, 5, () -> Blocks.GRASS_BLOCK);
    }

    private void build(int i) {
        Dream d = list.get(i - 1);
        BlockPos b = c(i);
        int x = b.getX(), yy = b.getY(), z = b.getZ();
        switch (d) {
            case STERNE -> {
                p.island(x - 14, yy, z, 4, p::floor, () -> th.wall);
                p.island(x + 14, yy, z, 4, p::floor, () -> th.wall);
                for (int k = 0; k < 9; k++) {
                    double a = Math.PI * 2 * k / 9, rad = 6 + r.nextInt(7);
                    int sx = x + (int) Math.round(Math.cos(a) * rad), sz = z + (int) Math.round(Math.sin(a) * rad), sy = yy + 1 + r.nextInt(4);
                    p.sphere(sx, sy, sz, 1.6 + r.nextDouble(), () -> r.nextFloat() < 0.2f ? th.light : Blocks.CALCITE);
                    starPos.add(new Vec3(sx + 0.5, sy + 4, sz + 0.5));
                }
            }
            case SCHACH -> {
                for (int a = -4; a < 4; a++) for (int q = -4; q < 4; q++) tile(x + a * 4, yy, z + q * 4, (a + q) % 2 == 0 ? Blocks.QUARTZ_BLOCK : Blocks.POLISHED_BLACKSTONE);
                for (int a = -14; a <= 14; a += 7) p.light(x + a, yy + 6, z, 15);
                p.island(x - 19, yy, z, 3, p::floor, () -> th.wall);
                p.island(x + 18, yy, z, 3, p::floor, () -> th.wall);
            }
            case FARBEN -> {
                for (int a = -14; a <= 14; a++) for (int q = -14; q <= 14; q++) if (a * a + q * q <= 14 * 14) p.set(x + a, yy, z + q, conc(COL[color(a, q)]));
                for (int a = -12; a <= 12; a += 6) for (int q = -12; q <= 12; q += 6) p.light(x + a, yy + 5, z + q, 15);
                p.island(x - 17, yy, z, 3, p::floor, () -> th.wall);
                p.island(x + 17, yy, z, 3, p::floor, () -> th.wall);
            }
            case PFAD -> {
                p.island(x - 16, yy, z, 4, p::floor, () -> th.wall);
                p.island(x + 16, yy, z, 4, p::floor, () -> th.wall);
                int row = 0;
                for (int col = -5; col <= 5; col++) {
                    memo.add(new int[]{col, row});
                    if (col < 5 && r.nextFloat() < 0.65f) {
                        int to = Math.max(-3, Math.min(3, row + (r.nextBoolean() ? 1 : -1) * (1 + r.nextInt(2))));
                        while (row != to) { row += Integer.signum(to - row); memo.add(new int[]{col, row}); }
                    }
                }
                for (int col = -5; col <= 5; col++) for (int q = -3; q <= 3; q++) stone(x, yy, z, col, q, glass(DyeColor.LIGHT_GRAY));
                for (int a = -10; a <= 10; a += 5) p.light(x + a, yy + 5, z, 14);
            }
            case ZERRBILD -> {
                p.island(x, yy, z, RAD, () -> r.nextFloat() < 0.4f ? glass(DyeColor.byId(r.nextInt(16))) : p.floor(), () -> th.wall);
                for (int k = 0; k < 6; k++) { double a = Math.PI * 2 * k / 6; int sx = x + (int) Math.round(Math.cos(a) * 12), sz = z + (int) Math.round(Math.sin(a) * 12); if (Math.abs(sz - z) < 3) continue; p.pillar(sx, yy + 1, yy + 3 + k, sz, () -> Blocks.TINTED_GLASS); }
                for (int a = -12; a <= 12; a += 6) for (int q = -12; q <= 12; q += 6) p.light(x + a, yy + 5, z + q, 13);
            }
            case KLANG -> {
                p.island(x, yy, z, 13, p::floor, () -> th.wall);
                for (int k = 0; k < 4; k++) {
                    int[] q = klang(k);
                    for (int a = -1; a <= 1; a++) for (int s = -1; s <= 1; s++) p.set(x + q[0] + a, yy, z + q[1] + s, conc(COL[k]));
                    p.set(x + q[0], yy + 1, z + q[1], Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE);
                    p.pillar(x + q[0] * 2, yy + 1, yy + 4, z + q[1] * 2 + (q[1] == 0 ? 3 : 0), () -> th.wallAlt);
                }
                p.light(x, yy + 5, z, 15);
                p.light(x + 8, yy + 5, z, 13);
                p.light(x - 8, yy + 5, z, 13);
            }
        }
    }

    private static int[] klang(int k) { return new int[][]{{5, 0}, {-5, 0}, {0, 5}, {0, -5}}[k]; }
    private void tile(int x, int yy, int z, Block b) { for (int a = 0; a < 4; a++) for (int q = 0; q < 4; q++) p.set(x + a, yy, z + q, b); }
    private void stone(int x, int yy, int z, int col, int row, Block b) { for (int a = 0; a < 2; a++) for (int q = 0; q < 2; q++) p.set(x + col * 2 + a, yy, z + row * 2 + q, b); }
    private int color(int a, int q) { return Math.floorMod(Math.floorDiv(a, 3) * 7 + Math.floorDiv(q, 3) * 3 + (a + q > 4 ? 1 : 0), 4); }

    @Override Vec3 start() { return Special.at(c(0).above()); }
    @Override float startYaw() { return -90f; }
    @Override int minutes() { return 4 + list.size() * 3; }
    @Override String info() { return "Traum " + Math.min(cur, list.size()) + "/" + list.size() + (state == 1 ? ": " + list.get(cur - 1).t : ""); }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 22; }
    @Override float fallDamage() { return 1.5f + tier() * 0.4f; }
    // Stuerze kosten Leben, aber kein Leben im Gate: zurueck an den Anfang des Traums
    @Override boolean deadlyFall() { return false; }

    @Override
    Vec3 back(ServerPlayer q) {
        // Anfang der aktuellen Insel, bei laufendem Spiel deren sicherer Rand
        int i = Math.max(0, cur);
        if (i == 0) return start();
        if (i >= last()) return Special.at(c(last()).offset(-14, 1, 0));
        Dream d = list.get(i - 1);
        int off = switch (d) { case STERNE -> -14; case SCHACH -> state == 1 && round >= 0 ? -19 : -19; case FARBEN -> -17; case PFAD -> -16; case ZERRBILD -> -8; case KLANG -> -9; };
        return Special.at(c(i).offset(off, 1, 0));
    }

    private BlockPos entry(int i) {
        if (i >= last()) return c(i).offset(-18, 0, 0);
        return switch (list.get(i - 1)) { case STERNE -> c(i).offset(-17, 0, 0); case SCHACH -> c(i).offset(-21, 0, 0); case FARBEN -> c(i).offset(-19, 0, 0); case PFAD -> c(i).offset(-19, 0, 0); case ZERRBILD -> c(i).offset(-15, 0, 0); case KLANG -> c(i).offset(-12, 0, 0); };
    }
    private BlockPos exit(int i) {
        if (i == 0) return c(0).offset(6, 0, 0);
        return switch (list.get(i - 1)) { case STERNE -> c(i).offset(17, 0, 0); case SCHACH -> c(i).offset(20, 0, 0); case FARBEN -> c(i).offset(19, 0, 0); case PFAD -> c(i).offset(19, 0, 0); case ZERRBILD -> c(i).offset(15, 0, 0); case KLANG -> c(i).offset(12, 0, 0); };
    }

    private boolean onIsland(ServerPlayer q, int i, double rad) {
        BlockPos b = c(i);
        double dx = q.getX() - b.getX(), dz = q.getZ() - b.getZ();
        return dx * dx + dz * dz < rad * rad && q.getY() > b.getY() - 6 && q.getY() < b.getY() + 30;
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        switch (state) {
            case 0 -> {
                if (cur == 0) {
                    if (t0 == 0) { t0 = Tasks.tick; title(inside, "TRAUMRISS", ChatFormatting.LIGHT_PURPLE, "Nichts hier ist, wie es scheint."); }
                    if (Tasks.tick - t0 > 60) next(inside);
                    return;
                }
                for (ServerPlayer q : inside) if (onIsland(q, cur, cur >= last() ? 17 : 21)) { begin(inside); return; }
            }
            case 1 -> play(inside);
            case 3 -> bossTick(inside);
            default -> {}
        }
    }

    private void next(List<ServerPlayer> inside) {
        int from = cur;
        cur++;
        state = 2;
        bridge(exit(from), entry(cur), 1, Blocks.PEARLESCENT_FROGLIGHT, () -> state = 0);
    }

    private void done(List<ServerPlayer> inside) {
        xp(inside, 24, "Traum");
        title(inside, "Der Traum verblasst", ChatFormatting.LIGHT_PURPLE, "");
        sound(inside, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f);
        for (ServerPlayer q : inside) { q.removeEffect(MobEffects.JUMP_BOOST); q.removeEffect(MobEffects.SLOW_FALLING); q.heal(6); }
        if (r.nextFloat() < 0.5f) chest(c0chest(), 0);
        next(inside);
    }

    private BlockPos c0chest() {
        BlockPos e = exit(cur);
        return e.offset(-2, 1, 1);
    }

    private void begin(List<ServerPlayer> inside) {
        t0 = Tasks.tick;
        round = 0;
        if (cur >= last()) {
            if (tier() < 2) {
                chest(c(last()).above(), 0);
                chest(c(last()).offset(0, 1, 3), 0);
                title(inside, "TRAUMKERN", ChatFormatting.GOLD, "Du bist erwacht.");
                state = 4;
                in.finish(c(last()).offset(6, 1, 0));
                return;
            }
            state = 3;
            title(inside, "DER TRÄUMER", ChatFormatting.DARK_PURPLE, Mobs.SPECS.get(th.boss).name);
            sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.6f);
            Tasks.later(50, () -> { if (!in.closed) spawnBoss(); });
            return;
        }
        state = 1;
        Dream d = list.get(cur - 1);
        title(inside, d.t, ChatFormatting.LIGHT_PURPLE, "");
        sound(inside, SoundEvents.BEACON_AMBIENT, 1f, 0.6f);
        switch (d) {
            case STERNE -> {
                stars.clear();
                Collections.shuffle(starPos, new java.util.Random(r.nextLong()));
                int n = Math.min(starPos.size(), 5 + tier() / 3);
                for (int i = 0; i < n; i++) {
                    stars.add(new Gem(starPos.get(i), Items.NETHER_STAR, 0xffe08a));
                }
            }
            case ZERRBILD -> {
                pack = new Pack();
                int n = 10 + tier() + (players() - 1) * 4;
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble() * Math.PI * 2, q = 4 + r.nextDouble() * 9;
                    double sc = switch (r.nextInt(4)) { case 0 -> 0.35; case 1 -> 0.6; case 2 -> 1.5; default -> 2.3; };
                    pack.add(spawn(r.nextInt(6) == 0 ? elite() : mob(), new Vec3(c(cur).getX() + 0.5 + Math.cos(a) * q, c(cur).getY() + 1, c(cur).getZ() + 0.5 + Math.sin(a) * q), 0.5 + sc * 0.35, sc));
                }
            }
            case KLANG -> { song.clear(); song.add(r.nextInt(4)); songAt = 0; songShow = true; t0 = Tasks.tick + 30; }
            default -> {}
        }
    }

    private void play(List<ServerPlayer> inside) {
        Dream d = list.get(cur - 1);
        BlockPos b = c(cur);
        long t = Tasks.tick - t0;
        switch (d) {
            case STERNE -> {
                for (ServerPlayer q : inside) if (onIsland(q, cur, 26) && age % 20 == 0) {
                    q.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 40, 4, false, false));
                    q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
                }
                for (var it = stars.iterator(); it.hasNext(); ) {
                    Gem s = it.next();
                    s.tick();
                    boolean got = false;
                    for (ServerPlayer q : inside) if (s.near(q)) got = true;
                    if (age % 10 == 0) l.sendParticles(ParticleTypes.END_ROD, s.pos.x, s.pos.y, s.pos.z, 2, 0.3, 0.3, 0.3, 0.02);
                    if (!got) continue;
                    it.remove();
                    s.take();
                    sound(inside, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.5f);
                    bar(inside, Msg.t("Sternsplitter, noch " + stars.size(), ChatFormatting.YELLOW));
                }
                if (stars.isEmpty()) done(inside);
            }
            case SCHACH -> {
                int period = Math.max(34, 60 - tier() * 3 - round * 2);
                int rounds = 11 + tier() / 2;
                if (t % period == 1 && !onBoard(inside, b, 16)) { wait(inside, t0++); return; }
                if (t % period == 1) {
                    if (round >= rounds) { chessReset(b); done(inside); return; }
                    round++;
                    bar(inside, Msg.t("Runde " + round + "/" + rounds, ChatFormatting.RED));
                    falling.clear();
                    int k = Math.min(40, 18 + round * 2 + tier());
                    for (int i = 0; i < k; i++) falling.add((long) (r.nextInt(8) * 8 + r.nextInt(8)));
                    for (ServerPlayer q : inside) { // Felder der Spieler sind immer dabei
                        int a = Math.floorDiv(q.getBlockX() - b.getX(), 4) + 4, s = Math.floorDiv(q.getBlockZ() - b.getZ(), 4) + 4;
                        if (a >= 0 && a < 8 && s >= 0 && s < 8) falling.add((long) (a * 8 + s));
                    }
                    // Mindestens acht sichere Felder
                    List<Long> all = new ArrayList<>(falling);
                    while (all.size() > 56) falling.remove(all.remove(r.nextInt(all.size())));
                    chess(b, falling, conc(DyeColor.RED));
                    l.playSound(null, b, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 3f, 0.6f);
                } else if (t % period == period / 2 + 4) chess(b, falling, Blocks.AIR);
                else if (t % period == period - 2) chessReset(b);
            }
            case FARBEN -> {
                int rounds = 8 + tier() / 2;
                int period = Math.max(70, 120 - round * 6 - tier() * 2);
                int think = Math.max(24, 60 - round * 4 - tier() * 2);
                if (t % period == 1 && !onBoard(inside, b, 14)) { wait(inside, t0++); return; }
                if (t % period == 1) {
                    if (round >= rounds) { colors(b, -1); done(inside); return; }
                    round++;
                    plate = r.nextInt(4);
                    for (ServerPlayer q : inside) Msg.title(q, Msg.t(COLN[plate], COLF[plate], ChatFormatting.BOLD), Msg.t("Runde " + round + "/" + rounds, ChatFormatting.GRAY), 0, think, 5);
                    sound(inside, SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.8f + plate * 0.2f);
                } else if (t % period == 1 + think) { colors(b, plate); sound(inside, SoundEvents.GLASS_BREAK, 1f, 0.8f); }
                else if (t % period == 1 + think + 30) colors(b, -1);
            }
            case PFAD -> {
                // Alle 12 s kurz zeigen, falsche Steine zerbrechen
                long m = t % 240;
                if (m == 10) for (int[] q : memo) pathStone(b, q, Blocks.VERDANT_FROGLIGHT);
                if (m == 10 + Math.max(50, 110 - tier() * 7)) for (int[] q : memo) pathStone(b, q, glass(DyeColor.LIGHT_GRAY));
                for (ServerPlayer q : inside) {
                    BlockPos u = q.blockPosition().below();
                    if (u.getY() != b.getY() || !l.getBlockState(u).is(glass(DyeColor.LIGHT_GRAY)) && !l.getBlockState(u).is(Blocks.VERDANT_FROGLIGHT)) continue;
                    int col = Math.floorDiv(u.getX() - b.getX(), 2), row = Math.floorDiv(u.getZ() - b.getZ(), 2);
                    if (memo.stream().anyMatch(k -> k[0] == col && k[1] == row)) continue;
                    if (col < -5 || col > 5 || row < -3 || row > 3) continue;
                    for (int a = 0; a < 2; a++) for (int s = 0; s < 2; s++) p.live(new BlockPos(b.getX() + col * 2 + a, b.getY(), b.getZ() + row * 2 + s), Blocks.AIR.defaultBlockState());
                    l.playSound(null, u, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1f, 0.7f);
                    Tasks.later(80, () -> { if (!in.closed) for (int a = 0; a < 2; a++) for (int s = 0; s < 2; s++) p.live(new BlockPos(b.getX() + col * 2 + a, b.getY(), b.getZ() + row * 2 + s), glass(DyeColor.LIGHT_GRAY).defaultBlockState()); });
                }
                for (ServerPlayer q : inside) if (q.getX() > b.getX() + 13 && onIsland(q, cur, 24) && q.onGround()) { done(inside); return; }
            }
            case ZERRBILD -> {
                if (age % 120 == 0) for (ServerPlayer q : inside) if (r.nextInt(2) == 0) { q.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 18, 1, false, false)); Msg.actionbar(q, Msg.t("Der Boden vergisst dich.", ChatFormatting.LIGHT_PURPLE)); }
                if (pack.done()) done(inside);
            }
            case KLANG -> klangTick(inside, b);
        }
    }

    /** Runden zaehlen nur, wenn jemand auf dem Feld steht (sonst wartet man es am Rand ab). */
    private boolean onBoard(List<ServerPlayer> inside, BlockPos b, int half) {
        for (ServerPlayer q : inside) if (Math.abs(q.getX() - b.getX()) < half && Math.abs(q.getZ() - b.getZ()) < half && Math.abs(q.getY() - b.getY() - 1) < 4) return true;
        return false;
    }
    private void wait(List<ServerPlayer> inside, long tick) {
        if (age % 40 == 0) bar(inside, Msg.t("Betritt das Feld, dann beginnt die Runde.", ChatFormatting.LIGHT_PURPLE));
    }

    private void chess(BlockPos b, Set<Long> set, Block block) {
        for (long v : set) {
            int a = (int) (v / 8) - 4, q = (int) (v % 8) - 4;
            for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) p.live(new BlockPos(b.getX() + a * 4 + i, b.getY(), b.getZ() + q * 4 + k), block.defaultBlockState());
        }
    }
    private void chessReset(BlockPos b) {
        for (long v : falling) {
            int a = (int) (v / 8) - 4, q = (int) (v % 8) - 4;
            Block bl = (a + q) % 2 == 0 ? Blocks.QUARTZ_BLOCK : Blocks.POLISHED_BLACKSTONE;
            for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) p.live(new BlockPos(b.getX() + a * 4 + i, b.getY(), b.getZ() + q * 4 + k), bl.defaultBlockState());
        }
    }
    /** keep = -1: alles wieder da, sonst bleibt nur diese Farbe. */
    private void colors(BlockPos b, int keep) {
        for (int a = -14; a <= 14; a++) for (int q = -14; q <= 14; q++) {
            if (a * a + q * q > 14 * 14) continue;
            int col = color(a, q);
            boolean on = keep < 0 || col == keep;
            p.live(new BlockPos(b.getX() + a, b.getY(), b.getZ() + q), (on ? conc(COL[col]) : Blocks.AIR).defaultBlockState());
        }
    }
    private void pathStone(BlockPos b, int[] q, Block bl) {
        for (int a = 0; a < 2; a++) for (int s = 0; s < 2; s++) p.live(new BlockPos(b.getX() + q[0] * 2 + a, b.getY(), b.getZ() + q[1] * 2 + s), bl.defaultBlockState());
    }

    private void klangTick(List<ServerPlayer> inside, BlockPos b) {
        int goal = 5 + tier() / 2;
        // Nur Drauftreten zaehlt, je Spieler: wer stehen bleibt, drueckt nicht erneut
        int on = -1;
        for (ServerPlayer q : inside) {
            int k = klangAt(q, b);
            Integer was = stand.put(q.getUUID(), k);
            if (k >= 0 && was != null && was != k && on < 0) on = k;
        }
        if (songShow) {
            long t = Tasks.tick - t0;
            if (t < 0) return;
            int gap = Math.max(12, 22 - tier());
            if (t % gap == 0) {
                int i = (int) (t / gap);
                if (i < song.size()) tone(b, song.get(i));
                else { songShow = false; songAt = 0; sound(inside, SoundEvents.UI_TOAST_IN, 0.7f, 0.8f); }
            }
            return;
        }
        if (on < 0) return;
        tone(b, on);
        if (song.get(songAt) == on) {
            songAt++;
            if (songAt < song.size()) return;
            if (song.size() >= goal) { done(inside); return; }
            xp(inside, 4, "Melodie");
            song.add(r.nextInt(4));
            bar(inside, Msg.t("✔", ChatFormatting.GREEN));
        } else {
            bar(inside, Msg.t("✘", ChatFormatting.RED));
            sound(inside, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.5f);
            for (ServerPlayer q : inside) if (onIsland(q, cur, 16)) hurt(q, 1 + rank.power * 0.5);
            spawn(mob(), Special.at(b.above()), 0.5, 1);
        }
        songShow = true;
        t0 = Tasks.tick + 40;
    }

    private final java.util.Map<UUID, Integer> stand = new java.util.HashMap<>();
    private int klangAt(ServerPlayer q, BlockPos b) {
        for (int k = 0; k < 4; k++) {
            int[] v = klang(k);
            if (Math.abs(q.getX() - (b.getX() + v[0] + 0.5)) < 1.2 && Math.abs(q.getZ() - (b.getZ() + v[1] + 0.5)) < 1.2 && q.getY() < b.getY() + 3) return k;
        }
        return -1;
    }

    private void tone(BlockPos b, int k) {
        int[] v = klang(k);
        BlockPos q = b.offset(v[0], 1, v[1]);
        l.playSound(null, q, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 3f, new float[]{0.7f, 0.94f, 1.19f, 1.5f}[k]);
        beam(Special.at(q), Effects.dust(new int[]{0xff3030, 0x3050ff, 0xffe030, 0x50ff50}[k], 2f), 7);
        Effects.ring(l, Special.at(q), 1.6, ParticleTypes.NOTE, 12);
    }

    private void spawnBoss() {
        Mob m = spawn(th.boss, Special.at(c(last()).above()), 1.05, 1);
        boss = m == null ? null : m.getUUID();
        Effects.burst(l, Special.at(c(last()).above(2)), ParticleTypes.EXPLOSION_EMITTER, 2, 0.6, 0);
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (age % 200 == 100) { // Der Traum kippt: kurze Schwerelosigkeit
            bar(inside, Msg.t("Die Schwerkraft träumt.", ChatFormatting.LIGHT_PURPLE));
            for (ServerPlayer q : inside) { q.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 1, false, false)); q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 90, 0, false, false)); }
        }
        if (boss == null) return;
        if (!Dungeons.DEAD.remove(boss)) {
            var e = l.getEntity(boss);
            if (e != null) {
                gone = -1;
                if (e.getY() < c(last()).getY() - 8) e.teleportTo(c(last()).getX() + 0.5, c(last()).getY() + 1, c(last()).getZ() + 0.5);
                return;
            }
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawnBoss(); }
            return;
        }
        state = 4;
        chest(c(last()).offset(0, 1, 2), 0);
        chest(c(last()).offset(0, 1, -2), 0);
        in.finish(c(last()).offset(6, 1, 0));
    }
}
