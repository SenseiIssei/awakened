package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.dream.Traeume;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Im Traumbett liegen bleiben: die Dungeon-Welt erlaubt sonst keinen Schlaf und weckt
 * im naechsten Takt. Gilt nur fuer Traeumende, der Traum weckt sie selbst wieder.
 */
@Mixin(Player.class)
public abstract class DreamSleepMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
    private boolean fs$dreamSleep(BedRule rule, Level level) {
        if ((Object) this instanceof ServerPlayer sp && Traeume.of(sp) != null) return true;
        return rule.canSleep(level);
    }
}
