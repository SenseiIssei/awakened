package dev.awakened.server.pets;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/** /pet, /wesen und /fspet (OP). */
final class PetCommands {
    private PetCommands() {}

    private interface PlayerAction { void run(ServerPlayer p) throws CommandSyntaxException; }

    private static int self(CommandContext<CommandSourceStack> c, PlayerAction a) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!PetCfg.I.enabled) { Msg.sys(p, "Wesen sind auf diesem Server ausgeschaltet."); return 0; }
        a.run(p);
        return 1;
    }

    private static void ok(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendSuccess(() -> Msg.sys(s), true); }

    private static int fail(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Msg.t(s, ChatFormatting.RED));
        return 0;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tree(String name) {
        return Commands.literal(name)
                .executes(c -> self(c, PetMenu::open))
                .then(Commands.literal("rufen").executes(c -> self(c, PetMenu::call)))
                .then(Commands.literal("rucksack").executes(c -> self(c, PetMenu::openPack)))
                .then(Commands.literal("name").then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(c -> self(c, p -> rename(p, StringArgumentType.getString(c, "text"))))));
    }

    private static void rename(ServerPlayer p, String raw) {
        PetData.Pet pet = PetData.get(p).activePet();
        if (pet == null) { Msg.sys(p, "Du hast kein Wesen gewählt. (/pet)"); return; }
        StringBuilder b = new StringBuilder();
        raw.codePoints().filter(ch -> ch != '§' && !Character.isISOControl(ch) && Character.getType(ch) != Character.FORMAT
                && Character.getType(ch) != Character.PRIVATE_USE && Character.getType(ch) != Character.SURROGATE).forEach(b::appendCodePoint);
        String n = b.toString().trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) { Msg.sys(p, "Der Name ist leer."); return; }
        if (n.codePointCount(0, n.length()) > 20) { Msg.sys(p, "Höchstens 20 Zeichen."); return; }
        pet.name = n;
        PetActor a = PetModule.actor(p);
        if (a != null && a.body != null) a.body.updateLabel(pet);
        Msg.sys(p, Msg.t("Dein Wesen heißt jetzt ", ChatFormatting.WHITE).append(Msg.t(n, pet.sp().rarity.color)).append(Msg.t(".", ChatFormatting.WHITE)));
    }

    private static Species species(CommandContext<CommandSourceStack> c) { return Species.byId(StringArgumentType.getString(c, "art")); }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> art() {
        return Commands.argument("art", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Species.values()).map(Species::id), b));
    }

    private static int give(CommandContext<CommandSourceStack> c, boolean shiny) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        Species s = species(c);
        if (s == null) return fail(c, "Unbekannte Art.");
        PetData.Pet pet = PetEggs.give(p, s, shiny);
        ok(c, p.getGameProfile().name() + " hat " + s.title + (shiny ? " (schillernd)" : "") + " erhalten.");
        Msg.sys(p, Msg.t("Ein Wesen hat sich dir angeschlossen: ", ChatFormatting.WHITE).append(Msg.t(pet.displayName(), s.rarity.color)));
        return 1;
    }

    private static int egg(CommandContext<CommandSourceStack> c, Species s, boolean shiny) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        if (s == null) return fail(c, "Unbekannte Art.");
        ItemStack st = PetEggs.egg(s, shiny);
        if (!p.getInventory().add(st)) p.drop(st, false, net.minecraft.util.Prediction.SERVER_ONLY);
        ok(c, p.getGameProfile().name() + " hat ein Wesen-Ei erhalten.");
        return 1;
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(tree("pet"));
        d.register(tree("wesen"));
        d.register(Commands.literal("fspet")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(Commands.argument("spieler", EntityArgument.player()).then(art()
                        .executes(c -> give(c, false))
                        .then(Commands.literal("schillernd").executes(c -> give(c, true)))
                        .then(Commands.argument("shiny", BoolArgumentType.bool()).executes(c -> give(c, BoolArgumentType.getBool(c, "shiny")))))))
                .then(Commands.literal("egg").then(Commands.argument("spieler", EntityArgument.player())
                        .executes(c -> {
                            var r = c.getSource().getLevel().getRandom();
                            return egg(c, PetEggs.randomSpecies(Rank.S, r), r.nextInt(PetCfg.I.drops.shinyOneIn) == 0);
                        })
                        .then(art().executes(c -> egg(c, species(c), false))
                                .then(Commands.literal("schillernd").executes(c -> egg(c, species(c), true))))))
                .then(Commands.literal("level").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 200)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            PetData.Pet pet = PetData.get(p).activePet();
                            if (pet == null) return fail(c, "Kein aktives Wesen.");
                            int n = Math.min(PetProgress.max(), IntegerArgumentType.getInteger(c, "n"));
                            pet.points = Math.max(0, pet.points + n - pet.level);
                            pet.level = n;
                            pet.xp = 0;
                            ok(c, pet.displayName() + " ist jetzt Level " + n + ".");
                            return 1;
                        }))))
                .then(Commands.literal("maxall").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                    int n = PetProgress.max(), k = 0;
                    for (PetData.Pet pet : PetData.get(p).pets) {
                        pet.points = Math.max(0, pet.points + n - pet.level);
                        pet.level = n;
                        pet.xp = 0;
                        pet.stage = 3;
                        k++;
                    }
                    PetActor a = PetModule.actor(p);
                    if (a != null && a.body != null && a.pet != null) a.body.updateLabel(a.pet);
                    int kk = k;
                    ok(c, kk + " Wesen von " + p.getGameProfile().name() + " sind jetzt Level " + n + " und erwacht.");
                    return 1;
                })))
                .then(Commands.literal("essence").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(-1000000, 1000000)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            PetData pd = PetData.get(p);
                            pd.essence = Math.max(0, pd.essence + IntegerArgumentType.getInteger(c, "n"));
                            ok(c, p.getGameProfile().name() + " hat jetzt " + pd.essence + " Wesen-Essenz.");
                            return 1;
                        }))))
                .then(Commands.literal("hatch").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                    PetData pd = PetData.get(p);
                    if (pd.eggs.isEmpty()) return fail(c, "Kein Ei im Brutkasten.");
                    PetEggs.hatch(p, pd.eggs.get(0));
                    ok(c, "Ein Ei von " + p.getGameProfile().name() + " ist geschlüpft.");
                    return 1;
                })))
                .then(Commands.literal("announce").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                    ItemStack st = p.getMainHandItem();
                    if (!PetEggs.isEgg(st)) return fail(c, "Der Spieler hält kein Wesen-Ei.");
                    PetModule.announceDrop(p, st);
                    return 1;
                })))
                .then(Commands.literal("debug").executes(c -> {
                    c.getSource().sendSuccess(() -> Msg.sys("Wesen draußen: " + PetModule.actorCount() + ", Anzeige-Entities: " + PetBody.liveCount()), false);
                    return 1;
                }))
                .then(Commands.literal("reload").executes(c -> {
                    PetCfg.load();
                    ok(c, "pets.json neu geladen.");
                    return 1;
                })));
    }
}
