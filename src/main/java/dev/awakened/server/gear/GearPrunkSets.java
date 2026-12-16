package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Prunksets: je Reich eines, mit sichtbarem Begleiter oder sichtbarer Wirkung. */
final class GearPrunkSets {
    private GearPrunkSets() {}

    static SetDef s(String id, String name, Realm r, Item[] base, int dye, ResourceKey<TrimMaterial> mat, ResourceKey<TrimPattern> pat,
                            String helm, String chest, String legs, String boots, String two, String four, String flavor) {
        SetDef s = GearDb.set(id, name, r, Rarity.LEGENDAER, base, dye, mat, pat, helm, chest, legs, boots, two, four, flavor);
        for (GearDef d : s.pieces) d.prunk();
        return s;
    }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }
    private static Vec3 pos(Ctx c) { return c.p().position(); }

    static void register() {
        letzteWache();
        riffjaeger();
        hauptwerk();
        prozession();
        sonnenbarke();
        zuendelmeister();
        nachtweberin();
        geisterhof();
        winterstille();
        fluegelkleid();
        aschenherold();
        dunkelstern();
    }

    // ---------------------------------------------------------------- Sternenwrack

    private static void letzteWache() {
        String id = "letzte_wache";
        SetDef s = s(id, "Letzte Wache", Realm.WRACK, GearDb.NETHERITE, -1, TrimMaterials.DIAMOND, TrimPatterns.SENTRY,
                "Wachvisier", "Wachpanzer", "Wachschienen", "Wachstiefel",
                "Eine Wachdrohne begleitet dich und feuert alle 2 s auf einen Gegner.",
                "Ein harter Treffer (15 % deines Lebens) weckt sie: 4 s Dauerfeuer, und du nimmst 15 % weniger Schaden (15 s).",
                "Abgelöst wurde hier nie jemand.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            Vec3 f = Actives.flat(x.p()), at = pos(x).add(PrunkFx.side(f).scale(0.9)).add(f.scale(-0.3)).add(0, 1.9 + 0.12 * Math.sin(n * 0.12), 0);
            boolean wild = t.on("ps_alarm");
            if (ds.size() < 2) {
                Deko.remove(ds);
                ds.add(PrunkFx.block(x, at, Blocks.IRON_BLOCK, 0.42, 0.2, 0.42, PrunkFx.MATE_LIFE));
                ds.add(PrunkFx.block(x, at, Blocks.SEA_LANTERN, 0.18, 0.18, 0.18, PrunkFx.MATE_LIFE));
            }
            Deko.move(ds.get(0), at);
            Deko.move(ds.get(1), at.add(f.scale(0.2)).add(0, 0.02, 0));
            if (n % 3 == 0) PrunkFx.shape(ds.get(0), 0.42, 0.2, 0.42, new Quaternionf().rotateY(n * (wild ? 0.4f : 0.08f)), 3);
            if (n % 10 == 0) x.l().sendParticles(wild ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.01);
            if (n % (wild ? 8 : 40) != 0) return;
            LivingEntity v = PrunkFx.seenFirst(x.p(), 12);
            if (v == null) return;
            Effects.line(x.l(), at, Moves.mid(v), wild ? dust(0xFF6A5A, 1) : dust(0x9FD3FF, 1), 0.3);
            Moves.hit(x, v, PrunkFx.power(x.p(), id) * (wild ? 0.2 : 0.28));
            Moves.sound(x.l(), at, SoundEvents.SHULKER_SHOOT, 0.5f, 1.8f);
        }));
        s.fx4.reduce((p, st) -> st.on("ps_alarm") ? 0.15 : 0).hurt((c, st, att, taken) -> {
            if (taken < c.p().getMaxHealth() * 0.15f || !st.ready("ps_alarm#", 300)) return;
            st.hold("ps_alarm", 80);
            Moves.say(c.p(), "Wachdrohne erwacht", ChatFormatting.AQUA);
            Effects.ring(c.l(), pos(c).add(0, 0.8, 0), 1.2, ParticleTypes.ELECTRIC_SPARK, 24);
            Moves.sound(c.l(), pos(c), SoundEvents.BEACON_POWER_SELECT, 0.9f, 1.8f);
        });
    }

    // ---------------------------------------------------------------- Ertrunkene Stadt

    private static void riffjaeger() {
        String id = "riffjaeger";
        SetDef s = s(id, "Riffjäger", Realm.TIDE, GearDb.DIAMOND, -1, TrimMaterials.LAPIS, TrimPatterns.TIDE,
                "Riffhaube", "Riffpanzer", "Riffschurz", "Riffläufer",
                "Ein Haischatten umkreist dich und beißt alle 3 s den nächsten Gegner.",
                "Nach vier Bissen bricht er hervor, reißt sein Opfer hoch und trifft alles daneben (10 s).",
                "Du siehst nur die Flosse. Das genügt.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, new PrunkFx.Mate() {
            LivingEntity prey;
            int lunge, leap;
            Vec3 at = pos(c);

            @Override public void tick(Ctx x, GearState t, List<Display> ds, int n) {
                if (ds.isEmpty()) ds.add(PrunkFx.block(x, pos(x), Blocks.DARK_PRISMARINE, 0.14, 0.6, 0.8, PrunkFx.MATE_LIFE));
                Vec3 want = PrunkFx.around(pos(x), n * 0.07, 2.4, 0.4), old = at;
                if (prey != null && !Moves.valid(x.p(), prey)) prey = null;
                if (prey != null && lunge > 0) want = prey.position().add(0, 0.4, 0);
                at = at.distanceToSqr(want) > 400 ? want : at.add(want.subtract(at).scale(0.25));
                Vec3 g = Moves.ground(x.l(), at.add(0, 0.4, 0)), d = at.subtract(old).multiply(1, 0, 1);
                Deko.move(ds.getFirst(), g.add(0, leap > 0 ? -1.2 : -0.08, 0));
                if (n % 2 == 0 && d.lengthSqr() > 1e-4) PrunkFx.shape(ds.getFirst(), 0.14, 0.6, 0.8, PrunkFx.yaw(d).rotateX(-0.35f), 2);
                if (n % 3 == 0) x.l().sendParticles(ParticleTypes.SPLASH, g.x, g.y + 0.1, g.z, 2, 0.15, 0.02, 0.15, 0.05);
                if (leap > 0) leap--;
                if (lunge > 0 && --lunge == 0 && prey != null) bite(x, t);
                if (lunge > 0 || leap > 0 || n % 60 != 30) return;
                prey = Moves.nearest(x.p(), pos(x), 8, java.util.Set.of());
                if (prey != null) lunge = 9;
            }

            private void bite(Ctx x, GearState t) {
                double pow = PrunkFx.power(x.p(), id);
                Vec3 p0 = prey.position();
                if (PrunkFx.worn(x.p(), id) >= 4 && t.add("ps_biss", 1, 4) >= 4 && t.ready("ps_sprung", 200)) {
                    t.put("ps_biss", 0);
                    leap = 24;
                    shark(x, p0, pow, prey);
                    return;
                }
                Moves.hit(x, prey, pow * 0.4);
                Effects.burst(x.l(), Moves.mid(prey), ParticleTypes.DAMAGE_INDICATOR, 3, 0.2, 0.1);
                Moves.sound(x.l(), p0, SoundEvents.DOLPHIN_ATTACK, 0.8f, 0.7f);
            }
        }));
    }

    private static void shark(Ctx c, Vec3 at, double pow, LivingEntity prey) {
        List<Display> ds = new ArrayList<>();
        ds.add(PrunkFx.block(c, at.add(0, -2, 0), Blocks.DARK_PRISMARINE, 0.9, 0.9, 2.4, 40));
        ds.add(PrunkFx.block(c, at.add(0, -2, 0), Blocks.QUARTZ_BLOCK, 0.7, 0.3, 1.8, 40));
        ds.add(PrunkFx.block(c, at.add(0, -2, 0), Blocks.DARK_PRISMARINE, 0.15, 0.8, 0.6, 40));
        Vec3 f = Actives.flat(c.p());
        Moves.sound(c.l(), at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4f, 0.5f);
        PrunkFx.run(c, ds, 1, 22, i -> {
            double y = -1.4 + 4.2 * Math.sin(Math.PI * Math.min(1, i / 20.0));
            Quaternionf q = PrunkFx.yaw(f).rotateX((float) (-1.2 + i * 0.12));
            Vec3 m = at.add(0, y, 0).add(f.scale((i - 10) * 0.12));
            for (Display d : ds) Deko.move(d, m);
            PrunkFx.spin(ds.get(0), 0.9, 0.9, 2.4, q);
            PrunkFx.spin(ds.get(1), 0.7, 1.0, 1.8, q);
            PrunkFx.spin(ds.get(2), 0.15, 1.9, 0.6, q);
            c.l().sendParticles(ParticleTypes.SPLASH, m.x, m.y, m.z, 8, 0.5, 0.5, 0.5, 0.1);
            if (i == 4) {
                Moves.hit(c, prey, pow * 0.6);
                Moves.push(prey, at, 0.05, 0.9);
                Moves.nova(c, at, 3.2, pow * 0.7, 0.3, ParticleTypes.SPLASH);
                Moves.sound(c.l(), at, SoundEvents.PHANTOM_BITE, 1.2f, 0.6f);
            }
            return true;
        }, null);
    }

    // ---------------------------------------------------------------- Uhrwerkfestung

    private static void hauptwerk() {
        String id = "hauptwerk";
        SetDef s = s(id, "Hauptwerk", Realm.COG, GearDb.GOLD, -1, TrimMaterials.REDSTONE, TrimPatterns.BOLT,
                "Werkkrone", "Werkkürass", "Werkschienen", "Werksohlen",
                "Nach jeder aktiven Fähigkeit deiner Waffe triffst du 6 s lang 15 % härter.",
                "Dabei springen drei Zahnräder an, kreisen 6 s lang und jagen zuletzt in Gegner (10 s).",
                "Ein Rad steht nie allein still.");
        s.fx2.bonus((p, st, v, r) -> st.on("ps_werk") ? 0.15 : 0).fast((c, st) -> {
            if (st.fireTick <= 0 || st.fireTick <= st.get("ps_feuer")) return;
            st.put("ps_feuer", st.fireTick);
            st.hold("ps_werk", 120);
            Effects.ring(c.l(), pos(c).add(0, 0.6, 0), 1, ParticleTypes.WAX_ON, 18);
            Moves.sound(c.l(), pos(c), SoundEvents.COPPER_BULB_TURN_ON, 0.8f, 1.2f);
            if (PrunkFx.worn(c.p(), id) < 4 || !st.ready("ps_raeder", 200)) return;
            gears(c);
        });
    }

    private static void gears(Ctx c) {
        List<Display> ds = new ArrayList<>();
        for (int k = 0; k < 3; k++) ds.add(PrunkFx.block(c, pos(c).add(0, 0.9, 0), Blocks.CUT_COPPER.asList().getFirst(), 0.9, 0.16, 0.9, 140));
        Moves.sound(c.l(), pos(c), SoundEvents.COPPER_GOLEM_SPIN, 1f, 0.8f);
        PrunkFx.run(c, ds, 1, 120, i -> {
            for (int k = 0; k < 3; k++) {
                Vec3 q = PrunkFx.around(pos(c), i * 0.16 + k * Math.PI * 2 / 3, 2.3, 0.8);
                Deko.move(ds.get(k), q);
                if (i % 2 == 0) PrunkFx.shape(ds.get(k), 0.9, 0.16, 0.9, new Quaternionf().rotateY(i * 0.35f), 2);
                if (i % 2 == 0) c.l().sendParticles(ParticleTypes.WAX_ON, q.x, q.y, q.z, 1, 0.3, 0.02, 0.3, 0.05);
            }
            if (i % 10 == 5) for (LivingEntity e : Moves.foes(c.p(), pos(c).add(0, 0.8, 0), 3)) Moves.hit(c, e, c.pow() * 0.08);
            return true;
        }, () -> {
            List<LivingEntity> ts = PrunkFx.seen(c.p(), 10);
            for (int k = 0; k < 3 && !ts.isEmpty(); k++) {
                Vec3 q = PrunkFx.around(pos(c), 120 * 0.16 + k * Math.PI * 2 / 3, 2.3, 0.8);
                PrunkFx.chase(c, PrunkFx.block(c, q, Blocks.CUT_COPPER.asList().getFirst(), 0.8, 0.16, 0.8, 50), q, ts.get(k % ts.size()), 0.9, 40, ParticleTypes.WAX_ON, e -> {
                    Moves.hit(c, e, c.pow() * 0.35);
                    Effects.burst(c.l(), Moves.mid(e), ParticleTypes.WAX_OFF, 10, 0.3, 0.2);
                    Moves.sound(c.l(), e.position(), SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
                });
            }
        });
    }

    // ---------------------------------------------------------------- Blutkathedrale

    private static void prozession() {
        String id = "prozession";
        SetDef s = s(id, "Prozession", Realm.BLOOD, GearDb.LEATHER, 0x3A0710, TrimMaterials.GOLD, TrimPatterns.VEX,
                "Büßerhaube", "Büßergewand", "Büßerrock", "Büßerschritt",
                "Besiegte Gegner entzünden Kerzen um dich (höchstens 6). Je Kerze triffst du 2 % härter.",
                "Unter 30 % Leben verlöschen alle Kerzen: jede heilt dich um 3 % und trifft die Gegner ringsum (45 s).",
                "Sie gehen im Kreis, bis einer fehlt.");
        BlockState candle = Blocks.DYED_CANDLE.pick(DyeColor.RED).defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, 3);
        s.fx2.bonus((p, st, v, r) -> 0.02 * st.get("ps_kerze")).kill((c, st, v, q) -> {
            double n = st.add("ps_kerze", 1, 6);
            st.hold("ps_kerzenzeit", 1200);
            Moves.say(c.p(), "Kerzen x" + (int) n, ChatFormatting.RED);
        }).slow((c, st) -> {
            // Eine Minute ohne Sieg: eine Kerze brennt herunter.
            if (st.get("ps_kerze") > 0 && st.free("ps_kerzenzeit")) {
                st.add("ps_kerze", -1, 6);
                st.hold("ps_kerzenzeit", 200);
            }
            PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                int want = (int) t.get("ps_kerze");
                PrunkFx.fit(ds, want, k -> PrunkFx.block(x, pos(x).add(0, 1, 0), candle, 0.8, 0.8, 0.8, PrunkFx.MATE_LIFE));
                for (int k = 0; k < ds.size(); k++) {
                    Vec3 q = PrunkFx.around(pos(x), n * 0.04 + k * Math.PI * 2 / ds.size(), 1.3, 1.1 + 0.15 * Math.sin(n * 0.1 + k));
                    Deko.move(ds.get(k), q);
                    if ((n + k * 3) % 10 == 0) x.l().sendParticles(ParticleTypes.SMALL_FLAME, q.x, q.y + 0.45, q.z, 1, 0.02, 0.02, 0.02, 0);
                }
            });
        });
        s.fx4.hurt((c, st, att, taken) -> {
            int n = (int) st.get("ps_kerze");
            if (n == 0 || !c.p().isAlive() || c.p().getHealth() > c.p().getMaxHealth() * 0.30f || !st.ready("ps_loeschen", 900)) return;
            st.put("ps_kerze", 0);
            c.p().heal(c.p().getMaxHealth() * 0.03f * n);
            Moves.sound(c.l(), pos(c), SoundEvents.CANDLE_EXTINGUISH, 1.4f, 0.6f);
            Moves.later(c, 1, () -> {
                Moves.nova(c, pos(c), 5, c.pow() * 0.22 * n, 0.5, dust(0xC2102E, 1.5));
                Effects.burst(c.l(), pos(c).add(0, 1, 0), ParticleTypes.SMOKE, 24, 0.8, 0.03);
                Moves.sound(c.l(), pos(c), SoundEvents.BELL_RESONATE, 1.2f, 0.6f);
            });
        });
    }

    // ---------------------------------------------------------------- Titanengrab

    /** Sonne und Mond wechseln alle 10 s, fuer alle gleich. */
    private static boolean sun() { return Fx.now() / 200 % 2 == 0; }

    private static void sonnenbarke() {
        String id = "sonnenbarke";
        SetDef s = s(id, "Sonnenbarke", Realm.TOMB, GearDb.GOLD, -1, TrimMaterials.LAPIS, TrimPatterns.DUNE,
                "Barkenkrone", "Barkenkragen", "Barkenschurz", "Barkensandalen",
                "Sonne und Mond ziehen im Wechsel über dich, je 10 s: die Sonne gibt 10 % mehr Schaden, der Mond nimmt dir 10 % ab.",
                "Jeder Sonnenaufgang im Kampf trifft und bremst ringsum, jeder Mondaufgang legt dir eine Schale um.",
                "Am Ufer der Nacht legt sie kurz an.");
        s.fx2.bonus((p, st, v, r) -> sun() ? 0.10 : 0).reduce((p, st) -> sun() ? 0 : 0.10)
                .slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                    boolean sun = sun();
                    double way = Fx.now() % 200 / 200.0 * Math.PI;
                    Vec3 side = PrunkFx.side(Actives.flat(x.p()));
                    Vec3 q = pos(x).add(side.scale(Math.cos(way) * 1.5)).add(0, 1.0 + Math.sin(way) * 1.7, 0);
                    if (ds.isEmpty() || t.get("ps_himmel") != (sun ? 1 : 2)) {
                        Deko.remove(ds);
                        ds.add(PrunkFx.block(x, q, sun ? Blocks.GLOWSTONE : Blocks.QUARTZ_BLOCK, 0.4, 0.4, 0.4, PrunkFx.MATE_LIFE));
                        if (t.get("ps_himmel") != (sun ? 1 : 2)) rise(x, t, sun, id);
                        t.put("ps_himmel", sun ? 1 : 2);
                    }
                    Deko.move(ds.getFirst(), q);
                    if (n % 2 == 0) PrunkFx.spin(ds.getFirst(), 0.4, 0.4, 0.4, new Quaternionf().rotateXYZ(n * 0.05f, n * 0.08f, 0.6f));
                    if (n % 4 == 0) x.l().sendParticles(sun ? dust(0xFFD86B, 0.8) : dust(0xBFD0FF, 0.8), q.x, q.y, q.z, 1, 0.12, 0.12, 0.12, 0);
                }));
    }

    private static void rise(Ctx c, GearState st, boolean sun, String id) {
        if (PrunkFx.worn(c.p(), id) < 4 || Fx.now() - st.lastFight > 200) return;
        double pow = PrunkFx.power(c.p(), id);
        if (sun) {
            Moves.nova(c, pos(c), 5, pow * 0.6, 0, dust(0xFFD86B, 1.4));
            for (LivingEntity e : Moves.foes(c.p(), pos(c), 5)) Moves.slow(c, e, 40, 1);
            Moves.sound(c.l(), pos(c), SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
        } else {
            Actives.shell(c.p(), 4 + pow * 0.2, 160);
            Effects.ring(c.l(), pos(c).add(0, 1, 0), 1.1, dust(0xBFD0FF, 1.3), 26);
            Moves.sound(c.l(), pos(c), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- Goblinhoehle

    private static void zuendelmeister() {
        String id = "zuendelmeister";
        SetDef s = s(id, "Zündelmeister", Realm.GOBLIN, GearDb.COPPER, -1, TrimMaterials.EMERALD, TrimPatterns.HOST,
                "Zündelkappe", "Zündelwams", "Zündelhose", "Zündelstiefel",
                "Jeder sechste Hieb wirft eine Bombe aufs Ziel. Sie verletzt nur Gegner.",
                "Jede dritte Bombe ist ein Prachtkracher: größer, und er zerfällt in fünf kleine.",
                "Neun Finger sind auch eine Meinung.");
        s.fx2.hit(h -> {
            if (!h.every("ps_bombe", 6, 40)) return;
            boolean big = h.lo().set(id) >= 4 && h.st().add("ps_bomben", 1, 9) >= 3;
            if (big) {
                h.st().put("ps_bomben", 0);
                Moves.say(h.p(), "Prachtkracher!", ChatFormatting.GOLD);
            }
            bomb(h.c(), pos(h.c()).add(0, 1.4, 0), h.v().position(), big ? 0.9 : 0.5, big ? 3.6 : 2.8, big ? 0.65 : 0.4, big);
        });
    }

    private static void bomb(Ctx c, Vec3 from, Vec3 to, double size, double r, double dmg, boolean big) {
        Display d = PrunkFx.block(c, from, Blocks.TNT, size, size, size, 40);
        Moves.sound(c.l(), from, SoundEvents.TNT_PRIMED, 0.6f, big ? 0.8f : 1.3f);
        PrunkFx.lob(c, d, from, to.add(0, 0.1, 0), big ? 18 : 14, 2, at -> {
            Moves.nova(c, at, r, c.pow() * dmg, big ? 0.5 : 0.25, ParticleTypes.FLAME);
            c.l().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, big ? 4 : 1, 0.6, 0.3, 0.6, 0);
            Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), big ? 0.9f : 0.5f, big ? 0.9f : 1.4f);
            if (!big) return;
            for (int k = 0; k < 5; k++) bomb(c, at.add(0, 0.4, 0), Moves.ground(c.l(), PrunkFx.around(at, k * Math.PI * 2 / 5, 2.8, 1)), 0.3, 1.9, 0.14, false);
        });
    }

    // ---------------------------------------------------------------- Spinnenhoehle

    private static void nachtweberin() {
        String id = "nachtweberin";
        SetDef s = s(id, "Nachtweberin", Realm.SPIDER, GearDb.NETHERITE, -1, TrimMaterials.AMETHYST, TrimPatterns.SPIRE,
                "Weberkrone", "Weberrücken", "Weberbeine", "Weberschritt",
                "Vier Spinnenbeine wachsen dir aus dem Rücken: alle 1,5 s sticht eines nach einem Gegner.",
                "Wirst du getroffen, stechen alle zugleich, stoßen Gegner fort und halten sie 1 s fest (8 s).",
                "Am Morgen fehlt immer ein Faden.");
        s.fx2.slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            if (ds.size() < 4) {
                Deko.remove(ds);
                for (int k = 0; k < 4; k++) ds.add(PrunkFx.block(x, pos(x).add(0, 1.1, 0), Blocks.CONCRETE.pick(DyeColor.BLACK), 0.1, 1.5, 0.1, PrunkFx.MATE_LIFE));
            }
            Vec3 f = Actives.flat(x.p()), side = PrunkFx.side(f), back = pos(x).add(0, 1.15, 0).add(f.scale(-0.3));
            boolean all = t.on("ps_stich");
            for (int k = 0; k < 4; k++) {
                int sg = k % 2 == 0 ? 1 : -1;
                Deko.move(ds.get(k), back.add(side.scale(0.15 * sg)).add(0, k < 2 ? 0.1 : -0.15, 0));
                if (n % 3 != 0) continue;
                // Nach yaw liegt +x links: rechte Beine kippen nach -x.
                float lean = (k < 2 ? 0.7f : 1.35f) * sg + (float) Math.sin(n * 0.08 + k) * 0.08f;
                boolean stab = all || t.on("ps_bein" + k);
                Quaternionf q = stab ? PrunkFx.yaw(f).rotateX(1.35f).rotateZ(0.25f * sg) : PrunkFx.yaw(f).rotateX(-0.25f).rotateZ(lean);
                PrunkFx.shape(ds.get(k), 0.1, stab ? 2.1 : 1.5, 0.1, q, 3);
            }
            if (n % 30 != 0) return;
            LivingEntity v = Moves.nearest(x.p(), pos(x), 4.5, java.util.Set.of());
            if (v == null) return;
            int k = n / 30 % 4;
            t.hold("ps_bein" + k, 8);
            Effects.line(x.l(), back, Moves.mid(v), dust(0x2A1638, 0.9), 0.4);
            Moves.hit(x, v, PrunkFx.power(x.p(), id) * 0.3);
            Moves.sound(x.l(), v.position(), SoundEvents.SPIDER_STEP, 0.8f, 0.7f);
        }));
        s.fx4.hurt((c, st, att, taken) -> {
            if (!st.ready("ps_stich#", 160)) return;
            st.hold("ps_stich", 10);
            Moves.later(c, 1, () -> {
                Moves.nova(c, pos(c), 4, c.pow() * 0.7, 0.7, dust(0x6A3A8A, 1.2));
                Moves.sound(c.l(), pos(c), SoundEvents.SPIDER_HURT, 1f, 0.6f);
            });
            Moves.later(c, 6, () -> { for (LivingEntity e : Moves.foes(c.p(), pos(c), 6)) Moves.slow(c, e, 20, 6); });
        });
    }

    // ---------------------------------------------------------------- Krypta

    private static void geisterhof() {
        String id = "geisterhof";
        SetDef s = s(id, "Geisterhof", Realm.CRYPT, GearDb.CHAIN, -1, TrimMaterials.DIAMOND, TrimPatterns.EYE,
                "Hofkrone", "Hofmantel", "Hofschleppe", "Hofschritt",
                "Besiegte Gegner erheben sich 8 s lang als Geist (höchstens 3) und jagen für dich.",
                "Je Geist nimmst du 4 % weniger Schaden. Verlöscht einer, heilt er dich ein wenig.",
                "Man verbeugt sich noch immer, nur tiefer.");
        s.fx2.kill((c, st, v, q) -> {
            if (st.get("ps_geist") >= 3 || !st.ready("ps_ruf", 5)) return;
            st.add("ps_geist", 1, 3);
            ghost(c, st, Moves.mid(v), id);
        });
        s.fx4.reduce((p, st) -> 0.04 * Math.min(3, st.get("ps_geist")));
    }

    private static void ghost(Ctx c, GearState st, Vec3 from, String id) {
        List<Display> ds = new ArrayList<>();
        ds.add(PrunkFx.item(c, from, Items.SKELETON_SKULL, 0.8, 180));
        Vec3[] at = {from};
        int[] rest = {0};
        // Auch bei Abbruch wieder abziehen: der Zaehler gehoert zu diesem Geist.
        dev.awakened.server.core.Tasks.later(165, () -> st.put("ps_geist", Math.max(0, st.get("ps_geist") - 1)));
        Moves.sound(c.l(), from, SoundEvents.SOUL_ESCAPE.value(), 1f, 1f);
        PrunkFx.run(c, ds, 1, 160, i -> {
            LivingEntity t = Moves.nearest(c.p(), at[0], 10, java.util.Set.of());
            Vec3 want = t != null ? Moves.mid(t).add(0, 0.3, 0) : pos(c).add(0, 1.8, 0);
            Vec3 d = want.subtract(at[0]);
            if (d.length() > 0.9) at[0] = at[0].add(d.normalize().scale(Math.min(0.35, d.length() * 0.2)));
            Deko.move(ds.getFirst(), at[0].add(0, 0.1 * Math.sin(i * 0.2), 0));
            if (i % 3 == 0) Deko.turn(ds.getFirst(), PrunkFx.yaw(d.lengthSqr() > 1e-3 ? d : new Vec3(0, 0, 1)), 0.8f);
            if (i % 2 == 0) c.l().sendParticles(i % 8 == 0 ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME, at[0].x, at[0].y - 0.3, at[0].z, 1, 0.1, 0.2, 0.1, 0.005);
            if (--rest[0] > 0 || t == null || d.length() > 1.5 + t.getBbWidth() * 0.5) return true;
            rest[0] = 15;
            Moves.hit(c, t, c.pow() * 0.13);
            Moves.sound(c.l(), at[0], SoundEvents.VEX_CHARGE, 0.4f, 0.8f);
            return true;
        }, () -> {
            Effects.burst(c.l(), at[0], ParticleTypes.SOUL, 10, 0.3, 0.04);
            if (PrunkFx.worn(c.p(), id) >= 4) GearCombat.heal(c.p(), 1.2);
        });
    }

    // ---------------------------------------------------------------- Eispalast

    private static void winterstille() {
        String id = "winterstille";
        SetDef s = s(id, "Winterstille", Realm.ICE, GearDb.DIAMOND, -1, TrimMaterials.QUARTZ, TrimPatterns.FLOW,
                "Stillhaube", "Stillmantel", "Stillrock", "Stilltritt",
                "Um dich fällt Schnee: Gegner in 4 Blöcken werden träge und nehmen 8 % mehr Schaden von dir.",
                "Im Kampf friert alle 3 s eine Eislanze über dir (höchstens 3). Dein nächster Treffer schickt alle los.",
                "So leise, dass man den Frost wachsen hört.");
        s.fx2.bonus((p, st, v, r) -> v.distanceToSqr(p) < 16 ? 0.08 : 0).slow((c, st) -> {
            c.l().sendParticles(ParticleTypes.SNOWFLAKE, pos(c).x, pos(c).y + 2.6, pos(c).z, 10, 1.8, 0.2, 1.8, 0.005);
            for (LivingEntity e : Moves.foes(c.p(), pos(c), 4)) Moves.slow(c, e, 20, 0);
            if (PrunkFx.worn(c.p(), id) < 4) st.put("ps_lanze", 0);
            PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
                int want = (int) t.get("ps_lanze");
                PrunkFx.fit(ds, want, k -> PrunkFx.block(x, pos(x).add(0, 2.4, 0), Blocks.BLUE_ICE, 0.16, 0.9, 0.16, PrunkFx.MATE_LIFE));
                Vec3 f = Actives.flat(x.p()), side = PrunkFx.side(f);
                for (int k = 0; k < ds.size(); k++) {
                    Deko.move(ds.get(k), pos(x).add(side.scale((k - 1) * 0.7)).add(f.scale(-0.3)).add(0, 2.2 + (k == 1 ? 0.3 : 0) + 0.06 * Math.sin(n * 0.1 + k), 0));
                    if (n % 4 == 0) PrunkFx.shape(ds.get(k), 0.16, 0.9, 0.16, PrunkFx.yaw(f).rotateX(0.5f).rotateZ((k - 1) * 0.3f), 4);
                }
            });
        });
        s.fx4.slow((c, st) -> {
            if (Fx.now() - st.lastFight > 200 || st.get("ps_lanze") >= 3 || !st.ready("ps_frieren", 60)) return;
            st.add("ps_lanze", 1, 3);
            Moves.sound(c.l(), pos(c), SoundEvents.GLASS_PLACE, 0.6f, 1.6f);
        }).hit(h -> {
            int n = (int) h.st().get("ps_lanze");
            if (n == 0 || !h.st().ready("ps_lanzen", 20)) return;
            h.st().put("ps_lanze", 0);
            Vec3 f = Actives.flat(h.p()), side = PrunkFx.side(f);
            for (int k = 0; k < n; k++) {
                Vec3 from = pos(h.c()).add(side.scale((k - 1) * 0.7)).add(0, 2.4, 0);
                Display d = PrunkFx.block(h.c(), from, Blocks.BLUE_ICE, 0.16, 0.9, 0.16, 50);
                PrunkFx.shape(d, 0.16, 0.9, 0.16, PrunkFx.yaw(f).rotateX(1.5f), 1);
                PrunkFx.chase(h.c(), d, from, h.v(), 1.0, 40, ParticleTypes.SNOWFLAKE, e -> {
                    Moves.hit(h.c(), e, h.pow() * 0.4);
                    Effects.burst(h.l(), Moves.mid(e), GearSets.block(Blocks.BLUE_ICE), 12, 0.3, 0.1);
                    Moves.sound(h.l(), e.position(), SoundEvents.GLASS_BREAK, 0.7f, 1.4f);
                });
            }
        });
    }

    // ---------------------------------------------------------------- Ameisennest

    private static void fluegelkleid() {
        String id = "fluegelkleid";
        SetDef s = s(id, "Flügelkleid", Realm.INSECT, GearDb.LEATHER, 0xC88A3A, TrimMaterials.RESIN, TrimPatterns.WILD,
                "Fühlerkrone", "Flügelkleid", "Flügelschurz", "Tarsenschuhe",
                "Schleiche in der Luft, und Flügel lassen dich schweben. In der Luft triffst du 15 % härter.",
                "Landest du nach 1 s Schweben, stiebt Flügelstaub auf: trifft, bremst und schiebt alles (8 s).",
                "Einen Tag im Jahr dürfen alle fliegen.");
        s.fx2.bonus((p, st, v, r) -> p.onGround() || p.isInWater() ? 0 : 0.15).slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            if (ds.size() < 2) {
                Deko.remove(ds);
                for (int k = 0; k < 2; k++) ds.add(PrunkFx.block(x, pos(x).add(0, 0.9, 0), Blocks.STAINED_GLASS.pick(DyeColor.ORANGE), 0.04, 1.2, 0.5, PrunkFx.MATE_LIFE));
            }
            Vec3 f = Actives.flat(x.p()), side = PrunkFx.side(f), back = pos(x).add(f.scale(-0.28)).add(0, 0.95, 0);
            boolean up = t.on("ps_schwebt");
            for (int k = 0; k < 2; k++) {
                int sg = k == 0 ? 1 : -1;
                Deko.move(ds.get(k), back.add(side.scale(0.12 * sg)));
                if (n % 2 != 0) continue;
                float flap = up ? 0.9f + 0.55f * (float) Math.sin(n * 1.2) : 0.35f + 0.06f * (float) Math.sin(n * 0.1);
                PrunkFx.shape(ds.get(k), 0.04, up ? 1.5 : 1.2, 0.5, PrunkFx.yaw(f).rotateX(-0.35f).rotateZ(flap * sg), 2);
            }
            if (up && n % 3 == 0) x.l().sendParticles(dust(0xFFD28A, 0.8), back.x, back.y, back.z, 2, 0.5, 0.4, 0.5, 0);
        })).fast((c, st) -> {
            ServerPlayer p = c.p();
            boolean air = !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying() && !p.onClimbable();
            if (air && p.isShiftKeyDown()) {
                if (!Moves.mobility(p)) {
                    if (st.ready("ps_fluegelmeldung", 100)) Moves.noMobility(p);
                    return;
                }
                p.fallDistance = 0;
                st.add("ps_schweb", 1, 400);
                st.hold("ps_schwebt", 3);
                if (st.ready("ps_wehen", 5)) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, true, false, true));
                if (st.ready("ps_surren", 20)) Moves.sound(c.l(), pos(c), SoundEvents.BEE_LOOP, 0.5f, 1.4f);
                return;
            }
            if (air) return;
            double was = st.get("ps_schweb");
            if (was == 0) return;
            st.put("ps_schweb", 0);
            if (was < 20 || !p.onGround() || PrunkFx.worn(p, id) < 4 || !st.ready("ps_staub", 160)) return;
            double pow = PrunkFx.power(p, id);
            Moves.nova(c, pos(c), 4.6, pow * 1.0, 0.6, dust(0xFFD28A, 1.5));
            Effects.burst(c.l(), pos(c).add(0, 0.6, 0), ParticleTypes.FALLING_NECTAR, 50, 2, 0.02);
            for (LivingEntity e : Moves.foes(p, pos(c), 4.6)) Moves.slow(c, e, 60, 1);
            Moves.sound(c.l(), pos(c), SoundEvents.PHANTOM_FLAP, 1.2f, 0.7f);
        });
    }

    // ---------------------------------------------------------------- Daemonenschloss

    private static void aschenherold() {
        String id = "aschenherold";
        SetDef s = s(id, "Aschenherold", Realm.INFERNO, GearDb.NETHERITE, -1, TrimMaterials.RESIN, TrimPatterns.SNOUT,
                "Heroldshörner", "Heroldspanzer", "Heroldsschürze", "Heroldshufe",
                "Wer dich trifft, fängt Feuer. Je brennendem Gegner in der Nähe nimmst du 3 % weniger Schaden (höchstens 12 %).",
                "Hiebe zünden manchmal (25 %). Zwischen Brennenden spannen sich Feuerbänder, die jede Sekunde alles auf ihnen treffen.",
                "Er kündigt nichts an. Er bestätigt nur.");
        s.fx2.hurt((c, st, att, taken) -> { if (Moves.valid(c.p(), att)) att.igniteForSeconds(4); })
                .reduce((p, st) -> Math.min(0.12, 0.03 * st.get("ps_brand")))
                .slow((c, st) -> {
                    int n = 0;
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 8)) if (e.isOnFire()) n++;
                    st.put("ps_brand", n);
                    PrunkFx.mate(c, st, id, (x, t, ds, k) -> {
                        // Schwebende Kohlen ueber den Schultern, je brennendem Gegner eine.
                        PrunkFx.fit(ds, (int) Math.min(4, t.get("ps_brand")), j -> PrunkFx.block(x, pos(x).add(0, 2, 0), Blocks.MAGMA_BLOCK, 0.22, 0.22, 0.22, PrunkFx.MATE_LIFE));
                        for (int j = 0; j < ds.size(); j++) {
                            Vec3 q = PrunkFx.around(pos(x), k * 0.09 + j * Math.PI * 2 / ds.size(), 0.8, 2.1);
                            Deko.move(ds.get(j), q);
                            if (k % 2 == 0) PrunkFx.spin(ds.get(j), 0.22, 0.22, 0.22, new Quaternionf().rotateXYZ(k * 0.1f, k * 0.13f, j));
                            if ((k + j) % 6 == 0) x.l().sendParticles(ParticleTypes.SMALL_FLAME, q.x, q.y + 0.1, q.z, 1, 0.05, 0.05, 0.05, 0.005);
                        }
                    });
                });
        s.fx4.hit(h -> { if (h.roll(0.25)) h.v().igniteForSeconds(4); }).slow((c, st) -> {
            if (st.get("ps_brand") < 2 || !st.ready("ps_band", 20)) return;
            List<LivingEntity> on = new ArrayList<>(Moves.foes(c.p(), pos(c), 9));
            on.removeIf(e -> !e.isOnFire());
            on.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(c.p())));
            if (on.size() > 4) on = new ArrayList<>(on.subList(0, 4));
            if (on.size() < 2) return;
            for (int k = 0; k < on.size(); k++) if (k > 0) {
                Vec3 a = Moves.mid(on.get(k - 1)), b = Moves.mid(on.get(k));
                Effects.line(c.l(), a, b, ParticleTypes.FLAME, 0.3);
            }
            for (LivingEntity e : Moves.foes(c.p(), pos(c), 10)) {
                boolean hit = false;
                for (int k = 1; k < on.size() && !hit; k++) hit = PrunkFx.toLine(e.position(), on.get(k - 1).position(), on.get(k).position()) < 1.2 + e.getBbWidth() * 0.5;
                if (!hit) continue;
                Moves.hit(c, e, c.pow() * 0.15);
                e.igniteForSeconds(2);
            }
            Moves.sound(c.l(), pos(c), SoundEvents.BLAZE_BURN, 0.8f, 0.8f);
        });
    }

    // ---------------------------------------------------------------- Die Leere

    private static void dunkelstern() {
        String id = "dunkelstern";
        SetDef s = s(id, "Dunkelstern", Realm.VOID, GearDb.NETHERITE, -1, TrimMaterials.AMETHYST, TrimPatterns.EYE,
                "Dunkelkrone", "Dunkelmantel", "Dunkelschurz", "Dunkelschritt",
                "Ein dunkler Stern folgt dir. Alle 8 s schluckt er einen Teil eines Treffers und wächst.",
                "Nach drei Schlucken wirft dein nächster Hieb ihn ins Ziel: er zieht alles heran und zerreißt es.",
                "Wer lange hinsieht, fehlt danach.");
        s.fx2.absorb((c, st, src, a) -> {
            if (a < 1 || !st.ready("ps_schluck", 160)) return a;
            double n = st.add("ps_stern", 1, 3);
            Effects.line(c.l(), pos(c).add(0, 1, 0), pos(c).add(0, 2.4, 0), ParticleTypes.REVERSE_PORTAL, 0.2);
            Moves.sound(c.l(), pos(c), SoundEvents.SHULKER_BULLET_HIT, 0.9f, 0.5f);
            if (n >= 3 && PrunkFx.worn(c.p(), id) >= 4) Moves.say(c.p(), "Dunkelstern satt", ChatFormatting.LIGHT_PURPLE);
            return (float) Math.max(0, a - (2 + c.pow() * 0.25));
        }).slow((c, st) -> PrunkFx.mate(c, st, id, (x, t, ds, n) -> {
            Vec3 f = Actives.flat(x.p()), at = pos(x).add(PrunkFx.side(f).scale(-0.8)).add(f.scale(-0.3)).add(0, 2.1 + 0.1 * Math.sin(n * 0.08), 0);
            if (t.on("ps_geworfen")) { Deko.remove(ds); return; }
            if (ds.isEmpty()) ds.add(PrunkFx.block(x, at, Blocks.CONCRETE.pick(DyeColor.BLACK), 0.28, 0.28, 0.28, PrunkFx.MATE_LIFE));
            double size = 0.28 + 0.12 * t.get("ps_stern");
            Deko.move(ds.getFirst(), at);
            if (n % 2 == 0) PrunkFx.spin(ds.getFirst(), size, size, size, new Quaternionf().rotateXYZ(n * 0.06f, n * 0.09f, n * 0.04f));
            if (n % 4 == 0) Effects.ring(x.l(), at.add(0, -0.2, 0), size * 0.9, dust(0x9B5CFF, 0.6), 4 + 2 * (int) t.get("ps_stern"));
        }));
        s.fx4.hit(h -> {
            if (h.st().get("ps_stern") < 3 || !h.st().ready("ps_wurf", 40)) return;
            h.st().put("ps_stern", 0);
            h.st().hold("ps_geworfen", 60);
            Vec3 from = pos(h.c()).add(0, 2.1, 0);
            Display d = PrunkFx.block(h.c(), from, Blocks.CONCRETE.pick(DyeColor.BLACK), 0.64, 0.64, 0.64, 60);
            PrunkFx.chase(h.c(), d, from, h.v(), 0.8, 50, ParticleTypes.REVERSE_PORTAL, e -> collapse(h.c(), Moves.mid(e)));
            Moves.sound(h.l(), from, SoundEvents.ENDER_EYE_LAUNCH, 1f, 0.5f);
        });
    }

    private static void collapse(Ctx c, Vec3 at) {
        List<Display> ds = new ArrayList<>();
        ds.add(PrunkFx.block(c, at, Blocks.CONCRETE.pick(DyeColor.BLACK), 0.6, 0.6, 0.6, 40));
        PrunkFx.run(c, ds, 1, 16, i -> {
            double s = i < 11 ? 0.6 + i * 0.1 : 1.6 - (i - 10) * 0.3;
            PrunkFx.spin(ds.getFirst(), s, s, s, new Quaternionf().rotateXYZ(i * 0.4f, i * 0.5f, 0));
            Effects.ring(c.l(), at.add(0, -0.2, 0), Math.max(0.4, 4.5 - i * 0.28), ParticleTypes.PORTAL, 24);
            for (LivingEntity e : Moves.foes(c.p(), at, 5)) Moves.pull(e, at, 0.35, 0.02);
            return true;
        }, () -> {
            Moves.nova(c, at.add(0, -0.8, 0), 4.5, c.pow() * 1.3, 0.6, ParticleTypes.REVERSE_PORTAL);
            Moves.sound(c.l(), at, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1f, 0.5f);
        });
    }
}
