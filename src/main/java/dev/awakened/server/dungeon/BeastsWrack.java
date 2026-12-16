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

/** Sternenwrack: verlorene Besatzung, Maschinen und der Kern des Schiffs. */
final class BeastsWrack {
    private BeastsWrack() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("wrack_x_pylon", "Feldpylon", 22, 3)
                .abilities(r -> list(Parts.look().block(Blocks.IRON_BLOCK, 0, 0.4, 0, 0.5, 0.8, 0.5).cube(glass(DyeColor.CYAN), 0, 1.3, 0, 0.6).glow().spin(0.12).ghost(),
                        Moves.fight(Moves.bolts(70, 1, 0, 0.7, ParticleTypes.ELECTRIC_SPARK, SoundEvents.FIREWORK_ROCKET_TWINKLE)).still())));
        add(spec("wrack_x_echo", EntityTypes.WITHER_SKELETON, "Nachhall des Kapitäns").hp(8).dmg(3).spd(0.3).size(1.2).xp(2)
                .gear((m, r) -> { dye(m, -1, 0x1c2f52, 0x1c2f52, 0x10182a); head(m, Items.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Moves.fight(Moves.slash(40, 2.4, 100).dmg(0.8)))));
        add(post("wrack_x_mender", "Nanitenboje", 18, 1)
                .abilities(r -> list(Parts.look().cube(conc(DyeColor.WHITE), 0, 0.7, 0, 0.5).bob(0.12).block(conc(DyeColor.RED), 0, 0.7, 0, 0.56, 0.14, 0.56).bob(0.12).ghost(),
                        Powers.mendAura(12, 0.012), Powers.shimmer(ParticleTypes.HAPPY_VILLAGER, 10, 0.3))));

        // ── Normale ──
        add(spec("wrack_drone", EntityTypes.BLAZE, "Wartungsdrohne").hp(24).dmg(3.5).spd(0.25).size(0.6).xp(12)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().cube(conc(DyeColor.LIGHT_GRAY), 0, 0.9, 0, 0.8).block(Blocks.REDSTONE_BLOCK, 0, 0.95, 0.42, 0.36, 0.2, 0.1).glow().ghost(),
                        Moves.fight(Moves.bolts(70, 2, 14, 0.75, ParticleTypes.ELECTRIC_SPARK, SoundEvents.SHULKER_SHOOT).dmg(0.9),
                                Moves.dash(130, 1, 8)).fly(6, 2, 0.24))));
        add(spec("wrack_crew", EntityTypes.ZOMBIE, "Verlorener Raumfahrer").hp(36).dmg(4).spd(0.27).xp(12)
                .gear((m, r) -> { dye(m, -1, 0xe8e8ea, 0xd2d2d6, 0x3a3f48); head(m, Items.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)); hand(m, Items.IRON_PICKAXE); })
                .abilities(r -> list(Parts.look().block(conc(DyeColor.WHITE), 0, 1.15, -0.3, 0.44, 0.6, 0.24),
                        Moves.fight(Moves.slash(34, 2.4, 90), Powers.grab(150, 24)), Powers.poolOnDeath(Elem.STEAM, 1.9, 0.35, 70))));
        add(spec("wrack_gunner", EntityTypes.PILLAGER, "Bordschütze").hp(28).dmg(4.5).spd(0.28).xp(14)
                .gear((m, r) -> { head(m, Items.STAINED_GLASS.pick(DyeColor.RED)); hand(m, Items.CROSSBOW); })
                .abilities(r -> list(Parts.look().block(Blocks.IRON_BLOCK, 0.36, 1.45, 0, 0.26, 0.16, 0.36).mirror(),
                        Moves.fight(Powers.snipe(90), Moves.bolts(60, 3, 22, 0.85, ParticleTypes.CRIT, SoundEvents.CROSSBOW_SHOOT).dmg(0.7),
                                Moves.slash(50, 2, 80).dmg(0.7)).keep(6, 14))));
        add(spec("wrack_crawler", EntityTypes.SPIDER, "Hüllenkriecher").hp(32).dmg(4).spd(0.33).size(0.9).xp(12)
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.IRON_BLOCK, 0, 0.85, -0.45, 0.95, 0.2, 1.0).rot(8, 0, 0).block(Blocks.REDSTONE_BLOCK, 0, 0.95, -0.7, 0.3, 0.14, 0.3).glow(),
                        Moves.fight(Moves.bite(36), Moves.pounce(90, 1.7).weight(14), Powers.lob(140, Elem.WEB, 1, 1.6, Blocks.COBWEB).dmg(0.5)).speed(1.1))));
        add(spec("wrack_shocker", EntityTypes.HUSK, "Kurzschluss").hp(40).dmg(4).spd(0.25).xp(14)
                .gear((m, r) -> { plate(m, Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS); trim(m, TrimMaterials.LAPIS, TrimPatterns.BOLT); })
                .abilities(r -> list(Parts.look().block(rod(), 0, 2.35, 0, 0.8, 0.8, 0.8), Powers.shimmer(ParticleTypes.ELECTRIC_SPARK, 6, 0.4),
                        Moves.fight(Powers.pulse(70, Elem.SPARK, 3.2), Powers.chain(110, Elem.SPARK, 3), Moves.slash(44, 2.2, 90).dmg(0.8)))));
        add(spec("wrack_mite", EntityTypes.ENDERMITE, "Splittermilbe").hp(24).dmg(4).spd(0.32).size(2.0).xp(9)
                .abilities(r -> list(Parts.look().cube(glass(DyeColor.PURPLE), 0, 0.28, -0.05, 0.22).rot(30, 40, 20).glow(),
                        Moves.fight(Powers.fuse(Elem.VOID, 2.4), Moves.pounce(60, 1.2).dmg(0.6)).speed(1.15).gap(6, 14))));

        // ── Elite ──
        add(spec("wrack_warden", EntityTypes.WITHER_SKELETON, "Schottwächter").hp(210).dmg(6.5).spd(0.25).size(1.3).arm(8).kb(0.6).xp(60).elite()
                .gear((m, r) -> { plate(m, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS); trim(m, TrimMaterials.REDSTONE, TrimPatterns.SENTRY); hand(m, Items.MACE); off(m, Items.SHIELD); })
                .abilities(r -> list(hunt(), Powers.guard(130), Parts.look().block(Blocks.IRON_TRAPDOOR, 0.1, 0.5, 0.75, 1.1, 1.1, 1.1).rot(-90, 0, 0).block(Blocks.IRON_BLOCK, 0.55, 1.75, 0, 0.36, 0.22, 0.46).mirror(),
                        Moves.fight(Moves.slam(60, 2.4).dmg(1.3), Powers.hook(120, 11), Powers.wall(200, Elem.IRON, 10, 3, Blocks.IRON_BLOCK), Moves.stab(50, 4).then(Moves.slash(0, 3, 160).wind(9), 0.6)).gap(14, 24))));
        add(spec("wrack_brute", EntityTypes.HUSK, "Exo-Lader").hp(250).dmg(7).spd(0.23).size(1.6).arm(6).kb(0.8).xp(60).elite()
                .gear((m, r) -> { dye(m, -1, 0xd9a400, 0x3a3a3a, 0x222222); head(m, Items.STAINED_GLASS.pick(DyeColor.ORANGE)); })
                .abilities(r -> list(hunt(), Parts.look().block(conc(DyeColor.YELLOW), 0.62, 1.35, 0, 0.4, 0.44, 0.5).mirror().block(Blocks.PISTON, 0.62, 0.75, 0.2, 0.4, 0.5, 0.5).mirror(),
                        Moves.fight(Powers.sunder(90, 3.2), Powers.lob(110, Elem.IRON, 2, 2.2, Blocks.BARREL), Moves.quake(140, 8).dmg(1.1), Powers.trample(190, 1, 13), Moves.slam(55, 2.6)).gap(14, 24))));
        add(spec("wrack_medic", EntityTypes.SKELETON, "Notarzt-Einheit").hp(140).dmg(4.5).spd(0.28).size(1.15).arm(3).xp(60).elite()
                .gear((m, r) -> { dye(m, -1, 0xffffff, 0xffffff, 0xb01818); head(m, Items.STAINED_GLASS.pick(DyeColor.WHITE)); hand(m, Items.BREEZE_ROD); })
                .abilities(r -> list(hunt(), Parts.look().block(conc(DyeColor.RED), 0, 1.15, -0.32, 0.14, 0.5, 0.1).block(conc(DyeColor.RED), 0, 1.15, -0.33, 0.5, 0.14, 0.1).cube(conc(DyeColor.WHITE), 0.7, 2.2, 0, 0.26).orbit(0.1),
                        Moves.fight(Powers.mend(70, 0.22).weight(20), Powers.totems(320, "wrack_x_mender", 2, 2, 3.5), Moves.bolts(60, 3, 26, 0.7, ParticleTypes.END_ROD, SoundEvents.BREEZE_SHOOT),
                                Powers.evade(90, Elem.STEAM, 3), Powers.pulse(120, Elem.STEAM, 3)).keep(7, 14).gap(12, 22))));

        // ── Zwischenbosse ──
        add(spec("wrack_captain", EntityTypes.WITHER_SKELETON, "Kapitän der Stille").hp(560).dmg(7.5).spd(0.3).size(1.4).arm(8).xp(260).boss("BLUE", 3)
                .gear((m, r) -> { dye(m, -1, 0x1c2f52, 0x1c2f52, 0x10182a); trim(m, TrimMaterials.GOLD, TrimPatterns.HOST); head(m, Items.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Powers.unstuck(), Parts.look()
                                .block(wool(DyeColor.BLUE), 0, 0.95, -0.3, 0.75, 1.35, 0.07).sway(0, 1.6, -0.25, 9)
                                .block(Blocks.GOLD_BLOCK, 0.42, 1.7, 0, 0.3, 0.1, 0.36).mirror()
                                .cube(Blocks.SEA_LANTERN, 1.1, 1.4, 0, 0.16).glow().orbit(0.09).ring(3),
                        Moves.fight(
                                Moves.slash(34, 3, 110).then(Moves.stab(0, 5).wind(8), 0.7),
                                Moves.dash(90, 2, 9).dmg(1.2),
                                Powers.snipe(110).weight(8),
                                Powers.mirrors(340, "wrack_x_echo", 3),
                                Powers.timeBubble(200, 3.2).phase(2),
                                Powers.soulChain(260, 0x7FB8FF).phase(2),
                                Powers.summon(320, "wrack_crew", 2, 3).phase(2),
                                Powers.blinkStrike(120, Elem.VOID, 3).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, Powers.nova(Elem.VOID, 5)).on(3, Powers.mirrors(340, "wrack_x_echo", 4)))));
        add(spec("wrack_reactor", EntityTypes.SKELETON, "Instabiler Reaktor").hp(620).dmg(7).spd(0).size(1.8).arm(6).kb(1).xp(260).boss("GREEN", 3)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.IRON_BLOCK, 0, 0.15, 0, 1.3, 0.3, 1.3)
                                .block(glass(DyeColor.LIME), 0, 1.05, 0, 0.7, 1.4, 0.7).glow()
                                .block(Blocks.SEA_LANTERN, 0, 1.05, 0, 0.35, 1.2, 0.35).glow().pulse(0.15)
                                .block(Blocks.IRON_BLOCK, 0, 1.9, 0, 1.0, 0.22, 1.0)
                                .block(conc(DyeColor.YELLOW), 0.75, 1.0, 0, 0.18, 1.5, 0.18).ring(3)
                                .cube(Blocks.REDSTONE_BLOCK, 1.15, 1.2, 0, 0.22).glow().orbit(0.16).ring(2).phase(2, 9),
                        Powers.aura(Elem.ACID, 1.9, 0.25),
                        Moves.fight(
                                Powers.beam(150, Elem.SPARK, 2, 16, 2.6, 90, true),
                                Powers.ringShot(80, Elem.ACID, 12, 2),
                                Powers.polarity(240, 0xFF3030, 0x3060FF, 11),
                                Powers.rain(130, Elem.ACID, 3),
                                Powers.pulse(90, Elem.SPARK, 4.5),
                                Powers.spiral(160, Elem.SPARK, 2, 60).phase(2),
                                Powers.summon(300, "wrack_drone", 2, 3).phase(2),
                                Powers.doom(420, Elem.ACID, 0.07, 9).phase(3)
                        ).still().gap(14, 24).on(2, Powers.dome("wrack_x_pylon", 3, 7, 0x40FF60)).on(3, Powers.doom(420, Elem.ACID, 0.07, 9)))));

        // ── Boss ──
        // Archenwaechter (God-Nebendungeon "Die verlassene Arche"): Waffen und Phasen steuert Arche selbst
        add(spec("arche_waechter", EntityTypes.WITHER_SKELETON, "Der Archenwächter").hp(2400).dmg(9).spd(0.3).size(2.4).arm(10).kb(1).xp(1600).boss("RED", 3)
                .gear((m, r) -> { plate(m, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS); trim(m, TrimMaterials.AMETHYST, TrimPatterns.EYE); hand(m, Items.NETHERITE_SWORD); })
                .abilities(r -> list(Powers.unstuck(), Parts.look()
                                .block(Blocks.WITHER_SKELETON_SKULL, 0.55, 1.62, -0.05, 0.42, 0.42, 0.42).mirror()
                                .block(Blocks.NETHERITE_BLOCK, 0.52, 1.42, 0, 0.3, 0.12, 0.42).mirror()
                                .block(wool(DyeColor.BLACK), 0, 0.95, -0.32, 0.8, 1.4, 0.07).sway(0, 1.6, -0.28, 9)
                                .cube(glass(DyeColor.PURPLE), 0.95, 1.9, 0, 0.18).glow().orbit(0.08).ring(3),
                        Moves.fight(Moves.slash(30, 3.2, 120).then(Moves.stab(0, 4).wind(8), 0.5), Moves.slam(70, 2.8)).gap(12, 20))));
        add(spec("wrack_core", EntityTypes.BLAZE, "Das Sternenherz").hp(1400).dmg(9).spd(0.25).size(2.0).arm(8).kb(1).xp(900).boss("PURPLE", 5)
                .after((m, r) -> { ghost(m); fireproof(m); })
                .abilities(r -> list(Parts.look().ghost()
                                .cube(Blocks.SHROOMLIGHT, 0, 1.0, 0, 0.8).glow().spin(0.1)
                                .cube(glass(DyeColor.ORANGE), 0, 1.0, 0, 1.15).spin(-0.07).rot(35, 0, 35)
                                .block(Blocks.IRON_BLOCK, 1.2, 1.0, 0, 0.22, 0.7, 0.5).rot(0, 0, 20).orbit(0.06).ring(4)
                                .block(Blocks.NETHERITE_BLOCK, 1.6, 1.6, 0, 0.3, 0.16, 0.3).orbit(-0.1).ring(3).phase(2, 9)
                                .cube(Blocks.AMETHYST_BLOCK, 0.9, 0.2, 0, 0.24).glow().orbit(0.17).ring(3).phase(4, 9),
                        Powers.shimmer(ParticleTypes.END_ROD, 4, 0.8), Powers.orbitBlades(2.4, 0.6),
                        Moves.fight(
                                Moves.bolts(50, 5, 60, 0.75, ParticleTypes.FLAME, SoundEvents.BLAZE_SHOOT),
                                Powers.cone(110, Elem.FIRE, 9, 60),
                                Powers.seekers(120, Elem.VOID, 3, Blocks.AMETHYST_BLOCK),
                                Moves.dash(100, 2, 10).dmg(1.2),
                                Powers.beam(190, Elem.LIGHT, 3, 18, 2.2, 100, true).phase(2),
                                Powers.implode(200, Elem.VOID, 6).phase(2),
                                Powers.crossBeams(170, Elem.LIGHT, 3, 18).phase(3),
                                Powers.safeZones(300, Elem.FIRE, 3, 13).phase(3),
                                Powers.spiral(150, Elem.FIRE, 3, 70).phase(4),
                                Powers.polarity(300, 0xFF8030, 0x8040FF, 12).phase(4),
                                Powers.barrage(160, Elem.FIRE, 10, 2.2).phase(5)
                        ).fly(4, 0.2, 0.2).gap(7, 13).rage(0.2).range(48)
                                .on(2, Powers.nova(Elem.VOID, 6)).on(3, Powers.dome("wrack_x_pylon", 4, 8, 0xFFB040))
                                .on(4, Powers.doom(500, Elem.FIRE, 0.06, 9)).on(5, Powers.nova(Elem.FIRE, 7)))));
    }
}
