package dev.awakened.server.wabe;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Difficulty;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.gear.Mat;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Leben im Wabenreich: Gegner um die Spieler (mit Obergrenze), Umgebungsbienen,
 * die Wabenmutter in der Thronkammer, Beute.
 *
 * Laeuft nur, solange jemand im Wabenreich ist: ein Takt pro Sekunde, der sich
 * selbst beendet und dabei alles Eigene wegraeumt. Gegner aus frueheren Laeufen
 * (gespeicherte Chunks) gehoeren zu keinem Lauf mehr und verschwinden beim Laden.
 */
public final class WabeLeben {
    private WabeLeben() {}

    static final String TAG = "fs_wabe", AMB = "fs_wabe_amb", BOSS = "fs_wabe_mutter";
    /** Abklingzeit der Wabenmutter nach einem Sieg. */
    public static final long PAUSE_MS = 30 * 60_000L;
    /** Gegner je Spieler im Umkreis, hoechstens insgesamt, Umgebungsbienen je Spieler. */
    static final int JE_SPIELER = 5, HOECHSTENS = 36, BIENEN = 3;
    private static final double FORT = 80, NAH = 40;

    private static final List<Mob> ALIVE = new ArrayList<>(), BEES = new ArrayList<>();
    private static final Set<UUID> IDS = new HashSet<>(), BEE_IDS = new HashSet<>();
    /** Gear Score je Spieler, 10 s zwischengespeichert: {Wert, Takt}. */
    private static final Map<UUID, long[]> GS = new HashMap<>();
    private static final RandomSource R = RandomSource.create();
    private static Mob boss;
    private static int bossAway;
    private static boolean running;

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (l.dimension() != Wabenreich.REICH) return;
            if (e instanceof ServerPlayer) { Tasks.later(1, () -> wake(l.getServer())); return; }
            Set<String> tags = e.entityTags();
            if (tags.contains(TAG) && !IDS.contains(e.getUUID()) || tags.contains(AMB) && !BEE_IDS.contains(e.getUUID())) { e.discard(); return; }
            // Bekannt, aber als neues Objekt zurueck (Chunk neu geladen, Biene aus dem Stock): Eintrag auf das neue Objekt umhaengen
            if (e instanceof Mob nm && (tags.contains(TAG) || tags.contains(AMB))) relink(nm);
            String master = Mobs.tagValue(e, "fs_minion:");
            if (master != null) {
                try { if (l.getEntity(UUID.fromString(master)) == null) e.discard(); } catch (IllegalArgumentException x) { e.discard(); }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (!(e instanceof Mob m) || !m.entityTags().contains(TAG)) return;
            try {
                if (m.entityTags().contains(BOSS)) bossDied(m);
                else loot(m, src);
            } catch (Exception x) { Awakened.LOG.error("[Wabenreich] Beute", x); }
        });
        ServerPlayConnectionEvents.JOIN.register((h, sn, s) -> Tasks.later(5, () -> { if (Wabenreich.inside(h.player)) wake(s); }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> GS.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { ALIVE.clear(); BEES.clear(); IDS.clear(); BEE_IDS.clear(); GS.clear(); boss = null; running = false; });
    }

    /** Takt starten (nur einmal). */
    static void wake(MinecraftServer s) {
        if (running || s == null) return;
        running = true;
        Tasks.repeat(20, 20, WabeLeben::tick);
    }

    // ---------------------------------------------------------------- Takt

    private static boolean tick(MinecraftServer s) {
        ServerLevel l = Wabenreich.level(s);
        if (l == null) { running = false; return false; }
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator()) in.add(p);
        ALIVE.removeIf(m -> { boolean gone = !m.isAlive() || m.isRemoved(); if (gone) IDS.remove(m.getUUID()); return gone; });
        BEES.removeIf(m -> { boolean gone = !m.isAlive() || m.isRemoved(); if (gone) BEE_IDS.remove(m.getUUID()); return gone; });
        if (boss != null && (!boss.isAlive() || boss.isRemoved())) boss = null;
        if (in.isEmpty()) {
            clear(l);
            running = false;
            return false;
        }
        // Verwaiste und ferne Gegner weg, niemand wandert in die Ankunftshalle
        for (Mob m : new ArrayList<>(ALIVE)) {
            if (m == boss) continue;
            if (nearest(in, m) > FORT * FORT || Wabenreich.ruhig(m.getX(), m.getZ()) && m.distanceToSqr(Vec3.atCenterOf(Wabenreich.HALLE)) < 18 * 18) {
                l.sendParticles(ParticleTypes.WAX_OFF, m.getX(), m.getY() + 0.5, m.getZ(), 10, 0.4, 0.4, 0.4, 0.02);
                drop(m);
            }
        }
        for (Mob b : new ArrayList<>(BEES)) if (nearest(in, b) > 64 * 64) { b.discard(); BEES.remove(b); BEE_IDS.remove(b.getUUID()); }
        minions(l);
        // Neue Gegner und Bienen
        int cap = Math.min(HOECHSTENS, 8 + JE_SPIELER * in.size());
        for (ServerPlayer p : in) {
            if (p.isCreative() || Wabenreich.ruhig(p.getX(), p.getZ())) continue;
            if (ALIVE.size() < cap && around(p, ALIVE, NAH) < JE_SPIELER && R.nextDouble() < 0.4) spawnFoe(l, p, in);
            if (around(p, BEES, 32) < BIENEN && R.nextDouble() < 0.15) spawnBee(l, p);
        }
        throne(l, in);
        return true;
    }

    private static double nearest(List<ServerPlayer> in, Mob m) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : in) best = Math.min(best, p.distanceToSqr(m));
        return best;
    }

    private static int around(ServerPlayer p, List<Mob> l, double r) {
        int n = 0;
        for (Mob m : l) if (m != boss && m.distanceToSqr(p) < r * r) n++;
        return n;
    }

    private static void drop(Mob m) {
        m.discard();
        ALIVE.remove(m);
        IDS.remove(m.getUUID());
    }

    private static void relink(Mob nm) {
        UUID id = nm.getUUID();
        List<Mob> list = nm.entityTags().contains(AMB) ? BEES : ALIVE;
        for (int i = 0; i < list.size(); i++) if (list.get(i) != nm && list.get(i).getUUID().equals(id)) list.set(i, nm);
        if (boss != null && boss != nm && boss.getUUID().equals(id)) boss = nm;
    }

    /** Niemand mehr da: alles Eigene weg (die Wabenmutter wartet weiter auf ihrem Thron). */
    private static void clear(ServerLevel l) {
        for (Mob m : ALIVE) m.discard();
        for (Mob b : BEES) b.discard();
        ALIVE.clear(); IDS.clear(); BEES.clear(); BEE_IDS.clear();
        boss = null;
        bossAway = 0;
        // Was trotzdem noch geladen ist (etwa zwischen zwei Takten neu geladen), ebenfalls weg; laeuft nur einmal beim Verlassen
        List<Entity> rest = new ArrayList<>();
        for (Entity e : l.getAllEntities()) if (e instanceof Mob && (e.entityTags().contains(TAG) || e.entityTags().contains(AMB))) rest.add(e);
        for (Entity e : rest) e.discard();
        minions(l);
    }

    /** Gerufene Diener, deren Herr nicht mehr da ist (Drohnen der Mutter, Zellen). */
    private static void minions(ServerLevel l) {
        List<Mob> gone = new ArrayList<>();
        for (Tracked t : Mobs.all()) {
            if (t.mob.level() != l) continue;
            String master = Mobs.tagValue(t.mob, "fs_minion:");
            if (master == null) continue;
            try { if (l.getEntity(UUID.fromString(master)) == null) gone.add(t.mob); } catch (IllegalArgumentException x) { gone.add(t.mob); }
        }
        for (Mob m : gone) m.discard();
    }

    // ---------------------------------------------------------------- Staerke

    /** Rang nach dem mittleren Gear Score der Gruppe (Grenzen wie bei den Gates, auch wenn dort die Sperre aus ist). */
    public static Rank rank(List<ServerPlayer> group) {
        if (group.isEmpty()) return Rank.F;
        double sum = 0;
        for (ServerPlayer p : group) sum += score(p);
        double gs = sum / group.size();
        int[] need = Cfg.I.gates.scoreNeed;
        Rank best = Rank.F;
        if (need != null) for (Rank r : Rank.values()) if (r.ordinal() < need.length && gs >= need[r.ordinal()]) best = r;
        return best;
    }

    private static int score(ServerPlayer p) {
        long[] c = GS.get(p.getUUID());
        if (c != null && Tasks.tick - c[1] < 200) return (int) c[0];
        int v = GearScore.of(p);
        GS.put(p.getUUID(), new long[]{v, Tasks.tick});
        return v;
    }

    private static List<ServerPlayer> group(List<ServerPlayer> in, Vec3 at, double r) {
        List<ServerPlayer> g = new ArrayList<>();
        for (ServerPlayer p : in) if (!p.isCreative() && p.position().distanceToSqr(at) < r * r) g.add(p);
        return g;
    }

    // ---------------------------------------------------------------- Erscheinen

    /** Freier Platz 12 bis 26 Bloecke um den Spieler in einer Hoehle (Boden, drei Bloecke Luft), nur in geladenen Chunks. */
    static Vec3 spot(ServerLevel l, ServerPlayer p, double min, double max) {
        for (int t = 0; t < 10; t++) {
            double a = R.nextDouble() * Math.PI * 2, r = min + R.nextDouble() * (max - min);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
            if (!l.hasChunk(x >> 4, z >> 4) || Wabenreich.ruhig(x, z)) continue;
            int py = p.getBlockY();
            for (int dy = 6; dy >= -10; dy--) {
                int y = py + dy;
                if (y < l.getMinY() + 3 || y > l.getMaxY() - 5) continue;
                BlockPos b = new BlockPos(x, y, z);
                if (!free(l, b) || !free(l, b.above()) || !free(l, b.above(2))) continue;
                BlockState below = l.getBlockState(b.below());
                if (below.getCollisionShape(l, b.below()).isEmpty()) continue;
                return new Vec3(x + 0.5, y, z + 0.5);
            }
        }
        return null;
    }

    private static boolean free(ServerLevel l, BlockPos b) {
        BlockState s = l.getBlockState(b);
        return s.getCollisionShape(l, b).isEmpty() && s.getFluidState().isEmpty();
    }

    private static String pick(ServerLevel l, ServerPlayer p) {
        boolean elite = false;
        for (Mob m : ALIVE) if (m.distanceToSqr(p) < 48 * 48 && m.entityTags().contains("fs_id:" + WabeGegner.RITTER)) { elite = true; break; }
        if (!elite && R.nextDouble() < 0.1) return WabeGegner.RITTER;
        double x = R.nextDouble();
        return x < 0.45 ? WabeGegner.DROHNE : x < 0.7 ? WabeGegner.STACHEL : WabeGegner.SCHLEIMER;
    }

    static Mob spawnFoe(ServerLevel l, ServerPlayer p, List<ServerPlayer> in) {
        Vec3 at = spot(l, p, 12, 26);
        if (at == null) return null;
        return spawnAt(l, at, pick(l, p), in, p);
    }

    static Mob spawnAt(ServerLevel l, Vec3 at, String id, List<ServerPlayer> in, ServerPlayer target) {
        List<ServerPlayer> g = group(in, at, 48);
        if (g.isEmpty() && target != null) g.add(target);
        Rank rank = rank(g);
        boolean single = WabeGegner.RITTER.equals(id) || WabeGegner.MUTTER.equals(id);
        double lift = WabeGegner.type(id) == EntityTypes.BEE ? 1.2 : 0;
        Mob m = Mobs.spawn(l, at.x, at.y + lift, at.z, id, rank, 1.0, Difficulty.party(Math.max(1, g.size()), single));
        if (m == null) return null;
        m.addTag(TAG);
        var fr = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (fr != null) fr.setBaseValue(Math.max(fr.getBaseValue(), 40));
        if (target != null) m.setTarget(target);
        ALIVE.add(m);
        IDS.add(m.getUUID());
        l.sendParticles(ParticleTypes.FALLING_HONEY, at.x, at.y + 1.5, at.z, 14, 0.5, 0.6, 0.5, 0);
        l.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 1, at.z, 8, 0.4, 0.5, 0.4, 0.02);
        return m;
    }

    /** Friedliche Vanilla-Biene als Umgebung (gezaehlt und aufgeraeumt wie die Gegner). */
    private static void spawnBee(ServerLevel l, ServerPlayer p) {
        Vec3 at = spot(l, p, 6, 18);
        if (at == null) return;
        var b = EntityTypes.BEE.create(l, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.snapTo(at.x, at.y + 1, at.z, R.nextFloat() * 360f, 0f);
        b.addTag(AMB);
        BEE_IDS.add(b.getUUID());
        if (!l.addFreshEntity(b)) { BEE_IDS.remove(b.getUUID()); return; }
        BEES.add(b);
    }

    // ---------------------------------------------------------------- Wabenmutter

    private static void throne(ServerLevel l, List<ServerPlayer> in) {
        Vec3 c = Vec3.atBottomCenterOf(Wabenreich.THRON);
        boolean near = false;
        for (ServerPlayer p : in) if (flat(p.position(), c) < 96 * 96) { near = true; break; }
        if (near && !Store.world.wabeThron) Wabenreich.thron(l);
        if (boss == null) {
            if (!Store.world.wabeThron || System.currentTimeMillis() < Store.world.wabeMutterAb) return;
            List<ServerPlayer> close = new ArrayList<>();
            for (ServerPlayer p : in) if (!p.isCreative() && p.position().distanceToSqr(c) < 22 * 22) close.add(p);
            if (!close.isEmpty()) spawnBoss(l, close, in);
            return;
        }
        // An den Thron gebunden; ohne Spieler in der Naehe verschwindet sie nach einer halben Minute (ohne Abklingzeit)
        if (boss.position().distanceToSqr(c) > 28 * 28) {
            boss.teleportTo(c.x, c.y + 4, c.z);
            boss.heal(boss.getMaxHealth() * 0.1f);
            l.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + 4, c.z, 30, 1, 1, 1, 0.05);
        }
        boolean any = false;
        for (ServerPlayer p : in) if (p.position().distanceToSqr(c) < 64 * 64) { any = true; break; }
        if (any) bossAway = 0;
        else if (++bossAway >= 30) { drop(boss); boss = null; bossAway = 0; }
    }

    private static double flat(Vec3 a, Vec3 b) { double dx = a.x - b.x, dz = a.z - b.z; return dx * dx + dz * dz; }

    private static Mob spawnBoss(ServerLevel l, List<ServerPlayer> close, List<ServerPlayer> in) {
        Vec3 c = Vec3.atBottomCenterOf(Wabenreich.THRON).add(0, 4, 0);
        Mob m = spawnAt(l, c, WabeGegner.MUTTER, close, close.isEmpty() ? null : close.getFirst());
        if (m == null) return null;
        m.addTag(BOSS);
        boss = m;
        bossAway = 0;
        l.playSound(null, c.x, c.y, c.z, SoundEvents.BEEHIVE_EXIT, SoundSource.HOSTILE, 2f, 0.5f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, 1.4f);
        l.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 80, 3, 2, 3, 0.1);
        for (ServerPlayer p : in) if (p.position().distanceToSqr(c) < 80 * 80)
            Msg.title(p, Msg.t("DIE WABENMUTTER", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Zerschlagt die Wachszellen, dann fällt ihr Schild.", ChatFormatting.YELLOW), 10, 60, 20);
        return m;
    }

    /** Admin: Thronkammer bauen und die Wabenmutter sofort rufen (Abklingzeit weg). */
    static String bossNow(MinecraftServer s) {
        ServerLevel l = Wabenreich.level(s);
        if (l == null) return "Das Wabenreich fehlt (Datenpaket?).";
        Wabenreich.thron(l);
        Store.world.wabeMutterAb = 0;
        if (boss != null && boss.isAlive()) return "Die Wabenmutter lebt schon.";
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator()) in.add(p);
        Vec3 c = Vec3.atBottomCenterOf(Wabenreich.THRON);
        List<ServerPlayer> close = group(in, c, 64);
        wake(s);
        // Ohne Spieler in der Naehe ist die Kammer nicht geladen: dann erscheint sie beim naechsten Besuch (Abklingzeit ist weg)
        if (close.isEmpty()) return "Abklingzeit zurückgesetzt. Die Wabenmutter erscheint, sobald jemand die Thronkammer betritt (" + Wabenreich.THRON.getX() + " " + Wabenreich.THRON.getY() + " " + Wabenreich.THRON.getZ() + ").";
        Mob m = spawnBoss(l, close, in);
        return m == null ? "Die Wabenmutter konnte nicht erscheinen." : "Die Wabenmutter erscheint in der Thronkammer (" + Wabenreich.THRON.getX() + " " + Wabenreich.THRON.getY() + " " + Wabenreich.THRON.getZ() + ").";
    }

    private static void bossDied(Mob m) {
        ServerLevel l = (ServerLevel) m.level();
        boss = null;
        Store.world.wabeMutterAb = System.currentTimeMillis() + PAUSE_MS;
        Store.world.wabeMutterSiege++;
        Store.saveWorld();
        Rank rank = Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F);
        RandomSource r = l.getRandom();
        for (ServerPlayer p : l.getPlayers(q -> q.isAlive() && !q.isSpectator() && q.distanceToSqr(m) < 48 * 48)) {
            List<ItemStack> out = new ArrayList<>();
            out.add(Wabenreich.cell(2 + (r.nextFloat() < 0.5f ? 1 : 0)));
            out.add(new ItemStack(Items.HONEY_BOTTLE, 4 + r.nextInt(3)));
            out.add(new ItemStack(Items.HONEYCOMB, 6 + r.nextInt(5)));
            ServerPlayer before = Hooks.lootFor;
            Hooks.lootFor = p;
            try {
                out.addAll(Hooks.rollGear.roll(rank, "WABE", 1, r, true));
                ItemStack sure = Hooks.sureGear.roll(p, rank, "WABE", r);
                if (!sure.isEmpty()) out.add(sure);
            } finally { Hooks.lootFor = before; }
            for (ItemStack s : out) Mat.give(p, s);
            Msg.title(p, Msg.t("DIE WABENMUTTER FÄLLT", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Die Waben summen leiser. In 30 Minuten kehrt sie zurück.", ChatFormatting.YELLOW), 10, 70, 20);
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        l.sendParticles(ParticleTypes.WAX_ON, m.getX(), m.getY() + 1, m.getZ(), 120, 3, 2, 3, 0.15);
    }

    // ---------------------------------------------------------------- Beute

    private static void loot(Mob m, DamageSource src) {
        ServerLevel l = (ServerLevel) m.level();
        // Selbst gestorben (Todesstich der Drohne, Diener entlassen): keine Beute
        if (src.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) return;
        ServerPlayer p = Hooks.killer(src);
        if (p == null && l.getNearestPlayer(m, 32) instanceof ServerPlayer q) p = q;
        if (p == null) return;
        String id = Mobs.tagValue(m, "fs_id:");
        if (id == null) return;
        Rank rank = Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F);
        RandomSource r = l.getRandom();
        List<ItemStack> out = new ArrayList<>();
        double cell;
        switch (id) {
            case WabeGegner.DROHNE -> {
                if (r.nextFloat() < 0.4f) out.add(new ItemStack(Items.HONEYCOMB));
                if (r.nextFloat() < 0.15f) out.add(new ItemStack(Items.HONEY_BOTTLE));
                cell = 0.02;
            }
            case WabeGegner.STACHEL -> {
                if (r.nextFloat() < 0.5f) out.add(new ItemStack(Items.HONEYCOMB, 1 + r.nextInt(2)));
                if (r.nextFloat() < 0.25f) out.add(new ItemStack(Items.HONEY_BOTTLE));
                cell = 0.03;
            }
            case WabeGegner.SCHLEIMER -> {
                if (r.nextFloat() < 0.3f) out.add(new ItemStack(Items.HONEY_BLOCK));
                if (r.nextFloat() < 0.5f) out.add(new ItemStack(Items.HONEY_BOTTLE, 1 + r.nextInt(2)));
                cell = 0.03;
            }
            case WabeGegner.RITTER -> {
                out.add(new ItemStack(Items.HONEYCOMB, 2 + r.nextInt(3)));
                out.add(new ItemStack(Items.GOLD_NUGGET, 3 + r.nextInt(6)));
                if (r.nextFloat() < 0.5f) out.add(new ItemStack(Items.HONEY_BLOCK, 1 + r.nextInt(2)));
                ServerPlayer before = Hooks.lootFor;
                Hooks.lootFor = p;
                try { out.addAll(Hooks.rollGear.roll(rank, "WABE", 1, r, false)); } finally { Hooks.lootFor = before; }
                cell = 0.15;
            }
            default -> cell = 0;
        }
        if (cell > 0 && r.nextDouble() < cell) out.add(Wabenreich.cell(1));
        for (ItemStack s : out) {
            if (s.isEmpty()) continue;
            ItemEntity e = new ItemEntity(l, m.getX(), m.getY() + 0.4, m.getZ(), s, (r.nextDouble() - 0.5) * 0.15, 0.25, (r.nextDouble() - 0.5) * 0.15);
            e.setDefaultPickUpDelay();
            l.addFreshEntity(e);
        }
    }

    // ---------------------------------------------------------------- Anzeige und Tests

    static String liste(MinecraftServer s) {
        ServerLevel l = Wabenreich.level(s);
        if (l == null) return "Das Wabenreich fehlt (Datenpaket?).";
        long wait = Store.world.wabeMutterAb - System.currentTimeMillis();
        StringBuilder b = new StringBuilder("Wabenreich: " + l.players().size() + " Spieler, " + ALIVE.size() + " Gegner, " + BEES.size() + " Bienen");
        b.append(" | Wabenmutter: ").append(boss != null ? "wach (" + (int) boss.getHealth() + " Leben)" : wait > 0 ? "zurück in " + (wait / 60000 + 1) + " min" : "wartet");
        b.append(", Siege ").append(Store.world.wabeMutterSiege);
        b.append(" | Halle ").append(Store.world.wabeHalle ? "gebaut" : "noch nicht gebaut").append(", Thron ").append(Store.world.wabeThron ? "gebaut" : "noch nicht gebaut");
        for (ServerPlayer p : l.players()) b.append(" | ").append(p.getGameProfile().name()).append(" (").append(p.getBlockX()).append(" ").append(p.getBlockY()).append(" ").append(p.getBlockZ()).append(")");
        return b.toString();
    }

    public static int alive() { return ALIVE.size(); }
    public static int bees() { return BEES.size(); }
    public static List<Mob> mobs() { return List.copyOf(ALIVE); }
    public static Mob boss() { return boss; }
    public static boolean running() { return running; }
    public static String bossNowForTest(MinecraftServer s) { return bossNow(s); }
    public static Mob spawnForTest(ServerLevel l, Vec3 at, String id, ServerPlayer p) { return spawnAt(l, at, id, List.of(p), p); }
    public static void lootForTest(LivingEntity m, DamageSource src) { if (m instanceof Mob mob) loot(mob, src); }
}
