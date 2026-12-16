package dev.awakened.server.system;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.Combat;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Caster;
import dev.awakened.server.system.skills.Keys;
import dev.awakened.server.system.skills.Kit;
import dev.awakened.server.system.skills.SkillBook;
import dev.awakened.server.system.skills.SkillCfg;
import dev.awakened.server.system.skills.SkillDef;
import dev.awakened.server.system.skills.SkillKey;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

/**
 * Die sechs Grundfaehigkeiten und der gemeinsame Einstieg. Ausloesen mit
 * Schleichen + F (Mixin auf den Handwechsel) oder /skill <name>. Alles
 * Weitere (Pfade, Plaetze, Baum) liegt im Paket system.skills.
 */
public final class Skills {
    private Skills() {}

    public record Skill(String id, String name, Item icon, String[] desc, IntSupplier level, IntSupplier mana, IntSupplier cooldown,
                        boolean monarch, Predicate<ServerPlayer> run) {}

    public static final Map<String, Skill> ALL = new LinkedHashMap<>();

    private static SystemConfig.Skills c() { return SystemConfig.I.skills; }

    static {
        reg(new Skill("sprint", "Sprint", Items.FEATHER, new String[]{"Ein blitzschneller Satz nach vorn."},
                () -> c().dashLevel, () -> c().dashMana, () -> c().dashCooldown, false, Skills::dash));
        reg(new Skill("dolch", "Dolchwurf", Items.IRON_SWORD, new String[]{"Ein Wurfdolch durchbohrt alles", "in einer Linie vor dir."},
                () -> c().dolchLevel, () -> c().dolchMana, () -> c().dolchCooldown, false, Skills::dagger));
        reg(new Skill("mordlust", "Mordlust", Items.REDSTONE, new String[]{"Deine Mordlust lähmt Gegner", "in der Nähe: langsam und schwach."},
                () -> c().mordlustLevel, () -> c().mordlustMana, () -> c().mordlustCooldown, false, Skills::bloodlust));
        reg(new Skill("tarnung", "Tarnung", Items.INK_SAC, new String[]{"Du verschwindest. Monster verlieren", "dich aus den Augen. Angriffe beenden sie."},
                () -> c().tarnungLevel, () -> c().tarnungMana, () -> c().tarnungCooldown, false, Skills::stealth));
        reg(new Skill("herrscher", "Herrscherhand", Items.ENDER_EYE, new String[]{"Unsichtbare Hände heben Gegner", "vor dir an und schleudern sie fort."},
                () -> c().herrscherLevel, () -> c().herrscherMana, () -> c().herrscherCooldown, false, Skills::rulersHand));
        reg(new Skill("austausch", "Schattenaustausch", Items.ENDER_PEARL, new String[]{"Tausche den Platz mit einem", "deiner gerufenen Schatten."},
                () -> SystemConfig.I.quests.jobLevel, () -> c().austauschMana, () -> c().austauschCooldown, true, Skills::shadowExchange));
    }

    private static void reg(Skill s) { ALL.put(s.id, s); }

    public static boolean unlocked(ServerPlayer p, Skill s) {
        PlayerData d = Store.get(p);
        if (d.level < s.level.getAsInt()) return false;
        return !s.monarch || Quests.MONARCH.equals(d.job);
    }

    private static String key(Skill s) { return "skill:" + s.id; }

    public static long cooldownLeft(ServerPlayer p, Skill s) {
        Long until = Store.get(p).cooldowns.get(key(s));
        return until == null ? 0 : Math.max(0, until - Tasks.tick);
    }

    /** Schleichen + F. false = Platz 1 ist leer, die Taste bleibt Vanilla. */
    public static boolean trigger(ServerPlayer p) {
        dev.awakened.server.core.Hooks.act(p, "skill_key");
        if (Shadows.hasPending(p)) { Shadows.arise(p); return true; }
        if (SkillCfg.I.enabled) return Keys.press(p, SkillKey.F);
        use(p, SysData.get(p).skillOnF);
        return true;
    }

    public static void use(ServerPlayer p, String id) {
        if (!Store.get(p).awakened) { Msg.sys(p, "Du bist noch kein Spieler. Öffne /status."); return; }
        SkillDef def = SkillBook.get(id);
        if (def != null) { Caster.use(p, def); return; }
        Skill s = ALL.get(id);
        if (s == null) { Msg.sys(p, "Unbekannte Fähigkeit."); return; }
        if (p.isSpectator()) return;
        if (!unlocked(p, s)) {
            Msg.sys(p, Msg.t(s.name + " ist noch gesperrt ", ChatFormatting.RED).append(Msg.t(s.monarch ? "(Job Schattenmonarch)" : "(ab Level " + s.level.getAsInt() + ")", ChatFormatting.GRAY)));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.6f, 1.2f);
            return;
        }
        long cd = cooldownLeft(p, s);
        if (cd > 0) {
            Msg.actionbar(p, Msg.t(s.name + ": noch " + (cd + 19) / 20 + " s", ChatFormatting.RED));
            return;
        }
        PlayerData d = Store.get(p);
        if (d.mana + 1e-6 < s.mana.getAsInt()) {
            Msg.actionbar(p, Msg.t("Nicht genug Mana (" + (int) d.mana + "/" + s.mana.getAsInt() + ")", ChatFormatting.BLUE));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.4f);
            return;
        }
        boolean ok;
        try { ok = s.run.test(p); } catch (Exception e) {
            dev.awakened.server.Awakened.LOG.error("Faehigkeit " + s.id, e);
            ok = false;
        }
        if (!ok) return;
        d.mana -= s.mana.getAsInt();
        d.cooldowns.put(key(s), Tasks.tick + s.cooldown.getAsInt() * 20L);
    }

    public static List<MutableComponent> cooldownParts(ServerPlayer p) {
        List<MutableComponent> out = new ArrayList<>();
        for (Skill s : ALL.values()) {
            long cd = cooldownLeft(p, s);
            if (cd > 0) out.add(Msg.t(s.name + " ", ChatFormatting.GRAY).append(Msg.t((cd + 19) / 20 + "s", ChatFormatting.RED)));
        }
        out.addAll(Caster.parts(p));
        return out;
    }

    // ---------------- Hilfen ----------------

    /** Darf eine Faehigkeit dieses Wesen treffen? Keine Spieler, Helfer, Begleiter, zahmen Tiere, Dorfbewohner. */
    public static boolean valid(ServerPlayer p, Entity e) {
        return e instanceof Mob && Kit.valid(p, e);
    }

    /** Schaden, der weder als Nahkampf zaehlt noch Verzauberungen ausloest. */
    private static void hurt(ServerPlayer p, LivingEntity t, float dmg) {
        ServerLevel l = p.level();
        Vec3 vel = t.getDeltaMovement();
        Combat.hurtQuiet(l, t, l.damageSources().source(DamageTypes.PLAYER_ATTACK, null, p), dmg);
        // Ohne direkten Ausloeser waere der Rueckstoss zufaellig.
        if (t.isAlive()) { t.setDeltaMovement(vel); t.needsSync = true; }
    }

    private static void push(Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.needsSync = true;
        if (e instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    private static double power(ServerPlayer p) {
        PlayerData d = Store.get(p);
        return 1 + d.level * 0.02;
    }

    // ---------------- Faehigkeiten ----------------

    private static boolean dash(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) flat = Vec3.directionFromRotation(0, p.getYRot());
        flat = flat.normalize();
        double strength = 1.6 + Math.min(0.8, Store.get(p).agi * 0.008);
        // In Dungeons kurz und nur ueber durchgehendem Boden.
        if (!Kit.launch(p, new Vec3(flat.x * strength, 0.25 + Math.max(0, look.y) * 0.4, flat.z * strength))) return false;
        p.fallDistance = 0;
        ServerLevel l = p.level();
        sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8f, 1.6f);
        Effects.burst(l, p.position(), ParticleTypes.CLOUD, 12, 0.3, 0.05);
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            if (p.isRemoved()) return false;
            Effects.burst(p.level(), p.position().add(0, 0.5, 0), ParticleTypes.SWEEP_ATTACK, 1, 0.1, 0);
            Effects.burst(p.level(), p.position().add(0, 0.3, 0), ParticleTypes.CLOUD, 3, 0.2, 0.01);
            p.fallDistance = 0;
            return ++n[0] < 8;
        });
        return true;
    }

    private static boolean dagger(ServerPlayer p) {
        ServerLevel l = p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 dir = p.getLookAngle().normalize();
        PlayerData d = Store.get(p);
        float dmg = (float) ((5 + d.str * 0.15) * power(p));
        Set<Entity> hit = new HashSet<>();
        Vec3 end = eye;
        for (double s = 0.5; s <= 18; s += 0.5) {
            Vec3 q = eye.add(dir.scale(s));
            BlockPos bp = BlockPos.containing(q);
            if (!l.getBlockState(bp).getCollisionShape(l, bp).isEmpty()) break;
            end = q;
            for (Entity e : l.getEntities(p, new AABB(q, q).inflate(0.6), e -> valid(p, e))) {
                if (hit.add(e)) {
                    LivingEntity le = (LivingEntity) e;
                    hurt(p, le, dmg);
                    le.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
                    Effects.burst(l, le.position().add(0, le.getBbHeight() * 0.6, 0), ParticleTypes.DAMAGE_INDICATOR, 6, 0.3, 0.1);
                }
            }
        }
        Effects.line(l, eye.add(0, -0.2, 0), end, ParticleTypes.CRIT, 0.4);
        Effects.line(l, eye.add(0, -0.2, 0), end, Effects.dust(0xB0E0FF, 0.8f), 0.6);
        sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 1.3f);
        return true;
    }

    private static boolean bloodlust(ServerPlayer p) {
        ServerLevel l = p.level();
        double r = 10 + Math.min(6, Store.get(p).sense * 0.05);
        List<Mob> mobs = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(r), m -> valid(p, m) && m.distanceToSqr(p) < r * r);
        int dur = 120 + Math.min(100, Store.get(p).intel);
        for (Mob m : mobs) {
            m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, dur, 1));
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dur, 0));
            Effects.burst(l, m.position().add(0, m.getBbHeight() * 0.7, 0), Effects.dust(0xC00000, 1.4f), 14, 0.4, 0.02);
        }
        Vec3 c = p.position();
        for (int i = 1; i <= 4; i++) {
            int ring = i;
            Tasks.later(i * 2, () -> Effects.ring(l, c.add(0, 0.2, 0), ring * r / 4, Effects.dust(0xA00000, 1.6f), 18 * ring));
        }
        Effects.burst(l, c.add(0, 1, 0), Effects.dust(0x700000, 2f), 30, 0.6, 0.02);
        sound(p, SoundEvents.RAVAGER_ROAR, 1f, 0.6f);
        sound(p, SoundEvents.WARDEN_ROAR, 0.4f, 1.6f);
        Msg.actionbar(p, Msg.t("Mordlust: " + mobs.size() + " Gegner erstarren", ChatFormatting.DARK_RED));
        return true;
    }

    private static boolean stealth(ServerPlayer p) {
        int ticks = c().tarnungSeconds * 20;
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false));
        SysData.get(p).stealthUntil = Tasks.tick + ticks;
        clearAggro(p);
        Effects.burst(p.level(), p.position().add(0, 1, 0), ParticleTypes.LARGE_SMOKE, 30, 0.4, 0.02);
        Effects.burst(p.level(), p.position().add(0, 1, 0), ParticleTypes.SQUID_INK, 20, 0.4, 0.02);
        sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 0.7f);
        return true;
    }

    public static boolean stealthed(ServerPlayer p) {
        return SysData.get(p).stealthUntil > Tasks.tick;
    }

    /** Laeuft alle 5 Ticks, solange getarnt. */
    public static void clearAggro(ServerPlayer p) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.getTarget() == p)) m.setTarget(null);
    }

    public static void endStealth(ServerPlayer p) {
        SysData s = SysData.get(p);
        if (s.stealthUntil <= Tasks.tick) return;
        s.stealthUntil = 0;
        p.removeEffect(MobEffects.INVISIBILITY);
        Msg.actionbar(p, Msg.t("Tarnung aufgehoben", ChatFormatting.GRAY));
    }

    private static boolean rulersHand(ServerPlayer p) {
        ServerLevel l = p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle().normalize();
        List<Mob> mobs = new ArrayList<>(l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(10), m -> {
            if (!valid(p, m)) return false;
            Vec3 to = m.position().add(0, m.getBbHeight() / 2, 0).subtract(eye);
            return to.length() < 10 && to.normalize().dot(look) > 0.75;
        }));
        if (mobs.isEmpty()) {
            Msg.actionbar(p, Msg.t("Kein Ziel vor dir", ChatFormatting.GRAY));
            return false;
        }
        mobs.sort((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p)));
        if (mobs.size() > 6) mobs = mobs.subList(0, 6);
        List<Mob> targets = mobs;
        float dmg = (float) ((4 + Store.get(p).intel * 0.1) * power(p));
        for (Mob m : targets) {
            double kb = 1 - 0.7 * m.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            push(m, new Vec3(0, 0.75 * kb + 0.2, 0));
            Effects.line(l, eye.add(0, -0.3, 0), m.position().add(0, m.getBbHeight() / 2, 0), Effects.dust(0x4FA8FF, 0.9f), 0.5);
        }
        sound(p, SoundEvents.EVOKER_CAST_SPELL, 1f, 0.8f);
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            n[0]++;
            for (Mob m : targets) {
                if (!m.isAlive()) continue;
                Effects.burst(l, m.position().add(0, m.getBbHeight() / 2, 0), ParticleTypes.REVERSE_PORTAL, 4, 0.3, 0.02);
                if (n[0] < 12) {
                    // Schwebend festhalten.
                    Vec3 v = m.getDeltaMovement();
                    push(m, new Vec3(v.x * 0.5, Math.max(v.y, 0.02), v.z * 0.5));
                }
            }
            if (n[0] < 12) return true;
            Vec3 dir = p.isRemoved() ? look : p.getLookAngle().normalize();
            for (Mob m : targets) {
                if (!m.isAlive()) continue;
                double kb = 1 - 0.7 * m.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                push(m, new Vec3(dir.x * 2.2 * kb, 0.35 + dir.y * 0.8, dir.z * 2.2 * kb));
                hurt(p, m, dmg);
                Effects.burst(l, m.position(), ParticleTypes.EXPLOSION, 1, 0, 0);
            }
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1f, 0.6f);
            return false;
        });
        return true;
    }

    private static boolean shadowExchange(ServerPlayer p) {
        Mob m = Shadows.exchangeTarget(p);
        if (m == null) {
            Msg.actionbar(p, Msg.t("Kein gerufener Schatten in Reichweite", ChatFormatting.GRAY));
            return false;
        }
        ServerLevel l = p.level();
        Vec3 a = p.position(), b = m.position();
        if (Kit.inDungeon(p) && !Kit.canStepTo(p, b)) {
            Msg.actionbar(p, Msg.t("Das Gate lässt diesen Tausch nicht zu.", ChatFormatting.RED));
            return false;
        }
        Effects.burst(l, a.add(0, 1, 0), ParticleTypes.SQUID_INK, 40, 0.4, 0.05);
        Effects.burst(l, b.add(0, 1, 0), ParticleTypes.SQUID_INK, 40, 0.4, 0.05);
        p.teleportTo(l, b.x, b.y, b.z, Set.of(), p.getYRot(), p.getXRot(), false);
        p.fallDistance = 0;
        m.teleportTo(a.x, a.y, a.z);
        l.playSound(null, b.x, b.y, b.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 0.5f);
        l.playSound(null, a.x, a.y, a.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.5f);
        return true;
    }
}
