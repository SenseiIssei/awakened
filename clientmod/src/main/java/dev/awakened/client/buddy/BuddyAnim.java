package dev.awakened.client.buddy;

import org.joml.Matrix4f;

import static dev.awakened.client.buddy.BuddyModel.*;

/**
 * Bewegung der Begleiterinnen, ohne gespeicherte Animationen: aus Tempo, Hoehe und Ereignissen
 * des Servers werden Haltungen gemischt.
 *
 * Schichten (unten nach oben): Grundhaltung (Arme aus der A-Haltung herab, Atmen, Gewicht
 * verlagern, Umsehen), Gehen/Rennen, Sprung, Sitzen; darueber ersetzen Winken, Pause-Gesten,
 * Angriffe (drei Schlaege im Wechsel je Figur), Fertigkeiten (grosse Bewegung je Figur) und
 * Zusammenzucken die betroffenen Knochen. Zuletzt die Federn fuer Haare, Rock und Schweife.
 *
 * Drehungen gelten in der Ruhehaltung des Modells (x = nach vorn/hinten kippen, y = drehen,
 * z = seitlich). Fuer nach unten zeigende Glieder: x < 0 schwingt nach vorn. Linker Arm:
 * z > 0 hebt ihn nach aussen, rechter Arm: z < 0.
 */
final class BuddyAnim {
    private BuddyAnim() {}

    static final int MAX = 128;
    /** Drehung (x, y, z) und Versatz (x, y, z) je Knochen; nur im Render-Thread. */
    private static final float[] ROT = new float[MAX * 3], OFF = new float[MAX * 3];
    private static final Matrix4f[] WORLD = new Matrix4f[MAX];
    private static final Matrix4f TMP = new Matrix4f();
    static final float[] MATS = new float[MAX * 12];
    static {
        for (int i = 0; i < MAX; i++) WORLD[i] = new Matrix4f();
    }

    // Figuren (wie Buddies.IDS)
    static final int KOHAKU = 0, AKANE = 1, LUNA = 2, HANA = 3;

    private static BuddyModel m;

    /**
     * @param dt       vergangene Takte seit dem letzten Bild (0..3)
     * @param walkPos  Laufschritt (walkAnimationPos)
     * @param walkSpd  Lauftempo des Clients (walkAnimationSpeed)
     * @param headYaw  Kopf gegen Koerper in Grad
     * @param headPitch Kopfneigung in Grad
     * @return Knochenmatrizen (je 12 Werte) in MATS
     */
    static float[] pose(BuddyModel model, BuddyState st, float age, float dt, float walkPos, float walkSpd,
                        float headYaw, float headPitch, boolean crouch) {
        m = model;
        int nb = model.bones;
        java.util.Arrays.fill(ROT, 0, nb * 3, 0);
        java.util.Arrays.fill(OFF, 0, nb * 3, 0);
        float H = model.height;
        float mv = st.move, rn = st.run, sit = st.sit, air = st.air;
        float ph = walkPos * 0.6662f;
        float t = age;

        // ── Grundhaltung ──────────────────────────────────────────────
        float breath = sin(t * 0.075f);
        float shift = sin(t * 0.028f);
        float idle = (1 - mv) * (1 - sit);
        armBase(ARM_L, 0.04f * breath * idle + 0.03f * mv);
        armBase(ARM_R, 0.04f * breath * idle + 0.03f * mv);
        add(FORE_L, -0.28f, 0, 0);
        add(FORE_R, -0.28f, 0, 0);
        add(HAND_L, 0, 0, 0.12f);
        add(HAND_R, 0, 0, -0.12f);
        add(CHEST, 0.03f * breath, 0, 0);
        add(CLAV_L, 0, 0, 0.025f * breath);
        add(CLAV_R, 0, 0, -0.025f * breath);
        // Gewicht verlagern: Huefte seitlich, Beine gleichen aus
        off(HIPS, 0.018f * H * shift * idle, -0.004f * H * Math.abs(shift) * idle, 0);
        add(HIPS, 0, 0.04f * shift * idle, 0.035f * shift * idle);
        add(LEG_L, 0, 0, -0.035f * shift * idle);
        add(LEG_R, 0, 0, -0.035f * shift * idle);
        add(SPINE, 0, 0, -0.03f * shift * idle);
        // Umsehen im Stand
        float look = (sin(t * 0.021f) * sin(t * 0.0137f + 1.3f)) * idle;
        add(HEAD, 0.05f * sin(t * 0.017f) * idle, 0.22f * look, 0.04f * look);
        styleStance(st.style, idle * (1 - sit), t);

        // ── Gehen und Rennen ──────────────────────────────────────────
        if (mv > 0.001f) {
            float c = cos(ph), s = sin(ph);
            float amp = (0.6f + 0.35f * rn) * mv;
            add(LEG_L, -c * amp, 0, 0);
            add(LEG_R, c * amp, 0, 0);
            add(SHIN_L, (0.12f + (0.75f + 0.5f * rn) * Math.max(0, -s)) * mv, 0, 0);
            add(SHIN_R, (0.12f + (0.75f + 0.5f * rn) * Math.max(0, s)) * mv, 0, 0);
            add(FOOT_L, 0.35f * Math.max(0, -c) * mv - 0.15f * Math.max(0, c) * mv, 0, 0);
            add(FOOT_R, 0.35f * Math.max(0, c) * mv - 0.15f * Math.max(0, -c) * mv, 0, 0);
            off(HIPS, 0, -(0.012f + 0.02f * rn) * H * Math.abs(c) * mv, 0.02f * H * rn);
            add(HIPS, 0, 0.13f * c * amp, 0);
            add(CHEST, 0, -0.17f * c * amp, 0);
            add(SPINE, (0.06f + 0.22f * rn) * mv, 0, 0);
            add(HEAD, -(0.04f + 0.12f * rn) * mv, 0, 0);
            float arm = (0.5f + 0.4f * rn) * mv;
            add(ARM_L, c * arm, 0, 0);
            add(FORE_L, -(0.2f + 1.0f * rn) * mv, 0, 0);
            if (st.style == LUNA || st.style == HANA) {
                // Stab in der rechten Hand: Arm kaum schwingen, Hand haelt den Stab senkrecht
                // (sonst pendelt der lange Stab weit aus und reisst die Flaechen an der Hand auf).
                float armR = 0.12f * arm, foreR = -(0.08f + 0.25f * rn) * mv;
                add(ARM_R, -c * armR, 0, 0);
                add(FORE_R, foreR, 0, 0);
                add(HAND_R, c * armR - foreR, 0, 0);
            } else {
                add(ARM_R, -c * arm, 0, 0);
                add(FORE_R, -(0.2f + 1.0f * rn) * mv, 0, 0);
            }
        }

        // ── In der Luft ───────────────────────────────────────────────
        if (air > 0.001f) {
            add(LEG_L, -0.55f * air, 0, 0); add(SHIN_L, 0.9f * air, 0, 0);
            add(LEG_R, -0.15f * air, 0, 0); add(SHIN_R, 0.45f * air, 0, 0);
            raise(ARM_L, 0.45f * air); raise(ARM_R, 0.45f * air);
            add(ARM_L, -0.3f * air, 0, 0); add(ARM_R, -0.3f * air, 0, 0);
        }

        // ── Sitzen (nach langer Pause) ────────────────────────────────
        if (sit > 0.001f) {
            float hip = m.joint[LEG_L * 3 + 1];
            off(HIPS, 0, -(hip - 0.1f * H) * sit, -0.05f * H * sit);
            mixR(LEG_L, -1.42f, 0, 0.13f, sit); mixR(LEG_R, -1.42f, 0, -0.13f, sit);
            mixR(SHIN_L, 0.35f, 0, 0, sit); mixR(SHIN_R, 0.5f, 0, 0, sit);
            mixR(FOOT_L, -0.35f, 0, 0, sit); mixR(FOOT_R, -0.3f, 0, 0, sit);
            mixR(SPINE, -0.12f, 0, 0, sit);
            mixArm(ARM_L, 0.55f, 0, 0.12f, sit); mixArm(ARM_R, 0.55f, 0, 0.12f, sit);
            mixR(FORE_L, -0.05f, 0, 0, sit); mixR(FORE_R, -0.05f, 0, 0, sit);
            add(HEAD, 0.08f * sit, 0.35f * sin(t * 0.011f) * sit, 0.1f * sit);
        }

        // ── Winken beim Erscheinen ────────────────────────────────────
        if (st.greetT > 0) {
            float w = env(1 - st.greetT / 45f, 0.2f, 0.2f);
            mixArm(ARM_R, -0.25f, 0, 2.3f, w);
            mixR(FORE_R, -0.35f, 0, -0.35f + 0.5f * sin(t * 0.85f), w);
            mixR(HAND_R, 0, 0, 0, w);
            add(HEAD, 0, 0, -0.12f * w);
            add(CHEST, 0, 0, -0.05f * w);
        }

        // ── Pause-Gesten ──────────────────────────────────────────────
        if (st.emoteT >= 0) emote(st, t, H);

        // ── Angriff (Haupthand) ───────────────────────────────────────
        if (st.attackT >= 0) attack(st.style, st.combo, st.attackT / 9f, H);

        // ── Fertigkeit (Nebenhand-Schwung vom Server) ────────────────
        if (st.skillT >= 0) skill(st.style, st.skillT / 26f, t, H);

        // ── Treffer ───────────────────────────────────────────────────
        if (st.hurtT >= 0) {
            float w = env(st.hurtT / 8f, 0.15f, 0.6f);
            add(SPINE, -0.22f * w, 0, 0);
            add(HEAD, -0.2f * w, 0, 0.1f * w);
            raise(ARM_L, 0.35f * w); raise(ARM_R, 0.35f * w);
            off(HIPS, 0, 0, -0.03f * H * w);
        }

        if (crouch) {
            add(SPINE, 0.35f, 0, 0);
            add(LEG_L, -0.4f, 0, 0); add(LEG_R, -0.4f, 0, 0);
            add(SHIN_L, 0.6f, 0, 0); add(SHIN_R, 0.6f, 0, 0);
            off(HIPS, 0, -0.06f * H, 0);
        }

        // ── Kopf folgt dem Blick ──────────────────────────────────────
        float yaw = clamp(headYaw, -70, 70) * 0.0174533f, pitch = clamp(headPitch, -40, 40) * 0.0174533f;
        add(NECK, pitch * 0.35f, yaw * 0.35f, 0);
        add(HEAD, pitch * 0.65f, yaw * 0.65f, 0);

        // ── Federn ────────────────────────────────────────────────────
        springs(st, t, dt);

        // ── Matrizen ──────────────────────────────────────────────────
        for (int i = 0; i < nb; i++) {
            float jx = m.joint[i * 3], jy = m.joint[i * 3 + 1], jz = m.joint[i * 3 + 2];
            TMP.translation(jx + OFF[i * 3], jy + OFF[i * 3 + 1], jz + OFF[i * 3 + 2])
                    .rotateXYZ(ROT[i * 3], ROT[i * 3 + 1], ROT[i * 3 + 2]).translate(-jx, -jy, -jz);
            int p = m.parent[i];
            if (p < 0) WORLD[i].set(TMP);
            else WORLD[p].mul(TMP, WORLD[i]);
            Matrix4f w = WORLD[i];
            int o = i * 12;
            MATS[o] = w.m00(); MATS[o + 1] = w.m10(); MATS[o + 2] = w.m20(); MATS[o + 3] = w.m30();
            MATS[o + 4] = w.m01(); MATS[o + 5] = w.m11(); MATS[o + 6] = w.m21(); MATS[o + 7] = w.m31();
            MATS[o + 8] = w.m02(); MATS[o + 9] = w.m12(); MATS[o + 10] = w.m22(); MATS[o + 11] = w.m32();
        }
        return MATS;
    }

    // ── Haltung je Figur im Stand ─────────────────────────────────────

    private static void styleStance(int style, float w, float t) {
        if (w <= 0) return;
        switch (style) {
            case AKANE -> { // Klinge locker gesenkt, linke Hand am Saya
                add(FORE_R, -0.15f * w, 0, 0);
                add(ARM_L, 0.1f * w, 0, 0); add(FORE_L, -0.5f * w, 0, 0);
            }
            case LUNA, HANA -> { // Stab etwas vor dem Koerper, bleibt senkrecht (Hand gleicht das Senken aus)
                add(FORE_R, 0.28f * w, 0, 0); // Unterarm haelt den Stab schon in der Vorlage
                add(ARM_R, -0.12f * w, 0, 0);
                add(HAND_R, 0.12f * w, 0, -ROT[ARM_R * 3 + 2] * w);
            }
            case KOHAKU -> { // Haende locker, Kopf leicht schief
                add(HEAD, 0, 0, 0.08f * w);
                add(FORE_L, -0.25f * w, 0, 0);
            }
            default -> {}
        }
    }


    // ── Pause-Gesten (alle 12 bis 22 s im Stand) ──────────────────────

    private static void emote(BuddyState st, float t, float H) {
        float u = st.emoteT / 50f;
        float w = env(u, 0.18f, 0.22f);
        switch (st.style) {
            case KOHAKU -> { // Haende hinter dem Ruecken, Schweife wedeln (Federn)
                mixArm(ARM_L, 0.45f, 0, 0.05f, w); mixArm(ARM_R, 0.45f, 0, 0.05f, w);
                mixR(FORE_L, -0.6f, 0, -0.5f, w); mixR(FORE_R, -0.6f, 0, 0.5f, w);
                add(HEAD, 0, 0, 0.18f * w * sin(t * 0.2f));
            }
            case AKANE -> { // Klinge auf die Schulter
                mixArm(ARM_R, -1.1f, 0.2f, 0.5f, w);
                mixR(FORE_R, -1.9f, 0, 0, w);
                mixR(HAND_R, 0.6f, 0, 0, w);
                add(HEAD, 0, -0.2f * w, 0);
            }
            case LUNA -> { // Hut zurechtruecken
                mixArm(ARM_L, -2.2f, 0, 0.5f, w);
                mixR(FORE_L, -1.4f, 0, 0, w);
                add(HEAD, 0.12f * w, 0, -0.1f * w);
            }
            case HANA -> { // Strecken
                mixArm(ARM_L, -2.8f, 0, 0.35f, w); mixArm(ARM_R, -2.8f, 0, 0.35f, w);
                mixR(FORE_L, -0.2f, 0, 0, w); mixR(FORE_R, -0.2f, 0, 0, w);
                add(SPINE, -0.15f * w, 0, 0); add(HEAD, -0.2f * w, 0, 0);
                off(HIPS, 0, 0.01f * H * w, 0);
            }
            default -> {}
        }
    }

    // ── Angriffe: drei Schlaege im Wechsel ────────────────────────────

    private static void attack(int style, int combo, float u, float H) {
        if (u > 1) return;
        float wind = smooth(clamp(u / 0.35f, 0, 1));
        float hit = smooth(clamp((u - 0.3f) / 0.3f, 0, 1));
        float w = env(u, 0.12f, 0.35f);
        int c = Math.floorMod(combo, 3);
        switch (style) {
            case AKANE -> {
                if (c == 0) { // waagrechter Schnitt von rechts nach links
                    mixArm(ARM_R, lerp(-1.1f, -1.45f, hit), 0, lerp(0.9f, -0.5f, hit), w);
                    mixR(FORE_R, -0.2f, 0, 0, w);
                    add(CHEST, 0, lerp(-0.55f, 0.6f, hit) * w, 0);
                    add(HIPS, 0, lerp(-0.2f, 0.25f, hit) * w, 0);
                } else if (c == 1) { // von oben nach unten
                    mixArm(ARM_R, lerp(-2.7f, -0.5f, hit), 0, 0.1f, w);
                    mixR(FORE_R, lerp(-0.9f, -0.1f, hit), 0, 0, w);
                    mixArm(ARM_L, lerp(-2.4f, -0.7f, hit), 0, 0.2f, w * 0.8f);
                    add(SPINE, lerp(-0.15f, 0.3f, hit) * w, 0, 0);
                    off(HIPS, 0, 0, 0.05f * H * hit * w);
                } else { // Stoss mit Ausfallschritt
                    mixArm(ARM_R, lerp(0.4f, -1.55f, hit), 0, 0.15f, w);
                    mixR(FORE_R, lerp(-1.5f, 0, hit), 0, 0, w);
                    add(CHEST, 0, lerp(-0.4f, 0.3f, hit) * w, 0);
                    off(HIPS, 0, -0.03f * H * hit * w, 0.09f * H * hit * w);
                    add(LEG_R, -0.65f * hit * w, 0, 0); add(SHIN_R, 0.35f * hit * w, 0, 0);
                    add(LEG_L, 0.45f * hit * w, 0, 0);
                }
            }
            case KOHAKU -> { // Fuchsfeuer aus der Handflaeche, abwechselnd links/rechts
                int arm = c == 1 ? ARM_L : ARM_R, fore = c == 1 ? FORE_L : FORE_R, hand = c == 1 ? HAND_L : HAND_R;
                int other = c == 1 ? ARM_R : ARM_L;
                mixArm(arm, lerp(0.3f, -1.5f, hit), 0, lerp(0.2f, -0.15f, hit), w);
                mixR(fore, lerp(-1.4f, 0, hit), 0, 0, w);
                mixR(hand, lerp(0, -0.9f, hit), 0, 0, w);
                mixArm(other, 0.5f, 0, 0.2f, w * 0.7f);
                add(CHEST, 0, (c == 1 ? -0.35f : 0.35f) * hit * w, 0);
                off(HIPS, 0, 0, 0.04f * H * hit * w);
            }
            case LUNA, HANA -> { // Stab heben und nach vorn richten
                mixArm(ARM_R, lerp(-2.4f, -1.35f, hit), 0, 0.15f, w);
                mixR(FORE_R, lerp(-0.6f, -0.1f, hit), 0, 0, w);
                mixArm(ARM_L, lerp(-0.4f, -1.2f, hit), 0, lerp(0.3f, 0.05f, hit), w * 0.8f);
                mixR(FORE_L, -0.3f, 0, 0, w * 0.8f);
                add(SPINE, lerp(-0.12f, 0.18f, hit) * w, 0, 0);
                add(HEAD, -0.1f * wind * (1 - hit) * w, 0, 0);
            }
            default -> {}
        }
        // Gemeinsam: kleiner Schritt in den Schlag
        add(LEG_R, -0.2f * hit * w, 0, 0);
        add(LEG_L, 0.15f * hit * w, 0, 0);
    }

    // ── Fertigkeiten: grosse Bewegung ─────────────────────────────────

    private static void skill(int style, float u, float t, float H) {
        if (u > 1) return;
        float w = env(u, 0.12f, 0.2f);
        float a = smooth(clamp(u / 0.4f, 0, 1)), b = smooth(clamp((u - 0.4f) / 0.35f, 0, 1));
        switch (style) {
            case AKANE -> { // Ziehen, Drehschnitt um die eigene Achse
                mixArm(ARM_R, lerp(-0.2f, -1.5f, a), 0, lerp(0.3f, -0.9f, a), w);
                mixR(FORE_R, lerp(-1.6f, -0.1f, a), 0, 0, w);
                mixArm(ARM_L, -0.6f, 0, 0.6f, w);
                off(HIPS, 0, -0.06f * H * w, 0);
                add(LEG_L, -0.5f * w, 0, 0.15f * w); add(SHIN_L, 0.7f * w, 0, 0);
                add(LEG_R, 0.35f * w, 0, -0.15f * w); add(SHIN_R, 0.5f * w, 0, 0);
                add(HIPS, 0, b * 6.2832f, 0);
                add(SPINE, 0.2f * w, 0, 0);
            }
            case KOHAKU -> { // beide Haende vor, dann Fuchsfeuer nach oben
                mixArm(ARM_L, lerp(-1.4f, -2.7f, b), 0, lerp(-0.1f, 0.5f, b), w);
                mixArm(ARM_R, lerp(-1.4f, -2.7f, b), 0, lerp(-0.1f, 0.5f, b), w);
                mixR(FORE_L, -0.1f, 0, 0, w); mixR(FORE_R, -0.1f, 0, 0, w);
                mixR(HAND_L, -0.9f, 0, 0, w); mixR(HAND_R, -0.9f, 0, 0, w);
                add(SPINE, lerp(0.15f, -0.2f, b) * w, 0, 0);
                add(HEAD, -0.25f * b * w, 0, 0);
                off(HIPS, 0, 0.04f * H * b * w, 0);
            }
            case LUNA -> { // schwebt, Stab hoch ueber den Kopf
                mixArm(ARM_R, -2.9f, 0, 0.2f, w); mixR(FORE_R, -0.2f, 0, 0, w);
                mixArm(ARM_L, -1.0f, 0, 1.1f, w); mixR(FORE_L, -0.3f, 0, 0, w);
                off(HIPS, 0, (0.12f + 0.02f * sin(t * 0.3f)) * H * a * w, 0);
                add(LEG_L, -0.2f * w, 0, 0); add(SHIN_L, 0.6f * w, 0, 0);
                add(LEG_R, 0.1f * w, 0, 0); add(SHIN_R, 0.3f * w, 0, 0);
                add(HEAD, -0.3f * w, 0, 0); add(SPINE, -0.15f * w, 0, 0);
            }
            case HANA -> { // Gebet, dann Arme weit auf
                float pray = 1 - b;
                mixArm(ARM_L, lerp(-0.9f, -2.5f, b), 0, lerp(-0.35f, 0.9f, b), w);
                mixArm(ARM_R, lerp(-0.9f, -2.5f, b), 0, lerp(-0.35f, 0.9f, b), w);
                mixR(FORE_L, lerp(-1.5f, -0.1f, b), lerp(-0.6f, 0, b), 0, w);
                mixR(FORE_R, lerp(-1.5f, -0.1f, b), lerp(0.6f, 0, b), 0, w);
                add(HEAD, (0.35f * pray - 0.3f * b) * w, 0, 0);
                add(SPINE, (0.1f * pray - 0.15f * b) * w, 0, 0);
                off(HIPS, 0, 0.03f * H * b * w, 0);
            }
            default -> {}
        }
    }

    // ── Federn fuer Haare, Rock und Schweife ──────────────────────────

    private static void springs(BuddyState st, float t, float dt) {
        int nb = m.bones;
        if (st.spring.length != nb * 2) return;
        float sec = Math.min(dt, 3f) * 0.05f;
        if (sec <= 0) {
            for (int i = CORE; i < nb; i++) { ROT[i * 3] += st.spring[i * 2]; ROT[i * 3 + 2] += st.spring[i * 2 + 1]; }
            return;
        }
        float legFwd = Math.min(ROT[LEG_L * 3], ROT[LEG_R * 3]), legBack = Math.max(ROT[LEG_L * 3], ROT[LEG_R * 3]);
        for (int i = CORE; i < nb; i++) {
            int ty = m.type[i], d = m.depth[i];
            float om, ze, gain;
            switch (ty) {
                case T_SKIRT -> { om = 15; ze = 0.5f; gain = 0.05f; }
                case T_TAIL -> { om = 7; ze = 0.28f; gain = 0.12f; }
                case T_CLOTH -> { om = 11; ze = 0.4f; gain = 0.08f; }
                default -> { om = 9.5f; ze = 0.3f; gain = 0.1f; }
            }
            om *= (float) Math.pow(0.85, d);
            // Gegen die Neigung der Eltern: Haare haengen weiter nach unten.
            float pPitch = 0, pRoll = 0;
            if (d == 0) for (int p = m.parent[i]; p >= 0; p = m.parent[p]) {
                pPitch += ROT[p * 3]; pRoll += ROT[p * 3 + 2];
            }
            // Lange Ketten teilen den Ausschlag auf ihre Glieder auf (sonst fliegt ein Zopf waagrecht).
            float share = 2f / (1 + Math.max(1, m.chainN[i]));
            float tx = -pPitch * 0.75f, tz = -pRoll * 0.75f;
            // Fahrtwind und Drehung: nach hinten wehen (x > 0 bei haengenden Straengen)
            tx += share * 0.05f * clamp(st.vf, -8, 8);
            tz += share * (-0.03f * clamp(st.vs, -8, 8) + 0.05f * clamp(st.yawRate, -6, 6));
            if (ty == T_TAIL) { // Schweife wedeln je Kette versetzt
                tz += share * 0.35f * sin(t * 0.13f + d * 0.7f + i * 1.3f);
                tx += share * 0.1f * sin(t * 0.07f + d * 0.5f + i * 0.9f);
            }
            if (ty == T_SKIRT) {
                float fx = m.tail[i * 3 + 2] - m.joint[i * 3 + 2], sx = m.tail[i * 3] - m.joint[i * 3];
                if (fx > Math.abs(sx)) tx = Math.min(tx, legFwd * 0.6f);          // vorn: Beine schieben nach vorn
                else if (-fx > Math.abs(sx)) tx = Math.max(tx, legBack * 0.6f);   // hinten
                tx += 0.04f * clamp(st.vf, -8, 8);
            }
            if (d > 0) { // Glieder weiter unten schwingen nach (Peitsche)
                tx -= 0.45f * st.spring[m.parent[i] * 2];
                tz -= 0.45f * st.spring[m.parent[i] * 2 + 1];
            }
            float ax = st.spring[i * 2], az = st.spring[i * 2 + 1];
            float vx = st.springVel[i * 2], vz = st.springVel[i * 2 + 1];
            // Traegheit: Beschleunigung des Koerpers wirft die Feder entgegen
            float impX = share * (st.accF * gain * 6 - st.accY * gain * 2);
            float impZ = share * (-st.accS * gain * 6);
            int steps = Math.max(1, (int) Math.ceil(sec / (1 / 90f)));
            float h = sec / steps;
            for (int k = 0; k < steps; k++) {
                vx += (-om * om * (ax - tx) - 2 * ze * om * vx + impX) * h;
                vz += (-om * om * (az - tz) - 2 * ze * om * vz + impZ) * h;
                ax += vx * h; az += vz * h;
            }
            ax = clamp(ax, -1.3f, 1.3f); az = clamp(az, -1.3f, 1.3f);
            st.spring[i * 2] = ax; st.spring[i * 2 + 1] = az;
            st.springVel[i * 2] = vx; st.springVel[i * 2 + 1] = vz;
            ROT[i * 3] += ax; ROT[i * 3 + 2] += az;
        }
    }

    // ── Hilfen ────────────────────────────────────────────────────────

    private static void add(int b, float x, float y, float z) {
        if (b >= m.bones) return;
        ROT[b * 3] += x; ROT[b * 3 + 1] += y; ROT[b * 3 + 2] += z;
    }

    private static void off(int b, float x, float y, float z) {
        OFF[b * 3] += x; OFF[b * 3 + 1] += y; OFF[b * 3 + 2] += z;
    }

    /** Hin zu einer festen Drehung (ersetzt anteilig, statt zu addieren). */
    private static void mixR(int b, float x, float y, float z, float w) {
        if (w <= 0 || b >= m.bones) return;
        ROT[b * 3] += (x - ROT[b * 3]) * w;
        ROT[b * 3 + 1] += (y - ROT[b * 3 + 1]) * w;
        ROT[b * 3 + 2] += (z - ROT[b * 3 + 2]) * w;
    }

    private static boolean left(int arm) { return arm == ARM_L; }

    /** Seitliche Drehung des Oberarms: 0 = haengt herab, r > 0 hebt nach aussen. */
    private static float armRoll(int arm, float r) {
        float spread = left(arm) ? m.spreadL : m.spreadR;
        float s = left(arm) ? 1 : -1;
        return s * (r - (spread - 0.14f));
    }

    /** Grundhaltung: Arm aus der A-Haltung herab (plus r anheben). Als erstes je Bild. */
    private static void armBase(int arm, float r) {
        ROT[arm * 3 + 2] = armRoll(arm, r);
    }

    /** Arm zusaetzlich nach aussen heben (r > 0), auf beiden Seiten gleich gemeint. */
    private static void raise(int arm, float r) {
        ROT[arm * 3 + 2] += left(arm) ? r : -r;
    }

    /** Oberarm hin zu (vor/zurueck x, Drehung y, Anheben r). */
    private static void mixArm(int arm, float x, float y, float r, float w) {
        mixR(arm, x, y, armRoll(arm, r), w);
    }

    /** Huellkurve 0..1 mit weichem Ein- und Auslauf. */
    private static float env(float u, float in, float out) {
        if (u <= 0 || u >= 1) return 0;
        if (u < in) return smooth(u / in);
        if (u > 1 - out) return smooth((1 - u) / out);
        return 1;
    }

    private static float smooth(float x) { return x * x * (3 - 2 * x); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float sin(float x) { return (float) Math.sin(x); }
    private static float cos(float x) { return (float) Math.cos(x); }
    static float clamp(float v, float lo, float hi) { return v < lo ? lo : Math.min(hi, v); }

}
