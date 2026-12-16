package dev.awakened.client.mixin;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * Drachenflug sieht aus wie Gleiten mit der Elytra: wer Drachenfluegel traegt (Item-Anzeigen
 * als Mitfahrer) und schnell durch die Luft zieht, wird liegend gezeichnet. Beim Schweben und
 * langsamen Fliegen bleibt die normale Haltung. Nur die Zeichnung aendert sich, die Steuerung
 * bleibt der Flug des Servers. Der Server legt die Fluegel nach denselben Grenzen flach.
 */
@Mixin(AvatarRenderer.class)
public abstract class GlidePoseMixin {
    /** Ab diesem Tempo (Bloecke je Takt, waagrecht) wird geglitten, darunter wieder gestanden. */
    private static final double START = 0.3, STOP = 0.15;
    /** Entity-Id auf den Takt, an dem das Gleiten begann. Klein: nur Spieler mit Fluegeln. */
    private static final Map<Integer, Integer> SINCE = new HashMap<>();

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void fk$glide(Avatar e, AvatarRenderState s, float pt, CallbackInfo ci) {
        if (s.isFallFlying) return;
        Integer start = SINCE.get(e.getId());
        boolean wings = wings(e);
        double speed = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo);
        boolean glide = wings && !e.onGround() && !e.isPassenger() && speed > (start != null ? STOP : START);
        if (!glide) {
            if (start != null) SINCE.remove(e.getId());
            return;
        }
        if (start == null) {
            if (SINCE.size() > 64) SINCE.clear();
            start = e.tickCount;
            SINCE.put(e.getId(), start);
        }
        s.isFallFlying = true;
        s.fallFlyingTimeInTicks = e.tickCount - start + pt;
        s.shouldApplyFlyingYRot = false;
    }

    private static boolean wings(Entity e) {
        for (Entity p : e.getPassengers()) {
            if (!(p instanceof Display.ItemDisplay d)) continue;
            Identifier m = d.getItemStack().get(DataComponents.ITEM_MODEL);
            if (m != null && m.getNamespace().equals("awakened") && m.getPath().startsWith("fx/drachen_fluegel")) return true;
        }
        return false;
    }
}
