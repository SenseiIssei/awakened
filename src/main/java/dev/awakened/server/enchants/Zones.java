package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Flaechen am Boden oder um ein Wesen: Brandspur, Giftwolke, Blutsee, Schlund.
 * Gegner werden nur alle `every` Ticks gesucht. Nichts wird gespeichert, keine
 * Bloecke, keine Entities.
 */
public final class Zones {
    private Zones() {}

    private static final int MAX = 96, PER_PLAYER = 16, PER_KEY = 4;

    static final class Z {
        final ServerLevel l;
        final ServerPlayer owner;
        final Ench key;
        final LivingEntity follow;
        Vec3 pos;
        final double r;
        final int life, every;
        final Consumer<Z> look;
        final BiConsumer<Z, LivingEntity> hit;
        Consumer<Z> end;
        int age;

        Z(ServerLevel l, ServerPlayer owner, Ench key, LivingEntity follow, Vec3 pos, double r, int life, int every, Consumer<Z> look, BiConsumer<Z, LivingEntity> hit) {
            this.l = l;
            this.owner = owner;
            this.key = key;
            this.follow = follow;
            this.pos = pos;
            this.r = r;
            this.life = life;
            this.every = Math.max(2, every);
            this.look = look;
            this.hit = hit;
        }
    }

    private static final List<Z> LIVE = new ArrayList<>();

    /** Neue Flaeche. Ist das Mass voll, weicht die aelteste dieses Spielers. */
    static Z add(ServerLevel l, ServerPlayer p, Ench key, Vec3 pos, double r, int life, int every, Consumer<Z> look, BiConsumer<Z, LivingEntity> hit) {
        return add(new Z(l, p, key, null, pos, r, life, every, look, hit));
    }

    /** Flaeche, die mit einem Wesen wandert. */
    static Z on(ServerLevel l, ServerPlayer p, Ench key, LivingEntity follow, double r, int life, int every, Consumer<Z> look, BiConsumer<Z, LivingEntity> hit) {
        return add(new Z(l, p, key, follow, follow.position(), r, life, every, look, hit));
    }

    private static Z add(Z z) {
        int n = 0, same = 0;
        Z old = null, oldSame = null;
        for (Z q : LIVE) if (q.owner == z.owner) {
            n++;
            if (old == null) old = q;
            if (q.key != z.key) continue;
            same++;
            if (oldSame == null) oldSame = q;
        }
        // Erst weicht dieselbe Art, damit eine Reifspur nie einen Schlund verdraengt.
        if (same >= PER_KEY) LIVE.remove(oldSame);
        else if (n >= PER_PLAYER) LIVE.remove(old);
        if (LIVE.size() >= MAX) LIVE.remove(0);
        LIVE.add(z);
        return z;
    }

    /** Lebende Flaechen eines Spielers, key null = alle (fuer Tests). */
    public static int count(UUID id, Ench key) {
        int n = 0;
        for (Z z : LIVE) if (z.owner.getUUID().equals(id) && (key == null || z.key == key)) n++;
        return n;
    }

    static void tick() {
        if (LIVE.isEmpty()) return;
        for (Z z : new ArrayList<>(LIVE)) {
            boolean over = ++z.age > z.life;
            if (z.owner.isRemoved() || z.owner.level() != z.l || !Combat.active()) { LIVE.remove(z); continue; }
            try {
                if (z.follow != null) {
                    if (z.follow.isRemoved() || z.follow.level() != z.l) over = true;
                    else z.pos = z.follow.position();
                }
                if (over) {
                    LIVE.remove(z);
                    if (z.end != null) z.end.accept(z);
                    continue;
                }
                if (z.look != null && z.age % 4 == 1) z.look.accept(z);
                if (z.hit != null && z.age % z.every == 0) {
                    for (LivingEntity e : Combat.around(z.l, z.pos, z.r, z.owner)) z.hit.accept(z, e);
                }
            } catch (Exception ex) {
                LIVE.remove(z);
                Awakened.LOG.error("Flaeche " + z.key.id, ex);
            }
        }
    }

    static void clear(UUID id) { LIVE.removeIf(z -> id == null || z.owner.getUUID().equals(id)); }
}
