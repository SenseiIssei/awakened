package dev.awakened.server;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Awakened implements ModInitializer {
    public static final String ID = "awakened";
    public static final Logger LOG = LoggerFactory.getLogger("Awakened");

    /** Module in fester Reihenfolge (Verzauberungen zuerst, sie setzen Hooks fuer Beute). */
    private static final String[] MODULES = {
            "dev.awakened.server.enchants.Enchants",
            "dev.awakened.server.gear.FremdZauber",
            "dev.awakened.server.system.SystemModule",
            "dev.awakened.server.dungeon.DungeonModule",
            "dev.awakened.server.bloodmoon.BloodMoon",
            "dev.awakened.server.pets.PetModule",
            "dev.awakened.server.gear.GearModule",
            "dev.awakened.server.admin.AdminModule",
            "dev.awakened.server.tutorial.Tutorial",
            "dev.awakened.server.party.Party",
            "dev.awakened.server.pvp.Duel",
            "dev.awakened.server.dream.Traeume",
            "dev.awakened.server.buddy.Begleiter",
            "dev.awakened.server.hell.Hoellenschlund",
            "dev.awakened.server.wabe.Wabenreich",
    };

    @Override
    public void onInitialize() {
        Cfg.load();
        Tasks.init();
        Store.init();
        Hooks.init();
        Mobs.init();
        dev.awakened.server.core.Vanilla.init();
        dev.awakened.server.core.Collect.init();
        dev.awakened.server.core.Instances.init();
        for (String m : MODULES) {
            try {
                Class.forName(m).getMethod("init").invoke(null);
                LOG.info("[System] Modul geladen: {}", m.substring(m.lastIndexOf('.') + 1));
            } catch (ClassNotFoundException e) {
                LOG.warn("[System] Modul fehlt: {}", m);
            } catch (Exception e) {
                LOG.error("[System] Modul fehlgeschlagen: " + m, e);
            }
        }
        dev.awakened.server.core.Aliases.init();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            for (var e : dev.awakened.server.enchants.Ench.values()) dev.awakened.server.enchants.EData.wrap(e.desc, 34);
            dev.awakened.server.gear.GearLore.announce();
        });
        LOG.info("[System] bereit");
    }
}
