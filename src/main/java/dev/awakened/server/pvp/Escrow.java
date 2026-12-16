package dev.awakened.server.pvp;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Store;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Duell-Treuhand: Inventar vor dem Kampf und Einsatz liegen sofort auf der Platte,
 * damit bei Absturz, Abmelden oder Neustart nichts verloren geht. Ohne laufendes
 * Duell gibt der naechste Login alles zurueck.
 */
final class Escrow {
    private Escrow() {}

    static MinecraftServer server;

    private static Path file(UUID id) { return Store.dir().resolve("duel").resolve(id + ".nbt"); }

    static boolean has(UUID id) { return Files.exists(file(id)); }

    private static CompoundTag read(UUID id) {
        Path f = file(id);
        if (!Files.exists(f)) return new CompoundTag();
        try { return NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()); } catch (Exception e) {
            Awakened.LOG.error("Duell-Treuhand lesen " + id, e);
            try { Files.copy(f, f.resolveSibling(id + ".kaputt-" + System.currentTimeMillis() + ".nbt")); } catch (Exception ignored) {}
            return new CompoundTag();
        }
    }

    private static void write(UUID id, CompoundTag t) {
        try {
            Path f = file(id);
            if (t.isEmpty()) { Files.deleteIfExists(f); return; }
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".nbt.tmp");
            NbtIo.writeCompressed(t, tmp);
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { Awakened.LOG.error("Duell-Treuhand speichern " + id, e); }
    }

    private static ListTag encode(List<ItemStack> l, boolean slots) {
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ListTag out = new ListTag();
        for (int i = 0; i < l.size(); i++) {
            ItemStack s = l.get(i);
            if (s == null || s.isEmpty()) continue;
            int slot = i;
            ItemStack.CODEC.encodeStart(ops, s).resultOrPartial(e -> Awakened.LOG.warn("Duell-Treuhand: {}", e)).ifPresent(t -> {
                CompoundTag c = new CompoundTag();
                c.put("i", t);
                if (slots) c.putInt("s", slot);
                out.add(c);
            });
        }
        return out;
    }

    private static List<ItemStack> decode(ListTag l, int size) {
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<ItemStack> out = new ArrayList<>();
        if (size > 0) for (int i = 0; i < size; i++) out.add(ItemStack.EMPTY);
        for (var x : l) {
            if (!(x instanceof CompoundTag c)) continue;
            var t = c.get("i");
            if (t == null) continue;
            ItemStack.CODEC.parse(ops, t).resultOrPartial(e -> Awakened.LOG.warn("Duell-Treuhand: {}", e)).ifPresent(s -> {
                int slot = c.getIntOr("s", -1);
                if (size > 0 && slot >= 0 && slot < size) out.set(slot, s); else out.add(s);
            });
        }
        return out;
    }

    // ---------------------------------------------------------------- Inventar

    /** Ganzes Inventar sichern (nur, wenn noch keine Sicherung da ist). */
    static void saveInv(ServerPlayer p) {
        CompoundTag t = read(p.getUUID());
        if (t.contains("inv")) return;
        Inventory inv = p.getInventory();
        List<ItemStack> l = new ArrayList<>(inv.getContainerSize());
        for (int i = 0; i < inv.getContainerSize(); i++) l.add(inv.getItem(i).copy());
        t.put("inv", encode(l, true));
        t.putInt("n", inv.getContainerSize());
        t.putInt("xp", p.experienceLevel);
        write(p.getUUID(), t);
    }

    /** Gesichertes Inventar zurueck, ohne die Sicherung zu loeschen (zwischen Runden). */
    static void loadInv(ServerPlayer p) {
        CompoundTag t = read(p.getUUID());
        if (!t.contains("inv")) return;
        Inventory inv = p.getInventory();
        List<ItemStack> l = decode(t.getListOrEmpty("inv"), t.getIntOr("n", inv.getContainerSize()));
        for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, i < l.size() ? l.get(i) : ItemStack.EMPTY);
        p.containerMenu.broadcastChanges();
        p.inventoryMenu.broadcastChanges();
    }

    /** Am Ende: Inventar zurueck und Sicherung weg. */
    static void restoreInv(ServerPlayer p) {
        CompoundTag t = read(p.getUUID());
        if (!t.contains("inv")) return;
        loadInv(p);
        t.remove("inv");
        t.remove("n");
        t.remove("xp");
        write(p.getUUID(), t);
    }

    // ---------------------------------------------------------------- Einsatz

    static List<ItemStack> stake(UUID id) { return decode(read(id).getListOrEmpty("stake"), 0); }

    static void setStake(UUID id, List<ItemStack> l) {
        CompoundTag t = read(id);
        if (l.isEmpty()) t.remove("stake"); else t.put("stake", encode(l, false));
        write(id, t);
    }

    /** Einsatz herausnehmen (Datei behaelt den Rest). */
    static List<ItemStack> takeStake(UUID id) {
        List<ItemStack> l = stake(id);
        setStake(id, List.of());
        return l;
    }

    /** Beim Login ohne laufendes Duell: alles zurueck. */
    static void refund(ServerPlayer p) {
        if (!has(p.getUUID())) return;
        restoreInv(p);
        List<ItemStack> s = takeStake(p.getUUID());
        if (!s.isEmpty()) Collect.add(p.getUUID(), s);
    }
}
