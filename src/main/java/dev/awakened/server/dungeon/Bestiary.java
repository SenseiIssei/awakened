package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Parts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Gegner der Expeditionen: fuenf Reiche mit je sechs normalen Gegnern, drei
 * Eliten, zwei Zwischenbossen und einem Boss. Werte gelten fuer Rang F.
 * Kennungen mit "_x_" sind Hilfsgegner (Pylone, Trugbilder, Totems).
 */
public final class Bestiary {
    private Bestiary() {}

    private static boolean done;

    public static void register() {
        if (done) return;
        done = true;
        Parts.init();
        Hits.init();
        BeastsWrack.register();
        BeastsPfad.register();
        BeastsTide.register();
        BeastsCog.register();
        BeastsBlood.register();
        BeastsTomb.register();
        BeastsWerft.register();
        BeastsPilz.register();
        BeastsDorn.register();
        BeastsKette.register();
        dev.awakened.server.mobs.PowersNeuB.init();
        BeastsDuene.register();
        BeastsSpiegel.register();
        BeastsMaske.register();
        BeastsWal.register();
        // Schaerfer gestellt: gemessen waren die Reichs-Bosse schwaecher als die alten Bosse.
        for (MobSpec s : Mobs.SPECS.values()) {
            if (s.id.contains("_x_") || !s.id.matches("(wrack|tide|cog|blood|tomb|werft|pilz|dorn|kette|duene|spiegel|maske|wal)_.*")) continue;
            s.damage *= s.boss ? 1.7 : s.elite ? 1.45 : 1.3;
        }
    }

    // ── Bausteine ──────────────────────────────────────────────────────

    static MobSpec spec(String id, EntityType<? extends Mob> type, String name) { return new MobSpec(id, type, name); }

    /** Registrieren: Vanilla-Zufall entfernen, Diener an den Herrn binden. */
    static MobSpec add(MobSpec s) {
        BiConsumer<Mob, Integer> own = s.after;
        s.after = (m, r) -> { tidy(m); own.accept(m, r); };
        Hits.master(s.id);
        return Mobs.register(s);
    }

    /** Zufaellige Vanilla-Boni (Anfuehrer, Verstaerkung, Spinnen-Effekte, Reiter) zuruecksetzen. */
    static void tidy(Mob m) {
        m.removeAllEffects();
        for (Entity e : new ArrayList<>(m.getPassengers())) { e.stopRiding(); e.discard(); }
        AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.removeModifiers();
        AttributeInstance more = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (more != null) { more.removeModifiers(); more.setBaseValue(0); }
        m.setHealth(m.getMaxHealth());
        m.setCanPickUpLoot(false);
        m.setLeftHanded(false);
        if (m instanceof Zombie z) z.setCanBreakDoors(false);
        if (m instanceof AbstractPiglin p) p.setImmuneToZombification(true);
    }

    /** Unsichtbarer Grundkoerper: nur die Anzeige-Teile sind zu sehen. */
    static void ghost(Mob m) {
        m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        m.setSilent(true);
    }

    static void fireproof(Mob m) {
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
    }

    @SafeVarargs
    static List<Ability> list(Ability... a) { return new ArrayList<>(List.of(a)); }

    static Ability hunt() { return Abilities.aggro(32); }

    static void wear(Mob m, EquipmentSlot slot, ItemStack s) { m.setItemSlot(slot, s); }
    static void head(Mob m, Item i) { m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(i)); }
    static void hand(Mob m, Item i) { m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i)); }
    static void off(Mob m, Item i) { m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(i)); }

    /** Gefaerbter Lederanzug. */
    static void dye(Mob m, int head, int chest, int legs, int boots) {
        if (head >= 0) wear(m, EquipmentSlot.HEAD, DungeonMobs.dyed(Items.LEATHER_HELMET, head));
        if (chest >= 0) wear(m, EquipmentSlot.CHEST, DungeonMobs.dyed(Items.LEATHER_CHESTPLATE, chest));
        if (legs >= 0) wear(m, EquipmentSlot.LEGS, DungeonMobs.dyed(Items.LEATHER_LEGGINGS, legs));
        if (boots >= 0) wear(m, EquipmentSlot.FEET, DungeonMobs.dyed(Items.LEATHER_BOOTS, boots));
    }

    static void plate(Mob m, Item head, Item chest, Item legs, Item boots) {
        if (head != null) head(m, head);
        if (chest != null) wear(m, EquipmentSlot.CHEST, new ItemStack(chest));
        if (legs != null) wear(m, EquipmentSlot.LEGS, new ItemStack(legs));
        if (boots != null) wear(m, EquipmentSlot.FEET, new ItemStack(boots));
    }

    /** Besatz auf alle getragenen Ruestungsteile. */
    static void trim(Mob m, ResourceKey<TrimMaterial> mat, ResourceKey<TrimPattern> pat) {
        var reg = m.level().registryAccess();
        ArmorTrim t = new ArmorTrim(reg.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(mat), reg.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(pat));
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack i = m.getItemBySlot(s);
            if (!i.isEmpty() && i.has(DataComponents.EQUIPPABLE)) i.set(DataComponents.TRIM, t);
        }
    }

    static Block conc(DyeColor c) { return Blocks.CONCRETE.pick(c); }
    static Block glass(DyeColor c) { return Blocks.STAINED_GLASS.pick(c); }
    static Block wool(DyeColor c) { return Blocks.WOOL.pick(c); }
    static Block terra(DyeColor c) { return Blocks.DYED_TERRACOTTA.pick(c); }
    static Block copper() { return Blocks.COPPER_BLOCK.waxed().unaffected(); }
    static Block verdigris() { return Blocks.COPPER_BLOCK.waxed().oxidized(); }
    static Block bulb() { return Blocks.COPPER_BULB.waxed().unaffected(); }
    static Block grate() { return Blocks.COPPER_GRATE.waxed().unaffected(); }
    static Block rod() { return Blocks.LIGHTNING_ROD.waxed().unaffected(); }

    /** Ortsfester Hilfsgegner (Pylon, Totem, Krug): unsichtbarer Koerper mit Anzeige. */
    static MobSpec post(String id, String name, double hp, double dmg) {
        return spec(id, EntityTypes.SKELETON, name).hp(hp).dmg(dmg).spd(0).kb(1).xp(4).after((m, r) -> {
            ghost(m);
            m.setNoAi(true);
        });
    }
}
