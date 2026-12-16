package dev.awakened.server.system;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Dailies ("Vorbereitung, um stark zu werden"), Strafzone, Weeklies und die
 * Questkette des Jobwechsels zum Schattenmonarchen.
 */
public final class Quests {
    private Quests() {}

    public static final String MONARCH = "Schattenmonarch";
    public static final String DAILY_NAME = "Vorbereitung, um stark zu werden";
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static List<Item> foods;

    // ---------------- Zeit ----------------

    private static ZonedDateTime shifted() {
        return ZonedDateTime.now(BERLIN).minusHours(Cfg.I.system.dailyResetHour);
    }

    public static String dayKey() { return shifted().toLocalDate().toString(); }

    public static String weekKey() {
        LocalDate d = shifted().toLocalDate();
        return d.get(IsoFields.WEEK_BASED_YEAR) + "-W" + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /** Text wie "5 h 12 min" bis zum naechsten Tageswechsel. */
    public static String untilReset() {
        ZonedDateTime now = ZonedDateTime.now(BERLIN);
        ZonedDateTime next = shifted().toLocalDate().plusDays(1).atStartOfDay(BERLIN).plusHours(Cfg.I.system.dailyResetHour);
        Duration left = Duration.between(now, next);
        if (left.isNegative()) left = Duration.ZERO;
        return left.toHours() + " h " + left.toMinutesPart() + " min";
    }

    // ---------------- Erzeugen ----------------

    private static String label(String id) {
        return switch (id) {
            case "jump" -> "Sprünge";
            case "sneak" -> "Mal schleichen";
            case "hit" -> "Treffer austeilen";
            case "walk" -> "Meter laufen";
            case "kill" -> "Monster besiegen";
            case "ore" -> "Erze abbauen";
            case "fish" -> "Fische fangen";
            case "eat" -> "Mahlzeiten essen";
            case "dungeon_c" -> "Dungeons ab Rang C schaffen";
            case "bloodmoon" -> "Blutmond überleben";
            case "boss" -> "Bosse besiegen";
            case "daily" -> "Dailies abschließen";
            case "elite" -> "Elite-Monster besiegen";
            case "kill_big" -> "Monster besiegen";
            default -> id;
        };
    }

    private static void newDaily(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SystemConfig.Quests c = SystemConfig.I.quests;
        d.daily = new ArrayList<>();
        d.daily.add(new PlayerData.Quest("jump", label("jump"), c.jumps));
        d.daily.add(new PlayerData.Quest("sneak", label("sneak"), c.sneaks));
        d.daily.add(new PlayerData.Quest("hit", label("hit"), c.hits));
        d.daily.add(new PlayerData.Quest("walk", label("walk"), c.meters));
        int r = d.rank().ordinal();
        List<PlayerData.Quest> pool = new ArrayList<>(List.of(
                new PlayerData.Quest("kill", label("kill"), 20 + r * 5),
                new PlayerData.Quest("ore", label("ore"), 16),
                new PlayerData.Quest("fish", label("fish"), 5),
                new PlayerData.Quest("eat", label("eat"), 10)));
        Collections.shuffle(pool, new java.util.Random(p.getRandom().nextLong()));
        for (int i = 0; i < Math.min(c.randomCount, pool.size()); i++) d.daily.add(pool.get(i));
        d.dailyRewarded = false;
    }

    private static void newWeekly(ServerPlayer p) {
        PlayerData d = Store.get(p);
        List<PlayerData.Quest> pool = new ArrayList<>(List.of(
                new PlayerData.Quest("dungeon_c", label("dungeon_c"), 3),
                new PlayerData.Quest("boss", label("boss"), 2),
                new PlayerData.Quest("daily", label("daily"), 5),
                new PlayerData.Quest("elite", label("elite"), 15),
                new PlayerData.Quest("kill_big", label("kill_big"), 500)));
        if (Cfg.I.bloodMoon.enabled) pool.add(new PlayerData.Quest("bloodmoon", label("bloodmoon"), 1));
        Collections.shuffle(pool, new java.util.Random(p.getRandom().nextLong()));
        d.weekly = new ArrayList<>(pool.subList(0, 3));
        d.weeklyRewarded = false;
    }

    /** Admin: neue Daily fuer heute, keine Strafe. */
    public static void resetDaily(ServerPlayer p) {
        PlayerData d = Store.get(p);
        d.penaltyPending = false;
        d.dailyDay = dayKey();
        newDaily(p);
        Msg.sys(p, Msg.t("Deine tägliche Quest wurde neu erzeugt.", ChatFormatting.WHITE));
    }

    /** Admin: alle Ziele der Daily erfuellen. */
    public static void completeDaily(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (d.dailyRewarded) return;
        for (PlayerData.Quest q : d.daily) if (!q.done()) progress(p, q.id, q.goal - q.progress);
    }

    // ---------------- Takt ----------------

    /** Alle 20 Ticks pro Spieler: Tageswechsel, Strafzone, Statistik. */
    public static void second(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SysData s = SysData.get(p);
        if (!d.awakened) return;
        if (Tasks.tick % 400 == 0 || d.dailyDay.isEmpty()) rollover(p);
        if (d.autoDaily && !d.dailyRewarded && Tasks.tick % 100 == 0) completeDaily(p);
        pollStats(p, d, s);
        penaltyCountdown(p, d, s);
    }

    /** Neuer Tag oder neue Woche? */
    public static void rollover(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened) return;
        String today = dayKey();
        if (!today.equals(d.dailyDay)) {
            if (!d.dailyDay.isEmpty() && !d.dailyRewarded) {
                d.dailyStreak = 0;
                if (Cfg.I.system.penaltyZone) {
                    d.penaltyPending = true;
                    Msg.sys(p, Msg.t("Die tägliche Quest wurde nicht abgeschlossen. ", ChatFormatting.RED)
                            .append(Msg.t("Strafe: Strafzone.", ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                }
            } else if (!d.dailyDay.isEmpty()) {
                // Serie nur bei lueckenlosen Tagen.
                try {
                    if (!LocalDate.parse(d.dailyDay).plusDays(1).toString().equals(today)) d.dailyStreak = 0;
                } catch (Exception e) { d.dailyStreak = 0; }
            }
            d.dailyDay = today;
            newDaily(p);
            Msg.sys(p, Msg.t("Tägliche Quest eingetroffen: ", ChatFormatting.WHITE).append(Msg.t(DAILY_NAME, ChatFormatting.AQUA, ChatFormatting.BOLD))
                    .append(Msg.t(" (/status)", ChatFormatting.GRAY)));
            Msg.privateSound(p, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.6f);
        }
        String week = weekKey();
        if (!week.equals(d.weeklyWeek)) {
            d.weeklyWeek = week;
            newWeekly(p);
            Msg.sys(p, Msg.t("Wöchentliche Quests eingetroffen.", ChatFormatting.WHITE).append(Msg.t(" (/status)", ChatFormatting.GRAY)));
        }
    }

    private static void penaltyCountdown(ServerPlayer p, PlayerData d, SysData s) {
        if (!d.penaltyPending || !Cfg.I.system.penaltyZone || Arena.inArena(p)) { s.penaltyWarnAt = -1; return; }
        boolean blocked = Instances.inInstance(p) || p.level().dimension() == Instances.DUNGEON || p.isSpectator() || p.isCreative() || p.isSleeping();
        if (blocked) { s.penaltyWarnAt = -1; return; }
        if (s.penaltyWarnAt < 0) {
            s.penaltyWarnAt = Tasks.tick + SystemConfig.I.penalty.warnSeconds * 20L;
            Msg.sys(p, Msg.t("Warnung: Du wirst in die Strafzone gebracht.", ChatFormatting.RED, ChatFormatting.BOLD));
        }
        long left = (s.penaltyWarnAt - Tasks.tick + 19) / 20;
        if (left > 0) {
            Msg.title(p, Msg.t("WARNUNG", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Msg.t("Strafzone in " + left + " s", ChatFormatting.RED), 0, 25, 5);
            Msg.privateSound(p, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.5f);
            return;
        }
        s.penaltyWarnAt = -1;
        Arena.startPenalty(p);
    }

    private static int stat(ServerPlayer p, net.minecraft.stats.Stat<?> st) { return p.getStats().getValue(st); }

    private static List<Item> foods() {
        if (foods == null) {
            foods = new ArrayList<>();
            for (Item i : BuiltInRegistries.ITEM) {
                try { if (i.components().has(DataComponents.FOOD)) foods.add(i); } catch (Exception ignored) {}
            }
        }
        return foods;
    }

    private static int delta(SysData s, String key, int now) {
        Integer last = s.lastStat.put(key, now);
        return last == null ? 0 : Math.max(0, now - last);
    }

    private static void pollStats(ServerPlayer p, PlayerData d, SysData s) {
        int j = delta(s, "jump", stat(p, Stats.CUSTOM.get(Stats.JUMP)));
        if (j > 0) progress(p, "jump", j);
        int cm = stat(p, Stats.CUSTOM.get(Stats.WALK_ONE_CM)) + stat(p, Stats.CUSTOM.get(Stats.SPRINT_ONE_CM))
                + stat(p, Stats.CUSTOM.get(Stats.CROUCH_ONE_CM)) + stat(p, Stats.CUSTOM.get(Stats.SWIM_ONE_CM))
                + stat(p, Stats.CUSTOM.get(Stats.WALK_UNDER_WATER_ONE_CM)) + stat(p, Stats.CUSTOM.get(Stats.WALK_ON_WATER_ONE_CM));
        s.walkCm += delta(s, "walk", cm);
        if (s.walkCm >= 100) {
            progress(p, "walk", s.walkCm / 100);
            s.walkCm %= 100;
        }
        int f = delta(s, "fish", stat(p, Stats.CUSTOM.get(Stats.FISH_CAUGHT)));
        if (f > 0) progress(p, "fish", f);
        if (Tasks.tick % 60 == 0 || !s.lastStat.containsKey("eat")) {
            int eaten = 0;
            for (Item i : foods()) eaten += stat(p, Stats.ITEM_USED.get(i));
            int e = delta(s, "eat", eaten);
            if (e > 0) progress(p, "eat", e);
        }
    }

    // ---------------- Fortschritt ----------------

    /** Fortschritt fuer Daily- und Weekly-Ziele mit dieser Id. */
    public static void progress(ServerPlayer p, String id, int n) {
        PlayerData d = Store.get(p);
        if (!d.awakened || n <= 0) return;
        boolean any = false;
        if (!d.dailyRewarded) {
            for (PlayerData.Quest q : d.daily) {
                if (!q.id.equals(id) || q.done()) continue;
                q.progress = Math.min(q.goal, q.progress + n);
                any = true;
                if (q.done()) {
                    Msg.actionbar(p, Msg.t("Ziel erreicht: " + show(q), ChatFormatting.AQUA));
                    Msg.privateSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
                }
            }
            if (any && d.daily.stream().allMatch(PlayerData.Quest::done)) rewardDaily(p);
        }
        if (!d.weeklyRewarded) {
            boolean w = false;
            for (PlayerData.Quest q : d.weekly) {
                if (!q.id.equals(id) || q.done()) continue;
                q.progress = Math.min(q.goal, q.progress + n);
                w = true;
                if (q.done()) {
                    Msg.sys(p, Msg.t("Wöchentliches Ziel erreicht: ", ChatFormatting.AQUA).append(Msg.t(show(q), ChatFormatting.WHITE)));
                    Msg.privateSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.9f);
                }
            }
            if (w && !d.weekly.isEmpty() && d.weekly.stream().allMatch(PlayerData.Quest::done)) rewardWeekly(p);
        }
    }

    public static String show(PlayerData.Quest q) {
        if ("walk".equals(q.id)) return String.format("%.1f/%.1f km laufen", q.progress / 1000.0, q.goal / 1000.0);
        return q.progress + "/" + q.goal + " " + q.text;
    }

    private static void give(ServerPlayer p, ItemStack st) {
        if (st == null || st.isEmpty()) return;
        if (!p.getInventory().add(st)) p.drop(st, false, Prediction.SERVER_ONLY);
    }

    private static void recover(ServerPlayer p) {
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.clearFire();
        Store.get(p).mana = StatEffects.maxMana(p);
    }

    private static void rewardDaily(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SystemConfig.Quests c = SystemConfig.I.quests;
        d.dailyRewarded = true;
        d.dailyStreak++;
        int pts = c.rewardPoints + (d.dailyStreak % 7 == 0 ? 3 : 0);
        d.points += pts;
        recover(p);
        long xp = Math.round(Leveling.need(d.level) * c.rewardXpFraction * (1 + Math.min(0.5, d.dailyStreak * 0.05)));
        List<MutableComponent> lines = new ArrayList<>();
        lines.add(Msg.t("+" + pts + " Wertpunkte", ChatFormatting.AQUA));
        lines.add(Msg.t("Vollständige Erholung", ChatFormatting.GREEN));
        lines.add(Msg.t("+" + xp + " EXP", ChatFormatting.GREEN));
        Rank r = d.rank();
        if (p.getRandom().nextDouble() < c.bookChance) {
            ItemStack b = Hooks.randomBook.apply(Math.min(5, r.ordinal() / 2), p.getRandom());
            if (b != null && !b.isEmpty()) { lines.add(Msg.t("Verzauberungsbuch", ChatFormatting.LIGHT_PURPLE)); give(p, b); }
        }
        if (p.getRandom().nextDouble() < c.keyChance) {
            ItemStack k = Hooks.gateKey.apply(r);
            if (k != null && !k.isEmpty()) { lines.add(Msg.t("Gate-Schlüssel " + r.name(), ChatFormatting.GOLD)); give(p, k); }
        }
        if (d.dailyStreak % 7 == 0) lines.add(Msg.t("Serienbonus (" + d.dailyStreak + " Tage)", ChatFormatting.YELLOW));
        Msg.title(p, Msg.t("QUEST ABGESCHLOSSEN", ChatFormatting.AQUA, ChatFormatting.BOLD), Msg.t(DAILY_NAME, ChatFormatting.WHITE), 8, 50, 15);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        announce(p, DAILY_NAME, lines);
        d.dailiesDone++;
        Leveling.give(p, xp, "Daily");
        progress(p, "daily", 1);
        Titles.check(p);
    }

    private static void rewardWeekly(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SystemConfig.Quests c = SystemConfig.I.quests;
        d.weeklyRewarded = true;
        d.points += c.weeklyPoints;
        recover(p);
        long xp = Math.round(Leveling.need(d.level) * c.weeklyXpFraction);
        List<MutableComponent> lines = new ArrayList<>();
        lines.add(Msg.t("+" + c.weeklyPoints + " Wertpunkte", ChatFormatting.AQUA));
        lines.add(Msg.t("+" + xp + " EXP", ChatFormatting.GREEN));
        Rank r = d.rank();
        ItemStack b = Hooks.randomBook.apply(Math.min(5, r.ordinal() / 2 + 1), p.getRandom());
        if (b != null && !b.isEmpty()) { lines.add(Msg.t("Verzauberungsbuch", ChatFormatting.LIGHT_PURPLE)); give(p, b); }
        ItemStack k = Hooks.gateKey.apply(r.next());
        if (k != null && !k.isEmpty()) { lines.add(Msg.t("Gate-Schlüssel " + r.next().name(), ChatFormatting.GOLD)); give(p, k); }
        Msg.title(p, Msg.t("WOCHENQUEST ABGESCHLOSSEN", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Große Belohnung erhalten", ChatFormatting.WHITE), 8, 60, 15);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
        announce(p, "Wöchentliche Quests", lines);
        d.weekliesDone++;
        Leveling.give(p, xp, "Weekly");
    }

    private static void announce(ServerPlayer p, String name, List<MutableComponent> lines) {
        Msg.sys(p, Msg.t("Quest abgeschlossen: ", ChatFormatting.WHITE).append(Msg.t(name, ChatFormatting.AQUA, ChatFormatting.BOLD)));
        MutableComponent c = Msg.t("  Belohnungen: ", ChatFormatting.GRAY);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) c.append(Msg.t(", ", ChatFormatting.DARK_GRAY));
            c.append(lines.get(i));
        }
        p.sendSystemMessage(c);
    }

    // ---------------- Ereignisse ----------------

    public static void onKill(ServerPlayer p, LivingEntity v) {
        if (!(v instanceof Enemy)) return;
        progress(p, "kill", 1);
        progress(p, "kill_big", 1);
        String id = Mobs.tagValue(v, "fs_id:");
        MobSpec spec = id == null ? null : Mobs.SPECS.get(id);
        if (spec != null && (spec.elite || spec.boss)) progress(p, "elite", 1);
    }

    public static void onDungeon(ServerPlayer p, Rank rank) {
        if (rank.ordinal() >= Rank.C.ordinal()) progress(p, "dungeon_c", 1);
        PlayerData d = Store.get(p);
        if (jobStep(d) == 2 && rank.ordinal() >= Rank.A.ordinal()) advanceJob(p, 3);
        Titles.check(p);
    }

    public static void onBoss(ServerPlayer p) {
        progress(p, "boss", 1);
        PlayerData d = Store.get(p);
        if (jobStep(d) == 1) {
            int n = d.chains.merge("job_boss", 1, Integer::sum);
            if (n >= 3) advanceJob(p, 2);
            else Msg.sys(p, Msg.t("Jobwechsel: Bosse " + n + "/3", ChatFormatting.DARK_PURPLE));
        }
        Titles.check(p);
    }

    public static void onBloodMoon(ServerPlayer p) {
        progress(p, "bloodmoon", 1);
        SysData.get(p).add("bloodmoon", 1);
        Titles.check(p);
    }

    // ---------------- Jobwechsel ----------------

    public static int jobStep(PlayerData d) { return d.chains.getOrDefault("job", 0); }

    public static String jobText(int step) {
        return switch (step) {
            case 1 -> "Besiege 3 Bosse.";
            case 2 -> "Schaffe einen Dungeon von Rang A oder höher.";
            case 3 -> "Bestehe die Prüfung (Klick im Quest-Menü).";
            case 4 -> "Abgeschlossen: Schattenmonarch.";
            default -> "Gesperrt (ab Level " + SystemConfig.I.quests.jobLevel + ").";
        };
    }

    public static void checkJobUnlock(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened || jobStep(d) != 0 || d.level < SystemConfig.I.quests.jobLevel || MONARCH.equals(d.job)) return;
        d.chains.put("job", 1);
        Msg.title(p, Msg.t("VERSTECKTE QUEST", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), Msg.t("Der Weg des Jobwechsels", ChatFormatting.GRAY), 10, 60, 20);
        Msg.sys(p, Msg.t("Eine versteckte Quest ist eingetroffen: ", ChatFormatting.WHITE).append(Msg.t("Jobwechsel", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
        Msg.sys(p, Msg.t("Ziel: " + jobText(1), ChatFormatting.GRAY));
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.5f);
    }

    private static void advanceJob(ServerPlayer p, int step) {
        PlayerData d = Store.get(p);
        d.chains.put("job", step);
        Msg.sys(p, Msg.t("Jobwechsel: Schritt erfüllt. ", ChatFormatting.DARK_PURPLE).append(Msg.t("Neues Ziel: " + jobText(step), ChatFormatting.WHITE)));
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f);
    }

    /** Pruefung bestanden: Job, Titel und Igris als erster Schatten. */
    public static void completeJob(ServerPlayer p, Vec3 bossPos) {
        PlayerData d = Store.get(p);
        d.job = MONARCH;
        d.chains.put("job", 4);
        Msg.title(p, Msg.t("JOBWECHSEL", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), Msg.t("Du bist jetzt: " + MONARCH, ChatFormatting.LIGHT_PURPLE), 10, 70, 20);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.6f);
        Msg.broadcast(p.level().getServer(), Msg.sys("").append(Msg.t(d.name, ChatFormatting.WHITE))
                .append(Msg.t(" hat den versteckten Job ", ChatFormatting.GRAY)).append(Msg.t(MONARCH, ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD))
                .append(Msg.t(" erhalten.", ChatFormatting.GRAY)));
        Tasks.later(80, () -> {
            if (p.isRemoved()) return;
            PlayerData.Shadow igris = new PlayerData.Shadow("minecraft:wither_skeleton", "Igris", Rank.A.name());
            igris.level = 5;
            Store.get(p).shadows.add(igris);
            Shadows.ceremony(p, igris, bossPos);
            Msg.sys(p, Msg.t("Neue Fähigkeiten: Schattenextraktion (/arise) und Schattenaustausch.", ChatFormatting.LIGHT_PURPLE));
            Titles.check(p);
        });
        Titles.check(p);
    }

    /** Admin: Job ohne Pruefung und ohne Ansage, dazu eine volle Schattenarmee. Gibt die Zahl der Schatten zurueck. */
    public static int quietMonarch(ServerPlayer p) {
        PlayerData d = Store.get(p);
        d.job = MONARCH;
        d.chains.put("job", 4);
        String[][] army = {
                {"minecraft:wither_skeleton", "Igris"}, {"minecraft:iron_golem", "Granitfaust"}, {"minecraft:ravager", "Hornwall"},
                {"minecraft:vindicator", "Klingenschwur"}, {"minecraft:enderman", "Nachtgreifer"}, {"minecraft:husk", "Sandmahr"},
                {"minecraft:skeleton", "Schattenpfeil"}, {"minecraft:spider", "Webfürst"}};
        for (String[] a : army) {
            PlayerData.Shadow have = null;
            for (PlayerData.Shadow sh : d.shadows) if (a[1].equals(sh.name)) have = sh;
            if (have == null) { have = new PlayerData.Shadow(a[0], a[1], Rank.SSS.name()); d.shadows.add(have); }
            have.rank = Rank.SSS.name();
            have.level = 30;
        }
        return d.shadows.size();
    }

    public static Component jobLine(PlayerData d) {
        return Msg.t(jobText(jobStep(d)), ChatFormatting.GRAY);
    }
}
