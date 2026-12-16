package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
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

/** Prunkwaffen, zweiter Teil: Spinnenhoehle, Krypta, Eispalast, Ameisennest, Daemonenschloss, Leere. */
final class GearPrunkArme {
    private GearPrunkArme() {}

    private static GearDef w(String id, String name, GearType t, Realm r, Item base) { return GearPrunkWaffen.w(id, name, t, r, base); }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static Vec3 hand(Ctx c) { return Actives.hand(c.p()); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    static void register() {
        spider();
        crypt();
        ice();
        insect();
        inferno();
        leere();
    }

    // ---------------------------------------------------------------- Spinnenhoehle

    private static void spider() {
        w("giftspindel", "Giftspindel", GearType.ARMBRUST, Realm.SPIDER, Items.CROSSBOW)
                .passive("Ziele unter dir nehmen 18 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> p.getY() - v.getY() > 1.2 ? 0.18 : 0))
                .cast("Abseilen", 20, "Ein Faden zieht dich hoch. 3 s lang hängst du über allem und spuckst Gift.", (c, st) -> {
                    Moves.fling(c.p(), new Vec3(0, 1.0, 0));
                    Moves.soft(c.p(), 140);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, pos(c).add(0, 1.9, 0), Blocks.CONCRETE.pick(DyeColor.WHITE), 0.04, 6, 0.04, 80));
                    PrunkFx.run(c, ds, 1, 68, i -> {
                        Deko.move(ds.getFirst(), pos(c).add(0, 1.9, 0));
                        if (i == 8) GearSets.buff(c.p(), MobEffects.SLOW_FALLING, 70, 0);
                        c.p().fallDistance = 0;
                        if (i < 6 || i % 6 != 0) return true;
                        LivingEntity t = PrunkFx.seenFirst(c.p(), 14);
                        if (t == null) return true;
                        Vec3 from = pos(c).add(0, 0.8, 0);
                        Moves.homing(c, from, Moves.mid(t).subtract(from), t, 0.9, 40, dust(0x8BE04A, 1.2), e -> {
                            Moves.hit(c, e, c.pow() * 0.17);
                            Moves.effect(c, e, MobEffects.POISON, 60, 0);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.ITEM_SLIME, 6, 0.2, 0.05);
                        });
                        Moves.sound(c.l(), from, SoundEvents.LLAMA_SPIT, 0.7f, 1.5f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.LEAD_TIED, 1f, 0.8f);
                    return true;
                }).move().flavor("Von oben sieht alles aus wie Beute.");

        w("achtaugenschild", "Achtaugenschild", GearType.SCHILD, Realm.SPIDER, Items.SHIELD)
                .passive("Wer in deinen Block schlägt, klebt 1,5 s fest.")
                .with(f -> f.block((c, st, att, t) -> {
                    if (!st.ready("pk_kleb:" + att.getUUID(), 60)) return;
                    Moves.slow(c, att, 30, 6);
                    Effects.burst(c.l(), Moves.mid(att), ParticleTypes.ITEM_COBWEB, 16, 0.4, 0.02);
                    Moves.sound(c.l(), att.position(), SoundEvents.COBWEB_PLACE, 1f, 0.8f);
                }))
                .cast("Acht Augen", 22, "6 s lang schweben acht Augen um dich. Jeder Blick trifft und schwächt.", (c, st) -> {
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 8; k++) ds.add(PrunkFx.item(c, pos(c).add(0, 1.8, 0), Items.SPIDER_EYE, 0.55, 130));
                    PrunkFx.run(c, ds, 1, 120, i -> {
                        for (int k = 0; k < 8; k++) {
                            double a = i * 0.05 + k * Math.PI / 4;
                            Vec3 q = PrunkFx.around(pos(c), a, 1.5, 1.7 + 0.25 * Math.sin(i * 0.1 + k));
                            Deko.move(ds.get(k), q);
                            if (i % 4 == 0) Deko.turn(ds.get(k), new Quaternionf().rotateY((float) (Math.PI / 2 - a)), 0.55f);
                        }
                        if (i % 20 != 10) return true;
                        List<LivingEntity> ts = PrunkFx.seen(c.p(), 12);
                        if (ts.isEmpty()) return true;
                        Map<LivingEntity, Integer> n = new HashMap<>();
                        for (int k = 0; k < 8; k++) {
                            LivingEntity t = ts.get(k % Math.min(8, ts.size()));
                            n.merge(t, 1, Integer::sum);
                            Effects.line(c.l(), PrunkFx.around(pos(c), i * 0.05 + k * Math.PI / 4, 1.5, 1.7), Moves.mid(t), dust(0xD0203A, 0.7), 0.5);
                        }
                        n.forEach((e, k) -> {
                            Moves.hit(c, e, c.pow() * 0.045 * k);
                            Moves.effect(c, e, MobEffects.WEAKNESS, 40, 0);
                        });
                        Moves.sound(c.l(), pos(c), SoundEvents.SPIDER_AMBIENT, 0.6f, 1.8f);
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.ELDER_GUARDIAN_CURSE, 0.4f, 1.8f);
                    return true;
                }).flavor("Sieben schlafen, eines nie.");
    }

    // ---------------------------------------------------------------- Krypta

    private static void crypt() {
        w("faehrstange", "Fährstange", GearType.SPEER, Realm.CRYPT, Items.STONE_SPEAR)
                .passive("Siege lassen 4 s lang Totenwasser zurück: es bremst und nagt.")
                .with(f -> f.kill((c, st, v, q) -> {
                    if (!st.ready("pk_lache", 20)) return;
                    Moves.zone(c, v.position(), 2.4, 80, 10, dust(0x3FB8A8, 1.2), e -> {
                        Moves.slow(c, e, 20, 1);
                        Moves.hit(c, e, c.pow() * 0.06);
                    });
                }).reduce((p, st) -> st.on("pk_kahn") ? 0.15 : 0))
                .cast("Überfahrt", 22, "Ein Kahn trägt dich 2 s dorthin, wohin du schaust, rammt alles und schützt dich (15 %).", (c, st) -> {
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, pos(c), Blocks.DARK_OAK_PLANKS, 1.1, 0.2, 2.6, 50));
                    ds.add(PrunkFx.block(c, pos(c), Blocks.DARK_OAK_PLANKS, 0.15, 0.55, 2.6, 50));
                    ds.add(PrunkFx.block(c, pos(c), Blocks.DARK_OAK_PLANKS, 0.15, 0.55, 2.6, 50));
                    ds.add(PrunkFx.block(c, pos(c), Blocks.SOUL_LANTERN, 0.8, 0.8, 0.8, 50));
                    Map<UUID, Integer> last = new HashMap<>();
                    PrunkFx.run(c, ds, 1, 40, i -> {
                        st.hold("pk_kahn", 3);
                        Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), at = pos(c);
                        boolean step = Moves.solid(c.l(), BlockPos.containing(at.add(f.scale(0.9)).add(0, 0.3, 0)))
                                && !Moves.solid(c.l(), BlockPos.containing(at.add(f.scale(0.9)).add(0, 1.3, 0)));
                        Moves.fling(c.p(), new Vec3(f.x * 0.62, step ? 0.45 : c.p().onGround() ? 0.02 : -0.25, f.z * 0.62));
                        Deko.move(ds.get(0), at.add(0, 0.02, 0));
                        Deko.move(ds.get(1), at.add(side.scale(0.55)).add(0, 0.1, 0));
                        Deko.move(ds.get(2), at.add(side.scale(-0.55)).add(0, 0.1, 0));
                        Deko.move(ds.get(3), at.add(f.scale(1.3)).add(0, 0.3, 0));
                        Quaternionf q = PrunkFx.yaw(f);
                        PrunkFx.shape(ds.get(0), 1.1, 0.2, 2.6, q, 2);
                        PrunkFx.shape(ds.get(1), 0.15, 0.55, 2.6, q, 2);
                        PrunkFx.shape(ds.get(2), 0.15, 0.55, 2.6, q, 2);
                        c.l().sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.3, at.z, 2, 0.6, 0.1, 0.6, 0.02);
                        c.l().sendParticles(dust(0x3FB8A8, 1.4), at.x, at.y + 0.1, at.z, 5, 0.8, 0.05, 0.8, 0);
                        if (i % 8 == 0) Moves.sound(c.l(), at, SoundEvents.BOAT_PADDLE_WATER, 1f, 0.6f);
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.9, 0), 2.4)) {
                            Integer w = last.get(e.getUUID());
                            if (w != null && i - w < 20) continue;
                            last.put(e.getUUID(), i);
                            Moves.hit(c, e, c.pow() * (w == null ? 1.1 : 0.4));
                            Moves.push(e, at, 0.7, 0.35);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.SOUL, 8, 0.3, 0.05);
                        }
                        return true;
                    }, () -> Moves.soft(c.p(), 30));
                    // Vor dem Bug: auch was erst im Weg steht, bekommt die Welle ab.
                    for (LivingEntity e : Moves.cone(c.p(), 5, 0.7)) {
                        Moves.hit(c, e, c.pow() * 0.3);
                        Moves.slow(c, e, 30, 1);
                    }
                    Moves.sound(c.l(), pos(c), SoundEvents.SOUL_ESCAPE.value(), 1.4f, 0.6f);
                    return true;
                }).move().flavor("Die Münze ist schon bezahlt.");

        w("sargnagler", "Sargnagler", GearType.ARMBRUST, Realm.CRYPT, Items.CROSSBOW)
                .passive("Nach 3 s ohne Treffer trifft dein nächster Schuss 35 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> r && Fx.now() - st.lastHitTick > 60 ? 0.35 : 0))
                .cast("Sargschluss", 20, "Sargwände schließen sich 2,5 s um das Ziel, dann fällt der Deckel.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 18);
                    if (t == null) return Actives.noTarget(c.p());
                    Vec3 at = t.position(), f = Actives.flat(c.p()), side = PrunkFx.side(f);
                    Quaternionf q = PrunkFx.yaw(f);
                    Vec3[] where = {side.scale(1.2), side.scale(-1.2), f.scale(1.7), f.scale(-1.7)};
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 4; k++) {
                        Display d = PrunkFx.block(c, at.add(where[k]), Blocks.DARK_OAK_PLANKS, 0.1, 0.1, 0.1, 90);
                        ds.add(d);
                        boolean lang = k < 2;
                        Moves.later(c, 1 + k * 2, () -> {
                            PrunkFx.shape(d, lang ? 0.2 : 2.4, 2.1, lang ? 3.4 : 0.2, q, 4);
                            Moves.sound(c.l(), at, SoundEvents.WOOD_PLACE, 1.2f, 0.5f);
                        });
                    }
                    ds.add(PrunkFx.block(c, at.add(0, 6, 0), Blocks.DARK_OAK_PLANKS, 0.1, 0.1, 0.1, 90));
                    PrunkFx.run(c, ds, 1, 66, i -> {
                        if (i == 2) PrunkFx.shape(ds.get(4), 2.7, 0.25, 3.7, q, 4);
                        if (i % 5 == 0 && i < 52) {
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 1, 0), 2.1)) Moves.slow(c, e, 12, 6);
                            c.l().sendParticles(ParticleTypes.ASH, at.x, at.y + 1.5, at.z, 16, 1.2, 0.8, 1.2, 0);
                        }
                        double y = i < 46 ? 5 + 0.1 * Math.sin(i * 0.3) : Math.max(2.1, 5 - (i - 46) * 0.75);
                        Deko.move(ds.get(4), at.add(0, y, 0));
                        if (i != 50) return true;
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 1, 0), 2.5)) Moves.hit(c, e, c.pow() * 1.75);
                        Effects.burst(c.l(), at.add(0, 1.8, 0), GearSets.block(Blocks.DARK_OAK_PLANKS), 40, 1, 0.1);
                        Effects.burst(c.l(), at.add(0, 1.2, 0), ParticleTypes.SOUL, 16, 0.8, 0.05);
                        Moves.sound(c.l(), at, SoundEvents.CHEST_CLOSE, 1.4f, 0.5f);
                        Moves.sound(c.l(), at, SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.6f);
                        return true;
                    }, null);
                    return true;
                }).flavor("Maßanfertigung, immer etwas zu eng.");
    }

    // ---------------------------------------------------------------- Eispalast

    private static void ice() {
        w("firnzack", "Firnzack", GearType.DREIZACK, Realm.ICE, Items.TRIDENT)
                .passive("Treffer legen Firn um dich: je Schicht 2 % weniger Schaden, höchstens vier, 6 s lang.")
                .with(f -> f.reduce((p, st) -> st.on("pk_firnzeit") ? 0.02 * st.get("pk_firn") : 0).hit(h -> {
                    if (!h.st().on("pk_firnzeit")) h.st().put("pk_firn", 0);
                    h.st().hold("pk_firnzeit", 120);
                    if (!h.st().ready("pk_firn#", 10)) return;
                    double n = h.st().add("pk_firn", 1, 4);
                    Effects.ring(h.l(), pos(h.c()).add(0, 0.3 + 0.3 * n, 0), 0.8, ParticleTypes.SNOWFLAKE, 10);
                }))
                .cast("Lawinenball", 20, "Ein Schneeball rollt los, wächst, reißt Gegner mit und birst am Ende.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p());
                    Vec3[] at = {pos(c).add(f.scale(1.4))};
                    Set<UUID> done = new HashSet<>();
                    List<LivingEntity> held = new ArrayList<>();
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at[0], Blocks.SNOW_BLOCK, 0.6, 0.6, 0.6, 60));
                    ds.add(PrunkFx.block(c, at[0], Blocks.PACKED_ICE, 0.5, 0.5, 0.5, 60));
                    PrunkFx.run(c, ds, 1, 32, i -> {
                        double s = 0.7 + i * 0.07;
                        Vec3 q = at[0].add(f.scale(0.5));
                        if (Moves.solid(c.l(), BlockPos.containing(q.add(f.scale(s * 0.4)).add(0, 1.2, 0)))) return false;
                        at[0] = Moves.ground(c.l(), q.add(0, 1.1, 0));
                        Vec3 m = at[0].add(0, s * 0.5, 0);
                        for (int k = 0; k < 2; k++) {
                            Deko.move(ds.get(k), m);
                            PrunkFx.spin(ds.get(k), s, s, s, PrunkFx.yaw(f).rotateX(i * 0.4f + k * 0.8f).rotateZ(k * 0.8f));
                        }
                        c.l().sendParticles(ParticleTypes.ITEM_SNOWBALL, at[0].x, at[0].y + 0.2, at[0].z, 8, s * 0.5, 0.1, s * 0.5, 0.05);
                        c.l().sendParticles(ParticleTypes.SNOWFLAKE, m.x, m.y, m.z, 6, s * 0.5, s * 0.5, s * 0.5, 0.02);
                        if (i % 4 == 0) Moves.sound(c.l(), m, SoundEvents.SNOW_BREAK, 1.2f, 0.5f);
                        for (LivingEntity e : Moves.foes(c.p(), m, s * 0.5 + 0.7)) {
                            if (!done.add(e.getUUID())) continue;
                            Moves.hit(c, e, c.pow() * 0.75);
                            held.add(e);
                        }
                        for (LivingEntity e : held) PrunkFx.carry(c, e, at[0].add(f.scale(0.8)).add(0, 0.3, 0), 0.75);
                        return true;
                    }, () -> {
                        Moves.nova(c, at[0], 3.8, c.pow() * 1.0, 0.4, ParticleTypes.SNOWFLAKE);
                        for (LivingEntity e : Moves.foes(c.p(), at[0], 3.8)) Moves.slow(c, e, 50, 4);
                        Effects.burst(c.l(), at[0].add(0, 1.2, 0), GearSets.block(Blocks.SNOW_BLOCK), 80, 1.4, 0.2);
                        Moves.sound(c.l(), at[0], SoundEvents.GLASS_BREAK, 1.2f, 0.5f);
                    });
                    return true;
                }).flavor("Der Berg hat nur kurz genickt.");

        w("spiegelsee", "Spiegelsee", GearType.SCHILD, Realm.ICE, Items.SHIELD)
                .passive("Ein Block spiegelt dich fort: Gegner verlieren dich, du läufst kurz schneller (12 s).")
                .with(f -> f.block((c, st, att, t) -> {
                    if (!st.ready("pk_spiegel", 240)) return;
                    dev.awakened.server.system.Skills.clearAggro(c.p());
                    GearSets.buff(c.p(), MobEffects.SPEED, 40, 1);
                    Effects.burst(c.l(), pos(c).add(0, 1, 0), GearSets.block(Blocks.ICE), 30, 0.5, 0.1);
                    Moves.sound(c.l(), pos(c), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.5f);
                }).reduce((p, st) -> st.on("pk_dom") ? 0.15 : 0))
                .cast("Eisdom", 26, "5 s lang ein Dom aus Eis: drinnen 15 % weniger Schaden, Gegner werden hinausgestoßen. Dann zerspringt er.", (c, st) -> {
                    Vec3 at = pos(c);
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 12; k++) {
                        double a = k * Math.PI / 6;
                        Vec3 q = PrunkFx.around(at, a, 3.2, 0);
                        Display d = PrunkFx.block(c, q, k % 2 == 0 ? Blocks.ICE : Blocks.PACKED_ICE, 1.6, 0.1, 0.16, 125);
                        ds.add(d);
                        Quaternionf lean = PrunkFx.yaw(q.subtract(at)).rotateX(-0.28f);
                        Moves.later(c, 1 + k % 3, () -> PrunkFx.shape(d, 1.6, 2.9, 0.16, lean, 6));
                    }
                    PrunkFx.run(c, ds, 1, 112, i -> {
                        if (i < 100) {
                            if (pos(c).distanceToSqr(at) < 12) st.hold("pk_dom", 3);
                            if (i % 10 == 0) {
                                c.l().sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 2.4, at.z, 14, 1.6, 0.4, 1.6, 0.01);
                                for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4.6)) {
                                    Moves.push(e, at, 0.8, 0.15);
                                    Moves.slow(c, e, 20, 1);
                                    Moves.hit(c, e, c.pow() * 0.08);
                                }
                            }
                            if (i == 0) for (ServerPlayer q : c.l().getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(at) < 11)) Actives.shell(q, 4, 100);
                            return true;
                        }
                        if (i == 100) {
                            Moves.nova(c, at, 6.2, c.pow() * 1.1, 0.6, ParticleTypes.SNOWFLAKE);
                            for (LivingEntity e : Moves.foes(c.p(), at, 6.2)) Moves.slow(c, e, 40, 2);
                            Moves.sound(c.l(), at, SoundEvents.GLASS_BREAK, 1.4f, 0.6f);
                        }
                        for (int k = 0; k < 12; k++) Deko.move(ds.get(k), PrunkFx.around(at, k * Math.PI / 6, 3.2 + (i - 99) * 0.35, (i - 99) * 0.1));
                        return true;
                    }, null);
                    Moves.sound(c.l(), at, SoundEvents.PLAYER_HURT_FREEZE, 1.2f, 0.5f);
                    return true;
                }).flavor("Wer hineinsieht, friert zuerst.");
    }

    // ---------------------------------------------------------------- Ameisennest

    private static void insect() {
        w("wabenzepter", "Wabenzepter", GearType.STAB, Realm.INSECT, Items.GOLDEN_SWORD).model("honeycomb")
                .passive("Jeder vierte Hieb klebt: das Ziel steckt 1 s in Honig.")
                .with(f -> f.hit(h -> {
                    if (!h.every("pk_honig", 4, 24)) return;
                    Moves.slow(h.c(), h.v(), 20, 6);
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.FALLING_HONEY, 14, 0.4, 0);
                    Moves.sound(h.l(), h.v().position(), SoundEvents.HONEY_BLOCK_SLIDE, 1f, 0.8f);
                }))
                .cast("Wabenfeld", 18, "Sieben Waben wachsen am Ziel und platzen reihum. Jeder Treffer heilt dich ein wenig.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 18);
                    Vec3[] cell = new Vec3[7];
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 7; k++) cell[k] = k == 0 ? at : Moves.ground(c.l(), PrunkFx.around(at, k * Math.PI / 3, 2.5, 1));
                    PrunkFx.run(c, ds, 1, 64, i -> {
                        if (i < 14 && i % 2 == 0) {
                            int k = i / 2;
                            Display d = PrunkFx.block(c, cell[k].add(0, 0.02, 0), k == 0 ? Blocks.HONEY_BLOCK : Blocks.HONEYCOMB_BLOCK, 0.3, 0.1, 0.3, 80);
                            ds.add(d);
                            Quaternionf q = new Quaternionf().rotateY(k * 1.047f);
                            Moves.later(c, 1, () -> PrunkFx.shape(d, 1.8, 0.35, 1.8, q, 4));
                            Moves.sound(c.l(), cell[k], SoundEvents.HONEY_BLOCK_PLACE, 1f, 0.8f + 0.08f * k);
                        }
                        if (i < 14 || i % 6 != 2) {
                            if (i % 5 == 0) for (LivingEntity e : Moves.foes(c.p(), at, 4.2)) Moves.slow(c, e, 12, 2);
                            return true;
                        }
                        int k = (i - 20) / 6;
                        if (k < 0 || k > 6 || k >= ds.size()) return true;
                        Deko.remove(ds.get(k));
                        Effects.burst(c.l(), cell[k].add(0, 0.5, 0), GearSets.block(Blocks.HONEYCOMB_BLOCK), 26, 0.7, 0.1);
                        Effects.burst(c.l(), cell[k].add(0, 0.8, 0), ParticleTypes.FALLING_NECTAR, 14, 0.7, 0);
                        Moves.sound(c.l(), cell[k], SoundEvents.HONEY_BLOCK_BREAK, 1.2f, 0.7f);
                        for (LivingEntity e : Moves.foes(c.p(), cell[k].add(0, 0.8, 0), 1.6)) {
                            Moves.hit(c, e, c.pow() * 0.75);
                            GearCombat.heal(c.p(), 0.6);
                        }
                        return true;
                    }, null);
                    return true;
                }).flavor("Süß für den, der es trägt.");

        w("treiberbogen", "Treiberbogen", GearType.BOGEN, Realm.INSECT, Items.BOW)
                .passive("Treffer legen Eier ab. Nach 2 s schlüpft eine Larve und beißt den nächsten Gegner.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.st().ready("pk_ei", 30)) return;
                    Vec3 at = Moves.mid(h.v());
                    h.later(40, () -> {
                        LivingEntity t = Moves.nearest(h.p(), at, 8, Set.of());
                        if (t == null) return;
                        Display d = PrunkFx.block(h.c(), at, Blocks.BROWN_MUSHROOM_BLOCK, 0.25, 0.2, 0.4, 60);
                        PrunkFx.chase(h.c(), d, at, t, 0.6, 50, dust(0xC88A3A, 0.8), e -> {
                            Effects.burst(h.l(), Moves.mid(e), ParticleTypes.EGG_CRACK, 8, 0.2, 0.05);
                            Moves.hit(h.c(), e, h.pow() * 0.35);
                        });
                        Moves.sound(h.l(), at, SoundEvents.SILVERFISH_AMBIENT, 0.6f, 1.6f);
                    });
                }))
                .cast("Treiberameisen", 18, "6 s lang marschiert eine Kolonne vor dir auf und ab und frisst, was im Weg steht.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), a = pos(c).add(f);
                    double len = 12;
                    while (len > 3 && Moves.solid(c.l(), BlockPos.containing(a.add(f.scale(len)).add(0, 1, 0)))) len--;
                    double reach = len;
                    Vec3 b = a.add(f.scale(len));
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 16; k++) ds.add(PrunkFx.block(c, a, k % 3 == 0 ? Blocks.MUD : Blocks.BROWN_MUSHROOM_BLOCK, 0.28, 0.2, 0.45, 130));
                    Quaternionf q = PrunkFx.yaw(f);
                    for (Display d : ds) PrunkFx.shape(d, 0.28, 0.2, 0.45, q, 1);
                    PrunkFx.run(c, ds, 1, 120, i -> {
                        for (int k = 0; k < ds.size(); k++) {
                            double s = (i * 0.28 + k * 2 * reach / ds.size()) % (2 * reach);
                            boolean back = s > reach;
                            Vec3 g = a.add(f.scale(back ? 2 * reach - s : s)).add(side.scale(back ? 0.5 : -0.5));
                            if ((i + k) % 2 == 0) Deko.move(ds.get(k), Moves.ground(c.l(), g.add(0, 1.2, 0)).add(0, 0.05 * Math.abs(Math.sin(i + k)), 0));
                        }
                        if (i % 10 != 5) return true;
                        for (LivingEntity e : Moves.foes(c.p(), a.lerp(b, 0.5).add(0, 0.8, 0), reach / 2 + 1.5)) {
                            if (PrunkFx.toLine(e.position(), a, b) > 1.5 + e.getBbWidth() * 0.5) continue;
                            Moves.hit(c, e, c.pow() * 0.14);
                            Moves.slow(c, e, 20, 0);
                            Effects.burst(c.l(), e.position().add(0, 0.3, 0), GearSets.block(Blocks.MUD), 6, 0.3, 0.05);
                        }
                        Moves.sound(c.l(), a.lerp(b, (i % 40) / 40.0), SoundEvents.SILVERFISH_STEP, 1f, 0.8f);
                        return true;
                    }, null);
                    return true;
                }).flavor("Sie fragen nie nach dem Weg.");
    }

    // ---------------------------------------------------------------- Daemonenschloss

    private static void inferno() {
        w("pfortenschild", "Pfortenschild", GearType.SCHILD, Realm.INFERNO, Items.SHIELD)
                .passive("Geblockte Angreifer fangen Feuer, unter ihnen glüht 3 s lang der Boden.")
                .with(f -> f.block((c, st, att, t) -> {
                    if (Moves.valid(c.p(), att)) att.igniteForSeconds(4);
                    if (st.ready("pk_glut", 60)) Moves.zone(c, att.position(), 1.8, 60, 10, ParticleTypes.SMALL_FLAME, e -> Moves.hit(c, e, c.pow() * 0.06));
                }))
                .cast("Pforte öffnen", 24, "Zwei Torflügel schwingen vor dir auf. 4 s lang schlägt ein Feuerstrom heraus.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), base = Moves.ground(c.l(), pos(c).add(f.scale(1.6)).add(0, 0.5, 0));
                    Quaternionf q = PrunkFx.yaw(f);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, base.add(side.scale(1.35)), Blocks.NETHER_BRICKS, 0.4, 3.2, 0.4, 130));
                    ds.add(PrunkFx.block(c, base.add(side.scale(-1.35)), Blocks.NETHER_BRICKS, 0.4, 3.2, 0.4, 130));
                    ds.add(PrunkFx.block(c, base.add(0, 3.1, 0), Blocks.CHISELED_NETHER_BRICKS, 3.2, 0.4, 0.5, 130));
                    ds.add(PrunkFx.block(c, base.add(side.scale(0.6)), Blocks.OBSIDIAN, 1.15, 3, 0.18, 130));
                    ds.add(PrunkFx.block(c, base.add(side.scale(-0.6)), Blocks.OBSIDIAN, 1.15, 3, 0.18, 130));
                    PrunkFx.shape(ds.get(0), 0.4, 3.2, 0.4, q, 1);
                    PrunkFx.shape(ds.get(1), 0.4, 3.2, 0.4, q, 1);
                    PrunkFx.shape(ds.get(2), 3.2, 0.4, 0.5, q, 1);
                    PrunkFx.run(c, ds, 1, 104, i -> {
                        double open = i < 10 ? i / 10.0 : i < 94 ? 1 : Math.max(0, 1 - (i - 94) / 8.0);
                        if (i <= 10 || i >= 94) for (int k = 0; k < 2; k++) {
                            int sg = k == 0 ? 1 : -1;
                            // Angel am Pfosten, der Fluegel schwingt nach vorn auf.
                            double a = open * 1.75;
                            Vec3 leaf = side.scale(-sg * Math.cos(a) * 0.58).add(f.scale(Math.sin(a) * 0.58));
                            Deko.move(ds.get(3 + k), base.add(side.scale(1.2 * sg)).add(leaf));
                            PrunkFx.shape(ds.get(3 + k), 1.15, 3, 0.18, PrunkFx.yaw(PrunkFx.side(leaf.normalize())), 2);
                        }
                        if (i < 10 || i >= 92) return true;
                        Vec3 m = base.add(0, 1.3, 0);
                        for (int k = 0; k < 4; k++) {
                            double s = 0.5 + ((i * 0.55 + k * 2.1) % 8);
                            Vec3 g = m.add(f.scale(s));
                            c.l().sendParticles(ParticleTypes.FLAME, g.x, g.y, g.z, 5, 0.3 + s * 0.1, 0.5, 0.3 + s * 0.1, 0.03);
                        }
                        if (i % 5 != 0) return true;
                        if (i % 10 == 0) {
                            c.l().sendParticles(ParticleTypes.LAVA, m.x, m.y, m.z, 4, 0.6, 0.6, 0.6, 0);
                            Moves.sound(c.l(), m, SoundEvents.BLAZE_SHOOT, 0.9f, 0.5f);
                        }
                        for (LivingEntity e : Moves.foes(c.p(), m.add(f.scale(4)), 5.5)) {
                            Vec3 d = e.position().subtract(base);
                            double along = d.dot(f);
                            if (along < -0.6 || along > 8.5 || Math.abs(d.dot(side)) > 1.4 + along * 0.22) continue;
                            Moves.hit(c, e, c.pow() * 0.11);
                            e.igniteForSeconds(2);
                            Moves.push(e, e.position().subtract(f), 0.22, 0.05);
                        }
                        return true;
                    }, () -> Moves.sound(c.l(), base, SoundEvents.IRON_DOOR_CLOSE, 1.2f, 0.5f));
                    Moves.sound(c.l(), base, SoundEvents.IRON_DOOR_OPEN, 1.2f, 0.5f);
                    return true;
                }).flavor("Anklopfen hilft nur von innen.");

        w("brandstifter", "Brandstifter", GearType.DOLCH, Realm.INFERNO, Items.NETHERITE_SWORD).model("golden_sword")
                .passive("Hiebe zünden manchmal (25 %). Hiebe auf Brennende machen dich 2 s lang schneller.")
                .with(f -> f.hit(h -> {
                    if (h.v().isOnFire()) GearSets.buff(h.p(), MobEffects.SPEED, 40, 1);
                    else if (h.roll(0.25)) h.v().igniteForSeconds(3);
                }))
                .cast("Feuerspur", 18, "5 s lang zieht dein Weg eine Spur. Dann schlägt sie hoch, und was du umkreist hast, brennt doppelt.", (c, st) -> {
                    List<Vec3> trail = new ArrayList<>();
                    List<Display> ds = new ArrayList<>();
                    Moves.steps(c, 1, 1, 101, i -> {
                        if (i % 3 == 0 && i < 100) {
                            Vec3 g = Moves.ground(c.l(), pos(c).add(0, 0.5, 0));
                            if (trail.isEmpty() || trail.getLast().distanceToSqr(g) > 0.4) trail.add(g);
                        }
                        if (i % 5 == 0) for (Vec3 t : trail) c.l().sendParticles(ParticleTypes.SMALL_FLAME, t.x, t.y + 0.15, t.z, 2, 0.2, 0.05, 0.2, 0.005);
                        if (i % 10 == 5) {
                            Set<UUID> done = new HashSet<>();
                            for (Vec3 t : trail) for (LivingEntity e : Moves.foes(c.p(), t.add(0, 0.6, 0), 0.8)) if (done.add(e.getUUID())) {
                                Moves.hit(c, e, c.pow() * 0.06);
                                e.igniteForSeconds(1);
                            }
                        }
                        if (i < 100) return true;
                        erupt(c, trail, ds);
                        return false;
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.FLINTANDSTEEL_USE, 1f, 0.8f);
                    return true;
                }).flavor("Unterschrieben mit Ruß.");
    }

    private static void erupt(Ctx c, List<Vec3> trail, List<Display> ds) {
        Vec3 at = pos(c);
        for (int k = 0; k < trail.size(); k++) {
            Vec3 t = trail.get(k);
            c.l().sendParticles(ParticleTypes.FLAME, t.x, t.y + 0.8, t.z, 10, 0.15, 0.7, 0.15, 0.03);
            if (k % 3 == 0) ds.add(PrunkFx.block(c, t, Blocks.MAGMA_BLOCK, 0.3, 1.8, 0.3, 16));
        }
        PrunkFx.run(c, ds, 1, 12, i -> {
            if (i == 4) for (Display d : ds) PrunkFx.shape(d, 0.2, 0.1, 0.2, new Quaternionf(), 6);
            return true;
        }, null);
        Set<LivingEntity> near = new HashSet<>();
        for (Vec3 t : trail) near.addAll(Moves.foes(c.p(), t.add(0, 0.7, 0), 1.5));
        near.addAll(Moves.foes(c.p(), at.add(0, 0.7, 0), 3.4));
        Set<LivingEntity> in = new HashSet<>();
        if (trail.size() >= 5) {
            Vec3 m = Vec3.ZERO;
            for (Vec3 t : trail) m = m.add(t.scale(1.0 / trail.size()));
            double r = 1;
            for (Vec3 t : trail) r = Math.max(r, t.distanceTo(m));
            for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.7, 0), Math.min(14, r))) if (PrunkFx.inside(e.position(), trail)) in.add(e);
        }
        Set<LivingEntity> all = new HashSet<>(near);
        all.addAll(in);
        int n = 0;
        for (LivingEntity e : all) {
            if (++n > 20) break;
            Moves.hit(c, e, c.pow() * ((near.contains(e) ? 0.9 : 0) + (in.contains(e) ? 0.9 : 0)));
            e.igniteForSeconds(4);
            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.LAVA, 6, 0.3, 0.1);
        }
        Effects.ring(c.l(), at, 3.4, ParticleTypes.FLAME, 30);
        Moves.sound(c.l(), at, SoundEvents.FIRECHARGE_USE, 1.2f, 0.5f);
        Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.9f);
    }

    // ---------------------------------------------------------------- Die Leere

    /** Sternbilder, die gerade offen sind: Spieler -> gesetzte Sterne. */
    private static final Map<UUID, List<Vec3>> STARS = new HashMap<>();

    private static void leere() {
        w("kehrseite", "Kehrseite", GearType.SCHILD, Realm.VOID, Items.SHIELD)
                .passive("Jeder Block sammelt Leere (höchstens 3). Dein nächster Hieb setzt sie frei: je Ladung 15 % mehr Schaden.")
                .with(f -> f.block((c, st, att, t) -> {
                    if (st.nextHitUntil <= Fx.now()) st.nextHitBonus = 0;
                    st.nextHitUntil = Fx.now() + 100;
                    st.nextHitBonus = Math.min(0.45, st.nextHitBonus + 0.15);
                    Effects.ring(c.l(), pos(c).add(0, 0.8, 0), 0.9, ParticleTypes.REVERSE_PORTAL, 16);
                }))
                .cast("Platzwechsel", 18, "Tausche den Platz mit dem Gegner vor dir. Beide Orte stürzen ein.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 14);
                    if (t == null) return Actives.noTarget(c.p());
                    Vec3 mine = pos(c), his = t.position();
                    boolean swap = t instanceof Mob m && !m.isNoAi() && !Moves.elite(t) && t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.95 && Actives.free(c.p(), his);
                    if (swap) {
                        Moves.blink(c, his, ParticleTypes.REVERSE_PORTAL);
                        t.teleportTo(mine.x, mine.y, mine.z);
                        t.setDeltaMovement(Vec3.ZERO);
                        t.fallDistance = 0;
                    }
                    Effects.line(c.l(), mine.add(0, 1, 0), his.add(0, 1, 0), dust(0x9B5CFF, 1.4), 0.3);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, mine.add(0, 1, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.9, 0.9, 0.9, 30));
                    ds.add(PrunkFx.block(c, his.add(0, 1, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.9, 0.9, 0.9, 30));
                    PrunkFx.run(c, ds, 1, 14, i -> {
                        double s = i < 8 ? 0.4 + i * 0.12 : Math.max(0.05, 1.3 - (i - 7) * 0.22);
                        for (Display d : ds) PrunkFx.spin(d, s, s, s, new Quaternionf().rotateXYZ(i * 0.5f, i * 0.4f, i * 0.3f));
                        for (Vec3 at : new Vec3[]{mine, his}) {
                            Effects.ring(c.l(), at.add(0, 0.8, 0), Math.max(0.3, 3.2 - i * 0.22), ParticleTypes.PORTAL, 18);
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 4)) Moves.pull(e, at, 0.3, 0);
                        }
                        return true;
                    }, () -> {
                        for (Vec3 at : new Vec3[]{mine, his}) {
                            Moves.nova(c, at, 3.4, c.pow() * 0.95, 0.5, ParticleTypes.REVERSE_PORTAL);
                            Moves.sound(c.l(), at, SoundEvents.DRAGON_FIREBALL_EXPLODE, 0.8f, 0.6f);
                        }
                    });
                    Moves.sound(c.l(), mine, SoundEvents.SHULKER_TELEPORT, 1f, 0.6f);
                    return true;
                }).move().flavor("Auf der anderen Seite steht derselbe Satz.");

        w("sternnadel", "Sternnadel", GearType.SPEER, Realm.VOID, Items.DIAMOND_SPEAR)
                .passive("Jeder fünfte Stoß durchsticht auch alles, was bis zu 7 Blöcke hinter dem Ziel steht.")
                .with(f -> f.hit(h -> {
                    List<Vec3> sky = STARS.get(h.p().getUUID());
                    if (sky != null && sky.size() < 8 && h.st().ready("pk_stern", 8)) {
                        Vec3 q = Moves.mid(h.v()).add(PrunkFx.rnd(h.c()) * 2.4, 0.6, PrunkFx.rnd(h.c()) * 2.4);
                        sky.add(q);
                        Effects.burst(h.l(), q, ParticleTypes.END_ROD, 6, 0.1, 0.05);
                    }
                    if (!h.every("pk_stich", 5, 24)) return;
                    Vec3 dir = h.v().position().subtract(pos(h.c())).multiply(1, 0, 1);
                    if (dir.lengthSqr() < 1e-3) return;
                    h.later(1, () -> {
                        Moves.beam(h.c(), Moves.mid(h.v()), dir, 7, 0.9, dust(0xC9A8FF, 1), e -> { if (e != h.v()) Moves.hit(h.c(), e, h.pow() * 0.55); });
                        Moves.sound(h.l(), h.v().position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.6f);
                    });
                }))
                .cast("Sternbild", 22, "Drei Sterne umringen das Ziel, jeder Treffer setzt einen weiteren. Nach 4 s zerschneiden ihre Linien alles.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 18);
                    if (t == null) return Actives.noTarget(c.p());
                    UUID id = c.p().getUUID();
                    List<Vec3> sky = new ArrayList<>();
                    for (int k = 0; k < 3; k++) sky.add(PrunkFx.around(t.position(), k * Math.PI * 2 / 3 + 0.5, 2.6, 1.6));
                    STARS.put(id, sky);
                    // Bricht der Ablauf ab (Tod, Weltwechsel), wird der Eintrag trotzdem frei.
                    dev.awakened.server.core.Tasks.later(100, () -> STARS.remove(id, sky));
                    List<Display> ds = new ArrayList<>();
                    PrunkFx.run(c, ds, 1, 92, i -> {
                        PrunkFx.fit(ds, sky.size(), k -> PrunkFx.item(c, sky.get(k), Items.NETHER_STAR, 0.7, 110));
                        for (int k = 0; k < ds.size(); k++) {
                            if (i % 4 == 0) Deko.turn(ds.get(k), new Quaternionf().rotateY(i * 0.15f + k), 0.7f + (i >= 80 ? (i - 80) * 0.08f : 0));
                            Vec3 q = sky.get(k);
                            if (i % 5 == 0) c.l().sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.1, 0.1, 0.1, 0.01);
                        }
                        if (i == 80) STARS.remove(id, sky);
                        if (i >= 80) for (int k = 0; k < sky.size(); k++) {
                            Vec3 a = sky.get(k), b = sky.get((k + 1) % sky.size());
                            Effects.line(c.l(), a, a.lerp(b, (i - 79) / 12.0), dust(0xC9A8FF, 1.1), 0.5);
                        }
                        return true;
                    }, () -> cut(c, sky));
                    Moves.sound(c.l(), t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.4f);
                    return true;
                }).flavor("Näht Nacht an Nacht.");
    }

    private static void cut(Ctx c, List<Vec3> sky) {
        Vec3 m = Vec3.ZERO;
        for (Vec3 s : sky) m = m.add(s.scale(1.0 / sky.size()));
        double r = 1;
        for (Vec3 s : sky) r = Math.max(r, s.distanceTo(m));
        for (int k = 0; k < sky.size(); k++) Effects.line(c.l(), sky.get(k), sky.get((k + 1) % sky.size()), ParticleTypes.END_ROD, 0.3);
        for (LivingEntity e : Moves.foes(c.p(), m, Math.min(14, r + 2))) {
            double d = 99;
            for (int k = 0; k < sky.size(); k++) d = Math.min(d, PrunkFx.toLine(e.position(), sky.get(k), sky.get((k + 1) % sky.size())));
            double dmg = (d <= 1.4 + e.getBbWidth() * 0.5 ? 1.2 : 0) + (PrunkFx.inside(e.position(), sky) ? 0.7 : 0);
            if (dmg <= 0) continue;
            Moves.hit(c, e, c.pow() * dmg);
            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.FIREWORK, 14, 0.3, 0.1);
        }
        Moves.sound(c.l(), m, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2f, 0.8f);
        Moves.sound(c.l(), m, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.6f);
    }
}
