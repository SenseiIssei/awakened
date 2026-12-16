package dev.awakened.server.enchants;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Einstellungen der Verzauberungen in config/awakened/enchants.json.
 * Fehlende Werte werden mit Standardwerten ergaenzt und die Datei neu
 * geschrieben. Ein-/Ausschalter stehen zusaetzlich in awakened.json.
 */
public final class EnchantConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static EnchantConfig I = new EnchantConfig();

    /** Buecher und Schriftrollen per Ziehen auf Items anwenden. */
    public boolean dragAndDrop = true;
    public int maxEnchantsPerItem = 9;
    /** Erfahrungslevel je Stufe beim Verzauberer: Simple, Unique, Elite, Ultimate, Legendary, Heroic. */
    public int[] enchanterCost = {5, 10, 15, 20, 30, 45};
    /** Erfahrungslevel, die der Tinkerer fuer ein Buch der Stufe zurueckgibt. */
    public int[] tinkererReturn = {2, 4, 6, 9, 14, 22};
    /** Bereich der Erfolgs- und Zerstoerungschance zufaelliger Buecher (Prozent). */
    public int successMin = 15;
    public int successMax = 100;
    public int destroyMin = 0;
    public int destroyMax = 60;
    /** Mystery Dust: Bonus auf die Erfolgschance (Prozent). */
    public int dustMin = 2;
    public int dustMax = 12;
    /** Black Scroll: Erfolgschance des herausgezogenen Buchs (Prozent). */
    public int blackScrollMin = 30;
    public int blackScrollMax = 90;
    /** Preise der Schriftrollen beim Verzauberer (Erfahrungslevel, 0 = nicht kaufbar). */
    public int whiteScrollCost = 30;
    public int blackScrollCost = 20;
    public int dustCost = 10;
    public int transmogCost = 5;
    /** Lore-Orbs 10, 11, 12 Plaetze, Preis in Level (0 = nicht im Laden). */
    public int orb10Cost = 50, orb11Cost = 80, orb12Cost = 120;
    /** Faktor fuer alle Ausloese-Chancen (1.0 = normal). */
    public double procMultiplier = 1.0;
    /** Explosiv und Erdbeben in der Dungeon-Dimension erlauben. */
    public boolean explosiveInDungeon = false;
    /** Abklingzeit des Waechter-Golems in Sekunden. */
    public int guardianCooldownSeconds = 30;
    public int revengeCooldownSeconds = 45;
    /** Phoenix: Abklingzeit nach einer Rettung. */
    public int phoenixCooldownSeconds = 600;
    public int blinkCooldownSeconds = 15;
    public int timeWarpCooldownSeconds = 45;
    public int meteorCooldownSeconds = 5;
    /** Holzfaeller: hoechstens so viele Staemme auf einmal. */
    public int lumberjackLimit = 64;
    /** Hoechste Heilung durch Verzauberungen je Sekunde und Spieler (Lebenspunkte). */
    public double healPerSecond = 3.0;
    /** Schwebende Anzeigen (Klingen, Splitter, Kugeln) je Spieler. */
    public int displaysPerPlayer = 12;
    /** Fesseln und Einfrieren: Anteil der Dauer gegen Bosse und Pause danach. */
    public double bossHoldFactor = 0.25;
    public int bossHoldCooldownSeconds = 10;
    public int ghostSteedSeconds = 30;
    /** Abgeschaltete Verzauberungen (Ids, siehe /fsench list). */
    public List<String> disabled = new ArrayList<>();

    public static int at(int[] a, int i, int def) {
        return a != null && i >= 0 && i < a.length ? a[i] : def;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("awakened").resolve("enchants.json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                EnchantConfig c = GSON.fromJson(Files.readString(p), EnchantConfig.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            Awakened.LOG.error("enchants.json kaputt, nehme Standard", e);
        }
        if (I.disabled == null) I.disabled = new ArrayList<>();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(I));
        } catch (Exception e) {
            Awakened.LOG.error("enchants.json nicht gespeichert", e);
        }
    }
}
