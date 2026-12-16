package dev.awakened.server.dungeon;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Kisten;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Stufen, Ruhm, Angebote, Menue, Rangliste und Befehle der Pruefungen.
 * Der Ablauf im Dungeon steht in {@link Pruefung}.
 */
public final class Pruefungen {
    private Pruefungen() {}

    static final String[] NAME = {"Anwärter", "Geselle", "Meister", "Gnadenlos", "Dämonisch", "Unmöglich"};
    static final String[] ID = {"anwaerter", "geselle", "meister", "gnadenlos", "daemonisch", "unmoeglich"};
    /** Ruhm, ab dem die Stufe offen ist. */
    static final int[] FAME = {0, 15, 45, 100, 175, 275};
    static final int[] ROOMS = {4, 5, 6, 7, 8, 10};
    static final Rank[] RANK = {Rank.C, Rank.B, Rank.A, Rank.S, Rank.SS, Rank.SSS};
    /** Erste Kiste der Leiter (Kisten.Tier-Index: 0 = F ... 8 = SSS). */
    static final int[] BASE = {0, 2, 3, 4, 5, 6};
    static final ChatFormatting[] COLOR = {ChatFormatting.GRAY, ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.GOLD, ChatFormatting.RED, ChatFormatting.DARK_PURPLE};
    static final Item[] ICON = {Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD, Items.MACE};

    /** Fuer Tests und Admin: feste Raumfolge fuer die naechste Pruefung. */
    static List<Pruefung.Art> FORCE;

    // ---------------------------------------------------------------- Werte

    public static boolean unlocked(ServerPlayer p, int tier) { return p.isCreative() || Store.get(p).trialFame >= FAME[tier]; }

    /** Staerke-Faktor ab Daemonisch. */
    static double power(Gate g) { return g.trial >= 5 ? 1.25 + 0.25 * (g.trial - 5) : 1.0; }

    static void fame(ServerPlayer q, int n) {
        PlayerData d = Store.get(q);
        int before = d.trialFame;
        d.trialFame += n;
        for (int i = 1; i < FAME.length; i++) if (before < FAME[i] && d.trialFame >= FAME[i])
            Msg.sys(q, Component.empty().append(Msg.t("Neue Prüfungsstufe offen: ", ChatFormatting.GOLD)).append(Msg.t(NAME[i], COLOR[i], ChatFormatting.BOLD)));
        topAt = -1;
    }

    /** Angebot nach k geschafften Raeumen; full = ganze Pruefung mit Siegerbonus. */
    static List<Kisten.Tier> offer(int tier, int k, boolean full) {
        List<Kisten.Tier> out = new ArrayList<>();
        if (k <= 0) return out;
        Kisten.Tier[] all = Kisten.Tier.values();
        int idx = Math.min(8, BASE[tier] + (k - 1) / 2);
        for (int i = 0; i <= (k - 1) % 2; i++) out.add(all[idx]);
        if (full) {
            out.add(all[Math.min(8, idx + 1)]);
            if (tier == 4) out.add(Kisten.Tier.MYTHOS);
            if (tier == 5) out.add(Kisten.Tier.GOETTER);
        }
        return out;
    }

    static String text(List<Kisten.Tier> l) {
        if (l.isEmpty()) return "nichts";
        Map<Kisten.Tier, Integer> n = new LinkedHashMap<>();
        for (Kisten.Tier t : l) n.merge(t, 1, Integer::sum);
        StringBuilder sb = new StringBuilder();
        for (var e : n.entrySet()) { if (!sb.isEmpty()) sb.append(" + "); sb.append(e.getValue()).append("× ").append(e.getKey().title); }
        return sb.toString();
    }

    // ---------------------------------------------------------------- Betreten

    public static void enter(ServerPlayer p, int tier, boolean admin) {
        if (tier < 0 || tier >= NAME.length) return;
        if (!admin && !unlocked(p, tier)) { Msg.sys(p, Msg.t(NAME[tier] + " öffnet sich ab " + FAME[tier] + " Ruhm (du hast " + Store.get(p).trialFame + ").", ChatFormatting.RED)); return; }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { Msg.sys(p, "Du bist schon in einem Gate."); return; }
        send(admin ? List.of(p) : dev.awakened.server.party.Party.online(p), p, tier, 0);
    }

    /** Diese Spieler gemeinsam in eine Pruefung schicken (rooms 0 = Standard). */
    static void send(List<ServerPlayer> group, ServerPlayer lead, int tier, int rooms) {
        Gate g = AdminGate.hidden(RANK[tier], Style.PRUEFUNG, null, Gate.Kind.NORMAL);
        g.trial = tier + 1;
        g.trialRooms = rooms;
        for (ServerPlayer q : group) {
            if (Dungeons.of(q) != null || Dungeons.gateOf(q) != null) continue;
            if (q != lead && !unlocked(q, tier)) { Msg.sys(q, Msg.t(NAME[tier] + " ist für dich noch zu (" + FAME[tier] + " Ruhm), du bleibst draußen.", ChatFormatting.RED)); continue; }
            Msg.title(q, Msg.t("PRÜFUNG", COLOR[tier], ChatFormatting.BOLD), Msg.t(NAME[tier], COLOR[tier]), 10, 50, 15);
            Dungeons.enter(q, g, true);
        }
    }

    // ---------------------------------------------------------------- Rangliste

    private static List<String> top = List.of();
    private static long topAt = -1;

    /** Top 10 nach Ruhm; aus den Spielerdateien, hoechstens einmal je Minute neu. */
    static List<String> top(MinecraftServer s) {
        if (topAt >= 0 && Tasks.tick - topAt < 1200) return top;
        topAt = Tasks.tick;
        List<Object[]> all = new ArrayList<>();
        for (UUID id : Store.savedIds()) {
            ServerPlayer on = s.getPlayerList().getPlayer(id);
            PlayerData d = on != null ? Store.get(on) : Store.peek(id);
            if (d == null || d.trialFame <= 0) continue;
            String name = on != null ? on.getGameProfile().name() : d.name != null ? d.name : id.toString().substring(0, 8);
            all.add(new Object[]{name, d.trialFame});
        }
        all.sort((a, b) -> Integer.compare((int) b[1], (int) a[1]));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(10, all.size()); i++) out.add((i + 1) + ". " + all.get(i)[0] + "  " + all.get(i)[1] + " Ruhm");
        top = out;
        return top;
    }

    // ---------------------------------------------------------------- Menue

    private static final int[] SLOTS = {10, 11, 12, 14, 15, 16};

    public static void menu(ServerPlayer p) {
        PlayerData d = Store.get(p);
        Gui g = new Gui(4, Msg.t("Prüfungen", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        for (int i = 0; i < NAME.length; i++) {
            boolean open = unlocked(p, i);
            ItemB b = ItemB.of(open ? ICON[i] : Items.BARRIER).name(NAME[i], open ? COLOR[i] : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                    .lore(ROOMS[i] + " Räume, Gate-Rang " + RANK[i].name() + (i >= 4 ? ", Gegner " + Math.round(power(fake(i)) * 100) + " %" : ""), ChatFormatting.GRAY)
                    .blank()
                    .lore("Nach Raum 1: " + text(offer(i, 1, false)), ChatFormatting.GOLD)
                    .lore("Ganz bestanden: " + text(offer(i, ROOMS[i], true)), ChatFormatting.GOLD);
            int best = d.trialBest.getOrDefault("pruefung:" + i, 0), wins = d.trialBest.getOrDefault("pruefung_sieg:" + i, 0);
            if (best > 0) b.lore("Bester Lauf: " + best + "/" + ROOMS[i] + " Räume" + (wins > 0 ? ", " + wins + "× bestanden" : ""), ChatFormatting.YELLOW);
            b.blank();
            if (!open) b.lore("Ab " + FAME[i] + " Ruhm (du hast " + d.trialFame + ")", ChatFormatting.RED);
            else b.lore("Klick: betreten (mit deiner Gruppe)", ChatFormatting.GREEN);
            int k = i;
            g.set(SLOTS[i], b.build(), c -> { if (!unlocked(c.player(), k)) return; c.player().closeContainer(); enter(c.player(), k, false); });
        }
        g.set(13, ItemB.of(Items.NETHER_STAR).name("Dein Ruhm: " + d.trialFame, ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Jeder geschaffte Raum bringt Ruhm (mehr auf höheren Stufen).", ChatFormatting.GRAY)
                .lore("Nach jedem Raum: Goldblock nehmen und gehen, Redstone weiter.", ChatFormatting.GRAY)
                .lore("Wer fällt, verliert das Ungenommene. Der Ruhm bleibt.", ChatFormatting.DARK_GRAY).build());
        ItemB t = ItemB.of(Items.WRITABLE_BOOK).name("Rangliste", ChatFormatting.GOLD, ChatFormatting.BOLD);
        List<String> lines = top(p.level().getServer());
        if (lines.isEmpty()) t.lore("Noch niemand. Sei der Erste.", ChatFormatting.GRAY);
        for (String s : lines) t.lore(s, ChatFormatting.YELLOW);
        g.set(31, t.build());
        g.fillDefault();
        g.open(p);
    }

    private static Gate fake(int tier) { Gate g = new Gate(); g.trial = tier + 1; return g; }

    // ---------------------------------------------------------------- Befehle

    static int byName(String s) {
        String x = s.toLowerCase();
        for (int i = 0; i < ID.length; i++) if (ID[i].equals(x) || NAME[i].equalsIgnoreCase(x) || String.valueOf(i + 1).equals(x)) return i;
        return -1;
    }

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("pruefung").executes(c -> { menu(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("top").executes(c -> {
                        List<String> l = top(c.getSource().getServer());
                        c.getSource().sendSuccess(() -> Msg.t("Prüfungen, Rangliste nach Ruhm", ChatFormatting.GOLD, ChatFormatting.BOLD), false);
                        if (l.isEmpty()) c.getSource().sendSuccess(() -> Msg.t("Noch niemand.", ChatFormatting.GRAY), false);
                        for (String s : l) c.getSource().sendSuccess(() -> Msg.t(s, ChatFormatting.YELLOW), false);
                        return 1;
                    }))
                    .then(Commands.argument("stufe", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(ID, b))
                            .executes(c -> { int t = byName(StringArgumentType.getString(c, "stufe")); if (t < 0) { c.getSource().sendFailure(Msg.t("Stufen: " + String.join(", ", ID), ChatFormatting.RED)); return 0; } enter(c.getSource().getPlayerOrException(), t, false); return 1; })));
            d.register(Commands.literal("fspruefung").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("ruhm").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("wert", IntegerArgumentType.integer(0, 100000))
                            .executes(c -> { ServerPlayer p = EntityArgument.getPlayer(c, "spieler"); Store.get(p).trialFame = IntegerArgumentType.getInteger(c, "wert"); topAt = -1;
                                c.getSource().sendSuccess(() -> Msg.t(p.getGameProfile().name() + ": " + Store.get(p).trialFame + " Ruhm", ChatFormatting.GREEN), true); return 1; }))))
                    .then(Commands.literal("schicken").then(Commands.argument("spieler", EntityArgument.players()).then(Commands.argument("stufe", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(ID, b))
                            .executes(c -> adminSend(c, 0))
                            .then(Commands.argument("raeume", IntegerArgumentType.integer(1, 20)).executes(c -> adminSend(c, IntegerArgumentType.getInteger(c, "raeume")))))))
                    .then(Commands.literal("folge").then(Commands.argument("raeume", StringArgumentType.greedyString())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Pruefung.Art.values()).map(a -> a.name().toLowerCase()).toList(), b))
                            .executes(c -> {
                                List<Pruefung.Art> l = new ArrayList<>();
                                for (String s : StringArgumentType.getString(c, "raeume").split("[ ,]+")) {
                                    try { l.add(Pruefung.Art.valueOf(s.toUpperCase())); } catch (IllegalArgumentException e) { c.getSource().sendFailure(Msg.t("Unbekannter Raum: " + s, ChatFormatting.RED)); return 0; }
                                }
                                FORCE = l;
                                c.getSource().sendSuccess(() -> Msg.t("Nächste Prüfung: " + l, ChatFormatting.GREEN), true);
                                return 1;
                            }))));
        });
    }

    private static int adminSend(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, int rooms) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        List<ServerPlayer> ps = new ArrayList<>(EntityArgument.getPlayers(c, "spieler"));
        int t = byName(StringArgumentType.getString(c, "stufe"));
        if (t < 0 || ps.isEmpty()) { c.getSource().sendFailure(Msg.t("Stufen: " + String.join(", ", ID), ChatFormatting.RED)); return 0; }
        send(ps, ps.get(0), t, rooms);
        return 1;
    }
}
