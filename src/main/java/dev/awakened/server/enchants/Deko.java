package dev.awakened.server.enchants;

import com.mojang.math.Transformation;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Schwebende Anzeigen (Klingen, Splitter, Kugeln) der Verzauberungen. Nie in
 * der Welt gespeichert, hoechstens displaysPerPlayer je Spieler. Sie enden
 * nach ihrer Zeit, beim Tod, Weltwechsel oder Abmelden des Besitzers.
 */
public final class Deko {
    private Deko() {}

    /** Gemeinsame Kennung aller Anzeigen und eigene Kennung dieses Moduls. */
    public static final String TAG = "fs_deko", MINE = "fs_enchdeko";
    /** Dauerhaft kreisende Teile duerfen nicht alle Plaetze belegen. */
    private static final int ORBIT_MAX = 8, LIMIT = 12;

    private static final class Thing extends Display.ItemDisplay {
        Thing(Level l) { super(EntityTypes.ITEM_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private static final class Cube extends Display.BlockDisplay {
        Cube(Level l) { super(EntityTypes.BLOCK_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    static final class D {
        final Display e;
        final ServerPlayer owner;
        final Ench key;
        final int ttl;
        final boolean orbit;
        private final Predicate<D> move;
        int age;

        private D(Display e, ServerPlayer owner, Ench key, int ttl, boolean orbit, Predicate<D> move) {
            this.e = e;
            this.owner = owner;
            this.key = key;
            this.ttl = ttl;
            this.orbit = orbit;
            this.move = move;
        }

        Vec3 pos() { return e.position(); }
        void to(Vec3 v) { e.setPos(v.x, v.y, v.z); }
        void to(double x, double y, double z) { e.setPos(x, y, z); }
        void turn(float yaw) { e.setYRot(yaw); }

        /** Groesse und Lage neu, vom Client ueber `ticks` weich uebergeblendet. */
        void shape(float scale, float yaw, float pitch, float roll, int ticks) {
            e.setTransformationInterpolationDelay(0);
            e.setTransformationInterpolationDuration(ticks);
            e.setTransformation(form(e, scale, yaw, pitch, roll));
        }

        void end() { kill(this); }
        boolean gone() { return e.isRemoved(); }
    }

    private static final List<D> LIVE = new ArrayList<>();
    private static final List<D> NEW = new ArrayList<>();
    private static final Set<UUID> IDS = new HashSet<>();

    // ---------------------------------------------------------------- Anlegen

    /** Anzeige eines Items. null, wenn der Spieler schon genug hat. `move` laeuft jeden Tick, false beendet. */
    static D item(ServerLevel l, ServerPlayer owner, Ench key, Item item, Vec3 at, float scale, int ttl, Predicate<D> move) {
        return item(l, owner, key, new ItemStack(item), at, scale, ttl, false, move);
    }

    static D item(ServerLevel l, ServerPlayer owner, Ench key, ItemStack item, Vec3 at, float scale, int ttl, boolean orbit, Predicate<D> move) {
        if (!room(owner, orbit)) return null;
        Thing d = new Thing(l);
        d.setItemStack(item.copyWithCount(1));
        d.setItemTransform(ItemDisplayContext.FIXED);
        return add(l, d, owner, key, at, scale, ttl, orbit, move);
    }

    static D block(ServerLevel l, ServerPlayer owner, Ench key, BlockState state, Vec3 at, float scale, int ttl, Predicate<D> move) {
        if (!room(owner, false)) return null;
        Cube d = new Cube(l);
        d.setBlockState(state);
        return add(l, d, owner, key, at, scale, ttl, false, move);
    }

    private static D add(ServerLevel l, Display e, ServerPlayer owner, Ench key, Vec3 at, float scale, int ttl, boolean orbit, Predicate<D> move) {
        e.setPos(at.x, at.y, at.z);
        e.setPosRotInterpolationDuration(3);
        e.setBrightnessOverride(Brightness.FULL_BRIGHT);
        e.setViewRange(0.8f);
        e.setTransformation(form(e, scale, 0, 0, 0));
        // Kennungen zuerst: ENTITY_LOAD laeuft schon waehrend addFreshEntity.
        e.addTag(TAG);
        e.addTag(MINE);
        e.addTag(MINE + ":" + key.id);
        e.addTag("fs_owner:" + owner.getUUID());
        IDS.add(e.getUUID());
        D d = new D(e, owner, key, ttl, orbit, move);
        if (!l.addFreshEntity(e)) {
            IDS.remove(e.getUUID());
            return null;
        }
        NEW.add(d);
        return d;
    }

    /** Wuerfel mittig, Items ohnehin mittig. */
    private static Transformation form(Display e, float s, float yaw, float pitch, float roll) {
        Quaternionf q = new Quaternionf().rotateYXZ((float) Math.toRadians(yaw), (float) Math.toRadians(pitch), (float) Math.toRadians(roll));
        Vector3f off = e instanceof Display.BlockDisplay ? q.transform(new Vector3f(-s / 2, -s / 2, -s / 2)) : new Vector3f();
        return new Transformation(off, q, new Vector3f(s, s, s), new Quaternionf());
    }

    /**
     * Teil, das um den Spieler kreist. Der Winkel haengt an Tasks.tick und der
     * Nummer, damit mehrere Teile gleichmaessig verteilt bleiben.
     */
    static D orbit(ServerPlayer p, Ench key, ItemStack item, int index, int total, double r, double h, double speed, float scale, int ttl, Predicate<D> keep) {
        ServerLevel l = p.level();
        return item(l, p, key, item, spot(p, index, total, r, h, speed), scale, ttl, true, d -> {
            if (!keep.test(d)) return false;
            if (d.age % 2 == 0) {
                d.to(spot(p, index, total, r, h, speed));
                d.turn((float) (Tasks.tick * speed * 57.3 + 360.0 * index / Math.max(1, total)));
            }
            return true;
        });
    }

    private static Vec3 spot(ServerPlayer p, int i, int n, double r, double h, double speed) {
        double w = Tasks.tick * speed + Math.PI * 2 * i / Math.max(1, n);
        return new Vec3(p.getX() + Math.cos(w) * r, p.getY() + h + Math.sin(w * 2) * 0.08, p.getZ() + Math.sin(w) * r);
    }

    // ---------------------------------------------------------------- Zaehlen

    private static boolean room(ServerPlayer p, boolean orbit) {
        int all = 0, orb = 0;
        for (List<D> list : List.of(LIVE, NEW)) for (D d : list) {
            if (d.owner != p || d.gone()) continue;
            all++;
            if (d.orbit) orb++;
        }
        int max = Math.max(0, Math.min(LIMIT, EnchantConfig.I.displaysPerPlayer));
        return all < max && (!orbit || orb < Math.min(ORBIT_MAX, max));
    }

    /** Lebende Anzeigen eines Spielers, `key` null = alle. */
    public static int count(UUID id, Ench key) {
        int n = 0;
        for (List<D> list : List.of(LIVE, NEW)) for (D d : list) {
            if (!d.gone() && d.owner.getUUID().equals(id) && (key == null || d.key == key)) n++;
        }
        return n;
    }

    // ---------------------------------------------------------------- Takt und Aufraeumen

    static void tick(MinecraftServer s) {
        LIVE.addAll(NEW);
        NEW.clear();
        if (LIVE.isEmpty()) return;
        for (D d : new ArrayList<>(LIVE)) {
            boolean keep = !d.gone() && ++d.age <= d.ttl && !d.owner.isRemoved() && d.owner.isAlive() && !d.owner.isSpectator()
                    && d.owner.level() == d.e.level() && Combat.active();
            if (keep) try { keep = d.move.test(d); } catch (Exception ex) {
                Awakened.LOG.error("Anzeige " + d.key.id, ex);
                keep = false;
            }
            if (!keep) kill(d);
        }
    }

    private static void kill(D d) {
        LIVE.remove(d);
        NEW.remove(d);
        IDS.remove(d.e.getUUID());
        if (!d.e.isRemoved()) d.e.discard();
    }

    /** ENTITY_LOAD: verwaiste Anzeigen dieses Moduls entfernen (kommt nur nach fremden Kopien vor). */
    static void onLoad(Entity e) {
        if (!(e instanceof Display) || !e.entityTags().contains(MINE) || IDS.contains(e.getUUID())) return;
        Tasks.later(1, () -> { if (!e.isRemoved()) e.discard(); });
    }

    /** Alle Anzeigen eines Spielers (Abmelden) oder alle ueberhaupt (id = null, Herunterfahren). */
    static void clear(UUID id) {
        for (List<D> list : List.of(new ArrayList<>(LIVE), new ArrayList<>(NEW))) for (D d : list) {
            if (id == null || d.owner.getUUID().equals(id)) kill(d);
        }
    }
}
