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

/** Ertrunkene Stadt: Wasser, Korallen und was unter ihnen lebt. Alle Gegner kommen ohne Wasser aus. */
final class BeastsTide {
    private BeastsTide() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("tide_x_coral", "Lebende Koralle", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.FIRE_CORAL_BLOCK, 0, 0.5, 0, 0.6, 1.0, 0.6).block(Blocks.TUBE_CORAL_BLOCK, 0.3, 1.1, 0.1, 0.35, 0.6, 0.35).rot(0, 20, -25),
                        Powers.splinter(Elem.WATER, 6, 40),
                        Moves.fight(Powers.pulse(90, Elem.WATER, 3)).still())));
        add(spec("tide_x_twin", EntityTypes.DROWNED, "Flut").hp(260).dmg(6.5).spd(0.29).size(1.35).arm(6).kb(0.7).xp(60).elite()
                .gear((m, r) -> { dye(m, 0x0a2f5a, 0x0f4a8a, 0x0a2f5a, 0x06203e); trim(m, TrimMaterials.DIAMOND, TrimPatterns.TIDE); hand(m, Items.DIAMOND_SWORD); })
                .abilities(r -> list(hunt(), Parts.look().cube(Blocks.BLUE_ICE, 0.9, 1.2, 0, 0.24).orbit(-0.1).ring(2),
                        Moves.fight(Moves.slash(36, 2.8, 110).then(Moves.slash(0, 2.8, 110).wind(8), 0.5), Powers.wall(180, Elem.WATER, 10, 3, Blocks.BLUE_ICE),
                                Moves.dash(100, 1, 9), Powers.tornado(200, Elem.WATER, 1)).gap(12, 20))));
        add(spec("tide_x_spawn", EntityTypes.SILVERFISH, "Leviathanbrut").hp(14).dmg(3).spd(0.34).size(2.4).xp(3)
                .abilities(r -> list(Parts.look().block(Blocks.DARK_PRISMARINE, 0, 0.3, -0.05, 0.1, 0.16, 0.3),
                        Moves.fight(Moves.bite(34), Moves.pounce(80, 1.2).dmg(0.8)))));

        // ── Normale ──
        add(spec("tide_drowned", EntityTypes.DROWNED, "Ertrunkener Bürger").hp(38).dmg(4).spd(0.26).xp(12)
                .gear((m, r) -> { dye(m, -1, 0x2a5a52, 0x24443e, 0x1a302c); head(m, Items.STAINED_GLASS.pick(DyeColor.GREEN)); hand(m, Items.IRON_SHOVEL); })
                .abilities(r -> list(hunt(), Moves.fight(Moves.slash(36, 2.3, 100), Powers.grab(140, 30).weight(6)), Powers.touch(Elem.WATER), Powers.poolOnDeath(Elem.WATER, 1.8, 0.2, 80))));
        add(spec("tide_spear", EntityTypes.DROWNED, "Harpunier").hp(32).dmg(4.5).spd(0.27).xp(14)
                .gear((m, r) -> { dye(m, 0x1d3f66, 0x1d3f66, -1, 0x12263e); hand(m, Items.TRIDENT); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.BAMBOO_BLOCK, 0.16, 1.25, -0.28, 0.07, 1.1, 0.07).rot(0, 0, 18).mirror(),
                        Moves.fight(Powers.hook(110, 12).weight(14), Moves.stab(40, 3.6), Moves.bolts(70, 1, 0, 1.1, ParticleTypes.BUBBLE_POP, SoundEvents.TRIDENT_THROW.value()).dmg(1.2)).keep(4, 10))));
        add(spec("tide_crab", EntityTypes.SPIDER, "Panzerkrabbe").hp(52).dmg(4.5).spd(0.26).size(0.85).arm(8).kb(0.4).xp(14)
                .abilities(r -> list(hunt(), Parts.look().block(terra(DyeColor.ORANGE), 0, 0.75, -0.2, 1.35, 0.5, 1.5).block(terra(DyeColor.RED), 0.75, 0.45, 0.85, 0.4, 0.32, 0.5),
                        Powers.guard(110),
                        Moves.fight(Moves.stab(40, 2.6).then(Moves.stab(0, 2.6).wind(8), 0.5), Powers.grab(120, 24), Moves.whirl(170, 2, 26).dmg(0.8)))));
        add(spec("tide_siren", EntityTypes.WITCH, "Sirene").hp(32).dmg(4).spd(0.25).xp(16)
                .abilities(r -> list(Parts.look().block(Blocks.BRAIN_CORAL_BLOCK, 0.5, 1.3, -0.35, 0.7, 0.1, 0.5).rot(0, 30, 25).flap(0.1, 1.2, -0.3, 14).mirror(),
                        Moves.fight(Powers.lure(170, Elem.WATER).weight(14), Moves.bolts(56, 3, 30, 0.55, ParticleTypes.NOTE, SoundEvents.ALLAY_ITEM_GIVEN), Powers.sonic(120, 12).dmg(0.9)).keep(6, 13))));
        add(spec("tide_eel", EntityTypes.SILVERFISH, "Blitzaal").hp(30).dmg(4).spd(0.34).size(2.6).xp(12)
                .abilities(r -> list(Parts.look().block(Blocks.PRISMARINE_BRICKS, 0, 0.27, -0.12, 0.08, 0.14, 0.4).block(Blocks.SEA_LANTERN, 0, 0.18, 0.16, 0.08, 0.06, 0.08).glow(),
                        Powers.shimmer(ParticleTypes.ELECTRIC_SPARK, 8, 0.3),
                        Moves.fight(Moves.bite(34), Moves.dash(70, 1, 8), Powers.pulse(100, Elem.SPARK, 2.6)).speed(1.1), Powers.touch(Elem.SPARK))));
        add(spec("tide_acolyte", EntityTypes.STRAY, "Tiefenpriester").hp(34).dmg(4).spd(0.26).xp(16)
                .gear((m, r) -> { dye(m, 0x10304a, 0x10304a, 0x10304a, 0x081824); trim(m, TrimMaterials.AMETHYST, TrimPatterns.COAST); hand(m, Items.PRISMARINE_SHARD); })
                .abilities(r -> list(Parts.look().item(Items.NAUTILUS_SHELL, 0, 2.35, 0, 0.5).bob(0.08),
                        Moves.fight(Powers.mend(110, 0.2), Powers.seekers(110, Elem.WATER, 1, Blocks.PRISMARINE), Powers.sigils(140, Elem.WATER).dmg(0.8), Moves.slash(60, 2, 90).dmg(0.7)).keep(6, 13))));

        // ── Elite ──
        add(spec("tide_guardian", EntityTypes.IRON_GOLEM, "Korallenwächter").hp(240).dmg(7).spd(0.25).size(1.05).arm(8).kb(0.9).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.TUBE_CORAL_BLOCK, 0.75, 2.35, 0, 0.6, 0.5, 0.6).mirror().block(Blocks.FIRE_CORAL_BLOCK, 0, 1.9, -0.5, 1.1, 0.9, 0.4).block(Blocks.BRAIN_CORAL_BLOCK, 0, 1.6, 0.45, 0.7, 0.5, 0.16),
                        Powers.splinter(Elem.WATER, 8, 60),
                        Moves.fight(Moves.slam(56, 2.8), Powers.fissure(130, Elem.WATER, 5, 10), Powers.reflect(200, 44), Moves.quake(150, 8)).gap(14, 24))));
        add(spec("tide_bloater", EntityTypes.DROWNED, "Der Aufgedunsene").hp(200).dmg(6).spd(0.21).size(1.6).kb(0.7).xp(60).elite()
                .gear((m, r) -> dye(m, -1, 0x4b6b3a, 0x3c5530, -1))
                .abilities(r -> list(hunt(), Parts.look().cube(Blocks.WET_SPONGE, 0, 0.95, 0.12, 0.85).pulse(0.06).cube(Blocks.SLIME_BLOCK, 0.28, 1.4, -0.25, 0.42).pulse(0.12).cube(Blocks.WET_SPONGE, -0.3, 1.3, -0.2, 0.36),
                        Moves.fight(Moves.slam(60, 2.4), Powers.cone(120, Elem.ACID, 6, 60), Powers.lob(110, Elem.ACID, 2, 2.2, Blocks.SLIME_BLOCK), Powers.rain(180, Elem.ACID, 2)).gap(16, 28),
                        Powers.burstOnDeath(Elem.ACID, 4, 1.6), Powers.splitOnDeath("tide_eel", 2))));
        add(spec("tide_knight", EntityTypes.STRAY, "Gezeitenritter").hp(210).dmg(6.5).spd(0.28).size(1.3).arm(10).kb(0.5).xp(60).elite()
                .gear((m, r) -> { plate(m, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS); trim(m, TrimMaterials.NETHERITE, TrimPatterns.TIDE); hand(m, Items.DIAMOND_SPEAR); off(m, Items.SHIELD); })
                .abilities(r -> list(hunt(), Powers.guard(120), Parts.look().block(Blocks.DARK_PRISMARINE, 0.3, 2.15, -0.1, 0.1, 0.5, 0.3).rot(0, 0, -25).mirror(),
                        Moves.fight(Moves.stab(38, 4.5).then(Moves.slash(0, 3.2, 140).wind(9), 0.6), Powers.wall(170, Elem.WATER, 12, 3.2, Blocks.BLUE_ICE), Moves.dash(110, 2, 9), Powers.sunder(120, 3)).gap(12, 20))));

        // ── Zwischenbosse ──
        add(spec("tide_colossus", EntityTypes.IRON_GOLEM, "Korallenkoloss").hp(660).dmg(8).spd(0.24).size(1.6).arm(10).kb(1).xp(260).boss("GREEN", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.TUBE_CORAL_BLOCK, 0.8, 2.35, 0, 0.7, 0.6, 0.7).mirror()
                                .block(Blocks.PRISMARINE, 0, 1.9, -0.55, 1.4, 1.2, 0.5)
                                .block(Blocks.HORN_CORAL_BLOCK, 0.4, 2.7, -0.4, 0.35, 0.9, 0.35).rot(-20, 0, -20).mirror()
                                .block(Blocks.BUBBLE_CORAL_BLOCK, 0.85, 1.1, 0.1, 0.4, 0.9, 0.4).mirror()
                                .cube(Blocks.SEA_LANTERN, 0, 1.9, 0.5, 0.35).glow().phase(2, 9),
                        Powers.splinter(Elem.WATER, 10, 70),
                        Moves.fight(
                                Moves.slam(46, 3).then(Moves.slam(0, 3).wind(10), 0.5),
                                Powers.sunder(100, 4),
                                Powers.fissure(130, Elem.WATER, 6, 12),
                                Powers.lob(120, Elem.WATER, 4, 2.2, Blocks.BRAIN_CORAL_BLOCK),
                                Powers.implode(210, Elem.WATER, 5.5).phase(2),
                                Moves.quake(140, 10).phase(2).then(Moves.quake(0, 10).wind(9), 0.6),
                                Powers.reflect(220, 50).phase(2),
                                Powers.tornado(200, Elem.WATER, 2).phase(3)
                        ).gap(10, 18).rage(0.25).on(2, Powers.dome("tide_x_coral", 3, 6, 0x30E0C0)).on(3, Powers.dome("tide_x_coral", 4, 7, 0x30E0C0)))));
        add(spec("tide_twins", EntityTypes.DROWNED, "Ebbe, Zwilling der Flut").hp(520).dmg(7).spd(0.3).size(1.4).arm(6).xp(260).boss("BLUE", 3)
                .gear((m, r) -> { dye(m, 0x9fd8e8, 0xc8eef6, 0x9fd8e8, 0x6fb0c0); trim(m, TrimMaterials.QUARTZ, TrimPatterns.TIDE); hand(m, Items.TRIDENT); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Powers.twin("tide_x_twin", 8, 360), Parts.look().cube(Blocks.PRISMARINE, 0.9, 1.2, 0, 0.24).orbit(0.1).ring(3),
                        Moves.fight(
                                Moves.stab(36, 4.5).then(Moves.slash(0, 3, 120).wind(9), 0.6),
                                Powers.hook(110, 13),
                                Powers.sonic(140, 15),
                                Powers.boomerang(130, Items.TRIDENT, 2),
                                Powers.swap(200).then(Powers.pulse(0, Elem.WATER, 4).wind(10), 0.9).phase(2),
                                Powers.rain(170, Elem.WATER, 3).phase(2),
                                Powers.seekers(150, Elem.WATER, 3, Blocks.PRISMARINE).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, Powers.nova(Elem.WATER, 5)).on(3, Powers.safeZones(400, Elem.WATER, 3, 11)))));

        // ── Boss ──
        add(spec("tide_leviathan", EntityTypes.RAVAGER, "Leviathan der Tiefe").hp(1500).dmg(10).spd(0.28).size(1.5).arm(10).kb(1).xp(900).boss("BLUE", 5)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.DARK_PRISMARINE, 0, 2.2, -0.3, 1.5, 0.4, 2.4)
                                .block(Blocks.PRISMARINE_BRICKS, 0, 2.65, 0.5, 0.16, 0.8, 0.6).rot(-25, 0, 0)
                                .block(Blocks.PRISMARINE_BRICKS, 0, 2.75, -0.3, 0.16, 1.0, 0.6).rot(-25, 0, 0)
                                .block(Blocks.PRISMARINE_BRICKS, 0, 2.6, -1.1, 0.16, 0.7, 0.5).rot(-25, 0, 0)
                                .block(glass(DyeColor.CYAN), 1.35, 1.7, 0.2, 1.3, 0.1, 1.1).rot(0, 0, 15).flap(0.8, 1.6, 0.2, 18).mirror()
                                .block(Blocks.DARK_PRISMARINE, 0, 1.4, -2.0, 0.6, 0.5, 1.5).sway(0, 1.4, -1.3, 10)
                                .cube(Blocks.SEA_LANTERN, 0, 2.4, 1.5, 0.3).glow().bob(0.1)
                                .cube(Blocks.SEA_LANTERN, 1.7, 2.6, 0, 0.26).glow().orbit(0.1).ring(3).phase(3, 9),
                        Moves.fight(
                                Moves.bite(40).range(0, 3.2).dmg(1.2).then(Moves.whirl(0, 3.2, 20).wind(10), 0.4),
                                Moves.slam(60, 3.4).dmg(1.4),
                                Powers.trample(130, 1, 15),
                                Powers.cone(130, Elem.INK, 10, 70),
                                Powers.wall(150, Elem.WATER, 16, 3.4, Blocks.BLUE_ICE),
                                Powers.burrow(200, Elem.WATER, 4.5).phase(2),
                                Powers.tornado(190, Elem.WATER, 3).phase(2),
                                Powers.summon(260, "tide_x_spawn", 3, 6).phase(2),
                                Powers.implode(220, Elem.WATER, 7).phase(3),
                                Powers.safeZones(300, Elem.WATER, 3, 14).phase(3),
                                Powers.lure(220, Elem.INK).phase(4),
                                Powers.barrage(170, Elem.WATER, 10, 2.4).phase(4),
                                Powers.trample(160, 3, 14).phase(5).weight(14)
                        ).gap(7, 13).rage(0.2).range(48)
                                .on(2, Powers.nova(Elem.WATER, 7)).on(3, Powers.wall(150, Elem.WATER, 18, 3, Blocks.BLUE_ICE).then(Powers.wall(0, Elem.WATER, 18, 3, Blocks.BLUE_ICE), 1))
                                .on(4, Powers.dome("tide_x_coral", 4, 9, 0x30A0FF)).on(5, Powers.doom(500, Elem.WATER, 0.06, 9)))));
    }
}
