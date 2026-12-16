package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.Combat;
import dev.awakened.server.system.StatEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Kampf der Ausruestung. modify() laeuft am Anfang von hurtServer (Mixin),
 * after() nach dem Schaden. Eigener Schaden laeuft nur ueber hurt(): dort sind
 * busy (hier) und das Gegenstueck der Verzauberungen gesetzt, die Quelle hat
 * den Spieler nicht als direkte Entity. Nichts davon loest weitere Treffer,
 * Krits oder Verzauberungen aus.
 */
public final class GearCombat {
    private GearCombat() {}

    static boolean busy;

    static boolean melee(DamageSource src) {
        return src.is(DamageTypes.PLAYER_ATTACK) || src.is(DamageTypes.SPEAR) || src.is(DamageTypes.MACE_SMASH);
    }

    // ---------------------------------------------------------------- Schadenshoehe

    public static float modify(LivingEntity victim, DamageSource src, float amount) {
        if (amount <= 0 || !(victim.level() instanceof ServerLevel)) return amount;
        try {
            float a = amount;
            if (!busy && src.getEntity() instanceof ServerPlayer p && p != victim && !(victim instanceof Player) && !StatEffects.inBonusHit) {
                a = outgoing(p, victim, src, a);
            }
            if (victim instanceof ServerPlayer vp) a = incoming(vp, src, a);
            return Math.max(0, a);
        } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Schaden", e);
            return amount;
        }
    }

    /** Waffe hinter einem Treffer: Haupthand, Bogen des Pfeils oder geworfener Dreizack. */
    private static GearItem weapon(ServerPlayer p, DamageSource src) {
        Entity direct = src.getDirectEntity();
        if (direct == p) return Loadout.of(p).main();
        if (direct instanceof AbstractArrow ar && ar.getWeaponItem() != null) return GearData.read(ar.getWeaponItem());
        return null;
    }

    private static float outgoing(ServerPlayer p, LivingEntity v, DamageSource src, float a) {
        Entity direct = src.getDirectEntity();
        boolean melee = direct == p && melee(src);
        boolean ranged = direct instanceof AbstractArrow ar && ar.getWeaponItem() != null;
        if (!melee && !ranged) return a;
        Loadout lo = Loadout.of(p);
        GearItem w = weapon(p, src);
        if (w == null && !lo.any()) return a;

        double base = a;
        if (ranged && w != null && w.def().type.bow()) base *= Balance.arrow(w);
        GearState st = GearState.of(p);
        double m = 1 + lo.stat(Affix.WUCHT);
        if (ranged) m += lo.stat(Affix.FERNE);
        if (Moves.elite(v)) m += lo.stat(Affix.JAGD);
        if (st.buffUntil > Tasks.tick) m += st.buffDamage;
        if (w != null) {
            m += WeaponFx.bonus(p, st, w, v, ranged);
            if (w.def().fx.bonus != null) m += w.def().fx.bonus.of(p, st, v, ranged);
        }
        m += SetFx.bonus(p, st, lo, v, ranged);
        for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().bonus != null) m += x.fx().bonus.of(p, st, v, ranged) * (x.pow() < 3 ? x.pow() : 1);
        if (melee && spam(p)) {
            m += 0.5 * lo.swing();
            if (w != null) base *= w.def().type.spam();
        }
        if (st.nextHitUntil > Tasks.tick && melee) m += st.nextHitBonus;
        double crit = lo.stat(Affix.PRAEZISION);
        if (crit > 0 && p.getRandom().nextDouble() < crit) {
            m *= 1.4 + lo.stat(Affix.KRITWUCHT) * 0.5;
            Vec3 at = Moves.mid(v);
            p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.3);
        }
        return (float) (base * Math.min(Balance.MAX_DAMAGE, m));
    }

    /** Gilt gerade "kein Aufladen" (Dungeon)? */
    static boolean spam(ServerPlayer p) {
        return Cfg.I.gates.spamAttacks && p.level().dimension() == dev.awakened.server.core.Instances.DUNGEON;
    }

    /** Schaden in Gates je Rang: F leicht, SSS hart. */
    static float gateTaken(ServerPlayer p) {
        if (p.level().dimension() != dev.awakened.server.core.Instances.DUNGEON) return 1;
        var i = dev.awakened.server.dungeon.Dungeons.of(p);
        double[] f = Cfg.I.gates.damageTaken;
        if (i == null || f == null || f.length <= i.rank.ordinal()) return 1;
        return (float) f[i.rank.ordinal()];
    }

    /** Bosse und Zwischenbosse treffen nach Rang abgestuft. */
    static float bossTaken(ServerPlayer p, DamageSource src) {
        var t = dev.awakened.server.mobs.Mobs.get(src.getEntity());
        if (t == null || !t.spec.boss && !t.spec.elite || p.level().dimension() != dev.awakened.server.core.Instances.DUNGEON) return 1;
        double[] f = t.spec.boss ? Cfg.I.gates.bossDamage : Cfg.I.gates.eliteDamage;
        return f == null || f.length <= t.rank.ordinal() ? 1 : (float) f[t.rank.ordinal()];
    }

    private static float incoming(ServerPlayer p, DamageSource src, float a) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || p.isCreative() || p.isSpectator()) return a;
        a *= gateTaken(p) * bossTaken(p, src);
        Loadout lo = Loadout.of(p);
        if (!lo.any()) return a;
        GearState st = GearState.of(p);
        if (src.is(DamageTypeTags.IS_FALL)) {
            if (lo.set("sternentreiber") >= 2) a *= 0.4f;
            double lens = lo.relic("schwerelinse");
            if (lens > 0) a *= (float) (1 - Math.min(0.6, 0.4 * lens));
            return a;
        }
        double dr = lo.stat(Affix.HAERTE) + SetFx.reduction(st, lo) + Relics.reduction(p, lo);
        for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().reduce != null) dr += x.fx().reduce.of(p, st);
        GearItem held = lo.main();
        if (held != null && held.def().fx.reduce != null) dr += held.def().fx.reduce.of(p, st);
        a *= (float) (1 - Math.min(Balance.MAX_REDUCTION, dr));
        // Ladungen nur fuer Treffer, die auch ankommen (nicht in der Schadenspause, nicht geblockt).
        if (src.getEntity() != null && src.getEntity() != p && p.damageCooldownTime <= 10 && !p.isBlocking()) {
            a = SetFx.absorb(p, st, lo, src, a);
            a = Relics.absorb(p, st, lo, a);
            for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().absorb != null) a = x.fx().absorb.of(Moves.Ctx.of(p, x.pow()), st, src, a);
        }
        return a;
    }

    // ---------------------------------------------------------------- Abwehr

    /** false = Geschoss ganz abwehren (Duenenruf). */
    public static boolean allow(LivingEntity v, DamageSource src, float amount) {
        if (busy || !(v instanceof ServerPlayer p) || !src.is(DamageTypeTags.IS_PROJECTILE)) return true;
        try { return !SetFx.deflect(p, src); } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Abwehr", e);
            return true;
        }
    }

    // ---------------------------------------------------------------- Nach dem Schaden

    public static void after(LivingEntity v, DamageSource src, float base, float taken, boolean blocked) {
        if (busy || StatEffects.inBonusHit || !(v.level() instanceof ServerLevel)) return;
        try {
            if (taken > 0 && src.getEntity() instanceof ServerPlayer p && p != v && Moves.valid(p, v)) { var tr = dev.awakened.server.mobs.Mobs.get(v); dealt(p, v, src, tr == null ? taken : (float) (taken * tr.tough)); }
            if (v instanceof ServerPlayer vp && src.getEntity() instanceof LivingEntity att && att != vp) {
                if (blocked) WeaponFx.blocked(vp, att);
                else if (taken > 0) received(vp, att, src, taken);
                GearAnime.reflect(vp, att, base, blocked);
            }
        } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Treffer", e);
        }
    }

    private static void dealt(ServerPlayer p, LivingEntity v, DamageSource src, float taken) {
        Entity direct = src.getDirectEntity();
        boolean melee = direct == p && melee(src);
        boolean ranged = direct instanceof AbstractArrow ar && ar.getWeaponItem() != null;
        if (!melee && !ranged) return;
        Loadout lo = Loadout.of(p);
        GearItem w = weapon(p, src);
        if (w == null && !lo.any()) return;
        GearState st = GearState.of(p);

        double leech = lo.stat(Affix.LEBENSRAUB);
        if (w != null && w.def().id.equals("kelchdolch")) leech += 0.02;
        if (st.buffUntil > Tasks.tick) leech += st.buffLeech;
        if (leech > 0) heal(p, taken * Math.min(0.12, leech));
        if (v.getUUID().equals(st.marked)) st.markedDamage += taken;

        // Ein Rundumhieb trifft mehrere, ausgeloest wird nur einmal je Takt.
        if (st.lastHitTick == Tasks.tick) return;
        long gap = Tasks.tick - st.lastHitTick;
        st.lastHitTick = Tasks.tick;
        // Schnelle Schlagfolgen (Dungeon) zaehlen hoechstens alle 8 Takte als neuer Hieb in Folge.
        if (!v.getUUID().equals(st.lastTarget) || gap >= 60) st.streak = 0;
        else if (st.ready("streak", 8)) st.streak++;
        st.lastTarget = v.getUUID();
        st.swings++;
        st.tempo = Fx.tempo(gap);
        st.lastFight = Tasks.tick;
        if (melee && st.nextHitUntil > Tasks.tick) { st.nextHitUntil = 0; st.nextHitBonus = 0; }
        if (w != null) {
            WeaponFx.hit(p, st, w, v, taken, ranged);
            if (w.def().fx.hit != null) w.def().fx.hit.run(new Fx.Hit(Moves.Ctx.of(p, w.power()), st, lo, v, taken, ranged, st.tempo));
        }
        for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().hit != null) x.fx().hit.run(new Fx.Hit(Moves.Ctx.of(p, x.pow()), st, lo, v, taken, ranged, st.tempo));
        SetFx.hit(p, st, lo, v, taken, ranged, gap);
        if (melee) Relics.hit(p, st, lo, v, taken);
    }

    private static void received(ServerPlayer p, LivingEntity att, DamageSource src, float taken) {
        Loadout lo = Loadout.of(p);
        if (!lo.any()) return;
        GearState st = GearState.of(p);
        st.lastHurtTick = Tasks.tick;
        st.lastFight = Tasks.tick;
        GearItem w = lo.main();
        if (w != null && w.def().fx.hurt != null) w.def().fx.hurt.run(Moves.Ctx.of(p, w.power()), st, att, taken);
        for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().hurt != null) x.fx().hurt.run(Moves.Ctx.of(p, x.pow()), st, att, taken);
        double th = lo.stat(Affix.DORNEN);
        if (th > 0 && src.getDirectEntity() == att && Moves.valid(p, att)) Tasks.later(1, () -> hurt(p, att, th));
        SetFx.hurt(p, st, lo, att, taken);
    }

    /** Hooks.KILL: auch durch eigenen Zusatzschaden, dann aber ohne neue Flaechen. */
    public static void kill(ServerPlayer p, LivingEntity v, DamageSource src) {
        if (v instanceof Player || !(v.level() instanceof ServerLevel)) return;
        // Siege von Schatten und Waechtern zaehlen nicht fuer die Waffe ihres Besitzers.
        if (src.getEntity() != null && src.getEntity() != p) return;
        try {
            Loadout lo = Loadout.of(p);
            if (!lo.any()) return;
            GearState st = GearState.of(p);
            boolean quiet = busy || src.getDirectEntity() == null;
            GearItem w = weapon(p, src);
            if (w == null) w = lo.main();
            if (w != null) {
                WeaponFx.kill(p, st, w, v, quiet);
                if (w.def().fx.kill != null) w.def().fx.kill.run(Moves.Ctx.of(p, w.power()), st, v, quiet);
            }
            for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().kill != null) x.fx().kill.run(Moves.Ctx.of(p, x.pow()), st, v, quiet);
            SetFx.kill(p, st, lo, v, quiet);
            Relics.kill(p, lo, v);
        } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Sieg", e);
        }
    }

    // ---------------------------------------------------------------- Bausteine

    /** Zusatzschaden ohne Rueckstoss und ohne weitere Ausloeser. Trifft nur gueltige Ziele. */
    static void hurt(ServerPlayer p, LivingEntity e, double dmg) {
        if (dmg <= 0 || p.isRemoved() || !Moves.valid(p, e)) return;
        ServerLevel l = p.level();
        boolean was = busy;
        busy = true;
        Vec3 vel = e.getDeltaMovement();
        try {
            Combat.hurtQuiet(l, e, l.damageSources().source(DamageTypes.INDIRECT_MAGIC, null, p), (float) dmg);
        } finally {
            busy = was;
        }
        if (e.isAlive()) e.setDeltaMovement(vel);
    }

    /** Heilung aus Ausruestung, gedeckelt auf 5 % des Lebens je Sekunde (mindestens 1,5). */
    static void heal(ServerPlayer p, double amount) {
        if (amount <= 0 || !p.isAlive() || p.getHealth() >= p.getMaxHealth()) return;
        GearState st = GearState.of(p);
        double cap = Math.max(1.5, p.getMaxHealth() * 0.05);
        st.healPool = Math.min(cap, st.healPool + cap * Math.max(0, Tasks.tick - st.healTick) / 20.0);
        st.healTick = Tasks.tick;
        double x = Math.min(amount, st.healPool);
        if (x < 0.02) return;
        st.healPool -= x;
        p.heal((float) x);
    }

    /** Wird eine Waffe dieses Stapels gerade zum Blocken benutzt? */
    static GearItem shield(ServerPlayer p) {
        ItemStack s = p.getUseItem();
        GearItem g = GearData.read(s);
        if (g != null && g.def().type == GearType.SCHILD) return g;
        return null;
    }

    static boolean systemOn() { return Cfg.I.system.enabled; }

    static void ping(ServerPlayer p) { Moves.sound(p.level(), p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.6f); }
}
