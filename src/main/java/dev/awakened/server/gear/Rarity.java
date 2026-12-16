package dev.awakened.server.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.TeamColor;

/**
 * Seltenheiten der Ausruestung: Farbe (mit Verlauf ab Legendaer), Wertfaktor
 * und Anzahl der Zufallswerte. Auf Items steht der Name, nicht die Nummer
 * (siehe GearData), die Reihenfolge darf also wachsen.
 */
public enum Rarity {
    GEWOEHNLICH("Gewöhnlich", 0xD6D6D6, 0xD6D6D6, 1.00, 1, TeamColor.WHITE, net.minecraft.world.item.Rarity.COMMON),
    UNGEWOEHNLICH("Ungewöhnlich", 0x6FD66A, 0x6FD66A, 1.03, 1, TeamColor.GREEN, net.minecraft.world.item.Rarity.COMMON),
    SELTEN("Selten", 0x5AA9FF, 0x5AA9FF, 1.06, 2, TeamColor.AQUA, net.minecraft.world.item.Rarity.UNCOMMON),
    EPISCH("Episch", 0xB866FF, 0xB866FF, 1.13, 3, TeamColor.DARK_PURPLE, net.minecraft.world.item.Rarity.RARE),
    LEGENDAER("Legendär", 0xFFAA2B, 0xFFD65A, 1.21, 4, TeamColor.GOLD, net.minecraft.world.item.Rarity.EPIC),
    MYTHISCH("Mythisch", 0xFF3B6B, 0xFF7FB0, 1.30, 5, TeamColor.RED, net.minecraft.world.item.Rarity.EPIC),
    GOETTLICH("Göttlich", 0xFFF3B0, 0x7CE7FF, 1.40, 6, TeamColor.YELLOW, net.minecraft.world.item.Rarity.EPIC),
    URZEITLICH("Urzeitlich", 0x7A3CFF, 0xFF5AD8, 1.52, 6, TeamColor.LIGHT_PURPLE, net.minecraft.world.item.Rarity.EPIC);

    /** Reihenfolge vor der Erweiterung: alte Items speichern nur diese Nummer. */
    private static final Rarity[] LEGACY = {GEWOEHNLICH, SELTEN, EPISCH, LEGENDAER, MYTHISCH};

    public final String title;
    public final int rgb;
    private final int rgb2;
    /** Faktor auf alle Grundwerte. */
    public final double mult;
    private final int affixes;
    final TeamColor glow;
    final net.minecraft.world.item.Rarity vanilla;

    Rarity(String title, int rgb, int rgb2, double mult, int affixes, TeamColor glow, net.minecraft.world.item.Rarity vanilla) {
        this.title = title;
        this.rgb = rgb;
        this.rgb2 = rgb2;
        this.mult = mult;
        this.affixes = affixes;
        this.glow = glow;
        this.vanilla = vanilla;
    }

    /** So viele Zufallswerte hat ein Teil dieser Seltenheit. */
    public int affixes() { return affixes; }

    public Rarity next() { return this == URZEITLICH ? URZEITLICH : values()[ordinal() + 1]; }

    public boolean atLeast(Rarity o) { return ordinal() >= o.ordinal(); }

    private static MutableComponent solid(String s, int c) { return Component.literal(s).withStyle(st -> st.withColor(c)); }

    /** Text in der Farbe der Seltenheit, ab Legendaer als Verlauf. */
    public MutableComponent text(String s) {
        if (rgb == rgb2 || s.isBlank()) return solid(s, rgb);
        MutableComponent out = Component.empty();
        int n = Math.max(1, s.length() - 1);
        for (int i = 0; i < s.length(); i++) out.append(solid(s.substring(i, i + 1), mix((double) i / n)));
        return out;
    }

    private int mix(double t) {
        int r = 0;
        for (int sh = 16; sh >= 0; sh -= 8) {
            int a = rgb >> sh & 255, b = rgb2 >> sh & 255;
            r |= (int) Math.round(a + (b - a) * t) << sh;
        }
        return r;
    }

    /** Sterne: gefuellt in Farbe, leer in Grau. */
    public MutableComponent stars() {
        int n = ordinal() + 1;
        return Component.empty().append(text("★".repeat(n)))
                .append(Component.literal("☆".repeat(values().length - n)).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Trennlinie in Farbe, ab Episch oben und unten in der Beschreibung. */
    public MutableComponent line() {
        MutableComponent out = Component.empty();
        int n = 30;
        for (int i = 0; i < n; i += 3) {
            int c = mix((double) i / n);
            out.append(Component.literal("   ").withStyle(st -> st.withColor(c).withStrikethrough(true)));
        }
        return out;
    }

    /** Liest den Namen oder die Anzeige (Gross und Klein egal); sonst der Ersatz. */
    public static Rarity parse(String s, Rarity fallback) {
        if (s == null || s.isEmpty()) return fallback;
        for (Rarity r : values()) if (r.name().equalsIgnoreCase(s) || r.title.equalsIgnoreCase(s)) return r;
        return fallback;
    }

    static Rarity legacy(int i) { return LEGACY[Math.max(0, Math.min(LEGACY.length - 1, i))]; }
}
