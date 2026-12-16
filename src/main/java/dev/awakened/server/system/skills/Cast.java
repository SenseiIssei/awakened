package dev.awakened.server.system.skills;

import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Ein Einsatz einer Faehigkeit: wer, wo, welche Stufe. */
public final class Cast {
    public final ServerPlayer p;
    public final ServerLevel l;
    public final SkillDef s;
    public final int stage;

    Cast(ServerPlayer p, SkillDef s, int stage) {
        this.p = p;
        this.l = p.level();
        this.s = s;
        this.stage = Math.max(1, Math.min(SkillDef.MAX_STAGE, stage));
    }

    /** Noch gueltig: Spieler lebt und ist in derselben Welt. */
    public boolean ok() { return Kit.ok(p, l); }

    /** Grundschaden plus Wert-Anteil, skaliert mit Level und Stufe. */
    public double dmg(double base, String stat, double perPoint) { return dmg(p, stage, base, stat, perPoint); }

    public static double dmg(ServerPlayer p, int stage, double base, String stat, double perPoint) {
        PlayerData d = Store.get(p);
        return (base + d.stat(stat) * perPoint) * (1 + d.level * 0.015) * (1 + 0.12 * (stage - 1)) * SkillCfg.I.damageFactor;
    }

    /** Dauer in Ticks, 8 % laenger je Stufe. */
    public int dur(int ticks) { return (int) Math.round(ticks * (1 + 0.08 * (stage - 1))); }

    public Vec3 pos() { return p.position(); }
    public Vec3 eye() { return p.getEyePosition(); }
    public Vec3 look() { return p.getLookAngle().normalize(); }
    public RandomSource rnd() { return p.getRandom(); }

    /** Waagerechte Blickrichtung. */
    public Vec3 flat() {
        Vec3 v = p.getLookAngle().multiply(1, 0, 1);
        if (v.lengthSqr() < 1e-4) v = Vec3.directionFromRotation(0, p.getYRot());
        return v.normalize();
    }

    public void snd(SoundEvent s, float vol, float pitch) { snd(p.position(), s, vol, pitch); }
    public void snd(Holder<SoundEvent> s, float vol, float pitch) { snd(p.position(), s.value(), vol, pitch); }
    public void snd(Vec3 at, Holder<SoundEvent> s, float vol, float pitch) { snd(at, s.value(), vol, pitch); }
    public void snd(Vec3 at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }
}
