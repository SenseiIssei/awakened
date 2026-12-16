package dev.awakened.server.mixin.pets;

import dev.awakened.server.pets.PetLoot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Verschmelzen zwei liegende Items, bleibt erhalten, dass ein Teil davon einem Spieler gehoert. */
@Mixin(ItemEntity.class)
public abstract class ItemMergeMixin {
    @Inject(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"), require = 0)
    private static void fs$keepOwner(ItemEntity toItem, ItemStack toStack, ItemEntity fromItem, ItemStack fromStack, CallbackInfo ci) {
        PetLoot.onMerge(toItem, fromItem);
    }
}
