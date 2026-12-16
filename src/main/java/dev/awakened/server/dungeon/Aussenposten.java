package dev.awakened.server.dungeon;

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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Der zerstoerte Aussenposten: eine Schuerfstation auf einem toten Mond, durch
 * die ein Riss gegangen ist. Erst die drei Risse im Hof schliessen (draufstellen
 * und halten), dann im Stollen die Rissadern zerschlagen, zuletzt die
 * Rissmutter mit ihren Eiersaecken und ihren wechselnden Formen.
 */
final class Aussenposten extends PfadSpecial {
    static final String BOSS = "riss_mutter";

    /** Formen der Rissmutter, sie wechselt alle 10 s. */
    enum Form {
        PANZER("Panzer", "Sie hält fast alles aus. Zerschlagt die Eier!", ChatFormatting.GRAY),
        SCHWARM("Schwarm", "Sie ruft ihre Brut und wird schnell.", ChatFormatting.LIGHT_PURPLE),
        GIFT("Gift", "Giftwolke um sie herum: Abstand halten oder schnell zuschlagen.", ChatFormatting.GREEN);

        final String title, hint;
        final ChatFormatting color;
        Form(String t, String h, ChatFormatting c) { title = t; hint = h; color = c; }
    }

    private static final int HOF = 20, HOF_L = 44, MINE_W = 8, MINE_L = 56, CAVE = 18, CAVE_L = 46;
    final int zDock, zHof, zMine, zCave, zEnd;

    /** Ein Riss im Hof: Fortschritt 0 bis 100, geschlossen bei 100. */
    static final class Rift { final BlockPos c; double prog; boolean closed; long nextSpawn; Rift(BlockPos c) { this.c = c; } }
    final List<Rift> rifts = new ArrayList<>();
    final List<BlockPos> veins = new ArrayList<>();
    final int[] veinHits = new int[3];
    final List<BlockPos> eggs = new ArrayList<>();
    private final List<Integer> eggHits = new ArrayList<>();
    Form form = Form.PANZER;
    long formAt, hatchAt, mineSpawnAt;
    private final Pack mobs = new Pack();

    Aussenposten(Instance in) {
        super(in);
        hooks();
        zDock = z0;
        zHof = zDock + 16;
        zMine = zHof + HOF_L + 1;
        zCave = zMine + MINE_L + 1;
        zEnd = zCave + CAVE_L;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private BlockState rock() {
        int k = r.nextInt(10);
        return (k < 5 ? Blocks.DEEPSLATE : k < 7 ? Blocks.COBBLED_DEEPSLATE : k < 9 ? Blocks.TUFF : Blocks.DEEPSLATE_COPPER_ORE).defaultBlockState();
    }

    private BlockState hull() {
        int k = r.nextInt(8);
        return (k < 4 ? Blocks.CUT_COPPER.waxed().weathered() : k < 6 ? Blocks.COPPER_BLOCK.waxed().oxidized() : k < 7 ? Blocks.COPPER_GRATE.waxed().exposed() : Blocks.IRON_BLOCK).defaultBlockState();
    }

    @Override
    void plan(Deque<Runnable> jobs) {
        // Landeplatz: Kupferhalle mit Kisten und Leuchten
        jobs.add(() -> {
            room(zDock, zHof - 1, 7, 7, () -> r.nextInt(5) == 0 ? Blocks.COPPER_GRATE.waxed().exposed() : Blocks.CUT_COPPER.waxed().weathered(), this::hull, () -> Blocks.COPPER_GRATE.waxed().oxidized().defaultBlockState());
            for (int z = zDock + 3; z < zHof - 2; z += 4) { p.set(cx - 6, y + 1, z, Blocks.BARREL); p.set(cx + 6, y + 1, z, Blocks.BARREL); p.set(cx - 6, y + 2, z, Blocks.COPPER_BULB.waxed().unaffected().defaultBlockState().setValue(net.minecraft.world.level.block.CopperBulbBlock.LIT, true)); }
            lights(zDock, zHof - 1, 5, 3);
            door(zHof - 1, true, Blocks.IRON_BLOCK);
        });
        // Hof unter freiem Himmel: zerborstener Boden, Kraene, drei Risse
        jobs.add(() -> {
            for (int z = zHof; z <= zHof + HOF_L; z++)
                for (int dx = -HOF; dx <= HOF; dx++) {
                    boolean edge = Math.abs(dx) == HOF || z == zHof || z == zHof + HOF_L;
                    p.set(cx + dx, y, z, r.nextInt(9) == 0 ? Blocks.GRAVEL : r.nextInt(6) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
                    if (edge) for (int k = 1; k <= 9; k++) if (!(z == zHof && Math.abs(dx) <= 2 && k <= 4) && !(z == zHof + HOF_L && Math.abs(dx) <= 2 && k <= 4)) p.set(cx + dx, y + k, z, k > 6 ? Blocks.BARRIER.defaultBlockState() : rock());
                }
            // Kraene und Geruest
            for (int[] c : new int[][]{{-14, 8}, {14, 30}, {-12, 36}}) {
                for (int k = 1; k <= 8; k++) p.set(cx + c[0], y + k, zHof + c[1], Blocks.IRON_BARS);
                for (int k = -3; k <= 3; k++) p.set(cx + c[0] + k, y + 9, zHof + c[1], Blocks.IRON_BLOCK);
                p.set(cx + c[0] + 3, y + 8, zHof + c[1], Blocks.IRON_BARS);
            }
            for (int x = -18; x <= 18; x += 6) for (int z = zHof + 3; z < zHof + HOF_L - 2; z += 6) p.light(cx + x, y + 5, z, 15);
            rifts.clear();
            int[][] at = {{-11, 12}, {11, 18}, {0, 34}};
            for (int[] a : at) {
                BlockPos c = new BlockPos(cx + a[0], y, zHof + a[1]);
                rifts.add(new Rift(c));
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(c.getX() + dx, y, c.getZ() + dz, Blocks.CRYING_OBSIDIAN);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) == 2 || Math.abs(dz) == 2) p.set(c.getX() + dx, y, c.getZ() + dz, Blocks.OBSIDIAN);
            }
            door(zHof + HOF_L, true, Blocks.IRON_BLOCK);
        });
        // Stollen mit Schienen, Stuetzen und drei Rissadern
        jobs.add(() -> {
            room(zMine, zCave - 1, MINE_W, 7, () -> r.nextInt(4) == 0 ? Blocks.GRAVEL : Blocks.DEEPSLATE_TILES, this::rock, this::rock);
            for (int z = zMine + 2; z < zCave - 1; z++) p.set(cx, y + 1, z, Blocks.RAIL);
            for (int z = zMine + 4; z < zCave - 2; z += 7) {
                for (int k = 1; k <= 6; k++) { p.set(cx - MINE_W + 1, y + k, z, Blocks.STRIPPED_SPRUCE_LOG); p.set(cx + MINE_W - 1, y + k, z, Blocks.STRIPPED_SPRUCE_LOG); }
                for (int dx = -MINE_W + 1; dx <= MINE_W - 1; dx++) p.set(cx + dx, y + 6, z, Blocks.SPRUCE_PLANKS);
                p.set(cx - MINE_W + 2, y + 4, z, Blocks.LANTERN);
            }
            lights(zMine, zCave - 1, 4, 3);
            veins.clear();
            int[][] at = {{-MINE_W + 1, 12}, {MINE_W - 1, 28}, {-MINE_W + 1, 44}};
            for (int i = 0; i < 3; i++) {
                BlockPos v = new BlockPos(cx + at[i][0], y + 2, zMine + at[i][1]);
                for (int k = 1; k <= 3; k++) p.set(v.getX(), y + k, v.getZ(), Blocks.AMETHYST_BLOCK);
                p.set(v.getX(), y + 2, v.getZ(), Blocks.CRYING_OBSIDIAN);
                veins.add(v);
                veinHits[i] = 0;
            }
            door(zCave - 1, true, Blocks.IRON_BLOCK);
        });
        // Brutkammer: runde Hoehle mit Eiersaecken
        jobs.add(() -> {
            int mz = zCave + CAVE_L / 2;
            for (int z = zCave; z <= zEnd; z++)
                for (int dx = -CAVE - 2; dx <= CAVE + 2; dx++) {
                    double d = Math.sqrt(dx * dx + Math.pow((z - mz) * (CAVE / (CAVE_L / 2.0)), 2));
                    if (d > CAVE + 2) continue;
                    if (d > CAVE) { for (int k = 0; k <= 12; k++) p.set(cx + dx, y + k, z, rock()); continue; }
                    p.set(cx + dx, y, z, r.nextInt(7) == 0 ? Blocks.SCULK : r.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.DEEPSLATE);
                    p.set(cx + dx, y + 13, z, rock());
                }
            for (int x = -CAVE + 3; x <= CAVE - 3; x += 5) for (int z = zCave + 3; z < zEnd - 2; z += 5) p.light(cx + x, y + 7, z, 14);
            // Eingang frei machen
            for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 4; k++) for (int z = zCave - 1; z <= zCave + 3; z++) p.set(cx + dx, y + k, z, Blocks.AIR);
            eggs.clear();
            eggHits.clear();
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(i * 60 + 30);
                BlockPos e = new BlockPos(cx + (int) Math.round(Math.cos(a) * (CAVE - 4)), y + 1, mz + (int) Math.round(Math.sin(a) * (CAVE - 4)));
                p.set(e, Blocks.OCHRE_FROGLIGHT);
                p.set(e.above(), Blocks.STAINED_GLASS.pick(DyeColor.MAGENTA));
                p.set(e.below(), Blocks.SCULK);
                eggs.add(e);
                eggHits.add(0);
            }
        });
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, zDock + 3.5); }
    @Override String info() {
        return switch (step) {
            case 0 -> "Landeplatz";
            case 1 -> "Risse schließen: " + rifts.stream().filter(x -> x.closed).count() + "/3";
            case 2 -> "Rissadern: " + (int) java.util.Arrays.stream(veinHits).filter(h -> h >= VEIN_HP).count() + "/3";
            case 3 -> "Rissmutter, Form " + form.title + ", Eier " + eggs.size();
            default -> "Der Riss schweigt";
        };
    }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 8; }

    @Override
    Vec3 back(ServerPlayer q) {
        return switch (step) {
            case 0 -> start();
            case 1 -> new Vec3(cx + 0.5, y + 1, zHof + 2.5);
            case 2 -> new Vec3(cx + 0.5, y + 1, zMine + 2.5);
            default -> new Vec3(cx + 0.5, y + 1, zCave + 3.5);
        };
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        if (boss == null || !e.getUUID().equals(boss)) return null;
        if (flat(e.position(), new Vec3(cx + 0.5, y, zCave + CAVE_L / 2.0)) > CAVE - 1 || e.getY() < y - 1) return new Vec3(cx + 0.5, y + 1, zCave + CAVE_L / 2.0);
        return null;
    }

    @Override
    String hint(int s) {
        return switch (s) {
            case 0 -> "Der Außenposten ist verlassen. Im Hof reißt etwas die Welt auf.";
            case 1 -> "Stellt euch in einen Riss und haltet ihn, bis er sich schließt. Zu zweit geht es schneller. Wer ihn verlässt, verliert Fortschritt.";
            case 2 -> "Die Rissadern im Stollen halten den Riss offen: schlagt sie in Stücke (Linksklick).";
            case 3 -> "Die Rissmutter wechselt alle 10 Sekunden die Form. Zerschlagt ihre Eier, sonst heilt sie sich und die Brut schlüpft.";
            default -> "";
        };
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        switch (step) {
            case 0 -> { if (dockReady(inside, "DER ZERSTÖRTE AUSSENPOSTEN", ChatFormatting.LIGHT_PURPLE, "Der Riss hat alle genommen.", zDock + 2)) { door(zHof - 1, false, Blocks.IRON_BLOCK); sound(inside, SoundEvents.PISTON_EXTEND, 1f, 0.5f); next(1); } }
            case 1 -> riftTick(inside);
            case 2 -> mineTick(inside);
            case 3 -> bossTick(inside);
            default -> {}
        }
        hints(inside);
    }

    private int alive() { return mobs.update(); }
    private int capMobs() { return 6 + 3 * players(); }

    private void riftTick(List<ServerPlayer> inside) {
        if (age % 5 != 0) return;
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Rift rf : rifts) {
            i++;
            Vec3 c = Vec3.atBottomCenterOf(rf.c);
            if (!rf.closed) {
                int on = 0;
                for (ServerPlayer q : inside) if (flat(q.position(), c) < 2.6 && Math.abs(q.getY() - y - 1) < 3) on++;
                double before = rf.prog;
                if (on > 0) rf.prog = Math.min(100, rf.prog + (1.6 + 0.9 * (on - 1)) * (players() > 2 ? 0.85 : 1));
                else if (rf.prog < 100) rf.prog = Math.max(0, rf.prog - 0.6);
                if (age % 10 == 0) l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, y + 1.2, c.z, 14, 0.8, 1.2, 0.8, 0.05);
                if (age % 20 == 0) l.sendParticles(Effects.dust(0xC040FF, 1.6f), c.x, y + 0.3, c.z, 10, 1.1, 0.05, 1.1, 0);
                if (on > 0 && (int) (before / 25) != (int) (rf.prog / 25)) sound(inside, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f + (float) rf.prog / 120f);
                if (Tasks.tick >= rf.nextSpawn && alive() < capMobs()) {
                    rf.nextSpawn = Tasks.tick + 140 - Math.min(60, 10 * players());
                    int n = 1 + (players() > 2 ? 1 : 0);
                    for (int k = 0; k < n; k++) {
                        String id = r.nextInt(3) == 0 ? "riss_schuerfer" : r.nextInt(2) == 0 ? "riss_brut" : "wrack_crawler";
                        mobs.add(spawn(id, c.add(r.nextInt(5) - 2, 1, r.nextInt(5) - 2), 0.9, 1));
                    }
                }
                if (rf.prog >= 100) {
                    rf.closed = true;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.live(rf.c.offset(dx, 0, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    Effects.burst(l, c.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
                    sound(inside, SoundEvents.END_PORTAL_FRAME_FILL, 1f, 0.7f);
                    title(inside, "RISS GESCHLOSSEN", ChatFormatting.LIGHT_PURPLE, rifts.stream().filter(x -> x.closed).count() + " von 3");
                }
            }
            if (i > 1) sb.append("   ");
            sb.append("Riss ").append(i).append(": ").append(rf.closed ? "zu" : (int) rf.prog + " %");
        }
        if (age % 20 == 0) bar(inside, Msg.t(sb.toString(), ChatFormatting.LIGHT_PURPLE));
        if (rifts.stream().allMatch(x -> x.closed)) {
            xp(inside, 90, "Risse geschlossen");
            chest(new BlockPos(cx - 3, y + 1, zHof + HOF_L - 3), 0);
            door(zHof + HOF_L, false, Blocks.IRON_BLOCK);
            title(inside, "DER HOF IST STILL", ChatFormatting.GOLD, "Der Stollen führt tiefer.");
            mineSpawnAt = Tasks.tick + 100;
            next(2);
        }
    }

    static final int VEIN_HP = 8;

    private void mineTick(List<ServerPlayer> inside) {
        if (Tasks.tick >= mineSpawnAt && alive() < capMobs()) {
            mineSpawnAt = Tasks.tick + 220 - Math.min(80, 15 * players());
            ServerPlayer t = inside.get(r.nextInt(inside.size()));
            double z = Math.max(zMine + 3, Math.min(zCave - 3, t.getZ() + (r.nextBoolean() ? 9 : -9)));
            for (int k = 0; k < 1 + players() / 2; k++) mobs.add(spawn(r.nextBoolean() ? "riss_schuerfer" : "wrack_mite", new Vec3(cx + r.nextInt(9) - 4 + 0.5, y + 1, z), 0.9, 1));
        }
        if (age % 20 == 0) for (int i = 0; i < 3; i++) if (veinHits[i] < VEIN_HP) {
            BlockPos v = veins.get(i);
            l.sendParticles(ParticleTypes.PORTAL, v.getX() + 0.5, v.getY() + 0.5, v.getZ() + 0.5, 12, 0.3, 1.0, 0.3, 0.4);
        }
        long done = java.util.Arrays.stream(veinHits).filter(h -> h >= VEIN_HP).count();
        if (age % 20 == 0) bar(inside, Msg.t("Rissadern zerschlagen: " + done + "/3 (Linksklick auf die leuchtenden Adern)", ChatFormatting.LIGHT_PURPLE));
        if (done >= 3) {
            xp(inside, 70, "Rissadern zerschlagen");
            door(zCave - 1, false, Blocks.IRON_BLOCK);
            title(inside, "DER BODEN BEBT", ChatFormatting.DARK_PURPLE, "Etwas Großes erwacht in der Brutkammer.");
            sound(inside, SoundEvents.WARDEN_EMERGE, 1f, 0.6f);
            next(3);
            Tasks.later(60, () -> { if (!in.closed) spawnBoss(); });
        }
    }

    private void spawnBoss() {
        Vec3 at = new Vec3(cx + 0.5, y + 1, zCave + CAVE_L / 2.0 + 4);
        Mob b = spawn(BOSS, at, 2.2, 1);
        if (b == null) return;
        boss = b.getUUID();
        form = Form.PANZER;
        formAt = Tasks.tick + 200;
        hatchAt = Tasks.tick + 300;
        Effects.burst(l, at.add(0, 2, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 1, 0);
        sound(l.getPlayers(q -> Dungeons.of(q) == in), SoundEvents.WARDEN_ROAR, 1f, 0.8f);
        for (ServerPlayer q : l.getPlayers(q -> Dungeons.of(q) == in)) Msg.title(q, Msg.t("DIE RISSMUTTER", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), Msg.t("Form " + form.title + ": " + form.hint, ChatFormatting.GRAY), 5, 50, 10);
    }

    private void bossTick(List<ServerPlayer> inside) {
        if (bossDown(this::spawnBoss)) { won(inside); return; }
        Mob b = boss();
        if (b == null) return;
        if (Tasks.tick >= formAt) {
            Form[] f = Form.values();
            Form n;
            do n = f[r.nextInt(f.length)]; while (n == form);
            form = n;
            formAt = Tasks.tick + 200;
            b.removeEffect(MobEffects.SPEED);
            if (form == Form.SCHWARM) {
                b.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1, false, false));
                for (int k = 0; k < 1 + players() / 2 && alive() < capMobs(); k++) mobs.add(spawn("riss_brut", b.position().add(r.nextInt(5) - 2, 1, r.nextInt(5) - 2), 0.8, 1));
            }
            for (ServerPlayer q : inside) Msg.title(q, Msg.t(form.title.toUpperCase(), form.color, ChatFormatting.BOLD), Msg.t(form.hint, ChatFormatting.GRAY), 2, 30, 8);
            sound(inside, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.8f, form == Form.PANZER ? 0.6f : 1.2f);
            Effects.burst(l, b.position().add(0, 1.5, 0), Effects.dust(form == Form.GIFT ? 0x40D040 : form == Form.SCHWARM ? 0xC040FF : 0x909090, 2f), 40, 1.5, 0);
        }
        if (form == Form.PANZER && age % 10 == 0) Effects.ring(l, b.position().add(0, 1, 0), 2.6, ParticleTypes.WAX_ON, 12);
        if (form == Form.GIFT && age % 20 == 0) {
            Effects.ring(l, b.position().add(0, 0.4, 0), 4.5, Effects.dust(0x40D040, 1.6f), 30);
            for (ServerPlayer q : inside) if (q.distanceToSqr(b) < 4.5 * 4.5) q.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1, false, true));
        }
        // Eier: schluepfen und naehren die Mutter
        if (Tasks.tick >= hatchAt) {
            hatchAt = Tasks.tick + 300;
            for (BlockPos e : eggs) if (alive() < capMobs()) mobs.add(spawn("riss_brut", Vec3.atBottomCenterOf(e.above(2)), 0.8, 1));
            if (!eggs.isEmpty()) sound(inside, SoundEvents.SNIFFER_EGG_HATCH, 1f, 0.7f);
        }
        if (eggs.size() >= 3 && age % 20 == 0 && b.getHealth() < b.getMaxHealth()) {
            b.heal(b.getMaxHealth() * 0.004f * eggs.size() / 3f);
            for (BlockPos e : eggs) l.sendParticles(Effects.dust(0xFFB040, 1.2f), e.getX() + 0.5, e.getY() + 1.2, e.getZ() + 0.5, 3, 0.2, 0.3, 0.2, 0);
        }
        if (age % 20 == 0) {
            long s = Math.max(0, (formAt - Tasks.tick) / 20);
            bar(inside, Component.empty().append(Msg.t("Form " + form.title, form.color, ChatFormatting.BOLD))
                    .append(Msg.t(" (" + s + " s)   Eier: " + eggs.size() + (eggs.size() >= 3 ? ", sie heilt sich" : ""), ChatFormatting.GRAY)));
        }
    }

    private void won(List<ServerPlayer> inside) {
        step = 4;
        title(inside, "DIE RISSMUTTER FÄLLT", ChatFormatting.GOLD, "Der Riss schließt sich.");
        sound(inside, SoundEvents.BEACON_DEACTIVATE, 1f, 0.6f);
        xp(inside, 160, "Rissmutter bezwungen");
        int mz = zCave + CAVE_L / 2;
        chest(new BlockPos(cx - 4, y + 1, mz), 0);
        chest(new BlockPos(cx + 4, y + 1, mz), 0);
        for (BlockPos e : new ArrayList<>(eggs)) breakEgg(e, inside);
        in.finish(new BlockPos(cx, y + 1, mz + 3));
    }

    private void breakEgg(BlockPos e, List<ServerPlayer> inside) {
        int i = eggs.indexOf(e);
        if (i < 0) return;
        eggs.remove(i);
        eggHits.remove(i);
        p.live(e, Blocks.AIR.defaultBlockState());
        p.live(e.above(), Blocks.AIR.defaultBlockState());
        Effects.burst(l, Vec3.atCenterOf(e), ParticleTypes.ITEM_SLIME, 20, 0.4, 0.1);
        sound(inside, SoundEvents.SLIME_SQUISH, 1f, 0.6f);
    }

    // ── Klicks: Adern und Eier ──────────────────────────────────────────

    @Override
    public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        List<ServerPlayer> inside = l.getPlayers(x -> Dungeons.of(x) == in);
        if (step == 2) {
            for (int i = 0; i < 3; i++) {
                BlockPos v = veins.get(i);
                if (pos.getX() != v.getX() || pos.getZ() != v.getZ() || pos.getY() < y + 1 || pos.getY() > y + 3) continue;
                if (veinHits[i] >= VEIN_HP) return true;
                veinHits[i]++;
                Effects.burst(l, Vec3.atCenterOf(pos), ParticleTypes.REVERSE_PORTAL, 10, 0.3, 0.1);
                Msg.privateSound(q, SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 0.6f + veinHits[i] * 0.08f);
                Msg.actionbar(q, Msg.t("Rissader " + (i + 1) + ": " + veinHits[i] + "/" + VEIN_HP, ChatFormatting.LIGHT_PURPLE));
                if (r.nextInt(4) == 0 && alive() < capMobs()) mobs.add(spawn("wrack_mite", Vec3.atCenterOf(pos).add(0, 0.5, 0), 0.8, 1));
                if (veinHits[i] >= VEIN_HP) {
                    for (int k = 1; k <= 3; k++) p.live(new BlockPos(v.getX(), y + k, v.getZ()), Blocks.TUFF.defaultBlockState());
                    sound(inside, SoundEvents.GLASS_BREAK, 1f, 0.5f);
                    bar(inside, Msg.t("Eine Rissader ist zerbrochen.", ChatFormatting.GOLD));
                }
                return true;
            }
            return false;
        }
        if (step == 3) {
            for (int i = 0; i < eggs.size(); i++) {
                BlockPos e = eggs.get(i);
                if (!pos.equals(e) && !pos.equals(e.above())) continue;
                int h = eggHits.get(i) + 1;
                eggHits.set(i, h);
                Effects.burst(l, Vec3.atCenterOf(e), ParticleTypes.ITEM_SLIME, 6, 0.3, 0.05);
                Msg.privateSound(q, SoundEvents.SLIME_BLOCK_HIT, 1f, 0.8f);
                if (h >= 3) breakEgg(e, inside);
                else Msg.actionbar(q, Msg.t("Eiersack " + h + "/3", ChatFormatting.GOLD));
                return true;
            }
        }
        return false;
    }

    // ── Admin ───────────────────────────────────────────────────────────

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        switch (step) {
            case 0 -> { stepAt = Tasks.tick - 400; return "Tor geöffnet."; }
            case 1 -> { for (Rift rf : rifts) rf.prog = 100; return "Alle Risse auf 100 %."; }
            case 2 -> { java.util.Arrays.fill(veinHits, VEIN_HP); return "Alle Adern zerschlagen."; }
            case 3 -> { Mob b = boss(); if (b != null) b.kill(l); return "Rissmutter bezwungen."; }
            default -> { return null; }
        }
    }

    @Override String adminSolve(ServerPlayer target, List<ServerPlayer> inside) { return step == 1 || step == 2 ? adminSkip(target, inside) : null; }

    // ── Panzerform: kaum Schaden ────────────────────────────────────────

    private static boolean hooked;

    private static void hooks() {
        if (hooked) return;
        hooked = true;
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (taken <= 0 || !(e instanceof Mob m) || !m.isAlive() || !e.entityTags().contains("fs_id:" + BOSS)) return;
            for (Instance x : Dungeons.all()) if (x.special instanceof Aussenposten a && m.getUUID().equals(a.boss)) {
                if (a.form == Form.PANZER) {
                    m.setHealth(Math.min(m.getMaxHealth(), m.getHealth() + taken * 0.7f));
                    a.l.sendParticles(ParticleTypes.WAX_ON, m.getX(), m.getY() + 1.6, m.getZ(), 4, 0.5, 0.4, 0.5, 0.1);
                }
                return;
            }
        });
    }
}
