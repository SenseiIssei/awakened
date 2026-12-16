package dev.awakened.server.enchants;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Holzfaeller, Erzader, Erntesegen, Goldgraeber, Schmelzstrahl, Echoschlag und
 * Magmabohrer. Weitere Bloecke laufen
 * ueber gameMode.destroyBlock (Schutz anderer Mods, Haltbarkeit, Telepathie)
 * und in Mining.guarded, damit sie nicht selbst wieder etwas ausloesen.
 */
public final class Harvest {
    private Harvest() {}

    static void after(ServerLevel l, ServerPlayer p, BlockPos pos, BlockState state, ItemStack tool, EnumMap<Ench, Integer> m) {
        if (p.isCreative()) return;
        if (m.containsKey(Ench.LUMBERJACK) && state.is(BlockTags.LOGS)) {
            // Nur nach oben und zur Seite: der Boden und Balken darunter bleiben stehen.
            List<BlockPos> logs = connected(l, pos, s -> s.is(state.getBlock()), Math.max(0, EnchantConfig.I.lumberjackLimit - 1), pos.getY());
            int n = breakAll(l, p, tool, logs);
            if (n > 0) l.playSound(null, pos, SoundEvents.AXE_STRIP.value(), SoundSource.BLOCKS, 1f, 0.7f);
            if (n > 1) timber(l, p, pos, state, n);
        }
        int ve = m.getOrDefault(Ench.VEIN, 0);
        if (ve > 0 && ore(state)) {
            String fam = family(state);
            List<BlockPos> vein = connected(l, pos, s -> ore(s) && family(s).equals(fam), 4 + 8 * ve, Integer.MIN_VALUE);
            int n = breakAll(l, p, tool, vein);
            if (n > 0) {
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 15, 0.6, 0.6, 0.6, 0.1);
                l.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
                Procs.hit(p, Ench.VEIN);
                // Nachhall: Welle laeuft die Ader entlang, dann glimmt das naechste Erz (nur fuer diesen Spieler).
                for (int i = 0; i < vein.size(); i++) {
                    Vec3 c = Vec3.atCenterOf(vein.get(i));
                    float pitch = 0.8f + 0.04f * i;
                    Tasks.later(1 + i, () -> {
                        Fx.at(l, ParticleTypes.ELECTRIC_SPARK, c, 6, 0.3, 0.05);
                        Fx.snd(l, c, SoundEvents.AMETHYST_BLOCK_STEP, 0.5f, pitch);
                    });
                }
                Tasks.later(2 + vein.size(), () -> glimmer(l, p, pos));
            }
        }
        if (m.containsKey(Ench.AUTOSMELT) && Mining.melts(state) && Combat.chance(p, 0.35)) melt(l, p, pos, tool);
        int ec = m.getOrDefault(Ench.ECHO_MINE, 0);
        if (ec > 0 && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && Combat.chance(p, 0.15 * ec)) echo(l, p, pos, state, tool, ec);
        int md = m.getOrDefault(Ench.MAGMA_DRILL, 0);
        if (md > 0 && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && PState.of(p).charged(Ench.MAGMA_DRILL, 12)) drill(l, p, pos, tool, 3 + 2 * md, md);
        if (m.containsKey(Ench.HARVESTER) && replant(state) != null) crops(l, p, pos, state, tool);
    }

    // ---------------------------------------------------------------- Strahlen und Echo

    /** Bloecke in gerader Linie hinter `pos`, solange sie passen. */
    private static List<BlockPos> line(ServerLevel l, BlockPos pos, Direction d, int len, Predicate<BlockState> want) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 1; i <= len; i++) {
            BlockPos q = pos.relative(d, i);
            if (!l.isLoaded(q) || l.getBlockEntity(q) != null) break;
            BlockState st = l.getBlockState(q);
            float h = st.getDestroySpeed(l, q);
            if (st.isAir() || h < 0 || h >= 50 || !want.test(st)) break;
            out.add(q);
        }
        return out;
    }

    /** Schmelzstrahl: bis zu zwei weitere Erze oder Sandbloecke dahinter, dazu Hitze fuer Feinde davor. */
    private static void melt(ServerLevel l, ServerPlayer p, BlockPos pos, ItemStack tool) {
        Direction d = Mining.look(p);
        Vec3 a = Vec3.atCenterOf(pos), b = a.add(d.getUnitVec3().scale(2.4));
        Effects.line(l, p.getEyePosition().add(0, -0.3, 0), b, ParticleTypes.FLAME, 0.2);
        Fx.snd(l, a, SoundEvents.BLAZE_SHOOT, 0.4f, 1.6f);
        Procs.hit(p, Ench.AUTOSMELT);
        breakAll(l, p, tool, line(l, pos, d, 2, Mining::melts));
        for (LivingEntity e : Combat.around(l, a, 2.5, p)) {
            if (!Arrows.hostile(e, p)) continue;
            e.igniteForSeconds(2);
            Combat.zap(l, p, e, 1);
        }
    }

    private static void echo(ServerLevel l, ServerPlayer p, BlockPos pos, BlockState state, ItemStack tool, int lv) {
        Direction d = Mining.look(p);
        Vec3 c = Vec3.atCenterOf(pos);
        Fx.at(l, ParticleTypes.SCULK_CHARGE_POP, c, 8, 0.3, 0.02);
        Fx.snd(l, c, SoundEvents.SCULK_CLICKING, 1f, 1.2f);
        Tasks.later(8, () -> {
            if (p.isRemoved() || p.level() != l || p.distanceToSqr(c) > 144) return;
            int n = breakAll(l, p, tool, line(l, pos, d, lv, s -> s.is(state.getBlock())));
            for (int i = 0; i <= lv; i++) Fx.ring(l, c.add(d.getUnitVec3().scale(i)), 0.4, Fx.dust(0x30C8D8, 1f), 10);
            Fx.snd(l, c, SoundEvents.SCULK_CLICKING_STOP, 1f, 0.8f);
            if (n > 0) Procs.hit(p, Ench.ECHO_MINE);
        });
    }

    private static void drill(ServerLevel l, ServerPlayer p, BlockPos pos, ItemStack tool, int len, int lv) {
        Procs.hit(p, Ench.MAGMA_DRILL);
        Direction d = Mining.look(p);
        Vec3 a = Vec3.atCenterOf(pos);
        Msg.actionbar(p, Msg.t("Magmabohrer!", ChatFormatting.GOLD, ChatFormatting.BOLD));
        Fx.snd(l, a, SoundEvents.FIRECHARGE_USE, 1f, 0.7f);
        Deko.D head = Deko.block(l, p, Ench.MAGMA_DRILL, Blocks.MAGMA_BLOCK.defaultBlockState(), a, 0.5f, len + 4, x -> {
            x.to(a.add(d.getUnitVec3().scale(Math.min(len, x.age))));
            x.turn(x.age * 60);
            Fx.at(l, ParticleTypes.LAVA, x.pos(), 1, 0.1, 0);
            Fx.at(l, ParticleTypes.FLAME, x.pos(), 6, 0.2, 0.03);
            return true;
        });
        Tasks.later(2, () -> {
            if (p.isRemoved() || p.level() != l) return;
            breakAll(l, p, tool, line(l, pos, d, len, s -> s.is(BlockTags.MINEABLE_WITH_PICKAXE)));
            Vec3 b = a.add(d.getUnitVec3().scale(len));
            Effects.line(l, a, b, ParticleTypes.FLAME, 0.3);
            for (LivingEntity e : Combat.around(l, a.lerp(b, 0.5), len * 0.5 + 1, p)) {
                if (!Arrows.hostile(e, p)) continue;
                Vec3 q = Fx.mid(e).subtract(a);
                double along = q.dot(d.getUnitVec3());
                if (along < 0 || along > len || q.subtract(d.getUnitVec3().scale(along)).length() > 1.4) continue;
                e.igniteForSeconds(3);
                Combat.zap(l, p, e, 2 + 2 * lv);
            }
        });
    }

    /** Naechstes Erz in der Umgebung zeigen. */
    private static void glimmer(ServerLevel l, ServerPlayer p, BlockPos pos) {
        if (p.isRemoved() || p.level() != l) return;
        BlockPos at = Passive.ore(l, pos, 7, null);
        if (at == null) return;
        Vec3 c = Vec3.atCenterOf(at);
        Fx.times(1, 10, 6, i -> {
            if (!p.isRemoved() && p.level() == l) l.sendParticles(p, ParticleTypes.GLOW, true, true, c.x, c.y, c.z, 8, 0.4, 0.4, 0.4, 0);
        });
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.8f);
    }

    /** Der gefaellte Baum kippt sichtbar nach vorne und trifft, wer darunter steht. */
    private static void timber(ServerLevel l, ServerPlayer p, BlockPos pos, BlockState log, int n) {
        Procs.hit(p, Ench.LUMBERJACK);
        Vec3 foot = Vec3.atCenterOf(pos), dir = Fx.flat(p);
        int parts = Math.min(5, n);
        for (int i = 0; i < parts; i++) {
            double h = (i + 1) * Math.max(1, n / (double) parts * 0.8);
            Deko.D d = Deko.block(l, p, Ench.LUMBERJACK, log, foot.add(0, h, 0), 0.8f, 20, x -> {
                double w = Math.min(Math.PI / 2, Math.pow(x.age / 14.0, 2) * Math.PI / 2);
                x.to(foot.add(dir.scale(Math.sin(w) * h)).add(0, Math.cos(w) * h, 0));
                return true;
            });
            if (d != null) d.shape(0.8f, -p.getYRot(), 90, 0, 14);
        }
        Tasks.later(15, () -> {
            Fx.at(l, new BlockParticleOption(ParticleTypes.BLOCK, log), foot.add(dir.scale(2)), 40, 1.2, 0.1);
            Fx.snd(l, foot, SoundEvents.WOOD_FALL, 1.4f, 0.5f);
            if (p.isRemoved()) return;
            for (LivingEntity e : Combat.around(l, foot.add(dir.scale(2)), 3, p)) {
                if (Arrows.hostile(e, p)) Combat.zap(l, p, e, Math.min(8, 2 + 0.3f * n));
            }
        });
    }

    // ---------------------------------------------------------------- Verbundene Bloecke

    private static boolean ore(BlockState s) {
        return s.is(BlockTags.ORES) || s.is(Blocks.ANCIENT_DEBRIS);
    }

    /** Erz und seine Tiefenschiefer-Variante gehoeren zusammen. */
    private static String family(BlockState s) {
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.startsWith("deepslate_") ? path.substring(10) : path;
    }

    /** Breitensuche ueber alle 26 Nachbarn, naechste zuerst; der Startblock selbst ist nicht dabei. */
    private static List<BlockPos> connected(ServerLevel l, BlockPos start, Predicate<BlockState> want, int limit, int minY) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        BlockPos first = start.immutable();
        seen.add(first);
        todo.add(first);
        while (!todo.isEmpty() && out.size() < limit) {
            BlockPos c = todo.poll();
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
                if (out.size() >= limit) break;
                if (q.getY() < minY || seen.contains(q) || !l.isLoaded(q)) continue;
                BlockPos im = q.immutable();
                seen.add(im);
                if (!want.test(l.getBlockState(im))) continue;
                out.add(im);
                todo.add(im);
            }
        }
        return out;
    }

    private static int breakAll(ServerLevel l, ServerPlayer p, ItemStack tool, List<BlockPos> list) {
        if (list.isEmpty()) return 0;
        int[] n = {0};
        Mining.guarded(() -> {
            for (BlockPos q : list) {
                if (p.getMainHandItem() != tool || tool.isEmpty()) return;
                // Das Werkzeug nicht ganz aufbrauchen.
                if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= 1) return;
                if (!l.mayInteract(p, q) || !l.getWorldBorder().isWithinBounds(q)) continue;
                if (p.gameMode.destroyBlock(q)) n[0]++;
            }
        });
        return n[0];
    }

    // ---------------------------------------------------------------- Erntesegen

    /** Junge Pflanze, wenn `s` reif ist, sonst null. */
    private static BlockState replant(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof CropBlock c) return c.isMaxAge(s) ? c.getStateForAge(0) : null;
        if (b instanceof NetherWartBlock) return s.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE ? s.setValue(NetherWartBlock.AGE, 0) : null;
        if (b instanceof CocoaBlock) return s.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE ? s.setValue(CocoaBlock.AGE, 0) : null;
        return null;
    }

    private static void crops(ServerLevel l, ServerPlayer p, BlockPos center, BlockState state, ItemStack tool) {
        // Den abgebauten Block selbst sofort neu pflanzen; seine Beute wirft Vanilla danach ab.
        plant(l, center, replant(state));
        Mining.guarded(() -> {
            for (BlockPos q : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
                if (q.equals(center)) continue;
                if (p.getMainHandItem() != tool || tool.isEmpty()) return;
                BlockPos im = q.immutable();
                BlockState young = replant(l.getBlockState(im));
                if (young == null || !l.mayInteract(p, im)) continue;
                if (p.gameMode.destroyBlock(im)) plant(l, im, young);
            }
        });
        if (PState.of(p).charged(Ench.HARVESTER, 3)) {
            // Erntewelle: drei Bloecke breit, fuenf weit, ein Schritt alle zwei Ticks.
            Procs.hit(p, Ench.HARVESTER);
            Direction d = p.getDirection(), side = d.getClockWise();
            BlockPos c = center.immutable();
            Fx.times(2, 2, 5, i -> {
                if (p.isRemoved() || p.level() != l) return;
                Mining.guarded(() -> {
                    for (int k = -1; k <= 1; k++) {
                        BlockPos q = c.relative(d, 2 + i).relative(side, k);
                        if (p.getMainHandItem() != tool || tool.isEmpty() || !l.isLoaded(q)) return;
                        Fx.at(l, Fx.dust(0xF0D060, 1.2f), Vec3.atCenterOf(q), 4, 0.3, 0);
                        BlockState young = replant(l.getBlockState(q));
                        if (young == null || !l.mayInteract(p, q)) continue;
                        if (p.gameMode.destroyBlock(q)) plant(l, q, young);
                    }
                });
                Fx.snd(l, Vec3.atCenterOf(c.relative(d, 2 + i)), SoundEvents.CROP_BREAK, 0.8f, 0.9f + 0.1f * i);
            });
        }
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 12, 1, 0.3, 1, 0);
        l.playSound(null, center, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.8f, 1f);
    }

    private static void plant(ServerLevel l, BlockPos pos, BlockState young) {
        if (young != null && l.getBlockState(pos).isAir() && young.canSurvive(l, pos)) l.setBlockAndUpdate(pos, young);
    }

    // ---------------------------------------------------------------- Goldgraeber

    private record Spot(GlobalPos at, long until) {}
    /** Glitzernde Fundstellen je Spieler. */
    private static final Map<UUID, Spot> SPOTS = new HashMap<>();

    /** Fuer Tests: wo glitzert es gerade? */
    public static BlockPos spot(UUID id) {
        Spot s = SPOTS.get(id);
        return s == null || s.until < Tasks.tick ? null : s.at.pos();
    }

    /** Wurde gerade die Fundstelle ausgegraben? */
    static boolean found(ServerLevel l, ServerPlayer p, BlockPos pos, RandomSource r) {
        Spot s = SPOTS.get(p.getUUID());
        if (s == null) return false;
        if (s.until < Tasks.tick) { SPOTS.remove(p.getUUID()); return false; }
        if (!s.at.equals(GlobalPos.of(l.dimension(), pos))) return false;
        SPOTS.remove(p.getUUID());
        dig(l, p, pos, r);
        return true;
    }

    /** Fundstelle in einem Grabblock daneben verstecken; ohne passenden Nachbarn gibt es den Fund sofort. */
    static void hide(ServerLevel l, ServerPlayer p, BlockPos pos, RandomSource r) {
        if (spot(p.getUUID()) != null) return;
        List<BlockPos> can = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 1, 3))) {
            if (!q.equals(pos) && l.getBlockState(q).is(BlockTags.MINEABLE_WITH_SHOVEL) && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()) can.add(q.immutable());
        }
        if (can.isEmpty()) { dig(l, p, pos, r); return; }
        BlockPos at = can.get(r.nextInt(can.size()));
        Spot s = new Spot(GlobalPos.of(l.dimension(), at), Tasks.tick + 400);
        SPOTS.put(p.getUUID(), s);
        Msg.actionbar(p, Msg.t("In der Nähe glitzert etwas.", ChatFormatting.GRAY));
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
        Tasks.repeat(5, 10, x -> {
            if (SPOTS.get(p.getUUID()) != s || s.until < Tasks.tick || p.isRemoved() || p.level() != l) return false;
            l.sendParticles(p, ParticleTypes.WAX_ON, true, true, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 5, 0.25, 0.1, 0.25, 0.02);
            l.sendParticles(p, ParticleTypes.GLOW, true, true, at.getX() + 0.5, at.getY() + 1.4, at.getZ() + 0.5, 2, 0.1, 0.3, 0.1, 0);
            return true;
        });
    }

    static void forget(UUID id) { SPOTS.remove(id); }

    static void dig(ServerLevel l, ServerPlayer p, BlockPos pos, RandomSource r) {
        Procs.hit(p, Ench.DIGGER);
        int roll = r.nextInt(100);
        ItemStack s;
        if (roll < 35) s = new ItemStack(Items.GOLD_NUGGET, 2 + r.nextInt(4));
        else if (roll < 60) s = new ItemStack(Items.IRON_NUGGET, 2 + r.nextInt(4));
        else if (roll < 75) s = new ItemStack(Items.FLINT, 1 + r.nextInt(2));
        else if (roll < 88) s = new ItemStack(Items.BONE, 1 + r.nextInt(2));
        else if (roll < 97) s = new ItemStack(Items.AMETHYST_SHARD);
        else s = new ItemStack(Items.EMERALD);
        Block.popResource(l, pos, s);
        l.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.6f);
        Msg.actionbar(p, Msg.t("Fund!", ChatFormatting.GRAY, ChatFormatting.BOLD));
    }
}
