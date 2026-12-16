package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearGott;
import dev.awakened.server.gear.Mat;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Goetterhalle: eigener Treffpunkt fuer alle ab God I, schwebend in der
 * Dungeon-Dimension weit weg von den Instanzen. Fuenf Altaere fuehren in die
 * God-Dungeons, die Goetterschmiede verkauft Goetterwaffen gegen God-Punkte,
 * das Tor im Sueden bringt zurueck. Die Dimension wird bei jedem Start
 * geleert, die Halle baut sich beim ersten Betreten neu auf.
 */
public final class GodHall {
    private GodHall() {}

    /** Mitte des Bodens. */
    static final BlockPos C = new BlockPos(0, 100, -40000);
    private static final int R = 20;
    private static final String TAG = "fs_godhall";
    /** Altar n (1 bis 5): Mitte auf dem Kreis, Nordhalbkreis. */
    private static final BlockPos[] ALTAR = new BlockPos[God.MAX + 1];
    private static final Block[][] LOOK = {
            {},
            {Blocks.POLISHED_BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.SHROOMLIGHT},
            {Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.AMETHYST_BLOCK},
            {Blocks.RED_NETHER_BRICKS, Blocks.NETHER_WART_BLOCK, Blocks.REDSTONE_BLOCK},
            {Blocks.CALCITE, Blocks.PACKED_ICE, Blocks.SEA_LANTERN},
            {Blocks.CHISELED_SANDSTONE, Blocks.GOLD_BLOCK, Blocks.GLOWSTONE},
    };
    private static final BlockPos FORGE = C.above(2);
    /** Andockring zur verlassenen Arche (Suedwesten). */
    static final BlockPos ARCHE = C.offset(-11, 1, 7);
    /** Steg zur PvP-Lobby (Suedosten). */
    private static final BlockPos PVP = C.offset(11, 1, 7);
    private static final Vec3 SPAWN = new Vec3(C.getX() + 0.5, C.getY() + 1, C.getZ() + 14.5);

    private static boolean built;
    /** Zweiter Klick zum Kaufen: Spieler -> (Teil, Takt). */
    private static final Map<UUID, String> ARMED = new HashMap<>();
    private static final Map<UUID, Long> ARMED_AT = new HashMap<>();

    static {
        for (int n = 1; n <= God.MAX; n++) {
            double a = Math.toRadians(270 + (n - 3) * 36);
            ALTAR[n] = C.offset((int) Math.round(Math.cos(a) * 13), 1, (int) Math.round(Math.sin(a) * 13));
        }
    }

    // ---------------------------------------------------------------- Start

    static void init() {
        Hooks.IN_INSTANCE.add(GodHall::inside);
        UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
            if (!(p instanceof ServerPlayer sp) || level.dimension() != Instances.DUNGEON || !built) return InteractionResult.PASS;
            BlockPos b = hit.getBlockPos();
            if (!box().contains(Vec3.atCenterOf(b))) return InteractionResult.PASS;
            if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return InteractionResult.FAIL;
            if (b.closerThan(FORGE, 1.5)) { Tasks.later(1, () -> shop(sp)); return InteractionResult.SUCCESS; }
            if (Math.abs(b.getX() - ARCHE.getX()) <= 1 && Math.abs(b.getZ() - ARCHE.getZ()) <= 1 && b.getY() >= ARCHE.getY() - 1 && b.getY() <= ARCHE.getY() + 4) {
                Tasks.later(1, () -> Pfad.menu(sp));
                return InteractionResult.SUCCESS;
            }
            if (Math.abs(b.getX() - PVP.getX()) <= 1 && Math.abs(b.getZ() - PVP.getZ()) <= 1 && b.getY() >= PVP.getY() - 1 && b.getY() <= PVP.getY() + 4) {
                Tasks.later(1, () -> dev.awakened.server.pvp.PvpLobby.enter(sp));
                return InteractionResult.SUCCESS;
            }
            for (int n = 1; n <= God.MAX; n++) {
                if (Math.abs(b.getX() - ALTAR[n].getX()) <= 1 && Math.abs(b.getZ() - ALTAR[n].getZ()) <= 1) {
                    int k = n;
                    Tasks.later(1, () -> altar(sp, k));
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p && inside(p)));
        Tasks.everyTick(GodHall::tick);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("goetterhalle")
                .executes(c -> { enter(c.getSource().getPlayerOrException()); return 1; })));
    }

    private static AABB box() {
        return new AABB(C.getX() - R - 2, C.getY() - 8, C.getZ() - R - 2, C.getX() + R + 3, C.getY() + 20, C.getZ() + R + 3);
    }

    public static boolean inside(ServerPlayer p) {
        return built && p.level().dimension() == Instances.DUNGEON && box().contains(p.position());
    }

    /** Wer darf hinein: ab God I. */
    public static boolean allowed(ServerPlayer p) { return Store.get(p).god > 0 || p.isCreative(); }

    public static void enter(ServerPlayer p) {
        if (!allowed(p)) { Msg.sys(p, Msg.t("Die Götterhalle öffnet sich erst ab God I.", ChatFormatting.RED)); return; }
        if (inside(p)) { Msg.sys(p, "Du bist schon in der Götterhalle."); return; }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null
                || (p.level().dimension() == Instances.DUNGEON && !dev.awakened.server.pvp.PvpLobby.inside(p))) {
            Msg.sys(p, "Erst das Gate verlassen."); return;
        }
        ServerLevel l = Instances.level(p.level().getServer());
        if (l == null) return;
        if (!built) build(l);
        Instances.enter(p, l, SPAWN, 180f);
        Msg.title(p, Msg.t("GÖTTERHALLE", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(Store.get(p).godPts + " God-Punkte", ChatFormatting.YELLOW), 10, 50, 15);
        Msg.privateSound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.2f);
        Msg.sys(p, Msg.t("Rechtsklick auf einen Altar führt in sein God-Dungeon, die Götterschmiede in der Mitte verkauft Götterwaffen. Das Tor im Süden bringt dich zurück.", ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        if (!built || Tasks.tick % 10 != 0) return;
        ServerLevel l = Instances.level(s);
        if (l == null) return;
        List<ServerPlayer> in = l.getPlayers(GodHall::inside);
        if (in.isEmpty()) return;
        for (ServerPlayer p : in) {
            p.getFoodData().setFoodLevel(20);
            double dx = p.getX() - (C.getX() + 0.5), dz = p.getZ() - (C.getZ() + 18.5);
            if (Math.abs(dx) < 1.6 && dz > -0.8 && dz < 1.2 && p.getY() < C.getY() + 5) {
                Msg.privateSound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
                Instances.leave(p);
                // Nicht weiter pruefen: in der Oberwelt liegt er tiefer und flog sonst zurueck
                continue;
            }
            if (p.getY() < C.getY() - 6) p.teleportTo(l, SPAWN.x, SPAWN.y, SPAWN.z, java.util.Set.of(), 180f, 0f, true);
        }
        if (Tasks.tick % 40 != 0) return;
        Vec3 f = Vec3.atCenterOf(FORGE);
        l.sendParticles(ParticleTypes.END_ROD, f.x, f.y + 1.2, f.z, 6, 0.6, 0.6, 0.6, 0.01);
        for (int n = 1; n <= God.MAX; n++) {
            Vec3 a = Vec3.atCenterOf(ALTAR[n].above(4));
            l.sendParticles(n == 1 ? ParticleTypes.FLAME : n == 2 ? ParticleTypes.REVERSE_PORTAL : n == 3 ? Effects.dust(0xC8102E, 1.2f) : n == 4 ? ParticleTypes.END_ROD : Effects.dust(0xFFD23A, 1.2f),
                    a.x, a.y + 0.6, a.z, 5, 0.3, 0.4, 0.3, 0.01);
        }
        l.sendParticles(ParticleTypes.PORTAL, C.getX() + 0.5, C.getY() + 2.5, C.getZ() + 18.5, 20, 0.8, 1.2, 0.2, 0.3);
    }

    // ---------------------------------------------------------------- Bau

    private static void put(ServerLevel l, int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, y, z), s, 2); }

    private static void build(ServerLevel l) {
        int cx = C.getX(), cy = C.getY(), cz = C.getZ();
        BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState(), bricks = Blocks.QUARTZ_BRICKS.defaultBlockState(),
                chisel = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), gold = Blocks.GOLD_BLOCK.defaultBlockState(),
                edge = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), barrier = Blocks.BARRIER.defaultBlockState(),
                slab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), pillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
        for (int x = -R - 1; x <= R + 1; x++)
            for (int z = -R - 1; z <= R + 1; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > R + 1.5) continue;
                if (r > R + 0.5) { for (int y = 1; y <= 4; y++) put(l, cx + x, cy + y, cz + z, barrier); continue; }
                // Boden mit Ringen und einem Stern aus Gold
                BlockState s = quartz;
                if (r > R - 1.5) s = edge;
                else if (Math.abs(r - 11) < 0.5) s = chisel;
                else if (Math.abs(r - 6.5) < 0.5) s = gold;
                double a = Math.atan2(z, x);
                if (r > 6.5 && r < R - 2 && Math.abs(Math.sin(a * 5)) < 0.06) s = gold;
                put(l, cx + x, cy, cz + z, s);
                // Unterseite als umgedrehter Kegel
                for (int d = 1; d <= 6; d++) if (r <= R - d * 3.2) put(l, cx + x, cy - d, cz + z, d % 2 == 0 ? bricks : quartz);
            }
        // Mitte: Podest mit der Goetterschmiede
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (x * x + z * z <= 10) put(l, cx + x, cy + 1, cz + z, slab);
        put(l, cx, cy + 1, cz, gold);
        put(l, FORGE.getX(), FORGE.getY(), FORGE.getZ(), Blocks.LODESTONE.defaultBlockState());
        // Lichtsaeulen am Rand, das Tor im Sueden bleibt frei
        for (int k = 0; k < 10; k++) {
            double a = Math.toRadians(18 + k * 36);
            int x = (int) Math.round(Math.cos(a) * 17), z = (int) Math.round(Math.sin(a) * 17);
            if (z > 12 && Math.abs(x) < 5) continue;
            for (int y = 1; y <= 7; y++) put(l, cx + x, cy + y, cz + z, pillar);
            put(l, cx + x, cy + 8, cz + z, chisel);
            put(l, cx + x, cy + 9, cz + z, Blocks.END_ROD.defaultBlockState());
        }
        // Die Dimension ist dunkel: unsichtbares Licht ueber dem ganzen Boden
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
        for (int x = -R + 2; x <= R - 2; x += 4) for (int z = -R + 2; z <= R - 2; z += 4)
            if (x * x + z * z < (R - 1) * (R - 1) && l.getBlockState(new BlockPos(cx + x, cy + 4, cz + z)).isAir()) put(l, cx + x, cy + 4, cz + z, light);
        // Hinter jedem Altar ein Lichtstrahl in seiner Farbe
        net.minecraft.world.item.DyeColor[] beam = {null, net.minecraft.world.item.DyeColor.ORANGE, net.minecraft.world.item.DyeColor.PURPLE,
                net.minecraft.world.item.DyeColor.RED, net.minecraft.world.item.DyeColor.LIGHT_BLUE, net.minecraft.world.item.DyeColor.YELLOW};
        for (int n = 1; n <= God.MAX; n++) {
            double a = Math.toRadians(270 + (n - 3) * 36);
            int bx = cx + (int) Math.round(Math.cos(a) * 15.5), bz = cz + (int) Math.round(Math.sin(a) * 15.5);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, bx + x, cy - 1, bz + z, gold);
            put(l, bx, cy, bz, Blocks.BEACON.defaultBlockState());
            put(l, bx, cy + 1, bz, Blocks.STAINED_GLASS.pick(beam[n]).defaultBlockState());
        }
        // Altaere
        for (int n = 1; n <= God.MAX; n++) {
            BlockPos a = ALTAR[n];
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, a.getX() + x, a.getY(), a.getZ() + z, LOOK[n][0].defaultBlockState());
            for (int y = 1; y <= 3; y++) put(l, a.getX(), a.getY() + y, a.getZ(), LOOK[n][1].defaultBlockState());
            put(l, a.getX(), a.getY() + 4, a.getZ(), LOOK[n][2].defaultBlockState());
            God.Def d = God.def(n);
            text(l, Vec3.atBottomCenterOf(a.above(6)), Component.empty().append(Msg.god(n)).append(Msg.t("\n" + d.name(), d.color(), ChatFormatting.BOLD))
                    .append(Msg.t("\nRechtsklick: betreten", ChatFormatting.GRAY)), 1.4f);
        }
        // Andockring zur verlassenen Arche: dunkler Sockel, Ring aus Eisen, Schaedel in der Mitte
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, ARCHE.getX() + x, ARCHE.getY(), ARCHE.getZ() + z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int y = 1; y <= 2; y++) put(l, ARCHE.getX(), ARCHE.getY() + y, ARCHE.getZ(), Blocks.IRON_BLOCK.defaultBlockState());
        put(l, ARCHE.getX(), ARCHE.getY() + 3, ARCHE.getZ(), Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
        for (int[] q : new int[][]{{-1, 2}, {1, 2}, {-1, 3}, {1, 3}}) put(l, ARCHE.getX() + q[0], ARCHE.getY() + q[1], ARCHE.getZ(), Blocks.IRON_BARS.defaultBlockState());
        text(l, Vec3.atBottomCenterOf(ARCHE.above(5)), Component.empty().append(Msg.t("Sternenpfad", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD))
                .append(Msg.t("\nArche, Außenposten, Nullmond, Zeitbruch", ChatFormatting.GRAY)).append(Msg.t("\nRechtsklick: Stationen und Heldenmodus", ChatFormatting.GRAY)), 1.3f);
        // Steg zur PvP-Lobby: roter Sockel, gekreuzte Klingen aus Eisenstangen
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(l, PVP.getX() + x, PVP.getY(), PVP.getZ() + z, Blocks.RED_NETHER_BRICKS.defaultBlockState());
        for (int y = 1; y <= 2; y++) put(l, PVP.getX(), PVP.getY() + y, PVP.getZ(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        put(l, PVP.getX(), PVP.getY() + 3, PVP.getZ(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        for (int[] q : new int[][]{{-1, 2}, {1, 2}, {-1, 3}, {1, 3}}) put(l, PVP.getX() + q[0], PVP.getY() + q[1], PVP.getZ(), Blocks.IRON_BARS.defaultBlockState());
        text(l, Vec3.atBottomCenterOf(PVP.above(5)), Component.empty().append(Msg.t("PvP-Lobby", ChatFormatting.RED, ChatFormatting.BOLD))
                .append(Msg.t("\nDuelle ohne Risiko", ChatFormatting.GRAY)).append(Msg.t("\nRechtsklick: betreten", ChatFormatting.GRAY)), 1.3f);
        // Tor im Sueden
        for (int y = 1; y <= 4; y++) for (int x : new int[]{-2, 2}) put(l, cx + x, cy + y, cz + 18, pillar);
        for (int x = -2; x <= 2; x++) put(l, cx + x, cy + 5, cz + 18, chisel);
        for (int x = -1; x <= 1; x++) put(l, cx + x, cy + 5, cz + 18, gold);
        text(l, new Vec3(cx + 0.5, cy + 6.6, cz + 18.5), Msg.t("Zurück in die Welt", ChatFormatting.AQUA, ChatFormatting.BOLD), 1.2f);
        text(l, new Vec3(cx + 0.5, cy + 9, cz + 0.5), Msg.t("GÖTTERHALLE", ChatFormatting.GOLD, ChatFormatting.BOLD), 3f);
        text(l, new Vec3(cx + 0.5, cy + 3.6, cz + 0.5), Component.empty().append(Msg.t("Götterschmiede", ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Msg.t("\nRechtsklick: Götterwaffen", ChatFormatting.GRAY)), 1.1f);
        built = true;
    }

    private static void text(ServerLevel l, Vec3 at, Component c, float size) {
        Display.TextDisplay d = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.setText(c);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(0x60000000);
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(1f);
        d.setPos(at.x, at.y, at.z);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size, size, size), new Quaternionf()));
        d.addTag(TAG);
        l.addFreshEntity(d);
    }

    // ---------------------------------------------------------------- Altaere

    private static void altar(ServerPlayer p, int n) {
        PlayerData d = Store.get(p);
        if (n > d.god + 1 && !p.isCreative()) {
            Msg.actionbar(p, Msg.t("Erst God-Dungeon " + God.roman(d.god + 1) + ".", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.7f, 0.8f);
            return;
        }
        God.enter(p, n);
    }

    // ---------------------------------------------------------------- Goetterschmiede

    /** God-Punkte fuer einen Sieg: God-Dungeons nach Stufe, beim ersten Mal dreifach; SSS-Gates fuer Gods ein wenig. */
    static int points(int god, boolean first, boolean sss) {
        if (god > 0) return 30 * god * (first ? 3 : 1);
        return sss ? 5 : 0;
    }

    public static void give(ServerPlayer p, int n, String why) {
        if (n <= 0) return;
        Store.get(p).godPts += n;
        Msg.sys(p, Msg.t("+" + n + " God-Punkte", ChatFormatting.GOLD, ChatFormatting.BOLD).copy().append(Msg.t(" (" + why + ")", ChatFormatting.GRAY)));
    }

    public static void shop(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!allowed(p)) { Msg.sys(p, Msg.t("Die Götterschmiede dient nur Göttern.", ChatFormatting.RED)); return; }
        Gui g = new Gui(6, Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_GRAY)).append(Msg.t("GÖTTERSCHMIEDE", ChatFormatting.GOLD, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_GRAY)));
        g.set(4, ItemB.of(Items.NETHER_STAR).name(Msg.t(d.godPts + " God-Punkte", ChatFormatting.GOLD, ChatFormatting.BOLD))
                .lore("God-Dungeon bezwingen: 30 Punkte je Stufe,")
                .lore("beim ersten Mal das Dreifache.")
                .lore("SSS-Gates geben Göttern 5 Punkte.")
                .lore("Kagerou besiegen: 300 Punkte.").build());
        int[] weapons = {11, 12, 13, 14, 15}, armor = {29, 30, 32, 33}, angel = {20, 21, 23, 24};
        int w = 0, a = 0, e = 0;
        for (GearGott.Offer o : GearGott.OFFERS) {
            int slot = o.id().startsWith(GearGott.SET) ? armor[a++] : o.id().startsWith(dev.awakened.server.gear.GearEngel.SET) ? angel[e++] : weapons[w++];
            offer(g, p, d, o, slot);
        }
        g.set(22, ItemB.of(Items.BOOK).name("Götterwaffen", ChatFormatting.YELLOW)
                .lore("Fallen nirgends, kommen perfekt")
                .lore("und sind an dich gebunden.")
                .lore("Jede Waffe braucht ihre God-Stufe.").build());
        box(g, p, d, dev.awakened.server.gear.Kisten.Tier.MYTHOS, 150, 39);
        box(g, p, d, dev.awakened.server.gear.Kisten.Tier.GOETTER, 400, 41);
        g.set(49, ItemB.of(Items.BARRIER).name("Schließen", ChatFormatting.RED).build(), k -> k.player().closeContainer());
        g.fillDefault();
        g.open(p);
    }

    private static void offer(Gui g, ServerPlayer p, PlayerData d, GearGott.Offer o, int slot) {
        ItemStack show = GearGott.show(p, o.id());
        if (show.isEmpty()) return;
        ItemB b = ItemB.of(show);
        var lore = show.get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) b.lore(List.copyOf(lore.lines()));
        b.lore(Component.empty());
        boolean level = d.god >= o.god() || p.isCreative();
        b.lore(Msg.t("Braucht God " + God.roman(o.god()), level ? ChatFormatting.GREEN : ChatFormatting.RED));
        b.lore(Msg.t("✦ " + o.price() + " God-Punkte", d.godPts >= o.price() ? ChatFormatting.GOLD : ChatFormatting.RED));
        b.lore(Msg.t(o.id().equals(ARMED.get(p.getUUID())) ? "Nochmal klicken zum Kaufen" : "Klicken zum Kaufen", ChatFormatting.GRAY));
        g.set(slot, b.build(), k -> buy(k.player(), o));
    }

    /** Kisten im Laden: Doppelklick wie bei den Waffen. */
    private static void box(Gui g, ServerPlayer p, PlayerData d, dev.awakened.server.gear.Kisten.Tier t, int price, int slot) {
        String key = "kiste:" + t.name();
        ItemB b = ItemB.of(dev.awakened.server.gear.Kisten.of(t));
        b.lore(Component.empty());
        b.lore(Msg.t("✦ " + price + " God-Punkte", d.godPts >= price ? ChatFormatting.GOLD : ChatFormatting.RED));
        b.lore(Msg.t(key.equals(ARMED.get(p.getUUID())) ? "Nochmal klicken zum Kaufen" : "Klicken zum Kaufen", ChatFormatting.GRAY));
        g.set(slot, b.build(), k -> {
            if (k.shift() || k.right()) { dev.awakened.server.gear.Kisten.chances(k.player(), t); return; }
            buyBox(k.player(), t, price);
        });
    }

    static boolean buyBox(ServerPlayer p, dev.awakened.server.gear.Kisten.Tier t, int price) {
        PlayerData d = Store.get(p);
        if (d.godPts < price) {
            Msg.actionbar(p, Msg.t("Dir fehlen " + (price - d.godPts) + " God-Punkte.", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.7f, 0.8f);
            return false;
        }
        UUID id = p.getUUID();
        String key = "kiste:" + t.name();
        Long at = ARMED_AT.get(id);
        if (!key.equals(ARMED.get(id)) || at == null || Tasks.tick - at > 100) {
            ARMED.put(id, key);
            ARMED_AT.put(id, Tasks.tick);
            Msg.actionbar(p, Msg.t("Nochmal klicken zum Kaufen", ChatFormatting.YELLOW));
            shop(p);
            return false;
        }
        ARMED.remove(id);
        ARMED_AT.remove(id);
        d.godPts -= price;
        ItemStack s = dev.awakened.server.gear.Kisten.of(t);
        if (p.getInventory().getFreeSlot() >= 0) Mat.give(p, s);
        else Collect.add(p.getUUID(), List.of(s));
        Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 1f, 1.2f);
        shop(p);
        return true;
    }

    static boolean buy(ServerPlayer p, GearGott.Offer o) {
        PlayerData d = Store.get(p);
        if (d.god < o.god() && !p.isCreative()) {
            Msg.actionbar(p, Msg.t("Erst ab God " + God.roman(o.god()) + ".", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.7f, 0.8f);
            return false;
        }
        if (d.godPts < o.price()) {
            Msg.actionbar(p, Msg.t("Dir fehlen " + (o.price() - d.godPts) + " God-Punkte.", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.7f, 0.8f);
            return false;
        }
        UUID id = p.getUUID();
        Long at = ARMED_AT.get(id);
        if (!o.id().equals(ARMED.get(id)) || at == null || Tasks.tick - at > 100) {
            ARMED.put(id, o.id());
            ARMED_AT.put(id, Tasks.tick);
            Msg.actionbar(p, Msg.t("Nochmal klicken zum Kaufen", ChatFormatting.YELLOW));
            shop(p);
            return false;
        }
        ARMED.remove(id);
        ARMED_AT.remove(id);
        ItemStack s = GearGott.make(p, o.id());
        if (s.isEmpty()) return false;
        d.godPts -= o.price();
        Component name = s.getHoverName();
        if (p.getInventory().getFreeSlot() >= 0) Mat.give(p, s);
        else Collect.add(p.getUUID(), List.of(s));
        Msg.title(p, Msg.t("GÖTTERWAFFE", ChatFormatting.GOLD, ChatFormatting.BOLD), name.copy(), 5, 50, 15);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
        Effects.burst(p.level(), p.position().add(0, 1, 0), ParticleTypes.END_ROD, 40, 0.8, 0.08);
        Msg.broadcast(p.level().getServer(), Component.empty().append(Msg.god(d.god)).append(Msg.t(" " + p.getGameProfile().name() + " schmiedet: ", ChatFormatting.GOLD)).append(name.copy()));
        shop(p);
        return true;
    }
}
