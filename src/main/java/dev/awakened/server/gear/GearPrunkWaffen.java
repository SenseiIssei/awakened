package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Prunkwaffen, erster Teil: Sternenwrack, Ertrunkene Stadt, Uhrwerkfestung, Blutkathedrale, Titanengrab, Goblinhoehle. */
final class GearPrunkWaffen {
    private GearPrunkWaffen() {}

    static GearDef w(String id, String name, GearType t, Realm r, Item base) { return GearDb.reg(id, name, t, r, Rarity.LEGENDAER, base).prunk(); }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static Vec3 hand(Ctx c) { return Actives.hand(c.p()); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    static Block copper() { return Blocks.CUT_COPPER.asList().getFirst(); }

    static void register() {
        wrack();
        tide();
        cog();
        blood();
        tomb();
        goblin();
    }

    // ---------------------------------------------------------------- Sternenwrack

    private static void wrack() {
        w("dreisonnengabel", "Dreisonnengabel", GearType.DREIZACK, Realm.WRACK, Items.TRIDENT)
                .passive("Ziele in der Luft nehmen 20 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v.onGround() || v.isInWater() ? 0 : 0.20))
                .cast("Umlaufbahn", 22, "Reißt alles ringsum in eine Umlaufbahn um dich und schleudert es dann zu Boden.", (c, st) -> {
                    List<LivingEntity> ts = new ArrayList<>(Moves.foes(c.p(), pos(c), 7.5));
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    List<Display> suns = new ArrayList<>();
                    Block[] kind = {Blocks.GLOWSTONE, Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT};
                    for (int k = 0; k < 3; k++) suns.add(PrunkFx.block(c, pos(c).add(0, 1.6, 0), kind[k], 0.5, 0.5, 0.5, 60));
                    PrunkFx.run(c, suns, 1, 38, i -> {
                        Vec3 at = pos(c);
                        for (int k = 0; k < suns.size(); k++) {
                            Vec3 q = PrunkFx.around(at, -i * 0.3 + k * Math.PI * 2 / 3, 2.1, 1.7 + 0.5 * Math.sin(i * 0.2 + k * 2));
                            Deko.move(suns.get(k), q);
                            PrunkFx.spin(suns.get(k), 0.5, 0.5, 0.5, new Quaternionf().rotateXYZ(i * 0.2f, i * 0.3f, 0));
                            c.l().sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.01);
                        }
                        for (int k = 0; k < ts.size(); k++) {
                            LivingEntity e = ts.get(k);
                            PrunkFx.carry(c, e, PrunkFx.around(at, i * 0.2 + k * Math.PI * 2 / ts.size(), 3.4, 1.8), 0.9);
                            if (i % 12 == 6) {
                                Moves.hit(c, e, c.pow() * 0.22);
                                Effects.burst(c.l(), Moves.mid(e), ParticleTypes.END_ROD, 6, 0.3, 0.03);
                            }
                        }
                        Effects.ring(c.l(), at.add(0, 1.6, 0), 3.4, dust(0x9FD3FF, 0.9), 20);
                        return true;
                    }, () -> {
                        for (LivingEntity e : ts) {
                            if (!Moves.valid(c.p(), e)) continue;
                            if (!Moves.boss(e)) { e.setDeltaMovement(0, -1.1, 0); e.needsSync = true; }
                            Moves.later(c, 5, () -> {
                                Effects.burst(c.l(), e.position().add(0, 0.2, 0), ParticleTypes.FIREWORK, 14, 0.4, 0.1);
                                Moves.hit(c, e, c.pow() * 1.1);
                            });
                        }
                        Moves.sound(c.l(), pos(c), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.BEACON_ACTIVATE, 1f, 1.5f);
                    return true;
                }).flavor("Drei Sonnen, und keine davon geht unter.");

        w("kielspalter", "Kielspalter", GearType.AXT, Realm.WRACK, Items.NETHERITE_AXE)
                .passive("Jeder vierte Hieb schlägt ein Leck: 4 s lang triffst du das Ziel 18 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> st.stack("pk_leck", v.getUUID()) > 0 ? 0.18 : 0).hit(h -> {
                    if (h.every("pk_lecke", 4, 20)) {
                        h.st().addStack("pk_leck", h.v().getUUID(), 1, 80, 0);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.8f);
                    }
                    if (h.st().stack("pk_leck", h.v().getUUID()) > 0) Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.ELECTRIC_SPARK, 6, 0.3, 0.1);
                }))
                .cast("Wrackabwurf", 20, "Ein Trümmerstück stürzt aus dem Orbit und glüht 5 s lang nach.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 22);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at.add(0, 14, 0), Blocks.NETHERITE_BLOCK, 1.7, 0.9, 1.7, 160));
                    ds.add(PrunkFx.block(c, at.add(0, 14, 0), Blocks.IRON_BLOCK, 0.9, 1.5, 1.2, 160));
                    ds.add(PrunkFx.block(c, at.add(0, 14, 0), Blocks.MAGMA_BLOCK, 1.2, 0.6, 1.2, 160));
                    PrunkFx.run(c, ds, 1, 115, i -> {
                        if (i <= 14) {
                            Vec3 q = at.add(0, 0.45 + (14 - i), 0);
                            for (int k = 0; k < ds.size(); k++) {
                                Deko.move(ds.get(k), q);
                                double[] s = k == 0 ? new double[]{1.7, 0.9, 1.7} : k == 1 ? new double[]{0.9, 1.5, 1.2} : new double[]{1.2, 0.6, 1.2};
                                PrunkFx.spin(ds.get(k), s[0], s[1], s[2], new Quaternionf().rotateXYZ(i * 0.35f + k, i * 0.22f, k * 0.6f));
                            }
                            c.l().sendParticles(ParticleTypes.FLAME, q.x, q.y + 1, q.z, 8, 0.4, 0.6, 0.4, 0.02);
                            Effects.ring(c.l(), at, 4.2, dust(0x9FD3FF, 1.2), 26);
                            if (i < 14) return true;
                            Moves.nova(c, at, 4.2, c.pow() * 1.15, 0.6, ParticleTypes.FLAME);
                            c.l().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 4, 1, 0.5, 1, 0);
                            Moves.sound(c.l(), at, SoundEvents.ANVIL_LAND, 1f, 0.5f);
                            Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.7f);
                            return true;
                        }
                        if (i % 10 != 4) return true;
                        Effects.ring(c.l(), at, 3.2, ParticleTypes.SMALL_FLAME, 18);
                        c.l().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 1.2, at.z, 2, 0.4, 0.2, 0.4, 0.01);
                        for (LivingEntity e : Moves.foes(c.p(), at, 3.2)) {
                            Moves.hit(c, e, c.pow() * 0.06);
                            e.igniteForSeconds(1);
                        }
                        return true;
                    }, null);
                    Moves.sound(c.l(), at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2f, 0.5f);
                    return true;
                }).flavor("Das Schiff brach nicht. Es wurde gebrochen.");
    }

    // ---------------------------------------------------------------- Ertrunkene Stadt

    private static void tide() {
        w("lockrachen", "Lockrachen", GearType.ARMBRUST, Realm.TIDE, Items.CROSSBOW)
                .passive("Je Gegner neben dem Ziel triffst du 4 % härter, höchstens 20 %.")
                .with(f -> f.bonus((p, st, v, r) -> r ? Math.min(0.20, 0.04 * Math.max(0, Moves.foes(p, v.position(), 4).size() - 1)) : 0))
                .cast("Köderlicht", 18, "Ein Licht lockt Gegner 2 s lang an. Dann schnappt etwas zu.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 20);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at.add(0, 1.5, 0), Blocks.SEA_LANTERN, 0.35, 0.35, 0.35, 70));
                    PrunkFx.run(c, ds, 1, 52, i -> {
                        Vec3 q = at.add(0, 1.5 + 0.2 * Math.sin(i * 0.25), 0);
                        if (i < 40) {
                            Deko.move(ds.getFirst(), q);
                            c.l().sendParticles(ParticleTypes.GLOW, q.x, q.y, q.z, 2, 0.25, 0.25, 0.25, 0.01);
                            if (i % 4 == 0) Effects.ring(c.l(), at, 7 - (i % 20) * 0.3, ParticleTypes.BUBBLE_POP, 26);
                            for (LivingEntity e : Moves.foes(c.p(), at, 7)) Moves.pull(e, at, 0.26, 0);
                            return true;
                        }
                        if (i == 40) jaws(c, at, ds);
                        double open = Math.max(0, 46 - i) / 6.0;
                        for (int k = 1; k < ds.size(); k++) {
                            boolean top = k % 2 == 1;
                            int tooth = (k - 1) / 2;
                            Vec3 base = tooth == 0 ? at : PrunkFx.around(at, (tooth - 1) * Math.PI / 3, 1.3, 0);
                            double y = top ? 1.7 + open * 2.6 - (tooth == 0 ? 0 : 0.7) : -open * 1.2 + (tooth == 0 ? 0 : 0.3);
                            Deko.move(ds.get(k), base.add(0, y, 0));
                        }
                        if (i == 46) {
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 3.4)) {
                                Moves.hit(c, e, c.pow() * 1.6);
                                Moves.slow(c, e, 40, 2);
                            }
                            Effects.burst(c.l(), at.add(0, 1, 0), ParticleTypes.SPLASH, 60, 1.2, 0.2);
                            Effects.burst(c.l(), at.add(0, 1, 0), ParticleTypes.DAMAGE_INDICATOR, 8, 0.8, 0.1);
                            Moves.sound(c.l(), at, SoundEvents.PHANTOM_BITE, 1.4f, 0.5f);
                        }
                        return true;
                    }, null);
                    Moves.sound(c.l(), at, SoundEvents.CONDUIT_AMBIENT_SHORT, 1.2f, 1.4f);
                    return true;
                }).flavor("Wer dem Licht folgt, sieht die Zähne zuletzt.");

        w("nesselstab", "Nesselstab", GearType.STAB, Realm.TIDE, Items.DIAMOND_SWORD).model("prismarine_shard")
                .passive("Jeder fünfte Hieb lässt eine Qualle aufsteigen, die den nächsten Gegner nesselt.")
                .with(f -> f.hit(h -> { if (h.every("pk_nessel", 5, 24)) jelly(h.c(), Moves.mid(h.v()).add(0, 1.4, 0), 100, 1, 0.4); }))
                .cast("Quallenreigen", 20, "Sechs Quallen steigen auf, treiben 8 s umher und nesseln, was sie streift.", (c, st) -> {
                    for (int k = 0; k < 6; k++) jelly(c, PrunkFx.around(pos(c), k * Math.PI / 3, 1.6, 1.4), 160, 3, 0.13);
                    Effects.burst(c.l(), pos(c).add(0, 1, 0), ParticleTypes.BUBBLE_POP, 40, 1, 0.05);
                    Moves.sound(c.l(), pos(c), SoundEvents.SQUID_SQUIRT, 1f, 1.5f);
                    return true;
                }).flavor("Sie singen. Man hört es nur mit der Haut.");
    }

    private static void jaws(Ctx c, Vec3 at, List<Display> ds) {
        for (int tooth = 0; tooth <= 6; tooth++) {
            Vec3 base = tooth == 0 ? at : PrunkFx.around(at, (tooth - 1) * Math.PI / 3, 1.3, 0);
            for (int top = 1; top >= 0; top--) {
                Vec3 q = base.add(0, top == 1 ? 4.5 : -1.2, 0);
                ds.add(tooth == 0 ? PrunkFx.block(c, q, Blocks.DARK_PRISMARINE, 3.2, 0.5, 3.2, 30) : PrunkFx.block(c, q, Blocks.QUARTZ_BLOCK, 0.28, 0.75, 0.28, 30));
            }
        }
    }

    /** Qualle: treibt auf den naechsten Gegner zu und nesselt ihn. */
    private static void jelly(Ctx c, Vec3 from, int life, int stings, double dmg) {
        List<Display> ds = new ArrayList<>();
        ds.add(PrunkFx.block(c, from, Blocks.STAINED_GLASS.pick(DyeColor.PINK), 0.55, 0.4, 0.55, life + 10));
        ds.add(PrunkFx.block(c, from, Blocks.SEA_LANTERN, 0.25, 0.25, 0.25, life + 10));
        Vec3[] at = {from};
        LivingEntity[] t = {null};
        int[] left = {stings}, rest = {0};
        PrunkFx.run(c, ds, 1, life, i -> {
            if (i % 5 == 0 || t[0] == null) t[0] = Moves.nearest(c.p(), at[0], 10, Set.of());
            Vec3 want = t[0] != null ? Moves.mid(t[0]).add(0, 0.4, 0) : pos(c).add(0, 2, 0);
            Vec3 d = want.subtract(at[0]);
            if (--rest[0] <= 0 && d.length() > 0.5) {
                Vec3 q = at[0].add(d.normalize().scale(0.24));
                if (!Moves.solid(c.l(), BlockPos.containing(q))) at[0] = q; else at[0] = at[0].add(0, 0.15, 0);
            }
            Vec3 show = at[0].add(0, 0.12 * Math.sin(i * 0.3), 0);
            Deko.move(ds.get(0), show);
            Deko.move(ds.get(1), show.add(0, 0.06, 0));
            double puff = 0.5 + 0.1 * Math.sin(i * 0.4);
            if (i % 2 == 0) PrunkFx.shape(ds.get(0), puff, 0.45, puff, new Quaternionf(), 2);
            c.l().sendParticles(ParticleTypes.BUBBLE_POP, show.x, show.y - 0.3, show.z, 1, 0.1, 0.2, 0.1, 0);
            if (t[0] == null || rest[0] > 0 || d.length() > 0.9 + t[0].getBbWidth() * 0.5) return true;
            Moves.hit(c, t[0], c.pow() * dmg);
            Moves.slow(c, t[0], 30, 1);
            Effects.burst(c.l(), Moves.mid(t[0]), ParticleTypes.ELECTRIC_SPARK, 8, 0.3, 0.1);
            Moves.sound(c.l(), at[0], SoundEvents.BEE_STING, 0.5f, 1.8f);
            rest[0] = 16;
            return --left[0] > 0;
        }, null);
    }

    // ---------------------------------------------------------------- Uhrwerkfestung

    private static void cog() {
        w("kolbengabel", "Kolbengabel", GearType.DREIZACK, Realm.COG, Items.TRIDENT)
                .passive("Jeder Treffer verkürzt die Abklingzeit der Fähigkeit um 0,3 s.")
                .with(f -> f.hit(h -> { if (h.st().ready("pk_kolben", 10)) Actives.shorten(h.p(), GearDb.item("kolbengabel"), 6); }))
                .cast("Presswerk", 18, "Zwei Walzen fahren vor dir zusammen und zermalmen alles dazwischen.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), mid = pos(c).add(f.scale(5));
                    List<Display> ds = new ArrayList<>();
                    Quaternionf q = PrunkFx.yaw(f);
                    for (int k = -1; k <= 1; k += 2) {
                        Display plate = PrunkFx.block(c, mid.add(side.scale(4.2 * k)), copper(), 0.6, 2.6, 8, 50);
                        PrunkFx.shape(plate, 0.6, 2.6, 8, q, 1);
                        ds.add(plate);
                        Display rod = PrunkFx.block(c, mid.add(side.scale(4.8 * k)).add(0, 1, 0), Blocks.IRON_BLOCK, 1.6, 0.5, 0.5, 50);
                        PrunkFx.shape(rod, 1.6, 0.5, 0.5, q, 1);
                        ds.add(rod);
                    }
                    PrunkFx.run(c, ds, 1, 30, i -> {
                        double off = i < 6 ? 4.2 : i < 16 ? 4.2 - (i - 5) * 0.37 : i < 22 ? 0.5 : 0.5 + (i - 21) * 0.4;
                        for (int k = 0; k < 2; k++) {
                            int sg = k == 0 ? -1 : 1;
                            Deko.move(ds.get(k * 2), mid.add(side.scale(off * sg)));
                            Deko.move(ds.get(k * 2 + 1), mid.add(side.scale((off + 1.1) * sg)).add(0, 1, 0));
                        }
                        if (i > 16) return true;
                        for (LivingEntity e : Moves.foes(c.p(), mid.add(0, 1, 0), 6.5)) {
                            Vec3 d = e.position().subtract(mid);
                            double along = d.dot(f), lat = d.dot(side);
                            if (Math.abs(along) > 4.4 || Math.abs(lat) > 4.6) continue;
                            if (i >= 6) Moves.pull(e, mid.add(f.scale(along)), 0.35, 0);
                            if (i != 16 || Math.abs(lat) > 2.6) continue;
                            Moves.hit(c, e, c.pow() * 1.7);
                            Moves.slow(c, e, 40, 3);
                            Effects.burst(c.l(), Moves.mid(e), ParticleTypes.CRIT, 16, 0.3, 0.3);
                        }
                        if (i == 16) {
                            Moves.sound(c.l(), mid, SoundEvents.ANVIL_LAND, 1f, 0.6f);
                            for (int k = -4; k <= 4; k++) Effects.burst(c.l(), mid.add(f.scale(k)).add(0, 1.2, 0), ParticleTypes.WAX_ON, 8, 0.4, 0.2);
                        } else if (i % 4 == 0) Moves.sound(c.l(), mid, SoundEvents.PISTON_EXTEND, 0.9f, 0.6f);
                        return true;
                    }, null);
                    return true;
                }).flavor("Drückt sich sehr klar aus.");

        w("unruhklinge", "Unruhklinge", GearType.SCHWERT, Realm.COG, Items.GOLDEN_SWORD)
                .passive("Jede Sekunde schlägt die Unruh. Hiebe genau im Schlag treffen 30 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> !r && st.on("pk_schlag") ? 0.30 : 0).slow((c, st) -> {
                    st.put("pk_tick", 1 - st.get("pk_tick"));
                    if (st.get("pk_tick") > 0) return;
                    st.hold("pk_schlag", 7);
                    if (Fx.now() - st.lastFight > 200) return;
                    Effects.ring(c.l(), pos(c).add(0, 0.1, 0), 0.8, ParticleTypes.WAX_ON, 8);
                    dev.awakened.server.core.Msg.privateSound(c.p(), SoundEvents.NOTE_BLOCK_HAT.value(), 0.6f, 1.6f);
                }))
                .cast("Aufziehsoldat", 24, "Ein Soldat aus Messing marschiert 6 s lang los und ficht für dich.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p());
                    Vec3[] at = {Moves.ground(c.l(), pos(c).add(f.scale(1.2)).add(0, 0.5, 0))}, face = {f};
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at[0], copper(), 0.55, 0.65, 0.35, 130));
                    ds.add(PrunkFx.block(c, at[0], Blocks.GOLD_BLOCK, 0.38, 0.38, 0.38, 130));
                    ds.add(PrunkFx.block(c, at[0], Blocks.IRON_BLOCK, 0.18, 0.6, 0.18, 130));
                    ds.add(PrunkFx.block(c, at[0], Blocks.IRON_BLOCK, 0.18, 0.6, 0.18, 130));
                    ds.add(PrunkFx.item(c, at[0], Items.GOLDEN_SWORD, 0.9, 130));
                    PrunkFx.run(c, ds, 1, 120, i -> {
                        LivingEntity t = Moves.nearest(c.p(), at[0], 14, Set.of());
                        if (t != null) {
                            Vec3 d = t.position().subtract(at[0]).multiply(1, 0, 1);
                            if (d.lengthSqr() > 1e-3) face[0] = d.normalize();
                            if (d.length() > 1.3 + t.getBbWidth() * 0.5) {
                                Vec3 q = Moves.ground(c.l(), at[0].add(face[0].scale(0.32)).add(0, 1.1, 0));
                                if (Math.abs(q.y - at[0].y) < 1.6) at[0] = q;
                            }
                        }
                        Quaternionf q = PrunkFx.yaw(face[0]);
                        Vec3 side = PrunkFx.side(face[0]);
                        double leg = t != null ? Math.sin(i * 0.7) * 0.18 : 0;
                        Deko.move(ds.get(0), at[0].add(0, 0.6, 0));
                        Deko.move(ds.get(1), at[0].add(0, 1.27, 0));
                        Deko.move(ds.get(2), at[0].add(side.scale(0.14)).add(face[0].scale(leg)));
                        Deko.move(ds.get(3), at[0].add(side.scale(-0.14)).add(face[0].scale(-leg)));
                        Deko.move(ds.get(4), at[0].add(side.scale(0.45)).add(face[0].scale(0.35)).add(0, 1, 0));
                        if (i % 3 == 0) {
                            PrunkFx.shape(ds.get(0), 0.55, 0.65, 0.35, q, 3);
                            PrunkFx.shape(ds.get(1), 0.38, 0.38, 0.38, q, 3);
                            Deko.turn(ds.get(4), new Quaternionf(q).rotateY(1.5708f).rotateZ((i % 10 < 4 ? -1.3f : 0f)), 0.9f);
                        }
                        if (i % 10 != 5) return true;
                        c.l().sendParticles(ParticleTypes.WAX_ON, at[0].x, at[0].y + 1.8, at[0].z, 2, 0.2, 0.1, 0.2, 0.02);
                        boolean any = false;
                        for (LivingEntity e : Moves.foes(c.p(), at[0].add(0, 0.9, 0), 2.1)) {
                            Moves.hit(c, e, c.pow() * 0.2);
                            any = true;
                        }
                        if (any) {
                            Vec3 s = at[0].add(face[0]).add(0, 1, 0);
                            c.l().sendParticles(ParticleTypes.SWEEP_ATTACK, s.x, s.y, s.z, 1, 0, 0, 0, 0);
                            Moves.sound(c.l(), s, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.4f);
                        } else Moves.sound(c.l(), at[0], SoundEvents.COPPER_GOLEM_SPIN, 0.5f, 1.4f);
                        return true;
                    }, () -> {
                        Effects.burst(c.l(), at[0].add(0, 0.9, 0), ParticleTypes.WAX_OFF, 24, 0.4, 0.2);
                        Moves.sound(c.l(), at[0], SoundEvents.COPPER_BREAK, 1f, 0.8f);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.COPPER_BULB_TURN_ON, 1f, 0.7f);
                    return true;
                }).flavor("Geht nie falsch, nur manchmal vor.");
    }

    // ---------------------------------------------------------------- Blutkathedrale

    private static void blood() {
        w("kanzeldorn", "Kanzeldorn", GearType.SPEER, Realm.BLOOD, Items.NETHERITE_SPEAR)
                .passive("Je mehr Leben dir fehlt, desto härter triffst du (bis 25 %).")
                .with(f -> f.bonus((p, st, v, r) -> 0.25 * (1 - Math.min(1, p.getHealth() / Math.max(1f, p.getMaxHealth())))))
                .cast("Dornenkathedrale", 20, "Blutrote Spitzen brechen in drei Kreisen aus dem Boden und bersten.", (c, st) -> {
                    Vec3 at = pos(c);
                    List<Display> ds = new ArrayList<>();
                    PrunkFx.run(c, ds, 1, 42, i -> {
                        if (i % 7 == 0 && i < 21) {
                            int k = i / 7, n = 6 + 3 * k;
                            double r = 2 + 1.8 * k;
                            for (int j = 0; j < n; j++) {
                                Vec3 q = Moves.ground(c.l(), PrunkFx.around(at, j * Math.PI * 2 / n + k * 0.3, r, 1));
                                Display d = PrunkFx.block(c, q.add(0, -0.1, 0), j % 2 == 0 ? Blocks.RED_NETHER_BRICKS : Blocks.REDSTONE_BLOCK, 0.4, 0.1, 0.4, 50);
                                ds.add(d);
                                Quaternionf tilt = PrunkFx.yaw(q.subtract(at)).rotateX(-0.18f);
                                double h = 1.7 + 0.5 * k + (j % 2) * 0.4;
                                Moves.later(c, 1, () -> PrunkFx.shape(d, 0.4, h, 0.4, tilt, 3));
                                c.l().sendParticles(dust(0xC2102E, 1.4), q.x, q.y + 0.6, q.z, 4, 0.2, 0.5, 0.2, 0);
                            }
                            for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), r + 1.2)) {
                                double d = e.position().subtract(at).horizontalDistance();
                                if (d < r - 1.0 || d > r + 1.0) continue;
                                Moves.hit(c, e, c.pow() * 0.8);
                                Moves.push(e, at, 0.1, 0.5);
                            }
                            Moves.sound(c.l(), at, SoundEvents.STONE_BREAK, 1.2f, 0.5f + 0.1f * k);
                        }
                        return true;
                    }, () -> {
                        for (Display d : ds) if (d != null) Effects.burst(c.l(), d.position().add(0, 1, 0), dust(0xC2102E, 1.5), 6, 0.4, 0);
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 6.8)) Moves.hit(c, e, c.pow() * 0.6);
                        Moves.sound(c.l(), at, SoundEvents.GLASS_BREAK, 1.2f, 0.5f);
                    });
                    return true;
                }).flavor("Von hier oben sah jede Sünde klein aus.");

        w("ablassarmbrust", "Ablassarmbrust", GearType.ARMBRUST, Realm.BLOOD, Items.CROSSBOW)
                .passive("Der erste Treffer nagelt jedes Ziel 1 s lang fest.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged()) return;
                    if (h.st().stack("pk_nagel", h.v().getUUID()) == 0) {
                        Moves.slow(h.c(), h.v(), 20, 6);
                        Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.DAMAGE_INDICATOR, 4, 0.2, 0.1);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.CHAIN_PLACE, 1f, 0.6f);
                    }
                    h.st().addStack("pk_nagel", h.v().getUUID(), 1, 600, 0);
                }))
                .cast("Fensterrose", 22, "Ein Rosenfenster dreht sich 5 s über der Stelle: Rot schadet, Gold heilt, Blau bremst.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 20), top = at.add(0, 4.6, 0);
                    int[] rgb = {0xE04050, 0xF0C040, 0x4080E0};
                    DyeColor[] col = {DyeColor.RED, DyeColor.YELLOW, DyeColor.BLUE};
                    List<Display> ds = new ArrayList<>();
                    for (int k = 0; k < 9; k++) ds.add(PrunkFx.block(c, top, Blocks.STAINED_GLASS.pick(col[k % 3]), 1.1, 0.1, 1.1, 110));
                    ds.add(PrunkFx.block(c, top, Blocks.GLOWSTONE, 0.9, 0.14, 0.9, 110));
                    PrunkFx.run(c, ds, 1, 100, i -> {
                        for (int k = 0; k < 9; k++) {
                            double a = i * 0.04 + k * Math.PI * 2 / 9;
                            Deko.move(ds.get(k), PrunkFx.around(top, a, 2.1, 0));
                            if (i % 4 == 0) PrunkFx.shape(ds.get(k), 1.1, 0.1, 1.1, new Quaternionf().rotateY((float) -a), 4);
                        }
                        if (i % 10 != 5) return true;
                        int k = i / 10 % 3;
                        for (int j = 0; j < 3; j++) {
                            Vec3 q = PrunkFx.around(top, i * 0.04 + (k + 3 * j) * Math.PI * 2 / 9, 2.1, 0);
                            Effects.line(c.l(), q, new Vec3(q.x, at.y, q.z), dust(rgb[k], 1.3), 0.4);
                        }
                        Effects.ring(c.l(), at, 3.6, dust(rgb[k], 1.2), 26);
                        Moves.sound(c.l(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.7f + 0.3f * k);
                        if (k == 1) {
                            for (ServerPlayer q : c.l().getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(at) < 25)) GearCombat.heal(q, 1.2);
                            return true;
                        }
                        for (LivingEntity e : Moves.foes(c.p(), at.add(0, 0.8, 0), 3.6)) {
                            Moves.hit(c, e, c.pow() * (k == 0 ? 0.36 : 0.12));
                            if (k == 2) Moves.slow(c, e, 40, 2);
                        }
                        return true;
                    }, () -> Effects.burst(c.l(), top, ParticleTypes.CRIT, 40, 1.4, 0.2));
                    Moves.sound(c.l(), at, SoundEvents.BELL_RESONATE, 1f, 1.3f);
                    return true;
                }).flavor("Drei Bolzen, dann ist dir vergeben.");
    }

    // ---------------------------------------------------------------- Titanengrab

    private static void tomb() {
        w("schakalgabel", "Schakalgabel", GearType.DREIZACK, Realm.TOMB, Items.TRIDENT)
                .passive("Hat das Ziel mehr Leben als du, triffst du es 12 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> v.getHealth() > p.getHealth() ? 0.12 : 0))
                .cast("Herzwaage", 20, "Wiegt ein Herz. Nach 2 s kippt die Waage: je mehr Leben das Ziel noch hat, desto schwerer der Schlag.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 18);
                    if (t == null) return Actives.noTarget(c.p());
                    Vec3 top = t.position().add(0, t.getBbHeight() + 1.2, 0);
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, top, Blocks.GOLD_BLOCK, 2.6, 0.14, 0.14, 60));
                    ds.add(PrunkFx.block(c, top, Blocks.GOLD_BLOCK, 0.16, 0.6, 0.16, 60));
                    ds.add(PrunkFx.block(c, top, Blocks.REDSTONE_BLOCK, 0.4, 0.4, 0.4, 60));
                    ds.add(PrunkFx.item(c, top, Items.FEATHER, 0.7, 60));
                    PrunkFx.run(c, ds, 1, 42, i -> {
                        if (!Moves.valid(c.p(), t)) return false;
                        Vec3 m = t.position().add(0, t.getBbHeight() + 1.2, 0);
                        double tilt = i < 30 ? Math.sin(i * 0.3) * 0.25 : 0.25 + (i - 30) * 0.05;
                        Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f);
                        Deko.move(ds.get(0), m.add(0, 0.6, 0));
                        PrunkFx.spin(ds.get(0), 2.6, 0.14, 0.14, PrunkFx.yaw(f).rotateZ((float) -tilt));
                        Deko.move(ds.get(1), m);
                        // Nach yaw liegt +x links von der Blickrichtung.
                        Deko.move(ds.get(2), m.add(side.scale(-1.2 * Math.cos(tilt))).add(0, 0.2 - 1.2 * Math.sin(tilt), 0));
                        Deko.move(ds.get(3), m.add(side.scale(1.2 * Math.cos(tilt))).add(0, 0.5 + 1.2 * Math.sin(tilt), 0));
                        if (i % 6 == 0) Moves.sound(c.l(), m, SoundEvents.WARDEN_HEARTBEAT, 1f, 1f + i * 0.02f);
                        Effects.burst(c.l(), m.add(0, 0.6, 0), dust(0xE8C36A, 0.9), 2, 0.7, 0);
                        return true;
                    }, () -> {
                        if (!Moves.valid(c.p(), t)) return;
                        double frac = Math.min(1, t.getHealth() / Math.max(1f, t.getMaxHealth()));
                        Vec3 at = t.position();
                        Moves.hit(c, t, c.pow() * (0.9 + 1.1 * frac));
                        for (LivingEntity e : Moves.foes(c.p(), at, 3)) if (e != t) Moves.hit(c, e, c.pow() * 0.5);
                        Effects.burst(c.l(), at.add(0, 1, 0), GearSets.block(Blocks.GOLD_BLOCK), 40, 0.8, 0.2);
                        Effects.ring(c.l(), at, 3, dust(0xE8C36A, 1.4), 26);
                        Moves.sound(c.l(), at, SoundEvents.ANVIL_LAND, 1f, 0.5f);
                    });
                    Moves.sound(c.l(), top, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 0.5f);
                    return true;
                }).flavor("Die Feder gewinnt immer.");

        w("saeulenstempel", "Säulenstempel", GearType.STREITKOLBEN, Realm.TOMB, Items.MACE)
                .passive("Wer dich deutlich überragt, nimmt 15 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v.getBbHeight() > 2.1 ? 0.15 : 0))
                .cast("Säulengang", 18, "Zwei Reihen Säulen schießen vor dir hoch und stürzen nacheinander um.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p()), side = PrunkFx.side(f), start = pos(c);
                    List<Display> ds = new ArrayList<>();
                    List<Vec3> row = new ArrayList<>();
                    Set<UUID> up = new HashSet<>(), down = new HashSet<>();
                    Quaternionf q = PrunkFx.yaw(f);
                    PrunkFx.run(c, ds, 1, 52, i -> {
                        if (i < 15 && i % 3 == 0) {
                            Vec3 m = Moves.ground(c.l(), start.add(f.scale(2 + i / 3 * 2)).add(0, 1.2, 0));
                            row.add(m);
                            for (int k = -1; k <= 1; k += 2) {
                                Display d = PrunkFx.block(c, m.add(side.scale(2.2 * k)), k < 0 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE, 0.8, 0.1, 0.8, 70);
                                ds.add(d);
                                Moves.later(c, 1, () -> PrunkFx.shape(d, 0.8, 3.4, 0.8, q, 4));
                            }
                            for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.8, 0), 2.8)) if (up.add(e.getUUID())) {
                                Moves.hit(c, e, c.pow() * 0.35);
                                Moves.slow(c, e, 30, 2);
                            }
                            c.l().sendParticles(GearSets.block(Blocks.SANDSTONE), m.x, m.y + 0.3, m.z, 20, 1.6, 0.2, 1.6, 0.1);
                            Moves.sound(c.l(), m, SoundEvents.STONE_PLACE, 1.2f, 0.5f);
                        }
                        int k = (i - 20) / 4;
                        if (i >= 20 && (i - 20) % 4 == 0 && k < row.size()) {
                            // nach innen kippen: um die Laengsachse des Gangs
                            PrunkFx.shape(ds.get(k * 2), 0.8, 3.4, 0.8, new Quaternionf(q).rotateZ(1.45f), 5);
                            PrunkFx.shape(ds.get(k * 2 + 1), 0.8, 3.4, 0.8, new Quaternionf(q).rotateZ(-1.45f), 5);
                            Vec3 m = row.get(k);
                            Moves.later(c, 5, () -> {
                                for (LivingEntity e : Moves.foes(c.p(), m.add(0, 0.8, 0), 2.4)) if (down.add(e.getUUID())) {
                                    Moves.hit(c, e, c.pow() * 1.25);
                                    Moves.slow(c, e, 40, 2);
                                }
                                c.l().sendParticles(GearSets.block(Blocks.SANDSTONE), m.x, m.y + 0.5, m.z, 30, 1.4, 0.3, 1.4, 0.15);
                                Moves.sound(c.l(), m, SoundEvents.MACE_SMASH_GROUND, 1f, 0.6f);
                            });
                        }
                        return true;
                    }, null);
                    return true;
                }).flavor("Hielt einmal einen Himmel aus Stein.");
    }

    // ---------------------------------------------------------------- Goblinhoehle

    private static final Item[] KRAM = {Items.BUCKET, Items.BONE, Items.LEATHER_BOOTS, Items.IRON_PICKAXE, Items.FLOWER_POT, Items.MINECART, Items.SPYGLASS, Items.GOAT_HORN, Items.ANVIL, Items.SKELETON_SKULL};

    private static void goblin() {
        w("kesseldeckel", "Kesseldeckel", GearType.SCHILD, Realm.GOBLIN, Items.SHIELD)
                .passive("Ein Block scheppert: Gegner in 3 Blöcken werden langsam und schwach.")
                .with(f -> f.block((c, st, att, t) -> {
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 3.2)) {
                        Moves.slow(c, e, 40, 1);
                        Moves.effect(c, e, MobEffects.WEAKNESS, 40, 0);
                    }
                    Effects.ring(c.l(), pos(c).add(0, 1, 0), 2.4, ParticleTypes.NOTE, 10);
                    Moves.sound(c.l(), pos(c), SoundEvents.BELL_BLOCK, 0.7f, 1.8f);
                }))
                .cast("Deckelwurf", 14, "Der Deckel prallt von Gegner zu Gegner, fünfmal, und kehrt zurück.", (c, st) -> {
                    LivingEntity first = Moves.aim(c.p(), 18);
                    if (first == null) first = PrunkFx.seenFirst(c.p(), 12);
                    if (first == null) return Actives.noTarget(c.p());
                    LivingEntity[] t = {first, null};
                    Vec3[] at = {hand(c)};
                    int[] hits = {0};
                    List<Display> ds = new ArrayList<>();
                    ds.add(PrunkFx.block(c, at[0], Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE, 1.1, 1.1, 1.1, 120));
                    PrunkFx.run(c, ds, 1, 110, i -> {
                        boolean home = t[0] == null;
                        if (!home && !Moves.foe(c.p(), t[0])) {
                            t[0] = Moves.nearest(c.p(), at[0], 8, t[1] == null ? Set.of() : Set.of(t[1]));
                            return true;
                        }
                        Vec3 want = (home ? pos(c).add(0, 1.1, 0) : Moves.mid(t[0])).subtract(at[0]);
                        boolean there = want.length() < 1.2;
                        at[0] = there ? at[0].add(want) : at[0].add(want.normalize().scale(1.0));
                        Deko.move(ds.getFirst(), at[0]);
                        PrunkFx.spin(ds.getFirst(), 1.1, 1.1, 1.1, new Quaternionf().rotateY(i * 0.9f).rotateX(0.25f));
                        c.l().sendParticles(ParticleTypes.CRIT, at[0].x, at[0].y, at[0].z, 1, 0.1, 0.1, 0.1, 0.02);
                        if (!there) return true;
                        if (home) return false;
                        LivingEntity v = t[0];
                        Moves.hit(c, v, c.pow() * (hits[0]++ == 0 ? 0.9 : 0.55));
                        Moves.push(v, pos(c), 0.35, 0.15);
                        Moves.sound(c.l(), at[0], SoundEvents.ANVIL_LAND, 0.5f, 1.4f + 0.1f * hits[0]);
                        Effects.burst(c.l(), at[0], ParticleTypes.WAX_OFF, 8, 0.2, 0.2);
                        t[1] = v;
                        t[0] = hits[0] >= 5 ? null : Moves.nearest(c.p(), at[0], 8, Set.of(v));
                        return true;
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.TRIDENT_THROW.value(), 1f, 0.7f);
                    return true;
                }).flavor("Der Eintopf darunter war ohnehin kalt.");

        w("krimskramstab", "Krimskramstab", GearType.STAB, Realm.GOBLIN, Items.GOLDEN_SWORD).model("bone")
                .passive("Siege füllen die Tasche (höchstens 8): je Stück 1,5 % mehr Schaden und mehr Wurfkram.")
                .with(f -> f.bonus((p, st, v, r) -> 0.015 * st.get("pk_kram")).kill((c, st, v, q) -> {
                    double n = st.add("pk_kram", 1, 8);
                    Moves.say(c.p(), "Kram x" + (int) n, ChatFormatting.GREEN);
                }))
                .cast("Krimskramslawine", 20, "Kippt die Tasche aus: Alles darin fliegt im Bogen ins Ziel.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 20);
                    int n = 7 + (int) st.get("pk_kram");
                    st.put("pk_kram", 0);
                    Moves.steps(c, 1, 2, n, i -> {
                        Vec3 to = at.add(PrunkFx.rnd(c) * 4.2, 0, PrunkFx.rnd(c) * 4.2);
                        Vec3 from = hand(c);
                        Item it = KRAM[(i + (int) (c.p().getRandom().nextInt(3))) % KRAM.length];
                        Display d = PrunkFx.item(c, from, it, 0.8, 40);
                        PrunkFx.lob(c, d, from, to.add(0, 0.3, 0), 16, 3.2, q -> {
                            for (LivingEntity e : Moves.foes(c.p(), q, 1.9)) {
                                Moves.hit(c, e, c.pow() * 0.26);
                                Moves.push(e, q, 0.15, 0.15);
                            }
                            Effects.burst(c.l(), q, ParticleTypes.POOF, 5, 0.2, 0.03);
                            Moves.sound(c.l(), q, i % 3 == 0 ? SoundEvents.ANVIL_LAND : i % 3 == 1 ? SoundEvents.GLASS_BREAK : SoundEvents.BONE_BLOCK_BREAK, 0.5f, 0.8f + 0.1f * (i % 5));
                        });
                        Moves.sound(c.l(), from, SoundEvents.TRIDENT_THROW.value(), 0.4f, 1.4f);
                        return true;
                    });
                    return true;
                }).flavor("Irgendwo da drin ist auch ein Zauber.");
    }
}
