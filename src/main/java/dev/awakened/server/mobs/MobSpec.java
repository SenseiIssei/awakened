package dev.awakened.server.mobs;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Bauplan eines eigenen Mobs: Vanilla-Typ plus Name, Werte, Groesse,
 * Ausruestung und Faehigkeiten. Werte werden mit der Rangstaerke skaliert.
 */
public final class MobSpec {
    public final String id;
    public EntityType<? extends Mob> type;
    public String name;
    public double health = 20, damage = 3, speed = 0.25, scale = 1.0, armor = 0, knockbackRes = 0, follow = 40;
    public boolean boss;
    public boolean elite;
    public String barColor = "RED";
    public int xp = 10;
    public int phases = 1;
    /** Ausruestung setzen (Mob, Rang-Ordinal). */
    public BiConsumer<Mob, Integer> gear = (m, r) -> {};
    /** Faehigkeiten pro Rang-Ordinal. */
    public Function<Integer, List<Ability>> abilities = r -> new ArrayList<>();
    /** Wird nach dem Spawnen aufgerufen (Effekte, Tags, Varianten). */
    public BiConsumer<Mob, Integer> after = (m, r) -> {};
    public java.util.function.Predicate<Player> hostileTo = p -> true;

    public MobSpec(String id, EntityType<? extends Mob> type, String name) {
        this.id = id;
        this.type = type;
        this.name = name;
    }

    public MobSpec hp(double h) { health = h; return this; }
    public MobSpec dmg(double d) { damage = d; return this; }
    public MobSpec spd(double s) { speed = s; return this; }
    public MobSpec size(double s) { scale = s; return this; }
    public MobSpec arm(double a) { armor = a; return this; }
    public MobSpec kb(double k) { knockbackRes = k; return this; }
    public MobSpec xp(int x) { xp = x; return this; }
    public MobSpec boss(String color, int phases) { boss = true; barColor = color; this.phases = phases; knockbackRes = Math.max(knockbackRes, 0.8); return this; }
    public MobSpec elite() { elite = true; return this; }
    public MobSpec gear(BiConsumer<Mob, Integer> g) { gear = g; return this; }
    public MobSpec abilities(Function<Integer, List<Ability>> a) { abilities = a; return this; }
    public MobSpec after(BiConsumer<Mob, Integer> a) { after = a; return this; }
}
