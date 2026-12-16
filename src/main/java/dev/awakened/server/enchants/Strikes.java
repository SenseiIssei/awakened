package dev.awakened.server.enchants;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

/** Gemeinsame Bausteine des Kampfs (Boss-Erkennung, Stoesse) und alles, was bei einem Sieg passiert. */
final class Strikes {
    private Strikes() {}

    // ---------------------------------------------------------------- Ziele

    /** Elite-Gegner und Bosse: eigene Mobs und die grossen aus Vanilla. */
    static boolean giant(LivingEntity v) {
        Tracked t = Mobs.get(v);
        if (t != null) return t.spec.boss || t.spec.elite;
        return boss(v);
    }

    static boolean boss(LivingEntity v) {
        Tracked t = Mobs.get(v);
        if (t != null && t.spec.boss) return true;
        String id = Mobs.tagValue(v, "fs_id:");
        if (id != null && Mobs.SPECS.containsKey(id) && Mobs.SPECS.get(id).boss) return true;
        return v.entityTags().contains("fs_boss") || v instanceof EnderDragon || v instanceof WitherBoss
                || v instanceof Warden || v instanceof ElderGuardian;
    }

    /** Berserker: gilt fuer Nahkampf und Pfeile. Die Aura dazu steht in Auras. */
    static float berserk(ServerPlayer p, float a) {
        int b = Worn.lvl(p, Ench.BERSERK);
        if (b <= 0) return a;
        float missing = 1 - Math.max(0, Math.min(1, p.getHealth() / Math.max(1f, p.getMaxHealth())));
        return a * (1 + 0.12f * b * missing);
    }

    // ---------------------------------------------------------------- Stoesse

    static double kbResist(LivingEntity e) { return e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE); }

    static void push(LivingEntity e, Vec3 from, double power, double up) {
        double f = 1 - Math.min(1, kbResist(e));
        if (f <= 0) return;
        Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
        Vec3 n = d.lengthSqr() < 1e-4 ? Vec3.ZERO : d.normalize().scale(power * f);
        move(e, n.add(0, up * f, 0));
    }

    static void move(Entity e, Vec3 add) {
        e.setDeltaMovement(e.getDeltaMovement().add(add));
        e.needsSync = true;
        if (e instanceof ServerPlayer) e.syncVelocity = true;
    }

    /** Spieler auf eine feste Geschwindigkeit bringen (Doppelsprung, Flugstoss). */
    static void launch(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.needsSync = true;
        p.syncVelocity = true;
        p.resetFallDistance();
    }

    static void shockwave(ServerLevel l, ServerPlayer p, Vec3 c, double r, float dmg) {
        for (int i = 1; i <= 3; i++) Effects.ring(l, c, r * i / 3, ParticleTypes.CLOUD, 12 + 8 * i);
        l.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
        Fx.snd(l, c, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.4f);
        for (LivingEntity e : Combat.around(l, c, r, p)) {
            Combat.zap(l, p, e, dmg);
            push(e, p.position(), 0.8, 0.35);
        }
    }

    // ---------------------------------------------------------------- Siege

    /** `chained`: der Sieg kam selbst aus Zusatzschaden, Flaechen-Ketten bleiben dann aus. */
    static void kill(ServerLevel l, ServerPlayer p, LivingEntity v, DamageSource src, EnumMap<Ench, Integer> m, boolean chained) {
        int hh = m.getOrDefault(Ench.HEADHUNTER, 0);
        if (hh > 0 && Combat.chance(p, (v instanceof Player ? 0.1 : 0.03) * hh)) head(l, p, v, hh);
        if (!Combat.foe(p, v)) return;

        souls(l, v);
        wornKill(l, p, v);
        markJump(l, p, v);

        int sr = m.getOrDefault(Ench.SOUL_REAPER, 0);
        if (sr > 0) bindSoul(l, p, v, sr);

        int sc = m.getOrDefault(Ench.SCAVENGER, 0);
        if (sc > 0 && v instanceof Mob mob && !boss(v) && !v.isBaby() && l.getGameRules().get(GameRules.MOB_DROPS) && Combat.chance(p, 0.1 * sc)) {
            Optional<ResourceKey<LootTable>> table = mob.getLootTable();
            if (table.isPresent()) {
                Procs.hit(p, Ench.SCAVENGER);
                v.dropFromLootTable(l, src, true, table.get());
                Fx.times(1, 2, 6, i -> Fx.at(l, Fx.item(Items.GOLD_NUGGET), v.position().add(0, 0.5 + i * 0.3, 0), 8, 0.1, 0.15));
                Fx.snd(l, v.position(), SoundEvents.VAULT_EJECT_ITEM, 1f, 1.2f);
            }
        }

        int dn = m.getOrDefault(Ench.DEATH_NOVA, 0);
        if (dn > 0 && !chained && Combat.ready(p, "nova", 15)) nova(l, p, v, dn);
    }

    /** Seelensog: jede Seele fliegt zu dem, der sie rufen kann. */
    private static void souls(ServerLevel l, LivingEntity v) {
        if (!(v instanceof Mob)) return;
        for (ServerPlayer q : l.getPlayers(x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(v) < 12 * 12)) {
            int so = Worn.lvl(q, Ench.SOUL_SIPHON);
            if (so <= 0 || !Combat.foe(q, v)) continue;
            Procs.hit(q, Ench.SOUL_SIPHON);
            Orbs.fly(q, Ench.SOUL_SIPHON, v, Items.SOUL_LANTERN, ParticleTypes.SOUL, true, g -> {
                float want = 0.5f + 0.5f * so;
                if (Orbs.heal(g, want) > 0.01f) return;
                // Schon heil: Seelenflamme, die den naechsten Angreifer trifft (Aegis).
                PState s = PState.of(g);
                if (s.get(Ench.SOUL_SIPHON) >= 3) return;
                s.set(Ench.SOUL_SIPHON, s.get(Ench.SOUL_SIPHON) + 1);
                int id = s.get(Ench.SOUL_SIPHON);
                Deko.orbit(g, Ench.SOUL_SIPHON, new ItemStack(Items.SOUL_LANTERN), id, 3, 1.1, 1.6, 0.08, 0.5f, 1200,
                        d -> PState.of(g).get(Ench.SOUL_SIPHON) >= id);
            });
        }
    }

    private static void wornKill(ServerLevel l, ServerPlayer p, LivingEntity v) {
        EnumMap<Ench, Integer> w = Worn.of(p);
        if (w.isEmpty()) return;
        PState s = PState.of(p);

        int im = w.getOrDefault(Ench.IMPLANTS, 0);
        if (im > 0 && s.get(Ench.IMPLANTS) < 3 * im) {
            s.set(Ench.IMPLANTS, s.get(Ench.IMPLANTS) + 1);
            Effects.line(l, v.position().add(0, 0.3, 0), p.position().add(0, 0.5, 0), Fx.dust(0x7A5230, 0.9f), 0.4);
        }

        if (w.containsKey(Ench.PET_WHISPER)) {
            s.t(Ench.PET_WHISPER, Tasks.tick + 100);
            Procs.hit(p, Ench.PET_WHISPER);
            Fx.at(l, ParticleTypes.NOTE, p.position().add(0, 2.2, 0), 5, 0.4, 0.5);
            Fx.snd(l, p.position(), SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1f, 1.3f);
        }

        int th = w.getOrDefault(Ench.THIRST, 0);
        if (th > 0) {
            Fx.at(l, ParticleTypes.ENCHANT, p.position().add(0, 2, 0), 12, 0.4, 0.4);
            if (s.charged(Ench.THIRST, 5)) {
                Procs.hit(p, Ench.THIRST);
                Msg.actionbar(p, Msg.t("Erleuchtung!", ChatFormatting.YELLOW, ChatFormatting.BOLD));
                Fx.helix(l, p.position(), 1, 2.4, ParticleTypes.ENCHANT, 40, 0);
                Fx.snd(l, p.position(), SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1.4f);
                ExperienceOrb.award(l, p.position().add(0, 1, 0), 4 * th);
                // Drei Sekunden lang zeigt sich, wer sich in der Naehe verbirgt (nur fuer diesen Spieler).
                Fx.times(1, 10, 6, i -> {
                    if (p.isRemoved() || p.level() != l) return;
                    for (LivingEntity e : Combat.around(l, p.position(), 12, p)) {
                        if (!(e instanceof Enemy)) continue;
                        Vec3 h = Fx.head(e);
                        l.sendParticles(p, ParticleTypes.GLOW, true, true, h.x, h.y, h.z, 4, 0.1, 0.1, 0.1, 0);
                    }
                });
            }
        }
    }

    /** Kopfjaeger: Kopf faellt, dazu beisst er ein paarmal als Trophaee um sich. */
    private static void head(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        ItemStack head = Heads.of(v);
        if (head.isEmpty()) return;
        Procs.hit(p, Ench.HEADHUNTER);
        v.spawnAtLocation(l, head.copy());
        Msg.actionbar(p, Msg.t("Kopf erbeutet!", ChatFormatting.GRAY, ChatFormatting.BOLD));
        Fx.snd(l, v.position(), SoundEvents.WITHER_SKELETON_HURT, 0.8f, 1.3f);
        Deko.orbit(p, Ench.HEADHUNTER, head, 0, 1, 1.3, 2.1, 0.12, 0.7f, 120, d -> true);
        Fx.times(20, 30, 3, i -> {
            if (p.isRemoved() || p.level() != l) return;
            LivingEntity e = null;
            for (LivingEntity q : Combat.around(l, p.position(), 4, p)) if (q instanceof Enemy) { e = q; break; }
            if (e == null) return;
            Effects.line(l, p.position().add(0, 2, 0), Fx.mid(e), ParticleTypes.CRIT, 0.4);
            Fx.snd(l, e.position(), SoundEvents.PHANTOM_BITE, 0.9f, 1.2f);
            Combat.zap(l, p, e, 1 + 0.5f * lv);
        });
    }

    /** Jaeger: die Marke springt vom Gefallenen auf den naechsten. */
    private static void markJump(ServerLevel l, ServerPlayer p, LivingEntity v) {
        if (!Shots.marked(v, p)) return;
        LivingEntity e = Combat.nearest(l, v.position(), 10, p, List.of(v));
        if (e == null) return;
        Effects.line(l, Fx.mid(v), Fx.mid(e), Fx.dust(0xFF9A20, 1f), 0.4);
        Shots.mark(l, p, e);
    }

    private static void bindSoul(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        PState s = PState.of(p);
        int max = 2 + lv, n = s.get(Ench.SOUL_REAPER);
        Fx.at(l, ParticleTypes.SCULK_SOUL, v.position().add(0, 1, 0), 15, 0.3, 0.05);
        Fx.snd(l, p.position(), SoundEvents.SOUL_ESCAPE, 1.5f, 0.8f);
        if (n >= max) return;
        int id = n;
        s.set(Ench.SOUL_REAPER, n + 1);
        Procs.hit(p, Ench.SOUL_REAPER);
        Msg.actionbar(p, Msg.t("Seelen: " + (n + 1) + " / " + max, ChatFormatting.AQUA));
        Deko.orbit(p, Ench.SOUL_REAPER, new ItemStack(Items.SKELETON_SKULL), id, max, 1.4, 1.2, -0.09, 0.45f, 2400,
                d -> PState.of(p).get(Ench.SOUL_REAPER) > id);
    }

    private static void nova(ServerLevel l, ServerPlayer p, LivingEntity v, int lv) {
        Procs.hit(p, Ench.DEATH_NOVA);
        Vec3 c = v.position().add(0, 0.6, 0);
        double r = 3 + 0.5 * lv;
        float dmg = 2 + 1.5f * lv + Math.min(20, v.getMaxHealth() * 0.08f);
        Fx.snd(l, c, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 1.6f);
        Fx.times(1, 1, 5, i -> Fx.sphere(l, c, 2 - i * 0.4, ParticleTypes.REVERSE_PORTAL, 16));
        Tasks.later(6, () -> {
            for (int i = 1; i <= 3; i++) Fx.sphere(l, c, r * i / 3, Fx.dust(i == 3 ? 0xFF60E0 : 0xFFE0FF, 1.4f), 30 + 14 * i);
            Fx.flash(l, c, 0xFF90F0);
            Fx.snd(l, c, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4f, 0.6f);
            for (LivingEntity e : Combat.around(l, c, r, p)) {
                Combat.zap(l, p, e, dmg);
                push(e, c, 0.5, 0.25);
            }
        });
    }
}
