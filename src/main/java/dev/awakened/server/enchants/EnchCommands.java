package dev.awakened.server.enchants;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/** /enchanter, /verzauberer und /fsench (OP-Level 2). */
public final class EnchCommands {
    private EnchCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("enchanter").executes(EnchCommands::openGui));
        d.register(Commands.literal("verzauberer").executes(EnchCommands::openGui));

        d.register(Commands.literal("fsench")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.argument("spieler", EntityArgument.player())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Ench.values()).map(e -> e.id), b))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 10))
                                                .executes(c -> give(c, 100, 0))
                                                .then(Commands.argument("erfolg", IntegerArgumentType.integer(0, 100))
                                                        .executes(c -> give(c, IntegerArgumentType.getInteger(c, "erfolg"), 0))
                                                        .then(Commands.argument("zerstoerung", IntegerArgumentType.integer(0, 100))
                                                                .executes(c -> give(c, IntegerArgumentType.getInteger(c, "erfolg"),
                                                                        IntegerArgumentType.getInteger(c, "zerstoerung")))))))))
                .then(Commands.literal("scroll")
                        .then(Commands.argument("spieler", EntityArgument.player())
                                .then(Commands.argument("art", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"white", "black", "dust", "transmog", "orb10", "orb11", "orb12"}, b))
                                        .executes(EnchCommands::scroll))))
                .then(Commands.literal("book")
                        .then(Commands.argument("spieler", EntityArgument.player())
                                .then(Commands.argument("stufe", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Tier.values()).map(t -> t.label.toLowerCase()), b))
                                        .executes(EnchCommands::book))))
                .then(Commands.literal("list").executes(EnchCommands::list))
                .then(Commands.literal("reload").executes(c -> {
                    EnchantConfig.load();
                    c.getSource().sendSuccess(() -> Msg.sys("Verzauberungs-Einstellungen neu geladen."), true);
                    return 1;
                })));
    }

    private static Component sysC(Component c) {
        return Component.empty()
                .append(Msg.t("[", ChatFormatting.DARK_AQUA))
                .append(Msg.t("SYSTEM", ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Msg.t("] ", ChatFormatting.DARK_AQUA))
                .append(c);
    }

    private static int openGui(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        EnchanterGui.open(c.getSource().getPlayerOrException());
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> c, int success, int destroy) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        Ench e = Ench.byId(StringArgumentType.getString(c, "id"));
        if (e == null) {
            c.getSource().sendFailure(Msg.t("Unbekannte Verzauberung. Siehe /fsench list.", ChatFormatting.RED));
            return 0;
        }
        int lvl = Math.min(e.max, IntegerArgumentType.getInteger(c, "level"));
        ItemStack b = EData.book(e, lvl, success, destroy);
        Component name = b.getHoverName();
        Apply.give(p, b);
        c.getSource().sendSuccess(() -> sysC(Component.empty().append(Msg.t(p.getGameProfile().name() + " erhält ", ChatFormatting.WHITE)).append(name)), true);
        return 1;
    }

    private static int scroll(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        String art = StringArgumentType.getString(c, "art").toLowerCase();
        String id = switch (art) {
            case "white" -> EData.WHITE;
            case "black" -> EData.BLACK;
            case "dust" -> EData.MYSTERY_DUST;
            case "transmog" -> EData.TRANSMOG;
            case "orb10", "orb11", "orb12" -> art;
            default -> null;
        };
        if (id == null) {
            c.getSource().sendFailure(Msg.t("Art: white, black, dust, transmog, orb10, orb11 oder orb12.", ChatFormatting.RED));
            return 0;
        }
        ItemStack s = EData.special(id, p.getRandom());
        Component name = s.getHoverName();
        Apply.give(p, s);
        c.getSource().sendSuccess(() -> sysC(Component.empty().append(Msg.t(p.getGameProfile().name() + " erhält ", ChatFormatting.WHITE)).append(name)), true);
        return 1;
    }

    private static int book(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
        Tier t = Tier.parse(StringArgumentType.getString(c, "stufe"));
        if (t == null) {
            c.getSource().sendFailure(Msg.t("Stufe: simple, unique, elite, ultimate, legendary, heroic.", ChatFormatting.RED));
            return 0;
        }
        ItemStack b = EData.randomBook(t, p.getRandom());
        if (b.isEmpty()) {
            c.getSource().sendFailure(Msg.t("Keine aktive Verzauberung in dieser Stufe.", ChatFormatting.RED));
            return 0;
        }
        Component name = b.getHoverName();
        Apply.give(p, b);
        c.getSource().sendSuccess(() -> sysC(Component.empty().append(Msg.t(p.getGameProfile().name() + " erhält ", ChatFormatting.WHITE)).append(name)), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        for (Tier t : Tier.values()) {
            MutableComponent line = Component.empty().append(t.text(t.label + ": "));
            boolean first = true;
            for (Ench e : Ench.values()) {
                if (e.tier != t) continue;
                if (!first) line.append(Msg.t(", ", ChatFormatting.DARK_GRAY));
                first = false;
                line.append(Msg.t(e.id, e.enabled() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)
                        .withStyle(s -> s.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(
                                Component.empty().append(t.text(e.title)).append(Msg.t("\n" + e.desc + "\nFür: " + e.kind.label + ", max. " + Msg.roman(e.max), ChatFormatting.GRAY))))));
            }
            c.getSource().sendSuccess(() -> line, false);
        }
        return 1;
    }
}
