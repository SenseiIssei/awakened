package dev.awakened.server.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Entwurf einer Sprungstrecke. Aus kleinen Elementen (Leitersaeule, Neo,
 * Sprossenwand ...) waechst ein Weg; jeder Schritt wird mit Sprung
 * nachgerechnet und nur genommen, wenn er mit Spielraum gelingt. Was eine Bahn
 * beruehrt, bleibt fuer immer frei. Reine Rechnung ohne Welt, darf nebenher
 * laufen; Laufband setzt das Ergebnis und spielt es.
 */
final class Strecke {
    enum Elem { STEIN, BRUECHIG, TAKT, SCHMAL, SAEULE, SPIRALE, PAAR, WANDLEITER, SPROSSEN, DECKE, LEITERDECKE, ABSPRUNG, FENSTER, NEO, NEO2, NEOLEITER, SCHLEIM, EIS, BLINK, PENDEL, ABSATZ, ZIEL }

    static final EnumSet<Elem> ALLE = EnumSet.range(Elem.STEIN, Elem.PENDEL);
    /** Nur Leitern und Saeulen (Schacht, Turm). */
    static final EnumSet<Elem> LEITERN = EnumSet.of(Elem.SAEULE, Elem.SPIRALE, Elem.PAAR, Elem.WANDLEITER, Elem.SPROSSEN, Elem.LEITERDECKE, Elem.ABSPRUNG, Elem.NEOLEITER, Elem.BLINK);
    /** Schmale Trittflaechen (Grat). */
    static final EnumSet<Elem> GRAT = EnumSet.of(Elem.SCHMAL, Elem.STEIN, Elem.BRUECHIG, Elem.PENDEL, Elem.NEO, Elem.NEO2, Elem.DECKE);
    /** Um Ecken und durch Enges. */
    static final EnumSet<Elem> NADEL = EnumSet.of(Elem.NEO, Elem.NEO2, Elem.NEOLEITER, Elem.FENSTER, Elem.DECKE, Elem.STEIN);

    /** Dasselbe fuer Turmetagen: dort muss es auch hinauf. */
    static final EnumSet<Elem> NADELTURM = EnumSet.of(Elem.NEO, Elem.NEO2, Elem.NEOLEITER, Elem.FENSTER, Elem.DECKE, Elem.SAEULE, Elem.ABSPRUNG);
    static final EnumSet<Elem> GRATTURM = EnumSet.of(Elem.SCHMAL, Elem.STEIN, Elem.BRUECHIG, Elem.PENDEL, Elem.NEO, Elem.SAEULE, Elem.SPIRALE);

    interface Bereich { boolean test(int x, int y, int z); }

    /** Eine Stelle der Strecke: Trittflaeche oder Leiterstueck. */
    static final class Punkt {
        final Sprung.Ort ort;
        final BlockPos[] zellen;
        final Elem art;
        /** Anteil gelungener Versuche vom vorigen Punkt hierher. */
        double quote = 1;
        /** So springt der nachgerechnete Versuch. */
        double[] plan;
        boolean pad, bruechig, neo;
        int takt = -1, blink = -1;
        /** Unterwegs wird hier abgefedert. */
        BlockPos schleim;
        /** Schwingendes Hindernis auf dem Weg hierher (Mitte) und seine Schwingrichtung. */
        double[] pendel;
        Direction schwung;

        Punkt(Sprung.Ort ort, BlockPos[] zellen, Elem art) { this.ort = ort; this.zellen = zellen; this.art = art; }

        boolean leiter() { return ort.leiter != null; }
    }

    /** Was gebaut werden soll. */
    static final class Auftrag {
        Theme th;
        long seed;
        /** 0 (F) bis 8 (SSS). */
        int stufe;
        /** Pruefungs-Gate: Double Neo auch in niedrigen Raengen. */
        boolean pruefung;
        /** Abschnitte und Schritte je Abschnitt (freies Ende). */
        int abschnitte = 1, schritte = 7;
        /** Rechenbereich. */
        int x0, y0, z0, x1, y1, z1;
        /** Hier duerfen Bloecke hin. */
        Bereich frei;
        /** Hier stehen feste Waende (fuer die Rechnung). */
        Bereich mauer;
        /** Startflaeche (Bloecke in einer Ebene, rechteckig). */
        BlockPos[] start;
        Direction blick;
        /** Wegmarken, denen die Strecke folgt: x, z. */
        List<double[]> marken = new ArrayList<>();
        /** Hoehe der Trittflaeche, in der sich die Strecke halten soll, abhaengig von der Stelle. */
        Hoehe unten = (x, z) -> -1000, oben = (x, z) -> 1000;
        /** Feste Zielflaeche (bleibt stehen) oder null. */
        BlockPos[] ziel;
        /** Freies Ende genau auf dieser Hoehe (Blockhoehe), sonst MIN_VALUE. */
        int zielY = Integer.MIN_VALUE;
        /** Das freie Ende liegt mindestens so hoch (Blockhoehe). */
        int zielMin = Integer.MIN_VALUE;
        EnumSet<Elem> nur = ALLE;
        /** Kontrollabsaetze unterwegs? */
        boolean absaetze = true;
        /** Hoch hinaus: Schritte nach oben bevorzugt. */
        boolean steigen;
    }

    interface Hoehe { int an(double x, double z); }

    private static final class Vorschlag {
        final Map<BlockPos, BlockState> b = new LinkedHashMap<>();
        final List<Punkt> p = new ArrayList<>();
    }

    private record Schritt(List<BlockPos> bloecke, List<BlockPos> luft, int punkte, double anteil, int abschnitt, int imAbschnitt, double produkt, int marke) {}

    final Auftrag a;
    final List<Punkt> punkte = new ArrayList<>();
    final Map<BlockPos, BlockState> bau = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> fest = new LinkedHashMap<>();
    private Sprung.Feld f;
    private Random r;
    private Set<BlockPos> luft = new HashSet<>();
    private final List<Schritt> schritte = new ArrayList<>();
    private int abschnitt, imAbschnitt, marke;
    private double produkt = 1;
    /** Neuanfaenge und ob am Ende nur der Notweg blieb (fuer Tests). */
    int neustarts;
    boolean einfach, notweg;

    Strecke(Auftrag a) { this.a = a; }

    // ── Ablauf ──────────────────────────────────────────────────────────

    /** Plant die ganze Strecke; danach stehen bau und punkte fest. */
    Strecke planen() {
        for (int n = 0; n < 24; n++) {
            neustarts = n;
            einfach = n >= 18;
            beginnen(a.seed + n * 7919L);
            if (lauf()) return this;
        }
        beginnen(a.seed);
        notweg();
        return this;
    }

    private void beginnen(long seed) {
        r = new Random(seed);
        punkte.clear();
        bau.clear();
        fest.clear();
        luft = new HashSet<>();
        schritte.clear();
        abschnitt = imAbschnitt = marke = 0;
        produkt = 1;
        f = new Sprung.Feld(a.x0 - 1, a.y0 - 1, a.z0 - 1, a.x1 + 1, a.y1 + 1, a.z1 + 1);
        for (int x = a.x0 - 1; x <= a.x1 + 1; x++) for (int z = a.z0 - 1; z <= a.z1 + 1; z++) for (int y = a.y0 - 1; y <= a.y1 + 1; y++) if (a.mauer.test(x, y, z)) f.set(x, y, z, Sprung.Form.VOLL);
        Punkt s = flaeche(a.start, Elem.ABSATZ);
        s.pad = true;
        punkte.add(s);
        for (BlockPos b : a.start) { f.set(b.getX(), b.getY(), b.getZ(), Sprung.Form.VOLL); kopf(b, 3); }
        if (a.ziel != null) for (BlockPos b : a.ziel) { f.set(b.getX(), b.getY(), b.getZ(), Sprung.Form.VOLL); kopf(b, 3); }
    }

    private void kopf(BlockPos b, int n) { for (int k = 1; k <= n; k++) luft.add(b.above(k)); }

    static Punkt flaeche(BlockPos[] c, Elem art) {
        int x0 = Integer.MAX_VALUE, z0 = x0, x1 = Integer.MIN_VALUE, z1 = x1;
        for (BlockPos b : c) { x0 = Math.min(x0, b.getX()); x1 = Math.max(x1, b.getX()); z0 = Math.min(z0, b.getZ()); z1 = Math.max(z1, b.getZ()); }
        int y = c[0].getY();
        return new Punkt(Sprung.Ort.tritt(new double[]{x0, y, z0, x1 + 1, y + 1, z1 + 1}), c, art);
    }

    private Punkt letzter() { return punkte.get(punkte.size() - 1); }

    private double minQuote() {
        if (einfach) return .9;
        double q = Sprung.QUOTE[Math.min(8, a.stufe)];
        return produkt * q < Sprung.ABSCHNITT[Math.min(8, a.stufe)] ? Math.max(q, .93) : q;
    }

    private boolean lauf() {
        int fehl = 0;
        for (int n = 0; n < 260; n++) {
            Punkt c = letzter();
            while (marke < a.marken.size() - 1 && abstand(c, a.marken.get(marke)) < (a.steigen ? 4 : 5)) marke++;
            if (a.ziel != null && zumZiel()) return true;
            boolean ende = a.ziel == null && (a.zielY == Integer.MIN_VALUE ? schluss() && hoehe() >= a.zielMin - 1 : a.zielY - (int) Math.floor(c.ort.hoch - 1 + 1e-6) <= 1);
            boolean absatz = !ende && a.absaetze && imAbschnitt >= a.schritte && (a.ziel != null ? restWeg() > 12 : a.zielY != Integer.MIN_VALUE ? a.zielY - hoehe() > 5 : !schluss());
            boolean ok = false;
            for (int t = 0; t < (ende || absatz ? 40 : 60) && !ok; t++) {
                Elem e = ende ? Elem.ZIEL : absatz ? Elem.ABSATZ : waehle();
                Vorschlag v = entwurf(e);
                if (v != null && versuche(v, ende || absatz ? Math.max(.5, minQuote()) : minQuote())) {
                    ok = true;
                    if (absatz) { abschnitt++; imAbschnitt = 0; produkt = 1; }
                }
            }
            if (ok) { if (ende) return true; continue; }
            if (++fehl > 16) return false;
            for (int k = 0; k < 1 + r.nextInt(1 + Math.min(4, fehl / 4)); k++) zurueck();
        }
        return false;
    }

    private double restWeg() { double[] z = mitte(a.ziel); Punkt c = letzter(); return Math.hypot(z[0] - c.ort.px, z[1] - c.ort.pz) + Math.max(0, z[2] - c.ort.hoch) * 2; }

    private static double[] mitte(BlockPos[] b) {
        Punkt p = flaeche(b, Elem.ZIEL);
        return new double[]{p.ort.px, p.ort.pz, p.ort.hoch};
    }

    /** Wohin es gerade geht; weit genug oben direkt zum Ausgang. */
    private double[] zielmarke() { return a.ziel != null && a.steigen && obenAuf() ? mitte(a.ziel) : a.marken.get(marke); }

    /** Fast auf Zielhoehe: dann nur noch flache Schritte. */
    private boolean obenAuf() {
        if (!a.steigen) return false;
        double z = a.ziel != null ? mitte(a.ziel)[2] : a.zielY != Integer.MIN_VALUE ? a.zielY + 1 : 1e9;
        return z - letzter().ort.hoch < 4.5;
    }

    private static double abstand(Punkt c, double[] m) { return Math.hypot(c.ort.px - m[0], c.ort.pz - m[1]); }

    private boolean zumZiel() {
        Punkt c = letzter(), z = flaeche(a.ziel, Elem.ZIEL);
        z.pad = true;
        if (c.leiter() || z.ort.hoch - c.ort.hoch > 1.1 || punkte.size() < 4) return false;
        // Naechste Stelle der Flaeche anpeilen
        double[] b = z.ort.box;
        double gx = Math.max(0, Math.max(b[0] - c.ort.box[3], c.ort.box[0] - b[3])), gz = Math.max(0, Math.max(b[2] - c.ort.box[5], c.ort.box[2] - b[5]));
        if (Math.hypot(gx, gz) > 4.2) return false;
        z.ort.px = Math.max(b[0] + .5, Math.min(b[3] - .5, c.ort.px));
        z.ort.pz = Math.max(b[2] + .5, Math.min(b[5] - .5, c.ort.pz));
        Vorschlag v = new Vorschlag();
        v.p.add(z);
        return versuche(v, minQuote());
    }

    // ── Pruefen und uebernehmen ─────────────────────────────────────────

    private boolean versuche(Vorschlag v, double min) {
        for (var eintrag : v.b.entrySet()) {
            BlockPos b = eintrag.getKey();
            // Zaeune und Mauern ragen in die Zelle darueber
            if (Sprung.form(eintrag.getValue()).hoch > 1 && luft.contains(b.above())) return false;
            if (!a.frei.test(b.getX(), b.getY(), b.getZ()) || luft.contains(b) || f.get(b.getX(), b.getY(), b.getZ()) != Sprung.Form.LUFT) return false;
        }
        Punkt end = v.p.get(v.p.size() - 1), c = letzter();
        if (end.art != Elem.ZIEL || a.ziel == null) {
            int top = (int) Math.floor(end.ort.hoch - 1 + 1e-6);
            if (top < a.unten.an(end.ort.px, end.ort.pz) || top > a.oben.an(end.ort.px, end.ort.pz)) return false;
            if (end.art == Elem.ZIEL && top < a.zielMin) return false;
            if (a.zielY != Integer.MIN_VALUE && (top > a.zielY || end.art == Elem.ZIEL && top != a.zielY)) return false;
            if (!voran(c, end)) return false;
        }
        // Keine Abkuerzung von einer viel frueheren Stelle hierher
        for (int k = 0; k < v.p.size(); k++) {
            int j = punkte.size() + k;
            for (int i = 0; i < j - FERN && i < punkte.size(); i++) if (Sprung.nahe(punkte.get(i).ort, v.p.get(k).ort)) return false;
        }
        for (Punkt p : v.p) if (p.blink >= 0 && p.zellen.length * 8.6 + 22 > leiterAn(a.stufe)) p.blink = -1;
        for (var e : v.b.entrySet()) f.set(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ(), Sprung.form(e.getValue()));
        Set<BlockPos> neu = new HashSet<>();
        double anteil = 1;
        boolean ok = true;
        Punkt von = c;
        for (Punkt p : v.p) {
            // Kopf und Koerper frei?
            if (p.leiter()) {
                BlockPos t = p.zellen[0];
                for (int y = p.ort.unten(); y <= p.ort.oben() + 2 && ok; y++) {
                    Sprung.Form q = f.get(t.getX(), y, t.getZ());
                    if (q.b.length > 0 && q.leiter < 0) ok = false;
                    neu.add(new BlockPos(t.getX(), y, t.getZ()));
                }
                if (ok && !Sprung.hinauf(f, p.ort)) ok = false;
            } else for (BlockPos b : p.zellen) for (int k = 1; k <= 2 && ok; k++) {
                BlockPos q = b.above(k);
                Sprung.Form g = f.get(q.getX(), q.getY(), q.getZ());
                if (g.b.length > 0 && g.leiter < 0) ok = false;
            }
            if (!ok) break;
            if (Sprung.grenze(von.ort, p.ort, p) != null) { ok = false; break; }
            double[][] wahl = {null};
            double q = Sprung.quote(f, von.ort, p.ort, p.schleim, p.neo, min, new Freihalten(neu), wahl);
            p.plan = wahl[0];
            if (q < min) { ok = false; break; }
            p.quote = q;
            anteil *= q;
            von = p;
        }
        if (!ok) {
            for (BlockPos b : v.b.keySet()) f.set(b.getX(), b.getY(), b.getZ(), null);
            return false;
        }
        List<BlockPos> dazu = new ArrayList<>();
        for (Punkt p : v.p) if (!p.leiter()) for (BlockPos b : p.zellen) for (int k = 1; k <= 3; k++) neu.add(b.above(k));
        for (BlockPos b : neu) if (!v.b.containsKey(b) && luft.add(b)) dazu.add(b);
        schritte.add(new Schritt(new ArrayList<>(v.b.keySet()), dazu, v.p.size(), anteil, abschnitt, imAbschnitt, produkt, marke));
        bau.putAll(v.b);
        punkte.addAll(v.p);
        for (Punkt p : v.p) if (!p.leiter() || v.p.size() < 3) imAbschnitt++;
        imAbschnitt = Math.min(imAbschnitt, schritte.get(schritte.size() - 1).imAbschnitt + (v.p.size() > 3 ? 2 : 1));
        produkt *= anteil;
        return true;
    }

    /** Sammelt alle Zellen, durch die eine Bahn fuehrt, auch zwischen zwei Ticks. */
    private static final class Freihalten implements Sprung.Spur {
        private final Set<BlockPos> aus;
        private double lx, ly = -1e9, lz;
        Freihalten(Set<BlockPos> aus) { this.aus = aus; }
        @Override public void an(double x, double y, double z) {
            if (Math.abs(x - lx) < 1.5 && Math.abs(y - ly) < 1.5 && Math.abs(z - lz) < 1.5) Sprung.zellen(aus, Math.min(x, lx), Math.min(y, ly), Math.min(z, lz), Math.max(x, lx), Math.max(y, ly), Math.max(z, lz));
            else Sprung.zellen(aus, x, y, z, x, y, z);
            lx = x;
            ly = y;
            lz = z;
        }
    }

    private void zurueck() {
        if (schritte.isEmpty()) return;
        Schritt s = schritte.remove(schritte.size() - 1);
        for (BlockPos b : s.bloecke) { bau.remove(b); f.set(b.getX(), b.getY(), b.getZ(), null); }
        luft.removeAll(s.luft);
        for (int i = 0; i < s.punkte; i++) punkte.remove(punkte.size() - 1);
        abschnitt = s.abschnitt;
        imAbschnitt = s.imAbschnitt;
        produkt = s.produkt;
        marke = s.marke;
    }

    /** Geht es Richtung Wegmarke (oder hinauf)? */
    private boolean voran(Punkt c, Punkt e) {
        if (a.steigen && e.ort.hoch >= c.ort.hoch + 3) return true;
        if (a.marken.isEmpty()) return true;
        double[] m = zielmarke();
        return abstand(e, m) < abstand(c, m) - .7;
    }

    // ── Auswahl ─────────────────────────────────────────────────────────

    private static final EnumMap<Elem, int[]> GEWICHT = new EnumMap<>(Elem.class);
    static {
        // je Stufe F E D C B A S SS SSS
        GEWICHT.put(Elem.STEIN, new int[]{50, 34, 24, 16, 10, 7, 5, 4, 3});
        GEWICHT.put(Elem.BRUECHIG, new int[]{10, 12, 14, 14, 12, 12, 11, 10, 10});
        GEWICHT.put(Elem.TAKT, new int[]{0, 6, 8, 8, 8, 8, 8, 8, 8});
        GEWICHT.put(Elem.SCHMAL, new int[]{10, 14, 16, 18, 18, 18, 18, 18, 18});
        GEWICHT.put(Elem.SAEULE, new int[]{30, 30, 28, 26, 24, 22, 20, 20, 20});
        GEWICHT.put(Elem.SPIRALE, new int[]{4, 12, 16, 20, 22, 24, 24, 24, 24});
        GEWICHT.put(Elem.PAAR, new int[]{4, 10, 16, 20, 24, 26, 28, 28, 28});
        GEWICHT.put(Elem.WANDLEITER, new int[]{4, 10, 14, 18, 20, 22, 24, 24, 24});
        GEWICHT.put(Elem.SPROSSEN, new int[]{6, 10, 16, 18, 20, 22, 24, 24, 24});
        GEWICHT.put(Elem.DECKE, new int[]{4, 6, 8, 8, 8, 8, 8, 8, 8});
        GEWICHT.put(Elem.LEITERDECKE, new int[]{0, 4, 8, 12, 14, 14, 14, 14, 14});
        GEWICHT.put(Elem.ABSPRUNG, new int[]{0, 6, 12, 18, 22, 24, 26, 26, 26});
        GEWICHT.put(Elem.FENSTER, new int[]{4, 8, 12, 14, 14, 14, 14, 14, 14});
        GEWICHT.put(Elem.NEO, new int[]{0, 0, 22, 34, 36, 36, 34, 32, 32});
        GEWICHT.put(Elem.NEO2, new int[]{0, 0, 0, 0, 24, 30, 34, 36, 36});
        GEWICHT.put(Elem.NEOLEITER, new int[]{0, 0, 0, 16, 24, 28, 30, 32, 32});
        GEWICHT.put(Elem.SCHLEIM, new int[]{0, 5, 8, 8, 8, 8, 8, 8, 8});
        GEWICHT.put(Elem.EIS, new int[]{0, 4, 8, 10, 10, 10, 10, 10, 10});
        GEWICHT.put(Elem.BLINK, new int[]{0, 0, 8, 12, 14, 16, 18, 18, 18});
        GEWICHT.put(Elem.PENDEL, new int[]{0, 4, 8, 10, 12, 12, 12, 12, 12});
    }

    private Elem waehle() {
        int s = Math.min(8, a.stufe);
        if (obenAuf() && !a.nur.contains(Elem.STEIN)) return r.nextInt(3) == 0 ? Elem.SCHMAL : Elem.STEIN;
        if (einfach) {
            Elem[] leicht = a.nur.contains(Elem.STEIN) ? new Elem[]{Elem.STEIN, Elem.STEIN, Elem.SAEULE} : new Elem[]{Elem.SAEULE};
            return leicht[r.nextInt(leicht.length)];
        }
        int sum = 0;
        Elem vor = letzter().art;
        // Auf Steinen, die gleich weg sind, kann niemand auf den richtigen Moment warten
        boolean eilig = letzter().bruechig || letzter().takt >= 0;
        for (Elem e : a.nur) sum += gewicht(e, s, vor);
        int x = r.nextInt(Math.max(1, sum));
        for (Elem e : a.nur) { x -= gewicht(e, s, vor); if (x < 0) return eilig && (e == Elem.PENDEL || e == Elem.BLINK || e == Elem.TAKT) ? Elem.STEIN : e; }
        return a.nur.iterator().next();
    }

    private int gewicht(Elem e, int s, Elem vor) {
        int w = GEWICHT.get(e)[s];
        if (a.pruefung && e == Elem.NEO2) w = Math.max(w, 18);
        if (a.pruefung && e == Elem.NEO) w = Math.max(w, 24);
        if (a.nur.size() < 10) w = Math.max(w, e == Elem.NEO2 || e == Elem.NEOLEITER ? s >= 2 || a.pruefung ? 8 : 0 : e == Elem.NEO ? s >= 1 ? 10 : 0 : 4);
        if (e == Elem.SCHMAL && (a.nur == GRAT || a.nur == GRATTURM)) w = 70;
        if (e == Elem.SAEULE && (a.nur == NADELTURM || a.nur == GRATTURM)) w = Math.max(w, a.nur == GRATTURM ? 55 : 30);
        return e == vor ? (w + 3) / 4 : w;
    }

    private Direction richtung() {
        double[] m = a.marken.isEmpty() ? new double[]{letzter().ort.px + a.blick.getStepX() * 9, letzter().ort.pz + a.blick.getStepZ() * 9}  : zielmarke();
        double dx = m[0] - letzter().ort.px, dz = m[1] - letzter().ort.pz;
        Direction gx = dx >= 0 ? Direction.EAST : Direction.WEST, gz = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        boolean x = r.nextDouble() < dx * dx / Math.max(1e-6, dx * dx + dz * dz);
        Direction h = x ? gx : gz;
        if (a.steigen && r.nextInt(7) == 0) h = r.nextBoolean() ? h.getClockWise() : h.getCounterClockWise();
        return h;
    }

    // ── Elemente ────────────────────────────────────────────────────────

    /** Bezugszelle am Rand der jetzigen Trittflaeche in Richtung h, seitlich moeglichst bei s. */
    private BlockPos basis(Punkt c, Direction h, int s) {
        int x0 = Integer.MAX_VALUE, z0 = x0, x1 = Integer.MIN_VALUE, z1 = x1, y = c.zellen[0].getY();
        for (BlockPos b : c.zellen) { x0 = Math.min(x0, b.getX()); x1 = Math.max(x1, b.getX()); z0 = Math.min(z0, b.getZ()); z1 = Math.max(z1, b.getZ()); }
        Direction q = h.getClockWise();
        int x = h.getStepX() > 0 ? x1 : h.getStepX() < 0 ? x0 : (x0 + x1) / 2, z = h.getStepZ() > 0 ? z1 : h.getStepZ() < 0 ? z0 : (z0 + z1) / 2;
        int w = q.getAxis() == Direction.Axis.X ? (x1 - x0) / 2 : (z1 - z0) / 2;
        int k = Math.max(-w, Math.min(w, s));
        return new BlockPos(x + q.getStepX() * k, y, z + q.getStepZ() * k);
    }

    /** Stelle: fo vorwaerts, s nach rechts, auf Hoehe y. */
    private static BlockPos hin(BlockPos b, Direction h, int fo, int s, int y) {
        Direction q = h.getClockWise();
        return new BlockPos(b.getX() + h.getStepX() * fo + q.getStepX() * s, y, b.getZ() + h.getStepZ() * fo + q.getStepZ() * s);
    }

    /** Ab so vielen Stellen Abstand gilt ein Sprung als Abkuerzung. */
    static final int FERN = 8;

    /** So lange stehen blinkende Leitern mindestens (Ticks). */
    static int leiterAn(int stufe) { return Math.max(84, 130 - stufe * 5); }

    static Block taktBlock(int k) { return Blocks.STAINED_GLASS.pick(k == 0 ? net.minecraft.world.item.DyeColor.CYAN : net.minecraft.world.item.DyeColor.ORANGE); }

    /** Bloecke des Reichs, auf denen man gewoehnlich laeuft (nicht glatt, nicht klebrig, nicht heiss). */
    static Block[] tritte(Theme th) {
        List<Block> l = new ArrayList<>();
        for (Block b : new Block[]{th.wallAlt, th.wall, th.floorAlt, th.floor}) if (griffig(b) && !l.contains(b)) l.add(b);
        if (l.isEmpty()) l.add(Blocks.STONE_BRICKS);
        return l.toArray(new Block[0]);
    }

    private static boolean griffig(Block b) {
        Sprung.Form f = Sprung.form(b.defaultBlockState());
        return f.ganz() && f.reibung <= 0.601 && f.tempo == 1 && b.getJumpFactor() == 1 && b != Blocks.MAGMA_BLOCK;
    }

    /** Heller Block, auf dem man stehen kann. */
    static Block lampe(Theme th) { return griffig(th.light) ? th.light : Blocks.SEA_LANTERN; }

    private Block[] tritte;
    private Block tritt(int k) { if (tritte == null) tritte = tritte(a.th); return tritte[Math.min(k, tritte.length - 1)]; }
    private Block stein() { int k = r.nextInt(6); return tritt(k < 3 ? 0 : k < 5 ? 1 : 2); }
    private Block mauer() { Block b = r.nextInt(5) == 0 ? a.th.wallAlt : a.th.wall; return Sprung.form(b.defaultBlockState()).ganz() && b != Blocks.MAGMA_BLOCK ? b : tritt(0); }
    private Block kappe() { return tritt(2); }

    private static BlockState leiter(Direction d) { return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, d); }

    private Punkt block(Vorschlag v, BlockPos b, BlockState st, Elem art) {
        v.b.put(b, st);
        double[] q = Sprung.form(st).b;
        // Oberste Teilbox ist die Trittflaeche
        int o = 0;
        for (int i = 6; i < q.length; i += 6) if (q[i + 4] > q[o + 4]) o = i;
        Punkt p = new Punkt(Sprung.Ort.tritt(new double[]{b.getX() + q[o], b.getY() + q[o + 1], b.getZ() + q[o + 2], b.getX() + q[o + 3], b.getY() + q[o + 4], b.getZ() + q[o + 5]}), new BlockPos[]{b}, art);
        v.p.add(p);
        return p;
    }

    private Punkt block(Vorschlag v, BlockPos b, Block m, Elem art) { return block(v, b, m.defaultBlockState(), art); }

    /** Leiterstueck von y0 bis y1 an der Stelle (x, z) von b, zeigt nach d. */
    private Punkt sprossen(Vorschlag v, BlockPos b, int y0, int y1, Direction d, Elem art) {
        BlockPos[] c = new BlockPos[y1 - y0 + 1];
        for (int y = y0; y <= y1; y++) { c[y - y0] = new BlockPos(b.getX(), y, b.getZ()); v.b.put(c[y - y0], leiter(d)); }
        Punkt p = new Punkt(Sprung.Ort.leiter(c, Sprung.seite(d)), c, art);
        v.p.add(p);
        return p;
    }

    private void saeule(Vorschlag v, BlockPos b, int y0, int y1) { for (int y = y0; y <= y1; y++) v.b.put(new BlockPos(b.getX(), y, b.getZ()), (y == y1 ? kappe() : mauer()).defaultBlockState()); }

    private int stufe() { return einfach ? 0 : Math.min(8, a.stufe); }

    /** Zufaellige Luecke nahe an der Grenze dieser Stufe. */
    private int luecke(int max, int dy) {
        int s = stufe();
        int g = Math.min(max, dy >= 0 ? s < 1 ? 2 : 3 : s < 2 ? 3 : 4);
        if (g < 1) return -1;
        return s >= 4 ? Math.max(1, g - (r.nextInt(3) == 0 ? 1 : 0)) : 1 + r.nextInt(g);
    }

    private int hoehe() { return (int) Math.floor(letzter().ort.hoch - 1 + 1e-6); }
    private boolean schluss() { return abschnitt == a.abschnitte - 1 && imAbschnitt >= a.schritte; }

    /** Zu tief (-1) oder zu hoch (1) fuer den weiteren Weg? */
    private int rand() {
        Punkt c = letzter();
        int top = hoehe();
        if (a.zielMin != Integer.MIN_VALUE && top < a.zielMin && (schluss() || abschnitt == a.abschnitte - 1 && r.nextInt(2) == 0)) return -1;
        return top <= a.unten.an(c.ort.px, c.ort.pz) + 2 ? -1 : top >= a.oben.an(c.ort.px, c.ort.pz) - 2 ? 1 : 0;
    }

    private int steig() {
        if (a.steigen) return r.nextInt(5) == 0 ? 0 : 1;
        int rand = rand();
        if (rand < 0 && r.nextInt(4) > 0) return 1;
        if (rand > 0 && r.nextInt(4) > 0) return -1 - r.nextInt(3);
        int k = r.nextInt(10);
        return k < 4 ? 1 : k < 7 ? 0 : k < 9 ? -1 : -2;
    }

    private Vorschlag entwurf(Elem e) {
        Punkt c = letzter();
        Direction h = richtung();
        int s = r.nextInt(5) - 2;
        if (r.nextInt(3) == 0) s = 0;
        int fuss = (int) Math.floor(c.ort.hoch + 1e-6);
        Vorschlag v = new Vorschlag();
        BlockPos b = basis(c, h, s);
        switch (e) {
            case STEIN, BRUECHIG, PENDEL -> {
                int u = e == Elem.PENDEL ? -r.nextInt(2) : steig(), g = e == Elem.PENDEL ? 3 : luecke(Sprung.luecke(u, s), u);
                if (g < 1) return null;
                if (e == Elem.PENDEL) s = 0;
                Punkt p = block(v, hin(b, h, g + 1, s, fuss - 1 + u), e == Elem.BRUECHIG ? Blocks.AMETHYST_BLOCK : stein(), e);
                p.bruechig = e == Elem.BRUECHIG;
                if (e == Elem.PENDEL) {
                    p.pendel = new double[]{(c.ort.px + p.ort.px) / 2, fuss + .9, (c.ort.pz + p.ort.pz) / 2};
                    p.schwung = h.getClockWise();
                }
            }
            case TAKT -> {
                int f0 = 0, s0 = 0, y = fuss - 1;
                for (int k = 0; k < 2 + r.nextInt(2); k++) {
                    int u = r.nextInt(2), g = luecke(Sprung.luecke(u, 1), u);
                    f0 += g + 1;
                    s0 += r.nextInt(3) - 1;
                    y += u;
                    Punkt p = block(v, hin(b, h, f0, s0, y), taktBlock(k % 2), e);
                    p.takt = k % 2;
                }
                block(v, hin(b, h, f0 + 2 + r.nextInt(2), s0, y), stein(), e);
            }
            case SCHMAL -> {
                int k = 1 + r.nextInt(stufe() >= 3 ? 3 : 2), f0 = 0, s0 = 0;
                double hoch = c.ort.hoch;
                for (int i = 0; i < k; i++) {
                    BlockState st = schmal();
                    double top = Sprung.form(st).hoch;
                    int g = 1 + r.nextInt(stufe() >= 2 ? 3 : 2);
                    f0 += g + 1;
                    s0 += r.nextInt(3) - 1;
                    double want = hoch + (a.steigen || r.nextInt(5) < 2 + (rand() < 0 ? 2 : 0) ? 1.01 : r.nextInt(3) == 0 ? -.9 : .05);
                    int y = (int) Math.floor(want - top + 1e-6);
                    Punkt p = block(v, hin(b, h, f0, s0, y), st, e);
                    hoch = p.ort.hoch;
                }
            }
            case SAEULE, BLINK, LEITERDECKE -> {
                int un = r.nextInt(stufe() >= 3 ? 4 : 3) - 2;
                if (a.steigen) un = Math.max(un, -1);
                int seite = e == Elem.LEITERDECKE ? 0 : r.nextInt(stufe() >= 4 ? 5 : 3);
                int max = seite == 0 ? Sprung.leiterVorn(un) : Sprung.leiterQuer(un);
                int g = stufe() >= 3 ? Math.max(1, max - r.nextInt(2)) : 1 + r.nextInt(Math.max(1, Math.min(max, 3)));
                if (e == Elem.LEITERDECKE) { g = 1 + r.nextInt(2); un = g == 1 ? -1 - r.nextInt(2) : -2; }
                int lang = 3 + r.nextInt(3);
                int y0 = fuss + un, y1 = Math.max(y0 + lang - 1, fuss + 2);
                int rechts = r.nextBoolean() ? 1 : -1;
                BlockPos l, w;
                Direction d;
                if (seite == 0) { l = hin(b, h, g + 1, s, 0); w = hin(b, h, g + 2, s, 0); d = h.getOpposite(); }
                else if (seite <= 2) { l = hin(b, h, g + 1, s, 0); w = hin(b, h, g + 1, s + rechts, 0); d = rechts > 0 ? h.getCounterClockWise() : h.getClockWise(); }
                else if (seite == 3) { g = 1; l = hin(b, h, g + 2, rechts, 0); w = hin(b, h, g + 1, rechts, 0); d = h; }
                else { l = hin(b, h, g + 1, rechts * (1 + r.nextInt(2)), 0); w = l.relative(h); d = h.getOpposite(); }
                if (e == Elem.LEITERDECKE) {
                    int hd = r.nextInt(2);
                    for (int k = 1; k <= g; k++) for (int q = -1; q <= 1; q++) v.b.put(hin(b, h, k, s + q, fuss + 2 + (g == 2 && hd == 1 ? 1 : 0)), mauer().defaultBlockState());
                }
                Punkt p = sprossen(v, l, y0, y1, d, e);
                if (e == Elem.BLINK) p.blink = r.nextInt(2);
                saeule(v, w, y0 - 1 - r.nextInt(2), y1);
                v.p.add(oben(w, y1, e));
            }
            case ABSPRUNG -> {
                // Die Saeule ragt ueber die Leiter hinaus: von der Leiter geht es nur im Sprung weiter
                int rechts = r.nextBoolean() ? 1 : -1, g = stufe() >= 3 ? 2 + r.nextInt(2) : 1 + r.nextInt(2);
                Direction d = rechts > 0 ? h.getCounterClockWise() : h.getClockWise();
                int y0 = fuss - r.nextInt(2), y1 = fuss + 3 + r.nextInt(3);
                sprossen(v, hin(b, h, g + 1, 0, 0), y0, y1, d, e);
                saeule(v, hin(b, h, g + 1, rechts, 0), y0 - 1, y1 + 3);
                block(v, hin(b, h, g + 1 + r.nextInt(2), -rechts * 2, y1 - 2), stein(), e);
            }
            case SPIRALE -> {
                int g = 1 + r.nextInt(stufe() >= 3 ? 3 : 2), dreh = r.nextBoolean() ? 1 : -1, n = 2 + r.nextInt(stufe() >= 3 ? 3 : 2);
                int ov = stufe() >= 5 ? r.nextInt(3) < 2 ? Sprung.ECKE_SCHWER : 3 : stufe() >= 3 ? 3 : Sprung.ECKE_LEICHT;
                BlockPos w = hin(b, h, g + 2, s, 0);
                Direction d = h.getOpposite();
                int y0 = fuss - r.nextInt(2), y1 = y0 + 3;
                int boden = y0 - 1;
                for (int k = 0; k < n; k++) {
                    sprossen(v, w.relative(d), y0, y1, d, e);
                    if (k == n - 1) break;
                    d = dreh > 0 ? d.getClockWise() : d.getCounterClockWise();
                    y0 = y1 - ov;
                    y1 = y1 + 2 + r.nextInt(2);
                }
                saeule(v, w, boden, y1);
                v.p.add(oben(w, y1, e));
            }
            case PAAR -> {
                // Zwei Saeulen einander gegenueber, quer zum Weg; es geht im Zickzack hinauf
                int g = 1 + r.nextInt(stufe() >= 3 ? 3 : 2), lu = stufe() >= 3 && r.nextInt(3) > 0 ? 2 : 1, rechts = r.nextBoolean() ? 1 : -1, n = 2 + r.nextInt(stufe() >= 3 ? 3 : 2), vs = stufe() >= 4 && r.nextBoolean() ? 1 : 0;
                BlockPos l1 = hin(b, h, g + 1, 0, 0), w1 = hin(b, h, g + 1, rechts, 0), l2 = hin(b, h, g + 1 + vs, -rechts * (lu + 1), 0), w2 = hin(b, h, g + 1 + vs, -rechts * (lu + 2), 0);
                Direction d1 = rechts > 0 ? h.getCounterClockWise() : h.getClockWise(), d2 = d1.getOpposite();
                int y0 = fuss - 1, y1 = fuss + (lu == 2 ? 5 : 3), phase = r.nextInt(2);
                boolean blink = stufe() >= 4 && r.nextInt(4) == 0;
                int unten1 = y0 - 1, unten2 = 0, top1 = y1, top2 = y1;
                for (int k = 0; k < n; k++) {
                    boolean eins = k % 2 == 0;
                    Punkt p = sprossen(v, eins ? l1 : l2, y0, y1, eins ? d1 : d2, e);
                    if (blink && k > 0) p.blink = (phase + k) % 2;
                    if (k == 1) unten2 = y0 - 1;
                    if (eins) top1 = y1; else top2 = y1;
                    if (k == n - 1) break;
                    int ov = Sprung.GEGENUEBER[lu] + (stufe() < 3 ? 1 : 0);
                    y0 = y1 - ov;
                    y1 = Math.max(y0 + 3, y1 + 2 + r.nextInt(2));
                }
                boolean endeEins = (n - 1) % 2 == 0;
                // Die Saeule, an der es nicht endet, ragt etwas hoeher, damit man nicht oben heraussteigt
                saeule(v, w1, unten1, endeEins ? y1 : top1 + 2);
                saeule(v, w2, unten2, endeEins ? top2 + 2 : y1);
                v.p.add(oben(endeEins ? w1 : w2, y1, e));
            }
            case WANDLEITER -> {
                // Leiterstuecke an einer Wand laengs des Wegs, von einem zum naechsten
                int rechts = r.nextBoolean() ? 1 : -1, g = 1 + r.nextInt(stufe() >= 3 ? 3 : 2), n = 2 + r.nextInt(stufe() >= 3 ? 3 : 2);
                Direction d = rechts > 0 ? h.getCounterClockWise() : h.getClockWise();
                int f0 = g + 1, y0 = fuss - 1, y1 = fuss + 3, lo = y0, hi = y1, fl = f0;
                for (int k = 0; k < n; k++) {
                    sprossen(v, hin(b, h, f0, 0, 0), y0, y1, d, e);
                    fl = f0;
                    lo = Math.min(lo, y0);
                    hi = Math.max(hi, y1);
                    if (k == n - 1) break;
                    int lu = stufe() >= 4 && r.nextInt(2) == 0 ? 2 : 1;
                    int ov = Sprung.QUER[lu] + (stufe() < 3 ? 1 : 0);
                    y0 = y1 - ov;
                    y1 = y0 + ov + 1 + r.nextInt(2);
                    f0 += lu + 1;
                }
                int ende = y1;
                for (int k = g; k <= fl + (r.nextInt(2)); k++) for (int y = lo - 1; y <= (k == fl ? ende : hi + 1); y++) v.b.put(hin(b, h, k, rechts, y), (k == fl && y == ende ? kappe() : mauer()).defaultBlockState());
                v.p.add(oben(hin(b, h, fl, rechts, 0), ende, e));
            }
            case SPROSSEN -> {
                int rechts = r.nextBoolean() ? 1 : -1, n = 3 + r.nextInt(stufe() >= 3 ? 3 : 2), g = 1 + r.nextInt(2);
                Direction d = rechts > 0 ? h.getCounterClockWise() : h.getClockWise();
                int f0 = g + 1, y = fuss + r.nextInt(2), lo = y, hi = y;
                for (int k = 0; k < n; k++) {
                    BlockPos q = hin(b, h, f0, 0, y);
                    sprossen(v, q, y, y, d, e);
                    Punkt o = block(new Vorschlag(), q, leiter(d), e);
                    v.p.add(o);
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                    if (k == n - 1) break;
                    int[] m = null;
                    for (int t = 0; t < 12 && m == null; t++) { int[] x = Sprung.SPROSSEN[r.nextInt(Sprung.SPROSSEN.length)]; if (x[2] >= (stufe() < 2 ? 94 : stufe() < 4 ? 80 : 60) && (x[1] > 0 || r.nextInt(3) == 0)) m = x; }
                    if (m == null) return null;
                    f0 += m[0];
                    y += m[1];
                }
                for (int k = g; k <= f0 + 1; k++) for (int q = lo - 1; q <= hi + 2; q++) v.b.put(hin(b, h, k, rechts, q), mauer().defaultBlockState());
                block(v, hin(b, h, f0 + 2 + r.nextInt(2), -rechts * r.nextInt(2), y), stein(), e);
            }
            case DECKE -> {
                int g0 = luecke(3, 0), k = r.nextInt(3);
                int g = k == 0 ? 1 : k == 1 ? 1 + (stufe() >= 7 ? r.nextInt(2) : 0) : 2 + r.nextInt(2);
                int y = fuss - 1 - r.nextInt(2);
                block(v, hin(b, h, g0 + 1, s, y), stein(), e);
                for (int q = g0 + 1; q <= g0 + g + 2; q++) for (int w = -1; w <= 1; w++) {
                    BlockPos p = hin(b, h, q, s + w, y + (k == 2 ? 4 : 3));
                    v.b.put(p, k == 1 ? Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP) : mauer().defaultBlockState());
                }
                block(v, hin(b, h, g0 + g + 2, s, y), stein(), e);
            }
            case FENSTER -> {
                int vor = r.nextInt(2), nach = 1 + r.nextInt(vor == 0 && stufe() >= 2 ? 2 : 1);
                boolean niedrig = vor == 0 && stufe() >= 3 && r.nextBoolean(), lt = r.nextInt(3) > 0;
                int dy = niedrig ? -1 : 0, wf = vor + 1;
                for (int q = -2; q <= 2; q++) for (int y = fuss - 2; y <= fuss + 5; y++) {
                    boolean loch = q == 0 && y >= fuss && y < fuss + 3;
                    if (loch && niedrig && y == fuss + 2) v.b.put(hin(b, h, wf, s + q, y), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                    else if (!loch) v.b.put(hin(b, h, wf, s + q, y), (Math.abs(q) == 2 ? tritt(0) : mauer()).defaultBlockState());
                }
                int zf = wf + nach + 1;
                if (lt) {
                    sprossen(v, hin(b, h, zf, s, 0), fuss - 1 + dy, fuss + 3, h.getOpposite(), e);
                    saeule(v, hin(b, h, zf + 1, s, 0), fuss - 2 + dy, fuss + 3);
                    v.p.add(oben(hin(b, h, zf + 1, s, 0), fuss + 3, e));
                } else block(v, hin(b, h, zf, s, fuss - 1 + dy), stein(), e);
            }
            case NEO, NEO2, NEOLEITER -> neo(v, b, h, s, fuss, e);
            case SCHLEIM -> {
                int[] m = Sprung.SCHLEIM[r.nextInt(Sprung.SCHLEIM.length)];
                BlockPos sch = hin(b, h, m[1] + 1, 0, fuss - 1 - m[0]);
                v.b.put(sch, Blocks.SLIME_BLOCK.defaultBlockState());
                Punkt p = block(v, hin(b, h, m[1] + m[3] + 2, 0, fuss - 1 - m[0] + m[2]), stein(), e);
                p.schleim = sch;
            }
            case EIS -> {
                int g0 = 1 + r.nextInt(2), n = 4, y = fuss - 1 + (r.nextInt(3) == 0 ? -1 : 0);
                BlockPos[] z = new BlockPos[n];
                for (int k = 0; k < n; k++) { z[k] = hin(b, h, g0 + 1 + k, 0, y); v.b.put(z[k], (stufe() >= 4 && k > 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState()); }
                v.p.add(flaeche(z, e));
                block(v, hin(b, h, g0 + n + (stufe() >= 3 ? 4 : 3) + 1, 0, y - (stufe() < 4 ? r.nextInt(2) : 0)), stein(), e);
            }
            case ABSATZ, ZIEL -> {
                int u = a.zielY != Integer.MIN_VALUE && e == Elem.ZIEL ? a.zielY - (fuss - 1) : Math.min(1, steig()), g = 1 + r.nextInt(2);
                if (u > 1) return null;
                BlockPos m = hin(b, h, g + 2, s, fuss - 1 + u);
                BlockPos[] z = new BlockPos[9];
                int k = 0;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { z[k] = m.offset(dx, 0, dz); v.b.put(z[k], (dx == 0 && dz == 0 ? lampe(a.th) : kappe()).defaultBlockState()); k++; }
                Punkt p = flaeche(z, e);
                p.pad = true;
                v.p.add(p);
            }
        }
        return v.p.isEmpty() ? null : v;
    }

    /** Neo: Anlaufflaeche, Pfosten genau im Weg, Landung direkt dahinter oder auf einer Leiter. */
    private void neo(Vorschlag v, BlockPos b, Direction h, int s, int fuss, Elem e) {
        int g0 = 1 + r.nextInt(stufe() >= 3 ? 3 : 2), y = fuss - 1 - (g0 == 3 ? r.nextInt(2) : 0) + (g0 < 3 && r.nextInt(2) == 0 ? 1 : 0);
        double min = minQuote() * 100;
        int[] m = null;
        int[][] t = e == Elem.NEO ? Sprung.NEO : e == Elem.NEO2 ? Sprung.NEO2 : Sprung.NEOLEITER;
        int anteil = e == Elem.NEOLEITER ? 3 : 4;
        for (int k = 0; k < 10 && m == null; k++) { int[] x = t[r.nextInt(t.length)]; if (x[anteil] >= min - 4) m = x; }
        if (m == null) return;
        int lauf = e == Elem.NEOLEITER ? 2 : m[1];
        BlockPos[] z = new BlockPos[lauf];
        for (int k = 0; k < lauf; k++) { z[k] = hin(b, h, g0 + 1 + k, s, y); v.b.put(z[k], (k == lauf - 1 ? kappe() : tritt(0)).defaultBlockState()); }
        v.p.add(flaeche(z, e));
        int pf = g0 + lauf + 1, hoch = y + 4;
        if (e != Elem.NEOLEITER) {
            for (int k = 0; k < m[0]; k++) for (int q = y - 1; q <= hoch; q++) v.b.put(hin(b, h, pf + k, s, q), mauer().defaultBlockState());
            Punkt p = block(v, hin(b, h, pf + m[0] + m[3], s, y - m[2]), stein(), e);
            p.neo = true;
            return;
        }
        Punkt p;
        BlockPos w;
        int f0 = y + 1, top = f0 + 2 + r.nextInt(2);
        if (m[0] == 0) {
            w = hin(b, h, pf, s, 0);
            for (int q = f0 + m[1] - 1; q <= top; q++) v.b.put(hin(b, h, pf, s, q), (q == top ? kappe() : mauer()).defaultBlockState());
            p = sprossen(v, hin(b, h, pf + 1, s, 0), f0 + m[1], top, h, e);
        } else {
            for (int q = y - 1; q <= hoch; q++) v.b.put(hin(b, h, pf, s, q), mauer().defaultBlockState());
            w = hin(b, h, pf + 2 + m[2], s, 0);
            p = sprossen(v, hin(b, h, pf + 1 + m[2], s, 0), f0 + m[1], top, h.getOpposite(), e);
            saeule(v, w, f0 + m[1] - 1, top);
        }
        p.neo = true;
        v.p.add(oben(w, top, e));
    }

    /** Trittflaeche oben auf einer schon geplanten Saeule. */
    private Punkt oben(BlockPos w, int y, Elem e) { return flaeche(new BlockPos[]{new BlockPos(w.getX(), y, w.getZ())}, e); }

    private BlockState schmal() {
        int k = r.nextInt(stufe() >= 3 ? 6 : stufe() >= 1 ? 4 : 2);
        return switch (k) {
            case 0, 1 -> r.nextBoolean() ? mauerBlock(a.th).defaultBlockState() : Blocks.IRON_TRAPDOOR.defaultBlockState();
            case 2 -> Blocks.LANTERN.defaultBlockState();
            case 3 -> Blocks.IRON_CHAIN.defaultBlockState();
            case 4 -> zaunBlock(a.th).defaultBlockState();
            default -> Blocks.END_ROD.defaultBlockState();
        };
    }

    static Block mauerBlock(Theme th) {
        return switch (th) {
            case GOBLIN -> Blocks.MOSSY_COBBLESTONE_WALL; case SPIDER -> Blocks.DEEPSLATE_BRICK_WALL; case ICE -> Blocks.DIORITE_WALL; case INSECT -> Blocks.MUD_BRICK_WALL;
            case INFERNO -> Blocks.POLISHED_BLACKSTONE_BRICK_WALL; case VOID -> Blocks.END_STONE_BRICK_WALL; case WRACK -> Blocks.ANDESITE_WALL; case TIDE -> Blocks.PRISMARINE_WALL;
            case COG -> Blocks.BRICK_WALL; case BLOOD -> Blocks.RED_NETHER_BRICK_WALL; case TOMB -> Blocks.SANDSTONE_WALL; default -> Blocks.STONE_BRICK_WALL;
        };
    }

    static Block zaunBlock(Theme th) {
        return switch (th) { case GOBLIN, TOMB, INSECT -> Blocks.SPRUCE_FENCE; case TIDE, WRACK, ICE -> Blocks.WARPED_FENCE; case VOID -> Blocks.DARK_OAK_FENCE; default -> Blocks.NETHER_BRICK_FENCE; };
    }

    // ── Notweg ──────────────────────────────────────────────────────────

    /** Wenn gar nichts passt: ein gerader, sicherer Weg (Steg, am Ende eine Leiter). */
    private void notweg() {
        notweg = true;
        Punkt c = letzter();
        if (a.ziel != null || a.zielY != Integer.MIN_VALUE) {
            double[] z = a.ziel != null ? mitte(a.ziel) : new double[]{a.marken.get(0)[0], a.marken.get(0)[1], a.zielY + 1};
            int y = c.zellen[0].getY(), x = (int) Math.floor(c.ort.px), q = (int) Math.floor(c.ort.pz), zx = (int) Math.floor(z[0]), zz = (int) Math.floor(z[1]);
            int steg = (int) Math.round(z[2]) - 1 - y;
            while (Math.abs(x - zx) + Math.abs(q - zz) > 1) {
                if (Math.abs(x - zx) > Math.abs(q - zz)) x += Integer.signum(zx - x); else q += Integer.signum(zz - q);
                BlockPos b = new BlockPos(x, y, q);
                if (a.frei.test(x, y, q)) { bau.put(b, kappe().defaultBlockState()); punkte.add(flaeche(new BlockPos[]{b}, Elem.STEIN)); }
            }
            if (a.ziel == null) {
                Punkt p = flaeche(new BlockPos[]{new BlockPos(zx, a.zielY, zz)}, Elem.ZIEL);
                p.pad = true;
                for (int k = 0; k <= steg; k++) { bau.put(new BlockPos(zx, y + k, zz), tritt(0).defaultBlockState()); if (k > 0) bau.put(new BlockPos(x, y + k, q), leiter(Direction.getApproximateNearest(x - zx, 0, q - zz))); }
                punkte.add(p);
            } else {
                Punkt p = flaeche(a.ziel, Elem.ZIEL);
                p.pad = true;
                punkte.add(p);
            }
            return;
        }
        BlockPos b = basis(c, a.blick, 0);
        for (int k = 1; k <= 4; k++) { b = hin(b, a.blick, 2, 0, b.getY()); bau.put(b, stein().defaultBlockState()); punkte.add(flaeche(new BlockPos[]{b}, Elem.STEIN)); }
        BlockPos m = hin(b, a.blick, 3, 0, b.getY());
        BlockPos[] z = new BlockPos[9];
        int k = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { z[k] = m.offset(dx, 0, dz); bau.put(z[k++], kappe().defaultBlockState()); }
        Punkt p = flaeche(z, Elem.ZIEL);
        p.pad = true;
        punkte.add(p);
    }

    /** Muss diese Zelle fuer einen Sprung frei bleiben? */
    boolean haelt(BlockPos b) { return luft.contains(b); }

    /** Anteil, mit dem die ganze Strecke ohne Fehler gelingt. */
    double gesamt() { double q = 1; for (Punkt p : punkte) q *= p.quote; return q; }
}
