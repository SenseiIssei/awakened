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

/** Himmelswerft: Takler, Kanonen, Wind und der Admiral, der das Wetter befehligt. */
final class BeastsWerft {
    private BeastsWerft() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("werft_x_rod", "Blitzableiter", 22, 3)
                .abilities(r -> list(Parts.look().ghost().block(rod(), 0, 1.4, 0, 0.8, 1.4, 0.8).block(copper(), 0, 0.35, 0, 0.5, 0.7, 0.5),
                        Powers.shimmer(ParticleTypes.ELECTRIC_SPARK, 12, 0.2),
                        Moves.fight(Moves.bolts(110, 1, 0, 0.7, ParticleTypes.ELECTRIC_SPARK, SoundEvents.FIREWORK_ROCKET_TWINKLE).dmg(0.6)).still().gap(30, 50))));
        add(post("werft_x_keg", "Pulverfass", 18, 4)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.BARREL, 0, 0.5, 0, 0.85, 1.0, 0.85).cube(Blocks.REDSTONE_BLOCK, 0, 1.1, 0, 0.16).glow().pulse(0.3),
                        PowersNeuA.countdown(170, Elem.FIRE, 5, 1.6))));

        // ── Normale ──
        add(spec("werft_rigger", EntityTypes.VINDICATOR, "Takler").hp(36).dmg(4.5).spd(0.29).xp(13)
                .gear((m, r) -> hand(m, Items.IRON_AXE))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.HAY_BLOCK, 0.2, 1.1, 0.2, 0.16, 0.6, 0.16).rot(0, 0, 35).block(Blocks.HAY_BLOCK, 0, 0.95, 0, 0.62, 0.1, 0.4).block(wool(DyeColor.RED), 0, 1.78, 0, 0.56, 0.12, 0.56),
                        Moves.fight(PowersNeuA.ropeSwing(90).weight(16), Moves.slash(34, 2.4, 110).then(Moves.slash(0, 2.4, 110).wind(8), 0.4)))));
        add(spec("werft_gunner", EntityTypes.PILLAGER, "Bordkanonier").hp(34).dmg(4.5).spd(0.24).arm(2).xp(14)
                .gear((m, r) -> { head(m, Items.IRON_HELMET); hand(m, Items.CROSSBOW); })
                .abilities(r -> list(Parts.look().block(Blocks.COAL_BLOCK, 0.45, 1.35, 0.25, 0.3, 0.3, 1.0).block(Blocks.IRON_BLOCK, 0.45, 1.35, 0.75, 0.36, 0.36, 0.12),
                        Moves.fight(PowersNeuA.cannonball(84, 2).weight(16), Powers.lob(110, Elem.FIRE, 1, 2, Blocks.COAL_BLOCK), Moves.slash(60, 2, 90).dmg(0.7)).keep(7, 15))));
        add(spec("werft_gull", EntityTypes.PHANTOM, "Sturmmöwe").hp(24).dmg(4).spd(0.3).size(0.75).xp(12)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(conc(DyeColor.WHITE), 0, 0.35, 0, 0.42, 0.36, 0.9)
                                .block(conc(DyeColor.WHITE), 0, 0.62, 0.48, 0.3, 0.3, 0.32)
                                .block(conc(DyeColor.ORANGE), 0, 0.58, 0.74, 0.12, 0.1, 0.26)
                                .block(conc(DyeColor.LIGHT_GRAY), 0.65, 0.42, 0, 0.95, 0.07, 0.5).flap(0.2, 0.4, 0, 30).mirror()
                                .block(conc(DyeColor.GRAY), 0, 0.38, -0.55, 0.34, 0.06, 0.34),
                        Moves.fight(PowersNeuA.snatch(90).weight(14), Moves.dash(70, 1, 8), Moves.bolts(80, 3, 24, 0.8, ParticleTypes.WHITE_ASH, SoundEvents.PARROT_FLY).dmg(0.6)).fly(5, 2.6, 0.3))));
        add(spec("werft_deckhand", EntityTypes.ZOMBIE, "Pulverträger").hp(38).dmg(4.5).spd(0.27).xp(14)
                .gear((m, r) -> dye(m, 0x2a3a5a, 0x8a3028, 0x2a3a5a, 0x1a1410))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.BARREL, 0, 1.2, -0.42, 0.55, 0.7, 0.5).cube(Blocks.REDSTONE_BLOCK, 0, 1.62, -0.42, 0.1).glow().pulse(0.3),
                        Moves.fight(PowersNeuA.barrels(90, 2, Blocks.BARREL), Moves.slash(44, 2.2, 100), Powers.fuse(Elem.FIRE, 3).below(0.4).weight(40)),
                        Powers.burstOnDeath(Elem.FIRE, 2.6, 1.1))));
        add(spec("werft_kite", EntityTypes.BLAZE, "Drachensegler").hp(28).dmg(4).spd(0.25).size(0.6).xp(15)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(wool(DyeColor.LIGHT_BLUE), 0, 1.7, -0.1, 1.7, 1.7, 0.08).rot(25, 0, 45)
                                .block(Blocks.STRIPPED_SPRUCE_LOG, 0, 1.7, -0.02, 0.08, 2.4, 0.08).rot(25, 0, 0)
                                .block(wool(DyeColor.WHITE), 0, 0.6, 0, 0.4, 0.9, 0.3)
                                .block(wool(DyeColor.RED), 0, 0.35, -0.7, 0.1, 0.1, 1.2).sway(0, 0.9, -0.2, 22),
                        Moves.fight(PowersNeuA.tailwind(120, 12).weight(14), Moves.bolts(64, 3, 30, 0.8, ParticleTypes.CLOUD, SoundEvents.WIND_CHARGE_THROW), Powers.tornado(180, Elem.STEAM, 1)).fly(6, 2.6, 0.24))));
        add(spec("werft_cutter", EntityTypes.SKELETON, "Seilkapper").hp(30).dmg(4.5).spd(0.31).xp(15)
                .gear((m, r) -> { dye(m, 0x14202c, 0x1c2c3c, 0x14202c, 0x0a1016); hand(m, Items.SHEARS); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.HAY_BLOCK, 0.25, 0.9, -0.15, 0.1, 0.8, 0.1).rot(20, 0, 0),
                        Moves.fight(Powers.stalk(130), PowersNeuA.cargo(110, 1, Blocks.BARREL).weight(13), Moves.stab(34, 2.8), Powers.evade(80, Elem.IRON, 2)))));

        // ── Elite ──
        add(spec("werft_bosun", EntityTypes.PIGLIN_BRUTE, "Der Bootsmann").hp(210).dmg(6.5).spd(0.28).size(1.3).arm(5).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, 0x1c2c4a, 0x1c2c4a, 0xe0dcd0, 0x14100c); trim(m, TrimMaterials.GOLD, TrimPatterns.COAST); hand(m, Items.IRON_CHAIN); })
                .abilities(r -> list(hunt(), Powers.rally(12), Parts.look().item(Items.GOAT_HORN, 0.3, 1.25, 0.28, 0.4).block(Blocks.GOLD_BLOCK, 0.36, 1.5, 0, 0.3, 0.08, 0.36).mirror(),
                        Moves.fight(Moves.stab(40, 5).then(Moves.slash(0, 3, 150).wind(9), 0.6), PowersNeuA.keelhaul(150, 11, 50), Powers.summon(260, "werft_rigger", 2, 3), PowersNeuA.ropeSwing(110)).gap(12, 20))));
        add(spec("werft_anchor", EntityTypes.HUSK, "Ankerträger").hp(250).dmg(7).spd(0.23).size(1.5).arm(7).kb(0.9).xp(60).elite()
                .gear((m, r) -> plate(m, Items.IRON_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.ANVIL, 0, 1.4, -0.5, 0.9, 0.9, 0.9).rot(0, 0, 25).block(Blocks.IRON_CHAIN, 0.3, 1.1, 0.2, 0.5, 1.2, 0.5).rot(0, 0, 40),
                        Moves.fight(PowersNeuA.anchorSwing(130, 2.6, 5.4, 50, Blocks.ANVIL).weight(14), PowersNeuA.anchors(140, 1), Moves.slam(60, 2.6), Powers.sunder(120, 3.2)).gap(14, 22))));
        add(spec("werft_stormcaller", EntityTypes.EVOKER, "Donnerrufer").hp(170).dmg(6).spd(0.26).size(1.25).arm(3).kb(0.3).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(conc(DyeColor.GRAY), 0.5, 2.7, 0, 0.7, 0.3, 0.5).orbit(0.03).ring(3).cube(Blocks.SEA_LANTERN, 0, 2.7, 0, 0.18).glow().pulse(0.4),
                        Moves.fight(PowersNeuA.trail(110, Elem.SPARK, 9).weight(14), Powers.tornado(150, Elem.SPARK, 2), Powers.chain(120, Elem.SPARK, 4), Powers.pulse(90, Elem.SPARK, 3.6), Moves.bolts(60, 3, 36, 0.8, ParticleTypes.ELECTRIC_SPARK, SoundEvents.FIREWORK_ROCKET_TWINKLE)).keep(6, 14).gap(12, 20))));

        // ── Zwischenbosse ──
        // Kielholen (Schaden am Boss befreit), Breitseiten im Wechsel, Pulverfaesser rechtzeitig zerschlagen.
        add(spec("werft_quartermaster", EntityTypes.VINDICATOR, "Quartiermeister Kielholer").hp(620).dmg(8).spd(0.29).size(1.5).arm(8).kb(0.8).xp(260).boss("BLUE", 3)
                .gear((m, r) -> hand(m, Items.IRON_SPEAR))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(conc(DyeColor.BLUE), 0, 2.02, 0, 0.75, 0.14, 0.75)
                                .block(conc(DyeColor.BLUE), 0, 2.2, 0, 0.5, 0.26, 0.5)
                                .block(Blocks.GOLD_BLOCK, 0, 2.14, 0.3, 0.3, 0.1, 0.1)
                                .block(wool(DyeColor.BLUE), 0, 0.95, -0.28, 0.7, 1.2, 0.06).sway(0, 1.5, -0.26, 8)
                                .block(Blocks.IRON_CHAIN, 0.4, 1.0, 0.1, 0.4, 1.0, 0.4).sway(0.4, 1.4, 0.1, 12)
                                .block(Blocks.BARREL, 1.4, 0.9, 0, 0.45, 0.5, 0.45).orbit(0.06).ring(3).phase(2, 9),
                        Moves.fight(
                                Moves.stab(34, 5).then(Moves.slash(0, 3.2, 140).wind(9), 0.6),
                                PowersNeuA.keelhaul(120, 13, 70).weight(13),
                                PowersNeuA.broadside(170, 3, 7, 13),
                                PowersNeuA.barrels(90, 3, Blocks.BARREL),
                                PowersNeuA.ropeSwing(110),
                                Powers.summon(250, "werft_rigger", 2, 3).phase(2),
                                PowersNeuA.cargo(130, 4, Blocks.BARREL).phase(2),
                                Powers.totems(260, "werft_x_keg", 3, 3, 6).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, Powers.totems(1, "werft_x_keg", 3, 3, 6)).on(3, PowersNeuA.broadside(1, 5, 9, 14)))));
        // Leuchtfeuer: im kreisenden Licht bleiben. Boe: hinter den Segeln stehen. Bugwelle mit Luecke.
        add(spec("werft_figurehead", EntityTypes.WITHER_SKELETON, "Die Galionsfigur").hp(580).dmg(7.5).spd(0.28).size(1.6).arm(9).kb(1).xp(260).boss("WHITE", 3)
                .after((m, r) -> { ghost(m); fireproof(m); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look().ghost()
                                .block(Blocks.STRIPPED_SPRUCE_LOG, 0, 1.5, 0, 0.55, 1.0, 0.4)
                                .block(Blocks.STRIPPED_BIRCH_LOG, 0, 2.2, 0.02, 0.42, 0.42, 0.42)
                                .block(Blocks.GOLD_BLOCK, 0, 2.5, -0.02, 0.5, 0.12, 0.5)
                                .block(Blocks.HAY_BLOCK, 0, 2.0, -0.26, 0.44, 0.8, 0.14).sway(0, 2.4, -0.2, 8)
                                .block(Blocks.DARK_OAK_PLANKS, 0, 0.55, 0.1, 0.5, 1.1, 1.0).rot(18, 0, 0)
                                .block(Blocks.DARK_OAK_PLANKS, 0, 0.5, 0.8, 0.3, 0.5, 0.9).rot(-20, 0, 0)
                                .block(wool(DyeColor.WHITE), 0.75, 1.8, -0.3, 0.9, 1.0, 0.06).rot(0, 0, 25).flap(0.2, 1.7, -0.2, 16).mirror()
                                .cube(Blocks.SEA_LANTERN, 0, 1.6, 0.26, 0.22).glow().pulse(0.2)
                                .cube(Blocks.LANTERN, 1.5, 1.6, 0, 0.5).orbit(0.06).ring(3).phase(2, 9),
                        Moves.fight(
                                Moves.slash(34, 3, 130).then(Moves.slam(0, 2.8).wind(10), 0.5),
                                Powers.trample(120, 2, 13),
                                Powers.wall(150, Elem.WATER, 14, 3.2, Blocks.BLUE_ICE),
                                PowersNeuA.lighthouse(280, 170, 80, 15).weight(14),
                                PowersNeuA.gale(230, 3, 110, 14).weight(13),
                                Powers.lure(190, Elem.WATER).phase(2),
                                Powers.seekers(130, Elem.LIGHT, 2, Blocks.SEA_LANTERN).phase(2),
                                PowersNeuA.trail(120, Elem.SPARK, 10).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, PowersNeuA.lighthouse(1, 200, 74, 15)).on(3, PowersNeuA.gale(1, 3, 150, 14)))));

        // ── Boss ──
        // Wind schiebt (Segel als Deckung), Anker schlagen ein und werden zurueckgerissen, Blitzableiter, Breitseiten.
        add(spec("werft_admiral", EntityTypes.WITHER_SKELETON, "Admiral Windbruch").hp(1500).dmg(10).spd(0.29).size(1.75).arm(11).kb(1).xp(900).boss("BLUE", 5)
                .gear((m, r) -> { dye(m, -1, 0x16264a, 0xe8e4da, 0x100c0a); trim(m, TrimMaterials.GOLD, TrimPatterns.HOST); hand(m, Items.GOLDEN_SWORD); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(conc(DyeColor.BLUE), 0, 2.15, 0, 1.15, 0.12, 0.5)
                                .block(conc(DyeColor.BLUE), 0, 2.35, 0, 0.6, 0.34, 0.4)
                                .block(Blocks.GOLD_BLOCK, 0, 2.3, 0.22, 0.4, 0.14, 0.06)
                                .item(Items.FEATHER, 0.3, 2.7, 0, 0.6).sway(0.3, 2.4, 0, 12)
                                .block(Blocks.GOLD_BLOCK, 0.46, 1.62, 0, 0.4, 0.1, 0.46).mirror()
                                .block(wool(DyeColor.BLUE), 0, 0.95, -0.3, 0.95, 1.5, 0.07).sway(0, 1.6, -0.28, 10)
                                .block(wool(DyeColor.WHITE), 1.15, 1.9, -0.45, 1.5, 1.3, 0.06).rot(0, 0, 18).flap(0.2, 1.6, -0.4, 14).mirror().phase(2, 9)
                                .block(Blocks.ANVIL, 1.5, 1.0, 0, 0.5, 0.5, 0.5).orbit(0.09).ring(2).phase(3, 9)
                                .block(rod(), 0.5, 2.9, -0.3, 0.6, 0.9, 0.6).orbit(0.05).ring(3).phase(4, 9),
                        Moves.fight(
                                Moves.slash(32, 3.5, 130).dmg(1.2).then(Moves.stab(0, 6).wind(8), 0.6),
                                Moves.dash(100, 2, 11).dmg(1.2),
                                PowersNeuA.anchors(120, 3).weight(13),
                                PowersNeuA.broadside(190, 3, 9, 15),
                                PowersNeuA.gale(260, 4, 120, 16).weight(13),
                                PowersNeuA.ropeSwing(120),
                                Powers.summon(260, "werft_rigger", 2, 4).phase(2),
                                Powers.chain(120, Elem.SPARK, 4.5).phase(2),
                                PowersNeuA.rods(280, "werft_x_rod", 4, 7).phase(2).weight(12),
                                PowersNeuA.trail(130, Elem.SPARK, 12).phase(3),
                                PowersNeuA.cargo(140, 5, Blocks.BARREL).phase(3),
                                PowersNeuA.keelhaul(170, 14, 60).phase(4),
                                Powers.tornado(190, Elem.SPARK, 3).phase(4),
                                PowersNeuA.anchors(150, 6).phase(5)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, PowersNeuA.gale(1, 4, 140, 16)).on(3, PowersNeuA.broadside(1, 6, 9, 15))
                                .on(4, PowersNeuA.rods(1, "werft_x_rod", 4, 7)).on(5, Powers.doom(500, Elem.SPARK, 0.06, 9)))));
    }
}
