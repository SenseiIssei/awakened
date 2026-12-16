package dev.awakened.server.enchants;

import dev.awakened.server.core.ItemB;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/** Kopf-Drops fuer Kopfjaeger. */
final class Heads {
    private Heads() {}

    static ItemStack of(LivingEntity v) {
        if (v instanceof Player pl) {
            ItemStack s = new ItemStack(Items.PLAYER_HEAD);
            s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(pl.getGameProfile()));
            return ItemB.of(s).lore("Erbeutet mit Kopfjäger", ChatFormatting.DARK_GRAY).build();
        }
        EntityType<?> t = v.getType();
        if (t == EntityTypes.ZOMBIE || t == EntityTypes.HUSK || t == EntityTypes.DROWNED) return new ItemStack(Items.ZOMBIE_HEAD);
        if (t == EntityTypes.SKELETON || t == EntityTypes.STRAY || t == EntityTypes.BOGGED) return new ItemStack(Items.SKELETON_SKULL);
        if (t == EntityTypes.CREEPER) return new ItemStack(Items.CREEPER_HEAD);
        if (t == EntityTypes.WITHER_SKELETON) return new ItemStack(Items.WITHER_SKELETON_SKULL);
        if (t == EntityTypes.PIGLIN || t == EntityTypes.PIGLIN_BRUTE) return new ItemStack(Items.PIGLIN_HEAD);
        if (t == EntityTypes.ENDER_DRAGON) return new ItemStack(Items.DRAGON_HEAD);
        return ItemStack.EMPTY;
    }
}
