package dev.awakened.server.gear;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Zweite Welle der Ruestungssets: die alten Reiche und Sets fuer niedrige Raenge. */
final class GearSets {
    private GearSets() {}

    static ParticleOptions dust(int rgb, float s) { return Effects.dust(rgb, s); }

    static ParticleOptions block(net.minecraft.world.level.block.Block b) { return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState()); }

    static void buff(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
        p.addEffect(new MobEffectInstance(e, ticks, amp, true, false, true));
    }

    static void register() {
        rottenkoenig();
        netzweber();
        beinhaus();
        frostkrone();
        schwarmpanzer();
        glutherz();
        leerengang();
        pilgerkluft();
        kesselflicker();
        nachtfalter();
        fechterzunft();
        sturmrufer();
    }

    // ---------------------------------------------------------------- Alte Reiche

    private static void rottenkoenig() {
        SetDef s = GearDb.set("rottenkoenig", "Rottenkönig", Realm.GOBLIN, Rarity.UNGEWOEHNLICH, GearDb.LEATHER, 0x4F7A28, TrimMaterials.COPPER, TrimPatterns.SNOUT,
                "Rottenkappe", "Rottenwams", "Rottenhose", "Rottentreter",
                "Je Gegner in deiner Nähe (höchstens 6) triffst du 3 % härter.",
                "Jeder Sieg weckt Beutegier: 6 s lang 5 % mehr Schaden, höchstens fünffach, und schnellere Füße.",
                "Wer am lautesten schreit, trägt die Kappe.");
        s.fx2.bonus((p, st, v, r) -> 0.03 * st.get("rotte"))
                .slow((c, st) -> st.put("rotte", Math.min(6, Moves.foes(c.p(), c.p().position(), 8).size())));
        s.fx4.bonus((p, st, v, r) -> st.on("gier") ? 0.05 * st.get("gierstufe") : 0)
                .kill((c, st, v, q) -> {
                    if (!st.on("gier")) st.put("gierstufe", 0);
                    st.hold("gier", 120);
                    double n = st.add("gierstufe", 1, 5);
                    buff(c.p(), MobEffects.SPEED, 120, 0);
                    Moves.say(c.p(), "Beutegier x" + (int) n, ChatFormatting.GREEN);
                    Effects.burst(c.l(), c.p().position().add(0, 1, 0), dust(0x7FC04A, 1.1f), 10, 0.4, 0);
                });
    }

    private static void netzweber() {
        SetDef s = GearDb.set("netzweber", "Netzweber", Realm.SPIDER, Rarity.SELTEN, GearDb.LEATHER, 0x3A2347, TrimMaterials.AMETHYST, TrimPatterns.WILD,
                "Webhaube", "Webrock", "Webhose", "Webschuhe",
                "Treffer spinnen Fäden. Beim dritten Faden hängt das Ziel 1,5 s fest.",
                "Triffst du ein gefesseltes Ziel, reißt das Netz: alle mit Fäden in 6 Blöcken nehmen Schaden.",
                "Acht Hände hätten es schneller geschafft.");
        s.fx2.hit(h -> {
            int n = h.st().addStack("faden", h.v().getUUID(), 3, 120, 9);
            Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.ITEM_COBWEB, 4 + n * 2, 0.35, 0.02);
            if (n < 3 || !h.st().ready("netz:" + h.v().getUUID(), 100)) return;
            Moves.slow(h.c(), h.v(), 30, 5);
            h.st().hold("fest:" + h.v().getUUID(), 30);
            Moves.sound(h.l(), h.v().position(), SoundEvents.COBWEB_PLACE, 1f, 0.8f);
        });
        s.fx4.hit(h -> {
            String k = "fest:" + h.v().getUUID();
            if (!h.st().on(k) || !h.st().ready("reissen", 40)) return;
            double pow = h.pow();
            Vec3 at = h.v().position();
            h.later(1, () -> {
                for (LivingEntity e : Moves.foes(h.p(), at, 6)) {
                    if (h.st().stack("faden", e.getUUID()) <= 0) continue;
                    h.st().clearStack("faden", e.getUUID());
                    Effects.line(h.l(), at.add(0, 1, 0), Moves.mid(e), ParticleTypes.ITEM_COBWEB, 0.4);
                    Moves.hit(h.c(), e, pow * 0.7);
                }
                Moves.sound(h.l(), at, SoundEvents.LEAD_BREAK, 1f, 0.6f);
            });
        });
    }

    private static void beinhaus() {
        SetDef s = GearDb.set("beinhaus", "Beinhaus", Realm.CRYPT, Rarity.EPISCH, GearDb.CHAIN, -1, TrimMaterials.QUARTZ, TrimPatterns.RIB,
                "Beinhaube", "Beinpanzer", "Beinrock", "Beinschuhe",
                "Besiegte Gegner lassen Knochensplitter um dich kreisen (höchstens 5). Wirst du getroffen, fliegt einer zurück.",
                "Bei fünf Splittern zerbricht der Kranz beim nächsten Treffer: ein Teil wird gefressen, alle Splitter fliegen.",
                "Jeder Knochen hat einen Namen, keiner antwortet.");
        s.fx2.kill((c, st, v, q) -> {
            if (st.add("beine", 1, 5) >= 5) Moves.say(c.p(), "Knochenkranz voll", ChatFormatting.WHITE);
        }).slow((c, st) -> {
            int n = (int) st.get("beine");
            for (int i = 0; i < n; i++) {
                double a = Fx.now() * 0.12 + i * Math.PI * 2 / n;
                c.l().sendParticles(dust(0xEDE6D2, 1.2f), c.p().getX() + Math.cos(a) * 1.1, c.p().getY() + 1.2, c.p().getZ() + Math.sin(a) * 1.1, 2, 0.05, 0.05, 0.05, 0);
            }
        }).hurt((c, st, att, taken) -> {
            if (st.get("beine") <= 0 || st.get("beine") >= 5 || !st.ready("beinwurf", 15)) return;
            st.add("beine", -1, 5);
            shard(c, att, c.pow() * 0.4);
        });
        s.fx4.absorb((c, st, src, a) -> {
            if (st.get("beine") < 5 || a < 1 || !st.ready("kranz", 60)) return a;
            st.put("beine", 0);
            Effects.burst(c.l(), c.p().position().add(0, 1, 0), block(Blocks.BONE_BLOCK), 30, 0.6, 0.1);
            Moves.sound(c.l(), c.p().position(), SoundEvents.BONE_BLOCK_BREAK, 1f, 0.7f);
            int i = 0;
            for (LivingEntity e : Moves.foes(c.p(), c.p().position(), 10)) {
                if (i++ >= 5) break;
                Moves.later(c, 1 + i, () -> shard(c, e, c.pow() * 0.5));
            }
            return (float) Math.max(0, a - (3 + c.pow() * 0.35));
        });
    }

    private static void shard(Ctx c, LivingEntity e, double dmg) {
        if (!Moves.valid(c.p(), e)) return;
        Vec3 from = c.p().position().add(0, 1.3, 0);
        Moves.homing(c, from, new Vec3(0, 0.6, 0).add(Moves.mid(e).subtract(from).normalize()), e, 0.9, 40, dust(0xEDE6D2, 1f), t -> {
            Effects.burst(c.l(), Moves.mid(t), block(Blocks.BONE_BLOCK), 6, 0.2, 0.05);
            Moves.hit(c, t, dmg);
        });
    }

    private static void frostkrone() {
        SetDef s = GearDb.set("frostkrone", "Frostkrone", Realm.ICE, Rarity.EPISCH, GearDb.DIAMOND, -1, TrimMaterials.LAPIS, TrimPatterns.WARD,
                "Frostkrone", "Frostmantel", "Frostschienen", "Frostsohlen",
                "Treffer kühlen aus. Beim vierten Mal friert das Ziel 1,5 s ein.",
                "Wer ausgekühlt fällt, zerspringt in eine Eisnova, die andere auskühlt.",
                "Sie schmilzt nur für den Richtigen.");
        s.fx2.hit(h -> chill(h.c(), h.st(), h.v()));
        s.fx4.kill((c, st, v, quiet) -> {
            if (st.stack("kalt", v.getUUID()) <= 0 || quiet || !st.ready("eisnova", 20)) return;
            Vec3 at = v.position();
            Moves.later(c, 1, () -> {
                Moves.nova(c, at, 3.6, c.pow() * 0.6, 0.2, ParticleTypes.SNOWFLAKE);
                Moves.sound(c.l(), at, SoundEvents.GLASS_BREAK, 0.9f, 1.3f);
                for (LivingEntity e : Moves.foes(c.p(), at, 3.6)) chill(c, st, e);
            });
        });
    }

    private static void chill(Ctx c, GearState st, LivingEntity v) {
        int n = st.addStack("kalt", v.getUUID(), 4, 120, 9);
        Moves.slow(c, v, 30, 0);
        Effects.burst(c.l(), Moves.mid(v), ParticleTypes.SNOWFLAKE, 3 + n * 2, 0.35, 0.02);
        if (n < 4 || !st.ready("frier:" + v.getUUID(), 120)) return;
        Moves.slow(c, v, 30, 6);
        Effects.burst(c.l(), Moves.mid(v), block(Blocks.BLUE_ICE), 20, 0.4, 0.05);
        Moves.sound(c.l(), v.position(), SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.7f);
    }

    private static void schwarmpanzer() {
        SetDef s = GearDb.set("schwarmpanzer", "Schwarmpanzer", Realm.INSECT, Rarity.EPISCH, GearDb.LEATHER, 0x2E2413, TrimMaterials.RESIN, TrimPatterns.HOST,
                "Fühlerhaube", "Chitinbrust", "Chitinbeine", "Krabbler",
                "Alle 4 s schlüpft ein Käfer (höchstens 4). Dein Hieb schickt einen los.",
                "Unter der Hälfte deines Lebens schlüpfen sie doppelt so schnell, und jeder Biss heilt dich ein wenig.",
                "Man gewöhnt sich an das Krabbeln.");
        s.fx2.slow((c, st) -> {
            boolean low = Loadout.of(c.p()).set("schwarmpanzer") >= 4 && c.p().getHealth() < c.p().getMaxHealth() * 0.5f;
            if (st.ready("schlupf", low ? 40 : 80)) st.add("kaefer", 1, 4);
            int n = (int) st.get("kaefer");
            for (int i = 0; i < n; i++) c.l().sendParticles(dust(0x6B4A1E, 0.9f), c.p().getX() + Math.cos(Fx.now() * 0.3 + i * 1.6) * 0.8, c.p().getY() + 0.6 + i * 0.3, c.p().getZ() + Math.sin(Fx.now() * 0.3 + i * 1.6) * 0.8, 1, 0, 0, 0, 0);
        }).hit(h -> {
            if (h.st().get("kaefer") <= 0 || !h.st().ready("schwaerm", 8)) return;
            h.st().add("kaefer", -1, 4);
            boolean heal = h.lo().set("schwarmpanzer") >= 4;
            Moves.homing(h.c(), h.p().position().add(0, 1.2, 0), h.p().getLookAngle(), h.v(), 0.8, 40, dust(0x6B4A1E, 1f), t -> {
                Moves.hit(h.c(), t, h.pow() * 0.35);
                if (heal) GearCombat.heal(h.p(), 0.4);
            });
        });
    }

    private static void glutherz() {
        SetDef s = GearDb.set("glutherz", "Glutherz", Realm.INFERNO, Rarity.EPISCH, GearDb.NETHERITE, -1, TrimMaterials.REDSTONE, TrimPatterns.SPIRE,
                "Glutvisier", "Glutpanzer", "Glutschienen", "Glutstiefel",
                "Hiebe setzen oft in Brand (30 %). Brennende Ziele nehmen 10 % mehr Schaden.",
                "Hiebe heizen dich auf. Bei voller Hitze strahlst du 5 s lang Feuerwellen aus (15 s).",
                "Nie am Ofen, immer der Ofen.");
        s.fx2.bonus((p, st, v, r) -> v.isOnFire() ? 0.10 : 0)
                .hit(h -> { if (h.roll(0.30)) h.v().igniteForSeconds(3); });
        s.fx4.hit(h -> {
            if (h.st().on("hitzepause")) return;
            double n = h.st().add("hitze", 8 * h.tempo(), 100);
            if (n < 100) return;
            h.st().put("hitze", 0);
            h.st().hold("hitzepause", 300);
            Moves.say(h.p(), "Überhitzt!", ChatFormatting.RED);
            Moves.sound(h.l(), h.p().position(), SoundEvents.BLAZE_SHOOT, 1.2f, 0.5f);
            Moves.steps(h.c(), 1, 20, 5, i -> {
                Moves.nova(h.c(), h.p().position(), 4, h.pow() * 0.3, 0.15, ParticleTypes.FLAME);
                for (LivingEntity e : Moves.foes(h.p(), h.p().position(), 4)) e.igniteForSeconds(2);
                return true;
            });
        });
    }

    private static void leerengang() {
        SetDef s = GearDb.set("leerengang", "Leerengang", Realm.VOID, Rarity.LEGENDAER, GearDb.LEATHER, 0x2A1440, TrimMaterials.AMETHYST, TrimPatterns.EYE,
                "Blick der Leere", "Saum der Leere", "Schritt der Leere", "Grund der Leere",
                "Jeder fünfte Hieb reißt einen Spalt auf, der das Ziel nach 1 s trifft und Gegner heranzieht.",
                "Schleiche in der Luft: ein Schritt durch die Leere nach vorn (8 s).",
                "Dahinter ist nichts. Davor auch nicht.");
        s.fx2.hit(h -> {
            if (!h.every("spalt", 5, 30)) return;
            Vec3 at = Moves.mid(h.v());
            Moves.steps(h.c(), 1, 2, 10, i -> { Effects.ring(h.l(), at, 1.2 - i * 0.1, ParticleTypes.REVERSE_PORTAL, 12); return true; });
            h.later(20, () -> {
                for (LivingEntity e : Moves.foes(h.p(), at, 4)) Moves.pull(e, at, 0.8, 0.1);
                Moves.hit(h.c(), h.v(), h.pow() * 0.7);
                Moves.sound(h.l(), at, SoundEvents.SHULKER_TELEPORT, 0.8f, 0.6f);
            });
        });
        s.fx4.fast((c, st) -> {
            boolean sn = c.p().isShiftKeyDown();
            boolean edge = sn && !st.sneakWas;
            st.sneakWas = sn;
            if (!edge || c.p().onGround() || c.p().isInWater() || c.p().getAbilities().flying || !st.free("leerschritt")) return;
            if (!Moves.mobility(c.p())) { Moves.noMobility(c.p()); return; }
            Vec3 dir = Vec3.directionFromRotation(0, c.p().getYRot());
            for (double d = 6; d >= 2; d -= 1) {
                Vec3 to = Moves.ground(c.l(), c.p().position().add(dir.scale(d)).add(0, 0.5, 0));
                if (!Moves.clear(c, to.add(0, 1, 0)) || !Moves.blink(c, to, ParticleTypes.REVERSE_PORTAL)) continue;
                st.ready("leerschritt", 160);
                Moves.sound(c.l(), to, SoundEvents.ENDERMAN_TELEPORT, 0.7f, 0.5f);
                return;
            }
        });
    }

    // ---------------------------------------------------------------- Ohne Reich

    private static void pilgerkluft() {
        SetDef s = GearDb.set("pilgerkluft", "Pilgerkluft", null, Rarity.GEWOEHNLICH, GearDb.LEATHER, 0x8A6B4A, null, null,
                "Pilgerhut", "Pilgermantel", "Pilgerhose", "Pilgerstiefel",
                "Nach 5 s ohne Kampf heilst du langsam.",
                "Nach 5 s ohne Kampf läufst du schneller, und dein erster Hieb trifft 40 % härter.",
                "Staub von hundert Wegen.");
        s.fx2.slow((c, st) -> { if (Fx.now() - st.lastFight > 100) GearCombat.heal(c.p(), 0.35); });
        s.fx4.bonus((p, st, v, r) -> Fx.now() - st.lastFight > 100 ? 0.40 : 0)
                .slow((c, st) -> { if (Fx.now() - st.lastFight > 100) buff(c.p(), MobEffects.SPEED, 30, 0); });
    }

    private static void kesselflicker() {
        SetDef s = GearDb.set("kesselflicker", "Kesselflicker", null, Rarity.UNGEWOEHNLICH, GearDb.COPPER, -1, TrimMaterials.IRON, TrimPatterns.SENTRY,
                "Kesselhaube", "Kesselbrust", "Kesselbeine", "Kesselschuhe",
                "Manche Treffer (25 %) schlagen Funken auf den Angreifer zurück.",
                "Alle 10 s hängt eine neue Flickplatte: sie frisst einen Teil des nächsten Treffers.",
                "Hält. Meistens.");
        s.fx2.hurt((c, st, att, taken) -> {
            if (!WeaponFx.roll(c.p(), 0.25) || !st.ready("funkenschlag", 15)) return;
            Moves.later(c, 1, () -> {
                Effects.burst(c.l(), Moves.mid(att), ParticleTypes.ELECTRIC_SPARK, 10, 0.3, 0.1);
                Moves.hit(c, att, c.pow() * 0.35);
            });
        });
        s.fx4.absorb((c, st, src, a) -> {
            if (a < 1 || !st.ready("flickplatte", 200)) return a;
            Effects.burst(c.l(), c.p().position().add(0, 1, 0), ParticleTypes.WAX_OFF, 14, 0.4, 0.1);
            Moves.sound(c.l(), c.p().position(), SoundEvents.COPPER_BREAK, 0.9f, 0.8f);
            return (float) Math.max(0, a - (2 + c.pow() * 0.2));
        });
    }

    private static boolean dark(ServerPlayer p) {
        return p.level().isDarkOutside() && p.level().canSeeSky(p.blockPosition()) || p.level().getMaxLocalRawBrightness(p.blockPosition()) < 8 || Hooks.bloodMoonActive.getAsBoolean();
    }

    private static void nachtfalter() {
        SetDef s = GearDb.set("nachtfalter", "Nachtfalter", null, Rarity.UNGEWOEHNLICH, GearDb.LEATHER, 0x40405E, TrimMaterials.QUARTZ, TrimPatterns.FLOW,
                "Falterkapuze", "Falterflügel", "Falterbeine", "Faltertritt",
                "Im Dunkeln triffst du 8 % härter und siehst besser.",
                "Nach einem Sieg stäuben Falter auf: Gegner ringsum werden träge und schwach (8 s).",
                "Folgt jedem Licht, außer dem eigenen.");
        s.fx2.bonus((p, st, v, r) -> st.get("dunkel") > 0 ? 0.08 : 0)
                .slow((c, st) -> {
                    boolean d = dark(c.p());
                    st.put("dunkel", d ? 1 : 0);
                    if (d && Fx.now() % 100 < 10) buff(c.p(), MobEffects.NIGHT_VISION, 400, 0);
                });
        s.fx4.kill((c, st, v, q) -> {
            if (!st.ready("falter", 160)) return;
            Vec3 at = v.position();
            Effects.burst(c.l(), at.add(0, 1, 0), dust(0xC9C9E8, 1.2f), 40, 1.6, 0.02);
            for (LivingEntity e : Moves.foes(c.p(), at, 4.5)) {
                Moves.slow(c, e, 60, 1);
                Moves.effect(c, e, MobEffects.WEAKNESS, 60, 0);
            }
        });
    }

    private static void fechterzunft() {
        SetDef s = GearDb.set("fechterzunft", "Fechterzunft", null, Rarity.SELTEN, GearDb.IRON, -1, TrimMaterials.GOLD, TrimPatterns.COAST,
                "Zunftmaske", "Zunftweste", "Zunftgamaschen", "Zunftschuhe",
                "Steht nur ein Gegner in deiner Nähe, triffst du 12 % härter.",
                "Nach vier Hieben ohne Gegentreffer: der nächste Nahkampftreffer wird gemindert und erwidert (8 s).",
                "Der erste Hieb ist Höflichkeit.");
        s.fx2.bonus((p, st, v, r) -> st.get("allein") > 0 ? 0.12 : 0)
                .slow((c, st) -> st.put("allein", Moves.foes(c.p(), c.p().position(), 5).size() <= 1 ? 1 : 0));
        s.fx4.hit(h -> {
            if (!h.st().ready("parade#", 9) || !h.st().free("parade")) return;
            if (h.st().add("parade", 1, 4) == 4) Moves.say(h.p(), "Parade bereit", ChatFormatting.YELLOW);
        }).absorb((c, st, src, a) -> {
            if (!(src.getEntity() instanceof LivingEntity att) || src.getDirectEntity() != att) return a;
            boolean ready = st.get("parade") >= 4;
            st.put("parade", 0);
            if (!ready || !st.ready("parade", 160)) return a;
            Moves.sound(c.l(), c.p().position(), SoundEvents.SHIELD_BLOCK.value(), 0.8f, 1.4f);
            Moves.later(c, 1, () -> {
                Effects.burst(c.l(), Moves.mid(att), ParticleTypes.CRIT, 14, 0.3, 0.2);
                Moves.hit(c, att, c.pow() * 0.9);
            });
            return (float) Math.max(0, a - (2 + c.pow() * 0.3));
        });
    }

    private static void sturmrufer() {
        SetDef s = GearDb.set("sturmrufer", "Sturmrufer", null, Rarity.LEGENDAER, GearDb.NETHERITE, -1, TrimMaterials.COPPER, TrimPatterns.BOLT,
                "Sturmhaube", "Sturmpanzer", "Sturmbeine", "Sturmsohlen",
                "Laufen lädt dich auf. Bei voller Ladung springt dein Hieb als Blitz auf drei Gegner über.",
                "Entladungen hinterlassen eine Gewitterwolke, die 5 s lang Blitze auf Gegner wirft (12 s).",
                "Er kam nicht mit dem Wetter. Er war es.");
        s.fx2.fast((c, st) -> { if (st.moving) st.add("ladungsturm", c.p().isSprinting() ? 1.2 : 0.6, 100); })
                .hit(h -> {
                    if (h.st().get("ladungsturm") < 100 || !h.st().ready("entladung", 20)) return;
                    h.st().put("ladungsturm", 0);
                    h.later(1, () -> {
                        Moves.chain(h.c(), h.v(), 3, 6, h.pow() * 0.55, ParticleTypes.ELECTRIC_SPARK, true);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.6f);
                    });
                    if (h.lo().set("sturmrufer") < 4 || !h.st().ready("wolke", 240)) return;
                    Vec3 at = h.v().position().add(0, 4, 0);
                    Moves.steps(h.c(), 5, 5, 20, i -> {
                        Effects.burst(h.l(), at, ParticleTypes.CLOUD, 10, 1.2, 0.01);
                        if (i % 3 != 0) return true;
                        LivingEntity t = Moves.nearest(h.p(), at.add(0, -3, 0), 6, Set.of());
                        if (t == null) return true;
                        Effects.line(h.l(), at, Moves.mid(t), ParticleTypes.ELECTRIC_SPARK, 0.3);
                        Moves.hit(h.c(), t, h.pow() * 0.3);
                        return true;
                    });
                });
    }
}
