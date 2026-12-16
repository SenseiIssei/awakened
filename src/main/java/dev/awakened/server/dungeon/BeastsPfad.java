package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;

import static dev.awakened.server.dungeon.Bestiary.*;

/**
 * Gegner des Sternenpfads (God-Nebendungeons nach der Arche): der zerstoerte
 * Aussenposten, der Nullmond und der Zeitbruch. Die Bosse steuert ihr
 * Dungeon selbst (Formen, Spiegelbilder, Rueckspulen), hier stehen nur Werte,
 * Aussehen und Grundangriffe.
 */
final class BeastsPfad {
    private BeastsPfad() {}

    static void register() {
        // ── Aussenposten ──
        add(spec("riss_brut", EntityTypes.SPIDER, "Rissbrut").hp(30).dmg(4).spd(0.34).size(0.55).xp(8)
                .abilities(r -> list(hunt(), Parts.look().cube(glass(DyeColor.MAGENTA), 0, 0.5, -0.1, 0.3).glow().pulse(0.2),
                        Moves.fight(Moves.bite(30), Moves.pounce(70, 1.4)).speed(1.15))));
        add(spec("riss_schuerfer", EntityTypes.ZOMBIE, "Verlorener Schürfer").hp(60).dmg(5).spd(0.26).xp(14)
                .gear((m, r) -> { dye(m, -1, 0x6b4a2a, 0x4a3420, 0x2a1d12); head(m, Items.COPPER_HELMET); hand(m, Items.IRON_PICKAXE); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.LANTERN, 0.25, 1.95, 0.05, 0.3, 0.3, 0.3).glow(),
                        Moves.fight(Moves.slash(36, 2.4, 90), Powers.lob(120, Elem.IRON, 1, 1.6, Blocks.RAW_IRON_BLOCK)))));
        add(spec("riss_mutter", EntityTypes.SPIDER, "Die Rissmutter").hp(3200).dmg(10).spd(0.28).size(3.4).arm(10).kb(1).xp(1800).boss("PURPLE", 3)
                .abilities(r -> list(Powers.unstuck(), Parts.look()
                                .cube(glass(DyeColor.MAGENTA), 0, 1.0, 0.5, 0.55).glow().pulse(0.12)
                                .block(Blocks.CRYING_OBSIDIAN, 0, 1.2, 0.1, 0.9, 0.35, 0.9).rot(10, 0, 0)
                                .cube(Blocks.OCHRE_FROGLIGHT, 0.6, 1.1, 0.7, 0.22).glow().mirror()
                                .cube(glass(DyeColor.PURPLE), 1.3, 1.6, 0, 0.18).glow().orbit(0.1).ring(4),
                        Powers.shimmer(ParticleTypes.REVERSE_PORTAL, 5, 1.2),
                        Moves.fight(Moves.bite(34).dmg(1.2), Moves.pounce(90, 2.2), Moves.slam(80, 3.2),
                                Powers.lob(130, Elem.ACID, 3, 2.4, Blocks.SLIME_BLOCK), Powers.fissure(160, Elem.VOID, 3, 12).phase(2),
                                Powers.rain(180, Elem.ACID, 4).phase(3)).gap(12, 22))));

        // ── Nullmond ──
        add(spec("null_splitter", EntityTypes.VEX, "Nullsplitter").hp(26).dmg(4).spd(0.3).size(1.3).xp(9)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().cube(glass(DyeColor.BLACK), 0, 0.4, 0, 0.4).rot(45, 45, 0).glow().spin(0.2),
                        Moves.fight(Moves.dash(80, 1, 7)))));
        add(spec("null_fuerst", EntityTypes.WITHER_SKELETON, "Der Spiegelfürst").hp(3000).dmg(10).spd(0.3).size(2.0).arm(10).kb(1).xp(1800).boss("WHITE", 3)
                .gear((m, r) -> { plate(m, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS); trim(m, TrimMaterials.QUARTZ, TrimPatterns.SPIRE); hand(m, Items.DIAMOND_SWORD); })
                .abilities(r -> list(Powers.unstuck(), Parts.look()
                                .block(glass(DyeColor.WHITE), 0, 2.05, 0, 0.62, 0.62, 0.62).glow()
                                .block(Blocks.QUARTZ_BLOCK, 0.5, 1.5, 0, 0.3, 0.12, 0.5).mirror()
                                .cube(glass(DyeColor.LIGHT_BLUE), 1.1, 1.7, 0, 0.2).glow().orbit(0.08).ring(3),
                        Moves.fight(Moves.slash(30, 3.2, 120), Moves.dash(90, 2, 9), Moves.bolts(70, 4, 30, 0.8, ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_CHIME),
                                Powers.implode(220, Elem.VOID, 6).phase(2), Powers.crossBeams(200, Elem.LIGHT, 2, 16).phase(3)).gap(12, 20))));
        // Spiegelbild: sieht aus wie der Fuerst, zerspringt beim ersten Treffer
        add(spec("null_spiegelbild", EntityTypes.WITHER_SKELETON, "Der Spiegelfürst").hp(1).dmg(4).spd(0.3).size(2.0).xp(0)
                .gear((m, r) -> { plate(m, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS); trim(m, TrimMaterials.QUARTZ, TrimPatterns.SPIRE); hand(m, Items.DIAMOND_SWORD); })
                .abilities(r -> list(Parts.look()
                                .block(glass(DyeColor.WHITE), 0, 2.05, 0, 0.62, 0.62, 0.62).glow()
                                .block(Blocks.QUARTZ_BLOCK, 0.5, 1.5, 0, 0.3, 0.12, 0.5).mirror()
                                .cube(glass(DyeColor.LIGHT_BLUE), 1.1, 1.7, 0, 0.2).glow().orbit(0.08).ring(3),
                        Moves.fight(Moves.slash(40, 3, 110).dmg(0.5)))));

        // ── Zeitbruch ──
        add(spec("zeit_rest", EntityTypes.HUSK, "Zeitrest").hp(70).dmg(5).spd(0.27).xp(14)
                .gear((m, r) -> { plate(m, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS); trim(m, TrimMaterials.COPPER, TrimPatterns.FLOW); hand(m, Items.CLOCK); })
                .abilities(r -> list(hunt(), Parts.look().cube(Blocks.GOLD_BLOCK, 0, 2.3, 0, 0.3).spin(0.1),
                        Moves.fight(Moves.slash(36, 2.4, 90), Powers.timeBubble(220, 2.6)))));
        add(spec("zeit_fresser", EntityTypes.WITHER_SKELETON, "Der Stundenfresser").hp(3400).dmg(11).spd(0.3).size(2.3).arm(11).kb(1).xp(2000).boss("YELLOW", 3)
                .gear((m, r) -> { plate(m, Items.NETHERITE_HELMET, Items.GOLDEN_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.GOLDEN_BOOTS); trim(m, TrimMaterials.GOLD, TrimPatterns.SILENCE); hand(m, Items.NETHERITE_AXE); })
                .abilities(r -> list(Powers.unstuck(), Parts.look()
                                .block(Blocks.GOLD_BLOCK, 0, 1.3, -0.35, 0.9, 0.9, 0.12).spin(0.05)
                                .block(Blocks.OCHRE_FROGLIGHT, 0, 1.3, -0.42, 0.2, 0.2, 0.06).glow()
                                .cube(Blocks.GOLD_BLOCK, 1.2, 1.6, 0, 0.2).glow().orbit(0.12).ring(4),
                        Powers.shimmer(ParticleTypes.WAX_OFF, 6, 0.8),
                        Moves.fight(Moves.slash(32, 3.4, 130).dmg(1.2), Moves.slam(70, 3), Powers.stillness(300, 3).phase(2),
                                Powers.markBomb(200, Elem.LIGHT, 1).phase(2), Powers.spiral(180, Elem.LIGHT, 3, 60).phase(3)).gap(12, 20))));
    }
}
