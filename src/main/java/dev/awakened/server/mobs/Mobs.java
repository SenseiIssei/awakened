package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Spawnt und fuehrt eigene Mobs. Kennung ueber Entity-Tags (fs_id:..,
 * fs_rank:..), damit sie nach einem Neustart wieder Faehigkeiten bekommen.
 */
public final class Mobs {
    private Mobs() {}

    public static final Map<String, MobSpec> SPECS = new HashMap<>();
    private static final Map<UUID, Tracked> LIVE = new HashMap<>();

    /** Schaden an eigenen Mobs anpassen (Stufen, Rollen, Vorteile der Gruppe). */
    public interface Filter { float on(Tracked t, float damage); }
    public static final List<Filter> DAMAGE = new ArrayList<>();

    public static MobSpec register(MobSpec s) {
        SPECS.put(s.id, s);
        return s;
    }

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob m && !LIVE.containsKey(m.getUUID())) {
                String id = tagValue(m, "fs_id:");
                if (id != null && SPECS.containsKey(id)) {
                    track(m, SPECS.get(id), Rank.parse(tagValue(m, "fs_rank:"), Rank.F));
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            Tracked t = LIVE.remove(e.getUUID());
            if (t != null && t.bar != null) t.bar.removeAllPlayers();
        });
        // Gegner verletzen einander nicht (Pfeile, Explosionen, Reisszaehne).
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            Entity by = src.getEntity();
            return by == null || by == e || !(by instanceof net.minecraft.world.entity.LivingEntity) || !Foes.foe(by) || Foes.mayAttack(by, e);
        });
        // Schild (Faehigkeit minionShield): kein Schaden, solange aktiv.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            Tracked t = LIVE.get(e.getUUID());
            return t == null || !Boolean.TRUE.equals(t.mem.get("shield")) && !Boolean.TRUE.equals(t.mem.get("ward"));
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            Tracked t = LIVE.remove(e.getUUID());
            if (t != null && t.bar != null) t.bar.removeAllPlayers();
            if (t != null) Tiers.died(t);
        });
        Tasks.everyTick(s -> tick());
        Tiers.init();
        Roles.init();
    }

    public static Tracked get(Entity e) { return e == null ? null : LIVE.get(e.getUUID()); }
    public static boolean isCustom(Entity e) { return e != null && e.entityTags().stream().anyMatch(t -> t.startsWith("fs_id:")); }
    public static Iterable<Tracked> all() { return LIVE.values(); }

    private static final double[] ONE = {1, 1};
    /** Leben des Referenzbosses vor Rang und Spielerzahl. */
    private static final double BOSS_HP = 220;
    private static Map<String, double[]> norm;

    /**
     * Ausgleich zwischen den Reichen: die normalen Gegner jedes Reichs haben im
     * Mittel gleich viel Leben und Schaden, damit allein der Rang entscheidet,
     * wie schwer ein Gate ist. Innerhalb eines Reichs bleiben die Unterschiede.
     */
    public static double[] norm(String id) {
        if (norm == null) {
            Map<String, double[]> m = new HashMap<>();
            List<double[]> avg = new java.util.ArrayList<>();
            List<dev.awakened.server.dungeon.Theme> ths = new java.util.ArrayList<>();
            for (var t : dev.awakened.server.dungeon.Theme.values()) {
                double h = 0, d = 0; int n = 0;
                for (String s : t.mobs) { MobSpec sp = SPECS.get(s); if (sp == null) continue; h += sp.health; d += sp.damage; n++; }
                if (n == 0) continue;
                avg.add(new double[]{h / n, d / n});
                ths.add(t);
            }
            double[] hs = avg.stream().mapToDouble(x -> x[0]).sorted().toArray(), ds = avg.stream().mapToDouble(x -> x[1]).sorted().toArray();
            double rh = hs.length == 0 ? 1 : hs[hs.length / 2], rd = ds.length == 0 ? 1 : ds[ds.length / 2];
            for (int k = 0; k < ths.size(); k++) {
                var t = ths.get(k);
                double[] v = {Math.max(0.4, Math.min(2.5, rh / avg.get(k)[0])), Math.max(0.4, Math.min(2.5, rd / Math.max(0.1, avg.get(k)[1])))};
                for (String s : t.mobs) m.put(s, v);
                for (String s : t.elites) m.put(s, v);
                // Bosse: alle gleich stark wie ein Referenzboss, der Rang macht den Unterschied.
                MobSpec bs = SPECS.get(t.boss);
                double bh = bs == null ? 1 : Math.max(0.1, Math.min(4, BOSS_HP / bs.health));
                double[] bv = {bh, v[1]};
                m.put(t.boss, bv);
                int u = t.boss.indexOf('_');
                if (u > 2) { String pre = t.boss.substring(0, u + 1); for (var e : SPECS.entrySet()) if (e.getKey().startsWith(pre)) m.putIfAbsent(e.getKey(), e.getValue().boss ? bv : v); }
            }
            norm = m;
        }
        return norm.getOrDefault(id, ONE);
    }

    private static double pick(double[] f, Rank r) { return f == null || f.length <= r.ordinal() ? 1 : f[r.ordinal()]; }

    private static double bossFactor(Rank r) {
        double[] f = dev.awakened.server.core.Cfg.I.gates.bossHealth;
        return f == null || f.length <= r.ordinal() ? 1 : f[r.ordinal()];
    }

    private static double factor(Rank r) {
        double[] f = dev.awakened.server.core.Cfg.I.gates.rankFactor;
        return f == null || f.length <= r.ordinal() ? 1 : f[r.ordinal()];
    }

    /** Spawnt einen eigenen Mob. `mult` skaliert Leben und Schaden zusaetzlich (z. B. Spielerzahl). */
    public static Mob spawn(ServerLevel level, double x, double y, double z, String specId, Rank rank, double mult) {
        return spawn(level, x, y, z, specId, rank, mult, 1);
    }

    /** Wie oben, mit einem Zusatzfaktor nur fuer die Leben (Gruppengroesse, siehe dungeon/Difficulty). */
    public static Mob spawn(ServerLevel level, double x, double y, double z, String specId, Rank rank, double mult, double hpOnly) {
        MobSpec spec = SPECS.get(specId);
        if (spec == null) { Awakened.LOG.warn("Unbekannter Mob {}", specId); return null; }
        Mob m = spec.type.create(level, EntitySpawnReason.EVENT);
        if (m == null) return null;
        m.snapTo(x, y, z, level.getRandom().nextFloat() * 360f, 0f);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), EntitySpawnReason.EVENT, null);
        if (m instanceof net.minecraft.world.entity.monster.zombie.Zombie zb) zb.setBaby(false);
        if (m.isPassenger()) m.stopRiding();
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || s == EquipmentSlot.MAINHAND || s == EquipmentSlot.OFFHAND) {
                m.setItemSlot(s, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
        int r = rank.ordinal();
        double p = rank.power * mult;
        double hpf = level.dimension() == dev.awakened.server.core.Instances.DUNGEON ? factor(rank) : 1;
        var gates = dev.awakened.server.core.Cfg.I.gates;
        // In Dungeons darf man beliebig schnell zuschlagen, dafuer halten die Gegner mehr aus.
        double[] nm = norm(spec.id);
        if (level.dimension() == dev.awakened.server.core.Instances.DUNGEON) {
            if (spec.boss) hpf *= bossFactor(rank);
            else if (spec.elite) hpf *= pick(dev.awakened.server.core.Cfg.I.gates.eliteHealth, rank);
        }
        double hp = spec.health * nm[0] * p * Math.max(0.1, hpOnly) * hpf * (gates.spamAttacks && level.dimension() == dev.awakened.server.core.Instances.DUNGEON ? gates.spamHealth : 1);
        set(m, Attributes.MAX_HEALTH, Math.min(1024, hp));
        // Vanilla deckelt bei 1024 Leben: der Rest wird als Schadensminderung gerechnet.
        if (hp > 1024) m.addTag("fs_tough:" + Math.round(hp / 1024 * 100));
        set(m, Attributes.ATTACK_DAMAGE, spec.damage * nm[1] * (0.6 + 0.4 * p));
        set(m, Attributes.MOVEMENT_SPEED, spec.speed * (1 + Math.min(0.35, r * 0.04)));
        set(m, Attributes.SCALE, spec.scale);
        set(m, Attributes.ARMOR, spec.armor + r * 1.5);
        set(m, Attributes.KNOCKBACK_RESISTANCE, Math.min(1, spec.knockbackRes + r * 0.04));
        set(m, Attributes.FOLLOW_RANGE, spec.follow);
        set(m, Attributes.STEP_HEIGHT, Math.max(0.6, spec.scale * 0.6));
        m.setHealth(m.getMaxHealth());
        spec.gear.accept(m, r);
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0f);
        if (!dev.awakened.server.core.Cfg.I.gates.mobGearStats) bare(m);
        Component name = Component.empty()
                .append(Msg.rank(rank)).append(Component.literal(" "))
                .append(Msg.t(spec.name, spec.boss ? ChatFormatting.DARK_RED : spec.elite ? ChatFormatting.GOLD : ChatFormatting.RED));
        m.setCustomName(name);
        m.setCustomNameVisible(spec.boss || spec.elite);
        m.setPersistenceRequired();
        m.addTag("fs_mob");
        m.addTag("fs_id:" + spec.id);
        m.addTag("fs_rank:" + rank.name());
        spec.after.accept(m, r);
        level.addFreshEntity(m);
        track(m, spec, rank);
        return m;
    }

    /**
     * Ausruestung eigener Gegner ist nur Optik: Waffen und Ruestung bringen keine Vanilla-Werte mit.
     * Sonst schlug ein Henker mit Netherit-Axt (+9) weit ueber seinen Wert, und jede Faehigkeit
     * (Hits.atk) rechnet ein Vielfaches davon. Leben, Schaden und Ruestung kommen allein aus der Spec.
     * Muss vor dem ersten Takt passieren, dann uebernimmt der Server die leeren Werte.
     */
    static void bare(Mob m) {
        for (EquipmentSlot s : EquipmentSlot.values()) {
            var st = m.getItemBySlot(s);
            if (!st.isEmpty()) st.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        }
    }

    private static void set(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        AttributeInstance i = m.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** Schaden an Mobs mit mehr Leben, als Vanilla erlaubt. */
    public static float tough(net.minecraft.world.entity.LivingEntity e, float damage) {
        Tracked t = LIVE.get(e.getUUID());
        if (t == null || damage > 1e6f) return damage;
        for (Filter f : DAMAGE) damage = f.on(t, damage);
        return t.tough <= 1 ? damage : (float) (damage / t.tough);
    }

    private static Tracked track(Mob m, MobSpec spec, Rank rank) {
        // Silberfischchen (Ameisen, Hundertfuesser) duerfen sich nicht in Steinen verstecken: sie verschwinden dabei.
        if (m instanceof net.minecraft.world.entity.monster.Silverfish) {
            ((dev.awakened.server.mixin.MobAccess) m).fs$goals().removeAllGoals(g -> {
                String n = g.getClass().getSimpleName();
                return n.contains("MergeWithStone") || n.contains("WakeUpFriends");
            });
        }
        Tracked t = new Tracked(m, spec, rank, new ArrayList<>(spec.abilities.apply(rank.ordinal())));
        String tv = tagValue(m, "fs_tough:");
        if (tv != null) try { t.tough = Integer.parseInt(tv) / 100.0; } catch (NumberFormatException ignored) {}
        if (spec.boss) {
            t.bar = new ServerBossEvent(UUID.randomUUID(), m.getDisplayName(), color(spec.barColor), BossEvent.BossBarOverlay.NOTCHED_10);
            t.bar.setDarkenScreen(rank.ordinal() >= Rank.S.ordinal());
        }
        LIVE.put(m.getUUID(), t);
        return t;
    }

    private static BossEvent.BossBarColor color(String c) {
        try { return BossEvent.BossBarColor.valueOf(c); } catch (Exception e) { return BossEvent.BossBarColor.RED; }
    }

    private static void tick() {
        // Kopie: Faehigkeiten beschwoeren oder entfernen Mobs, das aendert LIVE waehrend des Durchlaufs.
        for (Tracked t : new ArrayList<>(LIVE.values())) {
            if (LIVE.get(t.mob.getUUID()) != t) continue;
            if (!t.mob.isAlive() || t.mob.isRemoved()) {
                if (t.bar != null) t.bar.removeAllPlayers();
                LIVE.remove(t.mob.getUUID());
                continue;
            }
            t.age++;
            boolean quiet = dev.awakened.server.core.Vanilla.night(t.mob);
            if (quiet) dev.awakened.server.core.Vanilla.push();
            if (t.bar != null && t.age % 10 == 0) updateBar(t);
            if (t.spec.phases > 1) {
                int want = 1 + (int) Math.floor((1 - t.hpFrac()) * t.spec.phases);
                want = Math.min(t.spec.phases, want);
                if (want > t.phase) {
                    t.phase = want;
                    for (Ability a : t.abilities) a.phase(t, want);
                    Effects.phaseBurst(t);
                }
            }
            for (Ability a : t.abilities) {
                try { a.tick(t); } catch (Exception e) {
                    Awakened.LOG.error("Faehigkeit von " + t.spec.id, e);
                }
            }
            Tiers.tick(t);
            Roles.tick(t);
            if (t.age % 10 == 0) dive(t);
            if (quiet) dev.awakened.server.core.Vanilla.pop();
        }
        Roles.groups();
    }

    /**
     * Fliegende Gegner in Gates kommen regelmaessig in Schlagweite: sie
     * schweben hoechstens gut zwei Bloecke ueber ihrem Ziel und tauchen sonst ab.
     */
    private static void dive(Tracked t) {
        Mob m = t.mob;
        if (t.spec.boss || !m.isNoGravity() && !(m instanceof net.minecraft.world.entity.monster.Blaze) && !(m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation) && !(m instanceof net.minecraft.world.entity.monster.Vex)) return;
        if (m.level().dimension() != dev.awakened.server.core.Instances.DUNGEON) return;
        net.minecraft.world.entity.LivingEntity tg = m.getTarget();
        if (tg == null || m.distanceToSqr(tg) > 14 * 14) return;
        double over = m.getY() - tg.getY();
        if (over > 2.3) {
            var v = m.getDeltaMovement();
            m.setDeltaMovement(v.x * 0.5, -Math.min(0.5, 0.15 + (over - 2.3) * 0.12), v.z * 0.5);
            m.needsSync = true;
        }
    }

    private static void updateBar(Tracked t) {
        t.bar.setProgress(Math.max(0f, Math.min(1f, t.hpFrac())));
        ServerLevel lvl = t.level();
        List<ServerPlayer> near = lvl.getPlayers(p -> p.distanceToSqr(t.mob) < 64 * 64 && !dev.awakened.server.core.Vanilla.spared(t.mob, p));
        for (ServerPlayer p : new ArrayList<>(t.bar.getPlayers())) if (!near.contains(p)) t.bar.removePlayer(p);
        for (ServerPlayer p : near) t.bar.addPlayer(p);
    }

    public static String tagValue(Entity e, String prefix) {
        for (String s : e.entityTags()) if (s.startsWith(prefix)) return s.substring(prefix.length());
        return null;
    }

    /** Besitzer-UUID eines Schattens/Dieners oder null. */
    public static String ownerTag(Entity e) { return tagValue(e, "fs_owner:"); }
}
