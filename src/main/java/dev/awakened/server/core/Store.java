package dev.awakened.server.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Spielerdaten im Weltordner: world/awakened/players/<uuid>.json.
 * Geladen beim Betreten, gespeichert beim Verlassen, alle 5 Minuten und beim
 * Herunterfahren. Ausserdem ein kleiner Weltzustand (world.json).
 */
public final class Store {
    private Store() {}
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, PlayerData> DATA = new HashMap<>();
    public static WorldState world = new WorldState();
    private static MinecraftServer server;

    public static final class WorldState {
        public long dungeonSlot;
        public long gateCounter;
        public String lastBloodMoonAnnounce = "";
        public Map<String, Long> worldBossKills = new HashMap<>();
        /** Besitz: Epoche je Spieler; Teile mit aelterer Epoche sind verfallen (gear/Besitz). */
        public Map<String, Integer> gearEpoch = new HashMap<>();
        /** Endlose Wellen: beste Welle auf dem Server und wer sie geschafft hat. */
        public int wellenRekord;
        public String wellenWer = "";
        /** Haben gegen Kagerou verloren, waren aber nicht da: Strafe beim naechsten Login. */
        public java.util.Set<String> kagerouPunish = new java.util.HashSet<>();
        /** Himmelstor: gesetzte Barrieren der Treppe (Oberwelt), damit ein Absturz keine Reste hinterlaesst. */
        public java.util.Set<Long> himmelBarrier = new java.util.LinkedHashSet<>();
        /** Hoellenschlund (hell/Hoellenschlund): Ursprung, Gefangene, Welle, Rang, Rekord. */
        public boolean hoelleSet;
        public int hoelleX, hoelleZ, hoelleWelle, hoelleRekord;
        public String hoelleRang = "C";
        public Map<String, dev.awakened.server.hell.Gefangener> hoelle = new HashMap<>();
        /** Wabenreich (wabe/Wabenreich): Ankunftshalle und Thronkammer gebaut, Wabenmutter wieder ab (ms), Siege, Rueckkehr-Waben. */
        public boolean wabeHalle, wabeThron;
        public long wabeMutterAb;
        public int wabeMutterSiege;
        public java.util.Set<Long> wabeAusgang = new java.util.LinkedHashSet<>();
    }

    public static Path dir() {
        return server.getWorldPath(LevelResource.ROOT).resolve("awakened");
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            try {
                Path w = dir().resolve("world.json");
                if (Files.exists(w)) world = GSON.fromJson(Files.readString(w), WorldState.class);
            } catch (Exception e) { Awakened.LOG.error("world.json", e); }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> saveAll());
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> get(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            save(h.player.getUUID());
            DATA.remove(h.player.getUUID());
        });
        Tasks.repeat(20 * 300, 20 * 300, s -> { saveAll(); return true; });
    }

    public static PlayerData get(ServerPlayer p) {
        PlayerData x = data(p);
        if (x.awakened && !x.started) x.started = true;
        return x;
    }

    private static PlayerData data(ServerPlayer p) {
        if (server == null) server = p.level().getServer();
        PlayerData d = DATA.get(p.getUUID());
        if (d != null) return d;
        d = load(p.getUUID());
        d.name = p.getGameProfile().name();
        DATA.put(p.getUUID(), d);
        return d;
    }

    private static PlayerData load(UUID id) {
        try {
            Path f = dir().resolve("players").resolve(id + ".json");
            if (Files.exists(f)) {
                PlayerData d = GSON.fromJson(Files.readString(f), PlayerData.class);
                if (d != null) {
                    d.cooldowns = new HashMap<>();
                    return d;
                }
            }
        } catch (Exception e) { Awakened.LOG.error("Spielerdaten " + id, e); }
        return new PlayerData();
    }

    /** Daten auch fuer Offline-Spieler (nur lesen oder danach mit {@link #write} sichern); nichts wird im Speicher behalten. */
    public static PlayerData peek(UUID id) {
        PlayerData d = DATA.get(id);
        return d != null ? d : load(id);
    }

    /** Sichert Daten aus {@link #peek}: online ueber den normalen Weg, offline direkt in die Datei. */
    public static void write(UUID id, PlayerData d) {
        if (DATA.get(id) == d) { save(id); return; }
        if (DATA.containsKey(id)) return;
        try {
            Path f = dir().resolve("players").resolve(id + ".json");
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { Awakened.LOG.error("Speichern " + id, e); }
    }

    /** Alle gespeicherten Spieler-Ids (fuer Ranglisten, einmal beim Start). */
    public static java.util.List<UUID> savedIds() {
        java.util.List<UUID> l = new java.util.ArrayList<>(DATA.keySet());
        try (var s = Files.list(dir().resolve("players"))) {
            s.forEach(f -> {
                String n = f.getFileName().toString();
                if (!n.endsWith(".json")) return;
                try { UUID id = UUID.fromString(n.substring(0, n.length() - 5)); if (!l.contains(id)) l.add(id); } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
        return l;
    }

    public static void save(UUID id) {
        PlayerData d = DATA.get(id);
        if (d == null || server == null) return;
        try {
            Path f = dir().resolve("players").resolve(id + ".json");
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { Awakened.LOG.error("Speichern " + id, e); }
    }

    /** Nur world.json schreiben (seltene Admin-Aenderungen). */
    public static void saveWorld() {
        if (server == null) return;
        try {
            Files.createDirectories(dir());
            Path f = dir().resolve("world.json"), tmp = dir().resolve("world.json.tmp");
            Files.writeString(tmp, GSON.toJson(world));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { Awakened.LOG.error("world.json", e); }
    }

    public static void saveAll() {
        if (server == null) return;
        for (UUID id : DATA.keySet()) save(id);
        try {
            Files.createDirectories(dir());
            Files.writeString(dir().resolve("world.json"), GSON.toJson(world));
        } catch (Exception e) { Awakened.LOG.error("world.json", e); }
    }
}
