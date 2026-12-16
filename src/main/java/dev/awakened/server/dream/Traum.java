package dev.awakened.server.dream;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ein Traum: die Gegend um das Bett, nachgebaut in der Dungeon-Welt, in
 * Traumfarben (das Traum-Biom toent Gras, Laub und Wasser), die Raender in
 * Schollen zerbrochen und nach oben getrieben, darueber das Spiegelbild der
 * Landschaft. Die Klarheit sinkt, Traumfunken fuellen sie, unter 30 % kippt
 * der Traum. Genug Funken oeffnen den Traumkern: ein klarer Traum.
 * <p>
 * Speicher: der Schnappschuss (etwa 60.000 Zustaende) lebt nur bis der Bau
 * fertig ist, danach bleiben ein paar hundert Oberflaechenpunkte.
 */
final class Traum {

    enum Gesetz {
        FEDERLEICHT("Federleicht", "Hier wiegt nichts etwas. Manche Funken schweben hoch oben."),
        SCHATTEN("Dein Schatten", "Dein Schatten geht deinen Weg nach. Lass ihn dich nicht einholen."),
        STILLSTAND("Wer stillsteht, verblasst", "Bleib in Bewegung, im Stehen schwindet die Klarheit schnell."),
        ZERFALL("Zerfall", "Die Ränder lösen sich auf. Die Mitte hält am längsten."),
        NEBEL("Nebelschlaf", "Dichter Nebel. Die Funken leuchten durch alles hindurch."),
        SCHLAFWANDLER("Schlafwandler", "Wer schleicht, findet doppelt. Wer rennt, wacht auf.");

        final String title, text;
        Gesetz(String t, String x) { title = t; text = x; }
    }

    /** Schnappschuss: Radius, Tiefe unter und Hoehe ueber den Fuessen. */
    static final int R = 24, DOWN = 6, UP = 18, H = DOWN + UP + 1, SIDE = 2 * R + 1;
    /** Spiegel: so weit ueber den Fuessen haengt die gespiegelte Landschaft. */
    static final int MIRROR = 46;
    static final double MAX = 100;

    final long id;
    final ServerLevel l;
    final RandomSource r;
    final Gesetz law;
    final Rank rank;
    /** Fuesse des Traeumers im Traum (Mitte). */
    final BlockPos c;
    final Set<UUID> players = new HashSet<>();
    /** Wer je drin war (fuer Belohnung und Anzeige). */
    final Set<UUID> dreamers = new HashSet<>();
    final ServerBossEvent bar;

    private BlockState[] snap;
    private final ArrayDeque<Runnable> jobs = new ArrayDeque<>();
    private final List<BlockPos> ground = new ArrayList<>();
    private final List<UUID> waiting = new ArrayList<>();
    boolean built, ended;
    /** Vorbereitet waehrend der Nacht: wartet fertig gebaut, bis der Schlaefer aufwacht (hoechstens 3 min). */
    boolean hold;
    /** Mitte ist das Bett: wer hineinkommt, liegt erst darin und wacht im Traum auf. */
    boolean bedWake;
    /** Bett des Schlaefers (Kopfteil): steht im Traum rosa an derselben Stelle, Kopf in der Mitte. */
    BlockState bedHead;
    final long made = Tasks.tick;
    long age, startAt;
    double clarity = MAX;
    int sparks, goal;
    boolean nightmare;
    /** Zerfall: Raender schon bis hierher weg (Abstand zur Mitte). */
    int edge = R + 2;
    private final int[] limit = new int[SIDE * SIDE];
    private final int[] lift = new int[SIDE * SIDE];

    final List<Funke> funken = new ArrayList<>();
    final Set<UUID> mahre = new HashSet<>();
    private Display.ItemDisplay kern;
    boolean kernOpen;
    final Map<UUID, Schatten> shadows = new HashMap<>();
    private final Map<UUID, Vec3> lastPos = new HashMap<>();
    private final Map<UUID, Integer> still = new HashMap<>();

    Traum(long id, ServerLevel dl, ServerLevel from, BlockPos feet, Gesetz law, Rank rank, RandomSource r) {
        this.id = id;
        this.l = dl;
        this.r = r;
        this.law = law;
        this.rank = rank;
        BlockPos o = Instances.allocate();
        this.c = new BlockPos(o.getX() + 64, Instances.FLOOR_Y + DOWN + 8, 64);
        this.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Klarheit"), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_10);
        capture(from, feet);
        plan();
    }

    // ── Schnappschuss und Bau ───────────────────────────────────────────

    private static int idx(int x, int y, int z) { return (y * SIDE + z) * SIDE + x; }

    /** Gegend um die Fuesse einlesen (geladene Chunks, ein Takt). */
    private void capture(ServerLevel from, BlockPos feet) {
        snap = new BlockState[SIDE * SIDE * H];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = 0; y < H; y++) for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
            m.set(feet.getX() - R + x, feet.getY() - DOWN + y, feet.getZ() - R + z);
            snap[idx(x, y, z)] = from.isLoaded(m) ? from.getBlockState(m) : Blocks.AIR.defaultBlockState();
        }
        // Inselform: Rand mit Wellen, aussen Schollen, die nach oben treiben
        long seed = r.nextLong();
        for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
            double dx = x - R, dz = z - R, a = Math.atan2(dz, dx);
            int lim = (int) Math.round(R - 3 + 2.2 * Math.sin(a * 3 + seed % 7) + 1.4 * Math.sin(a * 7 + seed % 5));
            limit[z * SIDE + x] = lim;
            double d = Math.sqrt(dx * dx + dz * dz);
            int gx = Math.floorDiv(x, 6), gz = Math.floorDiv(z, 6);
            long h = (gx * 73856093L) ^ (gz * 19349663L) ^ seed;
            int up = d > 11 ? (int) ((d - 11) / 4) + (int) Math.floorMod(h, 3L) : 0;
            lift[z * SIDE + x] = up;
        }
    }

    private void plan() {
        for (int y = 0; y < H; y++) {
            int yy = y;
            jobs.add(() -> layer(yy));
        }
        jobs.add(this::mirror);
        jobs.add(this::lights);
        jobs.add(() -> {
            try {
                var biome = l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                        .get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.Identifier.fromNamespaceAndPath("awakened", "traumwelt")));
                biome.ifPresent(this::paintBiome);
            } catch (Exception e) {
                dev.awakened.server.Awakened.LOG.error("Traum-Biom", e);
            }
        });
    }

    /** Biom direkt auf den Chunks setzen (der Befehl verlangt voll geladene Chunks, hier ist beim Bau noch niemand). */
    private void paintBiome(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> b) {
        int x0 = c.getX() - R - 4, x1 = c.getX() + R + 4, z0 = c.getZ() - R - 4, z1 = c.getZ() + R + 4;
        int y0 = Math.max(l.getMinY(), c.getY() - DOWN - 12), y1 = Math.min(l.getMaxY(), c.getY() + MIRROR + 8);
        List<net.minecraft.world.level.chunk.ChunkAccess> done = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            var ch = l.getChunk(cx, cz);
            ch.fillBiomesFromNoise((qx, qy, qz) -> {
                int bx = net.minecraft.core.QuartPos.toBlock(qx), by = net.minecraft.core.QuartPos.toBlock(qy), bz = net.minecraft.core.QuartPos.toBlock(qz);
                return bx >= x0 - 3 && bx <= x1 && by >= y0 - 3 && by <= y1 && bz >= z0 - 3 && bz <= z1 ? b : ch.getNoiseBiome(qx, qy, qz);
            });
            ch.markUnsaved();
            done.add(ch);
        }
        l.getChunkSource().chunkMap.resendBiomesForChunks(done);
    }

    /** Eine Schicht setzen; Bloecke ohne Nachbar-Updates, Laub bleibt. */
    private void layer(int y) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
            int k = z * SIDE + x;
            double dx = x - R, dz = z - R, d = Math.sqrt(dx * dx + dz * dz);
            if (d > limit[k]) continue;
            // Unterseite laeuft nach aussen spitz zu
            if (y < DOWN * (d / R) * 0.9) continue;
            BlockState s = dream(snap[idx(x, y, z)]);
            if (s == null || s.isAir()) continue;
            m.set(c.getX() - R + x, c.getY() - DOWN + y + lift[k], c.getZ() - R + z);
            l.setBlock(m, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Gespiegelte Landschaft als Himmel: nur Oberflaeche und alles darueber. */
    private void mirror() {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int top = c.getY() + MIRROR;
        for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
            int k = z * SIDE + x;
            double dx = x - R, dz = z - R;
            if (Math.sqrt(dx * dx + dz * dz) > limit[k] + 4) continue;
            for (int y = DOWN - 2; y < H; y++) {
                BlockState s = dream(snap[idx(x, y, z)]);
                if (s == null || s.isAir()) continue;
                m.set(c.getX() - R + x, top - (y - DOWN), c.getZ() - R + z);
                l.setBlock(m, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** Licht ueber der Oberflaeche (die Dungeon-Welt hat kein Himmelslicht) und Punkte fuer Funken. */
    private void lights() {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
            int k = z * SIDE + x;
            double dx = x - R, dz = z - R, d = Math.sqrt(dx * dx + dz * dz);
            if (d > limit[k] - 1) continue;
            int wx = c.getX() - R + x, wz = c.getZ() - R + z;
            int hi = -1;
            for (int y = c.getY() + UP + lift[k]; y >= c.getY() - DOWN; y--) {
                m.set(wx, y, wz);
                BlockState s = l.getBlockState(m);
                if (!s.isAir() && s.isSolidRender()) { hi = y; break; }
            }
            if (hi < 0) continue;
            if ((x % 5 == 0) && (z % 5 == 0)) {
                m.set(wx, hi + 3, wz);
                if (l.getBlockState(m).isAir()) l.setBlock(m, Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, 13), Block.UPDATE_CLIENTS);
            }
            m.set(wx, hi + 1, wz);
            if (l.getBlockState(m).isAir() && l.getBlockState(m.above()).isAir() && r.nextInt(3) == 0) ground.add(new BlockPos(wx, hi + 1, wz));
        }
        snap = null; // nicht mehr gebraucht
        if (ground.isEmpty()) ground.add(c);
    }

    /** Traumfarben: Formen bleiben, Stoffe werden weich und hell. null = weglassen. */
    BlockState dream(BlockState s) {
        if (s == null || s.isAir()) return null;
        Block b = s.getBlock();
        if (s.getFluidState().is(Fluids.LAVA) || s.getFluidState().is(Fluids.FLOWING_LAVA)) return Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        if (b == Blocks.WATER) return s.getFluidState().isSource() ? Blocks.WATER.defaultBlockState() : null;
        if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, false);
        if (s.is(BlockTags.BEDS)) return Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.PINK).defaultBlockState();
        if (s.hasBlockEntity()) return Blocks.AMETHYST_BLOCK.defaultBlockState();
        if (b instanceof FallingBlock) return (s.is(BlockTags.SAND) ? Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.PINK) : Blocks.CALCITE).defaultBlockState();
        if (s.is(BlockTags.LEAVES)) return b == Blocks.CHERRY_LEAVES || b == Blocks.FLOWERING_AZALEA_LEAVES ? keep(s) : keep(Blocks.OAK_LEAVES.withPropertiesOf(s));
        if (s.is(BlockTags.LOGS)) return Blocks.CHERRY_LOG.withPropertiesOf(s);
        if (s.is(BlockTags.PLANKS)) return Blocks.CHERRY_PLANKS.defaultBlockState();
        if (s.is(BlockTags.WOODEN_STAIRS)) return Blocks.CHERRY_STAIRS.withPropertiesOf(s);
        if (s.is(BlockTags.WOODEN_SLABS)) return Blocks.CHERRY_SLAB.withPropertiesOf(s);
        if (s.is(BlockTags.WOODEN_FENCES)) return Blocks.CHERRY_FENCE.withPropertiesOf(s);
        if (b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.ROOTED_DIRT || b == Blocks.MUD || b == Blocks.PODZOL || b == Blocks.DIRT_PATH || b == Blocks.FARMLAND)
            return Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.PINK).defaultBlockState();
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || b == Blocks.COBBLESTONE || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.STONE_BRICKS || b == Blocks.COBBLED_DEEPSLATE)
            return (r.nextInt(14) == 0 ? Blocks.AMETHYST_BLOCK : Blocks.CALCITE).defaultBlockState();
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (name.endsWith("_ore")) return Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        if (s.getLightEmission() > 0 && !s.isSolidRender()) return Blocks.END_ROD.defaultBlockState();
        if (s.isSignalSource()) return null;
        return s;
    }

    private static BlockState keep(BlockState s) { return s.hasProperty(BlockStateProperties.PERSISTENT) ? s.setValue(BlockStateProperties.PERSISTENT, true) : s; }

    // ── Spieler ─────────────────────────────────────────────────────────

    Vec3 start() { return new Vec3(c.getX() + 0.5, c.getY() + 0.05, c.getZ() + 0.5); }

    void join(ServerPlayer p) {
        dreamers.add(p.getUUID());
        if (!built) { if (!waiting.contains(p.getUUID())) waiting.add(p.getUUID()); return; }
        in(p);
    }

    private void in(ServerPlayer p) {
        Vec3 s = start();
        Instances.enter(p, l, s, p.getYRot());
        players.add(p.getUUID());
        bar.addPlayer(p);
        Msg.title(p, Msg.t("TRAUM", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), Msg.t(law.title, ChatFormatting.WHITE), 10, 70, 20);
        Msg.sys(p, Component.empty().append(Msg.t("Traumgesetz: " + law.title + ". ", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)).append(Msg.t(law.text, ChatFormatting.GRAY)));
        Msg.sys(p, Msg.t("Sammle Traumfunken, sie halten dich klar. Bei " + goal + " Funken öffnet sich der Traumkern in der Mitte. /traum aufwachen beendet den Traum.", ChatFormatting.GRAY));
        Msg.privateSound(p, SoundEvents.PORTAL_TRAVEL, 0.25f, 1.8f);
        p.fallDistance = 0;
        p.removeEffect(MobEffects.BLINDNESS);
        // Wie eingeschlafen und anderswo aufgewacht: kurz im Traumbett liegen, dann aufstehen.
        if (bedWake && l.getBlockState(c).is(BlockTags.BEDS)) {
            p.startSleeping(c);
            Tasks.later(50, () -> { if (p.isSleeping() && p.level() == l) p.stopSleepInBed(true, true); });
        }
    }

    /** Das eigene Bett als rosa Traumbett (alle anderen Betten bleiben Wolle, sie wuerden hier explodieren). */
    private void placeBed() {
        if (bedHead == null || !bedHead.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return;
        BlockState pink = Blocks.BED.pick(net.minecraft.world.item.DyeColor.PINK).withPropertiesOf(bedHead).setValue(BlockStateProperties.OCCUPIED, false);
        BlockPos foot = c.relative(bedHead.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        l.setBlock(foot, pink.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), Block.UPDATE_CLIENTS);
        l.setBlock(c, pink.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), Block.UPDATE_CLIENTS);
    }

    /** Vorbereiteten Traum freigeben: ab jetzt laeuft er. */
    void release() {
        hold = false;
        startAt = Tasks.tick;
    }

    /** Einer wacht auf (Ende, Befehl, Sturz ins Leere). */
    void wake(ServerPlayer p, boolean lucid, String why) {
        if (!players.remove(p.getUUID())) return;
        bar.removePlayer(p);
        Schatten sh = shadows.remove(p.getUUID());
        if (sh != null) sh.discard();
        p.removeEffect(MobEffects.JUMP_BOOST);
        p.removeEffect(MobEffects.SLOW_FALLING);
        p.removeEffect(MobEffects.DARKNESS);
        Traeume.reward(p, this, lucid, why);
        if (p.level() == l) Instances.leave(p);
        p.fallDistance = 0;
    }

    List<ServerPlayer> online() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID u : players) {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
            if (p != null && p.level() == l) out.add(p);
        }
        return out;
    }

    // ── Takt ────────────────────────────────────────────────────────────

    /** false = Traum ist vorbei und kann weg. */
    boolean tick() {
        if (ended) return false;
        if (!built) {
            for (int k = 0; k < 2 && !jobs.isEmpty(); k++) jobs.poll().run();
            if (!jobs.isEmpty()) return true;
            built = true;
            startAt = Tasks.tick;
            goal = 14 + 6 * Math.max(0, dreamers.size() - 1);
            placeBed();
            for (UUID u : waiting) {
                ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
                if (p != null && p.isAlive()) in(p);
            }
            waiting.clear();
            if (players.isEmpty() && !hold) { end(); return false; }
            return true;
        }
        if (hold) {
            if (Tasks.tick - made > 20L * 60 * 3) { end(); return false; }
            return true;
        }
        age++;
        List<ServerPlayer> in = new ArrayList<>();
        for (UUID u : new ArrayList<>(players)) {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
            if (p == null || p.level() != l) { players.remove(u); continue; }
            in.add(p);
        }
        if (in.isEmpty()) { end(); return false; }
        for (ServerPlayer p : in) {
            // Ins Leere gefallen: zurueck zur Mitte, das kostet Klarheit
            if (p.getY() < c.getY() - DOWN - 14) {
                p.teleportTo(l, start().x, start().y, start().z, Set.of(), p.getYRot(), 0f, true);
                p.fallDistance = 0;
                clarity -= 15;
                Msg.actionbar(p, Msg.t("Du fällst aus dem Traum ... und wieder hinein. -15 Klarheit", ChatFormatting.LIGHT_PURPLE));
                Msg.privateSound(p, SoundEvents.PHANTOM_FLAP, 0.8f, 0.6f);
            }
        }
        laws(in);
        drain(in);
        sparks(in);
        dreamMobs(in);
        kern(in);
        ambient(in);
        if (age % 10 == 0) showBar();
        if (clarity <= 0) {
            for (ServerPlayer p : in) Msg.title(p, Msg.t("AUFGEWACHT", ChatFormatting.GRAY, ChatFormatting.BOLD), Msg.t("Die Klarheit ist verflogen.", ChatFormatting.DARK_GRAY), 5, 50, 15);
            for (ServerPlayer p : in) wake(p, false, "verblasst");
            end();
            return false;
        }
        if (age > 20L * 60 * 10) {
            for (ServerPlayer p : in) wake(p, false, "morgen");
            end();
            return false;
        }
        return true;
    }

    private void drain(List<ServerPlayer> in) {
        if (age % 30 == 0) clarity -= 1;
        for (ServerPlayer p : in) {
            if (law == Gesetz.STILLSTAND && age % 20 == 0) {
                Vec3 was = lastPos.put(p.getUUID(), p.position());
                boolean moved = was == null || was.distanceToSqr(p.position()) > 0.6;
                int n = moved ? 0 : still.merge(p.getUUID(), 1, Integer::sum);
                if (moved) still.remove(p.getUUID());
                if (n >= 1) { clarity -= 1.5; if (n == 1) Msg.actionbar(p, Msg.t("Du verblasst im Stehen ...", ChatFormatting.GRAY)); }
            }
            if (law == Gesetz.SCHLAFWANDLER && p.isSprinting() && age % 20 == 0) clarity -= 0.8;
        }
        if (!nightmare && clarity < 30) {
            nightmare = true;
            bar.setColor(BossEvent.BossBarColor.RED);
            for (ServerPlayer p : in) {
                Msg.title(p, Msg.t("ALBTRAUM", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Der Traum kippt. Besiege die Mahre, sie geben Klarheit.", ChatFormatting.GRAY), 5, 50, 15);
                Msg.privateSound(p, SoundEvents.WITHER_AMBIENT, 0.5f, 0.6f);
            }
        } else if (nightmare && clarity > 45) {
            nightmare = false;
            bar.setColor(BossEvent.BossBarColor.PINK);
            for (UUID u : new ArrayList<>(mahre)) { Entity e = l.getEntity(u); if (e != null) { burst(e.position().add(0, 0.5, 0)); e.discard(); } }
            mahre.clear();
            for (ServerPlayer p : in) Msg.actionbar(p, Msg.t("Der Albtraum weicht.", ChatFormatting.LIGHT_PURPLE));
        }
        clarity = Math.min(MAX, clarity);
    }

    private void showBar() {
        float f = (float) Math.max(0, Math.min(1, clarity / MAX));
        bar.setProgress(f);
        bar.setName(Component.empty().append(Msg.t(nightmare ? "Albtraum" : "Klarheit", nightmare ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                .append(Msg.t("  " + (int) Math.ceil(clarity) + " %   Funken " + sparks + "/" + goal, ChatFormatting.WHITE)));
    }

    // ── Traumfunken ─────────────────────────────────────────────────────

    final class Funke {
        final Vec3 pos;
        boolean taken;
        Display.ItemDisplay show;
        Funke(Vec3 pos) { this.pos = pos; }

        void tick() {
            if (taken) return;
            if ((show == null || show.isRemoved()) && age % 10 == 0 && l.isPositionEntityTicking(BlockPos.containing(pos))) {
                show = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
                if (show == null) return;
                show.setItemStack(new ItemStack(Items.AMETHYST_SHARD));
                show.setPos(pos.x, pos.y, pos.z);
                show.setBrightnessOverride(new Brightness(15, 15));
                show.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
                show.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
                if (law == Gesetz.NEBEL) { show.setGlowingTag(true); show.setGlowColorOverride(0xFFB3F0); }
                show.addTag("fs_deko");
                show.addTag("fs_traum");
                l.addFreshEntity(show);
            }
            if (age % 8 == 0) l.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 1, 0.15, 0.2, 0.15, 0.01);
        }
        boolean near(ServerPlayer q) { return !taken && q.position().add(0, 0.9, 0).distanceToSqr(pos) < 2.6; }
        void take() { taken = true; if (show != null) show.discard(); }
    }

    private void sparks(List<ServerPlayer> in) {
        int want = 4 + 2 * in.size();
        funken.removeIf(f -> f.taken);
        if (funken.size() < want && age % 40 == 0) {
            BlockPos g = ground.get(r.nextInt(ground.size()));
            double dx = g.getX() - c.getX(), dz = g.getZ() - c.getZ();
            if (Math.sqrt(dx * dx + dz * dz) < edge - 2) {
                double up = law == Gesetz.FEDERLEICHT && r.nextBoolean() ? 3 + r.nextInt(5) : 0.6;
                funken.add(new Funke(new Vec3(g.getX() + 0.5, g.getY() + up, g.getZ() + 0.5)));
            }
        }
        for (Funke f : funken) {
            f.tick();
            for (ServerPlayer p : in) if (f.near(p)) {
                f.take();
                int n = law == Gesetz.SCHLAFWANDLER && p.isShiftKeyDown() ? 2 : 1;
                spark(p, n, 6);
                break;
            }
        }
    }

    /** Funken gutschreiben (auch Admin und Mahre). */
    void spark(ServerPlayer p, int n, double clear) {
        sparks += n;
        clarity = Math.min(MAX, clarity + clear);
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f + Math.min(0.8f, sparks * 0.03f));
        burst(p.position().add(0, 1, 0));
        if (sparks >= goal && !kernOpen) openKern();
    }

    // ── Traumgesetze ────────────────────────────────────────────────────

    private void laws(List<ServerPlayer> in) {
        switch (law) {
            case FEDERLEICHT -> {
                if (age % 40 == 1) for (ServerPlayer p : in) {
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 60, 2, true, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
                }
            }
            case NEBEL -> {
                if (age % 200 == 20) for (ServerPlayer p : in) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, true, false));
            }
            case SCHATTEN -> {
                for (ServerPlayer p : in) {
                    Schatten s = shadows.get(p.getUUID());
                    if (age < 200) continue;
                    if (s == null || s.isRemoved()) { s = Schatten.spawn(l, p, id); shadows.put(p.getUUID(), s); continue; }
                    if (s.follow(p)) {
                        clarity -= 15;
                        Msg.title(p, Msg.t("", ChatFormatting.BLACK), Msg.t("Dein Schatten hat dich eingeholt. -15 Klarheit", ChatFormatting.DARK_PURPLE), 0, 30, 10);
                        Msg.privateSound(p, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.7f);
                    }
                }
            }
            case ZERFALL -> {
                if (age % 300 == 0 && edge > 9) crumble(edge - 2, in);
            }
            default -> {}
        }
    }

    /** Alles ausserhalb von "to" loest sich auf. */
    private void crumble(int to, List<ServerPlayer> in) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int from = edge;
        edge = to;
        for (int z = -R - 1; z <= R + 1; z++) for (int x = -R - 1; x <= R + 1; x++) {
            double d = Math.sqrt(x * x + z * z);
            if (d < to || d > from + 1) continue;
            for (int y = c.getY() - DOWN; y <= c.getY() + UP + 8; y++) {
                m.set(c.getX() + x, y, c.getZ() + z);
                if (!l.getBlockState(m).isAir()) l.setBlock(m, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (r.nextInt(6) == 0) l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.getX() + x + 0.5, c.getY() + 1, c.getZ() + z + 0.5, 6, 0.4, 0.6, 0.4, 0.02);
        }
        ground.removeIf(g -> { double dx = g.getX() - c.getX(), dz = g.getZ() - c.getZ(); return Math.sqrt(dx * dx + dz * dz) >= to - 1; });
        if (ground.isEmpty()) ground.add(c);
        for (ServerPlayer p : in) Msg.actionbar(p, Msg.t("Die Ränder lösen sich ...", ChatFormatting.LIGHT_PURPLE));
        if (!in.isEmpty()) l.playSound(null, c, SoundEvents.AMETHYST_CLUSTER_BREAK, net.minecraft.sounds.SoundSource.AMBIENT, 2f, 0.5f);
    }

    // ── Albtraum ────────────────────────────────────────────────────────

    private void dreamMobs(List<ServerPlayer> in) {
        mahre.removeIf(u -> { Entity e = l.getEntity(u); return e == null || !e.isAlive(); });
        if (!nightmare || age % 60 != 0) return;
        if (mahre.size() >= 1 + 2 * in.size()) return;
        ServerPlayer t = in.get(r.nextInt(in.size()));
        Vec3 at = t.position().add(r.nextInt(13) - 6, 4 + r.nextInt(3), r.nextInt(13) - 6);
        boolean big = mahre.size() == 0 && r.nextInt(3) == 0;
        Mob m = Mobs.spawn(l, at.x, at.y, at.z, big ? "traum_alb" : "traum_mahr", rank, 0.6 + 0.3 * in.size());
        if (m == null) return;
        m.addTag("fs_traum:" + id);
        m.setTarget(t);
        mahre.add(m.getUUID());
        l.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.02);
    }

    /** Ein Mahr ist gefallen (aus Traeume). */
    void mahrDown(Entity e, ServerPlayer by) {
        mahre.remove(e.getUUID());
        if (by != null && players.contains(by.getUUID())) spark(by, 1, 10);
        else clarity = Math.min(MAX, clarity + 10);
    }

    // ── Traumkern ───────────────────────────────────────────────────────

    private void openKern() {
        kernOpen = true;
        kern = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (kern != null) {
            kern.setItemStack(new ItemStack(Items.NETHER_STAR));
            kern.setPos(c.getX() + 0.5, c.getY() + 1.6, c.getZ() + 0.5);
            kern.setBrightnessOverride(new Brightness(15, 15));
            kern.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            kern.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(2.2f, 2.2f, 2.2f), new Quaternionf()));
            kern.setGlowingTag(true);
            kern.setGlowColorOverride(0xFFC6F5);
            kern.addTag("fs_deko");
            kern.addTag("fs_traum");
            l.addFreshEntity(kern);
        }
        for (ServerPlayer p : online()) {
            Msg.title(p, Msg.t("DER TRAUMKERN", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), Msg.t("Geh zur Mitte für einen klaren Traum. Jeder weitere Funke zählt mit.", ChatFormatting.GRAY), 5, 60, 15);
            Msg.privateSound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.4f);
        }
    }

    private void kern(List<ServerPlayer> in) {
        if (!kernOpen) return;
        Vec3 k = new Vec3(c.getX() + 0.5, c.getY() + 1.6, c.getZ() + 0.5);
        if (age % 4 == 0) for (int i = 0; i < 6; i++) {
            double a = age * 0.08 + i * Math.PI / 3;
            l.sendParticles(ParticleTypes.END_ROD, k.x + Math.cos(a) * 1.6, k.y - 1 + (age % 40) / 20.0, k.z + Math.sin(a) * 1.6, 1, 0, 0, 0, 0);
        }
        if (kern != null && age % 40 == 0) {
            kern.setTransformationInterpolationDelay(0);
            kern.setTransformationInterpolationDuration(40);
            kern.setTransformation(new Transformation(new Vector3f(0, (float) Math.sin(age / 40.0) * 0.2f, 0), new Quaternionf().rotateY(age * 0.04f), new Vector3f(2.2f, 2.2f, 2.2f), new Quaternionf()));
        }
        boolean any = false;
        for (ServerPlayer p : in) if (p.position().distanceToSqr(k.subtract(0, 1.2, 0)) < 5) { any = true; break; }
        if (!any) return;
        for (ServerPlayer p : in) {
            Msg.title(p, Msg.t("KLARER TRAUM", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), Msg.t(sparks + " Traumfunken", ChatFormatting.WHITE), 5, 70, 20);
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.3f);
        }
        for (ServerPlayer p : new ArrayList<>(in)) wake(p, true, "klar");
        end();
    }

    // ── Stimmung ────────────────────────────────────────────────────────

    private void ambient(List<ServerPlayer> in) {
        if (age % 5 != 0) return;
        for (ServerPlayer p : in) {
            l.sendParticles(nightmare ? ParticleTypes.ASH : ParticleTypes.CHERRY_LEAVES, p.getX(), p.getY() + 6, p.getZ(), 3, 9, 3, 9, 0.01);
            if (age % 20 == 0) l.sendParticles(nightmare ? ParticleTypes.SOUL : ParticleTypes.GLOW, p.getX(), p.getY() + 2, p.getZ(), 2, 7, 2, 7, 0.01);
        }
    }

    private void burst(Vec3 at) { l.sendParticles(ParticleTypes.WAX_ON, at.x, at.y, at.z, 10, 0.3, 0.4, 0.3, 0.5); }

    // ── Ende ────────────────────────────────────────────────────────────

    void end() {
        if (ended) return;
        ended = true;
        for (ServerPlayer p : online()) wake(p, false, "ende");
        players.clear();
        bar.removeAllPlayers();
        for (Funke f : funken) if (f.show != null) f.show.discard();
        funken.clear();
        if (kern != null) kern.discard();
        for (Schatten s : shadows.values()) s.discard();
        shadows.clear();
        for (UUID u : mahre) { Entity e = l.getEntity(u); if (e != null) e.discard(); }
        mahre.clear();
        snap = null;
        jobs.clear();
    }

    String info() {
        if (!built) return "entsteht";
        return law.title + ", Klarheit " + (int) clarity + " %, Funken " + sparks + "/" + goal + (nightmare ? ", Albtraum" : "") + (kernOpen ? ", Kern offen" : "");
    }

    // Fuer Tests
    BlockPos center() { return c; }
    int groundCount() { return ground.size(); }
    List<BlockPos> ground() { return ground; }
}
