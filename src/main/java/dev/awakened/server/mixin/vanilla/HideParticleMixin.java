package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Vanilla;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class HideParticleMixin {
    @Inject(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z", at = @At("HEAD"), cancellable = true)
    private void fs$awakeOnly(ServerPlayer p, boolean far, double x, double y, double z, Packet<?> k, CallbackInfoReturnable<Boolean> cir) {
        if (Vanilla.hiding() && Vanilla.is(p)) cir.setReturnValue(false);
    }
}
