package dev.awakened.server.system;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Anzeige: Actionbar mit Mana, Abklingzeiten und EXP nur wenn relevant,
 * optional eine eigene Seitenleiste (nur per Paket an den einen Spieler,
 * die Server-Anzeigetafel bleibt unberuehrt).
 */
public final class Hud {
    private Hud() {}

    private static final Scoreboard DUMMY = new Scoreboard();
    private static final String OBJ = "fs_system";
    private static final Set<UUID> SIDEBAR = new HashSet<>();

    private static Objective objective() {
        return new Objective(DUMMY, OBJ, ObjectiveCriteria.DUMMY,
                Msg.t("[ SYSTEM ]", ChatFormatting.AQUA, ChatFormatting.BOLD), ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
    }

    /** Alle 10 Ticks. */
    public static void tick(ServerPlayer p) {
        PlayerData d = Store.get(p);
        SysData s = SysData.get(p);
        if (d.hud && d.awakened) actionbar(p, d, s);
        if (s.board && d.awakened && !Hooks.dungeonBoard.test(p)) {
            if (Tasks.tick % 20 == 0) sidebar(p, d);
        } else if (SIDEBAR.remove(p.getUUID())) {
            p.connection.send(new ClientboundSetObjectivePacket(objective(), ClientboundSetObjectivePacket.METHOD_REMOVE));
        }
    }

    private static void actionbar(ServerPlayer p, PlayerData d, SysData s) {
        // Extraktion hat Vorrang.
        Component ex = Shadows.pendingLine(p);
        if (ex != null) { Msg.actionbar(p, ex); return; }
        List<MutableComponent> parts = new ArrayList<>();
        double max = StatEffects.maxMana(p);
        boolean xpRecent = s.lastXpTick > Tasks.tick - 40 && s.lastXpAmount > 0;
        List<MutableComponent> cds = Skills.cooldownParts(p);
        boolean manaLow = d.mana < max - 0.5;
        if (!manaLow && cds.isEmpty() && !xpRecent && !Skills.stealthed(p)) return;
        parts.add(Msg.t("Mana ", ChatFormatting.BLUE).append(Msg.t((int) d.mana + "/" + (int) max, ChatFormatting.AQUA)));
        parts.addAll(cds);
        if (Skills.stealthed(p)) parts.add(Msg.t("Tarnung", ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        if (xpRecent) parts.add(Msg.t("+" + s.lastXpAmount + " EXP", ChatFormatting.GREEN));
        MutableComponent line = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) line.append(Msg.t("  |  ", ChatFormatting.DARK_GRAY));
            line.append(parts.get(i));
        }
        Msg.actionbar(p, line);
    }

    private static final java.util.Map<UUID, List<Component>> LAST = new java.util.HashMap<>();

    private static Component row(String k, Component v) { return Msg.t(k + ": ", ChatFormatting.GRAY).append(v); }

    private static void sidebar(ServerPlayer p, PlayerData d) {
        Objective o = objective();
        if (SIDEBAR.add(p.getUUID())) {
            p.connection.send(new ClientboundSetObjectivePacket(o, ClientboundSetObjectivePacket.METHOD_ADD));
            p.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, o));
            LAST.remove(p.getUUID());
        }
        List<Component> lines = lines(p, d);
        List<Component> old = LAST.getOrDefault(p.getUUID(), List.of());
        boolean all = old.size() != lines.size();
        for (int i = lines.size(); i < old.size(); i++) p.connection.send(new ClientboundResetScorePacket("l" + i, OBJ));
        for (int i = 0; i < lines.size(); i++) {
            if (!all && lines.get(i).equals(old.get(i))) continue;
            p.connection.send(new ClientboundSetScorePacket("l" + i, OBJ, lines.size() - i, Optional.of(lines.get(i)), Optional.of(BlankFormat.INSTANCE)));
        }
        LAST.put(p.getUUID(), lines);
    }

    /** Zeilen der Seitenleiste in der normalen Welt. */
    public static List<Component> lines(ServerPlayer p, PlayerData d) {
        Rank r = d.rank();
        List<Component> lines = new ArrayList<>();
        lines.add(Msg.t(p.getGameProfile().name(), ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (!d.awakened) {
            lines.add(Msg.t("Nicht erwacht", ChatFormatting.DARK_GRAY));
            lines.add(Component.literal(" "));
            lines.add(row("Online", Msg.t(String.valueOf(p.level().getServer().getPlayerCount()), ChatFormatting.GREEN)));
            return lines;
        }
        String title = Titles.display(p);
        if (title != null && !title.isBlank()) lines.add(Msg.t(title, ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        lines.add(Component.literal(" "));
        lines.add(row("Rang", Msg.hunter(d)));
        lines.add(row("Level", Msg.t(String.valueOf(d.level), ChatFormatting.GOLD)));
        double f = Math.max(0, Math.min(1, Leveling.progress(d)));
        int full = (int) Math.round(f * 10);
        lines.add(Msg.t("▌".repeat(full), ChatFormatting.GREEN).append(Msg.t("▌".repeat(10 - full), ChatFormatting.DARK_GRAY)).append(Msg.t(" " + (int) (f * 100) + " %", ChatFormatting.GREEN)));
        lines.add(row("Gear Score", dev.awakened.server.gear.GearScore.text(dev.awakened.server.gear.GearScore.of(p))));
        lines.add(row("Mana", Msg.t((int) d.mana + "/" + (int) StatEffects.maxMana(p), ChatFormatting.AQUA)));
        if (d.job != null && !d.job.isEmpty()) lines.add(row("Job", Msg.t(d.job, ChatFormatting.DARK_PURPLE)));
        if (d.points > 0) lines.add(row("Punkte", Msg.t(String.valueOf(d.points), ChatFormatting.AQUA)));
        lines.add(Component.literal("  "));
        int done = 0;
        for (var q : d.daily) if (q.done()) done++;
        lines.add(row("Daily", Msg.t(done + "/" + d.daily.size(), d.dailyRewarded ? ChatFormatting.GREEN : ChatFormatting.RED)));
        lines.add(row("Dungeons", Msg.t(String.valueOf(d.dungeons), ChatFormatting.WHITE)));
        Component gate = Hooks.nearestGate.apply(p);
        if (gate != null) lines.add(row("Gate", gate));
        int box = dev.awakened.server.core.Collect.size(p.getUUID());
        if (box > 0) lines.add(row("/collect", Msg.t(box + (box == 1 ? " Stapel" : " Stapel"), ChatFormatting.GOLD)));
        if (Hooks.bloodMoonActive.getAsBoolean()) lines.add(Msg.t("BLUTMOND", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        lines.add(row("Online", Msg.t(String.valueOf(p.level().getServer().getPlayerCount()), ChatFormatting.GREEN)));
        return lines;
    }

    public static void forget(ServerPlayer p) { SIDEBAR.remove(p.getUUID()); LAST.remove(p.getUUID()); }
}
