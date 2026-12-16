package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tempel der Gebote: eine Halle voller Riesenstatuen. Erst "Stille" (nur
 * bewegen, wenn die Augen gruen sind), dann "Gehorsam" (Befehle befolgen),
 * dann erwachen die Statuen, zuletzt der Herr des Throns.
 */
final class Temple extends Special {
    private static final int W = 17, L = 78, H = 22;
    private final int cx, z0, y;
    private final List<BlockPos> eyes = new ArrayList<>();
    private final List<BlockPos> feet = new ArrayList<>();
    private int phase; // 0 Stille, 1 Gehorsam, 2 Erwachen, 3 Boss, 4 fertig
    private boolean red, warn;
    private long switchAt;
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Long> grace = new HashMap<>();
    private int round, order = -1, rounds;
    private long orderAt;
    private Pack pack;
    private int waves;
    private UUID boss;
    private long gone = -1;

    Temple(Instance in) {
        super(in);
        cx = o.getX() + 40;
        z0 = o.getZ() + 10;
        y = o.getY();
        rounds = 7 + tier();
    }

    private int altarZ() { return z0 + L - 16; }

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int z = 0; z <= L; z += 3) {
            int zz = z;
            jobs.add(() -> {
                for (int dz = zz; dz < zz + 3 && dz <= L; dz++) {
                    for (int dx = -W; dx <= W; dx++) {
                        boolean edge = Math.abs(dx) == W || dz == 0 || dz == L;
                        boolean carpet = Math.abs(dx) <= 2;
                        p.set(cx + dx, y, z0 + dz, carpet ? (Math.abs(dx) == 2 ? th.wallAlt : th.floorAlt) : p.floor());
                        if (edge) for (int h = 1; h < H; h++) p.set(cx + dx, y + h, z0 + dz, h % 7 == 0 ? th.wallAlt : p.wall());
                        // Gewoelbe
                        int vault = H + (int) Math.round(6 * Math.cos(dx / (double) W * Math.PI / 2));
                        p.set(cx + dx, y + vault, z0 + dz, (dz % 8 == 0) ? th.wallAlt : th.wall);
                        if (edge) for (int h = H; h < vault; h++) p.set(cx + dx, y + h, z0 + dz, th.wall);
                    }
                    if (dz % 6 == 3) { p.light(cx, y + 7, z0 + dz, 14); p.light(cx - 9, y + 5, z0 + dz, 12); p.light(cx + 9, y + 5, z0 + dz, 12); }
                }
            });
        }
        for (int k = 0; k < 7; k++) {
            int kk = k;
            jobs.add(() -> {
                int z = z0 + 8 + kk * 8;
                statue(cx - 13, z, 1);
                statue(cx + 13, z, -1);
            });
        }
        jobs.add(() -> {
            // Altar und Thron
            for (int s = 0; s < 4; s++) for (int dx = -8 + s; dx <= 8 - s; dx++) for (int dz = s; dz <= 12; dz++) p.set(cx + dx, y + s, altarZ() + 2 + dz, s % 2 == 0 ? th.wallAlt : th.floorAlt);
            int tz = altarZ() + 12;
            for (int dx = -4; dx <= 4; dx++) for (int h = 4; h <= 16; h++) if (Math.abs(dx) >= 3 || h >= 14 || h <= 6) p.set(cx + dx, y + h, tz + 1, p.wall());
            for (BlockPos e : p.statue(cx, y + 4, tz - 1, 0, -1)) eyes.add(e);
            p.set(cx, y, altarZ(), Blocks.GOLD_BLOCK);
            for (int[] q : new int[][]{{-5, 0}, {5, 0}}) { p.pillar(cx + q[0], y + 1, y + 5, altarZ() + q[1], () -> th.wallAlt); p.set(cx + q[0], y + 6, altarZ() + q[1], th.light); }
        });
    }

    private void statue(int x, int z, int face) {
        for (BlockPos e : p.statue(x, y, z, face, 0)) eyes.add(e);
        feet.add(new BlockPos(x + face * 3, y + 1, z));
    }

    private void eyeColor(boolean isRed) {
        Block b = isRed ? Blocks.REDSTONE_BLOCK : Blocks.VERDANT_FROGLIGHT;
        for (BlockPos e : eyes) p.live(e, b.defaultBlockState());
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, z0 + 3.5); }
    @Override int minutes() { return 9 + tier(); }
    @Override String info() { return switch (phase) { case 0 -> "Gebot der Stille"; case 1 -> "Gebot des Gehorsams " + round + "/" + rounds; case 2 -> "Die Statuen sind erwacht"; default -> "Der Herr des Throns"; }; }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 8; }
    @Override void onJoin(ServerPlayer q) { grace.put(q.getUUID(), Tasks.tick + 60); }

    private void smite(ServerPlayer q, String why) {
        Vec3 at = q.position();
        Effects.line(l, at.add(0, 14, 0), at.add(0, 1, 0), ParticleTypes.END_ROD, 0.3);
        Effects.burst(l, at.add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 30, 0.4, 0.2);
        l.playSound(null, q.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.8f, 1.4f);
        hurt(q, 3 + rank.power * 1.2);
        Msg.actionbar(q, Msg.t(why, ChatFormatting.RED, ChatFormatting.BOLD));
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (age == 1) eyeColor(false);
        switch (phase) {
            case 0 -> silence(inside);
            case 1 -> obey(inside);
            case 2 -> awake(inside);
            case 3 -> bossTick(inside);
            default -> {}
        }
    }

    // ── Gebot der Stille ────────────────────────────────────────────────

    private void silence(List<ServerPlayer> inside) {
        if (switchAt == 0) {
            switchAt = Tasks.tick + 120;
            title(inside, "ERSTES GEBOT", ChatFormatting.GOLD, "");
            for (ServerPlayer q : inside) grace.put(q.getUUID(), Tasks.tick + 60);
        }
        if (Tasks.tick >= switchAt) {
            if (!red && !warn) {
                warn = true;
                switchAt = Tasks.tick + Math.max(10, 22 - tier());
                sound(inside, SoundEvents.BELL_BLOCK, 1f, 0.6f);
                bar(inside, Msg.t("Die Augen erwachen ...", ChatFormatting.YELLOW));
            } else if (!red) {
                warn = false;
                red = true;
                eyeColor(true);
                for (ServerPlayer q : inside) last.put(q.getUUID(), q.position());
                sound(inside, SoundEvents.ELDER_GUARDIAN_CURSE, 0.5f, 1.4f);
                
                switchAt = Tasks.tick + 35 + r.nextInt(30) + tier() * 2;
            } else {
                red = false;
                eyeColor(false);
                sound(inside, SoundEvents.BELL_RESONATE, 0.8f, 1.4f);
                
                switchAt = Tasks.tick + 50 + r.nextInt(50);
            }
        }
        if (red) for (ServerPlayer q : inside) {
            Vec3 was = last.put(q.getUUID(), q.position());
            if (was == null || grace.getOrDefault(q.getUUID(), 0L) > Tasks.tick) continue;
            double dx = q.getX() - was.x, dz = q.getZ() - was.z;
            if (dx * dx + dz * dz > 0.0036 && q.hurtTime == 0) {
                smite(q, "Du hast dich bewegt.");
                grace.put(q.getUUID(), Tasks.tick + 24);
            }
        }
        boolean all = !inside.isEmpty(), any = false;
        for (ServerPlayer q : inside) { if (q.getZ() >= altarZ() - 4) any = true; else all = false; }
        if (all || any && age % 20 == 0 && inside.stream().filter(q -> q.getZ() >= altarZ() - 4).count() * 2 > inside.size()) {
            red = false;
            eyeColor(false);
            xp(inside, 40, "Gebot der Stille");
            for (ServerPlayer q : inside) if (q.getZ() < altarZ() - 4) q.teleportTo(l, cx + 0.5, y + 1, altarZ() - 3.5, java.util.Set.of(), 0f, 0f, true);
            phase = 1;
            orderAt = Tasks.tick + 100;
            title(inside, "ZWEITES GEBOT", ChatFormatting.GOLD, "");
            sound(inside, SoundEvents.BELL_BLOCK, 1.5f, 0.5f);
        }
    }

    // ── Gebot des Gehorsams ─────────────────────────────────────────────

    private static final String[] ORD = {"VERNEIGE DICH", "STEH AUFRECHT", "SIEH ZUM HIMMEL", "SIEH ZU BODEN", "SPRING"};
    private static final String[] HOW = {"schleichen", "nicht schleichen", "nach oben schauen", "nach unten schauen", "springen"};
    private final java.util.Set<UUID> jumped = new java.util.HashSet<>();

    private void obey(List<ServerPlayer> inside) {
        if (order < 0) {
            if (Tasks.tick < orderAt) return;
            if (round >= rounds) {
                phase = 2;
                xp(inside, 40, "Gebot des Gehorsams");
                title(inside, "DRITTES GEBOT", ChatFormatting.DARK_RED, "");
                sound(inside, SoundEvents.WARDEN_EMERGE, 1f, 0.7f);
                eyeColor(true);
                pack = null;
                orderAt = Tasks.tick + 70;
                return;
            }
            round++;
            order = r.nextInt(ORD.length);
            jumped.clear();
            int time = Math.max(18, 48 - tier() * 3 - round);
            orderAt = Tasks.tick + time;
            for (ServerPlayer q : inside) Msg.title(q, Msg.t(ORD[order], ChatFormatting.YELLOW, ChatFormatting.BOLD), Component.empty(), 0, time, 4);
            sound(inside, SoundEvents.BELL_BLOCK, 1.2f, 0.7f + order * 0.1f);
            return;
        }
        for (ServerPlayer q : inside) if (q.getDeltaMovement().y > 0.2 || !q.onGround() && q.getY() > y + 1.3) jumped.add(q.getUUID());
        if (Tasks.tick < orderAt) return;
        int bad = 0;
        for (ServerPlayer q : inside) {
            boolean ok = switch (order) {
                case 0 -> q.isShiftKeyDown();
                case 1 -> !q.isShiftKeyDown();
                case 2 -> q.getXRot() < -45;
                case 3 -> q.getXRot() > 45;
                default -> jumped.contains(q.getUUID());
            };
            if (ok) { Effects.burst(l, q.position().add(0, 1, 0), ParticleTypes.HAPPY_VILLAGER, 10, 0.4, 0); Msg.actionbar(q, Msg.t("Der Tempel ist zufrieden.", ChatFormatting.GREEN)); }
            else { bad++; smite(q, "Ungehorsam!"); }
        }
        if (bad > 0 && bad == inside.size()) round--; // alle falsch: Runde zaehlt nicht
        order = -1;
        orderAt = Tasks.tick + 34;
    }

    // ── Die Statuen erwachen ────────────────────────────────────────────

    private void awake(List<ServerPlayer> inside) {
        if (Tasks.tick < orderAt) return;
        if (pack == null || pack.done() && waves < 3 + tier() / 3) {
            pack = new Pack();
            waves++;
            int n = 6 + tier() + (players() - 1) * 3;
            for (int i = 0; i < n; i++) {
                BlockPos f = feet.get(r.nextInt(feet.size()));
                Effects.burst(l, Special.at(f).add(0, 2, 0), ParticleTypes.EXPLOSION, 3, 0.6, 0);
                pack.add(spawn(i % 3 == 0 ? elite() : mob(), Special.at(f), 0.9, i % 3 == 0 ? 1.15 : 1));
            }
            if (waves == 1) pack.add(spawn("gate_guardian", new Vec3(cx + 0.5, y + 1, altarZ() - 8), 0.8, 1));
            bar(inside, Msg.t("Die Wächter steigen herab.", ChatFormatting.RED, ChatFormatting.BOLD));
            sound(inside, SoundEvents.IRON_GOLEM_REPAIR, 1f, 0.5f);
            return;
        }
        if (!pack.done()) return;
        phase = 3;
        title(inside, "DER HERR DES THRONS", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.9f, 0.6f);
        Tasks.later(50, () -> { if (!in.closed) spawnBoss(); });
    }

    private void spawnBoss() {
        Mob b = spawn(th.boss, new Vec3(cx + 0.5, y + 1, altarZ() - 2.5), 1.2, 1.15);
        boss = b == null ? null : b.getUUID();
        Effects.burst(l, new Vec3(cx + 0.5, y + 2, altarZ() - 2.5), ParticleTypes.EXPLOSION_EMITTER, 3, 1, 0);
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (boss == null) return;
        if (!Dungeons.DEAD.remove(boss)) {
            if (l.getEntity(boss) instanceof Mob m) {
                gone = -1;
                Hazard.arena(l, new Vec3(cx + 0.5, y + 1, altarZ() - 8), 11, tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
                return;
            }
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawnBoss(); }
            return;
        }
        phase = 4;
        eyeColor(false);
        chest(new BlockPos(cx - 3, y + 1, altarZ()), 0);
        chest(new BlockPos(cx + 3, y + 1, altarZ()), 0);
        in.finish(new BlockPos(cx, y + 1, altarZ() - 8));
    }
}
