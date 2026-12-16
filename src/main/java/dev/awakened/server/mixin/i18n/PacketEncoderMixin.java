package dev.awakened.server.mixin.i18n;

import dev.awakened.server.i18n.Lang;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.PacketEncoder;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PacketEncoder.class)
public abstract class PacketEncoderMixin {
    private static final String ENCODE = "encode(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;Lio/netty/buffer/ByteBuf;)V";

    @ModifyVariable(method = ENCODE, at = @At("HEAD"), argsOnly = true)
    private Packet<?> fs$dialogs(Packet<?> p, ChannelHandlerContext ctx, Packet<?> same, ByteBuf out) {
        boolean en = Lang.english(ctx.channel());
        Lang.active(en);
        dev.awakened.server.gear.Art.active(dev.awakened.server.gear.Art.loaded(ctx.channel()));
        p = dev.awakened.server.core.Vanilla.clocks(ctx.channel(), p);
        return en ? Lang.dialogs(p) : p;
    }

    @Inject(method = ENCODE, at = @At("RETURN"))
    private void fs$done(ChannelHandlerContext ctx, Packet<?> p, ByteBuf out, CallbackInfo ci) { Lang.active(false); dev.awakened.server.gear.Art.active(false); }
}
