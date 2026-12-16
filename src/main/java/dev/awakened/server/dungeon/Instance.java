package dev.awakened.server.dungeon;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Eine laufende Dungeon-Instanz zu einem Gate. */
public final class Instance {
    public final Gate gate;
    public final Rank rank;
    public final Theme theme;
    public Gate.Kind kind;
    public final long seed;
    public final BlockPos origin;
    public final Layout layout;
    public final Style style;
    /** Ablauf der Sonder-Bauarten, sonst null. */
    final Special special;
    /** Haertere Regeln dieses Laufs. */
    final Harder harder;
    final Builder builder;
    private final ServerLevel level;
    final RandomSource rnd;

    public boolean built, started, cleared, closed;
    public final Set<UUID> players = new HashSet<>();
    private final Set<UUID> participants = new HashSet<>();
    private final List<UUID> waiting = new ArrayList<>();
    long startTick, clearTick;
    private long emptySince = -1;
    long timeLimitTicks;
    /** So lange bleibt ein bezwungenes Gate hoechstens noch offen. */
    static final int CLEAR_TICKS = 20 * 180;
    /** Beute und Ausgang nach dem Sieg. */
    Victory victory;
    private ServerBossEvent timerBar;
    private UUID boss;
    private BlockPos exit;
    private final Map<UUID, Long> lastFall = new HashMap<>();
    private double power;
    /** Gegnerstaerke dieses Takts (Difficulty.of), damit eine Welle nicht je Gegner neu rechnet. */
    Difficulty.Scale scaleCache;
    long scaleTick = -1;
    /** Tode in diesem Lauf (zaehlt nur, wenn Gates mehrere Versuche erlauben). */
    private final Map<UUID, Integer> deaths = new HashMap<>();
    /** Schatztruhen: leer und geschlossen verschwinden sie. */
    final List<BlockPos> chests = new ArrayList<>();

    Instance(Gate gate, ServerLevel level) {
        this.gate = gate;
        this.rank = gate.rank();
        this.theme = gate.theme();
        this.kind = gate.kind();
        this.level = level;
        this.seed = level.getRandom().nextLong();
        this.rnd = RandomSource.create(seed ^ 0x5eedL);
        this.origin = Instances.allocate();
        this.style = gate.style();
        this.special = Special.create(style, this);
        this.layout = special != null ? Layout.empty() : gate.tutorial ? Layout.tutorial() : Layout.generate(rank, kind, style, rnd);
        this.harder = new Harder(this);
        this.builder = new Builder(level, this);
        if (special != null) builder.plan(special);
        this.power = gate.tutorial ? 0.55 : gate.turnedRed ? dev.awakened.server.core.Cfg.I.gates.redTurnPower : kind == Gate.Kind.RED ? 1.3 : 1.0;
        this.power *= God.power(gate.god) * Pfad.power(gate) * Pruefungen.power(gate);
    }

    public ServerLevel level() { return level; }

    public AABB region() {
        int span = special != null ? special.span() : layout.cells * layout.stride;
        return new AABB(origin.getX() - (harder.corridor != null ? Corridor.WEST : 8), 0, origin.getZ() - 8, origin.getX() + span + 8, 256, origin.getZ() + span + 8);
    }

    private Room start() { return layout.rooms.get(0); }
    private Vec3 startPos() { return special != null ? special.start() : Vec3.atBottomCenterOf(start().center()); }
    double power() { return power; }

    /** Wer gerade im Gate kaempft: online, in der Dungeon-Welt, nicht Kreativ/Zuschauer. Abgemeldete zaehlen nicht. */
    List<ServerPlayer> fighters() {
        List<ServerPlayer> o = new ArrayList<>();
        for (UUID id : players) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level && !p.isCreative() && !p.isSpectator()) o.add(p);
        }
        return o;
    }

    /** Spieler fuer Gegnerzahlen, mindestens 1. */
    int headcount() {
        int n = 0;
        for (UUID id : players) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level && !p.isCreative() && !p.isSpectator()) n++;
        }
        return Math.max(1, n);
    }

    /**
     * Jeder Gegner dieser Instanz entsteht hier: Gate-Staerke (rot, Gott, Pfad, Pruefung)
     * mal Gear-Score-Aufschlag, Leben zusaetzlich nach Gruppengroesse.
     * single = Einzelgegner (Boss, Zwischenboss, Captain), die mit der Gruppe staerker wachsen.
     */
    Mob mob(double x, double y, double z, String id, double extra, boolean single) {
        Difficulty.Scale s = Difficulty.of(this, single);
        return Mobs.spawn(level, x, y, z, id, rank, power * s.all() * extra, s.hp());
    }

    // ── Betreten ────────────────────────────────────────────────────────

    void join(ServerPlayer p) {
        if (closed) return;
        if (!cleared && !p.isCreative() && livesLeft(p.getUUID()) <= 0) {
            Dungeons.denied(p);
            Dungeons.cooldown(p);
            return;
        }
        if (cleared) {
            // Wer lebend hinausging, darf zurueck, um seine Beute zu holen.
            if (!participants.contains(p.getUUID()) || livesLeft(p.getUUID()) <= 0) {
                Msg.sys(p, "Dieses Gate ist schon bezwungen.");
                Dungeons.cooldown(p);
                return;
            }
            Vec3 at = Vec3.atBottomCenterOf(exit);
            if (victory.chest != null) at = Vec3.atBottomCenterOf(victory.chest).add(0, 1.05, 0);
            Instances.enter(p, level, at, 0f);
            players.add(p.getUUID());
            loot(p);
            Msg.sys(p, "Das Gate ist bezwungen.");
            return;
        }
        if (kind == Gate.Kind.RED && started && (gate.turnedRed || Tasks.tick - startTick > 20 * 60)) {
            Msg.sys(p, Msg.t("Das rote Gate ist versiegelt. Niemand kommt mehr hinein.", ChatFormatting.RED));
            Dungeons.cooldown(p);
            return;
        }
        if (!built) {
            if (!waiting.contains(p.getUUID())) waiting.add(p.getUUID());
            Msg.title(p, Msg.t("Gate wird betreten", ChatFormatting.AQUA, ChatFormatting.BOLD), Msg.t("Die Instanz entsteht ...", ChatFormatting.GRAY), 5, 40, 10);
            return;
        }
        teleportIn(p);
    }

    private void teleportIn(ServerPlayer p) {
        boolean hall = !harder.waiting();
        Instances.enter(p, level, hall ? startPos() : harder.corridor.entry(), hall && special != null ? special.startYaw() : 0f);
        players.add(p.getUUID());
        participants.add(p.getUUID());
        if (!started) {
            started = true;
            startTick = Tasks.tick;
            if (kind != Gate.Kind.RED && !gate.tutorial && gate.god == 0 && !style.command() && rnd.nextDouble() < dev.awakened.server.core.Cfg.I.gates.redTurnChance) turnRed(p);
            if (kind == Gate.Kind.TIMED || kind == Gate.Kind.PARKOUR) {
                int rooms = layout.rooms.size();
                timeLimitTicks = 20L * 60 * (special != null ? special.minutes() : style == Style.KOLOSS ? 10 + rooms * 2 : kind == Gate.Kind.TIMED ? 4 + rooms : 8 + rooms * 2 + (int) layout.rooms.stream().filter(r -> r.type == Room.Type.PARKOUR).count() * 4);
                if (!hall) timeLimitTicks += harder.corridor.limit;
                timerBar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Zeit"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
            }
        }
        Component sub = Component.empty().append(Msg.rank(rank)).append(Msg.t(" " + theme.title, ChatFormatting.GRAY));
        Msg.title(p, Msg.t(kind.title, kind == Gate.Kind.RED ? ChatFormatting.DARK_RED : ChatFormatting.AQUA, ChatFormatting.BOLD), sub, 10, 60, 20);
        Msg.privateSound(p, SoundEvents.PORTAL_TRAVEL, 0.4f, 1.4f);
        if (special != null && hall) special.onJoin(p);
        if (timerBar != null) timerBar.addPlayer(p);
    }

    /** Aus dem Zeitflur in den eigentlichen Dungeon. */
    void intoHall(ServerPlayer p) {
        Vec3 at = startPos();
        p.fallDistance = 0;
        p.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), special != null ? special.startYaw() : 0f, 0f, true);
        p.fallDistance = 0;
        if (special != null) special.onJoin(p);
    }

    /** Das Gate faerbt sich rot: staerker, von aussen versiegelt, bessere Beute. */
    private void turnRed(ServerPlayer first) {
        kind = Gate.Kind.RED;
        gate.kind = Gate.Kind.RED.name();
        gate.turnedRed = true;
        power = dev.awakened.server.core.Cfg.I.gates.redTurnPower;
        Gates.refresh(gate);
        Msg.broadcast(level.getServer(), Msg.sys("").append(Msg.t("Das Gate [" + rank.name() + "] " + theme.title + " hat sich rot gefärbt! ", ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Msg.t("Niemand kommt mehr hinein, und wer drin ist, kommt erst nach dem Boss wieder heraus.", ChatFormatting.RED)));
        Tasks.later(10, () -> {
            for (UUID id : players) {
                ServerPlayer q = level.getServer().getPlayerList().getPlayer(id);
                if (q == null) continue;
                Msg.title(q, Msg.t("ROTES GATE", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t("Der Ausgang ist versiegelt.", ChatFormatting.RED), 5, 70, 20);
                Msg.privateSound(q, SoundEvents.WITHER_SPAWN, 0.8f, 0.6f);
            }
        });
    }

    /** War schon in diesem Lauf (darf zurueck, auch wenn inzwischen etwas fehlt). */
    boolean knows(UUID id) { return participants.contains(id); }

    /** Drin oder noch in der Warteschlange, waehrend die Instanz entsteht. */
    boolean has(UUID id) { return players.contains(id) || waiting.contains(id); }

    int maxLives() { return gate.maxLives(); }
    int livesLeft(UUID id) { return dev.awakened.server.core.Cfg.I.gates.oneTry ? gate.livesLeft(id) : maxLives() - deaths.getOrDefault(id, 0); }

    /** Dieser Lauf ist vorbei: wer dabei war, hat seinen Versuch in diesem Gate verbraucht. */
    private void spend() {
        if (!started || cleared || gate.tutorial || !dev.awakened.server.core.Cfg.I.gates.oneTry) return;
        for (UUID id : participants) gate.over.add(id.toString());
        Gates.save();
    }

    public boolean canLeave() { return kind != Gate.Kind.RED || cleared; }

    void leave(ServerPlayer p, boolean teleport) {
        players.remove(p.getUUID());
        if (timerBar != null) timerBar.removePlayer(p);
        if (teleport) Instances.leave(p);
    }

    // ── Takt ────────────────────────────────────────────────────────────

    void tick(MinecraftServer server) {
        if (closed) return;
        if (!built) {
            if (builder.step(style == Style.KOLOSS ? 1 : 2)) {
                built = true;
                for (UUID id : waiting) {
                    ServerPlayer p = server.getPlayerList().getPlayer(id);
                    if (p != null) teleportIn(p);
                }
                waiting.clear();
            }
            return;
        }
        List<ServerPlayer> inside = new ArrayList<>();
        for (UUID id : new ArrayList<>(players)) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            // Per Befehl aus dem Dungeon geholt: gehoert nicht mehr dazu.
            if (p != null && p.level() != level) { leave(p, false); if (victory != null) victory.settle(p); continue; }
            if (p != null && p.level() == level && region().contains(p.position())) inside.add(p);
        }
        if (inside.isEmpty()) {
            if (emptySince < 0) emptySince = Tasks.tick;
            boolean lost = started && !cleared && players.isEmpty();
            if (lost) for (UUID id : participants) if (livesLeft(id) > 0 && server.getPlayerList().getPlayer(id) != null) lost = false;
            int wait = !started ? 120 : Math.max(cleared ? 45 : dev.awakened.server.core.Cfg.I.gates.rejoinSeconds, special != null ? special.emptySeconds() : 45);
            if (lost || Tasks.tick - emptySince > 20L * wait || (cleared && allDone(server))) { spend(); close(false); }
            return;
        }
        emptySince = -1;
        if (gate.god > 0 && started && !cleared) God.tick(this, inside, Tasks.tick - startTick);
        if (gate.heroic != 0 && started && !cleared) Pfad.tick(this, inside, Tasks.tick - startTick);

        if (timerBar != null && !cleared) {
            long left = timeLimitTicks - (Tasks.tick - startTick);
            if (left <= 0) { fail(inside, "Die Zeit ist abgelaufen."); return; }
            if (Tasks.tick % 10 == 0) {
                timerBar.setProgress(Math.max(0f, Math.min(1f, left / (float) timeLimitTicks)));
                timerBar.setName(Msg.t("Zeit: " + (left / 1200) + ":" + String.format("%02d", (left / 20) % 60), left < 1200 ? ChatFormatting.RED : ChatFormatting.YELLOW));
                if (left < 1200) timerBar.setColor(BossEvent.BossBarColor.RED);
            }
        }

        harder.tick(inside);
        if (special != null && !harder.waiting()) {
            special.age++;
            if (!cleared) special.tick(inside);
            special.tickDebris();
            special.ambient(inside);
        }
        for (ServerPlayer p : inside) {
            if (harder.inCorridor(p)) continue;
            Room room = roomAt(p.getX(), p.getY(), p.getZ());
            if (room != null && !room.entered) enter(room, p);
            VoidFloor pit = pitFor(p, room);
            VoidFloor.Fall fall = pit == null ? VoidFloor.Fall.NONE : pit.check(p, special != null && special.pitWalkable());
            if (fall == VoidFloor.Fall.RESET) reset(p, room);
            else if (fall == VoidFloor.Fall.VOID || (special != null ? special.fallen(p) : p.getY() < origin.getY() - (pit != null ? 20 : 6))) fell(p, room);
            if (room != null && room.shrine != null && !room.shrineUsed && p.blockPosition().equals(room.shrine) && (room.band == null || room.band.geschafft(p))) shrine(room, p);
        }
        for (Room room : layout.rooms) {
            if (room.pit != null && room.entered) room.pit.tick();
            if (room.band == null || !room.entered) continue;
            List<ServerPlayer> hier = new ArrayList<>();
            for (ServerPlayer p : inside) if (p.level() == level && room.inside(p.getX(), p.getY(), p.getZ())) hier.add(p);
            room.band.tick(level, hier, theme, Vec3.atBottomCenterOf(room.checkpoint), () -> closed);
        }
        for (Room room : layout.rooms) {
            if (!room.entered || room.cleared) continue;
            switch (room.type) {
                case COMBAT, ELITE, TRAP, TREASURE, MINIBOSS, HORDE -> combat(room);
                case BOSS -> bossTick(room);
                default -> {}
            }
            if (room.type == Room.Type.TRAP && !room.cleared && Tasks.tick % 50 == 0) traps(room);
        }
        if (victory != null) victory.tick(inside);
        if (Tasks.tick % 10 == 0) chests.removeIf(this::emptied);
        if (cleared && Tasks.tick - clearTick == CLEAR_TICKS - 600) for (ServerPlayer p : inside) Msg.sys(p, Msg.t("Das Gate schließt sich in 30 Sekunden.", ChatFormatting.RED));
        if (cleared && Tasks.tick - clearTick > CLEAR_TICKS) {
            for (ServerPlayer p : inside) Msg.sys(p, "Die Instanz löst sich auf.");
            close(true);
        }
    }

    Room roomAt(double x, double y, double z) {
        for (Room r : layout.rooms) if (r.min != null && r.inside(x, y, z)) return r;
        return null;
    }

    private void enter(Room room, ServerPlayer p) {
        room.entered = true;
        if (gate.tutorial) for (ServerPlayer q : nearby(room)) Hooks.act(q, "tutroom:" + room.type.name());
        int n = headcount();
        switch (room.type) {
            case COMBAT -> {
                room.waves = 2 + (rank.ordinal() >= 3 ? 1 : 0) + (rank.ordinal() >= 6 ? 1 : 0);
                seal(room, true);
                wave(room, n);
            }
            case ELITE -> {
                room.waves = 1;
                seal(room, true);
                spawn(room, pick(theme.elites), n, Special.few(rank, 2 + (rank.ordinal() >= 4 ? 1 : 0)), 1.1);
                spawn(room, pick(theme.mobs), n, Special.few(rank, 2 + rank.ordinal() / 3), 1.0);
                room.wave = 1;
                announce(room, "Elite-Gegner!");
            }
            case TRAP -> {
                room.waves = 1;
                seal(room, true);
                spawn(room, pick(theme.mobs), n, Special.few(rank, 3 + rank.ordinal() / 2), 1.0);
                room.wave = 1;
                announce(room, "Klick.");
            }
            case MINIBOSS -> {
                room.waves = 1;
                seal(room, true);
                room.wave = 1;
                String id = room.miniboss != null ? room.miniboss : theme.boss;
                spawnBossLike(room, id, n, 0.5);
                spawn(room, pick(theme.mobs), n, Special.few(rank, 2 + rank.ordinal() / 3), 0.8);
                for (ServerPlayer q : nearby(room)) Msg.title(q, Msg.t("ZWISCHENBOSS", ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Msg.t(Mobs.SPECS.get(id) != null ? Mobs.SPECS.get(id).name : "", ChatFormatting.RED), 8, 45, 12);
            }
            case HORDE -> {
                room.waves = 2 + rank.ordinal() / 3;
                seal(room, true);
                wave(room, n);
                for (ServerPlayer q : nearby(room)) Msg.title(q, Msg.t("HORDE", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(room.waves + " Wellen", ChatFormatting.RED), 8, 40, 12);
            }
            case TREASURE -> {
                room.waves = 1;
                spawn(room, pick(theme.elites), n, 1, 0.8);
                room.wave = 1;
            }
            case BOSS -> {
                seal(room, true);
                for (ServerPlayer q : nearby(room)) {
                    Msg.title(q, Msg.t("BOSS", ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                            Msg.t(Mobs.SPECS.get(theme.boss) != null ? Mobs.SPECS.get(theme.boss).name : "", ChatFormatting.RED), 10, 50, 15);
                    Msg.privateSound(q, SoundEvents.WITHER_SPAWN, 0.7f, 0.7f);
                }
                Tasks.later(60, () -> { if (!closed) spawnBoss(room, n); });
            }
            case PARKOUR, SHRINE -> {}
            default -> room.cleared = true;
        }
    }

    private void spawnBoss(Room room, int n) {
        BlockPos c = room.center();
        Effects.burst(level, Vec3.atCenterOf(c), ParticleTypes.EXPLOSION_EMITTER, 2, 0.5, 0);
        Effects.ring(level, Vec3.atBottomCenterOf(c), 4, ParticleTypes.SOUL_FIRE_FLAME, 48);
        Mob b = mob(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, theme.boss, 1.15, true);
        if (b != null) {
            boss = b.getUUID();
            b.addTag("fs_inst:" + gate.id);
            room.alive.add(boss);
        }
    }

    /** Zwischenboss in einem Raum (zaehlt wie ein Raumgegner). */
    private void spawnBossLike(Room room, String id, int n, double f) {
        BlockPos c = room.center();
        Mob b = mob(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, id, f, true);
        if (b == null) return;
        b.addTag("fs_inst:" + gate.id);
        b.addTag("fs_midboss");
        room.alive.add(b.getUUID());
        Effects.burst(level, Vec3.atCenterOf(c), ParticleTypes.EXPLOSION_EMITTER, 1, 0.3, 0);
    }

    /** Seit wann ein Gegner nicht mehr auffindbar ist (verschwunden ohne Tod, z. B. friedlich, Befehl, Verwandlung). */
    private final Map<UUID, Long> missing = new HashMap<>();

    private boolean vanished(Room room, UUID id) {
        if (!level.isPositionEntityTicking(room.center())) return false;
        long since = missing.computeIfAbsent(id, k -> Tasks.tick);
        if (Tasks.tick - since < 100) return false;
        missing.remove(id);
        return true;
    }


    private String pick(List<String> l) { return l.get(rnd.nextInt(l.size())); }

    private void wave(Room room, int n) {
        room.wave++;
        int count = 5 + rank.ordinal() / 2 + (n - 1) * 3 + (kind == Gate.Kind.TIMED ? 1 : 0);
        if (room.type == Room.Type.HORDE) count = (int) (count * 2.0);
        else if (room.size > Layout.ROOM) count = (int) Math.round(count * (1 + (room.size - Layout.ROOM) / 24.0));
        count = Math.min(Special.cap(rank, n) * (room.type == Room.Type.HORDE ? 3 : 2) / 2, Special.few(rank, count));
        double weak = room.type == Room.Type.HORDE ? 0.55 : 1;
        for (int i = 0; i < count; i++) spawn(room, pick(theme.mobs), n, 1, weak);
        if (rank.ordinal() >= 4 && rnd.nextFloat() < 0.4f) spawn(room, pick(theme.elites), n, 1, 1);
        announce(room, "Welle " + room.wave + "/" + room.waves);
    }

    private void spawn(Room room, String id, int players, int count, double extra) {
        for (int i = 0; i < count; i++) {
            BlockPos at = null;
            for (int t = 0; t < 20; t++) {
                BlockPos p = room.min.offset(3 + rnd.nextInt(room.size - 6), 1, 3 + rnd.nextInt(room.size - 6));
                if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && !level.getBlockState(p.below()).isAir()) { at = p; break; }
            }
            if (at == null) at = room.center();
            Effects.burst(level, Vec3.atCenterOf(at), ParticleTypes.LARGE_SMOKE, 10, 0.3, 0.02);
            Mob m = mob(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, id, extra, false);
            if (m != null) {
                m.addTag("fs_inst:" + gate.id);
                room.alive.add(m.getUUID());
                Player near = level.getNearestPlayer(m, 40);
                if (near != null) m.setTarget(near);
            }
        }
    }

    private void combat(Room room) {
        room.alive.removeIf(id -> {
            if (Dungeons.DEAD.remove(id)) return true;
            Entity e = level.getEntity(id);
            if (e == null) return vanished(room, id);
            missing.remove(id);
            return e.isRemoved();
        });
        if (!room.alive.isEmpty()) return;
        if (room.wave < room.waves) { wave(room, headcount()); return; }
        room.cleared = true;
        seal(room, false);
        for (ServerPlayer q : nearby(room)) {
            Msg.actionbar(q, Msg.t("Raum gesäubert", ChatFormatting.GREEN));
            Msg.privateSound(q, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.6f);
            Hooks.giveXp.accept(q, (long) (15 * rank.power), "Raum");
        }
    }

    private void bossTick(Room room) {
        if (boss == null) return;
        if (!Dungeons.DEAD.remove(boss)) {
            Entity b = level.getEntity(boss);
            // Entladen ist nicht besiegt; nur echter Tod oder entfernt (z. B. /kill) zaehlt.
            if (b == null) {
                // Wirklich weg (nicht nur entladen): der Boss kehrt zurueck, sonst waere das Gate unloesbar.
                if (vanished(room, boss)) { room.alive.remove(boss); spawnBoss(room, headcount()); }
                return;
            }
            missing.remove(boss);
            if (b instanceof Mob m) Hazard.arena(level, Vec3.atBottomCenterOf(room.center()), room.size / 2.0 - 2, rank.ordinal(), rank.power, m.getHealth() / m.getMaxHealth(), nearby(room), rnd, Tasks.tick - startTick);
            if (!b.isRemoved()) return;
        }
        room.cleared = true;
        seal(room, false);
        clear(room.center());
    }

    private void traps(Room room) {
        for (ServerPlayer p : nearby(room)) {
            BlockPos at = p.blockPosition();
            Vec3 c = Vec3.atBottomCenterOf(at);
            Effects.ring(level, c, 1.6, theme == Theme.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.FLAME, 18);
            Tasks.later(22, () -> {
                if (closed) return;
                Effects.burst(level, c.add(0, 0.5, 0), theme == Theme.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.LAVA, 25, 0.8, 0.1);
                for (ServerPlayer q : level.getPlayers(q -> q.position().distanceToSqr(c) < 3.2)) {
                    q.hurtServer(level, level.damageSources().magic(), (float) (2 + rank.power));
                    if (theme == Theme.ICE) q.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
                    else q.igniteForSeconds(3);
                }
            });
        }
    }

    /** Gepluenderte Truhe verschwindet. */
    private boolean emptied(BlockPos b) {
        if (!level.isLoaded(b)) return false;
        if (!(level.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c)) return true;
        if (!c.isEmpty() || net.minecraft.world.level.block.entity.ChestBlockEntity.getOpenCount(level, b) > 0) return false;
        level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
        Effects.burst(level, Vec3.atCenterOf(b), ParticleTypes.POOF, 20, 0.4, 0.03);
        level.playSound(null, b, SoundEvents.CHEST_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.5f);
        return true;
    }

    /** Boden mit Void-Feldern unter der Sprungstrecke, an der dieser Spieler gerade ist (oder null). */
    VoidFloor pitFor(ServerPlayer p, Room room) {
        if (special != null) return special.pit(p);
        if (room != null) return room.pit;
        for (Room r : layout.rooms) if (r.pit != null && r.pit.over(p.getX(), p.getZ()) && p.getY() < origin.getY()) return r.pit;
        return null;
    }

    /** Auf festen Boden gefallen: zurueck zum Anfang der Sprungstrecke. */
    private void reset(ServerPlayer p, Room room) {
        Room target = room != null ? room : roomAt(p.getX(), origin.getY() + 2, p.getZ());
        if (target == null && special == null) for (Room r : layout.rooms) if (r.pit != null && r.pit.over(p.getX(), p.getZ())) target = r;
        Vec3 back = special != null ? special.back(p) : anfang(target, p);
        p.fallDistance = 0;
        p.teleportTo(level, back.x, back.y, back.z, java.util.Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.needsSync = true;
        Msg.privateSound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }

    private void fell(ServerPlayer p, Room room) {
        Long last = lastFall.get(p.getUUID());
        if (last != null && Tasks.tick - last < 10) return;
        lastFall.put(p.getUUID(), Tasks.tick);
        if (!cleared && !p.isCreative() && !gate.tutorial && (special == null || special.deadlyFall())) {
            // Absturz ist der Tod: hinaus, Sachen bleiben.
            p.hurtServer(level, level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            return;
        }
        Room target = room;
        if (target == null) target = roomAt(p.getX(), origin.getY() + 2, p.getZ());
        Vec3 back = special != null ? special.back(p) : anfang(target, p);
        p.teleportTo(level, back.x, back.y, back.z, java.util.Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.needsSync = true;
        if (special != null ? special.fallDamage() > 0 : kind == Gate.Kind.PARKOUR) p.hurtServer(level, level.damageSources().fall(), special != null ? special.fallDamage() : 2f);
        Msg.actionbar(p, Msg.t("Zurück zum Kontrollpunkt", ChatFormatting.YELLOW));
        Msg.privateSound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }

    /** Wohin nach einem Sturz im Sprungraum: letzter Kontrollpunkt, sonst der Eingang. */
    private Vec3 anfang(Room room, ServerPlayer p) {
        if (room == null || room.checkpoint == null) return Vec3.atBottomCenterOf(start().center());
        Vec3 v = room.band == null ? null : room.band.zurueck(p);
        return v != null ? v : Vec3.atBottomCenterOf(room.checkpoint);
    }

    /** Ist hier eine Sprungstrecke (Traenke und Bewegungskuenste wirken nicht)? */
    boolean jumpArea(ServerPlayer p) {
        if (!built || closed || cleared) return false;
        if (special != null) return special.jumpArea(p);
        Room r = roomAt(p.getX(), p.getY(), p.getZ());
        return r != null && r.type == Room.Type.PARKOUR && !r.cleared;
    }

    private void shrine(Room room, ServerPlayer p) {
        room.shrineUsed = true;
        if (room.type == Room.Type.PARKOUR) {
            // Ziel der Sprungpruefung: Truhe mit Beute
            room.cleared = true;
            if (room.band != null) room.band.offen = true;
            builder.bruecke(room);
            builder.chest(room.shrine.offset(1, 0, 0), Rewards.treasure(rank, theme, rnd), Direction.SOUTH);
            for (ServerPlayer q : nearby(room)) {
                Msg.title(q, Msg.t("Geschafft!", ChatFormatting.GREEN, ChatFormatting.BOLD), Component.empty(), 5, 30, 10);
                Hooks.giveXp.accept(q, (long) (25 * rank.power), "Sprungprüfung");
            }
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
            return;
        }
        room.cleared = true;
        String[] names = {"Stärke", "Widerstand", "Regeneration", "Schnelligkeit", "Absorption", "Eile"};
        int pickN = rnd.nextInt(names.length);
        for (ServerPlayer q : nearby(room)) {
            MobEffectInstance e = switch (pickN) {
                case 0 -> new MobEffectInstance(MobEffects.STRENGTH, 20 * 300, 0);
                case 1 -> new MobEffectInstance(MobEffects.RESISTANCE, 20 * 300, 0);
                case 2 -> new MobEffectInstance(MobEffects.REGENERATION, 20 * 120, 0);
                case 3 -> new MobEffectInstance(MobEffects.SPEED, 20 * 300, 1);
                case 4 -> new MobEffectInstance(MobEffects.ABSORPTION, 20 * 300, 2);
                default -> new MobEffectInstance(MobEffects.HASTE, 20 * 300, 1);
            };
            q.addEffect(e);
            q.heal(q.getMaxHealth());
            Msg.title(q, Msg.t("Segen", ChatFormatting.GOLD, ChatFormatting.BOLD), Msg.t(names[pickN], ChatFormatting.YELLOW), 5, 30, 10);
            Msg.privateSound(q, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.2f);
        }
        Effects.ring(level, Vec3.atBottomCenterOf(room.shrine), 2.5, ParticleTypes.TOTEM_OF_UNDYING, 40);
    }

    private void seal(Room room, boolean on) {
        for (Room.Dir d : room.doors) for (BlockPos p : Builder.doorBlocks(room, d)) {
            level.setBlockAndUpdate(p, on ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        if (on) level.playSound(null, room.center(), SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 1.5f, 0.6f);
    }

    private void announce(Room room, String text) {
        for (ServerPlayer q : nearby(room)) Msg.actionbar(q, Msg.t(text, ChatFormatting.RED, ChatFormatting.BOLD));
    }

    private List<ServerPlayer> nearby(Room room) {
        AABB box = room.box().inflate(6);
        return level.getPlayers(p -> box.contains(p.position()));
    }

    // ── Ende ────────────────────────────────────────────────────────────

    /** Sonder-Dungeon geschafft: Ausgang an dieser Stelle. */
    void finish(BlockPos at) { if (!cleared && !closed) clear(at); }

    private void clear(BlockPos exitAt) {
        cleared = true;
        clearTick = Tasks.tick;
        exit = exitAt;
        victory = new Victory(this, exitAt);
        int seconds = (int) ((Tasks.tick - startTick) / 20);
        MinecraftServer server = level.getServer();
        List<String> names = new ArrayList<>();
        for (UUID id : participants) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            names.add(p.getGameProfile().name());
            boolean present = players.contains(id);
            Msg.title(p, Msg.t("DUNGEON BEZWUNGEN", ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Msg.t("Zeit " + seconds / 60 + ":" + String.format("%02d", seconds % 60), ChatFormatting.YELLOW), 10, 70, 20);
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            if (!present) continue;
            Hooks.giveXp.accept(p, Math.round(Rewards.xp(rank, kind, participants.size()) * (gate.turnedRed ? 1.3 : 1.0) * style.xp * (1 + gate.god)), "Gate");
            loot(p);
            var d = Store.get(p);
            d.dungeons++;
            d.clears.merge(rank.name(), 1, Integer::sum);
            d.bestTimes.merge(style.name() + ":" + rank.name(), seconds, Math::min);
            if (gate.god > 0) God.credit(p, gate.god);
            else if (Pfad.is(style)) Pfad.credit(p, style, gate); // vor styleClears: alte Arche-Siege zaehlen nur, wenn es schon vorher welche gab
            else if (d.god > 0 && rank == dev.awakened.server.core.Rank.SSS && !gate.tutorial) GodHall.give(p, GodHall.points(0, false, true), "SSS-Gate");
            d.styleClears.merge(style.name(), 1, Integer::sum);
            for (Hooks.Clear c : Hooks.DUNGEON_CLEAR) {
                try { c.on(p, rank, kind.name().toLowerCase(), seconds); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Clear-Hook", e); }
            }
            if (victory.chest == null) Msg.sys(p, "Beute erhalten.");
        }
        harder.cleared();
        if (timerBar != null) timerBar.removeAllPlayers();
        if (!gate.tutorial) Msg.broadcast(server, Msg.sys("").append(Msg.t(gate.label(), Msg.rankColor(rank))).append(Msg.t(" wurde von " + String.join(", ", names) + " bezwungen.", ChatFormatting.WHITE)));
        else for (UUID id : participants) { ServerPlayer q = server.getPlayerList().getPlayer(id); if (q != null) Hooks.act(q, "tutorial_gate"); }
        gate.cleared = true;
        Gates.refresh(gate);
    }

    /** Persoenliche Beute auslegen. */
    private void loot(ServerPlayer p) {
        if (victory.has(p.getUUID())) return;
        ItemStack egg = Rewards.pet(rank, (kind == Gate.Kind.RED ? 1.6 : 1) * (gate.turnedRed ? 1.6 : 1) * (1 + 0.25 * style.loot), rnd);
        List<ItemStack> items = new ArrayList<>(Rewards.clear(rank, kind, style, theme, rnd, gate.turnedRed));
        // God-Dungeons: je Stufe ein weiterer Beutewurf.
        for (int i = 0; i < gate.god; i++) items.addAll(Rewards.clear(rank, kind, style, theme, rnd, true));
        // Heldenmodus des Sternenpfads: ein weiterer Beutewurf.
        if (gate.heroic != 0) items.addAll(Rewards.clear(rank, kind, style, theme, rnd, true));
        items.addAll(harder.bonus(p));
        if (!gate.tutorial) {
            items.addAll(dev.awakened.server.gear.Kisten.drop(rank, kind == Gate.Kind.RED || gate.turnedRed, rnd));
        }
        victory.grant(p, items, egg);
    }

    /** Keiner mehr drin, und kein Teilnehmer draussen, dessen Beute noch wartet. */
    private boolean allDone(MinecraftServer server) {
        if (!players.isEmpty()) return false;
        for (UUID id : participants) if (!victory.has(id) && livesLeft(id) > 0 && server.getPlayerList().getPlayer(id) != null) return false;
        return true;
    }

    /** Durch das Ausgangsportal. */
    void walkOut(ServerPlayer p) {
        leave(p, true);
        Dungeons.cooldown(p);
        Msg.privateSound(p, SoundEvents.PORTAL_TRAVEL, 0.3f, 1.6f);
        if (players.isEmpty()) return; // das Gate schliesst sich gleich und meldet es selbst
        Msg.sys(p, "Du bist draußen. Das Gate schließt sich, sobald alle heraus sind.");
    }

    /** Zeilen fuer die Anzeige rechts. */
    List<String> progress(ServerPlayer p) {
        if (special != null) return special.lines(p);
        List<String> out = new ArrayList<>();
        long need = layout.rooms.stream().filter(r -> r.type != Room.Type.START).count();
        long done = layout.rooms.stream().filter(r -> r.type != Room.Type.START && (r.cleared || r.shrineUsed)).count();
        out.add("Räume " + done + "/" + need);
        Room r = roomAt(p.getX(), p.getY(), p.getZ());
        if (r != null && r.entered && !r.cleared) {
            switch (r.type) {
                case COMBAT, HORDE -> { out.add("Welle " + r.wave + "/" + r.waves); out.add(r.alive.size() + " Gegner"); }
                case ELITE -> { out.add("Elite-Raum"); out.add(r.alive.size() + " Gegner"); }
                case TRAP -> { out.add("Fallenraum"); out.add(r.alive.size() + " Gegner"); }
                case MINIBOSS -> { out.add("Zwischenboss"); out.add(r.alive.size() + " Gegner"); }
                case TREASURE -> out.add("Schatzkammer");
                case PARKOUR -> out.add("Sprungprüfung");
                case SHRINE -> out.add("Schrein");
                case BOSS -> out.add("Bosskampf");
                default -> {}
            }
        }
        return out;
    }

    private void fail(List<ServerPlayer> inside, String why) {
        for (ServerPlayer p : inside) {
            Msg.title(p, Msg.t("Gescheitert", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Msg.t(why, ChatFormatting.GRAY), 10, 60, 20);
        }
        Msg.broadcast(level.getServer(), Msg.sys(gate.label() + ": " + why + (dev.awakened.server.core.Cfg.I.gates.oneTry ? " Das Gate bleibt für andere offen." : " Das Gate bleibt offen.")));
        spend();
        close(true);
    }

    /** Am Boden liegende Beute in entladenen Chunks (Entity -> Stapel). */
    final Map<UUID, ItemStack> leftBehind = new HashMap<>();

    /** Alle Entities dieses Bereichs, auch in Chunks, die gerade entladen werden. */
    private List<Entity> own() {
        AABB box = region();
        List<Entity> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) if (e != null && !(e instanceof Player) && e.getX() >= box.minX && e.getX() <= box.maxX && e.getZ() >= box.minZ && e.getZ() <= box.maxZ) out.add(e);
        return out;
    }

    /** Nicht eingesammelte Beute wandert in die Abholkisten der Teilnehmer. */
    void salvage() {
        if (!started || participants.isEmpty()) return;
        List<ItemStack> found = new ArrayList<>(leftBehind.values());
        leftBehind.clear();
        for (Entity x : own()) if (x instanceof net.minecraft.world.entity.item.ItemEntity e && e.isAlive()) {
            found.add(e.getItem().copy());
            e.discard();
        }
        for (BlockPos b : chests) {
            if (!earned(b) || !(level.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c)) continue;
            for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) found.add(c.removeItemNoUpdate(i));
        }
        chests.clear();
        if (found.isEmpty()) return;
        // Gerecht verteilen: reihum an alle, die dabei waren.
        List<UUID> who = new ArrayList<>(participants);
        java.util.Collections.shuffle(found, new java.util.Random(rnd.nextLong()));
        Map<UUID, List<ItemStack>> part = new HashMap<>();
        for (int i = 0; i < found.size(); i++) part.computeIfAbsent(who.get(i % who.size()), k -> new ArrayList<>()).add(found.get(i));
        part.forEach(dev.awakened.server.core.Collect::add);
    }

    /** Ist diese Truhe schon erspielt (Raum betreten, Abschnitt erreicht)? Sonst bleibt sie Teil des Dungeons. */
    private boolean earned(BlockPos b) {
        if (special == null) { Room r = roomAt(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5); return r != null && r.entered && (r.cleared || r.shrineUsed); }
        return cleared || special.earned(b);
    }

    /** Instanz beenden: Spieler hinaus, Mobs weg. */
    void close(boolean expel) {
        if (closed) return;
        closed = true;
        MinecraftServer server = level.getServer();
        try { Pfad.failed(gate, participants, server); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Heldenserie", e); }
        try { salvage(); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Beute bergen", e); }
        for (UUID id : new ArrayList<>(players)) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && expel && p.level() == level) { Instances.leave(p); Dungeons.cooldown(p); }
        }
        players.clear();
        if (victory != null) victory.close();
        harder.close();
        if (special != null) special.close();
        for (Room r : layout.rooms) if (r.band != null) r.band.schliessen();
        if (timerBar != null) timerBar.removeAllPlayers();
        for (Entity e : own()) e.discard();
        if (gate.instance == this) gate.instance = null;
        Dungeons.forget(this);
        if (cleared) Gates.collapse(gate);
    }

    // ── Admin ───────────────────────────────────────────────────────────

    /** Spieler, die gerade in dieser Instanz stehen. */
    List<ServerPlayer> online() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : players) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level) out.add(p);
        }
        return out;
    }

    UUID bossId() { return boss; }

    /** Tode und verbrauchten Versuch dieses Spielers vergessen. */
    void forgive(UUID id) {
        deaths.remove(id);
        gate.deaths.remove(id.toString());
        gate.over.remove(id.toString());
        Gates.save();
    }

    /** Sprungpruefung oder Schrein dieses Raums als geschafft werten. */
    void adminShrine(Room room, ServerPlayer p) { if (!room.shrineUsed && room.shrine != null) shrine(room, p); }

    /** Admin: Spieler hinaus, auch aus einem roten Gate. */
    void adminOut(ServerPlayer p) {
        leave(p, true);
        Dungeons.cooldown(p);
    }

    /** Testlauf ohne Spieler: alles bauen und in jedem Raum Gegner erzeugen. Liefert eine Zusammenfassung. */
    String selfTest() {
        int guard = 0;
        while (!builder.step(50) && guard++ < 100) { }
        built = true;
        started = true;
        startTick = Tasks.tick;
        if (special != null) return style.title + " gebaut: " + special.info() + ", Boss true";
        int mobs = 0;
        StringBuilder types = new StringBuilder();
        for (Room r : layout.rooms) {
            types.append(r.type.name().charAt(0));
            switch (r.type) {
                case COMBAT -> { r.waves = 1; wave(r, 1); }
                case ELITE, TREASURE -> spawn(r, pick(theme.elites), 1, 1, 1.0);
                case TRAP -> spawn(r, pick(theme.mobs), 1, 2, 1.0);
                case BOSS -> {
                    BlockPos c = r.center();
                    Mob b = Mobs.spawn(level, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, theme.boss, rank, 1.0);
                    if (b != null) { boss = b.getUUID(); r.alive.add(boss); }
                }
                default -> {}
            }
            mobs += r.alive.size();
        }
        int solid = 0;
        for (Room r : layout.rooms) if (!level.getBlockState(r.min).isAir()) solid++;
        return "Raeume " + layout.rooms.size() + " [" + types + "], Boden gesetzt in " + solid + ", Mobs " + mobs + ", Boss " + (boss != null);
    }

    void fellOut(ServerPlayer p) {
        players.remove(p.getUUID());
        if (timerBar != null) timerBar.removePlayer(p);
        if (!cleared) {
            deaths.merge(p.getUUID(), 1, Integer::sum);
            gate.deaths.merge(p.getUUID().toString(), 1, Integer::sum);
            Gates.save();
        }
        int left = livesLeft(p.getUUID());
        if (!cleared && special != null) special.onFall(p);
        if (!cleared) { Msg.sys(p, left > 0 ? Msg.t("Du bist gefallen. Leben: " + left, ChatFormatting.RED) : Msg.t(gate.locked(p.getUUID()) ? "Du bist im Gate gefallen. Dein Versuch ist vorbei, du kommst nicht mehr hinein." : "Du bist im Gate gefallen.", ChatFormatting.DARK_RED)); return; }
        Msg.sys(p, cleared ? "Das Gate ist schon bezwungen, deine Beute bekommst du." : gate.turnedRed ? "Du bist im Gate gefallen. Es ist versiegelt, zurück kannst du nicht."
                : "Du bist im Gate gefallen. Du kannst es erneut betreten, solange es offen ist.");
    }
}
