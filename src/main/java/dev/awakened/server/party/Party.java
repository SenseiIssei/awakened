package dev.awakened.server.party;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.AdminGate;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.dungeon.Gate;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.i18n.Lang;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Holder;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gruppen (Party): gruenden, einladen, beitreten, zusammen ins Gate.
 * Nur im Speicher, wer sich abmeldet, verlaesst die Gruppe. Awakened Client
 * zeigt die anderen Mitglieder oben links (Leben, Hunger), gesendet wird nur
 * bei Aenderung und nur an Mitglieder.
 */
public final class Party {
    private Party() {}

    public static final Identifier ID = Identifier.fromNamespaceAndPath(Awakened.ID, "party");
    static final int MAX = 5;
    private static final long INVITE_TICKS = 20L * 120;

    static final class Group {
        UUID leader;
        final LinkedHashSet<UUID> members = new LinkedHashSet<>();
    }

    private record Invite(Group group, UUID from, long until) {}

    private static final Map<UUID, Group> OF = new HashMap<>();
    private static final Map<UUID, Invite> INVITES = new HashMap<>();
    /** Beitrittswunsch: wer -> Gruppe, bis wann. */
    private static final Map<UUID, Invite> REQUESTS = new HashMap<>();
    /** Gate aus dem Gate-Menue. */
    private static final Map<UUID, Long> MENU_GATE = new HashMap<>();
    /** Zuletzt gesendete Anzeige je Spieler (Hash), nur bei Aenderung senden. */
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(PartyPayload.TYPE, PartyPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            for (String lit : new String[]{"party", "gruppe"}) d.register(tree(lit));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            UUID id = h.player.getUUID();
            leave(s, id, true);
            INVITES.remove(id);
            REQUESTS.remove(id);
            MENU_GATE.remove(id);
            SENT.remove(id);
        });
        Tasks.repeat(10, 10, s -> { hud(s); return true; });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tree(String lit) {
        return Commands.literal(lit)
                .executes(c -> run(c.getSource(), Party::menu))
                .then(Commands.literal("gruenden").executes(c -> run(c.getSource(), p -> { create(p); menu(p); })))
                .then(Commands.literal("einladen").executes(c -> run(c.getSource(), Party::inviteList))
                        .then(Commands.argument("spieler", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                                .executes(c -> run(c.getSource(), p -> invite(p, StringArgumentType.getString(c, "spieler"))))))
                .then(Commands.literal("annehmen").executes(c -> run(c.getSource(), Party::accept)))
                .then(Commands.literal("ablehnen").executes(c -> run(c.getSource(), Party::decline)))
                .then(Commands.literal("beitreten").executes(c -> run(c.getSource(), Party::joinList))
                        .then(Commands.argument("spieler", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                                .executes(c -> run(c.getSource(), p -> request(p, StringArgumentType.getString(c, "spieler"))))))
                .then(Commands.literal("aufnehmen").then(Commands.argument("spieler", StringArgumentType.word())
                        .executes(c -> run(c.getSource(), p -> admit(p, StringArgumentType.getString(c, "spieler"))))))
                .then(Commands.literal("verlassen").executes(c -> run(c.getSource(), p -> leave(p.level().getServer(), p.getUUID(), false))))
                .then(Commands.literal("entfernen").executes(c -> run(c.getSource(), Party::kickList))
                        .then(Commands.argument("spieler", StringArgumentType.word()).executes(c -> run(c.getSource(), p -> kick(p, StringArgumentType.getString(c, "spieler"))))))
                .then(Commands.literal("leiter").then(Commands.argument("spieler", StringArgumentType.word()).executes(c -> run(c.getSource(), p -> lead(p, StringArgumentType.getString(c, "spieler"))))))
                .then(Commands.literal("mit").executes(c -> run(c.getSource(), Party::follow)))
                .then(Commands.literal("lobby").executes(c -> run(c.getSource(), p -> click(p, "lobby"))));
    }

    private static int run(CommandSourceStack src, java.util.function.Consumer<ServerPlayer> f) {
        ServerPlayer p = src.getPlayer();
        if (p != null) f.accept(p);
        return 1;
    }

    // ------------------------------------------------------------------ Gruppe

    /** Dieser Spieler und alle seine Gruppenmitglieder, die gerade online sind. */
    public static java.util.List<ServerPlayer> online(ServerPlayer p) {
        Group g = OF.get(p.getUUID());
        java.util.List<ServerPlayer> out = new java.util.ArrayList<>();
        out.add(p);
        if (g == null) return out;
        for (UUID id : g.members) {
            ServerPlayer q = p.level().getServer().getPlayerList().getPlayer(id);
            if (q != null && q != p) out.add(q);
        }
        return out;
    }

    private static Group create(ServerPlayer p) {
        Group g = OF.get(p.getUUID());
        if (g != null) return g;
        g = new Group();
        g.leader = p.getUUID();
        g.members.add(p.getUUID());
        OF.put(p.getUUID(), g);
        Msg.sys(p, Msg.t(tr(p, "Gruppe gegründet. Lade jemanden ein: ", "Group created. Invite someone: "), ChatFormatting.GREEN).append(link(p, "[" + tr(p, "Einladen", "Invite") + "]", "/party einladen", ChatFormatting.AQUA)));
        return g;
    }

    private static void invite(ServerPlayer p, String name) {
        MinecraftServer s = p.level().getServer();
        ServerPlayer t = s.getPlayerList().getPlayerByName(name);
        if (t == null || t == p) { Msg.sys(p, Msg.t(tr(p, "Spieler nicht gefunden.", "Player not found."), ChatFormatting.RED)); return; }
        Group g = create(p);
        if (g.members.size() >= MAX) { Msg.sys(p, Msg.t(tr(p, "Die Gruppe ist voll (" + MAX + ").", "The group is full (" + MAX + ")."), ChatFormatting.RED)); return; }
        if (g.members.contains(t.getUUID())) { Msg.sys(p, tr(p, name + " ist schon in deiner Gruppe.", name + " is already in your group.")); return; }
        INVITES.put(t.getUUID(), new Invite(g, p.getUUID(), Tasks.tick + INVITE_TICKS));
        String from = p.getGameProfile().name();
        Msg.sys(t, Msg.t(tr(t, from + " lädt dich in die Gruppe ein. ", from + " invites you to the group. "), ChatFormatting.AQUA)
                .append(link(t, "[" + tr(t, "Annehmen", "Accept") + "]", "/party annehmen", ChatFormatting.GREEN)).append(" ")
                .append(link(t, "[" + tr(t, "Ablehnen", "Decline") + "]", "/party ablehnen", ChatFormatting.RED)));
        Msg.privateSound(t, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.6f);
        Msg.sys(p, tr(p, "Einladung an " + name + " geschickt.", "Invite sent to " + name + "."));
    }

    private static void accept(ServerPlayer p) {
        Invite i = INVITES.remove(p.getUUID());
        if (i == null || i.until < Tasks.tick || i.group.members.isEmpty()) { Msg.sys(p, Msg.t(tr(p, "Keine offene Einladung.", "No open invite."), ChatFormatting.RED)); return; }
        join(p, i.group);
        if (lobbyGate(p) != null) back(p);
    }

    private static void decline(ServerPlayer p) {
        Invite i = INVITES.remove(p.getUUID());
        if (i == null) return;
        ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(i.from);
        if (from != null) Msg.sys(from, tr(from, p.getGameProfile().name() + " hat abgelehnt.", p.getGameProfile().name() + " declined."));
        Msg.sys(p, tr(p, "Einladung abgelehnt.", "Invite declined."));
    }

    private static void join(ServerPlayer p, Group g) {
        if (g.members.size() >= MAX) { Msg.sys(p, Msg.t(tr(p, "Die Gruppe ist voll.", "The group is full."), ChatFormatting.RED)); return; }
        leave(p.level().getServer(), p.getUUID(), false);
        g.members.add(p.getUUID());
        OF.put(p.getUUID(), g);
        tell(p.level().getServer(), g, "%s ist der Gruppe beigetreten.", "%s joined the group.", p.getGameProfile().name(), ChatFormatting.GREEN);
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.8f);
        Gate gate = gateOfGroup(p);
        if (gate != null) Msg.sys(p, Msg.t(tr(p, "Deine Gruppe ist in einem Gate. ", "Your group is in a gate. "), ChatFormatting.GRAY).append(link(p, "[" + tr(p, "Mitkommen", "Follow") + "]", "/party mit", ChatFormatting.GOLD)));
        else {
            Gate wait = waitingGate(p.level().getServer(), g, p.getUUID());
            if (wait != null && lobbyGate(p) != wait) Msg.sys(p, Msg.t(tr(p, "Deine Gruppe wartet an " + wait.label() + " (" + (int) wait.x + " " + (int) wait.y + " " + (int) wait.z + "). Geh hin, die Lobby öffnet sich von selbst.",
                    "Your group is waiting at " + wait.label() + " (" + (int) wait.x + " " + (int) wait.y + " " + (int) wait.z + "). Walk there, the lobby opens by itself."), ChatFormatting.AQUA));
        }
        refreshLobby(p.level().getServer(), g, p.getUUID());
    }

    // ------------------------------------------------------------------ Gate-Lobby

    /** Wer gerade die Gate-Lobby offen hat (wird bei Gruppenwechseln neu gezeichnet). */
    private static final Set<UUID> IN_LOBBY = new HashSet<>();

    /** Das Gate, an dessen Lobby dieser Spieler steht (nah genug, nicht drin), sonst null. */
    private static Gate lobbyGate(ServerPlayer p) {
        Long id = MENU_GATE.get(p.getUUID());
        Gate g = id == null ? null : Dungeons.byId(id);
        if (g == null || g.closing || Dungeons.gateOf(p) != null) return null;
        if (!p.level().dimension().identifier().toString().equals(g.dim) || p.position().distanceToSqr(g.x, g.y, g.z) > 10 * 10) return null;
        return g;
    }

    /** Ein Gate, an dem ein anderes Gruppenmitglied in der Lobby wartet. */
    private static Gate waitingGate(MinecraftServer s, Group g, UUID except) {
        for (UUID m : g.members) {
            if (m.equals(except)) continue;
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            Gate gate = q == null ? null : lobbyGate(q);
            if (gate != null) return gate;
        }
        return null;
    }

    /** Lobby bei allen anderen Mitgliedern neu zeichnen, die sie gerade offen haben. */
    private static void refreshLobby(MinecraftServer s, Group g, UUID except) {
        if (g == null) return;
        for (UUID m : new ArrayList<>(g.members)) {
            if (m.equals(except) || !IN_LOBBY.contains(m)) continue;
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            Gate gate = q == null ? null : lobbyGate(q);
            if (gate != null) gateMenu(q, gate);
            else IN_LOBBY.remove(m);
        }
    }

    /** Beitrittswunsch an den Anfuehrer der Gruppe dieses Spielers. */
    private static void request(ServerPlayer p, String name) {
        MinecraftServer s = p.level().getServer();
        ServerPlayer t = s.getPlayerList().getPlayerByName(name);
        Group g = t == null ? null : OF.get(t.getUUID());
        if (g == null) { Msg.sys(p, Msg.t(tr(p, name + " ist in keiner Gruppe. Bitte um eine Einladung.", name + " is not in a group. Ask for an invite."), ChatFormatting.RED)); return; }
        if (g.members.contains(p.getUUID())) return;
        ServerPlayer lead = s.getPlayerList().getPlayer(g.leader);
        if (lead == null) return;
        REQUESTS.put(p.getUUID(), new Invite(g, p.getUUID(), Tasks.tick + INVITE_TICKS));
        String who = p.getGameProfile().name();
        Msg.sys(lead, Msg.t(tr(lead, who + " möchte deiner Gruppe beitreten. ", who + " wants to join your group. "), ChatFormatting.AQUA)
                .append(link(lead, "[" + tr(lead, "Aufnehmen", "Admit") + "]", "/party aufnehmen " + who, ChatFormatting.GREEN)));
        Msg.privateSound(lead, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.6f);
        Msg.sys(p, tr(p, "Anfrage an " + lead.getGameProfile().name() + " geschickt.", "Request sent to " + lead.getGameProfile().name() + "."));
    }

    private static void admit(ServerPlayer p, String name) {
        ServerPlayer t = p.level().getServer().getPlayerList().getPlayerByName(name);
        Group g = OF.get(p.getUUID());
        Invite r = t == null ? null : REQUESTS.get(t.getUUID());
        if (t == null || g == null || r == null || r.group != g || r.until < Tasks.tick) { Msg.sys(p, Msg.t(tr(p, "Keine offene Anfrage von " + name + ".", "No open request from " + name + "."), ChatFormatting.RED)); return; }
        if (!g.leader.equals(p.getUUID())) { Msg.sys(p, tr(p, "Nur der Anführer nimmt auf.", "Only the leader can admit.")); return; }
        REQUESTS.remove(t.getUUID());
        join(t, g);
    }

    /** Gruppe verlassen; quiet = beim Abmelden. */
    private static void leave(MinecraftServer s, UUID id, boolean quiet) {
        Group g = OF.remove(id);
        if (g == null) return;
        g.members.remove(id);
        ServerPlayer me = s.getPlayerList().getPlayer(id);
        if (me != null) { clearHud(me); if (!quiet) Msg.sys(me, tr(me, "Du hast die Gruppe verlassen.", "You left the group.")); }
        String name = me != null ? me.getGameProfile().name() : "?";
        if (g.members.size() <= 1) {
            for (UUID m : g.members) {
                OF.remove(m);
                ServerPlayer q = s.getPlayerList().getPlayer(m);
                if (q != null) {
                    clearHud(q);
                    Msg.sys(q, tr(q, "Die Gruppe hat sich aufgelöst.", "The group has disbanded."));
                    Gate gate = IN_LOBBY.contains(m) ? lobbyGate(q) : null;
                    if (gate != null) gateMenu(q, gate);
                }
            }
            g.members.clear();
            return;
        }
        if (g.leader.equals(id)) g.leader = g.members.iterator().next();
        ServerPlayer lead = s.getPlayerList().getPlayer(g.leader);
        tell(s, g, "%s hat die Gruppe verlassen.", "%s left the group.", name, ChatFormatting.GRAY);
        if (lead != null && g.leader != id) Msg.actionbar(lead, Msg.t(tr(lead, "Du führst die Gruppe.", "You lead the group."), ChatFormatting.GOLD));
        refreshLobby(s, g, id);
    }

    private static void kick(ServerPlayer p, String name) {
        Group g = OF.get(p.getUUID());
        if (g == null || !g.leader.equals(p.getUUID())) { Msg.sys(p, tr(p, "Nur der Anführer kann entfernen.", "Only the leader can remove members.")); return; }
        UUID t = byName(p.level().getServer(), g, name);
        if (t == null || t.equals(p.getUUID())) return;
        ServerPlayer q = p.level().getServer().getPlayerList().getPlayer(t);
        if (q != null) Msg.sys(q, Msg.t(tr(q, "Du wurdest aus der Gruppe entfernt.", "You were removed from the group."), ChatFormatting.RED));
        leave(p.level().getServer(), t, true);
    }

    private static void lead(ServerPlayer p, String name) {
        Group g = OF.get(p.getUUID());
        if (g == null || !g.leader.equals(p.getUUID())) return;
        UUID t = byName(p.level().getServer(), g, name);
        if (t == null) return;
        g.leader = t;
        tell(p.level().getServer(), g, "%s führt jetzt die Gruppe.", "%s now leads the group.", name, ChatFormatting.GOLD);
    }

    private static UUID byName(MinecraftServer s, Group g, String name) {
        for (UUID m : g.members) {
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            if (q != null && q.getGameProfile().name().equalsIgnoreCase(name)) return m;
        }
        return null;
    }

    private static Gate gateOfGroup(ServerPlayer p) {
        Group g = OF.get(p.getUUID());
        if (g == null) return null;
        MinecraftServer s = p.level().getServer();
        for (UUID m : g.members) {
            if (m.equals(p.getUUID())) continue;
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            Gate gate = q == null ? null : Dungeons.gateOf(q);
            if (gate != null && !gate.tutorial) return gate;
        }
        return null;
    }

    /** Der Gruppe ins Gate folgen (von ueberall in der Oberwelt). */
    private static void follow(ServerPlayer p) {
        Gate gate = gateOfGroup(p);
        if (gate == null) { Msg.sys(p, tr(p, "Niemand aus deiner Gruppe ist gerade in einem Gate.", "Nobody in your group is in a gate right now.")); return; }
        if (Dungeons.gateOf(p) != null) { Msg.sys(p, tr(p, "Du bist schon in einem Gate.", "You are already in a gate.")); return; }
        if (p.level().dimension() != Level.OVERWORLD) { Msg.sys(p, tr(p, "Folgen geht nur aus der Oberwelt.", "You can only follow from the overworld.")); return; }
        if (!p.isCreative() && gate.locked(p.getUUID())) { Msg.sys(p, Msg.t(tr(p, "Dein Versuch in diesem Gate ist vorbei.", "Your attempt in this gate is over."), ChatFormatting.RED)); return; }
        Dungeons.enter(p, gate, true);
    }

    private static void tell(MinecraftServer s, Group g, String de, String en, String name, ChatFormatting c) {
        for (UUID m : g.members) {
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            if (q != null) Msg.sys(q, Msg.t(String.format(Lang.english(q) ? en : de, name), c));
        }
    }

    // ------------------------------------------------------------------ Gate-Menue

    /** Beim Hineinlaufen: allein, mit Gruppe, einladen, beitreten. Zeigt den Gear Score (rot, wenn zu wenig). */
    public static void gateMenu(ServerPlayer p, Gate gate) {
        MENU_GATE.put(p.getUUID(), gate.id);
        boolean en = Lang.english(p);
        int need = GearScore.need(gate.rank()), have = GearScore.of(p);
        boolean weak = have < need;
        List<DialogBody> b = new ArrayList<>();
        b.add(line(en ? dev.awakened.server.i18n.Translator.tr(gate.label()) : gate.label(), ChatFormatting.WHITE, true));
        if (weak) {
            b.add(line((en ? "Gear Score needed: " : "Benötigter Gear Score: ") + need + "   " + (en ? "Yours: " : "Deiner: ") + have, ChatFormatting.RED, true));
            b.add(line(en ? "Too weak for this gate. You may still enter, at your own risk." : "Zu schwach für dieses Gate. Betreten geht trotzdem, auf eigene Gefahr.", ChatFormatting.RED, false));
            int pct = (int) Math.round((dev.awakened.server.dungeon.Difficulty.weak(dev.awakened.server.dungeon.Difficulty.gap(List.of(p), need)) - 1) * 100);
            if (pct > 0) b.add(line(en ? "Enemies get +" + pct + "% health and damage until your Gear Score is high enough." : "Gegner haben +" + pct + " % Leben und Schaden, bis dein Gear Score reicht.", ChatFormatting.RED, false));
        } else b.add(line("Gear Score: " + have + " / " + need + "  ✔", ChatFormatting.GREEN, false));
        long min = Math.max(0, gate.ticksLeft / 1200);
        String tries = Cfg.I.gates.oneTry ? (en ? "Lives: " : "Leben: ") + Math.max(0, gate.livesLeft(p.getUUID())) + "   " : "";
        b.add(line(tries + (en ? "Time left: " : "Zeit übrig: ") + min + " min", ChatFormatting.GRAY, false));
        List<String> inside = AdminGate.names(gate);
        if (!inside.isEmpty()) b.add(line((en ? "Inside: " : "Drin: ") + String.join(", ", inside), ChatFormatting.GRAY, false));
        Group g = OF.get(p.getUUID());
        if (g == null) b.add(line(en ? "You are not in a group." : "Du bist in keiner Gruppe.", ChatFormatting.AQUA, false));
        else {
            b.add(line((en ? "Lobby " : "Lobby ") + g.members.size() + "/" + MAX, ChatFormatting.AQUA, true));
            MinecraftServer s = p.level().getServer();
            for (UUID m : g.members) {
                ServerPlayer q = s.getPlayerList().getPlayer(m);
                if (q == null) continue;
                boolean here = q == p || lobbyGate(q) == gate;
                String st = (m.equals(g.leader) ? "★ " : "• ") + q.getGameProfile().name() + "   "
                        + (Dungeons.gateOf(q) != null ? (en ? "in a gate" : "im Gate") : here ? (en ? "ready at the gate ✔" : "am Gate bereit ✔") : (en ? "on the way" : "unterwegs"));
                b.add(line(st, here ? ChatFormatting.GREEN : ChatFormatting.GRAY, false));
            }
            b.add(line(en ? "This lobby stays open. Invited players appear here as soon as they accept." : "Die Lobby bleibt offen. Eingeladene erscheinen hier, sobald sie annehmen.", ChatFormatting.DARK_GRAY, false));
        }

        List<ActionButton> bs = new ArrayList<>();
        bs.add(button(weak ? (en ? "Enter alone anyway" : "Trotzdem allein") : (en ? "Enter alone" : "Allein betreten"), weak ? ChatFormatting.RED : ChatFormatting.GREEN, "solo"));
        if (g != null && g.members.size() > 1) bs.add(button(en ? "Enter with group" : "Mit Gruppe betreten", weak ? ChatFormatting.RED : ChatFormatting.GREEN, "group"));
        bs.add(button(g == null ? (en ? "Create group" : "Gruppe gründen") : (en ? "Invite players" : "Spieler einladen"), ChatFormatting.AQUA, "invite"));
        Invite i = INVITES.get(p.getUUID());
        if (i != null && i.until >= Tasks.tick) bs.add(button((en ? "Accept invite: " : "Einladung annehmen: ") + nameOf(p.level().getServer(), i.from), ChatFormatting.GOLD, "acc"));
        if (g == null) bs.add(button(en ? "Join a group" : "Gruppe beitreten", ChatFormatting.YELLOW, "joinlist"));
        else bs.add(button(en ? "Refresh" : "Aktualisieren", ChatFormatting.GRAY, "back"));
        open(p, en ? "Gate" : "Gate", b, bs, en ? "Not now" : "Nicht jetzt");
        IN_LOBBY.add(p.getUUID());
    }

    private static Gate menuGate(ServerPlayer p) {
        Long id = MENU_GATE.get(p.getUUID());
        Gate g = id == null ? null : Dungeons.byId(id);
        if (g == null || g.closing) { Msg.sys(p, tr(p, "Das Gate ist nicht mehr da.", "The gate is gone.")); return null; }
        if (!p.level().dimension().identifier().toString().equals(g.dim) || p.position().distanceToSqr(g.x, g.y, g.z) > 10 * 10) {
            Msg.sys(p, tr(p, "Geh wieder zum Gate.", "Walk back to the gate."));
            return null;
        }
        return g;
    }

    private static void enterFromMenu(ServerPlayer p, boolean group) {
        Gate gate = menuGate(p);
        if (gate == null) return;
        MENU_GATE.remove(p.getUUID());
        IN_LOBBY.remove(p.getUUID());
        Dungeons.enter(p, gate, true);
        if (!group || Dungeons.gateOf(p) != gate) return;
        Group g = OF.get(p.getUUID());
        if (g == null) return;
        MinecraftServer s = p.level().getServer();
        String who = p.getGameProfile().name();
        for (UUID m : new ArrayList<>(g.members)) {
            ServerPlayer q = s.getPlayerList().getPlayer(m);
            if (q == null || q == p || Dungeons.gateOf(q) != null) continue;
            // Wer in der Lobby am selben Gate steht, kommt direkt mit
            if (lobbyGate(q) == gate && (q.isCreative() || !gate.locked(q.getUUID()))) {
                MENU_GATE.remove(q.getUUID());
                IN_LOBBY.remove(q.getUUID());
                q.connection.send(net.minecraft.network.protocol.common.ClientboundClearDialogPacket.INSTANCE);
                Dungeons.enter(q, gate, true);
                if (Dungeons.gateOf(q) == gate) continue;
            }
            Msg.sys(q, Msg.t(tr(q, who + " geht in " + gate.label() + ". ", who + " enters " + gate.label() + ". "), ChatFormatting.AQUA)
                    .append(link(q, "[" + tr(q, "Mitkommen", "Follow") + "]", "/party mit", ChatFormatting.GOLD)));
            Msg.privateSound(q, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.2f);
        }
    }

    // ------------------------------------------------------------------ Menues

    private static void menu(ServerPlayer p) {
        boolean en = Lang.english(p);
        MinecraftServer s = p.level().getServer();
        Group g = OF.get(p.getUUID());
        List<DialogBody> b = new ArrayList<>();
        List<ActionButton> bs = new ArrayList<>();
        if (g == null) {
            b.add(line(en ? "You are not in a group." : "Du bist in keiner Gruppe.", ChatFormatting.WHITE, true));
            b.add(line(en ? "Groups go into gates together and see each other's health at the top left (Awakened Client)."
                    : "Gruppen gehen zusammen in Gates und sehen oben links Leben und Hunger der anderen (Awakened Client).", ChatFormatting.GRAY, false));
            bs.add(button(en ? "Create group" : "Gruppe gründen", ChatFormatting.GREEN, "create"));
            Invite i = INVITES.get(p.getUUID());
            if (i != null && i.until >= Tasks.tick) {
                bs.add(button((en ? "Accept: " : "Annehmen: ") + nameOf(s, i.from), ChatFormatting.GOLD, "acc"));
                bs.add(button(en ? "Decline invite" : "Einladung ablehnen", ChatFormatting.RED, "dec"));
            }
            bs.add(button(en ? "Join a group" : "Gruppe beitreten", ChatFormatting.YELLOW, "joinlist"));
        } else {
            b.add(line((en ? "Your group " : "Deine Gruppe ") + g.members.size() + "/" + MAX, ChatFormatting.WHITE, true));
            for (UUID m : g.members) {
                ServerPlayer q = s.getPlayerList().getPlayer(m);
                if (q == null) continue;
                String st = (m.equals(g.leader) ? "★ " : "• ") + q.getGameProfile().name() + "   ❤ " + Math.round(q.getHealth()) + "/" + Math.round(q.getMaxHealth())
                        + "   " + (en ? "Food " : "Hunger ") + q.getFoodData().getFoodLevel() + "/20" + (Dungeons.gateOf(q) != null ? (en ? "   in a gate" : "   im Gate") : "");
                b.add(line(st, m.equals(g.leader) ? ChatFormatting.GOLD : ChatFormatting.GRAY, false));
            }
            bs.add(button(en ? "Invite players" : "Spieler einladen", ChatFormatting.AQUA, "invite"));
            if (gateOfGroup(p) != null && Dungeons.gateOf(p) == null) bs.add(button(en ? "Follow into the gate" : "Ins Gate folgen", ChatFormatting.GOLD, "follow"));
            if (g.leader.equals(p.getUUID()) && g.members.size() > 1) bs.add(button(en ? "Remove member" : "Mitglied entfernen", ChatFormatting.RED, "kicklist"));
            bs.add(button(en ? "Leave group" : "Gruppe verlassen", ChatFormatting.RED, "leave"));
        }
        open(p, en ? "Group" : "Gruppe", b, bs, en ? "Close" : "Schließen");
    }

    private static void inviteList(ServerPlayer p) {
        boolean en = Lang.english(p);
        Group g = OF.get(p.getUUID());
        List<ActionButton> bs = new ArrayList<>();
        List<ServerPlayer> all = new ArrayList<>(p.level().getServer().getPlayerList().getPlayers());
        all.sort(Comparator.comparingDouble(q -> q.level() == p.level() ? q.distanceToSqr(p) : 1e12));
        for (ServerPlayer q : all) {
            if (q == p || (g != null && g.members.contains(q.getUUID())) || bs.size() >= 16) continue;
            bs.add(button(q.getGameProfile().name(), ChatFormatting.AQUA, "inv:" + q.getGameProfile().name()));
        }
        List<DialogBody> b = List.of(line(bs.isEmpty() ? (en ? "Nobody else is online." : "Sonst ist niemand online.") : (en ? "Who do you want to invite?" : "Wen möchtest du einladen?"), ChatFormatting.WHITE, false));
        open(p, en ? "Invite" : "Einladen", b, bs, en ? "Back" : "Zurück");
    }

    private static void joinList(ServerPlayer p) {
        boolean en = Lang.english(p);
        Set<Group> seen = new HashSet<>();
        List<ActionButton> bs = new ArrayList<>();
        MinecraftServer s = p.level().getServer();
        for (ServerPlayer q : s.getPlayerList().getPlayers()) {
            Group g = OF.get(q.getUUID());
            if (g == null || g.members.contains(p.getUUID()) || !seen.add(g) || bs.size() >= 12) continue;
            bs.add(button(names(s, g) + " (" + g.members.size() + "/" + MAX + ")", ChatFormatting.YELLOW, "req:" + nameOf(s, g.leader)));
        }
        List<DialogBody> b = List.of(line(bs.isEmpty() ? (en ? "No groups right now. Create one or ask for an invite." : "Gerade gibt es keine Gruppe. Gründe eine oder frag nach einer Einladung.")
                : (en ? "Ask to join. The leader decides." : "Frag nach Beitritt. Der Anführer entscheidet."), ChatFormatting.WHITE, false));
        open(p, en ? "Join" : "Beitreten", b, bs, en ? "Back" : "Zurück");
    }

    private static void kickList(ServerPlayer p) {
        Group g = OF.get(p.getUUID());
        if (g == null || !g.leader.equals(p.getUUID())) return;
        boolean en = Lang.english(p);
        List<ActionButton> bs = new ArrayList<>();
        for (UUID m : g.members) if (!m.equals(p.getUUID())) bs.add(button(nameOf(p.level().getServer(), m), ChatFormatting.RED, "kick:" + nameOf(p.level().getServer(), m)));
        open(p, en ? "Remove" : "Entfernen", List.of(line(en ? "Who should leave the group?" : "Wer soll die Gruppe verlassen?", ChatFormatting.WHITE, false)), bs, en ? "Back" : "Zurück");
    }

    /** Knoepfe aus den Dialogen (CustomClickMixin), auf dem Server-Thread. */
    public static void click(ServerPlayer p, String v) {
        p.level().getServer().execute(() -> {
            if (p.hasDisconnected()) return;
            switch (v) {
                case "solo" -> enterFromMenu(p, false);
                case "group" -> enterFromMenu(p, true);
                case "create" -> { create(p); inviteList(p); }
                case "invite" -> inviteList(p);
                case "acc" -> accept(p);
                case "dec" -> decline(p);
                case "joinlist" -> joinList(p);
                case "leave" -> leave(p.level().getServer(), p.getUUID(), false);
                case "kicklist" -> kickList(p);
                case "follow" -> follow(p);
                case "back" -> back(p);
                case "close" -> IN_LOBBY.remove(p.getUUID());
                case "lobby" -> { Gate gate = lobbyGate(p); if (gate != null) gateMenu(p, gate); else menu(p); }
                default -> {
                    if (v.startsWith("inv:")) { invite(p, v.substring(4)); back(p); }
                    else if (v.startsWith("req:")) request(p, v.substring(4));
                    else if (v.startsWith("kick:")) kick(p, v.substring(5));
                }
            }
        });
    }

    /** Zurueck: ins Gate-Menue, solange man noch am Gate steht, sonst ins Gruppen-Menue. */
    private static void back(ServerPlayer p) {
        Long id = MENU_GATE.get(p.getUUID());
        Gate g = id == null ? null : Dungeons.byId(id);
        if (g != null && !g.closing && p.level().dimension().identifier().toString().equals(g.dim) && p.position().distanceToSqr(g.x, g.y, g.z) < 100) gateMenu(p, g);
        else menu(p);
    }

    // ------------------------------------------------------------------ Anzeige

    private static void hud(MinecraftServer s) {
        Set<Group> done = new HashSet<>();
        for (Group g : OF.values()) {
            if (!done.add(g)) continue;
            List<ServerPlayer> on = new ArrayList<>();
            for (UUID m : g.members) { ServerPlayer q = s.getPlayerList().getPlayer(m); if (q != null) on.add(q); }
            for (ServerPlayer me : on) {
                if (!ServerPlayNetworking.canSend(me, PartyPayload.TYPE)) continue;
                List<PartyPayload.Member> l = new ArrayList<>(MAX);
                for (ServerPlayer q : on) {
                    if (q == me) continue;
                    int flags = (q.getUUID().equals(g.leader) ? 1 : 0) | (q.level() == me.level() ? 2 : 0) | (Dungeons.gateOf(q) != null ? 4 : 0);
                    l.add(new PartyPayload.Member(q.getGameProfile().name(), Math.round(q.getHealth() * 2) / 2f, q.getMaxHealth(), q.getFoodData().getFoodLevel(), Math.round(q.getAbsorptionAmount()), flags));
                }
                int h = l.hashCode();
                Integer last = SENT.put(me.getUUID(), h);
                if (last == null || last != h) ServerPlayNetworking.send(me, new PartyPayload(l));
            }
        }
    }

    private static void clearHud(ServerPlayer p) {
        if (SENT.remove(p.getUUID()) != null && ServerPlayNetworking.canSend(p, PartyPayload.TYPE)) ServerPlayNetworking.send(p, new PartyPayload(List.of()));
    }

    // ------------------------------------------------------------------ Bausteine

    private static String names(MinecraftServer s, Group g) {
        List<String> l = new ArrayList<>();
        for (UUID m : g.members) l.add((m.equals(g.leader) ? "★" : "") + nameOf(s, m));
        return String.join(", ", l);
    }

    private static String nameOf(MinecraftServer s, UUID id) {
        ServerPlayer q = s.getPlayerList().getPlayer(id);
        return q == null ? "?" : q.getGameProfile().name();
    }

    private static void open(ServerPlayer p, String title, List<DialogBody> body, List<ActionButton> bs, String exit) {
        CommonDialogData c = new CommonDialogData(Msg.t("[ " + title + " ]", ChatFormatting.AQUA, ChatFormatting.BOLD), Optional.empty(), true, false, DialogAction.CLOSE, body, List.of());
        ActionButton ex = exit.equals("Zurück") || exit.equals("Back") ? button(exit, ChatFormatting.GRAY, "back")
                : button(exit, ChatFormatting.GRAY, "close");
        if (bs.isEmpty()) bs = List.of(ex);
        IN_LOBBY.remove(p.getUUID());
        p.closeContainer();
        p.openDialog(Holder.direct(new MultiActionDialog(c, bs, Optional.of(ex), 2)));
    }

    private static DialogBody line(String s, ChatFormatting c, boolean bold) {
        return new PlainMessage(bold ? Msg.t(s, c, ChatFormatting.BOLD) : Msg.t(s, c), 320);
    }

    private static ActionButton button(String text, ChatFormatting c, String value) {
        return new ActionButton(new CommonButtonData(Msg.t(text, c, ChatFormatting.BOLD), 150), Optional.of(new StaticAction(new ClickEvent.Custom(ID, Optional.of(StringTag.valueOf(value))))));
    }

    private static MutableComponent link(ServerPlayer p, String text, String cmd, ChatFormatting c) {
        return Component.literal(text).withStyle(st -> st.withColor(c).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(cmd))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(cmd))));
    }

    private static String tr(ServerPlayer p, String de, String en) { return Lang.english(p) ? en : de; }
}
