package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Map;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pfeile in der Luft: Pfeilfaecher (zusaetzliche Pfeile), Zielsucher (lenken),
 * Blinkpfeil (teleportieren), Heimkehrpfeil (zurueckfliegen), Spiegelhaut und
 * Bollwerk (Geschosse zurueckwerfen).
 * Jeder Pfeil wird beim ersten Laden mit fs_shot markiert, damit er nach einem
 * Chunk-Wechsel oder Neustart nicht noch einmal zaehlt.
 */
public final class Arrows {
    private Arrows() {}

    static final String SHOT = "fs_shot";
    /** Zusatzpfeile des Faechers: kein Einsammeln, keine Ausloese-Effekte. */
    public static final String FAN = "fs_fan";
    private static final int MAX_TRACKED = 200;
    private static final int MAX_AGE = 100;

    private static final class Shot {
        final AbstractArrow arrow;
        final int homing;
        boolean blink;
        LivingEntity target;
        int age;

        Shot(AbstractArrow arrow, int homing, boolean blink) {
            this.arrow = arrow;
            this.homing = homing;
            this.blink = blink;
        }
    }

    private static final List<Shot> LIVE = new ArrayList<>();

    /** ENTITY_LOAD: laeuft mitten in addFreshEntity, deshalb hier nur vormerken. */
    static void onLoad(Entity e, ServerLevel l) {
        if (!(e instanceof AbstractArrow arrow) || !Cfg.I.enchants.enabled) return;
        // Wer in Eis oder Zeit steht, schiesst auch nicht.
        if (arrow.getOwner() instanceof Mob && Hold.misses(arrow.getOwner(), arrow)) {
            Tasks.later(1, arrow::discard);
            return;
        }
        if (arrow.entityTags().contains(SHOT) || arrow.getDeltaMovement().lengthSqr() < 0.01) return;
        ItemStack bow = arrow.getWeaponItem();
        if (bow == null || bow.isEmpty()) return;
        try {
            EnumMap<Ench, Integer> m = EData.held(bow);
            if (m.isEmpty() || !(arrow.getOwner() instanceof ServerPlayer p)) return;
            arrow.addTag(SHOT);

            boolean fan = arrow.entityTags().contains(FAN);
            int homing = m.getOrDefault(Ench.HOMING, 0);
            boolean blink = !fan && m.containsKey(Ench.BLINK_ARROW) && p.isShiftKeyDown() && Combat.free(p, "blink");
            if ((homing > 0 || blink) && LIVE.size() < MAX_TRACKED) LIVE.add(new Shot(arrow, homing, blink));

            int af = m.getOrDefault(Ench.ARROW_FAN, 0);
            if (!fan && af > 0 && Combat.chance(p, 0.15 + 0.15 * af) && Combat.ready(p, "fan", 2)) {
                Vec3 pos = arrow.position(), vel = arrow.getDeltaMovement();
                ItemStack ammo = arrow.getPickupItemStackOrigin().copyWithCount(1);
                boolean crit = arrow.isCritArrow();
                Tasks.later(1, () -> fan(l, p, bow, ammo, pos, vel, crit, af >= 3 ? 4 : 2));
            }
        } catch (Exception ex) {
            Awakened.LOG.error("Verzauberung Pfeil", ex);
        }
    }

    private static void fan(ServerLevel l, ServerPlayer p, ItemStack bow, ItemStack ammo, Vec3 pos, Vec3 vel, boolean crit, int count) {
        if (p.isRemoved() || !p.isAlive() || p.level() != l) return;
        ArrowItem item = ammo.getItem() instanceof ArrowItem a ? a : (ArrowItem) Items.ARROW;
        for (int i = 0; i < count; i++) {
            float angle = (i % 2 == 0 ? 1 : -1) * 7f * (1 + i / 2);
            AbstractArrow extra = item.createArrow(l, ammo.copy(), p, bow.copy());
            extra.setPos(pos.x, pos.y, pos.z);
            extra.pickup = AbstractArrow.Pickup.DISALLOWED;
            extra.addTag(FAN);
            extra.setCritArrow(crit);
            extra.setGlowingTag(true);
            Vec3 v = vel.yRot((float) Math.toRadians(angle));
            Projectile.spawnProjectile(extra, l, ammo, x -> x.shoot(v.x, v.y, v.z, (float) v.length(), 0.5f));
        }
        Procs.hit(p, Ench.ARROW_FAN);
        Fx.crescent(l, pos, vel.lengthSqr() < 1e-4 ? Fx.flat(p) : vel.normalize(), 1.2, ParticleTypes.END_ROD, 4 * count);
        l.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.6f, 1.5f);
    }

    // ---------------------------------------------------------------- Zielsucher

    static void tick() {
        if (LIVE.isEmpty()) return;
        for (Iterator<Shot> it = LIVE.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            AbstractArrow a = s.arrow;
            if (a.isRemoved() || ++s.age > MAX_AGE || a.getDeltaMovement().lengthSqr() < 0.04
                    || !(a.getOwner() instanceof ServerPlayer p) || p.level() != a.level()) {
                it.remove();
                continue;
            }
            if (s.homing > 0) {
                try { steer(s, p, (ServerLevel) a.level()); } catch (Exception e) {
                    Awakened.LOG.error("Zielsucher", e);
                    it.remove();
                }
            }
        }
    }

    private static void steer(Shot s, ServerPlayer p, ServerLevel l) {
        AbstractArrow a = s.arrow;
        Vec3 v = a.getDeltaMovement();
        double speed = v.length();
        Vec3 dir = v.scale(1 / speed);
        if (s.target != null && (!s.target.isAlive() || s.target.level() != l)) s.target = null;
        boolean had = s.target != null;
        if (s.target == null && s.age % 2 == 0) s.target = find(l, p, a, dir, 6 + 4 * s.homing);
        if (s.target == null) return;
        if (!had) {
            Procs.hit(p, Ench.HOMING);
            Fx.snd(l, a.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.8f);
            Fx.ring(l, Fx.head(s.target), 0.5, Fx.dust(0xFFFFFF, 0.8f), 12);
        }
        Vec3 want = s.target.getBoundingBox().getCenter().subtract(a.position());
        // Vorbeigeflogen: nicht im Kreis drehen.
        if (want.lengthSqr() < 0.01 || want.normalize().dot(dir) < 0) { s.target = null; return; }
        double k = 0.18 + 0.14 * s.homing;
        Vec3 nd = dir.scale(1 - k).add(want.normalize().scale(k)).normalize().scale(speed);
        a.setDeltaMovement(nd);
        a.needsSync = true;
        Effects.line(l, a.position().subtract(v), a.position(), ParticleTypes.END_ROD, 0.35);
    }

    private static LivingEntity find(ServerLevel l, ServerPlayer p, AbstractArrow a, Vec3 dir, double r) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : Combat.around(l, a.position(), r, p)) {
            if (!hostile(e, p)) continue;
            Vec3 to = e.getBoundingBox().getCenter().subtract(a.position());
            double d = to.lengthSqr();
            if (d >= bd || to.normalize().dot(dir) < 0.35) continue;
            if (!clear(l, a.position(), e.getBoundingBox().getCenter(), a)) continue;
            best = e;
            bd = d;
        }
        return best;
    }

    /** Zielsucher lenkt nur auf Monster, eigene Mobs und Angreifer des Schuetzen. */
    static boolean hostile(LivingEntity e, ServerPlayer p) {
        if (!(e instanceof Mob m)) return false;
        return m instanceof Enemy || m.getTarget() == p || m.entityTags().contains("fs_mob");
    }

    static boolean clear(ServerLevel l, Vec3 from, Vec3 to, Entity e) {
        return l.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS;
    }

    // ---------------------------------------------------------------- Blinkpfeil

    private static boolean takeBlink(AbstractArrow a) {
        for (Shot s : LIVE) {
            if (s.arrow == a && s.blink) {
                s.blink = false;
                return true;
            }
        }
        return false;
    }

    /** Einschlag im Block (Mixin). Das Ziel liegt immer auf der Seite, die der Pfeil getroffen hat. */
    static void hitBlock(AbstractArrow a, BlockHitResult hit, ServerPlayer p) {
        if (!takeBlink(a)) return;
        Vec3 n = hit.getDirection().getUnitVec3();
        Vec3 out = hit.getLocation().add(n.scale(0.35));
        Tasks.later(1, () -> blink(p, (ServerLevel) a.level(), out));
    }

    /** Treffer an einem Lebewesen: ein Stueck vor dem Ziel landen. */
    static void hitEntity(AbstractArrow a, LivingEntity v, ServerPlayer p) {
        if (!takeBlink(a)) return;
        Vec3 d = a.getDeltaMovement();
        Vec3 at = a.position();
        Vec3 back = d.lengthSqr() < 1e-4 ? p.getEyePosition().subtract(at).normalize() : d.normalize().scale(-1);
        ServerLevel l = (ServerLevel) a.level();
        Vec3 out = at.add(back.scale(0.8 + v.getBbWidth() * 0.5));
        if (!clear(l, at, out, p)) out = at;
        Vec3 target = out;
        Tasks.later(1, () -> blink(p, l, target));
    }

    private static void blink(ServerPlayer p, ServerLevel l, Vec3 out) {
        if (p.isRemoved() || !p.isAlive() || p.level() != l) return;
        Vec3 spot = safeSpot(p, l, out);
        if (spot == null) {
            Msg.actionbar(p, Msg.t("Dort ist kein Platz für dich.", ChatFormatting.RED));
            return;
        }
        if (!Combat.ready(p, "blink", 20 * EnchantConfig.I.blinkCooldownSeconds)) return;
        Procs.hit(p, Ench.BLINK_ARROW);
        Fx.helix(l, p.position(), 0.8, 2, ParticleTypes.PORTAL, 40, 0);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.6, 0.3, 0.1);
        p.stopRiding();
        p.teleportTo(l, spot.x, spot.y, spot.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0;
        Fx.helix(l, spot, 0.8, 2, ParticleTypes.REVERSE_PORTAL, 40, 0);
        l.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 1, spot.z, 40, 0.3, 0.6, 0.3, 0.4);
        l.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1f, 1.2f);
    }

    /**
     * Freier Platz fuer einen stehenden Spieler direkt am Einschlag. Vom
     * Einschlagpunkt muss freie Sicht auf den Platz sein, damit man nicht auf
     * die andere Seite einer Wand geraet.
     */
    static Vec3 safeSpot(ServerPlayer p, ServerLevel l, Vec3 out) {
        Vec3 mid = Vec3.atBottomCenterOf(BlockPos.containing(out));
        double[][] xz = {{out.x, out.z}, {mid.x, mid.z}};
        double[] dy = {-0.34, 0.01, -0.9, -1.4, -1.85, 0.5};
        for (double[] q : xz) {
            for (double y : dy) {
                Vec3 c = new Vec3(q[0], out.y + y, q[1]);
                if (fits(p, l, out, c)) return c;
            }
            Vec3 floor = new Vec3(q[0], mid.y + 0.01, q[1]);
            if (fits(p, l, out, floor)) return floor;
        }
        return null;
    }

    private static boolean fits(ServerPlayer p, ServerLevel l, Vec3 out, Vec3 c) {
        AABB box = p.getDimensions(Pose.STANDING).makeBoundingBox(c);
        if (!l.getWorldBorder().isWithinBounds(box) || !l.noCollision(p, box)) return false;
        if (l.getFluidState(BlockPos.containing(c)).is(FluidTags.LAVA) || l.getFluidState(BlockPos.containing(c.x, c.y - 0.5, c.z)).is(FluidTags.LAVA)) return false;
        return clear(l, out, c.add(0, p.getBbHeight() * 0.5, 0), p) && clear(l, out, c.add(0, 0.1, 0), p);
    }

    // ---------------------------------------------------------------- Heimkehrpfeil

    private static final String BACK = "fs_return";

    /** Steckt der Pfeil im Block, loest er sich und fliegt heim; der echte Pfeil ist dann schon weg, es gibt ihn nie doppelt. */
    static void comeBack(AbstractArrow a, ServerPlayer p, int lv) {
        if (a.entityTags().contains(BACK)) return;
        a.addTag(BACK);
        ServerLevel l = (ServerLevel) a.level();
        Tasks.later(6, () -> {
            if (a.isRemoved() || p.isRemoved() || !p.isAlive() || p.level() != l || a.distanceToSqr(p) > 60 * 60) return;
            ItemStack back = a.pickup == AbstractArrow.Pickup.ALLOWED ? a.getPickupItemStackOrigin().copyWithCount(1) : ItemStack.EMPTY;
            Vec3 start = a.position();
            a.discard();
            Procs.hit(p, Ench.RETURN_ARROW);
            Fx.snd(l, start, SoundEvents.TRIDENT_RETURN, 1f, 1.4f);
            Deko.D show = Deko.item(l, p, Ench.RETURN_ARROW, Items.ARROW, start, 0.9f, 66, d -> true);
            final Vec3[] pos = {start};
            final int[] t = {0};
            Set<UUID> seen = new HashSet<>();
            Tasks.repeat(1, 1, s -> {
                boolean here = !p.isRemoved() && p.isAlive() && p.level() == l;
                Vec3 to = here ? p.position().add(0, 1, 0).subtract(pos[0]) : Vec3.ZERO;
                double len = to.length();
                if (!here || len < 1.2 || ++t[0] > 60) {
                    if (show != null) show.end();
                    if (back.isEmpty()) return false;
                    if (here) Apply.give(p, back);
                    else l.addFreshEntity(new ItemEntity(l, pos[0].x, pos[0].y, pos[0].z, back));
                    return false;
                }
                pos[0] = pos[0].add(to.scale(Math.min(len, 0.5 + 0.05 * t[0]) / len));
                if (show != null) { show.to(pos[0]); show.turn(t[0] * 40); }
                Fx.at(l, ParticleTypes.ENCHANTED_HIT, pos[0], 2, 0.05, 0.02);
                for (LivingEntity e : Combat.around(l, pos[0], 2, p)) {
                    if (e.getBoundingBox().inflate(0.6).contains(pos[0]) && seen.add(e.getUUID())) {
                        Fx.snd(l, pos[0], SoundEvents.ARROW_HIT, 0.8f, 1.4f);
                        Combat.zap(l, p, e, 1 + 1.5f * lv);
                    }
                }
                return true;
            });
        });
    }

    // ---------------------------------------------------------------- Spiegelhaut

    /** Vom Mixin auf Entity.deflection: null = normal weiter. */
    public static ProjectileDeflection mirror(ServerPlayer p, Projectile pr) {
        if (!Cfg.I.enchants.enabled || pr.getOwner() == p || !p.isAlive() || p.isSpectator()) return null;
        boolean kind = pr instanceof AbstractArrow && !(pr instanceof ThrownTrident) || pr instanceof AbstractHurtingProjectile;
        if (!kind) return null;
        ServerLevel l = p.level();
        // Bollwerk: der gehobene Schildwall wirft Geschosse von vorne zurueck.
        int bw = p.isShiftKeyDown() ? Worn.lvl(p, Ench.BULWARK) : 0;
        boolean wall = bw > 0 && pr.position().subtract(p.position()).multiply(1, 0, 1).dot(Fx.flat(p)) > 0 && Combat.chance(p, 0.2 * bw);
        int lv = Worn.lvl(p, Ench.MIRROR);
        if (!wall && (lv <= 0 || !Combat.chance(p, 0.1 + 0.1 * lv))) return null;
        Procs.hit(p, wall ? Ench.BULWARK : Ench.MIRROR);
        Deko.D pane = Deko.item(l, p, wall ? Ench.BULWARK : Ench.MIRROR, wall ? Items.SHIELD : Items.GLASS_PANE, pr.position(), 0.9f, 10, d -> true);
        if (pane != null) pane.turn(-pr.getYRot());
        l.sendParticles(ParticleTypes.ENCHANTED_HIT, pr.getX(), pr.getY(), pr.getZ(), 15, 0.2, 0.2, 0.2, 0.2);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1f, 1.6f);
        Msg.actionbar(p, Msg.t("Zurückgeworfen!", ChatFormatting.GOLD, ChatFormatting.BOLD));
        // deflect() setzt danach wieder den alten Besitzer, deshalb erst spaeter uebernehmen.
        Tasks.later(1, () -> {
            if (pr.isRemoved() || p.isRemoved()) return;
            AbstractArrow.Pickup pick = pr instanceof AbstractArrow a ? a.pickup : null;
            pr.setOwner(p);
            if (pr instanceof AbstractArrow a) a.pickup = pick;
        });
        return (projectile, entity, r, power) -> {
            Vec3 v = projectile.getDeltaMovement();
            double speed = Math.max(1, v.length());
            Entity owner = projectile.getOwner();
            Vec3 d = owner != null && owner.level() == projectile.level()
                    ? owner.getBoundingBox().getCenter().subtract(projectile.position()) : v.scale(-1);
            if (d.lengthSqr() < 1e-4) d = p.getLookAngle();
            Vec3 nv = d.normalize().scale(speed);
            projectile.setDeltaMovement(nv);
            projectile.setYRot((float) Math.toDegrees(Math.atan2(nv.x, nv.z)));
            projectile.needsSync = true;
        };
    }

    // ---------------------------------------------------------------- Pfeile auf Mitspieler

    /**
     * Vom Mixin, bevor ein Pfeil eine Entity trifft: Heilpfeil und
     * Gefaehrtensprung wirken auf Mitspieler. true = Treffer ist erledigt, kein Schaden.
     */
    public static boolean ally(AbstractArrow a, net.minecraft.world.phys.EntityHitResult hit) {
        if (!(a.level() instanceof ServerLevel l) || !(a.getOwner() instanceof ServerPlayer p) || !(hit.getEntity() instanceof ServerPlayer q) || q == p || q.isSpectator()) return false;
        ItemStack w = a.getWeaponItem();
        if (w == null || w.isEmpty()) return false;
        Map<Ench, Integer> m = EData.held(w);
        int mend = m.getOrDefault(Ench.MEND_ARROW, 0), leap = m.getOrDefault(Ench.ALLY_LEAP, 0);
        if (mend == 0 && leap == 0) return false;
        if (mend > 0) {
            Procs.hit(p, Ench.MEND_ARROW);
            q.heal(2f + 2f * mend);
            Fx.at(l, ParticleTypes.HEART, Fx.head(q).add(0, 0.4, 0), 3 + mend, 0.4, 0.05);
            Fx.snd(l, q.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
        }
        if (leap > 0) {
            if (Combat.ready(p, "gefaehrtensprung", 200 - 60 * (leap - 1))) {
                Procs.hit(p, Ench.ALLY_LEAP);
                Vec3 from = p.position();
                Fx.at(l, ParticleTypes.REVERSE_PORTAL, from.add(0, 1, 0), 30, 0.3, 0.1);
                p.teleportTo(l, q.getX(), q.getY(), q.getZ(), Set.of(), p.getYRot(), p.getXRot(), true);
                p.fallDistance = 0;
                Fx.at(l, ParticleTypes.PORTAL, q.position().add(0, 1, 0), 40, 0.4, 0.2);
                Fx.snd(l, q.position(), SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.4f);
                Msg.actionbar(p, Msg.t("Gefährtensprung zu " + q.getGameProfile().name(), ChatFormatting.LIGHT_PURPLE));
            } else Msg.actionbar(p, Msg.t("Gefährtensprung lädt noch.", ChatFormatting.GRAY));
        }
        a.discard();
        return true;
    }
}
