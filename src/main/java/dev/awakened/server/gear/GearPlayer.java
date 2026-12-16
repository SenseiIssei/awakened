package dev.awakened.server.gear;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Sammlung je Spieler: world/awakened/gear/&lt;uuid&gt;.json. */
public final class GearPlayer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, GearPlayer> DATA = new HashMap<>();

    /** Alt: Id -> Nummer der Seltenheit aus der Zeit mit fuenf Stufen. Wird beim Laden uebernommen. */
    public Map<String, Integer> found;
    /** Gefundene Teile: Id -> beste Seltenheit (Name). */
    public Map<String, String> best = new HashMap<>();
    /** Frische Beute bis zu dieser Seltenheit gleich zerlegen ("" = aus). */
    public String autoSalvage = "";
    /** Zaehler der Schmiede. */
    public Map<String, Integer> counters = new HashMap<>();

    private transient boolean dirty;

    public static GearPlayer get(ServerPlayer p) { return DATA.computeIfAbsent(p.getUUID(), GearPlayer::load); }

    public boolean has(String id) { return best.containsKey(id); }

    /** Beste gefundene Seltenheit oder null. */
    Rarity best(String id) { return Rarity.parse(best.get(id), null); }

    /** Bis zu welcher Seltenheit frische Beute zerlegt wird, null = aus. */
    Rarity autoSalvage() { return Rarity.parse(autoSalvage, null); }

    void autoSalvage(Rarity r) {
        autoSalvage = r == null ? "" : r.name();
        dirty = true;
    }

    /** Merkt sich einen Fund. true = dieses Teil ist neu in der Sammlung. */
    boolean mark(GearItem g) {
        Rarity old = best(g.def().id);
        if (old != null && old.atLeast(g.rarity())) return false;
        best.put(g.def().id, g.rarity().name());
        dirty = true;
        return old == null;
    }

    /** Admin: ganze Sammlung freischalten (hoechste Seltenheit). */
    public void unlockAll() {
        for (GearDef d : GearDb.ITEMS.values()) if (!d.admin) best.put(d.id, Rarity.URZEITLICH.name());
        dirty = true;
    }

    void count(String k) {
        counters.merge(k, 1, Integer::sum);
        dirty = true;
    }

    private static Path file(UUID id) { return Store.dir().resolve("gear").resolve(id + ".json"); }

    private static GearPlayer load(UUID id) {
        try {
            Path f = file(id);
            if (Files.exists(f)) {
                GearPlayer d = GSON.fromJson(Files.readString(f), GearPlayer.class);
                if (d != null) {
                    if (d.best == null) d.best = new HashMap<>();
                    if (d.found != null) {
                        for (var e : d.found.entrySet()) if (e.getValue() != null) d.best.putIfAbsent(e.getKey(), Rarity.legacy(e.getValue()).name());
                        d.found = null;
                        d.dirty = true;
                    }
                    if (d.autoSalvage == null) d.autoSalvage = "";
                    if (d.counters == null) d.counters = new HashMap<>();
                    return d;
                }
            }
        } catch (Exception e) { Awakened.LOG.error("[Ausruestung] Sammlung " + id, e); }
        return new GearPlayer();
    }

    static void save(UUID id) {
        GearPlayer d = DATA.get(id);
        if (d == null || !d.dirty) return;
        try {
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            d.dirty = false;
        } catch (Exception e) { Awakened.LOG.error("[Ausruestung] Sammlung speichern " + id, e); }
    }

    static void unload(UUID id) {
        save(id);
        DATA.remove(id);
    }

    static void saveAll() {
        for (UUID id : DATA.keySet()) save(id);
    }
}
