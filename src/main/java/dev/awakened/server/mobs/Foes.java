package dev.awakened.server.mobs;

import dev.awakened.server.core.Vanilla;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/** Wer gehoert zu den Gegnern: eigene Mobs halten zusammen und gehen nur auf Spieler und deren Helfer los. */
public final class Foes {
    private Foes() {}

    /** Eigener Gegner (nicht Schatten, Waechter oder sonst ein Helfer eines Spielers). */
    public static boolean foe(Entity e) { return e != null && Mobs.get(e) != null && Mobs.ownerTag(e) == null; }

    /** Darf dieser Gegner das Ziel angreifen? */
    public static boolean mayAttack(Entity foe, LivingEntity target) {
        if (Vanilla.night(foe)) {
            if (Vanilla.is(target)) return false;
            Entity own = target instanceof OwnableEntity o ? o.getOwner() : null;
            if (Vanilla.is(own)) return false;
        }
        return target instanceof Player || Mobs.ownerTag(target) != null || target instanceof OwnableEntity o && o.getOwnerReference() != null;
    }
}
