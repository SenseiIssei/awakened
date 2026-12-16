package dev.awakened.server.system;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.HunterRank;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearScore;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** Ranglisten (/rangliste): auch wer offline ist, steht mit seinem letzten Stand darin. */
public final class RankList {
    private RankList() {}

    public static final class Entry {
        public String name = "", week = "";
        public int fame, score, gates, weekGates, endless, level;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Map<String, Entry> all = new HashMap<>();

    private static Path file() { return Store.dir().resolve("rangliste.json"); }

    static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            try {
                if (Files.exists(file())) all = GSON.fromJson(Files.readString(file()), new TypeToken<Map<String, Entry>>() {}.getType());
            } catch (Exception e) { Awakened.LOG.error("rangliste.json", e); }
            if (all == null) all = new HashMap<>();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) update(p); save(); });
        Tasks.repeat(20 * 60, 20 * 60, s -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) update(p); return true; });
        Tasks.repeat(20 * 300, 20 * 300, s -> { save(); return true; });
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> { if (Store.get(p).hiddenRank) return; Entry e = get(p); e.weekGates++; update(p); });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("rangliste").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; })));
    }

    private static Entry get(ServerPlayer p) {
        Entry e = all.computeIfAbsent(p.getUUID().toString(), k -> new Entry());
        if (!e.week.equals(Weekly.week())) { e.week = Weekly.week(); e.weekGates = 0; }
        return e;
    }

    public static void update(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (d.hiddenRank) { all.remove(p.getUUID().toString()); return; }
        if (!d.awakened) return;
        Entry e = get(p);
        e.name = d.name;
        e.fame = HunterRank.score(d);
        e.score = Math.max(e.score, GearScore.of(p));
        e.gates = (int) d.dungeons;
        e.level = d.level;
        e.endless = Math.max(e.endless, d.bestTimes.getOrDefault("ENDLOS:EBENE", 0));
    }

    private static void save() {
        try {
            Files.createDirectories(Store.dir());
            Files.writeString(file(), GSON.toJson(all));
        } catch (Exception e) { Awakened.LOG.error("rangliste.json", e); }
    }

    private static void board(Gui g, int slot, Item icon, String title, ServerPlayer p, ToIntFunction<Entry> v) {
        List<Entry> l = new ArrayList<>(all.values());
        l.removeIf(e -> v.applyAsInt(e) <= 0);
        l.sort((a, b) -> v.applyAsInt(b) - v.applyAsInt(a));
        ItemB b = ItemB.of(icon).name(title, ChatFormatting.GOLD, ChatFormatting.BOLD);
        String me = p.getGameProfile().name();
        int own = -1;
        for (int i = 0; i < l.size(); i++) {
            Entry e = l.get(i);
            if (e.name.equals(me)) own = i;
            if (i >= 10) continue;
            ChatFormatting c = i == 0 ? ChatFormatting.GOLD : i == 1 ? ChatFormatting.WHITE : i == 2 ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
            b.lore(Component.empty().append(Msg.t((i + 1) + ". ", c)).append(Msg.t(e.name, e.name.equals(me) ? ChatFormatting.AQUA : c)).append(Msg.t("  " + v.applyAsInt(e), ChatFormatting.WHITE)));
        }
        if (l.isEmpty()) b.lore("Noch leer.");
        if (own >= 10) b.blank().lore("Dein Platz: " + (own + 1), ChatFormatting.AQUA);
        g.set(slot, b.build());
    }

    public static void open(ServerPlayer p) {
        update(p);
        Gui g = new Gui(4, Msg.t("Ranglisten", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        board(g, 10, Items.BEACON, "Ruhm", p, e -> e.fame);
        board(g, 11, Items.NETHERITE_CHESTPLATE, "Gear Score", p, e -> e.score);
        board(g, 12, Items.FILLED_MAP, "Bezwungene Gates", p, e -> e.gates);
        board(g, 14, Items.CLOCK, "Gates diese Woche", p, e -> e.week.equals(Weekly.week()) ? e.weekGates : 0);
        board(g, 15, Items.LADDER, "Endloser Turm", p, e -> e.endless);
        board(g, 16, Items.EXPERIENCE_BOTTLE, "Level", p, e -> e.level);
        g.set(31, ItemB.of(Items.ARROW).name("Hauptmenü", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> HubMenu.open(c.player())));
        g.fillDefault();
        g.open(p);
    }
}
