package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Fesseln, Einfrieren, Blenden und Entwaffnen. Alles ueber fluechtige
 * Attribut-Modifier (werden nie gespeichert), nie ueber NoAi. Kein Dauerstun:
 * nach jeder Fessel ist das Ziel eine Weile immun, Elite-Gegner werden
 * kuerzer, Bosse hoechstens ein Viertel so lang gehalten.
 */
public final class Hold {
    private Hold() {}

    public enum Style { CHAIN, ROOT, ICE, TIME, DAZE }

    private static final Identifier MOD = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_hold");
    private static final int MAX_TICKS = 60;

    static final class H {
        final LivingEntity e;
        final ServerPlayer by;
        final Style style;
        final long until;
        final Vec3 at;
        final Consumer<H> end;
        boolean stash;
        float saved;

        private H(LivingEntity e, ServerPlayer by, Style style, long until, Consumer<H> end) {
            this.e = e;
            this.by = by;
            this.style = style;
            this.until = until;
            this.at = e.position();
            this.end = end;
        }
    }

    private static final Map<UUID, H> LIVE = new HashMap<>();
    /** Bis zu diesem Tick laesst sich das Ziel nicht wieder halten. */
    private static final Map<UUID, Long> IMMUNE = new HashMap<>();
    private static final Map<UUID, Long> DISARMED = new HashMap<>();

    // ---------------------------------------------------------------- Anfangen

    /** Haelt das Ziel; liefert die wirkliche Dauer in Ticks (0 = immun oder nicht erlaubt). */
    static int bind(ServerPlayer p, LivingEntity v, Style style, int ticks, Consumer<H> end) {
        if (!Combat.foe(p, v) || !v.isAlive() || LIVE.containsKey(v.getUUID())) return 0;
        Long im = IMMUNE.get(v.getUUID());
        if (im != null && im > Tasks.tick) return 0;
        int t = Math.min(MAX_TICKS, ticks);
        boolean boss = Strikes.boss(v);
        if (boss) t = (int) (t * Math.max(0, Math.min(0.25, EnchantConfig.I.bossHoldFactor)));
        else if (Strikes.giant(v)) t = (int) (t * 0.6);
        if (t <= 0) return 0;
        H h = new H(v, p, style, Tasks.tick + t, end);
        LIVE.put(v.getUUID(), h);
        long pause = boss ? Math.max(200, 20L * EnchantConfig.I.bossHoldCooldownSeconds) : Strikes.giant(v) ? 120 : Math.max(60, t * 2L);
        IMMUNE.put(v.getUUID(), Tasks.tick + t + pause);
        speed(v, style == Style.DAZE ? -0.5 : -1);
        if (v instanceof Mob m) {
            m.getNavigation().stop();
            if (style == Style.DAZE && !boss) m.setTarget(null);
        }
        start(h);
        return t;
    }

    /** Waffe aus der Hand schlagen: Nahkampfschaden halbiert. Danach fuenf (Boss zehn) Sekunden Pause. */
    static boolean disarm(LivingEntity v, int ticks) {
        Long old = DISARMED.get(v.getUUID());
        boolean boss = Strikes.boss(v);
        if (old != null && old + (boss ? 200 : 100) > Tasks.tick) return false;
        DISARMED.put(v.getUUID(), Tasks.tick + (boss ? ticks / 4 : ticks));
        return true;
    }

    private static void speed(LivingEntity v, double k) {
        put(v, Attributes.MOVEMENT_SPEED, k);
        put(v, Attributes.FLYING_SPEED, k);
        put(v, Attributes.JUMP_STRENGTH, k);
    }

    private static void put(LivingEntity v, Holder<Attribute> a, double k) {
        AttributeInstance i = v.getAttribute(a);
        if (i == null) return;
        if (k < 0) i.addOrUpdateTransientModifier(new AttributeModifier(MOD, k, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else i.removeModifier(MOD);
    }

    // ---------------------------------------------------------------- Abfragen

    /** Wird gerade gehalten, gefroren oder geblendet (Fesseln fuer Tests sichtbar). */
    public static boolean held(Entity e) { return e != null && LIVE.containsKey(e.getUUID()); }

    public static Style style(Entity e) {
        H h = e == null ? null : LIVE.get(e.getUUID());
        return h == null ? null : h.style;
    }

    public static boolean disarmed(Entity e) {
        if (DISARMED.isEmpty() || e == null) return false;
        Long t = DISARMED.get(e.getUUID());
        return t != null && t > Tasks.tick;
    }

    /** Gestauter Schaden (Zeitriss, Stundenbruch). */
    public static float stashed(Entity e) {
        H h = e == null ? null : LIVE.get(e.getUUID());
        return h == null ? 0 : h.saved;
    }

    /** Geht ein Angriff dieses Wesens gerade ins Leere? */
    static boolean misses(Entity attacker, Entity direct) {
        if (LIVE.isEmpty() || attacker == null) return false;
        H h = LIVE.get(attacker.getUUID());
        if (h == null) return false;
        return switch (h.style) {
            case ICE, TIME -> true;
            case DAZE -> direct == attacker;
            default -> false;
        };
    }

    static H get(Entity e) { return LIVE.get(e.getUUID()); }

    /** Schaden eines Spielers an einem Ziel in der Zeitfalle: aufheben statt treffen. */
    static float stash(LivingEntity v, float amount) {
        if (LIVE.isEmpty()) return amount;
        H h = LIVE.get(v.getUUID());
        if (h == null || !h.stash) return amount;
        // Wie Vanilla: waehrend der Schadenspause zaehlt kein weiterer Treffer.
        if (v.damageCooldownTime <= 10) {
            h.saved += amount;
            if (v.level() instanceof ServerLevel l) {
                Fx.at(l, ParticleTypes.ENCHANTED_HIT, Fx.mid(v), 8, 0.4, 0.1);
                Fx.snd(l, v.position(), SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 0.6f + Math.min(1.2f, h.saved * 0.03f));
            }
        }
        return 0;
    }

    /** Zeitfalle: friert ein, staut Schaden und gibt ihn am Ende auf einmal ab. */
    static int timeStop(ServerPlayer p, LivingEntity v, int ticks, float factor) {
        int t = bind(p, v, Style.TIME, ticks, h -> {
            if (!h.e.isAlive() || h.saved <= 0 || p.isRemoved() || !(h.e.level() instanceof ServerLevel l)) return;
            Vec3 c = Fx.mid(h.e);
            Fx.sphere(l, c, 1.4, ParticleTypes.REVERSE_PORTAL, 40);
            Fx.flash(l, c, 0xFFE9A0);
            Fx.snd(l, c, SoundEvents.GLASS_BREAK, 1.2f, 0.6f);
            Combat.hurt(l, h.e, Combat.thorns(l, p), h.saved * factor, true);
        });
        if (t > 0) LIVE.get(v.getUUID()).stash = true;
        return t;
    }

    // ---------------------------------------------------------------- Takt

    static void tick() {
        if (Tasks.tick % 200 == 0) {
            IMMUNE.values().removeIf(t -> t < Tasks.tick);
            DISARMED.values().removeIf(t -> t + 200 < Tasks.tick);
        }
        if (LIVE.isEmpty()) return;
        for (H h : new ArrayList<>(LIVE.values())) {
            LivingEntity e = h.e;
            if (e.isRemoved() || !e.isAlive()) { drop(h); continue; }
            if (h.until <= Tasks.tick || !Combat.active()) {
                drop(h);
                try { if (h.end != null) h.end.accept(h); } catch (Exception ex) { Awakened.LOG.error("Fessel", ex); }
                continue;
            }
            if (h.style != Style.DAZE) {
                Vec3 v = e.getDeltaMovement();
                e.setDeltaMovement(0, Math.min(0, v.y), 0);
                e.needsSync = true;
            }
            if (Tasks.tick % 4 == 0 && e.level() instanceof ServerLevel l) look(l, h);
        }
    }

    private static void drop(H h) {
        LIVE.remove(h.e.getUUID());
        speed(h.e, 0);
    }

    static void clear() {
        for (H h : new ArrayList<>(LIVE.values())) drop(h);
        IMMUNE.clear();
        DISARMED.clear();
    }

    private static void start(H h) {
        if (!(h.e.level() instanceof ServerLevel l)) return;
        Vec3 c = h.e.position();
        switch (h.style) {
            case CHAIN -> Fx.snd(l, c, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
            case ROOT -> Fx.snd(l, c, SoundEvents.ROOTS_BREAK, 1.4f, 0.6f);
            case ICE -> Fx.snd(l, c, SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.7f);
            case TIME -> Fx.snd(l, c, SoundEvents.BELL_RESONATE, 1f, 1.6f);
            case DAZE -> Fx.snd(l, c, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8f, 1.6f);
        }
    }

    private static void look(ServerLevel l, H h) {
        LivingEntity e = h.e;
        Vec3 c = e.position(), m = Fx.mid(e);
        double r = 0.9 + e.getBbWidth() * 0.6;
        switch (h.style) {
            case CHAIN -> {
                for (int i = 0; i < 4; i++) {
                    double w = Math.PI / 4 + Math.PI / 2 * i;
                    Effects.line(l, m, c.add(Math.cos(w) * r, 0.1, Math.sin(w) * r), Fx.dust(0x9FD8FF, 0.8f), 0.18);
                }
                Fx.at(l, ParticleTypes.SNOWFLAKE, m, 3, 0.3, 0.01);
            }
            case ROOT -> {
                Fx.helix(l, c, r * 0.7, e.getBbHeight(), Fx.crack(Blocks.ROOTED_DIRT), 12, Tasks.tick * 0.2);
                Fx.at(l, Fx.dust(0x4E7A2A, 1f), c.add(0, 0.2, 0), 6, 0.4, 0);
            }
            case ICE -> {
                Fx.at(l, Fx.crack(Blocks.BLUE_ICE), m, 6, 0.4, 0);
                Fx.ring(l, c.add(0, 0.15, 0), r, ParticleTypes.SNOWFLAKE, 10);
            }
            case TIME -> {
                Fx.ring(l, Fx.head(e), 0.6, Fx.dust(0xFFE08A, 0.8f), 12);
                Effects.line(l, Fx.head(e), Fx.head(e).add(Math.cos(Tasks.tick * 0.3) * 0.5, 0, Math.sin(Tasks.tick * 0.3) * 0.5), Fx.dust(0x5A3B00, 0.8f), 0.12);
                Fx.at(l, ParticleTypes.REVERSE_PORTAL, m, 4, 0.4, 0.01);
            }
            case DAZE -> Fx.ring(l, Fx.head(e).add(0, Math.sin(Tasks.tick * 0.3) * 0.1, 0), 0.45, ParticleTypes.WAX_OFF, 5);
        }
    }
}
