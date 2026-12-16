package dev.awakened.server.gear;

import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.dungeon.Gate;
import dev.awakened.server.dungeon.Instance;
import dev.awakened.server.dungeon.Style;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Foes;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/** Bausteine fuer Faehigkeiten: Zielwahl, Geschosse aus Partikeln, Wellen, Felder, Bewegung. */
final class Moves {
    private Moves() {}

    /** Wer, wo, wie stark. */
    record Ctx(ServerPlayer p, ServerLevel l, double pow) {
        static Ctx of(ServerPlayer p, double pow) { return new Ctx(p, p.level(), pow); }

        /** Spieler lebt noch und ist in derselben Welt. */
        boolean ok() { return !p.isRemoved() && p.isAlive() && p.level() == l; }
    }

    private static final int MAX_TARGETS = 14;

    // ---------------------------------------------------------------- Zielwahl

    /** Darf Ausruestung dieses Wesen treffen? Nie Spieler, Schatten, Begleiter, Zahmes oder Dorfbewohner. */
    static boolean valid(ServerPlayer p, Entity e) {
        if (e instanceof ServerPlayer q) return q != p && q.isAlive() && q.level() == p.level() && dev.awakened.server.core.Hooks.duelFoe.test(p, q);
        if (!(e instanceof Mob m) || !m.isAlive() || m.isRemoved() || m.isPermanentlyInvulnerable() || m.level() != p.level()) return false;
        if (m instanceof AbstractVillager) return false;
        if (m instanceof OwnableEntity o && o.getOwnerReference() != null) return false;
        Set<String> tags = m.entityTags();
        if (!tags.isEmpty()) {
            if (tags.contains("fs_pet") || tags.contains("fs_shadow") || Mobs.ownerTag(m) != null) return false;
        }
        return !p.isAlliedTo(m);
    }

    /** Fuer Flaechen strenger: nur Feinde, keine friedlichen Tiere und keine neutralen Gegner. */
    static boolean foe(ServerPlayer p, Entity e) {
        if (!valid(p, e)) return false;
        if (e instanceof ServerPlayer) return true;
        Mob m = (Mob) e;
        if (m.getTarget() == p || Foes.foe(m)) return true;
        return m instanceof Enemy && !(m instanceof Enderman) && !(m instanceof ZombifiedPiglin);
    }

    static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
        List<LivingEntity> out = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(c, r * 2, r * 2, r * 2),
                e -> foe(p, e) && mid(e).distanceToSqr(c) <= (r + e.getBbWidth() * 0.5) * (r + e.getBbWidth() * 0.5) + 1));
        if (out.size() > MAX_TARGETS) {
            out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(c)));
            return new ArrayList<>(out.subList(0, MAX_TARGETS));
        }
        return out;
    }

    /** Feinde in einem Kegel vor dem Spieler (cos: 0.7 etwa 45 Grad nach jeder Seite). */
    static List<LivingEntity> cone(ServerPlayer p, double range, double cos) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize();
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : foes(p, eye, range)) {
            Vec3 d = mid(e).subtract(eye);
            if (d.lengthSqr() < 2.25 || d.normalize().dot(look) >= cos) out.add(e);
        }
        return out;
    }

    /** Anvisierter Feind mit freier Sicht oder null. */
    static LivingEntity aim(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize();
        LivingEntity best = null;
        double bd = 0.86;
        for (LivingEntity e : foes(p, eye.add(look.scale(range / 2)), range / 2 + 2)) {
            Vec3 d = mid(e).subtract(eye);
            double len = d.length();
            if (len > range || len < 0.1) continue;
            double dot = d.scale(1 / len).dot(look);
            if (dot > bd && p.hasLineOfSight(e)) { bd = dot; best = e; }
        }
        return best;
    }

    static LivingEntity nearest(ServerPlayer p, Vec3 c, double r, Set<? extends Entity> not) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : foes(p, c, r)) {
            double d = e.distanceToSqr(c);
            if (d < bd && !not.contains(e)) { bd = d; best = e; }
        }
        return best;
    }

    /** Stelle, auf die der Spieler schaut: Feind, Block oder Ende der Reichweite, auf den Boden gesetzt. */
    static Vec3 aimPoint(ServerPlayer p, double range) {
        LivingEntity t = aim(p, range);
        if (t != null) return t.position();
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getLocation();
        if (hit.getType() != HitResult.Type.MISS) at = at.subtract(p.getLookAngle().scale(0.3));
        return ground(p.level(), at);
    }

    static Vec3 ground(ServerLevel l, Vec3 at) {
        BlockPos.MutableBlockPos b = BlockPos.containing(at).mutable();
        for (int i = 0; i < 8; i++) {
            if (solid(l, b)) return new Vec3(at.x, b.getY() + 1, at.z);
            b.move(0, -1, 0);
        }
        return at;
    }

    static boolean solid(ServerLevel l, BlockPos b) { return !l.getBlockState(b).getCollisionShape(l, b).isEmpty(); }

    static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    static boolean boss(Entity v) {
        Tracked t = Mobs.get(v);
        if (t != null) return t.spec.boss;
        return v.entityTags().contains("fs_boss") || v instanceof EnderDragon || v instanceof WitherBoss || v instanceof Warden || v instanceof ElderGuardian;
    }

    static boolean elite(Entity v) {
        Tracked t = Mobs.get(v);
        return t != null ? t.spec.boss || t.spec.elite : boss(v);
    }

    /** Sprung-Gates (Himmelsturm, Hindernislauf): dort gibt es keine Bewegungsfaehigkeiten. */
    static boolean mobility(ServerPlayer p) {
        if (p.level().dimension() != Instances.DUNGEON) return true;
        Instance i = Dungeons.of(p);
        return i == null || i.style != Style.TURM && i.kind != Gate.Kind.PARKOUR && !Dungeons.jumpArea(p);
    }

    static void noMobility(ServerPlayer p) { Msg.actionbar(p, Msg.t("Dieses Gate bindet dich an den Boden.", ChatFormatting.RED)); }

    // ---------------------------------------------------------------- Wirkung

    static void hit(Ctx c, LivingEntity e, double dmg) { GearCombat.hurt(c.p, e, dmg); }

    /** Zustand auf ein Ziel; Bosse werden nur leicht gebremst. */
    static void effect(Ctx c, LivingEntity e, Holder<MobEffect> eff, int ticks, int amp) {
        if (!valid(c.p, e)) return;
        boolean boss = boss(e);
        e.addEffect(new MobEffectInstance(eff, boss ? ticks / 2 : ticks, boss ? Math.min(amp, 0) : amp), c.p);
    }

    static void slow(Ctx c, LivingEntity e, int ticks, int amp) { effect(c, e, MobEffects.SLOWNESS, ticks, amp); }

    private static double give(LivingEntity e) { return boss(e) ? 0 : 1 - Math.min(1, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)); }

    static void push(LivingEntity e, Vec3 from, double power, double up) {
        double f = give(e);
        if (f <= 0.01) return;
        Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) d = new Vec3(e.getRandom().nextDouble() - 0.5, 0, e.getRandom().nextDouble() - 0.5);
        move(e, d.normalize().scale(power * f).add(0, up * f, 0));
    }

    static void pull(LivingEntity e, Vec3 to, double power, double up) {
        double f = give(e);
        Vec3 d = to.subtract(e.position());
        double len = d.length();
        if (f <= 0.01 || len < 0.8) return;
        move(e, d.scale(Math.min(power, len * 0.35) * f / len).add(0, up * f, 0));
    }

    private static void move(Entity e, Vec3 add) {
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.6, 1, 0.6).add(add));
        e.needsSync = true;
    }

    /** Spieler bewegen (Client muss es erfahren). */
    static void fling(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.needsSync = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.fallDistance = 0;
    }

    /** Kurzer Schutz vor Fallschaden nach einem Sprung. */
    static void soft(ServerPlayer p, int ticks) {
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            if (p.isRemoved()) return false;
            p.fallDistance = 0;
            return ++n[0] < ticks;
        });
    }

    static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    static void say(ServerPlayer p, String s, ChatFormatting c) { Msg.actionbar(p, Msg.t(s, c, ChatFormatting.BOLD)); }

    // ---------------------------------------------------------------- Formen

    /** Druckwelle: Schaden und Stoss im Umkreis. */
    static void nova(Ctx c, Vec3 at, double r, double dmg, double push, ParticleOptions part) {
        for (int i = 1; i <= 3; i++) Effects.ring(c.l, at, r * i / 3, part, 8 + 8 * i);
        for (LivingEntity e : foes(c.p, at, r)) {
            hit(c, e, dmg);
            if (push > 0) push(e, at, push, push * 0.35);
        }
    }

    /**
     * Partikelgeschoss (keine Entity). Trifft Feinde im Radius um den Weg,
     * endet an Bloecken. onHit bekommt Ziel und Ort, end den letzten Ort.
     */
    static void bolt(Ctx c, Vec3 from, Vec3 dir, double speed, double range, double radius, boolean pierce, ParticleOptions part,
                     BiConsumer<LivingEntity, Vec3> onHit, Consumer<Vec3> end) {
        Vec3 d = dir.normalize();
        Vec3[] at = {from};
        double[] gone = {0};
        Set<UUID> done = new HashSet<>();
        Tasks.repeat(1, 1, s -> {
            if (!c.ok()) return false;
            double left = speed;
            while (left > 0) {
                double step = Math.min(0.5, left);
                left -= step;
                gone[0] += step;
                Vec3 q = at[0].add(d.scale(step));
                if (gone[0] > range || solid(c.l, BlockPos.containing(q))) {
                    if (end != null) end.accept(at[0]);
                    return false;
                }
                at[0] = q;
                c.l.sendParticles(part, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
                for (LivingEntity e : c.l.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(q, radius * 2, radius * 2, radius * 2), e -> foe(c.p, e))) {
                    if (!done.add(e.getUUID())) continue;
                    onHit.accept(e, q);
                    if (pierce) continue;
                    if (end != null) end.accept(q);
                    return false;
                }
            }
            return true;
        });
    }

    /** Sofortstrahl durch alles bis zum naechsten Block. */
    static void beam(Ctx c, Vec3 from, Vec3 dir, double range, double radius, ParticleOptions part, Consumer<LivingEntity> onHit) {
        Vec3 d = dir.normalize();
        BlockHitResult hit = c.l.clip(new ClipContext(from, from.add(d.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.p));
        Vec3 to = hit.getLocation();
        double len = from.distanceTo(to);
        Effects.line(c.l, from, to, part, 0.45);
        Set<UUID> done = new HashSet<>();
        for (double s = 0.5; s <= len; s += Math.max(0.5, radius)) {
            Vec3 q = from.add(d.scale(s));
            for (LivingEntity e : c.l.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(q, radius * 2, radius * 2, radius * 2), e -> foe(c.p, e))) {
                if (done.size() < MAX_TARGETS && done.add(e.getUUID())) onHit.accept(e);
            }
        }
    }

    /** Wiederholt `run` (Nummer ab 0), solange der Spieler da ist und run true liefert. */
    static void steps(Ctx c, int delay, int every, int times, IntPredicate run) {
        int[] n = {0};
        Tasks.repeat(Math.max(1, delay), every, s -> {
            if (!c.ok()) return false;
            return run.test(n[0]) && ++n[0] < times;
        });
    }

    /** Funke von Ziel zu Ziel. */
    static void chain(Ctx c, LivingEntity first, int jumps, double range, double dmg, ParticleOptions part, boolean hitFirst) {
        Set<LivingEntity> done = new HashSet<>();
        done.add(first);
        if (hitFirst) hit(c, first, dmg);
        Vec3 from = mid(first);
        for (int i = 0; i < jumps; i++) {
            LivingEntity n = nearest(c.p, from, range, done);
            if (n == null) return;
            Effects.line(c.l, from, mid(n), part, 0.3);
            hit(c, n, dmg);
            done.add(n);
            from = mid(n);
        }
    }

    /** Geschoss, das seinem Ziel folgt. */
    static void homing(Ctx c, Vec3 from, Vec3 dir, LivingEntity target, double speed, int life, ParticleOptions part, Consumer<LivingEntity> onHit) {
        Vec3[] at = {from};
        Vec3[] d = {dir.normalize()};
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            if (!c.ok() || ++n[0] > life || !foe(c.p, target)) return false;
            Vec3 want = mid(target).subtract(at[0]);
            if (want.length() <= speed + 0.4) {
                onHit.accept(target);
                return false;
            }
            d[0] = d[0].scale(0.7).add(want.normalize().scale(0.3)).normalize();
            Vec3 q = at[0].add(d[0].scale(speed));
            if (solid(c.l, BlockPos.containing(q))) q = at[0].add(0, 0.35, 0);
            at[0] = q;
            c.l.sendParticles(part, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0);
            return true;
        });
    }

    /** Spaeter ausfuehren, wenn der Spieler dann noch da ist. */
    static void later(Ctx c, int ticks, Runnable r) { Tasks.later(ticks, () -> { if (c.ok()) r.run(); }); }

    /** Feld am Boden: Partikel und Wirkung auf Feinde darin. */
    static void zone(Ctx c, Vec3 at, double r, int ticks, int every, ParticleOptions part, Consumer<LivingEntity> each) {
        steps(c, 1, every, Math.max(1, ticks / every), i -> {
            c.l.sendParticles(part, at.x, at.y + 0.4, at.z, (int) (6 + r * 5), r * 0.45, 0.25, r * 0.45, 0.01);
            Effects.ring(c.l, at, r, part, (int) (8 + r * 4));
            for (LivingEntity e : foes(c.p, at, r)) each.accept(e);
            return true;
        });
    }

    /** Linie am Boden nach vorn, trifft jeden einmal. */
    static void crawl(Ctx c, Vec3 dir, int range, double r, int perTick, ParticleOptions part, Consumer<LivingEntity> each) {
        Vec3 start = c.p.position(), f = new Vec3(dir.x, 0, dir.z).normalize();
        Set<UUID> done = new HashSet<>();
        steps(c, 1, 1, Math.max(1, range / perTick), i -> {
            for (int k = 0; k < perTick; k++) {
                Vec3 at = start.add(f.scale(1 + i * perTick + k));
                if (solid(c.l, BlockPos.containing(at.add(0, 1, 0)))) return false;
                Vec3 g = ground(c.l, at.add(0, 1.2, 0));
                c.l.sendParticles(part, g.x, g.y + 0.4, g.z, 12, r * 0.35, 0.35, r * 0.35, 0.02);
                for (LivingEntity e : foes(c.p, g.add(0, 0.7, 0), r)) if (done.add(e.getUUID())) each.accept(e);
            }
            return true;
        });
    }

    /** Kreisende Lichter um den Spieler; alle `every` Takte wirken sie auf Feinde im Radius. */
    static void orbit(Ctx c, int ticks, double radius, int n, ParticleOptions part, int every, Consumer<LivingEntity> each) {
        steps(c, 1, 1, ticks, i -> {
            Vec3 at = c.p.position().add(0, 0.9, 0);
            for (int k = 0; k < n; k++) {
                double a = i * 0.25 + k * Math.PI * 2 / n;
                c.l.sendParticles(part, at.x + Math.cos(a) * radius, at.y, at.z + Math.sin(a) * radius, 1, 0.06, 0.06, 0.06, 0);
            }
            if (i % every == 0) for (LivingEntity e : foes(c.p, at, radius + 0.6)) each.accept(e);
            return true;
        });
    }

    /** Teleport auf kurze Strecke; false, wenn dort kein Platz ist. */
    static boolean blink(Ctx c, Vec3 to, ParticleOptions part) {
        if (!Actives.free(c.p, to)) return false;
        Effects.burst(c.l, c.p.position().add(0, 1, 0), part, 20, 0.4, 0.05);
        c.p.teleportTo(c.l, to.x, to.y, to.z, Set.of(), c.p.getYRot(), c.p.getXRot(), false);
        c.p.fallDistance = 0;
        Effects.burst(c.l, to.add(0, 1, 0), part, 20, 0.4, 0.05);
        return true;
    }

    /** Freier Weg vom Spieler zu diesem Punkt? */
    static boolean clear(Ctx c, Vec3 to) {
        return c.l.clip(new ClipContext(c.p.getEyePosition(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.p)).getType() == HitResult.Type.MISS;
    }

    /** Sprung nach vorn, der alles auf dem Weg einmal trifft. */
    static void ram(Ctx c, double power, int ticks, double dmg, ParticleOptions part) {
        Vec3 look = c.p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) flat = Vec3.directionFromRotation(0, c.p.getYRot());
        flat = flat.normalize();
        fling(c.p, new Vec3(flat.x * power, 0.22, flat.z * power));
        Set<UUID> done = new HashSet<>();
        steps(c, 1, 1, ticks, i -> {
            c.p.fallDistance = 0;
            Vec3 at = c.p.position().add(0, 0.9, 0);
            Effects.burst(c.l, at, part, 4, 0.3, 0.02);
            for (LivingEntity e : foes(c.p, at, 2.0)) {
                if (!done.add(e.getUUID())) continue;
                hit(c, e, dmg);
                push(e, c.p.position(), 0.5, 0.25);
            }
            return true;
        });
    }

    /** Hochspringen und beim Landen ausloesen (spaetestens nach 3 s). */
    static void leap(Ctx c, Vec3 v, Consumer<Vec3> land) {
        fling(c.p, v);
        soft(c.p, 70);
        boolean[] done = {false};
        steps(c, 6, 1, 60, i -> {
            if (done[0]) return false;
            Effects.burst(c.l, c.p.position().add(0, 0.5, 0), ParticleTypes.CLOUD, 2, 0.2, 0.01);
            if (c.p.onGround() || c.p.isInWater()) {
                done[0] = true;
                land.accept(c.p.position());
                return false;
            }
            return true;
        });
    }
}
