package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Theme;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Beute, die Dungeon-Gegner fallen lassen: leuchtende Items in der Farbe der
 * Seltenheit. Die Farbe kommt ueber Teams, die es nur beim Client gibt (reine
 * Pakete): auf dem Server entsteht kein Team und nichts wird gespeichert.
 */
final class Drops {
    private Drops() {}

    private record Drop(ItemEntity item, ServerLevel l, Vec3 home, Rarity q) {}

    private static final Map<UUID, Drop> LIVE = new HashMap<>();
    private static final PlayerTeam[] TEAMS = new PlayerTeam[Rarity.values().length];
    /** Gegner-Kennung -> Thema. */
    private static Map<String, String> home;

    static {
        Scoreboard board = new Scoreboard();
        for (Rarity q : Rarity.values()) {
            PlayerTeam t = new PlayerTeam(board, "fsg_" + q.ordinal());
            t.setColor(Optional.of(q.glow));
            TEAMS[q.ordinal()] = t;
        }
    }

    /** Beim Betreten: Farben anlegen und liegende Beute eintragen. */
    static void join(ServerPlayer p) {
        for (PlayerTeam t : TEAMS) p.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(t, true));
        for (Drop d : LIVE.values()) if (!d.item.isRemoved()) p.connection.send(color(d));
    }

    private static ClientboundSetPlayerTeamPacket color(Drop d) {
        return ClientboundSetPlayerTeamPacket.createPlayerPacket(TEAMS[d.q.ordinal()], d.item.getScoreboardName(), ClientboundSetPlayerTeamPacket.Action.ADD);
    }

    /** Reich eines Gegners nach seiner Kennung oder null. */
    static String realm(String spec) {
        if (home == null) {
            Map<String, String> m = new HashMap<>();
            for (Theme t : Theme.values()) {
                for (String s : t.mobs) m.put(s, t.name());
                for (String s : t.elites) m.put(s, t.name());
                for (String s : t.minis()) m.put(s, t.name());
                m.put(t.boss, t.name());
            }
            home = m;
        }
        return home.get(spec);
    }

    // ---------------------------------------------------------------- Tod eines Gegners

    static void death(LivingEntity e, DamageSource src) {
        if (!(e instanceof Mob m) || !(m.level() instanceof ServerLevel l) || l.dimension() != Instances.DUNGEON) return;
        try {
            Set<String> tags = m.entityTags();
            if (tags.isEmpty() || Mobs.tagValue(m, "fs_inst:") == null || Mobs.ownerTag(m) != null) return;
            // Gerufene Diener, Teilungen und Hilfsgegner geben nichts.
            if (Mobs.tagValue(m, "fs_minion:") != null || tags.contains("fs_split")) return;
            String id = Mobs.tagValue(m, "fs_id:");
            MobSpec spec = id == null || id.contains("_x_") ? null : Mobs.SPECS.get(id);
            if (spec == null) return;
            ServerPlayer p = Hooks.killer(src);
            if (p == null || p.level() != l) {
                p = l.getNearestPlayer(m, 48) instanceof ServerPlayer q ? q : null;
                if (p == null) return;
            }
            Rank rank = Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F);
            Realm re = Realm.parse(realm(id));
            RandomSource r = l.getRandom();
            double luck = GearLoot.luck(p);
            Hooks.lootFor = p;
            boolean mini = spec.boss && tags.contains("fs_midboss");
            Vec3 at = m.position().add(0, 0.4, 0);
            if (spec.boss && !mini) {
                int n = 1 + (r.nextFloat() < 0.5f ? 1 : 0) + (r.nextFloat() < 0.25f ? 1 : 0);
                for (int i = 0; i < n; i++) piece(l, at, rank, re, luck, r, true);
                unique(l, at, id, rank, luck, r, 0.035 + 0.004 * rank.ordinal());
            }
            // Normale Gegner und Zwischenbosse geben nichts mehr: Beute gibt es am Ende
            // (Endboss und die Kiste des Rangs), sonst wird es zu viel.
        } catch (Exception ex) {
            Awakened.LOG.error("[Ausruestung] Beute eines Gegners", ex);
        } finally {
            Hooks.lootFor = null;
        }
    }

    private static void piece(ServerLevel l, Vec3 at, Rank rank, Realm re, double luck, RandomSource r, boolean boss) {
        ItemStack s = GearLoot.gear(rank, re, GearLoot.rarity(rank, luck, r, boss), r);
        if (!s.isEmpty()) spawn(l, at, s);
    }

    private static void unique(ServerLevel l, Vec3 at, String id, Rank rank, double luck, RandomSource r, double chance) {
        if (r.nextDouble() >= chance * Math.min(2, luck)) return;
        var pool = GearDb.list(d -> d.bosses.contains(id));
        if (pool.isEmpty()) return;
        GearDef d = pool.get(r.nextInt(pool.size()));
        spawn(l, at, GearData.create(d, rank, d.min, r, true));
    }

    // ---------------------------------------------------------------- Liegende Beute

    static void spawn(ServerLevel l, Vec3 at, ItemStack s) {
        GearItem g = GearData.read(s);
        Rarity q = g == null ? Rarity.GEWOEHNLICH : g.rarity();
        RandomSource r = l.getRandom();
        ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, s, (r.nextDouble() - 0.5) * 0.16, 0.28, (r.nextDouble() - 0.5) * 0.16);
        e.setPickUpDelay(10);
        e.setUnlimitedLifetime();
        e.setPermanentlyInvulnerable(true);
        e.setGlowingTag(true);
        if (q.atLeast(Rarity.EPISCH)) {
            e.setCustomName(s.getHoverName());
            e.setCustomNameVisible(true);
        }
        Drop d = new Drop(e, l, at, q);
        LIVE.put(e.getUUID(), d);
        l.addFreshEntity(e);
        ClientboundSetPlayerTeamPacket pk = color(d);
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) p.connection.send(pk);
        Effects.burst(l, at, Effects.dust(q.rgb, 1.2f), 14 + 6 * q.ordinal(), 0.4, 0);
        if (q.atLeast(Rarity.GOETTLICH)) Moves.sound(l, at, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.4f);
        else if (q.atLeast(Rarity.LEGENDAER)) Moves.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.8f);
        else Moves.sound(l, at, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 0.7f + 0.1f * q.ordinal());
    }

    /** Alle 10 Takte: Lichtsaeulen und Schutz vor Abgruenden. */
    static void tick() {
        if (LIVE.isEmpty() || Tasks.tick % 10 != 0) return;
        for (Iterator<Drop> it = LIVE.values().iterator(); it.hasNext(); ) {
            Drop d = it.next();
            if (d.item.isRemoved()) { it.remove(); continue; }
            if (d.item.getY() < d.home.y - 14) {
                d.item.setDeltaMovement(Vec3.ZERO);
                d.item.snapTo(d.home.x, d.home.y + 0.3, d.home.z);
                d.item.setNoGravity(true);
            }
            if (!d.q.atLeast(Rarity.EPISCH)) continue;
            double h = d.q.atLeast(Rarity.GOETTLICH) ? 9 : d.q.atLeast(Rarity.LEGENDAER) ? 5 : 1.6;
            for (double y = 0.4; y < h; y += 0.35) d.l.sendParticles(Effects.dust(d.q.rgb, 1.1f), d.item.getX(), d.item.getY() + y, d.item.getZ(), 1, 0.03, 0.05, 0.03, 0);
            if (d.q.atLeast(Rarity.GOETTLICH)) d.l.sendParticles(ParticleTypes.END_ROD, d.item.getX(), d.item.getY() + 0.6, d.item.getZ(), 4, 0.4, 0.4, 0.4, 0.02);
        }
    }

    static void clear() { LIVE.clear(); }
}
