package dev.awakened.server.enchants;

import dev.awakened.server.core.Cfg;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Getragene Verzauberungen mit Zwischenspeicher. custom_data ist
 * unveraenderlich, deshalb reicht ein Vergleich der Referenzen der vier
 * Ruestungsteile; neu gelesen wird nur, wenn sich ein Teil geaendert hat.
 * Die gelieferte Map gehoert dem Speicher und darf nicht veraendert werden.
 */
public final class Worn {
    private Worn() {}

    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EnumMap<Ench, Integer> NONE = new EnumMap<>(Ench.class);

    private static final class Entry {
        final Object[] key = new Object[8];
        int disabled;
        EnumMap<Ench, Integer> map;
    }

    private static final Map<UUID, Entry> CACHE = new HashMap<>();

    public static EnumMap<Ench, Integer> of(ServerPlayer p) {
        if (!Cfg.I.enchants.enabled) return NONE;
        Entry e = CACHE.computeIfAbsent(p.getUUID(), k -> new Entry());
        int dis = EnchantConfig.I.disabled.hashCode();
        boolean same = e.map != null && e.disabled == dis;
        for (int i = 0; i < 4; i++) {
            ItemStack s = p.getItemBySlot(SLOTS[i]);
            Object item = s.getItem(), data = s.get(DataComponents.CUSTOM_DATA);
            if (e.key[i] != item || e.key[i + 4] != data) {
                e.key[i] = item;
                e.key[i + 4] = data;
                same = false;
            }
        }
        if (!same) {
            e.disabled = dis;
            e.map = EData.armor(p);
        }
        return e.map;
    }

    public static int lvl(ServerPlayer p, Ench e) {
        return of(p).getOrDefault(e, 0);
    }

    static void forget(UUID id) {
        CACHE.remove(id);
    }
}
