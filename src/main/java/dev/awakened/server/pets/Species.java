package dev.awakened.server.pets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** Alle Wesen-Arten mit Werten, Beschreibung und Modell. Neue Arten nur hinten anfuegen. */
public enum Species {
    // ---- SELTEN
    MOOSLING("Moosling", Rarity.SELTEN, Element.NATUR, "Trägt einen kleinen Garten auf dem Panzer und gießt ihn jeden Morgen selbst.",
            "sweet_berries", "moss_block", Models::moosling, false, 1.0, "entity.turtle.ambient_land", 1.2f,
            "A=moss_block,B=lime_wool,C=pink_concrete,D=green_concrete,E=green_concrete,G=ochre_froglight",
            "A=warped_wart_block,B=light_blue_wool,C=magenta_concrete,D=cyan_concrete,E=cyan_terracotta,G=pearlescent_froglight",
            Skill.PANZERSTOSS, Talent.SPUERNASE, 0, b(Stat.RUESTUNG, 1, 0.04), b(Stat.STAND, 0.05, 0.002)),
    ASCHEPIEP("Aschepiep", Rarity.SELTEN, Element.FEUER, "Schlüpfte aus einem Ei, das jemand in der Glut vergessen hatte. Piept, wenn es knistert.",
            "melon_seeds", "fire_charge", Models::aschepiep, false, 0.9, "entity.baby_chicken.ambient", 1.1f,
            "A=yellow_concrete,B=white_wool,C=orange_concrete,D=red_concrete,G=shroomlight",
            "A=gray_concrete,B=light_gray_wool,C=light_blue_concrete,D=cyan_concrete,G=sea_lantern",
            Skill.FLAMMENSTOSS, Talent.SPUERNASE, 0, b(Stat.BRAND, 0.2, 0.004), b(Stat.FALL, 1, 0.04)),
    TALERHUPF("Talerhupf", Rarity.SELTEN, Element.GOLD, "Hört eine fallende Münze durch drei Wände. Schläft nur auf Gold gut.",
            "gold_nugget", "raw_gold", Models::talerhupf, false, 0.95, "entity.frog.ambient", 1.2f,
            "A=lime_concrete,B=yellow_concrete,C=pink_concrete,D=green_concrete,G=gold_block",
            "A=purple_concrete,B=magenta_concrete,C=pink_concrete,D=black_concrete,G=emerald_block",
            Skill.MUENZHAGEL, Talent.GOLDNASE, 0, b(Stat.GLUECK, 0.5, 0.025)),
    WOLKSCHAF("Wolkschaf", Rarity.SELTEN, Element.WOLKE, "Wird bei Regen schwerer und bei guter Laune leichter. Niest manchmal Nieselregen.",
            "wheat", "white_wool", Models::wolkschaf, true, 1.0, "entity.sheep.ambient", 1.5f,
            "A=white_wool,B=smooth_sandstone,C=pink_concrete,D=gray_concrete,G=ochre_froglight",
            "A=pink_wool,B=white_concrete,C=magenta_concrete,D=purple_concrete,G=pearlescent_froglight",
            Skill.WOLKENSTOSS, Talent.SAMMLER, 0, b(Stat.FALL, 2, 0.08), b(Stat.SPRUNG, 0.03, 0.001)),
    SPORLI("Sporli", Rarity.SELTEN, Element.GIFT, "Behauptet, ein ganz normaler Pilz zu sein. Niemand glaubt es, weil er dabei kichert.",
            "brown_mushroom", "red_mushroom", Models::sporli, false, 0.95, "block.fungus.step", 1.3f,
            "A=red_concrete,B=mushroom_stem,C=pink_concrete,D=brown_concrete,G=verdant_froglight",
            "A=blue_concrete,B=white_concrete,C=light_blue_concrete,D=cyan_terracotta,G=sea_lantern",
            Skill.SPORENWOLKE, Talent.SAMMLER, 0, b(Stat.LEBEN, 1, 0.03)),
    PERLOTTER("Perlotter", Rarity.SELTEN, Element.WASSER, "Hält seine Perle beim Schlafen fest im Arm. Tauscht sie gegen nichts auf der Welt.",
            "cod", "prismarine_shard", Models::perlotter, false, 1.0, "entity.dolphin.ambient", 1.6f,
            "A=brown_concrete,B=white_terracotta,C=light_blue_concrete,D=brown_terracotta,G=pearlescent_froglight",
            "A=cyan_concrete,B=light_blue_concrete,C=white_concrete,D=blue_concrete,G=ochre_froglight",
            Skill.FLUTWELLE, Talent.SPUERNASE, 0, b(Stat.SCHWIMMEN, 0.15, 0.005), b(Stat.ATEM, 1, 0.03)),
    HONIGBRUMMER("Honigbrummer", Rarity.SELTEN, Element.HONIG, "Kugelrund vor Honig und trotzdem erstaunlich flink, wenn es nach Blumen duftet.",
            "honey_bottle", "honeycomb", Models::honigbrummer, true, 0.95, "entity.bee.pollinate", 1.4f,
            "A=yellow_concrete,B=orange_concrete,C=pink_concrete,D=brown_concrete,E=white_stained_glass,G=honeycomb_block",
            "A=pink_concrete,B=magenta_concrete,C=red_concrete,D=purple_concrete,E=pink_stained_glass,G=pearlescent_froglight",
            Skill.HONIGSCHUSS, Talent.SAMMLER, 0, b(Stat.BERGBAU, 0.04, 0.0015)),

    // ---- EPISCH
    GLUTWELPE("Glutwelpe", Rarity.EPISCH, Element.FEUER, "Ein Drachenkind, das beim Niesen Funken sprüht und sich jedes Mal dafür entschuldigt.",
            "blaze_powder", "blaze_powder", Models::glutwelpe, true, 1.0, "entity.blaze.ambient", 1.8f,
            "A=red_concrete,B=orange_concrete,C=red_nether_bricks,D=black_concrete,G=shroomlight",
            "A=gray_concrete,B=light_gray_concrete,C=crying_obsidian,D=purple_concrete,G=sea_lantern",
            Skill.FLAMMENSTOSS, Talent.JAGDGLUECK, 0, b(Stat.SCHADEN, 0.5, 0.02), b(Stat.BRAND, 0.3, 0.005)),
    REIFLING("Reifling", Rarity.EPISCH, Element.EIS, "Haucht Eisblumen an jedes Fenster. Schmilzt nur dahin, wenn man ihn krault.",
            "snowball", "blue_ice", Models::reifling, true, 1.0, "block.glass.step", 1.6f,
            "A=light_blue_concrete,B=white_concrete,C=blue_concrete,D=light_blue_stained_glass,G=packed_ice",
            "A=white_concrete,B=pink_wool,C=pink_concrete,D=pink_stained_glass,G=pearlescent_froglight",
            Skill.EISZAPFEN, Talent.JAGDGLUECK, 0, b(Stat.RUESTUNG, 1, 0.05), b(Stat.HAERTE, 0.5, 0.02)),
    MONDHASE("Lunahopp", Rarity.EPISCH, Element.MOND, "Springt nachts so hoch, dass er den Mond anstupsen kann. Sagt er zumindest.",
            "glow_berries", "quartz", Models::mondhase, false, 1.0, "entity.rabbit.ambient", 1.4f,
            "A=white_concrete,B=light_gray_wool,C=pink_concrete,D=gray_concrete,G=ochre_froglight",
            "A=blue_concrete,B=light_blue_wool,C=cyan_concrete,D=black_concrete,G=ochre_froglight",
            Skill.MONDSCHEIN, Talent.JAGDGLUECK, 0, b(Stat.SPRUNG, 0.06, 0.002), b(Stat.TEMPO, 0.02, 0.0007)),
    FUNKELFUCHS("Funkelfuchs", Rarity.EPISCH, Element.BLITZ, "Sein Schweif knistert, wenn er lügt. Er lügt sehr gern und sehr schlecht.",
            "chicken", "lightning_rod", Models::funkelfuchs, false, 1.0, "entity.fox.ambient", 1.4f,
            "A=orange_concrete,B=white_concrete,C=red_concrete,D=brown_terracotta,G=yellow_concrete",
            "A=cyan_concrete,B=white_concrete,C=blue_concrete,D=blue_concrete,G=sea_lantern",
            Skill.KETTENFUNKE, Talent.SPUERNASE, 0, b(Stat.ANGRIFFSTEMPO, 0.03, 0.001), b(Stat.TEMPO, 0.02, 0.0005)),
    DUESTERPFOTE("Düsterpfote", Rarity.EPISCH, Element.SCHATTEN, "Schläft in deinem Schatten und beschwert sich, wenn du dich bewegst.",
            "salmon", "ink_sac", Models::duesterpfote, false, 0.95, "entity.baby_cat.purr", 1.1f,
            "A=polished_blackstone,B=gray_concrete,C=purple_concrete,D=black_concrete,G=amethyst_block",
            "A=white_concrete,B=light_gray_concrete,C=red_concrete,D=gray_concrete,G=shroomlight",
            Skill.SCHATTENKRALLE, Talent.JAGDGLUECK, 0, b(Stat.SCHLEICHEN, 0.08, 0.003), b(Stat.SCHADEN, 0.5, 0.015)),
    STERNQUALLE("Sternqualle", Rarity.EPISCH, Element.STERN, "Fiel eines Nachts ins Meer und hat seitdem vor, wieder nach oben zu schweben.",
            "tropical_fish", "glow_ink_sac", Models::sternqualle, true, 1.0, "entity.squid.ambient", 1.6f,
            "A=light_blue_stained_glass,B=light_blue_concrete,C=blue_concrete,D=magenta_concrete,G=sea_lantern",
            "A=pink_stained_glass,B=pink_concrete,C=magenta_concrete,D=orange_concrete,G=ochre_froglight",
            Skill.STERNENREGEN, Talent.LERNFREUDE, 0.03, b(Stat.ATEM, 1, 0.04), b(Stat.GLUECK, 0.5, 0.01)),
    RUNENKAUZ("Runenkauz", Rarity.EPISCH, Element.RUNE, "Hat jedes Buch im Verlies gelesen. Verbessert dich ungefragt, aber meistens richtig.",
            "rabbit", "enchanted_book", Models::runenkauz, true, 1.0, "entity.parrot.ambient", 0.7f,
            "A=brown_terracotta,B=smooth_sandstone,C=orange_concrete,D=brown_concrete,G=sea_lantern",
            "A=light_gray_concrete,B=white_concrete,C=yellow_concrete,D=gray_concrete,G=amethyst_block",
            Skill.RUNENBLITZ, Talent.LERNFREUDE, 0.06, b(Stat.REICHWEITE, 0.2, 0.006)),

    // ---- LEGENDAER
    BOENLING("Böenling", Rarity.LEGENDAER, Element.STURM, "Wurde in einem Gewitter geboren und hat den Donner für Beifall gehalten.",
            "pumpkin_pie", "trident", Models::boenling, true, 1.0, "entity.breeze.idle_ground", 1.5f,
            "A=cyan_concrete,B=white_concrete,C=light_blue_concrete,D=white_wool,G=yellow_concrete",
            "A=gray_concrete,B=light_gray_concrete,C=black_concrete,D=black_wool,G=magenta_concrete",
            Skill.KETTENFUNKE, Talent.JAGDGLUECK, 0, b(Stat.TEMPO, 0.03, 0.001), b(Stat.ANGRIFFSTEMPO, 0.03, 0.001), b(Stat.FALL, 2, 0.05)),
    PRISMLING("Prismling", Rarity.LEGENDAER, Element.KRISTALL, "Bricht das Licht in Farben, für die es noch keine Namen gibt. Übt fleißig das Benennen.",
            "amethyst_shard", "amethyst_cluster", Models::prismling, true, 1.0, "block.amethyst_block.chime", 1.3f,
            "A=purple_concrete,B=magenta_terracotta,C=amethyst_block,D=black_concrete,G=pearlescent_froglight",
            "A=green_concrete,B=lime_wool,C=emerald_block,D=black_concrete,G=verdant_froglight",
            Skill.PRISMENSCHILD, Talent.SCHATZSINN, 0, b(Stat.RUESTUNG, 1.5, 0.06), b(Stat.BERGBAU, 0.05, 0.002)),
    LEERLING("Leerling", Rarity.LEGENDAER, Element.LEERE, "Stammt aus der Stille zwischen den Welten. Ist hier das erste Mal nicht allein.",
            "chorus_fruit", "ender_eye", Models::leerling, true, 1.0, "entity.enderman.ambient", 1.8f,
            "A=black_concrete,B=crying_obsidian,C=purple_concrete,D=black_concrete,G=magenta_concrete",
            "A=white_concrete,B=light_gray_concrete,C=light_blue_concrete,D=gray_concrete,G=sea_lantern",
            Skill.LEERENSOG, Talent.SCHATZSINN, 0, b(Stat.SCHADEN, 1, 0.03), b(Stat.REICHWEITE, 0.2, 0.008)),
    STERNENWAL("Sternenwal", Rarity.LEGENDAER, Element.STERN, "So groß wie ein Brotlaib und singt Lieder, die älter sind als die Berge.",
            "kelp", "nautilus_shell", Models::sternenwal, true, 1.0, "entity.dolphin.ambient_water", 0.6f,
            "A=blue_concrete,B=light_blue_concrete,C=purple_concrete,D=black_concrete,G=ochre_froglight",
            "A=purple_concrete,B=pink_concrete,C=magenta_concrete,D=black_concrete,G=sea_lantern",
            Skill.STERNENREGEN, Talent.SAMMLER, 0.04, b(Stat.LEBEN, 2, 0.05), b(Stat.GLUECK, 1, 0.02)),

    // ---- MYTHISCH
    MORGENWYRM("Morgenwyrm", Rarity.MYTHISCH, Element.LICHT, "Der Älteste aller Drachen hat beschlossen, noch einmal klein anzufangen. Bei dir.",
            "golden_apple", "dragon_breath", Models::morgenwyrm, true, 0.9, "entity.ender_dragon.ambient", 1.9f,
            "A=white_concrete,B=yellow_concrete,C=gold_block,D=orange_concrete,G=ochre_froglight",
            "A=gray_concrete,B=red_concrete,C=netherite_block,D=red_concrete,G=shroomlight",
            Skill.MORGENROETE, Talent.URINSTINKT, 0.08, b(Stat.SCHADEN, 1.5, 0.04), b(Stat.LEBEN, 2, 0.06), b(Stat.RUESTUNG, 1, 0.04)),
    STERNENKITZ("Sternenkitz", Rarity.MYTHISCH, Element.MOND, "Wo es geht, wachsen Lichter statt Fußspuren. Es hat sich dir nur zeigen wollen.",
            "golden_carrot", "nether_star", Models::sternenkitz, false, 0.95, "block.amethyst_block.resonate", 1.2f,
            "A=smooth_sandstone,B=white_concrete,C=pink_concrete,D=brown_terracotta,G=sea_lantern",
            "A=blue_concrete,B=light_blue_concrete,C=magenta_concrete,D=black_concrete,G=pearlescent_froglight",
            Skill.MONDSCHEIN, Talent.URINSTINKT, 0.1, b(Stat.TEMPO, 0.04, 0.001), b(Stat.GLUECK, 1, 0.03), b(Stat.LEBEN, 2, 0.05));

    // ---------------------------------------------------------------- Seltenheit

    public enum Rarity {
        SELTEN("Selten", ChatFormatting.AQUA, 2.2, 10, 40, 120, 200, "Verliese ab Rang F"),
        EPISCH("Episch", ChatFormatting.LIGHT_PURPLE, 2.8, 25, 60, 180, 350, "Verliese ab Rang F, öfter ab Rang C"),
        LEGENDAER("Legendär", ChatFormatting.GOLD, 3.4, 60, 90, 260, 600, "Verliese ab Rang F, öfter ab Rang A"),
        MYTHISCH("Mythisch", ChatFormatting.RED, 4.2, 150, 140, 400, 1000, "Nur Verliese der Ränge S bis SSS");

        public final String title, where;
        public final ChatFormatting color;
        /** Grundschaden, Essenz beim Freilassen, Kosten Stufe 2 und 3, Brutpunkte. */
        public final double damage;
        public final int essence, evolve2, evolve3, hatch;

        Rarity(String title, ChatFormatting color, double damage, int essence, int evolve2, int evolve3, int hatch, String where) {
            this.title = title; this.color = color; this.damage = damage; this.essence = essence;
            this.evolve2 = evolve2; this.evolve3 = evolve3; this.hatch = hatch; this.where = where;
        }
    }

    public enum Element {
        FEUER("Feuer", 0xFF6A1A, ChatFormatting.RED, "Es ist angenehm warm."),
        EIS("Eis", 0x9FE3FF, ChatFormatting.AQUA, "Deine Finger werden kalt."),
        STURM("Sturm", 0x6FD0E8, ChatFormatting.DARK_AQUA, "Man hört leises Grollen darin."),
        KRISTALL("Kristall", 0xC58BFF, ChatFormatting.LIGHT_PURPLE, "Es klingt, wenn man es antippt."),
        LEERE("Leere", 0x7A1FA8, ChatFormatting.DARK_PURPLE, "Es ist schwerer, als es sein dürfte."),
        MOND("Mond", 0xDDE6FF, ChatFormatting.WHITE, "Im Dunkeln schimmert es sanft."),
        NATUR("Natur", 0x5FBF3F, ChatFormatting.GREEN, "Es riecht nach Wald nach dem Regen."),
        BLITZ("Blitz", 0xFFE54A, ChatFormatting.YELLOW, "Es kribbelt beim Anfassen."),
        SCHATTEN("Schatten", 0x3A2350, ChatFormatting.DARK_GRAY, "Es wirft zwei Schatten."),
        GOLD("Gold", 0xFFC93C, ChatFormatting.GOLD, "Es klimpert, wenn man es schüttelt."),
        WOLKE("Wolke", 0xF4F8FF, ChatFormatting.WHITE, "Es wiegt fast nichts."),
        STERN("Stern", 0x7FB8FF, ChatFormatting.BLUE, "Kleine Lichter kreisen darunter."),
        GIFT("Pilz", 0x8FD14F, ChatFormatting.GREEN, "Es kichert. Ganz sicher."),
        WASSER("Wasser", 0x3FA7E0, ChatFormatting.BLUE, "Es rauscht wie eine Muschel."),
        RUNE("Rune", 0x54F0C8, ChatFormatting.DARK_AQUA, "Zeichen wandern über die Schale."),
        HONIG("Honig", 0xFFB52E, ChatFormatting.GOLD, "Es klebt ein bisschen."),
        LICHT("Licht", 0xFFE9A8, ChatFormatting.YELLOW, "Ein Herzschlag, ruhig wie der Morgen.");

        public final String title, hint;
        public final int rgb;
        public final ChatFormatting color;

        Element(String title, int rgb, ChatFormatting color, String hint) { this.title = title; this.rgb = rgb; this.color = color; this.hint = hint; }
    }

    public enum Skill {
        FLAMMENSTOSS("Flammenstoß", "Feuerball, der das Ziel in Brand setzt", 70),
        EISZAPFEN("Eiszapfen", "Verlangsamt und schwächt das Ziel", 70),
        KETTENFUNKE("Kettenfunke", "Blitz, der auf weitere Gegner überspringt", 80),
        PRISMENSCHILD("Prismenschild", "Splitter treffen das Ziel, du erhältst Absorption", 100),
        LEERENSOG("Leerensog", "Zieht Gegner zusammen und reißt an ihnen", 110),
        MONDSCHEIN("Mondschein", "Lichtstrahl, der dich ein wenig heilt", 80),
        SPORENWOLKE("Sporenwolke", "Vergiftet Gegner in einer kleinen Wolke", 90),
        PANZERSTOSS("Panzerstoß", "Rammt das Ziel und stößt es zurück", 80),
        SCHATTENKRALLE("Schattenkralle", "Schneller Hieb, stark gegen verletzte Ziele", 55),
        MUENZHAGEL("Münzhagel", "Drei schnelle Münzwürfe", 75),
        WOLKENSTOSS("Wolkenstoß", "Windstoß, der Gegner wegpustet", 85),
        STERNENREGEN("Sternenregen", "Sterne fallen auf eine kleine Fläche", 110),
        FLUTWELLE("Flutwelle", "Welle, die bremst, schiebt und dich etwas heilt", 95),
        RUNENBLITZ("Runenblitz", "Markiert das Ziel und trifft es durch jede Rüstung", 75),
        HONIGSCHUSS("Honigschuss", "Klebt Gegner fest", 80),
        MORGENROETE("Morgenröte", "Lichtwelle, die Gegner verbrennt und dich heilt", 120);

        public final String title, desc;
        public final int cooldown;

        Skill(String title, String desc, int cooldown) { this.title = title; this.desc = desc; this.cooldown = cooldown; }
    }

    public enum Talent {
        SPUERNASE("Spürnase", "findet manchmal doppelte Beute", 0.05),
        SAMMLER("Sammler", "größere Sammelreichweite, findet etwas mehr", 0.04),
        JAGDGLUECK("Jagdglück", "findet öfter doppelte Beute", 0.06),
        LERNFREUDE("Lernfreude", "doppelte Beute und zusätzliche Erfahrung", 0.04),
        GOLDNASE("Goldnase", "doppelte Beute und klimperndes Gold", 0.09),
        SCHATZSINN("Schatzsinn", "doppelte Beute und ganz selten ein Schatz", 0.06),
        URINSTINKT("Urinstinkt", "sehr gute Beute und manchmal ein Schatz", 0.10);

        public final String title, desc;
        public final double chance;

        Talent(String title, String desc, double chance) { this.title = title; this.desc = desc; this.chance = chance; }
    }

    /** Passive Werte fuer den Besitzer. percent = Anzeige in Prozent. */
    public enum Stat {
        LEBEN("Leben", false), RUESTUNG("Rüstung", false), HAERTE("Rüstungshärte", false), TEMPO("Lauftempo", true),
        SCHADEN("Angriffsschaden", false), GLUECK("Glück", false), SPRUNG("Sprungkraft", true), FALL("sichere Fallhöhe", false),
        BERGBAU("Abbautempo", true), ANGRIFFSTEMPO("Angriffstempo", true), BRAND("kürzer brennen", true), STAND("Standfestigkeit", true),
        SCHWIMMEN("Schwimmtempo", true), ATEM("Atemluft", false), SCHLEICHEN("Schleichtempo", true), REICHWEITE("Reichweite", false);

        public final String title;
        public final boolean percent;

        Stat(String title, boolean percent) { this.title = title; this.percent = percent; }
    }

    /** Bonus = base + perLevel * Level, mal 1 / 1,15 / 1,3 je Stufe. */
    public record Buff(Stat stat, double base, double perLevel) {
        public double value(int level, int stage) { return (base + perLevel * level) * (1 + 0.15 * (stage - 1)); }
    }

    private static Buff b(Stat s, double base, double per) { return new Buff(s, base, per); }

    // ---------------------------------------------------------------- Felder

    public final String title, desc, food, icon, sound;
    public final float pitch;
    public final Rarity rarity;
    public final Element element;
    public final boolean flyer;
    public final double size;
    public final Skill skill;
    public final Talent talent;
    /** Zusaetzliche System-EXP bei Level 1; steigt bis Level 60 auf das Doppelte. */
    public final double xpBonus;
    public final List<Buff> buffs;
    public final Map<Character, String> palette, shinyPalette;
    private final Supplier<Model> modelMaker;
    private Model model;
    private final Map<String, BlockState> states = new HashMap<>();

    Species(String title, Rarity rarity, Element element, String desc, String food, String icon, Supplier<Model> model, boolean flyer, double size,
            String sound, float pitch, String palette, String shiny, Skill skill, Talent talent, double xpBonus, Buff... buffs) {
        this.title = title; this.rarity = rarity; this.element = element; this.desc = desc; this.food = food; this.icon = icon;
        this.modelMaker = model; this.flyer = flyer; this.size = size; this.sound = sound; this.pitch = pitch;
        this.palette = parse(palette); this.shinyPalette = parse(shiny);
        this.skill = skill; this.talent = talent; this.xpBonus = xpBonus; this.buffs = List.of(buffs);
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Species byId(String id) {
        if (id == null) return null;
        for (Species s : values()) if (s.id().equalsIgnoreCase(id) || s.title.equalsIgnoreCase(id)) return s;
        return null;
    }

    public Model model() {
        if (model == null) model = modelMaker.get();
        return model;
    }

    public String block(char key, boolean shiny) {
        if (key == 'K') return "black_concrete";
        if (key == 'W') return "white_concrete";
        String s = (shiny ? shinyPalette : palette).get(key);
        return s == null ? palette.getOrDefault(key, "white_concrete") : s;
    }

    public BlockState state(char key, boolean shiny) {
        return states.computeIfAbsent(block(key, shiny), id -> {
            Identifier i = Identifier.withDefaultNamespace(id);
            return (BuiltInRegistries.BLOCK.containsKey(i) ? BuiltInRegistries.BLOCK.getValue(i) : Blocks.SMOOTH_STONE).defaultBlockState();
        });
    }

    public static Item item(String id, Item fallback) {
        Identifier i = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        return i != null && BuiltInRegistries.ITEM.containsKey(i) ? BuiltInRegistries.ITEM.getValue(i) : fallback;
    }

    public Item iconItem() { return item(icon, Items.PAPER); }
    public Item foodItem() { return item(food, Items.APPLE); }

    private static Map<Character, String> parse(String s) {
        Map<Character, String> m = new HashMap<>();
        for (String p : s.split(",")) m.put(p.charAt(0), p.substring(2).trim());
        return m;
    }
}
