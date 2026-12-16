package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Aktive Faehigkeiten. Waffen ohne eigenen Rechtsklick zeigen die Abklingzeit
 * ueber die Vanilla-Anzeige (eigene Gruppe je Waffe). Bogen, Armbrust, Speer,
 * Dreizack und Schild brauchen Schleichen und laufen daneben normal weiter.
 */
public final class Actives {
    private Actives() {}

    /** "uuid:id" -> Takt, ab dem wieder frei. Bleibt beim Ausloggen stehen, sonst waere die Zeit umgehbar. */
    private static final Map<String, Long> COOLDOWN = new HashMap<>();
    /** Dampfminen je Spieler. */
    private static final Map<UUID, List<Vec3>> MINES = new HashMap<>();

    private static String key(ServerPlayer p, GearDef d) { return p.getUUID() + ":" + d.id; }

    static long left(ServerPlayer p, GearDef d) {
        Long until = COOLDOWN.get(key(p, d));
        return until == null ? 0 : Math.max(0, until - Tasks.tick);
    }

    /** Abklingzeit verkuerzen (Zahnradaxt). */
    static void shorten(ServerPlayer p, GearDef d, int ticks) {
        long left = left(p, d);
        if (left <= 0) return;
        long now = Math.max(1, left - ticks);
        COOLDOWN.put(key(p, d), Tasks.tick + now);
        if (!d.type.nativeUse) p.getCooldowns().addCooldown(GearData.cooldownGroup(d), (int) now);
    }

    static void prune() { COOLDOWN.values().removeIf(t -> t <= Tasks.tick); }

    static void forget(UUID id) { MINES.remove(id); }

    // ---------------------------------------------------------------- Ausloesen

    static InteractionResult onUse(ServerPlayer p, InteractionHand hand, ItemStack s, GearItem g) {
        GearDef d = g.def();
        if (!d.hasActive()) return InteractionResult.PASS;
        boolean sneak = p.isShiftKeyDown();
        if (d.type.nativeUse) {
            boolean mine = hand == InteractionHand.MAIN_HAND || d.type == GearType.SCHILD && Tasks.tick - GearState.of(p).fireTick > 1;
            if (sneak && mine) fire(p, s, g);
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        // Mit Schild, Essen oder Bogen in der Nebenhand gehoert der einfache Rechtsklick der Nebenhand.
        ItemStack off = p.getOffhandItem();
        GearItem og = GearData.read(off);
        boolean plain = off.isEmpty() || og != null && og.def().type.relic();
        if (!plain && !sneak) return InteractionResult.PASS;
        return fire(p, s, g) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    private static boolean fire(ServerPlayer p, ItemStack s, GearItem g) {
        GearDef d = g.def();
        long left = left(p, d);
        if (left > 0) {
            Msg.actionbar(p, Msg.t(d.activeName + ": noch " + (left + 19) / 20 + " s", ChatFormatting.RED));
            return false;
        }
        if (d.mobility && !Moves.mobility(p)) {
            Moves.noMobility(p);
            return false;
        }
        boolean ok;
        try { ok = cast(Ctx.of(p, g.power()), GearState.of(p), g); } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Faehigkeit " + d.id, e);
            ok = false;
        }
        if (!ok) return false;
        int ticks = (int) Math.max(20, d.cooldown * 20 * (1 - Loadout.of(p).stat(Affix.EILE)));
        COOLDOWN.put(key(p, d), Tasks.tick + ticks);
        GearState.of(p).fireTick = Tasks.tick;
        if (!d.type.nativeUse) p.getCooldowns().addCooldown(GearData.cooldownGroup(d), ticks);
        return true;
    }

    /** Nach dem Einloggen die Vanilla-Anzeige wiederherstellen. */
    static void restore(ServerPlayer p) {
        for (GearDef d : GearDb.ITEMS.values()) {
            if (!d.hasActive() || d.type.nativeUse) continue;
            long left = left(p, d);
            if (left > 0) p.getCooldowns().addCooldown(GearData.cooldownGroup(d), (int) left);
        }
    }

    static boolean noTarget(ServerPlayer p) {
        Msg.actionbar(p, Msg.t("Kein Ziel vor dir", ChatFormatting.GRAY));
        return false;
    }

    static Vec3 hand(ServerPlayer p) { return p.getEyePosition().add(0, -0.3, 0).add(p.getLookAngle().scale(0.6)); }

    static Vec3 flat(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()).normalize(); }

    private static ParticleOptions dust(int rgb, float size) { return Effects.dust(rgb, size); }

    private static ParticleOptions sand() { return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()); }

    // ---------------------------------------------------------------- Faehigkeiten

    /** false = nichts geschehen, keine Abklingzeit. */
    private static boolean cast(Ctx c, GearState st, GearItem g) {
        ServerPlayer p = c.p();
        ServerLevel l = c.l();
        double pow = c.pow();
        Vec3 pos = p.position();
        Vec3 look = p.getLookAngle().normalize();
        switch (g.def().id) {
            // ------------------------------------------------ Sternenwrack
            case "sternensplitter" -> {
                for (int i = -2; i <= 2; i++) {
                    Vec3 dir = look.yRot((float) Math.toRadians(i * 11));
                    Moves.bolt(c, hand(p), dir, 1.4, 14, 0.7, false, ParticleTypes.END_ROD, (e, at) -> {
                        Moves.hit(c, e, pow * 0.65);
                        Effects.burst(l, at, ParticleTypes.FIREWORK, 6, 0.2, 0.08);
                    }, null);
                }
                Moves.sound(l, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.4f);
            }
            case "kometenfaust" -> {
                Moves.sound(l, pos, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.6f);
                Vec3 f = flat(p);
                Moves.leap(c, new Vec3(f.x * 0.55, 1.15, f.z * 0.55), at -> {
                    Moves.nova(c, at, 5, pow * 1.7, 0.8, ParticleTypes.FLAME);
                    l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
                    Moves.sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.8f);
                });
            }
            case "plasmasehne" -> {
                Moves.steps(c, 1, 4, 3, i -> {
                    Vec3 dir = p.getLookAngle();
                    Moves.beam(c, hand(p), dir, 24, 0.7, dust(0x8FE3FF, 1.1f), e -> Moves.hit(c, e, pow * 0.7));
                    Moves.sound(l, p.position(), SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.7f);
                    return true;
                });
            }
            case "orbitstab" -> {
                Vec3 at = Moves.aimPoint(p, 16).add(0, 1.2, 0);
                Moves.sound(l, at, SoundEvents.PORTAL_TRIGGER, 0.4f, 1.7f);
                Moves.steps(c, 1, 2, 40, i -> {
                    Effects.burst(l, at, ParticleTypes.REVERSE_PORTAL, 10, 0.3, 0.05);
                    if (i % 4 == 0) Effects.ring(l, at, 3.2 - (i % 12) * 0.25, ParticleTypes.PORTAL, 18);
                    for (LivingEntity e : Moves.foes(p, at, 5)) {
                        Moves.pull(e, at, 0.28, 0.03);
                        if (i % 5 == 0) Moves.hit(c, e, pow * 0.18);
                    }
                    if (i == 39) {
                        Moves.nova(c, at.add(0, -1, 0), 4.5, pow * 1.0, 0.7, ParticleTypes.END_ROD);
                        Moves.sound(l, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f);
                    }
                    return true;
                });
            }
            case "rumpfplatte" -> {
                for (LivingEntity e : Moves.cone(p, 6, 0.5)) {
                    Moves.hit(c, e, pow * 0.8);
                    Moves.push(e, pos, 1.3, 0.35);
                }
                l.sendParticles(ParticleTypes.SONIC_BOOM, pos.x + look.x * 2, pos.y + 1.2, pos.z + look.z * 2, 1, 0, 0, 0, 0);
                Moves.sound(l, pos, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.6f);
            }
            case "ionendolch" -> {
                LivingEntity t = Moves.aim(p, 12);
                if (t == null) return noTarget(p);
                Vec3 back = Vec3.directionFromRotation(0, t.getYHeadRot()).scale(-(0.9 + t.getBbWidth() * 0.5));
                Vec3 to = t.position().add(back);
                if (!free(p, to)) to = t.position().add(p.position().subtract(t.position()).normalize().scale(1.2));
                if (!free(p, to)) { Msg.actionbar(p, Msg.t("Kein Platz hinter dem Ziel", ChatFormatting.GRAY)); return false; }
                Effects.burst(l, pos.add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 24, 0.4, 0.1);
                Vec3 d = t.position().subtract(to);
                float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                p.teleportTo(l, to.x, to.y, to.z, Set.of(), yaw, p.getXRot(), false);
                p.fallDistance = 0;
                Effects.burst(l, to.add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 24, 0.4, 0.1);
                Moves.sound(l, to, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.6f);
                st.nextHitUntil = Tasks.tick + 60;
                st.nextHitBonus = 0.40;
            }
            case "bugspeer" -> {
                Moves.ram(c, 1.7, 9, pow * 1.0, ParticleTypes.CRIT);
                Moves.sound(l, pos, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8f, 1.3f);
            }

            // ------------------------------------------------ Ertrunkene Stadt
            case "gezeitenklinge" -> {
                wave(c, 12, 1.2, pow * 1.2);
                Moves.sound(l, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
            }
            case "ankeraxt" -> {
                Moves.sound(l, pos, SoundEvents.CHAIN_PLACE, 1f, 0.6f);
                int[] n = {0};
                Vec3 from = hand(p);
                Moves.bolt(c, from, look, 1.6, 14, 1.1, true, ParticleTypes.CRIT, (e, at) -> {
                    if (n[0]++ >= 3) return;
                    Effects.line(l, hand(p), Moves.mid(e), dust(0x6E7B86, 1f), 0.4);
                    Moves.hit(c, e, pow * 0.9);
                    Moves.slow(c, e, 60, 1);
                    Moves.steps(c, 1, 1, 8, i -> {
                        if (!Moves.valid(p, e)) return false;
                        Moves.pull(e, p.position(), 0.75, i == 0 ? 0.25 : 0);
                        return true;
                    });
                }, null);
            }
            case "korallenspeer" -> {
                Vec3 at = Moves.aimPoint(p, 14);
                Moves.sound(l, at, SoundEvents.CORAL_BLOCK_BREAK, 1f, 0.7f);
                Moves.steps(c, 1, 10, 10, i -> {
                    Effects.burst(l, at.add(0, 0.6, 0), dust(i % 2 == 0 ? 0xE0407A : 0xF08A3C, 1.5f), 26, 1.4, 0);
                    Effects.burst(l, at.add(0, 0.3, 0), ParticleTypes.BUBBLE_POP, 10, 1.3, 0.02);
                    for (LivingEntity e : Moves.foes(p, at, 3.2)) {
                        Moves.slow(c, e, 20, 3);
                        Moves.hit(c, e, pow * 0.2);
                    }
                    return true;
                });
            }
            case "tiefenzorn" -> {
                Moves.sound(l, pos, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1f, 0.7f);
                Moves.steps(c, 1, 2, 30, i -> {
                    Vec3 at = p.position();
                    swirl(l, at, 5 - (i % 10) * 0.35, i * 0.35, ParticleTypes.SPLASH);
                    swirl(l, at.add(0, 0.6, 0), 4 - (i % 10) * 0.3, -i * 0.4, ParticleTypes.BUBBLE_POP);
                    for (LivingEntity e : Moves.foes(p, at, 5.5)) {
                        Moves.pull(e, at, 0.25, 0);
                        if (i % 5 == 0) Moves.hit(c, e, pow * 0.22);
                    }
                    if (i == 29) for (LivingEntity e : Moves.foes(p, at, 5.5)) {
                        Moves.hit(c, e, pow * 0.7);
                        Moves.push(e, at, 0.4, 0.9);
                    }
                    return true;
                });
            }
            case "perlenbogen" -> rain(c, Moves.aimPoint(p, 26), 4, 12, 5, pow * 0.32, dust(0xE9F6FF, 1.2f), false);
            case "muschelschild" -> {
                shell(p, 4 + g.rank().ordinal() * 0.75, 160);
                Effects.ring(l, pos.add(0, 1, 0), 1.1, dust(0xF3D9F0, 1.4f), 26);
                Moves.sound(l, pos, SoundEvents.CONDUIT_ACTIVATE, 0.8f, 1.4f);
            }
            case "tintendolch" -> {
                Effects.burst(l, pos.add(0, 1, 0), ParticleTypes.SQUID_INK, 60, 1.6, 0.05);
                Moves.sound(l, pos, SoundEvents.SQUID_SQUIRT, 1f, 0.7f);
                for (LivingEntity e : Moves.foes(p, pos, 5)) {
                    Moves.effect(c, e, MobEffects.BLINDNESS, 80, 0);
                    Moves.effect(c, e, MobEffects.WEAKNESS, 80, 0);
                    Moves.slow(c, e, 60, 1);
                }
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false, true));
                Skills.clearAggro(p);
            }

            // ------------------------------------------------ Uhrwerkfestung
            case "sekundenzeiger" -> {
                GearState.Past old = st.past.peekFirst();
                if (old == null || old.dim() != l.dimension() || old.pos().distanceToSqr(pos) > 18 * 18) {
                    Msg.actionbar(p, Msg.t("Die Spur ist verwischt", ChatFormatting.GRAY));
                    return false;
                }
                // Nicht durch Mauern und geschlossene Tore zurueck.
                if (!free(p, old.pos()) || l.clip(new ClipContext(p.getEyePosition(), old.pos().add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
                    Msg.actionbar(p, Msg.t("Der Weg zurück ist versperrt", ChatFormatting.GRAY));
                    return false;
                }
                Effects.line(l, pos.add(0, 1, 0), old.pos().add(0, 1, 0), dust(0xFFD86B, 1f), 0.3);
                p.teleportTo(l, old.pos().x, old.pos().y, old.pos().z, Set.of(), old.yaw(), old.pitch(), false);
                p.fallDistance = 0;
                if (old.health() > p.getHealth()) p.heal((old.health() - p.getHealth()) * 0.4f);
                Effects.burst(l, old.pos().add(0, 1, 0), ParticleTypes.WAX_ON, 30, 0.5, 0.1);
                Moves.sound(l, old.pos(), SoundEvents.BELL_RESONATE, 0.8f, 1.8f);
                st.past.clear();
            }
            case "zahnradaxt" -> {
                Vec3[] at = {hand(p)};
                Set<UUID> out = new HashSet<>(), back = new HashSet<>();
                Moves.sound(l, pos, SoundEvents.COPPER_GOLEM_SPIN, 1f, 0.8f);
                Moves.steps(c, 1, 1, 34, i -> {
                    boolean away = i < 14;
                    Vec3 d = away ? look : p.position().add(0, 1, 0).subtract(at[0]).normalize();
                    Vec3 q = at[0].add(d.scale(0.85));
                    if (away && Moves.solid(l, BlockPos.containing(q))) q = at[0];
                    at[0] = q;
                    for (int k = 0; k < 6; k++) {
                        double a = i * 0.9 + k * Math.PI / 3;
                        l.sendParticles(ParticleTypes.WAX_ON, q.x + Math.cos(a) * 0.8, q.y, q.z + Math.sin(a) * 0.8, 1, 0, 0, 0, 0);
                    }
                    for (LivingEntity e : Moves.foes(p, q, 1.4)) {
                        if ((away ? out : back).add(e.getUUID())) Moves.hit(c, e, pow * 0.75);
                    }
                    return away || q.distanceToSqr(p.position().add(0, 1, 0)) > 1.4;
                });
            }
            case "dampfhammer" -> {
                for (int i = 1; i <= 5; i++) {
                    Vec3 q = pos.add(0, 1, 0).add(look.scale(i));
                    l.sendParticles(ParticleTypes.WHITE_SMOKE, q.x, q.y, q.z, 14, 0.25 * i, 0.25 * i, 0.25 * i, 0.03);
                }
                for (LivingEntity e : Moves.cone(p, 6, 0.55)) {
                    Moves.hit(c, e, pow * 1.15);
                    Moves.effect(c, e, MobEffects.WEAKNESS, 80, 0);
                    Moves.push(e, pos, 0.9, 0.3);
                }
                Moves.sound(l, pos, SoundEvents.FIRE_EXTINGUISH, 1f, 0.5f);
            }
            case "federarmbrust" -> {
                Vec3 at = Moves.ground(l, pos).add(0, 1.1, 0);
                Moves.sound(l, at, SoundEvents.PISTON_EXTEND, 0.8f, 1.4f);
                Moves.steps(c, 5, 5, 32, i -> {
                    Effects.burst(l, at, ParticleTypes.WAX_ON, 3, 0.2, 0.02);
                    if (i % 3 != 0) return true;
                    LivingEntity t = Moves.nearest(p, at, 13, Set.of());
                    if (t == null || l.clip(new ClipContext(at, Moves.mid(t), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) return true;
                    Effects.line(l, at, Moves.mid(t), ParticleTypes.CRIT, 0.6);
                    Moves.sound(l, at, SoundEvents.CROSSBOW_SHOOT, 0.5f, 1.5f);
                    Moves.hit(c, t, pow * 0.32);
                    return true;
                });
            }
            case "pendelklinge" -> Moves.steps(c, 1, 8, 3, i -> {
                Vec3 f = flat(p);
                Vec3 side = new Vec3(-f.z, 0, f.x).scale(i % 2 == 0 ? 1 : -1);
                for (int k = -4; k <= 4; k++) {
                    Vec3 q = p.position().add(0, 1, 0).add(f.scale(2.6 - Math.abs(k) * 0.25)).add(side.scale(k * 0.6));
                    l.sendParticles(ParticleTypes.SWEEP_ATTACK, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                }
                for (LivingEntity e : Moves.cone(p, 4.2, 0.2)) {
                    Moves.hit(c, e, pow * 0.55);
                    Moves.push(e, e.position().subtract(side), 0.35, 0.1);
                }
                Moves.sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1f, i % 2 == 0 ? 0.8f : 1.1f);
                return true;
            });
            case "ventilstab" -> {
                List<Vec3> mines = MINES.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
                if (mines.size() >= 3) mines.remove(0);
                Vec3 at = Moves.ground(l, pos);
                mines.add(at);
                Moves.sound(l, at, SoundEvents.COPPER_BULB_TURN_ON, 1f, 0.8f);
                Moves.steps(c, 15, 5, 80, i -> {
                    if (!mines.contains(at)) return false;
                    Effects.burst(l, at.add(0, 0.15, 0), ParticleTypes.WAX_OFF, 2, 0.2, 0.01);
                    if (Moves.foes(p, at, 1.6).isEmpty()) return true;
                    mines.remove(at);
                    Moves.nova(c, at, 3.2, pow * 1.1, 0.6, ParticleTypes.WHITE_SMOKE);
                    Moves.sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.4f);
                    return false;
                });
            }
            case "uhrwerkschild" -> {
                Moves.sound(l, pos, SoundEvents.BELL_RESONATE, 1f, 0.6f);
                Moves.steps(c, 1, 5, 16, i -> {
                    Effects.ring(l, pos.add(0, 0.4, 0), 6, dust(0xFFD86B, 1.2f), 40);
                    Effects.ring(l, pos.add(0, 2.2, 0), 4.6, ParticleTypes.WAX_ON, 18);
                    for (LivingEntity e : Moves.foes(p, pos, 6)) Moves.slow(c, e, 15, 3);
                    return true;
                });
            }

            // ------------------------------------------------ Blutkathedrale
            case "kelchdolch" -> {
                float cost = p.getHealth() * 0.15f;
                if (p.getHealth() - cost < 2) { Msg.actionbar(p, Msg.t("Zu wenig Leben für ein Opfer", ChatFormatting.DARK_RED)); return false; }
                p.setHealth(p.getHealth() - cost);
                st.buffUntil = Tasks.tick + 120;
                st.buffDamage = 0.25;
                st.buffLeech = 0.04;
                Effects.burst(l, pos.add(0, 1, 0), dust(0x9E0020, 1.5f), 40, 0.5, 0);
                Moves.sound(l, pos, SoundEvents.WARDEN_HEARTBEAT, 1f, 1.2f);
            }
            case "letzte_messe" -> {
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 dir = look.yRot((float) Math.toRadians(i * 14));
                    Vec3 from = hand(p).add(new Vec3(-look.z, 0, look.x).scale(-i * 1.2));
                    Moves.bolt(c, from, dir, 1.3, 13, 1.1, true, dust(0xC2102E, 1.6f), (e, at) -> {
                        Moves.hit(c, e, pow * 0.75);
                        Effects.burst(l, at, ParticleTypes.DAMAGE_INDICATOR, 4, 0.2, 0.1);
                    }, null);
                }
                Moves.sound(l, pos, SoundEvents.WITHER_SHOOT, 0.5f, 1.3f);
            }
            case "beichtaxt" -> {
                LivingEntity t = Moves.aim(p, 14);
                if (t == null) return noTarget(p);
                st.marked = t.getUUID();
                st.markedDamage = 0;
                UUID id = t.getUUID();
                Moves.sound(l, t.position(), SoundEvents.BELL_BLOCK, 1f, 0.5f);
                Moves.steps(c, 1, 5, 13, i -> {
                    if (!t.isAlive() || !id.equals(st.marked)) return false;
                    Vec3 top = t.position().add(0, t.getBbHeight() + 0.7, 0);
                    Effects.burst(l, top, dust(0xFF3040, 1.4f), 5, 0.15, 0);
                    if (i < 12) return true;
                    double dmg = Math.min(pow * 4, st.markedDamage * 0.35);
                    st.marked = null;
                    Effects.burst(l, Moves.mid(t), ParticleTypes.SOUL_FIRE_FLAME, 30, 0.4, 0.08);
                    Moves.sound(l, t.position(), SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
                    Moves.hit(c, t, dmg);
                    return false;
                });
            }
            case "orgelpfeife" -> Moves.steps(c, 1, 8, 3, i -> {
                double r = 3 + 2 * i;
                Vec3 at = p.position();
                Effects.ring(l, at.add(0, 0.6, 0), r, ParticleTypes.NOTE, 14 + 8 * i);
                Moves.sound(l, at, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1.4f, 0.5f + 0.2f * i);
                for (LivingEntity e : Moves.foes(p, at, r)) {
                    Moves.hit(c, e, pow * 0.5);
                    Moves.push(e, at, 0.35, 0.1);
                }
                return true;
            });
            case "rosendorn" -> {
                LivingEntity t = Moves.aim(p, 22);
                if (t == null) return noTarget(p);
                List<LivingEntity> all = new ArrayList<>(List.of(t));
                for (LivingEntity e : Moves.foes(p, t.position(), 4)) if (e != t && all.size() < 3) all.add(e);
                Moves.sound(l, t.position(), SoundEvents.SWEET_BERRY_BUSH_PLACE, 1f, 0.6f);
                Moves.steps(c, 1, 10, 6, i -> {
                    for (LivingEntity e : all) {
                        if (!Moves.valid(p, e)) continue;
                        Effects.ring(l, e.position().add(0, 0.4, 0), 0.7, dust(0x8C1030, 1.2f), 10);
                        Effects.burst(l, Moves.mid(e), ParticleTypes.CHERRY_LEAVES, 4, 0.4, 0.01);
                        Moves.slow(c, e, 15, 5);
                        Moves.hit(c, e, pow * 0.2);
                    }
                    return true;
                });
            }
            case "buntglasschild" -> {
                for (int rgb : new int[]{0xE04050, 0x4080E0, 0xF0C040, 0x50C070}) Effects.burst(l, pos.add(0, 1, 0), dust(rgb, 1.3f), 18, 1.6, 0);
                Moves.nova(c, pos, 5, pow * 1.0, 0.5, ParticleTypes.CRIT);
                Moves.sound(l, pos, SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
            }
            case "totenglocke" -> {
                Moves.sound(l, pos, SoundEvents.BELL_BLOCK, 2f, 0.4f);
                Moves.sound(l, pos, SoundEvents.BELL_RESONATE, 1.5f, 0.5f);
                for (int i = 1; i <= 4; i++) {
                    int k = i;
                    Tasks.later(i * 2, () -> Effects.ring(l, pos.add(0, 0.5, 0), k * 1.8, ParticleTypes.SCULK_SOUL, 14 + 6 * k));
                }
                for (LivingEntity e : Moves.foes(p, pos, 7)) {
                    Moves.hit(c, e, pow * 0.6);
                    Moves.effect(c, e, MobEffects.WEAKNESS, 120, 0);
                    Moves.slow(c, e, 60, 1);
                    Moves.push(e, pos, 0.9, 0.3);
                }
            }

            // ------------------------------------------------ Titanengrab
            case "sandkoenig" -> {
                Moves.sound(l, pos, SoundEvents.BREEZE_WHIRL, 1f, 0.6f);
                ParticleOptions grain = sand();
                Moves.steps(c, 1, 5, 20, i -> {
                    Vec3 at = p.position();
                    for (int k = 0; k < 3; k++) swirl(l, at.add(0, 0.5 + k * 0.8, 0), 2.2 + k * 1.1, i * 0.8 + k, grain);
                    if (i % 2 == 0) for (LivingEntity e : Moves.foes(p, at, 5)) {
                        Moves.slow(c, e, 20, 1);
                        Moves.hit(c, e, pow * 0.22);
                    }
                    return true;
                });
            }
            case "obeliskenstab" -> {
                Vec3 at = Moves.aimPoint(p, 20);
                Moves.sound(l, at, SoundEvents.WARDEN_DIG, 0.7f, 0.6f);
                Moves.steps(c, 1, 2, 11, i -> {
                    Effects.ring(l, at, 3.5, dust(0xE3C56A, 1.2f), 24);
                    double h = 11 - i * 1.1;
                    for (int k = 0; k < 6; k++) l.sendParticles(dust(0xC9A85C, 2.4f), at.x, at.y + h + k * 0.5, at.z, 4, 0.35, 0.1, 0.35, 0);
                    if (i < 10) return true;
                    Moves.nova(c, at, 3.8, pow * 2.0, 0.6, sand());
                    for (LivingEntity e : Moves.foes(p, at, 3.8)) Moves.push(e, at, 0.2, 0.7);
                    l.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 4, 1, 0.4, 1, 0);
                    Moves.sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f);
                    return true;
                });
            }
            case "skarabaeenbogen" -> {
                List<LivingEntity> ts = Moves.foes(p, pos, 20);
                ts.removeIf(e -> !p.hasLineOfSight(e));
                if (ts.isEmpty()) return noTarget(p);
                for (int i = 0; i < 5; i++) {
                    LivingEntity t = ts.get(i % ts.size());
                    Vec3 dir = look.add(p.getRandom().nextDouble() - 0.5, 0.5, p.getRandom().nextDouble() - 0.5);
                    Moves.homing(c, hand(p), dir, t, 0.75, 60, dust(0x2E6B4F, 1.1f), e -> {
                        Effects.burst(l, Moves.mid(e), dust(0x3B2A14, 1.2f), 10, 0.3, 0);
                        Moves.hit(c, e, pow * 0.42);
                    });
                }
                Moves.sound(l, pos, SoundEvents.SILVERFISH_AMBIENT, 1f, 1.5f);
            }
            case "titanenkeil" -> {
                Vec3 f = flat(p);
                Set<UUID> done = new HashSet<>();
                ParticleOptions stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState());
                Moves.sound(l, pos, SoundEvents.MACE_SMASH_GROUND, 1f, 0.6f);
                Moves.steps(c, 1, 1, 10, i -> {
                    Vec3 at = Moves.ground(l, pos.add(f.scale(1.5 + i)).add(0, 1.5, 0));
                    l.sendParticles(stone, at.x, at.y + 0.2, at.z, 18, 0.5, 0.2, 0.5, 0.1);
                    for (LivingEntity e : Moves.foes(p, at, 1.7)) {
                        if (!done.add(e.getUUID())) continue;
                        Moves.hit(c, e, pow * 1.2);
                        Moves.push(e, pos, 0.2, 0.7);
                    }
                    return true;
                });
            }
            case "sonnenarmbrust" -> {
                Moves.beam(c, hand(p), look, 28, 0.9, ParticleTypes.FLAME, e -> {
                    Moves.hit(c, e, pow * 1.5);
                    e.igniteForSeconds(4);
                });
                Moves.sound(l, pos, SoundEvents.BEACON_ACTIVATE, 1f, 1.8f);
                Moves.sound(l, pos, SoundEvents.BLAZE_SHOOT, 0.8f, 0.7f);
            }
            case "grabwaechter" -> {
                LivingEntity t = Moves.aim(p, 13);
                Vec3 to = t != null ? t.position() : pos.add(flat(p).scale(8));
                Vec3 d = to.subtract(pos);
                double len = Math.max(1, d.horizontalDistance());
                Vec3 v = new Vec3(d.x, 0, d.z).scale(Math.min(1.15, len * 0.11) / len).add(0, 0.72, 0);
                Moves.sound(l, pos, SoundEvents.SPEAR_ATTACK.value(), 1f, 0.7f);
                Moves.leap(c, v, at -> {
                    Moves.nova(c, at, 3.8, pow * 1.2, 0.5, dust(0xE3C56A, 1.2f));
                    Moves.sound(l, at, SoundEvents.SPEAR_HIT.value(), 1f, 0.7f);
                });
            }
            case "bindenklinge" -> {
                LivingEntity t = Moves.aim(p, 10);
                if (t == null) return noTarget(p);
                Effects.line(l, hand(p), Moves.mid(t), dust(0xE8E0C8, 1.1f), 0.25);
                Moves.sound(l, t.position(), SoundEvents.LEAD_TIED, 1f, 0.8f);
                Moves.hit(c, t, pow * 0.6);
                Moves.slow(c, t, 50, 5);
                Moves.steps(c, 1, 5, 10, i -> {
                    if (!t.isAlive()) return false;
                    Effects.ring(l, t.position().add(0, 0.3 + (i % 4) * 0.4, 0), 0.6, dust(0xE8E0C8, 1f), 10);
                    return true;
                });
            }

            // ------------------------------------------------ Ohne Reich
            case "grenzklinge" -> {
                Moves.ram(c, 1.45, 7, pow * 0.8, ParticleTypes.SWEEP_ATTACK);
                Moves.sound(l, pos, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.3f);
            }
            case "grenzaxt" -> {
                swirl(l, pos.add(0, 1, 0), 2.6, 0, ParticleTypes.SWEEP_ATTACK);
                for (LivingEntity e : Moves.foes(p, pos, 3.6)) {
                    Moves.hit(c, e, pow * 0.9);
                    Moves.push(e, pos, 0.5, 0.15);
                }
                Moves.sound(l, pos, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
            }
            case "torhammer" -> {
                Vec3 at = Moves.ground(l, pos.add(flat(p).scale(2)).add(0, 1, 0));
                Moves.nova(c, at, 3.6, pow * 1.0, 0.6, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()));
                Moves.sound(l, at, SoundEvents.MACE_SMASH_GROUND, 1f, 0.9f);
            }
            case "torspeer" -> {
                Moves.beam(c, hand(p), look, 8, 0.8, ParticleTypes.END_ROD, e -> Moves.hit(c, e, pow * 0.8));
                Moves.sound(l, pos, SoundEvents.SPEAR_ATTACK.value(), 1f, 1.3f);
            }
            case "wegdolch" -> {
                LivingEntity t = Moves.aim(p, 4.5);
                if (t == null) return noTarget(p);
                Moves.steps(c, 1, 4, 3, i -> {
                    if (!Moves.valid(p, t) || t.distanceToSqr(p) > 49) return false;
                    Effects.burst(l, Moves.mid(t), ParticleTypes.CRIT, 8, 0.3, 0.2);
                    Moves.sound(l, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 1.3f);
                    Moves.hit(c, t, pow * 0.4);
                    return true;
                });
            }
            case "wanderbogen" -> Moves.steps(c, 1, 4, 3, i -> {
                Moves.bolt(c, hand(p), p.getLookAngle(), 2.2, 30, 0.6, false, ParticleTypes.CRIT, (e, at) -> Moves.hit(c, e, pow * 0.45), null);
                Moves.sound(l, p.position(), SoundEvents.ARROW_SHOOT, 0.8f, 1.3f);
                return true;
            });
            case "riegelarmbrust" -> {
                Moves.bolt(c, hand(p), look, 2.0, 30, 0.6, false, ParticleTypes.SMOKE, (e, at) -> {}, at -> {
                    Moves.nova(c, at, 3, pow * 0.9, 0.5, ParticleTypes.FLAME);
                    l.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.3, 0.3, 0.3, 0);
                    Moves.sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.2f);
                });
                Moves.sound(l, pos, SoundEvents.CROSSBOW_SHOOT, 1f, 0.8f);
            }
            case "irrlichtstab" -> {
                LivingEntity t = Moves.aim(p, 20);
                if (t == null) t = Moves.nearest(p, pos, 10, Set.of());
                if (t == null) return noTarget(p);
                Moves.homing(c, hand(p), look, t, 0.7, 60, ParticleTypes.SOUL_FIRE_FLAME, e -> {
                    Effects.burst(l, Moves.mid(e), ParticleTypes.SOUL, 8, 0.2, 0.05);
                    Moves.hit(c, e, pow * 0.75);
                });
                Moves.sound(l, pos, SoundEvents.SOUL_ESCAPE.value(), 1f, 1.2f);
            }
            case "wachschild" -> {
                Moves.nova(c, pos, 4, pow * 0.4, 1.0, ParticleTypes.CLOUD);
                Moves.sound(l, pos, SoundEvents.SHIELD_BLOCK.value(), 1f, 0.7f);
            }
            case "tiefenpicke" -> {
                p.addEffect(new MobEffectInstance(MobEffects.HASTE, 160, 1, false, false, true));
                Effects.burst(l, pos.add(0, 1, 0), ParticleTypes.WAX_ON, 20, 0.5, 0.1);
                Moves.sound(l, pos, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.4f);
            }
            default -> {
                if (g.def().fx.cast == null || !g.def().fx.cast.run(c, st)) return false;
            }
        }
        Moves.say(p, g.def().activeName, ChatFormatting.GOLD);
        return true;
    }

    // ---------------------------------------------------------------- Helfer

    /** Passt der Spieler dorthin? */
    static boolean free(ServerPlayer p, Vec3 to) {
        AABB box = p.getBoundingBox().move(to.subtract(p.position())).deflate(0.02);
        return p.level().noCollision(p, box) && Moves.solid(p.level(), BlockPos.containing(to.add(0, -0.6, 0)));
    }

    /** Welle am Boden, drei Bloecke breit. */
    static void wave(Ctx c, int range, double push, double dmg) {
        ServerPlayer p = c.p();
        Vec3 f = flat(p), side = new Vec3(-f.z, 0, f.x), start = p.position();
        Set<UUID> done = new HashSet<>();
        Moves.steps(c, 1, 1, range, i -> {
            Vec3 at = start.add(f.scale(1 + i));
            if (Moves.solid(c.l(), BlockPos.containing(at.add(0, 1, 0)))) return false;
            for (int k = -2; k <= 2; k++) {
                Vec3 q = at.add(side.scale(k * 0.8));
                c.l().sendParticles(ParticleTypes.SPLASH, q.x, q.y + 0.6, q.z, 8, 0.2, 0.3, 0.2, 0.1);
                c.l().sendParticles(Effects.dust(0x2FA8D8, 1.4f), q.x, q.y + 0.5, q.z, 2, 0.15, 0.3, 0.15, 0);
            }
            for (LivingEntity e : Moves.foes(p, at.add(0, 0.8, 0), 2.2)) {
                if (!done.add(e.getUUID())) continue;
                Moves.hit(c, e, dmg);
                Moves.slow(c, e, 40, 0);
                Moves.push(e, at.subtract(f.scale(2)), push, 0.3);
            }
            return true;
        });
    }

    /** Geschosse von oben auf eine Stelle. */
    static void rain(Ctx c, Vec3 at, double r, int waves, int every, double dmg, ParticleOptions part, boolean fire) {
        Moves.sound(c.l(), at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
        Moves.steps(c, 5, every, waves, i -> {
            for (int k = 0; k < 8; k++) {
                double a = c.p().getRandom().nextDouble() * Math.PI * 2, d = Math.sqrt(c.p().getRandom().nextDouble()) * r;
                Vec3 q = at.add(Math.cos(a) * d, 0, Math.sin(a) * d);
                for (int h = 0; h < 5; h++) c.l().sendParticles(part, q.x, q.y + h * 0.7, q.z, 1, 0, 0, 0, 0);
            }
            for (LivingEntity e : Moves.foes(c.p(), at, r)) {
                Moves.hit(c, e, dmg);
                if (fire) e.igniteForSeconds(2);
            }
            return true;
        });
    }

    static void swirl(ServerLevel l, Vec3 at, double r, double turn, ParticleOptions part) {
        for (int k = 0; k < 14; k++) {
            double a = turn + k * Math.PI * 2 / 14;
            l.sendParticles(part, at.x + Math.cos(a) * r, at.y + 0.3, at.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    /** Schutz ueber Absorption, stapelt nicht mit staerkerem Schutz. */
    static void shell(ServerPlayer p, double amount, int ticks) {
        int amp = Math.max(0, (int) Math.round(amount / 4) - 1);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, Math.min(2, amp), false, false, true));
    }
}
