package dev.awakened.server.enchants;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Itemarten, auf die eine Verzauberung passt. */
public enum Kind {
    SWORD("Schwert"),
    AXE("Axt"),
    WEAPON("Nahkampfwaffe"),
    BOW("Bogen oder Armbrust"),
    HELMET("Helm"),
    CHEST("Brustpanzer"),
    LEGS("Hose"),
    BOOTS("Schuhe"),
    ARMOR("Rüstung"),
    PICKAXE("Spitzhacke"),
    TOOL("Werkzeug"),
    HOE("Hacke"),
    SHOVEL("Schaufel"),
    SHIELD("Schild"),
    FISHING("Angel"),
    ELYTRA("Elytra"),
    ANY("Alle Ausrüstung");

    public final String label;

    Kind(String label) { this.label = label; }

    public boolean matches(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        return switch (this) {
            case SWORD -> s.is(ItemTags.SWORDS);
            case AXE -> s.is(ItemTags.AXES);
            case WEAPON -> s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.TRIDENT) || s.is(Items.MACE);
            case BOW -> s.is(Items.BOW) || s.is(Items.CROSSBOW);
            case HELMET -> s.is(ItemTags.HEAD_ARMOR);
            case CHEST -> s.is(ItemTags.CHEST_ARMOR);
            case LEGS -> s.is(ItemTags.LEG_ARMOR);
            case BOOTS -> s.is(ItemTags.FOOT_ARMOR);
            case ARMOR -> s.is(ItemTags.HEAD_ARMOR) || s.is(ItemTags.CHEST_ARMOR) || s.is(ItemTags.LEG_ARMOR) || s.is(ItemTags.FOOT_ARMOR);
            case PICKAXE -> s.is(ItemTags.PICKAXES);
            case TOOL -> s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.HOES);
            case HOE -> s.is(ItemTags.HOES);
            case SHOVEL -> s.is(ItemTags.SHOVELS);
            case SHIELD -> s.has(DataComponents.BLOCKS_ATTACKS);
            case FISHING -> s.is(Items.FISHING_ROD);
            case ELYTRA -> s.is(Items.ELYTRA);
            case ANY -> s.has(DataComponents.MAX_DAMAGE) || gear(s);
        };
    }

    /** Auch Ausruestung ohne Haltbarkeit zaehlt. */
    private static boolean gear(ItemStack s) {
        return TOOL.matches(s) || WEAPON.matches(s) || BOW.matches(s) || ARMOR.matches(s) || SHIELD.matches(s) || FISHING.matches(s) || ELYTRA.matches(s);
    }

    /** Passt irgendeine Verzauberung auf dieses Item? */
    public static boolean any(ItemStack s) {
        for (Kind k : values()) if (k.matches(s)) return true;
        return false;
    }
}
