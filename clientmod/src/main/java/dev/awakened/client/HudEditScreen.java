package dev.awakened.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Set-Anzeige einstellen: mit der Maus ziehen, mit dem Mausrad die Groesse aendern.
 * Ohne getragenes Set zeigt der Editor ein Beispiel. Gespeichert wird beim Schliessen.
 */
final class HudEditScreen extends Screen {
    private static final int SNAP = 6;
    private boolean drag;
    private int offX, offY;
    private Button hideBtn;

    HudEditScreen() { super(Component.translatable("awakened_client.hud.title")); }

    private SetHudPayload shown() { return SetHud.now != null ? SetHud.now : SetHud.sample(); }

    /** x, y, Breite, Hoehe der Anzeige auf dem Bildschirm. */
    private int[] box() {
        int raw = SetHud.width(font, shown());
        int[] at = SetHud.place(width, height, raw);
        return new int[]{at[0], at[1], Math.round(raw * HudConfig.scale), Math.round(SetHud.H * HudConfig.scale)};
    }

    @Override
    protected void init() {
        int y = height - 28, w = 96, gap = 4, x = width / 2 - (3 * w + 2 * gap) / 2;
        addRenderableWidget(Button.builder(Component.translatable("awakened_client.hud.reset"), b -> { HudConfig.reset(); updateHide(); }).bounds(x, y, w, 20).build());
        hideBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { HudConfig.hidden = !HudConfig.hidden; updateHide(); }).bounds(x + w + gap, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("awakened_client.hud.done"), b -> onClose()).bounds(x + 2 * (w + gap), y, w, 20).build());
        updateHide();
    }

    private void updateHide() {
        if (hideBtn != null) hideBtn.setMessage(Component.translatable(HudConfig.hidden ? "awakened_client.hud.show" : "awakened_client.hud.hide"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractRenderState(g, mx, my, pt);
        int[] b = box();
        boolean over = mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
        SetHud.drawAt(g, shown(), b[0], b[1], HudConfig.scale);
        int frame = HudConfig.hidden ? 0x80FF5555 : drag || over ? 0xFFFFFFFF : 0x80FFFFFF;
        g.outline(b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4, frame);
        g.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        g.centeredText(font, Component.translatable("awakened_client.hud.help", Math.round(HudConfig.scale * 100)), width / 2, 22, 0xFFCCCCCC);
        if (HudConfig.hidden) g.centeredText(font, Component.translatable("awakened_client.hud.hidden"), width / 2, 34, 0xFFFF7777);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (super.mouseClicked(e, dbl)) return true;
        int[] b = box();
        if (e.button() == 0 && e.x() >= b[0] && e.x() < b[0] + b[2] && e.y() >= b[1] && e.y() < b[1] + b[3]) {
            drag = true;
            offX = (int) e.x() - b[0];
            offY = (int) e.y() - b[1];
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!drag) return super.mouseDragged(e, dx, dy);
        int[] b = box();
        int x = (int) e.x() - offX, y = (int) e.y() - offY;
        // An Raender und Mitte einrasten
        if (Math.abs(x) < SNAP) x = 0;
        if (Math.abs(x + b[2] - width) < SNAP) x = width - b[2];
        if (Math.abs(x + b[2] / 2 - width / 2) < SNAP) x = width / 2 - b[2] / 2;
        if (Math.abs(y) < SNAP) y = 0;
        if (Math.abs(y + b[3] - height) < SNAP) y = height - b[3];
        if (Math.abs(y + b[3] / 2 - height / 2) < SNAP) y = height / 2 - b[3] / 2;
        x = Math.max(0, Math.min(width - b[2], x));
        y = Math.max(0, Math.min(height - b[3], y));
        HudConfig.x = x / (float) width;
        HudConfig.y = y / (float) height;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (drag && e.button() == 0) { drag = false; return true; }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0) return false;
        // Groesse um die Mitte der Anzeige aendern, damit sie nicht wegspringt
        int[] b = box();
        float cx = b[0] + b[2] / 2f, cy = b[1] + b[3] / 2f;
        HudConfig.scale = HudConfig.clamp(Math.round((HudConfig.scale + (float) Math.signum(sy) * 0.05f) * 20) / 20f, HudConfig.MIN_SCALE, HudConfig.MAX_SCALE);
        int[] n = box();
        HudConfig.x = (cx - n[2] / 2f) / width;
        HudConfig.y = (cy - n[3] / 2f) / height;
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        HudConfig.save();
        super.onClose();
    }
}
