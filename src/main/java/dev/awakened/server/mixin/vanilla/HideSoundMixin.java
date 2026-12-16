package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Vanilla;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(PlayerList.class)
public abstract class HideSoundMixin {
    @Shadow @Final private List<ServerPlayer> players;

    @Inject(method = "broadcast", at = @At("HEAD"), cancellable = true)
    private void fs$awakeOnly(Player except, double x, double y, double z, double r, ResourceKey<Level> dim, Packet<?> k, CallbackInfo ci) {
        if (!Vanilla.hiding()) return;
        ci.cancel();
        for (ServerPlayer p : players) {
            if (p == except || p.level().dimension() != dim || Vanilla.is(p)) continue;
            double dx = x - p.getX(), dy = y - p.getY(), dz = z - p.getZ();
            if (dx * dx + dy * dy + dz * dz < r * r) p.connection.send(k);
        }
    }
}
