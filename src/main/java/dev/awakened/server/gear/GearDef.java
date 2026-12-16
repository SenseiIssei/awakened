package dev.awakened.server.gear;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

import java.util.EnumMap;
import java.util.Set;
import java.util.function.Consumer;

/** Bauplan eines Teils (Waffe, Ruestungsteil oder Relikt). */
public final class GearDef {
    public final String id, name;
    public final GearType type;
    /** null: kein Reich, ueberall zu finden. */
    public final Realm realm;
    /** Niedrigste Seltenheit. */
    public final Rarity min;
    final Item base;
    String model;
    int dye = -1;
    ResourceKey<TrimMaterial> trimMat;
    ResourceKey<TrimPattern> trimPat;
    String flavor = "";
    String passive = "";
    String activeName = "", active = "";
    /** Abklingzeit in Sekunden. */
    int cooldown;
    /** Bewegungsfaehigkeit: in Sprung-Gates gesperrt. */
    boolean mobility;
    /** Prunkstueck: faellt nur in Dungeons seines Reichs. */
    boolean prunk;
    /** Nur per Admin-Befehl: faellt nie, steht in keiner Sammlung. */
    boolean admin;
    SetDef set;
    /** Wirkung neuer Teile; die ersten 45 Waffen stehen in Actives und WeaponFx. */
    final Fx fx = new Fx();
    /** Feste Werte (Relikte und Unikate), wachsen mit der Wirkung. */
    final EnumMap<Affix, Double> stats = new EnumMap<>(Affix.class);
    /** Unikat: feste Seltenheit, nur von diesen Bossen (Kennungen der Gegner). */
    Set<String> bosses = Set.of();
    String bossName = "";

    GearDef(String id, String name, GearType type, Realm realm, Rarity min, Item base) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.realm = realm;
        this.min = min;
        this.base = base;
    }

    GearDef model(String m) { model = m; return this; }
    GearDef flavor(String s) { flavor = s; return this; }
    GearDef passive(String s) { passive = s; return this; }

    GearDef active(String name, int seconds, String text) {
        activeName = name;
        cooldown = seconds;
        active = text;
        return this;
    }

    GearDef move() { mobility = true; return this; }
    GearDef prunk() { prunk = true; return this; }
    GearDef admin() { admin = true; return this; }

    /** Goetterwerte: Faktor auf Schaden, Zauberkraft und Leben (nur Admin-Teile). */
    double god = 1;
    GearDef god(double x) { god = x; return this; }

    /** Aktive mit Wirkung. */
    GearDef cast(String name, int seconds, String text, Fx.Cast c) {
        fx.cast = c;
        return active(name, seconds, text);
    }

    /** Wirkung zusammensetzen. */
    GearDef with(Consumer<Fx> f) { f.accept(fx); return this; }

    GearDef stat(Affix a, double v) { stats.put(a, v); return this; }

    GearDef unique(String bossName, String... ids) {
        this.bossName = bossName;
        bosses = Set.of(ids);
        return this;
    }

    public boolean isPrunk() { return prunk; }
    public boolean isAdmin() { return admin; }
    public boolean isMove() { return mobility; }
    public String activeName() { return activeName; }
    public boolean unique() { return !bosses.isEmpty(); }

    public boolean hasActive() { return cooldown > 0; }
    public SetDef set() { return set; }

    /** Fundort fuer die Sammlung. */
    public String source() { return admin ? "Nur vom Admin" : unique() ? bossName : realm == null ? "Alle Gates" : realm.title; }
}
