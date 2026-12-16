package dev.awakened.server.admin;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.dungeon.AdminGate;
import dev.awakened.server.dungeon.Gate;
import dev.awakened.server.system.Arena;
import dev.awakened.server.system.Quests;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Admin-Werkzeuge: /fa mit Unterbefehlen und ein Truhen-Menue (Taste F9 in
 * Awakened Client). Nur Ops; Antworten sieht nur der Admin.
 */
public final class AdminModule {
    private AdminModule() {}

    /** Eine Aktion an einem Spieler: Befehl, Knopf im Menue, Ausfuehrung. */
    private record Act(String cmd, String label, Item icon, ChatFormatting color, String help, boolean gate, boolean closes,
                       BiFunction<ServerPlayer, ServerPlayer, String> run) {}

    private static final List<Act> ACTS = new ArrayList<>();
    /** Wohin "Zurueck" fuehrt: Ort vor dem letzten Admin-Sprung. */
    private record Back(ResourceKey<Level> dim, Vec3 pos, float yRot, float xRot) {}
    private static final Map<UUID, Back> BACK = new HashMap<>();

    static {
        // Gate
        gate("raetsel", "Rätsel lösen", Items.KNOWLEDGE_BOOK, ChatFormatting.LIGHT_PURPLE, "Nur das Rätsel: Siegel vor dem Boss, Kettenraum, Rätsel-Ebene", (a, t) -> AdminGate.solve(t));
        gate("skip", "Abschnitt überspringen", Items.FEATHER, ChatFormatting.AQUA, "Zeitflur, Sprungprüfung, Raum, Ebene oder Expeditionsabschnitt", (a, t) -> AdminGate.skip(t));
        gate("gegner", "Gegner weg", Items.IRON_SWORD, ChatFormatting.RED, "Alle Gegner im Umkreis von 32 Blöcken (ohne Boss)", (a, t) -> AdminGate.mobs(t));
        gate("boss", "Zum Boss", Items.WITHER_SKELETON_SKULL, ChatFormatting.DARK_RED, "Siegel brechen und in den Bossraum", (a, t) -> AdminGate.boss(t));
        gate("sieg", "Gate abschließen", Items.NETHER_STAR, ChatFormatting.GOLD, "Sofort bezwungen, Beute und Ausgang beim Spieler", (a, t) -> AdminGate.win(t));
        gate("leben", "Leben und Versuche zurück", Items.TOTEM_OF_UNDYING, ChatFormatting.YELLOW, "In allen offenen Gates, auch der eine Versuch", (a, t) -> AdminGate.forgive(t));
        gate("zeit", "+5 Minuten", Items.CLOCK, ChatFormatting.YELLOW, "Mehr Zeit bei Zeit-Gates", (a, t) -> AdminGate.addTime(t, 5));
        gate("raus", "Aus dem Gate holen", Items.OAK_DOOR, ChatFormatting.WHITE, "Auch aus roten Gates", (a, t) -> AdminGate.out(t));
        // Spieler
        player("heilen", "Heilen", Items.GOLDEN_APPLE, ChatFormatting.GREEN, "Leben, Hunger, Feuer und schlechte Effekte", false, (a, t) -> heal(t));
        player("zu", "Zu ihm", Items.ENDER_PEARL, ChatFormatting.DARK_AQUA, "Teleport zum Spieler (\"Zurück\" bringt dich wieder her)", true, AdminModule::goTo);
        player("holen", "Zu mir holen", Items.LEAD, ChatFormatting.DARK_AQUA, "Holt den Spieler zu dir", true, AdminModule::fetch);
        player("inv", "Inventar", Items.CHEST, ChatFormatting.GOLD, "Ansehen und ändern, live", true, (a, t) -> { invsee(a, t); return null; });
        player("ender", "Endertruhe", Items.ENDER_CHEST, ChatFormatting.DARK_PURPLE, "Ansehen und ändern, live", true, (a, t) -> { endersee(a, t); return null; });
        player("strafe", "Strafzone / Prüfung beenden", Items.SAND, ChatFormatting.GOLD, "Strafe gilt als verbüßt, Prüfung als bestanden", false, (a, t) -> Arena.release(t));
        player("daily", "Daily erledigen", Items.WRITABLE_BOOK, ChatFormatting.AQUA, "Alle Ziele der heutigen Quest", false, (a, t) -> { Quests.completeDaily(t); return "Daily von " + name(t) + " erledigt."; });
    }

    private static void gate(String cmd, String label, Item icon, ChatFormatting col, String help, BiFunction<ServerPlayer, ServerPlayer, String> run) {
        ACTS.add(new Act(cmd, label, icon, col, help, true, false, run));
    }

    private static void player(String cmd, String label, Item icon, ChatFormatting col, String help, boolean closes, BiFunction<ServerPlayer, ServerPlayer, String> run) {
        ACTS.add(new Act(cmd, label, icon, col, help, false, closes, run));
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> {
            LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("fa")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(c -> { main(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("zurueck").executes(c -> { reply(c.getSource(), back(c.getSource().getPlayerOrException())); return 1; }))
                    .then(Commands.literal("gates").executes(c -> { gates(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("zeit").then(Commands.argument("spieler", EntityArgument.player())
                            .executes(c -> { reply(c.getSource(), AdminGate.addTime(EntityArgument.getPlayer(c, "spieler"), 5)); return 1; })
                            .then(Commands.argument("minuten", IntegerArgumentType.integer(1, 120))
                                    .executes(c -> { reply(c.getSource(), AdminGate.addTime(EntityArgument.getPlayer(c, "spieler"), IntegerArgumentType.getInteger(c, "minuten"))); return 1; }))))
                    .then(Commands.literal("info").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                        ServerPlayer t = EntityArgument.getPlayer(c, "spieler");
                        reply(c.getSource(), name(t) + ": " + String.join(" | ", status(t)));
                        return 1;
                    })))
                    .then(Commands.literal("endlos").then(Commands.argument("rang", com.mojang.brigadier.arguments.StringArgumentType.word())
                            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(dev.awakened.server.core.Rank.values()).map(Enum::name), b))
                            .then(Commands.argument("spieler", EntityArgument.players()).executes(c -> {
                                var r = dev.awakened.server.core.Rank.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "rang"), dev.awakened.server.core.Rank.SSS);
                                reply(c.getSource(), AdminGate.endless(r, EntityArgument.getPlayers(c, "spieler")));
                                return 1;
                            }))))
                    .then(Commands.literal("god").then(Commands.argument("stufe", IntegerArgumentType.integer(1, 5))
                            .then(Commands.argument("spieler", EntityArgument.players()).executes(c -> {
                                reply(c.getSource(), dev.awakened.server.dungeon.AdminGate.god(IntegerArgumentType.getInteger(c, "stufe"), EntityArgument.getPlayers(c, "spieler")));
                                return 1;
                            }))))
                    .then(Commands.literal("kiste").then(Commands.argument("stufe", com.mojang.brigadier.arguments.StringArgumentType.word())
                            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(dev.awakened.server.gear.Kisten.Tier.values()).map(t -> t.name().toLowerCase()), b))
                            .then(Commands.argument("spieler", EntityArgument.players()).executes(c -> kiste(c, 1))
                                    .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 64)).executes(c -> kiste(c, IntegerArgumentType.getInteger(c, "anzahl")))))))
                    .then(Commands.literal("godstufe").then(Commands.argument("spieler", EntityArgument.player())
                            .then(Commands.argument("stufe", IntegerArgumentType.integer(0, 5)).executes(c -> {
                                ServerPlayer t = EntityArgument.getPlayer(c, "spieler");
                                dev.awakened.server.core.Store.get(t).god = IntegerArgumentType.getInteger(c, "stufe");
                                reply(c.getSource(), name(t) + " steht jetzt auf God " + IntegerArgumentType.getInteger(c, "stufe") + ".");
                                return 1;
                            }))))
                    .then(Commands.literal("himmelstor").then(Commands.literal("zu").executes(c -> {
                        reply(c.getSource(), dev.awakened.server.dungeon.AdminGate.himmelstorZu());
                        return 1;
                    })).then(Commands.argument("spieler", EntityArgument.players()).executes(c -> {
                        reply(c.getSource(), dev.awakened.server.dungeon.AdminGate.himmelstor(EntityArgument.getPlayers(c, "spieler")));
                        return 1;
                    })))
                    .then(Commands.literal("kagerou").then(Commands.argument("spieler", EntityArgument.players()).executes(c -> {
                        reply(c.getSource(), dev.awakened.server.dungeon.AdminGate.kagerou(EntityArgument.getPlayers(c, "spieler")));
                        return 1;
                    })))
                    .then(Commands.literal("spieler").then(Commands.argument("spieler", EntityArgument.player())
                            .executes(c -> { playerMenu(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "spieler")); return 1; })));
            for (Act a : ACTS) {
                if (a.cmd.equals("zeit")) continue;
                root.then(Commands.literal(a.cmd).then(Commands.argument("spieler", EntityArgument.player()).executes(c -> run(c, a))));
            }
            d.register(root);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> BACK.remove(h.player.getUUID()));
    }

    private static int run(CommandContext<CommandSourceStack> c, Act a) throws CommandSyntaxException {
        ServerPlayer admin = c.getSource().getPlayerOrException();
        String r = a.run.apply(admin, EntityArgument.getPlayer(c, "spieler"));
        if (r != null) reply(c.getSource(), r);
        return 1;
    }

    private static void reply(CommandSourceStack src, String s) {
        // Direkt an den Admin: haengt nicht an der Spielregel sendCommandFeedback.
        if (src.getPlayer() != null) { tell(src.getPlayer(), s); return; }
        src.sendSuccess(() -> Msg.t("[Admin] ", ChatFormatting.GOLD).append(Msg.t(s, ChatFormatting.WHITE)), false);
    }

    private static void tell(ServerPlayer admin, String s) {
        if (s == null) return;
        admin.sendSystemMessage(Msg.t("[Admin] ", ChatFormatting.GOLD).append(Msg.t(s, ChatFormatting.WHITE)));
    }

    private static String name(ServerPlayer p) { return p.getGameProfile().name(); }

    // ── Spieler-Aktionen ────────────────────────────────────────────────

    private static String heal(ServerPlayer t) {
        t.setHealth(t.getMaxHealth());
        t.getFoodData().setFoodLevel(20);
        t.getFoodData().setSaturation(20f);
        t.clearFire();
        t.fallDistance = 0;
        for (MobEffectInstance e : new ArrayList<>(t.getActiveEffects()))
            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) t.removeEffect(e.getEffect());
        return name(t) + " ist geheilt.";
    }

    private static void remember(ServerPlayer a) {
        BACK.put(a.getUUID(), new Back(a.level().dimension(), a.position(), a.getYRot(), a.getXRot()));
    }

    private static String goTo(ServerPlayer a, ServerPlayer t) {
        if (a == t) return "Das bist du.";
        remember(a);
        a.teleportTo(t.level(), t.getX(), t.getY(), t.getZ(), Set.of(), t.getYRot(), t.getXRot(), true);
        return "Bei " + name(t) + ". (/fa zurueck)";
    }

    private static String fetch(ServerPlayer a, ServerPlayer t) {
        if (a == t) return "Das bist du.";
        t.teleportTo(a.level(), a.getX(), a.getY(), a.getZ(), Set.of(), a.getYRot(), 0f, true);
        t.fallDistance = 0;
        return name(t) + " ist bei dir.";
    }

    private static String back(ServerPlayer a) {
        Back b = BACK.remove(a.getUUID());
        if (b == null) return "Kein Rückweg gemerkt.";
        ServerLevel lv = a.level().getServer().getLevel(b.dim);
        if (lv == null) return "Die Welt gibt es nicht mehr.";
        a.teleportTo(lv, b.pos.x, b.pos.y, b.pos.z, Set.of(), b.yRot, b.xRot, true);
        a.fallDistance = 0;
        return "Zurück.";
    }

    private static void invsee(ServerPlayer a, ServerPlayer t) {
        InvView v = new InvView(t);
        a.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(MenuType.GENERIC_9x5, id, inv, v, 5),
                Component.literal("Inventar " + name(t))));
    }

    private static void endersee(ServerPlayer a, ServerPlayer t) {
        a.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, t.getEnderChestInventory()),
                Component.literal("Endertruhe " + name(t))));
    }

    // ── Menue ───────────────────────────────────────────────────────────

    private static ItemStack head(ServerPlayer t, List<String> lore) {
        ItemStack s = new ItemStack(Items.PLAYER_HEAD);
        s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(t.getGameProfile()));
        ItemB b = ItemB.of(s).name(name(t), ChatFormatting.WHITE, ChatFormatting.BOLD);
        for (String l : lore) b.lore(l, ChatFormatting.GRAY);
        return b.build();
    }

    private static List<String> status(ServerPlayer t) {
        List<String> l = new ArrayList<>();
        l.add("Leben " + Math.round(t.getHealth()) + "/" + Math.round(t.getMaxHealth()) + ", Hunger " + t.getFoodData().getFoodLevel());
        l.add(t.level().dimension().identifier().getPath() + "  " + (int) t.getX() + " " + (int) t.getY() + " " + (int) t.getZ());
        l.addAll(AdminGate.info(t));
        return l;
    }

    private static ItemStack button(Act a) {
        return ItemB.of(a.icon).name(a.label, a.color, ChatFormatting.BOLD).lore(a.help, ChatFormatting.GRAY)
                .lore("/fa " + a.cmd + " <spieler>", ChatFormatting.DARK_GRAY).build();
    }

    private static ItemStack simple(Item i, String name, ChatFormatting col, String... lore) {
        ItemB b = ItemB.of(i).name(name, col, ChatFormatting.BOLD);
        for (String l : lore) b.lore(l, ChatFormatting.GRAY);
        return b.build();
    }

    private static void cmd(ServerPlayer a, String command) {
        a.level().getServer().getCommands().performPrefixedCommand(a.createCommandSourceStack(), command);
    }

    /** Hauptseite: alle Spieler, unten Server-Knoepfe. */
    public static void main(ServerPlayer a) {
        Gui g = new Gui(6, Msg.t("Admin", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        List<ServerPlayer> all = a.level().getServer().getPlayerList().getPlayers();
        for (int i = 0; i < Math.min(36, all.size()); i++) {
            ServerPlayer t = all.get(i);
            List<String> lore = status(t);
            lore.add("");
            lore.add("Klick: Aktionen");
            g.set(i, head(t, lore), c -> playerMenu(c.player(), t));
        }
        g.set(45, simple(Items.ENDER_EYE, "Gates", ChatFormatting.AQUA, AdminGate.open().size() + " offen", "Hinspringen, schließen, öffnen"), c -> gates(c.player()));
        g.set(46, simple(Items.SUNFLOWER, "Tag", ChatFormatting.YELLOW), c -> cmd(c.player(), "time set day"));
        g.set(47, simple(Items.CANDLE, "Nacht", ChatFormatting.DARK_BLUE), c -> cmd(c.player(), "time set night"));
        g.set(48, simple(Items.DYE.pick(DyeColor.LIGHT_BLUE), "Wetter klar", ChatFormatting.AQUA), c -> cmd(c.player(), "weather clear"));
        g.set(49, simple(Items.REDSTONE, "Blutmond starten", ChatFormatting.DARK_RED, "Rechtsklick: beenden"),
                c -> cmd(c.player(), c.right() ? "bloodmoon stop" : "bloodmoon start"));
        g.set(50, simple(Items.GOLDEN_CARROT, "Alle heilen", ChatFormatting.GREEN), c -> {
            for (ServerPlayer t : c.player().level().getServer().getPlayerList().getPlayers()) heal(t);
            tell(c.player(), "Alle geheilt.");
        });
        g.set(51, simple(Items.BOOK, "Speichern", ChatFormatting.WHITE, "save-all"), c -> cmd(c.player(), "save-all"));
        g.set(52, simple(Items.CHORUS_FRUIT, "Zurück", ChatFormatting.LIGHT_PURPLE, "Zum Ort vor dem letzten Admin-Sprung"), c -> { c.player().closeContainer(); tell(c.player(), back(c.player())); });
        g.set(53, simple(Items.BARRIER, "Schließen", ChatFormatting.RED), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(a);
    }

    /** Alle Aktionen fuer einen Spieler. */
    public static void playerMenu(ServerPlayer a, ServerPlayer t) {
        Gui g = new Gui(6, Msg.t("Admin: " + name(t), ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        g.set(4, head(t, status(t)), c -> playerMenu(c.player(), t));
        g.set(9, simple(Items.END_PORTAL_FRAME, "Gate", ChatFormatting.AQUA, AdminGate.inGate(t) ? "Ist in einem Gate" : "In keinem Gate"));
        g.set(27, simple(Items.ARMOR_STAND, "Spieler", ChatFormatting.GREEN));
        int gi = 10, pi = 28;
        for (Act act : ACTS) {
            int slot = act.gate ? gi++ : pi++;
            g.set(slot, button(act), c -> {
                ServerPlayer ad = c.player();
                if (t.hasDisconnected()) { tell(ad, name(t) + " ist nicht mehr da."); ad.closeContainer(); return; }
                if (act.closes) ad.closeContainer();
                tell(ad, act.run.apply(ad, t));
                if (!act.closes) c.gui().set(4, head(t, status(t)), cc -> playerMenu(cc.player(), t));
            });
        }
        g.set(45, simple(Items.ARROW, "Zurück", ChatFormatting.WHITE), c -> main(c.player()));
        g.set(53, simple(Items.BARRIER, "Schließen", ChatFormatting.RED), c -> c.player().closeContainer());
        g.fillDefault();
        g.open(a);
    }

    private static Item rankIcon(Gate gate) {
        if (gate.turnedRed || gate.kind().name().equals("RED")) return Items.STAINED_GLASS.pick(DyeColor.RED);
        return switch (gate.rank()) {
            case F, E -> Items.STAINED_GLASS.pick(DyeColor.WHITE);
            case D, C -> Items.STAINED_GLASS.pick(DyeColor.LIME);
            case B, A -> Items.STAINED_GLASS.pick(DyeColor.BLUE);
            case S -> Items.STAINED_GLASS.pick(DyeColor.PURPLE);
            default -> Items.STAINED_GLASS.pick(DyeColor.BLACK);
        };
    }

    /** Offene Gates; unten Gates aller Raenge oeffnen. */
    public static void gates(ServerPlayer a) {
        Gui g = new Gui(6, Msg.t("Admin: Gates", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        List<Gate> open = AdminGate.open();
        Vec3 me = a.position();
        for (int i = 0; i < Math.min(36, open.size()); i++) {
            Gate gate = open.get(i);
            List<String> who = AdminGate.names(gate);
            ItemB b = ItemB.of(rankIcon(gate)).name(Msg.t(gate.label(), Msg.rankColor(gate.rank()), ChatFormatting.BOLD))
                    .lore(gate.style().title + ", " + gate.kind().title, ChatFormatting.GRAY)
                    .lore((int) gate.x + " " + (int) gate.y + " " + (int) gate.z + "  (" + (int) me.distanceTo(new Vec3(gate.x, gate.y, gate.z)) + " Blöcke)", ChatFormatting.GRAY)
                    .lore(gate.cleared ? "Bezwungen" : "Noch " + Math.max(0, gate.ticksLeft / 1200) + " min", ChatFormatting.YELLOW)
                    .lore(who.isEmpty() ? "Niemand drin" : "Drin: " + String.join(", ", who), who.isEmpty() ? ChatFormatting.DARK_GRAY : ChatFormatting.GREEN)
                    .blank()
                    .lore("Klick: hinspringen", ChatFormatting.WHITE)
                    .lore("Shift-Klick: schließen (wirft alle raus)", ChatFormatting.RED);
            if (!who.isEmpty()) b.glow();
            g.set(i, b.build(), c -> {
                if (c.shift()) { tell(c.player(), AdminGate.close(gate)); gates(c.player()); return; }
                remember(c.player());
                c.player().closeContainer();
                tell(c.player(), AdminGate.tp(c.player(), gate) ? "Am Gate " + gate.label() + ". (/fa zurueck)" : "Die Welt des Gates fehlt.");
            });
        }
        Rank[] ranks = Rank.values();
        for (int i = 0; i < ranks.length && i < 9; i++) {
            Rank r = ranks[i];
            g.set(36 + i, ItemB.of(Items.ECHO_SHARD).name(Msg.t("Gate " + r.name() + " öffnen", Msg.rankColor(r), ChatFormatting.BOLD))
                    .lore("Vor dir, still (nur du bekommst die Meldung)", ChatFormatting.GRAY).build(), c -> {
                tell(c.player(), AdminGate.spawn(c.player(), r));
                gates(c.player());
            });
        }
        g.set(45, simple(Items.ARROW, "Zurück", ChatFormatting.WHITE), c -> main(c.player()));
        g.set(53, simple(Items.BARRIER, "Schließen", ChatFormatting.RED), c -> c.player().closeContainer());
        g.fill(ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)).name(Component.literal(" ")).build());
        g.open(a);
    }

    private static int kiste(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var t = dev.awakened.server.gear.Kisten.Tier.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "stufe"));
        if (t == null) { reply(c.getSource(), "Unbekannte Kiste."); return 0; }
        var ps = EntityArgument.getPlayers(c, "spieler");
        for (ServerPlayer p : ps) for (int i = 0; i < n; i++) dev.awakened.server.gear.Mat.give(p, dev.awakened.server.gear.Kisten.of(t));
        reply(c.getSource(), n + "x " + t.title + " an " + ps.size() + " Spieler.");
        return 1;
    }
}
