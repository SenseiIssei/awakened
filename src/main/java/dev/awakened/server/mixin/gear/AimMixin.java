package dev.awakened.server.mixin.gear;

import dev.awakened.server.gear.Aim;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zielhilfe: ein Schlag ins Leere trifft in Gates den Gegner knapp daneben. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class AimMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleAttack", at = @At("TAIL"))
    private void fs$hit(ServerboundAttackPacket k, CallbackInfo ci) { Aim.hit(player); }

    @Inject(method = "handlePunch", at = @At("TAIL"))
    private void fs$punch(ServerboundPunchPacket k, CallbackInfo ci) { Aim.punch(player); }
}
