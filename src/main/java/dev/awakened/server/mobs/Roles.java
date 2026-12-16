package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Tasks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rollen in Gruppen: erscheinen mehrere Gegner zugleich, uebernimmt manchmal
 * einer davon eine Aufgabe. Kennung fs_role:<Name>.
 */
public final class Roles {
    private Roles() {}

    public enum Role {
        TANK("Tank", "⛉"), HEILER("Heiler", "✚"), SCHUETZE("Scharfschütze", "◎"), BESCHWOERER("Beschwörer", "✪"), ANTREIBER("Antreiber", "⚑");

        public final String title, icon;
        Role(String title, String icon) { this.title = title; this.icon = icon; }
    }

    /** Laufender Zustand einer Rolle. */
    static final class State {
        final Role role;
        long next = -1, since = -1;
        float from;
        LivingEntity foe;
        Tracked ally;
        Vec3 aim;
        State(Role role) { this.role = role; }
    }

    /** Neue Gegner dieses Ticks je Instanz. */
    private static final Map<String, List<Tracked>> BORN = new HashMap<>();

    public static Role of(Tracked t) { return t.mem.get("role") instanceof State s ? s.role : null; }

    static void init() {
        Mobs.DAMAGE.add((t, d) -> {
            if (of(t) == Role.TANK) return d;
            return t.mem.get("tank") instanceof Cover c && c.mob.isAlive() && t.age < c.until && c.mob.distanceToSqr(t.mob) < 64 ? d * 0.55f : d;
        });
    }

    private record Cover(Mob mob, long until) {}

    /** Am Ende des Durchlaufs: Gruppen dieses Ticks bekommen vielleicht eine Rolle. */
    static void groups() {
        if (BORN.isEmpty()) return;
        for (List<Tracked> g : BORN.values()) {
            int n = g.size();
            if (n < 3) continue;
            RandomSource r = g.get(0).level().getRandom();
            g.removeIf(t -> !t.mob.isAlive() || t.spec.elite || t.mob.isNoAi() || Tiers.state(t) != null || of(t) != null);
            if (g.isEmpty() || r.nextDouble() > Math.min(0.5, 0.15 + 0.035 * n)) continue;
            give(g.remove(r.nextInt(g.size())), Role.values()[r.nextInt(Role.values().length)]);
            if (n >= 8 && !g.isEmpty() && r.nextDouble() < 0.4) give(g.remove(r.nextInt(g.size())), Role.values()[r.nextInt(Role.values().length)]);
        }
        BORN.clear();
    }

    private static void birth(Tracked t) {
        String had = Mobs.tagValue(t.mob, "fs_role:");
        if (had != null) {
            try { t.mem.put("role", new State(Role.valueOf(had))); } catch (Exception ignored) {}
            return;
        }
        if (!Cfg.I.gates.tiers || Tiers.plain(t)) return;
        BORN.computeIfAbsent(String.valueOf(Mobs.tagValue(t.mob, "fs_inst:")), k -> new ArrayList<>()).add(t);
    }

    /** Diesem Gegner eine Rolle geben. */
    public static void give(Tracked t, Role role) {
        t.mob.addTag("fs_role:" + role.name());
        t.mem.put("role", new State(role));
        switch (role) {
            case TANK -> {
                Tiers.strengthen(t, 1.7, 1);
                AttributeInstance s = t.mob.getAttribute(Attributes.SCALE), k = t.mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                if (s != null) s.setBaseValue(s.getBaseValue() * 1.18);
                if (k != null) k.setBaseValue(1);
            }
            case HEILER, SCHUETZE, BESCHWOERER -> { if (t.mem.get("fight") instanceof Moves.Fight f) f.keep(8, 15); }
            default -> {}
        }
        Tiers.rename(t);
        Effects.burst(t.level(), t.mob.position().add(0, 1, 0), ParticleTypes.HAPPY_VILLAGER, 8, 0.4, 0);
    }

    static void tick(Tracked t) {
        if (t.age == 2) birth(t);
        if (!(t.mem.get("role") instanceof State s) || Hits.stunned(t)) return;
        try {
            switch (s.role) {
                case TANK -> tank(t);
                case HEILER -> heal(t, s);
                case SCHUETZE -> shoot(t, s);
                case BESCHWOERER -> summon(t, s);
                case ANTREIBER -> drive(t);
            }
        } catch (Exception e) { Awakened.LOG.error("Rolle von " + t.spec.id, e); }
    }

    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    /** Nimmt den anderen im Umkreis fast die Haelfte des Schadens ab. Gegenmittel: zuerst ihn, oder weglocken. */
    private static void tank(Tracked t) {
        if (t.age % 10 != 0) return;
        int n = 0;
        for (Tracked o : Hits.allies(t, 8)) {
            if (o.spec.boss || of(o) == Role.TANK) continue;
            o.mem.put("tank", new Cover(t.mob, o.age + 14));
            if (n++ < 4 && t.age % 20 == 0) Effects.line(t.level(), mid(t.mob), mid(o.mob), Effects.dust(0x80A0C0, 0.8f), 0.8);
        }
        if (t.age % 20 == 0) Hits.circle(t.level(), t.mob.position(), 1.6, ParticleTypes.CRIT);
    }

    /** Zaubert Heilung auf den Schwaechsten. Gegenmittel: ihn dabei treffen. */
    private static void heal(Tracked t, State s) {
        if (s.since < 0) {
            if (t.age < s.next || t.age % 5 != 0) return;
            Tracked best = null;
            for (Tracked o : Hits.allies(t, 12)) if (!o.spec.boss && o.hpFrac() < 0.9 && (best == null || o.hpFrac() < best.hpFrac())) best = o;
            if (best == null) return;
            s.ally = best;
            s.since = t.age;
            s.from = t.mob.getHealth();
            Effects.sound(t.level(), t.mob, SoundEvents.EVOKER_PREPARE_WOLOLO, 0.9f, 1.5f);
        }
        long k = t.age - s.since;
        t.mob.getNavigation().stop();
        if (k % 3 == 0) Effects.line(t.level(), mid(t.mob), mid(s.ally.mob), Effects.dust(0x60FF90, 0.9f), 0.6);
        if (!s.ally.mob.isAlive() || t.mob.getHealth() < s.from) {
            if (t.mob.getHealth() < s.from) Effects.sound(t.level(), t.mob, SoundEvents.FIRE_EXTINGUISH, 0.8f, 1.4f);
            s.since = -1;
            s.next = t.age + 70;
            return;
        }
        if (k < 34) return;
        Tiers.mend(s.ally, 0.2);
        Effects.sound(t.level(), s.ally.mob, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.8f);
        s.since = -1;
        s.next = t.age + 100;
    }

    /** Zielt sichtbar und schiesst. Gegenmittel: Sichtlinie brechen oder im letzten Augenblick ausweichen. */
    private static void shoot(Tracked t, State s) {
        if (s.since < 0) {
            if (t.age < s.next) return;
            ServerPlayer p = Hits.nearest(t, 28);
            if (p == null || p.distanceTo(t.mob) < 4 || !t.mob.hasLineOfSight(p)) { s.next = t.age + 10; return; }
            s.foe = p;
            s.since = t.age;
            Effects.sound(t.level(), t.mob, SoundEvents.CROSSBOW_LOADING_START.value(), 1.2f, 0.8f);
        }
        long k = t.age - s.since;
        if (!Hits.prey(s.foe) || s.foe.level() != t.level()) { s.since = -1; s.next = t.age + 30; return; }
        if (k < 26) s.aim = mid(s.foe);
        Vec3 from = mid(t.mob), d = s.aim.subtract(from);
        if (d.lengthSqr() < 0.01) d = new Vec3(0, 0, 1);
        Vec3 dir = d.normalize(), end = Hits.ray(t.level(), from, dir, Math.min(30, d.length() + 4));
        t.mob.getNavigation().stop();
        Moves.face(t, Hits.flat(from, s.aim));
        if (k % 2 == 0) Effects.line(t.level(), from, end, Effects.dust(k < 26 ? 0xFF6060 : 0xFFFFFF, 0.6f), 0.7);
        if (k < 34) return;
        Effects.sound(t.level(), t.mob, SoundEvents.CROSSBOW_SHOOT, 1.4f, 0.7f);
        Effects.line(t.level(), from, end, ParticleTypes.CRIT, 0.3);
        double len = end.distanceTo(from);
        for (LivingEntity e : Hits.round(t, from.add(dir.scale(len / 2)).subtract(0, 1.5, 0), len / 2 + 1, 4)) {
            Vec3 q = mid(e);
            double along = q.subtract(from).dot(dir);
            if (along > 0 && along < len + 0.5 && from.add(dir.scale(along)).distanceToSqr(q) < 0.8) Hits.hit(t, e, 1.4);
        }
        s.since = -1;
        s.next = t.age + 80;
    }

    /** Ruft Nachschub. Gegenmittel: waehrend des Rituals 6 % Leben nehmen. */
    private static void summon(Tracked t, State s) {
        if (s.since < 0) {
            if (s.next < 0) s.next = t.age + 60;
            if (t.age < s.next || t.age % 5 != 0) return;
            if (Hits.nearest(t, 20) == null || Hits.minions(t, null) >= 3) { s.next = t.age + 40; return; }
            s.since = t.age;
            s.from = t.mob.getHealth();
            Effects.sound(t.level(), t.mob, SoundEvents.EVOKER_PREPARE_SUMMON, 1.2f, 0.9f);
        }
        long k = t.age - s.since;
        t.mob.getNavigation().stop();
        if (k % 4 == 0) Hits.circle(t.level(), t.mob.position(), 2.2, ParticleTypes.SOUL_FIRE_FLAME);
        if (s.from - t.mob.getHealth() >= t.mob.getMaxHealth() * 0.06) {
            Hits.stun(t, 24);
            s.since = -1;
            s.next = t.age + 160;
            return;
        }
        if (k < 46) return;
        for (int i = 0; i < 2; i++) Hits.call(t, t.spec.id, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 120.0 * i - 60).scale(2)), 0.35);
        s.since = -1;
        s.next = t.age + 260;
    }

    /** Macht die anderen schneller und staerker. Gegenmittel: zuerst ihn. */
    private static void drive(Tracked t) {
        if (t.age % 40 != 0) return;
        for (Tracked o : Hits.allies(t, 9)) {
            if (o.spec.boss) continue;
            o.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, false, false));
            o.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 0, false, false));
            Effects.burst(t.level(), mid(o.mob), ParticleTypes.ANGRY_VILLAGER, 1, 0.3, 0);
        }
        for (int i = 0; i < 3; i++) { double r = 3 + i * 3; Tasks.later(1 + i * 3, () -> { if (t.mob.isAlive()) Hits.circle(t.level(), t.mob.position(), r, Effects.dust(0xFFA040, 1.1f)); }); }
        Effects.sound(t.level(), t.mob, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), 0.5f, 1.2f);
    }
}
