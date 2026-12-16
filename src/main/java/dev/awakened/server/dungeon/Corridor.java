package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Zeitflur: langer Eingang, hinter den Spielern stuerzt die Decke ein oder
 * eine Stachelwand faehrt vor. Wer zu langsam ist, stirbt. Liegt westlich
 * neben dem eigentlichen Dungeon, am Ende fuehrt ein Portal hinein.
 */
final class Corridor {
    static final int LEN = 124, SEG = 12, HEAD = 10;
    private static final int GRACE = 160;
    /** So weit ragt der Bereich der Instanz nach Westen. */
    static final int WEST = 64;

    enum Part { GAPS, SLALOM, LOCK, GUARDS, HURDLES }

    final Instance in;
    final ServerLevel l;
    private final Paint paint;
    private final RandomSource r;
    final int cx, y, z0;
    final List<Part> parts = new ArrayList<>();
    final boolean spikes;
    /** Ticks, nach denen die Wand das Ende erreicht. */
    final int limit;
    boolean done;
    /** Tick des Starts (NONE = noch niemand im Flur). */
    static final long NONE = Long.MIN_VALUE;
    long begin = NONE;
    private long lonely = -1;
    private int filled;
    private final Set<UUID> passed = new HashSet<>();
    private final Set<Integer> spawned = new HashSet<>();
    private final Set<Integer> unlocked = new HashSet<>();
    private final int[] hold = new int[32];
    private final List<Entity> wall = new ArrayList<>();
    private final List<Entity> deco = new ArrayList<>();

    private static final Set<Style> STYLES = EnumSet.of(Style.KLASSISCH, Style.KOLOSS, Style.HORDE, Style.TEMPEL, Style.LABYRINTH, Style.SCHACHT);

    static boolean wanted(Instance in, RandomSource r) {
        return in.rank.ordinal() >= Rank.E.ordinal() && STYLES.contains(in.style) && r.nextDouble() < Cfg.I.gates.corridorChance;
    }

    Corridor(Instance in, RandomSource r) {
        this.in = in;
        this.l = in.level();
        this.r = r;
        this.paint = new Paint(l, in.theme, r);
        this.cx = in.origin.getX() - 40;
        this.y = in.origin.getY();
        this.z0 = in.origin.getZ() + 8;
        this.spikes = r.nextBoolean();
        this.limit = 20 * (105 - 5 * in.rank.ordinal());
        List<Part> all = new ArrayList<>(List.of(Part.LOCK, Part.LOCK, Part.GUARDS, Part.GUARDS, Part.GAPS, Part.GAPS, Part.SLALOM, Part.HURDLES, Part.values()[r.nextInt(Part.values().length)]));
        while (!all.isEmpty()) parts.add(all.remove(r.nextInt(all.size())));
    }

    private int segZ(int k) { return z0 + HEAD + k * SEG; }

    // ── Bau ─────────────────────────────────────────────────────────────

    void plan(Deque<Runnable> jobs) {
        for (int x = (cx - 4) >> 4; x <= (cx + 4) >> 4; x++) for (int z = z0 >> 4; z <= (z0 + LEN) >> 4; z++) { int fx = x, fz = z; jobs.add(() -> l.getChunk(fx, fz)); }
        for (int z = 0; z <= LEN; z += SEG) { int a = z; jobs.add(() -> shell(z0 + a, Math.min(z0 + LEN, z0 + a + SEG - 1))); }
        for (int k = 0; k < parts.size(); k++) { int q = k; jobs.add(() -> part(q)); }
        jobs.add(this::gate);
    }

    private void shell(int a, int b) {
        for (int z = a; z <= b; z++) for (int x = cx - 4; x <= cx + 4; x++) {
            boolean side = Math.abs(x - cx) == 4, end = z == z0 || z == z0 + LEN;
            paint.set(x, y, z, side ? paint.wall() : paint.floor());
            for (int h = 1; h <= 6; h++) if (side || end) paint.set(x, y + h, z, h == 3 && z % 6 == 0 ? in.theme.light : paint.wall());
            paint.set(x, y + 7, z, in.theme.wall);
            if (!side && !end && x == cx && z % 5 == 2) paint.set(new BlockPos(x, y + 6, z), Paint.light(12));
        }
    }

    private void part(int k) {
        int z = segZ(k), o = in.rank.ordinal();
        switch (parts.get(k)) {
            case GAPS -> {
                for (int g = 0; g < 3; g++) {
                    int n = g == 1 && o >= 3 ? 3 : 2, at = z + 1 + g * 4;
                    for (int i = 0; i < n; i++) for (int x = cx - 3; x <= cx + 3; x++) paint.set(x, y, at + i, Blocks.AIR);
                }
            }
            case SLALOM -> {
                for (int g = 0; g < 3; g++) {
                    boolean left = (g + k) % 2 == 0;
                    for (int x = cx - 3; x <= cx + 3; x++) if (left ? x < cx + 2 : x > cx - 2) for (int h = 1; h <= 6; h++) paint.set(x, y + h, z + 1 + g * 4, paint.wall());
                }
            }
            case LOCK -> {
                for (int dx = -1; dx <= 1; dx++) for (int dz = 0; dz <= 2; dz++) paint.set(cx + dx, y, z + 3 + dz, Blocks.GOLD_BLOCK);
                for (int x = cx - 3; x <= cx + 3; x++) for (int h = 1; h <= 6; h++) paint.set(x, y + h, z + 10, Blocks.IRON_BARS);
            }
            case HURDLES -> {
                for (int g = 0; g < 4; g++) for (int x = cx - 3; x <= cx + 3; x++) {
                    paint.set(x, y + 1, z + 1 + g * 3, in.theme.wallAlt);
                    if (g % 2 == 1 && (x + g) % 3 != 0) paint.set(x, y + 2, z + 1 + g * 3, in.theme.wallAlt);
                }
            }
            case GUARDS -> { for (int x : new int[]{cx - 3, cx + 3}) for (int h = 1; h <= 3; h++) paint.set(x, y + h, z + 6, in.theme.wallAlt); }
        }
    }

    /** Portal am Ende (nur Anzeige). */
    private void gate() {
        Vec3 c = end();
        slab(Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X), c, new Vector3f(-1.5f, 0, 0), new Vector3f(3, 4, 0.2f), new Quaternionf(), deco);
    }

    private void slab(BlockState s, Vec3 at, Vector3f off, Vector3f size, Quaternionf q, List<Entity> to) {
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.setBlockState(s);
        d.setTransformation(new Transformation(off, q, size, new Quaternionf()));
        d.setBrightnessOverride(new Brightness(12, 12));
        d.setPosRotInterpolationDuration(5);
        d.setPos(at.x, at.y, at.z);
        d.addTag("fs_deko");
        l.addFreshEntity(d);
        to.add(d);
    }

    // ── Spiel ───────────────────────────────────────────────────────────

    Vec3 end() { return new Vec3(cx + 0.5, y + 1, z0 + LEN - 2.5); }

    /** Wo betritt man den Flur? Wer spaeter kommt, steht vor der Wand. */
    Vec3 entry() { return new Vec3(cx + 0.5, y + 1, z0 + Math.max(3.5, Math.min(LEN - 8, front() + 6))); }

    /** Vorderkante der Wand ab z0. */
    double front() {
        long t = begin == NONE ? 0 : Tasks.tick - begin;
        return t < GRACE ? 0 : (t - GRACE) / (double) (limit - GRACE) * LEN;
    }

    boolean over() { return begin != NONE && Tasks.tick - begin >= limit; }

    String clock() {
        long s = begin == NONE ? limit / 20 : Math.max(0, (limit - (Tasks.tick - begin)) / 20);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private boolean box(ServerPlayer p) {
        return p.getX() > cx - 5 && p.getX() < cx + 6 && p.getZ() > z0 - 1 && p.getZ() < z0 + LEN + 1 && p.getY() > y - 30 && p.getY() < y + 10;
    }

    /** Ist dieser Spieler noch im Flur? */
    boolean holds(ServerPlayer p) { return p.level() == l && !passed.contains(p.getUUID()) && box(p); }

    void tick(List<ServerPlayer> inside) {
        if (done) return;
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : inside) if (holds(p)) here.add(p);
        if (here.isEmpty()) {
            // Alle durch (oder gefallen): kurz warten, dann ist der Flur Geschichte.
            if (inside.isEmpty()) return;
            if (lonely < 0) lonely = Tasks.tick;
            if (Tasks.tick - lonely > 40 || begin == NONE) finish();
            return;
        }
        lonely = -1;
        if (begin == NONE) {
            begin = Tasks.tick;
            for (ServerPlayer p : here) {
                Msg.title(p, Msg.t("LAUF", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(spikes ? "Die Wand kommt." : "Die Decke kommt.", ChatFormatting.RED), 5, 45, 10);
                Msg.privateSound(p, SoundEvents.WARDEN_EMERGE, 0.6f, 1.2f);
            }
        }
        long t = Tasks.tick - begin, left = limit - t;
        double f = front();
        if (left == 600 || left == 200) for (ServerPlayer p : here) Msg.title(p, Msg.t(String.valueOf(left / 20), ChatFormatting.RED, ChatFormatting.BOLD), Msg.t("Sekunden", ChatFormatting.GRAY), 2, 20, 6);
        if (f > 0) advance(f, here);
        for (int k = 0; k < parts.size(); k++) segment(k, here);
        if (Tasks.tick % 8 == 0) {
            Vec3 e = end();
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, e.x, e.y + 1.5, e.z, 6, 0.8, 1, 0.1, 0.04);
        }
        for (ServerPlayer p : here) {
            if (p.getZ() > z0 + LEN - 4 && p.getY() > y - 1) { pass(p); continue; }
            boolean fell = p.getY() < y - 4;
            if ((fell || p.getZ() < z0 + f - 0.2 || left <= 0) && Harder.mortal(p)) {
                Msg.actionbar(p, Msg.t(fell ? "Abgestürzt." : "Zu langsam.", ChatFormatting.DARK_RED));
                p.hurtServer(l, l.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            } else if (fell || p.getZ() < z0 + f - 0.2) {
                Vec3 e = entry();
                p.fallDistance = 0;
                p.teleportTo(l, e.x, e.y, e.z, Set.of(), 0f, 0f, true);
            }
        }
        if (left <= -20) finish();
    }

    /** Die Wand rueckt vor. */
    private void advance(double f, List<ServerPlayer> here) {
        if (Tasks.tick % 20 == 0) {
            BlockPos at = new BlockPos(cx, y + 2, (int) (z0 + f));
            l.playSound(null, at, spikes ? SoundEvents.PISTON_EXTEND : SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.8f, 0.5f);
        }
        if (Tasks.tick % 5 == 0) {
            l.sendParticles(spikes ? ParticleTypes.CRIT : ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + 0.5, y + 3, z0 + f + 0.6, 10, 1.6, 1.8, 0.2, 0.02);
            if (spikes) spikes(z0 + f);
        }
        if (!spikes) {
            // Eingestuerzte Reihen fuellen sich mit Schutt; knapp davor rieselt es.
            while (filled < (int) f - 1 && filled < LEN - 5) {
                int z = z0 + 1 + filled++;
                for (int x = cx - 3; x <= cx + 3; x++) for (int h = 1; h <= 6; h++) if (r.nextFloat() < 0.8f) paint.set(x, y + h, z, paint.wall());
                l.sendParticles(ParticleTypes.EXPLOSION, cx + 0.5, y + 2, z + 1, 3, 1.5, 1.5, 0.3, 0);
            }
            if (Tasks.tick % 4 == 0) l.sendParticles(ParticleTypes.WHITE_ASH, cx + 0.5, y + 6, z0 + f + 3, 14, 1.8, 0.2, 1.5, 0);
        }
    }

    private void spikes(double z) {
        if (wall.isEmpty()) {
            Vec3 at = new Vec3(cx + 0.5, y + 1, z);
            slab(Blocks.POLISHED_BLACKSTONE.defaultBlockState(), at, new Vector3f(-3.5f, 0, -0.5f), new Vector3f(7, 6, 0.5f), new Quaternionf(), wall);
            for (int x = 0; x < 4; x++) for (int h = 0; h < 3; h++)
                slab(Blocks.POINTED_DRIPSTONE.defaultBlockState(), at, new Vector3f(-3.3f + x * 1.75f, 1.6f + h * 1.9f, 0), new Vector3f(1.4f, 1.2f, 1.4f), new Quaternionf().rotateX((float) (Math.PI / 2)), wall);
            return;
        }
        for (Entity e : wall) e.setPos(cx + 0.5, y + 1, z);
    }

    private void segment(int k, List<ServerPlayer> here) {
        int z = segZ(k);
        if (parts.get(k) == Part.GUARDS && !spawned.contains(k)) {
            for (ServerPlayer p : here) if (p.getZ() > z - 4) {
                spawned.add(k);
                int n = 2 + in.rank.ordinal() / 3;
                for (int i = 0; i < n; i++) {
                    Mob m = in.mob(cx + 0.5 + (r.nextDouble() - 0.5) * 4, y + 1, z + 6 + r.nextDouble() * 3, in.theme.mobs.get(r.nextInt(in.theme.mobs.size())), 0.6, false);
                    if (m == null) continue;
                    m.addTag("fs_inst:" + in.gate.id);
                    m.setTarget(p);
                }
                break;
            }
        }
        if (parts.get(k) == Part.LOCK && !unlocked.contains(k)) {
            boolean on = false;
            for (ServerPlayer p : here) on |= Math.abs(p.getX() - cx - 0.5) < 1.7 && p.getZ() > z + 2.8 && p.getZ() < z + 6.2 && p.getY() < y + 2.5;
            hold[k] = on ? hold[k] + 1 : Math.max(0, hold[k] - 1);
            if (Tasks.tick % 10 == 0) {
                Effects.ring(l, new Vec3(cx + 0.5, y + 1, z + 4.5), 1.8, on ? ParticleTypes.FLAME : ParticleTypes.WAX_ON, 16);
                if (on) l.playSound(null, new BlockPos(cx, y + 1, z + 4), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1f, 0.8f + hold[k] * 0.01f);
            }
            if (hold[k] >= 50) {
                unlocked.add(k);
                for (int x = cx - 3; x <= cx + 3; x++) for (int h = 1; h <= 6; h++) paint.live(new BlockPos(x, y + h, z + 10), Blocks.AIR.defaultBlockState());
                l.playSound(null, new BlockPos(cx, y + 2, z + 10), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4f, 0.8f);
            }
        }
    }

    /** Admin: diesen Spieler sofort durch den Flur lassen. */
    boolean admit(ServerPlayer p) {
        if (done || !holds(p)) return false;
        pass(p);
        return true;
    }

    /** Am Ziel: hinein in den Dungeon. */
    private void pass(ServerPlayer p) {
        passed.add(p.getUUID());
        in.intoHall(p);
        Msg.privateSound(p, SoundEvents.PORTAL_TRAVEL, 0.4f, 1.6f);
        Msg.title(p, Msg.t("Geschafft!", ChatFormatting.GREEN, ChatFormatting.BOLD), Msg.t("Der Flur liegt hinter dir.", ChatFormatting.GRAY), 4, 25, 8);
    }

    private void finish() {
        done = true;
        close();
    }

    void close() {
        for (Entity e : wall) e.discard();
        for (Entity e : deco) e.discard();
        wall.clear();
        deco.clear();
    }
}
