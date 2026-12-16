package dev.awakened.server.mixin.art;

import dev.awakened.server.gear.Art;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Ausruestung bekommt beim Verschicken ihr eigenes Aussehen (nur fuer Clients mit Paket). */
@Mixin(ItemStack.class)
public abstract class ItemCodecMixin {
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, ItemStack> OPTIONAL_STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, ItemStack> OPTIONAL_UNTRUSTED_STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> OPTIONAL_LIST_STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void fs$wrap(CallbackInfo ci) {
        OPTIONAL_STREAM_CODEC = Art.codec(OPTIONAL_STREAM_CODEC, false);
        OPTIONAL_UNTRUSTED_STREAM_CODEC = Art.codec(OPTIONAL_UNTRUSTED_STREAM_CODEC, true);
        OPTIONAL_LIST_STREAM_CODEC = OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.collection(net.minecraft.core.NonNullList::createWithCapacity));
    }
}
