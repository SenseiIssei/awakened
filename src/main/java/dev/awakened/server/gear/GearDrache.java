package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;

/**
 * Drachenkaiser: Admin-Set (rote Schuppenruestung mit gruenen Juwelen)
 * mit Drachenklaue, Ascalon und Drachenkanone. Alles nur per Admin-Befehl,
 * faellt nie und steht in keiner Sammlung.
 *
 * Kern ist der Boost: alle 10 s im Kampf ein Boost mehr (+8 % Schaden je
 * Boost). Set und Klaue teilen sich den Zaehler, damit nichts doppelt zaehlt.
 */
final class GearDrache {
    private GearDrache() {}

    static final String SET = "drachenkaiser";
    static final String CLAW = "drachenklaue";
    private static final String BOOST = "dk_boost";
    private static final int ROT = 0xD4141E, GRUEN = 0x2BFF6A, GOLD = 0xFFC83A;
    private static final double PER_BOOST = 0.08;
    /** Goetterwerte: vierfacher Schaden, vierfache Zauberkraft, vierfaches Leben. */
    private static final double GOD = 4;

    static void register() {
        set();
        claw();
        ascalon();
        cannon();
    }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static boolean claw(Ctx c) {
        GearItem m = Loadout.of(c.p()).main();
        return m != null && CLAW.equals(m.def().id);
    }

    /** Hoechstzahl Boosts: Set ab 2 Teilen und die Klaue geben je mehr. */
    private static int cap(Ctx c) {
        return 2 + (Loadout.of(c.p()).set(SET) >= 2 ? 4 : 0) + (claw(c) ? 4 : 0);
    }

    static int boosts(GearState st) { return (int) st.get(BOOST); }

    /** Alle 10 Takte, egal ob von Set oder Klaue gerufen (einmal je Takt). */
    private static void boostTick(Ctx c, GearState st) {
        if (!st.ready("dk_tick", 9)) return;
        long now = Fx.now();
        boolean fight = now - Math.max(st.lastHitTick, st.lastHurtTick) < 160;
        int n = boosts(st);
        if (!fight) {
            if (n > 0 && now - Math.max(st.lastHitTick, st.lastHurtTick) > 200) {
                st.put(BOOST, 0);
                Moves.say(c.p(), "Boost verflogen", ChatFormatting.GRAY);
            }
            return;
        }
        int cap = cap(c);
        if (n >= cap || !st.ready("dk_boost_next", 200)) {
            if (n > 0) wings(c, n);
            return;
        }
        n++;
        st.put(BOOST, n);
        Moves.say(c.p(), n >= cap ? "Boost! x" + n + "  Explosion bereit" : "Boost! x" + n, n >= cap ? ChatFormatting.GREEN : ChatFormatting.RED);
        Moves.sound(c.l(), c.p().position(), SoundEvents.BEACON_POWER_SELECT, 0.7f, 0.9f + 0.08f * n);
        Effects.burst(c.l(), Actives.hand(c.p()), dust(GRUEN, 1.4), 10 + 2 * n, 0.25, 0.02);
    }

    /** Rote Drachenfluegel aus Staub hinter dem Ruecken, nur wenige Teilchen. */
    private static void wings(Ctx c, int n) {
        Vec3 back = Actives.flat(c.p()).scale(-0.35);
        Vec3 side = new Vec3(-back.z, 0, back.x).normalize();
        Vec3 base = c.p().position().add(back).add(0, 1.35, 0);
        for (int s = -1; s <= 1; s += 2)
            for (int i = 1; i <= 4; i++) {
                Vec3 at = base.add(side.scale(s * 0.28 * i)).add(0, 0.12 * i - 0.02 * i * i, 0);
                c.l().sendParticles(dust(i == 4 ? GRUEN : ROT, 1.1), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
    }

    private static double bonus(GearState st) { return boosts(st) * PER_BOOST; }

    // ---------------------------------------------------------------- Ruestung

    private static void set() {
        SetDef s = GearDb.set(SET, "Drachenkaiser", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.REDSTONE, TrimPatterns.RIB,
                "Drachenkaiserhelm", "Drachenkaiserpanzer", "Drachenkaiserschienen", "Drachenkaiserklauen",
                "Boost! Alle 10 s im Kampf ein Boost mehr: +8 % Schaden je Boost, bis zu 6 (mit der Drachenklaue 10). Ohne Kampf verfliegt er.",
                "Balance Breaker: Bei vollen Boosts entlädt dein nächster Hieb eine Drachenexplosion. Unter 30 % Leben hüllt dich einmal je Minute 6 s eine Schuppenaura: halber Schaden.",
                "Rote Schuppen, ein grünes Juwel und eine Stimme, die Boost ruft.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.slow(GearDrache::boostTick)
                .bonus((p, st, v, r) -> Loadout.of(p).main() != null && CLAW.equals(Loadout.of(p).main().def().id) ? 0 : bonus(st));
        s.fx4.hit(h -> {
            int n = boosts(h.st());
            if (n < cap(h.c()) || n < 6 || h.ranged() || !h.st().ready("dk_explo", 40)) return;
            h.st().put(BOOST, 0);
            Vec3 at = h.v().position();
            h.later(1, () -> explosion(h.c(), at, n));
        }).reduce((p, st) -> st.on("dk_aura") ? 0.5 : 0)
                .hurt((c, st, att, taken) -> {
                    if (c.p().getHealth() > c.p().getMaxHealth() * 0.3f || !st.ready("dk_aura_cd", 1200)) return;
                    st.hold("dk_aura", 120);
                    Moves.say(c.p(), "Welsh Dragon: Schuppenaura", ChatFormatting.RED);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 1.3f);
                    Moves.steps(c, 0, 4, 30, i -> {
                        for (int k = 0; k < 8; k++) {
                            double w = k * Math.PI / 4 + i * 0.3;
                            Vec3 q = c.p().position().add(Math.cos(w) * 1.1, 0.2 + (k % 4) * 0.45, Math.sin(w) * 1.1);
                            c.l().sendParticles(dust(k % 2 == 0 ? ROT : GRUEN, 1.3), q.x, q.y, q.z, 1, 0, 0, 0, 0);
                        }
                        return st.on("dk_aura");
                    });
                });
    }

    /** Drachenexplosion: Kreis aus rotem Feuer und gruenem Licht, staerker mit mehr Boosts. */
    private static void explosion(Ctx c, Vec3 at, int n) {
        Moves.say(c.p(), "Explosion!", ChatFormatting.GREEN);
        Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.8f);
        Moves.sound(c.l(), at, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.4f);
        Effects.burst(c.l(), at.add(0, 1, 0), ParticleTypes.EXPLOSION, 3, 0.8, 0);
        Effects.burst(c.l(), at.add(0, 1, 0), dust(GRUEN, 2), 40, 1.6, 0.05);
        Moves.nova(c, at, 4.5, c.pow() * (1.6 + 0.2 * n), 0.7, dust(ROT, 1.8));
    }

    // ---------------------------------------------------------------- Waffen

    private static void claw() {
        GearDb.reg(CLAW, "Drachenklaue", GearType.SCHWERT, null, Rarity.URZEITLICH, Items.NETHERITE_SWORD).admin().god(GOD)
                .passive("Boost! Alle 10 s im Kampf ein Boost: +8 % Schaden je Boost. Mit dem Drachenkaiser-Set bis zu 10.")
                .with(f -> f.slow(GearDrache::boostTick).bonus((p, st, v, r) -> bonus(st)))
                .cast("Drachenschuss", 8, "Ein roter Drachenschuss aus der Klaue. Jeder Boost macht ihn stärker, er verbraucht die Hälfte davon.", (c, st) -> {
                    int n = boosts(st);
                    st.put(BOOST, n - n / 2);
                    Vec3 from = Actives.hand(c.p()), dir = c.p().getLookAngle();
                    Moves.sound(c.l(), from, SoundEvents.BLAZE_SHOOT, 1f, 0.6f);
                    Moves.say(c.p(), "Dragon Shot!", ChatFormatting.RED);
                    double dmg = c.pow() * (1.4 + 0.3 * n);
                    double rad = 0.8 + 0.08 * n;
                    Moves.bolt(c, from, dir, 1.6, 40, rad, false, dust(ROT, 1.6 + 0.1 * n),
                            (e, at) -> Moves.hit(c, e, dmg),
                            at -> {
                                Effects.burst(c.l(), at, dust(GRUEN, 1.8), 24 + 3 * n, 0.6 + 0.08 * n, 0.04);
                                Effects.burst(c.l(), at, ParticleTypes.EXPLOSION, 1 + n / 3, 0.4, 0);
                                Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.2f);
                                for (LivingEntity e : Moves.foes(c.p(), at, 2.2 + 0.15 * n)) Moves.hit(c, e, dmg * 0.5);
                            });
                    return true;
                })
                .flavor("Ein roter Panzerhandschuh mit grünem Juwel. Er zählt mit: Boost, Boost, Boost.");
    }

    private static void ascalon() {
        GearDb.reg("ascalon", "Ascalon", GearType.SCHWERT, null, Rarity.URZEITLICH, Items.NETHERITE_SWORD).admin().god(GOD)
                .passive("Drachentöter: 35 % mehr Schaden gegen Bosse und Eliten. Untote brennen bei jedem Treffer.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && (Moves.boss(v) || Moves.elite(v)) ? 0.35 : 0)
                        .hit(h -> {
                            if (h.v().is(net.minecraft.tags.EntityTypeTags.UNDEAD)) h.v().igniteForSeconds(3);
                            if (h.roll(0.2)) Effects.burst(h.l(), Moves.mid(h.v()), dust(GOLD, 1.2), 8, 0.3, 0.02);
                        }))
                .cast("Heiliger Schnitt", 14, "Ein goldener Halbmond schneidet durch alles vor dir und schleudert es zurück.", (c, st) -> {
                    Vec3 from = Actives.hand(c.p()), dir = Actives.flat(c.p());
                    Moves.sound(c.l(), from, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
                    Moves.sound(c.l(), from, SoundEvents.BELL_RESONATE, 0.6f, 1.6f);
                    Moves.crawl(c, dir, 10, 1.8, 2, dust(GOLD, 1.6), e -> {
                        Moves.hit(c, e, c.pow() * 1.5);
                        Moves.push(e, c.p().position(), 0.9, 0.3);
                    });
                    return true;
                })
                .flavor("Die Klinge, die einst Drachen fällte, ruht jetzt in einem.");
    }

    private static void cannon() {
        GearDb.reg("drachenkanone", "Drachenkanone", GearType.ARMBRUST, null, Rarity.URZEITLICH, Items.CROSSBOW).admin().god(GOD)
                .passive("Bolzen werden zu Drachengeschossen und zerplatzen beim Einschlag in grünes Feuer.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.st().ready("dk_kanone", 6)) return;
                    Vec3 at = h.v().position();
                    h.later(1, () -> {
                        Effects.burst(h.l(), at.add(0, 1, 0), dust(GRUEN, 1.6), 20, 0.7, 0.03);
                        for (LivingEntity e : Moves.foes(h.p(), at, 2.5)) if (e != h.v()) Moves.hit(h.c(), e, h.pow() * 0.4);
                    });
                }))
                .cast("Drachenblaster", 40, "Sammelt 1,5 s Kraft und feuert dann einen gewaltigen Drachenstrahl, der alles auf 40 Blöcken trifft.", (c, st) -> {
                    Moves.say(c.p(), "Drachenblaster wird geladen ...", ChatFormatting.GREEN);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.BEACON_ACTIVATE, 1f, 1.4f);
                    Moves.effect(c, c.p(), MobEffects.SLOWNESS, 30, 2);
                    Moves.steps(c, 0, 3, 10, i -> {
                        Vec3 h = Actives.hand(c.p());
                        Effects.burst(c.l(), h, dust(i % 2 == 0 ? GRUEN : ROT, 1.4), 8, 0.6 - 0.05 * i, 0);
                        if (i < 9) return true;
                        Vec3 dir = c.p().getLookAngle();
                        Moves.say(c.p(), "Drachenblaster!", ChatFormatting.RED);
                        Moves.sound(c.l(), h, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.8f);
                        Moves.sound(c.l(), h, SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 1.1f);
                        Moves.beam(c, h, dir, 40, 1.6, dust(ROT, 2.2), e -> {
                            Moves.hit(c, e, c.pow() * 4.0);
                            Moves.push(e, c.p().position(), 1.2, 0.4);
                        });
                        Moves.beam(c, h, dir, 40, 0.1, dust(GRUEN, 1.4), e -> {});
                        Moves.fling(c.p(), dir.scale(-0.6).add(0, 0.15, 0));
                        return false;
                    });
                    return true;
                })
                .flavor("Was im Panzer als Brustkanone ruht, liegt hier in der Hand.");
    }
}
