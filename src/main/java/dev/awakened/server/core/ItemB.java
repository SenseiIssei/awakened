package dev.awakened.server.core;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Baukasten fuer Items mit Namen, Beschreibung und eigenen Daten. */
public final class ItemB {
    private final ItemStack stack;
    private final List<Component> lore = new ArrayList<>();

    private ItemB(ItemStack s) { this.stack = s; }

    public static ItemB of(ItemLike item) { return new ItemB(new ItemStack(item)); }
    public static ItemB of(ItemLike item, int count) { return new ItemB(new ItemStack(item, count)); }
    public static ItemB of(ItemStack s) { return new ItemB(s.copy()); }

    /** Name ohne Kursiv. */
    public ItemB name(Component c) {
        stack.set(DataComponents.CUSTOM_NAME, noItalic(c));
        return this;
    }

    public ItemB name(String s, ChatFormatting... f) { return name(Msg.t(s, f)); }

    public ItemB lore(Component c) { lore.add(noItalic(c)); return this; }
    public ItemB lore(String s, ChatFormatting... f) { return lore(Msg.t(s, f.length == 0 ? new ChatFormatting[]{ChatFormatting.GRAY} : f)); }
    public ItemB lore(List<Component> l) { for (Component c : l) lore(c); return this; }
    public ItemB blank() { lore.add(Component.empty()); return this; }

    public ItemB glow() { stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true); return this; }
    public ItemB count(int n) { stack.setCount(Math.max(1, Math.min(99, n))); return this; }

    public ItemB data(Consumer<CompoundTag> c) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, c);
        return this;
    }

    public ItemStack build() {
        // Leere Felder (Rahmen) zeigen keinen Kasten beim Ueberfahren
        Component cn = stack.get(DataComponents.CUSTOM_NAME);
        if (lore.isEmpty() && cn != null && cn.getString().isBlank()) stack.set(DataComponents.TOOLTIP_DISPLAY, new net.minecraft.world.item.component.TooltipDisplay(true, new java.util.LinkedHashSet<>()));
        if (!lore.isEmpty()) stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    public static MutableComponent noItalic(Component c) {
        return Component.empty().withStyle(Style.EMPTY.withItalic(false)).append(c);
    }

    public static CompoundTag tag(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }
}
