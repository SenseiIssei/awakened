package dev.awakened.server.core;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** English names for commands that were registered under a German name only. Registered last, so every target exists. */
public final class Aliases {
    private Aliases() {}

    private static final String[][] MAP = {
            {"ausruestung", "equipment"}, {"begleiter", "companion"}, {"chronik", "chronicle"}, {"goetterhalle", "pantheon"},
            {"haendler", "merchant"}, {"handbuch", "handbook"}, {"pruefung", "trial"}, {"rangliste", "leaderboard"},
            {"ruestkammer", "armory"}, {"saison", "season"}, {"schatten", "shadows"}, {"schmiede", "forge"},
            {"sternenpfad", "starpath"}, {"traum", "dream"}, {"wabenreich", "hive"}, {"woche", "weekly"}};

    public static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> add(d));
    }

    private static void add(CommandDispatcher<CommandSourceStack> d) {
        for (String[] m : MAP) {
            CommandNode<CommandSourceStack> t = d.getRoot().getChild(m[0]);
            if (t == null || d.getRoot().getChild(m[1]) != null) continue;
            var b = Commands.literal(m[1]).requires(t.getRequirement());
            if (t.getCommand() != null) b.executes(t.getCommand());
            for (CommandNode<CommandSourceStack> c : t.getChildren()) b.then(c);
            d.register(b);
        }
    }
}
