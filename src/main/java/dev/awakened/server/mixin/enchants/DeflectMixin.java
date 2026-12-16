package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Arrows;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Spiegelhaut: Geschosse zum Schuetzen zurueckwerfen. */
@Mixin(Entity.class)
public abstract class DeflectMixin {
    @Inject(method = "deflection", at = @At("HEAD"), cancellable = true)
    private void fs$mirror(Projectile projectile, CallbackInfoReturnable<ProjectileDeflection> cir) {
        if (!((Object) this instanceof ServerPlayer p)) return;
        ProjectileDeflection d = Arrows.mirror(p, projectile);
        if (d != null) cir.setReturnValue(d);
    }
}
