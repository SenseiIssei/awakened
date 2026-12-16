package dev.awakened.server.system.skills;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Einstellungen des Faehigkeitsbaums in config/awakened/faehigkeiten.json. */
public final class SkillCfg {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static SkillCfg I = new SkillCfg();

    public boolean enabled = true;
    /** Gesamtfaktoren. */
    public double damageFactor = 1.0, manaFactor = 1.0, cooldownFactor = 1.0;
    /** Level, ab denen die Plaetze 1 bis 5 frei sind. */
    public int[] slotLevels = {1, 8, 15, 25, 40};
    /** Ein Punkt je so viele Level. */
    public int levelsPerPoint = 2;
    /** Punkte je erstem Boss eines Reichs. */
    public int pointsPerRealm = 1;
    /** Punkte im Pfad fuer den Meisterbonus. */
    public int masterPoints = 18;
    /** Kosten des Zuruecksetzens in Erfahrungsleveln: Grundwert, Zuschlag je frueherem Zuruecksetzen, Deckel. */
    public int resetLevels = 10, resetLevelsStep = 5, resetLevelsMax = 40;
    /** Hoechstens so viel Leben je Sekunde durch Faehigkeiten. */
    public double healPerSecond = 3;

    /** Kampf-Aufladung der Ultimativen (voll bei 100). */
    public double chargeHit = 1.1, chargeSkillHit = 0.3, chargeTaken = 0.6, chargeKill = 2, chargeElite = 6, chargeBoss = 20;

    /** Dungeon-Dimension: Teleport- und Schub-Faehigkeiten ueberhaupt erlaubt? */
    public boolean dungeonMobility = true;
    /** Hoechste Strecke dafuer (Bloecke), immer nur ueber durchgehendem Boden. */
    public double dungeonMaxDistance = 4;
    /** Doppelsprung (Platz 4) in der Dungeon-Dimension. */
    public boolean dungeonDoubleJump = false;
    /**
     * Erkennung des Doppelsprungs: "eingabe" (Sprungtaste aus dem Eingabepaket,
     * laesst Fallschaden und Flugpruefung unberuehrt) oder "flug" (Umschalten
     * auf Fliegen wie frueher ueblich).
     */
    public String doubleJumpMode = "eingabe";

    /** Hoechstzahl Anzeige-Entities je Spieler und insgesamt. */
    public int decoPerPlayer = 60, decoTotal = 400;

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("awakened").resolve("faehigkeiten.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                SkillCfg c = GSON.fromJson(Files.readString(path()), SkillCfg.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            Awakened.LOG.error("faehigkeiten.json kaputt, nehme Standard", e);
        }
        if (I.slotLevels == null || I.slotLevels.length != 5) I.slotLevels = new SkillCfg().slotLevels;
        if (I.levelsPerPoint < 1) I.levelsPerPoint = 1;
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(I));
        } catch (Exception e) {
            Awakened.LOG.error("faehigkeiten.json nicht gespeichert", e);
        }
    }

    public boolean flightJump() { return "flug".equalsIgnoreCase(doubleJumpMode); }
}
