package dev.awakened.server.system;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** EXP, Level, Wertpunkte und Hunter-Rang. */
public final class Leveling {
    private Leveling() {}

    /** Benoetigte EXP von Level L auf L+1. */
    public static long need(int level) {
        SystemConfig.Leveling c = SystemConfig.I.leveling;
        double v = c.base + c.linear * level + c.quad * level * (double) level;
        if (level > c.lateLevel) v *= 1 + c.lateFactor * (level - c.lateLevel);
        return Math.max(1, Math.round(v));
    }

    public static double progress(PlayerData d) {
        if (d.level >= SystemConfig.I.leveling.maxLevel) return 1;
        return Math.min(1, d.xp / (double) need(d.level));
    }

    /** EXP geben (alle Quellen laufen hier durch, auch Hooks.giveXp). */
    public static void give(ServerPlayer p, long amount, String why) {
        if (amount <= 0 || !Cfg.I.system.enabled) return;
        PlayerData d = Store.get(p);
        if (!d.awakened) return;
        double mult = Cfg.I.system.xpMultiplier * (1 + Titles.xpBonus(p)) * (1 + dev.awakened.server.core.Hooks.sum(dev.awakened.server.core.Hooks.XP_BONUS, p));
        long add = Math.max(1, Math.round(amount * mult));
        SysData s = SysData.get(p);
        s.lastXpAmount = (s.lastXpTick > dev.awakened.server.core.Tasks.tick - 40 ? s.lastXpAmount : 0) + add;
        s.lastXpTick = dev.awakened.server.core.Tasks.tick;
        int max = SystemConfig.I.leveling.maxLevel;
        if (d.level >= max) { d.xp = 0; return; }
        d.xp += add;
        int from = d.level;
        while (d.level < max && d.xp >= need(d.level)) {
            d.xp -= need(d.level);
            d.level++;
        }
        if (d.level >= max) d.xp = 0;
        if (d.level > from) levelUp(p, from, d.level);
    }

    private static void levelUp(ServerPlayer p, int from, int to) {
        PlayerData d = Store.get(p);
        int gained = (to - from) * SystemConfig.I.leveling.pointsPerLevel;
        d.points += gained;
        // Wie im Anime: ein Level-Up heilt vollstaendig.
        StatEffects.apply(p);
        p.setHealth(p.getMaxHealth());
        d.mana = d.maxMana();
        Msg.title(p, Msg.t("LEVEL UP!", ChatFormatting.GOLD, ChatFormatting.BOLD),
                Msg.t("Level " + from + " » " + to, ChatFormatting.YELLOW), 5, 40, 15);
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 1f, 1f);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f);
        ServerLevel l = p.level();
        Vec3 c = p.position();
        Effects.burst(l, c.add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 60, 0.6, 0.4);
        for (int i = 0; i < 3; i++) Effects.ring(l, c.add(0, i * 0.7, 0), 1.2, ParticleTypes.END_ROD, 24);
        Msg.sys(p, Component.empty()
                .append(Msg.t("Level gestiegen! ", ChatFormatting.GOLD))
                .append(Msg.t("+" + gained + " Wertpunkte", ChatFormatting.AQUA))
                .append(Msg.t(" (/status)", ChatFormatting.GRAY)));
        checkRank(p, true);
        Quests.checkJobUnlock(p);
        Titles.check(p);
    }

    /** Meldet einen neuen Hunter-Rang. */
    public static void checkRank(ServerPlayer p, boolean announce) {
        PlayerData d = Store.get(p);
        SysData s = SysData.get(p);
        Rank now = d.rank();
        Rank before = Rank.parse(s.lastRank, Rank.F);
        s.lastRank = now.name();
        if (!announce || now.ordinal() <= before.ordinal()) return;
        Msg.title(p, Component.empty().append(Msg.t("RANG ", ChatFormatting.WHITE, ChatFormatting.BOLD)).append(Msg.rank(now)),
                Msg.t("Deine Einstufung als Hunter wurde neu bewertet.", ChatFormatting.GRAY), 10, 60, 20);
        Msg.privateSound(p, SoundEvents.BEACON_POWER_SELECT, 1f, 0.8f);
        Msg.broadcast(p.level().getServer(), Msg.sys("").append(Msg.t(d.name, ChatFormatting.WHITE))
                .append(Msg.t(" ist jetzt ein Hunter von Rang ", ChatFormatting.GRAY)).append(Msg.rank(now)));
        Titles.check(p);
    }

    /** Admin: Level direkt setzen. */
    public static void setLevel(ServerPlayer p, int level) {
        PlayerData d = Store.get(p);
        int to = Math.max(1, Math.min(SystemConfig.I.leveling.maxLevel, level));
        int from = d.level;
        d.level = to;
        d.xp = 0;
        if (to > from) levelUp(p, from, to);
        else { checkRank(p, false); StatEffects.apply(p); }
    }

    // ---------------- Quellen ----------------

    public static void onKill(ServerPlayer p, LivingEntity v, DamageSource src) {
        if (v instanceof Player) return;
        PlayerData d = Store.get(p);
        d.kills++;
        SystemConfig.Leveling c = SystemConfig.I.leveling;
        String id = Mobs.tagValue(v, "fs_id:");
        MobSpec spec = id == null ? null : Mobs.SPECS.get(id);
        double xp;
        if (spec != null) {
            Rank r = Rank.parse(String.valueOf(Mobs.tagValue(v, "fs_rank:")), Rank.F);
            xp = spec.xp * Math.pow(r.power, c.rankExponent);
            // Bosse geben ihre grosse Belohnung ueber BOSS_KILL an alle Beteiligten.
            if (!spec.boss && spec.elite) xp *= c.eliteMultiplier;
            int diff = d.rank().ordinal() - r.ordinal();
            if (diff >= 3) xp *= Math.max(0.25, 1 - 0.2 * (diff - 2));
        } else if (v instanceof Enemy) {
            xp = 3 + v.getMaxHealth() / 5.0;
        } else if (v instanceof Animal) {
            xp = 1;
        } else {
            xp = 0;
        }
        if (xp > 0) give(p, Math.round(xp), "Kill");
    }

    public static void onBoss(ServerPlayer p, String specId, Rank r) {
        Store.get(p).bossKills++;
        give(p, Math.round(SystemConfig.I.leveling.bossXp * Math.pow(r.power, 1.4)), "Boss");
    }

    public static void onBlockBreak(ServerPlayer p, BlockState st) {
        if (p.isCreative()) return;
        SystemConfig.Leveling c = SystemConfig.I.leveling;
        int xp = 0;
        if (st.is(Blocks.DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_DIAMOND_ORE)) xp = c.xpDiamond;
        else if (st.is(Blocks.EMERALD_ORE) || st.is(Blocks.DEEPSLATE_EMERALD_ORE)) xp = c.xpEmerald;
        else if (st.is(Blocks.ANCIENT_DEBRIS)) xp = c.xpDebris;
        else if (st.is(BlockTags.GOLD_ORES)) xp = c.xpGold;
        else if (st.is(Blocks.LAPIS_ORE) || st.is(Blocks.DEEPSLATE_LAPIS_ORE)) xp = c.xpLapis;
        else if (st.is(Blocks.REDSTONE_ORE) || st.is(Blocks.DEEPSLATE_REDSTONE_ORE)) xp = c.xpRedstone;
        else if (st.is(BlockTags.IRON_ORES)) xp = c.xpIron;
        if (xp <= 0) return;
        // Mit Behutsamkeit abgebaute Erze lassen sich neu setzen: keine EXP.
        try {
            Holder<Enchantment> silk = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
            if (EnchantmentHelper.getItemEnchantmentLevel(silk, p.getMainHandItem()) > 0) return;
        } catch (Exception ignored) {}
        give(p, xp, "Erz");
    }

    public static boolean isOre(BlockState st) {
        return st.is(BlockTags.GOLD_ORES) || st.is(BlockTags.IRON_ORES) || st.is(BlockTags.COPPER_ORES)
                || st.is(Blocks.DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                || st.is(Blocks.EMERALD_ORE) || st.is(Blocks.DEEPSLATE_EMERALD_ORE)
                || st.is(Blocks.LAPIS_ORE) || st.is(Blocks.DEEPSLATE_LAPIS_ORE)
                || st.is(Blocks.REDSTONE_ORE) || st.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                || st.is(Blocks.COAL_ORE) || st.is(Blocks.NETHER_QUARTZ_ORE) || st.is(Blocks.ANCIENT_DEBRIS);
    }
}
