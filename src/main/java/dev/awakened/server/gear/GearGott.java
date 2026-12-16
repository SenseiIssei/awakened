package dev.awakened.server.gear;

import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Goetterwaffen: nur in der Goetterhalle gegen God-Punkte zu haben, faellt
 * nirgends. Je God-Stufe eine Waffe aus dem Reich dieses God-Dungeons, dazu
 * das Set Goetterwacht. Alles kommt perfekt und ist an den Kaeufer gebunden.
 */
public final class GearGott {
    private GearGott() {}

    public static final String SET = "goetterwacht";

    /** Ein Angebot der Goetterhalle: Teil, noetige God-Stufe, Preis in God-Punkten. */
    public record Offer(String id, int god, int price) {}

    public static final List<Offer> OFFERS = List.of(
            new Offer("thronglut", 1, 900),
            new Offer("grundlos", 2, 1300),
            new Offer("blutmondsichel", 3, 1800),
            new Offer("spiegelzepter", 4, 2400),
            new Offer("kaiserspeer", 5, 3200),
            new Offer("goetterwacht_helm", 1, 700),
            new Offer("goetterwacht_brust", 2, 1100),
            new Offer("goetterwacht_beine", 3, 1000),
            new Offer("goetterwacht_schuhe", 4, 800),
            new Offer("lichtschwinge_helm", 2, 1400),
            new Offer("lichtschwinge_brust", 3, 2000),
            new Offer("lichtschwinge_beine", 3, 1800),
            new Offer("lichtschwinge_schuhe", 2, 1300));

    private static final int ASCHE = 0xFF6A1A, LEERE = 0x9B4DFF, BLUT = 0xC8102E, SPIEGEL = 0x9FF6FF, KAISER = 0xFFD23A, LICHT = 0xFFF3B0;

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    static void register() {
        set();
        thronglut();
        grundlos();
        blutmondsichel();
        spiegelzepter();
        kaiserspeer();
    }

    /** Fertiges Teil fuer den Kaeufer: perfekt gerollt und an ihn gebunden. */
    public static ItemStack make(ServerPlayer p, String id) {
        GearDef d = GearDb.item(id);
        if (d == null) return ItemStack.EMPTY;
        ItemStack s = GearCommands.perfect(d, p.getRandom(), p.level().registryAccess());
        Besitz.bind(s, p);
        return s;
    }

    /** Anzeige im Laden: wie das echte Teil, nur ohne Bindung. */
    public static ItemStack show(ServerPlayer p, String id) {
        GearDef d = GearDb.item(id);
        return d == null ? ItemStack.EMPTY : GearCommands.perfect(d, p.getRandom(), p.level().registryAccess());
    }

    // ---------------------------------------------------------------- Set

    private static void set() {
        SetDef s = GearDb.set(SET, "Götterwacht", null, Rarity.GOETTLICH, GearDb.NETHERITE, -1, TrimMaterials.GOLD, TrimPatterns.SPIRE,
                "Götterwachthelm", "Götterwachtharnisch", "Götterwachtschienen", "Götterwachtstiefel",
                "Göttlicher Atem: +15 % Schaden und +10 % Tempo deiner Fähigkeiten.",
                "Göttlicher Schild: 20 % weniger Schaden. Unter 25 % Leben fängt dich einmal je 90 s ein Schild aus Licht: 50 % Leben zurück und 3 s fast unverwundbar.",
                "Gewoben aus dem Licht der fünf Reiche. Nur wer sie bezwungen hat, trägt es.");
        // Ids wie im Laden: helm, brust, beine, schuhe
        for (GearDef d : s.pieces) d.admin().god(2.0);
        s.fx2.bonus((p, st, v, r) -> 0.15);
        s.fx4.reduce((p, st) -> st.on("gw_schild") ? 0.8 : 0.2)
                .hurt((c, st, att, taken) -> {
                    ServerPlayer p = c.p();
                    if (p.getHealth() > p.getMaxHealth() * 0.25f || !st.ready("gw_schild_cd", 1800)) return;
                    p.heal(p.getMaxHealth() * 0.5f);
                    st.hold("gw_schild", 60);
                    Moves.say(p, "Göttlicher Schild", ChatFormatting.YELLOW);
                    Moves.sound(c.l(), p.position(), SoundEvents.BEACON_POWER_SELECT, 0.9f, 1.8f);
                    Moves.steps(c, 0, 3, 20, i -> {
                        for (int k = 0; k < 10; k++) {
                            double w = k * Math.PI / 5 + i * 0.25;
                            Vec3 q = p.position().add(Math.cos(w) * 1.2, 0.1 + (k % 5) * 0.45, Math.sin(w) * 1.2);
                            c.l().sendParticles(dust(LICHT, 1.2), q.x, q.y, q.z, 1, 0, 0, 0, 0);
                        }
                        return st.on("gw_schild");
                    });
                });
    }

    // ---------------------------------------------------------------- Waffen

    /** God I, Aschethron: Glut. */
    private static void thronglut() {
        GearDb.reg("thronglut", "Thronglut", GearType.SCHWERT, null, Rarity.GOETTLICH, Items.NETHERITE_SWORD).admin().god(1.8)
                .flavor("Aus dem Thron der Asche gebrochen. Die Klinge kühlt nie ab.")
                .passive("Jeder Treffer setzt in Brand. Brennende Gegner nehmen 25 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && v.isOnFire() ? 0.25 : 0)
                        .hit(h -> {
                            h.v().igniteForSeconds(4);
                            if (h.roll(0.25)) Effects.burst(h.l(), Moves.mid(h.v()), ParticleTypes.FLAME, 8, 0.3, 0.02);
                        }))
                .cast("Aschethron", 16, "Ein Ring aus Glut bricht um dich auf, trifft alles im Umkreis von 6 Blöcken und setzt es in Brand.", (c, st) -> {
                    Vec3 at = c.p().position();
                    Moves.say(c.p(), "Aschethron!", ChatFormatting.GOLD);
                    Moves.sound(c.l(), at, SoundEvents.BLAZE_SHOOT, 1f, 0.5f);
                    Moves.sound(c.l(), at, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.7f);
                    Effects.burst(c.l(), at.add(0, 0.3, 0), ParticleTypes.LAVA, 30, 2.5, 0);
                    for (LivingEntity e : Moves.foes(c.p(), at, 6)) e.igniteForSeconds(6);
                    Moves.nova(c, at, 6, c.pow() * 2.2, 0.6, dust(ASCHE, 1.8));
                    return true;
                });
    }

    /** God II, Leere ohne Grund: aus dem Nichts. */
    private static void grundlos() {
        GearDb.reg("grundlos", "Grundlos", GearType.DOLCH, null, Rarity.GOETTLICH, Items.NETHERITE_SWORD).admin().god(2.0)
                .flavor("Ein Dolch ohne Schatten. Man sieht ihn erst, wenn er schon getroffen hat.")
                .passive("Treffer von hinten 40 % härter. Jeder fünfte Treffer schlägt ein zweites Mal aus der Leere zu.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && behind(p, v) ? 0.4 : 0)
                        .hit(h -> {
                            if (!h.every("gl_leere", 5, 10)) return;
                            LivingEntity v = h.v();
                            h.later(4, () -> {
                                if (!v.isAlive()) return;
                                Effects.burst(h.l(), Moves.mid(v), dust(LEERE, 1.4), 16, 0.4, 0.02);
                                Moves.sound(h.l(), v.position(), SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.6f);
                                Moves.hit(h.c(), v, h.pow() * 0.9);
                            });
                        }))
                .cast("Schritt ins Nichts", 10, "Du trittst durch die Leere hinter das Ziel vor dir und triffst es doppelt so hart.", (c, st) -> {
                    if (!Moves.mobility(c.p())) { Moves.noMobility(c.p()); return false; }
                    LivingEntity v = Moves.aim(c.p(), 18);
                    if (v == null) { Moves.say(c.p(), "Kein Ziel", ChatFormatting.GRAY); return false; }
                    Vec3 back = v.getLookAngle().multiply(1, 0, 1);
                    if (back.lengthSqr() < 0.01) back = v.position().subtract(c.p().position()).multiply(1, 0, 1);
                    Vec3 to = v.position().subtract(back.normalize().scale(1.3));
                    Effects.burst(c.l(), c.p().position().add(0, 1, 0), dust(LEERE, 1.6), 24, 0.5, 0.03);
                    if (!Moves.blink(c, to, dust(LEERE, 1.2))) return false;
                    c.p().lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Moves.mid(v));
                    Moves.say(c.p(), "Schritt ins Nichts", ChatFormatting.DARK_PURPLE);
                    Moves.sound(c.l(), to, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.6f);
                    Moves.hit(c, v, c.pow() * 2.6);
                    Moves.effect(c, v, MobEffects.DARKNESS, 60, 0);
                    return true;
                });
    }

    private static boolean behind(ServerPlayer p, LivingEntity v) {
        Vec3 look = v.getLookAngle().multiply(1, 0, 1), to = p.position().subtract(v.position()).multiply(1, 0, 1);
        if (look.lengthSqr() < 0.01 || to.lengthSqr() < 0.01) return false;
        return look.normalize().dot(to.normalize()) < -0.35;
    }

    /** God III, Blutmondhallen: Blut fuer Blut. */
    private static void blutmondsichel() {
        GearDb.reg("blutmondsichel", "Blutmondsichel", GearType.AXT, null, Rarity.GOETTLICH, Items.NETHERITE_AXE).admin().god(2.2)
                .flavor("Geschliffen unter dem roten Mond. Sie trinkt, was sie schneidet.")
                .passive("Heilt dich um 6 % des Schadens, unter 40 % Leben um 12 %.")
                .with(f -> f.hit(h -> {
                    ServerPlayer p = h.p();
                    double share = p.getHealth() < p.getMaxHealth() * 0.4f ? 0.12 : 0.06;
                    p.heal((float) (h.taken() * share));
                    if (h.roll(0.3)) Effects.burst(h.l(), Moves.mid(h.v()), dust(BLUT, 1.3), 6, 0.3, 0.02);
                }))
                .cast("Blutmond", 18, "4 s lang reißt ein roter Mond alles im Umkreis von 5 Blöcken auf. Jede Wunde heilt dich.", (c, st) -> {
                    Vec3 at = c.p().position();
                    Moves.say(c.p(), "Blutmond!", ChatFormatting.DARK_RED);
                    Moves.sound(c.l(), at, SoundEvents.WITHER_AMBIENT, 0.8f, 0.6f);
                    Moves.zone(c, at, 5, 80, 10, dust(BLUT, 1.6), e -> {
                        Moves.hit(c, e, c.pow() * 0.6);
                        Moves.effect(c, e, MobEffects.WITHER, 40, 0);
                        c.p().heal(1.0f);
                    });
                    return true;
                });
    }

    /** God IV, Spiegelreich: was du wirfst, kommt fuenffach. */
    private static void spiegelzepter() {
        GearDb.reg("spiegelzepter", "Spiegelzepter", GearType.STAB, null, Rarity.GOETTLICH, Items.NETHERITE_SWORD).admin().god(2.4)
                .flavor("Ein Zepter aus Spiegelglas. In ihm steht jemand, der dir ähnlich sieht.")
                .passive("+20 % Schaden gegen Eliten und Bosse. Jeder vierte Treffer wirft ein Spiegelbild, das noch einmal trifft.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && (Moves.boss(v) || Moves.elite(v)) ? 0.2 : 0)
                        .hit(h -> {
                            if (!h.every("sz_spiegel", 4, 8)) return;
                            LivingEntity v = h.v();
                            h.later(3, () -> {
                                if (!v.isAlive()) return;
                                Effects.burst(h.l(), Moves.mid(v), dust(SPIEGEL, 1.3), 12, 0.35, 0.02);
                                Moves.sound(h.l(), v.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
                                Moves.hit(h.c(), v, h.pow() * 0.7);
                            });
                        }))
                .cast("Spiegelsalve", 8, "Fünf Spiegelsplitter fliegen im Fächer vor dir her und durchbohren alles auf 24 Blöcken.", (c, st) -> {
                    Vec3 from = Actives.hand(c.p()), dir = c.p().getLookAngle();
                    Moves.say(c.p(), "Spiegelsalve", ChatFormatting.AQUA);
                    Moves.sound(c.l(), from, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.4f);
                    for (int k = -2; k <= 2; k++) {
                        Vec3 d = dir.yRot((float) (k * 0.14));
                        Moves.bolt(c, from, d, 1.4, 24, 0.8, true, dust(SPIEGEL, 1.4),
                                (e, at) -> Moves.hit(c, e, c.pow() * 1.3),
                                at -> Effects.burst(c.l(), at, dust(SPIEGEL, 1.2), 8, 0.3, 0.02));
                    }
                    return true;
                });
    }

    /** God V, Kaisergrab: das Urteil des Kaisers. */
    private static void kaiserspeer() {
        GearDb.reg("kaiserspeer", "Kaiserspeer", GearType.SPEER, null, Rarity.GOETTLICH, Items.TRIDENT).admin().god(2.6)
                .flavor("Der Speer, den die drei Wächter vor dem Thron trugen. Jetzt trägst du ihn.")
                .passive("+30 % Schaden gegen Bosse. Treffer rufen manchmal einen goldenen Blitz herab.")
                .with(f -> f.bonus((p, st, v, r) -> v != null && Moves.boss(v) ? 0.3 : 0)
                        .hit(h -> {
                            if (!h.roll(0.15) || !h.st().ready("ks_blitz", 20)) return;
                            LivingEntity v = h.v();
                            Vec3 at = v.position();
                            for (int i = 0; i < 12; i++) h.l().sendParticles(dust(KAISER, 1.4), at.x, at.y + i * 0.6, at.z, 2, 0.1, 0.1, 0.1, 0);
                            Moves.sound(h.l(), at, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.4f);
                            Moves.hit(h.c(), v, h.pow() * 0.8);
                        }))
                .cast("Kaiserzorn", 20, "Zwei Sekunden lang fallen goldene Speere auf die Stelle, auf die du zielst.", (c, st) -> {
                    Vec3 at = Moves.ground(c.l(), Moves.aimPoint(c.p(), 24));
                    Moves.say(c.p(), "Kaiserzorn!", ChatFormatting.YELLOW);
                    Moves.sound(c.l(), at, SoundEvents.BELL_RESONATE, 1f, 0.8f);
                    Moves.steps(c, 0, 3, 14, i -> {
                        var r = c.p().getRandom();
                        Vec3 hit = at.add(r.nextDouble() * 8 - 4, 0, r.nextDouble() * 8 - 4);
                        for (int k = 0; k < 10; k++) c.l().sendParticles(dust(KAISER, 1.3), hit.x, hit.y + 6 - k * 0.6, hit.z, 1, 0, 0, 0, 0);
                        Effects.burst(c.l(), hit.add(0, 0.2, 0), dust(LICHT, 1.6), 8, 0.5, 0.02);
                        if (i % 3 == 0) Moves.sound(c.l(), hit, SoundEvents.TRIDENT_HIT, 0.8f, 0.7f);
                        for (LivingEntity e : Moves.foes(c.p(), hit, 1.8)) Moves.hit(c, e, c.pow() * 1.1);
                        return true;
                    });
                    return true;
                });
    }
}
