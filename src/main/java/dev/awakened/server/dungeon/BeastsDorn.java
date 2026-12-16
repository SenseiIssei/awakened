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

/** Dornenglashaus: alles waechst nach, alles sticht, und die Rosen wollen beschnitten werden. */
final class BeastsDorn {
    private BeastsDorn() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("dorn_x_stump", "Trieb", 14, 2)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.MOSS_BLOCK, 0, 0.2, 0, 0.6, 0.4, 0.6).block(Blocks.AZALEA_LEAVES, 0, 0.7, 0, 0.5, 0.8, 0.5).pulse(0.2),
                        PowersNeuA.stump(130))));
        add(post("dorn_x_rose", "Knospe", 24, 3.5)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.MOSS_BLOCK, 0, 0.6, 0, 0.18, 1.2, 0.18).block(conc(DyeColor.RED), 0, 1.4, 0, 0.6, 0.5, 0.6).pulse(0.14).block(conc(DyeColor.PINK), 0, 1.65, 0, 0.36, 0.3, 0.36).pulse(0.14).block(Blocks.AZALEA_LEAVES, 0.3, 0.6, 0, 0.5, 0.12, 0.3).ring(3),
                        PowersNeuA.bloom(150, 0.02, 0.6))));
        add(post("dorn_x_crown", "Blütenkrone", 28, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.AZALEA_LEAVES, 0, 0.5, 0, 0.8, 1.0, 0.8).block(Blocks.POINTED_DRIPSTONE, 0.4, 1.1, 0, 0.4, 0.7, 0.4).ring(5).cube(conc(DyeColor.PINK), 0, 1.3, 0, 0.5).glow().pulse(0.16),
                        Powers.mendAura(14, 0.006),
                        Moves.fight(Moves.bolts(100, 1, 0, 0.7, ParticleTypes.CHERRY_LEAVES, SoundEvents.AZALEA_LEAVES_BREAK).dmg(0.7)).still().gap(20, 40))));
        add(post("dorn_x_snare", "Fangranke", 16, 2)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.AZALEA_LEAVES, 0, 0.8, 0, 0.9, 1.6, 0.9).spin(0.05).block(Blocks.MOSS_BLOCK, 0, 0.15, 0, 0.7, 0.3, 0.7))));

        // ── Normale ──
        add(spec("dorn_vine", EntityTypes.SKELETON, "Würgeranke").hp(36).dmg(4.5).spd(0.18).xp(13)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.MOSS_BLOCK, 0, 0.35, 0, 0.6, 0.7, 0.6)
                                .block(Blocks.MOSS_BLOCK, 0, 1.05, 0.05, 0.42, 0.8, 0.42).sway(0, 0.7, 0, 12)
                                .block(Blocks.FLOWERING_AZALEA_LEAVES, 0, 1.7, 0.1, 0.6, 0.6, 0.6).sway(0, 0.7, 0, 12)
                                .block(Blocks.AZALEA_LEAVES, 0.5, 0.8, 0.2, 0.2, 1.4, 0.2).rot(30, 0, 30).sway(0.2, 0.6, 0, 20).mirror(),
                        Moves.fight(Moves.stab(40, 5).weight(14), Powers.burrow(120, Elem.ACID, 2.2), Moves.whirl(140, 2.6, 24).dmg(0.8)), PowersNeuA.regrow("dorn_x_stump"))));
        add(spec("dorn_bee", EntityTypes.BEE, "Dornbiene").hp(22).dmg(4).spd(0.3).size(1.6).xp(12)
                .abilities(r -> list(Parts.look().block(Blocks.POINTED_DRIPSTONE, 0, 0.3, -0.55, 0.3, 0.5, 0.3).rot(-90, 0, 0).block(conc(DyeColor.RED), 0, 0.62, 0.1, 0.16, 0.06, 0.16),
                        Moves.fight(PowersNeuA.sting(90).below(0.6).weight(20), Moves.dash(60, 1, 8), PowersNeuA.swarm(160, 1), Moves.bolts(80, 2, 14, 0.9, ParticleTypes.CRIT, SoundEvents.BEE_STING).dmg(0.7)).fly(5, 2.0, 0.28))));
        add(spec("dorn_pruner", EntityTypes.VINDICATOR, "Scherengärtner").hp(38).dmg(4.5).spd(0.28).xp(14)
                .gear((m, r) -> hand(m, Items.SHEARS))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.HAY_BLOCK, 0, 2.05, 0, 0.9, 0.08, 0.9).block(Blocks.HAY_BLOCK, 0, 2.18, 0, 0.5, 0.2, 0.5).block(Blocks.IRON_BLOCK, 0.3, 1.0, 0.65, 0.08, 0.1, 1.0).rot(0, 14, 0).mirror(),
                        Moves.fight(PowersNeuA.shears(50, 3.6).weight(16), Moves.stab(40, 3), Powers.boomerang(120, Items.SHEARS, 2)), PowersNeuA.regrow("dorn_x_stump"))));
        add(spec("dorn_thornling", EntityTypes.ZOMBIE, "Dornling").hp(50).dmg(4).spd(0.26).size(0.8).arm(6).kb(0.4).xp(14)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost()
                                .cube(Blocks.MOSS_BLOCK, 0, 0.8, 0, 1.0)
                                .block(Blocks.POINTED_DRIPSTONE, 0.6, 0.9, 0, 0.35, 0.5, 0.35).rot(0, 0, -90).ring(6)
                                .block(Blocks.POINTED_DRIPSTONE, 0, 1.5, 0, 0.4, 0.5, 0.4)
                                .cube(conc(DyeColor.YELLOW), 0.2, 0.95, 0.5, 0.12).glow().mirror(),
                        Powers.splinter(Elem.IRON, 6, 30), Powers.guard(120),
                        Moves.fight(Powers.trample(110, 2, 9).dmg(1.1), Moves.slash(44, 2, 120)))));
        add(spec("dorn_moth", EntityTypes.PHANTOM, "Staubfalter").hp(26).dmg(4).spd(0.28).size(0.7).xp(15)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(wool(DyeColor.BROWN), 0, 0.4, 0, 0.26, 0.26, 1.0)
                                .block(wool(DyeColor.YELLOW), 0.75, 0.5, 0.2, 1.2, 0.05, 0.9).rot(0, 20, 0).flap(0.1, 0.4, 0, 38).mirror()
                                .block(wool(DyeColor.ORANGE), 0.6, 0.48, -0.5, 0.8, 0.05, 0.6).rot(0, -20, 0).flap(0.1, 0.4, 0, 34).mirror()
                                .block(Blocks.STRIPPED_OAK_LOG, 0.15, 0.6, 0.65, 0.04, 0.04, 0.5).rot(-35, 20, 0).mirror(),
                        Powers.shimmer(ParticleTypes.FALLING_NECTAR, 6, 0.4),
                        Moves.fight(PowersNeuA.pollen(100, 2.8, 0.14).weight(16), Moves.bolts(70, 3, 30, 0.6, ParticleTypes.FALLING_NECTAR, SoundEvents.BEE_POLLINATE).dmg(0.7)).fly(6, 3, 0.24))));
        add(spec("dorn_topiary", EntityTypes.HUSK, "Heckenfigur").hp(44).dmg(6).spd(0.4).arm(4).kb(0.5).xp(16)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), PowersNeuA.shy(), Parts.look().ghost()
                                .block(Blocks.AZALEA_LEAVES, 0, 0.45, 0, 0.7, 0.9, 0.5)
                                .block(Blocks.FLOWERING_AZALEA_LEAVES, 0, 1.25, 0, 0.8, 0.8, 0.55)
                                .cube(Blocks.AZALEA_LEAVES, 0, 1.9, 0, 0.6)
                                .block(Blocks.AZALEA_LEAVES, 0.55, 1.4, 0.3, 0.26, 0.26, 0.9).mirror()
                                .cube(conc(DyeColor.RED), 0.14, 1.95, 0.28, 0.1).glow().mirror(),
                        Moves.fight(Moves.slash(30, 2.6, 110).then(Moves.slash(0, 2.6, 110).wind(8), 0.6), Moves.pounce(70, 1.8)).gap(8, 14))));

        // ── Elite ──
        add(spec("dorn_keeper", EntityTypes.WITHER_SKELETON, "Der Glashauswärter").hp(200).dmg(6.5).spd(0.26).size(1.3).arm(5).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, -1, 0x2f5a3a, 0x24442c, 0x3a2a1a); hand(m, Items.IRON_HOE); })
                .abilities(r -> list(hunt(), Parts.look().block(glass(DyeColor.LIME), 0, 2.1, 0, 0.7, 0.7, 0.7).block(Blocks.FLOWERING_AZALEA, 0, 2.0, 0, 0.45, 0.45, 0.45).block(copper(), 0, 1.15, -0.4, 0.6, 0.8, 0.35),
                        Moves.fight(PowersNeuA.glassfall(130, 6, glass(DyeColor.LIGHT_BLUE).defaultBlockState()).weight(14), Powers.mend(90, 0.22), Powers.summon(220, "dorn_vine", 2, 3), Moves.slash(38, 3, 140), PowersNeuA.snare(150, "dorn_x_snare", 1)).gap(12, 20))));
        add(spec("dorn_flytrap", EntityTypes.HUSK, "Klappschlund").hp(250).dmg(7).spd(0.16).size(1.5).arm(4).kb(1).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost()
                                .block(Blocks.MOSS_BLOCK, 0, 0.5, 0, 0.5, 1.0, 0.5)
                                .block(conc(DyeColor.LIME), 0, 1.15, 0.2, 1.1, 0.16, 1.2).rot(16, 0, 0)
                                .block(conc(DyeColor.MAGENTA), 0, 1.26, 0.22, 0.9, 0.06, 1.0).rot(16, 0, 0)
                                .block(conc(DyeColor.LIME), 0, 1.85, 0.1, 1.1, 0.16, 1.2).rot(-30, 0, 0).sway(0, 1.5, -0.5, 14)
                                .block(conc(DyeColor.WHITE), 0.35, 1.3, 0.8, 0.08, 0.3, 0.08).mirror()
                                .block(Blocks.BIG_DRIPLEAF, 0.8, 0.5, 0, 0.8, 0.8, 0.8).ring(4),
                        Moves.fight(Powers.lure(140, Elem.ACID), PowersNeuA.jaws(120, 3), Powers.grab(80, 44).weight(14), Powers.burrow(140, Elem.ACID, 3), Powers.cone(120, Elem.ACID, 6, 60)).gap(12, 20))));
        add(spec("dorn_stag", EntityTypes.RAVAGER, "Rosenhirsch").hp(220).dmg(6.5).spd(0.33).size(0.7).arm(3).kb(0.5).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look()
                                .block(Blocks.MOSS_BLOCK, 0, 2.15, -0.3, 1.4, 0.4, 2.2)
                                .block(Blocks.STRIPPED_DARK_OAK_LOG, 0.45, 2.6, 1.3, 0.14, 1.3, 0.14).rot(-20, 0, -30).mirror()
                                .block(Blocks.STRIPPED_DARK_OAK_LOG, 0.95, 3.0, 1.2, 0.12, 0.8, 0.12).rot(-10, 0, 20).mirror()
                                .block(conc(DyeColor.RED), 0.9, 3.3, 1.1, 0.4, 0.35, 0.4).mirror()
                                .block(conc(DyeColor.PINK), 0, 2.5, -0.4, 0.5, 0.3, 0.5),
                        Moves.fight(PowersNeuA.trailDash(110, 2, 12, Elem.ACID).weight(16), Moves.pounce(80, 2.4), Moves.slash(36, 2.6, 130), Powers.ringShot(140, Elem.ACID, 10, 1)).gap(10, 18).speed(1.1))));

        // ── Zwischenbosse ──
        // Bluetenrad: im Takt mitlaufen. Solange Knospen stehen, ist er geschuetzt und sie bluehen auf.
        add(spec("dorn_rosary", EntityTypes.STRAY, "Der Rosenkranz").hp(560).dmg(7.5).spd(0.26).size(1.5).arm(6).kb(0.9).xp(260).boss("PINK", 3)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look().ghost()
                                .block(Blocks.MOSS_BLOCK, 0, 0.9, 0, 0.35, 1.8, 0.35)
                                .block(wool(DyeColor.GREEN), 0, 0.6, 0, 0.9, 1.1, 0.9)
                                .cube(conc(DyeColor.PINK), 0, 2.0, 0, 0.5)
                                .block(conc(DyeColor.RED), 0.55, 1.95, 0, 0.5, 0.5, 0.3).rot(0, 0, 25).ring(5)
                                .cube(conc(DyeColor.RED), 1.6, 1.3, 0, 0.36).orbit(0.06).ring(6)
                                .block(Blocks.AZALEA_LEAVES, 1.6, 1.0, 0, 0.3, 0.1, 0.5).orbit(0.06).ring(6),
                        Moves.fight(
                                PowersNeuA.petals(160, Elem.ACID, 8, 2, 1, 12).weight(16),
                                Moves.bolts(56, 5, 60, 0.7, ParticleTypes.CHERRY_LEAVES, SoundEvents.AZALEA_LEAVES_BREAK),
                                Powers.ringShot(100, Elem.ACID, 12, 2),
                                PowersNeuA.snare(150, "dorn_x_snare", 2),
                                Powers.totems(220, "dorn_x_rose", 2, 3, 6),
                                PowersNeuA.thornRing(190, 7, 2, Blocks.FLOWERING_AZALEA_LEAVES).phase(2),
                                PowersNeuA.swarm(160, 2).phase(2),
                                Powers.spiral(170, Elem.ACID, 4, 60).phase(3)
                        ).keep(4, 11).gap(10, 16).rage(0.3).on(2, Powers.dome("dorn_x_crown", 4, 7, 0xFF5080)).on(3, PowersNeuA.petals(1, Elem.ACID, 8, 3, 2, 13)))));
        // Heckenpresse mit versetzten Luecken, Figuren, die nur im Ruecken laufen.
        add(spec("dorn_hedge", EntityTypes.IRON_GOLEM, "Die Wandernde Hecke").hp(640).dmg(8).spd(0.24).size(1.45).arm(8).kb(1).xp(260).boss("GREEN", 3)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look().ghost()
                                .block(Blocks.AZALEA_LEAVES, 0, 1.0, 0, 2.0, 2.0, 1.1)
                                .block(Blocks.FLOWERING_AZALEA_LEAVES, 0, 2.3, 0, 1.6, 0.9, 0.95)
                                .block(Blocks.AZALEA_LEAVES, 1.25, 1.6, 0.2, 0.7, 1.6, 0.7).sway(1.2, 2.2, 0, 10).mirror()
                                .cube(conc(DyeColor.YELLOW), 0.35, 2.2, 0.5, 0.22).glow().mirror()
                                .block(conc(DyeColor.RED), 0.5, 2.85, 0, 0.35, 0.3, 0.35).ring(4)
                                .block(Blocks.IRON_BLOCK, 0, 1.2, 0.6, 1.2, 0.08, 0.1)
                                .block(conc(DyeColor.RED), 1.1, 1.0, 0.4, 0.3, 0.3, 0.3).pulse(0.15).mirror().phase(2, 9),
                        Moves.fight(
                                Moves.slam(48, 3).then(Moves.slam(0, 3).wind(10), 0.5),
                                PowersNeuA.press(150, 14, 3.4, 10, Blocks.AZALEA_LEAVES).weight(16),
                                PowersNeuA.snare(140, "dorn_x_snare", 2),
                                PowersNeuA.jaws(140, 4),
                                Powers.trample(130, 2, 12),
                                Powers.summon(240, "dorn_topiary", 1, 2),
                                PowersNeuA.thornRing(200, 8, 3, Blocks.AZALEA_LEAVES).phase(2),
                                Powers.statue(260, 60, 0.03, 5).phase(2),
                                Powers.fissure(140, Elem.ACID, 6, 12).phase(3)
                        ).gap(10, 18).rage(0.25).on(2, PowersNeuA.press(1, 16, 3.2, 11, Blocks.AZALEA_LEAVES).then(PowersNeuA.press(0, 16, 3.2, 11, Blocks.AZALEA_LEAVES), 1)).on(3, Powers.summon(1, "dorn_topiary", 2, 3)))));

        // ── Boss ──
        // Rosen vor dem Aufbluehen zurueckschneiden, aus dem Dornenring laufen, Bluetenrad im Takt, Schwaerme durch Stillstehen abschuetteln.
        add(spec("dorn_koenigin", EntityTypes.STRAY, "Die Dornenkönigin").hp(1500).dmg(10).spd(0.29).size(1.7).arm(9).kb(1).xp(900).boss("GREEN", 5)
                .gear((m, r) -> { dye(m, -1, 0x1f5a2f, 0x8a1030, 0x3a0a18); trim(m, TrimMaterials.EMERALD, TrimPatterns.WILD); hand(m, Items.GOLDEN_HOE); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.POINTED_DRIPSTONE, 0.32, 2.3, 0, 0.35, 0.6, 0.35).ring(6)
                                .block(conc(DyeColor.RED), 0, 2.15, 0, 0.5, 0.2, 0.5)
                                .block(wool(DyeColor.RED), 0, 0.55, 0, 1.2, 1.0, 1.2)
                                .block(wool(DyeColor.PINK), 0.65, 0.5, 0, 0.14, 0.9, 0.5).rot(0, 0, 14).ring(6)
                                .block(Blocks.FLOWERING_AZALEA_LEAVES, 0.9, 1.7, -0.4, 1.2, 0.9, 0.1).rot(0, 0, 28).flap(0.2, 1.5, -0.3, 14).mirror()
                                .block(Blocks.AZALEA_LEAVES, 0, 1.0, -0.6, 1.0, 1.8, 0.3).sway(0, 1.8, -0.3, 10)
                                .cube(conc(DyeColor.RED), 1.5, 1.3, 0, 0.32).orbit(0.1).ring(4).phase(2, 9)
                                .block(Blocks.POINTED_DRIPSTONE, 1.8, 0.6, 0, 0.5, 0.8, 0.5).orbit(-0.12).ring(5).phase(4, 9),
                        Moves.fight(
                                Moves.slash(32, 3.5, 140).dmg(1.2).then(Moves.stab(0, 5.5).wind(8), 0.6),
                                PowersNeuA.shears(80, 5.5).dmg(1.4),
                                PowersNeuA.snare(150, "dorn_x_snare", 2),
                                Powers.totems(230, "dorn_x_rose", 2, 4, 6).weight(14),
                                PowersNeuA.thornRing(180, 8, 2, Blocks.FLOWERING_AZALEA_LEAVES).weight(13),
                                PowersNeuA.swarm(160, 2),
                                PowersNeuA.trailDash(130, 2, 12, Elem.ACID).phase(2),
                                PowersNeuA.petals(200, Elem.ACID, 8, 2, 2, 13).phase(2),
                                Powers.summon(260, "dorn_thornling", 2, 4).phase(2),
                                PowersNeuA.press(190, 16, 3.4, 11, Blocks.FLOWERING_AZALEA_LEAVES).phase(3),
                                PowersNeuA.glassfall(150, 10, glass(DyeColor.PINK).defaultBlockState()).phase(3),
                                Powers.blinkStrike(100, Elem.ACID, 3.4).phase(4),
                                Powers.spiral(180, Elem.ACID, 4, 60).phase(4),
                                PowersNeuA.jaws(150, 5).phase(5)
                        ).gap(6, 12).rage(0.2).range(48)
                                .on(2, Powers.dome("dorn_x_crown", 4, 7, 0xFF5080)).on(3, PowersNeuA.thornRing(1, 10, 2, Blocks.AZALEA_LEAVES).then(PowersNeuA.thornRing(0, 8, 2, Blocks.AZALEA_LEAVES), 1))
                                .on(4, PowersNeuA.petals(1, Elem.ACID, 8, 3, 3, 14)).on(5, Powers.totems(1, "dorn_x_rose", 5, 6, 8)))));
    }
}
