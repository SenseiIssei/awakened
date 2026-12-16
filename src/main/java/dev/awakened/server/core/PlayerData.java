package dev.awakened.server.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Alles, was das System ueber einen Spieler weiss (als JSON gespeichert). */
public final class PlayerData {
    public String name = "";
    public int level = 1;
    public long xp;
    public int points;
    public int str, agi, vit, intel, sense;
    /** Admin-Schalter: Dailies erledigen sich von selbst (mit Belohnung). */
    public boolean autoDaily;
    /** Admin-Schalter: nicht in den Ranglisten zeigen. */
    public boolean hiddenRank;
    public double mana = 20;
    public String job = "";
    public String title = "";
    public boolean awakened; // 2nd Life gestartet
    public boolean asked; // die Frage beim Betreten ist beantwortet
    public boolean started; // war schon einmal erwacht (2nd Life nur pausiert)
    public boolean hud = true;
    /** Tutorial: -1 nie begonnen, sonst Schritt (gleich Anzahl = fertig). */
    public int tut = -1;
    /** Angebot beim Betreten schon gemacht. */
    public boolean tutOffered;
    /** Tutorial pausiert (/tutorial aus), der Schritt bleibt. */
    public boolean tutOff;
    /** Ausgangswert des laufenden Schritts (Werte, Punkte ...). */
    public long tutBase;
    /** Schritte, deren Belohnung schon gezahlt ist, und Hilfen, die schon verteilt sind. */
    public java.util.Set<String> tutPaid = new java.util.HashSet<>();
    /** Schon angesehene Fenster im Rundgang. */
    public java.util.Set<String> tutSeen = new java.util.HashSet<>();

    public long kills, bossKills, dungeons, deathsInDungeons;
    public int dailiesDone, weekliesDone, titleCount;
    /** Schaedel: Waehrung fuer den Haendler. */
    public long skulls;
    /** Saisonziele: Vierteljahr, Zaehler, abgeholte und gemeldete Ziele. */
    public String season = "";
    public Map<String, Integer> seasonCount = new HashMap<>();
    public java.util.Set<String> seasonDone = new java.util.HashSet<>();
    public Map<String, Integer> clears = new HashMap<>();
    /** Dungeon-Chronik: Bauart -> Anzahl, "Bauart:Rang" -> Bestzeit in Sekunden. */
    public Map<String, Integer> styleClears = new HashMap<>();
    public Map<String, Integer> bestTimes = new HashMap<>();
    /** Begleiterinnen (buddy/Begleiter): freigeschaltet, gerade gerufen ("" = keine), Erfahrung je Begleiterin. */
    public java.util.Set<String> buddies = new java.util.HashSet<>();
    public String buddy = "";
    public Map<String, Integer> buddyXp = new HashMap<>();

    /** God-Stufe ueber SSS (0 = keine, 1 bis 5). */
    public int god;
    /** God-Punkte: Waehrung der Goetterschmiede (Goetterhalle). */
    public int godPts;
    /** Niederlage gegen Kagerou: Ruhm und Gates bis dahin zaehlen nicht mehr, Rang mindestens E. */
    public int resetFame;
    public Map<String, Integer> resetClears = new HashMap<>();
    public boolean rankFloorE;
    public int kagerouTries, kagerouWins;
    /** Duelle: Wertung (Elo, Start 1000), Siege, Niederlagen, Serie. */
    public int duelElo = 1000, duelWins, duelLosses, duelStreak;
    /** Pruefungen: Ruhm (schaltet Stufen frei), beste Raumzahl je Stufe. */
    public int trialFame;
    public Map<String, Integer> trialBest = new HashMap<>();
    /** Traumwelt: Traumstaub (Waehrung), Traeume, klare Traeume, beste Funken, letzte Nacht (Tag-Nummer), erst fragen statt gleich im Traum aufwachen. */
    public int dreamDust, dreams, lucidDreams, dreamBest;
    public long dreamNight = -1;
    public boolean dreamAsk;
    /** Folge-Dungeons der Arche: wie weit freigeschaltet (0 = nur Arche), Serie ohne Fehlschlag. */
    public int questLine, questStreak;
    /** Steckt gerade im Kampf gegen Kagerou (bricht er ab, entscheidet der naechste Login). */
    public boolean kagerouPending;

    /** Dailies: Tag (JJJJ-MM-TT), Aufgaben, belohnt, Strafe faellig. */
    public String dailyDay = "";
    public List<Quest> daily = new ArrayList<>();
    public boolean dailyRewarded;
    public boolean penaltyPending;
    public int dailyStreak;

    public String weeklyWeek = "";
    public List<Quest> weekly = new ArrayList<>();
    public boolean weeklyRewarded;

    /** Questkette (Job-Wechsel usw.): Id -> Schritt. */
    public Map<String, Integer> chains = new HashMap<>();

    /** Schattenarmee. */
    public List<Shadow> shadows = new ArrayList<>();

    /** Rueckkehrpunkt beim Betreten einer Instanz (Dungeon, Strafzone). */
    public String retDim;
    public double retX, retY, retZ;
    public float retYaw;

    /** Rueckkehrpunkt vor dem Wabenreich (wabe/Wabenreich). */
    public String wabeDim;
    public double wabeX, wabeY, wabeZ;
    public float wabeYaw;

    /** Abklingzeiten der Faehigkeiten (Tick, ab dem wieder frei). */
    public transient Map<String, Long> cooldowns = new HashMap<>();
    public transient boolean dirty;

    public static final class Quest {
        public String id;
        public String text;
        public int goal;
        public int progress;
        public Quest() {}
        public Quest(String id, String text, int goal) { this.id = id; this.text = text; this.goal = goal; }
        public boolean done() { return progress >= goal; }
    }

    public static final class Shadow {
        public String type;   // Entity-Typ-Id
        public String name;
        public String rank;
        public int level = 1;
        /** Fuer "Markierte rufen" und die Taste Z ausgewaehlt. */
        public boolean marked;
        public Shadow() {}
        public Shadow(String type, String name, String rank) { this.type = type; this.name = name; this.rank = rank; }
    }

    public int stat(String s) {
        return switch (s) {
            case "str" -> str; case "agi" -> agi; case "vit" -> vit; case "int" -> intel; case "sense" -> sense;
            default -> 0;
        };
    }

    public void addStat(String s, int n) {
        switch (s) {
            case "str" -> str += n; case "agi" -> agi += n; case "vit" -> vit += n; case "int" -> intel += n; case "sense" -> sense += n;
            default -> {}
        }
    }

    public double maxMana() { return 20 + intel * 4 + level; }

    /** Hunter-Rang aus allem (Gates, Level, Bosse, Quests ...). */
    public Rank rank() { return HunterRank.of(this); }
}
