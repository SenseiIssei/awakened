package dev.awakened.server.system;

import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearScore;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Saisonziele (/saison): wechseln von selbst mit jedem Vierteljahr, jede Belohnung einmal. */
public final class Season {
    private Season() {}

    private record Goal(String id, String text, Item icon, int need, int gift) {}

    private static final Goal[] GOALS = {
            new Goal("gates", "Bezwinge 20 Gates", Items.IRON_SWORD, 20, 1),
            new Goal("gates2", "Bezwinge 60 Gates", Items.DIAMOND_SWORD, 60, 3),
            new Goal("rankC", "Bezwinge 8 Gates ab Stufe C", Items.GOLDEN_HELMET, 8, 2),
            new Goal("rankA", "Bezwinge 8 Gates ab Stufe A", Items.DIAMOND_HELMET, 8, 3),
            new Goal("rankSS", "Bezwinge 3 Gates ab Stufe SS", Items.NETHERITE_HELMET, 3, 4),
            new Goal("bosse", "Besiege 12 verschiedene Bosse", Items.DRAGON_HEAD, 12, 2),
            new Goal("bauart", "Bezwinge 8 verschiedene Dungeon-Arten", Items.FILLED_MAP, 8, 2),
            new Goal("sauber", "Bezwinge 5 Gates in Folge ohne zu fallen", Items.TOTEM_OF_UNDYING, 5, 2),
            new Goal("rot", "Bezwinge 4 rote Gates", Items.REDSTONE_BLOCK, 4, 2),
            new Goal("sprung", "Bezwinge 6 Prüfungs-Gates", Items.LADDER, 6, 2),
            new Goal("gs400", "Erreiche Gear Score 400", Items.IRON_CHESTPLATE, 400, 2),
            new Goal("gs700", "Erreiche Gear Score 700", Items.NETHERITE_CHESTPLATE, 700, 4),
            new Goal("turm", "Erreiche Ebene 15 im Endlosen Turm", Items.SCAFFOLDING, 15, 2),
            new Goal("turm2", "Erreiche Ebene 30 im Endlosen Turm", Items.END_ROD, 30, 4),
    };

    public static String id() {
        LocalDate d = LocalDate.now();
        return d.getYear() + "-" + ((d.getMonthValue() - 1) / 3 + 1);
    }

    private static PlayerData data(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!id().equals(d.season)) {
            d.season = id();
            d.seasonCount.clear();
            d.seasonDone.clear();
        }
        return d;
    }

    private static void add(ServerPlayer p, String k, int n) { data(p).seasonCount.merge(k, n, Integer::sum); check(p); }
    private static void max(ServerPlayer p, String k, int v) { data(p).seasonCount.merge(k, v, Math::max); }

    private static int have(PlayerData d, Goal g) {
        return switch (g.id) {
            case "gates2" -> d.seasonCount.getOrDefault("gates", 0);
            case "gs400", "gs700" -> d.seasonCount.getOrDefault("gs", 0);
            case "turm", "turm2" -> d.seasonCount.getOrDefault("turm", 0);
            case "bosse" -> (int) d.seasonCount.keySet().stream().filter(k -> k.startsWith("boss:")).count();
            case "bauart" -> (int) d.seasonCount.keySet().stream().filter(k -> k.startsWith("art:")).count();
            default -> d.seasonCount.getOrDefault(g.id, 0);
        };
    }

    private static void check(ServerPlayer p) {
        PlayerData d = data(p);
        for (Goal g : GOALS) {
            if (have(d, g) < g.need || d.seasonDone.contains(g.id)) continue;
            if (d.seasonDone.contains("ok:" + g.id)) continue;
            d.seasonDone.add("ok:" + g.id);
            Msg.sys(p, Msg.t("Saisonziel erreicht: ", ChatFormatting.GOLD).append(Msg.t(g.text, ChatFormatting.WHITE)).append(Msg.t(" (/saison)", ChatFormatting.DARK_GRAY)));
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        }
    }

    static void init() {
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> {
            PlayerData d = data(p);
            if (!d.awakened) return;
            add(p, "gates", 1);
            if (r.ordinal() >= Rank.C.ordinal()) add(p, "rankC", 1);
            if (r.ordinal() >= Rank.A.ordinal()) add(p, "rankA", 1);
            if (r.ordinal() >= Rank.SS.ordinal()) add(p, "rankSS", 1);
            if (kind.equals("red")) add(p, "rot", 1);
            if (kind.equals("parkour")) add(p, "sprung", 1);
            add(p, "lauf", 1);
            max(p, "sauber", d.seasonCount.getOrDefault("lauf", 0));
            for (String s : d.styleClears.keySet()) {
                int was = d.seasonCount.getOrDefault("stand:" + s, -1), now = d.styleClears.get(s);
                if (was >= 0 && now > was) d.seasonCount.put("art:" + s, 1);
                d.seasonCount.put("stand:" + s, now);
                if (was < 0 && now == 1) d.seasonCount.put("art:" + s, 1);
            }
            check(p);
        });
        Hooks.INSTANCE_FALL.add(p -> data(p).seasonCount.put("lauf", 0));
        Hooks.BOSS_KILL.add((p, id, r) -> { if (id != null && Store.get(p).awakened) { data(p).seasonCount.put("boss:" + id, 1); check(p); } });
        Tasks.repeat(20 * 30, 20 * 30, s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                PlayerData d = data(p);
                if (!d.awakened) continue;
                max(p, "gs", GearScore.of(p));
                max(p, "turm", d.bestTimes.getOrDefault("ENDLOS:EBENE:" + Weekly.week(), 0));
                check(p);
            }
            return true;
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("saison").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; })));
    }

    /** Belohnung: Teile nach dem eigenen Koennen, ein Schluessel und Buecher. */
    private static void claim(ServerPlayer p, Goal g) {
        PlayerData d = data(p);
        if (have(d, g) < g.need || !d.seasonDone.add(g.id)) return;
        Rank r = Rank.F;
        int gs = GearScore.of(p);
        for (Rank k : Rank.values()) if (gs >= GearScore.need(k)) r = k;
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < g.gift; i++) {
            ItemStack s = Hooks.sureGear.roll(p, r, null, p.getRandom());
            if (!s.isEmpty()) l.add(s);
        }
        ItemStack key = Hooks.gateKey.apply(r);
        if (key != null && !key.isEmpty()) l.add(key);
        for (int i = 0; i < g.gift; i++) {
            ItemStack b = Hooks.randomBook.apply(Math.min(5, r.ordinal() / 2 + 1), p.getRandom());
            if (b != null && !b.isEmpty()) l.add(b);
        }
        Collect.add(p.getUUID(), l);
        d.points += g.gift * 2;
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 1f, 1.1f);
        Store.save(p.getUUID());
    }

    public static void open(ServerPlayer p) {
        PlayerData d = data(p);
        Gui g = new Gui(5, Msg.t("Saison " + id(), ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        for (int i = 0; i < GOALS.length; i++) {
            Goal x = GOALS[i];
            int h = Math.min(x.need, have(d, x));
            boolean done = h >= x.need, got = d.seasonDone.contains(x.id);
            ItemB b = ItemB.of(x.icon).name(x.text, got ? ChatFormatting.DARK_GRAY : done ? ChatFormatting.GREEN : ChatFormatting.WHITE)
                    .lore(Component.empty().append(StatusMenu.bar(h / (double) x.need, 20, ChatFormatting.GREEN)).append(Msg.t(" " + h + " / " + x.need, ChatFormatting.GRAY)))
                    .lore("Belohnung: " + x.gift + "x Ausrüstung, " + x.gift + "x Buch, Schlüssel, " + x.gift * 2 + " Wertpunkte", ChatFormatting.GOLD)
                    .lore(got ? "Abgeholt" : done ? "Klick: abholen" : "Noch offen", got ? ChatFormatting.DARK_GRAY : done ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
            if (done && !got) b.glow();
            g.set(slots[i], b.build(), c -> { claim(c.player(), x); Tasks.later(1, () -> { if (!c.player().hasDisconnected()) open(c.player()); }); });
        }
        g.set(40, ItemB.of(Items.ARROW).name("Hauptmenü", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> HubMenu.open(c.player())));
        g.fillDefault();
        g.open(p);
    }
}
