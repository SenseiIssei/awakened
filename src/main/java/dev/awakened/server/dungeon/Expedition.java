package dev.awakened.server.dungeon;

import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Expedition: langer, schwerer Dungeon aus vielen grossen Abschnitten, die
 * nacheinander aufgehen. Jeder Abschnitt hat eine eigene Aufgabe, die man
 * selbst herausfinden muss. Wer faellt, verliert ein Leben.
 */
final class Expedition extends Special {
    static final int PITCH = 104, COLS = 5;

    final Scene scene;
    final List<Sector> sectors = new ArrayList<>();
    /** Bauauftraege je Abschnitt, gebaut wird erst, wenn jemand in die Naehe kommt. */
    private final List<Deque<Runnable>> queues = new ArrayList<>();
    int cur;
    /** Geschaffter Abschnitt, dessen Ausgang noch aufgehen muss. */
    private Sector door;

    Expedition(Instance in) {
        super(in);
        scene = new Scene(p, th, r);
    }

    static void init() {
        AttackBlockCallback.EVENT.register((pl, level, hand, pos, dir) -> {
            if (!(pl instanceof ServerPlayer sp) || level.dimension() != Instances.DUNGEON) return InteractionResult.PASS;
            Instance i = Dungeons.of(sp);
            return i != null && i.special instanceof Expedition e && e.touch(sp, pos, true) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((pl, level, hand, hit) -> {
            if (!(pl instanceof ServerPlayer sp) || hand != InteractionHand.MAIN_HAND || level.dimension() != Instances.DUNGEON) return InteractionResult.PASS;
            Instance i = Dungeons.of(sp);
            return i != null && i.special instanceof Expedition e && e.touch(sp, hit.getBlockPos(), false) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }

    /** Schlag oder Klick auf einen Block des aktuellen Abschnitts. */
    private boolean touch(ServerPlayer q, BlockPos pos, boolean hit) {
        if (in.cleared || cur >= sectors.size() || q.isSpectator()) return false;
        return sectors.get(cur).touch(q, pos, hit);
    }

    // ── Grundriss ───────────────────────────────────────────────────────

    @Override
    void plan(Deque<Runnable> jobs) {
        int n = tier() == 0 ? 4 : tier() == 1 ? 6 : 6 + tier(); // F 4, E 6, D 8 ... SSS 14
        List<String> pool = new ArrayList<>(), types = new ArrayList<>();
        types.add("VORHALLE");
        String last = "";
        while (types.size() < n - 1) {
            if (pool.isEmpty()) {
                pool.addAll(List.of("STURM", "NESTER", "SIEGEL", "FALLEN", "SCHLUCHT", "HALTEN", "LICHTER", "FINSTER", "FLUCHT", "LEITERN", "GRAT"));
                if (in.kind == Gate.Kind.PARKOUR) { pool.removeAll(List.of("STURM", "NESTER", "HALTEN")); pool.addAll(List.of("SCHLUCHT", "FALLEN", "LEITERN", "GRAT", "LEITERN")); }
            }
            boolean mid = types.size() == n / 2 || (n > 10 && types.size() == n - 3);
            String t = mid ? "WAECHTER" : pool.remove(r.nextInt(pool.size()));
            if (t.equals(last)) continue;
            types.add(t);
            last = t;
        }
        types.add("BOSS");
        int y = o.getY() + 12;
        for (int i = 0; i < n; i++) {
            int row = i / COLS, k = i % COLS, col = row % 2 == 0 ? k : COLS - 1 - k;
            int cx = o.getX() + 60 + col * PITCH, cz = o.getZ() + 60 + row * PITCH;
            Direction out = i == n - 1 ? null : (i + 1) / COLS != row ? Direction.SOUTH : row % 2 == 0 ? Direction.EAST : Direction.WEST;
            Direction inD = i == 0 ? null : sectors.get(i - 1).outDir;
            if (i > 0) y = Math.max(o.getY() - 4, Math.min(o.getY() + 60, y + sectors.get(i - 1).a.hub + r.nextInt(17) - 8));
            // Der Schacht fuehrt hinauf: sein Boden liegt tief genug
            if (types.get(i).equals("LEITERN")) y = Math.min(y, o.getY() + 60 - Sector.shaft(tier()));
            Sector s = Sector.create(types.get(i), this, i, new BlockPos(cx, y, cz), inD, out);
            sectors.add(s);
        }
        for (int i = 0; i < n; i++) {
            Sector s = sectors.get(i);
            Deque<Runnable> q = new ArrayDeque<>();
            scene.shell(q, s.a);
            s.plan(q);
            if (i > 0) {
                // Erst jetzt stehen beide Waende: den Gang hindurchtreiben und das Tor davor setzen.
                Sector pv = sectors.get(i - 1);
                scene.tunnel(q, pv.outPort, s.inPort, pv.outDir);
                q.add(() -> {
                    for (BlockPos b : Scene.door(pv.outPort, pv.outDir, 2)) p.set(b, Blocks.STAINED_GLASS.pick(DyeColor.RED));
                });
            }
            queues.add(q);
        }
        // Zum Betreten reichen die ersten beiden Abschnitte.
        jobs.addAll(queues.get(0));
        queues.get(0).clear();
        jobs.addAll(queues.get(1));
        queues.get(1).clear();
    }

    @Override int span() { return 620; }
    @Override int emptySeconds() { return 150; }
    @Override int minutes() { return 4 + sectors.size() * 4 + (int) sectors.stream().filter(Sector::stays).count() * 4; }
    @Override Vec3 start() { return sectors.get(Math.min(cur, sectors.size() - 1)).checkpoint(); }
    @Override
    float startYaw() {
        Sector s = sectors.get(Math.min(cur, sectors.size() - 1));
        Direction d = s.inDir != null ? s.inDir : s.outDir;
        return d == null ? 0 : d.toYRot();
    }
    @Override String info() { return "Abschnitt " + Math.min(cur + 1, sectors.size()) + "/" + sectors.size() + (cur < sectors.size() ? sectors.get(cur).status() : ""); }
    // ── Ablauf ──────────────────────────────────────────────────────────

    @Override
    boolean fallen(ServerPlayer q) {
        Sector s = sectorAt(q);
        return s != null ? s.fallen(q) : q.getY() < o.getY() - 22;
    }

    @Override
    Vec3 back(ServerPlayer q) {
        Sector s = sectorAt(q);
        return s != null && s.idx <= cur ? s.back(q) : start();
    }

    @Override boolean earned(BlockPos b) { for (Sector s : sectors) if (s.a.contains(b.getX(), b.getY(), b.getZ())) return s.idx < cur || s.entered && s.opened(b); return false; }
    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        if (cur >= sectors.size()) return null;
        Sector s = sectors.get(cur);
        int bx = e.getBlockX(), bz = e.getBlockZ();
        boolean in = s.a.contains(e.getX(), e.getY(), e.getZ()) && (s.a.in(bx, bz) || s.a.in(bx + 1, bz) || s.a.in(bx - 1, bz) || s.a.in(bx, bz + 1) || s.a.in(bx, bz - 1)) && e.getY() > s.a.y - 1 && e.getY() < s.a.ceil(bx, bz) + 1;
        if (in || s.stays()) return null;
        BlockPos b = s.a.random(r, 0.6);
        for (int k = 0; k < 20 && !l.getBlockState(b).getCollisionShape(l, b).isEmpty(); k++) b = s.a.random(r, 0.6);
        return Vec3.atBottomCenterOf(b);
    }
    @Override VoidFloor pit(ServerPlayer q) { Sector s = sectorAt(q); return s != null && s.idx <= cur ? s.pit() : null; }
    @Override boolean jumpArea(ServerPlayer q) { Sector s = sectorAt(q); return s != null && s.idx == cur && s.jump(); }
    @Override float fallDamage() { return 3f + tier(); }

    Sector sectorAt(ServerPlayer q) {
        for (Sector s : sectors) if (s.a.contains(q.getX(), q.getY(), q.getZ())) return s;
        // Tief gefallen: der Abschnitt ueber oder unter dem Spieler
        for (Sector s : sectors) if (Math.abs(q.getX() - s.a.cx) <= s.a.rx + 1 && Math.abs(q.getZ() - s.a.cz) <= s.a.rz + 1 && q.getY() < s.a.y) return s;
        return null;
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        for (int i = 0; i <= Math.min(cur + 2, sectors.size() - 1); i++) {
            Deque<Runnable> q = queues.get(i);
            if (q.isEmpty()) continue;
            q.poll().run();
            // Der Abschnitt, der als Naechstes gebraucht wird, hat Vorrang.
            if (i <= cur && !q.isEmpty()) q.poll().run();
            break;
        }
        if (cur >= sectors.size()) return;
        // Erst wenn der Abschnitt fertig gebaut ist, geht das Tor dorthin auf.
        if (!queues.get(cur).isEmpty()) return;
        if (door != null) { dissolve(door.outPort, door.outDir); door = null; }
        Sector s = sectors.get(cur);
        s.age++;
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer q : inside) if (!q.isSpectator() && s.a.contains(q.getX(), q.getY(), q.getZ())) here.add(q);
        if (!s.entered) {
            boolean deep = false;
            for (ServerPlayer q : here) if (s.deep(q)) deep = true;
            if (deep) {
                s.entered = true;
                if (s.seals()) {
                    // Alle mitnehmen, dann faellt das Tor zu.
                    for (ServerPlayer q : inside) if (!here.contains(q)) { Vec3 c = s.checkpoint(); q.teleportTo(l, c.x, c.y, c.z, java.util.Set.of(), q.getYRot(), q.getXRot(), true); q.fallDistance = 0; here.add(q); }
                    gate(s.inPort, s.inDir, true);
                }
                s.enter(here);
            }
        } else if (s.seals() && age % 10 == 0) {
            // Nachzuegler vor dem geschlossenen Tor
            for (ServerPlayer q : inside) if (!here.contains(q) && sectorAt(q) == null) { Vec3 c = s.checkpoint(); q.teleportTo(l, c.x, c.y, c.z, java.util.Set.of(), q.getYRot(), q.getXRot(), true); q.fallDistance = 0; }
        }
        if (s.entered && !s.done) s.tick(here);
        if (s.done && cur == s.idx) advance(s, inside);
    }

    private void advance(Sector s, List<ServerPlayer> inside) {
        for (Sector.Cleanup c : s.cleanup) c.run();
        if (s.seals() && s.inDir != null) gate(s.inPort, s.inDir, false);
        xp(inside, 30 + 4 * s.idx, "Abschnitt");
        for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.3f);
        cur++;
        if (s.outDir == null) return;
        sound(inside, SoundEvents.END_PORTAL_SPAWN, 0.5f, 1.6f);
        door = s;
        for (ServerPlayer q : inside) Msg.title(q, Msg.t(Msg.roman(cur), ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty(), 5, 25, 10);
    }

    /** Eingang hinter den Spielern schliessen oder oeffnen. */
    private void gate(BlockPos port, Direction inD, boolean shut) {
        if (inD == null) return;
        for (BlockPos b : Scene.door(port, inD.getOpposite(), 1)) p.live(b, (shut ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState());
        l.playSound(null, port, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.6f);
    }

    /** Ausgangstor zerfaellt von unten nach oben. */
    void dissolve(BlockPos port, Direction d) {
        for (BlockPos b : Scene.door(port, d, 2)) {
            int k = b.getY() - port.getY();
            Tasks.later(k * 3 + r.nextInt(4), () -> {
                if (in.closed) return;
                p.live(b, Blocks.AIR.defaultBlockState());
                l.sendParticles(ParticleTypes.CRIMSON_SPORE, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
            });
        }
        l.playSound(null, port, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
    }

    /** Admin: Abschnitt als geschafft werten und zum naechsten springen (Endkampf nicht). */
    @Override
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) {
        if (cur >= sectors.size() - 1) return null;
        skip(target);
        return "Abschnitt " + (cur + 1) + " übersprungen";
    }

    void skip(ServerPlayer q) {
        if (cur >= sectors.size() - 1) return;
        for (int i = cur; i <= cur + 1; i++) while (!queues.get(i).isEmpty()) queues.get(i).poll().run();
        Sector s = sectors.get(cur);
        for (Mob m : l.getEntitiesOfClass(Mob.class, in.region(), x -> x.entityTags().contains("fs_inst:" + in.gate.id))) m.discard();
        s.entered = true;
        s.done = true;
        Vec3 v = sectors.get(cur + 1).checkpoint();
        q.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), q.getYRot(), 0, true);
    }

    // ── Werkzeuge fuer Abschnitte ───────────────────────────────────────

    /** Gegner an einer freien Stelle, nicht direkt neben Spielern. */
    Mob place(Sector s, String id, double extra) {
        BlockPos at = null;
        for (int t = 0; t < 24; t++) {
            BlockPos b = s.a.random(r, 0.85);
            if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty() || !l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty() || l.getBlockState(b.below()).isAir()) continue;
            boolean close = false;
            for (ServerPlayer q : l.getPlayers(q -> !q.isSpectator())) if (q.distanceToSqr(Vec3.atBottomCenterOf(b)) < 49) close = true;
            if (!close || t > 16) { at = b; break; }
        }
        if (at == null) at = new BlockPos(s.a.cx, s.a.y + 1, s.a.cz);
        return spawn(id, Vec3.atBottomCenterOf(at), extra * (0.9 + 0.025 * s.idx), 1);
    }

    /** Zerstoerbarer Kern (Nest, Bann-Saeule): Schlaege zaehlen, kein Abbauen. */
    final class Core {
        final BlockPos pos;
        final Block block;
        int hp;
        private final int max;
        private final Map<UUID, Long> last = new HashMap<>();
        boolean dead;

        Core(BlockPos pos, Block block, int hp) { this.pos = pos; this.block = block; this.hp = max = hp; }

        void raise() {
            p.live(pos, block.defaultBlockState());
            p.live(pos.above(), block.defaultBlockState());
            p.live(pos.above(2), th.light.defaultBlockState());
        }

        boolean at(BlockPos b) { return !dead && b.getX() == pos.getX() && b.getZ() == pos.getZ() && b.getY() >= pos.getY() && b.getY() <= pos.getY() + 2; }

        void hit(ServerPlayer q) {
            Long t = last.get(q.getUUID());
            if (dead || t != null && Tasks.tick - t < 8) return;
            last.put(q.getUUID(), Tasks.tick);
            hp -= q.getAttackStrengthScale(0.5f) > 0.8f ? 2 : 1;
            q.resetAttackStrengthTicker();
            l.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 14, 0.5, 0.8, 0.5, 0.1);
            l.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 0.6f + 0.9f * (1 - Math.max(0, hp) / (float) max));
            if (hp > 0) return;
            dead = true;
            for (int k = 0; k < 3; k++) p.live(pos.above(k), Blocks.AIR.defaultBlockState());
            Effects.burst(l, Vec3.atCenterOf(pos.above()), ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
            l.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2f, 0.9f);
        }
    }
}
