package dev.awakened.server.system;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.HunterRank;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.SkillMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Das Statusfenster und seine Unterseiten (Truhen-Menues im Stil des Systems). */
public final class StatusMenu {
    private StatusMenu() {}

    private static final Map<UUID, Object[]> RELEASE_CONFIRM = new HashMap<>();

    private static MutableComponent title(String s) {
        return Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_AQUA)).append(Msg.t(s, ChatFormatting.AQUA, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_AQUA));
    }

    private static ItemStack pane(DyeColor c) {
        return ItemB.of(Items.STAINED_GLASS_PANE.pick(c)).name(Component.literal(" ")).build();
    }

    /** Rahmen: oben und unten blau, innen schwarz. */
    private static void frame(Gui g) {
        int rows = g.size() / 9;
        for (int i = 0; i < g.size(); i++) {
            int r = i / 9;
            g.set(i, pane(r == 0 || r == rows - 1 ? DyeColor.LIGHT_BLUE : DyeColor.BLACK));
        }
    }

    public static MutableComponent bar(double frac, int len, ChatFormatting full) {
        int n = (int) Math.round(Math.max(0, Math.min(1, frac)) * len);
        return Component.empty().append(Msg.t("|".repeat(n), full)).append(Msg.t("|".repeat(len - n), ChatFormatting.DARK_GRAY));
    }

    private static void click(ServerPlayer p) { Msg.privateSound(p, SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f); }
    private static void deny(ServerPlayer p) { Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.2f); }

    private static String fmt(double v) {
        String s = String.format(java.util.Locale.GERMANY, "%.2f", v);
        while (s.contains(",") && (s.endsWith("0") || s.endsWith(","))) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---------------- Einstieg ----------------

    public static void open(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened) { p.closeContainer(); SecondLife.ask(p); return; }
        Gui g = new Gui(6, title("STATUS"));
        main(g, p);
        g.open(p);
    }

    // ---------------- Erwachen ----------------

    static void awaken(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (d.awakened) return;
        d.awakened = true;
        d.started = true;
        d.asked = true;
        p.closeContainer();
        Msg.title(p, Msg.t("Du bist ein Spieler geworden", ChatFormatting.AQUA, ChatFormatting.BOLD),
                Msg.t("Willkommen, " + d.name + ".", ChatFormatting.GRAY), 15, 70, 25);
        Msg.privateSound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.6f);
        Vec3 c = p.position();
        int[] n = {0};
        Tasks.repeat(1, 2, s -> {
            n[0]++;
            Effects.ring(p.level(), c.add(0, n[0] * 0.15, 0), 1.2, ParticleTypes.END_ROD, 20);
            Effects.burst(p.level(), c.add(0, 1, 0), ParticleTypes.ENCHANT, 20, 0.6, 0.5);
            return n[0] < 16;
        });
        Msg.sys(p, "Willkommen, Spieler. Das System wird dich ab jetzt begleiten.");
        Msg.sys(p, Msg.t("Tipp: ", ChatFormatting.GRAY).append(Msg.t("Schleichen + F", ChatFormatting.WHITE)).append(Msg.t(" löst Fähigkeiten aus. /status zeigt dein Fenster.", ChatFormatting.GRAY)));
        StatEffects.apply(p);
        Titles.check(p);
        Quests.rollover(p);
        Quests.checkJobUnlock(p);
        Tasks.later(80, () -> { if (!p.isRemoved()) open(p); });
        dev.awakened.server.core.Hooks.act(p, "awaken");
    }

    // ---------------- Hauptseite ----------------

    /** Ruhm: woraus sich der Hunter-Rang ergibt und was zum naechsten fehlt. */
    private static List<Component> fame(PlayerData d, Rank r) {
        List<Component> l = new java.util.ArrayList<>();
        int s = HunterRank.score(d);
        Rank n = r.next();
        if (r != Rank.SSS) {
            l.add(bar(Math.min(1, s / (double) HunterRank.need(n)), 30, ChatFormatting.GOLD));
            l.add(Msg.t("Ruhm: " + s + " / " + HunterRank.need(n), ChatFormatting.GOLD));
            boolean ok = HunterRank.gateHave(d, n) >= HunterRank.gateNeed(n);
            l.add(Msg.t("Gates ab Stufe " + HunterRank.gateRank(n).name() + ": " + Math.min(HunterRank.gateHave(d, n), HunterRank.gateNeed(n)) + " / " + HunterRank.gateNeed(n), ok ? ChatFormatting.GREEN : ChatFormatting.RED));
        } else l.add(Msg.t("Ruhm: " + s, ChatFormatting.GOLD));
        l.add(Component.empty());
        row(l, "Gates", HunterRank.gates(d));
        row(l, "Level", HunterRank.level(d));
        row(l, "Bosse", HunterRank.bosses(d));
        row(l, "Monster", HunterRank.kills(d));
        row(l, "Quests", HunterRank.quests(d));
        row(l, "Titel, Schatten, Job", HunterRank.other(d));
        return l;
    }

    private static void row(List<Component> l, String k, int v) {
        l.add(Component.empty().append(Msg.t(k + ": ", ChatFormatting.GRAY)).append(Msg.t("+" + v, v > 0 ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
    }

    private static void main(Gui g, ServerPlayer p) {
        PlayerData d = Store.get(p);
        frame(g);
        Rank r = d.rank();
        long need = Leveling.need(d.level);
        double prog = Leveling.progress(d);
        String job = d.job == null || d.job.isEmpty() ? "Keiner" : d.job;

        ItemStack head = ItemB.of(Items.PLAYER_HEAD).name(Msg.t(d.name, ChatFormatting.WHITE, ChatFormatting.BOLD))
                .lore(Msg.t("Level: ", ChatFormatting.GRAY).append(Msg.t(String.valueOf(d.level), ChatFormatting.GOLD)))
                .lore(Msg.t("Rang: ", ChatFormatting.GRAY).append(Msg.hunter(d)))
                .lore(Msg.t("Job: ", ChatFormatting.GRAY).append(Msg.t(job, ChatFormatting.DARK_PURPLE)))
                .lore(Msg.t("Titel: ", ChatFormatting.GRAY).append(Msg.t(Titles.display(p), ChatFormatting.YELLOW)))
                .build();
        head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
        g.set(4, head);

        g.set(10, ItemB.of(Items.EXPERIENCE_BOTTLE).name(Msg.t("Level " + d.level, ChatFormatting.GOLD, ChatFormatting.BOLD))
                .lore(bar(prog, 30, ChatFormatting.GREEN))
                .lore(d.level >= SystemConfig.I.leveling.maxLevel ? Msg.t("Höchststufe erreicht", ChatFormatting.GOLD)
                        : Msg.t("EXP: " + d.xp + " / " + need + " (" + Math.round(prog * 1000) / 10.0 + " %)", ChatFormatting.GRAY))
                .build());
        g.set(11, ItemB.of(Items.BEACON).name(Component.empty().append(Msg.t("Hunter-Rang ", ChatFormatting.WHITE)).append(Msg.hunter(d)))
                .lore(fame(d, r)).build());
        g.set(12, ItemB.of(Items.WITHER_SKELETON_SKULL).name(Msg.t("Job: " + job, ChatFormatting.DARK_PURPLE))
                .lore(Quests.jobLine(d)).build());
        var sheet = dev.awakened.server.gear.GearScore.sheet(p);
        ItemB gs = ItemB.of(Items.NETHERITE_CHESTPLATE).name(Component.empty().append(Msg.t("Gear Score ", ChatFormatting.WHITE, ChatFormatting.BOLD)).append(dev.awakened.server.gear.GearScore.text(sheet.total())));
        String[] part = {"Helm", "Brustpanzer", "Beinschutz", "Schuhe", "Waffe", "Relikt oder Schild"};
        for (int i = 0; i < 6; i++) gs.lore(Component.empty().append(Msg.t(part[i] + ": ", ChatFormatting.GRAY)).append(sheet.slots()[i] == 0 ? Msg.t("leer", ChatFormatting.DARK_GRAY) : dev.awakened.server.gear.GearScore.text(sheet.slots()[i])));
        gs.blank();
        Rank top = Rank.F;
        for (Rank k : Rank.values()) if (sheet.total() >= dev.awakened.server.gear.GearScore.need(k)) top = k;
        gs.lore(Component.empty().append(Msg.t("Gates bis Stufe ", ChatFormatting.GRAY)).append(Msg.rank(top)));
        if (top != Rank.SSS) gs.lore(Msg.t("Stufe " + top.next().name() + " ab Gear Score " + dev.awakened.server.gear.GearScore.need(top.next()), ChatFormatting.DARK_GRAY));
        g.set(13, gs.build());
        g.set(14, ItemB.of(Items.NAME_TAG).name(Msg.t("Titel: " + Titles.display(p), ChatFormatting.YELLOW))
                .lore(Titles.active(p) == null ? "Kein Titel angelegt." : Titles.active(p).bonusText()).blank()
                .lore("Klick: Titel wählen", ChatFormatting.DARK_GRAY).build(), c -> { click(c.player()); titles(c.player()); });
        double max = StatEffects.maxMana(p);
        g.set(15, ItemB.of(Items.LAPIS_LAZULI).name(Msg.t("Mana " + (int) d.mana + " / " + (int) max, ChatFormatting.AQUA))
                .lore(bar(d.mana / Math.max(1, max), 30, ChatFormatting.BLUE))
                .lore("Regeneration: " + fmt(StatEffects.manaRegen(p)) + " pro Sekunde").build());
        g.set(16, ItemB.of(Items.GOLDEN_APPLE).name(Msg.t("Leben " + (int) Math.ceil(p.getHealth()) + " / " + (int) p.getMaxHealth(), ChatFormatting.RED))
                .lore("Rüstung: " + p.getArmorValue())
                .lore("Kritische Treffer: " + Math.round(StatEffects.critChance(p) * 1000) / 10.0 + " %").build());

        SystemConfig.Stats c = SystemConfig.I.stats;
        stat(g, p, 20, "str", "Stärke", Items.DIAMOND_SWORD, ChatFormatting.RED,
                "+" + fmt(Math.min(c.strCap, d.str * c.strDamage)) + " Angriffsschaden");
        stat(g, p, 21, "agi", "Beweglichkeit", Items.FEATHER, ChatFormatting.GREEN,
                "+" + Math.round(Math.min(c.agiSpeedCap, d.agi * c.agiSpeed) * 100) + " % Tempo, +" + Math.round(Math.min(c.agiAttackSpeedCap, d.agi * c.agiAttackSpeed) * 100) + " % Angriffstempo");
        stat(g, p, 22, "vit", "Ausdauer", Items.GOLDEN_APPLE, ChatFormatting.GOLD,
                "+" + fmt(Math.min(c.vitHealthCap, d.vit * c.vitHealth) / 2) + " Herzen, +" + fmt(Math.min(c.vitToughnessCap, d.vit * c.vitToughness)) + " Rüstungshärte");
        stat(g, p, 23, "int", "Intelligenz", Items.BOOK, ChatFormatting.AQUA,
                (int) max + " Mana, " + fmt(StatEffects.manaRegen(p)) + "/s Regeneration");
        stat(g, p, 24, "sense", "Wahrnehmung", Items.SPYGLASS, ChatFormatting.LIGHT_PURPLE,
                "+" + fmt(Math.min(c.senseLuckCap, d.sense * c.senseLuck)) + " Glück, " + Math.round(StatEffects.critChance(p) * 1000) / 10.0 + " % Krit");

        g.set(29, ItemB.of(Items.SKELETON_SKULL).name("Kills", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore("Monster: " + d.kills).lore("Bosse: " + d.bossKills)
                .lore("Schatten: " + d.shadows.size()).build());
        g.set(31, ItemB.of(Items.NETHER_STAR).count(Math.max(1, d.points))
                .name(Msg.t("Verfügbare Punkte: " + d.points, d.points > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD))
                .lore("Klicke auf einen Wert, um Punkte zu verteilen.").lore("Linksklick +1, Shift-Klick +5", ChatFormatting.DARK_GRAY)
                .build());
        ItemB dun = ItemB.of(Items.FILLED_MAP).name("Dungeons: " + d.dungeons, ChatFormatting.WHITE, ChatFormatting.BOLD);
        for (Rank rk : Rank.values()) {
            int n = d.clears.getOrDefault(rk.name(), 0);
            if (n > 0) dun.lore(Component.empty().append(Msg.rank(rk)).append(Msg.t(" " + n, ChatFormatting.GRAY)));
        }
        if (d.clears.isEmpty()) dun.lore("Noch keine Gates geschafft.");
        dun.lore("Gefallen: " + d.deathsInDungeons, ChatFormatting.DARK_GRAY);
        g.set(33, dun.build());

        g.set(45, ItemB.of(Items.WRITABLE_BOOK).name("Quests", ChatFormatting.AQUA, ChatFormatting.BOLD)
                .lore(d.dailyRewarded ? Msg.t("Daily erledigt", ChatFormatting.GREEN) : Msg.t("Daily offen", ChatFormatting.RED))
                .build(), cl -> { click(cl.player()); quests(cl.player()); });
        g.set(46, ItemB.of(Items.BLAZE_POWDER).name("Fähigkeiten", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Auf F: " + SkillMenu.name(SysData.get(p).skillOnF)).build(),
                cl -> { click(cl.player()); skills(cl.player()); });
        g.set(47, ItemB.of(Items.ECHO_SHARD).name("Schattenarmee", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .lore(Shadows.monarch(p) ? Msg.t(d.shadows.size() + " Schatten", ChatFormatting.GRAY) : Msg.t("Gesperrt", ChatFormatting.DARK_GRAY)).build(),
                cl -> { click(cl.player()); shadows(cl.player()); });
        g.set(48, ItemB.of(Items.NAME_TAG).name("Titel", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore(SysData.get(p).titles.size() + " / " + Titles.ALL.size() + " freigeschaltet").build(),
                cl -> { click(cl.player()); titles(cl.player()); });
        g.set(50, ItemB.of(Items.TURTLE_EGG).name("Wesen", ChatFormatting.GREEN, ChatFormatting.BOLD).lore("Deine kleinen Begleiter").build(), cl -> { click(cl.player()); dev.awakened.server.core.Hooks.openPets.accept(cl.player()); });
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), cl -> cl.player().closeContainer());
        g.set(51, ItemB.of(Items.COMPASS).name("Actionbar: " + (d.hud ? "an" : "aus"), d.hud ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                .lore("Mana und Abklingzeiten über der Hotbar.").build(), cl -> {
                    d.hud = !d.hud; click(cl.player()); main(g, cl.player());
                });
        SysData s = SysData.get(p);
        g.set(52, ItemB.of(Items.PAPER).name("Seitenleiste: " + (s.board ? "an" : "aus"), s.board ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                .lore("Werte am rechten Bildschirmrand.").build(), cl -> {
                    s.board = !s.board; click(cl.player()); main(g, cl.player());
                });
        g.set(40, SecondLife.tile(d).build(), cl -> { click(cl.player()); cl.player().closeContainer(); SecondLife.ask(cl.player()); });
        g.set(53, ItemB.of(Items.KNOWLEDGE_BOOK).name("Hilfe", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore("Schleichen + F: Fähigkeit auslösen")
                .lore("/faehigkeiten: Baum und Belegung")
                .lore("/skill <name>: Fähigkeit per Befehl")
                .lore("/arise: Schattenextraktion")
                .lore("/system hud: Seitenleiste an/aus")
                .blank().lore("EXP aus Monstern, Erzen, Quests,", ChatFormatting.DARK_GRAY)
                .lore("Dungeons und Bossen.", ChatFormatting.DARK_GRAY).build());
    }

    private static void stat(Gui g, ServerPlayer p, int slot, String key, String name, Item icon, ChatFormatting color, String effect) {
        PlayerData d = Store.get(p);
        ItemB b = ItemB.of(icon).name(Msg.t(name + ": " + d.stat(key), color, ChatFormatting.BOLD))
                .lore(Msg.t(effect, ChatFormatting.GRAY)).blank();
        if (d.points > 0) b.lore("Linksklick: +1   Shift-Klick: +5", ChatFormatting.AQUA).glow();
        else b.lore("Keine freien Punkte", ChatFormatting.DARK_GRAY);
        g.set(slot, b.build(), c -> {
            PlayerData dd = Store.get(c.player());
            int n = Math.min(dd.points, c.shift() ? 5 : 1);
            if (n <= 0) { deny(c.player()); return; }
            dd.points -= n;
            dd.addStat(key, n);
            StatEffects.apply(c.player());
            Msg.privateSound(c.player(), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
            main(g, c.player());
        });
    }

    // ---------------- Quests ----------------

    public static void quests(ServerPlayer p) {
        Gui g = new Gui(6, title("QUESTS"));
        PlayerData d = Store.get(p);
        frame(g);
        int done = 0;
        for (var q : d.daily) if (q.done()) done++;
        g.set(4, ItemB.of(Items.CLOCK).name(Msg.t("Tägliche Quest: " + Quests.DAILY_NAME, ChatFormatting.AQUA, ChatFormatting.BOLD))
                .lore(Msg.t("Fortschritt: " + done + "/" + d.daily.size(), done == d.daily.size() ? ChatFormatting.GREEN : ChatFormatting.WHITE))
                .lore("Neuer Tag in " + Quests.untilReset())
                .lore("Serie: " + d.dailyStreak + " Tage")
                .blank()
                .lore(Msg.t(d.dailyRewarded ? "Belohnung erhalten." : "Warnung: Wer die Quest nicht erfüllt,", d.dailyRewarded ? ChatFormatting.GREEN : ChatFormatting.RED))
                .lore(d.dailyRewarded ? Msg.t("", ChatFormatting.GRAY) : Msg.t("wird bestraft.", ChatFormatting.RED))
                .build());
        int[] dailySlots = {10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < Math.min(d.daily.size(), dailySlots.length); i++) {
            PlayerData.Quest q = d.daily.get(i);
            g.set(dailySlots[i], questItem(q));
        }
        g.set(22, ItemB.of(Items.GOLDEN_APPLE).name("Wöchentliche Quests", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore(d.weeklyRewarded ? Msg.t("Belohnung erhalten.", ChatFormatting.GREEN) : Msg.t("Große Belohnung bei Abschluss aller drei.", ChatFormatting.GRAY)).build());
        int[] weeklySlots = {29, 31, 33};
        for (int i = 0; i < Math.min(d.weekly.size(), weeklySlots.length); i++) g.set(weeklySlots[i], questItem(d.weekly.get(i)));

        int step = Quests.jobStep(d);
        ItemB job = ItemB.of(step >= 4 ? Items.WITHER_SKELETON_SKULL : Items.ECHO_SHARD)
                .name(Msg.t("Versteckte Quest: Jobwechsel", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD))
                .lore(Quests.jobLine(d));
        if (step == 1) job.lore("Bosse: " + d.chains.getOrDefault("job_boss", 0) + "/3");
        if (step == 3) job.blank().lore("Klick: Prüfung beginnen", ChatFormatting.LIGHT_PURPLE).glow();
        g.set(40, job.build(), c -> {
            if (Quests.jobStep(Store.get(c.player())) != 3) { deny(c.player()); return; }
            c.player().closeContainer();
            Arena.startTrial(c.player());
        });
        if (d.penaltyPending) {
            g.set(8, ItemB.of(Items.REDSTONE).name("Strafe fällig", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .lore("Die Strafzone wartet auf dich.").build());
        }
        g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> { click(c.player()); open(c.player()); });
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.open(p);
    }

    private static ItemStack questItem(PlayerData.Quest q) {
        ItemB b = ItemB.of(q.done() ? Items.MAP : Items.PAPER)
                .name(Msg.t(Quests.show(q), q.done() ? ChatFormatting.GREEN : ChatFormatting.WHITE))
                .lore(bar(q.progress / (double) Math.max(1, q.goal), 20, q.done() ? ChatFormatting.GREEN : ChatFormatting.AQUA));
        if (q.done()) b.lore("Erledigt", ChatFormatting.GREEN).glow();
        return b.build();
    }

    // ---------------- Faehigkeiten ----------------

    public static void skills(ServerPlayer p) { SkillMenu.open(p); }

    // ---------------- Schattenarmee ----------------

    public static void shadows(ServerPlayer p) {
        Gui g = new Gui(6, title("SCHATTENARMEE"));
        renderShadows(g, p);
        g.open(p);
    }

    private static void renderShadows(Gui g, ServerPlayer p) {
        frame(g);
        PlayerData d = Store.get(p);
        g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> { click(c.player()); open(c.player()); });
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        if (!Shadows.monarch(p)) {
            g.set(22, ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY)).name("Gesperrt", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                    .lore("Nur ein Schattenmonarch befehligt Schatten.")
                    .lore(Quests.jobLine(d)).build());
            return;
        }
        g.set(4, ItemB.of(Items.WITHER_SKELETON_SKULL).name("Schattenarmee", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .lore("Schatten: " + d.shadows.size() + " / " + SystemConfig.I.shadows.maxStored)
                .lore("Gerufen: " + Shadows.active(p).size() + " / " + Shadows.summonCap(p))
                .lore("Mana: " + (int) d.mana, ChatFormatting.BLUE).build());
        g.set(2, ItemB.of(Items.SOUL_TORCH).name("Alle rufen", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD).build(), c -> {
            Shadows.summonAll(c.player()); click(c.player()); renderShadows(g, c.player());
        });
        g.set(6, ItemB.of(Items.INK_SAC).name("Alle zurücknehmen", ChatFormatting.GRAY, ChatFormatting.BOLD).build(), c -> {
            Shadows.dismissAll(c.player()); click(c.player()); renderShadows(g, c.player());
        });
        int marked = Shadows.marked(p);
        g.set(3, ItemB.of(Items.SOUL_LANTERN).name("Markierte rufen (" + marked + ")", ChatFormatting.AQUA, ChatFormatting.BOLD)
                .lore("Rechtsklick auf Schatten markiert sie.")
                .lore("Taste Z ruft auch nur die markierten.", ChatFormatting.DARK_GRAY).build(), c -> {
            if (Shadows.marked(c.player()) == 0) Msg.actionbar(c.player(), Msg.t("Markiere zuerst Schatten mit Rechtsklick.", ChatFormatting.YELLOW));
            else Shadows.summonMarked(c.player());
            click(c.player()); renderShadows(g, c.player());
        });
        g.set(5, ItemB.of(Items.PAPER).name(marked > 0 ? "Markierung aufheben" : "Alle markieren", ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore(marked > 0 ? "Danach ruft Z wieder alle." : "Jeder Schatten wird markiert.", ChatFormatting.DARK_GRAY).build(), c -> {
            boolean set = Shadows.marked(c.player()) == 0;
            for (PlayerData.Shadow s : Store.get(c.player()).shadows) s.marked = set;
            click(c.player()); renderShadows(g, c.player());
        });
        for (int i = 0; i < Math.min(36, d.shadows.size()); i++) {
            PlayerData.Shadow sh = d.shadows.get(i);
            Rank r = Rank.parse(sh.rank, Rank.F);
            boolean on = Shadows.isSummoned(p, sh);
            ItemB b = ItemB.of(r.ordinal() >= Rank.A.ordinal() ? Items.WITHER_SKELETON_SKULL : Items.SKELETON_SKULL)
                    .name(Component.empty().append(Msg.t(sh.name + " ", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)).append(Msg.rank(r)))
                    .lore("Stufe " + sh.level)
                    .lore(on ? Msg.t("Gerufen", ChatFormatting.GREEN) : Msg.t("Ruht im Schatten", ChatFormatting.DARK_GRAY))
                    .lore(sh.marked ? Msg.t("★ Markiert", ChatFormatting.AQUA) : Msg.t("Nicht markiert", ChatFormatting.DARK_GRAY))
                    .blank()
                    .lore(on ? "Klick: zurücknehmen" : "Klick: rufen (" + (SystemConfig.I.shadows.summonManaBase + r.ordinal() * 2) + " Mana)", ChatFormatting.YELLOW)
                    .lore("Rechtsklick: markieren an/aus", ChatFormatting.AQUA)
                    .lore("Shift-Klick zweimal: freilassen", ChatFormatting.DARK_GRAY);
            if (on || sh.marked) b.glow();
            g.set(9 + i, b.build(), c -> {
                ServerPlayer pl = c.player();
                if (c.right() && !c.shift()) {
                    sh.marked = !sh.marked;
                    click(pl);
                } else if (c.shift()) {
                    Object[] conf = RELEASE_CONFIRM.get(pl.getUUID());
                    if (conf != null && conf[0] == sh && (long) conf[1] > Tasks.tick) {
                        RELEASE_CONFIRM.remove(pl.getUUID());
                        Shadows.release(pl, sh);
                    } else {
                        RELEASE_CONFIRM.put(pl.getUUID(), new Object[]{sh, Tasks.tick + 60});
                        Msg.actionbar(pl, Msg.t("Nochmal Shift-Klick, um " + sh.name + " freizulassen", ChatFormatting.RED));
                    }
                } else if (Shadows.isSummoned(pl, sh)) {
                    Shadows.dismiss(pl, sh);
                    click(pl);
                } else {
                    Shadows.summon(pl, sh);
                    click(pl);
                }
                renderShadows(g, pl);
            });
        }
    }

    // ---------------- Titel ----------------

    public static void titles(ServerPlayer p) {
        Gui g = new Gui(5, title("TITEL"));
        renderTitles(g, p);
        g.open(p);
    }

    private static void renderTitles(Gui g, ServerPlayer p) {
        frame(g);
        SysData s = SysData.get(p);
        PlayerData d = Store.get(p);
        g.set(4, ItemB.of(Items.NAME_TAG).name("Titel", ChatFormatting.YELLOW, ChatFormatting.BOLD)
                .lore("Ein angelegter Titel gibt einen kleinen Bonus.").lore("Aktiv: " + Titles.display(p)).build());
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        int i = 0;
        for (Titles.Title t : Titles.ALL.values()) {
            if (i >= slots.length) break;
            boolean has = s.titles.contains(t.id());
            boolean act = t.id().equals(d.title);
            ItemB b;
            if (has) {
                b = ItemB.of(Items.NAME_TAG).name(Msg.t("[" + t.name() + "]", t.color(), ChatFormatting.BOLD))
                        .lore(t.how()).lore(Msg.t("Bonus: " + t.bonusText(), ChatFormatting.AQUA)).blank()
                        .lore(act ? Msg.t("Angelegt (Klick: ablegen)", ChatFormatting.GREEN) : Msg.t("Klick: anlegen", ChatFormatting.YELLOW));
                if (act) b.glow();
            } else {
                b = ItemB.of(Items.DYE.pick(DyeColor.GRAY)).name("???", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                        .lore(t.how()).lore(Msg.t("Bonus: " + t.bonusText(), ChatFormatting.DARK_GRAY));
            }
            g.set(slots[i++], b.build(), c -> {
                if (!SysData.get(c.player()).titles.contains(t.id())) { deny(c.player()); return; }
                Titles.equip(c.player(), t.id());
                click(c.player());
                renderTitles(g, c.player());
            });
        }
        g.set(36, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> { click(c.player()); open(c.player()); });
        g.set(40, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
    }
}
