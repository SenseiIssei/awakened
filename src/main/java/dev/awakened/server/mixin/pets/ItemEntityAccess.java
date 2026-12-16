package dev.awakened.server.mixin.pets;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

/** Werfer und Zielspieler eines liegenden Items (fuer das Einsammeln der Wesen). */
@Mixin(ItemEntity.class)
public interface ItemEntityAccess {
    @Accessor("thrower")
    EntityReference<Entity> fs$thrower();

    @Accessor("target")
    UUID fs$target();
}
