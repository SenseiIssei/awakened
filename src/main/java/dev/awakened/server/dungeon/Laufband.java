package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Eine gebaute Sprungstrecke im Spiel: zerfallende Steine, Takt, blinkende
 * Leitern, schwingende Gewichte und der Fortschritt jedes Spielers. Wer die
 * Strecke abkuerzt, landet wieder am Kontrollpunkt.
 */
final class Laufband {
    /** Entwuerfe entstehen nebenher, einer nach dem anderen. */
    private static final ExecutorService PLANER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Sprungstrecken");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** So viele Stellen duerfen hoechstens uebersprungen werden. */
    private static final int SPRUNG = 5;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final class Lauf { int best, check; }

    private static final class Pendel {
        Vec3 mitte;
        double sx, sz, weit;
        int periode, phase;
        Display.BlockDisplay show;
        final Map<UUID, Long> traf = new HashMap<>();
    }

    private final CompletableFuture<Strecke> planung;
    private Strecke s;
    private final int stufe;
    private final Map<UUID, Lauf> laeufe = new HashMap<>();
    private final Map<Integer, Long> weg = new HashMap<>();
    private final List<Pendel> pendel = new ArrayList<>();
    private final List<Integer> bruechig = new ArrayList<>(), takt = new ArrayList<>(), blink = new ArrayList<>();
    /** Wer abkuerzt, muss zurueck (im Turm zaehlen die Absaetze). */
    boolean streng = true;
    /** Geschafft: keine Regeln mehr. */
    boolean offen;

    Laufband(Strecke.Auftrag a) {
        stufe = a.stufe;
        planung = CompletableFuture.supplyAsync(() -> new Strecke(a).planen(), PLANER);
    }

    /** Wartet, falls die Planung noch nicht fertig ist. */
    Strecke strecke() {
        if (s == null) {
            s = planung.join();
            for (int i = 0; i < s.punkte.size(); i++) {
                Strecke.Punkt p = s.punkte.get(i);
                if (p.bruechig) bruechig.add(i);
                if (p.takt >= 0) takt.add(i);
                if (p.blink >= 0) blink.add(i);
                if (p.pendel != null) {
                    Pendel q = new Pendel();
                    q.mitte = new Vec3(p.pendel[0], p.pendel[1], p.pendel[2]);
                    q.sx = p.schwung.getStepX();
                    q.sz = p.schwung.getStepZ();
                    q.weit = 2.6;
                    q.periode = Math.max(56, 86 - stufe * 3);
                    q.phase = i * 17;
                    pendel.add(q);
                }
            }
        }
        return s;
    }

    /** Strecke in die Welt setzen, mit Licht. */
    void setzen(Paint p) {
        Strecke q = strecke();
        for (var e : q.bau.entrySet()) p.set(e.getKey(), e.getValue());
        int n = 0;
        for (Strecke.Punkt k : q.punkte) {
            if (n++ % 2 != 0) continue;
            BlockPos b = k.zellen[k.zellen.length / 2].above(k.leiter() ? 0 : 2);
            if (k.leiter()) b = b.relative(Sprung.richtung(k.ort.face));
            p.light(b.getX(), b.getY(), b.getZ(), 13);
        }
    }

    // ── Fortschritt ─────────────────────────────────────────────────────

    private Lauf lauf(ServerPlayer q) { return laeufe.computeIfAbsent(q.getUUID(), k -> new Lauf()); }

    Strecke.Punkt ziel() { return s.punkte.get(s.punkte.size() - 1); }
    int punkte() { return s.punkte.size(); }
    boolean geschafft(ServerPlayer q) { return offen || laeufe.containsKey(q.getUUID()) && lauf(q).best >= s.punkte.size() - 1; }
    int kontrolle(UUID id) { Lauf x = laeufe.get(id); return x == null ? 0 : x.check; }

    /** Alles bis zum Punkt i gilt als gelaufen (Tests). */
    void gewaehren(UUID id, int i) { Lauf x = laeufe.computeIfAbsent(id, k -> new Lauf()); x.best = Math.max(x.best, i); }

    void vergessen(UUID id) { laeufe.remove(id); }

    /** Letzter Kontrollpunkt dieses Spielers (null = noch am Anfang). */
    Vec3 zurueck(ServerPlayer q) {
        Lauf x = laeufe.get(q.getUUID());
        if (x == null || x.check == 0 || s == null) return null;
        return auf(s.punkte.get(x.check));
    }

    static Vec3 auf(Strecke.Punkt p) { return new Vec3((p.ort.box[0] + p.ort.box[3]) / 2, p.ort.hoch + .05, (p.ort.box[2] + p.ort.box[5]) / 2); }

    /** An welchem Punkt ist dieser Spieler gerade? -1 = an keinem. */
    int bei(ServerPlayer q) {
        double x = q.getX(), y = q.getY(), z = q.getZ();
        boolean boden = q.onGround();
        int gut = -1;
        Lauf l = laeufe.get(q.getUUID());
        int nahe = l == null ? 0 : l.best;
        for (int i = 0; i < s.punkte.size(); i++) {
            Strecke.Punkt p = s.punkte.get(i);
            boolean hier;
            if (p.leiter()) hier = p.ort.drin(x, y, z);
            else {
                double[] b = p.ort.box;
                hier = boden && Math.abs(y - b[4]) < .2 && x > b[0] - .31 && x < b[3] + .31 && z > b[2] - .31 && z < b[5] + .31;
            }
            // Bei mehreren zaehlt der, der am besten zum bisherigen Weg passt
            if (hier && (gut < 0 || Math.abs(i - nahe) < Math.abs(gut - nahe))) gut = i;
        }
        return gut;
    }

    // ── Takt ────────────────────────────────────────────────────────────

    private void set(ServerLevel l, BlockPos b, BlockState st) { l.setBlock(b, st, FLAGS); }

    private void ton(ServerLevel l, BlockPos b, net.minecraft.sounds.SoundEvent e, float v, float p) { l.playSound(null, b, e, SoundSource.BLOCKS, v, p); }

    /** Ein Tick; qs = Spieler an dieser Strecke. zu: wohin ohne Kontrollpunkt. */
    void tick(ServerLevel l, Collection<ServerPlayer> qs, Theme th, Vec3 anfang, java.util.function.BooleanSupplier aus) {
        if (s == null) return;
        long now = Tasks.tick;
        for (ServerPlayer q : qs) {
            if (q.isSpectator()) continue;
            int i = bei(q);
            if (i < 0) continue;
            Lauf x = lauf(q);
            if (streng && !offen && !q.isCreative() && i > x.best + SPRUNG) { setze(l, q, anfang); continue; }
            x.best = Math.max(x.best, i);
            Strecke.Punkt p = s.punkte.get(i);
            if (p.pad && i > x.check && i < s.punkte.size() - 1) {
                x.check = i;
                Msg.privateSound(q, SoundEvents.UI_TOAST_IN, 1f, 1.2f);
                Effects.ring(l, auf(p).add(0, .3, 0), 1.6, ParticleTypes.END_ROD, 24);
            }
            if (p.bruechig && !weg.containsKey(i)) {
                weg.put(i, now + 90);
                BlockPos b = p.zellen[0];
                ton(l, b, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, .6f);
                Effects.burst(l, Vec3.atCenterOf(b), ParticleTypes.CRIT, 10, .3, .05);
                Tasks.later(14, () -> { if (!aus.getAsBoolean()) { set(l, b, Blocks.AIR.defaultBlockState()); Effects.burst(l, Vec3.atCenterOf(b), ParticleTypes.POOF, 6, .3, .02); } });
            }
        }
        if (!weg.isEmpty()) weg.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            set(l, s.punkte.get(e.getKey()).zellen[0], Blocks.AMETHYST_BLOCK.defaultBlockState());
            return true;
        });
        if (qs.isEmpty()) { schliessen(); return; }
        takt(l, now);
        blinken(l, now);
        if (!pendel.isEmpty()) schwingen(l, qs, th, now);
    }

    private void setze(ServerLevel l, ServerPlayer q, Vec3 anfang) {
        Vec3 v = zurueck(q);
        if (v == null) v = anfang;
        Lauf x = lauf(q);
        q.teleportTo(l, v.x, v.y, v.z, Set.of(), q.getYRot(), q.getXRot(), true);
        q.fallDistance = 0;
        q.setDeltaMovement(Vec3.ZERO);
        q.needsSync = true;
        x.best = x.check;
        Msg.privateSound(q, SoundEvents.ENDERMAN_TELEPORT, .6f, .8f);
    }

    /** Farbige Steine im Wechsel; die naechste Farbe erscheint, bevor die alte verschwindet. */
    private void takt(ServerLevel l, long now) {
        if (takt.isEmpty()) return;
        int halb = Math.max(34, 50 - stufe * 2);
        long t = now % (halb * 2L);
        int an = t < halb ? 0 : 1;
        long k = t % halb;
        if (k == halb - 12) for (int i : takt) { Strecke.Punkt p = s.punkte.get(i); if (p.takt != an) set(l, p.zellen[0], Strecke.taktBlock(p.takt).defaultBlockState()); }
        if (k == halb - 12 || k == halb - 6) ton(l, s.punkte.get(takt.get(0)).zellen[0], SoundEvents.NOTE_BLOCK_HAT.value(), 1.4f, k == halb - 12 ? 1f : 1.4f);
        if (k == 0) for (int i : takt) { Strecke.Punkt p = s.punkte.get(i); set(l, p.zellen[0], p.takt == an ? Strecke.taktBlock(p.takt).defaultBlockState() : Blocks.AIR.defaultBlockState()); }
    }

    static final int LEITER_AUS = 26;

    private void blinken(ServerLevel l, long now) {
        if (blink.isEmpty()) return;
        int an = Strecke.leiterAn(stufe), per = an + LEITER_AUS;
        for (int i : blink) {
            Strecke.Punkt p = s.punkte.get(i);
            long t = (now + (p.blink == 0 ? 0 : per / 2)) % per;
            BlockPos m = p.zellen[p.zellen.length / 2];
            if (t == an - 18 || t == an - 9) {
                ton(l, m, SoundEvents.NOTE_BLOCK_BELL.value(), .8f, t == an - 18 ? 1.2f : 1.6f);
                for (BlockPos b : p.zellen) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.getX() + .5, b.getY() + .5, b.getZ() + .5, 3, .3, .3, .3, .02);
            }
            if (t == an) for (BlockPos b : p.zellen) set(l, b, Blocks.AIR.defaultBlockState());
            if (t == 0) {
                for (BlockPos b : p.zellen) set(l, b, s.bau.get(b));
                ton(l, m, SoundEvents.LADDER_PLACE, .8f, 1.2f);
            }
        }
    }

    private void schwingen(ServerLevel l, Collection<ServerPlayer> qs, Theme th, long now) {
        for (Pendel p : pendel) {
            boolean nah = false;
            for (ServerPlayer q : qs) if (q.position().distanceToSqr(p.mitte) < 900) nah = true;
            if (!nah) { weg(p); continue; }
            double w = Math.sin((now + p.phase) * Math.PI * 2 / p.periode) * p.weit, h = w * w * .12;
            Vec3 at = p.mitte.add(p.sx * w, h, p.sz * w);
            if (now % 2 == 0) {
                if ((p.show == null || p.show.isRemoved()) && l.isPositionEntityTicking(BlockPos.containing(p.mitte))) {
                    p.show = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
                    if (p.show == null) return;
                    p.show.setBlockState(th.wallAlt.defaultBlockState());
                    p.show.setTransformation(new Transformation(new Vector3f(-.55f, 0, -.55f), new Quaternionf(), new Vector3f(1.1f, 1.1f, 1.1f), new Quaternionf()));
                    p.show.setPosRotInterpolationDuration(3);
                    p.show.setBrightnessOverride(new Brightness(15, 15));
                    p.show.setPos(at.x, at.y, at.z);
                    p.show.addTag("fs_deko");
                    l.addFreshEntity(p.show);
                } else if (p.show != null) p.show.setPos(at.x, at.y, at.z);
                if (now % 6 == 0) l.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.4, at.z, 1, .1, .4, .1, 0);
            }
            if (Math.abs(w) < .2 && now % 2 == 0) ton(l, BlockPos.containing(at), SoundEvents.PLAYER_ATTACK_SWEEP, .5f, .5f);
            for (ServerPlayer q : qs) {
                if (q.isSpectator() || q.isCreative() || Math.abs(q.getX() - at.x) > .85 || Math.abs(q.getZ() - at.z) > .85 || q.getY() > at.y + 1.1 || q.getY() + 1.8 < at.y) continue;
                Long t = p.traf.get(q.getUUID());
                if (t != null && now - t < 12) continue;
                p.traf.put(q.getUUID(), now);
                double v = Math.cos((now + p.phase) * Math.PI * 2 / p.periode) >= 0 ? .55 : -.55;
                Special.push(q, new Vec3(p.sx * v, .15, p.sz * v));
                ton(l, q.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, .8f);
            }
        }
    }

    /** Anzeige abraeumen, solange ihr Chunk noch geladen ist. */
    private static void weg(Pendel p) { if (p.show != null) { p.show.discard(); p.show = null; } }

    void schliessen() { for (Pendel p : pendel) weg(p); }
}
