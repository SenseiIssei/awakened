package dev.awakened.server.buddy;

import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;

/**
 * Die vier Begleiterinnen. Eigene Figuren; Skin und Zubehoer liegen im Ressourcenpaket
 * (textures/entity/begleiter/<id>.png, Item-Modelle unter fx/begleiter/).
 * Freigeschaltet werden sie ueber Gate-Siege (PlayerData.dungeons, clears, styleClears).
 */
public enum Art {
    KOHAKU("kohaku", "Kohaku", "Fuchsgeist", "Fox Spirit", 0xFFF2F2, 0xD4202A,
            "Bezwinge 5 Gates.", "Clear 5 gates.",
            "Fuchsfeuer", "Lichtsäule", "Neun Schweife", "Foxfire", "Pillar of Light", "Nine Tails", "fuchsohren", null),
    AKANE("akane", "Akane", "Schwertkämpferin", "Swordswoman", 0x2A3A6A, 0xC0102A,
            "Bezwinge ein Gate ab Rang B.", "Clear a gate of rank B or higher.",
            "Blitzschnitt", "Wirbelklinge", "Tausend Schnitte", "Lightning Cut", "Whirling Blade", "Thousand Cuts", null, "katana"),
    LUNA("luna", "Luna", "Sternenmagierin", "Star Mage", 0x8AA8FF, 0x6A3AD0,
            "Bezwinge 4 verschiedene Dungeon-Arten.", "Clear 4 different dungeon styles.",
            "Sternschuss", "Meteor", "Sternenregen", "Star Shot", "Meteor", "Starfall", "hexenhut", "sternenstab"),
    HANA("hana", "Hana", "Heilerin", "Healer", 0xFFB6D8, 0x6AE08A,
            "Bezwinge 25 Gates oder ein Gate ab Rang S.", "Clear 25 gates or a gate of rank S or higher.",
            "Heilblüte", "Schutzschein", "Blütensegen", "Healing Bloom", "Guardian Glow", "Blossom Blessing", "heiligenschein", "bluetenstab");

    public final String id, name, roleDe, roleEn, unlockDe, unlockEn, a, b, c, aEn, bEn, cEn, head, hand;
    public final int hair, accent;

    Art(String id, String name, String roleDe, String roleEn, int hair, int accent, String unlockDe, String unlockEn,
        String a, String b, String c, String aEn, String bEn, String cEn, String head, String hand) {
        this.id = id; this.name = name; this.roleDe = roleDe; this.roleEn = roleEn; this.hair = hair; this.accent = accent;
        this.unlockDe = unlockDe; this.unlockEn = unlockEn; this.a = a; this.b = b; this.c = c; this.aEn = aEn; this.bEn = bEn; this.cEn = cEn; this.head = head; this.hand = hand;
    }

    /** Faehigkeit 0..2 in der Sprache des Spielers. */
    public String skill(int i, boolean en) { return i == 0 ? (en ? aEn : a) : i == 1 ? (en ? bEn : b) : (en ? cEn : c); }

    public static Art of(String id) {
        for (Art x : values()) if (x.id.equalsIgnoreCase(id)) return x;
        return null;
    }

    /** Hoechster bezwungener Rang (null = keiner). */
    static Rank best(PlayerData d) {
        Rank best = null;
        for (var e : d.clears.entrySet()) {
            Rank r = Rank.parse(e.getKey(), null);
            if (r != null && e.getValue() > 0 && (best == null || r.ordinal() > best.ordinal())) best = r;
        }
        return best;
    }

    /** Erfuellt der Spieler die Bedingung? */
    boolean earned(PlayerData d) {
        Rank best = best(d);
        return switch (this) {
            case KOHAKU -> d.dungeons >= 5;
            case AKANE -> best != null && best.ordinal() >= Rank.B.ordinal();
            case LUNA -> d.styleClears.size() >= 4;
            case HANA -> d.dungeons >= 25 || best != null && best.ordinal() >= Rank.S.ordinal();
        };
    }
}
