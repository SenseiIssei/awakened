package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Store;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Wem ein Teil gehoert: beim ersten Auftauchen im Inventar bekommt jedes Teil
 * den Spieler als Besitzer ("own") und dessen aktuelle Epoche ("ep").
 *
 * Verliert jemand gegen Kagerou, steigt seine Epoche. Ab dann gilt jedes
 * Teil mit seiner alten Epoche als verfallen und wird entfernt, wo immer es
 * auftaucht: sofort in allem, was gerade geladen ist, spaeter beim Laden eines
 * Chunks, eines Objekts, eines Spielers oder seines Rucksacks. So muss nie die
 * ganze Welt auf einmal durchsucht werden.
 *
 * Admin-Teile (Drachenkaiser) und gebundene Siegerteile verfallen nie.
 */
public final class Besitz {
    private Besitz() {}

    static final String OWN = "own", EP = "ep", BIND = "bind";

    /** Hat der Fall ueberhaupt schon einmal stattgefunden? Sonst spart man sich jede Suche. */
    private static boolean any() { return !Store.world.gearEpoch.isEmpty(); }

    public static int epoch(UUID id) { return Store.world.gearEpoch.getOrDefault(id.toString(), 0); }

    /**
     * Beim Laden darf nichts veraendert werden: ein Behaelter meldet seine
     * Aenderung an den Chunk, der in diesem Moment noch nicht fertig ist, und
     * der Server wartet auf sich selbst. Darum erst im naechsten Takt.
     */
    private record Later(ServerLevel l, long chunk, Entity e) {}
    private static final java.util.ArrayDeque<Later> LATER = new java.util.ArrayDeque<>();

    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> { if (!generated && any()) LATER.add(new Later(level, chunk.getPos().pack(), null)); });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> { if (any() && (e instanceof ItemEntity || e instanceof ItemFrame || e instanceof Container || e instanceof LivingEntity && !(e instanceof ServerPlayer))) LATER.add(new Later(level, 0, e)); });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> { if (any()) player(h.player); });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> drain());
    }

    private static void drain() {
        // Hoechstens 400 je Takt, damit ein Teleport in neues Gebiet nicht ruckelt.
        for (int i = 0; i < 400 && !LATER.isEmpty(); i++) {
            Later x = LATER.poll();
            if (x.e != null) { if (!x.e.isRemoved()) entity(x.e); continue; }
            LevelChunk ch = x.l.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(x.chunk), net.minecraft.world.level.ChunkPos.getZ(x.chunk));
            if (ch != null) chunk(ch);
        }
    }

    // ---------------------------------------------------------------- Kennung

    /** Besitzer setzen, falls noch keiner drauf ist. Admin-Teile bleiben ohne. */
    static void stamp(ServerPlayer p, ItemStack s, GearItem g) {
        if (g.def().isAdmin()) return;
        CompoundTag t = GearData.tag(s);
        if (t.contains(OWN)) return;
        String id = p.getUUID().toString();
        int ep = epoch(p.getUUID());
        GearData.edit(s, x -> { x.putString(OWN, id); x.putInt(EP, ep); });
    }

    /** Besitzer setzen fuer Beute, die nie durch ein Inventar geht (Abholkiste, Rucksack des Wesens). */
    public static void stamp(UUID owner, ItemStack s) {
        if (owner == null || s.isEmpty() || !s.has(DataComponents.CUSTOM_DATA)) return;
        GearItem g = GearData.read(s);
        if (g == null || g.def().isAdmin()) return;
        CompoundTag t = GearData.tag(s);
        if (t.contains(OWN)) return;
        int ep = epoch(owner);
        GearData.edit(s, x -> { x.putString(OWN, owner.toString()); x.putInt(EP, ep); });
    }

    /** Siegerteil: gehoert fest diesem Spieler und verfaellt nie. */
    public static void bind(ItemStack s, ServerPlayer p) {
        GearData.edit(s, x -> { x.putString(OWN, p.getUUID().toString()); x.putInt(EP, epoch(p.getUUID())); x.putBoolean(BIND, true); });
    }

    public static UUID owner(ItemStack s) {
        String o = GearData.tag(s).getStringOr(OWN, "");
        try { return o.isEmpty() ? null : UUID.fromString(o); } catch (Exception e) { return null; }
    }

    static boolean bound(ItemStack s) { return GearData.tag(s).getBooleanOr(BIND, false); }

    /** Ist dieses Teil verfallen? */
    public static boolean dead(ItemStack s) {
        if (s.isEmpty() || !any() || !s.has(DataComponents.CUSTOM_DATA)) return false;
        CompoundTag t = GearData.tag(s);
        String o = t.getStringOr(OWN, "");
        if (o.isEmpty() || t.getBooleanOr(BIND, false)) return false;
        Integer now = Store.world.gearEpoch.get(o);
        return now != null && t.getIntOr(EP, 0) < now;
    }

    // ---------------------------------------------------------------- Entfernen

    /**
     * Einen Stapel pruefen. Kisten und Buendel darin werden gleich mit
     * gesaeubert. true = der Stapel selbst ist verfallen und muss weg.
     */
    public static boolean purge(ItemStack s) {
        if (s.isEmpty() || !any()) return false;
        if (dead(s)) return true;
        ItemContainerContents c = s.get(DataComponents.CONTAINER);
        if (c != null && c != ItemContainerContents.EMPTY) {
            List<ItemStack> items = new ArrayList<>(c.itemCopies().toList());
            boolean changed = false;
            for (int i = 0; i < items.size(); i++) if (purge(items.get(i))) { items.set(i, ItemStack.EMPTY); changed = true; }
            // Auch verschachtelt Gesaeubertes muss zurueck in die Kiste.
            s.set(DataComponents.CONTAINER, c.copyWithContents(items.stream()));
            if (changed) count++;
        }
        BundleContents b = s.get(DataComponents.BUNDLE_CONTENTS);
        if (b != null && !b.isEmpty()) {
            List<ItemStack> items = new ArrayList<>(b.itemCopies().toList());
            int before = items.size();
            items.removeIf(Besitz::purge);
            s.set(DataComponents.BUNDLE_CONTENTS, b.copyWithContents(items.stream()));
            if (items.size() != before) count++;
        }
        return false;
    }

    /** Alles Verfallene aus einem Behaelter nehmen; liefert die Zahl. */
    public static int purge(Container box) {
        if (!any()) return 0;
        int n = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty()) continue;
            if (purge(s)) { box.setItem(i, ItemStack.EMPTY); n++; }
        }
        if (n > 0) box.setChanged();
        return n;
    }

    /** Zaehler fuer verfallene Teile in Kisten und Buendeln (nur fuer die Meldung). */
    private static int count;

    private static void chunk(LevelChunk ch) {
        for (BlockEntity be : List.copyOf(ch.getBlockEntities().values())) {
            if (!(be instanceof Container box)) continue;
            // Noch ungewuerfelte Beute enthaelt nichts von Spielern; getItem wuerde sie auspacken.
            if (be instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null) continue;
            try { purge(box); } catch (Exception e) { Awakened.LOG.error("[Besitz] Behaelter " + be.getBlockPos(), e); }
        }
    }

    private static void entity(Entity e) {
        try {
            if (e instanceof ItemEntity it) {
                if (purge(it.getItem())) it.discard();
            } else if (e instanceof ItemFrame f) {
                if (purge(f.getItem())) f.setItem(ItemStack.EMPTY);
            } else if (e instanceof LivingEntity le && !(e instanceof ServerPlayer)) {
                for (EquipmentSlot slot : EquipmentSlot.values()) if (purge(le.getItemBySlot(slot))) le.setItemSlot(slot, ItemStack.EMPTY);
            }
            if (e instanceof Container box && !(e instanceof LivingEntity)) purge(box);
        } catch (Exception ex) { Awakened.LOG.error("[Besitz] Objekt", ex); }
    }

    /** Alles, was zu einem Spieler gehoert und mit ihm geladen ist. */
    static int player(ServerPlayer p) {
        int n = purge(p.getInventory()) + purge(p.getEnderChestInventory());
        if (purge(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        n += Armory.purge(p) + Vault.purge(p);
        Container pack = dev.awakened.server.pets.PetData.packOf(p.getUUID());
        if (pack != null) n += purge(pack);
        return n;
    }

    // ---------------------------------------------------------------- Verfall

    /**
     * Alle bisher verdienten Teile dieses Spielers verfallen lassen. Sofort
     * durchsucht wird alles Geladene; der Rest faellt beim Laden heraus.
     */
    public static int revoke(MinecraftServer server, UUID id) {
        Store.world.gearEpoch.merge(id.toString(), 1, Integer::sum);
        Store.saveAll();
        count = 0;
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) n += player(p);
        for (ServerLevel l : server.getAllLevels()) {
            for (Entity e : l.getAllEntities()) entity(e);
            // Alle gerade geladenen Chunks; der Rest faellt beim naechsten Laden heraus.
            l.getChunkSource().chunkMap.forEachReadyToSendChunk(Besitz::chunk);
        }
        n += dev.awakened.server.core.Collect.purgeAll();
        Awakened.LOG.info("[Besitz] Teile von {} verfallen: {} sofort entfernt, {} Kisten/Buendel gesaeubert", id, n, count);
        return n + count;
    }
}
