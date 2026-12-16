package dev.awakened.server.gear;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Die Reiche (Dungeon-Themen), aus denen besondere Ausruestung stammt. Schluessel wie in Theme. */
public enum Realm {
    WRACK("Sternenwrack", 0x9FD3FF, Mat.SPLITTER_WRACK),
    TIDE("Ertrunkene Stadt", 0x2FC2B6, Mat.SPLITTER_TIDE),
    COG("Uhrwerkfestung", 0xE0A23C, Mat.SPLITTER_COG),
    BLOOD("Blutkathedrale", 0xD0304A, Mat.SPLITTER_BLOOD),
    TOMB("Titanengrab", 0xD8C27A, Mat.SPLITTER_TOMB),
    GOBLIN("Goblinhöhle", 0x7FC04A, Mat.SPLITTER_GOBLIN),
    SPIDER("Spinnenhöhle", 0xA45AC0, Mat.SPLITTER_SPIDER),
    CRYPT("Vergessene Krypta", 0xC9C4B0, Mat.SPLITTER_CRYPT),
    ICE("Eispalast", 0x8FD8FF, Mat.SPLITTER_ICE),
    INSECT("Ameisennest", 0xC88A3A, Mat.SPLITTER_INSECT),
    INFERNO("Dämonenschloss", 0xFF6A2A, Mat.SPLITTER_INFERNO),
    VOID("Die Leere", 0x9B5CFF, Mat.SPLITTER_VOID),
    WERFT("Himmelswerft", 0x8FB6D8, Mat.SPLITTER_WERFT),
    PILZ("Pilzgruft", 0xC87A5A, Mat.SPLITTER_PILZ),
    DORN("Dornenglashaus", 0x5FBF5F, Mat.SPLITTER_DORN),
    KETTE("Kettengefängnis", 0x8A8F9A, Mat.SPLITTER_KETTE),
    DUENE("Sturmkarawane", 0xE8893C, Mat.SPLITTER_DUENE),
    SPIEGEL("Spiegelarchiv", 0xC9D6FF, Mat.SPLITTER_SPIEGEL),
    MASKE("Maskenzirkus", 0xFF4F8B, Mat.SPLITTER_MASKE),
    WAL("Walkadaver", 0xD85A7A, Mat.SPLITTER_WAL),
    /** Kein Gate-Reich: die offene Welt wabe/Wabenreich (Beute dort, nicht in Gates). */
    WABE("Wabenreich", 0xF2B53A, Mat.SPLITTER_WABE);

    public final String title;
    public final int rgb;
    /** Reichs-Splitter fuer die Schmiede. */
    public final Mat shard;

    Realm(String title, int rgb, Mat shard) {
        this.title = title;
        this.rgb = rgb;
        this.shard = shard;
    }

    public MutableComponent text(String s) { return Component.literal(s).withStyle(st -> st.withColor(rgb)); }

    /** Schluessel (Gross und Klein egal) oder null. */
    public static Realm parse(String s) {
        if (s == null) return null;
        for (Realm r : values()) if (r.name().equalsIgnoreCase(s)) return r;
        return null;
    }
}
