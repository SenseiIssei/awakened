package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import dev.awakened.server.mobs.PowersNeuA;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;

import static dev.awakened.server.dungeon.Bestiary.*;

/** Kettengefaengnis: Waerter, Fesseln, Fallbeile und ein Direktor, der alles sieht. */
final class BeastsKette {
    private BeastsKette() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("kette_x_ball", "Eisenkugel", 18, 2)
                .abilities(r -> list(Parts.look().ghost().cube(Blocks.ANVIL, 0, 0.45, 0, 0.8).block(Blocks.IRON_CHAIN, 0, 1.0, 0, 0.6, 0.6, 0.6))));
        add(post("kette_x_anchor", "Kettenanker", 34, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.CHISELED_DEEPSLATE, 0, 0.4, 0, 0.9, 0.8, 0.9).block(Blocks.IRON_CHAIN, 0.2, 1.2, 0, 0.6, 1.2, 0.6).rot(0, 0, 25).block(Blocks.IRON_CHAIN, -0.2, 1.2, 0, 0.6, 1.2, 0.6).rot(0, 0, -25).cube(Blocks.SOUL_LANTERN, 0, 1.9, 0, 0.5),
                        Moves.fight(Moves.bolts(110, 1, 0, 0.6, ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.CHAIN_HIT).dmg(0.6)).still().gap(30, 50))));

        add(spec("kette_x_rat", EntityTypes.SILVERFISH, "Rattenjunges").hp(10).dmg(2.5).spd(0.38).size(1.6).xp(2)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(rat(), Moves.fight(Moves.bite(30)).speed(1.2))));

        // ── Normale ──
        add(spec("kette_inmate", EntityTypes.ZOMBIE, "Sträfling").hp(40).dmg(4.5).spd(0.27).xp(13)
                .gear((m, r) -> dye(m, -1, 0xd0803a, 0xd0803a, -1))
                .abilities(r -> list(hunt(), Powers.zeal(), Parts.look().block(Blocks.IRON_CHAIN, 0.36, 0.5, 0.1, 0.4, 0.9, 0.4).rot(0, 0, 20).cube(Blocks.ANVIL, 0.6, 0.2, 0.1, 0.4),
                        Moves.fight(PowersNeuA.anchorSwing(130, 1.6, 3.6, 30, Blocks.ANVIL).dmg(1), Moves.slash(32, 2.3, 110), Moves.pounce(90, 1.6)))));
        add(spec("kette_warder", EntityTypes.VINDICATOR, "Wärter").hp(44).dmg(4.5).spd(0.26).arm(4).xp(14)
                .gear((m, r) -> { hand(m, Items.IRON_AXE); head(m, Items.IRON_HELMET); })
                .abilities(r -> list(hunt(), Powers.guard(110), Parts.look().block(Blocks.IRON_BLOCK, 0.25, 1.0, 0.5, 0.7, 1.15, 0.1).block(Blocks.GOLD_BLOCK, -0.3, 0.85, 0.2, 0.06, 0.3, 0.12).sway(-0.3, 1.0, 0.2, 14),
                        Moves.fight(Moves.stab(34, 2.8).then(Moves.slash(0, 2.4, 100).wind(8), 0.4), Powers.summon(260, "kette_inmate", 1, 2).weight(5), PowersNeuA.cage(170, 1, 2.6).dmg(0.9).weight(6)))));
        add(spec("kette_hound", EntityTypes.SPIDER, "Kettenhund").hp(36).dmg(4.5).spd(0.34).size(0.75).xp(13)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost()
                                .block(wool(DyeColor.BLACK), 0, 0.75, -0.1, 0.65, 0.6, 1.3)
                                .block(wool(DyeColor.GRAY), 0, 1.0, 0.75, 0.5, 0.5, 0.5)
                                .block(wool(DyeColor.BLACK), 0, 0.88, 1.12, 0.28, 0.26, 0.34)
                                .block(Blocks.IRON_BLOCK, 0, 0.88, 0.52, 0.58, 0.58, 0.12)
                                .block(wool(DyeColor.BLACK), 0.22, 0.24, 0.35, 0.18, 0.5, 0.18).bob(0.06).mirror()
                                .block(wool(DyeColor.BLACK), 0.22, 0.24, -0.55, 0.18, 0.5, 0.18).bob(0.06).mirror()
                                .block(wool(DyeColor.GRAY), 0, 1.05, -0.9, 0.12, 0.12, 0.5).sway(0, 0.9, -0.7, 24)
                                .cube(Blocks.REDSTONE_BLOCK, 0.15, 1.08, 1.0, 0.09).glow().mirror(),
                        Moves.fight(Moves.bite(28).then(Moves.bite(0).wind(8), 0.5), Moves.pounce(60, 1.6), Moves.dash(110, 1, 8)).speed(1.1).gap(10, 20), PowersNeuA.tether(9))));
        add(spec("kette_chainer", EntityTypes.SKELETON, "Fesselwerfer").hp(32).dmg(4.5).spd(0.26).arm(3).xp(15)
                .gear((m, r) -> { dye(m, 0x2a2c32, 0x3a3c44, 0x2a2c32, 0x14161a); trim(m, TrimMaterials.IRON, TrimPatterns.WARD); hand(m, Items.IRON_CHAIN); })
                .abilities(r -> list(Parts.look().block(Blocks.IRON_CHAIN, 0.2, 1.2, -0.25, 0.5, 1.0, 0.5).rot(0, 0, 40).mirror(),
                        Moves.fight(PowersNeuA.recall(70, Items.IRON_CHAIN, 1).weight(14), Powers.hook(110, 12), PowersNeuA.shackle(150, "kette_x_ball", 1).weight(12), Moves.slash(60, 2, 90).dmg(0.7)).keep(5, 12))));
        add(spec("kette_rat", EntityTypes.SILVERFISH, "Zellenratte").hp(24).dmg(3.5).spd(0.36).size(2.2).xp(10)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(rat(),
                        Moves.fight(Moves.bite(26), Powers.burrow(130, Elem.IRON, 1.5).dmg(1), Powers.summon(200, "kette_x_rat", 2, 2).weight(4)).speed(1.15).gap(8, 18), Powers.rend())));
        add(spec("kette_executioner", EntityTypes.WITHER_SKELETON, "Henkersknecht").hp(46).dmg(5).spd(0.26).arm(3).kb(0.3).xp(16)
                .gear((m, r) -> { dye(m, 0x14080a, 0x1a1a1e, 0x14080a, 0x0a0606); hand(m, Items.NETHERITE_AXE); })
                .abilities(r -> list(hunt(), Parts.look().block(wool(DyeColor.BLACK), 0, 2.02, 0, 0.62, 0.6, 0.62).cube(Blocks.REDSTONE_BLOCK, 0.13, 2.05, 0.3, 0.08).glow().mirror(),
                        Moves.fight(PowersNeuA.behead(70, 6).weight(16), Moves.slash(38, 2.8, 120), Powers.hook(140, 9)))));

        // ── Elite ──
        add(spec("kette_jailer", EntityTypes.PIGLIN_BRUTE, "Der Kerkermeister").hp(220).dmg(6.5).spd(0.27).size(1.35).arm(6).kb(0.5).xp(60).elite()
                .gear((m, r) -> { plate(m, null, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.IRON_BOOTS); hand(m, Items.IRON_CHAIN); })
                .abilities(r -> list(hunt(), Parts.look().item(Items.TRIAL_KEY, 0.4, 0.8, 0.1, 0.5).sway(0.4, 1.0, 0.1, 16).item(Items.TRIAL_KEY, 0.5, 0.75, -0.1, 0.5).sway(0.5, 1.0, -0.1, 12).block(Blocks.SPAWNER, 0, 1.4, -0.5, 0.75, 0.75, 0.5),
                        Moves.fight(PowersNeuA.cage(130, 2, 2.6).weight(14), PowersNeuA.shackle(150, "kette_x_ball", 1), Powers.summon(230, "kette_inmate", 2, 3), Moves.slash(38, 3, 130), Powers.sunder(120, 3.2)).gap(12, 20))));
        add(spec("kette_torturer", EntityTypes.ILLUSIONER, "Der Foltermeister").hp(190).dmg(6.5).spd(0.27).size(1.25).arm(4).kb(0.4).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(wool(DyeColor.BLACK), 0, 2.0, 0, 0.6, 0.5, 0.6).block(Blocks.MAGMA_BLOCK, 0.5, 1.2, 0.5, 0.1, 0.1, 0.9).glow(),
                        Moves.fight(PowersNeuA.lash(110).weight(12), Powers.mend(110, 0.22), Powers.soulChain(150, 0xC04040), Powers.markBomb(150, Elem.FIRE, 1), Moves.stab(40, 4.5), Powers.cone(130, Elem.FIRE, 6, 50)).gap(12, 20), Powers.touch(Elem.FIRE))));
        add(spec("kette_golem", EntityTypes.IRON_GOLEM, "Eiserne Jungfrau").hp(250).dmg(7.5).spd(0.23).size(1.1).arm(8).kb(1).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Powers.guard(330), Parts.look().ghost()
                                .block(Blocks.IRON_BLOCK, 0, 1.1, -0.2, 1.2, 2.2, 0.6)
                                .block(Blocks.CONCRETE.pick(DyeColor.GRAY), 0.5, 1.1, 0.3, 0.5, 2.1, 0.14).rot(0, 28, 0).mirror()
                                .block(Blocks.POINTED_DRIPSTONE, 0.25, 1.5, 0.2, 0.2, 0.5, 0.2).rot(90, 0, 0).mirror()
                                .block(Blocks.POINTED_DRIPSTONE, 0.25, 0.8, 0.2, 0.2, 0.5, 0.2).rot(90, 0, 0).mirror()
                                .block(Blocks.IRON_BLOCK, 0, 2.5, 0, 0.6, 0.7, 0.6)
                                .cube(Blocks.SOUL_LANTERN, 0, 1.2, 0.2, 0.6).glow(),
                        Moves.fight(PowersNeuA.maiden(80, 7).weight(20), Moves.slam(70, 2.8), Moves.quake(160, 8), Powers.trample(150, 1, 10)).gap(14, 22))));

        // ── Zwischenbosse ──
        // Vier Kettenanker daempfen ihn: jeder gebrochene macht ihn verwundbarer, aber wilder.
        add(spec("kette_shackled", EntityTypes.WITHER_SKELETON, "Der Vielfach Gefesselte").hp(640).dmg(7.5).spd(0.28).size(1.65).arm(7).kb(1).xp(260).boss("WHITE", 3)
                .gear((m, r) -> { dye(m, -1, -1, 0x4a3a2a, -1); hand(m, Items.MACE); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), PowersNeuA.chained("kette_x_anchor", 4, 8), Parts.look()
                                .block(Blocks.IRON_CHAIN, 0.4, 1.4, 0, 0.8, 1.4, 0.8).rot(0, 0, 35).mirror()
                                .block(Blocks.IRON_CHAIN, 0, 0.9, 0.2, 0.9, 1.0, 0.9).rot(0, 0, 80)
                                .block(Blocks.IRON_BLOCK, 0.45, 0.95, 0, 0.3, 0.16, 0.3).mirror()
                                .block(Blocks.IRON_BLOCK, 0, 1.78, 0, 0.5, 0.14, 0.5)
                                .block(Blocks.SPAWNER, 0, 2.0, 0, 0.66, 0.62, 0.66)
                                .cube(Blocks.ANVIL, 1.6, 0.8, 0, 0.4).orbit(0.12).ring(3).phase(2, 9),
                        Moves.fight(
                                Moves.slam(46, 3).dmg(1.2).then(Moves.slam(0, 3).wind(10), 0.5),
                                PowersNeuA.anchorSwing(120, 3, 6.4, 60, Blocks.ANVIL).weight(14),
                                PowersNeuA.recall(90, Items.IRON_CHAIN, 3),
                                Powers.hook(100, 13),
                                PowersNeuA.shackle(170, "kette_x_ball", 2),
                                Moves.quake(130, 10).phase(2),
                                Powers.trample(130, 2, 11).phase(2),
                                PowersNeuA.anchors(150, 4).phase(3),
                                Moves.whirl(140, 3.4, 40).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, PowersNeuA.anchorSwing(1, 3, 7.5, 90, Blocks.ANVIL)).on(3, Moves.quake(1, 12).then(Moves.quake(0, 12).wind(9), 1)))));
        // Zeugenstand: in den eigenen Kreis. Fallbeile im Takt. Waehrend er schweigt, kommt jeder Schlag zurueck.
        add(spec("kette_judge", EntityTypes.STRAY, "Der Stumme Richter").hp(580).dmg(7.5).spd(0.26).size(1.6).arm(8).kb(0.9).xp(260).boss("PURPLE", 3)
                .gear((m, r) -> { dye(m, 0xe8e4dc, 0x14141a, 0x14141a, 0x0a0a0e); trim(m, TrimMaterials.QUARTZ, TrimPatterns.SILENCE); hand(m, Items.MACE); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(wool(DyeColor.WHITE), 0.28, 2.0, -0.05, 0.16, 0.7, 0.4).mirror()
                                .block(wool(DyeColor.WHITE), 0, 2.25, -0.05, 0.6, 0.2, 0.5)
                                .block(Blocks.IRON_BLOCK, 0, 1.75, 0.24, 0.3, 0.1, 0.06)
                                .block(wool(DyeColor.BLACK), 0, 0.8, -0.3, 1.0, 1.5, 0.06).sway(0, 1.5, -0.28, 8)
                                .block(Blocks.GOLD_BLOCK, 1.2, 2.2, 0, 0.5, 0.06, 0.5).bob(0.14).mirror()
                                .block(Blocks.GOLD_BLOCK, 0, 2.75, 0, 2.4, 0.08, 0.08)
                                .block(Blocks.IRON_BLOCK, 1.5, 1.6, 0, 0.5, 0.7, 0.06).orbit(0.07).ring(3).phase(2, 9),
                        Moves.fight(
                                Moves.slam(60, 2.8),
                                PowersNeuA.witness(190, 56, 8).weight(15),
                                PowersNeuA.guillotines(200, 5, 7, 11).weight(13),
                                Powers.reflect(210, 50),
                                Powers.sigils(120, Elem.LIGHT),
                                Moves.bolts(70, 3, 30, 0.8, ParticleTypes.ENCHANTED_HIT, SoundEvents.AMETHYST_BLOCK_CHIME),
                                Powers.polarity(260, 0xF0F0F0, 0x303038, 12).phase(2),
                                PowersNeuA.behead(90, 8).phase(2),
                                PowersNeuA.cage(160, 2, 2.6).phase(3)
                        ).gap(10, 16).rage(0.3).on(2, PowersNeuA.guillotines(1, 8, 9, 13)).on(3, PowersNeuA.witness(1, 48, 8).then(PowersNeuA.witness(0, 48, 8), 1)))));

        // ── Boss ──
        // Suchlichter meiden (Saeulen decken), Angekettete durch Zerschlagen der Kugel befreien, Fallbeile im Takt, Kaefigtueren finden.
        add(spec("kette_direktor", EntityTypes.VINDICATOR, "Der Direktor").hp(1550).dmg(10).spd(0.29).size(1.7).arm(12).kb(1).xp(900).boss("WHITE", 5)
                .gear((m, r) -> hand(m, Items.NETHERITE_SPEAR))
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.CONCRETE.pick(DyeColor.BLACK), 0, 2.05, 0, 0.8, 0.12, 0.8)
                                .block(Blocks.CONCRETE.pick(DyeColor.GRAY), 0, 2.2, 0, 0.6, 0.24, 0.6)
                                .block(Blocks.GOLD_BLOCK, 0, 2.2, 0.31, 0.18, 0.16, 0.05)
                                .cube(Blocks.OCHRE_FROGLIGHT, 0.12, 1.75, 0.3, 0.1).glow().mirror()
                                .block(wool(DyeColor.BLACK), 0, 0.9, -0.3, 1.0, 1.6, 0.07).sway(0, 1.6, -0.28, 8)
                                .block(Blocks.IRON_BLOCK, 0.46, 1.55, 0, 0.36, 0.14, 0.44).mirror()
                                .item(Items.TRIAL_KEY, 0.45, 0.85, 0.1, 0.5).sway(0.45, 1.0, 0.1, 16)
                                .block(Blocks.IRON_CHAIN, 1.3, 1.3, 0, 0.8, 1.3, 0.8).orbit(0.07).ring(4).phase(2, 9)
                                .cube(Blocks.SOUL_LANTERN, 1.7, 2.4, 0, 0.6).glow().orbit(-0.05).ring(3).phase(3, 9)
                                .block(Blocks.IRON_BLOCK, 2.0, 1.4, 0, 0.6, 1.0, 0.06).orbit(0.1).ring(4).phase(5, 9),
                        Moves.fight(
                                Moves.stab(32, 5.5).then(Moves.slash(0, 3.5, 140).wind(8), 0.6),
                                Moves.slam(66, 3.2).dmg(1.4),
                                PowersNeuA.searchlight(240, 1, 200, "kette_inmate", 3).weight(14),
                                PowersNeuA.shackle(140, "kette_x_ball", 2).weight(13),
                                PowersNeuA.recall(100, Items.IRON_CHAIN, 3),
                                Powers.hook(110, 14).then(Moves.slam(0, 3).wind(9), 0.7),
                                PowersNeuA.cage(160, 2, 2.7).phase(2),
                                Powers.summon(260, "kette_inmate", 2, 4).phase(2),
                                PowersNeuA.guillotines(220, 5, 9, 13).phase(2).weight(12),
                                PowersNeuA.behead(90, 9).phase(3),
                                PowersNeuA.witness(260, 54, 9).phase(3),
                                PowersNeuA.searchlight(260, 2, 180, "kette_hound", 3).phase(4),
                                Powers.beam(200, Elem.LIGHT, 2, 18, 2.2, 100, true).phase(4),
                                PowersNeuA.anchorSwing(150, 3, 7, 60, Blocks.ANVIL).phase(5)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, PowersNeuA.guillotines(1, 8, 9, 13)).on(3, Powers.dome("kette_x_anchor", 4, 8, 0x9AA0AA))
                                .on(4, PowersNeuA.searchlight(1, 3, 260, "kette_hound", 4)).on(5, Powers.doom(500, Elem.IRON, 0.06, 9)))));
    }

    private static Parts.Look rat() {
        return Parts.look().ghost()
                .block(wool(DyeColor.GRAY), 0, 0.14, 0, 0.22, 0.18, 0.36)
                .block(wool(DyeColor.LIGHT_GRAY), 0, 0.16, 0.22, 0.14, 0.14, 0.18)
                .block(wool(DyeColor.PINK), 0, 0.1, -0.28, 0.04, 0.04, 0.3).sway(0, 0.1, -0.16, 20)
                .block(wool(DyeColor.PINK), 0.06, 0.25, 0.2, 0.07, 0.07, 0.03).mirror();
    }
}
