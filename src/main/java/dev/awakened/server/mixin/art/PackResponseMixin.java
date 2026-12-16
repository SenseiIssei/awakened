package dev.awakened.server.mixin.art;

import dev.awakened.server.gear.Art;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class PackResponseMixin {
    @Inject(method = "handleResourcePackResponse", at = @At("TAIL"))
    private void fs$pack(ServerboundResourcePackPacket k, CallbackInfo ci) { Art.response((ServerCommonPacketListenerImpl) (Object) this, k); }
}
