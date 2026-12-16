package dev.awakened.server.bloodmoon;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Vanilla;
import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Nachtbosse: erscheinen ab und zu nachts nahe einem Spieler, verschwinden am Morgen. */
final class NightBosses {
    private NightBosses() {}

    static final String TAG = "fs_nightboss";
    /** Kurzname -> Spec-Id. */
    static final Map<String, String> BOSSES = new LinkedHashMap<>();
    private static final Map<String, java.util.function.Supplier<ItemStack>> TROPHY = new LinkedHashMap<>();

    private static List<Ability> list(Ability... a) { return new ArrayList<>(List.of(a)); }

    static void register() {
        // Zombie-Koenig
        Mobs.register(new MobSpec("nb_king_guard", EntityTypes.ZOMBIE, "Königswache")
                .hp(26).dmg(4).spd(0.25).arm(4)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                })
                .after((m, r) -> { m.setBaby(false); BloodSpawns.noReinforcements(m); Kit.noJockey(m); }));
        boss("zombie_king", new MobSpec("nb_zombie_king", EntityTypes.ZOMBIE, "Zombie-König")
                .hp(320).dmg(8).spd(0.25).size(2.4).arm(8).xp(400).boss("YELLOW", 3)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                    m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r >= 6 ? Items.NETHERITE_SWORD : r >= 3 ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
                })
                .abilities(r -> list(Kit.hunt(), Abilities.leap(110), Abilities.summon(260, "nb_king_guard", 3, 6),
                        Kit.from(2, Abilities.shockwave(170, 6)), Kit.from(3, Abilities.charge(150)), Abilities.enrage(), Abilities.unstuck()))
                .after((m, r) -> { m.setBaby(false); BloodSpawns.noReinforcements(m); Kit.noJockey(m); }),
                () -> ItemB.of(Items.ZOMBIE_HEAD).name("Krone des Zombie-Königs", ChatFormatting.GOLD).lore("Trophäe eines Nachtbosses").glow().build());

        // Knochenlord
        Mobs.register(new MobSpec("nb_bone_minion", EntityTypes.SKELETON, "Knochenkrieger")
                .hp(20).dmg(3.5).spd(0.26)
                .gear((m, r) -> m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW))));
        boss("bone_lord", new MobSpec("nb_bone_lord", EntityTypes.SKELETON, "Knochenlord")
                .hp(240).dmg(6).spd(0.27).size(1.8).arm(6).xp(400).boss("WHITE", 3)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
                })
                .abilities(r -> list(Kit.hunt(), Abilities.arrowRain(170, 10 + r), Abilities.blink(220),
                        Abilities.summon(280, "nb_bone_minion", 3, 6), Kit.from(2, Abilities.arrowRain(110, 8 + r)),
                        Kit.from(3, Abilities.shockwave(160, 5)), Abilities.unstuck())),
                () -> ItemB.of(Items.SKELETON_SKULL).name("Schädel des Knochenlords", ChatFormatting.WHITE).lore("Trophäe eines Nachtbosses").glow().build());

        // Spinnenkoenigin
        Mobs.register(new MobSpec("nb_brood", EntityTypes.CAVE_SPIDER, "Brutspinne")
                .hp(12).dmg(2.5).spd(0.32).size(0.9)
                .after((m, r) -> Kit.noJockey(m)));
        boss("spider_queen", new MobSpec("nb_spider_queen", EntityTypes.SPIDER, "Spinnenkönigin")
                .hp(270).dmg(7).spd(0.32).size(2.2).arm(4).xp(400).boss("PURPLE", 3)
                .abilities(r -> list(Kit.hunt(), Abilities.webs(170), Abilities.poisonCloud(210), Abilities.leap(130),
                        Abilities.summon(230, "nb_brood", 4, 8), Kit.from(2, Abilities.webs(100)), Kit.from(3, Abilities.enrage()),
                        Abilities.unstuck()))
                .after((m, r) -> Kit.noJockey(m)),
                () -> ItemB.of(Items.SPIDER_EYE).name("Auge der Spinnenkönigin", ChatFormatting.DARK_PURPLE).lore("Trophäe eines Nachtbosses").glow().build());

        // Creeper-Titan: kein Anschwellen, nur blockschonende Druckwellen.
        Mobs.register(new MobSpec("nb_mini_creeper", EntityTypes.CREEPER, "Mini-Creeper")
                .hp(10).dmg(2).spd(0.3).size(0.6)
                .abilities(r -> list(Kit.miniFuse()))
                .after((m, r) -> Kit.fixGoals(m)));
        boss("creeper_titan", new MobSpec("nb_creeper_titan", EntityTypes.CREEPER, "Creeper-Titan")
                .hp(340).dmg(9).spd(0.24).size(3.0).arm(6).xp(400).boss("GREEN", 3)
                .abilities(r -> list(Kit.hunt(), Abilities.shockwave(150, 7), Abilities.meteors(220, 3 + r / 2),
                        Abilities.summon(240, "nb_mini_creeper", 3, 6), Kit.from(2, Abilities.meteors(140, 4 + r / 2)),
                        Kit.from(3, Kit.titanFuse(260)), Abilities.unstuck()))
                .after((m, r) -> Kit.fixGoals(m)),
                () -> ItemB.of(Items.CREEPER_HEAD).name("Kern des Creeper-Titanen", ChatFormatting.GREEN).lore("Trophäe eines Nachtbosses").glow().build());

        // Hexenmeisterin
        Mobs.register(new MobSpec("nb_hex_spirit", EntityTypes.VEX, "Hexengeist")
                .hp(10).dmg(3).spd(0.3));
        boss("hexenmeisterin", new MobSpec("nb_hexenmeisterin", EntityTypes.WITCH, "Hexenmeisterin")
                .hp(220).dmg(5).spd(0.27).size(1.6).arm(4).xp(400).boss("PURPLE", 3)
                .abilities(r -> list(Kit.hunt(), Abilities.fangs(120), Abilities.poisonCloud(180), Abilities.heal(420, 0.15),
                        Abilities.blink(230), Kit.from(2, Abilities.summon(300, "nb_hex_spirit", 2, 4)),
                        Kit.from(3, Abilities.lightning(220, 2)), Abilities.unstuck())),
                () -> ItemB.of(Items.TOTEM_OF_UNDYING).name("Talisman der Hexenmeisterin", ChatFormatting.LIGHT_PURPLE).lore("Trophäe eines Nachtbosses").build());

        // Enderwaechter
        Mobs.register(new MobSpec("nb_endermite", EntityTypes.ENDERMITE, "Endermilbe")
                .hp(8).dmg(2).spd(0.3));
        boss("ender_warden", new MobSpec("nb_ender_warden", EntityTypes.ENDERMAN, "Enderwächter")
                .hp(270).dmg(9).spd(0.32).size(1.8).arm(4).xp(400).boss("PURPLE", 3)
                .abilities(r -> list(Kit.hunt(), Abilities.blink(140), Abilities.pull(230), Abilities.roar(270),
                        Kit.from(2, Abilities.summon(280, "nb_endermite", 3, 6)), Kit.from(3, Abilities.shockwave(160, 5)),
                        Abilities.enrage()))
                .after((m, r) -> Kit.fixGoals(m)),
                () -> ItemB.of(Items.ENDER_EYE, 4).name("Auge des Enderwächters", ChatFormatting.DARK_AQUA).lore("Trophäe eines Nachtbosses").glow().build());

        // Ertrunkener Admiral
        Mobs.register(new MobSpec("nb_sailor", EntityTypes.DROWNED, "Ertrunkener Matrose")
                .hp(22).dmg(4).spd(0.25)
                .gear((m, r) -> m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)))
                .after((m, r) -> { m.setBaby(false); BloodSpawns.noReinforcements(m); Kit.noJockey(m); }));
        boss("drowned_admiral", new MobSpec("nb_drowned_admiral", EntityTypes.DROWNED, "Ertrunkener Admiral")
                .hp(280).dmg(8).spd(0.26).size(2.0).arm(6).xp(400).boss("BLUE", 3)
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.TURTLE_HELMET));
                    m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.NAUTILUS_SHELL));
                })
                .abilities(r -> list(Kit.hunt(), Abilities.charge(160), Abilities.pull(240), Abilities.summon(260, "nb_sailor", 3, 6),
                        Kit.from(2, Abilities.lightning(200, 2 + r / 3)), Kit.from(3, Abilities.frostAura(5)), Abilities.unstuck()))
                .after((m, r) -> { m.setBaby(false); BloodSpawns.noReinforcements(m); Kit.noJockey(m); }),
                () -> ItemB.of(Items.HEART_OF_THE_SEA).name("Herz des Admirals", ChatFormatting.AQUA).lore("Trophäe eines Nachtbosses").glow().build());
    }

    private static void boss(String key, MobSpec spec, java.util.function.Supplier<ItemStack> trophy) {
        Mobs.register(spec);
        BOSSES.put(key, spec.id);
        TROPHY.put(spec.id, trophy);
    }

    /** Kurzname oder Spec-Id zu Spec-Id (oder null). */
    static String resolve(String s) {
        if (BOSSES.containsKey(s)) return BOSSES.get(s);
        return BOSSES.containsValue(s) ? s : null;
    }

    static boolean isNightBoss(Entity e) { return e.entityTags().contains(TAG); }

    // ------------------------------------------------------------ Spawnen

    /** Zufaelliger Boss nahe einem zufaelligen Spieler in der Overworld. */
    static boolean spawnRandom(ServerLevel ow, long nightTag, boolean bloodMoon) {
        List<ServerPlayer> ps = ow.getPlayers(Kit::fighter);
        if (ps.isEmpty()) return false;
        RandomSource r = ow.getRandom();
        ServerPlayer p = ps.get(r.nextInt(ps.size()));
        List<String> ids = new ArrayList<>(BOSSES.values());
        String id = ids.get(r.nextInt(ids.size()));
        Rank rank = Rank.forLevel(Kit.avgLevel(ps));
        if (bloodMoon) rank = rank.next();
        return spawnNear(ow, p, id, rank, nightTag) != null;
    }

    /** Spawnt den Boss 28 bis 45 Bloecke vom Spieler entfernt (Fallback naeher), mit Ankuendigung. */
    static Mob spawnNear(ServerLevel ow, ServerPlayer p, String id, Rank rank, Long nightTag) {
        MobSpec spec = Mobs.SPECS.get(id);
        if (spec == null) return null;
        RandomSource r = ow.getRandom();
        BlockPos pos = Kit.findSpot(ow, p, 28, 45, spec.type, spec.scale, -1, r);
        if (pos == null) pos = Kit.findSpot(ow, p, 12, 28, spec.type, spec.scale, -1, r);
        if (pos == null) return null;
        int helpers = ow.getPlayers(q -> Kit.fighter(q) && q.distanceToSqr(p) < 64 * 64).size();
        Mob m = spawnAt(ow, Vec3.atBottomCenterOf(pos), id, rank, 1 + 0.35 * Math.max(0, helpers - 1), nightTag);
        if (m == null) return null;
        m.setTarget(p);
        announce(ow.getServer(), m, p, pos);
        return m;
    }

    static Mob spawnAt(ServerLevel l, Vec3 at, String id, Rank rank, double mult, Long nightTag) {
        Vanilla.push();
        try { return make(l, at, id, rank, mult, nightTag); } finally { Vanilla.pop(); }
    }

    private static Mob make(ServerLevel l, Vec3 at, String id, Rank rank, double mult, Long nightTag) {
        Mob m = Mobs.spawn(l, at.x, at.y, at.z, id, rank, mult);
        if (m == null) return null;
        m.addTag(TAG);
        if (nightTag != null) m.addTag(BloodMoon.NIGHT_TAG + nightTag);
        LightningBolt b = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
        if (b != null) {
            b.setVisualOnly(true);
            b.addTag(Vanilla.FX);
            b.snapTo(at.x, at.y, at.z, 0, 0);
            l.addFreshEntity(b);
        }
        l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1, at.z, 60, 1, 1.5, 1, 0.05);
        return m;
    }

    private static void announce(MinecraftServer server, Mob m, ServerPlayer near, BlockPos pos) {
        int dist = (int) Math.round(Math.sqrt(near.blockPosition().distSqr(pos)));
        String dir = direction(pos.getX() - near.getX(), pos.getZ() - near.getZ());
        MutableComponent line = Component.empty().append(m.getDisplayName())
                .append(Msg.t(" ist erschienen! " + dist + " Blöcke " + dir + " von " + near.getGameProfile().name()
                        + " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")", ChatFormatting.RED));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Vanilla.is(p)) continue;
            Msg.sys(p, line);
            if (p.level() == m.level()) {
                Msg.title(p, Msg.t("Nachtboss", ChatFormatting.DARK_RED, ChatFormatting.BOLD), m.getDisplayName(), 10, 60, 20);
                Msg.privateSound(p, SoundEvents.WITHER_SPAWN, 0.7f, 0.9f);
            }
        }
    }

    /** Himmelsrichtung von (dx, dz) auf Deutsch; Minecraft: -z ist Norden. */
    static String direction(double dx, double dz) {
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0) deg += 360;
        String[] n = {"nördlich", "nordöstlich", "östlich", "südöstlich", "südlich", "südwestlich", "westlich", "nordwestlich"};
        return n[(int) Math.round(deg / 45.0) % 8];
    }

    // ------------------------------------------------------------ Tod und Beute

    static void onDeath(Mob m) {
        if (!(m.level() instanceof ServerLevel l)) return;
        String id = Mobs.tagValue(m, "fs_id:");
        Rank rank = Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F);
        List<ServerPlayer> heroes = l.getPlayers(p -> p.distanceToSqr(m) < 48 * 48 && !p.isSpectator() && !Vanilla.is(p));
        RandomSource r = l.getRandom();
        List<ItemStack> loot = loot(id, rank, r);
        placeChest(l, m, loot);
        long xp = 150L * (rank.ordinal() + 1) * (rank.ordinal() + 2) / 2 + 150;
        for (ServerPlayer p : heroes) {
            try { Hooks.giveXp.accept(p, xp, "Nachtboss besiegt"); } catch (Exception e) { Awakened.LOG.error("Boss-EXP", e); }
            Msg.title(p, Msg.t("Sieg", ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty().append(m.getDisplayName()).append(Msg.t(" besiegt", ChatFormatting.YELLOW)), 8, 50, 15);
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        StringBuilder names = new StringBuilder();
        for (ServerPlayer p : heroes) {
            if (names.length() > 0) names.append(", ");
            names.append(p.getGameProfile().name());
        }
        MutableComponent msg = Component.empty().append(m.getDisplayName())
                .append(Msg.t(heroes.isEmpty() ? " wurde besiegt!" : " wurde besiegt von " + names + "!", ChatFormatting.GOLD));
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (!Vanilla.is(p)) Msg.sys(p, msg);
    }

    private static List<ItemStack> loot(String id, Rank rank, RandomSource r) {
        int o = rank.ordinal();
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(Items.DIAMOND, Math.min(32, 2 + o * 2 + r.nextInt(3))));
        int scraps = o >= 3 ? 1 + o / 3 : (r.nextFloat() < 0.35f ? 1 : 0);
        if (scraps > 0) out.add(new ItemStack(Items.NETHERITE_SCRAP, scraps));
        out.add(new ItemStack(Items.GOLD_INGOT, 4 + r.nextInt(6) + o));
        out.add(new ItemStack(Items.EMERALD, 3 + r.nextInt(5) + o));
        out.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 6 + o * 2));
        out.add(new ItemStack(Items.GOLDEN_APPLE, 1 + o / 3));
        if (o >= 5 && r.nextFloat() < 0.25f + 0.05f * o) out.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        if (o >= 7 && r.nextFloat() < 0.5f) out.add(new ItemStack(Items.NETHERITE_INGOT));
        int books = 1 + o / 3;
        for (int i = 0; i < books; i++) {
            int tier = Math.max(0, Math.min(5, o / 2 + r.nextInt(2)));
            try {
                ItemStack b = Hooks.randomBook.apply(tier, r);
                if (b != null && !b.isEmpty()) out.add(b);
            } catch (Exception e) { Awakened.LOG.error("Boss-Buch", e); }
        }
        ItemStack t = TROPHY.containsKey(id) ? TROPHY.get(id).get() : null;
        if (t != null) out.add(t.copy());
        return out;
    }

    /** Kiste an der Todesstelle (nur in Luft oder ersetzbaren Bloecken), sonst Items fallen lassen. */
    private static void placeChest(ServerLevel l, Mob m, List<ItemStack> loot) {
        BlockPos base = m.blockPosition();
        for (int dy = 0; dy < 4; dy++) {
            BlockPos p = base.above(dy);
            BlockState s = l.getBlockState(p);
            if (!s.canBeReplaced() || !l.getFluidState(p).isEmpty() || !l.isLoaded(p)) continue;
            l.setBlockAndUpdate(p, Blocks.CHEST.defaultBlockState());
            if (l.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                int slot = 0;
                for (ItemStack it : loot) {
                    if (slot < chest.getContainerSize()) chest.setItem(slot++, it);
                    else m.spawnAtLocation(l, it);
                }
                chest.setChanged();
                l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 40, 0.5, 0.8, 0.5, 0.2);
                l.playSound(null, p, SoundEvents.CHEST_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.8f);
                return;
            }
        }
        for (ItemStack it : loot) m.spawnAtLocation(l, it);
    }

    // ------------------------------------------------------------ Morgen

    /** Entfernt Nachtbosse dieser Nacht (oder alle mit Nacht-Tag, wenn nightTag null). */
    static int vanish(ServerLevel ow, Long nightTag) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : ow.getAllEntities()) {
            if (!isNightBoss(e) || !e.isAlive()) continue;
            String n = Mobs.tagValue(e, BloodMoon.NIGHT_TAG);
            if (n == null) continue;
            if (nightTag == null || n.equals(Long.toString(nightTag))) gone.add(e);
        }
        for (Entity e : gone) {
            Component name = e.getDisplayName();
            Vanilla.push();
            ow.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 60, 1, 1.5, 1, 0.02);
            Vanilla.pop();
            Tracked t = Mobs.get(e);
            if (t != null && t.bar != null) t.bar.removeAllPlayers();
            e.discard();
            for (ServerPlayer p : ow.getServer().getPlayerList().getPlayers()) if (!Vanilla.is(p)) p.sendSystemMessage(Msg.sys("").append(name.copy()).append(Msg.t(" ist im Morgengrauen verschwunden.", ChatFormatting.GRAY)));
        }
        return gone.size();
    }
}
