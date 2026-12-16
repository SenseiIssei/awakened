package dev.awakened.server.mobs;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Anzeige-Teile an Mobs (Fluegel, Kronen, Splitter, Zahnraeder ...) und
 * kurzlebige Anzeigen in der Welt (Minen, Geschosse). Teile sitzen als
 * Mitfahrer auf dem Mob, der Client bewegt sie also ohne weitere Pakete mit.
 * Nichts davon wird gespeichert; Verwaistes faellt ueber den Tag auf.
 */
public final class Parts {
    private Parts() {}

    static final String TAG = "fs_part";
    private static final int MAX_PROPS = 220;
    /** Gueltige Anzeigen. Vor addFreshEntity eintragen, ENTITY_LOAD laeuft schon darin. */
    private static final Set<UUID> LIVE = new HashSet<>();
    private static final Map<UUID, Body> BODIES = new HashMap<>();
    private static final List<Prop> PROPS = new ArrayList<>();
    private static boolean ready;

    private static final class Cube extends Display.BlockDisplay {
        Cube(Level l) { super(EntityTypes.BLOCK_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
        // Mitfahrer werden sonst mit dem Mob gespeichert.
        @Override public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput out) { return false; }
    }

    private static final class Thing extends Display.ItemDisplay {
        Thing(Level l) { super(EntityTypes.ITEM_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput out) { return false; }
    }

    public static void init() {
        if (ready) return;
        ready = true;
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (e instanceof Display && e.entityTags().contains(TAG) && !LIVE.contains(e.getUUID())) {
                Tasks.later(1, () -> { if (!LIVE.contains(e.getUUID()) && !e.isRemoved()) e.discard(); });
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> clear());
        Tasks.everyTick(s -> tick());
    }

    private static void clear() {
        for (Body b : new ArrayList<>(BODIES.values())) b.remove();
        BODIES.clear();
        for (Prop p : new ArrayList<>(PROPS)) p.drop();
        PROPS.clear();
        LIVE.clear();
    }

    private static void tick() {
        if (!BODIES.isEmpty()) {
            List<UUID> gone = null;
            for (Map.Entry<UUID, Body> en : BODIES.entrySet()) {
                Body b = en.getValue();
                if (!b.mob.isAlive() || b.mob.isRemoved() || !b.intact()) {
                    if (gone == null) gone = new ArrayList<>();
                    gone.add(en.getKey());
                } else b.tick();
            }
            if (gone != null) for (UUID id : gone) {
                Body b = BODIES.remove(id);
                if (b.mob.isDeadOrDying()) b.shatter();
                b.remove();
            }
        }
        if (!PROPS.isEmpty()) {
            for (Prop p : new ArrayList<>(PROPS)) if (Tasks.tick >= p.until || p.e.isRemoved()) p.drop();
            PROPS.removeIf(p -> p.gone);
            if (Tasks.tick % 10 == 0) for (Prop p : PROPS) if (p.spin != 0) p.turn();
        }
    }

    private static void prepare(Display d, Vec3 at, float yaw) {
        d.setPos(at.x, at.y, at.z);
        d.setYRot(yaw);
        d.setViewRange(1f);
        d.addTag(TAG);
    }

    // ── Aussehen ───────────────────────────────────────────────────────

    public enum Anim { STILL, ORBIT, SPIN, ROLL, FLAP, BOB, PULSE, SWAY }

    /** Ein Teil. Masse in Bloecken bei Groesse 1, y = 0 ist der Boden, vorne +Z, links +X. */
    private static final class Piece {
        Block block;
        Item item;
        float x, y, z, sx, sy, sz, rx, ry, rz;
        Anim anim = Anim.STILL;
        float speed, amp, px, py, pz;
        boolean glow;
        int from = 1, to = 99;

        Piece copy() {
            Piece p = new Piece();
            p.block = block; p.item = item;
            p.x = x; p.y = y; p.z = z; p.sx = sx; p.sy = sy; p.sz = sz; p.rx = rx; p.ry = ry; p.rz = rz;
            p.anim = anim; p.speed = speed; p.amp = amp; p.px = px; p.py = py; p.pz = pz;
            p.glow = glow; p.from = from; p.to = to;
            return p;
        }
    }

    /** Bauplan der Teile eines Mobs. Die Zusatzmethoden gelten fuer das zuletzt gesetzte Teil. */
    public static final class Look implements Ability {
        private final List<Piece> pieces = new ArrayList<>();
        private boolean ghost;
        /** Erstes Teil der letzten Gruppe (Spiegelung, Ring). */
        private int group;

        public Look block(Block b, double x, double y, double z, double sx, double sy, double sz) {
            Piece p = new Piece();
            p.block = b;
            return add(p, x, y, z, sx, sy, sz);
        }

        public Look cube(Block b, double x, double y, double z, double s) { return block(b, x, y, z, s, s, s); }

        public Look item(Item i, double x, double y, double z, double s) {
            Piece p = new Piece();
            p.item = i;
            return add(p, x, y, z, s, s, s);
        }

        private Look add(Piece p, double x, double y, double z, double sx, double sy, double sz) {
            p.x = (float) x; p.y = (float) y; p.z = (float) z;
            p.sx = (float) sx; p.sy = (float) sy; p.sz = (float) sz;
            group = pieces.size();
            pieces.add(p);
            return this;
        }

        private Piece last() { return pieces.get(pieces.size() - 1); }

        public Look rot(double rx, double ry, double rz) { Piece p = last(); p.rx = (float) rx; p.ry = (float) ry; p.rz = (float) rz; return this; }
        public Look glow() { for (Piece p : pieces.subList(group, pieces.size())) p.glow = true; return this; }
        public Look phase(int from, int to) { for (Piece p : pieces.subList(group, pieces.size())) { p.from = from; p.to = to; } return this; }
        /** Kreist um die Mitte des Mobs (Bogenmass je Tick). */
        public Look orbit(double speed) { return anim(Anim.ORBIT, speed, 0); }
        /** Dreht sich um die eigene Hochachse. */
        public Look spin(double speed) { return anim(Anim.SPIN, speed, 0); }
        /** Dreht sich wie ein Rad um die Laengsachse (vorne/hinten). */
        public Look roll(double speed) { return anim(Anim.ROLL, speed, 0); }
        public Look bob(double amp) { return anim(Anim.BOB, 0.14, amp); }
        public Look pulse(double amp) { return anim(Anim.PULSE, 0.25, amp); }
        /** Fluegelschlag um einen Drehpunkt. */
        public Look flap(double px, double py, double pz, double deg) { anim(Anim.FLAP, 0.35, deg); return pivot(px, py, pz); }
        /** Pendelt um einen Drehpunkt (Schweif, Umhang). */
        public Look sway(double px, double py, double pz, double deg) { anim(Anim.SWAY, 0.14, deg); return pivot(px, py, pz); }
        private Look pivot(double x, double y, double z) { Piece p = last(); p.px = (float) x; p.py = (float) y; p.pz = (float) z; return this; }
        private Look anim(Anim a, double speed, double amp) { Piece p = last(); p.anim = a; p.speed = (float) speed; p.amp = (float) amp; return this; }

        /** Zuletzt gesetztes Teil an x = 0 spiegeln. */
        public Look mirror() {
            Piece p = last().copy();
            p.x = -p.x; p.ry = -p.ry; p.rz = -p.rz; p.px = -p.px;
            pieces.add(p);
            return this;
        }

        /** n Kopien des letzten Teils gleichmaessig im Kreis. */
        public Look ring(int n) {
            Piece o = last();
            pieces.remove(pieces.size() - 1);
            group = pieces.size();
            double r = Math.sqrt(o.x * o.x + o.z * o.z), a0 = Math.atan2(o.z, o.x);
            for (int i = 0; i < n; i++) {
                Piece p = o.copy();
                double a = a0 + Math.PI * 2 * i / n;
                p.x = (float) (Math.cos(a) * r);
                p.z = (float) (Math.sin(a) * r);
                if (o.anim != Anim.ORBIT) p.ry = o.ry - (float) Math.toDegrees(a - a0);
                pieces.add(p);
            }
            return this;
        }

        /** Grundkoerper unsichtbar: nur die Teile sind zu sehen (Funken bei Treffern). */
        public Look ghost() { ghost = true; return this; }

        @Override public void tick(Tracked t) {
            Body b = BODIES.get(t.mob.getUUID());
            if (b != null && b.mob == t.mob) return;
            if (t.age % 20 != 1 && t.age > 2) return;
            Hits.know(t);
            if (ghost) t.mem.put("ghost", true);
            BODIES.put(t.mob.getUUID(), new Body(t, pieces));
        }

        @Override public void phase(Tracked t, int phase) {
            Body b = BODIES.get(t.mob.getUUID());
            if (b != null) b.refresh();
        }
    }

    public static Look look() { return new Look(); }

    /** Teile kurz ausblenden (Eingraben, Unsichtbarkeit). */
    public static void hide(Tracked t, boolean on) {
        Body b = BODIES.get(t.mob.getUUID());
        if (b != null) { b.hidden = on; b.refresh(); }
    }

    private static final class Slot {
        final Piece p;
        final Display d;
        boolean shown = true;
        Slot(Piece p, Display d) { this.p = p; this.d = d; }
        boolean turns() { return p.anim != Anim.ORBIT; }
    }

    private static final class Body {
        final Tracked t;
        final Mob mob;
        final float k;
        final float attach;
        final List<Slot> slots = new ArrayList<>();
        boolean hidden;
        private float yaw;
        private int age;
        private boolean seen = true;

        Body(Tracked t, List<Piece> pieces) {
            this.t = t;
            this.mob = t.mob;
            this.k = mob.getScale();
            this.yaw = mob.yBodyRot;
            ServerLevel l = t.level();
            float at = 0;
            for (Piece p : pieces) {
                Display d;
                if (p.block != null) {
                    Cube c = new Cube(l);
                    c.setBlockState(p.block.defaultBlockState());
                    d = c;
                } else {
                    Thing i = new Thing(l);
                    i.setItemStack(new ItemStack(p.item));
                    i.setItemTransform(ItemDisplayContext.FIXED);
                    d = i;
                }
                Slot s = new Slot(p, d);
                prepare(d, mob.position(), s.turns() ? yaw : 0);
                d.setPosRotInterpolationDuration(3);
                if (p.glow) d.setBrightnessOverride(Brightness.FULL_BRIGHT);
                d.startRiding(mob, true, false);
                at = (float) (mob.getPassengerRidingPosition(d).y - mob.getY());
                slots.add(s);
            }
            attach = at;
            for (Slot s : slots) {
                pose(s, 0);
                LIVE.add(s.d.getUUID());
            }
            for (Slot s : slots) l.addFreshEntity(s.d);
            refresh();
        }

        boolean intact() {
            for (Slot s : slots) if (s.d.isRemoved() || s.d.getVehicle() != mob) return false;
            return true;
        }

        void refresh() {
            for (Slot s : slots) {
                boolean show = !hidden && t.phase >= s.p.from && t.phase <= s.p.to;
                if (show != s.shown) { s.shown = show; s.d.setViewRange(show ? 1f : 0f); }
            }
        }

        void tick() {
            age++;
            if (age % 20 == 0) seen = t.level().hasNearbyAlivePlayer(mob.getX(), mob.getY(), mob.getZ(), 64);
            if (!seen) return;
            if (age % 2 == 0 && Math.abs(Mth.wrapDegrees(mob.yBodyRot - yaw)) > 5f) {
                yaw = Mth.wrapDegrees(mob.yBodyRot);
                for (Slot s : slots) if (s.turns()) s.d.setYRot(yaw);
            }
            boolean fast = age % 5 == 0, slow = age % 10 == 0;
            if (!fast) return;
            for (Slot s : slots) {
                if (!s.shown) continue;
                switch (s.p.anim) {
                    case STILL -> {}
                    case ORBIT, SPIN, ROLL, FLAP -> send(s, 5);
                    default -> { if (slow) send(s, 10); }
                }
            }
        }

        private void send(Slot s, int ticks) {
            s.d.setTransformationInterpolationDelay(0);
            s.d.setTransformationInterpolationDuration(ticks);
            pose(s, age + ticks);
        }

        private void pose(Slot s, float time) {
            Piece p = s.p;
            Vector3f c = new Vector3f(p.x, p.y, p.z);
            Quaternionf q = new Quaternionf().rotationXYZ(rad(p.rx), rad(p.ry), rad(p.rz));
            float size = 1;
            switch (p.anim) {
                case ORBIT -> {
                    Quaternionf o = new Quaternionf().rotationY(time * p.speed);
                    o.transform(c);
                    q.premul(o);
                    c.y += (float) Math.sin(time * 0.09 + p.x) * 0.06f;
                }
                case SPIN -> q.premul(new Quaternionf().rotationY(time * p.speed));
                case ROLL -> q.premul(new Quaternionf().rotationZ(time * p.speed));
                case FLAP -> about(c, q, new Quaternionf().rotationZ((p.x >= 0 ? 1 : -1) * rad((float) Math.cos(time * p.speed) * p.amp)), p);
                case SWAY -> about(c, q, new Quaternionf().rotationX(rad((float) Math.sin(time * p.speed) * p.amp)), p);
                case BOB -> c.y += (float) Math.sin(time * p.speed + p.x + p.z) * p.amp;
                case PULSE -> size = 1 + (float) Math.sin(time * p.speed) * p.amp;
                default -> {}
            }
            Vector3f sc = new Vector3f(p.sx, p.sy, p.sz).mul(k * size);
            c.mul(k);
            c.y -= attach;
            if (p.block != null) {
                Vector3f half = new Vector3f(sc).mul(0.5f);
                q.transform(half);
                c.sub(half);
            }
            s.d.setTransformation(new Transformation(c, q, sc, new Quaternionf()));
        }

        private static void about(Vector3f c, Quaternionf q, Quaternionf by, Piece p) {
            c.sub(p.px, p.py, p.pz);
            by.transform(c);
            c.add(p.px, p.py, p.pz);
            q.premul(by);
        }

        /** Zerbrechen beim Tod. */
        void shatter() {
            ServerLevel l = t.level();
            for (Slot s : slots) {
                if (s.p.block == null || !s.shown) continue;
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.p.block.defaultBlockState()),
                        mob.getX(), mob.getY() + s.p.y * k, mob.getZ(), 6, 0.3 * k, 0.2, 0.3 * k, 0.05);
            }
        }

        void remove() {
            for (Slot s : slots) LIVE.remove(s.d.getUUID());
            for (Slot s : slots) if (!s.d.isRemoved()) s.d.discard();
        }
    }

    private static float rad(float deg) { return (float) Math.toRadians(deg); }

    // ── Kurzlebige Anzeigen ────────────────────────────────────────────

    /** Freie Anzeige in der Welt mit Ablaufzeit. Kann leer sein, wenn zu viele bestehen. */
    public static final class Prop {
        private final Display e;
        private final boolean block;
        private final long until;
        private float size, spin, angle;
        private boolean gone;

        private Prop(Display e, boolean block, float size, int ttl) {
            this.e = e;
            this.block = block;
            this.size = size;
            this.until = Tasks.tick + ttl;
        }

        public void move(Vec3 p) { if (!gone) e.setPos(p.x, p.y, p.z); }
        public Prop spin(float perStep) { spin = perStep; return this; }
        public Prop glow(int rgb) { e.setGlowingTag(true); e.setGlowColorOverride(rgb); return this; }

        public void size(float s, int ticks) {
            if (gone) return;
            size = s;
            e.setTransformationInterpolationDelay(0);
            e.setTransformationInterpolationDuration(ticks);
            pose(new Quaternionf().rotationY(angle), new Vector3f(s, s, s));
        }

        /** Beliebige Form (Laenge, Drehung), Mitte bleibt am Ort. */
        public void shape(Quaternionf q, float sx, float sy, float sz, int ticks) {
            if (gone) return;
            e.setTransformationInterpolationDelay(0);
            e.setTransformationInterpolationDuration(ticks);
            pose(q, new Vector3f(sx, sy, sz));
        }

        private void turn() {
            angle += spin;
            e.setTransformationInterpolationDelay(0);
            e.setTransformationInterpolationDuration(10);
            pose(new Quaternionf().rotationY(angle).rotateX(angle * 0.4f), new Vector3f(size, size, size));
        }

        private void pose(Quaternionf q, Vector3f sc) {
            Vector3f off = new Vector3f();
            if (block) { off.set(sc).mul(0.5f); q.transform(off); off.negate(); }
            e.setTransformation(new Transformation(off, q, sc, new Quaternionf()));
        }

        public void remove() { drop(); }

        private void drop() {
            if (gone) return;
            gone = true;
            LIVE.remove(e.getUUID());
            if (!e.isRemoved()) e.discard();
        }
    }

    private static final class Nothing {
        /** Platzhalter, wenn das Limit erreicht ist: wird nie in die Welt gesetzt. */
        static Prop make(ServerLevel l) {
            Prop p = new Prop(new Cube(l), true, 0, 0);
            p.gone = true;
            return p;
        }
    }

    public static Prop prop(ServerLevel l, Vec3 at, BlockState s, float size, int ttl) {
        if (PROPS.size() >= MAX_PROPS) return Nothing.make(l);
        Cube c = new Cube(l);
        c.setBlockState(s);
        return place(l, c, true, at, size, ttl);
    }

    public static Prop prop(ServerLevel l, Vec3 at, Item i, float size, int ttl) {
        if (PROPS.size() >= MAX_PROPS) return Nothing.make(l);
        Thing c = new Thing(l);
        c.setItemStack(new ItemStack(i));
        c.setItemTransform(ItemDisplayContext.FIXED);
        return place(l, c, false, at, size, ttl);
    }

    private static Prop place(ServerLevel l, Display d, boolean block, Vec3 at, float size, int ttl) {
        prepare(d, at, 0);
        d.setPosRotInterpolationDuration(2);
        d.setBrightnessOverride(new Brightness(13, 13));
        Prop p = new Prop(d, block, size, ttl);
        p.pose(new Quaternionf(), new Vector3f(size, size, size));
        LIVE.add(d.getUUID());
        l.addFreshEntity(d);
        PROPS.add(p);
        return p;
    }
}
