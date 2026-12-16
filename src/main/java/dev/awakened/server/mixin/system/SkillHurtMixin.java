package dev.awakened.server.mixin.system;

import com.llamalad7.mixinextras.sugar.Local;
import dev.awakened.server.system.skills.Guard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Schadensminderung durch Faehigkeiten (Gletscherpanzer, Letzte Wacht, Spottruf, Meisterbonus). */
@Mixin(LivingEntity.class)
public abstract class SkillHurtMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float fs$skillDamage(float damage, @Local(argsOnly = true) DamageSource source) {
        return Guard.modify((LivingEntity) (Object) this, source, damage);
    }
}
