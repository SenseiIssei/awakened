package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/**
 * Verteidigung: was beim Getroffenwerden passiert. protect() laeuft vor dem
 * Schaden (Splitter, Spiegelbild, Schuppen), hurt() danach, blocked() beim
 * Abfangen mit dem Schild. Zusammen halten Verzauberungen nie mehr als drei
 * Viertel eines Treffers ab.
 */
final class Aegis {
    private Aegis() {}

    /** Nachwachsende Splitter je Verzauberung (Stand in PState). */
    static int shardMax(Ench e, int lv) {
        return switch (e) {
            case ARMORED -> 1 + (lv + 1) / 2;
            case OBSIDIAN_SHIELD -> 3;
            case STORM_HEART -> 3 + lv;
            default -> 0;
        };
    }

    // ---------------------------------------------------------------- Vor dem Schaden

    static float protect(ServerLevel l, ServerPlayer vp, DamageSource src, float amount) {
        EnumMap<Ench, Integer> ar = Worn.of(vp);
        if (ar.isEmpty() || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || vp.isCreative() || vp.isSpectator()) return amount;
        PState s = PState.of(vp);
        float a = amount;
        boolean real = Combat.real(vp, l, src);
        LivingEntity att = src.getEntity() instanceof LivingEntity e && e != vp ? e : null;
        boolean melee = att != null && src.getDirectEntity() == att;

        if (src.is(DamageTypeTags.IS_FALL)) {
            int sl = ar.getOrDefault(Ench.SOFT_LANDING, 0);
            if (sl > 0) {
                float off = a * 0.25f * Math.min(3, sl);
                a -= off;
                if (real) {
                    s.store(Ench.SOFT_LANDING, Math.min(2 + 2 * sl, off));
                    s.t(Ench.SOFT_LANDING, Tasks.tick + 100);
                    Fx.ring(l, vp.position().add(0, 0.1, 0), 1, ParticleTypes.CHERRY_LEAVES, 16);
                    Fx.snd(l, vp.position(), SoundEvents.WOOL_FALL, 1f, 1.2f);
                }
            }
            int tl = ar.getOrDefault(Ench.THUNDER_LANDING, 0);
            if (tl > 0 && real && vp.isShiftKeyDown()) {
                thunderLanding(l, vp, tl, Math.min(8, amount * 0.6f));
                a *= 0.5f;
            }
            return a; // Fall: keine Splitter verbrauchen
        }

        int bw = ar.getOrDefault(Ench.BULWARK, 0);
        if (bw > 0 && vp.isShiftKeyDown() && att != null) {
            float off = a * 0.08f * bw;
            a -= off;
            if (real) {
                Procs.hit(vp, Ench.BULWARK);
                s.store(Ench.BULWARK, Math.min(10, s.stored(Ench.BULWARK) + off));
                Fx.snd(l, vp.position(), SoundEvents.SHIELD_BLOCK, 0.6f, 0.7f);
            }
        }

        int ds = ar.getOrDefault(Ench.DRAGON_SKIN, 0);
        if (ds > 0 && elemental(src)) {
            float b = Math.max(a * 0.25f, a - ds);
            if (real && a - b > 0) {
                s.store(Ench.DRAGON_SKIN, Math.min(3 + 2 * ds, s.stored(Ench.DRAGON_SKIN) + a - b));
                Fx.at(l, Fx.item(Items.TURTLE_SCUTE), vp.position().add(0, 1, 0), 6, 0.4, 0.05);
                Fx.snd(l, vp.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.4f, 1.6f);
            }
            a = b;
        }

        int rc = ar.getOrDefault(Ench.RUNE_CIRCLE, 0);
        if (rc > 0 && Auras.circle(s)) a *= 1 - 0.06f * rc;
        if (s.until(Ench.TITAN)) a *= 0.85f;

        if (att != null) {
            int tk = ar.getOrDefault(Ench.TANK, 0);
            if (tk > 0 && (a >= 6 || att.getMainHandItem().is(ItemTags.AXES))) {
                a *= 1 - 0.06f * tk;
                if (real) plates(l, vp, s, tk);
            }
            if (real) a = shards(l, vp, s, ar, a, melee);
            if (real) a = mirrorImage(l, vp, att, ar, a, melee);
            if (real) a = halo(l, vp, s, ar, a);
        }
        return Math.max(a, amount * 0.25f);
    }

    private static boolean elemental(DamageSource s) {
        return s.is(DamageTypeTags.IS_FIRE) || s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypeTags.IS_LIGHTNING)
                || s.is(DamageTypes.MAGIC) || s.is(DamageTypes.INDIRECT_MAGIC) || s.is(DamageTypes.DRAGON_BREATH)
                || s.is(DamageTypes.WITHER) || s.is(DamageTypes.SONIC_BOOM);
    }

    /** Ein Splitter faengt je Treffer hoechstens die Haelfte, gedeckelt. Obsidian zuerst. */
    private static float shards(ServerLevel l, ServerPlayer vp, PState s, EnumMap<Ench, Integer> ar, float a, boolean melee) {
        if (ar.containsKey(Ench.OBSIDIAN_SHIELD) && s.get(Ench.OBSIDIAN_SHIELD) > 0 && a >= 2) {
            s.set(Ench.OBSIDIAN_SHIELD, s.get(Ench.OBSIDIAN_SHIELD) - 1);
            Procs.hit(vp, Ench.OBSIDIAN_SHIELD);
            Fx.at(l, Fx.crack(Blocks.OBSIDIAN), vp.position().add(0, 1.2, 0), 20, 0.5, 0.1);
            Fx.snd(l, vp.position(), SoundEvents.GLASS_BREAK, 0.8f, 0.6f);
            return a - Math.min(a * 0.5f, 5);
        }
        int lv = ar.getOrDefault(Ench.ARMORED, 0);
        if (lv > 0 && melee && a >= 1 && s.get(Ench.ARMORED) > 0) {
            s.set(Ench.ARMORED, s.get(Ench.ARMORED) - 1);
            s.t(Ench.ARMORED, Tasks.tick + 160);
            Procs.hit(vp, Ench.ARMORED);
            Fx.at(l, Fx.item(Items.IRON_INGOT), vp.position().add(0, 1.2, 0), 14, 0.5, 0.12);
            Fx.snd(l, vp.position(), SoundEvents.ANVIL_HIT, 0.5f, 1.6f);
            return a - Math.min(a * 0.5f, 2 + lv);
        }
        return a;
    }

    /** Spiegelpanzer: Abbild vor dem Spieler zerspringt und wirft einen Teil zurueck. */
    private static float mirrorImage(ServerLevel l, ServerPlayer vp, LivingEntity att, EnumMap<Ench, Integer> ar, float a, boolean melee) {
        int lv = ar.getOrDefault(Ench.MIRROR_ARMOR, 0);
        if (lv <= 0 || !melee || a < 2 || !Combat.ready(vp, "mirrorimage", 20 * (18 - 3 * Math.min(3, lv)))) return a;
        Procs.hit(vp, Ench.MIRROR_ARMOR);
        float caught = Math.min(a, 5 + 2 * lv);
        Vec3 c = vp.position().add(Fx.flat(vp).scale(0.9)).add(0, 1, 0);
        Deko.D img = Deko.item(l, vp, Ench.MIRROR_ARMOR, vp.getItemBySlot(EquipmentSlot.CHEST).copy(), c, 1.2f, 8, false, d -> true);
        if (img != null) img.turn(-vp.getYRot());
        Fx.at(l, Fx.crack(Blocks.GLASS), c, 30, 0.4, 0.1);
        Fx.at(l, ParticleTypes.ENCHANTED_HIT, c, 20, 0.4, 0.2);
        Fx.snd(l, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 1.4f);
        Msg.actionbar(vp, Msg.t("Spiegelbild!", ChatFormatting.GOLD, ChatFormatting.BOLD));
        Tasks.later(1, () -> {
            Effects.line(l, c, Fx.mid(att), ParticleTypes.ENCHANTED_HIT, 0.25);
            if (Combat.foe(vp, att)) Combat.hurt(l, att, Combat.thorns(l, vp), caught * 0.6f, true);
        });
        return a - caught;
    }

    /** Heiligenschein: schluckt einen schweren Treffer und heilt Freunde daneben. */
    private static float halo(ServerLevel l, ServerPlayer vp, PState s, EnumMap<Ench, Integer> ar, float a) {
        int lv = ar.getOrDefault(Ench.GODLY_OVERLOAD, 0);
        if (lv <= 0 || a < 6 || s.until(Ench.GODLY_OVERLOAD)) return a;
        s.t(Ench.GODLY_OVERLOAD, Tasks.tick + 600);
        Procs.hit(vp, Ench.GODLY_OVERLOAD);
        Vec3 c = vp.position();
        for (int i = 1; i <= 3; i++) Fx.ring(l, c.add(0, 2.1, 0), 0.4 * i, Fx.dust(0xFFE070, 1.2f), 16 * i);
        Fx.snd(l, c, SoundEvents.TOTEM_USE, 0.4f, 1.8f);
        Tasks.later(1, () -> {
            Fx.ring(l, c.add(0, 1, 0), 4, ParticleTypes.END_ROD, 50);
            for (ServerPlayer q : l.getPlayers(x -> x != vp && x.isAlive() && x.distanceToSqr(c) < 25)) Orbs.heal(q, 2);
            for (LivingEntity e : Combat.around(l, c, 4, vp)) Strikes.push(e, c, 0.6, 0.2);
        });
        return a - Math.min(a * 0.5f, 2 + 2 * lv);
    }

    private static void plates(ServerLevel l, ServerPlayer vp, PState s, int lv) {
        Fx.at(l, Fx.crack(Blocks.NETHERITE_BLOCK), vp.position().add(0, 1, 0), 12, 0.4, 0);
        Fx.snd(l, vp.position(), SoundEvents.ARMOR_EQUIP_NETHERITE, 1f, 0.6f);
        if (!s.charged(Ench.TANK, 3)) return;
        Procs.hit(vp, Ench.TANK);
        Tasks.later(2, () -> {
            if (vp.isRemoved() || vp.level() != l) return;
            Vec3 c = vp.position();
            Fx.ring(l, c.add(0, 0.2, 0), 1.5, Fx.pillarDust(Blocks.STONE), 24);
            Fx.ring(l, c.add(0, 0.2, 0), 3, Fx.pillarDust(Blocks.STONE), 36);
            Fx.snd(l, c, SoundEvents.MACE_SMASH_GROUND, 1f, 0.7f);
            for (LivingEntity e : Combat.around(l, c, 3.2, vp)) {
                Combat.zap(l, vp, e, 1 + 1.2f * lv);
                Strikes.push(e, c, 0.4, 0.35);
            }
        });
    }

    private static void thunderLanding(ServerLevel l, ServerPlayer vp, int lv, float force) {
        Procs.hit(vp, Ench.THUNDER_LANDING);
        Tasks.later(1, () -> {
            if (vp.isRemoved() || vp.level() != l) return;
            Vec3 c = vp.position();
            double r = 2.5 + 0.7 * lv;
            for (int i = 1; i <= 3; i++) Fx.ring(l, c.add(0, 0.15, 0), r * i / 3, i == 3 ? ParticleTypes.ELECTRIC_SPARK : Fx.pillarDust(Blocks.STONE), 14 + 8 * i);
            for (int i = 0; i < 5; i++) {
                double w = Math.PI * 2 * i / 5;
                Fx.arc(l, c.add(0, 0.3, 0), c.add(Math.cos(w) * r, 0.2, Math.sin(w) * r), 0xFFF2A0);
            }
            Fx.snd(l, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 1f, 1f);
            Fx.snd(l, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.8f, 1f);
            for (LivingEntity e : Combat.around(l, c, r, vp)) {
                Combat.zap(l, vp, e, 1 + lv + force);
                Strikes.push(e, c, 0.4, 0.45);
            }
        });
    }

    // ---------------------------------------------------------------- Abbrechen

    /** false = Schaden ganz abbrechen. */
    static boolean allow(ServerPlayer vp, DamageSource src, float amount) {
        EnumMap<Ench, Integer> ar = Worn.of(vp);
        if (ar.isEmpty() || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        ServerLevel l = vp.level();
        if (src.is(DamageTypeTags.IS_FIRE) && ar.containsKey(Ench.OBSIDIAN_SHIELD)) {
            forge(l, vp, amount);
            return false;
        }
        if (!(src.getEntity() instanceof LivingEntity att) || att == vp || vp.damageCooldownTime > 10) return true;
        int d = ar.getOrDefault(Ench.DODGE, 0);
        if (d > 0 && Combat.free(vp, "dodge") && Combat.chance(vp, 0.03 * d)) {
            Combat.ready(vp, "dodge", 20);
            dodge(l, vp, att);
            return false;
        }
        return true;
    }

    /** Obsidianschild: geschlucktes Feuer wird alle vier Punkte zu einem Splitter. */
    private static void forge(ServerLevel l, ServerPlayer vp, float amount) {
        if (!Combat.ready(vp, "forge", 10)) return;
        PState s = PState.of(vp);
        Fx.at(l, ParticleTypes.DRIPPING_OBSIDIAN_TEAR, vp.position().add(0, 1, 0), 6, 0.4, 0);
        Fx.at(l, ParticleTypes.SMOKE, vp.position().add(0, 1, 0), 4, 0.3, 0.01);
        float f = s.stored(Ench.OBSIDIAN_SHIELD) + amount;
        if (f < 4) { s.store(Ench.OBSIDIAN_SHIELD, f); return; }
        s.store(Ench.OBSIDIAN_SHIELD, 0);
        if (s.get(Ench.OBSIDIAN_SHIELD) >= 3) return;
        s.set(Ench.OBSIDIAN_SHIELD, s.get(Ench.OBSIDIAN_SHIELD) + 1);
        Fx.snd(l, vp.position(), SoundEvents.LAVA_EXTINGUISH, 0.7f, 0.7f);
    }

    /** Raketenflucht: hoch in die Luft, Gegner weg vom Leib, dann langsam herab. */
    private static void rocket(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.ROCKET_ESCAPE);
        Msg.title(vp, Msg.t("Raketenflucht", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Weg hier!", ChatFormatting.GRAY), 2, 25, 8);
        Fx.snd(l, vp.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2f, 0.9f);
        Fx.at(l, ParticleTypes.EXPLOSION, vp.position(), 1, 0, 0);
        Vec3 v = vp.getDeltaMovement();
        vp.setDeltaMovement(v.x * 0.3, 0, v.z * 0.3);
        Strikes.move(vp, new Vec3(0, 1.4 + 0.25 * lv, 0));
        int[] n = {0};
        Tasks.repeat(1, 1, s -> {
            if (vp.isRemoved() || vp.level() != l || n[0]++ > 14) return false;
            Fx.at(l, ParticleTypes.FIREWORK, vp.position(), 4, 0.15, 0.05);
            Fx.at(l, ParticleTypes.FLAME, vp.position(), 2, 0.1, 0.02);
            return true;
        });
        Tasks.later(10, () -> {
            if (vp.isRemoved() || !vp.isAlive()) return;
            vp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 20 * (5 + 2 * lv), 0, false, true));
            vp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * (2 + lv), 1, false, true));
            Fx.snd(l, vp.position(), SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 1.2f);
        });
    }

    private static void dodge(ServerLevel l, ServerPlayer vp, LivingEntity att) {
        Procs.hit(vp, Ench.DODGE);
        Vec3 c = vp.position();
        // Trugbild an der alten Stelle.
        for (double y = 0.2; y < 1.9; y += 0.3) Fx.at(l, Fx.dust(0xBFE8FF, 1.3f), c.add(0, y, 0), 6, 0.2, 0);
        Deko.item(l, vp, Ench.DODGE, vp.getMainHandItem().isEmpty() ? new ItemStack(Items.FEATHER) : vp.getMainHandItem().copy(), c.add(0, 1.2, 0), 0.8f, 10, false, d -> true);
        Fx.snd(l, c, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 1.4f);
        Msg.actionbar(vp, Msg.t("Ausgewichen!", ChatFormatting.AQUA, ChatFormatting.BOLD));
        if (att instanceof ServerPlayer ap) Msg.actionbar(ap, Msg.t(vp.getGameProfile().name() + " ist ausgewichen.", ChatFormatting.GRAY));
        Vec3 to = att.position().subtract(c).multiply(1, 0, 1);
        Vec3 n = to.lengthSqr() < 1e-4 ? Fx.flat(vp) : to.normalize();
        double side = vp.getRandom().nextBoolean() ? 1 : -1;
        Tasks.later(1, () -> {
            if (vp.isRemoved() || !vp.isAlive() || vp.level() != l) return;
            if (vp.onGround() && !vp.isPassenger()) Strikes.move(vp, new Vec3(-n.z * side * 0.55, 0.08, n.x * side * 0.55));
            Fx.at(l, ParticleTypes.CLOUD, c.add(0, 1, 0), 14, 0.4, 0.05);
            if (att.isAlive() && att.distanceToSqr(c) < 16) Hold.bind(vp, att, Hold.Style.DAZE, 15, null);
        });
    }

    // ---------------------------------------------------------------- Nach dem Schaden

    static void hurt(ServerLevel l, ServerPlayer vp, LivingEntity a, float taken, boolean melee) {
        EnumMap<Ench, Integer> m = Worn.of(vp);
        PState s = PState.of(vp);
        if (s.gear > 0) s.gear = 0;
        if (m.isEmpty()) return;
        boolean foe = Combat.foe(vp, a);
        if (foe && m.containsKey(Ench.SOUL_SIPHON)) soulFlame(l, vp, a, s);
        for (var en : m.entrySet()) {
            try { hurt(l, vp, a, taken, melee, foe, en.getKey(), en.getValue(), s); } catch (Exception e) {
                Awakened.LOG.error("Verzauberung " + en.getKey().id, e);
            }
        }
    }

    private static void hurt(ServerLevel l, ServerPlayer vp, LivingEntity a, float taken, boolean melee, boolean foe, Ench e, int lv, PState s) {
        float frac = vp.getHealth() / Math.max(1f, vp.getMaxHealth());
        Vec3 c = vp.position();
        switch (e) {
            case MOLTEN -> { if (melee && foe && Combat.chance(vp, 0.08 * lv)) molten(l, vp, a, lv); }
            case FROZEN -> {
                if (melee && foe && Combat.chance(vp, 0.08 * lv) && Hold.bind(vp, a, Hold.Style.ICE, 12 + 6 * lv,
                        h -> Fx.at(l, Fx.crack(Blocks.BLUE_ICE), Fx.mid(a), 30, 0.4, 0.1)) > 0) {
                    Procs.hit(vp, e);
                    for (int i = 0; i < 2; i++) {
                        int k = i;
                        Deko.D d = Deko.item(l, vp, e, Items.BLUE_ICE, a.position().add(0, 0.4 + 0.8 * k, 0), 0.9f, 60, x -> Hold.held(a));
                        if (d != null) d.shape(0.9f, 40 * k, 10, 0, 0);
                    }
                }
            }
            case HOLY_SHIELD -> { if (Combat.chance(vp, 0.05 * lv) && Combat.ready(vp, "dome", 80)) dome(l, vp, lv); }
            case THORN_CROWN -> { if (melee && foe && Combat.chance(vp, 0.1 * lv)) crown(l, vp, a, taken * (0.15f + 0.05f * lv), s); }
            case GUARDIANS -> {
                if (foe && Combat.chance(vp, 0.04 * lv) && Combat.ready(vp, "guardian", 20 * EnchantConfig.I.guardianCooldownSeconds)) Tasks.later(1, () -> Summons.golem(l, vp, a, lv));
            }
            case REVENGE -> {
                if (vp.isAlive() && frac <= 0.3f && Combat.ready(vp, "revenge", 20 * EnchantConfig.I.revengeCooldownSeconds)) {
                    Procs.hit(vp, e);
                    Msg.title(vp, Msg.t("Rache", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Deine Rüstung explodiert.", ChatFormatting.GRAY), 2, 25, 8);
                    Tasks.later(1, () -> {
                        Combat.boom(l, c, 4, 4 + 2f * lv, vp);
                        if (foe) Melee.skull(l, vp, a, 2 + 1.5f * lv, Ench.REVENGE, Items.WITHER_SKELETON_SKULL);
                    });
                }
            }
            case ROCKET_ESCAPE -> {
                if (vp.isAlive() && frac <= 0.25f && !dev.awakened.server.dungeon.Dungeons.jumpArea(vp)
                        && Combat.ready(vp, "rocket", 20 * (70 - 15 * lv))) rocket(l, vp, lv);
            }
            case TIME_WARP -> {
                if (vp.isAlive() && frac <= 0.35f && Combat.ready(vp, "timewarp", 20 * EnchantConfig.I.timeWarpCooldownSeconds)) timeWarp(l, vp, lv);
            }
            case STEADY -> {
                if (!melee || !foe || s.still < 30) return;
                Procs.hit(vp, e);
                Tasks.later(1, () -> {
                    Effects.line(l, c.add(0, 0.1, 0), a.position().add(0, 0.1, 0), Fx.crack(Blocks.STONE), 0.25);
                    Fx.snd(l, c, SoundEvents.STONE_HIT, 1.2f, 0.5f);
                    Strikes.push(a, c, 0.35 * lv, 0.2);
                });
            }
            case OVERLOAD -> {
                if (!foe || s.get(e) < 1) return;
                s.set(e, 0);
                Procs.hit(vp, e);
                Tasks.later(1, () -> {
                    Fx.arc(l, c.add(0, 1, 0), Fx.mid(a), 0xFF7A7A);
                    Fx.snd(l, c, SoundEvents.TRIDENT_THUNDER, 0.3f, 1.6f);
                    Combat.zap(l, vp, a, 1.5f + lv);
                });
            }
            case STARFALL -> { if (foe && Combat.chance(vp, 0.1 * lv) && Combat.ready(vp, "starfall", 200)) starfall(l, vp, lv); }
            case LIGHT_WOLF -> { if (foe && Combat.chance(vp, 0.06 * lv) && Combat.ready(vp, "wolf", 900)) Tasks.later(1, () -> Summons.wolf(l, vp, a, lv)); }
            case PHANTOM_COPY -> { if (foe && Combat.chance(vp, 0.06 * lv) && Combat.ready(vp, "phantom", 300)) phantom(l, vp, lv); }
            case STORM_HEART -> {
                if (!foe) return;
                int n = s.get(e);
                if (n < shardMax(e, lv)) s.set(e, n + 1);
                Fx.at(l, ParticleTypes.ELECTRIC_SPARK, c.add(0, 1.2, 0), 8, 0.4, 0.2);
                Fx.snd(l, c, SoundEvents.BREEZE_CHARGE, 0.5f, 1f + 0.1f * n);
            }
            case ECLIPSE -> { if (vp.isAlive() && frac <= 0.4f && Combat.ready(vp, "eclipse", 1200)) eclipse(l, vp, lv); }
            case BERSERK -> {
                if (frac > 0.3f || !vp.isAlive() || !Combat.ready(vp, "roar", 400)) return;
                Procs.hit(vp, e);
                Tasks.later(1, () -> {
                    for (int i = 1; i <= 3; i++) Fx.ring(l, c.add(0, 1, 0), i * 1.2, Fx.dust(0xD01010, 1.6f), 16 + 8 * i);
                    Fx.snd(l, c, SoundEvents.RAVAGER_ROAR, 1f, 0.9f);
                    for (LivingEntity q : Combat.around(l, c, 4, vp)) {
                        Combat.zap(l, vp, q, 1 + lv);
                        Strikes.push(q, c, 0.8, 0.3);
                    }
                });
            }
            case TITAN -> { if (taken >= 5 && vp.isAlive() && Combat.ready(vp, "titan", 900)) Auras.titan(vp, lv); }
            default -> {}
        }
    }

    /** Ueberschuessige Seele springt den Angreifer an. */
    private static void soulFlame(ServerLevel l, ServerPlayer vp, LivingEntity a, PState s) {
        int n = s.get(Ench.SOUL_SIPHON);
        if (n <= 0) return;
        s.set(Ench.SOUL_SIPHON, n - 1);
        Tasks.later(1, () -> {
            Effects.line(l, vp.position().add(0, 1.6, 0), Fx.mid(a), ParticleTypes.SOUL_FIRE_FLAME, 0.2);
            Fx.snd(l, a.position(), SoundEvents.SOUL_ESCAPE, 1.2f, 1.2f);
            Combat.zap(l, vp, a, 3);
        });
    }

    private static void molten(ServerLevel l, ServerPlayer vp, LivingEntity a, int lv) {
        Procs.hit(vp, Ench.MOLTEN);
        Vec3 c = vp.position().add(0, 1, 0), dir = Fx.mid(a).subtract(c).normalize();
        a.igniteForSeconds(1 + lv);
        Tasks.later(1, () -> {
            for (int i = 1; i <= 6; i++) Fx.at(l, ParticleTypes.LAVA, c.add(dir.scale(i * 0.4)), 3, 0.05 * i, 0);
            Fx.at(l, ParticleTypes.FLAME, Fx.mid(a), 15, 0.3, 0.03);
            Fx.snd(l, c, SoundEvents.LAVA_POP, 1.4f, 0.8f);
            Dots.fire(l, vp, Ench.MOLTEN, a.position(), 1.5, 50, 0.4f + 0.2f * lv);
        });
    }

    private static void dome(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.HOLY_SHIELD);
        Vec3 c = vp.position();
        Fx.snd(l, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
        Fx.times(1, 10, 4, i -> {
            Fx.sphere(l, c.add(0, 0.8, 0), 3, i % 2 == 0 ? ParticleTypes.END_ROD : Fx.dust(0xFFF0A0, 1f), 50);
            if (i % 2 != 0) return;
            float heal = 0.5f + 0.5f * lv;
            for (ServerPlayer q : l.getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(c) < 9.5)) Orbs.heal(q, heal);
        });
    }

    private static void crown(ServerLevel l, ServerPlayer vp, LivingEntity a, float dmg, PState s) {
        Procs.hit(vp, Ench.THORN_CROWN);
        float sum = s.stored(Ench.THORN_CROWN) + dmg;
        boolean burst = s.charged(Ench.THORN_CROWN, 3);
        s.store(Ench.THORN_CROWN, burst ? 0 : sum);
        Tasks.later(1, () -> {
            Fx.ring(l, vp.position().add(0, 2, 0), 0.5, Fx.dust(0x3F7A20, 1f), 14);
            Effects.line(l, vp.position().add(0, 1.4, 0), Fx.mid(a), ParticleTypes.CRIT, 0.3);
            Fx.snd(l, a.position(), SoundEvents.THORNS_HIT, 0.8f, 1.2f);
            Combat.hurt(l, a, Combat.thorns(l, vp), dmg, false);
            if (!burst || vp.isRemoved()) return;
            Vec3 c = vp.position().add(0, 1, 0);
            for (int i = 0; i < 12; i++) {
                double w = Math.PI * 2 * i / 12;
                Effects.line(l, c, c.add(Math.cos(w) * 3.2, 0.2, Math.sin(w) * 3.2), Fx.dust(0x5FA030, 1.1f), 0.35);
            }
            Fx.snd(l, c, SoundEvents.SWEET_BERRY_BUSH_BREAK, 1.4f, 0.7f);
            for (LivingEntity e : Combat.around(l, c, 3.6, vp)) Combat.zap(l, vp, e, Math.min(12, sum));
        });
    }

    private static void timeWarp(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.TIME_WARP);
        Vec3 c = vp.position();
        Fx.snd(l, c, SoundEvents.BELL_RESONATE, 1.2f, 0.6f);
        Msg.actionbar(vp, Msg.t("Zeitriss!", ChatFormatting.GOLD, ChatFormatting.BOLD));
        Fx.times(1, 5, 4, i -> {
            Fx.ring(l, c.add(0, 0.3, 0), 2 + 2 * i, Fx.dust(0xFFE08A, 1.2f), 30 + 8 * i);
            Fx.ring(l, c.add(0, 0.5, 0), 2 + 2 * i, ParticleTypes.REVERSE_PORTAL, 20);
        });
        Tasks.later(1, () -> {
            for (LivingEntity e : Combat.around(l, c, 8, vp)) Hold.timeStop(vp, e, 20 + 10 * lv, 1);
        });
    }

    private static void starfall(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.STARFALL);
        List<LivingEntity> near = Combat.around(l, vp.position(), 8, vp);
        for (int i = 0; i < 1 + lv && !near.isEmpty(); i++) {
            LivingEntity t = near.get(vp.getRandom().nextInt(near.size()));
            Vec3 from = t.position().add(vp.getRandom().nextGaussian(), 9, vp.getRandom().nextGaussian());
            Deko.D d = Deko.item(l, vp, Ench.STARFALL, Items.NETHER_STAR, from, 0.8f, 24 + 5 * i, x -> true);
            Fx.snd(l, from, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.2f);
            Fx.times(4 + 5 * i, 1, 8, k -> {
                Vec3 q = from.lerp(Fx.mid(t), (k + 1) / 8.0);
                if (d != null) { d.to(q); d.turn(k * 40); }
                Fx.at(l, ParticleTypes.FIREWORK, q, 3, 0.08, 0.02);
                Fx.at(l, Fx.dust(0xFFF6C0, 1f), q, 3, 0.1, 0);
                if (k < 7) return;
                if (d != null) d.end();
                Fx.sphere(l, q, 1, ParticleTypes.END_ROD, 16);
                Fx.snd(l, q, SoundEvents.FIREWORK_ROCKET_BLAST, 0.9f, 1.4f);
                Combat.zap(l, vp, t, 2 + 1.2f * lv);
            });
        }
    }

    /** Abbild aus Kopf, Panzer und Waffe: Mobs in der Naehe laufen dorthin, dann zerplatzt es. */
    private static void phantom(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.PHANTOM_COPY);
        Vec3 c = vp.position();
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(vp.getGameProfile()));
        part(l, vp, head, c.add(0, 1.6, 0), 0.9f);
        ItemStack chest = vp.getItemBySlot(EquipmentSlot.CHEST);
        part(l, vp, chest.isEmpty() ? new ItemStack(Items.LEATHER_CHESTPLATE) : chest.copy(), c.add(0, 0.95, 0), 0.9f);
        if (!vp.getMainHandItem().isEmpty()) part(l, vp, vp.getMainHandItem().copy(), c.add(0.5, 0.9, 0), 0.8f);
        Fx.snd(l, c, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.1f);
        Msg.actionbar(vp, Msg.t("Phantomkopie", ChatFormatting.GOLD, ChatFormatting.BOLD));
        List<Mob> lured = new ArrayList<>();
        for (LivingEntity e : Combat.around(l, c, 9, vp)) if (e instanceof Mob m && !Strikes.boss(e)) lured.add(m);
        Fx.times(1, 5, 10, i -> {
            for (double y = 0.2; y < 1.9; y += 0.4) Fx.at(l, Fx.dust(0xB8A0FF, 1.1f), c.add(0, y, 0), 3, 0.18, 0);
            for (Mob m : lured) {
                if (!m.isAlive() || m.isNoAi()) continue;
                if (m.getTarget() == vp) m.setTarget(null);
                m.getNavigation().moveTo(c.x, c.y, c.z, 1.1);
            }
            if (i < 9) return;
            Fx.sphere(l, c.add(0, 1, 0), 2, Fx.dust(0xB8A0FF, 1.5f), 50);
            Fx.snd(l, c, SoundEvents.ILLUSIONER_DEATH, 0.7f, 1.4f);
            if (vp.isRemoved()) return;
            for (LivingEntity e : Combat.around(l, c, 3.2, vp)) Combat.zap(l, vp, e, 2 + 1.5f * lv);
        });
    }

    private static void part(ServerLevel l, ServerPlayer vp, ItemStack s, Vec3 at, float scale) {
        Deko.D d = Deko.item(l, vp, Ench.PHANTOM_COPY, s, at, scale, 50, false, x -> true);
        if (d != null) d.turn(-vp.getYRot());
    }

    private static void eclipse(ServerLevel l, ServerPlayer vp, int lv) {
        Procs.hit(vp, Ench.ECLIPSE);
        Vec3 c = vp.position();
        Msg.actionbar(vp, Msg.t("Sonnenfinsternis", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        Fx.snd(l, c, SoundEvents.WARDEN_AMBIENT, 1f, 0.6f);
        Deko.D sun = Deko.block(l, vp, Ench.ECLIPSE, Blocks.COAL_BLOCK.defaultBlockState(), c.add(0, 5.5, 0), 0.6f, 60 + 20 * lv, d -> {
            if (d.age % 4 == 0) Fx.ring(l, d.pos(), 1.3, Fx.dust(0xFFB020, 1.4f), 20);
            return true;
        });
        if (sun != null) sun.shape(1.6f, 45, 45, 0, 15);
        Zones.add(l, vp, Ench.ECLIPSE, c, 7, 60 + 20 * lv, 20, z -> {
            Fx.sphere(l, c.add(0, 0.5, 0), 7, Fx.dust(0x0A0618, 2f), 60);
            Fx.at(l, ParticleTypes.SQUID_INK, c.add(0, 1, 0), 6, 2.5, 0);
        }, (z, e) -> {
            Hold.bind(vp, e, Hold.Style.DAZE, 20, null);
            Combat.zap(l, vp, e, 0.5f + 0.5f * lv);
        });
    }

    // ---------------------------------------------------------------- Schild

    /** Nahkampfangriff mit dem Schild abgefangen (Mixin auf blockUsingItem). */
    static void blocked(ServerPlayer vp, LivingEntity a) {
        if (a == vp || !Combat.foe(vp, a)) return;
        EnumMap<Ench, Integer> m = EData.held(vp.getUseItem());
        if (m.isEmpty()) return;
        ServerLevel l = vp.level();
        int sp = m.getOrDefault(Ench.SPIKES, 0), re = m.getOrDefault(Ench.REBOUND, 0), pa = m.getOrDefault(Ench.LIGHT_PARRY, 0);
        boolean cone = re > 0 && PState.of(vp).charged(Ench.REBOUND, 3);
        // Im letzten Moment: der Schild war hoechstens zwoelf Ticks oben.
        boolean parry = pa > 0 && vp.getTicksUsingItem() <= 12 && Combat.ready(vp, "parry", 40);
        if (sp > 0) Procs.hit(vp, Ench.SPIKES);
        if (re > 0) Procs.hit(vp, Ench.REBOUND);
        if (sp <= 0 && re <= 0 && !parry) return;
        Tasks.later(1, () -> {
            if (vp.isRemoved() || vp.level() != l) return;
            Vec3 c = vp.position().add(0, 1.1, 0);
            if (sp > 0) quills(l, vp, a, c, 1 + 1.5f * sp);
            if (re > 0) {
                Strikes.push(a, vp.position(), 0.5 + 0.3 * re, 0.25);
                Fx.at(l, ParticleTypes.GUST, Fx.mid(a), 1, 0, 0);
                Fx.ring(l, c, 0.6 + 0.3 * PState.of(vp).get(Ench.REBOUND), Fx.dust(0xD8F0FF, 1f), 16);
                if (cone) cone(l, vp, re);
            }
            if (parry) parry(l, vp, a, pa);
        });
    }

    private static void quills(ServerLevel l, ServerPlayer vp, LivingEntity a, Vec3 c, float dmg) {
        Vec3 dir = Fx.flat(vp);
        for (int i = -3; i <= 3; i++) {
            Vec3 d = dir.yRot(i * 0.22f);
            Effects.line(l, c.add(d.scale(0.6)), c.add(d.scale(3.2)), ParticleTypes.CRIT, 0.35);
        }
        Fx.at(l, Fx.item(Items.PRISMARINE_SHARD), c.add(dir), 10, 0.3, 0.15);
        Fx.snd(l, c, SoundEvents.THORNS_HIT, 0.8f, 1.2f);
        Combat.hurt(l, a, Combat.thorns(l, vp), dmg, true);
        int n = 0;
        for (LivingEntity e : Combat.around(l, c, 4, vp)) {
            if (e == a || n >= 2 || e.position().subtract(vp.position()).normalize().dot(dir) < 0.6) continue;
            n++;
            Combat.hurt(l, e, Combat.thorns(l, vp), dmg * 0.6f, true);
        }
    }

    private static void cone(ServerLevel l, ServerPlayer vp, int lv) {
        Vec3 dir = Fx.flat(vp), c = vp.position().add(0, 1, 0);
        for (int i = 1; i <= 4; i++) Fx.crescent(l, c.add(dir.scale(i)), dir, 0.7 + 0.4 * i, ParticleTypes.CLOUD, 10 + 4 * i);
        Fx.at(l, ParticleTypes.GUST_EMITTER_SMALL, c.add(dir.scale(2)), 1, 0, 0);
        Fx.snd(l, c, SoundEvents.BREEZE_SHOOT, 1f, 0.8f);
        for (LivingEntity e : Combat.around(l, c, 4.5, vp)) {
            if (e.position().subtract(vp.position()).normalize().dot(dir) < 0.5) continue;
            Combat.zap(l, vp, e, 1 + lv);
            Strikes.push(e, vp.position(), 0.9 + 0.2 * lv, 0.35);
        }
    }

    private static void parry(ServerLevel l, ServerPlayer vp, LivingEntity a, int lv) {
        Procs.hit(vp, Ench.LIGHT_PARRY);
        Vec3 c = vp.position().add(0, 1, 0), dir = Fx.flat(vp);
        Msg.actionbar(vp, Msg.t("Parade!", ChatFormatting.YELLOW, ChatFormatting.BOLD));
        Fx.flash(l, c.add(dir), 0xFFFFE0);
        for (int i = 1; i <= 3; i++) Fx.ring(l, c, i * 1.1, i == 2 ? ParticleTypes.END_ROD : Fx.dust(0xFFF3B0, 1.3f), 16 + 8 * i);
        Fx.snd(l, c, SoundEvents.BELL_BLOCK, 1.2f, 1.8f);
        for (LivingEntity e : Combat.around(l, c, 3.2, vp)) {
            Combat.zap(l, vp, e, 1 + 1.2f * lv);
            Hold.bind(vp, e, Hold.Style.DAZE, e == a ? 20 + 5 * lv : 10, null);
        }
    }
}
