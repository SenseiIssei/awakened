package dev.awakened.server.system;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Einstellungen des Systems in config/awakened/system.json. Fehlende
 * Werte werden mit Standardwerten ergaenzt und die Datei neu geschrieben.
 * Die Grundschalter (an/aus, Tageswechsel, Strafzone, EXP-Faktor, Schatten)
 * stehen weiter in Cfg.I.system.
 */
public final class SystemConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static SystemConfig I = new SystemConfig();

    public Leveling leveling = new Leveling();
    public Stats stats = new Stats();
    public Skills skills = new Skills();
    public Quests quests = new Quests();
    public Penalty penalty = new Penalty();
    public Shadows shadows = new Shadows();

    public static final class Leveling {
        public int maxLevel = 100;
        /** Benoetigte EXP fuer Level L: base + linear*L + quad*L^2, ab lateLevel zusaetzlich (1 + lateFactor*(L-lateLevel)). */
        public double base = 100, linear = 60, quad = 18;
        public int lateLevel = 70;
        public double lateFactor = 0.08;
        public int pointsPerLevel = 5;
        /** EXP fuer eigene Mobs: spec.xp * Rangstaerke^rankExponent. */
        public double rankExponent = 1.3;
        public double eliteMultiplier = 2.5;
        public double bossMultiplier = 6.0;
        /** Grund-EXP fuer Dungeon und Boss (mal Rangstaerke^1.5). */
        public double dungeonXp = 300;
        public double bossXp = 400;
        /** Erze (nur ohne Behutsamkeit). */
        public int xpDiamond = 25, xpEmerald = 30, xpDebris = 60, xpGold = 6, xpLapis = 5, xpRedstone = 3, xpIron = 2;
    }

    public static final class Stats {
        public double strDamage = 0.12, strCap = 20;
        public double agiSpeed = 0.0035, agiSpeedCap = 0.35;
        public double agiAttackSpeed = 0.005, agiAttackSpeedCap = 0.5;
        public double vitHealth = 0.4, vitHealthCap = 40;
        public double vitToughness = 0.08, vitToughnessCap = 8;
        public double senseLuck = 0.05, senseLuckCap = 5;
        public double critBase = 0.02, critPerPoint = 0.003, critCap = 0.4, critBonus = 0.5;
        /** Mana pro Sekunde: base + int*perInt + level*perLevel. */
        public double manaRegenBase = 0.5, manaRegenPerInt = 0.05, manaRegenPerLevel = 0.01;
    }

    public static final class Skills {
        public int dashLevel = 3, dashMana = 10, dashCooldown = 4;
        public int dolchLevel = 12, dolchMana = 15, dolchCooldown = 6;
        public int mordlustLevel = 18, mordlustMana = 30, mordlustCooldown = 30;
        public int tarnungLevel = 25, tarnungMana = 40, tarnungCooldown = 60, tarnungSeconds = 10;
        public int herrscherLevel = 32, herrscherMana = 35, herrscherCooldown = 15;
        public int austauschMana = 25, austauschCooldown = 20;
    }

    public static final class Quests {
        public int jumps = 100, sneaks = 100, hits = 100, meters = 10000;
        public int randomCount = 2;
        public int rewardPoints = 3;
        /** Anteil der EXP zum naechsten Level als Belohnung. */
        public double rewardXpFraction = 0.15;
        public double bookChance = 0.35, keyChance = 0.15;
        public int weeklyPoints = 10;
        public double weeklyXpFraction = 0.6;
        public int jobLevel = 40;
    }

    public static final class Penalty {
        public int warnSeconds = 10;
        public int waveSeconds = 15;
        public int maxAlive = 14;
        public double mobMultiplier = 0.8;
        public int arenaRadius = 15;
    }

    public static final class Shadows {
        public int maxStored = 36;
        /** Grundchance + pro Intelligenzpunkt + pro Rangabstand (Spieler minus Ziel). */
        public double chanceBase = 0.3, chancePerInt = 0.005, chancePerRankDiff = 0.08, chanceMin = 0.05, chanceMax = 0.9;
        public double bossChanceFactor = 0.6;
        public int tries = 3;
        public int windowSeconds = 10;
        public int extractMana = 20;
        public int summonManaBase = 5;
        public int respawnSeconds = 60;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("awakened").resolve("system.json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                SystemConfig c = GSON.fromJson(Files.readString(p), SystemConfig.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            Awakened.LOG.error("system.json kaputt, nehme Standard", e);
        }
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(I));
        } catch (Exception e) {
            Awakened.LOG.error("system.json nicht gespeichert", e);
        }
    }
}
