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

/** Titanengrab: Sand, Siegel und das Herz, das noch schlaegt. */
final class BeastsTomb {
    private BeastsTomb() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("tomb_x_jar", "Siegelkrug", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.DECORATED_POT, 0, 0.6, 0, 1.0, 1.1, 1.0).cube(Blocks.GOLD_BLOCK, 0, 1.4, 0, 0.36).spin(0.08).glow(),
                        Moves.fight(Moves.bolts(80, 1, 0, 0.6, ParticleTypes.SOUL, SoundEvents.SOUL_ESCAPE.value())).still())));
        add(spec("tomb_x_echo", EntityTypes.PARCHED, "Trugbild des Wesirs").hp(8).dmg(3).spd(0.28).size(1.3).xp(2)
                .gear((m, r) -> { dye(m, 0x2a1a5a, 0x3a2478, 0x2a1a5a, 0x1a1038); hand(m, Items.GOLDEN_HOE); })
                .abilities(r -> list(hunt(), Moves.fight(Moves.bolts(50, 1, 0, 0.7, ParticleTypes.WITCH, SoundEvents.EVOKER_CAST_SPELL)).keep(5, 12))));

        // ── Normale ──
        add(spec("tomb_raider", EntityTypes.PILLAGER, "Grabräuber").hp(32).dmg(4).spd(0.3).xp(13)
                .gear((m, r) -> { head(m, Items.LEATHER_HELMET); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Powers.mortal(), Moves.fight(Powers.evade(70, Elem.IRON, 3).weight(14), Moves.slash(34, 2.4, 90), Moves.dash(90, 1, 8), Powers.mines(180, 2, Blocks.STONE)))));
        add(spec("tomb_scarab", EntityTypes.SILVERFISH, "Skarabäus").hp(24).dmg(3.5).spd(0.33).size(2.4).arm(4).xp(10)
                .abilities(r -> list(Powers.mortal(), Parts.look().block(Blocks.LAPIS_BLOCK, 0, 0.2, 0, 0.3, 0.14, 0.36),
                        Moves.fight(Moves.bite(32), Powers.burrow(130, Elem.SAND, 1.8).dmg(1.2), Moves.pounce(80, 1.2)).speed(1.1))));
        add(spec("tomb_stalker", EntityTypes.SPIDER, "Grabschleicher").hp(36).dmg(5).spd(0.32).size(1.0).xp(15)
                .abilities(r -> list(hunt(), Powers.mortal(), Parts.look().block(Blocks.SMOOTH_SANDSTONE, 0, 0.8, -0.4, 0.8, 0.3, 1.0).block(Blocks.BONE_BLOCK, 0, 0.7, -1.2, 0.2, 0.2, 0.9).rot(45, 0, 0),
                        Moves.fight(Powers.stalk(140).weight(16), Moves.bite(34), Moves.stab(60, 3.2)), Powers.touch(Elem.ACID))));
        add(spec("tomb_mummy", EntityTypes.HUSK, "Bandagenkrieger").hp(56).dmg(4.5).spd(0.24).arm(3).xp(14)
                .gear((m, r) -> dye(m, 0xd8cca8, 0xd8cca8, 0xcabd96, 0xb8aa84))
                .abilities(r -> list(hunt(), Powers.mortal(), Parts.look().block(wool(DyeColor.WHITE), 0.5, 0.95, 0.1, 0.1, 0.8, 0.12).sway(0.5, 1.4, 0.1, 18).mirror(),
                        Moves.fight(Powers.hook(100, 8), Moves.slash(38, 2.4, 110), Powers.grab(130, 28)), Powers.touch(Elem.SAND))));
        add(spec("tomb_seer", EntityTypes.PARCHED, "Blinder Seher").hp(30).dmg(4.5).spd(0.26).xp(16)
                .gear((m, r) -> { dye(m, 0xe8d8a0, 0x6a4a8a, 0x5a3a78, 0x3a2650); hand(m, Items.ENDER_EYE); })
                .abilities(r -> list(Powers.mortal(), Parts.look().item(Items.ENDER_EYE, 0, 2.5, 0, 0.7).bob(0.1).glow(),
                        Moves.fight(Powers.gaze(140).dmg(1), Moves.bolts(56, 2, 18, 0.8, ParticleTypes.WITCH, SoundEvents.EVOKER_CAST_SPELL), Powers.sigils(130, Elem.VOID).dmg(0.8)).keep(7, 14))));
        add(spec("tomb_jackal", EntityTypes.STRAY, "Schakalkrieger").hp(44).dmg(5).spd(0.31).arm(4).xp(15)
                .gear((m, r) -> { dye(m, 0x15131c, 0x15131c, 0xc89b30, 0x15131c); trim(m, TrimMaterials.GOLD, TrimPatterns.DUNE); hand(m, Items.GOLDEN_SPEAR); })
                .abilities(r -> list(hunt(), Powers.mortal(), Parts.look().block(Blocks.BLACKSTONE, 0.17, 2.2, 0, 0.12, 0.5, 0.12).mirror(),
                        Moves.fight(Moves.stab(32, 3.8).then(Moves.slash(0, 2.6, 120).wind(8), 0.5), Moves.pounce(90, 1.8), Moves.dash(110, 1, 8)).gap(12, 24))));

        // ── Elite ──
        add(spec("tomb_colossus", EntityTypes.IRON_GOLEM, "Sandsteinkoloss").hp(260).dmg(7.5).spd(0.23).size(1.2).arm(10).kb(1).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.CHISELED_SANDSTONE, 0, 1.8, 0, 1.5, 1.1, 0.95).block(Blocks.CUT_SANDSTONE, 0.8, 2.3, 0, 0.6, 0.5, 0.65).mirror().block(Blocks.GOLD_BLOCK, 0, 2.85, 0, 0.75, 0.2, 0.75),
                        Moves.fight(Moves.slam(56, 3), Powers.fissure(130, Elem.SAND, 4, 11), Powers.sunder(110, 3.6), Powers.quicksand(160, Elem.SAND, 3.4)).gap(14, 24))));
        add(spec("tomb_priest", EntityTypes.PARCHED, "Totenpriester").hp(160).dmg(5.5).spd(0.26).size(1.25).arm(4).xp(60).elite()
                .gear((m, r) -> { dye(m, 0xc89b30, 0xf0e6c8, 0xf0e6c8, 0x8a6a20); trim(m, TrimMaterials.LAPIS, TrimPatterns.RIB); hand(m, Items.GOLDEN_HOE); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.GOLD_BLOCK, 0, 2.5, -0.1, 0.5, 0.4, 0.08).item(Items.BOOK, 0.9, 1.5, 0, 0.6).orbit(0.08).ring(2),
                        Moves.fight(Powers.revive(90, 3).weight(22), Powers.sigils(110, Elem.SOUL), Powers.mend(100, 0.2), Powers.seekers(120, Elem.SOUL, 2, Blocks.BONE_BLOCK), Powers.chain(120, Elem.SOUL, 3)).keep(6, 13).gap(12, 20))));
        add(spec("tomb_sandworm", EntityTypes.SILVERFISH, "Sandwurm").hp(230).dmg(7).spd(0.3).size(5.0).arm(6).kb(0.8).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.SMOOTH_SANDSTONE, 0, 0.2, 0.06, 0.42, 0.34, 0.36).block(Blocks.SANDSTONE, 0, 0.2, -0.3, 0.36, 0.3, 0.36).sway(0, 0.2, -0.1, 10).block(Blocks.SMOOTH_SANDSTONE, 0, 0.18, -0.62, 0.28, 0.24, 0.32).sway(0, 0.2, -0.1, 16).block(Blocks.BONE_BLOCK, 0, 0.2, 0.28, 0.3, 0.06, 0.1),
                        Moves.fight(Powers.burrow(100, Elem.SAND, 3.6).weight(16), Powers.cone(120, Elem.SAND, 7, 60), Moves.bite(40).range(0, 3.4).dmg(1.2), Powers.quicksand(150, Elem.SAND, 3.6)).gap(12, 20))));

        // ── Zwischenbosse ──
        add(spec("tomb_vizier", EntityTypes.PARCHED, "Wesir der zwölf Siegel").hp(560).dmg(7.5).spd(0.28).size(1.45).arm(7).kb(0.8).xp(260).boss("PURPLE", 3)
                .gear((m, r) -> { dye(m, 0x2a1a5a, 0x3a2478, 0x2a1a5a, 0x1a1038); trim(m, TrimMaterials.GOLD, TrimPatterns.EYE); hand(m, Items.GOLDEN_HOE); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(wool(DyeColor.PURPLE), 0, 0.95, -0.3, 0.75, 1.35, 0.07).sway(0, 1.6, -0.25, 9)
                                .block(Blocks.GOLD_BLOCK, 0, 2.35, 0, 0.6, 0.12, 0.6)
                                .block(Blocks.CHISELED_SANDSTONE, 1.2, 1.4, 0, 0.3, 0.45, 0.1).glow().orbit(0.07).ring(6),
                        Moves.fight(
                                Powers.sigils(80, Elem.VOID),
                                Moves.bolts(50, 3, 26, 0.85, ParticleTypes.WITCH, SoundEvents.EVOKER_CAST_SPELL),
                                Powers.mirrors(300, "tomb_x_echo", 3),
                                Powers.swap(170).then(Powers.pulse(0, Elem.VOID, 4).wind(10), 0.9),
                                Powers.polarity(260, 0xFFD040, 0x4060FF, 11).phase(2),
                                Powers.summon(280, "tomb_scarab", 3, 5).phase(2),
                                Powers.markBomb(170, Elem.SOUL, 2).phase(2),
                                Powers.beam(200, Elem.LIGHT, 2, 16, 2.4, 90, true).phase(3)
                        ).keep(5, 12).gap(8, 15).rage(0.3).on(2, Powers.nova(Elem.VOID, 5)).on(3, Powers.dome("tomb_x_jar", 4, 7, 0xFFD040)))));
        add(spec("tomb_chariot", EntityTypes.RAVAGER, "Streitwagen des Titanen").hp(640).dmg(8.5).spd(0.3).size(0.95).arm(9).kb(1).xp(260).boss("YELLOW", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.CUT_SANDSTONE, 0, 1.9, -1.5, 1.6, 0.9, 1.3)
                                .block(Blocks.GOLD_BLOCK, 0, 2.4, -0.9, 1.7, 0.2, 0.16)
                                .block(Blocks.OAK_PLANKS, 1.0, 0.8, -1.5, 0.16, 1.5, 0.3).mirror()
                                .block(Blocks.OAK_PLANKS, 1.0, 0.8, -1.5, 0.16, 0.3, 1.5).mirror()
                                .block(Blocks.GOLD_BLOCK, 0.6, 1.9, 1.2, 0.16, 0.16, 1.0).mirror()
                                .block(wool(DyeColor.RED), 0, 3.0, -1.9, 0.08, 1.2, 0.8).sway(0, 2.5, -1.9, 10),
                        Moves.fight(
                                Powers.trample(90, 2, 15).weight(18),
                                Moves.bite(44).range(0, 3),
                                Moves.bolts(70, 5, 44, 0.9, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT),
                                Powers.mines(150, 4, Blocks.POINTED_DRIPSTONE),
                                Moves.quake(140, 9),
                                Powers.wall(180, Elem.SAND, 14, 3.2, Blocks.SANDSTONE).phase(2),
                                Powers.summon(300, "tomb_jackal", 2, 3).phase(2),
                                Powers.trample(140, 4, 14).phase(3).weight(14)
                        ).gap(8, 15).rage(0.3).on(2, Powers.nova(Elem.SAND, 6)).on(3, Powers.barrage(180, Elem.SAND, 10, 2.2)))));

        // ── Boss ──
        add(spec("tomb_heart", EntityTypes.WITHER_SKELETON, "Das Herz des Titanen").hp(1600).dmg(9.5).spd(0).size(1.9).arm(10).kb(1).xp(900).boss("RED", 5)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(Parts.look().ghost()
                                .cube(Blocks.NETHER_WART_BLOCK, 0, 1.2, 0, 1.3).rot(0, 45, 0).pulse(0.12)
                                .cube(Blocks.REDSTONE_BLOCK, 0.1, 1.35, 0.1, 1.0).rot(30, 20, 40).glow().pulse(0.18)
                                .block(Blocks.CHISELED_SANDSTONE, 0, 0.2, 0, 1.7, 0.4, 1.7)
                                .block(Blocks.CRIMSON_STEM, 0.75, 1.7, 0, 0.3, 1.0, 0.3).rot(0, 0, -30).ring(3)
                                .block(Blocks.GOLD_BLOCK, 1.4, 1.2, 0, 0.16, 0.9, 0.3).orbit(0.06).ring(4).phase(2, 9)
                                .cube(Blocks.SHROOMLIGHT, 1.1, 2.2, 0, 0.24).glow().orbit(-0.14).ring(2).phase(4, 9),
                        Powers.aura(Elem.BLOOD, 2.3, 0.25),
                        Moves.fight(
                                Moves.quake(70, 14).then(Moves.quake(0, 14).wind(9), 0.7).range(0, 24),
                                Powers.fissure(110, Elem.SAND, 6, 14),
                                Powers.ringShot(90, Elem.BLOOD, 14, 3),
                                Powers.barrage(130, Elem.SAND, 8, 2.3),
                                Powers.summon(220, "tomb_mummy", 2, 4),
                                Powers.quicksand(150, Elem.SAND, 4).phase(2),
                                Powers.implode(190, Elem.BLOOD, 6.5).phase(2).range(0, 18),
                                Powers.crossBeams(180, Elem.LIGHT, 4, 18).phase(3),
                                Powers.stillness(220, 3).phase(3),
                                Powers.spiral(160, Elem.BLOOD, 3, 70).phase(3),
                                Powers.safeZones(300, Elem.SAND, 3, 14).phase(4),
                                Powers.beam(200, Elem.BLOOD, 3, 18, 2.2, 110, true).phase(4),
                                Powers.polarity(300, 0xFFD040, 0xC01030, 12).phase(5)
                        ).still().gap(6, 12).range(48)
                                .on(2, Powers.dome("tomb_x_jar", 3, 8, 0xFFD040)).on(3, Powers.nova(Elem.BLOOD, 7))
                                .on(4, Powers.dome("tomb_x_jar", 5, 9, 0xFFD040)).on(5, Powers.doom(500, Elem.BLOOD, 0.06, 10)))));
    }
}
