package dev.awakened.server.gear;

import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.pets.PetEggs;
import dev.awakened.server.pets.Species;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Lootboxen: fuenf Stufen, jede mit offener Lostabelle (Prozente stehen auf
 * dem Item und in der Vorschau). Rechtsklick oeffnet ein Drehrad, das auf dem
 * vorher gezogenen Gewinn stehen bleibt. Wesen-Eier aus Kisten schalten das
 * Wesen per Rechtsklick sofort frei.
 */
public final class Kisten {
    private Kisten() {}

    public static final String KEY = "fs_kiste";

    /** Ein Los: Anzeige, Seltenheit fuer die Farbe, Chance in Prozent, und was man bekommt. */
    record Los(ItemStack icon, String label, Rarity rar, double pct, BiFunction<ServerPlayer, RandomSource, List<ItemStack>> roll) {}

    public enum Tier {
        F("F-Kiste", Rarity.GEWOEHNLICH, Rank.F, "barrel"),
        E("E-Kiste", Rarity.UNGEWOEHNLICH, Rank.E, "barrel"),
        D("D-Kiste", Rarity.UNGEWOEHNLICH, Rank.D, "chest"),
        C("C-Kiste", Rarity.SELTEN, Rank.C, "chest"),
        B("B-Kiste", Rarity.SELTEN, Rank.B, "copper_chest"),
        A("A-Kiste", Rarity.EPISCH, Rank.A, "ender_chest"),
        S("S-Kiste", Rarity.LEGENDAER, Rank.S, "trapped_chest"),
        SS("SS-Kiste", Rarity.LEGENDAER, Rank.SS, "crafter"),
        SSS("SSS-Kiste", Rarity.MYTHISCH, Rank.SSS, "heavy_core"),
        MYTHOS("Mythoskiste", Rarity.MYTHISCH, Rank.SSS, "vault"),
        GOETTER("Götterkiste", Rarity.GOETTLICH, Rank.SSS, "ominous_trial_key");

        public final String title;
        final Rarity rar;
        final Rank rank;
        final String model;
        final List<Los> table = new ArrayList<>();

        Tier(String title, Rarity rar, Rank rank, String model) { this.title = title; this.rar = rar; this.rank = rank; this.model = model; }

        ChatFormatting color() { return Kisten.color(rar); }

        /** Rang-Kiste zum Gate-Rang. */
        public static Tier of(Rank r) { return values()[r.ordinal()]; }

        public static Tier byId(String id) {
            for (Tier t : values()) if (t.name().equalsIgnoreCase(id)) return t;
            return null;
        }
    }

    static ChatFormatting color(Rarity r) {
        return switch (r) {
            case GEWOEHNLICH -> ChatFormatting.WHITE; case UNGEWOEHNLICH -> ChatFormatting.GREEN; case SELTEN -> ChatFormatting.AQUA;
            case EPISCH -> ChatFormatting.LIGHT_PURPLE; case LEGENDAER -> ChatFormatting.GOLD; case MYTHISCH -> ChatFormatting.RED;
            case GOETTLICH -> ChatFormatting.YELLOW; case URZEITLICH -> ChatFormatting.DARK_PURPLE;
        };
    }

    // ---------------------------------------------------------------- Lostabellen

    private static int n(RandomSource r, int a, int b) { return a + r.nextInt(b - a + 1); }

    private static Los mat(Mat m, int a, int b, double pct) {
        return new Los(m.stack(1), a == b ? a + "x " + m.title : a + " bis " + b + "x " + m.title, m.rarity, pct, (p, r) -> {
            List<ItemStack> out = new ArrayList<>();
            int k = n(r, a, b);
            while (k > 0) { int x = Math.min(64, k); out.add(m.stack(x)); k -= x; }
            return out;
        });
    }

    private static Los splitter(int a, int b, double pct) {
        return new Los(Mat.SPLITTER_VOID.stack(1), a + " bis " + b + "x Reich-Splitter", Rarity.SELTEN, pct, (p, r) -> {
            List<Mat> all = new ArrayList<>();
            for (Mat m : Mat.values()) if (m.id.startsWith("splitter_")) all.add(m);
            return List.of(all.get(r.nextInt(all.size())).stack(n(r, a, b)));
        });
    }

    private static Los item(Item it, String name, int a, int b, Rarity rar, double pct) {
        return new Los(new ItemStack(it), (a == b ? a + "x " : a + " bis " + b + "x ") + name, rar, pct,
                (p, r) -> List.of(new ItemStack(it, n(r, a, b))));
    }

    private static Los gear(Rarity q, Rank rank, double pct) {
        return new Los(new ItemStack(Items.NETHERITE_CHESTPLATE), "Ausrüstung: " + q.title, q, pct, (p, r) -> {
            Hooks.lootFor = p;
            try {
                ItemStack s = GearLoot.gear(rank, null, q, r);
                return s == null || s.isEmpty() ? List.of() : List.of(s);
            } finally { Hooks.lootFor = null; }
        });
    }

    private static Los book(int tier, int count, Rarity rar, double pct) {
        return new Los(new ItemStack(Items.ENCHANTED_BOOK), (count > 1 ? count + "x " : "") + "Verzauberungsbuch Stufe " + (tier + 1), rar, pct, (p, r) -> {
            List<ItemStack> out = new ArrayList<>();
            for (int i = 0; i < count; i++) { ItemStack b = Hooks.randomBook.apply(tier, r); if (b != null && !b.isEmpty()) out.add(b); }
            return out;
        });
    }

    private static Los key(Rank rank, Rarity rar, double pct) {
        return new Los(new ItemStack(Items.TRIAL_KEY), "Gate-Schlüssel Rang " + rank.name(), rar, pct, (p, r) -> {
            ItemStack k = Hooks.gateKey.apply(rank);
            return k == null || k.isEmpty() ? List.of() : List.of(k);
        });
    }

    private static Los box(Tier t, int count, double pct) {
        return new Los(new ItemStack(Items.CHEST), (count > 1 ? count + "x " : "") + t.title, t.rar, pct, (p, r) -> {
            List<ItemStack> out = new ArrayList<>();
            for (int i = 0; i < count; i++) out.add(of(t));
            return out;
        });
    }

    private static Los egg(Species.Rarity rar, boolean shiny, Rarity col, double pct) {
        return new Los(new ItemStack(Items.SNIFFER_EGG), (shiny ? "✦ Schillerndes " : "") + "Wesen-Ei: " + rar.title, col, pct,
                (p, r) -> { ItemStack e = PetEggs.boxEgg(rar, shiny, r); return e.isEmpty() ? List.of() : List.of(e); });
    }

    private static Los godPts(int n, double pct) {
        return new Los(new ItemStack(Items.NETHER_STAR), n + " God-Punkte", Rarity.GOETTLICH, pct, (p, r) -> {
            Store.get(p).godPts += n;
            Msg.sys(p, Msg.t("+" + n + " God-Punkte", ChatFormatting.GOLD, ChatFormatting.BOLD));
            return List.of();
        });
    }

    private static boolean built;

    /** Tabellen erst beim ersten Gebrauch: Items gibt es beim Laden des Mods noch nicht. */
    static synchronized void ensure() {
        if (built) return;
        built = true;
        for (Rank r : Rank.values()) rankTable(Tier.of(r), r);

        List<Los> m = Tier.MYTHOS.table;
        m.add(mat(Mat.SEELENKERN, 3, 6, 16));
        m.add(mat(Mat.MYTHISCHE_ESSENZ, 1, 2, 14));
        m.add(gear(Rarity.MYTHISCH, Rank.SSS, 21));
        m.add(gear(Rarity.GOETTLICH, Rank.SSS, 6));
        m.add(book(5, 1, Rarity.MYTHISCH, 12));
        m.add(item(Items.NETHERITE_INGOT, "Netheritbarren", 2, 4, Rarity.LEGENDAER, 10));
        m.add(mat(Mat.GLUTSIEGEL, 2, 3, 8));
        m.add(mat(Mat.GOETTERFUNKE, 1, 1, 4));
        m.add(key(Rank.SSS, Rarity.MYTHISCH, 4));
        m.add(box(Tier.GOETTER, 1, 1));
        m.add(egg(Species.Rarity.LEGENDAER, false, Rarity.GOETTLICH, 3));
        m.add(egg(Species.Rarity.MYTHISCH, false, Rarity.URZEITLICH, 0.75));
        m.add(egg(Species.Rarity.MYTHISCH, true, Rarity.URZEITLICH, 0.25));

        List<Los> g = Tier.GOETTER.table;
        g.add(mat(Mat.MYTHISCHE_ESSENZ, 2, 4, 18));
        g.add(mat(Mat.GOETTERFUNKE, 1, 2, 14));
        g.add(gear(Rarity.GOETTLICH, Rank.SSS, 22));
        g.add(gear(Rarity.URZEITLICH, Rank.SSS, 4));
        g.add(angel(2));
        g.add(mat(Mat.URKERN, 1, 1, 2));
        g.add(book(5, 2, Rarity.MYTHISCH, 10));
        g.add(mat(Mat.GLUTSIEGEL, 3, 3, 10));
        g.add(godPts(150, 8));
        g.add(box(Tier.MYTHOS, 2, 5));
        g.add(egg(Species.Rarity.LEGENDAER, false, Rarity.GOETTLICH, 3));
        g.add(egg(Species.Rarity.MYTHISCH, false, Rarity.URZEITLICH, 1.5));
        g.add(egg(Species.Rarity.MYTHISCH, true, Rarity.URZEITLICH, 0.5));
    }

    /**
     * Rang-Kisten: dieselbe Form von F bis SSS, Inhalt und Seltenheit wachsen
     * mit dem Rang. Schmiedestaub fuellt auf genau 100 % auf.
     */
    private static void rankTable(Tier t, Rank r) {
        int i = r.ordinal();
        Rarity[] low = {Rarity.GEWOEHNLICH, Rarity.UNGEWOEHNLICH, Rarity.UNGEWOEHNLICH, Rarity.SELTEN, Rarity.SELTEN, Rarity.EPISCH, Rarity.LEGENDAER, Rarity.LEGENDAER, Rarity.MYTHISCH};
        Rarity[] high = {Rarity.UNGEWOEHNLICH, Rarity.SELTEN, Rarity.SELTEN, Rarity.EPISCH, Rarity.EPISCH, Rarity.LEGENDAER, Rarity.MYTHISCH, Rarity.MYTHISCH, Rarity.GOETTLICH};
        int[] bookTier = {0, 0, 1, 1, 2, 2, 3, 4, 5};
        List<Los> l = new ArrayList<>();
        l.add(splitter(2 + i, 4 + 2 * i, 18 - i));
        l.add(gear(low[i], r, 20 - i));
        l.add(gear(high[i], r, 7 + 0.5 * i));
        l.add(book(bookTier[i], 1, high[i], 9 - 0.5 * i));
        if (i <= 3) l.add(item(Items.DIAMOND, "Diamanten", 1 + i, 3 + 2 * i, Rarity.UNGEWOEHNLICH, 10));
        if (i >= 2) l.add(mat(Mat.TITANENSTAHL, 1 + i / 3, 2 + i / 2, 8));
        if (i >= 4) l.add(item(Items.NETHERITE_SCRAP, "Netheritplatten", 1, 1 + i / 3, Rarity.EPISCH, 5));
        if (i >= 5) l.add(mat(Mat.SEELENKERN, 1, i - 4, 6));
        if (i >= 6) l.add(mat(Mat.GLUTSIEGEL, 1, i - 5, 4));
        if (i >= 7) l.add(mat(Mat.MYTHISCHE_ESSENZ, 1, i - 6, 4));
        if (i == 8) l.add(mat(Mat.GOETTERFUNKE, 1, 1, 2));
        l.add(mat(Mat.WANDELSTEIN, 1, 1 + i / 4, 2 + 0.3 * i));
        l.add(key(r, high[i], 2));
        // Naechste Kiste, ab SSS die Mythoskiste
        l.add(box(i < 8 ? Tier.values()[i + 1] : Tier.MYTHOS, 1, i < 8 ? 1.5 : 2));
        // Wesen-Eier: je hoeher der Rang, desto seltener die Art, die moeglich ist
        l.add(egg(Species.Rarity.SELTEN, false, Rarity.LEGENDAER, 0.15 + 0.1 * i));
        if (i >= 2) l.add(egg(Species.Rarity.EPISCH, false, Rarity.MYTHISCH, 0.04 + 0.06 * (i - 2)));
        if (i >= 5) l.add(egg(Species.Rarity.LEGENDAER, false, Rarity.GOETTLICH, 0.05 + 0.08 * (i - 5)));
        if (i >= 7) l.add(egg(Species.Rarity.MYTHISCH, false, Rarity.URZEITLICH, 0.05 * (i - 6)));
        if (i == 8) { l.add(egg(Species.Rarity.MYTHISCH, true, Rarity.URZEITLICH, 0.05)); l.add(angel(0.4)); }
        double rest = 0;
        for (Los x : l) rest += x.pct;
        t.table.add(mat(Mat.SCHMIEDESTAUB, 6 + 4 * i, 12 + 8 * i, Math.round((100 - rest) * 100) / 100.0));
        t.table.addAll(l);
    }

    /** Ein Teil der Engelsruestung Lichtschwinge, perfekt gewuerfelt wie aus der Schmiede. */
    private static Los angel(double pct) {
        return new Los(new ItemStack(Items.NETHERITE_HELMET), "Lichtschwinge (ein Teil)", Rarity.GOETTLICH, pct, (p, r) -> {
            List<GearDef> set = GearDb.set(GearEngel.SET).pieces;
            return List.of(GearCommands.perfect(set.get(r.nextInt(set.size())), r, p.level().registryAccess()));
        });
    }

    static double sum(Tier t) { ensure(); double s = 0; for (Los l : t.table) s += l.pct; return s; }

    static Los draw(Tier t, RandomSource r) {
        ensure();
        double x = r.nextDouble() * sum(t);
        for (Los l : t.table) { x -= l.pct; if (x < 0) return l; }
        return t.table.get(t.table.size() - 1);
    }

    static String pct(double v) {
        String s = v >= 1 ? String.format(Locale.GERMANY, "%.1f", v) : String.format(Locale.GERMANY, "%.2f", v);
        if (s.endsWith(",0")) s = s.substring(0, s.length() - 2);
        return s + " %";
    }

    // ---------------------------------------------------------------- Item

    public static ItemStack of(Tier t) {
        ensure();
        ItemB b = ItemB.of(Items.CHEST).name(Msg.t(t.title, t.color(), ChatFormatting.BOLD))
                .lore(Msg.t(t.rar.title, t.color()))
                .blank();
        List<Los> top = new ArrayList<>(t.table);
        top.sort((x, y) -> Double.compare(x.pct, y.pct));
        for (int i = 0; i < Math.min(6, top.size()); i++) {
            Los l = top.get(i);
            b.lore(Component.empty().append(Msg.t(pct(l.pct) + "  ", ChatFormatting.GRAY)).append(Msg.t(l.label, color(l.rar))));
        }
        b.lore(Msg.t("... und " + Math.max(0, top.size() - 6) + " weitere", ChatFormatting.DARK_GRAY))
                .blank()
                .lore("Rechtsklick: öffnen", ChatFormatting.YELLOW)
                .lore("Schleichen + Rechtsklick: alle Chancen", ChatFormatting.DARK_GRAY)
                .glow()
                .data(x -> x.putString(KEY, t.name()));
        ItemStack s = b.build();
        s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(t.model));
        return s;
    }

    public static Tier tier(ItemStack s) {
        if (s.isEmpty()) return null;
        String id = ItemB.tag(s).getStringOr(KEY, "");
        return id.isEmpty() ? null : Tier.byId(id);
    }

    /**
     * Beute am Ende eines Gates: immer die Kiste seines Rangs, dazu mit etwas
     * Glueck eine zweite (rote Gates doppelt so oft), ab S selten eine Mythoskiste.
     */
    public static List<ItemStack> drop(Rank rank, boolean red, RandomSource r) {
        List<ItemStack> out = new ArrayList<>();
        out.add(of(Tier.of(rank)));
        if (r.nextDouble() < (red ? 0.30 : 0.15)) out.add(of(Tier.of(rank)));
        if (rank.ordinal() >= Rank.S.ordinal() && r.nextDouble() < 0.01 * (rank.ordinal() - 5) * (red ? 1.5 : 1)) out.add(of(Tier.MYTHOS));
        return out;
    }

    // ---------------------------------------------------------------- Oeffnen

    private static final Set<UUID> OPENING = new HashSet<>();
    private static final int STRIP = 44, WIN = 40;

    static void init() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return InteractionResult.PASS;
            ItemStack s = p.getItemInHand(hand);
            Tier t = tier(s);
            if (t == null) return InteractionResult.PASS;
            if (p.isShiftKeyDown()) { Tasks.later(1, () -> preview(p, t)); return InteractionResult.SUCCESS; }
            if (OPENING.contains(p.getUUID())) return InteractionResult.FAIL;
            s.shrink(1);
            Tasks.later(1, () -> open(p, t));
            return InteractionResult.SUCCESS;
        });
    }

    public static void chances(ServerPlayer p, Tier t) { preview(p, t); }

    static void preview(ServerPlayer p, Tier t) {
        ensure();
        Gui g = new Gui(3, Component.empty().append(Msg.t(t.title, t.color(), ChatFormatting.BOLD)).append(Msg.t(": Chancen", ChatFormatting.DARK_GRAY)));
        List<Los> all = new ArrayList<>(t.table);
        all.sort((x, y) -> Double.compare(y.pct, x.pct));
        for (int i = 0; i < Math.min(27, all.size()); i++) g.set(i, icon(all.get(i)));
        g.fillDefault();
        g.open(p);
    }

    private static ItemStack icon(Los l) {
        return ItemB.of(l.icon).name(Msg.t(l.label, color(l.rar), ChatFormatting.BOLD))
                .lore(Msg.t(l.rar.title, color(l.rar)))
                .lore(Msg.t("Chance: " + pct(l.pct), ChatFormatting.GRAY)).build();
    }

    /** Drehrad: der Gewinn steht vorher fest, das Rad laeuft langsamer und haelt auf ihm. */
    static void open(ServerPlayer p, Tier t) {
        RandomSource r = p.getRandom();
        Los win = draw(t, r);
        List<Los> strip = new ArrayList<>();
        for (int i = 0; i < STRIP; i++) strip.add(i == WIN ? win : draw(t, r));
        Gui g = new Gui(3, Component.empty().append(Msg.t(t.title, t.color(), ChatFormatting.BOLD)));
        ItemStack mark = ItemB.of(Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.YELLOW)).name(Msg.t("▼", ChatFormatting.YELLOW)).build();
        g.set(4, mark);
        g.set(22, ItemB.of(Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.YELLOW)).name(Msg.t("▲", ChatFormatting.YELLOW)).build());
        g.fillDefault();
        UUID id = p.getUUID();
        OPENING.add(id);
        show(g, strip, 0);
        g.open(p);
        // Bis zum Halt: Rad steht bei Position WIN - 4 (der Gewinn genau in der Mitte, Feld 13)
        int steps = WIN - 4;
        int at = 0;
        for (int k = 1; k <= steps; k++) {
            at += 1 + (int) (k * k / 260.0);
            int pos = k, delay = at;
            Tasks.later(delay, () -> {
                ServerPlayer q = p.level().getServer().getPlayerList().getPlayer(id);
                if (q == null) return;
                show(g, strip, pos);
                Msg.privateSound(q, SoundEvents.NOTE_BLOCK_HAT.value(), 0.6f, 0.8f + 0.6f * pos / steps);
            });
        }
        Tasks.later(at + 12, () -> finish(p.level().getServer(), id, t, win));
    }

    private static void show(Gui g, List<Los> strip, int from) {
        for (int i = 0; i < 9; i++) g.set(9 + i, icon(strip.get(from + i)));
    }

    private static void finish(net.minecraft.server.MinecraftServer s, UUID id, Tier t, Los win) {
        OPENING.remove(id);
        ServerPlayer p = s.getPlayerList().getPlayer(id);
        // Offline: die Kiste kommt ungeoeffnet in die Abholkiste zurueck
        if (p == null) { Collect.add(id, List.of(of(t))); return; }
        List<ItemStack> items = win.roll.apply(p, p.getRandom());
        Component shown = got(items, win);
        for (ItemStack it : items) {
            if (p.isAlive() && p.getInventory().getFreeSlot() >= 0) Mat.give(p, it);
            else Collect.add(p.getUUID(), List.of(it));
        }
        boolean rare = win.pct <= 1.0;
        Msg.title(p, shown, Msg.t(t.title + "  " + pct(win.pct), ChatFormatting.GRAY), 5, 50, 15);
        Msg.privateSound(p, rare ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, 1f, rare ? 1f : 1.4f);
        Effects.burst(p.level(), p.position().add(0, 1, 0), rare ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER, rare ? 60 : 14, 0.6, 0.2);
        if (rare) Msg.broadcast(s, Component.empty().append(Msg.t("[" + t.title + "] ", t.color(), ChatFormatting.BOLD))
                .append(Msg.t(p.getGameProfile().name() + " zieht ", ChatFormatting.WHITE)).append(shown.copy())
                .append(Msg.t(" (" + pct(win.pct) + ")", ChatFormatting.GRAY)));
    }

    /** Was wirklich gezogen wurde: "5x Seelenkern" statt "3 bis 6x", bei Ausruestung ihr Name. */
    private static Component got(List<ItemStack> items, Los win) {
        if (items.isEmpty()) return Msg.t(win.label, color(win.rar), ChatFormatting.BOLD);
        ItemStack a = items.get(0);
        int n = 0;
        for (ItemStack it : items) {
            if (!ItemStack.isSameItemSameComponents(a, it)) return Msg.t(win.label, color(win.rar), ChatFormatting.BOLD);
            n += it.getCount();
        }
        Component name = a.getHoverName().copy().withStyle(color(win.rar), ChatFormatting.BOLD);
        return n > 1 ? Component.empty().append(Msg.t(n + "x ", color(win.rar), ChatFormatting.BOLD)).append(name) : name;
    }
}
