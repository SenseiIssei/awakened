package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Vanilla;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wolken und Traenke der Nachtwesen wirken nicht auf nicht Erwachte. */
@Mixin(LivingEntity.class)
public abstract class SpareEffectMixin {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void fs$spare(MobEffectInstance e, Entity src, CallbackInfoReturnable<Boolean> cir) {
        if (src != null && Vanilla.spared(src, (Entity) (Object) this)) cir.setReturnValue(false);
    }
}
