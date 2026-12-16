package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * God-Stufe ueber SSS: fuenf feste God-Dungeons, jeder mit eigenem Reich,
 * eigener Bauart und eigenem Fluch. Wer God-Dungeon n bezwingt, steigt auf
 * God n. Wer God V erreicht, darf Kagerou herausfordern.
 */
public final class God {
    private God() {}

    public static final int MAX = 5;

    /** Ein God-Dungeon: Name, Bauart, Reich, Staerke ueber SSS, Fluch. */
    public record Def(String name, String text, Style style, Theme theme, double power, String curse, ChatFormatting color) {}

    private static final Def[] DEFS = {
            new Def("Aschethron", "Ein Reich aus Glut, in dem selbst die Luft brennt.", Style.KOLOSS, Theme.INFERNO, 1.45,
                    "Glutregen: immer wieder fängst du Feuer.", ChatFormatting.GOLD),
            new Def("Leere ohne Grund", "Irgendwo in der Finsternis jagt dich etwas.", Style.JAGD, Theme.VOID, 2.1,
                    "Finsternis: das Licht erlischt in Wellen.", ChatFormatting.DARK_PURPLE),
            new Def("Blutmondhallen", "Welle um Welle, und jede Wunde blutet nach.", Style.HORDE, Theme.BLOOD, 3.0,
                    "Offene Wunden: Verdorrung frisst an dir.", ChatFormatting.DARK_RED),
            new Def("Spiegelreich", "Gehorche den Gesetzen, oder dein Spiegelbild tut es für dich.", Style.TEMPEL, Theme.SPIEGEL, 4.4,
                    "Bleierne Glieder: langsam und schwach in Schüben.", ChatFormatting.AQUA),
            new Def("Kaisergrab", "Drei Wächter vor dem Thron des Kaiserdrachen.", Style.SCHLACHTZUG, Theme.TOMB, 6.5,
                    "Alle Flüche zugleich, abwechselnd.", ChatFormatting.YELLOW),
    };

    public static Def def(int n) { return DEFS[Math.max(1, Math.min(MAX, n)) - 1]; }
    public static String roman(int n) { return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n); }; }

    /** Faktor auf die Gegnerstaerke (zusaetzlich zu SSS und rotem Gate). */
    static double power(int n) { return n <= 0 ? 1 : def(n).power(); }

    static Gate gate(int n) {
        Def d = def(n);
        Gate g = AdminGate.hidden(Rank.SSS, d.style(), d.theme(), Gate.Kind.RED);
        g.god = n;
        return g;
    }

    // ---------------------------------------------------------------- Fluch

    /** Laeuft jeden Takt, solange das God-Dungeon nicht bezwungen ist. */
    static void tick(Instance in, List<ServerPlayer> inside, long t) {
        int n = in.gate.god;
        int curse = n == MAX ? 1 + (int) (t / 600 % 4) : n;
        int every = n == MAX ? 100 : 140;
        if (t <= 0 || t % every != 0) return;
        for (ServerPlayer q : inside) {
            if (q.isCreative() || q.isSpectator()) continue;
            switch (curse) {
                case 1 -> {
                    q.igniteForSeconds(3);
                    in.level().sendParticles(ParticleTypes.LAVA, q.getX(), q.getY() + 2.5, q.getZ(), 12, 0.6, 0.3, 0.6, 0);
                }
                case 2 -> q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
                case 3 -> q.addEffect(new MobEffectInstance(MobEffects.WITHER, 70, n == MAX ? 1 : 0, false, true));
                case 4 -> {
                    q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, true));
                    q.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, true));
                }
                default -> {}
            }
        }
    }

    // ---------------------------------------------------------------- Aufstieg

    /** Nach dem Sieg in God-Dungeon n. */
    static void credit(ServerPlayer p, int n) {
        PlayerData d = Store.get(p);
        boolean first = d.god == n - 1;
        GodHall.give(p, GodHall.points(n, first, false), "God-Dungeon " + roman(n));
        if (d.god >= n) { Msg.sys(p, Msg.t("God-Dungeon " + roman(n) + " erneut bezwungen.", ChatFormatting.GOLD)); return; }
        if (!first) return;
        d.god = n;
        Msg.title(p, Msg.god(n), Msg.t(def(n).name(), ChatFormatting.GOLD), 10, 80, 20);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
        Msg.broadcast(p.level().getServer(), Component.empty().append(Msg.god(n)).append(Msg.t(" " + p.getGameProfile().name()
                + " hat " + def(n).name() + " bezwungen und steht jetzt auf God " + roman(n) + ".", ChatFormatting.GOLD)));
        if (n == MAX) Msg.broadcast(p.level().getServer(), Msg.t("Kagerou hat " + p.getGameProfile().name() + " bemerkt.", ChatFormatting.RED, ChatFormatting.BOLD));
    }

    // ---------------------------------------------------------------- Befehle

    static void init() {
        Pfad.init();
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("god")
                .executes(c -> { status(c.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("halle").executes(c -> { GodHall.enter(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("arche").executes(c -> { arche(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("betreten").executes(c -> { enter(c.getSource().getPlayerOrException(), 0); return 1; })
                        .then(Commands.argument("stufe", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, MAX))
                                .executes(c -> { enter(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "stufe")); return 1; })))));
    }

    private static Component button(String text, String cmd, ChatFormatting c) {
        return Component.literal("[" + text + "]").withStyle(st -> st.withColor(c).withBold(true).withClickEvent(new ClickEvent.RunCommand(cmd)));
    }

    static void status(ServerPlayer p) {
        PlayerData d = Store.get(p);
        Msg.sys(p, Msg.t("God-Stufe: ", ChatFormatting.WHITE).append(d.god > 0 ? Msg.god(d.god) : Msg.t("noch keine", ChatFormatting.GRAY)));
        if (d.god > 0) p.sendSystemMessage(Msg.t(d.godPts + " God-Punkte ", ChatFormatting.GOLD).copy().append(button("Götterhalle", "/goetterhalle", ChatFormatting.YELLOW)));
        if (d.rank() != Rank.SSS && d.god == 0) {
            Msg.sys(p, Msg.t("Die God-Dungeons öffnen sich erst ab Rang SSS.", ChatFormatting.GRAY));
            return;
        }
        for (int n = 1; n <= MAX; n++) {
            Def x = def(n);
            boolean done = d.god >= n, next = d.god == n - 1;
            Component line = Component.empty().append(Msg.t((done ? "✔ " : next ? "➤ " : "✖ ") + "God " + roman(n) + " ", done ? ChatFormatting.GREEN : next ? x.color() : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD))
                    .append(Msg.t(x.name(), done || next ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD))
                    .append(Msg.t(" (" , ChatFormatting.DARK_GRAY)).append(Msg.t(x.style().title, ChatFormatting.GRAY)).append(Msg.t(") ", ChatFormatting.DARK_GRAY))
                    .append(Msg.t(x.curse(), done || next ? ChatFormatting.RED : ChatFormatting.DARK_GRAY)).append(Component.literal(" "));
            if (done || next) line = line.copy().append(button(next ? "Betreten" : "Wiederholen", "/god betreten " + n, next ? ChatFormatting.RED : ChatFormatting.GRAY));
            p.sendSystemMessage(line);
        }
        if (d.god >= MAX) p.sendSystemMessage(Msg.t("Kagerou wartet. ", ChatFormatting.RED, ChatFormatting.BOLD).copy().append(button("Herausfordern", "/kagerou", ChatFormatting.DARK_RED)));
    }

    /** Selbst (und die Gruppe) in God-Dungeon n; 0 = das naechste. */
    static void enter(ServerPlayer p, int n) {
        PlayerData d = Store.get(p);
        if (n == 0) n = Math.min(MAX, d.god + 1);
        if (d.rank() != Rank.SSS && d.god == 0 && !p.isCreative()) { Msg.sys(p, Msg.t("Erst ab Rang SSS.", ChatFormatting.RED)); return; }
        if (n > d.god + 1 && !p.isCreative()) { Msg.sys(p, Msg.t("Erst God-Dungeon " + roman(d.god + 1) + ".", ChatFormatting.RED)); return; }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { Msg.sys(p, "Du bist schon in einem Gate."); return; }
        List<ServerPlayer> group = new ArrayList<>();
        for (ServerPlayer q : dev.awakened.server.party.Party.online(p)) {
            if (q != p && (Dungeons.of(q) != null || Dungeons.gateOf(q) != null)) continue;
            if (q != p && Store.get(q).rank() != Rank.SSS && Store.get(q).god == 0) { Msg.sys(q, Msg.t("God-Dungeons erst ab Rang SSS, du bleibst draußen.", ChatFormatting.RED)); continue; }
            group.add(q);
        }
        send(n, group);
    }

    /** Nebendungeon "Die verlassene Arche": erste Station des Sternenpfads, ab God I, mit der Gruppe. */
    static void arche(ServerPlayer p) { Pfad.enter(p, 0, false, false); }

    /** Admin oder /god: diese Spieler in God-Dungeon n schicken. */
    public static String send(int n, Collection<ServerPlayer> ps) {
        Gate g = gate(n);
        List<String> sent = new ArrayList<>();
        for (ServerPlayer q : ps) {
            if (Dungeons.of(q) != null || Dungeons.gateOf(q) != null) continue;
            Msg.title(q, Msg.god(n), Msg.t(def(n).name(), def(n).color()), 10, 60, 20);
            Msg.sys(q, Msg.t(def(n).text(), ChatFormatting.GRAY));
            Msg.sys(q, Msg.t(def(n).curse(), ChatFormatting.RED));
            Dungeons.enter(q, g, true);
            sent.add(q.getGameProfile().name());
        }
        return sent.isEmpty() ? "Niemand geschickt." : "God-Dungeon " + roman(n) + " (" + def(n).name() + "): " + String.join(", ", sent);
    }
}
