package dev.awakened.server.mixin.enchants;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.awakened.server.enchants.Soulbound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Seelengebunden: gebundene Items beim Tod nicht fallen lassen. */
@Mixin(Player.class)
public abstract class SoulboundMixin {
    @WrapMethod(method = "dropEquipment")
    private void fs$soulbound(ServerLevel level, Operation<Void> original) {
        Soulbound.Kept kept = Soulbound.take((Player) (Object) this, level);
        try {
            original.call(level);
        } finally {
            Soulbound.restore((Player) (Object) this, kept);
        }
    }
}
