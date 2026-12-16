package dev.awakened.server.mixin.system;

import dev.awakened.server.system.skills.Keys;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Weitere Ausloeser der Faehigkeiten: Schleichen + Werfen, Schleichen +
 * Linksklick in die Luft, Doppelsprung. Fabric hat dafuer keine Ereignisse.
 * Entschieden wird immer erst auf dem Server-Thread.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SkillKeysMixin {
    @Shadow public ServerPlayer player;

    @Unique
    private boolean fs$main() {
        return this.player != null && this.player.level().getServer().isSameThread();
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void fs$action(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (!fs$main()) return;
        // Bewusst kein switch: er wuerde im Mixin eine Hilfsklasse erzeugen.
        ServerboundPlayerActionPacket.Action a = packet.getAction();
        if (a == ServerboundPlayerActionPacket.Action.DROP_ITEM || a == ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS) {
            if (!Keys.onDrop(this.player)) return;
            ci.cancel();
            // Der Client hat den Wurf schon vorweggenommen: Inventar neu senden.
            this.player.containerMenu.sendAllDataToRemote();
        } else if (a == ServerboundPlayerActionPacket.Action.STAB) {
            Keys.onStab(this.player);
        } else if (a == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK || a == ServerboundPlayerActionPacket.Action.CHANGE_DESTROY_DIRECTION
                || a == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK || a == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) {
            Keys.onDig(this.player);
        }
    }

    @Inject(method = "handleAttack", at = @At("HEAD"))
    private void fs$attack(ServerboundAttackPacket packet, CallbackInfo ci) {
        if (fs$main()) Keys.onAttack(this.player);
    }

    @Inject(method = "handlePunch", at = @At("HEAD"))
    private void fs$punch(ServerboundPunchPacket packet, CallbackInfo ci) {
        if (fs$main()) Keys.onPunch(this.player);
    }

    @Inject(method = "handlePlayerInput", at = @At("HEAD"))
    private void fs$input(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        if (fs$main() && packet.input().jump() && !this.player.getLastClientInput().jump()) Keys.onJumpKey(this.player);
    }

    @Inject(method = "handlePlayerAbilities", at = @At("HEAD"), cancellable = true)
    private void fs$abilities(ServerboundPlayerAbilitiesPacket packet, CallbackInfo ci) {
        if (fs$main() && Keys.onFly(this.player, packet.isFlying())) ci.cancel();
    }
}
