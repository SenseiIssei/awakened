package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Entfernt interne Verzauberungen fremder Datenpakete von Spieler-Items.
 * Mine Treasure hat unter mt:technical/ und mt:treasure/ Hilfsverzauberungen fuer
 * seine eigenen Hilfsobjekte; sie fuehren jeden Takt Funktionen mit "kill @s" aus.
 * Auf Spieler-Ruestung toetet das den Traeger (Todesschleife am 04.12., ueber
 * /fsgear perfekt, das damals alle Verzauberungen des Registers nahm).
 * Geprueft wird nur beim Einloggen, nach dem Wiederbeleben und beim Anlegen.
 */
public final class FremdZauber {
    private FremdZauber() {}

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> later(h.player, true));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> later(now, false));
        ServerEntityEvents.EQUIPMENT_CHANGE.register((e, slot, before, after) -> {
            if (e instanceof ServerPlayer p && bad(after)) later(p, false);
        });
    }

    /** Nie im Ereignis selbst am Inventar aendern: einen Takt spaeter. */
    private static void later(ServerPlayer p, boolean all) {
        Tasks.later(1, () -> { if (!p.isRemoved()) clean(p, all); });
    }

    static int clean(ServerPlayer p, boolean all) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (strip(p.getItemBySlot(slot))) n++;
        if (all) {
            n += strip(p.getInventory());
            n += strip(p.getEnderChestInventory());
        }
        if (n > 0) Awakened.LOG.warn("Fremde Hilfsverzauberungen von {} Teilen bei {} entfernt", n, p.getGameProfile().name());
        return n;
    }

    private static int strip(Container c) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (strip(c.getItem(i))) n++;
        return n;
    }

    static boolean bad(ItemStack s) {
        ItemEnchantments e = s.isEmpty() ? null : s.get(DataComponents.ENCHANTMENTS);
        if (e == null || e.isEmpty()) return false;
        for (Holder<Enchantment> h : e.keySet()) if (bad(h)) return true;
        return false;
    }

    static boolean strip(ItemStack s) {
        if (!bad(s)) return false;
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(s.get(DataComponents.ENCHANTMENTS));
        m.removeIf(FremdZauber::bad);
        s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
        return true;
    }

    static boolean bad(Holder<Enchantment> h) {
        return h.unwrapKey().map(k -> {
            Identifier id = k.identifier();
            return id.getNamespace().equals("mt") && (id.getPath().startsWith("technical/") || id.getPath().startsWith("treasure/"));
        }).orElse(false);
    }
}
