package dev.awakened.server.enchants;

import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;

/** Seltenheitsstufen der Verzauberungen, von Simple (0) bis Heroic (5). */
public enum Tier {
    SIMPLE("Simple", ChatFormatting.GRAY),
    UNIQUE("Unique", ChatFormatting.GREEN),
    ELITE("Elite", ChatFormatting.AQUA),
    ULTIMATE("Ultimate", ChatFormatting.YELLOW),
    LEGENDARY("Legendary", ChatFormatting.GOLD),
    HEROIC("Heroic", ChatFormatting.LIGHT_PURPLE);

    public final String label;
    public final ChatFormatting color;

    Tier(String label, ChatFormatting color) {
        this.label = label;
        this.color = color;
    }

    /** Text in der Stufenfarbe (Heroic zusaetzlich fett). */
    public MutableComponent text(String s) {
        return this == HEROIC ? Msg.t(s, color, ChatFormatting.BOLD) : Msg.t(s, color);
    }

    public static Tier of(int i) {
        Tier[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, i))];
    }

    public static Tier parse(String s) {
        for (Tier t : values()) if (t.name().equalsIgnoreCase(s) || t.label.equalsIgnoreCase(s)) return t;
        return null;
    }
}
