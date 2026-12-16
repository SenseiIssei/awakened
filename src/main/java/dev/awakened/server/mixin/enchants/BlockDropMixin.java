package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Mining;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Autoschmelzen und Telepathie: Drops beim Abbau durch einen Spieler umleiten. */
@Mixin(Block.class)
public abstract class BlockDropMixin {
    @Inject(
            method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"), cancellable = true)
    private static void fs$enchantDrops(BlockState state, Level level, BlockPos pos, BlockEntity be, Entity breaker, ItemStack tool, CallbackInfo ci) {
        if (Mining.drops(state, level, pos, be, breaker, tool)) ci.cancel();
    }
}
