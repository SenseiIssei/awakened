package dev.awakened.server.gear;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mixin.art.CustomDataAccess;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Aussehen (Transmog): Jede getragene Ruestung, auch Vanilla, kann ein anderes
 * Aussehen tragen. Auf dem Server bleibt das Teil, wie es ist (Werte, Gear
 * Score). Nur beim Verschicken an Clients wird Modell und Ruestungsbild
 * getauscht. Freigeschaltet sind die Vanilla-Ruestungen, "Unsichtbar" und
 * jedes eigene Teil aus der Sammlung (/ausruestung).
 */
public final class Transmog {
    private Transmog() {}

    static final String KEY = "fs_skin";
    static final String HIDDEN = "unsichtbar";
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    private static final String[] NAMES = {"Helm", "Brust", "Beine", "Schuhe", "Waffe"};
    private static final GearType[] TYPES = {GearType.HELM, GearType.BRUST, GearType.BEINE, GearType.SCHUHE};
    private static final Item[][] VANILLA = {
            {Items.LEATHER_HELMET, Items.CHAINMAIL_HELMET, Items.COPPER_HELMET, Items.IRON_HELMET, Items.GOLDEN_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET, Items.TURTLE_HELMET},
            {Items.LEATHER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.COPPER_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE, Items.ELYTRA},
            {Items.LEATHER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.COPPER_LEGGINGS, Items.IRON_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS},
            {Items.LEATHER_BOOTS, Items.CHAINMAIL_BOOTS, Items.COPPER_BOOTS, Items.IRON_BOOTS, Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS},
            {Items.WOODEN_SWORD, Items.STONE_SWORD, Items.COPPER_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD,
                    Items.IRON_AXE, Items.GOLDEN_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE, Items.MACE, Items.TRIDENT}};
    private static final int WEAPON = 4;
    private static final int PER_PAGE = 36;

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            for (String n : new String[]{"aussehen", "transmog"}) d.register(Commands.literal(n).executes(c -> { open(c.getSource().getPlayerOrException(), 1, 0); return 1; }));
        });
    }

    // ---------------------------------------------------------------- Daten am Teil

    /** Gewaehltes Aussehen oder null. */
    public static String skin(ItemStack s) {
        if (s.isEmpty()) return null;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        if (d == null) return null;
        String v = ((CustomDataAccess) (Object) d).fs$tag().getStringOr(KEY, "");
        return v.isEmpty() ? null : v;
    }

    static void set(ItemStack s, String skin) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> { if (skin == null) t.remove(KEY); else t.putString(KEY, skin); });
    }

    private static Item vanilla(String skin) {
        if (skin == null || !skin.startsWith("minecraft:")) return null;
        Identifier id = Identifier.tryParse(skin);
        return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }

    /** Fuer alle Clients: Vanilla-Aussehen und Unsichtbar. pack: auch eigene Modelle. Liefert eine Kopie oder s. */
    static ItemStack dress(ItemStack s, boolean pack) {
        String skin = skin(s);
        if (skin == null) return s;
        Equippable e = s.get(DataComponents.EQUIPPABLE);
        if (e == null) return weapon(s, skin, pack);
        ItemStack c = s.copy();
        if (skin.equals(HIDDEN)) {
            c.set(DataComponents.EQUIPPABLE, with(e, Optional.empty()));
            return c;
        }
        Item v = vanilla(skin);
        if (v != null) {
            Equippable ve = v.components().get(DataComponents.EQUIPPABLE);
            if (ve == null) return s;
            c.set(DataComponents.ITEM_MODEL, v.components().get(DataComponents.ITEM_MODEL));
            c.set(DataComponents.EQUIPPABLE, with(e, ve.assetId()));
            c.remove(DataComponents.TRIM);
            c.remove(DataComponents.DYED_COLOR);
            return c;
        }
        if (!pack) return s;
        Art.Look k = Art.look(skin);
        if (k == null) return s;
        c.set(DataComponents.ITEM_MODEL, k.model());
        if (k.worn()) c.set(DataComponents.EQUIPPABLE, with(e, k.asset()));
        c.remove(DataComponents.TRIM);
        c.remove(DataComponents.DYED_COLOR);
        return c;
    }

    /** Waffe (kein Ruestungsbild): nur das Modell tauschen; Unsichtbar gibt es hier nicht. */
    private static ItemStack weapon(ItemStack s, String skin, boolean pack) {
        if (skin.equals(HIDDEN)) return s;
        Item v = vanilla(skin);
        Identifier model = null;
        if (v != null) model = v.components().get(DataComponents.ITEM_MODEL);
        else if (pack) { Art.Look k = Art.look(skin); if (k != null) model = k.model(); }
        if (model == null) return s;
        ItemStack c = s.copy();
        c.set(DataComponents.ITEM_MODEL, model);
        return c;
    }

    private static Equippable with(Equippable e, Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset>> asset) {
        return new Equippable(e.slot(), e.equipSound(), asset, e.cameraOverlay(), e.allowedEntities(), e.dispensable(), e.swappable(), e.damageOnHurt(), e.equipOnInteract(), e.canBeSheared(), e.shearingSound());
    }

    /** Kreativ schickt das verkleidete Teil zurueck: Modell und Ruestungsbild wieder vom Original. */
    static ItemStack undress(ItemStack s) {
        if (skin(s) == null || GearData.is(s)) return s;
        s.set(DataComponents.ITEM_MODEL, s.getItem().components().get(DataComponents.ITEM_MODEL));
        Equippable proto = s.getItem().components().get(DataComponents.EQUIPPABLE);
        if (proto != null) s.set(DataComponents.EQUIPPABLE, proto);
        return s;
    }

    // ---------------------------------------------------------------- Menue

    private static String title(String skin) {
        if (skin == null) return "Original";
        if (skin.equals(HIDDEN)) return "Unsichtbar";
        Item v = vanilla(skin);
        if (v != null) return v.getDescriptionId();
        GearDef d = GearDb.item(skin);
        return d == null ? skin : d.name;
    }

    /** Name als Text, Vanilla-Namen in der Sprache des Clients. */
    private static net.minecraft.network.chat.MutableComponent name(String skin) {
        Item v = vanilla(skin);
        return v != null ? v.getName(new ItemStack(v)).copy() : net.minecraft.network.chat.Component.literal(title(skin));
    }

    private static List<String> choices(ServerPlayer p, int slot) {
        List<String> l = new ArrayList<>();
        l.add(null);
        if (slot != WEAPON) l.add(HIDDEN);
        for (Item v : VANILLA[slot]) l.add(BuiltInRegistries.ITEM.getKey(v).toString());
        GearPlayer g = GearPlayer.get(p);
        for (GearDef d : GearDb.ITEMS.values()) {
            boolean fits = slot == WEAPON ? d.type.affixGroup == 'W' : d.type == TYPES[slot];
            if (fits && g.has(d.id) && Art.has(d.id)) l.add(d.id);
        }
        return l;
    }

    private static ItemStack icon(String skin, int slot, boolean on) {
        ItemStack s;
        if (skin == null) s = ItemB.of(Items.BARRIER).name("Original", ChatFormatting.WHITE, ChatFormatting.BOLD).lore("Aussehen entfernen").build();
        else if (skin.equals(HIDDEN)) s = ItemB.of(Items.GLASS_PANE).name("Unsichtbar", ChatFormatting.AQUA, ChatFormatting.BOLD).lore("Das Teil wird nicht angezeigt,").lore("es schützt aber weiter.").build();
        else {
            Item v = vanilla(skin);
            Item base = v != null ? v : VANILLA[slot][VANILLA[slot].length > 6 ? 6 : 0];
            s = ItemB.of(base).name(name(skin).withStyle(v != null ? ChatFormatting.WHITE : ChatFormatting.LIGHT_PURPLE)).build();
            if (v == null) set(s, skin);
        }
        if (on) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    public static void open(ServerPlayer p, int slot, int page) {
        Gui g = new Gui(6, Msg.t("Aussehen", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        for (int i = 0; i < SLOTS.length; i++) {
            int k = i;
            ItemStack worn = p.getItemBySlot(SLOTS[i]);
            ItemStack show = worn.isEmpty() ? ItemB.of(Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.GRAY)).name(NAMES[i] + ": leer", ChatFormatting.GRAY).build()
                    : ItemB.of(worn.getItem()).name(NAMES[i], k == slot ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD).lore(net.minecraft.network.chat.Component.empty().append(Msg.t("Aussehen: ", ChatFormatting.LIGHT_PURPLE)).append(name(skin(worn)).withStyle(ChatFormatting.LIGHT_PURPLE))).lore(k == slot ? "Ausgewählt" : "Klick: auswählen", ChatFormatting.GRAY).build();
            if (k == slot) show.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.set(i < 4 ? 1 + i * 2 : 8, show, c -> Tasks.later(1, () -> open(c.player(), k, 0)));
        }
        List<String> l = choices(p, slot);
        int pages = Math.max(1, (l.size() + PER_PAGE - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(pages - 1, page));
        String now = skin(p.getItemBySlot(SLOTS[slot]));
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < l.size(); i++) {
            String sk = l.get(pg * PER_PAGE + i);
            boolean on = sk == null ? now == null : sk.equals(now);
            g.set(9 + i, icon(sk, slot, on), c -> apply(c.player(), slot, sk, pg));
        }
        if (pg > 0) g.set(45, ItemB.of(Items.ARROW).name("Vorherige Seite", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> open(c.player(), slot, pg - 1)));
        if (pg < pages - 1) g.set(53, ItemB.of(Items.ARROW).name("Nächste Seite", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> open(c.player(), slot, pg + 1)));
        g.set(49, ItemB.of(Items.BOOK).name("Aussehen", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Oben ein getragenes Teil oder die Waffe").lore("in der Hand wählen, darunter das Aussehen.").blank()
                .lore("Werte und Gear Score bleiben gleich.").lore("Neue Teile aus Gates schalten").lore("weitere Aussehen frei.").build());
        g.fillDefault();
        g.open(p);
    }

    private static void apply(ServerPlayer p, int slot, String sk, int page) {
        ItemStack worn = p.getItemBySlot(SLOTS[slot]);
        if (worn.isEmpty()) { Msg.actionbar(p, Msg.t(slot == WEAPON ? "Nimm erst eine Waffe in die Hand." : "Leg dort erst eine Rüstung an.", ChatFormatting.RED)); return; }
        ItemStack n = worn.copy();
        set(n, sk);
        p.setItemSlot(SLOTS[slot], n);
        Msg.privateSound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.6f, 1.3f);
        Msg.actionbar(p, net.minecraft.network.chat.Component.empty().append(Msg.t(NAMES[slot], ChatFormatting.LIGHT_PURPLE)).append(Msg.t(": ", ChatFormatting.LIGHT_PURPLE)).append(name(sk).withStyle(ChatFormatting.LIGHT_PURPLE)));
        Tasks.later(1, () -> open(p, slot, page));
    }
}
