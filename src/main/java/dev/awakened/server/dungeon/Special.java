package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ablauf eines Sonder-Dungeons (Kolosseum, Turm, Traumriss ...). Instance
 * kuemmert sich um Betreten, Zeit, Tod und Belohnung, die Unterklasse um Bau
 * und Spiel. Alle Methoden laufen auf dem Server-Thread.
 */
abstract class Special {
    final Instance in;
    final ServerLevel l;
    final RandomSource r;
    final Paint p;
    final Theme th;
    final Rank rank;
    /** Ursprung (Boden-Hoehe) der Instanz. */
    final BlockPos o;
    long age;

    Special(Instance in) {
        this.in = in;
        this.l = in.level();
        this.r = in.rnd;
        this.th = in.theme;
        this.rank = in.rank;
        this.o = in.origin;
        this.p = new Paint(l, th, r);
    }

    /** Neue Bauarten tragen sich hier ein, sobald ihr Fall in create steht. */
    static final java.util.Set<Style> READY = java.util.EnumSet.of(Style.BELAGERUNG, Style.ESKORTE, Style.WAND, Style.JAGD, Style.ENDLOS, Style.SCHLACHTZUG, Style.BLIND, Style.REAKTION);

    static Special create(Style s, Instance in) {
        return switch (s) {
            case HORDE -> new HordeArena(in);
            case TURM -> new SkyTower(in);
            case TRAUM -> new DreamRift(in);
            case TEMPEL -> new Temple(in);
            case LABYRINTH -> new Maze(in);
            case SCHACHT -> new Abyss(in);
            case EXPEDITION -> new Expedition(in);
            case BELAGERUNG -> new Siege(in);
            case ESKORTE -> new Escort(in);
            case WAND -> new Chase(in);
            case JAGD -> new Hunt(in);
            case ENDLOS -> new Endless(in);
            case SCHLACHTZUG -> new Raid(in);
            case BLIND -> new Blind(in);
            case REAKTION -> new Chain(in);
            case WELLEN -> new HordeArena(in);
            case KAGEROU -> new Kagerou(in);
            case ARCHE -> new Arche(in);
            case AUSSENPOSTEN -> new Aussenposten(in);
            case NULLMOND -> new Nullmond(in);
            case ZEITBRUCH -> new Zeitbruch(in);
            case PRUEFUNG -> new Pruefung(in);
            default -> null;
        };
    }

    // ── Von der Unterklasse ────────────────────────────────────────────

    /** Bauauftraege (je Auftrag hoechstens ein paar tausend Bloecke). */
    abstract void plan(Deque<Runnable> jobs);
    abstract Vec3 start();
    float startYaw() { return 0f; }
    /** Ein Tick des Ablaufs mit allen Spielern in der Instanz (nur bis zum Abschluss). */
    abstract void tick(List<ServerPlayer> inside);
    /** Zeitlimit in Minuten bei Zeit- und Pruefungs-Gates. */
    abstract int minutes();
    abstract String info();
    boolean fallen(ServerPlayer p) { return p.getY() < o.getY() - 12; }
    Vec3 back(ServerPlayer p) { return start(); }
    /** Kostet ein Sturz Leben? */
    float fallDamage() { return 1f; }
    void onJoin(ServerPlayer p) {}
    void onFall(ServerPlayer p) {}
    /** Ist ein Absturz toedlich? Sonst geht es zum Kontrollpunkt zurueck. */
    boolean deadlyFall() { return true; }
    /** Boden mit Void-Feldern unter der Sprungstrecke, an der dieser Spieler ist. */
    VoidFloor pit(ServerPlayer p) { return null; }
    /** Ist dieser Boden auch normaler Laufboden (dann zaehlt nur ein echter Sturz)? */
    boolean pitWalkable() { return false; }
    /** Ist dieser Spieler gerade an einer Sprungstrecke? */
    boolean jumpArea(ServerPlayer p) { return false; }
    /** Gehoert der Inhalt dieser Truhe schon den Spielern? */
    boolean earned(BlockPos chest) { return true; }
    /** Gegner, der seinen Kampfplatz verlassen hat: wohin soll er zurueck? (null = alles gut) */
    Vec3 stray(Entity e) { return null; }
    /** Kantenlaenge des Bereichs. */
    int span() { return 460; }
    /** So lange bleibt die laufende Instanz ohne Spieler bestehen. */
    int emptySeconds() { return 45; }
    /** Zeilen fuer die Anzeige rechts. */
    List<String> lines(ServerPlayer p) { return List.of(info().split(", ")); }
    /** Admin: laufendes Raetsel loesen; Antwort fuer den Admin oder null, wenn hier keins laeuft. */
    String adminSolve(ServerPlayer target, List<ServerPlayer> inside) { return null; }
    /** Admin: aktuellen Abschnitt ueberspringen; Antwort oder null. */
    String adminSkip(ServerPlayer target, List<ServerPlayer> inside) { return null; }
    void close() {}

    // ── Werkzeuge ───────────────────────────────────────────────────────

    static Vec3 at(BlockPos b) { return Vec3.atBottomCenterOf(b); }
    /** Bosse wachsen mit der Gruppe staerker (siehe Difficulty). */
    static boolean single(String id) { var s = Mobs.SPECS.get(id); return s != null && s.boss; }
    /** Wer gerade mitkaempft (abgemeldete zaehlen nicht), mindestens 1. */
    int players() { return in.headcount(); }
    int tier() { return rank.ordinal(); }
    /** Gegnerzahl je Rang: F und E bekommen weniger. */
    /** Gegnerzahl je Welle: F und E weniger, nie eine Masse ohne Sinn (siehe cap). */
    int few(double n) { return Math.min(cap(rank, players()), few(rank, n)); }
    /** Hoechstens so viele Gegner auf einmal: 8 bei F, 16 bei SSS, je weiterem Spieler 4 mehr. */
    static int cap(Rank r, int players) { return dev.awakened.server.core.Cfg.I.gates.packBase + r.ordinal() + 4 * Math.max(0, players - 1); }
    static int few(Rank r, double n) {
        double[] f = dev.awakened.server.core.Cfg.I.gates.mobCount;
        double k = f == null || f.length <= r.ordinal() ? 1 : f[r.ordinal()];
        return Math.max(n >= 1 ? 1 : 0, (int) Math.round(n * k));
    }
    String mob() { return th.mobs.get(r.nextInt(th.mobs.size())); }
    String elite() { return th.elites.get(r.nextInt(th.elites.size())); }

    void title(List<ServerPlayer> ps, String t, ChatFormatting c, String sub) {
        for (ServerPlayer q : ps) Msg.title(q, Msg.t(t, c, ChatFormatting.BOLD), Msg.t(sub, ChatFormatting.GRAY), 5, 40, 12);
    }
    void bar(List<ServerPlayer> ps, Component c) { for (ServerPlayer q : ps) Msg.actionbar(q, c); }
    void sound(List<ServerPlayer> ps, SoundEvent s, float vol, float pitch) { for (ServerPlayer q : ps) Msg.privateSound(q, s, vol, pitch); }
    void hurt(ServerPlayer q, double dmg) { q.hurtServer(l, l.damageSources().magic(), (float) dmg); }

    /** Eigener Mob dieser Instanz mit Zusatzfaktor (Leben/Schaden) und Groesse. */
    Mob spawn(String id, Vec3 pos, double extra, double scale) {
        Mob m = in.mob(pos.x, pos.y, pos.z, id, extra, single(id));
        if (m == null) return null;
        m.addTag("fs_inst:" + in.gate.id);
        if (scale != 1) {
            AttributeInstance a = m.getAttribute(Attributes.SCALE);
            if (a != null) a.setBaseValue(a.getBaseValue() * scale);
        }
        var near = l.getNearestPlayer(m, 64);
        if (near != null) m.setTarget(near);
        Effects.burst(l, pos.add(0, 0.6, 0), ParticleTypes.LARGE_SMOKE, 8, 0.3, 0.02);
        return m;
    }

    /** Wurfpfeil-Schub fuer Spieler. */
    static void push(Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.needsSync = true;
        if (e instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
    }

    void chest(BlockPos pos, double luck) {
        List<ItemStack> items = Rewards.treasure(rank, th, r);
        in.builder.chest(pos, items, Direction.SOUTH);
        Effects.burst(l, at(pos).add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 30, 0.4, 0.2);
    }

    void xp(List<ServerPlayer> ps, double base, String why) { for (ServerPlayer q : ps) Hooks.giveXp.accept(q, Math.round(base * rank.power), why); }

    /** Sichtbarer Strahl nach oben. */
    void beam(Vec3 c, ParticleOptions part, double height) {
        for (double y = 0; y < height; y += 0.8) l.sendParticles(part, true, true, c.x, c.y + y, c.z, 1, 0.05, 0.1, 0.05, 0, net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
    }

    // ── Gegnergruppen ───────────────────────────────────────────────────

    /** Eine Gruppe Gegner, die besiegt werden muss (verschwundene zaehlen nach 5 s als besiegt). */
    final class Pack {
        final Set<UUID> alive = new HashSet<>();
        private final Map<UUID, Long> missing = new HashMap<>();
        int total;

        void add(Mob m) { if (m != null) { alive.add(m.getUUID()); total++; } }

        /** Aufraeumen; liefert die Zahl der noch Lebenden. */
        int update() {
            alive.removeIf(id -> {
                if (Dungeons.DEAD.remove(id)) return true;
                Entity e = l.getEntity(id);
                if (e != null) {
                    missing.remove(id);
                    if (e.getY() < o.getY() - 40) e.discard(); // aus der Welt gefallen
                    if (age % 60 == 0) {
                        // Verirrte zurueckholen, die letzten paar leuchten: niemand muss suchen.
                        Vec3 home = stray(e);
                        if (home != null && e instanceof Mob m) { m.teleportTo(home.x, home.y, home.z); m.setDeltaMovement(Vec3.ZERO); }
                        if (total > 4 && alive.size() <= 3 && e instanceof Mob m) m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 90, 0, false, false));
                    }
                    return e.isRemoved();
                }
                long since = missing.computeIfAbsent(id, k -> Tasks.tick);
                return Tasks.tick - since > 100;
            });
            return alive.size();
        }

        boolean done() { return update() == 0; }
    }

    // ── Sammelstuecke ───────────────────────────────────────────────────

    /** Leuchtendes Sammelstueck. Gezaehlt wird die Stelle, die Anzeige wird bei Bedarf neu erzeugt. */
    final class Gem {
        final Vec3 pos;
        final net.minecraft.world.item.Item item;
        final int color;
        boolean taken;
        private Display.ItemDisplay show;

        Gem(Vec3 pos, net.minecraft.world.item.Item item, int color) { this.pos = pos; this.item = item; this.color = color; }

        void tick() {
            if (taken || age % 10 != 0) return;
            if ((show == null || show.isRemoved()) && l.isPositionEntityTicking(BlockPos.containing(pos))) {
                show = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
                if (show == null) return;
                show.setItemStack(new ItemStack(item));
                show.setPos(pos.x, pos.y, pos.z);
                show.setBrightnessOverride(new net.minecraft.util.Brightness(15, 15));
                show.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
                show.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.3f, 1.3f, 1.3f), new Quaternionf()));
                show.setGlowingTag(true);
                show.setGlowColorOverride(color);
                show.addTag("fs_deko");
                l.addFreshEntity(show);
            }
        }

        boolean near(ServerPlayer q) { return !taken && q.position().add(0, 1, 0).distanceToSqr(pos) < 4; }
        void take() { taken = true; if (show != null) show.discard(); }
    }

    // ── Schwebende Deko ─────────────────────────────────────────────────

    private final List<Display.BlockDisplay> debris = new ArrayList<>();
    private final List<float[]> spin = new ArrayList<>();

    /** Langsam drehender schwebender Block (nur Anzeige). */
    void debris(Vec3 pos, Block b, float size) {
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.setBlockState(b.defaultBlockState());
        d.setPos(pos.x, pos.y, pos.z);
        d.setViewRange(3f);
        d.setBrightnessOverride(new net.minecraft.util.Brightness(13, 13));
        d.addTag("fs_deko");
        float[] s = {size, r.nextFloat() * 6.28f, 0.3f + r.nextFloat() * 0.8f, r.nextFloat()};
        pose(d, s);
        l.addFreshEntity(d);
        debris.add(d);
        spin.add(s);
    }

    private static void pose(Display.BlockDisplay d, float[] s) {
        Quaternionf q = new Quaternionf().rotateY(s[1]).rotateX(s[1] * 0.6f + s[3]);
        Vector3f off = q.transform(new Vector3f(-s[0] / 2, -s[0] / 2, -s[0] / 2));
        d.setTransformation(new Transformation(off, q, new Vector3f(s[0], s[0], s[0]), new Quaternionf()));
    }

    /** Alle 40 Ticks weiterdrehen (Client interpoliert). */
    void tickDebris() {
        if (age % 40 != 0) return;
        for (int i = 0; i < debris.size(); i++) {
            Display.BlockDisplay d = debris.get(i);
            if (d.isRemoved()) continue;
            spin.get(i)[1] += spin.get(i)[2];
            d.setTransformationInterpolationDelay(0);
            d.setTransformationInterpolationDuration(40);
            pose(d, spin.get(i));
        }
    }

    /** Stimmungs-Partikel passend zum Thema um die Spieler. */
    void ambient(List<ServerPlayer> ps) {
        if (age % 6 != 0) return;
        ParticleOptions part = switch (th) {
            case GOBLIN -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case SPIDER -> ParticleTypes.MYCELIUM;
            case CRYPT -> ParticleTypes.SOUL;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case INSECT -> ParticleTypes.WAX_ON;
            case INFERNO -> ParticleTypes.ASH;
            case VOID -> ParticleTypes.REVERSE_PORTAL;
            case WRACK -> ParticleTypes.ELECTRIC_SPARK;
            case TIDE -> ParticleTypes.DRIPPING_WATER;
            case COG -> ParticleTypes.WAX_OFF;
            case BLOOD -> ParticleTypes.CRIMSON_SPORE;
            case TOMB -> ParticleTypes.WHITE_ASH;
            case WERFT -> ParticleTypes.CLOUD;
            case PILZ -> ParticleTypes.MYCELIUM;
            case DORN -> ParticleTypes.CHERRY_LEAVES;
            case KETTE -> ParticleTypes.SMOKE;
            case DUENE -> ParticleTypes.WHITE_ASH;
            case SPIEGEL -> ParticleTypes.ENCHANT;
            case MASKE -> ParticleTypes.NOTE;
            case WAL -> ParticleTypes.UNDERWATER;
        };
        for (ServerPlayer q : ps) l.sendParticles(part, q.getX(), q.getY() + 2, q.getZ(), 4, 8, 4, 8, 0.01);
    }

    /** Treppe aus Luftbloecken als Weg (Lichtbruecke), Block fuer Block. */
    void bridge(BlockPos from, BlockPos to, int width, Block b, Runnable done) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        int n = Math.max(1, Math.max(Math.abs(dx), Math.abs(dz)));
        int[] k = {0};
        Tasks.repeat(2, 2, s -> {
            if (in.closed) return false;
            double f = k[0] / (double) n;
            int x = (int) Math.round(from.getX() + dx * f), z = (int) Math.round(from.getZ() + dz * f);
            int y = (int) Math.round(from.getY() + (to.getY() - from.getY()) * f);
            for (int w = -width; w <= width; w++) {
                BlockPos q = Math.abs(dx) >= Math.abs(dz) ? new BlockPos(x, y, z + w) : new BlockPos(x + w, y, z);
                if (l.getBlockState(q).isAir() || l.getBlockState(q).is(Blocks.LIGHT)) p.live(q, b.defaultBlockState());
            }
            l.sendParticles(ParticleTypes.END_ROD, x + 0.5, y + 1.2, z + 0.5, 4, 0.5, 0.2, 0.5, 0.02);
            l.playSound(null, new BlockPos(x, y, z), SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 0.6f + (float) f);
            if (k[0]++ < n) return true;
            if (done != null) done.run();
            return false;
        });
    }
}
