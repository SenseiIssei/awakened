package dev.awakened.server.mixin.system;

import dev.awakened.server.system.SecondLife;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class CustomClickMixin {
    @Inject(method = "handleCustomClickAction", at = @At("TAIL"))
    private void fs$click(ServerboundCustomClickActionPacket k, CallbackInfo ci) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl g)) return;
        String v = k.payload().flatMap(t -> t.asString()).orElse("");
        if (k.id().equals(SecondLife.ID)) SecondLife.answer(g.player, v);
        else if (k.id().equals(dev.awakened.server.tutorial.Tutorial.ID)) dev.awakened.server.tutorial.Tutorial.click(g.player, v);
        else if (k.id().equals(dev.awakened.server.party.Party.ID)) dev.awakened.server.party.Party.click(g.player, v);
    }
}
