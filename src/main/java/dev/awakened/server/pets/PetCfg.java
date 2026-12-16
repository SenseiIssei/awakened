package dev.awakened.server.pets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Rank;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/awakened/pets.json. Fehlende Werte werden mit Standard ergaenzt. */
public final class PetCfg {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static PetCfg I = new PetCfg();

    public boolean enabled = true;

    public Drops drops = new Drops();
    public Hatching hatching = new Hatching();
    public Progress progress = new Progress();
    public Loot loot = new Loot();
    public Fight fight = new Fight();

    public static final class Drops {
        /** Chance auf ein Ei je Wurf (Dungeon geschafft) fuer F, E, D, C, B, A, S, SS, SSS. */
        public double[] chance = {0.004, 0.006, 0.008, 0.011, 0.014, 0.018, 0.022, 0.026, 0.03};
        /** Gewichte der Seltenheit je Rang (F..SSS). */
        public double[] weightRare = {88, 86, 83, 78, 74, 70, 65, 61, 57};
        public double[] weightEpic = {11, 12.5, 15, 19, 22, 25, 28, 30, 32};
        public double[] weightLegendary = {1, 1.5, 2, 3, 4, 5, 6, 7.5, 9};
        /** Mythisch erst ab S, etwa 1 % der Funde. */
        public double[] weightMythic = {0, 0, 0, 0, 0, 0, 1, 1.3, 1.8};
        public double maxLuckFactor = 3.0;
        /** Eine von so vielen ist schillernd. */
        public int shinyOneIn = 40;
    }

    public static final class Hatching {
        public int slots = 3;
        public double perKill = 1;
        public double perBoss = 20;
        public double perDungeon = 50;
        public double perDungeonRank = 8;
        /** Brutpunkte je 100 gelaufene Meter. */
        public double per100Meters = 1;
        /** Faktor auf die noetigen Brutpunkte (200 / 350 / 600 / 1000). */
        public double needFactor = 1.0;
    }

    public static final class Progress {
        public int maxLevel = 60;
        public double xpMultiplier = 1.0;
        public double killRadius = 40;
        public double killBase = 1.0;
        public double bossXp = 60;
        public double dungeonXp = 80;
        public double feedXp = 15;
        public double feedFavouriteXp = 45;
        public int feedCooldownSeconds = 120;
        public int petCooldownSeconds = 300;
        public int essencePerDungeon = 2;
        public int essencePerDungeonRank = 2;
        public int maxOwned = 90;
        public int maxStatPoints = 40;
    }

    public static final class Loot {
        public boolean enabled = true;
        public double baseRadius = 4;
        public double maxRadius = 12;
        /** Faktor auf die Chance fuer doppelte Beute. */
        public double doubleLootFactor = 1.0;
        /** Items, die der Filter "nur wertvoll" mitnimmt (zusaetzlich zu allem mit Seltenheit, Verzauberung oder eigenem Namen). */
        public List<String> valuable = new ArrayList<>(List.of(
                "diamond", "emerald", "netherite_scrap", "netherite_ingot", "ancient_debris", "gold_ingot", "raw_gold", "iron_ingot", "raw_iron",
                "lapis_lazuli", "redstone", "amethyst_shard", "quartz", "ender_pearl", "blaze_rod", "breeze_rod", "ghast_tear", "shulker_shell",
                "phantom_membrane", "echo_shard", "nether_star", "golden_apple", "experience_bottle", "name_tag", "saddle", "slime_ball", "gunpowder"));
        /** Schaetze fuer Schatzsinn und Urinstinkt: Item und Gewicht. */
        public List<String> treasures = new ArrayList<>(List.of("diamond", "emerald", "emerald", "gold_ingot", "gold_ingot", "experience_bottle", "golden_apple", "lapis_lazuli"));
        public double treasureChance = 0.006;
    }

    public static final class Fight {
        public boolean enabled = true;
        public double damageMultiplier = 1.0;
        public double range = 14;
        /** Faktor auf die Abklingzeit der Angriffe. */
        public double cooldownFactor = 1.0;
        /** Faktor auf passive Boni. */
        public double buffFactor = 1.0;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("awakened").resolve("pets.json");
    }

    public static void load() {
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            if (Files.exists(f)) {
                PetCfg c = GSON.fromJson(Files.readString(f), PetCfg.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            Awakened.LOG.error("[Wesen] pets.json unlesbar, Standardwerte gelten", e);
            I = new PetCfg();
            return; // kaputte Datei nicht ueberschreiben
        }
        I.repair();
        try { Files.writeString(f, GSON.toJson(I)); } catch (Exception e) { Awakened.LOG.error("[Wesen] pets.json", e); }
    }

    private void repair() {
        PetCfg d = new PetCfg();
        if (drops == null) drops = d.drops;
        if (hatching == null) hatching = d.hatching;
        if (progress == null) progress = d.progress;
        if (loot == null) loot = d.loot;
        if (fight == null) fight = d.fight;
        drops.chance = fit(drops.chance, d.drops.chance);
        drops.weightRare = fit(drops.weightRare, d.drops.weightRare);
        drops.weightEpic = fit(drops.weightEpic, d.drops.weightEpic);
        drops.weightLegendary = fit(drops.weightLegendary, d.drops.weightLegendary);
        drops.weightMythic = fit(drops.weightMythic, d.drops.weightMythic);
        if (loot.valuable == null) loot.valuable = d.loot.valuable;
        if (loot.treasures == null) loot.treasures = d.loot.treasures;
        drops.shinyOneIn = Math.max(1, drops.shinyOneIn);
        hatching.slots = Math.max(1, Math.min(3, hatching.slots));
        progress.maxLevel = Math.max(1, Math.min(200, progress.maxLevel));
        progress.maxOwned = Math.max(1, progress.maxOwned);
        loot.maxRadius = Math.max(1, Math.min(24, loot.maxRadius));
    }

    private static double[] fit(double[] a, double[] def) {
        return a == null || a.length < Rank.values().length ? def : a;
    }
}
