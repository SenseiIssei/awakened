package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Prunksets der Reiche ab der Himmelswerft. */
final class GearPrunkSets2 {
    private GearPrunkSets2() {}

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    static void register() {
        ausguck();
        moderkrone();
        rosenwacht();
        kettenbund();
        samum();
        zweitschrift();
        galavorstellung();
        grossesHerz();
    }

    // ---------------------------------------------------------------- Himmelswerft

    private static void ausguck() {
        String id = "ausguck";
        SetDef s = GearPrunkSets.s(id, "Ausguck", Realm.WERFT, GearDb.LEATHER, 0x3E5A78, TrimMaterials.COPPER, TrimPatterns.COAST,
                "Ausguckhaube", "Ausguckmantel", "Ausguckhose", "Ausguckstiefel",
                "Eine Sturmmöwe kreist über dir und stößt alle 2,5 s auf dein letztes Ziel herab.",
                "Jeder dritte Sturzflug bringt den Blitz mit: er trifft alles daneben und reißt es hoch.",
                "Land sieht man von hier nicht. Ärger schon.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, new PrunkFx.Mate() {
            LivingEntity prey;
            int dive, rise;
            Vec3 at = pos(c).add(0, 3, 0), face = new Vec3(0, 0, 1);

            @Override public void tick(Ctx x, GearState t, List<Display> ds, int n) {
                if (ds.size() < 4) {
                    Deko.remove(ds);
                    ds.add(PrunkFx.block(x, at, Blocks.WOOL.pick(DyeColor.WHITE), 0.3, 0.22, 0.6, PrunkFx.MATE_LIFE));
                    ds.add(PrunkFx.block(x, at, Blocks.WOOL.pick(DyeColor.LIGHT_GRAY), 0.7, 0.06, 0.32, PrunkFx.MATE_LIFE));
                    ds.add(PrunkFx.block(x, at, Blocks.WOOL.pick(DyeColor.LIGHT_GRAY), 0.7, 0.06, 0.32, PrunkFx.MATE_LIFE));
                    ds.add(PrunkFx.block(x, at, Blocks.WOOL.pick(DyeColor.ORANGE), 0.1, 0.1, 0.25, PrunkFx.MATE_LIFE));
                }
                if (prey != null && !Moves.valid(x.p(), prey)) { prey = null; dive = 0; }
                Vec3 old = at, want = PrunkFx.around(pos(x), n * 0.09, 2.2, 3 + 0.2 * Math.sin(n * 0.1));
                if (dive > 0 && prey != null) want = Moves.mid(prey);
                at = at.distanceToSqr(want) > 400 ? want : at.add(want.subtract(at).scale(dive > 0 ? 0.3 : rise > 0 ? 0.1 : 0.25));
                if (rise > 0) rise--;
                Vec3 d = at.subtract(old);
                if (d.horizontalDistanceSqr() > 1e-4) face = d.normalize();
                Vec3 flat = new Vec3(face.x, 0, face.z), side = PrunkFx.side(flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize());
                Quaternionf q = PrunkFx.yaw(face).rotateX((float) -Math.asin(Math.max(-1, Math.min(1, face.y))));
                float flap = dive > 0 ? 0.9f : 0.45f * (float) Math.sin(n * 0.5);
                Deko.move(ds.get(0), at);
                Deko.move(ds.get(1), at.add(side.scale(0.42)).add(0, 0.05 + flap * 0.25, 0));
                Deko.move(ds.get(2), at.add(side.scale(-0.42)).add(0, 0.05 + flap * 0.25, 0));
                Deko.move(ds.get(3), at.add(face.scale(0.38)));
                PrunkFx.spin(ds.get(0), 0.3, 0.22, 0.6, q);
                PrunkFx.spin(ds.get(1), 0.7, 0.06, 0.32, new Quaternionf(q).rotateZ(-flap));
                PrunkFx.spin(ds.get(2), 0.7, 0.06, 0.32, new Quaternionf(q).rotateZ(flap));
                PrunkFx.spin(ds.get(3), 0.1, 0.1, 0.25, q);
                if (dive > 0 && --dive == 0 && prey != null) strike(x, t);
                if (dive > 0 || n % 50 != 25) return;
                prey = t.lastTarget != null && x.l().getEntity(t.lastTarget) instanceof LivingEntity e && Moves.foe(x.p(), e) && e.distanceToSqr(x.p()) < 196 ? e : PrunkFx.seenFirst(x.p(), 10);
                if (prey == null) return;
                dive = 10;
                Moves.sound(x.l(), at, SoundEvents.PARROT_FLY, 1f, 0.8f);
            }

            private void strike(Ctx x, GearState t) {
                double pow = PrunkFx.power(x.p(), id);
                rise = 20;
                Moves.hit(x, prey, pow * 0.35);
                Effects.burst(x.l(), Moves.mid(prey), ParticleTypes.CRIT, 8, 0.2, 0.2);
                Moves.sound(x.l(), at, SoundEvents.PHANTOM_BITE, 0.7f, 1.6f);
                if (PrunkFx.worn(x.p(), id) < 4 || t.add("ps_sturz", 1, 3) < 3) return;
                t.put("ps_sturz", 0);
                Vec3 g = prey.position();
                Effects.line(x.l(), g.add(0, 9, 0), g, ParticleTypes.ELECTRIC_SPARK, 0.2);
                Moves.nova(x, g, 3, pow * 0.5, 0, ParticleTypes.ELECTRIC_SPARK);
                for (LivingEntity e : Moves.foes(x.p(), g, 3)) Moves.push(e, g, 0.1, 0.7);
                Moves.sound(x.l(), g, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.2f);
            }
        }));
    }

    // ---------------------------------------------------------------- Pilzgruft

    private static void moderkrone() {
        String id = "moderkrone";
        SetDef s = GearPrunkSets.s(id, "Moderkrone", Realm.PILZ, GearDb.LEATHER, 0x7A4A3A, TrimMaterials.REDSTONE, TrimPatterns.WILD,
                "Moderhut", "Modermantel", "Moderrock", "Modertritt",
                "In Bewegung wachsen Pilze in deiner Spur (höchstens 6). Tritt ein Gegner darauf, platzt er: Schaden und Gift.",
                "Platzt einer, platzen alle in 4 Blöcken mit, und jeder heilt dich ein wenig.",
                "Alles wächst nach, nur anders.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, new PrunkFx.Mate() {
            final List<Vec3> spots = new ArrayList<>();
            int next;

            @Override public void tick(Ctx x, GearState t, List<Display> ds, int n) {
                while (spots.size() > ds.size()) spots.removeFirst();
                if (n >= next && t.moving && x.p().onGround()) {
                    next = n + 20;
                    Vec3 g = pos(x);
                    boolean near = false;
                    for (Vec3 q : spots) near |= q.distanceToSqr(g) < 0.6;
                    if (!near) {
                        if (ds.size() >= 6) { Deko.remove(ds.removeFirst()); spots.removeFirst(); }
                        Display d = PrunkFx.block(x, g, n % 40 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM, 0.2, 0.2, 0.2, 240);
                        if (d != null) {
                            ds.add(d);
                            spots.add(g);
                            Moves.later(x, 1, () -> PrunkFx.shape(d, 1.1, 1.1, 1.1, new Quaternionf(), 8));
                        }
                    }
                }
                if (n % 4 != 0) return;
                for (int k = 0; k < spots.size(); k++) {
                    if (Moves.foes(x.p(), spots.get(k).add(0, 0.6, 0), 0.9).isEmpty()) continue;
                    burst(x, ds, k);
                    return;
                }
            }

            private void burst(Ctx x, List<Display> ds, int k) {
                double pow = PrunkFx.power(x.p(), id);
                Vec3 at = spots.get(k);
                boolean all = PrunkFx.worn(x.p(), id) >= 4;
                for (int j = spots.size() - 1; j >= 0; j--) {
                    Vec3 q = spots.get(j);
                    if (j != k && (!all || q.distanceToSqr(at) > 16)) continue;
                    Moves.nova(x, q, 2.2, pow * (j == k ? 0.4 : 0.22), 0, dust(0xC87A5A, 1.2));
                    for (LivingEntity e : Moves.foes(x.p(), q, 2.2)) Moves.effect(x, e, MobEffects.POISON, 50, 0);
                    Effects.burst(x.l(), q.add(0, 0.5, 0), ParticleTypes.CAMPFIRE_COSY_SMOKE, 3, 0.3, 0.01);
                    Moves.sound(x.l(), q, SoundEvents.FUNGUS_BREAK, 1f, 0.8f);
                    if (all) GearCombat.heal(x.p(), 0.6);
                    Deko.remove(ds.remove(j));
                    spots.remove(j);
                }
            }
        }));
    }

    // ---------------------------------------------------------------- Dornenglashaus

    private static void rosenwacht() {
        String id = "rosenwacht";
        SetDef s = GearPrunkSets.s(id, "Rosenwacht", Realm.DORN, GearDb.COPPER, -1, TrimMaterials.REDSTONE, TrimPatterns.VEX,
                "Rosenhaube", "Rosenharnisch", "Rosenschienen", "Rosenschuhe",
                "Jeder Treffer gegen dich lässt eine Rose an dir blühen (höchstens 5): je Rose 2 % weniger Schaden.",
                "Bei fünf Rosen entlädt dein nächster Hieb einen Blütensturm: er trifft ringsum und heilt dich.",
                "Gepflückt hat sie noch keiner zweimal.");
        s.fx2.reduce((p, st) -> 0.02 * st.get("ps_rose")).hurt((c, st, att, taken) -> {
            if (!st.ready("ps_bluehen", 12)) return;
            st.hold("ps_welken", 400);
            if (st.add("ps_rose", 1, 5) >= 5 && PrunkFx.worn(c.p(), id) >= 4) Moves.say(c.p(), "Blütensturm bereit", ChatFormatting.RED);
            Moves.sound(c.l(), pos(c), SoundEvents.SWEET_BERRY_BUSH_PLACE, 0.8f, 1.3f);
        }).slow((c, st) -> {
            if (st.get("ps_rose") > 0 && st.free("ps_welken")) {
                st.add("ps_rose", -1, 5);
                st.hold("ps_welken", 60);
            }
            PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                PrunkFx.fit(ds, (int) t.get("ps_rose"), k -> PrunkFx.item(x, pos(x).add(0, 1, 0), Items.POPPY, 0.7, PrunkFx.MATE_LIFE));
                for (int k = 0; k < ds.size(); k++) {
                    double a = n * 0.03 + k * Math.PI * 2 / 5;
                    Deko.move(ds.get(k), PrunkFx.around(pos(x), a, 0.9, 0.5 + 0.28 * k));
                    if (n % 4 == 0) Deko.turn(ds.get(k), new Quaternionf().rotateY((float) -a), 0.7f);
                }
                if (n % 12 == 0 && !ds.isEmpty()) x.l().sendParticles(ParticleTypes.CHERRY_LEAVES, pos(x).x, pos(x).y + 1.2, pos(x).z, 1, 0.5, 0.5, 0.5, 0);
            });
        });
        s.fx4.hit(h -> {
            if (h.st().get("ps_rose") < 5 || !h.st().ready("ps_sturm", 60)) return;
            h.st().put("ps_rose", 0);
            h.later(1, () -> {
                Moves.nova(h.c(), pos(h.c()), 5, h.pow() * 1.0, 0.3, ParticleTypes.CHERRY_LEAVES);
                Effects.burst(h.l(), pos(h.c()).add(0, 1, 0), dust(0xD03058, 1.5), 60, 2, 0);
                GearCombat.heal(h.p(), 3);
                Moves.sound(h.l(), pos(h.c()), SoundEvents.AZALEA_LEAVES_BREAK, 1.4f, 0.6f);
            });
        });
    }

    // ---------------------------------------------------------------- Kettengefaengnis

    private static void kettenbund() {
        String id = "kettenbund";
        SetDef s = GearPrunkSets.s(id, "Kettenbund", Realm.KETTE, GearDb.CHAIN, -1, TrimMaterials.NETHERITE, TrimPatterns.RIB,
                "Bundhaube", "Bundpanzer", "Bundschienen", "Bundtritt",
                "Eine Kette bindet dich an dein letztes Ziel: es kommt nicht weiter als 6 Blöcke weg und nimmt 8 % mehr Schaden.",
                "Fällt es, springt die Kette auf drei Gegner über, reißt sie heran und trifft sie (5 s).",
                "Beide Enden behaupten, frei zu sein.");
        s.fx2.bonus((p, st, v, r) -> v.getUUID().equals(st.lastTarget) && Fx.now() - st.lastHitTick < 100 ? 0.08 : 0)
                .slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                    LivingEntity v = t.lastTarget != null && Fx.now() - t.lastHitTick < 100 && x.l().getEntity(t.lastTarget) instanceof LivingEntity e && Moves.valid(x.p(), e) && e.distanceToSqr(x.p()) < 256 ? e : null;
                    if (v == null) { Deko.remove(ds); return; }
                    Vec3 a = pos(x).add(0, 0.9, 0), b = Moves.mid(v), d = b.subtract(a);
                    double seg = d.length() / 6;
                    PrunkFx.fit(ds, 6, k -> PrunkFx.block(x, a, Blocks.IRON_CHAIN, 0.8, 0.8, 0.8, PrunkFx.MATE_LIFE));
                    float yaw = (float) Math.atan2(d.x, d.z), pitch = (float) Math.acos(Math.max(-1, Math.min(1, d.y / Math.max(0.01, d.length()))));
                    for (int k = 0; k < ds.size(); k++) {
                        double w = (k + 0.5) / 6;
                        Deko.move(ds.get(k), a.lerp(b, w).add(0, -0.25 * Math.sin(Math.PI * w), 0));
                        PrunkFx.spin(ds.get(k), 0.8, Math.max(0.2, seg), 0.8, new Quaternionf().rotateY(yaw).rotateX(pitch));
                    }
                    if (d.length() > 6) Moves.pull(v, pos(x), 0.5, 0);
                }));
        s.fx4.kill((c, st, v, q) -> {
            if (q || !st.ready("ps_sprung", 100)) return;
            Vec3 at = Moves.mid(v);
            Moves.later(c, 2, () -> {
                int n = 0;
                for (LivingEntity e : Moves.foes(c.p(), at, 8)) {
                    if (e == v || ++n > 3) continue;
                    Effects.line(c.l(), at, Moves.mid(e), dust(0x8A8F9A, 1.1), 0.25);
                    Moves.hit(c, e, c.pow() * 0.5);
                    Moves.steps(c, 1, 1, 8, i -> { if (Moves.valid(c.p(), e)) Moves.pull(e, pos(c), 0.6, i == 0 ? 0.2 : 0); return true; });
                }
                if (n > 0) Moves.sound(c.l(), at, SoundEvents.CHAIN_PLACE, 1.4f, 0.6f);
            });
        });
    }

    // ---------------------------------------------------------------- Sturmkarawane

    private static void samum() {
        String id = "samum";
        SetDef s = GearPrunkSets.s(id, "Samum", Realm.DUENE, GearDb.LEATHER, 0xC86A2C, TrimMaterials.GOLD, TrimPatterns.DUNE,
                "Samumtuch", "Samumgewand", "Samumschärpe", "Samumläufer",
                "Drei Sandklingen folgen dir. Jeder fünfte Hieb schickt eine in gerader Linie durch alles.",
                "Manche Treffer (20 %) gehen halb durch dich hindurch wie durch Sand und werfen den Angreifer zurück (3 s).",
                "Er fragt nicht, wem die Spur gehört.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            int want = 3;
            PrunkFx.fit(ds, want, k -> PrunkFx.block(x, pos(x).add(0, 1.2, 0), Blocks.CUT_RED_SANDSTONE, 0.1, 1.0, 0.28, PrunkFx.MATE_LIFE));
            Vec3 f = Actives.flat(x.p()), side = PrunkFx.side(f);
            for (int k = 0; k < ds.size(); k++) {
                Vec3 q = pos(x).add(f.scale(-0.7)).add(side.scale((k - 1) * 0.65)).add(0, 1.1 + (k == 1 ? 0.35 : 0) + 0.08 * Math.sin(n * 0.1 + k * 2), 0);
                boolean away = t.on("ps_klinge" + k);
                Deko.move(ds.get(k), away ? q.add(0, -0.4, 0) : q);
                if (n % 4 == 0) PrunkFx.shape(ds.get(k), 0.1, away ? 0.15 : 1.0, 0.28, PrunkFx.yaw(f).rotateZ((1 - k) * 0.35f), 4);
            }
            if (n % 6 == 0) x.l().sendParticles(GearSets.block(Blocks.RED_SAND), pos(x).x - f.x * 0.7, pos(x).y + 0.6, pos(x).z - f.z * 0.7, 2, 0.5, 0.4, 0.5, 0);
        })).hit(h -> {
            if (!h.every("ps_klingen", 5, 20)) return;
            int k = (int) h.st().get("ps_reihe") % 3;
            h.st().put("ps_reihe", k + 1);
            h.st().hold("ps_klinge" + k, 60);
            Vec3 from = pos(h.c()).add(0, 1.1, 0), d = h.v().position().subtract(pos(h.c())).multiply(1, 0, 1);
            if (d.lengthSqr() < 1e-3) return;
            Vec3 dir = d.normalize();
            Display blade = PrunkFx.block(h.c(), from, Blocks.CUT_RED_SANDSTONE, 0.1, 1.0, 0.5, 30);
            PrunkFx.shape(blade, 0.12, 1.1, 0.6, PrunkFx.yaw(dir).rotateX(0.4f), 1);
            PrunkFx.lob(h.c(), blade, from, from.add(dir.scale(11)), 11, 0, at -> Effects.burst(h.l(), at, GearSets.block(Blocks.RED_SAND), 14, 0.4, 0.1));
            h.later(1, () -> Moves.bolt(h.c(), from, dir, 1.0, 11, 1.1, true, GearSets.block(Blocks.RED_SAND), (e, at) -> Moves.hit(h.c(), e, h.pow() * 0.4), null));
            Moves.sound(h.l(), from, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.6f, 1.3f);
        });
        s.fx4.absorb((c, st, src, a) -> {
            if (a < 1 || !WeaponFx.roll(c.p(), 0.20) || !st.ready("ps_huelle", 60)) return a;
            Effects.burst(c.l(), pos(c).add(0, 1, 0), GearSets.block(Blocks.RED_SAND), 40, 0.5, 0.1);
            Moves.sound(c.l(), pos(c), SoundEvents.SAND_BREAK, 1.2f, 0.7f);
            if (src.getEntity() instanceof LivingEntity att && Moves.valid(c.p(), att) && att.distanceToSqr(c.p()) < 25) Moves.later(c, 1, () -> {
                Moves.push(att, pos(c), 1.0, 0.25);
                Moves.hit(c, att, c.pow() * 0.35);
            });
            return a * 0.5f;
        });
    }

    // ---------------------------------------------------------------- Spiegelarchiv

    private static void zweitschrift() {
        String id = "zweitschrift";
        SetDef s = GearPrunkSets.s(id, "Zweitschrift", Realm.SPIEGEL, GearDb.IRON, -1, TrimMaterials.DIAMOND, TrimPatterns.EYE,
                "Zweitgesicht", "Zweithaut", "Zweitrock", "Zweitschritt",
                "Dein Spiegelbild steht neben dir und wiederholt jeden dritten Hieb auf einen zweiten Gegner.",
                "Ein harter Treffer (15 % deines Lebens) zerbricht es statt dich: die Hälfte verpufft, Splitter treffen ringsum (12 s).",
                "Im Original stand etwas anderes.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            if (t.on("ps_bruch")) { Deko.remove(ds); return; }
            Vec3 f = Actives.flat(x.p()), side = PrunkFx.side(f), at = pos(x).add(side.scale(-1.3)).add(f.scale(0.2));
            double[][] size = {{0.46, 0.72, 0.26}, {0.44, 0.44, 0.44}, {0.2, 0.72, 0.22}, {0.2, 0.72, 0.22}, {0.16, 0.66, 0.2}};
            if (ds.size() < 5) {
                Deko.remove(ds);
                for (double[] z : size) ds.add(PrunkFx.block(x, at, Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE), z[0], z[1], z[2], PrunkFx.MATE_LIFE));
            }
            double leg = t.moving ? Math.sin(n * 0.6) * 0.22 : 0;
            boolean slash = t.on("ps_hieb");
            Deko.move(ds.get(0), at.add(0, 0.72, 0));
            Deko.move(ds.get(1), at.add(0, 1.44, 0));
            Deko.move(ds.get(2), at.add(side.scale(0.12)).add(f.scale(leg)));
            Deko.move(ds.get(3), at.add(side.scale(-0.12)).add(f.scale(-leg)));
            Deko.move(ds.get(4), at.add(side.scale(-0.32)).add(0, 0.78, 0).add(f.scale(slash ? 0.1 : 0)));
            if (n % 3 == 0) for (int k = 0; k < 5; k++) {
                Quaternionf q = PrunkFx.yaw(f);
                if (k == 4 && slash) q.rotateX(1.4f);
                PrunkFx.shape(ds.get(k), size[k][0], size[k][1], size[k][2], q, 3);
            }
            if (n % 8 == 0) x.l().sendParticles(dust(0xC9D6FF, 0.8), at.x, at.y + 1, at.z, 1, 0.3, 0.5, 0.3, 0);
        })).hit(h -> {
            if (h.st().on("ps_bruch") || !h.every("ps_zweit", 3, 16)) return;
            h.st().hold("ps_hieb", 8);
            LivingEntity o = Moves.nearest(h.p(), h.v().position(), 6, Set.of(h.v()));
            LivingEntity t = o != null ? o : h.v();
            h.later(3, () -> {
                if (!Moves.valid(h.p(), t)) return;
                Vec3 from = pos(h.c()).add(PrunkFx.side(Actives.flat(h.p())).scale(-1.3)).add(0, 1.2, 0);
                Effects.line(h.l(), from, Moves.mid(t), dust(0xC9D6FF, 0.9), 0.4);
                h.l().sendParticles(ParticleTypes.SWEEP_ATTACK, Moves.mid(t).x, Moves.mid(t).y, Moves.mid(t).z, 1, 0, 0, 0, 0);
                Moves.hit(h.c(), t, h.pow() * 0.3);
                Moves.sound(h.l(), from, SoundEvents.AMETHYST_CLUSTER_HIT, 0.8f, 1.4f);
            });
        });
        s.fx4.absorb((c, st, src, a) -> {
            if (a < c.p().getMaxHealth() * 0.15f || !st.ready("ps_bruch", 240)) return a;
            Vec3 at = pos(c).add(PrunkFx.side(Actives.flat(c.p())).scale(-1.3));
            Effects.burst(c.l(), at.add(0, 1, 0), GearSets.block(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)), 50, 0.4, 0.2);
            Moves.sound(c.l(), at, SoundEvents.GLASS_BREAK, 1.4f, 0.8f);
            Moves.later(c, 1, () -> Moves.nova(c, at, 4, c.pow() * 0.8, 0.3, ParticleTypes.CRIT));
            return a * 0.5f;
        });
    }

    // ---------------------------------------------------------------- Maskenzirkus

    private static void galavorstellung() {
        String id = "galavorstellung";
        SetDef s = GearPrunkSets.s(id, "Galavorstellung", Realm.MASKE, GearDb.GOLD, -1, TrimMaterials.AMETHYST, TrimPatterns.FLOW,
                "Galamaske", "Galafrack", "Galahose", "Galaschuhe",
                "Jeder Hieb ohne Gegentreffer bringt Applaus (höchstens 10): je 1,5 % mehr Schaden. Ein Treffer gegen dich kostet zwei.",
                "Bei vollem Applaus gehen die Lichter an: 5 s lang Feuerwerk auf Gegner ringsum (12 s).",
                "Die erste Reihe bleibt besser leer.");
        s.fx2.bonus((p, st, v, r) -> 0.015 * st.get("ps_applaus")).hit(h -> {
            if (h.st().on("ps_gala") || !h.st().ready("ps_klatschen", 8)) return;
            double n = h.st().add("ps_applaus", 1, 10);
            if (n == 5 || n == 10) Moves.sound(h.l(), pos(h.c()), SoundEvents.NOTE_BLOCK_SNARE.value(), 0.8f, n == 10 ? 1.4f : 1f);
            if (n < 10 || h.lo().set(id) < 4 || !h.st().ready("ps_gala#", 240)) return;
            h.st().put("ps_applaus", 0);
            h.st().hold("ps_gala", 100);
            Moves.say(h.p(), "Vorhang auf!", ChatFormatting.LIGHT_PURPLE);
            Ctx c = h.c();
            Moves.steps(c, 1, 5, 20, i -> {
                List<LivingEntity> ts = Moves.foes(c.p(), pos(c), 8);
                if (ts.isEmpty()) return true;
                LivingEntity t = ts.get(i % ts.size());
                Vec3 m = Moves.mid(t);
                int rgb = new int[]{0xFF4F8B, 0xFFD040, 0x40C0FF, 0x80E060}[i % 4];
                Effects.line(c.l(), m.add(PrunkFx.rnd(c) * 3, 5, PrunkFx.rnd(c) * 3), m, ParticleTypes.FIREWORK, 0.5);
                Effects.burst(c.l(), m, dust(rgb, 1.5), 16, 0.7, 0);
                Effects.burst(c.l(), m, ParticleTypes.FIREWORK, 10, 0.2, 0.15);
                for (LivingEntity e : Moves.foes(c.p(), m, 1.8)) Moves.hit(c, e, c.pow() * 0.14);
                Moves.sound(c.l(), m, i % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_BLAST : SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.7f, 1f);
                return true;
            });
        }).hurt((c, st, att, taken) -> st.put("ps_applaus", Math.max(0, st.get("ps_applaus") - 2))).slow((c, st) -> {
            if (Fx.now() - st.lastFight > 200) st.put("ps_applaus", 0);
            PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                boolean gala = t.on("ps_gala");
                int want = gala ? 3 : t.get("ps_applaus") >= 5 ? 1 : 0;
                DyeColor[] col = {DyeColor.YELLOW, DyeColor.MAGENTA, DyeColor.LIGHT_BLUE};
                PrunkFx.fit(ds, want, k -> PrunkFx.block(x, pos(x), Blocks.STAINED_GLASS.pick(col[k]), 0.5, 5, 0.5, PrunkFx.MATE_LIFE));
                for (int k = 0; k < ds.size(); k++) {
                    double a = n * 0.08 + k * Math.PI * 2 / 3;
                    // Lichtkegel: oben verankert, der Fuss wandert.
                    Deko.move(ds.get(k), gala ? PrunkFx.around(pos(x), a, 2, 0) : pos(x).add(0, 0.02, 0));
                    if (n % 4 == 0) PrunkFx.shape(ds.get(k), gala ? 0.5 : 1.4, gala ? 5 : 0.06, gala ? 0.5 : 1.4, gala ? PrunkFx.yaw(new Vec3(Math.cos(a), 0, Math.sin(a))).rotateX(-0.35f) : new Quaternionf().rotateY(n * 0.05f), 4);
                }
                if (want > 0 && n % 5 == 0) x.l().sendParticles(dust(0xFFE070, 0.9), pos(x).x, pos(x).y + 2.2, pos(x).z, 3, 0.4, 0.8, 0.4, 0);
            });
        });
    }

    // ---------------------------------------------------------------- Walkadaver

    private static void grossesHerz() {
        String id = "grosses_herz";
        SetDef s = GearPrunkSets.s(id, "Großes Herz", Realm.WAL, GearDb.NETHERITE, -1, TrimMaterials.QUARTZ, TrimPatterns.RIB,
                "Herzhaube", "Herzkammer", "Herzwand", "Herzschritt",
                "Im Kampf schlägt ein zweites Herz: alle 3 s trifft sein Schlag die Gegner ringsum und heilt dich ein wenig.",
                "Je weniger Leben du hast, desto schneller schlägt es (bis 1 s), und jeder Schlag stößt zurück.",
                "Es schlug schon, als das Meer noch dachte.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            Vec3 f = Actives.flat(x.p()), at = pos(x).add(f.scale(-0.45)).add(0, 1.25, 0);
            if (ds.size() < 2) {
                Deko.remove(ds);
                ds.add(PrunkFx.block(x, at, Blocks.NETHER_WART_BLOCK, 0.42, 0.42, 0.42, PrunkFx.MATE_LIFE));
                ds.add(PrunkFx.block(x, at, Blocks.RED_NETHER_BRICKS, 0.14, 0.3, 0.14, PrunkFx.MATE_LIFE));
            }
            boolean four = PrunkFx.worn(x.p(), id) >= 4;
            double hp = x.p().getHealth() / Math.max(1f, x.p().getMaxHealth());
            int every = four ? (int) Math.max(20, 60 * Math.min(1, 0.2 + hp * 0.8)) : 60;
            boolean fight = Fx.now() - t.lastFight < 160;
            if (fight && t.ready("ps_herz", every)) {
                t.hold("ps_herzton", 6);
                double pow = PrunkFx.power(x.p(), id);
                Moves.nova(x, pos(x), 4, pow * 0.22, four ? 0.45 : 0, dust(0xD85A7A, 1.2));
                GearCombat.heal(x.p(), 0.5);
                Moves.sound(x.l(), at, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.9f);
            }
            double z = t.on("ps_herzton") ? 0.62 : 0.4 + 0.02 * Math.sin(n * 0.15);
            Deko.move(ds.get(0), at);
            Deko.move(ds.get(1), at.add(0, 0.22, 0));
            if (n % 2 == 0) {
                PrunkFx.spin(ds.get(0), z, z, z, PrunkFx.yaw(f).rotateZ(0.6f));
                PrunkFx.shape(ds.get(1), 0.14, 0.3, 0.14, PrunkFx.yaw(f).rotateZ(-0.4f), 2);
            }
        }));
    }
}
