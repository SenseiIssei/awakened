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

/** Blutkathedrale: Orden, Chor und die Blutende Heilige. */
final class BeastsBlood {
    private BeastsBlood() {}

    static void register() {
        // ── Hilfsgegner ──
        add(spec("blood_x_singer", EntityTypes.STRAY, "Chorstimme").hp(34).dmg(4).spd(0.24).size(1.05).xp(6)
                .gear((m, r) -> { dye(m, 0x5a0a14, 0x8a1020, 0x8a1020, 0x3a060c); trim(m, TrimMaterials.GOLD, TrimPatterns.VEX); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.GOLD_BLOCK, 0, 2.3, 0, 0.5, 0.06, 0.5).spin(0.05).glow(),
                        Powers.mendAura(14, 0.006),
                        Moves.fight(Moves.bolts(64, 3, 40, 0.55, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_FLUTE.value()), Powers.sonic(140, 12).dmg(0.8)).keep(6, 12))));
        add(spec("blood_x_echo", EntityTypes.STRAY, "Abbild der Heiligen").hp(8).dmg(3).spd(0.28).size(1.5).xp(2)
                .gear((m, r) -> { dye(m, 0xf2eee6, 0xf2eee6, 0xf2eee6, 0xc8c2b4); hand(m, Items.GOLDEN_SWORD); })
                .abilities(r -> list(hunt(), Moves.fight(Moves.slash(40, 2.6, 110).dmg(0.8)))));
        add(post("blood_x_urn", "Blutgefäß", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.DECORATED_POT, 0, 0.55, 0, 0.9, 1.0, 0.9).cube(Blocks.REDSTONE_BLOCK, 0, 1.3, 0, 0.35).glow().pulse(0.2),
                        Powers.mendAura(18, 0.008), Powers.poolOnDeath(Elem.BLOOD, 2.4, 0.4, 80),
                        Moves.fight(Powers.pulse(100, Elem.BLOOD, 3)).still())));

        // ── Normale ──
        add(spec("blood_acolyte", EntityTypes.VINDICATOR, "Blutakolyth").hp(36).dmg(4.5).spd(0.28).xp(13)
                .gear((m, r) -> { hand(m, Items.IRON_SWORD); head(m, Items.REDSTONE_BLOCK); })
                .abilities(r -> list(hunt(), Moves.fight(Moves.slash(32, 2.5, 100).then(Moves.stab(0, 3).wind(8), 0.4), Powers.rain(150, Elem.BLOOD, 1).dmg(0.35)), Powers.touch(Elem.BLOOD))));
        add(spec("blood_hound", EntityTypes.RAVAGER, "Bluthund").hp(40).dmg(4.5).spd(0.33).size(0.45).xp(13)
                .abilities(r -> list(hunt(), Parts.look().block(terra(DyeColor.RED), 0, 2.2, -0.2, 0.4, 0.7, 1.8),
                        Powers.leech(0.04), Moves.fight(Moves.bite(30).then(Moves.bite(0).wind(8), 0.5), Moves.pounce(70, 1.6), Moves.dash(110, 1, 8)).speed(1.15).gap(10, 20))));
        add(spec("blood_bat", EntityTypes.PHANTOM, "Blutschwinge").hp(24).dmg(4).spd(0.3).size(0.75).xp(11)
                .abilities(r -> list(Parts.look().cube(Blocks.REDSTONE_BLOCK, 0, 0.35, 0.2, 0.16).glow(),
                        Powers.leech(0.06), Moves.fight(Moves.dash(60, 2, 8), Powers.sonic(130, 10).dmg(0.7), Moves.bolts(70, 2, 16, 0.8, red(), SoundEvents.BAT_TAKEOFF)).fly(5, 2, 0.3))));
        add(spec("blood_flagellant", EntityTypes.HUSK, "Geißler").hp(52).dmg(4).spd(0.26).xp(14)
                .gear((m, r) -> { dye(m, 0x3a0a0a, -1, 0x2a0808, -1); hand(m, Items.IRON_CHAIN); })
                .abilities(r -> list(hunt(), Powers.zeal(), Moves.fight(Moves.whirl(110, 2.2, 24).dmg(0.8), Moves.slash(26, 2.8, 140)).gap(8, 18))));
        add(spec("blood_thrall", EntityTypes.ZOMBIE, "Kettenknecht").hp(44).dmg(4).spd(0.26).xp(13)
                .gear((m, r) -> { dye(m, -1, 0x5a4a3a, 0x4a3a2e, -1); hand(m, Items.IRON_CHAIN); })
                .abilities(r -> list(hunt(), Powers.link(6), Parts.look().block(Blocks.IRON_CHAIN, 0, 1.0, 0.1, 0.9, 1.1, 0.9).rot(0, 0, 40),
                        Moves.fight(Powers.hook(110, 8), Moves.slash(36, 2.4, 120), Powers.grab(150, 20)))));
        add(spec("blood_archer", EntityTypes.BOGGED, "Dornenschütze").hp(30).dmg(4.5).spd(0.28).xp(14)
                .gear((m, r) -> { dye(m, 0x6a0c16, 0x4a0810, 0x3a060c, 0x200406); hand(m, Items.BOW); })
                .abilities(r -> list(Moves.fight(Moves.bolts(44, 1, 0, 1.2, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.ARROW_SHOOT).dmg(1.1), Moves.bolts(90, 5, 44, 0.85, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT).dmg(0.7),
                        Powers.lob(140, Elem.BLOOD, 2, 1.8, Blocks.REDSTONE_BLOCK).dmg(0.8), Powers.evade(80, Elem.IRON, 2)).keep(7, 15), Powers.touch(Elem.BLOOD))));

        // ── Elite ──
        add(spec("blood_inquisitor", EntityTypes.WITHER_SKELETON, "Inquisitor").hp(210).dmg(6.5).spd(0.28).size(1.3).arm(7).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, 0x14080a, 0x7a0c18, 0x14080a, 0x14080a); trim(m, TrimMaterials.GOLD, TrimPatterns.WARD); hand(m, Items.GOLDEN_AXE); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.GOLD_BLOCK, 0, 1.5, -0.35, 0.12, 0.8, 0.06).block(Blocks.GOLD_BLOCK, 0, 1.6, -0.35, 0.5, 0.12, 0.06),
                        Moves.fight(Powers.hook(100, 12).then(Moves.slash(0, 3, 120).wind(9).dmg(1.2), 0.8), Powers.sigils(120, Elem.FIRE), Powers.sunder(90, 3), Powers.markBomb(170, Elem.FIRE, 1)).gap(12, 20), Powers.touch(Elem.BLOOD))));
        add(spec("blood_butcher", EntityTypes.PIGLIN_BRUTE, "Schlächter").hp(250).dmg(7.5).spd(0.28).size(1.45).arm(4).kb(0.6).xp(60).elite()
                .gear((m, r) -> { dye(m, -1, 0xb8a898, -1, -1); hand(m, Items.NETHERITE_AXE); })
                .abilities(r -> list(hunt(), Powers.leech(0.03), Parts.look().block(Blocks.IRON_CHAIN, 0.4, 0.95, 0.15, 0.6, 0.8, 0.6).sway(0.4, 1.3, 0.15, 12).block(wool(DyeColor.RED), 0, 0.9, 0.28, 0.5, 0.8, 0.05),
                        Moves.fight(Powers.hook(90, 11).then(Moves.slam(0, 2.6).wind(9), 0.7), Moves.whirl(120, 2.8, 34), Powers.trample(170, 1, 12), Moves.slash(38, 2.8, 120).dmg(1.2)).gap(12, 20).rage(0.4))));
        add(spec("blood_nun", EntityTypes.WITCH, "Blutnonne").hp(150).dmg(5.5).spd(0.26).size(1.2).arm(3).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.GOLD_BLOCK, 0.36, 2.55, 0, 0.1, 0.06, 0.4).orbit(0.05).ring(4),
                        Moves.fight(Powers.mend(70, 0.2), Powers.soulChain(160, 0xC01030), Powers.seekers(110, Elem.BLOOD, 2, Blocks.REDSTONE_BLOCK), Powers.rain(150, Elem.BLOOD, 2), Powers.devour(260, 0.3)).keep(6, 13).gap(12, 20))));

        // ── Zwischenbosse ──
        add(spec("blood_choir", EntityTypes.EVOKER, "Der Blutchor").hp(540).dmg(7).spd(0.26).size(1.45).arm(6).kb(0.8).xp(260).boss("RED", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(wool(DyeColor.RED), 0, 1.0, -0.35, 0.8, 1.5, 0.07).sway(0, 1.7, -0.3, 8)
                                .block(Blocks.GOLD_BLOCK, 0.4, 2.45, 0, 0.1, 0.08, 0.5).orbit(0.04).ring(4)
                                .cube(Blocks.NOTE_BLOCK, 1.3, 1.3, 0, 0.3).orbit(0.09).ring(3),
                        Moves.fight(
                                Powers.summon(200, "blood_x_singer", 3, 3).weight(16),
                                Moves.bolts(56, 5, 60, 0.6, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_BELL.value()),
                                Powers.sonic(100, 16),
                                Powers.lure(190, Elem.BLOOD),
                                Powers.ringShot(120, Elem.BLOOD, 12, 2),
                                Powers.devour(240, 0.06).phase(2),
                                Powers.sigils(130, Elem.BLOOD).phase(2),
                                Powers.stillness(240, 2).phase(3)
                        ).keep(5, 12).gap(9, 16).on(2, Powers.safeZones(400, Elem.BLOOD, 3, 12)).on(3, Powers.doom(500, Elem.BLOOD, 0.07, 9)))));
        add(spec("blood_gargoyle", EntityTypes.WITHER_SKELETON, "Wächter des Portals").hp(600).dmg(8).spd(0.29).size(1.6).arm(12).kb(1).xp(260).boss("WHITE", 3)
                .gear((m, r) -> { dye(m, 0x6a6a6a, 0x5c5c5c, 0x525252, 0x484848); hand(m, Items.STONE_AXE); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.DEEPSLATE_TILES, 0.95, 1.9, -0.35, 1.2, 0.9, 0.12).rot(0, 0, 22).flap(0.25, 1.7, -0.3, 26).mirror()
                                .block(Blocks.POLISHED_DEEPSLATE, 1.5, 2.2, -0.35, 0.7, 0.5, 0.1).rot(0, 0, 40).flap(0.25, 1.7, -0.3, 26).mirror()
                                .block(Blocks.POINTED_DRIPSTONE, 0.25, 2.6, 0, 0.6, 0.6, 0.6).mirror()
                                .block(Blocks.POLISHED_DEEPSLATE, 0, 0.6, -0.6, 0.2, 0.2, 1.0).sway(0, 0.7, -0.2, 14),
                        Moves.fight(
                                Moves.slash(34, 3.2, 120).then(Moves.slam(0, 2.8).wind(10), 0.5),
                                Moves.pounce(80, 3).range(3, 14).dmg(1.4),
                                Powers.cone(130, Elem.FIRE, 8, 60),
                                Powers.statue(260, 70, 0.04, 5),
                                Moves.dash(110, 2, 10),
                                Powers.fissure(150, Elem.IRON, 6, 11).phase(2),
                                Powers.barrage(180, Elem.IRON, 8, 2.2).phase(2),
                                Powers.burrow(220, Elem.IRON, 4).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, Powers.nova(Elem.IRON, 6)).on(3, Powers.statue(1, 60, 0.03, 7)))));

        // ── Boss ──
        add(spec("blood_saint", EntityTypes.STRAY, "Die Blutende Heilige").hp(1550).dmg(10).spd(0.29).size(1.7).arm(10).kb(1).xp(900).boss("RED", 5)
                .gear((m, r) -> { dye(m, 0xf2eee6, 0xf2eee6, 0xf2eee6, 0xc8c2b4); trim(m, TrimMaterials.GOLD, TrimPatterns.SPIRE); hand(m, Items.GOLDEN_SWORD); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Powers.leech(0.004), Parts.look()
                                .block(conc(DyeColor.WHITE), 1.0, 1.7, -0.3, 1.5, 0.5, 0.08).rot(0, 0, 25).flap(0.2, 1.4, -0.3, 18).mirror()
                                .block(conc(DyeColor.RED), 0.9, 1.25, -0.32, 1.2, 0.4, 0.08).rot(0, 0, -5).flap(0.2, 1.2, -0.3, 14).mirror()
                                .block(Blocks.GOLD_BLOCK, 0.42, 2.3, 0, 0.08, 0.08, 0.5).orbit(0.04).ring(4)
                                .cube(Blocks.REDSTONE_BLOCK, 1.4, 1.2, 0, 0.22).glow().orbit(0.12).ring(4).phase(3, 9),
                        Moves.fight(
                                Moves.slash(32, 3.4, 120).dmg(1.2).then(Moves.slash(0, 3.4, 160).wind(8), 0.6),
                                Moves.stab(60, 6).then(Moves.slam(0, 3).wind(10), 0.5),
                                Moves.bolts(70, 5, 55, 0.7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.EVOKER_CAST_SPELL),
                                Powers.rain(130, Elem.BLOOD, 3),
                                Powers.seekers(130, Elem.BLOOD, 3, Blocks.REDSTONE_BLOCK),
                                Powers.summon(240, "blood_acolyte", 2, 4).phase(2),
                                Powers.devour(240, 0.04).phase(2),
                                Powers.soulChain(200, 0xD01030).phase(2),
                                Powers.gaze(170).phase(3),
                                Powers.mirrors(320, "blood_x_echo", 4).phase(3),
                                Powers.crossBeams(190, Elem.BLOOD, 3, 18).phase(4),
                                Powers.blinkStrike(90, Elem.BLOOD, 3.4).phase(4),
                                Powers.safeZones(320, Elem.BLOOD, 2, 14).phase(5)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, Powers.nova(Elem.BLOOD, 6)).on(3, Powers.dome("blood_x_urn", 4, 8, 0xC01030))
                                .on(4, Powers.doom(500, Elem.BLOOD, 0.06, 9)).on(5, Powers.mirrors(1, "blood_x_echo", 5)))));
    }

    private static net.minecraft.core.particles.ParticleOptions red() { return dev.awakened.server.mobs.Effects.dust(0xB01020, 1f); }
}
