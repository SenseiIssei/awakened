package dev.awakened.server.dungeon;

import dev.awakened.server.core.HunterRank;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Der letzte Kampf: Kagerou in der Kaiserdrachen-Ruestung. Nur wer God V
 * erreicht hat, darf ihn herausfordern, und nur mit doppelter Bestaetigung.
 *
 * Wer faellt, geht oder die Verbindung verliert, verliert: Hunter-Rang zurueck
 * auf E (God-Stufe weg) und jedes in Dungeons verdiente Teil verfaellt, egal
 * wo es liegt (gear/Besitz). Wer gewinnt, bekommt das Kaiserbezwinger-Set,
 * fest an ihn gebunden, und einen Titel.
 *
 * Der Boss ist ein unsichtbarer Zombie (damit Schatten, Faehigkeiten und
 * Zielhilfe ihn wie jeden Gegner treffen) mit einem Mannequin im eingestellten Skin (bosses.kagerouSkin)
 * darueber, das jeden Treffer an ihn weitergibt.
 */
final class Kagerou extends Special {
    /** Skin aus bosses.kagerouSkin: online aufgeloest, sonst per Name nachgeladen; leer = null (Standard-Skin). */
    static ResolvableProfile skin(net.minecraft.server.MinecraftServer s) {
        String n = dev.awakened.server.core.Cfg.I.bosses.kagerouSkin;
        if (n == null || n.isBlank()) return null;
        ServerPlayer p = s.getPlayerList().getPlayerByName(n.trim());
        return p != null ? ResolvableProfile.createResolved(p.getGameProfile()) : ResolvableProfile.createUnresolved(n.trim());
    }
    private static final int R = 26;
    private static final int ROT = 0xD4141E, GRUEN = 0x2BFF6A, GOLD = 0xFFC83A;

    private final int cx, cz, y;
    private boolean begun, sealed, won;
    private Host host;
    private Look look;
    private long gone = -1, spawnAt = -1;
    private float keptHealth = -1;
    private ServerBossEvent bar;
    private final Set<UUID> fighters = new HashSet<>(), punished = new HashSet<>();

    // Ablauf des Kampfs
    private int boost, phase = 1;
    private long nextBoost, nextShot, nextSlash, nextBlaster, nextDash, nextSky;
    /** Laufende Angriffe mit Vorwarnung: Takt, zu dem sie ausloesen. */
    private final List<Pending> pending = new ArrayList<>();

    private record Pending(long at, Runnable run) {}

    Kagerou(Instance in) {
        super(in);
        cx = o.getX() + 45;
        cz = o.getZ() + 45;
        y = o.getY();
    }

    // ---------------------------------------------------------------- Bau

    @Override
    void plan(Deque<Runnable> jobs) {
        for (int z0 = -R - 2; z0 <= R + 2; z0 += 4) {
            int zz = z0;
            jobs.add(() -> {
                for (int dz = zz; dz < zz + 4 && dz <= R + 2; dz++) for (int dx = -R - 2; dx <= R + 2; dx++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > R + 2.5) continue;
                    int ring = (int) d;
                    Block b = d > R + 0.5 ? Blocks.POLISHED_BLACKSTONE_BRICKS
                            : ring % 8 == 0 ? Blocks.GOLD_BLOCK
                            : ring % 8 == 7 ? Blocks.RED_NETHER_BRICKS
                            : (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) ? Blocks.CRIMSON_NYLIUM
                            : r.nextFloat() < 0.12f ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE;
                    p.set(cx + dx, y, cz + dz, b);
                    p.set(cx + dx, y - 1, cz + dz, Blocks.BLACKSTONE);
                }
            });
        }
        // Wand mit roten und goldenen Baendern, darueber Barriere als Kuppel
        for (int h = 1; h <= 9; h++) {
            int hh = h;
            jobs.add(() -> p.ring(cx, y + hh, cz, R + 1, R + 2.6, () -> hh == 4 ? Blocks.RED_NETHER_BRICKS : hh == 9 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS));
        }
        for (int h = 10; h < 30; h += 3) {
            int hh = h;
            jobs.add(() -> { for (int k = 0; k < 3; k++) p.ring(cx, y + hh + k, cz, R + 1, R + 2.2, () -> Blocks.BARRIER); });
        }
        jobs.add(() -> p.disc(cx, y + 30, cz, R + 2, () -> Blocks.BARRIER));
        // Acht Saeulen mit Feuer, Licht ueber der ganzen Arena
        jobs.add(() -> {
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8;
                int x = cx + (int) Math.round(Math.cos(a) * (R - 2)), z = cz + (int) Math.round(Math.sin(a) * (R - 2));
                p.pillar(x, y + 1, y + 7, z, () -> Blocks.POLISHED_BLACKSTONE_BRICKS);
                p.set(x, y + 8, z, Blocks.GOLD_BLOCK);
                p.set(x, y + 9, z, Blocks.NETHERRACK);
                p.set(x, y + 10, z, Blocks.FIRE);
                p.set(x, y + 4, z, Blocks.SHROOMLIGHT);
            }
            for (int dx = -R + 3; dx < R; dx += 6) for (int dz = -R + 3; dz < R; dz += 6)
                if (dx * dx + dz * dz < (R - 2) * (R - 2)) p.light(cx + dx, y + 8, cz + dz, 15);
            // Thron in der Mitte
            p.disc(cx, y, cz, 3, () -> Blocks.RED_NETHER_BRICKS);
            p.set(cx, y, cz, Blocks.GOLD_BLOCK);
        });
        // Vorhalle im Sueden mit Eingang
        jobs.add(() -> {
            int z0 = cz + R + 1;
            for (int dz = 0; dz <= 12; dz++) for (int dx = -4; dx <= 4; dx++) {
                boolean edge = Math.abs(dx) == 4 || dz == 12;
                p.set(cx + dx, y, z0 + dz, dx == 0 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE);
                for (int h = 1; h <= 5; h++) p.set(cx + dx, y + h, z0 + dz, edge ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR);
                p.set(cx + dx, y + 6, z0 + dz, Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
            for (int dz = 2; dz <= 10; dz += 4) p.light(cx, y + 4, z0 + dz, 14);
            for (int dx = -2; dx <= 2; dx++) for (int h = 1; h <= 4; h++) for (int dz = 0; dz <= 2; dz++) p.set(cx + dx, y + h, cz + R + dz, Blocks.AIR);
        });
    }

    @Override int span() { return 100; }
    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, cz + R + 9.5); }
    @Override float startYaw() { return 180f; }
    @Override int minutes() { return 30; }
    @Override int emptySeconds() { return 20; }
    @Override String info() {
        if (won) return "Kagerou besiegt";
        if (host == null) return begun ? "Kagerou erscheint" : "Tritt in die Arena";
        return "Kagerou " + Math.round(100 * host.getHealth() / host.getMaxHealth()) + " %, Boost x" + boost;
    }

    @Override
    Vec3 stray(Entity e) {
        double dx = e.getX() - cx - 0.5, dz = e.getZ() - cz - 0.5;
        return dx * dx + dz * dz > (R - 1) * (R - 1) || e.getY() > y + 12 || e.getY() < y - 1 ? new Vec3(cx + 0.5, y + 1, cz + 0.5) : null;
    }

    private void seal(boolean on) {
        sealed = on;
        for (int dx = -2; dx <= 2; dx++) for (int h = 1; h <= 4; h++) p.live(new BlockPos(cx + dx, y + h, cz + R + 1), (on ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState());
        l.playSound(null, new BlockPos(cx, y + 2, cz + R), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.5f);
    }

    // ---------------------------------------------------------------- Teilnehmer

    @Override
    void onJoin(ServerPlayer q) {
        if (won || !fighters.add(q.getUUID())) return;
        PlayerData d = Store.get(q);
        d.kagerouPending = true;
        d.kagerouTries++;
        Store.saveAll();
    }

    @Override
    void onFall(ServerPlayer q) {
        if (!won) punish(l.getServer(), q.getUUID(), q.getGameProfile().name(), this);
    }

    // ---------------------------------------------------------------- Ablauf

    @Override
    void tick(List<ServerPlayer> inside) {
        if (!begun) {
            for (ServerPlayer q : inside) if (q.position().distanceToSqr(cx + 0.5, y + 1, cz + 0.5) < (R - 3) * (R - 3)) begun = true;
            if (!begun) return;
            for (ServerPlayer q : inside) if (q.getZ() > cz + R - 1) q.teleportTo(l, cx + 0.5, y + 1, cz + R - 5.5, Set.of(), 180f, 0f, true);
            seal(true);
            bar = new ServerBossEvent(UUID.randomUUID(), Msg.t("Kagerou", ChatFormatting.RED, ChatFormatting.BOLD), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(true);
            title(inside, "KAGEROU", ChatFormatting.DARK_RED, "Der Kaiserdrache erwartet dich.");
            sound(inside, SoundEvents.ENDER_DRAGON_GROWL, 1f, 0.7f);
            say(inside, "Alle fünf God-Dungeons. Nicht schlecht. Dann zeig mir, was du hast.");
            spawnAt = Tasks.tick + 70;
        }
        for (ServerPlayer q : inside) {
            if (bar != null) bar.addPlayer(q);
            if (sealed && q.getZ() > cz + R + 0.5) q.teleportTo(l, cx + 0.5, y + 1, cz + R - 5.5, Set.of(), 180f, 0f, true);
        }
        if (host == null || host.isRemoved()) {
            if (host != null && host.defeated) { win(inside); return; }
            if (spawnAt < 0) {
                if (gone < 0) gone = Tasks.tick;
                if (Tasks.tick - gone > 60) { spawnAt = Tasks.tick; gone = -1; }
                return;
            }
            if (Tasks.tick < spawnAt) return;
            spawnAt = -1;
            spawnBoss(inside);
            return;
        }
        if (host.defeated) { win(inside); return; }
        keptHealth = host.getHealth();
        fight(inside);
        follow();
        if (bar != null) {
            bar.setProgress(Math.max(0f, Math.min(1f, host.getHealth() / host.getMaxHealth())));
            bar.setName(Msg.t("Kagerou", ChatFormatting.RED, ChatFormatting.BOLD).append(Msg.t("  Boost x" + boost + (phase >= 2 ? "  Juggernaut" : ""), boost >= 10 ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        }
    }

    private void spawnBoss(List<ServerPlayer> inside) {
        Vec3 c = new Vec3(cx + 0.5, y + 1, cz + 0.5);
        int n = Math.max(1, inside.size());
        host = new Host(l, this);
        host.snapTo(c.x, c.y, c.z, 180f, 0f);
        host.setBaby(false);
        host.setSilent(true);
        host.setPersistenceRequired();
        host.setCanPickUpLoot(false);
        host.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, -1, 0, false, false));
        set(host, Attributes.MAX_HEALTH, 1024);
        set(host, Attributes.ATTACK_DAMAGE, 26);
        set(host, Attributes.MOVEMENT_SPEED, 0.34);
        set(host, Attributes.FOLLOW_RANGE, 64);
        set(host, Attributes.KNOCKBACK_RESISTANCE, 1);
        set(host, Attributes.ARMOR, 20);
        set(host, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0);
        set(host, Attributes.SCALE, 1.08);
        host.tough = 70 * (1 + 0.6 * (n - 1));
        host.setHealth(keptHealth > 0 ? keptHealth : host.getMaxHealth());
        host.addTag("fs_inst:" + in.gate.id);
        host.addTag("fs_boss");
        host.addTag("fs_kagerou");
        if (!l.addFreshEntity(host)) { host = null; return; }

        look = new Look(l, host);
        look.hideDescription();
        ResolvableProfile skin = skin(l.getServer());
        if (skin != null) look.setComponent(DataComponents.PROFILE, skin);
        ItemStack[] gear = dev.awakened.server.gear.GearBezwinger.kagerouLook(r, l.registryAccess());
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
        for (int i = 0; i < slots.length; i++) look.setItemSlot(slots[i], gear[i]);
        look.setCustomName(Msg.t("Kagerou", ChatFormatting.RED, ChatFormatting.BOLD));
        look.setCustomNameVisible(true);
        look.setNoGravity(true);
        look.addTag("fs_deko");
        look.snapTo(c.x, c.y, c.z, 180f, 0f);
        l.addFreshEntity(look);

        Effects.burst(l, c.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 0.5, 0);
        Effects.burst(l, c.add(0, 1, 0), Effects.dust(ROT, 2f), 80, 1.5, 0.1);
        l.playSound(null, BlockPos.containing(c), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 0.9f);
        long now = Tasks.tick;
        nextBoost = now + 200;
        nextShot = now + 100;
        nextSlash = now + 160;
        nextBlaster = now + 400;
        nextDash = now + 300;
        nextSky = now + 300;
    }

    private static void set(Zombie z, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        var i = z.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** Das Mannequin folgt dem Zombie Takt fuer Takt. */
    private void follow() {
        if (look == null || look.isRemoved()) return;
        look.setPos(host.getX(), host.getY(), host.getZ());
        look.setYRot(host.getYRot());
        look.setYHeadRot(host.getYHeadRot());
        look.setYBodyRot(host.yBodyRot);
        look.setXRot(host.getXRot());
        look.setDeltaMovement(host.getDeltaMovement());
        if (boost > 0 && age % 4 == 0) wings(boost);
        if (phase >= 2 && age % 3 == 0) Effects.burst(l, host.position().add(0, 1, 0), Effects.dust(ROT, 1.2f), 6, 0.5, 0.02);
    }

    void swing() { if (look != null && !look.isRemoved()) look.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true); }

    private void wings(int n) {
        Vec3 at = host.position();
        double yaw = Math.toRadians(host.yBodyRot);
        Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)).scale(0.4);
        Vec3 side = new Vec3(-back.z, 0, back.x).normalize();
        for (int s = -1; s <= 1; s += 2) for (int k = 1; k <= 4; k++) {
            Vec3 q = at.add(back).add(side.scale(s * (0.3 + k * 0.35))).add(0, 1.4 + k * 0.18, 0);
            l.sendParticles(Effects.dust(k == 4 ? GRUEN : ROT, 1.2f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    // ---------------------------------------------------------------- Angriffe

    private void fight(List<ServerPlayer> inside) {
        long now = Tasks.tick;
        float hp = host.getHealth() / host.getMaxHealth();
        if (phase == 1 && hp < 0.5f) {
            phase = 2;
            set(host, Attributes.MOVEMENT_SPEED, 0.42);
            title(inside, "JUGGERNAUT", ChatFormatting.DARK_RED, "Der Drache bricht aus.");
            say(inside, "Boost! Boost! Boost!");
            sound(inside, SoundEvents.ENDER_DRAGON_GROWL, 1f, 0.6f);
            Effects.burst(l, host.position().add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 2, 1, 0);
        }
        if (phase == 2 && hp < 0.22f) {
            phase = 3;
            title(inside, "KAISERDRACHE", ChatFormatting.GOLD, "Jetzt wird es ernst.");
            say(inside, "Jetzt wird es ernst.");
            sound(inside, SoundEvents.WITHER_SPAWN, 1f, 0.6f);
        }
        // Ziel: immer der naechste Spieler
        ServerPlayer target = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer q : inside) {
            if (q.isCreative() || q.isSpectator() || !q.isAlive()) continue;
            double d = q.distanceToSqr(host);
            if (d < best) { best = d; target = q; }
        }
        if (target != null && host.getTarget() != target) host.setTarget(target);
        // Boost: alle 10 s einer mehr (Endphase alle 6 s), bis 10
        if (now >= nextBoost && boost < 10) {
            boost++;
            nextBoost = now + (phase >= 3 ? 120 : 200);
            set(host, Attributes.ATTACK_DAMAGE, 26 * (1 + 0.08 * boost));
            bar(inside, Msg.t("Boost! x" + boost, boost >= 10 ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD));
            l.playSound(null, host.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.5f, 0.9f + 0.06f * boost);
        }
        if (boost >= 10 && pending.isEmpty()) balanceBreaker(inside);
        if (target != null) {
            if (now >= nextShot) { nextShot = now + (phase >= 2 ? 80 : 120); shot(target); }
            if (now >= nextSlash && best < 64) { nextSlash = now + 200; slash(inside); }
            if (phase >= 2 && now >= nextBlaster) { nextBlaster = now + 360; blaster(target); }
            if (phase >= 2 && now >= nextDash) { nextDash = now + 140; dash(inside); }
            if (phase >= 3 && now >= nextSky) { nextSky = now + 70; sky(inside); }
        }
        // Vorgewarnte Angriffe ausloesen
        for (Pending pd : new ArrayList<>(pending)) if (now >= pd.at) { pending.remove(pd); if (!in.closed && host != null && host.isAlive()) pd.run.run(); }
    }

    /** Schaden an einem Spieler: Anteil seines Lebens plus fester Teil, mit Boost staerker. */
    private void hit(ServerPlayer q, double frac, double flat) {
        if (q.isCreative() || q.isSpectator() || !q.isAlive()) return;
        float dmg = (float) ((flat + q.getMaxHealth() * frac) * (1 + 0.08 * boost));
        q.setInvulnerableTime(0);
        q.hurtServer(l, l.damageSources().indirectMagic(host, host), dmg);
    }

    /** Drachenschuss: roter Schuss, der auf einer Linie zum Ziel fliegt. */
    private void shot(ServerPlayer target) {
        Vec3 from = host.position().add(0, 1.4, 0), to = target.position().add(0, 1, 0);
        Vec3 dir = to.subtract(from).normalize();
        swing();
        l.playSound(null, host.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.5f, 0.6f);
        Set<UUID> hitOnce = new HashSet<>();
        int[] k = {0};
        Tasks.repeat(1, 1, s -> {
            if (in.closed || host == null) return false;
            for (int step = 0; step < 3; step++) {
                Vec3 at = from.add(dir.scale(k[0] * 0.9));
                l.sendParticles(Effects.dust(ROT, 2f), at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0);
                l.sendParticles(Effects.dust(GRUEN, 1f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
                for (ServerPlayer q : l.getPlayers(q -> q.position().add(0, 1, 0).distanceToSqr(at) < 2.2)) {
                    if (!hitOnce.add(q.getUUID())) continue;
                    hit(q, 0.16, 8);
                    push(q, dir.scale(1.2).add(0, 0.3, 0));
                    Effects.burst(l, at, ParticleTypes.EXPLOSION, 1, 0, 0);
                }
                k[0]++;
            }
            return k[0] < 45;
        });
    }

    /** Heiliger Schnitt mit Ascalon: goldener Halbmond nach vorn, kurz vorher sichtbar. */
    private void slash(List<ServerPlayer> inside) {
        Vec3 c = host.position();
        double yaw = Math.toRadians(host.yBodyRot);
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        for (int i = -6; i <= 6; i++) {
            double a = yaw + i * Math.toRadians(9);
            Vec3 v = new Vec3(-Math.sin(a), 0, Math.cos(a));
            for (double d = 1.5; d <= 7; d += 1.1) l.sendParticles(Effects.dust(GOLD, 1.2f), c.x + v.x * d, c.y + 0.2, c.z + v.z * d, 1, 0, 0, 0, 0);
        }
        l.playSound(null, host.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1.5f, 1.4f);
        pending.add(new Pending(Tasks.tick + 18, () -> {
            swing();
            Vec3 h = host.position();
            l.playSound(null, host.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2f, 0.6f);
            for (int i = -6; i <= 6; i++) {
                double a = yaw + i * Math.toRadians(9);
                Vec3 v = new Vec3(-Math.sin(a), 0, Math.cos(a));
                for (double d = 1.5; d <= 7; d += 0.8) l.sendParticles(ParticleTypes.END_ROD, h.x + v.x * d, h.y + 1.1, h.z + v.z * d, 1, 0, 0.1, 0, 0.01);
            }
            for (ServerPlayer q : l.getPlayers(q -> q.distanceToSqr(h) < 49)) {
                Vec3 to = q.position().subtract(h);
                if (to.horizontalDistanceSqr() > 0.01 && to.normalize().dot(fwd) < Math.cos(Math.toRadians(60))) continue;
                hit(q, 0.28, 14);
                push(q, to.normalize().scale(1.6).add(0, 0.5, 0));
            }
        }));
    }

    /** Drachenblaster: zwei Sekunden Zielen (sichtbare Linie), dann ein Strahl, dem man ausweichen kann. */
    private void blaster(ServerPlayer target) {
        Vec3 from = host.position().add(0, 1.3, 0);
        Vec3 dir = target.position().add(0, 1, 0).subtract(from).normalize();
        Msg.actionbar(target, Msg.t("Drachenblaster zielt auf dich!", ChatFormatting.RED, ChatFormatting.BOLD));
        l.playSound(null, host.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2f, 0.5f);
        int[] k = {0};
        Tasks.repeat(4, 4, s -> {
            if (in.closed || host == null || !host.isAlive()) return false;
            for (double d = 1; d < 32; d += 1.5) { Vec3 at = from.add(dir.scale(d)); l.sendParticles(Effects.dust(ROT, 0.8f), at.x, at.y, at.z, 1, 0, 0, 0, 0); }
            return ++k[0] < 10;
        });
        pending.add(new Pending(Tasks.tick + 40, () -> {
            swing();
            l.playSound(null, host.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.5f);
            l.playSound(null, host.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 2f, 0.7f);
            for (double d = 1; d < 32; d += 0.7) {
                Vec3 at = from.add(dir.scale(d));
                l.sendParticles(Effects.dust(d % 2 < 1 ? ROT : GRUEN, 2.2f), at.x, at.y, at.z, 3, 0.25, 0.25, 0.25, 0);
            }
            for (ServerPlayer q : l.getPlayers(q -> q.distanceToSqr(host) < 34 * 34)) {
                Vec3 rel = q.position().add(0, 1, 0).subtract(from);
                double along = rel.dot(dir);
                if (along < 0 || along > 32) continue;
                if (rel.subtract(dir.scale(along)).lengthSqr() > 1.9 * 1.9) continue;
                hit(q, 0.5, 20);
                q.igniteForSeconds(4);
            }
        }));
    }

    /** Balance Breaker: bei 10 Boosts ein Ring, der nach 2,5 s explodiert. Raus aus dem Kreis! */
    private void balanceBreaker(List<ServerPlayer> inside) {
        Vec3 c = host.position();
        title(inside, "BALANCE BREAKER", ChatFormatting.GREEN, "Raus aus dem Kreis!");
        say(inside, "Balance Breaker!");
        l.playSound(null, host.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 0.8f);
        int[] k = {0};
        Tasks.repeat(5, 5, s -> {
            if (in.closed) return false;
            Effects.ring(l, c.add(0, 0.2, 0), 9, Effects.dust(GRUEN, 1.6f), 60);
            Effects.ring(l, c.add(0, 0.2, 0), 9 * k[0] / 10.0, Effects.dust(ROT, 1.4f), 30);
            return ++k[0] < 10;
        });
        pending.add(new Pending(Tasks.tick + 50, () -> {
            boost = 0;
            set(host, Attributes.ATTACK_DAMAGE, 26);
            l.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.6f);
            l.playSound(null, BlockPos.containing(c), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 1.2f);
            Effects.burst(l, c.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 4, 3, 0);
            Effects.burst(l, c.add(0, 1, 0), Effects.dust(GRUEN, 2.5f), 120, 4, 0.1);
            for (ServerPlayer q : l.getPlayers(q -> q.distanceToSqr(c) < 81)) {
                hit(q, 0.65, 30);
                push(q, q.position().subtract(c).normalize().scale(2).add(0, 0.8, 0));
            }
        }));
    }

    /** Juggernaut: blitzt hinter den entferntesten Spieler und schlaegt zu. */
    private void dash(List<ServerPlayer> inside) {
        ServerPlayer far = null;
        double best = -1;
        for (ServerPlayer q : inside) {
            if (q.isCreative() || q.isSpectator()) continue;
            double d = q.distanceToSqr(host);
            if (d > best) { best = d; far = q; }
        }
        if (far == null) return;
        Vec3 look = far.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 0.01) look = new Vec3(0, 0, 1);
        Vec3 to = far.position().subtract(look.normalize().scale(2));
        if (!Combat2.open(l, to) || !Combat2.open(l, to.add(0, 1, 0))) to = far.position().add(0, 0, 0);
        Effects.burst(l, host.position().add(0, 1, 0), Effects.dust(ROT, 2f), 30, 0.5, 0.05);
        host.teleportTo(to.x, to.y, to.z);
        host.setTarget(far);
        Effects.burst(l, to.add(0, 1, 0), Effects.dust(ROT, 2f), 30, 0.5, 0.05);
        l.playSound(null, BlockPos.containing(to), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5f, 0.6f);
        ServerPlayer victim = far;
        pending.add(new Pending(Tasks.tick + 8, () -> {
            if (victim.distanceToSqr(host) > 16) return;
            swing();
            hit(victim, 0.18, 12);
        }));
    }

    /** Drachenhimmel: unter mehreren Spielern leuchten Kreise auf, kurz danach schlagen Drachenfeuer ein. */
    private void sky(List<ServerPlayer> inside) {
        for (ServerPlayer q : inside) {
            if (q.isCreative() || q.isSpectator()) continue;
            Vec3 at = q.position().add(r.nextDouble() * 4 - 2, 0, r.nextDouble() * 4 - 2);
            Effects.ring(l, at.add(0, 0.15, 0), 2.6, Effects.dust(ROT, 1.4f), 26);
            pending.add(new Pending(Tasks.tick + 30, () -> {
                Effects.line(l, at.add(0, 16, 0), at, Effects.dust(ROT, 2f), 0.5);
                Effects.burst(l, at.add(0, 0.5, 0), ParticleTypes.EXPLOSION, 2, 0.5, 0);
                l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 1.1f);
                for (ServerPlayer v : l.getPlayers(v -> v.distanceToSqr(at) < 2.6 * 2.6)) hit(v, 0.22, 10);
            }));
        }
    }

    private void say(List<ServerPlayer> ps, String text) {
        for (ServerPlayer q : ps) q.sendSystemMessage(Msg.t("<Kagerou> ", ChatFormatting.RED, ChatFormatting.BOLD).append(Msg.t(text, ChatFormatting.WHITE)));
    }

    // ---------------------------------------------------------------- Ende

    private void win(List<ServerPlayer> inside) {
        if (won) return;
        won = true;
        if (bar != null) bar.removeAllPlayers();
        say(inside, "Gut gemacht. Das hast du dir verdient.");
        Vec3 c = host != null ? host.position() : new Vec3(cx + 0.5, y + 1, cz + 0.5);
        Effects.burst(l, c.add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 120, 1.5, 0.4);
        if (look != null) look.discard();
        for (ServerPlayer q : inside) {
            if (!fighters.contains(q.getUUID()) || punished.contains(q.getUUID()) || !q.isAlive()) continue;
            reward(q);
        }
        seal(false);
        in.finish(new BlockPos(cx, y + 1, cz + 5));
    }

    private void reward(ServerPlayer q) {
        PlayerData d = Store.get(q);
        d.kagerouWins++;
        d.kagerouPending = false;
        GodHall.give(q, 300, "Kagerou besiegt");
        for (ItemStack s : dev.awakened.server.gear.GearBezwinger.reward(q)) {
            if (!q.getInventory().add(s)) dev.awakened.server.core.Collect.add(q.getUUID(), List.of(s));
        }
        dev.awakened.server.system.Titles.check(q);
        Store.saveAll();
        Msg.title(q, Msg.t("KAISERDRACHE BEZWUNGEN", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Das Kaiserbezwinger-Set gehört dir.", ChatFormatting.WHITE), 10, 100, 30);
        Msg.privateSound(q, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.7f);
        Msg.broadcast(l.getServer(), Msg.t("[Kagerou] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Msg.t(q.getGameProfile().name() + " hat Kagerou besiegt und sich das Kaiserbezwinger-Set und den Titel verdient!", ChatFormatting.GOLD, ChatFormatting.BOLD)));
    }

    @Override
    void close() {
        if (bar != null) bar.removeAllPlayers();
        if (look != null && !look.isRemoved()) look.discard();
        MinecraftServer s = l.getServer();
        // Beim Herunterfahren wird niemand bestraft: der Kampf faellt einfach aus.
        if (won || s == null || !s.isRunning()) return;
        for (UUID id : fighters) {
            if (punished.contains(id)) continue;
            ServerPlayer q = s.getPlayerList().getPlayer(id);
            punish(s, id, q != null ? q.getGameProfile().name() : "Ein Herausforderer", this);
        }
    }

    // ---------------------------------------------------------------- Strafe

    /** Verloren: alle Dungeon-Teile verfallen sofort, der Rang faellt auf E (bei Abwesenden beim naechsten Login). */
    static void punish(MinecraftServer s, UUID id, String name, Kagerou fight) {
        if (fight != null && !fight.punished.add(id)) return;
        int n = dev.awakened.server.gear.Besitz.revoke(s, id);
        ServerPlayer q = s.getPlayerList().getPlayer(id);
        if (q != null) reset(q);
        else { Store.world.kagerouPunish.add(id.toString()); Store.saveAll(); }
        Msg.broadcast(s, Msg.t("[Kagerou] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Msg.t(name + " hat gegen Kagerou verloren. Rang E, " + n + " verdiente Teile sind verfallen.", ChatFormatting.RED)));
    }

    private static void reset(ServerPlayer q) {
        PlayerData d = Store.get(q);
        HunterRank.reset(d);
        d.kagerouPending = false;
        Store.world.kagerouPunish.remove(q.getUUID().toString());
        Store.saveAll();
        Msg.title(q, Msg.t("BESIEGT", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Zurück auf Rang E. Deine Dungeon-Ausrüstung ist verfallen.", ChatFormatting.RED), 10, 100, 30);
        Msg.privateSound(q, SoundEvents.WITHER_DEATH, 0.8f, 0.6f);
    }

    // ---------------------------------------------------------------- Befehle

    private static final Map<UUID, Long> SURE = new HashMap<>(), READY = new HashMap<>();

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("kagerou")
                .executes(c -> { warn(c.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("bestaetigen").executes(c -> { confirm(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("ja").executes(c -> { go(c.getSource().getPlayerOrException()); return 1; }))));
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer q = h.player;
            if (Store.world.kagerouPunish.contains(q.getUUID().toString())) { Tasks.later(40, () -> { if (!q.hasDisconnected()) reset(q); }); return; }
            PlayerData d = Store.get(q);
            if (d.kagerouPending && Dungeons.gateOf(q) == null) {
                // Der Kampf ist ohne Entscheidung ausgefallen (Neustart): keine Strafe.
                d.kagerouPending = false;
                Tasks.later(40, () -> { if (!q.hasDisconnected()) Msg.sys(q, Msg.t("Der Kampf gegen Kagerou wurde durch einen Neustart abgebrochen. Keine Strafe.", ChatFormatting.GRAY)); });
            }
        });
    }

    private static Component button(String text, String cmd, ChatFormatting c) {
        return Component.literal("[" + text + "]").withStyle(st -> st.withColor(c).withBold(true).withClickEvent(new ClickEvent.RunCommand(cmd)));
    }

    private static boolean allowed(ServerPlayer p) {
        if (Store.get(p).god >= God.MAX) return true;
        Msg.sys(p, Msg.t("Nur wer God V erreicht hat, darf Kagerou herausfordern.", ChatFormatting.RED));
        return false;
    }

    private static void warn(ServerPlayer p) {
        if (!allowed(p)) return;
        p.sendSystemMessage(Msg.t("Kagerou herausfordern", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        p.sendSystemMessage(Msg.t("Gewinnst du: das Kaiserbezwinger-Set (nur für dich), ein Titel und ewiger Ruhm.", ChatFormatting.GOLD));
        p.sendSystemMessage(Msg.t("Verlierst du (fallen, gehen, Verbindung weg): Hunter-Rang zurück auf E, God-Stufe weg, und jedes Teil, das du je in Dungeons verdient hast, verfällt. Egal in welcher Kiste es liegt.", ChatFormatting.RED));
        p.sendSystemMessage(Component.empty().append(button("Ich habe verstanden", "/kagerou bestaetigen", ChatFormatting.YELLOW)));
    }

    private static void confirm(ServerPlayer p) {
        if (!allowed(p)) return;
        SURE.put(p.getUUID(), Tasks.tick);
        p.sendSystemMessage(Msg.t("Letzte Warnung. Es gibt kein Zurück, sobald du die Arena betrittst.", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        p.sendSystemMessage(Component.empty().append(button("JA, KAMPF BEGINNEN", "/kagerou ja", ChatFormatting.DARK_RED)).append(Msg.t("  (30 Sekunden)", ChatFormatting.GRAY)));
    }

    private static void go(ServerPlayer p) {
        if (!allowed(p)) return;
        Long at = SURE.remove(p.getUUID());
        if (at == null || Tasks.tick - at > 600) { Msg.sys(p, Msg.t("Erst bestätigen: /kagerou", ChatFormatting.RED)); return; }
        if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { Msg.sys(p, "Du bist schon in einem Gate."); return; }
        READY.put(p.getUUID(), Tasks.tick);
        List<ServerPlayer> group = dev.awakened.server.party.Party.online(p);
        List<ServerPlayer> go = new ArrayList<>();
        for (ServerPlayer q : group) {
            Long r = READY.get(q.getUUID());
            if (r != null && Tasks.tick - r < 1200 && Store.get(q).god >= God.MAX && Dungeons.of(q) == null && Dungeons.gateOf(q) == null) go.add(q);
        }
        // In einer Gruppe startet der Kampf, sobald alle Bereiten zusammen sind und der Letzte zusagt.
        for (ServerPlayer q : group) if (q != p && !go.contains(q) && Store.get(q).god >= God.MAX) {
            Msg.sys(p, Msg.t("Bereit. " + q.getGameProfile().name() + " hat noch nicht zugesagt; wer bis dahin bereit ist, kämpft mit.", ChatFormatting.GRAY));
        }
        if (go.isEmpty()) return;
        // Erst das Himmelstor: der Kampf (und die Strafe) beginnt erst am Portal oben.
        if (!Himmelstor.open(p, go, false)) send(go);
        else for (ServerPlayer q : go) READY.remove(q.getUUID());
    }

    /** Admin: Himmelstor als Vorschau vor diesem Spieler (ohne Kampf). */
    static String preview(java.util.Collection<ServerPlayer> ps) {
        if (ps.isEmpty()) return "Niemand.";
        ServerPlayer p = ps.iterator().next();
        return Himmelstor.open(p, new ArrayList<>(ps), true) ? "Himmelstor (Vorschau) vor " + p.getGameProfile().name() + "." : "Kein Platz unter freiem Himmel in der Oberwelt.";
    }

    /** Admin oder /kagerou: diese Spieler in den Kampf. */
    static String send(java.util.Collection<ServerPlayer> ps) {
        Gate g = AdminGate.hidden(dev.awakened.server.core.Rank.SSS, Style.KAGEROU, Theme.INFERNO, Gate.Kind.RED);
        List<String> sent = new ArrayList<>();
        for (ServerPlayer q : ps) {
            if (Dungeons.of(q) != null || Dungeons.gateOf(q) != null) continue;
            READY.remove(q.getUUID());
            Dungeons.enter(q, g, true);
            sent.add(q.getGameProfile().name());
        }
        if (!sent.isEmpty()) Msg.broadcast(ps.iterator().next().level().getServer(), Msg.t("[Kagerou] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Msg.t(sent.size() == 1 ? sent.get(0) + " fordert Kagerou heraus." : String.join(", ", sent) + " fordern Kagerou heraus.", ChatFormatting.GOLD)));
        return sent.isEmpty() ? "Niemand geschickt." : "Kampf gegen Kagerou: " + String.join(", ", sent);
    }

    // ---------------------------------------------------------------- Koerper

    /** Unsichtbarer Kaempfer: wird von allem getroffen wie ein normaler Gegner. */
    static final class Host extends Zombie {
        private final Kagerou fight;
        double tough = 70;
        boolean defeated;

        Host(ServerLevel l, Kagerou fight) { super(EntityTypes.ZOMBIE, l); this.fight = fight; }

        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean fireImmune() { return true; }
        @Override protected boolean isSunSensitive() { return false; }
        @Override protected boolean convertsInWater() { return false; }

        @Override
        public boolean hurtServer(ServerLevel l, DamageSource src, float a) {
            boolean kill = src.is(DamageTypes.GENERIC_KILL);
            if (!kill && (src.getEntity() == null || src.getEntity() == this)) return false;
            return super.hurtServer(l, src, kill ? a : a / (float) tough);
        }

        @Override
        public boolean doHurtTarget(ServerLevel l, Entity t) {
            boolean ok = super.doHurtTarget(l, t);
            fight.swing();
            return ok;
        }

        @Override
        public void die(DamageSource src) {
            defeated = true;
            super.die(src);
        }

        @Override protected void dropAllDeathLoot(ServerLevel l, DamageSource src) {}
    }

    /** Das Mannequin im eingestellten Skin; jeder Treffer geht an den Kaempfer darunter. */
    static final class Look extends Mannequin {
        private final Host host;

        Look(ServerLevel l, Host host) { super(l); this.host = host; }

        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean fireImmune() { return true; }
        @Override public boolean isPushable() { return false; }

        @Override
        public boolean hurtServer(ServerLevel l, DamageSource src, float a) {
            return host != null && host.isAlive() && host.hurtServer(l, src, a);
        }

        @Override public void die(DamageSource src) { discard(); }

        /** Beschriftung unter dem Namen ausblenden; dafuer gibt es keinen oeffentlichen Setzer. */
        void hideDescription() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("hide_description", true);
            readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level().registryAccess(), t));
        }
    }

    /** Kleine Hilfe: ist an dieser Stelle Platz? */
    private static final class Combat2 {
        static boolean open(ServerLevel l, Vec3 v) {
            BlockPos q = BlockPos.containing(v);
            return l.getBlockState(q).getCollisionShape(l, q).isEmpty();
        }
    }
}
