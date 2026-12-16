package dev.awakened.server.gear;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Bausteine der Prunkstuecke: Anzeigen (Deko) mit eigenem Ablauf, Wurf im
 * Bogen, Verfolger, Begleiter der Sets und Flaechen aus Strecken. Jede Anzeige
 * hat eine feste Lebenszeit und wird am Ende des Ablaufs sofort entfernt.
 */
final class PrunkFx {
    private PrunkFx() {}

    /** Lebenszeit der Begleiter-Anzeigen, danach bauen sie sich neu auf. */
    static final int MATE_LIFE = 1200;

    // ---------------------------------------------------------------- Anzeigen

    static Display item(Ctx c, Vec3 at, ItemLike i, double scale, int life) {
        return Deko.item(c.p(), c.l(), at, i, (float) scale, life);
    }

    /** Quader, Unterkante mittig auf `at`. */
    static Display block(Ctx c, Vec3 at, Block b, double sx, double sy, double sz, int life) {
        return block(c, at, b.defaultBlockState(), sx, sy, sz, life);
    }

    static Display block(Ctx c, Vec3 at, BlockState b, double sx, double sy, double sz, int life) {
        return Deko.block(c.p(), c.l(), at, b, (float) sx, (float) sy, (float) sz, life);
    }

    /** Quader neu formen; gedreht wird um die Mitte der Unterkante. */
    static void shape(Display d, double sx, double sy, double sz, Quaternionf q, int ticks) {
        Deko.shape(d, (float) sx, (float) sy, (float) sz, q, ticks);
    }

    /** Quader um seine Mitte drehen. */
    static void spin(Display d, double sx, double sy, double sz, Quaternionf q) {
        if (d == null || d.isRemoved()) return;
        Vector3f off = q.transform(new Vector3f((float) (-sx / 2), (float) (-sy / 2), (float) (-sz / 2)));
        d.setTransformationInterpolationDuration(2);
        d.setTransformationInterpolationDelay(0);
        d.setTransformation(new Transformation(off, q, new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
    }

    /** Drehung, bei der +z eines Quaders in diese Richtung zeigt. */
    static Quaternionf yaw(Vec3 dir) { return new Quaternionf().rotateY((float) Math.atan2(dir.x, dir.z)); }

    /** Quer zur Blickrichtung (nach rechts). */
    static Vec3 side(Vec3 f) { return new Vec3(-f.z, 0, f.x); }

    static Vec3 around(Vec3 at, double angle, double r, double y) { return at.add(Math.cos(angle) * r, y, Math.sin(angle) * r); }

    static double rnd(Ctx c) { return c.p().getRandom().nextDouble() - 0.5; }

    // ---------------------------------------------------------------- Ablaeufe

    /**
     * Ablauf mit Anzeigen: step bekommt die Nummer ab 0, false beendet. Danach
     * (auch bei Abbruch) sind alle Anzeigen weg. end laeuft nur, wenn der
     * Spieler noch da ist.
     */
    static void run(Ctx c, List<Display> ds, int every, int times, IntPredicate step, Runnable end) {
        int[] n = {0};
        Tasks.repeat(1, every, s -> {
            boolean go = false;
            try {
                if (c.ok()) {
                    go = step.test(n[0]) && ++n[0] < times;
                    if (!go && end != null) end.run();
                }
            } finally {
                if (!go) Deko.remove(ds);
            }
            return go;
        });
    }

    /** Anzeige im Bogen werfen. land laeuft am Ziel. */
    static void lob(Ctx c, Display d, Vec3 from, Vec3 to, int ticks, double height, Consumer<Vec3> land) {
        List<Display> ds = new ArrayList<>();
        if (d != null) ds.add(d);
        run(c, ds, 1, ticks, i -> {
            double t = (i + 1.0) / ticks;
            Deko.move(d, from.lerp(to, t).add(0, Math.sin(Math.PI * t) * height, 0));
            return true;
        }, () -> land.accept(to));
    }

    /** Anzeige, die einem Ziel folgt; verschwindet, wenn es weg ist. */
    static void chase(Ctx c, Display d, Vec3 from, LivingEntity t, double speed, int life, ParticleOptions part, Consumer<LivingEntity> hit) {
        List<Display> ds = new ArrayList<>();
        if (d != null) ds.add(d);
        Vec3[] at = {from};
        run(c, ds, 1, life, i -> {
            if (!Moves.foe(c.p(), t)) return false;
            Vec3 want = Moves.mid(t).subtract(at[0]);
            if (want.length() <= speed + 0.4) {
                hit.accept(t);
                return false;
            }
            Vec3 q = at[0].add(want.normalize().scale(speed));
            if (Moves.solid(c.l(), BlockPos.containing(q))) q = at[0].add(0, 0.4, 0);
            at[0] = q;
            Deko.move(d, q);
            if (part != null) c.l().sendParticles(part, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0);
            return true;
        }, null);
    }

    /** Ziel sanft an einen Ort tragen. Bosse und Standfeste bleiben stehen. */
    static void carry(Ctx c, LivingEntity e, Vec3 to, double max) {
        if (!Moves.valid(c.p(), e) || Moves.boss(e) || e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.95) return;
        Vec3 d = to.subtract(e.position()).scale(0.35);
        double len = d.length();
        e.setDeltaMovement(len > max ? d.scale(max / len) : d);
        e.fallDistance = 0;
        e.needsSync = true;
    }

    /** Freier Weg zwischen zwei Punkten? */
    static boolean clear(Ctx c, Vec3 a, Vec3 b) {
        return c.l().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.p())).getType() == HitResult.Type.MISS;
    }

    /** Sichtbare Gegner im Umkreis, die naechsten zuerst. */
    static List<LivingEntity> seen(ServerPlayer p, double r) {
        List<LivingEntity> out = new ArrayList<>(Moves.foes(p, p.position(), r));
        out.removeIf(e -> !p.hasLineOfSight(e));
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        return out;
    }

    static LivingEntity seenFirst(ServerPlayer p, double r) {
        List<LivingEntity> l = seen(p, r);
        return l.isEmpty() ? null : l.getFirst();
    }

    // ---------------------------------------------------------------- Flaechen

    /** Abstand zur Strecke a-b in der Ebene. */
    static double toLine(Vec3 q, Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z, len = dx * dx + dz * dz;
        double t = len < 1e-6 ? 0 : Math.max(0, Math.min(1, ((q.x - a.x) * dx + (q.z - a.z) * dz) / len));
        double x = a.x + dx * t - q.x, z = a.z + dz * t - q.z;
        return Math.sqrt(x * x + z * z);
    }

    /** Liegt der Punkt in der Ebene innerhalb des Linienzugs? */
    static boolean inside(Vec3 q, List<Vec3> poly) {
        boolean in = false;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            Vec3 a = poly.get(i), b = poly.get(j);
            if ((a.z > q.z) != (b.z > q.z) && q.x < (b.x - a.x) * (q.z - a.z) / (b.z - a.z) + a.x) in = !in;
        }
        return in;
    }

    // ---------------------------------------------------------------- Begleiter der Sets

    /** Ein Takt des Begleiters. ds sind seine noch lebenden Anzeigen, leer = neu bauen. */
    interface Mate { void tick(Ctx c, GearState st, List<Display> ds, int n); }

    /** Laeuft, solange zwei Teile getragen werden; aus Fx.slow aufrufen, startet nur einmal. */
    static void mate(Ctx c, GearState st, String set, Mate m) {
        String key = "mate:" + set;
        if (st.on(key)) return;
        st.hold(key, 3);
        List<Display> ds = new ArrayList<>();
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            boolean go = false;
            try {
                if (c.ok() && !c.p().isSpectator() && GearState.of(c.p()) == st && Loadout.of(c.p()).set(set) >= 2) {
                    st.hold(key, 3);
                    ds.removeIf(d -> d == null || d.isRemoved());
                    m.tick(c, st, ds, n[0]++);
                    go = true;
                }
            } finally {
                if (!go) Deko.remove(ds);
            }
            return go;
        });
    }

    /** Anzahl der Anzeigen angleichen; make bekommt die Nummer. */
    static void fit(List<Display> ds, int want, java.util.function.IntFunction<Display> make) {
        while (ds.size() > want) Deko.remove(ds.removeLast());
        while (ds.size() < want) {
            Display d = make.apply(ds.size());
            if (d == null) return;
            ds.add(d);
        }
    }

    static int worn(ServerPlayer p, String set) { return Loadout.of(p).set(set); }
    static double power(ServerPlayer p, String set) { return Loadout.of(p).power(set); }
}
