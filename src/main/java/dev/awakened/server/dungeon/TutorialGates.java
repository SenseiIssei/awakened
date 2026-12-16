package dev.awakened.server.dungeon;

import dev.awakened.server.core.Rank;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Tutorial-Gate: klein, sicher, ein Rang F mit jeder Raumart einmal, nur fuer den Oeffner. */
public final class TutorialGates {
    private TutorialGates() {}

    /** Offenes, noch nicht bezwungenes Tutorial-Gate dieses Spielers oder null. */
    public static Gate of(ServerPlayer p) {
        String name = p.getGameProfile().name();
        for (Gate g : Gates.OPEN) if (g.tutorial && name.equals(g.opener) && !g.cleared) return g;
        return null;
    }

    /** Oeffnet das Tutorial-Gate vor dem Spieler; Grund bei Fehlschlag, sonst null. */
    public static String open(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD) return "Das Tutorial-Gate öffnet sich nur in der Oberwelt.";
        if (of(p) != null) return "Dein Tutorial-Gate ist schon offen. Geh hinein!";
        Gate g = Gates.spawnNear(p, Rank.F, Gate.Kind.NORMAL, Theme.GOBLIN, Style.KLASSISCH, true);
        if (g == null) return "Hier ist kein Platz. Geh ein paar Schritte ins Freie.";
        g.tutorial = true;
        g.ticksLeft = 20L * 60 * 90;
        Gates.refresh(g);
        Gates.save();
        return null;
    }
}
