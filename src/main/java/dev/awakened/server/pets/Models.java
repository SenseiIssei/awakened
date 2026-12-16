package dev.awakened.server.pets;

import dev.awakened.server.pets.Model.Anim;

/**
 * Handgebaute Voxel-Modelle. Grundregel: grosser Kopf, grosse Augen, kleiner
 * Koerper. Stufe 2 und 3 ersetzen oder ergaenzen Teile (groessere Fluegel,
 * Hoerner, Leuchten), damit nie mehr als 22 Teile gleichzeitig stehen.
 */
public final class Models {
    private Models() {}

    // ---------------------------------------------------------------- Drachen

    /** Feuerdrache: rundlich, Flammenkamm, brennende Schwanzspitze. */
    static Model glutwelpe() {
        Model m = new Model().head(0, 7, 1).height(17).flap(30, 14, 12);
        m.box('A', 0, 3.9f, -0.6f, 5.4f, 5, 6).box('B', 0, 3.6f, 0.6f, 3.8f, 4.2f, 5.6f);
        m.hd('A', 0, 10, 1.6f, 8, 6.6f, 6.6f).hd('B', 0, 8.4f, 5.4f, 4.6f, 2.8f, 2);
        m.eyes(2.5f, 10.8f, 4.85f, 2.1f, 2.9f);
        m.hdPair('C', 2.6f, 14.2f, -0.2f, 1.4f, 3, 1.4f, -28, 0, -12);
        m.glow(true).hdRot('G', 0, 14.4f, 0.6f, 1.2f, 3, 2.6f, -16, 0, 0).glow(false);
        m.stage(1, 1).wings('C', 5, 7.4f, -1.8f, 5, 3.6f, 0.7f, 0, 14, 18, 2.4f, 6.4f);
        m.stage(2, 2).wings('C', 6, 8, -1.8f, 7, 4.8f, 0.7f, 0, 14, 20, 2.4f, 6.4f);
        m.stage(3, 3).wings('C', 7.2f, 8.8f, -1.8f, 9.4f, 6.2f, 0.7f, 0, 14, 22, 2.4f, 6.4f).all();
        m.legs('A', 1.9f, 1, 1.6f, 2, 2.2f, 2.4f, false).legs('A', 2, 1, -2.2f, 2.2f, 2.2f, 2.6f, true);
        m.tail('A', 0, 3.2f, -4.8f, 2.6f, 2.4f, 3.6f, 0, 0, 0, 0, 3.2f, -3);
        m.tail('A', 0, 4, -7.4f, 1.7f, 1.7f, 3, -22, 0, 0, 0, 3.2f, -3);
        m.glow(true).tail('G', 0, 6, -8.8f, 2, 3, 2, 0, 45, 0, 0, 3.2f, -3);
        m.stage(3, 3).hdRot('G', 0, 13.6f, -2.2f, 1, 2.4f, 2, -40, 0, 0).all().glow(false);
        return m;
    }

    /** Eisdrache: schlank, Eiszapfen-Kragen, hochgezogene Ohrflossen. */
    static Model reifling() {
        Model m = new Model().head(0, 7.4f, 1).height(17).flap(24, 20, 14);
        m.box('A', 0, 3.8f, -0.8f, 4.8f, 4.8f, 6.4f).box('B', 0, 3.4f, 0.4f, 3.2f, 4, 6);
        m.box('C', 0, 6.4f, 1.4f, 6.2f, 1.4f, 3.4f);
        m.hd('A', 0, 10.4f, 1.8f, 7.4f, 6.4f, 6.2f).hd('B', 0, 8.8f, 5.3f, 4, 2.4f, 1.8f);
        m.eyes(2.3f, 11, 4.85f, 2, 2.8f);
        m.ears('C', 4.6f, 12.6f, 0.6f, 1, 4.4f, 2.6f, -14, 0, -26);
        m.stage(1, 1).hdRot('G', 0, 14.2f, 1.4f, 1.4f, 2.6f, 1.4f, -10, 45, 0);
        m.stage(2, 3).hdPair('G', 1.7f, 14.8f, 0.8f, 1.3f, 4, 1.3f, -20, 45, -6).all();
        m.stage(1, 1).wings('D', 5.2f, 7.8f, -2, 5.4f, 3.2f, 0.6f, 0, 18, 26, 2.2f, 6.2f);
        m.stage(2, 2).wings('D', 6.2f, 8.4f, -2, 7.4f, 4.4f, 0.6f, 0, 18, 28, 2.2f, 6.2f);
        m.stage(3, 3).wings('D', 7.4f, 9.4f, -2, 9.8f, 5.8f, 0.6f, 0, 18, 30, 2.2f, 6.2f).all();
        m.legs('A', 1.7f, 1, 1.6f, 1.8f, 2.2f, 2.2f, false).legs('A', 1.8f, 1, -2.6f, 2, 2.2f, 2.4f, true);
        m.tail('A', 0, 3, -5.6f, 2, 2, 4.4f, 8, 0, 0, 0, 3, -3.4f);
        m.glow(true).tail('G', 0, 3.6f, -8.6f, 2.6f, 2.6f, 2.6f, 35, 45, 0, 0, 3, -3.4f);
        m.stage(3, 3).rot('G', 0, 7.2f, -2.4f, 1.4f, 2.8f, 1.4f, -24, 45, 0).all().glow(false);
        return m;
    }

    /** Sturmdrache: Wolkenmaehne, Blitzhoerner, schwebt. */
    static Model boenling() {
        Model m = new Model().head(0, 7.4f, 1).height(17).flap(34, 10, 10);
        m.box('A', 0, 4, -0.6f, 4.6f, 4.8f, 6).box('B', 0, 3.6f, 0.4f, 3.2f, 4, 5.8f);
        m.box('D', 0, 7.2f, -0.6f, 6.8f, 3, 4.6f);
        m.hd('A', 0, 10.6f, 1.8f, 7.6f, 6.2f, 6.2f).hd('B', 0, 9, 5.4f, 4.4f, 2.4f, 2);
        m.eyes(2.4f, 11.2f, 4.9f, 2.1f, 2.6f);
        m.glow(true).hdPair('G', 2.7f, 14.6f, 0.6f, 1.1f, 3, 1.1f, -20, 0, -30).hdPair('G', 3.9f, 16.2f, -0.6f, 1, 2.6f, 1, -20, 0, 18).glow(false);
        m.stage(1, 1).wings('C', 5.2f, 7.8f, -2.2f, 5.6f, 3, 0.6f, 0, 22, 14, 2.4f, 6.8f);
        m.stage(2, 2).wings('C', 6.4f, 8.2f, -2.2f, 7.8f, 4, 0.6f, 0, 22, 16, 2.4f, 6.8f);
        m.stage(3, 3).wings('C', 7.6f, 9, -2.2f, 10.2f, 5.4f, 0.6f, 0, 22, 18, 2.4f, 6.8f).all();
        m.legs('A', 1.7f, 1.2f, 1.4f, 1.8f, 2, 2, false).legs('A', 1.8f, 1.2f, -2.4f, 1.8f, 2, 2, true);
        m.tail('A', 0, 3.6f, -5, 1.9f, 1.9f, 4, 0, 14, 0, 0, 3.6f, -3);
        m.glow(true).tail('G', 0.6f, 4.4f, -8, 1.2f, 3, 3, 30, 0, 0, 0, 3.6f, -3);
        m.glow(false);
        return m;
    }

    /** Kristalldrache: Amethystruecken, Prismenhoerner, kreisende Splitter. */
    static Model prismling() {
        Model m = new Model().head(0, 7, 1).height(17).flap(22, 18, 14);
        m.box('A', 0, 4, -0.6f, 5.2f, 5, 6.2f).box('B', 0, 3.6f, 0.4f, 3.6f, 4.2f, 6);
        m.hd('A', 0, 10.2f, 1.6f, 7.8f, 6.6f, 6.4f).hd('B', 0, 8.6f, 5.3f, 4.4f, 2.6f, 1.8f);
        m.eyes(2.5f, 10.9f, 4.75f, 2.1f, 2.9f);
        m.hdPair('C', 2.7f, 14.6f, 0.2f, 1.7f, 3.8f, 1.7f, -22, 45, -16);
        m.glow(true).rot('G', 0, 8, -1.4f, 1.8f, 3.6f, 1.8f, -18, 45, 0).rot('G', 0.9f, 6.8f, -3.6f, 1.4f, 2.6f, 1.4f, -32, 45, 0);
        m.stage(2, 3).spin('G', 8, 11, 0, 1.2f, 2.4f, 1.2f, 0, 45, 12, 0, 0).spin('G', -8, 9, 0, 1.2f, 2.4f, 1.2f, 0, 45, -12, 0, 0).all().glow(false);
        m.stage(1, 1).wings('C', 5, 7.4f, -1.8f, 4.8f, 3.6f, 0.7f, 0, 14, 24, 2.4f, 6.4f);
        m.stage(2, 2).wings('C', 5.8f, 8, -1.8f, 6.6f, 4.8f, 0.7f, 0, 14, 26, 2.4f, 6.4f);
        m.stage(3, 3).wings('C', 7, 8.8f, -1.8f, 9, 6.2f, 0.7f, 0, 14, 28, 2.4f, 6.4f).all();
        m.legs('A', 1.9f, 1, 1.6f, 2, 2.2f, 2.4f, false);
        m.box('A', 0, 1.1f, -2.2f, 5.6f, 2.2f, 2.6f);
        m.tail('A', 0, 3.2f, -5, 2.4f, 2.2f, 4, 6, 0, 0, 0, 3.2f, -3.2f);
        m.glow(true).tail('G', 0, 3.4f, -8, 2.2f, 2.2f, 3, 45, 0, 45, 0, 3.2f, -3.2f).glow(false);
        return m;
    }

    /** Leerendrache: fast schwarz, violette Augenlichter, zerrissene Fluegel, Halo. */
    static Model leerling() {
        Model m = new Model().head(0, 7.2f, 1).height(17.5f).flap(26, 22, 16);
        m.box('A', 0, 4.2f, -0.6f, 5, 4.8f, 6).box('B', 0, 4, 0.5f, 3.2f, 3.8f, 5.6f);
        m.hd('A', 0, 10.4f, 1.6f, 7.8f, 6.6f, 6.6f).hd('B', 0, 8.7f, 5.4f, 4, 2.2f, 1.8f);
        m.glow(true).hdPair('G', 2.4f, 11, 4.85f, 2.2f, 2.8f, 0.5f, 0, 0, 0).glow(false);
        m.hdPair('K', 2.5f, 10.9f, 5, 1, 2, 0.5f, 0, 0, 0);
        m.hdPair('C', 3, 14.2f, -0.6f, 1.5f, 4.2f, 1.5f, -42, 0, -20);
        m.stage(1, 1).wings('C', 5.2f, 7.8f, -2, 5.4f, 4, 0.6f, 0, 16, 30, 2.4f, 6.4f);
        m.stage(2, 2).wings('C', 6.4f, 8.6f, -2, 7.6f, 5, 0.6f, 0, 16, 32, 2.4f, 6.4f);
        m.stage(3, 3).wings('C', 7.8f, 9.6f, -2, 10.4f, 6.4f, 0.6f, 0, 16, 34, 2.4f, 6.4f).all();
        m.legs('A', 1.8f, 1.2f, 1.4f, 1.8f, 2, 2.2f, false).legs('A', 1.9f, 1.2f, -2.4f, 2, 2, 2.4f, true);
        m.tail('A', 0, 3.6f, -5, 2.2f, 2.2f, 4, -8, 0, 0, 0, 3.6f, -3).tail('C', 0, 4.8f, -8.2f, 1.4f, 1.4f, 3.4f, -26, 0, 0, 0, 3.6f, -3);
        m.glow(true).spin('G', 0, 17, 3.4f, 1.3f, 1.3f, 1.3f, 30, 45, 0, 0, 0.6f);
        m.stage(2, 3).spin('G', 0, 17, -2.6f, 1.3f, 1.3f, 1.3f, 30, 45, 0, 0, 0.6f).all().glow(false);
        return m;
    }

    /** Uralter Drache der Morgenroete: lang, Barteln, Krone, Sonnenscheibe. */
    static Model morgenwyrm() {
        Model m = new Model().head(0, 9, 3).height(20).flap(20, 30, 18);
        m.box('A', 0, 6, 0, 5.6f, 5.2f, 6).box('B', 0, 5.4f, 1, 4, 4.6f, 5.6f);
        m.hd('A', 0, 12.4f, 4, 7.6f, 6.4f, 7).hd('B', 0, 10.8f, 8, 4.6f, 2.8f, 2.4f);
        m.eyes(2.3f, 13.1f, 7.4f, 2, 2.6f);
        m.hdPair('C', 2.6f, 17, 1.6f, 1.4f, 4.6f, 1.4f, -34, 0, -14);
        m.glow(true).hdRot('G', 0, 16.4f, 3.6f, 1.6f, 2.6f, 1.6f, 0, 45, 0).glow(false);
        m.add('D', 2.6f, 8.8f, 8.2f, 0.7f, 4, 0.7f, 18, 0, 22, Anim.EAR, 2.4f, 10.6f, 8.2f);
        m.add('D', -2.6f, 8.8f, 8.2f, 0.7f, 4, 0.7f, 18, 0, -22, Anim.EAR, -2.4f, 10.6f, 8.2f);
        m.box('D', 0, 9, 0, 6.2f, 2, 5);
        m.stage(1, 1).wings('C', 6.4f, 9.2f, -0.6f, 7, 4.8f, 0.7f, 0, 14, 20, 2.6f, 8);
        m.stage(2, 2).wings('C', 7.4f, 9.6f, -0.6f, 9, 5.6f, 0.7f, 0, 14, 22, 2.6f, 8);
        m.stage(3, 3).wings('C', 8.6f, 10.2f, -0.6f, 11.6f, 6.8f, 0.7f, 0, 14, 24, 2.6f, 8).all();
        m.legs('A', 2.2f, 2.4f, 1.6f, 2, 2.6f, 2.2f, false);
        m.tail('A', 0, 5.4f, -5, 4.2f, 4, 5, 6, 0, 0, 0, 5.6f, -2.6f).tail('A', 0, 5.4f, -9, 2.8f, 2.8f, 4.4f, -8, 0, 0, 0, 5.6f, -2.6f);
        m.glow(true).tail('G', 0, 6.6f, -12, 2.6f, 4, 2, -20, 0, 0, 0, 5.6f, -2.6f);
        m.stage(2, 3).spin('G', 0, 11, -8.4f, 1.8f, 1.8f, 1.8f, 45, 45, 0, 0, 0).all().glow(false);
        return m;
    }

    // ---------------------------------------------------------------- Tiere

    /** Mondhase: lange Ohren, Sichel auf der Stirn. */
    static Model mondhase() {
        Model m = new Model().head(0, 6.4f, 1.4f).height(18);
        m.box('A', 0, 3.6f, -0.8f, 5.4f, 5, 6).box('B', 0, 3, 0.6f, 3.8f, 3.6f, 5.2f);
        m.hd('A', 0, 8.6f, 2, 7.2f, 6, 6.2f).hd('B', 0, 7.2f, 5.2f, 3.2f, 2.2f, 1.2f).hd('C', 0, 8, 5.9f, 1, 0.8f, 0.5f);
        m.eyes(2.2f, 9.1f, 4.95f, 1.9f, 2.6f);
        m.ears('A', 1.9f, 14.4f, 1.4f, 2, 6.2f, 1.2f, -10, 0, -8).ears('C', 1.9f, 14.3f, 2, 1, 4.6f, 0.7f, -10, 0, -8);
        m.glow(true).hdRot('G', 0, 11.2f, 5, 1.6f, 1.6f, 0.6f, 0, 0, 45).glow(false);
        m.legs('A', 1.6f, 0.9f, 2, 1.9f, 1.8f, 2.4f, false).legs('A', 2.6f, 1.4f, -1.8f, 2, 2.6f, 4, true);
        m.tail('B', 0, 3.8f, -4.4f, 2.6f, 2.6f, 2.2f, 0, 0, 0, 0, 3.8f, -3.6f);
        m.glow(true).stage(2, 3).spin('G', 0, 19.4f, 0.8f, 1.8f, 1.8f, 1.8f, 45, 0, 45, 0, 0.8f);
        m.stage(3, 3).spin('G', 6.6f, 12, 0.8f, 1, 1, 1, 45, 0, 45, 0, 0.8f).all().glow(false);
        return m;
    }

    /** Moosschildkroete: Moospanzer mit Bluete. */
    static Model moosling() {
        Model m = new Model().head(0, 4.6f, 4).height(13);
        m.box('A', 0, 4.4f, -1, 9, 3.6f, 9.4f).box('D', 0, 6.8f, -1, 7, 2, 7.4f).box('B', 0, 2.4f, -1, 8, 1.2f, 8.4f);
        m.hd('B', 0, 5.6f, 6.2f, 6, 5.2f, 5);
        m.eyes(1.9f, 6, 8.6f, 1.8f, 2.4f);
        m.hd('C', 2.4f, 4.4f, 8.6f, 1, 0.7f, 0.5f).hd('C', -2.4f, 4.4f, 8.6f, 1, 0.7f, 0.5f);
        m.hd('D', 0, 8.5f, 5.6f, 4, 0.8f, 3.4f);
        m.legs('B', 3.4f, 1, 2.4f, 2.4f, 2.4f, 2.4f, false).legs('B', 3.4f, 1, -4.2f, 2.4f, 2.4f, 2.4f, true);
        m.tail('B', 0, 2.8f, -6.4f, 1.6f, 1.4f, 2, 0, 0, 0, 0, 2.8f, -5.6f);
        m.box('E', 1.6f, 8.6f, -2.4f, 0.7f, 2, 0.7f).glow(true).rot('G', 1.6f, 10, -2.4f, 2.4f, 1.2f, 2.4f, 0, 45, 0).glow(false);
        m.stage(2, 3).box('E', -1.8f, 8.8f, 0, 0.7f, 2.4f, 0.7f).bob('C', -1.8f, 11, 0, 2.6f, 2.2f, 2.6f, 0, 30, 0);
        m.stage(3, 3).rot('G', 0, 8.4f, -3.6f, 1.8f, 1, 1.8f, 0, 45, 0).all();
        return m;
    }

    /** Funkenfuchs: grosse Ohren, buschiger Schweif mit Funkenspitze. */
    static Model funkelfuchs() {
        Model m = new Model().head(0, 6.4f, 1.8f).height(16);
        m.box('A', 0, 4, -0.8f, 4.6f, 4.4f, 6.6f).box('B', 0, 4.4f, 1.6f, 3.6f, 3.8f, 2.6f);
        m.hd('A', 0, 8.6f, 2.4f, 7.6f, 5.8f, 5.8f).hd('B', 0, 6.9f, 5.8f, 4.2f, 2.2f, 2.2f).hd('K', 0, 7.7f, 6.9f, 1.1f, 0.9f, 0.6f);
        m.eyes(2.4f, 9, 5.15f, 1.9f, 2.5f);
        m.ears('A', 2.7f, 13, 2, 2.6f, 4, 1.4f, 0, 0, -12).ears('D', 2.8f, 12.8f, 2.6f, 1.4f, 2.6f, 0.6f, 0, 0, -12);
        m.legs('D', 1.5f, 1, 1.6f, 1.6f, 2.4f, 1.6f, false).legs('D', 1.5f, 1, -3, 1.6f, 2.4f, 1.6f, true);
        m.tail('A', 0, 5.4f, -5.6f, 3.4f, 3.4f, 4.4f, 24, 0, 0, 0, 4.6f, -3.8f);
        m.glow(true).tail('G', 0, 7.4f, -8.6f, 2.8f, 2.8f, 2.8f, 24, 0, 45, 0, 4.6f, -3.8f);
        m.stage(2, 3).hdRot('G', 0, 11.8f, 5.2f, 1.4f, 1.4f, 0.6f, 0, 0, 45);
        m.stage(3, 3).spin('G', 6.6f, 9, -1, 1, 1, 1, 45, 0, 45, 0, -1).spin('G', -6.6f, 7, -1, 1, 1, 1, 45, 0, 45, 0, -1).all().glow(false);
        return m;
    }

    /** Schattenkaetzchen: violette Augen, langer Schwanz, schwebende Schattenflocken. */
    static Model duesterpfote() {
        Model m = new Model().head(0, 6, 1.8f).height(15);
        m.box('A', 0, 3.8f, -1, 4.2f, 4, 6.4f).box('B', 0, 4, 1.7f, 2.8f, 2.8f, 1.6f);
        m.hd('A', 0, 8.2f, 2.2f, 7.4f, 6, 5.8f).hd('B', 0, 6.6f, 5.1f, 2.8f, 1.6f, 0.9f).hd('C', 0, 7.5f, 5.3f, 0.9f, 0.6f, 0.5f);
        m.glow(true).hdPair('G', 2.2f, 8.8f, 4.95f, 2.2f, 2.6f, 0.5f, 0, 0, 0).glow(false).hdPair('K', 2.2f, 8.8f, 5.1f, 0.9f, 2.4f, 0.5f, 0, 0, 0);
        m.ears('A', 2.5f, 12.2f, 2, 2.2f, 3, 1.2f, 0, 0, -10).ears('C', 2.5f, 12, 2.5f, 1.1f, 1.8f, 0.6f, 0, 0, -10);
        m.legs('A', 1.3f, 0.9f, 1.4f, 1.5f, 2.2f, 1.6f, false).legs('A', 1.3f, 0.9f, -3.2f, 1.5f, 2.2f, 1.6f, true);
        m.tail('A', 0, 6, -5, 1.3f, 5, 1.3f, 38, 0, 0, 0, 4.8f, -4).tail('A', 0, 9, -6, 1.3f, 3, 1.3f, -14, 0, 0, 0, 4.8f, -4);
        m.glow(true).stage(2, 3).bob('G', 4.8f, 11.6f, -2.2f, 0.9f, 0.9f, 0.9f, 45, 0, 45);
        m.stage(3, 3).bob('G', -5, 10, -3.4f, 1.1f, 1.1f, 1.1f, 45, 0, 45).all().glow(false);
        return m;
    }

    /** Talerfrosch: sitzt auf Muenzen, Krone ab Stufe 3. */
    static Model talerhupf() {
        Model m = new Model().head(0, 5, 0).height(13);
        m.glow(true).rot('G', 0, 0.5f, 0, 7.4f, 1, 7.4f, 0, 22, 0).glow(false);
        m.box('A', 0, 3.8f, -0.4f, 7, 5, 6.6f).box('B', 0, 3.4f, 1, 5.4f, 4, 4.6f);
        m.hd('A', 0, 7.8f, 0.6f, 8.8f, 4, 6.8f).hd('D', 0, 6.7f, 3.9f, 6, 0.6f, 0.5f);
        m.hdPair('A', 2.8f, 10.6f, 1.4f, 3, 2.8f, 3, 0, 0, 0).hdPair('K', 2.8f, 10.8f, 2.95f, 1.9f, 2, 0.5f, 0, 0, 0);
        m.glow(true).hdPair('W', 2.4f, 11.3f, 3.1f, 0.8f, 0.8f, 0.5f, 0, 0, 0).glow(false);
        m.hdPair('C', 3.6f, 7.4f, 3.95f, 1.2f, 0.8f, 0.5f, 0, 0, 0);
        m.legs('A', 4.2f, 2.2f, -1, 2.4f, 3, 4.4f, false).legs('B', 3, 1.2f, 3, 1.8f, 1.6f, 2.4f, true);
        m.glow(true).stage(2, 3).spin('G', 7.4f, 8, 0, 0.6f, 2, 2, 0, 0, 0, 0, 0).spin('G', -7.4f, 8, 0, 0.6f, 2, 2, 0, 0, 0, 0, 0);
        m.stage(3, 3).hdRot('G', 0, 11, -1, 3.4f, 2.2f, 3.4f, 0, 45, 0).all().glow(false);
        return m;
    }

    /** Wolkenschaf: schwebende Wolke mit Hoernchen. */
    static Model wolkschaf() {
        Model m = new Model().head(0, 6.4f, 3).height(15);
        m.box('A', 0, 5.6f, -1, 8, 6.4f, 8).box('A', 0, 5.8f, -1, 9.4f, 4.4f, 5.6f);
        m.bob('A', 2.2f, 9.2f, -2.6f, 3.4f, 2.4f, 3.4f, 0, 0, 0).bob('A', -2, 9, -0.4f, 3.8f, 2.2f, 3.6f, 0, 0, 0);
        m.hd('B', 0, 8, 4.6f, 5.6f, 5.2f, 4.4f).hd('A', 0, 10.8f, 4.2f, 5, 2, 4);
        m.eyes(1.8f, 8.2f, 6.75f, 1.7f, 2.3f);
        m.hdPair('C', 1.8f, 6.8f, 6.8f, 1, 0.6f, 0.5f, 0, 0, 0);
        m.hdPair('D', 3.2f, 11, 3.8f, 1.6f, 2.2f, 1.6f, 0, 0, -38);
        m.ears('B', 3.8f, 8.4f, 4, 2.4f, 1.4f, 1, 0, 0, -18);
        m.legs('B', 2, 1.6f, 1.4f, 1.4f, 2.6f, 1.4f, false).legs('B', 2, 1.6f, -3.4f, 1.4f, 2.6f, 1.4f, true);
        m.glow(true).stage(3, 3).spin('G', 0, 13.6f, 1, 1.2f, 1.2f, 1.2f, 45, 0, 45, 0, 4.2f).all().glow(false);
        return m;
    }

    /** Sternenwal: winzig, schwebt, Galaxie auf dem Ruecken. */
    static Model sternenwal() {
        Model m = new Model().head(0, 6, 0).height(13).flap(18, 26, -14);
        m.box('A', 0, 6.4f, 0.6f, 8.6f, 6.6f, 9.4f).box('B', 0, 4.2f, 1, 7.4f, 3, 9.2f);
        m.box('A', 0, 6.6f, -5, 5.4f, 4.4f, 3);
        m.eyes(2.9f, 7.6f, 5.2f, 1.9f, 2.5f);
        m.hd('C', 0, 5.1f, 5.4f, 5, 0.6f, 0.5f);
        m.wings('A', 5.8f, 4.2f, 0, 4.4f, 1, 3, 0, -20, -10, 3.8f, 4.6f);
        m.tail('A', 0, 6.8f, -7.4f, 2.8f, 2.4f, 3, 0, 0, 0, 0, 6.6f, -6);
        m.tail('C', 2.4f, 7.2f, -9.4f, 4, 0.9f, 2.6f, 0, 24, 10, 0, 6.6f, -6).tail('C', -2.4f, 7.2f, -9.4f, 4, 0.9f, 2.6f, 0, -24, -10, 0, 6.6f, -6);
        m.glow(true).box('G', 1.8f, 9.6f, 1.6f, 0.9f, 0.6f, 0.9f).box('G', -2.2f, 9.6f, -0.6f, 0.7f, 0.6f, 0.7f).box('G', -0.6f, 9.6f, 3.2f, 0.6f, 0.6f, 0.6f);
        m.bob('G', 0, 11.4f, 1.6f, 1, 1.6f, 1, 0, 45, 0);
        m.stage(2, 3).spin('G', 7.6f, 8.6f, 0, 1.1f, 1.1f, 1.1f, 45, 0, 45, 0, 0);
        m.stage(3, 3).spin('G', -7.6f, 7, 0, 1.4f, 1.4f, 1.4f, 45, 0, 45, 0, 0).spin('G', 0, 11, 8, 0.9f, 0.9f, 0.9f, 45, 0, 45, 0, 0).all().glow(false);
        return m;
    }

    /** Sternqualle: Glasglocke, Leuchtkern, Tentakel. */
    static Model sternqualle() {
        Model m = new Model().head(0, 9, 0).height(16);
        m.hd('A', 0, 10.6f, 0, 8.4f, 5, 8.4f).hd('A', 0, 13.6f, 0, 5.6f, 1.6f, 5.6f).hd('C', 0, 8, 0, 9.4f, 1.2f, 9.4f);
        m.glow(true).hdRot('G', 0, 10.8f, -0.4f, 3.4f, 3.4f, 3.4f, 0, 45, 0).glow(false);
        m.eyes(1.9f, 10.6f, 4.2f, 1.9f, 2.5f);
        m.hdPair('D', 3.2f, 9.2f, 4.25f, 1, 0.7f, 0.5f, 0, 0, 0);
        m.legs('B', 2.8f, 4.6f, 2.4f, 1.1f, 5.6f, 1.1f, false).legs('B', 2.8f, 4.2f, -2.4f, 1.1f, 6.4f, 1.1f, true);
        m.leg('D', 0, 3.8f, 0, 1.3f, 7.2f, 1.3f, false);
        m.glow(true).hdRot('G', 0, 15.2f, 0, 1.8f, 1.8f, 1.8f, 45, 0, 45);
        m.stage(2, 3).leg('G', 1.4f, 4.4f, 0.4f, 0.7f, 5.4f, 0.7f, true);
        m.stage(3, 3).spin('G', 7.4f, 11, 0, 1.1f, 1.1f, 1.1f, 45, 0, 45, 0, 0).spin('G', -7.4f, 10, 0, 1.1f, 1.1f, 1.1f, 45, 0, 45, 0, 0).all().glow(false);
        return m;
    }

    /** Glutkueken: Kugel mit Flammenschopf. */
    static Model aschepiep() {
        Model m = new Model().head(0, 5, 0).height(14).flap(22, 8, -20);
        m.box('A', 0, 4.4f, 0, 7, 5, 6.6f).box('B', 0, 3.6f, 0.8f, 5.6f, 3.4f, 5.6f);
        m.hd('A', 0, 8.8f, 0.6f, 6.6f, 5, 5.8f);
        m.eyes(1.9f, 9, 3.45f, 1.9f, 2.4f);
        m.hd('C', 0, 7.6f, 4.2f, 1.8f, 1.2f, 1.6f);
        m.hdPair('D', 2.7f, 7.4f, 3.5f, 1, 0.8f, 0.5f, 0, 0, 0);
        m.glow(true).hdRot('G', 0, 12.2f, 0.4f, 1.6f, 3, 1.6f, -10, 45, 0);
        m.stage(2, 3).hdRot('G', 1.2f, 11.6f, -0.6f, 1.2f, 2.4f, 1.2f, -20, 45, -24).hdRot('G', -1.2f, 11.6f, -0.6f, 1.2f, 2.4f, 1.2f, -20, 45, 24).all().glow(false);
        m.wings('A', 4, 4.8f, -0.4f, 1.4f, 3.4f, 4.4f, 0, 0, 0, 3.4f, 6.2f);
        m.legs('C', 1.6f, 0.9f, 0.4f, 1, 2, 1, false).legs('C', 1.6f, 0.25f, 1, 1.8f, 0.5f, 2, false);
        m.tail('A', 0, 5.6f, -3.8f, 3, 2.2f, 1.8f, 30, 0, 0, 0, 5, -3);
        m.glow(true).stage(3, 3).tail('G', 0, 7.2f, -4.8f, 1.6f, 2.4f, 1.4f, -30, 45, 0, 0, 5, -3).all().glow(false);
        return m;
    }

    /** Pilzwicht: Fliegenpilzhut, Knopfaugen. */
    static Model sporli() {
        Model m = new Model().head(0, 5, 0).height(15);
        m.box('B', 0, 3.6f, 0, 5, 4, 4.4f);
        m.hd('B', 0, 7, 0.2f, 6.4f, 4.2f, 5.4f);
        m.eyes(1.8f, 7.2f, 2.9f, 1.7f, 2.2f);
        m.hdPair('C', 2.6f, 5.8f, 2.95f, 1, 0.7f, 0.5f, 0, 0, 0);
        m.hd('A', 0, 10, 0, 11, 2.6f, 11).hd('A', 0, 12.2f, 0, 8, 2, 8).hd('A', 0, 13.6f, 0, 4.6f, 1, 4.6f);
        m.hd('W', 3, 13, 2.2f, 1.8f, 0.9f, 1.8f).hd('W', -2.6f, 13, -1.6f, 2.2f, 0.9f, 2.2f).hd('W', -3.2f, 10.2f, 5.4f, 1.8f, 1.6f, 0.6f).hd('W', 5.4f, 10.2f, -1, 0.6f, 1.6f, 2);
        m.legs('B', 3, 3.6f, 0.4f, 1.2f, 2.2f, 1.2f, true).legs('D', 1.3f, 0.8f, 0.2f, 1.8f, 1.6f, 2.2f, false);
        m.glow(true).stage(2, 3).bob('G', 5.6f, 15, 2, 0.9f, 0.9f, 0.9f, 45, 0, 45);
        m.stage(3, 3).bob('G', -5, 15.4f, -2.6f, 1.1f, 1.1f, 1.1f, 45, 0, 45).bob('G', 1, 16.4f, -1, 0.8f, 0.8f, 0.8f, 45, 0, 45).all().glow(false);
        return m;
    }

    /** Perlotter: taucht durch die Luft, haelt eine Perle. */
    static Model perlotter() {
        Model m = new Model().head(0, 8, 0.4f).height(15);
        m.box('A', 0, 4.6f, -0.2f, 5, 6.6f, 4.6f).box('B', 0, 4.6f, 1, 3.6f, 5.6f, 2.8f);
        m.hd('A', 0, 10.4f, 0.6f, 6.8f, 5.2f, 5.4f).hd('B', 0, 9, 3.4f, 4.2f, 2.4f, 1.8f).hd('D', 0, 9.9f, 4.3f, 1.3f, 0.9f, 0.6f);
        m.eyes(2.1f, 11, 3.15f, 1.7f, 2.2f);
        m.ears('D', 3, 13, 0.4f, 1.4f, 1.2f, 1, 0, 0, -14);
        m.legs('A', 2.4f, 5.6f, 2, 1.4f, 1.6f, 2.6f, false);
        m.glow(true).bob('G', 0, 5.8f, 3.8f, 2.2f, 2.2f, 2.2f, 0, 45, 0).glow(false);
        m.legs('D', 1.6f, 0.6f, 0.8f, 2, 1.2f, 2.8f, true);
        m.tail('A', 0, 1.8f, -3.2f, 2.8f, 1.6f, 4.4f, 10, 0, 0, 0, 2, -1.8f).tail('D', 0, 1.2f, -6, 3.4f, 1, 2.6f, 0, 0, 0, 0, 2, -1.8f);
        m.glow(true).stage(2, 3).spin('G', 6, 8, 0, 1, 1, 1, 0, 45, 0, 0, 0);
        m.stage(3, 3).spin('G', -6, 6, 0, 1.2f, 1.2f, 1.2f, 0, 45, 0, 0, 0).all().glow(false);
        return m;
    }

    /** Runenkauz: Eule mit Runenfeder und Buchblick. */
    static Model runenkauz() {
        Model m = new Model().head(0, 7, 0).height(15).flap(28, 12, -24);
        m.box('A', 0, 4.4f, -0.2f, 6.4f, 6, 5.6f).box('B', 0, 4, 1, 4.6f, 4.8f, 4);
        m.hd('A', 0, 10, 0.4f, 8, 6, 6).hdPair('B', 2, 10.2f, 3.4f, 3.4f, 3.8f, 0.5f, 0, 0, 0);
        m.hdPair('K', 2, 10.2f, 3.6f, 2.2f, 2.6f, 0.5f, 0, 0, 0).glow(true).hdPair('W', 1.6f, 11, 3.75f, 0.9f, 0.9f, 0.5f, 0, 0, 0).glow(false);
        m.hd('C', 0, 8.6f, 3.9f, 1.4f, 1.6f, 1.2f);
        m.ears('D', 3.2f, 13.6f, 0.4f, 1.6f, 2.6f, 1.4f, 0, 0, -28);
        m.wings('D', 4, 4.8f, -0.4f, 1.2f, 5, 4.6f, 0, 0, 0, 3.2f, 7);
        m.legs('C', 1.5f, 0.6f, 0.6f, 1.6f, 1.2f, 2.2f, false);
        m.tail('D', 0, 2.4f, -3.6f, 3.4f, 1, 3, -24, 0, 0, 0, 2.8f, -2.6f);
        m.glow(true).hdRot('G', 0, 12.4f, 3.5f, 1.3f, 1.3f, 0.5f, 0, 0, 45);
        m.stage(2, 3).spin('G', 7, 9, 0, 0.4f, 2, 1.6f, 0, 0, 0, 0, 0);
        m.stage(3, 3).spin('G', -7, 7, 0, 0.4f, 2, 1.6f, 0, 0, 0, 0, 0).all().glow(false);
        return m;
    }

    /** Honigbrummer: runde Biene mit Honigkern. */
    static Model honigbrummer() {
        Model m = new Model().head(0, 6, 2).height(14).flap(32, 8, 20);
        m.box('A', 0, 5.6f, -1.6f, 6.4f, 6, 3).box('D', 0, 5.6f, -4, 5.8f, 5.4f, 2).box('A', 0, 5.6f, -5.8f, 4.4f, 4.2f, 1.8f).box('D', 0, 5.6f, 0.2f, 5.8f, 5.6f, 1.2f);
        m.hd('A', 0, 6.6f, 3, 7, 6.4f, 4.6f);
        m.eyes(2.2f, 7, 5.25f, 2, 2.6f);
        m.hdPair('C', 2.9f, 5.2f, 5.3f, 1.1f, 0.7f, 0.5f, 0, 0, 0);
        m.ears('D', 1.6f, 11.2f, 3.6f, 0.6f, 3, 0.6f, 18, 0, -18);
        m.wings('E', 3.8f, 9.8f, -1.4f, 5.4f, 0.5f, 3.6f, 0, 18, 14, 1.4f, 8.8f);
        m.legs('D', 1.6f, 2, -0.6f, 0.8f, 1.6f, 0.8f, false);
        m.tail('D', 0, 5.4f, -7.4f, 1, 1, 1.8f, 0, 0, 0, 0, 5.4f, -6.6f);
        m.glow(true).stage(2, 3).bob('G', 0, 2, -2.4f, 2.2f, 2, 2.2f, 0, 45, 0);
        m.stage(3, 3).hdRot('G', 0, 10.4f, 3, 3, 1.4f, 3, 0, 45, 0).all().glow(false);
        return m;
    }

    /** Sternenhirsch: Kitz mit Geweih aus Licht. */
    static Model sternenkitz() {
        Model m = new Model().head(0, 8, 2.4f).height(19);
        m.box('A', 0, 5.6f, -1, 4.6f, 4.2f, 7).box('B', 0, 5, 1.8f, 3.4f, 3.4f, 1.8f);
        m.hd('A', 0, 10.6f, 3, 6.8f, 5.8f, 5.6f).hd('B', 0, 9, 6.4f, 3.6f, 2.4f, 1.8f).hd('K', 0, 9.8f, 7.3f, 1.2f, 0.8f, 0.5f);
        m.eyes(2, 11.2f, 5.65f, 1.9f, 2.5f);
        m.ears('A', 4, 13, 2, 1.2f, 3, 1.8f, 0, 0, -52);
        m.glow(true).hdPair('G', 1.9f, 15, 2.4f, 0.8f, 3.6f, 0.8f, -8, 0, -18);
        m.stage(2, 3).hdPair('G', 3.6f, 17, 2.2f, 0.7f, 3, 0.7f, 8, 0, -46).all().glow(false);
        m.legs('D', 1.5f, 1.8f, 1.6f, 1.4f, 3.8f, 1.4f, false).legs('D', 1.5f, 1.8f, -3.4f, 1.4f, 3.8f, 1.4f, true);
        m.tail('B', 0, 7, -5, 1.8f, 2.2f, 1.6f, 30, 0, 0, 0, 6.6f, -4.4f);
        m.glow(true).stage(3, 3).spin('G', 0, 13, -6.4f, 1.3f, 1.3f, 1.3f, 45, 0, 45, 0, 0).all().glow(false);
        return m;
    }
}
