package dev.awakened.server.system.skills;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import dev.awakened.server.system.StatEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Schadenshaken der Faehigkeiten: Minderung, Konter, Meisterboni, Blutmal,
 * Dornen und die Ladung der Ultimativen. Eigener Folgeschaden laeuft immer
 * erst im naechsten Tick und ueber Kit (still), nie aus dem Ereignis heraus.
 */
public final class Guard {
    private Guard() {}

    // ---------------------------------------------------------------- Ausgehend

    /** Faktor auf den Schaden einer Faehigkeit. */
    static double outgoing(Cast c, LivingEntity t) {
        double f = 1;
        SkillData d = SkillData.get(c.p);
        Rt rt = Rt.of(c.p);
        if (c.s.path == SkillPath.KLINGE && d.master(SkillPath.KLINGE) && ++rt.bladeHits % 4 == 0) {
            f *= 1.5;
            Kit.burst(c, Kit.mid(t), ParticleTypes.CRIT, 10, 0.3, 0.3);
        }
        if (c.s.path == SkillPath.FROST && t.hasEffect(MobEffects.SLOWNESS) && d.master(SkillPath.FROST)) f *= 1.18;
        if (rt.has("rausch")) f *= 1.12;
        return f;
    }

    /** Nach jedem Treffer einer Faehigkeit. */
    static void dealt(Cast c, LivingEntity t, float dealt) {
        Rt rt = Rt.of(c.p);
        if (c.s.path == SkillPath.BLUT && SkillData.get(c.p).master(SkillPath.BLUT)) Kit.heal(c.p, dealt * 0.05);
        if (t.getUUID().equals(rt.markTarget) && !c.s.id.equals("blutmal")) rt.markStored += dealt * tough(t) * 0.4;
    }

    /** Bosse ueber 1024 Leben teilen jeden Schaden: fuer das Mal zaehlt der ungeteilte Wert. */
    private static double tough(LivingEntity t) {
        Tracked x = Mobs.get(t);
        return x == null ? 1 : Math.max(1, x.tough);
    }

    // ---------------------------------------------------------------- Eingehend

    /** Vom Mixin am Anfang von hurtServer: Minderung, nie unter 45 % des Schadens. */
    public static float modify(LivingEntity victim, DamageSource src, float amount) {
        if (amount <= 0 || !(victim instanceof ServerPlayer p) || !SkillCfg.I.enabled) return amount;
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(src.getEntity() instanceof LivingEntity a) || a == p) return amount;
        try {
            Rt rt = Rt.of(p);
            double f = 1;
            if (a instanceof Mob && SkillData.get(p).master(SkillPath.WAECHTER)) f *= 0.94;
            if (rt.has("wacht")) f *= 0.65;
            if (rt.has("spott")) f *= 0.8;
            if (rt.shards > 0 && rt.has("panzer") && amount >= 2 && p.damageCooldownTime <= 10 && a instanceof Mob m) {
                f *= 0.6;
                rt.shards--;
                Cast c = rt.by("panzer");
                if (c != null && c.ok()) PathFrost.shardBreak(c, m);
            }
            f = Math.max(0.45, f);
            if (rt.has("rausch")) f *= 1.1;
            return (float) (amount * f);
        } catch (Exception e) {
            Awakened.LOG.error("Faehigkeit Minderung", e);
            return amount;
        }
    }

    /** ALLOW_DAMAGE: Konter und Schutz der eigenen Trugbilder. */
    static boolean allow(LivingEntity victim, DamageSource src, float amount) {
        if (victim instanceof Spiegel) {
            Entity a = src.getEntity();
            return !(a instanceof Player) && (a == null || Mobs.ownerTag(a) == null);
        }
        if (!(victim instanceof ServerPlayer p) || amount <= 0) return true;
        Rt rt = Rt.of(p);
        if (!rt.has("konter") || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        if (!(src.getEntity() instanceof LivingEntity a) || !Kit.valid(p, a)) return true;
        if (src.getDirectEntity() != a && !(src.getDirectEntity() instanceof Projectile)) return true;
        Cast c = rt.by("konter");
        rt.end("konter");
        if (c == null || !c.ok()) return true;
        Kit.later(c, 1, () -> PathKlinge.counter(c, a));
        return false;
    }

    /** AFTER_DAMAGE. */
    static void after(LivingEntity e, DamageSource src, float taken) {
        if (taken <= 0 || !SkillCfg.I.enabled) return;
        Entity att = src.getEntity();
        if (att instanceof ServerPlayer p && e != p && Kit.valid(p, e)) {
            Rt rt = Rt.of(p);
            if (Kit.hostile(p, e)) charge(p, Kit.own ? SkillCfg.I.chargeSkillHit : SkillCfg.I.chargeHit);
            if (!Kit.own && !StatEffects.inBonusHit) {
                if (e.getUUID().equals(rt.markTarget)) rt.markStored += taken * tough(e) * 0.4;
                if (src.getDirectEntity() == p && rt.has("rausch")) Kit.heal(p, Math.min(2, taken * 0.06));
            }
        }
        if (e instanceof ServerPlayer p && att instanceof LivingEntity a && a != p && Kit.valid(p, a)) {
            charge(p, Math.min(10, taken * SkillCfg.I.chargeTaken));
            Rt rt = Rt.of(p);
            if (rt.has("dorn")) {
                Cast c = rt.by("dorn");
                if (c != null && c.ok()) Kit.later(c, 1, () -> PathBlut.thorn(c, a, taken));
            }
            if (rt.has("spott")) {
                Cast c = rt.by("spott");
                if (c != null && c.ok()) Kit.later(c, 1, () -> {
                    Kit.phys(c, a, taken * 0.2 + c.dmg(1, "vit", 0.03));
                    Kit.burst(c, Kit.mid(a), ParticleTypes.CRIT, 6, 0.3, 0.1);
                });
            }
        }
    }

    /** Kill-Haken. */
    static void kill(ServerPlayer p, LivingEntity v) {
        if (!SkillCfg.I.enabled || v instanceof Player || !(v instanceof Enemy) && !Mobs.isCustom(v)) return;
        SkillCfg c = SkillCfg.I;
        charge(p, Kit.boss(v) ? c.chargeBoss : Mobs.isCustom(v) && elite(v) ? c.chargeElite : c.chargeKill);
        Rt rt = Rt.of(p);
        if (rt.has("mond")) {
            Cast k = rt.by("mond");
            if (k != null && k.ok() && v.level() == k.l && v.distanceToSqr(p) < 16 * 16) {
                Vec3 at = v.position();
                Kit.later(k, 2, () -> PathBlut.moonBurst(k, at));
            }
        }
    }

    private static boolean elite(LivingEntity v) {
        String id = Mobs.tagValue(v, "fs_id:");
        return id != null && Mobs.SPECS.containsKey(id) && Mobs.SPECS.get(id).elite;
    }

    // ---------------------------------------------------------------- Ladung

    static boolean hasUltimate(ServerPlayer p) {
        for (String id : SkillData.get(p).stages.keySet()) {
            SkillDef s = SkillBook.ALL.get(id);
            if (s != null && s.kind == SkillDef.Kind.ULTIMATIV) return true;
        }
        return false;
    }

    /** Ultimative durch Kaempfen aufladen. */
    static void charge(ServerPlayer p, double n) {
        if (n <= 0 || !hasUltimate(p)) return;
        SkillData d = SkillData.get(p);
        if (d.charge >= 100) return;
        d.charge = Math.min(100, d.charge + n);
        Rt.of(p).chargeShown = dev.awakened.server.core.Tasks.tick;
        if (d.charge >= 100) {
            Msg.title(p, net.minecraft.network.chat.Component.empty(), Msg.t("Ultimative bereit", ChatFormatting.GOLD, ChatFormatting.BOLD), 3, 25, 8);
            Msg.privateSound(p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.5f);
            p.level().sendParticles(Effects.dust(0xFFD24A, 1.2f), p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0);
        }
    }
}
