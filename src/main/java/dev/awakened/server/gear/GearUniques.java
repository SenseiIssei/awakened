package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Unikate: feste Seltenheit, ein besonderer Effekt, nur von bestimmten Bossen.
 * Die Kennungen stehen in Theme.boss und Theme.minis().
 */
final class GearUniques {
    private GearUniques() {}

    private static ParticleOptions dust(int rgb, float s) { return Effects.dust(rgb, s); }

    private static GearDef u(String id, String name, GearType t, Realm r, Rarity q, Item base, String boss, String... ids) {
        return GearDb.reg(id, name, t, r, q, base).unique(boss, ids);
    }

    private static Vec3 pos(Ctx c) { return c.p().position(); }

    static void register() {
        GearDef d = u("kesselkrone_helm", "Krone aus Kesselblech", GearType.HELM, Realm.GOBLIN, Rarity.SELTEN, Items.GOLDEN_HELMET, "Häuptling der Goblinhöhle", "goblin_chief")
                .passive("Dein erster Hieb gegen jeden Gegner trifft 60 % härter.")
                .with(f -> f.bonus((p, st, v, r) -> !r && st.stack("krone", v.getUUID()) == 0 ? 0.60 : 0).hit(h -> h.st().addStack("krone", h.v().getUUID(), 1, 1200, 0)))
                .flavor("Der erste Eindruck zählt.");
        d.trimMat = net.minecraft.world.item.equipment.trim.TrimMaterials.EMERALD;
        d.trimPat = net.minecraft.world.item.equipment.trim.TrimPatterns.SNOUT;

        u("mutterfaden", "Mutterfaden", GearType.DOLCH, Realm.SPIDER, Rarity.EPISCH, Items.DIAMOND_SWORD, "Mutter der Spinnenhöhle", "arachne")
                .passive("Hiebe knüpfen Ziele an einen Faden (höchstens 4). Was einen trifft, trifft alle zu einem Viertel.")
                .with(f -> f.hit(h -> {
                    h.st().addStack("mutter", h.v().getUUID(), 1, 120, 0);
                    if (!h.st().ready("mutterzug", 10)) return;
                    double dmg = Math.min(h.pow(), h.taken() * 0.25);
                    h.later(1, () -> {
                        int n = 0;
                        for (LivingEntity e : Moves.foes(h.p(), h.v().position(), 8)) {
                            if (e == h.v() || h.st().stack("mutter", e.getUUID()) == 0 || ++n > 3) continue;
                            Effects.line(h.l(), Moves.mid(h.v()), Moves.mid(e), ParticleTypes.ITEM_COBWEB, 0.4);
                            Moves.hit(h.c(), e, dmg);
                        }
                    });
                }))
                .cast("Fadenriss", 14, "Reißt alle Fäden: Ziele fliegen zusammen und nehmen Schaden.", (c, st) -> {
                    Vec3 at = pos(c);
                    int n = 0;
                    for (LivingEntity e : Moves.foes(c.p(), at, 12)) {
                        if (st.stack("mutter", e.getUUID()) == 0) continue;
                        n++;
                        st.clearStack("mutter", e.getUUID());
                        Effects.line(c.l(), at.add(0, 1, 0), Moves.mid(e), ParticleTypes.ITEM_COBWEB, 0.4);
                        Moves.pull(e, at, 1.1, 0.3);
                        Moves.hit(c, e, c.pow() * 1.0);
                    }
                    if (n == 0) for (LivingEntity e : Moves.cone(c.p(), 5, 0.5)) { Moves.hit(c, e, c.pow() * 0.6); n++; }
                    if (n == 0) return Actives.noTarget(c.p());
                    Moves.sound(c.l(), at, SoundEvents.LEAD_BREAK, 1f, 0.7f);
                    return true;
                }).flavor("Sie hält noch immer das andere Ende.");

        u("rote_pflicht", "Rote Pflicht", GearType.SCHWERT, Realm.CRYPT, Rarity.LEGENDAER, Items.NETHERITE_SWORD, "Roter Ritter der Krypta", "igris")
                .passive("Wirst du getroffen, schuldest du Antwort: dein nächster Hieb trifft 70 % härter (3 s).")
                .with(f -> f.hurt((c, st, att, t) -> {
                    st.nextHitUntil = Fx.now() + 60;
                    st.nextHitBonus = Math.max(st.nextHitBonus, 0.70);
                    Effects.burst(c.l(), pos(c).add(0, 1, 0), dust(0xC01020, 1.1f), 8, 0.3, 0);
                }))
                .cast("Gelübde", 20, "Fordere den Gegner vor dir: 6 s lang triffst du ihn 30 % härter, und er hat nur Augen für dich.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 14);
                    if (t == null) return Actives.noTarget(c.p());
                    st.addStack("geluebde", t.getUUID(), 1, 120, 0);
                    if (t instanceof Mob m) m.setTarget(c.p());
                    Moves.hit(c, t, c.pow() * 0.6);
                    Moves.steps(c, 1, 10, 12, i -> {
                        if (t.isAlive()) Effects.ring(c.l(), t.position().add(0, t.getBbHeight() + 0.3, 0), 0.6, dust(0xC01020, 1.3f), 10);
                        return t.isAlive();
                    });
                    Moves.sound(c.l(), t.position(), SoundEvents.BELL_BLOCK, 1f, 0.6f);
                    return true;
                }).flavor("Kein Befehl war je kürzer.");
        GearDb.item("rote_pflicht").with(f -> f.bonus((p, st, v, r) -> st.stack("geluebde", v.getUUID()) > 0 ? 0.30 : 0));

        d = u("winterthron_brust", "Mantel des Winterthrons", GearType.BRUST, Realm.ICE, Rarity.LEGENDAER, Items.DIAMOND_CHESTPLATE, "Fürst des Eispalasts", "baruka")
                .passive("Wer dich trifft, friert. Alle 12 s entlädt sich der Frost als Nova.")
                .with(f -> f.hurt((c, st, att, t) -> {
                    Moves.slow(c, att, 40, 1);
                    if (!st.ready("winter", 240)) return;
                    Moves.later(c, 1, () -> {
                        Moves.nova(c, pos(c), 5, c.pow() * 0.8, 0.4, ParticleTypes.SNOWFLAKE);
                        for (LivingEntity e : Moves.foes(c.p(), pos(c), 5)) Moves.slow(c, e, 50, 4);
                        Moves.sound(c.l(), pos(c), SoundEvents.PLAYER_HURT_FREEZE, 1.2f, 0.6f);
                    });
                })).flavor("Der Sitz war nie das Kalte daran.");
        d.trimMat = net.minecraft.world.item.equipment.trim.TrimMaterials.QUARTZ;
        d.trimPat = net.minecraft.world.item.equipment.trim.TrimPatterns.WARD;

        u("koeniginnenkiefer", "Königinnenkiefer", GearType.AXT, Realm.INSECT, Rarity.LEGENDAER, Items.NETHERITE_AXE, "Herrscher des Ameisennests", "beru")
                .passive("Jeder Sieg nährt: 1,5 % mehr Schaden, bis 18 %. 20 s ohne Sieg, und der Hunger kehrt zurück.")
                .with(f -> f.bonus((p, st, v, r) -> st.on("naehrung") ? 0.015 * st.get("nahrung") : 0)
                        .kill((c, st, v, q) -> {
                            if (!st.on("naehrung")) st.put("nahrung", 0);
                            st.hold("naehrung", 400);
                            st.add("nahrung", 1, 12);
                        }))
                .cast("Verschlingen", 18, "Ein Biss: gegen Ziele unter 30 % Leben dreifach.", (c, st) -> {
                    LivingEntity t = Moves.aim(c.p(), 6);
                    if (t == null) return Actives.noTarget(c.p());
                    boolean weak = t.getHealth() < t.getMaxHealth() * 0.3f;
                    Effects.burst(c.l(), Moves.mid(t), ParticleTypes.DAMAGE_INDICATOR, 14, 0.3, 0.2);
                    Moves.hit(c, t, c.pow() * (weak ? 2.4 : 0.9));
                    if (weak) GearCombat.heal(c.p(), 3);
                    Moves.sound(c.l(), t.position(), SoundEvents.PHANTOM_BITE, 1.2f, 0.5f);
                    return true;
                }).flavor("Das Volk isst zuerst.");

        u("donnerfuerst", "Donnerfürst", GearType.STREITKOLBEN, Realm.INFERNO, Rarity.MYTHISCH, Items.MACE, "Herr des Dämonenschlosses", "baran")
                .passive("Jeder achte Hieb ruft einen Blitz, der alles im Umkreis trifft.")
                .with(f -> f.hit(h -> {
                    if (!h.every("fuerst", 8, 40)) return;
                    Vec3 at = h.v().position();
                    h.later(1, () -> strike(h.c(), at, 3.2, h.pow() * 0.9));
                }))
                .cast("Gewitter", 24, "5 s lang schlagen Blitze in Gegner ringsum ein.", (c, st) -> {
                    Moves.steps(c, 1, 10, 10, i -> {
                        Effects.burst(c.l(), pos(c).add(0, 6, 0), ParticleTypes.CLOUD, 16, 3, 0.01);
                        LivingEntity t = Moves.nearest(c.p(), pos(c).add((c.p().getRandom().nextDouble() - 0.5) * 10, 0, (c.p().getRandom().nextDouble() - 0.5) * 10), 8, Set.of());
                        if (t != null) strike(c, t.position(), 2, c.pow() * 0.5);
                        return true;
                    });
                    return true;
                }).flavor("Erst das Licht, dann der Titel.");

        u("bauplan", "Der letzte Bauplan", GearType.RELIKT, Realm.VOID, Rarity.MYTHISCH, Items.TRIAL_KEY, "Baumeister der Leere", "architect").model("map")
                .passive("Jedes begonnene Set zählt ein Teil mehr.")
                .flavor("Alle Maße stimmen, nur die Welt nicht.");

        u("letzter_funkspruch", "Letzter Funkspruch", GearType.BOGEN, Realm.WRACK, Rarity.LEGENDAER, Items.BOW, "Sternenherz", "wrack_core")
                .passive("Alle 6 s ruft ein Treffer einen Strahl aus dem Orbit.")
                .with(f -> f.hit(h -> {
                    if (!h.ranged() || !h.st().ready("orbitruf", 120)) return;
                    Vec3 at = h.v().position();
                    h.later(16, () -> {
                        Effects.line(h.l(), at.add(0, 14, 0), at, dust(0x52E0FF, 2f), 0.4);
                        Moves.nova(h.c(), at, 3, h.pow() * 1.1, 0.3, ParticleTypes.ELECTRIC_SPARK);
                        Moves.sound(h.l(), at, SoundEvents.BEACON_ACTIVATE, 1f, 1.9f);
                    });
                }))
                .cast("Mayday", 20, "Drei Strahlen fallen nacheinander auf die Stelle, auf die du zielst.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 30);
                    Moves.steps(c, 8, 8, 3, i -> {
                        Vec3 q = at.add((c.p().getRandom().nextDouble() - 0.5) * 2.4, 0, (c.p().getRandom().nextDouble() - 0.5) * 2.4);
                        Effects.line(c.l(), q.add(0, 14, 0), q, dust(0x52E0FF, 2f), 0.4);
                        Moves.nova(c, q, 3.2, c.pow() * 0.8, 0.3, ParticleTypes.ELECTRIC_SPARK);
                        Moves.sound(c.l(), q, SoundEvents.BEACON_ACTIVATE, 1f, 1.9f);
                        return true;
                    });
                    return true;
                }).flavor("Empfangen: ja. Verstanden: nein.");

        u("leviathanrippe", "Leviathanrippe", GearType.SPEER, Realm.TIDE, Rarity.LEGENDAER, Items.NETHERITE_SPEAR, "Leviathan der Tiefe", "tide_leviathan")
                .passive("Je weniger Leben das Ziel noch hat, desto härter triffst du (bis 25 %).")
                .with(f -> f.bonus((p, st, v, r) -> 0.25 * (1 - v.getHealth() / Math.max(1f, v.getMaxHealth()))))
                .cast("Tiefenruf", 20, "Etwas Großes taucht unter dem Ziel auf.", (c, st) -> {
                    Vec3 at = Moves.aimPoint(c.p(), 18);
                    Moves.steps(c, 1, 4, 8, i -> {
                        Effects.ring(c.l(), at, 4, ParticleTypes.SPLASH, 30);
                        if (i < 7) return true;
                        for (int k = 0; k < 5; k++) c.l().sendParticles(dust(0x1F7F8F, 3f), at.x, at.y + k * 0.8, at.z, 14, 1.2 - k * 0.2, 0.3, 1.2 - k * 0.2, 0);
                        Moves.nova(c, at, 4.4, c.pow() * 1.7, 0.4, ParticleTypes.SPLASH);
                        for (LivingEntity e : Moves.foes(c.p(), at, 4.4)) Moves.push(e, at, 0.2, 0.9);
                        Moves.sound(c.l(), at, SoundEvents.ELDER_GUARDIAN_CURSE, 0.6f, 0.6f);
                        return true;
                    });
                    return true;
                }).flavor("Die zwölfte von vierundzwanzig.");

        u("letzte_stunde", "Die letzte Stunde", GearType.RELIKT, Realm.COG, Rarity.LEGENDAER, Items.TRIAL_KEY, "Regent der letzten Stunde", "cog_regent").model("clock")
                .passive("Fällt dein Leben unter 25 %, kriecht für alle Gegner ringsum 4 s lang die Zeit (60 s).")
                .with(f -> f.hurt((c, st, att, t) -> {
                    if (c.p().getHealth() > c.p().getMaxHealth() * 0.25f || !st.ready("stunde", 1200)) return;
                    Moves.say(c.p(), "Die Zeit hält inne", ChatFormatting.GOLD);
                    Moves.sound(c.l(), pos(c), SoundEvents.BELL_RESONATE, 1.4f, 0.5f);
                    Moves.steps(c, 1, 10, 8, i -> {
                        Effects.ring(c.l(), pos(c).add(0, 0.4, 0), 8, dust(0xFFD86B, 1.3f), 44);
                        for (LivingEntity e : Moves.foes(c.p(), pos(c), 8)) Moves.slow(c, e, 20, 4);
                        return true;
                    });
                })).flavor("Sie schlägt nur einmal, aber lange.");

        u("wundmal", "Geteilte Wunde", GearType.SCHWERT, Realm.BLOOD, Rarity.MYTHISCH, Items.NETHERITE_SWORD, "Blutende Heilige", "blood_saint")
                .passive("Ein Drittel jedes Schadens an dir erleidet auch dein letztes Ziel.")
                .with(f -> f.hurt((c, st, att, t) -> {
                    if (st.lastTarget == null || !st.ready("wunde", 6)) return;
                    if (!(c.l().getEntity(st.lastTarget) instanceof LivingEntity e) || e.distanceToSqr(c.p()) > 400) return;
                    double dmg = Math.min(c.pow() * 1.5, t * 0.34);
                    Moves.later(c, 1, () -> {
                        Effects.line(c.l(), pos(c).add(0, 1, 0), Moves.mid(e), dust(0xC2102E, 1.2f), 0.4);
                        Moves.hit(c, e, dmg);
                    });
                }))
                .cast("Stigma", 22, "Gib 20 % deines Lebens: alle Gegner ringsum bluten das Dreifache davon (5 s).", (c, st) -> {
                    float cost = c.p().getHealth() * 0.2f;
                    if (c.p().getHealth() - cost < 2) return false;
                    c.p().setHealth(c.p().getHealth() - cost);
                    double each = Math.min(c.pow() * 0.5, cost * 3 / 5) + c.pow() * 0.1;
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 7)) {
                        Moves.hit(c, e, each);
                        Moves.steps(c, 20, 20, 4, i -> {
                            if (!e.isAlive()) return false;
                            Effects.burst(c.l(), Moves.mid(e), dust(0xB00020, 1.2f), 10, 0.3, 0);
                            Moves.hit(c, e, each);
                            return true;
                        });
                    }
                    Moves.sound(c.l(), pos(c), SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.7f);
                    return true;
                }).flavor("Beide Seiten bitten um Verzeihung.");

        u("pulsschlag", "Pulsschlag", GearType.SCHILD, Realm.TOMB, Rarity.LEGENDAER, Items.SHIELD, "Herz des Titanen", "tomb_heart")
                .passive("Solange du blockst, schlägt jede Sekunde eine Druckwelle nach außen.")
                .with(f -> f.fast((c, st) -> pulse(c, st)).slow((c, st) -> pulse(c, st)))
                .cast("Herzstillstand", 24, "Ein Schlag, dann Stille: Gegner ringsum stehen 2 s still.", (c, st) -> {
                    Moves.nova(c, pos(c), 6, c.pow() * 0.9, 0, dust(0xE8C36A, 1.4f));
                    for (LivingEntity e : Moves.foes(c.p(), pos(c), 6)) Moves.slow(c, e, 40, 6);
                    Moves.sound(c.l(), pos(c), SoundEvents.WARDEN_HEARTBEAT, 2f, 0.5f);
                    return true;
                }).flavor("Noch warm.");

        d = u("stille_sporen_schuhe", "Sporen des stillen Kapitäns", GearType.SCHUHE, Realm.WRACK, Rarity.EPISCH, Items.IRON_BOOTS, "Kapitän der Stille", "wrack_captain")
                .passive("Nach einem Sieg bist du 2 s lang lautlos: Gegner verlieren dich, du läufst schneller (10 s).")
                .with(f -> f.kill((c, st, v, q) -> {
                    if (!st.ready("sporen", 200)) return;
                    Skills.clearAggro(c.p());
                    GearSets.buff(c.p(), MobEffects.SPEED, 60, 1);
                    c.p().addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, true));
                    Effects.burst(c.l(), pos(c).add(0, 0.3, 0), ParticleTypes.POOF, 10, 0.3, 0.02);
                })).flavor("Man hörte ihn nie an Bord kommen.");
        d.trimMat = net.minecraft.world.item.equipment.trim.TrimMaterials.AMETHYST;
        d.trimPat = net.minecraft.world.item.equipment.trim.TrimPatterns.SILENCE;

        u("ebbe_und_flut", "Ebbe und Flut", GearType.DOLCH, Realm.TIDE, Rarity.EPISCH, Items.DIAMOND_SWORD, "Zwillinge der Flut", "tide_twins")
                .passive("Alle 6 s wechselt die Klinge: Flut trifft 22 % härter, Ebbe heilt bei jedem Hieb ein wenig.")
                .with(f -> f.bonus((p, st, v, r) -> flood() ? 0.22 : 0)
                        .hit(h -> { if (!flood()) GearCombat.heal(h.p(), 0.5 * h.tempo()); })
                        .slow((c, st) -> {
                            boolean fl = flood();
                            if (st.get("flutseite") == (fl ? 1 : 2)) return;
                            st.put("flutseite", fl ? 1 : 2);
                            Moves.say(c.p(), fl ? "Flut" : "Ebbe", fl ? ChatFormatting.AQUA : ChatFormatting.GREEN);
                        }))
                .cast("Springflut", 16, "Welle hin, Welle zurück.", (c, st) -> {
                    Vec3 f = Actives.flat(c.p());
                    Moves.crawl(c, f, 10, 2, 1, ParticleTypes.SPLASH, e -> { Moves.hit(c, e, c.pow() * 0.7); Moves.push(e, pos(c), 0.8, 0.25); });
                    Moves.later(c, 14, () -> {
                        for (LivingEntity e : Moves.cone(c.p(), 12, 0.6)) { Moves.hit(c, e, c.pow() * 0.5); Moves.pull(e, pos(c), 1.0, 0.2); }
                        Moves.sound(c.l(), pos(c), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.7f);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 1f);
                    return true;
                }).flavor("Eine gibt, eine nimmt. Frag nicht, welche.");

        u("stundenschlag", "Stundenschlag", GearType.STREITKOLBEN, Realm.COG, Rarity.EPISCH, Items.MACE, "Stundenglocke", "cog_bell")
                .passive("Jeder zwölfte Hieb schlägt die Stunde: alles ringsum wird getroffen und gebremst.")
                .with(f -> f.hit(h -> {
                    if (!h.every("stunde12", 12, 60)) return;
                    h.later(1, () -> {
                        Moves.nova(h.c(), pos(h.c()), 5, h.pow() * 1.2, 0.3, ParticleTypes.WAX_ON);
                        for (LivingEntity e : Moves.foes(h.p(), pos(h.c()), 5)) Moves.slow(h.c(), e, 60, 2);
                        Moves.sound(h.l(), pos(h.c()), SoundEvents.BELL_BLOCK, 2f, 0.5f);
                    });
                }))
                .cast("Viertelstunde", 12, "Ein Glockenschlag nach vorn.", (c, st) -> {
                    for (LivingEntity e : Moves.cone(c.p(), 7, 0.5)) { Moves.hit(c, e, c.pow() * 0.9); Moves.push(e, pos(c), 0.6, 0.2); }
                    c.l().sendParticles(ParticleTypes.SONIC_BOOM, pos(c).x + c.p().getLookAngle().x * 2, pos(c).y + 1.2, pos(c).z + c.p().getLookAngle().z * 2, 1, 0, 0, 0, 0);
                    Moves.sound(c.l(), pos(c), SoundEvents.BELL_BLOCK, 1.4f, 0.8f);
                    return true;
                }).flavor("Pünktlich zum Einschlag.");

        d = u("wasserspeier_helm", "Fratze des Portals", GearType.HELM, Realm.BLOOD, Rarity.EPISCH, Items.NETHERITE_HELMET, "Wächter des Portals", "blood_gargoyle")
                .passive("Sind drei oder mehr Gegner nah, nimmst du 8 % weniger Schaden und stichst 8 % härter zu.")
                .with(f -> f.slow((c, st) -> st.put("fratze", Moves.foes(c.p(), pos(c), 5).size() >= 3 ? 1 : 0))
                        .reduce((p, st) -> st.get("fratze") > 0 ? 0.08 : 0).bonus((p, st, v, r) -> st.get("fratze") > 0 ? 0.08 : 0))
                .flavor("Speit nur noch Widerworte.");
        d.trimMat = net.minecraft.world.item.equipment.trim.TrimMaterials.REDSTONE;
        d.trimPat = net.minecraft.world.item.equipment.trim.TrimPatterns.HOST;

        u("zwoelftes_siegel", "Das zwölfte Siegel", GearType.STAB, Realm.TOMB, Rarity.EPISCH, Items.GOLDEN_SWORD, "Wesir der zwölf Siegel", "tomb_vizier").model("blaze_rod")
                .passive("Hiebe brennen Siegel ein. Das sechste bricht und trifft alle mit Siegel.")
                .with(f -> f.hit(h -> {
                    int n = h.st().addStack("siegel", h.v().getUUID(), 6, 160, 9);
                    Effects.ring(h.l(), Moves.mid(h.v()), 0.5 + n * 0.08, dust(0xE8C36A, 0.9f), 4 + n * 2);
                    if (n < 6 || !h.st().ready("siegelbruch", 40)) return;
                    Vec3 at = h.v().position();
                    h.later(1, () -> {
                        for (LivingEntity e : Moves.foes(h.p(), at, 10)) {
                            int k = h.st().stack("siegel", e.getUUID());
                            if (k == 0) continue;
                            h.st().clearStack("siegel", e.getUUID());
                            Moves.hit(h.c(), e, h.pow() * 0.2 * k);
                        }
                        Moves.sound(h.l(), at, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 0.6f);
                    });
                }))
                .cast("Siegelkreis", 16, "Zwölf Siegel kreisen 5 s um dich und brennen sich ein.", (c, st) ->  {
                    Moves.orbit(c, 100, 3, 12, dust(0xE8C36A, 1.1f), 20, e -> {
                        Moves.hit(c, e, c.pow() * 0.25);
                        st.addStack("siegel", e.getUUID(), 6, 160, 0);
                    });
                    Moves.sound(c.l(), pos(c), SoundEvents.ENCHANTMENT_TABLE_USE, 1.2f, 1.4f);
                    return true;
                }).flavor("Elf waren schon gebrochen.");

        u("deichsel", "Deichsel des Streitwagens", GearType.SPEER, Realm.TOMB, Rarity.EPISCH, Items.DIAMOND_SPEAR, "Streitwagen des Titanen", "tomb_chariot")
                .passive("Aus vollem Lauf triffst du 25 % härter und stößt zurück.")
                .with(f -> f.bonus((p, st, v, r) -> p.isSprinting() ? 0.25 : 0).hit(h -> { if (h.p().isSprinting()) Moves.push(h.v(), pos(h.c()), 0.6, 0.2); }))
                .cast("Überrollen", 16, "Rase nach vorn und walze alles nieder.", (c, st) -> {
                    Moves.ram(c, 2.0, 14, c.pow() * 1.1, dust(0xE8C36A, 1.3f));
                    Moves.sound(c.l(), pos(c), SoundEvents.RAVAGER_ROAR, 0.8f, 1.2f);
                    return true;
                }).move().flavor("Vier Pferde, kein Zügel.");

        u("namenlos", "Namenlos", GearType.DOLCH, null, Rarity.LEGENDAER, Items.NETHERITE_SWORD, "Jäger im Labyrinth", "maze_hunter")
                .passive("Wer dich nicht im Auge hat, nimmt 35 % mehr Schaden.")
                .with(f -> f.bonus((p, st, v, r) -> v instanceof Mob m && m.getTarget() != p ? 0.35 : 0))
                .cast("Vergessen", 20, "4 s lang erinnert sich niemand an dich. Dein nächster Hieb trifft 60 % härter.", (c, st) -> {
                    c.p().addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0, false, false, true));
                    Skills.clearAggro(c.p());
                    st.nextHitUntil = Fx.now() + 100;
                    st.nextHitBonus = 0.6;
                    Effects.burst(c.l(), pos(c).add(0, 1, 0), ParticleTypes.SQUID_INK, 24, 0.5, 0.03);
                    Moves.sound(c.l(), pos(c), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.5f);
                    return true;
                }).flavor("Der Griff trug einmal eine Gravur.");
    }

    /** Wechsel fuer alle gleich: 6 s Flut, 6 s Ebbe. */
    private static boolean flood() { return Fx.now() / 120 % 2 == 0; }

    private static void pulse(Ctx c, GearState st) {
        if (!c.p().isBlocking() || GearCombat.shield(c.p()) == null || !GearCombat.shield(c.p()).def().id.equals("pulsschlag") || !st.ready("puls", 20)) return;
        Moves.nova(c, pos(c), 3.4, c.pow() * 0.22, 0.4, dust(0xE8C36A, 1.1f));
        Moves.sound(c.l(), pos(c), SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1f);
    }

    /** Sichtbarer Blitz aus Partikeln, kein Wesen, kein Feuer. */
    private static void strike(Ctx c, Vec3 at, double r, double dmg) {
        Effects.line(c.l(), at.add(0, 9, 0), at, ParticleTypes.ELECTRIC_SPARK, 0.2);
        Moves.nova(c, at, r, dmg, 0.3, ParticleTypes.ELECTRIC_SPARK);
        Moves.sound(c.l(), at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.2f);
    }
}
