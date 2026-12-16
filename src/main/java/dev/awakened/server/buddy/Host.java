package dev.awakened.server.buddy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Unsichtbarer Traeger einer Begleiterin: ein gezaehmter Wolf, der Folgen, Wegfindung,
 * Teleport zum Besitzer und Nahkampf mitbringt. Die Puppe (Look) mit dem Skin folgt ihm.
 * Wird nie gespeichert; Spieler (auch der Besitzer) koennen ihn nicht verletzen.
 */
final class Host extends Wolf {
    Live live;

    Host(ServerLevel l) { super(net.minecraft.world.entity.EntityTypes.WOLF, l); }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public InteractionResult mobInteract(Player p, InteractionHand hand) { return InteractionResult.PASS; }
    @Override public boolean isFood(ItemStack s) { return false; }
    @Override public boolean causeFallDamage(double dist, float mult, DamageSource src) { return false; }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return !(target instanceof Player) && !(target instanceof Host) && !(target instanceof TamableAnimal t && t.isTame()) && super.wantsToAttack(target, owner);
    }

    @Override
    public boolean hurtServer(ServerLevel l, DamageSource src, float a) {
        if (src.getEntity() instanceof Player || src.getEntity() instanceof Host) return false;
        return super.hurtServer(l, src, a);
    }

    @Override
    public boolean doHurtTarget(ServerLevel l, Entity e) {
        if (live != null) live.swing();
        return super.doHurtTarget(l, e);
    }

    @Override
    public void die(DamageSource src) {
        if (live != null) live.down();
        discard();
    }
}
