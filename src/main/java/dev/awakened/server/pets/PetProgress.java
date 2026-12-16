package dev.awakened.server.pets;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;

/** Erfahrung, Level, Entwicklung, Fuettern, Streicheln, Freilassen. */
final class PetProgress {
    private PetProgress() {}

    static final int STAGE2 = 20, STAGE3 = 45;

    /** EXP von diesem Level zum naechsten. */
    static long need(int level) { return Math.round(30 + 10.0 * level + 1.2 * Math.pow(level, 1.8)); }

    static int max() { return PetCfg.I.progress.maxLevel; }

    static void addXp(ServerPlayer o, PetData.Pet p, double xp) {
        if (p == null || xp <= 0) return;
        double f = PetCfg.I.progress.xpMultiplier * (1 + p.affection * 0.002);
        double v = xp * f;
        long whole = (long) v;
        if (o.getRandom().nextDouble() < v - whole) whole++;
        if (whole <= 0 || p.level >= max()) return;
        p.xp += whole;
        int ups = 0;
        while (p.level < max() && p.xp >= need(p.level)) {
            p.xp -= need(p.level);
            p.level++;
            p.points++;
            ups++;
        }
        if (p.level >= max()) p.xp = 0;
        if (ups > 0) levelUp(o, p, ups);
    }

    private static void levelUp(ServerPlayer o, PetData.Pet p, int ups) {
        Msg.sys(o, Msg.t(p.displayName(), p.sp().rarity.color).append(Msg.t(" ist jetzt Level " + p.level + ". (" + p.points + " freie Punkte)", ChatFormatting.GREEN)));
        PetActor a = PetModule.actor(o);
        if (a != null && a.pet == p && a.body != null) {
            Effects.burst(a.body.level, a.body.center(), ParticleTypes.HAPPY_VILLAGER, 14, 0.35, 0);
            Effects.burst(a.body.level, a.body.center(), ParticleTypes.END_ROD, 8, 0.2, 0.06);
            a.voice(0.5f);
        }
        Msg.privateSound(o, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.7f);
        if (evolveLevel(p) > 0 && p.level >= evolveLevel(p) && p.level - ups < evolveLevel(p)) {
            Msg.sys(o, Msg.t(p.displayName() + " kann sich entwickeln! (/pet)", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        }
    }

    // ---------------------------------------------------------------- Ereignisse

    static void onKill(ServerPlayer o, LivingEntity v, DamageSource src) {
        if (v instanceof Player || !(v instanceof Mob m) || m.entityTags().contains("fs_shadow") || Mobs.ownerTag(m) != null) return;
        boolean enemy = v instanceof Enemy;
        if (enemy) PetEggs.progress(o, PetCfg.I.hatching.perKill);
        PetActor a = PetModule.actor(o);
        if (a == null || a.body == null || v.level() != o.level()) return;
        double r = PetCfg.I.progress.killRadius;
        if (v.distanceToSqr(a.x, a.y, a.z) > r * r) return;
        a.pet.kills++;
        Tracked t = Mobs.get(m);
        boolean boss = t != null ? t.spec.boss : m.entityTags().contains("fs_boss");
        if (!boss) {
            double xp = PetCfg.I.progress.killBase * (0.6 + Math.min(8, v.getMaxHealth() / 18.0));
            if (!enemy) xp *= 0.25;
            if (t != null) xp *= 1 + t.rank.power * 0.25;
            addXp(o, a.pet, xp);
        }
        PetLoot.bonusLoot(o, a.pet, v, src);
    }

    static void onBoss(ServerPlayer o, Rank rank) {
        PetEggs.progress(o, PetCfg.I.hatching.perBoss);
        PetActor a = PetModule.actor(o);
        if (a != null) addXp(o, a.pet, PetCfg.I.progress.bossXp * Math.sqrt(rank.power));
    }

    static void onDungeon(ServerPlayer o, Rank rank) {
        PetData d = PetData.get(o);
        PetEggs.progress(o, PetCfg.I.hatching.perDungeon + PetCfg.I.hatching.perDungeonRank * rank.ordinal());
        if (d.pets.isEmpty()) return;
        int ess = PetCfg.I.progress.essencePerDungeon + PetCfg.I.progress.essencePerDungeonRank * rank.ordinal();
        d.essence += ess;
        Msg.sys(o, Msg.t("+" + ess + " Wesen-Essenz", ChatFormatting.LIGHT_PURPLE));
        PetData.Pet p = d.out ? d.activePet() : null;
        if (p != null) addXp(o, p, PetCfg.I.progress.dungeonXp * rank.power);
    }

    // ---------------------------------------------------------------- Entwicklung

    /** Level fuer die naechste Entwicklung oder 0. */
    static int evolveLevel(PetData.Pet p) { return p.stage == 1 ? STAGE2 : p.stage == 2 ? STAGE3 : 0; }

    static int evolveCost(PetData.Pet p) { return p.stage == 1 ? p.sp().rarity.evolve2 : p.stage == 2 ? p.sp().rarity.evolve3 : 0; }

    static String stageName(int stage) { return switch (stage) { case 1 -> "Jungtier"; case 2 -> "Gefährte"; default -> "Erwacht"; }; }

    /** null = ok, sonst Grund. */
    static String cannotEvolve(PetData d, PetData.Pet p) {
        if (p.stage >= 3) return "Höchste Stufe erreicht.";
        if (p.level < evolveLevel(p)) return "Ab Level " + evolveLevel(p) + ".";
        if (d.essence < evolveCost(p)) return "Es fehlt Wesen-Essenz (" + d.essence + "/" + evolveCost(p) + ").";
        return null;
    }

    static boolean evolve(ServerPlayer o, PetData.Pet p) {
        PetData d = PetData.get(o);
        if (d.pet(p.id) != p || cannotEvolve(d, p) != null) return false;
        d.essence -= evolveCost(p);
        p.stage++;
        Msg.title(o, Msg.t(p.displayName(), p.sp().rarity.color, ChatFormatting.BOLD), Msg.t("hat sich entwickelt: " + stageName(p.stage), ChatFormatting.LIGHT_PURPLE), 8, 60, 20);
        Msg.privateSound(o, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        PetActor a = PetModule.actor(o);
        if (a != null && a.pet == p && a.body != null) {
            ServerLevel l = a.body.level;
            Vec3 c = a.body.pos();
            int rgb = p.sp().element.rgb;
            int[] n = {0};
            Tasks.repeat(1, 2, s -> {
                n[0]++;
                Effects.ring(l, c.add(0, n[0] * 0.1 - 0.2, 0), 0.9, Effects.dust(rgb, 1.3f), 14);
                if (n[0] == 12) Effects.burst(l, c.add(0, 0.5, 0), ParticleTypes.TOTEM_OF_UNDYING, 30, 0.3, 0.3);
                return n[0] < 12;
            });
        }
        return true;
    }

    // ---------------------------------------------------------------- Fuettern und Streicheln

    private static final java.util.Set<net.minecraft.world.item.Item> PRECIOUS = java.util.Set.of(Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE,
            Items.GOLDEN_CARROT, Items.CHORUS_FRUIT, Items.SUSPICIOUS_STEW, Items.PUFFERFISH, Items.POISONOUS_POTATO, Items.SPIDER_EYE, Items.ROTTEN_FLESH);

    private static boolean plain(ItemStack s) {
        return !s.isEmpty() && !s.has(DataComponents.CUSTOM_DATA) && !s.has(DataComponents.CUSTOM_NAME) && !s.isEnchanted();
    }

    /** Platz im Inventar mit Lieblingsfutter, sonst mit einfachstem Futter, sonst -1. */
    static int foodSlot(ServerPlayer o, PetData.Pet p) {
        Inventory inv = o.getInventory();
        int best = -1, bestN = Integer.MAX_VALUE;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!plain(s)) continue;
            if (s.is(p.sp().foodItem())) return i;
            var food = s.get(DataComponents.FOOD);
            if (food == null || PRECIOUS.contains(s.getItem()) || s.getRarity() != Rarity.COMMON || s.has(DataComponents.USE_REMAINDER)) continue;
            if (food.nutrition() < bestN) { bestN = food.nutrition(); best = i; }
        }
        return best;
    }

    static long feedWait(PetData.Pet p) {
        return Math.max(0, p.fedAt + PetCfg.I.progress.feedCooldownSeconds * 1000L - System.currentTimeMillis());
    }

    static long petWait(PetData.Pet p) {
        return Math.max(0, p.pettedAt + PetCfg.I.progress.petCooldownSeconds * 1000L - System.currentTimeMillis());
    }

    static void feed(ServerPlayer o, PetData.Pet p) {
        if (feedWait(p) > 0) {
            Msg.sys(o, p.displayName() + " ist noch satt (" + (feedWait(p) + 999) / 1000 + " s).");
            return;
        }
        int slot = foodSlot(o, p);
        if (slot < 0) {
            Msg.sys(o, Msg.t("Du hast kein passendes Futter dabei. Lieblingsfutter: ", ChatFormatting.RED).append(new ItemStack(p.sp().foodItem()).getHoverName()));
            return;
        }
        ItemStack s = o.getInventory().getItem(slot);
        boolean fav = s.is(p.sp().foodItem());
        var name = s.getHoverName();
        ItemStack back = ItemStack.EMPTY;
        if (s.is(Items.HONEY_BOTTLE)) back = new ItemStack(Items.GLASS_BOTTLE);
        s.shrink(1);
        o.getInventory().setChanged();
        if (!back.isEmpty() && !o.getInventory().add(back)) o.drop(back, false, net.minecraft.util.Prediction.SERVER_ONLY);
        p.fedAt = System.currentTimeMillis();
        p.affection = Math.min(100, p.affection + (fav ? 4 : 1));
        Msg.sys(o, Msg.t(p.displayName(), p.sp().rarity.color).append(Msg.t(fav ? " liebt " : " frisst ", ChatFormatting.WHITE)).append(name)
                .append(Msg.t(fav ? "!" : ".", ChatFormatting.WHITE)));
        Msg.privateSound(o, SoundEvents.PLAYER_BURP, 0.4f, 1.8f);
        hearts(o, p, fav ? 8 : 3);
        addXp(o, p, fav ? PetCfg.I.progress.feedFavouriteXp : PetCfg.I.progress.feedXp);
    }

    static void pet(ServerPlayer o, PetData.Pet p) {
        if (petWait(p) > 0) {
            Msg.sys(o, p.displayName() + " schmiegt sich an dich. (Zuneigung wieder in " + (petWait(p) + 999) / 1000 + " s)");
        } else {
            p.pettedAt = System.currentTimeMillis();
            p.affection = Math.min(100, p.affection + 2);
            Msg.sys(o, Msg.t(p.displayName() + " freut sich. Zuneigung " + p.affection + "/100.", ChatFormatting.LIGHT_PURPLE));
        }
        hearts(o, p, 6);
    }

    private static void hearts(ServerPlayer o, PetData.Pet p, int n) {
        PetActor a = PetModule.actor(o);
        if (a != null && a.pet == p && a.body != null) {
            Effects.burst(a.body.level, a.body.center().add(0, 0.3, 0), ParticleTypes.HEART, n, 0.3, 0);
            a.voice(0.5f);
        } else Effects.burst(o.level(), o.position().add(0, 1.6, 0), ParticleTypes.HEART, n, 0.4, 0);
    }

    // ---------------------------------------------------------------- Freilassen

    static int releaseEssence(PetData.Pet p) {
        return p.sp().rarity.essence + p.level + (p.stage - 1) * 20 + (p.shiny ? p.sp().rarity.essence : 0);
    }

    static boolean release(ServerPlayer o, PetData.Pet p) {
        PetData d = PetData.get(o);
        if (d.pet(p.id) != p) return false;
        int ess = releaseEssence(p);
        d.pets.remove(p);
        if (p.id.equals(d.active)) d.active = "";
        d.essence += ess;
        Msg.sys(o, Msg.t(p.displayName() + " zieht frei davon und lässt dir " + ess + " Wesen-Essenz da.", ChatFormatting.LIGHT_PURPLE));
        Msg.privateSound(o, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.7f);
        return true;
    }
}
