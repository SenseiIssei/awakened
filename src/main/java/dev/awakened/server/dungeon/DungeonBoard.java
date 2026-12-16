package dev.awakened.server.dungeon;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Anzeige rechts im Dungeon: Dungeon, Rang, Schwierigkeit, Ziel, Zeit,
 * Mitspieler. Nur per Paket an den Spieler, die Server-Anzeigetafel bleibt
 * unberuehrt.
 */
final class DungeonBoard {
    private DungeonBoard() {}

    private static final Scoreboard DUMMY = new Scoreboard();
    private static final String OBJ = "fs_dungeon";
    private static final String[] GRADE = {"Sehr leicht", "Leicht", "Normal", "Fordernd", "Schwer", "Sehr schwer", "Extrem", "Albtraum", "Unmöglich"};

    private static final class Shown { long gate; final List<Component> lines = new ArrayList<>(); }
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();

    static void init() {
        Tasks.everyTick(s -> { if (Tasks.tick % 10 == 0) tick(s); });
        Hooks.dungeonBoard = p -> SHOWN.containsKey(p.getUUID());
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> SHOWN.remove(h.player.getUUID()));
    }

    private static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Instance i = p.level().dimension() == Instances.DUNGEON ? Dungeons.of(p) : null;
            if (i == null) hide(p);
            else try { show(p, i); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Dungeon-Anzeige", e); }
        }
    }

    private static Objective objective(Component title) {
        return new Objective(DUMMY, OBJ, ObjectiveCriteria.DUMMY, title, ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
    }

    private static void hide(ServerPlayer p) {
        if (SHOWN.remove(p.getUUID()) == null) return;
        p.connection.send(new ClientboundSetObjectivePacket(objective(Component.empty()), ClientboundSetObjectivePacket.METHOD_REMOVE));
        // Eine echte Anzeigetafel des Servers wieder zeigen
        Objective own = p.level().getServer().getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        if (own != null) p.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, own));
    }

    private static void show(ServerPlayer p, Instance i) {
        Shown sh = SHOWN.get(p.getUUID());
        if (sh == null || sh.gate != i.gate.id) {
            hide(p);
            Objective o = objective(Msg.t("✦ ", ChatFormatting.GRAY).append(themed(i.style.title.toUpperCase(), i, true)).append(Msg.t(" ✦", ChatFormatting.GRAY)));
            p.connection.send(new ClientboundSetObjectivePacket(o, ClientboundSetObjectivePacket.METHOD_ADD));
            p.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, o));
            sh = new Shown();
            sh.gate = i.gate.id;
            SHOWN.put(p.getUUID(), sh);
        }
        List<Component> lines = lines(p, i);
        // Andere Zeilenzahl verschiebt alle Punkte: dann alles neu
        boolean all = lines.size() != sh.lines.size();
        for (int k = lines.size(); k < sh.lines.size(); k++) p.connection.send(new ClientboundResetScorePacket("l" + k, OBJ));
        for (int k = 0; k < lines.size(); k++) {
            if (!all && lines.get(k).equals(sh.lines.get(k))) continue;
            p.connection.send(new ClientboundSetScorePacket("l" + k, OBJ, lines.size() - k, Optional.of(lines.get(k)), Optional.of(BlankFormat.INSTANCE)));
        }
        sh.lines.clear();
        sh.lines.addAll(lines);
    }

    private static MutableComponent themed(String s, Instance i, boolean bold) {
        int c = i.kind == Gate.Kind.RED ? 0xff4040 : i.theme.color;
        return Component.literal(s).withStyle(st -> st.withColor(TextColor.fromRgb(c)).withBold(bold));
    }

    private static MutableComponent row(String k, String v, ChatFormatting c) { return Msg.t(k + ": ", ChatFormatting.GRAY).append(Msg.t(v, c)); }

    private static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    static List<Component> lines(ServerPlayer p, Instance i) {
        PlayerData d = Store.get(p);
        int o = i.rank.ordinal();
        List<Component> out = new ArrayList<>();
        out.add(themed(i.gate.god > 0 ? God.def(i.gate.god).name() : i.style == Style.KAGEROU ? "Thron des Kaiserdrachen" : i.theme.title, i, true));
        out.add(Msg.t("Rang: ", ChatFormatting.GRAY).append(i.gate.god > 0 ? Msg.god(i.gate.god) : Msg.rank(i.rank)).append(Msg.t("  " + (i.gate.turnedRed ? "Versiegelt" : i.kind.title), i.kind == Gate.Kind.RED ? ChatFormatting.RED : ChatFormatting.AQUA)));
        // Rote Gates zaehlen eine Stufe haerter
        int hard = Math.min(8, o + (i.kind == Gate.Kind.RED ? 1 : 0));
        ChatFormatting hc = hard < 2 ? ChatFormatting.GREEN : hard < 4 ? ChatFormatting.YELLOW : hard < 6 ? ChatFormatting.GOLD : hard < 8 ? ChatFormatting.RED : ChatFormatting.DARK_RED;
        out.add(row("Stufe", GRADE[hard], hc));
        out.add(Msg.t("★".repeat(hard + 1), hc).append(Msg.t("★".repeat(8 - hard), ChatFormatting.DARK_GRAY)));
        int have = dev.awakened.server.gear.GearScore.of(p), need = dev.awakened.server.gear.GearScore.need(i.rank);
        out.add(row("Gear Score", have + (need > 0 ? " / " + need : ""), have >= need + 60 ? ChatFormatting.GREEN : have >= need ? ChatFormatting.YELLOW : ChatFormatting.RED));
        out.add(row("Beute bis", String.valueOf(dev.awakened.server.gear.GearScore.cap(i.rank)), ChatFormatting.LIGHT_PURPLE));
        out.add(Component.literal(" "));
        if (i.cleared && i.victory != null) {
            out.add(Msg.t("BEZWUNGEN", ChatFormatting.GREEN, ChatFormatting.BOLD));
            out.add(row("Zeit", clock(i.clearTick - i.startTick), ChatFormatting.WHITE));
            out.add(row("Beute", !i.victory.has(p.getUUID()) ? "keine" : i.victory.looted(p) ? "geöffnet" : "wartet", i.victory.looted(p) ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            out.add(row("Ausgang", i.victory.open() ? "offen" : "gleich", i.victory.open() ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            out.add(row("Gate schließt in", clock(i.clearTick + Instance.CLEAR_TICKS - Tasks.tick), ChatFormatting.RED));
        } else {
            for (String s : i.progress(p)) out.add(Msg.t("» ", ChatFormatting.DARK_GRAY).append(Msg.t(s, ChatFormatting.WHITE)));
            if (i.style != Style.TURM && i.style != Style.TRAUM && Mobs.SPECS.get(i.theme.boss) != null && i.style != Style.TEMPEL && i.style != Style.LABYRINTH) {
                out.add(row("Boss", i.style == Style.KAGEROU ? "Kagerou" : Mobs.SPECS.get(i.theme.boss).name, ChatFormatting.RED));
            }
            if (i.timeLimitTicks > 0) {
                long left = i.timeLimitTicks - (Tasks.tick - i.startTick);
                out.add(row("Restzeit", clock(left), left < 1200 ? ChatFormatting.RED : ChatFormatting.YELLOW));
            } else out.add(row("Zeit", clock(Tasks.tick - i.startTick), ChatFormatting.WHITE));
            String more = i.harder.extra(p);
            if (more != null) out.add(Msg.t("» ", ChatFormatting.DARK_GRAY).append(Msg.t(more, ChatFormatting.LIGHT_PURPLE)));
            Component boons = i.harder.line();
            if (boons != null) out.add(boons);
            if (i.maxLives() > 1) out.add(Msg.t("Leben: ", ChatFormatting.GRAY).append(Msg.t("❤".repeat(Math.max(0, i.livesLeft(p.getUUID()))), ChatFormatting.RED)).append(Msg.t("❤".repeat(Math.max(0, i.maxLives() - i.livesLeft(p.getUUID()))), ChatFormatting.DARK_GRAY)));
            Integer best = d.bestTimes.get(i.style.name() + ":" + i.rank.name());
            if (best != null) out.add(row("Bestzeit", clock(best * 20L), ChatFormatting.AQUA));
        }
        out.add(Component.literal("  "));
        MinecraftServer srv = p.level().getServer();
        for (UUID id : i.players) {
            if (out.size() >= 15) break;
            ServerPlayer q = srv.getPlayerList().getPlayer(id);
            if (q == null) continue;
            float f = q.getHealth() / q.getMaxHealth();
            out.add(Msg.t(q.getGameProfile().name() + " ", q == p ? ChatFormatting.AQUA : ChatFormatting.WHITE)
                    .append(Msg.t("❤ " + (int) Math.ceil(q.getHealth()), f > 0.6 ? ChatFormatting.GREEN : f > 0.3 ? ChatFormatting.YELLOW : ChatFormatting.RED)));
        }
        return out.size() > 15 ? out.subList(0, 15) : out;
    }
}
