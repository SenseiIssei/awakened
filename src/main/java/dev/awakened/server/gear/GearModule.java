package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/** Ausruestung: Seltenheiten, Sets, Waffen mit Faehigkeiten, Relikte und Schmiede. */
public final class GearModule {
    private GearModule() {}

    public static void init() {
        Hooks.rollGear = GearLoot::roll;
        Hooks.sureGear = GearLoot::sure;
        Hooks.XP_BONUS.add(p -> Loadout.of(p).stat(Affix.EINSICHT));
        Hooks.KILL.add(GearCombat::kill);

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(GearCombat::allow);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(GearCombat::after);
        ServerLivingEntityEvents.AFTER_DEATH.register(Drops::death);

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
            ItemStack s = p.getItemInHand(hand);
            if (s.isEmpty() || !s.has(DataComponents.CUSTOM_DATA)) return InteractionResult.PASS;
            GearItem g = GearData.read(s);
            return g == null ? InteractionResult.PASS : Actives.onUse(p, hand, s, g);
        });

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer p = h.player;
            GearPlayer.get(p);
            Drops.join(p);
            Tasks.later(10, () -> { if (!p.hasDisconnected()) Actives.restore(p); });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            ServerPlayer p = h.player;
            SetFx.clear(p, GearState.of(p));
            GearPlayer.unload(p.getUUID());
            Loadout.forget(p.getUUID());
            GearState.forget(p.getUUID());
            Actives.forget(p.getUUID());
        });
        // Nach dem Tod ist es ein neues Objekt mit frischen Attributen.
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            Loadout.forget(newP.getUUID());
            GearState.forget(newP.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { GearPlayer.saveAll(); Drops.clear(); });
        Tasks.repeat(20 * 300, 20 * 300, s -> { GearPlayer.saveAll(); Actives.prune(); return true; });
        Tasks.everyTick(GearModule::tick);

        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> GearCommands.register(d));
        GearExport.run();
        SetHud.init();
        Drachenflug.init();
        Art.init();
        Armory.init();
        Vault.init();
        Besitz.init();
        Kisten.init();
        Transmog.init();
        Aim.init();
        Awakened.LOG.info("[System] Ausruestung bereit ({} Teile, {} Sets)", GearDb.ITEMS.size(), GearDb.SETS.size());
    }

    private static void tick(MinecraftServer server) {
        Drops.tick();
        long t = Tasks.tick;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                if (p.isSpectator() || !p.isAlive()) continue;
                Loadout lo = Loadout.of(p);
                // Versetzt, damit nicht alle Spieler im selben Takt gelesen werden.
                if ((t + (p.getId() & 7)) % 10 == 0) {
                    Loadout.scan(p);
                    GearState st = GearState.of(p);
                    Relics.tick(p, st, lo);
                    for (Fx.Live x : java.util.List.copyOf(lo.live())) if (x.fx().slow != null) x.fx().slow.run(Moves.Ctx.of(p, x.pow()), st);
                    GearItem w = lo.main();
                    if (w != null && w.def().fx.slow != null) w.def().fx.slow.run(Moves.Ctx.of(p, w.power()), st);
                }
                GearItem m = lo.main();
                if (lo.anySet() || lo.anyFast() || m != null && m.def().hasActive()) SetFx.tick(p, GearState.of(p), lo);
                else SetFx.clear(p, GearState.of(p));
            } catch (Exception e) {
                Awakened.LOG.error("[Ausruestung] Takt", e);
            }
        }
    }

    /**
     * Ein Teil liegt im Inventar: Sammlung fuellen, frische Beute ansagen oder
     * nach Wunsch gleich zerlegen. true = das Teil ist nicht mehr da.
     */
    static boolean seen(ServerPlayer p, ItemStack s, GearItem g, int slot) {
        GearPlayer d = GearPlayer.get(p);
        boolean neu = d.mark(g);
        if (neu) {
            Msg.sys(p, Msg.t("Neu in deiner Sammlung: ", ChatFormatting.GRAY).append(g.rarity().text(g.def().name))
                    .append(Msg.t(" (/ausruestung)", ChatFormatting.DARK_GRAY)));
            Msg.privateSound(p, SoundEvents.UI_TOAST_IN, 0.8f, 1.2f);
        }
        if (!GearData.fresh(s)) return false;
        Rarity limit = d.autoSalvage();
        if (limit != null && slot < 36 && limit.atLeast(g.rarity()) && !g.def().unique() && !g.rarity().atLeast(Rarity.LEGENDAER)) {
            p.getInventory().setItem(slot, ItemStack.EMPTY);
            for (var e : Forge.salvage(g).entrySet()) Mat.give(p, e.getKey(), e.getValue());
            Msg.actionbar(p, Msg.t("Zerlegt: ", ChatFormatting.GRAY).append(g.rarity().text(g.def().name)));
            Msg.privateSound(p, SoundEvents.GRINDSTONE_USE, 0.3f, 1.4f);
            return true;
        }
        GearData.clearFresh(s);
        GearLoot.announce(p, s);
        GearScore.compare(p, g);
        return false;
    }
}
