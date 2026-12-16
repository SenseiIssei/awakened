package dev.awakened.server.system;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * "Das System" wie in Solo Leveling: Level, Werte, Statusfenster, Quests,
 * Strafzone, Faehigkeiten, Titel und die Schattenarmee.
 * Einstieg: SystemModule.init() aus Awakened.
 */
public final class SystemModule {
    private SystemModule() {}

    private static boolean on() { return Cfg.I.system.enabled; }

    public static void init() {
        SystemConfig.load();
        SysMobs.register();

        Hooks.giveXp = Leveling::give;
        Hooks.IN_INSTANCE.add(Arena::inArena);
        Hooks.KILL.add((p, v, src) -> {
            if (!on()) return;
            Leveling.onKill(p, v, src);
            Titles.onKill(p, v);
            Quests.onKill(p, v);
            Shadows.onKill(p, v);
            if (src != null && src.getEntity() != null && src.getEntity() != p) Shadows.onShadowKill(p, src.getEntity());
        });
        Hooks.BOSS_KILL.add((p, id, r) -> {
            if (!on()) return;
            Leveling.onBoss(p, id, r);
            Quests.onBoss(p);
            Shadows.onBoss(p, id, r);
        });
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> {
            if (!on()) return;
            Quests.onDungeon(p, r);
            PlayerData d = Store.get(p);
            if (!d.awakened) return;
            Msg.sys(p, Msg.t("Ruhm +" + dev.awakened.server.core.HunterRank.gain(d, r), ChatFormatting.GOLD));
        });
        Hooks.INSTANCE_FALL.add(Arena::onFall);
        Hooks.BLOOD_MOON_SURVIVED.add(p -> { if (on()) Quests.onBloodMoon(p); });

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer p = h.player;
            Tasks.later(10, () -> { if (!p.hasDisconnected()) onJoin(p); });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            ServerPlayer p = h.player;
            Shadows.dismissAll(p);
            Arena.onDisconnect(p);
            Hud.forget(p);
            SysData.unload(p.getUUID());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (!on()) return;
            StatEffects.apply(newP);
            if (!alive) newP.setHealth(newP.getMaxHealth());
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> {
            if (!Shadows.active(p).isEmpty()) {
                Shadows.dismissAll(p);
                Msg.sys(p, Msg.t("Deine Schatten sind in deinen Schatten zurückgekehrt.", ChatFormatting.DARK_PURPLE));
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> Shadows.allowDamage(e, src));
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> Shadows.allowDeath(e));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (!on() || StatEffects.inBonusHit) return;
            if (!(src.getEntity() instanceof ServerPlayer p) || e == p) return;
            if (src.getDirectEntity() == p) {
                Quests.progress(p, "hit", 1);
                StatEffects.afterHit(p, e, src, taken);
            }
            Skills.endStealth(p);
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!on() || !(player instanceof ServerPlayer p) || p.isCreative()) return;
            Leveling.onBlockBreak(p, state);
            if (Leveling.isOre(state)) Quests.progress(p, "ore", 1);
        });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> Shadows.onLoad(e));

        CommandRegistrationCallback.EVENT.register(SysCommands::register);
        dev.awakened.server.system.skills.SkillsModule.init();
        Weekly.init();
        RankList.init();
        Season.init();

        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) Shadows.dismissAll(p);
            Arena.stopAll();
            SysData.saveAll();
        });
        Tasks.repeat(20 * 300, 20 * 300, s -> { SysData.saveAll(); return true; });
        Tasks.everyTick(SystemModule::tick);
        Awakened.LOG.info("[System] Modul System bereit");
    }

    private static void onJoin(ServerPlayer p) {
        if (!on()) { StatEffects.clear(p); return; }
        SysData.get(p);
        StatEffects.apply(p);
        Leveling.checkRank(p, false);
        Quests.rollover(p);
        Quests.checkJobUnlock(p);
        Titles.check(p);
        PlayerData d = Store.get(p);
        if (!d.awakened) {
            SecondLife.onJoin(p);
        } else if (d.points > 0) {
            Msg.sys(p, Msg.t("Du hast " + d.points + " freie Wertpunkte. (/status)", ChatFormatting.AQUA));
        }
    }

    private static void tick(MinecraftServer s) {
        if (!on()) return;
        long t = Tasks.tick;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            SysData sd = SysData.get(p);
            boolean sn = p.isShiftKeyDown();
            if (sn && !sd.wasSneaking) Quests.progress(p, "sneak", 1);
            sd.wasSneaking = sn;
            if (t % 5 == 0 && Skills.stealthed(p)) Skills.clearAggro(p);
            if (t % 10 == 0) Hud.tick(p);
            if (t % 20 == 0) {
                StatEffects.regen(p);
                if (Store.get(p).awakened) Leveling.checkRank(p, true);
                Quests.second(p);
            }
        }
        if (t % 10 == 0) {
            Shadows.tick(s);
            Arena.tick(s);
        }
    }

    /**
     * Vom Mixin auf den Handwechsel (F) aufgerufen. true = Tausch abbrechen,
     * weil der Spieler schleicht und damit eine Faehigkeit ausloest.
     */
    public static boolean onSwapKey(ServerPlayer p) {
        if (!on() || !p.isShiftKeyDown() || p.isSpectator()) return false;
        if (!Store.get(p).awakened) return false;
        try {
            return Skills.trigger(p);
        } catch (Exception e) {
            Awakened.LOG.error("[System] Faehigkeit per F", e);
        }
        return true;
    }
}
