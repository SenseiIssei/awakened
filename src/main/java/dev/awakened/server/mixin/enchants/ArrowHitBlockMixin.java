package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Bows;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Explosive Pfeile auch beim Einschlag in einen Block. */
@Mixin(AbstractArrow.class)
public abstract class ArrowHitBlockMixin {
    @Inject(method = "onHitBlock", at = @At("TAIL"))
    private void fs$enchantArrowBlock(BlockHitResult hit, CallbackInfo ci) {
        Bows.hitBlock((AbstractArrow) (Object) this, hit);
    }
}
