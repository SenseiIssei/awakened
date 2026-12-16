package dev.awakened.server.pets;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.Combat;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Elementangriffe. Schaden zaehlt fuer den Besitzer (Verursacher), der
 * direkte Ausloeser ist aber die Wurzel-Anzeige des Wesens. So greifen weder
 * Nahkampf-Verzauberungen noch kritische Treffer des Besitzers.
 */
final class PetCombat {
    private PetCombat() {}

    // ---------------------------------------------------------------- Ziele

    /** Darf das Wesen dieses Ziel ueberhaupt treffen? */
    static boolean valid(ServerPlayer o, LivingEntity t) {
        if (t == null || !t.isAlive() || t.isRemoved() || t instanceof Player || t instanceof ArmorStand || t instanceof AbstractVillager) return false;
        if (t.level() != o.level() || !o.isAlive() || o.isSpectator()) return false;
        if (t.entityTags().contains("fs_shadow") || t.entityTags().contains(PetBody.TAG) || Mobs.ownerTag(t) != null) return false;
        if (t instanceof TamableAnimal ta && ta.isTame()) return false;
        if (t instanceof OwnableEntity oe && oe.getOwnerReference() != null && !(t instanceof Enemy)) return false;
        return !o.isAlliedTo(t);
    }

    /** Ziel des Besitzers, sein Angreifer oder ein Mob, der ihn im Visier hat. */
    static LivingEntity pick(ServerPlayer o, boolean scan) {
        double r = PetCfg.I.fight.range;
        LivingEntity t = o.getLastHurtMob();
        if (t != null && o.tickCount - o.getLastHurtMobTimestamp() < 160 && ok(o, t, r)) return t;
        t = o.getLastHurtByMob();
        if (t != null && o.tickCount - o.getLastHurtByMobTimestamp() < 160 && ok(o, t, r)) return t;
        if (!scan) return null;
        LivingEntity best = null;
        double bd = r * r;
        for (Mob m : o.level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(Math.min(r, 12)), m -> m.getTarget() == o)) {
            double dd = m.distanceToSqr(o);
            if (dd < bd && ok(o, m, r)) { bd = dd; best = m; }
        }
        return best;
    }

    static boolean ok(ServerPlayer o, LivingEntity t, double r) {
        return valid(o, t) && t.distanceToSqr(o) < r * r && o.hasLineOfSight(t);
    }

    /** Flaeche: nur Feinde, keine neutralen Mobs, die nichts getan haben. */
    private static List<LivingEntity> area(ServerPlayer o, Vec3 c, double r, LivingEntity main) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : o.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(c, r * 2, r * 2, r * 2), e -> e.distanceToSqr(c) <= (r + 0.5) * (r + 0.5))) {
            if (!valid(o, e)) continue;
            boolean attacker = e instanceof Mob m && m.getTarget() == o;
            if (e != main && !attacker && (!(e instanceof Enemy) || e instanceof Enderman || e instanceof ZombifiedPiglin)) continue;
            out.add(e);
            if (out.size() >= 8) break;
        }
        return out;
    }

    // ---------------------------------------------------------------- Werte

    static double damage(ServerPlayer o, PetData.Pet p) {
        double st = switch (p.stage) { case 1 -> 1.0; case 2 -> 1.2; default -> 1.45; };
        return p.sp().rarity.damage * (1 + 0.035 * (p.level - 1)) * (1 + 0.012 * p.kraft) * st * (1 + p.affection * 0.001)
                * (p.shiny ? 1.05 : 1) * (1 + Math.max(0, Hooks.sum(Hooks.PET_POWER, o))) * PetCfg.I.fight.damageMultiplier;
    }

    static int cooldown(PetData.Pet p) {
        double cd = p.sp().skill.cooldown * PetCfg.I.fight.cooldownFactor / (1 + p.tempo * 0.012 + (p.stage - 1) * 0.08);
        return (int) Math.max(20, cd);
    }

    private static void hit(ServerPlayer o, Entity body, LivingEntity t, double dmg) {
        if (!valid(o, t) || dmg <= 0) return;
        ServerLevel l = (ServerLevel) t.level();
        DamageSource ds = l.damageSources().indirectMagic(body, o);
        Combat.hurtQuiet(l, t, ds, (float) dmg);
    }

    private static void push(LivingEntity t, Vec3 from, double power, double up) {
        if (!t.isAlive() || t.entityTags().contains("fs_boss")) return;
        AttributeInstance ai = t.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        double f = 1 - Math.min(1, ai == null ? 0 : ai.getValue());
        if (f <= 0.01) return;
        Vec3 d = t.position().subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize().scale(power * f);
        t.setDeltaMovement(t.getDeltaMovement().multiply(0.5, 1, 0.5).add(d.x, up * f, d.z));
        t.needsSync = true;
    }

    private static void effect(ServerPlayer o, LivingEntity t, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
        if (valid(o, t)) t.addEffect(new MobEffectInstance(e, ticks, amp), o);
    }

    private static void snd(PetActor a, ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
        if (a.sounds) l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    private static Vec3 mid(LivingEntity t) { return t.position().add(0, t.getBbHeight() * 0.6, 0); }

    /**
     * Partikelgeschoss, das dem Ziel folgt. Trifft hoechstens nach 2 Sekunden
     * und prueft beim Einschlag alles neu.
     */
    private static void shoot(PetActor a, ServerPlayer o, LivingEntity t, ParticleOptions p, int perStep, double speed, double arc, Consumer<ServerPlayer> impact) {
        ServerLevel l = o.level();
        UUID owner = o.getUUID();
        Vec3[] at = {a.muzzle()};
        double total = Math.max(0.5, at[0].distanceTo(mid(t)));
        double[] gone = {0};
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            ServerPlayer pl = s.getPlayerList().getPlayer(owner);
            if (pl == null || ++n[0] > 40 || !valid(pl, t) || t.level() != l) return false;
            Vec3 to = mid(t);
            Vec3 d = to.subtract(at[0]);
            double len = d.length();
            double step = Math.min(len, speed);
            Vec3 next = len < 1e-4 ? to : at[0].add(d.scale(step / len));
            gone[0] += step;
            double h = arc * Math.sin(Math.PI * Math.min(1, gone[0] / total));
            for (int i = 1; i <= perStep; i++) {
                Vec3 q = at[0].lerp(next, i / (double) perStep);
                l.sendParticles(p, q.x, q.y + h, q.z, 1, 0.03, 0.03, 0.03, 0);
            }
            at[0] = next;
            if (len - step > 0.35) return true;
            impact.accept(pl);
            return false;
        });
    }

    // ---------------------------------------------------------------- Angriffe

    /** Fuehrt den Angriff aus (Ziel ist bereits geprueft). */
    static void cast(PetActor a, ServerPlayer o, LivingEntity t) {
        if (a.body == null) return;
        ServerLevel l = o.level();
        PetData.Pet p = a.pet;
        Entity src = a.body.root;
        double dmg = damage(o, p);
        int st = p.stage;
        Vec3 m = a.muzzle();
        int rgb = p.sp().element.rgb;
        switch (p.sp().skill) {
            case FLAMMENSTOSS -> {
                snd(a, l, m, SoundEvents.BLAZE_SHOOT, 0.4f, 1.6f);
                shoot(a, o, t, ParticleTypes.FLAME, 4, 1.1, 0.4, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.FLAME, 16, 0.3, 0.05);
                    Effects.burst(l, mid(t), ParticleTypes.LAVA, 3, 0.2, 0);
                    t.igniteForSeconds(2 + st);
                    hit(pl, src, t, dmg);
                });
            }
            case EISZAPFEN -> {
                snd(a, l, m, SoundEvents.GLASS_BREAK, 0.3f, 1.8f);
                shoot(a, o, t, ParticleTypes.SNOWFLAKE, 4, 1.3, 0.2, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.SNOWFLAKE, 20, 0.35, 0.05);
                    Effects.burst(l, mid(t), Effects.dust(rgb, 1.2f), 10, 0.3, 0);
                    effect(pl, t, MobEffects.SLOWNESS, 50 + 20 * st, st - 1);
                    effect(pl, t, MobEffects.WEAKNESS, 40, 0);
                    hit(pl, src, t, dmg);
                });
            }
            case KETTENFUNKE -> {
                snd(a, l, m, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.4f, 1.6f);
                List<LivingEntity> done = new ArrayList<>();
                LivingEntity cur = t;
                Vec3 from = m;
                double dd = dmg;
                for (int i = 0; i < 1 + st && cur != null; i++) {
                    Effects.line(l, from, mid(cur), ParticleTypes.ELECTRIC_SPARK, 0.25);
                    Effects.burst(l, mid(cur), Effects.dust(rgb, 1.1f), 6, 0.2, 0);
                    done.add(cur);
                    hit(o, src, cur, dd);
                    dd *= 0.65;
                    from = mid(cur);
                    LivingEntity next = null;
                    double bd = 36;
                    for (LivingEntity e : area(o, from, 5, t)) {
                        double q = e.distanceToSqr(from);
                        if (!done.contains(e) && q < bd) { bd = q; next = e; }
                    }
                    cur = next;
                }
            }
            case PRISMENSCHILD -> {
                snd(a, l, m, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
                shoot(a, o, t, Effects.dust(rgb, 0.9f), 5, 1.4, 0, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.END_ROD, 8, 0.25, 0.06);
                    hit(pl, src, t, dmg);
                    if (!pl.hasEffect(MobEffects.ABSORPTION)) pl.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, st >= 3 ? 1 : 0, true, false, true));
                    Effects.ring(l, pl.position().add(0, 0.8, 0), 0.9, Effects.dust(rgb, 1f), 14);
                });
            }
            case LEERENSOG -> {
                Vec3 c = t.position();
                snd(a, l, c, SoundEvents.PORTAL_TRIGGER, 0.15f, 1.8f);
                Effects.line(l, m, mid(t), ParticleTypes.REVERSE_PORTAL, 0.3);
                Effects.ring(l, c, 2.6, ParticleTypes.PORTAL, 24);
                for (LivingEntity e : area(o, c, 2.2 + 0.4 * st, t)) {
                    if (e != t) push(e, e.position().add(e.position().subtract(c)), 0.45, 0.12);
                    hit(o, src, e, e == t ? dmg : dmg * 0.5);
                }
            }
            case MONDSCHEIN -> {
                snd(a, l, m, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.8f);
                Effects.line(l, m, mid(t), ParticleTypes.END_ROD, 0.4);
                Vec3 top = t.position().add(0, 3, 0);
                Effects.line(l, top, t.position(), Effects.dust(rgb, 1.3f), 0.25);
                hit(o, src, t, dmg);
                heal(o, 0.5f + 0.5f * st);
            }
            case SPORENWOLKE -> {
                snd(a, l, m, SoundEvents.FUNGUS_BREAK, 0.7f, 1.2f);
                shoot(a, o, t, Effects.dust(rgb, 1.2f), 3, 0.9, 0.7, pl -> {
                    Vec3 c = t.position().add(0, 0.5, 0);
                    Effects.burst(l, c, ParticleTypes.SPORE_BLOSSOM_AIR, 24, 0.9, 0.02);
                    Effects.burst(l, c, Effects.dust(rgb, 1.6f), 16, 0.8, 0);
                    for (LivingEntity e : area(pl, c, 1.8 + 0.3 * st, t)) {
                        effect(pl, e, MobEffects.POISON, 60 + 20 * st, st >= 3 ? 1 : 0);
                        hit(pl, src, e, e == t ? dmg * 0.9 : dmg * 0.4);
                    }
                });
            }
            case PANZERSTOSS -> {
                a.dash(t, 8);
                Tasks.later(6, () -> melee(a, o, t, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.CRIT, 12, 0.3, 0.2);
                    snd(a, l, mid(t), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.5f, 1.2f);
                    hit(pl, src, t, dmg);
                    push(t, pl.position(), 0.6 + 0.1 * st, 0.3);
                }));
            }
            case SCHATTENKRALLE -> {
                a.dash(t, 7);
                Tasks.later(5, () -> melee(a, o, t, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.SWEEP_ATTACK, 1, 0, 0);
                    Effects.burst(l, mid(t), ParticleTypes.SQUID_INK, 8, 0.25, 0.03);
                    snd(a, l, mid(t), SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.6f);
                    boolean weak = t.getHealth() < t.getMaxHealth() * 0.4f;
                    hit(pl, src, t, dmg * (weak ? 1.5 : 1));
                }));
            }
            case MUENZHAGEL -> {
                for (int i = 0; i < 3; i++) Tasks.later(1 + i * 4, () -> {
                    if (o.isRemoved() || !valid(o, t) || a.body == null) return;
                    snd(a, l, a.muzzle(), SoundEvents.CHAIN_PLACE, 0.4f, 1.8f);
                    shoot(a, o, t, Effects.dust(0xFFD34A, 1.1f), 3, 1.4, 0.4, pl -> {
                        Effects.burst(l, mid(t), ParticleTypes.WAX_ON, 5, 0.2, 0.05);
                        hit(pl, src, t, dmg * 0.4);
                    });
                });
            }
            case WOLKENSTOSS -> {
                snd(a, l, m, SoundEvents.WIND_CHARGE_BURST.value(), 0.4f, 1.4f);
                shoot(a, o, t, ParticleTypes.CLOUD, 2, 1.2, 0.2, pl -> {
                    Vec3 c = t.position().add(0, 0.5, 0);
                    Effects.burst(l, c, ParticleTypes.GUST, 1, 0, 0);
                    Effects.burst(l, c, ParticleTypes.CLOUD, 10, 0.5, 0.05);
                    for (LivingEntity e : area(pl, c, 1.8, t)) {
                        hit(pl, src, e, e == t ? dmg : dmg * 0.4);
                        push(e, pl.position(), 0.8 + 0.1 * st, 0.35);
                    }
                });
            }
            case STERNENREGEN -> {
                snd(a, l, m, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.3f, 1.8f);
                Effects.burst(l, m, ParticleTypes.END_ROD, 8, 0.2, 0.06);
                for (int i = 0; i < 2 + st; i++) {
                    int n = i;
                    Tasks.later(4 + i * 4, () -> {
                        if (o.isRemoved() || !valid(o, t)) return;
                        double ang = n * 2.4;
                        Vec3 c = t.position().add(n == 0 ? 0 : Math.cos(ang) * 1.1, 0, n == 0 ? 0 : Math.sin(ang) * 1.1);
                        Effects.line(l, c.add(1.2, 4, 0.6), c, ParticleTypes.END_ROD, 0.5);
                        Effects.burst(l, c.add(0, 0.3, 0), ParticleTypes.FIREWORK, 10, 0.2, 0.08);
                        snd(a, l, c, SoundEvents.AMETHYST_BLOCK_HIT, 0.5f, 1.6f);
                        for (LivingEntity e : area(o, c.add(0, 0.5, 0), 1.6, t)) hit(o, src, e, dmg * 0.42);
                    });
                }
            }
            case FLUTWELLE -> {
                snd(a, l, m, SoundEvents.PLAYER_SPLASH, 0.4f, 1.4f);
                shoot(a, o, t, ParticleTypes.SPLASH, 8, 1.0, 0.1, pl -> {
                    Vec3 c = t.position();
                    Effects.burst(l, c.add(0, 0.4, 0), ParticleTypes.SPLASH, 40, 0.7, 0.1);
                    Effects.burst(l, c.add(0, 0.6, 0), Effects.dust(rgb, 1.2f), 10, 0.5, 0);
                    for (LivingEntity e : area(pl, c, 1.9, t)) {
                        hit(pl, src, e, e == t ? dmg * 0.9 : dmg * 0.4);
                        effect(pl, e, MobEffects.SLOWNESS, 40, 0);
                        push(e, pl.position(), 0.35, 0.15);
                    }
                    heal(pl, 0.5f * st);
                });
            }
            case RUNENBLITZ -> {
                snd(a, l, m, SoundEvents.ENCHANTMENT_TABLE_USE, 0.5f, 1.6f);
                shoot(a, o, t, ParticleTypes.ENCHANTED_HIT, 4, 1.6, 0, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.ENCHANT, 24, 0.4, 0.6);
                    effect(pl, t, MobEffects.GLOWING, 80, 0);
                    hit(pl, src, t, dmg * 1.1);
                });
            }
            case HONIGSCHUSS -> {
                snd(a, l, m, SoundEvents.HONEY_BLOCK_PLACE, 0.6f, 1.4f);
                shoot(a, o, t, Effects.dust(rgb, 1.2f), 3, 1.1, 0.5, pl -> {
                    Effects.burst(l, mid(t), ParticleTypes.FALLING_HONEY, 14, 0.3, 0);
                    effect(pl, t, MobEffects.SLOWNESS, 60 + 10 * st, 2);
                    hit(pl, src, t, dmg * 0.9);
                });
            }
            case MORGENROETE -> {
                Vec3 c = t.position().add(0, 0.5, 0);
                snd(a, l, m, SoundEvents.BEACON_POWER_SELECT, 0.5f, 1.4f);
                Effects.line(l, m, mid(t), ParticleTypes.END_ROD, 0.25);
                for (int i = 1; i <= 3; i++) {
                    int n = i;
                    Tasks.later(i * 3, () -> Effects.ring(l, c.add(0, -0.4, 0), n * (0.7 + 0.15 * st), Effects.dust(rgb, 1.5f), 10 + n * 6));
                }
                for (LivingEntity e : area(o, c, 2.4 + 0.4 * st, t)) {
                    e.igniteForSeconds(2 + st);
                    hit(o, src, e, e == t ? dmg : dmg * 0.6);
                }
                heal(o, 1f + 0.5f * st);
            }
        }
    }

    private static void melee(PetActor a, ServerPlayer o, LivingEntity t, Consumer<ServerPlayer> impact) {
        if (o.isRemoved() || a.body == null || !valid(o, t)) return;
        if (t.distanceToSqr(a.x, a.y, a.z) > 36) return;
        impact.accept(o);
    }

    private static void heal(ServerPlayer o, float n) {
        if (!o.isAlive() || o.getHealth() >= o.getMaxHealth()) return;
        o.heal(n);
        o.level().sendParticles(ParticleTypes.HEART, o.getX(), o.getY() + 1.9, o.getZ(), 1, 0.2, 0.1, 0.2, 0);
    }
}
