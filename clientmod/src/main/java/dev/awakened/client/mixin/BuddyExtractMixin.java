package dev.awakened.client.mixin;

import dev.awakened.client.buddy.Buddies;
import dev.awakened.client.buddy.BuddyForm;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.decoration.Mannequin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Erkennt Begleiterinnen am Skin (nur Mannequins, nie echte Spieler). */
@Mixin(AvatarRenderer.class)
abstract class BuddyExtractMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void fk$buddy(Avatar e, AvatarRenderState s, float pt, CallbackInfo ci) {
        int style = -1;
        if (e instanceof Mannequin && s.skin != null && !s.isInvisible) style = Buddies.style(s.skin.body().id());
        ((BuddyForm) s).fk$buddy(style);
        ((BuddyForm) s).fk$id(e.getId());
        if (style >= 0) {
            // Der Server dreht die Figur wie ihren Traeger (yRot). Die Koerperdrehung, die der Client
            // selbst aus Bewegungen schaetzt, weicht bei per Teleport bewegten Mannequins ab.
            // Der ganze Koerper dreht sich dorthin, wohin der Traeger schaut (im Gehen ist das die Laufrichtung).
            s.bodyRot = net.minecraft.util.Mth.rotLerp(pt, e.yHeadRotO, e.getYHeadRot());
            s.yRot = 0;
        }
    }
}
