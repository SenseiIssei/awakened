package dev.awakened.server.pets;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mixin.pets.ItemEntityAccess;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Einsammeln und Beutetalent. Das Wesen traegt nie wirklich ein Item: beim
 * Aufheben wandert es im selben Takt vollstaendig ins Inventar oder in den
 * Rucksack, der Rest bleibt liegen. So kann unterwegs nichts verloren gehen
 * oder doppelt entstehen.
 */
public final class PetLoot {
    private PetLoot() {}

    /** Tag an liegenden Items: gehoert einem Spieler (geworfen oder beim Tod verloren). */
    private static final String DROP = "fs_drop:";

    private record Death(ResourceKey<Level> dim, Vec3 pos, UUID who, long until) {}
    private static final List<Death> DEATHS = new ArrayList<>();

    // ---------------------------------------------------------------- Herkunft merken

    /**
     * Neue Items direkt beim Entstehen: Todesbeute und Uebriggebliebenes bei
     * vollem Inventar erkennen (beides ohne Werfer, entsteht genau am Spieler).
     */
    static void onItemSpawn(ItemEntity it, ServerLevel l) {
        if (it.getAge() != 0 || !it.hasPickUpDelay()) return;
        for (ServerPlayer p : l.players()) {
            boolean at = Math.abs(p.getX() - it.getX()) < 1e-3 && Math.abs(p.getZ() - it.getZ()) < 1e-3 && Math.abs(p.getY() - it.getY()) < 2.5;
            if (at || p.isDeadOrDying() && p.distanceToSqr(it) < 9) {
                it.addTag(DROP + p.getUUID());
                return;
            }
        }
    }

    static void onPlayerDeath(ServerPlayer p) {
        DEATHS.removeIf(d -> d.until < Tasks.tick);
        DEATHS.add(new Death(p.level().dimension(), p.position(), p.getUUID(), Tasks.tick + 6000));
    }

    /** Aus dem Mixin: beim Verschmelzen bleibt die Herkunft erhalten. */
    public static void onMerge(ItemEntity to, ItemEntity from) {
        try {
            if (playerThrown(from)) to.addTag(DROP + ((ItemEntityAccess) from).fs$thrower().getUUID());
            for (String t : new ArrayList<>(from.entityTags())) if (t.startsWith(DROP)) to.addTag(t);
        } catch (Exception ignored) {}
    }

    // ---------------------------------------------------------------- Auswahl

    static double radius(PetData.Pet pet) {
        double r = PetCfg.I.loot.baseRadius + pet.sammeln / 10.0 + pet.level / 12.0;
        if (pet.sp().talent == Species.Talent.SAMMLER) r += 2;
        return Math.min(PetCfg.I.loot.maxRadius, r);
    }

    private static boolean otherNear(ServerPlayer o, Entity e, double dist) {
        for (ServerPlayer p : ((ServerLevel) e.level()).players()) {
            if (p != o && p.isAlive() && !p.isSpectator() && p.distanceToSqr(e) < dist * dist) return true;
        }
        return false;
    }

    /** Steht ein anderer Spieler (bis 8 Bloecke) naeher am Item als der Besitzer? Dann ist es eher seins. */
    private static boolean otherCloser(ServerPlayer o, Entity e) {
        double own = Math.min(64, o.distanceToSqr(e));
        for (ServerPlayer p : ((ServerLevel) e.level()).players()) {
            if (p != o && p.isAlive() && !p.isSpectator() && p.distanceToSqr(e) < own) return true;
        }
        return false;
    }

    /** Von einem Spieler geworfen (auch wenn der gerade nicht da ist). Mobs, z. B. tauschende Piglins, zaehlen nicht. */
    private static boolean playerThrown(ItemEntity it) {
        if (((ItemEntityAccess) it).fs$thrower() == null) return false;
        Entity e = it.getOwner();
        return e == null || e instanceof Player;
    }

    static boolean mayTake(ServerPlayer o, ItemEntity it, String filter) {
        if (!it.isAlive() || it.isRemoved() || it.level() != o.level() || it.getItem().isEmpty()) return false;
        if (it.hasPickUpDelay() || it.tickCount < 20) return false;
        if (playerThrown(it)) return false; // bewusst geworfen, auch vom Besitzer selbst
        UUID target = ((ItemEntityAccess) it).fs$target();
        if (target != null && !target.equals(o.getUUID())) return false;
        boolean own = false;
        for (String t : it.entityTags()) {
            if (!t.startsWith(DROP)) continue;
            if (!t.equals(DROP + o.getUUID())) return false;
            own = true;
        }
        if (!own) for (Death d : DEATHS) {
            if (d.until > Tasks.tick && !d.who.equals(o.getUUID()) && d.dim == it.level().dimension() && d.pos.distanceToSqr(it.position()) < 64) return false;
        }
        if (filter.equals("wertvoll") && !own && !valuable(it.getItem())) return false;
        return !otherNear(o, it, 3) && !otherCloser(o, it);
    }

    static boolean mayTake(ServerPlayer o, ExperienceOrb orb) {
        if (!orb.isAlive() || orb.isRemoved() || orb.level() != o.level() || orb.tickCount < 20) return false;
        double own = o.distanceToSqr(orb);
        for (ServerPlayer p : ((ServerLevel) orb.level()).players()) {
            if (p != o && p.isAlive() && !p.isSpectator() && p.distanceToSqr(orb) < Math.min(own, 64)) return false;
        }
        return true;
    }

    static boolean valuable(ItemStack s) {
        if (s.getRarity() != Rarity.COMMON || s.isEnchanted() || s.has(DataComponents.CUSTOM_NAME) || s.has(DataComponents.CUSTOM_DATA)
                || s.has(DataComponents.STORED_ENCHANTMENTS)) return true;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        for (String v : PetCfg.I.loot.valuable) if (id.equals(v.contains(":") ? v : "minecraft:" + v)) return true;
        return false;
    }

    private static boolean visible(ServerPlayer o, Vec3 petPos, Entity e) {
        Vec3 at = e.position().add(0, 0.25, 0);
        ServerLevel l = o.level();
        return clear(l, o, o.getEyePosition(), at) || clear(l, o, petPos.add(0, 0.5, 0), at);
    }

    private static boolean clear(ServerLevel l, Entity ctx, Vec3 a, Vec3 b) {
        return l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx)).getType() == HitResult.Type.MISS;
    }

    /** Naechstes Ziel: Item oder Erfahrungskugel, oder null. */
    static Entity find(ServerPlayer o, PetActor a) {
        PetData d = PetData.get(o);
        String filter = d.settings.filter;
        double r = radius(a.pet);
        AABB box = o.getBoundingBox().inflate(r, Math.min(r, 6), r);
        Entity best = null;
        double bd = Double.MAX_VALUE;
        ServerLevel l = o.level();
        List<Entity> cand = new ArrayList<>();
        if (!filter.equals("exp")) cand.addAll(l.getEntitiesOfClass(ItemEntity.class, box, it -> !a.ignored(it) && mayTake(o, it, filter)));
        // Erfahrungskugeln in Griffweite kommen von selbst zum Spieler.
        cand.addAll(l.getEntitiesOfClass(ExperienceOrb.class, box, e -> !a.ignored(e) && e.distanceToSqr(o) > 16 && mayTake(o, e)));
        cand.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(a.x, a.y, a.z)));
        int checks = 0;
        for (Entity e : cand) {
            double dd = e.distanceToSqr(o);
            if (dd > r * r) continue;
            if (++checks > 6) break; // Sichtpruefung kostet, Rest beim naechsten Mal
            if (!visible(o, new Vec3(a.x, a.y, a.z), e)) { a.ignore(e, 100); continue; }
            best = e;
            break;
        }
        return best;
    }

    // ---------------------------------------------------------------- Aufheben

    /** Alles Erlaubte im Umkreis von 1,6 Bloecken um das Wesen aufheben. */
    static void collect(ServerPlayer o, PetActor a) {
        if (o.isCreative() || o.isSpectator() || !o.isAlive()) return;
        PetData d = PetData.get(o);
        ServerLevel l = o.level();
        String filter = d.settings.filter;
        AABB box = AABB.ofSize(new Vec3(a.x, a.y + 0.3, a.z), 3.2, 2.6, 3.2);
        boolean got = false;
        if (!filter.equals("exp")) {
            for (ItemEntity it : new ArrayList<>(l.getEntitiesOfClass(ItemEntity.class, box, it -> !a.ignored(it) && mayTake(o, it, filter)))) {
                if (take(o, d, a, it)) got = true;
                else a.ignore(it, 200);
            }
        }
        for (ExperienceOrb orb : new ArrayList<>(l.getEntitiesOfClass(ExperienceOrb.class, box, e -> mayTake(o, e)))) {
            orb.setPos(o.getX(), o.getY() + 0.4, o.getZ());
            orb.setDeltaMovement(Vec3.ZERO);
            orb.needsSync = true;
            got = true;
        }
        if (got && d.settings.sounds) l.playSound(null, a.x, a.y, a.z, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.3f, 1.5f + l.getRandom().nextFloat() * 0.3f);
    }

    /** true = mindestens ein Teil wurde uebernommen. */
    private static boolean take(ServerPlayer o, PetData d, PetActor a, ItemEntity it) {
        if (it.isRemoved()) return false;
        ItemStack src = it.getItem();
        Item item = src.getItem();
        int before = src.getCount();
        if (before <= 0) return false;
        ItemStack rest = src.copy();
        o.getInventory().add(rest); // zieht ab, was passt
        if (!rest.isEmpty()) rest = d.stow(rest);
        int taken = before - rest.getCount();
        if (taken <= 0) {
            if (d.fullMsgAt < Tasks.tick) {
                d.fullMsgAt = Tasks.tick + 600;
                Msg.actionbar(o, Msg.t(a.pet.displayName() + ": Inventar und Rucksack sind voll.", ChatFormatting.RED));
            }
            return false;
        }
        a.showCarry(src.copyWithCount(1));
        if (rest.isEmpty()) it.discard(); else it.setItem(rest);
        o.awardStat(Stats.ITEM_PICKED_UP.get(item), taken);
        a.pet.looted += taken;
        return true;
    }

    // ---------------------------------------------------------------- Beutetalent

    static void bonusLoot(ServerPlayer o, PetData.Pet pet, LivingEntity v, DamageSource src) {
        if (!(v instanceof Mob m) || v instanceof Player || !(v.level() instanceof ServerLevel l)) return;
        if (m instanceof WitherBoss || m instanceof EnderDragon || m.entityTags().contains("fs_boss") || m.entityTags().contains("fs_shadow")) return;
        var tracked = dev.awakened.server.mobs.Mobs.get(m);
        if (tracked != null && tracked.spec.boss) return;
        if (!l.getGameRules().get(GameRules.MOB_DROPS)) return;
        // In Dungeons gibt es Beute nur am Ende
        if (l.dimension() == dev.awakened.server.core.Instances.DUNGEON) return;
        Species.Talent t = pet.sp().talent;
        double luck = 1 + pet.glueck * 0.02 + (pet.stage - 1) * 0.15 + pet.affection * 0.001 + (pet.shiny ? 0.1 : 0);
        double f = PetCfg.I.loot.doubleLootFactor * luck;
        var r = l.getRandom();
        if (r.nextDouble() < Math.min(0.5, t.chance * f)) {
            var table = v.getLootTable();
            if (table.isPresent()) {
                v.dropFromLootTable(l, src, true, table.get());
                Effects.burst(l, v.position().add(0, 0.6, 0), ParticleTypes.WAX_ON, 8, 0.3, 0.1);
                Msg.actionbar(o, Msg.t(pet.displayName() + " findet doppelte Beute!", ChatFormatting.GREEN));
            }
        }
        if (t == Species.Talent.GOLDNASE && r.nextDouble() < 0.05 * f) {
            v.spawnAtLocation(l, new ItemStack(Items.GOLD_NUGGET, 1 + r.nextInt(4)));
        }
        if (t == Species.Talent.LERNFREUDE && r.nextDouble() < 0.25) {
            ExperienceOrb.award(l, v.position(), 2 + pet.level / 15);
        }
        if ((t == Species.Talent.SCHATZSINN || t == Species.Talent.URINSTINKT) && !PetCfg.I.loot.treasures.isEmpty()
                && r.nextDouble() < PetCfg.I.loot.treasureChance * f * (t == Species.Talent.URINSTINKT ? 1.6 : 1)) {
            List<String> ids = PetCfg.I.loot.treasures;
            Item it = Species.item(ids.get(r.nextInt(ids.size())), Items.GOLD_INGOT);
            v.spawnAtLocation(l, new ItemStack(it));
            Effects.burst(l, v.position().add(0, 0.8, 0), ParticleTypes.TOTEM_OF_UNDYING, 14, 0.3, 0.2);
            Msg.actionbar(o, Msg.t(pet.displayName() + " wittert einen Schatz!", ChatFormatting.GOLD));
        }
    }
}
