package dev.awakened.server.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/**
 * /pv [1-32]: private Lager mit je 54 Plaetzen, nur fuer Ops. Der Inhalt haengt am
 * Spieler (wird mit seinen Spielerdaten gespeichert) und bleibt beim Tod.
 */
public final class Vault {
    private Vault() {}

    static final int SIZE = 54;

    private record Cell(int slot, ItemStack item) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Cell::slot), ItemStack.CODEC.fieldOf("item").forGetter(Cell::item)).apply(i, Cell::new));
    }

    /** Seite 1 aus der ersten Fassung (eine einzige Seite). */
    private static final AttachmentType<List<Cell>> OLD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Awakened.ID, "vault"),
            b -> b.persistent(Cell.CODEC.listOf()).copyOnDeath());
    private static final AttachmentType<Map<String, List<Cell>>> TYPE = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Awakened.ID, "vaults"),
            b -> b.persistent(Codec.unboundedMap(Codec.STRING, Cell.CODEC.listOf())).copyOnDeath());
    static final int PAGES = 32;

    private static Map<String, List<Cell>> pages(ServerPlayer p) {
        Map<String, List<Cell>> m = new HashMap<>(p.getAttachedOrElse(TYPE, Map.of()));
        List<Cell> old = p.getAttached(OLD);
        if (old != null) {
            if (!old.isEmpty()) m.merge("1", old, (a, b) -> { List<Cell> l = new ArrayList<>(a); l.addAll(b); return l; });
            p.removeAttached(OLD);
            p.setAttached(TYPE, m);
        }
        return m;
    }

    /** Besitz: verfallene Teile aus allen Lagerseiten nehmen. */
    static int purge(ServerPlayer p) {
        Map<String, List<Cell>> m = pages(p);
        if (m.isEmpty()) return 0;
        int n = 0;
        Map<String, List<Cell>> out = new HashMap<>();
        for (var e : m.entrySet()) {
            List<Cell> keep = new ArrayList<>();
            for (Cell c : e.getValue()) if (!Besitz.purge(c.item())) keep.add(c);
            n += e.getValue().size() - keep.size();
            out.put(e.getKey(), keep);
        }
        p.setAttached(TYPE, out);
        return n;
    }

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            for (String n : new String[]{"pv", "lager"})
                d.register(Commands.literal(n).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> { open(c.getSource().getPlayerOrException(), 1); return 1; })
                        .then(Commands.argument("nr", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, PAGES))
                                .executes(c -> { open(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "nr")); return 1; })));
        });
    }

    public static void open(ServerPlayer p, int page) {
        SimpleContainer box = new SimpleContainer(SIZE);
        for (Cell c : pages(p).getOrDefault(String.valueOf(page), List.of())) if (c.slot() >= 0 && c.slot() < SIZE) box.setItem(c.slot(), c.item().copy());
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(MenuType.GENERIC_9x6, id, inv, box, 6) {
            @Override public void removed(Player player) {
                super.removed(player);
                save(p, page, box);
            }
        }, Component.empty().append(Msg.t("Privates Lager", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)).append(Component.literal(" " + page + "/" + PAGES).withStyle(ChatFormatting.GRAY))));
        Msg.privateSound(p, SoundEvents.ENDER_CHEST_OPEN, 0.6f, 1.1f);
    }

    private static void save(ServerPlayer p, int page, SimpleContainer box) {
        List<Cell> l = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (!box.getItem(i).isEmpty()) l.add(new Cell(i, box.getItem(i).copy()));
        Map<String, List<Cell>> m = pages(p);
        if (l.isEmpty()) m.remove(String.valueOf(page)); else m.put(String.valueOf(page), l);
        p.setAttached(TYPE, m);
    }
}
