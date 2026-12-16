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

/** Uhrwerkfestung: Zinnsoldaten, Federn, Dampf und der Regent der letzten Stunde. */
final class BeastsCog {
    private BeastsCog() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("cog_x_turret", "Federgeschütz", 20, 3.5)
                .abilities(r -> list(Parts.look().ghost().block(copper(), 0, 0.35, 0, 0.6, 0.7, 0.6).block(Blocks.DISPENSER, 0, 0.95, 0, 0.55, 0.55, 0.7),
                        Moves.fight(Moves.bolts(44, 1, 0, 0.9, ParticleTypes.CRIT, SoundEvents.DISPENSER_LAUNCH), Powers.lob(110, Elem.IRON, 1, 1.8, Blocks.IRON_BLOCK).dmg(0.9)).still().gap(8, 14))));
        add(post("cog_x_chime", "Nebenglocke", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.GOLD_BLOCK, 0, 1.0, 0, 0.6, 0.8, 0.6).sway(0, 1.7, 0, 14).glow(),
                        Powers.mendAura(16, 0.01),
                        Moves.fight(Powers.ringShot(90, Elem.LIGHT, 8, 1)).still())));
        add(post("cog_x_hour", "Stundenpfeiler", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.GOLD_BLOCK, 0, 0.5, 0, 0.45, 1.0, 0.45).item(Items.CLOCK, 0, 1.5, 0, 0.9).spin(0.08).glow(),
                        Moves.fight(Moves.bolts(80, 1, 0, 0.6, ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_CHIME)).still())));

        // ── Normale ──
        add(spec("cog_soldier", EntityTypes.SKELETON, "Zinnsoldat").hp(36).dmg(4).spd(0.26).arm(4).xp(12)
                .gear((m, r) -> { plate(m, Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS); trim(m, TrimMaterials.REDSTONE, TrimPatterns.SENTRY); hand(m, Items.COPPER_SWORD); off(m, Items.SHIELD); })
                .abilities(r -> list(Parts.look().block(Blocks.GOLD_BLOCK, 0, 1.15, -0.35, 0.5, 0.16, 0.08).roll(0.2),
                        Powers.guard(100), Moves.fight(Moves.stab(32, 3).then(Moves.slash(0, 2.4, 100).wind(8), 0.45), Moves.slash(44, 2.4, 110)))));
        add(spec("cog_spider", EntityTypes.SPIDER, "Federspinne").hp(34).dmg(4).spd(0.33).size(0.9).xp(13)
                .abilities(r -> list(hunt(), Parts.look().block(copper(), 0, 0.75, -0.4, 0.9, 0.35, 0.9).block(Blocks.GOLD_BLOCK, 0, 1.05, -0.4, 0.55, 0.14, 0.55).spin(0.3),
                        Moves.fight(Moves.pounce(60, 1.8), Powers.mines(150, 2, copper()).dmg(0.9), Moves.bite(34)))));
        add(spec("cog_rifle", EntityTypes.PILLAGER, "Automatenschütze").hp(30).dmg(4.5).spd(0.27).arm(3).xp(14)
                .gear((m, r) -> { head(m, Items.COPPER_BULB.waxed().unaffected()); hand(m, Items.CROSSBOW); })
                .abilities(r -> list(Parts.look().block(Blocks.GOLD_BLOCK, 0, 1.2, -0.35, 0.5, 0.16, 0.08).roll(0.2),
                        Moves.fight(Moves.bolts(50, 2, 8, 1.0, ParticleTypes.CRIT, SoundEvents.CROSSBOW_SHOOT).wind(10).then(Moves.bolts(0, 2, 8, 1.0, ParticleTypes.CRIT, SoundEvents.CROSSBOW_SHOOT).wind(8), 0.6),
                                Powers.snipe(110), Moves.slash(60, 2, 80).dmg(0.7)).keep(7, 15))));
        add(spec("cog_bomber", EntityTypes.ZOMBIE, "Sprengmeister").hp(34).dmg(4.5).spd(0.26).xp(14)
                .gear((m, r) -> { dye(m, -1, 0x5a3a20, 0x3a2614, 0x201408); head(m, Items.TNT); })
                .abilities(r -> list(hunt(), Parts.look().cube(Blocks.TNT, 0, 1.1, -0.35, 0.42),
                        Moves.fight(Powers.lob(64, Elem.FIRE, 1, 2.4, Blocks.TNT), Powers.mines(160, 3, Blocks.TNT), Moves.slash(50, 2, 90).dmg(0.7)).keep(5, 11),
                        Powers.burstOnDeath(Elem.FIRE, 3, 1.4))));
        add(spec("cog_lancer", EntityTypes.WITHER_SKELETON, "Lanzenautomat").hp(44).dmg(5).spd(0.28).arm(5).xp(16)
                .gear((m, r) -> { plate(m, Items.COPPER_HELMET, Items.IRON_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS); trim(m, TrimMaterials.COPPER, TrimPatterns.BOLT); hand(m, Items.COPPER_SPEAR); })
                .abilities(r -> list(Parts.look().block(copper(), 0.42, 1.75, 0, 0.3, 0.3, 0.3).mirror(),
                        Moves.fight(Powers.trample(120, 1, 12).weight(16), Moves.stab(34, 4.2)))));
        add(spec("cog_drone", EntityTypes.BLAZE, "Zahnraddrohne").hp(26).dmg(4).spd(0.25).size(0.6).xp(12)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().cube(bulb(), 0, 0.9, 0, 0.6).block(Blocks.GOLD_BLOCK, 0, 1.35, 0, 1.3, 0.1, 0.22).spin(0.5),
                        Moves.fight(Powers.lob(80, Elem.STEAM, 1, 2, Blocks.IRON_BLOCK), Moves.dash(90, 1, 7), Moves.bolts(60, 1, 0, 0.8, ParticleTypes.CRIT, SoundEvents.DISPENSER_LAUNCH)).fly(5, 2.4, 0.26))));

        // ── Elite ──
        add(spec("cog_titan", EntityTypes.IRON_GOLEM, "Dampftitan").hp(260).dmg(7.5).spd(0.23).size(1.2).arm(8).kb(1).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(copper(), 0.8, 2.35, 0, 0.6, 0.5, 0.6).mirror().block(Blocks.FURNACE, 0, 1.75, 0.3, 0.8, 0.7, 0.5).block(grate(), 0.3, 2.7, -0.4, 0.3, 0.9, 0.3),
                        Powers.shimmer(ParticleTypes.CAMPFIRE_COSY_SMOKE, 14, 0.3),
                        Moves.fight(Moves.slam(54, 3), Powers.cone(120, Elem.STEAM, 7, 70), Powers.sunder(110, 3.5), Moves.quake(150, 9)).gap(14, 24))));
        add(spec("cog_smith", EntityTypes.VINDICATOR, "Waffenschmied").hp(190).dmg(6.5).spd(0.26).size(1.3).arm(5).kb(0.4).xp(60).elite()
                .gear((m, r) -> hand(m, Items.MACE))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.ANVIL, 0, 1.25, -0.45, 0.6, 0.6, 0.6).cube(Blocks.MAGMA_BLOCK, 0.9, 1.5, 0, 0.2).glow().orbit(0.1).ring(2),
                        Moves.fight(Powers.totems(260, "cog_x_turret", 1, 2, 3), Powers.mend(110, 0.2), Powers.sunder(90, 3), Powers.fissure(150, Elem.FIRE, 3, 9), Moves.slam(60, 2.4)).gap(14, 22))));
        add(spec("cog_judge", EntityTypes.WITHER_SKELETON, "Der Richter").hp(200).dmg(6.5).spd(0.25).size(1.35).arm(6).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, 0x101010, 0x1a1a1a, 0x101010, 0x0a0a0a); trim(m, TrimMaterials.GOLD, TrimPatterns.EYE); hand(m, Items.GOLDEN_SWORD); })
                .abilities(r -> list(hunt(), Parts.look().item(Items.CLOCK, 0, 2.9, 0, 0.8).spin(0.06).glow().block(Blocks.GOLD_BLOCK, 0.95, 1.6, 0, 0.5, 0.06, 0.5).bob(0.1).mirror(),
                        Moves.fight(Powers.gaze(130), Powers.markBomb(150, Elem.LIGHT, 2), Powers.sigils(110, Elem.LIGHT), Moves.slash(40, 2.8, 120)).gap(12, 20))));

        // ── Zwischenbosse ──
        add(spec("cog_marshal", EntityTypes.WITHER_SKELETON, "Marschall Taktschlag").hp(600).dmg(8).spd(0.28).size(1.5).arm(9).kb(0.8).xp(260).boss("RED", 3)
                .gear((m, r) -> { plate(m, Items.COPPER_HELMET, Items.IRON_CHESTPLATE, Items.COPPER_LEGGINGS, Items.IRON_BOOTS); trim(m, TrimMaterials.GOLD, TrimPatterns.HOST); hand(m, Items.IRON_SPEAR); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Powers.rally(14), Powers.guard(90), Parts.look()
                                .block(wool(DyeColor.RED), 0, 1.0, -0.32, 0.8, 1.4, 0.07).sway(0, 1.7, -0.3, 9)
                                .block(Blocks.GOLD_BLOCK, 0, 2.5, 0, 0.12, 0.5, 0.5)
                                .block(wool(DyeColor.RED), 0, 2.8, -0.05, 0.1, 0.3, 0.7)
                                .block(Blocks.GOLD_BLOCK, 0.46, 1.8, 0, 0.36, 0.12, 0.42).mirror()
                                .block(copper(), 0, 1.35, -0.4, 0.6, 0.16, 0.1).roll(0.2),
                        Moves.fight(
                                Moves.stab(34, 5).then(Moves.slash(0, 3.4, 150).wind(9), 0.7),
                                Powers.trample(120, 2, 13),
                                Powers.wall(170, Elem.IRON, 14, 3.2, copper()),
                                Powers.summon(240, "cog_soldier", 3, 4),
                                Moves.bolts(80, 5, 50, 0.9, ParticleTypes.CRIT, SoundEvents.CROSSBOW_SHOOT),
                                Powers.markBomb(170, Elem.FIRE, 2).phase(2),
                                Powers.barrage(180, Elem.IRON, 8, 2.2).phase(2),
                                Powers.sunder(90, 4).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, Powers.totems(1, "cog_x_turret", 3, 3, 6)).on(3, Powers.wall(1, Elem.IRON, 16, 3, copper()).then(Powers.wall(0, Elem.IRON, 16, 3, copper()), 1)))));
        add(spec("cog_bell", EntityTypes.SKELETON, "Die Stundenglocke").hp(640).dmg(7.5).spd(0).size(1.9).arm(8).kb(1).xp(260).boss("YELLOW", 3)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.GOLD_BLOCK, 0, 1.0, 0, 1.0, 1.0, 1.0)
                                .block(Blocks.GOLD_BLOCK, 0, 0.45, 0, 1.3, 0.2, 1.3)
                                .block(Blocks.GOLD_BLOCK, 0, 1.6, 0, 0.7, 0.3, 0.7)
                                .cube(Blocks.IRON_BLOCK, 0, 0.25, 0, 0.3).sway(0, 1.6, 0, 22)
                                .block(copper(), 0.95, 1.0, 0, 0.2, 2.0, 0.2).mirror()
                                .block(copper(), 0, 2.05, 0, 2.1, 0.2, 0.24)
                                .item(Items.CLOCK, 1.3, 1.3, 0, 0.5).glow().orbit(0.08).ring(4).phase(2, 9),
                        Moves.fight(
                                Powers.stillness(150, 2).weight(16),
                                Powers.ringShot(80, Elem.LIGHT, 14, 3),
                                Moves.quake(110, 11).then(Moves.quake(0, 11).wind(9), 0.6),
                                Powers.sonic(100, 18),
                                Powers.timeBubble(160, 3.2),
                                Powers.summon(260, "cog_soldier", 2, 3).phase(2),
                                Powers.crossBeams(180, Elem.LIGHT, 3, 16).phase(2),
                                Powers.stillness(260, 4).phase(3)
                        ).still().gap(10, 18).on(2, Powers.dome("cog_x_chime", 3, 7, 0xFFD040)).on(3, Powers.safeZones(400, Elem.LIGHT, 3, 12)))));

        // ── Boss ──
        add(spec("cog_regent", EntityTypes.WITHER_SKELETON, "Regent der letzten Stunde").hp(1500).dmg(10).spd(0.29).size(1.8).arm(12).kb(1).xp(900).boss("YELLOW", 5)
                .gear((m, r) -> { plate(m, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS); trim(m, TrimMaterials.COPPER, TrimPatterns.SILENCE); hand(m, Items.GOLDEN_SPEAR); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.GOLD_BLOCK, 0, 1.9, -0.7, 0.14, 1.9, 0.1).roll(0.02)
                                .block(Blocks.GOLD_BLOCK, 0, 1.9, -0.72, 1.3, 0.14, 0.1).roll(0.1)
                                .item(Items.CLOCK, 0, 1.9, -0.66, 1.6)
                                .block(Blocks.GOLD_BLOCK, 0.26, 2.55, 0, 0.12, 0.4, 0.12).ring(5)
                                .block(copper(), 1.3, 1.2, 0, 0.5, 0.12, 0.5).orbit(0.1).ring(2).phase(2, 9)
                                .cube(Blocks.REDSTONE_BLOCK, 1.5, 1.8, 0, 0.2).glow().orbit(-0.16).ring(2).phase(4, 9),
                        Moves.fight(
                                Moves.slash(34, 3.6, 130).dmg(1.2).then(Moves.stab(0, 6).wind(8), 0.6),
                                Moves.slam(70, 3.2).dmg(1.4),
                                Moves.dash(100, 2, 11).dmg(1.2),
                                Powers.timeBubble(150, 3.6),
                                Powers.summon(260, "cog_soldier", 2, 4),
                                Powers.beam(200, Elem.LIGHT, 2, 18, 2.4, 110, false).phase(2),
                                Powers.stillness(220, 2).phase(2),
                                Powers.blinkStrike(100, Elem.LIGHT, 3.4).phase(2),
                                Powers.crossBeams(180, Elem.LIGHT, 4, 18).phase(3),
                                Powers.rewind(420, 0.05, 7, 0.06).phase(3),
                                Powers.safeZones(300, Elem.LIGHT, 3, 14).phase(4),
                                Powers.spiral(170, Elem.LIGHT, 3, 70).phase(4),
                                Powers.markBomb(170, Elem.FIRE, 3).phase(5)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, Powers.nova(Elem.LIGHT, 6)).on(3, Powers.dome("cog_x_hour", 4, 8, 0xFFD040))
                                .on(4, Powers.stillness(1, 3)).on(5, Powers.doom(500, Elem.LIGHT, 0.06, 9)))));
    }
}
