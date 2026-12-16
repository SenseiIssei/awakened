package dev.awakened.server.mixin;

import dev.awakened.server.mobs.Foes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Eigene Gegner nehmen nur Spieler und deren Helfer ins Visier (gilt fuer Ziele und fuer das Gehirn). */
@Mixin(Mob.class)
public abstract class MobTargetMixin {
    @Inject(method = "asValidTarget", at = @At("HEAD"), cancellable = true)
    private void fs$valid(LivingEntity target, CallbackInfoReturnable<LivingEntity> cir) {
        if (target != null && Foes.foe((Mob) (Object) this) && !Foes.mayAttack((Mob) (Object) this, target)) cir.setReturnValue(null);
    }

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void fs$set(LivingEntity target, CallbackInfo ci) {
        if (target != null && Foes.foe((Mob) (Object) this) && !Foes.mayAttack((Mob) (Object) this, target)) ci.cancel();
    }
}
