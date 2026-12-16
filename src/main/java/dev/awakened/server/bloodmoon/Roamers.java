package dev.awakened.server.bloodmoon;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.core.Vanilla;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.mixin.MobAccess;
import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wandernde Minibosse der Oberwelt: selten, abseits von Spielern und Bauten,
 * mit Ansage und Zeiger fuer Erwachte. Die Kennung nb_ macht sie zu
 * Nachtwesen: wer kein 2nd Life hat, sieht sie nicht und bleibt verschont.
 */
public final class Roamers {
    private Roamers() {}

    static final String TAG = "fs_roamer", END = "fs_roam_end:", HOME = "fs_roam_home:";
    private static final int LEASH = 40, FAR = 256, CLOSE = 44;

    record Info(BlockPos home, long end, Component name) {}

    static final Map<UUID, Info> LIVE = new HashMap<>();
    /** Wer an welchem Miniboss mitgekaempft hat. */
    private static final Map<UUID, Set<UUID>> FOUGHT = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> POINTER = new HashMap<>();
    static final List<String> IDS = new ArrayList<>();

    private static List<Ability> list(Ability... a) { return new ArrayList<>(List.of(a)); }

    private static void add(MobSpec s) {
        Mobs.register(s);
        IDS.add(s.id);
    }

    public static void init() {
        add(new MobSpec("nb_r_frost", EntityTypes.STRAY, "Frostjägerin").hp(150).dmg(5).spd(0.28).size(1.5).arm(4).xp(180).boss("WHITE", 2)
                .gear((m, r) -> { m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)); m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); })
                .abilities(r -> list(Kit.hunt(), Abilities.arrowRain(160, 8 + r), Abilities.blink(200), Abilities.frostAura(5), Kit.from(2, Abilities.arrowRain(110, 6 + r)), Abilities.unstuck())));
        add(new MobSpec("nb_r_asche", EntityTypes.WITHER_SKELETON, "Aschefürst").hp(170).dmg(6).spd(0.28).size(1.5).arm(6).xp(180).boss("RED", 2)
                .gear((m, r) -> { m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r >= 4 ? Items.NETHERITE_SWORD : Items.IRON_SWORD)); m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET)); })
                .abilities(r -> list(Kit.hunt(), Abilities.charge(140), Abilities.meteors(200, 2 + r / 3), Kit.from(2, Abilities.shockwave(150, 6)), Abilities.enrage(), Abilities.unstuck())));
        add(new MobSpec("nb_r_duene", EntityTypes.HUSK, "Dünenkoloss").hp(210).dmg(7).spd(0.25).size(2.2).arm(6).xp(200).boss("YELLOW", 2)
                .gear((m, r) -> m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SHOVEL)))
                .abilities(r -> list(Kit.hunt(), Abilities.leap(130), Abilities.shockwave(160, 6), Kit.from(2, Abilities.pull(200)), Abilities.unstuck()))
                .after((m, r) -> { m.setBaby(false); BloodSpawns.noReinforcements(m); Kit.noJockey(m); }));
        add(new MobSpec("nb_r_moos", EntityTypes.IRON_GOLEM, "Moosriese").hp(240).dmg(7).spd(0.27).size(1.5).arm(8).xp(200).boss("GREEN", 2)
                .abilities(r -> list(Kit.hunt(), Abilities.charge(170), Abilities.shockwave(150, 7), Kit.from(2, Abilities.heal(300, 0.1)), Abilities.unstuck())));
        add(new MobSpec("nb_r_moor", EntityTypes.WITCH, "Moorhexe").hp(140).dmg(5).spd(0.27).size(1.4).arm(3).xp(180).boss("PURPLE", 2)
                .abilities(r -> list(Kit.hunt(), Abilities.poisonCloud(170), Abilities.fangs(130), Abilities.blink(220), Kit.from(2, Abilities.lightning(190, 2)), Abilities.unstuck())));

        Tasks.repeat(60, 20, s -> { try { tick(s); } catch (Exception e) { Awakened.LOG.error("[Miniboss] Takt", e); } return true; });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (!(e instanceof Mob m) || !m.entityTags().contains(TAG)) return;
            fix(m);
            long end = end(m);
            if (level.getGameTime() > end) { Tasks.later(1, () -> { if (!m.isRemoved()) m.discard(); }); return; }
            LIVE.put(m.getUUID(), new Info(home(m), end, name(m)));
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (!e.entityTags().contains(TAG)) return;
            ServerPlayer p = Hooks.killer(src);
            if (p != null && !Vanilla.is(p)) FOUGHT.computeIfAbsent(e.getUUID(), k -> new HashSet<>()).add(p.getUUID());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (!(e instanceof Mob m) || !m.entityTags().contains(TAG)) return;
            LIVE.remove(m.getUUID());
            ServerPlayer p = Hooks.killer(src);
            if (p != null && !Vanilla.is(p)) FOUGHT.computeIfAbsent(m.getUUID(), k -> new HashSet<>()).add(p.getUUID());
            try { died(m); } catch (Exception x) { Awakened.LOG.error("[Miniboss] Beute", x); }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> POINTER.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { LIVE.clear(); FOUGHT.clear(); POINTER.clear(); });
    }

    /** Ziele, die Bloecke anfassen, entfernen. */
    private static void fix(Mob m) {
        Kit.fixGoals(m);
        ((MobAccess) m).fs$goals().removeAllGoals(g -> {
            String n = g.getClass().getName();
            return n.contains("TurtleEgg") || n.contains("BreakDoor") || n.contains("RemoveBlock") || n.contains("MoveThroughVillage") || n.contains("OfferFlower") || n.contains("Raid");
        });
    }

    private static long end(Entity e) { String v = Mobs.tagValue(e, END); try { return v == null ? 0 : Long.parseLong(v); } catch (NumberFormatException x) { return 0; } }

    private static BlockPos home(Entity e) {
        String v = Mobs.tagValue(e, HOME);
        try { String[] q = v.split("/"); return new BlockPos(Integer.parseInt(q[0]), Integer.parseInt(q[1]), Integer.parseInt(q[2])); } catch (Exception x) { return e.blockPosition(); }
    }

    private static Component name(Mob m) { return m.getCustomName() != null ? m.getCustomName() : m.getDisplayName(); }

    // ── Takt (einmal pro Sekunde) ───────────────────────────────────────

    private static void tick(MinecraftServer s) {
        ServerLevel ow = s.overworld();
        if (ow == null) return;
        long now = ow.getGameTime();
        for (UUID id : new ArrayList<>(LIVE.keySet())) {
            Info f = LIVE.get(id);
            Entity e = ow.getEntity(id);
            if (now > f.end) {
                LIVE.remove(id);
                FOUGHT.remove(id);
                if (e != null) vanish(ow, e, f);
                continue;
            }
            if (e == null && ow.isPositionEntityTicking(f.home)) {
                // Geladen, aber nicht da: weg (kommt er in einem Nachbarchunk wieder, meldet er sich selbst).
                LIVE.remove(id);
                continue;
            }
            if (e instanceof Mob m && m.position().distanceToSqr(Vec3.atBottomCenterOf(f.home)) > LEASH * LEASH) {
                // Bleibt in seinem Revier, kommt also nie bis zu Haeusern.
                Vanilla.quiet(true, () -> ow.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 25, 0.6, 1, 0.6, 0.02));
                m.setTarget(null);
                m.teleportTo(f.home.getX() + 0.5, f.home.getY(), f.home.getZ() + 0.5);
                m.heal(m.getMaxHealth() * 0.15f);
            }
        }
        pointers(s, ow, now);
        if (!Cfg.I.bosses.roamers || Cfg.I.bosses.roamerMinutes <= 0 || LIVE.size() >= Cfg.I.bosses.roamerMax || ow.getDifficulty() == Difficulty.PEACEFUL) return;
        List<ServerPlayer> ps = ow.getPlayers(Kit::fighter);
        if (ps.isEmpty() || ow.getRandom().nextDouble() >= 1.0 / (60.0 * Cfg.I.bosses.roamerMinutes)) return;
        spawnNear(ow, ps.get(ow.getRandom().nextInt(ps.size())));
    }

    private static void vanish(ServerLevel l, Entity e, Info f) {
        Vanilla.quiet(true, () -> l.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 50, 0.8, 1.2, 0.8, 0.02));
        e.discard();
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (!Vanilla.is(p)) p.sendSystemMessage(Msg.sys("").append(f.name.copy()).append(Msg.t(" ist weitergezogen.", ChatFormatting.GRAY)));
    }

    // ── Erscheinen ──────────────────────────────────────────────────────

    static Mob spawnNear(ServerLevel l, ServerPlayer p) {
        RandomSource r = l.getRandom();
        String id = IDS.get(r.nextInt(IDS.size()));
        MobSpec spec = Mobs.SPECS.get(id);
        for (int i = 0; i < 30; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 60 + r.nextDouble() * 60;
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
            if (!l.isPositionEntityTicking(new BlockPos(x, p.getBlockY(), z)) || !l.getWorldBorder().isWithinBounds(new BlockPos(x, 64, z))) continue;
            BlockPos at = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!place(l, at, spec) || built(l, at)) continue;
            List<ServerPlayer> near = l.getPlayers(q -> Kit.fighter(q) && q.distanceToSqr(p) < 128 * 128);
            Mob m = spawnAt(l, at, id, Rank.forLevel(Kit.avgLevel(near)), 1 + 0.3 * Math.max(0, near.size() - 1));
            if (m != null) announce(l.getServer(), m, p, at);
            return m;
        }
        return null;
    }

    /** Fester Boden, genug Luft, kein Wasser, niemand in der Naehe (auch keine Nichterwachten). */
    private static boolean place(ServerLevel l, BlockPos at, MobSpec spec) {
        BlockState below = l.getBlockState(at.below());
        if (!below.isFaceSturdy(l, at.below(), Direction.UP) || !l.getFluidState(at).isEmpty() || !l.getFluidState(at.below()).isEmpty()) return false;
        var dim = spec.type.getDimensions();
        double w = dim.width() * spec.scale / 2, h = dim.height() * spec.scale;
        AABB box = new AABB(at.getX() + 0.5 - w, at.getY() + 0.01, at.getZ() + 0.5 - w, at.getX() + 0.5 + w, at.getY() + h, at.getZ() + 0.5 + w);
        if (!l.noCollision(box) || l.containsAnyLiquid(box)) return false;
        Vec3 c = Vec3.atBottomCenterOf(at);
        for (ServerPlayer q : l.players()) if (q.position().distanceToSqr(c) < 48 * 48) return false;
        return true;
    }

    /** Hat hier jemand gebaut (oder steht ein Dorf)? */
    static boolean built(ServerLevel l, BlockPos at) {
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
            LevelChunk c = l.getChunkSource().getChunkNow((at.getX() >> 4) + cx, (at.getZ() >> 4) + cz);
            if (c == null) return true; // was man nicht sieht, koennte bebaut sein
            for (BlockEntity b : c.getBlockEntities().values()) if (Math.abs(b.getBlockPos().getY() - at.getY()) < 14 && !(b instanceof BeehiveBlockEntity) && !(b instanceof SpawnerBlockEntity)) return true;
        }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = -24; x <= 24; x += 2) for (int z = -24; z <= 24; z += 2) {
            q.set(at.getX() + x, at.getY(), at.getZ() + z);
            int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ());
            for (int y = top; y >= top - 3; y--) {
                q.setY(y);
                BlockState s = l.getBlockState(q);
                if (s.is(BlockTags.PLANKS) || s.is(BlockTags.DOORS) || s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL) || s.is(BlockTags.FENCES) || s.is(BlockTags.STONE_BRICKS) || s.is(BlockTags.RAILS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS)
                        || s.is(BlockTags.CROPS) || s.is(Blocks.TORCH) || s.is(Blocks.LANTERN) || s.is(Blocks.FARMLAND) || s.is(Blocks.GLASS) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.BRICKS)) return true;
            }
        }
        return false;
    }

    static Mob spawnAt(ServerLevel l, BlockPos at, String id, Rank rank, double mult) {
        Vanilla.push();
        try {
            Mob m = Mobs.spawn(l, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, id, rank, mult);
            if (m == null) return null;
            long end = l.getGameTime() + 1200L * Math.max(1, Cfg.I.bosses.roamerStay);
            m.addTag(TAG);
            m.addTag(END + end);
            m.addTag(HOME + at.getX() + "/" + at.getY() + "/" + at.getZ());
            fix(m);
            LIVE.put(m.getUUID(), new Info(at.immutable(), end, name(m)));
            l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, m.getX(), m.getY() + 1, m.getZ(), 50, 0.8, 1.2, 0.8, 0.04);
            return m;
        } finally { Vanilla.pop(); }
    }

    private static void announce(MinecraftServer s, Mob m, ServerPlayer near, BlockPos at) {
        int dist = (int) Math.round(Math.sqrt(near.blockPosition().distSqr(at)));
        MutableComponent line = Component.empty().append(name(m))
                .append(Msg.t(" streift umher! " + dist + " Blöcke " + NightBosses.direction(at.getX() - near.getX(), at.getZ() - near.getZ()) + " von " + near.getGameProfile().name()
                        + " (" + at.getX() + ", " + at.getY() + ", " + at.getZ() + ")", ChatFormatting.GOLD));
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (Vanilla.is(p)) continue;
            Msg.sys(p, line);
            if (p.level() == m.level() && p.distanceToSqr(m) < FAR * FAR) Msg.privateSound(p, SoundEvents.RAVAGER_ROAR, 0.5f, 0.6f);
        }
    }

    // ── Zeiger ──────────────────────────────────────────────────────────

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** Pfeil von der Blickrichtung des Spielers aus. */
    static String arrow(ServerPlayer p, Vec3 to) {
        double deg = Math.toDegrees(Math.atan2(-(to.x - p.getX()), to.z - p.getZ())) - p.getYRot();
        return ARROWS[Math.floorMod((int) Math.round(Mth.wrapDegrees(deg) / 45), 8)];
    }

    private static void pointers(MinecraftServer s, ServerLevel ow, long now) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Info best = null;
            Vec3 at = null;
            double bd = FAR * FAR;
            if (!Vanilla.is(p) && p.level() == ow) for (var e : LIVE.entrySet()) {
                Entity m = ow.getEntity(e.getKey());
                Vec3 c = m != null ? m.position() : Vec3.atBottomCenterOf(e.getValue().home);
                double d = p.position().distanceToSqr(c);
                if (d < bd) { bd = d; best = e.getValue(); at = c; }
            }
            // Ganz nah zeigt der Lebensbalken, wo er ist.
            if (best == null || bd < CLOSE * CLOSE) {
                ServerBossEvent b = POINTER.remove(p.getUUID());
                if (b != null) b.removeAllPlayers();
                continue;
            }
            ServerBossEvent b = POINTER.computeIfAbsent(p.getUUID(), k -> {
                ServerBossEvent n = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
                n.addPlayer(p);
                return n;
            });
            b.setName(Component.empty().append(best.name).append(Msg.t("  " + arrow(p, at) + " " + (int) Math.sqrt(bd) + " m", ChatFormatting.WHITE)));
            b.setProgress(Mth.clamp((best.end - now) / (1200f * Math.max(1, Cfg.I.bosses.roamerStay)), 0f, 1f));
        }
    }

    // ── Beute ───────────────────────────────────────────────────────────

    /** Rang der Beute fuer diesen Spieler. */
    static Rank rankFor(ServerPlayer p) {
        int score = GearScore.of(p);
        Rank best = Rank.F;
        for (Rank r : Rank.values()) if (GearScore.min(r) <= score) best = r;
        return best;
    }

    private static void died(Mob m) {
        if (!(m.level() instanceof ServerLevel l)) return;
        Set<UUID> who = FOUGHT.remove(m.getUUID());
        MutableComponent names = Component.empty();
        int n = 0;
        if (who != null) for (UUID id : who) {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
            if (p == null || Vanilla.is(p)) continue;
            names.append(Msg.t((n++ > 0 ? ", " : "") + p.getGameProfile().name(), ChatFormatting.WHITE));
            reward(p, l.getRandom());
        }
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (!Vanilla.is(p)) p.sendSystemMessage(Msg.sys("").append(name(m)).append(Msg.t(" wurde erlegt. ", ChatFormatting.GOLD)).append(names));
    }

    private static void reward(ServerPlayer p, RandomSource r) {
        Rank k = rankFor(p);
        int o = k.ordinal();
        List<ItemStack> out = new ArrayList<>(Hooks.rollGear.roll(k, null, 1.3, r, true));
        if (r.nextFloat() < 0.4f) out.add(Hooks.sureGear.roll(p, k, null, r));
        out.add(new ItemStack(Items.EMERALD, 2 + r.nextInt(4) + o));
        out.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 4 + o));
        if (r.nextFloat() < 0.3f) out.add(Hooks.randomBook.apply(Math.min(5, o / 2), r));
        if (r.nextFloat() < 0.15f) out.add(Hooks.gateKey.apply(k));
        out.removeIf(s -> s == null || s.isEmpty());
        for (ItemStack s : out) {
            if (p.getInventory().getFreeSlot() >= 0 && p.getInventory().add(s) && s.isEmpty()) continue;
            if (!s.isEmpty()) Collect.add(p.getUUID(), List.of(s));
        }
        Store.get(p).skulls += 4 + o / 2;
        Hooks.giveXp.accept(p, 80L * (o + 1), "Miniboss");
        Msg.title(p, Msg.t("Sieg", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("☠ +" + (4 + o / 2) + " Schädel", ChatFormatting.WHITE), 6, 40, 12);
        Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f);
    }
}
