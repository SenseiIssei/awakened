package dev.awakened.server.enchants;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Tasks;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Seelengebunden. Beim Tod werden die Items vor dem Fallenlassen aus dem
 * Inventar genommen und danach wieder in dieselben Faecher gelegt: sie liegen
 * also weiter im Inventar des toten Spielers und werden mit ihm gespeichert
 * (Ausloggen im Todesbildschirm, Neustart). Beim Wiederbeleben wandern sie ins
 * neue Inventar (COPY_FROM). Es gibt zu jeder Zeit genau ein Exemplar.
 */
public final class Soulbound {
    private Soulbound() {}

    /** Todesort, zu dem das Seelenlicht eine Minute lang fuehrt. */
    private static final Map<UUID, GlobalPos> GRAVE = new HashMap<>();
    private static final Map<UUID, Long> GUIDE = new HashMap<>();

    /** Alle 10 Ticks: Spur aus Seelenfeuer Richtung Todesort, nur fuer diesen Spieler. */
    static void guide(ServerPlayer p) {
        Long until = GUIDE.get(p.getUUID());
        if (until == null) return;
        GlobalPos g = GRAVE.get(p.getUUID());
        if (g == null || until < Tasks.tick || g.dimension().equals(p.level().dimension()) && g.pos().closerToCenterThan(p.position(), 4)) {
            GUIDE.remove(p.getUUID());
            GRAVE.remove(p.getUUID());
            return;
        }
        if (!g.dimension().equals(p.level().dimension())) return;
        Vec3 from = p.position().add(0, 1.2, 0), d = Vec3.atCenterOf(g.pos()).subtract(from);
        double len = Math.min(6, d.length());
        for (double k = 1; k < len; k += 0.5) {
            Vec3 q = from.add(d.normalize().scale(k));
            p.level().sendParticles(p, ParticleTypes.SOUL_FIRE_FLAME, true, true, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    /** Fuer Tests: fuehrt gerade ein Seelenlicht? */
    public static boolean guiding(UUID id) { return GUIDE.containsKey(id); }

    public record Kept(Map<Integer, ItemStack> slots, List<ItemStack> loose) {}

    private static boolean bound(ItemStack s) {
        return !s.isEmpty() && EData.held(s).containsKey(Ench.SOULBOUND);
    }

    /** Vor Player.dropEquipment: gebundene Items herausnehmen. null = nichts zu tun. */
    public static Kept take(Player pl, ServerLevel l) {
        if (!(pl instanceof ServerPlayer p) || !Cfg.I.enchants.enabled) return null;
        if (l.getGameRules().get(GameRules.KEEP_INVENTORY)) return null;
        Map<Integer, ItemStack> slots = new LinkedHashMap<>();
        List<ItemStack> loose = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!bound(s)) continue;
            inv.setItem(i, ItemStack.EMPTY);
            slots.put(i, s);
        }
        // Auch Cursor und das 2x2-Feld, die sonst beim Entfernen des Spielers auf den Boden fallen.
        ItemStack carried = p.containerMenu.getCarried();
        if (bound(carried)) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
            loose.add(carried);
        }
        Container craft = p.inventoryMenu.getCraftSlots();
        for (int i = 0; i < craft.getContainerSize(); i++) {
            ItemStack s = craft.getItem(i);
            if (!bound(s)) continue;
            craft.setItem(i, ItemStack.EMPTY);
            loose.add(s);
        }
        if (slots.isEmpty() && loose.isEmpty()) return null;
        GRAVE.put(p.getUUID(), GlobalPos.of(l.dimension(), p.blockPosition()));
        Procs.hit(p, Ench.SOULBOUND);
        Vec3 c = p.position().add(0, 1, 0);
        Fx.sphere(l, c, 1.2, ParticleTypes.SOUL_FIRE_FLAME, 40);
        Fx.snd(l, c, SoundEvents.SOUL_ESCAPE, 1.6f, 0.6f);
        return new Kept(slots, loose);
    }

    /** Nach Player.dropEquipment: zurueck in die alten Faecher. */
    public static void restore(Player pl, Kept k) {
        if (k == null) return;
        Inventory inv = pl.getInventory();
        for (Map.Entry<Integer, ItemStack> e : k.slots.entrySet()) {
            if (inv.getItem(e.getKey()).isEmpty()) inv.setItem(e.getKey(), e.getValue());
            else k.loose.add(e.getValue());
        }
        for (ItemStack s : k.loose) put(inv, s);
    }

    private static void put(Inventory inv, ItemStack s) {
        int free = inv.getFreeSlot();
        if (free >= 0) inv.setItem(free, s);
        else if (inv.player instanceof ServerPlayer p) p.spawnAtLocation(p.level(), s);
    }

    /** ServerPlayerEvents.COPY_FROM: Items vom alten zum neuen Spieler bewegen. */
    public static void copy(ServerPlayer from, ServerPlayer to, boolean alive) {
        if (alive) return;
        if (GRAVE.containsKey(from.getUUID())) GUIDE.put(from.getUUID(), Tasks.tick + 1200);
        Inventory a = from.getInventory(), b = to.getInventory();
        for (int i = 0; i < a.getContainerSize(); i++) {
            ItemStack s = a.getItem(i);
            // Bewusst ohne Blick auf "abgeschaltet": was behalten wurde, geht nie verloren.
            if (s.isEmpty() || !EData.read(s).containsKey(Ench.SOULBOUND)) continue;
            ItemStack there = b.getItem(i);
            if (there == s) continue; // keepInventory: Vanilla hat schon alles uebernommen
            a.setItem(i, ItemStack.EMPTY);
            if (there.isEmpty()) b.setItem(i, s);
            else if (!b.add(s)) Tasks.later(1, () -> Apply.give(to, s)); // Position steht hier noch nicht fest
        }
    }
}
