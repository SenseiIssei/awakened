package dev.awakened.server.pets;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Ein gerufenes Wesen: Bewegung, Blickrichtung, Einsammeln, Kampf. */
final class PetActor {
    private static final double LEASH = 26;

    final UUID owner;
    final PetData.Pet pet;
    PetBody body;
    boolean sounds = true;

    double x, y, z;
    private double lx, ly, lz, groundY;
    private float yaw, anchorYaw;
    private int age;
    private boolean moving;
    private int movingTicks;
    private boolean chasing = true;
    private int side = 1;

    private Entity loot;
    private int lootTicks;
    private int carryUntil;
    private final Map<UUID, Long> ignore = new HashMap<>();

    private LivingEntity target;
    private int nextAttack = 40;
    private int lookAtTargetUntil;
    private LivingEntity dashTo;
    private int dashUntil;
    private int nextSound;

    PetActor(ServerPlayer o, PetData.Pet pet) {
        this.owner = o.getUUID();
        this.pet = pet;
        place(o);
        yaw = anchorYaw = o.getYRot();
        nextSound = 200 + o.getRandom().nextInt(400);
    }

    private void place(ServerPlayer o) {
        Vec3 p = anchor(o, o.getYRot());
        x = lx = p.x; y = ly = groundY = p.y; z = lz = p.z;
    }

    void spawn(ServerPlayer o) {
        PetData d = PetData.get(o);
        place(o);
        body = new PetBody(o.level(), owner, pet, d.settings.nameTag, new Vec3(x, y, z), yaw);
    }

    void despawn(boolean poof) {
        PetBody b = body;
        body = null;
        loot = null;
        target = null;
        dashTo = null;
        if (b == null) return;
        if (poof && b.rootAlive()) Effects.burst(b.level, b.center(), ParticleTypes.POOF, 8, 0.2, 0.02);
        b.remove();
    }

    Vec3 muzzle() {
        double r = Math.toRadians(yaw);
        double f = body == null ? 0.4 : 6 * body.k;
        return new Vec3(x - Math.sin(r) * f, y + (body == null ? 0.5 : body.height() * 0.55), z + Math.cos(r) * f);
    }

    void dash(LivingEntity t, int ticks) { dashTo = t; dashUntil = age + ticks; }

    boolean ignored(Entity e) {
        Long u = ignore.get(e.getUUID());
        return u != null && u > Tasks.tick;
    }

    void ignore(Entity e, int ticks) {
        if (ignore.size() > 64) ignore.values().removeIf(u -> u <= Tasks.tick);
        if (ignore.size() > 256) ignore.clear();
        ignore.put(e.getUUID(), Tasks.tick + ticks);
    }

    void showCarry(ItemStack s) {
        if (body != null) body.carry(s);
        carryUntil = age + 30;
    }

    // ---------------------------------------------------------------- Takt

    void tick(ServerPlayer o) {
        PetData d = PetData.get(o);
        sounds = d.settings.sounds;
        if (body == null || body.level != o.level() || !body.rootAlive() || body.stage != pet.stage || body.hasLabel() != d.settings.nameTag
                || (age % 40 == 0 && !body.intact())) {
            despawn(false);
            spawn(o);
        }
        age++;
        double dist2 = o.distanceToSqr(x, y, z);
        if (dist2 > LEASH * LEASH) {
            // Zu weit weg (Teleport): neu erscheinen statt quer durch die Welt gleiten.
            loot = null;
            dashTo = null;
            despawn(false);
            spawn(o);
            Effects.burst(body.level, body.center(), ParticleTypes.POOF, 6, 0.2, 0.02);
        }
        boolean free = !o.isCreative();
        if (PetCfg.I.loot.enabled && d.settings.autoLoot && free) lootTick(o); else loot = null;
        if (PetCfg.I.fight.enabled && d.settings.fight) fightTick(o); else target = null;
        move(o);
        ambience(o);
        if (age > carryUntil && carryUntil > 0) { carryUntil = 0; body.carry(ItemStack.EMPTY); }
        if (age % 20 == 0) body.updateLabel(pet);
        body.animate(age, moving);
    }

    private void lootTick(ServerPlayer o) {
        if (loot == null) {
            if (age % 10 != 0 || (dashTo != null && age < dashUntil)) return;
            loot = PetLoot.find(o, this);
            lootTicks = 0;
            if (loot == null) return;
        }
        PetData d = PetData.get(o);
        boolean ok = loot instanceof ItemEntity it ? !d.settings.filter.equals("exp") && PetLoot.mayTake(o, it, d.settings.filter)
                : loot instanceof ExperienceOrb orb && PetLoot.mayTake(o, orb);
        double r = PetLoot.radius(pet) + 3;
        if (!ok || loot.distanceToSqr(o) > r * r) { loot = null; return; }
        if (++lootTicks > 70) { ignore(loot, 200); loot = null; return; }
        if (loot.distanceToSqr(x, y, z) < 1.2 * 1.2) {
            Entity was = loot;
            loot = null;
            PetLoot.collect(o, this);
            if (!was.isRemoved() && was instanceof ItemEntity) ignore(was, 100);
        }
    }

    private void fightTick(ServerPlayer o) {
        if (target != null && (age % 5 == 0) && !PetCombat.ok(o, target, PetCfg.I.fight.range)) target = null;
        if (age < nextAttack) return;
        if (age % 5 != 0) return;
        target = PetCombat.pick(o, age % 10 == 0);
        if (target == null) return;
        nextAttack = age + PetCombat.cooldown(pet);
        lookAtTargetUntil = age + 16;
        // Vor dem Angriff schon zum Ziel drehen.
        float want = yawTo(target.getX(), target.getZ());
        yaw = Mth.wrapDegrees(want);
        PetCombat.cast(this, o, target);
    }

    private float yawTo(double tx, double tz) { return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z)); }

    // ---------------------------------------------------------------- Bewegung

    private Vec3 anchor(ServerPlayer o, float yawDeg) {
        for (int i = 0; i < 2; i++) {
            Vec3 p = anchorAt(o, yawDeg, i == 0 ? side : -side);
            if (open(o.level(), p)) {
                if (i == 1) side = -side;
                return p;
            }
        }
        double r = Math.toRadians(yawDeg);
        return new Vec3(o.getX() + Math.sin(r) * 0.6, o.getY() + (pet.sp().flyer ? 1.2 : 0), o.getZ() - Math.cos(r) * 0.6);
    }

    private Vec3 anchorAt(ServerPlayer o, float yawDeg, int s) {
        double r = Math.toRadians(yawDeg);
        // Vorne = (-sin, cos), rechts = (-cos, -sin).
        double fx = -Math.sin(r), fz = Math.cos(r), rx = -Math.cos(r), rz = -Math.sin(r);
        boolean fly = pet.sp().flyer;
        double side = (fly ? 1.0 : 1.15) * s, back = fly ? 0.55 : 0.8;
        return new Vec3(o.getX() + rx * side - fx * back, o.getY() + (fly ? 1.05 : 0), o.getZ() + rz * side - fz * back);
    }

    private static boolean open(ServerLevel l, Vec3 p) {
        BlockPos b = BlockPos.containing(p.x, p.y + 0.6, p.z);
        return l.getBlockState(b).getCollisionShape(l, b).isEmpty();
    }

    /** Bodenhoehe nahe yRef oder yRef, wenn keiner in Reichweite ist. */
    private static double ground(ServerLevel l, double px, double pz, double yRef) {
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos(Mth.floor(px), Mth.floor(yRef + 1.01), Mth.floor(pz));
        for (int i = 0; i < 5; i++) {
            VoxelShape s = l.getBlockState(b).getCollisionShape(l, b);
            if (!s.isEmpty()) {
                double top = b.getY() + s.max(net.minecraft.core.Direction.Axis.Y);
                return top > yRef + 1.3 ? yRef : top;
            }
            if (!l.getFluidState(b).isEmpty()) return Math.min(yRef, b.getY() + 0.6);
            b.move(0, -1, 0);
        }
        return yRef;
    }

    private void move(ServerPlayer o) {
        boolean fly = pet.sp().flyer;
        anchorYaw = Mth.rotLerp(0.06f, anchorYaw, o.getYRot());
        Vec3 goal;
        double gain = 0.2, max = 0.55 + pet.tempo * 0.008;
        boolean direct = false;
        if (dashTo != null && age < dashUntil && dashTo.isAlive() && dashTo.level() == o.level() && dashTo.distanceToSqr(o) < 16 * 16) {
            goal = dashTo.position().add(0, dashTo.getBbHeight() * 0.4, 0);
            gain = 0.45; max = 1.6; direct = true;
        } else if (loot != null) {
            goal = loot.position().add(0, 0.1, 0);
            gain = 0.35; max += 0.15; direct = true;
        } else {
            dashTo = null;
            double hd2 = sq(o.getX() - x) + sq(o.getZ() - z);
            double dy = Math.abs(o.getY() - (fly ? y - 1.05 : y));
            if (!chasing && (hd2 > 2.6 * 2.6 || hd2 < 0.55 * 0.55 || dy > 1.6)) chasing = true;
            if (chasing) {
                goal = anchor(o, anchorYaw);
                if (sq(goal.x - x) + sq(goal.z - z) < 0.3 * 0.3 && dy < 1.0) chasing = false;
            } else goal = new Vec3(x, fly ? o.getY() + 1.05 : y, z);
            double far = Math.sqrt(o.distanceToSqr(x, y, z));
            if (far > 5) { max = Math.max(max, far * 0.25); gain = 0.25; }
        }
        double dx = goal.x - x, dy = goal.y - y, dz = goal.z - z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double step = Math.min(len * gain, max);
        if (len > 0.02) {
            x += dx / len * step;
            z += dz / len * step;
            if (fly || direct) y += dy / len * step;
        }
        if (direct) groundY = y;
        if (!fly && !direct) {
            boolean stepped = sq(x - lx) + sq(z - lz) > 1e-5 || age % 10 == 0;
            if (stepped || Math.abs(y - groundY) > 0.01) {
                if (stepped) groundY = ground(o.level(), x, z, Math.abs(o.getY() - y) > 2.5 ? o.getY() : Math.max(y, o.getY() - 1));
                y += (groundY - y) * 0.45;
                if (Math.abs(groundY - y) < 0.02) y = groundY;
            }
        }
        double hs = Math.sqrt(sq(x - lx) + sq(z - lz));
        if (hs > 0.02) movingTicks = 6; else if (movingTicks > 0) movingTicks--;
        moving = movingTicks > 0;

        // Blickrichtung.
        float want;
        if (target != null && age < lookAtTargetUntil && target.level() == o.level()) want = yawTo(target.getX(), target.getZ());
        else if (hs > 0.03) want = (float) Math.toDegrees(Math.atan2(-(x - lx), z - lz));
        else if ((age / 160) % 3 == 2) want = yawTo(o.getX(), o.getZ()); // ab und zu zum Besitzer schauen
        else want = anchorYaw;
        yaw = Mth.rotLerp(0.28f, yaw, want);

        lx = x; ly = y; lz = z;
        double by = y;
        if (fly) by += Math.sin(age * 0.11) * 0.07;
        else if (moving && hop()) by += Math.abs(Math.sin(age * 0.33)) * 0.16;
        if (age % 2 == 0 || hs > 0.02) body.moveTo(x, by, z);
        if (age % 2 == 0) body.face(yaw);
    }

    private boolean hop() {
        return switch (pet.sp()) { case MONDHASE, TALERHUPF, ASCHEPIEP, SPORLI -> true; default -> false; };
    }

    private static double sq(double v) { return v * v; }

    // ---------------------------------------------------------------- Stimmung

    private void ambience(ServerPlayer o) {
        if (pet.shiny && age % 12 == 0) {
            Vec3 c = body.center();
            body.level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 1, 0.3, 0.3, 0.3, 0.01);
        }
        if (pet.stage >= 3 && age % 24 == 0) {
            Vec3 c = body.center();
            body.level.sendParticles(Effects.dust(pet.sp().element.rgb, 0.8f), c.x, c.y, c.z, 2, 0.3, 0.25, 0.3, 0);
        }
        if (sounds && age >= nextSound) {
            nextSound = age + 500 + o.getRandom().nextInt(700);
            voice(0.35f);
        }
    }

    void voice(float vol) {
        if (body == null) return;
        Identifier id = Identifier.withDefaultNamespace(pet.sp().sound);
        if (!BuiltInRegistries.SOUND_EVENT.containsKey(id)) return;
        SoundEvent s = BuiltInRegistries.SOUND_EVENT.getValue(id);
        body.level.playSound(null, x, y, z, s, SoundSource.NEUTRAL, vol, pet.sp().pitch + (body.level.getRandom().nextFloat() - 0.5f) * 0.1f);
    }
}
