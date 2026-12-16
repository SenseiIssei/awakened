package dev.awakened.client;

import net.minecraft.client.Minecraft;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lage und Groesse der Set-Anzeige, gespeichert in config/awakened_client.properties.
 * Die Lage steht als Bruchteil des Bildschirms (0..1), damit sie bei jeder
 * Fenstergroesse und GUI-Skalierung an derselben Stelle bleibt.
 */
final class HudConfig {
    private HudConfig() {}

    static final float DEF_SCALE = 0.55f, MIN_SCALE = 0.3f, MAX_SCALE = 1.5f;

    /** Linke obere Ecke als Bruchteil von Breite/Hoehe; < 0 = Standardplatz. */
    static float x = -1, y = -1;
    static float scale = DEF_SCALE;
    static boolean hidden;

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("awakened_client.properties");
    }

    static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) {
            p.load(r);
            x = Float.parseFloat(p.getProperty("sethud.x", "-1"));
            y = Float.parseFloat(p.getProperty("sethud.y", "-1"));
            scale = clamp(Float.parseFloat(p.getProperty("sethud.scale", String.valueOf(DEF_SCALE))), MIN_SCALE, MAX_SCALE);
            hidden = Boolean.parseBoolean(p.getProperty("sethud.hidden", "false"));
        } catch (Exception e) {
            reset();
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("sethud.x", String.valueOf(x));
        p.setProperty("sethud.y", String.valueOf(y));
        p.setProperty("sethud.scale", String.valueOf(scale));
        p.setProperty("sethud.hidden", String.valueOf(hidden));
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "Awakened Client: Set-Anzeige (/hud zum Verschieben)"); }
        } catch (Exception ignored) {}
    }

    static void reset() { x = -1; y = -1; scale = DEF_SCALE; hidden = false; }

    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
