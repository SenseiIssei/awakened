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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Die verlassene Arche: ein totes Sternenschiff fuer Goetter. Schleuse, erster
 * Kampf mit dem Archenwaechter (Waffenphasen und Leerenloecher im Boden),
 * leichte Sprungstrecke, Steuerpult mit einem richtigen Hebel, zweiter
 * Kampf, zweite Sprungstrecke, zuletzt die Farbfolge an der Brueckenkonsole.
 */
final class Arche extends Special implements Werkzeug.Touch {
    static final String BOSS = "arche_waechter";

    /** Waffenphasen: in jeder trifft nur eine Waffenart richtig. */
    enum Phase {
        KLINGE("Klinge", "Schwerter treffen", ChatFormatting.AQUA, Items.NETHERITE_SWORD),
        BEIL("Beil", "Äxte treffen", ChatFormatting.GOLD, Items.NETHERITE_AXE),
        BOGEN("Bogen", "Pfeile treffen", ChatFormatting.GREEN, Items.BOW),
        SCHILD("Schild", "nichts trifft, weich den Drohnen aus", ChatFormatting.LIGHT_PURPLE, Items.SHIELD);

        final String title, hint;
        final ChatFormatting color;
        final net.minecraft.world.item.Item hand;

        Phase(String title, String hint, ChatFormatting color, net.minecraft.world.item.Item hand) { this.title = title; this.hint = hint; this.color = color; this.hand = hand; }
    }

    private static final int W = 15, AL = 40, HUB = 6;
    final int cx, y, z0;
    // Abschnitte entlang z
    final int zDock, zA1, zJ1, zPult, zA2, zJ2, zBruecke, zEnd;
    int step; // 0 Schleuse, 1 Kampf 1, 2 Sprung 1, 3 Pult, 4 Kampf 2, 5 Sprung 2, 6 Konsole, 7 fertig
    private long stepAt;
    UUID boss;
    private long gone = -1;
    Phase phase = Phase.KLINGE;
    long phaseAt, holeAt, moveAt;
    private int switches;
    final List<Hole> holes = new ArrayList<>();
    private final List<int[]> jump1 = new ArrayList<>(), jump2 = new ArrayList<>();
    final List<BlockPos> levers = new ArrayList<>();
    int goodLever;
    final List<BlockPos> keys = new ArrayList<>();
    final List<Integer> order = new ArrayList<>();
    int pressed;
    long showAt = -1;
    private int shown = -1;
    private Pack crew;
    private float hurtFall = 4f;
    private final Map<UUID, Integer> seen = new HashMap<>();

    private static final DyeColor[] KEY = {DyeColor.RED, DyeColor.YELLOW, DyeColor.LIME, DyeColor.CYAN, DyeColor.BLUE, DyeColor.MAGENTA};

    private record Hole(int x, int z, int size, long open, long close) {}

    Arche(Instance in) {
        super(in);
        Werkzeug.init();
        hooks();
        cx = o.getX() + 40;
        y = o.getY();
        z0 = o.getZ() + 10;
        zDock = z0;
        zA1 = zDock + 16;
        zJ1 = zA1 + AL + 1;
        zPult = zJ1 + 40;
        zA2 = zPult + 20;
        zJ2 = zA2 + AL + 1;
        zBruecke = zJ2 + 46;
        zEnd = zBruecke + 22;
    }

    // ── Bau ─────────────────────────────────────────────────────────────

    private BlockState hull() { return r.nextInt(7) == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : r.nextInt(5) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState(); }

    private void room(int za, int zb, int w, int h, boolean floor) {
        for (int z = za; z <= zb; z++)
            for (int dx = -w; dx <= w; dx++) {
                boolean side = Math.abs(dx) == w, end = z == za || z == zb;
                if (floor) p.set(cx + dx, y, z, (dx + z) % 9 == 0 ? Blocks.IRON_BLOCK : (Math.abs(dx) % 6 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.DEEPSLATE_TILES));
                if (side) for (int k = 1; k < h; k++) p.set(cx + dx, y + k, z, k == 3 && z % 4 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : hull());
                if (end) for (int k = 1; k < h; k++) if (Math.abs(dx) > 2 || k > 4) p.set(cx + dx, y + k, z, hull());
                p.set(cx + dx, y + h, z, z % 5 == 0 && Math.abs(dx) < w - 1 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
    }

    /** Tor zu (Eisen) oder offen. */
    private void door(int z, boolean shut) {
        for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 4; k++) {
            if (shut) p.set(cx + dx, y + k, z, Blocks.IRON_BLOCK);
            else p.live(new BlockPos(cx + dx, y + k, z), Blocks.AIR.defaultBlockState());
        }
    }

    private void arena(int za) {
        room(za, za + AL, W, 14, true);
        // Rippen an den Waenden und zerbrochene Leitungen
        for (int z = za + 4; z < za + AL; z += 6)
            for (int k = 1; k < 13; k++) { p.set(cx - W + 1, y + k, z, Blocks.IRON_BARS); p.set(cx + W - 1, y + k, z, Blocks.IRON_BARS); }
        for (int z = za + 2; z < za + AL; z += 3) p.light(cx, y + 8, z, 15);
    }

    private void course(List<int[]> plats, int za, int len, int seed) {
        // Leichte Strecke: 3x3-Inseln, 2 Bloecke Luecke, hoechstens eine Stufe hoch
        room(za, za + len, 7, 10, false);
        for (int dx = -2; dx <= 2; dx++) for (int dz = 0; dz <= 3; dz++) p.set(cx + dx, y, za + dz, Blocks.IRON_BLOCK);
        int z = za + 6, h = 0, x = 0;
        java.util.Random rr = new java.util.Random(seed);
        while (z < za + len - 6) {
            x = Math.max(-4, Math.min(4, x + rr.nextInt(5) - 2));
            if (rr.nextInt(4) == 0) h = h == 0 ? 1 : 0;
            plats.add(new int[]{cx + x, y + h, z});
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.set(cx + x + dx, y + h, z + dz, dx == 0 && dz == 0 ? Blocks.SEA_LANTERN : Blocks.POLISHED_ANDESITE);
            z += 5;
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 0; dz++) p.set(cx + dx, y, za + len + dz, Blocks.IRON_BLOCK);
        for (int zz = za; zz <= za + len; zz += 4) p.light(cx, y + 6, zz, 15);
    }

    @Override
    void plan(Deque<Runnable> jobs) {
        jobs.add(() -> { room(zDock, zA1 - 1, HUB, 7, true); for (int z = zDock + 2; z < zA1; z += 3) p.light(cx, y + 5, z, 14); door(zA1 - 1, true); });
        jobs.add(() -> arena(zA1));
        jobs.add(() -> { door(zA1 + AL, true); course(jump1, zJ1, 38, 11); });
        jobs.add(() -> {
            room(zPult, zA2 - 1, 7, 7, true);
            for (int z = zPult + 3; z < zA2 - 2; z += 4) p.light(cx, y + 5, z, 14);
            levers.clear();
            for (int k = 0; k < 4; k++) for (int side : new int[]{-1, 1}) {
                BlockPos b = new BlockPos(cx + side * 6, y + 2, zPult + 4 + k * 4);
                p.set(b.getX() + side, b.getY(), b.getZ(), Blocks.POLISHED_BLACKSTONE);
                p.set(b.getX(), b.getY(), b.getZ(), Blocks.REDSTONE_LAMP);
                levers.add(b);
            }
            goodLever = r.nextInt(levers.size());
            door(zA2 - 1, true);
        });
        jobs.add(() -> arena(zA2));
        jobs.add(() -> { door(zA2 + AL, true); course(jump2, zJ2, 44, 23); });
        jobs.add(() -> {
            room(zBruecke, zEnd, 9, 9, true);
            for (int z = zBruecke + 2; z < zEnd; z += 3) p.light(cx, y + 7, z, 15);
            // Konsole mit sechs Farbtasten und Lampen darueber
            keys.clear();
            for (int k = 0; k < KEY.length; k++) {
                int x = cx - 5 + k * 2;
                p.set(x, y + 1, zEnd - 4, Blocks.POLISHED_BLACKSTONE);
                BlockPos key = new BlockPos(x, y + 2, zEnd - 4);
                p.set(key.getX(), key.getY(), key.getZ(), Blocks.CONCRETE.pick(KEY[k]));
                p.set(x, y + 5, zEnd - 2, Blocks.STAINED_GLASS.pick(DyeColor.BLACK));
                keys.add(key);
            }
            // Grosses Fenster ins All
            for (int dx = -6; dx <= 6; dx++) for (int k = 2; k <= 7; k++) p.set(cx + dx, y + k, zEnd, Blocks.TINTED_GLASS);
        });
    }

    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, zDock + 3.5); }
    @Override int minutes() { return 30; }
    @Override String info() {
        return switch (step) {
            case 0 -> "Andockschleuse";
            case 1 -> "Archenwächter, Phase " + phase.title;
            case 2, 5 -> "Sprungstrecke";
            case 3 -> "Steuerpult: finde den richtigen Hebel";
            case 4 -> "Archenwächter erwacht erneut, Phase " + phase.title;
            case 6 -> "Brückenkonsole " + pressed + "/" + order.size();
            default -> "Die Arche schweigt";
        };
    }
    @Override boolean deadlyFall() { return false; }
    @Override float fallDamage() { return hurtFall; }
    @Override boolean fallen(ServerPlayer q) { return q.getY() < y - 8; }
    @Override boolean jumpArea(ServerPlayer q) { return step == 2 || step == 5; }
    @Override int span() { return 300; }

    @Override
    Vec3 back(ServerPlayer q) {
        return switch (step) {
            case 0 -> start();
            case 1 -> new Vec3(cx + 0.5, y + 1, zA1 + 3.5);
            case 2 -> new Vec3(cx + 0.5, y + 1, zJ1 + 1.5);
            case 3 -> new Vec3(cx + 0.5, y + 1, zPult + 2.5);
            case 4 -> new Vec3(cx + 0.5, y + 1, zA2 + 3.5);
            case 5 -> new Vec3(cx + 0.5, y + 1, zJ2 + 1.5);
            default -> new Vec3(cx + 0.5, y + 1, zBruecke + 2.5);
        };
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        if (boss == null || !e.getUUID().equals(boss)) return null;
        int za = step >= 4 ? zA2 : zA1;
        if (Math.abs(e.getX() - cx) > W - 2 || e.getZ() < za + 2 || e.getZ() > za + AL - 2 || e.getY() < y - 1) return new Vec3(cx + 0.5, y + 1, za + AL / 2.0);
        return null;
    }

    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    void tick(List<ServerPlayer> inside) {
        if (inside.isEmpty()) return;
        switch (step) {
            case 0 -> dock(inside);
            case 1, 4 -> fight(inside);
            case 2, 5 -> jump(inside);
            case 3 -> { if (crew != null && age % 20 == 0) crew.done(); }
            case 6 -> console(inside);
            default -> {}
        }
        tickHoles();
        for (ServerPlayer q : inside) {
            int was = seen.getOrDefault(q.getUUID(), -1);
            if (was != step) { seen.put(q.getUUID(), step); hint(q); }
        }
    }

    private void hint(ServerPlayer q) {
        String t = switch (step) {
            case 0 -> "Die Schleuse öffnet sich gleich. Der Wächter der Arche spürt euch schon.";
            case 1, 4 -> "Achte auf die Phase: nur die passende Waffe trifft voll. Lauf aus den dunklen Feldern, bevor der Boden verschwindet.";
            case 2, 5 -> "Spring von Insel zu Insel. Wer fällt, beginnt die Strecke von vorn.";
            case 3 -> "Nur ein Hebel öffnet das Schott. Die falschen wecken die Drohnen.";
            case 6 -> "Merk dir die Lichter über der Konsole und drück die Tasten in derselben Reihenfolge.";
            default -> "";
        };
        if (!t.isEmpty()) Msg.sys(q, Msg.t(t, ChatFormatting.GRAY));
    }

    private void next(List<ServerPlayer> inside, int s) {
        step = s;
        stepAt = Tasks.tick;
        hurtFall = s == 2 || s == 5 ? 0f : 4f;
    }

    private void dock(List<ServerPlayer> inside) {
        if (stepAt == 0) { stepAt = Tasks.tick; title(inside, "DIE VERLASSENE ARCHE", ChatFormatting.DARK_AQUA, "Etwas ist an Bord geblieben."); }
        long left = stepAt + 300 - Tasks.tick;
        boolean all = inside.stream().allMatch(q -> q.getZ() > zDock + 2);
        if (left > 100 && all && players() == inside.size() && Tasks.tick - stepAt > 100) left = 0;
        if (age % 20 == 0 && left > 0) bar(inside, Msg.t("Schleuse öffnet in " + (left / 20 + 1) + " s", ChatFormatting.AQUA));
        if (left > 0) return;
        door(zA1 - 1, false);
        sound(inside, SoundEvents.PISTON_EXTEND, 1f, 0.5f);
        next(inside, 1);
        Tasks.later(40, () -> { if (!in.closed) spawnBoss(1); });
    }

    private void spawnBoss(int fight) {
        int za = fight == 1 ? zA1 : zA2;
        Vec3 at = new Vec3(cx + 0.5, y + 1, za + AL / 2.0 + 6);
        Mob b = spawn(BOSS, at, fight == 1 ? 2.0 : 2.5, 1);
        if (b == null) return;
        boss = b.getUUID();
        if (fight == 2) b.setHealth(b.getMaxHealth() * 0.8f);
        phase = Phase.KLINGE;
        switches = 0;
        phaseAt = Tasks.tick + 60;
        holeAt = Tasks.tick + 100;
        moveAt = Tasks.tick + 80;
        arm(b);
        Effects.burst(l, at.add(0, 2, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 1, 0);
        sound(in.players.isEmpty() ? List.of() : l.getPlayers(q -> Dungeons.of(q) == in), SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
    }

    void arm(Mob b) {
        b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(phase == Phase.SCHILD ? Items.NETHERITE_SWORD : phase.hand));
        b.setItemSlot(EquipmentSlot.OFFHAND, phase == Phase.SCHILD ? new ItemStack(Items.SHIELD) : ItemStack.EMPTY);
        b.setDropChance(EquipmentSlot.MAINHAND, 0);
        b.setDropChance(EquipmentSlot.OFFHAND, 0);
        if (phase == Phase.SCHILD) SHIELD.add(b.getUUID()); else SHIELD.remove(b.getUUID());
    }

    Mob boss() { return boss != null && l.getEntity(boss) instanceof Mob m && m.isAlive() ? m : null; }

    private void fight(List<ServerPlayer> inside) {
        int fight = step == 1 ? 1 : 2;
        if (boss == null) return;
        if (Dungeons.DEAD.remove(boss)) { won(inside, fight); return; }
        Mob b = boss();
        if (b == null) {
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawnBoss(fight); }
            return;
        }
        gone = -1;
        // Erster Kampf: bei der Haelfte flieht der Waechter tiefer ins Schiff
        if (fight == 1 && b.getHealth() <= b.getMaxHealth() * 0.5f) { flee(inside, b); return; }
        int period = fight == 1 ? 400 : 280;
        if (Tasks.tick >= phaseAt) {
            switches++;
            Phase was = phase;
            if (was != Phase.SCHILD && switches % 3 == 0) { phase = Phase.SCHILD; phaseAt = Tasks.tick + 120; }
            else {
                Phase[] w = {Phase.KLINGE, Phase.BEIL, Phase.BOGEN};
                Phase n;
                do n = w[r.nextInt(3)]; while (n == was);
                phase = n;
                phaseAt = Tasks.tick + period;
            }
            arm(b);
            if (phase == Phase.SCHILD) for (int i = 0; i < 1 + players() / 2; i++) spawn("wrack_drone", b.position().add(r.nextInt(7) - 3, 2, r.nextInt(7) - 3), 0.8, 1);
            for (ServerPlayer q : inside) Msg.title(q, Msg.t(phase.title.toUpperCase(), phase.color, ChatFormatting.BOLD), Msg.t(phase.hint, ChatFormatting.GRAY), 2, 30, 8);
            sound(inside, SoundEvents.BEACON_POWER_SELECT, 1f, phase == Phase.SCHILD ? 0.6f : 1.2f);
            Effects.burst(l, b.position().add(0, 2, 0), Effects.dust(0x9B5CFF, 2f), 40, 1.2, 0);
        }
        if (age % 20 == 0) {
            long s = Math.max(0, (phaseAt - Tasks.tick) / 20);
            bar(inside, Component.empty().append(Msg.t("Phase " + phase.title, phase.color, ChatFormatting.BOLD)).append(Msg.t(": " + phase.hint + " (" + s + " s)", ChatFormatting.GRAY)));
        }
        if (phase == Phase.SCHILD) Effects.ring(l, b.position().add(0, 1.2, 0), 2.2, Effects.dust(0xC080FF, 1.4f), 14);
        // Leerenloecher: unter einem Spieler und zufaellig in der Halle
        if (Tasks.tick >= holeAt) {
            holeAt = Tasks.tick + (fight == 1 ? 140 : 100) - Math.min(40, 6 * (players() - 1));
            int za = fight == 1 ? zA1 : zA2;
            ServerPlayer t = inside.get(r.nextInt(inside.size()));
            hole(t.getBlockX(), t.getBlockZ(), fight == 2 && r.nextInt(3) == 0 ? 2 : 1);
            for (int i = 0; i < 1 + fight + players() / 2; i++) hole(cx - W + 3 + r.nextInt(2 * W - 5), za + 3 + r.nextInt(AL - 5), 1);
            sound(inside, SoundEvents.WITHER_SHOOT, 0.7f, 0.6f);
        }
        if (Tasks.tick >= moveAt) attack(inside, b, fight);
    }

    /** Angriff der Phase. */
    private void attack(List<ServerPlayer> inside, Mob b, int fight) {
        ServerPlayer t = inside.get(r.nextInt(inside.size()));
        double pow = rank.power * (fight == 1 ? 1 : 1.25);
        switch (phase) {
            case KLINGE -> {
                // Ansturm auf einen Spieler
                moveAt = Tasks.tick + 100;
                Vec3 dir = t.position().subtract(b.position()).multiply(1, 0, 1).normalize();
                Msg.actionbar(t, Msg.t("Der Wächter stürmt auf dich zu!", ChatFormatting.RED, ChatFormatting.BOLD));
                sound(inside, SoundEvents.RAVAGER_ROAR, 0.8f, 1.3f);
                Tasks.later(16, () -> {
                    Mob m = boss();
                    if (m == null) return;
                    push(m, dir.scale(1.9).add(0, 0.25, 0));
                    Tasks.later(8, () -> {
                        Mob mm = boss();
                        if (mm == null) return;
                        Effects.burst(l, mm.position().add(0, 1, 0), ParticleTypes.SWEEP_ATTACK, 8, 1.2, 0);
                        for (ServerPlayer q : inside) if (q.isAlive() && q.distanceToSqr(mm) < 3.2 * 3.2) hurt(q, 4 + pow * 0.9);
                    });
                });
            }
            case BEIL -> {
                // Bodenstoss: Ring um den Waechter
                moveAt = Tasks.tick + 80;
                Effects.ring(l, b.position().add(0, 0.2, 0), 5.5, ParticleTypes.CRIT, 40);
                sound(inside, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.7f);
                Tasks.later(14, () -> {
                    Mob m = boss();
                    if (m == null) return;
                    Effects.ring(l, m.position().add(0, 0.2, 0), 5.5, ParticleTypes.EXPLOSION, 14);
                    for (ServerPlayer q : inside) if (q.isAlive() && q.distanceToSqr(m) < 6 * 6 && q.onGround()) { hurt(q, 3 + pow * 0.8); push(q, q.position().subtract(m.position()).normalize().scale(0.9).add(0, 0.6, 0)); }
                });
            }
            case BOGEN -> {
                // Pfeilsalve auf alle
                moveAt = Tasks.tick + 50;
                sound(inside, SoundEvents.ARROW_SHOOT, 1f, 0.7f);
                for (ServerPlayer q : inside) for (int i = 0; i < 3; i++) {
                    Arrow a = EntityTypes.ARROW.create(l, EntitySpawnReason.MOB_SUMMONED);
                    if (a == null) continue;
                    Vec3 from = b.position().add(0, 2.4, 0);
                    a.setPos(from.x, from.y, from.z);
                    a.setOwner(b);
                    a.setBaseDamage(1.5 + pow * 0.35);
                    a.pickup = AbstractArrow.Pickup.DISALLOWED;
                    Vec3 d = q.position().add(0, 1, 0).subtract(from);
                    a.shoot(d.x, d.y + d.length() * 0.06, d.z, 1.9f, 6f);
                    a.addTag("fs_inst:" + in.gate.id);
                    l.addFreshEntity(a);
                }
            }
            case SCHILD -> moveAt = Tasks.tick + 40;
        }
    }

    private void flee(List<ServerPlayer> inside, Mob b) {
        Effects.burst(l, b.position().add(0, 1.5, 0), ParticleTypes.REVERSE_PORTAL, 80, 1.2, 0.2);
        sound(inside, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.5f);
        b.discard();
        Dungeons.DEAD.remove(boss);
        boss = null;
        clearHoles();
        title(inside, "DER WÄCHTER FLIEHT", ChatFormatting.DARK_AQUA, "Tiefer ins Schiff. Folgt ihm.");
        xp(inside, 60, "Archenwächter vertrieben");
        door(zA1 + AL, false);
        next(inside, 2);
    }

    private void won(List<ServerPlayer> inside, int fight) {
        boss = null;
        clearHoles();
        title(inside, "DER WÄCHTER FÄLLT", ChatFormatting.GOLD, "Die Brücke liegt vor euch.");
        xp(inside, 120, "Archenwächter bezwungen");
        chest(new BlockPos(cx - 4, y + 1, zA2 + AL - 3), 0);
        chest(new BlockPos(cx + 4, y + 1, zA2 + AL - 3), 0);
        door(zA2 + AL, false);
        next(inside, 5);
    }

    // ── Leerenloecher ───────────────────────────────────────────────────

    void hole(int x, int z, int half) {
        int za = step >= 4 ? zA2 : zA1;
        x = Math.max(cx - W + 2 + half, Math.min(cx + W - 2 - half, x));
        z = Math.max(za + 2 + half, Math.min(za + AL - 2 - half, z));
        for (Hole h : holes) if (Math.abs(h.x - x) <= h.size + half && Math.abs(h.z - z) <= h.size + half) return;
        holes.add(new Hole(x, z, half, Tasks.tick + 30, Tasks.tick + 30 + 120));
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) p.live(new BlockPos(x + dx, y, z + dz), Blocks.CRYING_OBSIDIAN.defaultBlockState());
    }

    private void tickHoles() {
        if (holes.isEmpty()) return;
        for (int i = holes.size() - 1; i >= 0; i--) {
            Hole h = holes.get(i);
            if (Tasks.tick < h.open) {
                if (age % 5 == 0) l.sendParticles(ParticleTypes.REVERSE_PORTAL, h.x + 0.5, y + 1.1, h.z + 0.5, 6, h.size + 0.3, 0.05, h.size + 0.3, 0.02);
                continue;
            }
            if (Tasks.tick == h.open) for (int dx = -h.size; dx <= h.size; dx++) for (int dz = -h.size; dz <= h.size; dz++) p.live(new BlockPos(h.x + dx, y, h.z + dz), Blocks.AIR.defaultBlockState());
            if (Tasks.tick < h.close) { if (age % 10 == 0) l.sendParticles(ParticleTypes.PORTAL, h.x + 0.5, y, h.z + 0.5, 10, h.size + 0.2, 0.3, h.size + 0.2, 0.3); continue; }
            close(h);
            holes.remove(i);
        }
    }

    private void close(Hole h) {
        for (int dx = -h.size; dx <= h.size; dx++) for (int dz = -h.size; dz <= h.size; dz++) p.live(new BlockPos(h.x + dx, y, h.z + dz), Blocks.DEEPSLATE_TILES.defaultBlockState());
    }

    private void clearHoles() { for (Hole h : holes) close(h); holes.clear(); }

    // ── Sprungstrecken ──────────────────────────────────────────────────

    private void jump(List<ServerPlayer> inside) {
        int za = step == 2 ? zJ1 : zJ2, len = step == 2 ? 38 : 44;
        boolean all = inside.stream().allMatch(q -> q.getZ() > za + len - 4 && q.getY() > y - 1);
        if (!all) return;
        xp(inside, 40, "Sprungstrecke");
        if (step == 2) {
            door(zPult - 1, false);
            next(inside, 3);
        } else {
            next(inside, 6);
            newOrder();
        }
    }

    // ── Steuerpult ──────────────────────────────────────────────────────

    @Override
    public boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        if (step == 3) {
            int i = levers.indexOf(pos);
            if (i < 0) return false;
            if (i == goodLever) {
                p.live(pos, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true));
                List<ServerPlayer> inside = l.getPlayers(x -> Dungeons.of(x) == in);
                sound(inside, SoundEvents.IRON_DOOR_OPEN, 1f, 0.6f);
                title(inside, "SCHOTT OFFEN", ChatFormatting.GREEN, "Der Reaktor erwacht.");
                door(zA2 - 1, false);
                next(inside, 4);
                Tasks.later(60, () -> { if (!in.closed) spawnBoss(2); });
            } else {
                Effects.burst(l, Special.at(pos).add(0, 0.5, 0), ParticleTypes.SMOKE, 12, 0.3, 0.02);
                Msg.actionbar(q, Msg.t("Falscher Hebel. Die Drohnen erwachen.", ChatFormatting.RED));
                Msg.privateSound(q, SoundEvents.VILLAGER_NO, 0.8f, 0.7f);
                if (crew == null || crew.done()) crew = new Pack();
                for (int k = 0; k < 2; k++) crew.add(spawn("wrack_drone", Special.at(pos).add(0, 1, 0), 0.7, 1));
            }
            return true;
        }
        if (step == 6) {
            int i = keys.indexOf(pos);
            if (i < 0) return false;
            if (showAt >= 0) { Msg.actionbar(q, Msg.t("Erst die Lichter ansehen.", ChatFormatting.YELLOW)); return true; }
            List<ServerPlayer> inside = l.getPlayers(x -> Dungeons.of(x) == in);
            if (order.get(pressed) == i) {
                pressed++;
                lamp(i, true);
                Tasks.later(8, () -> lamp(i, false));
                sound(inside, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 0.6f + i * 0.15f);
                if (pressed >= order.size()) done(inside);
            } else {
                pressed = 0;
                sound(inside, SoundEvents.ANVIL_LAND, 0.6f, 0.6f);
                bar(inside, Msg.t("Falsche Taste. Die Folge beginnt von vorn.", ChatFormatting.RED, ChatFormatting.BOLD));
                for (int k = 0; k < 1 + players() / 2; k++) spawn(k % 2 == 0 ? "wrack_crew" : "wrack_drone", new Vec3(cx + r.nextInt(11) - 5 + 0.5, y + 1, zBruecke + 4.5), 0.8, 1);
                showAt = Tasks.tick + 30;
                shown = -1;
            }
            return true;
        }
        return false;
    }

    // ── Brueckenkonsole ─────────────────────────────────────────────────

    private void newOrder() {
        order.clear();
        int n = 5 + Math.min(2, players() / 2);
        for (int i = 0; i < n; i++) order.add(r.nextInt(KEY.length));
        pressed = 0;
        showAt = Tasks.tick + 60;
        shown = -1;
    }

    private void lamp(int i, boolean on) {
        BlockPos b = new BlockPos(cx - 5 + i * 2, y + 5, zEnd - 2);
        p.live(b, (on ? Blocks.STAINED_GLASS.pick(KEY[i]) : Blocks.STAINED_GLASS.pick(DyeColor.BLACK)).defaultBlockState());
        if (on) l.sendParticles(Effects.dust(KEY[i].getTextureDiffuseColor(), 1.6f), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0);
    }

    private void console(List<ServerPlayer> inside) {
        if (showAt >= 0 && Tasks.tick >= showAt) {
            // Folge zeigen: alle 16 Takte ein Licht
            int k = (int) ((Tasks.tick - showAt) / 16);
            if (k != shown) {
                if (shown >= 0 && shown < order.size()) lamp(order.get(shown), false);
                shown = k;
                if (k < order.size()) { lamp(order.get(k), true); sound(inside, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 0.6f + order.get(k) * 0.15f); }
                else { showAt = -1; bar(inside, Msg.t("Jetzt ihr: drückt die Tasten in dieser Folge.", ChatFormatting.AQUA)); }
            }
        }
        if (age % 400 == 0 && age > 0) for (int k = 0; k < 1 + players() / 2; k++) spawn("wrack_crew", new Vec3(cx + r.nextInt(11) - 5 + 0.5, y + 1, zBruecke + 3.5), 0.8, 1);
    }

    private void done(List<ServerPlayer> inside) {
        step = 7;
        title(inside, "DIE ARCHE ERWACHT", ChatFormatting.GOLD, "Die Steuerung gehört euch.");
        sound(inside, SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
        xp(inside, 80, "Brückenkonsole");
        chest(new BlockPos(cx - 6, y + 1, zEnd - 6), 0);
        chest(new BlockPos(cx + 6, y + 1, zEnd - 6), 0);
        in.finish(new BlockPos(cx, y + 1, zBruecke + 6));
    }

    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        switch (step) {
            case 0 -> { stepAt = Tasks.tick - 400; return "Schleuse geöffnet."; }
            case 1 -> { Mob b = boss(); if (b != null) b.setHealth(b.getMaxHealth() * 0.45f); return "Wächter auf die Hälfte."; }
            case 2, 5 -> { for (ServerPlayer q : inside) q.teleportTo(l, cx + 0.5, y + 1, (step == 2 ? zJ1 + 36 : zJ2 + 42) + 0.5, java.util.Set.of(), 0f, 0f, true); return "Ans Ende der Sprungstrecke."; }
            case 3 -> { touch(target, levers.get(goodLever), false); return "Richtiger Hebel gezogen."; }
            case 4 -> { Mob b = boss(); if (b != null) { SHIELD.remove(b.getUUID()); b.kill(l); } return "Wächter bezwungen."; }
            case 6 -> { done(inside); return "Konsole gelöst."; }
            default -> { return null; }
        }
    }

    @Override String adminSolve(ServerPlayer target, List<ServerPlayer> inside) { return step == 3 || step == 6 ? adminSkip(target, inside) : null; }

    @Override void close() { clearHoles(); if (boss != null) SHIELD.remove(boss); }

    // ── Waffenphasen: Schaden je Waffe ──────────────────────────────────

    private static boolean hooked;
    /** Waechter in der Schild-Phase: nimmt keinen Schaden. */
    private static final java.util.Set<UUID> SHIELD = new java.util.HashSet<>();

    private static void hooks() {
        if (hooked) return;
        hooked = true;
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !SHIELD.contains(e.getUUID()) || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (taken <= 0 || !e.entityTags().contains("fs_id:" + BOSS) || !(e instanceof Mob m) || !m.isAlive()) return;
            Instance i = null;
            for (Instance x : Dungeons.all()) if (x.special instanceof Arche) { i = x; if (((Arche) x.special).boss != null && ((Arche) x.special).boss.equals(m.getUUID())) break; }
            if (i == null || !(i.special instanceof Arche a)) return;
            boolean arrow = src.getDirectEntity() instanceof AbstractArrow;
            ItemStack hand = src.getEntity() instanceof LivingEntity le ? le.getMainHandItem() : ItemStack.EMPTY;
            boolean right = switch (a.phase) {
                case KLINGE -> !arrow && hand.is(ItemTags.SWORDS);
                case BEIL -> !arrow && hand.is(ItemTags.AXES);
                case BOGEN -> arrow;
                case SCHILD -> false;
            };
            if (right) {
                m.setHealth(Math.max(1f, m.getHealth() - taken * 0.6f));
                a.l.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + 1.6, m.getZ(), 8, 0.4, 0.4, 0.4, 0.2);
            } else {
                m.setHealth(Math.min(m.getMaxHealth(), m.getHealth() + taken * 0.65f));
                a.l.sendParticles(ParticleTypes.ENCHANTED_HIT, m.getX(), m.getY() + 1.6, m.getZ(), 4, 0.4, 0.4, 0.4, 0.1);
            }
        });
    }
}
