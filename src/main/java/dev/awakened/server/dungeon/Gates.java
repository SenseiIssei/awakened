package dev.awakened.server.dungeon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.math.Transformation;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gates in der Oberwelt: tauchen zufaellig auf, leuchten (Portal, Partikel,
 * Schrift), werden angekuendigt und fuehren in eine Instanz. Ohne Schliessen
 * kommt es nach Ablauf zum Dungeon Break.
 */
public final class Gates {
    private Gates() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final List<Gate> OPEN = new ArrayList<>();

    static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(Gates::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { save(); for (Gate g : OPEN) removeVisuals(s, g); });
        // Alte Schrift/Portal-Anzeigen ohne Gate entfernen (z. B. nach Absturz)
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains("fs_gatevis")) {
                String id = Mobs.tagValue(e, "fs_gateid:");
                boolean live = false;
                for (Gate g : OPEN) if (String.valueOf(g.id).equals(id) && g.visuals.contains(e.getUUID())) live = true;
                if (!live) Tasks.later(1, e::discard);
            }
        });
        Tasks.repeat(20, 20, s -> { second(s); return true; });
        Tasks.repeat(40, 4, s -> { visuals(s); return true; });
        Tasks.repeat(20 * 120, 20 * 120, s -> { save(); return true; });
    }

    private static Path file() { return Store.dir().resolve("gates.json"); }

    private static void load(MinecraftServer s) {
        OPEN.clear();
        try {
            if (Files.exists(file())) {
                List<Gate> l = GSON.fromJson(Files.readString(file()), new TypeToken<List<Gate>>() {}.getType());
                if (l != null) for (Gate g : l) { if (g.cleared) continue; g.visuals = new ArrayList<>(); g.ticksLeft = Math.min(g.ticksLeft, 20L * 60 * Cfg.I.gates.minutesOpen); OPEN.add(g); }
            }
        } catch (Exception e) { Awakened.LOG.error("gates.json", e); }
    }

    static void save() {
        try {
            Files.createDirectories(Store.dir());
            Files.writeString(file(), GSON.toJson(OPEN));
        } catch (Exception e) { Awakened.LOG.error("gates.json", e); }
    }

    // ── Entstehen ───────────────────────────────────────────────────────

    private static void second(MinecraftServer s) {
        var c = Cfg.I.gates;
        if (!c.enabled) return;
        List<ServerPlayer> online = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p.level().dimension() == Level.OVERWORLD && !p.isSpectator()) online.add(p);
        if (!online.isEmpty() && OPEN.stream().filter(g -> !g.personal).count() < c.maxOpenGates) {
            double chancePerSecond = 1.0 / Math.max(60, c.minutesBetweenGates * 60.0);
            if (s.overworld().getRandom().nextDouble() < chancePerSecond) {
                ServerPlayer near = online.get(s.overworld().getRandom().nextInt(online.size()));
                spawnNear(near, randomRank(s.overworld().getRandom(), s.getPlayerList().getPlayerCount()), null, null, false);
            }
        }
        for (Gate g : new ArrayList<>(OPEN)) {
            if (g.cleared || g.closing) continue;
            g.ticksLeft -= 20;
            boolean out = c.breakOnExpire && c.dungeonBreak;
            if (g.ticksLeft <= 20L * 60 * 10 && g.ticksLeft > 20L * 60 * 10 - 20) {
                var line = Msg.sys("").append(Msg.t(g.label(), Msg.rankColor(g.rank()))).append(Msg.t(out ? " wird instabil. In 10 Minuten bricht es aus!" : " wird instabil. In 10 Minuten verschwindet es.", ChatFormatting.RED));
                for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!dev.awakened.server.core.Vanilla.is(p)) p.sendSystemMessage(line);
            }
            if (g.ticksLeft > 0 || busy(g)) continue;
            // Zeit um und niemand mehr drin.
            if (g.instance != null && !g.instance.closed) g.instance.close(true);
            if (out) dungeonBreak(s, g);
            else collapse(g);
        }
    }

    /** Ist noch jemand drin (auch kurz getrennt) oder gerade auf dem Weg hinein? */
    private static boolean busy(Gate g) {
        Instance i = g.instance;
        return i != null && !i.closed && (!i.started || !i.players.isEmpty());
    }

    static Rank randomRank(RandomSource r, int online) {
        int[] w = Cfg.I.gates.rankWeights;
        int sum = 0;
        for (int i = 0; i < Rank.values().length && i < w.length; i++) {
            if (i == Rank.SSS.ordinal() && online < Cfg.I.gates.sssMinPlayersOnline) continue;
            sum += w[i];
        }
        int x = r.nextInt(Math.max(1, sum));
        for (int i = 0; i < Rank.values().length && i < w.length; i++) {
            if (i == Rank.SSS.ordinal() && online < Cfg.I.gates.sssMinPlayersOnline) continue;
            x -= w[i];
            if (x < 0) return Rank.values()[i];
        }
        return Rank.F;
    }

    static Theme themeFor(Rank rank, RandomSource r) {
        List<Theme> fit = new ArrayList<>();
        for (Theme t : Theme.values()) if (t.fits(rank)) fit.add(t);
        return fit.isEmpty() ? Theme.GOBLIN : fit.get(r.nextInt(fit.size()));
    }

    static Gate.Kind kindFor(Rank rank, RandomSource r) {
        float f = r.nextFloat();
        if (rank.ordinal() >= Rank.C.ordinal() && f < 0.08f) return Gate.Kind.RED;
        if (f < 0.25f) return Gate.Kind.TIMED;
        if (f < 0.42f) return Gate.Kind.PARKOUR;
        return Gate.Kind.NORMAL;
    }

    /** Neues Gate in der Naehe eines Spielers (oder direkt vor ihm bei Schluessel). */
    static Gate spawnNear(ServerPlayer near, Rank rank, Gate.Kind kind, Theme theme, boolean personal) {
        return spawnNear(near, rank, kind, theme, null, personal);
    }

    static Gate spawnNear(ServerPlayer near, Rank rank, Gate.Kind kind, Theme theme, Style style, boolean personal) {
        ServerLevel l = (ServerLevel) near.level();
        RandomSource r = l.getRandom();
        BlockPos pos = null;
        if (personal) {
            Vec3 look = near.getLookAngle().multiply(1, 0, 1).normalize().scale(5);
            BlockPos b = BlockPos.containing(near.position().add(look));
            pos = new BlockPos(b.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ()), b.getZ());
        } else {
            pos = randomSpot(l, r);
        }
        if (pos == null) return null;
        Gate g = new Gate();
        g.id = ++Store.world.gateCounter;
        g.rank = rank.name();
        g.theme = (theme != null ? theme : themeFor(rank, r)).name();
        g.kind = (kind != null ? kind : kindFor(rank, r)).name();
        g.style = (style != null ? style : Style.random(rank, g.kind(), r)).name();
        g.dim = l.dimension().identifier().toString();
        g.x = pos.getX() + 0.5;
        g.y = pos.getY();
        g.z = pos.getZ() + 0.5;
        g.ticksLeft = 20L * 60 * Cfg.I.gates.minutesOpen;
        g.personal = personal;
        g.opener = near.getGameProfile().name();
        OPEN.add(g);
        save();
        announce(l.getServer(), g, near);
        var bolt = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
        if (bolt != null && personal) { bolt.setVisualOnly(true); bolt.snapTo(g.x, g.y, g.z, 0, 0); l.addFreshEntity(bolt); }
        return g;
    }

    /**
     * Zufaellige Stelle an Land irgendwo auf der Karte. Die Hoehe kommt aus der
     * Gelaendeformel, es wird dafuer kein Chunk erzeugt; genau gesetzt wird das
     * Gate, sobald jemand in die Naehe kommt (settle).
     */
    static BlockPos randomSpot(ServerLevel l, RandomSource r) {
        BlockPos c = l.getRespawnData().pos();
        var border = l.getWorldBorder();
        int max = Math.max(64, Cfg.I.gates.mapRadius), min = Math.min(max - 1, Math.max(0, Cfg.I.gates.mapMinRadius));
        var gen = l.getChunkSource().getGenerator();
        var state = l.getChunkSource().randomState();
        for (int t = 0; t < 40; t++) {
            double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(min * (double) min + r.nextDouble() * (max * (double) max - min * (double) min));
            int x = c.getX() + (int) (Math.cos(a) * d), z = c.getZ() + (int) (Math.sin(a) * d);
            if (!border.isWithinBounds(x, z)) continue;
            int floor = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, l, state);
            if (floor <= gen.getSeaLevel()) continue;
            boolean close = false;
            for (Gate g : OPEN) if (Math.abs(g.x - x) < 80 && Math.abs(g.z - z) < 80) close = true;
            if (!close) return new BlockPos(x, floor, z);
        }
        return null;
    }

    /** Genaue Hoehe, sobald der Chunk geladen ist. */
    private static void settle(ServerLevel l, Gate g) {
        if (g.settled || !l.isLoaded(BlockPos.containing(g.x, g.y, g.z))) return;
        g.settled = true;
        if (!g.personal) g.y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(g.x), (int) Math.floor(g.z));
    }

    private static void announce(MinecraftServer s, Gate g, ServerPlayer near) {
        String dir = direction(near.position(), new Vec3(g.x, g.y, g.z));
        int dist = (int) near.position().distanceTo(new Vec3(g.x, g.y, g.z));
        Component line = Msg.sys("").append(Msg.t("Ein ", ChatFormatting.WHITE)).append(Msg.t(g.label(), Msg.rankColor(g.rank()), ChatFormatting.BOLD))
                .append(Msg.t(" ist erschienen: " + (int) g.x + " " + (int) g.y + " " + (int) g.z
                        + (g.personal ? "" : " (" + dist + " Blöcke " + dir + " von " + near.getGameProfile().name() + ")"), ChatFormatting.WHITE));
        // Mit einem Schluessel geoeffnete Gates sieht nur, wer sie geoeffnet hat.
        List<ServerPlayer> who = g.personal ? List.of(near) : s.getPlayerList().getPlayers();
        if (g.personal) near.sendSystemMessage(line); else Msg.broadcast(s, line);
        for (ServerPlayer p : who) {
            Msg.title(p, Msg.t("GATE", Msg.rankColor(g.rank()), ChatFormatting.BOLD),
                    Component.empty().append(Msg.rank(g.rank())).append(Msg.t(" " + g.theme().title, ChatFormatting.GRAY)), 5, 40, 10);
            Msg.privateSound(p, g.rank().ordinal() >= Rank.S.ordinal() ? SoundEvents.WITHER_SPAWN : SoundEvents.BELL_RESONATE, 0.6f, 0.8f);
        }
    }

    static String direction(Vec3 from, Vec3 to) {
        double dx = to.x - from.x, dz = to.z - from.z;
        double a = Math.toDegrees(Math.atan2(-dx, dz));
        String[] n = {"südlich", "südwestlich", "westlich", "nordwestlich", "nördlich", "nordöstlich", "östlich", "südöstlich"};
        int i = (int) Math.round(((a + 360) % 360) / 45.0) % 8;
        return n[i];
    }

    // ── Anzeige ─────────────────────────────────────────────────────────

    private static ServerLevel levelOf(MinecraftServer s, Gate g) {
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.dim)));
    }

    private static void visuals(MinecraftServer s) {
        for (Gate g : new ArrayList<>(OPEN)) {
            ServerLevel l = levelOf(s, g);
            if (l == null) continue;
            if (!g.settled) settle(l, g);
            Vec3 c = new Vec3(g.x, g.y, g.z);
            boolean near = !l.getPlayers(p -> p.position().distanceToSqr(c) < 96 * 96).isEmpty();
            if (!near) { removeVisuals(s, g); continue; }
            if (g.visuals.isEmpty() && l.isLoaded(BlockPos.containing(c))) createVisuals(l, g);
            int color = g.kind() == Gate.Kind.RED ? 0xff1010 : g.theme().color;
            double t = Tasks.tick / 8.0;
            for (int i = 0; i < 6; i++) {
                double a = t + i * Math.PI / 3;
                l.sendParticles(Effects.dust(color, 1.6f), true, true, c.x + Math.cos(a) * 1.6, c.y + 2 + Math.sin(a) * 2.0, c.z, 1, 0, 0, 0, 0, net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
            }
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 2, c.z, 4, 0.5, 1.2, 0.2, 0.05);
            if (Tasks.tick % 8 == 0) {
                for (int y = 0; y < 24; y += 2) l.sendParticles(Effects.dust(color, 2f), true, true, c.x, c.y + 4 + y, c.z, 1, 0.05, 0.3, 0.05, 0, net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
            }
            // Betreten
            for (ServerPlayer p : l.getPlayers(p -> p.position().distanceToSqr(c.add(0, 1, 0)) < 2.2 && !p.isSpectator())) {
                if (g.closing) continue;
                if (p.isShiftKeyDown() || Dungeons.onCooldown(p) || Dungeons.mustStepOut(p)) continue; // Schleichen = nicht hinein
                Dungeons.enter(p, g);
            }
        }
    }

    private static void createVisuals(ServerLevel l, Gate g) {
        Display.BlockDisplay portal = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (portal != null) {
            portal.setBlockState(g.kind() == Gate.Kind.RED
                    ? Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState()
                    : Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X));
            if (g.kind() == Gate.Kind.RED) { portal.setGlowColorOverride(0xff0000); portal.setGlowingTag(true); }
            portal.setTransformation(new Transformation(new Vector3f(-1.25f, 0f, -0.1f), new Quaternionf(), new Vector3f(2.5f, 4f, 0.2f), new Quaternionf()));
            portal.setPos(g.x, g.y, g.z);
            portal.addTag("fs_gatevis");
            portal.addTag("fs_gateid:" + g.id);
            g.visuals.add(portal.getUUID()); // vor addFreshEntity, ENTITY_LOAD prueft das sofort
            l.addFreshEntity(portal);
        }
        Display.TextDisplay text = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (text != null) {
            text.setText(Component.empty().append(Msg.t((g.cleared ? "Bezwungen " : g.turnedRed ? "Versiegelt " : g.kind().title + " "), g.kind() == Gate.Kind.RED ? ChatFormatting.RED : ChatFormatting.AQUA, ChatFormatting.BOLD))
                    .append(Msg.rank(g.rank())).append(Component.literal("\n")).append(Msg.t(g.theme().title, ChatFormatting.GRAY))
                    .append(Msg.t(g.style() == Style.KLASSISCH ? "" : "\n" + g.style().title, ChatFormatting.LIGHT_PURPLE))
                    .append(Msg.t(dev.awakened.server.gear.GearScore.need(g.rank()) == 0 ? "" : "\nGear Score " + dev.awakened.server.gear.GearScore.need(g.rank()) + "+", ChatFormatting.GOLD)));
            text.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            text.setBackgroundColor(0x50000000);
            text.setPos(g.x, g.y + 4.8, g.z);
            text.addTag("fs_gatevis");
            text.addTag("fs_gateid:" + g.id);
            g.visuals.add(text.getUUID());
            l.addFreshEntity(text);
        }
    }

    /** Anzeige neu aufbauen (z. B. nach dem Rotfaerben). */
    static void refresh(Gate g) {
        if (Tasks.server != null) removeVisuals(Tasks.server, g);
        save();
    }

    static void removeVisuals(MinecraftServer s, Gate g) {
        ServerLevel l = levelOf(s, g);
        if (l != null) for (UUID id : g.visuals) { var e = l.getEntity(id); if (e != null) e.discard(); }
        g.visuals.clear();
    }

    // ── Ende ────────────────────────────────────────────────────────────

    /** Bezwungenes Gate faellt sichtbar in sich zusammen und verschwindet. */
    static void collapse(Gate g) {
        if (g.closing || !OPEN.contains(g)) return;
        g.closing = true;
        save();
        // Kurz warten, damit Herausgekommene es noch sehen.
        Tasks.later(30, () -> {
            MinecraftServer s = Tasks.server;
            ServerLevel l = s == null ? null : levelOf(s, g);
            if (l == null) return;
            for (UUID id : g.visuals) {
                if (!(l.getEntity(id) instanceof Display.BlockDisplay d)) continue;
                d.setTransformationInterpolationDelay(0);
                d.setTransformationInterpolationDuration(25);
                d.setTransformation(new Transformation(new Vector3f(0, 2f, 0), new Quaternionf(), new Vector3f(0.01f, 0.01f, 0.01f), new Quaternionf()));
            }
            l.playSound(null, BlockPos.containing(g.x, g.y, g.z), SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.AMBIENT, 2f, 0.8f);
            for (ServerPlayer p : l.getPlayers(p -> p.position().distanceToSqr(g.x, g.y, g.z) < 48 * 48)) {
                Msg.title(p, Msg.t("GATE GESCHLOSSEN", ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty().append(Msg.rank(g.rank())).append(Msg.t(" " + g.theme().title, ChatFormatting.GRAY)), 5, 50, 15);
            }
        });
        Tasks.later(56, () -> {
            if (!OPEN.contains(g)) return;
            closed(g);
            if (Tasks.server != null) Msg.broadcast(Tasks.server, Msg.sys("").append(Msg.t(g.label(), Msg.rankColor(g.rank()))).append(Msg.t(" hat sich geschlossen.", ChatFormatting.WHITE)));
        });
    }

    /** Gate sofort entfernen. */
    static void closed(Gate g) {
        g.closing = true;
        MinecraftServer s = Tasks.server;
        if (s != null) {
            ServerLevel l = levelOf(s, g);
            if (l != null) {
                Vec3 c = new Vec3(g.x, g.y + 2, g.z);
                Effects.burst(l, c, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
                l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.AMBIENT, 2f, 0.6f);
            }
            removeVisuals(s, g);
        }
        OPEN.remove(g);
        save();
    }

    private static void dungeonBreak(MinecraftServer s, Gate g) {
        closed(g);
        if (!Cfg.I.gates.dungeonBreak) {
            Msg.broadcast(s, Msg.sys(g.label() + " hat sich von selbst geschlossen."));
            return;
        }
        ServerLevel l = levelOf(s, g);
        if (l == null) return;
        Msg.broadcast(s, Msg.sys("").append(Msg.t("DUNGEON BREAK! ", ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Msg.t(g.label() + " bei " + (int) g.x + " " + (int) g.y + " " + (int) g.z + " ist ausgebrochen!", ChatFormatting.RED)));
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Msg.title(p, Msg.t("DUNGEON BREAK", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(g.theme().title, ChatFormatting.RED), 5, 50, 15);
            Msg.privateSound(p, SoundEvents.RAID_HORN.value(), 1f, 1f);
        }
        Rank r = g.rank();
        Theme t = g.theme();
        int count = 4 + r.ordinal() * 2;
        RandomSource rnd = l.getRandom();
        for (int i = 0; i < count; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = 2 + rnd.nextDouble() * 6;
            int x = (int) (g.x + Math.cos(a) * d), z = (int) (g.z + Math.sin(a) * d);
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            String id = i % 4 == 3 ? t.elites.get(rnd.nextInt(t.elites.size())) : t.mobs.get(rnd.nextInt(t.mobs.size()));
            Mobs.spawn(l, x + 0.5, y, z + 0.5, id, r, 1.0);
        }
        if (r.ordinal() >= Rank.B.ordinal()) Mobs.spawn(l, g.x, g.y, g.z, t.boss, r, 1.2);
    }
}
