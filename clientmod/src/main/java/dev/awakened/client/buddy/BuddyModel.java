package dev.awakened.client.buddy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Ein 3D-Modell einer Begleiterin mit Skelett (Format FSM2 aus tools/buddy/export_fsm2.py).
 *
 * Modellraum in Bloecken: Y oben, Fuesse bei y=0, Blick nach +Z, linke Seite der Figur bei +X.
 * Jeder Knochen dreht um seinen Gelenkpunkt in der Ruhehaltung, darum braucht es keine
 * inversen Bindematrizen: Knochenmatrix = Eltern * T(Gelenk + Versatz) * R * T(-Gelenk).
 *
 * Drei Detailstufen (nah, mittel, fern) mit demselben Skelett. Vierecke statt Dreiecke
 * (die Entity-Pipeline zeichnet Vierecke; Dreiecke senden die letzte Ecke doppelt).
 *
 * Speicher: Daten liegen einmal als Arrays vor; das Verformen schreibt in zwei Arbeitspuffer
 * je Stufe, die alle Zeichnungen nacheinander benutzen (alles im Render-Thread).
 */
public final class BuddyModel {
    public static final int MAGIC = 0x324D5346; // "FSM2"

    /** Grundknochen in fester Reihenfolge (wie export_fsm2.py), danach Federketten. */
    public static final int HIPS = 0, SPINE = 1, CHEST = 2, NECK = 3, HEAD = 4,
            CLAV_L = 5, ARM_L = 6, FORE_L = 7, HAND_L = 8,
            CLAV_R = 9, ARM_R = 10, FORE_R = 11, HAND_R = 12,
            LEG_L = 13, SHIN_L = 14, FOOT_L = 15, LEG_R = 16, SHIN_R = 17, FOOT_R = 18, CORE = 19;
    /** Knochenarten: Grund, Haar, Rock, Schweif, Stoff. */
    public static final int T_CORE = 0, T_HAIR = 1, T_SKIRT = 2, T_TAIL = 3, T_CLOTH = 4;

    public final float height;
    public final int bones;
    public final int[] parent, type;
    /** Gelenk (Kopf) und Ende je Knochen, x y z. */
    public final float[] joint, tail;
    /** Tiefe in der Federkette (0 = erstes Glied). */
    public final int[] depth;
    /** Glieder in der Federkette des Knochens (0 bei Grundknochen). */
    public final int[] chainN;
    /** Abspreizwinkel der Oberarme in der A-Haltung (Bogenmass, links/rechts). */
    public final float spreadL, spreadR;
    final Lod[] lods;

    static final class Lod {
        final float[] pos, nrm, uv;
        final byte[] bi, bw;
        final int[] quad;
        /** Vierecke fuer die Umrisslinie: ohne Gesichtsflaeche (dort stach die Huelle durch Augen und Nase). */
        int[] oquad;
        final float[] outPos, outNrm;
        /** Fuer wen outPos/outNrm zuletzt berechnet wurden (Matrizen der Begleiterin + Bildnummer). */
        float[] lastMats;
        int lastSerial = -1;

        Lod(int nv, int nq) {
            pos = new float[nv * 3]; nrm = new float[nv * 3]; uv = new float[nv * 2];
            bi = new byte[nv * 4]; bw = new byte[nv * 4]; quad = new int[nq * 4];
            outPos = new float[nv * 3]; outNrm = new float[nv * 3];
        }
    }

    private BuddyModel(float height, int nb, int nl) {
        this.height = height;
        this.bones = nb;
        parent = new int[nb]; type = new int[nb]; depth = new int[nb]; chainN = new int[nb];
        joint = new float[nb * 3]; tail = new float[nb * 3];
        lods = new Lod[nl];
        spreadL = spreadR = 0;
    }

    private BuddyModel(BuddyModel m, float sl, float sr) {
        height = m.height; bones = m.bones; parent = m.parent; type = m.type; depth = m.depth; chainN = m.chainN;
        joint = m.joint; tail = m.tail; lods = m.lods;
        spreadL = sl; spreadR = sr;
    }

    public int lodCount() { return lods.length; }
    public int quads(int lod) { return lods[lod].quad.length / 4; }

    public static BuddyModel read(InputStream in) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != MAGIC) throw new IOException("kein FSM2");
        int ver = b.getInt();
        if (ver != 2) throw new IOException("FSM-Version " + ver);
        float height = b.getFloat();
        int nb = b.getInt(), nl = b.getInt();
        if (nb < CORE || nb > BuddyAnim.MAX || nl < 1 || nl > 4) throw new IOException("Knochen/Stufen " + nb + "/" + nl);
        BuddyModel m = new BuddyModel(height, nb, nl);
        for (int i = 0; i < nb; i++) {
            m.parent[i] = b.getInt();
            m.type[i] = b.getInt();
            for (int k = 0; k < 3; k++) m.joint[i * 3 + k] = b.getFloat();
            for (int k = 0; k < 3; k++) m.tail[i * 3 + k] = b.getFloat();
            if (m.parent[i] >= i) throw new IOException("Elternfolge");
            m.depth[i] = m.parent[i] >= 0 && m.type[i] != T_CORE && m.type[m.parent[i]] == m.type[i] ? m.depth[m.parent[i]] + 1 : 0;
        }
        // Kettenlaenge: jedes Glied zaehlt bei der Wurzel seiner Kette, dann zurueck verteilen.
        int[] root = new int[nb];
        for (int i = 0; i < nb; i++) {
            root[i] = m.depth[i] > 0 ? root[m.parent[i]] : i;
            if (m.type[i] != T_CORE) m.chainN[root[i]]++;
        }
        for (int i = 0; i < nb; i++) if (m.type[i] != T_CORE) m.chainN[i] = m.chainN[root[i]];
        for (int l = 0; l < nl; l++) {
            int nv = b.getInt(), nq = b.getInt();
            if (nv <= 0 || nv > 120_000 || nq <= 0 || nq > 120_000) throw new IOException("Groesse " + nv + "/" + nq);
            Lod d = new Lod(nv, nq);
            for (int i = 0; i < d.pos.length; i++) d.pos[i] = b.getFloat();
            for (int i = 0; i < d.nrm.length; i++) d.nrm[i] = b.getFloat();
            for (int i = 0; i < d.uv.length; i++) d.uv[i] = b.getFloat();
            b.get(d.bi);
            b.get(d.bw);
            for (int i = 0; i < d.quad.length; i++) {
                int v = b.getInt();
                if (v < 0 || v >= nv) throw new IOException("Index");
                d.quad[i] = v;
            }
            for (byte x : d.bi) if ((x & 0xFF) >= nb) throw new IOException("Knochenindex");
            // Am Kopf (Gesicht, Pony, eng liegende Haarschichten) keine Umrisslinie: die Hülle stach
            // dort als schwarze Zacken durch. Die Linie bleibt an Körper, Kleid und langem Haar.
            float hy = m.joint[HEAD * 3 + 1] - 0.01f * height, hz = Float.NEGATIVE_INFINITY;
            int keep = 0;
            int[] oq = new int[d.quad.length];
            for (int t = 0; t < d.quad.length; t += 4) {
                boolean face = false;
                for (int k = 0; k < 4 && !face; k++) {
                    int vi = d.quad[t + k];
                    face = d.uv[vi * 2] < 0.25f && d.uv[vi * 2 + 1] > 0.8001f
                        || d.pos[vi * 3 + 1] > hy && d.pos[vi * 3 + 2] > hz;
                }
                if (!face) { System.arraycopy(d.quad, t, oq, keep, 4); keep += 4; }
            }
            d.oquad = java.util.Arrays.copyOf(oq, keep);
            m.lods[l] = d;
        }
        // Abspreizung der Oberarme (A-Haltung) aus Schulter -> Ellbogen.
        float sl = spread(m, ARM_L, 1), sr = spread(m, ARM_R, -1);
        return new BuddyModel(m, sl, sr);
    }

    private static float spread(BuddyModel m, int bone, int side) {
        float dx = (m.tail[bone * 3] - m.joint[bone * 3]) * side;
        float dy = m.tail[bone * 3 + 1] - m.joint[bone * 3 + 1];
        return (float) Math.atan2(Math.max(dx, 0), -dy);
    }

    /**
     * Verformt nur, wenn die Stufe nicht schon fuer genau diese Matrizen und dieses Bild verformt ist
     * (Koerper und Umriss teilen sich dieselbe Verformung, das spart die Haelfte der Rechenzeit).
     */
    public void skinOnce(int lod, float[] mats, int serial) {
        Lod d = lods[lod];
        if (d.lastMats == mats && d.lastSerial == serial) return;
        skin(lod, mats);
        d.lastMats = mats;
        d.lastSerial = serial;
    }

    /** Verformt eine Stufe mit den Knochenmatrizen (je 12 Werte, 3x4 zeilenweise). */
    public void skin(int lod, float[] mats) {
        Lod d = lods[lod];
        float[] pos = d.pos, nrm = d.nrm, op = d.outPos, on = d.outNrm;
        byte[] bi = d.bi, bw = d.bw;
        int nv = pos.length / 3;
        for (int i = 0; i < nv; i++) {
            int i3 = i * 3, i4 = i * 4;
            float x = pos[i3], y = pos[i3 + 1], z = pos[i3 + 2];
            float nx = nrm[i3], ny = nrm[i3 + 1], nz = nrm[i3 + 2];
            float ox = 0, oy = 0, oz = 0, mx = 0, my = 0, mz = 0;
            for (int k = 0; k < 4; k++) {
                int w = bw[i4 + k] & 0xFF;
                if (w == 0) continue;
                float f = w * (1f / 255f);
                int o = (bi[i4 + k] & 0xFF) * 12;
                ox += f * (mats[o] * x + mats[o + 1] * y + mats[o + 2] * z + mats[o + 3]);
                oy += f * (mats[o + 4] * x + mats[o + 5] * y + mats[o + 6] * z + mats[o + 7]);
                oz += f * (mats[o + 8] * x + mats[o + 9] * y + mats[o + 10] * z + mats[o + 11]);
                mx += f * (mats[o] * nx + mats[o + 1] * ny + mats[o + 2] * nz);
                my += f * (mats[o + 4] * nx + mats[o + 5] * ny + mats[o + 6] * nz);
                mz += f * (mats[o + 8] * nx + mats[o + 9] * ny + mats[o + 10] * nz);
            }
            float l = (float) Math.sqrt(mx * mx + my * my + mz * mz);
            if (l > 1e-6f) { mx /= l; my /= l; mz /= l; } else { my = 1; }
            op[i3] = ox; op[i3 + 1] = oy; op[i3 + 2] = oz;
            on[i3] = mx; on[i3 + 1] = my; on[i3 + 2] = mz;
        }
    }

    /**
     * Gibt die zuletzt verformte Stufe aus. face = Gesichtsausdruck (0 normal, 1 Augen zu,
     * 2 Mund offen, 3 Laecheln): die Gesichtsflaeche liegt unten links in der Textur (u < 0.25,
     * v > 0.8), die Ausdruecke je ein Viertel weiter rechts.
     */
    public void emit(int lod, PoseStack.Pose p, VertexConsumer v, int light, int overlay, int face) {
        Lod d = lods[lod];
        Matrix4f pm = p.pose();
        Matrix3f nm = p.normal();
        int[] q = d.quad;
        float shift = face * 0.25f;
        for (int t = 0; t < q.length; t++) put(d, pm, nm, v, q[t], light, overlay, -1, 0, false, shift);
    }

    /**
     * Umrisslinie wie in Anime-Spielen: dieselbe Huelle, entlang der Normalen etwas aufgeblasen,
     * mit umgekehrter Reihenfolge der Ecken. Mit Rueckseiten-Abschneiden bleibt nur der Rand
     * hinter der Figur sichtbar. Farbe dunkel getoent (multipliziert die Textur).
     */
    public void emitOutline(int lod, PoseStack.Pose p, VertexConsumer v, int light, int overlay, float width, int color) {
        Lod d = lods[lod];
        Matrix4f pm = p.pose();
        Matrix3f nm = p.normal();
        int[] q = d.oquad;
        for (int t = 0; t < q.length; t += 4) {
            put(d, pm, nm, v, q[t + 3], light, overlay, color, width, true, 0);
            put(d, pm, nm, v, q[t + 2], light, overlay, color, width, true, 0);
            put(d, pm, nm, v, q[t + 1], light, overlay, color, width, true, 0);
            put(d, pm, nm, v, q[t], light, overlay, color, width, true, 0);
        }
    }

    private static void put(Lod d, Matrix4f pm, Matrix3f nm, VertexConsumer v, int i, int light, int overlay,
                            int color, float push, boolean flip, float faceShift) {
        float[] op = d.outPos, on = d.outNrm;
        float nx = on[i * 3], ny = on[i * 3 + 1], nz = on[i * 3 + 2];
        float x = op[i * 3] + nx * push, y = op[i * 3 + 1] + ny * push, z = op[i * 3 + 2] + nz * push;
        float px = pm.m00() * x + pm.m10() * y + pm.m20() * z + pm.m30();
        float py = pm.m01() * x + pm.m11() * y + pm.m21() * z + pm.m31();
        float pz = pm.m02() * x + pm.m12() * y + pm.m22() * z + pm.m32();
        if (flip) { nx = -nx; ny = -ny; nz = -nz; }
        float qx = nm.m00() * nx + nm.m10() * ny + nm.m20() * nz;
        float qy = nm.m01() * nx + nm.m11() * ny + nm.m21() * nz;
        float qz = nm.m02() * nx + nm.m12() * ny + nm.m22() * nz;
        float u = d.uv[i * 2], tv = d.uv[i * 2 + 1];
        if (faceShift != 0 && u < 0.25f && tv > 0.8001f) u += faceShift;
        v.addVertex(px, py, pz, color, u, tv, overlay, light, qx, qy, qz);
    }
}
