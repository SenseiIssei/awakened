package dev.awakened.server.gear;

import dev.awakened.server.gear.Moves.Ctx;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Lichtschwinge: goettliche Engelsruestung mit Heiligenschein und Federfluegeln.
 * Faellt nirgends; kommt aus Goetter- und SSS-Kisten oder aus der Goetterschmiede.
 */
public final class GearEngel {
    private GearEngel() {}

    public static final String SET = "lichtschwinge";
    private static final int GOLD = 0xFFE27A, WEISS = 0xFFF8E8;

    static void register() {
        SetDef s = GearDb.set(SET, "Lichtschwinge", null, Rarity.GOETTLICH, GearDb.NETHERITE, -1, TrimMaterials.GOLD, TrimPatterns.FLOW,
                "Strahlenkranz", "Schwingenharnisch", "Lichtschienen", "Lichtschritte",
                "Segen: Alle 5 s heilen du und Mitspieler im Umkreis von 8 Blöcken um 2 Leben. Gegen Untote +20 % Schaden.",
                "Lichtspeer: Jeder fünfte Treffer ruft einen Speer aus Licht vom Himmel auf das Ziel. Auferstehung: Unter 25 % Leben hüllen dich einmal je 3 Minuten Flügel aus Licht ein: du heilst auf 60 %, bist 3 s fast unverwundbar und stößt Gegner im Umkreis von 6 Blöcken geblendet zurück.",
                "Wer sie trägt, wirft keinen Schatten.");
        for (GearDef d : s.pieces) d.admin().god(1.8);

        s.fx2.bonus((p, st, v, r) -> v != null && v.is(EntityTypeTags.UNDEAD) ? 0.20 : 0)
                .slow((c, st) -> {
                    ServerPlayer p = c.p();
                    Vec3 at = p.position();
                    c.l().sendParticles(Effects.dust(GOLD, 0.9f), at.x, at.y + 2.25, at.z, 3, 0.22, 0.02, 0.22, 0);
                    if (!st.ready("lw_segen", 100)) return;
                    for (ServerPlayer q : c.l().getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(p) < 64)) {
                        q.heal(2f);
                        c.l().sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX(), q.getY() + 1, q.getZ(), 4, 0.3, 0.4, 0.3, 0);
                    }
                });

        s.fx4.hit(h -> {
            if (!h.every("lw_speer", 5, 40)) return;
            LivingEntity v = h.v();
            spear(h.c(), v);
            Moves.sound(h.l(), v.position(), SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.6f);
            Effects.burst(h.l(), Moves.mid(v), ParticleTypes.END_ROD, 24, 0.5, 0.06);
            for (LivingEntity e : Moves.foes(h.p(), v.position(), 2.5)) Moves.hit(h.c(), e, h.pow() * 0.9);
        }).hurt((c, st, att, taken) -> {
            ServerPlayer p = c.p();
            if (p.getHealth() > p.getMaxHealth() * 0.25f || !st.ready("lw_auf", 3600)) return;
            p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.6f));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
            Vec3 at = p.position();
            Moves.say(p, "Auferstehung", ChatFormatting.YELLOW);
            Moves.sound(c.l(), at, SoundEvents.TOTEM_USE, 0.6f, 1.3f);
            Moves.sound(c.l(), at, SoundEvents.BEACON_ACTIVATE, 1f, 1.5f);
            Effects.burst(c.l(), at.add(0, 1.2, 0), ParticleTypes.END_ROD, 80, 1.0, 0.12);
            Effects.ring(c.l(), at.add(0, 0.2, 0), 6, Effects.dust(WEISS, 1.8f), 56);
            halo(c, 60);
            for (LivingEntity e : Moves.foes(p, at, 6)) {
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                Moves.push(e, at, 1.2, 0.4);
            }
        });
    }

    /** Lichtspeer: eine helle Saeule faellt vom Himmel auf das Ziel. */
    private static void spear(Ctx c, LivingEntity v) {
        Vec3 top = v.position().add(0, 7, 0);
        Display d = PrunkFx.block(c, top, Blocks.END_ROD, 0.22, 2.4, 0.22, 16);
        if (d == null) return;
        Moves.later(c, 1, () -> Deko.move(d, v.position()));
        Display glow = PrunkFx.block(c, v.position(), Blocks.GLOWSTONE, 1.2, 0.05, 1.2, 14);
        if (glow != null) Moves.later(c, 2, () -> PrunkFx.shape(glow, 2.2, 0.05, 2.2, new org.joml.Quaternionf(), 6));
    }

    /** Heiligenschein aus Gold, der ueber dem Kopf kreist, und zwei Lichtfluegel. */
    private static void halo(Ctx c, int ticks) {
        List<Display> ds = new ArrayList<>();
        for (int i = 0; i < 10; i++) { Display d = PrunkFx.block(c, c.p().position(), Blocks.GOLD_BLOCK, 0.14, 0.06, 0.14, ticks + 10); if (d != null) ds.add(d); }
        Display wl = PrunkFx.block(c, c.p().position(), Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE), 1.6, 1.1, 0.06, ticks + 10);
        Display wr = PrunkFx.block(c, c.p().position(), Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE), 1.6, 1.1, 0.06, ticks + 10);
        int rings = ds.size();
        if (wl != null) ds.add(wl);
        if (wr != null) ds.add(wr);
        if (ds.isEmpty()) return;
        PrunkFx.run(c, ds, 2, ticks / 2, k -> {
            ServerPlayer p = c.p();
            Vec3 o = p.position();
            for (int i = 0; i < rings; i++) Deko.move(ds.get(i), PrunkFx.around(o, k * 0.15 + i * Math.PI * 2 / rings, 0.42, 2.25));
            Vec3 back = Vec3.directionFromRotation(0, p.getYRot()).scale(-0.35);
            Vec3 side = PrunkFx.side(Vec3.directionFromRotation(0, p.getYRot()));
            double flap = Math.sin(k * 0.4) * 0.15;
            if (rings < ds.size()) Deko.move(ds.get(rings), o.add(back).add(side.scale(0.95)).add(0, 0.9 + flap, 0));
            if (rings + 1 < ds.size()) Deko.move(ds.get(rings + 1), o.add(back).add(side.scale(-0.95)).add(0, 0.9 + flap, 0));
            return true;
        }, null);
    }
}
