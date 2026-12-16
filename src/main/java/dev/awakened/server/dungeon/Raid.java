package dev.awakened.server.dungeon;

import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Schlachtzug: drei Wege voller Wellen, drei grosse Bosse mit eigener Arena
 * und eigener Gruppenaufgabe. Zwischen den Bossen stehen Seelensteine, an
 * denen die Gruppe Gefallene zurueckholt. Alles passt sich der Zahl der
 * Lebenden an, auch allein ist jede Aufgabe loesbar.
 */
final class Raid extends Special {
    private static final int W = 10, SEG = 22;

    final int cx, y;
    final List<Part> parts = new ArrayList<>();
    int cur;
    private int seen = 1, bosses;
    /** Gefallene in der Reihenfolge ihres Todes. */
    final Set<UUID> fallen = new LinkedHashSet<>();
    private ServerBossEvent barEv;
    private boolean won;

    Raid(Instance in) {
        super(in);
        cx = o.getX() + 60;
        y = o.getY();
        List<String> minis = th.minis();
        boolean old = minis.get(0).equals(th.boss);
        int k = 2 + (tier() >= 4 ? 1 : 0) + (tier() >= 7 ? 1 : 0);
        int z = o.getZ() + 8;
        parts.add(new Shrine(z, false));
        for (int b = 0; b < 3; b++) {
            parts.add(new Hall(parts.get(parts.size() - 1).z1 + 1, k, b));
            String id = b == 2 || old && b == 1 ? th.boss : old ? th.elites.get(0) : minis.get(b == 0 ? 0 : minis.size() - 1);
            double extra = b == 0 ? old ? 4.5 : 0.95 : b == 1 ? old ? 0.8 : 1.2 : 1.6;
            parts.add(new Arena(parts.get(parts.size() - 1).z1 + 1, 23 + b * 4 + (b == 2 ? 2 : 0), b, id, extra, b == 0 && old ? 1.9 : 1.2 + b * 0.1));
            if (b < 2) parts.add(new Shrine(parts.get(parts.size() - 1).z1 + 1, true));
        }
    }

    // ── Teile der Anlage ────────────────────────────────────────────────

    abstract class Part {
        final int z0;
        int z1;
        final Deque<Runnable> q = new ArrayDeque<>();
        boolean done;
        Part(int z0) { this.z0 = z0; }
        abstract void build();
        abstract void tick(List<ServerPlayer> inside);
        abstract Vec3 checkpoint();
        abstract Vec3 home(Entity e);
        String status() { return ""; }

        void chunks(int rx) {
            for (int x = (cx - rx - 3) >> 4; x <= (cx + rx + 3) >> 4; x++) for (int z = z0 >> 4; z <= z1 >> 4; z++) {
                int fx = x, fz = z;
                q.add(() -> l.getChunk(fx, fz));
            }
        }

        /** Saalscheiben von za bis zb: Boden, Waende, Gewoelbe. */
        void hall(int za, int zb) {
            for (int z = za; z <= zb; z += 2) {
                int from = z, to = Math.min(zb, z + 1);
                q.add(() -> { for (int k = from; k <= to; k++) slice(k); });
            }
        }

        void slice(int z) {
            for (int dx = -W - 1; dx <= W + 1; dx++) {
                int top = 11 + (int) Math.round(4 * Math.cos(dx / (double) (W + 1) * Math.PI / 2));
                int ax = Math.abs(dx);
                p.set(cx + dx, y, z, ax == 3 || ax == 4 && Math.floorMod(z, 4) == 0 ? th.wallAlt : ax < 3 ? th.floorAlt : p.floor());
                p.set(cx + dx, y - 1, z, th.wall);
                p.set(cx + dx, y + top, z, Math.floorMod(z, 7) == 0 ? th.wallAlt : p.wall());
                p.set(cx + dx, y + top + 1, z, th.wall);
                if (ax == W + 1) for (int h = 1; h <= top; h++) p.set(cx + dx, y + h, z, h == 4 && Math.floorMod(z, 6) == 3 ? th.light : h % 6 == 1 ? th.wallAlt : p.wall());
            }
            if (Math.floorMod(z, 7) == 0) for (int s = -1; s <= 1; s += 2) {
                p.pillar(cx + s * 7, y + 1, y + 12, z, p::wall);
                p.set(cx + s * 7, y + 5, z, th.light);
            }
            if (Math.floorMod(z, 5) == 2) { p.light(cx, y + 6, z, 14); p.light(cx + 8, y + 4, z, 12); p.light(cx - 8, y + 4, z, 12); }
        }

        /** Trennwand mit Toroeffnung, die zu Beginn verschlossen ist. */
        void wall(int z, boolean shut) {
            q.add(() -> {
                for (int dx = -W; dx <= W; dx++) for (int h = 1; h <= 15; h++) {
                    boolean door = Math.abs(dx) <= 3 && h <= 6;
                    boolean frame = !door && Math.abs(dx) <= 4 && h <= 7;
                    if (!door && !l.getBlockState(new BlockPos(cx + dx, y + h, z)).isAir() && !l.getBlockState(new BlockPos(cx + dx, y + h, z)).is(Blocks.LIGHT)) continue;
                    p.set(cx + dx, y + h, z, door ? shut ? Blocks.STAINED_GLASS.pick(DyeColor.RED) : Blocks.AIR : frame ? th.wallAlt : p.wall());
                }
            });
        }
    }

    List<BlockPos> door(int z) {
        List<BlockPos> out = new ArrayList<>();
        for (int h = 1; h <= 6; h++) for (int dx = -3; dx <= 3; dx++) out.add(new BlockPos(cx + dx, y + h, z));
        return out;
    }

    private void open(int z) {
        for (BlockPos b : door(z)) Tasks.later((b.getY() - y) * 3 + r.nextInt(4), () -> {
            if (in.closed) return;
            p.live(b, Blocks.AIR.defaultBlockState());
            l.sendParticles(ParticleTypes.CRIMSON_SPORE, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
        });
        l.playSound(null, new BlockPos(cx, y + 3, z), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2f, 0.6f);
    }

    private void bars(int z, boolean shut) {
        for (BlockPos b : door(z)) p.live(b, (shut ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState());
        l.playSound(null, new BlockPos(cx, y + 3, z), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.6f);
    }

    private boolean free(BlockPos b) { return l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty() && !l.getBlockState(b.below()).isAir(); }

    private void pull(ServerPlayer q, Vec3 v) {
        q.teleportTo(l, v.x, v.y, v.z, Set.of(), 0f, 0f, true);
        q.fallDistance = 0;
    }

    /** Vorhof oder Seelenkammer. */
    final class Shrine extends Part {
        final boolean stone;
        BlockPos pos;
        int charge = -1;
        private int prog;
        Shrine(int z0, boolean stone) { super(z0); this.stone = stone; z1 = z0 + 19; pos = new BlockPos(cx, y + 1, z0 + 10); }
        @Override Vec3 checkpoint() { return new Vec3(cx + 0.5, y + 1, z0 + 4.5); }
        @Override Vec3 home(Entity e) { return null; }
        @Override void build() {
            chunks(W);
            hall(z0, z1);
            wall(z0, !stone);
            if (!stone) q.add(() -> { for (BlockPos b : door(z0)) p.set(b, p.wall()); });
            q.add(() -> {
                if (!stone) { for (int s = -1; s <= 1; s += 2) p.statue(cx + s * 6, y, z0 + 15, 0, -1); return; }
                p.disc(cx, y, pos.getZ(), 5, () -> th.wallAlt);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(pos.offset(dx, 0, dz), Blocks.CRYING_OBSIDIAN);
                p.pillar(cx, y + 2, y + 4, pos.getZ(), () -> Blocks.AMETHYST_BLOCK);
                p.set(pos.above(4), Blocks.SOUL_LANTERN);
            });
        }
        @Override String status() { return stone ? "Seelenstein: " + Math.max(0, charge) : "Vorhof"; }
        @Override void tick(List<ServerPlayer> inside) {
            for (ServerPlayer q : inside) if (q.getZ() > z1 - 1) done = true;
        }
        /** Auch spaeter noch nutzbar, solange Kraft darin ist. */
        void soul(List<ServerPlayer> inside) {
            if (!stone || charge == 0) return;
            if (charge < 0) charge = Math.max(1, (seen + 1) / 2);
            Vec3 c = Special.at(pos);
            if (age % 10 == 0) l.sendParticles(ParticleTypes.SOUL, c.x, c.y + 3.5, c.z, 2, 0.5, 1, 0.5, 0.02);
            if (fallen.isEmpty()) { prog = 0; return; }
            boolean use = false;
            for (ServerPlayer q : inside) {
                if (q.isSpectator() || q.position().distanceToSqr(c.x, c.y, c.z) > 16) continue;
                if (q.isShiftKeyDown()) use = true;
                else if (age % 20 == 0) Msg.actionbar(q, Msg.t("Schleichen: einen Gefallenen zurückholen (" + charge + ")", ChatFormatting.AQUA));
            }
            if (!use) { prog = Math.max(0, prog - 2); return; }
            if (++prog % 4 == 0) Effects.ring(l, c, 3.5 - prog / 20.0, ParticleTypes.SOUL_FIRE_FLAME, 18);
            if (prog % 15 == 0) sound(inside, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.8f, 0.6f + prog / 60f);
            if (prog < 60) return;
            prog = 0;
            for (UUID id : new ArrayList<>(fallen)) if (revive(id, c.add(0, 0, -3.5))) {
                charge--;
                Effects.burst(l, c.add(0, 2, 0), ParticleTypes.TOTEM_OF_UNDYING, 60, 0.6, 0.4);
                sound(inside, SoundEvents.TOTEM_USE, 0.7f, 1.2f);
                if (charge == 0) { p.live(pos.above(4), Blocks.LANTERN.defaultBlockState()); for (int k = 1; k <= 3; k++) p.live(pos.above(k), Blocks.CALCITE.defaultBlockState()); }
                return;
            }
        }
    }

    /** Holt einen Gefallenen zurueck in den laufenden Schlachtzug. */
    boolean revive(UUID id, Vec3 at) {
        ServerPlayer q = l.getServer().getPlayerList().getPlayer(id);
        if (q == null || !q.isAlive() || q.level().dimension() == Instances.DUNGEON || Dungeons.of(q) != null) return false;
        String key = id.toString();
        Integer d = in.gate.deaths.get(key);
        if (d != null && d > 1) in.gate.deaths.put(key, d - 1); else in.gate.deaths.remove(key);
        in.gate.over.remove(key);
        Gates.save();
        fallen.remove(id);
        // Ein rotes Gate laesst sonst niemanden mehr hinein, der Seelenstein schon.
        if (in.kind != Gate.Kind.RED && in.livesLeft(id) > 0) in.join(q);
        if (!in.players.contains(id)) { Instances.enter(q, l, at, 0f); in.players.add(id); }
        pull(q, at);
        q.setHealth(q.getMaxHealth() * 0.5f);
        Msg.title(q, Msg.t("ZURÜCKGEKEHRT", ChatFormatting.AQUA, ChatFormatting.BOLD), Component.empty(), 5, 40, 12);
        return true;
    }

    /** Saal mit mehreren Abschnitten und Wellen. */
    final class Hall extends Part {
        final int k, b;
        int seg, wave;
        private boolean on;
        private Pack pack = new Pack();
        Hall(int z0, int k, int b) { super(z0); this.k = k; this.b = b; z1 = z0 + k * SEG - 1; }
        int end(int s) { return z0 + (s + 1) * SEG - 1; }
        @Override Vec3 checkpoint() { return new Vec3(cx + 0.5, y + 1, z0 + seg * SEG + 2.5); }
        @Override String status() { return "Weg " + (b + 1) + ", Abschnitt " + Math.min(k, seg + 1) + "/" + k + (on ? ", " + pack.alive.size() + " Gegner" : ""); }
        @Override Vec3 home(Entity e) {
            int za = z0 + seg * SEG, zb = end(Math.min(k - 1, seg));
            return Math.abs(e.getX() - cx - 0.5) < W + 0.8 && e.getZ() > za - 1 && e.getZ() < zb + 1 && e.getY() > y - 1 && e.getY() < y + 14 ? null : spot();
        }
        private Vec3 spot() {
            for (int t = 0; t < 25; t++) {
                BlockPos c = new BlockPos(cx + r.nextInt(W * 2 - 3) - W + 2, y + 1, z0 + seg * SEG + 6 + r.nextInt(SEG - 8));
                if (free(c)) return Special.at(c);
            }
            return new Vec3(cx + 0.5, y + 1, z0 + seg * SEG + SEG / 2.0);
        }
        @Override void build() {
            chunks(W);
            hall(z0, z1);
            for (int s = 0; s < k; s++) {
                wall(end(s), true);
                int m = end(s) - SEG / 2;
                boolean left = (s + b) % 2 == 0;
                q.add(() -> {
                    if (left) for (int e = -1; e <= 1; e += 2) p.statue(cx + e * 7, y, m, -e, 0);
                    else for (int dx = -6; dx <= 6; dx += 4) for (int h = 1; h <= 2; h++) p.set(cx + dx, y + h, m, th.wallAlt);
                });
            }
        }
        @Override void tick(List<ServerPlayer> inside) {
            if (!on) {
                for (ServerPlayer q : inside) if (q.getZ() > z0 + seg * SEG + 3) on = true;
                if (!on) return;
                wave = 0;
                pack = new Pack();
                next(inside);
                return;
            }
            // Einschlaege von der Decke in jedem zweiten Abschnitt
            if ((seg + b) % 2 == 1 && age % Math.max(26, 70 - tier() * 4) == 0 && !inside.isEmpty()) Hazard.strike(l, inside.get(r.nextInt(inside.size())), r, 2.4, 2.5 + rank.power, 24);
            if (pack.update() > (wave < waves() ? 2 : 0)) return;
            if (wave < waves()) { next(inside); return; }
            xp(inside, 22, "Abschnitt");
            for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.15f);
            open(end(seg));
            if (++seg >= k) { seg = k - 1; done = true; return; }
            on = false;
        }
        private int waves() { return 2 + (tier() >= 5 ? 1 : 0); }
        private void next(List<ServerPlayer> inside) {
            wave++;
            int n = Math.min(40, few(6 + tier() + b + (players() - 1) * 4));
            for (int i = 0; i < n; i++) pack.add(spawn(mob(), spot(), 0.9 + b * 0.08, 1));
            if (wave == waves()) for (int i = 0; i < 1 + (tier() + b) / 3 + players() / 3; i++) pack.add(spawn(elite(), spot(), 1 + b * 0.08, 1.1));
            sound(inside, SoundEvents.RAID_HORN.value(), 0.7f, 0.8f + wave * 0.1f);
        }
    }

    // ── Arenen ──────────────────────────────────────────────────────────

    final class Arena extends Part {
        final int ra, zc, b;
        final String id;
        private final double extra, scale;
        Duel duel;
        Mech shieldMech, attack;
        private int breaks, attacks;
        private long startAt = -1, nextAttack, mechAt;
        private boolean sealed;
        private final Pack adds = new Pack();

        Arena(int z0, int ra, int b, String id, double extra, double scale) {
            super(z0);
            this.ra = ra;
            this.b = b;
            this.id = Mobs.SPECS.containsKey(id) ? id : th.boss;
            this.extra = extra;
            this.scale = scale;
            zc = z0 + ra + 4;
            z1 = zc + ra + 4;
        }

        Vec3 mid() { return new Vec3(cx + 0.5, y + 1, zc + 0.5); }
        @Override Vec3 checkpoint() { return sealed ? new Vec3(cx + 0.5, y + 1, zc - ra + 4.5) : new Vec3(cx + 0.5, y + 1, z0 + 1.5); }
        @Override Vec3 home(Entity e) {
            double dx = e.getX() - cx - 0.5, dz = e.getZ() - zc - 0.5;
            return dx * dx + dz * dz > (ra + 0.5) * (ra + 0.5) || e.getY() < y - 1 || e.getY() > y + 20 ? mid().add(r.nextInt(11) - 5, 0, r.nextInt(11) - 5) : null;
        }
        @Override String status() { return duel == null ? "Arena " + (b + 1) : (shieldMech != null ? shieldMech.name() : "Boss " + (b + 1) + "/3"); }

        @Override void build() {
            chunks(ra);
            for (int d = -ra; d <= ra; d += 2) {
                int from = d;
                q.add(() -> {
                    for (int dz = from; dz < from + 2 && dz <= ra; dz++) for (int dx = -ra; dx <= ra; dx++) {
                        double dd = Math.sqrt(dx * dx + dz * dz);
                        if (dd > ra + 0.5) continue;
                        p.set(cx + dx, y, zc + dz, ground(dx, dz, dd));
                        p.set(cx + dx, y - 1, zc + dz, th.wall);
                    }
                });
            }
            for (int h = 1; h <= 20; h += 2) {
                int hh = h;
                q.add(() -> { for (int e = 0; e < 2; e++) { int yy = hh + e; p.ring(cx, y + yy, zc, ra + 0.4, ra + 1.7, () -> yy % 7 == 0 ? th.wallAlt : r.nextFloat() < 0.02f ? th.light : p.wall()); } });
            }
            // Kuppel: Ringe nach oben enger
            for (int e = 0; e < 8; e++) {
                int ee = e;
                q.add(() -> { double o1 = ra + 1.7 - ee * (ra / 8.0), i1 = Math.max(0, o1 - ra / 8.0 - 1.6); p.ring(cx, y + 21 + ee, zc, i1, o1, () -> r.nextFloat() < 0.05f ? th.light : ee % 2 == 0 ? th.wall : th.wallAlt); if (ee == 7) p.disc(cx, y + 28, zc, ra / 8.0 + 2, () -> th.light); });
            }
            q.add(() -> {
                int n = 10 + b * 2;
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * (i + 0.5) / n;
                    int x = cx + (int) Math.round(Math.cos(a) * (ra - 2)), z = zc + (int) Math.round(Math.sin(a) * (ra - 2));
                    if (Math.abs(x - cx) < 5) continue;
                    for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) p.pillar(x + dx, y + 1, y + 13 + b * 2, z + dz, p::wall);
                    p.set(x, y + 4, z, th.light);
                    p.set(x + 1, y + 9, z + 1, th.light);
                }
            });
            q.add(() -> {
                for (int dx = -ra + 4; dx < ra; dx += 7) for (int dz = -ra + 4; dz < ra; dz += 7) if (dx * dx + dz * dz < (ra - 2) * (ra - 2)) { p.light(cx + dx, y + 8, zc + dz, 14); p.light(cx + dx, y + 16, zc + dz, 13); }
            });
            // Torgaenge
            q.add(() -> { for (int z = z0; z <= zc - ra + 1; z++) gatehouse(z); });
            q.add(() -> { for (int z = zc + ra - 1; z <= z1; z++) gatehouse(z); for (BlockPos d : door(z1 - 1)) p.set(d, b == 2 ? p.wall() : Blocks.STAINED_GLASS.pick(DyeColor.RED)); });
            q.add(() -> {
                if (b == 1) for (int s = -1; s <= 1; s += 2) { BlockPos c = pylon(s); p.disc(c.getX(), y, c.getZ(), 3, () -> th.floorAlt); p.pillar(c.getX(), y + 1, y + 4, c.getZ(), () -> th.wallAlt); p.set(c.above(4), s < 0 ? Blocks.SEA_LANTERN : Blocks.SHROOMLIGHT); }
                if (b == 2) {
                    p.disc(cx, y, zc, 4, () -> th.wallAlt);
                    p.set(cx, y, zc, Blocks.GOLD_BLOCK);
                    for (int i = 0; i < 4; i++) { BlockPos c = pedestal(i); p.disc(c.getX(), y, c.getZ(), 2, () -> th.floorAlt); p.set(c, th.wallAlt); p.set(c.above(), th.light); }
                    for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) p.statue(cx + s * (ra - 9), y, zc + e * 12, -s, 0);
                }
            });
            for (int i = 0; i < 10; i++) {
                double a = r.nextDouble() * 6.28, d = r.nextDouble() * (ra - 6);
                q.add(() -> debris(new Vec3(cx + Math.cos(a) * d, y + 16 + r.nextInt(8), zc + Math.sin(a) * d), r.nextBoolean() ? th.wallAlt : th.light, 0.8f + r.nextFloat() * 2));
            }
        }

        private Block ground(int dx, int dz, double d) {
            if (b == 0) return Math.abs(d - 9) < 0.7 || Math.abs(d - 17) < 0.7 ? th.wallAlt : Math.abs(dx) <= 1 || Math.abs(dz) <= 1 ? th.floorAlt : p.floor();
            if (b == 1) return dx == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : dx < 0 ? Math.floorMod(dx + dz, 6) == 0 ? th.wallAlt : p.floor() : Math.floorMod(dx - dz, 6) == 0 ? th.floorAlt : p.floor();
            int ray = Math.floorMod((int) Math.floor(Math.atan2(dz, dx) / (Math.PI / 12)), 2);
            return Math.abs(d % 11 - 5.5) < 0.6 ? th.wallAlt : ray == 0 ? th.floorAlt : p.floor();
        }

        private void gatehouse(int z) {
            for (int dx = -4; dx <= 4; dx++) {
                p.set(cx + dx, y, z, th.floorAlt);
                p.set(cx + dx, y - 1, z, th.wall);
                for (int h = 1; h <= 8; h++) p.set(cx + dx, y + h, z, Math.abs(dx) == 4 || h >= 7 ? th.wallAlt : Blocks.AIR);
            }
            if (z % 3 == 0) p.light(cx, y + 5, z, 12);
        }

        BlockPos pylon(int s) { return new BlockPos(cx + s * (ra - 7), y + 1, zc); }
        BlockPos pedestal(int i) { double a = Math.PI / 4 + Math.PI / 2 * i; return new BlockPos(cx + (int) Math.round(Math.cos(a) * (ra - 6)), y + 1, zc + (int) Math.round(Math.sin(a) * (ra - 6))); }
        boolean inside(ServerPlayer q) { double dx = q.getX() - cx - 0.5, dz = q.getZ() - zc - 0.5; return dx * dx + dz * dz < (ra + 0.4) * (ra + 0.4); }
        Vec3 random(double part) {
            for (int t = 0; t < 30; t++) {
                double a = r.nextDouble() * Math.PI * 2, d = 4 + r.nextDouble() * (ra * part - 4);
                BlockPos c = new BlockPos(cx + (int) Math.round(Math.cos(a) * d), y + 1, zc + (int) Math.round(Math.sin(a) * d));
                if (free(c)) return Special.at(c);
            }
            return mid().add(6, 0, 0);
        }

        @Override void tick(List<ServerPlayer> inside) {
            if (!sealed) {
                boolean go = false;
                for (ServerPlayer q : inside) if (q.position().distanceToSqr(mid()) < (ra - 5) * (ra - 5)) go = true;
                if (!go) return;
                sealed = true;
                bars(z0 + 1, true);
                for (ServerPlayer q : inside) if (!inside(q)) pull(q, checkpoint());
                title(inside, "BOSS " + Msg.roman(b + 1), ChatFormatting.DARK_RED, Mobs.SPECS.get(id).name);
                sound(inside, SoundEvents.WITHER_SPAWN, 0.9f, 0.6f + b * 0.1f);
                startAt = Tasks.tick + 60;
                return;
            }
            if (age % 10 == 0) for (ServerPlayer q : inside) if (!inside(q) && !q.isSpectator()) pull(q, checkpoint());
            if (duel == null) {
                if (Tasks.tick < startAt) return;
                duel = new Duel(Raid.this, id, extra, scale, mid(), ra, 18);
                duel.spawn();
                armor(inside);
                nextAttack = Tasks.tick + 260;
                if (!Mobs.SPECS.get(id).boss) barEv = new ServerBossEvent(UUID.randomUUID(), Msg.t(Mobs.SPECS.get(id).name, ChatFormatting.DARK_RED), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
                return;
            }
            adds.update();
            if (duel.tick()) { win(inside); return; }
            if (barEv != null) { for (ServerPlayer q : inside) barEv.addPlayer(q); barEv.setProgress(Math.max(0, Math.min(1, duel.frac()))); }
            Hazard.arena(l, mid(), ra - 2, Math.min(8, tier() + b), rank.power, duel.frac(), inside, r, age);
            if (shieldMech != null) {
                if (Tasks.tick - mechAt > 300 && age % 100 == 0) for (ServerPlayer q : inside) share(q, 0.04 + tier() * 0.004);
                if (shieldMech.tick(inside)) {
                    shieldMech.end();
                    shieldMech = null;
                    duel.shield(false);
                    nextAttack = Math.max(nextAttack, Tasks.tick + 100);
                    sound(inside, SoundEvents.SHIELD_BREAK.value(), 1f, 0.6f);
                    Mob m = duel.mob();
                    if (m != null) Effects.burst(l, m.position().add(0, 1.5, 0), ParticleTypes.TOTEM_OF_UNDYING, 50, 1, 0.4);
                }
                return;
            }
            if (attack == null) {
                if (duel.frac() < (breaks == 0 ? 0.66 : 0.33) && breaks < 2) {
                    breaks++;
                    armor(inside);
                    for (int i = 0; i < 2 + tier() / 2 + (players() - 1); i++) adds.add(spawn(mob(), random(0.8), 0.8, 1));
                    return;
                }
                if (Tasks.tick < nextAttack) return;
                attack = b == 0 || b == 2 && attacks % 2 == 0 ? new Dome(this) : new Soak(this);
                attacks++;
                attack.start(inside);
            } else if (attack.tick(inside)) {
                attack.end();
                attack = null;
                nextAttack = Tasks.tick + Math.max(150, 420 - tier() * 26);
            }
        }

        private void armor(List<ServerPlayer> inside) {
            mechAt = Tasks.tick;
            duel.shield(true);
            shieldMech = b == 0 ? new Places(this) : b == 1 ? new Sides(this) : new Loads(this);
            shieldMech.start(inside);
            sound(inside, SoundEvents.BEACON_POWER_SELECT, 1f, 0.5f);
        }

        private void win(List<ServerPlayer> inside) {
            if (shieldMech != null) shieldMech.end();
            if (attack != null) attack.end();
            shieldMech = attack = null;
            if (barEv != null) { barEv.removeAllPlayers(); barEv = null; }
            for (UUID u : adds.alive) if (l.getEntity(u) instanceof Mob m) m.discard();
            adds.alive.clear();
            bosses++;
            xp(inside, 90 + 30 * b, "Boss");
            for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.5f);
            sound(inside, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            if (b < 2) {
                chest(new BlockPos(cx - 3, y + 1, zc), 0);
                chest(new BlockPos(cx + 3, y + 1, zc), 0);
                bars(z0 + 1, false);
                done = true;
                return;
            }
            won = true;
            int n = 4 + tier() / 2;
            for (int i = 0; i < n; i++) { double a = Math.PI * 2 * i / n; chest(new BlockPos(cx + (int) Math.round(Math.cos(a) * 8), y + 1, zc + (int) Math.round(Math.sin(a) * 8)), 0); }
            in.finish(new BlockPos(cx, y + 1, zc - 14));
        }
    }

    /** Schaden als Anteil der Lebenspunkte. */
    private void share(ServerPlayer q, double f) { q.hurtServer(l, l.damageSources().magic(), (float) (q.getMaxHealth() * f)); }
    private static List<ServerPlayer> alive(List<ServerPlayer> ps, Arena a) { List<ServerPlayer> out = new ArrayList<>(); for (ServerPlayer q : ps) if (!q.isSpectator() && a.inside(q)) out.add(q); return out; }
    private static boolean near(ServerPlayer q, Vec3 c, double d) { double dx = q.getX() - c.x, dz = q.getZ() - c.z; return dx * dx + dz * dz < d * d && Math.abs(q.getY() - c.y) < 4; }

    // ── Gruppenaufgaben ─────────────────────────────────────────────────

    abstract class Mech {
        final Arena a;
        long t0 = Tasks.tick;
        Mech(Arena a) { this.a = a; }
        abstract String name();
        abstract void start(List<ServerPlayer> ps);
        /** Liefert true, wenn die Aufgabe vorbei ist. */
        abstract boolean tick(List<ServerPlayer> ps);
        void end() {}
        long t() { return Tasks.tick - t0; }

        /** Punkte mit Abstand zueinander. */
        List<Vec3> spread(int n, double dist) {
            List<Vec3> out = new ArrayList<>();
            for (int t = 0; t < 300 && out.size() < n; t++) {
                Vec3 v = a.random(0.8);
                boolean ok = true;
                for (Vec3 w : out) if (w.distanceTo(v) < dist - t / 30.0) ok = false;
                if (ok) out.add(v);
            }
            while (out.size() < n) out.add(a.random(0.8));
            return out;
        }
    }

    /** Verteilte Plaetze: alle Kreise muessen gefuellt werden, jeder Spieler fuellt einen. */
    final class Places extends Mech {
        final List<Vec3> spots = new ArrayList<>();
        final List<Double> fill = new ArrayList<>();
        Places(Arena a) { super(a); }
        @Override String name() { return "Verteilt euch"; }
        @Override void start(List<ServerPlayer> ps) {
            int n = Math.max(2, Math.min(8, alive(ps, a).size()));
            for (Vec3 v : spread(n, 12)) { spots.add(v); fill.add(0.0); }
            title(ps, "", ChatFormatting.WHITE, "Verteilt euch");
        }
        @Override boolean tick(List<ServerPlayer> ps) {
            List<ServerPlayer> al = alive(ps, a);
            boolean all = true;
            Set<UUID> used = new java.util.HashSet<>();
            for (int i = 0; i < spots.size(); i++) {
                boolean on = false;
                for (ServerPlayer q : al) if (!on && near(q, spots.get(i), 2.4) && used.add(q.getUUID())) on = true;
                double f = fill.get(i);
                // Sind genug Leute da, muessen die Kreise wirklich gleichzeitig besetzt sein.
                f = on ? f + 0.025 : al.size() >= spots.size() ? f - 0.02 : f;
                fill.set(i, Math.max(0, Math.min(1, f)));
                if (f < 1) all = false;
                if (age % 4 == 0) {
                    Effects.ring(l, spots.get(i), 2.4, on ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME, 22);
                    beam(spots.get(i), Effects.dust(fill.get(i) >= 1 ? 0x50ff50 : 0xffb030, 1.5f), 1 + fill.get(i) * 6);
                }
            }
            return all;
        }
    }

    /** Getrennte Seiten: eine Wand teilt den Platz, beide Pfeiler muessen zugleich geladen sein. */
    final class Sides extends Mech {
        private final Map<BlockPos, BlockState> wall = new HashMap<>();
        final double[] load = new double[2];
        Sides(Arena a) { super(a); }
        @Override String name() { return "Getrennte Seiten"; }
        @Override void start(List<ServerPlayer> ps) {
            for (int dz = -a.ra + 6; dz <= a.ra - 6; dz++) for (int h = 1; h <= 4; h++) {
                BlockPos b = new BlockPos(cx, y + h, a.zc + dz);
                BlockState s = l.getBlockState(b);
                if (!s.isAir() && !s.is(Blocks.LIGHT)) continue;
                boolean close = false;
                for (ServerPlayer q : ps) if (q.distanceToSqr(Vec3.atCenterOf(b)) < 4) close = true;
                if (close) continue;
                wall.put(b, s);
                p.live(b, Blocks.STAINED_GLASS.pick(h % 2 == 0 ? DyeColor.PURPLE : DyeColor.MAGENTA).defaultBlockState());
            }
            title(ps, "", ChatFormatting.WHITE, "Getrennte Seiten");
            l.playSound(null, BlockPos.containing(a.mid()), SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 2f, 0.6f);
        }
        @Override boolean tick(List<ServerPlayer> ps) {
            List<ServerPlayer> al = alive(ps, a);
            boolean solo = al.size() < 2;
            for (int s = 0; s < 2; s++) {
                Vec3 c = Special.at(a.pylon(s == 0 ? -1 : 1));
                boolean on = false;
                for (ServerPlayer q : al) if (near(q, c, 3.2)) on = true;
                load[s] = Math.max(0, Math.min(1, load[s] + (on ? 0.025 : solo ? -0.0017 : -0.02)));
                if (age % 4 == 0) { Effects.ring(l, c, 3.2, on ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SOUL_FIRE_FLAME, 24); beam(c, Effects.dust(s == 0 ? 0x50c0ff : 0xffa040, 1.6f), load[s] * 10); }
                if (on && age % 10 == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1f, 0.6f + (float) load[s]);
            }
            double need = solo ? 0.4 : 0.95;
            return load[0] >= need && load[1] >= need;
        }
        @Override void end() { wall.forEach((b, s) -> p.live(b, s)); wall.clear(); }
    }

    /** Last tragen: Glutsteine vom Rand zum Altar in der Mitte bringen. */
    final class Loads extends Mech {
        final List<BlockPos> from = new ArrayList<>();
        final List<Gem> gems = new ArrayList<>();
        final Map<UUID, Integer> carry = new HashMap<>();
        private final Map<UUID, Long> since = new HashMap<>();
        int left;
        Loads(Arena a) { super(a); }
        @Override String name() { return "Tragt die Glut, noch " + left; }
        @Override void start(List<ServerPlayer> ps) {
            int n = alive(ps, a).size() <= 1 ? 2 : alive(ps, a).size() <= 3 ? 3 : 4, off = r.nextInt(4);
            for (int i = 0; i < n; i++) { from.add(a.pedestal((i + off) % 4)); gems.add(null); }
            left = n;
            for (int i = 0; i < n; i++) put(i);
            title(ps, "", ChatFormatting.WHITE, "Tragt die Glut");
        }
        private void put(int i) { gems.set(i, new Gem(Special.at(from.get(i)).add(0, 2.6, 0), Items.MAGMA_CREAM, 0xff7020)); }
        @Override boolean tick(List<ServerPlayer> ps) {
            List<ServerPlayer> al = alive(ps, a);
            carry.keySet().removeIf(id -> {
                for (ServerPlayer q : al) if (q.getUUID().equals(id)) return false;
                put(carry.get(id));
                since.remove(id);
                return true;
            });
            for (int i = 0; i < gems.size(); i++) {
                Gem g = gems.get(i);
                if (g == null) continue;
                g.tick();
                for (ServerPlayer q : al) {
                    if (carry.containsKey(q.getUUID()) || !near(q, Special.at(from.get(i)), 2.4)) continue;
                    g.take();
                    gems.set(i, null);
                    carry.put(q.getUUID(), i);
                    since.put(q.getUUID(), Tasks.tick);
                    Msg.privateSound(q, SoundEvents.FIRECHARGE_USE, 1f, 0.8f);
                    break;
                }
            }
            // Uebergabe: schleichen neben jemandem ohne Last
            for (ServerPlayer q : al) if (carry.containsKey(q.getUUID()) && q.isShiftKeyDown()) for (ServerPlayer v : al) {
                if (v == q || carry.containsKey(v.getUUID()) || v.distanceToSqr(q) > 9) continue;
                carry.put(v.getUUID(), carry.remove(q.getUUID()));
                since.remove(q.getUUID());
                since.put(v.getUUID(), Tasks.tick);
                Msg.privateSound(v, SoundEvents.FIRECHARGE_USE, 1f, 1f);
                break;
            }
            int limit = al.size() <= 1 ? 500 : 300;
            for (ServerPlayer q : al) {
                Integer i = carry.get(q.getUUID());
                if (i == null) continue;
                long t = Tasks.tick - since.get(q.getUUID());
                if (age % 3 == 0) l.sendParticles(ParticleTypes.FLAME, q.getX(), q.getY() + 2.5, q.getZ(), 5, 0.25, 0.25, 0.25, 0.01);
                if (age % 10 == 0) q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, false, false));
                if (t % 20 == 10) share(q, 0.02 + t / 12000.0);
                if (near(q, a.mid(), 3.6)) {
                    carry.remove(q.getUUID());
                    left--;
                    sound(ps, SoundEvents.BEACON_ACTIVATE, 1f, 0.8f);
                    Effects.burst(l, a.mid().add(0, 1, 0), ParticleTypes.LAVA, 40, 1, 0);
                } else if (t > limit) {
                    carry.remove(q.getUUID());
                    put(i);
                    Msg.privateSound(q, SoundEvents.FIRE_EXTINGUISH, 1f, 0.8f);
                }
            }
            if (age % 6 == 0) Effects.ring(l, a.mid(), 3.6, ParticleTypes.FLAME, 26);
            return left <= 0;
        }
        @Override void end() { for (Gem g : gems) if (g != null) g.take(); }
    }

    /** Gemeinsame Schilde: eine Kuppel haelt nur, wenn genug darin stehen. */
    final class Dome extends Mech {
        List<Vec3> spots;
        int need;
        final int time = Math.max(80, 130 - tier() * 5);
        Dome(Arena a) { super(a); }
        @Override String name() { return "Gemeinsame Schilde"; }
        @Override void start(List<ServerPlayer> ps) {
            int n = Math.max(1, alive(ps, a).size()), k = (n + 2) / 3;
            spots = spread(k, 14);
            need = n / k;
            sound(ps, SoundEvents.WARDEN_SONIC_CHARGE, 1f, 0.6f);
            title(ps, "", ChatFormatting.WHITE, need > 1 ? "Unter die Kuppel, zu " + need : "Unter die Kuppel");
        }
        @Override boolean tick(List<ServerPlayer> ps) {
            List<ServerPlayer> al = alive(ps, a);
            // Wer faellt, darf den Rest nicht mitreissen.
            int want = Math.min(need, Math.max(1, al.size() / spots.size()));
            List<Boolean> on = new ArrayList<>();
            for (Vec3 c : spots) {
                int k = 0;
                for (ServerPlayer q : al) if (near(q, c, 4)) k++;
                on.add(k >= want);
                if (age % 4 == 0) for (int h = 0; h < 4; h++) Effects.ring(l, c.add(0, h, 0), Math.sqrt(16 - h * h), k >= want ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.WAX_ON, 20 - h * 3);
            }
            if (t() % 20 == 0) sound(ps, SoundEvents.NOTE_BLOCK_HAT.value(), 1f, 0.6f + t() / (float) time);
            if (t() < time) return false;
            Effects.ring(l, a.mid(), a.ra * 0.5, ParticleTypes.SONIC_BOOM, 20);
            sound(ps, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.8f);
            for (ServerPlayer q : al) {
                boolean safe = false;
                for (int i = 0; i < spots.size(); i++) if (on.get(i) && near(q, spots.get(i), 4.2)) safe = true;
                if (!safe) share(q, Math.min(0.8, 0.45 + tier() * 0.04));
            }
            return true;
        }
    }

    /** Einschlaege, die jemand abfangen muss, sonst trifft es alle. */
    final class Soak extends Mech {
        List<Vec3> spots;
        final int time = Math.max(70, 120 - tier() * 5);
        Soak(Arena a) { super(a); }
        @Override String name() { return "Fangt die Einschläge"; }
        @Override void start(List<ServerPlayer> ps) {
            spots = spread(Math.max(1, Math.min(8, alive(ps, a).size())), 8);
            sound(ps, SoundEvents.WITHER_SHOOT, 0.8f, 0.5f);
            title(ps, "", ChatFormatting.WHITE, "Fangt die Einschläge");
        }
        @Override boolean tick(List<ServerPlayer> ps) {
            List<ServerPlayer> al = alive(ps, a);
            if (age % 4 == 0) for (Vec3 c : spots) {
                boolean on = false;
                for (ServerPlayer q : al) if (near(q, c, 2.6)) on = true;
                Effects.ring(l, c, 2.6, on ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME, 22);
                double h = 14.0 * (1 - t() / (double) time);
                l.sendParticles(ParticleTypes.LAVA, c.x, c.y + h, c.z, 4, 0.3, 0.3, 0.3, 0);
            }
            if (t() < time) return false;
            int miss = 0;
            for (Vec3 c : spots) {
                Effects.burst(l, c.add(0, 0.5, 0), ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
                boolean on = false;
                for (ServerPlayer q : al) if (near(q, c, 2.6)) { on = true; share(q, 0.06); }
                if (!on) miss++;
            }
            l.playSound(null, BlockPos.containing(a.mid()), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.7f);
            if (miss > 0) for (ServerPlayer q : al) share(q, Math.min(0.75, (0.22 + tier() * 0.02) * Math.min(3, miss)));
            return true;
        }
    }

    // ── Rahmen ──────────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        for (Part q : parts) q.build();
        for (int i = 0; i < 2; i++) { jobs.addAll(parts.get(i).q); parts.get(i).q.clear(); }
    }

    Part part() { return parts.get(Math.min(cur, parts.size() - 1)); }
    @Override Vec3 start() { return part().checkpoint(); }
    @Override int minutes() { return 40 + tier() * 4; }
    @Override int span() { return Math.max(140, parts.get(parts.size() - 1).z1 - o.getZ() + 20); }
    @Override int emptySeconds() { return 150; }
    @Override boolean fallen(ServerPlayer q) { return !q.isSpectator() && q.getY() < y - 8; }
    @Override Vec3 back(ServerPlayer q) { return part().checkpoint(); }
    @Override boolean deadlyFall() { return false; }
    @Override Vec3 stray(Entity e) { return part().home(e); }
    @Override String info() { return "Bosse " + bosses + "/3, " + part().status(); }
    @Override
    List<String> lines(ServerPlayer q) {
        List<String> out = new ArrayList<>();
        out.add("Bosse " + bosses + "/3");
        out.add(part().status());
        if (!fallen.isEmpty()) out.add("Gefallen: " + fallen.size());
        return out;
    }
    @Override void onJoin(ServerPlayer q) { fallen.remove(q.getUUID()); seen = Math.max(seen, players()); }
    @Override
    void onFall(ServerPlayer q) {
        fallen.add(q.getUUID());
        if (!in.players.isEmpty()) Tasks.later(60, () -> { if (!in.closed && fallen.contains(q.getUUID())) Msg.sys(q, Msg.t("Ein Seelenstein kann dich zurückholen.", ChatFormatting.AQUA)); });
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (won) return;
        seen = Math.max(seen, players());
        // Weiterbauen: der laufende Teil und die beiden danach
        for (int i = 0; i <= Math.min(cur + 2, parts.size() - 1); i++) {
            Deque<Runnable> q = parts.get(i).q;
            if (q.isEmpty()) continue;
            q.poll().run();
            break;
        }
        for (Part s : parts) if (s instanceof Shrine h && parts.indexOf(s) <= cur) h.soul(inside);
        Part c = part();
        if (!c.done) c.tick(inside);
        if (!c.done || cur + 1 >= parts.size() || !parts.get(cur + 1).q.isEmpty()) return;
        // Das Tor einer Arena geht erst auf, wenn dahinter alles steht
        if (c instanceof Arena a) {
            if (cur + 2 < parts.size() && !parts.get(cur + 2).q.isEmpty()) return;
            open(a.z1 - 1);
        }
        cur++;
    }

    @Override void close() { if (barEv != null) barEv.removeAllPlayers(); Duel.sweep(this); }
}
