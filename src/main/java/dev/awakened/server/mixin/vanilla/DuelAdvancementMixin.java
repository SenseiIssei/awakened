package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Hooks;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Geliehene Duell-Ausruestung (Netherit, Diamant ...) schaltet keine Vanilla-Erfolge frei. */
@Mixin(InventoryChangeTrigger.class)
abstract class DuelAdvancementMixin {
    @Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void fs$noDuelAdvancements(ServerPlayer p, Inventory inv, ItemStack s, CallbackInfo ci) {
        if (Hooks.inDuel.test(p)) ci.cancel();
    }
}
