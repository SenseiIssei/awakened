package dev.awakened.client.buddy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Begleiterinnen als 3D-Modelle. Der Server schickt sie als Mannequin mit einem Skin aus
 * awakened:entity/begleiter/<id>. Liegen im Ressourcenpaket ein Modell
 * (awakened:buddy/<id>.fsm, Format FSM2) und eine Textur (awakened:textures/buddy/<id>.png),
 * zeichnet Awakened Client statt des Spielerkoerpers das Modell. Fehlt etwas, bleibt der Skin.
 *
 * Je sichtbarer Begleiterin ein kleiner Zustand (Tempo, laufende Bewegungen, Federn), nach
 * 10 s ohne Bild verworfen. Detailstufe nach Abstand, Umrisslinie nur in der Naehe.
 */
public final class Buddies {
    private Buddies() {}

    private static final Logger LOG = LoggerFactory.getLogger("awakened_client");
    public static final String[] IDS = {"kohaku", "akane", "luna", "hana"};
    /** Geladene Modelle; leer = gibt es nicht (nicht erneut suchen). */
    private static final Map<String, Optional<BuddyModel>> MODELS = new HashMap<>();
    private static final Map<String, Identifier> TEX = new HashMap<>();
    private static Object loadedFor;

    private static final Int2ObjectOpenHashMap<BuddyState> STATES = new Int2ObjectOpenHashMap<>();
    private static final int MAX_STATES = 32;
    private static long frame, lastSweep;

    /** Umriss: Farbe (dunkles Violett, multipliziert die Textur) und Abstandsgrenzen. */
    private static final int OUTLINE = 0xFF1C1424;
    // Volle Stufe (60k) nur ganz nah: das Verformen kostet je Bild etwa proportional zu den Ecken.
    private static final double LOD0 = 3.5 * 3.5, LOD1 = 11 * 11;

    /** Begleiterin zum Skin, sonst -1. */
    public static int style(Identifier skin) {
        if (skin == null || !skin.getNamespace().equals("awakened")) return -1;
        String p = skin.getPath();
        if (!p.startsWith("entity/begleiter/")) return -1;
        String id = p.substring("entity/begleiter/".length());
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return -1;
    }

    /** Modell oder null. Laedt beim ersten Bedarf und nach jedem Neuladen der Ressourcen. */
    public static BuddyModel model(int style) {
        var rm = Minecraft.getInstance().getResourceManager();
        if (rm != loadedFor) {
            MODELS.clear();
            STATES.clear();
            loadedFor = rm;
        }
        String id = IDS[style];
        Optional<BuddyModel> m = MODELS.get(id);
        if (m == null) {
            m = Optional.empty();
            var res = rm.getResource(Identifier.fromNamespaceAndPath("awakened", "buddy/" + id + ".fsm"));
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    BuddyModel b = BuddyModel.read(in);
                    m = Optional.of(b);
                    LOG.info("Begleiterin {}: {} Knochen, Vierecke je Stufe {}/{}/{}", id, b.bones,
                            b.quads(0), b.lodCount() > 1 ? b.quads(1) : 0, b.lodCount() > 2 ? b.quads(2) : 0);
                } catch (Exception e) {
                    LOG.warn("Begleiterin {} nicht lesbar: {}", id, e.toString());
                }
            }
            MODELS.put(id, m);
        }
        return m.orElse(null);
    }

    public static Identifier texture(int style) {
        return TEX.computeIfAbsent(IDS[style], id -> Identifier.fromNamespaceAndPath("awakened", "textures/buddy/" + id + ".png"));
    }

    private static BuddyState state(int id, int style, BuddyModel m) {
        BuddyState st = STATES.get(id);
        if (st == null || st.style != style) {
            if (STATES.size() >= MAX_STATES) sweep(true);
            st = new BuddyState(style);
            STATES.put(id, st);
        }
        st.bind(m);
        st.lastFrame = frame;
        return st;
    }

    /** Verwirft Zustaende, die lange kein Bild hatten (oder bei Platzmangel die aeltesten Haelfte). */
    private static void sweep(boolean full) {
        long limit = full ? frame - 20 : frame - 600;
        STATES.values().removeIf(s -> s.lastFrame < limit);
        if (full && STATES.size() >= MAX_STATES) STATES.clear();
    }

    /** Zeichnet die Begleiterin. false = kein Modell, normal weiterzeichnen. */
    public static boolean submit(AvatarRenderState s, int style, int entityId, PoseStack pose, SubmitNodeCollector out) {
        BuddyModel m = model(style);
        if (m == null) return false;
        frame++;
        if (frame - lastSweep > 600) { lastSweep = frame; sweep(false); }
        BuddyState st = state(entityId, style, m);
        float dt = update(st, s);

        float headYaw = wrap(s.bodyRot - st.bodyYaw);
        float[] mats = BuddyAnim.pose(m, st, s.ageInTicks, dt, s.walkAnimationPos, s.walkAnimationSpeed,
                headYaw, s.xRot, s.isCrouching);
        // Die Zeichnung laeuft spaeter (gesammelt): Matrizen je Begleiterin festhalten.
        int n = m.bones * 12;
        if (st.mats == null || st.mats.length != n) st.mats = new float[n];
        System.arraycopy(mats, 0, st.mats, 0, n);
        float[] own = st.mats;

        double d2 = s.distanceToCameraSq;
        int lod = d2 < LOD0 ? 0 : d2 < LOD1 ? 1 : 2;
        if (lod >= m.lodCount()) lod = m.lodCount() - 1;
        int lodF = lod;
        boolean outline = lod < 2;
        float width = (float) (0.0011 + 0.0005 * Math.sqrt(d2));
        int light = s.lightCoords, overlay = LivingEntityRenderer.getOverlayCoords(s, 0);
        int face = lod < 2 ? st.face : 0;

        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -st.bodyYaw);
        float k = s.scale;
        if (k != 1) pose.scale(k, k, k);
        Identifier tex = texture(style);
        // Koerper beidseitig: die TRELLIS-Netze sind nicht ueberall geschlossen (mit Rueckseiten-
        // Abschneiden entstanden Loecher im Gesicht, getestet 04.12.).
        int serial = (int) frame;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(tex), (p, v) -> {
            m.skinOnce(lodF, own, serial);
            m.emit(lodF, p, v, light, overlay, face);
        });
        // Umriss mit Rueckseiten-Abschneiden: von der aufgeblasenen, umgedrehten Huelle bleibt nur
        // der Rand hinter der Figur. Eigener Durchgang; verformt nur neu, wenn dazwischen eine andere
        // Begleiterin mit demselben Modell gezeichnet wurde.
        if (outline) out.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(tex), (p, v) -> {
            m.skinOnce(lodF, own, serial);
            m.emitOutline(lodF, p, v, light, overlay, width, OUTLINE);
        });
        pose.popPose();
        return true;
    }

    /** Tempo, Zustaende und Ereignisse fortschreiben. Gibt die vergangenen Takte zurueck. */
    private static float update(BuddyState st, AvatarRenderState s) {
        float age = s.ageInTicks;
        float dt = Float.isNaN(st.lastAge) ? 0 : age - st.lastAge;
        if (dt < 0 || dt > 20) dt = 0;
        st.lastAge = age;
        float fdt = Math.min(dt, 3f);

        // Koerper dreht weich zur Blickrichtung des Servers; der Kopf nimmt den Rest.
        float target = s.bodyRot;
        if (Float.isNaN(st.bodyYaw)) st.bodyYaw = target;
        float diff = wrap(target - st.bodyYaw);
        float prevYaw = st.bodyYaw;
        float follow = 1 - (float) Math.exp(-fdt * (st.move > 0.3f ? 0.45f : 0.18f));
        st.bodyYaw += diff * follow;
        if (Math.abs(wrap(target - st.bodyYaw)) > 75) st.bodyYaw = target - Math.signum(diff) * 75;
        st.bodyYaw = wrap(st.bodyYaw);
        float yawRate = fdt > 0 ? wrap(st.bodyYaw - prevYaw) * 0.0174533f / (fdt * 0.05f) : 0;
        st.yawRate += (yawRate - st.yawRate) * Math.min(1, fdt * 0.4f);

        // Tempo aus dem Weg (Bloecke je Sekunde), Spruenge ueber 3 Bloecke zaehlen nicht.
        if (st.hasPrev && fdt > 0) {
            double dx = s.x - st.px, dy = s.y - st.py, dz = s.z - st.pz;
            if (dx * dx + dy * dy + dz * dz > 9) { dx = dy = dz = 0; }
            float sec = fdt * 0.05f;
            float vx = clamp((float) (dx / sec), 12), vy = clamp((float) (dy / sec), 12), vz = clamp((float) (dz / sec), 12);
            float a = Math.min(1, fdt * 0.5f);
            float ox = st.vx, oy = st.vy, oz = st.vz;
            st.vx += (vx - st.vx) * a; st.vy += (vy - st.vy) * a; st.vz += (vz - st.vz) * a;
            double yr = Math.toRadians(st.bodyYaw);
            float sn = (float) Math.sin(yr), cs = (float) Math.cos(yr);
            st.vf = -st.vx * sn + st.vz * cs;
            st.vs = st.vx * cs + st.vz * sn;
            float ax = (st.vx - ox) / sec, ay = (st.vy - oy) / sec, az = (st.vz - oz) / sec;
            float af = -ax * sn + az * cs, as = ax * cs + az * sn;
            float b = Math.min(1, fdt * 0.6f);
            st.accF += (clamp(af, 30) - st.accF) * b;
            st.accS += (clamp(as, 30) - st.accS) * b;
            st.accY += (clamp(ay, 30) - st.accY) * b;
        }
        st.px = s.x; st.py = s.y; st.pz = s.z; st.hasPrev = true;

        float hv = (float) Math.sqrt(st.vx * st.vx + st.vz * st.vz);
        float r = Math.min(1, fdt * 0.25f);
        st.move += (Math.min(1, hv / 3.2f) - st.move) * r;
        st.run += (clamp01((hv - 4.6f) / 1.2f) - st.run) * r;
        st.air += ((Math.abs(st.vy) > 1.2f && !s.isPassenger ? 1 : 0) - st.air) * Math.min(1, fdt * 0.3f);

        // Ereignisse: Schlag (Haupthand = Angriff, Nebenhand = Fertigkeit), Treffer.
        float sw = s.swingAnimation;
        boolean started = sw > 0 && (st.prevSwing == 0 || sw < st.prevSwing - 0.25f);
        st.prevSwing = sw;
        if (started) {
            boolean skill = s.currentSwing != null && s.currentSwing.hand() == InteractionHand.OFF_HAND;
            if (skill) { st.skillT = 0; st.attackT = -1; }
            else if (st.skillT < 0) { st.attackT = 0; st.combo++; }
            st.idleTicks = 0; st.sit = Math.min(st.sit, 0.3f);
        }
        if (s.hasRedOverlay && !st.prevHurt) { st.hurtT = 0; st.idleTicks = 0; }
        st.prevHurt = s.hasRedOverlay;

        st.attackT = tick(st.attackT, fdt, 9);
        st.skillT = tick(st.skillT, fdt, 26);
        st.hurtT = tick(st.hurtT, fdt, 8);
        if (st.greetT >= 0) { st.greetT += fdt; if (st.greetT > 45) st.greetT = -1; }

        // Pause: nach einer Weile ohne Bewegung eine Geste, nach 15 s hinsetzen.
        boolean busy = st.attackT >= 0 || st.skillT >= 0 || st.hurtT >= 0;
        if (hv < 0.3f && !busy && st.air < 0.1f) st.idleTicks += fdt;
        else st.idleTicks = 0;
        st.sit += ((st.idleTicks > 300 ? 1 : 0) - st.sit) * Math.min(1, fdt * 0.06f);
        if (st.emoteT >= 0) {
            st.emoteT += fdt;
            if (st.emoteT > 50 || busy || hv > 0.5f) st.emoteT = -1;
        } else if (st.idleTicks > 60 && st.sit < 0.05f) {
            st.nextEmote -= fdt;
            if (st.nextEmote <= 0) {
                st.emoteT = 0;
                st.nextEmote = 240 + (float) (Math.random() * 200);
            }
        }

        // Gesicht: Blinzeln alle 2,5 bis 6 s; Ereignisse haben Vorrang.
        if (st.blinkT >= 0) { st.blinkT += fdt; if (st.blinkT > 3.5f) st.blinkT = -1; }
        else if ((st.nextBlink -= fdt) <= 0) { st.blinkT = 0; st.nextBlink = 50 + (float) (Math.random() * 70); }
        int face = st.blinkT >= 0 ? 1 : 0;
        if (st.sit > 0.85f) face = 1;                                   // doest im Sitzen
        if (st.greetT >= 0 || (st.emoteT > 6 && st.emoteT < 44)) face = 3;
        if (st.attackT > 1.5f && st.attackT < 7) face = 2;              // Ausruf beim Schlag
        if (st.skillT >= 0) face = st.skillT < 14 ? 2 : 3;              // Fertigkeit: rufen, dann strahlen
        if (st.hurtT >= 0 && st.hurtT < 6) face = 1;                    // zusammenkneifen
        st.face = face;
        return dt;
    }

    private static float tick(float t, float dt, float len) {
        if (t < 0) return t;
        t += dt;
        return t > len ? -1 : t;
    }

    static float wrap(float deg) {
        deg %= 360;
        if (deg >= 180) deg -= 360;
        if (deg < -180) deg += 360;
        return deg;
    }

    private static float clamp(float v, float m) { return v < -m ? -m : Math.min(m, v); }
    private static float clamp01(float v) { return v < 0 ? 0 : Math.min(1, v); }
}
