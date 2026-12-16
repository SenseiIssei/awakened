package dev.awakened.server.dungeon;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/** Kolosseum: runde Riesenarena, aus vier Toren stroemen Horden, jede Welle mit eigener Regel, am Ende der Boss. */
final class HordeArena extends Special {
    private static final int R = 38;
    private enum Rule {
        KEINE("", ChatFormatting.WHITE), FLINK("Flink wie Schatten", ChatFormatting.AQUA), WINZIG("Schwarm der Winzlinge", ChatFormatting.GREEN),
        RIESIG("Riesen im Anmarsch", ChatFormatting.GOLD), GEWITTER("Gewitter zieht auf", ChatFormatting.YELLOW), NEBEL("Finsternis", ChatFormatting.DARK_GRAY),
        ZAEH("Gepanzerte Reihen", ChatFormatting.BLUE), ANFUEHRER("Angeführt von Eliten", ChatFormatting.RED);
        final String t;
        final ChatFormatting c;
        Rule(String t, ChatFormatting c) { this.t = t; this.c = c; }
    }

    private final int cx, cz, y;
    private final int waves;
    /** Endlose Wellen (/fa endlos): kein Ende, jede Welle 7 % staerker, alle 10 Wellen ein Boss. */
    private final boolean endless;
    private boolean recordSaid;
    private int survived;
    private final java.util.Set<String> names = new java.util.LinkedHashSet<>();
    private int wave;
    private Rule rule = Rule.KEINE;
    private Pack pack = new Pack();
    private final Deque<String> queue = new ArrayDeque<>();
    private boolean begun, sealed, bossPhase;
    private long nextAt = -1;
    private int killed, planned;
    private UUID boss;
    private ServerBossEvent barEv;

    HordeArena(Instance in) {
        super(in);
        cx = o.getX() + 70;
        cz = o.getZ() + 70;
        y = o.getY();
        endless = in.style == Style.WELLEN;
        waves = endless ? Integer.MAX_VALUE : Math.min(16, Math.max(4, 6 + tier() - Math.max(0, 2 - tier())) + (in.kind == Gate.Kind.RED ? 2 : 0));
    }

    @Override
    void plan(Deque<Runnable> jobs) {
        // Boden in Streifen, mit Ringen und Strahlen
        for (int z0 = -R; z0 <= R; z0 += 4) {
            int zz = z0;
            jobs.add(() -> {
                for (int dz = zz; dz < zz + 4 && dz <= R; dz++) for (int dx = -R; dx <= R; dx++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > R + 0.5) continue;
                    boolean ray = Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1;
                    boolean ring = (int) d % 9 == 0;
                    p.set(cx + dx, y, cz + dz, ring ? th.wallAlt : ray ? th.floorAlt : p.floor());
                    p.set(cx + dx, y - 1, cz + dz, th.wall);
                }
            });
        }
        // Wand, Raenge, Barriere
        for (int h = 0; h < 14; h++) {
            int hh = h;
            jobs.add(() -> p.ring(cx, y + hh, cz, R, R + 1.6, () -> hh % 5 == 4 ? th.wallAlt : p.wall()));
        }
        for (int k = 0; k < 5; k++) {
            int kk = k;
            jobs.add(() -> p.ring(cx, y + 13 + kk * 2, cz, R + 1 + kk * 2, R + 3.2 + kk * 2, () -> p.r.nextFloat() < 0.05f ? th.light : kk % 2 == 0 ? th.wall : th.wallAlt));
        }
        for (int h = 14; h < 34; h += 4) {
            int hh = h;
            jobs.add(() -> { for (int k = 0; k < 4; k++) p.ring(cx, y + hh + k, cz, R + 0.2, R + 1.3, () -> Blocks.BARRIER); });
        }
        jobs.add(() -> p.disc(cx, y + 34, cz, R + 1, () -> Blocks.BARRIER));
        // Saeulen mit Feuerschalen und Licht
        jobs.add(() -> {
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * (i + 0.5) / 12;
                int x = cx + (int) Math.round(Math.cos(a) * (R - 3)), z = cz + (int) Math.round(Math.sin(a) * (R - 3));
                for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) p.pillar(x + dx, y + 1, y + 10, z + dz, p::wall);
                p.set(x, y + 11, z, th.light);
                p.set(x + 1, y + 11, z + 1, th.light);
                p.set(x, y + 4, z, th.light);
            }
            for (int dx = -R + 4; dx < R; dx += 6) for (int dz = -R + 4; dz < R; dz += 6)
                if (dx * dx + dz * dz < (R - 2) * (R - 2)) p.light(cx + dx, y + 9, cz + dz, 14);
        });
        // Vier Tore
        for (int g = 0; g < 4; g++) {
            int gg = g;
            jobs.add(() -> gate(gg));
        }
        // Vorhalle im Sueden
        jobs.add(() -> {
            int z0 = cz + R + 1;
            for (int dz = 0; dz <= 16; dz++) for (int dx = -5; dx <= 5; dx++) {
                boolean edge = Math.abs(dx) == 5 || dz == 16;
                p.set(cx + dx, y, z0 + dz, p.floor());
                for (int h = 1; h <= 6; h++) if (edge) p.set(cx + dx, y + h, z0 + dz, p.wall());
                p.set(cx + dx, y + 7, z0 + dz, th.wall);
            }
            for (int dz = 2; dz <= 14; dz += 4) { p.set(cx - 5, y + 3, z0 + dz, th.light); p.set(cx + 5, y + 3, z0 + dz, th.light); p.light(cx, y + 5, z0 + dz, 13); }
            for (int dx = -2; dx <= 2; dx++) for (int h = 1; h <= 5; h++) for (int dz = -1; dz <= 1; dz++) p.set(cx + dx, y + h, cz + R + dz, Blocks.AIR);
        });
        // Altar in der Mitte
        jobs.add(() -> {
            p.disc(cx, y, cz, 4, () -> th.floorAlt);
            p.set(cx, y, cz, th.light);
            for (int i = 0; i < 14; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = R + 6 + r.nextInt(14);
                debris(new Vec3(cx + Math.cos(a) * d, y + 18 + r.nextInt(16), cz + Math.sin(a) * d), r.nextBoolean() ? th.wall : th.wallAlt, 1.5f + r.nextFloat() * 3);
            }
        });
    }

    private Vec3 gatePos(int g) {
        double a = Math.PI / 4 + g * Math.PI / 2;
        return new Vec3(cx + Math.cos(a) * (R - 3) + 0.5, y + 1, cz + Math.sin(a) * (R - 3) + 0.5);
    }

    private void gate(int g) {
        double a = Math.PI / 4 + g * Math.PI / 2;
        for (int w = -3; w <= 3; w++) for (int h = 1; h <= 7; h++) for (int d = R - 1; d <= R + 2; d++) {
            double bx = Math.cos(a) * d - Math.sin(a) * w, bz = Math.sin(a) * d + Math.cos(a) * w;
            int x = cx + (int) Math.round(bx), z = cz + (int) Math.round(bz);
            boolean frame = Math.abs(w) == 3 || h == 7;
            p.set(x, y + h, z, frame ? th.wallAlt : d >= R + 1 ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK) : Blocks.AIR);
        }
    }

    @Override
    Vec3 stray(net.minecraft.world.entity.Entity e) {
        double dx = e.getX() - cx - 0.5, dz = e.getZ() - cz - 0.5;
        return dx * dx + dz * dz > (R + 0.5) * (R + 0.5) || e.getY() > y + 14 || e.getY() < y - 1 ? new Vec3(cx + 0.5 + r.nextInt(9) - 4, y + 1, cz + 0.5 + r.nextInt(9) - 4) : null;
    }
    @Override Vec3 start() { return new Vec3(cx + 0.5, y + 1, cz + R + 13.5); }
    @Override float startYaw() { return 180f; }
    @Override int minutes() { return endless ? 24 * 60 : 4 + waves * 2; }
    @Override String info() {
        if (endless) return "Welle " + wave + " (endlos), " + pack.alive.size() + " Gegner, " + killed + " besiegt, Rekord " + Store.world.wellenRekord;
        return bossPhase ? "Endkampf" : "Welle " + wave + "/" + waves + ", " + pack.alive.size() + " Gegner, " + killed + " besiegt"; }

    private void seal(boolean on) {
        sealed = on;
        for (int dx = -2; dx <= 2; dx++) for (int h = 1; h <= 5; h++) p.live(new BlockPos(cx + dx, y + h, cz + R), (on ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState());
        l.playSound(null, new BlockPos(cx, y + 2, cz + R), SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 2f, 0.6f);
    }

    @Override
    void tick(List<ServerPlayer> inside) {
        if (!begun) {
            for (ServerPlayer q : inside) if (q.position().distanceToSqr(cx + 0.5, y + 1, cz + 0.5) < (R - 6) * (R - 6)) begun = true;
            if (!begun) {
                return;
            }
            // Alle in die Arena holen
            for (ServerPlayer q : inside) if (q.getZ() > cz + R - 1) q.teleportTo(l, cx + 0.5, y + 1, cz + R - 6.5, java.util.Set.of(), 180f, 0f, true);
            seal(true);
            barEv = new ServerBossEvent(UUID.randomUUID(), Component.literal("Horde"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
            title(inside, "DIE HORDE KOMMT", ChatFormatting.DARK_RED, "");
            sound(inside, SoundEvents.RAID_HORN.value(), 1f, 0.8f);
            nextAt = Tasks.tick + 80;
        }
        for (ServerPlayer q : inside) {
            barEv.addPlayer(q);
            // Wer nach dem Versiegeln (neu) hereinkommt, landet in der Arena
            if (sealed && q.getZ() > cz + R + 0.5) q.teleportTo(l, cx + 0.5, y + 1, cz + R - 6.5, java.util.Set.of(), 180f, 0f, true);
        }
        if (bossPhase) { bossTick(inside); return; }
        if (nextAt >= 0) {
            long left = nextAt - Tasks.tick;
            if (left > 0) { if (left % 20 == 0) bar(inside, Msg.t("Nächste Welle in " + left / 20, ChatFormatting.YELLOW)); return; }
            nextAt = -1;
            if (wave >= waves) { startBoss(inside); return; }
            startWave(inside);
        }
        // Nachschub aus den Toren, Deckel 36 gleichzeitig
        if (!queue.isEmpty() && age % 8 == 0 && pack.alive.size() < 36) {
            int g = r.nextInt(4);
            Vec3 c = gatePos(g);
            for (int i = 0; i < 2 + tier() / 3 && !queue.isEmpty(); i++) one(queue.poll(), c.add(r.nextDouble() * 3 - 1.5, 0, r.nextDouble() * 3 - 1.5));
            l.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1, c.z, 20, 1, 1, 1, 0.02);
        }
        int before = pack.alive.size();
        int now = pack.update();
        killed += before - now;
        barEv.setName(Msg.t("Welle " + wave + (endless ? "" : "/" + waves) + (rule.t.isEmpty() ? "" : "  " + rule.t), rule == Rule.KEINE ? ChatFormatting.RED : rule.c, ChatFormatting.BOLD)
                .append(Msg.t("  noch " + (now + queue.size()), ChatFormatting.GRAY)));
        barEv.setProgress(Math.max(0f, Math.min(1f, (now + queue.size()) / (float) Math.max(1, planned))));
        rules(inside);
        if (now == 0 && queue.isEmpty() && endless) {
            xp(inside, 18 + wave, "Welle");
            sound(inside, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.3f);
            record(inside);
            supplies(inside);
            nextAt = Tasks.tick + Math.max(60, 140 - wave * 2);
            title(inside, "Welle " + wave + " überstanden", ChatFormatting.GREEN, "Die nächste ist stärker.");
            return;
        }
        if (now == 0 && queue.isEmpty()) {
            xp(inside, 18, "Welle");
            sound(inside, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.3f);
            supplies(inside);
            nextAt = Tasks.tick + (wave >= waves ? 100 : 140);
            title(inside, wave >= waves ? "STILLE ..." : "Welle " + wave + " geschafft", wave >= waves ? ChatFormatting.DARK_PURPLE : ChatFormatting.GREEN, "");
        }
    }

    private void startWave(List<ServerPlayer> inside) {
        wave++;
        pack = new Pack();
        rule = wave == 1 ? Rule.KEINE : Rule.values()[1 + r.nextInt(Rule.values().length - 1)];
        int n = endless ? cap(rank, players()) + wave / 2 + wave / 10 * 2 : few(9 + tier() * 1.6 + wave * 2.4 + (players() - 1) * 6);
        if (rule == Rule.WINZIG) n = (int) (n * 1.7);
        if (rule == Rule.RIESIG) n = Math.max(4, n / 2);
        n = Math.min(110, n);
        for (int i = 0; i < n; i++) queue.add(mob());
        int el = rule == Rule.ANFUEHRER ? 2 + tier() / 2 : wave % 2 == 0 ? 1 + tier() / 4 : 0;
        if (endless) el = Math.min(14, el + wave / 4);
        for (int i = 0; i < el; i++) queue.add(elite());
        // Alle 10 Wellen ein Boss mitten in der Horde, ab Welle 30 zwei.
        if (endless && wave % 10 == 0) for (int i = 0; i < (wave >= 30 ? 2 : 1); i++) queue.add("!" + th.boss);
        planned = queue.size();
        title(inside, "WELLE " + wave, ChatFormatting.RED, rule.t.isEmpty() ? planned + " Gegner" : rule.t + ", " + planned + " Gegner");
        sound(inside, SoundEvents.RAID_HORN.value(), 0.8f, 1f + wave * 0.05f);
    }

    private void one(String id, Vec3 at) {
        boolean boss = id.startsWith("!");
        if (boss) id = id.substring(1);
        double grow = endless ? Math.pow(1.07, wave - 1) * (boss ? 1.6 : 1) : 1;
        double extra = endless ? 0.6 : 0.6 + wave * 0.02, scale = boss ? 1.15 : 1;
        if (rule == Rule.WINZIG) { extra = 0.28; scale = 0.5; }
        if (rule == Rule.RIESIG) { extra = 1.3; scale = 1.6; }
        if (rule == Rule.ZAEH) extra = 0.75;
        Mob m = spawn(id, at, extra * grow, scale);
        if (m == null) return;
        if (boss) { m.setGlowingTag(true); Effects.burst(l, at, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0); }
        if (rule == Rule.FLINK || rule == Rule.WINZIG) m.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 600, 1, false, false));
        if (rule == Rule.ZAEH) { var a = m.getAttribute(Attributes.ARMOR); if (a != null) a.setBaseValue(Math.min(26, a.getBaseValue() + 10)); }
        pack.add(m);
    }

    private void rules(List<ServerPlayer> inside) {
        if (rule == Rule.NEBEL && age % 60 == 0) for (ServerPlayer q : inside) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
        if (rule == Rule.GEWITTER && age % 50 == 0 && !inside.isEmpty()) {
            ServerPlayer q = inside.get(r.nextInt(inside.size()));
            Vec3 at = q.position();
            Effects.ring(l, at, 1.8, ParticleTypes.ELECTRIC_SPARK, 24);
            Tasks.later(24, () -> {
                if (in.closed) return;
                dev.awakened.server.mobs.Effects.line(l, at.add(0, 18, 0), at, ParticleTypes.ELECTRIC_SPARK, 0.4);
                Effects.burst(l, at, ParticleTypes.EXPLOSION, 1, 0, 0);
                l.playSound(null, BlockPos.containing(at), SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1.2f);
                for (ServerPlayer v : l.getPlayers(v -> v.position().distanceToSqr(at) < 4)) hurt(v, 2 + rank.power);
            });
        }
    }

    /** Kleine Versorgung: Heilung und ein paar Dinge in der Mitte. */
    private void supplies(List<ServerPlayer> inside) {
        for (ServerPlayer q : inside) q.heal(q.getMaxHealth() * 0.2f);
        Vec3 c = new Vec3(cx + 0.5, y + 2, cz + 0.5);
        beam(c, ParticleTypes.END_ROD, 20);
        drop(new ItemStack(Items.COOKED_BEEF, 2 + players()), c);
        drop(new ItemStack(Items.ARROW, 12), c);
        if (r.nextFloat() < 0.5f) drop(new ItemStack(Items.GOLDEN_APPLE), c);
        if (endless ? wave % 5 == 0 : wave % 3 == 0) chest(new BlockPos(cx + (endless ? wave / 5 % 7 - 3 : 0), y + 1, cz - 3), 0);
    }

    /** Endlos: Bestwerte je Spieler und fuer den ganzen Server. */
    private void record(List<ServerPlayer> inside) {
        survived = wave;
        for (ServerPlayer q : inside) {
            names.add(q.getGameProfile().name());
            var d = Store.get(q);
            int old = d.bestTimes.getOrDefault("WELLEN:WELLE", 0);
            if (wave > old) {
                d.bestTimes.put("WELLEN:WELLE", wave);
                if (wave % 5 == 0) Msg.sys(q, Msg.t("Neue Bestmarke: Welle " + wave + ".", ChatFormatting.GOLD));
            }
        }
        if (wave > Store.world.wellenRekord) {
            Store.world.wellenRekord = wave;
            Store.world.wellenWer = String.join(", ", names);
            if (!recordSaid && wave >= 5) {
                recordSaid = true;
                Msg.broadcast(l.getServer(), Msg.t("[Endlose Wellen] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                        .append(Msg.t(Store.world.wellenWer + (names.size() == 1 ? " bricht" : " brechen") + " gerade den Rekord (Welle " + wave + ").", ChatFormatting.GOLD)));
            }
        }
    }

    private void drop(ItemStack s, Vec3 at) {
        var e = new net.minecraft.world.entity.item.ItemEntity(l, at.x, at.y, at.z, s);
        e.setGlowingTag(true);
        l.addFreshEntity(e);
    }

    private void startBoss(List<ServerPlayer> inside) {
        bossPhase = true;
        rule = Rule.KEINE;
        barEv.removeAllPlayers();
        title(inside, "ENDKAMPF", ChatFormatting.DARK_RED, Mobs.SPECS.get(th.boss).name);
        sound(inside, SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
        Tasks.later(50, () -> {
            if (in.closed) return;
            Vec3 c = new Vec3(cx + 0.5, y + 1, cz + 0.5);
            Effects.burst(l, c, ParticleTypes.EXPLOSION_EMITTER, 3, 1, 0);
            Mob b = spawn(th.boss, c, 1.1, 1.1);
            if (b != null) boss = b.getUUID();
        });
    }

    private long gone = -1;

    private void bossTick(List<ServerPlayer> inside) {
        if (boss == null) return;
        boolean dead = Dungeons.DEAD.remove(boss);
        if (!dead) {
            if (l.getEntity(boss) instanceof Mob m) {
                gone = -1;
                Hazard.arena(l, new Vec3(cx + 0.5, y + 1, cz + 0.5), R - 2, tier(), rank.power, m.getHealth() / m.getMaxHealth(), inside, r, age);
                return;
            }
            if (gone < 0) gone = Tasks.tick;
            if (Tasks.tick - gone < 100) return;
            gone = -1;
            Mob b = spawn(th.boss, new Vec3(cx + 0.5, y + 1, cz + 0.5), 1.1, 1.1);
            boss = b == null ? null : b.getUUID();
            return;
        }
        seal(false);
        chest(new BlockPos(cx - 2, y + 1, cz), 0);
        chest(new BlockPos(cx + 2, y + 1, cz), 0);
        in.finish(new BlockPos(cx, y + 1, cz + 6));
    }

    @Override void close() {
        if (barEv != null) barEv.removeAllPlayers();
        if (endless && !names.isEmpty() && survived > 0) {
            boolean best = Store.world.wellenRekord == survived && recordSaid;
            Msg.broadcast(l.getServer(), Msg.t("[Endlose Wellen] ", ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .append(Msg.t(String.join(", ", names) + " " + (names.size() == 1 ? "hat" : "haben") + " " + survived + " Wellen überstanden."
                            + (best ? " Neuer Rekord!" : " Rekord: " + Store.world.wellenRekord + " (" + Store.world.wellenWer + ")"), ChatFormatting.GOLD)));
        }
    }
}
