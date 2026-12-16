package dev.awakened.server.wabe;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.hell.Hoellenschlund;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.pvp.Duel;
import dev.awakened.server.pvp.PvpLobby;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Wabenreich: eigene Hoehlenwelt aus Honigwaben (Dimension awakened:wabenreich, Datenpaket).
 *
 * Hinein: Wabenschluessel (herstellbar) an einen Bienenstock oder ein Bienennest halten. Davor
 * oeffnet sich fuer einige Sekunden ein goldener Wirbel; wer hineintritt, landet in der
 * Ankunftshalle. Jede Oeffnung kostet eine Ladung, Schluesselzellen von Gegnern laden nach.
 * Heim: mit dem Schluessel (Schleichen + Rechtsklick) oder an einer Rueckkehr-Wabe
 * (Ankunftshalle, Thronkammer). Gesperrt im Hoellenschlund, im Duell, in der PvP-Lobby und in Gates.
 *
 * Gegner, Boss und Beute: WabeLeben. Gegner-Bauplaene: WabeGegner.
 */
public final class Wabenreich {
    private Wabenreich() {}

    public static final ResourceKey<Level> REICH = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Awakened.ID, "wabenreich"));

    static final String DATA = "fs_wabe", CHARGE = "fs_wabe_ladung", KEY = "schluessel", CELL = "zelle";
    public static final int MAX_LADUNG = 9, ZELLEN_FUER_SCHLUESSEL = 3;
    /** Ankunftshalle und Thronkammer: Mittelpunkt auf Bodenhoehe (der Boden liegt eins tiefer), Radius, Kuppelhoehe. */
    public static final BlockPos HALLE = new BlockPos(0, 61, 0), THRON = new BlockPos(240, 50, -176);
    static final int HALLE_R = 9, HALLE_H = 7, THRON_R = 17, THRON_H = 12;
    /** Rueckkehr-Wabe: in der Welt selbst kommt dieser Block nicht vor. */
    public static final Block AUSGANG = Blocks.CHISELED_RESIN_BRICKS;
    static final int WIRBEL_TICKS = 160;
    private static final double WIRBEL_R = 1.3;

    record Wirbel(ResourceKey<Level> dim, Vec3 at, long until, Set<UUID> done) {}

    /** Offene Wirbel (hoechstens eine Handvoll, laufen nach Sekunden ab). */
    private static final List<Wirbel> WIRBEL = new ArrayList<>();
    private static boolean wirbelTakt;
    private static final RandomSource R = RandomSource.create();

    public static void init() {
        WabeGegner.register();
        WabeLeben.init();
        UseBlockCallback.EVENT.register(Wabenreich::useBlock);
        UseItemCallback.EVENT.register(Wabenreich::useItem);
        PlayerBlockBreakEvents.BEFORE.register((level, p, pos, state, be) -> level.dimension() != REICH || p.isCreative() || !geschuetzt(pos));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { WIRBEL.clear(); wirbelTakt = false; });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("fa")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("wabe")
                            .executes(c -> { reply(c.getSource(), WabeLeben.liste(c.getSource().getServer())); return 1; })
                            .then(Commands.literal("liste").executes(c -> { reply(c.getSource(), WabeLeben.liste(c.getSource().getServer())); return 1; }))
                            .then(Commands.literal("besuchen").executes(c -> {
                                ServerPlayer p = c.getSource().getPlayerOrException();
                                if (level(p.level().getServer()) == null) { reply(c.getSource(), "Das Wabenreich fehlt (Datenpaket?)."); return 0; }
                                enter(p);
                                return 1;
                            }))
                            .then(Commands.literal("boss").executes(c -> { reply(c.getSource(), WabeLeben.bossNow(c.getSource().getServer())); return 1; }))
                            .then(Commands.literal("schluessel")
                                    .executes(c -> { give(List.of(c.getSource().getPlayerOrException()), key(3)); reply(c.getSource(), "Wabenschlüssel gegeben."); return 1; })
                                    .then(Commands.argument("spieler", EntityArgument.players())
                                            .executes(c -> { give(EntityArgument.getPlayers(c, "spieler"), key(3)); reply(c.getSource(), "Wabenschlüssel gegeben."); return 1; })))));
            d.register(Commands.literal("wabenreich").executes(c -> { info(c.getSource().getPlayerOrException()); return 1; }));
        });
    }

    // ---------------------------------------------------------------- Abfragen

    public static ServerLevel level(MinecraftServer s) { return s.getLevel(REICH); }

    public static boolean inside(ServerPlayer p) { return p.level().dimension() == REICH; }

    private static void reply(CommandSourceStack s, String t) { s.sendSuccess(() -> Msg.t(t, ChatFormatting.GOLD), false); }

    /** Warum dieser Spieler gerade nicht ins Wabenreich darf, oder null. */
    public static String gesperrt(ServerPlayer p) {
        if (Hoellenschlund.bound(p)) return "Der Höllenschlund lässt dich nicht gehen.";
        if (Hooks.inDuel.test(p) || Duel.fighting(p)) return "Nicht während eines Duells.";
        if (PvpLobby.inside(p)) return "Nicht in der PvP-Lobby.";
        if (p.level().dimension() == Instances.DUNGEON || Instances.inInstance(p)) return "Nicht in einem Gate.";
        return null;
    }

    /** Ankunftshalle und Thronkammer sind fest (kein Abbauen). */
    static boolean geschuetzt(BlockPos b) {
        return in(b, HALLE, HALLE_R + 2, HALLE_H + 2) || in(b, THRON, THRON_R + 2, THRON_H + 2);
    }

    private static boolean in(BlockPos b, BlockPos c, int r, int h) {
        int dx = b.getX() - c.getX(), dz = b.getZ() - c.getZ(), dy = b.getY() - c.getY();
        return dy >= -4 && dy <= h && dx * dx + dz * dz <= r * r;
    }

    /** Ruhezone um die Ankunftshalle und die Thronkammer (dort entstehen keine normalen Gegner). */
    static boolean ruhig(double x, double z) {
        double hx = x - HALLE.getX(), hz = z - HALLE.getZ(), tx = x - THRON.getX(), tz = z - THRON.getZ();
        return hx * hx + hz * hz < 26 * 26 || tx * tx + tz * tz < 24 * 24;
    }

    // ---------------------------------------------------------------- Items

    /** Wabenschluessel mit n Ladungen (Grundlage wie die Schmiede-Materialien: Pruefungsschluessel mit eigenen Daten). */
    public static ItemStack key(int n) {
        ItemStack s = ItemB.of(Items.TRIAL_KEY).data(t -> { t.putString(DATA, KEY); t.putInt(CHARGE, n); }).build();
        lore(s);
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        return s;
    }

    /** Schluesselzelle: seltene Beute, laedt den Schluessel auf oder wird zu dritt ein neuer. */
    public static ItemStack cell(int n) {
        ItemStack s = ItemB.of(Items.TRIAL_KEY, Math.max(1, n)).name("Schlüsselzelle", ChatFormatting.GOLD)
                .lore("Ein Stück eines Wabenschlüssels, noch warm.", ChatFormatting.GRAY).blank()
                .lore("Rechtsklick: lädt deinen Wabenschlüssel um 1 auf.", ChatFormatting.YELLOW)
                .lore("Ohne Schlüssel werden 3 Zellen zu einem neuen.", ChatFormatting.DARK_GRAY)
                .data(t -> t.putString(DATA, CELL)).build();
        s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("honeycomb"));
        return s;
    }

    public static boolean isKey(ItemStack s) { return kind(s).equals(KEY); }

    public static boolean isCell(ItemStack s) { return kind(s).equals(CELL); }

    private static String kind(ItemStack s) {
        if (s == null || s.isEmpty() || !s.is(Items.TRIAL_KEY) || !s.has(DataComponents.CUSTOM_DATA)) return "";
        return ItemB.tag(s).getStringOr(DATA, "");
    }

    public static int charge(ItemStack s) { return ItemB.tag(s).getIntOr(CHARGE, 3); }

    static void charge(ItemStack s, int n) {
        net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt(CHARGE, Math.max(0, Math.min(MAX_LADUNG, n))));
        lore(s);
    }

    /** Name und Beschreibung nach der Ladung (auch fuer hergestellte Schluessel aus dem Rezept). */
    private static void lore(ItemStack s) {
        int n = charge(s);
        ItemStack b = ItemB.of(Items.TRIAL_KEY).name("Wabenschlüssel", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore(Msg.t("Ladungen: " + n + " / " + MAX_LADUNG, n > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED))
                .lore("Rechtsklick auf einen Bienenstock oder ein Bienennest:", ChatFormatting.GRAY)
                .lore("ein goldener Wirbel öffnet sich für einige Sekunden.", ChatFormatting.GRAY)
                .lore("Wer darin steht, kommt ins Wabenreich.", ChatFormatting.GRAY).blank()
                .lore("Im Wabenreich: Schleichen + Rechtsklick führt heim.", ChatFormatting.DARK_GRAY)
                .lore("Schlüsselzellen laden ihn auf.", ChatFormatting.DARK_GRAY).build();
        s.set(DataComponents.CUSTOM_NAME, b.get(DataComponents.CUSTOM_NAME));
        s.set(DataComponents.LORE, b.get(DataComponents.LORE));
    }

    private static void give(Collection<ServerPlayer> ps, ItemStack s) {
        for (ServerPlayer p : ps) dev.awakened.server.gear.Mat.give(p, s.copy());
    }

    // ---------------------------------------------------------------- Klicks

    private static InteractionResult useBlock(net.minecraft.world.entity.player.Player pl, Level level, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(pl instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        ItemStack s = p.getItemInHand(hand);
        if (level.dimension() == REICH) {
            if (hand == InteractionHand.MAIN_HAND && Store.world.wabeAusgang.contains(pos.asLong())) {
                Tasks.later(1, () -> home(p));
                return InteractionResult.SUCCESS;
            }
            if (isKey(s)) {
                if (p.isShiftKeyDown()) Tasks.later(1, () -> home(p));
                else Msg.actionbar(p, Msg.t("Du bist schon im Wabenreich. Schleichen + Rechtsklick führt heim.", ChatFormatting.GOLD));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (!isKey(s) || !level.getBlockState(pos).is(BlockTags.BEEHIVES)) return InteractionResult.PASS;
        open(p, s, pos, hit.getDirection());
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult useItem(net.minecraft.world.entity.player.Player pl, Level level, InteractionHand hand) {
        if (level.isClientSide() || !(pl instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
        ItemStack s = p.getItemInHand(hand);
        if (isCell(s)) { useCell(p, s); return InteractionResult.SUCCESS; }
        if (!isKey(s)) return InteractionResult.PASS;
        if (level.dimension() == REICH) {
            if (p.isShiftKeyDown()) Tasks.later(1, () -> home(p));
            else Msg.actionbar(p, Msg.t("Ladungen: " + charge(s) + ". Schleichen + Rechtsklick führt heim.", ChatFormatting.GOLD));
        } else Msg.actionbar(p, Msg.t("Halte den Schlüssel an einen Bienenstock oder ein Bienennest.", ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }

    /** Zelle: Schluessel im Inventar laden, sonst drei Zellen zu einem neuen Schluessel. */
    static void useCell(ServerPlayer p, ItemStack cells) {
        ItemStack best = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (isKey(s) && charge(s) < MAX_LADUNG && (best.isEmpty() || charge(s) < charge(best))) best = s;
        if (!best.isEmpty()) {
            charge(best, charge(best) + 1);
            cells.shrink(1);
            Msg.actionbar(p, Msg.t("Wabenschlüssel geladen: " + charge(best) + " / " + MAX_LADUNG, ChatFormatting.YELLOW));
            Msg.privateSound(p, SoundEvents.HONEYCOMB_WAX_ON, 1f, 1.2f);
            return;
        }
        boolean any = false;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (isKey(s)) { any = true; break; }
        if (any) { Msg.actionbar(p, Msg.t("Dein Wabenschlüssel ist schon voll.", ChatFormatting.GRAY)); return; }
        if (cells.getCount() < ZELLEN_FUER_SCHLUESSEL) {
            Msg.actionbar(p, Msg.t("Noch " + (ZELLEN_FUER_SCHLUESSEL - cells.getCount()) + " Zellen bis zu einem neuen Wabenschlüssel.", ChatFormatting.GRAY));
            return;
        }
        cells.shrink(ZELLEN_FUER_SCHLUESSEL);
        dev.awakened.server.gear.Mat.give(p, key(1));
        Msg.actionbar(p, Msg.t("Die Zellen fügen sich zu einem Wabenschlüssel.", ChatFormatting.GOLD));
        Msg.privateSound(p, SoundEvents.BEEHIVE_WORK, 1f, 1f);
    }

    // ---------------------------------------------------------------- Wirbel

    static void open(ServerPlayer p, ItemStack key, BlockPos hive, Direction face) {
        String no = gesperrt(p);
        if (no != null) { Msg.actionbar(p, Msg.t(no, ChatFormatting.RED)); return; }
        if (level(p.level().getServer()) == null) { Msg.actionbar(p, Msg.t("Das Wabenreich fehlt (Datenpaket?).", ChatFormatting.RED)); return; }
        int c = charge(key);
        if (c <= 0) { Msg.actionbar(p, Msg.t("Der Schlüssel ist leer. Schlüsselzellen laden ihn auf.", ChatFormatting.RED)); return; }
        Direction d = face;
        if (d.getAxis().isVertical()) {
            double dx = p.getX() - (hive.getX() + 0.5), dz = p.getZ() - (hive.getZ() + 0.5);
            d = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        }
        BlockPos front = hive.relative(d);
        Level l = p.level();
        Vec3 at = l.getBlockState(front).getCollisionShape(l, front).isEmpty() ? Vec3.atBottomCenterOf(front) : p.position();
        for (Wirbel w : WIRBEL) if (w.dim == l.dimension() && w.at.distanceToSqr(at) < 9) {
            Msg.actionbar(p, Msg.t("Der Wirbel ist schon offen. Tritt hinein.", ChatFormatting.GOLD));
            return;
        }
        charge(key, c - 1);
        WIRBEL.add(new Wirbel(l.dimension(), at, Tasks.tick + WIRBEL_TICKS, new HashSet<>()));
        l.playSound(null, at.x, at.y, at.z, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 1.2f, 0.7f);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1f, 1.4f);
        Msg.actionbar(p, Msg.t("Ein goldener Wirbel öffnet sich. Wer hineintritt, kommt ins Wabenreich.", ChatFormatting.GOLD));
        if (!wirbelTakt) {
            wirbelTakt = true;
            Tasks.repeat(1, 2, Wabenreich::wirbel);
        }
    }

    /** Alle 2 Takte: Partikelspirale zeichnen und Spieler darin hinueberholen. Endet, wenn kein Wirbel mehr offen ist. */
    private static boolean wirbel(MinecraftServer s) {
        for (Iterator<Wirbel> it = WIRBEL.iterator(); it.hasNext(); ) {
            Wirbel w = it.next();
            ServerLevel l = s.getLevel(w.dim);
            if (l == null || Tasks.tick > w.until) {
                if (l != null) l.sendParticles(ParticleTypes.WAX_OFF, w.at.x, w.at.y + 1, w.at.z, 20, 0.4, 0.8, 0.4, 0.05);
                it.remove();
                continue;
            }
            double a = Tasks.tick * 0.35;
            var gold = Effects.dust(0xFFC83A, 1.1f);
            for (int arm = 0; arm < 3; arm++) {
                for (int k = 0; k < 7; k++) {
                    double h = k * 0.38, r = 0.25 + h * 0.32, ang = a + h * 2.2 + arm * Math.PI * 2 / 3;
                    l.sendParticles(gold, w.at.x + Math.cos(ang) * r, w.at.y + h, w.at.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                }
            }
            if (Tasks.tick % 6 == 0) l.sendParticles(ParticleTypes.WAX_ON, w.at.x, w.at.y + 1.2, w.at.z, 3, 0.5, 0.8, 0.5, 0.02);
            if (Tasks.tick % 20 == 0) l.playSound(null, w.at.x, w.at.y, w.at.z, SoundEvents.BEE_LOOP, SoundSource.BLOCKS, 0.8f, 1.3f);
            AABB box = new AABB(w.at.x - WIRBEL_R, w.at.y - 0.5, w.at.z - WIRBEL_R, w.at.x + WIRBEL_R, w.at.y + 2.5, w.at.z + WIRBEL_R);
            for (ServerPlayer p : l.getEntitiesOfClass(ServerPlayer.class, box)) {
                if (!p.isAlive() || p.isSpectator() || w.done.contains(p.getUUID())) continue;
                String no = gesperrt(p);
                if (no != null) { Msg.actionbar(p, Msg.t(no, ChatFormatting.RED)); continue; }
                w.done.add(p.getUUID());
                Tasks.later(1, () -> { if (!p.hasDisconnected()) enter(p); });
            }
        }
        if (WIRBEL.isEmpty()) { wirbelTakt = false; return false; }
        return true;
    }

    // ---------------------------------------------------------------- Hin und zurueck

    /** Ins Wabenreich: Rueckkehrpunkt merken (nur von draussen), in der Ankunftshalle landen. */
    public static void enter(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        ServerLevel l = level(s);
        if (l == null) return;
        if (p.level().dimension() != REICH) {
            PlayerData d = Store.get(p);
            d.wabeDim = p.level().dimension().identifier().toString();
            d.wabeX = p.getX(); d.wabeY = p.getY(); d.wabeZ = p.getZ(); d.wabeYaw = p.getYRot();
            Store.save(p.getUUID());
        }
        halle(l);
        double a = R.nextDouble() * Math.PI * 2, r = 2.5 + R.nextDouble() * 2;
        double x = HALLE.getX() + 0.5 + Math.cos(a) * r, z = HALLE.getZ() + 0.5 + Math.sin(a) * r;
        if (p.isPassenger()) p.stopRiding();
        float yaw = (float) Math.toDegrees(-Math.atan2(HALLE.getX() + 0.5 - x, HALLE.getZ() + 0.5 - z));
        p.teleportTo(l, x, HALLE.getY(), z, Set.<Relative>of(), yaw, 0f, true);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        Msg.title(p, Msg.t("WABENREICH", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Es summt in allen Wänden.", ChatFormatting.YELLOW), 10, 60, 20);
        Msg.sys(p, Msg.t("Du bist im Wabenreich. Heim geht es an der Rückkehr-Wabe in der Mitte der Halle oder mit dem Schlüssel (Schleichen + Rechtsklick).", ChatFormatting.GOLD));
        l.playSound(null, x, HALLE.getY(), z, SoundEvents.BEEHIVE_EXIT, SoundSource.PLAYERS, 1f, 0.8f);
        l.sendParticles(ParticleTypes.WAX_ON, x, HALLE.getY() + 1, z, 30, 0.6, 1, 0.6, 0.05);
        WabeLeben.wake(s);
    }

    /** Zurueck an den Rueckkehrpunkt (fehlt er: Weltspawn der Oberwelt). */
    public static void home(ServerPlayer p) {
        if (p.hasDisconnected() || !inside(p)) return;
        MinecraftServer s = p.level().getServer();
        PlayerData d = Store.get(p);
        ServerLevel to = null;
        if (d.wabeDim != null) {
            Identifier id = Identifier.tryParse(d.wabeDim);
            if (id != null) to = s.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        }
        if (p.isPassenger()) p.stopRiding();
        if (to == null || to.dimension() == REICH || to.dimension() == Instances.DUNGEON) {
            to = s.overworld();
            BlockPos sp = to.getRespawnData().pos();
            p.teleportTo(to, sp.getX() + 0.5, sp.getY() + 1, sp.getZ() + 0.5, Set.<Relative>of(), 0f, 0f, true);
        } else p.teleportTo(to, d.wabeX, d.wabeY, d.wabeZ, Set.<Relative>of(), d.wabeYaw, 0f, true);
        p.fallDistance = 0;
        d.wabeDim = null;
        Store.save(p.getUUID());
        Msg.title(p, Msg.t("ZURÜCK", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Der Honigduft bleibt noch eine Weile.", ChatFormatting.GRAY), 5, 40, 15);
        to.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEEHIVE_ENTER, SoundSource.PLAYERS, 1f, 1f);
    }

    // ---------------------------------------------------------------- Bauten

    /** Ankunftshalle beim ersten Betreten bauen (einmal, laedt dafuer die Chunks). */
    static void halle(ServerLevel l) {
        if (Store.world.wabeHalle) return;
        long t0 = System.nanoTime();
        kammer(l, HALLE, HALLE_R, HALLE_H);
        BlockPos c = HALLE;
        // Boden: Ring aus Wachs, in der Mitte die Rueckkehr-Wabe auf einem Sockel aus Harz
        for (int dx = -HALLE_R; dx <= HALLE_R; dx++) for (int dz = -HALLE_R; dz <= HALLE_R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r >= 4 && r < 5) set(l, c.offset(dx, -1, dz), Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState());
            else if (r < 2) set(l, c.offset(dx, -1, dz), Blocks.RESIN_BRICKS.defaultBlockState());
        }
        set(l, c, AUSGANG.defaultBlockState());
        set(l, c.above(HALLE_H - 1), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        // Vier Lichtsaeulen
        for (int[] o : new int[][]{{6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) {
            set(l, c.offset(o[0], 0, o[1]), Blocks.RESIN_BRICKS.defaultBlockState());
            set(l, c.offset(o[0], 1, o[1]), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }
        Store.world.wabeAusgang.add(c.asLong());
        Store.world.wabeHalle = true;
        Store.saveWorld();
        Awakened.LOG.info("[Wabenreich] Ankunftshalle gebaut ({} ms)", (System.nanoTime() - t0) / 1_000_000);
    }

    /** Thronkammer der Wabenmutter (gebaut, sobald jemand in die Naehe kommt). */
    static void thron(ServerLevel l) {
        if (Store.world.wabeThron) return;
        long t0 = System.nanoTime();
        kammer(l, THRON, THRON_R, THRON_H);
        BlockPos c = THRON;
        // Boden: Honigringe, in der Mitte ein Thronsockel aus Harz und Gold
        for (int dx = -THRON_R; dx <= THRON_R; dx++) for (int dz = -THRON_R; dz <= THRON_R; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 3.5) set(l, c.offset(dx, 0, dz), (r < 1.5 ? Blocks.GOLD_BLOCK : Blocks.RESIN_BRICKS).defaultBlockState());
            else if (r >= 7 && r < 8) set(l, c.offset(dx, -1, dz), Blocks.HONEY_BLOCK.defaultBlockState());
            else if (r >= 13 && r < 14) set(l, c.offset(dx, -1, dz), Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState());
        }
        // Sechs Saeulen aus Harz mit Licht oben
        for (int i = 0; i < 6; i++) {
            double w = Math.PI * 2 * i / 6;
            BlockPos b = c.offset((int) Math.round(Math.cos(w) * 11), 0, (int) Math.round(Math.sin(w) * 11));
            for (int y = 0; y < 5; y++) set(l, b.above(y), Blocks.RESIN_BRICKS.defaultBlockState());
            set(l, b.above(5), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }
        // Rueckkehr-Wabe am Suedeingang
        BlockPos out = c.offset(0, 0, THRON_R - 3);
        set(l, out, AUSGANG.defaultBlockState());
        Store.world.wabeAusgang.add(out.asLong());
        Store.world.wabeThron = true;
        Store.saveWorld();
        Awakened.LOG.info("[Wabenreich] Thronkammer gebaut ({} ms)", (System.nanoTime() - t0) / 1_000_000);
    }

    /**
     * Kuppel aus Waben: Innen Luft (Halbellipsoid ueber c), aussen eine geschlossene Schale,
     * darunter ein fester Boden, vier Durchgaenge in die Himmelsrichtungen.
     */
    private static void kammer(ServerLevel l, BlockPos c, int rad, int h) {
        for (int cx = (c.getX() - rad - 2) >> 4; cx <= (c.getX() + rad + 2) >> 4; cx++)
            for (int cz = (c.getZ() - rad - 2) >> 4; cz <= (c.getZ() + rad + 2) >> 4; cz++) l.getChunk(cx, cz);
        BlockState comb = Blocks.HONEYCOMB_BLOCK.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int dx = -rad - 1; dx <= rad + 1; dx++) for (int dz = -rad - 1; dz <= rad + 1; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > rad + 1.2) continue;
            for (int dy = -3; dy <= h + 1; dy++) {
                BlockPos b = c.offset(dx, dy, dz);
                if (b.getY() <= l.getMinY() + 1 || b.getY() >= l.getMaxY() - 1) continue;
                double q = Math.pow(r / rad, 2) + (dy < 0 ? 0 : Math.pow(dy / (double) h, 2));
                if (dy < 0) {
                    set(l, b, comb);
                } else if (q <= 1) {
                    set(l, b, air);
                } else if (q <= 1.35 && l.getBlockState(b).getCollisionShape(l, b).isEmpty()) {
                    set(l, b, comb);
                }
            }
        }
        // Durchgaenge (drei breit, drei hoch)
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int k = rad - 2; k <= rad + 3; k++) for (int s = -1; s <= 1; s++) for (int y = 0; y < 3; y++) {
                BlockPos b = c.relative(d, k).relative(d.getClockWise(), s).above(y);
                set(l, b, air);
                if (y == 0) set(l, b.below(), comb);
            }
        }
    }

    private static void set(ServerLevel l, BlockPos b, BlockState s) { l.setBlock(b, s, Block.UPDATE_CLIENTS); }

    // ---------------------------------------------------------------- Info

    static void info(ServerPlayer p) {
        Msg.sys(p, Msg.t("Wabenreich: eine Höhlenwelt aus Honigwaben, voller Bienen und Wachs.", ChatFormatting.GOLD));
        p.sendSystemMessage(Msg.t("Hinein: einen Wabenschlüssel an einen Bienenstock oder ein Bienennest halten (Rechtsklick).", ChatFormatting.YELLOW));
        p.sendSystemMessage(Msg.t("Schlüssel herstellen: 4 Honigwaben, 2 Goldbarren, 2 Honigflaschen, 1 Amethystsplitter.", ChatFormatting.GRAY));
        p.sendSystemMessage(Msg.t("Jede Öffnung kostet eine Ladung. Schlüsselzellen von Gegnern laden ihn wieder auf.", ChatFormatting.GRAY));
        p.sendSystemMessage(Msg.t("Heim: Rückkehr-Wabe oder Schleichen + Rechtsklick mit dem Schlüssel.", ChatFormatting.GRAY));
        p.sendSystemMessage(Msg.t("Thronkammer der Wabenmutter: " + THRON.getX() + " " + THRON.getY() + " " + THRON.getZ(), ChatFormatting.GOLD));
        long wait = Store.world.wabeMutterAb - System.currentTimeMillis();
        p.sendSystemMessage(wait > 0 ? Msg.t("Die Wabenmutter kehrt in " + (wait / 60000 + 1) + " Minuten zurück.", ChatFormatting.GRAY)
                : Msg.t("Die Wabenmutter wartet auf ihrem Thron.", ChatFormatting.RED));
        if (inside(p)) {
            BlockPos best = null;
            double bd = Double.MAX_VALUE;
            for (long k : Store.world.wabeAusgang) {
                BlockPos b = BlockPos.of(k);
                double dd = b.distSqr(p.blockPosition());
                if (dd < bd) { bd = dd; best = b; }
            }
            if (best != null) p.sendSystemMessage(Msg.t("Nächste Rückkehr-Wabe: " + (int) Math.sqrt(bd) + " Blöcke entfernt.", ChatFormatting.YELLOW));
        }
    }

    // ---------------------------------------------------------------- Fuer Tests

    public static int wirbelOffen() { return WIRBEL.size(); }
    public static void openForTest(ServerPlayer p, ItemStack key, BlockPos hive) { open(p, key, hive, Direction.UP); }
}
