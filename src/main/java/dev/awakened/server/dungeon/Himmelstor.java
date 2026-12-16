package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.core.Vanilla;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Das Himmelstor: wenn jemand Kagerou herausfordert, schlaegt ein Strahl
 * aus dem Himmel ein, eine Wendeltreppe waechst in den Himmel und oben oeffnet
 * sich das Portal zum Kampf.
 *
 * Nichts davon macht Schaden oder zerstoert die Welt: Blitze sind nur Anzeige,
 * die Explosion ist nur Partikel und Ton, die Treppe besteht aus Barrieren, die
 * nur in Luft gesetzt und danach wieder entfernt werden, und alles Sichtbare
 * sind Anzeige-Entitaeten. Wer in der Naehe ist, faellt langsam und steigt
 * Stufen ohne zu springen.
 */
public final class Himmelstor {
    private static final String TAG = "fs_himmelstor";
    private static final Identifier STEP = Identifier.fromNamespaceAndPath("awakened", "himmelstor_step");
    private static final int ROT = 0xFF2A2A, GOLD = 0xFFC83A;
    private static final double R_IN = 8.5, R_OUT = 12.0, R_MID = 10.25;
    private static final double STEP_DEG = 10;
    private static final int MAX_STEPS = 75, MIN_STEPS = 30;
    private static final int T_RIFT = 36, T_OPEN = 56, T_HEAD = 92, T_BEAM = 136, T_HIT = 148, T_STAIRS = 176, OPEN_TICKS = 20 * 180;
    /** Riss: Laenge, groesste halbe Breite, Abstand hinter der Treppe, Hoehe ueber dem Portal, Neigung zum Herausforderer. */
    private static final float RIFT_LEN = 180, RIFT_W = 46, RIFT_BACK = 30, RIFT_UP = 44, RIFT_TILT = 0.3f;
    private static final int RIFT_SEG = 24;
    /** Massstab des Kopfes. Ein Spielerkopf als Anzeige ist halb so gross (hier 70 Bloecke) und haengt ganz unter seinem Ursprung. */
    private static final float HEAD = 140;

    /** Alle Anzeigen, die zu einem laufenden Himmelstor gehoeren (alles andere mit TAG ist ein Rest). */
    private static final Set<UUID> OWN = new HashSet<>();
    private static final List<Himmelstor> LIVE = new ArrayList<>();

    private final ServerLevel l;
    private final Vec3 c;            // Mitte der Treppe am Boden
    private final int y0, n;         // Boden und Zahl der Stufen
    private final double a0;         // Winkel der ersten Stufe (zum Herausforderer)
    private final List<UUID> challengers;
    private final boolean demo;
    private final String who;
    private int t;
    private boolean closing;
    private final List<BlockPos> barriers = new ArrayList<>();
    private final List<Display> shown = new ArrayList<>();
    private final java.util.Map<Display, Transformation> pose = new java.util.HashMap<>();
    private final Set<UUID> stepped = new HashSet<>();
    private Display.BlockDisplay beam, core, sky;
    private final List<Display.BlockDisplay> burst = new ArrayList<>();
    private final List<Display.BlockDisplay> ring = new ArrayList<>(), inner = new ArrayList<>();
    private final List<Display.BlockDisplay> halo = new ArrayList<>(), circle = new ArrayList<>(), circle2 = new ArrayList<>();
    private float haloSpin;
    private final List<float[]> debrisState = new ArrayList<>();
    private final List<Display.BlockDisplay> debris = new ArrayList<>();
    private float spin;
    // Riss im Himmel und der Kopf dahinter
    private final Quaternionf rq = new Quaternionf();
    private final Vector3f roff = new Vector3f();
    private Vec3 anchor;
    private final float[] segY = new float[RIFT_SEG], segW = new float[RIFT_SEG], segR = new float[RIFT_SEG];
    private final Display.BlockDisplay[][] rift = new Display.BlockDisplay[RIFT_SEG][5];
    private Display.ItemDisplay head;
    private Transformation headIn, headOut;
    private float headY;
    // Unwetter nur fuer Spieler in der Naehe (Pakete, die echte Welt bleibt unberuehrt)
    private final Set<UUID> stormed = new HashSet<>();
    private float storm;

    private Himmelstor(ServerLevel l, Vec3 c, int y0, int n, double a0, List<ServerPlayer> go, boolean demo) {
        this.l = l;
        this.c = c;
        this.y0 = y0;
        this.n = n;
        this.a0 = a0;
        this.challengers = new ArrayList<>();
        for (ServerPlayer q : go) challengers.add(q.getUUID());
        this.demo = demo;
        List<String> names = new ArrayList<>();
        for (ServerPlayer q : go) names.add(q.getGameProfile().name());
        this.who = String.join(", ", names);
        // Riss hinter der Treppe (vom Herausforderer aus gesehen), schraeg nach unten zu ihm geneigt.
        anchor = new Vec3(c.x, top() + 10, c.z);
        roff.set((float) (-Math.cos(a0) * RIFT_BACK), RIFT_UP - 10, (float) (-Math.sin(a0) * RIFT_BACK));
        rq.rotateY((float) (Math.PI / 2 - a0)).rotateX(RIFT_TILT);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float y = 0;
        for (int i = 0; i < RIFT_SEG; i++) {
            float u = Math.abs(segX(i)) / (RIFT_LEN / 2);
            y = Math.max(-11, Math.min(11, y + (float) r.nextDouble(-4, 4)));
            segY[i] = y * (1 - u * 0.5f);
            segW[i] = RIFT_W * (1 - (float) Math.pow(u, 1.6)) + 0.8f + (float) r.nextDouble(-1.2, 1.2);
            segR[i] = (float) r.nextDouble(-0.28, 0.28);
        }
        for (int i = RIFT_SEG / 2 - 2; i < RIFT_SEG / 2 + 2; i++) headY += segY[i] / 4;
        // Aus der Tiefe hinter dem Riss: winzig und weit weg, dann gross, das Gesicht ragt heraus.
        headIn = headT(-HEAD * 0.25f - 70, 0, 0.04f);
        headOut = headT(-HEAD * 0.25f + 3, 0.38f, 1);
    }

    private int top() { return y0 + n; }

    // ---------------------------------------------------------------- Start

    static void init() {
        Tasks.everyTick(s -> {
            if (LIVE.isEmpty()) return;
            for (Himmelstor h : new ArrayList<>(LIVE)) h.tick();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(Himmelstor::cleanupAfterCrash);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (Himmelstor h : new ArrayList<>(LIVE)) h.remove(); });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains(TAG) && !OWN.contains(e.getUUID())) Tasks.later(1, e::discard);
        });
    }

    /**
     * Oeffnet das Himmelstor vor `p`. Liefert false, wenn hier kein Platz
     * unter freiem Himmel ist (dann geht es ohne Schauspiel direkt in den Kampf).
     */
    static boolean open(ServerPlayer p, List<ServerPlayer> go, boolean demo) {
        if (go.isEmpty()) return false;
        MinecraftServer s = p.level().getServer();
        if (s == null) return false;
        ServerLevel l = p.level();
        if (l.dimension() != Level.OVERWORLD) return false;
        double yaw = Math.toRadians(p.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double[] turn = { 0, 1, -1, 2, -2, 3, -3, 4 };
        for (double k : turn) {
            double a = Math.atan2(fz, fx) + k * Math.PI / 4;
            Vec3 c = new Vec3(Math.floor(p.getX() + Math.cos(a) * 17) + 0.5, 0, Math.floor(p.getZ() + Math.sin(a) * 17) + 0.5);
            BlockPos col = BlockPos.containing(c.x, 0, c.z);
            int y0 = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ());
            if (Math.abs(y0 - p.getBlockY()) > 12) continue;
            if (!l.canSeeSky(new BlockPos(col.getX(), y0, col.getZ()))) continue;
            int steps = Math.min(MAX_STEPS, l.getMaxY() - 16 - y0);
            if (steps < MIN_STEPS) continue;
            double toPlayer = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
            Himmelstor h = new Himmelstor(l, new Vec3(c.x, y0, c.z), y0, steps, toPlayer, go, demo);
            LIVE.add(h);
            h.announce();
            return true;
        }
        return false;
    }

    /** Admin: alle offenen Himmelstore schliessen (ohne Strafe). */
    static int closeAll() {
        int k = 0;
        for (Himmelstor h : new ArrayList<>(LIVE)) if (!h.closing) { h.collapse(); k++; }
        return k;
    }

    private void announce() {
        Msg.broadcast(l.getServer(), Msg.t("[Kagerou] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Msg.t("Über " + who + " reißt der Himmel auf.", ChatFormatting.GOLD)));
        for (ServerPlayer q : near(140)) {
            Msg.title(q, Msg.t("Der Himmel öffnet sich", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Kagerou hat die Herausforderung gehört.", ChatFormatting.GOLD), 10, 50, 15);
        }
    }

    // ---------------------------------------------------------------- Ablauf

    private void tick() {
        t++;
        stormTick();
        if (closing) return;
        if (t % 10 == 0) keepSafe();
        if (t == T_RIFT) riftSeam();
        if (t == T_OPEN) riftOpen();
        if (t == T_HEAD) headIn();
        if (t == T_HEAD + 48) headStare();
        if (t > T_RIFT) riftAmbient();
        if (t <= T_HIT) charge();
        if (t == T_BEAM) beamDown();
        if (t == T_HIT) impact();
        if (t > T_HIT && t <= T_HIT + 40) shockwave(t - T_HIT);
        if (t == T_HIT + 15) burstFade();
        if (t == T_HIT + 14) beamShrink();
        int i = t - T_STAIRS;
        if (i >= 0 && i < n) step(i);
        int done = T_STAIRS + n;
        if (t == done + 4) platform();
        if (t >= done + 10 && t < done + 10 + 28) portalSegment(t - done - 10);
        if (t == done + 40) portalOpen();
        if (t > T_HIT) ambient();
        if (t > done + 40) { spinPortal(); tryEnter(); }
        if (t > T_HIT && t % 40 == 0) tumbleDebris();
        if (t > T_HIT && t < done && t % 17 == 0) lightning(randomAround(14, 30));
        if (t == done + 40 + OPEN_TICKS - 20 * 30) for (ServerPlayer q : challengersOnline()) Msg.sys(q, Msg.t("Das Himmelstor schließt sich in 30 Sekunden.", ChatFormatting.RED));
        if (t >= done + 40 + OPEN_TICKS) {
            for (ServerPlayer q : challengersOnline()) Msg.sys(q, Msg.t("Das Himmelstor hat sich geschlossen. Keine Strafe.", ChatFormatting.GRAY));
            collapse();
        }
    }

    // ---------------------------------------------------------------- Riss im Himmel

    private static float segX(int i) { return -RIFT_LEN / 2 + (i + 0.5f) * RIFT_LEN / RIFT_SEG; }

    /** Quader im Rahmen des Risses: Mitte (cx,cy,cz), Groesse (sx,sy,sz), Zusatzdrehung extra. */
    private Transformation rp(Quaternionf extra, float cx, float cy, float cz, float sx, float sy, float sz) {
        Quaternionf q = new Quaternionf(rq).mul(extra);
        Vector3f mid = new Quaternionf(rq).transform(new Vector3f(cx, cy, cz)).add(roff);
        Vector3f half = new Quaternionf(q).transform(new Vector3f(sx / 2, sy / 2, sz / 2));
        return new Transformation(mid.sub(half), q, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    /** Teil k von Segment i bei Oeffnung o (0 = Naht, 1 = ganz offen). */
    private Transformation riftT(int i, int k, float o) {
        float x = segX(i), seg = RIFT_LEN / RIFT_SEG, hw = segW[i] * o, yc = segY[i], ro = segR[i];
        return switch (k) {
            case 0 -> rp(new Quaternionf(), x, yc, -1.0f, seg * 1.12f, Math.max(0.02f, 2 * hw), 0.6f);
            case 1 -> rp(new Quaternionf().rotateZ(ro * 0.5f), x, yc + ro * hw, -0.6f, seg * 1.15f, Math.abs(x) < HEAD * 0.3f ? 0.02f : Math.max(0.02f, 0.5f * hw), 0.3f);
            case 2 -> rp(new Quaternionf().rotateZ(ro), x, yc + hw, 0, seg * 1.3f, 2f, 1.6f);
            case 3 -> rp(new Quaternionf().rotateZ(-ro), x, yc - hw, 0, seg * 1.3f, 2f, 1.6f);
            default -> rp(new Quaternionf().rotateZ(ro * 3).rotateX(ro * 2), x, yc + (i % 2 == 0 ? 1 : -1) * (hw + 3f), 0.4f, 5f, 4f * Math.max(0.05f, o), 3.4f);
        };
    }

    private static final BlockState[] RIFT_KIND = {
            Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState(),
            Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.ORANGE).defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState() };
    private static final int[] RIFT_GLOW = { 0, 0, 0xFFFFFF, GOLD, 0 };

    /** Kopf (Spielerkopf im Skin aus bosses.kagerouSkin): z = Mitte vor/hinter der Rissflaeche, pitch = Blick nach unten. */
    private Transformation headT(float z, float pitch, float size) {
        // Ohne Zusatzdrehung schaut der Kopf nach -z; der Rissrahmen dreht ihn zum Herausforderer.
        Quaternionf q = new Quaternionf(rq).rotateX(pitch).rotateY((float) Math.PI);
        Vector3f mid = new Quaternionf(rq).transform(new Vector3f(0, headY - 2f, z)).add(roff)
                .add(new Quaternionf(q).transform(new Vector3f(0, HEAD * size * 0.25f, 0)));
        return new Transformation(mid, q, new Vector3f(HEAD * size, HEAD * size, HEAD * size), new Quaternionf());
    }

    /** Erst eine gluehende Naht, von der Mitte nach aussen. */
    private void riftSeam() {
        for (int i = 0; i < RIFT_SEG; i++) {
            int ii = i;
            int delay = (int) (Math.abs(segX(i)) / (RIFT_LEN / 2) * 16);
            Tasks.later(1 + delay, () -> {
                if (closing) return;
                for (int k = 0; k < 5; k++) rift[ii][k] = block(anchor, RIFT_KIND[k], riftT(ii, k, 0), RIFT_GLOW[k], 16f);
                Vec3 w = riftWorld(segX(ii), segY[ii], 0);
                particle(ParticleTypes.END_ROD, w.x, w.y, w.z, 12, 1.5, 0.5, 1.5, 0.3);
                if (ii % 4 == 0) lightning(new Vec3(w.x, w.y, w.z));
            });
        }
        sound(SoundEvents.GLASS_BREAK, 10, 0.5f);
        sound(SoundEvents.ELDER_GUARDIAN_CURSE, 10, 0.5f);
        sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.5f);
    }

    /** Der Himmel reisst auf: die Naht oeffnet sich von der Mitte aus. */
    private void riftOpen() {
        for (int i = 0; i < RIFT_SEG; i++) {
            int ii = i;
            int delay = (int) (Math.abs(segX(i)) / (RIFT_LEN / 2) * 18);
            Tasks.later(1 + delay, () -> {
                if (closing) return;
                for (int k = 0; k < 5; k++) anim(rift[ii][k], riftT(ii, k, 1), 24);
                if (ii % 3 == 0) {
                    Vec3 w = riftWorld(segX(ii), segY[ii], 0);
                    particle(ParticleTypes.EXPLOSION_EMITTER, w.x, w.y, w.z, 1, 2, 2, 2, 0);
                    particle(ParticleTypes.LAVA, w.x, w.y, w.z, 20, 3, 3, 3, 0);
                }
            });
        }
        sound(SoundEvents.WARDEN_ROAR, 10, 0.5f);
        sound(SoundEvents.GENERIC_EXPLODE.value(), 10, 0.4f);
        sound(SoundEvents.WITHER_SPAWN, 10, 0.6f);
        for (ServerPlayer q : near(200)) Msg.title(q, Msg.t("Der Himmel zerbricht", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("", ChatFormatting.GRAY), 5, 40, 15);
        // Rote Lichtschaechte fallen aus dem Riss auf das Land.
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int k = 0; k < 11; k++) {
            // Vorhang aus Licht: fast senkrecht unter dem Riss, nicht quer ueber die Treppe.
            int i = 1 + k * (RIFT_SEG - 3) / 10;
            Vec3 p = riftWorld(segX(i), segY[i], -0.5f);
            double side = Math.abs(segX(i)) < 22 ? 1.6 : 1.0;
            BlockPos gp = BlockPos.containing(p.x + r.nextDouble(-6, 6) * side, 0, p.z + r.nextDouble(-6, 6) * side);
            Vec3 g = new Vec3(gp.getX() + 0.5, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gp.getX(), gp.getZ()), gp.getZ() + 0.5);
            float w = 3f + r.nextFloat() * 4f;
            Tasks.later(14 + k * 3, () -> {
                if (closing) return;
                Display.BlockDisplay d = block(g, Blocks.STAINED_GLASS.pick(DyeColor.RED).defaultBlockState(), shaftT(g, p, 0.02f), 0, 16f);
                Tasks.later(2, () -> anim(d, shaftT(g, p, w), 10));
                Tasks.later(70, () -> { if (!closing) anim(d, shaftT(g, p, 0.01f), 30); });
                lightning(g);
                particle(ParticleTypes.FLAME, g.x, g.y + 1, g.z, 40, 1.5, 1, 1.5, 0.1);
            });
        }
    }

    /** Lichtschacht vom Bodenpunkt g bis zum Punkt p im Riss, Breite w. */
    private static Transformation shaftT(Vec3 g, Vec3 p, float w) {
        Vec3 d = p.subtract(g);
        Vec3 f = d.normalize();
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) f.x, (float) f.y, (float) f.z);
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-w / 2, 0, -w / 2));
        return new Transformation(off, q, new Vector3f(w, (float) d.length(), w), new Quaternionf());
    }

    /** Der Kopf schiebt sich aus dem Riss und schaut herab. */
    private void headIn() {
        Display.ItemDisplay d = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        ItemStack s = new ItemStack(Items.PLAYER_HEAD);
        net.minecraft.world.item.component.ResolvableProfile skin = Kagerou.skin(l.getServer());
        if (skin != null) s.set(net.minecraft.core.component.DataComponents.PROFILE, skin);
        d.setItemStack(s);
        d.setPos(anchor.x, anchor.y, anchor.z);
        d.setTransformation(headIn);
        d.setViewRange(16f);
        d.setBrightnessOverride(new Brightness(15, 15));
        d.addTag(TAG);
        OWN.add(d.getUUID());
        l.addFreshEntity(d);
        shown.add(d);
        head = d;
        Tasks.later(2, () -> { if (!closing) animItem(head, headOut, 40); });
        sound(SoundEvents.ENDER_DRAGON_GROWL, 10, 0.4f);
        sound(SoundEvents.AMBIENT_CAVE.value(), 10, 0.5f);
    }

    /** Er hat dich gesehen. */
    private void headStare() {
        Vec3 f = faceWorld();
        particle(Effects.dust(ROT, 4f), f.x, f.y, f.z, 300, 10, 10, 10, 0);
        particle(ParticleTypes.SOUL_FIRE_FLAME, f.x, f.y, f.z, 200, 12, 8, 12, 0.2);
        sound(SoundEvents.ELDER_GUARDIAN_CURSE, 10, 0.4f);
        sound(SoundEvents.WARDEN_SONIC_CHARGE, 10, 0.5f);
        for (ServerPlayer q : near(200)) Msg.title(q, Msg.t("KAGEROU", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("sieht dich.", ChatFormatting.RED), 0, 50, 15);
    }

    private void animItem(Display.ItemDisplay d, Transformation tr, int ticks) {
        if (d == null || d.isRemoved()) return;
        pose.put(d, tr);
        d.setTransformationInterpolationDelay(0);
        d.setTransformationInterpolationDuration(ticks);
        d.setTransformation(tr);
    }

    private float beamLen() { Vec3 f = faceWorld(); return (float) f.subtract(c.x, y0, c.z).length(); }

    /** Strahl vom Boden (0) bis zum Gesicht (len), Breite w; Abschnitt a..b. */
    private Transformation beamT(float w, float a, float b) {
        Vec3 f = faceWorld().subtract(c.x, y0, c.z).normalize();
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) f.x, (float) f.y, (float) f.z);
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-w / 2, a, -w / 2));
        return new Transformation(off, q, new Vector3f(w, Math.max(0.01f, b - a), w), new Quaternionf());
    }

    /** Weltpunkt im Rahmen des Risses. */
    private Vec3 riftWorld(float x, float y, float z) {
        Vector3f v = new Quaternionf(rq).transform(new Vector3f(x, y, z)).add(roff);
        return new Vec3(anchor.x + v.x, anchor.y + v.y, anchor.z + v.z);
    }

    /** Mitte des Gesichts (dort setzt der Strahl an). */
    private Vec3 faceWorld() { return riftWorld(0, headY - 4f, 4f); }

    // ---------------------------------------------------------------- Unwetter (nur Anzeige)

    private void stormTick() {
        float want = closing ? 0 : Math.min(1, t / (float) T_RIFT);
        float next = want > storm ? Math.min(want, storm + 0.04f) : Math.max(want, storm - 0.04f);
        boolean ramp = Math.abs(next - storm) > 0.0001f;
        storm = next;
        if (!ramp && t % 40 != 0) return;
        for (ServerPlayer q : l.players()) {
            boolean in = horiz(q.position()) < 320 * 320;
            if (in && !stormed.contains(q.getUUID())) {
                stormed.add(q.getUUID());
                q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.START_RAINING, 0));
            }
            if (in) {
                q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, storm));
                q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, storm * 0.6f));
            } else if (stormed.remove(q.getUUID())) clearSky(q);
        }
    }

    /** Riss: Glut an den Raendern, ab und zu ein Blitz aus dem Spalt. */
    private void riftAmbient() {
        if (t % 5 != 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int k = 0; k < 4; k++) {
            int i = r.nextInt(RIFT_SEG);
            float o = t > T_OPEN + 40 ? 1 : 0.3f;
            Vec3 w = riftWorld(segX(i), segY[i] + (k % 2 == 0 ? 1 : -1) * segW[i] * o, 1);
            particle(k % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.LAVA, w.x, w.y, w.z, 6, 1.2, 0.6, 1.2, 0.05);
            if (k == 0) particle(ParticleTypes.LARGE_SMOKE, w.x, w.y, w.z, 8, 2, 1, 2, 0.02);
        }
        if (t % 30 == 0) {
            int i = r.nextInt(RIFT_SEG);
            lightning(riftWorld(segX(i), segY[i], 0));
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 6, 0.5f + r.nextFloat() * 0.3f);
        }
    }

    /** Echtes Wetter wieder anzeigen. */
    private void clearSky(ServerPlayer q) {
        if (q.level() == l && l.isRaining()) {
            q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, l.getRainLevel(1f)));
            q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, l.getThunderLevel(1f)));
        } else {
            q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.STOP_RAINING, 0));
            q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 0));
            q.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(net.minecraft.network.protocol.game.ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0));
        }
    }

    /** Zielkreis am Boden zieht sich zusammen, Lichtfunken sinken vom Himmel. */
    private void charge() {
        double r = 14 * (1 - t / (double) T_HIT) + 1;
        ring(new Vec3(c.x, y0 + 0.2, c.z), r, Effects.dust(ROT, 2.2f), (int) (r * 6) + 8);
        ring(new Vec3(c.x, y0 + 0.2, c.z), r * 0.6, Effects.dust(GOLD, 1.6f), (int) (r * 4) + 6);
        for (int k = 0; k < 6; k++) {
            double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2), rr = ThreadLocalRandom.current().nextDouble(2, 18);
            particle(ParticleTypes.END_ROD, c.x + Math.cos(a) * rr, y0 + 20 + ThreadLocalRandom.current().nextDouble(40), c.z + Math.sin(a) * rr, 1, 0, 0, 0, 0.6);
        }
        if (t == 1) { sound(SoundEvents.BEACON_ACTIVATE, 8, 0.5f); sound(SoundEvents.WARDEN_SONIC_CHARGE, 8, 0.5f); }
        if (t == 20) sound(SoundEvents.BEACON_POWER_SELECT, 8, 0.6f);
    }

    /** Der Strahl faehrt aus dem All herab. */
    private void beamDown() {
        // Aus dem Gesicht im Riss schraeg herab auf die Mitte. Anker am Boden: Clients zeichnen
        // Anzeigen nur, wenn ihr Ankerpunkt in einem sichtbaren Abschnitt liegt.
        float len = beamLen();
        Vec3 at = new Vec3(c.x, y0, c.z);
        beam = block(at, Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState(), beamT(2.4f, len - 0.01f, len), ROT, 16f);
        Tasks.later(2, () -> anim(beam, beamT(2.4f, 0, len), T_HIT - T_BEAM - 2));
        Vec3 f = faceWorld();
        particle(ParticleTypes.END_ROD, f.x, f.y, f.z, 150, 4, 4, 4, 0.5);
        sound(SoundEvents.WARDEN_SONIC_BOOM, 6, 0.5f);
        sound(SoundEvents.TRIDENT_THUNDER.value(), 8, 0.6f);
    }

    /** Einschlag: Lichtsaeule, Sternblitz, Explosion ohne jede Wirkung. */
    private void impact() {
        float len = beamLen();
        anim(beam, beamT(11f, 0, len), 4);
        // Druckwelle: zwei leuchtende Ringe rasen ueber das Land (nur Anzeige).
        for (int w = 0; w < 2; w++) {
            float h = w == 0 ? 0.5f : 1.6f, y = w == 0 ? 0.3f : 1.2f;
            for (int k = 0; k < 40; k++) {
                int kk = k;
                Display.BlockDisplay d = block(new Vec3(c.x, y0 + y, c.z), (w == 0 ? Blocks.CONCRETE.pick(DyeColor.WHITE) : Blocks.STAINED_GLASS.pick(DyeColor.RED)).defaultBlockState(), flat(0, k, 40, 2f, 0.4f, h, 1.2f), w == 0 ? 0xFFFFFF : ROT, 12f);
                burst.add(d);
                float r = w == 0 ? 46f : 34f;
                Tasks.later(2, () -> anim(d, flat(0, kk, 40, r, (float) (Math.PI * 2 * r / 40 * 1.08), h, w0(r)), 12));
            }
        }
        for (int k = 0; k < 5; k++) particle(ParticleTypes.EXPLOSION_EMITTER, c.x, y0 + 1 + k * 3, c.z, 2, 3, 2, 3, 0);
        particle(ParticleTypes.FLAME, c.x, y0 + 2, c.z, 400, 2, 6, 2, 0.6);
        particle(ParticleTypes.LAVA, c.x, y0 + 1, c.z, 120, 3, 1, 3, 0);
        particle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, c.x, y0 + 2, c.z, 160, 6, 10, 6, 0.05);
        sound(SoundEvents.GENERIC_EXPLODE.value(), 10, 0.5f);
        sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.6f);
        sound(SoundEvents.WARDEN_SONIC_BOOM, 10, 0.7f);
        sound(SoundEvents.ENDER_DRAGON_GROWL, 10, 0.6f);
        for (int k = 0; k < 8; k++) lightning(randomAround(4, 20));
        for (ServerPlayer q : near(60)) {
            q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
            Msg.title(q, Msg.t("", ChatFormatting.WHITE), Msg.t("Kagerou ruft dich.", ChatFormatting.DARK_RED, ChatFormatting.BOLD), 0, 40, 20);
        }
        spawnDebris();
        for (int k = 0; k < 32; k++) {
            int kk = k;
            Display.BlockDisplay d = block(new Vec3(c.x, y0 + 0.05, c.z), Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState(), flat(0, k, 32, 2f, 0.01f, 0.01f, 0.01f), ROT, 10f);
            circle.add(d);
            Tasks.later(2 + k / 2, () -> anim(d, flat(0, kk, 32, 21f, 4.4f, 0.12f, 0.7f), 8));
        }
        for (int k = 0; k < 20; k++) {
            int kk = k;
            Display.BlockDisplay d = block(new Vec3(c.x, y0 + 0.07, c.z), Blocks.GOLD_BLOCK.defaultBlockState(), flat(0, k, 20, 2f, 0.01f, 0.01f, 0.01f), GOLD, 10f);
            circle2.add(d);
            Tasks.later(6 + k / 2, () -> anim(d, flat(0, kk, 20, 15.5f, 5.2f, 0.14f, 0.45f), 8));
        }
    }

    /** Strahlenkranz hoch ueber dem Portal (erscheint mit dem Portal). */
    private void spawnHalo() {
        Vec3 at = new Vec3(c.x, top() + 18, c.z);
        for (int k = 0; k < 36; k++) {
            int kk = k;
            Display.BlockDisplay d = block(at, (k % 3 == 0 ? Blocks.GOLD_BLOCK : Blocks.CONCRETE.pick(DyeColor.RED)).defaultBlockState(), flat(0, k, 36, 1f, 0.01f, 0.01f, 0.01f), k % 3 == 0 ? GOLD : ROT, 12f);
            halo.add(d);
            Tasks.later(2, () -> anim(d, flat(0, kk, 36, 19f, 3.6f, 0.5f, 0.5f), 16));
        }
    }

    /** Bannkreis und Strahlenkranz drehen sich langsam gegeneinander. */
    private void spinHalo() {
        haloSpin += 0.12f;
        for (int k = 0; k < halo.size(); k++) anim(halo.get(k), flat(haloSpin, k, 36, 19f, 3.6f, 0.5f, 0.5f), 10);
        for (int k = 0; k < circle.size(); k++) anim(circle.get(k), flat(-haloSpin * 0.5f, k, 32, 21f, 4.4f, 0.12f, 0.7f), 10);
        for (int k = 0; k < circle2.size(); k++) anim(circle2.get(k), flat(haloSpin * 0.8f, k, 20, 15.5f, 5.2f, 0.14f, 0.45f), 10);
    }

    private static float w0(float r) { return r > 40 ? 2.2f : 3f; }

    /** Waagerechtes Ringsegment k von m: Radius r, Laenge len, Hoehe h, Breite wd. */
    private static Transformation flat(float phase, int k, int m, float r, float len, float h, float wd) {
        double b = phase + k * Math.PI * 2 / m;
        Quaternionf q = new Quaternionf().rotateY((float) -b);
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-wd / 2, 0, -len / 2));
        return new Transformation(new Vector3f((float) (Math.cos(b) * r) + off.x, off.y, (float) (Math.sin(b) * r) + off.z), q, new Vector3f(wd, h, len), new Quaternionf());
    }

    /** Ringe aus Glut und Staub laufen ueber das Land, ohne etwas anzuruehren. */
    private void shockwave(int k) {
        double r = 2 + k * 1.6;
        ring(new Vec3(c.x, y0 + 0.4, c.z), r, Effects.dust(k % 2 == 0 ? ROT : GOLD, 3f), (int) (r * 5));
        if (k % 3 == 0) ring(new Vec3(c.x, y0 + 1.2, c.z), r * 0.9, ParticleTypes.CLOUD, (int) (r * 3));
        if (k < 20) particle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, c.x, y0 + 4 + k * 2, c.z, 12, 3 + k * 0.2, 2, 3 + k * 0.2, 0.02);
    }

    private void burstFade() {
        for (int k = 0; k < burst.size(); k++) {
            Display.BlockDisplay d = burst.get(k);
            Transformation was = pose.get(d);
            if (was != null) anim(d, new Transformation(was.translation(), was.leftRotation(), new Vector3f(was.scale().x(), 0.01f, was.scale().z()), new Quaternionf()), 14);
            Tasks.later(16, () -> drop(d));
        }
        burst.clear();
    }

    /** Der Strahl wird zur leuchtenden Achse der Treppe; ueber dem Portal geht er weiter. */
    private void beamShrink() {
        float len = beamLen();
        anim(beam, beamT(0.01f, 0, len), 30);
        Display.BlockDisplay old = beam;
        Tasks.later(32, () -> drop(old));
        float h = top() - 1 - y0;
        core = block(new Vec3(c.x, y0, c.z), Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState(), box(-0.5f, 0, -0.5f, 1f, h, 1f), ROT, 10f);
        sky = block(new Vec3(c.x, top() + 17, c.z), Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState(), box(-0.4f, 0, -0.4f, 0.8f, 160f, 0.8f), GOLD, 12f);
    }

    /** Stufe i erscheint: Barrieren (nur in Luft), darauf Stein, Goldkante und roter Teppich. */
    private void step(int i) {
        double a = a0 + Math.toRadians(STEP_DEG) * i;
        double half = Math.toRadians(STEP_DEG) / 2 + 0.02;
        int y = y0 + i;
        int rr = (int) Math.ceil(R_OUT) + 1;
        for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) {
            double bx = Math.floor(c.x) + dx + 0.5 - c.x, bz = Math.floor(c.z) + dz + 0.5 - c.z;
            double r = Math.sqrt(bx * bx + bz * bz);
            if (r < R_IN - 0.3 || r > R_OUT + 0.3) continue;
            double da = Math.atan2(bz, bx) - a;
            da = Math.atan2(Math.sin(da), Math.cos(da));
            if (Math.abs(da) > half) continue;
            place(BlockPos.containing(c.x + bx, y, c.z + bz));
        }
        Vec3 at = new Vec3(c.x, y, c.z);
        Quaternionf q = new Quaternionf().rotateY((float) -a);
        float w = 2.25f, d = (float) (R_OUT - R_IN);
        Display.BlockDisplay base = block(at, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), slab(q, (float) R_IN, -1.2f, d, 2.2f, w, 0.01f), 0, 8f);
        Display.BlockDisplay rim = block(at, Blocks.GOLD_BLOCK.defaultBlockState(), slab(q, (float) R_OUT - 0.1f, -1.25f, 0.35f, 2.4f, w + 0.05f, 0.01f), GOLD, 8f);
        Display.BlockDisplay rug = block(at, Blocks.WOOL.pick(DyeColor.RED).defaultBlockState(), slab(q, (float) R_MID - 0.7f, 1f, 1.4f, 0.06f, w - 0.2f, 0.01f), 0, 8f);
        Tasks.later(2, () -> {
            anim(base, slab(q, (float) R_IN, -1.2f, d, 2.2f, w, 1f), 6);
            anim(rim, slab(q, (float) R_OUT - 0.1f, -1.25f, 0.35f, 2.4f, w + 0.05f, 1f), 6);
            anim(rug, slab(q, (float) R_MID - 0.7f, 1f, 1.4f, 0.06f, w - 0.2f, 1f), 8);
        });
        if (i % 3 == 0) {
            Display.BlockDisplay lamp = block(at, Blocks.SHROOMLIGHT.defaultBlockState(), slab(q, (float) R_OUT + 0.25f, 1f, 0.5f, 0.5f, 0.5f, 0.01f), ROT, 8f);
            Tasks.later(4, () -> anim(lamp, slab(q, (float) R_OUT + 0.25f, 1f, 0.5f, 0.5f, 0.5f, 1f), 6));
        }
        Vec3 mid = new Vec3(c.x + Math.cos(a) * R_MID, y + 1.2, c.z + Math.sin(a) * R_MID);
        particle(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 6, 0.8, 0.3, 0.8, 0.05);
        particle(Effects.dust(GOLD, 1.5f), mid.x, mid.y, mid.z, 8, 1, 0.2, 1, 0);
        float pitch = 0.5f + 1.5f * i / Math.max(1, n - 1);
        l.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.MASTER, 3f, pitch);
        if (i % 6 == 0) l.playSound(null, mid.x, mid.y, mid.z, SoundEvents.BELL_BLOCK, SoundSource.MASTER, 4f, 0.5f + i / (float) n);
    }

    /** Plattform oben: Barrierenscheibe, achteckiger Boden, vier Drachenkoepfe. */
    private void platform() {
        int y = top() - 1;
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double bx = Math.floor(c.x) + dx + 0.5 - c.x, bz = Math.floor(c.z) + dz + 0.5 - c.z;
            if (bx * bx + bz * bz > (R_IN - 0.2) * (R_IN - 0.2)) continue;
            place(BlockPos.containing(c.x + bx, y, c.z + bz));
        }
        Vec3 at = new Vec3(c.x, y, c.z);
        for (int k = 0; k < 2; k++) {
            Quaternionf q = new Quaternionf().rotateY((float) (k * Math.PI / 4));
            float wide = 16.8f - k * 0.3f, up = 1f + k * 0.02f;
            Display.BlockDisplay floor = block(at, (k == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.GILDED_BLACKSTONE).defaultBlockState(), centered(q, 0.01f, 0.01f, 0.01f, up), 0, 8f);
            Tasks.later(2, () -> anim(floor, centered(q, wide, 1.2f, wide, up), 10));
        }
        Display.BlockDisplay gold = block(at, Blocks.GOLD_BLOCK.defaultBlockState(), centered(new Quaternionf(), 0.01f, 0.01f, 0.01f, 1.05f), GOLD, 8f);
        Tasks.later(2, () -> anim(gold, centered(new Quaternionf().rotateY((float) Math.PI / 8), 6f, 1.2f, 6f, 1.05f), 10));
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            Vec3 h = new Vec3(c.x + Math.cos(a) * 7.0, top() + 0.2, c.z + Math.sin(a) * 7.0);
            item(h, new ItemStack(Items.DRAGON_HEAD), new Quaternionf().rotateY((float) (-a + Math.PI / 2)), 3.4f, ROT);
            particle(ParticleTypes.SOUL_FIRE_FLAME, h.x, h.y + 1, h.z, 30, 0.5, 0.5, 0.5, 0.05);
        }
        particle(ParticleTypes.EXPLOSION_EMITTER, c.x, top() + 1, c.z, 1, 0, 0, 0, 0);
        sound(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 8, 0.6f);
        Store.saveAll();
    }

    /** Ein Ringsegment des Portals erscheint (20 aussen, 12 innen). */
    private void portalSegment(int k) {
        Vec3 p = portalCenter();
        ring.add(block(p, (k % 2 == 0 ? Blocks.GOLD_BLOCK : Blocks.RED_NETHER_BRICKS).defaultBlockState(), seg(0, k, 28, 6.2f, 1.5f, 0.8f), k % 2 == 0 ? GOLD : ROT, 10f));
        if (k < 16) inner.add(block(p, Blocks.CRYING_OBSIDIAN.defaultBlockState(), seg(0, k, 16, 4.7f, 1.0f, 0.5f), 0, 10f));
        l.playSound(null, p.x, p.y, p.z, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.MASTER, 4f, 0.6f + k * 0.04f);
        particle(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 20, 2, 2, 2, 0.1);
    }

    private void portalOpen() {
        Vec3 p = portalCenter();
        Quaternionf face = new Quaternionf().rotateY((float) (-faceAngle() - Math.PI / 2));
        Display.BlockDisplay plane = block(p, Blocks.NETHER_PORTAL.defaultBlockState(), mid(face, 0.01f, 0.01f, 1f), 0, 10f);
        Tasks.later(2, () -> anim(plane, mid(face, 9.6f, 9.6f, 1f), 12));
        text(new Vec3(c.x, top() + 14.2, c.z), Msg.t("KAGEROU", ChatFormatting.DARK_RED, ChatFormatting.BOLD), 9f);
        text(new Vec3(c.x, top() + 13.4, c.z), Msg.t(demo ? "Vorschau des Himmelstors" : "Der Kaiserdrache wartet.", ChatFormatting.GOLD), 2.5f);
        spawnHalo();
        particle(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 3, 2, 2, 2, 0);
        particle(ParticleTypes.END_ROD, p.x, p.y, p.z, 200, 1, 1, 1, 0.6);
        sound(SoundEvents.END_PORTAL_SPAWN, 10, 0.8f);
        sound(SoundEvents.ENDER_DRAGON_GROWL, 10, 0.5f);
        for (int k = 0; k < 4; k++) lightning(new Vec3(c.x + (k < 2 ? 7 : -7), top(), c.z + (k % 2 == 0 ? 7 : -7)));
        for (ServerPlayer q : challengersOnline()) {
            Msg.title(q, Msg.t("Das Himmelstor ist offen", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Steig hinauf. Drei Minuten.", ChatFormatting.RED), 10, 70, 20);
            Msg.sys(q, Msg.t("Steig die Treppe hinauf und tritt durch das Portal. Erst dort beginnt der Kampf; bis dahin gibt es keine Strafe.", ChatFormatting.GOLD));
        }
        Msg.broadcast(l.getServer(), Msg.t("[Kagerou] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Msg.t("Das Himmelstor über " + who + " steht offen (" + (int) c.x + " " + top() + " " + (int) c.z + ").", ChatFormatting.GOLD)));
    }

    /** Ringe drehen gegeneinander (Client glaettet ueber 10 Ticks). */
    private void spinPortal() {
        if (t % 10 != 0) return;
        spin += 0.35f;
        for (int k = 0; k < ring.size(); k++) anim(ring.get(k), seg(spin, k, 28, 6.2f, 1.5f, 0.8f), 10);
        for (int k = 0; k < inner.size(); k++) anim(inner.get(k), seg(-spin * 1.6f, k, 16, 4.7f, 1.0f, 0.5f), 10);
        spinHalo();
    }

    /** Partikel: Glutspirale die Treppe hinauf, Strudel im Portal, Rauch am Fuss. */
    private void ambient() {
        if (t % 4 != 0) return;
        int built = Math.min(n, Math.max(0, t - T_STAIRS));
        for (int k = 0; k < 6 && built > 0; k++) {
            int i = ThreadLocalRandom.current().nextInt(built);
            double a = a0 + Math.toRadians(STEP_DEG) * i;
            double r = k % 2 == 0 ? R_OUT + 0.3 : R_IN - 0.2;
            particle(k % 3 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : Effects.dust(k % 2 == 0 ? GOLD : ROT, 1.4f), c.x + Math.cos(a) * r, y0 + i + 1.3, c.z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.01);
        }
        double h = (t * 0.7) % Math.max(1, built);
        double a = t * 0.18;
        particle(ParticleTypes.END_ROD, c.x + Math.cos(a) * 1.6, y0 + h, c.z + Math.sin(a) * 1.6, 1, 0, 0, 0, 0.02);
        particle(ParticleTypes.END_ROD, c.x - Math.cos(a) * 1.6, y0 + h, c.z - Math.sin(a) * 1.6, 1, 0, 0, 0, 0.02);
        if (t > T_STAIRS + n + 40) {
            Vec3 p = portalCenter();
            for (int k = 0; k < 6; k++) {
                double b = t * 0.25 + k * Math.PI / 3, r = 3.6 - (t % 20) * 0.15;
                Vec3 o = portalPoint(b, r);
                particle(k % 2 == 0 ? Effects.dust(ROT, 2f) : ParticleTypes.REVERSE_PORTAL, p.x + o.x, p.y + o.y, p.z + o.z, 1, 0, 0, 0, 0);
            }
        }
        if (t % 12 == 0) particle(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, y0 + 1, c.z, 6, 4, 0.5, 4, 0.02);
    }

    /** Schwebende Truemmer um die Saeule, wie vom Einschlag hochgerissen. */
    private void spawnDebris() {
        BlockState[] kinds = { Blocks.BLACKSTONE.defaultBlockState(), Blocks.GILDED_BLACKSTONE.defaultBlockState(), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BASALT.defaultBlockState() };
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int k = 0; k < 22; k++) {
            float[] s = { (float) r.nextDouble(13, 24), (float) r.nextDouble(Math.PI * 2), (float) r.nextDouble(2, n + 6), (float) r.nextDouble(0.8, 2.6), (float) r.nextDouble(Math.PI * 2), (float) r.nextDouble(0.1, 0.35) };
            Display.BlockDisplay d = block(new Vec3(c.x, y0, c.z), kinds[k % kinds.length], orbit(s, 0.01f), 0, 8f);
            debris.add(d);
            debrisState.add(s);
            Tasks.later(2, () -> anim(d, orbit(s, s[3]), 20));
        }
    }

    private void tumbleDebris() {
        for (int k = 0; k < debris.size(); k++) {
            float[] s = debrisState.get(k);
            s[1] += s[5] * 0.5f;
            s[4] += 0.6f;
            s[2] += 0.4f;
            anim(debris.get(k), orbit(s, s[3]), 40);
        }
    }

    // ---------------------------------------------------------------- Sicherheit und Eintritt

    /** Stufen ohne Springen (Schritthoehe), langsames Fallen; nur hier, nur solange es steht. */
    private void keepSafe() {
        for (ServerPlayer q : l.players()) {
            boolean in = horiz(q.position()) < 34 * 34 && q.getY() > y0 - 6 && q.getY() < top() + 20;
            AttributeInstance a = q.getAttribute(Attributes.STEP_HEIGHT);
            if (in) {
                if (a != null && !a.hasModifier(STEP)) a.addTransientModifier(new AttributeModifier(STEP, 0.5, AttributeModifier.Operation.ADD_VALUE));
                stepped.add(q.getUUID());
                if (q.getY() > y0 + 2) q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
            } else if (stepped.remove(q.getUUID()) && a != null) a.removeModifier(STEP);
        }
    }

    private void tryEnter() {
        for (ServerPlayer q : l.players()) {
            if (horiz(q.position()) > 2.4 * 2.4 || q.getY() < top() - 0.6 || q.getY() > top() + 12) continue;
            if (!challengers.contains(q.getUUID())) {
                if (t % 20 == 0) Msg.actionbar(q, Msg.t("Nur die Herausforderer dürfen hindurch.", ChatFormatting.RED));
                continue;
            }
            List<ServerPlayer> go = new ArrayList<>();
            for (ServerPlayer o : challengersOnline())
                if (o.level() == l && horiz(o.position()) < 8 * 8 && o.getY() > top() - 2 && Dungeons.of(o) == null && Dungeons.gateOf(o) == null) go.add(o);
            if (!go.contains(q)) go.add(q);
            for (ServerPlayer o : challengersOnline()) if (!go.contains(o)) Msg.sys(o, Msg.t("Der Kampf hat ohne dich begonnen. Keine Strafe.", ChatFormatting.GRAY));
            Vec3 p = portalCenter();
            particle(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 2, 1, 1, 1, 0);
            sound(SoundEvents.ENDER_DRAGON_GROWL, 10, 0.4f);
            if (demo) {
                for (ServerPlayer o : go) Msg.title(o, Msg.t("Vorschau", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Hier würde der Kampf beginnen.", ChatFormatting.GRAY), 5, 40, 10);
            } else {
                Kagerou.send(go);
            }
            collapse();
            return;
        }
    }

    // ---------------------------------------------------------------- Abbau

    /** Alles schrumpft weg, Barrieren gehen raus, wer oben steht schwebt sanft herab. */
    private void collapse() {
        if (closing) return;
        closing = true;
        for (ServerPlayer q : l.players()) if (horiz(q.position()) < 40 * 40) q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 30, 0, false, false));
        for (Display d : shown) {
            Transformation old = pose.get(d);
            if (d instanceof Display.BlockDisplay b && !b.isRemoved() && old != null) {
                // um die Mitte des Quaders auf null schrumpfen
                Vector3f mid = new Quaternionf(old.leftRotation()).transform(new Vector3f(old.scale()).mul(0.5f)).add(old.translation());
                b.setTransformationInterpolationDelay(0);
                b.setTransformationInterpolationDuration(16);
                b.setTransformation(new Transformation(mid, old.leftRotation(), new Vector3f(0.001f, 0.001f, 0.001f), new Quaternionf()));
            }
        }
        // Der Riss schliesst sich wieder zur Naht, der Kopf zieht sich zurueck.
        for (int i = 0; i < RIFT_SEG; i++) for (int k = 0; k < 5; k++) if (rift[i][k] != null) anim(rift[i][k], riftT(i, k, 0), 24);
        animItem(head, headIn, 22);
        for (int i = 0; i < RIFT_SEG; i += 4) { Vec3 w = riftWorld(segX(i), segY[i], 0); particle(ParticleTypes.END_ROD, w.x, w.y, w.z, 30, 3, 1, 3, 0.2); }
        particle(ParticleTypes.END_ROD, c.x, (y0 + top()) / 2.0, c.z, 300, 8, n / 3.0, 8, 0.2);
        sound(SoundEvents.BEACON_DEACTIVATE, 8, 0.5f);
        sound(SoundEvents.ENDER_DRAGON_GROWL, 8, 0.8f);
        clearBarriers();
        Tasks.later(34, this::remove);
    }

    /** Sofort alles weg (auch beim Herunterfahren). */
    private void remove() {
        closing = true;
        clearBarriers();
        for (Display d : shown) { OWN.remove(d.getUUID()); if (!d.isRemoved()) d.discard(); }
        shown.clear();
        pose.clear();
        for (UUID id : stepped) {
            ServerPlayer q = l.getServer().getPlayerList().getPlayer(id);
            AttributeInstance a = q == null ? null : q.getAttribute(Attributes.STEP_HEIGHT);
            if (a != null) a.removeModifier(STEP);
        }
        stepped.clear();
        for (UUID id : stormed) {
            ServerPlayer q = l.getServer().getPlayerList().getPlayer(id);
            if (q != null && q.level() == l) clearSky(q);
        }
        stormed.clear();
        LIVE.remove(this);
    }

    private void place(BlockPos b) {
        if (!l.getBlockState(b).isAir()) return;
        if (!l.getEntitiesOfClass(LivingEntity.class, new AABB(b)).isEmpty()) return;
        l.setBlock(b, Blocks.BARRIER.defaultBlockState(), 3);
        barriers.add(b);
        Store.world.himmelBarrier.add(b.asLong());
    }

    private void clearBarriers() {
        for (BlockPos b : barriers) {
            if (l.getBlockState(b).is(Blocks.BARRIER)) l.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
            Store.world.himmelBarrier.remove(b.asLong());
        }
        if (!barriers.isEmpty()) Store.saveAll();
        barriers.clear();
    }

    /** Nach einem Absturz: liegengebliebene Barrieren der Treppe entfernen. */
    private static void cleanupAfterCrash(MinecraftServer s) {
        if (Store.world.himmelBarrier.isEmpty()) return;
        ServerLevel l = s.overworld();
        int n = 0;
        for (long p : Store.world.himmelBarrier) {
            BlockPos b = BlockPos.of(p);
            if (l.getBlockState(b).is(Blocks.BARRIER)) { l.setBlock(b, Blocks.AIR.defaultBlockState(), 3); n++; }
        }
        Store.world.himmelBarrier.clear();
        Store.saveAll();
        dev.awakened.server.Awakened.LOG.info("[System] Himmelstor: {} Barrieren aufgeräumt", n);
    }

    // ---------------------------------------------------------------- Bausteine

    private Display.BlockDisplay block(Vec3 at, BlockState s, Transformation tr, int glow, float view) {
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return null;
        d.setBlockState(s);
        d.setPos(at.x, at.y, at.z);
        d.setTransformation(tr);
        pose.put(d, tr);
        d.setViewRange(view);
        d.setBrightnessOverride(new Brightness(15, 15));
        if (glow != 0) { d.setGlowingTag(true); d.setGlowColorOverride(glow); }
        d.addTag(TAG);
        OWN.add(d.getUUID());
        l.addFreshEntity(d);
        shown.add(d);
        return d;
    }

    private void text(Vec3 at, Component c, float size) {
        Display.TextDisplay d = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.setText(c);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(0);
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(10f);
        d.setPos(at.x, at.y, at.z);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size, size, size), new Quaternionf()));
        d.addTag(TAG);
        OWN.add(d.getUUID());
        l.addFreshEntity(d);
        shown.add(d);
    }

    private Display.ItemDisplay item(Vec3 at, ItemStack s, Quaternionf rot, float size, int glow) {
        Display.ItemDisplay d = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return null;
        d.setItemStack(s);
        d.setPos(at.x, at.y, at.z);
        d.setTransformation(new Transformation(new Vector3f(), rot, new Vector3f(size, size, size), new Quaternionf()));
        d.setViewRange(8f);
        d.setBrightnessOverride(new Brightness(15, 15));
        if (glow != 0) { d.setGlowingTag(true); d.setGlowColorOverride(glow); }
        d.addTag(TAG);
        OWN.add(d.getUUID());
        l.addFreshEntity(d);
        shown.add(d);
        return d;
    }

    private void anim(Display.BlockDisplay d, Transformation tr, int ticks) {
        if (d == null || d.isRemoved()) return;
        pose.put(d, tr);
        d.setTransformationInterpolationDelay(0);
        d.setTransformationInterpolationDuration(ticks);
        d.setTransformation(tr);
    }

    private void drop(Display d) {
        if (d == null) return;
        OWN.remove(d.getUUID());
        shown.remove(d);
        pose.remove(d);
        if (!d.isRemoved()) d.discard();
    }

    /** Achsenparalleler Quader ab (x,y,z) mit Groesse (w,h,d). */
    private static Transformation box(float x, float y, float z, float w, float h, float d) {
        return new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(w, h, d), new Quaternionf());
    }

    /** Quader (w,h,d) zentriert in x/z um den Anker, Oberkante bei y = top. */
    private static Transformation centered(Quaternionf q, float w, float h, float d, float top) {
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-w / 2, top - h, -d / 2));
        return new Transformation(off, new Quaternionf(q), new Vector3f(w, h, d), new Quaternionf());
    }

    /**
     * Stufenquader im um Y gedrehten Rahmen: radial von r0 bis r0+dr, senkrecht
     * von yb bis yb+h (relativ zum Anker), quer w breit; f skaliert um die Mitte.
     */
    private static Transformation slab(Quaternionf q, float r0, float yb, float dr, float h, float w, float f) {
        float cx = r0 + dr / 2, cy = yb + h / 2;
        Vector3f off = new Quaternionf(q).transform(new Vector3f(cx - dr * f / 2, cy - h * f / 2, -w * f / 2));
        return new Transformation(off, new Quaternionf(q), new Vector3f(dr * f, h * f, w * f), new Quaternionf());
    }

    /** Quader (w,h,d) mittig um den Anker. */
    private static Transformation mid(Quaternionf q, float w, float h, float d) {
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-w / 2, -h / 2, -d / 2));
        return new Transformation(off, new Quaternionf(q), new Vector3f(w, h, d), new Quaternionf());
    }

    /** Segment k von m eines senkrechten Rings mit Radius r, um `phase` gedreht. */
    private Transformation seg(float phase, int k, int m, float r, float len, float thick) {
        double b = phase + k * Math.PI * 2 / m;
        Vec3 o = portalPoint(b, r);
        Quaternionf q = new Quaternionf().rotateY((float) -faceAngle()).rotateX((float) b);
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-thick / 2, -thick / 2, -len / 2));
        return new Transformation(new Vector3f((float) o.x + off.x, (float) o.y + off.y, (float) o.z + off.z), q, new Vector3f(thick, thick, len), new Quaternionf());
    }

    /** Punkt auf dem senkrechten Portalkreis (Ebene quer zur Blickrichtung zur letzten Stufe). */
    private Vec3 portalPoint(double b, double r) {
        double f = faceAngle();
        double sx = -Math.sin(f), sz = Math.cos(f);
        double side = Math.sin(b) * r;
        return new Vec3(sx * side, Math.cos(b) * r, sz * side);
    }

    /** Truemmer: Umlaufbahn um die Achse plus Taumeln. */
    private Transformation orbit(float[] s, float size) {
        Quaternionf q = new Quaternionf().rotateY(s[4]).rotateX(s[4] * 0.7f);
        Vector3f off = new Quaternionf(q).transform(new Vector3f(-size / 2, -size / 2, -size / 2));
        float x = (float) Math.cos(s[1]) * s[0], z = (float) Math.sin(s[1]) * s[0];
        return new Transformation(new Vector3f(x + off.x, s[2] + off.y, z + off.z), q, new Vector3f(size, size, size), new Quaternionf());
    }

    /** Richtung, aus der man oben ankommt (die letzte Stufe). */
    private double faceAngle() { return a0 + Math.toRadians(STEP_DEG) * (n - 1); }

    private Vec3 portalCenter() { return new Vec3(c.x, top() + 6.9, c.z); }

    private double horiz(Vec3 p) { double dx = p.x - c.x, dz = p.z - c.z; return dx * dx + dz * dz; }

    private Vec3 randomAround(double min, double max) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(min, max);
        double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
        return new Vec3(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    private void lightning(Vec3 at) {
        LightningBolt b = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.setVisualOnly(true);
        b.addTag(Vanilla.FX);
        b.snapTo(at.x, at.y, at.z, 0, 0);
        l.addFreshEntity(b);
    }

    private List<ServerPlayer> near(double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer q : l.players()) if (horiz(q.position()) < r * r) out.add(q);
        return out;
    }

    private List<ServerPlayer> challengersOnline() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : challengers) { ServerPlayer q = l.getServer().getPlayerList().getPlayer(id); if (q != null) out.add(q); }
        return out;
    }

    private void ring(Vec3 at, double r, ParticleOptions p, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            particle(p, at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** Partikel weit sichtbar (auch aus 100+ Bloecken). */
    private void particle(ParticleOptions p, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        l.sendParticles(p, true, true, x, y, z, count, dx, dy, dz, speed, ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
    }

    private void sound(SoundEvent s, float vol, float pitch) {
        l.playSound(null, c.x, (y0 + top()) / 2.0, c.z, s, SoundSource.MASTER, vol, pitch);
    }
}
