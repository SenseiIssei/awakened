package dev.awakened.server.enchants;

import dev.awakened.server.core.Tasks;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Kugeln, die vom Gegner zum Spieler fliegen. Unterwegs abfangbar: ein anderer
 * Spieler, der hineinlaeuft, bekommt die Wirkung; ein Monster verschluckt sie
 * und heilt sich ein wenig. Dazu die gedeckelte Heilung aller Verzauberungen.
 */
public final class Orbs {
    private Orbs() {}

    private static final int MAX = 48, MAX_AGE = 80;

    private static final class Orb {
        ServerPlayer owner;
        ServerLevel l;
        UUID source;
        Vec3 pos, vel;
        ParticleOptions trail;
        Deko.D show;
        boolean steal;
        Consumer<ServerPlayer> gain;
        int age;
    }

    private static final List<Orb> LIVE = new ArrayList<>();

    /** Heilung durch Verzauberungen, gedeckelt je Sekunde. Liefert, was wirklich ankam. */
    static float heal(ServerPlayer p, float amount) {
        if (amount <= 0 || !p.isAlive()) return 0;
        PState s = PState.of(p);
        if (Tasks.tick - s.healWindow >= 20) {
            s.healWindow = Tasks.tick;
            s.healed = 0;
        }
        float before = p.getHealth();
        float give = (float) Math.min(amount, Math.max(0, EnchantConfig.I.healPerSecond - s.healed));
        if (give <= 0) return 0;
        p.heal(give);
        float got = Math.max(0, p.getHealth() - before);
        s.healed += got;
        if (got > 0) Fx.at(p.level(), ParticleTypes.HEART, p.position().add(0, 1.9, 0), 1, 0.25, 0.01);
        return got;
    }

    /** Kugel losschicken. Ohne freien Platz fuer eine Anzeige fliegt nur der Partikelschweif. */
    static void fly(ServerPlayer p, Ench key, LivingEntity from, Item look, ParticleOptions trail, boolean steal, Consumer<ServerPlayer> gain) {
        fly(p, key, Fx.mid(from), from.getUUID(), look, trail, steal, gain);
    }

    static void fly(ServerPlayer p, Ench key, Vec3 from, UUID source, Item look, ParticleOptions trail, boolean steal, Consumer<ServerPlayer> gain) {
        if (LIVE.size() >= MAX) { gain.accept(p); return; }
        Orb o = new Orb();
        o.owner = p;
        o.l = p.level();
        o.source = source;
        o.pos = from;
        // Erst ein Bogen nach aussen, dann heim.
        o.vel = new Vec3(p.getRandom().nextGaussian() * 0.12, 0.28, p.getRandom().nextGaussian() * 0.12);
        o.trail = trail;
        o.steal = steal;
        o.gain = gain;
        o.show = look == null ? null : Deko.item(o.l, p, key, look, o.pos, 0.4f, MAX_AGE + 5, d -> {
            d.turn(d.age * 20f);
            return LIVE.contains(o);
        });
        LIVE.add(o);
    }

    /** Fliegende Kugeln eines Spielers (fuer Tests). */
    public static int count(UUID id) {
        int n = 0;
        for (Orb o : LIVE) if (o.owner.getUUID().equals(id)) n++;
        return n;
    }

    static void tick() {
        if (LIVE.isEmpty()) return;
        for (Orb o : new ArrayList<>(LIVE)) {
            if (++o.age > MAX_AGE || o.owner.isRemoved() || !o.owner.isAlive() || o.owner.level() != o.l) { LIVE.remove(o); continue; }
            Vec3 to = o.owner.position().add(0, 1, 0).subtract(o.pos);
            double len = to.length();
            double k = Math.min(0.9, 0.04 * o.age);
            Vec3 want = len < 1e-3 ? Vec3.ZERO : to.scale(Math.min(0.85, 0.2 + o.age * 0.02) / len);
            o.vel = o.vel.scale(1 - k).add(want.scale(k));
            o.pos = o.pos.add(o.vel);
            o.l.sendParticles(o.trail, o.pos.x, o.pos.y, o.pos.z, 2, 0.04, 0.04, 0.04, 0);
            if (o.show != null && !o.show.gone()) o.show.to(o.pos);
            ServerPlayer taker = null;
            if (o.age > 5 && o.owner.position().add(0, 1, 0).distanceToSqr(o.pos) < 1.3) taker = o.owner;
            if (taker == null && o.steal && o.age > 5 && o.age % 2 == 0) {
                LivingEntity thief = thief(o);
                if (thief instanceof ServerPlayer q) taker = q;
                else if (thief != null) {
                    thief.heal(1);
                    Fx.at(o.l, ParticleTypes.SCULK_SOUL, Fx.mid(thief), 6, 0.3, 0.02);
                    Fx.snd(o.l, thief.position(), SoundEvents.PLAYER_BURP, 0.7f, 0.6f);
                    LIVE.remove(o);
                    continue;
                }
            }
            if (taker != null) {
                LIVE.remove(o);
                Fx.snd(o.l, o.pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.5f);
                Fx.at(o.l, o.trail, taker.position().add(0, 1, 0), 10, 0.3, 0.02);
                o.gain.accept(taker);
            }
        }
    }

    private static LivingEntity thief(Orb o) {
        AABB box = new AABB(o.pos, o.pos).inflate(0.6);
        for (LivingEntity e : o.l.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && x != o.owner && !x.getUUID().equals(o.source))) {
            if (e instanceof ServerPlayer q) {
                if (!q.isSpectator()) return q;
            } else if (e instanceof Enemy && Combat.foe(o.owner, e)) return e;
        }
        return null;
    }

    static void clear(UUID id) { LIVE.removeIf(o -> id == null || o.owner.getUUID().equals(id)); }
}
