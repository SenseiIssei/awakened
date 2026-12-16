package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import dev.awakened.server.system.Shadows;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Zwei dunkle Prunksets fuer Jaeger, die Gefallene rufen: Schattenschwur
 * (Die Leere) staerkt die eigenen Schatten und verschwindet im Rauch,
 * Hoellenfuerst (Daemonenschloss) trinkt Blut und erwacht als Daemon.
 * Beide fallen nur in ihrem Reich und erst ab Mythisch.
 */
final class GearSchatten {
    private GearSchatten() {}

    static final String SCHATTEN = "schattenschwur", DAEMON = "hoellenfuerst";
    private static final int VIOLETT = 0x7A3CFF, GLUT = 0xFF3A1A;

    static void register() {
        schatten();
        daemon();
    }

    private static SetDef set(String id, String name, Realm r, net.minecraft.resources.ResourceKey<net.minecraft.world.item.equipment.trim.TrimMaterial> mat,
                              net.minecraft.resources.ResourceKey<net.minecraft.world.item.equipment.trim.TrimPattern> pat,
                              String helm, String chest, String legs, String boots, String two, String four, String flavor) {
        SetDef s = GearDb.set(id, name, r, Rarity.MYTHISCH, GearDb.NETHERITE, -1, mat, pat, helm, chest, legs, boots, two, four, flavor);
        for (GearDef d : s.pieces) d.prunk();
        return s;
    }

    /** Kleine Bloecke kreisen um den Spieler, so lange der Ablauf laeuft. */
    private static void orbit(Ctx c, Block b, int n, double r, double size, int ticks, double rise) {
        List<Display> ds = new ArrayList<>();
        for (int i = 0; i < n; i++) { Display d = PrunkFx.block(c, c.p().position(), b, size, size * 2.6, size, ticks + 10); if (d != null) ds.add(d); }
        if (ds.isEmpty()) return;
        PrunkFx.run(c, ds, 2, ticks / 2, k -> {
            Vec3 o = c.p().position();
            for (int i = 0; i < ds.size(); i++) Deko.move(ds.get(i), PrunkFx.around(o, k * 0.22 + i * Math.PI * 2 / ds.size(), r, 0.4 + Math.min(1.2, k * rise)));
            return true;
        }, null);
    }

    /** Klinge, die unter dem Ziel aus dem Boden faehrt. */
    private static void spike(Ctx c, LivingEntity e, Block b, double h) {
        Display d = PrunkFx.block(c, e.position(), b, 0.16, 0.05, 0.16, 24);
        if (d != null) Moves.later(c, 1, () -> PrunkFx.shape(d, 0.16, h, 0.16, new Quaternionf().rotateZ(0.12f), 4));
    }

    // ---------------------------------------------------------------- Schattenschwur

    private static int shadows(ServerPlayer p) {
        int n = 0;
        for (Mob m : Shadows.active(p)) if (m.isAlive() && m.distanceToSqr(p) < 24 * 24) n++;
        return n;
    }

    private static void schatten() {
        SetDef s = set(SCHATTEN, "Schattenschwur", Realm.VOID, TrimMaterials.AMETHYST, TrimPatterns.SILENCE,
                "Schattenschwurhelm", "Schattenschwurpanzer", "Schattenschwurschienen", "Schattenschwurstiefel",
                "Gefolge: +5 % Schaden je gerufenem Schatten (höchstens 25 %). Solange einer bei dir ist, nimmst du 10 % weniger Schaden.",
                "Schattenklinge: Jeder vierte Treffer lässt eine Klinge aus dem Schatten des Ziels brechen. Schattenmantel: Unter 35 % Leben verschwindest du einmal je 60 s für 4 s im Rauch. Gegner im Umkreis von 7 Blöcken erblinden, und aus deinem Schatten bricht eine Klinge, die sie trifft.",
                "Wer sie trägt, hört die Gefallenen flüstern. Sie warten auf seinen Ruf.");
        s.fx2.bonus((p, st, v, r) -> 0.05 * Math.min(5, shadows(p)))
                .reduce((p, st) -> shadows(p) > 0 ? 0.10 : 0)
                .slow((c, st) -> {
                    // Rauch kriecht um die Fuesse
                    Vec3 at = c.p().position();
                    c.l().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.1, at.z, 3, 0.35, 0.05, 0.35, 0.01);
                    c.l().sendParticles(Effects.dust(VIOLETT, 1.1f), at.x, at.y + 0.3, at.z, 2, 0.3, 0.2, 0.3, 0);
                });
        s.fx4.hit(h -> {
            // Jeder vierte Treffer: eine Schattenklinge bricht unter dem Ziel hervor
            if (!h.every("ss_klinge", 4, 40)) return;
            spike(h.c(), h.v(), Blocks.OBSIDIAN, 2.0);
            Effects.burst(h.l(), Moves.mid(h.v()), Effects.dust(VIOLETT, 1.4f), 16, 0.4, 0.02);
            Moves.hit(h.c(), h.v(), h.pow() * 0.6);
        }).hurt((c, st, att, taken) -> {
            ServerPlayer p = c.p();
            if (p.getHealth() > p.getMaxHealth() * 0.35f || !st.ready("ss_mantel", 1200)) return;
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1, false, false));
            Vec3 at = p.position();
            Moves.say(p, "Schattenmantel", ChatFormatting.DARK_PURPLE);
            Moves.sound(c.l(), at, SoundEvents.WARDEN_SONIC_CHARGE, 0.7f, 1.4f);
            Effects.burst(c.l(), at.add(0, 1, 0), ParticleTypes.SQUID_INK, 70, 1.2, 0.05);
            Effects.ring(c.l(), at.add(0, 0.2, 0), 7, Effects.dust(VIOLETT, 1.6f), 48);
            orbit(c, Blocks.CRYING_OBSIDIAN, 6, 1.3, 0.16, 80, 0.03);
            for (LivingEntity e : Moves.foes(p, at, 7)) {
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                Moves.hit(c, e, c.pow() * 1.4);
                spike(c, e, Blocks.OBSIDIAN, 2.2);
                Effects.line(c.l(), at.add(0, 0.1, 0), Moves.mid(e), Effects.dust(VIOLETT, 1.2f), 0.3);
            }
        });
    }

    // ---------------------------------------------------------------- Hoellenfuerst

    private static void daemon() {
        SetDef s = set(DAEMON, "Höllenfürst", Realm.INFERNO, TrimMaterials.NETHERITE, TrimPatterns.RIB,
                "Höllenkrone", "Höllenpanzer", "Höllenschienen", "Höllenhufe",
                "Dämonenblut: Treffer heilen dich um 5 % des Schadens. Brennende Gegner nehmen 15 % mehr Schaden.",
                "Glutriss: Jeder fünfte Treffer reißt Glut unter dem Ziel auf. Dämonenform: Unter 30 % Leben erwacht einmal je 90 s der Dämon. 8 s lang +35 % Schaden und Feuerschutz, jeder Treffer entzündet einen Höllenkreis um das Ziel.",
                "Der Thron der Dämonen war nie leer. Er wartete auf einen Träger.");
        s.fx2.bonus((p, st, v, r) -> v != null && v.isOnFire() ? 0.15 : 0)
                .hit(h -> h.p().heal(h.taken() * 0.05f));
        s.fx4.bonus((p, st, v, r) -> st.on("hf_form") ? 0.35 : 0)
                .hurt((c, st, att, taken) -> {
                    ServerPlayer p = c.p();
                    if (p.getHealth() > p.getMaxHealth() * 0.3f || !st.ready("hf_ruf", 1800)) return;
                    st.hold("hf_form", 160);
                    p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 160, 0, false, false));
                    p.clearFire();
                    Moves.say(p, "Dämonenform", ChatFormatting.RED);
                    Moves.sound(c.l(), p.position(), SoundEvents.WITHER_SPAWN, 0.5f, 1.3f);
                    Effects.burst(c.l(), p.position().add(0, 1, 0), ParticleTypes.FLAME, 60, 0.9, 0.08);
                    Effects.ring(c.l(), p.position().add(0, 0.2, 0), 4, ParticleTypes.SOUL_FIRE_FLAME, 32);
                    orbit(c, Blocks.MAGMA_BLOCK, 5, 1.1, 0.2, 160, 0.0);
                })
                .hit(h -> {
                    // Ausserhalb der Form: jeder fuenfte Treffer reisst Glut aus dem Boden
                    if (!h.st().on("hf_form")) {
                        if (!h.every("hf_glut", 5, 40)) return;
                        spike(h.c(), h.v(), Blocks.MAGMA_BLOCK, 1.4);
                        h.v().igniteForSeconds(3);
                        Moves.hit(h.c(), h.v(), h.pow() * 0.5);
                        return;
                    }
                    if (!h.every("hf_kreis", 2, 8)) return;
                    Vec3 at = h.v().position();
                    Effects.ring(h.l(), at.add(0, 0.2, 0), 3, ParticleTypes.FLAME, 24);
                    for (LivingEntity e : Moves.foes(h.p(), at, 3)) { e.igniteForSeconds(4); Moves.hit(h.c(), e, h.pow() * 0.5); spike(h.c(), e, Blocks.MAGMA_BLOCK, 1.2); }
                })
                .slow((c, st) -> {
                    if (!st.on("hf_form")) return;
                    Vec3 at = c.p().position();
                    c.l().sendParticles(ParticleTypes.FLAME, at.x, at.y + 1, at.z, 6, 0.4, 0.6, 0.4, 0.02);
                    c.l().sendParticles(Effects.dust(GLUT, 1.4f), at.x, at.y + 2.1, at.z, 4, 0.3, 0.1, 0.3, 0);
                });
    }
}
