package dev.awakened.server.buddy;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.math.Transformation;
import com.mojang.serialization.JsonOps;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.enchants.Combat;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.i18n.Lang;
import dev.awakened.server.mobs.Effects;
import dev.awakened.server.system.skills.Deko;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Eine gerufene Begleiterin: Traeger, Puppe, Zubehoer, Faehigkeiten. */
final class Live {
    final UUID owner;
    final Art art;
    final ServerLevel l;
    Host host;
    Look look;
    final List<Display> tails = new ArrayList<>();
    long nextA, nextB, nextC, rushUntil, age;
    boolean gone;

    Live(ServerPlayer p, Art art) {
        this.owner = p.getUUID();
        this.art = art;
        this.l = (ServerLevel) p.level();
    }

    // ---------------------------------------------------------------- Werte

    static int level(int xp) { return Math.min(50, 1 + (int) Math.sqrt(Math.max(0, xp) / 10.0)); }

    /** Grundschaden: waechst mit dem Gear Score des Besitzers und der Stufe der Begleiterin. */
    double power(ServerPlayer p) {
        int lvl = level(Begleiter.xp(p, art));
        return (4 + GearScore.of(p) / 40.0) * (1 + 0.02 * lvl);
    }

    // ---------------------------------------------------------------- Rufen und Entlassen

    boolean spawn(ServerPlayer p) {
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(-1.5));
        host = new Host(l);
        host.live = this;
        host.snapTo(at.x, p.getY(), at.z, p.getYRot(), 0);
        host.tame(p);
        host.setInvisible(true);
        // Ohne Effekt setzt Minecraft die Unsichtbarkeit beim ersten Effekt-Takt zurueck (Wolf waere sichtbar).
        host.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        host.setSilent(true);
        host.addTag(Begleiter.TAG);
        double pw = power(p);
        int lvl = level(Begleiter.xp(p, art));
        set(host, Attributes.MAX_HEALTH, Math.min(1024, (40 + GearScore.of(p) / 4.0) * (1 + 0.03 * lvl) * (art == Art.AKANE ? 1.3 : 1)));
        set(host, Attributes.ATTACK_DAMAGE, pw);
        set(host, Attributes.MOVEMENT_SPEED, 0.4);
        set(host, Attributes.ARMOR, 10 + lvl * 0.2);
        set(host, Attributes.FOLLOW_RANGE, 24);
        host.setHealth(host.getMaxHealth());
        if (!l.addFreshEntity(host)) { host = null; return false; }

        look = new Look(l, this);
        ResolvableProfile prof = skin(art);
        if (prof != null) look.setComponent(DataComponents.PROFILE, prof);
        if (art.head != null) look.setItemSlot(EquipmentSlot.HEAD, model(art.head));
        if (art.hand != null) look.setItemSlot(EquipmentSlot.MAINHAND, model(art.hand));
        look.setCustomName(Msg.t(art.name, ChatFormatting.LIGHT_PURPLE));
        look.setCustomNameVisible(true);
        look.setNoGravity(true);
        look.addTag(Begleiter.TAG);
        look.addTag("fs_deko");
        look.hideDescription();
        look.snapTo(at.x, p.getY(), at.z, p.getYRot(), 0);
        l.addFreshEntity(look);
        if (art == Art.KOHAKU) for (int i = 0; i < 3; i++) {
            Display d = Deko.item(p, l, look.position().add(0, 1, 0), model("fuchsschweif"), 0.9f, 20 * 60 * 60 * 6);
            if (d == null) continue;
            d.addTag(Begleiter.TAG);
            d.setTransformationInterpolationDuration(4);
            tails.add(d);
        }
        Effects.burst(l, at.add(0, 1, 0), Effects.dust(art.accent, 1.6f), 40, 0.6, 0.05);
        Effects.burst(l, at.add(0, 1, 0), ParticleTypes.END_ROD, 20, 0.5, 0.05);
        l.playSound(null, host.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
        long now = Tasks.tick;
        nextA = now + 40;
        nextB = now + 120;
        nextC = now + 300;
        return true;
    }

    void despawn() {
        gone = true;
        if (look != null) look.discard();
        if (host != null) { host.live = null; host.discard(); }
        Deko.remove(tails);
        tails.clear();
    }

    /** Im Kampf gefallen: Puppe verschwindet, nach einer Minute kommt sie zurueck (Begleiter.tick). */
    void down() {
        ServerPlayer p = l.getServer().getPlayerList().getPlayer(owner);
        if (look != null) Effects.burst(l, look.position().add(0, 1, 0), Effects.dust(art.accent, 1.4f), 30, 0.5, 0.05);
        if (p != null) Msg.sys(p, Msg.t(Lang.english(p) ? art.name + " is exhausted and returns in one minute." : art.name + " ist erschöpft und kommt in einer Minute zurück.", ChatFormatting.GRAY));
        Begleiter.rest(owner, Tasks.tick + 1200);
        host = null;
        despawn();
    }

    void swing() { if (look != null && !look.isRemoved()) look.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true); }

    private static void set(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        var i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    static ItemStack model(String name) {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Awakened.ID, "fx/begleiter/" + name));
        return s;
    }

    /** Skin aus dem Ressourcenpaket, schlankes Modell, feste Id (kein Nachschlagen bei Mojang). */
    static ResolvableProfile skin(Art art) {
        JsonObject o = new JsonObject();
        UUID id = UUID.nameUUIDFromBytes(("awakened:begleiter:" + art.id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        JsonArray ia = new JsonArray();
        long hi = id.getMostSignificantBits(), lo = id.getLeastSignificantBits();
        ia.add((int) (hi >> 32)); ia.add((int) hi); ia.add((int) (lo >> 32)); ia.add((int) lo);
        o.add("id", ia);
        o.addProperty("name", art.name);
        o.add("properties", new JsonArray());
        o.addProperty("texture", Awakened.ID + ":entity/begleiter/" + art.id);
        o.addProperty("model", "slim");
        return ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, o).resultOrPartial(e -> Awakened.LOG.warn("Begleiter-Skin {}: {}", art.id, e)).orElse(null);
    }

    // ---------------------------------------------------------------- Takt

    void tick(ServerPlayer p) {
        age++;
        if (host == null || look == null) return;
        // Weit weg (z. B. Drachenflug): zum Besitzer springen
        if (host.distanceToSqr(p) > 28 * 28 || host.getY() < l.getMinY()) {
            host.teleportTo(p.getX(), p.getY(), p.getZ());
            host.getNavigation().stop();
        }
        look.setPos(host.getX(), host.getY(), host.getZ());
        look.setYRot(host.getYRot());
        look.setYHeadRot(host.getYHeadRot());
        look.setYBodyRot(host.yBodyRot);
        look.setXRot(host.getXRot());
        if (age % 3 == 0) tails();
        // Ausserhalb des Kampfs langsam heilen
        if (age % 40 == 0 && host.getTarget() == null && host.getHealth() < host.getMaxHealth()) host.heal(host.getMaxHealth() * 0.05f);
        if (age % 10 == 0) pickTarget(p);
        if (age % 2 == 0) abilities(p);
    }

    /** Drei Fuchsschweife hinter Kohaku, gefaechert, leicht wiegend. */
    private void tails() {
        if (tails.isEmpty()) return;
        float alpha = (float) Math.PI - (float) Math.toRadians(look.yBodyRot);
        for (int i = 0; i < tails.size(); i++) {
            Display d = tails.get(i);
            if (d.isRemoved()) continue;
            if (d.getVehicle() != look) ride(d);
            double fan = (i - 1) * 0.55 + Math.sin(age * 0.08 + i) * 0.12;
            Quaternionf q = new Quaternionf().rotateY(alpha).rotateY((float) fan).rotateX(0.35f + (float) Math.sin(age * 0.1 + i * 2) * 0.08f);
            Vector3f off = new Quaternionf().rotateY(alpha).transform(new Vector3f(0, -0.95f, 0.22f));
            d.setTransformationInterpolationDelay(0);
            d.setTransformation(new Transformation(off, q, new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
        }
    }

    private void ride(Display d) {
        if (d.level() != look.level()) return;
        if (d.isPassenger()) d.stopRiding();
        ((dev.awakened.server.mixin.vanilla.EntityRideAccess) d).fs$setVehicle(look);
        ((dev.awakened.server.mixin.vanilla.EntityRideAccess) (Object) look).fs$addPassenger(d);
        l.getChunkSource().sendToTrackingPlayers(look, new ClientboundSetPassengersPacket(look));
    }

    // ---------------------------------------------------------------- Ziele

    static boolean foe(LivingEntity e) {
        if (!e.isAlive() || e instanceof Player || e instanceof Host || e.entityTags().contains(Begleiter.TAG)) return false;
        return e instanceof Enemy || e.entityTags().contains("fs_mob");
    }

    List<LivingEntity> foes(Vec3 c, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r), e -> foe(e) && e.distanceToSqr(c) <= r * r);
    }

    /** Was den Besitzer angreift oder nah ist, wird Ziel. */
    private void pickTarget(ServerPlayer p) {
        LivingEntity t = host.getTarget();
        if (t != null && t.isAlive() && foe(t) && t.distanceToSqr(p) < 24 * 24) return;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : foes(p.position(), 14)) {
            double d = e.distanceToSqr(p) - (e instanceof Mob m && m.getTarget() == p ? 100 : 0);
            if (d < bd) { bd = d; best = e; }
        }
        host.setTarget(best);
    }

    // ---------------------------------------------------------------- Faehigkeiten

    private DamageSource src(boolean magic) { return magic ? l.damageSources().indirectMagic(host, host) : l.damageSources().mobAttack(host); }

    private void hit(LivingEntity e, double dmg, boolean magic) {
        if (e.isAlive() && host != null) Combat.hurtQuiet(l, e, src(magic), (float) dmg);
    }

    private ParticleOptions dust(int rgb, double s) { return Effects.dust(rgb, (float) s); }

    private Vec3 hand() { return look.position().add(0, 1.3, 0); }

    private void say(ServerPlayer p, int skill) {
        Msg.actionbar(p, Msg.t(art.name + ": " + art.skill(skill, Lang.english(p)), ChatFormatting.LIGHT_PURPLE));
        // Schwung mit der Nebenhand = Fertigkeit: Awakened Client spielt dafuer die grosse Zauber-/Technik-Bewegung.
        if (look != null && !look.isRemoved()) look.swing(InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
    }

    private boolean ready(long next) { return Tasks.tick >= next; }

    private long cd(int ticks) { return Tasks.tick + (Tasks.tick < rushUntil ? ticks / 2 : ticks); }

    private void abilities(ServerPlayer p) {
        LivingEntity t = host.getTarget();
        boolean fight = t != null && t.isAlive() && t.distanceToSqr(host) < 18 * 18;
        double pw = power(p);
        if (art == Art.HANA) { heal(p, pw, fight); if (!fight) return; }
        if (!fight) return;
        switch (art) {
            case KOHAKU -> kohaku(p, t, pw);
            case AKANE -> akane(p, t, pw);
            case LUNA -> luna(p, t, pw);
            case HANA -> {
                if (ready(nextA)) {
                    nextA = cd(50);
                    Effects.line(l, hand(), t.position().add(0, 1, 0), dust(0xFFF4B0, 1.0), 3);
                    hit(t, pw, true);
                }
            }
        }
    }

    private void kohaku(ServerPlayer p, LivingEntity t, double pw) {
        if (ready(nextC) && host.getHealth() < host.getMaxHealth() * 0.9f) {
            nextC = cd(800);
            rushUntil = Tasks.tick + 160;
            say(p, 2);
            l.playSound(null, host.blockPosition(), SoundEvents.FOX_SCREECH, SoundSource.PLAYERS, 0.8f, 1.3f);
            Effects.burst(l, look.position().add(0, 1, 0), ParticleTypes.END_ROD, 40, 0.8, 0.05);
            return;
        }
        if (ready(nextB)) {
            nextB = cd(280);
            say(p, 1);
            Vec3 at = t.position();
            for (int k = 0; k < 15; k++) Tasks.later(k, () -> {
                for (double y = 0; y < 8; y += 0.5) l.sendParticles(ParticleTypes.END_ROD, at.x, at.y + y, at.z, 1, 0.3, 0, 0.3, 0);
            });
            Tasks.later(15, () -> {
                if (gone) return;
                Effects.burst(l, at.add(0, 1, 0), dust(0xFFF6C8, 2.0), 50, 1.4, 0.1);
                l.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 1.8f);
                for (LivingEntity e : foes(at, 3.2)) hit(e, pw * 4, true);
            });
            return;
        }
        if (ready(nextA)) {
            nextA = cd(60);
            for (int k = 0; k < 3; k++) {
                int kk = k;
                Tasks.later(4 * k, () -> {
                    if (gone || !t.isAlive() || look == null) return;
                    Vec3 from = hand().add((kk - 1) * 0.5, 0.3, 0);
                    Effects.line(l, from, t.position().add(0, 1, 0), dust(kk == 1 ? 0xFFFFFF : 0xFF5A3A, 1.1), 3);
                    l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, t.getX(), t.getY() + 1, t.getZ(), 6, 0.2, 0.3, 0.2, 0.01);
                    hit(t, pw * 1.2, true);
                });
            }
        }
    }

    private void akane(ServerPlayer p, LivingEntity t, double pw) {
        if (ready(nextC) && (t.getMaxHealth() > 100 || t.entityTags().contains("fs_boss"))) {
            nextC = cd(700);
            say(p, 2);
            for (int k = 0; k < 12; k++) Tasks.later(k * 4, () -> {
                if (gone || !t.isAlive()) return;
                swing();
                l.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + 1, t.getZ(), 2, 0.5, 0.4, 0.5, 0);
                l.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.6f);
                hit(t, pw * 0.8, false);
            });
            return;
        }
        if (ready(nextB) && foes(host.position(), 3.5).size() >= 2) {
            nextB = cd(200);
            say(p, 1);
            swing();
            Effects.ring(l, host.position().add(0, 1, 0), 3.2, ParticleTypes.SWEEP_ATTACK, 14);
            l.playSound(null, host.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.8f);
            for (LivingEntity e : foes(host.position(), 3.5)) hit(e, pw * 2, false);
            return;
        }
        if (ready(nextA) && t.distanceToSqr(host) > 9) {
            nextA = cd(100);
            say(p, 0);
            Vec3 from = host.position(), dir = t.position().subtract(from).multiply(1, 0, 1).normalize();
            Vec3 to = t.position().add(dir.scale(1.5));
            Effects.line(l, from.add(0, 1, 0), to.add(0, 1, 0), dust(art.accent, 1.3), 4);
            l.playSound(null, host.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.8f, 1.5f);
            host.teleportTo(to.x, t.getY(), to.z);
            swing();
            for (LivingEntity e : foes(from.add(to).scale(0.5), from.distanceTo(to) / 2 + 1)) hit(e, pw * 2.5, false);
        }
    }

    private void luna(ServerPlayer p, LivingEntity t, double pw) {
        if (ready(nextC) && foes(t.position(), 6).size() >= 3) {
            nextC = cd(800);
            say(p, 2);
            Vec3 c0 = t.position();
            for (int k = 0; k < 12; k++) Tasks.later(k * 10, () -> {
                if (gone) return;
                Vec3 at = c0.add((l.getRandom().nextDouble() - 0.5) * 10, 0, (l.getRandom().nextDouble() - 0.5) * 10);
                Effects.line(l, at.add(1.5, 8, 0), at.add(0, 0.2, 0), dust(0xBFD4FF, 1.3), 4);
                Effects.burst(l, at.add(0, 0.5, 0), ParticleTypes.FIREWORK, 10, 0.6, 0.05);
                for (LivingEntity e : foes(at, 2.2)) hit(e, pw * 1.5, true);
            });
            return;
        }
        if (ready(nextB)) {
            nextB = cd(260);
            say(p, 1);
            Vec3 at = t.position();
            for (int k = 0; k < 25; k += 5) Tasks.later(k, () -> Effects.ring(l, at.add(0, 0.15, 0), 4, dust(0xFF7A3A, 1.2), 24));
            Tasks.later(25, () -> {
                if (gone) return;
                Effects.burst(l, at.add(0, 1, 0), ParticleTypes.EXPLOSION, 3, 1.0, 0);
                Effects.burst(l, at.add(0, 1, 0), dust(0x6A3AD0, 2.0), 40, 1.6, 0.08);
                l.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9f, 1.1f);
                for (LivingEntity e : foes(at, 4)) hit(e, pw * 5, true);
            });
            return;
        }
        if (ready(nextA)) {
            nextA = cd(50);
            swing();
            Effects.line(l, hand(), t.position().add(0, 1, 0), dust(0x9AB8FF, 1.2), 3);
            l.sendParticles(ParticleTypes.FIREWORK, t.getX(), t.getY() + 1, t.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
            hit(t, pw * 1.6, true);
        }
    }

    /** Hana heilt auch ausserhalb des Kampfs. */
    private void heal(ServerPlayer p, double pw, boolean fight) {
        List<Player> team = l.getEntitiesOfClass(Player.class, host.getBoundingBox().inflate(10), q -> q.isAlive() && !q.isSpectator());
        if (ready(nextC) && p.getHealth() < p.getMaxHealth() * 0.4f) {
            nextC = cd(900);
            say(p, 2);
            l.playSound(null, host.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.6f);
            for (Player q : team) {
                q.heal(q.getMaxHealth() * 0.6f);
                q.getActiveEffects().stream().filter(x -> !x.getEffect().value().isBeneficial()).map(MobEffectInstance::getEffect).toList().forEach(q::removeEffect);
                q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1, false, true));
                Effects.burst(l, q.position().add(0, 1, 0), dust(0xFFB6D8, 1.5), 30, 0.6, 0.05);
            }
            return;
        }
        if (ready(nextB) && fight && p.getHealth() < p.getMaxHealth() * 0.85f) {
            nextB = cd(400);
            say(p, 1);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0, false, true));
            Effects.ring(l, p.position().add(0, 1, 0), 1.0, dust(0xFFE08A, 1.2), 16);
            return;
        }
        Player low = null;
        for (Player q : team) if (q.getHealth() < q.getMaxHealth() * 0.75f && (low == null || q.getHealth() / q.getMaxHealth() < low.getHealth() / low.getMaxHealth())) low = q;
        if (low != null && ready(nextA)) {
            nextA = cd(120);
            say(p, 0);
            low.heal(low.getMaxHealth() * 0.25f);
            Effects.line(l, hand(), low.position().add(0, 1, 0), dust(0x6AE08A, 1.1), 3);
            Effects.burst(l, low.position().add(0, 1.2, 0), ParticleTypes.HAPPY_VILLAGER, 12, 0.5, 0);
        }
    }

    /** Die Puppe mit dem Skin; Treffer gehen an den Traeger, Spieler koennen sie nicht verletzen. */
    static final class Look extends Mannequin {
        private final Live live;

        Look(ServerLevel l, Live live) { super(l); this.live = live; }

        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean fireImmune() { return true; }
        @Override public boolean isPushable() { return false; }

        @Override
        public boolean hurtServer(ServerLevel l, DamageSource src, float a) {
            if (src.getEntity() instanceof Player) return false;
            Host h = live.host;
            return h != null && h.isAlive() && h.hurtServer(l, src, a);
        }

        @Override public void die(DamageSource src) { discard(); }

        void hideDescription() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("hide_description", true);
            readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level().registryAccess(), t));
        }
    }
}
