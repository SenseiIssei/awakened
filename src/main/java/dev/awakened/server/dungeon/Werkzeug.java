package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Block;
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
import java.util.function.Supplier;

/** Gemeinsames fuer Belagerung, Eskorte, Wand und Jagd: Bedienbloecke, Scheitern, Trupps, Marsch, Modelle, Bosse. */
final class Werkzeug {
    private Werkzeug() {}

    // ── Bedienbare Bloecke ──────────────────────────────────────────────

    /** Bauart, in der Bloecke auf Schlag oder Klick reagieren. */
    interface Touch { boolean touch(ServerPlayer q, BlockPos pos, boolean hit); }

    private static boolean ready;

    /** Einmal anmelden (beim ersten Dungeon dieser Arten). */
    static void init() {
        if (ready) return;
        ready = true;
        AttackBlockCallback.EVENT.register((pl, level, hand, pos, dir) -> pl instanceof ServerPlayer sp && level.dimension() == Instances.DUNGEON && call(sp, pos, true) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((pl, level, hand, hit) -> pl instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND && level.dimension() == Instances.DUNGEON && call(sp, hit.getBlockPos(), false) ? InteractionResult.SUCCESS : InteractionResult.PASS);
    }

    private static boolean call(ServerPlayer q, BlockPos pos, boolean hit) {
        if (q.isSpectator()) return false;
        Instance i = Dungeons.of(q);
        return i != null && !i.cleared && !i.closed && i.special instanceof Touch t && t.touch(q, pos.immutable(), hit);
    }

    // ── Scheitern ───────────────────────────────────────────────────────

    /** Der Lauf ist verloren: wie eine abgelaufene Zeit, alle hinaus. */
    static void fail(Special s, List<ServerPlayer> inside, String why) {
        Instance in = s.in;
        for (ServerPlayer q : inside) {
            Msg.title(q, Msg.t("Gescheitert", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(why, ChatFormatting.GRAY), 10, 60, 20);
            Msg.privateSound(q, SoundEvents.WITHER_DEATH, 0.6f, 0.7f);
        }
        Msg.broadcast(s.l.getServer(), Msg.sys(in.gate.label() + ": " + why + (Cfg.I.gates.oneTry ? " Das Gate bleibt für andere offen." : " Das Gate bleibt offen.")));
        // Erst nach diesem Takt: die Schleife der Instanz laeuft noch ueber die Spieler.
        Tasks.later(1, () -> {
            if (in.closed || in.cleared) return;
            if (Cfg.I.gates.oneTry) {
                for (ServerPlayer q : s.l.getServer().getPlayerList().getPlayers()) if (in.knows(q.getUUID())) in.gate.over.add(q.getUUID().toString());
                Gates.save();
            }
            in.close(true);
        });
    }

    // ── Trupps ──────────────────────────────────────────────────────────

    /** Gegner, die besiegt werden muessen. Entladen zaehlt nicht als besiegt. */
    static final class Troop {
        private final Special s;
        private final Map<UUID, Vec3> last = new HashMap<>();
        private final Map<UUID, Long> missing = new HashMap<>();
        final Set<UUID> alive = new HashSet<>();
        int total, slain;

        Troop(Special s) { this.s = s; }

        Mob add(Mob m) {
            if (m != null) { alive.add(m.getUUID()); last.put(m.getUUID(), m.position()); total++; }
            return m;
        }

        /** Aufraeumen; liefert die Zahl der noch Lebenden. */
        int update() {
            int before = alive.size();
            alive.removeIf(id -> {
                // Ein Gegner kann in zwei Trupps stehen: erst spaeter vergessen.
                if (Dungeons.DEAD.contains(id)) { Tasks.later(40, () -> Dungeons.DEAD.remove(id)); return true; }
                Entity e = s.l.getEntity(id);
                if (e != null) { missing.remove(id); last.put(id, e.position()); return e.isRemoved(); }
                if (!s.l.isPositionEntityTicking(BlockPos.containing(last.get(id)))) return false;
                return Tasks.tick - missing.computeIfAbsent(id, k -> Tasks.tick) > 100;
            });
            slain += before - alive.size();
            return alive.size();
        }

        boolean done() { return update() == 0; }

        List<Mob> mobs() {
            List<Mob> out = new ArrayList<>();
            for (UUID id : alive) if (s.l.getEntity(id) instanceof Mob m && m.isAlive()) out.add(m);
            return out;
        }

        /** Zuletzt gesehene Stelle eines Gegners, den es gerade nicht gibt (entladen). */
        List<Vec3> lost() {
            List<Vec3> out = new ArrayList<>();
            for (UUID id : alive) if (s.l.getEntity(id) == null) out.add(last.get(id));
            return out;
        }

        void drop(Mob m) { alive.remove(m.getUUID()); m.discard(); }

        /** Rest loest sich auf. */
        void vanish() {
            for (Mob m : mobs()) { Effects.burst(s.l, m.position().add(0, 1, 0), ParticleTypes.POOF, 12, 0.4, 0.02); m.discard(); }
            alive.clear();
        }
    }

    // ── Marsch ──────────────────────────────────────────────────────────

    /** Naechster kaempfender Spieler in der Naehe oder null. */
    static ServerPlayer near(Entity e, double r, List<ServerPlayer> ps) {
        ServerPlayer best = null;
        double bd = r * r;
        for (ServerPlayer q : ps) {
            if (!Hits.fighter(q) || Math.abs(q.getY() - e.getY()) > 6) continue;
            double d = q.distanceToSqr(e);
            if (d < bd) { bd = d; best = q; }
        }
        return best;
    }

    /**
     * Fuehrt einen Gegner geradeaus zum Ziel (jeden Takt aufrufen). Spieler in
     * der Naehe gehen vor. Liefert true, wenn er am Ziel steht.
     */
    static boolean march(Mob m, Vec3 goal, double reach, double notice, double speed, List<ServerPlayer> ps) {
        Tracked t = Mobs.get(m);
        if (notice > 0 && near(m, notice, ps) != null) { if (t != null) t.mem.remove("march"); return false; }
        double dx = goal.x - m.getX(), dz = goal.z - m.getZ(), d = Math.sqrt(dx * dx + dz * dz) - m.getBbWidth() * 0.4;
        m.getNavigation().stop();
        if (d <= reach) { if (t != null) t.mem.remove("march"); return true; }
        double n = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        if (m.isNoAi()) {
            Vec3 v = new Vec3(dx / n * 0.13, Math.max(-0.12, Math.min(0.12, goal.y + 0.4 - m.getY())), dz / n * 0.13);
            m.move(MoverType.SELF, v);
        } else {
            m.getMoveControl().setWantedPosition(goal.x, m.getY(), goal.z, speed);
            if (m.horizontalCollision && m.onGround()) m.getJumpControl().jump();
        }
        if (t == null) return false;
        // Kommt er nicht voran, wird nachgeholfen: niemand bleibt unterwegs haengen.
        double[] mem = (double[]) t.mem.get("march");
        if (mem == null || d < mem[1] - 1) t.mem.put("march", new double[]{Tasks.tick, d});
        else if (Tasks.tick - mem[0] > 120) {
            double k = Math.min(4, d);
            m.teleportTo(m.getX() + dx / n * k, Math.max(m.getY(), goal.y) + 0.2, m.getZ() + dz / n * k);
            t.mem.put("march", new double[]{Tasks.tick, d - k});
        }
        return false;
    }

    /** Schlag gegen ein Bauwerk, alle so viele Ticks einmal je Gegner. */
    static boolean strike(Mob m, int every) {
        Tracked t = Mobs.get(m);
        if (t == null || !t.ready("bauwerk", every)) return false;
        m.swingForAttack(InteractionHand.MAIN_HAND);
        return true;
    }

    static boolean elite(Mob m) { Tracked t = Mobs.get(m); return t != null && (t.spec.elite || t.spec.boss); }

    /** Anteiliger Schaden durch ein Geschuetz: gewoehnliche Gegner brechen, starke nur ein Stueck. */
    static void blast(ServerLevel l, Mob m, double frac, ServerPlayer by) {
        Tracked t = Mobs.get(m);
        double f = t == null ? frac : t.spec.boss ? frac * 0.06 : t.spec.elite ? frac * 0.35 : frac;
        m.setInvulnerableTime(0);
        m.damageCooldownTime = 0;
        m.hurtServer(l, by == null ? l.damageSources().magic() : l.damageSources().indirectMagic(by, by), (float) (m.getMaxHealth() * f * (t == null ? 1 : t.tough)));
    }

    // ── Boss ────────────────────────────────────────────────────────────

    /** Endgegner, der wiederkommt, wenn er ohne Tod verschwindet. */
    static final class Boss {
        private final Special s;
        final String id;
        private final Supplier<Vec3> at;
        private final double extra, scale;
        UUID uuid;
        private Vec3 last;
        private long gone = -1;
        /** Lebensanteil beim Erscheinen. */
        double frac = 1;

        Boss(Special s, String id, Supplier<Vec3> at, double extra, double scale) { this.s = s; this.id = id; this.at = at; this.extra = extra; this.scale = scale; }

        Mob spawn() {
            Vec3 v = at.get();
            Mob m = s.spawn(id, v, extra, scale);
            uuid = m == null ? null : m.getUUID();
            last = v;
            if (m != null && frac < 1) m.setHealth((float) (m.getMaxHealth() * frac));
            Effects.burst(s.l, v.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 0.6, 0);
            return m;
        }

        Mob mob() { return uuid != null && s.l.getEntity(uuid) instanceof Mob m && m.isAlive() ? m : null; }

        /** Jeden Takt: true, sobald er besiegt ist. */
        boolean dead() {
            if (uuid == null) return false;
            if (Dungeons.DEAD.remove(uuid)) return true;
            Mob m = mob();
            if (m != null) { gone = -1; last = m.position(); frac = Math.max(0.05, m.getHealth() / m.getMaxHealth()); return false; }
            if (!s.l.isPositionEntityTicking(BlockPos.containing(last))) return false;
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone > 100) { gone = -1; spawn(); }
            return false;
        }
    }

    // ── Modelle ─────────────────────────────────────────────────────────

    /** Aus Blockanzeigen gebautes Modell, das als Ganzes faehrt. Vorn ist +z. */
    static final class Model {
        private record Part(Block b, float x, float y, float z, float sx, float sy, float sz, boolean wheel) {}
        private final List<Part> parts = new ArrayList<>();
        private final List<Display.BlockDisplay> shown = new ArrayList<>();
        private float roll;

        /** Quader: Mitte der Unterseite und Masse. */
        Model box(Block b, double x, double y, double z, double sx, double sy, double sz) { parts.add(new Part(b, (float) x, (float) y, (float) z, (float) sx, (float) sy, (float) sz, false)); return this; }
        /** Rad um die x-Achse: Mitte und Durchmesser. */
        Model wheel(Block b, double x, double y, double z, double d) { parts.add(new Part(b, (float) x, (float) y, (float) z, 0.3f, (float) d, (float) d, true)); return this; }

        /** An diese Stelle fahren (fehlende Teile entstehen neu). */
        void move(Special s, Vec3 pos, float yaw, float turn) {
            boolean fresh = shown.isEmpty();
            if (!fresh) for (Display.BlockDisplay d : shown) if (d.isRemoved()) { fresh = true; break; }
            if (fresh) {
                if (!s.l.isPositionEntityTicking(BlockPos.containing(pos))) return;
                discard();
                for (Part p : parts) {
                    Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(s.l, EntitySpawnReason.EVENT);
                    if (d == null) continue;
                    d.setBlockState(p.b.defaultBlockState());
                    d.setPos(pos.x, pos.y, pos.z);
                    d.setYRot(yaw);
                    d.setViewRange(3f);
                    d.setPosRotInterpolationDuration(3);
                    d.setBrightnessOverride(new net.minecraft.util.Brightness(12, 12));
                    d.addTag("fs_deko");
                    pose(d, p);
                    s.l.addFreshEntity(d);
                    shown.add(d);
                }
                return;
            }
            roll += turn;
            for (int i = 0; i < shown.size(); i++) {
                Display.BlockDisplay d = shown.get(i);
                d.setPos(pos.x, pos.y, pos.z);
                d.setYRot(yaw);
                if (turn != 0 && parts.get(i).wheel && s.age % 4 == 0) {
                    d.setTransformationInterpolationDelay(0);
                    d.setTransformationInterpolationDuration(4);
                    pose(d, parts.get(i));
                }
            }
        }

        private void pose(Display.BlockDisplay d, Part p) {
            if (!p.wheel) { d.setTransformation(new Transformation(new Vector3f(p.x - p.sx / 2, p.y, p.z - p.sz / 2), new Quaternionf(), new Vector3f(p.sx, p.sy, p.sz), new Quaternionf())); return; }
            Quaternionf q = new Quaternionf().rotateX(roll);
            Vector3f off = q.transform(new Vector3f(-p.sx / 2, -p.sy / 2, -p.sz / 2)).add(p.x, p.y, p.z);
            d.setTransformation(new Transformation(off, q, new Vector3f(p.sx, p.sy, p.sz), new Quaternionf()));
        }

        void discard() {
            for (Display.BlockDisplay d : shown) d.discard();
            shown.clear();
        }
    }

    // ── Richtung ────────────────────────────────────────────────────────

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** Pfeil aus Sicht des Spielers zum Ziel, mit Entfernung. */
    static String arrow(ServerPlayer q, Vec3 to) {
        double yaw = Math.toDegrees(Math.atan2(-(to.x - q.getX()), to.z - q.getZ())) - q.getYRot();
        int k = Math.floorMod((int) Math.round(yaw / 45), 8);
        return ARROWS[k] + " " + (int) Math.round(Math.sqrt(Math.pow(to.x - q.getX(), 2) + Math.pow(to.z - q.getZ(), 2))) + " m";
    }

    static float yaw(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }
}
