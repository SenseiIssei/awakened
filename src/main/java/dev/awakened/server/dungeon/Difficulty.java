package dev.awakened.server.dungeon;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearScore;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Gegnerstaerke im Gate nach der Gruppe, die gerade drin ist.
 *
 * Gruppe: allein ist der gemessene Normalfall (docs/schwierigkeit.md). Jede weitere
 * Person gibt den Gegnern mehr Leben (Einzelgegner wie Bosse deutlich mehr, weil sie
 * sonst bei vier Leuten einfach weggeschmolzen werden). Der Schaden je Treffer bleibt,
 * denn mehr Leute heisst nicht, dass ein Schlag haerter sein darf; mehr Gegner gibt es
 * zusaetzlich ueber die Wellengroesse.
 *
 * Gear Score: wer den Mindestwert des Rangs hat, spielt das normale Gate. Darunter
 * bekommen die Gegner mehr Leben und Schaden, je groesser die Luecke, desto mehr
 * (hoechstens weakMax). Gerechnet wird je Person und dann gemittelt, damit ein
 * starker Freund einen schwachen nicht voll ausgleicht und umgekehrt.
 */
public final class Difficulty {
    private Difficulty() {}

    /** Leben-Faktor (nur Leben) und Staerke-Faktor (Leben und Schaden). */
    public record Scale(int players, double hp, double all, double gap) {
        public static final Scale NORMAL = new Scale(1, 1, 1, 0);
        /** Prozent, um die die Gegner durch fehlenden Gear Score staerker sind. */
        public int weakPct() { return (int) Math.round((all - 1) * 100); }
    }

    /** Leben-Faktor fuer n Spieler; single = Einzelgegner (Boss, Zwischenboss, Captain). */
    public static double party(int n, boolean single) {
        var g = Cfg.I.gates;
        return 1 + Math.max(0, n - 1) * (single ? g.partyBossHp : g.partyHp);
    }

    /** Durchschnittliche Gear-Score-Luecke (0 = alle haben genug, 1 = niemand hat etwas). */
    public static double gap(List<ServerPlayer> ps, int need) {
        if (need <= 0 || ps.isEmpty()) return 0;
        double sum = 0;
        for (ServerPlayer p : ps) sum += Math.max(0, Math.min(1, (need - GearScore.of(p)) / (double) need));
        return sum / ps.size();
    }

    /** Aufschlag fuer eine Luecke: linear bis weakMax bei leerer Ausruestung. */
    public static double weak(double gap) {
        return 1 + Math.max(0, Cfg.I.gates.weakMax) * Math.max(0, Math.min(1, gap));
    }

    /** Ergebnis fuer eine Instanz, einmal je Takt gerechnet (Wellen spawnen viele Gegner im selben Takt). */
    static Scale of(Instance in, boolean single) {
        Scale base = in.scaleCache;
        if (base == null || in.scaleTick != Tasks.tick) {
            List<ServerPlayer> ps = in.fighters();
            int n = Math.max(1, ps.size());
            double gap = gap(ps, GearScore.need(in.rank));
            base = new Scale(n, 1, weak(gap), gap);
            in.scaleCache = base;
            in.scaleTick = Tasks.tick;
        }
        return new Scale(base.players(), party(base.players(), single), base.all(), base.gap());
    }
}
