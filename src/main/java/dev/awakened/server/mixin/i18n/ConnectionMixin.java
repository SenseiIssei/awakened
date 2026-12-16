package dev.awakened.server.mixin.i18n;

import dev.awakened.server.i18n.Lang;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich die Sprache, die der Client meldet. */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void fs$lang(ChannelHandlerContext ctx, Packet<?> p, CallbackInfo ci) {
        if (p instanceof ServerboundClientInformationPacket i) Lang.set(ctx.channel(), i.information().language());
    }
}
