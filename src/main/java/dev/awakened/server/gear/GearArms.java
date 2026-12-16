package dev.awakened.server.gear;

import dev.awakened.server.core.Msg;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Zweite Welle der Waffen: alte Reiche und einfache Teile. Wirkung steht gleich am Bauplan. */
final class GearArms {
    private GearArms() {}

    private static GearDef w(String id, String name, GearType t, Realm r, Rarity min, Item base) { return GearDb.reg(id, name, t, r, min, base); }

    private static ParticleOptions dust(int rgb, float s) { return Effects.dust(rgb, s); }

    private static Vec3 hand(Ctx c) { return Actives.hand(c.p()); }
    private static Vec3 look(Ctx c) { return c.p().getLookAngle().normalize(); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    /** Nur kurz betaeuben: Bosse werden nur leicht gebremst. */
    private static void stun(Ctx c, LivingEntity e, int ticks) { Moves.slow(c, e, ticks, 6); }

    static void register() {
        goblin();
        spider();
        crypt();
        ice();
        insect();
        inferno();
        leere();
        plain();
    }

    // ---------------------------------------------------------------- Goblinhoehle

    private static void goblin() {
        w("plunderklinge", "Plunderklinge", GearType.SCHWERT, Realm.GOBLIN, Rarity.UNGEWOEHNLICH, Items.GOLDEN_SWORD)
                .passive("Besiegte Gegner lassen manchmal Schmiedestaub fallen (5 %).")
                .with(f -> f.kill((c, st, v, q) -> {
                    if (WeaponFx.roll(c.p(), 0.05) && st.ready("plunder", 40)) v.spawnAtLocation(c.l(), Mat.SCHMIEDESTAUB.stack(1));
                }))
                .cast("Raffzug", 10, "Reißt Gegner ringsum heran und schlägt zu.", (c, st) -> {
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 6)) Moves.pull(e, pos(c), 1.0, 0.15);
                    Moves.later(c, 8, () -> {
                        Actives.swirl(c.l(), pos(c).add(0, 1, 0), 2.6, 0, ParticleTypes.SWEEP_ATTACK);
                        for (LivingEntity e : Moves.foes(c.p(), pos(c), 3.4)) Moves.hit(c, e, c.pow() * 0.8);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.CHAIN_PLACE, 1f, 1.2f);
                    return true;
                }).flavor("War einmal drei andere Schwerter.");
        w("knorrkeule", "Knorrkeule", GearType.STREITKOLBEN, Realm.GOBLIN, Rarity.GEWOEHNLICH, Items.MACE).model("mace")
                .passive("Treffer betäuben manchmal (12 %) für 1 s.")
                .with(f -> f.hit(h -> { if (h.roll(0.12) && h.st().ready("knorr", 40)) stun(h.c(), h.v(), 20); }))
                .cast("Donnerwumms", 12, "Ein Schlag auf den Boden, der alle kurz betäubt.", (c, st) -> {
                    Moves.nova(c, pos(c), 3.6, c.pow() * 0.8, 0.2, GearSets.block(Blocks.ROOTED_DIRT));
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 3.6)) stun(c, e, 25);
                    Moves.sound(c.l(), pos(c), SoundEvents.MACE_SMASH_GROUND, 1f, 0.8f);
                    return true;
                }).flavor("Diplomatie, im Ganzen.");
        w("steinschleuder", "Steinschleuder", GearType.BOGEN, Realm.GOBLIN, Rarity.UNGEWOEHNLICH, Items.BOW)
                .passive("Treffer stoßen das Ziel zurück.")
                .with(f -> f.hit(h -> { if (h.ranged()) Moves.push(h.v(), pos(h.c()), 0.7, 0.2); }))
                .cast("Steinhagel", 14, "Steine prasseln auf die Stelle, auf die du zielst.", (c, st) -> {
                    Actives.rain(c, Moves.aimPoint(c.p(), 24), 3.4, 8, 5, c.pow() * 0.35, GearSets.block(Blocks.COBBLESTONE), false);
                    return true;
                }).flavor("Munition liegt überall.");
        w("blasrohr", "Blasrohr", GearType.ARMBRUST, Realm.GOBLIN, Rarity.SELTEN, Items.CROSSBOW)
                .passive("Treffer vergiften manchmal (25 %).")
                .with(f -> f.hit(h -> { if (h.ranged() && h.roll(0.25)) Moves.effect(h.c(), h.v(), MobEffects.POISON, 80, 0); }))
                .cast("Giftwolke", 16, "Eine Wolke am Ziel: Gegner darin leiden 5 s lang.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 20);
                    Moves.zone(c, at, 3.2, 100, 10, dust(0x7FC04A, 1.4f), e -> {
                        Moves.hit(c, e, c.pow() * 0.14);
                        Moves.effect(c, e, MobEffects.WEAKNESS, 30, 0);
                    });
                    Moves.sound(c.l(), at, SoundEvents.FIRE_EXTINGUISH, 0.7f, 1.4f);
                    return true;
                }).flavor("Bitte nicht einatmen, nur ausatmen.");
    }

    // ---------------------------------------------------------------- Spinnenhoehle

    private static void spider() {
        w("seidenklinge", "Seidenklinge", GearType.SCHWERT, Realm.SPIDER, Rarity.SELTEN, Items.IRON_SWORD)
                .passive("Treffer wickeln ein: das Ziel wird langsamer.")
                .with(f -> f.hit(h -> Moves.slow(h.c(), h.v(), 40, 0)))
                .cast("Fadensprung", 10, "Zieh dich an einem Faden dorthin, wohin du schaust.", (c, st) -> {
                    Vec3 to = Moves.aimPoint(c.p(), 18);
                    Vec3 d = to.add(0, 1, 0).subtract(pos(c));
                    if (d.length() < 3) return Actives.noTarget(c.p());
                    Effects.line(c.l(), hand(c), to.add(0, 0.6, 0), ParticleTypes.ITEM_COBWEB, 0.3);
                    Moves.fling(c.p(), d.normalize().scale(Math.min(1.9, 0.5 + d.length() * 0.09)).add(0, 0.28, 0));
                    Moves.soft(c.p(), 40);
                    Moves.sound(c.l(), pos(c), SoundEvents.LEAD_TIED, 1f, 1.5f);
                    return true;
                }).move().flavor("Länger, als sie aussieht.");
        w("achtbeiner", "Achtbeiner", GearType.SPEER, Realm.SPIDER, Rarity.SELTEN, Items.STONE_SPEAR)
                .passive("Jeder vierte Hieb sticht zwei weitere Gegner daneben.")
                .with(f -> f.hit(h -> {
                    if (!h.every("acht", 4, 20)) return;
                    h.later(1, () -> Moves.chain(h.c(), h.v(), 2, 4, h.pow() * 0.35, dust(0xA45AC0, 1f), false));
                }))
                .cast("Acht Stiche", 11, "Acht schnelle Stiche in alles vor dir.", (c, st) -> {
                    Moves.steps(c, 1, 2, 8, i -> {
                        Vec3 f = look(c).yRot((float) Math.toRadians((i % 4 - 1.5) * 12));
                        Effects.line(c.l(), hand(c), hand(c).add(f.scale(4)), ParticleTypes.CRIT, 0.5);
                        for (LivingEntity e : Moves.cone(c.p(), 4.5, 0.75)) Moves.hit(c, e, c.pow() * 0.17);
                        Moves.sound(c.l(), pos(c), SoundEvents.SPIDER_STEP, 0.8f, 1.6f);
                        return true;
                    });
                    return true;
                }).flavor("Es zählt mit.");
        w("giftzahn", "Giftzahn", GearType.DOLCH, Realm.SPIDER, Rarity.UNGEWOEHNLICH, Items.STONE_SWORD)
                .passive("Hiebe träufeln Gift ein (höchstens 5), das nagt, solange es wirkt.")
                .with(f -> f.hit(h -> {
                    h.st().addStack("gift", h.v().getUUID(), 5, 100, 9);
                    if (!h.st().ready("giftnag:" + h.v().getUUID(), 100)) return;
                    Moves.steps(h.c(), 20, 20, 5, i -> {
                        int n = h.st().stack("gift", h.v().getUUID());
                        if (n <= 0 || !h.v().isAlive()) return false;
                        Effects.burst(h.l(), Moves.mid(h.v()), dust(0x6FBF3A, 0.9f), 4 + n, 0.3, 0);
                        Moves.hit(h.c(), h.v(), h.pow() * 0.05 * n);
                        return true;
                    });
                }))
                .cast("Aussaugen", 12, "Zieht das Gift aus dem Ziel: Schaden je Tropfen, du heilst ein wenig.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 6);
                    if (t == null) return Actives.noTarget(c.p());
                    int n = Math.max(1, st.stack("gift", t.getUUID()));
                    st.clearStack("gift", t.getUUID());
                    Effects.line(c.l(), Moves.mid(t), c.p().position().add(0, 1, 0), dust(0x6FBF3A, 1.2f), 0.25);
                    Moves.hit(c, t, c.pow() * 0.28 * n);
                    GearCombat.heal(c.p(), 0.5 * n);
                    Moves.sound(c.l(), t.position(), SoundEvents.SPIDER_HURT, 0.8f, 1.5f);
                    return true;
                }).flavor("Noch immer feucht.");
        w("kokonstab", "Kokonstab", GearType.STAB, Realm.SPIDER, Rarity.EPISCH, Items.IRON_SWORD).model("bamboo")
                .passive("Hiebe spinnen manchmal ein (10 %).")
                .with(f -> f.hit(h -> { if (h.roll(0.10)) Moves.slow(h.c(), h.v(), 30, 3); }))
                .cast("Kokon", 16, "Hüllt ein Ziel 2,5 s ein. Dann schlüpfen vier Spinnlinge und jagen.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 16);
                    if (t == null) return Actives.noTarget(c.p());
                    stun(c, t, 50);
                    Moves.steps(c, 1, 5, 10, i -> {
                        Effects.burst(c.l(), Moves.mid(t), ParticleTypes.ITEM_COBWEB, 10, 0.5, 0.01);
                        return t.isAlive();
                    });
                    Moves.later(c, 50, () -> {
                        Vec3 at = Moves.mid(t);
                        if (Moves.valid(c.p(), t)) Moves.hit(c, t, c.pow() * 0.6);
                        List<LivingEntity> all = Moves.foes(c.p(), at, 10);
                        for (int i = 0; i < 4 && !all.isEmpty(); i++) {
                            Moves.homing(c, at, new Vec3(Math.cos(i * 1.6), 0.4, Math.sin(i * 1.6)), all.get(i % all.size()), 0.6, 60, dust(0x3A2347, 1.1f), e -> Moves.hit(c, e, c.pow() * 0.35));
                        }
                        Moves.sound(c.l(), at, SoundEvents.SPIDER_AMBIENT, 1f, 1.6f);
                    });
                    return true;
                }).flavor("Bitte nicht schütteln.");
    }

    // ---------------------------------------------------------------- Krypta

    private static void crypt() {
        w("grabsense", "Grabsense", GearType.AXT, Realm.CRYPT, Rarity.EPISCH, Items.NETHERITE_AXE).model("netherite_hoe")
                .passive("Siege sammeln Seelen (höchstens 5, 12 s): je Seele 3 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> st.on("seelen") ? 0.03 * st.get("seele") : 0)
                        .kill((c, st, v, q) -> {
                            if (!st.on("seelen")) st.put("seele", 0);
                            st.hold("seelen", 240);
                            st.add("seele", 1, 5);
                            Effects.line(c.l(), Moves.mid(v), c.p().position().add(0, 1, 0), ParticleTypes.SOUL, 0.6);
                        }))
                .cast("Seelenernte", 14, "Ein weiter Bogen, stärker je gesammelter Seele.", (c, st) -> {
                    double n = st.on("seelen") ? st.get("seele") : 0;
                    Actives.swirl(c.l(), pos(c).add(0, 1, 0), 3.6, 0, ParticleTypes.SOUL_FIRE_FLAME);
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 4.8)) {
                        Moves.hit(c, e, c.pow() * (0.8 + 0.14 * n));
                        Moves.push(e, pos(c), 0.3, 0.15);
                    }
                    st.put("seele", 0);
                    Moves.sound(c.l(), pos(c), SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.6f);
                    return true;
                }).flavor("Sie mäht nur, was schon reif ist.");
        w("knochenbogen", "Knochenbogen", GearType.BOGEN, Realm.CRYPT, Rarity.SELTEN, Items.BOW)
                .passive("Treffer splittern manchmal (30 %) auf einen Gegner daneben.")
                .with(f -> f.hit(h -> { if (h.ranged() && h.roll(0.30)) h.later(1, () -> Moves.chain(h.c(), h.v(), 1, 5, h.pow() * 0.35, dust(0xEDE6D2, 1f), false)); }))
                .cast("Knochenwall", 18, "Am Ziel wächst eine Reihe Knochen: bremst und sticht 4 s lang.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 16);
                    Vec3 f = Actives.flat(c.p()), side = new Vec3(-f.z, 0, f.x);
                    Moves.steps(c, 1, 10, 8, i -> {
                        for (int k = -3; k <= 3; k++) {
                            Vec3 q = Moves.ground(c.l(), at.add(side.scale(k)).add(0, 1, 0));
                            c.l().sendParticles(GearSets.block(Blocks.BONE_BLOCK), q.x, q.y + 0.6, q.z, 6, 0.2, 0.5, 0.2, 0.02);
                        }
                        for (LivingEntity e : Moves.foes(c.p(), at, 4)) {
                            Vec3 d = e.position().subtract(at);
                            if (Math.abs(d.dot(f)) > 1.3) continue;
                            Moves.slow(c, e, 20, 3);
                            Moves.hit(c, e, c.pow() * 0.22);
                        }
                        return true;
                    });
                    Moves.sound(c.l(), at, SoundEvents.BONE_BLOCK_PLACE, 1.2f, 0.6f);
                    return true;
                }).flavor("Die Sehne ist von jemand anderem.");
        w("totenlicht", "Totenlicht", GearType.STAB, Realm.CRYPT, Rarity.SELTEN, Items.STONE_SWORD).model("soul_torch")
                .passive("Untote nehmen 15 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v.is(EntityTypeTags.UNDEAD) ? 0.15 : 0))
                .cast("Grablichter", 14, "Drei Lichter begleiten dich 10 s und treffen den nächsten Gegner.", (c, st) -> {
                    Moves.steps(c, 1, 5, 40, i -> {
                        for (int k = 0; k < 3; k++) {
                            double a = i * 0.4 + k * Math.PI * 2 / 3;
                            c.l().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos(c).x + Math.cos(a) * 1.3, pos(c).y + 1.9, pos(c).z + Math.sin(a) * 1.3, 2, 0.03, 0.03, 0.03, 0);
                        }
                        if (i % 8 != 4) return true;
                        LivingEntity t = Moves.nearest(c.p(), pos(c), 10, Set.of());
                        if (t != null && c.p().hasLineOfSight(t)) {
                            Effects.line(c.l(), pos(c).add(0, 1.9, 0), Moves.mid(t), ParticleTypes.SOUL, 0.5);
                            Moves.hit(c, t, c.pow() * 0.38);
                        }
                        return true;
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.SOUL_ESCAPE.value(), 1f, 1.4f);
                    return true;
                }).flavor("Brennt, solange sich jemand erinnert.");
        w("ahnenschild", "Ahnenschild", GearType.SCHILD, Realm.CRYPT, Rarity.SELTEN, Items.SHIELD)
                .passive("Geblockte Angreifer werden schwach.")
                .with(f -> f.block((c, st, att, t) -> Moves.effect(c, att, MobEffects.WEAKNESS, 60, 0)))
                .cast("Ahnenwacht", 20, "4 s lang stoßen die Ahnen jede Sekunde alles zurück.", (c, st) -> {
                    Moves.steps(c, 1, 20, 4, i -> {
                        Moves.nova(c, pos(c), 3.6, c.pow() * 0.3, 0.7, ParticleTypes.SCULK_SOUL);
                        Moves.sound(c.l(), pos(c), SoundEvents.BELL_BLOCK, 0.6f, 0.6f);
                        return true;
                    });
                    return true;
                }).flavor("Dahinter stehen mehr, als du siehst.");
    }

    // ---------------------------------------------------------------- Eispalast

    private static void ice() {
        w("gletscherzahn", "Gletscherzahn", GearType.SCHWERT, Realm.ICE, Rarity.EPISCH, Items.DIAMOND_SWORD)
                .passive("Gebremste Ziele nehmen 12 % mehr Schaden. Hiebe kühlen.")
                .with(f -> f.bonus((p, st, v, r) -> v.hasEffect(MobEffects.SLOWNESS) ? 0.12 : 0).hit(h -> Moves.slow(h.c(), h.v(), 30, 0)))
                .cast("Zapfenreihe", 12, "Eiszapfen brechen in einer Linie aus dem Boden.", (c, st) -> {
                    Moves.crawl(c, look(c), 12, 1.6, 1, GearSets.block(Blocks.BLUE_ICE), e -> {
                        Moves.hit(c, e, c.pow() * 1.1);
                        Moves.slow(c, e, 60, 2);
                        Moves.push(e, pos(c), 0.1, 0.5);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.GLASS_BREAK, 1f, 0.7f);
                    return true;
                }).flavor("Tausend Jahre Geduld, dann ein Biss.");
        w("reifdolch", "Reifdolch", GearType.DOLCH, Realm.ICE, Rarity.SELTEN, Items.IRON_SWORD)
                .passive("Treffer lähmen manchmal (15 %).")
                .with(f -> f.hit(h -> { if (h.roll(0.15)) Moves.slow(h.c(), h.v(), 40, 2); }))
                .cast("Spiegeleis", 14, "Weiche fünf Blöcke zurück. Wo du standst, zerspringt dein Spiegelbild.", (c, st) -> {
                    Vec3 old = pos(c), back = Actives.flat(c.p()).scale(-1);
                    boolean ok = false;
                    for (double d = 5; d >= 2 && !ok; d -= 1) {
                        Vec3 to = Moves.ground(c.l(), old.add(back.scale(d)).add(0, 0.5, 0));
                        ok = Moves.clear(c, to.add(0, 1, 0)) && Moves.blink(c, to, ParticleTypes.SNOWFLAKE);
                    }
                    Moves.later(c, 8, () -> {
                        Moves.nova(c, old, 3.4, c.pow() * 0.9, 0.3, ParticleTypes.SNOWFLAKE);
                        for (LivingEntity e : Moves.foes(c.p(), old, 3.4)) Moves.slow(c, e, 60, 2);
                        Moves.sound(c.l(), old, SoundEvents.GLASS_BREAK, 1f, 1.4f);
                    });
                    return true;
                }).move().flavor("Er beschlägt, wenn du lügst.");
        w("hagelarmbrust", "Hagelarmbrust", GearType.ARMBRUST, Realm.ICE, Rarity.EPISCH, Items.CROSSBOW)
                .passive("Jeder dritte Treffer zerspringt und trifft alles daneben.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.every("hagel", 3, 10)) return;
                    h.later(1, () -> Moves.nova(h.c(), h.v().position(), 2.8, h.pow() * 0.4, 0.2, ParticleTypes.SNOWFLAKE));
                }))
                .cast("Hagelschlag", 14, "Sieben Eiskörner fächern sich auf.", (c, st) -> {
                    for (int i = -3; i <= 3; i++) {
                        Moves.bolt(c, hand(c), look(c).yRot((float) Math.toRadians(i * 8)), 1.6, 18, 0.6, false, ParticleTypes.SNOWFLAKE, (e, at) -> {
                            Moves.hit(c, e, c.pow() * 0.5);
                            Moves.slow(c, e, 40, 1);
                        }, null);
                    }
                    Moves.sound(c.l(), pos(c), SoundEvents.SNOW_GOLEM_SHOOT, 1f, 0.7f);
                    return true;
                }).flavor("Lädt sich bei Wind.");
        w("nordlichtstab", "Nordlichtstab", GearType.STAB, Realm.ICE, Rarity.LEGENDAER, Items.DIAMOND_SWORD).model("amethyst_shard")
                .passive("Jeder vierte Hieb springt als Licht auf zwei Gegner über.")
                .with(f -> f.hit(h -> { if (h.every("nord", 4, 24)) h.later(1, () -> Moves.chain(h.c(), h.v(), 2, 6, h.pow() * 0.4, dust(0x70FFC0, 1.1f), false)); }))
                .cast("Nordlicht", 22, "6 s lang wogt Licht um dich: Gegner leiden, Freunde heilen langsam.", (c, st) -> {
                    Moves.steps(c, 1, 5, 24, i -> {
                        Vec3 at = pos(c);
                        for (int k = 0; k < 10; k++) {
                            double a = k * Math.PI / 5 + i * 0.1;
                            c.l().sendParticles(dust(k % 2 == 0 ? 0x70FFC0 : 0xB080FF, 1.4f), at.x + Math.cos(a) * 5, at.y + 2.2 + Math.sin(i * 0.5 + k), at.z + Math.sin(a) * 5, 2, 0.1, 0.5, 0.1, 0);
                        }
                        if (i % 2 == 0) for (LivingEntity e : Moves.foes(c.p(), at, 6)) {
                            Moves.hit(c, e, c.pow() * 0.16);
                            Moves.slow(c, e, 20, 0);
                        }
                        if (i % 4 == 0) for (ServerPlayer q : c.l().getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(at) < 36)) GearCombat.heal(q, 0.6);
                        return true;
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.6f);
                    return true;
                }).flavor("Ein Stück Himmel, das im Eis stecken blieb.");
    }

    // ---------------------------------------------------------------- Ameisennest

    private static void insect() {
        w("mandibel", "Mandibel", GearType.AXT, Realm.INSECT, Rarity.EPISCH, Items.IRON_AXE)
                .passive("Manche Hiebe (20 %) beißen ein zweites Mal nach.")
                .with(f -> f.hit(h -> { if (h.roll(0.20) && h.st().ready("biss", 10)) h.later(8, () -> {
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.DAMAGE_INDICATOR, 4, 0.2, 0.1);
                    Moves.hit(h.c(), h.v(), h.pow() * 0.35);
                }); }))
                .cast("Zangengriff", 14, "Zieht das Ziel heran und hält es 1,5 s fest.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 12);
                    if (t == null) return Actives.noTarget(c.p());
                    Effects.line(c.l(), hand(c), Moves.mid(t), dust(0x6B4A1E, 1.2f), 0.3);
                    Moves.hit(c, t, c.pow() * 1.0);
                    stun(c, t, 30);
                    Moves.steps(c, 1, 1, 8, i -> { if (Moves.valid(c.p(), t)) Moves.pull(t, pos(c), 0.7, i == 0 ? 0.2 : 0); return true; });
                    Moves.sound(c.l(), t.position(), SoundEvents.RAVAGER_ATTACK, 0.8f, 1.4f);
                    return true;
                }).flavor("Gehörte zu einem größeren Mund.");
        w("stachelspeer", "Stachelspeer", GearType.SPEER, Realm.INSECT, Rarity.SELTEN, Items.COPPER_SPEAR)
                .passive("Treffer bluten manchmal nach (20 %).")
                .with(f -> f.hit(h -> { if (h.roll(0.20)) WeaponFx.gnaw(h.c(), h.st(), h.v(), 4, h.pow() * 0.1, 0x8C5A1E); }))
                .cast("Stachelsalve", 12, "Drei Stacheln durchschlagen alles vor dir.", (c, st) -> {
                    for (int i = -1; i <= 1; i++) Moves.bolt(c, hand(c), look(c).yRot((float) Math.toRadians(i * 7)), 1.8, 16, 0.7, true, dust(0xC88A3A, 1.1f), (e, at) -> Moves.hit(c, e, c.pow() * 0.5), null);
                    Moves.sound(c.l(), pos(c), SoundEvents.BEE_STING, 1f, 0.7f);
                    return true;
                }).flavor("Summt vor dem Wurf.");
        w("schwarmwerfer", "Schwarmwerfer", GearType.ARMBRUST, Realm.INSECT, Rarity.LEGENDAER, Items.CROSSBOW)
                .passive("Treffer markieren: markierte Ziele nehmen 10 % mehr Schaden von dir (5 s).")
                .with(f -> f.bonus((p, st, v, r) -> st.stack("schwarm", v.getUUID()) > 0 ? 0.10 : 0).hit(h -> h.st().addStack("schwarm", h.v().getUUID(), 1, 100, 0)))
                .cast("Wanderschwarm", 18, "Acht Käfer suchen sich ihre Ziele, Markierte zuerst.", (c, st) -> {
                    List<LivingEntity> ts = Moves.foes(c.p(), pos(c), 18);
                    ts.removeIf(e -> !c.p().hasLineOfSight(e));
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    ts.sort((x, y) -> st.stack("schwarm", y.getUUID()) - st.stack("schwarm", x.getUUID()));
                    for (int i = 0; i < 8; i++) {
                        LivingEntity t = ts.get(i % Math.min(4, ts.size()));
                        Moves.homing(c, hand(c), look(c).yRot((i - 4) * 0.25f).add(0, 0.3, 0), t, 0.8, 60, dust(0x6B4A1E, 1.1f), e -> Moves.hit(c, e, c.pow() * 0.3));
                    }
                    Moves.sound(c.l(), pos(c), SoundEvents.BEE_LOOP_AGGRESSIVE, 1f, 1.2f);
                    return true;
                }).flavor("Nachladen muss man nie, füttern schon.");
        w("chitinwall", "Chitinwall", GearType.SCHILD, Realm.INSECT, Rarity.EPISCH, Items.SHIELD)
                .passive("Geblockte Angreifer stechen sich an den Borsten.")
                .with(f -> f.block((c, st, att, t) -> Moves.later(c, 1, () -> Moves.hit(c, att, c.pow() * 0.2)))
                        .reduce((p, st) -> st.on("einigeln") ? 0.15 : 0)
                        .hurt((c, st, att, t) -> { if (st.on("einigeln") && st.ready("borste", 8)) Moves.later(c, 1, () -> Moves.hit(c, att, c.pow() * 0.35)); }))
                .cast("Einigeln", 22, "4 s lang 15 % weniger Schaden, Angreifer verletzen sich.", (c, st) -> {
                    st.hold("einigeln", 80);
                    Moves.steps(c, 1, 10, 8, i -> { Effects.ring(c.l(), pos(c).add(0, 0.7, 0), 1.1, dust(0x6B4A1E, 1.4f), 18); return true; });
                    Moves.sound(c.l(), pos(c), SoundEvents.SHULKER_CLOSE, 1f, 0.8f);
                    return true;
                }).flavor("Außen hart, innen auch.");
    }

    // ---------------------------------------------------------------- Daemonenschloss

    private static void inferno() {
        w("schlackenhammer", "Schlackenhammer", GearType.STREITKOLBEN, Realm.INFERNO, Rarity.EPISCH, Items.MACE)
                .passive("Hiebe setzen in Brand. Brennende Ziele nehmen 10 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v.isOnFire() ? 0.10 : 0).hit(h -> h.v().igniteForSeconds(3)))
                .cast("Magmaquellen", 15, "Unter fünf Gegnern bricht nacheinander Magma auf.", (c, st) -> {
                    List<LivingEntity> ts = Moves.foes(c.p(), pos(c), 9);
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    Moves.steps(c, 1, 5, Math.min(5, ts.size()), i -> {
                        Vec3 at = ts.get(i).position();
                        c.l().sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.3, at.z, 14, 0.5, 0.2, 0.5, 0);
                        c.l().sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.8, at.z, 24, 0.4, 0.8, 0.4, 0.05);
                        for (LivingEntity e : Moves.foes(c.p(), at, 2.2)) {
                            Moves.hit(c, e, c.pow() * 0.6);
                            e.igniteForSeconds(3);
                            Moves.push(e, at, 0.1, 0.4);
                        }
                        Moves.sound(c.l(), at, SoundEvents.LAVA_EXTINGUISH, 0.7f, 0.7f);
                        return true;
                    });
                    return true;
                }).flavor("Der Amboss hat verloren.");
        w("aschensichel", "Aschensichel", GearType.SCHWERT, Realm.INFERNO, Rarity.LEGENDAER, Items.NETHERITE_SWORD)
                .passive("Besiegte Gegner zerfallen in Glut und verbrennen alles daneben.")
                .with(f -> f.kill((c, st, v, quiet) -> {
                    if (quiet || !st.ready("asche", 12)) return;
                    Vec3 at = v.position();
                    Moves.later(c, 1, () -> {
                        Moves.nova(c, at, 2.8, c.pow() * 0.45, 0.2, ParticleTypes.FLAME);
                        for (LivingEntity e : Moves.foes(c.p(), at, 2.8)) e.igniteForSeconds(3);
                    });
                }))
                .cast("Feuerkranz", 16, "4 s lang kreisen Flammen um dich.", (c, st) -> {
                    Moves.orbit(c, 80, 2.6, 4, ParticleTypes.FLAME, 10, e -> {
                        Moves.hit(c, e, c.pow() * 0.22);
                        e.igniteForSeconds(2);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.BLAZE_SHOOT, 1f, 0.8f);
                    return true;
                }).flavor("Erntet, was schon brennt.");
        w("brandbogen", "Brandbogen", GearType.BOGEN, Realm.INFERNO, Rarity.EPISCH, Items.BOW)
                .passive("Treffer setzen in Brand.")
                .with(f -> f.hit(h -> { if (h.ranged()) h.v().igniteForSeconds(4); }))
                .cast("Lohenvogel", 18, "Ein Vogel aus Feuer zieht durch alles und lässt eine Brandspur.", (c, st) -> {
                    List<Vec3> trail = new ArrayList<>();
                    Vec3 d = look(c);
                    Moves.bolt(c, hand(c), d, 0.8, 22, 1.4, true, ParticleTypes.FLAME, (e, at) -> {
                        Moves.hit(c, e, c.pow() * 1.1);
                        e.igniteForSeconds(4);
                    }, null);
                    Moves.steps(c, 2, 4, 24, i -> {
                        if (i < 7) trail.add(Moves.ground(c.l(), hand(c).add(d.scale(2 + i * 3))));
                        for (Vec3 t : trail) c.l().sendParticles(ParticleTypes.SMALL_FLAME, t.x, t.y + 0.2, t.z, 3, 0.6, 0.1, 0.6, 0.01);
                        if (i % 3 == 0) {
                            Set<UUID> done = new HashSet<>();
                            for (Vec3 t : trail) for (LivingEntity e : Moves.foes(c.p(), t, 1.3)) if (done.add(e.getUUID())) Moves.hit(c, e, c.pow() * 0.12);
                        }
                        return true;
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.ENDER_DRAGON_FLAP, 0.9f, 1.3f);
                    return true;
                }).flavor("Er singt erst im Flug.");
        w("kettenbrecher", "Kettenbrecher", GearType.AXT, Realm.INFERNO, Rarity.EPISCH, Items.DIAMOND_AXE)
                .passive("Gebremste Ziele brennen bei jedem Treffer.")
                .with(f -> f.hit(h -> { if (h.v().hasEffect(MobEffects.SLOWNESS)) h.v().igniteForSeconds(3); }))
                .cast("Glutketten", 16, "Kettet bis zu vier Gegner aneinander: 4 s lang leiden sie gemeinsam.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 14);
                    if (t == null) return Actives.noTarget(c.p());
                    List<LivingEntity> all = new ArrayList<>(List.of(t));
                    for (LivingEntity e : Moves.foes(c.p(), t.position(), 6)) if (e != t && all.size() < 4) all.add(e);
                    Moves.steps(c, 1, 5, 16, i -> {
                        for (int k = 1; k < all.size(); k++) if (all.get(k).isAlive() && all.get(k - 1).isAlive()) Effects.line(c.l(), Moves.mid(all.get(k - 1)), Moves.mid(all.get(k)), ParticleTypes.SMALL_FLAME, 0.5);
                        if (i % 4 == 0) for (LivingEntity e : all) {
                            Moves.hit(c, e, c.pow() * 0.3);
                            Moves.slow(c, e, 25, 1);
                        }
                        return true;
                    });
                    Moves.sound(c.l(), t.position(), SoundEvents.CHAIN_PLACE, 1.2f, 0.5f);
                    return true;
                }).flavor("Befreit hat sie noch niemanden.");
    }

    // ---------------------------------------------------------------- Die Leere

    private static void leere() {
        w("nullklinge", "Nullklinge", GearType.SCHWERT, Realm.VOID, Rarity.LEGENDAER, Items.NETHERITE_SWORD)
                .passive("Jeder sechste Hieb löscht ein Stück: zusätzlicher Schaden.")
                .with(f -> f.hit(h -> {
                    if (!h.every("null", 6, 30)) return;
                    h.later(1, () -> {
                        Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.REVERSE_PORTAL, 24, 0.3, 0.1);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.SHULKER_BULLET_HIT, 0.8f, 0.5f);
                        Moves.hit(h.c(), h.v(), h.pow() * 0.8);
                    });
                }))
                .cast("Riss", 14, "Ein Riss bleibt 3 s stehen. Wer hindurchgeht, wird zweimal getroffen.", (c, st) -> {
                    Vec3 a = pos(c).add(0, 1, 0), f = Actives.flat(c.p());
                    Moves.steps(c, 1, 2, 30, i -> {
                        for (int k = 1; k <= 8; k++) c.l().sendParticles(ParticleTypes.REVERSE_PORTAL, a.x + f.x * k, a.y, a.z + f.z * k, 2, 0.05, 0.4, 0.05, 0.02);
                        if (i != 1 && i != 22) return true;
                        Set<UUID> done = new HashSet<>();
                        for (int k = 1; k <= 8; k++) for (LivingEntity e : Moves.foes(c.p(), a.add(f.scale(k)), 1.3)) if (done.add(e.getUUID())) Moves.hit(c, e, c.pow() * 0.75);
                        return true;
                    });
                    Moves.sound(c.l(), a, SoundEvents.PORTAL_TRIGGER, 0.5f, 1.8f);
                    return true;
                }).flavor("Wiegt nichts, kostet alles.");
        w("ereignisstab", "Stab des letzten Ereignisses", GearType.STAB, Realm.VOID, Rarity.MYTHISCH, Items.NETHERITE_SWORD).model("end_rod")
                .passive("Hiebe ziehen Gegner zu deinem Ziel.")
                .with(f -> f.hit(h -> {
                    if (!h.st().ready("ereigniszug", 16)) return;
                    for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 4)) if (e != h.v()) Moves.pull(e, h.v().position(), 0.5, 0.05);
                }))
                .cast("Ereignishorizont", 28, "Ein schwarzes Loch zieht 4 s lang alles ein und stürzt dann zusammen.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 18).add(0, 1.4, 0);
                    Moves.steps(c, 1, 2, 40, i -> {
                        Effects.burst(c.l(), at, dust(0x000000, 3f), 8, 0.35, 0);
                        Effects.ring(c.l(), at, 1.2 + (i % 10) * 0.35, ParticleTypes.REVERSE_PORTAL, 20);
                        for (LivingEntity e : Moves.foes(c.p(), at, 6.5)) {
                            Moves.pull(e, at, 0.35, 0.02);
                            if (i % 5 == 0) Moves.hit(c, e, c.pow() * 0.14);
                        }
                        if (i == 39) {
                            Moves.nova(c, at.add(0, -1.2, 0), 5.5, c.pow() * 1.6, 0.9, ParticleTypes.REVERSE_PORTAL);
                            c.l().sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                            Moves.sound(c.l(), at, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.6f);
                        }
                        return true;
                    });
                    Moves.sound(c.l(), at, SoundEvents.PORTAL_AMBIENT, 1f, 0.5f);
                    return true;
                }).flavor("Danach kommt kein Danach.");
        w("schattenfaden", "Schattenfaden", GearType.DOLCH, Realm.VOID, Rarity.LEGENDAER, Items.NETHERITE_SWORD).model("iron_sword")
                .passive("Manche Hiebe (15 %) wirft dein Schatten eine Sekunde später noch einmal.")
                .with(f -> f.hit(h -> {
                    if (!h.roll(0.15) || !h.st().ready("schattenhieb", 16)) return;
                    double dmg = Math.min(h.taken() * 0.5, h.pow() * 1.2);
                    h.later(20, () -> {
                        Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.SQUID_INK, 8, 0.3, 0.02);
                        Moves.hit(h.c(), h.v(), dmg);
                    });
                }))
                .cast("Dreischritt", 16, "Triff bis zu drei Gegner nacheinander und kehre zurück.", (c, st) -> {
                    List<LivingEntity> ts = new ArrayList<>(Moves.foes(c.p(), pos(c), 9));
                    ts.removeIf(e -> !c.p().hasLineOfSight(e));
                    if (ts.isEmpty()) return Actives.noTarget(c.p());
                    Vec3 home = pos(c);
                    Moves.steps(c, 1, 6, Math.min(3, ts.size()) + 1, i -> {
                        if (i >= Math.min(3, ts.size())) { Moves.blink(c, home, ParticleTypes.SQUID_INK); return false; }
                        LivingEntity t = ts.get(i);
                        if (!Moves.valid(c.p(), t)) return true;
                        Vec3 d = home.subtract(t.position()).multiply(1, 0, 1);
                        Vec3 to = t.position().add((d.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : d.normalize()).scale(1.2 + t.getBbWidth() * 0.5));
                        Moves.blink(c, to, ParticleTypes.SQUID_INK);
                        Effects.burst(c.l(), Moves.mid(t), ParticleTypes.CRIT, 14, 0.3, 0.2);
                        Moves.sound(c.l(), to, SoundEvents.PLAYER_ATTACK_CRIT, 0.9f, 0.7f);
                        Moves.hit(c, t, c.pow() * 0.8);
                        return true;
                    });
                    return true;
                }).move().flavor("Näht zusammen, was nicht zusammengehört.");
        w("leerenbogen", "Leerenbogen", GearType.BOGEN, Realm.VOID, Rarity.LEGENDAER, Items.BOW)
                .passive("Je weiter das Ziel, desto härter der Treffer (bis 25 %).")
                .with(f -> f.bonus((p, st, v, r) -> r ? Math.min(0.25, Math.sqrt(p.distanceToSqr(v)) * 0.01) : 0))
                .cast("Kollaps", 18, "Markiert eine Stelle. Nach 1,5 s fällt sie in sich zusammen.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 28);
                    Moves.steps(c, 1, 3, 11, i -> {
                        Effects.ring(c.l(), at, 4.6 - i * 0.4, dust(0x9B5CFF, 1.4f), 30);
                        if (i < 10) return true;
                        for (LivingEntity e : Moves.foes(c.p(), at, 5)) Moves.pull(e, at, 0.9, 0.2);
                        Moves.nova(c, at, 4.6, c.pow() * 1.6, 0, ParticleTypes.REVERSE_PORTAL);
                        Moves.sound(c.l(), at, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1f, 0.6f);
                        return true;
                    });
                    Moves.sound(c.l(), at, SoundEvents.ENDER_EYE_LAUNCH, 1f, 0.5f);
                    return true;
                }).flavor("Der Pfeil ist die Lücke.");
    }

    // ---------------------------------------------------------------- Ohne Reich

    private static void plain() {
        w("erntesichel", "Erntesichel", GearType.SCHWERT, null, Rarity.GEWOEHNLICH, Items.IRON_SWORD).model("iron_hoe")
                .passive("Siege machen satt.")
                .with(f -> f.kill((c, st, v, q) -> { if (st.ready("satt", 40)) c.p().getFoodData().eat(1, 0.4f); }))
                .cast("Mahd", 8, "Ein weiter Schnitt nach vorn.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p());
                    for (int k = -3; k <= 3; k++) { Vec3 q = pos(c).add(0, 0.9, 0).add(f.yRot(k * 0.25f).scale(2.6)); c.l().sendParticles(ParticleTypes.SWEEP_ATTACK, q.x, q.y, q.z, 1, 0, 0, 0, 0); }
                    for (LivingEntity e : Moves.cone(c.p(), 4.4, 0.3)) Moves.hit(c, e, c.pow() * 0.8);
                    Moves.sound(c.l(), pos(c), SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.1f);
                    return true;
                }).flavor("Vom Feld ins Feld.");
        w("gesellenhammer", "Gesellenhammer", GearType.STREITKOLBEN, null, Rarity.UNGEWOEHNLICH, Items.MACE)
                .passive("Jeder dritte Hieb sprüht Funken.")
                .with(f -> f.hit(h -> { if (h.every("geselle", 3, 24)) h.later(1, () -> Moves.chain(h.c(), h.v(), 1, 4, h.pow() * 0.3, ParticleTypes.ELECTRIC_SPARK, true)); }))
                .cast("Funkenschlag", 10, "Ein Kegel aus Glut.", (c, st) -> {
                    for (int i = 1; i <= 4; i++) { Vec3 q = hand(c).add(look(c).scale(i)); c.l().sendParticles(ParticleTypes.LAVA, q.x, q.y, q.z, 4, 0.2 * i, 0.15, 0.2 * i, 0); }
                    for (LivingEntity e : Moves.cone(c.p(), 5, 0.6)) { Moves.hit(c, e, c.pow() * 0.8); e.igniteForSeconds(3); }
                    Moves.sound(c.l(), pos(c), SoundEvents.ANVIL_USE, 0.7f, 1.4f);
                    return true;
                }).flavor("Die Prüfung steht noch aus.");
        w("jagdspeer", "Jagdspeer", GearType.SPEER, null, Rarity.UNGEWOEHNLICH, Items.IRON_SPEAR)
                .passive("Unverletzte Ziele nehmen 10 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v.getHealth() >= v.getMaxHealth() - 0.01f ? 0.10 : 0))
                .cast("Hetze", 12, "4 s lang schnell, dein nächster Hieb trifft 50 % härter.", (c, st) -> {
                    GearSets.buff(c.p(), MobEffects.SPEED, 80, 1);
                    st.nextHitUntil = Fx.now() + 80;
                    st.nextHitBonus = 0.5;
                    Effects.burst(c.l(), pos(c).add(0, 0.5, 0), ParticleTypes.CLOUD, 10, 0.4, 0.03);
                    Moves.sound(c.l(), pos(c), SoundEvents.GOAT_PREPARE_RAM, 0.8f, 1.2f);
                    return true;
                }).flavor("Kennt jede Fährte im Umkreis.");
        w("zwillingsmesser", "Zwillingsmesser", GearType.DOLCH, null, Rarity.UNGEWOEHNLICH, Items.IRON_SWORD)
                .passive("Manche Hiebe (20 %) treffen gleich noch einmal.")
                .with(f -> f.hit(h -> { if (h.roll(0.20) && h.st().ready("zwilling", 10)) h.later(3, () -> Moves.hit(h.c(), h.v(), h.pow() * 0.3)); }))
                .cast("Klingentanz", 12, "Sechs schnelle Schnitte in alles um dich.", (c, st) -> {
                    Moves.steps(c, 1, 3, 6, i -> {
                        Actives.swirl(c.l(), pos(c).add(0, 0.8, 0), 2.2, i * 0.4, ParticleTypes.CRIT);
                        for (LivingEntity e : Moves.foes(c.p(), pos(c), 3)) Moves.hit(c, e, c.pow() * 0.2);
                        Moves.sound(c.l(), pos(c), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.5f);
                        return true;
                    });
                    return true;
                }).flavor("Eines lügt, eines nicht.");
        w("sturmstab", "Sturmstab", GearType.STAB, null, Rarity.SELTEN, Items.COPPER_SWORD).model("lightning_rod")
                .passive("Hiebe schlagen manchmal Funken (10 %) auf einen Gegner daneben.")
                .with(f -> f.hit(h -> { if (h.roll(0.10)) h.later(1, () -> Moves.chain(h.c(), h.v(), 1, 5, h.pow() * 0.35, ParticleTypes.ELECTRIC_SPARK, false)); }))
                .cast("Blitzfinger", 9, "Ein Blitz springt über vier Gegner.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 16);
                    if (t == null) return Actives.noTarget(c.p());
                    Effects.line(c.l(), hand(c), Moves.mid(t), ParticleTypes.ELECTRIC_SPARK, 0.25);
                    Moves.chain(c, t, 3, 6, c.pow() * 0.6, ParticleTypes.ELECTRIC_SPARK, true);
                    Moves.sound(c.l(), pos(c), SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.8f);
                    return true;
                }).flavor("Bei Gewitter bitte draußen lassen.");
        w("bollwerk", "Bollwerk", GearType.SCHILD, null, Rarity.SELTEN, Items.SHIELD)
                .passive("Geblockte Angreifer werden langsamer.")
                .with(f -> f.block((c, st, att, t) -> Moves.slow(c, att, 40, 1)).reduce((p, st) -> st.on("stand") ? 0.12 : 0))
                .cast("Standhalten", 20, "5 s lang 12 % weniger Schaden, Gegner ringsum werden träge.", (c, st) -> {
                    st.hold("stand", 100);
                    Moves.steps(c, 1, 10, 10, i -> {
                        Effects.ring(c.l(), pos(c).add(0, 0.2, 0), 3, dust(0x9AA0A8, 1.2f), 24);
                        for (LivingEntity e : Moves.foes(c.p(), pos(c), 3.5)) Moves.slow(c, e, 15, 1);
                        return true;
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.IRON_GOLEM_REPAIR, 1f, 0.7f);
                    return true;
                }).flavor("Weicht nicht. Auch nicht zum Essen.");
        w("wurfbeil", "Wurfbeil", GearType.AXT, null, Rarity.SELTEN, Items.IRON_AXE)
                .passive("Jeder dritte Hieb blutet nach.")
                .with(f -> f.hit(h -> { if (h.every("beil", 3, 20)) WeaponFx.gnaw(h.c(), h.st(), h.v(), 3, h.pow() * 0.12, 0xB00020); }))
                .cast("Beilwurf", 7, "Ein Beil aus Licht fliegt ins Ziel.", (c, st) -> {
                    Moves.bolt(c, hand(c), look(c), 1.5, 18, 0.8, false, ParticleTypes.CRIT, (e, at) -> {
                        Moves.hit(c, e, c.pow() * 0.95);
                        Moves.push(e, pos(c), 0.4, 0.15);
                    }, null);
                    Moves.sound(c.l(), pos(c), SoundEvents.TRIDENT_THROW.value(), 0.9f, 0.8f);
                    return true;
                }).flavor("Kommt zurück, wenn keiner hinsieht.");
        w("signalarmbrust", "Signalarmbrust", GearType.ARMBRUST, null, Rarity.UNGEWOEHNLICH, Items.CROSSBOW)
                .passive("Beleuchtete Ziele nehmen 12 % mehr Schaden von dir.")
                .with(f -> f.bonus((p, st, v, r) -> st.stack("leucht", v.getUUID()) > 0 ? 0.12 : 0))
                .cast("Leuchtbolzen", 14, "Beleuchtet 8 s lang alle Gegner an der Stelle und trifft sie leicht.", (c, st) -> {
                    Moves.bolt(c, hand(c), look(c), 2.0, 26, 0.7, false, ParticleTypes.END_ROD, (e, at) -> {}, at -> {
                        Effects.burst(c.l(), at, ParticleTypes.FIREWORK, 30, 0.6, 0.15);
                        Moves.sound(c.l(), at, SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 1.2f);
                        for (LivingEntity e : Moves.foes(c.p(), at, 6)) {
                            st.addStack("leucht", e.getUUID(), 1, 160, 0);
                            Moves.effect(c, e, MobEffects.GLOWING, 160, 0);
                            Moves.hit(c, e, c.pow() * 0.4);
                        }
                    });
                    return true;
                }).flavor("Für den Fall, dass jemand sucht.");
        w("fischerdreizack", "Fischerdreizack", GearType.DREIZACK, null, Rarity.SELTEN, Items.TRIDENT)
                .passive("Nasse Schultern, harte Hiebe: im Regen und Wasser 10 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> p.isInWaterOrRain() ? 0.10 : 0))
                .cast("Netzwurf", 14, "Ein Netz hält alle an der Stelle 2 s fest.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 14);
                    Moves.zone(c, at, 3, 40, 10, ParticleTypes.ITEM_COBWEB, e -> Moves.slow(c, e, 15, 5));
                    for (LivingEntity e : Moves.foes(c.p(), at, 3)) Moves.hit(c, e, c.pow() * 0.5);
                    Moves.sound(c.l(), at, SoundEvents.FISHING_BOBBER_SPLASH, 1f, 0.8f);
                    return true;
                }).flavor("Fängt auch Größeres.");
        w("wurzelhacke", "Wurzelhacke", GearType.WERKZEUG, null, Rarity.UNGEWOEHNLICH, Items.IRON_PICKAXE)
                .passive("Baut 20 % schneller ab.")
                .cast("Wurzelgriff", 14, "Wurzeln halten alles um dich 1,5 s fest.", (c, st) -> {
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 4)) { stun(c, e, 30); Moves.hit(c, e, c.pow() * 0.5); }
                    Effects.ring(c.l(), pos(c).add(0, 0.2, 0), 4, GearSets.block(Blocks.MANGROVE_ROOTS), 30);
                    Moves.sound(c.l(), pos(c), SoundEvents.ROOTED_DIRT_BREAK, 1f, 0.7f);
                    return true;
                }).flavor("Der Boden schuldet ihr etwas.");
        w("gauklerstab", "Gauklerstab", GearType.STAB, null, Rarity.EPISCH, Items.GOLDEN_SWORD).model("breeze_rod")
                .passive("Jeder Hieb tut etwas anderes: brennen, bremsen, schwächen.")
                .with(f -> f.hit(h -> {
                    switch (h.st().swings % 3) {
                        case 0 -> h.v().igniteForSeconds(2);
                        case 1 -> Moves.slow(h.c(), h.v(), 30, 0);
                        default -> Moves.effect(h.c(), h.v(), MobEffects.WEAKNESS, 40, 0);
                    }
                }))
                .cast("Verschwindetrick", 18, "Du verschwindest 3 s lang. Wo du standst, platzt Konfetti.", (c, st) -> {
                    Vec3 at = pos(c);
                    c.p().addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false, true));
                    Skills.clearAggro(c.p());
                    Moves.later(c, 10, () -> {
                        for (int rgb : new int[]{0xFF4060, 0x40A0FF, 0xFFD040, 0x60E070}) Effects.burst(c.l(), at.add(0, 1, 0), dust(rgb, 1.2f), 14, 1, 0);
                        Moves.nova(c, at, 4, c.pow() * 0.9, 0.4, ParticleTypes.FIREWORK);
                        Moves.sound(c.l(), at, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.2f);
                    });
                    return true;
                }).flavor("Und jetzt: nichts im Ärmel.");
        w("muenzwerfer", "Münzwerfer", GearType.BOGEN, null, Rarity.EPISCH, Items.BOW)
                .passive("Jeder Treffer wirft eine Münze: Kopf 30 % mehr, Zahl nichts.")
                .with(f -> f.bonus((p, st, v, r) -> r && p.getRandom().nextBoolean() ? 0.30 : 0))
                .cast("Alles oder nichts", 12, "Eine Münze entscheidet: gewaltiger Strahl oder ein müder Funke.", (c, st) -> {
                    boolean win = c.p().getRandom().nextFloat() < 0.6f;
                    Msg.actionbar(c.p(), Msg.t(win ? "Kopf!" : "Zahl.", win ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                    Moves.beam(c, hand(c), look(c), win ? 26 : 10, win ? 1.1 : 0.5, win ? dust(0xFFD040, 1.4f) : ParticleTypes.SMOKE, e -> Moves.hit(c, e, c.pow() * (win ? 1.5 : 0.35)));
                    Moves.sound(c.l(), pos(c), win ? SoundEvents.PLAYER_LEVELUP : SoundEvents.FIRE_EXTINGUISH, 0.8f, 1.2f);
                    return true;
                }).flavor("Die Bank hat ihn verboten.");
    }
}
