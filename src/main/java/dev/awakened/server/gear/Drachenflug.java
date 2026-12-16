package dev.awakened.server.gear;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.math.Transformation;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.dungeon.Dungeons;
import dev.awakened.server.i18n.Lang;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Drachenflug: mit allen vier Teilen des Drachenkaisers frei fliegen, Tempo 1 bis 8,
 * dazu zwei riesige Fluegel (Item-Anzeigen als Mitfahrer am Ruecken, Fluegelschlag
 * ueber Transformations-Interpolation, der Client rechnet die Zwischenbilder selbst).
 * Ohne Ressourcenpaket sieht man statt der Fluegel nur zwei Papierblaetter.
 */
public final class Drachenflug {
    private Drachenflug() {}

    /** Hoechstes Tempo: darueber greift die Bewegungspruefung des Servers (10 Bloecke je Takt). */
    static final int MAX = 8;
    private static final float BASE = 0.05f, SCALE = 2.5f;
    private static final Identifier WING_L = Identifier.fromNamespaceAndPath(Awakened.ID, "fx/drachen_fluegel_l");
    private static final Identifier WING_R = Identifier.fromNamespaceAndPath(Awakened.ID, "fx/drachen_fluegel_r");

    private static final class Flight {
        int tempo;
        Display l, r;
        double phase;
        /** Lage vor 3 Takten (Fluegel werden alle 3 Takte gestellt) und ob gerade geglitten wird. */
        Vec3 last;
        boolean glide;
    }

    /** Gleiten wie Awakened Client (GlidePoseMixin): ab 0,3 Bloecken je Takt, unter 0,15 wieder stehen. */
    private static final double GLIDE_START = 0.3, GLIDE_STOP = 0.15;

    private static final Map<UUID, Flight> ON = new HashMap<>();

    static void init() {
        Tasks.everyTick(Drachenflug::tick);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> stop(h.player, false));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) stop(p, false);
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> register(d));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String lit : new String[]{"drachenflug", "dragonflight"}) {
            d.register(Commands.literal(lit)
                    .executes(c -> { toggle(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("an").executes(c -> { start(c.getSource().getPlayerOrException(), -1); return 1; }))
                    .then(Commands.literal("aus").executes(c -> { stop(c.getSource().getPlayerOrException(), true); return 1; }))
                    .then(Commands.literal("tempo").then(Commands.argument("stufe", IntegerArgumentType.integer(1, MAX))
                            .executes(c -> { start(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "stufe")); return 1; }))));
        }
    }

    /** Aktuelles Tempo (0 = aus). */
    public static int tempo(ServerPlayer p) {
        Flight f = ON.get(p.getUUID());
        return f == null ? 0 : f.tempo;
    }

    private static boolean allowed(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && Loadout.of(p).set(GearDrache.SET) >= 4 && !Dungeons.jumpArea(p);
    }

    static void toggle(ServerPlayer p) {
        if (ON.containsKey(p.getUUID())) stop(p, true); else start(p, -1);
    }

    static void start(ServerPlayer p, int tempo) {
        boolean en = Lang.english(p);
        if (!allowed(p)) {
            Msg.actionbar(p, Msg.t(Dungeons.jumpArea(p) ? (en ? "No flying on the jump course." : "Auf der Sprungstrecke wird nicht geflogen.")
                    : (en ? "Dragon flight needs all four Dragon Emperor pieces." : "Der Drachenflug braucht alle vier Teile des Drachenkaisers."), ChatFormatting.RED));
            return;
        }
        Flight f = ON.computeIfAbsent(p.getUUID(), k -> new Flight());
        boolean fresh = f.tempo == 0;
        f.tempo = tempo > 0 ? tempo : f.tempo > 0 ? f.tempo : 4;
        var a = p.getAbilities();
        a.mayfly = true;
        if (fresh && !p.onGround()) a.flying = true;
        a.setFlyingSpeed(BASE * f.tempo);
        p.onUpdateAbilities();
        Msg.actionbar(p, Msg.t((en ? "Dragon flight, speed " : "Drachenflug, Tempo ") + f.tempo + "/" + MAX + (en ? "  (double jump: fly)" : "  (zweimal springen: fliegen)"), ChatFormatting.RED));
        if (fresh) {
            ServerLevel l = (ServerLevel) p.level();
            Effects.burst(l, p.position().add(0, 1.2, 0), Effects.dust(0xD4141E, 1.6f), 40, 0.8, 0.05);
            Msg.privateSound(p, SoundEvents.ENDER_DRAGON_FLAP, 1f, 0.9f);
            l.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.4f);
        }
    }

    static void stop(ServerPlayer p, boolean say) {
        Flight f = ON.remove(p.getUUID());
        if (f == null) return;
        Deko.remove(f.l);
        Deko.remove(f.r);
        var a = p.getAbilities();
        p.gameMode().updatePlayerAbilities(a);
        a.setFlyingSpeed(BASE);
        p.onUpdateAbilities();
        if (!p.onGround() && !a.mayfly && p.isAlive()) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
        if (say) Msg.actionbar(p, Msg.t(Lang.english(p) ? "Dragon flight off" : "Drachenflug aus", ChatFormatting.GRAY));
    }

    private static void tick(MinecraftServer s) {
        if (ON.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Flight>> it = ON.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Flight> e = it.next();
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            Flight f = e.getValue();
            if (p == null) { it.remove(); Deko.remove(f.l); Deko.remove(f.r); continue; }
            if (!allowed(p)) {
                // erst entfernen, dann aufraeumen (stop schaut in ON nach)
                it.remove();
                ON.put(p.getUUID(), f);
                stop(p, true);
                return;
            }
            p.resetFallDistance();
            var a = p.getAbilities();
            if (!a.mayfly) { a.mayfly = true; a.setFlyingSpeed(BASE * f.tempo); p.onUpdateAbilities(); }
            if (Tasks.tick % 3 == 0) wings(p, f);
        }
    }

    // ---------------------------------------------------------------- Fluegel

    private static Display wing(ServerPlayer p, Identifier model) {
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, model);
        Display d = Deko.item(p, (ServerLevel) p.level(), p.position().add(0, 1.8, 0), st, SCALE, 20 * 60 * 60);
        if (d == null) return null;
        d.setViewRange(2f);
        d.setTransformationInterpolationDuration(4);
        return d;
    }

    private static void ride(ServerPlayer p, Display d) {
        if (d == null || d.isRemoved() || d.getVehicle() == p) return;
        if (d.level() != p.level()) return;
        // startRiding lehnt Spieler als Fahrzeug ab (Typ wird nicht gespeichert), darum von Hand
        if (d.isPassenger()) d.stopRiding();
        ((dev.awakened.server.mixin.vanilla.EntityRideAccess) d).fs$setVehicle(p);
        ((dev.awakened.server.mixin.vanilla.EntityRideAccess) p).fs$addPassenger(d);
        p.connection.send(new ClientboundSetPassengersPacket(p));
    }

    private static void wings(ServerPlayer p, Flight f) {
        if (f.l == null || f.l.isRemoved() || f.l.level() != p.level()) { Deko.remove(f.l); f.l = wing(p, WING_L); }
        if (f.r == null || f.r.isRemoved() || f.r.level() != p.level()) { Deko.remove(f.r); f.r = wing(p, WING_R); }
        ride(p, f.l);
        ride(p, f.r);
        // Mitfahrer-Meldung regelmaessig auffrischen: kam sie vor der Anzeige beim Client an, verwirft er sie
        if (Tasks.tick % 42 == 0) ((ServerLevel) p.level()).getChunkSource().sendToTrackingPlayersAndSelf(p, new ClientboundSetPassengersPacket(p));
        // Tempo aus der Lage (Spieler bewegen sich selbst, ihr Bewegungsvektor stimmt auf dem Server nicht)
        Vec3 now = p.position();
        Vec3 v = f.last == null || f.last.distanceToSqr(now) > 400 ? Vec3.ZERO : now.subtract(f.last).scale(1 / 3.0);
        f.last = now;
        double speed = Math.hypot(v.x, v.z);
        boolean air = p.getAbilities().flying || !p.onGround();
        f.glide = air && !p.onGround() && !p.isPassenger() && speed > (f.glide ? GLIDE_STOP : GLIDE_START);
        if (f.glide) {
            glide(p, f, speed);
            trail(p, v, speed);
            return;
        }
        // Im Stand langsam und weit offen, im schnellen Flug flach und nach hinten gelegt
        f.phase += air ? 0.55 + Math.min(0.6, speed * 0.6) : 0.18;
        double flap = air ? Math.sin(f.phase) * (speed > 0.6 ? 0.18 : 0.42) + 0.18 : 0.22 + Math.sin(f.phase) * 0.05;
        double fold = air ? Math.min(0.55, speed * 0.45) : 0.35;
        float yaw = (float) Math.toRadians(p.yBodyRot);
        float alpha = (float) Math.PI - yaw;
        set(f.l, alpha, -flap, fold, -1);
        set(f.r, alpha, flap, -fold, 1);
        if (air) trail(p, v, speed);
    }

    /** Glutspur hinter dem Flieger und Fluegelschlag-Geraeusch. */
    private static void trail(ServerPlayer p, Vec3 v, double speed) {
        if (speed > 0.8 && Tasks.tick % 6 == 0 && v.lengthSqr() > 1e-4) {
            ServerLevel l = (ServerLevel) p.level();
            Vec3 back = p.position().add(0, f(p) ? 0.4 : 1.2, 0).subtract(v.normalize().scale(1.2));
            l.sendParticles(Effects.dust(Tasks.tick % 12 == 0 ? 0x2BFF6A : 0xD4141E, 1.4f), back.x, back.y, back.z, 3, 0.3, 0.2, 0.3, 0);
        }
        if (Tasks.tick % 36 == 0) ((ServerLevel) p.level()).playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, net.minecraft.sounds.SoundSource.PLAYERS, 0.35f, 1.2f);
    }

    private static boolean f(ServerPlayer p) { Flight x = ON.get(p.getUUID()); return x != null && x.glide; }

    /**
     * Gleiten: der Client zeichnet den Spieler liegend wie mit der Elytra (Drehung um die Fuesse
     * um -(90 + Blickneigung) Grad um die Querachse). Die Fluegel gehen mit: Ansatz am Ruecken, der
     * jetzt oben liegt, weit ausgebreitet, nur leichter Schlag. Mitfahrer sitzen auf Kopfhoehe (1,85).
     */
    private static void glide(ServerPlayer p, Flight f, double speed) {
        f.phase += 0.25 + Math.min(0.3, speed * 0.2);
        double flap = Math.sin(f.phase) * 0.12 + 0.05;
        float pitch = Math.max(-60f, Math.min(60f, p.getXRot()));
        float tilt = (float) Math.toRadians(-(90 + pitch));
        float alpha = (float) Math.PI - (float) Math.toRadians(p.yBodyRot);
        setGlide(f.l, alpha, tilt, -flap, -1);
        setGlide(f.r, alpha, tilt, flap, 1);
    }

    private static void setGlide(Display d, float alpha, float tilt, double flap, int side) {
        if (d == null || d.isRemoved()) return;
        Quaternionf body = new Quaternionf().rotateY(alpha).rotateX(tilt);
        Quaternionf q = new Quaternionf(body).rotateY(-side * 0.08f).rotateZ((float) flap);
        Vector3f off = new Quaternionf(body).transform(new Vector3f(side * 0.18f, 1.35f, 0.15f)).sub(0, 1.85f, 0);
        d.setTransformationInterpolationDelay(0);
        d.setTransformation(new Transformation(off, q, new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
    }

    /** Schulter am Ruecken: Mitfahrer sitzen auf Kopfhoehe, also nach unten und hinten versetzen. */
    private static void set(Display d, float alpha, double flap, double fold, int side) {
        if (d == null || d.isRemoved()) return;
        Quaternionf q = new Quaternionf().rotateY(alpha).rotateY((float) fold).rotateZ((float) flap);
        Vector3f off = new Quaternionf().rotateY(alpha).transform(new Vector3f(side * 0.18f, -0.5f, 0.3f));
        d.setTransformationInterpolationDelay(0);
        d.setTransformation(new Transformation(off, q, new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
    }
}
