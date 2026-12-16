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
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Der Sternenpfad: vier God-Nebendungeons in fester Reihenfolge (Arche,
 * Aussenposten, Nullmond, Zeitbruch). Jedes oeffnet das naechste. Im
 * Heldenmodus liegen drei zufaellige Fluche auf dem Lauf, dafuer gibt es
 * doppelte God-Punkte und eine Serie, die jeden weiteren Heldensieg staerker
 * belohnt. Ein gescheiterter Heldenlauf setzt die Serie zurueck.
 */
public final class Pfad {
    private Pfad() {}

    public record Stop(Style style, Theme theme, String name, String text, Item icon, int first, int again, ChatFormatting color) {}

    static final List<Stop> STOPS = List.of(
            new Stop(Style.ARCHE, Theme.WRACK, "Die verlassene Arche", "Ein totes Sternenschiff und sein Wächter.", Items.WITHER_SKELETON_SKULL, 360, 120, ChatFormatting.DARK_AQUA),
            new Stop(Style.AUSSENPOSTEN, Theme.WRACK, "Der zerstörte Außenposten", "Eine Schürfstation, durch die ein Riss ging.", Items.AMETHYST_CLUSTER, 480, 160, ChatFormatting.LIGHT_PURPLE),
            new Stop(Style.NULLMOND, Theme.VOID, "Der Nullmond", "Schwebende Inseln ohne Schwerkraft.", Items.END_STONE, 600, 200, ChatFormatting.WHITE),
            new Stop(Style.ZEITBRUCH, Theme.COG, "Der Zeitbruch", "Eine Uhrwerkfestung, in der die Zeit zerbrach.", Items.CLOCK, 800, 260, ChatFormatting.GOLD));

    /** Fluche im Heldenmodus (Bit = ordinal). */
    public enum Curse {
        ZAEH("Zähe Feinde", "Gegner haben 50 % mehr Leben und Schaden"),
        BLEI("Bleierne Glieder", "Du bist dauerhaft langsamer"),
        HUNGER("Ewiger Hunger", "Der Hunger frisst an dir"),
        FINSTER("Finsternis", "Das Licht erlischt in Wellen"),
        GLUT("Glutboden", "Immer wieder fängst du Feuer"),
        SCHWACH("Schwache Arme", "Deine Schläge sind schwächer"),
        FAEULE("Fäulnis", "Verdorrung in Schüben");

        public final String title, text;
        Curse(String t, String x) { title = t; text = x; }
    }

    static int index(Style s) { for (int i = 0; i < STOPS.size(); i++) if (STOPS.get(i).style() == s) return i; return -1; }
    public static boolean is(Style s) { return index(s) >= 0; }

    /** Wie weit ist der Spieler auf dem Pfad (Zahl der geschafften Stationen in Reihenfolge)? Alte Arche-Siege zaehlen mit. */
    static int progress(PlayerData d) {
        int n = d.questLine;
        if (n == 0 && d.styleClears.getOrDefault(Style.ARCHE.name(), 0) > 0) n = 1;
        return Math.min(STOPS.size(), n);
    }

    static boolean unlocked(ServerPlayer p, int i) { return p.isCreative() || Store.get(p).god >= 1 && progress(Store.get(p)) >= i; }

    static int roll(RandomSource r) {
        List<Curse> all = new ArrayList<>(List.of(Curse.values()));
        int mask = 0;
        for (int k = 0; k < 3; k++) mask |= 1 << all.remove(r.nextInt(all.size())).ordinal();
        return mask;
    }

    static boolean has(int mask, Curse c) { return (mask & (1 << c.ordinal())) != 0; }

    static List<Curse> curses(int mask) {
        List<Curse> l = new ArrayList<>();
        for (Curse c : Curse.values()) if (has(mask, c)) l.add(c);
        return l;
    }

    /** Faktor auf die Gegnerstaerke. */
    static double power(Gate g) { return g.heroic != 0 && has(g.heroic, Curse.ZAEH) ? 1.5 : 1.0; }

    // ---------------------------------------------------------------- Laufen

    /** Fluche des Heldenmodus, jeden Takt waehrend des Laufs. */
    static void tick(Instance in, List<ServerPlayer> inside, long t) {
        int m = in.gate.heroic;
        if (m == 0 || t <= 0 || t % 20 != 0) return;
        for (ServerPlayer q : inside) {
            if (q.isCreative() || q.isSpectator()) continue;
            if (has(m, Curse.BLEI)) q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, false, false));
            if (has(m, Curse.SCHWACH)) q.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0, false, false));
            if (has(m, Curse.HUNGER)) q.addEffect(new MobEffectInstance(MobEffects.HUNGER, 50, 1, false, false));
            if (has(m, Curse.FINSTER) && t % 240 == 0) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
            if (has(m, Curse.GLUT) && t % 200 == 0) q.igniteForSeconds(2);
            if (has(m, Curse.FAEULE) && t % 220 == 0) q.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0, false, true));
        }
    }

    /** Sieg auf einer Station. */
    static void credit(ServerPlayer p, Style s, Gate g) {
        int i = index(s);
        if (i < 0) return;
        Stop st = STOPS.get(i);
        PlayerData d = Store.get(p);
        boolean first = progress(d) == i;
        int pts = first ? st.first() : st.again();
        if (g.heroic != 0) {
            d.questStreak++;
            pts = (int) Math.round(pts * 2 * (1 + 0.1 * Math.min(10, d.questStreak - 1)));
            String best = "heroic:" + s.name();
            d.trialBest.merge(best, 1, Integer::sum);
            Msg.sys(p, Msg.t("Heldensieg! Serie: " + d.questStreak, ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        GodHall.give(p, pts, st.name() + (g.heroic != 0 ? " (Heldenmodus)" : ""));
        if (first) {
            d.questLine = i + 1;
            if (i + 1 < STOPS.size()) Msg.sys(p, Component.empty().append(Msg.t("Der Sternenpfad führt weiter: ", ChatFormatting.AQUA))
                    .append(Msg.t(STOPS.get(i + 1).name(), STOPS.get(i + 1).color(), ChatFormatting.BOLD)));
            else Msg.broadcast(p.level().getServer(), Msg.t(p.getGameProfile().name() + " hat den ganzen Sternenpfad bezwungen.", ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
    }

    /** Lauf vorbei ohne Sieg: im Heldenmodus reisst die Serie. */
    static void failed(Gate g, Collection<UUID> who, net.minecraft.server.MinecraftServer s) {
        if (g.heroic == 0 || g.cleared) return;
        for (UUID id : who) {
            PlayerData d = Store.peek(id);
            if (d.questStreak == 0) continue;
            d.questStreak = 0;
            Store.write(id, d);
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null) Msg.sys(p, Msg.t("Der Heldenlauf ist gescheitert, deine Serie beginnt von vorn.", ChatFormatting.RED));
        }
    }

    // ---------------------------------------------------------------- Betreten

    static void enter(ServerPlayer p, int i, boolean heroic, boolean admin) {
        if (i < 0 || i >= STOPS.size()) return;
        Stop st = STOPS.get(i);
        if (!admin && !unlocked(p, i)) {
            Msg.sys(p, Msg.t(Store.get(p).god < 1 ? "Der Sternenpfad öffnet sich erst ab God I." : "Erst " + STOPS.get(Math.max(0, i - 1)).name() + ".", ChatFormatting.RED));
            return;
        }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { Msg.sys(p, "Du bist schon in einem Gate."); return; }
        send(admin ? List.of(p) : dev.awakened.server.party.Party.online(p), p, i, heroic);
    }

    /** Diese Spieler gemeinsam in Station i schicken (der erste fuehrt). */
    static void send(List<ServerPlayer> group, ServerPlayer lead, int i, boolean heroic) {
        Stop st = STOPS.get(i);
        Gate g = AdminGate.hidden(Rank.SSS, st.style(), st.theme(), Gate.Kind.RED);
        if (heroic) g.heroic = roll(lead.getRandom());
        for (ServerPlayer q : group) {
            if (Dungeons.of(q) != null || Dungeons.gateOf(q) != null) continue;
            if (q != lead && Store.get(q).god < 1 && !q.isCreative()) { Msg.sys(q, Msg.t(st.name() + " öffnet sich erst ab God I, du bleibst draußen.", ChatFormatting.RED)); continue; }
            Msg.title(q, Msg.t(st.name().toUpperCase(), st.color(), ChatFormatting.BOLD), Msg.t(heroic ? "Heldenmodus" : st.text(), heroic ? ChatFormatting.RED : ChatFormatting.GRAY), 10, 60, 20);
            if (heroic) {
                Msg.sys(q, Msg.t("Heldenmodus: drei Flüche liegen auf diesem Lauf.", ChatFormatting.RED, ChatFormatting.BOLD));
                for (Curse c : curses(g.heroic)) Msg.sys(q, Msg.t(" • " + c.title + ": " + c.text, ChatFormatting.RED));
            }
            Dungeons.enter(q, g, true);
        }
    }

    // ---------------------------------------------------------------- Menue

    public static void menu(ServerPlayer p) {
        PlayerData d = Store.get(p);
        Gui g = new Gui(3, Msg.t("Sternenpfad", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        int prog = progress(d);
        for (int i = 0; i < STOPS.size(); i++) {
            Stop st = STOPS.get(i);
            boolean open = unlocked(p, i), done = prog > i;
            ItemB b = ItemB.of(open ? st.icon() : Items.BARRIER).name((i + 1) + ". " + st.name(), open ? st.color() : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)
                    .lore(st.text(), ChatFormatting.GRAY).blank();
            if (!open) b.lore(d.god < 1 ? "Ab God I" : "Erst " + STOPS.get(i - 1).name(), ChatFormatting.RED);
            else {
                b.lore(done ? "✔ geschafft" : "➤ nächste Station", done ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
                b.lore((done ? st.again() : st.first()) + " God-Punkte" + (done ? "" : " beim ersten Sieg"), ChatFormatting.GOLD);
                int hs = d.trialBest.getOrDefault("heroic:" + st.style().name(), 0);
                if (hs > 0) b.lore(hs + " Heldensiege", ChatFormatting.GOLD);
                b.blank().lore("Linksklick: betreten (mit deiner Gruppe)", ChatFormatting.GREEN)
                        .lore("Rechtsklick: Heldenmodus (3 Flüche, doppelte Punkte)", ChatFormatting.RED);
                if (!done) b.glow();
            }
            int k = i;
            g.set(10 + 2 * i, b.build(), c -> { if (!unlocked(c.player(), k)) return; c.player().closeContainer(); enter(c.player(), k, c.right(), false); });
        }
        g.set(22, ItemB.of(Items.BLAZE_POWDER).name("Heldenserie: " + d.questStreak, ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Jeder Heldensieg in Folge: +10 % God-Punkte (bis +100 %).", ChatFormatting.GRAY)
                .lore("Ein gescheiterter Heldenlauf setzt sie zurück.", ChatFormatting.DARK_GRAY).build());
        g.fillDefault();
        g.open(p);
    }

    // ---------------------------------------------------------------- Befehle

    static int byName(String s) {
        String x = s.toLowerCase();
        for (int i = 0; i < STOPS.size(); i++) if (STOPS.get(i).style().name().equalsIgnoreCase(x)) return i;
        return switch (x) { case "arche" -> 0; case "aussenposten", "aussen", "outpost" -> 1; case "nullmond", "null", "mond" -> 2; case "zeitbruch", "zeit" -> 3; default -> -1; };
    }

    private static final String[] NAMES = {"arche", "aussenposten", "nullmond", "zeitbruch"};

    static void init() {
        Pruefungen.init();
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("sternenpfad").executes(c -> { menu(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.argument("station", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                            .executes(c -> { enter(c.getSource().getPlayerOrException(), byName(StringArgumentType.getString(c, "station")), false, false); return 1; })
                            .then(Commands.literal("heldenmodus").executes(c -> { enter(c.getSource().getPlayerOrException(), byName(StringArgumentType.getString(c, "station")), true, false); return 1; }))));
            d.register(Commands.literal("fspfad").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("fortschritt").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("stationen", IntegerArgumentType.integer(0, STOPS.size()))
                            .executes(c -> { ServerPlayer p = EntityArgument.getPlayer(c, "spieler"); Store.get(p).questLine = IntegerArgumentType.getInteger(c, "stationen");
                                c.getSource().sendSuccess(() -> Msg.t(p.getGameProfile().name() + ": Sternenpfad " + Store.get(p).questLine + "/" + STOPS.size(), ChatFormatting.GREEN), true); return 1; }))))
                    .then(Commands.literal("serie").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("wert", IntegerArgumentType.integer(0, 999))
                            .executes(c -> { ServerPlayer p = EntityArgument.getPlayer(c, "spieler"); Store.get(p).questStreak = IntegerArgumentType.getInteger(c, "wert"); return 1; }))))
                    .then(Commands.literal("schicken").then(Commands.argument("spieler", EntityArgument.players()).then(Commands.argument("station", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                            .executes(c -> adminSend(c, false))
                            .then(Commands.literal("heldenmodus").executes(c -> adminSend(c, true)))))));
        });
    }

    private static int adminSend(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, boolean heroic) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        List<ServerPlayer> ps = new ArrayList<>(EntityArgument.getPlayers(c, "spieler"));
        int i = byName(StringArgumentType.getString(c, "station"));
        if (i < 0 || ps.isEmpty()) { c.getSource().sendFailure(Msg.t("Unbekannte Station (arche, aussenposten, nullmond, zeitbruch).", ChatFormatting.RED)); return 0; }
        send(ps, ps.get(0), i, heroic);
        return 1;
    }
}
