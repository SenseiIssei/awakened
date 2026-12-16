package dev.awakened.server.dungeon;

import dev.awakened.server.core.Rank;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Dungeon-Themen: Bloecke, Gegner, Boss und die Raenge, in denen sie
 * vorkommen.
 */
public enum Theme {
    GOBLIN("Goblinhöhle", Rank.F, Rank.C,
            Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.LANTERN, Blocks.ROOTED_DIRT,
            List.of("goblin", "goblin_archer"), List.of("hobgoblin", "goblin_shaman"), "goblin_chief", 0x5dbb3b),
    SPIDER("Spinnenhöhle", Rank.F, Rank.B,
            Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.COBWEB, Blocks.SOUL_LANTERN, Blocks.SCULK,
            List.of("cave_crawler", "venom_spider"), List.of("broodmother"), "arachne", 0x7a2a8a),
    CRYPT("Vergessene Krypta", Rank.D, Rank.A,
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.BONE_BLOCK, Blocks.SOUL_LANTERN, Blocks.SOUL_SAND,
            List.of("crypt_skeleton", "crypt_knight"), List.of("grave_warden"), "igris", 0xc23030),
    ICE("Eispalast", Rank.C, Rank.S,
            Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.CALCITE, Blocks.SEA_LANTERN, Blocks.POLISHED_DEEPSLATE,
            List.of("ice_elf", "frost_beast"), List.of("ice_elf_mage"), "baruka", 0x8fd8ff),
    INSECT("Ameisennest", Rank.B, Rank.SSS,
            Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.TERRACOTTA, Blocks.ROOTED_DIRT, Blocks.OCHRE_FROGLIGHT, Blocks.SOUL_SOIL,
            List.of("ant_soldier", "ant_worker"), List.of("ant_general"), "beru", 0xb07a2a),
    INFERNO("Dämonenschloss", Rank.A, Rank.SSS,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.NETHER_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.SHROOMLIGHT, Blocks.CHISELED_POLISHED_BLACKSTONE,
            List.of("demon_knight", "fire_demon"), List.of("demon_noble"), "baran", 0xff5a1a),
    VOID("Die Leere", Rank.SS, Rank.SSS,
            Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.PEARLESCENT_FROGLIGHT, Blocks.AMETHYST_BLOCK,
            List.of("void_walker", "void_wraith"), List.of("void_titan"), "architect", 0x9b5cff),
    WRACK("Sternenwrack", Rank.C, Rank.SSS,
            Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.IRON_BLOCK, Blocks.CONCRETE.pick(DyeColor.YELLOW), Blocks.SEA_LANTERN, Blocks.POLISHED_ANDESITE,
            List.of("wrack_drone", "wrack_crew", "wrack_gunner", "wrack_crawler", "wrack_shocker", "wrack_mite"), List.of("wrack_warden", "wrack_brute", "wrack_medic"), "wrack_core", 0x52e0ff),
    TIDE("Ertrunkene Stadt", Rank.E, Rank.S,
            Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.SEA_LANTERN, Blocks.MOSSY_STONE_BRICKS,
            List.of("tide_drowned", "tide_spear", "tide_crab", "tide_siren", "tide_eel", "tide_acolyte"), List.of("tide_guardian", "tide_bloater", "tide_knight"), "tide_leviathan", 0x2fb5a0),
    COG("Uhrwerkfestung", Rank.D, Rank.SS,
            Blocks.BRICKS, Blocks.CUT_COPPER.waxed().unaffected(), Blocks.COPPER_BLOCK.waxed().exposed(), Blocks.COPPER_GRATE.waxed().weathered(), Blocks.OCHRE_FROGLIGHT, Blocks.POLISHED_BLACKSTONE,
            List.of("cog_soldier", "cog_spider", "cog_rifle", "cog_bomber", "cog_lancer", "cog_drone"), List.of("cog_titan", "cog_smith", "cog_judge"), "cog_regent", 0xe0913a),
    BLOOD("Blutkathedrale", Rank.B, Rank.SSS,
            Blocks.POLISHED_BLACKSTONE, Blocks.RED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS, Blocks.NETHER_WART_BLOCK, Blocks.SHROOMLIGHT, Blocks.NETHER_BRICKS,
            List.of("blood_acolyte", "blood_hound", "blood_bat", "blood_flagellant", "blood_thrall", "blood_archer"), List.of("blood_inquisitor", "blood_butcher", "blood_nun"), "blood_saint", 0xb3122a),
    TOMB("Titanengrab", Rank.F, Rank.A,
            Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.BONE_BLOCK, Blocks.SHROOMLIGHT, Blocks.SANDSTONE,
            List.of("tomb_raider", "tomb_scarab", "tomb_stalker", "tomb_mummy", "tomb_seer", "tomb_jackal"), List.of("tomb_colossus", "tomb_priest", "tomb_sandworm"), "tomb_heart", 0xe8c36a),
    WERFT("Himmelswerft", Rank.E, Rank.S,
            Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.CUT_COPPER.waxed().unaffected(), Blocks.IRON_BLOCK, Blocks.LANTERN, Blocks.STRIPPED_SPRUCE_LOG,
            List.of("werft_rigger", "werft_gunner", "werft_gull", "werft_deckhand", "werft_kite", "werft_cutter"), List.of("werft_bosun", "werft_anchor", "werft_stormcaller"), "werft_admiral", 0x8fb6d8),
    PILZ("Pilzgruft", Rank.F, Rank.B,
            Blocks.MYCELIUM, Blocks.MUSHROOM_STEM, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT, Blocks.PODZOL,
            List.of("pilz_sporeling", "pilz_puffer", "pilz_mycelist", "pilz_stalker", "pilz_caplet", "pilz_rootling"), List.of("pilz_brood", "pilz_gardener", "pilz_hulk"), "pilz_mutter", 0xc87a5a),
    DORN("Dornenglashaus", Rank.F, Rank.A,
            Blocks.MOSS_BLOCK, Blocks.MOSSY_STONE_BRICKS, Blocks.CUT_COPPER.waxed().oxidized(), Blocks.FLOWERING_AZALEA_LEAVES, Blocks.VERDANT_FROGLIGHT, Blocks.ROOTED_DIRT,
            List.of("dorn_vine", "dorn_bee", "dorn_pruner", "dorn_thornling", "dorn_moth", "dorn_topiary"), List.of("dorn_keeper", "dorn_flytrap", "dorn_stag"), "dorn_koenigin", 0x5fbf5f),
    KETTE("Kettengefängnis", Rank.D, Rank.SS,
            Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.CHISELED_DEEPSLATE, Blocks.SOUL_LANTERN, Blocks.DEEPSLATE_BRICKS,
            List.of("kette_inmate", "kette_warder", "kette_hound", "kette_chainer", "kette_rat", "kette_executioner"), List.of("kette_jailer", "kette_torturer", "kette_golem"), "kette_direktor", 0x8a8f9a),
    DUENE("Sturmkarawane", Rank.E, Rank.S,
            Blocks.SMOOTH_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.ACACIA_PLANKS, Blocks.OCHRE_FROGLIGHT, Blocks.RED_SANDSTONE,
            List.of("duene_nomad", "duene_scorpion", "duene_djinn", "duene_archer", "duene_vulture", "duene_sandling"), List.of("duene_beast", "duene_worm", "duene_emir"), "duene_kalif", 0xe8893c),
    SPIEGEL("Spiegelarchiv", Rank.C, Rank.SSS,
            Blocks.SMOOTH_QUARTZ, Blocks.BOOKSHELF, Blocks.QUARTZ_BRICKS, Blocks.AMETHYST_BLOCK, Blocks.PEARLESCENT_FROGLIGHT, Blocks.POLISHED_BLACKSTONE,
            List.of("spiegel_echo", "spiegel_scribe", "spiegel_shard", "spiegel_glassblade", "spiegel_pageling", "spiegel_twin"), List.of("spiegel_librarian", "spiegel_prism", "spiegel_doppel"), "spiegel_archivar", 0xc9d6ff),
    MASKE("Maskenzirkus", Rank.D, Rank.SS,
            Blocks.CONCRETE.pick(DyeColor.WHITE), Blocks.CONCRETE.pick(DyeColor.RED), Blocks.CONCRETE.pick(DyeColor.YELLOW), Blocks.CONCRETE.pick(DyeColor.PURPLE), Blocks.SHROOMLIGHT, Blocks.CONCRETE.pick(DyeColor.BLACK),
            List.of("maske_jester", "maske_acrobat", "maske_juggler", "maske_puppet", "maske_mime", "maske_balloon"), List.of("maske_ringmaster", "maske_strongman", "maske_lion"), "maske_regisseur", 0xff4f8b),
    WAL("Walkadaver", Rank.C, Rank.SSS,
            Blocks.NETHER_WART_BLOCK, Blocks.BONE_BLOCK, Blocks.CRIMSON_HYPHAE, Blocks.DEAD_BUBBLE_CORAL_BLOCK, Blocks.SEA_LANTERN, Blocks.CRIMSON_NYLIUM,
            List.of("wal_drifter", "wal_angler", "wal_lamprey", "wal_diver", "wal_polyp", "wal_mite"), List.of("wal_parasite", "wal_harpooner", "wal_bloom"), "wal_herz", 0xd85a7a);

    public final String title;
    public final Rank min, max;
    public final Block floor, wall, wallAlt, accent, light, floorAlt;
    public final List<String> mobs, elites;
    public final String boss;
    public final int color;

    Theme(String title, Rank min, Rank max, Block floor, Block wall, Block wallAlt, Block accent, Block light, Block floorAlt,
          List<String> mobs, List<String> elites, String boss, int color) {
        this.title = title;
        this.min = min;
        this.max = max;
        this.floor = floor;
        this.wall = wall;
        this.wallAlt = wallAlt;
        this.accent = accent;
        this.light = light;
        this.floorAlt = floorAlt;
        this.mobs = mobs;
        this.elites = elites;
        this.boss = boss;
        this.color = color;
    }

    /** Zwischenbosse dieses Reichs (die alten Reiche nehmen abgeschwaecht ihre Nachbarn). */
    public List<String> minis() {
        return switch (this) {
            case WRACK -> List.of("wrack_captain", "wrack_reactor");
            case TIDE -> List.of("tide_colossus", "tide_twins");
            case COG -> List.of("cog_marshal", "cog_bell");
            case BLOOD -> List.of("blood_choir", "blood_gargoyle");
            case TOMB -> List.of("tomb_vizier", "tomb_chariot");
            case WERFT -> List.of("werft_quartermaster", "werft_figurehead");
            case PILZ -> List.of("pilz_twins", "pilz_oracle");
            case DORN -> List.of("dorn_rosary", "dorn_hedge");
            case KETTE -> List.of("kette_shackled", "kette_judge");
            case DUENE -> List.of("duene_mirage", "duene_beetle");
            case SPIEGEL -> List.of("spiegel_censor", "spiegel_lens");
            case MASKE -> List.of("maske_lovers", "maske_organ");
            case WAL -> List.of("wal_eye", "wal_maw");
            default -> List.of(boss);
        };
    }

    /** Passt der Rang, und sind die Gegner dieses Reichs schon da? */
    public boolean fits(Rank r) { return r.ordinal() >= min.ordinal() && r.ordinal() <= max.ordinal() && dev.awakened.server.mobs.Mobs.SPECS.containsKey(boss); }

    public static Theme parse(String s) {
        for (Theme t : values()) if (t.name().equalsIgnoreCase(s)) return t;
        return null;
    }
}
