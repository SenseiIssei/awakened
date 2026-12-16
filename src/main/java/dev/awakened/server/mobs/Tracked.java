package dev.awakened.server.mobs;

import dev.awakened.server.core.Rank;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ein lebender eigener Mob mit seinem Zustand (Phase, Abklingzeiten, Lebensbalken). */
public final class Tracked {
    public final Mob mob;
    public final MobSpec spec;
    public final Rank rank;
    public final List<Ability> abilities;
    public ServerBossEvent bar;
    public int phase = 1;
    /** Faktor, um den Schaden geteilt wird (Leben ueber 1024). */
    public double tough = 1;
    public long age;
    private final Map<String, Long> cd = new HashMap<>();
    /** Freie Ablage fuer Faehigkeiten (z. B. Schild aktiv). */
    public final Map<String, Object> mem = new HashMap<>();

    Tracked(Mob mob, MobSpec spec, Rank rank, List<Ability> abilities) {
        this.mob = mob;
        this.spec = spec;
        this.rank = rank;
        this.abilities = abilities;
    }

    public ServerLevel level() { return (ServerLevel) mob.level(); }

    public LivingEntity target() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() ? t : null;
    }

    public ServerPlayer targetPlayer() {
        return target() instanceof ServerPlayer p && !p.isSpectator() && !p.isCreative() ? p : null;
    }

    /** true, wenn die Abklingzeit `key` vorbei ist; setzt sie dann neu. */
    public boolean ready(String key, int ticks) {
        long now = age;
        Long until = cd.get(key);
        if (until != null && until > now) return false;
        cd.put(key, now + ticks);
        return true;
    }

    public void delay(String key, int ticks) { cd.put(key, age + ticks); }

    public float hpFrac() { return mob.getHealth() / Math.max(1f, mob.getMaxHealth()); }

    /** Staerke-Faktor fuer Faehigkeiten (Schaden skaliert mit dem Rang). */
    public double power() { return rank.power; }
}
