package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Raetselraum vor dem Boss: eine Kammer zwischen den Raeumen, die den Weg zum
 * Bossraum mit einem Siegel sperrt. Sechs Arten; jede laesst sich immer
 * loesen, Fehler kosten Leben oder rufen Waechter.
 */
abstract class Riddle {
    static final int W = 7, H = 8;
    static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.BLUE, DyeColor.LIME, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.ORANGE, DyeColor.CYAN, DyeColor.WHITE};
    static final Block SEAL = Blocks.CRYING_OBSIDIAN;

    final Instance in;
    final ServerLevel l;
    final RandomSource r;
    final Room boss;
    final Room.Dir dir;
    boolean solved, built;
    private int gap, len;
    private boolean greeted;
    private final java.util.Set<java.util.UUID> met = new java.util.HashSet<>();
    int fails;
    private final List<BlockPos> parts = new ArrayList<>();
    private final List<Display> shown = new ArrayList<>();

    Riddle(Instance in, RandomSource r, Room boss, Room.Dir dir) {
        this.in = in;
        this.l = in.level();
        this.r = r;
        this.boss = boss;
        this.dir = dir;
    }

    static Riddle create(Instance in, RandomSource r) { return create(in, r, r.nextInt(6)); }

    static Riddle create(Instance in, RandomSource r, int kind) {
        if (in.style != Style.KLASSISCH && in.style != Style.KOLOSS) return null;
        Room boss = null;
        for (Room x : in.layout.rooms) if (x.type == Room.Type.BOSS) boss = x;
        if (boss == null) return null;
        Room.Dir way = null;
        for (Room.Dir d : boss.doors) {
            Room n = in.layout.neighbor(boss, d);
            if (n != null && (way == null || n.depth < in.layout.neighbor(boss, way).depth)) way = d;
        }
        if (way == null) return null;
        return switch (kind) {
            case 0 -> new Order(in, r, boss, way);
            case 1 -> new Mirrors(in, r, boss, way);
            case 2 -> new Weights(in, r, boss, way);
            case 3 -> new Pattern(in, r, boss, way);
            case 4 -> new Slide(in, r, boss, way);
            default -> new Lights(in, r, boss, way);
        };
    }

    abstract String title();
    /** Ein Satz, was zu tun ist. */
    abstract String hint();
    /** Erster Spieler in der Kammer. */
    void first() {}
    abstract void setup();
    /** Klick auf ein Teil; ob geloest ist, prueft done(). */
    abstract void use(ServerPlayer p, BlockPos b);
    abstract boolean done();
    void play(List<ServerPlayer> here) {}

    // ── Raum ────────────────────────────────────────────────────────────

    /** Stelle in der Kammer: t weg vom Bossraum, w quer, h ueber dem Boden. */
    BlockPos at(int t, int w, int h) {
        BlockPos m = boss.min;
        int s = boss.size, mid = s / 2;
        return switch (dir) {
            case N -> new BlockPos(m.getX() + mid + w, m.getY() + h, m.getZ() - 1 - t);
            case S -> new BlockPos(m.getX() + mid + w, m.getY() + h, m.getZ() + s + t);
            case W -> new BlockPos(m.getX() - 1 - t, m.getY() + h, m.getZ() + mid + w);
            case E -> new BlockPos(m.getX() + s + t, m.getY() + h, m.getZ() + mid + w);
        };
    }

    Vec3 mid(int t, int w, double h) { return Vec3.atBottomCenterOf(at(t, w, 0)).add(0, h, 0); }

    void plan(Deque<Runnable> jobs) {
        Room n = in.layout.neighbor(boss, dir);
        gap = switch (dir) {
            case N -> boss.min.getZ() - n.min.getZ() - n.size;
            case S -> n.min.getZ() - boss.min.getZ() - boss.size;
            case W -> boss.min.getX() - n.min.getX() - n.size;
            case E -> n.min.getX() - boss.min.getX() - boss.size;
        };
        len = Math.min(gap, 11);
        jobs.add(this::room);
        jobs.add(() -> { setup(); built = true; });
    }

    private void set(BlockPos p, Block b) { l.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

    private void room() {
        Theme th = in.theme;
        // Tafeln und Zeichen sind aus Beton: Waende aus Beton wuerden sie verschlucken
        Block wall = concrete(th.wall) ? Blocks.POLISHED_BLACKSTONE_BRICKS : th.wall, alt = concrete(th.wallAlt) ? Blocks.POLISHED_BLACKSTONE : th.wallAlt;
        for (int t = 0; t < len; t++) for (int w = -W - 1; w <= W + 1; w++) {
            boolean side = Math.abs(w) == W + 1, back = t == len - 1 && gap > len;
            set(at(t, w, 0), r.nextFloat() < 0.15f ? th.floorAlt : th.floor);
            set(at(t, w, H), wall);
            for (int h = 1; h < H; h++) {
                boolean solid = side || back && (Math.abs(w) > 2 || h > 5);
                set(at(t, w, h), !solid ? Blocks.AIR : r.nextFloat() < 0.2f ? alt : wall);
            }
            if (!side && t % 3 == 1 && w % 4 == 0) l.setBlock(at(t, w, H - 1), Paint.light(14), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        seal(true);
    }

    /** Alle Tueren des Bossraums sperren oder oeffnen. */
    private void seal(boolean on) {
        if (!on && boss.entered && !boss.cleared) return;
        for (Room.Dir d : boss.doors) for (BlockPos p : Builder.doorBlocks(boss, d)) l.setBlockAndUpdate(p, (on ? SEAL : Blocks.AIR).defaultBlockState());
    }

    boolean near(ServerPlayer p) {
        BlockPos a = at(0, 0, 1), b = at(Math.max(0, len - 1), 0, 1);
        double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
        return Math.abs(p.getX() - cx) < 10 && Math.abs(p.getZ() - cz) < 10 && Math.abs(p.getY() - a.getY()) < 8;
    }

    boolean in(ServerPlayer p) {
        BlockPos a = at(0, -W, 0), b = at(Math.max(0, len - 1), W, H);
        return p.getX() >= Math.min(a.getX(), b.getX()) && p.getX() < Math.max(a.getX(), b.getX()) + 1 && p.getZ() >= Math.min(a.getZ(), b.getZ()) && p.getZ() < Math.max(a.getZ(), b.getZ()) + 1
                && p.getY() > a.getY() && p.getY() < b.getY();
    }

    void part(BlockPos b) { parts.add(b); }

    boolean touches(BlockPos b) { return built && !solved && parts.contains(b); }

    void click(ServerPlayer p, BlockPos b) {
        if (solved || p.position().distanceToSqr(Vec3.atCenterOf(b)) > 100) return;
        use(p, b);
        check();
    }

    void check() { if (!solved && done()) solve(); }

    /** Admin: Siegel sofort brechen (nur wenn die Kammer steht). */
    boolean force() {
        if (solved || !built) return false;
        solve();
        return true;
    }

    void tick(List<ServerPlayer> inside) {
        if (solved || !built) return;
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : inside) if (in(p)) here.add(p);
        if (here.isEmpty()) return;
        if (!greeted) {
            greeted = true;
            first();
            if (in.gate.tutorial) for (ServerPlayer p : here) Hooks.act(p, "tutroom:RIDDLE");
        }
        for (ServerPlayer p : here) if (met.add(p.getUUID())) {
            Msg.title(p, Msg.t("SIEGEL", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), Msg.t(title(), ChatFormatting.GRAY), 6, 40, 10);
            Msg.sys(p, Msg.t("Siegel: ", ChatFormatting.LIGHT_PURPLE).append(Msg.t(hint(), ChatFormatting.GRAY)));
        }
        if (Tasks.tick % 12 == 0) for (Room.Dir d : boss.doors) {
            List<BlockPos> dd = Builder.doorBlocks(boss, d);
            BlockPos q = dd.get(r.nextInt(dd.size()));
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 3, 0.6, 0.6, 0.6, 0.02);
        }
        play(here);
    }

    private void solve() {
        solved = true;
        seal(false);
        for (Display d : shown) { Display f = keep(d); if (f != null) f.discard(); }
        shown.clear();
        l.playSound(null, at(0, 0, 2), SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 1.4f);
        for (int w = -2; w <= 2; w++) Effects.burst(l, mid(0, w, 2.5), ParticleTypes.TOTEM_OF_UNDYING, 12, 0.4, 0.2);
        for (ServerPlayer p : in.harder.inside()) {
            Msg.title(p, Msg.t("Siegel gebrochen", ChatFormatting.GREEN, ChatFormatting.BOLD), Msg.t("Der Weg zum Boss ist frei.", ChatFormatting.GRAY), 5, 40, 10);
            Hooks.giveXp.accept(p, (long) (25 * in.rank.power), "Rätsel");
            Harder.skulls(p, 2);
        }
    }

    /** Fehler: Schlag auf alle in der Kammer, bei jedem dritten kommen Waechter. */
    void fail() {
        fails++;
        l.playSound(null, at(3, 0, 2), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2f, 0.6f);
        for (ServerPlayer p : in.harder.inside()) if (in(p)) {
            Msg.actionbar(p, Msg.t("Falsch.", ChatFormatting.RED, ChatFormatting.BOLD));
            p.hurtServer(l, l.damageSources().magic(), (float) (2 + in.rank.power));
        }
        if (fails % 3 == 0) guards();
    }

    void guards() {
        for (int i = 0; i < 2 + in.rank.ordinal() / 4; i++) {
            Vec3 c = mid(Math.max(1, len - 2), i * 3 - 4, 1);
            Mob m = in.mob(c.x, c.y, c.z, in.theme.mobs.get(r.nextInt(in.theme.mobs.size())), 1, false);
            if (m != null) m.addTag("fs_inst:" + in.gate.id);
        }
    }

    int wrongTurns;
    /** Schieben und Drehen ohne Plan ruft ab und zu Waechter. */
    void effort() { if (++wrongTurns % 40 == 0) guards(); }

    void sound(BlockPos b, float pitch) { l.playSound(null, b, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, pitch); }

    void live(BlockPos p, Block b) { l.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS); }

    static Block concrete(DyeColor c) { return Blocks.CONCRETE.pick(c); }

    static boolean concrete(Block b) {
        for (DyeColor c : DyeColor.values()) if (Blocks.CONCRETE.pick(c) == b) return true;
        return false;
    }

    /**
     * Anzeigen sind gespeicherte Entities: entlaedt der Chunk, entsteht beim
     * Nachladen ein neues Objekt mit derselben UUID. Das alte waere tot.
     */
    @SuppressWarnings("unchecked")
    <T extends Display> T keep(T d) {
        if (d == null || !d.isRemoved()) return d;
        net.minecraft.world.entity.Entity e = l.getEntity(d.getUUID());
        return e != null && d.getClass().isInstance(e) ? (T) e : d;
    }

    Display.TextDisplay label(Vec3 at, Component c) {
        Display.TextDisplay t = Harder.text(l, at, c);
        if (t != null) shown.add(t);
        return t;
    }

    Display.BlockDisplay plate(Vec3 at, Block b, float yaw) {
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return null;
        d.setBlockState(b.defaultBlockState());
        d.setBrightnessOverride(new Brightness(15, 15));
        turn(d, yaw);
        d.setPos(at.x, at.y, at.z);
        d.addTag("fs_deko");
        l.addFreshEntity(d);
        shown.add(d);
        return d;
    }

    static void turn(Display.BlockDisplay d, float yaw) {
        Quaternionf q = new Quaternionf().rotateY(yaw);
        Vector3f off = q.transform(new Vector3f(-0.65f, 0, -0.05f));
        d.setTransformationInterpolationDelay(0);
        d.setTransformationInterpolationDuration(6);
        d.setTransformation(new Transformation(off, q, new Vector3f(1.3f, 1f, 0.1f), new Quaternionf()));
    }

    // ── 1 Reihenfolge ───────────────────────────────────────────────────

    /** Farben in der Reihenfolge druecken, die an der Wand steht (Licht markiert den Anfang). */
    static final class Order extends Riddle {
        final List<Integer> want = new ArrayList<>();
        final BlockPos[] stone = new BlockPos[5];
        int pos;
        Order(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Reihenfolge"; }
        @Override String hint() { return "Rechtsklick auf die Farbsteine in der Reihenfolge an der linken Wand. Das Licht markiert den Anfang."; }
        @Override void setup() {
            for (int i = 0; i < 5; i++) want.add(i);
            Collections.shuffle(want, new java.util.Random(r.nextLong()));
            boolean rev = r.nextBoolean();
            for (int i = 0; i < 5; i++) {
                stone[i] = at(4, i * 3 - 6, 2);
                super.set(at(4, i * 3 - 6, 1), in.theme.wallAlt);
                super.set(stone[i], concrete(COLORS[i]));
                part(stone[i]);
                // Zeichen an der Seitenwand, von der markierten Seite aus zu lesen
                int t = rev ? 6 - i : 2 + i;
                super.set(at(t, -W - 1, 4), concrete(COLORS[want.get(i)]));
                if (i == 0) super.set(at(t, -W - 1, 3), Blocks.SEA_LANTERN);
            }
        }
        @Override void use(ServerPlayer p, BlockPos b) {
            for (int i = 0; i < 5; i++) if (stone[i].equals(b)) {
                if (want.get(pos) == i) { sound(b, 0.8f + 0.2f * pos); pos++; Effects.burst(l, Vec3.atCenterOf(b).add(0, 0.8, 0), ParticleTypes.HAPPY_VILLAGER, 8, 0.3, 0); }
                else { pos = 0; fail(); }
            }
        }
        @Override boolean done() { return pos >= 5; }
    }

    // ── 2 Spiegelstrahl ─────────────────────────────────────────────────

    /** Spiegel drehen, bis der Strahl von der linken zur markierten Stelle rechts laeuft. */
    static final class Mirrors extends Riddle {
        static final int COLS = 7, ROWS = 4;
        /** 0 nichts, 1 Schraege mit, 2 Schraege gegen. */
        final int[][] grid = new int[COLS][ROWS];
        private final Display.BlockDisplay[][] plates = new Display.BlockDisplay[COLS][ROWS];
        int from, to;
        Mirrors(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Spiegelstrahl"; }
        @Override String hint() { return "Rechtsklick dreht einen Spiegel. Lenke den roten Strahl zum Smaragd auf der anderen Seite."; }
        private int tOf(int row) { return 1 + row * 2; }
        private int wOf(int col) { return col * 2 - 6; }
        @Override void setup() {
            int a = 1 + r.nextInt(2), b = 3 + r.nextInt(3);
            int[] rows = new int[3];
            rows[0] = r.nextInt(ROWS);
            do rows[1] = r.nextInt(ROWS); while (rows[1] == rows[0]);
            do rows[2] = r.nextInt(ROWS); while (rows[2] == rows[1]);
            from = rows[0];
            to = rows[2];
            grid[a][rows[0]] = grid[a][rows[1]] = grid[b][rows[1]] = grid[b][rows[2]] = 1;
            List<int[]> all = new ArrayList<>();
            boolean[][] path = new boolean[COLS][ROWS];
            for (int c = 0; c <= a; c++) path[c][rows[0]] = true;
            for (int c = a; c <= b; c++) path[c][rows[1]] = true;
            for (int c = b; c < COLS; c++) path[c][rows[2]] = true;
            for (int k = Math.min(rows[0], rows[1]); k <= Math.max(rows[0], rows[1]); k++) path[a][k] = true;
            for (int k = Math.min(rows[1], rows[2]); k <= Math.max(rows[1], rows[2]); k++) path[b][k] = true;
            for (int c = 0; c < COLS; c++) for (int k = 0; k < ROWS; k++) if (!path[c][k]) all.add(new int[]{c, k});
            Collections.shuffle(all, new java.util.Random(r.nextLong()));
            for (int i = 0; i < Math.min(4, all.size()); i++) grid[all.get(i)[0]][all.get(i)[1]] = 1;
            for (int tries = 0; tries < 50; tries++) {
                for (int c = 0; c < COLS; c++) for (int k = 0; k < ROWS; k++) if (grid[c][k] != 0) grid[c][k] = 1 + r.nextInt(2);
                if (!done()) break;
            }
            if (done()) grid[a][rows[0]] = 3 - grid[a][rows[0]];
            for (int c = 0; c < COLS; c++) for (int k = 0; k < ROWS; k++) if (grid[c][k] != 0) {
                BlockPos base = at(tOf(k), wOf(c), 1);
                super.set(base, Blocks.SMOOTH_QUARTZ);
                part(base);
                // Die Glasplatte ist eine Anzeige und faengt keinen Klick: unsichtbarer Block darin
                super.set(base.above(), Blocks.BARRIER);
                part(base.above());
                plates[c][k] = plate(mid(tOf(k), wOf(c), 2), Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE), yaw(grid[c][k]));
            }
            super.set(at(tOf(from), -W - 1, 2), Blocks.REDSTONE_BLOCK);
            super.set(at(tOf(to), W + 1, 2), Blocks.EMERALD_BLOCK);
        }
        /** Drehung der Platte: Schraege 1 laeuft mit wachsendem t und w. */
        private float yaw(int kind) {
            Vec3 d = mid(1, kind == 1 ? 1 : -1, 0).subtract(mid(0, 0, 0));
            return (float) Math.atan2(-d.z, d.x);
        }
        @Override void use(ServerPlayer p, BlockPos b) {
            for (int c = 0; c < COLS; c++) for (int k = 0; k < ROWS; k++) if (grid[c][k] != 0 && (at(tOf(k), wOf(c), 1).equals(b) || at(tOf(k), wOf(c), 2).equals(b))) {
                grid[c][k] = 3 - grid[c][k];
                plates[c][k] = keep(plates[c][k]);
                if (plates[c][k] != null) turn(plates[c][k], yaw(grid[c][k]));
                l.playSound(null, b, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1f, 1f);
                effort();
            }
        }
        /** Strahlweg als Zellen (Spalte, Reihe); die letzte liegt ausserhalb. */
        List<int[]> beam() {
            List<int[]> out = new ArrayList<>();
            int c = 0, k = from, dc = 1, dk = 0;
            out.add(new int[]{-1, k});
            for (int i = 0; i < 80; i++) {
                out.add(new int[]{c, k});
                if (c < 0 || k < 0 || c >= COLS || k >= ROWS) break;
                if (grid[c][k] != 0) {
                    int s = grid[c][k] == 1 ? 1 : -1, odc = dc;
                    dc = s * dk;
                    dk = s * odc;
                }
                c += dc;
                k += dk;
            }
            return out;
        }
        @Override boolean done() {
            List<int[]> b = beam();
            int[] e = b.get(b.size() - 1);
            return e[0] == COLS && e[1] == to;
        }
        private Vec3 cell(int[] q) { return mid(0, wOf(q[0]), 2.5).add(mid(1, 0, 0).subtract(mid(0, 0, 0)).scale(tOf(q[1]))); }
        @Override void play(List<ServerPlayer> here) {
            if (Tasks.tick % 5 != 0) return;
            if (Tasks.tick % 20 == 0) for (int c = 0; c < COLS; c++) for (int k = 0; k < ROWS; k++) {
                Display.BlockDisplay d = plates[c][k], f = keep(d);
                if (f != d) { plates[c][k] = f; turn(f, yaw(grid[c][k])); }
            }
            List<int[]> b = beam();
            for (int i = 1; i < b.size(); i++) Effects.line(l, cell(b.get(i - 1)), cell(b.get(i)), Effects.dust(0xFF3030, 0.8f), 0.4);
        }
    }

    // ── 3 Gewichte ──────────────────────────────────────────────────────

    /** Sechs Gewichte auf zwei Schalen verteilen, bis beide gleich schwer sind. */
    static final class Weights extends Riddle {
        final int[] kg = new int[6], side = new int[6];
        final BlockPos[] stone = new BlockPos[6];
        private final Display.TextDisplay[] tag = new Display.TextDisplay[6];
        private Display.TextDisplay scale;
        Weights(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Gewichte"; }
        @Override String hint() { return "Rechtsklick legt ein Gewicht links oder rechts auf. Alle Gewichte, beide Seiten gleich schwer."; }
        @Override void setup() {
            int hard = in.rank.ordinal();
            for (int tries = 0; ; tries++) {
                for (int i = 0; i < 5; i++) kg[i] = 2 + r.nextInt(9 + hard);
                kg[5] = kg[0] + kg[1] + kg[2] - kg[3] - kg[4];
                if (kg[5] >= 2 && kg[5] <= 14 + hard || tries > 500) break;
            }
            if (kg[5] < 1) { for (int i = 0; i < 6; i++) kg[i] = 3 + i % 3; }
            List<Integer> mix = new ArrayList<>();
            for (int v : kg) mix.add(v);
            Collections.shuffle(mix, new java.util.Random(r.nextLong()));
            for (int i = 0; i < 6; i++) {
                kg[i] = mix.get(i);
                int w = i * 2 - 5;
                stone[i] = at(4, w, 1);
                super.set(stone[i], Blocks.CHISELED_STONE_BRICKS);
                part(stone[i]);
                tag[i] = label(mid(4, w, 2.3), Component.empty());
                paint(i);
            }
            scale = label(mid(1, 0, 3.4), Component.empty());
            tilt();
        }
        @Override void play(List<ServerPlayer> here) {
            if (Tasks.tick % 20 != 0) return;
            boolean again = keep(scale) != scale;
            for (int i = 0; i < 6; i++) again |= keep(tag[i]) != tag[i];
            if (!again) return;
            for (int i = 0; i < 6; i++) paint(i);
            tilt();
        }
        private void paint(int i) {
            tag[i] = keep(tag[i]);
            if (tag[i] != null) tag[i].setText(Msg.t((side[i] < 0 ? "◀ " : "") + kg[i] + (side[i] > 0 ? " ▶" : ""), side[i] < 0 ? ChatFormatting.AQUA : side[i] > 0 ? ChatFormatting.GOLD : ChatFormatting.WHITE, ChatFormatting.BOLD));
            live(stone[i], side[i] < 0 ? concrete(DyeColor.LIGHT_BLUE) : side[i] > 0 ? concrete(DyeColor.ORANGE) : Blocks.CHISELED_STONE_BRICKS);
        }
        private int sum(int s) { int n = 0; for (int i = 0; i < 6; i++) if (side[i] == s) n += kg[i]; return n; }
        private void tilt() {
            int a = sum(-1), b = sum(1);
            scale = keep(scale);
            if (scale != null) scale.setText(sum(0) > 0 ? Msg.t("Es fehlt noch Gewicht", ChatFormatting.GRAY) : Msg.t(a > b ? "◀ schwerer" : "schwerer ▶", ChatFormatting.YELLOW, ChatFormatting.BOLD));
        }
        @Override void use(ServerPlayer p, BlockPos b) {
            for (int i = 0; i < 6; i++) if (stone[i].equals(b)) {
                side[i] = side[i] == 0 ? -1 : -side[i];
                paint(i);
                l.playSound(null, b, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4f, 0.7f + 0.05f * kg[i]);
                effort();
            }
            tilt();
        }
        @Override boolean done() { return sum(0) == 0 && sum(-1) == sum(1); }
    }

    // ── Wandfelder ──────────────────────────────────────────────────────

    /** Feld (i, j) der grossen Tafel an der einen Seitenwand. */
    BlockPos panel(int i, int j) { return at(2 + i, W + 1, 2 + j); }
    /** Dasselbe Feld auf der Vorlage gegenueber (seitenrichtig). */
    BlockPos model(int i, int j) { return at(4 - i, -W - 1, 2 + j); }

    int cell(BlockPos b) {
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) if (panel(i, j).equals(b)) return i * 3 + j;
        return -1;
    }

    // ── 4 Merkmuster ────────────────────────────────────────────────────

    /** Aufleuchtende Folge merken und nachdruecken; der Lichtstein zeigt sie noch einmal. */
    static final class Pattern extends Riddle {
        final List<Integer> seq = new ArrayList<>();
        int pos, shows = -1;
        long from = -1;
        BlockPos start;
        Pattern(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Merkmuster"; }
        @Override String hint() { return "Merke dir die Folge auf der Tafel und drücke sie nach. Der Lichtstein zeigt sie noch einmal."; }
        @Override void setup() {
            int n = Math.min(8, 4 + in.rank.ordinal() / 2);
            for (int i = 0; i < n; i++) {
                int v;
                do v = r.nextInt(9); while (!seq.isEmpty() && seq.get(seq.size() - 1) == v);
                seq.add(v);
            }
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) { super.set(panel(i, j), concrete(DyeColor.GRAY)); part(panel(i, j)); }
            start = at(6, W + 1, 2);
            super.set(start, Blocks.SEA_LANTERN);
            part(start);
        }
        @Override void first() { from = Tasks.tick + 30; shows = -1; pos = 0; }
        @Override void use(ServerPlayer p, BlockPos b) {
            if (b.equals(start)) { if (from < 0) { from = Tasks.tick; shows = -1; pos = 0; } return; }
            int c = cell(b);
            if (c < 0 || from >= 0) return;
            if (seq.get(pos) == c) { pos++; flash(c, 6); sound(b, 0.7f + 0.1f * c); }
            else { pos = 0; fail(); }
        }
        private void flash(int c, int ticks) {
            BlockPos b = panel(c / 3, c % 3);
            live(b, concrete(DyeColor.YELLOW));
            Tasks.later(ticks, () -> { if (!in.closed) live(b, concrete(DyeColor.GRAY)); });
        }
        @Override void play(List<ServerPlayer> here) {
            if (from < 0 || Tasks.tick < from) return;
            int k = (int) (Tasks.tick - from) / 16;
            if (k == shows) return;
            shows = k;
            if (k >= seq.size()) { from = -1; return; }
            flash(seq.get(k), 11);
            sound(panel(seq.get(k) / 3, seq.get(k) % 3), 0.7f + 0.1f * seq.get(k));
        }
        @Override boolean done() { return pos >= seq.size(); }
    }

    // ── 5 Schieberaetsel ────────────────────────────────────────────────

    /** Neun Felder, eines leer: schieben, bis es aussieht wie die Vorlage gegenueber. */
    static final class Slide extends Riddle {
        final int[] tile = new int[9];
        final int[] goal = new int[9];
        final List<Integer> moves = new ArrayList<>();
        Slide(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Schieberätsel"; }
        @Override String hint() { return "Rechtsklick schiebt ein Feld ins Loch. Bilde die Vorlage an der Wand gegenüber nach."; }
        @Override void setup() {
            List<Integer> l8 = new ArrayList<>();
            for (int i = 0; i < 8; i++) l8.add(i);
            Collections.shuffle(l8, new java.util.Random(r.nextLong()));
            for (int i = 0; i < 8; i++) goal[i] = l8.get(i);
            goal[8] = -1;
            System.arraycopy(goal, 0, tile, 0, 9);
            int hole = 8, last = -1, n = 8 + in.rank.ordinal() * 2;
            for (int k = 0; k < n || Arrays.equals(tile, goal); k++) {
                int c;
                do c = r.nextInt(9); while (c == last || !next(c, hole));
                last = hole;
                tile[hole] = tile[c];
                tile[c] = -1;
                moves.add(hole);
                hole = c;
            }
            for (int c = 0; c < 9; c++) {
                part(panel(c / 3, c % 3));
                super.set(panel(c / 3, c % 3), look(tile[c]));
                super.set(model(c / 3, c % 3), look(goal[c]));
            }
        }
        private static boolean next(int a, int b) { return Math.abs(a / 3 - b / 3) + Math.abs(a % 3 - b % 3) == 1; }
        private static Block look(int v) { return concrete(v < 0 ? DyeColor.BLACK : COLORS[v]); }
        @Override void use(ServerPlayer p, BlockPos b) {
            int c = cell(b), hole = -1;
            for (int i = 0; i < 9; i++) if (tile[i] < 0) hole = i;
            if (c < 0 || !next(c, hole)) return;
            tile[hole] = tile[c];
            tile[c] = -1;
            live(panel(hole / 3, hole % 3), look(tile[hole]));
            live(b, look(-1));
            l.playSound(null, b, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1f, 1.2f);
            effort();
        }
        @Override boolean done() { return Arrays.equals(tile, goal); }
    }

    // ── 6 Lichtfelder ───────────────────────────────────────────────────

    /** Jeder Druck wechselt das Feld und seine Nachbarn: alle muessen leuchten. */
    static final class Lights extends Riddle {
        final boolean[] on = new boolean[9];
        final List<Integer> key = new ArrayList<>();
        Lights(Instance in, RandomSource r, Room b, Room.Dir d) { super(in, r, b, d); }
        @Override String title() { return "Lichtfelder"; }
        @Override String hint() { return "Rechtsklick schaltet ein Feld und seine Nachbarn um. Alle Felder müssen leuchten."; }
        @Override void setup() {
            Arrays.fill(on, true);
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < 9; i++) all.add(i);
            Collections.shuffle(all, new java.util.Random(r.nextLong()));
            for (int i = 0; i < Math.min(6, 3 + in.rank.ordinal() / 2); i++) { key.add(all.get(i)); flip(all.get(i)); }
            for (int c = 0; c < 9; c++) { part(panel(c / 3, c % 3)); super.set(panel(c / 3, c % 3), look(on[c])); }
        }
        private void flip(int c) {
            for (int k = 0; k < 9; k++) if (k == c || Math.abs(k / 3 - c / 3) + Math.abs(k % 3 - c % 3) == 1) on[k] = !on[k];
        }
        private static Block look(boolean b) { return b ? Blocks.SEA_LANTERN : concrete(DyeColor.GRAY); }
        @Override void use(ServerPlayer p, BlockPos b) {
            int c = cell(b);
            if (c < 0) return;
            flip(c);
            for (int k = 0; k < 9; k++) live(panel(k / 3, k % 3), look(on[k]));
            sound(b, 1f);
            effort();
        }
        @Override boolean done() { for (boolean b : on) if (!b) return false; return true; }
    }
}
