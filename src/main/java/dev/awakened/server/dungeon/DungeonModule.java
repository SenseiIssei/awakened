package dev.awakened.server.dungeon;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Gates und Dungeons: Einstieg, Befehle, Gate-Schluessel. */
public final class DungeonModule {
    private DungeonModule() {}

    public static void init() {
        DungeonMobs.register();
        Bestiary.register();
        Dungeons.init();
        Gates.init();
        Hooks.gateKey = DungeonModule::key;
        Victory.init();
        God.init();
        GodHall.init();
        Kagerou.init();
        Himmelstor.init();
        Expedition.init();
        Protection.init();
        Sprungbann.init();
        DungeonBoard.init();
        GateMenu.init();
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack s = player.getItemInHand(hand);
            if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            String r = ItemB.tag(s).getStringOr("fs_gatekey", "");
            if (r.isEmpty()) return InteractionResult.PASS;
            if (p.level().dimension() != Level.OVERWORLD) {
                Msg.sys(p, "Gate-Schlüssel funktionieren nur in der Oberwelt.");
                return InteractionResult.FAIL;
            }
            Gate g = Gates.spawnNear(p, Rank.parse(r, Rank.F), null, null, true);
            if (g == null) { Msg.sys(p, "Hier kann sich kein Gate öffnen."); return InteractionResult.FAIL; }
            s.shrink(1);
            return InteractionResult.SUCCESS;
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("gate")
                    .executes(c -> list(c.getSource()))
                    .then(Commands.literal("list").executes(c -> list(c.getSource())))
                    .then(Commands.literal("spawn").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(Commands.argument("rang", StringArgumentType.word())
                                    .executes(c -> spawn(c.getSource(), StringArgumentType.getString(c, "rang"), null, null, null))
                                    .then(Commands.argument("art", StringArgumentType.word())
                                            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(Gate.Kind.values()).map(Enum::name), b))
                                            .executes(c -> spawn(c.getSource(), StringArgumentType.getString(c, "rang"), StringArgumentType.getString(c, "art"), null, null))
                                            .then(Commands.argument("thema", StringArgumentType.word())
                                                    .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(Theme.values()).map(Enum::name), b))
                                                    .executes(c -> spawn(c.getSource(), StringArgumentType.getString(c, "rang"), StringArgumentType.getString(c, "art"), StringArgumentType.getString(c, "thema"), null))
                                                    .then(Commands.argument("bauart", StringArgumentType.word())
                                                            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(Style.values()).map(Enum::name), b))
                                                            .executes(c -> spawn(c.getSource(), StringArgumentType.getString(c, "rang"), StringArgumentType.getString(c, "art"), StringArgumentType.getString(c, "thema"), StringArgumentType.getString(c, "bauart"))))))))
                    .then(Commands.literal("key").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(Commands.argument("rang", StringArgumentType.word()).executes(c -> {
                                ServerPlayer p = c.getSource().getPlayerOrException();
                                p.getInventory().add(key(Rank.parse(StringArgumentType.getString(c, "rang"), Rank.F)));
                                return 1;
                            })))
                    .then(Commands.literal("close").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
                        // Naechstes Gate in der eigenen Dimension, still (nur der Ausfuehrende sieht die Antwort).
                        net.minecraft.world.phys.Vec3 at = c.getSource().getPosition();
                        String dim = c.getSource().getLevel().dimension().identifier().toString();
                        Gate best = null;
                        double bd = Double.MAX_VALUE;
                        for (Gate g : Gates.OPEN) {
                            if (!dim.equals(g.dim)) continue;
                            double dd = at.distanceToSqr(g.x, g.y, g.z);
                            if (dd < bd) { bd = dd; best = g; }
                        }
                        if (best == null) { c.getSource().sendFailure(Component.literal("Kein Gate in dieser Welt.")); return 0; }
                        Gate g = best;
                        int far = (int) Math.sqrt(bd);
                        if (g.instance != null) g.instance.close(true);
                        Gates.closed(g);
                        c.getSource().sendSuccess(() -> Component.literal("Geschlossen: " + g.label() + " (" + far + " Bloecke entfernt)."), false);
                        return 1;
                    }))
                    .then(Commands.literal("closeall").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
                        for (Gate g : new java.util.ArrayList<>(Gates.OPEN)) {
                            if (g.instance != null) g.instance.close(true);
                            Gates.closed(g);
                        }
                        c.getSource().sendSuccess(() -> Component.literal("Alle Gates geschlossen."), true);
                        return 1;
                    })));
            d.register(Commands.literal("fsdebug").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("mob").then(Commands.argument("id", StringArgumentType.word())
                            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(dev.awakened.server.mobs.Mobs.SPECS.keySet(), b))
                            .executes(c -> mob(c.getSource(), StringArgumentType.getString(c, "id"), "C"))
                            .then(Commands.argument("rang", StringArgumentType.word()).executes(c -> mob(c.getSource(), StringArgumentType.getString(c, "id"), StringArgumentType.getString(c, "rang"))))))
                    .then(Commands.literal("parade").then(Commands.argument("anfang", StringArgumentType.word()).executes(c -> parade(c.getSource(), StringArgumentType.getString(c, "anfang")))))
                    .then(Commands.literal("skip").executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        Instance i = Dungeons.of(p);
                        if (i == null || !(i.special instanceof Expedition e)) { Msg.sys(p, "Nur in einer Expedition."); return 0; }
                        e.skip(p);
                        return 1;
                    }))
                    .then(Commands.literal("dungeon").then(Commands.argument("rang", StringArgumentType.word())
                            .then(Commands.argument("art", StringArgumentType.word()).then(Commands.argument("thema", StringArgumentType.word())
                                    .executes(c -> {
                                        var src = c.getSource();
                                        Gate g = new Gate();
                                        g.id = -System.nanoTime();
                                        g.rank = Rank.parse(StringArgumentType.getString(c, "rang"), Rank.F).name();
                                        g.kind = StringArgumentType.getString(c, "art").toUpperCase();
                                        Theme th = Theme.parse(StringArgumentType.getString(c, "thema"));
                                        g.theme = (th == null ? Theme.GOBLIN : th).name();
                                        g.dim = "minecraft:overworld";
                                        var lvl = dev.awakened.server.core.Instances.level(src.getServer());
                                        Instance inst = new Instance(g, lvl);
                                        String res = inst.selfTest();
                                        int mobs = lvl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, inst.region(), m -> true).size();
                                        inst.close(true);
                                        src.sendSuccess(() -> Component.literal("Test " + g.label() + ": " + res + ", Mobs in der Welt " + mobs), false);
                                        return 1;
                                    }))))));
            d.register(Commands.literal("dungeon")
                    .then(Commands.literal("leave").executes(c -> { Dungeons.leave(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("info").executes(c -> info(c.getSource()))));
        });
    }

    /** Gate-Schluessel: Rechtsklick oeffnet ein persoenliches Gate dieses Rangs. */
    public static ItemStack key(Rank r) {
        return ItemB.of(Items.ECHO_SHARD)
                .name(Component.empty().append(Msg.t("Gate-Schlüssel ", ChatFormatting.AQUA, ChatFormatting.BOLD)).append(Msg.rank(r)))
                .lore("Rechtsklick in der Oberwelt öffnet", ChatFormatting.GRAY)
                .lore("ein Gate dieser Stufe vor dir.", ChatFormatting.GRAY)
                .glow()
                .data(t -> t.putString("fs_gatekey", r.name()))
                .build();
    }

    private static int list(CommandSourceStack src) {
        if (Gates.OPEN.isEmpty()) { src.sendSuccess(() -> Msg.sys("Gerade ist kein Gate offen."), false); return 1; }
        Vec3 from = src.getPosition();
        for (Gate g : Gates.OPEN) {
            Vec3 at = new Vec3(g.x, g.y, g.z);
            long min = Math.max(0, g.ticksLeft / 1200);
            Component line = Component.empty().append(Msg.rank(g.rank())).append(Msg.t(" " + g.kind().title + ", " + g.theme().title + (g.style() == Style.KLASSISCH ? "" : ", " + g.style().title), ChatFormatting.WHITE))
                    .append(Msg.t("  " + (int) g.x + " " + (int) g.y + " " + (int) g.z + "  (" + (int) from.distanceTo(at) + " Blöcke " + Gates.direction(from, at) + ")", ChatFormatting.GRAY))
                    .append(Msg.t(g.instance != null && !g.instance.closed ? "  läuft" : "  noch " + min + " min", ChatFormatting.YELLOW));
            src.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int spawn(CommandSourceStack src, String rank, String kind, String theme, String style) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Gate.Kind k = null;
        if (kind != null) try { k = Gate.Kind.valueOf(kind.toUpperCase()); } catch (Exception ignored) {}
        Gate g = Gates.spawnNear(p, Rank.parse(rank, Rank.F), k, theme == null ? null : Theme.parse(theme), style == null ? null : Style.parse(style), true);
        src.sendSuccess(() -> Component.literal(g == null ? "Kein Platz für ein Gate." : "Gate " + g.id + " geöffnet: " + g.label()), true);
        return 1;
    }

    private static int mob(CommandSourceStack src, String id, String rank) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Vec3 v = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6));
        var m = dev.awakened.server.mobs.Mobs.spawn(p.level(), v.x, v.y, v.z, id, Rank.parse(rank, Rank.C), 1);
        src.sendSuccess(() -> Component.literal(m == null ? "Unbekannter Mob: " + id : "Da ist " + m.getName().getString()), false);
        return m == null ? 0 : 1;
    }

    /** Alle Mobs, deren Kennung so beginnt, regungslos in Reihen aufstellen (zum Anschauen). */
    private static int parade(CommandSourceStack src, String prefix) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Vec3 f = p.getLookAngle().multiply(1, 0, 1).normalize(), s = new Vec3(-f.z, 0, f.x);
        int n = 0;
        for (String id : new java.util.TreeSet<>(dev.awakened.server.mobs.Mobs.SPECS.keySet())) {
            if (!id.startsWith(prefix)) continue;
            Vec3 v = p.position().add(f.scale(7 + n / 5 * 5)).add(s.scale((n % 5 - 2) * 4.5));
            var m = dev.awakened.server.mobs.Mobs.spawn(p.level(), v.x, v.y, v.z, id, Rank.C, 1);
            if (m == null) continue;
            m.setNoAi(true);
            m.setYRot(p.getYRot() + 180);
            m.setYHeadRot(p.getYRot() + 180);
            m.setYBodyRot(p.getYRot() + 180);
            n++;
        }
        int k = n;
        src.sendSuccess(() -> Component.literal(k + " Mobs aufgestellt."), false);
        return n;
    }

    private static int info(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Instance i = Dungeons.of(p);
        if (i == null) { Msg.sys(p, "Du bist in keinem Gate."); return 1; }
        if (i.special != null) { Msg.sys(p, i.gate.label() + ": " + i.special.info() + ", " + i.players.size() + " Spieler."); return 1; }
        long done = i.layout.rooms.stream().filter(r -> r.cleared).count();
        Msg.sys(p, i.gate.label() + ": " + done + "/" + i.layout.rooms.size() + " Räume, " + i.players.size() + " Spieler.");
        return 1;
    }
}
