package dev.awakened.server.system;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Werte mit echter Wirkung: feste Attribut-Modifier im Namespace
 * awakened (dauerhaft, damit das Leben beim Einloggen nicht auf 20
 * gekappt wird), kritische Treffer und Mana-Regeneration.
 */
public final class StatEffects {
    private StatEffects() {}

    private static Identifier id(String s) { return Identifier.fromNamespaceAndPath(Awakened.ID, "sys_" + s); }

    private static final Identifier STR = id("str"), AGI_SPEED = id("agi_speed"), AGI_ATTACK = id("agi_attack"),
            VIT_HEALTH = id("vit_health"), VIT_TOUGH = id("vit_toughness"), SENSE_LUCK = id("sense_luck"), TITLE_ARMOR = id("title_armor");

    /** Waehrend des Bonus-Treffers, damit er nicht erneut kritisch wird oder als Treffer zaehlt. */
    public static boolean inBonusHit;

    public static void apply(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened && d.started) { clear(p); if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth()); return; }
        SystemConfig.Stats c = SystemConfig.I.stats;
        set(p, Attributes.ATTACK_DAMAGE, STR, Math.min(c.strCap, d.str * c.strDamage) + Titles.bonus(p, Titles.Bonus.DAMAGE), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, AGI_SPEED, Math.min(c.agiSpeedCap, d.agi * c.agiSpeed) + Titles.bonus(p, Titles.Bonus.SPEED), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.ATTACK_SPEED, AGI_ATTACK, Math.min(c.agiAttackSpeedCap, d.agi * c.agiAttackSpeed), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.MAX_HEALTH, VIT_HEALTH, Math.min(c.vitHealthCap, d.vit * c.vitHealth) + Titles.bonus(p, Titles.Bonus.HEALTH), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR_TOUGHNESS, VIT_TOUGH, Math.min(c.vitToughnessCap, d.vit * c.vitToughness) + Titles.bonus(p, Titles.Bonus.TOUGHNESS), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.LUCK, SENSE_LUCK, Math.min(c.senseLuckCap, d.sense * c.senseLuck) + Titles.bonus(p, Titles.Bonus.LUCK), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR, TITLE_ARMOR, Titles.bonus(p, Titles.Bonus.ARMOR), AttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        double max = maxMana(p);
        if (d.mana > max) d.mana = max;
    }

    /** Alle eigenen Modifier entfernen (System aus). */
    public static void clear(ServerPlayer p) {
        for (Holder<Attribute> a : java.util.List.of(Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.ATTACK_SPEED,
                Attributes.MAX_HEALTH, Attributes.ARMOR_TOUGHNESS, Attributes.LUCK, Attributes.ARMOR)) {
            AttributeInstance i = p.getAttribute(a);
            if (i == null) continue;
            for (Identifier m : new Identifier[]{STR, AGI_SPEED, AGI_ATTACK, VIT_HEALTH, VIT_TOUGH, SENSE_LUCK, TITLE_ARMOR}) i.removeModifier(m);
        }
    }

    private static void set(ServerPlayer p, Holder<Attribute> a, Identifier mod, double value, AttributeModifier.Operation op) {
        AttributeInstance i = p.getAttribute(a);
        if (i == null) return;
        AttributeModifier cur = i.getModifier(mod);
        if (Math.abs(value) < 1e-6) {
            if (cur != null) i.removeModifier(mod);
            return;
        }
        if (cur != null && Math.abs(cur.amount() - value) < 1e-6 && cur.operation() == op) return;
        i.removeModifier(mod);
        i.addPermanentModifier(new AttributeModifier(mod, value, op));
    }

    public static double maxMana(ServerPlayer p) {
        return Store.get(p).maxMana() * (1 + Titles.bonus(p, Titles.Bonus.MANA));
    }

    public static double manaRegen(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SystemConfig.Stats c = SystemConfig.I.stats;
        return (c.manaRegenBase + d.intel * c.manaRegenPerInt + d.level * c.manaRegenPerLevel) * (1 + Titles.bonus(p, Titles.Bonus.MANA_REGEN));
    }

    public static double critChance(ServerPlayer p) {
        SystemConfig.Stats c = SystemConfig.I.stats;
        return Math.min(c.critCap, c.critBase + Store.get(p).sense * c.critPerPoint) + Titles.bonus(p, Titles.Bonus.CRIT);
    }

    /** Jede Sekunde: Mana auffuellen. */
    public static void regen(ServerPlayer p) {
        PlayerData d = Store.get(p);
        double max = maxMana(p);
        if (d.mana < max) d.mana = Math.min(max, d.mana + manaRegen(p));
        else if (d.mana > max) d.mana = max;
    }

    public static boolean useMana(ServerPlayer p, double n) {
        PlayerData d = Store.get(p);
        if (d.mana + 1e-6 < n) return false;
        d.mana -= n;
        return true;
    }

    /** Nach einem Nahkampftreffer des Spielers: vielleicht kritisch. */
    public static void afterHit(ServerPlayer p, LivingEntity victim, DamageSource src, float dealt) {
        if (inBonusHit || dealt <= 0 || src.getDirectEntity() != p || !Store.get(p).awakened) return;
        if (p.getRandom().nextDouble() >= critChance(p)) return;
        float bonus = (float) (dealt * SystemConfig.I.stats.critBonus);
        // Einen Tick spaeter, damit die Schadenssperre des Ziels nicht greift.
        Tasks.later(1, () -> {
            if (!victim.isAlive() || p.isRemoved()) return;
            ServerLevel l = (ServerLevel) victim.level();
            victim.damageCooldownTime = 0;
            inBonusHit = true;
            try {
                victim.hurtServer(l, l.damageSources().playerAttack(p), bonus);
            } finally {
                inBonusHit = false;
            }
            Effects.burst(l, victim.position().add(0, victim.getBbHeight() * 0.6, 0), ParticleTypes.ENCHANTED_HIT, 18, 0.35, 0.3);
            Effects.burst(l, victim.position().add(0, victim.getBbHeight() * 0.6, 0), ParticleTypes.CRIT, 12, 0.3, 0.4);
            l.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.7f);
        });
    }
}
