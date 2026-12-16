package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Instances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * In Gates nutzt sich nichts ab: Ruestung, Waffen und Werkzeuge von Spielern
 * verlieren dort keine Haltbarkeit (Wunsch aus der Runde: nach einem S-Gate
 * war die Vanilla-Ruestung sonst stundenlang zu reparieren). Eigene Teile sind
 * ohnehin unzerstoerbar. Ausserhalb der Gates bleibt alles wie in Vanilla.
 */
@Mixin(ItemStack.class)
abstract class GateDurabilityMixin {
    /** Alle anderen hurtAndBreak-Wege landen hier (mit Spieler, falls es einer ist). */
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true)
    private void fs$noWearInGates(int amount, ServerLevel level, ServerPlayer player, Consumer<ItemStack> broken, CallbackInfo ci) {
        if (player != null && level.dimension() == Instances.DUNGEON) ci.cancel();
    }

    @Inject(method = "hurtWithoutBreaking", at = @At("HEAD"), cancellable = true)
    private void fs$noWearInGatesSoft(int amount, Player player, CallbackInfo ci) {
        if (player != null && player.level().dimension() == Instances.DUNGEON) ci.cancel();
    }
}
