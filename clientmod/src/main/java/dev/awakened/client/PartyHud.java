package dev.awakened.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Gruppenanzeige oben links wie in RPGs: Name, Leben (rot, Absorption gold)
 * und Hunger je Mitglied. Der Server schickt nur bei Aenderung; hier wird
 * nichts abgefragt, nur die letzte Liste gezeichnet.
 */
final class PartyHud {
    private PartyHud() {}

    private static final int W = 104, H = 21;
    private static List<PartyPayload.Member> members = List.of();

    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(PartyPayload.TYPE, PartyPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(PartyPayload.TYPE, (p, ctx) -> members = p.members());
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> members = List.of());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("awakened_client", "party"), PartyHud::draw);
    }

    private static void draw(GuiGraphicsExtractor g, DeltaTracker t) {
        List<PartyPayload.Member> l = members;
        if (l.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Font f = mc.font;
        int x = 4, y = 4;
        for (PartyPayload.Member m : l) {
            boolean near = (m.flags() & 2) != 0, lead = (m.flags() & 1) != 0, gate = (m.flags() & 4) != 0;
            g.fill(x, y, x + W, y + H, 0x90000000);
            int nameColor = !near ? 0xFF9A9A9A : gate ? 0xFF7FE7FF : 0xFFFFFFFF;
            g.text(f, (lead ? "★ " : "") + m.name(), x + 3, y + 2, nameColor, true);
            String hp = Math.round(m.hp()) + (m.absorb() > 0 ? "+" + Math.round(m.absorb()) : "") + "/" + Math.round(m.max());
            g.text(f, hp, x + W - 3 - f.width(hp), y + 2, m.hp() <= m.max() * 0.3f ? 0xFFFF5555 : 0xFFFFB0B0, true);
            int bw = W - 6;
            // Leben
            g.fill(x + 3, y + 12, x + 3 + bw, y + 16, 0xFF3A0B0B);
            int hpw = m.max() <= 0 ? 0 : Math.round(bw * Math.min(1f, m.hp() / m.max()));
            g.fill(x + 3, y + 12, x + 3 + hpw, y + 16, 0xFFE03A3A);
            if (m.absorb() > 0) {
                int aw = Math.round(bw * Math.min(1f, m.absorb() / Math.max(1f, m.max())));
                g.fill(x + 3, y + 12, x + 3 + aw, y + 13, 0xFFF5C542);
            }
            // Hunger
            g.fill(x + 3, y + 17, x + 3 + bw, y + 19, 0xFF2E220C);
            g.fill(x + 3, y + 17, x + 3 + Math.round(bw * Math.min(20, m.food()) / 20f), y + 19, 0xFFD9932E);
            y += H + 2;
        }
    }
}
