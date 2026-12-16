package dev.awakened.server.gear;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Zweite Welle der Relikte. Bei ihnen ist pow der Wirkungsfaktor. */
final class GearTalismans {
    private GearTalismans() {}

    private static GearDef r(String id, String name, Realm realm, Rarity min, String model, String effect, String flavor) {
        return GearDb.relic(id, name, realm, min, model, effect, flavor);
    }

    static void register() {
        // Goblinhoehle
        r("rattenzahn", "Rattenzahn", Realm.GOBLIN, Rarity.GEWOEHNLICH, "pointed_dripstone", "Hiebe bluten manchmal nach (6 %).", "Bissig wie am ersten Tag.")
                .with(f -> f.hit(h -> { if (!h.ranged() && h.roll(0.06)) WeaponFx.gnaw(h.c(), h.st(), h.v(), 3, (1 + h.taken() * 0.1) * h.pow(), 0xB00020); }));
        r("hortmuenze", "Hortmünze", Realm.GOBLIN, Rarity.UNGEWOEHNLICH, "gold_ingot", "Mehr Fundglück. Siege werfen manchmal Schmiedestaub ab (3 %).", "Gestohlen, zurückgestohlen, wieder gestohlen.")
                .stat(Affix.FUND, 0.06)
                .with(f -> f.kill((c, st, v, q) -> { if (Mobs.get(v) != null && WeaponFx.roll(c.p(), 0.03) && st.ready("hort", 60)) v.spawnAtLocation(c.l(), Mat.SCHMIEDESTAUB.stack(1)); }));
        // Spinnenhoehle
        r("seidenspule", "Seidenspule", Realm.SPIDER, Rarity.UNGEWOEHNLICH, "cobweb", "Treffer halten manchmal kurz fest (6 %).", "Abgewickelt reicht sie zweimal um den Berg.")
                .with(f -> f.hit(h -> { if (h.roll(0.06)) Moves.slow(h.c(), h.v(), 25, 4); }));
        r("giftdruese", "Giftdrüse", Realm.SPIDER, Rarity.SELTEN, "fermented_spider_eye", "Vergiftete Ziele nehmen mehr Schaden, Treffer vergiften manchmal (8 %).", "Tropft nur nach oben.")
                .with(f -> f.bonus((p, st, v, x) -> v.hasEffect(MobEffects.POISON) ? 0.06 : 0).hit(h -> { if (h.roll(0.08)) Moves.effect(h.c(), h.v(), MobEffects.POISON, 60, 0); }));
        // Krypta
        r("kerzenstummel", "Kerzenstummel", Realm.CRYPT, Rarity.UNGEWOEHNLICH, "candle", "Mehr Schaden an Untoten.", "Wurde dreimal ausgeblasen.")
                .with(f -> f.bonus((p, st, v, x) -> v.is(EntityTypeTags.UNDEAD) ? 0.07 : 0));
        r("fingerknochen", "Fingerknochen", Realm.CRYPT, Rarity.EPISCH, "bone", "Unter 25 % Leben heilt er dich einmal je Minute.", "Zeigt immer auf den Ausgang.")
                .with(f -> f.slow((c, st) -> {
                    if (c.p().getHealth() > c.p().getMaxHealth() * 0.25f || !st.ready("finger", 1200)) return;
                    c.p().heal((float) (3 * c.pow()));
                    Effects.burst(c.l(), c.p().position().add(0, 1, 0), ParticleTypes.SOUL, 12, 0.4, 0.05);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.BONE_BLOCK_BREAK, 0.8f, 1.4f);
                }));
        // Eispalast
        r("eisblume", "Eisblume", Realm.ICE, Rarity.SELTEN, "blue_orchid", "Wer dich trifft, wird manchmal gebremst (25 %).", "Blüht rückwärts.")
                .with(f -> f.hurt((c, st, att, t) -> { if (WeaponFx.roll(c.p(), 0.25)) Moves.slow(c, att, 40, 1); }));
        r("frostauge", "Frostauge", Realm.ICE, Rarity.EPISCH, "ice", "Mehr Krit-Schaden.", "Es hat noch nie geblinzelt.").stat(Affix.KRITWUCHT, 0.12);
        // Ameisennest
        r("bernsteinkaefer", "Bernsteinkäfer", Realm.INSECT, Rarity.SELTEN, "honeycomb", "Mehr Rüstungshärte und Dornen.", "Er schläft nur.").stat(Affix.ZAEHIGKEIT, 1.5).stat(Affix.DORNEN, 1);
        r("fuehler", "Fühlerpaar", Realm.INSECT, Rarity.EPISCH, "dead_bush", "Alle 12 s leuchten Eliten und Bosse in der Nähe auf. Mehr Schaden an ihnen.", "Zuckt, wenn es ernst wird.")
                .stat(Affix.JAGD, 0.05)
                .with(f -> f.slow((c, st) -> {
                    if (!st.ready("fuehler", 240)) return;
                    for (LivingEntity e : Moves.foes(c.p(), c.p().position(), 24)) if (Moves.elite(e)) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.GLOWING, 120, 0), c.p());
                }));
        // Daemonenschloss
        r("glutkohle", "Glutkohle", Realm.INFERNO, Rarity.SELTEN, "charcoal", "Brennende Ziele nehmen mehr Schaden.", "Seit hundert Jahren fast aus.")
                .with(f -> f.bonus((p, st, v, x) -> v.isOnFire() ? 0.06 : 0));
        r("daemonenhorn", "Dämonenhorn", Realm.INFERNO, Rarity.LEGENDAER, "goat_horn", "Mehr Schaden, aber du nimmst etwas mehr.", "Nicht hineinblasen.")
                .stat(Affix.WUCHT, 0.08).with(f -> f.reduce((p, st) -> -0.04));
        // Die Leere
        r("leerenauge", "Leerenauge", Realm.VOID, Rarity.LEGENDAER, "ender_eye", "Mehr Schaden an Bossen und mehr Krit-Chance.", "Schaut zurück.").stat(Affix.JAGD, 0.06).stat(Affix.PRAEZISION, 0.02);
        r("staubglas", "Staubglas", Realm.VOID, Rarity.EPISCH, "gunpowder", "Alle 20 s verpufft ein Geschoss, das dich treffen würde, zum Teil.", "Darin schwebt der Rest von etwas.")
                .with(f -> f.absorb((c, st, src, a) -> {
                    if (!src.is(DamageTypeTags.IS_PROJECTILE) || a < 1 || !st.ready("staubglas", 400)) return a;
                    Effects.burst(c.l(), c.p().position().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 16, 0.4, 0.05);
                    return (float) Math.max(0, a - 6 * c.pow());
                }));
        // Die fuenf Reiche, je eines mehr
        r("bordlog", "Bordlogbuch", Realm.WRACK, Rarity.UNGEWOEHNLICH, "writable_book", "Mehr EXP und etwas Fundglück.", "Letzter Eintrag: Morgen landen wir.").stat(Affix.EINSICHT, 0.04).stat(Affix.FUND, 0.03);
        r("salzstein", "Salzstein", Realm.TIDE, Rarity.SELTEN, "quartz", "Etwas weniger Schaden.", "Schmeckt nach Heimweh.").stat(Affix.HAERTE, 0.015);
        r("pendelgewicht", "Pendelgewicht", Realm.COG, Rarity.EPISCH, "heavy_core", "Jeder achte Hieb schlägt nach.", "Hin, her, und dann fest.")
                .with(f -> f.hit(h -> { if (!h.ranged() && h.every("pendel", 8, 40)) h.later(5, () -> {
                    Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.WAX_ON, 8, 0.3, 0.1);
                    Moves.hit(h.c(), h.v(), (3 + h.taken() * 0.5) * h.pow());
                }); }));
        r("wachsengel", "Wachsengel", Realm.BLOOD, Rarity.EPISCH, "honeycomb", "Etwas Lebensraub.", "Weint bei Wärme.").stat(Affix.LEBENSRAUB, 0.01);
        r("kanopendeckel", "Kanopendeckel", Realm.TOMB, Rarity.SELTEN, "flower_pot", "Mehr Leben.", "Das Gefäß dazu sucht ihn noch.").stat(Affix.LEBEN, 3);
        // Ohne Reich
        r("kleeblatt", "Vierblatt", null, Rarity.UNGEWOEHNLICH, "fern", "Mehr Fundglück.", "Eines mehr als üblich.").stat(Affix.FUND, 0.08);
        r("wetzstein", "Wetzstein", null, Rarity.GEWOEHNLICH, "brick", "Etwas mehr Schaden.", "Abgenutzt, aber ehrlich.").stat(Affix.WUCHT, 0.025);
        r("federkiel", "Federkiel", null, Rarity.GEWOEHNLICH, "feather", "Etwas schnellerer Schritt.", "Schreibt nur Abschiede.").stat(Affix.LAUF, 0.03);
        r("lederbeutel", "Lederbeutel", null, Rarity.GEWOEHNLICH, "bundle", "Eliten verlieren manchmal einen Schmiedestaub mehr (15 %).", "Hat noch Platz.")
                .with(f -> f.kill((c, st, v, q) -> { if (Moves.elite(v) && Mobs.get(v) != null && WeaponFx.roll(c.p(), 0.15 * c.pow())) v.spawnAtLocation(c.l(), Mat.SCHMIEDESTAUB.stack(1)); }));
        r("knieschoner", "Knieschoner", null, Rarity.GEWOEHNLICH, "leather", "Etwas Standfestigkeit und Leben.", "Beide links.").stat(Affix.STANDFEST, 0.08).stat(Affix.LEBEN, 1);
        r("glockenschnur", "Glockenschnur", null, Rarity.SELTEN, "lead", "Unter 30 % Leben rennst du 4 s lang (40 s).", "Wer zieht, sollte laufen.")
                .with(f -> f.hurt((c, st, att, t) -> {
                    if (c.p().getHealth() > c.p().getMaxHealth() * 0.3f || !st.ready("schnur", 800)) return;
                    GearSets.buff(c.p(), MobEffects.SPEED, 80, 1);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.BELL_BLOCK, 0.8f, 1.4f);
                }));
        r("mondscheibe", "Mondscheibe", null, Rarity.MYTHISCH, "ender_pearl", "Nachts und unter dem Blutmond deutlich mehr Schaden, dazu Leben.", "Nimmt zu, nimmt ab, nimmt mit.")
                .stat(Affix.LEBEN, 3)
                .with(f -> f.bonus((p, st, v, x) -> p.level().isDarkOutside() || Hooks.bloodMoonActive.getAsBoolean() ? 0.09 : 0));
        r("sonnensplitter", "Sonnensplitter", null, Rarity.GOETTLICH, "blaze_powder", "Alle 10 s strahlt dein Hieb auf drei Gegner über. Mehr Schaden und Krit-Chance.", "Zu hell für jede Schatulle.")
                .stat(Affix.WUCHT, 0.06).stat(Affix.PRAEZISION, 0.03)
                .with(f -> f.hit(h -> {
                    if (!h.st().ready("sonne", 200)) return;
                    h.later(1, () -> {
                        Moves.chain(h.c(), h.v(), 3, 7, (5 + h.taken() * 0.6) * h.pow(), ParticleTypes.END_ROD, true);
                        Moves.sound(h.l(), h.v().position(), SoundEvents.BEACON_ACTIVATE, 0.7f, 1.8f);
                        Moves.say(h.p(), "Sonnenstrahl", ChatFormatting.YELLOW);
                    });
                }));
        r("weltenkompass", "Weltenkompass", null, Rarity.URZEITLICH, "recovery_compass", "Mehr Schaden, Leben, Fundglück und kürzere Abklingzeiten.", "Zeigt auf das, was du noch nicht bist.")
                .stat(Affix.WUCHT, 0.07).stat(Affix.LEBEN, 4).stat(Affix.EILE, 0.05).stat(Affix.FUND, 0.10);
    }
}
