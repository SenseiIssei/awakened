package dev.awakened.server.system.skills;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.system.Shadows;
import dev.awakened.server.system.Skills;
import dev.awakened.server.system.StatusMenu;
import dev.awakened.server.system.SystemConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menue /faehigkeiten: Uebersicht mit Plaetzen und Pfaden, je Pfad zwei
 * Seiten (Faehigkeiten, Meisterschaft) und eine Seite zum Belegen.
 */
public final class SkillMenu {
    private SkillMenu() {}

    private static final Map<UUID, Long> RESET_CONFIRM = new HashMap<>();

    private static MutableComponent title(String s) {
        return Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_AQUA)).append(Msg.t(s, ChatFormatting.AQUA, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_AQUA));
    }

    private static ItemStack pane(DyeColor c) { return ItemB.of(Items.STAINED_GLASS_PANE.pick(c)).name(Component.literal(" ")).build(); }

    private static DyeColor dye(SkillPath p) {
        return switch (p) {
            case KLINGE -> DyeColor.WHITE;
            case SCHATTEN -> DyeColor.PURPLE;
            case STURM -> DyeColor.YELLOW;
            case FROST -> DyeColor.LIGHT_BLUE;
            case BLUT -> DyeColor.RED;
            case WAECHTER -> DyeColor.ORANGE;
        };
    }

    private static void frame(Gui g, DyeColor edge) {
        int rows = g.size() / 9;
        for (int i = 0; i < g.size(); i++) {
            int r = i / 9;
            g.set(i, pane(r == 0 || r == rows - 1 ? edge : DyeColor.BLACK));
        }
    }

    private static void click(ServerPlayer p) { Msg.privateSound(p, SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f); }
    private static void deny(ServerPlayer p) { Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.2f); }

    /** Seite wechseln: erst im naechsten Tick oeffnen. */
    private static void go(ServerPlayer p, Runnable r) {
        click(p);
        Tasks.later(1, () -> { if (!p.hasDisconnected()) r.run(); });
    }

    /** Anzeigename, auch fuer die alten Grundfaehigkeiten. */
    public static String name(String id) {
        SkillDef s = SkillBook.get(id);
        if (s != null) return s.name;
        Skills.Skill b = id == null ? null : Skills.ALL.get(id);
        return b != null ? b.name() : "Leer";
    }

    // ---------------------------------------------------------------- Uebersicht

    public static void open(ServerPlayer p) {
        if (!Store.get(p).awakened) { StatusMenu.open(p); return; }
        Gui g = new Gui(6, title("FÄHIGKEITEN"));
        main(g, p);
        g.open(p);
    }

    private static final int[] PATHS = {10, 11, 12, 14, 15, 16};
    private static final int[] SLOTS = {29, 30, 31, 32, 33};
    private static final int[] BASICS = {37, 38, 39, 41, 42, 43};

    private static void main(Gui g, ServerPlayer p) {
        frame(g, DyeColor.LIGHT_BLUE);
        SkillData d = SkillData.get(p);
        int free = d.free(p);
        g.set(4, ItemB.of(Items.NETHER_STAR).count(Math.max(1, free))
                .name(Msg.t("Fähigkeitspunkte: " + free, free > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD))
                .lore("Gesamt: " + d.total(p) + ", verteilt: " + d.spent())
                .lore("1 Punkt je " + SkillCfg.I.levelsPerPoint + " Level")
                .lore("1 Punkt je erstem Boss eines Reichs (" + d.realms.size() + ")")
                .blank().lore("Wähle unten einen Pfad.", ChatFormatting.DARK_GRAY).build());
        SkillPath[] all = SkillPath.values();
        for (int i = 0; i < all.length; i++) {
            SkillPath path = all[i];
            int in = d.inPath(path);
            int learned = 0;
            for (SkillDef s : SkillBook.of(path)) if (d.stage(s.id) > 0) learned++;
            ItemB b = ItemB.of(path.icon).name("Pfad: " + path.title, path.color, ChatFormatting.BOLD)
                    .lore("Gelernt: " + learned + " / " + SkillBook.of(path).size())
                    .lore("Punkte im Pfad: " + in)
                    .lore("Skaliert mit " + path.stat)
                    .blank().lore(d.master(path) ? Msg.t("Meisterbonus aktiv: " + path.master, ChatFormatting.GOLD)
                            : Msg.t("Meisterbonus ab " + SkillCfg.I.masterPoints + " Punkten", ChatFormatting.DARK_GRAY))
                    .lore("Klick: öffnen", ChatFormatting.YELLOW);
            if (d.master(path)) b.glow();
            g.set(PATHS[i], b.build(), c -> go(c.player(), () -> path(c.player(), path, 0)));
        }
        for (int i = 1; i <= 5; i++) {
            int slot = i;
            SkillKey k = SkillKey.slot(slot);
            boolean open = SkillData.slotOpen(p, slot);
            String id = SkillData.slot(p, slot);
            SkillDef s = SkillBook.get(id);
            Item icon = !open ? Items.BARRIER : s != null ? s.icon : Skills.ALL.containsKey(id) ? Skills.ALL.get(id).icon() : Items.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY);
            ItemB b = ItemB.of(icon).name(Msg.t("Platz " + slot + ": " + (open ? name(id) : "gesperrt"), open ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD))
                    .lore(k.text, ChatFormatting.WHITE);
            switch (k) {
                case Q -> b.lore("Belegt fällt beim Schleichen kein Item.", ChatFormatting.DARK_GRAY);
                case R -> b.lore("Schwert, Axt, Streitkolben. Schild, Bogen,").lore("Essen und Blöcke haben Vorrang.", ChatFormatting.DARK_GRAY);
                case S -> b.lore("In der Luft noch einmal springen." + (SkillCfg.I.dungeonDoubleJump ? "" : " Nicht in Dungeons."), ChatFormatting.DARK_GRAY);
                case L -> b.lore("Ladung: " + (int) d.charge + " %", d.charge >= 100 ? ChatFormatting.GOLD : ChatFormatting.YELLOW).lore("Lädt sich durch Kämpfen auf.", ChatFormatting.DARK_GRAY);
                default -> {}
            }
            if (!open) b.lore("Ab Level " + SkillData.slotLevel(slot), ChatFormatting.RED);
            else if (!id.isEmpty()) b.blank().lore("Rechtsklick: Platz leeren", ChatFormatting.YELLOW);
            else b.blank().lore("Frei. Belegen: im Pfad Rechtsklick", ChatFormatting.DARK_GRAY);
            g.set(SLOTS[i - 1], b.build(), c -> {
                if (!c.right() || SkillData.slot(c.player(), slot).isEmpty()) { deny(c.player()); return; }
                SkillData.setSlot(c.player(), slot, "");
                click(c.player());
                main(g, c.player());
            });
        }
        int i = 0;
        for (Skills.Skill sk : Skills.ALL.values()) {
            if (i >= BASICS.length) break;
            boolean un = Skills.unlocked(p, sk);
            ItemB b = ItemB.of(un ? sk.icon() : Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY))
                    .name(Msg.t(sk.name(), un ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
            for (String line : sk.desc()) b.lore(line);
            b.blank().lore("Grundfähigkeit", ChatFormatting.DARK_GRAY).lore("Mana: " + sk.mana().getAsInt(), ChatFormatting.BLUE)
                    .lore("Abklingzeit: " + sk.cooldown().getAsInt() + " s").lore("Befehl: /skill " + sk.id(), ChatFormatting.DARK_GRAY);
            if (!un) b.lore(sk.monarch() ? "Gesperrt: Job Schattenmonarch" : "Gesperrt: ab Level " + sk.level().getAsInt(), ChatFormatting.RED);
            else b.lore("Klick: Platz wählen", ChatFormatting.YELLOW);
            if (un && bound(p, sk.id())) b.glow();
            g.set(BASICS[i++], b.build(), c -> {
                if (!Skills.unlocked(c.player(), sk)) { deny(c.player()); return; }
                go(c.player(), () -> assign(c.player(), sk.id(), null));
            });
        }
        if (Shadows.monarch(p)) {
            g.set(40, ItemB.of(Items.WITHER_SKELETON_SKULL).name("Schattenextraktion", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                    .lore("Nach dem Tod eines Bosses oder Elite-Monsters")
                    .lore("hast du " + SystemConfig.I.shadows.windowSeconds + " Sekunden: /arise oder Schleichen + F.")
                    .lore("Mana: " + SystemConfig.I.shadows.extractMana, ChatFormatting.BLUE).glow().build());
        }
        g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> go(c.player(), () -> StatusMenu.open(c.player())));
        g.set(47, ItemB.of(Items.NOTE_BLOCK).name("Kombos", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD).lore(combos(p)).build());
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        int cost = SkillTree.resetCost(p);
        g.set(51, ItemB.of(Items.GRINDSTONE).name("Zurücksetzen", ChatFormatting.RED, ChatFormatting.BOLD)
                .lore("Verlernt alles im Baum und gibt").lore("alle Punkte zurück.")
                .lore("Kosten: " + cost + " Erfahrungslevel (du hast " + p.experienceLevel + ")", p.experienceLevel >= cost ? ChatFormatting.GREEN : ChatFormatting.RED)
                .blank().lore("Zweimal klicken", ChatFormatting.DARK_GRAY).build(), c -> reset(g, c.player()));
        g.set(53, ItemB.of(Items.KNOWLEDGE_BOOK).name("Hilfe", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore("Im Pfad: Linksklick lernt oder steigert,").lore("Rechtsklick legt auf einen Platz.")
                .lore("/skill <name> löst direkt aus.")
                .lore("Dungeons begrenzen Teleport und Schub.", ChatFormatting.DARK_GRAY).build());
    }

    private static boolean bound(ServerPlayer p, String id) {
        for (int i = 1; i <= 5; i++) if (SkillData.slot(p, i).equals(id)) return true;
        return false;
    }

    private static List<Component> combos(ServerPlayer p) {
        List<Component> out = new java.util.ArrayList<>();
        out.add(Msg.t("Tasten schnell nacheinander, schleichend.", ChatFormatting.GRAY));
        out.add(Msg.t("Nur Tasten mit belegtem Platz zählen.", ChatFormatting.GRAY));
        for (SkillDef s : SkillBook.ALL.values()) {
            if (s.kind != SkillDef.Kind.KOMBO) continue;
            boolean has = Caster.learned(p, s);
            out.add(Msg.t(s.name + ": ", has ? s.path.color : ChatFormatting.DARK_GRAY).append(Msg.t(s.keyText(), has ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
        }
        return out;
    }

    private static void reset(Gui g, ServerPlayer p) {
        SkillData d = SkillData.get(p);
        int cost = SkillTree.resetCost(p);
        if (d.spent() == 0 || p.experienceLevel < cost) { deny(p); return; }
        Long until = RESET_CONFIRM.get(p.getUUID());
        if (until == null || until < Tasks.tick) {
            RESET_CONFIRM.put(p.getUUID(), Tasks.tick + 60);
            Msg.actionbar(p, Msg.t("Noch einmal klicken, um alles zu verlernen", ChatFormatting.RED));
            click(p);
            return;
        }
        RESET_CONFIRM.remove(p.getUUID());
        p.giveExperienceLevels(-cost);
        d.resets++;
        SkillTree.reset(p);
        Msg.sys(p, Msg.t("Deine Fähigkeiten wurden zurückgesetzt.", ChatFormatting.WHITE));
        Msg.privateSound(p, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1f);
        main(g, p);
    }

    // ---------------------------------------------------------------- Pfad

    public static void path(ServerPlayer p, SkillPath path, int page) {
        Gui g = new Gui(6, title("PFAD: " + path.title.toUpperCase(java.util.Locale.GERMAN)));
        render(g, p, path, page);
        g.open(p);
    }

    private static void render(Gui g, ServerPlayer p, SkillPath path, int page) {
        frame(g, dye(path));
        SkillData d = SkillData.get(p);
        int in = d.inPath(path);
        g.set(4, ItemB.of(path.icon).name("Pfad: " + path.title, path.color, ChatFormatting.BOLD)
                .lore("Freie Punkte: " + d.free(p), ChatFormatting.AQUA)
                .lore("Punkte im Pfad: " + in)
                .lore("Skaliert mit " + path.stat)
                .lore("Seite " + (page + 1) + " von 2", ChatFormatting.DARK_GRAY).build());
        int[] used = new int[3];
        if (page == 0) {
            for (int t = 0; t < 3; t++) {
                int tier = t + 1;
                g.set(9 * (t + 1), ItemB.of(Items.PAPER).name("Stufe " + Msg.roman(tier) + " des Pfads", ChatFormatting.WHITE)
                        .lore(tier == 1 ? "Von Anfang an" : "Ab Level " + (tier == 2 ? 10 : 20) + " und " + (tier == 2 ? 3 : 6) + " Punkten im Pfad").build());
            }
            for (SkillDef s : SkillBook.of(path)) {
                if (s.kind != SkillDef.Kind.AKTIV) continue;
                int t = s.tier - 1;
                if (used[t] >= 2) continue;
                // Je Reihe zwei Faehigkeiten: Symbol links, Werte aller Stufen rechts daneben.
                int slot = 9 * (t + 1) + 2 + used[t]++ * 4;
                skill(g, p, s, slot, path, page);
                g.set(slot + 1, table(p, s));
            }
        } else {
            for (SkillDef s : SkillBook.of(path)) {
                if (s.kind == SkillDef.Kind.KOMBO) { skill(g, p, s, 20, path, page); g.set(21, table(p, s)); }
                if (s.kind == SkillDef.Kind.ULTIMATIV) { skill(g, p, s, 24, path, page); g.set(23, table(p, s)); }
            }
            boolean m = d.master(path);
            ItemB b = ItemB.of(m ? Items.NETHER_STAR : Items.FLINT).name("Meisterbonus: " + path.master, m ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD);
            for (String line : path.masterText) b.lore(line);
            b.blank().lore(m ? Msg.t("Aktiv", ChatFormatting.GREEN) : Msg.t("Punkte im Pfad: " + in + " / " + SkillCfg.I.masterPoints, ChatFormatting.RED))
                    .lore(StatusMenu.bar(in / (double) Math.max(1, SkillCfg.I.masterPoints), 24, ChatFormatting.GOLD));
            if (m) b.glow();
            g.set(40, b.build());
        }
        g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> go(c.player(), () -> open(c.player())));
        g.set(47, ItemB.of(path.next(-1).icon).name("Pfad: " + path.next(-1).title, path.next(-1).color).build(), c -> go(c.player(), () -> path(c.player(), path.next(-1), page)));
        g.set(49, ItemB.of(Items.BOOK).name(page == 0 ? "Seite 2: Kombo, Ultimative, Meisterschaft" : "Seite 1: Fähigkeiten", ChatFormatting.YELLOW).build(),
                c -> { click(c.player()); render(g, c.player(), path, 1 - page); });
        g.set(51, ItemB.of(path.next(1).icon).name("Pfad: " + path.next(1).title, path.next(1).color).build(), c -> go(c.player(), () -> path(c.player(), path.next(1), page)));
        g.set(53, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
    }

    private static void skill(Gui g, ServerPlayer p, SkillDef s, int slot, SkillPath path, int page) {
        SkillData d = SkillData.get(p);
        int st = d.stage(s.id);
        String why = SkillTree.blocked(p, s);
        ItemB b = ItemB.of(st > 0 || why == null ? s.icon : Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY)).count(Math.max(1, st))
                .name(Msg.t(s.name, st > 0 ? s.path.color : ChatFormatting.GRAY, ChatFormatting.BOLD)
                        .append(Msg.t(st > 0 ? " " + Msg.roman(st) : "", ChatFormatting.WHITE)));
        b.lore(s.kind.title + (s.mobility ? ", Bewegung" : ""), ChatFormatting.DARK_GRAY);
        for (String line : s.desc) b.lore(line);
        if (s.kind == SkillDef.Kind.KOMBO) b.lore(Msg.t("Tasten: ", ChatFormatting.GRAY).append(Msg.t(s.keyText(), ChatFormatting.WHITE)));
        b.blank().lore("Mana: " + Caster.mana(p, s), ChatFormatting.BLUE)
                .lore("Abklingzeit: " + secs(Caster.cooldown(p, s, Math.max(1, st))) + " s")
                .lore("Befehl: /skill " + s.id, ChatFormatting.DARK_GRAY).blank();
        for (int i = 1; i <= 5; i++) if (SkillData.slot(p, i).equals(s.id)) b.lore("Platz " + i + ": " + SkillKey.slot(i).text, ChatFormatting.GREEN);
        if (st < SkillDef.MAX_STAGE) {
            if (why == null) b.lore("Linksklick: " + (st == 0 ? "lernen" : "Stufe " + Msg.roman(st + 1)) + " (" + SkillTree.nextCost(d, s) + " Punkte)", ChatFormatting.AQUA);
            else b.lore(why, ChatFormatting.RED);
        } else b.lore("Höchste Stufe", ChatFormatting.GOLD);
        if (st > 0 && s.kind != SkillDef.Kind.KOMBO) b.lore("Rechtsklick: auf einen Platz legen", ChatFormatting.YELLOW);
        if (st > 0) b.glow();
        g.set(slot, b.build(), c -> {
            ServerPlayer q = c.player();
            if (c.right()) {
                if (!Caster.learned(q, s) || s.kind == SkillDef.Kind.KOMBO) { deny(q); return; }
                go(q, () -> assign(q, s.id, path));
                return;
            }
            boolean first = !Caster.learned(q, s);
            if (!SkillTree.upgrade(q, s)) { deny(q); return; }
            Msg.privateSound(q, first ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.4f);
            if (first) {
                Msg.sys(q, Msg.t("Fähigkeit gelernt: ", ChatFormatting.WHITE).append(Msg.t(s.name, s.path.color, ChatFormatting.BOLD))
                        .append(Msg.t(s.kind == SkillDef.Kind.KOMBO ? " (Tasten: " + s.keyText() + ")" : " (Rechtsklick im Menü legt sie auf einen Platz)", ChatFormatting.GRAY)));
            }
            render(g, q, path, page);
        });
    }

    private static String secs(int ticks) {
        double v = ticks / 20.0;
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(java.util.Locale.GERMANY, "%.1f", v);
    }

    /** Werte aller Stufen. */
    private static ItemStack table(ServerPlayer p, SkillDef s) {
        int st = SkillData.get(p).stage(s.id);
        ItemB b = ItemB.of(Items.MAP).name("Stufen: " + s.name, ChatFormatting.WHITE);
        for (int i = 1; i <= SkillDef.MAX_STAGE; i++) {
            b.lore(Msg.t(Msg.roman(i) + ": ", i == st ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                    .append(Msg.t("Schaden " + (100 + 12 * (i - 1)) + " %, Dauer " + (100 + 8 * (i - 1)) + " %, " + secs(Caster.cooldown(p, s, i)) + " s", i == st ? ChatFormatting.WHITE : ChatFormatting.GRAY)));
        }
        return b.build();
    }

    // ---------------------------------------------------------------- Belegen

    /** Platz fuer eine Faehigkeit waehlen; back = Pfadseite oder null fuer die Uebersicht. */
    private static void assign(ServerPlayer p, String id, SkillPath back) {
        Gui g = new Gui(3, title("PLATZ FÜR " + name(id).toUpperCase(java.util.Locale.GERMAN)));
        renderAssign(g, p, id, back);
        g.open(p);
    }

    private static void renderAssign(Gui g, ServerPlayer p, String id, SkillPath back) {
        frame(g, DyeColor.LIGHT_BLUE);
        SkillDef s = SkillBook.get(id);
        for (int i = 1; i <= 5; i++) {
            int slot = i;
            boolean fits = SkillTree.fits(s, slot), open = SkillData.slotOpen(p, slot);
            String cur = SkillData.slot(p, slot);
            boolean here = cur.equals(id);
            ItemB b = ItemB.of(!fits || !open ? Items.BARRIER : here ? Items.CONCRETE.pick(DyeColor.LIME) : Items.CONCRETE.pick(DyeColor.LIGHT_BLUE))
                    .name("Platz " + slot, fits && open ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                    .lore(SkillKey.slot(slot).text, ChatFormatting.WHITE);
            if (!open) b.lore("Ab Level " + SkillData.slotLevel(slot), ChatFormatting.RED);
            else if (!fits) b.lore(slot == 5 ? "Nur für Ultimative" : "Ultimative liegen auf Platz 5", ChatFormatting.RED);
            else b.lore("Jetzt: " + name(cur)).lore(here ? "Klick: hier wegnehmen" : "Klick: hierher legen", ChatFormatting.YELLOW);
            if (here) b.glow();
            g.set(10 + i, b.build(), c -> {
                ServerPlayer q = c.player();
                if (!SkillTree.fits(s, slot) || !SkillData.slotOpen(q, slot)) { deny(q); return; }
                SkillData.setSlot(q, slot, SkillData.slot(q, slot).equals(id) ? "" : id);
                click(q);
                renderAssign(g, q, id, back);
            });
        }
        g.set(18, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> go(c.player(), () -> {
            if (back == null) open(c.player()); else path(c.player(), back, s != null && s.kind != SkillDef.Kind.AKTIV ? 1 : 0);
        }));
        g.set(22, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
    }
}
