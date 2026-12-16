package dev.awakened.server.mixin.system;

import dev.awakened.server.system.SystemModule;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Schleichen + Handwechsel-Taste (F) loest eine Faehigkeit des Systems aus,
 * statt die Haende zu tauschen. Fabric hat dafuer kein Ereignis.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SwapHandsMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void fs$swapHands(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (packet.getAction() != ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) return;
        // Erst auf dem Server-Thread entscheiden (Vanilla plant das Paket selbst dorthin um).
        if (this.player == null || !this.player.level().getServer().isSameThread()) return;
        if (SystemModule.onSwapKey(this.player)) {
            ci.cancel();
            // Falls der Client schon getauscht anzeigt: Inventar neu senden.
            this.player.inventoryMenu.sendAllDataToRemote();
        }
    }
}
