package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Hooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Duell-Gegner duerfen sich treffen, auch wenn PvP auf dem Server aus ist
 * oder beide im selben Team sind. Sonst bleibt alles wie in Vanilla.
 */
@Mixin(ServerPlayer.class)
abstract class DuelPvpMixin {
    @Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
    private void fs$duel(Player other, CallbackInfoReturnable<Boolean> cir) {
        if (other instanceof ServerPlayer o && Hooks.duelPvp.test((ServerPlayer) (Object) this, o)) cir.setReturnValue(true);
    }
}
