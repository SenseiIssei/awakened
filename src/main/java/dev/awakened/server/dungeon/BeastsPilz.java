package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import dev.awakened.server.mobs.PowersNeuA;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import static dev.awakened.server.dungeon.Bestiary.*;

/** Pilzgruft: Sporen sammeln sich an, wer zu viele hat, verwandelt sich. */
final class BeastsPilz {
    private BeastsPilz() {}

    private static final ParticleOptions SPORE = ParticleTypes.CRIMSON_SPORE;

    static void register() {
        // ── Hilfsgegner ──
        add(post("pilz_x_node", "Myzelknoten", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.MYCELIUM, 0, 0.2, 0, 1.3, 0.4, 1.3).block(Blocks.MUSHROOM_STEM, 0, 0.7, 0, 0.35, 0.7, 0.35).block(wool(DyeColor.PURPLE), 0, 1.2, 0, 0.9, 0.4, 0.9).pulse(0.1),
                        PowersNeuA.node(3.4, 0.008),
                        Moves.fight(Moves.bolts(100, 1, 0, 0.6, SPORE, SoundEvents.SLIME_SQUISH).dmg(0.7)).still().gap(20, 40))));
        add(post("pilz_x_heart", "Wurzelherz", 28, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.MANGROVE_ROOTS, 0, 0.5, 0, 1.0, 1.0, 1.0).cube(Blocks.SHROOMLIGHT, 0, 1.2, 0, 0.6).glow().pulse(0.2).block(Blocks.HANGING_ROOTS, 0.5, 1.3, 0, 0.7, 0.7, 0.7).ring(4),
                        PowersNeuA.node(2.6, 0.004),
                        Moves.fight(Powers.ringShot(120, Elem.ACID, 6, 1).dmg(0.6)).still().gap(20, 40))));
        add(post("pilz_x_pod", "Sporenkapsel", 22, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.SHROOMLIGHT, 0, 0.55, 0, 0.7, 1.0, 0.7).pulse(0.14).block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 1.1, 0, 0.9, 0.2, 0.9),
                        PowersNeuA.hatch(150, "pilz_sporeling", 2))));
        add(spec("pilz_x_twin", EntityTypes.HUSK, "Braunkappe").hp(260).dmg(6.5).spd(0.28).size(1.35).arm(6).kb(0.7).xp(60).elite()
                .gear((m, r) -> dye(m, -1, 0x8a6a4a, 0x6a4a30, 0x3a281a))
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 2.1, 0, 1.5, 0.35, 1.5).block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 2.4, 0, 0.95, 0.3, 0.95),
                        PowersNeuA.sporeHit(1),
                        Moves.fight(Moves.slam(50, 2.6), PowersNeuA.roots(120, Elem.ACID, 3), Moves.pounce(90, 2.4), PowersNeuA.clouds(170, 1)).gap(12, 20))));

        // ── Normale ──
        add(spec("pilz_sporeling", EntityTypes.ZOMBIE, "Sporling").hp(30).dmg(3.5).spd(0.31).size(0.65).xp(10)
                .gear((m, r) -> dye(m, -1, 0xd8c8a8, 0xc8b898, -1))
                .abilities(r -> list(Powers.mortal(), hunt(), Parts.look().block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.15, 0, 1.2, 0.45, 1.2).block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.45, 0, 0.7, 0.25, 0.7),
                        PowersNeuA.sporeHit(1), Moves.fight(Moves.pounce(60, 1.5), Moves.bite(34)).speed(1.1), PowersNeuA.sporeDeath(1, 1.8, 0))));
        add(spec("pilz_puffer", EntityTypes.HUSK, "Bovist").hp(34).dmg(4.5).spd(0.28).size(0.8).xp(13)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost().cube(Blocks.MUSHROOM_STEM, 0, 0.85, 0, 1.1).pulse(0.1).block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 1.4, 0, 0.8, 0.2, 0.8).block(Blocks.MUSHROOM_STEM, 0.3, 0.15, 0, 0.28, 0.3, 0.4).bob(0.08).mirror(),
                        Moves.fight(PowersNeuA.puff(3.2, 3).weight(16), Moves.dash(100, 1, 7).dmg(0.8), Powers.lob(90, Elem.ACID, 1, 1.8, Blocks.BROWN_MUSHROOM_BLOCK).dmg(0.7)), PowersNeuA.sporeDeath(2, 2.8, 0.6))));
        add(spec("pilz_mycelist", EntityTypes.WITCH, "Myzelpfleger").hp(32).dmg(4).spd(0.25).xp(15)
                .abilities(r -> list(Powers.mortal(), Parts.look().block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 2.2, 0, 1.0, 0.2, 1.0).block(Blocks.SHROOMLIGHT, 0.4, 1.2, 0.3, 0.2, 0.3, 0.2).glow().bob(0.08),
                        Moves.fight(PowersNeuA.bed(130, 2.8, 0.05).weight(14), Powers.mend(110, 0.2), Moves.bolts(54, 3, 34, 0.6, SPORE, SoundEvents.SLIME_SQUISH), PowersNeuA.clouds(180, 1)).keep(6, 13))));
        add(spec("pilz_stalker", EntityTypes.BOGGED, "Hutschleicher").hp(32).dmg(5).spd(0.31).xp(15)
                .gear((m, r) -> { dye(m, -1, 0x3a2a22, 0x2e221c, 0x1e1612); hand(m, Items.STONE_SWORD); })
                .abilities(r -> list(Powers.mortal(), hunt(), Parts.look().block(Blocks.RED_MUSHROOM_BLOCK, 0, 1.98, 0, 0.95, 0.24, 0.95).block(Blocks.MUSHROOM_STEM, 0, 2.2, 0, 0.3, 0.3, 0.3),
                        PowersNeuA.sporeHit(1), Moves.fight(PowersNeuA.decoys(130, 4).weight(16), Moves.stab(32, 2.8), Powers.evade(90, Elem.ACID, 2)))));
        add(spec("pilz_caplet", EntityTypes.ZOMBIE, "Kappenträger").hp(50).dmg(4.5).spd(0.25).arm(5).kb(0.4).xp(14)
                .gear((m, r) -> dye(m, -1, 0xc8b898, 0xa89878, 0x6a5a48))
                .abilities(r -> list(Powers.mortal(), hunt(), Powers.guard(150), Parts.look().block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 1.2, 0.45, 1.3, 1.5, 0.2).block(Blocks.MUSHROOM_STEM, 0, 1.2, 0.3, 0.3, 0.3, 0.3),
                        Moves.fight(Powers.trample(120, 1, 9).dmg(1.2), Moves.slam(54, 2), Moves.slash(40, 2.2, 90)))));
        add(spec("pilz_rootling", EntityTypes.SKELETON, "Wurzelspeier").hp(36).dmg(4.5).spd(0.2).xp(14)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Powers.mortal(), Parts.look().ghost().block(Blocks.MANGROVE_ROOTS, 0, 0.5, 0, 0.9, 1.0, 0.9).block(Blocks.MUSHROOM_STEM, 0, 1.3, 0, 0.4, 0.8, 0.4).block(Blocks.RED_MUSHROOM_BLOCK, 0, 1.8, 0, 0.8, 0.3, 0.8).block(Blocks.HANGING_ROOTS, 0.6, 0.5, 0, 0.8, 0.8, 0.8).ring(4),
                        Moves.fight(PowersNeuA.roots(56, Elem.ACID, 3).weight(16), Powers.burrow(170, Elem.ACID, 2.2).dmg(1.1), Moves.bolts(80, 1, 0, 0.9, SPORE, SoundEvents.LLAMA_SPIT)).keep(5, 14))));

        // ── Elite ──
        add(spec("pilz_brood", EntityTypes.HUSK, "Brutkappe").hp(210).dmg(6).spd(0.23).size(1.5).arm(3).kb(0.7).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), Parts.look().ghost()
                                .block(Blocks.MUSHROOM_STEM, 0, 0.8, 0, 0.7, 1.6, 0.7)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 1.8, 0, 1.9, 0.5, 1.9)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.2, 0, 1.2, 0.4, 1.2)
                                .cube(Blocks.SHROOMLIGHT, 0.75, 1.35, 0, 0.3).glow().pulse(0.2).ring(5),
                        Moves.fight(Powers.totems(170, "pilz_x_pod", 2, 4, 4).weight(16), PowersNeuA.clouds(140, 2), Powers.lob(90, Elem.ACID, 2, 2, Blocks.RED_MUSHROOM_BLOCK), Moves.slam(70, 2.8)).gap(14, 22), PowersNeuA.sporeDeath(3, 4, 0.8))));
        add(spec("pilz_gardener", EntityTypes.WITHER_SKELETON, "Der Gruftgärtner").hp(200).dmg(6.5).spd(0.27).size(1.3).arm(5).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, 0x3a2e22, 0x4a3a2a, 0x2e2418, 0x1e1812); hand(m, Items.NETHERITE_HOE); })
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.RED_MUSHROOM, 0.35, 1.75, -0.1, 0.5, 0.5, 0.5).mirror().block(Blocks.BROWN_MUSHROOM, 0, 2.1, -0.1, 0.5, 0.5, 0.5).block(Blocks.SHROOMLIGHT, -0.5, 0.9, 0.3, 0.22, 0.3, 0.22).glow(),
                        Moves.fight(PowersNeuA.rows(100, Elem.ACID, 4, 9).weight(14), Moves.slash(38, 3, 150), PowersNeuA.bed(150, 3.2, 0.04), Powers.revive(170, 3)).gap(12, 20), PowersNeuA.sporeHit(1))));
        add(spec("pilz_hulk", EntityTypes.IRON_GOLEM, "Morschkoloss").hp(270).dmg(7.5).spd(0.23).size(1.15).arm(4).kb(1).xp(60).elite()
                .abilities(r -> list(hunt(), Parts.look().block(Blocks.BROWN_MUSHROOM_BLOCK, 0, 2.6, -0.1, 1.9, 0.45, 1.6).block(Blocks.MUSHROOM_STEM, 0.8, 1.7, 0.1, 0.5, 0.2, 0.7).mirror().block(Blocks.PODZOL, 0, 1.8, -0.45, 1.1, 1.0, 0.4).block(Blocks.RED_MUSHROOM, 0.4, 2.95, 0, 0.6, 0.6, 0.6),
                        PowersNeuA.crumble(Elem.ACID, 4, 1.1),
                        Moves.fight(Moves.slam(54, 3), Moves.quake(140, 9), Powers.cone(120, Elem.ACID, 7, 60), Powers.grab(130, 30)).gap(14, 22), Powers.splitOnDeath("pilz_sporeling", 3))));

        // ── Zwischenbosse ──
        // Immer nur eine Kappe ist offen und verwundbar; Wurzeln und Wolken treiben Sporen hoch.
        add(spec("pilz_twins", EntityTypes.HUSK, "Rotkappe, Zwilling der Braunkappe").hp(520).dmg(7).spd(0.29).size(1.4).arm(6).kb(0.8).xp(260).boss("RED", 3)
                .gear((m, r) -> dye(m, -1, 0xe0d0b0, 0xb83028, 0x5a1a16))
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuA.caps("pilz_x_twin", 160), PowersNeuA.sporeHit(1), PowersNeuA.sporeWatch(8, "pilz_sporeling", 4), Parts.look()
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.15, 0, 1.6, 0.35, 1.6)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.45, 0, 1.05, 0.3, 1.05)
                                .cube(Blocks.SHROOMLIGHT, 0, 2.75, 0, 0.3).glow().pulse(0.2)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 1.3, 1.3, 0, 0.4, 0.2, 0.4).orbit(0.09).ring(3).phase(2, 9),
                        Moves.fight(
                                Moves.pounce(70, 2.4).range(3, 13).dmg(1.3).then(Moves.slam(0, 2.6).wind(9), 0.5),
                                Moves.slash(36, 3, 130),
                                PowersNeuA.roots(100, Elem.ACID, 3),
                                PowersNeuA.clouds(150, 2),
                                PowersNeuA.rows(160, Elem.ACID, 5, 10),
                                PowersNeuA.bounce(260, 4, 8).weight(6),
                                Powers.ringShot(130, Elem.ACID, 12, 2).phase(2),
                                PowersNeuA.decoys(190, 5).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, Powers.nova(Elem.ACID, 5)).on(3, PowersNeuA.clouds(1, 4)))));
        // Merken: erst zeigt es die Reihenfolge der Viertel, dann schlaegt es genau so zu. Sprungkappen waschen Sporen ab.
        add(spec("pilz_oracle", EntityTypes.SKELETON, "Das Faulorakel").hp(600).dmg(7.5).spd(0).size(1.8).arm(6).kb(1).xp(260).boss("PURPLE", 3)
                .after((m, r) -> { ghost(m); m.setNoAi(true); })
                .abilities(r -> list(PowersNeuA.sporeWatch(8, "pilz_sporeling", 3), Parts.look().ghost()
                                .block(Blocks.MUSHROOM_STEM, 0, 0.7, 0, 0.8, 1.4, 0.8)
                                .block(Blocks.WARPED_WART_BLOCK, 0, 1.6, 0, 2.0, 0.4, 2.0)
                                .block(Blocks.WARPED_WART_BLOCK, 0, 1.95, 0, 1.2, 0.35, 1.2)
                                .cube(Blocks.SHROOMLIGHT, 0, 1.1, 0.42, 0.3).glow().pulse(0.3)
                                .cube(Blocks.SHROOMLIGHT, 0.28, 0.75, 0.38, 0.14).glow().mirror()
                                .block(Blocks.HANGING_ROOTS, 0.75, 1.1, 0, 0.9, 0.9, 0.9).ring(5)
                                .cube(Blocks.AMETHYST_BLOCK, 1.5, 1.7, 0, 0.22).glow().orbit(0.07).ring(4),
                        Moves.fight(
                                PowersNeuA.prophecy(170, 3, 14).weight(18),
                                Powers.ringShot(90, Elem.ACID, 14, 2),
                                PowersNeuA.roots(90, Elem.ACID, 5),
                                PowersNeuA.clouds(150, 2),
                                PowersNeuA.bounce(240, 5, 9).weight(8),
                                Powers.totems(240, "pilz_x_pod", 2, 3, 6),
                                Powers.pulse(80, Elem.ACID, 4.4).phase(2),
                                Powers.spiral(170, Elem.ACID, 3, 60).phase(2),
                                PowersNeuA.prophecy(260, 5, 14).phase(3).weight(14)
                        ).still().gap(10, 18).on(2, PowersNeuA.prophecy(1, 4, 14)).on(3, Powers.dome("pilz_x_heart", 3, 7, 0x9A6AC8)))));

        // ── Boss ──
        // Sporen zaehlen: zu viele verwandeln. Myzelfelder heilen sie, also wegziehen oder zerschlagen. Kapseln vor dem Schluepfen brechen.
        add(spec("pilz_mutter", EntityTypes.RAVAGER, "Die Myzelmutter").hp(1500).dmg(9.5).spd(0.27).size(1.5).arm(9).kb(1).xp(900).boss("PURPLE", 5)
                .abilities(r -> list(hunt(), Powers.unstuck(), PowersNeuA.sporeHit(1), PowersNeuA.sporeWatch(8, "pilz_sporeling", 5), Parts.look()
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.45, -0.2, 3.0, 0.6, 3.0)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 2.95, -0.2, 2.1, 0.5, 2.1)
                                .block(Blocks.RED_MUSHROOM_BLOCK, 0, 3.35, -0.2, 1.1, 0.4, 1.1)
                                .block(Blocks.MUSHROOM_STEM, 0.75, 2.8, 0.5, 0.35, 0.16, 0.35).ring(5)
                                .block(Blocks.MYCELIUM, 0, 1.6, -0.2, 1.7, 1.0, 2.2)
                                .block(Blocks.HANGING_ROOTS, 0.9, 1.6, 0.9, 1.0, 1.2, 1.0).mirror()
                                .cube(Blocks.SHROOMLIGHT, 0.45, 1.7, 1.3, 0.26).glow().mirror()
                                .block(Blocks.SHROOMLIGHT, 1.9, 2.0, 0, 0.3, 0.4, 0.3).glow().orbit(0.06).ring(4).phase(3, 9),
                        Moves.fight(
                                Moves.bite(40).range(0, 3.2).dmg(1.2).then(Moves.slam(0, 3).wind(10), 0.5),
                                Moves.slam(64, 3.4).dmg(1.4),
                                PowersNeuA.roots(90, Elem.ACID, 5),
                                PowersNeuA.clouds(140, 3),
                                Powers.totems(260, "pilz_x_node", 2, 3, 4).weight(13),
                                PowersNeuA.bounce(260, 5, 9).weight(8),
                                Powers.totems(240, "pilz_x_pod", 2, 4, 7).phase(2),
                                PowersNeuA.rows(140, Elem.ACID, 6, 12).phase(2),
                                Powers.trample(140, 2, 14).phase(2),
                                Moves.quake(130, 11).phase(3).then(Moves.quake(0, 11).wind(9), 0.6),
                                PowersNeuA.prophecy(280, 4, 15).phase(3).weight(12),
                                Powers.devour(260, 0.04).phase(4),
                                Powers.barrage(170, Elem.ACID, 10, 2.2).phase(4),
                                Powers.implode(210, Elem.ACID, 6.5).phase(5)
                        ).gap(7, 13).rage(0.2).range(48)
                                .on(2, Powers.totems(1, "pilz_x_node", 3, 4, 5)).on(3, PowersNeuA.prophecy(1, 5, 15))
                                .on(4, Powers.dome("pilz_x_heart", 4, 8, 0x9A6AC8)).on(5, PowersNeuA.clouds(1, 6).then(PowersNeuA.bounce(0, 6, 9), 1)))));
    }
}
