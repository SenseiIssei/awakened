package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Combat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stachelschild und Abpraller: Nahkampfangriff mit dem Schild abgefangen. */
@Mixin(LivingEntity.class)
public abstract class ShieldBlockMixin {
    @Inject(method = "blockUsingItem", at = @At("HEAD"))
    private void fs$shield(ServerLevel level, LivingEntity attacker, DamageSource source, float damage, boolean fullyBlocked, CallbackInfo ci) {
        Combat.blocked((LivingEntity) (Object) this, attacker);
    }
}
