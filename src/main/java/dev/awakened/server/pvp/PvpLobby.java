package dev.awakened.server.pvp;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.dungeon.GodHall;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Set;

/**
 * PvP-Lobby neben der Goetterhalle: Kampfmeister (Duell-Menue), Glocke fuer die
 * Warteschlange, Rangliste, Tor zurueck in die Welt und Steg zur Goetterhalle.
 * Kein Schaden in der Lobby. Gebaut beim ersten Betreten.
 */
public final class PvpLobby {
    private PvpLobby() {}

    static final BlockPos C = new BlockPos(0, 100, -40160);
    private static final int R = 14;
    private static final BlockPos MASTER = C.offset(0, 1, -7);
    private static final BlockPos BELL = C.offset(-6, 1, -3);
    private static final BlockPos HALL = C.offset(9, 1, 6);
    private static final BlockPos TRIAL = C.offset(-9, 1, 6);
    private static final Vec3 SPAWN = new Vec3(C.getX() + 0.5, C.getY() + 1, C.getZ() + 8.5);
    private static final String TAG = "fs_pvplobby";

    private static boolean built;
    private static Display.TextDisplay board;

    static void init() {
        UseBlockCallback.EVENT.register((pl, level, hand, hit) -> {
            if (!(pl instanceof ServerPlayer p) || level.dimension() != Instances.DUNGEON || !built) return InteractionResult.PASS;
            BlockPos b = hit.getBlockPos();
            if (!box().contains(Vec3.atCenterOf(b))) return InteractionResult.PASS;
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.FAIL;
            if (near(b, MASTER)) { Tasks.later(1, () -> Duel.menu(p)); return InteractionResult.SUCCESS; }
            if (near(b, BELL)) {
                Tasks.later(1, () -> { Duel.queueToggle(p); Msg.privateSound(p, SoundEvents.BELL_BLOCK, 0.6f, 1.2f); });
                return InteractionResult.SUCCESS;
            }
            if (near(b, HALL)) { Tasks.later(1, () -> GodHall.enter(p)); return InteractionResult.SUCCESS; }
            if (near(b, TRIAL)) { Tasks.later(1, () -> dev.awakened.server.dungeon.Pruefungen.menu(p)); return InteractionResult.SUCCESS; }
            return InteractionResult.FAIL;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p && inside(p)));
        Tasks.everyTick(PvpLobby::tick);
    }

    private static boolean near(BlockPos b, BlockPos at) {
        return Math.abs(b.getX() - at.getX()) <= 1 && Math.abs(b.getZ() - at.getZ()) <= 1 && b.getY() >= at.getY() - 1 && b.getY() <= at.getY() + 4;
    }

    private static AABB box() {
        return new AABB(C.getX() - R - 2, C.getY() - 8, C.getZ() - R - 2, C.getX() + R + 3, C.getY() + 20, C.getZ() + R + 3);
    }

    public static boolean inside(ServerPlayer p) {
        return built && p.level().dimension() == Instances.DUNGEON && box().contains(p.position());
    }

    /** /pvp und der Steg in der Goetterhalle. */
    public static void enter(ServerPlayer p) {
        if (inside(p)) { Msg.sys(p, "Du bist schon in der PvP-Lobby."); return; }
        if (Duel.fighting(p)) { Msg.sys(p, "Du kämpfst gerade."); return; }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null
                || (p.level().dimension() == Instances.DUNGEON && !GodHall.inside(p))) {
            Msg.sys(p, "Erst das Gate verlassen."); return;
        }
        place(p);
        Msg.title(p, Msg.t("PVP-LOBBY", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Wertung " + Store.get(p).duelElo, ChatFormatting.GOLD), 10, 50, 15);
        Msg.privateSound(p, SoundEvents.RAID_HORN.value(), 0.4f, 1.5f);
        Msg.sys(p, Msg.t("Der Kampfmeister (Rechtsklick) öffnet die Duelle, die Glocke stellt dich in die Warteschlange. Kein Risiko: dein Inventar kommt nach jedem Duell zurück.", ChatFormatting.GRAY));
    }

    /** In die Lobby setzen (ohne Pruefung, z. B. nach einem Duell). */
    static void place(ServerPlayer p) {
        ServerLevel l = Instances.level(p.level().getServer());
        if (l == null) return;
        if (!built) build(l);
        Instances.enter(p, l, SPAWN, 180f);
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        if (!built || Tasks.tick % 10 != 0) return;
        ServerLevel l = Instances.level(s);
        if (l == null) return;
        if (Tasks.tick % 200 == 0) refreshBoard(s);
        List<ServerPlayer> in = l.getPlayers(PvpLobby::inside);
        if (in.isEmpty()) return;
        for (ServerPlayer p : in) {
            p.getFoodData().setFoodLevel(20);
            double dx = p.getX() - (C.getX() + 0.5), dz = p.getZ() - (C.getZ() + 12.5);
            if (Math.abs(dx) < 1.6 && dz > -0.8 && dz < 1.2 && p.getY() < C.getY() + 5) {
                Msg.privateSound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
                Instances.leave(p);
                continue;
            }
            if (p.getY() < C.getY() - 6) p.teleportTo(l, SPAWN.x, SPAWN.y, SPAWN.z, Set.of(), 180f, 0f, true);
        }
        if (Tasks.tick % 40 != 0) return;
        l.sendParticles(ParticleTypes.PORTAL, C.getX() + 0.5, C.getY() + 2.5, C.getZ() + 12.5, 16, 0.8, 1.2, 0.2, 0.3);
        Vec3 m = Vec3.atCenterOf(MASTER.above(2));
        l.sendParticles(ParticleTypes.CRIMSON_SPORE, m.x, m.y, m.z, 6, 0.4, 0.5, 0.4, 0.01);
    }

    private static void refreshBoard(MinecraftServer s) {
        if (board == null || board.isRemoved()) return;
        List<Duel.Row> rows = Duel.ranking(s);
        MutableComponent c = Component.empty().append(Msg.t("Rangliste", ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (rows.isEmpty()) c.append(Msg.t("\nnoch leer", ChatFormatting.GRAY));
        for (int i = 0; i < Math.min(8, rows.size()); i++) {
            Duel.Row r = rows.get(i);
            c.append(Component.literal("\n" + (i + 1) + ". " + r.name() + "  " + r.elo())
                    .withStyle(i == 0 ? ChatFormatting.GOLD : i < 3 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
        board.setText(c);
    }

    // ---------------------------------------------------------------- Bau

    private static void put(ServerLevel l, int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), s, 2); }

    private static void build(ServerLevel l) {
        int cx = C.getX(), cy = C.getY(), cz = C.getZ();
        BlockState floor = Blocks.POLISHED_BLACKSTONE.defaultBlockState(), bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                red = Blocks.RED_NETHER_BRICKS.defaultBlockState(), gold = Blocks.GILDED_BLACKSTONE.defaultBlockState(),
                barrier = Blocks.BARRIER.defaultBlockState(), pillar = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        for (int x = -R - 1; x <= R + 1; x++)
            for (int z = -R - 1; z <= R + 1; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > R + 1.5) continue;
                if (r > R + 0.5) { for (int y = 1; y <= 4; y++) put(l, cx + x, cy + y, cz + z, barrier); continue; }
                BlockState s = floor;
                if (r > R - 1.5) s = bricks;
                else if (Math.abs(r - 8) < 0.5) s = red;
                else if (r < 2.5) s = gold;
                // zwei gekreuzte Klingen im Boden
                if (r > 2.5 && r < R - 2 && (Math.abs(x - z) == 0 || Math.abs(x + z) == 0)) s = red;
                put(l, cx + x, cy, cz + z, s);
                for (int d = 1; d <= 5; d++) if (r <= R - d * 3) put(l, cx + x, cy - d, cz + z, d % 2 == 0 ? bricks : floor);
            }
        // Saeulen mit Feuer am Rand
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + k * 45);
            int x = (int) Math.round(Math.cos(a) * 12), z = (int) Math.round(Math.sin(a) * 12);
            if (z > 8 && Math.abs(x) < 5) continue;
            for (int y = 1; y <= 5; y++) put(l, cx + x, cy + y, cz + z, pillar);
            put(l, cx + x, cy + 6, cz + z, Blocks.NETHERRACK.defaultBlockState());
            put(l, cx + x, cy + 7, cz + z, Blocks.FIRE.defaultBlockState());
        }
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (int x = -R + 2; x <= R - 2; x += 4) for (int z = -R + 2; z <= R - 2; z += 4)
            if (x * x + z * z < (R - 1) * (R - 1) && l.getBlockState(new BlockPos(cx + x, cy + 4, cz + z)).isAir()) put(l, cx + x, cy + 4, cz + z, light);
        // Kampfmeister: Podest mit Lodestone, zwei Schwerter als Zierde
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, MASTER.getX() + x, MASTER.getY() - 1, MASTER.getZ() + z, red);
        put(l, MASTER.getX(), MASTER.getY(), MASTER.getZ(), Blocks.LODESTONE.defaultBlockState());
        text(l, Vec3.atBottomCenterOf(MASTER.above(2)), Component.empty().append(Msg.t("Kampfmeister", ChatFormatting.RED, ChatFormatting.BOLD))
                .append(Msg.t("\nRechtsklick: Duelle, Einladungen, Einsatz", ChatFormatting.GRAY)), 1.2f);
        // Glocke fuer die Warteschlange
        put(l, BELL.getX(), BELL.getY() - 1, BELL.getZ(), gold);
        put(l, BELL.getX(), BELL.getY(), BELL.getZ(), Blocks.BELL.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
        text(l, Vec3.atBottomCenterOf(BELL.above(2)), Component.empty().append(Msg.t("Warteschlange", ChatFormatting.GREEN, ChatFormatting.BOLD))
                .append(Msg.t("\nRechtsklick: zufälliger Gegner", ChatFormatting.GRAY)), 1.1f);
        // Rangliste
        board = text(l, new Vec3(cx + 6.5, cy + 2.2, cz - 2.5), Msg.t("Rangliste", ChatFormatting.GOLD, ChatFormatting.BOLD), 1.1f);
        // Steg zur Goetterhalle
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, HALL.getX() + x, HALL.getY() - 1, HALL.getZ() + z, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int y = 0; y <= 1; y++) put(l, HALL.getX(), HALL.getY() + y, HALL.getZ(), Blocks.QUARTZ_PILLAR.defaultBlockState());
        put(l, HALL.getX(), HALL.getY() + 2, HALL.getZ(), Blocks.GOLD_BLOCK.defaultBlockState());
        text(l, Vec3.atBottomCenterOf(HALL.above(4)), Component.empty().append(Msg.t("Götterhalle", ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Msg.t("\nab God I, Rechtsklick", ChatFormatting.GRAY)), 1.1f);
        // Pruefungen: Zielscheibe auf Saeule
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, TRIAL.getX() + x, TRIAL.getY() - 1, TRIAL.getZ() + z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int y = 0; y <= 1; y++) put(l, TRIAL.getX(), TRIAL.getY() + y, TRIAL.getZ(), Blocks.DEEPSLATE_TILES.defaultBlockState());
        put(l, TRIAL.getX(), TRIAL.getY() + 2, TRIAL.getZ(), Blocks.TARGET.defaultBlockState());
        text(l, Vec3.atBottomCenterOf(TRIAL.above(4)), Component.empty().append(Msg.t("Prüfungen", ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Msg.t("\nRaum um Raum, nehmen oder weiter\nRechtsklick", ChatFormatting.GRAY)), 1.1f);
        // Tor im Sueden
        BlockState col = Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState();
        for (int y = 1; y <= 4; y++) for (int x : new int[]{-2, 2}) put(l, cx + x, cy + y, cz + 12, y == 4 ? pillar : col);
        for (int x = -2; x <= 2; x++) put(l, cx + x, cy + 5, cz + 12, x == 0 ? gold : bricks);
        text(l, new Vec3(cx + 0.5, cy + 6.6, cz + 12.5), Msg.t("Zurück in die Welt", ChatFormatting.AQUA, ChatFormatting.BOLD), 1.2f);
        text(l, new Vec3(cx + 0.5, cy + 8, cz + 0.5), Msg.t("PVP-LOBBY", ChatFormatting.DARK_RED, ChatFormatting.BOLD), 3f);
        text(l, new Vec3(cx + 0.5, cy + 6.4, cz + 0.5), Msg.t("Kein Risiko. Jeder Klick trifft.", ChatFormatting.GRAY), 1f);
        built = true;
        refreshBoard(l.getServer());
    }

    private static Display.TextDisplay text(ServerLevel l, Vec3 at, Component c, float size) {
        Display.TextDisplay d = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return null;
        d.setText(c);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(0x60000000);
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(1f);
        d.setPos(at.x, at.y, at.z);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size, size, size), new Quaternionf()));
        d.addTag(TAG);
        l.addFreshEntity(d);
        return d;
    }

    /** Nach dem Leeren der Dimension neu bauen. */
    static void reset() { built = false; board = null; }
}
