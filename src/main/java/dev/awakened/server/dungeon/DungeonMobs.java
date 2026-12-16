package dev.awakened.server.dungeon;

import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * Alle Dungeon-Gegner und -Bosse. Werte gelten fuer Rang F und wachsen mit
 * dem Rang (Mobs.spawn). Alle kaempfen mit eigenen Angriffen (Moves, Powers).
 */
public final class DungeonMobs {
    private DungeonMobs() {}

    static ItemStack dyed(Item i, int rgb) {
        ItemStack s = new ItemStack(i);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        return s;
    }

    static void armor(Mob m, int rgb) {
        m.setItemSlot(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, rgb));
        m.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, rgb));
        m.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, rgb));
        m.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, rgb));
    }

    static void hand(Mob m, Item i) { m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i)); }
    static void head(Mob m, Item i) { m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(i)); }

    @SafeVarargs
    static List<Ability> list(Ability... a) { return new ArrayList<>(List.of(a)); }

    static void baby(Mob m) {
        if (m instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setBaby(false);
    }

    /** Registrieren wie in Bestiary: Vanilla-Zufall weg, Diener an den Herrn gebunden. */
    private static void add(MobSpec s) { Bestiary.add(s); }

    public static void register() {
        Parts.init();
        Hits.init();

        // ── Hilfsgegner der Bosse ──
        add(Bestiary.post("spider_x_egg", "Eiersack", 20, 2)
                .abilities(r -> list(Parts.look().ghost().cube(Blocks.BONE_BLOCK, 0, 0.5, 0, 0.8).pulse(0.1).cube(Blocks.COBWEB, 0, 0.6, 0, 1.2),
                        Powers.poolOnDeath(Elem.WEB, 2, 0.2, 60))));
        add(Bestiary.post("demon_x_brazier", "Seelenfeuer", 24, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.POLISHED_BLACKSTONE, 0, 0.45, 0, 0.6, 0.9, 0.6).cube(Blocks.MAGMA_BLOCK, 0, 1.1, 0, 0.5).glow(),
                        Powers.shimmer(ParticleTypes.FLAME, 4, 0.3), Moves.fight(Powers.pulse(90, Elem.FIRE, 3)).still())));
        add(Bestiary.post("void_x_anchor", "Leerenanker", 28, 3)
                .abilities(r -> list(Parts.look().ghost().block(Blocks.CRYING_OBSIDIAN, 0, 0.7, 0, 0.6, 1.4, 0.6).cube(Blocks.AMETHYST_BLOCK, 0.7, 1.2, 0, 0.2).glow().orbit(0.12).ring(2),
                        Moves.fight(Moves.bolts(70, 1, 0, 0.6, ParticleTypes.REVERSE_PORTAL, SoundEvents.SHULKER_SHOOT)).still())));

        // ── Goblinhoehle ──
        add(new MobSpec("goblin", EntityTypes.ZOMBIE, "Goblin").hp(14).dmg(3).spd(0.3).size(0.7).xp(8)
                .gear((m, r) -> { armor(m, 0x4f8a2b); hand(m, r >= 2 ? Items.IRON_SWORD : Items.WOODEN_SWORD); })
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.slash(34, 2, 90), Moves.pounce(100, 1.3).dmg(0.9)))));
        add(new MobSpec("goblin_archer", EntityTypes.SKELETON, "Goblin-Bogenschütze").hp(12).dmg(2).spd(0.28).size(0.75).xp(9)
                .gear((m, r) -> { armor(m, 0x3d6e22); hand(m, Items.BOW); })
                .abilities(r -> list(Moves.fight(Moves.bolts(48, 1, 0, 1.1, ParticleTypes.CRIT, SoundEvents.ARROW_SHOOT).dmg(1.3), Powers.evade(90, Elem.ACID, 1),
                        Moves.slash(60, 1.8, 80)).keep(6, 14))));
        add(new MobSpec("hobgoblin", EntityTypes.ZOMBIE, "Hobgoblin").hp(40).dmg(6).spd(0.27).size(1.35).kb(0.4).xp(30).elite()
                .gear((m, r) -> { armor(m, 0x2f5a18); hand(m, Items.IRON_AXE); })
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.slam(56, 2.3), Moves.slash(38, 2.8, 120), Powers.trample(150, 1, 11), Moves.whirl(160, 2.2, 22)).gap(14, 24))));
        add(new MobSpec("goblin_shaman", EntityTypes.WITCH, "Goblin-Schamane").hp(30).dmg(3).spd(0.26).size(0.8).xp(30).elite()
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Powers.lob(70, Elem.ACID, 1, 2, Blocks.SLIME_BLOCK), Powers.mend(120, 0.2), Powers.summon(300, "goblin", 2, 4),
                        Powers.rain(150, Elem.ACID, 2), Powers.pulse(110, Elem.ACID, 2.6)).keep(6, 12).gap(14, 24))));
        add(new MobSpec("goblin_chief", EntityTypes.ZOMBIE, "Goblin-Häuptling Kargalgan").hp(160).dmg(7).spd(0.27).size(1.8).xp(220)
                .boss("GREEN", 2)
                .gear((m, r) -> { armor(m, 0x1f4010); head(m, Items.GOLDEN_HELMET); hand(m, Items.IRON_AXE); })
                .abilities(r -> list(Abilities.aggro(32), Powers.unstuck(), Moves.fight(
                        Moves.slash(34, 3, 120).then(Moves.slam(0, 2.6).wind(10), 0.5),
                        Moves.slam(60, 3).dmg(1.3),
                        Moves.whirl(130, 3, 34),
                        Powers.boomerang(100, Items.IRON_AXE, 2),
                        Powers.trample(140, 1, 13),
                        Powers.summon(240, "goblin", 3, 6),
                        Moves.quake(130, 9).phase(2).then(Moves.quake(0, 9).wind(9), 0.5),
                        Powers.sunder(100, 3.4).phase(2)
                ).gap(9, 17).rage(0.35).on(2, Powers.wall(1, Elem.ACID, 12, 3, Blocks.MOSS_BLOCK)))));

        // ── Spinnenhoehle ──
        add(new MobSpec("cave_crawler", EntityTypes.CAVE_SPIDER, "Höhlenkriecher").hp(12).dmg(2.5).spd(0.32).size(1.2).xp(8)
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.bite(30), Moves.pounce(80, 1.2).dmg(0.9)), Powers.touch(Elem.ACID))));
        add(new MobSpec("venom_spider", EntityTypes.SPIDER, "Giftspinne").hp(22).dmg(3.5).spd(0.32).size(1.1).xp(12)
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.bite(32), Moves.pounce(80, 1.6), Powers.lob(130, Elem.WEB, 1, 1.6, Blocks.COBWEB).dmg(0.5),
                        Moves.bolts(90, 3, 24, 0.7, ParticleTypes.ITEM_SLIME, SoundEvents.LLAMA_SPIT).dmg(0.7)), Powers.touch(Elem.ACID))));
        add(new MobSpec("broodmother", EntityTypes.SPIDER, "Brutmutter").hp(70).dmg(5).spd(0.3).size(1.8).kb(0.5).xp(40).elite()
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.bite(34).range(0, 2.8), Powers.summon(220, "cave_crawler", 3, 5), Powers.rain(150, Elem.ACID, 2),
                        Powers.lob(110, Elem.WEB, 2, 2, Blocks.COBWEB).dmg(0.6), Moves.slam(70, 2.8)).gap(14, 22))));
        add(new MobSpec("arachne", EntityTypes.SPIDER, "Spinnenmutter Arachne").hp(220).dmg(7).spd(0.3).size(3.2).xp(260)
                .boss("PURPLE", 3)
                .abilities(r -> list(Abilities.aggro(32), Powers.unstuck(), Powers.touch(Elem.ACID), Moves.fight(
                        Moves.bite(34).range(0, 3.4).then(Moves.stab(0, 5).wind(9), 0.5),
                        Moves.stab(50, 5),
                        Moves.pounce(90, 3.4).range(4, 14).dmg(1.3),
                        Powers.cone(120, Elem.ACID, 8, 60),
                        Powers.lob(110, Elem.WEB, 4, 2, Blocks.COBWEB).dmg(0.6),
                        Powers.summon(230, "venom_spider", 3, 6),
                        Powers.spiral(150, Elem.WEB, 2, 60).phase(2),
                        Powers.rain(150, Elem.ACID, 4).phase(2),
                        Powers.burrow(200, Elem.WEB, 4).phase(3)
                ).gap(9, 16).rage(0.3).on(2, Powers.nova(Elem.ACID, 6)).on(3, Powers.dome("spider_x_egg", 4, 7, 0xC080FF)))));

        // ── Krypta ──
        add(new MobSpec("crypt_skeleton", EntityTypes.SKELETON, "Grabskelett").hp(20).dmg(3).spd(0.27).xp(10)
                .gear((m, r) -> { hand(m, Items.BOW); head(m, Items.CHAINMAIL_HELMET); })
                .abilities(r -> list(Moves.fight(Moves.bolts(46, 1, 0, 1.1, ParticleTypes.SOUL, SoundEvents.ARROW_SHOOT).dmg(1.2), Moves.bolts(100, 3, 26, 0.9, ParticleTypes.SOUL, SoundEvents.ARROW_SHOOT).dmg(0.8),
                        Moves.slash(60, 2, 80)).keep(6, 14))));
        add(new MobSpec("crypt_knight", EntityTypes.WITHER_SKELETON, "Knochenritter").hp(34).dmg(5).spd(0.27).size(1.0).arm(4).xp(16)
                .gear((m, r) -> { hand(m, Items.STONE_SWORD); m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE)); })
                .abilities(r -> list(Moves.fight(Moves.stab(34, 3.2).then(Moves.slash(0, 2.6, 120).wind(8), 0.5), Moves.dash(120, 1, 9)))));
        add(new MobSpec("grave_warden", EntityTypes.WITHER_SKELETON, "Grabwächter").hp(90).dmg(7).spd(0.26).size(1.6).arm(8).kb(0.6).xp(45).elite()
                .gear((m, r) -> { hand(m, Items.IRON_AXE); m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); })
                .abilities(r -> list(Moves.fight(Moves.slam(54, 2.6), Powers.sunder(100, 3.2), Powers.sigils(140, Elem.SOUL), Moves.quake(150, 8), Moves.slash(38, 3, 120)).gap(13, 22))));
        add(new MobSpec("igris", EntityTypes.WITHER_SKELETON, "Blutroter Ritter Igris").hp(300).dmg(10).spd(0.3).size(1.7).arm(12).xp(320)
                .boss("RED", 3)
                .gear((m, r) -> { armor(m, 0x9e1010); hand(m, Items.NETHERITE_SWORD); })
                .abilities(r -> list(Powers.unstuck(), Moves.fight(
                        Moves.slash(30, 3.4, 120).then(Moves.slash(0, 3.4, 160).wind(8).then(Moves.stab(0, 6).wind(8), 0.6), 0.6),
                        Moves.stab(50, 6),
                        Moves.dash(90, 2, 11).dmg(1.2),
                        Powers.blinkStrike(110, Elem.BLOOD, 3.4),
                        Powers.fissure(140, Elem.BLOOD, 4, 12),
                        Powers.summon(340, "crypt_knight", 2, 4),
                        Powers.soulChain(220, 0xC01020).phase(2),
                        Powers.reflect(220, 44).phase(2),
                        Powers.crossBeams(190, Elem.BLOOD, 3, 16).phase(3)
                ).gap(7, 13).rage(0.3).on(2, Powers.nova(Elem.BLOOD, 6)).on(3, Powers.doom(500, Elem.BLOOD, 0.08, 9)))));

        // ── Eispalast ──
        add(new MobSpec("ice_elf", EntityTypes.STRAY, "Eis-Elf").hp(24).dmg(3.5).spd(0.3).xp(14)
                .gear((m, r) -> { hand(m, Items.BOW); armor(m, 0xd8f3ff); })
                .abilities(r -> list(Moves.fight(Moves.bolts(44, 1, 0, 1.2, ParticleTypes.SNOWFLAKE, SoundEvents.ARROW_SHOOT).dmg(1.2), Moves.bolts(100, 4, 36, 0.8, ParticleTypes.SNOWFLAKE, SoundEvents.ARROW_SHOOT).dmg(0.7),
                        Powers.evade(80, Elem.FROST, 2)).keep(7, 15), Powers.touch(Elem.FROST))));
        add(new MobSpec("frost_beast", EntityTypes.POLAR_BEAR, "Frostbestie").hp(46).dmg(6).spd(0.3).size(1.3).kb(0.5).xp(20)
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.bite(34).range(0, 2.8), Powers.trample(140, 1, 12), Moves.slam(70, 2.4), Powers.cone(150, Elem.FROST, 5, 60)))));
        add(new MobSpec("ice_elf_mage", EntityTypes.STRAY, "Eis-Elf Magier").hp(60).dmg(5).spd(0.28).size(1.1).xp(40).elite()
                .gear((m, r) -> { hand(m, Items.BOW); armor(m, 0x6fb8ff); })
                .abilities(r -> list(Abilities.frostAura(5), Moves.fight(Powers.seekers(100, Elem.FROST, 2, Blocks.BLUE_ICE), Powers.barrage(150, Elem.FROST, 5, 2), Powers.ringShot(130, Elem.FROST, 10, 2),
                        Powers.blinkStrike(150, Elem.FROST, 2.6), Moves.bolts(56, 3, 26, 0.8, ParticleTypes.SNOWFLAKE, SoundEvents.PLAYER_HURT_FREEZE)).keep(6, 13).gap(12, 22))));
        add(new MobSpec("baruka", EntityTypes.STRAY, "Eis-Elf-Fürst Baruka").hp(320).dmg(9).spd(0.33).size(1.6).arm(8).xp(360)
                .boss("BLUE", 3)
                .gear((m, r) -> { hand(m, Items.DIAMOND_SWORD); armor(m, 0x2a7fd4); })
                .abilities(r -> list(Abilities.frostAura(6), Powers.unstuck(), Powers.touch(Elem.FROST), Moves.fight(
                        Moves.slash(30, 3.2, 120).then(Moves.stab(0, 5).wind(8), 0.6),
                        Moves.dash(90, 3, 10).dmg(1.1),
                        Powers.blinkStrike(100, Elem.FROST, 3.2),
                        Powers.cone(130, Elem.FROST, 9, 60),
                        Powers.barrage(160, Elem.FROST, 8, 2.2),
                        Powers.summon(300, "ice_elf", 3, 5),
                        Powers.wall(170, Elem.FROST, 14, 3, Blocks.PACKED_ICE).phase(2),
                        Powers.timeBubble(170, 3.4).phase(2),
                        Powers.crossBeams(180, Elem.FROST, 3, 16).phase(3)
                ).gap(7, 13).rage(0.3).on(2, Powers.nova(Elem.FROST, 6)).on(3, Powers.safeZones(400, Elem.FROST, 3, 13)))));

        // ── Ameisennest ──
        add(new MobSpec("ant_worker", EntityTypes.SILVERFISH, "Arbeiterameise").hp(16).dmg(3).spd(0.35).size(2.2).xp(10)
                .abilities(r -> list(Moves.fight(Moves.bite(30), Powers.burrow(160, Elem.SAND, 1.7), Moves.pounce(90, 1.2).dmg(0.8)))));
        add(new MobSpec("ant_soldier", EntityTypes.ZOMBIE, "Soldatenameise").hp(40).dmg(6).spd(0.32).size(1.2).arm(6).xp(20)
                .gear((m, r) -> armor(m, 0x2b1a0e))
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.stab(32, 3.2).then(Moves.slash(0, 2.6, 130).wind(8), 0.5), Moves.pounce(90, 1.8), Powers.grab(150, 20)))));
        add(new MobSpec("ant_general", EntityTypes.RAVAGER, "Ameisengeneral").hp(150).dmg(8).spd(0.3).size(1.0).kb(0.8).xp(60).elite()
                .abilities(r -> list(Abilities.aggro(28), Powers.rally(10), Moves.fight(Powers.trample(110, 2, 13), Moves.slam(60, 3), Moves.quake(140, 9), Powers.cone(130, Elem.ACID, 7, 60),
                        Powers.summon(260, "ant_worker", 3, 6)).gap(13, 22))));
        add(new MobSpec("beru", EntityTypes.ZOMBIE, "Ameisenkönig Beru").hp(420).dmg(12).spd(0.36).size(2.2).arm(14).xp(520)
                .boss("YELLOW", 3)
                .gear((m, r) -> { armor(m, 0x1a1208); hand(m, Items.NETHERITE_AXE); })
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 3600, 0, false, false)))
                .abilities(r -> list(Abilities.aggro(40), Powers.unstuck(), Powers.leech(0.006), Moves.fight(
                        Moves.slash(28, 3.4, 130).then(Moves.slash(0, 3.4, 160).wind(8), 0.7),
                        Moves.bite(40).range(0, 3).dmg(1.3),
                        Moves.pounce(70, 3).range(4, 14).dmg(1.3),
                        Moves.dash(100, 3, 11),
                        Powers.grab(140, 30),
                        Powers.sonic(130, 16),
                        Powers.summon(260, "ant_soldier", 3, 5),
                        Powers.devour(260, 0.06).phase(2),
                        Powers.barrage(170, Elem.ACID, 9, 2.2).phase(2),
                        Powers.blinkStrike(90, Elem.VOID, 3.4).phase(3)
                ).gap(6, 12).rage(0.35).on(2, Powers.nova(Elem.ACID, 7)).on(3, Powers.doom(500, Elem.ACID, 0.07, 8)))));

        // ── Daemonenschloss ──
        add(new MobSpec("demon_knight", EntityTypes.PIGLIN_BRUTE, "Dämonenritter").hp(50).dmg(7).spd(0.32).arm(6).xp(24)
                .gear((m, r) -> hand(m, Items.GOLDEN_SWORD))
                .after((m, r) -> { if (m instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute b) b.setImmuneToZombification(true); })
                .abilities(r -> list(Abilities.aggro(24), Moves.fight(Moves.slash(32, 2.8, 120).then(Moves.slam(0, 2.2).wind(9), 0.4), Powers.trample(150, 1, 12), Moves.stab(50, 3.6)))));
        add(new MobSpec("fire_demon", EntityTypes.BLAZE, "Feuerdämon").hp(36).dmg(5).spd(0.25).size(1.2).xp(22)
                .abilities(r -> list(Powers.touch(Elem.FIRE), Moves.fight(Moves.bolts(60, 3, 24, 0.8, ParticleTypes.FLAME, SoundEvents.BLAZE_SHOOT).dmg(0.8), Powers.lob(110, Elem.FIRE, 1, 2.2, Blocks.MAGMA_BLOCK),
                        Powers.cone(130, Elem.FIRE, 5, 50), Powers.pulse(120, Elem.FIRE, 3)).fly(6, 1.6, 0.22))));
        add(new MobSpec("demon_noble", EntityTypes.EVOKER, "Dämonenadeliger").hp(110).dmg(6).spd(0.3).size(1.3).xp(70).elite()
                .abilities(r -> list(Abilities.aggro(28), Moves.fight(Powers.fissure(110, Elem.FIRE, 5, 11), Powers.seekers(120, Elem.FIRE, 3, Blocks.MAGMA_BLOCK), Powers.blinkStrike(120, Elem.FIRE, 2.8), Powers.sigils(130, Elem.FIRE),
                        Powers.summon(340, "fire_demon", 2, 3)).keep(5, 12).gap(12, 20))));
        add(new MobSpec("baran", EntityTypes.WITHER_SKELETON, "Dämonenkönig Baran").hp(520).dmg(13).spd(0.32).size(2.4).arm(16).xp(700)
                .boss("RED", 4)
                .gear((m, r) -> { armor(m, 0x3a0000); head(m, Items.GOLDEN_HELMET); hand(m, Items.NETHERITE_SWORD); })
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 3600, 0, false, false)))
                .abilities(r -> list(Powers.unstuck(), Moves.fight(
                        Moves.slash(32, 3.8, 130).then(Moves.slam(0, 3.4).wind(10), 0.6),
                        Moves.slam(60, 3.6).dmg(1.3),
                        Powers.chain(100, Elem.SPARK, 4),
                        Powers.barrage(140, Elem.SPARK, 8, 2.2),
                        Powers.wall(160, Elem.FIRE, 16, 3.2, Blocks.MAGMA_BLOCK),
                        Powers.trample(150, 2, 15),
                        Powers.summon(340, "demon_knight", 2, 3),
                        Powers.cone(140, Elem.FIRE, 10, 70).phase(2),
                        Powers.crossBeams(180, Elem.SPARK, 3, 18).phase(2),
                        Powers.spiral(160, Elem.FIRE, 3, 70).phase(3),
                        Powers.safeZones(320, Elem.FIRE, 3, 14).phase(4)
                ).gap(7, 13).rage(0.25).on(2, Powers.nova(Elem.FIRE, 7)).on(3, Powers.doom(500, Elem.SPARK, 0.07, 9)).on(4, Powers.dome("demon_x_brazier", 4, 8, 0xFF6A1A)))));

        // ── Die Leere ──
        add(new MobSpec("void_walker", EntityTypes.ENDERMAN, "Leerenwandler").hp(60).dmg(8).spd(0.32).xp(30)
                .abilities(r -> list(Abilities.aggro(28), Moves.fight(Powers.blinkStrike(70, Elem.VOID, 2.8), Moves.slash(34, 2.8, 130), Powers.grab(140, 22), Powers.swap(200)))));
        add(new MobSpec("void_wraith", EntityTypes.VEX, "Leerengeist").hp(26).dmg(6).spd(0.3).size(1.4).xp(24)
                .abilities(r -> list(Abilities.aggro(28), Moves.fight(Moves.dash(64, 2, 8).dmg(0.9), Powers.seekers(130, Elem.VOID, 1, Blocks.AMETHYST_BLOCK),
                        Moves.bolts(80, 1, 0, 0.9, ParticleTypes.REVERSE_PORTAL, SoundEvents.VEX_CHARGE)).fly(4, 1.4, 0.28))));
        add(new MobSpec("void_titan", EntityTypes.WITHER_SKELETON, "Leerentitan").hp(200).dmg(11).spd(0.28).size(2.6).arm(12).kb(0.9).xp(120).elite()
                .gear((m, r) -> { armor(m, 0x2a0a4a); hand(m, Items.NETHERITE_AXE); })
                .abilities(r -> list(Abilities.aggro(28), Moves.fight(Moves.slam(56, 3.4), Powers.implode(170, Elem.VOID, 5), Powers.hook(110, 13), Moves.slash(40, 3.6, 140), Moves.quake(150, 10)).gap(12, 20))));
        add(new MobSpec("architect", EntityTypes.WITHER_SKELETON, "Der Architekt").hp(800).dmg(15).spd(0.33).size(3.0).arm(20).xp(1200)
                .boss("PURPLE", 5)
                .gear((m, r) -> { armor(m, 0x12002a); head(m, Items.NETHERITE_HELMET); hand(m, Items.NETHERITE_SWORD); })
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 3600, 0, false, false)))
                .abilities(r -> list(Powers.unstuck(), Moves.fight(
                        Moves.slash(32, 4.4, 130).then(Moves.stab(0, 7).wind(9), 0.6),
                        Powers.blinkStrike(90, Elem.VOID, 4.2),
                        Powers.seekers(120, Elem.VOID, 4, Blocks.AMETHYST_BLOCK),
                        Powers.barrage(140, Elem.VOID, 8, 2.4),
                        Powers.beam(190, Elem.VOID, 3, 18, 2.3, 100, true),
                        Powers.summon(300, "void_wraith", 3, 5),
                        Powers.implode(190, Elem.VOID, 7).phase(2),
                        Powers.polarity(280, 0x9B5CFF, 0x40FFE0, 12).phase(2),
                        Powers.crossBeams(170, Elem.VOID, 4, 18).phase(3),
                        Powers.swap(160).then(Powers.pulse(0, Elem.VOID, 5).wind(10), 0.9).phase(3),
                        Powers.spiral(150, Elem.VOID, 4, 80).phase(4),
                        Powers.gaze(170).phase(5)
                ).gap(6, 12).rage(0.2).range(48).on(2, Powers.nova(Elem.VOID, 8)).on(3, Powers.safeZones(400, Elem.VOID, 3, 15))
                        .on(4, Powers.dome("void_x_anchor", 5, 9, 0x9B5CFF)).on(5, Powers.doom(500, Elem.VOID, 0.06, 9)))));

        // ── Labyrinth ──
        add(new MobSpec("maze_hunter", EntityTypes.WITHER_SKELETON, "Der Namenlose").hp(220).dmg(7).spd(0.26).size(1.25).arm(10).xp(260)
                .boss("PURPLE", 3)
                .gear((m, r) -> { armor(m, 0x0a0a0a); head(m, Items.WITHER_SKELETON_SKULL); hand(m, Items.NETHERITE_HOE); })
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 3600, 0, false, false)))
                .abilities(r -> list(Abilities.aggro(60), Moves.fight(
                        Moves.slash(32, 3.2, 150).then(Moves.slash(0, 3.2, 150).wind(8), 0.5),
                        Powers.stalk(130),
                        Powers.boomerang(110, Items.NETHERITE_HOE, 2),
                        Moves.dash(110, 2, 10),
                        Powers.hook(120, 12),
                        Powers.gaze(170).phase(2),
                        Powers.sonic(140, 14).phase(2),
                        Powers.blinkStrike(100, Elem.SOUL, 3.2).phase(3)
                ).range(60).gap(8, 15).rage(0.35).on(2, Powers.nova(Elem.SOUL, 5)).on(3, Powers.soulChain(1, 0x40C0C0)))));

        // ── Strafzone / Dungeon Break (Hilfsgegner) ──
        add(new MobSpec("gate_guardian", EntityTypes.IRON_GOLEM, "Gate-Wächter").hp(120).dmg(9).spd(0.27).size(1.3).xp(80).elite()
                .abilities(r -> list(Abilities.aggro(32), Moves.fight(Moves.slam(54, 3), Moves.quake(130, 9), Powers.trample(150, 1, 12), Powers.sunder(110, 3.4)).gap(14, 24))));
    }
}
