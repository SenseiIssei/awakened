package dev.awakened.server.system.skills;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Die sechs Pfade des Faehigkeitsbaums. */
public enum SkillPath {
    KLINGE("Klinge", "Stärke", ChatFormatting.RED, 0xE8E8F0, Items.IRON_SWORD,
            "Schneide des Meisters", "Jeder vierte Treffer deiner Klingenfähigkeiten", "richtet 50 % mehr Schaden an."),
    SCHATTEN("Schatten", "Intelligenz und Beweglichkeit", ChatFormatting.DARK_PURPLE, 0x3A1458, Items.ECHO_SHARD,
            "Lautloser Schritt", "Nach jeder Schattenfähigkeit bist du", "3 Sekunden lang schneller (Tempo II)."),
    STURM("Sturm", "Intelligenz", ChatFormatting.YELLOW, 0xBFE8FF, Items.WIND_CHARGE,
            "Auge des Sturms", "Alle Fähigkeiten laden 8 % schneller ab", "und kosten 12 % weniger Mana."),
    FROST("Frost", "Intelligenz", ChatFormatting.AQUA, 0x8FD8FF, Items.BLUE_ICE,
            "Tiefer Frost", "Verlangsamte Gegner nehmen 18 % mehr", "Schaden durch deine Frostfähigkeiten."),
    BLUT("Blut", "Ausdauer", ChatFormatting.DARK_RED, 0xA00018, Items.REDSTONE,
            "Warmes Blut", "Blutfähigkeiten heilen dich um 5 % des", "Schadens (gedeckelt je Sekunde)."),
    WAECHTER("Wächter", "Ausdauer", ChatFormatting.GOLD, 0xFFC24A, Items.SHIELD,
            "Standfest", "Du nimmst 6 % weniger Schaden", "durch Gegner.");

    public final String title, stat, master;
    public final ChatFormatting color;
    public final int rgb;
    public final Item icon;
    public final String[] masterText;

    SkillPath(String title, String stat, ChatFormatting color, int rgb, Item icon, String master, String... masterText) {
        this.title = title;
        this.stat = stat;
        this.color = color;
        this.rgb = rgb;
        this.icon = icon;
        this.master = master;
        this.masterText = masterText;
    }

    public SkillPath next(int d) { return values()[(ordinal() + d + values().length) % values().length]; }
}
