package dev.awakened.server.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Einstellungen in config/awakened.json. Fehlende Werte werden beim
 * Laden mit den Standardwerten ergaenzt und die Datei neu geschrieben, damit
 * neue Optionen nach einem Update sichtbar sind.
 */
public final class Cfg {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static Cfg I = new Cfg();

    /** Stand der Konfig, fuer angehobene Standardwerte. */
    public int version;
    /** Stand der Schwierigkeitswerte in dieser Datei (siehe BALANCE). */
    public int balance;
    public System system = new System();
    public Gates gates = new Gates();
    public Pack pack = new Pack();
    public BloodMoon bloodMoon = new BloodMoon();
    public Bosses bosses = new Bosses();
    public Enchants enchants = new Enchants();

    public static final class System {
        public boolean enabled = true;
        /** "en" = alle Englisch (Standard), "auto" = nach Client-Sprache (Deutsch/Englisch), "de" = alle Deutsch. */
        public String language = "en";
        /** Taeglicher Wechsel der Dailies (Stunde, Europe/Berlin). */
        public int dailyResetHour = 0;
        public boolean penaltyZone = true;
        public int penaltyZoneSeconds = 180;
        public double xpMultiplier = 1.0;
        public int maxShadows = 10;
    }

    public static final class Gates {
        public boolean enabled = true;
        /** Mittlere Minuten zwischen zwei neuen Gates, solange jemand online ist. */
        public int minutesBetweenGates = 10;
        public int maxOpenGates = 10;
        /** Gates erscheinen irgendwo im Umkreis um den Weltspawn (Bloecke, begrenzt durch die Weltgrenze). */
        public int mapRadius = 2500;
        public int mapMinRadius = 120;
        /** So lange bleibt ein Gate offen, bevor es zum Dungeon Break kommt. */
        public int minutesUntilBreak = 180;
        public boolean dungeonBreak = true;
        /** So viele Minuten bleibt ein Gate offen, dann verschwindet es (sobald niemand mehr drin ist). */
        public int minutesOpen = 120;
        /** Statt zu verschwinden bricht es am Ende aus (Dungeon Break, braucht dungeonBreak). */
        public boolean breakOnExpire = false;
        /** Gewichte F, E, D, C, B, A, S, SS, SSS. */
        public int[] rankWeights = {30, 26, 20, 14, 9, 6, 3, 1, 1};
        public int sssMinPlayersOnline = 1;
        /** Chance, dass sich ein Gate beim ersten Betreten rot faerbt (staerker, versiegelt, bessere Beute). */
        public double redTurnChance = 0.07;
        /** Sonder-Bauarten (Koloss, Kolosseum, Himmelsturm, Traumriss, Tempel, Labyrinth, Abgrund) zulassen. */
        public boolean specialDungeons = true;
        /** Dungeon-Bloecke schuetzen: kein Abbauen, Bauen, Elytra, Enderperlen im Dungeon (Kreativ ausgenommen). */
        public boolean protectDungeons = true;
        /** Kein Aufladen der Schlaege in Dungeons: Klicken so schnell man will. */
        public boolean spamAttacks = true;
        /** So viele Ticks ist ein Gegner in Dungeons nach einem Treffer unverwundbar (Vanilla 10). */
        public int spamHitTicks = 6;
        /** Ausgleich dafuer: Gegner in Dungeons haben so viel mal mehr Leben. */
        public double spamHealth = 1.5;
        /** So oft darf man in einem Gate fallen, bevor man fuer diesen Lauf draussen bleibt. */
        public int lives = 1;
        /** Wer seine Leben verbraucht hat oder dessen Lauf gescheitert ist, kommt in dieses Gate nicht mehr hinein. */
        public boolean oneTry = true;
        /** Gates verlangen einen Gear Score (F bis SSS). */
        public boolean scoreGate = true;
        /** Ruestkammer: eigene Ausruestung und Inventar fuer Gates, automatischer Wechsel. */
        public boolean armory = true;
        /** Zielhilfe im Nahkampf in Gates: knappe Fehlschlaege treffen trotzdem. */
        public boolean aimAssist = true;
        /** Zusaetzliche Nahkampf-Reichweite in Gates (Bloecke). */
        public double extraReach = 1.0;
        /** Leben der Gegner in Gates je Rang (F bis SSS). */
        public double[] rankFactor = {0.33, 0.41, 0.46, 0.46, 0.49, 0.57, 0.45, 0.41, 0.4};
        /** Schaden, den Spieler in Gates je Rang nehmen (Gegner, Fallen, Bossangriffe). */
        public double[] damageTaken = {0.23, 0.3, 0.39, 0.56, 0.72, 0.86, 0.81, 0.67, 0.47};
        /** Anzahl der Gegner in Gates je Rang (F bis SSS). */
        public double[] mobCount = {0.6, 0.8, 1, 1, 1, 1, 1, 1, 1};
        /** Leben der Bosse und Zwischenbosse je Rang (zusaetzlich zu rankFactor). */
        /** Leben und Schaden der Elite-Gegner je Rang (zusaetzlich). */
        public double[] eliteHealth = {0.42, 0.31, 0.33, 0.34, 0.35, 0.32, 0.36, 0.38, 0.34};
        public double[] eliteDamage = {0.85, 0.7, 0.75, 0.75, 0.7, 0.75, 0.8, 0.8, 0.75};
        public double[] bossHealth = {1.0, 0.97, 0.95, 0.93, 1.0, 1.1, 1.24, 1.35, 1.5};
        /** Schaden von Bossen und Zwischenbossen je Rang (zusaetzlich zu damageTaken). */
        public double[] bossDamage = {0.45, 0.45, 0.42, 0.4, 0.4, 0.38, 0.4, 0.4, 0.4};
        /** Grenze fuer eine Welle: packBase + Rang (F = 0), je weiterem Spieler 4 mehr. */
        public int packBase = 8;
        /** Mehr Leben der Gegner je weiterem Spieler im Gate (siehe dungeon/Difficulty). */
        public double partyHp = 0.3;
        /** Dasselbe fuer Einzelgegner: Bosse, Zwischenbosse, Captains. */
        public double partyBossHp = 0.7;
        /** Hoechster Aufschlag auf Leben und Schaden, wenn der Gear Score ganz fehlt (0.6 = +60 %). */
        public double weakMax = 0.6;
        /** true = Waffen/Ruestung eigener Gegner bringen ihre Vanilla-Werte mit (alt, unausgeglichen). */
        public boolean mobGearStats = false;
        /**
         * Mindest-Gear-Score je Gate-Rang: volle Ausruestung (ohne Relikt) aus dem
         * Rang darunter, Gewoehnlich. Eisen oeffnet E, Diamant C, Netherit mit
         * Schutz IV und Schaerfe V oeffnet B (siehe docs/gearscore.md).
         */
        public int[] scoreNeed = {0, 100, 190, 280, 370, 470, 560, 660, 750};
        /** So lange darf man nach dem Verlassen (oder einem Verbindungsabbruch) in einen laufenden Versuch zurueck. */
        public int rejoinSeconds = 300;
        /** Dasselbe fuer die langen Expeditionen. */
        public int expeditionLives = 3;
        /** Staerke-Faktor eines verwandelten roten Gates. */
        public double redTurnPower = 1.45;
        /** Stufen, Zusatzkraefte und Rollen der Dungeon-Gegner. */
        public boolean tiers = true;
        /** Anteil der Dungeons (ab E) mit einem Zeitflur am Eingang. */
        public double corridorChance = 0.22;
        /** Bosse ab D: Phasen, in denen nur bestimmte Waffen wirken. */
        public boolean bossPhases = true;
        /** Toedliche Portale in Boss- und Elitekaempfen. */
        public boolean deathPortals = true;
        /** Raetselraum vor dem Boss (Dungeon und Koloss). */
        public boolean riddles = true;
        /** Freiwillige Captains. */
        public boolean captains = true;
    }

    /** Ressourcenpaket mit eigenen Modellen (nur angeboten, nie Pflicht). */
    public static final class Pack {
        public boolean enabled = true;
        /** Ordner im Netz, in dem die Zip liegt (Dateiname steht in der Mod). Leer = aus (siehe README). */
        public String base = "";
    }

    public static final class BloodMoon {
        public boolean enabled = true;
        /** Die Timeline im Datenpaket hat 7 Tage; dieser Wert muss dazu passen. */
        public int everyNights = 7;
        public double extraSpawnsPerPlayerPerMinute = 6;
        public double lootMultiplier = 2.0;
        public double bossChance = 0.6;
        public boolean blockSleep = true;
        /** Optionales Ressourcenpaket fuer den roten Mond (leer = aus). */
        public String moonPackUrl = "";
        public String moonPackSha1 = "";
    }

    public static final class Bosses {
        /** Spielername, dessen Skin Kagerou (und der Kopf im Himmelsriss) traegt. Leer = Standard-Skin. */
        public String kagerouSkin = "";
        public boolean enabled = true;
        /** Chance pro normaler Nacht, dass irgendwo ein Boss erscheint. */
        public double nightBossChance = 0.15;
        /** Wandernde Minibosse in der Oberwelt. */
        public boolean roamers = true;
        public int roamerMinutes = 45;
        public int roamerMax = 2;
        /** So lange bleibt einer hoechstens (Minuten). */
        public int roamerStay = 20;
    }

    public static final class Enchants {
        public boolean enabled = true;
        public boolean enchanterEnabled = true;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("awakened.json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                Cfg c = GSON.fromJson(Files.readString(p), Cfg.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            Awakened.LOG.error("Konfig kaputt, nehme Standard", e);
        }
        if (I.version < 2) {
            Gates g = new Gates();
            I.gates.minutesBetweenGates = g.minutesBetweenGates;
            I.gates.maxOpenGates = g.maxOpenGates;
            I.gates.minutesUntilBreak = g.minutesUntilBreak;
            I.version = 2;
        }
        // Gear Score nach echten Werten (docs/gearscore.md): neue Mindestwerte der Gates.
        if (I.version < 3) {
            I.gates.scoreNeed = new Gates().scoreNeed;
            I.version = 3;
        }
        // Neue Abstimmung der Schwierigkeit: alte Zahlen aus der Datei ersetzen.
        if (I.balance < BALANCE) {
            Gates g = new Gates();
            I.gates.rankFactor = g.rankFactor;
            I.gates.damageTaken = g.damageTaken;
            I.gates.mobCount = g.mobCount;
            I.gates.bossHealth = g.bossHealth;
            I.gates.bossDamage = g.bossDamage;
            I.gates.eliteHealth = g.eliteHealth;
            I.gates.eliteDamage = g.eliteDamage;
            I.balance = BALANCE;
        }
        save();
    }

    /** Stand der Schwierigkeitswerte; hochzaehlen, wenn sich die Kurven aendern. */
    public static final int BALANCE = 6;

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(I));
        } catch (Exception e) {
            Awakened.LOG.error("Konfig nicht gespeichert", e);
        }
    }
}
