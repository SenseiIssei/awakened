package dev.awakened.server.gear;

import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Kaiserbezwinger: die Beute fuer den Sieg ueber Kagerou. Weisses Set mit
 * eigener Klinge, faellt nirgends, kommt perfekt und ist fest an den Sieger
 * gebunden (gear/Besitz): in fremder Hand kehrt es zu ihm zurueck.
 */
public final class GearBezwinger {
    private GearBezwinger() {}

    static final String SET = "kaiserbezwinger";
    static final String BLADE = "kaiserbezwinger_klinge";
    private static final double GOD = 3;

    static void register() {
        SetDef s = GearDb.set(SET, "Kaiserbezwinger", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.QUARTZ, TrimPatterns.SILENCE,
                "Bezwingerkrone", "Bezwingerharnisch", "Bezwingerschienen", "Bezwingerstiefel",
                "Weißer Drache: +20 % Schaden.",
                "Teilung: 25 % weniger Schaden. Unter 30 % Leben heilt dich einmal je 2 Minuten ein weißes Licht um 40 %.",
                "Nur wer Kagerou besiegt hat, kann es tragen.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.bonus((p, st, v, r) -> 0.2);
        s.fx4.reduce((p, st) -> 0.25)
                .hurt((c, st, att, taken) -> {
                    ServerPlayer p = c.p();
                    if (p.getHealth() > p.getMaxHealth() * 0.3f || !st.ready("kb_licht", 2400)) return;
                    p.heal(p.getMaxHealth() * 0.4f);
                    Moves.say(p, "Weißes Licht", ChatFormatting.WHITE);
                    Moves.sound(c.l(), p.position(), SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.6f);
                    Effects.burst(c.l(), p.position().add(0, 1, 0), ParticleTypes.END_ROD, 40, 0.6, 0.08);
                });
        GearDb.reg(BLADE, "Kaiserbezwinger", GearType.SCHWERT, null, Rarity.URZEITLICH, Items.NETHERITE_SWORD).admin().god(GOD)
                .flavor("Geschmiedet aus dem Sieg über den Kaiserdrachen.")
                .passive("Bezwinger: +15 % Schaden, gegen Bosse +35 %.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && v.entityTags().contains("fs_boss") ? 0.35 : 0.15))
                .cast("Weißer Drachenschnitt", 12, "Ein weißer Lichtbogen fährt 10 Blöcke nach vorn und trifft alles auf seinem Weg.", (c, st) -> {
                    Vec3 from = c.p().position().add(0, 1, 0), dir = c.p().getLookAngle().multiply(1, 0, 1).normalize();
                    Moves.say(c.p(), "Weißer Drachenschnitt", ChatFormatting.WHITE);
                    Moves.sound(c.l(), from, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1f, 1.4f);
                    java.util.Set<net.minecraft.world.entity.LivingEntity> hit = new java.util.HashSet<>();
                    for (int k = 1; k <= 10; k++) {
                        Vec3 at = from.add(dir.scale(k));
                        Effects.burst(c.l(), at, ParticleTypes.END_ROD, 6, 0.5, 0.02);
                        for (net.minecraft.world.entity.LivingEntity e : Moves.foes(c.p(), at, 1.8)) if (hit.add(e)) Moves.hit(c, e, c.pow() * 2.2);
                    }
                    return true;
                });
    }

    /** Siegerbeute: vier Teile und die Klinge, perfekt und fest an diesen Spieler gebunden. */
    public static List<ItemStack> reward(ServerPlayer p) {
        RandomSource r = p.getRandom();
        RegistryAccess ra = p.level().registryAccess();
        List<ItemStack> out = new ArrayList<>();
        for (GearDef d : GearDb.set(SET).pieces) out.add(GearCommands.perfect(d, r, ra));
        out.add(GearCommands.perfect(GearDb.item(BLADE), r, ra));
        for (ItemStack s : out) Besitz.bind(s, p);
        return out;
    }

    /** Aussehen von Kagerou: Drachenkaiser-Set, Klaue und Ascalon, ohne Werte (nur zum Ansehen). */
    public static ItemStack[] kagerouLook(RandomSource r, RegistryAccess ra) {
        List<GearDef> set = GearDb.set(GearDrache.SET).pieces;
        ItemStack[] out = new ItemStack[6];
        for (int i = 0; i < 4; i++) out[i] = GearCommands.perfect(set.get(i), r, ra);
        out[4] = GearCommands.perfect(GearDb.item(GearDrache.CLAW), r, ra);
        out[5] = GearCommands.perfect(GearDb.item("ascalon"), r, ra);
        for (ItemStack s : out) {
            s.remove(DataComponents.ATTRIBUTE_MODIFIERS);
            s.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
        }
        return out;
    }
}
