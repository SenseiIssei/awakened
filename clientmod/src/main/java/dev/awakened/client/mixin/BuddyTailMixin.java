package dev.awakened.client.mixin;

import dev.awakened.client.buddy.Buddies;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.ItemDisplayEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kohakus Schweife als Item-Anzeigen ausblenden, wenn das 3D-Modell sie schon traegt. */
@Mixin(DisplayRenderer.ItemDisplayRenderer.class)
abstract class BuddyTailMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Display$ItemDisplay;Lnet/minecraft/client/renderer/entity/state/ItemDisplayEntityRenderState;F)V", at = @At("TAIL"))
    private void fk$tail(Display.ItemDisplay d, ItemDisplayEntityRenderState s, float pt, CallbackInfo ci) {
        Identifier m = d.getItemStack().get(DataComponents.ITEM_MODEL);
        if (m != null && m.getNamespace().equals("awakened") && m.getPath().equals("fx/begleiter/fuchsschweif")
                && Buddies.model(0) != null) s.item.clear();
    }
}
