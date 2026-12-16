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

/** Spiegelarchiv: Echos, Buecher, Lichtstrahlen und der Archivar, der die Spieler abschreibt. */
final class BeastsSpiegel {
    private BeastsSpiegel() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("spiegel_x_prism", "Prisma", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.SMOOTH_QUARTZ, 0, 0.2, 0, 0.5, 0.4, 0.5).block(Blocks.AMETHYST_BLOCK, 0, 1.0, 0, 0.45, 1.0, 0.45).rot(0, 45, 0).spin(0.08).glow(),
                        Powers.splinter(Elem.LIGHT, 6, 40))));
        add(post("spiegel_x_lens", "Nebenlinse", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.POLISHED_BLACKSTONE, 0, 0.3, 0, 0.4, 0.6, 0.4).block(glass(DyeColor.LIGHT_BLUE), 0, 1.15, 0, 0.9, 0.9, 0.2).spin(0.05).glow(),
                        PowersNeuB.hardened(), Powers.mendAura(16, 0.006))));
        add(spec("spiegel_x_archivar", EntityTypes.STRAY, "Falsches Abbild").hp(6).dmg(4).spd(0.28).size(1.75).xp(2)
                .gear((m, r) -> { dye(m, 0xe8ecff, 0xdfe4f5, 0xc9d0ea, 0x30343f); hand(m, Items.IRON_SWORD); })
                .after((m, r) -> m.setLeftHanded(true))
                .abilities(r -> list(hunt(), Parts.look().item(Items.BOOK, 1.0, 1.5, 0, 0.5).orbit(0.06).ring(3), PowersNeuB.shatterBack(0.5),
                        Moves.fight(Moves.slash(46, 2.8, 110).dmg(0.6)))));

        // ── Normale ──
        add(spec("spiegel_echo", EntityTypes.HUSK, "Echo").hp(40).dmg(4).spd(0.29).xp(14)
                .abilities(r -> list(Powers.mortal(), PowersNeuB.copycat(true), Powers.shimmer(ParticleTypes.END_ROD, 12, 0.3),
                        Moves.fight(PowersNeuB.stance("SWORD", Moves.slash(34, 2.5, 110).then(Moves.slash(0, 2.5, 90).wind(8), 0.5)),
                                PowersNeuB.stance("HEAVY", Moves.slam(48, 2.4).dmg(1.3)),
                                PowersNeuB.stance("SPEAR", Moves.stab(36, 4)),
                                PowersNeuB.stance("SHOT", Moves.bolts(48, 2, 12, 1.0, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT)),
                                PowersNeuB.stance("MAGIC", Powers.seekers(80, Elem.LIGHT, 1, Blocks.AMETHYST_BLOCK)),
                                Moves.dash(110, 1, 8).dmg(0.8)))));
        add(spec("spiegel_scribe", EntityTypes.PARCHED, "Abschreiber").hp(30).dmg(4.5).spd(0.26).xp(15)
                .gear((m, r) -> { dye(m, 0x2a2c34, 0xe6e2d4, 0x2a2c34, 0x18191e); hand(m, Items.FEATHER); off(m, Items.WRITABLE_BOOK); })
                .abilities(r -> list(Powers.mortal(), Parts.look().item(Items.PAPER, 0.7, 1.7, 0, 0.4).orbit(0.07).ring(3).block(Blocks.DEEPSLATE_TILES, 0, 2.1, 0, 0.7, 0.06, 0.7),
                        Moves.fight(PowersNeuB.inkPath(120, 50, 1.2, Elem.INK).weight(16), Moves.bolts(54, 3, 24, 0.8, ParticleTypes.SQUID_INK, SoundEvents.BOOK_PAGE_TURN), Powers.mend(150, 0.15)).keep(7, 14))));
        add(spec("spiegel_shard", EntityTypes.SILVERFISH, "Scherbenschwarm").hp(24).dmg(4).spd(0.3).size(2.0).xp(13)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().block(glass(DyeColor.WHITE), 0.28, 0.3, 0, 0.04, 0.34, 0.2).orbit(0.2).ring(4).block(glass(DyeColor.LIGHT_BLUE), 0.16, 0.5, 0, 0.16, 0.24, 0.03).orbit(-0.28).ring(3).cube(Blocks.AMETHYST_BLOCK, 0, 0.35, 0, 0.1).glow().spin(0.3),
                        PowersNeuB.shimmerHide(7),
                        Moves.fight(PowersNeuB.splitShot(80, Elem.LIGHT, 0.8), Moves.dash(70, 2, 8).dmg(0.8)).fly(5, 1.4, 0.28))));
        add(spec("spiegel_glassblade", EntityTypes.STRAY, "Glasklinge").hp(26).dmg(6).spd(0.31).xp(15)
                .gear((m, r) -> { dye(m, 0xdff4ff, 0xbfe8ff, 0xdff4ff, 0x9fd0ea); hand(m, Items.DIAMOND_SWORD); })
                .abilities(r -> list(hunt(), Powers.mortal(), Parts.look().block(glass(DyeColor.LIGHT_BLUE), 0.4, 1.55, 0, 0.3, 0.34, 0.3).rot(20, 30, 10).mirror().block(glass(DyeColor.WHITE), 0, 1.2, -0.3, 0.1, 1.3, 0.3).rot(15, 0, 0),
                        Moves.fight(PowersNeuB.brittle(50, 2.8, 100), Moves.dash(80, 1, 9), Moves.stab(44, 3.6)).gap(12, 22),
                        Powers.splinter(Elem.LIGHT, 5, 70))));
        add(spec("spiegel_pageling", EntityTypes.SILVERFISH, "Blättling").hp(16).dmg(3.5).spd(0.32).size(1.6).xp(10)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().block(Blocks.CALCITE, 0.2, 0.25, 0, 0.36, 0.03, 0.3).flap(0, 0.22, 0, 40).mirror().block(conc(DyeColor.BROWN), 0, 0.22, 0, 0.06, 0.06, 0.32),
                        Moves.fight(PowersNeuB.cling(90, 60, false, 0xF0E8D0).weight(14), Moves.bolts(90, 1, 0, 0.7, ParticleTypes.WHITE_ASH, SoundEvents.BOOK_PAGE_TURN)).fly(3, 1.2, 0.3))));
        add(spec("spiegel_twin", EntityTypes.WITHER_SKELETON, "Doppelseiter").hp(46).dmg(4.5).spd(0.27).arm(4).xp(16)
                .gear((m, r) -> { dye(m, -1, 0xf0f2ff, 0x16171c, 0x16171c); head(m, Items.STAINED_GLASS.pick(DyeColor.WHITE)); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Parts.look().block(Blocks.SMOOTH_QUARTZ, 0.24, 1.15, 0.2, 0.46, 0.8, 0.06).block(Blocks.POLISHED_BLACKSTONE, -0.24, 1.15, 0.2, 0.46, 0.8, 0.06),
                        PowersNeuB.twoFaces(110),
                        Moves.fight(PowersNeuB.echoSlash(44, 2.5, 110), Moves.stab(50, 3.8)))));

        // ── Elite ──
        add(spec("spiegel_librarian", EntityTypes.EVOKER, "Bibliothekarin").hp(180).dmg(5.5).spd(0.26).size(1.2).arm(4).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().item(Items.ENCHANTED_BOOK, 0.95, 1.4, 0, 0.6).orbit(0.08).ring(4).block(Blocks.BOOKSHELF, 0, 1.2, -0.45, 0.7, 0.9, 0.3),
                        Moves.fight(PowersNeuB.hush(180, 80, 13).weight(14), Powers.summon(220, "spiegel_pageling", 2, 4), Powers.mend(90, 0.2), PowersNeuB.inkPath(140, 40, 1.4, Elem.INK), Powers.seekers(120, Elem.LIGHT, 2, Blocks.BOOKSHELF)).keep(6, 13).gap(12, 20))));
        add(spec("spiegel_prism", EntityTypes.WITHER_SKELETON, "Prismenwächter").hp(220).dmg(6.5).spd(0.24).size(1.3).arm(10).kb(0.8).xp(60).elite()
                .gear((m, r) -> { plate(m, Items.DIAMOND_HELMET, Items.IRON_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS); trim(m, TrimMaterials.AMETHYST, TrimPatterns.BOLT); hand(m, Items.DIAMOND_SPEAR); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.AMETHYST_BLOCK, 0.55, 1.75, 0, 0.3, 0.9, 0.3).rot(0, 0, -25).mirror().cube(Blocks.PEARLESCENT_FROGLIGHT, 0, 2.6, 0, 0.35).glow().spin(0.1).block(glass(DyeColor.WHITE), 0, 1.1, 0.4, 0.9, 1.2, 0.06),
                        Moves.fight(Powers.totems(260, "spiegel_x_prism", 2, 3, 5).weight(14), PowersNeuB.refract(90, "spiegel_x_prism", 14).weight(20), Moves.stab(44, 4.4), Powers.sunder(120, 3), Powers.reflect(220, 40)).gap(13, 22))));
        add(spec("spiegel_doppel", EntityTypes.HUSK, "Doppelgänger").hp(200).dmg(6).spd(0.3).size(1.1).arm(5).kb(0.4).xp(60).elite()
                .abilities(r -> list(hunt(), PowersNeuB.copycat(true), Parts.look().block(glass(DyeColor.BLACK), 0, 1.0, -0.4, 0.8, 1.6, 0.05).sway(0, 1.8, -0.35, 8),
                        Moves.fight(PowersNeuB.riposte(130, 50, 3).weight(14), PowersNeuB.echoSlash(46, 2.8, 120), Powers.swap(180).then(Moves.slash(0, 3, 160).wind(9), 0.9), Powers.blinkStrike(110, Elem.VOID, 2.8),
                                PowersNeuB.stance("SHOT", Moves.bolts(50, 3, 24, 1.1, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT)), PowersNeuB.stance("HEAVY", Moves.slam(54, 3).dmg(1.3)),
                                PowersNeuB.stance("SPEAR", Moves.stab(40, 5)), PowersNeuB.stance("MAGIC", Powers.ringShot(90, Elem.VOID, 10, 1))).gap(10, 18))));

        // ── Zwischenbosse ──
        add(spec("spiegel_censor", EntityTypes.WITHER_SKELETON, "Der Zensor").hp(580).dmg(7.5).spd(0.28).size(1.45).arm(8).kb(0.8).xp(260).boss("WHITE", 3)
                .gear((m, r) -> { dye(m, 0x101014, 0x1c1c22, 0x101014, 0x0a0a0c); trim(m, TrimMaterials.QUARTZ, TrimPatterns.SILENCE); hand(m, Items.NETHERITE_SWORD); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(conc(DyeColor.BLACK), 0, 1.75, 0.3, 0.9, 0.16, 0.06)
                                .block(conc(DyeColor.BLACK), 0, 1.2, 0.3, 1.1, 0.14, 0.06).block(conc(DyeColor.BLACK), 0.1, 0.8, 0.3, 0.8, 0.14, 0.06)
                                .block(Blocks.CALCITE, 0, 1.0, -0.34, 0.8, 1.4, 0.06).sway(0, 1.7, -0.3, 9)
                                .block(conc(DyeColor.BLACK), 1.2, 1.4, 0, 0.7, 0.14, 0.08).orbit(0.08).ring(4),
                        Moves.fight(
                                Moves.slash(36, 3.2, 120).then(PowersNeuB.echoSlash(0, 3, 140), 0.5),
                                PowersNeuB.redactLanes(180, 2, 1.6).weight(14),
                                PowersNeuB.banSlot(260, 130).weight(14),
                                Powers.sonic(120, 14),
                                PowersNeuB.hush(240, 70, 13).phase(2),
                                PowersNeuB.inkPath(150, 50, 1.4, Elem.INK).phase(2),
                                Powers.safeZones(300, Elem.INK, 3, 12).phase(3)
                        ).gap(9, 16).rage(0.3).on(2, PowersNeuB.redactLanes(1, 3, 1.6)).on(3, PowersNeuB.redactLanes(1, 4, 1.5)))));
        add(spec("spiegel_lens", EntityTypes.SKELETON, "Die große Linse").hp(620).dmg(7.5).spd(0).size(1.8).arm(8).kb(1).xp(260).boss("YELLOW", 3)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.POLISHED_BLACKSTONE, 0, 0.2, 0, 1.3, 0.4, 1.3)
                                .block(Blocks.GOLD_BLOCK, 0.75, 1.1, 0, 0.14, 1.5, 0.14).mirror()
                                .block(glass(DyeColor.LIGHT_BLUE), 0, 1.25, 0, 1.2, 1.2, 0.3).spin(0.03)
                                .cube(Blocks.PEARLESCENT_FROGLIGHT, 0, 1.25, 0, 0.4).glow().pulse(0.2)
                                .block(Blocks.GOLD_BLOCK, 0, 1.95, 0, 1.7, 0.12, 0.2)
                                .block(Blocks.AMETHYST_BLOCK, 1.3, 1.2, 0, 0.2, 0.5, 0.2).glow().orbit(0.08).ring(3).phase(2, 9),
                        Moves.fight(
                                PowersNeuB.burningGlass(130, 120, "spiegel_x_lens").weight(22),
                                PowersNeuB.lightMaze(180, 5, 2, 9),
                                Powers.ringShot(90, Elem.LIGHT, 14, 2),
                                PowersNeuB.splitShot(60, Elem.LIGHT, 0.9),
                                Powers.beam(190, Elem.LIGHT, 2, 16, 2.4, 90, true).phase(2),
                                Powers.gaze(170).phase(2),
                                Powers.crossBeams(180, Elem.LIGHT, 3, 16).phase(3)
                        ).still().gap(10, 18).on(2, Powers.dome("spiegel_x_lens", 3, 6, 0xFFF0A0)).on(3, Powers.dome("spiegel_x_lens", 4, 7, 0xFFF0A0)))));

        // ── Boss ──
        add(spec("spiegel_archivar", EntityTypes.STRAY, "Der Archivar").hp(1500).dmg(10).spd(0.29).size(1.75).arm(10).kb(1).xp(900).boss("WHITE", 5)
                .gear((m, r) -> { dye(m, 0xe8ecff, 0xdfe4f5, 0xc9d0ea, 0x30343f); trim(m, TrimMaterials.AMETHYST, TrimPatterns.SHAPER); hand(m, Items.IRON_SWORD); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuB.unwritten(), Parts.look()
                                .item(Items.BOOK, 1.0, 1.5, 0, 0.5).orbit(0.06).ring(3)
                                .block(Blocks.BOOKSHELF, 0, 1.3, -0.6, 0.9, 0.5, 0.3).block(Blocks.BOOKSHELF, 0, 1.9, -0.65, 1.3, 0.5, 0.3)
                                .block(glass(DyeColor.WHITE), 0.95, 1.7, -0.4, 1.1, 1.0, 0.05).rot(0, 0, 18).mirror()
                                .cube(Blocks.PEARLESCENT_FROGLIGHT, 0, 2.6, 0, 0.3).glow().bob(0.1)
                                .block(Blocks.AMETHYST_BLOCK, 1.5, 1.4, 0, 0.18, 0.7, 0.18).glow().orbit(-0.1).ring(4).phase(3, 9),
                        Moves.fight(
                                PowersNeuB.stance("SWORD", Moves.slash(32, 3.4, 130).dmg(1.2).then(PowersNeuB.echoSlash(0, 3.4, 130), 0.5)),
                                PowersNeuB.stance("HEAVY", Moves.slam(44, 3.4).dmg(1.5).then(Moves.quake(0, 9).wind(10), 0.5)),
                                PowersNeuB.stance("SPEAR", Moves.stab(34, 6).dmg(1.2).then(Moves.dash(0, 1, 10).wind(8), 0.5)),
                                PowersNeuB.stance("SHOT", Moves.bolts(40, 5, 40, 1.1, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT)),
                                PowersNeuB.stance("SHOT", Powers.snipe(90)),
                                PowersNeuB.stance("MAGIC", Powers.seekers(80, Elem.LIGHT, 3, Blocks.AMETHYST_BLOCK)),
                                PowersNeuB.stance("MAGIC", Powers.sigils(100, Elem.LIGHT)),
                                PowersNeuB.copyStrongest(240, 24).weight(8),
                                PowersNeuB.inkPath(160, 50, 1.4, Elem.INK),
                                PowersNeuB.riposte(170, 44, 3.4).phase(2),
                                PowersNeuB.lightMaze(220, 5, 2, 10).phase(2),
                                PowersNeuB.decoys(320, "spiegel_x_archivar", 3, 160).phase(2),
                                PowersNeuB.mirrorPoint(150, 2.4).phase(3),
                                Powers.summon(280, "spiegel_echo", 1, 2).phase(3),
                                PowersNeuB.redactLanes(220, 3, 1.7).phase(4),
                                Powers.timeBubble(170, 3.4).phase(4),
                                Powers.spiral(170, Elem.LIGHT, 3, 60).phase(5)
                        ).gap(6, 12).rage(0.2).range(48).open(PowersNeuB.copyStrongest(1, 24))
                                .on(2, PowersNeuB.decoys(1, "spiegel_x_archivar", 4, 180)).on(3, Powers.dome("spiegel_x_prism", 4, 8, 0xC9D6FF))
                                .on(4, PowersNeuB.lightMaze(1, 7, 3, 11)).on(5, PowersNeuB.decoys(1, "spiegel_x_archivar", 6, 200)))));
    }
}
