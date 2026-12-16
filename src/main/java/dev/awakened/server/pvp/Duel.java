package dev.awakened.server.pvp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.gear.Mat;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Duelle ohne Risiko: 1 gegen 1 in eigenen Arenen, eigene Ausruestung oder feste
 * Ausruestung, Regeln, Runden, freiwilliger Einsatz, Wertung und Zuschauen.
 * Inventar und Einsatz liegen waehrend des Kampfes in der Treuhand (Datei),
 * am Ende ist alles wie vorher; der Einsatz geht an den Sieger.
 * In der Dungeon-Dimension gilt der Klick-Kampf (jeder Schlag voll, wie in 1.8).
 */
public final class Duel {
    private Duel() {}

    enum Kit {
        EIGEN("Eigene Ausrüstung", "Du kämpfst mit allem, was du trägst. Nichts geht verloren.", Items.PLAYER_HEAD),
        DIAMANT("Diamant", "Diamantrüstung, Schwert, Bogen, Goldäpfel", Items.DIAMOND_CHESTPLATE),
        NETHERITE("Netherit", "Volle Netheritrüstung, alles auf Höchststufe", Items.NETHERITE_CHESTPLATE),
        SCHUETZE("Schütze", "Kettenrüstung, starker Bogen, Steinschwert", Items.BOW),
        KLASSIK("Klassik", "Eisenrüstung, Eisenschwert, Angel, wie früher", Items.IRON_SWORD);

        final String title, desc;
        final net.minecraft.world.item.Item icon;
        Kit(String t, String d, net.minecraft.world.item.Item i) { title = t; desc = d; icon = i; }
    }

    static final class Rules {
        Kit kit = Kit.EIGEN;
        Arenas.Arena arena;
        int rounds = 1;
        boolean gapples = true, potions = true, bows = true, pearls = false, shields = true, fx = true;

        Rules copy() {
            Rules r = new Rules();
            r.kit = kit; r.arena = arena; r.rounds = rounds; r.gapples = gapples; r.potions = potions;
            r.bows = bows; r.pearls = pearls; r.shields = shields; r.fx = fx;
            return r;
        }

        String line() {
            List<String> off = new ArrayList<>();
            if (!gapples) off.add("Goldäpfel");
            if (!potions) off.add("Tränke");
            if (!bows) off.add("Bögen");
            if (!pearls) off.add("Enderperlen");
            if (!shields) off.add("Schilde");
            return kit.title + ", " + (arena == null ? "Zufall" : arena.title) + ", " + (rounds == 1 ? "eine Runde" : "Best of " + rounds)
                    + (off.isEmpty() ? "" : ", ohne " + String.join(", ", off)) + (kit == Kit.EIGEN && !fx ? ", ohne Verzauberungen" : "");
        }
    }

    record Invite(UUID from, UUID to, Rules rules, long until) {}

    static final int COUNT = 60, BETWEEN = 60, ROUND_MAX = 20 * 180, INVITE_TICKS = 20 * 90;

    static final class Match {
        final UUID a, b;
        final Rules rules;
        final Arenas.Slot slot;
        int winsA, winsB, round;
        /** 0 Countdown, 1 Kampf, 2 zwischen den Runden, 3 vorbei */
        int state;
        long at;
        boolean lobbyA, lobbyB, ranked;
        final Set<UUID> watchers = new LinkedHashSet<>();
        Match(UUID a, UUID b, Rules r, Arenas.Slot s) { this.a = a; this.b = b; this.rules = r; this.slot = s; }
        UUID other(UUID id) { return id.equals(a) ? b : a; }
        boolean has(UUID id) { return a.equals(id) || b.equals(id); }
    }

    private static final Map<UUID, Rules> DRAFT = new HashMap<>();
    private static final Map<UUID, UUID> DRAFT_TO = new HashMap<>();
    private static final Map<UUID, Invite> INVITES = new HashMap<>();
    private static final Map<UUID, Match> IN = new HashMap<>();
    private static final Map<UUID, Match> WATCH = new HashMap<>();
    private static final List<Match> MATCHES = new ArrayList<>();
    static final List<UUID> QUEUE = new ArrayList<>();
    /** Gerade beim Zurueckbringen: INSTANCE_LEFT dann nicht als Aufgabe werten. */
    private static final Set<UUID> MOVING = new HashSet<>();

    // ---------------------------------------------------------------- Start

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { Escrow.server = s; Arenas.reset(); PvpLobby.reset(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (Match m : new ArrayList<>(MATCHES)) finish(s, m, null, "Server stoppt", true);
        });
        Hooks.IN_INSTANCE.add(p -> IN.containsKey(p.getUUID()) || WATCH.containsKey(p.getUUID()) || PvpLobby.inside(p));
        Hooks.duelFoe = (x, y) -> {
            Match m = IN.get(x.getUUID());
            return m != null && m.state == 1 && m.has(y.getUUID()) && (m.rules.kit != Kit.EIGEN || m.rules.fx);
        };
        Hooks.duelPvp = (x, y) -> {
            Match m = IN.get(x.getUUID());
            return m != null && m.state == 1 && m.has(y.getUUID());
        };
        Hooks.inDuel = p -> IN.containsKey(p.getUUID());
        Hooks.DEATH_GUARD.add(Duel::lethal);
        Hooks.INSTANCE_LEFT.add(p -> {
            if (MOVING.contains(p.getUUID())) return;
            Match m = IN.get(p.getUUID());
            if (m != null && m.state != 3) finish(p.level().getServer(), m, m.other(p.getUUID()), p.getGameProfile().name() + " hat das Duell verlassen", false);
            WATCH.remove(p.getUUID());
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (!(e instanceof ServerPlayer v)) return true;
            if (WATCH.containsKey(v.getUUID())) return false;
            Match m = IN.get(v.getUUID());
            if (m == null) return !(src.getEntity() instanceof ServerPlayer q && IN.containsKey(q.getUUID()));
            if (m.state != 1) return false;
            return !(src.getEntity() instanceof ServerPlayer q) || m.has(q.getUUID());
        });
        UseItemCallback.EVENT.register((pl, level, hand) -> {
            if (level.isClientSide() || !(pl instanceof ServerPlayer p)) return InteractionResult.PASS;
            Match m = IN.get(p.getUUID());
            if (m == null) return InteractionResult.PASS;
            ItemStack s = p.getItemInHand(hand);
            String why = forbidden(m, s);
            if (why == null) return InteractionResult.PASS;
            Msg.actionbar(p, Msg.t(why, ChatFormatting.RED));
            return InteractionResult.FAIL;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            UUID id = h.player.getUUID();
            QUEUE.remove(id);
            WATCH.remove(id);
            cancelInvites(s, id);
            Match m = IN.get(id);
            if (m != null && m.state != 3) finish(s, m, m.other(id), h.player.getGameProfile().name() + " ist gegangen", false);
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Tasks.later(30, () -> {
            ServerPlayer p = h.player;
            if (!p.hasDisconnected() && !IN.containsKey(p.getUUID()) && Escrow.has(p.getUUID())) {
                Escrow.refund(p);
                Msg.sys(p, "Dein Inventar aus dem letzten Duell ist zurück, ein offener Einsatz liegt in der Abholkiste.");
            }
        }));
        Tasks.everyTick(Duel::tick);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> register(d));
        PvpLobby.init();
    }

    private static String forbidden(Match m, ItemStack s) {
        if (m.state != 1) return "Warte auf den Start.";
        Rules r = m.rules;
        if (!r.gapples && (s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE))) return "Goldäpfel sind in diesem Duell aus.";
        if (!r.potions && (s.is(Items.POTION) || s.is(Items.SPLASH_POTION) || s.is(Items.LINGERING_POTION))) return "Tränke sind in diesem Duell aus.";
        if (!r.pearls && s.is(Items.ENDER_PEARL)) return "Enderperlen sind in diesem Duell aus.";
        if (!r.bows && (s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem || s.is(Items.TRIDENT))) return "Bögen sind in diesem Duell aus.";
        if (!r.shields && s.getItem() instanceof ShieldItem) return "Schilde sind in diesem Duell aus.";
        if (s.is(Items.CHORUS_FRUIT)) return "Chorusfrüchte gehen im Duell nicht.";
        return null;
    }

    // ---------------------------------------------------------------- Befehle

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String lit : new String[]{"duel", "duell"}) {
            d.register(Commands.literal(lit)
                    .executes(c -> { menu(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("annehmen").executes(c -> { accept(c.getSource().getPlayerOrException(), null); return 1; })
                            .then(Commands.argument("spieler", StringArgumentType.word()).executes(c -> { accept(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "spieler")); return 1; })))
                    .then(Commands.literal("ablehnen").executes(c -> { decline(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("aufgeben").executes(c -> { forfeit(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("verlassen").executes(c -> { unwatch(c.getSource().getPlayerOrException(), true); return 1; }))
                    .then(Commands.literal("warteschlange").executes(c -> { queue(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("top").executes(c -> { top(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("zuschauen").then(Commands.argument("spieler", EntityArgument.player())
                            .executes(c -> { watch(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "spieler")); return 1; })))
                    .then(Commands.literal("admin").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(Commands.literal("start").then(Commands.argument("a", EntityArgument.player()).then(Commands.argument("b", EntityArgument.player())
                                    .executes(c -> { adminStart(c.getSource(), EntityArgument.getPlayer(c, "a"), EntityArgument.getPlayer(c, "b"), null, null); return 1; })
                                    .then(Commands.argument("ausruestung", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Kit.values()).map(k -> k.name().toLowerCase()), b))
                                            .executes(c -> { adminStart(c.getSource(), EntityArgument.getPlayer(c, "a"), EntityArgument.getPlayer(c, "b"), StringArgumentType.getString(c, "ausruestung"), null); return 1; })
                                            .then(Commands.argument("arena", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Arenas.Arena.values()).map(k -> k.name().toLowerCase()), b))
                                                    .executes(c -> { adminStart(c.getSource(), EntityArgument.getPlayer(c, "a"), EntityArgument.getPlayer(c, "b"), StringArgumentType.getString(c, "ausruestung"), StringArgumentType.getString(c, "arena")); return 1; }))))))
                            .then(Commands.literal("stop").then(Commands.argument("spieler", EntityArgument.player())
                                    .executes(c -> { ServerPlayer p = EntityArgument.getPlayer(c, "spieler"); Match m = IN.get(p.getUUID());
                                        if (m != null) finish(p.level().getServer(), m, null, "Vom Admin beendet", false); return m == null ? 0 : 1; })))
                            .then(Commands.literal("elo").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("wert", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 5000))
                                    .executes(c -> { ServerPlayer p = EntityArgument.getPlayer(c, "spieler"); Store.get(p).duelElo = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "wert"); return 1; })))))
                    .then(Commands.argument("gegner", EntityArgument.player())
                            .executes(c -> { challenge(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "gegner")); return 1; })));
        }
        d.register(Commands.literal("pvp").executes(c -> { PvpLobby.enter(c.getSource().getPlayerOrException()); return 1; }));
    }

    private static void adminStart(CommandSourceStack src, ServerPlayer a, ServerPlayer b, String kit, String arena) {
        Rules r = new Rules();
        if (kit != null) for (Kit k : Kit.values()) if (k.name().equalsIgnoreCase(kit)) r.kit = k;
        if (arena != null) for (Arenas.Arena x : Arenas.Arena.values()) if (x.name().equalsIgnoreCase(arena)) r.arena = x;
        String why = start(a, b, r, false);
        if (why != null) src.sendFailure(Msg.t(why, ChatFormatting.RED));
    }

    // ---------------------------------------------------------------- Menues

    static void menu(ServerPlayer p) {
        Gui g = new Gui(6, Msg.t("Duelle", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        PlayerData d = Store.get(p);
        g.set(4, ItemB.of(Items.NETHERITE_SWORD).name("Deine Wertung: " + d.duelElo, ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Siege " + d.duelWins + "   Niederlagen " + d.duelLosses, ChatFormatting.GRAY)
                .lore("Serie: " + d.duelStreak, ChatFormatting.GRAY).blank()
                .lore("Kein Risiko: dein Inventar kommt nach dem Kampf zurück.", ChatFormatting.DARK_GRAY)
                .lore("In Duellen trifft jeder Klick voll (wie in 1.8).", ChatFormatting.DARK_GRAY).build());
        Invite in = INVITES.get(p.getUUID());
        if (in != null && in.until >= Tasks.tick) {
            ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(in.from);
            String who = from == null ? "?" : from.getGameProfile().name();
            List<ItemStack> st = Escrow.stake(in.from);
            ItemB b = ItemB.of(Items.WRITABLE_BOOK).name("Herausforderung von " + who, ChatFormatting.YELLOW, ChatFormatting.BOLD)
                    .lore(in.rules.line(), ChatFormatting.GRAY);
            if (!st.isEmpty()) b.lore("Einsatz: " + stakeLine(st), ChatFormatting.GOLD);
            b.blank().lore("Linksklick: annehmen   Rechtsklick: ablehnen", ChatFormatting.GREEN);
            g.set(13, b.glow().build(), c -> { if (c.right()) decline(c.player()); else accept(c.player(), null); });
        }
        int[] slots = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        int i = 0;
        for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) {
            if (q == p || i >= slots.length) continue;
            PlayerData qd = Store.get(q);
            ItemStack head = ItemB.of(Items.PLAYER_HEAD).name(q.getGameProfile().name(), ChatFormatting.AQUA, ChatFormatting.BOLD)
                    .lore("Wertung " + qd.duelElo + "   " + qd.duelWins + " Siege", ChatFormatting.GRAY)
                    .lore(IN.containsKey(q.getUUID()) ? "kämpft gerade (Klick: zuschauen)" : "Klick: herausfordern", IN.containsKey(q.getUUID()) ? ChatFormatting.YELLOW : ChatFormatting.GREEN).build();
            head.set(net.minecraft.core.component.DataComponents.PROFILE, net.minecraft.world.item.component.ResolvableProfile.createResolved(q.getGameProfile()));
            g.set(slots[i++], head, c -> {
                if (IN.containsKey(q.getUUID())) watch(c.player(), q); else challenge(c.player(), q);
            });
        }
        if (i == 0) g.set(22, ItemB.of(Items.DYE.pick(net.minecraft.world.item.DyeColor.GRAY)).name("Sonst ist niemand online", ChatFormatting.GRAY).build());
        boolean queued = QUEUE.contains(p.getUUID());
        g.set(45, ItemB.of(queued ? Items.DYE.pick(net.minecraft.world.item.DyeColor.LIME) : Items.CLOCK).name(queued ? "In der Warteschlange (Klick: raus)" : "Warteschlange", ChatFormatting.GREEN, ChatFormatting.BOLD)
                .lore("Zufälliger Gegner, eigene Ausrüstung, eine Runde", ChatFormatting.GRAY).lore(QUEUE.size() + " warten", ChatFormatting.DARK_GRAY).build(), c -> { queue(c.player()); Tasks.later(1, () -> menu(c.player())); });
        g.set(47, ItemB.of(Items.ENDER_EYE).name("Laufende Duelle", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD).lore(MATCHES.size() + " gerade", ChatFormatting.GRAY).build(), c -> Tasks.later(1, () -> running(c.player())));
        g.set(49, ItemB.of(Items.GOLDEN_HELMET).name("Rangliste", ChatFormatting.GOLD, ChatFormatting.BOLD).build(), c -> { c.player().closeContainer(); top(c.player()); });
        g.set(51, ItemB.of(Items.CRIMSON_NYLIUM).name("Zur PvP-Lobby", ChatFormatting.RED, ChatFormatting.BOLD).lore("Arenen, Warteschlange, Rangliste", ChatFormatting.GRAY).build(), c -> { c.player().closeContainer(); PvpLobby.enter(c.player()); });
        g.set(53, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }

    private static void running(ServerPlayer p) {
        Gui g = new Gui(3, Msg.t("Laufende Duelle", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        MinecraftServer s = p.level().getServer();
        int i = 0;
        for (Match m : MATCHES) {
            if (i >= 18) break;
            ServerPlayer a = s.getPlayerList().getPlayer(m.a), b = s.getPlayerList().getPlayer(m.b);
            if (a == null || b == null) continue;
            g.set(i++, ItemB.of(m.slot.arena.icon).name(a.getGameProfile().name() + " gegen " + b.getGameProfile().name(), ChatFormatting.WHITE, ChatFormatting.BOLD)
                    .lore(m.slot.arena.title + ", " + m.winsA + ":" + m.winsB, ChatFormatting.GRAY).lore("Klick: zuschauen", ChatFormatting.GREEN).build(), c -> watch(c.player(), a));
        }
        g.set(22, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> menu(c.player())));
        g.fillDefault();
        g.open(p);
    }

    static void challenge(ServerPlayer p, ServerPlayer t) {
        if (t == p) { Msg.sys(p, "Du kannst dich nicht selbst herausfordern."); return; }
        DRAFT.computeIfAbsent(p.getUUID(), k -> new Rules());
        DRAFT_TO.put(p.getUUID(), t.getUUID());
        settings(p);
    }

    private static void settings(ServerPlayer p) {
        Rules r = DRAFT.get(p.getUUID());
        UUID to = DRAFT_TO.get(p.getUUID());
        ServerPlayer t = to == null ? null : p.level().getServer().getPlayerList().getPlayer(to);
        if (r == null || t == null) { Msg.sys(p, "Der Gegner ist nicht mehr da."); return; }
        Gui g = new Gui(6, Msg.t("Duell gegen " + t.getGameProfile().name(), ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        // Reihe 1: Ausruestung
        Kit[] ks = Kit.values();
        for (int i = 0; i < ks.length; i++) {
            Kit k = ks[i];
            ItemB b = ItemB.of(k.icon).name(k.title, r.kit == k ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD).lore(k.desc, ChatFormatting.GRAY);
            if (r.kit == k) b.glow().lore("gewählt", ChatFormatting.GREEN);
            g.set(1 + i, b.build(), c -> { r.kit = k; settings(c.player()); });
        }
        // Reihe 2 und 3: Arena
        Arenas.Arena[] as = Arenas.Arena.values();
        for (int i = 0; i < as.length; i++) {
            Arenas.Arena a = as[i];
            ItemB b = ItemB.of(a.icon).name(a.title, r.arena == a ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD).lore(a.desc, ChatFormatting.GRAY)
                    .lore(Arenas.free(a) + " von " + Arenas.COPIES + " frei", ChatFormatting.DARK_GRAY);
            if (r.arena == a) b.glow();
            g.set(10 + i, b.build(), c -> { r.arena = a; settings(c.player()); });
        }
        ItemB rnd = ItemB.of(Items.COMPASS).name("Zufällige Arena", r.arena == null ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD);
        if (r.arena == null) rnd.glow();
        g.set(16, rnd.build(), c -> { r.arena = null; settings(c.player()); });
        // Runden
        for (int i = 0; i < 3; i++) {
            int n = 1 + 2 * i;
            ItemB b = ItemB.of(Items.CLOCK).name(n == 1 ? "Eine Runde" : "Best of " + n, r.rounds == n ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD);
            b.count(n);
            if (r.rounds == n) b.glow();
            g.set(21 + i, b.build(), c -> { r.rounds = n; settings(c.player()); });
        }
        // Regeln
        toggle(g, 28, Items.GOLDEN_APPLE, "Goldäpfel", r.gapples, () -> r.gapples = !r.gapples, p);
        toggle(g, 29, Items.SPLASH_POTION, "Tränke", r.potions, () -> r.potions = !r.potions, p);
        toggle(g, 30, Items.BOW, "Bögen", r.bows, () -> r.bows = !r.bows, p);
        toggle(g, 31, Items.ENDER_PEARL, "Enderperlen", r.pearls, () -> r.pearls = !r.pearls, p);
        toggle(g, 32, Items.SHIELD, "Schilde", r.shields, () -> r.shields = !r.shields, p);
        toggle(g, 33, Items.ENCHANTED_BOOK, "Verzauberungen und Set-Effekte (eigene Ausrüstung)", r.fx, () -> r.fx = !r.fx, p);
        // Einsatz
        List<ItemStack> st = Escrow.stake(p.getUUID());
        g.set(40, ItemB.of(Items.GOLD_INGOT).name("Einsatz (freiwillig)", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore(st.isEmpty() ? "Kein Einsatz" : stakeLine(st), ChatFormatting.GRAY)
                .lore("Der Sieger bekommt beide Einsätze.", ChatFormatting.DARK_GRAY).lore("Klick: Gegenstände hineinlegen", ChatFormatting.YELLOW).build(),
                c -> Tasks.later(1, () -> stakeMenu(c.player(), false)));
        g.set(49, ItemB.of(Items.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIME)).name("Herausfordern", ChatFormatting.GREEN, ChatFormatting.BOLD).lore(r.line(), ChatFormatting.GRAY).build(), c -> {
            c.player().closeContainer();
            send(c.player());
        });
        g.set(45, ItemB.of(Items.ARROW).name("Zurück", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> menu(c.player())));
        g.set(53, ItemB.of(Items.BARRIER).name("Abbrechen", ChatFormatting.RED).build(), c -> { c.player().closeContainer(); cancelDraft(c.player()); });
        g.fillDefault();
        g.open(p);
    }

    private static void toggle(Gui g, int slot, net.minecraft.world.item.Item icon, String name, boolean on, Runnable flip, ServerPlayer p) {
        ItemB b = ItemB.of(icon).name(name + ": " + (on ? "an" : "aus"), on ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD).lore("Klick: umschalten", ChatFormatting.GRAY);
        if (on) b.glow();
        g.set(slot, b.build(), c -> { flip.run(); settings(c.player()); });
    }

    /** Einsatz: Klick im eigenen Inventar legt hinein, Klick oben nimmt zurueck. */
    private static void stakeMenu(ServerPlayer p, boolean accepting) {
        if (IN.containsKey(p.getUUID())) return;
        List<ItemStack> st = Escrow.stake(p.getUUID());
        Gui g = new Gui(4, Msg.t(accepting ? "Dein Einsatz (dann kämpfen)" : "Dein Einsatz", ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (int i = 0; i < Math.min(18, st.size()); i++) {
            int k = i;
            g.set(i, st.get(i).copy(), c -> {
                List<ItemStack> now = Escrow.stake(c.player().getUUID());
                if (k < now.size()) {
                    ItemStack back = now.remove(k);
                    Escrow.setStake(c.player().getUUID(), now);
                    Mat.give(c.player(), back);
                }
                stakeMenu(c.player(), accepting);
            });
        }
        g.onInventory((sp, idx) -> {
            ItemStack s = sp.getInventory().getItem(idx);
            if (s.isEmpty()) return;
            List<ItemStack> now = Escrow.stake(sp.getUUID());
            if (now.size() >= 18) { Msg.actionbar(sp, Msg.t("Höchstens 18 Stapel.", ChatFormatting.RED)); return; }
            now.add(s.copy());
            // erst sichern, dann aus dem Inventar nehmen: lieber doppelt auf der Platte als verloren
            Escrow.setStake(sp.getUUID(), now);
            sp.getInventory().setItem(idx, ItemStack.EMPTY);
            stakeMenu(sp, accepting);
        });
        if (accepting) {
            Invite in = INVITES.get(p.getUUID());
            List<ItemStack> theirs = in == null ? List.of() : Escrow.stake(in.from);
            g.set(27, ItemB.of(Items.CHEST).name("Einsatz des Gegners", ChatFormatting.GOLD, ChatFormatting.BOLD).lore(theirs.isEmpty() ? "nichts" : stakeLine(theirs), ChatFormatting.GRAY).build());
            g.set(31, ItemB.of(Items.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIME)).name("Annehmen und kämpfen", ChatFormatting.GREEN, ChatFormatting.BOLD).build(), c -> { c.player().closeContainer(); confirm(c.player()); });
        } else {
            g.set(31, ItemB.of(Items.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIME)).name("Fertig", ChatFormatting.GREEN, ChatFormatting.BOLD).build(), c -> Tasks.later(1, () -> settings(c.player())));
        }
        g.set(35, ItemB.of(Items.HOPPER).name("Alles zurücknehmen", ChatFormatting.RED).build(), c -> {
            for (ItemStack s : Escrow.takeStake(c.player().getUUID())) Mat.give(c.player(), s);
            stakeMenu(c.player(), accepting);
        });
        for (int i = 18; i < 36; i++) if (i != 27 && i != 31 && i != 35) g.set(i, ItemB.of(Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.YELLOW)).name(" ").build());
        g.open(p);
    }

    private static String stakeLine(List<ItemStack> l) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(4, l.size()); i++) out.add(l.get(i).getCount() + "x " + l.get(i).getHoverName().getString());
        return String.join(", ", out) + (l.size() > 4 ? " und " + (l.size() - 4) + " mehr" : "");
    }

    // ---------------------------------------------------------------- Einladung

    private static void send(ServerPlayer p) {
        Rules r = DRAFT.get(p.getUUID());
        UUID to = DRAFT_TO.get(p.getUUID());
        ServerPlayer t = to == null ? null : p.level().getServer().getPlayerList().getPlayer(to);
        if (r == null || t == null) { Msg.sys(p, "Der Gegner ist nicht mehr da."); return; }
        if (IN.containsKey(t.getUUID())) { Msg.sys(p, t.getGameProfile().name() + " kämpft gerade."); return; }
        INVITES.put(t.getUUID(), new Invite(p.getUUID(), t.getUUID(), r.copy(), Tasks.tick + INVITE_TICKS));
        String who = p.getGameProfile().name();
        List<ItemStack> st = Escrow.stake(p.getUUID());
        MutableComponent m = Msg.sys(who + " fordert dich zum Duell: ").append(Msg.t(r.line(), ChatFormatting.GRAY));
        if (!st.isEmpty()) m.append(Msg.t(" Einsatz: " + stakeLine(st) + ".", ChatFormatting.GOLD));
        m.append(" ").append(link("[Annehmen]", "/duel annehmen " + who, ChatFormatting.GREEN)).append(" ").append(link("[Ablehnen]", "/duel ablehnen", ChatFormatting.RED));
        t.sendSystemMessage(m);
        Msg.privateSound(t, SoundEvents.RAID_HORN.value(), 0.4f, 1.6f);
        Msg.sys(p, "Herausforderung an " + t.getGameProfile().name() + " geschickt (90 s).");
    }

    private static MutableComponent link(String text, String cmd, ChatFormatting c) {
        return Component.literal(text).withStyle(st -> st.withColor(c).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal(cmd))));
    }

    private static void accept(ServerPlayer p, String name) {
        Invite in = INVITES.get(p.getUUID());
        if (in == null || in.until < Tasks.tick) { Msg.sys(p, Msg.t("Keine offene Herausforderung.", ChatFormatting.RED)); return; }
        ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(in.from);
        if (from == null) { INVITES.remove(p.getUUID()); Msg.sys(p, "Der Herausforderer ist nicht mehr da."); return; }
        if (!Escrow.stake(in.from).isEmpty()) { Tasks.later(1, () -> stakeMenu(p, true)); return; }
        confirm(p);
    }

    private static void confirm(ServerPlayer p) {
        Invite in = INVITES.remove(p.getUUID());
        if (in == null) return;
        ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(in.from);
        if (from == null) { Msg.sys(p, "Der Herausforderer ist nicht mehr da."); return; }
        DRAFT.remove(in.from);
        DRAFT_TO.remove(in.from);
        String why = start(from, p, in.rules, true);
        if (why != null) { Msg.sys(p, Msg.t(why, ChatFormatting.RED)); Msg.sys(from, Msg.t(why, ChatFormatting.RED)); }
    }

    private static void decline(ServerPlayer p) {
        Invite in = INVITES.remove(p.getUUID());
        if (in == null) return;
        ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(in.from);
        if (from != null) Msg.sys(from, p.getGameProfile().name() + " hat das Duell abgelehnt.");
        Msg.sys(p, "Duell abgelehnt.");
        refundStake(p);
    }

    private static void cancelDraft(ServerPlayer p) {
        DRAFT.remove(p.getUUID());
        DRAFT_TO.remove(p.getUUID());
        refundStake(p);
    }

    private static void refundStake(ServerPlayer p) {
        if (IN.containsKey(p.getUUID())) return;
        for (Invite i : INVITES.values()) if (i.from.equals(p.getUUID())) return;
        for (ItemStack s : Escrow.takeStake(p.getUUID())) Mat.give(p, s);
    }

    private static void cancelInvites(MinecraftServer s, UUID id) {
        INVITES.remove(id);
        INVITES.values().removeIf(i -> i.from.equals(id));
        DRAFT.remove(id);
        DRAFT_TO.remove(id);
    }

    static void queueToggle(ServerPlayer p) { queue(p); }

    private static void queue(ServerPlayer p) {
        if (QUEUE.remove(p.getUUID())) { Msg.actionbar(p, Msg.t("Aus der Warteschlange.", ChatFormatting.GRAY)); return; }
        if (IN.containsKey(p.getUUID())) return;
        QUEUE.add(p.getUUID());
        Msg.actionbar(p, Msg.t("In der Warteschlange (" + QUEUE.size() + ").", ChatFormatting.GREEN));
    }

    // ---------------------------------------------------------------- Kampf

    /** Startet ein Duell; liefert einen Grund, wenn es nicht geht. */
    static String start(ServerPlayer a, ServerPlayer b, Rules r, boolean ranked) {
        for (ServerPlayer q : new ServerPlayer[]{a, b}) {
            if (!q.isAlive()) return q.getGameProfile().name() + " lebt gerade nicht.";
            if (IN.containsKey(q.getUUID())) return q.getGameProfile().name() + " kämpft schon.";
            if (Dungeons.of(q) != null || Dungeons.gateOf(q) != null) return q.getGameProfile().name() + " ist gerade in einem Gate.";
            if (q.level().dimension() == Instances.DUNGEON && !PvpLobby.inside(q) && !dev.awakened.server.dungeon.GodHall.inside(q))
                return q.getGameProfile().name() + " ist gerade in einer Instanz.";
        }
        ServerLevel l = Instances.level(a.level().getServer());
        if (l == null) return "Die Arenen-Dimension fehlt.";
        Arenas.Slot s = Arenas.take(l, r.arena, a.getRandom());
        if (s == null) return "Alle Arenen dieser Art sind belegt. Versuch es gleich noch einmal oder nimm eine andere.";
        Match m = new Match(a.getUUID(), b.getUUID(), r, s);
        m.ranked = ranked;
        m.lobbyA = PvpLobby.inside(a);
        m.lobbyB = PvpLobby.inside(b);
        MATCHES.add(m);
        QUEUE.remove(a.getUUID());
        QUEUE.remove(b.getUUID());
        for (ServerPlayer q : new ServerPlayer[]{a, b}) {
            IN.put(q.getUUID(), m);
            WATCH.remove(q.getUUID());
            q.closeContainer();
            Escrow.saveInv(q);
        }
        Msg.broadcast(a.level().getServer(), Msg.sys("Duell: " + a.getGameProfile().name() + " gegen " + b.getGameProfile().name() + " in " + s.arena.title + ".")
                .append(" ").append(link("[Zuschauen]", "/duel zuschauen " + a.getGameProfile().name(), ChatFormatting.LIGHT_PURPLE)));
        round(a.level().getServer(), m);
        return null;
    }

    private static void round(MinecraftServer s, Match m) {
        ServerLevel l = Instances.level(s);
        m.round++;
        m.state = 0;
        m.at = Tasks.tick;
        clearItems(l, m);
        for (int side = -1; side <= 1; side += 2) {
            ServerPlayer q = s.getPlayerList().getPlayer(side < 0 ? m.a : m.b);
            if (q == null) continue;
            Vec3 at = m.slot.spawn(side);
            MOVING.add(q.getUUID());
            try { Instances.enter(q, l, at, m.slot.yaw(side)); } finally { MOVING.remove(q.getUUID()); }
            kit(q, m.rules);
            fresh(q);
            Msg.title(q, Msg.t("Runde " + m.round, ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(m.winsA + " : " + m.winsB, ChatFormatting.WHITE), 5, 40, 10);
        }
    }

    private static void fresh(ServerPlayer q) {
        q.removeAllEffects();
        q.setHealth(q.getMaxHealth());
        q.getFoodData().setFoodLevel(20);
        q.getFoodData().setSaturation(10);
        q.clearFire();
        q.setAbsorptionAmount(0);
        q.setRemainingFireTicks(0);
        q.resetFallDistance();
        q.getCooldowns().tick();
    }

    private static Holder<Enchantment> ench(ServerPlayer p, ResourceKey<Enchantment> k) {
        return p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(k);
    }

    private static ItemStack e(ServerPlayer p, ItemStack s, Object... kv) {
        for (int i = 0; i + 1 < kv.length; i += 2) {
            @SuppressWarnings("unchecked") ResourceKey<Enchantment> k = (ResourceKey<Enchantment>) kv[i];
            s.enchant(ench(p, k), (Integer) kv[i + 1]);
        }
        return s;
    }

    /** Ausruestung je Runde: eigene = Stand vor dem Duell, sonst feste Ausruestung. */
    private static void kit(ServerPlayer p, Rules r) {
        if (r.kit == Kit.EIGEN) { Escrow.loadInv(p); return; }
        var inv = p.getInventory();
        inv.clearContent();
        int prot = 0, sharp = 0, power = 0;
        net.minecraft.world.item.Item[] armor;
        ItemStack sword;
        switch (r.kit) {
            case DIAMANT -> { armor = new net.minecraft.world.item.Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}; prot = 2; sharp = 2; power = 2; sword = new ItemStack(Items.DIAMOND_SWORD); }
            case NETHERITE -> { armor = new net.minecraft.world.item.Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}; prot = 4; sharp = 5; power = 5; sword = new ItemStack(Items.NETHERITE_SWORD); }
            case SCHUETZE -> { armor = new net.minecraft.world.item.Item[]{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS}; prot = 1; sharp = 0; power = 4; sword = new ItemStack(Items.STONE_SWORD); }
            default -> { armor = new net.minecraft.world.item.Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS}; prot = 1; sharp = 1; power = 1; sword = new ItemStack(Items.IRON_SWORD); }
        }
        EquipmentSlot[] es = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack a = new ItemStack(armor[i]);
            if (prot > 0) e(p, a, Enchantments.PROTECTION, prot);
            p.setItemSlot(es[i], a);
        }
        if (sharp > 0) e(p, sword, Enchantments.SHARPNESS, sharp);
        inv.setItem(0, sword);
        int slot = 1;
        if (r.bows) {
            ItemStack bow = new ItemStack(Items.BOW);
            if (power > 0) e(p, bow, Enchantments.POWER, power);
            if (r.kit == Kit.SCHUETZE) e(p, bow, Enchantments.PUNCH, 1, Enchantments.INFINITY, 1);
            inv.setItem(slot++, bow);
            inv.setItem(9, new ItemStack(Items.ARROW, r.kit == Kit.SCHUETZE ? 1 : 32));
        }
        if (r.kit == Kit.KLASSIK) inv.setItem(slot++, new ItemStack(Items.FISHING_ROD));
        if (r.gapples) inv.setItem(slot++, new ItemStack(Items.GOLDEN_APPLE, r.kit == Kit.NETHERITE ? 8 : r.kit == Kit.KLASSIK ? 3 : 5));
        if (r.potions) {
            inv.setItem(slot++, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING));
            inv.setItem(slot++, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING));
            inv.setItem(slot++, PotionContents.createItemStack(Items.POTION, Potions.STRONG_SWIFTNESS));
        }
        if (r.pearls) inv.setItem(slot++, new ItemStack(Items.ENDER_PEARL, 4));
        if (r.shields && r.kit != Kit.KLASSIK) p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        inv.setItem(8, new ItemStack(Items.COOKED_BEEF, 16));
        p.inventoryMenu.broadcastChanges();
    }

    /** Toedlicher Treffer im Duell: Runde verloren statt Tod. */
    private static boolean lethal(ServerPlayer p) {
        Match m = IN.get(p.getUUID());
        if (m == null) return false;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        if (m.state == 1) roundLost(p.level().getServer(), m, p.getUUID());
        return true;
    }

    private static void roundLost(MinecraftServer s, Match m, UUID loser) {
        if (m.state != 1) return;
        boolean aLost = loser.equals(m.a);
        if (aLost) m.winsB++; else m.winsA++;
        int need = m.rules.rounds / 2 + 1;
        ServerPlayer w = s.getPlayerList().getPlayer(m.other(loser)), lo = s.getPlayerList().getPlayer(loser);
        String wn = w == null ? "?" : w.getGameProfile().name();
        for (ServerPlayer q : people(s, m)) Msg.title(q, Msg.t(wn + " gewinnt die Runde", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(m.winsA + " : " + m.winsB, ChatFormatting.WHITE), 5, 40, 10);
        if (lo != null) { lo.setHealth(lo.getMaxHealth()); lo.removeAllEffects(); }
        if (m.winsA >= need || m.winsB >= need) { finish(s, m, m.winsA >= need ? m.a : m.b, null, false); return; }
        m.state = 2;
        m.at = Tasks.tick;
    }

    private static List<ServerPlayer> people(MinecraftServer s, Match m) {
        List<ServerPlayer> l = new ArrayList<>();
        for (UUID id : List.of(m.a, m.b)) { ServerPlayer q = s.getPlayerList().getPlayer(id); if (q != null) l.add(q); }
        for (UUID id : m.watchers) { ServerPlayer q = s.getPlayerList().getPlayer(id); if (q != null) l.add(q); }
        return l;
    }

    /** winner null = unentschieden/abgebrochen (Einsaetze zurueck). now = sofort (Server stoppt). */
    static void finish(MinecraftServer s, Match m, UUID winner, String why, boolean now) {
        if (m.state == 3) return;
        m.state = 3;
        m.at = Tasks.tick;
        ServerPlayer w = winner == null ? null : s.getPlayerList().getPlayer(winner);
        UUID loserId = winner == null ? null : m.other(winner);
        String wn = w != null ? w.getGameProfile().name() : winner == null ? null : Store.peek(winner).name;
        for (ServerPlayer q : people(s, m)) {
            if (winner == null) Msg.title(q, Msg.t("Unentschieden", ChatFormatting.GRAY, ChatFormatting.BOLD), Msg.t(why == null ? "" : why, ChatFormatting.DARK_GRAY), 5, 50, 10);
            else Msg.title(q, Msg.t(wn + " siegt", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(why == null ? m.winsA + " : " + m.winsB : why, ChatFormatting.WHITE), 5, 50, 10);
        }
        // Wertung und Einsatz
        if (winner != null) {
            PlayerData dw = Store.peek(winner), dl = Store.peek(loserId);
            if (m.ranked) {
                double ew = 1 / (1 + Math.pow(10, (dl.duelElo - dw.duelElo) / 400.0));
                int delta = (int) Math.round(32 * (1 - ew));
                dw.duelElo += delta;
                dl.duelElo = Math.max(0, dl.duelElo - delta);
                dw.duelWins++; dl.duelLosses++;
                dw.duelStreak++; dl.duelStreak = 0;
                Store.write(winner, dw);
                Store.write(loserId, dl);
                board(winner, dw);
                board(loserId, dl);
                for (ServerPlayer q : people(s, m)) if (q.getUUID().equals(winner) || q.getUUID().equals(loserId))
                    Msg.sys(q, Msg.t((q.getUUID().equals(winner) ? "+" : "-") + delta + " Wertung (" + (q.getUUID().equals(winner) ? dw : dl).duelElo + ")", q.getUUID().equals(winner) ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            List<ItemStack> pot = new ArrayList<>(Escrow.takeStake(m.a));
            pot.addAll(Escrow.takeStake(m.b));
            if (!pot.isEmpty()) {
                // in die Abholkiste: das Inventar wird gleich ueberschrieben
                dev.awakened.server.core.Collect.add(winner, pot);
            }
            if (w != null) Msg.privateSound(w, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        }
        Runnable done = () -> {
            ServerLevel l = Instances.level(s);
            for (UUID id : List.of(m.a, m.b)) {
                IN.remove(id);
                ServerPlayer q = s.getPlayerList().getPlayer(id);
                if (q == null) continue;
                Escrow.restoreInv(q);
                if (winner == null) for (ItemStack st : Escrow.takeStake(id)) dev.awakened.server.core.Collect.add(id, List.of(st));
                fresh(q);
                back(q, id.equals(m.a) ? m.lobbyA : m.lobbyB);
            }
            for (UUID id : new ArrayList<>(m.watchers)) {
                ServerPlayer q = s.getPlayerList().getPlayer(id);
                if (q != null) unwatch(q, false);
            }
            if (l != null) clearItems(l, m);
            m.slot.busy = false;
            MATCHES.remove(m);
        };
        if (now) done.run(); else Tasks.later(60, done);
    }

    private static void back(ServerPlayer q, boolean lobby) {
        MOVING.add(q.getUUID());
        try {
            if (lobby && q.level().dimension() == Instances.DUNGEON) PvpLobby.place(q);
            else if (q.level().dimension() == Instances.DUNGEON) Instances.leave(q);
        } finally { MOVING.remove(q.getUUID()); }
    }

    private static void clearItems(ServerLevel l, Match m) {
        if (l == null) return;
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, m.slot.box(), x -> x instanceof ItemEntity || x instanceof AbstractArrow
                || x instanceof net.minecraft.world.entity.projectile.ThrowableProjectile)) e.discard();
    }

    private static void forfeit(ServerPlayer p) {
        Match m = IN.get(p.getUUID());
        if (m == null) { Msg.sys(p, "Du bist in keinem Duell."); return; }
        finish(p.level().getServer(), m, m.other(p.getUUID()), p.getGameProfile().name() + " gibt auf", false);
    }

    // ---------------------------------------------------------------- Zuschauen

    static void watch(ServerPlayer p, ServerPlayer target) {
        Match m = IN.get(target.getUUID());
        if (m == null) { Msg.sys(p, target.getGameProfile().name() + " kämpft gerade nicht."); return; }
        if (IN.containsKey(p.getUUID())) return;
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { Msg.sys(p, "Erst das Gate verlassen."); return; }
        ServerLevel l = Instances.level(p.level().getServer());
        if (l == null) return;
        unwatch(p, false);
        WATCH.put(p.getUUID(), m);
        m.watchers.add(p.getUUID());
        p.closeContainer();
        MOVING.add(p.getUUID());
        try { Instances.enter(p, l, m.slot.stand(), 0f); } finally { MOVING.remove(p.getUUID()); }
        Msg.sys(p, Msg.sys("Du schaust zu. ").append(link("[Verlassen]", "/duel verlassen", ChatFormatting.RED)));
    }

    static void unwatch(ServerPlayer p, boolean say) {
        Match m = WATCH.remove(p.getUUID());
        if (m == null) { if (say) Msg.sys(p, "Du schaust gerade nirgends zu."); return; }
        m.watchers.remove(p.getUUID());
        if (p.level().dimension() == Instances.DUNGEON && !PvpLobby.inside(p)) {
            MOVING.add(p.getUUID());
            try { Instances.leave(p); } finally { MOVING.remove(p.getUUID()); }
        }
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        if (Tasks.tick % 20 == 0) matchQueue(s);
        if (Tasks.tick % 20 == 0) INVITES.values().removeIf(i -> {
            if (i.until >= Tasks.tick) return false;
            ServerPlayer f = s.getPlayerList().getPlayer(i.from);
            if (f != null) { Msg.sys(f, "Deine Herausforderung ist abgelaufen."); Tasks.later(1, () -> refundStake(f)); }
            return true;
        });
        if (MATCHES.isEmpty()) return;
        for (Match m : new ArrayList<>(MATCHES)) {
            long t = Tasks.tick - m.at;
            switch (m.state) {
                case 0 -> {
                    for (int side = -1; side <= 1; side += 2) {
                        ServerPlayer q = s.getPlayerList().getPlayer(side < 0 ? m.a : m.b);
                        if (q == null) continue;
                        Vec3 sp = m.slot.spawn(side);
                        if (q.position().distanceToSqr(sp) > 1.2) q.teleportTo((ServerLevel) q.level(), sp.x, sp.y, sp.z, Set.of(), m.slot.yaw(side), 0f, true);
                        if (t % 20 == 0 && t < COUNT) Msg.title(q, Msg.t(String.valueOf((COUNT - t) / 20), ChatFormatting.RED, ChatFormatting.BOLD), Msg.t("", ChatFormatting.WHITE), 0, 22, 0);
                    }
                    if (t % 20 == 0 && t < COUNT) for (ServerPlayer q : people(s, m)) Msg.privateSound(q, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8f, 1.2f);
                    if (t >= COUNT) {
                        m.state = 1;
                        m.at = Tasks.tick;
                        for (ServerPlayer q : people(s, m)) {
                            Msg.title(q, Msg.t("KAMPF", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Jeder Klick trifft voll", ChatFormatting.GRAY), 0, 20, 10);
                            Msg.privateSound(q, SoundEvents.RAID_HORN.value(), 0.5f, 1.4f);
                        }
                    }
                }
                case 1 -> {
                    for (UUID id : List.of(m.a, m.b)) {
                        ServerPlayer q = s.getPlayerList().getPlayer(id);
                        if (q == null) continue;
                        if (q.level().dimension() != Instances.DUNGEON || !m.slot.inFight(q.position())) { roundLost(s, m, id); break; }
                    }
                    if (m.state == 1 && t >= ROUND_MAX) {
                        // Zeit um: wer mehr Leben (Anteil) hat, gewinnt die Runde
                        ServerPlayer a = s.getPlayerList().getPlayer(m.a), b = s.getPlayerList().getPlayer(m.b);
                        float fa = a == null ? 0 : a.getHealth() / a.getMaxHealth(), fb = b == null ? 0 : b.getHealth() / b.getMaxHealth();
                        if (Math.abs(fa - fb) < 0.01f) finish(s, m, null, "Zeit um", false);
                        else roundLost(s, m, fa < fb ? m.a : m.b);
                    }
                    if (m.state == 1 && t % 20 == 0) {
                        long left = (ROUND_MAX - t) / 20;
                        for (ServerPlayer q : people(s, m)) Msg.actionbar(q, Msg.t(m.winsA + " : " + m.winsB + "   " + left / 60 + ":" + String.format("%02d", left % 60), ChatFormatting.GOLD));
                    }
                }
                case 2 -> { if (t >= BETWEEN) round(s, m); }
                default -> {}
            }
        }
        // Zuschauer, die die Tribuene verlassen
        if (Tasks.tick % 20 == 0) for (Iterator<Map.Entry<UUID, Match>> it = WATCH.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer q = s.getPlayerList().getPlayer(e.getKey());
            if (q == null || q.level().dimension() != Instances.DUNGEON || !e.getValue().slot.box().contains(q.position())) {
                it.remove();
                e.getValue().watchers.remove(e.getKey());
            } else if (e.getValue().slot.inFight(q.position())) {
                Vec3 st = e.getValue().slot.stand();
                q.teleportTo((ServerLevel) q.level(), st.x, st.y, st.z, Set.of(), 0f, 0f, true);
            }
        }
    }

    private static void matchQueue(MinecraftServer s) {
        QUEUE.removeIf(id -> s.getPlayerList().getPlayer(id) == null || IN.containsKey(id));
        while (QUEUE.size() >= 2) {
            ServerPlayer a = s.getPlayerList().getPlayer(QUEUE.remove(0)), b = s.getPlayerList().getPlayer(QUEUE.remove(0));
            if (a == null || b == null) continue;
            String why = start(a, b, new Rules(), true);
            if (why != null) { Msg.sys(a, Msg.t(why, ChatFormatting.RED)); Msg.sys(b, Msg.t(why, ChatFormatting.RED)); }
        }
    }

    // ---------------------------------------------------------------- Rangliste

    record Row(String name, int elo, int wins, int losses) {}

    /** Wer schon gekaempft hat; einmal aus den Spielerdateien gelesen, danach nach jedem Duell nachgefuehrt. */
    private static Map<UUID, Row> BOARD;

    private static void board(UUID id, PlayerData d) {
        if (BOARD == null) return;
        BOARD.put(id, new Row(d.name == null || d.name.isEmpty() ? "?" : d.name, d.duelElo, d.duelWins, d.duelLosses));
    }

    static List<Row> ranking(MinecraftServer s) {
        if (BOARD == null) {
            BOARD = new HashMap<>();
            for (UUID id : Store.savedIds()) {
                PlayerData d = Store.peek(id);
                if (d.duelWins + d.duelLosses > 0) board(id, d);
            }
        }
        List<Row> l = new ArrayList<>(BOARD.values());
        l.sort((x, y) -> y.elo - x.elo);
        return l;
    }

    private static void top(ServerPlayer p) {
        List<Row> l = ranking(p.level().getServer());
        Msg.sys(p, Msg.t("Duell-Rangliste", ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (l.isEmpty()) { Msg.sys(p, "Noch hat niemand gekämpft."); return; }
        for (int i = 0; i < Math.min(10, l.size()); i++) {
            Row r = l.get(i);
            Msg.sys(p, Msg.t((i + 1) + ". " + r.name + "   " + r.elo + "   (" + r.wins + " Siege, " + r.losses + " Niederlagen)", i == 0 ? ChatFormatting.GOLD : i < 3 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
    }

    public static boolean fighting(ServerPlayer p) { return IN.containsKey(p.getUUID()); }

    /** Fuer Tests und Admin: laufendes Duell des Spielers oder null. */
    static Match match(ServerPlayer p) { return IN.get(p.getUUID()); }
}
