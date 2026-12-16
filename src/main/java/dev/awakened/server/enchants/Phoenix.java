package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Phoenix: laeuft in einer eigenen Phase vor allen anderen ALLOW_DEATH-Hoerern.
 * Rettet er, sieht weder die Instanz-Rettung noch das Totem den Tod (Fabric
 * fragt ALLOW_DEATH vor dem Totem), es wird also nie beides verbraucht.
 */
public final class Phoenix {
    private Phoenix() {}

    static final Identifier PHASE = Identifier.fromNamespaceAndPath(Awakened.ID, "phoenix");
    /** Bewusst nicht beim Ausloggen geleert, sonst waere die Abklingzeit umgehbar. */
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    static boolean allowDeath(LivingEntity e, DamageSource src, float amount) {
        if (!(e instanceof ServerPlayer p) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        try {
            if (!Combat.active() || Worn.lvl(p, Ench.PHOENIX) <= 0 || UNTIL.getOrDefault(p.getUUID(), 0L) > Tasks.tick) return true;
            UNTIL.put(p.getUUID(), Tasks.tick + 20L * EnchantConfig.I.phoenixCooldownSeconds);
            p.setHealth(Math.max(1, p.getMaxHealth() * 0.4f));
            p.clearFire();
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(MobEffects.WITHER);
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, true, true));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 2, false, true, true));
            p.fallDistance = 0;
            Procs.hit(p, Ench.PHOENIX);
            Msg.title(p, Msg.t("Phönix", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Du erhebst dich aus der Asche.", ChatFormatting.YELLOW), 2, 30, 10);
            Tasks.later(1, () -> nova(p));
            return false;
        } catch (Exception ex) {
            Awakened.LOG.error("Phoenix", ex);
            return true;
        }
    }

    /** Feuerwelle: nur Gegner brennen, keine Bloecke. */
    private static void nova(ServerPlayer p) {
        if (p.isRemoved() || !p.isAlive()) return;
        ServerLevel l = p.level();
        Vec3 c = p.position();
        for (int i = 1; i <= 5; i++) Effects.ring(l, c, i, ParticleTypes.FLAME, 14 + 6 * i);
        // Flammenfluegel: zwei Boegen aus dem Ruecken, dazu kreisende Federn.
        Vec3 back = Fx.flat(p).scale(-0.4), side = new Vec3(-Fx.flat(p).z, 0, Fx.flat(p).x);
        Fx.times(1, 4, 8, t -> {
            if (p.isRemoved() || p.level() != l) return;
            Vec3 b = p.position().add(back).add(0, 1.2, 0);
            for (int k = -1; k <= 1; k += 2) for (int i = 1; i <= 9; i++) {
                Vec3 q = b.add(side.scale(k * i * 0.25)).add(0, Math.sin(i * 0.35) * 1.3 - t * 0.04, 0);
                l.sendParticles(i % 3 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
            }
        });
        for (int i = 0; i < 3; i++) Deko.orbit(p, Ench.PHOENIX, new ItemStack(Items.FEATHER), i, 3, 1.2, 1.5, 0.2, 0.7f, 60, d -> true);
        l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 1, c.z, 40, 0.5, 0.8, 0.5, 0.4);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2f, 0.6f);
        for (LivingEntity e : Combat.around(l, c, 5, p)) {
            Combat.hurt(l, e, l.damageSources().explosion(null, p), 8, true);
            e.igniteForSeconds(5);
            Strikes.push(e, c, 0.9, 0.4);
        }
    }

    /** Fuer Tests und Befehle: Abklingzeit loeschen. */
    public static void reset(UUID id) {
        UNTIL.remove(id);
    }
}
