package dev.awakened.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eigene Fluegel (Displays, die auf dem eigenen Spieler sitzen) in der Ich-Ansicht
 * nicht zeichnen: sie wuerden sonst ein Drittel des Bildes verdecken. In F5 und fuer
 * alle anderen Spieler bleiben sie sichtbar. Nur ein Vergleich je Entity, kein Speicher.
 * Rueckfall ohne Mitfahrt: Item-Anzeige mit Drachenfluegel-Modell bis 6 Bloecke um mich.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class OwnWingsMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void fk$hideOwnWings(E entity, Frustum frustum, double x, double y, double z, float pt,
                                                    CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof Display)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        if (entity.getVehicle() == mc.player) { cir.setReturnValue(false); return; }
        // Kam die Mitfahrer-Meldung vor der Anzeige an, sitzt sie hier auf nichts: dann am Fluegelmodell erkennen
        if (entity instanceof Display.ItemDisplay d && entity.getVehicle() == null && entity.distanceToSqr(mc.player) < 36) {
            Identifier m = d.getItemStack().get(DataComponents.ITEM_MODEL);
            if (m != null && m.getNamespace().equals("awakened") && m.getPath().startsWith("fx/drachen_fluegel")) cir.setReturnValue(false);
        }
    }
}
