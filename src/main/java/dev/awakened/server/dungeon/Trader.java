package dev.awakened.server.dungeon;

import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.gear.GearData;
import dev.awakened.server.gear.GearItem;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.gear.Mat;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Function;

/** Schaedelhaendler (/haendler): tauscht Schaedel gegen Material, Schluessel, Buecher und Ausruestung. */
public final class Trader {
    private Trader() {}

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) ->
                d.register(Commands.literal("haendler").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; })));
    }

    /** Preis eines Gate-Schluessels. */
    static int keyPrice(Rank r) { return 10 + 8 * r.ordinal() + 2 * r.ordinal() * r.ordinal(); }

    static int gearPrice(int score) { return 14 + score / 12; }

    /** Hoechster Rang, dessen Ausruestung noch unter den eigenen Gear Score passt. */
    static Rank rankFor(int score) {
        Rank best = Rank.F;
        for (Rank r : Rank.values()) if (GearScore.min(r) <= score) best = r;
        return best;
    }

    /** Hoechster Rang, dessen Gates der Spieler schon betreten darf. */
    static Rank gateFor(int score) {
        Rank best = Rank.F;
        for (Rank r : Rank.values()) if (GearScore.need(r) <= score) best = r;
        return best;
    }

    /** Zufaelliges Teil, das den eigenen Gear Score nicht uebersteigt (mindestens aber ein einfaches F-Teil). */
    static ItemStack gear(ServerPlayer p) {
        int score = GearScore.of(p), limit = Math.max(score, GearScore.min(Rank.F) + 30);
        RandomSource r = p.getRandom();
        for (Rank k = rankFor(score); ; k = Rank.values()[k.ordinal() - 1]) {
            ItemStack best = ItemStack.EMPTY;
            int high = -1;
            for (int i = 0; i < 40; i++) {
                ItemStack s = Hooks.sureGear.roll(p, k, null, r);
                GearItem g = GearData.read(s);
                if (g == null) continue;
                int v = GearScore.of(g);
                if (v > limit) continue;
                // Nicht immer das Beste: der erste passende Wurf gilt meist.
                if (v > high) { best = s; high = v; }
                if (i > 4 && high > 0) break;
            }
            if (high > 0) return best;
            if (k == Rank.F) return ItemStack.EMPTY;
        }
    }

    public static void open(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened) { Msg.sys(p, "Der Händler spricht nur mit Erwachten."); return; }
        int score = GearScore.of(p), o = rankFor(score).ordinal();
        Gui g = new Gui(6, Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_GRAY)).append(Msg.t("SCHÄDELHÄNDLER", ChatFormatting.DARK_RED, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_GRAY)));
        g.set(4, ItemB.of(Items.WITHER_SKELETON_SKULL).name(Msg.t(d.skulls + " Schädel", ChatFormatting.WHITE, ChatFormatting.BOLD))
                .lore("Elite, Captains und Bosse lassen sie fallen.").build());
        // Material
        mat(g, 10, Mat.SCHMIEDESTAUB, 8, 6);
        mat(g, 11, Mat.WANDELSTEIN, 1, 24);
        mat(g, 12, Mat.TITANENSTAHL, 1, 20);
        mat(g, 13, Mat.GLUTSIEGEL, 1, 40);
        mat(g, 14, Mat.SEELENKERN, 1, 60);
        if (o >= Rank.A.ordinal()) mat(g, 15, Mat.MYTHISCHE_ESSENZ, 1, 190);
        if (o >= Rank.S.ordinal()) mat(g, 16, Mat.GOETTERFUNKE, 1, 480);
        offer(g, 19, ItemB.of(Items.AMETHYST_SHARD, 4).name("Reichs-Splitter", ChatFormatting.AQUA).build(), 12, q -> {
            Mat[] all = java.util.Arrays.stream(Mat.values()).filter(Mat::shard).toArray(Mat[]::new);
            return all[q.getRandom().nextInt(all.length)].stack(4);
        });
        // Schluessel bis zum hoechsten erlaubten Gate
        Rank top = gateFor(score);
        int slot = 28;
        for (Rank r : Rank.values()) {
            if (r.ordinal() > top.ordinal() || r.ordinal() < top.ordinal() - 6) continue;
            offer(g, slot++, Hooks.gateKey.apply(r), keyPrice(r), q -> Hooks.gateKey.apply(r));
        }
        // Buecher
        int[] price = {8, 14, 24, 38, 56, 90};
        int tiers = Math.min(5, 1 + o / 2);
        for (int t = 0; t <= tiers; t++) {
            int k = t;
            offer(g, 37 + t, ItemB.of(Items.ENCHANTED_BOOK).name("Zufälliges Buch", ChatFormatting.LIGHT_PURPLE).lore("Stufe " + (t + 1)).build(), price[t], q -> Hooks.randomBook.apply(k, q.getRandom()));
        }
        // Ausruestung
        offer(g, 25, ItemB.of(Items.NETHERITE_CHESTPLATE).name("Zufällige Ausrüstung", ChatFormatting.GOLD).lore("Höchstens dein Gear Score: " + score).build(), gearPrice(score), Trader::gear);
        g.fillDefault();
        g.open(p);
    }

    private static void mat(Gui g, int slot, Mat m, int n, int price) { offer(g, slot, m.stack(n), price, p -> m.stack(n)); }

    private static void offer(Gui g, int slot, ItemStack show, int price, Function<ServerPlayer, ItemStack> make) {
        if (show == null || show.isEmpty()) return;
        ItemB b = ItemB.of(show);
        var lore = show.get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) b.lore(List.copyOf(lore.lines()));
        b.lore(Component.empty()).lore(Msg.t("☠ " + price + " Schädel", ChatFormatting.WHITE));
        g.set(slot, b.build(), k -> buy(k.player(), price, make));
    }

    static boolean buy(ServerPlayer p, int price, Function<ServerPlayer, ItemStack> make) {
        PlayerData d = Store.get(p);
        if (d.skulls < price) {
            Msg.actionbar(p, Msg.t("Dir fehlen " + (price - d.skulls) + " Schädel.", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.7f, 0.8f);
            return false;
        }
        ItemStack s = make.apply(p);
        if (s == null || s.isEmpty()) return false;
        d.skulls -= price;
        Component name = s.getHoverName();
        int n = s.getCount();
        if (p.getInventory().getFreeSlot() >= 0) Mat.give(p, s);
        else Collect.add(p.getUUID(), List.of(s));
        Msg.actionbar(p, Msg.t(n + "x ", ChatFormatting.WHITE).append(name));
        Msg.privateSound(p, SoundEvents.VILLAGER_YES, 0.7f, 0.9f);
        open(p);
        return true;
    }
}
