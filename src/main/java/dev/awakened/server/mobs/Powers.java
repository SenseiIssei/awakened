package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Moves.Act;
import dev.awakened.server.mobs.Moves.Move;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Besondere Angriffe (als Move fuer Moves.fight) und dauerhafte Eigenschaften
 * (als Ability). Alles wird vorher angezeigt, trifft nur Spieler und deren
 * Helfer und veraendert keine Bloecke.
 */
public final class Powers {
    private Powers() {}

    private static final Identifier SUNDER = Identifier.fromNamespaceAndPath(Awakened.ID, "fs_sunder");

    /** Element: Partikel, Farbe und Nebenwirkung. */
    public enum Elem {
        FIRE(0xFF6A1A), FROST(0x9FE8FF), ACID(0x7BD64A), BLOOD(0xA01020), SAND(0xD9B36A), STEAM(0xE6E6E6), INK(0x1B2A3A),
        SPARK(0x7FE9FF), WATER(0x2F8FE0), LIGHT(0xFFF2B0), VOID(0x8A4BFF), SOUL(0x3FD8E0), IRON(0xB8B8B8), WEB(0xF0F0F0);

        public final int rgb;
        Elem(int rgb) { this.rgb = rgb; }

        public ParticleOptions part() {
            return switch (this) {
                case FIRE -> ParticleTypes.FLAME;
                case FROST -> ParticleTypes.SNOWFLAKE;
                case ACID -> ParticleTypes.ITEM_SLIME;
                case STEAM -> ParticleTypes.CLOUD;
                case INK -> ParticleTypes.SQUID_INK;
                case SPARK -> ParticleTypes.ELECTRIC_SPARK;
                case WATER -> ParticleTypes.SPLASH;
                case LIGHT -> ParticleTypes.END_ROD;
                case VOID -> ParticleTypes.REVERSE_PORTAL;
                case SOUL -> ParticleTypes.SOUL_FIRE_FLAME;
                case IRON -> ParticleTypes.CRIT;
                case WEB -> ParticleTypes.ITEM_COBWEB;
                default -> dust();
            };
        }

        public ParticleOptions dust() { return Effects.dust(rgb, 1.2f); }

        SoundEvent snd() {
            return switch (this) {
                case FIRE -> SoundEvents.BLAZE_SHOOT;
                case FROST -> SoundEvents.PLAYER_HURT_FREEZE;
                case ACID -> SoundEvents.SLIME_SQUISH;
                case STEAM -> SoundEvents.FIRE_EXTINGUISH;
                case SPARK -> SoundEvents.FIREWORK_ROCKET_TWINKLE;
                case WATER, INK -> SoundEvents.GENERIC_SPLASH;
                case LIGHT -> SoundEvents.AMETHYST_BLOCK_CHIME;
                case VOID -> SoundEvents.ENDERMAN_TELEPORT;
                case SOUL -> SoundEvents.SOUL_ESCAPE.value();
                case SAND -> SoundEvents.SAND_BREAK;
                case IRON -> SoundEvents.ANVIL_HIT;
                default -> SoundEvents.EVOKER_FANGS_ATTACK;
            };
        }

        void touch(LivingEntity e) {
            switch (this) {
                case FIRE -> e.igniteForSeconds(3);
                case FROST -> { Hits.effect(e, MobEffects.SLOWNESS, 50, 1); e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 30, e.getTicksFrozen() + 50)); }
                case ACID -> Hits.effect(e, MobEffects.POISON, 60, 1);
                case BLOOD -> Hits.effect(e, MobEffects.WITHER, 50, 0);
                case SAND -> Hits.effect(e, MobEffects.SLOWNESS, 40, 1);
                case STEAM -> Hits.effect(e, MobEffects.WEAKNESS, 60, 0);
                case INK -> Hits.effect(e, MobEffects.BLINDNESS, 50, 0);
                case SPARK -> Hits.effect(e, MobEffects.SLOWNESS, 12, 5);
                case WATER -> Hits.effect(e, MobEffects.MINING_FATIGUE, 80, 1);
                case LIGHT -> Hits.effect(e, MobEffects.GLOWING, 80, 0);
                case VOID -> Hits.effect(e, MobEffects.DARKNESS, 60, 0);
                case SOUL -> Hits.effect(e, MobEffects.HUNGER, 100, 2);
                case WEB -> Hits.effect(e, MobEffects.SLOWNESS, 60, 3);
                default -> {}
            }
        }
    }

    private static Move move(int cd, int windup, double min, double max, int rgb) { return new Move(cd, windup, min, max).rgb(rgb); }

    private static void zap(ServerLevel l, Vec3 a, Vec3 b, ParticleOptions p) { Effects.line(l, a, b, p, 0.45); }

    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    // ════════════════════════ Angriffe ════════════════════════

    /** 1 Kegelatem. */
    public static Move cone(int cd, Elem el, double len, double deg) {
        return move(cd, 16, 0, len * 0.8, el.rgb).dmg(0.45).rest(16)
                .begin(a -> a.sound(SoundEvents.BREEZE_INHALE, 1.2f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.wedge(a.l(), a.pos(), a.dir, len, deg, a.dust()); })
                .strike((a, k) -> {
                    if (k >= 24) return false;
                    ServerLevel l = a.l();
                    Vec3 m = Moves.muzzle(a);
                    for (int i = 0; i < 4; i++) {
                        Vec3 d = Hits.turn(a.dir, (l.getRandom().nextDouble() - 0.5) * deg);
                        l.sendParticles(el.part(), m.x, m.y - 0.2, m.z, 0, d.x, -0.05 + l.getRandom().nextDouble() * 0.12, d.z, len * 0.055);
                    }
                    if (k % 6 == 0) {
                        Hits.wedge(l, a.pos(), a.dir, len, deg, el.dust());
                        a.sound(el.snd(), 0.9f, 0.8f);
                        for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, len, deg, 3)) {
                            if (Hits.clear(l, m, mid(e)) && a.hit(e)) el.touch(e);
                        }
                    }
                    return true;
                });
    }

    /** 2 Kreisende Strahlen; `low` = knapp ueber dem Boden, ueberspringbar. */
    public static Move beam(int cd, Elem el, int beams, double len, double degPerTick, int ticks, boolean low) {
        return move(cd, 20, 0, len, el.rgb).dmg(0.9).rest(18).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(360); a.o = a.rnd().nextBoolean() ? 1.0 : -1.0; a.sound(SoundEvents.BEACON_ACTIVATE, 1.4f, 1.3f); })
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    Vec3 s = a.pos().add(0, low ? 0.35 : 1.0, 0);
                    for (int i = 0; i < beams; i++) {
                        Vec3 d = Hits.turn(new Vec3(1, 0, 0), a.n + 360.0 * i / beams);
                        Effects.line(a.l(), s, Hits.ray(a.l(), s, d, len), a.dust(), 1.1);
                    }
                })
                .strike((a, k) -> {
                    if (k >= ticks) return false;
                    a.n += degPerTick * (double) a.o;
                    if (k % 2 != 0) return true;
                    ServerLevel l = a.l();
                    Vec3 s = a.pos().add(0, low ? 0.35 : 1.0, 0);
                    for (int i = 0; i < beams; i++) {
                        Vec3 d = Hits.turn(new Vec3(1, 0, 0), a.n + 360.0 * i / beams);
                        Vec3 e = Hits.ray(l, s, d, len);
                        Effects.line(l, s, e, el.part(), 0.6);
                        double L = e.distanceTo(s);
                        for (LivingEntity v : Hits.lane(a.t, a.pos(), d, L, 0.45, low ? 0.6 : 2.2)) {
                            if (a.t.ready("beam" + v.getId(), 12) && a.hit(v)) el.touch(v);
                        }
                    }
                    if (k % 10 == 0) a.sound(SoundEvents.GUARDIAN_ATTACK, 0.8f, 0.6f);
                    return true;
                });
    }

    /** 3 Enterhaken: schnurgerade, zieht heran. */
    public static Move hook(int cd, double len) {
        return move(cd, 14, 4, len * 0.9, 0x9A9A9A).dmg(0.6).rest(8).late(4)
                .begin(a -> a.sound(SoundEvents.CHAIN_PLACE, 1.2f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.5, a.dust()); })
                .once(a -> {
                    ServerLevel l = a.l();
                    Vec3 s = a.pos().add(0, a.mob().getBbHeight() * 0.5, 0), e = Hits.ray(l, s, a.dir, len);
                    Effects.line(l, s, e, ParticleTypes.CRIT, 0.4);
                    a.sound(SoundEvents.CHAIN_BREAK, 1.2f, 0.8f);
                    LivingEntity best = null;
                    for (LivingEntity v : Hits.lane(a.t, a.pos(), a.dir, e.distanceTo(s), 0.6, 2.5)) {
                        if (best == null || v.distanceToSqr(a.mob()) < best.distanceToSqr(a.mob())) best = v;
                    }
                    if (best == null || !a.hit(best)) return;
                    Vec3 d = a.pos().subtract(best.position());
                    double dist = d.horizontalDistance();
                    Hits.push(best, new Vec3(d.x, 0, d.z).scale(Math.min(0.22, 2.2 / Math.max(1, dist))).add(0, 0.32, 0));
                    Hits.effect(best, MobEffects.SLOWNESS, 16, 2);
                });
    }

    /** 4 Bodenrisse: Linien, die nach der Ankuendigung aufbrechen. */
    public static Move fissure(int cd, Elem el, int lines, double len) {
        return move(cd, 18, 0, len, el.rgb).dmg(1.1).blind()
                .begin(a -> a.sound(SoundEvents.WARDEN_DIG, 1.2f, 0.8f))
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    for (int i = 0; i < lines; i++) {
                        Vec3 d = Hits.turn(a.dir, 360.0 * i / lines);
                        Effects.line(a.l(), a.pos().add(0, 0.15, 0), a.pos().add(d.scale(len)).add(0, 0.15, 0), a.dust(), 0.9);
                    }
                })
                .strike((a, k) -> {
                    if (k == 0) { a.from = a.pos(); a.sound(SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.6f); }
                    double r = 1.5 + k * 1.1;
                    if (r > len) return false;
                    ServerLevel l = a.l();
                    for (int i = 0; i < lines; i++) {
                        Vec3 d = Hits.turn(a.dir, 360.0 * i / lines);
                        Vec3 c = a.from.add(d.scale(r));
                        l.sendParticles(el.part(), c.x, c.y + 0.4, c.z, 5, 0.2, 0.5, 0.2, 0.03);
                        if (k % 2 == 0) for (LivingEntity e : Hits.round(a.t, c, 1.1, 1.8)) {
                            if (a.t.ready("fissure" + e.getId(), 14) && a.hit(e)) { el.touch(e); Hits.push(e, new Vec3(0, 0.5, 0)); }
                        }
                    }
                    return true;
                });
    }

    /** 5 Kreuzstrahlen durch den Raum, jede Runde verdreht. */
    public static Move crossBeams(int cd, Elem el, int rounds, double len) {
        return move(cd, 8, 0, len, el.rgb).dmg(1.2).rest(20).still().blind()
                .begin(a -> { a.sound(SoundEvents.BEACON_POWER_SELECT, 1.4f, 0.7f); a.n = a.rnd().nextInt(90); })
                .strike((a, k) -> {
                    int per = 22, s = k % per;
                    if (k >= rounds * per) return false;
                    if (s == 0 && k > 0) a.n += 22.5 + a.rnd().nextInt(40);
                    ServerLevel l = a.l();
                    Vec3 c = a.pos().add(0, 0.3, 0);
                    if (s < 17 && s % 4 == 0) for (int i = 0; i < 4; i++) {
                        Vec3 d = Hits.turn(new Vec3(1, 0, 0), a.n + 90 * i);
                        Effects.line(l, c, Hits.ray(l, c, d, len), a.dust(), 1.2);
                    }
                    if (s == 18) {
                        a.sound(el.snd(), 1.2f, 0.7f);
                        for (int i = 0; i < 4; i++) {
                            Vec3 d = Hits.turn(new Vec3(1, 0, 0), a.n + 90 * i), e = Hits.ray(l, c, d, len);
                            Effects.line(l, c.add(0, 0.6, 0), e.add(0, 0.6, 0), el.part(), 0.4);
                            for (LivingEntity v : Hits.lane(a.t, a.pos(), d, e.distanceTo(c), 0.9, 4)) if (a.hit(v)) el.touch(v);
                        }
                    }
                    return true;
                });
    }

    /** 6 Sog mit anschliessender Explosion. */
    public static Move implode(int cd, Elem el, double r) {
        return move(cd, 14, 0, r * 1.6, el.rgb).dmg(1.8).rest(22).still()
                .begin(a -> a.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), r, a.dust()); })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k < 36) {
                        if (k % 4 == 0) {
                            Hits.circle(l, a.pos(), r, a.dust());
                            Hits.circle(l, a.pos(), r * (1 - k / 40.0), el.part());
                            for (ServerPlayer p : Hits.players(a.t, r * 2.2)) {
                                Vec3 d = Hits.flat(p.position(), a.pos());
                                Hits.tug(p, d.scale(0.17));
                            }
                        }
                        if (k % 9 == 0) a.sound(SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.8f + k * 0.02f);
                        return true;
                    }
                    Hits.blast(a.t, a.pos(), r, a.m.f, 1.2);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), r, 3)) el.touch(e);
                    return false;
                });
    }

    /** 7 Sichere Zonen: alles ausserhalb der hellen Kreise wird getroffen. */
    public static Move safeZones(int cd, Elem el, int n, double arena) {
        return move(cd, 46, 0, arena, 0x7CFF6B).dmg(2.0).rest(24).still().blind()
                .begin(a -> {
                    a.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.2f, 0.7f);
                    double o = a.rnd().nextDouble() * 360;
                    for (int i = 0; i < n; i++) {
                        Vec3 d = Hits.turn(new Vec3(1, 0, 0), o + 360.0 * i / n + a.rnd().nextInt(30));
                        Vec3 p = Hits.free(a.l(), a.pos(), a.pos().add(d.scale(4 + a.rnd().nextDouble() * (arena * 0.45))));
                        a.pts.add(p);
                        a.props.add(Parts.prop(a.l(), p.add(0, 2.4, 0), net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState(), 0.4f, 120).spin(0.5f));
                    }
                })
                .wind((a, k) -> {
                    if (k % 5 == 0) {
                        for (Vec3 p : a.pts) { Hits.circle(a.l(), p, 2.1, ParticleTypes.HAPPY_VILLAGER); Hits.circle(a.l(), p, 1.4, a.dust()); }
                        Hits.fill(a.l(), a.pos(), arena, Effects.dust(el.rgb, 1.4f), 14 + k);
                    }
                    if (k % 12 == 0) a.sound(SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.7f + k * 0.015f);
                })
                .once(a -> {
                    Hits.fill(a.l(), a.pos(), arena, el.part(), 140);
                    a.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.6f);
                    for (ServerPlayer p : Hits.players(a.t, arena * 1.4)) {
                        boolean safe = false;
                        for (Vec3 z : a.pts) if (p.position().subtract(z).horizontalDistance() < 2.3) safe = true;
                        if (!safe && a.hit(p)) { el.touch(p); Hits.push(p, new Vec3(0, 0.5, 0)); }
                    }
                });
    }

    /** 8 Bannkreise unter jedem Spieler: wer stehen bleibt, wird festgesetzt. */
    public static Move sigils(int cd, Elem el) {
        return move(cd, 20, 0, 22, el.rgb).dmg(0.9).blind()
                .begin(a -> {
                    a.sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.2f, 0.9f);
                    for (ServerPlayer p : Hits.players(a.t, 24)) a.pts.add(p.position());
                })
                .wind((a, k) -> {
                    if (k % 4 == 0) for (Vec3 c : a.pts) { Hits.circle(a.l(), c, 2, a.dust()); Hits.circle(a.l(), c, 2.0 * k / a.total, el.part()); }
                })
                .once(a -> {
                    for (Vec3 c : a.pts) {
                        Hits.sound(a.l(), c, SoundEvents.EVOKER_CAST_SPELL, 1f, 0.7f);
                        Effects.burst(a.l(), c.add(0, 0.6, 0), el.part(), 24, 0.8, 0.05);
                        for (LivingEntity e : Hits.round(a.t, c, 2, 2.5)) if (a.hit(e)) { el.touch(e); Hits.effect(e, MobEffects.SLOWNESS, 45, 5); }
                    }
                });
    }

    /** 9 Zeitblase: verlangsamt alles darin, platzt am Ende. */
    public static Move timeBubble(int cd, double r) {
        return move(cd, 16, 2, 18, 0xC9B6FF).dmg(1.1).late(0)
                .begin(a -> a.sound(SoundEvents.BEACON_DEACTIVATE, 1.4f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 c = a.aim;
                    Parts.Prop core = Parts.prop(a.l(), c.add(0, 1.6, 0), Items.CLOCK, 0.9f, 140);
                    double f = a.m.f;
                    Hits.over(a.t, 5, 22, i -> {
                        ServerLevel l = a.l();
                        Hits.circle(l, c, r, ParticleTypes.END_ROD);
                        for (LivingEntity e : Hits.round(a.t, c, r, 3)) { Hits.effect(e, MobEffects.SLOWNESS, 12, 4); Hits.effect(e, MobEffects.MINING_FATIGUE, 12, 2); }
                        if (i % 4 == 0) Hits.sound(l, c, SoundEvents.NOTE_BLOCK_HAT.value(), 1f, 0.6f + i * 0.04f);
                        if (i >= 20) {
                            core.remove();
                            Hits.sound(l, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4f, 0.6f);
                            Effects.burst(l, c.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 50, r / 2, 0.1);
                            for (LivingEntity e : Hits.round(a.t, c, r, 3)) Hits.hit(a.t, e, f);
                            return false;
                        }
                        return true;
                    });
                });
    }

    /** 10 Minen: liegen sichtbar, schlagen bei Naehe nach kurzem Piepen aus. */
    public static Move mines(int cd, int n, Block look) {
        return move(cd, 12, 3, 18, 0xFF3030).dmg(1.1).free()
                .begin(a -> a.sound(SoundEvents.DISPENSER_LAUNCH, 1f, 0.8f))
                .once(a -> {
                    for (int i = 0; i < n; i++) {
                        Vec3 c = Hits.free(a.l(), a.pos(), a.aim.add((a.rnd().nextDouble() - 0.5) * 9, 0, (a.rnd().nextDouble() - 0.5) * 9));
                        mine(a.t, c, look, a.m.f);
                    }
                });
    }

    private static void mine(Tracked t, Vec3 c, Block look, double f) {
        ServerLevel l = t.level();
        Parts.Prop p = Parts.prop(l, c.add(0, 0.25, 0), look.defaultBlockState(), 0.5f, 260).spin(0.4f);
        int[] lit = {-1};
        Hits.over(t, 4, 62, i -> {
            if (lit[0] < 0) {
                if (i % 5 == 0) Hits.circle(l, c, 1.5, Effects.dust(0xFF3030, 0.8f));
                if (i > 6 && !Hits.round(t, c, 1.6, 2).isEmpty()) { lit[0] = i; Hits.sound(l, c, SoundEvents.TNT_PRIMED, 1f, 1.6f); }
            } else {
                Hits.circle(l, c, 2.4, ParticleTypes.FLAME);
                if (i - lit[0] >= 3) { p.remove(); Hits.blast(t, c, 2.4, f, 0.7); return false; }
            }
            if (i >= 60) { p.remove(); return false; }
            return true;
        });
    }

    /** 11 Verfolgerkugeln: langsam, zerplatzen an Waenden. */
    public static Move seekers(int cd, Elem el, int n, Block look) {
        return move(cd, 14, 3, 24, el.rgb).dmg(0.9).blind()
                .begin(a -> a.sound(SoundEvents.SHULKER_SHOOT, 1f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) { Vec3 m = Moves.muzzle(a); a.l().sendParticles(el.part(), m.x, m.y + 0.6, m.z, 3, 0.3, 0.3, 0.3, 0.02); } })
                .once(a -> {
                    List<ServerPlayer> ps = Hits.players(a.t, 26);
                    for (int i = 0; i < n; i++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -60 + 120.0 * i / (n - 1));
                        LivingEntity who = ps.isEmpty() ? a.foe : ps.get(i % ps.size());
                        new Hits.Shot(a.t, Moves.muzzle(a).add(0, 0.5, 0), d.add(0, 0.25, 0).normalize().scale(0.34), a.m.f)
                                .trail(el.part()).look(look.defaultBlockState(), 0.35f).home(who, 0.12).life(150).size(0.8)
                                .on((t, e) -> el.touch(e)).go();
                    }
                });
    }

    /** 12 Wand, die durch den Raum rollt, mit einer Luecke (Flut, Stampede, Feuerwand). */
    public static Move wall(int cd, Elem el, double width, double gap, Block look) {
        return move(cd, 20, 3, 22, el.rgb).dmg(1.4).rest(18)
                .begin(a -> { a.sound(SoundEvents.RAVAGER_ROAR, 1.3f, 0.6f); a.n = (a.rnd().nextDouble() - 0.5) * (width - gap); })
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    Vec3 side = Hits.turn(a.dir, 90), b = a.pos().add(0, 0.2, 0);
                    for (double w = -width / 2; w <= width / 2; w += 0.7) {
                        boolean open = Math.abs(w - a.n) < gap / 2;
                        Hits.dot(a.l(), open ? ParticleTypes.HAPPY_VILLAGER : a.dust(), b.x + side.x * w, b.y, b.z + side.z * w);
                    }
                    Vec3 g = b.add(side.scale(a.n));
                    Effects.line(a.l(), g, g.add(a.dir.scale(14)), ParticleTypes.HAPPY_VILLAGER, 1.4);
                })
                .once(a -> {
                    Vec3 start = a.pos(), dir = a.dir, side = Hits.turn(dir, 90);
                    double open = a.n, f = a.m.f;
                    List<Parts.Prop> ps = new ArrayList<>();
                    List<Double> at = new ArrayList<>();
                    for (double w = -width / 2; w <= width / 2; w += 2) if (Math.abs(w - open) >= gap / 2) {
                        ps.add(Parts.prop(a.l(), start.add(side.scale(w)).add(0, 0.8, 0), look.defaultBlockState(), 1.2f, 70).spin(0.9f));
                        at.add(w);
                    }
                    Hits.over(a.t, 1, 44, i -> {
                        Vec3 c = start.add(dir.scale(i * 0.55));
                        ServerLevel l = a.l();
                        for (int j = 0; j < ps.size(); j++) ps.get(j).move(c.add(side.scale(at.get(j))).add(0, 0.8, 0));
                        if (i % 2 == 0) {
                            for (double w = -width / 2; w <= width / 2; w += 1) {
                                if (Math.abs(w - open) < gap / 2) continue;
                                Vec3 q = c.add(side.scale(w));
                                l.sendParticles(el.part(), q.x, q.y + 0.8, q.z, 1, 0.2, 0.6, 0.2, 0.01);
                            }
                            Vec3 left = c.subtract(side.scale(width / 2)).subtract(dir.scale(0.6));
                            for (LivingEntity e : Hits.lane(a.t, left, side, width, 0.9, 3)) {
                                double w = e.position().subtract(c).dot(side);
                                if (Math.abs(w - open) < gap / 2 || !a.t.ready("wall" + e.getId(), 20)) continue;
                                if (Hits.hit(a.t, e, f)) { el.touch(e); Hits.push(e, dir.scale(0.9).add(0, 0.4, 0)); }
                            }
                        }
                        if (i % 8 == 0) Hits.sound(l, c, el.snd(), 1.2f, 0.6f);
                        if (i >= 42) { for (Parts.Prop p : ps) p.remove(); return false; }
                        return true;
                    });
                });
    }

    private static void vanish(Tracked t, boolean on) {
        if (!t.mem.containsKey("ghost")) {
            if (on) t.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false));
            else t.mob.removeEffect(MobEffects.INVISIBILITY);
        }
        Parts.hide(t, on);
    }

    /** 13 Unsichtbar anschleichen, Sprungangriff von hinten. */
    public static Move stalk(int cd) {
        return move(cd, 10, 3, 18, 0x555555).dmg(1.7).blind().free()
                .begin(a -> { a.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.8f); Effects.burst(a.l(), mid(a.mob()), ParticleTypes.SMOKE, 25, 0.4, 0.03); vanish(a.t, true); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    int lurk = 34;
                    if (k < lurk) {
                        if (k % 6 == 0) Effects.burst(a.l(), a.pos().add(0, 0.1, 0), ParticleTypes.SMOKE, 2, 0.15, 0);
                        return true;
                    }
                    if (k == lurk) {
                        Vec3 look = a.foe.getLookAngle().multiply(1, 0, 1);
                        Vec3 behind = a.foe.position().subtract((look.lengthSqr() < 0.01 ? a.dir : look.normalize()).scale(2.4));
                        Vec3 p = Hits.free(a.l(), a.foe.position(), behind);
                        a.mob().teleportTo(p.x, p.y, p.z);
                        vanish(a.t, false);
                        a.sound(SoundEvents.WARDEN_TENDRIL_CLICKS, 1.2f, 1.4f);
                        Effects.burst(a.l(), p.add(0, 1, 0), ParticleTypes.SMOKE, 20, 0.3, 0.03);
                    }
                    if (k < lurk + 10) {
                        a.aimAt();
                        Moves.face(a.t, a.dir);
                        Moves.root(a.t, true);
                        if (k % 3 == 0) Hits.arc(a.l(), a.pos(), a.dir, 2.6, 120, a.dust());
                        return true;
                    }
                    Moves.swing(a.t);
                    a.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.7f);
                    Hits.push(a.mob(), a.dir.scale(0.5).add(0, 0.1, 0));
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, 3, 130, 2.5)) a.hit(e);
                    return false;
                })
                .end(a -> vanish(a.t, false));
    }

    /** 14 Wandernde Wirbel, die hochreissen. */
    public static Move tornado(int cd, Elem el, int n) {
        return move(cd, 16, 2, 22, el.rgb).dmg(0.6).blind()
                .begin(a -> a.sound(SoundEvents.BREEZE_WHIRL, 1.3f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 2.2, el.part()); })
                .once(a -> {
                    for (int i = 0; i < n; i++) {
                        Vec3[] c = {a.pos().add(Hits.turn(a.dir, -50 + (n == 1 ? 50 : 100.0 * i / (n - 1))).scale(2.5))};
                        int s = i;
                        Hits.over(a.t, 2, 70, k -> {
                            ServerPlayer p = null;
                            for (ServerPlayer q : Hits.players(a.t, 30)) if (p == null || q.position().distanceToSqr(c[0]) < p.position().distanceToSqr(c[0])) p = q;
                            Vec3 d = p == null ? new Vec3(1, 0, 0) : Hits.turn(Hits.flat(c[0], p.position()), Math.sin(k * 0.2 + s) * 60);
                            Vec3 nx = Hits.free(a.l(), c[0], c[0].add(d.scale(0.42)));
                            c[0] = nx;
                            ServerLevel l = a.l();
                            for (int j = 0; j < 5; j++) {
                                double h = j * 0.55, ang = k * 0.7 + j * 1.3, r = 0.4 + h * 0.35;
                                Hits.dot(l, j % 2 == 0 ? el.part() : ParticleTypes.CLOUD, nx.x + Math.cos(ang) * r, nx.y + 0.2 + h, nx.z + Math.sin(ang) * r);
                            }
                            if (k % 5 == 0) for (LivingEntity e : Hits.round(a.t, nx, 1.5, 3)) {
                                if (a.t.ready("torn" + e.getId(), 18) && Hits.hit(a.t, e, a.m.f)) { el.touch(e); Hits.push(e, new Vec3((a.rnd().nextDouble() - 0.5) * 0.6, 0.85, (a.rnd().nextDouble() - 0.5) * 0.6)); }
                            }
                            return true;
                        });
                    }
                });
    }

    /** 15 Regenfelder (Saeure, Blut, Feuer). */
    public static Move rain(int cd, Elem el, int n) {
        return move(cd, 16, 2, 24, el.rgb).dmg(0.45).blind()
                .begin(a -> {
                    a.sound(SoundEvents.WITCH_THROW, 1.2f, 0.6f);
                    List<ServerPlayer> ps = Hits.players(a.t, 26);
                    for (int i = 0; i < n; i++) {
                        Vec3 b = ps.isEmpty() ? a.aim : ps.get(i % ps.size()).position();
                        a.pts.add(i < ps.size() ? b : Hits.free(a.l(), b, b.add((a.rnd().nextDouble() - 0.5) * 9, 0, (a.rnd().nextDouble() - 0.5) * 9)));
                    }
                })
                .wind((a, k) -> { if (k % 4 == 0) for (Vec3 c : a.pts) Hits.circle(a.l(), c, 2.6, a.dust()); })
                .once(a -> { for (Vec3 c : a.pts) field(a.t, c, 2.6, el, a.m.f, 100); });
    }

    /** Gefahrenfeld am Boden; laeuft auch nach dem Tod des Mobs zu Ende. */
    static void field(Tracked t, Vec3 c, double r, Elem el, double f, int ticks) {
        ServerLevel l = t.level();
        int[] i = {0};
        Tasks.repeat(1, 5, s -> {
            if (i[0]++ * 5 >= ticks) return false;
            Hits.fill(l, c, r, el.part(), 5);
            if (i[0] % 2 == 0) Hits.circle(l, c, r, el.dust());
            if (i[0] % 2 == 0) for (LivingEntity e : Hits.round(t, c, r, 1.6)) if (Hits.hit(t, e, f)) el.touch(e);
            return true;
        });
    }

    /** 16 Schallwelle: geradeaus, durchdringt Ruestung, nicht Waende. */
    public static Move sonic(int cd, double len) {
        return move(cd, 18, 3, len * 0.9, 0x2BD9D9).dmg(1.3).rest(16)
                .begin(a -> a.sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, 1.3f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.9, a.dust()); })
                .once(a -> {
                    Vec3 s = Moves.muzzle(a), e = Hits.ray(a.l(), s, a.dir, len);
                    Effects.line(a.l(), s, e, ParticleTypes.SONIC_BOOM, 1.3);
                    a.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 1f);
                    for (LivingEntity v : Hits.lane(a.t, a.pos(), a.dir, e.distanceTo(s), 0.9, 3)) {
                        if (Hits.magic(a.t, v, a.m.f)) Hits.push(v, a.dir.scale(1.1).add(0, 0.35, 0));
                    }
                });
    }

    /** 17 Ruestungsbruch: wuchtiger Schlag, halbiert kurz die Ruestung. */
    public static Move sunder(int cd, double r) {
        return move(cd, 18, 0, r, 0xFFB000).dmg(1.6).rest(18)
                .begin(a -> a.sound(SoundEvents.ANVIL_USE, 0.9f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), 80, a.dust()); })
                .once(a -> {
                    a.sound(SoundEvents.ANVIL_LAND, 1f, 0.7f);
                    Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), 80, ParticleTypes.CRIT);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r + a.reach(), 85, 3.5)) if (a.hit(e)) { breakArmor(e, 160); Hits.knock(e, a.pos(), 0.9, 0.4); }
                });
    }

    private static final Map<UUID, Long> BROKEN = new HashMap<>();

    static void breakArmor(LivingEntity e, int ticks) {
        AttributeInstance i = e.getAttribute(Attributes.ARMOR);
        if (i == null) return;
        if (!i.hasModifier(SUNDER)) i.addTransientModifier(new AttributeModifier(SUNDER, -0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        BROKEN.put(e.getUUID(), Tasks.tick + ticks);
        if (e.level() instanceof ServerLevel l) Effects.sound(l, e, SoundEvents.SHIELD_BREAK.value(), 1f, 0.8f);
        Tasks.later(ticks + 1, () -> {
            Long u = BROKEN.get(e.getUUID());
            if (u != null && Tasks.tick < u) return;
            BROKEN.remove(e.getUUID());
            i.removeModifier(SUNDER);
        });
    }

    /** 18 Nova beim Phasenwechsel: unverwundbar laden, dann Ringe nach aussen. */
    public static Move nova(Elem el, double r) {
        return move(400, 26, 0, 99, el.rgb).dmg(1.5).rest(14).still().blind()
                .begin(a -> { Hits.shield(a.t, "nova", true); a.sound(SoundEvents.WARDEN_ROAR, 1.5f, 0.7f); })
                .wind((a, k) -> {
                    if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), r, a.dust()); Hits.circle(a.l(), a.pos(), r * k / a.total, el.part()); }
                })
                .strike((a, k) -> {
                    if (k == 0) {
                        Hits.blast(a.t, a.pos(), r, a.m.f, 1.3);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), r, 4)) el.touch(e);
                        a.from = a.pos();
                    }
                    double rad = r + k * 0.5;
                    if (rad > r + 7) return false;
                    if (k % 2 == 0) {
                        Hits.circle(a.l(), a.from, rad, el.part());
                        for (LivingEntity e : Hits.round(a.t, a.from, rad + 0.6, 0.55)) {
                            if (e.position().subtract(a.from).horizontalDistance() > rad - 0.9 && a.t.ready("quake" + e.getId(), 20)) a.hit(e, 0.5);
                        }
                    }
                    return true;
                })
                .end(a -> Hits.shield(a.t, "nova", false));
    }

    /** 19 Todeszaehler: genug Schaden in der Zeit unterbricht und betaeubt, sonst trifft es alle in Sicht. */
    public static Move doom(int cd, Elem el, double frac, int seconds) {
        return move(cd, 12, 0, 30, el.rgb).dmg(2.6).rest(26).still().blind()
                .begin(a -> { a.n = a.t.hpFrac(); a.sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.6f, 0.5f); })
                .strike((a, k) -> {
                    int len = seconds * 20;
                    double left = frac - (a.n - a.t.hpFrac());
                    if (left <= 0) { Hits.stun(a.t, 90); return false; }
                    ServerLevel l = a.l();
                    if (k % 5 == 0) {
                        // Der Ring zeigt, wie viel Schaden noch fehlt; das Licht am Kopf, wie viel Zeit.
                        Hits.circle(l, a.pos(), 1 + 5 * left / frac, a.dust());
                        Vec3 h = a.pos().add(0, a.mob().getBbHeight() + 0.8, 0);
                        l.sendParticles(el.part(), h.x, h.y, h.z, 2 + k * 14 / len, 0.2 + 0.5 * k / len, 0.2, 0.2 + 0.5 * k / len, 0.01);
                    }
                    if (k % Math.max(4, 20 - k * 16 / len) == 0) a.sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.4f, 0.5f + 1.2f * k / len);
                    if (k < len) return true;
                    a.sound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f);
                    Hits.fill(l, a.pos(), 14, el.part(), 120);
                    Effects.burst(l, mid(a.mob()), ParticleTypes.EXPLOSION_EMITTER, 2, 1, 0);
                    for (ServerPlayer p : Hits.players(a.t, 26)) {
                        if (a.mob().hasLineOfSight(p) && a.hit(p)) { el.touch(p); Hits.knock(p, a.pos(), 1.2, 0.6); }
                    }
                    return false;
                });
    }

    /** 20 Zurueckspulen: heilt sich, wenn es nicht unterbrochen wird. */
    public static Move rewind(int cd, double frac, int seconds, double heal) {
        return move(cd, 12, 0, 30, 0xFFD75E).rest(20).still().blind().below(0.8)
                .begin(a -> { a.n = a.t.hpFrac(); a.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5f, 0.7f); })
                .strike((a, k) -> {
                    int len = seconds * 20;
                    double left = frac - (a.n - a.t.hpFrac());
                    if (left <= 0) { Hits.stun(a.t, 80); return false; }
                    if (k % 4 == 0) {
                        double ang = -k * 0.2;
                        for (int i = 0; i < 12; i++) {
                            double q = ang + Math.PI * 2 * i / 12;
                            Hits.dot(a.l(), a.dust(), a.pos().x + Math.cos(q) * (1 + 3 * left / frac), a.pos().y + 1.2, a.pos().z + Math.sin(q) * (1 + 3 * left / frac));
                        }
                        a.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.2f, 1.6f - k * 0.8f / len);
                    }
                    if (k < len) return true;
                    a.mob().heal((float) (a.mob().getMaxHealth() * heal));
                    Effects.burst(a.l(), mid(a.mob()), ParticleTypes.TOTEM_OF_UNDYING, 50, 0.6, 0.4);
                    a.sound(SoundEvents.TOTEM_USE, 0.9f, 1.2f);
                    return false;
                });
    }

    /** 21 Ringe aus Geschossen, jede Welle versetzt. */
    public static Move ringShot(int cd, Elem el, int n, int waves) {
        return move(cd, 14, 0, 20, el.rgb).dmg(0.75).still().blind()
                .begin(a -> a.sound(SoundEvents.BREEZE_CHARGE, 1.3f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 1.4 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    if (k % 14 == 0) {
                        Vec3 c = a.pos().add(0, 0.9, 0);
                        double off = k / 14 * 180.0 / n;
                        for (int i = 0; i < n; i++) {
                            Vec3 d = Hits.turn(new Vec3(1, 0, 0), off + 360.0 * i / n);
                            new Hits.Shot(a.t, c.add(d.scale(a.reach() + 0.3)), d.scale(0.42), a.m.f).trail(el.part()).life(50).on((t, e) -> el.touch(e)).go();
                        }
                        a.sound(el.snd(), 1.1f, 0.8f);
                    }
                    return k < (waves - 1) * 14;
                });
    }

    /** 22 Drehende Geschoss-Spirale. */
    public static Move spiral(int cd, Elem el, int arms, int ticks) {
        return move(cd, 14, 0, 20, el.rgb).dmg(0.6).still().blind()
                .begin(a -> { a.sound(SoundEvents.BREEZE_CHARGE, 1.3f, 0.8f); a.n = a.rnd().nextInt(360); a.o = a.rnd().nextBoolean() ? 11.0 : -11.0; })
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 1.4 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    if (k % 3 == 0) {
                        a.n += (double) a.o;
                        Vec3 c = a.pos().add(0, 0.9, 0);
                        for (int i = 0; i < arms; i++) {
                            Vec3 d = Hits.turn(new Vec3(1, 0, 0), a.n + 360.0 * i / arms);
                            new Hits.Shot(a.t, c.add(d.scale(a.reach() + 0.3)), d.scale(0.4), a.m.f).trail(el.part()).life(46).go();
                        }
                        if (k % 12 == 0) a.sound(el.snd(), 0.8f, 1.1f);
                    }
                    return k < ticks;
                });
    }

    /** 23 Treibsand: zieht zur Mitte und bremst. */
    public static Move quicksand(int cd, Elem el, double r) {
        return move(cd, 18, 2, 18, el.rgb).dmg(0.5).late(0)
                .begin(a -> a.sound(SoundEvents.SAND_BREAK, 1.4f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 c = a.aim;
                    double f = a.m.f;
                    Hits.over(a.t, 5, 24, i -> {
                        Hits.circle(a.l(), c, r * (1 - (i % 5) / 5.0), el.dust());
                        for (LivingEntity e : Hits.round(a.t, c, r, 1.5)) {
                            Hits.effect(e, MobEffects.SLOWNESS, 10, 2);
                            Vec3 d = Hits.flat(e.position(), c);
                            if (e.position().subtract(c).horizontalDistance() > 0.8) Hits.tug(e, d.scale(0.16));
                            else if (a.t.ready("sand" + e.getId(), 12)) Hits.hit(a.t, e, f);
                        }
                        return true;
                    });
                });
    }

    /** 24 Blick: wer hinsieht, wenn sich das Auge oeffnet, wird getroffen. */
    public static Move gaze(int cd) {
        return move(cd, 24, 2, 24, 0xF4E04D).dmg(1.3).rest(16)
                .begin(a -> a.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1f, 1.4f))
                .wind((a, k) -> {
                    Vec3 h = a.pos().add(0, a.mob().getBbHeight() + 0.6, 0);
                    if (k % 3 == 0) {
                        double r = 0.3 + 1.2 * k / a.total;
                        Vec3 side = Hits.turn(a.dir, 90);
                        for (int i = 0; i < 16; i++) {
                            double q = Math.PI * 2 * i / 16;
                            Hits.dot(a.l(), a.dust(), h.x + side.x * Math.cos(q) * r, h.y + Math.sin(q) * r * 0.6, h.z + side.z * Math.cos(q) * r);
                        }
                        Hits.dot(a.l(), ParticleTypes.END_ROD, h.x, h.y, h.z);
                    }
                    if (k % 8 == 0) a.sound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.2f, 0.6f + k * 0.04f);
                })
                .once(a -> {
                    Vec3 h = a.pos().add(0, a.mob().getBbHeight() + 0.6, 0);
                    Effects.burst(a.l(), h, ParticleTypes.END_ROD, 40, 0.3, 0.25);
                    a.sound(SoundEvents.ILLUSIONER_CAST_SPELL, 1.4f, 0.6f);
                    for (ServerPlayer p : Hits.players(a.t, 24)) {
                        Vec3 to = h.subtract(p.getEyePosition()).normalize();
                        if (p.getLookAngle().dot(to) > 0.5 && Hits.clear(a.l(), h, p.getEyePosition()) && Hits.magic(a.t, p, a.m.f)) {
                            Hits.effect(p, MobEffects.BLINDNESS, 70, 0);
                            Hits.effect(p, MobEffects.SLOWNESS, 50, 2);
                        }
                    }
                });
    }

    /** 25 Schlaege der Glocke: heller Ton mit roten Ringen = stillstehen, dunkler Ton mit gruenen Ringen = bewegen. */
    public static Move stillness(int cd, int tolls) {
        return move(cd, 10, 0, 24, 0xFFC94D).dmg(1.3).rest(18).still().blind()
                .strike((a, k) -> {
                    int per = 34, s = k % per;
                    if (k >= tolls * per) return false;
                    if (s == 0) {
                        a.o = a.rnd().nextBoolean();
                        a.sound(SoundEvents.BELL_BLOCK, 2f, (boolean) a.o ? 1.4f : 0.5f);
                    }
                    boolean freeze = (boolean) a.o;
                    if (s < 24 && s % 4 == 0) {
                        int c = freeze ? 0xFF2020 : 0x30E060;
                        for (ServerPlayer p : Hits.players(a.t, 26)) Hits.circle(a.l(), p.position(), freeze ? 0.8 : 0.8 + s * 0.06, Effects.dust(c, 1f));
                        Hits.circle(a.l(), a.pos(), 1.6 + a.reach(), Effects.dust(c, 1.5f));
                    }
                    if (s == 24) {
                        Map<UUID, Vec3> at = new HashMap<>();
                        for (ServerPlayer p : Hits.players(a.t, 26)) at.put(p.getUUID(), p.position());
                        boolean f = freeze;
                        double dmg = a.m.f;
                        Hits.after(a.t, 7, () -> {
                            a.sound(SoundEvents.BELL_RESONATE, 1.4f, 1f);
                            for (ServerPlayer p : Hits.players(a.t, 28)) {
                                Vec3 o = at.get(p.getUUID());
                                if (o == null) continue;
                                double moved = p.position().distanceTo(o);
                                if (f ? moved > 0.35 : moved < 0.35) {
                                    if (Hits.hit(a.t, p, dmg)) { Effects.burst(a.l(), mid(p), ParticleTypes.CRIT, 20, 0.3, 0.2); Hits.effect(p, MobEffects.NAUSEA, 60, 0); }
                                }
                            }
                        });
                    }
                    return true;
                });
    }

    /** 26 Platztausch mit einem Spieler. */
    public static Move swap(int cd) {
        return move(cd, 16, 4, 20, 0xB04CFF).rest(2)
                .begin(a -> a.sound(SoundEvents.ENDERMAN_STARE, 1f, 1.2f))
                .wind((a, k) -> {
                    if (k % 4 != 0 || !a.alive()) return;
                    Hits.circle(a.l(), a.pos(), 1.2, a.dust());
                    Hits.circle(a.l(), a.foe.position(), 1.2, a.dust());
                })
                .once(a -> {
                    if (!a.alive() || !a.mob().hasLineOfSight(a.foe)) return;
                    Vec3 m = a.pos(), p = a.foe.position();
                    a.mob().teleportTo(p.x, p.y, p.z);
                    a.foe.teleportTo(m.x, m.y, m.z);
                    a.sound(SoundEvents.ENDERMAN_TELEPORT, 1.2f, 0.7f);
                    Effects.burst(a.l(), m.add(0, 1, 0), ParticleTypes.PORTAL, 40, 0.4, 0.5);
                    Effects.burst(a.l(), p.add(0, 1, 0), ParticleTypes.PORTAL, 40, 0.4, 0.5);
                });
    }

    /** 27 Brandmal: gezeichnete Spieler explodieren nach drei Sekunden, also Abstand halten. */
    public static Move markBomb(int cd, Elem el, int n) {
        return move(cd, 12, 0, 24, el.rgb).dmg(1.1).blind().free()
                .begin(a -> a.sound(SoundEvents.WITHER_SHOOT, 1f, 1.4f))
                .once(a -> {
                    List<ServerPlayer> ps = new ArrayList<>(Hits.players(a.t, 26));
                    double f = a.m.f;
                    for (int j = 0; j < n && !ps.isEmpty(); j++) {
                        ServerPlayer p = ps.remove(a.rnd().nextInt(ps.size()));
                        Hits.effect(p, MobEffects.GLOWING, 64, 0);
                        Hits.over(a.t, 3, 22, i -> {
                            if (!Hits.fighter(p) || p.level() != a.mob().level()) return false;
                            Hits.circle(a.l(), p.position(), 3.2, i % 2 == 0 ? el.part() : el.dust());
                            if (i % Math.max(1, 5 - i / 5) == 0) Hits.sound(a.l(), p.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 0.8f + i * 0.05f);
                            if (i < 20) return true;
                            Hits.blast(a.t, p.position(), 3.2, f, 0.9);
                            return false;
                        });
                    }
                });
    }

    /** 28 Polung: der Raum teilt sich in zwei Farben, jeder muss auf seine. */
    public static Move polarity(int cd, int first, int second, double r) {
        return move(cd, 44, 0, r * 1.4, first).dmg(1.8).rest(20).still().blind()
                .begin(a -> {
                    a.dir = Hits.turn(new Vec3(1, 0, 0), a.rnd().nextInt(360));
                    a.foe = null;
                    Map<UUID, Boolean> who = new HashMap<>();
                    boolean side = a.rnd().nextBoolean();
                    for (ServerPlayer p : Hits.players(a.t, r * 1.5)) { who.put(p.getUUID(), side); side = !side; }
                    a.o = who;
                    a.sound(SoundEvents.LODESTONE_COMPASS_LOCK, 1.6f, 0.7f);
                })
                .wind((a, k) -> {
                    if (k % 4 != 0) return;
                    ServerLevel l = a.l();
                    Vec3 c = a.pos(), s = Hits.turn(a.dir, 90);
                    Effects.line(l, c.subtract(s.scale(r)).add(0, 0.3, 0), c.add(s.scale(r)).add(0, 0.3, 0), ParticleTypes.END_ROD, 1.2);
                    for (int i = 0; i < 36; i++) {
                        double q = l.getRandom().nextDouble() * Math.PI * 2, d = 1.5 + l.getRandom().nextDouble() * r;
                        Vec3 p = c.add(Math.cos(q) * d, 0.2, Math.sin(q) * d);
                        Hits.dot(l, Effects.dust(p.subtract(c).dot(a.dir) > 0 ? first : second, 1.6f), p.x, p.y, p.z);
                    }
                    for (ServerPlayer p : Hits.players(a.t, r * 1.5)) {
                        Boolean b = ((Map<?, ?>) a.o).get(p.getUUID()) instanceof Boolean x ? x : null;
                        if (b == null) continue;
                        for (int i = 0; i < 6; i++) {
                            double q = Math.PI * 2 * i / 6 + k * 0.1;
                            Hits.dot(l, Effects.dust(b ? first : second, 1.3f), p.getX() + Math.cos(q) * 0.5, p.getY() + 2.2, p.getZ() + Math.sin(q) * 0.5);
                        }
                    }
                    if (k % 12 == 0) a.sound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.4f, 0.7f + k * 0.02f);
                })
                .once(a -> {
                    a.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4f, 0.9f);
                    for (ServerPlayer p : Hits.players(a.t, r * 1.5)) {
                        if (!(((Map<?, ?>) a.o).get(p.getUUID()) instanceof Boolean b)) continue;
                        if ((p.position().subtract(a.pos()).dot(a.dir) > 0) != b) {
                            Effects.burst(a.l(), mid(p), ParticleTypes.ELECTRIC_SPARK, 40, 0.5, 0.3);
                            if (a.hit(p)) Hits.effect(p, MobEffects.SLOWNESS, 40, 3);
                        } else Effects.burst(a.l(), mid(p), ParticleTypes.HAPPY_VILLAGER, 10, 0.4, 0);
                    }
                });
    }

    /** 29 Zielschuss: Laserlinie verfolgt, rastet ein, trifft. */
    public static Move snipe(int cd) {
        return move(cd, 20, 5, 28, 0xFF2020).dmg(1.5).rest(12).late(6)
                .begin(a -> a.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.2f, 0.7f))
                .wind((a, k) -> {
                    if (k % 2 != 0) return;
                    Vec3 s = Moves.muzzle(a), v = a.aim.add(0, 1, 0).subtract(s).normalize();
                    Effects.line(a.l(), s, Hits.ray(a.l(), s, v, 28), k > a.total - 7 ? ParticleTypes.ELECTRIC_SPARK : Effects.dust(0xFF2020, 0.6f), 0.8);
                })
                .once(a -> {
                    Vec3 s = Moves.muzzle(a), v = a.aim.add(0, 1, 0).subtract(s).normalize(), e = Hits.ray(a.l(), s, v, 28);
                    Effects.line(a.l(), s, e, ParticleTypes.CRIT, 0.35);
                    a.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4f, 1.4f);
                    for (LivingEntity x : Hits.lane(a.t, a.pos(), Hits.flat(s, e), e.distanceTo(s), 0.4, 3)) {
                        if (x.getBoundingBox().inflate(0.35).clip(s, e).isPresent() && a.hit(x)) Hits.knock(x, a.pos(), 0.6, 0.2);
                    }
                });
    }

    /** 30 Wurf im Bogen, Einschlag wird angezeigt. */
    public static Move lob(int cd, Elem el, int n, double r, Block look) {
        return move(cd, 14, 3, 18, el.rgb).dmg(1.1).late(0)
                .begin(a -> a.sound(SoundEvents.DISPENSER_LAUNCH, 1f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 s = Moves.muzzle(a).add(0, 0.4, 0);
                    for (int i = 0; i < n; i++) {
                        Vec3 c = i == 0 ? Hits.ground(a.l(), a.aim) : Hits.free(a.l(), a.aim, a.aim.add((a.rnd().nextDouble() - 0.5) * 8, 0, (a.rnd().nextDouble() - 0.5) * 8));
                        throwAt(a.t, s, c, 18 + i * 3, el, r, a.m.f, look);
                    }
                    a.sound(SoundEvents.WITCH_THROW, 1f, 0.7f);
                });
    }

    private static void throwAt(Tracked t, Vec3 s, Vec3 c, int ticks, Elem el, double r, double f, Block look) {
        Parts.Prop p = Parts.prop(t.level(), s, look.defaultBlockState(), 0.5f, ticks + 10).spin(0.9f);
        Hits.over(t, 1, ticks + 1, i -> {
            double q = i / (double) ticks;
            Vec3 at = s.add(c.subtract(s).scale(q)).add(0, Math.sin(q * Math.PI) * 3.2, 0);
            p.move(at);
            if (i % 4 == 0) { Hits.circle(t.level(), c, r, el.dust()); Hits.dot(t.level(), el.part(), at.x, at.y, at.z); }
            if (i < ticks) return true;
            p.remove();
            Effects.burst(t.level(), c.add(0, 0.4, 0), el.part(), 20, r / 2, 0.06);
            Hits.blast(t, c, r, f, 0.5);
            for (LivingEntity e : Hits.round(t, c, r, 2.5)) el.touch(e);
            return false;
        });
    }

    /** 31 Eingraben, unter das Ziel, hervorbrechen. */
    public static Move burrow(int cd, Elem el, double r) {
        return move(cd, 12, 2, 24, el.rgb).dmg(1.5).rest(18).blind()
                .begin(a -> { a.sound(SoundEvents.WARDEN_DIG, 1.2f, 1.1f); })
                .wind((a, k) -> { if (k % 2 == 0) Hits.fill(a.l(), a.pos(), 1 + a.reach(), el.dust(), 8); })
                .strike((a, k) -> {
                    if (k == 0) { Hits.shield(a.t, "burrow", true); vanish(a.t, true); a.n = 0; }
                    if (!a.alive()) return false;
                    int dig = 30;
                    if (k < dig) {
                        // Spur laeuft auf das Ziel zu.
                        Vec3 c = a.pos().add(a.foe.position().subtract(a.pos()).scale(k / (double) dig));
                        Vec3 g = Hits.ground(a.l(), c);
                        a.l().sendParticles(el.dust(), g.x, g.y + 0.2, g.z, 4, 0.4, 0.1, 0.4, 0.02);
                        if (k % 6 == 0) Hits.sound(a.l(), g, SoundEvents.SAND_BREAK, 1f, 0.6f);
                        a.aim = a.foe.position();
                        return true;
                    }
                    if (k < dig + 14) {
                        if (k % 3 == 0) Hits.circle(a.l(), a.aim, r, a.dust());
                        if (k == dig) Hits.sound(a.l(), a.aim, SoundEvents.WARDEN_EMERGE, 1.2f, 1.5f);
                        return true;
                    }
                    Vec3 p = Hits.ground(a.l(), a.aim);
                    a.mob().teleportTo(p.x, p.y, p.z);
                    Hits.shield(a.t, "burrow", false);
                    vanish(a.t, false);
                    Effects.burst(a.l(), p.add(0, 0.6, 0), el.dust(), 50, r / 2, 0.2);
                    Hits.sound(a.l(), p, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.7f);
                    for (LivingEntity e : Hits.round(a.t, p, r, 3)) if (a.hit(e)) { el.touch(e); Hits.push(e, new Vec3(0, 0.9, 0)); }
                    return false;
                })
                .end(a -> { Hits.shield(a.t, "burrow", false); vanish(a.t, false); });
    }

    /** 32 Sturmlauf: gerade Bahn, rennt er in eine Wand, ist er betaeubt. */
    public static Move trample(int cd, int runs, double len) {
        return move(cd, 16, 4, len, 0xFF7A1A).dmg(1.6).rest(12).late(4)
                .begin(a -> a.sound(SoundEvents.GOAT_PREPARE_RAM, 1.4f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.5 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    int go = (int) (len / 0.62), per = go + 14, s = k % per;
                    if (k >= runs * per - 14) return false;
                    if (s == 0) { a.from = a.pos(); a.sound(SoundEvents.RAVAGER_ROAR, 1.2f, 0.9f); }
                    if (s < go) {
                        Hits.push(a.mob(), new Vec3(a.dir.x * 0.75, Math.min(0.05, a.mob().getDeltaMovement().y), a.dir.z * 0.75));
                        Moves.face(a.t, a.dir);
                        if (s % 2 == 0) Effects.burst(a.l(), a.pos().add(0, 0.2, 0), ParticleTypes.POOF, 3, 0.4, 0.02);
                        if (s % 3 == 0) for (LivingEntity e : Hits.round(a.t, a.pos(), 1 + a.reach(), a.mob().getBbHeight())) {
                            if (a.t.ready("run" + e.getId(), 14) && a.hit(e)) Hits.push(e, a.dir.scale(1.1).add(0, 0.5, 0));
                        }
                        if (s > 4 && a.mob().horizontalCollision) {
                            Effects.burst(a.l(), a.pos().add(a.dir.scale(a.reach())).add(0, 1, 0), ParticleTypes.EXPLOSION, 3, 0.5, 0);
                            a.sound(SoundEvents.GOAT_RAM_IMPACT, 1.5f, 0.7f);
                            Hits.stun(a.t, 60);
                            return false;
                        }
                        return true;
                    }
                    if (a.alive() && s < per - 4) { a.aimAt(); Moves.face(a.t, a.dir); }
                    if (s % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 0.5 + a.reach(), a.dust());
                    return true;
                });
    }

    /** 33 Spiegelbilder: Trugbilder erscheinen, das Original tauscht den Platz. */
    public static Move mirrors(int cd, String echo, int n) {
        return move(cd, 14, 0, 22, 0xD0D0FF).rest(6).blind()
                .when((t, e) -> Hits.minions(t, echo) == 0)
                .begin(a -> a.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4f, 0.9f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 2.5, a.dust()); })
                .once(a -> {
                    Vec3 c = a.alive() ? a.foe.position() : a.pos();
                    int me = a.rnd().nextInt(n + 1);
                    double off = a.rnd().nextDouble() * 360;
                    for (int i = 0; i <= n; i++) {
                        Vec3 p = Hits.free(a.l(), c, c.add(Hits.turn(new Vec3(1, 0, 0), off + 360.0 * i / (n + 1)).scale(5)));
                        Effects.burst(a.l(), p.add(0, 1, 0), ParticleTypes.POOF, 16, 0.4, 0.03);
                        if (i == me) a.mob().teleportTo(p.x, p.y, p.z);
                        else Hits.call(a.t, echo, p, 0.45);
                    }
                    a.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4f, 0.8f);
                });
    }

    /** 34 Schildkuppel: unverwundbar, bis alle Pylone zerstoert sind; danach betaeubt. */
    public static Move dome(String pylon, int n, double r, int rgb) {
        return move(900, 14, 0, 99, rgb).rest(6).still().blind()
                .when((t, e) -> !Hits.minionsLeft(t, pylon))
                .begin(a -> a.sound(SoundEvents.CONDUIT_ACTIVATE, 1.6f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), r, a.dust()); })
                .once(a -> {
                    double off = a.rnd().nextDouble() * 360;
                    for (int i = 0; i < n; i++) Hits.call(a.t, pylon, a.pos().add(Hits.turn(new Vec3(1, 0, 0), off + 360.0 * i / n).scale(r)), 0.45);
                    if (!Hits.minionsLeft(a.t, pylon)) return;
                    Hits.shield(a.t, "dome", true);
                    Tracked t = a.t;
                    ParticleOptions dust = a.dust();
                    Hits.over(t, 8, 226, i -> {
                        List<Tracked> ps = Hits.minionList(t, pylon);
                        // Nach 90 Sekunden zerfallen unerreichbare Pylone von selbst.
                        if (i >= 224) { for (Tracked p : ps) p.mob.discard(); ps = List.of(); }
                        if (ps.isEmpty()) {
                            Hits.shield(t, "dome", false);
                            Hits.sound(t.level(), t.mob.position(), SoundEvents.BEACON_DEACTIVATE, 1.6f, 0.9f);
                            Hits.stun(t, 70);
                            return false;
                        }
                        ServerLevel l = t.level();
                        for (Tracked p : ps) Effects.line(l, mid(p.mob), mid(t.mob), dust, 1.0);
                        Hits.circle(l, t.mob.position().add(0, t.mob.getBbHeight() * 0.5, 0), t.mob.getBbWidth() + 0.5, ParticleTypes.END_ROD);
                        return true;
                    });
                });
    }

    /** 35 Diener rufen. */
    public static Move summon(int cd, String id, int n, int max) {
        return move(cd, 14, 0, 26, 0x8040C0).rest(6).blind()
                .when((t, e) -> Hits.minions(t, id) < max)
                .begin(a -> a.sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1f, 0.8f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 2.6, ParticleTypes.LARGE_SMOKE); })
                .once(a -> {
                    int c = Math.min(n, max - Hits.minions(a.t, id));
                    for (int i = 0; i < c; i++) Hits.call(a.t, id, a.pos().add(Hits.turn(a.dir, 360.0 * i / Math.max(1, c)).scale(2.8 + a.reach())), 0.45);
                });
    }

    /** 36 Totems im Kreis (zerstoerbare Diener mit Wirkung). */
    public static Move totems(int cd, String id, int n, int max, double r) {
        return move(cd, 14, 0, 26, 0x60E080).rest(6).blind()
                .when((t, e) -> Hits.minions(t, id) < max)
                .begin(a -> a.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.2f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), r, a.dust()); })
                .once(a -> {
                    int c = Math.min(n, max - Hits.minions(a.t, id));
                    double off = a.rnd().nextInt(360);
                    for (int i = 0; i < c; i++) Hits.call(a.t, id, a.pos().add(Hits.turn(new Vec3(1, 0, 0), off + 360.0 * i / Math.max(1, c)).scale(r)), 0.45);
                });
    }

    /** 37 Blutopfer: zieht einen Diener heran und frisst ihn. Stirbt er vorher, ist der Herr betaeubt. */
    public static Move devour(int cd, double heal) {
        return move(cd, 8, 0, 30, 0xC01030).rest(8).still().blind().below(0.9)
                .when((t, e) -> Hits.minionsLeft(t, null))
                .begin(a -> {
                    List<Tracked> l = Hits.minionList(a.t, null);
                    Tracked best = null;
                    for (Tracked m : l) if (best == null || m.mob.distanceToSqr(a.mob()) > best.mob.distanceToSqr(a.mob())) best = m;
                    a.o = best;
                    a.sound(SoundEvents.WARDEN_SNIFF, 1.5f, 0.7f);
                })
                .strike((a, k) -> {
                    if (!(a.o instanceof Tracked m)) return false;
                    if (!m.mob.isAlive()) { Hits.stun(a.t, 50); return false; }
                    if (k % 3 == 0) zap(a.l(), mid(m.mob), mid(a.mob()), a.dust());
                    if (k == 0) { Hits.stun(m, 60); Hits.glow(m, 60); }
                    Vec3 d = a.pos().subtract(m.mob.position());
                    if (k % 2 == 0 && d.length() > 2) {
                        if (m.mob.isNoAi()) m.mob.move(net.minecraft.world.entity.MoverType.SELF, d.normalize().scale(0.3));
                        else Hits.push(m.mob, d.normalize().scale(0.35));
                    }
                    if (k < 44) return true;
                    Effects.burst(a.l(), mid(m.mob), ParticleTypes.DAMAGE_INDICATOR, 20, 0.4, 0.2);
                    m.mob.discard();
                    a.mob().heal((float) (a.mob().getMaxHealth() * heal));
                    a.mob().addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0, false, false));
                    a.sound(SoundEvents.GENERIC_EAT.value(), 1.4f, 0.5f);
                    return false;
                });
    }

    /** 38 Seelenkette: zwei Spieler muessen beisammen bleiben, ein einzelner muss weglaufen oder die Sicht brechen. */
    public static Move soulChain(int cd, int rgb) {
        return move(cd, 14, 0, 16, rgb).dmg(0.4)
                .begin(a -> a.sound(SoundEvents.CHAIN_PLACE, 1.3f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0 && a.alive()) zap(a.l(), mid(a.mob()), mid(a.foe), a.dust()); })
                .once(a -> {
                    List<ServerPlayer> ps = new ArrayList<>(Hits.players(a.t, 20));
                    double f = a.m.f;
                    ParticleOptions dust = a.dust();
                    if (ps.size() >= 2) {
                        ServerPlayer x = ps.remove(a.rnd().nextInt(ps.size())), y = ps.remove(a.rnd().nextInt(ps.size()));
                        Hits.over(a.t, 5, 28, i -> {
                            if (!Hits.fighter(x) || !Hits.fighter(y) || x.level() != y.level()) return false;
                            zap(a.l(), mid(x), mid(y), dust);
                            if (i % 2 == 0 && x.distanceToSqr(y) > 36) { Hits.magic(a.t, x, f); Hits.magic(a.t, y, f); Effects.sound(a.l(), x, SoundEvents.CHAIN_BREAK, 1f, 1.2f); }
                            return true;
                        });
                    } else if (a.alive()) {
                        LivingEntity x = a.foe;
                        Hits.over(a.t, 5, 24, i -> {
                            if (!Hits.prey(x) || x.distanceToSqr(a.mob()) > 14 * 14 || !a.mob().hasLineOfSight(x)) {
                                Effects.sound(a.l(), a.mob(), SoundEvents.CHAIN_BREAK, 1.2f, 0.8f);
                                return false;
                            }
                            zap(a.l(), mid(a.mob()), mid(x), dust);
                            if (i % 2 == 1 && Hits.magic(a.t, x, f)) a.mob().heal(a.mob().getMaxHealth() * 0.006f);
                            return true;
                        });
                    }
                });
    }

    /** 39 Spiegelpanzer: waehrend er leuchtet, kommt jeder Treffer zurueck. */
    public static Move reflect(int cd, int ticks) {
        return move(cd, 14, 0, 14, 0xFFFFFF).rest(10).still()
                .begin(a -> a.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f, 1.4f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.circle(a.l(), a.pos().add(0, 0.8, 0), a.reach() + 0.8, ParticleTypes.ENCHANTED_HIT); })
                .strike((a, k) -> {
                    if (k == 0) {
                        a.t.mem.put("reflect", a.t.age + ticks);
                        Hits.glow(a.t, ticks);
                        a.sound(SoundEvents.BEACON_ACTIVATE, 1.2f, 1.8f);
                    }
                    if (k % 5 == 0) for (int i = 0; i < 3; i++) Hits.circle(a.l(), a.pos().add(0, 0.3 + i * a.mob().getBbHeight() * 0.4, 0), a.reach() + 0.5, ParticleTypes.END_ROD);
                    return k < ticks;
                })
                .end(a -> a.t.mem.remove("reflect"));
    }

    /** 40 Versteinerung: unverwundbar und heilend, bricht mit einem Knall auf. */
    public static Move statue(int cd, int ticks, double heal, double r) {
        return move(cd, 12, 0, 18, 0x8A8A8A).dmg(1.4).rest(20).still().blind().below(0.85)
                .begin(a -> a.sound(SoundEvents.CREAKING_FREEZE, 1.6f, 0.6f))
                .strike((a, k) -> {
                    if (k == 0) Hits.shield(a.t, "statue", true);
                    if (k % 10 == 0) {
                        a.mob().heal((float) (a.mob().getMaxHealth() * heal * 10 / ticks));
                        Effects.burst(a.l(), mid(a.mob()), Effects.dust(0x8A8A8A, 1.6f), 14, 0.5, 0);
                    }
                    if (k > ticks - 18 && k % 4 == 0) Hits.circle(a.l(), a.pos(), r, a.dust());
                    if (k == ticks - 18) a.sound(SoundEvents.CREAKING_UNFREEZE, 1.6f, 0.6f);
                    if (k < ticks) return true;
                    Hits.blast(a.t, a.pos(), r, a.m.f, 1.0);
                    return false;
                })
                .end(a -> Hits.shield(a.t, "statue", false));
    }

    /** 41 Erwecken: holt einen kuerzlich Gefallenen als Diener zurueck. */
    public static Move revive(int cd, int max) {
        return move(cd, 30, 0, 24, 0xE0C060).rest(10).blind()
                .when((t, e) -> Fallen.near(t) != null && Hits.minions(t, null) < max)
                .begin(a -> { a.o = Fallen.near(a.t); a.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.3f, 0.6f); })
                .wind((a, k) -> {
                    if (k % 4 != 0 || !(a.o instanceof Fallen f)) return;
                    zap(a.l(), mid(a.mob()), f.pos.add(0, 0.4, 0), ParticleTypes.SOUL);
                    Hits.circle(a.l(), f.pos, 0.9, a.dust());
                })
                .once(a -> {
                    if (!(a.o instanceof Fallen f)) return;
                    Fallen.LIST.remove(f);
                    Hits.call(a.t, f.id, f.pos, 0.45);
                    Hits.sound(a.l(), f.pos, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 0.8f, 0.8f);
                });
    }

    /** Kuerzlich Gefallene (fuer das Erwecken). */
    record Fallen(String id, Vec3 pos, ServerLevel l, long tick) {
        static final List<Fallen> LIST = new ArrayList<>();

        static void add(Tracked t) {
            if (t.spec.boss || t.spec.elite || Mobs.tagValue(t.mob, "fs_minion:") != null) return;
            LIST.removeIf(f -> Tasks.tick - f.tick > 400);
            if (LIST.size() < 40) LIST.add(new Fallen(t.spec.id, t.mob.position(), t.level(), Tasks.tick));
        }

        static Fallen near(Tracked t) {
            for (Fallen f : LIST) if (f.l == t.level() && Tasks.tick - f.tick < 400 && f.pos.distanceToSqr(t.mob.position()) < 20 * 20) return f;
            return null;
        }
    }

    /** 42 Heilstrahl auf den am schwersten verletzten Verbuendeten. */
    public static Move mend(int cd, double frac) {
        return move(cd, 14, 0, 26, 0x60FF90).rest(10).blind()
                .when((t, e) -> hurtAlly(t) != null)
                .begin(a -> { a.o = hurtAlly(a.t); a.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 1.6f); })
                .wind((a, k) -> { if (k % 3 == 0 && a.o instanceof Tracked o && o.mob.isAlive()) zap(a.l(), mid(a.mob()), mid(o.mob), a.dust()); })
                .once(a -> {
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) return;
                    o.mob.heal((float) Math.max(2, Math.min(o.mob.getMaxHealth() * frac, a.mob().getMaxHealth() * 0.6)));
                    Effects.burst(a.l(), mid(o.mob), ParticleTypes.HEART, 8, 0.4, 0);
                });
    }

    private static Tracked hurtAlly(Tracked t) {
        Tracked best = null;
        for (Tracked o : Hits.allies(t, 16)) if (o.spec != t.spec && o.hpFrac() < 0.85 && (best == null || o.hpFrac() < best.hpFrac())) best = o;
        return best;
    }

    /** 43 Griff: packt zu und haelt fest, bis er selbst genug einsteckt. */
    public static Move grab(int cd, int ticks) {
        return move(cd, 13, 0, 3, 0xB03030).dmg(0.35).rest(14)
                .begin(a -> a.sound(SoundEvents.RAVAGER_STUNNED, 1f, 1.5f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, 2 + a.reach(), 60, a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) {
                        Hits.push(a.mob(), a.dir.scale(0.4).add(0, 0.05, 0));
                        LivingEntity got = null;
                        for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, 2.3 + a.reach(), 80, 2.5)) got = e;
                        if (got == null || !a.hit(got, 2)) return false;
                        a.foe = got;
                        a.n = a.t.hpFrac();
                        return true;
                    }
                    if (!a.alive() || a.n - a.t.hpFrac() > 0.04 || a.foe.distanceToSqr(a.mob()) > 36) return false;
                    Vec3 hold = a.pos().add(a.dir.scale(a.reach() + 0.7)).add(0, 0.5, 0);
                    if (k % 2 == 0) Hits.push(a.foe, hold.subtract(a.foe.position()).scale(0.5));
                    if (k % 10 == 0) { Hits.magic(a.t, a.foe, a.m.f); a.sound(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.2f); }
                    if (k < ticks) return true;
                    Hits.push(a.foe, a.dir.scale(1.3).add(0, 0.6, 0));
                    return false;
                });
    }

    /** 44 Entladung rundum. */
    public static Move pulse(int cd, Elem el, double r) {
        return move(cd, 14, 0, r * 0.8, el.rgb).dmg(0.9).still()
                .begin(a -> a.sound(SoundEvents.BREEZE_CHARGE, 1f, 1.5f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.circle(a.l(), a.pos(), r * Math.min(1, (k + 4.0) / a.total), a.dust()); })
                .once(a -> {
                    Hits.fill(a.l(), a.pos(), r, el.part(), (int) (r * 12));
                    a.sound(el.snd(), 1.1f, 1.2f);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), r, 2.5)) if (a.hit(e)) el.touch(e);
                });
    }

    /** 45 Rueckwaertssprung mit Wurfklingen. */
    public static Move evade(int cd, Elem el, int blades) {
        return move(cd, 4, 0, 4, el.rgb).dmg(0.7).rest(6).free()
                .strike((a, k) -> {
                    if (k == 0) {
                        Hits.push(a.mob(), a.dir.scale(-0.75).add(0, 0.38, 0));
                        a.sound(SoundEvents.BREEZE_JUMP, 0.9f, 1.4f);
                        Effects.burst(a.l(), a.pos().add(0, 0.3, 0), ParticleTypes.POOF, 8, 0.3, 0.02);
                    }
                    if (k < 9) { if (k % 3 == 0 && a.alive()) { a.aimAt(); Hits.wedge(a.l(), a.pos(), a.dir, 3, 40, a.dust()); } return true; }
                    if (!a.alive()) return false;
                    a.aimAt();
                    Vec3 m = Moves.muzzle(a), v = mid(a.foe).subtract(m).normalize();
                    for (int i = 0; i < blades; i++) {
                        new Hits.Shot(a.t, m, Hits.turn(v, blades == 1 ? 0 : -14 + 28.0 * i / (blades - 1)).scale(0.95), a.m.f).trail(el.part()).look(Items.IRON_NUGGET, 0.5f).life(24).on((t, e) -> el.touch(e)).go();
                    }
                    a.sound(SoundEvents.TRIDENT_THROW.value(), 1f, 1.5f);
                    return false;
                });
    }

    /** 46 Lockgesang: zieht alle in Sicht langsam heran, endet mit einem Schrei. */
    public static Move lure(int cd, Elem el) {
        return move(cd, 10, 2, 16, el.rgb).dmg(1.2).rest(14)
                .begin(a -> a.sound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 1.6f, 0.6f))
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k < 48) {
                        if (k % 8 == 0) a.sound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.3f, 0.7f + (k / 8 % 4) * 0.16f);
                        if (k % 4 == 0) for (ServerPlayer p : Hits.players(a.t, 16)) {
                            if (!a.mob().hasLineOfSight(p)) continue;
                            Vec3 d = Hits.flat(p.position(), a.pos());
                            Hits.tug(p, d.scale(0.13));
                            l.sendParticles(ParticleTypes.NOTE, p.getX(), p.getY() + 2.1, p.getZ(), 1, 0.3, 0.1, 0.3, 0.5);
                        }
                        if (k > 32 && k % 4 == 0) Hits.circle(l, a.pos(), 3.4, a.dust());
                        return true;
                    }
                    a.sound(SoundEvents.GHAST_SCREAM, 1.2f, 1.3f);
                    Hits.fill(l, a.pos(), 3.4, el.part(), 40);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), 3.4, 3)) if (a.hit(e)) { el.touch(e); Hits.knock(e, a.pos(), 1, 0.4); }
                    return false;
                });
    }

    /** 47 Schattenschritt: verschwindet, erscheint neben dem Ziel und schlaegt zu. */
    public static Move blinkStrike(int cd, Elem el, double r) {
        return move(cd, 8, 4, 20, el.rgb).dmg(1.2).blind().late(0)
                .begin(a -> { a.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f); Effects.burst(a.l(), mid(a.mob()), el.part(), 20, 0.4, 0.1); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    if (k == 0) {
                        Vec3 p = Hits.free(a.l(), a.foe.position(), a.foe.position().add(Hits.turn(a.dir, (a.rnd().nextDouble() - 0.5) * 240).scale(1.6 + a.reach())));
                        a.mob().teleportTo(p.x, p.y, p.z);
                        Effects.burst(a.l(), p.add(0, 1, 0), el.part(), 20, 0.4, 0.1);
                        a.aimAt();
                    }
                    if (k < 10) { Moves.face(a.t, a.dir); if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), 120, a.dust()); return true; }
                    Moves.swing(a.t);
                    a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
                    Hits.arc(a.l(), a.pos().add(0, 0.8, 0), a.dir, r + a.reach(), 120, el.part());
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r + a.reach(), 120, 3)) if (a.hit(e)) el.touch(e);
                    return false;
                });
    }

    /** 48 Zuender: kommt nah heran, piept und zerplatzt. */
    public static Move fuse(Elem el, double r) {
        return move(40, 18, 0, 1.8, el.rgb).dmg(1.5).free().blind()
                .begin(a -> { a.sound(SoundEvents.TNT_PRIMED, 1f, 1.5f); Hits.effect(a.mob(), MobEffects.SLOWNESS, 30, 2); })
                .wind((a, k) -> { if (k % 3 == 0) { Hits.circle(a.l(), a.pos(), r, a.dust()); a.sound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f, 0.8f + k * 0.06f); } })
                .once(a -> {
                    Hits.blast(a.t, a.pos(), r, a.m.f, 0.8);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), r, 2)) el.touch(e);
                    a.mob().kill(a.l());
                });
    }

    /** 49 Hagel: viele kleine Einschlaege nacheinander rund um die Spieler. */
    public static Move barrage(int cd, Elem el, int n, double r) {
        return move(cd, 12, 0, 24, el.rgb).dmg(1.1).rest(16).still().blind()
                .begin(a -> a.sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.4f, 0.7f))
                .strike((a, k) -> {
                    if (k % 5 == 0) {
                        List<ServerPlayer> ps = Hits.players(a.t, 26);
                        if (!ps.isEmpty()) {
                            ServerPlayer p = ps.get(k / 5 % ps.size());
                            Vec3 at = k % 15 == 0 ? p.position() : Hits.free(a.l(), p.position(), p.position().add((a.rnd().nextDouble() - 0.5) * 8, 0, (a.rnd().nextDouble() - 0.5) * 8));
                            double f = a.m.f;
                            Hits.over(a.t, 4, 5, i -> {
                                Hits.circle(a.l(), at, r, i < 4 ? el.dust() : el.part());
                                if (i < 4) return true;
                                Effects.line(a.l(), at.add(0.6, 7, 0.6), at, el.part(), 0.6);
                                Hits.sound(a.l(), at, el.snd(), 1f, 0.8f);
                                Effects.burst(a.l(), at.add(0, 0.3, 0), el.part(), 16, r / 2, 0.08);
                                for (LivingEntity e : Hits.round(a.t, at, r, 3)) if (Hits.hit(a.t, e, f)) el.touch(e);
                                return false;
                            });
                        }
                    }
                    return k < n * 5;
                });
    }

    /** 50 Kettenblitz: springt von Ziel zu Ziel, wenn sie zu nah beieinander stehen. */
    public static Move chain(int cd, Elem el, double jump) {
        return move(cd, 16, 2, 14, el.rgb).dmg(1.0)
                .begin(a -> a.sound(SoundEvents.BREEZE_CHARGE, 1.2f, 1.7f))
                .wind((a, k) -> { if (k % 4 == 0 && a.alive()) { zap(a.l(), Moves.muzzle(a), mid(a.foe), a.dust()); Hits.circle(a.l(), a.foe.position(), jump, a.dust()); } })
                .once(a -> {
                    if (!a.alive() || !a.mob().hasLineOfSight(a.foe) || a.foe.distanceToSqr(a.mob()) > 17 * 17) return;
                    List<LivingEntity> done = new ArrayList<>();
                    Vec3 from = Moves.muzzle(a);
                    LivingEntity cur = a.foe;
                    while (cur != null && done.size() < 5) {
                        done.add(cur);
                        zap(a.l(), from, mid(cur), el.part());
                        if (a.hit(cur, 1 + done.size() * 0.1)) el.touch(cur);
                        from = mid(cur);
                        LivingEntity nx = null;
                        for (LivingEntity e : Hits.round(a.t, cur.position(), jump, 3)) if (!done.contains(e)) nx = e;
                        cur = nx;
                    }
                    a.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.6f);
                });
    }

    /** 51 Klingenfaecher: geworfene Klingen, die zurueckkehren. */
    public static Move boomerang(int cd, Item look, int n) {
        return move(cd, 13, 3, 14, 0xE0E0E0).dmg(0.9).late(3)
                .wind((a, k) -> {
                    if (k % 4 == 0) for (int i = 0; i < n; i++) Hits.track(a.l(), a.pos(), Hits.turn(a.dir, n == 1 ? 0 : -25 + 50.0 * i / (n - 1)), 11, 0.5, a.dust());
                })
                .once(a -> {
                    a.sound(SoundEvents.TRIDENT_THROW.value(), 1f, 0.8f);
                    for (int j = 0; j < n; j++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -25 + 50.0 * j / (n - 1));
                        Vec3 s = a.pos().add(0, 1, 0);
                        Parts.Prop p = Parts.prop(a.l(), s, look, 0.9f, 60).spin(1.5f);
                        double far = Math.max(2, Hits.ray(a.l(), s, d, 11).distanceTo(s) - 0.4), f = a.m.f;
                        Hits.over(a.t, 1, 41, i -> {
                            double q = i <= 20 ? i / 20.0 : (40 - i) / 20.0;
                            Vec3 home = i <= 20 ? s : a.pos().add(0, 1, 0);
                            Vec3 c = home.add(s.add(d.scale(far)).subtract(home).scale(Math.sin(q * Math.PI / 2)));
                            p.move(c);
                            if (i % 2 == 0) {
                                Hits.dot(a.l(), ParticleTypes.CRIT, c.x, c.y, c.z);
                                for (LivingEntity e : Hits.round(a.t, c.add(0, -1, 0), 0.9, 2)) if (a.t.ready("boom" + e.getId(), 12)) Hits.hit(a.t, e, f);
                            }
                            if (i >= 40) { p.remove(); return false; }
                            return true;
                        });
                    }
                });
    }

    // ════════════════════════ Dauerhafte Eigenschaften ════════════════════════

    /** Teilung beim Tod: Nachkommen erben das Instanz-Tag. */
    public static Ability splitOnDeath(String id, int n) {
        return new Simple() {
            @Override public void died(Tracked t) {
                String inst = Mobs.tagValue(t.mob, "fs_inst:"), master = Mobs.tagValue(t.mob, "fs_minion:");
                for (int i = 0; i < n; i++) {
                    Vec3 p = Hits.free(t.level(), t.mob.position(), t.mob.position().add(Hits.turn(new Vec3(1, 0, 0), 360.0 * i / n).scale(1.2)));
                    Mob m = Mobs.spawn(t.level(), p.x, p.y, p.z, id, t.rank, 0.45);
                    if (m == null) continue;
                    if (inst != null) m.addTag("fs_inst:" + inst);
                    if (master != null) { m.addTag("fs_minion:" + master); m.addTag("fs_bound"); }
                    m.addTag("fs_split");
                    Effects.burst(t.level(), p.add(0, 0.5, 0), ParticleTypes.POOF, 8, 0.3, 0.02);
                }
            }
        };
    }

    /** Explosion nach dem Tod, mit Ankuendigung. */
    public static Ability burstOnDeath(Elem el, double r, double f) {
        return new Simple() {
            @Override public void died(Tracked t) {
                Vec3 c = t.mob.position();
                ServerLevel l = t.level();
                Hits.sound(l, c, SoundEvents.TNT_PRIMED, 1.2f, 0.9f);
                int[] i = {0};
                Tasks.repeat(1, 3, s -> {
                    Hits.circle(l, c, r, i[0] % 2 == 0 ? el.dust() : el.part());
                    if (i[0]++ < 6) return true;
                    Hits.blast(t, c, r, f, 0.6);
                    for (LivingEntity e : Hits.round(t, c, r, 2.5)) el.touch(e);
                    return false;
                });
            }
        };
    }

    /** Lache nach dem Tod. */
    public static Ability poolOnDeath(Elem el, double r, double f, int ticks) {
        return new Simple() {
            @Override public void died(Tracked t) {
                Vec3 c = t.mob.position();
                Hits.sound(t.level(), c, el.snd(), 1f, 0.6f);
                Tasks.later(14, () -> field(t, c, r, el, f, ticks));
                for (int i = 0; i < 3; i++) Tasks.later(1 + i * 4, () -> Hits.circle(t.level(), c, r, el.dust()));
            }
        };
    }

    /** Merkt sich nur den Mob (fuer Ereignisse beim Tod, Treffer, Schaden). */
    private abstract static class Simple implements Hits.OnDeath {
        private boolean seen;
        @Override public void tick(Tracked t) { if (!seen) { seen = true; Hits.know(t); } }
        @Override public void died(Tracked t) {}
    }

    /** Zaehlt beim Tod fuer das Erwecken. */
    public static Ability mortal() {
        return new Simple() { @Override public void died(Tracked t) { Fallen.add(t); } };
    }

    /** Wirkung bei jedem eigenen Treffer. */
    public static Ability onHit(BiConsumer<Tracked, LivingEntity> fx) {
        return new Hits.OnHit() {
            @Override public void tick(Tracked t) {}
            @Override public void hit(Tracked t, LivingEntity e) { fx.accept(t, e); }
        };
    }

    /** Lebensraub bei Treffern (Anteil des eigenen Lebens). */
    public static Ability leech(double frac) {
        return onHit((t, e) -> {
            if (!t.ready("leech", 10)) return;
            t.mob.heal((float) (t.mob.getMaxHealth() * frac));
            zap(t.level(), mid(e), mid(t.mob), Effects.dust(0xC01020, 0.9f));
        });
    }

    /** Orbit-Klingen: Beruehrung im Ring tut weh. Optik ueber Parts. */
    public static Ability orbitBlades(double r, double f) {
        return t -> {
            if (t.age % 10 != 0) return;
            Vec3 c = t.mob.position();
            for (LivingEntity e : Hits.round(t, c, r + 0.6, 2.4)) {
                if (e.position().subtract(c).horizontalDistance() > r - 0.7 && t.ready("orbit" + e.getId(), 18) && Hits.hit(t, e, f)) Hits.knock(e, c, 0.5, 0.2);
            }
        };
    }

    /** Schild nach vorne: Treffer aus dem Winkel prallen ab, ausser waehrend und nach eigenen Angriffen. */
    public static Ability guard(double deg) {
        return t -> {
            if (t.age % 10 != 1) return;
            Hits.know(t);
            t.mem.put("guard", deg);
            if (t.age % 20 == 1 && !Moves.open(t)) Hits.arc(t.level(), t.mob.position().add(0, t.mob.getBbHeight() * 0.5, 0), Hits.facing(t.mob), t.mob.getBbWidth() * 0.5 + 0.5, deg, ParticleTypes.CRIT);
        };
    }

    /** Befehlshaber: staerkt Verbuendete in der Naehe. */
    public static Ability rally(double r) {
        return t -> {
            if (t.age % 60 != 0) return;
            for (Tracked o : Hits.allies(t, r)) {
                o.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 70, 0, false, false));
                o.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 70, 0, false, false));
                Effects.burst(t.level(), mid(o.mob), ParticleTypes.ANGRY_VILLAGER, 2, 0.3, 0);
            }
            Hits.circle(t.level(), t.mob.position(), Math.min(4, r), Effects.dust(0xFFC040, 1f));
        };
    }

    /** Eifer: je weniger Leben, desto schneller und staerker. */
    public static Ability zeal() {
        return t -> {
            if (t.age % 20 != 0) return;
            float h = t.hpFrac();
            t.mem.put("zeal", 1 + (1 - h) * 0.9);
            if (h < 0.7) t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, h < 0.35 ? 2 : 1, false, false));
            if (h < 0.5) Effects.burst(t.level(), mid(t.mob), ParticleTypes.DAMAGE_INDICATOR, 1, 0.3, 0.1);
        };
    }

    /** Kette: nahe Artgenossen schuetzen einander (Trennen macht sie verwundbar). */
    public static Ability link(double r) {
        return t -> {
            if (t.age % 20 != 0) return;
            for (Tracked o : Hits.allies(t, r)) {
                if (!o.spec.id.equals(t.spec.id)) continue;
                t.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 25, 2, false, false));
                if (t.mob.getId() < o.mob.getId()) zap(t.level(), mid(t.mob), mid(o.mob), Effects.dust(0x9A9A9A, 0.8f));
                return;
            }
        };
    }

    /** Aura eines Elements. */
    public static Ability aura(Elem el, double r, double f) {
        return t -> {
            if (t.age % 20 != 0) return;
            Hits.circle(t.level(), t.mob.position(), r, el.dust());
            for (LivingEntity e : Hits.round(t, t.mob.position(), r, 2.5)) { if (f <= 0 || Hits.hit(t, e, f)) el.touch(e); }
        };
    }

    /** Heilaura fuer den Herrn und alle Verbuendeten (Totems). */
    public static Ability mendAura(double r, double frac) {
        return t -> {
            if (t.age % 30 != 0) return;
            Hits.circle(t.level(), t.mob.position(), Math.min(r, 3), Effects.dust(0x60FF90, 1f));
            String m = Mobs.tagValue(t.mob, "fs_minion:");
            for (Tracked o : Hits.allies(t, r)) {
                if (o.spec.id.equals(t.spec.id) || o.hpFrac() >= 1) continue;
                boolean master = m != null && m.equals(o.mob.getUUID().toString());
                o.mob.heal((float) (o.mob.getMaxHealth() * (master ? frac : frac * 2)));
                zap(t.level(), mid(t.mob), mid(o.mob), Effects.dust(0x60FF90, 0.8f));
            }
        };
    }

    /** Zwilling: ruft einen Partner; solange er lebt und nah ist, ist der Schaden stark verringert. Faellt er, kommt er nach einer Weile zurueck. */
    public static Ability twin(String partner, double near, int back) {
        long[] gone = {-1};
        return t -> {
            if (t.age % 10 != 5) return;
            List<Tracked> l = Hits.minionList(t, partner);
            if (l.isEmpty()) {
                if (gone[0] < 0) {
                    gone[0] = t.age;
                    if (t.age > 20) Hits.stun(t, 60);
                }
                if (t.age <= 20 || t.age - gone[0] > back) {
                    gone[0] = -1;
                    Hits.call(t, partner, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 90).scale(3)), 1.0);
                }
                return;
            }
            gone[0] = -1;
            Tracked o = l.get(0);
            boolean close = o.mob.distanceToSqr(t.mob) < near * near;
            if (close) {
                t.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 14, 2, false, false));
                o.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 14, 2, false, false));
            }
            zap(t.level(), mid(t.mob), mid(o.mob), Effects.dust(close ? 0x30A0FF : 0x303840, 1f));
        };
    }

    /** Schwaeche bei Beschuss: wer trifft, loest Splitter aus. */
    public static Ability splinter(Elem el, int n, int every) {
        return new Hits.OnHurt() {
            @Override public void tick(Tracked t) { if (t.age == 1) Hits.know(t); }
            @Override public void hurt(Tracked t, net.minecraft.world.damagesource.DamageSource src, float amount) {
                if (!t.ready("splinter", every)) return;
                Vec3 c = mid(t.mob);
                double off = t.level().getRandom().nextInt(360);
                for (int i = 0; i < n; i++) {
                    Vec3 d = Hits.turn(new Vec3(1, 0, 0), off + 360.0 * i / n);
                    new Hits.Shot(t, c.add(d.scale(t.mob.getBbWidth() * 0.5 + 0.2)), d.scale(0.5).add(0, 0.1, 0), 0.5).trail(el.part()).fall(0.02).life(30).on((x, e) -> el.touch(e)).go();
                }
            }
        };
    }

    /** Ruestungsbruch, Blutung usw. als Trefferwirkung. */
    public static Ability touch(Elem el) { return onHit((t, e) -> el.touch(e)); }

    public static Ability rend() { return onHit((t, e) -> { if (t.ready("rend" + e.getId(), 60)) breakArmor(e, 80); }); }

    /** Haengt ein Boss ohne Sicht oder weit weg fest, taucht er beim Ziel auf (nie mitten im Angriff). */
    public static Ability unstuck() {
        Vec3[] last = {null};
        return t -> {
            if (t.age % 80 != 0) return;
            LivingEntity tg = t.target();
            Vec3 p = t.mob.position(), o = last[0];
            last[0] = p;
            if (tg == null || o == null || Moves.busy(t) || Hits.stunned(t) || o.distanceToSqr(p) > 1) return;
            if (t.mob.distanceTo(tg) < 14 && (t.mob.distanceTo(tg) < 6 || t.mob.hasLineOfSight(tg))) return;
            Vec3 to = Hits.free(t.level(), tg.position(), tg.position().add(Hits.turn(Hits.flat(tg.position(), p), t.level().getRandom().nextInt(80) - 40).scale(4)));
            Effects.burst(t.level(), p.add(0, 1, 0), ParticleTypes.PORTAL, 30, 0.5, 0.3);
            t.mob.teleportTo(to.x, to.y, to.z);
            Effects.burst(t.level(), to.add(0, 1, 0), ParticleTypes.PORTAL, 30, 0.5, 0.3);
            Effects.sound(t.level(), t.mob, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.6f);
        };
    }

    /** Bleibt waehrend eines Musters in der Luft stehen und gibt Licht ab (Deko). */
    public static Ability shimmer(ParticleOptions p, int every, double spread) {
        return t -> {
            if (t.age % every == 0) t.level().sendParticles(p, t.mob.getX(), t.mob.getY() + t.mob.getBbHeight() * 0.5, t.mob.getZ(), 1, spread, t.mob.getBbHeight() * 0.3, spread, 0.01);
        };
    }
}
