package dev.awakened.server.system;

import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.ArrayList;
import java.util.List;

/** Eigene Mobs des Systems: Strafzone und Pruefung des Jobwechsels. */
public final class SysMobs {
    private SysMobs() {}

    public static final String CENTIPEDE = "sys_centipede";
    public static final String KNIGHT = "sys_knight";
    public static final String IGRIS = "sys_igris";

    public static void register() {
        Mobs.register(new MobSpec(CENTIPEDE, EntityTypes.SILVERFISH, "Riesenhundertfüßer")
                .hp(16).dmg(3).spd(0.42).size(3.0).kb(0.3).xp(3)
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, 0, false, false))));

        Mobs.register(new MobSpec(KNIGHT, EntityTypes.VINDICATOR, "Steinritter")
                .hp(24).dmg(3.5).spd(0.27).arm(6).size(1.1).xp(20)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    m.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                })
                .abilities(r -> {
                    List<dev.awakened.server.mobs.Ability> l = new ArrayList<>();
                    l.add(Abilities.unstuck());
                    return l;
                }));

        Mobs.register(new MobSpec(IGRIS, EntityTypes.WITHER_SKELETON, "Igris der Bluthund")
                .hp(90).dmg(6).spd(0.3).arm(10).size(1.35).xp(0)
                .boss("RED", 2)
                .gear((m, r) -> {
                    ItemStack helm = new ItemStack(Items.LEATHER_HELMET);
                    helm.set(DataComponents.DYED_COLOR, new DyedItemColor(0xA01010));
                    m.setItemSlot(EquipmentSlot.HEAD, helm);
                    m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                    m.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                    m.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
                })
                .abilities(r -> {
                    List<dev.awakened.server.mobs.Ability> l = new ArrayList<>();
                    l.add(Abilities.charge(100));
                    l.add(Abilities.leap(140));
                    l.add(Abilities.roar(400));
                    l.add(Abilities.enrage());
                    l.add(Abilities.unstuck());
                    return l;
                }));
    }
}
