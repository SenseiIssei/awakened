package dev.awakened.server.system.skills;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.Combat;
import dev.awakened.server.mobs.Effects;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;

/**
 * Gemeinsames Handwerkszeug aller Faehigkeiten: Zielwahl (nie Spieler, Helfer,
 * Begleiter, zahme Tiere, Dorfbewohner), Schaden ohne Verzauberungsketten,
 * Kontrolle mit Schutz gegen Dauerstun, Bewegung mit Dungeon-Grenzen.
 */
public final class Kit {
    private Kit() {}

    // ---------------------------------------------------------------- Ablauf

    static boolean ok(ServerPlayer p, ServerLevel l) {
        return !p.isRemoved() && !p.hasDisconnected() && p.isAlive() && p.level() == l && !p.isSpectator();
    }

    /**
     * Laeuft alle `every` Ticks, hoechstens `ticks` lang. step bekommt die
     * laufende Nummer (0, 1, 2, ..) und beendet mit false. end laeuft immer
     * genau einmal, auch bei Tod, Abmelden oder Fehler.
     */
    static void run(Cast c, int ticks, int every, IntPredicate step, Runnable end) {
        int[] n = {0};
        Tasks.repeat(1, every, s -> {
            boolean go = false;
            try {
                go = c.ok() && step.test(n[0]);
            } catch (Exception e) {
                Awakened.LOG.error("Faehigkeit " + c.s.id, e);
            }
            n[0]++;
            if (go && n[0] * every < ticks) return true;
            if (end != null) {
                try { end.run(); } catch (Exception e) { Awakened.LOG.error("Faehigkeit Ende " + c.s.id, e); }
            }
            return false;
        });
    }

    static void later(Cast c, int ticks, Runnable r) {
        Tasks.later(ticks, () -> { if (c.ok()) r.run(); });
    }

    // ---------------------------------------------------------------- Ziele

    /** Darf eine Faehigkeit dieses Wesen ueberhaupt beruehren? */
    public static boolean valid(ServerPlayer p, Entity e) {
        if (!(e instanceof LivingEntity t) || t == p || !t.isAlive() || t.isRemoved() || t.level() != p.level()) return false;
        if (t instanceof Player || t instanceof ArmorStand || t instanceof AbstractVillager) return false;
        Set<String> tags = t.entityTags();
        if (tags.contains("fs_shadow") || tags.contains("fs_pet") || tags.contains(Deko.OWN) || Mobs.ownerTag(t) != null) return false;
        if (t instanceof TamableAnimal ta && ta.isTame()) return false;
        if (t instanceof OwnableEntity o && o.getOwnerReference() != null && !(t instanceof Enemy)) return false;
        // Dorf- und Schneegolems, ausser es sind eigene Gegner auf Golem-Basis.
        if (t instanceof AbstractGolem && !(t instanceof Enemy) && !Mobs.isCustom(t)) return false;
        return !p.isAlliedTo(t);
    }

    /** Feind: fuer alles, was nicht gezielt auf ein Wesen geht (Flaechen, Ketten, Geister). */
    public static boolean hostile(ServerPlayer p, Entity e) {
        if (!valid(p, e)) return false;
        boolean involved = e instanceof Mob m && m.getTarget() == p || p.getLastHurtMob() == e && p.tickCount - p.getLastHurtMobTimestamp() < 200;
        if (involved || Mobs.isCustom(e)) return true;
        return e instanceof Enemy && !(e instanceof Enderman) && !(e instanceof ZombifiedPiglin);
    }

    public static boolean boss(Entity e) {
        Tracked t = Mobs.get(e);
        if (t != null && t.spec.boss) return true;
        return e.entityTags().contains("fs_boss") || e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden || e instanceof ElderGuardian;
    }

    public static boolean elite(Entity e) {
        Tracked t = Mobs.get(e);
        return t != null && t.spec.elite;
    }

    static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    private static boolean clear(ServerLevel l, Vec3 a, Vec3 b, Entity by) {
        return l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getType() == HitResult.Type.MISS;
    }

    /** Sichtlinie von einem Punkt, damit Flaechen nicht durch Waende wirken. */
    private static boolean sees(ServerLevel l, Vec3 from, LivingEntity e, Entity by) {
        return clear(l, from, mid(e), by) || clear(l, from, e.getEyePosition(), by);
    }

    /** Feinde im Umkreis (Kugel), naechste zuerst, hoechstens 24, nicht durch Waende. */
    static List<LivingEntity> area(Cast c, Vec3 at, double r) {
        Vec3 from = at.add(0, 0.8, 0);
        List<LivingEntity> out = new ArrayList<>(c.l.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(from, r * 2 + 1, r * 2 + 1, r * 2 + 1), e -> {
            if (!hostile(c.p, e)) return false;
            double reach = r + e.getBbWidth() * 0.5;
            return mid(e).distanceToSqr(from) <= reach * reach || e.position().distanceToSqr(at) <= reach * reach;
        }));
        out.sort((a, b) -> Double.compare(a.distanceToSqr(at), b.distanceToSqr(at)));
        List<LivingEntity> seen = new ArrayList<>();
        for (LivingEntity e : out) {
            if (!sees(c.l, from, e, c.p)) continue;
            seen.add(e);
            if (seen.size() >= 24) break;
        }
        return seen;
    }

    /** Feinde vor dem Spieler: Reichweite und kleinster Kosinus zur Blickrichtung. */
    static List<LivingEntity> cone(Cast c, double range, double dot) {
        Vec3 look = c.look(), eye = c.eye();
        List<LivingEntity> out = area(c, c.pos(), range);
        out.removeIf(e -> {
            Vec3 to = mid(e).subtract(eye);
            return to.length() > 1.6 && to.normalize().dot(look) < dot;
        });
        return out;
    }

    /** Feinde nahe an einer Strecke. */
    static List<LivingEntity> along(Cast c, Vec3 a, Vec3 b, double width) {
        Vec3 d = b.subtract(a);
        double len = Math.max(0.01, d.length());
        Vec3 n = d.scale(1 / len);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : c.l.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width + 1), e -> hostile(c.p, e))) {
            Vec3 m = mid(e);
            double t = Math.max(0, Math.min(len, m.subtract(a).dot(n)));
            Vec3 q = a.add(n.scale(t));
            if (q.distanceTo(m) > width + e.getBbWidth() * 0.5 && q.distanceTo(e.position()) > width + e.getBbWidth() * 0.5) continue;
            if (!sees(c.l, q, e, c.p)) continue;
            out.add(e);
            if (out.size() >= 24) break;
        }
        return out;
    }

    /** Anvisiertes Wesen mit Sichtlinie oder null. */
    static LivingEntity aim(Cast c, double range) {
        Vec3 eye = c.eye(), look = c.look(), end = eye.add(look.scale(range));
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : c.l.getEntitiesOfClass(LivingEntity.class, c.p.getBoundingBox().inflate(range), e -> valid(c.p, e))) {
            double d = e.distanceTo(c.p);
            if (d > range + e.getBbWidth()) continue;
            boolean ray = e.getBoundingBox().inflate(0.4).clip(eye, end).isPresent();
            double dot = mid(e).subtract(eye).normalize().dot(look);
            if (!ray && (dot < 0.94 || !hostile(c.p, e))) continue;
            if (!c.p.hasLineOfSight(e)) continue;
            double score = d - (ray ? 100 : 0) - dot * 2;
            if (score < bd) { bd = score; best = e; }
        }
        return best;
    }

    static LivingEntity nearest(Cast c, Vec3 at, double r, Set<UUID> not) {
        for (LivingEntity e : area(c, at, r)) if (not == null || !not.contains(e.getUUID())) return e;
        return null;
    }

    /** Bodenpunkt, auf den der Spieler schaut (hoechstens `range` entfernt). */
    static Vec3 ground(Cast c, double range) {
        Vec3 eye = c.eye();
        BlockHitResult h = c.l.clip(new ClipContext(eye, eye.add(c.look().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.p));
        Vec3 at = h.getLocation();
        if (h.getType() != HitResult.Type.MISS) at = at.add(Vec3.atLowerCornerOf(h.getDirection().getUnitVec3i()).scale(0.2));
        BlockHitResult d = c.l.clip(new ClipContext(at, at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, c.p));
        return d.getType() == HitResult.Type.MISS ? new Vec3(at.x, c.p.getY(), at.z) : d.getLocation();
    }

    /** Ende einer Strecke vor der ersten Wand. */
    static Vec3 reach(Cast c, Vec3 from, Vec3 dir, double range) {
        BlockHitResult h = c.l.clip(new ClipContext(from, from.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.p));
        return h.getType() == HitResult.Type.MISS ? from.add(dir.scale(range)) : h.getLocation().subtract(dir.scale(0.2));
    }

    // ---------------------------------------------------------------- Schaden

    /** Wahr, waehrend eine Faehigkeit Schaden austeilt. */
    static boolean own;

    /** Klingenartiger Schaden, Ruestung zaehlt. */
    static float phys(Cast c, LivingEntity t, double dmg) { return hurt(c, t, dmg, false); }

    /** Magischer Schaden. */
    static float mag(Cast c, LivingEntity t, double dmg) { return hurt(c, t, dmg * 0.9, true); }

    /**
     * Verursacher ist der Spieler, direkter Ausloeser niemand: so zaehlt der
     * Treffer weder als Nahkampf noch als Pfeil, und Combat.hurtQuiet haelt
     * die Verzauberungen still.
     */
    private static float hurt(Cast c, LivingEntity t, double dmg, boolean magic) {
        if (!valid(c.p, t) || dmg <= 0) return 0;
        dmg *= Guard.outgoing(c, t);
        DamageSource src = c.l.damageSources().source(magic ? DamageTypes.INDIRECT_MAGIC : DamageTypes.PLAYER_ATTACK, null, c.p);
        float before = t.getHealth();
        Vec3 vel = t.getDeltaMovement();
        boolean was = own;
        own = true;
        try {
            c.p.setLastHurtMob(t); // Schatten und Wesen helfen mit
            Combat.hurtQuiet(c.l, t, src, (float) dmg);
        } finally {
            own = was;
        }
        // Kein zufaelliger Rueckstoss: Bewegung macht die Faehigkeit selbst.
        if (t.isAlive()) {
            t.setDeltaMovement(vel);
            t.needsSync = true;
        }
        float dealt = Math.max(0, before - Math.max(0, t.getHealth()));
        if (dealt > 0) Guard.dealt(c, t, dealt);
        return dealt;
    }

    /** Heilung mit Deckel je Sekunde. */
    static void heal(ServerPlayer p, double n) {
        if (!p.isAlive() || p.getHealth() >= p.getMaxHealth()) return;
        double h = Rt.of(p).takeHeal(n);
        if (h <= 0) return;
        p.heal((float) h);
        p.level().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.9, p.getZ(), 1, 0.3, 0.1, 0.3, 0);
    }

    /** Eigenes Leben opfern, nie unter 2. false = zu wenig Leben. */
    static boolean sacrifice(Cast c, double part) {
        float cost = (float) (c.p.getMaxHealth() * part);
        if (c.p.getHealth() - cost < 2) {
            Msg.actionbar(c.p, Msg.t("Zu wenig Leben für dieses Opfer", ChatFormatting.DARK_RED));
            return false;
        }
        c.p.setHealth(c.p.getHealth() - cost);
        burst(c, c.pos().add(0, 1, 0), Effects.dust(0xA00018, 1.4f), 18, 0.35, 0);
        return true;
    }

    // ---------------------------------------------------------------- Kontrolle

    /** Bis wann ein Wesen nicht erneut festgesetzt werden kann. */
    private static final Map<UUID, Long> ROOT_FREE = new HashMap<>();

    static void sweep() { ROOT_FREE.values().removeIf(t -> t <= Tasks.tick); }
    static void clearControl() { ROOT_FREE.clear(); }

    /** Verlangsamen. Bosse nur schwach und kurz. */
    static void slow(Cast c, LivingEntity t, int ticks, int amp) {
        if (!valid(c.p, t)) return;
        if (boss(t)) { ticks = Math.min(ticks, 30); amp = 0; }
        else if (elite(t)) { amp = Math.min(amp, 2); ticks = Math.min(ticks, 60); }
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, Math.min(3, amp)), c.p);
    }

    static void effect(Cast c, LivingEntity t, Holder<MobEffect> e, int ticks, int amp) {
        if (!valid(c.p, t)) return;
        t.addEffect(new MobEffectInstance(e, boss(t) ? Math.min(40, ticks) : ticks, boss(t) ? 0 : amp), c.p);
    }

    /**
     * Festsetzen. Danach ist das Ziel eine Weile immun, Elite halb so lang,
     * Bosse nur ein kurzes Stocken.
     */
    static boolean root(Cast c, LivingEntity t, int ticks) {
        if (!valid(c.p, t)) return false;
        Long free = ROOT_FREE.get(t.getUUID());
        if (free != null && free > Tasks.tick) { slow(c, t, 20, 0); return false; }
        if (boss(t)) {
            slow(c, t, 15, 0);
            ROOT_FREE.put(t.getUUID(), Tasks.tick + 260);
            return false;
        }
        int n = Math.min(50, elite(t) ? ticks / 2 : ticks);
        ROOT_FREE.put(t.getUUID(), Tasks.tick + n + (elite(t) ? 180 : 110));
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, n, 6), c.p);
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, n, 0), c.p);
        t.setDeltaMovement(0, Math.min(0, t.getDeltaMovement().y), 0);
        t.needsSync = true;
        if (t instanceof Mob m) m.getNavigation().stop();
        return true;
    }

    /** Anteil, zu dem sich ein Ziel ueberhaupt schieben laesst. */
    private static double movable(LivingEntity t) {
        if (boss(t)) return 0;
        AttributeInstance a = t.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        double f = 1 - Math.min(1, a == null ? 0 : a.getValue());
        return elite(t) ? f * 0.5 : f;
    }

    static void push(Cast c, LivingEntity t, Vec3 v) {
        if (!valid(c.p, t)) return;
        double f = movable(t);
        if (f <= 0.01) return;
        Vec3 m = v.scale(f);
        if (m.length() > 1.6) m = m.normalize().scale(1.6);
        t.setDeltaMovement(m.x, Math.min(0.8, m.y), m.z);
        t.needsSync = true;
    }

    /** Von einem Punkt weg. */
    static void away(Cast c, LivingEntity t, Vec3 from, double power, double up) {
        Vec3 d = t.position().subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) d = c.flat();
        push(c, t, d.normalize().scale(power).add(0, up, 0));
    }

    /** Zu einem Punkt hin. */
    static void pull(Cast c, LivingEntity t, Vec3 to, double power) {
        Vec3 d = to.subtract(t.position());
        double len = d.length();
        if (len < 0.8) return;
        push(c, t, d.scale(Math.min(power, len * 0.35) / len).add(0, 0.06, 0));
    }

    // ---------------------------------------------------------------- Geschosse

    /** Feindliche Geschosse im Umkreis. */
    static List<Projectile> shots(Cast c, Vec3 at, double r) {
        return c.l.getEntitiesOfClass(Projectile.class, AABB.ofSize(at, r * 2, r * 2, r * 2), pr ->
                pr.position().distanceToSqr(at) <= r * r && pr.getOwner() instanceof Mob m && valid(c.p, m));
    }

    /** Geschoss aufloesen und einen Funken zum Schuetzen zurueckschicken (trifft nur ihn). */
    static void bounce(Cast c, Projectile pr, double dmg) {
        LivingEntity to = pr.getOwner() instanceof LivingEntity o ? o : null;
        Vec3 from = pr.position();
        pr.discard();
        burst(c, from, ParticleTypes.ENCHANTED_HIT, 8, 0.15, 0.1);
        c.snd(from, net.minecraft.sounds.SoundEvents.BREEZE_DEFLECT, 0.8f, 1.2f);
        if (to == null || dmg <= 0) return;
        bolt(c, from, to, ParticleTypes.CRIT, 0.9, () -> mag(c, to, dmg));
    }

    /** Partikelgeschoss, das dem Ziel folgt und hoechstens 40 Ticks lebt. */
    static void bolt(Cast c, Vec3 from, LivingEntity to, ParticleOptions part, double speed, Runnable impact) {
        Vec3[] at = {from};
        run(c, 40, 1, n -> {
            if (!to.isAlive() || to.level() != c.l) return false;
            Vec3 d = mid(to).subtract(at[0]);
            double len = d.length();
            if (len <= speed + 0.3) {
                impact.run();
                return false;
            }
            at[0] = at[0].add(d.scale(speed / len));
            c.l.sendParticles(part, at[0].x, at[0].y, at[0].z, 2, 0.04, 0.04, 0.04, 0.01);
            return true;
        }, null);
    }

    // ---------------------------------------------------------------- Bewegung

    public static boolean inDungeon(Entity e) { return e.level().dimension() == Instances.DUNGEON; }

    private static boolean deny(ServerPlayer p) {
        Msg.actionbar(p, Msg.t("Das Gate lässt hier keinen solchen Schub zu.", ChatFormatting.RED));
        Msg.privateSound(p, net.minecraft.sounds.SoundEvents.VILLAGER_NO, 0.4f, 1.4f);
        return false;
    }

    /** Durchgehender Boden in dieser Richtung? (Eine Wand beendet die Pruefung.) */
    static boolean floorPath(ServerPlayer p, Vec3 flat, double dist) {
        ServerLevel l = p.level();
        Vec3 a = p.position();
        for (double s = 0; s <= dist + 1e-6; s += 0.5) {
            Vec3 q = a.add(flat.scale(s));
            if (s > 0 && !l.noCollision(p, p.getBoundingBox().deflate(0.05).move(flat.scale(s)).move(0, 0.1, 0))) return true;
            if (l.noCollision(new AABB(q.x - 0.2, q.y - 1.3, q.z - 0.2, q.x + 0.2, q.y + 0.1, q.z + 0.2))) return false;
        }
        return true;
    }

    private static Vec3 flatOf(Vec3 v) {
        Vec3 f = v.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-6 ? Vec3.ZERO : f.normalize();
    }

    /**
     * Schub. In der Dungeon-Dimension kurz, flach und nur ueber durchgehendem
     * Boden, damit keine Sprungstrecke abgekuerzt wird.
     */
    public static boolean launch(ServerPlayer p, Vec3 v) {
        if (inDungeon(p)) {
            SkillCfg cfg = SkillCfg.I;
            Vec3 dir = flatOf(v);
            if (!cfg.dungeonMobility || !floorPath(p, dir, cfg.dungeonMaxDistance + 1)) return deny(p);
            double h = Math.min(v.horizontalDistance(), cfg.dungeonMaxDistance * 0.16);
            v = new Vec3(dir.x * h, Math.max(-1.5, Math.min(0.25, v.y)), dir.z * h);
        }
        motion(p, v);
        return true;
    }

    static void motion(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.needsSync = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    /** Weitester freier Punkt in Blickrichtung oder null. Nie durch Bloecke. */
    static Vec3 blinkTarget(ServerPlayer p, Vec3 dir, double max) {
        ServerLevel l = p.level();
        if (inDungeon(p)) {
            SkillCfg cfg = SkillCfg.I;
            dir = flatOf(dir);
            max = Math.min(max, cfg.dungeonMaxDistance);
            if (!cfg.dungeonMobility || dir == Vec3.ZERO || !floorPath(p, dir, max + 0.5)) { deny(p); return null; }
        }
        AABB box = p.getBoundingBox().deflate(0.05);
        Vec3 a = p.position(), best = null;
        for (double s = 0.25; s <= max + 1e-6; s += 0.25) {
            Vec3 step = dir.scale(s);
            AABB b = box.move(step).move(0, 0.06, 0);
            BlockPos bp = BlockPos.containing(a.add(step));
            if (!l.noCollision(p, b) || !l.getWorldBorder().isWithinBounds(bp) || bp.getY() <= l.getMinY()) break;
            if (s >= 1.5) best = a.add(step);
        }
        return best;
    }

    /** Freier Platz bei `to`, vom Spieler aus sichtbar; in Dungeons nur nah und ueber Boden. */
    public static boolean canStepTo(ServerPlayer p, Vec3 to) {
        ServerLevel l = p.level();
        Vec3 d = to.subtract(p.position());
        if (inDungeon(p)) {
            SkillCfg cfg = SkillCfg.I;
            if (!cfg.dungeonMobility || d.horizontalDistance() > cfg.dungeonMaxDistance + 1 || Math.abs(d.y) > 1.2) return false;
            if (!floorPath(p, flatOf(d), d.horizontalDistance())) return false;
        }
        if (!l.getWorldBorder().isWithinBounds(BlockPos.containing(to))) return false;
        if (!l.noCollision(p, p.getBoundingBox().deflate(0.05).move(d).move(0, 0.06, 0))) return false;
        Vec3 top = to.add(0, p.getEyeHeight(), 0);
        return clear(l, p.getEyePosition(), top, p) && clear(l, p.position().add(0, 0.5, 0), to.add(0, 0.5, 0), p);
    }

    static void teleport(ServerPlayer p, Vec3 to, float yaw, float pitch) {
        p.teleportTo(p.level(), to.x, to.y, to.z, Set.of(), yaw, pitch, false);
        p.fallDistance = 0;
    }

    /** Steht der Spieler (fast) auf? */
    static boolean grounded(ServerPlayer p) {
        return p.onGround() || !p.level().noCollision(p, p.getBoundingBox().move(0, -0.25, 0));
    }

    // ---------------------------------------------------------------- Zeichnen

    static void burst(Cast c, Vec3 at, ParticleOptions part, int n, double spread, double speed) {
        c.l.sendParticles(part, at.x, at.y, at.z, n, spread, spread, spread, speed);
    }

    static void ring(Cast c, Vec3 at, double r, ParticleOptions part, int n) { Effects.ring(c.l, at, r, part, n); }

    static void line(Cast c, Vec3 a, Vec3 b, ParticleOptions part, double step) { Effects.line(c.l, a, b, part, step); }

    /** Sichelfoermiger Hieb vor dem Spieler, in seiner Blickebene gekippt. */
    static void arc(Cast c, double r, double tilt, ParticleOptions part) {
        Vec3 look = c.look(), side = new Vec3(-look.z, 0, look.x);
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(look).normalize().scale(-1);
        Vec3 o = c.eye().add(0, -0.4, 0);
        for (int i = -8; i <= 8; i++) {
            double a = i / 8.0 * 1.15;
            Vec3 d = look.scale(Math.cos(a) * r).add(side.scale(Math.sin(a) * r * Math.cos(tilt))).add(up.scale(Math.sin(a) * r * Math.sin(tilt)));
            Vec3 q = o.add(d);
            c.l.sendParticles(part, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }
}
