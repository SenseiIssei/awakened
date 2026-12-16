package dev.awakened.server.admin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Das Inventar eines anderen Spielers als Truhe mit 5 Reihen, live und
 * veraenderbar. Reihe 1 bis 3 = Rucksack, Reihe 4 = Schnellleiste,
 * Reihe 5 = Ruestung (Kopf bis Fuesse) und Zweithand. Die letzten vier
 * Felder sind eine Ablage: was dort hineinkommt, landet beim Spieler.
 */
final class InvView implements Container {
    static final int SIZE = 45;
    private final ServerPlayer target;
    private final Inventory inv;

    InvView(ServerPlayer target) {
        this.target = target;
        this.inv = target.getInventory();
    }

    /** Feld der Truhe -> Feld im Inventar, oder -1 fuer die Ablage. */
    private static int map(int slot) {
        if (slot < 27) return slot + 9;
        if (slot < 36) return slot - 27;
        if (slot < 40) return 39 - (slot - 36); // Kopf zuerst
        if (slot == 40) return 40;
        return -1;
    }

    @Override public int getContainerSize() { return SIZE; }

    @Override public boolean isEmpty() { return inv.isEmpty(); }

    @Override public ItemStack getItem(int slot) {
        int i = map(slot);
        return i < 0 ? ItemStack.EMPTY : inv.getItem(i);
    }

    @Override public ItemStack removeItem(int slot, int n) {
        int i = map(slot);
        return i < 0 ? ItemStack.EMPTY : inv.removeItem(i, n);
    }

    @Override public ItemStack removeItemNoUpdate(int slot) {
        int i = map(slot);
        return i < 0 ? ItemStack.EMPTY : inv.removeItemNoUpdate(i);
    }

    @Override public void setItem(int slot, ItemStack s) {
        int i = map(slot);
        if (i >= 0) { inv.setItem(i, s); return; }
        // Ablage: sofort weiter an den Spieler, Rest fallen lassen.
        if (!s.isEmpty() && !inv.add(s) && !s.isEmpty()) target.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    @Override public void setChanged() { inv.setChanged(); }

    @Override public boolean stillValid(Player p) { return !target.isRemoved() && !target.hasDisconnected(); }

    @Override public void clearContent() {}
}
