package dev.awakened.server.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Ruestkammer: eine zweite, eigene Ausruestung samt Inventar fuer Gates. Beim
 * Betreten wird das ganze Inventar getauscht, beim Verlassen zurueck. Beides
 * liegt in den Spielerdaten selbst (Anhang), damit Tausch und Inventar immer
 * gemeinsam gespeichert werden und nichts doppelt oder verloren sein kann.
 * Wer nichts hineinlegt, spielt wie bisher mit seinem normalen Inventar.
 */
public final class Armory {
    private Armory() {}

    /** Plaetze im Spielerinventar: 0 bis 8 Leiste, 9 bis 35 Rucksack, 36 Schuhe, 37 Beine, 38 Brust, 39 Helm, 40 Nebenhand. */
    static final int N = 41, OFF = 40;

    private record Cell(int slot, ItemStack item) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Cell::slot), ItemStack.CODEC.fieldOf("item").forGetter(Cell::item)).apply(i, Cell::new));
    }

    /** active: gerade steckt die Gate-Ausruestung im Inventar, other ist dann das normale Inventar; sonst umgekehrt. */
    private record Data(boolean active, boolean enabled, List<Cell> other) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("active").forGetter(Data::active), Codec.BOOL.fieldOf("enabled").forGetter(Data::enabled),
                Cell.CODEC.listOf().fieldOf("other").forGetter(Data::other)).apply(i, Data::new));
    }

    private static final Data NONE = new Data(false, true, List.of());
    private static final AttachmentType<Data> TYPE = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Awakened.ID, "armory"),
            b -> b.persistent(Data.CODEC).copyOnDeath());

    private static Data data(ServerPlayer p) { return p.getAttachedOrElse(TYPE, NONE); }

    /** Besitz: verfallene Teile aus dem abgelegten Inventar nehmen. */
    static int purge(ServerPlayer p) {
        Data d = p.getAttached(TYPE);
        if (d == null || d.other.isEmpty()) return 0;
        List<Cell> keep = new java.util.ArrayList<>();
        for (Cell c : d.other) if (!Besitz.purge(c.item)) keep.add(c);
        p.setAttached(TYPE, new Data(d.active, d.enabled, keep));
        return d.other.size() - keep.size();
    }

    private static ItemStack[] unpack(List<Cell> l) {
        ItemStack[] out = new ItemStack[N];
        java.util.Arrays.fill(out, ItemStack.EMPTY);
        for (Cell c : l) if (c.slot >= 0 && c.slot < N) out[c.slot] = c.item.copy();
        return out;
    }

    private static List<Cell> pack(ItemStack[] a) {
        List<Cell> l = new ArrayList<>();
        for (int i = 0; i < a.length; i++) if (a[i] != null && !a[i].isEmpty()) l.add(new Cell(i, a[i].copy()));
        return List.copyOf(l);
    }

    // ---------------------------------------------------------------- Auskunft

    public static boolean active(ServerPlayer p) { return data(p).active; }
    public static boolean enabled(ServerPlayer p) { return data(p).enabled; }

    /** Liegt fuer Gates ueberhaupt etwas zum Kaempfen bereit? */
    static boolean ready(ServerPlayer p) {
        Data d = data(p);
        if (d.active || !d.enabled || !Cfg.I.gates.armory) return d.active;
        for (Cell c : d.other) if (c.slot >= 36 || c.slot < 9 && weapon(c.item)) return true;
        return false;
    }

    private static boolean weapon(ItemStack s) {
        GearItem g = GearData.read(s);
        return g != null ? g.def().type.weapon() : GearScore.of(s, EquipmentSlot.MAINHAND) > 0;
    }

    /** Das Inventar, das in Gates gilt (fuer den Gear Score), oder null, wenn es das normale ist. */
    static ItemStack[] view(ServerPlayer p) {
        Data d = data(p);
        return d.active || !ready(p) ? null : unpack(d.other);
    }

    // ---------------------------------------------------------------- Tausch

    private static void swap(ServerPlayer p) {
        Data d = data(p);
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        // Gehaltenes und das Werkfeld zurueck ins Inventar
        p.inventoryMenu.removed(p);
        Inventory inv = p.getInventory();
        ItemStack[] now = new ItemStack[N], next = unpack(d.other);
        for (int i = 0; i < N; i++) now[i] = inv.getItem(i).copy();
        snapshot(p, now, d);
        for (int i = 0; i < N; i++) inv.setItem(i, next[i]);
        p.setAttached(TYPE, new Data(!d.active, d.enabled, pack(now)));
        inv.setChanged();
        p.inventoryMenu.sendAllDataToRemote();
        Msg.privateSound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 1f);
    }

    /** Zurueck in der Oberwelt: was kein Ausruestungsteil ist, kommt aus dem Gate-Rucksack mit. */
    private static void bring(ServerPlayer p) {
        Data d = data(p);
        ItemStack[] gate = unpack(d.other);
        List<ItemStack> rest = new ArrayList<>();
        int n = 0;
        for (int i = 9; i < 36; i++) {
            ItemStack s = gate[i];
            if (s.isEmpty() || GearData.is(s)) continue;
            gate[i] = ItemStack.EMPTY;
            n += s.getCount();
            ItemStack c = s.copy();
            if (p.getInventory().getFreeSlot() >= 0 || p.getInventory().getSlotWithRemainingSpace(c) >= 0) p.getInventory().add(c);
            if (!c.isEmpty()) rest.add(c);
        }
        if (n == 0) return;
        p.setAttached(TYPE, new Data(d.active, d.enabled, pack(gate)));
        if (!rest.isEmpty()) Collect.add(p.getUUID(), rest);
    }

    /** Sicherung je Tausch (die letzten zwoelf), falls je etwas schiefgeht. */
    private static void snapshot(ServerPlayer p, ItemStack[] now, Data d) {
        try {
            MinecraftServer s = p.level().getServer();
            var ops = s.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            CompoundTag t = new CompoundTag();
            Cell.CODEC.listOf().encodeStart(ops, pack(now)).resultOrPartial(e -> {}).ifPresent(x -> t.put("inventar", x));
            Cell.CODEC.listOf().encodeStart(ops, d.other).resultOrPartial(e -> {}).ifPresent(x -> t.put("ruestkammer", x));
            t.putBoolean("gate", d.active);
            Path dir = Store.dir().resolve("ruestkammer").resolve(p.getUUID().toString());
            Files.createDirectories(dir);
            NbtIo.writeCompressed(t, dir.resolve(System.currentTimeMillis() + ".nbt"));
            try (var l = Files.list(dir)) {
                List<Path> all = l.sorted(Comparator.comparing(Path::getFileName).reversed()).toList();
                for (int i = 12; i < all.size(); i++) Files.deleteIfExists(all.get(i));
            }
        } catch (Exception e) { Awakened.LOG.error("[Ruestkammer] Sicherung", e); }
    }

    static void init() {
        // Jeden Tick: wer im Gate steht, traegt die Gate-Ausruestung, sonst die normale.
        Tasks.everyTick(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                try { check(p); } catch (Exception e) { Awakened.LOG.error("[Ruestkammer] " + p.getGameProfile().name(), e); }
            }
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            for (String n : new String[]{"ruestkammer", "armory"}) d.register(Commands.literal(n).executes(c -> { open(c.getSource().getPlayerOrException()); return 1; }));
        });
    }

    private static void check(ServerPlayer p) {
        if (!p.isAlive() || p.hasDisconnected()) return;
        boolean gate = p.level().dimension() == Instances.DUNGEON;
        boolean on = active(p);
        if (gate && !on && Instances.inInstance(p) && !p.isCreative() && !p.isSpectator() && ready(p)) {
            swap(p);
            Msg.actionbar(p, Msg.t("Gate-Ausrüstung angelegt", ChatFormatting.AQUA));
        } else if (!gate && on) {
            swap(p);
            bring(p);
            Msg.actionbar(p, Msg.t("Normale Ausrüstung zurück", ChatFormatting.GREEN));
        }
    }

    // ---------------------------------------------------------------- Menue

    /** Feld im Menue zu Platz im Inventar: drei Reihen Rucksack, Leiste, Ruestung mit Nebenhand. */
    private static int toInv(int f) {
        if (f < 27) return f + 9;
        if (f < 36) return f - 27;
        return switch (f) { case 37 -> 39; case 38 -> 38; case 39 -> 37; case 40 -> 36; case 41 -> OFF; default -> -1; };
    }

    private static EquipmentSlot need(int f) {
        return switch (f) { case 37 -> EquipmentSlot.HEAD; case 38 -> EquipmentSlot.CHEST; case 39 -> EquipmentSlot.LEGS; case 40 -> EquipmentSlot.FEET; default -> null; };
    }

    private static boolean fits(Player p, ItemStack s, EquipmentSlot e) {
        var q = s.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        return q != null && q.slot() == e;
    }

    public static void open(ServerPlayer p) {
        if (active(p) || p.level().dimension() == Instances.DUNGEON) {
            Msg.sys(p, Msg.t("Die Rüstkammer öffnet sich nur außerhalb der Gates.", ChatFormatting.RED));
            return;
        }
        if (!Cfg.I.gates.armory) return;
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, new Box(p)), Msg.t("Rüstkammer", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)));
        dev.awakened.server.core.Hooks.act(p, "open:Rüstkammer");
    }

    /** Inhalt: jede Aenderung landet sofort in den Spielerdaten. */
    private static final class Box extends SimpleContainer {
        private final ServerPlayer p;
        private boolean loading = true;

        Box(ServerPlayer p) {
            super(54);
            this.p = p;
            ItemStack[] a = unpack(data(p).other);
            for (int f = 0; f < 42; f++) if (toInv(f) >= 0) setItem(f, a[toInv(f)]);
            buttons();
            loading = false;
        }

        void buttons() {
            boolean was = loading;
            loading = true;
            ItemStack pane = ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)).name(Component.literal(" ")).build();
            for (int f = 36; f < 54; f++) if (toInv(f) < 0) setItem(f, pane.copy());
            GearScore.Sheet s = GearScore.sheet(p);
            setItem(45, ItemB.of(Items.ANVIL).name("Beste Ausrüstung anlegen", ChatFormatting.GREEN, ChatFormatting.BOLD).lore("Sucht in deinem Inventar und hier").lore("nach den stärksten Teilen.").build());
            setItem(47, ItemB.of(Items.HOPPER).name("Alle Gate-Teile einlagern", ChatFormatting.AQUA, ChatFormatting.BOLD).lore("Nimmt Waffen, Rüstungen und Relikte", ChatFormatting.GRAY).lore("aus deinem Inventar (nicht angelegte).", ChatFormatting.GRAY).build());
            setItem(36, ItemB.of(Items.ITEM_FRAME).name("Rüstung und Nebenhand", ChatFormatting.YELLOW, ChatFormatting.BOLD).lore("Von links: Helm, Brust, Beine,").lore("Schuhe, Nebenhand.").build());
            setItem(49, ItemB.of(Items.ARMOR_STAND).name(Component.empty().append(Msg.t("Gear Score ", ChatFormatting.WHITE)).append(GearScore.text(s.total())))
                    .lore("Oben Rucksack, darunter Leiste,").lore("unten Rüstung und Nebenhand.").blank()
                    .lore("Beim Betreten eines Gates wird dein ganzes").lore("Inventar gegen dieses getauscht, danach zurück.").lore("Was kein Teil ist, bringst du mit hinaus.").build());
            boolean on = enabled(p);
            setItem(51, ItemB.of(Items.DYE.pick(on ? DyeColor.LIME : DyeColor.GRAY)).name("Wechsel: " + (on ? "an" : "aus"), on ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD).lore(on ? "Klick: mit normalem Inventar ins Gate" : "Klick: im Gate automatisch wechseln").build());
            setItem(53, ItemB.of(Items.ARROW).name("Hauptmenü", ChatFormatting.WHITE).build());
            loading = was;
        }

        void save() {
            ItemStack[] a = unpack(List.of());
            for (int f = 0; f < 42; f++) if (toInv(f) >= 0) a[toInv(f)] = getItem(f);
            Data d = data(p);
            if (!d.active) p.setAttached(TYPE, new Data(false, d.enabled, pack(a)));
        }

        @Override public void setChanged() {
            super.setChanged();
            if (!loading && p != null) save();
        }

        @Override public void setItem(int f, ItemStack s) {
            super.setItem(f, s);
        }
    }

    private static final class Menu extends ChestMenu {
        private final Box box;

        Menu(int id, Inventory inv, Box box) {
            super(MenuType.GENERIC_9x6, id, inv, box, 6);
            this.box = box;
        }

        @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
            if (!(player instanceof ServerPlayer p)) return;
            if (slot >= 36 && slot < 54 && toInv(slot) < 0) {
                if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) press(p, slot);
                sendAllDataToRemote();
                return;
            }
            EquipmentSlot e = slot >= 0 && slot < 54 ? need(slot) : null;
            if (e != null) {
                // Ruestungsfelder: nur passende Teile, keine Zifferntasten oder Aufteilen.
                if (input == ContainerInput.PICKUP ? !getCarried().isEmpty() && !fits(player, getCarried(), e) : input != ContainerInput.QUICK_MOVE) {
                    sendAllDataToRemote();
                    return;
                }
            }
            super.clicked(slot, button, input, player);
            box.save();
            box.buttons();
            sendAllDataToRemote();
        }

        private void press(ServerPlayer p, int slot) {
            Msg.privateSound(p, SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.3f);
            switch (slot) {
                case 45 -> best(p);
                case 47 -> store(p);
                case 51 -> { Data d = data(p); p.setAttached(TYPE, new Data(d.active, !d.enabled, d.other)); }
                case 53 -> { p.closeContainer(); Tasks.later(1, () -> { if (!p.hasDisconnected()) dev.awakened.server.system.HubMenu.open(p); }); return; }
                default -> {}
            }
            box.save();
            box.buttons();
        }

        private int free() {
            for (int f = 0; f < 27; f++) if (box.getItem(f).isEmpty()) return f;
            return -1;
        }

        /** Nicht angelegte Gate-Teile aus dem Inventar einlagern. */
        private void store(ServerPlayer p) {
            for (int i = 0; i < 36; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!GearData.is(s)) continue;
                int f = free();
                if (f < 0) { Msg.actionbar(p, Msg.t("Die Rüstkammer ist voll.", ChatFormatting.RED)); return; }
                box.setItem(f, s.copy());
                p.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }

        private void best(ServerPlayer p) {
            for (int f : new int[]{37, 38, 39, 40, 27, 41}) {
                int score = -1, from = -1;
                boolean own = false;
                for (int k = 0; k < 36; k++) {
                    int v = value(box.getItem(k), f);
                    if (v > score) { score = v; from = k; own = false; }
                }
                for (int k = 0; k < 36; k++) {
                    ItemStack s = p.getInventory().getItem(k);
                    int v = GearData.is(s) ? value(s, f) : -1;
                    if (v > score) { score = v; from = k; own = true; }
                }
                if (from < 0 || score <= value(box.getItem(f), f) || !own && from == f) continue;
                ItemStack old = box.getItem(f).copy(), neu = (own ? p.getInventory().getItem(from) : box.getItem(from)).copy();
                box.setItem(f, neu);
                if (own) p.getInventory().setItem(from, old); else box.setItem(from, old);
            }
        }

        /** Wie gut passt dieses Teil in das Feld? -1 = gar nicht. */
        private int value(ItemStack s, int f) {
            if (s.isEmpty()) return -1;
            GearItem g = GearData.read(s);
            EquipmentSlot e = need(f);
            if (e != null) return fits(box.p, s, e) ? GearScore.of(s, e) : -1;
            if (f == 41) return g != null && (g.def().type == GearType.SCHILD || g.def().type.relic()) ? GearScore.of(g) : -1;
            return g != null ? g.def().type.weapon() && g.def().type != GearType.SCHILD ? GearScore.of(g) : -1 : GearScore.of(s, EquipmentSlot.MAINHAND) > 0 ? GearScore.of(s, EquipmentSlot.MAINHAND) : -1;
        }

        @Override public ItemStack quickMoveStack(Player player, int slot) {
            var sl = slots.get(slot);
            if (!sl.hasItem()) return ItemStack.EMPTY;
            ItemStack s = sl.getItem(), before = s.copy();
            if (slot < 54) {
                if (toInv(slot) < 0 || !moveItemStackTo(s, 54, slots.size(), true)) return ItemStack.EMPTY;
            } else {
                // Ruestung gleich anlegen, wenn das Feld frei ist
                for (int f = 37; f <= 40; f++) if (box.getItem(f).isEmpty() && fits(player, s, need(f))) {
                    box.setItem(f, s.copy());
                    sl.set(ItemStack.EMPTY);
                    return before;
                }
                if (!moveItemStackTo(s, 0, 36, false)) return ItemStack.EMPTY;
            }
            if (s.isEmpty()) sl.set(ItemStack.EMPTY); else sl.setChanged();
            return before;
        }

        @Override public boolean stillValid(Player player) { return true; }

        @Override public void removed(Player player) {
            super.removed(player);
            box.save();
        }
    }
}
