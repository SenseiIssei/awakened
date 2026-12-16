package dev.awakened.server.mixin.i18n;

import dev.awakened.server.i18n.Lang;
import dev.awakened.server.i18n.Translator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.ItemLore;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Umbrochene Beschreibungen werden am Stueck uebersetzt und neu umbrochen. */
@Mixin(ItemLore.class)
public abstract class ItemLoreMixin {
    @Shadow @Final @Mutable public static StreamCodec<RegistryFriendlyByteBuf, ItemLore> STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void fs$wrap(CallbackInfo ci) {
        StreamCodec<RegistryFriendlyByteBuf, ItemLore> in = STREAM_CODEC;
        STREAM_CODEC = StreamCodec.of((b, v) -> {
            if (!Lang.active() || v.lines().isEmpty()) { in.encode(b, v); return; }
            var l = v.lines();
            try { l = Translator.lore(l); } catch (RuntimeException ignored) {}
            // Schon uebersetzt: beim Packen der einzelnen Zeilen nicht noch einmal
            Lang.active(false);
            try { in.encode(b, l == v.lines() ? v : new ItemLore(l)); } finally { Lang.active(true); }
        }, in::decode);
    }
}
