package dev.awakened.server.system;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.core.Vanilla;
import dev.awakened.server.i18n.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.List;
import java.util.Optional;

/**
 * Die Frage beim Betreten: "Moechtest du dein 2nd Life starten?" (Maus oder
 * Tastatur). Die Antwort gilt fuer immer; wer Nein sagt, kann es spaeter ueber
 * /status, /menu oder die Taste trotzdem noch starten.
 */
public final class SecondLife {
    private SecondLife() {}

    public static final Identifier ID = Identifier.fromNamespaceAndPath(Awakened.ID, "second_life");

    /** Nach dem Betreten, sobald der Client die Welt wirklich zeigt; nur solange nie geantwortet wurde. */
    static void onJoin(ServerPlayer p) {
        int[] n = {0};
        Tasks.repeat(20, 10, s -> {
            PlayerData d = Store.get(p);
            if (p.hasDisconnected() || d.awakened || d.asked || n[0]++ > 600) return false;
            if (!p.connection.hasClientLoaded() || !p.isAlive() || p.containerMenu != p.inventoryMenu) return true;
            ask(p);
            return false;
        });
    }

    public static Dialog dialog(boolean en) { return dialog(en, null); }

    /** d = null oder nie gestartet: die Frage vom ersten Betreten; sonst der Schalter. */
    public static Dialog dialog(boolean en, PlayerData d) {
        boolean on = d != null && d.awakened, again = d != null && d.started;
        String ask = on ? (en ? "Do you want to continue your 2nd Life?" : "Möchtest du dein 2nd Life weiterspielen?")
                : again ? (en ? "Do you want to resume your 2nd Life?" : "Möchtest du dein 2nd Life fortsetzen?")
                : en ? "Do you want to start your 2nd Life?" : "Möchtest du dein 2nd Life starten?";
        String info = on ? (en ? "No pauses it: normal Minecraft, your progress is kept." : "Nein pausiert es: normales Minecraft, dein Fortschritt bleibt.")
                : again ? (en ? "Everything is as you left it." : "Alles ist noch da, wie du es verlassen hast.")
                : en ? "Level up, conquer gates and dungeons, command your shadows." : "Steige auf, bezwinge Gates und Dungeons, befehlige deine Schatten.";
        CommonDialogData c = new CommonDialogData(Msg.t("[ SYSTEM ]", ChatFormatting.AQUA, ChatFormatting.BOLD), Optional.empty(), true, false, DialogAction.CLOSE,
                List.of(new PlainMessage(Msg.t(ask, ChatFormatting.WHITE, ChatFormatting.BOLD), 300), new PlainMessage(Msg.t(info, ChatFormatting.GRAY), 300)), List.of());
        return new ConfirmationDialog(c, button(en ? "Yes" : "Ja", ChatFormatting.GREEN, "yes"), button(en ? "No" : "Nein", ChatFormatting.RED, "no"));
    }

    /** Schalter fuer die Menues. */
    static dev.awakened.server.core.ItemB tile(PlayerData d) {
        return dev.awakened.server.core.ItemB.of(net.minecraft.world.item.Items.COMPARATOR).name("2nd Life: " + (d.awakened ? "an" : "aus"), d.awakened ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD)
                .lore("Klick: Ja oder Nein wählen").lore("Aus = normales Minecraft, Fortschritt bleibt", ChatFormatting.DARK_GRAY);
    }

    private static ActionButton button(String text, ChatFormatting c, String value) {
        return new ActionButton(new CommonButtonData(Msg.t(text, c, ChatFormatting.BOLD), 120), Optional.of(new StaticAction(new ClickEvent.Custom(ID, Optional.of(StringTag.valueOf(value))))));
    }

    public static void ask(ServerPlayer p) {
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        p.openDialog(Holder.direct(dialog(Lang.english(p), Store.get(p))));
    }

    public static void answer(ServerPlayer p, String value) {
        PlayerData d = Store.get(p);
        if (!Cfg.I.system.enabled || p.isSpectator()) return;
        if (value.equals("yes")) {
            d.asked = true;
            if (d.awakened) return;
            if (d.started) resume(p, d);
            else StatusMenu.awaken(p);
            Vanilla.sky(p);
        } else if (value.equals("no")) {
            d.asked = true;
            if (!d.awakened) Msg.sys(p, "Alles klar. Du kannst dein 2nd Life jederzeit mit /status oder /menu starten.");
            else if (!pause(p, d)) return;
        } else return;
        Store.save(p.getUUID());
    }

    /** Wieder an: alles ist wie vorher. */
    private static void resume(ServerPlayer p, PlayerData d) {
        d.awakened = true;
        StatEffects.apply(p);
        Titles.check(p);
        Quests.rollover(p);
        Quests.checkJobUnlock(p);
        Msg.title(p, Msg.t("2nd Life", ChatFormatting.AQUA, ChatFormatting.BOLD), Msg.t("Willkommen zurück.", ChatFormatting.GRAY), 8, 40, 15);
        Msg.privateSound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.3f);
        Msg.sys(p, "Dein 2nd Life läuft wieder.");
    }

    /** Aus: normales Minecraft, der Fortschritt bleibt gespeichert. */
    private static boolean pause(ServerPlayer p, PlayerData d) {
        if (dev.awakened.server.core.Instances.inInstance(p) || Arena.inArena(p)) {
            Msg.sys(p, Msg.t("Verlasse erst das Gate.", ChatFormatting.RED));
            return false;
        }
        Shadows.dismissAll(p);
        Skills.endStealth(p);
        dev.awakened.server.pets.PetModule.rest(p);
        dev.awakened.server.system.skills.SkillsModule.end(p);
        d.started = true;
        d.awakened = false;
        StatEffects.apply(p);
        Vanilla.sky(p);
        Msg.privateSound(p, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.2f);
        Msg.sys(p, "Dein 2nd Life ist pausiert. Dein Fortschritt bleibt. Wieder starten: /status oder /menu.");
        return true;
    }
}
