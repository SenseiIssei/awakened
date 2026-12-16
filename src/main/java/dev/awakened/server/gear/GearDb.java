package dev.awakened.server.gear;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Verzeichnis aller Teile, Sets und Relikte (nur Beschreibungen, die Wirkung steht in den Klassen daneben). */
public final class GearDb {
    private GearDb() {}

    public static final Map<String, GearDef> ITEMS = new LinkedHashMap<>();
    public static final Map<String, SetDef> SETS = new LinkedHashMap<>();

    public static GearDef item(String id) { return id == null ? null : ITEMS.get(id.toLowerCase()); }
    public static SetDef set(String id) { return id == null ? null : SETS.get(id.toLowerCase()); }

    public static List<GearDef> list(Predicate<GearDef> f) {
        List<GearDef> out = new ArrayList<>();
        for (GearDef d : ITEMS.values()) if (!d.admin && f.test(d)) out.add(d);
        return out;
    }

    /** Sets ohne die Admin-Sets (Sammlung, Menues). */
    public static List<SetDef> visibleSets() {
        List<SetDef> out = new ArrayList<>();
        for (SetDef s : SETS.values()) if (!s.admin()) out.add(s);
        return out;
    }

    static GearDef reg(String id, String name, GearType t, Realm r, Rarity min, Item base) {
        GearDef d = new GearDef(id, name, t, r, min, base);
        if (ITEMS.put(id, d) != null) throw new IllegalStateException("Doppelte Id " + id);
        return d;
    }

    // ---------------------------------------------------------------- Ruestungssets

    private static final GearType[] PARTS = {GearType.HELM, GearType.BRUST, GearType.BEINE, GearType.SCHUHE};
    private static final String[] SUFFIX = {"_helm", "_brust", "_beine", "_schuhe"};

    static final Item[] LEATHER = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
    static final Item[] CHAIN = {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
    static final Item[] COPPER = {Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS};
    static final Item[] GOLD = {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
    static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
    static final Item[] DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
    static final Item[] NETHERITE = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};

    static SetDef set(String id, String name, Realm realm, Rarity min, Item[] base, int dye,
                            ResourceKey<TrimMaterial> mat, ResourceKey<TrimPattern> pat,
                            String helm, String chest, String legs, String boots, String two, String four, String flavor) {
        SetDef s = new SetDef(id, name, realm, two, four);
        String[] names = {helm, chest, legs, boots};
        for (int i = 0; i < 4; i++) {
            GearDef d = reg(id + SUFFIX[i], names[i], PARTS[i], realm, min, base[i]).flavor(flavor);
            d.dye = dye;
            d.trimMat = mat;
            d.trimPat = pat;
            d.set = s;
            s.pieces.add(d);
        }
        SETS.put(id, s);
        return s;
    }

    private static void sets() {
        set("sternentreiber", "Sternentreiber", Realm.WRACK, Rarity.SELTEN, LEATHER, 0x1E2A52, TrimMaterials.QUARTZ, TrimPatterns.BOLT,
                "Treibvisier", "Schubpanzer", "Schwebhose", "Düsenstiefel",
                "Springe in der Luft noch einmal (4 s). Fallschaden sinkt um 60 %.",
                "Nach dem zweiten Sprung schlägt die Landung ein: zieht Gegner heran und trifft sie hart.",
                "Die Triebwerke kennen den Weg nach Hause.");
        set("huellenbrecher", "Hüllenbrecher", Realm.WRACK, Rarity.EPISCH, IRON, -1, TrimMaterials.AMETHYST, TrimPatterns.SILENCE,
                "Hüllenhelm", "Hüllenpanzer", "Hüllenschienen", "Hüllentritt",
                "Schildladung: alle 12 s eine Ladung (höchstens 2). Jede frisst einen Teil eines Treffers.",
                "Drei Ladungen. Eine verbrauchte Ladung schlägt als Kettenblitz auf vier Gegner zurück.",
                "Geschmiedet aus der Wand, die als letzte hielt.");
        set("tiefengaenger", "Tiefengänger", Realm.TIDE, Rarity.SELTEN, LEATHER, 0x0E5A63, TrimMaterials.DIAMOND, TrimPatterns.TIDE,
                "Tiefenhaube", "Tiefenrock", "Tiefenhose", "Watstiefel",
                "Atme unter Wasser. Deine Treffer durchnässen und bremsen, im Regen triffst du härter.",
                "Schleiche 1,5 s und lass los: eine Flutwelle rollt nach vorn (10 s).",
                "Auf dem Grund brennt noch Licht.");
        set("salzkoenig", "Salzkönig", Realm.TIDE, Rarity.EPISCH, CHAIN, -1, TrimMaterials.QUARTZ, TrimPatterns.COAST,
                "Salzkrone", "Salzharnisch", "Salzschienen", "Salzsohlen",
                "Treffer legen Salzkruste auf das Ziel (höchstens 5). Je Kruste triffst du es 3 % härter.",
                "Die fünfte Kruste zerspringt: schwerer Schaden am Ziel und Splitter für alle daneben.",
                "Sein Reich versank, seine Krone nicht.");
        set("taktgeber", "Taktgeber", Realm.COG, Rarity.EPISCH, COPPER, -1, TrimMaterials.GOLD, TrimPatterns.WAYFINDER,
                "Takthaube", "Taktbrust", "Taktbeine", "Taktschritt",
                "Schlage ohne Pause: jede halbe Sekunde ein Takt, je Takt 3 % mehr Schaden, höchstens 8.",
                "Der achte Takt dehnt die Zeit: Gegner ringsum werden zäh, du wirst schnell (30 s).",
                "Eins. Zwei. Drei. Jetzt.");
        set("federwerk", "Federwerk", Realm.COG, Rarity.SELTEN, GOLD, -1, TrimMaterials.COPPER, TrimPatterns.SHAPER,
                "Federhelm", "Federkürass", "Federbeine", "Federstiefel",
                "Sprinten spannt die Feder. Der nächste Hieb entlädt sie: bis 50 % mehr Schaden und Stoß.",
                "Eine volle Feder schleudert Zahnräder, die 3 s um dich kreisen (6 s).",
                "Wer stehen bleibt, läuft ab.");
        set("blutpakt", "Blutpakt", Realm.BLOOD, Rarity.EPISCH, LEATHER, 0x5A0C16, TrimMaterials.REDSTONE, TrimPatterns.RIB,
                "Paktmaske", "Paktgewand", "Paktbeine", "Paktschuhe",
                "Deine Hiebe treffen 15 % härter und kosten höchstens alle halbe Sekunde 3 % Leben (nicht unter 35 %).",
                "Der Zoll sammelt sich. Besiegte Gegner zahlen 40 % zurück, zehn Leben bersten als Blutnova.",
                "Unterschrieben wird immer mit links.");
        set("schattenchor", "Schattenchor", Realm.BLOOD, Rarity.EPISCH, NETHERITE, -1, TrimMaterials.NETHERITE, TrimPatterns.VEX,
                "Chorhaube", "Chormantel", "Chorbeine", "Chorsohlen",
                "Manche Hiebe (15 %) wiederholt ein Schatten von dir eine Sekunde später.",
                "Unter 40 % Leben zerfällst du in Schatten: 3 s unsichtbar, Gegner verlieren dich (40 s).",
                "Sie singen deinen Namen eine Oktave zu tief.");
        set("titanenhaut", "Titanenhaut", Realm.TOMB, Rarity.SELTEN, DIAMOND, -1, TrimMaterials.IRON, TrimPatterns.RAISER,
                "Titanenschädel", "Titanenrumpf", "Titanenkeulen", "Titanentritt",
                "Wer 1 s stillsteht, wird zu Stein: 12 % weniger Schaden und kein Rückstoß.",
                "In Stein speicherst du 40 % des Schadens. Dein nächster Hieb entlädt ihn als Beben.",
                "Berge haben auch Haut.");
        set("duenenruf", "Dünenruf", Realm.TOMB, Rarity.EPISCH, LEATHER, 0xC9A85C, TrimMaterials.GOLD, TrimPatterns.DUNE,
                "Dünenschleier", "Dünenumhang", "Dünentuch", "Dünenläufer",
                "In Bewegung umgibt dich ein Sandsturm, der Gegner bremst und schmirgelt.",
                "Besiegte Gegner lassen den Sturm wachsen. Ist er groß, lenkt er jedes vierte Geschoss ab.",
                "Die Wüste antwortet, wenn man freundlich fragt.");
    }

    // ---------------------------------------------------------------- Waffen

    private static void weapons() {
        // Sternenwrack
        reg("sternensplitter", "Sternensplitter", GearType.SCHWERT, Realm.WRACK, Rarity.EPISCH, Items.DIAMOND_SWORD)
                .passive("Der erste Hieb gegen ein unverletztes Ziel trifft 20 % härter.")
                .active("Splitterfächer", 10, "Fünf Lichtsplitter fliegen im Fächer nach vorn.")
                .flavor("Ein Stück Himmel, das keiner zurückwollte.");
        reg("kometenfaust", "Kometenfaust", GearType.STREITKOLBEN, Realm.WRACK, Rarity.LEGENDAER, Items.MACE)
                .passive("Hiebe aus dem Fall zünden einen Sternenring.")
                .active("Einschlag", 16, "Spring hoch und schlage als Komet ein.").move()
                .flavor("Sie wartet nur auf den richtigen Winkel.");
        reg("plasmasehne", "Plasmasehne", GearType.BOGEN, Realm.WRACK, Rarity.EPISCH, Items.BOW)
                .passive("Jeder dritte Treffer springt als Funke auf zwei Gegner über.")
                .active("Plasmasalve", 14, "Drei Strahlen durchschlagen alles in gerader Linie.")
                .flavor("Die Sehne ist heißer als der Pfeil.");
        reg("orbitstab", "Orbitstab", GearType.STAB, Realm.WRACK, Rarity.LEGENDAER, Items.GOLDEN_SWORD).model("end_rod")
                .passive("Jeder fünfte Hieb hebt das Ziel vom Boden.")
                .active("Schwerpunkt", 20, "Eine Schwerkraftkugel zieht Gegner zusammen und platzt.")
                .flavor("Alles fällt. Die Frage ist nur, wohin.");
        reg("rumpfplatte", "Rumpfplatte", GearType.SCHILD, Realm.WRACK, Rarity.SELTEN, Items.SHIELD)
                .passive("Nach einem Block trifft dein nächster Hieb 30 % härter (3 s).")
                .active("Druckwelle", 12, "Stößt Gegner vor dir zurück.")
                .flavor("Sektor sieben, Außenwand, leicht verbeult.");
        reg("ionendolch", "Ionendolch", GearType.DOLCH, Realm.WRACK, Rarity.EPISCH, Items.DIAMOND_SWORD).model("iron_sword")
                .passive("Treffer in den Rücken richten 25 % mehr Schaden an.")
                .active("Phasensprung", 12, "Spring hinter das Ziel. Dein nächster Hieb trifft 40 % härter.").move()
                .flavor("Die Klinge kommt vor der Hand an.");
        reg("bugspeer", "Bugspeer", GearType.SPEER, Realm.WRACK, Rarity.SELTEN, Items.IRON_SPEAR)
                .passive("Im Sprint triffst du 15 % härter.")
                .active("Rammstoß", 10, "Stürm vor und durchbohre alles auf dem Weg.").move()
                .flavor("Zeigte einst zur Milchstraße.");

        // Ertrunkene Stadt
        reg("gezeitenklinge", "Gezeitenklinge", GearType.SCHWERT, Realm.TIDE, Rarity.EPISCH, Items.DIAMOND_SWORD)
                .passive("Treffer durchnässen: das Ziel wird langsamer.")
                .active("Flutschnitt", 12, "Eine Welle rollt los, trifft und schiebt.")
                .flavor("Sie wird zweimal am Tag schwerer.");
        reg("ankeraxt", "Ankeraxt", GearType.AXT, Realm.TIDE, Rarity.EPISCH, Items.IRON_AXE)
                .passive("Gebremste Ziele nehmen 20 % mehr Schaden.")
                .active("Ankerwurf", 14, "Zieht bis zu drei Gegner zu dir heran.")
                .flavor("Das Schiff ist fort, der Anker blieb.");
        reg("korallenspeer", "Korallenspeer", GearType.SPEER, Realm.TIDE, Rarity.SELTEN, Items.GOLDEN_SPEAR)
                .passive("Treffer vergiften manchmal (20 %).")
                .active("Korallenwald", 16, "Korallen wachsen am Ziel, halten und stechen.")
                .flavor("Er wächst, wenn man ihn nicht ansieht.");
        reg("tiefenzorn", "Zorn der Tiefe", GearType.DREIZACK, Realm.TIDE, Rarity.LEGENDAER, Items.TRIDENT)
                .passive("In Wasser oder Regen triffst du 25 % härter. Kehrt zurück, wenn man ihn wirft.")
                .active("Malstrom", 18, "Ein Wirbel um dich zieht Gegner heran und wirft sie in die Luft.")
                .flavor("Das Meer vergisst keinen Namen.");
        reg("perlenbogen", "Perlenbogen", GearType.BOGEN, Realm.TIDE, Rarity.SELTEN, Items.BOW)
                .passive("Besiegte Gegner heilen dich ein wenig.")
                .active("Perlenregen", 16, "Perlen prasseln auf die Stelle, auf die du zielst.")
                .flavor("Jede Perle war einmal ein Wunsch.");
        reg("muschelschild", "Muschelschild", GearType.SCHILD, Realm.TIDE, Rarity.EPISCH, Items.SHIELD)
                .passive("Ein Block heilt dich ein wenig.")
                .active("Perlmutt", 25, "Eine Schale aus Perlmutt schützt dich 8 s lang.")
                .flavor("Halte sie ans Ohr, dann hörst du die Stadt.");
        reg("tintendolch", "Tintendolch", GearType.DOLCH, Realm.TIDE, Rarity.SELTEN, Items.STONE_SWORD)
                .passive("Treffer schwächen manchmal (15 %).")
                .active("Tintenwolke", 20, "Gegner ringsum erblinden, du verschwindest 3 s.")
                .flavor("Schreibt nur in Wasser.");

        // Uhrwerkfestung
        reg("sekundenzeiger", "Sekundenzeiger", GearType.DOLCH, Realm.COG, Rarity.LEGENDAER, Items.GOLDEN_SWORD)
                .passive("Jeder weitere Hieb auf dasselbe Ziel trifft 3 % härter, höchstens 15 %.")
                .active("Zurückspulen", 25, "Kehre dorthin zurück, wo du vor 3 s warst, mit etwas verlorenem Leben.").move()
                .flavor("Es gibt immer noch eine Sekunde.");
        reg("zahnradaxt", "Zahnradaxt", GearType.AXT, Realm.COG, Rarity.EPISCH, Items.COPPER_AXE)
                .passive("Besiegte Gegner verkürzen die Abklingzeit um 1 s.")
                .active("Zahnradwurf", 10, "Ein Zahnrad fliegt hinaus und wieder zurück.")
                .flavor("Einundvierzig Zähne, einer fehlt.");
        reg("dampfhammer", "Dampfhammer", GearType.STREITKOLBEN, Realm.COG, Rarity.SELTEN, Items.MACE)
                .passive("Jeder vierte Hieb lässt Dampf ab und trifft alles daneben.")
                .active("Überdruck", 12, "Ein Stoß Dampf verbrüht und schwächt Gegner vor dir.")
                .flavor("Ventil bitte nicht öffnen.");
        reg("federarmbrust", "Federarmbrust", GearType.ARMBRUST, Realm.COG, Rarity.EPISCH, Items.CROSSBOW)
                .passive("Treffer aus mehr als 12 Blöcken richten 20 % mehr Schaden an.")
                .active("Geschützkern", 24, "Ein Uhrwerk-Geschütz feuert 8 s lang auf Gegner in der Nähe.")
                .flavor("Zieht sich selbst auf und hört nie damit auf.");
        reg("pendelklinge", "Pendelklinge", GearType.SCHWERT, Realm.COG, Rarity.SELTEN, Items.COPPER_SWORD)
                .passive("Jeder zweite Hieb trifft 25 % härter.")
                .active("Pendelschlag", 9, "Drei weite Schwünge, links, rechts, links.")
                .flavor("Hin ist der Anfang von her.");
        reg("ventilstab", "Ventilstab", GearType.STAB, Realm.COG, Rarity.SELTEN, Items.COPPER_SWORD).model("lightning_rod")
                .passive("Hiebe verbrühen das Ziel.")
                .active("Dampfmine", 8, "Legt eine Mine, höchstens drei. Wer hineinläuft, bereut es.")
                .flavor("Zischt, wenn Ärger kommt.");
        reg("uhrwerkschild", "Uhrwerkschild", GearType.SCHILD, Realm.COG, Rarity.LEGENDAER, Items.SHIELD)
                .passive("Geblockte Angreifer werden langsamer.")
                .active("Zeitblase", 28, "4 s lang kriecht alles um dich herum.")
                .flavor("Darin ist es immer kurz vor zwölf.");

        // Blutkathedrale
        reg("kelchdolch", "Kelchdolch", GearType.DOLCH, Realm.BLOOD, Rarity.LEGENDAER, Items.GOLDEN_SWORD)
                .passive("2 % Lebensraub.")
                .active("Opfer", 22, "Gib 15 % deines Lebens: 6 s lang 25 % mehr Schaden und 4 % Lebensraub.")
                .flavor("Er ist nie ganz leer.");
        reg("letzte_messe", "Letzte Messe", GearType.SCHWERT, Realm.BLOOD, Rarity.LEGENDAER, Items.NETHERITE_SWORD)
                .passive("Ziele unter 30 % Leben nehmen 25 % mehr Schaden.")
                .active("Kreuzsichel", 12, "Zwei Blutsicheln schneiden über Kreuz durch alles.")
                .flavor("Amen sagt die Klinge.");
        reg("beichtaxt", "Beichtaxt", GearType.AXT, Realm.BLOOD, Rarity.EPISCH, Items.NETHERITE_AXE)
                .passive("Ziele unter der Hälfte ihres Lebens nehmen 15 % mehr Schaden.")
                .active("Urteil", 18, "Zeichnet ein Ziel. Nach 3 s trifft es 35 % deines Schadens noch einmal.")
                .flavor("Sie hört alles und verzeiht nichts.");
        reg("orgelpfeife", "Orgelpfeife", GearType.STAB, Realm.BLOOD, Rarity.EPISCH, Items.IRON_SWORD).model("breeze_rod")
                .passive("Besiegte Gegner klingen nach und treffen den nächsten.")
                .active("Dreiklang", 14, "Drei Klangringe laufen nach außen.")
                .flavor("Tief genug, um Knochen zu stimmen.");
        reg("rosendorn", "Rosendorn", GearType.BOGEN, Realm.BLOOD, Rarity.EPISCH, Items.BOW)
                .passive("Treffer bluten manchmal nach (20 %).")
                .active("Rosenfessel", 16, "Dornen halten das Ziel und zwei Gegner daneben fest.")
                .flavor("Geschnitzt aus dem Strauch im Kreuzgang.");
        reg("buntglasschild", "Buntglasschild", GearType.SCHILD, Realm.BLOOD, Rarity.EPISCH, Items.SHIELD)
                .passive("Ein Block wirft Splitter auf den Angreifer.")
                .active("Scherbensturm", 14, "Scherben fliegen nach allen Seiten.")
                .flavor("Zeigt einen Heiligen, den keiner kennt.");
        reg("totenglocke", "Totenglocke", GearType.STREITKOLBEN, Realm.BLOOD, Rarity.EPISCH, Items.MACE)
                .passive("Nach einem Sieg läufst du 4 s schneller.")
                .active("Geläut", 18, "Der Klang trifft, schwächt und treibt Gegner auseinander.")
                .flavor("Sie schlägt immer einmal zu oft.");

        // Titanengrab
        reg("sandkoenig", "Sandkönig", GearType.SCHWERT, Realm.TOMB, Rarity.LEGENDAER, Items.GOLDEN_SWORD)
                .passive("Gebremste Ziele nehmen 15 % mehr Schaden.")
                .active("Sandhose", 18, "5 s lang wirbelt ein Sandsturm mit dir mit.")
                .flavor("Sein Thron war eine Düne.");
        reg("obeliskenstab", "Obeliskenstab", GearType.STAB, Realm.TOMB, Rarity.LEGENDAER, Items.STONE_SWORD).model("blaze_rod")
                .passive("Wer 1 s stillsteht, trifft beim nächsten Hieb 30 % härter.")
                .active("Obelisk", 16, "Ein Obelisk stürzt auf die Stelle, auf die du zielst.")
                .flavor("Die Schrift liest sich von oben.");
        reg("skarabaeenbogen", "Skarabäenbogen", GearType.BOGEN, Realm.TOMB, Rarity.LEGENDAER, Items.BOW)
                .passive("Treffer lassen Käfer zurück, die 4 s lang nagen.")
                .active("Käferschwarm", 14, "Fünf Käfer suchen sich ihre Ziele.")
                .flavor("Im Griff raschelt es.");
        reg("titanenkeil", "Titanenkeil", GearType.AXT, Realm.TOMB, Rarity.EPISCH, Items.DIAMOND_AXE)
                .passive("Bosse und Eliten nehmen 20 % mehr Schaden.")
                .active("Erdspalt", 12, "Der Boden reißt in gerader Linie auf.")
                .flavor("War einmal ein Fingernagel.");
        reg("sonnenarmbrust", "Sonnenarmbrust", GearType.ARMBRUST, Realm.TOMB, Rarity.LEGENDAER, Items.CROSSBOW)
                .passive("Brennende Ziele nehmen 15 % mehr Schaden.")
                .active("Sonnenstrahl", 16, "Ein Strahl verbrennt alles in gerader Linie.")
                .flavor("Geladen mit einem Mittag.");
        reg("grabwaechter", "Grabwächter", GearType.SPEER, Realm.TOMB, Rarity.EPISCH, Items.DIAMOND_SPEAR)
                .passive("Treffer bremsen das Ziel.")
                .active("Sturzstoß", 14, "Spring auf dein Ziel und stoße zu.").move()
                .flavor("Er steht noch Wache, auch ohne Wächter.");
        reg("bindenklinge", "Bindenklinge", GearType.DOLCH, Realm.TOMB, Rarity.SELTEN, Items.IRON_SWORD)
                .passive("Treffer fesseln manchmal (10 %).")
                .active("Binden", 10, "Leinen schießen hervor und halten das Ziel fest.")
                .flavor("Nur lose umwickelt.");

        // Ohne Reich
        reg("grenzklinge", "Grenzklinge", GearType.SCHWERT, null, Rarity.GEWOEHNLICH, Items.IRON_SWORD)
                .passive("Gegner aus Gates nehmen 5 % mehr Schaden.")
                .active("Grenzschritt", 10, "Ein schneller Schritt nach vorn, der alles streift.").move()
                .flavor("Für alle, die zum ersten Mal hindurchgehen.");
        reg("grenzaxt", "Grenzaxt", GearType.AXT, null, Rarity.GEWOEHNLICH, Items.IRON_AXE)
                .active("Rundschlag", 9, "Trifft alles um dich herum.")
                .flavor("Ehrlich und schwer.");
        reg("torhammer", "Torhammer", GearType.STREITKOLBEN, null, Rarity.GEWOEHNLICH, Items.MACE)
                .active("Bodenschlag", 12, "Erschüttert den Boden vor dir.")
                .flavor("Klopft an und wartet nicht.");
        reg("torspeer", "Torspeer", GearType.SPEER, null, Rarity.GEWOEHNLICH, Items.IRON_SPEAR)
                .active("Lichtlanze", 8, "Ein Stich, der weit hinausreicht.")
                .flavor("Reicht bis auf die andere Seite.");
        reg("wegdolch", "Wegdolch", GearType.DOLCH, null, Rarity.GEWOEHNLICH, Items.IRON_SWORD)
                .active("Dreistich", 8, "Drei schnelle Stiche auf das Ziel vor dir.")
                .flavor("Passt in jeden Stiefel.");
        reg("wanderbogen", "Wanderbogen", GearType.BOGEN, null, Rarity.GEWOEHNLICH, Items.BOW)
                .active("Dreierschuss", 10, "Drei Lichtpfeile in schneller Folge.")
                .flavor("Hat schon viele Wege gesehen.");
        reg("riegelarmbrust", "Riegelarmbrust", GearType.ARMBRUST, null, Rarity.GEWOEHNLICH, Items.CROSSBOW)
                .active("Sprengbolzen", 12, "Ein Bolzen, der beim Aufprall platzt.")
                .flavor("Sperrig, aber verlässlich.");
        reg("irrlichtstab", "Irrlichtstab", GearType.STAB, null, Rarity.GEWOEHNLICH, Items.IRON_SWORD).model("stick")
                .active("Irrlicht", 4, "Ein Irrlicht sucht sich den nächsten Gegner.")
                .flavor("Wer ihm folgt, kommt selten an.");
        reg("wachschild", "Wachschild", GearType.SCHILD, null, Rarity.GEWOEHNLICH, Items.SHIELD)
                .active("Schildstoß", 12, "Stößt alles um dich herum zurück.")
                .flavor("Stand lange an einem Tor.");
        reg("tiefenpicke", "Tiefenpicke", GearType.WERKZEUG, null, Rarity.SELTEN, Items.DIAMOND_PICKAXE)
                .passive("Baut 20 % schneller ab.")
                .active("Grabrausch", 40, "8 s lang gräbst du viel schneller.")
                .flavor("Findet immer noch eine Schicht.");
    }

    // ---------------------------------------------------------------- Relikte

    static GearDef relic(String id, String name, Realm realm, Rarity min, String model, String effect, String flavor) {
        return reg(id, name, GearType.RELIKT, realm, min, Items.TRIAL_KEY).model(model).passive(effect).flavor(flavor);
    }

    private static void relics() {
        relic("sternenkern", "Sternenkern", Realm.WRACK, Rarity.EPISCH, "nether_star", "Dein Mana füllt sich schneller.", "Noch warm.");
        relic("schwerelinse", "Schwerelinse", Realm.WRACK, Rarity.SELTEN, "ender_pearl", "40 % weniger Fallschaden.", "Wer hindurchsieht, wiegt weniger.");
        relic("funkenspule", "Funkenspule", Realm.WRACK, Rarity.LEGENDAER, "copper_bulb", "Hiebe springen manchmal (6 %) als Funke über.", "Knistert im Schlaf.");
        relic("perlauge", "Perlauge", Realm.TIDE, Rarity.SELTEN, "heart_of_the_sea", "Atme unter Wasser und schwimme schneller.", "Es blinzelt bei Ebbe.");
        relic("gezeitenglas", "Gezeitenglas", Realm.TIDE, Rarity.EPISCH, "glass_bottle", "8 s ohne Treffer: du heilst langsam.", "Darin steigt und fällt ein winziges Meer.");
        relic("ankerherz", "Ankerherz", Realm.TIDE, Rarity.SELTEN, "nautilus_shell", "Weniger Rückstoß.", "Schlägt einmal je Flut.");
        relic("uhrfeder", "Uhrfeder", Realm.COG, Rarity.SELTEN, "clock", "Etwas schnellere Hiebe.", "Immer gespannt.");
        relic("zahnkranz", "Zahnkranz", Realm.COG, Rarity.LEGENDAER, "copper_grate", "Kürzere Abklingzeiten.", "Greift in alles.");
        relic("messingauge", "Messingauge", Realm.COG, Rarity.EPISCH, "spyglass", "Mehr Geschoss-Schaden.", "Sieht nur, was sich bewegt.");
        relic("blutphiole", "Blutphiole", Realm.BLOOD, Rarity.EPISCH, "dragon_breath", "Besiegte Gegner heilen dich ein wenig.", "Nicht schütteln.");
        relic("dornenkranz", "Dornenkranz", Realm.BLOOD, Rarity.LEGENDAER, "wither_rose", "Unter 35 % Leben nimmst du weniger Schaden.", "Blüht nur im Ernstfall.");
        relic("rubinscherbe", "Rubinscherbe", Realm.BLOOD, Rarity.SELTEN, "resin_brick", "Mehr Krit-Chance.", "Aus dem Fenster über dem Altar.");
        relic("skarabaeusauge", "Skarabäusauge", Realm.TOMB, Rarity.SELTEN, "spider_eye", "Mehr EXP.", "Es sieht, was du lernst.");
        relic("stundensand", "Stundensand", Realm.TOMB, Rarity.EPISCH, "sand", "Frisst alle 15 s einen kleinen Teil eines Treffers.", "Rieselt nach oben.");
        relic("titanenknochen", "Titanenknochen", Realm.TOMB, Rarity.LEGENDAER, "bone", "Mehr Leben.", "Der kleinste, den man fand.");
        relic("glueckspfennig", "Glückspfennig", null, Rarity.GEWOEHNLICH, "raw_gold", "Mehr Fundglück bei Ausrüstung.", "Kopf, jedes Mal.");
        relic("irrlicht", "Gefangenes Irrlicht", null, Rarity.SELTEN, "glowstone_dust", "Du siehst im Dunkeln.", "Es summt, wenn es dunkel wird.");
        relic("wegstein", "Wegstein", null, Rarity.GEWOEHNLICH, "flint", "Etwas schnellerer Schritt.", "Zeigt immer nach vorn.");
        relic("seelenlaterne", "Seelenlaterne", null, Rarity.EPISCH, "soul_lantern", "Eliten und Bosse hinterlassen manchmal einen Seelenkern.", "Wer hineinsieht, wird angesehen.");
        relic("torsiegel", "Torsiegel", null, Rarity.MYTHISCH, "echo_shard", "Mehr Schaden, mehr Leben, kürzere Abklingzeiten.", "Es gibt genau ein Tor, zu dem es passt.");
    }

    static {
        sets();
        weapons();
        relics();
        GearSets.register();
        GearArms.register();
        GearTalismans.register();
        GearUniques.register();
        GearPrunkWaffen.register();
        GearPrunkArme.register();
        GearPrunkNeu.register();
        GearPrunkSets.register();
        GearPrunkSets2.register();
        GearSets3.register();
        GearDrache.register();
        GearBezwinger.register();
        GearAnime.register();
        GearGott.register();
        GearSchatten.register();
        GearEngel.register();
        GearWabe.register();
    }
}
