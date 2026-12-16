package dev.awakened.server.gear;

import dev.awakened.server.mobs.Effects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;

/**
 * Wabenwacht: Ruestung aus dem Wabenreich (wabe/Wabenreich), nur dort zu finden
 * (Wachsritter, Wabenmutter). Aussehen: art/ruestung_satz_l.py.
 */
final class GearWabe {
    private GearWabe() {}

    static void register() {
        SetDef s = GearDb.set("wabenwacht", "Wabenwacht", Realm.WABE, Rarity.EPISCH, GearDb.GOLD, -1, TrimMaterials.RESIN, TrimPatterns.FLOW,
                "Wabenhelm", "Wabenharnisch", "Wachsschienen", "Honigtreter",
                "Honig klebt: wer dich im Nahkampf trifft, wird 2 s langsamer.",
                "Jeder fünfte Treffer schickt einen Stachelschwarm auf bis zu drei Gegner um das Ziel (Gift). Im Wabenreich nimmst du 10 % weniger Schaden.",
                "Wer die Waben bewacht, wird selbst ein wenig süß.");
        s.fx2.hurt((c, st, att, taken) -> {
            if (att == null || att.distanceToSqr(c.p()) > 16 || !st.ready("honig", 80)) return;
            Moves.slow(c, att, 40, 1);
            Effects.burst(c.l(), Moves.mid(att), ParticleTypes.LANDING_HONEY, 8, 0.3, 0);
            Moves.sound(c.l(), att.position(), SoundEvents.HONEY_BLOCK_SLIDE, 1f, 0.9f);
        });
        s.fx4.hit(h -> {
            if (!h.every("schwarm", 5, 12)) return;
            Vec3 at = h.v().position();
            int n = 0;
            for (LivingEntity e : Moves.foes(h.p(), at, 5)) {
                if (n++ >= 3) break;
                Effects.line(h.l(), Moves.mid(h.p()), Moves.mid(e), Effects.dust(0xF2C23A, 0.9f), 0.5);
                Moves.hit(h.c(), e, h.pow() * 0.3);
                Moves.effect(h.c(), e, MobEffects.POISON, 60, 0);
            }
            if (n > 0) Moves.sound(h.l(), at, SoundEvents.BEE_LOOP_AGGRESSIVE, 1f, 1.2f);
        }).reduce((p, st) -> p.level().dimension() == dev.awakened.server.wabe.Wabenreich.REICH ? 0.10 : 0);
    }
}
