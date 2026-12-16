package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Bogen-Verzauberungen beim Treffer an einem Gegner. */
final class Shots {
    private Shots() {}

    static final Identifier SHRED = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_shred");

    private record Mark(UUID by, long until) {}
    private static final Map<UUID, Mark> MARKS = new HashMap<>();
    /** Abgebohrte Panzerplatten: Ziel -> Ende. */
    private static final Map<UUID, Long> SHREDDED = new HashMap<>();

    // ---------------------------------------------------------------- Schadenshoehe

    /** Durchschlag nimmt die Ruestung weg, bevor dieser Pfeil zaehlt; die Beutemarke macht verwundbar. */
    static float modify(ServerLevel l, ServerPlayer p, LivingEntity v, float a, EnumMap<Ench, Integer> m, boolean fan) {
        int hu = m.getOrDefault(Ench.HUNTER, 0);
        if (hu > 0 && marked(v, p)) a *= (float) (1 + 0.1 * hu);
        int pi = m.getOrDefault(Ench.PIERCING, 0);
        if (pi > 0 && !fan && v.getAttributeValue(Attributes.ARMOR) > 0 && Combat.real(v, l, l.damageSources().generic())) shred(l, p, v, pi);
        return a;
    }

    private static void shred(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        AttributeInstance i = v.getAttribute(Attributes.ARMOR);
        if (i == null) return;
        Procs.hit(p, Ench.PIERCING);
        // Bosse verlieren hoechstens halb so viele Platten.
        double take = Strikes.boss(v) ? lv : 2.0 * lv;
        i.addOrUpdateTransientModifier(new AttributeModifier(SHRED, -take, AttributeModifier.Operation.ADD_VALUE));
        SHREDDED.put(v.getUUID(), Tasks.tick + 120);
        Fx.at(l, Fx.item(Items.IRON_NUGGET), Fx.mid(v), 16, 0.3, 0.12);
        Fx.at(l, ParticleTypes.SCRAPE, Fx.mid(v), 10, 0.3, 0.2);
        Fx.snd(l, v.position(), SoundEvents.ITEM_BREAK, 0.8f, 0.8f);
        Tasks.later(121, () -> {
            if (SHREDDED.getOrDefault(v.getUUID(), 0L) > Tasks.tick) return;
            SHREDDED.remove(v.getUUID());
            i.removeModifier(SHRED);
        });
    }

    // ---------------------------------------------------------------- Beutemarke

    static boolean marked(LivingEntity v, ServerPlayer p) {
        Mark k = MARKS.get(v.getUUID());
        return k != null && k.until > Tasks.tick && k.by.equals(p.getUUID());
    }

    static void mark(ServerLevel l, ServerPlayer p, LivingEntity v) {
        boolean was = marked(v, p);
        MARKS.put(v.getUUID(), new Mark(p.getUUID(), Tasks.tick + 160));
        if (was) return;
        Procs.hit(p, Ench.HUNTER);
        Fx.snd(l, v.position(), SoundEvents.ARROW_HIT_PLAYER, 0.5f, 0.6f);
        Deko.item(l, p, Ench.HUNTER, Items.TARGET, Fx.head(v).add(0, 0.2, 0), 0.4f, 160, d -> {
            d.to(Fx.head(v).add(0, 0.2, 0));
            d.turn(d.age * 6);
            return v.isAlive() && marked(v, p);
        });
    }

    static void sweep() { MARKS.values().removeIf(k -> k.until < Tasks.tick); }

    // ---------------------------------------------------------------- Treffer

    static void hit(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, EnumMap<Ench, Integer> m) {
        for (Map.Entry<Ench, Integer> en : m.entrySet()) {
            try { hit(l, p, v, taken, en.getKey(), en.getValue()); } catch (Exception e) {
                Awakened.LOG.error("Verzauberung " + en.getKey().id, e);
            }
        }
    }

    private static void hit(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, Ench e, int lv) {
        switch (e) {
            case HUNTER -> mark(l, p, v);
            case FROST_ARROWS -> { if (Combat.chance(p, 0.2 + 0.15 * lv)) frost(l, p, v, lv); }
            case POISON_ARROWS -> { if (Combat.chance(p, 0.15 * lv)) cloud(l, p, v, lv); }
            case LIGHTNING_ARROWS -> { if (Combat.chance(p, 0.08 * lv)) rod(l, p, v, lv); }
            case EXPLOSIVE_ARROWS -> { if (Combat.chance(p, 0.05 + 0.1 * lv)) bomb(l, p, v.position(), lv); }
            case DIVINE_LIGHTNING -> { if (Combat.chance(p, 0.1 * lv)) Tasks.later(1, () -> divine(l, p, v, lv)); }
            case GRAPPLE -> { if (Combat.chance(p, 0.3 * lv)) grapple(l, p, v, lv); }
            case BLOOD_ARROW -> {
                if (!Combat.chance(p, 0.04 + 0.04 * lv) || !Combat.ready(p, "blutpfeil", 40)) return;
                Procs.hit(p, Ench.BLOOD_ARROW);
                p.heal(taken * 0.25f);
                Fx.at(l, net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, Fx.mid(v), 8, 0.3, 0.1);
                Fx.at(l, net.minecraft.core.particles.ParticleTypes.HEART, Fx.head(p).add(0, 0.4, 0), 2, 0.3, 0.05);
            }
            case SNARE_ARROW -> {
                if (!Combat.chance(p, 0.08 * lv) || !Combat.ready(p, "fessel", 40)) return;
                Procs.hit(p, Ench.SNARE_ARROW);
                v.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 30 + 10 * lv, 3));
                Fx.at(l, net.minecraft.core.particles.ParticleTypes.ITEM_COBWEB, v.position().add(0, 0.3, 0), 18, 0.4, 0.05);
                Fx.snd(l, v.position(), SoundEvents.CHAIN_PLACE, 1f, 0.8f);
            }
            case CRYSTAL_ARROWS -> { if (Combat.chance(p, 0.2 * lv)) crystal(l, p, v.position().add(0, 0.4, 0), lv); }
            case ROOT_GRIP -> { if (Combat.chance(p, 0.1 + 0.1 * lv)) roots(l, p, v, lv); }
            case PORTAL_ARROW -> { if (Combat.chance(p, 0.1 + 0.1 * lv) && Combat.ready(p, "portal", 40)) portals(l, p, v, taken * 0.15f + 1 + lv); }
            case STAR_BOW -> {
                PState s = PState.of(p);
                Fx.at(l, ParticleTypes.END_ROD, Fx.head(v).add(0, 0.5, 0), 2 + s.get(e), 0.3, 0.01);
                if (s.charged(e, 4)) stars(l, p, v.position(), taken * 0.15f + 1.5f * lv);
            }
            default -> {}
        }
    }

    /** Drei Kristalle wachsen im Ziel und zersplittern nach einer Sekunde. */
    private static void frost(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        Procs.hit(p, Ench.FROST_ARROWS);
        for (int i = 0; i < 3; i++) {
            double w = Math.PI * 2 * i / 3;
            Vec3 off = new Vec3(Math.cos(w) * (v.getBbWidth() * 0.5 + 0.1), v.getBbHeight() * 0.6, Math.sin(w) * (v.getBbWidth() * 0.5 + 0.1));
            Deko.D d = Deko.item(l, p, Ench.FROST_ARROWS, Items.ICE, v.position().add(off), 0.15f, 20, x -> {
                x.to(v.position().add(off));
                return v.isAlive();
            });
            if (d != null) Tasks.later(2, () -> d.shape(0.45f, (float) Math.toDegrees(w), 30, 20, 16));
        }
        Fx.snd(l, v.position(), SoundEvents.GLASS_PLACE, 1f, 1.6f);
        v.setTicksFrozen(Math.min(v.getTicksFrozen() + 60, 200));
        Tasks.later(20, () -> {
            if (v.isRemoved() || v.level() != l) return;
            Vec3 c = Fx.mid(v);
            Fx.at(l, Fx.crack(Blocks.ICE), c, 30, 0.5, 0.1);
            Fx.sphere(l, c, 1.6, ParticleTypes.SNOWFLAKE, 24);
            Fx.snd(l, c, SoundEvents.GLASS_BREAK, 1f, 1.5f);
            for (LivingEntity e : Combat.around(l, c, 2.6, p)) Combat.zap(l, p, e, 0.8f + 0.7f * lv);
        });
    }

    private static void cloud(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        if (Zones.count(p.getUUID(), Ench.POISON_ARROWS) >= 3) return;
        Procs.hit(p, Ench.POISON_ARROWS);
        Fx.snd(l, v.position(), SoundEvents.PUFFER_FISH_BLOW_OUT, 1f, 0.6f);
        Zones.on(l, p, Ench.POISON_ARROWS, v, 2.2, 80, 20, z -> {
            Fx.at(l, Fx.dust(0x6BC23A, 1.6f), z.pos.add(0, 0.8, 0), 14, 0.9, 0);
            Fx.at(l, ParticleTypes.ITEM_SLIME, z.pos.add(0, 0.8, 0), 4, 0.6, 0.01);
        }, (z, e) -> Combat.zap(l, p, e, e == v ? 0.3f + 0.3f * lv : 0.2f + 0.2f * lv));
    }

    /** Blitzableiter: erster Schlag am Ziel, danach Boegen auf alle daneben. */
    private static void rod(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        Procs.hit(p, Ench.LIGHTNING_ARROWS);
        Deko.item(l, p, Ench.LIGHTNING_ARROWS, Items.BREEZE_ROD, Fx.head(v), 0.9f, 36, d -> {
            d.to(Fx.head(v));
            if (d.age % 3 == 0) Fx.at(l, ParticleTypes.ELECTRIC_SPARK, d.pos(), 2, 0.1, 0.05);
            return v.isAlive();
        });
        Fx.times(2, 12, 3, i -> {
            if (v.isRemoved() || !v.isAlive() || v.level() != l) return;
            if (i == 0) {
                Combat.bolt(l, v.position());
                Combat.zap(l, p, v, 2 + lv);
                return;
            }
            Fx.snd(l, v.position(), SoundEvents.TRIDENT_THUNDER, 0.3f, 1.9f);
            for (LivingEntity e : Combat.around(l, v.position(), 4, p)) {
                if (e == v) continue;
                Fx.arc(l, Fx.head(v), Fx.mid(e), 0xBFE8FF);
                Combat.zap(l, p, e, 1 + 0.5f * lv);
            }
            Combat.zap(l, p, v, 1);
        });
    }

    /** Explosion, dann vier Splitterbomben. */
    static void bomb(ServerLevel l, ServerPlayer p, Vec3 c, int lv) {
        Procs.hit(p, Ench.EXPLOSIVE_ARROWS);
        Tasks.later(1, () -> Combat.boom(l, c, 3, 2 + 1.2f * lv, p));
        for (int i = 0; i < 4; i++) {
            double w = Math.PI / 2 * i + p.getRandom().nextDouble();
            Vec3 to = c.add(Math.cos(w) * 2.4, 0.2, Math.sin(w) * 2.4);
            int n = i;
            Fx.times(3, 1, 10, k -> {
                Vec3 q = c.lerp(to, (k + 1) / 10.0).add(0, Math.sin(Math.PI * (k + 1) / 10) * 1.4, 0);
                Fx.at(l, ParticleTypes.SMOKE, q, 2, 0.02, 0);
                Fx.at(l, ParticleTypes.SMALL_FLAME, q, 1, 0.02, 0);
            });
            Tasks.later(14 + 3 * n, () -> { if (!p.isRemoved()) Combat.boom(l, to, 1.6, 0.6f + 0.4f * lv, p); });
        }
    }

    private static void divine(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        if (v.isRemoved() || v.level() != l) return;
        Procs.hit(p, Ench.DIVINE_LIGHTNING);
        LivingEntity from = v;
        List<LivingEntity> hit = new ArrayList<>();
        hit.add(v);
        Combat.bolt(l, v.position());
        Fx.pillar(l, v.position(), 10, ParticleTypes.END_ROD, 0.3);
        Fx.star(l, v.position().add(0, 0.15, 0), 2, 4, Fx.dust(0xFFF0A0, 1.2f), 0.2);
        Combat.zap(l, p, v, 1 + lv);
        for (int i = 0; i < lv + 1; i++) {
            LivingEntity next = Combat.nearest(l, from.position(), 7, p, hit);
            if (next == null) break;
            Fx.arc(l, Fx.mid(from), Fx.mid(next), 0xFFF0A0);
            Fx.pillar(l, next.position(), 5, ParticleTypes.END_ROD, 0.4);
            Combat.bolt(l, next.position());
            Combat.zap(l, p, next, 3 + lv);
            hit.add(next);
            from = next;
        }
    }

    /** Harpune: leichte Ziele fliegen heran und taumeln, bei schweren zieht es den Schuetzen hin. */
    private static void grapple(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        Procs.hit(p, Ench.GRAPPLE);
        Tasks.later(1, () -> {
            if (!v.isAlive() || p.isRemoved() || p.level() != v.level()) return;
            Vec3 d = p.position().subtract(v.position());
            double len = d.length();
            if (len < 2) return;
            Vec3 hand = p.getEyePosition().add(0, -0.4, 0);
            Effects.line(l, hand, Fx.mid(v), Fx.dust(0x9A7B4F, 0.8f), 0.25);
            Effects.line(l, hand, Fx.mid(v), ParticleTypes.CRIT, 0.6);
            Fx.snd(l, v.position(), SoundEvents.TRIPWIRE_DETACH, 1f, 0.8f);
            double f = 1 - Math.min(1, Strikes.kbResist(v));
            if (f < 0.25 || Strikes.boss(v)) {
                double power = Math.min(0.5 + 0.35 * lv, 0.12 * len);
                Strikes.launch(p, d.scale(-power / len).add(0, 0.3, 0));
                Fx.snd(l, p.position(), SoundEvents.TRIDENT_RIPTIDE_1, 0.6f, 1.4f);
                return;
            }
            double power = Math.min(0.5 + 0.4 * lv, 0.15 * len) * f;
            Strikes.move(v, d.scale(power / len).add(0, 0.25 * f, 0));
            Tasks.later(10, () -> Hold.bind(p, v, Hold.Style.DAZE, 10 + 5 * lv, null));
        });
    }

    /** Kristallmine: wartet bis zu fuenf Sekunden auf einen Gegner. */
    static void crystal(ServerLevel l, ServerPlayer p, Vec3 c, int lv) {
        if (Zones.count(p.getUUID(), Ench.CRYSTAL_ARROWS) >= 4) return;
        Procs.hit(p, Ench.CRYSTAL_ARROWS);
        Fx.snd(l, c, SoundEvents.AMETHYST_CLUSTER_PLACE, 1.2f, 1.2f);
        final boolean[] done = {false};
        for (int i = 0; i < 2; i++) {
            Deko.D d = Deko.item(l, p, Ench.CRYSTAL_ARROWS, Items.AMETHYST_CLUSTER, c, 0.2f, 102, x -> !done[0]);
            int k = i;
            if (d != null) Tasks.later(2, () -> d.shape(1f, 90 * k + 20, 0, 12 - 24 * k, 12));
        }
        Runnable burst = () -> {
            if (done[0] || p.isRemoved()) return;
            done[0] = true;
            Fx.at(l, Fx.item(Items.AMETHYST_SHARD), c.add(0, 0.5, 0), 40, 0.3, 0.25);
            Fx.sphere(l, c.add(0, 0.5, 0), 2.2, Fx.dust(0xC77DFF, 1.2f), 40);
            Fx.snd(l, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4f, 0.9f);
            for (LivingEntity e : Combat.around(l, c, 2.8, p)) Combat.zap(l, p, e, 1.5f + 1.2f * lv);
        };
        Zones.Z z = Zones.add(l, p, Ench.CRYSTAL_ARROWS, c, 1.7, 100, 5,
                q -> Fx.at(l, ParticleTypes.WITCH, c.add(0, 0.5, 0), 2, 0.3, 0),
                (q, e) -> { if (q.age >= 20) burst.run(); if (done[0]) q.age = q.life; });
        z.end = q -> burst.run();
    }

    private static void roots(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        if (Hold.bind(p, v, Hold.Style.ROOT, 20 + 10 * lv, h -> Fx.snd(l, h.at, SoundEvents.ROOTS_BREAK, 1f, 1f)) <= 0) return;
        Procs.hit(p, Ench.ROOT_GRIP);
        Vec3 c = v.position();
        for (int i = 0; i < 3; i++) {
            double w = Math.PI * 2 * i / 3;
            Vec3 q = c.add(Math.cos(w) * 0.8, 0.3, Math.sin(w) * 0.8);
            Deko.D d = Deko.block(l, p, Ench.ROOT_GRIP, Blocks.MANGROVE_ROOTS.defaultBlockState(), q, 0.5f, 60, x -> Hold.held(v));
            if (d != null) d.shape(0.6f, i * 40, 25, 10, 6);
        }
        Tasks.later(2, () -> {
            for (LivingEntity e : Combat.around(l, c, 3 + 0.5 * lv, p)) {
                if (e == v) continue;
                Effects.line(l, c.add(0, 0.3, 0), e.position().add(0, 0.3, 0), Fx.crack(Blocks.MOSS_BLOCK), 0.3);
                Combat.zap(l, p, e, 0.5f + 0.5f * lv);
                if (Strikes.boss(e)) continue;
                Vec3 to = c.subtract(e.position());
                if (to.lengthSqr() > 1) Strikes.move(e, to.normalize().scale(0.45 * (1 - Math.min(1, Strikes.kbResist(e)))));
            }
        });
    }

    /** Drei Portale um das Ziel, aus jedem schiesst ein Pfeil nach innen. */
    private static void portals(ServerLevel l, ServerPlayer p, LivingEntity v, float each) {
        Procs.hit(p, Ench.PORTAL_ARROW);
        for (int i = 0; i < 3; i++) {
            double w = Math.PI * 2 * i / 3 + p.getRandom().nextDouble();
            Vec3 at = Fx.mid(v).add(Math.cos(w) * 3, 1.6, Math.sin(w) * 3);
            int n = i;
            Fx.times(2, 3, 6, k -> {
                Vec3 in = Fx.mid(v).subtract(at).normalize();
                Vec3 side = new Vec3(-in.z, 0, in.x).normalize();
                for (int q = 0; q < 12; q++) {
                    double a = Math.PI * 2 * q / 12;
                    Vec3 r = at.add(side.scale(Math.cos(a) * 0.6)).add(0, Math.sin(a) * 0.6, 0);
                    l.sendParticles(Fx.dust(0x9B40FF, 1f), r.x, r.y, r.z, 1, 0, 0, 0, 0);
                }
                Fx.at(l, ParticleTypes.PORTAL, at, 6, 0.2, 0.2);
            });
            Tasks.later(10 + 5 * n, () -> {
                if (!v.isAlive() || v.level() != l) return;
                Fx.snd(l, at, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.6f);
                Fx.snd(l, at, SoundEvents.ARROW_SHOOT, 0.7f, 1.3f);
                Deko.D d = Deko.item(l, p, Ench.PORTAL_ARROW, Items.SPECTRAL_ARROW, at, 0.9f, 6, x -> {
                    x.to(at.lerp(Fx.mid(v), Math.min(1, x.age / 4.0)));
                    return true;
                });
                if (d != null) d.shape(0.9f, (float) Math.toDegrees(-w), 0, 45, 0);
                Tasks.later(4, () -> {
                    Effects.line(l, at, Fx.mid(v), Fx.dust(0xC890FF, 0.7f), 0.3);
                    Fx.snd(l, v.position(), SoundEvents.ARROW_HIT, 0.8f, 1.2f);
                    Combat.zap(l, p, v, each);
                });
            });
        }
    }

    /** Sternbild am Himmel: fuenf Sterne, verbunden, dann fallen sie der Reihe nach. */
    private static void stars(ServerLevel l, ServerPlayer p, Vec3 c, float each) {
        Procs.hit(p, Ench.STAR_BOW);
        List<Vec3> sky = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            double w = Math.PI * 2 * i / 5 + p.getRandom().nextDouble() * 0.5;
            sky.add(c.add(Math.cos(w) * 2.6, 6 + p.getRandom().nextDouble() * 1.5, Math.sin(w) * 2.6));
        }
        Fx.snd(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 1.6f);
        Fx.times(1, 4, 3, i -> {
            for (int k = 0; k < 5; k++) {
                Effects.line(l, sky.get(k), sky.get((k + 2) % 5), Fx.dust(0xBFD8FF, 0.7f), 0.35);
                Fx.at(l, ParticleTypes.END_ROD, sky.get(k), 2, 0.05, 0);
            }
        });
        for (int i = 0; i < 5; i++) {
            Vec3 from = sky.get(i), to = new Vec3(from.x, c.y, from.z).lerp(c, 0.4);
            Deko.D d = Deko.item(l, p, Ench.STAR_BOW, Items.NETHER_STAR, from, 0.7f, 22 + 4 * i, x -> true);
            int at = 14 + 4 * i;
            Fx.times(at, 1, 6, k -> {
                Vec3 q = from.lerp(to, (k + 1) / 6.0);
                if (d != null) d.to(q);
                Fx.at(l, ParticleTypes.FIREWORK, q, 3, 0.05, 0.02);
                if (k < 5) return;
                if (d != null) d.end();
                if (p.isRemoved()) return;
                Fx.sphere(l, to.add(0, 0.4, 0), 1.2, Fx.dust(0xDCE8FF, 1.2f), 20);
                Fx.flash(l, to.add(0, 0.4, 0), 0xDCE8FF);
                Fx.snd(l, to, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.5f);
                for (LivingEntity e : Combat.around(l, to, 2.4, p)) Combat.zap(l, p, e, each * 0.5f);
            });
        }
    }
}
