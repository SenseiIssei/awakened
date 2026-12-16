package dev.awakened.server.pets;

import dev.awakened.server.Awakened;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.EnumMap;
import java.util.Map;

/** Passive Boni: nicht gespeicherte (transiente) Modifier awakened:pet_*. */
final class PetBuffs {
    private PetBuffs() {}

    private record Target(Holder<Attribute> attr, AttributeModifier.Operation op, double sign, double cap) {}

    private static final Map<Species.Stat, Target> MAP = new EnumMap<>(Species.Stat.class);
    static {
        var add = AttributeModifier.Operation.ADD_VALUE;
        var mul = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        MAP.put(Species.Stat.LEBEN, new Target(Attributes.MAX_HEALTH, add, 1, 12));
        MAP.put(Species.Stat.RUESTUNG, new Target(Attributes.ARMOR, add, 1, 8));
        MAP.put(Species.Stat.HAERTE, new Target(Attributes.ARMOR_TOUGHNESS, add, 1, 4));
        MAP.put(Species.Stat.TEMPO, new Target(Attributes.MOVEMENT_SPEED, mul, 1, 0.2));
        MAP.put(Species.Stat.SCHADEN, new Target(Attributes.ATTACK_DAMAGE, add, 1, 8));
        MAP.put(Species.Stat.GLUECK, new Target(Attributes.LUCK, add, 1, 6));
        MAP.put(Species.Stat.SPRUNG, new Target(Attributes.JUMP_STRENGTH, mul, 1, 0.3));
        MAP.put(Species.Stat.FALL, new Target(Attributes.SAFE_FALL_DISTANCE, add, 1, 12));
        MAP.put(Species.Stat.BERGBAU, new Target(Attributes.BLOCK_BREAK_SPEED, mul, 1, 0.3));
        MAP.put(Species.Stat.ANGRIFFSTEMPO, new Target(Attributes.ATTACK_SPEED, mul, 1, 0.2));
        MAP.put(Species.Stat.BRAND, new Target(Attributes.BURNING_TIME, mul, -1, 0.8));
        MAP.put(Species.Stat.STAND, new Target(Attributes.KNOCKBACK_RESISTANCE, add, 1, 0.4));
        MAP.put(Species.Stat.SCHWIMMEN, new Target(Attributes.WATER_MOVEMENT_EFFICIENCY, add, 1, 0.8));
        MAP.put(Species.Stat.ATEM, new Target(Attributes.OXYGEN_BONUS, add, 1, 6));
        MAP.put(Species.Stat.SCHLEICHEN, new Target(Attributes.SNEAKING_SPEED, add, 1, 0.4));
        MAP.put(Species.Stat.REICHWEITE, new Target(Attributes.BLOCK_INTERACTION_RANGE, add, 1, 1.5));
    }

    private static Identifier id(Species.Stat s) {
        return Identifier.fromNamespaceAndPath(Awakened.ID, "pet_" + s.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static final Map<Species.Stat, Identifier> IDS = new EnumMap<>(Species.Stat.class);
    static { for (Species.Stat s : Species.Stat.values()) IDS.put(s, id(s)); }

    static double value(Species.Buff b, PetData.Pet p) {
        double v = b.value(p.level, p.stage) * PetCfg.I.fight.buffFactor;
        return Math.max(0, Math.min(MAP.get(b.stat()).cap, v));
    }

    /** Boni dieses Wesens setzen, alle anderen entfernen. pet = null entfernt alles. */
    static void apply(ServerPlayer p, PetData.Pet pet) {
        for (Species.Stat s : Species.Stat.values()) {
            Target t = MAP.get(s);
            double v = 0;
            if (pet != null) for (Species.Buff b : pet.sp().buffs) if (b.stat() == s) v += value(b, pet);
            set(p, t, IDS.get(s), v * t.sign);
        }
        if (p.isAlive() && p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void set(ServerPlayer p, Target t, Identifier id, double v) {
        AttributeInstance i = p.getAttribute(t.attr);
        if (i == null) return;
        AttributeModifier cur = i.getModifier(id);
        if (Math.abs(v) < 1e-6) {
            if (cur != null) i.removeModifier(id);
            return;
        }
        if (cur != null && Math.abs(cur.amount() - v) < 1e-6 && cur.operation() == t.op) return;
        i.removeModifier(id);
        i.addTransientModifier(new AttributeModifier(id, v, t.op));
    }

    static String text(Species.Buff b, PetData.Pet pet) {
        double v = pet == null ? b.value(1, 1) : value(b, pet);
        java.text.DecimalFormat f = new java.text.DecimalFormat("0.##", new java.text.DecimalFormatSymbols(java.util.Locale.GERMANY));
        return "+" + (b.stat().percent ? f.format(v * 100) + " % " : f.format(v) + " ") + b.stat().title;
    }
}
