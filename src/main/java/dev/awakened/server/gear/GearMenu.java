package dev.awakened.server.gear;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.EData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Sammlung (/ausruestung): alle Sets, Waffen, Relikte und Materialien mit Fundort. */
public final class GearMenu {
    private GearMenu() {}

    private static void go(Gui g, int slot, ItemStack icon, Consumer<ServerPlayer> to) {
        g.set(slot, icon, c -> {
            Msg.privateSound(c.player(), SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.3f);
            Tasks.later(1, () -> { if (!c.player().hasDisconnected()) to.accept(c.player()); });
        });
    }

    private static int found(GearPlayer d, List<GearDef> l) {
        int n = 0;
        for (GearDef x : l) if (d.has(x.id)) n++;
        return n;
    }

    private static ItemStack tile(ItemStack icon, Component name, String a, String b, GearPlayer d, List<GearDef> l) {
        ItemB i = ItemB.of(icon).name(name).lore(a);
        if (b != null) i.lore(b, ChatFormatting.DARK_GRAY);
        if (l != null) {
            int n = found(d, l);
            i.blank().lore("Gefunden: " + n + " von " + l.size(), n == l.size() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        }
        return i.lore("Klick zum Öffnen", ChatFormatting.YELLOW).build();
    }

    public static void open(ServerPlayer p) {
        GearPlayer d = GearPlayer.get(p);
        Gui g = new Gui(6, Msg.t("Ausrüstung", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        List<GearDef> all = GearDb.list(x -> true);
        g.set(4, ItemB.of(Items.ARMOR_STAND).name("Deine Sammlung", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Gefunden: " + found(d, all) + " von " + all.size()).blank()
                .lore("Besondere Teile liegen in Gates,", ChatFormatting.GRAY)
                .lore("vor allem bei den Bossen.", ChatFormatting.GRAY)
                .lore("Legendär ab C, Mythisch ab A, Urzeitlich ab SS.", ChatFormatting.DARK_GRAY).build());
        for (Realm r : Realm.values()) {
            go(g, 9 + r.ordinal(), tile(r.shard.stack(1), r.text(r.title), "Sets, Waffen und Relikte", "aus diesem Reich", d, GearDb.list(x -> x.realm == r)), q -> realm(q, r));
        }
        go(g, 34, tile(new ItemStack(Items.LEATHER_BOOTS), Msg.t("Ohne Reich", ChatFormatting.WHITE), "In allen Gates zu finden", null, d, GearDb.list(x -> x.realm == null && !x.unique())), q -> list(q, "Ohne Reich", GearDb.list(x -> x.realm == null && !x.unique()), 0));
        go(g, 38, tile(new ItemStack(Items.NETHERITE_CHESTPLATE), Msg.t("Alle Sets", ChatFormatting.GOLD), GearDb.visibleSets().size() + " Rüstungssets", null, d, GearDb.list(x -> x.set != null)), q -> sets(q, 0));
        go(g, 39, tile(new ItemStack(Items.DIAMOND_SWORD), Msg.t("Alle Waffen", ChatFormatting.AQUA), "Waffen, Schilde, Werkzeug", null, d, GearDb.list(x -> x.type.weapon())), q -> list(q, "Waffen", GearDb.list(x -> x.type.weapon()), 0));
        go(g, 40, tile(new ItemStack(Items.ENDER_EYE), Msg.t("Alle Relikte", ChatFormatting.GREEN), "Talismane, drei wirken zugleich", null, d, GearDb.list(x -> x.type.relic())), q -> list(q, "Relikte", GearDb.list(x -> x.type.relic()), 0));
        go(g, 41, tile(new ItemStack(Items.NETHER_STAR), Msg.t("Unikate", ChatFormatting.LIGHT_PURPLE), "Einzelstücke bestimmter Bosse", null, d, GearDb.list(GearDef::unique)), q -> list(q, "Unikate", GearDb.list(GearDef::unique), 0));
        go(g, 42, tile(new ItemStack(Items.NETHERITE_INGOT), Msg.t("Material", ChatFormatting.YELLOW), "Alles für die Schmiede", null, d, null), GearMenu::materials);
        go(g, 47, tile(new ItemStack(Items.ANVIL), Msg.t("Schmiede", ChatFormatting.RED), "Verstärken, aufwerten, umschmieden", null, d, null), Forge::open);
        go(g, 48, worn(p), GearMenu::open);
        go(g, 50, filter(d), q -> { next(GearPlayer.get(q)); open(q); });
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }

    // ---------------------------------------------------------------- Beute-Filter

    private static ItemStack filter(GearPlayer d) {
        Rarity r = d.autoSalvage();
        ItemB b = ItemB.of(Items.HOPPER).name("Automatisch zerlegen", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Frische Beute wird beim Aufheben").lore("gleich zu Material, wenn sie höchstens").lore("diese Seltenheit hat. Unikate nie.").blank();
        b.lore(Component.empty().append(Msg.t(r == null ? "▶ " : "  ", ChatFormatting.YELLOW)).append(Msg.t("Aus", r == null ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
        for (Rarity q : Rarity.values()) {
            if (q.atLeast(Rarity.LEGENDAER)) break;
            b.lore(Component.empty().append(Msg.t(r == q ? "▶ " : "  ", ChatFormatting.YELLOW)).append(r == q ? q.text("bis " + q.title) : Msg.t("bis " + q.title, ChatFormatting.DARK_GRAY)));
        }
        if (r != null) b.glow();
        return b.blank().lore("Klick zum Umschalten", ChatFormatting.YELLOW).build();
    }

    private static void next(GearPlayer d) {
        Rarity r = d.autoSalvage();
        if (r == null) d.autoSalvage(Rarity.GEWOEHNLICH);
        else d.autoSalvage(r.atLeast(Rarity.EPISCH) ? null : r.next());
    }

    /** Was gerade wirkt. */
    private static ItemStack worn(ServerPlayer p) {
        Loadout lo = Loadout.of(p);
        ItemB b = ItemB.of(Items.SPYGLASS).name("Wirkt gerade", ChatFormatting.AQUA, ChatFormatting.BOLD);
        boolean any = false;
        for (SetDef s : GearDb.SETS.values()) {
            int n = lo.set(s.id);
            if (n == 0) continue;
            any = true;
            b.lore(Component.empty().append(s.text(s.name)).append(Msg.t(" " + n + "/4", n >= 2 ? ChatFormatting.GREEN : ChatFormatting.GRAY)));
        }
        for (GearItem r : lo.relics()) {
            any = true;
            b.lore(Component.empty().append(Msg.t("Relikt: ", ChatFormatting.GRAY)).append(r.rarity().text(r.def().name)));
        }
        for (Affix a : Affix.values()) {
            if (a.attr || lo.stat(a) <= 0.0005) continue;
            any = true;
            b.lore(Component.empty().append(Msg.t(a.text(lo.stat(a)), ChatFormatting.DARK_AQUA))
                    .append(Msg.t(lo.stat(a) >= a.cap - 1e-6 ? " (Höchstwert)" : "", ChatFormatting.GOLD)));
        }
        if (!any) b.lore("Du trägst keine besondere Ausrüstung.");
        return b.build();
    }

    private static void back(Gui g, int slot) {
        go(g, slot, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.YELLOW).build(), GearMenu::open);
    }

    private static void realm(ServerPlayer p, Realm r) {
        Gui g = new Gui(6, r.text(r.title));
        GearPlayer d = GearPlayer.get(p);
        int row = 0;
        for (SetDef s : GearDb.SETS.values()) {
            if (s.realm != r) continue;
            for (int i = 0; i < 4; i++) g.set(row * 9 + 1 + i, icon(d, s.pieces.get(i)));
            go(g, row * 9 + 6, setInfo(d, s), q -> setPage(q, s));
            row++;
        }
        int slot = 27;
        for (GearDef x : GearDb.list(x -> x.realm == r && !x.unique() && x.type.weapon())) g.set(slot++, icon(d, x));
        slot = 36;
        for (GearDef x : GearDb.list(x -> x.realm == r && !x.unique() && x.type.relic())) g.set(slot++, icon(d, x));
        slot = 45;
        for (GearDef x : GearDb.list(x -> x.realm == r && x.unique())) g.set(slot++, icon(d, x));
        g.set(8, r.shard.stack(1));
        back(g, 53);
        g.fillDefault();
        g.open(p);
    }

    private static ItemStack setInfo(GearPlayer d, SetDef s) {
        ItemB b = ItemB.of(Items.KNOWLEDGE_BOOK).name(s.text("Set: " + s.name)).lore("Gefunden: " + found(d, s.pieces) + " von 4").blank();
        b.lore("Zwei Teile:", ChatFormatting.GREEN);
        for (String t : EData.wrap(s.two, 38)) b.lore(t);
        b.lore("Vier Teile:", ChatFormatting.GREEN);
        for (String t : EData.wrap(s.four, 38)) b.lore(t);
        return b.blank().lore("Fundort: " + s.source(), ChatFormatting.DARK_GRAY).build();
    }

    private static void sets(ServerPlayer p, int page) {
        Gui g = new Gui(6, Msg.t("Alle Sets", ChatFormatting.GOLD, ChatFormatting.BOLD));
        GearPlayer d = GearPlayer.get(p);
        List<SetDef> l = GearDb.visibleSets();
        for (int i = 0; i < 10 && page * 10 + i < l.size(); i++) {
            SetDef s = l.get(page * 10 + i);
            int at = i / 2 * 9 + (i % 2 == 0 ? 2 : 6);
            go(g, at, setInfo(d, s), q -> setPage(q, s));
            g.set(at + 1, icon(d, s.pieces.get(1)));
        }
        if (page > 0) go(g, 45, ItemB.of(Items.ARROW).name("Vorige Seite", ChatFormatting.YELLOW).build(), q -> sets(q, page - 1));
        if (page * 10 + 10 < l.size()) go(g, 53, ItemB.of(Items.ARROW).name("Nächste Seite", ChatFormatting.YELLOW).build(), q -> sets(q, page + 1));
        back(g, 49);
        g.fillDefault();
        g.open(p);
    }

    private static void setPage(ServerPlayer p, SetDef s) {
        Gui g = new Gui(3, s.text("Set: " + s.name));
        GearPlayer d = GearPlayer.get(p);
        for (int i = 0; i < 4; i++) g.set(10 + i, icon(d, s.pieces.get(i)));
        g.set(15, setInfo(d, s));
        go(g, 22, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.YELLOW).build(), q -> { if (s.realm == null) sets(q, 0); else realm(q, s.realm); });
        g.fillDefault();
        g.open(p);
    }

    private static void list(ServerPlayer p, String title, List<GearDef> all, int page) {
        List<GearDef> l = new ArrayList<>(all);
        l.sort(Comparator.comparingInt((GearDef x) -> x.realm == null ? 99 : x.realm.ordinal()).thenComparing(x -> x.type).thenComparing(x -> x.name));
        Gui g = new Gui(6, Msg.t(title, ChatFormatting.AQUA, ChatFormatting.BOLD));
        GearPlayer d = GearPlayer.get(p);
        int from = page * 45;
        for (int i = 0; i < 45 && from + i < l.size(); i++) g.set(i, icon(d, l.get(from + i)));
        if (page > 0) go(g, 45, ItemB.of(Items.ARROW).name("Vorige Seite", ChatFormatting.YELLOW).build(), q -> list(q, title, all, page - 1));
        if (from + 45 < l.size()) go(g, 53, ItemB.of(Items.ARROW).name("Nächste Seite", ChatFormatting.YELLOW).build(), q -> list(q, title, all, page + 1));
        back(g, 49);
        g.fillDefault();
        g.open(p);
    }

    private static void materials(ServerPlayer p) {
        Gui g = new Gui(4, Msg.t("Material", ChatFormatting.YELLOW, ChatFormatting.BOLD));
        int at = 0;
        for (Mat m : Mat.values()) {
            ItemStack s = m.stack(1);
            g.set(at++, ItemB.of(s).lore(s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines())
                    .blank().lore("Vorrat: " + Mat.count(p, m)).lore("Fundort: " + where(m), ChatFormatting.DARK_GRAY).build());
        }
        back(g, 31);
        g.fillDefault();
        g.open(p);
    }

    private static String where(Mat m) {
        for (Realm r : Realm.values()) if (r.shard == m) return r.title + ", Zerlegen";
        return switch (m) {
            case SCHMIEDESTAUB -> "Alle Gates, Zerlegen";
            case TITANENSTAHL -> "Bosse ab Rang D, Zerlegen";
            case SEELENKERN -> "Bosse ab Rang B, Zerlegen";
            case MYTHISCHE_ESSENZ -> "Bosse ab Rang A, sehr selten";
            case GOETTERFUNKE -> "Bosse ab Rang S, fast nie";
            case URKERN -> "Bosse ab Rang SS, fast nie";
            case WANDELSTEIN -> "Bosse ab Rang D";
            default -> "Bosse ab Rang B";
        };
    }

    /** Gefunden: Vorschau mit Farbe; sonst graue Silhouette mit Name und Fundort. */
    private static ItemStack icon(GearPlayer d, GearDef x) {
        Rarity best = d.best(x.id);
        if (best == null) {
            ItemB b = ItemB.of(Items.DYE.pick(DyeColor.GRAY)).name(Msg.t(x.name, ChatFormatting.DARK_GRAY))
                    .lore(x.type.label + (x.unique() ? ", Unikat, " : ", mindestens ") + x.min.title, ChatFormatting.DARK_GRAY)
                    .lore("Noch nicht gefunden", ChatFormatting.RED);
            hint(b, x);
            return b.lore("Fundort: " + x.source(), ChatFormatting.DARK_GRAY).build();
        }
        Rarity q = best;
        ItemStack s = GearData.create(x, Rank.SSS, q, RandomSource.create(x.id.hashCode()), false);
        ItemB b = ItemB.of(s.getItem()).name(q.text(x.name))
                .lore(Component.empty().append(q.stars()).append(q.text(" " + q.title)).append(Msg.t(" (bester Fund)", ChatFormatting.DARK_GRAY)))
                .lore(x.type.label, ChatFormatting.GRAY);
        hint(b, x);
        ItemStack out = b.lore("Fundort: " + x.source(), ChatFormatting.DARK_GRAY).build();
        out.set(DataComponents.TOOLTIP_DISPLAY, s.get(DataComponents.TOOLTIP_DISPLAY));
        if (s.has(DataComponents.DYED_COLOR)) out.set(DataComponents.DYED_COLOR, s.get(DataComponents.DYED_COLOR));
        if (s.has(DataComponents.TRIM)) out.set(DataComponents.TRIM, s.get(DataComponents.TRIM));
        if (x.model != null) out.set(DataComponents.ITEM_MODEL, s.get(DataComponents.ITEM_MODEL));
        return out;
    }

    private static void hint(ItemB b, GearDef x) {
        if (x.set != null) b.lore("Set: " + x.set.name, ChatFormatting.DARK_AQUA);
        if (!x.passive.isEmpty()) for (String s : EData.wrap(x.passive, 38)) b.lore(s);
        if (x.hasActive()) {
            b.lore(Component.empty().append(Msg.t(x.activeName, ChatFormatting.GOLD)).append(Msg.t(" (" + x.cooldown + " s)", ChatFormatting.DARK_GRAY)));
            for (String s : EData.wrap(x.active, 38)) b.lore(s);
        }
        b.blank();
    }
}
