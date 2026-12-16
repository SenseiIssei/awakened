package dev.awakened.server.dungeon;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Menue der offenen Gates mit Wegweiser und die Dungeon-Chronik. */
final class GateMenu {
    private GateMenu() {}

    private static final Map<UUID, Long> TRACK = new HashMap<>();

    static void init() {
        Hooks.openGates = GateMenu::open;
        Hooks.nearestGate = p -> {
            Gate best = null, any = null;
            double bd = 1e18, ad = 1e18;
            String dim = p.level().dimension().identifier().toString();
            for (Gate g : Gates.OPEN) {
                // Gesperrte, ablaufende und geschlossene Gates nie zeigen, sonst zuerst eins, in das man hineinkommt.
                if (!g.dim.equals(dim) || g.cleared || g.closing || g.ticksLeft <= 0 || g.locked(p.getUUID())) continue;
                double d = p.position().distanceToSqr(g.x, p.getY(), g.z);
                if (d < ad) { ad = d; any = g; }
                if (!g.open(p)) continue;
                if (d < bd) { bd = d; best = g; }
            }
            if (best == null) { best = any; bd = ad; }
            if (best == null) return null;
            return Component.empty().append(Msg.rank(best.rank())).append(Msg.t(" " + arrow(p, new Vec3(best.x, best.y, best.z)) + " " + (int) Math.sqrt(bd) + " m", ChatFormatting.WHITE));
        };
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("gates").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; }));
            d.register(Commands.literal("chronik").executes(c -> { chronicle(c.getSource().getPlayerOrException()); return 1; }));
        });
        Tasks.repeat(10, 10, s -> {
            TRACK.entrySet().removeIf(e -> {
                ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
                if (p == null) return true;
                Gate g = null;
                for (Gate x : Gates.OPEN) if (x.id == e.getValue()) g = x;
                if (g == null) { Msg.actionbar(p, Msg.t("Das verfolgte Gate ist geschlossen.", ChatFormatting.GRAY)); return true; }
                if (g.locked(p.getUUID())) { Msg.actionbar(p, Msg.t("Dein Versuch in diesem Gate ist vorbei.", ChatFormatting.RED)); return true; }
                if (!g.dim.equals(p.level().dimension().identifier().toString())) return false;
                Vec3 at = new Vec3(g.x, g.y, g.z);
                double dist = p.position().distanceTo(at);
                if (dist < 8) { Msg.actionbar(p, Msg.t("Gate erreicht.", ChatFormatting.GREEN)); return true; }
                Msg.actionbar(p, Component.empty().append(Msg.rank(g.rank())).append(Msg.t(" " + arrow(p, at) + " " + (int) dist + " Blöcke", ChatFormatting.WHITE)));
                return false;
            });
            return true;
        });
    }

    /** Pfeil relativ zur Blickrichtung. */
    static String arrow(ServerPlayer p, Vec3 to) {
        double want = Math.toDegrees(Math.atan2(-(to.x - p.getX()), to.z - p.getZ()));
        float d = Mth.wrapDegrees((float) want - p.getYRot());
        String[] a = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        return a[Math.floorMod(Math.round(d / 45f), 8)];
    }

    private static Item icon(Theme t) {
        return switch (t) {
            case GOBLIN -> Items.MOSS_BLOCK; case SPIDER -> Items.COBWEB; case CRYPT -> Items.BONE; case ICE -> Items.PACKED_ICE;
            case INSECT -> Items.HONEYCOMB; case INFERNO -> Items.MAGMA_BLOCK; case VOID -> Items.ENDER_EYE;
            case WRACK -> Items.SEA_LANTERN; case TIDE -> Items.PRISMARINE_SHARD; case COG -> Items.COPPER_INGOT; case BLOOD -> Items.NETHER_WART; case TOMB -> Items.SANDSTONE;
            case WERFT -> Items.PHANTOM_MEMBRANE; case PILZ -> Items.RED_MUSHROOM; case DORN -> Items.ROSE_BUSH; case KETTE -> Items.TRIPWIRE_HOOK; case DUENE -> Items.CAMEL_SPAWN_EGG; case SPIEGEL -> Items.BOOKSHELF; case MASKE -> Items.CARVED_PUMPKIN; case WAL -> Items.NAUTILUS_SHELL;
        };
    }

    private static Component need(ServerPlayer p, Gate x) {
        int n = dev.awakened.server.gear.GearScore.need(x.rank()), h = dev.awakened.server.gear.GearScore.of(p);
        if (n == 0) return Msg.t("Eintritt für alle", ChatFormatting.GREEN);
        return Msg.t("Eintritt ab Gear Score " + n + " (du " + h + ")", h >= n ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    static void open(ServerPlayer p) {
        Gui g = new Gui(5, Msg.t("Offene Gates", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        int i = 0;
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        for (Gate x : Gates.OPEN) {
            if (i >= slots.length) break;
            Vec3 at = new Vec3(x.x, x.y, x.z);
            boolean same = x.dim.equals(p.level().dimension().identifier().toString());
            boolean on = TRACK.getOrDefault(p.getUUID(), -1L) == x.id;
            ItemB b = ItemB.of(icon(x.theme())).name(Component.empty().append(Msg.rank(x.rank())).append(Msg.t(" " + x.theme().title, ChatFormatting.WHITE, ChatFormatting.BOLD)))
                    .lore(x.turnedRed ? "Versiegelt" : x.kind().title, x.kind() == Gate.Kind.RED ? ChatFormatting.RED : ChatFormatting.AQUA)
                    .lore(x.style().title, ChatFormatting.LIGHT_PURPLE).blank()
                    .lore((int) x.x + " " + (int) x.y + " " + (int) x.z + (same ? "  (" + (int) p.position().distanceTo(at) + " Blöcke)" : "  (andere Dimension)"), ChatFormatting.GRAY)
                    .lore(x.instance != null && !x.instance.closed ? "Wird gerade betreten" : (dev.awakened.server.core.Cfg.I.gates.breakOnExpire ? "Bricht aus in " : "Verschwindet in ") + Math.max(0, x.ticksLeft / 1200) + " min", ChatFormatting.YELLOW)
                    .lore(need(p, x))
                    .lore(Msg.t("Beute: Gear Score " + dev.awakened.server.gear.GearScore.min(x.rank()) + " bis " + dev.awakened.server.gear.GearScore.cap(x.rank()), ChatFormatting.LIGHT_PURPLE)).blank()
                    .lore(on ? "Wegweiser an (Klick: aus)" : "Klick: Wegweiser an", on ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
            if (x.locked(p.getUUID())) b.lore("Dein Versuch hier ist vorbei", ChatFormatting.DARK_RED);
            if (on) b.glow();
            g.set(slots[i++], b.build(), c -> {
                if (TRACK.getOrDefault(c.player().getUUID(), -1L) == x.id) TRACK.remove(c.player().getUUID());
                else TRACK.put(c.player().getUUID(), x.id);
                Msg.privateSound(c.player(), SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f);
                open(c.player());
            });
        }
        if (i == 0) g.set(22, ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY)).name("Gerade ist kein Gate offen", ChatFormatting.GRAY).lore("Sie erscheinen von selbst.", ChatFormatting.DARK_GRAY).build());
        g.set(40, ItemB.of(Items.KNOWLEDGE_BOOK).name("Dungeon-Chronik", ChatFormatting.GOLD, ChatFormatting.BOLD).lore("Deine Siege und Bestzeiten").build(), c -> Tasks.later(1, () -> chronicle(c.player())));
        g.set(36, ItemB.of(Items.ARROW).name("Hauptmenü", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> dev.awakened.server.system.HubMenu.open(c.player())));
        g.set(44, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }

    private static Item icon(Style s) {
        return switch (s) {
            case KLASSISCH -> Items.STONE_BRICKS; case KOLOSS -> Items.CHISELED_POLISHED_BLACKSTONE; case HORDE -> Items.IRON_SWORD; case TURM -> Items.SCAFFOLDING;
            case TRAUM -> Items.PEARLESCENT_FROGLIGHT; case TEMPEL -> Items.BELL; case LABYRINTH -> Items.SOUL_LANTERN; case SCHACHT -> Items.POINTED_DRIPSTONE; case EXPEDITION -> Items.FILLED_MAP;
            case BELAGERUNG -> Items.SHIELD; case ESKORTE -> Items.CHEST_MINECART; case WAND -> Items.PISTON; case JAGD -> Items.SPYGLASS;
            case ENDLOS -> Items.LADDER; case SCHLACHTZUG -> Items.DRAGON_HEAD; case BLIND -> Items.CANDLE; case REAKTION -> Items.COMPARATOR;
            case WELLEN -> Items.TRIAL_KEY; case KAGEROU -> Items.DRAGON_EGG; case ARCHE -> Items.WITHER_SKELETON_SKULL; case AUSSENPOSTEN -> Items.AMETHYST_CLUSTER; case NULLMOND -> Items.END_STONE; case ZEITBRUCH -> Items.CLOCK; case PRUEFUNG -> Items.TARGET;
        };
    }

    static void chronicle(ServerPlayer p) {
        PlayerData d = Store.get(p);
        Gui g = new Gui(5, Msg.t("Dungeon-Chronik", ChatFormatting.GOLD, ChatFormatting.BOLD));
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 30, 32};
        int i = 0;
        for (Style s : Style.values()) {
            if (s.command()) continue;
            int n = d.styleClears.getOrDefault(s.name(), 0);
            ItemB b = ItemB.of(icon(s)).name(s.title, n > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD)
                    .lore("Ab Rang " + s.min.name(), ChatFormatting.GRAY).blank()
                    .lore("Geschafft: " + n, ChatFormatting.WHITE);
            for (Rank r : Rank.values()) {
                Integer t = d.bestTimes.get(s.name() + ":" + r.name());
                if (t != null) b.lore(Component.empty().append(Msg.rank(r)).append(Msg.t(" Bestzeit " + t / 60 + ":" + String.format("%02d", t % 60), ChatFormatting.AQUA)));
            }
            if (n > 0) b.glow();
            g.set(slots[i++], b.build());
        }
        g.set(31, ItemB.of(Items.FILLED_MAP).name("Dungeons gesamt: " + d.dungeons, ChatFormatting.WHITE, ChatFormatting.BOLD)
                .lore("Bosse: " + d.bossKills).lore("Gefallen: " + d.deathsInDungeons, ChatFormatting.DARK_GRAY).build());
        g.set(36, ItemB.of(Items.ARROW).name("Offene Gates", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> open(c.player())));
        g.set(44, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }
}
