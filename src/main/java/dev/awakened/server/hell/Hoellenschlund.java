package dev.awakened.server.hell;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.dungeon.Theme;
import dev.awakened.server.i18n.Lang;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hoellenschlund: eine eigene, offene Hoellenwelt (Dimension awakened:hoelle, Gelaende wie die
 * Oberwelt, aber aus Netherrack, mit Lavameeren und Nether-Biomen). Nur per Admin-Befehl hinein,
 * kein Ausgang: wer faellt, steht drinnen wieder auf, wer flieht (Portal, Befehl, Perle, Flug),
 * wird zurueckgeholt. Endlose Wellen, jede staerker als die vorige. Freilassen nur per Admin-Befehl.
 * Ein gemeinsamer Ort fuer alle Gefangenen; die Karte bleibt erhalten (wird nicht geleert).
 */
public final class Hoellenschlund {
    private Hoellenschlund() {}

    public static final ResourceKey<Level> HOELLE = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Awakened.ID, "hoelle"));
    /** Halbe Kantenlaenge der Karte (Bloecke vom Ursprung). */
    public static final int RADIUS = 176;
    static final String TAG = "fs_hoelle";
    private static final double GROWTH = 1.08;

    /** Online-Gefangene (schneller Blick ohne Map-Suche). */
    private static final Set<UUID> BOUND = new HashSet<>();
    private static final List<Mob> ALIVE = new ArrayList<>();
    private static final Set<UUID> ALIVE_IDS = new HashSet<>();
    private static final RandomSource R = RandomSource.create();
    private static long nextWave, graceUntil;
    private static ServerBossEvent barDe, barEn;

    public static void init() {
        Tasks.everyTick(Hoellenschlund::tick);
        Hooks.IN_INSTANCE.add(Hoellenschlund::bound);
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> Tasks.later(5, () -> joined(h.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { BOUND.remove(h.player.getUUID()); bars(h.player, false); });
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> !(e instanceof ServerPlayer p && bound(p) && p.level().dimension() == HOELLE && revive(p)));
        // Gegner aus frueheren Laeufen (gespeicherte Chunks) gehoeren zu keiner Welle mehr
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (l.dimension() == HOELLE && e.entityTags().contains(TAG) && !ALIVE_IDS.contains(e.getUUID())) e.discard();
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("fa")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("hoelle")
                        .executes(c -> { list(c.getSource()); return 1; })
                        .then(Commands.literal("rein").then(Commands.argument("spieler", EntityArgument.players())
                                .executes(c -> { reply(c.getSource(), imprison(EntityArgument.getPlayers(c, "spieler"), null)); return 1; })
                                .then(Commands.argument("rang", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Rank.values()).map(Enum::name), b))
                                        .executes(c -> { reply(c.getSource(), imprison(EntityArgument.getPlayers(c, "spieler"), Rank.parse(StringArgumentType.getString(c, "rang"), Rank.C))); return 1; }))))
                        .then(Commands.literal("frei").then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Store.world.hoelle.values().stream().map(g -> g.name).toList(), b))
                                .executes(c -> { reply(c.getSource(), free(c.getSource().getServer(), StringArgumentType.getString(c, "name"))); return 1; })))
                        .then(Commands.literal("liste").executes(c -> { list(c.getSource()); return 1; }))
                        .then(Commands.literal("welle").then(Commands.argument("nummer", IntegerArgumentType.integer(0, 10000)).executes(c -> {
                            Store.world.hoelleWelle = IntegerArgumentType.getInteger(c, "nummer");
                            nextWave = Tasks.tick;
                            graceUntil = 0;
                            Store.saveWorld();
                            reply(c.getSource(), "Nächste Welle: " + (Store.world.hoelleWelle + 1));
                            return 1;
                        })))
                        .then(Commands.literal("besuchen").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            ServerLevel l = level(p.level().getServer());
                            if (l == null) { reply(c.getSource(), "Die Höllenwelt fehlt (Datenpaket?)."); return 0; }
                            Vec3 at = spot(l, origin(l), 24);
                            p.teleportTo(l, at.x, at.y, at.z, Set.of(), p.getYRot(), 0f, true);
                            reply(c.getSource(), "Du schaust dir den Höllenschlund an (du bist nicht gefangen).");
                            return 1;
                        })))));
    }

    // ---------------------------------------------------------------- Abfragen

    public static boolean bound(ServerPlayer p) { return p != null && BOUND.contains(p.getUUID()); }

    public static ServerLevel level(MinecraftServer s) { return s.getLevel(HOELLE); }

    static boolean en(ServerPlayer p) { return Lang.english(p); }

    private static void reply(CommandSourceStack s, String t) { s.sendSuccess(() -> Msg.t(t, ChatFormatting.GOLD), false); }

    // ---------------------------------------------------------------- Ort

    /** Mittelpunkt der Karte: beim ersten Mal ein Stueck festes Land in der Naehe von 0/0 suchen (nur Rauschen, kein Chunk-Laden). */
    static BlockPos origin(ServerLevel l) {
        var w = Store.world;
        if (!w.hoelleSet) {
            var gen = l.getChunkSource().getGenerator();
            var rs = l.getChunkSource().randomState();
            var biomes = gen.getBiomeSource().createUncachedResolver(rs);
            int sea = gen.getSeaLevel(), bx = 0, bz = 0, best = Integer.MIN_VALUE;
            long t0 = System.nanoTime();
            outer:
            for (int ring = 0; ring <= 24; ring++) {
                int n = Math.max(1, ring * 8);
                for (int k = 0; k < n; k++) {
                    double a = Math.PI * 2 * k / n;
                    int x = (int) (Math.cos(a) * ring * 96), z = (int) (Math.sin(a) * ring * 96);
                    int h = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, l, rs);
                    int lo = h, hi = h;
                    for (int[] o : new int[][]{{24, 0}, {-24, 0}, {0, 24}, {0, -24}}) {
                        int q = gen.getBaseHeight(x + o[0], z + o[1], Heightmap.Types.OCEAN_FLOOR_WG, l, rs);
                        lo = Math.min(lo, q); hi = Math.max(hi, q);
                    }
                    if (lo <= sea + 3) continue;
                    // Moeglichst viel roter Karmesinwald rund um den Mittelpunkt (nur Biom-Rauschen, schnell)
                    int red = 0, grey = 0;
                    for (int gx = -2; gx <= 2; gx++) for (int gz = -2; gz <= 2; gz++) {
                        var b = biomes.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x + gx * 48), net.minecraft.core.QuartPos.fromBlock(sea + 16), net.minecraft.core.QuartPos.fromBlock(z + gz * 48));
                        if (b.is(net.minecraft.world.level.biome.Biomes.CRIMSON_FOREST)) red++;
                        else if (b.is(net.minecraft.world.level.biome.Biomes.BASALT_DELTAS)) grey++;
                    }
                    int score = 200 + red * 6 - grey * 3 - (hi - lo);
                    if (score > best) { best = score; bx = x; bz = z; }
                    if (red >= 12 && hi - lo < 12) break outer;
                }
            }
            w.hoelleX = bx;
            w.hoelleZ = bz;
            w.hoelleSet = true;
            Store.saveWorld();
            Awakened.LOG.info("[Hölle] Ursprung {} {} (Wert {}, {} ms)", bx, bz, best, (System.nanoTime() - t0) / 1_000_000);
        }
        return new BlockPos(w.hoelleX, 0, w.hoelleZ);
    }

    /** Sicherer Platz auf der Oberflaeche (kein Lava, kein Feuer, zwei Bloecke Luft). Laedt den Chunk. */
    static Vec3 spot(ServerLevel l, BlockPos c, int r) {
        int sea = l.getChunkSource().getGenerator().getSeaLevel();
        for (int t = 0; t < 16; t++) {
            int x = c.getX() + (t == 0 ? 0 : R.nextInt(r * 2 + 1) - r), z = c.getZ() + (t == 0 ? 0 : R.nextInt(r * 2 + 1) - r);
            if (Math.hypot(x - Store.world.hoelleX, z - Store.world.hoelleZ) > RADIUS - 8) continue;
            l.getChunk(x >> 4, z >> 4);
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos at = new BlockPos(x, y, z);
            BlockState below = l.getBlockState(at.below());
            if (y <= sea || y > l.getMaxY() - 3 || !below.getFluidState().isEmpty() || below.isAir() || below.is(BlockTags.FIRE)) continue;
            if (!l.getBlockState(at).isAir() || !l.getBlockState(at.above()).isAir()) continue;
            return new Vec3(x + 0.5, y, z + 0.5);
        }
        // Notfall: kleine Insel aus Schwarzstein ueber der Lava
        int x = c.getX(), z = c.getZ();
        l.getChunk(x >> 4, z >> 4);
        int y = Math.max(l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), sea + 1);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            l.setBlockAndUpdate(new BlockPos(x + dx, y - 1, z + dz), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            l.setBlockAndUpdate(new BlockPos(x + dx, y, z + dz), Blocks.AIR.defaultBlockState());
            l.setBlockAndUpdate(new BlockPos(x + dx, y + 1, z + dz), Blocks.AIR.defaultBlockState());
        }
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    private static void put(ServerPlayer p, ServerLevel l) {
        Vec3 at = spot(l, origin(l), 40);
        p.teleportTo(l, at.x, at.y, at.z, Set.<Relative>of(), R.nextFloat() * 360, 0f, true);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
    }

    // ---------------------------------------------------------------- Einsperren und Freilassen

    static String imprison(Collection<ServerPlayer> ps, Rank rank) {
        if (ps.isEmpty()) return "Niemand.";
        ServerLevel l = level(ps.iterator().next().level().getServer());
        if (l == null) return "Die Höllenwelt fehlt (Datenpaket nicht geladen?).";
        if (rank != null) Store.world.hoelleRang = rank.name();
        List<String> sent = new ArrayList<>(), skip = new ArrayList<>();
        for (ServerPlayer p : ps) {
            String key = p.getUUID().toString();
            if (Store.world.hoelle.containsKey(key)) { skip.add(p.getGameProfile().name() + " (schon drin)"); continue; }
            if (dev.awakened.server.pvp.Duel.fighting(p) || Hooks.inDuel.test(p)) { skip.add(p.getGameProfile().name() + " (im Duell)"); continue; }
            Gefangener g = new Gefangener();
            g.name = p.getGameProfile().name();
            g.gm = p.gameMode().getName();
            g.since = System.currentTimeMillis();
            // Rueckkehrpunkt: aus einem Gate der Punkt vor dem Gate, sonst die aktuelle Stelle
            PlayerData d = Store.get(p);
            if (p.level().dimension() == Instances.DUNGEON && d.retDim != null) {
                g.retDim = d.retDim; g.retX = d.retX; g.retY = d.retY; g.retZ = d.retZ; g.retYaw = d.retYaw;
            } else if (p.level().dimension() != HOELLE && p.level().dimension() != Instances.DUNGEON) {
                g.retDim = p.level().dimension().identifier().toString(); g.retX = p.getX(); g.retY = p.getY(); g.retZ = p.getZ(); g.retYaw = p.getYRot();
            }
            Dungeons.kick(p);
            d.retDim = null;
            Store.world.hoelle.put(key, g);
            BOUND.add(p.getUUID());
            if (p.isPassenger()) p.stopRiding();
            put(p, l);
            p.setGameMode(GameType.ADVENTURE);
            boolean e = en(p);
            Msg.title(p, Msg.t(e ? "THE HELLMAW" : "HÖLLENSCHLUND", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Msg.t(e ? "There is no way out." : "Es gibt keinen Ausgang.", ChatFormatting.GOLD), 10, 80, 30);
            Msg.sys(p, Msg.t(e ? "You were cast into the Hellmaw. Waves without end, each stronger than the last. Only an admin can set you free."
                    : "Du wurdest in den Höllenschlund geworfen. Wellen ohne Ende, jede stärker als die vorige. Nur ein Admin kann dich befreien.", ChatFormatting.RED));
            l.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8f, 0.6f);
            bars(p, true);
            sent.add(g.name);
        }
        if (!sent.isEmpty()) {
            if (ALIVE.isEmpty()) graceUntil = Tasks.tick + 100;
            Store.saveWorld();
        }
        return (sent.isEmpty() ? "Niemand eingesperrt" : "Im Höllenschlund [" + Store.world.hoelleRang + "]: " + String.join(", ", sent))
                + (skip.isEmpty() ? "" : " | übersprungen: " + String.join(", ", skip));
    }

    static String free(MinecraftServer s, String name) {
        String key = null;
        for (Map.Entry<String, Gefangener> e : Store.world.hoelle.entrySet()) if (e.getValue().name.equalsIgnoreCase(name)) key = e.getKey();
        if (key == null) return name + " ist nicht im Höllenschlund.";
        Gefangener g = Store.world.hoelle.remove(key);
        UUID id = UUID.fromString(key);
        BOUND.remove(id);
        ServerPlayer p = s.getPlayerList().getPlayer(id);
        if (p != null) release(p, g);
        if (Store.world.hoelle.isEmpty()) reset();
        Store.saveWorld();
        return g.name + " ist frei" + (p == null ? " (beim nächsten Betreten)" : "") + ". Gestorben: " + g.deaths + ", beste Welle " + g.bestWave + ".";
    }

    /** Zurueck an den Rueckkehrpunkt, alter Spielmodus. */
    private static void release(ServerPlayer p, Gefangener g) {
        MinecraftServer s = p.level().getServer();
        bars(p, false);
        p.setGameMode(GameType.byName(g == null ? "survival" : g.gm, GameType.SURVIVAL));
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        ServerLevel to = null;
        if (g != null && g.retDim != null) to = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.retDim)));
        if (to == null || to.dimension() == HOELLE || to.dimension() == Instances.DUNGEON) {
            to = s.overworld();
            BlockPos sp = to.getRespawnData().pos();
            p.teleportTo(to, sp.getX() + 0.5, sp.getY() + 1, sp.getZ() + 0.5, Set.<Relative>of(), 0f, 0f, true);
        } else p.teleportTo(to, g.retX, g.retY, g.retZ, Set.<Relative>of(), g.retYaw, 0f, true);
        p.fallDistance = 0;
        boolean e = en(p);
        Msg.title(p, Msg.t(e ? "FREE" : "FREI", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(e ? "The Hellmaw lets you go." : "Der Höllenschlund lässt dich gehen.", ChatFormatting.GRAY));
    }

    /** Niemand mehr gefangen: Wellen beenden, Gegner weg, Welle zurueck auf 0. */
    private static void reset() {
        for (Mob m : ALIVE) m.discard();
        ALIVE.clear();
        ALIVE_IDS.clear();
        Store.world.hoelleWelle = 0;
    }

    private static void joined(ServerPlayer p) {
        if (p.hasDisconnected()) return;
        Gefangener g = Store.world.hoelle.get(p.getUUID().toString());
        ServerLevel l = level(p.level().getServer());
        if (g != null && l != null) {
            BOUND.add(p.getUUID());
            if (ALIVE.isEmpty()) graceUntil = Tasks.tick + 200;
            if (p.level() != l) put(p, l);
            p.setGameMode(GameType.ADVENTURE);
            bars(p, true);
            Msg.sys(p, Msg.t(en(p) ? "The Hellmaw still holds you." : "Der Höllenschlund hält dich noch fest.", ChatFormatting.DARK_RED));
        } else if (g == null && p.level().dimension() == HOELLE && !Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack())) {
            release(p, null);
        }
    }

    /** Toedlicher Treffer: drinnen wieder aufstehen. */
    private static boolean revive(ServerPlayer p) {
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        p.getFoodData().setFoodLevel(20);
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false));
        Gefangener g = Store.world.hoelle.get(p.getUUID().toString());
        if (g != null) g.deaths++;
        Tasks.later(1, () -> { if (!p.hasDisconnected() && p.level() instanceof ServerLevel l && l.dimension() == HOELLE) put(p, l); });
        boolean e = en(p);
        Msg.title(p, Msg.t(e ? "Fallen" : "Gefallen", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(e ? "The Hellmaw won't let you go." : "Der Schlund lässt dich nicht gehen.", ChatFormatting.GRAY), 5, 40, 15);
        return true;
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        if (BOUND.isEmpty() && ALIVE.isEmpty()) return;
        ServerLevel l = level(s);
        if (l == null) return;
        List<ServerPlayer> in = new ArrayList<>(BOUND.size());
        for (UUID id : List.copyOf(BOUND)) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null) { BOUND.remove(id); continue; }
            if (!p.isAlive()) continue;
            if (p.level() != l) { put(p, l); Msg.actionbar(p, Msg.t(en(p) ? "There is no way out." : "Es gibt keinen Ausgang.", ChatFormatting.DARK_RED)); continue; }
            if (p.gameMode() != GameType.ADVENTURE) p.setGameMode(GameType.ADVENTURE);
            border(p, l);
            in.add(p);
        }
        if (Tasks.tick % 20 == 0) waves(l, in);
    }

    /** Am Rand: rote Glutwand sichtbar, dahinter zurueckgestossen. */
    private static void border(ServerPlayer p, ServerLevel l) {
        double dx = p.getX() - Store.world.hoelleX, dz = p.getZ() - Store.world.hoelleZ, d = Math.hypot(dx, dz);
        if (d > RADIUS) {
            double f = (RADIUS - 6) / d;
            BlockPos c = BlockPos.containing(Store.world.hoelleX + dx * f, 0, Store.world.hoelleZ + dz * f);
            Vec3 at = spot(l, c, 4);
            p.teleportTo(l, at.x, at.y, at.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), true);
            p.fallDistance = 0;
            p.igniteForSeconds(2);
            Msg.actionbar(p, Msg.t(en(p) ? "The heat drives you back." : "Die Glut treibt dich zurück.", ChatFormatting.RED));
        } else if (d > RADIUS - 16 && Tasks.tick % 10 == 0) {
            double a0 = Math.atan2(dz, dx);
            for (int k = -10; k <= 10; k++) {
                double a = a0 + k * 0.012;
                double x = Store.world.hoelleX + Math.cos(a) * RADIUS, z = Store.world.hoelleZ + Math.sin(a) * RADIUS;
                for (int y = -2; y <= 6; y += 2) p.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(
                        y % 4 == 0 ? ParticleTypes.FLAME : ParticleTypes.LAVA, false, false, x, p.getY() + y, z, 0.1f, 0.4f, 0.1f, 0f, 1));
            }
        }
    }

    // ---------------------------------------------------------------- Wellen

    private static List<String> pool() { List<String> o = new ArrayList<>(Theme.INFERNO.mobs); o.addAll(Theme.BLOOD.mobs); return o; }
    private static List<String> elites() { List<String> o = new ArrayList<>(Theme.INFERNO.elites); o.addAll(Theme.BLOOD.elites); return o; }

    static double strength(int wave) { return Math.pow(GROWTH, Math.max(0, wave - 1)); }

    private static void waves(ServerLevel l, List<ServerPlayer> in) {
        ALIVE.removeIf(m -> { boolean gone = !m.isAlive() || m.isRemoved(); if (gone) ALIVE_IDS.remove(m.getUUID()); return gone; });
        if (in.isEmpty()) {
            // Niemand drin: Wellen ruhen, Gegner verschwinden (Welle bleibt)
            if (!ALIVE.isEmpty()) { for (Mob m : ALIVE) m.discard(); ALIVE.clear(); ALIVE_IDS.clear(); }
            return;
        }
        int cap = Math.min(48, 10 + 6 * in.size());
        var w = Store.world;
        if (Tasks.tick >= graceUntil && (Tasks.tick >= nextWave || ALIVE.size() <= cap / 5)) {
            w.hoelleWelle++;
            spawnWave(l, in, w.hoelleWelle, cap);
            nextWave = Tasks.tick + 20 * 75;
            if (w.hoelleWelle > w.hoelleRekord) w.hoelleRekord = w.hoelleWelle;
            for (ServerPlayer p : in) {
                Gefangener g = w.hoelle.get(p.getUUID().toString());
                if (g != null && w.hoelleWelle > g.bestWave) g.bestWave = w.hoelleWelle;
            }
            if (w.hoelleWelle % 5 == 0) Store.saveWorld();
        }
        // Gegner bleiben an den Gefangenen dran
        for (Mob m : ALIVE) {
            ServerPlayer near = null;
            double best = Double.MAX_VALUE;
            for (ServerPlayer p : in) { double d = p.distanceToSqr(m); if (d < best) { best = d; near = p; } }
            if (near == null) continue;
            if (best > 72 * 72) {
                Vec3 at = around(l, near);
                if (at != null) m.teleportTo(at.x, at.y, at.z);
            }
            if (m.getTarget() == null || !m.getTarget().isAlive() || !(m.getTarget() instanceof ServerPlayer t && bound(t))) m.setTarget(near);
        }
        bars(in, w.hoelleWelle, ALIVE.size());
    }

    /** Platz 14 bis 26 Bloecke um einen Spieler, nur in geladenen Chunks. */
    private static Vec3 around(ServerLevel l, ServerPlayer p) {
        int sea = l.getChunkSource().getGenerator().getSeaLevel();
        for (int t = 0; t < 8; t++) {
            double a = R.nextDouble() * Math.PI * 2, r = 14 + R.nextDouble() * 12;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
            if (Math.hypot(x - Store.world.hoelleX, z - Store.world.hoelleZ) > RADIUS - 2) continue;
            if (!l.hasChunk(x >> 4, z >> 4)) continue;
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockState below = l.getBlockState(new BlockPos(x, y - 1, z));
            if (y <= sea || !below.getFluidState().isEmpty() || below.isAir()) continue;
            if (Math.abs(y - p.getY()) > 20) continue;
            return new Vec3(x + 0.5, y, z + 0.5);
        }
        return null;
    }

    private static void spawnWave(ServerLevel l, List<ServerPlayer> in, int wave, int cap) {
        Rank rank = Rank.parse(Store.world.hoelleRang, Rank.C);
        double mult = strength(wave);
        List<String> pool = pool(), elites = elites();
        int n = Math.min(cap - ALIVE.size(), 4 + wave / 2 + 2 * in.size());
        boolean boss = wave % 10 == 0;
        double eliteChance = Math.min(0.4, wave / 40.0);
        List<String> ids = new ArrayList<>();
        if (boss) ids.add(wave % 20 == 0 ? Theme.BLOOD.boss : Theme.INFERNO.boss);
        for (int i = 0; i < Math.max(2, n); i++) ids.add(R.nextDouble() < eliteChance ? elites.get(R.nextInt(elites.size())) : pool.get(R.nextInt(pool.size())));
        int k = 0;
        for (String id : ids) {
            ServerPlayer p = in.get(k++ % in.size());
            Vec3 at = around(l, p);
            if (at == null) continue;
            Mob m = Mobs.spawn(l, at.x, at.y, at.z, id, rank, mult * (id.equals(ids.get(0)) && boss ? 1.25 : 1));
            if (m == null) continue;
            m.addTag(TAG);
            m.setPersistenceRequired();
            var fr = m.getAttribute(Attributes.FOLLOW_RANGE);
            if (fr != null) fr.setBaseValue(Math.max(fr.getBaseValue(), 64));
            m.setTarget(p);
            ALIVE.add(m);
            ALIVE_IDS.add(m.getUUID());
            l.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.5, at.z, 12, 0.4, 0.2, 0.4, 0);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 8, 0.3, 0.6, 0.3, 0.02);
        }
        for (ServerPlayer p : in) {
            boolean e = en(p);
            Msg.title(p, Msg.t((e ? "Wave " : "Welle ") + wave, boss ? ChatFormatting.DARK_RED : ChatFormatting.RED, ChatFormatting.BOLD),
                    Msg.t(boss ? (e ? "A lord of hell rises." : "Ein Höllenfürst erhebt sich.") : (e ? "Stronger than before: x" : "Stärker als zuvor: x") + String.format(java.util.Locale.ROOT, "%.2f", mult), ChatFormatting.GOLD), 5, 30, 10);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(SoundEvents.RAID_HORN, SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 0.6f, boss ? 0.5f : 0.8f, R.nextLong()));
        }
    }

    // ---------------------------------------------------------------- Anzeige

    private static void bars(ServerPlayer p, boolean on) {
        if (barDe == null) {
            barDe = new ServerBossEvent(UUID.randomUUID(), Component.literal("Höllenschlund"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            barEn = new ServerBossEvent(UUID.randomUUID(), Component.literal("Hellmaw"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            barDe.setDarkenScreen(true);
            barEn.setDarkenScreen(true);
        }
        barDe.removePlayer(p);
        barEn.removePlayer(p);
        if (on) (en(p) ? barEn : barDe).addPlayer(p);
    }

    private static void bars(List<ServerPlayer> in, int wave, int alive) {
        if (barDe == null) return;
        float prog = (float) Math.max(0, Math.min(1, (nextWave - Tasks.tick) / (20.0 * 75)));
        barDe.setName(Msg.t("Höllenschlund · Welle " + wave + " · " + alive + " Gegner · Rekord " + Store.world.hoelleRekord, ChatFormatting.RED, ChatFormatting.BOLD));
        barEn.setName(Msg.t("Hellmaw · Wave " + wave + " · " + alive + " foes · Record " + Store.world.hoelleRekord, ChatFormatting.RED, ChatFormatting.BOLD));
        barDe.setProgress(prog);
        barEn.setProgress(prog);
    }

    private static void list(CommandSourceStack src) {
        var w = Store.world;
        StringBuilder b = new StringBuilder("Höllenschlund: Welle " + w.hoelleWelle + ", Rang " + w.hoelleRang + ", Rekord " + w.hoelleRekord + ", " + ALIVE.size() + " Gegner");
        if (w.hoelle.isEmpty()) b.append(" | niemand gefangen");
        for (Gefangener g : w.hoelle.values())
            b.append(" | ").append(g.name).append(" (").append((System.currentTimeMillis() - g.since) / 60000).append(" min, gestorben ").append(g.deaths).append(", beste Welle ").append(g.bestWave).append(")");
        reply(src, b.toString());
    }

    // ---------------------------------------------------------------- Fuer Tests

    public static int wave() { return Store.world.hoelleWelle; }
    public static int alive() { return ALIVE.size(); }
    public static List<Mob> mobs() { return List.copyOf(ALIVE); }
    public static String imprisonForTest(Collection<ServerPlayer> ps, Rank r) { return imprison(ps, r); }
    public static String freeForTest(MinecraftServer s, String name) { return free(s, name); }
    public static void nextWaveNow() { nextWave = Tasks.tick; graceUntil = 0; }
    public static BlockPos originForTest(ServerLevel l) { return origin(l); }
}
