package dev.awakened.server.pets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wesen eines Spielers: world/awakened/pets/<uuid>.json. Gespeichert
 * beim Verlassen, beim Welt-Speichern (gleicher Takt wie die Spielerdaten,
 * damit Rucksack und Inventar zusammenpassen), alle 5 Minuten und beim Stopp.
 */
public final class PetData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, PetData> DATA = new HashMap<>();
    static MinecraftServer server;

    public static final int PACK_SIZE = 27;

    /** Ein Wesen. */
    public static final class Pet {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public String species = "moosling";
        public String name = "";
        public int level = 1;
        public long xp;
        public int stage = 1;
        public boolean shiny;
        public int affection = 10;
        public int points;
        public int kraft, glueck, tempo, sammeln;
        public long caught = System.currentTimeMillis();
        public long kills, looted;
        /** Zeitstempel (ms) fuer Fuettern und Streicheln. */
        public long fedAt, pettedAt;

        public Species sp() {
            Species s = Species.byId(species);
            return s == null ? Species.MOOSLING : s;
        }

        public String displayName() { return name == null || name.isBlank() ? sp().title : name; }
    }

    /** Ein Ei im Brutkasten. */
    public static final class Egg {
        public String species = "moosling";
        public boolean shiny;
        public double progress;
        public Egg() {}
        public Egg(String species, boolean shiny) { this.species = species; this.shiny = shiny; }
        public Species sp() { Species s = Species.byId(species); return s == null ? Species.MOOSLING : s; }
        public double need() { return Math.max(1, sp().rarity.hatch * PetCfg.I.hatching.needFactor); }
    }

    public static final class Settings {
        public boolean autoLoot = true;
        /** alles, wertvoll, exp */
        public String filter = "alles";
        public boolean fight = true;
        public boolean nameTag = true;
        public boolean sounds = true;
    }

    public List<Pet> pets = new ArrayList<>();
    public String active = "";
    /** Ist das aktive Wesen gerufen? */
    public boolean out = true;
    public int essence;
    public Settings settings = new Settings();
    public Set<String> discovered = new LinkedHashSet<>();
    public List<Egg> eggs = new ArrayList<>();
    /** Rucksack: je Platz ein Item (JSON) oder null. */
    public List<JsonElement> pack = new ArrayList<>();
    /** Nicht lesbare Items (z. B. nach einem Update), werden aufgehoben statt geloescht. */
    public List<JsonElement> packBroken = new ArrayList<>();

    public transient PackBox box;
    public transient int lastCm = -1;
    public transient double walkedCm;
    public transient long fullMsgAt;

    /** Rucksack-Inhalt als echter Behaelter. */
    public static final class PackBox extends SimpleContainer {
        private final UUID owner;
        private PackBox(UUID owner) { super(PACK_SIZE); this.owner = owner; }

        /** Nur der Besitzer, und nur solange genau dieser Behaelter geladen ist. */
        @Override
        public boolean stillValid(Player p) {
            PetData d = DATA.get(owner);
            return p.getUUID().equals(owner) && d != null && d.box == this && p.isAlive();
        }
    }

    public Pet activePet() {
        if (active == null || active.isEmpty()) return null;
        return pet(active);
    }

    public Pet pet(String id) {
        for (Pet p : pets) if (p.id.equals(id)) return p;
        return null;
    }

    /** Rucksackgroesse nach Stufe des aktiven Wesens (9, 18, 27). */
    public int capacity() {
        Pet p = activePet();
        return p == null ? 9 : 9 * Math.max(1, Math.min(3, p.stage));
    }

    /** Sichtbare Reihen: Platz des aktiven Wesens, mindestens aber alles, worin noch etwas liegt. */
    public int rows() {
        int rows = capacity() / 9;
        for (int i = 0; i < PACK_SIZE; i++) if (!box.getItem(i).isEmpty()) rows = Math.max(rows, i / 9 + 1);
        return rows;
    }

    /** Legt so viel wie moeglich ab und gibt den Rest zurueck (das Original bleibt unveraendert). */
    public ItemStack stow(ItemStack in) {
        ItemStack rest = in.copy();
        dev.awakened.server.gear.Besitz.stamp(box.owner, rest);
        int cap = capacity();
        for (int i = 0; i < cap && !rest.isEmpty(); i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, rest)) continue;
            int n = Math.min(rest.getCount(), Math.min(s.getMaxStackSize(), box.getMaxStackSize()) - s.getCount());
            if (n <= 0) continue;
            s.grow(n);
            rest.shrink(n);
        }
        for (int i = 0; i < cap && !rest.isEmpty(); i++) {
            if (box.getItem(i).isEmpty()) box.setItem(i, rest.split(Math.min(rest.getMaxStackSize(), rest.getCount())));
        }
        box.setChanged();
        return rest;
    }

    // ---------------------------------------------------------------- Laden und Speichern

    /** Schon geladen oder null (laedt nicht nach). */
    public static PetData loaded(UUID id) { return DATA.get(id); }

    /** Rucksack eines geladenen Wesens (fuer gear/Besitz), sonst null. */
    public static net.minecraft.world.Container packOf(UUID id) { PetData d = DATA.get(id); return d == null ? null : d.box; }

    public static PetData get(ServerPlayer p) {
        PetData d = DATA.get(p.getUUID());
        if (d != null) return d;
        if (server == null) server = p.level().getServer();
        d = load(p.getUUID());
        DATA.put(p.getUUID(), d);
        return d;
    }

    private static Path file(UUID id) { return Store.dir().resolve("pets").resolve(id + ".json"); }

    private static PetData load(UUID id) {
        PetData d = null;
        Path f = file(id);
        if (Files.exists(f)) {
            try {
                d = GSON.fromJson(Files.readString(f), PetData.class);
                if (d == null) throw new IllegalStateException("leer");
            } catch (Exception e) {
                Awakened.LOG.error("[Wesen] Daten " + id + " unlesbar, Kopie wird behalten", e);
                try {
                    Files.copy(f, f.resolveSibling(id + ".broken-" + System.currentTimeMillis() + ".json"));
                } catch (Exception ex) { Awakened.LOG.error("[Wesen] Sicherung", ex); }
                d = null;
            }
        }
        if (d == null) d = new PetData();
        d.repair();
        d.box = new PackBox(id);
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (int i = 0; i < d.pack.size(); i++) {
            JsonElement el = d.pack.get(i);
            if (el == null || el.isJsonNull() || (el instanceof JsonObject o && o.isEmpty())) continue;
            ItemStack s = null;
            try { s = ItemStack.CODEC.parse(ops, el).result().orElse(null); } catch (Exception e) { Awakened.LOG.error("[Wesen] Rucksack-Item", e); }
            if (s == null || s.isEmpty()) {
                Awakened.LOG.warn("[Wesen] Rucksack von {}: Item nicht lesbar, wird aufgehoben: {}", id, el);
                d.packBroken.add(el);
            } else if (i < PACK_SIZE) d.box.setItem(i, s);
            else d.packBroken.add(el);
        }
        dev.awakened.server.gear.Besitz.purge(d.box);
        return d;
    }

    private void repair() {
        if (pets == null) pets = new ArrayList<>();
        if (active == null) active = "";
        if (settings == null) settings = new Settings();
        if (settings.filter == null) settings.filter = "alles";
        if (discovered == null) discovered = new LinkedHashSet<>();
        if (eggs == null) eggs = new ArrayList<>();
        if (pack == null) pack = new ArrayList<>();
        if (packBroken == null) packBroken = new ArrayList<>();
        pets.removeIf(p -> p == null);
        eggs.removeIf(e -> e == null);
        Set<String> ids = new LinkedHashSet<>();
        for (Pet p : pets) {
            if (p.id == null || p.id.isEmpty()) p.id = UUID.randomUUID().toString().substring(0, 8);
            while (!ids.add(p.id)) p.id = UUID.randomUUID().toString().substring(0, 8);
            p.level = Math.max(1, p.level);
            p.stage = Math.max(1, Math.min(3, p.stage));
            p.affection = Math.max(0, Math.min(100, p.affection));
        }
        if (activePet() == null) active = "";
    }

    private void encodePack() {
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<JsonElement> out = new ArrayList<>();
        for (int i = 0; i < PACK_SIZE; i++) {
            ItemStack s = box.getItem(i);
            JsonElement el = JsonNull.INSTANCE;
            if (!s.isEmpty()) {
                var r = ItemStack.CODEC.encodeStart(ops, s);
                el = r.result().orElse(JsonNull.INSTANCE);
                if (r.isError()) Awakened.LOG.error("[Wesen] Rucksack-Item nicht speicherbar: {} ({})", s, r.error().map(Object::toString).orElse(""));
            }
            out.add(el);
        }
        pack = out;
    }

    public static boolean save(UUID id) {
        PetData d = DATA.get(id);
        if (d == null || server == null) return true;
        // Wer nie ein Wesen oder Ei hatte, braucht keine Datei.
        if (d.pets.isEmpty() && d.eggs.isEmpty() && d.discovered.isEmpty() && d.essence == 0 && d.box.isEmpty() && d.packBroken.isEmpty() && !Files.exists(file(id))) return true;
        try {
            d.encodePack();
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".json.tmp");
            Files.writeString(tmp, GSON.toJson(d));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (Exception e) {
            Awakened.LOG.error("[Wesen] Speichern " + id, e);
            return false;
        }
    }

    /** Bleibt im Speicher, wenn das Schreiben fehlschlaegt (naechster Versuch beim naechsten Speichern). */
    public static void unload(UUID id) {
        if (save(id)) DATA.remove(id);
    }

    public static void saveAll() {
        for (UUID id : new ArrayList<>(DATA.keySet())) save(id);
    }

    static void clear() { DATA.clear(); }
}
