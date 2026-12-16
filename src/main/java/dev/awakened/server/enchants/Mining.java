package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

/** Werkzeug-Verzauberungen beim Abbauen. */
public final class Mining {
    private Mining() {}

    /** Waehrend Explosiv/Erdbeben weitere Bloecke abbaut. */
    private static boolean exploding;

    /** Laeuft `run`, ohne dass die Bloecke darin weitere Flaechen-Verzauberungen ausloesen. */
    static void guarded(Runnable run) {
        boolean was = exploding;
        exploding = true;
        try { run.run(); } finally { exploding = was; }
    }

    /** Nach dem Abbau (PlayerBlockBreakEvents.AFTER). */
    public static void after(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be) {
        if (!Cfg.I.enchants.enabled || !(level instanceof ServerLevel l) || !(player instanceof ServerPlayer p)) return;
        try {
            ItemStack tool = p.getMainHandItem();
            EnumMap<Ench, Integer> m = EData.held(tool);
            if (m.isEmpty()) return;
            RandomSource r = p.getRandom();

            boolean work = !p.isCreative();
            int xp = m.getOrDefault(Ench.EXPERIENCE, 0);
            if (xp > 0 && work) sparks(p, pos, state, xp, r);

            int ha = m.getOrDefault(Ench.HASTE, 0);
            if (ha > 0 && work && state.getDestroySpeed(l, pos) > 0) rhythm(l, p, ha);

            int tr = m.getOrDefault(Ench.TREASURE, 0);
            if (tr > 0 && work && state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
                double ch = (state.is(BlockTags.ORES) ? 0.02 : 0.002) * tr * EnchantConfig.I.procMultiplier;
                if (r.nextDouble() < ch) treasure(l, p, pos, r);
            }

            int dg = m.getOrDefault(Ench.DIGGER, 0);
            if (dg > 0 && work && state.is(BlockTags.MINEABLE_WITH_SHOVEL) && !Harvest.found(l, p, pos, r)
                    && r.nextDouble() < 0.012 * dg * EnchantConfig.I.procMultiplier) Harvest.hide(l, p, pos, r);

            if (!exploding && !p.isShiftKeyDown()) {
                boolean allowed = EnchantConfig.I.explosiveInDungeon || l.dimension() != Instances.DUNGEON;
                if (allowed) Harvest.after(l, p, pos, state, tool, m);
                boolean quake = m.containsKey(Ench.EARTHQUAKE);
                int radius = quake ? 2 : m.containsKey(Ench.EXPLOSIVE) ? 1 : 0;
                if (radius > 0 && allowed) {
                    int n = blast(l, p, pos, BlockTags.MINEABLE_WITH_PICKAXE, tool, radius, axis(p), false);
                    if (n > 0) shake(l, p, pos, quake);
                    if (quake) return;
                    Direction d = look(p);
                    if (n > 0 && Combat.chance(p, 0.2)) Tasks.later(15, () -> {
                        // Nachladung: dieselbe Flaeche eine Schicht tiefer, wenn das Werkzeug noch in der Hand liegt.
                        if (p.isRemoved() || p.level() != l || p.getMainHandItem() != tool || p.distanceToSqr(Vec3.atCenterOf(pos)) > 144) return;
                        if (blast(l, p, pos.relative(d), BlockTags.MINEABLE_WITH_PICKAXE, tool, 1, d.getAxis(), true) > 0) {
                            Procs.hit(p, Ench.EXPLOSIVE);
                            Fx.snd(l, Vec3.atCenterOf(pos), SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.8f);
                        }
                    });
                }
                if (m.containsKey(Ench.BULLDOZER) && allowed && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
                    int n = blast(l, p, pos, BlockTags.MINEABLE_WITH_SHOVEL, tool, 1, axis(p), false);
                    if (n > 0) clod(l, p, pos, state, n);
                }
            }
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Abbau", e);
        }
    }

    // ---------------------------------------------------------------- Takt, Funken, Aushub

    public static final Identifier RUSH = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_rush");

    /** Eile: acht Bloecke ohne lange Pause, dann fuenf Sekunden Arbeitsrausch. */
    private static void rhythm(ServerLevel l, ServerPlayer p, int lv) {
        PState s = PState.of(p);
        if (Tasks.tick - s.t(Ench.HASTE) > 60) s.set(Ench.HASTE, 0);
        s.t(Ench.HASTE, Tasks.tick);
        int n = s.get(Ench.HASTE) + 1;
        Msg.privateSound(p, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 0.5f, 0.6f + 0.15f * n);
        if (!s.charged(Ench.HASTE, 8)) return;
        Procs.hit(p, Ench.HASTE);
        Passive.modifier(p, p.getAttribute(Attributes.BLOCK_BREAK_SPEED), RUSH, 0.25 * lv, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        Fx.ring(l, p.position().add(0, 1, 0), 0.9, Fx.dust(0xFFD860, 1.1f), 20);
        Fx.ring(l, p.position().add(0, 0.5, 0), 0.9, ParticleTypes.SMALL_GUST, 8);
        Fx.snd(l, p.position(), SoundEvents.BREEZE_WHIRL, 0.6f, 1.6f);
        Msg.actionbar(p, Msg.t("Arbeitsrausch!", ChatFormatting.GRAY, ChatFormatting.BOLD));
        long end = Tasks.tick + 100;
        s.rush = end;
        Tasks.later(100, () -> {
            if (p.isRemoved() || PState.of(p).rush > end) return;
            Passive.modifier(p, p.getAttribute(Attributes.BLOCK_BREAK_SPEED), RUSH, 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        });
    }

    /** Wissensfunken fliegen zum Spieler; eine Serie von Erzen macht sie groesser. */
    private static void sparks(ServerPlayer p, BlockPos pos, BlockState state, int lv, RandomSource r) {
        boolean ore = state.is(BlockTags.ORES);
        if (!ore && r.nextDouble() >= 0.04 * lv * EnchantConfig.I.procMultiplier) return;
        PState s = PState.of(p);
        if (Tasks.tick - s.t(Ench.EXPERIENCE) > 200) s.set(Ench.EXPERIENCE, 0);
        s.t(Ench.EXPERIENCE, Tasks.tick);
        int combo = ore ? Math.min(5, s.get(Ench.EXPERIENCE) + 1) : 0;
        if (ore) s.set(Ench.EXPERIENCE, combo);
        int amount = ore ? 1 + r.nextInt(2 * lv) + combo / 2 : 1;
        Procs.hit(p, Ench.EXPERIENCE);
        Orbs.fly(p, Ench.EXPERIENCE, Vec3.atCenterOf(pos), null, combo >= 3 ? Items.EXPERIENCE_BOTTLE : null, Fx.dust(0xA8FF50, 0.6f + 0.1f * combo), false, q -> {
            q.giveExperiencePoints(amount);
            Msg.privateSound(q, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.4f, 1f + 0.12f * combo);
        });
    }

    /** Sprengung und Erdbeben treffen Feinde in der Naehe mit Splittern. */
    private static void shake(ServerLevel l, ServerPlayer p, BlockPos pos, boolean quake) {
        Procs.hit(p, quake ? Ench.EARTHQUAKE : Ench.EXPLOSIVE);
        Vec3 c = Vec3.atCenterOf(pos);
        if (quake) {
            for (int i = 1; i <= 3; i++) Fx.ring(l, p.position().add(0, 0.1, 0), 1.6 * i, Fx.pillarDust(Blocks.STONE), 12 + 8 * i);
            Fx.snd(l, c, SoundEvents.WARDEN_DIG, 0.7f, 0.6f);
        }
        for (LivingEntity e : Combat.around(l, quake ? p.position() : c, quake ? 5 : 3.5, p)) {
            if (!Arrows.hostile(e, p)) continue;
            Combat.zap(l, p, e, 2);
            Strikes.push(e, c, quake ? 0.15 : 0.4, quake ? 0.5 : 0.2);
        }
    }

    /** Bagger: der Aushub fliegt als Klumpen nach vorne. */
    private static void clod(ServerLevel l, ServerPlayer p, BlockPos pos, BlockState state, int n) {
        Procs.hit(p, Ench.BULLDOZER);
        Vec3 from = Vec3.atCenterOf(pos), dir = p.getLookAngle();
        Deko.D d = Deko.block(l, p, Ench.BULLDOZER, state, from, 0.3f + 0.04f * n, 10, x -> true);
        Fx.snd(l, from, SoundEvents.ROOTED_DIRT_BREAK, 1f, 0.6f);
        Fx.wave(l, p, from, dir, 0.9, 8, 0.8, true, (q, i) -> {
            Fx.at(l, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), q, 4, 0.15, 0.05);
            if (d != null) { d.to(q); d.turn(i * 40); }
        }, e -> {
            if (!Arrows.hostile(e, p)) return true;
            Combat.zap(l, p, e, 1 + 0.35f * n);
            Strikes.push(e, p.position(), 0.6, 0.2);
            if (d != null) d.end();
            return false;
        });
    }

    /** Blickrichtung als Blockrichtung. */
    static Direction look(ServerPlayer p) { return Direction.orderedByNearest(p)[0]; }

    private static Direction.Axis axis(ServerPlayer p) {
        return Math.abs(p.getXRot()) > 50 ? Direction.Axis.Y : p.getDirection().getAxis();
    }

    /** Flaeche senkrecht zur Blickrichtung abbauen. Schleichen schaltet es aus. */
    private static int blast(ServerLevel l, ServerPlayer p, BlockPos center, TagKey<Block> only, ItemStack tool, int radius, Direction.Axis axis, boolean middle) {
        exploding = true;
        int broken = 0;
        try {
            for (int a = -radius; a <= radius; a++) {
                for (int b = -radius; b <= radius; b++) {
                    if (a == 0 && b == 0 && !middle) continue;
                    BlockPos q = switch (axis) {
                        case Y -> center.offset(a, 0, b);
                        case X -> center.offset(0, a, b);
                        default -> center.offset(a, b, 0);
                    };
                    if (p.getMainHandItem() != tool || tool.isEmpty()) return broken;
                    BlockState st = l.getBlockState(q);
                    if (st.isAir() || !st.is(only)) continue;
                    float h = st.getDestroySpeed(l, q);
                    if (h < 0 || h >= 50) continue;
                    if (l.getBlockEntity(q) != null) continue;
                    if (!l.mayInteract(p, q) || !l.getWorldBorder().isWithinBounds(q)) continue;
                    // destroyBlock loest die normalen Abbau-Ereignisse aus, Schutz anderer Mods greift also.
                    if (p.gameMode.destroyBlock(q)) broken++;
                }
            }
        } finally {
            exploding = false;
            if (broken > 0) {
                Vec3 c = Vec3.atCenterOf(center);
                l.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1 + radius, radius * 0.5, radius * 0.5, radius * 0.5, 0);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.4f, 1.3f);
            }
        }
        return broken;
    }

    private static void treasure(ServerLevel l, ServerPlayer p, BlockPos pos, RandomSource r) {
        int roll = r.nextInt(100);
        ItemStack s;
        if (roll < 30) s = new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(3));
        else if (roll < 55) s = new ItemStack(Items.LAPIS_LAZULI, 3 + r.nextInt(6));
        else if (roll < 72) s = new ItemStack(Items.EMERALD, 1 + r.nextInt(2));
        else if (roll < 87) s = new ItemStack(Items.DIAMOND);
        else if (roll < 95) s = EData.special(EData.MYSTERY_DUST, r);
        else if (roll < 99) s = EData.randomBook(Tier.of(r.nextInt(3)), r);
        else s = new ItemStack(Items.NETHERITE_SCRAP);
        if (s.isEmpty()) return;
        Block.popResource(l, pos, s);
        Procs.hit(p, Ench.TREASURE);
        Vec3 at = Vec3.atCenterOf(pos);
        Deko.D box = Deko.item(l, p, Ench.TREASURE, Items.CHEST, at, 0.3f, 30, d -> {
            d.to(at.x, at.y + Math.min(1.2, d.age * 0.08), at.z);
            d.turn(d.age * 12);
            return true;
        });
        if (box != null) Tasks.later(2, () -> box.shape(0.8f, 0, 0, 0, 10));
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.1);
        l.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.8f);
        Msg.actionbar(p, Msg.t("Schatz gefunden!", ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    /**
     * Ersetzt Block.dropResources(state, level, pos, be, breaker, tool), wenn das
     * Werkzeug Autoschmelzen oder Telepathie hat. true = erledigt.
     */
    public static boolean drops(BlockState state, Level level, BlockPos pos, BlockEntity be, Entity breaker, ItemStack tool) {
        if (!Cfg.I.enchants.enabled || !(level instanceof ServerLevel l) || !(breaker instanceof ServerPlayer p) || tool == null || tool.isEmpty()) return false;
        try {
            EnumMap<Ench, Integer> m = EData.held(tool);
            boolean smelt = m.containsKey(Ench.AUTOSMELT), tele = m.containsKey(Ench.TELEPATHY);
            if (!smelt && !tele) return false;
            List<ItemStack> list = Block.getDrops(state, l, pos, be, breaker, tool);
            boolean smelted = false;
            for (ItemStack d : list) {
                ItemStack out = d;
                if (smelt) {
                    ItemStack s = smelt(l, d);
                    if (s != null) { out = s; smelted = true; }
                }
                if (tele) {
                    if (!exploding && !out.isEmpty()) ghost(l, p, pos, out.copyWithCount(1));
                    Apply.give(p, out);
                } else Block.popResource(l, pos, out);
            }
            if (tele && !exploding) pull(l, p, pos);
            if (smelted) {
                Procs.hit(p, Ench.AUTOSMELT);
                l.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
                if (!exploding) Effects.line(l, p.getEyePosition().add(0, -0.3, 0), Vec3.atCenterOf(pos), ParticleTypes.SMALL_FLAME, 0.25);
            }
            state.spawnAfterBreak(l, pos, tool, true);
            return true;
        } catch (Exception e) {
            Awakened.LOG.error("Verzauberung Drops", e);
            return false;
        }
    }

    /** Telepathie: Abbild des Drops fliegt zum Spieler (die Items sind da schon im Inventar). */
    private static void ghost(ServerLevel l, ServerPlayer p, BlockPos pos, ItemStack look) {
        Procs.hit(p, Ench.TELEPATHY);
        Vec3 from = Vec3.atCenterOf(pos);
        Deko.item(l, p, Ench.TELEPATHY, look, from, 0.35f, 9, false, d -> {
            d.to(from.lerp(p.position().add(0, 1, 0), Math.min(1, d.age / 8.0)));
            Fx.at(l, ParticleTypes.PORTAL, d.pos(), 2, 0.1, 0.1);
            return true;
        });
        Fx.at(l, ParticleTypes.REVERSE_PORTAL, from, 6, 0.2, 0.02);
        Fx.snd(l, from, SoundEvents.ENDER_EYE_LAUNCH, 0.3f, 1.8f);
    }

    /** Auch lose Items neben dem Block kommen mit. */
    private static void pull(ServerLevel l, ServerPlayer p, BlockPos pos) {
        Vec3 to = p.position().add(0, 0.6, 0);
        for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), i -> !i.hasPickUpDelay())) {
            Vec3 d = to.subtract(it.position());
            it.setDeltaMovement(d.scale(0.25).add(0, 0.1, 0));
            it.needsSync = true;
        }
    }

    /** Wird dieser Block vom Schmelzstrahl verfluessigt? */
    static boolean melts(BlockState s) { return s.is(BlockTags.ORES) || s.is(BlockTags.SAND) || s.is(Blocks.ANCIENT_DEBRIS); }

    /** Nur Erze, Rohmetalle und Sand schmelzen, sonst null. */
    private static ItemStack smelt(ServerLevel l, ItemStack d) {
        String path = BuiltInRegistries.ITEM.getKey(d.getItem()).getPath();
        boolean ok = path.startsWith("raw_") || path.endsWith("_ore") || d.is(Items.SAND) || d.is(Items.RED_SAND) || d.is(Items.ANCIENT_DEBRIS);
        if (!ok) return null;
        SingleRecipeInput in = new SingleRecipeInput(d);
        Optional<RecipeHolder<SmeltingRecipe>> r = l.recipeAccess().getRecipeFor(RecipeType.SMELTING, in, l);
        if (r.isEmpty()) return null;
        ItemStack res = r.get().value().assemble(in);
        if (res.isEmpty()) return null;
        res = res.copy();
        res.setCount(Math.min(res.getMaxStackSize(), res.getCount() * d.getCount()));
        return res;
    }
}
