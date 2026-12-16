package dev.awakened.server.bloodmoon;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /bloodmoon status|start|stop|test und /fsboss spawn|list (nur OP). */
final class Commands {
    private Commands() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(literal("bloodmoon")
                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                .then(literal("status").executes(Commands::status))
                .then(literal("start").executes(Commands::start))
                .then(literal("stop").executes(Commands::stop))
                .then(literal("test").executes(Commands::test)));
        d.register(literal("fsboss")
                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                .then(literal("list").executes(Commands::list))
                .then(literal("spawn")
                        .then(argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(NightBosses.BOSSES.keySet(), b))
                                .executes(c -> spawn(c, null))
                                .then(argument("rang", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Rank.values()).map(Enum::name).toList(), b))
                                        .executes(c -> spawn(c, StringArgumentType.getString(c, "rang")))))));
    }

    private static void ok(CommandSourceStack src, String s) { src.sendSuccess(() -> Msg.sys(s), true); }
    private static int fail(CommandSourceStack src, String s) { src.sendFailure(Msg.t(s, ChatFormatting.RED)); return 0; }

    private static int status(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        ServerLevel ow = s.overworld();
        long t = BloodMoon.clock(ow);
        long day = BloodMoon.dayOf(t);
        int tod = BloodMoon.timeOfDay(t);
        StringBuilder b = new StringBuilder();
        b.append("Blutmond: ").append(BloodMoon.isActive() ? "aktiv" : "nicht aktiv");
        if (BloodMoon.manual) b.append(" (Test)");
        b.append(". Tag ").append(day).append(", Zyklustag ").append(Math.floorMod(day, BloodMoon.CYCLE_DAYS) + 1).append("/").append(BloodMoon.CYCLE_DAYS);
        b.append(", Uhrzeit ").append(tod).append(".");
        long until = BloodMoon.daysUntilBlood(t);
        b.append(until == 0 ? " Blutmond heute Nacht." : " Nächster Blutmond in " + until + (until == 1 ? " Tag." : " Tagen."));
        if (BloodMoon.bossNight >= 0) b.append(" Nachtboss geplant um ").append(BloodMoon.bossAt).append(".");
        ok(c.getSource(), b.toString());
        return 1;
    }

    /** Springt die Overworld-Uhr zum naechsten Blutmond-Aufgang, damit auch der Himmel rot wird. */
    private static int start(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        if (BloodMoon.isNaturalActive()) return fail(c.getSource(), "Der Blutmond ist schon aktiv.");
        Holder<WorldClock> clock = BloodMoon.overworldClock(s);
        ServerClockManager cm = s.clockManager();
        ServerClockManager.MoveResult r = cm.moveToTimeMarker(clock, BloodMoon.MARK_RISE);
        if (r == ServerClockManager.MoveResult.NO_TIME_MARKER_FOUND) {
            // Datenpaket fehlt: selbst rechnen.
            long t = BloodMoon.clock(s.overworld());
            long period = (long) BloodMoon.CYCLE_DAYS * BloodMoon.DAY;
            long target = Math.floorDiv(t, period) * period + (BloodMoon.CYCLE_DAYS - 1L) * BloodMoon.DAY + BloodMoon.RISE;
            if (target <= t) target += period;
            cm.setTotalTicks(clock, target);
        }
        ok(c.getSource(), "Zeit auf den Blutmond-Aufgang gestellt.");
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        if (BloodMoon.manual) {
            BloodMoon.manual = false;
            ok(c.getSource(), "Blutmond-Test beendet.");
            return 1;
        }
        if (!BloodMoon.isNaturalActive()) return fail(c.getSource(), "Gerade ist kein Blutmond.");
        s.clockManager().moveToTimeMarker(BloodMoon.overworldClock(s), ClockTimeMarkers.DAY);
        ok(c.getSource(), "Zeit auf den Morgen gestellt, der Blutmond endet.");
        return 1;
    }

    private static int test(CommandContext<CommandSourceStack> c) {
        BloodMoon.manual = !BloodMoon.manual;
        ok(c.getSource(), BloodMoon.manual
                ? "Blutmond-Test an: Spawns, Bossleiste, Beute und Schlafverbot laufen. Der Himmel bleibt normal (hängt an der Uhr)."
                : "Blutmond-Test aus.");
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        MutableComponent m = Msg.sys("Nachtbosse:");
        for (var e : NightBosses.BOSSES.entrySet()) {
            MobSpec spec = Mobs.SPECS.get(e.getValue());
            m.append(Component.literal("\n "))
                    .append(Msg.t(e.getKey(), ChatFormatting.YELLOW))
                    .append(Msg.t(" " + (spec == null ? "?" : spec.name), ChatFormatting.GRAY));
        }
        int alive = 0;
        for (ServerLevel l : src.getServer().getAllLevels()) {
            for (Entity e : l.getAllEntities()) {
                if (!(e instanceof Mob mob) || !NightBosses.isNightBoss(mob) || !mob.isAlive()) continue;
                alive++;
                m.append(Component.literal("\n "))
                        .append(mob.getDisplayName())
                        .append(Msg.t(" bei " + mob.getBlockX() + ", " + mob.getBlockY() + ", " + mob.getBlockZ()
                                + " (" + (int) mob.getHealth() + "/" + (int) mob.getMaxHealth() + ")", ChatFormatting.GRAY));
            }
        }
        if (alive == 0) m.append(Msg.t("\n Gerade lebt kein Nachtboss.", ChatFormatting.GRAY));
        src.sendSuccess(() -> m, false);
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> c, String rankArg) {
        CommandSourceStack src = c.getSource();
        String id = NightBosses.resolve(StringArgumentType.getString(c, "id"));
        if (id == null) return fail(src, "Unbekannter Boss. /fsboss list zeigt alle.");
        ServerLevel l = src.getLevel();
        Rank rank;
        if (rankArg != null) {
            rank = Rank.parse(rankArg, null);
            if (rank == null) return fail(src, "Unbekannter Rang. Erlaubt: F, E, D, C, B, A, S, SS, SSS.");
        } else {
            rank = Kit.rankNear(l, src.getPosition(), 64);
        }
        Vec3 at = src.getPosition();
        if (src.getEntity() instanceof ServerPlayer p) {
            Vec3 look = p.getLookAngle().multiply(1, 0, 1);
            if (look.lengthSqr() > 1e-4) at = at.add(look.normalize().scale(6));
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
            if (Math.abs(y - p.getY()) < 6) at = new Vec3(at.x, y, at.z);
            else at = new Vec3(at.x, p.getY(), at.z);
        }
        Mob m = NightBosses.spawnAt(l, at, id, rank, 1.0, null);
        if (m == null) return fail(src, "Boss konnte nicht erscheinen.");
        if (src.getEntity() instanceof ServerPlayer p && Kit.fighter(p)) m.setTarget(p);
        src.sendSuccess(() -> Msg.sys("Boss erschienen: ").append(m.getDisplayName()), true);
        return 1;
    }
}
