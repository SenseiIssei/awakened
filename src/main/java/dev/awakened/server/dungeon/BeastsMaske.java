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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.concurrent.ThreadLocalRandom;

import static dev.awakened.server.dungeon.Bestiary.*;

/** Maskenzirkus: Artisten, Puppen und der Regisseur, dessen Masken die Regeln aendern. */
final class BeastsMaske {
    private BeastsMaske() {}

    private static Block tile(DyeColor c) { return Blocks.GLAZED_TERRACOTTA.pick(c); }

    static void register() {
        // ── Hilfsgegner ──
        add(post("maske_x_lamp", "Rampenlicht", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.BLACKSTONE, 0, 0.6, 0, 0.2, 1.2, 0.2).block(Blocks.GOLD_BLOCK, 0, 1.4, 0, 0.7, 0.5, 0.7).cube(Blocks.SHROOMLIGHT, 0, 1.4, 0.2, 0.5).glow().pulse(0.1),
                        Moves.fight(Moves.bolts(70, 1, 0, 0.8, ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_CHIME)).still())));
        add(spec("maske_x_monkey", EntityTypes.SILVERFISH, "Leierkastenaffe").hp(10).dmg(3).spd(0.33).size(1.8).xp(3)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().cube(wool(DyeColor.BROWN), 0, 0.2, 0, 0.3).cube(wool(DyeColor.BROWN), 0, 0.45, 0.06, 0.22).block(wool(DyeColor.RED), 0, 0.6, 0.06, 0.16, 0.1, 0.16).block(wool(DyeColor.BROWN), 0, 0.3, -0.24, 0.06, 0.06, 0.3).rot(-40, 0, 0),
                        Moves.fight(Moves.pounce(60, 1.2), Moves.bite(34)).speed(1.15))));
        add(spec("maske_x_lover", EntityTypes.STRAY, "Colombine").hp(420).dmg(6).spd(0.31).size(1.3).arm(5).xp(40)
                .gear((m, r) -> { dye(m, 0xffd0e8, 0xffffff, 0xff7ab8, 0xc03070); hand(m, Items.GOLDEN_HOE); })
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look().block(tile(DyeColor.PINK), 0, 1.75, 0.3, 0.45, 0.4, 0.06).block(wool(DyeColor.PINK), 0, 0.7, 0, 1.1, 0.4, 1.1).block(wool(DyeColor.WHITE), 0, 0.5, 0, 1.3, 0.12, 1.3),
                        Moves.fight(PowersNeuB.somersault(90, 3), Moves.slash(40, 2.8, 140), Powers.boomerang(130, Items.PINK_TULIP, 2)).gap(12, 20))));

        // ── Normale ──
        add(spec("maske_jester", EntityTypes.HUSK, "Schellennarr").hp(38).dmg(4).spd(0.29).xp(13)
                .gear((m, r) -> { dye(m, -1, 0xd01838, 0xf0c020, 0xd01838); head(m, Items.CARVED_PUMPKIN); hand(m, Items.STICK); })
                .abilities(r -> list(Powers.mortal(), Parts.look().block(wool(DyeColor.RED), 0.3, 2.15, 0, 0.5, 0.2, 0.2).rot(0, 0, -25).block(wool(DyeColor.YELLOW), -0.3, 2.15, 0, 0.5, 0.2, 0.2).rot(0, 0, 25).cube(Blocks.GOLD_BLOCK, 0.55, 2.0, 0, 0.14).bob(0.08).mirror(),
                        Moves.fight(PowersNeuB.feint(50, 2.6, 100).weight(16), Moves.slash(36, 2.4, 120), Powers.evade(90, Elem.LIGHT, 2)))));
        add(spec("maske_acrobat", EntityTypes.STRAY, "Seiltänzerin").hp(32).dmg(4.5).spd(0.34).xp(14)
                .gear((m, r) -> { dye(m, 0xffffff, 0x9030c0, 0xffffff, 0x9030c0); hand(m, Items.IRON_SWORD); })
                .abilities(r -> list(Powers.mortal(), Parts.look().block(Blocks.BAMBOO_PLANKS, 0, 1.1, 0.35, 2.4, 0.08, 0.08).sway(0, 1.1, 0, 12).block(tile(DyeColor.WHITE), 0, 1.75, 0.28, 0.42, 0.4, 0.05),
                        Moves.fight(PowersNeuB.somersault(70, 3).weight(16), Moves.dash(80, 2, 8), Moves.slash(36, 2.4, 110)).speed(1.1).gap(12, 22))));
        add(spec("maske_juggler", EntityTypes.PARCHED, "Fackeljongleur").hp(32).dmg(4.5).spd(0.27).xp(14)
                .gear((m, r) -> { dye(m, 0xf0c020, 0xf07020, 0x3060c0, 0x202020); hand(m, Items.TORCH); })
                .abilities(r -> list(Powers.mortal(), Parts.look().item(Items.TORCH, 0.8, 1.9, 0, 0.7).glow().orbit(0.16).ring(5),
                        Moves.fight(PowersNeuB.bounceBalls(70, 3, 50, Elem.FIRE, Blocks.SHROOMLIGHT).weight(14), Moves.bolts(50, 2, 16, 0.8, ParticleTypes.FLAME, SoundEvents.FIRECHARGE_USE), Powers.evade(100, Elem.FIRE, 3)).keep(6, 14))));
        add(spec("maske_puppet", EntityTypes.ZOMBIE, "Fadenpuppe").hp(46).dmg(4.5).spd(0.27).xp(14)
                .gear((m, r) -> { dye(m, 0xc8a070, 0x7a5a3a, 0x5a3a20, 0x3a2410); hand(m, Items.WOODEN_SWORD); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.STRIPPED_OAK_LOG, 0, 1.75, 0.28, 0.4, 0.4, 0.06).block(conc(DyeColor.BLACK), 0.1, 1.82, 0.32, 0.08, 0.08, 0.04).mirror().block(Blocks.STRIPPED_OAK_LOG, 0.45, 1.2, 0, 0.2, 0.2, 0.2).mirror(),
                        PowersNeuB.jerk(40, 2.2, 0.7),
                        Moves.fight(Moves.slash(32, 2.4, 90).then(Moves.stab(0, 3.4).wind(8), 0.5), Powers.grab(150, 24)))));
        add(spec("maske_mime", EntityTypes.WITHER_SKELETON, "Pantomime").hp(40).dmg(4).spd(0.27).xp(15)
                .gear((m, r) -> { dye(m, -1, 0x101010, 0x101010, 0xf8f8f8); head(m, Items.QUARTZ_BLOCK); })
                .abilities(r -> list(hunt(), Parts.look().block(wool(DyeColor.WHITE), 0, 1.25, 0.16, 0.56, 0.12, 0.32).block(wool(DyeColor.WHITE), 0, 0.95, 0.16, 0.56, 0.12, 0.32).block(conc(DyeColor.BLACK), 0.12, 1.85, 0.3, 0.1, 0.16, 0.06).mirror().block(conc(DyeColor.RED), 0, 1.68, 0.3, 0.24, 0.06, 0.06),
                        Moves.fight(PowersNeuB.mimeWall(130, 4.5, 110).weight(16), Moves.stab(44, 4), Powers.hook(120, 10), Powers.pulse(110, Elem.IRON, 2.8)))));
        add(spec("maske_balloon", EntityTypes.SILVERFISH, "Ballontier").hp(14).dmg(4).spd(0.3).size(2.2).xp(10)
                .after((m, r) -> ghost(m))
                .abilities(r -> {
                    int kind = ThreadLocalRandom.current().nextInt(3);
                    DyeColor c = kind == 0 ? DyeColor.RED : kind == 1 ? DyeColor.LIGHT_BLUE : DyeColor.LIME;
                    return list(Parts.look().ghost().block(conc(c), 0, 0.5, 0, 0.36, 0.42, 0.36).pulse(0.08).block(conc(c), 0, 0.42, 0.28, 0.2, 0.2, 0.2).pulse(0.1).block(conc(c), 0.14, 0.2, 0.12, 0.1, 0.2, 0.1).mirror().block(conc(c), 0.14, 0.2, -0.14, 0.1, 0.2, 0.1).mirror().block(wool(DyeColor.WHITE), 0, 0.0, 0, 0.02, 0.5, 0.02).sway(0, 0.25, 0, 14),
                            PowersNeuB.pop(kind, 3),
                            Moves.fight(Powers.fuse(kind == 1 ? Elem.WATER : Elem.FIRE, 2.2).dmg(0.8), Moves.bolts(80, 1, 0, 0.6, ParticleTypes.NOTE, SoundEvents.BUBBLE_POP)).fly(1.2, 1.0, 0.22));
                }));

        // ── Elite ──
        add(spec("maske_ringmaster", EntityTypes.VINDICATOR, "Der Ansager").hp(190).dmg(6).spd(0.28).size(1.25).arm(5).xp(60).elite()
                .gear((m, r) -> hand(m, Items.LEAD))
                .abilities(r -> list(hunt(), Powers.rally(14), Parts.look().block(wool(DyeColor.BLACK), 0, 2.05, 0, 0.8, 0.08, 0.8).block(wool(DyeColor.BLACK), 0, 2.35, 0, 0.52, 0.55, 0.52).block(wool(DyeColor.RED), 0, 2.15, 0, 0.55, 0.1, 0.55).block(wool(DyeColor.RED), 0, 0.9, -0.32, 0.8, 1.3, 0.07).sway(0, 1.6, -0.3, 8),
                        Moves.fight(PowersNeuB.hoop(130, 3.6, 70).weight(14), Moves.stab(44, 5.5), Powers.summon(260, "maske_balloon", 2, 3), Powers.hook(120, 12), Powers.markBomb(170, Elem.FIRE, 2)).keep(3, 9).gap(13, 20))));
        add(spec("maske_strongman", EntityTypes.HUSK, "Kraftmensch").hp(260).dmg(7.5).spd(0.24).size(1.5).arm(5).kb(0.9).xp(60).elite()
                .gear((m, r) -> dye(m, -1, -1, 0x8a1a1a, 0x202020))
                .abilities(r -> list(hunt(), Parts.look().block(wool(DyeColor.YELLOW), 0, 1.1, 0, 0.65, 0.4, 0.5).rot(0, 0, 20).block(Blocks.DARK_OAK_PLANKS, 0.16, 1.62, 0.3, 0.26, 0.08, 0.08).rot(0, 0, 15).mirror().block(Blocks.IRON_BLOCK, 0.52, 1.35, 0, 0.3, 0.2, 0.3).mirror(),
                        Moves.fight(PowersNeuB.hurl(130, 2.4, Blocks.BARREL).weight(16), PowersNeuB.barbell(120, 13), Powers.grab(140, 30), Moves.slam(60, 3), Powers.sunder(120, 3.4)).gap(14, 24))));
        add(spec("maske_lion", EntityTypes.POLAR_BEAR, "Puppenlöwe").hp(230).dmg(7).spd(0.31).size(1.2).arm(4).kb(0.6).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look()
                                .block(wool(DyeColor.ORANGE), 0, 1.15, 0.75, 1.3, 1.3, 0.3).block(wool(DyeColor.BROWN), 0, 1.15, 0.6, 1.5, 1.5, 0.2).rot(0, 0, 45)
                                .block(tile(DyeColor.YELLOW), 0, 1.15, 1.0, 0.8, 0.8, 0.12).block(wool(DyeColor.YELLOW), 0, 0.95, -0.2, 1.1, 0.7, 1.4)
                                .block(wool(DyeColor.BROWN), 0, 1.2, -1.3, 0.16, 0.16, 0.8).sway(0, 1.1, -1.0, 24).cube(wool(DyeColor.ORANGE), 0, 1.3, -1.8, 0.3).sway(0, 1.1, -1.0, 24),
                        Moves.fight(PowersNeuB.roar(150, 2.6, 10).weight(14), Moves.pounce(70, 2.4).dmg(1.2), Moves.bite(36).range(0, 3), Powers.trample(150, 1, 12)).gap(12, 20))));

        // ── Zwischenbosse ──
        add(spec("maske_lovers", EntityTypes.WITHER_SKELETON, "Harlekin und Colombine").hp(480).dmg(7).spd(0.31).size(1.35).arm(6).xp(260).boss("PINK", 3)
                .gear((m, r) -> { dye(m, 0x202020, 0xd01838, 0x202020, 0xd01838); trim(m, TrimMaterials.GOLD, TrimPatterns.RAISER); hand(m, Items.GOLDEN_SWORD); })
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuB.duet("maske_x_lover", 400), Parts.look()
                                .block(tile(DyeColor.RED), 0, 1.75, 0.3, 0.45, 0.4, 0.06).block(wool(DyeColor.BLACK), 0, 2.15, 0, 1.0, 0.2, 0.3)
                                .block(conc(DyeColor.YELLOW), 0.14, 1.2, 0.18, 0.2, 0.2, 0.06).rot(0, 0, 45).mirror().block(conc(DyeColor.RED), 0, 0.95, 0.18, 0.2, 0.2, 0.06).rot(0, 0, 45)
                                .item(Items.POPPY, 1.0, 1.4, 0, 0.5).orbit(0.1).ring(3),
                        Moves.fight(
                                Moves.slash(34, 3, 130).then(PowersNeuB.feint(0, 3, 120), 0.5),
                                PowersNeuB.somersault(90, 4),
                                Powers.boomerang(130, Items.POPPY, 2),
                                PowersNeuB.rendezvous(200, "maske_x_lover", 0.06).weight(16),
                                Moves.whirl(150, 3, 24).phase(2),
                                PowersNeuB.hoop(170, 4, 70).phase(2),
                                PowersNeuB.curtain(260, 2, 14).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, Powers.nova(Elem.BLOOD, 5)).on(3, PowersNeuB.curtain(1, 3, 14)))));
        add(spec("maske_organ", EntityTypes.SKELETON, "Die Drehorgel").hp(620).dmg(7.5).spd(0).size(1.8).arm(8).kb(1).xp(260).boss("PURPLE", 3)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.DARK_OAK_PLANKS, 0, 0.7, 0, 1.5, 1.2, 0.9)
                                .block(conc(DyeColor.RED), 0, 0.75, 0.46, 1.2, 0.8, 0.06).block(tile(DyeColor.YELLOW), 0, 0.75, 0.5, 0.7, 0.7, 0.04)
                                .block(Blocks.GOLD_BLOCK, 0.15, 1.65, 0, 0.16, 0.7, 0.16).mirror().block(Blocks.GOLD_BLOCK, 0.45, 1.55, 0, 0.16, 0.5, 0.16).mirror()
                                .block(Blocks.OAK_PLANKS, 0.95, 0.8, 0, 0.16, 0.12, 0.6).spin(0.15)
                                .block(Blocks.DARK_OAK_PLANKS, 0.6, 0.15, 0.5, 0.12, 0.5, 0.5).mirror()
                                .cube(Blocks.NOTE_BLOCK, 1.4, 1.6, 0, 0.3).orbit(0.1).ring(4).phase(2, 9),
                        Moves.fight(
                                PowersNeuB.simon(210, 3, 13).weight(18),
                                Powers.summon(200, "maske_x_monkey", 2, 4),
                                Powers.cone(110, Elem.STEAM, 9, 60),
                                Moves.bolts(60, 5, 70, 0.6, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_TRUMPET.value()),
                                PowersNeuB.bounceBalls(120, 4, 90, Elem.FIRE, Blocks.NOTE_BLOCK),
                                Powers.stillness(230, 2).phase(2),
                                Powers.ringShot(120, Elem.LIGHT, 14, 3).phase(3)
                        ).still().gap(10, 18).on(2, PowersNeuB.simon(1, 4, 13)).on(3, PowersNeuB.simon(1, 5, 13)))));

        // ── Boss ──
        add(spec("maske_regisseur", EntityTypes.WITHER_SKELETON, "Der Regisseur").hp(1500).dmg(10).spd(0.29).size(1.75).arm(10).kb(1).xp(900).boss("PINK", 5)
                .gear((m, r) -> { dye(m, -1, 0x18101c, 0x18101c, 0x8a1a4a); trim(m, TrimMaterials.GOLD, TrimPatterns.VEX); head(m, Items.QUARTZ_BLOCK); hand(m, Items.BLAZE_ROD); })
                .after((m, r) -> fireproof(m))
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuB.masks(260, 150, 0.8), PowersNeuB.audience(2, 46, 0.6), Parts.look()
                                .block(tile(DyeColor.WHITE), 0, 1.78, 0.32, 0.6, 0.6, 0.05)
                                .block(wool(DyeColor.BLACK), 0, 2.25, 0, 0.95, 0.08, 0.95).block(wool(DyeColor.BLACK), 0, 2.55, 0, 0.6, 0.6, 0.6).block(wool(DyeColor.MAGENTA), 0, 2.34, 0, 0.64, 0.12, 0.64)
                                .block(wool(DyeColor.RED), 0, 0.95, -0.34, 1.0, 1.7, 0.07).sway(0, 1.8, -0.3, 9)
                                .block(tile(DyeColor.YELLOW), 1.3, 1.5, 0, 0.5, 0.5, 0.06).orbit(0.06).ring(2)
                                .block(tile(DyeColor.BLUE), 1.3, 1.9, 0.4, 0.5, 0.5, 0.06).orbit(0.06).ring(2).phase(2, 9)
                                .block(tile(DyeColor.RED), 1.5, 1.1, -0.4, 0.5, 0.5, 0.06).orbit(-0.07).ring(3).phase(3, 9)
                                .block(tile(DyeColor.PURPLE), 1.8, 2.2, 0, 0.5, 0.5, 0.06).glow().orbit(0.12).ring(4).phase(5, 9),
                        Moves.fight(
                                PowersNeuB.feint(38, 3.4, 130).dmg(1.3),
                                Moves.slash(34, 3.4, 130).dmg(1.2).then(Moves.stab(0, 5.5).wind(9), 0.5),
                                Moves.bolts(60, 5, 50, 0.8, ParticleTypes.WITCH, SoundEvents.ILLUSIONER_CAST_SPELL),
                                PowersNeuB.hoop(150, 4, 70),
                                PowersNeuB.spotlight(220, 110, 1.8),
                                Powers.summon(260, "maske_puppet", 2, 3).phase(2),
                                PowersNeuB.curtain(230, 2, 15).phase(2),
                                PowersNeuB.strings(220, 16).phase(3),
                                PowersNeuB.somersault(110, 5).phase(3),
                                Powers.swap(190).then(Powers.pulse(0, Elem.BLOOD, 4).wind(10), 0.9).phase(3),
                                PowersNeuB.simon(340, 3, 14).phase(4),
                                Powers.mirrors(340, "maske_mime", 2).phase(4),
                                Powers.barrage(180, Elem.FIRE, 8, 2.2).phase(5)
                        ).gap(7, 13).rage(0.2).range(48)
                                .on(2, PowersNeuB.curtain(1, 3, 15)).on(3, Powers.dome("maske_x_lamp", 4, 8, 0xFF4F8B))
                                .on(4, PowersNeuB.simon(1, 4, 14)).on(5, PowersNeuB.strings(1, 18).then(PowersNeuB.curtain(0, 4, 15), 1)))));
    }
}
