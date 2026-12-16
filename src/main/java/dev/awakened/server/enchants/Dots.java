package dev.awakened.server.enchants;

import dev.awakened.server.core.Tasks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Schaden ueber Zeit mit eigenem Verhalten: Sporen, Wunden, Welkblueten, Brandspuren. */
final class Dots {
    private Dots() {}

    /** Ziel -> Tick, bis zu dem die Sporen (Wunde, Bluete) laufen; verhindert Stapeln. */
    private static final Map<UUID, Long> SPORES = new HashMap<>(), WOUNDS = new HashMap<>(), BLOOMS = new HashMap<>();

    static void sweep() {
        SPORES.values().removeIf(t -> t < Tasks.tick);
        WOUNDS.values().removeIf(t -> t < Tasks.tick);
        BLOOMS.values().removeIf(t -> t < Tasks.tick);
    }

    private static boolean start(Map<UUID, Long> m, LivingEntity v, int ticks) {
        if (m.getOrDefault(v.getUUID(), 0L) > Tasks.tick) return false;
        m.put(v.getUUID(), Tasks.tick + ticks);
        return true;
    }

    /** Fuer Tests: traegt das Ziel gerade Sporen? */
    static boolean infected(LivingEntity v) { return SPORES.getOrDefault(v.getUUID(), 0L) > Tasks.tick; }

    static void spores(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) { spores(l, p, v, lv, 2); }

    private static void spores(ServerLevel l, ServerPlayer p, LivingEntity v, int lv, int jumps) {
        if (!start(SPORES, v, 65)) return;
        Fx.snd(l, v.position(), SoundEvents.SPORE_BLOSSOM_BREAK, 1f, 0.7f);
        final boolean[] jumped = {false};
        Fx.times(12, 15, 4, i -> {
            if (!v.isAlive() || v.level() != l || p.isRemoved()) return;
            Vec3 c = Fx.mid(v);
            Fx.at(l, ParticleTypes.WARPED_SPORE, c, 14, 0.5, 0.02);
            Fx.at(l, Fx.dust(0x5FBF2A, 1.1f), c, 10, 0.4, 0);
            Combat.zap(l, p, v, 0.4f + 0.3f * lv);
            if (jumped[0] || jumps <= 0 || i < 1) return;
            for (LivingEntity e : Combat.around(l, v.position(), 3, p)) {
                if (e == v || infected(e)) continue;
                jumped[0] = true;
                Vec3 to = Fx.mid(e);
                for (int k = 1; k <= 8; k++) {
                    Vec3 q = c.lerp(to, k / 8.0).add(0, Math.sin(Math.PI * k / 8) * 0.8, 0);
                    Fx.at(l, Fx.dust(0x5FBF2A, 1f), q, 2, 0.05, 0);
                }
                spores(l, p, e, lv, jumps - 1);
                break;
            }
        });
    }

    /** Wunde: je Sekunde Schaden, doppelt, wenn das Ziel sich bewegt hat. Stirbt es, spritzt die Wunde ueber. */
    static void bleed(ServerLevel l, ServerPlayer p, LivingEntity v, Ench key, int seconds, float dmg) { bleed(l, p, v, key, seconds, dmg, true); }

    private static void bleed(ServerLevel l, ServerPlayer p, LivingEntity v, Ench key, int seconds, float dmg, boolean spread) {
        if (!start(WOUNDS, v, seconds * 20)) return;
        Fx.snd(l, v.position(), SoundEvents.HONEY_BLOCK_BREAK, 1f, 0.6f);
        final Vec3[] last = {v.position()};
        Fx.times(20, 20, seconds, i -> {
            if (p.isRemoved() || v.level() != l || !v.isAlive()) return;
            Vec3 now = v.position();
            boolean moved = now.distanceToSqr(last[0]) > 1;
            last[0] = now;
            Fx.at(l, Fx.dust(0xB00000, 1.3f), Fx.mid(v), moved ? 24 : 12, 0.3, 0);
            Fx.at(l, Fx.dust(0x700000, 1.6f), now.add(0, 0.1, 0), 6, 0.3, 0);
            if (moved) Fx.snd(l, now, SoundEvents.HONEY_BLOCK_STEP, 0.7f, 0.6f);
            Combat.zap(l, p, v, moved ? dmg * 2 : dmg);
            // Nur die erste Wunde springt ueber, nicht die uebergesprungene.
            if (!v.isAlive() && spread) {
                LivingEntity e = Combat.nearest(l, now, 3, p, List.of(v));
                if (e == null) return;
                Fx.sphere(l, now.add(0, 0.8, 0), 1.2, Fx.dust(0xB00000, 1.3f), 24);
                bleed(l, p, e, key, 2, dmg, false);
            }
        });
    }

    /** Welkbluete: waechst zwei Sekunden am Ziel und platzt dann. */
    static void bloom(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        if (!start(BLOOMS, v, 44)) return;
        Procs.hit(p, Ench.WITHERING);
        Deko.item(l, p, Ench.WITHERING, Items.WITHER_ROSE, Fx.head(v), 0.3f, 42, d -> {
            d.to(Fx.head(v));
            if (d.age % 10 == 1) d.shape(0.3f + d.age * 0.02f, d.age * 9, 0, 0, 10);
            return v.isAlive();
        });
        Fx.times(10, 10, 3, i -> {
            if (!v.isAlive() || v.level() != l) return;
            Fx.at(l, ParticleTypes.SMOKE, Fx.head(v), 6, 0.2, 0.01);
            Fx.snd(l, v.position(), SoundEvents.CHORUS_FLOWER_GROW, 0.8f, 0.6f + 0.2f * i);
            Combat.zap(l, p, v, 0.3f + 0.1f * lv);
        });
        Tasks.later(40, () -> {
            if (v.isRemoved() || v.level() != l) return;
            Vec3 c = Fx.mid(v);
            Fx.sphere(l, c, 1.8, Fx.dust(0x1A1018, 1.5f), 40);
            Fx.at(l, Fx.item(Items.WITHER_ROSE), c, 20, 0.3, 0.1);
            Fx.snd(l, c, SoundEvents.CHORUS_FLOWER_DEATH, 1.2f, 0.6f);
            for (LivingEntity e : Combat.around(l, c, 2.8, p)) Combat.zap(l, p, e, 1 + 0.8f * lv);
        });
    }

    /** Brandspur ohne Feuerbloecke. */
    static void fire(ServerLevel l, ServerPlayer p, Ench key, Vec3 c, double r, int ticks, float dmg) {
        Zones.add(l, p, key, c, r, ticks, 12, z -> {
            Fx.at(l, ParticleTypes.FLAME, z.pos.add(0, 0.1, 0), 8, r * 0.4, 0.01);
            Fx.at(l, ParticleTypes.LAVA, z.pos.add(0, 0.1, 0), 1, r * 0.3, 0);
            Fx.ring(l, z.pos.add(0, 0.1, 0), r, ParticleTypes.SMALL_FLAME, 10);
        }, (z, e) -> {
            e.igniteForSeconds(1);
            Combat.zap(l, p, e, dmg);
        });
    }
}
