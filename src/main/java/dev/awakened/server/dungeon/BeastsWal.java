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

/** Walkadaver: Parasiten, Taucher und Leuchtwesen im Innern, zuletzt das Herz, das noch schlaegt. */
final class BeastsWal {
    private BeastsWal() {}

    static void register() {
        // ── Hilfsgegner ──
        add(post("wal_x_artery", "Offene Arterie", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.CRIMSON_HYPHAE, 0, 0.5, 0, 0.6, 1.0, 0.6).pulse(0.12).block(Blocks.NETHER_WART_BLOCK, 0, 1.2, 0, 0.8, 0.5, 0.8).pulse(0.18).cube(Blocks.REDSTONE_BLOCK, 0, 1.55, 0, 0.35).glow().pulse(0.2),
                        Powers.shimmer(ParticleTypes.CRIMSON_SPORE, 3, 0.4),
                        Moves.fight(Powers.lob(90, Elem.BLOOD, 1, 1.8, Blocks.NETHER_WART_BLOCK).dmg(0.8)).still())));
        add(post("wal_x_tooth", "Loser Zahn", 26, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.BONE_BLOCK, 0, 0.6, 0, 0.6, 1.2, 0.6).block(Blocks.CALCITE, 0, 1.4, 0, 0.4, 0.6, 0.4).block(Blocks.CALCITE, 0, 1.8, 0, 0.2, 0.4, 0.2),
                        Moves.fight(Powers.pulse(80, Elem.IRON, 2.6)).still())));

        // ── Normale ──
        add(spec("wal_drifter", EntityTypes.DROWNED, "Treibling").hp(44).dmg(4).spd(0.25).xp(13)
                .gear((m, r) -> dye(m, 0x3a5a5a, 0x5a3a44, 0x3a5a5a, 0x2a3a40))
                .abilities(r -> list(Powers.mortal(), Parts.look().cube(Blocks.SEA_LANTERN, 0.3, 1.4, -0.28, 0.16).glow().pulse(0.2).cube(Blocks.SEA_LANTERN, -0.2, 1.0, -0.28, 0.12).glow().pulse(0.2).block(Blocks.DRIED_KELP_BLOCK, 0.3, 0.9, 0.1, 0.06, 0.9, 0.2).sway(0.3, 1.4, 0.1, 22).mirror(),
                        Moves.fight(PowersNeuB.undertow(100, 4.5).weight(14), Moves.slash(36, 2.4, 100)))));
        add(spec("wal_angler", EntityTypes.HUSK, "Laternenangler").hp(36).dmg(5).spd(0.27).size(0.9).xp(16)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost()
                                .block(Blocks.BLACKSTONE, 0, 0.9, 0, 1.0, 0.9, 1.2).bob(0.08)
                                .block(Blocks.NETHERRACK, 0, 0.65, 0.5, 0.8, 0.3, 0.4).bob(0.08)
                                .block(Blocks.BONE_BLOCK, 0.28, 0.85, 0.65, 0.08, 0.4, 0.08).bob(0.08).mirror().block(Blocks.BONE_BLOCK, 0.12, 0.6, 0.68, 0.08, 0.3, 0.08).bob(0.08).mirror()
                                .block(Blocks.BLACKSTONE, 0, 0.95, -0.85, 0.12, 0.8, 0.5).sway(0, 0.95, -0.6, 18)
                                .block(Blocks.BLACKSTONE, 0, 1.6, 0.3, 0.08, 0.08, 0.8).rot(-25, 0, 0).bob(0.08).cube(Blocks.SEA_LANTERN, 0, 1.85, 0.75, 0.24).glow().bob(0.12),
                        Moves.fight(PowersNeuB.lureLight(120, 2.6).weight(18), Moves.dash(80, 1, 8), Moves.bolts(90, 2, 20, 0.6, ParticleTypes.GLOW, SoundEvents.GLOW_SQUID_SQUIRT)).fly(5, 0.4, 0.24))));
        add(spec("wal_lamprey", EntityTypes.SILVERFISH, "Neunauge").hp(24).dmg(4).spd(0.33).size(2.4).xp(12)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().block(Blocks.MUD, 0, 0.18, 0.1, 0.24, 0.22, 0.4).block(Blocks.MUD, 0, 0.16, -0.25, 0.18, 0.16, 0.4).sway(0, 0.16, 0, 20).block(Blocks.MUD, 0, 0.15, -0.55, 0.1, 0.1, 0.3).sway(0, 0.16, 0, 30).block(conc(DyeColor.RED), 0, 0.18, 0.32, 0.16, 0.16, 0.04),
                        Moves.fight(PowersNeuB.cling(80, 70, true, 0xA02040).weight(16), Moves.bite(34), Moves.pounce(70, 1.4)).speed(1.1),
                        Powers.poolOnDeath(Elem.BLOOD, 1.8, 0.35, 60))));
        add(spec("wal_diver", EntityTypes.DROWNED, "Versunkener Taucher").hp(40).dmg(4.5).spd(0.25).arm(5).xp(15)
                .gear((m, r) -> { plate(m, Items.COPPER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.COPPER_BOOTS); hand(m, Items.CROSSBOW); })
                .abilities(r -> list(Powers.mortal(), Parts.look().block(copper(), 0, 1.78, 0, 0.75, 0.7, 0.75).block(glass(DyeColor.CYAN), 0, 1.78, 0.36, 0.4, 0.36, 0.08).glow().block(copper(), 0.18, 1.15, -0.34, 0.26, 0.6, 0.24).mirror(),
                        Moves.fight(PowersNeuB.tether(110, 4, 90).weight(16), Moves.bolts(54, 2, 10, 1.0, ParticleTypes.BUBBLE_POP, SoundEvents.CROSSBOW_SHOOT), Moves.slash(60, 2, 90).dmg(0.8)).keep(5, 13))));
        add(spec("wal_polyp", EntityTypes.SKELETON, "Leuchtpolyp").hp(34).dmg(4).spd(0.1).kb(1).xp(15)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(Parts.look().ghost().block(Blocks.BUBBLE_CORAL_BLOCK, 0, 0.4, 0, 0.6, 0.8, 0.6).block(glass(DyeColor.CYAN), 0, 1.15, 0, 0.9, 0.5, 0.9).pulse(0.1).cube(Blocks.SEA_LANTERN, 0, 1.15, 0, 0.4).glow().pulse(0.2)
                                .block(Blocks.BUBBLE_CORAL_BLOCK, 0.4, 1.5, 0, 0.1, 0.6, 0.1).rot(0, 0, -25).sway(0.3, 1.2, 0, 14).ring(5),
                        Moves.fight(PowersNeuB.glowPulse(90, 8, 0.25).weight(14), Powers.summon(200, "wal_mite", 2, 2), Moves.bolts(60, 3, 40, 0.6, ParticleTypes.GLOW, SoundEvents.GLOW_SQUID_SQUIRT)).fly(6, 0.4, 0.08))));
        add(spec("wal_mite", EntityTypes.SILVERFISH, "Bauchmilbe").hp(16).dmg(3).spd(0.34).size(1.7).xp(8)
                .abilities(r -> list(Parts.look().block(Blocks.CRIMSON_NYLIUM, 0, 0.22, 0, 0.34, 0.2, 0.4).cube(Blocks.SEA_LANTERN, 0.08, 0.34, -0.05, 0.08).glow().mirror(),
                        PowersNeuB.breed("wal_mite", 3, 2), Powers.zeal(),
                        Moves.fight(Moves.bite(26), Moves.pounce(60, 1)).speed(1.15).gap(8, 18))));

        // ── Elite ──
        add(spec("wal_parasite", EntityTypes.CAVE_SPIDER, "Hirnwurm").hp(150).dmg(6).spd(0.33).size(1.7).arm(3).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), PowersNeuB.possess(160), Parts.look().ghost().cube(Blocks.BRAIN_CORAL_BLOCK, 0, 0.45, 0.2, 0.6).pulse(0.1).block(Blocks.NETHER_WART_BLOCK, 0, 0.35, -0.3, 0.3, 0.3, 0.6).sway(0, 0.35, 0, 16).block(Blocks.NETHER_WART_BLOCK, 0, 0.3, -0.8, 0.2, 0.2, 0.5).sway(0, 0.35, 0, 24).block(Blocks.BONE_BLOCK, 0.35, 0.25, 0.4, 0.08, 0.08, 0.5).rot(0, 30, 0).mirror(),
                        Moves.fight(Powers.stalk(140), Moves.bite(34).range(0, 3), Powers.gaze(150).dmg(0.9), Moves.pounce(80, 1.8), Powers.cone(140, Elem.ACID, 6, 60)).gap(12, 20))));
        add(spec("wal_harpooner", EntityTypes.STRAY, "Letzter Harpunier").hp(200).dmg(6.5).spd(0.27).size(1.3).arm(6).kb(0.5).xp(60).elite()
                .gear((m, r) -> { dye(m, 0xd8b040, 0xd8b040, 0x3a4a5a, 0x202830); hand(m, Items.TRIDENT); })
                .abilities(r -> list(hunt(), Parts.look().item(Items.TRIDENT, 0.25, 1.4, -0.4, 1.2).mirror().block(Blocks.BARREL, 0, 1.0, -0.5, 0.5, 0.5, 0.4).block(wool(DyeColor.YELLOW), 0, 2.0, 0, 0.85, 0.08, 0.85),
                        Moves.fight(PowersNeuB.harpoonNet(130, 4).weight(16), Powers.hook(100, 14), PowersNeuB.tether(150, 4, 80), Moves.stab(40, 4.6), Powers.boomerang(140, Items.TRIDENT, 1)).keep(4, 12).gap(13, 21))));
        add(spec("wal_bloom", EntityTypes.HUSK, "Blutblüte").hp(220).dmg(6).spd(0.16).size(1.4).arm(4).kb(1).xp(60).elite()
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), PowersNeuB.bloomCycle(120, 70, 9, 0.06), Parts.look().ghost()
                                .block(Blocks.CRIMSON_STEM, 0, 0.4, 0, 0.4, 0.8, 0.4)
                                .block(Blocks.NETHER_WART_BLOCK, 0.55, 1.1, 0, 0.8, 0.16, 0.6).rot(0, 0, 28).sway(0.2, 0.9, 0, 8).ring(6)
                                .cube(Blocks.SHROOMLIGHT, 0, 1.15, 0, 0.45).glow().pulse(0.15).block(Blocks.WARPED_WART_BLOCK, 0.2, 1.4, 0, 0.08, 0.5, 0.08).ring(4),
                        Moves.fight(PowersNeuB.sporeRing(130, Elem.ACID, 10, 70).weight(14), Powers.rain(120, Elem.ACID, 2), Powers.seekers(110, Elem.BLOOD, 2, Blocks.NETHER_WART_BLOCK), Powers.lure(200, Elem.ACID)).gap(14, 22))));

        // ── Zwischenbosse ──
        add(spec("wal_eye", EntityTypes.SKELETON, "Das Auge des Wals").hp(580).dmg(7.5).spd(0).size(1.9).arm(6).kb(1).xp(260).boss("BLUE", 3)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(PowersNeuB.eyelid(), Parts.look().ghost()
                                .block(Blocks.NETHER_WART_BLOCK, 0, 0.3, 0, 1.4, 0.6, 1.4)
                                .cube(Blocks.CALCITE, 0, 1.2, 0, 1.1).block(conc(DyeColor.CYAN), 0, 1.2, 0.56, 0.7, 0.7, 0.04).block(conc(DyeColor.BLACK), 0, 1.2, 0.6, 0.24, 0.6, 0.04).pulse(0.15)
                                .block(Blocks.CRIMSON_HYPHAE, 0, 1.85, 0.1, 1.3, 0.3, 1.2).sway(0, 1.7, -0.5, 8)
                                .block(Blocks.NETHER_WART_BLOCK, 0.7, 0.9, 0, 0.3, 1.2, 0.4).mirror()
                                .cube(Blocks.SEA_LANTERN, 1.2, 1.2, 0, 0.2).glow().orbit(0.1).ring(4).phase(2, 9),
                        Moves.fight(
                                PowersNeuB.searchlight(140, 14, 36, 2.2, 120).weight(18),
                                Powers.gaze(120),
                                Powers.beam(180, Elem.VOID, 2, 16, 2.4, 80, true),
                                Moves.bolts(56, 5, 60, 0.7, ParticleTypes.GLOW, SoundEvents.GLOW_SQUID_SQUIRT),
                                PowersNeuB.deepDark(320, 3, 12).phase(2),
                                Powers.summon(240, "wal_mite", 3, 5).phase(2),
                                PowersNeuB.pressure(220, 2, 16).phase(3)
                        ).still().gap(16, 26).on(2, PowersNeuB.deepDark(1, 4, 12)).on(3, PowersNeuB.searchlight(1, 15, 46, -2.6, 140)))));
        add(spec("wal_maw", EntityTypes.RAVAGER, "Der Schlund").hp(660).dmg(8).spd(0.24).size(1.15).arm(8).kb(1).xp(260).boss("RED", 3)
                .abilities(r -> list(hunt(), Powers.unstuck(), Parts.look()
                                .block(Blocks.NETHER_WART_BLOCK, 0, 2.1, 0, 1.7, 0.8, 2.2)
                                .block(Blocks.CRIMSON_HYPHAE, 0, 1.9, 1.6, 1.6, 0.4, 0.9).rot(-18, 0, 0).sway(0, 1.9, 1.0, 10)
                                .block(Blocks.BONE_BLOCK, 0.6, 1.55, 1.9, 0.18, 0.5, 0.18).mirror().block(Blocks.BONE_BLOCK, 0.25, 1.55, 2.0, 0.18, 0.5, 0.18).mirror()
                                .block(Blocks.DEAD_BUBBLE_CORAL_BLOCK, 0.9, 1.6, -0.3, 0.4, 0.9, 1.0).mirror()
                                .cube(Blocks.SEA_LANTERN, 0.5, 2.6, -0.6, 0.25).glow().pulse(0.2).mirror()
                                .block(Blocks.BONE_BLOCK, 0, 2.7, -0.2, 0.2, 0.7, 1.4).phase(2, 9),
                        Moves.fight(
                                PowersNeuB.swallow(210, 9, 0.02).weight(16),
                                PowersNeuB.jaws(150, 7, 8, Blocks.BONE_BLOCK).weight(14),
                                Moves.bite(40).range(0, 3.2).dmg(1.2),
                                Powers.trample(130, 1, 13),
                                Powers.cone(130, Elem.ACID, 8, 60),
                                PowersNeuB.undertow(130, 6).phase(2),
                                Powers.summon(260, "wal_lamprey", 2, 3).phase(2),
                                Powers.burrow(200, Elem.BLOOD, 4).phase(3)
                        ).gap(10, 17).rage(0.3).on(2, Powers.dome("wal_x_tooth", 3, 6, 0xF0E8D8)).on(3, PowersNeuB.jaws(1, 8, 9, Blocks.BONE_BLOCK).then(PowersNeuB.jaws(0, 8, 9, Blocks.BONE_BLOCK), 1)))));

        // ── Boss ──
        add(spec("wal_herz", EntityTypes.SKELETON, "Das Herz des Wals").hp(1500).dmg(9.5).spd(0).size(2.0).arm(8).kb(1).xp(900).boss("RED", 5)
                .after((m, r) -> { ghost(m); fireproof(m); m.setNoAi(true); })
                .abilities(r -> list(PowersNeuB.heartbeat(96, 9, 14, 0.5), PowersNeuB.arteries("wal_x_artery", 3, 9, 700, 0.001), Parts.look().ghost()
                                .cube(Blocks.NETHER_WART_BLOCK, 0.12, 1.4, 0, 1.1).rot(0, 25, 12).pulse(0.1)
                                .cube(Blocks.CRIMSON_HYPHAE, -0.35, 1.3, 0.1, 0.8).rot(10, -20, 0).pulse(0.14)
                                .cube(Blocks.SHROOMLIGHT, 0, 1.35, 0.15, 0.6).rot(30, 45, 0).glow().pulse(0.22)
                                .block(Blocks.CRIMSON_STEM, 0.45, 2.2, 0, 0.3, 0.9, 0.3).rot(0, 0, -18).block(Blocks.CRIMSON_STEM, -0.3, 2.3, 0.1, 0.36, 1.0, 0.36).rot(0, 0, 10)
                                .block(Blocks.BONE_BLOCK, 1.15, 1.0, 0, 0.2, 2.2, 0.2).rot(0, 0, 14).ring(6)
                                .block(Blocks.NETHER_WART_BLOCK, 0, 0.2, 0, 1.8, 0.4, 1.8)
                                .cube(Blocks.SEA_LANTERN, 1.6, 1.8, 0, 0.24).glow().orbit(0.08).ring(4).phase(3, 9)
                                .cube(Blocks.REDSTONE_BLOCK, 1.3, 0.8, 0, 0.26).glow().orbit(-0.14).ring(3).phase(5, 9),
                        Moves.fight(
                                PowersNeuB.clots(130, 5, 13, Blocks.NETHER_WART_BLOCK),
                                Powers.ringShot(90, Elem.BLOOD, 12, 2),
                                Powers.rain(130, Elem.BLOOD, 3),
                                Powers.lob(80, Elem.BLOOD, 3, 2.2, Blocks.NETHER_WART_BLOCK),
                                PowersNeuB.pressure(210, 2, 18).phase(2),
                                Powers.summon(260, "wal_drifter", 2, 3).phase(2),
                                PowersNeuB.sporeRing(150, Elem.BLOOD, 13, 60).phase(2),
                                PowersNeuB.deepDark(360, 4, 14).phase(3),
                                PowersNeuB.jaws(200, 8, 9, Blocks.BONE_BLOCK).phase(3),
                                Powers.implode(220, Elem.BLOOD, 6.5).phase(4).range(0, 18),
                                PowersNeuB.searchlight(240, 16, 34, 2.4, 110).phase(4),
                                Powers.spiral(170, Elem.BLOOD, 3, 60).phase(5)
                        ).still().gap(8, 14).range(48)
                                .on(2, PowersNeuB.pressure(1, 3, 18)).on(3, PowersNeuB.deepDark(1, 4, 14))
                                .on(4, Powers.nova(Elem.BLOOD, 7)).on(5, PowersNeuB.deepDark(1, 6, 14)))));
    }
}
