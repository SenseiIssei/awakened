package dev.awakened.server.dungeon;

import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Admin-Eingriffe in laufende Gates, fuer /fa und das Admin-Menue. Jede
 * Methode liefert die Antwort fuer den Admin; der Spieler sieht nur, was das
 * Spiel ihm ohnehin zeigt (Siegel gebrochen, Raum gesaeubert ...).
 */
public final class AdminGate {
    private AdminGate() {}

    static void kill(ServerLevel l, Collection<UUID> ids) {
        for (UUID id : new ArrayList<>(ids)) if (l.getEntity(id) instanceof Mob m && m.isAlive()) m.kill(l);
    }

    private static List<Mob> mobs(Instance in) {
        String tag = "fs_inst:" + in.gate.id;
        return in.level().getEntitiesOfClass(Mob.class, in.region(), m -> m.isAlive() && m.entityTags().contains(tag));
    }

    private static String name(ServerPlayer p) { return p.getGameProfile().name(); }

    /** Laufende Instanz oder null, mit Grund in why[0]. */
    private static Instance running(ServerPlayer p, String[] why) {
        Instance in = Dungeons.of(p);
        if (in == null) { why[0] = name(p) + " ist in keinem Gate."; return null; }
        if (!in.built) { why[0] = "Das Gate baut sich noch auf."; return null; }
        if (in.cleared) { why[0] = "Das Gate ist schon bezwungen."; return null; }
        return in;
    }

    public static boolean inGate(ServerPlayer p) { return Dungeons.of(p) != null; }

    /** Gate nur fuer diesen einen Lauf: steht nirgends in der Welt und in keiner Liste. */
    static Gate hidden(Rank r, Style s, Theme th, Gate.Kind k) {
        Gate g = new Gate();
        g.id = -System.nanoTime();
        g.rank = r.name();
        g.style = s.name();
        g.kind = k.name();
        Theme[] all = Theme.values();
        g.theme = (th != null ? th : all[java.util.concurrent.ThreadLocalRandom.current().nextInt(all.length)]).name();
        g.dim = "minecraft:overworld";
        g.ticksLeft = 20L * 60 * 60 * 24;
        g.personal = true;
        return g;
    }

    /** /fa god: diese Spieler direkt in God-Dungeon n (ohne Pruefung). */
    public static String god(int n, Collection<ServerPlayer> ps) { return God.send(n, ps); }

    /** /fa kagerou: diese Spieler direkt in den Kampf (ohne Pruefung, aber mit echter Strafe!). */
    public static String kagerou(Collection<ServerPlayer> ps) { return Kagerou.send(ps); }

    /** /fa himmelstor: das Himmelstor als Vorschau (ohne Kampf, ohne Strafe). */
    public static String himmelstor(Collection<ServerPlayer> ps) { return Kagerou.preview(ps); }

    /** /fa himmelstor zu: alle offenen Himmelstore schliessen. */
    public static String himmelstorZu() { return Himmelstor.closeAll() + " Himmelstor(e) geschlossen."; }

    /** /fa endlos: diese Spieler gemeinsam in die endlosen Wellen schicken. */
    public static String endless(Rank r, Collection<ServerPlayer> ps) {
        Gate g = hidden(r, Style.WELLEN, null, Gate.Kind.NORMAL);
        List<String> sent = new ArrayList<>(), busy = new ArrayList<>();
        for (ServerPlayer p : ps) {
            if (Dungeons.of(p) != null || Dungeons.gateOf(p) != null) { busy.add(name(p)); continue; }
            Msg.title(p, Msg.t("ENDLOSE WELLEN", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Es hört nicht auf.", ChatFormatting.GRAY), 10, 60, 20);
            Dungeons.enter(p, g, true);
            sent.add(name(p));
        }
        if (sent.isEmpty()) return "Niemand geschickt" + (busy.isEmpty() ? "." : ", schon in einem Gate: " + String.join(", ", busy));
        return "Endlose Wellen [" + r.name() + "] " + g.theme().title + ": " + String.join(", ", sent) + (busy.isEmpty() ? "" : " (schon in einem Gate: " + String.join(", ", busy) + ")");
    }

    /** Kurzer Stand fuer das Menue. */
    public static List<String> info(ServerPlayer p) {
        List<String> out = new ArrayList<>();
        Instance in = Dungeons.of(p);
        if (in == null) {
            out.add(p.level().dimension() == Instances.DUNGEON ? "In der Dungeon-Welt, aber in keinem Gate" : "In keinem Gate");
            return out;
        }
        Gate g = in.gate;
        out.add(g.label() + (in.style != Style.KLASSISCH ? ", " + in.style.title : ""));
        out.add(in.cleared ? "Bezwungen" : !in.built ? "Baut sich auf" : "Läuft seit " + (Tasks.tick - in.startTick) / 1200 + " min");
        if (in.timeLimitTicks > 0 && !in.cleared) {
            long left = Math.max(0, in.timeLimitTicks - (Tasks.tick - in.startTick)) / 20;
            out.add("Zeit übrig " + left / 60 + ":" + String.format("%02d", left % 60));
        }
        out.add("Leben übrig " + Math.max(0, in.livesLeft(p.getUUID())) + "/" + in.maxLives());
        Riddle rd = in.harder.riddle;
        if (rd != null) out.add(rd.solved ? "Siegel gebrochen" : "Siegel offen: " + rd.title());
        if (in.harder.inCorridor(p)) out.add("Steckt im Zeitflur");
        try { out.addAll(in.progress(p)); } catch (Exception ignored) {}
        List<String> who = new ArrayList<>();
        for (ServerPlayer q : in.online()) who.add(name(q));
        out.add("Drin: " + String.join(", ", who));
        return out;
    }

    /** Nur das Raetsel: Siegel vor dem Boss, Kettenraum, Raetsel-Ebene. */
    public static String solve(ServerPlayer p) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        if (in.special != null) {
            String r = in.special.adminSolve(p, in.online());
            if (r != null) return r;
        }
        Riddle rd = in.harder.riddle;
        if (rd != null && !rd.solved) return rd.force() ? "Siegel gebrochen (" + rd.title() + "), der Weg zum Boss ist frei." : "Die Rätselkammer steht noch nicht.";
        return "Bei " + name(p) + " läuft gerade kein Rätsel.";
    }

    /** Aktuellen Abschnitt ueberspringen: Flur, Sprungpruefung, Raum, Ebene, Expeditionsabschnitt. */
    public static String skip(ServerPlayer p) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        if (in.harder.corridor != null && in.harder.corridor.admit(p)) return name(p) + " ist durch den Zeitflur.";
        if (in.special != null) {
            String r = in.special.adminSkip(p, in.online());
            return r != null ? r : "Bei dieser Bauart (" + in.style.title + ") geht kein Überspringen. Nimm \"Gate abschließen\".";
        }
        Room room = in.roomAt(p.getX(), p.getY(), p.getZ());
        if (room == null) {
            // Unter einer Sprungstrecke gefallen oder im Gang: der naechste Sprungraum zaehlt.
            for (Room r : in.layout.rooms) if (r.type == Room.Type.PARKOUR && r.entered && !r.cleared) { room = r; break; }
        }
        if (room == null) return name(p) + " steht in keinem Raum.";
        if (room.cleared && room.type != Room.Type.SHRINE) return "Dieser Raum ist schon geschafft.";
        switch (room.type) {
            case PARKOUR, SHRINE -> {
                if (room.shrine == null || room.shrineUsed) return "Hier gibt es nichts mehr zu schaffen.";
                BlockPos s = room.shrine;
                p.teleportTo(in.level(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
                p.fallDistance = 0;
                in.adminShrine(room, p);
                return room.type == Room.Type.PARKOUR ? "Sprungprüfung geschafft, Truhe steht." : "Schrein benutzt.";
            }
            case BOSS -> {
                if (room.alive.isEmpty()) return "Der Boss ist noch nicht erschienen.";
                kill(in.level(), room.alive);
                return "Boss besiegt.";
            }
            default -> {
                if (!room.entered) return "Diesen Raum hat noch keiner betreten.";
                room.wave = room.waves;
                kill(in.level(), room.alive);
                return "Raum geräumt.";
            }
        }
    }

    /** Alle Gegner dieser Instanz im Umkreis von 32 Bloecken um den Spieler. */
    public static String mobs(ServerPlayer p) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        int n = 0;
        for (Mob m : mobs(in)) if (m.distanceToSqr(p) < 32 * 32 && !m.getUUID().equals(in.bossId())) { m.kill(in.level()); n++; }
        return n + " Gegner um " + name(p) + " besiegt.";
    }

    /** Siegel brechen und in den Bossraum. */
    public static String boss(ServerPlayer p) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        if (in.special != null) return "Diese Bauart hat keinen Bossraum. Nimm \"Überspringen\".";
        Room boss = null;
        for (Room r : in.layout.rooms) if (r.type == Room.Type.BOSS) boss = r;
        if (boss == null) return "Kein Bossraum gefunden.";
        if (in.harder.riddle != null) in.harder.riddle.force();
        if (in.harder.corridor != null) in.harder.corridor.admit(p);
        BlockPos c = boss.center();
        p.teleportTo(in.level(), c.getX() + 0.5 + 4, c.getY() + 1, c.getZ() + 0.5 + 4, Set.of(), p.getYRot(), 0f, true);
        p.fallDistance = 0;
        return name(p) + " steht im Bossraum.";
    }

    /** Gate sofort bezwungen, mit Beute und Ausgang beim Spieler. */
    public static String win(ServerPlayer p) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        for (Mob m : mobs(in)) m.discard();
        for (Room r : in.layout.rooms) r.cleared = true;
        if (in.harder.corridor != null) in.harder.corridor.admit(p);
        in.finish(p.blockPosition());
        return in.gate.label() + " ist bezwungen, Beute und Ausgang stehen bei " + name(p) + ".";
    }

    /** Tode und verbrauchte Versuche in allen offenen Gates vergessen. */
    public static String forgive(ServerPlayer p) {
        UUID id = p.getUUID();
        int n = 0;
        for (Gate g : Gates.OPEN) {
            if (g.deaths.remove(id.toString()) != null) n++;
            if (g.over.remove(id.toString())) n++;
            if (g.instance != null) g.instance.forgive(id);
        }
        Gates.save();
        Dungeons.uncool(p);
        return name(p) + " hat wieder alle Leben und Versuche" + (n == 0 ? " (war nichts verbraucht)." : ".");
    }

    public static String addTime(ServerPlayer p, int minutes) {
        String[] why = {null};
        Instance in = running(p, why);
        if (in == null) return why[0];
        if (in.timeLimitTicks <= 0) return "Dieses Gate hat kein Zeitlimit.";
        in.timeLimitTicks += 1200L * minutes;
        return "+" + minutes + " Minuten für " + in.gate.label() + ".";
    }

    public static String out(ServerPlayer p) {
        Instance in = Dungeons.of(p);
        if (in == null) {
            if (p.level().dimension() == Instances.DUNGEON) { Instances.leave(p); return name(p) + " ist zurück aus der Dungeon-Welt."; }
            return name(p) + " ist in keinem Gate.";
        }
        in.adminOut(p);
        return name(p) + " ist draußen.";
    }

    // ── Gates in der Welt ────────────────────────────────────────────────

    public static List<Gate> open() { return new ArrayList<>(Gates.OPEN); }

    public static int inside(Gate g) { return g.instance == null || g.instance.closed ? 0 : g.instance.players.size(); }

    public static List<String> names(Gate g) {
        List<String> out = new ArrayList<>();
        if (g.instance != null) for (ServerPlayer q : g.instance.online()) out.add(name(q));
        return out;
    }

    public static String close(Gate g) {
        if (g.instance != null) g.instance.close(true);
        Gates.closed(g);
        return "Geschlossen: " + g.label() + ".";
    }

    /** Neben das Gate (nicht hinein, sonst zieht es einen gleich hinein). */
    public static boolean tp(ServerPlayer admin, Gate g) {
        ServerLevel lv = admin.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(g.dim)));
        if (lv == null) return false;
        admin.teleportTo(lv, g.x + 5.5, g.y, g.z + 0.5, Set.of(), 90f, 0f, true);
        return true;
    }

    public static String spawn(ServerPlayer admin, Rank r) {
        if (admin.level().dimension() != Level.OVERWORLD) return "Gates gehen nur in der Oberwelt.";
        Gate g = Gates.spawnNear(admin, r, null, null, true);
        return g == null ? "Hier ist kein Platz für ein Gate." : "Gate geöffnet: " + g.label() + ".";
    }
}
