package dev.awakened.server.core;

import dev.awakened.server.Awakened;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Abholkiste (/collect): endlos gross, verfaellt nie. Hier landet Beute, die
 * jemand im Dungeon nicht mehr einsammeln konnte. Alle paar Minuten kommt eine
 * Erinnerung, solange noch etwas darin liegt.
 */
public final class Collect {
    private Collect() {}

    private static final int REMIND = 20 * 60 * 8, PAGE = 45;
    private static final Map<UUID, List<ItemStack>> DATA = new HashMap<>();
    private static MinecraftServer server;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { server = s; DATA.clear(); });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("collect").executes(c -> { open(c.getSource().getPlayerOrException(), 0); return 1; }));
            d.register(Commands.literal("abholen").executes(c -> { open(c.getSource().getPlayerOrException(), 0); return 1; }));
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Tasks.later(100, () -> { if (!h.player.hasDisconnected()) remind(h.player); }));
        Tasks.repeat(REMIND, REMIND, s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!Instances.inInstance(p)) remind(p);
            return true;
        });
    }

    private static Path file(UUID id) { return Store.dir().resolve("collect").resolve(id + ".nbt"); }

    private static List<ItemStack> list(UUID id) {
        return DATA.computeIfAbsent(id, k -> {
            List<ItemStack> out = new ArrayList<>();
            Path f = file(id);
            if (!Files.exists(f) || server == null) return out;
            try {
                var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                for (var t : NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()).getListOrEmpty("items")) {
                    ItemStack.CODEC.parse(ops, t).resultOrPartial(e -> Awakened.LOG.warn("Abholkiste {}: {}", id, e)).ifPresent(out::add);
                }
            } catch (Exception e) {
                // Datei behalten, damit nichts verloren geht
                Awakened.LOG.error("Abholkiste " + id, e);
                try { Files.copy(f, f.resolveSibling(id + ".kaputt-" + System.currentTimeMillis() + ".nbt")); } catch (Exception ignored) {}
            }
            return out;
        });
    }

    private static void save(UUID id) {
        if (server == null) return;
        try {
            var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ListTag l = new ListTag();
            for (ItemStack s : list(id)) ItemStack.CODEC.encodeStart(ops, s).resultOrPartial(e -> Awakened.LOG.warn("Abholkiste {}: {}", id, e)).ifPresent(l::add);
            CompoundTag t = new CompoundTag();
            t.put("items", l);
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(id + ".nbt.tmp");
            NbtIo.writeCompressed(t, tmp);
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { Awakened.LOG.error("Abholkiste speichern " + id, e); }
    }

    /** Besitz: verfallene Teile aus allen Abholkisten nehmen, auch von Spielern, die nicht da sind. */
    public static int purgeAll() {
        Path dir = Store.dir().resolve("collect");
        if (!Files.isDirectory(dir)) return 0;
        int n = 0;
        java.util.Set<UUID> had = new java.util.HashSet<>(DATA.keySet());
        try (var files = Files.list(dir)) {
            for (Path f : files.toList()) {
                String name = f.getFileName().toString();
                if (!name.endsWith(".nbt") || name.contains(".kaputt")) continue;
                UUID id;
                try { id = UUID.fromString(name.substring(0, name.length() - 4)); } catch (Exception e) { continue; }
                List<ItemStack> l = list(id);
                int before = l.size();
                l.removeIf(dev.awakened.server.gear.Besitz::purge);
                n += before - l.size();
                save(id);
                // Kisten von Abwesenden nicht im Speicher behalten.
                if (!had.contains(id)) DATA.remove(id);
            }
        } catch (Exception e) { Awakened.LOG.error("Abholkisten saeubern", e); }
        return n;
    }

    /** Dinge hineinlegen (gleiche werden gestapelt); sofort gespeichert. */
    public static void add(UUID id, Collection<ItemStack> items) {
        List<ItemStack> l = list(id);
        int n = 0;
        for (ItemStack in : items) {
            if (in == null || in.isEmpty()) continue;
            ItemStack s = in.copy();
            dev.awakened.server.gear.Besitz.stamp(id, s);
            n += s.getCount();
            for (ItemStack o : l) {
                if (s.isEmpty()) break;
                if (!ItemStack.isSameItemSameComponents(o, s)) continue;
                int m = Math.min(s.getCount(), o.getMaxStackSize() - o.getCount());
                if (m > 0) { o.grow(m); s.shrink(m); }
            }
            while (!s.isEmpty()) l.add(s.split(Math.min(s.getCount(), s.getMaxStackSize())));
        }
        if (n == 0) return;
        save(id);
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(id);
        if (p != null) Msg.sys(p, link(n + (n == 1 ? " Teil Beute liegt" : " Teile Beute liegen") + " für dich in der Abholkiste: "));
    }

    /** Anzahl der Stapel. */
    public static int size(UUID id) { return list(id).size(); }

    private static Component link(String text) {
        return Component.empty().append(Msg.t(text, ChatFormatting.WHITE)).append(Component.literal("[/collect]").withStyle(st -> st.withColor(ChatFormatting.GOLD).withBold(true).withClickEvent(new ClickEvent.RunCommand("/collect"))));
    }

    private static void remind(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : list(p.getUUID())) n += s.getCount();
        if (n == 0) return;
        Msg.sys(p, link("Vergiss nicht: " + n + (n == 1 ? " Teil liegt" : " Teile liegen") + " noch in deiner Abholkiste. "));
        Msg.privateSound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.5f, 1.2f);
    }

    /** Einen Stapel nehmen; liefert false, wenn das Inventar voll ist. */
    private static boolean take(ServerPlayer p, ItemStack s) {
        List<ItemStack> l = list(p.getUUID());
        int at = -1;
        for (int i = 0; i < l.size(); i++) if (l.get(i) == s) at = i;
        if (at < 0) return true;
        // Auf eine Kopie, denn Inventory.add leert den Stapel (und im Kreativmodus auch bei vollem Inventar).
        if (p.getInventory().getFreeSlot() < 0 && p.getInventory().getSlotWithRemainingSpace(s) < 0) return false;
        ItemStack c = s.copy();
        p.getInventory().add(c);
        if (c.isEmpty()) { l.remove(at); return true; }
        l.set(at, c);
        return false;
    }

    public static void open(ServerPlayer p, int page) {
        List<ItemStack> l = list(p.getUUID());
        int pages = Math.max(1, (l.size() + PAGE - 1) / PAGE), pg = Math.max(0, Math.min(pages - 1, page));
        Gui g = new Gui(6, Msg.t("Abholkiste", ChatFormatting.GOLD, ChatFormatting.BOLD).append(Msg.t("  " + (pg + 1) + "/" + pages, ChatFormatting.DARK_GRAY)));
        for (int i = 0; i < PAGE && pg * PAGE + i < l.size(); i++) {
            ItemStack s = l.get(pg * PAGE + i);
            g.set(i, s.copy(), c -> {
                if (!take(c.player(), s)) Msg.actionbar(c.player(), Msg.t("Dein Inventar ist voll.", ChatFormatting.RED));
                else Msg.privateSound(c.player(), SoundEvents.ITEM_PICKUP, 0.6f, 1.2f);
                save(c.player().getUUID());
                again(c.player(), pg);
            });
        }
        ItemStack pane = ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY)).name(Component.literal(" ")).build();
        for (int i = 45; i < 54; i++) g.set(i, pane.copy());
        if (l.isEmpty()) g.set(22, ItemB.of(Items.BARRIER).name("Die Kiste ist leer", ChatFormatting.GRAY).build());
        if (pg > 0) g.set(45, ItemB.of(Items.ARROW).name("Vorige Seite", ChatFormatting.WHITE).build(), c -> again(c.player(), pg - 1));
        if (pg < pages - 1) g.set(53, ItemB.of(Items.ARROW).name("Nächste Seite", ChatFormatting.WHITE).build(), c -> again(c.player(), pg + 1));
        if (!l.isEmpty()) g.set(49, ItemB.of(Items.HOPPER).name("Alles nehmen", ChatFormatting.GREEN, ChatFormatting.BOLD).lore(l.size() + " Stapel, verfallen nie").build(), c -> {
            for (ItemStack s : new ArrayList<>(list(c.player().getUUID()))) if (!take(c.player(), s) && c.player().getInventory().getFreeSlot() < 0) break;
            save(c.player().getUUID());
            Msg.privateSound(c.player(), SoundEvents.ITEM_PICKUP, 0.8f, 0.9f);
            again(c.player(), pg);
        });
        g.open(p);
    }

    private static void again(ServerPlayer p, int page) { Tasks.later(1, () -> { if (!p.hasDisconnected()) open(p, page); }); }
}
