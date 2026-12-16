package dev.awakened.server.enchants;

import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Gerufene Helfer: Waechter-Golem, Lichtwolf, Geisterross. Alle tragen
 * fs_owner und fs_guardian, leben nur fuer ihre Zeit, lassen nichts fallen und
 * verschwinden nach Neustart oder Chunk-Wechsel ueber ENTITY_LOAD.
 */
public final class Summons {
    private Summons() {}

    static final String TAG = "fs_guardian";
    private static final Set<UUID> LIVE = new HashSet<>();

    /** Ohne Beute, Zucht und Bedienung. */
    private static final class LightWolf extends Wolf {
        LightWolf(Level l) { super(EntityTypes.WOLF, l); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public InteractionResult mobInteract(Player p, InteractionHand h) { return InteractionResult.PASS; }
        @Override public boolean canMate(Animal a) { return false; }
        @Override public void setTarget(LivingEntity t) { super.setTarget(t instanceof Player ? null : t); }
        @Override protected void dropAllDeathLoot(ServerLevel l, DamageSource s) {}
    }

    /** Ohne Inventar, damit niemand den Geistersattel herausnimmt. */
    private static final class Steed extends SkeletonHorse {
        Steed(Level l) { super(EntityTypes.SKELETON_HORSE, l); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public void openCustomInventoryScreen(Player p) {}
        @Override public boolean canMate(Animal a) { return false; }
        @Override protected void dropEquipment(ServerLevel l) {}
        @Override protected void dropAllDeathLoot(ServerLevel l, DamageSource s) {}
        @Override public InteractionResult mobInteract(Player p, InteractionHand h) {
            if (!entityTags().contains("fs_owner:" + p.getUUID()) || isVehicle()) return InteractionResult.PASS;
            if (!level().isClientSide()) doPlayerRide(p);
            return InteractionResult.SUCCESS;
        }
    }

    private static void mark(Entity e, ServerPlayer p) {
        e.addTag("fs_owner:" + p.getUUID());
        e.addTag(TAG);
        LIVE.add(e.getUUID()); // vor addFreshEntity: ENTITY_LOAD laeuft darin
    }

    private static void expire(ServerLevel l, Entity e, int ticks) {
        UUID id = e.getUUID();
        Tasks.later(ticks, () -> {
            LIVE.remove(id);
            // Nach einem Chunk-Wechsel ist es ein neues Objekt, deshalb ueber die UUID suchen.
            Entity now = e.isRemoved() ? l.getEntity(id) : e;
            if (now != null && !now.isRemoved()) {
                Fx.at(l, ParticleTypes.POOF, now.position().add(0, 1, 0), 20, 0.5, 0.05);
                now.ejectPassengers();
                now.discard();
            }
        });
    }

    /** ENTITY_LOAD: Helfer, deren Zeitgeber verloren ist, verschwinden. */
    static void onLoad(Entity e) {
        if (!e.entityTags().contains(TAG) || LIVE.contains(e.getUUID())) return;
        Tasks.later(1, () -> {
            if (e.isRemoved()) return;
            e.ejectPassengers();
            e.discard();
        });
    }

    /** Abmelden: erst absteigen, sonst wuerde das Geisterross mit dem Spieler gespeichert. */
    static void leave(ServerPlayer p) {
        Entity v = p.getVehicle();
        if (v == null || !v.entityTags().contains(TAG)) return;
        p.stopRiding();
        v.discard();
    }

    // ---------------------------------------------------------------- Waechter

    /** Eisengolem als Helfer: Aufschlag beim Landen, zieht die Gegner auf sich. */
    static void golem(ServerLevel l, ServerPlayer vp, LivingEntity target, int lvl) {
        if (!vp.isAlive() || vp.level() != l) return;
        IronGolem g = EntityTypes.IRON_GOLEM.create(l, EntitySpawnReason.MOB_SUMMONED);
        if (g == null) return;
        Vec3 at = vp.position().add(vp.getRandom().nextDouble() * 2 - 1, 0, vp.getRandom().nextDouble() * 2 - 1);
        g.snapTo(at.x, at.y, at.z, vp.getYRot(), 0);
        g.setPlayerCreated(true);
        g.setCustomName(Msg.t("Wächter von " + vp.getGameProfile().name(), ChatFormatting.GOLD));
        mark(g, vp);
        l.addFreshEntity(g);
        if (target != vp && target.isAlive()) g.setTarget(target);
        Procs.hit(vp, Ench.GUARDIANS);
        Fx.ring(l, at.add(0, 0.2, 0), 2.5, Fx.pillarDust(Blocks.IRON_BLOCK), 40);
        Fx.ring(l, at.add(0, 0.2, 0), 4, Fx.dust(0xFFD27A, 1.4f), 40);
        Fx.snd(l, at, SoundEvents.MACE_SMASH_GROUND, 1f, 0.8f);
        Fx.snd(l, at, SoundEvents.IRON_GOLEM_REPAIR, 1f, 1f);
        for (LivingEntity e : Combat.around(l, at, 6, vp)) {
            if (e.distanceToSqr(at) < 12) {
                Combat.hurt(l, e, Combat.magic(l, vp), 1 + lvl, true);
                Strikes.push(e, at, 0.5, 0.3);
            }
            if (e instanceof Mob m && m.getTarget() == vp && !Strikes.boss(e)) m.setTarget(g);
        }
        Msg.actionbar(vp, Msg.t("Ein Wächter eilt dir zu Hilfe.", ChatFormatting.GOLD));
        expire(l, g, 20 * (15 + 5 * lvl));
    }

    // ---------------------------------------------------------------- Lichtwolf

    static void wolf(ServerLevel l, ServerPlayer p, LivingEntity target, int lvl) {
        if (!p.isAlive() || p.level() != l) return;
        LightWolf w = new LightWolf(l);
        Vec3 at = p.position().add(Fx.flat(p).scale(-1));
        if (!Combat.open(l, at.add(0, 0.5, 0))) at = p.position();
        w.snapTo(at.x, at.y, at.z, p.getYRot(), 0);
        w.setTame(true, false);
        w.setOwner(p);
        w.setGlowingTag(true);
        w.setCustomName(Msg.t("Lichtwolf", ChatFormatting.YELLOW));
        w.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20 + 10 * lvl);
        w.setHealth(w.getMaxHealth());
        w.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2 + 1.5 * lvl);
        mark(w, p);
        if (!l.addFreshEntity(w)) return;
        if (target != null && target.isAlive()) w.setTarget(target);
        Procs.hit(p, Ench.LIGHT_WOLF);
        Vec3 c = at.add(0, 0.6, 0);
        Fx.sphere(l, c, 1, ParticleTypes.END_ROD, 30);
        Fx.flash(l, c, 0xFFF3B0);
        Fx.snd(l, c, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
        Msg.actionbar(p, Msg.t("Ein Lichtwolf springt an deine Seite.", ChatFormatting.YELLOW));
        Tasks.repeat(4, 4, s -> {
            if (w.isRemoved() || !w.isAlive()) return false;
            Fx.at(l, ParticleTypes.END_ROD, Fx.mid(w), 2, 0.3, 0.01);
            Fx.at(l, Fx.dust(0xFFF3B0, 1.1f), Fx.mid(w), 3, 0.35, 0);
            return true;
        });
        expire(l, w, 20 * (10 + 4 * lvl));
    }

    // ---------------------------------------------------------------- Geisterross

    static boolean steed(ServerPlayer p) {
        ServerLevel l = p.level();
        if (l.dimension() == Instances.DUNGEON || p.isPassenger() || p.isInWater() || p.isFallFlying() || !p.isAlive()) return false;
        if (Instances.inInstance(p)) return false;
        AABB box = new AABB(p.getX() - 0.7, p.getY() + 0.1, p.getZ() - 0.7, p.getX() + 0.7, p.getY() + 2.6, p.getZ() + 0.7);
        if (!l.noCollision(p, box)) {
            Msg.actionbar(p, Msg.t("Hier ist kein Platz für dein Geisterross.", ChatFormatting.RED));
            return false;
        }
        if (!Combat.ready(p, "steed", 20 * (30 + EnchantConfig.I.ghostSteedSeconds))) return false;
        Steed h = new Steed(l);
        h.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        h.setTamed(true);
        h.setOwner(p);
        h.setPermanentlyInvulnerable(true);
        h.setGlowingTag(true);
        h.setCustomName(Msg.t("Geisterross", ChatFormatting.AQUA));
        h.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        h.setDropChance(EquipmentSlot.SADDLE, 0);
        h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.32);
        h.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.95);
        h.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.5);
        mark(h, p);
        if (!l.addFreshEntity(h)) return false;
        Procs.hit(p, Ench.GHOST_STEED);
        Fx.helix(l, p.position(), 1.2, 2.2, ParticleTypes.SOUL_FIRE_FLAME, 40, 0);
        Fx.snd(l, p.position(), SoundEvents.ZOMBIE_HORSE_AMBIENT, 1f, 1.4f);
        Fx.snd(l, p.position(), SoundEvents.SOUL_ESCAPE, 1.4f, 0.8f);
        Msg.actionbar(p, Msg.t("Dein Geisterross erscheint.", ChatFormatting.AQUA));
        p.startRiding(h);
        final int[] away = {0};
        Tasks.repeat(5, 5, s -> {
            if (h.isRemoved()) return false;
            boolean rider = p.getVehicle() == h;
            if (rider) away[0] = 0;
            // Abgestiegen: nach drei Sekunden verweht es. Nie in einen Dungeon mitnehmen.
            if (!rider && ++away[0] > 12 || p.isRemoved() || h.level().dimension() == Instances.DUNGEON) {
                LIVE.remove(h.getUUID());
                Fx.at(l, ParticleTypes.SOUL, h.position().add(0, 1, 0), 25, 0.5, 0.03);
                h.ejectPassengers();
                h.discard();
                return false;
            }
            if (h.level() instanceof ServerLevel hl) {
                Fx.at(hl, ParticleTypes.SOUL_FIRE_FLAME, h.position().add(0, 0.2, 0), 4, 0.4, 0.01);
                Effects.line(hl, h.position().add(0, 0.1, 0), h.position().subtract(h.getLookAngle().scale(1.5)).add(0, 0.4, 0), ParticleTypes.SOUL, 0.5);
            }
            return true;
        });
        expire(l, h, 20 * EnchantConfig.I.ghostSteedSeconds);
        return true;
    }
}
