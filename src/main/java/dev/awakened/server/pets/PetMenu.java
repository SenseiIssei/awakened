package dev.awakened.server.pets;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.system.StatusMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/** Alle Menues rund um Wesen. */
final class PetMenu {
    private PetMenu() {}

    private static final int[] GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private static MutableComponent title(String s) {
        return Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_AQUA)).append(Msg.t(s, ChatFormatting.AQUA, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_AQUA));
    }

    private static ItemStack pane(DyeColor c) {
        return ItemB.of(Items.STAINED_GLASS_PANE.pick(c)).name(Component.literal(" ")).build();
    }

    private static void frame(Gui g) {
        int rows = g.size() / 9;
        for (int i = 0; i < g.size(); i++) {
            int r = i / 9;
            g.set(i, pane(r == 0 || r == rows - 1 ? DyeColor.PURPLE : DyeColor.BLACK));
        }
    }

    private static void click(ServerPlayer p) { Msg.privateSound(p, SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f); }
    private static void deny(ServerPlayer p) { Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.2f); }

    private static void close(Gui g, int slot) {
        g.set(slot, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
    }

    private static void back(Gui g, int slot) {
        g.set(slot, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> { click(c.player()); open(c.player()); });
    }

    private static List<String> wrap(String s, int len) {
        List<String> out = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String w : s.split(" ")) {
            if (b.length() > 0 && b.length() + 1 + w.length() > len) { out.add(b.toString()); b.setLength(0); }
            if (b.length() > 0) b.append(' ');
            b.append(w);
        }
        if (b.length() > 0) out.add(b.toString());
        dev.awakened.server.i18n.Translator.wrapped(s, out, len);
        return out;
    }

    private static Component rarityLine(Species s) {
        return Msg.t(s.rarity.title, s.rarity.color).append(Msg.t("  Element: ", ChatFormatting.GRAY)).append(Msg.t(s.element.title, s.element.color));
    }

    /** Anzeige-Item eines Wesens (nur fuer Menues). */
    private static ItemB portrait(PetData.Pet p) {
        Species s = p.sp();
        ItemB b = ItemB.of(s.iconItem())
                .name(Msg.t((p.shiny ? "✦ " : "") + p.displayName(), s.rarity.color, ChatFormatting.BOLD).append(Msg.t("  Lv. " + p.level, ChatFormatting.GRAY)))
                .lore(rarityLine(s))
                .lore(Msg.t(s.title + ", " + PetProgress.stageName(p.stage), ChatFormatting.WHITE));
        if (p.shiny) b.lore("Schillernd", ChatFormatting.YELLOW);
        if (p.shiny || p.stage >= 3) b.glow();
        return b;
    }

    // ---------------------------------------------------------------- Hauptmenue

    static void open(ServerPlayer p) {
        if (!PetCfg.I.enabled) { Msg.sys(p, "Wesen sind auf diesem Server ausgeschaltet."); return; }
        Gui g = new Gui(6, title("WESEN"));
        main(g, p);
        g.open(p);
    }

    private static void main(Gui g, ServerPlayer p) {
        frame(g);
        PetData d = PetData.get(p);
        PetData.Pet pet = d.activePet();
        if (pet == null) {
            g.set(22, ItemB.of(Items.TRIAL_KEY).name(d.pets.isEmpty() ? "Noch kein Wesen" : "Kein Wesen gewählt", ChatFormatting.WHITE, ChatFormatting.BOLD)
                    .lore(d.pets.isEmpty() ? "Wesen-Eier sind extrem selten." : "Wähle eines aus deiner Sammlung.")
                    .lore(d.pets.isEmpty() ? "Sie fallen selten beim Schließen von Gates." : "").build());
            if (!d.box.isEmpty()) g.set(24, ItemB.of(Items.CHEST).name("Rucksack", ChatFormatting.GOLD, ChatFormatting.BOLD).lore(used(d) + " Plätze belegt").build(), c -> openPack(c.player()));
        } else petPart(g, p, d, pet);

        g.set(38, ItemB.of(Items.BUNDLE).name("Sammlung", ChatFormatting.AQUA, ChatFormatting.BOLD).lore(d.pets.size() + " Wesen").build(),
                c -> { click(c.player()); collection(c.player(), 0); });
        g.set(39, ItemB.of(Items.KNOWLEDGE_BOOK).name("Lexikon", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore(d.discovered.size() + " von " + Species.values().length + " Arten entdeckt").build(), c -> { click(c.player()); lexikon(c.player()); });
        g.set(40, ItemB.of(Items.HAY_BLOCK).name("Brutkasten", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore(d.eggs.size() + " von " + PetCfg.I.hatching.slots + " Plätzen belegt").build(), c -> { click(c.player()); incubator(c.player()); });
        g.set(41, ItemB.of(Items.COMPARATOR).name("Einstellungen", ChatFormatting.WHITE, ChatFormatting.BOLD).build(), c -> { click(c.player()); settings(c.player()); });
        g.set(42, ItemB.of(Items.AMETHYST_SHARD).count(Math.max(1, Math.min(64, d.essence))).name("Wesen-Essenz: " + d.essence, ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Aus geschafften Verliesen und").lore("freigelassenen Wesen. Für Entwicklungen.").build());
        close(g, 49);
    }

    private static void petPart(Gui g, ServerPlayer p, PetData d, PetData.Pet pet) {
        Species s = pet.sp();
        ItemB head = portrait(pet);
        for (String l : wrap(s.desc, 38)) head.lore(l, ChatFormatting.GRAY, ChatFormatting.ITALIC);
        head.blank().lore(Msg.t("Geschlüpft am ", ChatFormatting.DARK_GRAY).append(Msg.t(new SimpleDateFormat("dd.MM.yyyy").format(new Date(pet.caught)), ChatFormatting.DARK_GRAY)));
        g.set(4, head.build());

        boolean max = pet.level >= PetProgress.max();
        long need = PetProgress.need(pet.level);
        g.set(10, ItemB.of(Items.EXPERIENCE_BOTTLE).name("Level " + pet.level, ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore(StatusMenu.bar(max ? 1 : pet.xp / (double) need, 30, ChatFormatting.GREEN))
                .lore(max ? "Höchststufe erreicht" : "EXP: " + pet.xp + " / " + need).build());
        g.set(11, ItemB.of(Items.DYE.pick(DyeColor.PINK)).name("Zuneigung " + pet.affection + " / 100", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore(StatusMenu.bar(pet.affection / 100.0, 30, ChatFormatting.LIGHT_PURPLE))
                .lore("Mehr EXP, Schaden und Beuteglück.").build());
        ItemB buffs = ItemB.of(Items.BEACON).name("Passiver Segen", ChatFormatting.GREEN, ChatFormatting.BOLD);
        for (Species.Buff b : s.buffs) buffs.lore(PetBuffs.text(b, pet), ChatFormatting.WHITE);
        if (s.xpBonus > 0) buffs.lore("+" + Math.round(s.xpBonus * (1 + Math.min(1, (pet.level - 1) / 59.0)) * 100) + " % System-EXP", ChatFormatting.WHITE);
        g.set(12, buffs.lore("Wirkt, solange dein Wesen gerufen ist.", ChatFormatting.DARK_GRAY).build());
        g.set(14, ItemB.of(Items.BLAZE_POWDER).name(s.skill.title, ChatFormatting.RED, ChatFormatting.BOLD).lore(s.skill.desc)
                .lore("Schaden: " + one(PetCombat.damage(p, pet)), ChatFormatting.WHITE)
                .lore("Alle " + one(PetCombat.cooldown(pet) / 20.0) + " s", ChatFormatting.WHITE).build());
        g.set(15, ItemB.of(Items.RAW_GOLD).name(s.talent.title, ChatFormatting.YELLOW, ChatFormatting.BOLD).lore("Talent: " + s.talent.desc)
                .lore("Sammelradius: " + one(PetLoot.radius(pet)) + " Blöcke", ChatFormatting.WHITE).build());
        g.set(16, ItemB.of(Items.WRITABLE_BOOK).name("Taten", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore("Gemeinsame Siege: " + pet.kills).lore("Eingesammelte Items: " + pet.looted)
                .lore("Lieblingsfutter: ").lore(Component.empty().append(new ItemStack(s.foodItem()).getHoverName()).withStyle(ChatFormatting.GREEN)).build());

        g.set(19, ItemB.of(d.out ? Items.ENDER_EYE : Items.ENDER_PEARL).name(d.out ? "Zurückrufen" : "Rufen", d.out ? ChatFormatting.GRAY : ChatFormatting.GREEN, ChatFormatting.BOLD)
                .lore(d.out ? "Dein Wesen ist bei dir." : "Dein Wesen ruht.").build(), c -> {
            call(c.player());
            main(g, c.player());
        });
        int fs = PetProgress.foodSlot(p, pet);
        ItemB feed = ItemB.of(fs >= 0 ? p.getInventory().getItem(fs).getItem() : Items.BOWL).name("Füttern", ChatFormatting.GREEN, ChatFormatting.BOLD);
        if (PetProgress.feedWait(pet) > 0) feed.lore("Noch satt (" + (PetProgress.feedWait(pet) + 999) / 1000 + " s)", ChatFormatting.RED);
        else if (fs < 0) feed.lore("Kein passendes Futter im Inventar", ChatFormatting.RED);
        else feed.lore(Msg.t("Verfüttert: ", ChatFormatting.GRAY).append(p.getInventory().getItem(fs).getHoverName()))
                    .lore(p.getInventory().getItem(fs).is(s.foodItem()) ? "Lieblingsfutter!" : "Gewöhnliches Futter", ChatFormatting.GRAY);
        feed.lore(Msg.t("Am liebsten: ", ChatFormatting.DARK_GRAY).append(new ItemStack(s.foodItem()).getHoverName()));
        g.set(20, feed.build(), act(g, PetProgress::feed));
        ItemB stroke = ItemB.of(Items.FEATHER).name("Streicheln", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        stroke.lore(PetProgress.petWait(pet) > 0 ? "Zuneigung wieder in " + (PetProgress.petWait(pet) + 999) / 1000 + " s" : "+2 Zuneigung");
        g.set(21, stroke.build(), act(g, PetProgress::pet));
        ItemB st = ItemB.of(Items.NETHER_STAR).count(Math.max(1, pet.points)).name("Werte verteilen", ChatFormatting.AQUA, ChatFormatting.BOLD).lore(pet.points + " freie Punkte");
        if (pet.points > 0) st.glow();
        g.set(22, st.build(), c -> { click(c.player()); stats(c.player()); });
        String no = PetProgress.cannotEvolve(d, pet);
        ItemB ev = ItemB.of(Items.DRAGON_BREATH).name("Entwickeln", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .lore("Jetzt: " + PetProgress.stageName(pet.stage) + " (Stufe " + pet.stage + ")");
        if (pet.stage < 3) ev.lore("Danach: " + PetProgress.stageName(pet.stage + 1)).lore("Kosten: " + PetProgress.evolveCost(pet) + " Wesen-Essenz", ChatFormatting.LIGHT_PURPLE)
                .lore("Größer, stärker, größerer Rucksack.", ChatFormatting.DARK_GRAY);
        if (no != null) ev.lore(no, ChatFormatting.RED); else ev.lore("Klick: entwickeln", ChatFormatting.GREEN).glow();
        g.set(23, ev.build(), c -> {
            ServerPlayer pl = c.player();
            PetData.Pet cur = PetData.get(pl).activePet();
            if (cur == null || !PetProgress.evolve(pl, cur)) { deny(pl); main(g, pl); return; }
            pl.closeContainer();
        });
        g.set(24, ItemB.of(Items.CHEST).name("Rucksack", ChatFormatting.GOLD, ChatFormatting.BOLD).lore(d.capacity() + " Plätze, " + used(d) + " belegt").build(),
                c -> openPack(c.player()));
        g.set(25, ItemB.of(Items.NAME_TAG).name("Umbenennen", ChatFormatting.WHITE, ChatFormatting.BOLD).lore("Befehl: /pet name <Text>").lore("Höchstens 20 Zeichen.", ChatFormatting.DARK_GRAY).build(), c -> {
            c.player().closeContainer();
            Msg.sys(c.player(), "Schreibe /pet name <Text>, um dein Wesen umzubenennen.");
        });
        g.set(43, ItemB.of(Items.LEAD).name("Freilassen", ChatFormatting.RED, ChatFormatting.BOLD).lore("Gibt " + PetProgress.releaseEssence(pet) + " Wesen-Essenz.")
                .lore("Das Wesen ist danach für immer fort.", ChatFormatting.DARK_GRAY).build(), c -> { click(c.player()); release(c.player(), pet.id, 1); });
    }

    private interface PetAction { void run(ServerPlayer p, PetData.Pet pet); }

    private static java.util.function.Consumer<Gui.Click> act(Gui g, PetAction a) {
        return c -> {
            PetData.Pet cur = PetData.get(c.player()).activePet();
            if (cur == null) { deny(c.player()); return; }
            a.run(c.player(), cur);
            main(g, c.player());
        };
    }

    private static String one(double v) { return String.format(java.util.Locale.GERMANY, "%.1f", v); }

    private static int used(PetData d) {
        int n = 0;
        for (int i = 0; i < PetData.PACK_SIZE; i++) if (!d.box.getItem(i).isEmpty()) n++;
        return n;
    }

    /** Rufen oder zurueckrufen. */
    static void call(ServerPlayer p) {
        PetData d = PetData.get(p);
        PetData.Pet pet = d.activePet();
        if (pet == null) { Msg.sys(p, "Du hast kein Wesen gewählt. (/pet)"); deny(p); return; }
        d.out = !d.out;
        PetModule.refresh(p);
        Msg.actionbar(p, Msg.t(pet.displayName() + (d.out ? " ist bei dir." : " ruht sich aus."), pet.sp().rarity.color));
        Msg.privateSound(p, d.out ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, d.out ? 1.4f : 0.9f);
    }

    // ---------------------------------------------------------------- Rucksack

    static boolean isPack(ServerPlayer p) {
        return p.containerMenu instanceof ChestMenu m && m.getContainer() instanceof PetData.PackBox;
    }

    static void openPack(ServerPlayer p) {
        PetData d = PetData.get(p);
        if (d.activePet() == null && d.box.isEmpty()) { deny(p); return; }
        if (!p.isAlive() || p.isSpectator()) return;
        int rows = d.rows();
        MenuType<ChestMenu> type = rows == 1 ? MenuType.GENERIC_9x1 : rows == 2 ? MenuType.GENERIC_9x2 : MenuType.GENERIC_9x3;
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(type, id, inv, d.box, rows), Component.literal("Wesen-Rucksack")));
    }

    // ---------------------------------------------------------------- Werte

    private static void stats(ServerPlayer p) {
        Gui g = new Gui(4, title("WERTE"));
        stats(g, p);
        g.open(p);
    }

    private static void stats(Gui g, ServerPlayer p) {
        frame(g);
        PetData.Pet pet = PetData.get(p).activePet();
        if (pet != null) {
            g.set(4, portrait(pet).blank().lore("Freie Punkte: " + pet.points, ChatFormatting.AQUA).build());
            stat(g, 10, "Kraft", Items.IRON_SWORD, ChatFormatting.RED, pet.kraft, "+1,2 % Schaden je Punkt", pet, x -> x.kraft++);
            stat(g, 12, "Glück", Items.RABBIT_FOOT, ChatFormatting.GREEN, pet.glueck, "+2 % Beutechance je Punkt", pet, x -> x.glueck++);
            stat(g, 14, "Tempo", Items.SUGAR, ChatFormatting.AQUA, pet.tempo, "Schnellere Angriffe und Wege", pet, x -> x.tempo++);
            stat(g, 16, "Sammeln", Items.HOPPER, ChatFormatting.YELLOW, pet.sammeln, "+0,1 Blöcke Sammelradius je Punkt", pet, x -> x.sammeln++);
        }
        back(g, 27);
        close(g, 31);
    }

    private static void stat(Gui g, int slot, String name, Item icon, ChatFormatting col, int val, String desc, PetData.Pet pet, java.util.function.Consumer<PetData.Pet> inc) {
        int cap = PetCfg.I.progress.maxStatPoints;
        ItemB b = ItemB.of(icon).name(Msg.t(name + ": " + val + " / " + cap, col, ChatFormatting.BOLD)).lore(desc).blank();
        if (val >= cap) b.lore("Voll ausgebaut", ChatFormatting.GOLD);
        else if (pet.points > 0) b.lore("Linksklick: +1   Shift-Klick: +5", ChatFormatting.AQUA).glow();
        else b.lore("Keine freien Punkte", ChatFormatting.DARK_GRAY);
        String id = pet.id;
        g.set(slot, b.build(), c -> {
            ServerPlayer pl = c.player();
            PetData.Pet cur = PetData.get(pl).pet(id);
            if (cur == null || cur != PetData.get(pl).activePet()) { deny(pl); return; }
            int n = c.shift() ? 5 : 1, done = 0;
            for (int i = 0; i < n; i++) {
                if (cur.points <= 0 || value(cur, name) >= cap) break;
                inc.accept(cur);
                cur.points--;
                done++;
            }
            if (done == 0) { deny(pl); return; }
            Msg.privateSound(pl, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
            stats(g, pl);
        });
    }

    private static int value(PetData.Pet p, String n) {
        return switch (n) { case "Kraft" -> p.kraft; case "Glück" -> p.glueck; case "Tempo" -> p.tempo; default -> p.sammeln; };
    }

    // ---------------------------------------------------------------- Sammlung

    private static void collection(ServerPlayer p, int page) {
        PetData d = PetData.get(p);
        List<PetData.Pet> list = new ArrayList<>(d.pets);
        list.sort(Comparator.<PetData.Pet>comparingInt(x -> -x.sp().rarity.ordinal()).thenComparingInt(x -> -x.level).thenComparingLong(x -> x.caught));
        int pages = Math.max(1, (list.size() + GRID.length - 1) / GRID.length);
        int pg = Math.max(0, Math.min(pages - 1, page));
        Gui g = new Gui(6, title("SAMMLUNG " + (pg + 1) + "/" + pages));
        frame(g);
        for (int i = 0; i < GRID.length; i++) {
            int n = pg * GRID.length + i;
            if (n >= list.size()) { g.set(GRID[i], ItemStack.EMPTY); continue; }
            PetData.Pet pet = list.get(n);
            boolean on = pet.id.equals(d.active);
            ItemB b = portrait(pet).lore("Zuneigung " + pet.affection + "/100").lore("Siege: " + pet.kills + ", Items: " + pet.looted, ChatFormatting.DARK_GRAY).blank();
            if (on) b.lore("Aktiv", ChatFormatting.GREEN).glow(); else b.lore("Klick: auswählen und rufen", ChatFormatting.YELLOW);
            b.lore("Rechtsklick: freilassen", ChatFormatting.DARK_GRAY);
            String id = pet.id;
            g.set(GRID[i], b.build(), c -> {
                ServerPlayer pl = c.player();
                PetData dd = PetData.get(pl);
                PetData.Pet cur = dd.pet(id);
                if (cur == null) { deny(pl); return; }
                click(pl);
                if (c.right()) { release(pl, id, 1); return; }
                if (!id.equals(dd.active) || !dd.out) {
                    dd.active = id;
                    dd.out = true;
                    PetModule.refresh(pl);
                    Msg.actionbar(pl, Msg.t(cur.displayName() + " begleitet dich.", cur.sp().rarity.color));
                }
                open(pl);
            });
        }
        back(g, 45);
        close(g, 49);
        if (pg > 0) g.set(48, ItemB.of(Items.SPECTRAL_ARROW).name("Vorige Seite", ChatFormatting.WHITE).build(), c -> { click(c.player()); collection(c.player(), pg - 1); });
        if (pg < pages - 1) g.set(50, ItemB.of(Items.SPECTRAL_ARROW).name("Nächste Seite", ChatFormatting.WHITE).build(), c -> { click(c.player()); collection(c.player(), pg + 1); });
        g.open(p);
    }

    // ---------------------------------------------------------------- Lexikon

    private static void lexikon(ServerPlayer p) {
        PetData d = PetData.get(p);
        Gui g = new Gui(6, title("LEXIKON"));
        frame(g);
        Species[] all = Species.values();
        for (int i = 0; i < GRID.length; i++) {
            if (i >= all.length) { g.set(GRID[i], ItemStack.EMPTY); continue; }
            Species s = all[i];
            if (!d.discovered.contains(s.id())) {
                g.set(GRID[i], ItemB.of(Items.DYE.pick(DyeColor.GRAY)).name("???", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                        .lore(Msg.t(s.rarity.title, s.rarity.color)).lore(s.rarity.where, ChatFormatting.GRAY).build());
                continue;
            }
            ItemB b = ItemB.of(s.iconItem()).name(s.title, s.rarity.color, ChatFormatting.BOLD).lore(rarityLine(s));
            for (String l : wrap(s.desc, 38)) b.lore(l, ChatFormatting.GRAY, ChatFormatting.ITALIC);
            b.blank().lore(Msg.t("Angriff: ", ChatFormatting.DARK_GRAY).append(Msg.t(s.skill.title, ChatFormatting.WHITE)))
                    .lore(s.skill.desc, ChatFormatting.DARK_GRAY)
                    .lore(Msg.t("Talent: ", ChatFormatting.DARK_GRAY).append(Msg.t(s.talent.title, ChatFormatting.WHITE)));
            for (Species.Buff x : s.buffs) b.lore(Msg.t("Segen: ", ChatFormatting.DARK_GRAY).append(Msg.t(PetBuffs.text(x, null), ChatFormatting.WHITE)));
            b.lore(Msg.t("Futter: ", ChatFormatting.DARK_GRAY).append(new ItemStack(s.foodItem()).getHoverName()))
                    .lore(Msg.t("Fundort: " + s.rarity.where, ChatFormatting.DARK_GRAY));
            int n = 0;
            for (PetData.Pet q : d.pets) if (q.sp() == s) n++;
            b.lore("In deiner Sammlung: " + n, ChatFormatting.AQUA);
            g.set(GRID[i], b.build());
        }
        g.set(4, ItemB.of(Items.KNOWLEDGE_BOOK).name("Entdeckt: " + d.discovered.size() + " / " + all.length, ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Etwa eines von " + PetCfg.I.drops.shinyOneIn + " Wesen ist schillernd.").build());
        back(g, 45);
        close(g, 49);
        g.open(p);
    }

    // ---------------------------------------------------------------- Brutkasten

    private static void incubator(ServerPlayer p) {
        PetData d = PetData.get(p);
        Gui g = new Gui(3, title("BRUTKASTEN"));
        frame(g);
        int[] slots = {11, 13, 15};
        for (int i = 0; i < slots.length; i++) {
            if (i >= PetCfg.I.hatching.slots) continue;
            if (i >= d.eggs.size()) {
                g.set(slots[i], ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.YELLOW)).name("Freier Platz", ChatFormatting.YELLOW).lore("Rechtsklick mit einem Wesen-Ei.").build());
                continue;
            }
            PetData.Egg e = d.eggs.get(i);
            Species s = e.sp();
            double f = Math.min(1, e.progress / e.need());
            g.set(slots[i], ItemB.of(Items.SNIFFER_EGG).name("Wesen-Ei", s.rarity.color, ChatFormatting.BOLD).lore(Msg.t(s.rarity.title, s.rarity.color))
                    .lore(StatusMenu.bar(f, 30, ChatFormatting.GREEN)).lore((int) Math.floor(Math.min(e.progress, e.need())) + " / " + (int) Math.ceil(e.need()) + " Wärme", ChatFormatting.WHITE)
                    .lore(f < 0.33 ? "Es schläft tief." : f < 0.66 ? "Es bewegt sich manchmal." : f < 0.95 ? "Man hört es schon!" : "Die Schale bekommt Risse!", ChatFormatting.GRAY, ChatFormatting.ITALIC).build());
        }
        var h = PetCfg.I.hatching;
        g.set(4, ItemB.of(Items.CAMPFIRE).name("Wärme", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Monster: +" + one(h.perKill)).lore("Boss: +" + one(h.perBoss))
                .lore("Verlies: ab +" + one(h.perDungeon + h.perDungeonRank * Rank.F.ordinal())).lore("100 m Weg: +" + one(h.per100Meters)).build());
        back(g, 18);
        close(g, 22);
        g.open(p);
    }

    // ---------------------------------------------------------------- Einstellungen

    private static void settings(ServerPlayer p) {
        Gui g = new Gui(3, title("EINSTELLUNGEN"));
        settings(g, p);
        g.open(p);
    }

    private static void settings(Gui g, ServerPlayer p) {
        frame(g);
        PetData.Settings s = PetData.get(p).settings;
        toggle(g, 10, Items.HOPPER, "Einsammeln", s.autoLoot, "Holt Items und Erfahrung.", x -> x.autoLoot = !x.autoLoot);
        String f = switch (s.filter) { case "wertvoll" -> "nur Wertvolles"; case "exp" -> "nur EXP"; default -> "alles"; };
        g.set(11, ItemB.of(Items.ITEM_FRAME).name("Sammelfilter: " + f, ChatFormatting.AQUA, ChatFormatting.BOLD).lore("Klick: wechseln").build(), c -> {
            PetData.Settings x = PetData.get(c.player()).settings;
            x.filter = switch (x.filter) { case "alles" -> "wertvoll"; case "wertvoll" -> "exp"; default -> "alles"; };
            click(c.player());
            settings(g, c.player());
        });
        toggle(g, 13, Items.IRON_SWORD, "Kämpfen", s.fight, "Greift deine Gegner an.", x -> x.fight = !x.fight);
        toggle(g, 15, Items.NAME_TAG, "Namensschild", s.nameTag, "Name und Level über dem Wesen.", x -> x.nameTag = !x.nameTag);
        toggle(g, 16, Items.NOTE_BLOCK, "Geräusche", s.sounds, "Laute und Kampfgeräusche.", x -> x.sounds = !x.sounds);
        back(g, 18);
        close(g, 22);
    }

    private static void toggle(Gui g, int slot, Item icon, String name, boolean on, String desc, java.util.function.Consumer<PetData.Settings> flip) {
        g.set(slot, ItemB.of(icon).name(name + ": " + (on ? "an" : "aus"), on ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD).lore(desc).build(), c -> {
            flip.accept(PetData.get(c.player()).settings);
            click(c.player());
            settings(g, c.player());
        });
    }

    // ---------------------------------------------------------------- Freilassen (zweifach bestaetigt)

    private static void release(ServerPlayer p, String id, int step) {
        PetData.Pet pet = PetData.get(p).pet(id);
        if (pet == null) { open(p); return; }
        Gui g = new Gui(3, title(step == 1 ? "FREILASSEN?" : "WIRKLICH SICHER?"));
        frame(g);
        g.set(13, portrait(pet).blank().lore(step == 1 ? "Willst du dieses Wesen freilassen?" : "Letzte Frage: Das ist endgültig.", ChatFormatting.RED)
                .lore("Du erhältst " + PetProgress.releaseEssence(pet) + " Wesen-Essenz.", ChatFormatting.LIGHT_PURPLE).build());
        ItemStack yes = ItemB.of(Items.CONCRETE.pick(DyeColor.RED)).name(step == 1 ? "Ja, freilassen" : "Ja, endgültig freilassen", ChatFormatting.RED, ChatFormatting.BOLD).build();
        ItemStack no = ItemB.of(Items.CONCRETE.pick(DyeColor.LIME)).name("Nein, behalten", ChatFormatting.GREEN, ChatFormatting.BOLD).build();
        // Die Knoepfe tauschen die Seite, damit ein Doppelklick nicht versehentlich bestaetigt.
        g.set(step == 1 ? 15 : 11, yes, c -> {
            ServerPlayer pl = c.player();
            if (step == 1) { click(pl); release(pl, id, 2); return; }
            PetData.Pet cur = PetData.get(pl).pet(id);
            if (cur != null && PetProgress.release(pl, cur)) PetModule.refresh(pl);
            open(pl);
        });
        g.set(step == 1 ? 11 : 15, no, c -> { click(c.player()); open(c.player()); });
        g.open(p);
    }
}
