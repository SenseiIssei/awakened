package dev.awakened.server.core;

import dev.awakened.server.Awakened;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Die Dungeon-Dimension (awakened:dungeon, leere Welt) mit getrennten
 * Bereichen je Instanz. Betreten merkt sich den Rueckkehrpunkt; wer in einer
 * Instanz stirbt, stirbt nicht, sondern wird mit vollem Leben herausgeholt
 * (keine verlorenen Items). Beim Serverstart wird die Dimension geleert.
 */
public final class Instances {
    private Instances() {}

    public static final ResourceKey<Level> DUNGEON = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Awakened.ID, "dungeon"));
    /** Abstand der Instanzen in Bloecken (x-Achse), alle bei z = 0. */
    public static final int SPACING = 2048;
    public static final int FLOOR_Y = 64;

    /** Schon auf dem Weg hinaus: weitere toedliche Treffer im selben Tick zaehlen nicht noch einmal. */
    private static final java.util.Set<java.util.UUID> LEAVING = new java.util.HashSet<>();

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(Instances::wipe);
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Tasks.later(20, () -> {
            ServerPlayer p = h.player;
            if (p.level().dimension() == DUNGEON && !inInstance(p)) {
                Msg.sys(p, "Die Instanz existiert nicht mehr. Du wurdest zurückgebracht.");
                leave(p);
            }
        }));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, src, amount) -> {
            if (!(entity instanceof ServerPlayer p) || p.level().dimension() != DUNGEON) return true;
            for (var g : Hooks.DEATH_GUARD) {
                try { if (g.test(p)) return false; } catch (Exception ex) { Awakened.LOG.error("Todesschutz", ex); }
            }
            p.setHealth(p.getMaxHealth());
            p.clearFire();
            p.removeAllEffects();
            p.getFoodData().setFoodLevel(20);
            if (!LEAVING.add(p.getUUID())) return false;
            Store.get(p).deathsInDungeons++;
            Msg.title(p, Msg.t("Gefallen", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Das System holt dich heraus.", ChatFormatting.GRAY));
            for (Hooks.PlayerEvent e : Hooks.INSTANCE_FALL) {
                try { e.on(p); } catch (Exception ex) { Awakened.LOG.error("Instanz-Fall", ex); }
            }
            Tasks.later(1, () -> {
                LEAVING.remove(p.getUUID());
                if (p.level().dimension() == DUNGEON) leave(p);
            });
            return false;
        });
    }

    public static boolean inInstance(ServerPlayer p) {
        for (var pr : Hooks.IN_INSTANCE) if (pr.test(p)) return true;
        return false;
    }

    public static ServerLevel level(MinecraftServer s) { return s.getLevel(DUNGEON); }

    /** Neuer, frischer Bereich; liefert den Ursprung (Mitte, Boden-Hoehe). */
    public static BlockPos allocate() {
        long slot = ++Store.world.dungeonSlot;
        return new BlockPos((int) ((slot % 12000) * SPACING), FLOOR_Y, 0);
    }

    /** Teleport in eine Instanz; merkt sich beim ersten Mal den Rueckkehrpunkt. */
    public static void enter(ServerPlayer p, ServerLevel target, Vec3 pos, float yaw) {
        PlayerData d = Store.get(p);
        if (p.level().dimension() != DUNGEON) {
            d.retDim = p.level().dimension().identifier().toString();
            d.retX = p.getX(); d.retY = p.getY(); d.retZ = p.getZ(); d.retYaw = p.getYRot();
        }
        p.teleportTo(target, pos.x, pos.y, pos.z, Set.of(), yaw, 0f, true);
        p.fallDistance = 0;
    }

    /** Zurueck zum gemerkten Punkt (oder zum Weltspawn). */
    public static void leave(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        PlayerData d = Store.get(p);
        ServerLevel to = null;
        if (d.retDim != null) {
            to = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(d.retDim)));
        }
        if (to == null || to.dimension() == DUNGEON) {
            to = s.overworld();
            BlockPos sp = to.getRespawnData().pos();
            p.teleportTo(to, sp.getX() + 0.5, sp.getY() + 1, sp.getZ() + 0.5, Set.<Relative>of(), 0f, 0f, true);
        } else {
            p.teleportTo(to, d.retX, d.retY, d.retZ, Set.<Relative>of(), d.retYaw, 0f, true);
        }
        p.fallDistance = 0;
        d.retDim = null;
        for (Hooks.PlayerEvent e : Hooks.INSTANCE_LEFT) {
            try { e.on(p); } catch (Exception ex) { Awakened.LOG.error("Instanz verlassen", ex); }
        }
    }

    /** Dimension beim Start leeren (Instanzen sind fluechtig). */
    private static void wipe(MinecraftServer s) {
        try {
            Path root = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
            for (Path dir : new Path[]{root.resolve("dimensions").resolve(Awakened.ID).resolve("dungeon")}) {
                if (!Files.exists(dir)) continue;
                try (Stream<Path> w = Files.walk(dir)) {
                    w.sorted(Comparator.reverseOrder()).forEach(f -> { try { Files.delete(f); } catch (Exception ignored) {} });
                }
                Awakened.LOG.info("[System] Dungeon-Dimension geleert");
            }
        } catch (Exception e) {
            Awakened.LOG.error("Dungeon-Dimension nicht geleert", e);
        }
    }
}
