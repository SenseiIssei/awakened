package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mixin.enchants.GameModeAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.UUID;

/**
 * Passive Verzauberungen: alle 2 Sekunden Ruestung und Werkzeug in der Hand
 * pruefen. Keine Trankeffekte mehr, nur Attribute und eigene Mechanik.
 */
public final class Passive {
    private Passive() {}

    public static final Identifier OVERLOAD = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_overload");
    public static final Identifier TITAN = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_titan");
    public static final Identifier STEADY = Identifier.fromNamespaceAndPath(Awakened.ID, "ench_steady");

    public static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try { tick(p); } catch (Exception e) { Awakened.LOG.error("Passive Verzauberung", e); }
        }
    }

    private static void tick(ServerPlayer p) {
        double extraHealth = 0, knock = 0;
        RuneSets.Set set = null;
        if (Cfg.I.enchants.enabled && p.isAlive() && !p.isSpectator()) {
            EnumMap<Ench, Integer> a = Worn.of(p);
            ServerLevel l = p.level();
            int v;
            if ((v = a.getOrDefault(Ench.ANGELIC, 0)) > 0 && p.getHealth() < p.getMaxHealth() * 0.6f) feathers(l, p, v);
            if ((v = a.getOrDefault(Ench.IMPLANTS, 0)) > 0) implants(l, p, v);
            if ((v = a.getOrDefault(Ench.TITAN, 0)) > 0) knock = 0.25 * v;
            extraHealth += 2.0 * a.getOrDefault(Ench.OVERLOAD, 0);
            extraHealth += 4.0 * a.getOrDefault(Ench.GODLY_OVERLOAD, 0);

            set = RuneSets.of(p);
            if (set == RuneSets.Set.LEGEND) extraHealth += 4;
            if (set == RuneSets.Set.LIGHT && p.getHealth() < p.getMaxHealth()) p.heal(0.5f);
            patchwork(p);
            if (a.containsKey(Ench.TREASURE_SENSE) && sense(p) > 0 && Combat.ready(p, "ping", 80)) {
                Procs.hit(p, Ench.TREASURE_SENSE);
                Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.8f);
            }
            if (Combat.free(p, "rod") && EData.held(p.getMainHandItem()).containsKey(Ench.TREASURE)) dowse(l, p);
        }

        modifier(p, p.getAttribute(Attributes.MAX_HEALTH), OVERLOAD, extraHealth);
        modifier(p, p.getAttribute(Attributes.KNOCKBACK_RESISTANCE), TITAN, knock);
        RuneSets.apply(p, set);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Engel: Federn schweben um den Spieler herab; wer hineinlaeuft, wird geheilt. */
    private static void feathers(ServerLevel l, ServerPlayer p, int lv) {
        if (Deko.count(p.getUUID(), Ench.ANGELIC) >= 3) return;
        double w = p.getRandom().nextDouble() * Math.PI * 2, r = 1 + p.getRandom().nextDouble() * 1.4;
        Vec3 from = p.position().add(Math.cos(w) * r, 3, Math.sin(w) * r);
        final double ground = p.getY() + 0.6;
        Fx.snd(l, from, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.9f);
        Deko.item(l, p, Ench.ANGELIC, Items.FEATHER, from, 0.7f, 160, d -> {
            double y = Math.max(ground, from.y - d.age * 0.06);
            d.to(from.x + Math.sin(d.age * 0.15) * 0.3, y, from.z + Math.cos(d.age * 0.15) * 0.3);
            d.turn(d.age * 8);
            if (d.age % 5 == 0) Fx.at(l, ParticleTypes.END_ROD, d.pos(), 1, 0.1, 0.005);
            if (d.age < 10) return true;
            for (ServerPlayer q : l.players()) {
                if (!q.isAlive() || q.isSpectator() || q.position().add(0, 0.9, 0).distanceToSqr(d.pos()) > 1.6) continue;
                Procs.hit(p, Ench.ANGELIC);
                Orbs.heal(q, 0.5f + 0.5f * lv);
                Fx.at(l, ParticleTypes.END_ROD, d.pos(), 12, 0.2, 0.05);
                Fx.snd(l, d.pos(), SoundEvents.ALLAY_ITEM_TAKEN, 0.8f, 1.4f);
                return false;
            }
            return true;
        });
    }

    /** Implantate: Reserve waechst mit der Zeit (und mit Siegen, siehe Strikes) und speist bei Hunger. */
    private static void implants(ServerLevel l, ServerPlayer p, int lv) {
        PState s = PState.of(p);
        if (s.get(Ench.IMPLANTS) < 3 * lv && Combat.chance(p, 0.1 + 0.05 * lv)) s.set(Ench.IMPLANTS, s.get(Ench.IMPLANTS) + 1);
        FoodData f = p.getFoodData();
        if (f.getFoodLevel() > 14 || s.get(Ench.IMPLANTS) <= 0) return;
        s.set(Ench.IMPLANTS, s.get(Ench.IMPLANTS) - 1);
        Procs.hit(p, Ench.IMPLANTS);
        f.eat(2, 0.4f);
        Fx.helix(l, p.position(), 0.6, 1.8, Fx.dust(0x7AB040, 0.9f), 16, 0);
        Fx.snd(l, p.position(), SoundEvents.COPPER_BULB_TURN_ON, 0.6f, 0.6f);
        Fx.snd(l, p.position(), SoundEvents.PLAYER_BURP, 0.4f, 1.4f);
    }

    /** Wuenschelrute (Schatzsucher): alle zehn Sekunden ein Funkenpfeil zum naechsten Erz im Umkreis von fuenf Bloecken. */
    private static void dowse(ServerLevel l, ServerPlayer p) {
        Combat.ready(p, "rod", 200);
        BlockPos at = ore(l, p.blockPosition().above(), 5, null);
        if (at == null) return;
        Vec3 eye = p.getEyePosition().add(p.getLookAngle().scale(0.6)), d = Vec3.atCenterOf(at).subtract(eye);
        double len = Math.min(2.5, d.length());
        for (double k = 0; k < len; k += 0.15) {
            Vec3 q = eye.add(d.normalize().scale(k));
            l.sendParticles(p, Fx.dust(0xFFD040, 0.7f), true, true, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.6f);
    }

    /** Naechstes Erz im Wuerfel um `c`, `not` ausgenommen. */
    static BlockPos ore(ServerLevel l, BlockPos c, int r, Block not) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            double dist = q.distSqr(c);
            if (dist >= bd || !l.isLoaded(q)) continue;
            BlockState st = l.getBlockState(q);
            if (!st.is(BlockTags.ORES) && !st.is(Blocks.ANCIENT_DEBRIS) || not != null && st.is(not)) continue;
            best = q.immutable();
            bd = dist;
        }
        return best;
    }

    /** Flickwerk: Haende und Ruestung langsam reparieren. */
    private static void patchwork(ServerPlayer p) {
        // Waehrend des Abbauens nicht: eine Aenderung am Werkzeug wuerde den Abbau beim Client neu starten.
        if (!((GameModeAccess) p.gameMode).fs$isDestroying()) repair(p, p.getMainHandItem());
        repair(p, p.getOffhandItem());
        for (EquipmentSlot s : Worn.SLOTS) repair(p, p.getItemBySlot(s));
    }

    private static void repair(ServerPlayer p, ItemStack s) {
        if (s.isEmpty() || !s.isDamaged()) return;
        int lv = EData.held(s).getOrDefault(Ench.PATCHWORK, 0);
        if (lv <= 0) return;
        ServerLevel l = p.level();
        // Notnaht: kurz vor dem Zerbrechen einmal in fuenf Minuten.
        if (s.getMaxDamage() - s.getDamageValue() <= Math.max(2, s.getMaxDamage() * 0.03) && Combat.ready(p, "stitch", 6000)) {
            Procs.hit(p, Ench.PATCHWORK);
            s.setDamageValue(Math.max(0, s.getDamageValue() - (int) (s.getMaxDamage() * 0.05 * lv)));
            Fx.helix(l, p.position(), 0.7, 1.8, Fx.dust(0xF0F0F0, 0.8f), 30, 0);
            Fx.snd(l, p.position(), SoundEvents.WOLF_ARMOR_REPAIR, 1f, 0.8f);
            Msg.actionbar(p, Msg.t("Notnaht!", ChatFormatting.GREEN, ChatFormatting.BOLD));
            return;
        }
        if (!Combat.chance(p, 0.15 + 0.15 * lv)) return;
        Procs.hit(p, Ench.PATCHWORK);
        boolean master = PState.of(p).charged(Ench.PATCHWORK, 10);
        s.setDamageValue(Math.max(0, s.getDamageValue() - (master ? 6 : 1)));
        // Ein Stich: kurzer Faden an der Hand.
        Vec3 c = p.position().add(0, 1, 0).add(Fx.flat(p).scale(0.4));
        Effects.line(l, c.add(-0.2, 0.15, 0), c.add(0.2, -0.15, 0), Fx.dust(0xE8E0D0, 0.5f), 0.08);
        if (master) Fx.snd(l, c, SoundEvents.WOLF_ARMOR_REPAIR, 0.6f, 1.5f);
    }

    /** Schatzgespuer: Lichtstrahl ueber vollen Truhen im Umkreis von 20 Bloecken, nur fuer diesen Spieler. Liefert die Anzahl. */
    public static int sense(ServerPlayer p) {
        ServerLevel l = p.level();
        if (l.dimension() != Instances.DUNGEON) return 0;
        int found = 0;
        BlockPos c = p.blockPosition();
        for (int cx = (c.getX() - 20) >> 4; cx <= (c.getX() + 20) >> 4; cx++) {
            for (int cz = (c.getZ() - 20) >> 4; cz <= (c.getZ() + 20) >> 4; cz++) {
                LevelChunk ch = l.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (BlockEntity be : ch.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) || !be.getBlockPos().closerThan(c, 20)) continue;
                    RandomizableContainerBlockEntity box = (RandomizableContainerBlockEntity) be;
                    // isEmpty() wuerde eine noch ungewuerfelte Beutetabelle auspacken.
                    if (box.getLootTable() == null && box.isEmpty()) continue;
                    found++;
                    BlockPos q = be.getBlockPos();
                    for (int i = 0; i < 10; i++) {
                        l.sendParticles(p, ParticleTypes.END_ROD, true, true, q.getX() + 0.5, q.getY() + 1 + i * 0.5, q.getZ() + 0.5, 1, 0.02, 0.02, 0.02, 0);
                    }
                }
            }
        }
        return found;
    }

    private static void modifier(ServerPlayer p, AttributeInstance inst, Identifier id, double amount) {
        modifier(p, inst, id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    static void modifier(ServerPlayer p, AttributeInstance inst, Identifier id, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        if (amount > 0) {
            AttributeModifier cur = inst.getModifier(id);
            if (cur == null || cur.amount() != amount) {
                inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
            }
        } else if (inst.hasModifier(id)) {
            inst.removeModifier(id);
        }
    }

    public static void forget(UUID id) {
        RuneSets.forget(id);
    }
}
