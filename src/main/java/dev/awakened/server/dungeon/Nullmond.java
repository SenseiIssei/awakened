package dev.awakened.server.dungeon;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Der Nullmond: schwebende Inseln ohne Schwerkraft ueber dem Nichts. Erst vier
 * Schwerkraftkerne von den aeusseren Inseln holen (weite, schwebende Spruenge),
 * dann waechst die Bruecke zum Thron des Spiegelfuersten. Er teilt sich in
 * Spiegelbilder; nur der echte wirft einen Schatten.
 */
final class Nullmond extends PfadSpecial {
    static final String BOSS = "null_fuerst", MIRROR = "null_spiegelbild";

    final int zc, zThron;
    private static final int THRON = 14;
    final List<Gem> cores = new ArrayList<>();
    final List<int[]> bridge = new ArrayList<>();
    int bridgeBuilt;
    private final Pack mobs = new Pack();
    long swarmAt, flipAt, mirrorUntil;
    private int mirrorsDone;
    final Set<UUID> mirrors = new HashSet<>();

    Nullmond(Instance in) {
        super(in);
        hooks();
        zc = z0 + 75; // Thron liegt 62 suedlich der Mitte: so bleibt er im Instanzbereich (ab Ursprung - 8)
        zThron = zc - 62;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private Block stone() { int k = r.nextInt(9); return k < 5 ? Blocks.END_STONE : k < 7 ? Blocks.END_STONE_BRICKS : k < 8 ? Blocks.PURPUR_BLOCK : Blocks.OBSIDIAN; }
    private Block top() { int k = r.nextInt(8); return k < 5 ? Blocks.END_STONE_BRICKS : k < 7 ? Blocks.SMOOTH_QUARTZ : Blocks.PURPUR_PILLAR; }

    private void isle(int x, int z, double rad) {
        p.island(x, y, z, rad, this::top, this::stone);
        p.light(x, y + 3, z, 15);
    }

    /** Kette kleiner Trittinseln von a nach b, Luecken passend fuer schwebende Spruenge. */
    private void steps(int ax, int az, int bx, int bz, double gap) {
        double dx = bx - ax, dz = bz - az, len = Math.sqrt(dx * dx + dz * dz);
        int n = (int) Math.floor(len / gap);
        for (int i = 1; i < n; i++) {
            double t = i / (double) n;
            int x = (int) Math.round(ax + dx * t), z = (int) Math.round(az + dz * t);
            p.disc(x, y + (i % 3 == 1 ? 1 : 0), z, 1.6, this::top);
        }
    }

    private static final int[][] CORE = {{-24, 0}, {24, 0}, {0, 22}, {-16, -20}};

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> {
            isle(cx, zc, 7);
            // Tor-Saeulen und Mondbeleuchtung
            for (int[] q : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) { p.pillar(cx + q[0], y + 1, y + 4, zc + q[1], () -> Blocks.PURPUR_PILLAR); p.set(cx + q[0], y + 5, zc + q[1], Blocks.END_ROD); }
        });
        jobs.add(() -> {
            cores.clear();
            for (int[] c : CORE) {
                int x = cx + c[0], z = zc + c[1];
                isle(x, z, 4.5);
                steps(cx, zc, x, z, 5.2);
                p.set(x, y + 1, z, Blocks.LODESTONE);
                cores.add(new Gem(new Vec3(x + 0.5, y + 2.6, z + 0.5), Items.HEART_OF_THE_SEA, 0x8040FF));
            }
        });
        jobs.add(() -> {
            // Thron-Insel im Norden, Bruecke wird erst spaeter gebaut
            isle(cx, zThron, THRON);
            p.ring(cx, y + 1, zThron, THRON - 1.5, THRON - 0.5, () -> Blocks.BARRIER);
            p.ring(cx, y + 2, zThron, THRON - 1.5, THRON - 0.5, () -> Blocks.BARRIER);
            // Durchgang fuer die Bruecke im Sueden
            for (int dx = -2; dx <= 2; dx++) for (int z = zThron + THRON - 3; z <= zThron + THRON + 1; z++) for (int k = 1; k <= 2; k++) p.set(cx + dx, y + k, z, Blocks.AIR);
            for (int k = 0; k < 8; k++) {
                double a = Math.toRadians(k * 45);
                int x = cx + (int) Math.round(Math.cos(a) * (THRON - 3)), z = zThron + (int) Math.round(Math.sin(a) * (THRON - 3));
                p.pillar(x, y + 1, y + 6, z, () -> Blocks.QUARTZ_PILLAR);
                p.set(x, y + 7, z, Blocks.SEA_LANTERN);
            }
            for (int x = -THRON + 3; x <= THRON - 3; x += 5) for (int z = -THRON + 3; z <= THRON - 3; z += 5) p.light(cx + x, y + 4, zThron + z, 15);
            bridge.clear();
            for (int z = zc - 8; z >= zThron + THRON; z--) bridge.add(new int[]{cx, z});
            bridgeBuilt = 0;
            for (int i = 0; i < 26; i++) debris(new Vec3(cx + r.nextInt(80) - 40, y - 6 + r.nextInt(30), zc + r.nextInt(100) - 70), r.nextBoolean() ? Blocks.END_STONE : Blocks.OBSIDIAN, 0.6f + r.nextFloat() * 1.6f);
        });
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, zc + 3.5); }
    @Override float startYaw() { return 180f; }
    @Override String info() {
        return switch (step) {
            case 0 -> "Landung";
            case 1 -> "Schwerkraftkerne: " + cores.stream().filter(g -> g.taken).count() + "/4";
            case 2 -> "Die Brücke wächst";
            case 3 -> mirrorUntil > Tasks.tick ? "Spiegelfürst: finde den echten" : "Der Spiegelfürst";
            default -> "Der Mond schweigt";
        };
    }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 10; }
    @Override float fallDamage() { return 2f; }
    @Override boolean jumpArea(ServerPlayer q) { return step == 1; }

    @Override
    Vec3 back(ServerPlayer q) {
        if (step >= 3) return new Vec3(cx + 0.5, y + 1, zThron + THRON - 3.5);
        return start();
    }

    @Override
    Vec3 stray(Entity e) {
        if (step < 3) return null;
        if (flat(e.position(), new Vec3(cx + 0.5, y, zThron + 0.5)) > THRON - 1 || e.getY() < y - 1) return new Vec3(cx + 0.5, y + 1, zThron + 0.5);
        return null;
    }

    @Override
    String hint(int s) {
        return switch (s) {
            case 0 -> "Hier hält dich kaum etwas am Boden. Spring weit, du schwebst.";
            case 1 -> "Holt die vier Schwerkraftkerne von den äußeren Inseln. Wer fällt, landet wieder in der Mitte.";
            case 3 -> "Der Spiegelfürst teilt sich. Nur der echte wirft einen dunklen Schatten. Wer ein Spiegelbild trifft, wird getroffen.";
            default -> "";
        };
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        // Wenig Schwerkraft fuer alle (nicht beim Kampf in der Luft festhaengen: Sprungkraft, langsames Fallen)
        if (age % 20 == 0) for (ServerPlayer q : inside) {
            q.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 50, 2, false, false));
            q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 50, 0, false, false));
        }
        if (age % 40 == 0) l.sendParticles(ParticleTypes.END_ROD, cx + 0.5, y + 6, zc - 20, 20, 30, 8, 30, 0.01);
        switch (step) {
            case 0 -> { if (Tasks.tick - stepAt > 100 && stepAt > 0) next(1); else if (stepAt == 0) { stepAt = Tasks.tick; title(inside, "DER NULLMOND", ChatFormatting.WHITE, "Hier fällt nichts. Außer dir."); } }
            case 1 -> coreTick(inside);
            case 2 -> bridgeTick(inside);
            case 3 -> bossTick(inside);
            default -> {}
        }
        hints(inside);
    }

    private void coreTick(List<ServerPlayer> inside) {
        for (Gem g : cores) {
            g.tick();
            if (g.taken) continue;
            for (ServerPlayer q : inside) if (g.near(q)) {
                g.take();
                Effects.burst(l, g.pos, ParticleTypes.REVERSE_PORTAL, 40, 0.5, 0.2);
                sound(inside, SoundEvents.BEACON_POWER_SELECT, 1f, 1.4f);
                long n = cores.stream().filter(x -> x.taken).count();
                title(inside, "KERN " + n + "/4", ChatFormatting.LIGHT_PURPLE, q.getGameProfile().name() + " hat einen Kern.");
                break;
            }
        }
        if (Tasks.tick >= swarmAt && mobs.update() < 4 + 2 * players()) {
            swarmAt = Tasks.tick + 240 - Math.min(100, 20 * players());
            for (Gem g : cores) if (!g.taken && r.nextInt(2) == 0) mobs.add(spawn(r.nextInt(3) == 0 ? "void_walker" : "null_splitter", g.pos.add(r.nextInt(5) - 2, -0.5, r.nextInt(5) - 2), 0.9, 1));
        }
        if (age % 20 == 0) bar(inside, Msg.t("Schwerkraftkerne: " + cores.stream().filter(x -> x.taken).count() + "/4", ChatFormatting.LIGHT_PURPLE));
        if (cores.stream().allMatch(x -> x.taken)) {
            xp(inside, 90, "Schwerkraftkerne");
            chest(new BlockPos(cx + 3, y + 1, zc), 0);
            title(inside, "DIE BRÜCKE WÄCHST", ChatFormatting.WHITE, "Der Thron im Norden erwartet euch.");
            next(2);
        }
    }

    private void bridgeTick(List<ServerPlayer> inside) {
        // Jeden Takt ein paar Bloecke, mit Teilchen
        for (int k = 0; k < 2 && bridgeBuilt < bridge.size(); k++, bridgeBuilt++) {
            int[] b = bridge.get(bridgeBuilt);
            for (int dx = -1; dx <= 1; dx++) p.live(new BlockPos(b[0] + dx, y, b[1]), (dx == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.END_STONE_BRICKS).defaultBlockState());
            if (bridgeBuilt % 4 == 0) l.sendParticles(ParticleTypes.END_ROD, b[0] + 0.5, y + 1, b[1] + 0.5, 4, 1, 0.3, 0.3, 0.02);
        }
        if (bridgeBuilt < bridge.size()) return;
        boolean any = inside.stream().anyMatch(q -> q.getZ() < zThron + THRON - 1);
        if (age % 20 == 0) bar(inside, Msg.t("Geht über die Brücke zum Thron.", ChatFormatting.WHITE));
        if (!any) return;
        // Bruecke hinter den Spielern einziehen: wer faellt, landet am Thron
        next(3);
        mirrorsDone = 0;
        flipAt = Tasks.tick + 400;
        Tasks.later(40, () -> { if (!in.closed) spawnBoss(); });
    }

    private void spawnBoss() {
        Vec3 at = new Vec3(cx + 0.5, y + 1, zThron - 4.5);
        Mob b = spawn(BOSS, at, 2.2, 1);
        if (b == null) return;
        boss = b.getUUID();
        Effects.burst(l, at.add(0, 2, 0), ParticleTypes.END_ROD, 30, 0.6, 0.1);
        List<ServerPlayer> inside = l.getPlayers(q -> Dungeons.of(q) == in);
        sound(inside, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.6f);
        title(inside, "DER SPIEGELFÜRST", ChatFormatting.WHITE, "Er ist überall. Nur einmal wirklich.");
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (bossDown(this::spawnBoss)) { won(inside); return; }
        Mob b = boss();
        if (b == null) return;
        float f = b.getHealth() / b.getMaxHealth();
        // Spiegelphasen bei 75, 50 und 25 %
        if (mirrorUntil <= Tasks.tick && mirrorsDone < 3 && f <= 0.75f - 0.25f * mirrorsDone) startMirrors(b, inside);
        if (mirrorUntil > 0 && mirrorUntil <= Tasks.tick) endMirrors(inside, false);
        if (mirrorUntil > Tasks.tick && age % 25 == 0) {
            // der Schatten des echten
            l.sendParticles(ParticleTypes.SQUID_INK, b.getX(), y + 1.05, b.getZ(), 10, 0.5, 0.02, 0.5, 0.01);
        }
        mirrors.removeIf(id -> !(l.getEntity(id) instanceof Mob m) || !m.isAlive());
        if (mirrorUntil > Tasks.tick && mirrors.isEmpty()) endMirrors(inside, false);
        // Schwerkraft kippt
        if (Tasks.tick >= flipAt) {
            flipAt = Tasks.tick + 360 + r.nextInt(120);
            title(inside, "DIE SCHWERKRAFT KIPPT", ChatFormatting.LIGHT_PURPLE, "Haltet euch fest.");
            sound(inside, SoundEvents.ELYTRA_FLYING, 0.8f, 0.6f);
            for (ServerPlayer q : inside) q.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1, false, true));
        }
        if (age % 20 == 0) bar(inside, mirrorUntil > Tasks.tick
                ? Component.empty().append(Msg.t("Spiegelphase", ChatFormatting.WHITE, ChatFormatting.BOLD)).append(Msg.t(": nur der echte wirft einen Schatten (" + Math.max(0, (mirrorUntil - Tasks.tick) / 20) + " s)", ChatFormatting.GRAY))
                : Msg.t("Der Spiegelfürst, " + Math.round(f * 100) + " %", ChatFormatting.WHITE));
    }

    private void startMirrors(Mob b, List<ServerPlayer> inside) {
        mirrorsDone++;
        mirrorUntil = Tasks.tick + 500;
        int n = 3 + Math.min(2, players() / 2);
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            double a = Math.toRadians(i * 360.0 / (n + 1) + r.nextInt(30));
            spots.add(new Vec3(cx + 0.5 + Math.cos(a) * 7, y + 1, zThron + 0.5 + Math.sin(a) * 7));
        }
        java.util.Collections.shuffle(spots, new java.util.Random(r.nextLong()));
        b.teleportTo(spots.get(0).x, spots.get(0).y, spots.get(0).z);
        Effects.burst(l, b.position().add(0, 1.5, 0), ParticleTypes.END_ROD, 30, 0.6, 0.1);
        for (int i = 1; i < spots.size(); i++) {
            Mob m = spawn(MIRROR, spots.get(i), 1, 1);
            if (m == null) continue;
            m.setHealth(1);
            mirrors.add(m.getUUID());
            Effects.burst(l, spots.get(i).add(0, 1.5, 0), ParticleTypes.END_ROD, 20, 0.4, 0.05);
        }
        title(inside, "SPIEGEL", ChatFormatting.WHITE, "Nur der echte wirft einen Schatten.");
        sound(inside, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1f, 0.8f);
    }

    /** Echter Fuerst getroffen (stun) oder Zeit um. */
    void endMirrors(List<ServerPlayer> inside, boolean found) {
        mirrorUntil = 0;
        for (UUID id : mirrors) if (l.getEntity(id) instanceof Mob m) { Effects.burst(l, m.position().add(0, 1.5, 0), ParticleTypes.ITEM_SNOWBALL, 20, 0.4, 0.1); m.discard(); Dungeons.DEAD.remove(id); }
        mirrors.clear();
        if (found) {
            Mob b = boss();
            if (b != null) { b.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 4, false, true)); b.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1, false, true)); }
            title(inside, "GEFUNDEN", ChatFormatting.GOLD, "Die Spiegel zerspringen, er taumelt.");
            sound(inside, SoundEvents.GLASS_BREAK, 1f, 0.6f);
        }
    }

    private void won(List<ServerPlayer> inside) {
        step = 4;
        endMirrors(inside, false);
        title(inside, "DER SPIEGELFÜRST ZERSPRINGT", ChatFormatting.GOLD, "Der Mond wird still.");
        xp(inside, 160, "Spiegelfürst bezwungen");
        chest(new BlockPos(cx - 4, y + 1, zThron), 0);
        chest(new BlockPos(cx + 4, y + 1, zThron), 0);
        in.finish(new BlockPos(cx, y + 1, zThron + 3));
    }

    @Override public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) { return false; }

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        switch (step) {
            case 0 -> { stepAt = Tasks.tick - 200; return "Weiter."; }
            case 1 -> { for (Gem g : cores) g.take(); return "Alle Kerne geholt."; }
            case 2 -> { bridgeBuilt = bridge.size(); for (ServerPlayer q : inside) q.teleportTo(l, cx + 0.5, y + 1, zThron + 2.5, java.util.Set.of(), 180f, 0f, true); return "Am Thron."; }
            case 3 -> { Mob b = boss(); if (b != null) b.kill(l); return "Spiegelfürst bezwungen."; }
            default -> { return null; }
        }
    }

    @Override void close() { for (UUID id : mirrors) if (l.getEntity(id) instanceof Mob m) m.discard(); mirrors.clear(); }

    // ── Spiegelbilder: wer eins trifft, wird getroffen; der echte zerschlaegt die Phase ──

    private static boolean hooked;

    private static void hooks() {
        if (hooked) return;
        hooked = true;
        // Spiegelbilder haben 1 Leben: ein Treffer wuerde sie toeten, bevor AFTER_DAMAGE kommt. Darum hier vorher.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (!(e instanceof Mob m) || !e.entityTags().contains("fs_id:" + MIRROR)) return true;
            ServerPlayer by = Hooks.killer(src);
            if (by == null) return false;
            for (Instance x : Dungeons.all()) if (x.special instanceof Nullmond n && n.mirrors.contains(m.getUUID())) {
                by.hurtServer(n.l, n.l.damageSources().magic(), (float) (3 + 1.5 * n.rank.power));
                Msg.actionbar(by, Msg.t("Nur ein Spiegelbild!", ChatFormatting.RED, ChatFormatting.BOLD));
                Mob b = n.boss();
                if (b != null) b.heal(b.getMaxHealth() * 0.02f);
                Effects.burst(n.l, m.position().add(0, 1.5, 0), ParticleTypes.ITEM_SNOWBALL, 20, 0.4, 0.1);
                n.mirrors.remove(m.getUUID());
                Dungeons.DEAD.remove(m.getUUID());
                m.discard();
                return false;
            }
            return false;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (!(e instanceof Mob m) || !e.entityTags().contains("fs_id:" + BOSS)) return;
            ServerPlayer by = Hooks.killer(src);
            if (by == null) return;
            for (Instance x : Dungeons.all()) if (x.special instanceof Nullmond n && m.getUUID().equals(n.boss)) {
                if (n.mirrorUntil > Tasks.tick) n.endMirrors(n.l.getPlayers(q -> Dungeons.of(q) == x), true);
                return;
            }
        });
    }
}
