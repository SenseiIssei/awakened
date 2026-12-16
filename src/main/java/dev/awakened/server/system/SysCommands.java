package dev.awakened.server.system;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Befehle: /status, /system, /skill, /arise, /erhebe und /fssys (OP). */
public final class SysCommands {
    private SysCommands() {}

    private interface PlayerAction { void run(ServerPlayer p) throws CommandSyntaxException; }

    private static void shadowsCall(ServerPlayer p) {
        if (!Shadows.monarch(p)) { Msg.sys(p, "Die Schattenarmee gehört dem Schattenmonarchen."); return; }
        if (Store.get(p).shadows.isEmpty()) { Msg.sys(p, "Du hast noch keine Schatten. Erhebe sie nach einem Sieg (/arise)."); return; }
        Shadows.summonMarked(p);
        int m = Shadows.marked(p);
        int n = Shadows.active(p).size(), cap = Shadows.summonCap(p);
        Msg.actionbar(p, Msg.t(m > 0 ? "Markierte Schatten gerufen: " + n + " / " + cap : "Schatten gerufen: " + n + " / " + cap, net.minecraft.ChatFormatting.LIGHT_PURPLE));
    }

    private static void shadowsBack(ServerPlayer p) {
        int n = Shadows.active(p).size();
        Shadows.dismissAll(p);
        Msg.actionbar(p, Msg.t(n == 0 ? "Keine Schatten draußen." : n + " Schatten zurückgenommen.", net.minecraft.ChatFormatting.GRAY));
    }

    private static int self(CommandContext<CommandSourceStack> ctx, PlayerAction a) throws CommandSyntaxException {
        a.run(ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static void ok(CommandContext<CommandSourceStack> ctx, String s) {
        ctx.getSource().sendSuccess(() -> Msg.sys(s), true);
    }

    public static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext ctx, Commands.CommandSelection sel) {
        d.register(Commands.literal("status").executes(c -> self(c, StatusMenu::open)));
        for (String lit : new String[]{"2ndlife", "secondlife"}) d.register(Commands.literal(lit)
                .executes(c -> self(c, SecondLife::ask))
                .then(Commands.literal("ja").executes(c -> self(c, p -> SecondLife.answer(p, "yes"))))
                .then(Commands.literal("yes").executes(c -> self(c, p -> SecondLife.answer(p, "yes"))))
                .then(Commands.literal("nein").executes(c -> self(c, p -> SecondLife.answer(p, "no"))))
                .then(Commands.literal("no").executes(c -> self(c, p -> SecondLife.answer(p, "no")))));
        d.register(Commands.literal("menu").executes(c -> self(c, HubMenu::open)));
        d.register(Commands.literal("system")
                .executes(c -> self(c, StatusMenu::open))
                .then(Commands.literal("hud").executes(c -> self(c, p -> {
                    SysData s = SysData.get(p);
                    s.board = !s.board;
                    Msg.sys(p, "Seitenleiste " + (s.board ? "an." : "aus."));
                })))
                .then(Commands.literal("actionbar").executes(c -> self(c, p -> {
                    PlayerData pd = Store.get(p);
                    pd.hud = !pd.hud;
                    Msg.sys(p, "Actionbar " + (pd.hud ? "an." : "aus."));
                })))
                .then(Commands.literal("quests").executes(c -> self(c, StatusMenu::quests)))
                .then(Commands.literal("schatten").executes(c -> self(c, StatusMenu::shadows)))
                .then(Commands.literal("titel").executes(c -> self(c, StatusMenu::titles)))
                .then(Commands.literal("faehigkeiten").executes(c -> self(c, StatusMenu::skills))));
        d.register(Commands.literal("skill")
                .executes(c -> self(c, StatusMenu::skills))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> {
                            SharedSuggestionProvider.suggest(Skills.ALL.keySet(), b);
                            return SharedSuggestionProvider.suggest(dev.awakened.server.system.skills.SkillBook.ALL.keySet(), b);
                        })
                        .executes(c -> self(c, p -> Skills.use(p, StringArgumentType.getString(c, "name").toLowerCase())))));
        d.register(Commands.literal("arise").executes(c -> self(c, Shadows::arise)));
        // Schattenarmee per Taste (Awakened Client): ohne Menue rufen, zuruecknehmen, umschalten.
        d.register(Commands.literal("schatten")
                .executes(c -> self(c, StatusMenu::shadows))
                .then(Commands.literal("rufen").executes(c -> self(c, SysCommands::shadowsCall)))
                .then(Commands.literal("zurueck").executes(c -> self(c, SysCommands::shadowsBack)))
                .then(Commands.literal("wechsel").executes(c -> self(c, p -> {
                    if (Shadows.active(p).isEmpty()) shadowsCall(p); else shadowsBack(p);
                }))));
        d.register(Commands.literal("erhebe").executes(c -> self(c, Shadows::arise)));

        d.register(Commands.literal("fssys")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("level").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            Leveling.setLevel(p, IntegerArgumentType.getInteger(c, "n"));
                            ok(c, p.getGameProfile().name() + " ist jetzt Level " + Store.get(p).level + ".");
                            return 1;
                        }))))
                .then(Commands.literal("xp").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer(1)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            Leveling.give(p, IntegerArgumentType.getInteger(c, "n"), "Admin");
                            ok(c, p.getGameProfile().name() + " hat EXP erhalten.");
                            return 1;
                        }))))
                .then(Commands.literal("points").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            PlayerData pd = Store.get(p);
                            pd.points = Math.max(0, pd.points + IntegerArgumentType.getInteger(c, "n"));
                            ok(c, p.getGameProfile().name() + " hat jetzt " + pd.points + " Wertpunkte.");
                            return 1;
                        }))))
                .then(Commands.literal("max").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            Leveling.setLevel(p, SystemConfig.I.leveling.maxLevel);
                            PlayerData pd = Store.get(p);
                            pd.str = pd.agi = pd.vit = pd.intel = pd.sense = 200;
                            pd.points = 0;
                            // Ruhm fuer SSS: genug SSS-Gates als bezwungen zaehlen
                            pd.clears.merge("SSS", 0, Integer::sum);
                            if (pd.clears.get("SSS") < 12) pd.clears.put("SSS", 12);
                            StatEffects.apply(p);
                            p.setHealth(p.getMaxHealth());
                            ok(c, p.getGameProfile().name() + ": Level " + pd.level + ", alle Werte 200, Rang " + dev.awakened.server.core.HunterRank.of(pd).name() + ".");
                            return 1;
                        })))
                .then(Commands.literal("allmax").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            // Still: keine Chatmeldung, keine Toene, nur die Antwort an den Ausfuehrenden.
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            var sk = dev.awakened.server.system.skills.SkillData.get(p);
                            for (String id : dev.awakened.server.system.skills.SkillBook.ALL.keySet()) sk.stages.put(id, dev.awakened.server.system.skills.SkillDef.MAX_STAGE);
                            sk.bonus = Math.max(sk.bonus, sk.spent());
                            dev.awakened.server.system.skills.SkillData.save(p.getUUID());
                            SysData sd = SysData.get(p);
                            sd.titles.addAll(Titles.ALL.keySet());
                            Store.get(p).titleCount = sd.titles.size();
                            SysData.save(p.getUUID());
                            dev.awakened.server.gear.GearPlayer.get(p).unlockAll();
                            StatEffects.apply(p);
                            int n = dev.awakened.server.system.skills.SkillBook.ALL.size(), tt = sd.titles.size();
                            c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().name() + ": " + n + " Faehigkeiten auf Stufe 5, " + tt + " Titel."), false);
                            return 1;
                        })))
                .then(Commands.literal("monarch").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            // Still: Job und volle Schattenarmee ohne Ansage, Titel oder Toene.
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            int n = Quests.quietMonarch(p);
                            c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().name() + ": " + Quests.MONARCH + ", " + n + " Schatten (SSS, Stufe 30)."), false);
                            return 1;
                        })))
                .then(Commands.literal("rangliste").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            PlayerData pd = Store.get(p);
                            pd.hiddenRank = !pd.hiddenRank;
                            RankList.update(p);
                            ok(c, p.getGameProfile().name() + (pd.hiddenRank ? " steht nicht mehr in den Ranglisten." : " steht wieder in den Ranglisten."));
                            return 1;
                        })))
                .then(Commands.literal("autodaily").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            PlayerData pd = Store.get(p);
                            pd.autoDaily = !pd.autoDaily;
                            if (pd.autoDaily) Quests.completeDaily(p);
                            ok(c, "Dailies von " + p.getGameProfile().name() + (pd.autoDaily ? " erledigen sich jetzt von selbst." : " wieder normal."));
                            return 1;
                        })))
                .then(Commands.literal("daily")
                        .then(Commands.literal("reset").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            Quests.resetDaily(p);
                            ok(c, "Daily von " + p.getGameProfile().name() + " neu erzeugt.");
                            return 1;
                        })))
                        .then(Commands.literal("complete").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            Quests.completeDaily(p);
                            ok(c, "Daily von " + p.getGameProfile().name() + " abgeschlossen.");
                            return 1;
                        }))))
                .then(Commands.literal("penalty").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                    Store.get(p).penaltyPending = true;
                    Arena.startPenalty(p);
                    ok(c, p.getGameProfile().name() + " wurde in die Strafzone gebracht.");
                    return 1;
                })))
                .then(Commands.literal("job").then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("schritt", IntegerArgumentType.integer(0, 4)).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                            int step = IntegerArgumentType.getInteger(c, "schritt");
                            PlayerData pd = Store.get(p);
                            if (step >= 4) Quests.completeJob(p, p.position());
                            else {
                                pd.chains.put("job", step);
                                if (Quests.MONARCH.equals(pd.job)) { pd.job = ""; Shadows.dismissAll(p); }
                            }
                            ok(c, "Jobwechsel von " + p.getGameProfile().name() + ": Schritt " + step + ".");
                            return 1;
                        }))))
                .then(Commands.literal("info").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                    PlayerData pd = Store.get(p);
                    c.getSource().sendSuccess(() -> Component.literal(pd.name + ": Level " + pd.level + ", EXP " + pd.xp + "/" + Leveling.need(pd.level)
                            + ", Punkte " + pd.points + ", STR " + pd.str + " AGI " + pd.agi + " VIT " + pd.vit + " INT " + pd.intel + " WAH " + pd.sense
                            + ", Job " + (pd.job.isEmpty() ? "-" : pd.job) + ", Schatten " + pd.shadows.size() + ", Strafe " + pd.penaltyPending), false);
                    return 1;
                })))
                .then(Commands.literal("reload").executes(c -> {
                    SystemConfig.load();
                    ok(c, "system.json neu geladen.");
                    return 1;
                })));
    }
}
