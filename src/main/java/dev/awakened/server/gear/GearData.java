package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.EData;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Ausruestung auf Items: alles steht in custom_data unter "fs_gear"
 * {id, rank, q, plus, uid, set, fresh, af{wurf}}. Werte, Name und
 * Beschreibung werden daraus gebaut. Der Anzeigename liegt in item_name, ein
 * Name vom Amboss (custom_name) bleibt deshalb erhalten.
 */
public final class GearData {
    private GearData() {}

    public static final String KEY = "fs_gear";

    // ---------------------------------------------------------------- Lesen

    /** Das Teil auf diesem Stapel oder null. */
    public static GearItem read(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? null : read(d);
    }

    static GearItem read(CustomData d) {
        CompoundTag all = d.copyTag();
        if (!all.contains(KEY)) return null;
        CompoundTag t = all.getCompoundOrEmpty(KEY);
        GearDef def = GearDb.item(t.getStringOr("id", ""));
        if (def == null) return null;
        EnumMap<Affix, Integer> af = new EnumMap<>(Affix.class);
        CompoundTag at = t.getCompoundOrEmpty("af");
        for (String k : at.keySet()) {
            Affix a = Affix.byId(k);
            if (a != null && a.fits(def.type)) af.put(a, at.getIntOr(k, 0));
        }
        return new GearItem(def, Rank.parse(t.getStringOr("rank", "F"), Rank.F), rarity(t, def),
                Math.max(0, Math.min(Forge.MAX_PLUS, t.getIntOr("plus", 0))), af, t.getLongOr("uid", 0));
    }

    /** "q" ist der Name; "rar" die Nummer aus der Zeit mit fuenf Seltenheiten. */
    private static Rarity rarity(CompoundTag t, GearDef def) {
        if (def.unique()) return def.min;
        String q = t.getStringOr("q", "");
        return q.isEmpty() ? Rarity.legacy(t.getIntOr("rar", 0)) : Rarity.parse(q, def.min);
    }

    public static boolean is(ItemStack s) { return read(s) != null; }

    /** Attribute stammen aus einem aelteren Stand der Werte (Balance.VERSION) und muessen neu. */
    static boolean stale(ItemStack s) { return tag(s).getIntOr("bal", 1) < Balance.VERSION; }

    static CompoundTag tag(ItemStack s) { return ItemB.tag(s).getCompoundOrEmpty(KEY); }

    /** Wie viele Teile des Sets die Anzeige gerade als getragen zeigt. */
    static int shownSet(ItemStack s) { return tag(s).getIntOr("set", 0); }

    /** Frisch aus der Beute, noch nicht angesagt. */
    static boolean fresh(ItemStack s) { return tag(s).getBooleanOr("fresh", false); }

    // ---------------------------------------------------------------- Bauen

    public static ItemStack create(GearDef def, Rank rank, Rarity rarity, RandomSource r, boolean fresh) {
        Rarity q = def.unique() || !rarity.atLeast(def.min) ? def.min : rarity;
        EnumMap<Affix, Integer> af = Affix.fill(new EnumMap<>(Affix.class), def.type, q, r);
        GearItem g = new GearItem(def, rank, q, 0, af, r.nextLong());
        ItemStack s = new ItemStack(def.base);
        look(s, def);
        write(s, g);
        if (fresh) edit(s, t -> t.putBoolean("fresh", true));
        return s;
    }

    /** Einmaliges Aussehen: Farbe, Besatz, Modell. Wird spaeter nie ueberschrieben. */
    private static void look(ItemStack s, GearDef def) {
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        // Ohne Haltbarkeit passt das Teil nicht ins Reparieren an der Werkbank, das es verbrauchen wuerde.
        s.remove(DataComponents.MAX_DAMAGE);
        s.remove(DataComponents.DAMAGE);
        s.remove(DataComponents.REPAIRABLE);
        s.remove(DataComponents.COOKING_FUEL);
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        if (def.dye >= 0) s.set(DataComponents.DYED_COLOR, new DyedItemColor(def.dye));
        if (def.model != null) s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(def.model));
        if (def.hasActive() && !def.type.nativeUse) {
            s.set(DataComponents.USE_COOLDOWN, new UseCooldown(def.cooldown, Optional.of(cooldownGroup(def))));
        }
        if (Tasks.server == null) return;
        try {
            var reg = Tasks.server.registryAccess();
            if (def.trimMat != null) {
                s.set(DataComponents.TRIM, new ArmorTrim(reg.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(def.trimMat),
                        reg.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(def.trimPat)));
            }
            if (def.type == GearType.DREIZACK) s.enchant(reg.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOYALTY), 3);
        } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Aussehen " + def.id, e);
        }
    }

    /** Eigene Abklingzeit-Gruppe, damit nicht alle Schwerter gleichzeitig sperren. */
    static Identifier cooldownGroup(GearDef def) { return Identifier.fromNamespaceAndPath(Awakened.ID, "gear/" + def.id); }

    /** Aussehen wieder wie vom Server gemeint (siehe Art.undress). */
    static void restore(ItemStack s, GearDef def) {
        s.remove(DataComponents.TOOLTIP_STYLE);
        for (var c : List.of(DataComponents.ITEM_MODEL, DataComponents.EQUIPPABLE)) reset(s, c);
        look(s, def);
        GearItem g = read(s);
        if (g != null) write(s, g);
    }

    private static <T> void reset(ItemStack s, net.minecraft.core.component.DataComponentType<T> c) {
        T v = s.getItem().components().get(c);
        if (v == null) s.remove(c); else s.set(c, v);
    }

    // ---------------------------------------------------------------- Schreiben

    static void edit(ItemStack s, java.util.function.Consumer<CompoundTag> c) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, all -> {
            CompoundTag t = all.getCompoundOrEmpty(KEY).copy();
            c.accept(t);
            all.put(KEY, t);
        });
    }

    /** Werte ins Item schreiben und alles Sichtbare neu aufbauen. Verzauberungen bleiben. */
    static void write(ItemStack s, GearItem g) {
        edit(s, t -> {
            t.putString("id", g.def().id);
            t.putString("rank", g.rank().name());
            t.putString("q", g.rarity().name());
            t.remove("rar");
            t.putInt("plus", g.plus());
            t.putLong("uid", g.uid());
            t.putInt("bal", Balance.VERSION);
            CompoundTag at = new CompoundTag();
            for (Map.Entry<Affix, Integer> e : g.affixes().entrySet()) at.putInt(e.getKey().id, e.getValue());
            t.put("af", at);
        });
        if (g.def().type.relic()) s.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        else s.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes(g));
        s.set(DataComponents.RARITY, g.rarity().vanilla);
        s.set(DataComponents.TOOLTIP_DISPLAY, hidden());
        name(s, g);
        lore(s, g, shownSet(s));
    }

    private static TooltipDisplay hidden() {
        LinkedHashSet<net.minecraft.core.component.DataComponentType<?>> h = new LinkedHashSet<>(List.of(
                DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.UNBREAKABLE, DataComponents.DYED_COLOR, DataComponents.TRIM, DataComponents.ENCHANTMENTS));
        return new TooltipDisplay(false, h);
    }

    private static void name(ItemStack s, GearItem g) {
        String old = s.getOrDefault(DataComponents.ITEM_NAME, Component.empty()).getString();
        String now = g.def().name + (g.plus() > 0 ? " +" + g.plus() : "");
        s.set(DataComponents.ITEM_NAME, g.rarity().text(now).withStyle(st -> st.withBold(g.rarity().atLeast(Rarity.LEGENDAER))));
        // Transmog haelt den alten Namen fest: dann neu bauen lassen.
        Component custom = s.get(DataComponents.CUSTOM_NAME);
        boolean transmog = ItemB.tag(s).getBooleanOr(EData.TM, false);
        if (transmog && custom != null && custom.getString().replaceAll(" \\[\\d+\\]$", "").equals(old)) s.remove(DataComponents.CUSTOM_NAME);
    }

    /** Beschreibung neu bauen. Oben bleiben die Zeilen der Verzauberungen stehen. */
    static void lore(ItemStack s, GearItem g, int worn) {
        // Vanilla-Verzauberungen stehen kurz in der eigenen Beschreibung, die lange Vanilla-Liste ist aus.
        var ench = s.getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        List<Component> vanilla = new java.util.ArrayList<>();
        for (var e : ench.entrySet()) vanilla.add(net.minecraft.world.item.enchantment.Enchantment.getFullname(e.getKey(), e.getIntValue()));
        int hash = vhash(ench);
        edit(s, t -> t.putInt("vh", hash));
        List<Component> own = GearLore.build(g, worn, false, vanilla);
        // Zu lang fuer den Bildschirm (eigene Verzauberungen kommen oben noch dazu): kurze Form.
        int custom = (EData.read(s).size() + 1) / 2;
        if (own.size() + custom > 30) own = GearLore.build(g, worn, true, vanilla);
        s.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(own));
        CustomData.update(DataComponents.CUSTOM_DATA, s, c -> c.remove(EData.LORE_N));
        EData.refresh(s);
        // refresh entfernt den Glanz, wenn keine eigene Verzauberung drauf ist.
        if (g.rarity().atLeast(Rarity.LEGENDAER)) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    /** Nur die Set-Anzeige aendern. */
    static void showSet(ItemStack s, GearItem g, int worn) {
        edit(s, t -> { if (worn > 0) t.putInt("set", worn); else t.remove("set"); });
        lore(s, g, worn);
    }

    static void clearFresh(ItemStack s) { edit(s, t -> t.remove("fresh")); }

    /** Haben sich die Vanilla-Verzauberungen seit der letzten Beschreibung geaendert (Amboss)? */
    static boolean enchStale(ItemStack s) {
        return tag(s).getIntOr("vh", 0) != vhash(s.getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));
    }

    /** Ueber Neustarts gleich (Namen statt Objekt-Kennungen), Reihenfolge egal. */
    private static int vhash(net.minecraft.world.item.enchantment.ItemEnchantments e) {
        int h = 0;
        for (var x : e.entrySet()) h += x.getKey().getRegisteredName().hashCode() * 31 + x.getIntValue();
        return h;
    }

    // ---------------------------------------------------------------- Attribute

    private static Identifier mod(GearItem g, String what) {
        String slot = g.def().type == GearType.SCHILD ? "shield" : g.def().type.slot == null ? "any" : g.def().type.slot.getName();
        return Identifier.fromNamespaceAndPath(Awakened.ID, "gear_" + slot.toLowerCase(Locale.ROOT) + "_" + what);
    }

    /**
     * Feste Kennung je Platz und Wert, damit nie zwei gleiche stapeln. Leben
     * steckt nicht hier, sondern als dauerhafter Modifier am Spieler (Loadout):
     * Werte aus Items fehlen beim Einloggen einen Takt lang, und das Leben
     * wuerde jedes Mal auf 20 gekappt.
     */
    private static ItemAttributeModifiers attributes(GearItem g) {
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder();
        GearType t = g.def().type;
        if (t.relic()) return b.build();
        EquipmentSlotGroup grp = t.group();
        if (t.armor()) {
            int part = t.ordinal() - GearType.HELM.ordinal();
            add(b, g, Attributes.ARMOR, "armor", Balance.armor(g, part), grp);
            add(b, g, Attributes.ARMOR_TOUGHNESS, "toughness", Balance.tough(g) + Balance.round(g.affix(Affix.ZAEHIGKEIT)), grp);
            add(b, g, Attributes.KNOCKBACK_RESISTANCE, "knockback", Balance.knock(g) + Balance.round(g.affix(Affix.STANDFEST)), grp);
        } else {
            if (t.damage > 0) add(b, g, Attributes.ATTACK_DAMAGE, "damage", Balance.attack(g) - 1, grp);
            if (t.speed > 0) add(b, g, Attributes.ATTACK_SPEED, "speed", t.speed - 4, grp);
            add(b, g, Attributes.ARMOR_TOUGHNESS, "toughness", Balance.round(g.affix(Affix.ZAEHIGKEIT)), grp);
            add(b, g, Attributes.KNOCKBACK_RESISTANCE, "knockback", Balance.round(g.affix(Affix.STANDFEST)), grp);
        }
        mult(b, g, Attributes.MOVEMENT_SPEED, "run", g.affix(Affix.LAUF), grp);
        mult(b, g, Attributes.ATTACK_SPEED, "swing", g.affix(Affix.HIEBTEMPO), grp);
        if (t == GearType.WERKZEUG) mult(b, g, Attributes.BLOCK_BREAK_SPEED, "dig", 0.2, grp);
        return b.build();
    }

    private static void add(ItemAttributeModifiers.Builder b, GearItem g, Holder<Attribute> a, String what, double v, EquipmentSlotGroup grp) {
        if (Math.abs(v) > 1e-6) b.add(a, new AttributeModifier(mod(g, what), v, AttributeModifier.Operation.ADD_VALUE), grp);
    }

    private static void mult(ItemAttributeModifiers.Builder b, GearItem g, Holder<Attribute> a, String what, double v, EquipmentSlotGroup grp) {
        if (Math.abs(v) > 1e-6) b.add(a, new AttributeModifier(mod(g, what), v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), grp);
    }
}
