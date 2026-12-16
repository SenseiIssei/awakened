package dev.awakened.server.pets;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.system.Skills;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Begleiter-Modul: sammelbare Wesen, sehr selten in Verliesen. */
public final class PetModule {
    private PetModule() {}

    private static final Map<UUID, PetActor> ACTORS = new HashMap<>();
    /** Fruehester Takt fuer das naechste Erscheinen (nach Dimensionswechsel, Fehler). */
    private static final Map<UUID, Long> NOT_BEFORE = new HashMap<>();
    private static long lastError;

    public static void init() {
        PetCfg.load();
        Hooks.rollPet = PetEggs::roll;
        Hooks.announcePet = PetModule::announceDrop;
        Hooks.openPets = PetMenu::open;
        Hooks.XP_BONUS.add(PetModule::xpBonus);
        Hooks.KILL.add((p, v, src) -> { if (PetCfg.I.enabled) PetProgress.onKill(p, v, src); });
        Hooks.BOSS_KILL.add((p, id, r) -> { if (PetCfg.I.enabled) PetProgress.onBoss(p, r); });
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> { if (PetCfg.I.enabled) PetProgress.onDungeon(p, r); });

        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            PetData.server = s;
            PetData.clear();
            ACTORS.clear();
            NOT_BEFORE.clear();
            PetBody.clearLive();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            // Offene Rucksaecke schliessen, damit nichts am Mauszeiger haengen bleibt.
            for (ServerPlayer p : new ArrayList<>(s.getPlayerList().getPlayers())) {
                try {
                    if (PetMenu.isPack(p)) p.closeContainer();
                    dismiss(p.getUUID(), false);
                    PetBuffs.apply(p, null);
                } catch (Exception e) { Awakened.LOG.error("[Wesen] Stopp", e); }
            }
            PetData.saveAll();
        });
        // Im selben Takt wie die Spielerdaten schreiben: Rucksack und Inventar bleiben auch nach einem Absturz stimmig.
        ServerLifecycleEvents.AFTER_SAVE.register((s, flush, force) -> PetData.saveAll());
        Tasks.repeat(20 * 300, 20 * 300, s -> {
            try {
                s.getPlayerList().saveAll();
                PetData.saveAll();
            } catch (Exception e) { Awakened.LOG.error("[Wesen] Speichern", e); }
            return true;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            UUID id = h.player.getUUID();
            dismiss(id, true);
            NOT_BEFORE.remove(id);
            PetData.unload(id);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> hold(newP, 20));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> hold(p, 12));
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (!(e instanceof ServerPlayer p)) return;
            PetLoot.onPlayerDeath(p);
            hold(p, 5);
        });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof ItemEntity it) {
                if (level instanceof ServerLevel l) PetLoot.onItemSpawn(it, l);
            } else PetBody.onLoad(e);
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer p) || p.isSpectator() || !PetCfg.I.enabled) return InteractionResult.PASS;
            ItemStack s = p.getItemInHand(hand);
            if (!PetEggs.isEgg(s)) return InteractionResult.PASS;
            return PetEggs.use(p, s) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> PetCommands.register(d));
        Tasks.everyTick(PetModule::tick);
        Awakened.LOG.info("[System] Modul Wesen bereit ({} Arten)", Species.values().length);
    }

    /**
     * Fuer andere Module: Serverweite Meldung mit Klang und Partikeln, wenn
     * ein Spieler ein Ei aus Hooks.rollPet bekommen hat.
     */
    public static void announceDrop(ServerPlayer p, ItemStack egg) {
        try { PetEggs.announce(p, egg); } catch (Exception e) { Awakened.LOG.error("[Wesen] Meldung", e); }
    }

    /** Gerufenes Wesen des Spielers oder null. */
    static PetActor actor(ServerPlayer p) { return ACTORS.get(p.getUUID()); }

    /** 2nd Life pausiert: Wesen zurueckrufen. */
    public static void rest(ServerPlayer p) {
        PetData d = PetData.get(p);
        d.out = false;
        dismiss(p.getUUID(), true);
        PetBuffs.apply(p, null);
    }

    static int actorCount() { return ACTORS.size(); }

    /** Ist gerade ein Wesen dieses Spielers draussen? */
    public static boolean isOut(ServerPlayer p) { return ACTORS.containsKey(p.getUUID()); }

    private static double xpBonus(ServerPlayer p) {
        PetActor a = ACTORS.get(p.getUUID());
        if (a == null) return 0;
        double b = a.pet.sp().xpBonus;
        return b <= 0 ? 0 : b * (1 + Math.min(1, (a.pet.level - 1) / 59.0)) * PetCfg.I.fight.buffFactor;
    }

    /** Wesen verschwinden lassen; es erscheint nach `ticks` von selbst wieder, wenn es gerufen ist. */
    private static void hold(ServerPlayer p, int ticks) {
        dismiss(p.getUUID(), false);
        NOT_BEFORE.put(p.getUUID(), Tasks.tick + ticks);
    }

    static void dismiss(UUID id, boolean poof) {
        PetActor a = ACTORS.remove(id);
        if (a != null) a.despawn(poof);
    }

    /** Nach Wechsel oder Entwicklung sofort neu aufbauen. */
    static void refresh(ServerPlayer p) {
        dismiss(p.getUUID(), true);
        PetBuffs.apply(p, null);
        NOT_BEFORE.remove(p.getUUID());
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        List<ServerPlayer> players = new ArrayList<>(s.getPlayerList().getPlayers());
        for (ServerPlayer p : players) {
            try {
                tickPlayer(p);
            } catch (Exception e) {
                if (Tasks.tick - lastError > 200) {
                    lastError = Tasks.tick;
                    Awakened.LOG.error("[Wesen] Takt von " + p.getGameProfile().name(), e);
                }
                try { dismiss(p.getUUID(), false); } catch (Exception ignored) {}
                NOT_BEFORE.put(p.getUUID(), Tasks.tick + 100);
            }
        }
        if (Tasks.tick % 20 == 0 && !ACTORS.isEmpty()) {
            for (UUID id : new ArrayList<>(ACTORS.keySet())) if (s.getPlayerList().getPlayer(id) == null) dismiss(id, false);
        }
    }

    private static void tickPlayer(ServerPlayer p) {
        UUID id = p.getUUID();
        PetActor a = ACTORS.get(id);
        boolean second = (Tasks.tick + (id.hashCode() & 15)) % 20 == 0;
        if (!PetCfg.I.enabled) {
            if (a != null) dismiss(id, true);
            if (second) PetBuffs.apply(p, null);
            return;
        }
        if (p.hasDisconnected()) return;
        PetData d = PetData.get(p);
        PetData.Pet pet = d.out ? d.activePet() : null;
        boolean show = pet != null && p.isAlive() && !p.isSpectator() && !Skills.stealthed(p);
        if (a != null && (!show || a.pet != pet)) {
            dismiss(id, true);
            a = null;
        }
        if (second) {
            PetBuffs.apply(p, pet != null && p.isAlive() && !p.isSpectator() ? pet : null);
            PetEggs.second(p);
        }
        if (!show) return;
        if (a == null) {
            Long nb = NOT_BEFORE.get(id);
            if (nb != null && nb > Tasks.tick) return;
            NOT_BEFORE.remove(id);
            a = new PetActor(p, pet);
            ACTORS.put(id, a);
            a.spawn(p);
        }
        a.tick(p);
    }
}
