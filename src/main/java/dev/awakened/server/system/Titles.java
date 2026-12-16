package dev.awakened.server.system;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Titel fuer Erfolge: waehlbar im Statusfenster, jeweils ein kleiner Bonus. */
public final class Titles {
    private Titles() {}

    public enum Bonus { XP, SPEED, ARMOR, DAMAGE, HEALTH, MANA_REGEN, TOUGHNESS, LUCK, CRIT, MANA }

    public record Title(String id, String name, ChatFormatting color, String how, Bonus bonus, double value, String bonusText,
                        Predicate<ServerPlayer> cond) {}

    public static final Map<String, Title> ALL = new LinkedHashMap<>();

    private static void add(String id, String name, ChatFormatting c, String how, Bonus b, double v, String bt, Predicate<ServerPlayer> cond) {
        ALL.put(id, new Title(id, name, c, how, b, v, bt, cond));
    }

    static {
        add("erwacht", "Der Erwachte", ChatFormatting.AQUA, "Werde ein Spieler.", Bonus.XP, 0.05, "+5 % EXP",
                p -> Store.get(p).awakened);
        add("wolf", "Wolfsschlächter", ChatFormatting.GRAY, "Besiege 50 Wölfe.", Bonus.SPEED, 0.03, "+3 % Tempo",
                p -> SysData.get(p).count("k_wolf") >= 50);
        add("untot", "Untotenbezwinger", ChatFormatting.DARK_GREEN, "Besiege 300 Untote.", Bonus.ARMOR, 2, "+2 Rüstung",
                p -> SysData.get(p).count("k_undead") >= 300);
        add("daemon", "Dämonenjäger", ChatFormatting.RED, "Besiege 150 Monster im Nether.", Bonus.DAMAGE, 1.5, "+1,5 Angriffsschaden",
                p -> SysData.get(p).count("k_nether") >= 150);
        add("gate", "Gate-Brecher", ChatFormatting.BLUE, "Schaffe 10 Dungeons.", Bonus.XP, 0.05, "+5 % EXP",
                p -> Store.get(p).dungeons >= 10);
        add("koenig", "Königsmörder", ChatFormatting.GOLD, "Besiege 10 Bosse.", Bonus.HEALTH, 4, "+2 Herzen",
                p -> Store.get(p).bossKills >= 10);
        add("eisern", "Der Unermüdliche", ChatFormatting.YELLOW, "Schaffe 7 Dailies in Folge.", Bonus.MANA_REGEN, 0.2, "+20 % Mana-Regeneration",
                p -> Store.get(p).dailyStreak >= 7);
        add("wueste", "Überlebender der Wüste", ChatFormatting.GOLD, "Überstehe die Strafzone.", Bonus.TOUGHNESS, 1, "+1 Rüstungshärte",
                p -> SysData.get(p).penaltiesServed >= 1);
        add("blut", "Kind des Blutmonds", ChatFormatting.DARK_RED, "Überlebe einen Blutmond.", Bonus.LUCK, 1, "+1 Glück",
                p -> SysData.get(p).count("bloodmoon") >= 1);
        add("national", "Hunter nationaler Stufe", ChatFormatting.LIGHT_PURPLE, "Erreiche Rang S.", Bonus.CRIT, 0.03, "+3 % kritische Treffer",
                p -> Store.get(p).rank().ordinal() >= Rank.S.ordinal());
        add("monarch", "Schattenmonarch", ChatFormatting.DARK_PURPLE, "Schließe den Jobwechsel ab.", Bonus.MANA, 0.1, "+10 % Mana",
                p -> Quests.MONARCH.equals(Store.get(p).job));
        add("armee", "Herr der Armee", ChatFormatting.DARK_GRAY, "Besitze 10 Schatten.", Bonus.DAMAGE, 1, "+1 Angriffsschaden",
                p -> Store.get(p).shadows.size() >= 10);
        add("gott", "Gott unter Huntern", ChatFormatting.YELLOW, "Erreiche God V.", Bonus.HEALTH, 10, "+5 Herzen",
                p -> Store.get(p).god >= 5);
        add("klartraum", "Klarträumer", ChatFormatting.LIGHT_PURPLE, "Erlebe 10 klare Träume.", Bonus.MANA_REGEN, 0.15, "+15 % Mana-Regeneration",
                p -> Store.get(p).lucidDreams >= 10);
        add("kaiserbezwinger", "Bezwinger des Kaiserdrachen", ChatFormatting.GOLD, "Besiege Kagerou.", Bonus.DAMAGE, 6, "+6 Angriffsschaden",
                p -> Store.get(p).kagerouWins >= 1);
    }

    public static Title active(ServerPlayer p) {
        String id = Store.get(p).title;
        return id == null ? null : ALL.get(id);
    }

    public static double bonus(ServerPlayer p, Bonus b) {
        Title t = active(p);
        return t != null && t.bonus == b && SysData.get(p).titles.contains(t.id) ? t.value : 0;
    }

    public static double xpBonus(ServerPlayer p) { return bonus(p, Bonus.XP); }

    /** Prueft alle Titel und meldet neue. */
    public static void check(ServerPlayer p) {
        if (!Store.get(p).awakened) return;
        SysData s = SysData.get(p);
        Store.get(p).titleCount = s.titles.size();
        for (Title t : ALL.values()) {
            if (s.titles.contains(t.id)) continue;
            boolean ok;
            try { ok = t.cond.test(p); } catch (Exception e) { ok = false; }
            if (!ok) continue;
            s.titles.add(t.id);
            Store.get(p).titleCount = s.titles.size();
            Msg.sys(p, Msg.t("Titel erhalten: ", ChatFormatting.WHITE).append(Msg.t("[" + t.name + "]", t.color, ChatFormatting.BOLD))
                    .append(Msg.t(" (" + t.bonusText + ")", ChatFormatting.GRAY)));
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
            PlayerData d = Store.get(p);
            if (d.title == null || d.title.isEmpty()) {
                d.title = t.id;
                StatEffects.apply(p);
            }
        }
    }

    public static void equip(ServerPlayer p, String id) {
        PlayerData d = Store.get(p);
        if (id == null || id.equals(d.title)) d.title = "";
        else if (SysData.get(p).titles.contains(id)) d.title = id;
        StatEffects.apply(p);
    }

    /** Zaehler fuer Titel aus Kills. */
    public static void onKill(ServerPlayer p, LivingEntity v) {
        SysData s = SysData.get(p);
        if (v.getType() == EntityTypes.WOLF) s.add("k_wolf", 1);
        if (v.is(EntityTypeTags.UNDEAD)) s.add("k_undead", 1);
        if (v instanceof Enemy && v.level().dimension() == Level.NETHER) s.add("k_nether", 1);
        long k = Store.get(p).kills;
        if (k % 10 == 0) check(p);
    }

    public static String display(ServerPlayer p) {
        Title t = active(p);
        return t == null ? "-" : t.name;
    }
}
