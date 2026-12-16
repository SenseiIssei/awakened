package dev.awakened.server.enchants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.awakened.server.enchants.Kind.*;
import static dev.awakened.server.enchants.Tier.*;

/**
 * Alle eigenen Verzauberungen. Die Id (Kleinbuchstaben des Namens) steht in
 * custom_data der Items und Buecher, deshalb Namen der Konstanten nie aendern.
 */
public enum Ench {
    // Simple
    GLOWING("Leuchten", SIMPLE, 1, HELMET, "Ein Irrlicht schwebt neben dir und macht dir die Dunkelheit hell."),
    AQUATIC("Aquatisch", SIMPLE, 1, HELMET, "Eine Luftblase trägt dich unter Wasser, stößt dich voran und platzt gegen Feinde."),
    HASTE("Eile", SIMPLE, 3, TOOL, "Abbauen im Takt: nach acht Blöcken in Folge kommst du in einen Arbeitsrausch."),
    EXPERIENCE("Erfahrung", SIMPLE, 5, TOOL, "Erze lösen Wissensfunken, die zu dir fliegen. Serien machen sie größer."),
    HEADHUNTER("Kopfjäger", SIMPLE, 3, WEAPON, "Chance auf den Kopf des Gegners. Der Kopf schwebt als Trophäe und beißt zu."),
    FEATHERWEIGHT("Federgewicht", SIMPLE, 3, WEAPON, "Chance, dass eine Federklinge nach vorne durch die Reihen fliegt."),
    SPRINGS("Federn", SIMPLE, 3, BOOTS, "Doppelsprung mit Druckwelle. Springe in der Luft noch einmal."),
    MAGNET("Magnet", SIMPLE, 3, BOOTS, "Zieht Items und Erfahrung zu dir und zerrt an gepanzerten Gegnern. Schleichen schaltet es aus."),
    SOFT_LANDING("Katzenpfote", SIMPLE, 3, BOOTS, "Federt Stürze ab. Die Wucht wandert als Krallenhieb in deinen nächsten Treffer."),
    FROST_ARROWS("Frostpfeile", SIMPLE, 3, BOW, "Chance auf Eiskristalle im Ziel, die kurz darauf zersplittern."),
    STEADY("Standfest", SIMPLE, 3, LEGS, "Wer still steht, verankert sich: kein Rückstoß, der Angreifer prallt ab."),
    DIGGER("Goldgräber", SIMPLE, 3, SHOVEL, "Beim Graben glitzert manchmal eine Fundstelle in der Nähe. Grab sie schnell aus."),

    // Unique
    AUTOSMELT("Autoschmelzen", UNIQUE, 1, TOOL, "Ein Schmelzstrahl schmilzt Erze und Sand und frisst sich in die nächsten Blöcke."),
    TELEPATHY("Telepathie", UNIQUE, 1, TOOL, "Drops fliegen sichtbar in dein Inventar, auch was in der Nähe liegt."),
    VENOM("Gift", UNIQUE, 3, WEAPON, "Chance auf Sporen, die am Gegner zehren und auf Nachbarn überspringen."),
    ICICLE("Eisklinge", UNIQUE, 3, SWORD, "Chance, das Ziel mit Eisketten an den Boden zu fesseln."),
    MOLTEN("Geschmolzen", UNIQUE, 4, ARMOR, "Chance, dass dem Angreifer Lava entgegenspritzt und der Boden unter ihm glüht."),
    IMPLANTS("Implantate", UNIQUE, 3, HELMET, "Sammelt Reserven aus Zeit und Siegen und speist dich, wenn du hungrig wirst."),
    GEARS("Gangwerk", UNIQUE, 3, BOOTS, "Beim Laufen schaltest du Gang um Gang hoch. Im höchsten Gang rammst du Gegner."),
    POISON_ARROWS("Giftpfeile", UNIQUE, 3, BOW, "Chance auf eine Giftwolke, die mit dem Ziel mitwandert."),
    LUMBERJACK("Holzfäller", UNIQUE, 1, AXE, "Fällt verbundene Stämme. Der Baum kippt nach vorne. Schleichen schaltet es aus."),
    HARVESTER("Erntesegen", UNIQUE, 1, HOE, "Erntet und pflanzt 3x3. Jede dritte Ernte läuft als Welle weiter."),
    PATCHWORK("Flickwerk", UNIQUE, 3, ANY, "Nadel und Faden flicken das Teil. Kurz vor dem Zerbrechen rettet eine Notnaht."),
    NIGHT_HUNTER("Nachtjäger", UNIQUE, 3, WEAPON, "Nachts und im Blutmond: jeder vierte Treffer ruft einen Schattenbiss."),
    UNDEAD_BANE("Grablicht", UNIQUE, 5, WEAPON, "Jeder dritte Treffer auf Untote entzündet ein Grablicht, das alle Untoten versengt."),
    FROST_STEP("Frostschritt", UNIQUE, 2, BOOTS, "Wasser gefriert unter dir. Deine Spur aus Reif bremst Verfolger."),
    SPRINTER("Windhose", UNIQUE, 3, LEGS, "Beim Sprinten schneller und über ganze Blöcke. Hinter dir dreht sich eine Windhose."),
    ANGLER("Glücksfang", UNIQUE, 3, FISHING, "Chance auf einen zusätzlichen Fang. Jeder fünfte Extra-Fang ist ein ganzer Schwarm."),
    REBOUND("Abpraller", UNIQUE, 3, SHIELD, "Blocken stößt zurück. Der dritte Block entlädt sich als Stoßkegel."),

    // Elite
    BLIND("Blendung", ELITE, 3, WEAPON, "Chance auf einen Lichtblitz: der Gegner verliert dich und schlägt daneben."),
    WITHERING("Verwelken", ELITE, 5, WEAPON, "Chance auf eine Welkblüte, die am Gegner wächst und aufplatzt."),
    FROZEN("Eisig", ELITE, 3, ARMOR, "Chance, dass dein Angreifer zu einer Eisstatue erstarrt."),
    OBSIDIAN_SHIELD("Obsidianschild", ELITE, 1, ARMOR, "Schluckt Feuer und schmiedet daraus Obsidiansplitter, die je einen Treffer fangen."),
    CLEAVE("Spalten", ELITE, 5, AXE, "Ein Riss läuft durch den Boden und spaltet alle neben dem Ziel, zweimal."),
    EXPLOSIVE("Explosiv", ELITE, 1, PICKAXE, "Sprengt 3x3 Blöcke. Chance auf eine Nachladung in die Tiefe."),
    HUNTER("Jäger", ELITE, 5, BOW, "Pfeile markieren Beute. Markierte leiden mehr, die Marke springt beim Tod weiter."),
    LIGHTNING_ARROWS("Blitzpfeile", ELITE, 3, BOW, "Chance, dass der Pfeil zum Blitzableiter wird und dreimal entlädt."),
    TREASURE("Schatzsucher", ELITE, 3, TOOL, "Seltene Funde beim Abbauen und eine Wünschelrute, die zum nächsten Erz zeigt."),
    ANGELIC("Engel", ELITE, 3, ARMOR, "Sinkt dein Leben, schweben Engelsfedern herab. Fang sie, um dich zu heilen."),
    SCAVENGER("Plünderer", ELITE, 3, WEAPON, "Chance auf doppelte Beute als goldene Fontäne."),
    FIRST_STRIKE("Erstschlag", ELITE, 3, WEAPON, "Ist das Ziel unverletzt, schlagen drei Schattenhiebe nach."),
    MANA_THIEF("Manadieb", ELITE, 3, WEAPON, "Chance auf eine Manakugel aus dem Gegner. Ist dein Mana voll, zerplatzt sie in ihm."),
    LAVA_WALKER("Glutläufer", ELITE, 1, BOOTS, "Lava wird unter dir kurz zu Obsidian, Dampfstöße treffen Gegner am Ufer."),
    GRAPPLE("Harpune", ELITE, 2, BOW, "Chance, das Ziel am Seil zu dir zu reißen. Schwere Gegner ziehen dich hin."),
    TREASURE_SENSE("Schatzgespür", ELITE, 1, HELMET, "Zeigt volle Truhen im Dungeon mit einem Lichtstrahl und einem Klingen."),
    SPIKES("Stachelschild", ELITE, 3, SHIELD, "Beim Blocken schießen Stacheln im Fächer nach vorne."),
    BULLDOZER("Bagger", ELITE, 1, SHOVEL, "Gräbt 3x3 und schleudert den Aushub als Erdklumpen. Schleichen schaltet es aus."),
    CRYSTAL_ARROWS("Kristallpfeile", ELITE, 3, BOW, "Chance auf eine Kristallmine am Einschlag, die zersplittert, sobald ein Gegner kommt."),
    ROOT_GRIP("Wurzelgriff", ELITE, 3, BOW, "Chance, dass Wurzeln das Ziel halten und Nachbarn heranziehen."),
    THUNDER_LANDING("Donnerlandung", ELITE, 3, BOOTS, "Schleichend aufkommen: halber Sturzschaden und ein Donnerschlag um dich."),
    ECHO_MINE("Echoschlag", ELITE, 3, PICKAXE, "Chance, dass ein Echo gleiche Blöcke dahinter nachbricht. Schleichen schaltet es aus."),
    RUNE_CIRCLE("Runenkreis", ELITE, 3, LEGS, "Stillstehen zeichnet einen Runenkreis, der schützt und Gegner versengt."),
    SHADOW_STEP("Schattenschritt", ELITE, 3, BOOTS, "Zweimal schnell schleichen: du trittst hinter den Gegner im Blick."),

    // Ultimate
    LIFESTEAL("Lebensraub", ULTIMATE, 5, SWORD, "Chance auf eine Seelenkugel, die zu dir zurückfliegt und heilt. Andere können sie abfangen."),
    BLEED("Bluten", ULTIMATE, 6, AXE, "Chance auf eine Wunde. Wer sich bewegt, blutet doppelt und zieht eine Spur."),
    DODGE("Ausweichen", ULTIMATE, 5, ARMOR, "Chance, zur Seite zu huschen. Dein Trugbild zerplatzt und blendet den Angreifer."),
    ARMORED("Gepanzert", ULTIMATE, 4, ARMOR, "Stahlsplitter umkreisen dich. Jeder fängt einen Nahkampftreffer ab und wächst nach."),
    TANK("Panzer", ULTIMATE, 4, ARMOR, "Schwere Hiebe verpuffen an Platten. Nach drei davon stampfst du den Boden."),
    OVERLOAD("Überladung", ULTIMATE, 3, ARMOR, "Zusätzliche Herzen. Mit vollem Leben geladen, entlädt sich der nächste Treffer."),
    DRUNK("Betrunken", ULTIMATE, 3, HELMET, "+5 % Schaden je Stufe. Torkelnde Faust: jeder dritte Hieb ist ein Taumelschlag, der auch dich schwanken lässt."),
    ROCKET_ESCAPE("Raketenflucht", ULTIMATE, 3, BOOTS, "Wird dein Leben knapp, schießt dich eine Rakete in die Höhe. Danach schwebst du langsam herab."),
    EXPLOSIVE_ARROWS("Explosive Pfeile", ULTIMATE, 3, BOW, "Chance auf eine Explosion ohne Blockschaden, die Splitterbomben streut."),
    PIERCING("Durchschlag", ULTIMATE, 5, BOW, "Pfeile bohren Panzerplatten ab. Die Rüstung des Ziels fehlt einige Sekunden."),
    FRENZY("Raserei", ULTIMATE, 3, SWORD, "Treffer-Serien schüren die Wut. Ab fünf fliegt mit jedem Hieb eine rote Sichel."),
    LIGHTNING("Blitzschlag", ULTIMATE, 3, WEAPON, "Chance auf eine Gewitterwolke, die dem Gegner folgt und dreimal einschlägt."),
    VEIN("Erzader", ULTIMATE, 3, PICKAXE, "Baut verbundenes Erz ab, der Nachhall zeigt die nächste Ader. Schleichen schaltet es aus."),
    SOUL_SIPHON("Seelensog", ULTIMATE, 3, CHEST, "Seelen Gefallener fliegen zu dir und heilen. Überschuss wird zur Seelenflamme."),
    THIRST("Wissensdurst", ULTIMATE, 3, HELMET, "+6 % EXP vom System je Stufe. Siege sammeln Runen bis zur Erleuchtung."),
    ARROW_FAN("Pfeilfächer", ULTIMATE, 3, BOW, "Chance, dass sich dein Pfeil in einen leuchtenden Fächer teilt."),
    BULWARK("Bollwerk", ULTIMATE, 3, LEGS, "Schleichen hebt einen Schildwall. Loslassen stößt das Gefangene zurück."),
    WHIRLWIND("Wirbelhieb", ULTIMATE, 3, AXE, "Alle paar Sekunden kreist deine Axt einmal um dich und trifft alle."),
    BLADE_DANCE("Klingentanz", ULTIMATE, 3, SWORD, "Chance auf schwebende Klingen, die sich mit jedem Hieb auf das Ziel stürzen."),
    ICE_PRISON("Eisgefängnis", ULTIMATE, 3, WEAPON, "Chance, das Ziel zwischen Eissäulen einzuschließen, die am Ende zerspringen."),
    EARTH_SPLITTER("Erdspalter", ULTIMATE, 3, AXE, "Chance auf einen aufbrechenden Spalt, der nach vorne läuft und Gegner hochwirft."),
    STARFALL("Sternenfall", ULTIMATE, 3, HELMET, "Wirst du getroffen: Chance, dass Sterne auf die Gegner um dich stürzen."),
    RETURN_ARROW("Heimkehrpfeil", ULTIMATE, 2, BOW, "Pfeile im Block kehren zu dir zurück und treffen alles auf dem Weg."),
    LIGHT_WOLF("Lichtwolf", ULTIMATE, 3, CHEST, "Chance, dass ein Wolf aus Licht für dich kämpft."),
    BLOOD_MOON_BLADE("Blutmondklinge", ULTIMATE, 3, SWORD, "Treffer füllen einen roten Mond. Ist er voll, schneidet er im Kreis. Nachts doppelt so schnell."),
    LIGHT_PARRY("Lichtparade", ULTIMATE, 3, SHIELD, "Im letzten Moment geblockt: eine Lichtwelle blendet und trifft die Angreifer."),

    // Legendary
    EXECUTE("Hinrichtung", LEGENDARY, 5, SWORD, "Unter 30 % Leben fällt ein Fallbeil. Stirbt das Ziel, erstarren Zeugen vor Schreck."),
    DEATHBRINGER("Todesbringer", LEGENDARY, 3, WEAPON, "Chance auf eine Todesuhr: dein Schaden schlägt nach zwei Sekunden noch einmal zu."),
    GUARDIANS("Wächter", LEGENDARY, 3, ARMOR, "Chance, dass ein Eisengolem mit einem Aufschlag landet und Gegner auf sich zieht."),
    HOLY_SHIELD("Heiliger Schutz", LEGENDARY, 4, ARMOR, "Chance auf eine Lichtkuppel, die dich und Freunde darin heilt."),
    THORN_CROWN("Dornenkrone", LEGENDARY, 3, ARMOR, "Dornen schlagen zurück. Nach dem dritten Mal birst die ganze Krone."),
    REVENGE("Rache", LEGENDARY, 3, ARMOR, "Wird dein Leben knapp, explodiert die Rüstung und ein Rachegeist jagt den Angreifer."),
    DEMON_SLASH("Dämonenhieb", LEGENDARY, 4, WEAPON, "Chance auf eine Sichel aus Seelenfeuer, die durch alle Gegner schneidet."),
    BARBARIAN("Barbar", LEGENDARY, 4, AXE, "Chance, Bewaffnete zu entwaffnen. Gegen Wehrlose baut sich ein Kriegsschrei auf."),
    GIANT_SLAYER("Riesentöter", LEGENDARY, 5, SWORD, "Fünf Treffer auf Elite oder Boss rufen ein Riesenschwert vom Himmel."),
    CHAIN_SPARK("Kettenblitz", LEGENDARY, 3, SWORD, "Chance auf einen Blitzbogen, der von Gegner zu Gegner springt."),
    TIME_WARP("Zeitriss", LEGENDARY, 2, HELMET, "Wird dein Leben knapp, steht die Zeit um dich still. Schaden staut sich auf."),
    HOMING("Zielsucher", LEGENDARY, 2, BOW, "Pfeile lenken zum nächsten Gegner und ziehen einen Lichtschweif."),
    SOULBOUND("Seelengebunden", LEGENDARY, 1, ANY, "Bleibt beim Tod bei dir. Ein Seelenlicht weist den Weg zum Todesort."),
    PET_WHISPER("Wesenflüsterer", LEGENDARY, 3, HELMET, "Deine Wesen sind 10 % stärker je Stufe, nach einem Sieg kurz noch mehr."),
    BERSERK("Berserker", LEGENDARY, 3, CHEST, "Je weniger Leben, desto mehr Schaden. Blutzorn brüllt, wenn es knapp wird."),
    MIRROR("Spiegelhaut", LEGENDARY, 2, CHEST, "Chance, Geschosse an einem Spiegel zurückzuwerfen."),
    PORTAL_ARROW("Portalpfeil", LEGENDARY, 2, BOW, "Chance, dass sich Portale um das Ziel öffnen und Pfeile nachschicken."),
    BLACK_HOLE("Schwarzes Loch", LEGENDARY, 3, WEAPON, "Chance auf einen Schlund, der Gegner einsaugt und in sich zusammenfällt."),
    HOUR_BREAK("Stundenbruch", LEGENDARY, 3, SWORD, "Chance, das Ziel 1,5 s aus der Zeit zu schlagen. Aller Schaden trifft danach auf einmal."),
    MIRROR_ARMOR("Spiegelpanzer", LEGENDARY, 3, CHEST, "Alle paar Sekunden fängt ein Spiegelbild einen Treffer und wirft ihn zurück."),
    PHANTOM_COPY("Phantomkopie", LEGENDARY, 3, LEGS, "Wirst du getroffen: Chance auf ein Abbild, das Gegner anlockt und zerplatzt."),
    SUN_LANCE("Sonnenlanze", LEGENDARY, 3, WEAPON, "Chance auf einen Lichtspeer durch alles vor dir. Im Sprint doppelt so oft."),
    GHOST_STEED("Geisterross", LEGENDARY, 1, LEGS, "Dreimal schnell schleichen ruft ein Geisterross. Nicht im Dungeon."),
    MAGMA_DRILL("Magmabohrer", LEGENDARY, 3, PICKAXE, "Jeder zwölfte Block feuert einen Bohrstrahl in die Tiefe. Schleichen schaltet es aus."),

    // Heroic
    GODLY_OVERLOAD("Göttliche Überladung", HEROIC, 3, CHEST, "Viele Herzen und ein Heiligenschein, der einen schweren Treffer schluckt."),
    BLOODBATH("Blutbad", HEROIC, 3, SWORD, "Chance auf einen Blutsee: Gegner darin bluten, du heilst dich darin."),
    TITAN("Titan", HEROIC, 2, CHEST, "Wirst du schwer getroffen, wächst du zum Titan mit bebenden Schritten."),
    SOUL_REAPER("Seelenernte", HEROIC, 3, WEAPON, "Siege binden Seelen an dich. Jeder Treffer schickt eine davon als Schädel los."),
    EARTHQUAKE("Erdbeben", HEROIC, 1, PICKAXE, "Baut 5x5 ab und wirft Gegner in der Nähe hoch."),
    DIVINE_LIGHTNING("Göttlicher Blitz", HEROIC, 3, BOW, "Chance auf eine Lichtsäule, deren Bögen mehrere Gegner treffen."),
    PHOENIX("Phönix", HEROIC, 1, CHEST, "Überlebt einen tödlichen Treffer. Flammenflügel entfachen alles um dich."),
    BLINK_ARROW("Blinkpfeil", HEROIC, 1, BOW, "Schleichend geschossen: teleportiert dich zum Einschlag."),
    VOID_BLADE("Leerenschnitt", HEROIC, 3, SWORD, "Jeder Treffer reißt einen Spalt auf, der kurz darauf durch jede Rüstung kollabiert."),
    METEOR("Meteorschlag", HEROIC, 3, AXE, "Chance auf einen glühenden Brocken vom Himmel, der einen Krater hinterlässt."),
    WRATH("Zorn des Königs", HEROIC, 3, WEAPON, "Jeder zehnte Treffer setzt dir eine Krone auf und löst eine Druckwelle aus."),
    DRAGON_SKIN("Drachenhaut", HEROIC, 3, CHEST, "Schluckt Feuer, Explosionen und Magie. Dein nächster Hieb speit es als Flammenatem aus."),
    DEATH_NOVA("Todesnova", HEROIC, 3, SWORD, "Besiegte Gegner vergehen in einer Nova, die alle um sie trifft."),
    STORM_RIDER("Sturmreiter", HEROIC, 3, ELYTRA, "Im Flug: Schleichen stößt dich vorwärts, Blitze zucken auf Gegner unter dir."),
    STORM_HEART("Gewitterherz", HEROIC, 3, CHEST, "Treffer laden Blitzkugeln um dich, die von selbst auf Gegner überspringen."),
    WORLD_CUT("Weltenschnitt", HEROIC, 3, SWORD, "Alle paar Sekunden zieht dein Hieb einen Schnitt, der verzögert aufreißt."),
    ECLIPSE("Sonnenfinsternis", HEROIC, 3, HELMET, "Wird dein Leben knapp, verdunkelt eine Kuppel die Sinne aller Gegner darin."),
    ETERNAL_WINTER("Ewiger Winter", HEROIC, 3, BOOTS, "In der Nähe von Gegnern pulst ein Schneesturm. Jeder dritte Puls friert sie fest."),
    STAR_BOW("Sternenbogen", HEROIC, 3, BOW, "Jeder vierte Pfeiltreffer zeichnet ein Sternbild, das nacheinander einschlägt."),
    // Bogen fuer die Gruppe
    MEND_ARROW("Heilpfeil", SIMPLE, 3, BOW, "Pfeile auf Mitspieler heilen sie um 2, 3 oder 4 Herzen statt zu verletzen."),
    ALLY_LEAP("Gefährtensprung", ELITE, 3, BOW, "Triffst du einen Mitspieler, springst du sofort zu ihm. Abklingzeit 10, 7 oder 4 s."),
    SNARE_ARROW("Fesselpfeil", ELITE, 3, BOW, "Chance, das Ziel zu fesseln: stark verlangsamt für 2 bis 3 s."),
    KEEPAWAY("Abstandshalter", ELITE, 3, BOW, "Mit dem Bogen in der Hand: Chance, Nahkämpfer, die dich treffen, weit wegzustoßen."),
    BLOOD_ARROW("Blutpfeil", ULTIMATE, 4, BOW, "Chance, dass dein Pfeiltreffer dich um ein Viertel des Schadens heilt."),
    MARKSMAN("Meisterschütze", LEGENDARY, 3, BOW, "Kopftreffer richten 25, 40 oder 60 % mehr Schaden an.");

    public final String id;
    public final String title;
    public final Tier tier;
    public final int max;
    public final Kind kind;
    public final String desc;

    Ench(String title, Tier tier, int max, Kind kind, String desc) {
        this.id = name().toLowerCase(Locale.ROOT);
        this.title = title;
        this.tier = tier;
        this.max = max;
        this.kind = kind;
        this.desc = desc;
    }

    private static final Map<String, Ench> BY_ID = new HashMap<>();
    static { for (Ench e : values()) BY_ID.put(e.id, e); }

    public static Ench byId(String id) {
        return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    public boolean enabled() {
        return !EnchantConfig.I.disabled.contains(id);
    }

    public static List<Ench> of(Tier t) {
        List<Ench> l = new ArrayList<>();
        for (Ench e : values()) if (e.tier == t && e.enabled()) l.add(e);
        return l;
    }
}
