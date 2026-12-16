package dev.awakened.server.gear;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Ruestungsset aus vier Teilen mit Boni bei zwei und vier Teilen. */
public final class SetDef {
    public final String id, name;
    public final Realm realm;
    final String two, four;

    /** Text in der Farbe des Reichs. */
    MutableComponent text(String s) {
        return realm != null ? realm.text(s) : Component.literal(s).withStyle(st -> st.withColor(0xE0D6B8));
    }

    String source() { return admin() ? "Nur vom Admin" : realm == null ? "Alle Gates" : realm.title; }

    /** Admin-Set: alle Teile sind Admin-Teile. */
    public boolean admin() { return !pieces.isEmpty() && pieces.getFirst().admin; }

    public final List<GearDef> pieces = new ArrayList<>();
    /** Wirkung neuer Sets; die ersten zehn stehen in SetFx. */
    final Fx fx2 = new Fx(), fx4 = new Fx();

    SetDef(String id, String name, Realm realm, String two, String four) {
        this.id = id;
        this.name = name;
        this.realm = realm;
        this.two = two;
        this.four = four;
    }
}
