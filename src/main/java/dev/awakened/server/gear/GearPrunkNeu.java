package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.Skills;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Prunkwaffen, dritter Teil: Himmelswerft, Pilzgruft, Dornenglashaus, Kettengefaengnis, Sturmkarawane, Spiegelarchiv, Maskenzirkus, Walkadaver. */
final class GearPrunkNeu {
    private GearPrunkNeu() {}

    private static GearDef w(String id, String name, GearType t, Realm r, Item base) { return GearPrunkWaffen.w(id, name, t, r, base); }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static Vec3 hand(Ctx c) { return Actives.hand(c.p()); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    private static Block wool(DyeColor d) { return Blocks.WOOL.pick(d); }

    static void register() {
        werft();
        pilz();
        dorn();
        kette();
        duene();
        spiegel();
        maske();
        wal();
    }

    // ---------------------------------------------------------------- Himmelswerft

    private static void werft() {
        w("enterspiess", "Enterspieß", GearType.SPEER, Realm.WERFT, Items.IRON_SPEAR)
                .passive("Bis 2 s nach einem Sprung triffst du 20 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> st.on("pk_sprung") ? 0.20 : 0).slow((c, st) -> { if (!c.p().onGround() && !c.p().isInWater()) st.hold("pk_sprung", 40); }))
                .cast("Kielholen", 20, "Hakt bis zu vier Gegner fest, schleift sie 3 s hinter dir her und lässt sie zusammenkrachen.", (c, st) -> {
                    List<LivingEntity> ts = new ArrayList<>();
                    for (LivingEntity e : PrunkFx.seen(c.p(), 12)) if (ts.size() < 4) ts.add(e);
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    List<Display> ds = new ArrayList<>();
                    for (LivingEntity e : ts) ds.add(PrunkFx.block(c, Moves.mid(e), Blocks.IRON_BLOCK, 0.2, 0.5, 0.2, 80));
                    PrunkFx.run(c, ds, 1, 60, i -> {
                        Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), back = pos(c).add(f.scale(-2.6));
                        for (int k = 0; k < ts.size(); k++) {
                            LivingEntity e = ts.get(k);
                            if (!Moves.valid(c.p(), e)) { Deko.remove(ds.get(k)); continue; }
                            PrunkFx.carry(c, e, back.add(side.scale((k - (ts.size() - 1) / 2.0) * 1.2)), 0.8);
                            Deko.move(ds.get(k), Moves.mid(e));
                            PrunkFx.spin(ds.get(k), 0.2, 0.6, 0.2, new Quaternionf().rotateXYZ(i * 0.2f, 0, 0.7f));
                            if (i % 2 == 0) Effects.line(c.l(), pos(c).add(0, 1, 0), Moves.mid(e), dust(0x8A6B4A, 0.7), 0.5);
                            if (i % 10 == 9) Moves.hit(c, e, c.pow() * 0.12);
                        }
                        if (i % 8 == 0) Moves.sound(c.l(), pos(c), SoundEvents.CHAIN_PLACE, 0.8f, 0.8f);
                        return true;
                    }, () -> {
                        for (LivingEntity e : ts) {
                            if (!Moves.valid(c.p(), e)) continue;
                            Moves.hit(c, e, c.pow() * 0.95);
                            Moves.slow(c, e, 30, 3);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.CRIT, 14, 0.3, 0.2);
                        }
                        Moves.sound(c.l(), pos(c), SoundEvents.ANVIL_LAND, 0.9f, 0.7f);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.TRIDENT_THROW.value(), 1f, 0.8f);
                    return true;
                }).flavor("Wer einmal hängt, fährt mit.");

        w("takelbogen", "Takelbogen", GearType.BOGEN, Realm.WERFT, Items.BOW)
                .passive("Jeder dritte Treffer schickt eine Bö hinterher, die Ziel und Nachbarn wegfegt.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.every("pk_boe", 3, 16)) return;
                    Vec3 from = pos(h.c());
                    h.later(2, () -> {
                        for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 2.8)) {
                            Moves.hit(h.c(), e, h.pow() * 0.25);
                            Moves.push(e, from, 0.8, 0.25);
                        }
                        Vec3 m = Moves.mid(h.v());
                        h.l().sendParticles(ParticleTypes.GUST, m.x, m.y, m.z, 1, 0, 0, 0, 0);
                        Moves.sound(h.l(), m, SoundEvents.WIND_CHARGE_BURST.value(), 0.8f, 1f);
                    });
                }))
                .cast("Luftschiff", 24, "Ein Luftschiff zieht über die Stelle hinweg und wirft Fässer ab.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 24), f = Actives.flat(c.p()), side = PrunkFx.side(f);
                    List<Display> ds = new ArrayList<>();
                    Vec3 start = at.add(f.scale(-8)).add(0, 7, 0);
                    Quaternionf q = PrunkFx.yaw(f);
                    double[][] size = {{1.2, 0.6, 2.6}, {2.0, 1.5, 4.2}, {1.4, 1.9, 3.0}, {0.08, 1.2, 0.08}, {0.08, 1.2, 0.08}, {0.1, 1.2, 0.9}};
                    Block[] mat = {Blocks.SPRUCE_PLANKS, wool(DyeColor.WHITE), wool(DyeColor.LIGHT_BLUE), Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS, wool(DyeColor.RED)};
                    Vec3[] off = {new Vec3(0, 0, 0), new Vec3(0, 1.4, 0), new Vec3(0, 1.2, 0), f.scale(1).add(0, 0.5, 0), f.scale(-1).add(0, 0.5, 0), f.scale(-2.3).add(0, 1.5, 0)};
                    for (int k = 0; k < mat.length; k++) {
                        Display d = PrunkFx.block(c, start.add(off[k]), mat[k], size[k][0], size[k][1], size[k][2], 120);
                        PrunkFx.shape(d, size[k][0], size[k][1], size[k][2], q, 1);
                        ds.add(d);
                    }
                    PrunkFx.run(c, ds, 1, 90, i -> {
                        Vec3 m = start.add(f.scale(i * 0.18)).add(0, 0.2 * Math.sin(i * 0.1), 0);
                        for (int k = 0; k < ds.size(); k++) Deko.move(ds.get(k), m.add(off[k]));
                        c.l().sendParticles(ParticleTypes.CLOUD, m.x, m.y - 0.2, m.z, 2, 0.6, 0.1, 0.6, 0.01);
                        if (i < 22 || i > 72 || i % 6 != 0) return true;
                        Vec3 to = Moves.ground(c.l(), m.add(side.scale(PrunkFx.rnd(c) * 3)).add(0, -5, 0));
                        Display fass = PrunkFx.block(c, m, Blocks.BARREL, 0.5, 0.6, 0.5, 40);
                        PrunkFx.lob(c, fass, m, to, 14, 0.4, g -> {
                            Moves.nova(c, g, 2.6, c.pow() * 0.42, 0.25, ParticleTypes.ELECTRIC_SPARK);
                            c.l().sendParticles(ParticleTypes.EXPLOSION, g.x, g.y + 0.5, g.z, 1, 0.2, 0.2, 0.2, 0);
                            Moves.sound(c.l(), g, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.3f);
                        });
                        Moves.sound(c.l(), m, SoundEvents.CROSSBOW_SHOOT, 0.7f, 0.6f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), start, SoundEvents.BREEZE_WHIRL, 1.4f, 0.6f);
                    return true;
                }).flavor("Die Sehne war einmal ein Großsegel.");
    }

    // ---------------------------------------------------------------- Pilzgruft

    private static void pilz() {
        w("myzelstab", "Myzelstab", GearType.STAB, Realm.PILZ, Items.STONE_SWORD).model("red_mushroom")
                .passive("Hiebe impfen Sporen ein (höchstens 5). Fällt ein Geimpfter, platzt er, und die Sporen springen über.")
                .with(f -> f.hit(h -> {
                    int n = h.st().addStack("pk_spore", h.v().getUUID(), 5, 160, 9);
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.CRIMSON_SPORE, 4 + n * 3, 0.4, 0.02);
                }).kill((c, st, v, quiet) -> {
                    int n = st.stack("pk_spore", v.getUUID());
                    if (n == 0 || quiet || !st.ready("pk_sporen", 10)) return;
                    Vec3 at = v.position();
                    Moves.later(c, 1, () -> {
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 3.6)) {
                            Moves.hit(c, e, c.pow() * 0.12 * n);
                            for (int k = 0; k < n; k++) st.addStack("pk_spore", e.getUUID(), 5, 160, 0);
                        }
                        Effects.burst(c.l(), at.add(0, 0.8, 0), dust(0xC87A5A, 1.4), 40, 1.4, 0.02);
                        Moves.sound(c.l(), at, SoundEvents.FUNGUS_BREAK, 1.2f, 0.7f);
                    });
                }))
                .cast("Hexenring", 20, "Ein Ring aus Pilzen schließt sich 4 s um die Stelle. Keiner kommt heraus, dann platzen die Hüte.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 18);
                    List<Display> ds = new ArrayList<>();
                    List<Vec3> where = new ArrayList<>();
                    PrunkFx.run(c, ds, 1, 92, i -> {
                        if (i < 20 && i % 2 == 0) {
                            int k = i / 2;
                            Vec3 g = Moves.ground(c.l(), PrunkFx.around(at, k * Math.PI / 5, 3.6, 1));
                            double h = 0.9 + (k % 3) * 0.35;
                            where.add(g.add(0, h, 0));
                            Display stem = PrunkFx.block(c, g, Blocks.MUSHROOM_STEM, 0.3, 0.1, 0.3, 110);
                            Display cap = PrunkFx.block(c, g, k % 2 == 0 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK, 0.4, 0.1, 0.4, 110);
                            ds.add(stem);
                            ds.add(cap);
                            Moves.later(c, 1, () -> {
                                PrunkFx.shape(stem, 0.3, h, 0.3, new Quaternionf(), 6);
                                Deko.move(cap, g.add(0, h - 0.1, 0));
                                PrunkFx.shape(cap, 1.1, 0.4, 1.1, new Quaternionf(), 6);
                            });
                            Moves.sound(c.l(), g, SoundEvents.FUNGUS_PLACE, 0.9f, 0.7f + 0.06f * k);
                        }
                        if (i < 84) {
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4.4)) {
                                if (e.position().subtract(at).horizontalDistance() > 2.6) Moves.pull(e, at, 0.35, 0);
                                if (i % 10 != 5) continue;
                                Moves.hit(c, e, c.pow() * 0.09);
                                Moves.effect(c, e, MobEffects.POISON, 30, 0);
                            }
                            if (i % 5 == 0) c.l().sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.x, at.y + 1.2, at.z, 14, 1.8, 0.6, 1.8, 0);
                            return true;
                        }
                        if (i == 84) {
                            for (Vec3 p : where) Effects.burst(c.l(), p, dust(0xC87A5A, 1.6), 16, 0.5, 0);
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4.4)) Moves.hit(c, e, c.pow() * 1.0);
                            Moves.sound(c.l(), at, SoundEvents.SLIME_BLOCK_FALL, 1.4f, 0.5f);
                        }
                        return true;
                    }, null);
                    return true;
                }).flavor("Darunter ist immer noch mehr davon.");

        w("bovistkeule", "Bovistkeule", GearType.STREITKOLBEN, Realm.PILZ, Items.MACE)
                .passive("Jeder sechste Hieb stäubt: Gegner ringsum werden schwach und langsam.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_staub", 6, 30)) return;
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.CAMPFIRE_COSY_SMOKE, 8, 0.8, 0.01);
                    for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 3)) {
                        Moves.effect(h.c(), e, MobEffects.WEAKNESS, 60, 0);
                        Moves.slow(h.c(), e, 40, 0);
                    }
                    Moves.sound(h.l(), h.v().position(), SoundEvents.PUFFER_FISH_BLOW_UP, 0.7f, 0.8f);
                }))
                .cast("Riesenbovist", 18, "Ein Bovist schwillt am Ziel an, platzt und schleudert fünf kleine umher.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 14);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at, Blocks.MUSHROOM_STEM, 0.5, 0.5, 0.5, 60));
                    ds.add(PrunkFx.block(c, at, Blocks.BONE_BLOCK, 0.5, 0.5, 0.5, 60));
                    PrunkFx.run(c, ds, 1, 34, i -> {
                        double s = 0.5 + i * 0.075 + 0.1 * Math.sin(i * 0.8);
                        for (int k = 0; k < 2; k++) {
                            Deko.move(ds.get(k), at.add(0, s * 0.5, 0));
                            PrunkFx.spin(ds.get(k), s, s, s, new Quaternionf().rotateY(k * 0.785f + i * 0.02f).rotateX(k * 0.5f));
                        }
                        if (i % 4 == 0) Effects.ring(c.l(), at, 4.2, dust(0xE0C8A8, 1.1), 22);
                        if (i % 8 == 0) Moves.sound(c.l(), at, SoundEvents.PUFFER_FISH_BLOW_UP, 0.8f, 0.5f + i * 0.01f);
                        return true;
                    }, () -> {
                        Moves.nova(c, at, 4.2, c.pow() * 1.1, 0.5, ParticleTypes.WHITE_SMOKE);
                        Effects.burst(c.l(), at.add(0, 1.2, 0), ParticleTypes.CAMPFIRE_COSY_SMOKE, 30, 1.4, 0.04);
                        Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.6f);
                        for (int k = 0; k < 5; k++) {
                            Vec3 to = Moves.ground(c.l(), PrunkFx.around(at, k * Math.PI * 2 / 5 + 0.4, 2.2 + (k % 2), 1));
                            Display d = PrunkFx.block(c, at.add(0, 1, 0), Blocks.MUSHROOM_STEM, 0.45, 0.45, 0.45, 40);
                            PrunkFx.lob(c, d, at.add(0, 1, 0), to, 12 + k * 2, 2.4, g -> {
                                Moves.nova(c, g, 2, c.pow() * 0.24, 0.2, ParticleTypes.WHITE_SMOKE);
                                Moves.sound(c.l(), g, SoundEvents.PUFFER_FISH_BLOW_OUT, 0.8f, 1.3f);
                            });
                        }
                    });
                    return true;
                }).flavor("Nicht drücken. Wirklich nicht.");
    }

    // ---------------------------------------------------------------- Dornenglashaus

    private static void dorn() {
        w("rosengitter", "Rosengitter", GearType.SCHILD, Realm.DORN, Items.SHIELD)
                .passive("Wer in deinen Block schlägt, blutet 3 s an den Dornen.")
                .with(f -> f.block((c, st, att, t) -> {
                    WeaponFx.gnaw(c, st, att, 3, c.pow() * 0.12, 0xB0305A);
                    Effects.burst(c.l(), Moves.mid(att), ParticleTypes.CHERRY_LEAVES, 8, 0.4, 0.01);
                }))
                .cast("Wandernde Hecke", 22, "Eine Rosenhecke wächst vor dir und schiebt alles zwölf Blöcke vor sich her.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), start = pos(c).add(f.scale(1.6));
                    Quaternionf q = PrunkFx.yaw(f);
                    List<Display> ds = new ArrayList<>();
                    for (int k = -3; k <= 3; k++) {
                        Display d = PrunkFx.block(c, start.add(side.scale(k)), k % 2 == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES, 1, 0.1, 0.8, 100);
                        ds.add(d);
                        double h = 1.7 + (k & 1) * 0.4;
                        Moves.later(c, 1 + Math.abs(k), () -> PrunkFx.shape(d, 1, h, 0.8, q, 6));
                    }
                    for (int k = -3; k <= 3; k += 2) ds.add(PrunkFx.item(c, start.add(side.scale(k)).add(0, 1.5, 0), k == -1 ? Items.ROSE_BUSH : Items.POPPY, 0.8, 100));
                    double[] gone = {0};
                    PrunkFx.run(c, ds, 1, 72, i -> {
                        if (i >= 10) gone[0] += 0.2;
                        Vec3 m = Moves.ground(c.l(), start.add(f.scale(gone[0])).add(0, 1.2, 0));
                        if (Moves.solid(c.l(), BlockPos.containing(m.add(f.scale(0.6)).add(0, 1.2, 0)))) return false;
                        for (int k = 0; k < 7; k++) Deko.move(ds.get(k), m.add(side.scale(k - 3)));
                        for (int k = 7; k < ds.size(); k++) Deko.move(ds.get(k), m.add(side.scale((k - 7) * 2 - 3)).add(f.scale(0.45)).add(0, 1.3, 0));
                        for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.8, 0), 4.4)) {
                            Vec3 d = e.position().subtract(m);
                            double along = d.dot(f);
                            if (along < -0.9 || along > 1.4 || Math.abs(d.dot(side)) > 3.8) continue;
                            PrunkFx.carry(c, e, e.position().add(f.scale(1.3)), 0.42);
                            if (i % 5 != 0) continue;
                            Moves.hit(c, e, c.pow() * 0.13);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.DAMAGE_INDICATOR, 2, 0.2, 0.1);
                        }
                        if (i % 3 == 0) c.l().sendParticles(ParticleTypes.CHERRY_LEAVES, m.x, m.y + 1.4, m.z, 6, 2.4, 0.4, 2.4, 0.01);
                        if (i % 8 == 0) Moves.sound(c.l(), m, SoundEvents.SWEET_BERRY_BUSH_PLACE, 1.2f, 0.6f);
                        return true;
                    }, () -> {
                        Vec3 m = start.add(f.scale(gone[0]));
                        for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.8, 0), 4)) Moves.hit(c, e, c.pow() * 0.6);
                        Effects.burst(c.l(), m.add(0, 1, 0), ParticleTypes.CHERRY_LEAVES, 60, 2, 0.05);
                        Moves.sound(c.l(), m, SoundEvents.AZALEA_LEAVES_BREAK, 1.4f, 0.6f);
                    });
                    // Wer schon im Rankwerk steht, spuert die Dornen sofort.
                    for (LivingEntity e : Moves.cone(c.p(), 4.5, 0.6)) Moves.hit(c, e, c.pow() * 0.35);
                    return true;
                }).flavor("Hält Rehe fern, und Schlimmeres.");

        w("rosenschere", "Rosenschere", GearType.DOLCH, Realm.DORN, Items.IRON_SWORD).model("shears")
                .passive("Jeder achte Hieb lässt eine Rose aufblühen, die dich heilt.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_rose", 8, 40)) return;
                    GearCombat.heal(h.p(), 2);
                    Display d = PrunkFx.item(h.c(), Moves.mid(h.v()), Items.POPPY, 0.8, 24);
                    PrunkFx.lob(h.c(), d, Moves.mid(h.v()), pos(h.c()).add(0, 1, 0), 14, 1, at -> Effects.burst(h.l(), at, ParticleTypes.HEART, 2, 0.3, 0));
                }))
                .cast("Beschnitt", 16, "Eine riesige Schere schnappt dreimal vor dir zu.", (c, st) -> {
                    List<Display> ds = new ArrayList<>();
                    Vec3 s0 = pos(c).add(0, 1.1, 0);
                    ds.add(PrunkFx.block(c, s0, Blocks.IRON_BLOCK, 0.45, 0.1, 4.6, 60));
                    ds.add(PrunkFx.block(c, s0, Blocks.IRON_BLOCK, 0.45, 0.1, 4.6, 60));
                    ds.add(PrunkFx.block(c, s0, Blocks.GOLD_BLOCK, 0.4, 0.2, 0.4, 60));
                    PrunkFx.run(c, ds, 1, 36, i -> {
                        int t = i % 12;
                        double open = t < 6 ? 0.25 + t * 0.12 : Math.max(0, 0.97 - (t - 5) * 0.33);
                        Vec3 f = Actives.flat(c.p()), m = pos(c).add(0, 1.1, 0).add(f.scale(2.9));
                        for (int k = 0; k < 2; k++) {
                            int sg = k == 0 ? 1 : -1;
                            Quaternionf q = PrunkFx.yaw(f).rotateY((float) (open * 0.62 * sg));
                            Deko.move(ds.get(k), m.add(PrunkFx.side(f).scale(-sg * open * 1.1)));
                            PrunkFx.spin(ds.get(k), 0.45, 0.1, 4.6, q);
                        }
                        Deko.move(ds.get(2), pos(c).add(0, 1.05, 0).add(f.scale(0.9)));
                        if (t != 8) return true;
                        for (LivingEntity e : Moves.cone(c.p(), 5.6, 0.72)) {
                            Moves.hit(c, e, c.pow() * 0.55);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.CHERRY_LEAVES, 10, 0.3, 0.05);
                        }
                        for (int k = 1; k <= 4; k++) {
                            Vec3 q = pos(c).add(0, 1.1, 0).add(f.scale(1 + k));
                            c.l().sendParticles(ParticleTypes.SWEEP_ATTACK, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                        }
                        Moves.sound(c.l(), m, SoundEvents.SHEEP_SHEAR, 1.4f, 0.5f);
                        return true;
                    }, null);
                    return true;
                }).flavor("Schneidet zurück, was zu weit geht.");
    }

    // ---------------------------------------------------------------- Kettengefaengnis

    private static void kette() {
        w("kettenkugel", "Kettenkugel", GearType.STREITKOLBEN, Realm.KETTE, Items.MACE)
                .passive("Hiebe legen Fußeisen an: je Eisen wird das Ziel langsamer, beim vierten fällt es 1 s lang hin.")
                .with(f -> f.hit(h -> {
                    int n = h.st().addStack("pk_eisen", h.v().getUUID(), 4, 120, 9);
                    if (n < 4) { Moves.slow(h.c(), h.v(), 60, n - 1); return; }
                    h.st().clearStack("pk_eisen", h.v().getUUID());
                    Moves.slow(h.c(), h.v(), 20, 6);
                    Effects.burst(h.l(), h.v().position().add(0, 0.3, 0), ParticleTypes.CRIT, 16, 0.4, 0.2);
                    Moves.sound(h.l(), h.v().position(), SoundEvents.CHAIN_BREAK, 1f, 0.6f);
                }))
                .cast("Abrissbirne", 18, "Die Kugel kreist dreimal um dich, jedes Mal weiter, und wirft alles um.", (c, st) -> {
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, pos(c).add(0, 1, 0), Blocks.NETHERITE_BLOCK, 1.1, 1.1, 1.1, 70));
                    ds.add(PrunkFx.block(c, pos(c).add(0, 1, 0), Blocks.IRON_BLOCK, 0.9, 0.9, 0.9, 70));
                    for (int k = 0; k < 7; k++) ds.add(PrunkFx.block(c, pos(c).add(0, 1, 0), Blocks.IRON_CHAIN, 0.9, 0.9, 0.9, 70));
                    Map<UUID, Integer> last = new HashMap<>();
                    PrunkFx.run(c, ds, 1, 54, i -> {
                        double a = i * Math.PI * 2 / 18, r = 2 + i * 0.075;
                        Vec3 at = pos(c).add(0, 0.9, 0), ball = PrunkFx.around(at, a, r, 0);
                        for (int k = 0; k < 2; k++) {
                            Deko.move(ds.get(k), ball);
                            double s = k == 0 ? 1.1 : 0.95;
                            PrunkFx.spin(ds.get(k), s, s, s, new Quaternionf().rotateY((float) -a + k * 0.785f).rotateX(k * 0.785f));
                        }
                        for (int k = 2; k < ds.size(); k++) {
                            Deko.move(ds.get(k), at.lerp(ball, (k - 1.5) / 7.5));
                            PrunkFx.spin(ds.get(k), 0.7, r / 7, 0.7, PrunkFx.yaw(ball.subtract(at)).rotateX(1.5708f));
                        }
                        c.l().sendParticles(ParticleTypes.CRIT, ball.x, ball.y, ball.z, 3, 0.4, 0.4, 0.4, 0.05);
                        if (i % 9 == 0) Moves.sound(c.l(), ball, SoundEvents.CHAIN_STEP, 1.2f, 0.5f);
                        for (LivingEntity e : Moves.foes(c.p(), at, r + 1)) {
                            Vec3 d = e.position().subtract(at).multiply(1, 0, 1);
                            double len = d.length();
                            // Kugel und Kette treffen beide: alles auf der Strecke bis zur Kugel.
                            if (PrunkFx.toLine(e.position(), at, ball) > 1.1 + e.getBbWidth() * 0.5 || len < 0.1) continue;
                            Integer w = last.get(e.getUUID());
                            if (w != null && i - w < 12) continue;
                            last.put(e.getUUID(), i);
                            Moves.hit(c, e, c.pow() * 0.58);
                            Moves.push(e, at, 0.55, 0.2);
                            Moves.sound(c.l(), e.position(), SoundEvents.ANVIL_LAND, 0.5f, 0.8f);
                        }
                        return true;
                    }, null);
                    return true;
                }).flavor("Der Häftling ist fort, das Gewicht blieb.");

        w("richtschwert", "Richtschwert", GearType.SCHWERT, Realm.KETTE, Items.IRON_SWORD)
                .passive("Jeder neunte Hieb lässt ein Fallbeil auf das Ziel stürzen.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_beil", 9, 50)) return;
                    LivingEntity v = h.v();
                    Vec3 at = v.position().add(0, v.getBbHeight() + 2.6, 0);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(h.c(), at, Blocks.IRON_BLOCK, 1.3, 0.8, 0.1, 30));
                    PrunkFx.run(h.c(), ds, 1, 12, i -> {
                        if (i > 4) Deko.move(ds.getFirst(), at.add(0, -(i - 4) * 0.45, 0));
                        return true;
                    }, () -> {
                        if (!Moves.valid(h.p(), v) || v.position().distanceToSqr(at) > 60) return;
                        Moves.hit(h.c(), v, h.pow() * 0.8);
                        Effects.burst(h.l(), Moves.mid(v), ParticleTypes.CRIT, 18, 0.3, 0.3);
                        Moves.sound(h.l(), v.position(), SoundEvents.IRON_TRAPDOOR_CLOSE, 1.2f, 0.6f);
                    });
                }))
                .cast("Zellentrakt", 22, "Käfige fallen auf bis zu fünf Gegner. Nach 2 s reißen Ketten sie alle zusammen.", (c, st) -> {
                    List<LivingEntity> ts = new ArrayList<>();
                    for (LivingEntity e : PrunkFx.seen(c.p(), 12)) if (ts.size() < 5) ts.add(e);
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    List<Display> ds = new ArrayList<>();
                    List<Vec3> at = new ArrayList<>();
                    for (LivingEntity e : ts) {
                        at.add(e.position());
                        for (int k = 0; k < 8; k++) ds.add(PrunkFx.block(c, PrunkFx.around(e.position(), k * Math.PI / 4, 0.9, 5), Blocks.IRON_BLOCK, 0.1, 2.4, 0.1, 80));
                        ds.add(PrunkFx.block(c, e.position().add(0, 7.4, 0), Blocks.POLISHED_DEEPSLATE, 2, 0.2, 2, 80));
                    }
                    Vec3 mid = Vec3.ZERO;
                    for (Vec3 q : at) mid = mid.add(q.scale(1.0 / at.size()));
                    Vec3 m = mid;
                    PrunkFx.run(c, ds, 1, 58, i -> {
                        double y = Math.max(0, 5 - i * 0.7);
                        double go = i < 46 ? 0 : Math.min(1, (i - 45) / 8.0);
                        for (int n = 0; n < ts.size(); n++) {
                            Vec3 q = at.get(n).lerp(m, go * 0.85);
                            for (int k = 0; k < 8; k++) Deko.move(ds.get(n * 9 + k), PrunkFx.around(q, k * Math.PI / 4, 0.9, y));
                            Deko.move(ds.get(n * 9 + 8), q.add(0, y + 2.4, 0));
                            LivingEntity e = ts.get(n);
                            if (!Moves.valid(c.p(), e)) continue;
                            if (i == 7) {
                                Moves.hit(c, e, c.pow() * 0.35);
                                Moves.sound(c.l(), q, SoundEvents.IRON_DOOR_CLOSE, 0.8f, 0.6f);
                            }
                            if (i > 7 && i < 46 && i % 5 == 0) Moves.slow(c, e, 12, 6);
                            if (i >= 46) PrunkFx.carry(c, e, q, 0.9);
                            if (i % 4 == 0 && i > 8) Effects.line(c.l(), q.add(0, 2.4, 0), m.add(0, 3.4, 0), dust(0x8A8F9A, 0.8), 0.5);
                        }
                        if (i != 54) return true;
                        for (LivingEntity e : ts) if (Moves.valid(c.p(), e)) {
                            Moves.hit(c, e, c.pow() * 1.3);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.CRIT, 12, 0.4, 0.2);
                        }
                        Moves.sound(c.l(), m, SoundEvents.ANVIL_LAND, 1f, 0.5f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), m, SoundEvents.CHAIN_PLACE, 1.4f, 0.5f);
                    return true;
                }).flavor("Das Urteil stand schon in der Klinge.");
    }

    // ---------------------------------------------------------------- Sturmkarawane

    private static void duene() {
        w("karawanenlanze", "Karawanenlanze", GearType.SPEER, Realm.DUENE, Items.GOLDEN_SPEAR)
                .passive("Nach einem Sieg trägt dich 6 s der Wüstenwind: schneller und 10 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> st.on("pk_wind") ? 0.10 : 0).kill((c, st, v, q) -> {
                    st.hold("pk_wind", 120);
                    GearSets.buff(c.p(), MobEffects.SPEED, 120, 0);
                    Effects.burst(c.l(), pos(c).add(0, 0.4, 0), GearSets.block(Blocks.RED_SAND), 12, 0.5, 0.05);
                }))
                .cast("Karawane", 22, "Drei Lasttiere aus Sand brechen aus dem Sturm und trampeln alles vor dir nieder.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), start = pos(c).add(f.scale(-2));
                    Quaternionf q = PrunkFx.yaw(f);
                    List<Display> ds = new ArrayList<>();
                    double[][] size = {{0.9, 0.9, 1.7}, {0.5, 0.5, 0.5}, {0.35, 1.0, 0.35}, {0.45, 0.4, 0.7}, {0.2, 1.0, 0.2}, {0.2, 1.0, 0.2}, {1.15, 0.3, 0.8}};
                    Block[] mat = {Blocks.SMOOTH_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.RED_SANDSTONE, Blocks.RED_SANDSTONE, wool(DyeColor.ORANGE)};
                    for (int n = 0; n < 3; n++) for (int k = 0; k < 7; k++) {
                        Display d = PrunkFx.block(c, start, mat[k], size[k][0], size[k][1], size[k][2], 60);
                        PrunkFx.shape(d, size[k][0], size[k][1], size[k][2], q, 1);
                        ds.add(d);
                    }
                    Set<String> done = new HashSet<>();
                    PrunkFx.run(c, ds, 1, 40, i -> {
                        for (int n = 0; n < 3; n++) {
                            Vec3 m = start.add(f.scale(i * 0.5 - (n == 1 ? 0 : 1.6))).add(side.scale((n - 1) * 2.1));
                            m = Moves.ground(c.l(), m.add(0, 1.2, 0)).add(0, 0.12 * Math.abs(Math.sin(i * 0.6 + n)), 0);
                            double leg = Math.sin(i * 0.8 + n) * 0.3;
                            Vec3[] off = {new Vec3(0, 0.9, 0), new Vec3(0, 1.7, 0), f.scale(0.95).add(0, 1.3, 0), f.scale(1.2).add(0, 2.2, 0),
                                    f.scale(0.5 + leg).add(side.scale(0.25)), f.scale(-0.5 - leg).add(side.scale(-0.25)), new Vec3(0, 1.55, 0)};
                            for (int k = 0; k < 7; k++) Deko.move(ds.get(n * 7 + k), m.add(off[k]));
                            c.l().sendParticles(GearSets.block(Blocks.RED_SAND), m.x, m.y + 0.3, m.z, 5, 0.6, 0.3, 0.6, 0.05);
                            for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.8, 0), 1.5)) {
                                if (!done.add(n + ":" + e.getUUID())) continue;
                                Moves.hit(c, e, c.pow() * 0.85);
                                Moves.push(e, m.subtract(f), 0.8, 0.35);
                            }
                        }
                        if (i % 5 == 0) Moves.sound(c.l(), start.add(f.scale(i * 0.5)), SoundEvents.CAMEL_STEP, 1.4f, 0.6f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), start, SoundEvents.CAMEL_DASH, 1.4f, 0.7f);
                    return true;
                }).flavor("Die Glocken hört man erst, wenn es zu spät ist.");

        w("luftspiegler", "Luftspiegler", GearType.DOLCH, Realm.DUENE, Items.GOLDEN_SWORD)
                .passive("Jeder siebte Hieb sticht wie ein Skorpion: lähmt 1 s und vergiftet.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_skorpion", 7, 40)) return;
                    Moves.slow(h.c(), h.v(), 20, 6);
                    Moves.effect(h.c(), h.v(), MobEffects.POISON, 80, 0);
                    Effects.burst(h.l(), Moves.mid(h.v()), dust(0xE8893C, 1.2), 12, 0.3, 0);
                    Moves.sound(h.l(), h.v().position(), SoundEvents.BEE_STING, 1f, 0.6f);
                }))
                .cast("Luftspiegelung", 20, "Drei Trugbilder laufen los, locken Gegner von dir weg und bersten nach 3 s.", (c, st) -> {
                    Skills.clearAggro(c.p());
                    GearSets.buff(c.p(), MobEffects.SPEED, 60, 1);
                    for (int n = 0; n < 3; n++) mirage(c, n);
                    Effects.burst(c.l(), pos(c).add(0, 1, 0), GearSets.block(Blocks.SAND), 40, 0.6, 0.1);
                    Moves.sound(c.l(), pos(c), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.7f);
                    return true;
                }).flavor("Einer von euch beiden ist nicht da.");
    }

    private static void mirage(Ctx c, int n) {
        Vec3 dir = Actives.flat(c.p()).yRot((float) ((n - 1) * 0.9));
        Vec3[] at = {pos(c)}, face = {dir};
        List<Display> ds = new ArrayList<>();
        double[][] size = {{0.5, 0.75, 0.28}, {0.46, 0.46, 0.46}, {0.2, 0.75, 0.2}, {0.2, 0.75, 0.2}};
        for (double[] s : size) ds.add(PrunkFx.block(c, at[0], Blocks.STAINED_GLASS.pick(DyeColor.YELLOW), s[0], s[1], s[2], 80));
        ds.add(PrunkFx.item(c, at[0], Items.GOLDEN_SWORD, 0.7, 80));
        PrunkFx.run(c, ds, 1, 60, i -> {
            if (i > 8) {
                LivingEntity t = Moves.nearest(c.p(), at[0], 10, Set.of());
                if (t != null) {
                    Vec3 d = t.position().subtract(at[0]).multiply(1, 0, 1);
                    if (d.lengthSqr() > 1) face[0] = d.normalize(); else face[0] = face[0].scale(0.001);
                }
            }
            if (face[0].lengthSqr() > 0.5) {
                Vec3 q = Moves.ground(c.l(), at[0].add(face[0].scale(0.22)).add(0, 1.1, 0));
                if (Math.abs(q.y - at[0].y) < 1.6 && !Moves.solid(c.l(), BlockPos.containing(q.add(0, 1, 0)))) at[0] = q;
            }
            Vec3 f = face[0].lengthSqr() > 0.5 ? face[0] : dir, side = PrunkFx.side(f);
            double leg = Math.sin(i * 0.7) * 0.22, wave = Math.sin(i * 0.5) * 0.03;
            Deko.move(ds.get(0), at[0].add(0, 0.75, 0).add(side.scale(wave)));
            Deko.move(ds.get(1), at[0].add(0, 1.5, 0).add(side.scale(-wave)));
            Deko.move(ds.get(2), at[0].add(side.scale(0.13)).add(f.scale(leg)));
            Deko.move(ds.get(3), at[0].add(side.scale(-0.13)).add(f.scale(-leg)));
            Deko.move(ds.get(4), at[0].add(side.scale(0.4)).add(f.scale(0.3)).add(0, 1, 0));
            if (i % 3 == 0) for (int k = 0; k < 4; k++) PrunkFx.shape(ds.get(k), size[k][0], size[k][1], size[k][2], PrunkFx.yaw(f), 3);
            if (i % 4 == 0) c.l().sendParticles(GearSets.block(Blocks.SAND), at[0].x, at[0].y + 0.8, at[0].z, 3, 0.2, 0.5, 0.2, 0.02);
            // Gegner folgen dem Trugbild: es zieht sie ganz leicht an.
            if (i % 5 == 0) for (LivingEntity e : Moves.foes(c.p(), at[0], 5)) Moves.pull(e, at[0], 0.25, 0);
            return true;
        }, () -> {
            Moves.nova(c, at[0], 3, c.pow() * 0.65, 0.3, GearSets.block(Blocks.RED_SAND));
            Effects.burst(c.l(), at[0].add(0, 1, 0), ParticleTypes.FIREWORK, 16, 0.4, 0.1);
            Moves.sound(c.l(), at[0], SoundEvents.GLASS_BREAK, 0.9f, 1.2f);
        });
    }

    // ---------------------------------------------------------------- Spiegelarchiv

    private static void spiegel() {
        w("seitenweiser", "Seitenweiser", GearType.STAB, Realm.SPIEGEL, Items.IRON_SWORD).model("feather")
                .passive("Je Sieg (höchstens 5) wird der nächste Einsatz der Fähigkeit 10 % stärker.")
                .with(f -> f.kill((c, st, v, q) -> {
                    double n = st.add("pk_kapitel", 1, 5);
                    Effects.ring(c.l(), pos(c).add(0, 1.2, 0), 0.5 + 0.12 * n, ParticleTypes.ENCHANT, 10);
                }))
                .cast("Lose Blätter", 20, "Ein Buch schlägt über dir auf und schickt vierzehn scharfe Seiten los.", (c, st) -> {
                    if (PrunkFx.seenFirst(c.p(), 16) == null) return Actives.noTarget(c.p());
                    double k = 1 + 0.1 * st.get("pk_kapitel");
                    st.put("pk_kapitel", 0);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.item(c, pos(c).add(0, 2.8, 0), Items.WRITABLE_BOOK, 1.4, 70));
                    PrunkFx.run(c, ds, 1, 50, i -> {
                        Vec3 book = pos(c).add(0, 2.8 + 0.1 * Math.sin(i * 0.2), 0);
                        Deko.move(ds.getFirst(), book);
                        if (i % 3 == 0) Deko.turn(ds.getFirst(), PrunkFx.yaw(Actives.flat(c.p())).rotateX(-0.5f).rotateZ((float) Math.sin(i * 0.4) * 0.15f), 1.4f);
                        c.l().sendParticles(ParticleTypes.ENCHANT, book.x, book.y, book.z, 3, 0.4, 0.3, 0.4, 0.3);
                        if (i < 6 || i >= 48 || i % 3 != 0) return true;
                        List<LivingEntity> ts = PrunkFx.seen(c.p(), 16);
                        if (ts.isEmpty()) return true;
                        LivingEntity t = ts.get(i / 3 % Math.min(4, ts.size()));
                        Vec3 from = book.add(PrunkFx.rnd(c) * 1.2, 0.2, PrunkFx.rnd(c) * 1.2);
                        PrunkFx.chase(c, PrunkFx.item(c, from, Items.PAPER, 0.6, 50), from, t, 0.85, 40, null, e -> {
                            Moves.hit(c, e, c.pow() * 0.13 * k);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.ENCHANTED_HIT, 6, 0.2, 0.1);
                        });
                        Moves.sound(c.l(), book, SoundEvents.BOOK_PAGE_TURN, 1f, 1.2f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1.3f);
                    return true;
                }).flavor("Das letzte Kapitel bist du.");

        w("trugspiegel", "Trugspiegel", GearType.SCHILD, Realm.SPIEGEL, Items.SHIELD)
                .passive("Ein Block weckt dein Spiegelbild: nach einer halben Sekunde schlägt es zurück.")
                .with(f -> f.block((c, st, att, t) -> Moves.later(c, 10, () -> {
                    if (!Moves.valid(c.p(), att)) return;
                    Vec3 at = att.position().add(att.position().subtract(pos(c)).multiply(1, 0, 1).normalize().scale(1.1));
                    for (int k = 0; k < 6; k++) c.l().sendParticles(dust(0xC9D6FF, 1.3), at.x, at.y + 0.3 * k, at.z, 3, 0.15, 0.1, 0.15, 0);
                    Moves.hit(c, att, c.pow() * 0.45);
                    Moves.sound(c.l(), at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9f, 1.4f);
                })))
                .cast("Spiegelsaal", 22, "Sechs Spiegel umstellen die Stelle. Ein Lichtstrahl springt zwischen ihnen hin und her.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 18);
                    Vec3[] m = new Vec3[6];
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 6; k++) {
                        m[k] = PrunkFx.around(at, k * Math.PI / 3, 3.6, 0);
                        Quaternionf q = PrunkFx.yaw(at.subtract(m[k]));
                        Display glass = PrunkFx.block(c, m[k], Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE), 1.3, 0.1, 0.1, 100);
                        Display frame = PrunkFx.block(c, m[k].add(at.subtract(m[k]).normalize().scale(-0.12)), Blocks.QUARTZ_BLOCK, 1.5, 0.1, 0.1, 100);
                        ds.add(glass);
                        ds.add(frame);
                        Moves.later(c, 1 + k, () -> {
                            PrunkFx.shape(glass, 1.3, 2.4, 0.08, q, 5);
                            PrunkFx.shape(frame, 1.5, 2.55, 0.1, q, 5);
                        });
                    }
                    int[] now = {0};
                    PrunkFx.run(c, ds, 1, 84, i -> {
                        if (i < 14 || i % 5 != 0) return true;
                        int next = (now[0] + 2 + c.p().getRandom().nextInt(3)) % 6;
                        Vec3 a = m[now[0]].add(0, 1.3, 0), b = m[next].add(0, 1.3, 0);
                        Effects.line(c.l(), a, b, dust(0xE8F0FF, 1.3), 0.2);
                        Effects.burst(c.l(), b, ParticleTypes.END_ROD, 5, 0.2, 0.05);
                        Moves.sound(c.l(), b, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.8f + 0.1f * next);
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.9, 0), 4.2)) {
                            if (PrunkFx.toLine(e.position(), a, b) > 1.3 + e.getBbWidth() * 0.5) continue;
                            Moves.hit(c, e, c.pow() * 0.15);
                        }
                        now[0] = next;
                        return true;
                    }, () -> {
                        for (Vec3 q : m) Effects.burst(c.l(), q.add(0, 1.2, 0), GearSets.block(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)), 14, 0.5, 0.1);
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.9, 0), 4.2)) Moves.hit(c, e, c.pow() * 0.4);
                        Moves.sound(c.l(), at, SoundEvents.GLASS_BREAK, 1.4f, 0.7f);
                    });
                    return true;
                }).flavor("Er zeigt dich, wie du dich fürchtest.");
    }

    // ---------------------------------------------------------------- Maskenzirkus

    private static void maske() {
        w("messerorgel", "Messerorgel", GearType.ARMBRUST, Realm.MASKE, Items.CROSSBOW)
                .passive("Jeder vierte Treffer knallt: Konfetti trifft alles neben dem Ziel.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.every("pk_konfetti", 4, 16)) return;
                    h.later(1, () -> {
                        for (int rgb : new int[]{0xFF4060, 0x40A0FF, 0xFFD040}) Effects.burst(h.l(), Moves.mid(h.v()), dust(rgb, 1.1), 8, 0.7, 0);
                        for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 2.8)) Moves.hit(h.c(), e, h.pow() * 0.3);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.4f);
                    });
                }))
                .cast("Drehscheibe", 20, "Spannt ein Ziel auf eine Scheibe. Acht Messer fliegen, das letzte trifft am härtesten.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 18);
                    if (t == null) return Actives.noTarget(c.p());
                    Vec3 f = Actives.flat(c.p());
                    Vec3[] hold = {t.position()};
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 6; k++) ds.add(PrunkFx.block(c, hold[0], k % 2 == 0 ? Blocks.CONCRETE.pick(DyeColor.RED) : Blocks.CONCRETE.pick(DyeColor.WHITE), 0.95, 2.9, 0.12, 90));
                    PrunkFx.run(c, ds, 1, 64, i -> {
                        if (!Moves.valid(c.p(), t)) return false;
                        if (Moves.boss(t)) hold[0] = t.position();
                        Vec3 m = hold[0].add(0, t.getBbHeight() * 0.55, 0).add(f.scale(0.6 + t.getBbWidth() * 0.5));
                        for (int k = 0; k < 6; k++) {
                            Deko.move(ds.get(k), m.add(f.scale(k * 0.01)));
                            PrunkFx.spin(ds.get(k), 0.95, 2.9, 0.12, PrunkFx.yaw(f).rotateZ((float) (k * Math.PI / 6 + i * 0.08)));
                        }
                        PrunkFx.carry(c, t, hold[0], 0.6);
                        if (i % 5 == 0) Moves.slow(c, t, 12, 6);
                        if (i < 6 || i % 6 != 0 || i > 50) return true;
                        boolean last = i == 48;
                        double a = i * 0.9;
                        Vec3 from = hand(c), side = PrunkFx.side(f);
                        Vec3 to = m.add(side.scale(Math.cos(a) * (last ? 0 : 1))).add(0, Math.sin(a) * (last ? 0 : 1), 0).add(f.scale(-0.3));
                        Display d = PrunkFx.item(c, from, Items.IRON_SWORD, 0.7, 70);
                        Deko.turn(d, PrunkFx.yaw(f).rotateX(1.5708f).rotateZ(-0.785f), 0.7f);
                        int ticks = (int) Math.max(3, Math.min(10, from.distanceTo(to) / 1.6));
                        PrunkFx.lob(c, d, from, to, ticks, 0.3, q -> {
                            Moves.hit(c, t, c.pow() * (last ? 0.75 : 0.16));
                            Effects.burst(c.l(), q, ParticleTypes.CRIT, last ? 24 : 6, 0.2, 0.2);
                            Moves.sound(c.l(), q, SoundEvents.TRIDENT_HIT, 1f, last ? 0.6f : 1.3f);
                            // Neben der Scheibe stecken ist auch getroffen: Umstehende bekommen die Splitter ab.
                            if (last) for (LivingEntity e : Moves.foes(c.p(), t.position(), 3)) if (e != t) Moves.hit(c, e, c.pow() * 0.5);
                        });
                        Moves.sound(c.l(), from, SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.4f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.NOTE_BLOCK_SNARE.value(), 1.4f, 0.8f);
                    return true;
                }).flavor("Spielt nur ein Lied, aber jedes Mal anders.");

        w("harlekinsense", "Harlekinsense", GearType.AXT, Realm.MASKE, Items.IRON_AXE).model("iron_hoe")
                .passive("Nach 4 s ohne Schaden an dir triffst du 18 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> Fx.now() - st.lastHurtTick > 80 ? 0.18 : 0))
                .cast("Drei Masken", 20, "Lachen wirft um, Weinen heilt dich, Wut verbrennt: drei Riesenmasken stürzen nacheinander vor.", (c, st) -> {
                    List<Display> ds = new ArrayList<>();
                    Vec3 f0 = Actives.flat(c.p());
                    DyeColor[] col = {DyeColor.WHITE, DyeColor.LIGHT_BLUE, DyeColor.RED};
                    for (int n = 0; n < 3; n++) {
                        ds.add(PrunkFx.block(c, pos(c).add(0, 3, 0), Blocks.CONCRETE.pick(col[n]), 1.5, 1.7, 0.25, 90));
                        ds.add(PrunkFx.block(c, pos(c).add(0, 3, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.35, 0.3, 0.3, 90));
                        ds.add(PrunkFx.block(c, pos(c).add(0, 3, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.35, 0.3, 0.3, 90));
                        ds.add(PrunkFx.block(c, pos(c).add(0, 3, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.9, 0.2, 0.3, 90));
                    }
                    Vec3[] goal = new Vec3[3], from = new Vec3[3];
                    Vec3[] dir = {f0, f0, f0};
                    PrunkFx.run(c, ds, 1, 66, i -> {
                        for (int n = 0; n < 3; n++) {
                            int t = i - 14 - n * 14;
                            Vec3 f = t < 0 ? Actives.flat(c.p()) : dir[n], side = PrunkFx.side(f);
                            Vec3 m = pos(c).add(side.scale((n - 1) * 2)).add(0, 2.6 + 0.15 * Math.sin(i * 0.15 + n), 0);
                            if (t == 0) {
                                from[n] = m;
                                LivingEntity v = PrunkFx.seenFirst(c.p(), 14);
                                goal[n] = v != null ? Moves.mid(v) : pos(c).add(f.scale(6)).add(0, 1, 0);
                                dir[n] = f;
                            }
                            if (t >= 0) m = from[n].lerp(goal[n], Math.min(1, t / 8.0));
                            if (t > 12) { for (int k = 0; k < 4; k++) Deko.remove(ds.get(n * 4 + k)); continue; }
                            Quaternionf q = PrunkFx.yaw(f);
                            Vec3 front = f.scale(0.1);
                            Deko.move(ds.get(n * 4), m);
                            PrunkFx.spin(ds.get(n * 4), 1.5, 1.7, 0.25, q);
                            Deko.move(ds.get(n * 4 + 1), m.add(side.scale(0.35)).add(front).add(0, 0.3, 0));
                            Deko.move(ds.get(n * 4 + 2), m.add(side.scale(-0.35)).add(front).add(0, 0.3, 0));
                            Deko.move(ds.get(n * 4 + 3), m.add(front).add(0, -0.45, 0));
                            for (int k = 1; k < 4; k++) PrunkFx.spin(ds.get(n * 4 + k), k < 3 ? 0.35 : 0.9, k < 3 ? 0.3 : 0.2, 0.3, new Quaternionf(q).rotateZ(n == 0 && k < 3 ? 0.4f * (k == 1 ? 1 : -1) : 0));
                            if (t != 8) continue;
                            for (LivingEntity e : Moves.foes(c.p(), goal[n], 3.2)) {
                                Moves.hit(c, e, c.pow() * 0.6);
                                if (n == 0) Moves.push(e, pos(c), 0.4, 0.6);
                                if (n == 1) { Moves.slow(c, e, 40, 2); GearCombat.heal(c.p(), 1); }
                                if (n == 2) e.igniteForSeconds(4);
                            }
                            ParticleOptions part = n == 0 ? ParticleTypes.FIREWORK : n == 1 ? ParticleTypes.SPLASH : ParticleTypes.FLAME;
                            Effects.burst(c.l(), goal[n], part, 40, 1, 0.15);
                            Moves.sound(c.l(), goal[n], n == 0 ? SoundEvents.WITCH_CELEBRATE : n == 1 ? SoundEvents.GHAST_SCREAM : SoundEvents.RAVAGER_ROAR, 1f, n == 1 ? 0.6f : 1f);
                        }
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.6f);
                    return true;
                }).flavor("Unter der Schminke ist noch eine Schicht.");
    }

    // ---------------------------------------------------------------- Walkadaver

    private static void wal() {
        w("bartenforke", "Bartenforke", GearType.DREIZACK, Realm.WAL, Items.TRIDENT)
                .passive("Jeder achte Treffer bläst eine Fontäne auf, die das Ziel und alles daneben hochwirft.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_blas", 8, 40)) return;
                    Vec3 at = h.v().position();
                    h.later(1, () -> {
                        for (int k = 0; k < 6; k++) h.l().sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5 * k, at.z, 12, 0.3, 0.2, 0.3, 0.2);
                        for (LivingEntity e : Moves.foes(h.p(), at, 2.6)) {
                            Moves.hit(h.c(), e, h.pow() * 0.55);
                            Moves.push(e, at, 0.1, 0.8);
                        }
                        Moves.sound(h.l(), at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
                    });
                }))
                .cast("Walsprung", 26, "Ein Wal bricht vor dir aus dem Boden, fliegt einen Bogen und schlägt auf das Ziel.", (c, st) -> {
                    Vec3 to = Moves.aimPoint(c.p(), 18), f = Actives.flat(c.p()), side = PrunkFx.side(f);
                    Vec3 from = to.add(f.scale(-7)).add(0, -3, 0);
                    List<Display> ds = new ArrayList<>();
                    // Rumpf, Bauch, Kopf, Fluke, zwei Flossen: Mass und Abstand vom Mittelpunkt laengs, hoch, quer.
                    double[][] s = {{2.0, 1.7, 3.6}, {1.6, 0.6, 3.2}, {1.7, 1.4, 1.6}, {2.6, 0.2, 0.9}, {1.3, 0.15, 0.7}, {1.3, 0.15, 0.7}, {0.8, 0.8, 1.8}};
                    double[][] o = {{0, 0, 0}, {0.1, -0.8, 0}, {2.3, -0.1, 0}, {-3.9, 0.2, 0}, {0.8, -0.5, 1.5}, {0.8, -0.5, -1.5}, {-2.6, 0.1, 0}};
                    Block[] mat = {Blocks.DEEPSLATE, Blocks.CALCITE, Blocks.DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE};
                    for (int k = 0; k < s.length; k++) ds.add(PrunkFx.block(c, from, mat[k], s[k][0], s[k][1], s[k][2], 70));
                    PrunkFx.run(c, ds, 1, 42, i -> {
                        double t = Math.min(1, i / 34.0);
                        Vec3 m = from.lerp(to.add(0, 0.2, 0), t).add(0, Math.sin(Math.PI * t) * 7.5, 0);
                        double up = Math.cos(Math.PI * t) * 1.0;
                        Vec3 nose = f.scale(Math.cos(up)).add(0, Math.sin(up), 0), top = f.scale(-Math.sin(up)).add(0, Math.cos(up), 0);
                        if (i > 34) m = m.add(0, -(i - 34) * 0.5, 0);
                        Quaternionf q = PrunkFx.yaw(f).rotateX((float) -up);
                        for (int k = 0; k < ds.size(); k++) {
                            Deko.move(ds.get(k), m.add(nose.scale(o[k][0])).add(top.scale(o[k][1])).add(side.scale(o[k][2])));
                            PrunkFx.spin(ds.get(k), s[k][0], s[k][1], s[k][2], k == 3 ? new Quaternionf(q).rotateX((float) Math.sin(i * 0.4) * 0.3f) : q);
                        }
                        c.l().sendParticles(ParticleTypes.SPLASH, m.x, m.y, m.z, 14, 1.2, 1, 1.2, 0.2);
                        Effects.ring(c.l(), to, 4.8 - i * 0.05, dust(0x2A3A4A, 1.3), 28);
                        if (i == 4) Moves.sound(c.l(), from, SoundEvents.ELDER_GUARDIAN_AMBIENT, 1.4f, 0.5f);
                        if (i == 14) Moves.sound(c.l(), m, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(5).value(), 0.5f, 0.6f);
                        if (i != 34) return true;
                        Moves.nova(c, to, 5, c.pow() * 2.0, 0.6, ParticleTypes.SPLASH);
                        for (LivingEntity e : Moves.foes(c.p(), to, 5)) Moves.slow(c, e, 40, 2);
                        c.l().sendParticles(ParticleTypes.EXPLOSION, to.x, to.y + 1, to.z, 5, 1.6, 0.4, 1.6, 0);
                        Moves.sound(c.l(), to, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.6f, 0.4f);
                        Moves.sound(c.l(), to, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.5f);
                        return true;
                    }, null);
                    return true;
                }).flavor("Er strandete, damit du ihn rufen kannst.");

        w("rippenbogen", "Rippenbogen", GearType.BOGEN, Realm.WAL, Items.BOW)
                .passive("Treffer bleiben als Harpune stecken (höchstens 3). Nach 3 s reißen sie alle heraus.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged()) return;
                    h.st().addStack("pk_harpune", h.v().getUUID(), 3, 200, 6);
                    if (!h.st().ready("pk_harpunen:" + h.v().getUUID(), 60)) return;
                    h.later(60, () -> {
                        int n = h.st().stack("pk_harpune", h.v().getUUID());
                        h.st().clearStack("pk_harpune", h.v().getUUID());
                        if (n == 0 || !Moves.valid(h.p(), h.v())) return;
                        Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.DAMAGE_INDICATOR, 4 * n, 0.3, 0.2);
                        Moves.hit(h.c(), h.v(), h.pow() * 0.2 * n);
                        Moves.pull(h.v(), pos(h.c()), 0.5, 0.1);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.CHAIN_BREAK, 1f, 0.7f);
                    });
                }))
                .cast("Brustkorb", 20, "Rippen wölben sich über der Stelle, halten alles fest und pressen mit drei Herzschlägen zu.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 20), f = Actives.flat(c.p()), side = PrunkFx.side(f);
                    Quaternionf q = PrunkFx.yaw(f);
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 10; k++) {
                        int sg = k % 2 == 0 ? 1 : -1;
                        Vec3 g = at.add(f.scale((k / 2 - 2) * 1.4)).add(side.scale(2.6 * sg));
                        ds.add(PrunkFx.block(c, g, Blocks.BONE_BLOCK, 0.35, 0.1, 0.35, 90));
                        ds.add(PrunkFx.block(c, g, Blocks.BONE_BLOCK, 0.3, 0.1, 0.3, 90));
                    }
                    ds.add(PrunkFx.block(c, at.add(0, 1.4, 0), Blocks.NETHER_WART_BLOCK, 0.7, 0.7, 0.7, 90));
                    PrunkFx.run(c, ds, 1, 72, i -> {
                        int beat = i < 20 ? -1 : (i - 20) % 16;
                        double in = beat >= 0 && beat < 6 ? Math.sin(Math.PI * beat / 6) * 0.7 : 0;
                        if (i == 2 || i >= 20) for (int k = 0; k < 10; k++) {
                            int sg = k % 2 == 0 ? 1 : -1;
                            Vec3 g = at.add(f.scale((k / 2 - 2) * 1.4)).add(side.scale((2.6 - in) * sg));
                            Deko.move(ds.get(k * 2), g);
                            // Oberes Stueck sitzt am Ende des unteren und neigt sich zur Mitte (+x liegt links).
                            float low = 0.1f * sg, high = 0.95f * sg;
                            PrunkFx.shape(ds.get(k * 2), 0.35, 2.2, 0.35, new Quaternionf(q).rotateZ(-low), i < 20 ? 6 : 2);
                            Deko.move(ds.get(k * 2 + 1), g.add(side.scale(-low * 2.2)).add(0, 2.1, 0));
                            PrunkFx.shape(ds.get(k * 2 + 1), 0.3, 2.0, 0.3, new Quaternionf(q).rotateZ(-high), i < 20 ? 8 : 2);
                        }
                        double s = 0.7 + in * 0.6;
                        PrunkFx.spin(ds.get(20), s, s, s, new Quaternionf().rotateY(i * 0.03f));
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4)) {
                            if (i % 5 == 0) Moves.slow(c, e, 12, 5);
                            if (e.position().subtract(at).horizontalDistance() > 2.2) Moves.pull(e, at, 0.25, 0);
                        }
                        if (beat != 3) return true;
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4)) Moves.hit(c, e, c.pow() * 0.58);
                        Effects.burst(c.l(), at.add(0, 1.4, 0), dust(0xD85A7A, 1.5), 24, 1, 0);
                        Effects.ring(c.l(), at, 3.6, dust(0xD85A7A, 1.2), 24);
                        Moves.sound(c.l(), at, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
                        return true;
                    }, () -> Moves.sound(c.l(), at, SoundEvents.BONE_BLOCK_BREAK, 1.4f, 0.5f));
                    Moves.sound(c.l(), at, SoundEvents.BONE_BLOCK_PLACE, 1.4f, 0.5f);
                    return true;
                }).flavor("Gespannt wie der Atem vor dem Tauchen.");
    }
}
