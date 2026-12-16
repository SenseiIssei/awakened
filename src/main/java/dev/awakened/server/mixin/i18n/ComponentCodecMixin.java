package dev.awakened.server.mixin.i18n;

import dev.awakened.server.i18n.Translator;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/** Alle Texte laufen beim Verschicken durch den Uebersetzer. */
@Mixin(ComponentSerialization.class)
public abstract class ComponentCodecMixin {
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, Component> STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, Optional<Component>> OPTIONAL_STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, Component> TRUSTED_STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, Optional<Component>> TRUSTED_OPTIONAL_STREAM_CODEC;
    @Shadow @Final @Mutable public static StreamCodec<ByteBuf, Component> TRUSTED_CONTEXT_FREE_STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void fs$wrap(CallbackInfo ci) {
        STREAM_CODEC = Translator.codec(STREAM_CODEC);
        OPTIONAL_STREAM_CODEC = STREAM_CODEC.apply(ByteBufCodecs::optional);
        TRUSTED_STREAM_CODEC = Translator.codec(TRUSTED_STREAM_CODEC);
        TRUSTED_OPTIONAL_STREAM_CODEC = TRUSTED_STREAM_CODEC.apply(ByteBufCodecs::optional);
        TRUSTED_CONTEXT_FREE_STREAM_CODEC = Translator.codec(TRUSTED_CONTEXT_FREE_STREAM_CODEC);
    }
}
