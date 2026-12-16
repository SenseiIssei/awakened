package dev.awakened.server.tutorial;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.TutorialGates;
import dev.awakened.server.enchants.EData;
import dev.awakened.server.enchants.Ench;
import dev.awakened.server.gear.GearData;
import dev.awakened.server.gear.GearItem;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.gear.Mat;
import dev.awakened.server.i18n.Lang;
import dev.awakened.server.pets.PetData;
import dev.awakened.server.pets.PetEggs;
import dev.awakened.server.system.skills.SkillData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * Tutorial: fuehrt einmal durch alles, was das System kann. Jeder Schritt
 * wartet auf eine echte Handlung (Fenster offen, Punkt verteilt, Gate
 * geschafft ...), zahlt einmal EXP und zeigt den naechsten. Laeuft nur fuer
 * Spieler mit aktivem Tutorial; geprueft wird einmal je Sekunde.
 */
public final class Tutorial {
    private Tutorial() {}

    public static final Identifier ID = Identifier.fromNamespaceAndPath(Awakened.ID, "tutorial");
    static final String KEY_TAG = "fs_tutkey";

    /** Ein Schritt: Name, Erklaerung (DE/EN), Befehl zum Anklicken, Handlungen, die ihn erfuellen. */
    private static final class Step {
        final String id, de, en, cmd;
        String[] tde = {}, ten = {};
        String[] acts = {};
        ToLongFunction<ServerPlayer> base;
        Predicate<ServerPlayer> poll;
        Consumer<ServerPlayer> help;

        Step(String id, String de, String en, String cmd) { this.id = id; this.de = de; this.en = en; this.cmd = cmd; }
        Step de(String... l) { tde = l; return this; }
        Step en(String... l) { ten = l; return this; }
        Step on(String... a) { acts = a; return this; }
        Step base(ToLongFunction<ServerPlayer> f) { base = f; return this; }
        Step poll(Predicate<ServerPlayer> f) { poll = f; return this; }
        Step help(Consumer<ServerPlayer> f) { help = f; return this; }
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static final String[] TOUR = {"Ranglisten", "Regeln der Woche", "Saison", "TITEL", "Dungeon-Chronik", "SCHÄDELHÄNDLER"};
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    /** Raum-Hinweise im Tutorial-Gate, schon gezeigt (nur solange online). */
    private static final Map<UUID, Set<String>> HINTED = new HashMap<>();
    /** Schritt geschafft, der naechste kommt gleich. */
    private static final Set<UUID> ADVANCING = new HashSet<>();

    public static int size() { return STEPS.size(); }

    static {
        STEPS.add(new Step("INTRO", "Willkommen", "Welcome", null).on("tut_go")
                .de("Das System begleitet dich ab jetzt. Dieses Tutorial zeigt dir alles einmal.",
                        "Jeder Schritt wartet, bis du es selbst getan hast, und gibt dir EXP.")
                .en("The System is with you from now on. This tutorial shows you everything once.",
                        "Each step waits until you have done it yourself and gives you EXP."));
        STEPS.add(new Step("STATUS", "Dein Statusfenster", "Your status window", "/status").on("open:STATUS")
                .de("Öffne dein Statusfenster mit der Taste J oder /status.",
                        "Dort siehst du Level, Rang, Werte, Titel und deinen Gear Score.")
                .en("Open your status window with the J key or /status.",
                        "It shows your level, rank, stats, titles and your Gear Score."));
        STEPS.add(new Step("WERTE", "Werte verteilen", "Spend a stat point", "/status")
                .base(p -> stats(Store.get(p))).poll(p -> stats(Store.get(p)) > Store.get(p).tutBase)
                .help(p -> { PlayerData d = Store.get(p); if (d.points == 0) { d.points = 1; Msg.sys(p, tr(p, "Hier ist ein Wertpunkt zum Üben.", "Here is a stat point to practise with.")); } })
                .de("Jedes Level gibt dir Wertpunkte. Klicke im Statusfenster auf einen Wert:",
                        "Stärke = Schaden, Beweglichkeit = Tempo, Ausdauer = Leben,",
                        "Intelligenz = Fähigkeiten, Wahrnehmung = Glück und Treffer.")
                .en("Every level gives you stat points. Click a stat in the status window:",
                        "Strength = damage, Agility = speed, Vitality = health,",
                        "Intelligence = skills, Sense = luck and crits."));
        STEPS.add(new Step("MENUE", "Das Hauptmenü", "The main menu", "/menu").on("open:HAUPTMENÜ")
                .de("Öffne das Hauptmenü mit /menu oder G (Schnellaktionen).",
                        "Von dort erreichst du jedes Fenster des Systems.")
                .en("Open the main menu with /menu or G (quick actions).",
                        "Every window of the System can be reached from there."));
        STEPS.add(new Step("QUESTS", "Quests", "Quests", "/system quests").on("open:QUESTS")
                .de("Öffne deine Quests. Jeden Tag kommt eine tägliche Quest.",
                        "Wer sie nicht schafft, landet in der Strafzone. Dazu Wochen-Quests und versteckte Quests.")
                .en("Open your quests. A daily quest arrives every day.",
                        "Miss it and you end up in the penalty zone. There are weekly and hidden quests too."));
        STEPS.add(new Step("SKILL", "Eine Fähigkeit lernen", "Learn a skill", "/faehigkeiten")
                .base(p -> SkillData.get(p).spent()).poll(p -> SkillData.get(p).spent() > Store.get(p).tutBase)
                .help(p -> { SkillData s = SkillData.get(p); if (s.free(p) == 0) { s.bonus++; Msg.sys(p, tr(p, "Hier ist ein Fähigkeitspunkt zum Üben.", "Here is a skill point to practise with.")); } })
                .de("Öffne /faehigkeiten, wähle einen Pfad und lerne eine Fähigkeit.",
                        "Lege sie auf Platz 1. Weitere Plätze öffnen sich mit Level 8, 15, 25 und 40.")
                .en("Open /faehigkeiten, pick a path and learn a skill.",
                        "Put it in slot 1. More slots open at level 8, 15, 25 and 40."));
        STEPS.add(new Step("SKILLKEY", "Fähigkeit auslösen", "Use your skill", null).on("skill_key")
                .de("Schleiche (Shift) und drücke F. Das löst die Fähigkeit auf Platz 1 aus.",
                        "Die anderen Plätze wählst du im Fähigkeiten-Fenster.")
                .en("Sneak (Shift) and press F. That fires the skill in slot 1.",
                        "Pick the other slots in the skills window."));
        STEPS.add(new Step("GATE", "Dein erstes Gate", "Your first gate", "/tutorial").on("tutorial_gate")
                .help(Tutorial::giveKey)
                .de("Du hast einen Tutorial-Schlüssel bekommen. Rechtsklick damit in der Oberwelt",
                        "öffnet dein eigenes Tutorial-Gate. Geh hinein und bezwinge es.",
                        "Hier kannst du nicht scheitern: Stürze und Tode kosten nichts.")
                .en("You got a tutorial key. Right-click it in the overworld",
                        "to open your own tutorial gate. Walk in and conquer it.",
                        "You cannot fail here: falls and deaths cost nothing."));
        STEPS.add(new Step("BEUTE", "Die Abholkiste", "The pickup chest", "/collect").on("open:Abholkiste")
                .help(Tutorial::givePack)
                .de("Beute, die nicht ins Inventar passt, landet in der Abholkiste.",
                        "Dort liegt jetzt ein Paket für dich: Ausrüstung, Splitter und Schmiedestaub.", "Öffne sie und nimm alles mit dem Trichter unten.")
                .en("Loot that does not fit your inventory goes to the pickup chest.",
                        "A pack is waiting there for you: gear, shards and forge dust.", "Open it and take everything with the hopper at the bottom."));
        STEPS.add(new Step("AUSRUESTUNG", "Ausrüstung anlegen", "Equip your gear", "/ausruestung")
                .base(p -> GearScore.of(p)).poll(p -> wearsGear(p) || GearScore.of(p) > Store.get(p).tutBase)
                .de("Lege das neue Teil an. Jedes Teil hat Rang, Seltenheit und Eigenschaften.",
                        "Dein Gear Score zählt alles zusammen. Höhere Gates verlangen mehr Gear Score.")
                .en("Put on the new piece. Every piece has a rank, rarity and affixes.",
                        "Your Gear Score adds it all up. Higher gates ask for more Gear Score."));
        STEPS.add(new Step("SCHMIEDE", "Verstärken", "Upgrade", "/schmiede").on("forge_plus")
                .help(p -> { if (p.experienceLevel < 5) p.giveExperienceLevels(5 - p.experienceLevel); })
                .de("Öffne die Schmiede und verstärke dein Teil auf +1.",
                        "Das kostet Reichs-Splitter, Schmiedestaub und Erfahrungsstufen.",
                        "Dort kannst du auch aufwerten und Altes zu Staub zerlegen.")
                .en("Open the forge and upgrade your piece to +1.",
                        "It costs realm shards, forge dust and XP levels.",
                        "You can also reforge there and break old gear into dust."));
        STEPS.add(new Step("VERZAUBERER", "Verzaubern", "Enchant", "/verzauberer").on("enchant")
                .help(Tutorial::giveBook)
                .de("Du hast ein Eisenschwert und ein Buch bekommen.",
                        "Nimm das Buch im Inventar auf und lege es auf das Schwert.",
                        "Bücher haben Erfolgs- und Zerstörungschancen. Neue gibt es beim Verzauberer.")
                .en("You got an iron sword and a book.",
                        "Pick up the book in your inventory and drop it onto the sword.",
                        "Books have success and destroy chances. Get new ones at the enchanter."));
        STEPS.add(new Step("EI", "Ein Wesen ausbrüten", "Hatch a pet", "/pet").on("egg_in", "pet_hatch")
                .base(p -> PetData.get(p).pets.size()).poll(p -> PetData.get(p).pets.size() > Store.get(p).tutBase)
                .help(p -> Mat.give(p, PetEggs.tutorialEgg()))
                .de("Du hast ein Ei bekommen. Rechtsklick legt es in deinen Brutkasten.",
                        "Eier schlüpfen, während du kämpfst und wanderst. Dieses hier gleich.")
                .en("You got an egg. Right-click puts it into your incubator.",
                        "Eggs hatch while you fight and travel. This one hatches right away."));
        STEPS.add(new Step("WESEN", "Deine Wesen", "Your pets", "/pet").on("open:WESEN")
                .de("Öffne /pet. Rufe dein Wesen, es kämpft mit dir, levelt und wird stärker.",
                        "Im Rucksack eines Wesens kannst du auch Dinge tragen.")
                .en("Open /pet. Call your pet, it fights with you, levels and grows stronger.",
                        "A pet's backpack can carry items too."));
        STEPS.add(new Step("RUESTKAMMER", "Die Rüstkammer", "The armory", "/ruestkammer").on("open:Rüstkammer")
                .de("Die Rüstkammer hält eine eigene Ausrüstung für Gates.",
                        "Sie wird beim Betreten eines Gates von selbst angelegt und beim Verlassen getauscht.")
                .en("The armory holds a separate loadout for gates.",
                        "It is put on by itself when you enter a gate and swapped back when you leave."));
        STEPS.add(new Step("AUSSEHEN", "Aussehen", "Appearance", "/aussehen").on("open:Aussehen")
                .de("Mit /aussehen gibst du deiner Rüstung einen anderen Look.",
                        "Die Werte bleiben, nur das Aussehen ändert sich. Geht auch für Vanilla-Rüstung.")
                .en("With /aussehen you give your armor a different look.",
                        "Stats stay the same, only the look changes. Works for vanilla armor too."));
        STEPS.add(new Step("RUNDGANG", "Rundgang", "Tour", "/menu")
                .poll(p -> Store.get(p).tutSeen.size() >= TOUR.length)
                .de("Schau dir im Hauptmenü noch diese sechs Fenster an:",
                        "Rangliste, Woche, Saison, Titel, Chronik und Schädelhändler.")
                .en("Have a look at these six windows in the main menu:",
                        "Ranking, Week, Season, Titles, Chronicle and Skull trader."));
        STEPS.add(new Step("WISSEN", "Was du noch wissen solltest", "Good to know", null).on("tut_done")
                .de("Lies die letzten Hinweise und klicke auf Verstanden.")
                .en("Read the last notes and click Got it."));
    }

    // ------------------------------------------------------------------ Start

    public static void init() {
        Hooks.ACTION.add(Tutorial::act);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("tutorial")
                    .executes(c -> { command(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("weiter").executes(c -> { skip(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("neu").executes(c -> { begin(c.getSource().getPlayerOrException(), 0); return 1; }))
                    .then(Commands.literal("aus").executes(c -> { stop(c.getSource().getPlayerOrException()); return 1; })));
            d.register(Commands.literal("handbuch")
                    .executes(c -> { handbook(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.argument("thema", IntegerArgumentType.integer(1, TOPICS.length))
                            .executes(c -> { topic(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "thema") - 1); return 1; })));
            d.register(Commands.literal("ruestkammer").executes(c -> { dev.awakened.server.gear.Armory.open(c.getSource().getPlayerOrException()); return 1; }));
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack s = player.getItemInHand(hand);
            if (level.isClientSide() || !(player instanceof ServerPlayer p) || !ItemB.tag(s).getBooleanOr(KEY_TAG, false)) return InteractionResult.PASS;
            String why = TutorialGates.open(p);
            if (why != null) { Msg.sys(p, tr(p, why, english(why))); return InteractionResult.FAIL; }
            s.shrink(1);
            Msg.sys(p, Msg.t(tr(p, "Dein Tutorial-Gate ist offen. Geh hinein!", "Your tutorial gate is open. Walk in!"), ChatFormatting.AQUA));
            return InteractionResult.SUCCESS;
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer p = h.player;
            Tasks.later(60, () -> { if (!p.hasDisconnected()) onJoin(p); });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            ServerBossEvent b = BARS.remove(h.player.getUUID());
            if (b != null) b.removeAllPlayers();
            HINTED.remove(h.player.getUUID());
            ADVANCING.remove(h.player.getUUID());
        });
        Tasks.repeat(20, 20, s -> {
            for (UUID id : new ArrayList<>(BARS.keySet())) {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) poll(p);
            }
            return true;
        });
    }

    private static boolean active(PlayerData d) { return d.awakened && !d.tutOff && d.tut >= 0 && d.tut < STEPS.size(); }

    private static void onJoin(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened) return;
        if (active(d)) { show(p, false); return; }
        if (d.tut == -1 && !d.tutOffered) offer(p);
    }

    /** Einmaliges Angebot (beim Erwachen oder beim ersten Betreten danach). */
    private static void offer(ServerPlayer p) {
        PlayerData d = Store.get(p);
        d.tutOffered = true;
        Store.save(p.getUUID());
        boolean en = Lang.english(p);
        int[] n = {0};
        Tasks.repeat(20, 20, s -> {
            if (p.hasDisconnected() || n[0]++ > 120) return false;
            if (!p.connection.hasClientLoaded() || p.containerMenu != p.inventoryMenu) return true;
            CommonDialogData c = data(en ? "Tutorial" : "Tutorial", List.of(
                    line(en ? "Do you want a short tutorial?" : "Möchtest du ein kurzes Tutorial?", ChatFormatting.WHITE, true),
                    line(en ? "Step by step through everything: stats, skills, your own tutorial gate, loot, forge, enchanting, pets and more."
                            : "Schritt für Schritt durch alles: Werte, Fähigkeiten, dein eigenes Tutorial-Gate, Beute, Schmiede, Verzaubern, Wesen und mehr.", ChatFormatting.GRAY, false),
                    line(en ? "Every step gives EXP. Later: /tutorial and /handbuch." : "Jeder Schritt gibt EXP. Später: /tutorial und /handbuch.", ChatFormatting.DARK_GRAY, false)));
            p.openDialog(Holder.direct(new ConfirmationDialog(c, button(en ? "Yes, show me" : "Ja, zeig es mir", ChatFormatting.GREEN, "start"), button(en ? "Later" : "Später", ChatFormatting.GRAY, "later"))));
            return false;
        });
    }

    /** /tutorial und Kachel: starten, fortsetzen oder den Schritt nochmal zeigen. */
    public static void command(ServerPlayer p) {
        PlayerData d = Store.get(p);
        p.closeContainer();
        if (!d.awakened) { Msg.sys(p, tr(p, "Starte zuerst dein 2nd Life (/status).", "Start your 2nd Life first (/status).")); return; }
        if (d.tut < 0) { begin(p, 0); return; }
        if (d.tut >= STEPS.size()) {
            Msg.sys(p, Msg.t(tr(p, "Du hast das Tutorial schon geschafft. ", "You already finished the tutorial. "), ChatFormatting.GREEN)
                    .append(link(tr(p, "[Nochmal]", "[Again]"), "/tutorial neu", ChatFormatting.AQUA))
                    .append(" ").append(link(tr(p, "[Handbuch]", "[Handbook]"), "/handbuch", ChatFormatting.YELLOW)));
            return;
        }
        if (d.tutOff) { d.tutOff = false; Store.save(p.getUUID()); }
        Step s = STEPS.get(d.tut);
        if (s.id.equals("GATE") && TutorialGates.of(p) == null && !hasKey(p)) {
            Mat.give(p, key());
            Msg.sys(p, tr(p, "Hier ist ein neuer Tutorial-Schlüssel.", "Here is a new tutorial key."));
        }
        show(p, true);
    }

    private static void begin(ServerPlayer p, int step) {
        PlayerData d = Store.get(p);
        if (!d.awakened) { Msg.sys(p, tr(p, "Starte zuerst dein 2nd Life (/status).", "Start your 2nd Life first (/status).")); return; }
        d.tutOff = false;
        d.tutOffered = true;
        enter(p, step);
    }

    private static void skip(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!active(d)) { command(p); return; }
        enter(p, d.tut + 1);
    }

    private static void stop(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (d.tut < 0 || d.tut >= STEPS.size()) { Msg.sys(p, tr(p, "Es läuft kein Tutorial.", "No tutorial is running.")); return; }
        d.tutOff = true;
        Store.save(p.getUUID());
        hideBar(p);
        Msg.sys(p, Msg.t(tr(p, "Tutorial pausiert. Weiter geht es mit ", "Tutorial paused. Continue with "), ChatFormatting.GRAY).append(link("/tutorial", "/tutorial", ChatFormatting.AQUA)));
    }

    // ------------------------------------------------------------------ Ablauf

    /** Schritt i beginnen (i == Anzahl: fertig). */
    private static void enter(ServerPlayer p, int i) {
        PlayerData d = Store.get(p);
        HINTED.remove(p.getUUID());
        ADVANCING.remove(p.getUUID());
        if (i >= STEPS.size()) { finish(p); return; }
        d.tut = i;
        Step s = STEPS.get(i);
        if (s.id.equals("RUNDGANG")) d.tutSeen.retainAll(Set.of(TOUR));
        if (s.base != null) d.tutBase = s.base.applyAsLong(p);
        if (s.help != null && d.tutPaid.add("help:" + s.id)) s.help.accept(p);
        if (s.base != null) d.tutBase = Math.min(d.tutBase, s.base.applyAsLong(p));
        Store.save(p.getUUID());
        show(p, true);
    }

    private static void done(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!ADVANCING.add(p.getUUID())) return;
        Step s = STEPS.get(d.tut);
        if (d.tutPaid.add(s.id)) {
            long xp = reward(d);
            Hooks.giveXp.accept(p, xp, "Tutorial");
            Msg.actionbar(p, Msg.t("✔ " + tr(p, s.de, s.en) + "  +" + xp + " EXP", ChatFormatting.GREEN, ChatFormatting.BOLD));
        } else Msg.actionbar(p, Msg.t("✔ " + tr(p, s.de, s.en), ChatFormatting.GREEN, ChatFormatting.BOLD));
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
        int next = d.tut + 1;
        Tasks.later(30, () -> { if (!p.hasDisconnected() && Store.get(p).tut == next - 1) enter(p, next); });
    }

    private static long reward(PlayerData d) {
        return Math.max(25, dev.awakened.server.system.Leveling.need(d.level) / 5);
    }

    private static void finish(ServerPlayer p) {
        PlayerData d = Store.get(p);
        d.tut = STEPS.size();
        d.tutOff = false;
        hideBar(p);
        if (d.tutPaid.add("ENDE")) {
            Hooks.giveXp.accept(p, reward(d) * 3, "Tutorial");
            Mat.give(p, Hooks.gateKey.apply(Rank.F));
        }
        Store.save(p.getUUID());
        Msg.title(p, Msg.t(tr(p, "Tutorial geschafft", "Tutorial complete"), ChatFormatting.GOLD, ChatFormatting.BOLD),
                Msg.t(tr(p, "Ein Gate-Schlüssel Rang F liegt in deinem Inventar.", "An F-rank gate key is in your inventory."), ChatFormatting.GRAY), 10, 70, 20);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        Msg.sys(p, Msg.t(tr(p, "Alles Wichtige steht jederzeit im ", "Everything important is always in the "), ChatFormatting.GRAY)
                .append(link(tr(p, "[Handbuch]", "[Handbook]"), "/handbuch", ChatFormatting.YELLOW)));
    }

    /** Hooks.ACTION: Handlungen aus dem ganzen Mod. */
    private static void act(ServerPlayer p, String what) {
        PlayerData d = Store.get(p);
        if (what.equals("awaken")) {
            if (d.tut == -1 && !d.tutOffered) Tasks.later(200, () -> { if (!p.hasDisconnected()) offer(p); });
            return;
        }
        if (!active(d)) return;
        Step s = STEPS.get(d.tut);
        if (what.startsWith("open:")) for (String t : TOUR) if (what.contains(t)) d.tutSeen.add(t);
        if (what.startsWith("tutroom:")) { if (s.id.equals("GATE")) room(p, what.substring(8)); return; }
        for (String a : s.acts) {
            boolean hit = a.startsWith("open:") ? what.startsWith("open:") && what.contains(a.substring(5)) : a.equals(what);
            if (hit) { done(p); return; }
        }
    }

    private static void poll(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!active(d)) { hideBar(p); return; }
        Step s = STEPS.get(d.tut);
        if (s.poll != null && !ADVANCING.contains(p.getUUID()) && s.poll.test(p)) done(p);
    }

    /** Schritt anzeigen: Leiste, Titel, Text mit Knoepfen, bei INTRO/WISSEN ein Dialog. */
    private static void show(ServerPlayer p, boolean loud) {
        PlayerData d = Store.get(p);
        if (!active(d)) return;
        Step s = STEPS.get(d.tut);
        boolean en = Lang.english(p);
        String name = en ? s.en : s.de;
        bar(p, d.tut, name);
        if (loud) {
            Msg.title(p, Msg.t(name, ChatFormatting.AQUA, ChatFormatting.BOLD), Msg.t("Tutorial " + (d.tut + 1) + "/" + STEPS.size(), ChatFormatting.GRAY), 8, 50, 12);
            Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.3f);
        }
        p.sendSystemMessage(Component.empty());
        p.sendSystemMessage(Msg.t("[ Tutorial " + (d.tut + 1) + "/" + STEPS.size() + " ] ", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD).append(Msg.t(name, ChatFormatting.AQUA, ChatFormatting.BOLD)));
        for (String l : en ? s.ten : s.tde) p.sendSystemMessage(Msg.t(" " + l, ChatFormatting.GRAY));
        MutableComponent row = Component.literal(" ");
        if (s.cmd != null && !s.cmd.equals("/tutorial")) row.append(link("[" + s.cmd + "]", s.cmd, ChatFormatting.GOLD)).append(" ");
        row.append(link(en ? "[Again]" : "[Nochmal]", "/tutorial", ChatFormatting.AQUA)).append(" ")
                .append(link(en ? "[Skip]" : "[Überspringen]", "/tutorial weiter", ChatFormatting.YELLOW)).append(" ")
                .append(link(en ? "[Stop]" : "[Beenden]", "/tutorial aus", ChatFormatting.RED));
        p.sendSystemMessage(row);
        if (s.id.equals("INTRO")) intro(p, en);
        else if (s.id.equals("WISSEN")) knowledge(p, en);
    }

    private static void bar(ServerPlayer p, int step, String name) {
        ServerBossEvent b = BARS.computeIfAbsent(p.getUUID(), k -> new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_20));
        b.setName(Msg.t("Tutorial " + (step + 1) + "/" + STEPS.size() + ": ", ChatFormatting.AQUA).append(Msg.t(name, ChatFormatting.WHITE)));
        b.setProgress(Math.max(0.02f, step / (float) STEPS.size()));
        if (!b.getPlayers().contains(p)) b.addPlayer(p);
    }

    private static void hideBar(ServerPlayer p) {
        ServerBossEvent b = BARS.remove(p.getUUID());
        if (b != null) b.removeAllPlayers();
    }

    /** Hinweise im Tutorial-Gate, je Raumart einmal. */
    private static void room(ServerPlayer p, String type) {
        if (!HINTED.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(type)) return;
        String[] t = switch (type) {
            case "COMBAT" -> new String[]{"Kampfraum: Die Türen schließen sich. Besiege alle Wellen, dann geht es weiter.",
                    "Combat room: the doors close. Defeat every wave, then the way opens."};
            case "SHRINE" -> new String[]{"Schrein: Stell dich auf den leuchtenden Block in der Mitte. Er gibt dir eine Truhe mit Beute.",
                    "Shrine: stand on the glowing block in the middle. It gives you a chest of loot."};
            case "PARKOUR" -> new String[]{"Sprungprüfung: Spring bis zur Truhe am Ende. Wer fällt, beginnt am Anfang des Raums.",
                    "Jump trial: jump all the way to the chest at the end. Falling sends you back to the start of the room."};
            case "TREASURE" -> new String[]{"Schatzkammer: Ein Wächter bewacht die Truhen. Besiege ihn und plündere alles.",
                    "Treasure room: a guardian watches the chests. Defeat it and loot everything."};
            case "RIDDLE" -> new String[]{"Rätsel: Vor dem Boss liegt ein Siegel. Drücke die Steine in der Reihenfolge, die an der Seitenwand gezeigt wird. Das Licht zeigt den Anfang.",
                    "Riddle: a seal guards the boss. Press the stones in the order shown on the side wall. The light marks the start."};
            case "BOSS" -> new String[]{"Boss: Weich seinen Angriffen aus und nutze deine Fähigkeit (Schleichen + F). Danach öffnet sich der Ausgang.",
                    "Boss: dodge its attacks and use your skill (sneak + F). Afterwards the exit opens."};
            default -> null;
        };
        if (t == null) return;
        Msg.sys(p, Msg.t(tr(p, t[0], t[1]), ChatFormatting.AQUA));
        Msg.privateSound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7f, 1.4f);
    }

    // ------------------------------------------------------------------ Hilfen

    private static long stats(PlayerData d) { return (long) d.str + d.agi + d.vit + d.intel + d.sense; }

    private static boolean wearsGear(ServerPlayer p) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
            if (GearData.is(p.getItemBySlot(s))) return true;
        return false;
    }

    static ItemStack key() {
        return ItemB.of(Items.ECHO_SHARD)
                .name(Msg.t("Tutorial-Schlüssel", ChatFormatting.GREEN, ChatFormatting.BOLD))
                .lore("Rechtsklick in der Oberwelt öffnet", ChatFormatting.GRAY)
                .lore("dein eigenes Tutorial-Gate.", ChatFormatting.GRAY)
                .glow()
                .data(t -> t.putBoolean(KEY_TAG, true))
                .build();
    }

    private static boolean hasKey(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (ItemB.tag(inv.getItem(i)).getBooleanOr(KEY_TAG, false)) return true;
        return false;
    }

    private static void giveKey(ServerPlayer p) {
        if (TutorialGates.of(p) == null && !hasKey(p)) Mat.give(p, key());
    }

    /** Paket in der Abholkiste: ein Teil, passende Splitter, Schmiedestaub. */
    private static void givePack(ServerPlayer p) {
        List<ItemStack> pack = new ArrayList<>();
        ItemStack gear = Hooks.sureGear.roll(p, Rank.F, "GOBLIN", p.getRandom());
        if (!gear.isEmpty()) {
            pack.add(gear);
            GearItem g = GearData.read(gear);
            if (g != null && g.def().realm != null) pack.add(g.def().realm.shard.stack(6));
        }
        pack.add(Mat.SCHMIEDESTAUB.stack(12));
        Collect.add(p.getUUID(), pack);
    }

    private static void giveBook(ServerPlayer p) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        Ench pick = null;
        for (Ench e : Ench.values()) {
            if (!e.enabled() || !e.kind.matches(sword)) continue;
            if (pick == null || e.tier.ordinal() < pick.tier.ordinal()) pick = e;
        }
        Mat.give(p, sword);
        if (pick != null) Mat.give(p, EData.book(pick, 1, 100, 0));
    }

    // ------------------------------------------------------------------ Dialoge

    public static void click(ServerPlayer p, String v) {
        var server = p.level().getServer();
        server.execute(() -> {
            if (p.hasDisconnected()) return;
            PlayerData d = Store.get(p);
            switch (v) {
                case "start" -> begin(p, 0);
                case "later" -> Msg.sys(p, Msg.t(tr(p, "Kein Problem. Starte es jederzeit mit ", "No problem. Start it any time with "), ChatFormatting.GRAY).append(link("/tutorial", "/tutorial", ChatFormatting.AQUA)));
                case "go" -> { if (active(d) && STEPS.get(d.tut).id.equals("INTRO")) act(p, "tut_go"); }
                case "done" -> { if (active(d) && STEPS.get(d.tut).id.equals("WISSEN")) act(p, "tut_done"); }
                case "hb" -> handbook(p);
                default -> {
                    if (v.startsWith("hb:")) {
                        try { topic(p, Integer.parseInt(v.substring(3))); } catch (NumberFormatException ignored) {}
                    }
                }
            }
        });
    }

    private static void intro(ServerPlayer p, boolean en) {
        CommonDialogData c = data("Tutorial", List.of(
                line(en ? "Welcome, player." : "Willkommen, Spieler.", ChatFormatting.WHITE, true),
                line(en ? "This tutorial walks you through everything once: your status, stats, skills, your own tutorial gate, loot, gear, the forge, enchanting, pets, the armory and more."
                        : "Dieses Tutorial führt dich einmal durch alles: Status, Werte, Fähigkeiten, dein eigenes Tutorial-Gate, Beute, Ausrüstung, Schmiede, Verzaubern, Wesen, Rüstkammer und mehr.", ChatFormatting.GRAY, false),
                line(en ? "Each step waits until you have done it and gives you EXP. The blue bar at the top shows where you are."
                        : "Jeder Schritt wartet, bis du ihn gemacht hast, und gibt dir EXP. Die blaue Leiste oben zeigt, wo du bist.", ChatFormatting.GRAY, false),
                line(en ? "/tutorial shows the current step again, /handbuch has everything to read up on."
                        : "/tutorial zeigt den Schritt nochmal, /handbuch hat alles zum Nachlesen.", ChatFormatting.DARK_GRAY, false)));
        p.openDialog(Holder.direct(new NoticeDialog(c, button(en ? "Let's go" : "Los geht's", ChatFormatting.GREEN, "go"))));
    }

    private static void knowledge(ServerPlayer p, boolean en) {
        List<DialogBody> b = new ArrayList<>();
        b.add(line(en ? "Good to know" : "Was du noch wissen solltest", ChatFormatting.WHITE, true));
        String[][] t = {
                {"Gates öffnen sich in der Welt, von Rang F bis SSS. Je höher, desto mehr Gear Score brauchst du.", "Gates open up in the world, from rank F to SSS. The higher, the more Gear Score you need."},
                {"In echten Gates hast du nur einen Versuch. Wer fällt, ist für dieses Gate raus.", "In real gates you get one try. Fall and you are out of that gate."},
                {"Gates gibt es als Klassiker, Ketten, Endlos-Türme, Expeditionen und mehr. Lies die Ansage beim Betreten.", "Gates come as classics, chains, endless towers, expeditions and more. Read the message when you enter."},
                {"Gate-Schlüssel öffnen ein Gate nur für dich vor dir. Rechtsklick in der Oberwelt.", "Gate keys open a gate just for you. Right-click in the overworld."},
                {"Alle sieben Tage kommt der Blutmond: stärkere Gegner, ein Nachtboss, gute Beute.", "Every seven days the blood moon rises: stronger enemies, a night boss, good loot."},
                {"Ab Level 40 wartet eine versteckte Quest: der Jobwechsel zum Schattenmonarchen. Dann erhebst du besiegte Gegner als Schatten.", "At level 40 a hidden quest waits: the job change to Shadow Monarch. Then you raise defeated enemies as shadows."},
                {"Ruhm aus Gates hebt deinen Hunter-Rang. Schädel aus Gates tauschst du beim Schädelhändler.", "Fame from gates raises your hunter rank. Skulls from gates can be traded at the skull trader."},
                {"Tasten (Awakened Client): J = Status, G = Schnellaktionen, Z = Schatten an/aus. Mehr in den Steuerungs-Einstellungen.", "Keys (Awakened Client): J = status, G = quick actions, Z = shadows on/off. More in the controls settings."},
                {"Gruppen: Am Gate kannst du allein gehen, eine Gruppe gründen oder einer beitreten (/party).", "Groups: at a gate you can go alone, form a group or join one (/party)."},
        };
        for (String[] l : t) b.add(line("• " + (en ? l[1] : l[0]), ChatFormatting.GRAY, false));
        p.openDialog(Holder.direct(new NoticeDialog(data("Tutorial", b), button(en ? "Got it" : "Verstanden", ChatFormatting.GREEN, "done"))));
    }

    // ------------------------------------------------------------------ Handbuch

    /** Themen: Titel DE, Titel EN, dann Zeilen abwechselnd DE/EN. */
    private static final String[][] TOPICS = {
            {"Erste Schritte", "First steps",
                    "2nd Life startest du mit /status. Danach sammelst du EXP für Level, Wertpunkte und Ränge.", "You start your 2nd Life with /status. Then you collect EXP for levels, stat points and ranks.",
                    "Stärke = Schaden, Beweglichkeit = Tempo, Ausdauer = Leben, Intelligenz = Fähigkeiten, Wahrnehmung = Glück und Treffer.", "Strength = damage, Agility = speed, Vitality = health, Intelligence = skills, Sense = luck and crits.",
                    "Dein 2nd Life lässt sich im Hauptmenü pausieren. Pausiert ist es normales Minecraft, der Fortschritt bleibt.", "Your 2nd Life can be paused in the main menu. Paused means normal Minecraft, progress is kept."},
            {"Gates und Dungeons", "Gates and dungeons",
                    "Gates erscheinen in der Oberwelt mit Rang F bis SSS. /gates zeigt offene Gates und Wegweiser.", "Gates appear in the overworld with ranks F to SSS. /gates shows open gates and guides.",
                    "Am Gate wählst du: allein hinein, Gruppe gründen, einladen oder beitreten.", "At a gate you choose: go alone, form a group, invite or join.",
                    "Jedes Gate verlangt einen Gear Score. Darunter kannst du trotzdem hinein, aber auf eigene Gefahr.", "Every gate asks for a Gear Score. You can still enter below it, at your own risk.",
                    "Ein Versuch je Gate, ein Zeitlimit, Räume mit Wellen, Schreinen, Sprungprüfungen, Rätseln und am Ende ein Boss.", "One try per gate, a time limit, rooms with waves, shrines, jump trials, riddles and a boss at the end.",
                    "Im Gate nutzt sich Ausrüstung nicht ab. Die Rüstkammer (/ruestkammer) legt eine eigene Gate-Ausrüstung an.", "Gear does not wear down in gates. The armory (/ruestkammer) puts on a separate gate loadout."},
            {"Ausrüstung und Schmiede", "Gear and forge",
                    "Teile haben Rang, Seltenheit, Eigenschaften und eine Stufe (+). Alles zusammen ergibt den Gear Score.", "Pieces have a rank, rarity, affixes and a level (+). Together they make your Gear Score.",
                    "Schmiede (/schmiede): verstärken (+1 bis +10), aufwerten und zerlegen. Kostet Reichs-Splitter, Schmiedestaub und Stufen.", "Forge (/schmiede): upgrade (+1 to +10), reforge and salvage. Costs realm shards, forge dust and XP levels.",
                    "Ab +7 kann eine Verstärkung fehlschlagen. Splitter bekommst du im passenden Reich.", "From +7 an upgrade can fail. Shards come from the matching realm.",
                    "/aussehen ändert nur den Look deiner Rüstung, die Werte bleiben.", "/aussehen only changes the look of your armor, stats stay."},
            {"Verzaubern", "Enchanting",
                    "Bücher legst du im Inventar auf ein passendes Teil. Erfolg und Zerstörung stehen auf dem Buch.", "Drop books onto a matching item in your inventory. Success and destroy chances are on the book.",
                    "Weiße Rollen schützen vor Zerstörung, Staub erhöht den Erfolg. Alles beim Verzauberer (/verzauberer).", "White scrolls protect against destruction, dust raises success. All at the enchanter (/verzauberer).",
                    "Der Tinkerer nimmt Bücher und gibt dir Erfahrungsstufen.", "The tinkerer takes books and gives you XP levels.",
                    "Ein Item trägt höchstens 9 Verzauberungen. Lore-Orbs (10, 11, 12) vom Verzauberer heben das, einer nach dem anderen.", "An item holds at most 9 enchants. Lore orbs (10, 11, 12) from the enchanter raise that, one after another."},
            {"Fähigkeiten", "Skills",
                    "/faehigkeiten: Pfade, Plätze und Punkte. Plätze öffnen sich mit Level 1, 8, 15, 25 und 40.", "/faehigkeiten: paths, slots and points. Slots open at level 1, 8, 15, 25 and 40.",
                    "Schleichen + F löst die gewählte Fähigkeit aus.", "Sneak + F fires the selected skill."},
            {"Quests und Ziele", "Quests and goals",
                    "Jeden Tag eine tägliche Quest. Nicht geschafft heißt Strafzone.", "One daily quest every day. Missing it means the penalty zone.",
                    "Dazu Wochen-Quests, versteckte Quests, Titel, Wochenregeln (/woche), Saison (/saison) und Ranglisten (/rangliste).", "Plus weekly quests, hidden quests, titles, weekly rules (/woche), season (/saison) and rankings (/rangliste)."},
            {"Wesen", "Pets",
                    "Eier legst du per Rechtsklick in den Brutkasten. Sie schlüpfen, während du kämpfst und wanderst.", "Right-click eggs to put them in the incubator. They hatch while you fight and travel.",
                    "/pet: Wesen rufen, leveln, stärken. Ein Wesen hat auch einen Rucksack.", "/pet: call, level and strengthen pets. A pet also has a backpack."},
            {"Schattenarmee", "Shadow army",
                    "Ab Level 40 führt eine versteckte Quest zum Schattenmonarchen.", "From level 40 a hidden quest leads to the Shadow Monarch.",
                    "Besiegte Gegner erhebst du mit /arise. Im Menü (/schatten) markierst du, wen du rufst. Taste Z ruft alle markierten oder schickt sie zurück.", "Raise defeated enemies with /arise. In the menu (/schatten) you mark who to call. Key Z calls all marked shadows or sends them back."},
            {"Welt und Belohnungen", "World and rewards",
                    "Alle sieben Tage Blutmond mit Nachtboss. Beute ohne Platz landet in der Abholkiste (/collect).", "Blood moon every seven days with a night boss. Loot without room goes to the pickup chest (/collect).",
                    "Schädel tauschst du beim Schädelhändler (/haendler). Die Chronik (/chronik) zeigt deine Siege.", "Trade skulls at the skull trader (/haendler). The chronicle (/chronik) shows your victories."},
            {"Gruppen", "Groups",
                    "/party: Gruppe gründen, Leute einladen, beitreten, verlassen. Am Gate geht das auch per Menü.", "/party: form a group, invite people, join, leave. At a gate this also works from a menu.",
                    "Gruppenmitglieder siehst du oben links mit Leben und Hunger (mit Awakened Client).", "Group members show at the top left with health and hunger (with Awakened Client)."},
            {"Tasten und Befehle", "Keys and commands",
                    "J = Status, G = Schnellaktionen, Z = Schatten. Weitere Tasten in Optionen > Steuerung > Awakened Client.", "J = status, G = quick actions, Z = shadows. More keys in Options > Controls > Awakened Client.",
                    "/menu, /status, /gates, /schmiede, /verzauberer, /pet, /collect, /party, /tutorial, /handbuch.", "/menu, /status, /gates, /schmiede, /verzauberer, /pet, /collect, /party, /tutorial, /handbuch."},
    };

    public static void handbook(ServerPlayer p) {
        boolean en = Lang.english(p);
        p.closeContainer();
        List<ActionButton> bs = new ArrayList<>();
        for (int i = 0; i < TOPICS.length; i++) bs.add(button(en ? TOPICS[i][1] : TOPICS[i][0], ChatFormatting.AQUA, "hb:" + i));
        CommonDialogData c = data(en ? "Handbook" : "Handbuch", List.of(line(en ? "Pick a topic." : "Wähle ein Thema.", ChatFormatting.GRAY, false)));
        p.openDialog(Holder.direct(new MultiActionDialog(c, bs, Optional.of(new ActionButton(new CommonButtonData(Msg.t(en ? "Close" : "Schließen", ChatFormatting.RED), 120), Optional.empty())), 2)));
    }

    private static void topic(ServerPlayer p, int i) {
        if (i < 0 || i >= TOPICS.length) return;
        boolean en = Lang.english(p);
        String[] t = TOPICS[i];
        List<DialogBody> b = new ArrayList<>();
        b.add(line(en ? t[1] : t[0], ChatFormatting.WHITE, true));
        for (int k = 2; k + 1 < t.length; k += 2) b.add(line("• " + (en ? t[k + 1] : t[k]), ChatFormatting.GRAY, false));
        p.openDialog(Holder.direct(new NoticeDialog(data(en ? "Handbook" : "Handbuch", b), button(en ? "Back" : "Zurück", ChatFormatting.YELLOW, "hb"))));
    }

    // ------------------------------------------------------------------ Bausteine

    private static CommonDialogData data(String title, List<DialogBody> body) {
        return new CommonDialogData(Msg.t("[ " + title + " ]", ChatFormatting.AQUA, ChatFormatting.BOLD), Optional.empty(), true, false, DialogAction.CLOSE, body, List.of());
    }

    private static DialogBody line(String s, ChatFormatting c, boolean bold) {
        return new PlainMessage(bold ? Msg.t(s, c, ChatFormatting.BOLD) : Msg.t(s, c), 320);
    }

    private static ActionButton button(String text, ChatFormatting c, String value) {
        return new ActionButton(new CommonButtonData(Msg.t(text, c, ChatFormatting.BOLD), 150), Optional.of(new StaticAction(new ClickEvent.Custom(ID, Optional.of(StringTag.valueOf(value))))));
    }

    private static MutableComponent link(String text, String cmd, ChatFormatting c) {
        return Component.literal(text).withStyle(st -> st.withColor(c).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(cmd))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(cmd))));
    }

    static String tr(ServerPlayer p, String de, String en) { return Lang.english(p) ? en : de; }

    /** Gruende aus TutorialGates (dort deutsch). */
    private static String english(String de) {
        return switch (de) {
            case "Das Tutorial-Gate öffnet sich nur in der Oberwelt." -> "The tutorial gate only opens in the overworld.";
            case "Dein Tutorial-Gate ist schon offen. Geh hinein!" -> "Your tutorial gate is already open. Walk in!";
            case "Hier ist kein Platz. Geh ein paar Schritte ins Freie." -> "There is no room here. Walk a few steps into the open.";
            default -> de;
        };
    }
}
