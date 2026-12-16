package dev.awakened.server.mixin.enchants;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.awakened.server.enchants.Bows;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gluecksfang: zusaetzliche Wuerfe auf die Angel-Beute. */
@Mixin(FishingHook.class)
public abstract class FishingMixin {
    @WrapOperation(method = "retrieve", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<ItemStack> fs$angler(LootTable table, LootParams params, Operation<ObjectArrayList<ItemStack>> original,
                                                 @Local(argsOnly = true) ItemStack rod) {
        ObjectArrayList<ItemStack> items = original.call(table, params);
        int extra = Bows.extraCatch(((FishingHook) (Object) this).getPlayerOwner(), rod);
        for (int i = 0; i < extra; i++) items.addAll(original.call(table, params));
        return items;
    }
}
