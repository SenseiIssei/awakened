package dev.awakened.server.dream;

import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Traumgesetz "Dein Schatten": ein Abbild des Spielers, das genau seinen Weg
 * nachgeht, 5 Sekunden hinterher. Holt es ihn ein, kostet das Klarheit und es
 * faengt hinten wieder an. Wer stehen bleibt oder im Kreis laeuft, wird eingeholt.
 * Der Weg ist ein Ring aus 100 Punkten, mehr Speicher braucht es nicht.
 */
final class Schatten extends Mannequin {
    static final int DELAY = 100;
    private final Vec3[] path = new Vec3[DELAY];
    private int head, filled;

    private Schatten(ServerLevel l) { super(l); }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public void die(DamageSource src) { discard(); }
    @Override public boolean hurtServer(ServerLevel l, DamageSource src, float amount) { return false; }

    static Schatten spawn(ServerLevel l, ServerPlayer p, long dream) {
        Schatten m = new Schatten(l);
        CompoundTag t = new CompoundTag();
        t.putBoolean("hide_description", true);
        m.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, l.registryAccess(), t));
        m.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
        m.setNoGravity(true);
        m.noPhysics = true;
        m.setCustomName(Msg.t("Dein Schatten", ChatFormatting.DARK_PURPLE));
        m.setCustomNameVisible(true);
        m.setInvisible(false);
        m.setGlowingTag(true);
        m.addTag("fs_deko");
        m.addTag("fs_traum");
        // Er beginnt dort, wo der Spieler jetzt steht, und folgt ab dann seinem Weg.
        m.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0f);
        l.addFreshEntity(m);
        l.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        return m;
    }

    /** Ein Takt; true = hat den Spieler eingeholt (dann von vorn). */
    boolean follow(ServerPlayer p) {
        path[head] = p.position();
        head = (head + 1) % DELAY;
        if (filled < DELAY) { filled++; return false; }
        Vec3 to = path[head];
        if (to == null) return false;
        Vec3 d = to.subtract(position());
        float yaw = d.horizontalDistanceSqr() > 1e-4 ? (float) (Math.toDegrees(Math.atan2(-d.x, d.z))) : getYRot();
        setPos(to.x, to.y, to.z);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        if (tickCount % 3 == 0 && level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.9, getZ(), 2, 0.2, 0.5, 0.2, 0.01);
        if (distanceToSqr(p) < 1.4 * 1.4) {
            // Von vorn: der Schatten verpufft und steigt dort wieder ein, wo der Spieler gerade ist
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 24, 0.3, 0.6, 0.3, 0.05);
            filled = 0;
            java.util.Arrays.fill(path, null);
            head = 0;
            return true;
        }
        return false;
    }

    // Fuer Tests
    int filled() { return filled; }
}
