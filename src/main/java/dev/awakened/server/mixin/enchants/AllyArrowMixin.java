package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Arrows;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Heilpfeil und Gefaehrtensprung: Pfeile auf Mitspieler heilen oder holen dich zu ihnen. */
@Mixin(AbstractArrow.class)
public abstract class AllyArrowMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void fs$allyArrow(EntityHitResult hit, CallbackInfo ci) {
        if (Arrows.ally((AbstractArrow) (Object) this, hit)) ci.cancel();
    }
}
