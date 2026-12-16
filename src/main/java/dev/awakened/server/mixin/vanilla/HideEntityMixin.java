package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Vanilla;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blutmond-Wesen gibt es fuer nicht Erwachte nicht: weder zu sehen noch zu hoeren. */
@Mixin(Entity.class)
public abstract class HideEntityMixin {
    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void fs$hide(ServerPlayer p, CallbackInfoReturnable<Boolean> cir) {
        if (Vanilla.spared((Entity) (Object) this, p)) cir.setReturnValue(false);
    }

    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"))
    private void fs$before(SoundEvent s, float v, float p, CallbackInfo ci) {
        if (Vanilla.night((Entity) (Object) this)) Vanilla.push();
    }

    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("RETURN"))
    private void fs$after(SoundEvent s, float v, float p, CallbackInfo ci) {
        if (Vanilla.night((Entity) (Object) this)) Vanilla.pop();
    }
}
