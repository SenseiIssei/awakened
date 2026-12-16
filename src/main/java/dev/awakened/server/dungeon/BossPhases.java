package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearData;
import dev.awakened.server.gear.GearItem;
import dev.awakened.server.gear.GearType;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Brightness;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Waffenphasen der Bosse ab Rang D: eine Weile wirkt nur Nahkampf, nur
 * Geschoss und Zauber, nur Axt und Streitkolben, oder gar nichts, bis die
 * Siegel am Boden gebrochen sind. Jede Phase endet von selbst, niemand
 * braucht also die passende Waffe.
 */
final class BossPhases {
    private BossPhases() {}

    enum Phase {
        NAH("Nur Nahkampf", Items.IRON_SWORD, 0xFF4040, ChatFormatting.RED),
        FERN("Nur Geschosse", Items.BOW, 0x50E060, ChatFormatting.GREEN),
        WUCHT("Nur Äxte und Streitkolben", Items.MACE, 0xFFB030, ChatFormatting.GOLD),
        SIEGEL("Brecht die Siegel", Items.END_CRYSTAL, 0xB060FF, ChatFormatting.LIGHT_PURPLE);

        final String title;
        final Item icon;
        final int rgb;
        final ChatFormatting color;
        Phase(String title, Item icon, int rgb, ChatFormatting color) { this.title = title; this.icon = icon; this.rgb = rgb; this.color = color; }
    }

    static final int WARN = 40, LASTS = 170, SEALS = 440;

    static final class Seal {
        final Vec3 at;
        int hold;
        boolean broken;
        Seal(Vec3 at) { this.at = at; }
    }

    static final class Run {
        final Tracked t;
        final Harder h;
        Phase phase, last;
        long next, start, until;
        final List<Seal> seals = new ArrayList<>();
        final Map<UUID, Long> told = new HashMap<>();
        private Display.ItemDisplay icon;
        private Display.TextDisplay text;

        Run(Tracked t, Harder h) {
            this.t = t;
            this.h = h;
            next = t.age + 320 + t.level().getRandom().nextInt(120);
        }

        boolean active() { return phase != null && t.age >= start; }

        private List<ServerPlayer> near() { return t.level().getPlayers(p -> p.distanceToSqr(t.mob) < 48 * 48); }

        /** Phase ankuendigen; sie wirkt erst nach WARN Ticks. */
        void begin(Phase p) {
            end(false);
            phase = p;
            start = t.age + WARN;
            until = start + (p == Phase.SIEGEL ? SEALS : LASTS);
            show();
            for (ServerPlayer q : near()) {
                Msg.title(q, Msg.t(p.title, p.color, ChatFormatting.BOLD), Msg.t("gleich", ChatFormatting.GRAY), 4, 40, 10);
                Msg.privateSound(q, SoundEvents.BEACON_ACTIVATE, 0.9f, 0.6f);
            }
            if (p == Phase.SIEGEL) {
                int n = Math.min(5, 3 + h.in.rank.ordinal() / 4);
                double off = h.r.nextDouble() * Math.PI * 2;
                for (int i = 0; i < n; i++) {
                    Vec3 at = null;
                    for (int k = 0; k < 10 && at == null; k++) {
                        double a = off + Math.PI * 2 * i / n + k * 0.25, d = 8 - k * 0.5;
                        at = h.ground(t.mob.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
                    }
                    if (at != null) seals.add(new Seal(at));
                }
                // Kein Platz fuer Siegel: dann eben Nahkampf.
                if (seals.isEmpty()) begin(Phase.NAH);
            }
        }

        private void show() {
            ServerLevel l = t.level();
            icon = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
            if (icon != null) {
                icon.setItemStack(new ItemStack(phase.icon));
                icon.setBillboardConstraints(Display.BillboardConstraints.CENTER);
                icon.setBrightnessOverride(new Brightness(15, 15));
                icon.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.5f, 1.5f, 1.5f), new Quaternionf()));
                icon.setGlowingTag(true);
                icon.setGlowColorOverride(phase.rgb);
                icon.setViewRange(3f);
                icon.setPosRotInterpolationDuration(2);
                icon.addTag("fs_deko");
            }
            place();
            if (icon != null) l.addFreshEntity(icon);
            text = Harder.text(l, t.mob.position().add(0, t.mob.getBbHeight() + 2.3, 0), Msg.t(phase.title, phase.color, ChatFormatting.BOLD));
            if (text != null) text.setPosRotInterpolationDuration(2);
        }

        private void place() {
            double y = t.mob.getY() + t.mob.getBbHeight() + 1.3;
            if (icon != null) icon.setPos(t.mob.getX(), y, t.mob.getZ());
            if (text != null) text.setPos(t.mob.getX(), y + 0.9, t.mob.getZ());
        }

        void end(boolean say) {
            if (icon != null) icon.discard();
            if (text != null) text.discard();
            icon = null;
            text = null;
            seals.clear();
            told.clear();
            if (phase != null) last = phase;
            phase = null;
            next = t.age + Math.max(260, 460 - 25 * h.in.rank.ordinal()) + t.level().getRandom().nextInt(80);
            if (say) for (ServerPlayer q : near()) Msg.actionbar(q, Msg.t("Alles wirkt wieder.", ChatFormatting.GREEN));
        }

        void tick() {
            if (phase == null) {
                if (t.age < next || t.hpFrac() >= 1 || t.hpFrac() < 0.05) return;
                if (Boolean.TRUE.equals(t.mem.get("shield")) || Boolean.TRUE.equals(t.mem.get("ward"))) { next = t.age + 40; return; }
                Phase p;
                do p = Phase.values()[h.r.nextInt(Phase.values().length)]; while (p == last);
                begin(p);
                return;
            }
            place();
            if (t.age == start) for (ServerPlayer q : near()) {
                Msg.title(q, Msg.t(phase.title, phase.color, ChatFormatting.BOLD), Component.empty(), 2, 25, 8);
                Msg.privateSound(q, SoundEvents.ANVIL_LAND, 0.5f, 1.4f);
            }
            if (t.age % 6 == 0) Effects.ring(t.level(), t.mob.position().add(0, 0.2, 0), t.mob.getBbWidth() * 0.6 + 0.8, Effects.dust(phase.rgb, t.age < start ? 0.8f : 1.6f), 20);
            if (phase == Phase.SIEGEL && t.age >= start) seals();
            if (phase != null && t.age >= until) {
                if (phase == Phase.SIEGEL) t.mob.heal(t.mob.getMaxHealth() * 0.03f);
                end(true);
            }
        }

        private void seals() {
            ServerLevel l = t.level();
            boolean all = true;
            for (Seal s : seals) {
                if (s.broken) continue;
                boolean on = false;
                for (ServerPlayer p : near()) on |= !p.isSpectator() && p.position().distanceToSqr(s.at) < 1.7 * 1.7;
                s.hold = on ? s.hold + 1 : Math.max(0, s.hold - 1);
                if (t.age % 5 == 0) {
                    Effects.ring(l, s.at, 1.5, Effects.dust(on ? 0xFFFFFF : 0xB060FF, 1.4f), 18);
                    for (double y = 0; y < 5; y += 0.7) l.sendParticles(ParticleTypes.END_ROD, s.at.x, s.at.y + y, s.at.z, 1, 0.03, 0.1, 0.03, 0);
                }
                if (t.age % 10 == 0) Effects.line(l, s.at.add(0, 1, 0), t.mob.position().add(0, t.mob.getBbHeight() / 2, 0), Effects.dust(0xB060FF, 0.7f), 1.2);
                if (s.hold >= 25) {
                    s.broken = true;
                    Effects.burst(l, s.at.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40, 0.5, 0.2);
                    l.playSound(null, s.at.x, s.at.y, s.at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.4f, 0.7f);
                } else all = false;
            }
            if (!all) return;
            // Alle gebrochen: der Boss taumelt.
            t.mem.put("stun", t.age + 80);
            Effects.sound(l, t.mob, SoundEvents.RAVAGER_STUNNED, 1.4f, 0.8f);
            end(true);
        }
    }

    static final Map<UUID, Run> RUNS = new HashMap<>();

    static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            Run r = RUNS.get(e.getUUID());
            if (r == null || !r.active() || amount > 1e6f || src.getEntity() == null || allowed(r.phase, src)) return true;
            ServerPlayer p = Hooks.killer(src);
            if (p != null) {
                long now = Tasks.tick;
                if (r.told.getOrDefault(p.getUUID(), 0L) <= now) {
                    r.told.put(p.getUUID(), now + 20);
                    Msg.actionbar(p, Msg.t(r.phase.title, r.phase.color, ChatFormatting.BOLD));
                    Msg.privateSound(p, SoundEvents.SHIELD_BLOCK.value(), 0.6f, 0.7f);
                }
            }
            return false;
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> RUNS.clear());
    }

    /** Wirkt dieser Schaden in dieser Phase? Zauber und Diener auf Abstand zaehlen als Geschoss. */
    static boolean allowed(Phase ph, DamageSource src) {
        Entity d = src.getDirectEntity(), e = src.getEntity();
        boolean shot = src.is(DamageTypeTags.IS_PROJECTILE), melee = !shot && d == e && e instanceof LivingEntity;
        return switch (ph) {
            case NAH -> melee;
            case FERN -> !melee;
            case WUCHT -> melee && heavy(src.getWeaponItem() != null && !src.getWeaponItem().isEmpty() ? src.getWeaponItem() : ((LivingEntity) e).getMainHandItem());
            case SIEGEL -> false;
        };
    }

    static boolean heavy(ItemStack s) {
        if (s.is(ItemTags.AXES) || s.is(Items.MACE)) return true;
        GearItem g = GearData.read(s);
        return g != null && (g.def().type == GearType.AXT || g.def().type == GearType.STREITKOLBEN);
    }

    static void tick() {
        for (Tracked t : Mobs.all()) {
            if (!t.spec.boss || t.mob.level().dimension() != Instances.DUNGEON || RUNS.containsKey(t.mob.getUUID())) continue;
            if (!Cfg.I.gates.bossPhases || t.rank.ordinal() < Rank.D.ordinal() || t.age < 20 || t.mob.entityTags().contains("fs_hunter") || !Harder.boss(t.mob)) continue;
            Harder h = Harder.of(t.mob);
            if (h != null) RUNS.put(t.mob.getUUID(), new Run(t, h));
        }
        if (RUNS.isEmpty()) return;
        for (Run r : new ArrayList<>(RUNS.values())) {
            if (!r.t.mob.isAlive() || Mobs.get(r.t.mob) != r.t || r.h.in.closed) {
                r.end(false);
                RUNS.remove(r.t.mob.getUUID());
                continue;
            }
            try { r.tick(); } catch (Exception e) { Awakened.LOG.error("[Dungeon] Waffenphase", e); }
        }
    }
}
