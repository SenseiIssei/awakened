package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.mixin.MobAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * Angriffs-Maschine: ein Mob hat mehrere Angriffe (Move), von denen immer nur
 * einer laeuft. Ablauf: Ausholen (Ankuendigung), Treffer, Erholung. Auswahl
 * gewichtet nach Abstand, Phase und Leben, mit Folgeangriffen (Kombos).
 * Vanilla-Angriffe der Mobs werden entfernt, Laufen und Zielsuche bleiben.
 */
public final class Moves {
    private Moves() {}

    private static final Identifier ROOT = Identifier.fromNamespaceAndPath(Awakened.ID, "fs_root");

    @FunctionalInterface public interface Wind { void run(Act a, int k); }
    @FunctionalInterface public interface Strike { boolean run(Act a, int k); }

    /** Ein laufender Angriff. */
    public static final class Act {
        public final Tracked t;
        public final Move m;
        public LivingEntity foe;
        /** Ausgangspunkt, Richtung (waagrecht) und gezielter Ort. */
        public Vec3 from, dir, aim;
        /** Dauer des Ausholens nach Phasenanpassung. */
        public int total;
        /** Ablage fuer den Angriff. */
        public Object o;
        public double n;
        public final List<Vec3> pts = new ArrayList<>();
        public final List<Parts.Prop> props = new ArrayList<>();

        Act(Tracked t, Move m, LivingEntity foe) {
            this.t = t;
            this.m = m;
            this.foe = foe;
            aimAt();
        }

        public ServerLevel l() { return t.level(); }
        public Mob mob() { return t.mob; }
        public Vec3 pos() { return t.mob.position(); }
        public RandomSource rnd() { return t.level().getRandom(); }
        public boolean alive() { return foe != null && Hits.prey(foe); }
        public ParticleOptions dust() { return Effects.dust(m.rgb, 1.1f); }
        public double reach() { return t.mob.getBbWidth() * 0.5; }

        void aimAt() {
            from = t.mob.position();
            if (foe == null) { if (dir == null) dir = Hits.facing(t.mob); if (aim == null) aim = from.add(dir.scale(4)); return; }
            aim = foe.position();
            dir = Hits.flat(from, aim);
        }

        public boolean hit(LivingEntity e) { return Hits.hit(t, e, m.f); }
        public boolean hit(LivingEntity e, double k) { return Hits.hit(t, e, m.f * k); }
        public void sound(SoundEvent s, float vol, float pitch) { Effects.sound(l(), t.mob, s, vol, pitch); }

        void done() {
            for (Parts.Prop p : props) p.remove();
            props.clear();
        }
    }

    /** Ein Angriff als Daten und kleine Funktionen. */
    public static final class Move {
        int windup, rest = 12, cd, weight = 10, from = 1, to = 99, lock = 4;
        double min, max, f = 1, below = 1.01;
        public int rgb = 0xFF4A22;
        boolean rooted = true, sight = true, face = true;
        Consumer<Act> begin;
        Wind wind;
        Strike strike;
        Consumer<Act> end;
        BiPredicate<Tracked, LivingEntity> when;
        Move next;
        double chance;

        Move(int cd, int windup, double min, double max) {
            this.cd = cd;
            this.windup = windup;
            this.min = min;
            this.max = max;
        }

        Move begin(Consumer<Act> c) { begin = c; return this; }
        Move wind(Wind w) { wind = w; return this; }
        Move strike(Strike s) { strike = s; return this; }
        Move once(Consumer<Act> c) { strike = (a, k) -> { c.accept(a); return false; }; return this; }
        Move end(Consumer<Act> c) { end = c; return this; }
        Move when(BiPredicate<Tracked, LivingEntity> w) { when = w; return this; }
        Move free() { rooted = false; return this; }
        Move blind() { sight = false; return this; }
        Move still() { face = false; return this; }
        Move late(int ticks) { lock = ticks; return this; }

        public Move rgb(int c) { rgb = c; return this; }
        /** Schaden als Vielfaches des Angriffswerts. */
        public Move dmg(double k) { f = k; return this; }
        public Move cd(int ticks) { cd = ticks; return this; }
        public Move wind(int ticks) { windup = ticks; return this; }
        public Move rest(int ticks) { rest = ticks; return this; }
        public Move weight(int w) { weight = w; return this; }
        public Move phase(int a) { from = a; return this; }
        public Move phase(int a, int b) { from = a; to = b; return this; }
        public Move below(double frac) { below = frac; return this; }
        public Move range(double a, double b) { min = a; max = b; return this; }
        /** Folgeangriff mit Wahrscheinlichkeit. */
        public Move then(Move m, double p) { next = m; chance = p; return this; }

        boolean ok(Tracked t, LivingEntity foe, double d) {
            return t.phase >= from && t.phase <= to && t.hpFrac() < below && d >= min && d <= max
                    && (when == null || when.test(t, foe));
        }
    }

    private enum St { IDLE, WIND, HIT, REST }

    public static Fight fight(Move... m) { return new Fight(m); }

    /** Angriff laeuft gerade im Treffer oder in der Erholung (Deckung offen). */
    static boolean open(Tracked t) {
        return Hits.stunned(t) || t.mem.get("fight") instanceof Fight f && (f.st == St.HIT || f.st == St.REST);
    }

    static boolean busy(Tracked t) { return t.mem.get("fight") instanceof Fight f && (f.st == St.WIND || f.st == St.HIT); }

    /** Fuehrt einen Mob. Als Ability in die Liste der Spezifikation legen. */
    public static final class Fight implements Ability {
        private final Move[] moves;
        private final Map<Move, Long> ready = new HashMap<>();
        private final Map<Integer, Move> onPhase = new HashMap<>();
        private final ArrayDeque<Move> forced = new ArrayDeque<>();
        private St st = St.IDLE;
        private Act act;
        private int k;
        private long wait;
        private Move last;
        private LivingEntity foe;
        private boolean setup, raged;
        // Einstellungen
        private double near = 0, far = 0, speed = 1, range = 32, rage = 0;
        private int lo = 18, hi = 34;
        private boolean still;
        private double flyDist = -1, flyHeight, flySpeed;
        private Move opener;

        Fight(Move[] m) { moves = m; }

        /** Haelt Abstand (Fernkaempfer). */
        public Fight keep(double near, double far) { this.near = near; this.far = far; return this; }
        public Fight speed(double s) { speed = s; return this; }
        public Fight range(double r) { range = r; return this; }
        /** Pause zwischen zwei Angriffen. */
        public Fight gap(int lo, int hi) { this.lo = lo; this.hi = hi; return this; }
        /** Unter diesem Lebensanteil schneller und haerter. */
        public Fight rage(double frac) { rage = frac; return this; }
        /** Bleibt am Platz (Glocke, Reaktor, Herz). */
        public Fight still() { still = true; return this; }
        /** Schwebt im Abstand ums Ziel. */
        public Fight fly(double dist, double height, double speed) { flyDist = dist; flyHeight = height; flySpeed = speed; return this; }
        /** Sofort beim Erreichen einer Phase. */
        public Fight on(int phase, Move m) { onPhase.put(phase, m); return this; }
        public Fight open(Move m) { opener = m; return this; }

        private void setup(Tracked t) {
            setup = true;
            Hits.know(t);
            t.mem.put("fight", this);
            strip(t.mob);
            if (still || flyDist >= 0) {
                t.mob.setNoAi(true);
                t.mob.setNoGravity(true);
            } else if (t.mob instanceof PathfinderMob p && !(t.mob instanceof AbstractPiglin)) {
                ((MobAccess) t.mob).fs$goals().addGoal(1, new Chase(p, this, t));
            }
            root(t, false);
            t.mob.setCanPickUpLoot(false);
            wait = t.age + 10 + t.level().getRandom().nextInt(20);
            if (opener != null) forced.add(opener);
        }

        /** Entfernt Angriffs-Ziele der Vanilla-KI, behaelt Laufen, Schauen und Zielsuche. */
        private static void strip(Mob m) {
            ((MobAccess) m).fs$goals().removeAllGoals(g -> {
                String n = g.getClass().getName();
                n = n.substring(n.lastIndexOf('.') + 1);
                return !(g instanceof Chase) && (n.contains("Attack") || n.contains("LeapAt") || n.contains("Swell") || n.contains("Spell")
                        || n.contains("DrownedGo") || n.contains("DrownedSwim") || n.contains("TakeBlock") || n.contains("LeaveBlock")
                        || n.contains("FreezeWhen") || n.contains("ChargeAttack") || n.contains("BreakDoor") || n.contains("RemoveBlock")
                        || n.contains("HoldGround") || n.contains("Patrol") || n.contains("Raid") || n.contains("AvoidEntity")
                        || n.contains("Restrict") || n.contains("FleeSun"));
            });
        }

        @Override public void phase(Tracked t, int phase) {
            Move m = onPhase.get(phase);
            if (m == null) return;
            if (act != null) finish(t, false);
            st = St.IDLE;
            forced.addFirst(m);
            wait = t.age + 12;
        }

        @Override public void tick(Tracked t) {
            if (!setup) {
                // Der Jaeger im Labyrinth verfolgt nur (Maze fuehrt ihn).
                if (t.mob.entityTags().contains("fs_hunter")) return;
                setup(t);
            }
            if (t.age % 100 == 0) strip(t.mob);
            if (t.age % 5 == 0 || foe == null && t.age % 3 == 0) foe = find(t);
            if (Hits.stunned(t)) {
                if (act != null) finish(t, false);
                st = St.IDLE;
                root(t, true);
                wait = t.age + 6;
                return;
            }
            if (rage > 0 && !raged && t.hpFrac() < rage) enrage(t);
            if (flyDist >= 0 && st != St.HIT) fly(t);
            switch (st) {
                case IDLE -> idle(t);
                case WIND -> wind(t);
                case HIT -> {
                    boolean go = act.m.strike != null && act.m.strike.run(act, k++);
                    if (!go) finish(t, true);
                }
                case REST -> { if (--k <= 0) { st = St.IDLE; root(t, false); } }
            }
        }

        private LivingEntity find(Tracked t) {
            LivingEntity cur = t.mob.getTarget();
            if (cur != null && Hits.prey(cur) && cur.level() == t.mob.level() && cur.distanceToSqr(t.mob) < range * range * 1.5) {
                // Bosse wechseln ab und zu zum naechsten Spieler.
                if (!(t.spec.boss && t.age % 200 == 0)) return cur;
            }
            LivingEntity best = Hits.nearest(t, range);
            if (best != null && t.mob.getTarget() != best) t.mob.setTarget(best);
            return best;
        }

        private void enrage(Tracked t) {
            raged = true;
            t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, 0, false, false));
            Effects.burst(t.level(), t.mob.position().add(0, t.mob.getBbHeight() * 0.7, 0), ParticleTypes.ANGRY_VILLAGER, 14, 0.7, 0);
            Effects.sound(t.level(), t.mob, SoundEvents.RAVAGER_ROAR, 1.3f, 0.7f);
        }

        private void idle(Tracked t) {
            root(t, false);
            if (foe == null) return;
            if (still) face(t, Hits.flat(t.mob.position(), foe.position()));
            if (t.age < wait || t.age % 2 != 0) return;
            Move m = forced.isEmpty() ? pick(t) : forced.poll();
            if (m == null) { wait = t.age + 4; return; }
            // Erzwungene Angriffe pruefen ihre Bedingung selbst (z. B. Pylone stehen noch).
            if (m.when != null && !m.when.test(t, foe)) return;
            start(t, m, 1);
        }

        private Move pick(Tracked t) {
            double d = t.mob.distanceTo(foe) - t.mob.getBbWidth() * 0.5;
            boolean sees = t.mob.hasLineOfSight(foe);
            int sum = 0;
            List<Move> ok = new ArrayList<>();
            for (Move m : moves) {
                if (m.sight && !sees || t.age < ready.getOrDefault(m, 0L) || !m.ok(t, foe, d)) continue;
                ok.add(m);
                sum += m == last && moves.length > 1 ? Math.max(1, m.weight / 4) : m.weight;
            }
            if (ok.isEmpty()) return null;
            int x = t.level().getRandom().nextInt(sum);
            for (Move m : ok) {
                x -= m == last && moves.length > 1 ? Math.max(1, m.weight / 4) : m.weight;
                if (x < 0) return m;
            }
            return ok.get(0);
        }

        private void start(Tracked t, Move m, double quick) {
            act = new Act(t, m, foe);
            double f = quick * (1 - 0.05 * (t.phase - 1)) * (raged ? 0.85 : 1);
            act.total = m.windup <= 0 ? 0 : Math.max(Math.min(8, m.windup), (int) Math.round(m.windup * f));
            last = m;
            ready.put(m, t.age + (long) (m.cd * (1 - 0.06 * (t.phase - 1))));
            k = 0;
            st = St.WIND;
            if (m.rooted) { root(t, true); t.mob.getNavigation().stop(); }
            t.mob.setAggressive(true);
            if (m.begin != null) m.begin.accept(act);
        }

        private void wind(Tracked t) {
            if (k < act.total) {
                if (act.foe != null && k < act.total - act.m.lock) {
                    if (!act.alive()) act.foe = foe;
                    act.aimAt();
                } else act.from = t.mob.position();
                if (act.m.face) face(t, act.dir);
                if (act.m.rooted) t.mob.getNavigation().stop();
                if (act.m.wind != null) act.m.wind.run(act, k);
                k++;
                return;
            }
            st = St.HIT;
            k = 0;
            swing(t);
        }

        private void finish(Tracked t, boolean chain) {
            Act a = act;
            act = null;
            if (a.m.end != null) a.m.end.accept(a);
            a.done();
            Move n = a.m.next;
            if (chain && n != null && foe != null && t.level().getRandom().nextDouble() < a.m.chance
                    && n.from <= t.phase && t.mob.distanceTo(foe) - t.mob.getBbWidth() * 0.5 <= n.max * 1.3) {
                start(t, n, 0.75);
                return;
            }
            st = St.REST;
            k = (int) (a.m.rest * (raged ? 0.7 : 1));
            double g = raged ? 0.6 : 1 - 0.06 * (t.phase - 1);
            wait = t.age + k + (long) ((lo + t.level().getRandom().nextInt(Math.max(1, hi - lo))) * g);
            t.mob.setAggressive(false);
        }

        private void fly(Tracked t) {
            Mob m = t.mob;
            Vec3 kb = m.getDeltaMovement();
            Vec3 v = Vec3.ZERO;
            if (foe != null && (act == null || !act.m.rooted)) {
                double a = t.age * 0.02 + (m.getId() % 16) * 0.4;
                Vec3 off = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(flyDist);
                Vec3 goal = foe.position().add(off).add(0, flyHeight + Math.sin(t.age * 0.08) * 0.3, 0);
                Vec3 d = goal.subtract(m.position());
                double len = d.length();
                if (len > 0.2) v = d.scale(Math.min(flySpeed, len * 0.12) / len);
                face(t, Hits.flat(m.position(), foe.position()));
            }
            Vec3 sum = v.add(kb);
            if (sum.lengthSqr() > 1.0E-5) m.move(MoverType.SELF, sum);
            m.setDeltaMovement(kb.scale(0.75));
        }
    }

    static void face(Tracked t, Vec3 dir) {
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float cur = Mth.approachDegrees(t.mob.yBodyRot, yaw, 25f);
        t.mob.setYRot(cur);
        t.mob.setYBodyRot(cur);
        t.mob.setYHeadRot(yaw);
    }

    static void swing(Tracked t) {
        Mob m = t.mob;
        m.swingForAttack(InteractionHand.MAIN_HAND);
        if (m instanceof IronGolem || m instanceof Ravager) t.level().broadcastEntityEvent(m, (byte) 4);
    }

    static void root(Tracked t, boolean on) {
        AttributeInstance i = t.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (i == null) return;
        boolean has = i.hasModifier(ROOT);
        if (on && !has) i.addTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else if (!on && has) i.removeModifier(ROOT);
    }

    /** Schlichtes Verfolgen: laeuft heran oder haelt Abstand, greift selbst nicht an. */
    private static final class Chase extends Goal {
        private final PathfinderMob m;
        private final Fight f;
        private final Tracked t;
        private int next;

        Chase(PathfinderMob m, Fight f, Tracked t) {
            this.m = m;
            this.f = f;
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() { return f.foe != null && f.foe.isAlive() && Mobs.get(m) == t; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { m.getNavigation().stop(); }

        @Override public void tick() {
            LivingEntity foe = f.foe;
            if (foe == null) return;
            m.getLookControl().setLookAt(foe, 30f, 30f);
            if (f.act != null && f.act.m.rooted || Hits.stunned(t)) { m.getNavigation().stop(); return; }
            if (--next > 0) return;
            double d = m.distanceTo(foe);
            next = 6 + m.getRandom().nextInt(5) + (d > 16 ? 6 : 0);
            if (f.far > 0) {
                if (d < f.near) {
                    Vec3 away = Hits.flat(foe.position(), m.position());
                    away = Hits.turn(away, m.getRandom().nextInt(70) - 35).scale(5);
                    Vec3 p = Hits.free(t.level(), m.position(), m.position().add(away));
                    if (p.distanceToSqr(foe.position()) > d * d) { m.getNavigation().moveTo(p.x, p.y, p.z, f.speed * 1.1); return; }
                }
                if (d < f.far && m.hasLineOfSight(foe)) {
                    // Seitlich umkreisen statt stehen zu bleiben.
                    if (m.getRandom().nextInt(3) == 0) {
                        Vec3 side = Hits.turn(Hits.flat(foe.position(), m.position()), 90 * (m.getRandom().nextBoolean() ? 1 : -1)).scale(3);
                        m.getNavigation().moveTo(m.getX() + side.x, m.getY(), m.getZ() + side.z, f.speed * 0.8);
                    }
                    return;
                }
            }
            if (d > m.getBbWidth() * 0.5 + foe.getBbWidth() * 0.5 + 0.9) m.getNavigation().moveTo(foe, f.speed);
            else m.getNavigation().stop();
        }
    }

    // ── Grundangriffe ──────────────────────────────────────────────────

    private static void sweep(Act a, double r, double deg) {
        ServerLevel l = a.l();
        Vec3 c = a.pos().add(0, t05(a), 0);
        for (int i = 0; i < 5; i++) {
            Vec3 d = Hits.turn(a.dir, -deg / 2 + deg * (i + 0.5) / 5);
            l.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x + d.x * r * 0.7, c.y, c.z + d.z * r * 0.7, 1, 0, 0, 0, 0);
        }
        Hits.arc(l, a.pos().add(0, t05(a) - 0.2, 0), a.dir, r * 0.95, deg, a.dust());
    }

    private static double t05(Act a) { return Math.max(0.6, a.mob().getBbHeight() * 0.45); }

    /** Schlagbogen vor dem Mob. */
    public static Move slash(int cd, double reach, double deg) {
        return new Move(cd, 11, 0, reach * 0.85)
                .begin(a -> a.sound(SoundEvents.PLAYER_ATTACK_WEAK, 1f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, reach + a.reach(), deg, a.dust()); })
                .once(a -> {
                    sweep(a, reach + a.reach(), deg);
                    a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.8f);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, reach + a.reach(), deg, a.mob().getBbHeight() + 0.5)) {
                        if (a.hit(e)) Hits.knock(e, a.pos(), 0.5, 0.2);
                    }
                });
    }

    /** Stich: schmal, weit, schnell. */
    public static Move stab(int cd, double len) {
        return new Move(cd, 10, 0, len * 0.9).late(3)
                .begin(a -> a.sound(SoundEvents.SPEAR_USE.value(), 0.8f, 0.8f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len + a.reach(), 0.6, a.dust()); })
                .once(a -> {
                    ServerLevel l = a.l();
                    Vec3 s = a.pos().add(0, t05(a), 0);
                    Effects.line(l, s, s.add(a.dir.scale(len + a.reach())), ParticleTypes.CRIT, 0.35);
                    a.sound(SoundEvents.SPEAR_ATTACK.value(), 1f, 0.9f);
                    Hits.push(a.mob(), a.dir.scale(0.35).add(0, 0.05, 0));
                    for (LivingEntity e : Hits.lane(a.t, a.pos(), a.dir, len + a.reach(), 0.6, a.mob().getBbHeight() + 0.5)) a.hit(e);
                });
    }

    /** Bodenschlag vor dem Mob. */
    public static Move slam(int cd, double r) {
        return new Move(cd, 15, 0, r + 0.5)
                .begin(a -> a.sound(SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.5f))
                .wind((a, k) -> {
                    if (k % 4 == 0) Hits.circle(a.l(), a.pos().add(a.dir.scale(a.reach() + r * 0.5)), r, a.dust());
                })
                .once(a -> {
                    Vec3 c = a.pos().add(a.dir.scale(a.reach() + r * 0.5));
                    ServerLevel l = a.l();
                    Hits.fill(l, c, r, ParticleTypes.POOF, (int) (r * 6));
                    Effects.burst(l, c.add(0, 0.2, 0), ParticleTypes.EXPLOSION, 2, 0.4, 0);
                    Hits.sound(l, c, SoundEvents.MACE_SMASH_GROUND, 1f, 0.8f);
                    for (LivingEntity e : Hits.round(a.t, c, r, 2.5)) if (a.hit(e)) Hits.push(e, new Vec3(0, 0.55, 0));
                });
    }

    /** Sprung auf die angekuendigte Stelle. */
    public static Move pounce(int cd, double r) {
        return new Move(cd, 12, 3, 12).late(3)
                .wind((a, k) -> { if (k % 3 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .begin(a -> a.sound(SoundEvents.GOAT_PREPARE_RAM, 1f, 0.9f))
                .strike((a, k) -> {
                    if (k == 0) {
                        Vec3 d = a.aim.subtract(a.pos());
                        double h = Math.min(0.75, 0.36 + d.horizontalDistance() * 0.03);
                        Hits.push(a.mob(), new Vec3(d.x * 0.13, h + Math.max(0, d.y * 0.1), d.z * 0.13));
                        a.sound(SoundEvents.GOAT_LONG_JUMP, 1f, 0.8f);
                        return true;
                    }
                    if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust());
                    if (k < 4 || !a.mob().onGround() && k < 30) return true;
                    Vec3 c = a.pos();
                    Effects.burst(a.l(), c.add(0, 0.2, 0), ParticleTypes.POOF, 14, r * 0.4, 0.04);
                    Hits.sound(a.l(), c, SoundEvents.GENERIC_BIG_FALL, 1f, 0.8f);
                    for (LivingEntity e : Hits.round(a.t, c, r + a.reach() * 0.5, 2)) if (a.hit(e)) Hits.knock(e, c, 0.7, 0.35);
                    return false;
                });
    }

    /** Schneller Biss mit kurzem Satz nach vorne. */
    public static Move bite(int cd) {
        return new Move(cd, 8, 0, 2.6).late(3)
                .begin(a -> a.sound(SoundEvents.FOX_AGGRO, 0.8f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.arc(a.l(), a.pos(), a.dir, 1.4 + a.reach(), 60, a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) {
                        // Nur so weit springen, wie das Ziel weg ist, sonst landet der Biss dahinter.
                        LivingEntity foe = a.t.target();
                        double d = foe == null ? 2 : Math.max(0, foe.position().subtract(a.pos()).horizontalDistance() - 0.8);
                        Hits.push(a.mob(), a.dir.scale(Math.min(0.55, d * 0.22)).add(0, 0.12, 0));
                        return true;
                    }
                    if (k < 3) return true;
                    a.sound(SoundEvents.EVOKER_FANGS_ATTACK, 0.7f, 1.4f);
                    Effects.burst(a.l(), a.pos().add(a.dir.scale(a.reach() + 0.6)).add(0, 0.5, 0), ParticleTypes.CRIT, 6, 0.2, 0.1);
                    java.util.Set<LivingEntity> hit = new java.util.LinkedHashSet<>();
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, 1.4 + a.reach(), 110, 2)) hit.add(e);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), 0.9 + a.reach() * 0.5, 2)) hit.add(e);
                    for (LivingEntity e : hit) a.hit(e);
                    return false;
                });
    }

    /** Faecher aus Geschossen. */
    public static Move bolts(int cd, int n, double spread, double speed, ParticleOptions trail, SoundEvent snd) {
        return new Move(cd, 13, 3, 20).late(3)
                .begin(a -> a.sound(SoundEvents.BREEZE_CHARGE, 0.8f, 1.2f))
                .wind((a, k) -> {
                    if (k % 2 == 0) {
                        Vec3 p = muzzle(a);
                        a.l().sendParticles(trail, p.x, p.y, p.z, 2, 0.15, 0.15, 0.15, 0.01);
                    }
                    if (k % 4 == 0) for (int i = 0; i < n; i++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -spread / 2 + spread * i / (n - 1));
                        Effects.line(a.l(), a.pos().add(0, 0.15, 0).add(d), a.pos().add(0, 0.15, 0).add(d.scale(4)), a.dust(), 0.8);
                    }
                })
                .once(a -> {
                    a.sound(snd, 1f, 1f);
                    Vec3 p = muzzle(a);
                    Vec3 tgt = a.aim.add(0, a.foe != null ? a.foe.getBbHeight() * 0.6 : 1, 0);
                    Vec3 v = tgt.subtract(p).normalize();
                    for (int i = 0; i < n; i++) {
                        Vec3 d = Hits.turn(v, n == 1 ? 0 : -spread / 2 + spread * i / (n - 1));
                        new Hits.Shot(a.t, p, d.scale(speed), a.m.f).trail(trail).life((int) (26 / speed)).go();
                    }
                });
    }

    static Vec3 muzzle(Act a) { return a.pos().add(0, a.mob().getBbHeight() * 0.65, 0).add(a.dir.scale(a.reach() + 0.4)); }

    /** Satz nach vorne durch das Ziel, n mal nacheinander. */
    public static Move dash(int cd, int n, double len) {
        return new Move(cd, 12, 2.5, len).late(3)
                .begin(a -> a.sound(SoundEvents.BREEZE_INHALE, 0.9f, 1.3f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.5 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    int per = 16, s = k % per;
                    if (k >= n * per) return false;
                    if (s < 9 && k >= per) {
                        // Naechster Satz: kurz neu zielen.
                        if (s < 6 && a.alive()) { a.aimAt(); face(a.t, a.dir); }
                        if (s % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.5 + a.reach(), a.dust());
                        return true;
                    }
                    int go = k < per ? s : s - 9;
                    if (go >= 7) return true;
                    if (go == 0) a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
                    Vec3 v = a.dir.scale(len / 8);
                    if (a.mob().isNoAi()) a.mob().move(MoverType.SELF, v);
                    else Hits.push(a.mob(), new Vec3(v.x, Math.min(0.1, a.mob().getDeltaMovement().y), v.z));
                    Effects.burst(a.l(), a.pos().add(0, 0.5, 0), ParticleTypes.CLOUD, 2, 0.3, 0.01);
                    if (go % 2 == 1) for (LivingEntity e : Hits.round(a.t, a.pos(), 0.8 + a.reach(), a.mob().getBbHeight())) {
                        if (a.t.ready("dash" + e.getId(), 10) && a.hit(e)) Hits.push(e, a.dir.scale(0.8).add(0, 0.35, 0));
                    }
                    return true;
                });
    }

    /** Laufender Ring am Boden: darueberspringen. */
    public static Move quake(int cd, double r) {
        return new Move(cd, 16, 0, r * 0.8).still()
                .begin(a -> a.sound(SoundEvents.RAVAGER_ROAR, 0.8f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 1.2 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) { a.from = a.pos(); Hits.sound(a.l(), a.from, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f); }
                    double rad = 1 + a.reach() + k * 0.5;
                    if (rad > r) return false;
                    if (k % 2 == 0) {
                        Hits.circle(a.l(), a.from, rad, ParticleTypes.CLOUD);
                        for (LivingEntity e : Hits.round(a.t, a.from, rad + 0.6, 0.55)) {
                            if (e.position().subtract(a.from).horizontalDistance() > rad - 0.9 && a.t.ready("quake" + e.getId(), 14) && a.hit(e)) Hits.push(e, new Vec3(0, 0.7, 0));
                        }
                    }
                    return true;
                });
    }

    /** Rundumschlag: dreht sich und rueckt langsam nach. */
    public static Move whirl(int cd, double r, int ticks) {
        return new Move(cd, 16, 0, r + 2).still()
                .begin(a -> a.sound(SoundEvents.BREEZE_WHIRL, 1f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), r + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    if (k >= ticks) return false;
                    if (a.alive()) {
                        Vec3 d = Hits.flat(a.pos(), a.foe.position());
                        if (a.mob().isNoAi()) a.mob().move(MoverType.SELF, d.scale(0.12));
                        else Hits.push(a.mob(), new Vec3(d.x * 0.16, Math.min(0, a.mob().getDeltaMovement().y), d.z * 0.16));
                    }
                    double ang = k * 50;
                    Vec3 v = Hits.turn(new Vec3(1, 0, 0), ang);
                    a.mob().setYRot((float) ang);
                    a.mob().setYBodyRot((float) ang);
                    for (int i = -1; i <= 1; i += 2) {
                        Vec3 p = a.pos().add(v.scale(i * (r * 0.75 + a.reach()))).add(0, t05(a), 0);
                        a.l().sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                    }
                    if (k % 4 == 0) a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f);
                    if (k % 8 == 0) for (LivingEntity e : Hits.round(a.t, a.pos(), r + a.reach(), a.mob().getBbHeight())) {
                        if (a.hit(e, 0.8)) Hits.knock(e, a.pos(), 0.6, 0.3);
                    }
                    return true;
                });
    }
}
