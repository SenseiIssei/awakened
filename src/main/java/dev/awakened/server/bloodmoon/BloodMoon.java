package dev.awakened.server.bloodmoon;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.core.Vanilla;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Blutmond und Nachtbosse.
 *
 * Der rote Himmel kommt aus der Timeline data/awakened/timeline/blood_moon.json
 * (Uhr minecraft:overworld, Periode 7 Tage). Diese Klasse rechnet mit derselben
 * Uhr und denselben Ticks: Blutmond ist in Tag 6 jedes 7-Tage-Zyklus von
 * Tageszeit 12500 bis 23500.
 */
public final class BloodMoon {
    private BloodMoon() {}

    // Feste Werte, muessen zur Timeline passen.
    static final int DAY = 24000;
    static final int CYCLE_DAYS = 7;
    static final int RISE = 12500;
    static final int SET = 23500;
    static final String NIGHT_TAG = "fs_night:";

    static final ResourceKey<ClockTimeMarker> MARK_RISE = ResourceKey.create(ClockTimeMarkers.ROOT_ID, Identifier.fromNamespaceAndPath(Awakened.ID, "blood_moon_rise"));
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("awakened:blood_moon_pack".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** Manueller Testzustand (/bloodmoon test): nur Spawns, Bossleiste, Beute. */
    static boolean manual;
    private static boolean active;
    private static boolean naturalActive;
    private static long activeNight = -1;
    private static long lastNight = Long.MIN_VALUE;
    private static long warnedDay = Long.MIN_VALUE, warnedToday = Long.MIN_VALUE;
    /** Geplanter Nachtboss: Nacht-Id und Tageszeit. */
    static long bossNight = -1;
    static int bossAt = -1;
    private static ServerBossEvent bar;
    private static final Set<UUID> PACK_SENT = new HashSet<>();

    public static void init() {
        if (Cfg.I.bloodMoon.everyNights != CYCLE_DAYS) {
            Awakened.LOG.warn("[Blutmond] everyNights={} wird ignoriert: die Timeline hat fest {} Tage", Cfg.I.bloodMoon.everyNights, CYCLE_DAYS);
        }
        BloodSpawns.register();
        NightBosses.register();
        Hooks.bloodMoonActive = () -> active;

        Tasks.repeat(40, 20, s -> { try { tick(s); } catch (Exception e) { Awakened.LOG.error("[Blutmond] Takt", e); } return true; });

        // Schlaf verbieten.
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> {
            if (active && Cfg.I.bloodMoon.blockSleep && !Vanilla.is(player) && player.level().dimension() == Level.OVERWORLD) {
                return new Player.BedSleepingProblem(Msg.t("Der Blutmond lässt dich nicht schlafen.", ChatFormatting.RED));
            }
            return null;
        });

        // Beute und Nachtboss-Tod.
        ServerLivingEntityEvents.AFTER_DEATH.register(BloodMoon::afterDeath);

        // Eigene Creeper lassen sich nicht anzuenden (sonst echte Explosion).
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (entity instanceof Creeper && Mobs.isCustom(entity) && player.getItemInHand(hand).is(ItemTags.CREEPER_IGNITERS)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // Nach dem Neuladen: Ziele reparieren, Ueberbleibsel vergangener Naechte entfernen.
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (!(e instanceof Mob m) || !Mobs.isCustom(m)) return;
            String id = Mobs.tagValue(m, "fs_id:");
            if (id != null && (id.startsWith("nb_") || id.startsWith("bm_"))) Kit.fixGoals(m);
            String n = Mobs.tagValue(m, NIGHT_TAG);
            if (n != null && level.dimension() == Level.OVERWORLD && !n.equals(Long.toString(currentNightTag(level)))) {
                Tasks.later(1, () -> { if (!m.isRemoved()) m.discard(); });
            }
        });

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Tasks.later(40, () -> {
            ServerPlayer p = h.player;
            if (p.hasDisconnected() || Vanilla.is(p)) return;
            if (active) {
                Msg.sys(p, Msg.t("Der Blutmond steht am Himmel. Pass auf dich auf.", ChatFormatting.RED));
                if (p.level().dimension() == Level.OVERWORLD) pushPack(p);
            }
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> PACK_SENT.remove(h.player.getUUID()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> {
            if (active && to.dimension() == Level.OVERWORLD && !Vanilla.is(p)) pushPack(p);
        });

        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> Commands.register(d));
    }

    // ------------------------------------------------------------ Uhr

    static long clock(ServerLevel ow) { return ow.getOverworldClockTime(); }
    static long dayOf(long t) { return Math.floorDiv(t, DAY); }
    static int timeOfDay(long t) { return (int) Math.floorMod(t, DAY); }
    static boolean isNight(long t) { int tod = timeOfDay(t); return tod >= RISE && tod < SET; }
    static boolean isBloodDay(long day) { return Math.floorMod(day, CYCLE_DAYS) == CYCLE_DAYS - 1; }
    static boolean isBloodNight(long t) { return isNight(t) && isBloodDay(dayOf(t)); }

    /** Id der laufenden Nacht (Tag-Nummer) oder -1 am Tag. */
    static long currentNightTag(ServerLevel l) {
        ServerLevel ow = l.getServer().overworld();
        long t = clock(ow);
        if (isNight(t)) return dayOf(t);
        return manual ? -2 : -1;
    }

    /** Tage bis zur naechsten Blutmondnacht (0 = heute). */
    static long daysUntilBlood(long t) {
        long day = dayOf(t);
        long d = Math.floorMod(CYCLE_DAYS - 1 - Math.floorMod(day, CYCLE_DAYS), CYCLE_DAYS);
        if (d == 0 && timeOfDay(t) >= SET) d = CYCLE_DAYS;
        return d;
    }

    /** Alle, die den Blutmond ueberhaupt erleben. */
    private static List<ServerPlayer> awake(MinecraftServer s) { return s.getPlayerList().getPlayers().stream().filter(p -> !Vanilla.is(p)).toList(); }

    static boolean isActive() { return active; }
    static boolean isNaturalActive() { return naturalActive; }

    static Holder<WorldClock> overworldClock(MinecraftServer s) {
        return s.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
    }

    // ------------------------------------------------------------ Takt (1x pro Sekunde)

    private static void tick(MinecraftServer s) {
        ServerLevel ow = s.overworld();
        if (ow == null) return;
        long t = clock(ow);
        long day = dayOf(t);
        int tod = timeOfDay(t);
        boolean night = isNight(t);
        long nightTag = night ? day : -1;
        boolean enabled = Cfg.I.bloodMoon.enabled;
        naturalActive = enabled && isBloodNight(t);
        boolean want = naturalActive || manual;

        // Nachtwechsel: Morgen der alten Nacht, Abend der neuen.
        if (nightTag != lastNight) {
            if (lastNight != Long.MIN_VALUE && lastNight >= 0) morning(ow, lastNight);
            if (nightTag >= 0) nightfall(ow, nightTag, enabled && isBloodDay(day));
            lastNight = nightTag;
        }

        if (want && !active) begin(s, ow, naturalActive ? day : -2);
        else if (!want && active) end(s, ow);
        if (active && naturalActive && activeNight < 0) activeNight = day;

        // Warnungen am Vortag und am Morgen des Blutmonds.
        if (enabled && Math.floorMod(day, CYCLE_DAYS) == CYCLE_DAYS - 2 && tod >= 11000 && tod < SET && warnedDay != day) {
            warnedDay = day;
            for (ServerPlayer p : awake(s)) {
                Msg.sys(p, Msg.t("Morgen Nacht ist Blutmond. Bereite dich vor!", ChatFormatting.RED));
                Msg.privateSound(p, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.6f);
            }
        }
        if (enabled && isBloodDay(day) && tod >= 1000 && tod < 11000 && warnedToday != day) {
            warnedToday = day;
            for (ServerPlayer p : awake(s)) {
                Msg.sys(p, Msg.t("Heute Nacht geht der Blutmond auf.", ChatFormatting.RED));
            }
        }

        // Geplanter Nachtboss.
        if (bossNight >= 0 && bossNight == nightTag && tod >= bossAt) {
            boolean ok = NightBosses.spawnRandom(ow, nightTag, active);
            if (ok || tod > SET - 2000) bossNight = -1;
            else bossAt = tod + 200; // kein Platz gefunden, gleich nochmal
        }

        if (active) {
            BloodSpawns.tick(ow, naturalActive ? day : currentNightTag(ow));
            updateBar(s, ow, tod);
            for (ServerPlayer p : ow.players()) if (!Vanilla.is(p)) pushPack(p);
        }
    }

    private static void nightfall(ServerLevel ow, long nightTag, boolean blood) {
        if (!Cfg.I.bosses.enabled) { bossNight = -1; return; }
        double chance = blood ? Cfg.I.bloodMoon.bossChance : Cfg.I.bosses.nightBossChance;
        if (ow.getRandom().nextDouble() < chance) {
            bossNight = nightTag;
            bossAt = 13500 + ow.getRandom().nextInt(5500);
        } else {
            bossNight = -1;
        }
    }

    private static void morning(ServerLevel ow, long nightTag) {
        NightBosses.vanish(ow, nightTag);
        clearCreatures(ow, Long.toString(nightTag));
        if (bossNight == nightTag) bossNight = -1;
    }

    /** Entfernt Blutmond-Monster und Boss-Diener einer Nacht (null = alle). */
    static int clearCreatures(ServerLevel ow, String nightTag) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : ow.getAllEntities()) {
            if (!(e instanceof Mob m) || !m.isAlive() || NightBosses.isNightBoss(m)) continue;
            String id = Mobs.tagValue(m, "fs_id:");
            if (id == null) continue;
            boolean blood = m.entityTags().contains(BloodSpawns.TAG);
            boolean minion = id.startsWith("nb_") && Mobs.tagValue(m, "fs_minion:") != null;
            if (!blood && !minion) continue;
            String n = Mobs.tagValue(m, NIGHT_TAG);
            if (blood && nightTag != null && n != null && !n.equals(nightTag)) continue;
            gone.add(m);
        }
        for (Entity e : gone) {
            Vanilla.quiet(true, () -> ow.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 0.8, e.getZ(), 12, 0.3, 0.5, 0.3, 0.01));
            e.discard();
        }
        return gone.size();
    }

    // ------------------------------------------------------------ Beginn und Ende

    private static void begin(MinecraftServer s, ServerLevel ow, long day) {
        active = true;
        activeNight = day;
        BloodSpawns.clearBudget();
        String key = "start:" + day;
        boolean already = day >= 0 && key.equals(Store.world.lastBloodMoonAnnounce);
        if (day >= 0) Store.world.lastBloodMoonAnnounce = key;
        if (bar == null) bar = new ServerBossEvent(UUID.randomUUID(), Msg.t("Blutmond", ChatFormatting.DARK_RED, ChatFormatting.BOLD), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
        bar.setCreateWorldFog(true);
        bar.setProgress(1f);
        for (ServerPlayer p : awake(s)) {
            if (already) continue;
            Msg.sys(p, Msg.t("Der Blutmond geht auf... Die Nacht gehört den Monstern.", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            if (p.level() == ow) {
                Msg.title(p, Msg.t("Blutmond", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Der Blutmond geht auf...", ChatFormatting.RED), 20, 80, 30);
                Msg.privateSound(p, SoundEvents.RAID_HORN.value(), 1f, 0.7f);
                Msg.privateSound(p, SoundEvents.WITHER_SPAWN, 0.5f, 0.5f);
            }
        }
        Awakened.LOG.info("[Blutmond] beginnt (Tag {}{})", day, manual ? ", Test" : "");
    }

    private static void end(MinecraftServer s, ServerLevel ow) {
        boolean natural = activeNight >= 0;
        active = false;
        if (bar != null) bar.removeAllPlayers();
        popPacks(s);
        if (!natural) {
            clearCreatures(ow, null);
            Awakened.LOG.info("[Blutmond] Test beendet");
            activeNight = -1;
            return;
        }
        activeNight = -1;
        for (ServerPlayer p : awake(s)) {
            Msg.sys(p, Msg.t("Der Blutmond ist untergegangen. Ihr habt überlebt!", ChatFormatting.GOLD));
            Msg.title(p, Msg.t("Überlebt", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t("Der Blutmond ist vorbei", ChatFormatting.YELLOW), 10, 60, 20);
            Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 1f, 0.8f);
            for (Hooks.PlayerEvent h : Hooks.BLOOD_MOON_SURVIVED) {
                try { h.on(p); } catch (Exception e) { Awakened.LOG.error("[Blutmond] Belohnung", e); }
            }
        }
        Awakened.LOG.info("[Blutmond] vorbei");
    }

    private static void updateBar(MinecraftServer s, ServerLevel ow, int tod) {
        if (bar == null) return;
        Component name;
        if (naturalActive) {
            int left = Math.max(0, SET - tod);
            int sec = left / 20;
            bar.setProgress(Math.max(0f, Math.min(1f, left / (float) (SET - RISE))));
            name = Component.empty().append(Msg.t("Blutmond", ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                    .append(Msg.t("  noch " + sec / 60 + ":" + String.format("%02d", sec % 60), ChatFormatting.RED));
        } else {
            bar.setProgress(1f);
            name = Component.empty().append(Msg.t("Blutmond", ChatFormatting.DARK_RED, ChatFormatting.BOLD)).append(Msg.t("  Test", ChatFormatting.GRAY));
        }
        bar.setName(name);
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) if (p.level() != ow || p.hasDisconnected() || Vanilla.is(p)) bar.removePlayer(p);
        for (ServerPlayer p : ow.players()) if (!Vanilla.is(p)) bar.addPlayer(p);
    }

    // ------------------------------------------------------------ Roter Mond (Ressourcenpaket)

    private static void pushPack(ServerPlayer p) {
        String url = Cfg.I.bloodMoon.moonPackUrl;
        if (url == null || url.isBlank() || PACK_SENT.contains(p.getUUID())) return;
        String sha = Cfg.I.bloodMoon.moonPackSha1 == null ? "" : Cfg.I.bloodMoon.moonPackSha1.trim().toLowerCase();
        if (sha.length() > 40) sha = sha.substring(0, 40);
        PACK_SENT.add(p.getUUID());
        p.connection.send(new ClientboundResourcePackPushPacket(PACK_ID, url.trim(), sha, false,
                Optional.of(Msg.t("Für den roten Mond", ChatFormatting.RED))));
    }

    private static void popPacks(MinecraftServer s) {
        for (UUID id : PACK_SENT) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null) p.connection.send(new ClientboundResourcePackPopPacket(Optional.of(PACK_ID)));
        }
        PACK_SENT.clear();
    }

    // ------------------------------------------------------------ Tod

    private static void afterDeath(LivingEntity e, net.minecraft.world.damagesource.DamageSource src) {
        if (!(e.level() instanceof ServerLevel l)) return;
        if (e instanceof Mob m && NightBosses.isNightBoss(m)) {
            Vanilla.push();
            try { NightBosses.onDeath(m); } catch (Exception ex) { Awakened.LOG.error("[Nachtboss] Beute", ex); } finally { Vanilla.pop(); }
            return;
        }
        if (!active || l.dimension() != Level.OVERWORLD || !(e instanceof Enemy) || e instanceof Player) return;
        if (e.getLastHurtByPlayer() == null || Vanilla.is(e.getLastHurtByPlayer()) || !l.getGameRules().get(GameRules.MOB_DROPS)) return;
        if (e instanceof Mob m && Mobs.get(m) != null && Mobs.get(m).spec.boss) return;
        double extra = Math.max(0, Cfg.I.bloodMoon.lootMultiplier - 1);
        int rolls = (int) Math.floor(extra);
        if (l.getRandom().nextDouble() < extra - rolls) rolls++;
        var table = e.getLootTable();
        if (table.isEmpty()) return;
        for (int i = 0; i < Math.min(rolls, 8); i++) e.dropFromLootTable(l, src, true, table.get());
        if (rolls > 0) l.sendParticles(ParticleTypes.CRIMSON_SPORE, e.getX(), e.getY() + 0.5, e.getZ(), 10, 0.3, 0.3, 0.3, 0.01);
    }
}
