package dev.awakened.server.core;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Truhen-Menue als Oberflaeche: Items als Knoepfe, nichts laesst sich
 * herausnehmen. Ein Klick ruft den Handler des Feldes auf.
 */
public class Gui {
    public record Click(ServerPlayer player, int button, ContainerInput input, Gui gui) {
        public boolean right() { return button == 1; }
        public boolean shift() { return input == ContainerInput.QUICK_MOVE; }
    }

    private final int rows;
    private final Component title;
    private final SimpleContainer box;
    private final Map<Integer, Consumer<Click>> handlers = new HashMap<>();

    public Gui(int rows, Component title) {
        this.rows = Math.max(1, Math.min(6, rows));
        this.title = title;
        this.box = new SimpleContainer(this.rows * 9);
    }

    public int size() { return rows * 9; }

    public Gui set(int slot, ItemStack item, Consumer<Click> onClick) {
        if (slot < 0 || slot >= size()) return this;
        box.setItem(slot, item);
        if (onClick != null) handlers.put(slot, onClick); else handlers.remove(slot);
        return this;
    }

    public Gui set(int slot, ItemStack item) { return set(slot, item, null); }

    /** Klick auf ein Feld im eigenen Inventar (Index im Spieler-Inventar), z. B. um etwas als Einsatz hineinzulegen. */
    private java.util.function.BiConsumer<ServerPlayer, Integer> inv;
    public Gui onInventory(java.util.function.BiConsumer<ServerPlayer, Integer> f) { this.inv = f; return this; }

    /** Wird beim Schliessen gerufen (auch per Esc). */
    private Consumer<ServerPlayer> closed;
    public Gui onClose(Consumer<ServerPlayer> f) { this.closed = f; return this; }

    /** Rahmen mit Glas fuellen (leere Felder). */
    public Gui fill(ItemStack pane) {
        for (int i = 0; i < size(); i++) if (box.getItem(i).isEmpty()) box.setItem(i, pane.copy());
        return this;
    }

    public Gui fillDefault() {
        return fill(ItemB.of(Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.BLACK)).name(Component.literal(" ")).build());
    }

    public void open(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, this), title));
        Hooks.act(p, "open:" + title.getString());
    }

    private MenuType<ChestMenu> type() {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1; case 2 -> MenuType.GENERIC_9x2; case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4; case 5 -> MenuType.GENERIC_9x5; default -> MenuType.GENERIC_9x6;
        };
    }

    private static final class Menu extends ChestMenu {
        private final Gui gui;

        Menu(int id, Inventory inv, Gui gui) {
            super(gui.type(), id, inv, gui.box, gui.rows);
            this.gui = gui;
        }

        @Override
        public void clicked(int slot, int button, ContainerInput input, Player player) {
            if (player instanceof ServerPlayer sp) {
                if (slot >= 0 && slot < gui.size()) {
                    Consumer<Click> h = gui.handlers.get(slot);
                    if (h != null && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
                        try { h.accept(new Click(sp, button, input, gui)); } catch (Exception e) {
                            dev.awakened.server.Awakened.LOG.error("Menue-Klick", e);
                        }
                    }
                } else if (gui.inv != null && slot >= gui.size() && slot < slots.size() && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
                    try { gui.inv.accept(sp, slots.get(slot).getContainerSlot()); } catch (Exception e) {
                        dev.awakened.server.Awakened.LOG.error("Menue-Klick Inventar", e);
                    }
                }
                sendAllDataToRemote();
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

        @Override
        public boolean stillValid(Player player) { return true; }

        @Override
        public void removed(Player player) {
            // Inhalt gehoert der Oberflaeche, nicht dem Spieler: nichts zurueckgeben.
            setCarried(ItemStack.EMPTY);
            if (gui.closed != null && player instanceof ServerPlayer sp) {
                try { gui.closed.accept(sp); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Menue schliessen", e); }
            }
        }

        @Override
        public Container getContainer() { return gui.box; }
    }
}
