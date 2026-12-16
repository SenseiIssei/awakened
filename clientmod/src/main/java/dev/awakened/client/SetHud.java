package dev.awakened.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Set-Anzeige: prunkvoller Rahmen je Set (Textur 160x56), Wappen mit pulsierendem
 * Leuchten, Name und drei Balken. Lage und Groesse stellt der Spieler mit /hud ein
 * (HudConfig). Der Server schickt nur bei Aenderung; hier wird nur gezeichnet.
 */
final class SetHud {
    private SetHud() {}

    static final int W = 160, H = 56;
    static SetHudPayload now = null;
    /** Gibt es die Rahmen-Textur? (einmal je Set nachgesehen) */
    private static final Map<String, Boolean> HAS = new HashMap<>();
    /** Weiche Fuellung: angezeigter Wert laeuft dem echten nach. */
    private static final float[] shown = new float[3];

    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(SetHudPayload.TYPE, SetHudPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(SetHudPayload.TYPE, (p, ctx) -> {
            if (now == null || !now.set().equals(p.set())) for (int i = 0; i < 3; i++) shown[i] = i < p.bars().size() ? p.bars().get(i).value() : 0;
            now = p.set().isEmpty() ? null : p;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> now = null);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("awakened_client", "sethud"), SetHud::draw);
    }

    private static Identifier tex(String set, String suffix) {
        return Identifier.fromNamespaceAndPath("awakened_client", "textures/gui/sethud/" + set + suffix + ".png");
    }

    private static boolean has(Minecraft mc, String set) {
        return HAS.computeIfAbsent(set, s -> mc.getResourceManager().getResource(tex(s, "")).isPresent());
    }

    private static int alpha(int argb, float a) {
        return (Math.round(((argb >>> 24) & 0xFF) * a) << 24) | (argb & 0xFFFFFF);
    }

    private static void draw(GuiGraphicsExtractor g, DeltaTracker t) {
        SetHudPayload s = now;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.player == null || HudConfig.hidden || mc.gui.screen() instanceof HudEditScreen) return;
        int[] at = place(g.guiWidth(), g.guiHeight(), width(mc.font, s));
        drawAt(g, s, at[0], at[1], HudConfig.scale);
    }

    /** Breite ohne Skalierung: Rahmen plus Beschriftung rechts daneben. */
    static int width(Font f, SetHudPayload s) {
        int lw = 0;
        String title = s.title();
        int cut = title.lastIndexOf("  ");
        if (f.width(title) > W - 64 && cut > 0) lw = f.width(title.substring(cut + 2));
        for (SetHudPayload.Bar b : s.bars()) lw = Math.max(lw, f.width(b.label() + "  " + b.right()));
        return W + (lw > 0 ? 4 + lw : 0);
    }

    /** Linke obere Ecke auf dem Bildschirm (immer ganz sichtbar). */
    static int[] place(int gw, int gh, int rawW) {
        float sc = HudConfig.scale;
        int w = Math.round(rawW * sc), h = Math.round(H * sc);
        int x, y;
        if (HudConfig.x < 0 || HudConfig.y < 0) {
            // Standard: links in der Mitte (rechts die Seitenleiste, oben links Karte und Gruppe, unten der Chat)
            x = 4;
            y = gh / 2 - h / 2 - 10;
        } else {
            x = Math.round(HudConfig.x * gw);
            y = Math.round(HudConfig.y * gh);
        }
        x = Math.max(0, Math.min(gw - w, x));
        y = Math.max(0, Math.min(gh - h, y));
        return new int[]{x, y};
    }

    static void drawAt(GuiGraphicsExtractor g, SetHudPayload s, int px, int py, float scale) {
        Minecraft mc = Minecraft.getInstance();
        Font f = mc.font;
        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);
        int x = 0, y = 0;
        float time = (System.currentTimeMillis() % 100000L) / 1000f;
        float pulse = 0.55f + 0.45f * (float) Math.sin(time * 3.2);
        if (has(mc, s.set())) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex(s.set(), ""), x, y, 0, 0, W, H, W, H, 0xFFFFFFFF);
            g.blit(RenderPipelines.GUI_TEXTURED, tex(s.set(), "_glow"), x, y, 0, 0, W, H, W, H, alpha(0xFFFFFFFF, pulse));
        } else {
            // Ohne Textur: schlichter Rahmen in der Setfarbe
            g.fill(x, y, x + W, y + H, 0xAA000000);
            g.fill(x, y, x + W, y + 1, s.accent());
            g.fill(x, y + H - 1, x + W, y + H, s.accent());
            g.fill(x + 6, y + 6, x + 50, y + 50, alpha(s.accent(), 0.35f + 0.3f * pulse));
        }
        // Titel "Name  n/4": passt er nicht in den Rahmen, steht die Stueckzahl rechts daneben
        String title = s.title();
        int cut = title.lastIndexOf("  ");
        if (f.width(title) > W - 64 && cut > 0) {
            g.text(f, title.substring(cut + 2), x + W + 4, y + 6, s.accent() | 0xFF000000, true);
            title = title.substring(0, cut);
        }
        g.text(f, title, x + 60, y + 6, s.accent() | 0xFF000000, true);

        for (int i = 0; i < Math.min(3, s.bars().size()); i++) {
            SetHudPayload.Bar b = s.bars().get(i);
            shown[i] += (b.value() - shown[i]) * 0.2f;
            int by = y + 23 + i * 10;
            int w = Math.round(90 * Math.max(0, Math.min(1, shown[i])));
            boolean ready = (b.flags() & 1) != 0, active = (b.flags() & 2) != 0;
            int c = active ? alpha(b.color(), 0.6f + 0.4f * pulse) : b.color();
            g.fill(x + 61, by, x + 61 + w, by + 4, c);
            if (w > 0) g.fill(x + 61, by, x + 61 + w, by + 1, ready ? alpha(0xFFFFFFFF, pulse) : 0x55FFFFFF);
            // Beschriftung rechts neben dem Rahmen, auf Hoehe ihres Balkens
            String label = b.label() + "  " + b.right();
            g.text(f, label, x + W + 4, by - 2, ready ? 0xFFFFFFFF : 0xFFDDDDDD, true);
        }
        g.pose().popMatrix();
    }

    /** Beispiel fuer den Editor, wenn gerade kein Set getragen wird. */
    static SetHudPayload sample() {
        return new SetHudPayload("drachenkaiser", net.minecraft.network.chat.Component.translatable("awakened_client.hud.sample_title").getString() + "  4/4", 0xFFD02020, List.of(
                new SetHudPayload.Bar(net.minecraft.network.chat.Component.translatable("awakened_client.hud.sample_bar1").getString(), 0.4f, 0xFFE0A020, "x3", 0),
                new SetHudPayload.Bar(net.minecraft.network.chat.Component.translatable("awakened_client.hud.sample_bar2").getString(), 1f, 0xFFF0C040, "", 1),
                new SetHudPayload.Bar(net.minecraft.network.chat.Component.translatable("awakened_client.hud.sample_bar3").getString(), 0f, 0xFF60A0FF, "(B)", 0)));
    }
}
