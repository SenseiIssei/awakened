package dev.awakened.server.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface MobAccess {
    @Accessor("goalSelector")
    GoalSelector fs$goals();

    @Accessor("targetSelector")
    GoalSelector fs$targets();
}
