package dev.awakened.server.mixin.system;

import com.llamalad7.mixinextras.sugar.Local;
import dev.awakened.server.system.Weekly;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Regeln der Woche: Schaden und Heilung in Gates. */
@Mixin(LivingEntity.class)
public abstract class WeeklyMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float fs$weekly(float v, @Local(argsOnly = true) DamageSource src) { return Weekly.damage((LivingEntity) (Object) this, src.getEntity(), v); }

    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float fs$heal(float v) { return Weekly.heal((LivingEntity) (Object) this, v); }
}
