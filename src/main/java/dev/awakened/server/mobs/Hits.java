package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;

/**
 * Trefferpruefung, Schaden, Zeichnungen am Boden, eigene Geschosse und
 * Schutzzustaende fuer die eigenen Angriffe (Moves, Powers). Getroffen werden
 * nur kaempfende Spieler und deren Helfer (Foes), nie Bloecke.
 */
public final class Hits {
    private Hits() {}

    /** Wahr, waehrend eigener Schaden ausgeteilt wird (sonst zaehlt ein Treffer als Vanilla-Angriff). */
    static boolean own;
    private static boolean ready;

    /** Wird nach einem eigenen Treffer aufgerufen. */
    public interface OnHit extends Ability { void hit(Tracked t, LivingEntity e); }
    /** Wird nach erlittenem Schaden aufgerufen. */
    public interface OnHurt extends Ability { void hurt(Tracked t, DamageSource src, float amount); }
    /** Wird beim Tod aufgerufen. */
    public interface OnDeath extends Ability { void died(Tracked t); }

    /** Alle Mobs, die diese Fuehrung benutzen (Mobs entfernt Gestorbene vor unserem Ereignis). */
    private static final Map<UUID, Tracked> KNOWN = new HashMap<>();
    /** Arten, deren Diener mit dem Herrn verschwinden. */
    private static final Set<String> MASTERS = new HashSet<>();
    private static final Map<UUID, Long> ORPHAN = new HashMap<>();

    public static void init() {
        if (ready) return;
        ready = true;
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Hits::allow);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (taken <= 0) return;
            Tracked t = KNOWN.get(e.getUUID());
            if (t == null) return;
            for (Ability a : t.abilities) {
                if (a instanceof OnHurt h) safe(t, () -> h.hurt(t, src, taken));
            }
            if (t.mem.containsKey("ghost")) {
                t.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 4, 0.3, 0.4, 0.3, 0.1);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            Tracked t = KNOWN.remove(e.getUUID());
            if (t == null) return;
            for (Ability a : t.abilities) {
                if (a instanceof OnDeath d) safe(t, () -> d.died(t));
            }
            if (MASTERS.contains(t.spec.id)) dismiss(e.getUUID());
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, l) -> KNOWN.remove(e.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { KNOWN.clear(); SHOTS.clear(); ORPHAN.clear(); });
        Tasks.everyTick(s -> { tickShots(); if (Tasks.tick % 100 == 0) orphans(); });
    }

    private static void safe(Tracked t, Runnable r) {
        try { r.run(); } catch (Exception e) { Awakened.LOG.error("Angriff von " + t.spec.id, e); }
    }

    static void know(Tracked t) { KNOWN.putIfAbsent(t.mob.getUUID(), t); }

    /** Diener dieser Art verschwinden beim Tod des Herrn. */
    public static void master(String specId) { MASTERS.add(specId); }

    private static void dismiss(UUID master) {
        String tag = "fs_minion:" + master;
        List<Mob> gone = new ArrayList<>();
        for (Tracked o : Mobs.all()) if (o.mob.entityTags().contains(tag)) gone.add(o.mob);
        for (Mob m : gone) {
            if (m.level() instanceof ServerLevel l) Effects.burst(l, m.position().add(0, m.getBbHeight() * 0.5, 0), ParticleTypes.POOF, 14, 0.35, 0.02);
            m.discard();
        }
    }

    /** Diener ohne Herrn (z. B. nach Neuladen) nach 15 Sekunden entfernen. */
    private static void orphans() {
        List<Mob> gone = new ArrayList<>();
        for (Tracked o : Mobs.all()) {
            String id = Mobs.tagValue(o.mob, "fs_minion:");
            if (id == null || !o.mob.entityTags().contains("fs_bound")) continue;
            Entity m;
            try { m = o.level().getEntity(UUID.fromString(id)); } catch (Exception e) { m = null; }
            UUID self = o.mob.getUUID();
            if (m != null && m.isAlive()) { ORPHAN.remove(self); continue; }
            long since = ORPHAN.computeIfAbsent(self, k -> Tasks.tick);
            if (Tasks.tick - since >= 300) { ORPHAN.remove(self); gone.add(o.mob); }
        }
        for (Mob m : gone) m.discard();
    }

    private static boolean allow(LivingEntity e, DamageSource src, float amount) {
        // Vanilla-Angriffe gefuehrter Mobs haben keine Wirkung.
        if (!own && src.getEntity() instanceof Mob m && src.getDirectEntity() == m) {
            Tracked a = Mobs.get(m);
            if (a != null && a.mem.containsKey("fight")) return false;
        }
        Tracked t = KNOWN.get(e.getUUID());
        if (t == null || src.getEntity() == null) return true;
        Object until = t.mem.get("reflect");
        if (until instanceof Long u && t.age < u) {
            ServerLevel l = t.level();
            Effects.sound(l, e, SoundEvents.SHIELD_BLOCK.value(), 1f, 1.4f);
            Effects.burst(l, e.position().add(0, e.getBbHeight() * 0.6, 0), ParticleTypes.ENCHANTED_HIT, 12, 0.5, 0.2);
            if (src.getEntity() instanceof LivingEntity le && prey(le) && t.ready("reflect" + le.getId(), 8)) {
                hit(t, le, Math.min(1.4, 0.4 + amount / Math.max(1, atk(t)) * 0.5));
            }
            return false;
        }
        Object deg = t.mem.get("guard");
        if (deg instanceof Double d && !Moves.open(t)) {
            Vec3 from = src.getSourcePosition() != null ? src.getSourcePosition() : src.getEntity().position();
            Vec3 to = from.subtract(e.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1.0E-4 && angle(facing(t.mob), to) < d / 2) {
                ServerLevel l = t.level();
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0).add(to.normalize().scale(0.6));
                Effects.burst(l, c, ParticleTypes.CRIT, 8, 0.2, 0.2);
                Effects.sound(l, e, SoundEvents.SHIELD_BLOCK.value(), 0.9f, 0.9f);
                return false;
            }
        }
        return true;
    }

    // ── Wer wird getroffen ─────────────────────────────────────────────

    public static boolean fighter(ServerPlayer p) { return p.isAlive() && !p.isSpectator() && !p.isCreative(); }

    /** Gueltiges Ziel: kaempfender Spieler oder Helfer eines Spielers. */
    public static boolean prey(LivingEntity e) {
        if (e == null || !e.isAlive()) return false;
        if (e instanceof ServerPlayer p) return fighter(p);
        return !(e instanceof Player) && !Foes.foe(e) && Foes.mayAttack(null, e);
    }

    public static List<ServerPlayer> players(Tracked t, double r) {
        return t.level().getPlayers(p -> fighter(p) && p.distanceToSqr(t.mob) < r * r);
    }

    public static ServerPlayer nearest(Tracked t, double r) {
        ServerPlayer best = null;
        double bd = r * r;
        for (ServerPlayer p : t.level().players()) {
            if (!fighter(p)) continue;
            double d = p.distanceToSqr(t.mob);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    /** Ziele in einem Zylinder: Radius r, Hoehe -1.5 bis h ueber c. */
    public static List<LivingEntity> round(Tracked t, Vec3 c, double r, double h) {
        AABB box = new AABB(c.x - r, c.y - 1.5, c.z - r, c.x + r, c.y + h, c.z + r);
        return t.level().getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (e == t.mob || !prey(e)) return false;
            double dx = e.getX() - c.x, dz = e.getZ() - c.z, rr = r + e.getBbWidth() * 0.35;
            return dx * dx + dz * dz < rr * rr;
        });
    }

    /** Ziele in einem Kreisausschnitt vor dem Mob. */
    public static List<LivingEntity> sector(Tracked t, Vec3 c, Vec3 dir, double r, double deg, double h) {
        List<LivingEntity> out = round(t, c, r, h);
        out.removeIf(e -> {
            Vec3 to = e.position().subtract(c).multiply(1, 0, 1);
            return to.lengthSqr() > 0.8 && angle(dir, to) > deg / 2;
        });
        return out;
    }

    /** Ziele in einer Bahn (Breite halb, Hoehe h). */
    public static List<LivingEntity> lane(Tracked t, Vec3 from, Vec3 dir, double len, double half, double h) {
        Vec3 to = from.add(dir.scale(len));
        AABB box = new AABB(from, to).inflate(half + 0.4, 0, half + 0.4).expandTowards(0, h, 0).expandTowards(0, -1.5, 0);
        return t.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != t.mob && prey(e) && inLane(from, dir, len, half + e.getBbWidth() * 0.35, e.position()));
    }

    static boolean inLane(Vec3 from, Vec3 dir, double len, double half, Vec3 p) {
        double dx = p.x - from.x, dz = p.z - from.z;
        double along = dx * dir.x + dz * dir.z;
        double side = Math.abs(dx * dir.z - dz * dir.x);
        return along > -half && along < len + half && side < half;
    }

    static double angle(Vec3 a, Vec3 b) {
        double d = a.horizontalDistance() * b.horizontalDistance();
        if (d < 1.0E-6) return 0;
        return Math.toDegrees(Math.acos(Mth.clamp((a.x * b.x + a.z * b.z) / d, -1, 1)));
    }

    public static Vec3 facing(Mob m) {
        double y = Math.toRadians(m.yBodyRot);
        return new Vec3(-Math.sin(y), 0, Math.cos(y));
    }

    static Vec3 flat(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from).multiply(1, 0, 1);
        return d.lengthSqr() < 1.0E-5 ? new Vec3(0, 0, 1) : d.normalize();
    }

    static Vec3 turn(Vec3 dir, double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(dir.x * c - dir.z * s, dir.y, dir.x * s + dir.z * c);
    }

    // ── Schaden ────────────────────────────────────────────────────────

    /** Angriffswert (Rang, Zusatzfaktor und Effekte stecken im Attribut). */
    public static double atk(Tracked t) {
        AttributeInstance a = t.mob.getAttribute(Attributes.ATTACK_DAMAGE);
        double v = a != null ? a.getValue() : t.spec.damage * (0.6 + 0.4 * t.power());
        Object z = t.mem.get("zeal");
        return z instanceof Double d ? v * d : v;
    }

    /** Koerperlicher Treffer: f mal Angriffswert, mit Schild abwehrbar. */
    public static boolean hit(Tracked t, LivingEntity e, double f) { return deal(t, e, f, t.level().damageSources().mobAttack(t.mob)); }

    /** Magischer Treffer (Ruestung hilft nicht), deshalb klein halten. */
    public static boolean magic(Tracked t, LivingEntity e, double f) { return deal(t, e, f * 0.6, t.level().damageSources().indirectMagic(t.mob, t.mob)); }

    private static boolean deal(Tracked t, LivingEntity e, double f, DamageSource src) {
        if (!prey(e)) return false;
        boolean before = own, done;
        own = true;
        try { done = e.hurtServer(t.level(), src, (float) (atk(t) * f)); } finally { own = before; }
        if (done) for (Ability a : t.abilities) if (a instanceof OnHit h) safe(t, () -> h.hit(t, e));
        return done;
    }

    public static void push(Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.needsSync = true;
        if (e instanceof ServerPlayer p) p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    /** Sanfter Zug: laesst die eigene Bewegung (auch Spruenge) bestehen. */
    static void tug(LivingEntity e, Vec3 v) {
        Vec3 k = e instanceof ServerPlayer p ? p.getKnownMovement() : e.getDeltaMovement();
        push(e, new Vec3(k.x * 0.8 + v.x, k.y, k.z * 0.8 + v.z));
    }

    static void knock(LivingEntity e, Vec3 from, double strength, double up) {
        push(e, flat(from, e.position()).scale(strength).add(0, up, 0));
    }

    static void effect(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> fx, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(fx, ticks, amp));
    }

    // ── Zustaende ──────────────────────────────────────────────────────

    /** Unverwundbar, solange mindestens ein Grund besteht. */
    @SuppressWarnings("unchecked")
    public static void shield(Tracked t, String why, boolean on) {
        Set<String> s = (Set<String>) t.mem.computeIfAbsent("shields", k -> new HashSet<String>());
        if (on) s.add(why); else s.remove(why);
        t.mem.put("shield", !s.isEmpty());
    }

    static boolean stunned(Tracked t) { return t.mem.get("stun") instanceof Long u && t.age < u; }

    /** Betaeubt: kein Angriff, keine Bewegung, leuchtet. */
    static void stun(Tracked t, int ticks) {
        t.mem.put("stun", t.age + ticks);
        glow(t, ticks);
        t.mob.getNavigation().stop();
        Effects.burst(t.level(), t.mob.position().add(0, t.mob.getBbHeight(), 0), ParticleTypes.CRIT, 25, 0.5, 0.2);
        Effects.sound(t.level(), t.mob, SoundEvents.RAVAGER_STUNNED, 1.2f, 0.9f);
    }

    /** Leuchten; bei unsichtbarem Grundkoerper Funken (sonst wuerde sein Umriss sichtbar). */
    static void glow(Tracked t, int ticks) {
        if (!t.mem.containsKey("ghost")) { t.mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false)); return; }
        over(t, 5, ticks / 5, i -> {
            Effects.burst(t.level(), t.mob.position().add(0, t.mob.getBbHeight() * 0.6, 0), ParticleTypes.ENCHANTED_HIT, 5, 0.5, 0.1);
            return true;
        });
    }

    static boolean minionsLeft(Tracked t, String spec) { return minions(t, spec) > 0; }

    /** Lebende Diener (Art null = alle). Nur alle paar Ticks aufrufen. */
    static int minions(Tracked t, String spec) {
        String tag = "fs_minion:" + t.mob.getUUID();
        int n = 0;
        for (Tracked o : Mobs.all()) {
            if ((spec == null || o.spec.id.equals(spec)) && o.mob.isAlive() && o.mob.entityTags().contains(tag)) n++;
        }
        return n;
    }

    static List<Tracked> minionList(Tracked t, String spec) {
        String tag = "fs_minion:" + t.mob.getUUID();
        List<Tracked> out = new ArrayList<>();
        for (Tracked o : Mobs.all()) {
            if ((spec == null || o.spec.id.equals(spec)) && o.mob.isAlive() && o.mob.entityTags().contains(tag)) out.add(o);
        }
        return out;
    }

    /** Andere Gegner in der Naehe. */
    static List<Tracked> allies(Tracked t, double r) {
        List<Tracked> out = new ArrayList<>();
        for (Tracked o : Mobs.all()) {
            if (o != t && o.mob.isAlive() && o.mob.level() == t.mob.level() && o.mob.distanceToSqr(t.mob) < r * r && Foes.foe(o.mob)) out.add(o);
        }
        return out;
    }

    /** Diener beschwoeren: Faktor 0.45 wie bei Abilities.summon. */
    static Mob call(Tracked t, String spec, Vec3 at, double factor) {
        ServerLevel l = t.level();
        Vec3 p = free(l, t.mob.position(), at);
        Mob m = Mobs.spawn(l, p.x, p.y, p.z, spec, t.rank, factor);
        if (m == null) return null;
        m.addTag("fs_minion:" + t.mob.getUUID());
        m.addTag("fs_bound");
        LivingEntity tg = t.target();
        if (tg != null) m.setTarget(tg);
        Effects.burst(l, p.add(0, 0.8, 0), ParticleTypes.LARGE_SMOKE, 12, 0.35, 0.02);
        return m;
    }

    /** Freie Stelle: nicht in Waenden und nicht hinter einer Wand. */
    static Vec3 free(ServerLevel l, Vec3 from, Vec3 want) {
        Vec3 eye = from.add(0, 1, 0);
        Vec3 goal = new Vec3(want.x, from.y + 1, want.z);
        Vec3 end = l.clip(new ClipContext(eye, goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getLocation();
        Vec3 back = end.distanceToSqr(goal) > 0.01 ? end.subtract(flat(eye, goal).scale(0.8)) : end;
        return new Vec3(back.x, floor(l, back.x, from.y, back.z), back.z);
    }

    // ── Welt ───────────────────────────────────────────────────────────

    /** Bodenhoehe nahe y (drei Bloecke hoch bis sieben tief). */
    public static double floor(ServerLevel l, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Mth.floor(y) + 2;
        for (int i = top; i > top - 9; i--) {
            p.set(Mth.floor(x), i, Mth.floor(z));
            BlockState s = l.getBlockState(p);
            if (s.isAir()) continue;
            var shape = s.getCollisionShape(l, p);
            if (shape.isEmpty()) continue;
            p.set(Mth.floor(x), i + 1, Mth.floor(z));
            if (l.getBlockState(p).getCollisionShape(l, p).isEmpty()) return i + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return y;
    }

    static Vec3 ground(ServerLevel l, Vec3 p) { return new Vec3(p.x, floor(l, p.x, p.y, p.z), p.z); }

    /** Endpunkt eines Strahls (Wand oder volle Laenge). */
    static Vec3 ray(ServerLevel l, Vec3 from, Vec3 dir, double len) {
        return l.clip(new ClipContext(from, from.add(dir.scale(len)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getLocation();
    }

    static boolean clear(ServerLevel l, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        return len < 0.1 || ray(l, a, d.scale(1 / len), len).distanceToSqr(a) > (len - 0.3) * (len - 0.3);
    }

    static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, vol, pitch);
    }

    // ── Zeichnen ───────────────────────────────────────────────────────

    static void dot(ServerLevel l, ParticleOptions p, double x, double y, double z) { l.sendParticles(p, x, y, z, 1, 0, 0, 0, 0); }

    static void circle(ServerLevel l, Vec3 c, double r, ParticleOptions p) {
        int n = Math.max(10, (int) (r * 7));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            dot(l, p, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r);
        }
    }

    static void arc(ServerLevel l, Vec3 c, Vec3 dir, double r, double deg, ParticleOptions p) {
        int n = Math.max(6, (int) (r * deg / 22));
        for (int i = 0; i <= n; i++) {
            Vec3 d = turn(dir, -deg / 2 + deg * i / n);
            dot(l, p, c.x + d.x * r, c.y + 0.15, c.z + d.z * r);
        }
    }

    static void wedge(ServerLevel l, Vec3 c, Vec3 dir, double r, double deg, ParticleOptions p) {
        arc(l, c, dir, r, deg, p);
        if (deg >= 350) return;
        Effects.line(l, c.add(0, 0.15, 0), c.add(turn(dir, -deg / 2).scale(r)).add(0, 0.15, 0), p, 0.5);
        Effects.line(l, c.add(0, 0.15, 0), c.add(turn(dir, deg / 2).scale(r)).add(0, 0.15, 0), p, 0.5);
    }

    static void track(ServerLevel l, Vec3 from, Vec3 dir, double len, double half, ParticleOptions p) {
        Vec3 side = turn(dir, 90).scale(half);
        Vec3 a = from.add(0, 0.15, 0);
        Effects.line(l, a.add(side), a.add(side).add(dir.scale(len)), p, 0.7);
        Effects.line(l, a.subtract(side), a.subtract(side).add(dir.scale(len)), p, 0.7);
    }

    static void fill(ServerLevel l, Vec3 c, double r, ParticleOptions p, int n) {
        for (int i = 0; i < n; i++) {
            double a = l.getRandom().nextDouble() * Math.PI * 2, d = Math.sqrt(l.getRandom().nextDouble()) * r;
            dot(l, p, c.x + Math.cos(a) * d, c.y + 0.2, c.z + Math.sin(a) * d);
        }
    }

    /** Knall ohne Blockschaden. */
    static void blast(Tracked t, Vec3 c, double r, double f, double kb) {
        ServerLevel l = t.level();
        Effects.burst(l, c.add(0, 0.4, 0), r > 2.5 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, 1, 0, 0);
        Effects.burst(l, c.add(0, 0.4, 0), ParticleTypes.POOF, (int) (r * 6), r / 3, 0.05);
        sound(l, c, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.9f);
        for (LivingEntity e : round(t, c, r, 3.5)) {
            hit(t, e, f);
            if (kb > 0) knock(e, c, kb, 0.45);
        }
    }

    // ── Zeit ───────────────────────────────────────────────────────────

    /** Einmal spaeter, sofern der Mob dann noch lebt. */
    static void after(Tracked t, int delay, Runnable r) {
        Tasks.later(delay, () -> { if (t.mob.isAlive() && !t.mob.isRemoved()) r.run(); });
    }

    /** Alle `every` Ticks, hoechstens `times` mal, solange der Mob lebt und `body` wahr liefert. */
    static void over(Tracked t, int every, int times, IntPredicate body) {
        int[] i = {0};
        Tasks.repeat(1, every, s -> {
            if (!t.mob.isAlive() || t.mob.isRemoved() || i[0] >= times) return false;
            return body.test(i[0]++);
        });
    }

    // ── Eigene Geschosse ───────────────────────────────────────────────

    /** Geschoss: bewegt sich selbst, trifft Ziele, zerfaellt an Waenden. */
    public static final class Shot {
        final Tracked t;
        Vec3 p, v;
        double f, r = 0.7, grav, homing;
        int life = 70;
        ParticleOptions trail;
        Parts.Prop prop;
        LivingEntity seek;
        boolean pierce;
        /** Einschlag (Wand oder Ziel), z. B. Flaechenwirkung. */
        java.util.function.Consumer<Vec3> boom;
        BiConsumer<Tracked, LivingEntity> on;
        private final Set<Integer> done = new HashSet<>();
        private int age;

        Shot(Tracked t, Vec3 p, Vec3 v, double f) { this.t = t; this.p = p; this.v = v; this.f = f; }
        Shot trail(ParticleOptions o) { trail = o; return this; }
        Shot life(int n) { life = n; return this; }
        Shot size(double s) { r = s; return this; }
        Shot home(LivingEntity e, double k) { seek = e; homing = k; return this; }
        Shot fall(double g) { grav = g; return this; }
        Shot look(BlockState s, float size) { prop = Parts.prop(t.level(), p, s, size, 400); return this; }
        Shot look(net.minecraft.world.item.Item i, float size) { prop = Parts.prop(t.level(), p, i, size, 400); return this; }
        Shot boom(java.util.function.Consumer<Vec3> b) { boom = b; return this; }
        Shot on(BiConsumer<Tracked, LivingEntity> b) { on = b; return this; }
        Shot pierce() { pierce = true; return this; }
        void go() { if (SHOTS.size() < 160) SHOTS.add(this); else if (prop != null) prop.remove(); }

        private boolean step() {
            if (t.mob.isRemoved() || !t.mob.isAlive() || ++age > life) return false;
            ServerLevel l = t.level();
            if (seek != null && seek.isAlive() && homing > 0) {
                Vec3 want = seek.position().add(0, seek.getBbHeight() * 0.6, 0).subtract(p).normalize().scale(v.length());
                Vec3 n = v.add(want.subtract(v).scale(homing));
                v = n.lengthSqr() > 1.0E-6 ? n.normalize().scale(v.length()) : n;
            }
            if (grav != 0) v = v.add(0, -grav, 0);
            Vec3 next = p.add(v);
            Vec3 end = l.clip(new ClipContext(p, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getLocation();
            boolean wall = end.distanceToSqr(next) > 1.0E-4;
            Vec3 mid = p.add(end).scale(0.5);
            p = end;
            if (prop != null) prop.move(p);
            if (trail != null) l.sendParticles(trail, mid.x, mid.y, mid.z, 1, 0.05, 0.05, 0.05, 0);
            for (ServerPlayer q : l.players()) if (fighter(q) && touch(q) && strike(q)) return false;
            if (age % 3 == 0) {
                AABB box = new AABB(p, p).inflate(r + 0.6);
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof Player) && e != t.mob && prey(e))) {
                    if (touch(e) && strike(e)) return false;
                }
            }
            if (wall) {
                if (boom != null) boom.accept(p);
                else l.sendParticles(trail != null ? trail : ParticleTypes.POOF, p.x, p.y, p.z, 6, 0.1, 0.1, 0.1, 0.02);
                return false;
            }
            return true;
        }

        private boolean touch(LivingEntity e) {
            if (done.contains(e.getId())) return false;
            return e.getBoundingBox().inflate(r * 0.6).contains(p) || e.getBoundingBox().inflate(r * 0.6).clip(p.subtract(v), p).isPresent();
        }

        /** Treffer; wahr, wenn das Geschoss vergeht. */
        private boolean strike(LivingEntity e) {
            done.add(e.getId());
            if (f > 0) hit(t, e, f);
            if (on != null) on.accept(t, e);
            if (boom != null) boom.accept(p);
            return !pierce;
        }
    }

    private static final List<Shot> SHOTS = new ArrayList<>();

    private static void tickShots() {
        if (SHOTS.isEmpty()) return;
        // Kopie: ein Einschlag kann neue Geschosse erzeugen.
        List<Shot> over = new ArrayList<>();
        for (Shot s : new ArrayList<>(SHOTS)) {
            boolean go;
            try { go = s.step(); } catch (Exception e) { Awakened.LOG.error("Geschoss", e); go = false; }
            if (!go) { over.add(s); if (s.prop != null) s.prop.remove(); }
        }
        SHOTS.removeAll(over);
    }
}
