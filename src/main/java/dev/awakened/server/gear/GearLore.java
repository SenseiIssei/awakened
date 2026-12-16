package dev.awakened.server.gear;

import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.enchants.EData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Aufbau der Beschreibung eines Teils. */
public final class GearLore {
    private GearLore() {}

    static final int WIDTH = 40;

    /** worn: so viele Teile des Sets traegt der Besitzer gerade (0 = nicht getragen). */
    static List<Component> build(GearItem g, int worn) { return build(g, worn, false, List.of()); }

    /**
     * compact: fuer sehr volle Teile (viele Verzauberungen), damit die Beschreibung
     * auf den Bildschirm passt: ohne Zierlinien, Leerzeilen und Spruch, breiter umbrochen.
     * vanilla: Namen der normalen Verzauberungen (die Vanilla-Liste ist ausgeblendet).
     */
    static List<Component> build(GearItem g, int worn, boolean compact, List<Component> vanilla) {
        List<Component> l = new ArrayList<>();
        GearDef d = g.def();
        GearType t = d.type;
        int width = compact ? WIDTH + 20 : WIDTH;

        if (g.rarity().atLeast(Rarity.EPISCH) && !compact) add(l, g.rarity().line());
        if (compact) {
            add(l, Component.empty().append(g.rarity().stars()).append(Component.literal(" ")).append(g.rarity().text(g.rarity().title))
                    .append(Msg.t("   ", ChatFormatting.GRAY)).append(GearScore.line(g)));
        } else {
            add(l, Component.empty().append(g.rarity().stars()).append(Component.literal(" ")).append(g.rarity().text(g.rarity().title)));
            add(l, GearScore.line(g));
        }
        if (d.unique()) add(l, Msg.t("Unikat", ChatFormatting.GOLD, ChatFormatting.BOLD).append(Msg.t(" von ", ChatFormatting.GRAY)).append(Msg.t(d.bossName, ChatFormatting.DARK_RED)));
        MutableComponent kind = Component.empty().append(Msg.t(t.label + " ", ChatFormatting.GRAY)).append(Msg.rank(g.rank()));
        if (d.realm != null) kind.append(Msg.t(" ", ChatFormatting.GRAY)).append(d.realm.text(d.realm.title));
        if (compact && g.plus() > 0) add(l, kind.append(Msg.t("   ", ChatFormatting.GRAY)).append(bar(g.plus())));
        else {
            add(l, kind);
            if (g.plus() > 0) add(l, bar(g.plus()));
        }

        List<Component> base = base(g);
        if (!base.isEmpty()) {
            if (!compact) l.add(Component.empty());
            if (compact) {
                // Grundwerte nebeneinander statt untereinander.
                for (int i = 0; i < base.size(); i += 2) {
                    MutableComponent row = Component.empty().append(base.get(i));
                    if (i + 1 < base.size()) row.append(Msg.t("  ", ChatFormatting.DARK_GRAY)).append(base.get(i + 1));
                    add(l, row);
                }
            } else base.forEach(c -> add(l, c));
        }
        if (!g.affixes().isEmpty()) {
            for (Map.Entry<Affix, Integer> e : g.affixes().entrySet()) {
                double v = e.getKey().value(e.getValue(), g.rank());
                add(l, Component.empty().append(Msg.t(" ◆ ", quality(e.getValue()))).append(Msg.t(e.getKey().text(v), ChatFormatting.AQUA)));
            }
        }
        for (Map.Entry<Affix, Double> e : d.stats.entrySet()) {
            add(l, Component.empty().append(Msg.t(" ◇ ", ChatFormatting.GOLD)).append(Msg.t(e.getKey().text(e.getValue() * g.relic()), ChatFormatting.YELLOW)));
        }
        if (!vanilla.isEmpty()) {
            if (!compact) l.add(Component.empty());
            for (int i = 0; i < vanilla.size(); i += 3) {
                MutableComponent row = Component.empty();
                for (int k = i; k < Math.min(vanilla.size(), i + 3); k++) {
                    if (k > i) row.append(Msg.t(" · ", ChatFormatting.DARK_GRAY));
                    row.append(vanilla.get(k).copy().withStyle(ChatFormatting.BLUE));
                }
                add(l, row);
            }
        }
        if (!d.passive.isEmpty()) {
            if (!compact) l.add(Component.empty());
            if (t.relic()) {
                wrap(l, d.passive, ChatFormatting.GREEN, width);
                add(l, Msg.t("Wirkung: " + Math.round(g.relic() * 100) + " %", ChatFormatting.DARK_GREEN));
            } else {
                add(l, Msg.t("Passiv", ChatFormatting.GREEN));
                wrap(l, d.passive, ChatFormatting.GRAY, width);
            }
        }
        if (d.hasActive()) {
            if (!compact) l.add(Component.empty());
            add(l, Component.empty().append(Msg.t((t.nativeUse ? "Schleichen + Rechtsklick: " : "Rechtsklick: "), ChatFormatting.GOLD))
                    .append(Msg.t(d.activeName, ChatFormatting.YELLOW, ChatFormatting.BOLD))
                    .append(Msg.t(" (" + d.cooldown + " s)", ChatFormatting.DARK_GRAY)));
            wrap(l, d.active, ChatFormatting.GRAY, width);
        }
        if (d.set != null) set(l, d, worn, compact, width);
        if (t.relic()) {
            l.add(Component.empty());
            add(l, Msg.t("Nebenhand oder Inventar (nicht Leiste).", ChatFormatting.DARK_GRAY));
            add(l, Msg.t("Höchstens drei Relikte wirken.", ChatFormatting.DARK_GRAY));
        }
        if (!d.flavor.isEmpty() && !compact) {
            l.add(Component.empty());
            for (String s : EData.wrap(d.flavor, WIDTH)) {
                l.add(Component.literal(s).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        if (g.rarity().atLeast(Rarity.EPISCH) && !compact) add(l, g.rarity().line());
        return l;
    }

    private static void set(List<Component> l, GearDef d, int worn, boolean compact, int width) {
        SetDef s = d.set;
        if (!compact) l.add(Component.empty());
        add(l, Component.empty().append(s.text("Set: " + s.name)).append(Msg.t(" (" + worn + "/4)", worn > 0 ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
        bonus(l, 2, s.two, worn, width);
        bonus(l, 4, s.four, worn, width);
    }

    private static void bonus(List<Component> l, int n, String text, int worn, int width) {
        boolean on = worn >= n;
        boolean first = true;
        for (String s : EData.wrap(text, width - 6)) {
            add(l, Component.empty().append(Msg.t(first ? (on ? " ✔ " : " ✘ ") + n + ": " : "      ", on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
                    .append(Msg.t(s, on ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
            first = false;
        }
    }

    /** Grundwerte, die sonst Vanilla anzeigt (dort ausgeblendet). */
    static List<Component> base(GearItem g) {
        List<Component> l = new ArrayList<>();
        GearType t = g.def().type;
        if (t.armor()) {
            int part = t.ordinal() - GearType.HELM.ordinal();
            l.add(stat(Balance.armor(g, part), "Rüstung"));
            if (Balance.tough(g) > 0) l.add(stat(Balance.tough(g), "Rüstungshärte"));
            if (Balance.health(g, part) >= 0.05) l.add(stat(Balance.health(g, part), "Leben"));
            if (Balance.knock(g) > 0) l.add(Msg.t(" +" + Affix.num(Balance.knock(g) * 100) + " % Standfestigkeit", ChatFormatting.DARK_AQUA));
        } else if (t.bow()) {
            l.add(Msg.t(" +" + Math.round((Balance.arrow(g) - 1) * 100) + " % Geschoss-Schaden", ChatFormatting.DARK_AQUA));
        } else if (t.damage > 0) {
            l.add(Msg.t(" " + Affix.num(Balance.attack(g)) + " Angriffsschaden", ChatFormatting.DARK_AQUA));
            l.add(Msg.t(" " + Affix.num(t.speed) + " Angriffe je Sekunde", ChatFormatting.DARK_AQUA));
        }
        if (g.def().hasActive()) l.add(Msg.t(" " + Affix.num(g.power()) + " Zauberkraft", ChatFormatting.DARK_AQUA));
        return l;
    }

    private static MutableComponent stat(double v, String label) { return Msg.t(" +" + Affix.num(v) + " " + label, ChatFormatting.DARK_AQUA); }

    static MutableComponent bar(int plus) {
        return Component.empty().append(Msg.t("|".repeat(plus), plus >= 7 ? ChatFormatting.GOLD : ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Msg.t("|".repeat(Forge.MAX_PLUS - plus), ChatFormatting.DARK_GRAY, ChatFormatting.BOLD))
                .append(Msg.t(" +" + plus, ChatFormatting.YELLOW));
    }

    private static ChatFormatting quality(int roll) {
        return roll >= 90 ? ChatFormatting.GOLD : roll >= 60 ? ChatFormatting.LIGHT_PURPLE : roll >= 30 ? ChatFormatting.BLUE : ChatFormatting.GRAY;
    }

    private static void wrap(List<Component> l, String text, ChatFormatting c, int width) {
        for (String s : EData.wrap(text, width)) add(l, Msg.t(s, c));
    }

    private static void add(List<Component> l, Component c) { l.add(ItemB.noItalic(c)); }

    /** Lange Texte einmal umbrechen, damit auch gespeicherte Stuecke uebersetzt werden. */
    public static void announce() {
        for (GearDef d : GearDb.ITEMS.values()) for (int w : new int[]{WIDTH, 38, WIDTH + 20}) for (String s : new String[]{d.passive, d.active, d.flavor}) if (s != null && !s.isEmpty()) EData.wrap(s, w);
        for (SetDef d : GearDb.SETS.values()) for (int w : new int[]{WIDTH - 6, 38, WIDTH + 14}) { EData.wrap(d.two, w); EData.wrap(d.four, w); }
        for (Mat m : Mat.values()) EData.wrap(m.text, 36);
    }
}
