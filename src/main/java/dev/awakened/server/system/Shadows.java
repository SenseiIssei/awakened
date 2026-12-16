package dev.awakened.server.system;

import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mixin.MobAccess;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Schattenarmee: Extraktion ("ERHEBE DICH") nach dem Tod eines Bosses oder
 * Elite-Mobs, gerufene Schatten als echte Mobs, die dem Besitzer folgen und
 * dessen Ziele angreifen. Verschwinden beim Ausloggen oder Dimensionswechsel.
 */
public final class Shadows {
    private Shadows() {}

    public static final String TAG = "fs_shadow";
    private static final String[] LEGEND = {"Igris", "Beru", "Tank", "Iron", "Tusk", "Kaisel", "Greed", "Fang", "Jima", "Bellion", "Kamish", "Kargalgan"};

    private record Pending(String type, String name, Rank rank, boolean boss, Vec3 pos, ResourceKey<Level> dim, long until, int tries) {
        Pending withTries(int t) { return new Pending(type, name, rank, boss, pos, dim, until, t); }
    }

    private static final class Active {
        final PlayerData.Shadow sh;
        final Mob mob;
        Active(PlayerData.Shadow sh, Mob mob) { this.sh = sh; this.mob = mob; }
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, List<Active>> ACTIVE = new HashMap<>();
    private static final Set<UUID> LIVE_IDS = new HashSet<>();

    public static boolean isShadow(Entity e) { return e != null && e.entityTags().contains(TAG); }

    private static UUID ownerOf(Entity e) {
        String o = Mobs.ownerTag(e);
        try { return o == null ? null : UUID.fromString(o); } catch (Exception ex) { return null; }
    }

    public static boolean monarch(ServerPlayer p) { return Quests.MONARCH.equals(Store.get(p).job); }

    public static int summonCap(ServerPlayer p) {
        return Math.max(1, Math.min(Cfg.I.system.maxShadows, 2 + Store.get(p).level / 15));
    }

    public static List<Mob> active(ServerPlayer p) {
        List<Mob> out = new ArrayList<>();
        for (Active a : ACTIVE.getOrDefault(p.getUUID(), List.of())) out.add(a.mob);
        return out;
    }

    public static boolean isSummoned(ServerPlayer p, PlayerData.Shadow sh) {
        for (Active a : ACTIVE.getOrDefault(p.getUUID(), List.of())) if (a.sh == sh) return true;
        return false;
    }

    // ---------------- Extraktion ----------------

    /** Kill-Hook: Elite-Mobs (Bosse laufen ueber onBoss, damit alle Beteiligten etwas davon haben). */
    public static void onKill(ServerPlayer p, LivingEntity v) {
        if (!monarch(p) || !(v instanceof Mob m) || isShadow(m)) return;
        String id = Mobs.tagValue(m, "fs_id:");
        MobSpec spec = id == null ? null : Mobs.SPECS.get(id);
        boolean boss = spec != null ? spec.boss : m.entityTags().contains("fs_boss");
        if (boss) return;
        boolean elite = spec != null && spec.elite;
        // Starke Vanilla-Gegner (z. B. Verwuester) zaehlen ebenfalls.
        boolean strongVanilla = spec == null && m instanceof Enemy && m.getMaxHealth() >= 80 && !(m instanceof WitherBoss);
        if (!elite && !strongVanilla) return;
        Pending cur = PENDING.get(p.getUUID());
        if (cur != null && cur.boss && cur.until > Tasks.tick) return;
        Rank r = spec != null ? Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F) : Store.get(p).rank();
        String name = spec != null ? spec.name : m.getType().getDescription().getString();
        open(p, m, typeId(m), name, r, false);
    }

    /** Boss-Hook: fuer jeden beteiligten Schattenmonarchen. */
    public static void onBoss(ServerPlayer p, String specId, Rank rank) {
        if (!monarch(p) || Arena.isTrialBoss(specId)) return;
        ServerLevel l = p.level();
        Mob corpse = null;
        for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.isDeadOrDying()
                && (specId != null ? m.entityTags().contains("fs_id:" + specId) : m.entityTags().contains("fs_boss")))) {
            corpse = m;
            break;
        }
        if (corpse == null) return;
        MobSpec spec = specId == null ? null : Mobs.SPECS.get(specId);
        String name = spec != null ? spec.name : corpse.getType().getDescription().getString();
        // Bosse bekommen einen Eigennamen: das erste Wort ihres Namens.
        String first = name.split(" ")[0];
        if (first.length() >= 3) name = first;
        else name = LEGEND[p.getRandom().nextInt(LEGEND.length)];
        open(p, corpse, typeId(corpse), name, rank, true);
    }

    private static String typeId(Mob m) { return EntityType.getKey(m.getType()).toString(); }

    private static void open(ServerPlayer p, Mob corpse, String type, String name, Rank rank, boolean boss) {
        long until = Tasks.tick + SystemConfig.I.shadows.windowSeconds * 20L;
        PENDING.put(p.getUUID(), new Pending(type, name, rank, boss, corpse.position(), corpse.level().dimension(), until, SystemConfig.I.shadows.tries));
        Msg.sys(p, Msg.t("Eine Seele verweilt. ", ChatFormatting.DARK_PURPLE)
                .append(Msg.t("Schleichen + F", ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Msg.t(" oder ", ChatFormatting.GRAY)).append(Msg.t("/arise", ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Msg.t(" (" + SystemConfig.I.shadows.windowSeconds + " s)", ChatFormatting.GRAY)));
        Msg.privateSound(p, SoundEvents.SOUL_ESCAPE.value(), 1f, 0.6f);
    }

    public static boolean hasPending(ServerPlayer p) {
        Pending pe = PENDING.get(p.getUUID());
        return pe != null && pe.until > Tasks.tick;
    }

    public static Component pendingLine(ServerPlayer p) {
        Pending pe = PENDING.get(p.getUUID());
        if (pe == null || pe.until <= Tasks.tick) return null;
        long s = (pe.until - Tasks.tick + 19) / 20;
        return Msg.t("Schattenextraktion: ", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .append(Msg.t(pe.name + " ", ChatFormatting.WHITE)).append(Msg.rank(pe.rank))
                .append(Msg.t("  " + s + " s, " + pe.tries + " Versuche", ChatFormatting.GRAY));
    }

    public static double chance(ServerPlayer p, Rank target, boolean boss) {
        SystemConfig.Shadows c = SystemConfig.I.shadows;
        PlayerData d = Store.get(p);
        double ch = c.chanceBase + d.intel * c.chancePerInt + (d.rank().ordinal() - target.ordinal()) * c.chancePerRankDiff;
        if (boss) ch *= c.bossChanceFactor;
        return Math.max(c.chanceMin, Math.min(c.chanceMax, ch));
    }

    /** /arise oder Schleichen + F. */
    public static void arise(ServerPlayer p) {
        if (!monarch(p)) { Msg.sys(p, "Nur ein Schattenmonarch kann Schatten erheben."); return; }
        Pending pe = PENDING.get(p.getUUID());
        if (pe == null || pe.until <= Tasks.tick) { Msg.sys(p, "Hier verweilt keine Seele."); return; }
        if (p.level().dimension() != pe.dim || p.position().distanceTo(pe.pos) > 24) {
            Msg.sys(p, "Du bist zu weit von der Seele entfernt.");
            return;
        }
        PlayerData d = Store.get(p);
        if (d.shadows.size() >= SystemConfig.I.shadows.maxStored) {
            Msg.sys(p, "Deine Armee ist voll. Entlasse zuerst einen Schatten.");
            return;
        }
        int cost = SystemConfig.I.shadows.extractMana;
        if (!StatEffects.useMana(p, cost)) {
            Msg.actionbar(p, Msg.t("Nicht genug Mana (" + (int) d.mana + "/" + cost + ")", ChatFormatting.BLUE));
            return;
        }
        ServerLevel l = p.level();
        Effects.ring(l, pe.pos, 1.5, ParticleTypes.SOUL, 24);
        if (p.getRandom().nextDouble() < chance(p, pe.rank, pe.boss)) {
            PENDING.remove(p.getUUID());
            PlayerData.Shadow sh = new PlayerData.Shadow(pe.type, pe.name, pe.rank.name());
            d.shadows.add(sh);
            ceremony(p, sh, pe.pos);
            Titles.check(p);
            if (active(p).size() < summonCap(p)) Tasks.later(30, () -> { if (!p.isRemoved()) spawn(p, sh, pe.pos); });
        } else {
            int left = pe.tries - 1;
            l.playSound(null, pe.pos.x, pe.pos.y, pe.pos.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 1.4f);
            Effects.burst(l, pe.pos.add(0, 0.5, 0), ParticleTypes.SMOKE, 20, 0.4, 0.02);
            if (left <= 0) {
                PENDING.remove(p.getUUID());
                Msg.title(p, Msg.t("Extraktion gescheitert", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD),
                        Msg.t("Die Seele ist verloren.", ChatFormatting.GRAY), 5, 30, 10);
            } else {
                PENDING.put(p.getUUID(), pe.withTries(left));
                Msg.title(p, Component.empty(), Msg.t("Extraktion fehlgeschlagen. Noch " + left + " Versuch" + (left == 1 ? "" : "e") + ".", ChatFormatting.GRAY), 0, 25, 5);
            }
        }
    }

    /** Der grosse Moment. */
    public static void ceremony(ServerPlayer p, PlayerData.Shadow sh, Vec3 pos) {
        ServerLevel l = p.level();
        Rank r = Rank.parse(sh.rank, Rank.F);
        Msg.title(p, Msg.t("ERHEBE DICH", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                Component.empty().append(Msg.t(sh.name + " ", ChatFormatting.WHITE)).append(Msg.rank(r))
                        .append(Msg.t(" schließt sich deiner Armee an", ChatFormatting.GRAY)), 5, 60, 20);
        Msg.privateSound(p, SoundEvents.WITHER_SPAWN, 0.5f, 0.5f);
        l.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7f, 0.6f);
        Msg.sys(p, Msg.t("Extraktion erfolgreich: ", ChatFormatting.DARK_PURPLE).append(Msg.t(sh.name + " ", ChatFormatting.WHITE)).append(Msg.rank(r)));
        int[] n = {0};
        Tasks.repeat(1, 2, s -> {
            n[0]++;
            double h = n[0] * 0.2;
            Effects.ring(l, pos.add(0, h, 0), 1.3 - n[0] * 0.04, ParticleTypes.SQUID_INK, 16);
            Effects.burst(l, pos.add(0, h, 0), Effects.dust(0x120018, 2f), 10, 0.5, 0.01);
            Effects.burst(l, pos.add(0, 0.2, 0), ParticleTypes.LARGE_SMOKE, 6, 0.6, 0.02);
            return n[0] < 15;
        });
    }

    /** Alle 10 Ticks: Seelen sichtbar machen, Ablauf melden. */
    private static void tickPending(MinecraftServer s) {
        for (var it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Pending pe = e.getValue();
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            if (pe.until <= Tasks.tick || p == null) {
                it.remove();
                if (p != null) Msg.actionbar(p, Msg.t("Die Seele hat sich verflüchtigt.", ChatFormatting.DARK_GRAY));
                continue;
            }
            ServerLevel l = s.getLevel(pe.dim);
            if (l != null) {
                Effects.burst(l, pe.pos.add(0, 0.4, 0), ParticleTypes.SOUL, 3, 0.3, 0.02);
                Effects.burst(l, pe.pos.add(0, 0.2, 0), ParticleTypes.SQUID_INK, 2, 0.3, 0.01);
            }
        }
    }

    // ---------------- Rufen und Entlassen ----------------

    public static boolean summon(ServerPlayer p, PlayerData.Shadow sh) {
        if (!monarch(p)) { Msg.sys(p, "Nur ein Schattenmonarch kann Schatten rufen."); return false; }
        if (isSummoned(p, sh)) return false;
        if (active(p).size() >= summonCap(p)) {
            Msg.sys(p, "Du kannst derzeit höchstens " + summonCap(p) + " Schatten gleichzeitig rufen.");
            return false;
        }
        Long cd = Store.get(p).cooldowns.get(cdKey(sh));
        if (cd != null && cd > Tasks.tick) {
            Msg.sys(p, sh.name + " erholt sich noch (" + (cd - Tasks.tick + 19) / 20 + " s).");
            return false;
        }
        Rank r = Rank.parse(sh.rank, Rank.F);
        int cost = SystemConfig.I.shadows.summonManaBase + r.ordinal() * 2;
        if (!StatEffects.useMana(p, cost)) {
            Msg.sys(p, "Nicht genug Mana für " + sh.name + " (" + cost + ").");
            return false;
        }
        Vec3 look = p.getLookAngle();
        Vec3 at = p.position().add(-look.x * 1.5 + (p.getRandom().nextDouble() - 0.5) * 2, 0, -look.z * 1.5 + (p.getRandom().nextDouble() - 0.5) * 2);
        BlockPos bp = BlockPos.containing(at);
        if (!p.level().getBlockState(bp).getCollisionShape(p.level(), bp).isEmpty()) at = p.position();
        return spawn(p, sh, at) != null;
    }

    private static String cdKey(PlayerData.Shadow sh) { return "shadow:" + System.identityHashCode(sh); }

    private static boolean unsuitable(Mob m) {
        // Hexen werfen Schadenstraenke, das heilt Untote: als Schatten unbrauchbar.
        if (!(m instanceof PathfinderMob) || m instanceof Creeper || m instanceof WitherBoss || m instanceof net.minecraft.world.entity.monster.Witch) return true;
        if (m.getAttribute(Attributes.ATTACK_DAMAGE) == null) return true;
        return ((MobAccess) m).fs$goals().getAvailableGoals().isEmpty();
    }

    private static Mob spawn(ServerPlayer p, PlayerData.Shadow sh, Vec3 at) {
        ServerLevel l = p.level();
        Entity e = null;
        Identifier id = Identifier.tryParse(sh.type == null ? "" : sh.type);
        if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            e = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(l, EntitySpawnReason.MOB_SUMMONED);
        }
        if (!(e instanceof Mob m0) || unsuitable(m0)) {
            if (e != null) e.discard();
            e = EntityTypes.WITHER_SKELETON.create(l, EntitySpawnReason.MOB_SUMMONED);
        }
        if (!(e instanceof PathfinderMob m)) return null;
        Rank r = Rank.parse(sh.rank, Rank.F);
        PlayerData d = Store.get(p);
        m.snapTo(at.x, at.y, at.z, p.getYRot(), 0f);

        // Ziele: nur die des Besitzers (setzt der Takt unten), keine eigenen Zielsucher.
        MobAccess acc = (MobAccess) m;
        acc.fs$targets().removeAllGoals(g -> true);
        acc.fs$goals().removeAllGoals(g -> g instanceof RandomStrollGoal || g instanceof LookAtPlayerGoal
                || g instanceof AvoidEntityGoal || g instanceof RestrictSunGoal || g instanceof FleeSunGoal);
        acc.fs$goals().addGoal(1, new Follow(m, p.getUUID()));
        if (!(m instanceof Monster)) acc.fs$goals().addGoal(2, new MeleeAttackGoal(m, 1.25, true));

        // Werte: Rang, Intelligenz und Stufe des Schattens.
        double grow = (1 + d.intel * 0.01) * (1 + (sh.level - 1) * 0.03);
        mult(m, Attributes.MAX_HEALTH, (1 + r.power * 0.6) * grow);
        mult(m, Attributes.ATTACK_DAMAGE, (0.8 + r.power * 0.35) * grow);
        mult(m, Attributes.MOVEMENT_SPEED, 1.15);
        AttributeInstance fr = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (fr != null) fr.setBaseValue(32);
        m.setHealth(m.getMaxHealth());

        // Dunkle Ausruestung.
        if (m instanceof AbstractSkeleton) m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        else m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r.ordinal() >= Rank.A.ordinal() ? Items.NETHERITE_SWORD : Items.IRON_SWORD));
        m.setItemSlot(EquipmentSlot.HEAD, dark(Items.LEATHER_HELMET));
        m.setItemSlot(EquipmentSlot.CHEST, dark(Items.LEATHER_CHESTPLATE));
        m.setItemSlot(EquipmentSlot.LEGS, dark(Items.LEATHER_LEGGINGS));
        m.setItemSlot(EquipmentSlot.FEET, dark(Items.LEATHER_BOOTS));
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0f);
        m.setCanPickUpLoot(false);
        m.setPersistenceRequired();
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        m.setCustomName(Component.empty().append(Msg.t("Schatten: ", ChatFormatting.DARK_PURPLE)).append(Msg.t(sh.name, ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                .append(Component.literal(" ")).append(Msg.rank(r)));
        m.setCustomNameVisible(true);
        m.addTag(TAG);
        m.addTag("fs_owner:" + p.getUUID());

        LIVE_IDS.add(m.getUUID());
        ACTIVE.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(new Active(sh, m));
        l.addFreshEntity(m);
        Effects.burst(l, at.add(0, 1, 0), ParticleTypes.SQUID_INK, 40, 0.4, 0.05);
        Effects.burst(l, at.add(0, 0.2, 0), ParticleTypes.LARGE_SMOKE, 15, 0.5, 0.02);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.5f, 0.5f);
        return m;
    }

    private static ItemStack dark(net.minecraft.world.level.ItemLike item) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(0x16101E));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    private static void mult(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double f) {
        AttributeInstance i = m.getAttribute(a);
        if (i != null) i.setBaseValue(i.getBaseValue() * f);
    }

    public static void dismiss(ServerPlayer p, PlayerData.Shadow sh) {
        List<Active> list = ACTIVE.get(p.getUUID());
        if (list == null) return;
        for (var it = list.iterator(); it.hasNext(); ) {
            Active a = it.next();
            if (a.sh != sh) continue;
            it.remove();
            vanish(a.mob);
        }
    }

    public static void dismissAll(ServerPlayer p) { dismissAll(p.getUUID()); }

    private static void dismissAll(UUID owner) {
        List<Active> list = ACTIVE.remove(owner);
        if (list == null) return;
        for (Active a : list) vanish(a.mob);
    }

    private static void vanish(Mob m) {
        LIVE_IDS.remove(m.getUUID());
        if (m.isRemoved()) return;
        if (m.level() instanceof ServerLevel l) {
            Effects.burst(l, m.position().add(0, 1, 0), ParticleTypes.SQUID_INK, 25, 0.3, 0.05);
        }
        m.discard();
    }

    public static void summonAll(ServerPlayer p) { summonAll(p, false); }

    /** Markierte rufen (nur die markierten); ohne Markierung alle. */
    public static void summonMarked(ServerPlayer p) {
        boolean any = false;
        for (PlayerData.Shadow sh : Store.get(p).shadows) any |= sh.marked;
        summonAll(p, any);
    }

    public static int marked(ServerPlayer p) {
        int n = 0;
        for (PlayerData.Shadow sh : Store.get(p).shadows) if (sh.marked) n++;
        return n;
    }

    private static void summonAll(ServerPlayer p, boolean onlyMarked) {
        for (PlayerData.Shadow sh : new ArrayList<>(Store.get(p).shadows)) {
            if (onlyMarked && !sh.marked) continue;
            if (active(p).size() >= summonCap(p)) break;
            if (isSummoned(p, sh)) continue;
            if (!summon(p, sh)) break;
        }
    }

    public static void release(ServerPlayer p, PlayerData.Shadow sh) {
        dismiss(p, sh);
        Store.get(p).shadows.remove(sh);
        Msg.sys(p, sh.name + " wurde aus deiner Armee entlassen.");
    }

    /** Schattenaustausch: der Schatten in Blickrichtung, sonst der entfernteste. */
    public static Mob exchangeTarget(ServerPlayer p) {
        Mob best = null;
        double bestScore = -1e9;
        Vec3 look = p.getLookAngle().normalize();
        for (Mob m : active(p)) {
            if (!m.isAlive() || m.level() != p.level()) continue;
            double dist = m.distanceTo(p);
            if (dist > 64 || dist < 2) continue;
            double dot = m.position().subtract(p.position()).normalize().dot(look);
            double score = (dot > 0.9 ? 1000 : 0) + dist;
            if (score > bestScore) { bestScore = score; best = m; }
        }
        return best;
    }

    // ---------------- Verhalten ----------------

    /** Folgt dem Besitzer, solange kein Ziel da ist. */
    private static final class Follow extends Goal {
        private final PathfinderMob mob;
        private final UUID owner;
        private int recalc;

        Follow(PathfinderMob mob, UUID owner) {
            this.mob = mob;
            this.owner = owner;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private ServerPlayer owner() {
            MinecraftServer s = mob.level().getServer();
            return s == null ? null : s.getPlayerList().getPlayer(owner);
        }

        @Override
        public boolean canUse() {
            ServerPlayer o = owner();
            return mob.getTarget() == null && o != null && o.level() == mob.level() && mob.distanceToSqr(o) > 25;
        }

        @Override
        public boolean canContinueToUse() {
            ServerPlayer o = owner();
            return mob.getTarget() == null && o != null && o.level() == mob.level() && mob.distanceToSqr(o) > 6;
        }

        @Override
        public void start() { recalc = 0; }

        @Override
        public void stop() { mob.getNavigation().stop(); }

        @Override
        public void tick() {
            ServerPlayer o = owner();
            if (o == null) return;
            mob.getLookControl().setLookAt(o, 10f, mob.getMaxHeadXRot());
            if (--recalc <= 0) {
                recalc = 10;
                mob.getNavigation().moveTo(o, mob.distanceToSqr(o) > 100 ? 1.4 : 1.1);
            }
        }
    }

    private static boolean validTarget(LivingEntity t, ServerPlayer owner) {
        if (t == null || !t.isAlive() || t instanceof Player || isShadow(t)) return false;
        if (t instanceof TamableAnimal ta && ta.isTame()) return false;
        return t.level() == owner.level() && t.distanceToSqr(owner) < 28 * 28;
    }

    private static LivingEntity pickTarget(ServerPlayer o, Mob shadow) {
        int now = o.tickCount;
        LivingEntity t = o.getLastHurtMob();
        if (validTarget(t, o) && now - o.getLastHurtMobTimestamp() < 200) return t;
        t = o.getLastHurtByMob();
        if (validTarget(t, o) && now - o.getLastHurtByMobTimestamp() < 200) return t;
        t = shadow.getLastHurtByMob();
        if (validTarget(t, o)) return t;
        // Monster in der Naehe des Besitzers, zuerst die, die ihn angreifen.
        Mob best = null;
        double bd = 1e9;
        for (Mob m : o.level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(12), m -> m instanceof Enemy && validTarget(m, o)
                && !(m instanceof Enderman) && !(m instanceof ZombifiedPiglin))) {
            double dd = m.distanceToSqr(o) - (m.getTarget() == o ? 1000 : 0);
            if (dd < bd) { bd = dd; best = m; }
        }
        return best;
    }

    /** Alle 10 Ticks. */
    private static void tickActive(MinecraftServer s) {
        for (var it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer o = s.getPlayerList().getPlayer(e.getKey());
            List<Active> list = e.getValue();
            if (o == null) {
                for (Active a : list) vanish(a.mob);
                it.remove();
                continue;
            }
            for (var li = list.iterator(); li.hasNext(); ) {
                Active a = li.next();
                Mob m = a.mob;
                if (m.isRemoved() || !m.isAlive()) { LIVE_IDS.remove(m.getUUID()); li.remove(); continue; }
                if (m.level() != o.level()) { vanish(m); li.remove(); continue; }
                if (m.distanceToSqr(o) > 30 * 30) {
                    Vec3 at = o.position().add((o.getRandom().nextDouble() - 0.5) * 3, 0, (o.getRandom().nextDouble() - 0.5) * 3);
                    m.teleportTo(at.x, at.y, at.z);
                    m.getNavigation().stop();
                    Effects.burst((ServerLevel) m.level(), at.add(0, 1, 0), ParticleTypes.SQUID_INK, 20, 0.3, 0.05);
                }
                LivingEntity t = m.getTarget();
                if (t != null && !validTarget(t, o)) { m.setTarget(null); t = null; }
                if (t == null) {
                    LivingEntity n = pickTarget(o, m);
                    if (n != null) m.setTarget(n);
                }
                if (Tasks.tick % 20 == 0) {
                    Effects.burst((ServerLevel) m.level(), m.position().add(0, 0.1, 0), Effects.dust(0x1A0026, 1.2f), 4, 0.3, 0.01);
                }
            }
            if (list.isEmpty()) it.remove();
        }
    }

    public static void tick(MinecraftServer s) {
        tickPending(s);
        tickActive(s);
    }

    // ---------------- Ereignisse ----------------

    /** Kein Schaden zwischen Schatten und Spielern bzw. dem eigenen Lager. */
    public static boolean allowDamage(LivingEntity victim, DamageSource src) {
        Entity att = src.getEntity();
        if (att == null) return true;
        boolean vs = isShadow(victim), as = isShadow(att);
        if (as && (victim instanceof Player || vs)) return false;
        if (vs && att instanceof Player) return false;
        return true;
    }

    /** Ein gefallener Schatten stirbt nicht, er kehrt in den Schatten zurueck. */
    public static boolean allowDeath(LivingEntity e) {
        if (!isShadow(e) || !(e instanceof Mob m)) return true;
        m.setHealth(1f);
        UUID owner = ownerOf(m);
        MinecraftServer s = m.level().getServer();
        ServerPlayer o = owner == null || s == null ? null : s.getPlayerList().getPlayer(owner);
        if (o != null) {
            List<Active> list = ACTIVE.get(owner);
            if (list != null) {
                for (var it = list.iterator(); it.hasNext(); ) {
                    Active a = it.next();
                    if (a.mob != m) continue;
                    it.remove();
                    Store.get(o).cooldowns.put(cdKey(a.sh), Tasks.tick + SystemConfig.I.shadows.respawnSeconds * 20L);
                    Msg.sys(o, Msg.t(a.sh.name + " ist gefallen und kehrt in deinen Schatten zurück.", ChatFormatting.GRAY));
                }
            }
        }
        Tasks.later(1, () -> vanish(m));
        return false;
    }

    /** Schatten-Kill: kleine Chance, dass der Schatten staerker wird. */
    public static void onShadowKill(ServerPlayer owner, Entity killer) {
        if (!isShadow(killer)) return;
        for (Active a : ACTIVE.getOrDefault(owner.getUUID(), List.of())) {
            if (a.mob != killer || a.sh.level >= 30) continue;
            if (owner.getRandom().nextDouble() < 0.04) {
                a.sh.level++;
                Msg.sys(owner, Msg.t(a.sh.name + " ist auf Stufe " + a.sh.level + " gestiegen.", ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    /** Verwaiste Schatten (z. B. nach Absturz) beim Laden entfernen. */
    public static void onLoad(Entity e) {
        if (isShadow(e) && !LIVE_IDS.contains(e.getUUID())) Tasks.later(1, e::discard);
    }

    public static MutableComponent describe(PlayerData.Shadow sh) {
        return Msg.t(sh.name, ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }
}
