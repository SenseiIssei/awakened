package dev.awakened.server.gear;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/** /schmiede, /ausruestung und /fsgear (OP-Level 2). */
final class GearCommands {
    private GearCommands() {}

    private static final SuggestionProvider<CommandSourceStack> RANKS = (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Rank.values()).map(Enum::name), b);
    private static final SuggestionProvider<CommandSourceStack> RARITIES = (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Rarity.values()).map(r -> r.name().toLowerCase()), b);
    private static final SuggestionProvider<CommandSourceStack> REALMS = (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Realm.values()).map(Enum::name), b);

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("schmiede").executes(c -> { Forge.open(c.getSource().getPlayerOrException()); return 1; }));
        d.register(Commands.literal("ausruestung").executes(c -> { GearMenu.open(c.getSource().getPlayerOrException()); return 1; }));

        var root = Commands.literal("fsgear").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        AdminBuild.register(root);
        d.register(root
                .then(Commands.literal("give").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(GearDb.ITEMS.keySet(), b))
                        .executes(c -> give(c, Rank.F, null))
                        .then(Commands.argument("rang", StringArgumentType.word()).suggests(RANKS)
                                .executes(c -> give(c, rank(c), null))
                                .then(Commands.argument("seltenheit", StringArgumentType.word()).suggests(RARITIES)
                                        .executes(c -> give(c, rank(c), StringArgumentType.getString(c, "seltenheit")))))))
                .then(Commands.literal("set").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(GearDb.SETS.keySet(), b))
                        .executes(c -> set(c, Rank.F, null))
                        .then(Commands.argument("rang", StringArgumentType.word()).suggests(RANKS)
                                .executes(c -> set(c, rank(c), null))
                                .then(Commands.argument("seltenheit", StringArgumentType.word()).suggests(RARITIES)
                                        .executes(c -> set(c, rank(c), StringArgumentType.getString(c, "seltenheit")))))))
                .then(Commands.literal("material").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Forge.all().stream().map(m -> m.id), b))
                        .executes(c -> material(c, 1))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 640))
                                .executes(c -> material(c, IntegerArgumentType.getInteger(c, "anzahl"))))))
                .then(Commands.literal("perfekt").then(Commands.argument("spieler", net.minecraft.commands.arguments.EntityArgument.player())
                        .then(Commands.argument("set", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(GearDb.SETS.keySet(), b))
                                .then(Commands.argument("waffe", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(GearDb.ITEMS.keySet(), b))
                                        .executes(GearCommands::perfect)))))
                .then(Commands.literal("perfektteil").then(Commands.argument("spieler", net.minecraft.commands.arguments.EntityArgument.player())
                        .then(Commands.argument("id", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(GearDb.ITEMS.keySet(), b))
                                .executes(c -> {
                                    ServerPlayer p = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "spieler");
                                    GearDef def = GearDb.item(StringArgumentType.getString(c, "id"));
                                    if (def == null) return fail(c, "Unbekanntes Teil. Siehe /fsgear list.");
                                    Mat.give(p, perfect(def, p.getRandom(), p.registryAccess()));
                                    c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().name() + ": " + def.name + " perfekt."), false);
                                    return 1;
                                }))))
                .then(Commands.literal("list").executes(GearCommands::list))
                .then(Commands.literal("roll").then(Commands.argument("rang", StringArgumentType.word()).suggests(RANKS)
                        .executes(c -> roll(c, null))
                        .then(Commands.argument("reich", StringArgumentType.word()).suggests(REALMS)
                                .executes(c -> roll(c, StringArgumentType.getString(c, "reich")))))));
    }

    private static Rank rank(CommandContext<CommandSourceStack> c) { return Rank.parse(StringArgumentType.getString(c, "rang"), Rank.F); }

    private static int fail(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Msg.t(s, ChatFormatting.RED));
        return 0;
    }

    private static int give(CommandContext<CommandSourceStack> c, Rank rank, String rarity) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        GearDef d = GearDb.item(StringArgumentType.getString(c, "id"));
        if (d == null) return fail(c, "Unbekanntes Teil. Siehe /fsgear list.");
        ItemStack s = GearData.create(d, rank, Rarity.parse(rarity, d.min), p.getRandom(), false);
        Component name = s.getDisplayName(); // vor dem Einsortieren lesen, add() leert den Stapel
        Mat.give(p, s);
        c.getSource().sendSuccess(() -> Msg.sys("Erhalten: ").append(name), true);
        return 1;
    }

    /** Werte, die ein perfektes Teil traegt, in dieser Reihenfolge (nur die passenden zaehlen). */
    private static final Affix[] BEST_WEAPON = {Affix.WUCHT, Affix.KRITWUCHT, Affix.PRAEZISION, Affix.JAGD, Affix.LEBENSRAUB, Affix.HIEBTEMPO, Affix.EILE, Affix.FERNE};
    private static final Affix[] BEST_ARMOR = {Affix.HAERTE, Affix.LEBEN, Affix.PRAEZISION, Affix.JAGD, Affix.EILE, Affix.LAUF, Affix.ZAEHIGKEIT};

    /** SSS, hoechste Seltenheit, +MAX_PLUS, beste Werte voll ausgewuerfelt, alle Verzauberungen auf hoechster Stufe. */
    static ItemStack perfect(GearDef d, RandomSource r, net.minecraft.core.RegistryAccess ra) {
        Rarity q = Rarity.URZEITLICH;
        java.util.EnumMap<Affix, Integer> af = new java.util.EnumMap<>(Affix.class);
        for (Affix a : d.type.armor() ? BEST_ARMOR : BEST_WEAPON) if (af.size() < q.affixes() && a.fits(d.type)) af.put(a, 100);
        for (Affix a : Affix.values()) if (af.size() < q.affixes() && a.fits(d.type)) af.putIfAbsent(a, 100);
        ItemStack s = GearData.create(d, Rank.SSS, q, r, false);
        GearItem g = new GearItem(d, Rank.SSS, q, Forge.MAX_PLUS, af, r.nextLong());
        godEnchants(s, ra);
        GearData.write(s, g);
        return s;
    }

    /** Bei sich ausschliessenden Vanilla-Verzauberungen gewinnt die vordere. */
    private static final java.util.List<net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment>> PREFER = java.util.List.of(
            net.minecraft.world.item.enchantment.Enchantments.PROTECTION, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS,
            net.minecraft.world.item.enchantment.Enchantments.INFINITY, net.minecraft.world.item.enchantment.Enchantments.FORTUNE,
            net.minecraft.world.item.enchantment.Enchantments.MULTISHOT, net.minecraft.world.item.enchantment.Enchantments.LOYALTY,
            net.minecraft.world.item.enchantment.Enchantments.CHANNELING, net.minecraft.world.item.enchantment.Enchantments.BREACH,
            net.minecraft.world.item.enchantment.Enchantments.DEPTH_STRIDER);

    /**
     * Goetterverzauberung: jede passende Vanilla-Verzauberung auf hoechster Stufe
     * (ohne Flueche), dazu die 12 staerksten passenden eigenen Verzauberungen
     * auf hoechster Stufe, 12 Lore-Plaetze und eine White Scroll.
     */
    static void godEnchants(ItemStack s, net.minecraft.core.RegistryAccess ra) {
        var reg = ra.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        java.util.List<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>> cand = new java.util.ArrayList<>(reg.listElements()
                .filter(h -> !h.is(net.minecraft.tags.EnchantmentTags.CURSE) && h.value().canEnchant(s)
                        // nur echte Vanilla-Verzauberungen: Datenpakete (z. B. Mine Treasure) haben interne mit kill @s
                        && h.key().identifier().getNamespace().equals("minecraft")).toList());
        cand.sort(java.util.Comparator.<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>>comparingInt(h -> {
            int i = PREFER.indexOf(h.key());
            return i < 0 ? 99 : i;
        }).thenComparingInt(h -> -h.value().getMaxLevel()));
        var m = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> chosen = new java.util.ArrayList<>();
        for (var h : cand) {
            if (!chosen.stream().allMatch(c -> net.minecraft.world.item.enchantment.Enchantment.areCompatible(c, h))) continue;
            chosen.add(h);
            m.set(h, h.value().getMaxLevel());
        }
        s.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, m.toImmutable());
        java.util.List<dev.awakened.server.enchants.Ench> own = new java.util.ArrayList<>();
        for (var e : dev.awakened.server.enchants.Ench.values()) if (e.enabled() && e.kind.matches(s)) own.add(e);
        own.sort(java.util.Comparator.<dev.awakened.server.enchants.Ench>comparingInt(e -> -e.tier.ordinal()).thenComparingInt(e -> -e.max));
        java.util.EnumMap<dev.awakened.server.enchants.Ench, Integer> ce = new java.util.EnumMap<>(dev.awakened.server.enchants.Ench.class);
        for (var e : own) if (ce.size() < dev.awakened.server.enchants.EData.ORB_MAX) ce.put(e, e.max);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, s, t -> {
            t.putInt(dev.awakened.server.enchants.EData.SLOTS, dev.awakened.server.enchants.EData.ORB_MAX);
            t.putBoolean(dev.awakened.server.enchants.EData.WS, true);
        });
        dev.awakened.server.enchants.EData.write(s, ce);
    }

    private static int perfect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "spieler");
        SetDef s = GearDb.set(StringArgumentType.getString(c, "set"));
        GearDef w = GearDb.item(StringArgumentType.getString(c, "waffe"));
        if (s == null || w == null) return fail(c, "Unbekanntes Set oder Teil. Siehe /fsgear list.");
        for (GearDef d : s.pieces) Mat.give(p, perfect(d, p.getRandom(), p.registryAccess()));
        Mat.give(p, perfect(w, p.getRandom(), p.registryAccess()));
        c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().name() + ": " + s.name + " und " + w.name + ", SSS Urzeitlich +" + Forge.MAX_PLUS + ", alle Verzauberungen auf Höchststufe."), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> c, Rank rank, String rarity) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        SetDef s = GearDb.set(StringArgumentType.getString(c, "id"));
        if (s == null) return fail(c, "Unbekanntes Set. Siehe /fsgear list.");
        for (GearDef d : s.pieces) Mat.give(p, GearData.create(d, rank, Rarity.parse(rarity, d.min), p.getRandom(), false));
        c.getSource().sendSuccess(() -> Msg.sys("Erhalten: Set " + s.name + " " + rank.name()), true);
        return 1;
    }

    private static int material(CommandContext<CommandSourceStack> c, int n) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Mat m = Mat.byId(StringArgumentType.getString(c, "id"));
        if (m == null) return fail(c, "Unbekanntes Material. Siehe /fsgear list.");
        Mat.give(p, m, n);
        c.getSource().sendSuccess(() -> Msg.sys("Erhalten: " + n + "x ").append(m.label()), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        line(c, "Sets", GearDb.SETS.keySet().stream().toList());
        line(c, "Waffen", GearDb.list(d -> d.type.weapon()).stream().map(d -> d.id).toList());
        line(c, "Relikte", GearDb.list(d -> d.type.relic()).stream().map(d -> d.id).toList());
        line(c, "Material", Forge.all().stream().map(m -> m.id).toList());
        return GearDb.ITEMS.size();
    }

    private static void line(CommandContext<CommandSourceStack> c, String title, List<String> ids) {
        MutableComponent m = Component.empty().append(Msg.t(title + " (" + ids.size() + "): ", ChatFormatting.AQUA)).append(Msg.t(String.join(", ", ids), ChatFormatting.GRAY));
        c.getSource().sendSuccess(() -> m, false);
    }

    /** Verteilung pruefen: 1000 Bosswuerfe, nichts wird vergeben. */
    private static int roll(CommandContext<CommandSourceStack> c, String realm) {
        Rank rank = rank(c);
        RandomSource r = RandomSource.create();
        int[] n = new int[Rarity.values().length];
        for (int i = 0; i < 1000; i++) {
            for (ItemStack s : GearLoot.roll(rank, realm, 1, r, true)) {
                GearItem g = GearData.read(s);
                if (g != null) n[g.rarity().ordinal()]++;
            }
        }
        MutableComponent m = Msg.sys("1000 Bosse, Rang " + rank.name() + ": ");
        for (Rarity q : Rarity.values()) m.append(q.text(q.title + " " + n[q.ordinal()] + "  "));
        c.getSource().sendSuccess(() -> m, false);
        return 1;
    }
}
