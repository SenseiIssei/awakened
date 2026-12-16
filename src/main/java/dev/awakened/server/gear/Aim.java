package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Foes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Treffen in Gates: etwas mehr Reichweite, und ein Schlag knapp neben einen
 * Gegner trifft ihn trotzdem. Kleine, schnelle und fliegende Gegner bekommen
 * dabei den groessten Spielraum.
 */
public final class Aim {
    private Aim() {}

    private static final Identifier REACH = Identifier.fromNamespaceAndPath(Awakened.ID, "gate_reach");
    private static final Map<UUID, Long> LAST = new HashMap<>();

    static void init() {
        Tasks.everyTick(s -> {
            if (Tasks.tick % 10 != 0) return;
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                var a = p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
                if (a == null) continue;
                boolean want = Cfg.I.gates.extraReach > 0 && p.level().dimension() == Instances.DUNGEON;
                if (want == a.hasModifier(REACH)) continue;
                if (want) a.addTransientModifier(new AttributeModifier(REACH, Cfg.I.gates.extraReach, AttributeModifier.Operation.ADD_VALUE));
                else a.removeModifier(REACH);
            }
        });
    }

    /** Vom Client schon getroffen: in diesem Takt keine Hilfe. */
    public static void hit(ServerPlayer p) { LAST.put(p.getUUID(), Tasks.tick); }

    public static void punch(ServerPlayer p) {
        if (!Cfg.I.gates.aimAssist || p.level().dimension() != Instances.DUNGEON || p.isSpectator() || !p.isAlive()) return;
        long t = Tasks.tick;
        if (t - LAST.getOrDefault(p.getUUID(), -99L) < 2) return;
        LivingEntity e = target(p);
        if (e == null) return;
        LAST.put(p.getUUID(), t);
        p.attack(e);
    }

    /** Der beste Gegner knapp neben dem Fadenkreuz oder null. */
    static LivingEntity target(ServerPlayer p) {
        double reach = p.entityInteractionRange() + 0.3;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double bv = 1e9;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach + 2), e -> e.isAlive() && Foes.foe(e))) {
            AABB b = e.getBoundingBox();
            Vec3 c = new Vec3(Math.max(b.minX, Math.min(b.maxX, eye.x)), Math.max(b.minY, Math.min(b.maxY, eye.y)), Math.max(b.minZ, Math.min(b.maxZ, eye.z)));
            double d = c.distanceTo(eye);
            if (d > reach) continue;
            // Kleine Koerper bekommen mehr Spielraum
            double size = Math.max(e.getBbWidth(), e.getBbHeight()), slack = size < 1 ? 0.75 : size < 1.6 ? 0.5 : 0.3;
            AABB big = b.inflate(slack);
            Vec3 end = eye.add(look.scale(reach + 1));
            boolean on = big.contains(eye) || big.clip(eye, end).isPresent();
            Vec3 mid = b.getCenter().subtract(eye);
            double angle = mid.lengthSqr() < 0.04 ? 0 : Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, mid.normalize().dot(look)))));
            if (!on && (angle > 24 || d > 2.2)) continue;
            if (angle > 75) continue;
            if (p.level().clip(new ClipContext(eye, b.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.BLOCK) continue;
            double v = angle + d * 3;
            if (v < bv) { bv = v; best = e; }
        }
        return best;
    }
}
