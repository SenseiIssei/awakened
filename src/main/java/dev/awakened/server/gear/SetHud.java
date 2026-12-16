package dev.awakened.server.gear;

import dev.awakened.server.i18n.Lang;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Eigene Anzeige fuer goettliche und Prunksets (ab 2 Teilen): Wappen, Name und
 * bis zu drei Balken mit Zaehlern und Abklingzeiten. Alle 5 Takte gerechnet,
 * geschickt nur bei Aenderung und nur an Clients mit Awakened Client.
 */
public final class SetHud {
    private SetHud() {}

    private static final String[] SETS = {GearDrache.SET, GearEngel.SET, GearGott.SET, GearBezwinger.SET, "schattenschwur", "hoellenfuerst"};
    private static final Map<UUID, SetHudPayload> LAST = new HashMap<>();

    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(SetHudPayload.TYPE, SetHudPayload.CODEC);
        Tasks.everyTick(s -> { if (Tasks.tick % 5 == 0) tick(s); });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> LAST.remove(h.player.getUUID()));
    }

    private static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, SetHudPayload.TYPE)) continue;
            SetHudPayload now = build(p);
            SetHudPayload was = LAST.get(p.getUUID());
            if (now.equals(was) || now.set().isEmpty() && was == null) continue;
            if (now.set().isEmpty()) LAST.remove(p.getUUID()); else LAST.put(p.getUUID(), now);
            ServerPlayNetworking.send(p, now);
        }
    }

    /** Das aktive Set mit den meisten Teilen (mindestens 2). */
    static String active(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        String best = null;
        int n = 1;
        for (String id : SETS) if (l.set(id) > n) { n = l.set(id); best = id; }
        return best;
    }

    static SetHudPayload build(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return SetHudPayload.OFF;
        String id = active(p);
        if (id == null) return SetHudPayload.OFF;
        boolean en = Lang.english(p);
        GearState st = GearState.of(p);
        Loadout lo = Loadout.of(p);
        int pieces = lo.set(id);
        List<SetHudPayload.Bar> b = new ArrayList<>(3);
        String title;
        int accent;
        switch (id) {
            case GearDrache.SET -> {
                title = en ? "Dragon Emperor" : "Drachenkaiser";
                accent = 0xFFD4141E;
                GearItem m = lo.main();
                int cap = 2 + (pieces >= 2 ? 4 : 0) + (m != null && GearDrache.CLAW.equals(m.def().id) ? 4 : 0);
                int n = GearDrache.boosts(st);
                b.add(new SetHudPayload.Bar("Boost", (float) n / cap, n >= cap ? 0xFF2BFF6A : 0xFFE0242E, "x" + n, n >= cap ? 1 : 0));
                b.add(st.on("dk_aura") ? new SetHudPayload.Bar(en ? "Scale aura" : "Schuppenaura", 1f, 0xFF2BFF6A, en ? "active" : "aktiv", 2)
                        : cd(en ? "Scale aura" : "Schuppenaura", st, "dk_aura_cd", 1200, 0xFFFFC83A, en));
                int t = Drachenflug.tempo(p);
                b.add(new SetHudPayload.Bar(en ? "Dragon flight" : "Drachenflug", t <= 0 ? 0 : t / (float) Drachenflug.MAX, 0xFFFF5A3C,
                        t <= 0 ? (pieces >= 4 ? (en ? "off (B)" : "aus (B)") : (en ? "4 pieces" : "4 Teile")) : (en ? "speed " : "Tempo ") + t, t > 0 ? 2 : 0));
            }
            case GearEngel.SET -> {
                title = en ? "Lightwing" : "Lichtschwinge";
                accent = 0xFFFFE27A;
                long left = Math.max(0, st.until("lw_segen") - Tasks.tick);
                b.add(new SetHudPayload.Bar(en ? "Blessing" : "Segen", 1f - left / 100f, 0xFF9CFF8A, (left + 19) / 20 + " s", left == 0 ? 1 : 0));
                if (pieces >= 4) {
                    b.add(count(en ? "Light spear" : "Lichtspeer", st, "lw_speer", 5, 0xFFFFF8E8));
                    b.add(cd(en ? "Resurrection" : "Auferstehung", st, "lw_auf", 3600, 0xFFFFE27A, en));
                }
            }
            case GearGott.SET -> {
                title = en ? "Godguard" : "Götterwacht";
                accent = 0xFFFFD45A;
                b.add(cd(en ? "Divine shield" : "Götterschild", st, "gw_schild_cd", 1800, 0xFFFFD45A, en));
                int god = Store.get(p).god;
                b.add(new SetHudPayload.Bar("God", god / 5f, 0xFFFFF2B0, god == 0 ? "-" : roman(god), god >= 5 ? 1 : 0));
                b.add(new SetHudPayload.Bar(en ? "God points" : "God-Punkte", Math.min(1f, Store.get(p).godPts / 3200f), 0xFFE8C35A, String.valueOf(Store.get(p).godPts), 0));
            }
            case GearBezwinger.SET -> {
                title = en ? "Emperor's Bane" : "Kaiserbezwinger";
                accent = 0xFFBFE8FF;
                b.add(cd(en ? "White light" : "Weißes Licht", st, "kb_licht", 2400, 0xFFE8F6FF, en));
                int god = Store.get(p).god;
                b.add(new SetHudPayload.Bar("God", god / 5f, 0xFF8FD4FF, god == 0 ? "-" : roman(god), god >= 5 ? 1 : 0));
            }
            case "schattenschwur" -> {
                title = en ? "Shadow Oath" : "Schattenschwur";
                accent = 0xFF9B5CFF;
                if (pieces >= 4) b.add(count(en ? "Shadow blade" : "Schattenklinge", st, "ss_klinge", 4, 0xFFB98CFF));
                if (pieces >= 4) b.add(cd(en ? "Shadow cloak" : "Schattenmantel", st, "ss_mantel", 1200, 0xFF7A45D8, en));
            }
            case "hoellenfuerst" -> {
                title = en ? "Hell Lord" : "Höllenfürst";
                accent = 0xFFFF7A1E;
                if (pieces >= 4) b.add(count(en ? "Ember rift" : "Glutriss", st, "hf_glut", 5, 0xFFFF9A3C));
                if (pieces >= 4) b.add(cd(en ? "Demon form" : "Dämonenform", st, "hf_ruf", 1800, 0xFFE0301E, en));
            }
            default -> { return SetHudPayload.OFF; }
        }
        return new SetHudPayload(id, title + "  " + pieces + "/4", accent, b);
    }

    private static SetHudPayload.Bar cd(String label, GearState st, String key, int total, int color, boolean en) {
        long left = Math.max(0, st.until(key) - Tasks.tick);
        if (left == 0) return new SetHudPayload.Bar(label, 1f, color, en ? "ready" : "bereit", 1);
        // Auf ganze Sekunden runden, damit nicht alle 5 Takte ein Paket geht
        long sec = (left + 19) / 20;
        return new SetHudPayload.Bar(label, 1f - sec * 20f / total, color, sec + " s", 0);
    }

    private static SetHudPayload.Bar count(String label, GearState st, String key, int n, int color) {
        int k = (int) Math.min(n, st.get(key));
        return new SetHudPayload.Bar(label, (float) k / n, color, k + "/" + n, k >= n - 1 ? 1 : 0);
    }

    private static String roman(int n) { return new String[]{"", "I", "II", "III", "IV", "V"}[Math.max(0, Math.min(5, n))]; }
}
