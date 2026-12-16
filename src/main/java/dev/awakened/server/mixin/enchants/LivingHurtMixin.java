package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Combat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Schadenshoehe am Anfang von hurtServer anpassen (Hinrichtung, Gepanzert usw.). */
@Mixin(LivingEntity.class)
public abstract class LivingHurtMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float fs$enchantDamage(float damage, @Local(argsOnly = true) DamageSource source) {
        return dev.awakened.server.mobs.Mobs.tough((LivingEntity) (Object) this, Combat.modify((LivingEntity) (Object) this, source, damage));
    }
}
