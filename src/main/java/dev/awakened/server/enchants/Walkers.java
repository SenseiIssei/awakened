package dev.awakened.server.enchants;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Verzauberungen, die jeden Tick etwas tun: Magnet, Frostschritt, Glutlaeufer,
 * Windhose; alles Weitere in {@link Auras}. Wer nichts traegt, kostet nur den
 * Referenzvergleich in {@link Worn} und den Stand der Tasten.
 */
public final class Walkers {
    private Walkers() {}

    public static final Identifier SPRINT_SPEED = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_sprint_speed");
    public static final Identifier SPRINT_STEP = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_sprint_step");
    private static final int LAVA_TICKS = 60;

    private static final Set<UUID> SPRINTING = new HashSet<>();
    /** Obsidian auf Lava und der Tick, ab dem es wieder Lava wird. */
    private static final Map<GlobalPos, Long> LAVA = new HashMap<>();
    private static boolean lavaDirty;

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try { tick(p); } catch (Exception e) { Awakened.LOG.error("Verzauberung Laufen", e); }
        }
        if (Tasks.tick % 10 == 0 && !LAVA.isEmpty()) revert(server);
        if (Tasks.tick % 20 == 0 && lavaDirty) saveLava();
    }

    private static void tick(ServerPlayer p) {
        EnumMap<Ench, Integer> m = Worn.of(p);
        boolean can = p.isAlive() && !p.isSpectator();
        int sp = can && p.isSprinting() ? m.getOrDefault(Ench.SPRINTER, 0) : 0;
        if (sp > 0 || !SPRINTING.isEmpty()) sprint(p, sp);
        if (can) Auras.tick(p, m);
        if (m.isEmpty() || !can) return;
        int v;
        if ((v = m.getOrDefault(Ench.MAGNET, 0)) > 0 && (Tasks.tick + p.getId()) % 3 == 0 && !p.isShiftKeyDown()) magnet(p, v);
        if (Tasks.tick % 2 == 0) {
            int frost = m.getOrDefault(Ench.FROST_STEP, 0);
            boolean lava = m.containsKey(Ench.LAVA_WALKER);
            if (frost > 0 && grounded(p)) frost(p, frost);
            if (lava) lava(p);
        }
    }

    // ---------------------------------------------------------------- Windhose

    private static void sprint(ServerPlayer p, int lvl) {
        if (lvl <= 0 && !SPRINTING.contains(p.getUUID())) return;
        if (lvl > 0) SPRINTING.add(p.getUUID()); else SPRINTING.remove(p.getUUID());
        Passive.modifier(p, p.getAttribute(Attributes.MOVEMENT_SPEED), SPRINT_SPEED, 0.05 * lvl, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        Passive.modifier(p, p.getAttribute(Attributes.STEP_HEIGHT), SPRINT_STEP, lvl > 0 ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    // ---------------------------------------------------------------- Magnet

    private static void magnet(ServerPlayer p, int lvl) {
        double r = 2 + 2 * lvl;
        AABB box = p.getBoundingBox().inflate(r, r * 0.6, r);
        Vec3 to = p.position().add(0, 0.6, 0);
        Inventory inv = p.getInventory();
        int lines = 0;
        for (Entity e : p.level().getEntities(p, box, x -> x instanceof ItemEntity || x instanceof ExperienceOrb)) {
            if (e instanceof ItemEntity it) {
                // Gerade geworfene und reine Anzeige-Items (nie aufhebbar) in Ruhe lassen.
                if (it.hasPickUpDelay() || it.getItem().isEmpty()) continue;
                if (inv.getFreeSlot() < 0 && inv.getSlotWithRemainingSpace(it.getItem()) < 0) continue;
            }
            Vec3 d = to.subtract(e.position());
            double len = d.length();
            if (len < 0.8) continue;
            if (lines++ < 6) Fx.at(p.level(), ParticleTypes.ELECTRIC_SPARK, e.position().add(0, 0.2, 0), 1, 0.05, 0.02);
            e.setDeltaMovement(d.scale(Math.min(0.55, 0.25 + len * 0.05) / len).add(0, 0.04, 0));
            e.needsSync = true;
        }
    }

    // ---------------------------------------------------------------- Frostschritt

    private static boolean grounded(ServerPlayer p) {
        if (p.isPassenger() || p.getAbilities().flying || p.isFallFlying()) return false;
        if (p.onGround()) return true;
        BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        return !p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty();
    }

    private static void frost(ServerPlayer p, int lvl) {
        ServerLevel l = p.level();
        int r = 1 + lvl;
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        BlockPos c = p.blockPosition().below();
        List<BlockPos> hits = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, 0, -r), c.offset(r, 0, r))) {
            if (q.distToCenterSqr(p.getX(), q.getY() + 0.5, p.getZ()) > r * r) continue;
            if (replaceable(l, q, Blocks.WATER, ice)) hits.add(q.immutable());
        }
        for (BlockPos q : hits) {
            l.setBlockAndUpdate(q, ice);
            Fx.at(l, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(q).add(0, 0.6, 0), 2, 0.3, 0.01);
        }
    }

    private static boolean replaceable(ServerLevel l, BlockPos q, Block fluid, BlockState with) {
        return l.getBlockState(q).is(fluid) && l.getFluidState(q).isSource()
                && l.getBlockState(q.above()).isAir() && l.isUnobstructed(with, q, CollisionContext.empty());
    }

    // ---------------------------------------------------------------- Glutlaeufer

    private static void lava(ServerPlayer p) {
        ServerLevel l = p.level();
        BlockState stone = Blocks.OBSIDIAN.defaultBlockState();
        BlockPos c = p.blockPosition().below();
        if (!grounded(p)) {
            // Im Sprung: auch dort, wo man gleich aufkommt (bis zwei Bloecke tiefer).
            if (p.isPassenger() || p.getAbilities().flying || p.isFallFlying()) return;
            if (!l.getBlockState(c).is(Blocks.LAVA)) c = c.below();
            if (!l.getBlockState(c).is(Blocks.LAVA)) return;
        }
        if (l.getBlockState(c).is(Blocks.OBSIDIAN) && temporary(l, c) && Combat.ready(p, "steam", 30)) steam(p, l);
        long until = Tasks.tick + LAVA_TICKS;
        List<BlockPos> hits = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 0, 2))) {
            if (q.distToCenterSqr(p.getX(), q.getY() + 0.5, p.getZ()) > 5) continue;
            BlockPos im = q.immutable();
            GlobalPos g = GlobalPos.of(l.dimension(), im);
            if (LAVA.containsKey(g)) LAVA.put(g, until);
            else if (replaceable(l, im, Blocks.LAVA, stone)) hits.add(im);
        }
        for (BlockPos q : hits) {
            // Erst vormerken, dann setzen: so ist der Block nie ungeschuetzt.
            LAVA.put(GlobalPos.of(l.dimension(), q), until);
            lavaDirty = true;
            l.setBlockAndUpdate(q, stone);
            l.sendParticles(ParticleTypes.SMOKE, q.getX() + 0.5, q.getY() + 1.05, q.getZ() + 0.5, 3, 0.3, 0, 0.3, 0.01);
        }
    }

    /** Dampfstoss vom abgekuehlten Boden: verbrueht Feinde am Ufer. */
    private static void steam(ServerPlayer p, ServerLevel l) {
        Procs.hit(p, Ench.LAVA_WALKER);
        Fx.ring(l, p.position().add(0, 0.2, 0), 2.4, ParticleTypes.WHITE_SMOKE, 24);
        Fx.ring(l, p.position().add(0, 0.2, 0), 1.2, ParticleTypes.CLOUD, 12);
        Fx.snd(l, p.position(), SoundEvents.LAVA_EXTINGUISH, 0.6f, 1.2f);
        for (LivingEntity e : Combat.around(l, p.position(), 3.5, p)) {
            if (!Arrows.hostile(e, p)) continue;
            Combat.zap(l, p, e, 2);
            Strikes.push(e, p.position(), 0.4, 0.25);
        }
    }

    /** Ist das gerade ein Obsidian des Glutlaeufers? Dann darf es niemand abbauen. */
    public static boolean temporary(Level l, BlockPos pos) {
        return !LAVA.isEmpty() && LAVA.containsKey(GlobalPos.of(l.dimension(), pos.immutable()));
    }

    private static void revert(MinecraftServer s) {
        for (Iterator<Map.Entry<GlobalPos, Long>> it = LAVA.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<GlobalPos, Long> e = it.next();
            if (e.getValue() > Tasks.tick) continue;
            ServerLevel l = s.getLevel(e.getKey().dimension());
            BlockPos pos = e.getKey().pos();
            if (l != null) {
                if (!l.isLoaded(pos)) continue; // spaeter, wenn der Chunk wieder da ist
                // Wer noch darauf steht, faellt nicht hinein.
                if (l.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 1.2)) {
                    e.setValue(Tasks.tick + 20);
                    continue;
                }
                toLava(l, pos);
            }
            it.remove();
            lavaDirty = true;
        }
    }

    private static void toLava(ServerLevel l, BlockPos pos) {
        if (l.getBlockState(pos).is(Blocks.OBSIDIAN)) l.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
    }

    // ---- Absturzsicherung: offene Stellen stehen in world/awakened/glutlaeufer.json

    private static Path file() { return Store.dir().resolve("glutlaeufer.json"); }

    private static void saveLava() {
        lavaDirty = false;
        try {
            Path f = file();
            if (LAVA.isEmpty()) { Files.deleteIfExists(f); return; }
            List<String> out = new ArrayList<>();
            for (GlobalPos g : LAVA.keySet()) {
                out.add(g.dimension().identifier() + " " + g.pos().getX() + " " + g.pos().getY() + " " + g.pos().getZ());
            }
            Files.createDirectories(f.getParent());
            Files.writeString(f, new Gson().toJson(out));
        } catch (Exception e) {
            Awakened.LOG.error("Glutlaeufer speichern", e);
        }
    }

    /** Beim Herunterfahren alles zuruecksetzen, solange die Welten noch offen sind. */
    static void stopping(MinecraftServer s) {
        for (GlobalPos g : LAVA.keySet()) {
            ServerLevel l = s.getLevel(g.dimension());
            if (l != null) toLava(l, g.pos());
        }
        LAVA.clear();
        saveLava();
    }

    /** Nach einem Absturz liegen gebliebene Stellen wieder zu Lava machen. */
    static void started(MinecraftServer s) {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            List<String> l = new Gson().fromJson(Files.readString(f), new TypeToken<List<String>>() {}.getType());
            if (l != null) for (String line : l) {
                String[] q = line.split(" ");
                ServerLevel lv = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(q[0])));
                if (lv != null) toLava(lv, new BlockPos(Integer.parseInt(q[1]), Integer.parseInt(q[2]), Integer.parseInt(q[3])));
            }
            Files.deleteIfExists(f);
        } catch (Exception e) {
            Awakened.LOG.error("Glutlaeufer laden", e);
        }
    }

    static void forget(UUID id) {
        SPRINTING.remove(id);
    }
}
