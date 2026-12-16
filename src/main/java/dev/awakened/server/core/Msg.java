package dev.awakened.server.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Texte im Stil des Systems: blauer Rahmen, kurze Meldungen, Titel mit Sound. */
public final class Msg {
    private Msg() {}

    public static MutableComponent t(String s, ChatFormatting... f) {
        return Component.literal(s).withStyle(f);
    }

    /** "[SYSTEM] ..." im Chat. */
    public static MutableComponent sys(String s) {
        return Component.empty()
                .append(t("[", ChatFormatting.DARK_AQUA))
                .append(t("SYSTEM", ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(t("] ", ChatFormatting.DARK_AQUA))
                .append(t(s, ChatFormatting.WHITE));
    }

    public static void sys(ServerPlayer p, String s) {
        p.sendSystemMessage(sys(s));
    }

    public static void sys(ServerPlayer p, Component c) {
        p.sendSystemMessage(Component.empty()
                .append(t("[", ChatFormatting.DARK_AQUA))
                .append(t("SYSTEM", ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(t("] ", ChatFormatting.DARK_AQUA))
                .append(c));
    }

    public static void actionbar(ServerPlayer p, Component c) {
        p.sendSystemMessage(c, true);
    }

    public static void title(ServerPlayer p, Component title, Component sub, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub == null ? Component.empty() : sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title == null ? Component.empty() : title));
    }

    public static void title(ServerPlayer p, Component title, Component sub) {
        title(p, title, sub, 8, 50, 15);
    }

    public static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Nur fuer diesen Spieler hoerbar. */
    public static void privateSound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.MASTER,
                p.getX(), p.getY(), p.getZ(), vol, pitch, p.getRandom().nextLong()));
    }

    public static void broadcast(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }

    /** Farbe einer Rangstufe. */
    public static ChatFormatting rankColor(Rank r) {
        return switch (r) {
            case F -> ChatFormatting.GRAY;
            case E -> ChatFormatting.WHITE;
            case D -> ChatFormatting.GREEN;
            case C -> ChatFormatting.AQUA;
            case B -> ChatFormatting.BLUE;
            case A -> ChatFormatting.LIGHT_PURPLE;
            case S -> ChatFormatting.GOLD;
            case SS -> ChatFormatting.RED;
            case SSS -> ChatFormatting.DARK_RED;
        };
    }

    public static MutableComponent rank(Rank r) {
        return t("[" + r.name() + "]", rankColor(r), ChatFormatting.BOLD);
    }

    /** Farbe der God-Stufen: Gold mit Weiss. */
    public static final int GOD_COLOR = 0xFFD54A;

    /** God-Stufe ueber SSS, z. B. [GOD III]. */
    public static MutableComponent god(int n) {
        return Component.literal("[GOD " + roman(n) + "]").withStyle(s -> s.withColor(GOD_COLOR).withBold(true));
    }

    /** Hunter-Einstufung eines Spielers: God-Stufe, sonst sein Rang. */
    public static MutableComponent hunter(PlayerData d) { return d.god > 0 ? god(d.god) : rank(d.rank()); }

    public static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : Integer.toString(n);
    }
}
