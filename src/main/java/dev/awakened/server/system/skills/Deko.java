package dev.awakened.server.system.skills;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Tasks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Anzeige-Entities der Faehigkeiten. Werden nie gespeichert, tragen fs_deko
 * (gemeinsame Kennung) und fs_skilldeko (nur diese raeumen wir auf) und
 * verschwinden nach Ablauf, beim Tod, Abmelden, Weltwechsel und Stopp.
 * Alle Methoden vertragen null (Obergrenze erreicht).
 */
public final class Deko {
    private Deko() {}

    public static final String TAG = "fs_deko", OWN = "fs_skilldeko";

    private static final class Cube extends Display.BlockDisplay {
        Cube(Level l) { super(EntityTypes.BLOCK_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private static final class Thing extends Display.ItemDisplay {
        Thing(Level l) { super(EntityTypes.ITEM_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private record Live(Entity e, ServerPlayer owner, long until) {}

    private static final Map<UUID, Live> LIVE = new HashMap<>();

    private static boolean room(ServerPlayer p) {
        if (LIVE.size() >= SkillCfg.I.decoTotal) return false;
        int n = 0;
        for (Live x : LIVE.values()) if (x.owner == p) n++;
        return n < SkillCfg.I.decoPerPlayer;
    }

    private static <D extends Display> D add(D d, ServerPlayer p, ServerLevel l, Vec3 at, int life) {
        d.setPos(at.x, at.y, at.z);
        d.setPosRotInterpolationDuration(2);
        d.setTransformationInterpolationDuration(2);
        d.setBrightnessOverride(Brightness.FULL_BRIGHT);
        d.setViewRange(0.8f);
        d.addTag(TAG);
        d.addTag(OWN);
        // Kennung zuerst: ENTITY_LOAD laeuft schon waehrend addFreshEntity.
        LIVE.put(d.getUUID(), new Live(d, p, Tasks.tick + Math.max(1, life)));
        if (!l.addFreshEntity(d)) {
            LIVE.remove(d.getUUID());
            return null;
        }
        return d;
    }

    /** Schwebendes Item. `life` = Ticks, nach denen es spaetestens verschwindet. */
    public static Display item(ServerPlayer p, ServerLevel l, Vec3 at, ItemLike item, float scale, int life) {
        return item(p, l, at, new ItemStack(item), scale, life);
    }

    public static Display item(ServerPlayer p, ServerLevel l, Vec3 at, ItemStack stack, float scale, int life) {
        if (!room(p)) return null;
        Thing t = new Thing(l);
        t.setItemStack(stack);
        t.setItemTransform(ItemDisplayContext.FIXED);
        t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
        return add(t, p, l, at, life);
    }

    /** Quader aus einem Block, mittig um die Position (y = Unterkante). */
    public static Display block(ServerPlayer p, ServerLevel l, Vec3 at, BlockState st, float sx, float sy, float sz, int life) {
        if (!room(p)) return null;
        Cube c = new Cube(l);
        c.setBlockState(st);
        c.setTransformation(box(sx, sy, sz, new Quaternionf()));
        return add(c, p, l, at, life);
    }

    private static Transformation box(float sx, float sy, float sz, Quaternionf q) {
        Vector3f off = q.transform(new Vector3f(-sx / 2, 0, -sz / 2));
        return new Transformation(off, q, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    /** Item drehen und skalieren (Uebergang in 2 Ticks). */
    public static void turn(Display d, Quaternionf q, float scale) {
        if (d == null || d.isRemoved()) return;
        d.setTransformationInterpolationDelay(0);
        d.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    /** Block neu formen. */
    public static void shape(Display d, float sx, float sy, float sz, Quaternionf q, int ticks) {
        if (d == null || d.isRemoved()) return;
        d.setTransformationInterpolationDuration(ticks);
        d.setTransformationInterpolationDelay(0);
        d.setTransformation(box(sx, sy, sz, q));
    }

    public static void move(Display d, Vec3 at) {
        if (d != null && !d.isRemoved()) d.setPos(at.x, at.y, at.z);
    }

    public static void remove(Entity e) {
        if (e == null) return;
        LIVE.remove(e.getUUID());
        if (!e.isRemoved()) e.discard();
    }

    public static void remove(List<? extends Entity> l) {
        for (Entity e : l) remove(e);
        l.clear();
    }

    /** Auch fuer andere eigene Entities (Spiegelbild): Lebenszeit und Besitzer ueberwachen. */
    static void watch(Entity e, ServerPlayer p, int life) { LIVE.put(e.getUUID(), new Live(e, p, Tasks.tick + life)); }

    static boolean known(Entity e) { return LIVE.containsKey(e.getUUID()); }

    /** Jeden Tick: Abgelaufenes und Verwaistes entfernen. */
    static void tick(MinecraftServer s) {
        if (LIVE.isEmpty()) return;
        List<Entity> gone = null;
        for (Iterator<Live> it = LIVE.values().iterator(); it.hasNext(); ) {
            Live x = it.next();
            boolean stale = x.until <= Tasks.tick || x.e.isRemoved() || x.owner.isRemoved() || !x.owner.isAlive() || x.owner.level() != x.e.level();
            if (!stale) continue;
            it.remove();
            if (gone == null) gone = new ArrayList<>();
            gone.add(x.e);
        }
        if (gone != null) for (Entity e : gone) if (!e.isRemoved()) e.discard();
    }

    /** Alles eines Spielers (Tod, Abmelden, Weltwechsel). */
    public static void clear(UUID owner) {
        List<Entity> gone = new ArrayList<>();
        for (Iterator<Live> it = LIVE.values().iterator(); it.hasNext(); ) {
            Live x = it.next();
            if (!x.owner.getUUID().equals(owner)) continue;
            it.remove();
            gone.add(x.e);
        }
        for (Entity e : gone) if (!e.isRemoved()) e.discard();
    }

    static void clearAll() {
        List<Live> all = new ArrayList<>(LIVE.values());
        LIVE.clear();
        for (Live x : all) if (!x.e.isRemoved()) x.e.discard();
    }

    /** ENTITY_LOAD: was uns gehoert, aber niemand mehr kennt (Absturz, Neustart), verschwindet. */
    static void onLoad(Entity e) {
        if (!e.entityTags().contains(OWN) || known(e)) return;
        Tasks.later(1, () -> { if (!known(e) && !e.isRemoved()) e.discard(); });
    }
}
