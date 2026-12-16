package dev.awakened.server.mixin.gear;

import com.llamalad7.mixinextras.sugar.Local;
import dev.awakened.server.gear.GearCombat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Schadenshoehe am Anfang von hurtServer anpassen (Werte, Sets, Relikte, Minderung). */
@Mixin(LivingEntity.class)
public abstract class GearHurtMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float fs$gearDamage(float damage, @Local(argsOnly = true) DamageSource source) {
        return GearCombat.modify((LivingEntity) (Object) this, source, damage);
    }
}
