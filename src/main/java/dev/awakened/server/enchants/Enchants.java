package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Verzauberungen im Stil von Cosmic PvP: Buecher mit Erfolgs- und
 * Zerstoerungschance, Schriftrollen, Verzauberer und Tinkerer. Alles
 * serverseitig mit Vanilla-Items (custom_data, Lore, Glint).
 */
public final class Enchants {
    private Enchants() {}

    public static void init() {
        EnchantConfig.load();

        Hooks.randomBook = (tier, r) -> EData.randomBook(Tier.of(tier == null ? 0 : tier), r);
        Hooks.openEnchanter = EnchanterGui::open;
        Hooks.XP_BONUS.add(p -> 0.06 * Worn.lvl(p, Ench.THIRST));
        Hooks.PET_POWER.add(p -> {
            int lv = Worn.lvl(p, Ench.PET_WHISPER);
            // Nach einem Sieg fuenf Sekunden lang noch einmal die Haelfte dazu.
            return lv <= 0 ? 0 : 0.10 * lv + (PState.of(p).until(Ench.PET_WHISPER) ? 0.05 * lv : 0);
        });
        Hooks.specialItem = id -> EData.special(id, net.minecraft.util.RandomSource.create());

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Combat::allow);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(Combat::after);
        Hooks.KILL.add(Combat::kill);
        // Phoenix kommt vor der Rettung aus der Instanz (Standardphase), egal wer sich zuerst anmeldet.
        ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Phoenix.PHASE, Event.DEFAULT_PHASE);
        ServerLivingEntityEvents.ALLOW_DEATH.register(Phoenix.PHASE, Phoenix::allowDeath);
        ServerPlayerEvents.COPY_FROM.register(Soulbound::copy);
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            Arrows.onLoad(e, level);
            Summons.onLoad(e);
            Deko.onLoad(e);
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !Walkers.temporary(level, pos));
        PlayerBlockBreakEvents.AFTER.register(Mining::after);
        ServerLifecycleEvents.SERVER_STARTED.register(Walkers::started);
        ServerLifecycleEvents.SERVER_STOPPING.register(Walkers::stopping);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            Deko.clear(null);
            Orbs.clear(null);
            Zones.clear(null);
            Hold.clear();
        });
        Tasks.everyTick(s -> {
            Walkers.tick(s);
            Arrows.tick();
            Hold.tick();
            Orbs.tick();
            Zones.tick();
            Deko.tick(s);
            if (Tasks.tick % 10 == 0) s.getPlayerList().getPlayers().forEach(Soulbound::guide);
            if (Tasks.tick % 200 == 0) {
                Dots.sweep();
                Shots.sweep();
                Melee.sweep();
                Combat.sweep();
            }
        });
        Tasks.repeat(40, 40, s -> { Passive.tick(s); return true; });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            Summons.leave(h.player);
            Combat.forget(h.player.getUUID());
            Auras.forget(h.player.getUUID());
            Harvest.forget(h.player.getUUID());
            Passive.forget(h.player.getUUID());
            Walkers.forget(h.player.getUUID());
            Worn.forget(h.player.getUUID());
        });

        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> EnchCommands.register(d));
        Awakened.LOG.info("[System] Verzauberungen bereit ({} Stück)", Ench.values().length);
    }
}
