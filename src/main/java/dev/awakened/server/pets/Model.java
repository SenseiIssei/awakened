package dev.awakened.server.pets;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Voxel-Modell eines Wesens als reine Daten (ohne Minecraft-Klassen).
 * Einheit: 1/16 Block. y = 0 ist der Boden, vorne ist +Z, links (aus Sicht
 * des Wesens) ist +X. Bloecke stehen als Palettenbuchstaben, die Art liefert
 * dazu eine normale und eine schillernde Palette. Feste Buchstaben:
 * K = schwarz (Auge), W = weiss (Glanzpunkt).
 */
public final class Model {
    public enum Anim { NONE, WING_L, WING_R, TAIL, LEG_A, LEG_B, EAR, HEAD, BOB, SPIN }

    /** Ein Quader: Mitte, Groesse, feste Drehung (Grad), Bewegung mit Drehpunkt, Stufen von..bis, leuchtend. */
    public record Part(char pal, float x, float y, float z, float sx, float sy, float sz,
                       float rx, float ry, float rz, Anim anim, float px, float py, float pz,
                       int from, int to, boolean glow) {
        public boolean onHead() { return anim == Anim.HEAD || anim == Anim.EAR; }
    }

    public final List<Part> parts = new ArrayList<>();
    /** Drehpunkt des Kopfs (Nicken, Neigen). */
    public float hx, hy = 7, hz;
    /** Ungefaehre Hoehe in Einheiten (fuer das Namensschild). */
    public float height = 16;
    /** Fluegelschlag: Ausschlag in Grad und Takte je Schlag. */
    public float flapDeg = 26;
    public float flapTicks = 16;
    /** Grundneigung der Fluegel in Grad. */
    public float wingBase = 8;

    // Aktueller Stufenbereich und Leuchten der folgenden Teile.
    private int from = 1, to = 3;
    private boolean glow;

    public Model head(float x, float y, float z) { hx = x; hy = y; hz = z; return this; }
    public Model height(float h) { height = h; return this; }
    public Model flap(float deg, float ticks, float base) { flapDeg = deg; flapTicks = ticks; wingBase = base; return this; }
    public Model stage(int a, int b) { from = a; to = b; return this; }
    public Model all() { return stage(1, 3); }
    public Model glow(boolean g) { glow = g; return this; }

    public Model add(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz, Anim a, float px, float py, float pz) {
        parts.add(new Part(pal, x, y, z, sx, sy, sz, rx, ry, rz, a, px, py, pz, from, to, glow));
        return this;
    }

    /** Starrer Quader am Koerper. */
    public Model box(char pal, float x, float y, float z, float sx, float sy, float sz) {
        return add(pal, x, y, z, sx, sy, sz, 0, 0, 0, Anim.NONE, 0, 0, 0);
    }

    public Model rot(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz) {
        return add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.NONE, 0, 0, 0);
    }

    /** Quader am Kopf. */
    public Model hd(char pal, float x, float y, float z, float sx, float sy, float sz) {
        return add(pal, x, y, z, sx, sy, sz, 0, 0, 0, Anim.HEAD, 0, 0, 0);
    }

    public Model hdRot(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz) {
        return add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.HEAD, 0, 0, 0);
    }

    /** Kopf-Paar, gespiegelt an x = 0. */
    public Model hdPair(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz) {
        hdRot(pal, x, y, z, sx, sy, sz, rx, ry, rz);
        return hdRot(pal, -x, y, z, sx, sy, sz, rx, -ry, -rz);
    }

    /** Grosse Augen: schwarze Flaeche mit weissem Glanzpunkt oben innen. */
    public Model eyes(float x, float y, float frontZ, float w, float h) {
        boolean g = glow;
        hdPair('K', x, y, frontZ, w, h, 0.5f, 0, 0, 0);
        glow = true;
        float hw = w * 0.42f;
        hdPair('W', x - w * 0.5f + hw * 0.5f + 0.15f, y + h * 0.5f - hw * 0.5f - 0.15f, frontZ + 0.16f, hw, hw, 0.5f, 0, 0, 0);
        glow = g;
        return this;
    }

    /** Ohren-Paar, Drehpunkt am unteren Ende. */
    public Model ears(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz) {
        add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.EAR, x, y - sy / 2, z);
        return add(pal, -x, y, z, sx, sy, sz, rx, -ry, -rz, Anim.EAR, -x, y - sy / 2, z);
    }

    /** Fluegel-Paar, Drehpunkt (px, py). */
    public Model wings(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz, float px, float py) {
        add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.WING_L, px, py, z);
        return add(pal, -x, y, z, sx, sy, sz, rx, -ry, -rz, Anim.WING_R, -px, py, z);
    }

    /** Bein-Paar; links LEG_A, rechts LEG_B (swap dreht das um). Drehpunkt oben. */
    public Model legs(char pal, float x, float y, float z, float sx, float sy, float sz, boolean swap) {
        add(pal, x, y, z, sx, sy, sz, 0, 0, 0, swap ? Anim.LEG_B : Anim.LEG_A, x, y + sy / 2, z);
        return add(pal, -x, y, z, sx, sy, sz, 0, 0, 0, swap ? Anim.LEG_A : Anim.LEG_B, -x, y + sy / 2, z);
    }

    public Model leg(char pal, float x, float y, float z, float sx, float sy, float sz, boolean b) {
        return add(pal, x, y, z, sx, sy, sz, 0, 0, 0, b ? Anim.LEG_B : Anim.LEG_A, x, y + sy / 2, z);
    }

    public Model tail(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz, float px, float py, float pz) {
        return add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.TAIL, px, py, pz);
    }

    public Model bob(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz) {
        return add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.BOB, 0, 0, 0);
    }

    /** Kreist um die Achse durch (px, pz). */
    public Model spin(char pal, float x, float y, float z, float sx, float sy, float sz, float rx, float ry, float rz, float px, float pz) {
        return add(pal, x, y, z, sx, sy, sz, rx, ry, rz, Anim.SPIN, px, y, pz);
    }

    public List<Part> forStage(int stage) {
        List<Part> out = new ArrayList<>();
        for (Part p : parts) if (stage >= p.from && stage <= p.to) out.add(p);
        return out;
    }

    /** Ergebnis einer Pose: Verschiebung der Blockecke, Groesse (Bloecke), Drehung. */
    public record Pose(Vector3f translation, Vector3f scale, Quaternionf rotation) {}

    /**
     * Pose eines Teils. t = Takt, moving = laeuft gerade, flyer = schwebt,
     * k = Bloecke je Einheit.
     */
    public Pose pose(Part p, double t, boolean moving, boolean flyer, float k) {
        Quaternionf q = new Quaternionf().rotationXYZ(rad(p.rx), rad(p.ry), rad(p.rz));
        Vector3f c = new Vector3f(p.x, p.y, p.z);
        // Kosinus, weil nur alle 4 Takte abgetastet wird (ein Sinus mit 8 Takten waere dann immer 0).
        float swing = (float) Math.cos(t * Math.PI * 2 / flapTicks);
        switch (p.anim) {
            case WING_L -> turn(c, q, new Quaternionf().rotationZ(rad(wingBase + swing * flapDeg)), p.px, p.py, p.pz);
            case WING_R -> turn(c, q, new Quaternionf().rotationZ(-rad(wingBase + swing * flapDeg)), p.px, p.py, p.pz);
            case TAIL -> turn(c, q, new Quaternionf().rotationY(rad((float) Math.sin(t * 0.16) * (moving ? 22 : 13))), p.px, p.py, p.pz);
            case LEG_A, LEG_B -> {
                float amp = flyer ? 9 : moving ? 34 : 0;
                float s = (float) Math.sin(t * (flyer ? 0.12 : 0.45)) * (p.anim == Anim.LEG_A ? 1 : -1);
                turn(c, q, new Quaternionf().rotationX(rad(s * amp + (flyer ? 14 : 0))), p.px, p.py, p.pz);
            }
            case EAR -> {
                float side = p.x >= 0 ? 1 : -1;
                float tw = (float) (Math.sin(t * 0.11) * 5 + Math.max(0, Math.sin(t * 0.047 + side) - 0.85) * 80);
                turn(c, q, new Quaternionf().rotationZ(rad(side * -tw)), p.px, p.py, p.pz);
            }
            case BOB -> c.y += (float) Math.sin(t * 0.14 + p.x * 0.6 + p.z * 0.4) * 0.6f;
            case SPIN -> {
                turn(c, q, new Quaternionf().rotationY((float) (t * 0.07)), p.px, p.py, p.pz);
                c.y += (float) Math.sin(t * 0.1 + p.x) * 0.5f;
            }
            default -> {}
        }
        if (p.onHead()) {
            Quaternionf h = new Quaternionf().rotationXYZ(rad((float) Math.sin(t * 0.09) * 3.5f), 0, rad((float) Math.sin(t * 0.035) * 6f));
            turn(c, q, h, hx, hy, hz);
        }
        Vector3f s = new Vector3f(p.sx * k, p.sy * k, p.sz * k);
        Vector3f half = new Vector3f(s).mul(0.5f);
        q.transform(half);
        return new Pose(c.mul(k).sub(half), s, q);
    }

    private static void turn(Vector3f c, Quaternionf q, Quaternionf by, float px, float py, float pz) {
        c.sub(px, py, pz);
        by.transform(c);
        c.add(px, py, pz);
        q.premul(by);
    }

    private static float rad(float deg) { return (float) Math.toRadians(deg); }
}
