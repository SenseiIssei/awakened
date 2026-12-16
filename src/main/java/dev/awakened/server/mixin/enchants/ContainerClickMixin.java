package dev.awakened.server.mixin.enchants;

import dev.awakened.server.enchants.Apply;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drag and Drop von Buechern und Schriftrollen auf Items im Spielerinventar. */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void fs$enchantClick(int slotIndex, int buttonNum, ContainerInput input, Player player, CallbackInfo ci) {
        if (Apply.click((AbstractContainerMenu) (Object) this, slotIndex, buttonNum, input, player)) ci.cancel();
    }
}
