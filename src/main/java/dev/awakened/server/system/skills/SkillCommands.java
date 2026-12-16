package dev.awakened.server.system.skills;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.awakened.server.core.Msg;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

/** /faehigkeiten fuer alle, /fsskill fuer Admins. */
final class SkillCommands {
    private SkillCommands() {}

    private static void ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Msg.sys(s), true);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Msg.sys(s));
        return 0;
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return EntityArgument.getPlayer(c, "spieler");
    }

    /** Stufe setzen und die Punkte dafuer schenken bzw. wieder abziehen. */
    private static int stage(CommandContext<CommandSourceStack> c, int stage, boolean give) throws CommandSyntaxException {
        ServerPlayer p = player(c);
        String id = StringArgumentType.getString(c, "id").toLowerCase();
        SkillData d = SkillData.get(p);
        if (id.equals("alle")) {
            for (SkillDef s : SkillBook.ALL.values()) set(d, s, give ? Math.max(stage, d.stage(s.id)) : stage);
            ok(c, p.getGameProfile().name() + ": alle Fähigkeiten auf Stufe " + stage + ".");
            return 1;
        }
        SkillDef s = SkillBook.get(id);
        if (s == null) return fail(c, "Unbekannte Fähigkeit: " + id);
        set(d, s, give ? Math.max(stage, d.stage(s.id)) : stage);
        ok(c, p.getGameProfile().name() + ": " + s.name + " auf Stufe " + d.stage(s.id) + ".");
        return 1;
    }

    private static void set(SkillData d, SkillDef s, int stage) {
        int before = s.cost(d.stage(s.id));
        if (stage <= 0) d.stages.remove(s.id); else d.stages.put(s.id, stage);
        d.bonus = Math.max(0, d.bonus + s.cost(stage) - before);
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("faehigkeiten").executes(c -> {
            SkillMenu.open(c.getSource().getPlayerOrException());
            return 1;
        }));

        d.register(Commands.literal("fsskill")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { b.suggest("alle"); return SharedSuggestionProvider.suggest(SkillBook.ALL.keySet(), b); })
                                .executes(c -> stage(c, 1, true))
                                .then(Commands.argument("stufe", IntegerArgumentType.integer(1, SkillDef.MAX_STAGE))
                                        .executes(c -> stage(c, IntegerArgumentType.getInteger(c, "stufe"), true))))))
                .then(Commands.literal("level").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(SkillBook.ALL.keySet(), b))
                                .then(Commands.argument("stufe", IntegerArgumentType.integer(0, SkillDef.MAX_STAGE))
                                        .executes(c -> stage(c, IntegerArgumentType.getInteger(c, "stufe"), false))))))
                .then(Commands.literal("points").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> {
                            ServerPlayer p = player(c);
                            SkillData sd = SkillData.get(p);
                            sd.bonus += IntegerArgumentType.getInteger(c, "n");
                            ok(c, p.getGameProfile().name() + " hat " + sd.free(p) + " freie Fähigkeitspunkte (gesamt " + sd.total(p) + ").");
                            return 1;
                        }))))
                .then(Commands.literal("reset").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = player(c);
                    SkillTree.reset(p);
                    ok(c, "Fähigkeiten von " + p.getGameProfile().name() + " zurückgesetzt.");
                    return 1;
                })))
                .then(Commands.literal("charge").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(0, 100)).executes(c -> {
                            ServerPlayer p = player(c);
                            SkillData.get(p).charge = IntegerArgumentType.getInteger(c, "n");
                            ok(c, "Ladung von " + p.getGameProfile().name() + ": " + IntegerArgumentType.getInteger(c, "n") + " %.");
                            return 1;
                        }))))
                .then(Commands.literal("reload").executes(c -> {
                    SkillCfg.load();
                    ok(c, "faehigkeiten.json neu geladen.");
                    return 1;
                })));
    }
}
