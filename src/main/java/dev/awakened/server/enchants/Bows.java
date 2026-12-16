package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;

/** Bogen-Verzauberungen beim Einschlag im Block und die Angel. */
public final class Bows {
    private Bows() {}

    /** Gluecksfang: Anzahl zusaetzlicher Wuerfe auf die Angel-Beute. Jeder fuenfte Extra-Fang ist ein Schwarm (drei). */
    public static int extraCatch(Player owner, ItemStack rod) {
        if (!Cfg.I.enchants.enabled || !(owner instanceof ServerPlayer p)) return 0;
        int lv = EData.held(rod).getOrDefault(Ench.ANGLER, 0);
        if (lv <= 0 || !Combat.chance(p, 0.1 + 0.15 * lv)) return 0;
        Procs.hit(p, Ench.ANGLER);
        boolean swarm = PState.of(p).charged(Ench.ANGLER, 5);
        Vec3 c = p.fishing != null ? p.fishing.position() : p.position();
        ServerLevel l = p.level();
        Fx.helix(l, c, swarm ? 1.4 : 0.7, 1.4, ParticleTypes.SPLASH, swarm ? 60 : 24, 0);
        Fx.at(l, ParticleTypes.FISHING, c, swarm ? 30 : 10, 0.6, 0.1);
        Fx.snd(l, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 0.8f, swarm ? 0.7f : 1.3f);
        if (swarm) Msg.actionbar(p, Msg.t("Ein ganzer Schwarm!", ChatFormatting.AQUA, ChatFormatting.BOLD));
        return swarm ? 3 : 1;
    }

    public static void hitBlock(AbstractArrow arrow, BlockHitResult hit) {
        if (!Cfg.I.enchants.enabled || !(arrow.level() instanceof ServerLevel l)) return;
        if (!(arrow.getOwner() instanceof ServerPlayer p) || arrow.entityTags().contains("fs_boom")) return;
        if (arrow.entityTags().contains(Arrows.FAN)) return;
        try {
            Arrows.hitBlock(arrow, hit, p);
            ItemStack w = arrow.getWeaponItem();
            if (w == null) return;
            EnumMap<Ench, Integer> m = EData.held(w);
            if (m.isEmpty()) return;
            // Nur der erste Einschlag zaehlt, nicht das Nachrutschen.
            arrow.addTag("fs_boom");
            Vec3 c = hit.getLocation();
            int ea = m.getOrDefault(Ench.EXPLOSIVE_ARROWS, 0);
            if (ea > 0 && Combat.chance(p, 0.05 + 0.1 * ea)) Shots.bomb(l, p, c, ea);
            int cr = m.getOrDefault(Ench.CRYSTAL_ARROWS, 0);
            if (cr > 0 && Combat.chance(p, 0.2 * cr)) Shots.crystal(l, p, c.add(hit.getDirection().getUnitVec3().scale(0.15)), cr);
            int ra = m.getOrDefault(Ench.RETURN_ARROW, 0);
            if (ra > 0) Arrows.comeBack(arrow, p, ra);
        } catch (Exception e) {
            Awakened.LOG.error("Pfeil im Block", e);
        }
    }
}
