package dev.awakened.server.gear;

import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.enchants.EData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Material fuer die Schmiede. Grund-Item ist der Pruefungsschluessel: kein
 * Rezept, kein Block, kein Rechtsklick. Das Aussehen kommt ueber item_model.
 */
public enum Mat {
    SPLITTER_WRACK("splitter_wrack", "Sternenwrack-Splitter", 0x9FD3FF, "amethyst_shard", Rarity.SELTEN, "Summt leise, wenn die Nacht klar ist."),
    SPLITTER_TIDE("splitter_tide", "Flutsplitter", 0x2FC2B6, "prismarine_shard", Rarity.SELTEN, "Immer feucht, auch in der Wüste."),
    SPLITTER_COG("splitter_cog", "Zahnsplitter", 0xE0A23C, "copper_ingot", Rarity.SELTEN, "Dreht sich, sobald keiner hinsieht."),
    SPLITTER_BLOOD("splitter_blood", "Blutglas-Splitter", 0xD0304A, "redstone", Rarity.SELTEN, "Warm wie eine Hand."),
    SPLITTER_TOMB("splitter_tomb", "Grabsplitter", 0xD8C27A, "gold_nugget", Rarity.SELTEN, "Staub, der nicht fallen will."),
    SPLITTER_GOBLIN("splitter_goblin", "Höhlensplitter", 0x7FC04A, "slime_ball", Rarity.UNGEWOEHNLICH, "Riecht nach Pilzen und Streit."),
    SPLITTER_SPIDER("splitter_spider", "Seidensplitter", 0xA45AC0, "string", Rarity.UNGEWOEHNLICH, "Klebt an allem, nur nicht an Wänden."),
    SPLITTER_CRYPT("splitter_crypt", "Gebeinsplitter", 0xC9C4B0, "bone_meal", Rarity.SELTEN, "Gehörte jemandem mit Rang."),
    SPLITTER_ICE("splitter_ice", "Froststern-Splitter", 0x8FD8FF, "snowball", Rarity.SELTEN, "Schmilzt nicht, auch nicht in der Hand."),
    SPLITTER_INSECT("splitter_insect", "Panzersplitter", 0xC88A3A, "armadillo_scute", Rarity.SELTEN, "Darunter kribbelt es noch."),
    SPLITTER_INFERNO("splitter_inferno", "Glutsplitter", 0xFF6A2A, "blaze_powder", Rarity.SELTEN, "Glimmt, ohne zu verbrennen."),
    SPLITTER_VOID("splitter_void", "Leerensplitter", 0x9B5CFF, "popped_chorus_fruit", Rarity.EPISCH, "Wiegt weniger als nichts."),
    SPLITTER_WERFT("splitter_werft", "Wolkensplitter", 0x8FB6D8, "feather", Rarity.SELTEN, "Wird nie ganz nass und nie ganz trocken."),
    SPLITTER_PILZ("splitter_pilz", "Sporensplitter", 0xC87A5A, "red_mushroom", Rarity.UNGEWOEHNLICH, "Atmet aus, wenn du einatmest."),
    SPLITTER_DORN("splitter_dorn", "Dornsplitter", 0x5FBF5F, "spore_blossom", Rarity.UNGEWOEHNLICH, "Sticht nur, wenn man lügt."),
    SPLITTER_KETTE("splitter_kette", "Kettensplitter", 0x8A8F9A, "iron_nugget", Rarity.SELTEN, "Klirrt, obwohl nichts daran hängt."),
    SPLITTER_DUENE("splitter_duene", "Sturmsplitter", 0xE8893C, "gold_nugget", Rarity.SELTEN, "Rieselt immer nach oben."),
    SPLITTER_SPIEGEL("splitter_spiegel", "Spiegelsplitter", 0xC9D6FF, "quartz", Rarity.SELTEN, "Zeigt dich, wie du gestern warst."),
    SPLITTER_MASKE("splitter_maske", "Maskensplitter", 0xFF4F8B, "firework_star", Rarity.SELTEN, "Lacht leise in der Tasche."),
    SPLITTER_WAL("splitter_wal", "Walsplitter", 0xD85A7A, "nautilus_shell", Rarity.SELTEN, "Schlägt einmal am Tag."),
    SPLITTER_WABE("splitter_wabe", "Wachssplitter", 0xF2B53A, "honeycomb", Rarity.SELTEN, "Riecht nach Sommer, auch mitten im Winter."),
    SCHMIEDESTAUB("schmiedestaub", "Schmiedestaub", 0xD6D6D6, "gunpowder", Rarity.GEWOEHNLICH, "Was von alter Ausrüstung bleibt."),
    TITANENSTAHL("titanenstahl", "Titanenstahl", 0xB866FF, "netherite_ingot", Rarity.EPISCH, "Gegossen, als die Riesen noch atmeten."),
    SEELENKERN("seelenkern", "Seelenkern", 0xFFAA2B, "ender_eye", Rarity.LEGENDAER, "Ein Wille ohne Körper."),
    MYTHISCHE_ESSENZ("mythische_essenz", "Mythische Essenz", 0xFF3B6B, "nether_star", Rarity.MYTHISCH, "Das, woraus Legenden gemacht sind."),
    GOETTERFUNKE("goetterfunke", "Göttlicher Funke", 0xFFF3B0, "glow_ink_sac", Rarity.GOETTLICH, "Einer reicht, um eine Nacht zu erhellen."),
    URKERN("urkern", "Urkern", 0xB04CFF, "heart_of_the_sea", Rarity.URZEITLICH, "War da, bevor es Gates gab."),
    WANDELSTEIN("wandelstein", "Wandelstein", 0x6FE3A0, "emerald", Rarity.EPISCH, "Mischt die Werte eines Teils neu."),
    GLUTSIEGEL("glutsiegel", "Glutsiegel", 0xFF7A3C, "magma_cream", Rarity.LEGENDAER, "Hält die Stufe, wenn das Verstärken misslingt.");

    public static final String KEY = "fs_gmat";

    public final String id, title, text;
    public final int rgb;
    final String model;
    public final Rarity rarity;

    Mat(String id, String title, int rgb, String model, Rarity rarity, String text) {
        this.id = id;
        this.title = title;
        this.rgb = rgb;
        this.model = model;
        this.rarity = rarity;
        this.text = text;
    }

    public boolean shard() { return id.startsWith("splitter_"); }

    public MutableComponent label() { return Component.literal(title).withStyle(st -> st.withColor(rgb)); }

    public ItemStack stack(int n) {
        ItemB b = ItemB.of(Items.TRIAL_KEY, Math.max(1, Math.min(64, n)))
                .lore(Component.empty().append(rarity.stars()).append(rarity.text(" " + rarity.title)))
                .lore("Material für die Schmiede", ChatFormatting.GRAY).blank();
        for (String l : EData.wrap(text, 36)) b.lore(l, ChatFormatting.DARK_GRAY);
        b.lore("Einsetzen mit /schmiede", ChatFormatting.DARK_GRAY);
        b.data(t -> t.putString(KEY, id));
        ItemStack s = b.build();
        s.set(DataComponents.ITEM_NAME, label());
        s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(model));
        s.set(DataComponents.RARITY, rarity.vanilla);
        return s;
    }

    public static Mat byId(String id) {
        for (Mat m : values()) if (m.id.equalsIgnoreCase(id)) return m;
        return null;
    }

    public static Mat of(ItemStack s) {
        if (s == null || s.isEmpty() || !s.is(Items.TRIAL_KEY) || !s.has(DataComponents.CUSTOM_DATA)) return null;
        String id = ItemB.tag(s).getStringOr(KEY, "");
        return id.isEmpty() ? null : byId(id);
    }

    // ---------------------------------------------------------------- Zaehlen und Bezahlen

    /** Vorrat des Spielers; m = null zaehlt alle Reichs-Splitter. */
    public static int count(ServerPlayer p, Mat m) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            Mat x = of(s);
            if (x != null && (m == null ? x.shard() : x == m)) n += s.getCount();
        }
        return n;
    }

    /** Nimmt n Stueck (m = null: beliebige Splitter). Vorher zaehlen. */
    static void take(ServerPlayer p, Mat m, int n) {
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            if (n <= 0) return;
            Mat x = of(s);
            if (x == null || (m == null ? !x.shard() : x != m)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
    }

    public static void give(ServerPlayer p, Mat m, int n) {
        while (n > 0) {
            int k = Math.min(64, n);
            n -= k;
            give(p, m.stack(k));
        }
    }

    /** Inventory.add leert den Stapel, der Rest faellt vor die Fuesse. */
    public static void give(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false, Prediction.SERVER_ONLY);
    }

    static Component amount(Mat m, int have, int need) {
        boolean ok = have >= need;
        return Component.empty().append(Msg.t(ok ? " ✔ " : " ✘ ", ok ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(m == null ? Msg.t("Reichs-Splitter", ChatFormatting.AQUA) : m.label())
                .append(Msg.t(" " + have + "/" + need, ok ? ChatFormatting.GRAY : ChatFormatting.RED));
    }
}
