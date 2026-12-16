package dev.awakened.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.awakened.client.buddy.Buddies;
import dev.awakened.client.buddy.BuddyForm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Statt des Spielerkoerpers das 3D-Modell; das Namensschild bleibt. */
@Mixin(LivingEntityRenderer.class)
abstract class BuddySubmitMixin {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void fk$buddy(LivingEntityRenderState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera, CallbackInfo ci) {
        if (!(s instanceof AvatarRenderState a)) return;
        int style = ((BuddyForm) a).fk$buddy();
        if (style < 0 || !Buddies.submit(a, style, ((BuddyForm) a).fk$id(), pose, out)) return;
        if (a.nameTag != null) ((NameInvoker) this).fk$name(a, pose, out, camera);
        ci.cancel();
    }
}
