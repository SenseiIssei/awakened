package dev.awakened.server.mixin.vanilla;

import dev.awakened.server.core.Instances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In Dungeons lassen Gegner nichts fallen: Beute gibt es nur am Ende (Kiste des Rangs).
 * Im Wabenreich bringen eigene Gegner ihre Beute selbst mit (wabe/WabeLeben), nicht die des Vanilla-Koerpers.
 */
@Mixin(LivingEntity.class)
public abstract class DungeonLootMixin {
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void fs$noDungeonLoot(ServerLevel l, DamageSource src, CallbackInfo ci) {
        if ((Object) this instanceof Player) return;
        if (l.dimension() == Instances.DUNGEON) ci.cancel();
        else if (l.dimension() == dev.awakened.server.wabe.Wabenreich.REICH && dev.awakened.server.mobs.Mobs.isCustom((LivingEntity) (Object) this)) ci.cancel();
    }
}
