package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Abschluss eines bezwungenen Dungeons: zuerst die Beutetruhe (jeder sieht
 * darin nur seine eigene Beute), dann das Portal nach draussen. Was jemand
 * liegen laesst, bekommt er beim Verlassen von selbst.
 */
final class Victory {
    /** Fruehestens, spaetestens: so viele Ticks nach dem Sieg oeffnet sich das Portal. */
    private static final int MIN = 50, MAX = 300;

    private final Instance in;
    private final ServerLevel l;
    final BlockPos exit;
    /** Stelle der Truhe, null wenn kein Platz war (dann geht die Beute direkt ins Inventar). */
    final BlockPos chest;
    private final Map<UUID, SimpleContainer> loot = new HashMap<>();
    private final Map<UUID, ItemStack> eggs = new HashMap<>();
    private final Set<UUID> opened = new HashSet<>();
    private final Set<UUID> armed = new HashSet<>();
    private final long start = Tasks.tick;
    private long openAt = -1;
    private Display.TextDisplay sign;
    private boolean chestGone;

    Victory(Instance in, BlockPos exit) {
        this.in = in;
        this.l = in.level();
        this.exit = exit;
        this.chest = findSpot();
        if (chest != null) {
            l.setBlockAndUpdate(chest, Blocks.ENDER_CHEST.defaultBlockState());
            Vec3 c = Vec3.atBottomCenterOf(chest);
            Effects.burst(l, c.add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 60, 0.5, 0.35);
            l.playSound(null, chest, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.4f);
            sign = text(c.add(0, 1.5, 0), Msg.t("DEINE BEUTE", ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
    }

    static void init() {
        Harder.init();
        UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
            if (!(p instanceof ServerPlayer sp) || sp.isSpectator() || level.dimension() != Instances.DUNGEON) return InteractionResult.PASS;
            if (!level.getBlockState(hit.getBlockPos()).is(Blocks.ENDER_CHEST)) return InteractionResult.PASS;
            Instance i = Dungeons.of(sp);
            if (i == null || i.victory == null || !hit.getBlockPos().equals(i.victory.chest)) return InteractionResult.PASS;
            i.victory.openChest(sp);
            return InteractionResult.SUCCESS;
        });
        Hooks.INSTANCE_LEFT.add(p -> { for (Instance i : Dungeons.all()) if (i.victory != null) i.victory.settle(p); });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { for (Instance i : Dungeons.all()) if (i.victory != null) i.victory.settle(h.player); });
    }

    // ── Beute ───────────────────────────────────────────────────────────

    boolean has(UUID id) { return loot.containsKey(id); }

    /** Beute fuer einen Teilnehmer auslegen (einmal je Spieler). */
    void grant(ServerPlayer p, List<ItemStack> items, ItemStack egg) {
        if (has(p.getUUID())) return;
        // Jedes bezwungene Gate gibt mindestens ein Teil.
        boolean any = false;
        for (ItemStack it : items) any |= dev.awakened.server.gear.GearData.is(it);
        if (!any) {
            items = new ArrayList<>(items);
            ItemStack s = Hooks.sureGear.roll(p, in.rank, in.theme.name(), in.rnd);
            if (!s.isEmpty()) items.add(s);
        }
        SimpleContainer c = new SimpleContainer(27);
        if (egg != null && !egg.isEmpty()) {
            eggs.put(p.getUUID(), egg.copy());
            c.setItem(13, egg);
        }
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < 27; i++) if (c.getItem(i).isEmpty()) free.add(i);
        for (ItemStack it : items) {
            if (free.isEmpty()) { Collect.add(p.getUUID(), List.of(it)); continue; }
            c.setItem(free.remove(in.rnd.nextInt(free.size())), it);
        }
        loot.put(p.getUUID(), c);
        if (chest == null) {
            // Kein Platz fuer eine Truhe: alles gleich ins Inventar, der Rest in die Abholkiste.
            for (int i = 0; i < c.getContainerSize(); i++) { ItemStack it = c.getItem(i); if (!it.isEmpty()) { c.setItem(i, ItemStack.EMPTY); give(p, it); } }
            opened.add(p.getUUID());
            hatch(p);
        }
    }

    void openChest(ServerPlayer p) {
        SimpleContainer c = loot.get(p.getUUID());
        if (c == null) { Msg.actionbar(p, Msg.t("Für dich liegt hier nichts.", ChatFormatting.GRAY)); return; }
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(MenuType.GENERIC_9x3, id, inv, c, 3), Msg.t("Beute: ", ChatFormatting.DARK_GRAY).append(Msg.rank(in.rank))));
        l.playSound(null, chest, SoundEvents.ENDER_CHEST_OPEN, SoundSource.BLOCKS, 0.8f, 1f);
        if (opened.add(p.getUUID())) Effects.burst(l, Vec3.atBottomCenterOf(chest).add(0, 1, 0), ParticleTypes.HAPPY_VILLAGER, 25, 0.5, 0.1);
        hatch(p);
    }

    private void hatch(ServerPlayer p) {
        ItemStack egg = eggs.remove(p.getUUID());
        if (egg != null) Hooks.announcePet.accept(p, egg);
    }

    private static void give(ServerPlayer p, ItemStack it) {
        if (it.isEmpty()) return;
        if (p.getInventory().getFreeSlot() >= 0 && p.getInventory().add(it) && it.isEmpty()) return;
        Collect.add(p.getUUID(), List.of(it));
    }

    /** Liegengebliebene Beute wandert in die Abholkiste (/collect). */
    void settle(ServerPlayer p) {
        SimpleContainer c = loot.get(p.getUUID());
        if (c == null || c.isEmpty()) return;
        if (p.containerMenu instanceof ChestMenu m && m.getContainer() == c) p.closeContainer();
        hatch(p);
        store(p.getUUID(), c);
    }

    private static void store(UUID id, SimpleContainer c) {
        List<ItemStack> keep = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) keep.add(c.removeItemNoUpdate(i));
        Collect.add(id, keep);
    }

    // ── Portal ──────────────────────────────────────────────────────────

    boolean open() { return openAt >= 0; }
    boolean looted(ServerPlayer p) { return opened.contains(p.getUUID()); }

    void tick(List<ServerPlayer> inside) {
        long age = Tasks.tick - start;
        if (chest != null && !chestGone && age > 20 && age % 10 == 0) {
            boolean empty = !loot.isEmpty();
            for (SimpleContainer c : loot.values()) if (!c.isEmpty()) empty = false;
            for (ServerPlayer p : inside) if (p.containerMenu instanceof ChestMenu m && loot.containsValue(m.getContainer())) empty = false;
            if (empty) {
                chestGone = true;
                l.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
                if (sign != null) sign.discard();
                Effects.burst(l, Vec3.atCenterOf(chest), ParticleTypes.POOF, 25, 0.4, 0.03);
                l.playSound(null, chest, SoundEvents.ENDER_CHEST_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
            }
        }
        if (chest != null && !chestGone && age % 10 == 0) {
            Vec3 c = Vec3.atBottomCenterOf(chest).add(0, 0.5, 0);
            Effects.ring(l, c, 0.9, ParticleTypes.END_ROD, 8);
        }
        if (!open()) {
            boolean all = true;
            for (ServerPlayer p : inside) if (has(p.getUUID()) && !looted(p)) all = false;
            if (age >= MAX || (age >= MIN && all)) openPortal(inside);
            return;
        }
        Vec3 c = Vec3.atBottomCenterOf(exit);
        if (Tasks.tick % 4 == 0) {
            for (int i = 0; i < 6; i++) {
                double a = Tasks.tick / 8.0 + i * Math.PI / 3;
                l.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * 1.6, c.y + 2 + Math.sin(a) * 2, c.z, 1, 0, 0, 0, 0);
            }
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 2, c.z, 5, 0.5, 1.2, 0.2, 0.05);
        }
        for (ServerPlayer p : inside) {
            double dist = p.position().distanceToSqr(c);
            // Wer beim Oeffnen schon dort steht, wird nicht sofort mitgerissen.
            if (dist > 3.5 || Tasks.tick - openAt > 240) armed.add(p.getUUID());
            if (dist < 2.5 && armed.contains(p.getUUID())) in.walkOut(p);
        }
    }

    private void openPortal(List<ServerPlayer> inside) {
        openAt = Tasks.tick;
        Vec3 c = Vec3.atBottomCenterOf(exit);
        Block frame = Blocks.CRYING_OBSIDIAN;
        grow(c, Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X), new Vector3f(-1.25f, 0, -0.1f), new Vector3f(2.5f, 4f, 0.2f));
        grow(c, frame.defaultBlockState(), new Vector3f(-1.6f, 0, -0.25f), new Vector3f(0.4f, 4.2f, 0.5f));
        grow(c, frame.defaultBlockState(), new Vector3f(1.2f, 0, -0.25f), new Vector3f(0.4f, 4.2f, 0.5f));
        grow(c, frame.defaultBlockState(), new Vector3f(-1.6f, 4f, -0.25f), new Vector3f(3.2f, 0.4f, 0.5f));
        text(c.add(0, 4.8, 0), Msg.t("AUSGANG", ChatFormatting.AQUA, ChatFormatting.BOLD));
        Effects.ring(l, c.add(0, 0.2, 0), 2.5, ParticleTypes.END_ROD, 40);
        l.playSound(null, exit, SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 0.6f, 1.3f);
        for (ServerPlayer p : inside) {
            Msg.title(p, Component.empty(), Msg.t("Das Ausgangsportal ist offen", ChatFormatting.AQUA), 5, 40, 12);
        }
    }

    private static Transformation shape(Vector3f off, Vector3f size) { return new Transformation(off, new Quaternionf(), size, new Quaternionf()); }

    /** Block-Anzeige, die aus dem Boden waechst. */
    private void grow(Vec3 c, BlockState s, Vector3f off, Vector3f size) {
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.setBlockState(s);
        d.setTransformation(shape(new Vector3f(off.x, off.y * 0.02f, off.z), new Vector3f(size.x, size.y * 0.02f, size.z)));
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(3f);
        d.setPos(c.x, c.y, c.z);
        d.addTag("fs_deko");
        l.addFreshEntity(d);
        Tasks.later(3, () -> {
            d.setTransformationInterpolationDelay(0);
            d.setTransformationInterpolationDuration(20);
            d.setTransformation(shape(off, size));
        });
    }

    private Display.TextDisplay text(Vec3 pos, Component c) {
        Display.TextDisplay t = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (t == null) return null;
        t.setText(c);
        t.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        t.setBackgroundColor(0x50000000);
        t.setBrightnessOverride(new Brightness(15, 15));
        t.setPos(pos.x, pos.y, pos.z);
        t.addTag("fs_deko");
        l.addFreshEntity(t);
        return t;
    }

    /** Freier Platz mit festem Boden neben dem Ausgang. */
    private BlockPos findSpot() {
        BlockPos best = null;
        double score = 1e9;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -1; dy <= 1; dy++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 2 || d > 5.5) continue;
            BlockPos b = exit.offset(dx, dy, dz);
            if (!free(b) || !free(b.above()) || !l.getBlockState(b.below()).isFaceSturdy(l, b.below(), Direction.UP)) continue;
            double s = Math.abs(d - 3) + Math.abs(dy) * 2 + (dz < 0 ? 0 : 0.3);
            if (s < score) { score = s; best = b.immutable(); }
        }
        return best;
    }

    private boolean free(BlockPos b) {
        BlockState s = l.getBlockState(b);
        return s.isAir() || s.is(Blocks.LIGHT);
    }

    /** Instanz schliesst: was noch in den Truhen liegt, kommt in die Abholkisten. */
    void close() {
        var list = l.getServer().getPlayerList();
        for (var e : loot.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            ServerPlayer p = list.getPlayer(e.getKey());
            if (p != null) settle(p); else store(e.getKey(), e.getValue());
        }
    }
}
