package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import dev.awakened.server.system.StatEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Verteiler der Kampf-Verzauberungen. modify() laeuft am Anfang von
 * LivingEntity.hurtServer (Mixin) und aendert die Schadenshoehe, after() nach
 * dem Schaden (AFTER_DAMAGE), allow() entscheidet in ALLOW_DAMAGE. Die
 * Wirkungen stehen in Melee, Shots, Aegis und Strikes. Eigener Zusatzschaden
 * laeuft mit busy = true, damit nichts rekursiv ausloest, und trifft nie
 * Spieler, Dorfbewohner, gezaehmte Tiere, Wesen oder Helfer.
 */
public final class Combat {
    private Combat() {}

    static boolean busy;

    /** Abklingzeiten: "uuid:name" -> Tick, ab dem wieder frei. */
    private static final Map<String, Long> COOLDOWN = new HashMap<>();

    // ---------------------------------------------------------------- Chancen

    static boolean chance(LivingEntity e, double p) {
        return e.getRandom().nextDouble() < p * EnchantConfig.I.procMultiplier;
    }

    static boolean ready(Entity e, String key, int ticks) {
        String k = e.getUUID() + ":" + key;
        Long until = COOLDOWN.get(k);
        if (until != null && until > Tasks.tick) return false;
        COOLDOWN.put(k, Tasks.tick + ticks);
        return true;
    }

    /** Ist die Abklingzeit vorbei? (ohne sie neu zu setzen) */
    static boolean free(Entity e, String key) {
        Long until = COOLDOWN.get(e.getUUID() + ":" + key);
        return until == null || until <= Tasks.tick;
    }

    /**
     * Schadensquellen fuer Zusatzschaden: verursacht vom Spieler, aber ohne ihn
     * als direkte Entity. Sonst zaehlt das System jeden Flaechentreffer als
     * Nahkampf, wuerfelt Krits darauf, und die loesen wieder Verzauberungen aus.
     */
    static DamageSource magic(ServerLevel l, ServerPlayer p) {
        return l.damageSources().source(DamageTypes.INDIRECT_MAGIC, null, p);
    }

    static DamageSource thorns(ServerLevel l, ServerPlayer p) {
        return l.damageSources().source(DamageTypes.THORNS, null, p);
    }

    /** Nahkampf: normaler Schlag, Speer und Schlag des Streitkolbens. */
    private static boolean melee(DamageSource src) {
        return src.is(DamageTypes.PLAYER_ATTACK) || src.is(DamageTypes.SPEAR) || src.is(DamageTypes.MACE_SMASH);
    }

    static boolean active() {
        return Cfg.I.enchants.enabled;
    }

    // ---------------------------------------------------------------- Schadenshoehe

    public static float modify(LivingEntity victim, DamageSource src, float amount) {
        if (busy || !active() || amount <= 0 || !(victim.level() instanceof ServerLevel l)) return amount;
        try {
            Entity att = src.getEntity();
            Entity direct = src.getDirectEntity();
            float a = amount;

            if (att instanceof ServerPlayer p && p != victim && foe(p, victim)) {
                if (!StatEffects.inBonusHit) {
                    if (direct == p && melee(src)) {
                        EnumMap<Ench, Integer> m = EData.held(p.getMainHandItem());
                        a = Strikes.berserk(p, m.isEmpty() ? a : Melee.modify(l, p, victim, a, m));
                    } else if (direct instanceof AbstractArrow arrow && arrow.getWeaponItem() != null) {
                        EnumMap<Ench, Integer> m = EData.held(arrow.getWeaponItem());
                        a = Strikes.berserk(p, m.isEmpty() ? a : Shots.modify(l, p, victim, a, m, arrow.entityTags().contains(Arrows.FAN)));
                    }
                }
                a = Hold.stash(victim, a);
            }
            if (att instanceof LivingEntity && direct == att && Hold.disarmed(att)) a *= 0.5f;
            if (victim instanceof ServerPlayer vp) a = Aegis.protect(l, vp, src, a);
            return Math.max(0, a);
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Schaden", e);
            return amount;
        }
    }

    /** Wird dieser Treffer ueberhaupt zaehlen? (keine Schadenspause, nicht unverwundbar) */
    static boolean real(LivingEntity v, ServerLevel l, DamageSource src) {
        return v.isAlive() && v.damageCooldownTime <= 10 && !v.isInvulnerableTo(l, src);
    }

    // ---------------------------------------------------------------- Ausweichen

    /** false = Schaden ganz abbrechen. */
    public static boolean allow(LivingEntity victim, DamageSource src, float amount) {
        if (busy || !active()) return true;
        try {
            Entity att = src.getEntity();
            if (att != null && att != victim && Hold.misses(att, src.getDirectEntity())) {
                if (victim.level() instanceof ServerLevel l && Tasks.tick % 5 == 0) Fx.at(l, ParticleTypes.POOF, Fx.mid(victim), 3, 0.3, 0.01);
                return false;
            }
            return !(victim instanceof ServerPlayer vp) || Aegis.allow(vp, src, amount);
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Ausweichen", e);
            return true;
        }
    }

    // ---------------------------------------------------------------- Nach dem Schaden

    public static void after(LivingEntity victim, DamageSource src, float base, float taken, boolean blocked) {
        if (busy || !active() || taken <= 0 || !(victim.level() instanceof ServerLevel l)) return;
        try {
            Entity att = src.getEntity();
            Entity direct = src.getDirectEntity();
            // Der Krit-Nachschlag des Systems zaehlt nicht als eigener Hieb.
            if (att instanceof ServerPlayer p && p != victim && !StatEffects.inBonusHit && foe(p, victim)) {
                boolean full = victim.getHealth() + taken >= victim.getMaxHealth() - 0.01f;
                // Schadensminderung sehr zaeher Mobs herausrechnen, sie greift beim Zusatzschaden noch einmal.
                Tracked t = Mobs.get(victim);
                float dealt = t != null && t.tough > 1 ? (float) (taken * t.tough) : taken;
                Melee.record(victim, p, dealt);
                if (direct == p && melee(src)) {
                    EnumMap<Ench, Integer> m = EData.held(p.getMainHandItem());
                    Melee.worn(l, p, victim, dealt);
                    if (!m.isEmpty()) Melee.hit(l, p, victim, dealt, full, m);
                } else if (direct instanceof AbstractArrow arrow && arrow.getWeaponItem() != null && !arrow.entityTags().contains(Arrows.FAN)) {
                    EnumMap<Ench, Integer> m = EData.held(arrow.getWeaponItem());
                    int mark = m.getOrDefault(Ench.MARKSMAN, 0);
                    if (mark > 0 && arrow.getY() >= victim.getY() + victim.getBbHeight() * 0.72) {
                        Procs.hit(p, Ench.MARKSMAN);
                        zap(l, p, victim, dealt * (mark == 1 ? 0.25f : mark == 2 ? 0.4f : 0.6f));
                        Fx.at(l, ParticleTypes.CRIT, Fx.head(victim), 10, 0.2, 0.2);
                    }
                    if (!m.isEmpty()) Shots.hit(l, p, victim, dealt, m);
                }
            }
            // Blinkpfeil wirkt auf jedes Ziel, er schadet niemandem zusaetzlich.
            if (att instanceof ServerPlayer p && p != victim && direct instanceof AbstractArrow arrow) Arrows.hitEntity(arrow, victim, p);
            if (victim instanceof ServerPlayer vp && att instanceof LivingEntity a && a != vp) Aegis.hurt(l, vp, a, taken, direct == att);
            if (victim instanceof ServerPlayer vp && att instanceof LivingEntity a && a != vp && direct == att) {
                int keep = EData.held(vp.getMainHandItem()).getOrDefault(Ench.KEEPAWAY, 0);
                if (keep > 0 && chance(vp, 0.06 + 0.06 * keep) && ready(vp, "abstand", 40)) {
                    Procs.hit(vp, Ench.KEEPAWAY);
                    Vec3 d = a.position().subtract(vp.position()).multiply(1, 0, 1).normalize().scale(1.4 + 0.3 * keep);
                    a.setDeltaMovement(d.x, 0.45, d.z);
                    a.needsSync = true;
                    Fx.at(l, ParticleTypes.GUST, Fx.mid(a), 1, 0, 0);
                    Fx.snd(l, vp.position(), SoundEvents.WIND_CHARGE_BURST.value(), 0.8f, 1.2f);
                }
            }
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Treffer", e);
        }
    }

    /** Vom Mixin: `victim` hat einen Nahkampfangriff mit dem Schild abgefangen. */
    public static void blocked(LivingEntity victim, LivingEntity attacker) {
        if (!active() || busy || !(victim instanceof ServerPlayer vp)) return;
        try { Aegis.blocked(vp, attacker); } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Schild", e);
        }
    }

    // ---------------------------------------------------------------- Kills

    public static void kill(ServerPlayer p, LivingEntity v, DamageSource src) {
        if (!active() || !(v.level() instanceof ServerLevel l)) return;
        EnumMap<Ench, Integer> m = EData.held(p.getMainHandItem());
        Strikes.kill(l, p, v, src, m, busy);
        if (!busy && src.getDirectEntity() instanceof AbstractArrow arrow) Arrows.hitEntity(arrow, v, p);
    }

    // ---------------------------------------------------------------- Bausteine

    /** Sichtbarer Blitz ohne Feuer und ohne eigenen Schaden. */
    static void bolt(ServerLevel l, Vec3 at) {
        LightningBolt b = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.setVisualOnly(true);
        b.snapTo(at.x, at.y, at.z, 0, 0);
        l.addFreshEntity(b);
    }

    /** Explosion ohne Blockschaden: nur Partikel, Sound, Schaden und Rueckstoss fuer Gegner des Besitzers. */
    static void boom(ServerLevel l, Vec3 c, double radius, float dmg, ServerPlayer owner) {
        l.sendParticles(radius > 2 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.5, c.z, 30, radius * 0.3, 0.5, radius * 0.3, 0.08);
        Fx.snd(l, c, SoundEvents.GENERIC_EXPLODE.value(), radius > 2 ? 1.2f : 0.6f, radius > 2 ? 1f : 1.6f);
        for (LivingEntity e : around(l, c, radius, owner)) {
            double d = Math.sqrt(e.distanceToSqr(c));
            float f = (float) Math.max(0.3, 1 - d / (radius + 1));
            hurt(l, e, l.damageSources().explosion(null, owner), dmg * f, true);
            Strikes.push(e, c, 0.8 * f, 0.35);
        }
    }

    /** Ist an dieser Stelle Platz (kein fester Block)? */
    static boolean open(ServerLevel l, Vec3 v) {
        BlockPos q = BlockPos.containing(v);
        return l.getBlockState(q).getCollisionShape(l, q).isEmpty();
    }

    /** Gegner dieses Spielers: nie Spieler, Dorfbewohner, gezaehmte Tiere, Wesen, Schatten, Waechter oder Deko. */
    static boolean foe(ServerPlayer owner, Entity e) {
        if (e instanceof ServerPlayer q && q != owner && dev.awakened.server.core.Hooks.duelFoe.test(owner, q)) return true;
        if (!(e instanceof LivingEntity) || e == owner || e instanceof Player || e instanceof ArmorStand
                || e instanceof Mannequin || e instanceof AbstractVillager) return false;
        if (e instanceof OwnableEntity o && o.getOwnerReference() != null) return false;
        return !friend(e) && !owner.isAlliedTo(e);
    }

    /** Lebende Gegner des Besitzers im Umkreis. */
    static List<LivingEntity> around(ServerLevel l, Vec3 c, double r, ServerPlayer owner) {
        AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        return l.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e.distanceToSqr(c) <= r * r && foe(owner, e));
    }

    /** Naechster Gegner, der nicht in `not` steht. */
    static LivingEntity nearest(ServerLevel l, Vec3 c, double r, ServerPlayer owner, List<LivingEntity> not) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : around(l, c, r, owner)) {
            if (not.contains(e)) continue;
            double d = e.distanceToSqr(c);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    /** Diener (Golem, Schatten) und alle Wesen der Begleiter. */
    private static boolean friend(Entity e) {
        Set<String> tags = e.entityTags();
        if (tags.isEmpty()) return false;
        return tags.contains("fs_pet") || tags.contains("fs_shadow") || tags.contains(Summons.TAG) || Mobs.ownerTag(e) != null;
    }

    /** Zusatzschaden ohne Rekursion und ohne die Unverwundbarkeits-Pause des Ziels zu blockieren. */
    static void hurt(ServerLevel l, LivingEntity t, DamageSource s, float amt, boolean noKnockback) {
        if (amt <= 0 || !t.isAlive() || t.level() != l) return;
        boolean was = busy;
        busy = true;
        int cd = t.damageCooldownTime;
        int inv = t.getInvulnerableTime();
        Vec3 vel = t.getDeltaMovement();
        try {
            t.damageCooldownTime = 0;
            t.setInvulnerableTime(0);
            t.hurtServer(l, s, amt);
        } finally {
            busy = was;
            if (t.isAlive()) {
                t.damageCooldownTime = cd;
                t.setInvulnerableTime(inv);
                if (noKnockback) {
                    t.setDeltaMovement(vel);
                    t.needsSync = true;
                }
            }
        }
    }

    /** Zusatzschaden einer Verzauberung an einem Gegner: magisch, ohne Rueckstoss. */
    static void zap(ServerLevel l, ServerPlayer p, LivingEntity t, float amt) {
        if (p.isRemoved() || !foe(p, t)) return;
        hurt(l, t, magic(l, p), amt, true);
    }

    /** Zusatzschaden fuer andere Module (Begleiter): wie hurt, ohne Verzauberungen auszuloesen. */
    public static void hurtQuiet(ServerLevel l, LivingEntity t, DamageSource s, float amt) { hurt(l, t, s, amt, false); }

    static void sweep() { COOLDOWN.values().removeIf(t -> t <= Tasks.tick); }

    public static void forget(UUID id) {
        PState.forget(id);
        Orbs.clear(id);
        Zones.clear(id);
        Deko.clear(id);
        Melee.forget(id);
        COOLDOWN.keySet().removeIf(k -> k.startsWith(id.toString()));
    }
}
