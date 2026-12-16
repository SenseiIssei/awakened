package dev.awakened.server.dungeon;

import com.mojang.math.Transformation;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Mat;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tiers;
import dev.awakened.server.mobs.Tracked;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Haertere Regeln eines Laufs: Zeitflur, Raetsel vor dem Boss, Todesportale,
 * Captains mit Vorteilen fuer die Gruppe, Schadensanteile am Boss, Schaedel.
 */
final class Harder {
    /** Vorteile, die besiegte Captains der Gruppe geben. */
    enum Boon {
        SCHADEN("Schaden", "⚔", "+8 %", ChatFormatting.RED), LEBEN("Leben", "❤", "+12 %", ChatFormatting.GREEN),
        TEMPO("Tempo", "»", "+5 %", ChatFormatting.AQUA), BEUTE("Beute", "◆", "+1", ChatFormatting.LIGHT_PURPLE);
        final String title, icon, text;
        final ChatFormatting color;
        Boon(String title, String icon, String text, ChatFormatting color) { this.title = title; this.icon = icon; this.text = text; this.color = color; }
    }

    static final int MAX_BOONS = 5;
    private static final int[] KILLS = {14, 38, 75};
    private static final Identifier HP = id("captain_hp"), SPD = id("captain_speed");

    private static Identifier id(String s) { return Identifier.fromNamespaceAndPath(Awakened.ID, s); }

    final Instance in;
    final ServerLevel l;
    final RandomSource r;
    /** Zeitflur am Eingang oder null. */
    final Corridor corridor;
    /** Raetsel vor dem Boss oder null. */
    final Riddle riddle;
    final Map<Boon, Integer> boons = new HashMap<>();
    final Map<UUID, Double> damage = new HashMap<>();
    private final Map<UUID, Float> health = new HashMap<>();
    final List<Portal> portals = new ArrayList<>();
    final List<Banner> banners = new ArrayList<>();
    private long nextPortal;
    int kills, raised;

    Harder(Instance in) {
        this.in = in;
        this.l = in.level();
        this.r = RandomSource.create(in.seed ^ 0x4a11L);
        corridor = Corridor.wanted(in, r) ? new Corridor(in, r) : null;
        riddle = in.gate.tutorial ? Riddle.create(in, r, 0) : Cfg.I.gates.riddles ? Riddle.create(in, r) : null;
    }

    /** Bauauftraege (Flur, Raetselraum). */
    void plan(Deque<Runnable> jobs) {
        if (corridor != null) corridor.plan(jobs);
        if (riddle != null) riddle.plan(jobs);
    }

    // ── Anmeldung ───────────────────────────────────────────────────────

    static void init() {
        Trader.init();
        BossPhases.init();
        Mobs.DAMAGE.add((t, d) -> {
            Harder h = of(t.mob);
            int n = h == null ? 0 : h.boons.getOrDefault(Boon.SCHADEN, 0);
            return n == 0 ? d : d * (1 + 0.08f * n);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (taken <= 0 || !boss(e)) return;
            Harder h = of(e);
            if (h == null) return;
            h.health.put(e.getUUID(), e.getHealth());
            h.credit(Hooks.killer(src), e, taken);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            try { death(e, src); } catch (Exception x) { Awakened.LOG.error("[Dungeon] Tod eines Gegners", x); }
        });
        UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
            if (!(p instanceof ServerPlayer sp) || sp.isSpectator() || level.dimension() != Instances.DUNGEON) return InteractionResult.PASS;
            Instance i = Dungeons.of(sp);
            if (i == null || i.harder.riddle == null || i.closed) return InteractionResult.PASS;
            if (!i.harder.riddle.touches(hit.getBlockPos())) return InteractionResult.PASS;
            if (hand == InteractionHand.MAIN_HAND) i.harder.riddle.click(sp, hit.getBlockPos());
            sp.inventoryMenu.sendAllDataToRemote();
            return InteractionResult.SUCCESS;
        });
        Hooks.INSTANCE_LEFT.add(Harder::strip);
        Tasks.everyTick(s -> {
            BossPhases.tick();
            if (Tasks.tick % 20 == 0) for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p.level().dimension() != Instances.DUNGEON) strip(p);
        });
    }

    /** Lauf, zu dem dieser Gegner gehoert. */
    static Harder of(Entity e) {
        if (e.level().dimension() != Instances.DUNGEON) return null;
        String v = Mobs.tagValue(e, "fs_inst:");
        if (v == null) return null;
        for (Instance i : Dungeons.all()) if (!i.closed && String.valueOf(i.gate.id).equals(v)) return i.harder;
        return null;
    }

    /** Echter Boss (kein Zwischenboss). */
    static boolean boss(Entity e) {
        Tracked t = Mobs.get(e);
        if (t != null ? !t.spec.boss : !(e instanceof Mob) || !bossSpec(e)) return false;
        var tags = e.entityTags();
        return !tags.contains("fs_midboss") && Mobs.tagValue(e, "fs_minion:") == null && Mobs.tagValue(e, "fs_inst:") != null && Mobs.ownerTag(e) == null;
    }

    private static boolean bossSpec(Entity e) {
        String id = Mobs.tagValue(e, "fs_id:");
        var s = id == null ? null : Mobs.SPECS.get(id);
        return s != null && s.boss;
    }

    // ── Schaden am Boss und Schaedel ────────────────────────────────────

    private void credit(ServerPlayer p, LivingEntity boss, double amount) {
        if (p == null || in.cleared) return;
        Tracked t = Mobs.get(boss);
        double tough = t != null ? t.tough : toughTag(boss);
        damage.merge(p.getUUID(), amount * tough, Double::sum);
    }

    private static double toughTag(Entity e) {
        String v = Mobs.tagValue(e, "fs_tough:");
        try { return v == null ? 1 : Integer.parseInt(v) / 100.0; } catch (NumberFormatException x) { return 1; }
    }

    private static void death(LivingEntity e, net.minecraft.world.damagesource.DamageSource src) {
        if (!(e instanceof Mob m) || m.level().dimension() != Instances.DUNGEON) return;
        Harder h = of(m);
        if (h == null || Mobs.ownerTag(m) != null) return;
        var tags = m.entityTags();
        String id = Mobs.tagValue(m, "fs_id:");
        var spec = id == null ? null : Mobs.SPECS.get(id);
        if (spec == null || id.contains("_x_") || tags.contains("fs_split") || Mobs.tagValue(m, "fs_minion:") != null) return;
        int o = h.in.rank.ordinal(), tier = Tiers.level(m);
        boolean mid = tags.contains("fs_midboss"), captain = tags.contains("fs_captain"), boss = spec.boss && !mid;
        if (boss) {
            ServerPlayer k = Hooks.killer(src);
            if (k == null && m.getLastHurtByPlayer() instanceof ServerPlayer sp) k = sp;
            // Der letzte Schlag zaehlt nur, was noch da war.
            Float left = h.health.remove(m.getUUID());
            h.credit(k, m, left != null ? left : m.getMaxHealth());
        }
        int n = boss ? 8 + o : captain ? 5 + o / 2 : spec.boss ? 4 + o / 2 : spec.elite || tier > 0 ? 1 + tier / 2 : 0;
        if (n > 0) for (ServerPlayer p : h.inside()) if (boss || p.distanceToSqr(m) < 64 * 64) skulls(p, n);
        if (captain) h.fallen(m);
        else if (!spec.boss) { h.kills++; h.raise(m); }
    }

    /** Schaedel gutschreiben. */
    static void skulls(ServerPlayer p, int n) {
        Store.get(p).skulls += n;
        if (n >= 3) Msg.actionbar(p, Msg.t("☠ +" + n + " Schädel", ChatFormatting.WHITE, ChatFormatting.BOLD));
        Msg.privateSound(p, SoundEvents.SKELETON_HURT, 0.35f, 1.5f);
    }

    List<ServerPlayer> inside() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : in.players) {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == l) out.add(p);
        }
        return out;
    }

    /** Reihenfolge nach Schaden am Boss. */
    List<Map.Entry<UUID, Double>> ranking() {
        List<Map.Entry<UUID, Double>> out = new ArrayList<>(damage.entrySet());
        out.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return out;
    }

    private static MutableComponent share(int place, String name, long pct) {
        ChatFormatting c = place == 1 ? ChatFormatting.GOLD : place == 2 ? ChatFormatting.WHITE : place == 3 ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
        return Msg.t(place + ". ", c, ChatFormatting.BOLD).append(Msg.t(name, c)).append(Msg.t("  " + pct + " %", ChatFormatting.GRAY));
    }

    /** Nach dem Sieg: Anteile zeigen, Schaedel fuer die ersten drei. */
    void cleared() {
        for (Banner b : banners) b.remove();
        banners.clear();
        for (Portal p : portals) p.remove();
        portals.clear();
        List<Map.Entry<UUID, Double>> list = ranking();
        double sum = 0;
        for (var e : list) sum += e.getValue();
        if (list.isEmpty() || sum <= 0) return;
        List<Component> lines = new ArrayList<>();
        int k = 0;
        for (var e : list) {
            if (++k > 5) break;
            ServerPlayer q = l.getServer().getPlayerList().getPlayer(e.getKey());
            lines.add(share(k, q == null ? "?" : q.getGameProfile().name(), Math.round(100 * e.getValue() / sum)));
        }
        double total = sum;
        for (ServerPlayer p : inside()) {
            Msg.sys(p, Msg.t("Schaden am Boss", ChatFormatting.GOLD, ChatFormatting.BOLD));
            for (Component c : lines) p.sendSystemMessage(c);
            int place = place(p.getUUID());
            if (place < 1) continue;
            long pct = Math.round(100 * damage.get(p.getUUID()) / total);
            if (place <= 3) skulls(p, 8 - 2 * place);
            Tasks.later(90, () -> {
                if (!p.hasDisconnected() && p.level() == l) Msg.title(p, Msg.t(place + ". Platz", place == 1 ? ChatFormatting.GOLD : ChatFormatting.YELLOW, ChatFormatting.BOLD), Msg.t(pct + " % vom Bossschaden", ChatFormatting.GRAY), 8, 45, 12);
            });
        }
    }

    /** Platz eines Spielers nach Schaden (0 = keiner). */
    int place(UUID id) {
        int k = 0;
        for (var e : ranking()) { k++; if (e.getKey().equals(id)) return k; }
        return 0;
    }

    /** Zusaetzliche Beute am Ende: Platz 1 bis 3 und Vorteil Beute. */
    List<ItemStack> bonus(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        int place = place(p.getUUID()), o = in.rank.ordinal();
        if (place >= 1 && place <= 3) {
            out.add(Mat.SCHMIEDESTAUB.stack(2 + (3 - place) * 2 + o / 2));
            out.addAll(Hooks.rollGear.roll(in.rank, in.theme.name(), 1.6 - 0.2 * place, r, true));
            if (place == 1 && r.nextFloat() < 0.25f + 0.04f * o) { ItemStack b = Hooks.randomBook.apply(Math.min(5, o / 2), r); if (b != null) out.add(b); }
        }
        for (int i = 0; i < boons.getOrDefault(Boon.BEUTE, 0); i++) out.addAll(Hooks.rollGear.roll(in.rank, in.theme.name(), 1.2, r, true));
        out.removeIf(s -> s == null || s.isEmpty());
        return out;
    }

    // ── Takt ────────────────────────────────────────────────────────────

    /** Laeuft der Flur noch (dann ruht der eigentliche Dungeon)? */
    boolean waiting() { return corridor != null && !corridor.done && !corridor.over(); }

    boolean inCorridor(ServerPlayer p) { return corridor != null && corridor.holds(p); }

    void tick(List<ServerPlayer> inside) {
        if (corridor != null) corridor.tick(inside);
        if (in.cleared) return;
        if (riddle != null) riddle.tick(inside);
        if (in.gate.tutorial) return;
        for (Banner b : new ArrayList<>(banners)) if (b.tick(inside)) banners.remove(b);
        portals(inside);
        if (Tasks.tick % 20 == 0) for (ServerPlayer p : inside) strengthen(p);
    }

    void close() {
        if (corridor != null) corridor.close();
        for (ServerPlayer p : inside()) strip(p);
    }

    /** Zeile fuer die Anzeige rechts oder null. */
    Component line() {
        if (boons.isEmpty()) return null;
        MutableComponent c = Msg.t("Captains: ", ChatFormatting.GRAY);
        for (Boon b : Boon.values()) if (boons.containsKey(b)) c.append(Msg.t(b.icon + boons.get(b) + " ", b.color));
        return c;
    }

    /** Zeile zum Flur oder Raetsel oder null. */
    String extra(ServerPlayer p) {
        if (inCorridor(p)) return "Flur " + corridor.clock();
        if (riddle != null && !riddle.solved && riddle.near(p)) return "Siegel: " + riddle.title();
        return null;
    }

    // ── Captains ────────────────────────────────────────────────────────

    int captains() { return Math.min(KILLS.length, 1 + (in.rank.ordinal() >= 3 ? 1 : 0) + (in.rank.ordinal() >= 6 ? 1 : 0)); }

    /** Genug Gegner besiegt: ein Banner erscheint, wo der letzte fiel. */
    private void raise(Mob m) {
        if (!Cfg.I.gates.captains || in.gate.tutorial || in.cleared || raised >= captains() || kills < KILLS[raised] * (in.style == Style.EXPEDITION ? 2 : 1)) return;
        Vec3 at = ground(m.position());
        if (at == null || near(at) == null) return;
        raised++;
        banners.add(new Banner(at));
    }

    private ServerPlayer near(Vec3 at) {
        for (ServerPlayer p : inside()) if (p.position().distanceToSqr(at) < 60 * 60) return p;
        return null;
    }

    /** Fester Boden mit Platz an dieser Stelle (nie ueber einer Sprunggrube) oder null. */
    Vec3 ground(Vec3 at) {
        double y = Hits.floor(l, at.x, at.y, at.z);
        BlockPos b = BlockPos.containing(at.x, y - 0.1, at.z);
        BlockState s = l.getBlockState(b);
        if (Math.abs(y - at.y) > 2.5 || s.isAir() || !s.isFaceSturdy(l, b, Direction.UP)) return null;
        if (!l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty() || !l.getBlockState(b.above(2)).getCollisionShape(l, b.above(2)).isEmpty()) return null;
        return new Vec3(at.x, y, at.z);
    }

    /** Aufruf eines Captains: wer am Banner schleicht, ruft ihn. */
    final class Banner {
        final Vec3 at;
        int progress;
        private final List<Entity> show = new ArrayList<>();

        Banner(Vec3 at) {
            this.at = at;
            Display.ItemDisplay d = EntityTypes.ITEM_DISPLAY.create(l, EntitySpawnReason.EVENT);
            if (d != null) {
                d.setItemStack(new ItemStack(Items.BANNER.pick(DyeColor.BLACK)));
                d.setPos(at.x, at.y + 1, at.z);
                d.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
                d.setBrightnessOverride(new Brightness(15, 15));
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.6f, 1.6f, 1.6f), new Quaternionf()));
                d.setGlowingTag(true);
                d.setGlowColorOverride(0xB01020);
                d.addTag("fs_deko");
                l.addFreshEntity(d);
                show.add(d);
            }
            show.add(text(l, at.add(0, 2.4, 0), Msg.t("CAPTAIN", ChatFormatting.DARK_RED, ChatFormatting.BOLD).append(Msg.t("\n", ChatFormatting.GRAY)).append(Msg.t("Schleichen ruft ihn", ChatFormatting.GRAY))));
            Effects.burst(l, at.add(0, 1, 0), ParticleTypes.SOUL, 30, 0.6, 0.05);
            l.playSound(null, BlockPos.containing(at), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.5f, 0.5f);
            for (ServerPlayer p : inside()) Msg.actionbar(p, Msg.t("Ein Captain nimmt Herausforderungen an.", ChatFormatting.DARK_RED));
        }

        void remove() { for (Entity e : show) if (e != null) e.discard(); show.clear(); }

        /** true, wenn es das Banner nicht mehr gibt. */
        boolean tick(List<ServerPlayer> inside) {
            if (Tasks.tick % 20 == 0 && l.isLoaded(BlockPos.containing(at)) && l.getBlockState(BlockPos.containing(at.x, at.y - 0.1, at.z)).isAir()) { remove(); return true; }
            if (Tasks.tick % 10 == 0) Effects.ring(l, at, 2.2, progress > 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMOKE, 16);
            boolean call = false;
            for (ServerPlayer p : inside) call |= p.isShiftKeyDown() && !p.isSpectator() && p.position().distanceToSqr(at) < 2.4 * 2.4;
            if (!call) { progress = 0; return false; }
            if (++progress % 10 == 0) l.playSound(null, BlockPos.containing(at), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.4f, 0.8f + progress * 0.01f);
            if (progress < 30) return false;
            remove();
            for (ServerPlayer p : inside) Msg.title(p, Msg.t("CAPTAIN", ChatFormatting.DARK_RED, ChatFormatting.BOLD), Component.empty(), 5, 30, 10);
            Tasks.later(30, () -> { if (!in.closed && !in.cleared) summon(at); });
            return true;
        }
    }

    Mob summon(Vec3 at) {
        String id = in.theme.elites.get(r.nextInt(in.theme.elites.size()));
        Mob m = in.mob(at.x, at.y, at.z, id, 1.2, true);
        if (m == null) return null;
        m.addTag("fs_inst:" + in.gate.id);
        m.addTag("fs_captain");
        int o = in.rank.ordinal();
        Tiers.Tier k = Tiers.Tier.values()[Math.min(5, 2 + o / 3)];
        Tiers.apply(Mobs.get(m), k, Tiers.pick(m, Math.min(4, k.powers + 1), r));
        AttributeInstance s = m.getAttribute(Attributes.SCALE);
        if (s != null) s.setBaseValue(s.getBaseValue() * 1.2);
        Effects.burst(l, at.add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
        l.playSound(null, BlockPos.containing(at), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.7f);
        ServerPlayer p = near(at);
        if (p != null) m.setTarget(p);
        return m;
    }

    private void fallen(Mob m) {
        int n = in.rank.ordinal() >= 4 ? 2 : 1;
        MutableComponent what = Component.empty();
        for (int i = 0; i < n; i++) {
            if (total() >= MAX_BOONS) break;
            Boon b = Boon.values()[r.nextInt(Boon.values().length)];
            boons.merge(b, 1, Integer::sum);
            what.append(Msg.t(b.icon + " ", b.color)).append(Msg.t(b.title, b.color)).append(Msg.t(" " + b.text + "  ", ChatFormatting.WHITE));
        }
        for (ServerPlayer p : inside()) {
            Msg.title(p, Msg.t("CAPTAIN BESIEGT", ChatFormatting.GOLD, ChatFormatting.BOLD), what, 6, 50, 12);
            Msg.privateSound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
            strengthen(p);
        }
        l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, m.getX(), m.getY() + 1, m.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
    }

    int total() { int n = 0; for (int v : boons.values()) n += v; return n; }

    private void strengthen(ServerPlayer p) {
        set(p.getAttribute(Attributes.MAX_HEALTH), HP, 0.12 * boons.getOrDefault(Boon.LEBEN, 0), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), SPD, 0.05 * boons.getOrDefault(Boon.TEMPO, 0), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void set(AttributeInstance a, Identifier id, double v, AttributeModifier.Operation op) {
        if (a == null) return;
        AttributeModifier m = a.getModifier(id);
        if (m != null && m.amount() == v || m == null && v == 0) return;
        a.removeModifier(id);
        if (v != 0) a.addTransientModifier(new AttributeModifier(id, v, op));
    }

    /** Vorteile enden mit dem Dungeon. */
    static void strip(ServerPlayer p) {
        AttributeInstance h = p.getAttribute(Attributes.MAX_HEALTH), s = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (h != null && h.hasModifier(HP)) { h.removeModifier(HP); if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth()); }
        if (s != null && s.hasModifier(SPD)) s.removeModifier(SPD);
    }

    // ── Todesportale ────────────────────────────────────────────────────

    /** Angekuendigtes Portal am Boden; wer offen darin steht, stirbt. Keine Bloecke aendern sich. */
    final class Portal {
        final Vec3 c;
        final double rad;
        final long open, end;
        private final List<Entity> show = new ArrayList<>();
        boolean opened;

        Portal(Vec3 c, double rad, int warn, int stay) {
            this.c = c;
            this.rad = rad;
            this.open = Tasks.tick + warn;
            this.end = open + stay;
            for (int i = 0; i < 2; i++) slab(Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState(), (float) (rad * 1.75), 0.06f, (float) (i * Math.PI / 4));
            l.playSound(null, BlockPos.containing(c), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1f, 0.5f);
        }

        private void slab(BlockState s, float size, float h, float yaw) {
            Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
            if (d == null) return;
            Quaternionf q = new Quaternionf().rotateY(yaw);
            Vector3f off = q.transform(new Vector3f(-size / 2, 0.01f, -size / 2));
            d.setBlockState(s);
            d.setTransformation(new Transformation(off, q, new Vector3f(size, h, size), new Quaternionf()));
            d.setPos(c.x, c.y, c.z);
            d.addTag("fs_deko");
            l.addFreshEntity(d);
            show.add(d);
        }

        void remove() { for (Entity e : show) e.discard(); show.clear(); }

        private void tear() {
            opened = true;
            Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(l, EntitySpawnReason.EVENT);
            if (d != null) {
                float s = (float) (rad * 1.8);
                d.setBlockState(Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X));
                d.setTransformation(new Transformation(new Vector3f(-s / 2, 0.25f, -s / 2), new Quaternionf().rotateX((float) (Math.PI / 2)), new Vector3f(s, s, 0.2f), new Quaternionf()));
                d.setBrightnessOverride(new Brightness(15, 15));
                d.setPos(c.x, c.y, c.z);
                d.addTag("fs_deko");
                l.addFreshEntity(d);
                show.add(d);
            }
            l.playSound(null, BlockPos.containing(c), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.7f, 1.5f);
        }

        /** true, wenn es zu ist. */
        boolean tick(List<ServerPlayer> inside) {
            if (Tasks.tick >= end) { remove(); Effects.burst(l, c.add(0, 0.3, 0), ParticleTypes.POOF, 10, 0.5, 0.02); return true; }
            if (Tasks.tick < open) {
                if (Tasks.tick % 4 == 0) Effects.ring(l, c, rad, Tasks.tick % 8 == 0 ? Effects.dust(0xB040FF, 1.5f) : ParticleTypes.SQUID_INK, 18);
                return false;
            }
            if (!opened) tear();
            if (Tasks.tick % 3 == 0) {
                Effects.ring(l, c, rad, ParticleTypes.PORTAL, 14);
                Effects.burst(l, c.add(0, 0.3, 0), ParticleTypes.REVERSE_PORTAL, 6, rad * 0.4, 0.03);
            }
            for (ServerPlayer p : inside) {
                if (!mortal(p)) continue;
                double dx = p.getX() - c.x, dz = p.getZ() - c.z;
                if (dx * dx + dz * dz > (rad - 0.1) * (rad - 0.1) || Math.abs(p.getY() - c.y) > 0.8) continue;
                Msg.actionbar(p, Msg.t("Das Portal hat dich verschlungen.", ChatFormatting.DARK_PURPLE));
                p.hurtServer(l, l.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            }
            return false;
        }
    }

    static boolean mortal(ServerPlayer p) { return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isPermanentlyInvulnerable(); }

    private void portals(List<ServerPlayer> inside) {
        for (Portal p : new ArrayList<>(portals)) if (p.tick(inside)) portals.remove(p);
        if (!Cfg.I.gates.deathPortals || Tasks.tick < nextPortal || Tasks.tick % 5 != 0) return;
        Tracked foe = null;
        for (Tracked t : Mobs.all()) {
            if (!t.mob.isAlive() || t.mob.level() != l || !(t.spec.boss || t.spec.elite) || foe != null && foe.spec.boss || t.mob.entityTags().contains("fs_hunter")) continue;
            if (!String.valueOf(in.gate.id).equals(Mobs.tagValue(t.mob, "fs_inst:"))) continue;
            if (t.spec.boss || arena(t)) foe = t;
        }
        if (foe == null) { nextPortal = Tasks.tick + 40; return; }
        int o = in.rank.ordinal();
        // Erst nach ein paar Sekunden Kampf
        if (foe.age < 160) { nextPortal = Tasks.tick + 20; return; }
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : inside) if (p.distanceToSqr(foe.mob) < 28 * 28 && Math.abs(p.getY() - foe.mob.getY()) < 8 && !p.isSpectator()) near.add(p);
        if (near.isEmpty()) return;
        nextPortal = Tasks.tick + (foe.spec.boss ? 210 : 300) - 10L * o + (o == 0 ? 80 : 0);
        int n = 1 + (foe.spec.boss ? o / 3 : o / 5);
        for (int i = 0; i < n; i++) open(near.get(r.nextInt(near.size())));
    }

    /** Elitekampf: Eliteraum, in Sonder-Dungeons jeder Elitegegner. */
    private boolean arena(Tracked t) {
        if (in.special != null) return true;
        Room x = in.roomAt(t.mob.getX(), t.mob.getY(), t.mob.getZ());
        return x != null && x.type == Room.Type.ELITE && x.entered && !x.cleared;
    }

    /** Ein Portal nahe diesem Spieler, falls dort fester Boden ist. */
    Portal open(ServerPlayer p) {
        int o = in.rank.ordinal();
        VoidFloor pit = in.pitFor(p, in.roomAt(p.getX(), p.getY(), p.getZ()));
        for (int k = 0; k < 8; k++) {
            double a = r.nextDouble() * Math.PI * 2, d = 0.5 + r.nextDouble() * 5;
            Vec3 at = ground(p.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            if (at == null || pit != null && pit.over(at.x, at.z) && in.special == null) continue;
            boolean free = true;
            for (Portal q : portals) free &= q.c.distanceToSqr(at) > 9;
            if (!free) continue;
            Portal n = new Portal(at, 1.3 + o * 0.05, 50 - 2 * o, 80 + 10 * o);
            portals.add(n);
            return n;
        }
        return null;
    }

    // ── Werkzeuge ───────────────────────────────────────────────────────

    static Display.TextDisplay text(ServerLevel l, Vec3 pos, Component c) {
        Display.TextDisplay t = EntityTypes.TEXT_DISPLAY.create(l, EntitySpawnReason.EVENT);
        if (t == null) return null;
        t.setText(c);
        t.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        t.setBackgroundColor(0x50000000);
        t.setBrightnessOverride(new Brightness(15, 15));
        t.setPos(pos.x, pos.y, pos.z);
        t.addTag("fs_deko");
        l.addFreshEntity(t);
        return t;
    }
}
