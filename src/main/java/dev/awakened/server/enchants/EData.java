package dev.awakened.server.enchants;

import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Daten der Verzauberungen auf Items (custom_data) und der Aufbau von
 * Buechern, Schriftrollen und Lore.
 *
 * Schluessel auf Items: fs_ench (Id -> Level), fs_ws (White Scroll),
 * fs_tm (Transmog), fs_lore (Anzahl eigener Lore-Zeilen oben).
 * Buecher: fs_book {id, lvl, s, d}. Spezialitems: fs_item, fs_dust.
 */
public final class EData {
    private EData() {}

    public static final String ENCH = "fs_ench";
    public static final String WS = "fs_ws";
    public static final String TM = "fs_tm";
    public static final String LORE_N = "fs_lore";
    public static final String BOOK = "fs_book";
    public static final String ITEM = "fs_item";
    public static final String DUST = "fs_dust";

    public static final String WHITE = "white_scroll";
    public static final String BLACK = "black_scroll";
    public static final String MYSTERY_DUST = "mystery_dust";
    public static final String TRANSMOG = "transmog";
    /** Lore-Orb: hebt die Grenze der Verzauberungen eines Items (fs_orb = neue Grenze). */
    public static final String ORB = "lore_orb";
    public static final String ORB_N = "fs_orb";
    /** Grenze dieses Items, wenn ein Orb sie angehoben hat. */
    public static final String SLOTS = "fs_slots";
    public static final int ORB_MIN = 10, ORB_MAX = 12;

    /** Wie viele eigene Verzauberungen dieses Item tragen darf. */
    public static int slots(ItemStack s) {
        return Math.max(EnchantConfig.I.maxEnchantsPerItem, ItemB.tag(s).getIntOr(SLOTS, 0));
    }

    /** Lore-Orb fuer n Plaetze (10, 11, 12). */
    public static ItemStack orb(int n) {
        int k = Math.max(ORB_MIN, Math.min(ORB_MAX, n));
        ChatFormatting c = k == 10 ? ChatFormatting.AQUA : k == 11 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD;
        return ItemB.of(Items.ENDER_EYE)
                .name(Msg.t("Lore-Orb (" + k + ")", c, ChatFormatting.BOLD))
                .lore("Hebt die Grenze eines Items auf", ChatFormatting.GRAY)
                .lore(Component.empty().append(Msg.t(k + " Verzauberungen", c)).append(Msg.t(" (sonst " + EnchantConfig.I.maxEnchantsPerItem + ").", ChatFormatting.GRAY)))
                .lore("Orbs bauen aufeinander auf: erst 10, dann 11, dann 12.", ChatFormatting.DARK_GRAY)
                .blank().lore("Ziehe den Orb auf ein Item.", ChatFormatting.DARK_GRAY)
                .glow().data(t -> { t.putString(ITEM, ORB); t.putInt(ORB_N, k); }).build();
    }

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public record Book(Ench e, int lvl, int success, int destroy) {}

    // ---------------------------------------------------------------- Lesen

    /** Eigene Verzauberungen eines Items (leer, wenn keine). */
    public static EnumMap<Ench, Integer> read(ItemStack s) {
        EnumMap<Ench, Integer> m = new EnumMap<>(Ench.class);
        if (s == null || s.isEmpty()) return m;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        if (d == null) return m;
        CompoundTag t = d.copyTag().getCompoundOrEmpty(ENCH);
        for (String k : t.keySet()) {
            Ench e = Ench.byId(k);
            int l = t.getIntOr(k, 0);
            if (e != null && l > 0) m.put(e, l);
        }
        return m;
    }

    public static int lvl(ItemStack s, Ench e) {
        Integer l = read(s).get(e);
        return l == null || !e.enabled() ? 0 : l;
    }

    /** Hoechste Stufe je Verzauberung ueber alle getragenen Ruestungsteile. */
    public static EnumMap<Ench, Integer> armor(LivingEntity le) {
        EnumMap<Ench, Integer> m = new EnumMap<>(Ench.class);
        for (EquipmentSlot slot : ARMOR) {
            ItemStack s = le.getItemBySlot(slot);
            for (Map.Entry<Ench, Integer> en : read(s).entrySet()) {
                // Nur zaehlen, wenn das Teil im passenden Platz steckt (Helm-Verzauberung nur auf dem Kopf).
                if (!en.getKey().kind.matches(s) || !en.getKey().enabled()) continue;
                m.merge(en.getKey(), en.getValue(), Math::max);
            }
        }
        return m;
    }

    /** Eigene Verzauberungen der Hauptwaffe, nur wenn das Item zur Verzauberung passt. */
    public static EnumMap<Ench, Integer> held(ItemStack s) {
        EnumMap<Ench, Integer> m = read(s);
        m.entrySet().removeIf(en -> !en.getKey().kind.matches(s) || !en.getKey().enabled());
        return m;
    }

    public static boolean hasWhiteScroll(ItemStack s) {
        return ItemB.tag(s).getBooleanOr(WS, false);
    }

    public static Book book(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        CompoundTag t = ItemB.tag(s);
        if (!t.contains(BOOK)) return null;
        CompoundTag b = t.getCompoundOrEmpty(BOOK);
        Ench e = Ench.byId(b.getStringOr("id", ""));
        if (e == null) return null;
        return new Book(e, Math.max(1, Math.min(e.max, b.getIntOr("lvl", 1))), clamp(b.getIntOr("s", 0)), clamp(b.getIntOr("d", 0)));
    }

    public static String special(ItemStack s) {
        if (s == null || s.isEmpty()) return "";
        return ItemB.tag(s).getStringOr(ITEM, "");
    }

    // ---------------------------------------------------------------- Schreiben

    /** Verzauberungen ins Item schreiben und Lore, Glint und Namen neu aufbauen. */
    public static void write(ItemStack s, Map<Ench, Integer> m) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
            CompoundTag c = new CompoundTag();
            for (Map.Entry<Ench, Integer> en : m.entrySet()) c.putInt(en.getKey().id, en.getValue());
            if (c.isEmpty()) t.remove(ENCH); else t.put(ENCH, c);
        });
        refresh(s);
    }

    public static void setFlag(ItemStack s, String key, boolean on) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
            if (on) t.putBoolean(key, true); else t.remove(key);
        });
        refresh(s);
    }

    /** Lore oben (eigene Zeilen), Glint und bei Transmog den Namen mit Anzahl neu setzen. */
    public static void refresh(ItemStack s) {
        CompoundTag t = ItemB.tag(s);
        EnumMap<Ench, Integer> m = read(s);
        boolean ws = t.getBooleanOr(WS, false);
        boolean tm = t.getBooleanOr(TM, false);

        List<Component> old = s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
        int n = Math.max(0, Math.min(old.size(), t.getIntOr(LORE_N, 0)));
        List<Component> rest = new ArrayList<>(old.subList(n, old.size()));

        List<Map.Entry<Ench, Integer>> sorted = new ArrayList<>(m.entrySet());
        sorted.sort(Comparator.<Map.Entry<Ench, Integer>>comparingInt(en -> -en.getKey().tier.ordinal())
                .thenComparing(en -> en.getKey().title));
        List<Component> ours = new ArrayList<>();
        // Viele Verzauberungen: zwei je Zeile, damit die Beschreibung auf den Bildschirm passt.
        boolean pairs = sorted.size() > 5;
        for (int i = 0; i < sorted.size(); i++) {
            Map.Entry<Ench, Integer> en = sorted.get(i);
            MutableComponent row = Component.empty().append(en.getKey().tier.text(en.getKey().title + " " + Msg.roman(en.getValue())));
            if (pairs && i + 1 < sorted.size()) {
                Map.Entry<Ench, Integer> nx = sorted.get(++i);
                row.append(Msg.t("  ·  ", ChatFormatting.DARK_GRAY)).append(nx.getKey().tier.text(nx.getKey().title + " " + Msg.roman(nx.getValue())));
            }
            ours.add(ItemB.noItalic(row));
        }
        int extra = t.getIntOr(SLOTS, 0);
        boolean orb = extra > EnchantConfig.I.maxEnchantsPerItem;
        // Geschuetzt und Lore-Plaetze teilen sich eine Zeile.
        if (ws && orb) ours.add(ItemB.noItalic(Msg.t("GESCHÜTZT", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .append(Msg.t("   Lore-Plätze: " + m.size() + " / " + extra, ChatFormatting.LIGHT_PURPLE).withStyle(s2 -> s2.withBold(false)))));
        else {
            if (ws) ours.add(ItemB.noItalic(Msg.t("GESCHÜTZT", ChatFormatting.WHITE, ChatFormatting.BOLD)));
            if (orb) ours.add(ItemB.noItalic(Msg.t("Lore-Plätze: " + m.size() + " / " + extra, ChatFormatting.LIGHT_PURPLE)));
        }

        List<Component> all = new ArrayList<>(ours);
        all.addAll(rest);
        if (all.isEmpty()) s.remove(DataComponents.LORE); else s.set(DataComponents.LORE, new ItemLore(all));
        int count = ours.size();
        CustomData.update(DataComponents.CUSTOM_DATA, s, c -> {
            if (count == 0) c.remove(LORE_N); else c.putInt(LORE_N, count);
        });

        if (!m.isEmpty()) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        else if (Boolean.TRUE.equals(s.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE))) s.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);

        if (tm) {
            Component cur = s.get(DataComponents.CUSTOM_NAME);
            Component base;
            if (cur == null) base = s.getItemName();
            else {
                List<Component> sib = cur.getSiblings();
                if (sib.size() >= 2 && sib.get(sib.size() - 1).getString().matches(" \\[\\d+\\]")) base = sib.get(sib.size() - 2);
                else base = cur;
            }
            MutableComponent name = Component.empty().withStyle(Style.EMPTY.withItalic(false))
                    .append(base).append(Msg.t(" [" + m.size() + "]", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            s.set(DataComponents.CUSTOM_NAME, name);
        }
    }

    // ---------------------------------------------------------------- Buecher

    public static ItemStack book(Ench e, int lvl, int success, int destroy) {
        int l = Math.max(1, Math.min(e.max, lvl));
        int sc = clamp(success), dc = clamp(destroy);
        ItemB b = ItemB.of(Items.ENCHANTED_BOOK)
                .name(e.tier.text(e.title + " " + Msg.roman(l)))
                .lore(e.tier.text(e.tier.label));
        for (String line : wrap(e.desc, 34)) b.lore(line, ChatFormatting.GRAY);
        b.blank()
                .lore(Component.empty().append(Msg.t("Erfolgschance: ", ChatFormatting.GRAY)).append(Msg.t(sc + " %", ChatFormatting.GREEN)))
                .lore(Component.empty().append(Msg.t("Zerstörungschance: ", ChatFormatting.GRAY)).append(Msg.t(dc + " %", ChatFormatting.RED)))
                .blank()
                .lore(Component.empty().append(Msg.t("Für: ", ChatFormatting.GRAY)).append(Msg.t(e.kind.label, ChatFormatting.WHITE)))
                .lore(Component.empty().append(Msg.t("Höchste Stufe: ", ChatFormatting.GRAY)).append(Msg.t(Msg.roman(e.max), ChatFormatting.WHITE)))
                .blank()
                .lore("Ziehe das Buch auf ein Item.", ChatFormatting.DARK_GRAY)
                .glow()
                .data(t -> {
                    CompoundTag c = new CompoundTag();
                    c.putString("id", e.id);
                    c.putInt("lvl", l);
                    c.putInt("s", sc);
                    c.putInt("d", dc);
                    t.put(BOOK, c);
                });
        return b.build();
    }

    public static ItemStack book(Book b) { return book(b.e(), b.lvl(), b.success(), b.destroy()); }

    /** Zufaelliges Buch einer Stufe mit zufaelligem Level und Chancen. */
    public static ItemStack randomBook(Tier tier, RandomSource r) {
        List<Ench> l = Ench.of(tier);
        if (l.isEmpty()) return ItemStack.EMPTY;
        Ench e = l.get(r.nextInt(l.size()));
        EnchantConfig c = EnchantConfig.I;
        return book(e, 1 + r.nextInt(e.max), range(r, c.successMin, c.successMax), range(r, c.destroyMin, c.destroyMax));
    }

    // ---------------------------------------------------------------- Spezialitems

    public static ItemStack special(String id, RandomSource r) {
        if (id == null) return ItemStack.EMPTY;
        return switch (id) {
            case WHITE -> ItemB.of(Items.PAPER)
                    .name("White Scroll", ChatFormatting.WHITE, ChatFormatting.BOLD)
                    .lore("Schützt ein Item einmal davor,", ChatFormatting.GRAY)
                    .lore("durch ein Buch zerstört zu werden.", ChatFormatting.GRAY)
                    .blank().lore("Ziehe die Rolle auf ein Item.", ChatFormatting.DARK_GRAY)
                    .glow().data(t -> t.putString(ITEM, WHITE)).build();
            case BLACK -> ItemB.of(Items.INK_SAC)
                    .name("Black Scroll", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                    .lore("Zieht eine zufällige Verzauberung", ChatFormatting.GRAY)
                    .lore("als Buch aus einem Item heraus.", ChatFormatting.GRAY)
                    .lore(Component.empty().append(Msg.t("Erfolgschance des Buchs: ", ChatFormatting.GRAY))
                            .append(Msg.t(EnchantConfig.I.blackScrollMin + " bis " + EnchantConfig.I.blackScrollMax + " %", ChatFormatting.GREEN)))
                    .blank().lore("Ziehe die Rolle auf ein Item.", ChatFormatting.DARK_GRAY)
                    .glow().data(t -> t.putString(ITEM, BLACK)).build();
            case "orb10", "orb_10" -> orb(10);
            case "orb11", "orb_11" -> orb(11);
            case "orb12", "orb_12" -> orb(12);
            case MYSTERY_DUST, "dust" -> dust(range(r, EnchantConfig.I.dustMin, EnchantConfig.I.dustMax));
            case TRANSMOG -> ItemB.of(Items.PAPER)
                    .name("Transmog-Rolle", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                    .lore("Sortiert die Verzauberungen nach Stufe", ChatFormatting.GRAY)
                    .lore("und zeigt ihre Anzahl im Namen.", ChatFormatting.GRAY)
                    .blank().lore("Ziehe die Rolle auf ein Item.", ChatFormatting.DARK_GRAY)
                    .glow().data(t -> t.putString(ITEM, TRANSMOG)).build();
            default -> {
                // "book_simple" .. "book_heroic" als zufaelliges Buch
                if (id.startsWith("book_")) {
                    Tier t = Tier.parse(id.substring(5));
                    yield t == null ? ItemStack.EMPTY : randomBook(t, r);
                }
                yield ItemStack.EMPTY;
            }
        };
    }

    public static ItemStack dust(int pct) {
        int p = Math.max(1, Math.min(100, pct));
        return ItemB.of(Items.GLOWSTONE_DUST)
                .name("Mystery Dust", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore(Component.empty().append(Msg.t("Erfolgschance +", ChatFormatting.GRAY)).append(Msg.t(p + " %", ChatFormatting.GREEN)))
                .blank().lore("Ziehe den Staub auf ein Buch.", ChatFormatting.DARK_GRAY)
                .glow().data(t -> { t.putString(ITEM, MYSTERY_DUST); t.putInt(DUST, p); }).build();
    }

    // ---------------------------------------------------------------- Helfer

    public static int clamp(int v) { return Math.max(0, Math.min(100, v)); }

    public static int range(RandomSource r, int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return lo + r.nextInt(hi - lo + 1);
    }

    /** Einfacher Zeilenumbruch an Leerzeichen. */
    public static List<String> wrap(String s, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String w : s.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + w.length() > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(w);
        }
        if (line.length() > 0) out.add(line.toString());
        dev.awakened.server.i18n.Translator.wrapped(s, out, width);
        return out;
    }
}
