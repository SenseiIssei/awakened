package dev.awakened.server.gear;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.enchants.EData;
import dev.awakened.server.enchants.Ench;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Admin-Baukasten: jedes Teil (eigenes oder Vanilla) mit jeder Verzauberung.
 * <pre>
 * /fsgear bauen &lt;spieler&gt; &lt;teil&gt; [angaben...]
 * /fsgear verzaubern &lt;spieler&gt; &lt;angaben...&gt;     (Item in der Hand)
 * </pre>
 * Angaben, in beliebiger Reihenfolge: Rang (F..SSS), Seltenheit, +N (Aufwertung),
 * perfekt, alle (jede passende Verzauberung auf Höchststufe), ws (White Scroll),
 * plaetze:N, &lt;verzauberung&gt;[:stufe|:max] (eigene oder Vanilla, z. B. sharpness:10),
 * -&lt;verzauberung&gt; entfernt. Ohne Stufe gilt die Höchststufe.
 */
final class AdminBuild {
    private AdminBuild() {}

    static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("bauen").then(Commands.argument("spieler", EntityArgument.player())
                .then(Commands.argument("teil", StringArgumentType.string()).suggests(AdminBuild::parts)
                        .executes(c -> build(c, ""))
                        .then(Commands.argument("angaben", StringArgumentType.greedyString()).suggests(AdminBuild::tokens)
                                .executes(c -> build(c, StringArgumentType.getString(c, "angaben")))))));
        root.then(Commands.literal("verzaubern").then(Commands.argument("spieler", EntityArgument.player())
                .then(Commands.argument("angaben", StringArgumentType.greedyString()).suggests(AdminBuild::tokens)
                        .executes(AdminBuild::enchantHeld))));
    }

    // ---------------------------------------------------------------- Befehle

    private static int build(CommandContext<CommandSourceStack> c, String spec) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        String id = StringArgumentType.getString(c, "teil");
        List<String> toks = split(spec);
        GearDef def = GearDb.item(id);
        ItemStack s;
        if (def != null) {
            Rank rank = Rank.SSS;
            Rarity rarity = null;
            int plus = -1;
            boolean perfect = false;
            for (String t : toks) {
                Rank rk = Rank.parse(t, null);
                Rarity rr = Rarity.parse(t, null);
                if (rk != null) rank = rk;
                else if (rr != null) rarity = rr;
                else if (t.matches("\\+\\d+")) plus = Math.min(Forge.MAX_PLUS, Integer.parseInt(t.substring(1)));
                else if (t.equals("perfekt")) perfect = true;
            }
            if (perfect) s = GearCommands.perfect(def, p.getRandom(), p.registryAccess());
            else s = GearData.create(def, rank, rarity == null ? def.min : rarity, p.getRandom(), false);
            GearItem g = GearData.read(s);
            if (g != null && (plus >= 0 || perfect && rarity != null)) {
                g = g.with(rarity == null ? g.rarity() : rarity, plus >= 0 ? plus : g.plus(), g.affixes());
            }
            List<String> bad = apply(s, toks, p.registryAccess(), true);
            if (g != null) GearData.write(s, g);
            if (!bad.isEmpty()) warn(c, bad);
        } else {
            Optional<Holder.Reference<net.minecraft.world.item.Item>> it = BuiltInRegistries.ITEM.get(key(id));
            if (it.isEmpty()) {
                c.getSource().sendFailure(Msg.t("Unbekanntes Teil: " + id + ". Eigene Teile siehe /fsgear list, sonst Vanilla-Namen wie diamond_sword.", ChatFormatting.RED));
                return 0;
            }
            s = new ItemStack(it.get());
            List<String> bad = apply(s, toks, p.registryAccess(), true);
            if (!bad.isEmpty()) warn(c, bad);
        }
        Component name = s.getHoverName();
        Mat.give(p, s);
        c.getSource().sendSuccess(() -> Component.empty().append(Msg.sys(p.getGameProfile().name() + " erhält ")).append(name), true);
        return 1;
    }

    private static int enchantHeld(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        ItemStack s = p.getMainHandItem();
        if (s.isEmpty()) {
            c.getSource().sendFailure(Msg.t(p.getGameProfile().name() + " hält nichts in der Hand.", ChatFormatting.RED));
            return 0;
        }
        GearItem g = GearData.read(s);
        List<String> bad = apply(s, split(StringArgumentType.getString(c, "angaben")), p.registryAccess(), false);
        if (g != null) GearData.write(s, g);
        if (!bad.isEmpty()) warn(c, bad);
        Component name = s.getHoverName();
        c.getSource().sendSuccess(() -> Component.empty().append(Msg.sys("Verzaubert: ")).append(name), true);
        return 1;
    }

    // ---------------------------------------------------------------- Angaben anwenden

    /**
     * Verzauberungen und Schalter aus den Angaben ins Item schreiben. Rang, Seltenheit,
     * +N und perfekt werden hier übersprungen. Gibt unbekannte Angaben zurück.
     */
    static List<String> apply(ItemStack s, List<String> toks, RegistryAccess ra, boolean forGear) {
        List<String> bad = new ArrayList<>();
        EnumMap<Ench, Integer> own = EData.read(s);
        HolderLookup.RegistryLookup<Enchantment> reg = ra.lookupOrThrow(Registries.ENCHANTMENT);
        ItemEnchantments.Mutable van = new ItemEnchantments.Mutable(s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        boolean ws = false;
        int slots = -1;
        for (String t : toks) {
            if (Rank.parse(t, null) != null || Rarity.parse(t, null) != null || t.matches("\\+\\d+") || t.equals("perfekt")) continue;
            if (t.equals("alle")) {
                s.set(DataComponents.ENCHANTMENTS, van.toImmutable());
                EData.write(s, own);
                GearCommands.godEnchants(s, ra);
                own = EData.read(s);
                van = new ItemEnchantments.Mutable(s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
                continue;
            }
            if (t.equals("ws")) { ws = true; continue; }
            if (t.startsWith("plaetze:") || t.startsWith("slots:")) {
                try { slots = Math.max(0, Math.min(EData.ORB_MAX, Integer.parseInt(t.substring(t.indexOf(':') + 1)))); } catch (NumberFormatException e) { bad.add(t); }
                continue;
            }
            boolean remove = t.startsWith("-");
            String body = remove ? t.substring(1) : t;
            String name = body, lvlStr = "max";
            int colon = body.lastIndexOf(':');
            // "minecraft:sharpness" hat schon einen Doppelpunkt: Stufe nur, wenn hinten eine Zahl oder max steht
            if (colon > 0 && (body.substring(colon + 1).matches("\\d+") || body.substring(colon + 1).equals("max"))) {
                name = body.substring(0, colon);
                lvlStr = body.substring(colon + 1);
            }
            Ench e = Ench.byId(name);
            if (e != null) {
                if (remove) own.remove(e);
                else own.put(e, lvlStr.equals("max") ? e.max : Math.max(1, Math.min(e.max, Integer.parseInt(lvlStr))));
                continue;
            }
            Optional<Holder.Reference<Enchantment>> h = reg.get(ResourceKey.create(Registries.ENCHANTMENT, key(name)));
            // Interne Hilfsverzauberungen fremder Datenpakete toeten den Traeger (siehe FremdZauber)
            if (h.isPresent() && !FremdZauber.bad(h.get())) {
                int lv = lvlStr.equals("max") ? h.get().value().getMaxLevel() : Math.max(1, Math.min(255, Integer.parseInt(lvlStr)));
                van.set(h.get(), remove ? 0 : lv);
                continue;
            }
            bad.add(t);
        }
        s.set(DataComponents.ENCHANTMENTS, van.toImmutable());
        boolean fws = ws;
        int fslots = slots;
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
            if (fws) t.putBoolean(EData.WS, true);
            if (fslots >= 0) t.putInt(EData.SLOTS, fslots);
        });
        EData.write(s, own);
        return bad;
    }

    // ---------------------------------------------------------------- Hilfen

    private static Identifier key(String id) {
        try { return id.contains(":") ? Identifier.parse(id) : Identifier.withDefaultNamespace(id); }
        catch (Exception e) { return Identifier.withDefaultNamespace("air"); }
    }

    static List<String> split(String spec) {
        List<String> out = new ArrayList<>();
        for (String t : spec.trim().toLowerCase().split("[\\s,]+")) if (!t.isEmpty()) out.add(t);
        return out;
    }

    private static void warn(CommandContext<CommandSourceStack> c, List<String> bad) {
        c.getSource().sendFailure(Msg.t("Nicht erkannt: " + String.join(", ", bad), ChatFormatting.GOLD));
    }

    private static CompletableFuture<Suggestions> parts(CommandContext<CommandSourceStack> c, SuggestionsBuilder b) {
        List<String> all = new ArrayList<>(GearDb.ITEMS.keySet());
        for (Identifier k : BuiltInRegistries.ITEM.keySet()) if (k.getNamespace().equals("minecraft")) all.add(k.getPath());
        return SharedSuggestionProvider.suggest(all, b);
    }

    /** Vorschläge nur für das letzte Wort der Angaben. */
    private static CompletableFuture<Suggestions> tokens(CommandContext<CommandSourceStack> c, SuggestionsBuilder b) {
        String rest = b.getRemaining();
        int cut = Math.max(rest.lastIndexOf(' '), rest.lastIndexOf(',')) + 1;
        SuggestionsBuilder last = b.createOffset(b.getStart() + cut);
        List<String> all = new ArrayList<>(List.of("perfekt", "alle", "ws", "plaetze:12", "+10"));
        for (Rank r : Rank.values()) all.add(r.name().toLowerCase());
        for (Rarity r : Rarity.values()) all.add(r.name().toLowerCase());
        for (Ench e : Ench.values()) all.add(e.id + ":" + e.max);
        c.getSource().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElementIds()
                .filter(k -> k.identifier().getNamespace().equals("minecraft"))
                .forEach(k -> all.add(k.identifier().getPath() + ":" + 0));
        return SharedSuggestionProvider.suggest(all.stream().map(x -> x.endsWith(":0") ? x.substring(0, x.length() - 2) : x), last);
    }
}
