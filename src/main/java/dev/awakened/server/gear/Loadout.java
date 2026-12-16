package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Getragene Ausruestung eines Spielers mit Zwischenspeicher. custom_data ist
 * unveraenderlich, deshalb reicht der Vergleich der Referenzen; gelesen wird
 * nur, wenn sich ein Platz geaendert hat. Das Inventar (Relikte, Sammlung,
 * Set-Anzeige) wird alle 10 Takte durchgesehen.
 */
public final class Loadout {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final int MAIN = 4, OFF = 5;
    /** Faecher der Relikte im Inventar (ohne Leiste). */
    private static final int RELIC_FROM = 9, RELIC_TO = 35;
    public static final int MAX_RELICS = 3;

    private static final Map<UUID, Loadout> ALL = new HashMap<>();

    private final Object[] keyItem = new Object[6], keyData = new Object[6];
    private final GearItem[] worn = new GearItem[6];
    private final Object[] invData = new Object[41];
    private final Map<String, Integer> sets = new HashMap<>();
    private final Map<String, Double> setPower = new HashMap<>();
    private List<GearItem> relics = List.of();
    private final double[] stat = new double[Affix.values().length];
    private boolean any, computed;
    /** Wirkungen von Sets, Ruestung, Schild und Relikten (die Waffe der Haupthand kommt je Treffer dazu). */
    private final List<Fx.Live> live = new ArrayList<>();
    private boolean anyFast;
    private double swing;

    private Loadout() {}

    // ---------------------------------------------------------------- Zugriff

    public static Loadout of(ServerPlayer p) {
        Loadout l = ALL.computeIfAbsent(p.getUUID(), k -> new Loadout());
        l.check(p);
        return l;
    }

    static void forget(UUID id) { ALL.remove(id); }

    /** Traegt der Spieler ueberhaupt etwas mit Wirkung? */
    public boolean any() { return any; }
    /** Waffe in der Haupthand oder null. */
    public GearItem main() { return worn[MAIN]; }
    /** Schild in der Nebenhand oder null. */
    public GearItem off() { return worn[OFF]; }
    /** Summe eines Werts, schon gedeckelt. */
    public double stat(Affix a) { return stat[a.ordinal()]; }
    /** Wie viele Teile des Sets getragen werden. */
    public int set(String id) { return sets.getOrDefault(id, 0); }
    /** Zauberkraft des Sets (Mittel der getragenen Teile). */
    public double power(String id) { return setPower.getOrDefault(id, 6.0); }
    public boolean anySet() { return !sets.isEmpty(); }
    List<Fx.Live> live() { return live; }
    /** Angriffstempo aus Werten: in Dungeons ohne Aufladen zaehlt die Haelfte als Schaden. */
    double swing() { return swing; }
    boolean anyFast() { return anyFast; }
    public List<GearItem> relics() { return relics; }

    /** Wirkungsfaktor eines aktiven Relikts, 0 wenn es nicht wirkt. */
    public double relic(String id) {
        for (GearItem g : relics) if (g.def().id.equals(id)) return g.relic();
        return 0;
    }

    // ---------------------------------------------------------------- Lesen

    private void check(ServerPlayer p) {
        boolean same = true;
        for (int i = 0; i < 6; i++) {
            ItemStack s = p.getItemBySlot(SLOTS[i]);
            Object item = s.isEmpty() ? null : s.getItem();
            Object data = s.isEmpty() ? null : s.get(DataComponents.CUSTOM_DATA);
            if (keyItem[i] == item && keyData[i] == data) continue;
            keyItem[i] = item;
            keyData[i] = data;
            GearItem g = data == null ? null : GearData.read(s);
            worn[i] = g != null && fits(g.def().type, i) ? g : null;
            same = false;
        }
        if (!same || !computed) compute(p);
    }

    private static boolean fits(GearType t, int i) {
        if (i < 4) return t.armor() && t.slot == SLOTS[i];
        if (i == MAIN) return t.weapon();
        return t == GearType.SCHILD;
    }

    private void compute(ServerPlayer p) {
        computed = true;
        sets.clear();
        setPower.clear();
        java.util.Arrays.fill(stat, 0);
        any = !relics.isEmpty();
        for (int i = 0; i < 6; i++) {
            GearItem g = worn[i];
            if (g == null) continue;
            any = true;
            for (Affix a : g.affixes().keySet()) stat[a.ordinal()] += g.affix(a);
            if (i < 4) {
                stat[Affix.LEBEN.ordinal()] += Balance.health(g, i);
                if (g.def().set != null) {
                    sets.merge(g.def().set.id, 1, Integer::sum);
                    setPower.merge(g.def().set.id, g.power(), Double::sum);
                }
            }
        }
        setPower.replaceAll((k, v) -> v / Math.max(1, sets.getOrDefault(k, 1)));
        // Der letzte Bauplan: jedes begonnene Set zaehlt ein Teil mehr.
        if (relic("bauplan") > 0) sets.replaceAll((k, v) -> Math.min(4, v + 1));
        double[] extra = new double[stat.length];
        live.clear();
        for (int i = 0; i < 6; i++) {
            if (worn[i] == null) continue;
            for (Map.Entry<Affix, Double> e : worn[i].def().stats.entrySet()) extra[e.getKey().ordinal()] += e.getValue() * worn[i].relic();
            if (i != MAIN) live.add(new Fx.Live(worn[i].def().fx, worn[i].power()));
        }
        for (Map.Entry<String, Integer> e : sets.entrySet()) {
            SetDef s = GearDb.SETS.get(e.getKey());
            if (s == null) continue;
            if (e.getValue() >= 2) live.add(new Fx.Live(s.fx2, power(s.id)));
            if (e.getValue() >= 4) live.add(new Fx.Live(s.fx4, power(s.id)));
        }
        for (GearItem r : relics) {
            live.add(new Fx.Live(r.def().fx, r.relic()));
            for (Map.Entry<Affix, Double> e : r.def().stats.entrySet()) extra[e.getKey().ordinal()] += e.getValue() * r.relic();
        }
        anyFast = false;
        for (Fx.Live x : live) anyFast |= x.fx().fast != null;
        for (Affix a : Affix.values()) if (!a.attr) stat[a.ordinal()] += extra[a.ordinal()];
        Relics.stats(this, stat);
        for (Affix a : Affix.values()) stat[a.ordinal()] = Math.min(a.cap, stat[a.ordinal()]);

        set(p, Attributes.MAX_HEALTH, "gear_health", Balance.round(stat(Affix.LEBEN)), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, "gear_relic_speed", 0.04 * relic("wegstein") + extra[Affix.LAUF.ordinal()], AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.ATTACK_SPEED, "gear_relic_swing", 0.05 * relic("uhrfeder") + extra[Affix.HIEBTEMPO.ordinal()], AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.KNOCKBACK_RESISTANCE, "gear_relic_knock", 0.2 * relic("ankerherz") + extra[Affix.STANDFEST.ordinal()], AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR_TOUGHNESS, "gear_relic_tough", extra[Affix.ZAEHIGKEIT.ordinal()], AttributeModifier.Operation.ADD_VALUE);
        swing = stat[Affix.HIEBTEMPO.ordinal()] + extra[Affix.HIEBTEMPO.ordinal()] + 0.05 * relic("uhrfeder");
        if (!GearState.of(p).stone) set(p, Attributes.KNOCKBACK_RESISTANCE, "gear_stone", 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.WATER_MOVEMENT_EFFICIENCY, "gear_relic_swim", 0.3 * relic("perlauge"), AttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Dauerhafte Modifier mit fester Kennung (siehe GearData.attributes). */
    static void set(ServerPlayer p, Holder<Attribute> a, String id, double v, AttributeModifier.Operation op) {
        AttributeInstance i = p.getAttribute(a);
        if (i == null) return;
        Identifier mod = Identifier.fromNamespaceAndPath(Awakened.ID, id);
        AttributeModifier cur = i.getModifier(mod);
        if (Math.abs(v) < 1e-6) {
            if (cur != null) i.removeModifier(mod);
            return;
        }
        if (cur != null && Math.abs(cur.amount() - v) < 1e-6) return;
        i.removeModifier(mod);
        i.addPermanentModifier(new AttributeModifier(mod, v, op));
    }

    // ---------------------------------------------------------------- Inventar (alle 10 Takte)

    static void scan(ServerPlayer p) {
        Loadout l = of(p);
        Inventory inv = p.getInventory();
        boolean relicChange = false;
        for (int i = 0; i < l.invData.length; i++) {
            ItemStack s = inv.getItem(i);
            Object d = s.isEmpty() ? null : s.get(DataComponents.CUSTOM_DATA);
            if (l.invData[i] == d) continue;
            l.invData[i] = d;
            if (i >= RELIC_FROM && i <= RELIC_TO || i == Inventory.SLOT_OFFHAND) relicChange = true;
            GearItem g = d == null ? null : GearData.read(s);
            if (g == null) continue;
            // Besitz: verfallene Teile verschwinden, Siegerteile gehen an ihren Besitzer zurueck, alles andere bekommt einen.
            if (Besitz.dead(s)) {
                inv.setItem(i, ItemStack.EMPTY);
                l.invData[i] = null;
                dev.awakened.server.core.Msg.actionbar(p, dev.awakened.server.core.Msg.t("Verfallen: " + g.def().name, net.minecraft.ChatFormatting.DARK_RED));
                continue;
            }
            java.util.UUID own = Besitz.owner(s);
            if (own != null && Besitz.bound(s) && !own.equals(p.getUUID())) {
                dev.awakened.server.core.Collect.add(own, java.util.List.of(s.copy()));
                inv.setItem(i, ItemStack.EMPTY);
                l.invData[i] = null;
                dev.awakened.server.core.Msg.actionbar(p, dev.awakened.server.core.Msg.t(g.def().name + " kehrt zu seinem Besitzer zurück.", net.minecraft.ChatFormatting.GOLD));
                continue;
            }
            Besitz.stamp(p, s, g);
            // Neue Werte (Balance.VERSION): alte Teile bekommen ihre Attribute neu, Verzauberungen bleiben.
            if (GearData.stale(s)) GearData.write(s, g);
            else if (GearData.enchStale(s)) GearData.lore(s, g, GearData.shownSet(s));
            if (GearModule.seen(p, s, g, i)) {
                l.invData[i] = null;
                continue;
            }
            // Abgelegte Teile zeigen ihr Set wieder als inaktiv.
            if (i < 36 && g.def().set != null && GearData.shownSet(s) != 0) GearData.showSet(s, g, 0);
            l.invData[i] = s.get(DataComponents.CUSTOM_DATA);
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (!carried.isEmpty() && carried.has(DataComponents.CUSTOM_DATA) && GearData.shownSet(carried) != 0) {
            GearItem g = GearData.read(carried);
            if (g != null) GearData.showSet(carried, g, 0);
        }
        if (relicChange) {
            List<GearItem> now = l.findRelics(p, inv);
            if (!now.equals(l.relics)) {
                l.relics = now;
                l.compute(p);
            }
        }
        for (int i = 0; i < 4; i++) {
            GearItem g = l.worn[i];
            if (g == null || g.def().set == null) continue;
            ItemStack s = p.getItemBySlot(SLOTS[i]);
            int n = l.set(g.def().set.id);
            if (GearData.shownSet(s) != n) GearData.showSet(s, g, n);
        }
    }

    /** Nebenhand zuerst, dann Fach 9 bis 35; jedes Relikt zaehlt nur einmal. */
    private List<GearItem> findRelics(ServerPlayer p, Inventory inv) {
        List<GearItem> out = new ArrayList<>();
        relic(out, p.getOffhandItem());
        for (int i = RELIC_FROM; i <= RELIC_TO && out.size() < MAX_RELICS; i++) relic(out, inv.getItem(i));
        return out;
    }

    private static void relic(List<GearItem> out, ItemStack s) {
        if (s.isEmpty() || !s.has(DataComponents.CUSTOM_DATA)) return;
        GearItem g = GearData.read(s);
        if (g == null || !g.def().type.relic()) return;
        for (GearItem o : out) if (o.def() == g.def()) return;
        out.add(g);
    }
}
