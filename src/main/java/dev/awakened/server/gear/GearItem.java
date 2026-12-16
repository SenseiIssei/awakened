package dev.awakened.server.gear;

import dev.awakened.server.core.Rank;

import java.util.EnumMap;

/** Ein gelesenes Teil. Die Map der Zufallswerte wird nie veraendert. */
public record GearItem(GearDef def, Rank rank, Rarity rarity, int plus, EnumMap<Affix, Integer> affixes, long uid) {
    /** Staerke fuer Faehigkeiten: entspricht dem Schaden eines Schwerts gleicher Guete. */
    public double power() { return Balance.weapon(rank) * Balance.scale(rarity, plus) * def.god; }

    public double affix(Affix a) {
        Integer r = affixes.get(a);
        return r == null ? 0 : a.value(r, rank);
    }

    /** Wirkung eines Relikts: waechst mit Rang, Seltenheit und Stufe. */
    public double relic() { return (0.6 + 0.4 * rank.ordinal() / 8.0) * Balance.scale(rarity, plus); }

    GearItem with(Rarity r, int p, EnumMap<Affix, Integer> a) { return new GearItem(def, rank, r, p, a, uid); }
}
