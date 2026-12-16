package dev.awakened.server.system.skills;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Theme;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

/** Einstieg des Faehigkeitsbaums (aus SystemModule.init). */
public final class SkillsModule {
    private SkillsModule() {}

    /** Nach allen anderen Rechtsklick-Haken (Wesen-Eier, Dungeon-Schutz): die haben Vorrang. */
    private static final Identifier LATE = Identifier.fromNamespaceAndPath(Awakened.ID, "faehigkeiten");

    public static void init() {
        SkillCfg.load();

        Hooks.KILL.add((p, v, src) -> Guard.kill(p, v));
        Hooks.BOSS_KILL.add((p, id, r) -> boss(p, id));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Guard::allow);
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
            if (!(e instanceof Spiegel m)) return true;
            PathSchatten.fallen(m);
            return false;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            try { Guard.after(e, src, taken); } catch (Exception ex) { Awakened.LOG.error("Faehigkeit Treffer", ex); }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> { if (e instanceof ServerPlayer p) end(p); });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> end(p));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> end(newP));
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> Deko.onLoad(e));

        UseItemCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        UseItemCallback.EVENT.register(LATE, (player, level, hand) -> {
            if (hand != InteractionHand.MAIN_HAND || level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            // CONSUME schwingt nicht und laesst die Angriffsaufladung unberuehrt.
            return Keys.onUse(p) ? InteractionResult.CONSUME : InteractionResult.PASS;
        });

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer p = h.player;
            Tasks.later(60, () -> {
                if (p.hasDisconnected() || !Store.get(p).awakened || !SkillCfg.I.enabled) return;
                int free = SkillData.get(p).free(p);
                if (free > 0) Msg.sys(p, Msg.t("Du hast " + free + " freie Fähigkeitspunkte. (/faehigkeiten)", ChatFormatting.GOLD));
            });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            end(h.player);
            SkillData.unload(h.player.getUUID());
            Rt.forget(h.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            Rt.clear();
            Deko.clearAll();
            Kit.clearControl();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) end(p);
            Deko.clearAll();
            SkillData.saveAll();
        });
        Tasks.repeat(20 * 300, 20 * 300, s -> { SkillData.saveAll(); return true; });
        Tasks.everyTick(SkillsModule::tick);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> SkillCommands.register(d));
        Awakened.LOG.info("[System] Faehigkeitsbaum bereit ({} Stück)", SkillBook.ALL.size());
    }

    /** Kampfzustand und Anzeigen eines Spielers beenden (Tod, Weltwechsel, Abmelden). */
    public static void end(ServerPlayer p) {
        Keys.takeFlight(p);
        Rt.of(p).reset();
        Deko.clear(p.getUUID());
    }

    private static void tick(MinecraftServer s) {
        Deko.tick(s);
        if (Tasks.tick % 200 == 0) Kit.sweep();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Keys.tick(p);
    }

    /** Erster Boss eines Reichs: ein Faehigkeitspunkt. */
    private static void boss(ServerPlayer p, String specId) {
        if (specId == null || !Store.get(p).awakened) return;
        for (Theme t : Theme.values()) {
            if (!t.boss.equals(specId) || !SkillData.get(p).realms.add(t.name())) continue;
            Msg.sys(p, Msg.t("Erster Boss aus dem Reich ", ChatFormatting.WHITE).append(Msg.t(t.title, ChatFormatting.GOLD))
                    .append(Msg.t(": +" + SkillCfg.I.pointsPerRealm + " Fähigkeitspunkt (/faehigkeiten)", ChatFormatting.AQUA)));
            Msg.privateSound(p, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.5f);
        }
    }
}
