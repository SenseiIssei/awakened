package dev.awakened.server.mixin.i18n;

import dev.awakened.server.i18n.Lang;
import dev.awakened.server.i18n.Translator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Der Amboss schickt den angezeigten (uebersetzten) Namen; das ist keine Umbenennung. */
@Mixin(AnvilMenu.class)
public abstract class AnvilNameMixin {
    @ModifyVariable(method = "setItemName", at = @At("HEAD"), argsOnly = true)
    private String fs$name(String name) {
        AnvilMenu m = (AnvilMenu) (Object) this;
        ItemStack s = m.getSlot(0).getItem();
        if (s.isEmpty() || name == null) return name;
        for (var l : m.slots) {
            if (!(l.container instanceof Inventory inv)) continue;
            if (inv.player instanceof ServerPlayer p && Lang.english(p) && Translator.component(s.getHoverName()).getString().equals(name)) return s.getHoverName().getString();
            break;
        }
        return name;
    }
}
