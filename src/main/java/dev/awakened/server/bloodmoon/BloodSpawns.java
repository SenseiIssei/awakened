package dev.awakened.server.bloodmoon;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Zusaetzliche, staerkere Monster waehrend des Blutmonds. */
final class BloodSpawns {
    private BloodSpawns() {}

    static final String TAG = "fs_bm";
    /** Hoechstens so viele Blutmond-Monster im Umkreis von 64 Bloecken um einen Spieler. */
    private static final int CAP_NEAR = 14;
    private static final String[] IDS = {"bm_zombie", "bm_skeleton", "bm_spider", "bm_brute"};
    private static final int[] WEIGHTS = {40, 30, 20, 10};
    private static final Map<UUID, Double> BUDGET = new HashMap<>();

    static void register() {
        Mobs.register(new MobSpec("bm_zombie", EntityTypes.ZOMBIE, "Blutmond-Zombie")
                .hp(26).dmg(4.5).spd(0.25).arm(2).xp(12)
                .gear((m, r) -> {
                    redArmor(m, true);
                    if (r >= 4) m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r >= 7 ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
                })
                .after((m, r) -> noReinforcements(m)));
        Mobs.register(new MobSpec("bm_skeleton", EntityTypes.SKELETON, "Blutmond-Skelett")
                .hp(22).dmg(4).spd(0.26).xp(12)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    m.setItemSlot(EquipmentSlot.HEAD, Kit.red(Items.LEATHER_HELMET));
                    m.setItemSlot(EquipmentSlot.CHEST, Kit.red(Items.LEATHER_CHESTPLATE));
                }));
        Mobs.register(new MobSpec("bm_spider", EntityTypes.SPIDER, "Blutmond-Spinne")
                .hp(22).dmg(4).spd(0.33).xp(12)
                .abilities(r -> new ArrayList<>(List.of(Abilities.aggro(24))))
                .after((m, r) -> Kit.noJockey(m)));
        Mobs.register(new MobSpec("bm_brute", EntityTypes.HUSK, "Blutmond-Schlächter")
                .hp(48).dmg(7).spd(0.24).size(1.3).arm(4).kb(0.4).xp(30).elite()
                .gear((m, r) -> {
                    redArmor(m, false);
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r >= 6 ? Items.DIAMOND_AXE : Items.IRON_AXE));
                })
                .abilities(r -> new ArrayList<>(List.of(Abilities.leap(140), Abilities.unstuck())))
                .after((m, r) -> { noReinforcements(m); m.setBaby(false); Kit.noJockey(m); }));
    }

    private static void redArmor(Mob m, boolean helmet) {
        if (helmet) m.setItemSlot(EquipmentSlot.HEAD, Kit.red(Items.LEATHER_HELMET));
        m.setItemSlot(EquipmentSlot.CHEST, Kit.red(Items.LEATHER_CHESTPLATE));
        m.setItemSlot(EquipmentSlot.LEGS, Kit.red(Items.LEATHER_LEGGINGS));
        m.setItemSlot(EquipmentSlot.FEET, Kit.red(Items.LEATHER_BOOTS));
    }

    static void noReinforcements(Mob m) {
        AttributeInstance a = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (a != null) a.setBaseValue(0);
    }

    /** Einmal pro Sekunde waehrend des Blutmonds. */
    static void tick(ServerLevel ow, long nightTag) { dev.awakened.server.core.Vanilla.quiet(true, () -> run(ow, nightTag)); }

    private static void run(ServerLevel ow, long nightTag) {
        double perSecond = Math.max(0, Cfg.I.bloodMoon.extraSpawnsPerPlayerPerMinute) / 60.0;
        if (perSecond <= 0) return;
        RandomSource r = ow.getRandom();
        for (ServerPlayer p : ow.players()) {
            if (!Kit.fighter(p)) continue;
            double b = BUDGET.getOrDefault(p.getUUID(), 0.0) + perSecond;
            int n = 0;
            while (b >= 1) { n++; b -= 1; }
            if (r.nextDouble() < b) { n++; b = 0; }
            BUDGET.put(p.getUUID(), b);
            if (n == 0) continue;
            long near = ow.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64), m -> m.entityTags().contains(TAG)).size();
            for (int i = 0; i < n && near < CAP_NEAR; i++) {
                if (spawnOne(ow, p, nightTag, r)) near++;
            }
        }
    }

    static void clearBudget() { BUDGET.clear(); }

    private static boolean spawnOne(ServerLevel ow, ServerPlayer p, long nightTag, RandomSource r) {
        String id = pick(r);
        MobSpec spec = Mobs.SPECS.get(id);
        if (spec == null) return false;
        // 20 bis 42 Bloecke entfernt, nur in dunklen Ecken (Fackeln schuetzen).
        BlockPos pos = Kit.findSpot(ow, p, 20, 42, spec.type, spec.scale, 7, r);
        if (pos == null) return false;
        Rank rank = Kit.rankNear(ow, p.position(), 64);
        Mob m = Mobs.spawn(ow, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, id, rank, 1.0);
        if (m == null) return false;
        m.addTag(TAG);
        m.addTag(BloodMoon.NIGHT_TAG + nightTag);
        m.setTarget(p);
        ow.sendParticles(ParticleTypes.CRIMSON_SPORE, m.getX(), m.getY() + 1, m.getZ(), 20, 0.4, 0.6, 0.4, 0.01);
        return true;
    }

    private static String pick(RandomSource r) {
        int sum = 0;
        for (int w : WEIGHTS) sum += w;
        int x = r.nextInt(sum);
        for (int i = 0; i < IDS.length; i++) {
            x -= WEIGHTS[i];
            if (x < 0) return IDS[i];
        }
        return IDS[0];
    }
}
