package dev.awakened.client.buddy;

/**
 * Was eine Begleiterin von Bild zu Bild behaelt: Geschwindigkeit, weiche Uebergaenge der Zustaende,
 * laufende Bewegungen (Angriff, Fertigkeit, Winken, Pause-Geste) und die Federn fuer Haare, Rock
 * und Schweife. Ein kleines Objekt je sichtbarer Begleiterin, wird nach kurzer Zeit ohne Bild entfernt.
 */
final class BuddyState {
    final int style;
    BuddyModel model;
    long lastFrame;

    // Weg und Tempo (Welt, Bloecke je Sekunde, geglaettet)
    boolean hasPrev;
    double px, py, pz;
    float lastAge = Float.NaN;
    float vx, vy, vz;
    /** Tempo im Modellraum: vorwaerts, seitwaerts (+X = linke Seite). */
    float vf, vs;
    /** Beschleunigung im Modellraum: vorwaerts, seitwaerts (+X = linke Seite), hoch. */
    float accF, accS, accY;
    float bodyYaw = Float.NaN, yawRate;

    // Weiche Gewichte 0..1
    float move, run, air, sit;
    float idleTicks;

    // Laufende Bewegungen (Takte seit Beginn, < 0 = keine)
    float prevSwing;
    int combo = -1;
    float attackT = -1, skillT = -1, hurtT = -1, greetT = 0, emoteT = -1;
    int emoteKind;
    float nextEmote = 200;
    boolean prevHurt;

    // Gesicht: Ausdruck (0 normal, 1 Augen zu, 2 Mund offen, 3 Laecheln) und Blinzeln
    int face;
    float blinkT = -1, nextBlink = 30 + (float) (Math.random() * 70);

    // Federn: je Knochen zwei Winkel (x, z) und ihre Geschwindigkeit
    float[] spring = new float[0], springVel = new float[0];
    /** Knochenmatrizen des letzten Bildes (die Zeichnung laeuft gesammelt nach dem Einreichen). */
    float[] mats;

    BuddyState(int style) { this.style = style; }

    void bind(BuddyModel m) {
        if (model == m) return;
        model = m;
        spring = new float[m.bones * 2];
        springVel = new float[m.bones * 2];
    }
}
