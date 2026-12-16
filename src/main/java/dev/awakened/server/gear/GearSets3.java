package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;

/**
 * Dritte Welle: je ein normales Set fuer die acht Reiche, die bisher nur ein
 * Prunkset hatten (Werft, Pilz, Dorn, Kette, Duene, Spiegel, Maske, Wal).
 */
final class GearSets3 {
    private GearSets3() {}

    static void register() {
        himmelslotse();
        sporenhueter();
        glasdornen();
        kerkermeister();
        karawane();
        spiegelwacht();
        gauklerzunft();
        walfaenger();
    }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static void himmelslotse() {
        SetDef s = GearDb.set("himmelslotse", "Himmelslotse", Realm.WERFT, Rarity.EPISCH, GearDb.CHAIN, -1, TrimMaterials.IRON, TrimPatterns.WAYFINDER,
                "Lotsenmütze", "Lotsenjacke", "Takelhose", "Deckstiefel",
                "Kein Fallschaden. Nach 3 s Sprint trägt dich Rückenwind (Tempo II).",
                "Triffst du im Fallen, reißt eine Böe alle Gegner um das Ziel in die Luft (6 s).",
                "Wer oben arbeitet, lernt fallen.");
        s.fx2.absorb((c, st, src, a) -> src.is(DamageTypeTags.IS_FALL) ? 0 : a)
                .slow((c, st) -> {
                    if (c.p().isSprinting()) st.add("rueckenwind", 10, 200); else st.put("rueckenwind", 0);
                    if (st.get("rueckenwind") < 60) return;
                    Moves.effect(c, c.p(), MobEffects.SPEED, 25, 1);
                    Effects.burst(c.l(), c.p().position().add(0, 0.4, 0), ParticleTypes.CLOUD, 2, 0.3, 0.01);
                });
        s.fx4.hit(h -> {
            if (h.p().onGround() || h.p().fallDistance < 0.5 || !h.st().ready("boe", 120)) return;
            Vec3 at = h.v().position();
            h.later(1, () -> {
                Moves.sound(h.l(), at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1f, 1f);
                Effects.burst(h.l(), at.add(0, 0.5, 0), ParticleTypes.GUST, 3, 1.2, 0);
                for (LivingEntity e : Moves.foes(h.p(), at, 4)) {
                    Moves.hit(h.c(), e, h.pow() * 0.5);
                    Moves.push(e, e.position().add(0, -1, 0), 0.1, 0.9);
                }
            });
        });
    }

    private static void sporenhueter() {
        SetDef s = GearDb.set("sporenhueter", "Sporenhüter", Realm.PILZ, Rarity.EPISCH, GearDb.LEATHER, 0x8C3A28, TrimMaterials.RESIN, TrimPatterns.WILD,
                "Hutkappe", "Lamellenwams", "Myzelbeine", "Wurzelschuhe",
                "Jeder dritte Treffer setzt Sporen: das Ziel wird 2 s vergiftet.",
                "Besiegte Gegner platzen in eine Sporenwolke: sie heilt dich um 2 Herzen und vergiftet andere.",
                "Riecht nach Keller. Hält aber warm.");
        s.fx2.hit(h -> {
            if (!h.every("spore", 3, 8)) return;
            Moves.effect(h.c(), h.v(), MobEffects.POISON, 40, 0);
            Effects.burst(h.l(), Moves.mid(h.v()), dust(0x24C8DC, 1.1), 10, 0.4, 0.01);
        });
        s.fx4.kill((c, st, v, quiet) -> {
            if (quiet || !st.ready("sporenwolke", 40)) return;
            Vec3 at = v.position();
            Moves.later(c, 1, () -> {
                Moves.sound(c.l(), at, SoundEvents.PUFFER_FISH_BLOW_UP, 1f, 0.6f);
                Effects.burst(c.l(), at.add(0, 0.8, 0), dust(0x9FF4F0, 1.6), 30, 1.4, 0.02);
                if (c.p().distanceToSqr(at) < 36) c.p().heal(4);
                for (LivingEntity e : Moves.foes(c.p(), at, 3.5)) Moves.effect(c, e, MobEffects.POISON, 60, 1);
            });
        });
    }

    private static void glasdornen() {
        SetDef s = GearDb.set("glasdornen", "Glasdornen", Realm.DORN, Rarity.EPISCH, GearDb.IRON, -1, TrimMaterials.EMERALD, TrimPatterns.VEX,
                "Dornenhaube", "Glashauspanzer", "Rankenschienen", "Dornsohlen",
                "Wer dich im Nahkampf trifft, sticht sich: er nimmt ein Viertel des Schadens zurück.",
                "Unter halbem Leben wächst alle 8 s ein Glasdornenkreis, der Gegner um dich festhält und verletzt.",
                "Schön anzusehen. Nicht anfassen.");
        s.fx2.hurt((c, st, att, taken) -> {
            if (att == null || att.distanceToSqr(c.p()) > 16 || !st.ready("dorn", 5)) return;
            Moves.hit(c, att, taken * 0.25);
            Effects.burst(c.l(), Moves.mid(att), dust(0x74D69A, 1.0), 6, 0.3, 0.02);
        });
        s.fx4.slow((c, st) -> {
            if (c.p().getHealth() > c.p().getMaxHealth() * 0.5f || Moves.foes(c.p(), c.p().position(), 4).isEmpty() || !st.ready("dornkreis", 160)) return;
            Vec3 at = c.p().position();
            Moves.sound(c.l(), at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 0.8f);
            for (int i = 0; i < 16; i++) {
                double w = i * Math.PI / 8;
                Effects.burst(c.l(), at.add(Math.cos(w) * 3, 0.3, Math.sin(w) * 3), dust(0x35EC8A, 1.4), 3, 0.1, 0.01);
            }
            for (LivingEntity e : Moves.foes(c.p(), at, 4)) {
                Moves.hit(c, e, c.pow() * 0.6);
                Moves.slow(c, e, 40, 5);
            }
        });
    }

    private static void kerkermeister() {
        SetDef s = GearDb.set("kerkermeister", "Kerkermeister", Realm.KETTE, Rarity.EPISCH, GearDb.CHAIN, -1, TrimMaterials.NETHERITE, TrimPatterns.SILENCE,
                "Kerkerhelm", "Wärterhemd", "Fesselschienen", "Fußeisen",
                "Jeder vierte Treffer legt dem Ziel 1 s Ketten an.",
                "Alle 10 s zieht dein Treffer bis zu drei Gegner um das Ziel an Ketten heran.",
                "Er hat die Schlüssel. Alle.");
        s.fx2.hit(h -> {
            if (!h.every("fessel", 4, 10)) return;
            Moves.slow(h.c(), h.v(), 20, 6);
            Effects.burst(h.l(), h.v().position().add(0, 0.3, 0), dust(0x8A8F9A, 1.2), 10, 0.4, 0);
            Moves.sound(h.l(), h.v().position(), SoundEvents.CHAIN_PLACE, 1f, 0.7f);
        });
        s.fx4.hit(h -> {
            if (!h.st().ready("kettenzug", 200)) return;
            int n = 0;
            for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 8)) {
                if (e == h.v() || n++ >= 3) continue;
                Effects.line(h.l(), Moves.mid(e), Moves.mid(h.v()), dust(0x616A79, 1.0), 0.4);
                Moves.pull(e, h.v().position(), 0.9, 0.2);
            }
            if (n > 0) Moves.sound(h.l(), h.v().position(), SoundEvents.CHAIN_BREAK, 1f, 0.6f);
        });
    }

    private static void karawane() {
        SetDef s = GearDb.set("karawanenwacht", "Karawanenwacht", Realm.DUENE, Rarity.EPISCH, GearDb.LEATHER, 0xC8924F, TrimMaterials.COPPER, TrimPatterns.DUNE,
                "Wüstenturban", "Karawanenmantel", "Pluderhose", "Sandläufer",
                "In Bewegung nimmst du 15 % weniger Schaden.",
                "Sprintest du in den Kampf, tobt 4 s ein Sandsturm um dich: er blendet und schleift Gegner (12 s).",
                "Der Sand findet jeden Spalt. Sie auch.");
        s.fx2.reduce((p, st) -> st.moving ? 0.15 : 0);
        s.fx4.slow((c, st) -> {
            if (!c.p().isSprinting() || Moves.foes(c.p(), c.p().position(), 5).isEmpty() || !st.ready("sandsturm", 240)) return;
            Moves.sound(c.l(), c.p().position(), SoundEvents.SAND_BREAK, 1f, 0.5f);
            Moves.orbit(c, 80, 2.8, 6, dust(0xDD6F3B, 1.4), 10, e -> {
                Moves.hit(c, e, c.pow() * 0.25);
                Moves.effect(c, e, MobEffects.BLINDNESS, 30, 0);
            });
        });
    }

    private static void spiegelwacht() {
        SetDef s = GearDb.set("spiegelwacht", "Spiegelwacht", Realm.SPIEGEL, Rarity.EPISCH, GearDb.IRON, -1, TrimMaterials.QUARTZ, TrimPatterns.EYE,
                "Spiegelvisier", "Spiegelharnisch", "Spiegelschienen", "Spiegelschritt",
                "12 % Chance, einen Treffer ganz abzulenken.",
                "Abgelenkte Treffer werfen einen Lichtstrahl auf den Angreifer zurück.",
                "Wer hineinschaut, sieht sich verlieren.");
        s.fx2.absorb((c, st, src, a) -> {
            if (a <= 0 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || c.p().getRandom().nextDouble() >= 0.12) return a;
            Moves.sound(c.l(), c.p().position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
            Effects.burst(c.l(), c.p().position().add(0, 1, 0), dust(0xE0ECF7, 1.2), 12, 0.5, 0.02);
            Entity att = src.getEntity();
            if (Loadout.of(c.p()).set("spiegelwacht") >= 4 && att instanceof LivingEntity le && Moves.foe(c.p(), le)) {
                Effects.line(c.l(), c.p().position().add(0, 1.2, 0), Moves.mid(le), dust(0xB8CEFF, 1.3), 0.3);
                Moves.hit(c, le, c.pow() * 0.8);
            }
            return 0;
        });
    }

    private static void gauklerzunft() {
        SetDef s = GearDb.set("gauklerzunft", "Gauklerzunft", Realm.MASKE, Rarity.EPISCH, GearDb.LEATHER, 0xC8202E, TrimMaterials.GOLD, TrimPatterns.FLOW,
                "Gauklermaske", "Flickenwams", "Seiltänzerhose", "Schellenschuhe",
                "Jeder fünfte Treffer ist ein Glückstreffer und zählt doppelt.",
                "Unter 30 % Leben verschwindest du in Konfetti: Sprung zurück und 2 s unsichtbar (30 s).",
                "Der Applaus kommt immer zu spät.");
        s.fx2.bonus((p, st, v, r) -> st.get("gaukel") >= 4 ? 1.0 : 0)
                .hit(h -> {
                    if (h.st().add("gaukel", 1, 5) < 5) return;
                    h.st().put("gaukel", 0);
                    Moves.say(h.p(), "Glückstreffer!", ChatFormatting.GOLD);
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.TOTEM_OF_UNDYING, 12, 0.4, 0.2);
                });
        s.fx4.hurt((c, st, att, taken) -> {
            if (c.p().getHealth() > c.p().getMaxHealth() * 0.3f || !st.ready("konfetti", 600)) return;
            Vec3 back = c.p().position().add(Actives.flat(c.p()).scale(-6));
            Effects.burst(c.l(), c.p().position().add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 30, 0.6, 0.3);
            if (Moves.mobility(c.p())) Moves.blink(c, back, ParticleTypes.TOTEM_OF_UNDYING);
            Moves.effect(c, c.p(), MobEffects.INVISIBILITY, 40, 0);
            Moves.sound(c.l(), c.p().position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.2f);
        });
    }

    private static void walfaenger() {
        SetDef s = GearDb.set("walfaenger", "Walfänger", Realm.WAL, Rarity.EPISCH, GearDb.LEATHER, 0x1A3A52, TrimMaterials.DIAMOND, TrimPatterns.TIDE,
                "Harpunierhut", "Tranjacke", "Ölzeughose", "Robbenstiefel",
                "Im Wasser und im Regen triffst du 20 % härter und atmest unter Wasser.",
                "Jeder sechste Treffer rollt eine Flutwelle los, die Gegner vor dir wegschwemmt.",
                "Die See gibt nichts zurück, außer ihm.");
        s.fx2.bonus((p, st, v, r) -> p.isInWaterOrRain() ? 0.2 : 0)
                .slow((c, st) -> { if (c.p().isInWater()) Moves.effect(c, c.p(), MobEffects.WATER_BREATHING, 40, 0); });
        s.fx4.hit(h -> {
            if (h.ranged() || !h.every("flut", 6, 40)) return;
            Vec3 dir = Actives.flat(h.p());
            Moves.sound(h.l(), h.p().position(), SoundEvents.GENERIC_SPLASH, 1f, 0.6f);
            Moves.crawl(h.c(), dir, 8, 1.6, 2, ParticleTypes.SPLASH, e -> {
                Moves.hit(h.c(), e, h.pow() * 0.5);
                Moves.push(e, h.p().position(), 1.0, 0.25);
            });
        });
    }
}
