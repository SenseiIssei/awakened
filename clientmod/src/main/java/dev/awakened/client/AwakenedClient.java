package dev.awakened.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/** Tasten fuer die Menues des Awakened. Wirkt nur auf Servern, die den Befehl kennen. */
public final class AwakenedClient implements ClientModInitializer {
    /** Admin-Menue: feste Taste, nicht in der Steuerung; der Server schickt /fa nur an Ops. */
    private static final int ADMIN_KEY = InputConstants.KEY_F9;
    private final Map<KeyMapping, String> keys = new LinkedHashMap<>();
    private boolean adminDown;
    private KeyMapping hudKey;
    /** Editor erst im naechsten Takt oeffnen: der Chat schliesst sich nach dem Befehl selbst. */
    private static boolean openHud;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("awakened_client", "system"));
        key(cat, "status", InputConstants.KEY_J, "status");
        int none = InputConstants.UNKNOWN.getValue();
        key(cat, "menu", none, "menu");
        key(cat, "skills", none, "faehigkeiten");
        key(cat, "gates", none, "gates");
        key(cat, "forge", none, "schmiede");
        key(cat, "gear", none, "ausruestung");
        key(cat, "pets", none, "pet");
        key(cat, "enchanter", none, "verzauberer");
        key(cat, "collect", none, "collect");
        key(cat, "shadows_toggle", InputConstants.KEY_Z, "schatten wechsel");
        key(cat, "shadows_arise", none, "arise");
        key(cat, "shadows_menu", none, "schatten");
        key(cat, "party", InputConstants.KEY_O, "party");
        key(cat, "handbook", none, "handbuch");
        key(cat, "dragonflight", InputConstants.KEY_B, "drachenflug");
        hudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.awakened_client.hud_edit", none, cat));
        HudConfig.load();
        PartyHud.init();
        SetHud.init();
        // /hud (oder /sethud): Set-Anzeige verschieben und skalieren, nur im Client
        ClientCommandRegistrationCallback.EVENT.register((d, ctx) -> {
            for (String n : new String[]{"hud", "sethud"}) d.register(ClientCommands.literal(n).executes(c -> { openHud = true; return 1; }));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            keys.forEach((k, cmd) -> {
                boolean hit = false;
                while (k.consumeClick()) hit = true;
                if (hit) send(mc, cmd);
            });
            // Nur im Spiel selbst (kein Chat, kein Menue offen), einmal je Druck.
            boolean down = mc.gui.screen() == null && InputConstants.isKeyDown(ADMIN_KEY);
            if (down && !adminDown) send(mc, "fa");
            adminDown = down;
            while (hudKey.consumeClick()) openHud = true;
            if (openHud && mc.player != null && !(mc.gui.screen() instanceof HudEditScreen)) {
                openHud = false;
                mc.gui.setScreen(new HudEditScreen());
            }
        });
    }

    private static void send(Minecraft mc, String cmd) {
        if (mc.player == null) return;
        var c = mc.player.connection;
        String root = cmd.indexOf(' ') < 0 ? cmd : cmd.substring(0, cmd.indexOf(' '));
        if (c.getCommands().getRoot().getChild(root) != null) c.sendCommand(cmd);
    }

    private void key(KeyMapping.Category cat, String id, int def, String cmd) {
        keys.put(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.awakened_client." + id, def, cat)), cmd);
    }
}
