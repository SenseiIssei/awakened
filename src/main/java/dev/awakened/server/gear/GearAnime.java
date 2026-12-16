package dev.awakened.server.gear;

import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;

/**
 * Anime-Teile (nur Admin, Goetterwerte): das Schild Bannklinge und vier Saetze.
 * Eigene Entwuerfe, die Stimmung kommt aus Anime: Antimagie-Teufel, Schattenherrscher,
 * Fluchbann-Kaempfer, Feueratem-Schwertkaempfer.
 */
public final class GearAnime {
    private GearAnime() {}

    static final String SHIELD = "bannklinge";
    static final String BANN = "bannteufel", SCHATTEN = "schattenkaiser", FLUCH = "fluchtraeger", GLUT = "glutatem";
    /** So oft kommt ein geblockter Treffer zurueck. */
    static final double REFLECT = 20;
    private static final double GOD = 4;
    private static final int SCHWARZ = 0x14080A, KARMIN = 0xB0102A, BLAUVIOLETT = 0x6A5CFF, FLUCHROT = 0xD0202A, GLUTROT = 0xFF4A1A, GOLD = 0xFFC83A;

    static void register() {
        shield();
        bannteufel();
        schattenkaiser();
        fluchtraeger();
        glutatem();
    }

    private static ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private static boolean magic(DamageSource src) {
        return src.is(DamageTypeTags.WITCH_RESISTANT_TO) || src.is(DamageTypeTags.BYPASSES_ARMOR) && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    // ---------------------------------------------------------------- Bannklinge

    private static void shield() {
        GearDb.reg(SHIELD, "Bannklinge", GearType.SCHILD, null, Rarity.URZEITLICH, Items.SHIELD).admin().god(GOD)
                .passive("Bann: Jeder geblockte Treffer fährt mit dem Zwanzigfachen seines Schadens in den Angreifer zurück, auch Pfeile und Zauber.")
                .cast("Bannwelle", 20, "Eine schwarze Klingenwelle fährt 14 Blöcke nach vorn und löscht die Effekte aller Getroffenen. Danach 6 s lang kommt jeder Treffer zwanzigfach zurück, auch ohne Blocken.", (c, st) -> {
                    st.hold("bann_welle", 120);
                    Vec3 dir = Actives.flat(c.p());
                    Moves.say(c.p(), "Bannwelle", ChatFormatting.DARK_RED);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 0.6f);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
                    Moves.crawl(c, dir, 14, 2.2, 2, dust(SCHWARZ, 2.2), e -> {
                        e.removeAllEffects();
                        Effects.burst(c.l(), Moves.mid(e), dust(KARMIN, 1.4), 10, 0.4, 0.02);
                        Moves.hit(c, e, c.pow() * 3.0);
                        Moves.push(e, c.p().position(), 1.0, 0.3);
                    });
                    Moves.steps(c, 0, 4, 30, i -> {
                        Effects.ring(c.l(), c.p().position().add(0, 0.2 + (i % 3) * 0.6, 0), 1.0, dust(i % 2 == 0 ? SCHWARZ : KARMIN, 1.2), 10);
                        return st.on("bann_welle");
                    });
                    return true;
                })
                .flavor("Eine Klinge so schwer, dass Magie an ihr zerbricht.");
    }

    /** Traegt oder haelt der Spieler die Bannklinge (Haupt- oder Nebenhand)? */
    private static boolean holds(ServerPlayer p) {
        for (ItemStack s : new ItemStack[]{p.getOffhandItem(), p.getMainHandItem()}) {
            GearItem g = GearData.read(s);
            if (g != null && SHIELD.equals(g.def().id)) return true;
        }
        return false;
    }

    /**
     * Aus GearCombat.after: geblockter Treffer (oder jeder Treffer waehrend der Bannwelle)
     * geht zwanzigfach zurueck. base ist der Schaden vor dem Block.
     */
    static void reflect(ServerPlayer p, LivingEntity att, float base, boolean blocked) {
        if (base <= 0 || att == null || att == p || !att.isAlive()) return;
        GearState st = GearState.of(p);
        if (!blocked && !st.on("bann_welle")) return;
        if (!holds(p)) return;
        double dmg = base * REFLECT;
        Vec3 from = p.position().add(0, 1.2, 0), to = Moves.mid(att);
        Tasks.later(1, () -> {
            if (p.isRemoved() || !att.isAlive() || att.level() != p.level()) return;
            Effects.line(p.level(), from, to, dust(KARMIN, 1.2), 3);
            Effects.burst(p.level(), to, dust(SCHWARZ, 1.8), 14, 0.4, 0.03);
            Moves.sound(p.level(), to, SoundEvents.ANVIL_LAND, 0.5f, 1.6f);
            GearCombat.hurt(p, att, dmg);
        });
    }

    // ---------------------------------------------------------------- Bannteufel

    private static void bannteufel() {
        SetDef s = GearDb.set(BANN, "Bannteufel", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.NETHERITE, TrimPatterns.SNOUT,
                "Bannteufelhorn", "Bannteufelpanzer", "Bannteufelschienen", "Bannteufelstiefel",
                "Antimagie: Zauber, Tränke und Fähigkeiten der Gegner treffen dich nur halb. +20 % Schaden.",
                "Schwarze Form: Unter 50 % Leben bricht der Teufel aus (einmal je Minute): 12 s lang +60 % Schaden, Tempo, und jeder Treffer löscht die Effekte des Ziels.",
                "Wer keine Magie hat, zerbricht sie eben.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.bonus((p, st, v, r) -> 0.2)
                .absorb((c, st, src, a) -> magic(src) ? a * 0.5f : a);
        s.fx4.bonus((p, st, v, r) -> st.on("bt_form") ? 0.6 : 0)
                .hit(h -> {
                    if (!h.st().on("bt_form")) return;
                    h.v().removeAllEffects();
                    if (h.roll(0.4)) Effects.burst(h.l(), Moves.mid(h.v()), dust(SCHWARZ, 1.6), 10, 0.4, 0.02);
                })
                .hurt((c, st, att, taken) -> {
                    if (c.p().getHealth() > c.p().getMaxHealth() * 0.5f || !st.ready("bt_form_cd", 1200)) return;
                    st.hold("bt_form", 240);
                    Moves.say(c.p(), "Schwarze Form", ChatFormatting.DARK_RED);
                    Moves.sound(c.l(), c.p().position(), SoundEvents.WITHER_SPAWN, 0.6f, 1.4f);
                    Moves.effect(c, c.p(), MobEffects.SPEED, 240, 1);
                    Moves.steps(c, 0, 3, 80, i -> {
                        // Ein einzelner schwarzer Fluegel aus Rauch auf der linken Seite
                        Vec3 back = Actives.flat(c.p()).scale(-0.3);
                        Vec3 side = new Vec3(-back.z, 0, back.x).normalize();
                        Vec3 base = c.p().position().add(back).add(0, 1.4, 0);
                        for (int k = 1; k <= 5; k++) {
                            Vec3 at = base.add(side.scale(0.3 * k)).add(0, 0.16 * k - 0.03 * k * k, 0);
                            c.l().sendParticles(dust(k == 5 ? KARMIN : SCHWARZ, 1.5), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
                        }
                        return st.on("bt_form");
                    });
                });
    }

    // ---------------------------------------------------------------- Schattenkaiser

    private static void schattenkaiser() {
        SetDef s = GearDb.set(SCHATTEN, "Schattenkaiser", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.AMETHYST, TrimPatterns.SILENCE,
                "Schattenkaiserkrone", "Schattenkaisermantel", "Schattenkaiserbeinkleid", "Schattenkaiserstiefel",
                "Herrscher: +25 % Schaden. Besiegte Gegner hinterlassen einen Schatten, der 4 s lang nahe Feinde schneidet.",
                "Herrscherhand: Alle 8 s zieht dein nächster Treffer alle Gegner im Umkreis von 8 Blöcken zum Ziel und schmettert sie zu Boden. 25 % weniger Schaden.",
                "Die Toten knien, wenn er vorbeigeht.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.bonus((p, st, v, r) -> 0.25)
                .kill((c, st, v, quiet) -> {
                    if (quiet) return;
                    Vec3 at = v.position();
                    Effects.burst(c.l(), at.add(0, 1, 0), dust(BLAUVIOLETT, 1.6), 24, 0.5, 0.05);
                    Moves.steps(c, 10, 10, 8, i -> {
                        Effects.burst(c.l(), at.add(0, 1, 0), dust(SCHWARZ, 1.4), 8, 0.4, 0.02);
                        for (LivingEntity e : Moves.foes(c.p(), at, 4)) {
                            Effects.line(c.l(), at.add(0, 1, 0), Moves.mid(e), dust(BLAUVIOLETT, 0.9), 2);
                            Moves.hit(c, e, c.pow() * 0.5);
                        }
                        return true;
                    });
                });
        s.fx4.reduce((p, st) -> 0.25)
                .hit(h -> {
                    if (h.ranged() || !h.st().ready("sk_hand", 160)) return;
                    Vec3 at = h.v().position();
                    Moves.say(h.p(), "Herrscherhand", ChatFormatting.BLUE);
                    Moves.sound(h.l(), at, SoundEvents.EVOKER_CAST_SPELL, 1f, 0.6f);
                    for (LivingEntity e : Moves.foes(h.p(), at, 8)) if (e != h.v()) Moves.pull(e, at, 2.0, 0.35);
                    h.later(12, () -> {
                        Effects.burst(h.l(), at.add(0, 0.3, 0), dust(BLAUVIOLETT, 2.0), 40, 1.6, 0.05);
                        Moves.sound(h.l(), at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.7f);
                        Moves.nova(h.c(), at, 3.5, h.pow() * 1.5, 0.2, dust(SCHWARZ, 1.8));
                    });
                });
    }

    // ---------------------------------------------------------------- Fluchtraeger

    private static void fluchtraeger() {
        SetDef s = GearDb.set(FLUCH, "Fluchträger", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.REDSTONE, TrimPatterns.EYE,
                "Fluchträgerbinde", "Fluchträgerrock", "Fluchträgerhose", "Fluchträgerstiefel",
                "Grenzenlos: Geschosse bleiben vor dir in der Luft stehen und fallen herab. Nahkampf trifft dich 30 % schwächer.",
                "Schnittheiligtum: Nach 12 Treffern im Kampf entsteht 10 s lang ein Bannkreis (10 Blöcke), in dem jede halbe Sekunde alle Gegner zerschnitten werden. Einmal je Minute.",
                "Die Binde hält nicht ihn zurück, sondern die Welt vor ihm.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.absorb((c, st, src, a) -> {
            if (src.is(DamageTypeTags.IS_PROJECTILE)) {
                if (src.getDirectEntity() != null) {
                    Effects.burst(c.l(), src.getDirectEntity().position(), dust(0xFFFFFF, 1.0), 6, 0.1, 0);
                    src.getDirectEntity().setDeltaMovement(Vec3.ZERO);
                }
                return 0f;
            }
            return src.getDirectEntity() instanceof LivingEntity ? a * 0.7f : a;
        });
        s.fx4.hit(h -> {
            if (h.st().on("ft_reich") || !h.every("ft_zaehler", 12, 20) || !h.st().ready("ft_reich_cd", 1200)) return;
            h.st().hold("ft_reich", 200);
            Vec3 c0 = h.p().position();
            Moves.say(h.p(), "Bannkreis: Schnittheiligtum", ChatFormatting.DARK_RED);
            Moves.sound(h.l(), c0, SoundEvents.BELL_RESONATE, 1f, 0.5f);
            Moves.sound(h.l(), c0, SoundEvents.WARDEN_EMERGE, 0.6f, 1.5f);
            Moves.steps(h.c(), 0, 10, 20, i -> {
                Effects.ring(h.l(), c0.add(0, 0.1, 0), 10, dust(FLUCHROT, 1.6), 48);
                Effects.ring(h.l(), c0.add(0, 4 + (i % 2), 0), 7, dust(SCHWARZ, 1.6), 32);
                for (LivingEntity e : Moves.foes(h.p(), c0, 10)) {
                    Effects.burst(h.l(), Moves.mid(e), ParticleTypes.SWEEP_ATTACK, 2, 0.4, 0);
                    Moves.hit(h.c(), e, h.pow() * 0.6);
                }
                Moves.sound(h.l(), c0, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.4f + 0.02f * i);
                return h.st().on("ft_reich");
            });
        });
    }

    // ---------------------------------------------------------------- Glutatem

    private static void glutatem() {
        SetDef s = GearDb.set(GLUT, "Glutatem", null, Rarity.URZEITLICH, GearDb.NETHERITE, -1, TrimMaterials.GOLD, TrimPatterns.FLOW,
                "Glutatemmaske", "Glutatemmantel", "Glutatemhose", "Glutatemsandalen",
                "Feueratem: Treffer setzen in Brand, +30 % Schaden gegen Brennende, Feuer und Lava schaden dir nicht.",
                "Feuertanz: Jeder vierte Treffer zieht einen Flammenbogen um das Ziel. Unter 30 % Leben einmal je 90 s: Sonnenaufgang heilt dich um die Hälfte und versengt alles ringsum.",
                "Jeder Atemzug ein Funke, jeder Schritt ein Tanz.");
        for (GearDef d : s.pieces) d.admin().god(GOD);
        s.fx2.bonus((p, st, v, r) -> v != null && v.isOnFire() ? 0.3 : 0)
                .hit(h -> h.v().igniteForSeconds(4))
                .absorb((c, st, src, a) -> src.is(DamageTypeTags.IS_FIRE) ? 0f : a)
                .slow((c, st) -> {
                    // Feuer und Lava ohne Angreifer laufen nicht ueber absorb: Feuerschutz kurz halten
                    c.p().addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 40, 0, true, false, false));
                });
        s.fx4.hit(h -> {
            if (h.ranged() || !h.every("ga_tanz", 4, 6)) return;
            Vec3 at = h.v().position();
            Moves.sound(h.l(), at, SoundEvents.BLAZE_SHOOT, 0.8f, 1.2f);
            for (int k = 0; k < 16; k++) {
                double w = k * Math.PI / 8;
                Vec3 q = at.add(Math.cos(w) * 2.2, 0.6 + Math.sin(w * 2) * 0.3, Math.sin(w) * 2.2);
                h.l().sendParticles(k % 2 == 0 ? ParticleTypes.FLAME : dust(GOLD, 1.2), q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            for (LivingEntity e : Moves.foes(h.p(), at, 2.8)) { Moves.hit(h.c(), e, h.pow() * 1.2); e.igniteForSeconds(4); }
        }).hurt((c, st, att, taken) -> {
            if (c.p().getHealth() > c.p().getMaxHealth() * 0.3f || !st.ready("ga_sonne", 1800)) return;
            c.p().heal(c.p().getMaxHealth() * 0.5f);
            c.p().clearFire();
            Moves.say(c.p(), "Sonnenaufgang", ChatFormatting.GOLD);
            Moves.sound(c.l(), c.p().position(), SoundEvents.BEACON_ACTIVATE, 1f, 1.6f);
            Effects.burst(c.l(), c.p().position().add(0, 1, 0), dust(GLUTROT, 2.0), 50, 1.2, 0.08);
            Moves.nova(c, c.p().position(), 5, c.pow() * 2.0, 0.8, ParticleTypes.FLAME);
        });
    }
}
