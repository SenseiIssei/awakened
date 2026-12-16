package dev.awakened.server.dungeon;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Schutz der Dungeon-Dimension: Raetsel und Spruenge lassen sich nicht wegbauen. */
final class Protection {
    private Protection() {}

    private static boolean guarded(Level l, Player p) {
        return Cfg.I.gates.protectDungeons && !l.isClientSide() && l.dimension() == Instances.DUNGEON && !p.isCreative() && !p.isSpectator();
    }

    private static void hint(Player p) {
        if (p instanceof ServerPlayer sp) Msg.actionbar(sp, Msg.t("Das Gate hält seine Mauern zusammen.", ChatFormatting.RED));
    }

    private static boolean placer(ItemStack s) {
        return s.getItem() instanceof BlockItem && !s.is(Items.SWEET_BERRIES) && !s.is(Items.GLOW_BERRIES) || s.getItem() instanceof BucketItem b && !s.is(Items.BUCKET)
                || s.is(Items.FLINT_AND_STEEL) || s.is(Items.FIRE_CHARGE) || s.is(Items.ARMOR_STAND) || s.is(Items.ITEM_FRAME) || s.is(Items.PAINTING);
    }

    static void init() {
        PlayerBlockBreakEvents.BEFORE.register((level, p, pos, state, be) -> {
            if (!guarded(level, p) || state.is(Blocks.COBWEB)) return true;
            hint(p);
            return false;
        });
        UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
            if (!guarded(level, p)) return InteractionResult.PASS;
            BlockState st = level.getBlockState(hit.getBlockPos());
            boolean opens = st.is(Blocks.CHEST) && !p.isShiftKeyDown();
            if (opens || !placer(p.getItemInHand(hand))) return InteractionResult.PASS;
            hint(p);
            if (p instanceof ServerPlayer sp) sp.inventoryMenu.sendAllDataToRemote();
            return InteractionResult.FAIL;
        });
        UseItemCallback.EVENT.register((p, level, hand) -> {
            if (!guarded(level, p)) return InteractionResult.PASS;
            ItemStack s = p.getItemInHand(hand);
            boolean sprung = p instanceof ServerPlayer jp && Dungeons.jumpArea(jp) && (s.is(Items.WIND_CHARGE) || s.is(Items.FIREWORK_ROCKET) || s.is(Items.TRIDENT) || s.getItem() instanceof net.minecraft.world.item.BoatItem);
            if (!sprung && !s.is(Items.ENDER_PEARL) && !s.is(Items.CHORUS_FRUIT) && !(s.getItem() instanceof BucketItem && !s.is(Items.BUCKET))) return InteractionResult.PASS;
            hint(p);
            if (p instanceof ServerPlayer sp) sp.inventoryMenu.sendAllDataToRemote();
            return InteractionResult.FAIL;
        });
        EntityElytraEvents.ALLOW.register(e -> !(e instanceof Player p && e.level().dimension() == Instances.DUNGEON && Cfg.I.gates.protectDungeons && !p.isCreative()));
    }
}
