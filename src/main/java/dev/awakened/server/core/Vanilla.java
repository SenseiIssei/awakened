package dev.awakened.server.core;

import dev.awakened.server.Awakened;
import dev.awakened.server.mixin.vanilla.ConnectionAccess;
import dev.awakened.server.mixin.vanilla.ListenerAccess;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.util.EventResult;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;

/**
 * Wer sein 2nd Life nicht gestartet hat, spielt normales Minecraft: Blutmond und
 * Nachtbosse gibt es fuer ihn nicht. Er sieht und hoert die Wesen nicht, sie sehen
 * ihn nicht, der Himmel bleibt normal, er darf schlafen und bekommt keine Meldung.
 */
public final class Vanilla {
    private Vanilla() {}

    /** Marke fuer Effekte (Blitze), die zu Blutmond oder Nachtboss gehoeren. */
    public static final String FX = "fs_nightfx";
    public static final ResourceKey<WorldClock> CLOCK = ResourceKey.create(Registries.WORLD_CLOCK, Identifier.fromNamespaceAndPath(Awakened.ID, "blood_moon"));
    private static final AttributeKey<Boolean> AWAKE = AttributeKey.valueOf("awakened_awake");

    /** Groesser 0: was gerade an Toenen und Partikeln entsteht, sehen nur Erwachte. */
    private static int hide;

    public static boolean is(Entity e) { return e instanceof ServerPlayer p && Cfg.I.system.enabled && !Store.get(p).awakened; }

    /** Gehoert zu Blutmond oder Nachtbossen (auch Diener, Geschosse und Blitze). */
    public static boolean night(Entity e) {
        if (e instanceof TraceableEntity o && o.getOwner() instanceof Mob owner && owner != e && night(owner)) return true;
        if (e == null || e instanceof Player) return false;
        var tags = e.entityTags();
        if (tags.isEmpty()) return false;
        if (tags.contains("fs_bm") || tags.contains("fs_nightboss") || tags.contains(FX)) return true;
        for (String s : tags) if (s.startsWith("fs_id:nb_") || s.startsWith("fs_id:bm_")) return true;
        return false;
    }

    /** Zwischen diesem Wesen und diesem Spieler passiert nichts. */
    public static boolean spared(Entity src, Entity player) { return is(player) && night(src); }

    // ---------------- Toene und Partikel ----------------

    public static boolean hiding() { return hide > 0; }
    public static void push() { hide++; }
    public static void pop() { if (hide > 0) hide--; }

    /** Etwas tun, dessen Toene und Partikel nur Erwachte mitbekommen. */
    public static void quiet(boolean on, Runnable r) {
        if (!on) { r.run(); return; }
        push();
        try { r.run(); } finally { pop(); }
    }

    // ---------------- Himmel ----------------

    private static Channel channel(ServerPlayer p) {
        return ((ConnectionAccess) ((ListenerAccess) p.connection).fs$connection()).fs$channel();
    }

    /** Nach dem Betreten und nach der Antwort: Himmel dieses Spielers richtig stellen. */
    public static void sky(ServerPlayer p) {
        Channel c = channel(p);
        if (c == null) return;
        c.attr(AWAKE).set(!is(p));
        p.connection.send(p.level().getServer().clockManager().createFullSyncPacket());
    }

    /** Wer nicht erwacht ist, bekommt die Blutmond-Uhr angehalten auf 0: kein roter Himmel. */
    public static Packet<?> clocks(Channel c, Packet<?> p) {
        if (!(p instanceof ClientboundSetTimePacket t) || Boolean.TRUE.equals(c.attr(AWAKE).get())) return p;
        Map<Holder<WorldClock>, ClockNetworkState> m = null;
        for (var e : t.clockUpdates().entrySet()) {
            if (!e.getKey().is(CLOCK)) continue;
            m = new HashMap<>(t.clockUpdates());
            m.put(e.getKey(), new ClockNetworkState(0, 0, 0));
        }
        return m == null ? p : new ClientboundSetTimePacket(t.gameTime(), m);
    }

    /** Die Blutmond-Uhr laeuft genau wie die der Oberwelt. */
    private static void syncClock(MinecraftServer s) {
        var reg = s.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK);
        var clock = reg.get(CLOCK).orElse(null);
        if (clock == null) return;
        long want = s.clockManager().getInstance(reg.getOrThrow(WorldClocks.OVERWORLD)).totalTicks(), is = s.clockManager().getInstance(clock).totalTicks();
        if (Math.abs(want - is) > 10) s.clockManager().setTotalTicks(clock, want);
    }

    // ---------------- Anmeldung ----------------

    public static void init() {
        dev.awakened.server.bloodmoon.Roamers.init();
        ServerTickEvents.START_SERVER_TICK.register(s -> { hide = 0; syncClock(s); });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> sky(h.player));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            Entity by = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
            return !(spared(by, e) || spared(src.getDirectEntity(), e) || spared(e, by));
        });
        // Unsichtbare Nachtwesen stoeren beim Schlafen nicht.
        EntitySleepEvents.ALLOW_NEARBY_MONSTERS.register((player, pos, vanilla) -> {
            if (vanilla || !is(player) || !(player.level() instanceof ServerLevel l)) return EventResult.PASS;
            boolean real = !l.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(8, 5, 8), m -> !night(m) && m.isPreventingPlayerRest(l, player)).isEmpty();
            return real ? EventResult.PASS : EventResult.ALLOW;
        });
        // Waehrend des Blutmonds ueberspringt ein Schlafender die Nacht nur, wenn kein Erwachter in der Oberwelt ist.
        EntitySleepEvents.ALLOW_RESETTING_TIME.register(player -> {
            if (!Hooks.bloodMoonActive.getAsBoolean() || !is(player) || !(player.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD) return true;
            for (ServerPlayer o : l.players()) if (!is(o) && !o.isSpectator()) return false;
            return true;
        });
    }

}
