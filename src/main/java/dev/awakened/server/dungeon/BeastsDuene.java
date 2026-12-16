package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import dev.awakened.server.mobs.PowersNeuB;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;

import static dev.awakened.server.dungeon.Bestiary.*;

/** Sturmkarawane: Nomaden, Lasttiere, Luftspiegelungen und der Kalif des stehenden Sturms. */
final class BeastsDuene {
    private BeastsDuene() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("duene_x_pillar", "Sturmsäule", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.CUT_RED_SANDSTONE, 0, 0.5, 0, 0.6, 1.0, 0.6).block(Blocks.CHISELED_RED_SANDSTONE, 0, 1.25, 0, 0.8, 0.4, 0.8).spin(0.1).cube(Blocks.OCHRE_FROGLIGHT, 0, 1.75, 0, 0.35).glow(),
                        Powers.shimmer(ParticleTypes.POOF, 8, 0.5),
                        Moves.fight(Powers.pulse(90, Elem.SAND, 3)).still())));
        add(spec("duene_x_kalif", EntityTypes.HUSK, "Trugbild des Kalifen").hp(8).dmg(3).spd(0.28).size(1.7).xp(2)
                .gear((m, r) -> { dye(m, 0xf0e0c0, 0xa02818, 0xd8a040, 0x5a2010); hand(m, Items.GOLDEN_SWORD); })
                .abilities(r -> list(Moves.fight(Moves.slash(50, 2.4, 90).dmg(0.4)))));
        add(spec("duene_x_fata", EntityTypes.ILLUSIONER, "Hitzebild").hp(8).dmg(3).spd(0.28).size(1.3).xp(2)
                .abilities(r -> list(Parts.look().block(wool(DyeColor.ORANGE), 0, 2.15, 0, 0.7, 0.2, 0.7),
                        Moves.fight(Moves.bolts(60, 1, 0, 0.6, ParticleTypes.SMALL_FLAME, SoundEvents.FIRECHARGE_USE)).keep(5, 12))));

        // ── Normale ──
        add(spec("duene_nomad", EntityTypes.HUSK, "Säbelnomade").hp(38).dmg(4).spd(0.29).xp(13)
                .gear((m, r) -> { dye(m, 0xf0e2c4, 0x8a3018, 0xc89b5a, 0x4a2a14); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Powers.mortal(), Parts.look().block(wool(DyeColor.ORANGE), 0, 2.0, 0, 0.62, 0.18, 0.62).block(wool(DyeColor.WHITE), 0, 1.6, -0.34, 0.5, 0.7, 0.06).sway(0, 1.9, -0.3, 14),
                        Moves.fight(PowersNeuB.flank(70, 2.4).weight(16), Moves.slash(34, 2.4, 100)).speed(1.05))));
        add(spec("duene_scorpion", EntityTypes.SPIDER, "Glutskorpion").hp(42).dmg(4.5).spd(0.3).size(0.95).arm(5).xp(14)
                .abilities(r -> list(hunt(), Powers.mortal(), Parts.look()
                                .block(Blocks.RED_SANDSTONE, 0, 0.75, -0.2, 1.0, 0.35, 1.3)
                                .block(Blocks.RED_SANDSTONE, 0, 1.15, -1.0, 0.3, 0.3, 0.5).rot(-35, 0, 0).sway(0, 0.9, -0.8, 8)
                                .block(Blocks.RED_SANDSTONE, 0, 1.6, -1.2, 0.26, 0.5, 0.26).sway(0, 0.9, -0.8, 10)
                                .block(Blocks.MAGMA_BLOCK, 0, 1.9, -0.95, 0.18, 0.18, 0.5).rot(25, 0, 0).sway(0, 0.9, -0.8, 12).glow()
                                .block(Blocks.RED_SANDSTONE, 0.65, 0.6, 0.95, 0.3, 0.22, 0.6).rot(0, -20, 0).mirror(),
                        Moves.fight(PowersNeuB.stingers(80, 3, Elem.ACID).weight(14), Moves.bite(38), Moves.slash(60, 2.2, 140)))));
        add(spec("duene_djinn", EntityTypes.HUSK, "Krugdschinn").hp(28).dmg(4).spd(0.26).size(0.8).xp(15)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.DECORATED_POT, 0, 0.35, 0, 0.7, 0.7, 0.7).bob(0.08)
                                .block(Blocks.TERRACOTTA, 0, 0.3, 0, 0.6, 0.5, 0.6).bob(0.08)
                                .block(glass(DyeColor.ORANGE), 0, 1.0, 0, 0.45, 0.5, 0.45).pulse(0.1)
                                .block(glass(DyeColor.ORANGE), 0, 1.5, 0, 0.8, 0.55, 0.5).bob(0.1)
                                .cube(Blocks.SHROOMLIGHT, 0, 1.95, 0, 0.34).glow().bob(0.1)
                                .block(glass(DyeColor.ORANGE), 0.6, 1.45, 0.1, 0.22, 0.22, 0.5).sway(0.5, 1.5, 0, 20).mirror(),
                        Moves.fight(PowersNeuB.sandVeil(110).weight(20), Powers.tornado(170, Elem.SAND, 1), Moves.bolts(64, 2, 20, 0.7, ParticleTypes.SMALL_FLAME, SoundEvents.BREEZE_SHOOT)).fly(8, 0.8, 0.22))));
        add(spec("duene_archer", EntityTypes.PARCHED, "Dünenschütze").hp(30).dmg(4.5).spd(0.28).xp(14)
                .gear((m, r) -> { dye(m, 0xd8b878, 0x6a4a2a, 0x8a3018, 0x3a2414); hand(m, Items.BOW); })
                .abilities(r -> list(Powers.mortal(), Parts.look().block(Blocks.ACACIA_PLANKS, 0.18, 1.35, -0.32, 0.22, 0.7, 0.18).rot(0, 0, 18).item(Items.FEATHER, 0.1, 1.85, -0.34, 0.4),
                        Moves.fight(PowersNeuB.volleyRow(100, 6, 1.9).weight(14), Moves.bolts(46, 1, 0, 1.2, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT), Powers.evade(90, Elem.SAND, 2)).keep(8, 16))));
        add(spec("duene_vulture", EntityTypes.PHANTOM, "Aasgeier").hp(26).dmg(4).spd(0.3).size(0.55).xp(13)
                .abilities(r -> list(Parts.look().block(Blocks.BONE_BLOCK, 0, 0.35, 0.75, 0.26, 0.26, 0.5).block(wool(DyeColor.BLACK), 0, 0.32, 0.35, 0.5, 0.2, 0.3).block(wool(DyeColor.BROWN), 0, 0.3, -0.5, 0.5, 0.12, 0.6),
                        Moves.fight(PowersNeuB.swoop(70, 1.7), PowersNeuB.scavenge(160).weight(30), Moves.bolts(120, 1, 0, 0.6, ParticleTypes.POOF, SoundEvents.PHANTOM_FLAP).dmg(0.6)).fly(5, 3.2, 0.3))));
        add(spec("duene_sandling", EntityTypes.SILVERFISH, "Sandling").hp(22).dmg(3.5).spd(0.31).size(2.0).xp(9)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().cube(Blocks.RED_SAND, 0, 0.17, 0, 0.3).spin(0.12).cube(Blocks.RED_SANDSTONE, 0.1, 0.28, 0.08, 0.16).rot(20, 40, 0).cube(Blocks.SHROOMLIGHT, 0.06, 0.22, 0.16, 0.05).mirror().glow(),
                        PowersNeuB.clump(3),
                        Moves.fight(Powers.fuse(Elem.SAND, 2.4), Moves.pounce(70, 1.3).dmg(0.7)).speed(1.1).gap(8, 16))));

        // ── Elite ──
        add(spec("duene_beast", EntityTypes.RAVAGER, "Lastbestie").hp(270).dmg(7).spd(0.25).size(0.95).arm(6).kb(0.9).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look()
                                .block(wool(DyeColor.RED), 0, 2.1, -0.2, 1.7, 0.16, 1.8)
                                .block(Blocks.BARREL, 0.75, 2.5, 0.2, 0.7, 0.7, 0.7).mirror().block(Blocks.ACACIA_PLANKS, 0, 2.6, -0.6, 1.0, 0.9, 0.8).block(Blocks.TERRACOTTA, 0.55, 2.55, -1.1, 0.5, 0.7, 0.5)
                                .block(Blocks.HAY_BLOCK, -0.55, 2.5, -1.1, 0.6, 0.6, 0.6).block(Blocks.ACACIA_FENCE, 0, 3.4, -0.6, 0.5, 1.0, 0.5).cube(Blocks.OCHRE_FROGLIGHT, 0, 4.0, -0.6, 0.35).glow().bob(0.06),
                        PowersNeuB.cargo(0.09, "duene_sandling", Blocks.BARREL),
                        Moves.fight(Powers.trample(130, 1, 13), Moves.slam(60, 3), Powers.cone(140, Elem.SAND, 7, 70), Moves.quake(150, 8)).gap(14, 24))));
        add(spec("duene_worm", EntityTypes.HUSK, "Dünenwurm").hp(230).dmg(6.5).spd(0.27).size(1.2).arm(7).kb(0.9).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost()
                                .block(Blocks.RED_SANDSTONE, 0, 0.4, 0, 1.1, 0.8, 1.1).sway(0, 0, 0, 5)
                                .block(Blocks.SMOOTH_RED_SANDSTONE, 0, 1.1, 0.1, 1.0, 0.7, 1.0).rot(0, 20, 0).sway(0, 0, 0, 8)
                                .block(Blocks.RED_SANDSTONE, 0, 1.7, 0.25, 0.9, 0.6, 0.9).sway(0, 0, 0, 11)
                                .block(Blocks.BONE_BLOCK, 0.35, 2.05, 0.75, 0.12, 0.12, 0.45).rot(-20, 0, 0).mirror()
                                .block(Blocks.BONE_BLOCK, 0, 2.25, 0.7, 0.12, 0.12, 0.45).rot(20, 0, 0).block(Blocks.NETHERRACK, 0, 2.0, 0.62, 0.5, 0.4, 0.2),
                        Moves.fight(PowersNeuB.serpent(150, 3, 2.8, Elem.SAND).weight(16), Moves.bite(44).range(0, 3).dmg(1.1), Powers.lob(110, Elem.SAND, 2, 2, Blocks.RED_SAND), Powers.sonic(150, 12)).gap(14, 22))));
        add(spec("duene_emir", EntityTypes.VINDICATOR, "Zollemir").hp(190).dmg(6.5).spd(0.27).size(1.25).arm(8).kb(0.5).xp(60).elite()
                .gear((m, r) -> { hand(m, Items.GOLDEN_AXE); off(m, Items.SHIELD); })
                .abilities(r -> list(hunt(), Powers.guard(120), Parts.look().block(Blocks.GOLD_BLOCK, 0, 2.1, 0, 0.62, 0.14, 0.62).block(wool(DyeColor.WHITE), 0, 2.25, 0, 0.56, 0.2, 0.56).item(Items.EMERALD, 0, 2.3, 0.34, 0.3).item(Items.GOLD_INGOT, 0.9, 1.4, 0, 0.45).orbit(0.1).ring(3),
                        Moves.fight(PowersNeuB.toll(170, 12).weight(14), Powers.summon(260, "duene_nomad", 2, 2), Moves.slash(44, 2.8, 120), Powers.sunder(120, 3), Powers.chain(140, Elem.LIGHT, 3)).gap(14, 22))));

        // ── Zwischenbosse ──
        add(spec("duene_mirage", EntityTypes.ILLUSIONER, "Die Fata Morgana").hp(560).dmg(7.5).spd(0.3).size(1.35).arm(6).xp(260).boss("YELLOW", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(wool(DyeColor.ORANGE), 0, 2.15, 0, 0.7, 0.2, 0.7)
                                .block(glass(DyeColor.LIGHT_BLUE), 0, 1.0, -0.4, 0.9, 1.5, 0.06).sway(0, 1.8, -0.35, 12)
                                .block(glass(DyeColor.ORANGE), 1.1, 1.2, 0, 0.16, 0.9, 0.5).orbit(0.06).ring(4)
                                .cube(Blocks.SHROOMLIGHT, 0, 2.75, 0, 0.3).glow().bob(0.12).phase(2, 9),
                        Moves.fight(
                                Moves.bolts(46, 3, 30, 0.8, ParticleTypes.SMALL_FLAME, SoundEvents.FIRECHARGE_USE),
                                PowersNeuB.footprints(200, 100, 3.2).weight(14),
                                PowersNeuB.oasis(280, 3, 12),
                                Powers.mirrors(320, "duene_x_fata", 3),
                                Powers.blinkStrike(100, Elem.FIRE, 3),
                                Powers.swap(180).then(Powers.pulse(0, Elem.FIRE, 4).wind(10), 0.9).phase(2),
                                Powers.spiral(170, Elem.FIRE, 2, 50).phase(3)
                        ).keep(4, 12).gap(9, 16).rage(0.3).on(2, PowersNeuB.oasis(1, 3, 12)).on(3, PowersNeuB.oasis(1, 4, 13)))));
        add(spec("duene_beetle", EntityTypes.RAVAGER, "Sonnenroller").hp(640).dmg(8).spd(0.26).size(0.9).arm(12).kb(1).xp(260).boss("RED", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Powers.guard(110), Parts.look()
                                .block(Blocks.LAPIS_BLOCK, 0, 2.0, -0.3, 1.7, 0.9, 2.2).block(Blocks.GOLD_BLOCK, 0, 2.5, -0.3, 0.12, 0.12, 2.2)
                                .block(Blocks.LAPIS_BLOCK, 0.5, 2.5, -0.4, 0.8, 0.3, 1.7).rot(0, 0, -12).mirror()
                                .block(Blocks.GOLD_BLOCK, 0, 2.2, 1.6, 0.24, 0.9, 0.24).rot(25, 0, 0)
                                .block(glass(DyeColor.YELLOW), 0.8, 2.7, -0.8, 1.2, 0.06, 1.4).flap(0.2, 2.6, -0.6, 16).mirror().phase(3, 9)
                                .cube(Blocks.SHROOMLIGHT, 0, 3.4, -0.3, 0.5).glow().spin(0.2).phase(2, 9),
                        Moves.fight(
                                PowersNeuB.sunball(220, Blocks.SHROOMLIGHT).weight(20),
                                Powers.trample(120, 1, 13),
                                Moves.bite(44).range(0, 3).then(Moves.slam(0, 3).wind(10), 0.5),
                                Powers.burrow(190, Elem.SAND, 3.6),
                                PowersNeuB.ridges(220, Elem.SAND, 3, 12, 2.4).phase(2),
                                Powers.rain(170, Elem.FIRE, 3).phase(2),
                                Powers.trample(150, 3, 13).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, Powers.nova(Elem.FIRE, 6)).on(3, PowersNeuB.sunball(1, Blocks.SHROOMLIGHT).then(PowersNeuB.sunball(0, Blocks.SHROOMLIGHT), 1)))));

        // ── Boss ──
        add(spec("duene_kalif", EntityTypes.HUSK, "Kalif des stehenden Sturms").hp(1500).dmg(10).spd(0.3).size(1.7).arm(10).kb(1).xp(900).boss("YELLOW", 5)
                .gear((m, r) -> { dye(m, 0xf0e0c0, 0xa02818, 0xd8a040, 0x5a2010); trim(m, TrimMaterials.GOLD, TrimPatterns.DUNE); hand(m, Items.GOLDEN_SWORD); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuB.stormWall(5, 17, 8, 60), Parts.look()
                                .block(wool(DyeColor.WHITE), 0, 2.05, 0, 0.75, 0.24, 0.75).block(wool(DyeColor.RED), 0, 2.25, 0, 0.55, 0.22, 0.55).item(Items.EMERALD, 0, 2.2, 0.4, 0.4).glow()
                                .block(wool(DyeColor.RED), 0, 0.95, -0.34, 0.85, 1.6, 0.07).sway(0, 1.8, -0.3, 10)
                                .block(Blocks.GOLD_BLOCK, 0.46, 1.6, 0, 0.36, 0.14, 0.42).mirror()
                                .block(Blocks.CUT_RED_SANDSTONE, 1.2, 1.0, 0, 0.3, 0.6, 0.3).rot(20, 0, 20).orbit(0.12).ring(4).phase(2, 9)
                                .block(glass(DyeColor.ORANGE), 1.6, 2.0, 0, 0.1, 0.7, 0.5).orbit(-0.18).ring(5).phase(4, 9),
                        Moves.fight(
                                Moves.slash(34, 3.2, 120).dmg(1.2).then(PowersNeuB.flank(0, 3), 0.5),
                                PowersNeuB.flank(80, 3).dmg(1.2),
                                Moves.dash(110, 2, 11).dmg(1.2),
                                Powers.quicksand(140, Elem.SAND, 3.8),
                                PowersNeuB.volleyRow(130, 7, 2.1),
                                PowersNeuB.phalanx(240, "duene_x_kalif", 4, 7).phase(2),
                                Powers.tornado(190, Elem.SAND, 3).phase(2),
                                PowersNeuB.ridges(230, Elem.SAND, 3, 14, 2.6).phase(2),
                                PowersNeuB.oasis(320, 3, 13).phase(3),
                                Powers.summon(280, "duene_nomad", 2, 3).phase(3),
                                PowersNeuB.serpent(240, 2, 3.2, Elem.SAND).phase(4),
                                PowersNeuB.eyeStorm(420, 3, 9).phase(4)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, PowersNeuB.eyeStorm(1, 3.4, 8)).on(3, Powers.dome("duene_x_pillar", 4, 8, 0xE8893C))
                                .on(4, PowersNeuB.phalanx(1, "duene_x_kalif", 6, 8)).on(5, PowersNeuB.eyeStorm(1, 2.8, 10)))));
    }
}
