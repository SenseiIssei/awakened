package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.StatEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Nahkampf-Verzauberungen nach dem Treffer. Alles Zusaetzliche kommt ein paar
 * Ticks spaeter ueber Combat.zap, `taken` ist der wirklich erlittene Schaden.
 */
final class Melee {
    private Melee() {}

    /** Todesuhr: Ziel -> laufende Aufzeichnung. */
    private static final class Clock {
        UUID by;
        long until;
        float sum;
    }

    private static final Map<UUID, Clock> CLOCKS = new HashMap<>();

    // ---------------------------------------------------------------- Schadenshoehe

    /** Nur die Serie der Raserei aendert die Hoehe direkt, alles andere folgt als eigener Schlag. */
    static float modify(ServerLevel l, ServerPlayer p, LivingEntity v, float a, EnumMap<Ench, Integer> m) {
        int fr = m.getOrDefault(Ench.FRENZY, 0);
        if (fr > 0 && Combat.real(v, l, l.damageSources().playerAttack(p))) {
            PState s = PState.of(p);
            boolean same = v.getUUID().equals(s.streak) && s.until(Ench.FRENZY);
            int count = same ? s.get(Ench.FRENZY) + 1 : 0;
            s.streak = v.getUUID();
            s.set(Ench.FRENZY, count);
            s.t(Ench.FRENZY, Tasks.tick + 60);
            if (count > 0) a *= (float) (1 + Math.min(count, 5) * 0.03 * fr);
        }
        return a;
    }

    /** Jeder Schaden des Spielers am Ziel, fuer die Todesuhr. */
    static void record(LivingEntity v, ServerPlayer p, float taken) {
        if (CLOCKS.isEmpty()) return;
        Clock c = CLOCKS.get(v.getUUID());
        if (c != null && c.by.equals(p.getUUID()) && c.until > Tasks.tick) c.sum += taken;
    }

    // ---------------------------------------------------------------- Getragenes

    /** Gespeicherte Wucht aus Schuhen und Panzer, dazu die torkelnde Faust. */
    static void worn(ServerLevel l, ServerPlayer p, LivingEntity v, float taken) {
        EnumMap<Ench, Integer> w = Worn.of(p);
        if (w.isEmpty()) return;
        PState s = PState.of(p);
        Vec3 c = Fx.mid(v);

        if (w.containsKey(Ench.SOFT_LANDING) && s.until(Ench.SOFT_LANDING)) {
            float dmg = s.take(Ench.SOFT_LANDING);
            if (dmg > 0) {
                Procs.hit(p, Ench.SOFT_LANDING);
                Tasks.later(1, () -> {
                    Vec3 side = new Vec3(-Fx.flat(p).z, 0, Fx.flat(p).x);
                    for (int i = -1; i <= 1; i++) {
                        Vec3 o = c.add(side.scale(i * 0.3));
                        Effects.line(l, o.add(side.scale(0.3)).add(0, 0.6, 0), o.add(side.scale(-0.3)).add(0, -0.6, 0), Fx.dust(0xFFFFFF, 0.9f), 0.1);
                    }
                    Fx.snd(l, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.6f);
                    Combat.zap(l, p, v, dmg);
                });
            }
        }

        if (w.containsKey(Ench.DRAGON_SKIN)) {
            float dmg = s.take(Ench.DRAGON_SKIN);
            if (dmg > 0) {
                Procs.hit(p, Ench.DRAGON_SKIN);
                Vec3 eye = p.getEyePosition().add(0, -0.3, 0), dir = p.getLookAngle();
                Fx.snd(l, eye, SoundEvents.ENDER_DRAGON_SHOOT, 0.8f, 1.3f);
                Fx.times(1, 1, 6, i -> {
                    Vec3 q = eye.add(dir.scale(1 + i * 0.8));
                    Fx.at(l, ParticleTypes.FLAME, q, 10 + 3 * i, 0.12 + 0.1 * i, 0.02);
                    Fx.at(l, ParticleTypes.SOUL_FIRE_FLAME, q, 3, 0.1 + 0.1 * i, 0.02);
                });
                Tasks.later(4, () -> {
                    for (LivingEntity e : Combat.around(l, eye.add(dir.scale(2.5)), 4, p)) {
                        Vec3 to = Fx.mid(e).subtract(eye);
                        if (to.lengthSqr() > 1 && to.normalize().dot(dir) < 0.6 && e != v) continue;
                        Combat.zap(l, p, e, dmg);
                        e.igniteForSeconds(3);
                    }
                });
            }
        }

        int dr = w.getOrDefault(Ench.DRUNK, 0);
        if (dr > 0) {
            Fx.at(l, ParticleTypes.SPLASH, p.position().add(0, 1.8, 0), 4, 0.2, 0);
            if (s.charged(Ench.DRUNK, 3)) {
                Procs.hit(p, Ench.DRUNK);
                Fx.snd(l, c, SoundEvents.PLAYER_BURP, 1f, 0.8f);
                Tasks.later(1, () -> {
                    Fx.ring(l, c, 1.2, Fx.dust(0xE0A63C, 1.4f), 20);
                    Fx.at(l, ParticleTypes.CLOUD, c, 10, 0.4, 0.05);
                    Combat.zap(l, p, v, taken * 0.15f * dr + 1.5f * dr);
                    Hold.bind(p, v, Hold.Style.DAZE, 10 + 5 * dr, null);
                    Strikes.move(p, new Vec3(p.getRandom().nextGaussian() * 0.12, 0.05, p.getRandom().nextGaussian() * 0.12));
                });
            }
        }
    }

    // ---------------------------------------------------------------- Waffe

    static void hit(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, boolean full, EnumMap<Ench, Integer> m) {
        for (Map.Entry<Ench, Integer> en : m.entrySet()) {
            try { hit(l, p, v, taken, full, en.getKey(), en.getValue()); } catch (Exception e) {
                Awakened.LOG.error("Verzauberung " + en.getKey().id, e);
            }
        }
    }

    private static void hit(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, boolean full, Ench e, int lv) {
        Vec3 c = Fx.mid(v), feet = v.position();
        PState s = PState.of(p);
        switch (e) {
            // ------------------------------------------------ Simple, Unique
            case FEATHERWEIGHT -> { if (Combat.chance(p, 0.1 * lv)) feather(l, p, v, lv); }
            case VENOM -> { if (Combat.chance(p, 0.05 + 0.1 * lv)) { Procs.hit(p, e); Dots.spores(l, p, v, lv); } }
            case ICICLE -> {
                if (Combat.chance(p, 0.07 + 0.08 * lv) && Hold.bind(p, v, Hold.Style.CHAIN, 15 + 10 * lv, h -> {
                    Fx.at(l, Fx.crack(Blocks.ICE), Fx.mid(v), 20, 0.4, 0);
                    Fx.snd(l, v.position(), SoundEvents.CHAIN_BREAK, 1f, 1.2f);
                }) > 0) Procs.hit(p, e);
            }
            case NIGHT_HUNTER -> { if (night(l) && s.charged(e, 4)) shadowBite(l, p, v, taken * 0.22f * lv + lv); }
            case UNDEAD_BANE -> {
                if (!v.is(EntityTypeTags.UNDEAD)) return;
                Fx.at(l, ParticleTypes.SMALL_FLAME, Fx.head(v), 3, 0.1, 0.01);
                if (s.charged(e, 3)) graveLight(l, p, v, 1 + lv + taken * 0.06f * lv);
            }
            // ------------------------------------------------ Elite
            case BLIND -> {
                if (Combat.chance(p, 0.05 * lv) && Hold.bind(p, v, Hold.Style.DAZE, 15 + 10 * lv, null) > 0) {
                    Procs.hit(p, e);
                    Fx.flash(l, v.getEyePosition(), 0xFFFFFF);
                    Fx.at(l, ParticleTypes.SQUID_INK, v.getEyePosition(), 12, 0.2, 0.03);
                }
            }
            case WITHERING -> { if (Combat.chance(p, 0.06 * lv)) Dots.bloom(l, p, v, lv); }
            case CLEAVE -> fissures(l, p, v, taken * 0.07f * lv, 2.5 + 0.3 * lv);
            case FIRST_STRIKE -> { if (full) shadows(l, p, v, taken * 0.05f * lv); }
            case MANA_THIEF -> { if (Combat.chance(p, 0.15 + 0.1 * lv)) mana(l, p, v, lv); }
            // ------------------------------------------------ Ultimate
            case LIFESTEAL -> {
                if (!Combat.chance(p, 0.15 + 0.05 * lv)) return;
                Procs.hit(p, e);
                Orbs.fly(p, e, v, Items.REDSTONE, Fx.dust(0xD01030, 0.9f), true, q -> Orbs.heal(q, 0.5f + 0.4f * lv));
            }
            case BLEED -> { if (Combat.chance(p, 0.06 * lv)) { Procs.hit(p, e); Dots.bleed(l, p, v, e, 2 + lv, 1f); } }
            case FRENZY -> {
                int n = s.get(e);
                if (n >= 1) Fx.at(l, Fx.dust(0xFF2A00, 1f + n * 0.1f), p.position().add(0, 1.2, 0), 2 + n, 0.4, 0);
                if (n >= 3) Msg.actionbar(p, Msg.t("Raserei x" + n, ChatFormatting.YELLOW, ChatFormatting.BOLD));
                if (n >= 5) redCrescent(l, p, v, taken * 0.1f * lv + 1);
            }
            case LIGHTNING -> { if (Combat.chance(p, 0.04 * lv) && Combat.ready(p, "storm", 60)) storm(l, p, v, 1.5f + 0.8f * lv); }
            case WHIRLWIND -> { if (Combat.ready(p, "whirlwind", 20 * (9 - 2 * Math.min(3, lv)))) whirl(l, p, taken * (0.35f + 0.12f * lv)); }
            // ------------------------------------------------ Legendaer
            case EXECUTE -> { if (v.isAlive() && v.getHealth() <= v.getMaxHealth() * 0.3f && Combat.ready(p, "execute", 40)) guillotine(l, p, v, taken * 0.12f * lv + 2 * lv); }
            case DEATHBRINGER -> { if (Combat.chance(p, 0.02 + 0.03 * lv)) clock(l, p, v, taken, 0.35f + 0.15f * lv); }
            case DEMON_SLASH -> { if (Combat.chance(p, 0.04 * lv)) demon(l, p, v, 1.5f + 1.2f * lv); }
            case BARBARIAN -> barbarian(l, p, v, taken, lv, s);
            case GIANT_SLAYER -> {
                if (!Strikes.giant(v)) return;
                int n = s.get(e) + 1;
                Fx.ring(l, Fx.head(v), 0.5 + 0.1 * n, Fx.dust(0xFFB020, 1f), 4 * n);
                if (s.charged(e, 5)) skySword(l, p, v, taken * 0.4f * lv + lv);
            }
            case CHAIN_SPARK -> { if (Combat.chance(p, 0.08 * lv)) { float d = taken * 0.3f + lv; Tasks.later(1, () -> spark(l, p, v, lv + 1, d)); } }
            // ------------------------------------------------ Heroisch
            case BLOODBATH -> { if (Combat.chance(p, 0.05 * lv)) bloodLake(l, p, v, lv); }
            case SOUL_REAPER -> {
                if (!v.isAlive()) return; // der toetende Hieb bindet die Seele, er verschiesst sie nicht gleich wieder
                int n = s.get(e);
                if (n <= 0) return;
                s.set(e, n - 1);
                skull(l, p, v, 2 + lv + taken * 0.15f, e, Items.SKELETON_SKULL);
            }
            case VOID_BLADE -> voidTear(l, p, v, taken * 0.08f * lv);
            case METEOR -> {
                if (Combat.chance(p, 0.06 * lv) && Combat.ready(p, "meteor", 20 * EnchantConfig.I.meteorCooldownSeconds)) meteor(l, p, feet, 4 + 3f * lv);
            }
            case WRATH -> { if (s.charged(e, 10)) wrath(l, p, v, 3.5 + 0.5 * lv, taken * 0.5f + 2 * lv); }
            // ------------------------------------------------ Neu
            case BLADE_DANCE -> blades(l, p, v, taken, lv, s);
            case ICE_PRISON -> { if (Combat.chance(p, 0.06 * lv) && Combat.free(p, "prison")) prison(l, p, v, lv); }
            case EARTH_SPLITTER -> { if (Combat.chance(p, 0.12 * lv) && Combat.ready(p, "split", 80)) split(l, p, taken * 0.3f + lv, 6 + 2 * lv); }
            case BLOOD_MOON_BLADE -> bloodMoon(l, p, v, taken, lv, s);
            case BLACK_HOLE -> { if (Combat.chance(p, 0.05 * lv) && Combat.ready(p, "hole", 400)) hole(l, p, c, lv); }
            case HOUR_BREAK -> {
                if (Combat.chance(p, 0.05 * lv) && Combat.free(p, "hour") && Hold.timeStop(p, v, 30, 1 + 0.08f * lv) > 0) {
                    Combat.ready(p, "hour", 200);
                    Procs.hit(p, e);
                    Msg.actionbar(p, Msg.t("Stundenbruch!", ChatFormatting.GOLD, ChatFormatting.BOLD));
                }
            }
            case SUN_LANCE -> { if (Combat.chance(p, (p.isSprinting() ? 0.16 : 0.08) * lv) && Combat.ready(p, "lance", 100)) lance(l, p, taken * 0.4f + 2 * lv); }
            case WORLD_CUT -> { if (Combat.ready(p, "cut", 20 * (14 - 2 * Math.min(3, lv)))) worldCut(l, p, taken * 0.7f + 3 * lv); }
            default -> {}
        }
    }

    static boolean night(ServerLevel l) { return l.isDarkOutside() || Hooks.bloodMoonActive.getAsBoolean(); }

    // ---------------------------------------------------------------- Simple, Unique

    /** Federklinge: fliegt am Ziel vorbei durch die Reihe dahinter. */
    private static void feather(ServerLevel l, ServerPlayer p, LivingEntity first, int lv) {
        Procs.hit(p, Ench.FEATHERWEIGHT);
        Vec3 from = p.getEyePosition().add(0, -0.4, 0), dir = p.getLookAngle();
        Deko.D show = Deko.item(l, p, Ench.FEATHERWEIGHT, Items.FEATHER, from, 0.8f, 14, d -> true);
        Fx.snd(l, from, SoundEvents.PHANTOM_FLAP, 0.8f, 1.8f);
        Fx.wave(l, p, from, dir, 0.9, 11, 0.7, true, (pos, i) -> {
            Fx.at(l, Fx.item(Items.FEATHER), pos, 2, 0.1, 0.02);
            Fx.at(l, ParticleTypes.SMALL_GUST, pos, 1, 0.05, 0);
            if (show != null) { show.to(pos); show.turn(i * 60); }
        }, e -> {
            if (e != first) Combat.zap(l, p, e, 1 + lv);
            else Combat.zap(l, p, e, lv * 0.5f);
            return true;
        });
    }

    private static void shadowBite(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.NIGHT_HUNTER);
        Vec3 from = p.position().add(Fx.flat(p).scale(-1.5)).add(0, 1.2, 0);
        Fx.snd(l, from, SoundEvents.PHANTOM_SWOOP, 1f, 0.6f);
        Fx.times(1, 1, 5, i -> {
            Vec3 q = from.lerp(Fx.mid(v), (i + 1) / 5.0).add(0, Math.sin(Math.PI * i / 5) * 0.7, 0);
            Fx.at(l, ParticleTypes.LARGE_SMOKE, q, 10, 0.25, 0.01);
            Fx.at(l, Fx.dust(0x1A0A2E, 1.8f), q, 10, 0.3, 0);
            if (i < 4) return;
            Fx.crescent(l, Fx.mid(v).add(0, 0.4, 0), Fx.flat(p), 0.8, Fx.dust(0xC8B8FF, 1f), 14);
            Fx.crescent(l, Fx.mid(v).add(0, -0.3, 0), Fx.flat(p), 0.8, Fx.dust(0xC8B8FF, 1f), 14);
            Fx.snd(l, Fx.mid(v), SoundEvents.PHANTOM_BITE, 1.2f, 0.7f);
            Combat.zap(l, p, v, dmg);
        });
    }

    /** Kerze ueber dem Ziel, Lichtsaeule, alle Untoten im Kreis. */
    private static void graveLight(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.UNDEAD_BANE);
        Vec3 c = v.position();
        Deko.item(l, p, Ench.UNDEAD_BANE, Items.CANDLE, Fx.head(v).add(0, 0.3, 0), 0.8f, 16, d -> {
            Fx.at(l, ParticleTypes.SMALL_FLAME, d.pos().add(0, 0.3, 0), 1, 0.02, 0);
            return true;
        });
        Tasks.later(8, () -> {
            Fx.pillar(l, c, 5, ParticleTypes.END_ROD, 0.25);
            Fx.ring(l, c.add(0, 0.2, 0), 3.5, Fx.dust(0xFFE7A0, 1.3f), 40);
            Fx.snd(l, c, SoundEvents.BELL_BLOCK, 1f, 1.4f);
            for (LivingEntity e : Combat.around(l, c, 4, p)) if (e.is(EntityTypeTags.UNDEAD)) Combat.zap(l, p, e, dmg);
        });
    }

    // ---------------------------------------------------------------- Elite

    /** Risse zu allen Nachbarn; nach einer Sekunde reissen sie noch einmal auf. */
    private static void fissures(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg, double r) {
        Procs.hit(p, Ench.CLEAVE);
        Vec3 c = v.position();
        for (int k = 0; k < 2; k++) {
            float d = k == 0 ? dmg : dmg * 0.5f;
            Tasks.later(1 + 20 * k, () -> {
                for (LivingEntity e : Combat.around(l, c, r, p)) {
                    if (e == v) continue;
                    Effects.line(l, c.add(0, 0.1, 0), e.position().add(0, 0.1, 0), Fx.crack(Blocks.DEEPSLATE), 0.25);
                    Fx.at(l, Fx.pillarDust(Blocks.DEEPSLATE), e.position(), 8, 0.2, 0);
                    Combat.zap(l, p, e, d);
                }
                Fx.ring(l, c.add(0, 0.1, 0), r * 0.5, Fx.crack(Blocks.DEEPSLATE), 10);
            });
        }
        Fx.snd(l, c, SoundEvents.DRIPSTONE_BLOCK_BREAK, 1f, 0.6f);
    }

    private static void shadows(ServerLevel l, ServerPlayer p, LivingEntity v, float each) {
        Procs.hit(p, Ench.FIRST_STRIKE);
        Fx.times(2, 4, 3, i -> {
            if (!v.isAlive()) return;
            double w = Math.PI * 2 * i / 3 + 0.5;
            Vec3 c = Fx.mid(v), from = c.add(Math.cos(w) * 1.8, 0.3, Math.sin(w) * 1.8);
            Fx.at(l, Fx.dust(0x20202A, 1.6f), from, 12, 0.2, 0);
            Effects.line(l, from, c.add(c.subtract(from).scale(0.5)), Fx.dust(0xD8D8F0, 0.8f), 0.12);
            Fx.snd(l, c, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 1.4f + i * 0.15f);
            Combat.zap(l, p, v, each);
        });
    }

    private static void mana(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        if (!Cfg.I.system.enabled) return;
        Procs.hit(p, Ench.MANA_THIEF);
        PlayerData d = Store.get(p);
        if (d.mana >= StatEffects.maxMana(p)) {
            Tasks.later(1, () -> {
                Fx.sphere(l, Fx.mid(v), 0.9, Fx.dust(0x3C8CFF, 1.2f), 24);
                Fx.snd(l, Fx.mid(v), SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.4f);
                Combat.zap(l, p, v, 1 + lv);
            });
            return;
        }
        Orbs.fly(p, Ench.MANA_THIEF, v, Items.LAPIS_LAZULI, Fx.dust(0x3C8CFF, 0.9f), true, q -> {
            PlayerData t = Store.get(q);
            t.mana = Math.max(t.mana, Math.min(StatEffects.maxMana(q), t.mana + 1 + lv));
        });
    }

    // ---------------------------------------------------------------- Ultimate

    private static void redCrescent(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.FRENZY);
        Vec3 dir = Fx.flat(p);
        Fx.snd(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
        Fx.wave(l, p, p.position().add(0, 1, 0), dir, 0.8, 6, 1.1, true,
                (pos, i) -> Fx.crescent(l, pos, dir, 1.3, Fx.dust(0xFF2010, 1.3f), 14),
                e -> { if (e != v) Combat.zap(l, p, e, dmg); else Combat.zap(l, p, e, dmg * 0.5f); return true; });
    }

    private static void storm(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.LIGHTNING);
        Zones.on(l, p, Ench.LIGHTNING, v, 1, 50, 100, z -> {
            Fx.at(l, ParticleTypes.CLOUD, z.pos.add(0, v.getBbHeight() + 2.2, 0), 8, 0.5, 0.01);
            Fx.at(l, ParticleTypes.LARGE_SMOKE, z.pos.add(0, v.getBbHeight() + 2.2, 0), 4, 0.5, 0.01);
        }, null);
        Fx.times(5, 15, 3, i -> {
            if (!v.isAlive() || v.level() != l) return;
            Combat.bolt(l, v.position());
            Combat.zap(l, p, v, dmg);
        });
    }

    /** Die Axt selbst kreist einmal um den Spieler. */
    private static void whirl(ServerLevel l, ServerPlayer p, float dmg) {
        Procs.hit(p, Ench.WHIRLWIND);
        Deko.D axe = Deko.item(l, p, Ench.WHIRLWIND, p.getMainHandItem().copy(), p.position().add(2.4, 1, 0), 1.3f, 12, false, d -> {
            double w = Math.PI * 2 * d.age / 10;
            Vec3 q = p.position().add(Math.cos(w) * 2.4, 1, Math.sin(w) * 2.4);
            d.to(q);
            d.turn((float) -Math.toDegrees(w));
            return true;
        });
        if (axe != null) axe.shape(1.3f, 0, 90, 0, 0);
        Fx.times(1, 1, 10, i -> {
            double w = Math.PI * 2 * i / 10;
            l.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(w) * 2.4, p.getY() + 1, p.getZ() + Math.sin(w) * 2.4, 1, 0, 0, 0, 0);
            if (i % 3 == 0) Fx.snd(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f + i * 0.04f);
        });
        Tasks.later(2, () -> {
            if (p.level() != l) return;
            for (LivingEntity e : Combat.around(l, p.position(), 3.5, p)) {
                Combat.zap(l, p, e, dmg);
                Strikes.push(e, p.position(), 0.5, 0.2);
            }
        });
    }

    // ---------------------------------------------------------------- Legendaer

    private static void guillotine(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.EXECUTE);
        Fx.snd(l, v.position(), SoundEvents.ANVIL_PLACE, 0.6f, 1.6f);
        Deko.D axe = Deko.item(l, p, Ench.EXECUTE, Items.NETHERITE_AXE, Fx.head(v).add(0, 3, 0), 2.2f, 14, d -> {
            if (d.age > 6) d.to(Fx.head(v).add(0, 3 - Math.min(3, (d.age - 6) * 1.2), 0));
            return true;
        });
        if (axe != null) axe.shape(2.2f, 0, 0, 135, 0);
        Tasks.later(9, () -> {
            if (!v.isAlive() || v.level() != l) return;
            Fx.at(l, ParticleTypes.DAMAGE_INDICATOR, Fx.mid(v), 10, 0.3, 0.1);
            Fx.at(l, Fx.dust(0x900010, 1.4f), Fx.mid(v), 25, 0.3, 0);
            Fx.snd(l, v.position(), SoundEvents.ANVIL_LAND, 0.7f, 0.7f);
            Vec3 c = v.position();
            Combat.zap(l, p, v, dmg);
            if (v.isAlive()) return;
            Fx.ring(l, c.add(0, 0.5, 0), 4, Fx.dust(0x300008, 1.5f), 40);
            Fx.snd(l, c, SoundEvents.WITHER_AMBIENT, 0.6f, 0.6f);
            for (LivingEntity e : Combat.around(l, c, 5, p)) Hold.bind(p, e, Hold.Style.DAZE, 20, null);
        });
    }

    /** Todesuhr ueber dem Ziel; Anteil alles Schadens der naechsten zwei Sekunden schlaegt noch einmal zu. */
    private static void clock(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, float share) {
        Clock old = CLOCKS.get(v.getUUID());
        if (old != null && old.until > Tasks.tick) return;
        Procs.hit(p, Ench.DEATHBRINGER);
        Clock k = new Clock();
        k.by = p.getUUID();
        k.until = Tasks.tick + 40;
        k.sum = taken;
        CLOCKS.put(v.getUUID(), k);
        Deko.item(l, p, Ench.DEATHBRINGER, Items.CLOCK, Fx.head(v).add(0, 0.4, 0), 0.9f, 42, d -> {
            d.to(Fx.head(v).add(0, 0.4, 0));
            return v.isAlive();
        });
        Msg.actionbar(p, Msg.t("Todesuhr!", ChatFormatting.GOLD, ChatFormatting.BOLD));
        Fx.times(1, 10, 4, i -> {
            if (v.isAlive()) Fx.snd(l, v.position(), SoundEvents.STONE_BUTTON_CLICK_ON, 1f, 0.6f + 0.1f * i);
        });
        Tasks.later(40, () -> {
            CLOCKS.remove(v.getUUID(), k);
            if (!v.isAlive() || v.level() != l) return;
            Fx.sphere(l, Fx.mid(v), 1.1, ParticleTypes.SOUL_FIRE_FLAME, 30);
            Fx.snd(l, v.position(), SoundEvents.BELL_BLOCK, 1.2f, 0.5f);
            Combat.zap(l, p, v, Math.min(k.sum * share, 40 + v.getMaxHealth() * 0.1f));
        });
    }

    private static void demon(ServerLevel l, ServerPlayer p, LivingEntity first, float dmg) {
        Procs.hit(p, Ench.DEMON_SLASH);
        Vec3 dir = Fx.flat(p);
        Fx.snd(l, p.position(), SoundEvents.WITHER_SHOOT, 0.6f, 0.8f);
        Fx.wave(l, p, p.position().add(0, 1, 0), dir, 0.8, 10, 1.2, true, (pos, i) -> {
            Fx.crescent(l, pos, dir, 1.4, ParticleTypes.SOUL_FIRE_FLAME, 16);
            Fx.at(l, ParticleTypes.SOUL, pos, 1, 0.4, 0.02);
        }, e -> {
            Combat.zap(l, p, e, dmg);
            // Seelenbrand: zwei kleine Nachschlaege.
            Fx.times(15, 15, 2, i -> {
                if (!e.isAlive()) return;
                Fx.at(l, ParticleTypes.SOUL_FIRE_FLAME, Fx.mid(e), 8, 0.3, 0.02);
                Combat.zap(l, p, e, 1);
            });
            return true;
        });
    }

    private static void barbarian(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, int lv, PState s) {
        if (!v.getMainHandItem().isEmpty()) {
            float axe = v.getMainHandItem().is(ItemTags.AXES) ? taken * 0.06f * lv : 0;
            boolean free = Combat.chance(p, 0.1 * lv) && Hold.disarm(v, 50 + 15 * lv);
            if (axe > 0) Tasks.later(1, () -> {
                Fx.at(l, Fx.crack(Blocks.IRON_BLOCK), Fx.mid(v), 10, 0.3, 0);
                Combat.zap(l, p, v, axe);
            });
            if (!free) return;
            Procs.hit(p, Ench.BARBARIAN);
            Vec3 from = Fx.mid(v);
            double w = p.getRandom().nextDouble() * 6.28;
            Deko.item(l, p, Ench.BARBARIAN, v.getMainHandItem().copy(), from, 0.9f, 24, false, d -> {
                double t = d.age / 12.0;
                d.to(from.add(Math.cos(w) * t * 1.6, Math.max(-0.6, t * 1.8 - t * t * 1.3), Math.sin(w) * t * 1.6));
                d.turn(d.age * 45);
                return true;
            });
            Fx.snd(l, from, SoundEvents.SHIELD_BREAK, 1f, 0.8f);
            return;
        }
        if (!s.charged(Ench.BARBARIAN, 4)) return;
        Procs.hit(p, Ench.BARBARIAN);
        Tasks.later(1, () -> {
            Vec3 c = p.position();
            for (int i = 1; i <= 3; i++) Fx.ring(l, c.add(0, 1, 0), i * 1.3, Fx.dust(0xC04020, 1.4f), 20 + 6 * i);
            Fx.snd(l, c, SoundEvents.RAVAGER_ROAR, 0.7f, 1.3f);
            for (LivingEntity e : Combat.around(l, c, 4, p)) {
                Combat.zap(l, p, e, 1 + lv);
                Strikes.push(e, c, 0.6, 0.25);
            }
        });
    }

    private static void skySword(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.GIANT_SLAYER);
        Deko.D sword = Deko.item(l, p, Ench.GIANT_SLAYER, Items.DIAMOND_SWORD, Fx.head(v).add(0, 7, 0), 4f, 18, d -> {
            d.to(Fx.head(v).add(0, Math.max(0.5, 7 - Math.max(0, d.age - 4) * 1.2), 0));
            return true;
        });
        // Klinge nach unten.
        if (sword != null) sword.shape(4f, 0, 0, 135, 0);
        Fx.snd(l, v.position(), SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.6f);
        Tasks.later(10, () -> {
            if (!v.isAlive() || v.level() != l) return;
            Vec3 c = v.position();
            Fx.ring(l, c.add(0, 0.2, 0), 2.5, Fx.pillarDust(Blocks.GOLD_BLOCK), 40);
            Fx.at(l, ParticleTypes.ENCHANTED_HIT, Fx.mid(v), 30, 0.6, 0.3);
            Fx.snd(l, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f);
            Combat.zap(l, p, v, dmg);
        });
    }

    static void spark(ServerLevel l, ServerPlayer p, LivingEntity first, int jumps, float dmg) {
        Procs.hit(p, Ench.CHAIN_SPARK);
        LivingEntity from = first;
        List<LivingEntity> hit = new ArrayList<>();
        hit.add(first);
        Fx.snd(l, first.position(), SoundEvents.TRIDENT_THUNDER, 0.4f, 1.8f);
        for (int i = 0; i < jumps; i++) {
            LivingEntity next = Combat.nearest(l, from.position(), 5, p, hit);
            if (next == null) break;
            Fx.arc(l, Fx.mid(from), Fx.mid(next), 0x8FE3FF);
            Combat.zap(l, p, next, dmg);
            hit.add(next);
            from = next;
        }
        // Der letzte Funke springt zurueck in die Klinge.
        Fx.arc(l, Fx.mid(from), p.getEyePosition().add(0, -0.5, 0), 0x8FE3FF);
        if (hit.size() == 1) Combat.zap(l, p, first, dmg * 0.5f);
    }

    // ---------------------------------------------------------------- Heroisch

    private static void bloodLake(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        Procs.hit(p, Ench.BLOODBATH);
        Vec3 c = v.position();
        Fx.snd(l, c, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1.2f);
        Msg.actionbar(p, Msg.t("Blutbad!", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        Orbs.fly(p, Ench.BLOODBATH, v, Items.REDSTONE, Fx.dust(0x8B0000, 1f), true, q -> Orbs.heal(q, 1f + lv));
        Zones.Z z = Zones.add(l, p, Ench.BLOODBATH, c, 3.2, 80, 20, q -> {
            Fx.at(l, Fx.dust(0x8B0000, 1.8f), q.pos.add(0, 0.1, 0), 22, 1.4, 0);
            Fx.ring(l, q.pos.add(0, 0.1, 0), 3.2, Fx.dust(0xC01020, 1f), 24);
        }, (q, e) -> {
            Fx.at(l, ParticleTypes.DAMAGE_INDICATOR, Fx.mid(e), 2, 0.2, 0.05);
            Combat.zap(l, p, e, 0.6f + 0.4f * lv);
            if (p.distanceToSqr(q.pos) < 3.2 * 3.2) Orbs.heal(p, 0.5f);
        });
        z.end = q -> Fx.at(l, Fx.dust(0x500000, 1.5f), q.pos.add(0, 0.1, 0), 20, 1.2, 0);
    }

    /** Schaedel, der dem Ziel folgt (Seelenernte, Rachegeist). */
    static void skull(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg, Ench key, net.minecraft.world.item.Item look) {
        Procs.hit(p, key);
        final Vec3[] pos = {p.position().add(0, 2.2, 0)};
        Deko.D show = Deko.item(l, p, key, look, pos[0], 0.8f, 46, d -> true);
        Fx.snd(l, pos[0], SoundEvents.SOUL_ESCAPE, 1.2f, 0.7f);
        final int[] t = {0};
        Tasks.repeat(1, 1, s -> {
            if (p.isRemoved() || p.level() != l || !v.isAlive() || v.level() != l || ++t[0] > 45) {
                if (show != null) show.end();
                return false;
            }
            Vec3 to = Fx.mid(v).subtract(pos[0]);
            double len = to.length();
            if (len < 0.9) {
                Fx.at(l, ParticleTypes.SCULK_SOUL, Fx.mid(v), 14, 0.3, 0.05);
                Fx.at(l, ParticleTypes.SOUL_FIRE_FLAME, Fx.mid(v), 14, 0.3, 0.05);
                Fx.snd(l, pos[0], SoundEvents.SKELETON_HURT, 0.8f, 0.6f);
                Combat.zap(l, p, v, dmg);
                if (show != null) show.end();
                return false;
            }
            pos[0] = pos[0].add(to.scale(Math.min(len, 0.25 + 0.03 * t[0]) / len));
            Fx.at(l, ParticleTypes.SOUL, pos[0], 1, 0.05, 0);
            Fx.at(l, ParticleTypes.SOUL_FIRE_FLAME, pos[0], 1, 0.05, 0);
            if (show != null) { show.to(pos[0]); show.turn(t[0] * 25); }
            return true;
        });
    }

    private static void voidTear(ServerLevel l, ServerPlayer p, LivingEntity v, float dmg) {
        Procs.hit(p, Ench.VOID_BLADE);
        Vec3 c = Fx.mid(v), side = new Vec3(-Fx.flat(p).z, 0, Fx.flat(p).x);
        Fx.snd(l, c, SoundEvents.ENDER_EYE_DEATH, 0.6f, 0.6f);
        Fx.times(1, 4, 3, i -> Effects.line(l, c.add(side.scale(0.5)).add(0, 0.7, 0), c.add(side.scale(-0.5)).add(0, -0.7, 0), Fx.dust(0x3A0A5E, 1.2f), 0.1));
        Tasks.later(14, () -> {
            Fx.at(l, ParticleTypes.REVERSE_PORTAL, c, 30, 0.3, 0.08);
            Fx.snd(l, c, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 0.5f);
            boolean got = false;
            for (LivingEntity e : Combat.around(l, c, 1.8, p)) {
                Combat.zap(l, p, e, e == v ? dmg : dmg * 0.6f);
                got |= e == v;
            }
            // Grosse Ziele: der Mittelpunkt kann weiter weg liegen.
            if (!got && v.isAlive() && v.getBoundingBox().inflate(0.6).contains(c)) Combat.zap(l, p, v, dmg);
        });
    }

    private static void meteor(ServerLevel l, ServerPlayer p, Vec3 c, float dmg) {
        Procs.hit(p, Ench.METEOR);
        Vec3 from = c.add(4.5, 11, 2.8);
        Fx.snd(l, c, SoundEvents.FIRECHARGE_USE, 1f, 0.5f);
        Deko.D rock = Deko.block(l, p, Ench.METEOR, Blocks.MAGMA_BLOCK.defaultBlockState(), from, 1.6f, 13, d -> true);
        final int[] t = {0};
        Tasks.repeat(1, 1, s -> {
            if (p.isRemoved()) return false;
            Vec3 at = from.lerp(c.add(0, 0.5, 0), ++t[0] / 11.0);
            if (rock != null) { rock.to(at); rock.turn(t[0] * 30); }
            Fx.at(l, ParticleTypes.FLAME, at, 14, 0.4, 0.03);
            Fx.at(l, ParticleTypes.LARGE_SMOKE, at.add(0, 0.6, 0), 5, 0.3, 0.01);
            Fx.ring(l, c.add(0, 0.1, 0), 3.5 - 0.2 * t[0], Fx.dust(0xFF5010, 1f), 12);
            if (t[0] < 11) return true;
            if (rock != null) rock.end();
            Combat.boom(l, c, 3.5, dmg, p);
            for (LivingEntity e : Combat.around(l, c, 3.5, p)) e.igniteForSeconds(3);
            Dots.fire(l, p, Ench.METEOR, c, 2.2, 60, 1);
            return false;
        });
    }

    private static void wrath(ServerLevel l, ServerPlayer p, LivingEntity v, double r, float dmg) {
        Procs.hit(p, Ench.WRATH);
        Msg.actionbar(p, Msg.t("Zorn des Königs!", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        Deko.item(l, p, Ench.WRATH, Items.GOLDEN_HELMET, p.position().add(0, 2.5, 0), 0.9f, 40, d -> {
            d.to(p.position().add(0, 2.5, 0));
            d.turn(d.age * 8);
            return true;
        });
        Vec3 c = v.position();
        Tasks.later(1, () -> {
            for (int i = 0; i < 6; i++) {
                double w = Math.PI * 2 * i / 6;
                Fx.pillar(l, c.add(Math.cos(w) * r, 0, Math.sin(w) * r), 3, Fx.dust(0xFFC830, 1.3f), 0.3);
            }
            Strikes.shockwave(l, p, c, r, dmg);
        });
    }

    // ---------------------------------------------------------------- Neu

    private static void blades(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, int lv, PState s) {
        int n = s.until(Ench.BLADE_DANCE) ? s.get(Ench.BLADE_DANCE) : 0;
        if (n <= 0) {
            if (!Combat.chance(p, 0.1 + 0.08 * lv) || !Combat.ready(p, "blades", 160)) return;
            n = 1 + lv;
            s.set(Ench.BLADE_DANCE, n);
            s.t(Ench.BLADE_DANCE, Tasks.tick + 160);
            Procs.hit(p, Ench.BLADE_DANCE);
            for (int i = 0; i < n; i++) {
                int id = i;
                Deko.orbit(p, Ench.BLADE_DANCE, new net.minecraft.world.item.ItemStack(Items.IRON_SWORD), i, n, 1.5, 1.3, 0.14, 0.9f, 160,
                        d -> PState.of(p).until(Ench.BLADE_DANCE) && PState.of(p).get(Ench.BLADE_DANCE) > id);
            }
            Fx.snd(l, p.position(), SoundEvents.ARMOR_EQUIP_CHAIN, 1f, 1.4f);
            return;
        }
        s.set(Ench.BLADE_DANCE, n - 1);
        Vec3 from = p.position().add(p.getRandom().nextDouble() * 2 - 1, 2.4, p.getRandom().nextDouble() * 2 - 1);
        Deko.D blade = Deko.item(l, p, Ench.BLADE_DANCE, Items.IRON_SWORD, from, 1.1f, 8, d -> {
            d.to(from.lerp(Fx.mid(v), Math.min(1, d.age / 4.0)));
            return v.isAlive() || d.age < 5;
        });
        if (blade != null) blade.shape(1.1f, 0, 0, 135, 0);
        Fx.snd(l, from, SoundEvents.TRIDENT_THROW, 0.8f, 1.5f);
        Tasks.later(5, () -> {
            Effects.line(l, from, Fx.mid(v), ParticleTypes.CRIT, 0.3);
            Fx.snd(l, Fx.mid(v), SoundEvents.TRIDENT_HIT, 0.8f, 1.3f);
            Combat.zap(l, p, v, taken * 0.2f + 1 + lv * 0.5f);
        });
    }

    private static void prison(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        float dmg = 1.5f + 1.5f * lv;
        int t = Hold.bind(p, v, Hold.Style.ICE, 20 + 10 * lv, h -> {
            Vec3 c = h.at;
            Fx.at(l, Fx.crack(Blocks.PACKED_ICE), c.add(0, 1, 0), 60, 0.8, 0.1);
            Fx.snd(l, c, SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
            for (LivingEntity e : Combat.around(l, c, 2.8, p)) Combat.zap(l, p, e, dmg);
        });
        if (t <= 0) return;
        Combat.ready(p, "prison", 100);
        Procs.hit(p, Ench.ICE_PRISON);
        double r = 0.9 + v.getBbWidth() * 0.5;
        Vec3 c = v.position();
        for (int i = 0; i < 4; i++) {
            double w = Math.PI / 2 * i + Math.PI / 4;
            Vec3 q = c.add(Math.cos(w) * r, 0, Math.sin(w) * r);
            Deko.D d = Deko.block(l, p, Ench.ICE_PRISON, Blocks.PACKED_ICE.defaultBlockState(), q.add(0, -0.6, 0), 0.7f, t, x -> {
                if (x.age <= 4) x.to(q.add(0, -0.6 + 0.3 * x.age, 0));
                return Hold.held(v);
            });
            if (d != null) d.turn(45 * i);
        }
        Fx.snd(l, c, SoundEvents.GLASS_PLACE, 1.2f, 0.6f);
    }

    private static void split(ServerLevel l, ServerPlayer p, float dmg, int len) {
        Procs.hit(p, Ench.EARTH_SPLITTER);
        Vec3 dir = Fx.flat(p);
        Fx.snd(l, p.position(), SoundEvents.MACE_SMASH_GROUND, 1f, 0.6f);
        BlockState under = l.getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ()));
        BlockState look = under.isAir() || under.getCollisionShape(l, p.blockPosition().below()).isEmpty() ? Blocks.DEEPSLATE.defaultBlockState() : under;
        ParticleOptions dirt = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, look);
        Fx.wave(l, p, p.position().add(0, 0.3, 0), dir, 0.8, (int) (len / 0.8), 1.1, true, (pos, i) -> {
            Fx.at(l, dirt, pos, 14, 0.35, 0.1);
            if (i % 2 == 0) {
                Deko.D d = Deko.block(l, p, Ench.EARTH_SPLITTER, look, pos.add(0, -0.7, 0), 0.8f, 14, x -> {
                    x.to(pos.add(0, x.age < 4 ? -0.7 + 0.25 * x.age : 0.3 - 0.1 * (x.age - 4), 0));
                    return true;
                });
                if (d != null) d.shape(0.8f, i * 37, 20, 15, 0);
            }
            if (i % 3 == 0) Fx.snd(l, pos, SoundEvents.DRIPSTONE_BLOCK_BREAK, 0.8f, 0.5f);
        }, e -> {
            Combat.zap(l, p, e, dmg);
            Strikes.push(e, e.position().subtract(dir), 0.2, 0.55);
            return true;
        });
    }

    private static void bloodMoon(ServerLevel l, ServerPlayer p, LivingEntity v, float taken, int lv, PState s) {
        int full = night(l) ? 3 : 6;
        int n = s.get(Ench.BLOOD_MOON_BLADE) + 1;
        Vec3 over = p.position().add(0, 2.6, 0);
        Fx.crescent(l, over, Fx.flat(p), 0.5, Fx.dust(0xC01020, 1f), 3 + 3 * n);
        Fx.snd(l, over, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.4f, 0.6f + 0.12f * n);
        if (!s.charged(Ench.BLOOD_MOON_BLADE, full)) return;
        Procs.hit(p, Ench.BLOOD_MOON_BLADE);
        Vec3 c = p.position().add(0, 1, 0);
        Fx.times(1, 1, 4, i -> {
            Fx.ring(l, c, 1 + i, Fx.dust(0xE01030, 1.6f), 24 + 8 * i);
            Fx.ring(l, c, 1 + i, Fx.dust(0x500010, 1.2f), 12 + 4 * i);
        });
        Fx.snd(l, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
        Fx.snd(l, c, SoundEvents.WITHER_SHOOT, 0.4f, 1.6f);
        float dmg = taken * 0.25f + 1.5f * lv;
        Tasks.later(3, () -> {
            for (LivingEntity e : Combat.around(l, c, 4.2, p)) Combat.zap(l, p, e, dmg);
            if (v.isAlive()) Dots.bleed(l, p, v, Ench.BLOOD_MOON_BLADE, 2 + lv, 1f);
        });
    }

    private static void hole(ServerLevel l, ServerPlayer p, Vec3 c, int lv) {
        Procs.hit(p, Ench.BLACK_HOLE);
        double r = 4 + 0.5 * lv;
        Fx.snd(l, c, SoundEvents.PORTAL_TRIGGER, 0.6f, 1.6f);
        Deko.D core = Deko.block(l, p, Ench.BLACK_HOLE, Blocks.COAL_BLOCK.defaultBlockState(), c.add(0, 0.6, 0), 0.5f, 62, d -> {
            d.turn(d.age * 12);
            return true;
        });
        if (core != null) core.shape(1.2f, 45, 45, 0, 40);
        Zones.Z z = Zones.add(l, p, Ench.BLACK_HOLE, c, r, 60, 3, q -> {
            Fx.sphere(l, c.add(0, 0.6, 0), 0.9, Fx.dust(0x08000F, 1.6f), 16);
            Fx.ring(l, c.add(0, 0.6, 0), r * (1 - (q.age % 20) / 20.0), ParticleTypes.PORTAL, 20);
            Fx.ring(l, c.add(0, 0.6, 0), 1.5, Fx.dust(0xB060FF, 0.9f), 14);
        }, (q, e) -> {
            if (!Strikes.boss(e)) {
                double f = 1 - Math.min(1, Strikes.kbResist(e) * 0.7);
                Vec3 to = c.subtract(e.position());
                if (to.lengthSqr() > 0.8) {
                    Vec3 d = to.normalize().scale(0.16 * f);
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(d.x, Math.max(-0.02, Math.min(0.08, d.y)), d.z));
                    e.needsSync = true;
                }
            }
            if (q.age % 12 == 0) Combat.zap(l, p, e, 1);
        });
        z.end = q -> {
            Fx.sphere(l, c.add(0, 0.6, 0), 2, ParticleTypes.REVERSE_PORTAL, 70);
            Fx.flash(l, c, 0xB060FF);
            Fx.snd(l, c, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 0.7f);
            for (LivingEntity e : Combat.around(l, c, 3, p)) Combat.zap(l, p, e, 3 + 2.5f * lv);
        };
    }

    private static void lance(ServerLevel l, ServerPlayer p, float dmg) {
        Procs.hit(p, Ench.SUN_LANCE);
        Vec3 from = p.getEyePosition().add(0, -0.2, 0), dir = p.getLookAngle();
        Fx.snd(l, from, SoundEvents.BEACON_ACTIVATE, 0.8f, 2f);
        Deko.D spear = Deko.item(l, p, Ench.SUN_LANCE, Items.BLAZE_ROD, from, 2f, 14, d -> true);
        if (spear != null) spear.shape(2f, -p.getYRot(), p.getXRot(), 45, 0);
        Fx.wave(l, p, from, dir, 1.6, 7, 0.9, true, (pos, i) -> {
            Effects.line(l, pos.subtract(dir.scale(1.6)), pos, ParticleTypes.END_ROD, 0.2);
            Fx.at(l, Fx.dust(0xFFE14A, 1.6f), pos, 8, 0.15, 0);
            if (spear != null) spear.to(pos);
        }, e -> {
            Fx.pillar(l, e.position(), 3, Fx.dust(0xFFE14A, 1.2f), 0.2);
            Fx.flash(l, Fx.mid(e), 0xFFE14A);
            Combat.zap(l, p, e, e.is(EntityTypeTags.UNDEAD) ? dmg * 1.5f : dmg);
            e.igniteForSeconds(2);
            return true;
        });
    }

    /** Eine weisse Linie quer durch die Welt, die nach 15 Ticks aufreisst. */
    private static void worldCut(ServerLevel l, ServerPlayer p, float dmg) {
        Procs.hit(p, Ench.WORLD_CUT);
        Vec3 dir = Fx.flat(p), a = p.position().add(0, 1.1, 0).subtract(dir.scale(1)), b = a.add(dir.scale(13));
        Msg.actionbar(p, Msg.t("Weltenschnitt", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        Fx.snd(l, a, SoundEvents.TRIDENT_RIPTIDE_3, 0.8f, 1.6f);
        Fx.times(1, 4, 4, i -> Effects.line(l, a, b, Fx.dust(0xFFFFFF, 0.6f + 0.2f * i), 0.25));
        Tasks.later(16, () -> {
            for (double h = -0.8; h <= 1.2; h += 0.5) Effects.line(l, a.add(0, h, 0), b.add(0, h, 0), Fx.fade(0xFFFFFF, 0xA040FF, 1.2f), 0.35);
            Fx.flash(l, a.lerp(b, 0.5), 0xE0C0FF);
            Fx.snd(l, a.lerp(b, 0.5), SoundEvents.GLASS_BREAK, 1.4f, 0.5f);
            Fx.snd(l, a.lerp(b, 0.5), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7f, 1.6f);
            for (LivingEntity e : Combat.around(l, a.lerp(b, 0.5), 8, p)) {
                Vec3 q = e.position().subtract(a);
                double along = q.dot(dir);
                if (along < 0 || along > 13 || Math.abs(q.y) > 3.5) continue;
                if (q.subtract(dir.scale(along)).multiply(1, 0, 1).length() > 1.4 + e.getBbWidth() * 0.5) continue;
                Combat.zap(l, p, e, dmg);
            }
        });
    }

    static void forget(UUID id) { CLOCKS.values().removeIf(c -> c.by.equals(id)); }

    /** Alte Todesuhren von verschwundenen Zielen. */
    static void sweep() { CLOCKS.values().removeIf(c -> c.until + 100 < Tasks.tick); }
}
