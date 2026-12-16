package dev.awakened.server.mobs;

import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.GearData;
import dev.awakened.server.gear.GearItem;
import dev.awakened.server.gear.GearScore;
import dev.awakened.server.mobs.Moves.Act;
import dev.awakened.server.mobs.Moves.Move;
import dev.awakened.server.mobs.Powers.Elem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Angriffe und Eigenschaften der Reiche Sturmkarawane, Spiegelarchiv,
 * Maskenzirkus und Walkadaver. Wie bei Powers: alles wird vorher angezeigt,
 * trifft nur Spieler und deren Helfer und veraendert keine Bloecke.
 */
public final class PowersNeuB {
    private PowersNeuB() {}

    private static boolean ready;

    /** Entscheidet ueber Schaden am Mob (Regeln wie "nur von hinten"). */
    interface Gate { boolean allow(Tracked t, DamageSource src, float amount); }

    public static void init() {
        if (ready) return;
        ready = true;
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            Tracked t = Mobs.get(e);
            if (t == null || src.getEntity() == null || !(t.mem.get("gates") instanceof Map<?, ?> m) || m.isEmpty()) return true;
            for (Object g : new ArrayList<>(m.values())) if (!((Gate) g).allow(t, src, amount)) return false;
            return true;
        });
    }

    @SuppressWarnings("unchecked")
    private static void gate(Tracked t, String key, Gate g) {
        Map<String, Gate> m = (Map<String, Gate>) t.mem.computeIfAbsent("gates", k -> new HashMap<String, Gate>());
        if (g == null) m.remove(key); else m.put(key, g);
    }

    // ── Bausteine ──────────────────────────────────────────────────────

    private static Move move(int cd, int windup, double min, double max, int rgb) { return new Move(cd, windup, min, max).rgb(rgb); }
    private static void zap(ServerLevel l, Vec3 a, Vec3 b, ParticleOptions p) { Effects.line(l, a, b, p, 0.5); }
    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }
    private static Vec3 top(LivingEntity e) { return e.position().add(0, e.getBbHeight() + 0.7, 0); }
    private static Vec3 ring(double deg, double r) { return Hits.turn(new Vec3(1, 0, 0), deg).scale(r); }
    private static double far(Vec3 a, Vec3 b) { return a.subtract(b).horizontalDistance(); }

    /** Springt oder faellt gerade. */
    private static boolean airborne(ServerPlayer p) {
        return !p.onGround() && !p.isInWater() && p.getY() - Hits.floor(p.level(), p.getX(), p.getY(), p.getZ()) > 0.25;
    }

    /** Bewegt schwebende Mobs direkt, laufende ueber einen Stoss. */
    private static void glide(Mob m, Vec3 v) { if (m.isNoAi()) m.move(MoverType.SELF, v); else Hits.push(m, v); }

    private static void vanish(Tracked t, boolean on) {
        if (!t.mem.containsKey("ghost")) {
            if (on) t.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0, false, false));
            else t.mob.removeEffect(MobEffects.INVISIBILITY);
        }
        Parts.hide(t, on);
    }

    private static void stunSteady(Tracked t, int ticks) { t.mem.put("stun", t.age + ticks); }

    /** Sanfter Wurf eines Gegenstands im Bogen, ruft am Ende `land`. */
    private static void arc(Tracked t, Vec3 s, Vec3 c, int ticks, double high, Parts.Prop p, double mark, ParticleOptions dust, Runnable land) {
        Hits.over(t, 1, ticks + 1, i -> {
            double q = i / (double) ticks;
            p.move(s.add(c.subtract(s).scale(q)).add(0, Math.sin(q * Math.PI) * high, 0));
            if (mark > 0 && i % 4 == 0) Hits.circle(t.level(), c, mark, dust);
            if (i < ticks) return true;
            p.remove();
            land.run();
            return false;
        });
    }

    private static void splash(Tracked t, Vec3 c, double r, double f, Elem el, double up) {
        ServerLevel l = t.level();
        Effects.burst(l, c.add(0, 0.4, 0), el.part(), (int) (r * 10), r / 2.2, 0.06);
        Hits.sound(l, c, el.snd(), 1f, 0.8f);
        for (LivingEntity e : Hits.round(t, c, r, 2.8)) if (Hits.hit(t, e, f)) { el.touch(e); if (up > 0) Hits.push(e, new Vec3(0, up, 0)); }
    }

    // ════════════════════════ Sturmkarawane ════════════════════════

    /** 1 Seitschritt um das Ziel herum, Hieb aus der Flanke; in den Ruecken haerter. */
    public static Move flank(int cd, double r) {
        return move(cd, 5, 1.5, 9, 0xE0B060).dmg(1.0).rest(9).free()
                .begin(a -> { a.n = a.rnd().nextBoolean() ? 1 : -1; a.sound(SoundEvents.CAMEL_HUSK_DASH, 0.7f, 1.6f); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    if (k < 12) {
                        Vec3 out = Hits.flat(a.foe.position(), a.pos());
                        Vec3 goal = a.foe.position().add(Hits.turn(out, 40 * a.n).scale(r * 0.75 + a.reach()));
                        Vec3 d = goal.subtract(a.pos()).multiply(1, 0, 1);
                        double len = d.length();
                        if (len > 0.1) Hits.push(a.mob(), d.scale(Math.min(0.5, len * 0.35) / len).add(0, Math.min(0, a.mob().getDeltaMovement().y), 0));
                        Effects.burst(a.l(), a.pos().add(0, 0.2, 0), Elem.SAND.dust(), 2, 0.2, 0);
                        a.aimAt();
                        Moves.face(a.t, a.dir);
                        return true;
                    }
                    if (k < 20) { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), 110, a.dust()); Moves.root(a.t, true); return true; }
                    Moves.swing(a.t);
                    a.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.1f);
                    Hits.arc(a.l(), a.pos().add(0, 0.8, 0), a.dir, r + a.reach(), 110, ParticleTypes.CRIT);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r + a.reach(), 110, 2.5)) {
                        boolean back = Hits.angle(e.getLookAngle(), a.dir) < 75;
                        a.hit(e, back ? 1.6 : 1);
                    }
                    return false;
                });
    }

    /** 2 Stachelfolge: der Schwanz sticht mehrmals dorthin, wo das Ziel gleich sein wird. */
    public static Move stingers(int cd, int n, Elem el) {
        return move(cd, 8, 1, 7, el.rgb).dmg(0.9).rest(12)
                .begin(a -> a.sound(SoundEvents.SPIDER_AMBIENT, 1f, 0.6f))
                .strike((a, k) -> {
                    int per = 15, s = k % per;
                    if (k >= n * per) return false;
                    if (s == 0) {
                        if (!a.alive()) return false;
                        Vec3 v = a.foe instanceof ServerPlayer p ? p.getKnownMovement() : a.foe.getDeltaMovement();
                        a.aim = a.foe.position().add(new Vec3(v.x, 0, v.z).scale(6));
                        a.dir = Hits.flat(a.pos(), a.aim);
                        Moves.face(a.t, a.dir);
                    }
                    if (s < 11) { if (s % 3 == 0) Hits.circle(a.l(), a.aim, 1.3, a.dust()); return true; }
                    if (s == 11) {
                        zap(a.l(), top(a.mob()).add(a.dir.scale(0.6)), a.aim.add(0, 0.3, 0), ParticleTypes.CRIT);
                        Hits.sound(a.l(), a.aim, SoundEvents.POINTED_DRIPSTONE_LAND, 1f, 1.2f);
                        for (LivingEntity e : Hits.round(a.t, a.aim, 1.3, 2)) if (a.hit(e)) el.touch(e);
                    }
                    return true;
                });
    }

    /** 3 Sandschleier: umhuellt einen Verbuendeten mit einem Schild. */
    public static Move sandVeil(int cd) {
        return move(cd, 14, 0, 26, 0xE8C080).rest(8).blind()
                .when((t, e) -> unveiled(t) != null)
                .begin(a -> { a.o = unveiled(a.t); a.sound(SoundEvents.BREEZE_IDLE_GROUND, 1.2f, 0.8f); })
                .wind((a, k) -> { if (k % 4 == 0 && a.o instanceof Tracked o && o.mob.isAlive()) zap(a.l(), mid(a.mob()), mid(o.mob), a.dust()); })
                .once(a -> {
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) return;
                    double hp = Math.max(6, Math.min(o.mob.getMaxHealth() * 0.3, a.mob().getMaxHealth()));
                    double[] left = {hp};
                    gate(o, "veil", (t, src, am) -> {
                        left[0] -= am;
                        Effects.burst(t.level(), mid(t.mob), Elem.SAND.dust(), 10, 0.5, 0);
                        Effects.sound(t.level(), t.mob, SoundEvents.SAND_HIT, 1f, 0.7f);
                        if (left[0] <= 0) gate(t, "veil", null);
                        return false;
                    });
                    Hits.over(o, 6, 34, i -> {
                        if (left[0] <= 0) return false;
                        for (int j = 0; j < 4; j++) {
                            Vec3 p = ring(i * 40 + j * 90, o.mob.getBbWidth() * 0.5 + 0.5);
                            Hits.dot(o.level(), Elem.SAND.dust(), o.mob.getX() + p.x, o.mob.getY() + 0.3 + j * 0.45, o.mob.getZ() + p.z);
                        }
                        if (i == 33) gate(o, "veil", null);
                        return true;
                    });
                });
    }

    private static Tracked unveiled(Tracked t) {
        Tracked best = null;
        for (Tracked o : Hits.allies(t, 16)) {
            if (o.spec.id.equals(t.spec.id) || o.mem.get("gates") instanceof Map<?, ?> m && m.containsKey("veil")) continue;
            if (best == null || o.spec.elite || o.spec.boss) best = o;
        }
        return best;
    }

    /** 4 Pfeilreihe: Einschlaege wandern vom Schuetzen durch das Ziel hindurch. */
    public static Move volleyRow(int cd, int n, double step) {
        return move(cd, 16, 4, 20, 0xD9A24A).dmg(0.9).late(4)
                .begin(a -> a.sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1f, 0.8f))
                .wind((a, k) -> {
                    if (k % 5 != 0) return;
                    double first = Math.max(2, far(a.pos(), a.aim) - step * (n - 1) / 2);
                    for (int i = 0; i < n; i++) Hits.circle(a.l(), a.pos().add(a.dir.scale(first + i * step)), 1.1, a.dust());
                })
                .once(a -> {
                    Vec3 from = a.pos(), dir = a.dir;
                    double first = Math.max(2, far(from, a.aim) - step * (n - 1) / 2), f = a.m.f;
                    a.sound(SoundEvents.ARROW_SHOOT, 1.2f, 0.7f);
                    Hits.over(a.t, 5, n, i -> {
                        Vec3 c = Hits.ground(a.l(), from.add(dir.scale(first + i * step)));
                        for (int j = 0; j < 3; j++) { Vec3 q = c.add(ring(j * 120, 0.5)); Effects.line(a.l(), q.add(0, 5, 0), q, ParticleTypes.CRIT, 0.7); }
                        Hits.sound(a.l(), c, SoundEvents.ARROW_HIT, 1f, 0.8f);
                        for (LivingEntity e : Hits.round(a.t, c, 1.2, 2.5)) Hits.hit(a.t, e, f);
                        return true;
                    });
                });
    }

    /** 5 Sturzflug: Schatten am Boden, dann schiesst der Mob herab. */
    public static Move swoop(int cd, double r) {
        return move(cd, 18, 0, 22, 0x6A4020).dmg(1.2).rest(14).late(5)
                .begin(a -> a.sound(SoundEvents.PHANTOM_SWOOP, 1.3f, 0.8f))
                .wind((a, k) -> {
                    a.mob().move(MoverType.SELF, new Vec3(0, 0.14, 0));
                    if (k % 3 == 0) { Hits.circle(a.l(), a.aim, r, a.dust()); Hits.fill(a.l(), a.aim, r * k / a.total, Effects.dust(0x202020, 1.2f), 6); }
                })
                .strike((a, k) -> {
                    Vec3 d = a.aim.add(0, 0.3, 0).subtract(a.pos());
                    if (k < 14 && d.length() > 0.9) { a.mob().move(MoverType.SELF, d.normalize().scale(Math.min(1.1, d.length()))); Hits.dot(a.l(), ParticleTypes.CLOUD, a.pos().x, a.pos().y + 0.4, a.pos().z); return true; }
                    a.sound(SoundEvents.PHANTOM_BITE, 1.2f, 0.7f);
                    for (LivingEntity e : Hits.round(a.t, a.aim, r, 2.2)) if (a.hit(e)) Hits.knock(e, a.pos(), 0.6, 0.3);
                    return false;
                });
    }

    /** 6 Aas fressen: heilt sich an Gefallenen und wird staerker. */
    public static Move scavenge(int cd) {
        return move(cd, 6, 0, 40, 0x8A2A1A).rest(6).blind().free()
                .when((t, e) -> Powers.Fallen.near(t) != null)
                .begin(a -> { a.o = Powers.Fallen.near(a.t); a.sound(SoundEvents.PHANTOM_AMBIENT, 1.2f, 0.6f); })
                .strike((a, k) -> {
                    if (!(a.o instanceof Powers.Fallen f) || k > 60) return false;
                    Vec3 d = f.pos().add(0, 0.6, 0).subtract(a.pos());
                    if (k % 5 == 0) Hits.circle(a.l(), f.pos(), 0.8, a.dust());
                    if (d.length() > 1 && k < 40) { glide(a.mob(), d.normalize().scale(Math.min(0.45, d.length()))); return true; }
                    if (k < 46) return true;
                    Powers.Fallen.LIST.remove(f);
                    a.mob().heal(a.mob().getMaxHealth() * 0.4f);
                    a.mob().addEffect(new MobEffectInstance(MobEffects.STRENGTH, 300, 0, false, false));
                    a.sound(SoundEvents.GENERIC_EAT.value(), 1.2f, 0.6f);
                    Effects.burst(a.l(), f.pos().add(0, 0.5, 0), ParticleTypes.DAMAGE_INDICATOR, 10, 0.3, 0.1);
                    return false;
                });
    }

    /** 7 Verklumpen: zwei gleiche werden einer, groesser und zaeher (hoechstens dreimal). */
    public static Ability clump(int max) {
        int[] n = {0};
        return t -> {
            if (t.age % 20 != 0 || n[0] >= max) return;
            for (Tracked o : Hits.allies(t, 2.2)) {
                if (!o.spec.id.equals(t.spec.id) || o.mob.getId() < t.mob.getId()) continue;
                n[0]++;
                o.mob.discard();
                AttributeInstance hp = t.mob.getAttribute(Attributes.MAX_HEALTH), at = t.mob.getAttribute(Attributes.ATTACK_DAMAGE), sc = t.mob.getAttribute(Attributes.SCALE);
                if (hp != null) { hp.setBaseValue(Math.min(1024, hp.getBaseValue() * 1.6)); t.mob.heal(t.mob.getMaxHealth() * 0.5f); }
                if (at != null) at.setBaseValue(at.getBaseValue() * 1.2);
                if (sc != null) sc.setBaseValue(sc.getBaseValue() * 1.25);
                Effects.burst(t.level(), mid(t.mob), Elem.SAND.dust(), 40, 0.6, 0);
                Effects.sound(t.level(), t.mob, SoundEvents.SAND_PLACE, 1.4f, 0.5f);
                return;
            }
        };
    }

    /** 8 Ladung: jeder groessere Schaden wirft eine Kiste ab (Feuer, Sandwolke oder Sandlinge). */
    public static Ability cargo(double every, String brood, Block look) {
        double[] sum = {0};
        return new Hits.OnHurt() {
            @Override public void tick(Tracked t) { if (t.age == 1) Hits.know(t); }
            @Override public void hurt(Tracked t, DamageSource src, float amount) {
                sum[0] += amount;
                if (sum[0] < t.mob.getMaxHealth() * every || !t.ready("cargo", 24)) return;
                sum[0] = 0;
                Vec3 s = t.mob.position().add(0, t.mob.getBbHeight(), 0);
                ServerPlayer p = Hits.nearest(t, 18);
                Vec3 at = p == null ? t.mob.position() : p.position();
                Vec3 c = Hits.free(t.level(), t.mob.position(), at.add(ring(t.level().getRandom().nextInt(360), 2)));
                int kind = t.level().getRandom().nextInt(3);
                Elem el = kind == 0 ? Elem.FIRE : Elem.SAND;
                Effects.sound(t.level(), t.mob, SoundEvents.CAMEL_HUSK_HURT, 1.2f, 0.7f);
                arc(t, s, c, 22, 2.4, Parts.prop(t.level(), s, look.defaultBlockState(), 0.8f, 40).spin(0.6f), 1.9, el.dust(), () -> {
                    Hits.sound(t.level(), c, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.7f, 1.2f);
                    if (kind == 2) { if (Hits.minions(t, brood) < 4) for (int i = 0; i < 2; i++) Hits.call(t, brood, c.add(ring(i * 180, 0.8)), 0.45); return; }
                    splash(t, c, 1.9, kind == 0 ? 1.0 : 0.6, el, 0);
                    if (kind == 1) for (LivingEntity e : Hits.round(t, c, 2.4, 2.5)) Hits.effect(e, MobEffects.BLINDNESS, 50, 0);
                });
            }
        };
    }

    /** 9 Wurmsprung: taucht mehrmals ab und bricht jedes Mal unter dem Ziel hervor, hinterlaesst Sandloecher. */
    public static Move serpent(int cd, int hops, double r, Elem el) {
        return move(cd, 10, 2, 26, el.rgb).dmg(1.2).rest(20).blind()
                .begin(a -> a.sound(SoundEvents.WARDEN_DIG, 1.3f, 0.7f))
                .wind((a, k) -> { if (k % 2 == 0) Hits.fill(a.l(), a.pos(), 1.2 + a.reach(), el.dust(), 8); })
                .strike((a, k) -> {
                    int per = 42, s = k % per;
                    if (!a.alive()) return false;
                    if (s == 0) { Hits.shield(a.t, "serpent", true); vanish(a.t, true); a.from = a.pos(); }
                    if (s < 18) {
                        Vec3 g = Hits.ground(a.l(), a.from.add(a.foe.position().subtract(a.from).scale(s / 18.0)));
                        for (int j = -1; j <= 1; j++) a.l().sendParticles(el.dust(), g.x + j * 0.5, g.y + 0.25, g.z - j * 0.5, 2, 0.3, 0.15, 0.3, 0);
                        if (s % 5 == 0) Hits.sound(a.l(), g, SoundEvents.SAND_STEP, 1.4f, 0.5f);
                        a.aim = Hits.ground(a.l(), a.foe.position());
                        return true;
                    }
                    if (s < 31) { if (s % 3 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); return true; }
                    if (s == 31) {
                        a.mob().teleportTo(a.aim.x, a.aim.y, a.aim.z);
                        Hits.shield(a.t, "serpent", false);
                        vanish(a.t, false);
                        a.sound(SoundEvents.RAVAGER_ROAR, 1.1f, 1.3f);
                        splash(a.t, a.aim, r, a.m.f, el, 0.8);
                        Powers.field(a.t, a.aim, r * 0.7, el, 0.2, 50);
                    }
                    return k < hops * per - 1;
                })
                .end(a -> { Hits.shield(a.t, "serpent", false); vanish(a.t, false); });
    }

    /** 10 Zoll: wer beim dritten Schlag nicht kniet (schleicht), bezahlt mit Leben. */
    public static Move toll(int cd, double r) {
        return move(cd, 50, 0, r, 0xFFC830).dmg(1.4).rest(14).still().blind()
                .wind((a, k) -> {
                    if (k % 16 == 0) a.sound(SoundEvents.BELL_BLOCK, 1.8f, 0.7f + k * 0.008f);
                    if (k % 5 == 0) {
                        Hits.circle(a.l(), a.pos(), r, a.dust());
                        for (ServerPlayer p : Hits.players(a.t, r)) {
                            // Die Krone sinkt: bis zum Boden muss man mit ihr hinunter.
                            Vec3 c = p.position().add(0, 2.6 - 1.4 * k / a.total, 0);
                            for (int i = 0; i < 8; i++) { Vec3 q = ring(i * 45, 0.45); Hits.dot(a.l(), a.dust(), c.x + q.x, c.y, c.z + q.z); }
                        }
                    }
                })
                .once(a -> {
                    a.sound(SoundEvents.ANVIL_LAND, 1.2f, 0.6f);
                    for (ServerPlayer p : Hits.players(a.t, r)) {
                        if (p.isShiftKeyDown()) { Effects.burst(a.l(), mid(p), ParticleTypes.WAX_ON, 8, 0.3, 0); continue; }
                        if (a.hit(p)) { Effects.burst(a.l(), mid(p), ParticleTypes.WAX_OFF, 24, 0.4, 0.2); a.mob().heal(a.mob().getMaxHealth() * 0.01f); }
                    }
                });
    }

    /** 11 Oasen: nur eine ist echt. Die falschen flimmern, die echte leuchtet ruhig und gluckst. */
    public static Move oasis(int cd, int n, double arena) {
        return move(cd, 60, 0, arena, 0x40C8E0).dmg(1.8).rest(22).still().blind()
                .begin(a -> {
                    a.sound(SoundEvents.BREEZE_INHALE, 1.5f, 0.5f);
                    double o = a.rnd().nextInt(360);
                    for (int i = 0; i < n; i++) {
                        Vec3 p = Hits.free(a.l(), a.pos(), a.pos().add(ring(o + 360.0 * i / n, 4 + a.rnd().nextDouble() * arena * 0.4)));
                        a.pts.add(p);
                        a.props.add(Parts.prop(a.l(), p.add(0, 0.15, 0), Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState(), 0.8f, 90));
                    }
                    a.n = a.rnd().nextInt(n);
                })
                .wind((a, k) -> {
                    if (k % 4 == 0) for (int i = 0; i < a.pts.size(); i++) {
                        boolean real = i == (int) a.n;
                        if (real || k / 8 % 2 == 0) Hits.circle(a.l(), a.pts.get(i), 2.2, a.dust());
                        if (real && k % 12 == 0) { Hits.sound(a.l(), a.pts.get(i), SoundEvents.BUBBLE_POP, 1.6f, 1f); Effects.burst(a.l(), a.pts.get(i).add(0, 0.4, 0), ParticleTypes.FALLING_WATER, 5, 0.6, 0); }
                    }
                    if (k % 6 == 0) Hits.fill(a.l(), a.pos(), arena, ParticleTypes.SMALL_FLAME, 6 + k / 3);
                })
                .once(a -> {
                    a.sound(SoundEvents.FIRECHARGE_USE, 1.5f, 0.5f);
                    Hits.fill(a.l(), a.pos(), arena, ParticleTypes.FLAME, 110);
                    Vec3 safe = a.pts.get((int) a.n);
                    for (ServerPlayer p : Hits.players(a.t, arena * 1.4)) if (far(p.position(), safe) > 2.5 && a.hit(p)) p.igniteForSeconds(3);
                });
    }

    /** 12 Nur Fussspuren: unsichtbar. Wer die Spur trifft, deckt ihn auf und betaeubt ihn. */
    public static Move footprints(int cd, int ticks, double r) {
        return move(cd, 8, 0, 22, 0xC89B5A).dmg(1.6).rest(16).blind().free()
                .begin(a -> { a.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.3f, 0.7f); Effects.burst(a.l(), mid(a.mob()), ParticleTypes.POOF, 20, 0.5, 0.03); vanish(a.t, true); })
                .strike((a, k) -> {
                    if (k == 0) a.n = a.mob().getHealth();
                    if (a.mob().getHealth() < a.n - 0.5) {
                        a.sound(SoundEvents.ILLUSIONER_HURT, 1.4f, 0.8f);
                        Hits.stun(a.t, 60);
                        return false;
                    }
                    // Nah genug: frueher zuschlagen.
                    if (a.o == null && (k >= ticks || k > 30 && a.alive() && a.foe.distanceTo(a.mob()) < r * 0.6)) a.o = k;
                    if (a.o == null) {
                        if (k % 6 == 0) {
                            Vec3 side = Hits.turn(Hits.facing(a.mob()), 90).scale(k / 6 % 2 == 0 ? 0.25 : -0.25), g = Hits.ground(a.l(), a.pos()).add(side);
                            a.l().sendParticles(a.dust(), g.x, g.y + 0.1, g.z, 3, 0.08, 0, 0.08, 0);
                            Hits.sound(a.l(), g, SoundEvents.SAND_STEP, 0.8f, 1f);
                        }
                        return true;
                    }
                    int s = k - (int) a.o;
                    if (s == 0) { vanish(a.t, false); Moves.root(a.t, true); a.sound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1.2f, 1.3f); }
                    if (s < 14) { if (s % 3 == 0) Hits.circle(a.l(), a.pos(), r, a.dust()); return true; }
                    splash(a.t, a.pos(), r, a.m.f, Elem.SAND, 0.4);
                    return false;
                })
                .end(a -> vanish(a.t, false));
    }

    /** 13 Sonnenkugel: rollt durch den Raum, prallt ab, folgt dem naechsten Spieler. Trifft sie den Kaefer selbst, ist er betaeubt. */
    public static Move sunball(int cd, Block look) {
        return move(cd, 18, 2, 24, 0xFF9A2A).dmg(1.2).rest(10)
                .begin(a -> a.sound(SoundEvents.BLAZE_AMBIENT, 1.3f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, 12, 1, a.dust()); })
                .once(a -> {
                    Tracked t = a.t;
                    double f = a.m.f;
                    Vec3[] c = {a.pos().add(a.dir.scale(a.reach() + 1.2)), a.dir.scale(0.34)};
                    Parts.Prop p = Parts.prop(a.l(), c[0].add(0, 0.7, 0), look.defaultBlockState(), 1.1f, 190).spin(1.4f);
                    Hits.over(t, 1, 170, i -> {
                        ServerLevel l = t.level();
                        ServerPlayer near = null;
                        for (ServerPlayer q : Hits.players(t, 34)) if (near == null || far(q.position(), c[0]) < far(near.position(), c[0])) near = q;
                        if (near != null) {
                            Vec3 w = Hits.flat(c[0], near.position()).scale(0.36);
                            c[1] = c[1].add(w.subtract(c[1]).scale(0.035));
                        }
                        Vec3 eye = c[0].add(0, 0.6, 0);
                        if (c[1].x != 0 && Hits.ray(l, eye, new Vec3(Math.signum(c[1].x), 0, 0), 0.9).distanceTo(eye) < 0.85) { c[1] = new Vec3(-c[1].x * 1.08, 0, c[1].z); Hits.sound(l, c[0], SoundEvents.DECORATED_POT_FALL, 1.4f, 0.6f); }
                        if (c[1].z != 0 && Hits.ray(l, eye, new Vec3(0, 0, Math.signum(c[1].z)), 0.9).distanceTo(eye) < 0.85) { c[1] = new Vec3(c[1].x, 0, -c[1].z * 1.08); Hits.sound(l, c[0], SoundEvents.DECORATED_POT_FALL, 1.4f, 0.6f); }
                        Vec3 n = c[0].add(c[1]);
                        c[0] = new Vec3(n.x, i % 4 == 0 ? Hits.floor(l, n.x, n.y, n.z) : n.y, n.z);
                        p.move(c[0].add(0, 0.7, 0));
                        if (i % 3 == 0) { l.sendParticles(ParticleTypes.FLAME, c[0].x, c[0].y + 0.2, c[0].z, 3, 0.4, 0.1, 0.4, 0.01); Hits.circle(l, c[0], 1.3, Effects.dust(0xFF9A2A, 1f)); }
                        if (i % 2 == 0) for (LivingEntity e : Hits.round(t, c[0], 1.3, 2)) if (t.ready("sun" + e.getId(), 20) && Hits.hit(t, e, f)) { e.igniteForSeconds(3); Hits.knock(e, c[0], 0.8, 0.35); }
                        if (i > 30 && far(c[0], t.mob.position()) < 1 + t.mob.getBbWidth() * 0.5) {
                            Hits.blast(t, c[0], 2, 0.4, 0.3);
                            Hits.stun(t, 90);
                            p.remove();
                            return false;
                        }
                        if (i >= 168) { p.remove(); Effects.burst(l, c[0].add(0, 0.6, 0), ParticleTypes.LAVA, 14, 0.4, 0); }
                        return true;
                    });
                });
    }

    /** 14 Sandsturm mit wanderndem Auge: nur im Auge ist man sicher. */
    public static Move eyeStorm(int cd, double r, int seconds) {
        return move(cd, 40, 0, 40, 0xE09A4A).dmg(0.35).rest(18).still().blind()
                .begin(a -> { a.aim = Hits.ground(a.l(), a.pos()); a.foe = null; a.n = a.rnd().nextInt(360); a.sound(SoundEvents.BREEZE_WHIRL, 1.8f, 0.5f); })
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), r, ParticleTypes.HAPPY_VILLAGER); Hits.fill(a.l(), a.pos(), 16, Elem.SAND.dust(), 10 + k / 2); } })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k == 0) a.aim = a.pos();
                    if (k % 60 == 0) a.n += 70 + a.rnd().nextInt(80);
                    Vec3 nx = Hits.free(l, a.aim, a.aim.add(ring(a.n, 0.11)));
                    if (far(nx, a.pos()) < 11) a.aim = nx; else a.n += 150;
                    if (k % 4 == 0) {
                        Hits.circle(l, a.aim, r, ParticleTypes.HAPPY_VILLAGER);
                        for (int i = 0; i < 24; i++) {
                            Vec3 q = a.aim.add(ring(i * 15 + k * 5, r + 0.6 + l.getRandom().nextDouble() * 9));
                            l.sendParticles(Elem.SAND.dust(), q.x, q.y + l.getRandom().nextDouble() * 2.4, q.z, 1, 0.2, 0.2, 0.2, 0);
                        }
                    }
                    if (k % 20 == 0) a.sound(SoundEvents.BREEZE_WHIRL, 1.4f, 0.5f);
                    if (k % 10 == 0) for (ServerPlayer p : Hits.players(a.t, 34)) {
                        if (far(p.position(), a.aim) < r + 0.3) continue;
                        Hits.magic(a.t, p, a.m.f);
                        Hits.effect(p, MobEffects.SLOWNESS, 16, 0);
                        Hits.effect(p, MobEffects.BLINDNESS, 30, 0);
                    }
                    return k < seconds * 20;
                });
    }

    /** 15 Trugbild-Angriff: viele stuermen aus allen Richtungen auf die Mitte, nur das Original trifft. */
    public static Move phalanx(int cd, String echo, int n, double r) {
        return move(cd, 14, 0, 26, 0xFFB060).dmg(1.5).rest(16).blind()
                .when((t, e) -> Hits.minions(t, echo) == 0)
                .begin(a -> a.sound(SoundEvents.RAID_HORN.value(), 6f, 1.2f))
                .wind((a, k) -> { if (k % 4 == 0 && a.alive()) Hits.circle(a.l(), a.foe.position(), r, a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) {
                        Vec3 c = a.alive() ? a.foe.position() : a.pos();
                        a.aim = c;
                        int me = a.rnd().nextInt(n + 1);
                        double off = a.rnd().nextInt(360);
                        List<Mob> ms = new ArrayList<>();
                        for (int i = 0; i <= n; i++) {
                            Vec3 p = Hits.free(a.l(), c, c.add(ring(off + 360.0 * i / (n + 1), r)));
                            if (i == me) { a.mob().teleportTo(p.x, p.y, p.z); continue; }
                            Mob m = Hits.call(a.t, echo, p, 0.45);
                            if (m != null) ms.add(m);
                        }
                        a.o = ms;
                        a.from = a.pos();
                    }
                    @SuppressWarnings("unchecked") List<Mob> ms = (List<Mob>) a.o;
                    if (k < 24) {
                        if (k % 4 == 0) {
                            Hits.track(a.l(), a.pos(), Hits.flat(a.pos(), a.aim), r * 1.6, 0.8, a.dust());
                            for (Mob m : ms) if (m.isAlive()) Hits.track(a.l(), m.position(), Hits.flat(m.position(), a.aim), r * 1.6, 0.8, a.dust());
                            // Nur das Original wirbelt echten Sand auf.
                            a.l().sendParticles(ParticleTypes.POOF, a.pos().x, a.pos().y + 0.1, a.pos().z, 3, 0.3, 0.05, 0.3, 0.01);
                        }
                        a.dir = Hits.flat(a.pos(), a.aim);
                        Moves.face(a.t, a.dir);
                        return true;
                    }
                    if (k < 34) {
                        Hits.push(a.mob(), a.dir.scale(r * 0.17));
                        for (Mob m : ms) if (m.isAlive()) Hits.push(m, Hits.flat(m.position(), a.aim).scale(r * 0.15));
                        if (k % 2 == 0) for (LivingEntity e : Hits.round(a.t, a.pos(), 1 + a.reach(), 2.5)) if (a.t.ready("phalanx" + e.getId(), 14) && a.hit(e)) Hits.knock(e, a.pos(), 0.9, 0.4);
                        return true;
                    }
                    for (Mob m : ms) if (m.isAlive()) { Effects.burst(a.l(), mid(m), Elem.SAND.dust(), 30, 0.4, 0); m.discard(); }
                    return false;
                });
    }

    /** 16 Duenenkaemme: Ringe am Boden schlagen abwechselnd aus, jede zweite Runde die anderen. */
    public static Move ridges(int cd, Elem el, int rounds, double arena, double band) {
        return move(cd, 8, 0, arena, el.rgb).dmg(1.1).rest(18).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(2); a.sound(SoundEvents.SAND_FALL, 1.6f, 0.4f); })
                .strike((a, k) -> {
                    int per = 28, s = k % per, par = (int) a.n + k / per;
                    if (k >= rounds * per) return false;
                    ServerLevel l = a.l();
                    if (s < 22 && s % 5 == 0) for (int b = par % 2; b * band < arena; b += 2) { Hits.circle(l, a.pos(), b * band + 0.2, a.dust()); Hits.circle(l, a.pos(), (b + 1) * band - 0.2, a.dust()); }
                    if (s == 23) {
                        a.sound(el.snd(), 1.6f, 0.5f);
                        for (int b = par % 2; b * band < arena; b += 2) for (int i = 0; i < 12 + b * 6; i++) {
                            Vec3 q = a.pos().add(ring(360.0 * i / (12 + b * 6), (b + 0.5) * band));
                            l.sendParticles(el.dust(), q.x, q.y + 0.5, q.z, 2, 0.4, 0.5, 0.4, 0);
                        }
                        for (LivingEntity e : Hits.round(a.t, a.pos(), arena, 3)) {
                            int b = (int) (far(e.position(), a.pos()) / band);
                            if (b % 2 == par % 2 && a.hit(e)) { el.touch(e); Hits.push(e, new Vec3(0, 0.45, 0)); }
                        }
                    }
                    return true;
                });
    }

    /** 17 Sturmwand: ab der Phase zieht sich ein Ring zu, draussen schneidet der Sand. */
    public static Ability stormWall(int phase, double r0, double r1, int seconds) {
        Vec3[] c = {null};
        long[] at = {0};
        return t -> {
            if (t.phase < phase) return;
            if (c[0] == null) { c[0] = t.mob.position(); at[0] = t.age; Effects.sound(t.level(), t.mob, SoundEvents.BREEZE_WHIRL, 2f, 0.4f); }
            if (t.age % 10 != 0) return;
            double r = Math.max(r1, r0 - (r0 - r1) * (t.age - at[0] - 60) / (seconds * 20.0));
            r = Math.min(r0, r);
            for (int i = 0; i < 40; i++) {
                Vec3 q = c[0].add(ring(i * 9 + t.age, r));
                t.level().sendParticles(Elem.SAND.dust(), q.x, q.y + 0.4 + i % 4 * 0.5, q.z, 1, 0.1, 0.2, 0.1, 0);
            }
            for (ServerPlayer p : Hits.players(t, r0 + 14)) if (far(p.position(), c[0]) > r + 0.4) { Hits.magic(t, p, 0.35); Hits.tug(p, Hits.flat(p.position(), c[0]).scale(0.25)); }
        };
    }

    // ════════════════════════ Spiegelarchiv ════════════════════════

    /** Kopie nur fuers Auge: ohne Werte, ohne Verzauberungen. */
    private static ItemStack husk(ItemStack s) {
        if (s.isEmpty()) return ItemStack.EMPTY;
        ItemStack c = new ItemStack(s.getItem());
        c.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (s.has(DataComponents.ITEM_MODEL)) c.set(DataComponents.ITEM_MODEL, s.get(DataComponents.ITEM_MODEL));
        if (s.has(DataComponents.DYED_COLOR)) c.set(DataComponents.DYED_COLOR, s.get(DataComponents.DYED_COLOR));
        if (s.hasFoil()) c.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return c;
    }

    /** Haltung, die zu einer Waffe passt: SWORD, HEAVY, SPEAR, SHOT, MAGIC. */
    static String style(ItemStack s) {
        GearItem g = s.isEmpty() ? null : GearData.read(s);
        if (g != null) switch (g.def().type) {
            case AXT, STREITKOLBEN: return "HEAVY";
            case SPEER, DREIZACK: return "SPEAR";
            case BOGEN, ARMBRUST: return "SHOT";
            case STAB, RELIKT: return "MAGIC";
            default: return "SWORD";
        }
        if (s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem) return "SHOT";
        if (s.is(ItemTags.SPEARS) || s.is(Items.TRIDENT)) return "SPEAR";
        if (s.is(ItemTags.AXES) || s.is(Items.MACE)) return "HEAVY";
        return "SWORD";
    }

    private static void mimic(Tracked t, ServerPlayer p, boolean armor) {
        String st = style(p.getMainHandItem());
        boolean changed = !st.equals(t.mem.put("stance", st));
        t.mob.setItemSlot(EquipmentSlot.MAINHAND, husk(p.getMainHandItem()));
        t.mob.setDropChance(EquipmentSlot.MAINHAND, 0f);
        if (armor) for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            t.mob.setItemSlot(s, husk(p.getItemBySlot(s)));
            t.mob.setDropChance(s, 0f);
        }
        if (armor && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            ItemStack skull = new ItemStack(Items.PLAYER_HEAD);
            skull.set(DataComponents.PROFILE, net.minecraft.world.item.component.ResolvableProfile.createResolved(p.getGameProfile()));
            t.mob.setItemSlot(EquipmentSlot.HEAD, skull);
        }
        if (changed) { zap(t.level(), mid(p), mid(t.mob), ParticleTypes.END_ROD); Effects.sound(t.level(), t.mob, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.2f); }
    }

    /** 18 Nachahmer: traegt Ruestung und Waffe seines Ziels und kaempft mit dessen Haltung. */
    public static Ability copycat(boolean armor) {
        return t -> {
            if (!t.mem.containsKey("stance")) t.mem.put("stance", "SWORD");
            if (t.age % 40 == 10 && t.targetPlayer() != null) mimic(t, t.targetPlayer(), armor);
        };
    }

    /** Beginnt in der Schwerthaltung (bis copyStrongest eine andere holt). */
    public static Ability unwritten() { return t -> { if (t.age == 1) t.mem.put("stance", "SWORD"); }; }

    /** 19 Haltung des staerksten Spielers annehmen. */
    public static Move copyStrongest(int cd, double r) {
        return move(cd, 24, 0, r, 0xC9D6FF).rest(8).blind()
                .begin(a -> {
                    int best = -1;
                    for (ServerPlayer p : Hits.players(a.t, r + 8)) { int s = GearScore.of(p); if (s > best) { best = s; a.o = p; } }
                    a.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.5f, 0.8f);
                })
                .wind((a, k) -> {
                    if (k % 4 != 0 || !(a.o instanceof ServerPlayer p) || p.isRemoved() || p.level() != a.mob().level()) return;
                    zap(a.l(), mid(p), mid(a.mob()), a.dust());
                    Hits.circle(a.l(), p.position(), 1.2, ParticleTypes.END_ROD);
                })
                .once(a -> {
                    if (!(a.o instanceof ServerPlayer p) || p.isRemoved()) return;
                    mimic(a.t, p, false);
                    Effects.burst(a.l(), mid(a.mob()), ParticleTypes.END_ROD, 24, 0.6, 0.1);
                });
    }

    /** Angriff nur in dieser Haltung. */
    public static Move stance(String s, Move m) { return m.when((t, e) -> s.equals(t.mem.get("stance"))); }

    /** 20 Tintenspur: schreibt den Weg des Ziels mit und laesst ihn dann in derselben Reihenfolge aufbrechen. */
    public static Move inkPath(int cd, int ticks, double r, Elem el) {
        return move(cd, 10, 2, 22, el.rgb).dmg(0.9).rest(10).free().blind()
                .begin(a -> a.sound(SoundEvents.BOOK_PAGE_TURN, 1.6f, 0.8f))
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    if (k % 5 == 0) {
                        Vec3 p = Hits.ground(a.l(), a.foe.position());
                        if (a.pts.isEmpty() || far(a.pts.get(a.pts.size() - 1), p) > 0.8) a.pts.add(p);
                        for (Vec3 q : a.pts) a.l().sendParticles(el.dust(), q.x, q.y + 0.1, q.z, 2, 0.3, 0, 0.3, 0);
                        if (k % 10 == 0) a.sound(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 0.8f, 1.4f);
                    }
                    if (k < ticks) return true;
                    List<Vec3> path = new ArrayList<>(a.pts);
                    double f = a.m.f;
                    for (Vec3 q : path) Hits.circle(a.l(), q, r, a.dust());
                    Hits.over(a.t, 3, path.size() + 5, i -> {
                        if (i < 5) return true;
                        Vec3 q = path.get(i - 5);
                        Effects.burst(a.l(), q.add(0, 0.5, 0), el.part(), 10, 0.4, 0.05);
                        Hits.sound(a.l(), q, SoundEvents.SQUID_SQUIRT, 0.9f, 1.2f);
                        for (LivingEntity e : Hits.round(a.t, q, r, 2)) if (a.t.ready("ink" + e.getId(), 9) && Hits.hit(a.t, e, f)) el.touch(e);
                        return true;
                    });
                    return false;
                });
    }

    /** 21 Lauert als Glitzern: aus der Ferne unsichtbar, erst nah oder beim Angriff zu sehen. */
    public static Ability shimmerHide(double r) {
        boolean[] on = {false};
        return t -> {
            if (t.age % 5 != 0) return;
            boolean hide = !Moves.busy(t) && !Moves.open(t) && Hits.nearest(t, r) == null;
            if (hide != on[0]) { on[0] = hide; vanish(t, hide); }
            if (hide && t.age % 10 == 0) Hits.dot(t.level(), ParticleTypes.END_ROD, t.mob.getX(), t.mob.getY() + 0.8, t.mob.getZ());
        };
    }

    /** 22 Splitterstrahl: ein Geschoss, das beim Aufprall in drei zurueckgeworfene Strahlen zerfaellt. */
    public static Move splitShot(int cd, Elem el, double speed) {
        return move(cd, 14, 3, 22, el.rgb).dmg(0.9).late(4)
                .begin(a -> a.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1.4f))
                .wind((a, k) -> { if (k % 3 == 0) { Vec3 m = Moves.muzzle(a); Effects.line(a.l(), m, Hits.ray(a.l(), m, a.dir, 20), a.dust(), 1.1); } })
                .once(a -> {
                    Vec3 m = Moves.muzzle(a), v = a.aim.add(0, a.foe != null ? a.foe.getBbHeight() * 0.6 : 1, 0).subtract(m).normalize().scale(speed);
                    double f = a.m.f;
                    Tracked t = a.t;
                    a.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 1.3f);
                    new Hits.Shot(t, m, v, f).trail(el.part()).life((int) (30 / speed)).on((x, e) -> el.touch(e)).boom(p -> {
                        Vec3 back = v.multiply(-1, 0, -1).normalize(), s = p.add(back.scale(0.5));
                        Hits.sound(t.level(), p, SoundEvents.GLASS_BREAK, 0.9f, 1.4f);
                        for (int i = -1; i <= 1; i++) new Hits.Shot(t, s, Hits.turn(back, 42 * i).scale(speed * 0.8), f * 0.6).trail(el.part()).life(24).go();
                    }).go();
                });
    }

    /** 23 Zerbrechende Klinge: harter Hieb, danach liegen Scherben. */
    public static Move brittle(int cd, double r, double deg) {
        return move(cd, 13, 0, r * 0.85, 0xBFE8FF).dmg(1.5).rest(16)
                .begin(a -> a.sound(SoundEvents.GLASS_PLACE, 1.2f, 0.7f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), deg, a.dust()); })
                .once(a -> {
                    a.sound(SoundEvents.GLASS_BREAK, 1.2f, 0.9f);
                    Hits.arc(a.l(), a.pos().add(0, 0.8, 0), a.dir, r + a.reach(), deg, ParticleTypes.END_ROD);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r + a.reach(), deg, 2.5)) if (a.hit(e)) Hits.knock(e, a.pos(), 0.4, 0.2);
                    for (int i = -1; i <= 1; i++) {
                        Vec3 c = Hits.free(a.l(), a.pos(), a.pos().add(Hits.turn(a.dir, 38 * i).scale(r)));
                        Parts.Prop p = Parts.prop(a.l(), c.add(0, 0.15, 0), Items.AMETHYST_SHARD, 0.8f, 110);
                        Hits.over(a.t, 5, 20, k -> {
                            if (k % 4 == 0) Hits.circle(a.l(), c, 0.8, Effects.dust(0xBFE8FF, 0.7f));
                            for (LivingEntity e : Hits.round(a.t, c, 0.8, 1)) if (a.t.ready("shard" + e.getId(), 15) && Hits.hit(a.t, e, 0.4)) Hits.effect(e, MobEffects.SLOWNESS, 30, 1);
                            if (k == 19) p.remove();
                            return true;
                        });
                    }
                });
    }

    /** 24 Klammert sich fest. Papier (blendet): Schleichen schuettelt es ab. Egel (saugt): nur Schlaege helfen. */
    public static Move cling(int cd, int ticks, boolean drain, int rgb) {
        return move(cd, 8, 0, 4, rgb).dmg(0.45).rest(20).blind().free()
                .begin(a -> a.sound(drain ? SoundEvents.SLIME_SQUISH : SoundEvents.BOOK_PAGE_TURN, 1f, 1.3f))
                .wind((a, k) -> { if (k % 3 == 0 && a.alive()) Hits.circle(a.l(), a.foe.position().add(0, 1, 0), 0.7, a.dust()); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    Mob m = a.mob();
                    if (a.o == null) {
                        if (k > 14) return false;
                        Vec3 d = mid(a.foe).subtract(mid(m));
                        if (d.length() > 1.5) { glide(m, d.normalize().scale(0.42)); return true; }
                        if (!a.hit(a.foe)) return false;
                        a.o = k;
                        a.n = m.getHealth();
                    }
                    Vec3 look = a.foe.getLookAngle().multiply(1, 0, 1);
                    look = look.lengthSqr() < 0.01 ? a.dir : look.normalize();
                    Vec3 hold = drain ? a.foe.position().add(0, 0.7, 0).subtract(look.scale(0.55)) : a.foe.getEyePosition().add(look.scale(0.6)).add(0, -0.3, 0);
                    m.teleportTo(hold.x, hold.y, hold.z);
                    m.setDeltaMovement(Vec3.ZERO);
                    if (m.getHealth() < a.n - 0.2 || !drain && a.foe.isShiftKeyDown()) {
                        glide(m, look.scale(drain ? -0.5 : 0.5).add(0, 0.2, 0));
                        Hits.stun(a.t, 30);
                        return false;
                    }
                    int s = k - (int) a.o;
                    if (s % 10 == 5) {
                        if (Hits.magic(a.t, a.foe, a.m.f) && drain) m.heal(m.getMaxHealth() * 0.08f);
                        if (!drain) Hits.effect(a.foe, MobEffects.BLINDNESS, 30, 0);
                        a.sound(drain ? SoundEvents.HONEY_DRINK.value() : SoundEvents.BOOK_PAGE_TURN, 0.8f, 1.2f);
                    }
                    return s < ticks;
                })
                .end(a -> { if (a.o != null) glide(a.mob(), a.dir.scale(-0.4).add(0, 0.25, 0)); });
    }

    /** 25 Doppelseite: helle Seite wirft Geschosse zurueck, dunkle Seite Nahkampf. Wechselt regelmaessig. */
    public static Ability twoFaces(int every) {
        return t -> {
            boolean light = t.age / every % 2 == 0;
            if (t.age == 1) gate(t, "faces", (x, src, am) -> {
                boolean shot = src.getDirectEntity() != src.getEntity();
                boolean bright = x.age / every % 2 == 0;
                if (shot != bright) return true;
                Effects.sound(x.level(), x.mob, SoundEvents.AMETHYST_BLOCK_HIT, 1.2f, 1.4f);
                Effects.burst(x.level(), mid(x.mob), ParticleTypes.ENCHANTED_HIT, 8, 0.4, 0.1);
                if (src.getEntity() instanceof LivingEntity le && Hits.prey(le) && x.ready("faces", 12)) {
                    if (shot) new Hits.Shot(x, mid(x.mob), mid(le).subtract(mid(x.mob)).normalize().scale(0.8), 0.7).trail(ParticleTypes.END_ROD).life(40).go();
                    else Hits.hit(x, le, 0.4);
                }
                return false;
            });
            if (t.age % 5 == 0) for (int i = 0; i < 3; i++) {
                Vec3 q = ring(t.age * 6 + i * 120, t.mob.getBbWidth() * 0.5 + 0.5);
                Hits.dot(t.level(), light ? ParticleTypes.END_ROD : ParticleTypes.SQUID_INK, t.mob.getX() + q.x, t.mob.getY() + 1, t.mob.getZ() + q.z);
            }
            if (t.age % every == 0) Effects.sound(t.level(), t.mob, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.8f, light ? 1.6f : 0.6f);
        };
    }

    /** 26 Nachbild: derselbe Hieb kommt eine Sekunde spaeter am selben Ort noch einmal. */
    public static Move echoSlash(int cd, double r, double deg) {
        return move(cd, 11, 0, r * 0.85, 0xB9A8FF).dmg(0.9).rest(8)
                .wind((a, k) -> { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), deg, a.dust()); })
                .once(a -> {
                    Vec3 c = a.pos(), d = a.dir;
                    double rr = r + a.reach(), f = a.m.f;
                    Hits.over(a.t, 1, 23, i -> {
                        if (i != 0 && i != 22) { if (i % 5 == 4) Hits.wedge(a.l(), c, d, rr, deg, ParticleTypes.WITCH); return true; }
                        Hits.sound(a.l(), c, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, i == 0 ? 0.9f : 1.5f);
                        Hits.arc(a.l(), c.add(0, 0.9, 0), d, rr, deg, i == 0 ? ParticleTypes.CRIT : ParticleTypes.WITCH);
                        for (LivingEntity e : Hits.sector(a.t, c, d, rr, deg, 2.5)) Hits.hit(a.t, e, f);
                        return true;
                    });
                });
    }

    /** 27 Ruhe: wer rennt, springt oder zuschlaegt, wird beworfen. */
    public static Move hush(int cd, int ticks, double r) {
        return move(cd, 22, 0, r, 0xF0F0FF).dmg(0.7).rest(12).still().blind()
                .begin(a -> a.sound(SoundEvents.BOOK_PUT, 2f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), r * k / a.total, a.dust()); for (ServerPlayer p : Hits.players(a.t, r)) Hits.dot(a.l(), ParticleTypes.SCULK_CHARGE_POP, p.getX(), p.getY() + 2.3, p.getZ()); } })
                .strike((a, k) -> {
                    if (k % 8 == 0) Hits.circle(a.l(), a.pos().add(0, 2.5, 0), 1.2, a.dust());
                    if (k % 4 == 0) for (ServerPlayer p : Hits.players(a.t, r)) {
                        if (!p.isSprinting() && !airborne(p) && !p.isSwinging() || !a.t.ready("hush" + p.getId(), 18)) continue;
                        a.sound(SoundEvents.VILLAGER_NO, 1.2f, 0.6f);
                        Vec3 s = p.position().add(0, 4.5, 0);
                        for (int i = 0; i < 2; i++) new Hits.Shot(a.t, s.add(ring(i * 180 + k, 1)), new Vec3(0, -0.5, 0), a.m.f).look(Items.BOOK, 0.6f).life(14).size(1.2).home(p, 0.25).go();
                    }
                    return k < ticks;
                });
    }

    /** 28 Gebrochener Strahl: trifft ein Prisma und faechert sich von dort in drei Farben auf. */
    public static Move refract(int cd, String prism, double len) {
        return move(cd, 24, 0, 24, 0xFFFFFF).dmg(1.1).rest(14).blind().late(6)
                .when((t, e) -> Hits.minionsLeft(t, prism))
                .begin(a -> { a.o = Hits.minionList(a.t, prism).get(a.rnd().nextInt(Hits.minions(a.t, prism))); a.sound(SoundEvents.BEACON_POWER_SELECT, 1.4f, 1.6f); })
                .wind((a, k) -> { if (k % 4 == 0 && a.o instanceof Tracked o && o.mob.isAlive()) fan(a, o, len, false); })
                .strike((a, k) -> {
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) return false;
                    if (k == 0) a.sound(SoundEvents.GUARDIAN_ATTACK, 1.4f, 1.3f);
                    if (k % 3 == 0) fan(a, o, len, true);
                    return k < 20;
                });
    }

    private static void fan(Act a, Tracked o, double len, boolean live) {
        Vec3 c = o.mob.position().add(0, 1, 0);
        zap(a.l(), mid(a.mob()), c, live ? ParticleTypes.END_ROD : a.dust());
        Vec3 d = Hits.flat(o.mob.position(), a.aim);
        int[] rgb = {0xFF4040, 0x40FF60, 0x4070FF};
        for (int i = 0; i < 3; i++) {
            Vec3 w = Hits.turn(d, -24 + 24 * i), e = Hits.ray(a.l(), c, w, len);
            Effects.line(a.l(), c, e, Effects.dust(rgb[i], live ? 1.6f : 0.7f), live ? 0.5 : 1.1);
            if (live) for (LivingEntity v : Hits.lane(a.t, o.mob.position(), w, e.distanceTo(c), 0.5, 2.4)) if (a.t.ready("refract" + v.getId(), 14) && a.hit(v)) Elem.LIGHT.touch(v);
        }
    }

    /** 29 Parade: wer ihn in der Haltung trifft, bekommt den Gegenhieb in den Ruecken. */
    public static Move riposte(int cd, int ticks, double r) {
        return move(cd, 12, 0, 6, 0xE8F0FF).dmg(1.5).rest(16).still()
                .begin(a -> a.sound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.2f, 0.8f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.circle(a.l(), a.pos(), 1 + a.reach(), a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) {
                        LivingEntity[] by = {null};
                        a.o = by;
                        gate(a.t, "riposte", (t, src, am) -> { if (by[0] == null && src.getEntity() instanceof LivingEntity le && Hits.prey(le)) by[0] = le; return false; });
                        Hits.glow(a.t, ticks);
                    }
                    LivingEntity hit = ((LivingEntity[]) a.o)[0];
                    if (hit == null) { if (k % 5 == 0) Hits.circle(a.l(), a.pos().add(0, 1, 0), 0.7 + a.reach(), ParticleTypes.ENCHANTED_HIT); return k < ticks; }
                    gate(a.t, "riposte", null);
                    Vec3 look = hit.getLookAngle().multiply(1, 0, 1);
                    Vec3 p = Hits.free(a.l(), hit.position(), hit.position().subtract((look.lengthSqr() < 0.01 ? a.dir : look.normalize()).scale(1.4 + a.reach())));
                    a.mob().teleportTo(p.x, p.y, p.z);
                    Vec3 d = Hits.flat(p, hit.position());
                    Moves.face(a.t, d);
                    a.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.5f);
                    double f = a.m.f;
                    Hits.over(a.t, 1, 12, i -> {
                        if (i < 11) { if (i % 3 == 0) Hits.wedge(a.l(), p, d, r + 1, 110, Effects.dust(0xE8F0FF, 1.1f)); return true; }
                        Hits.sound(a.l(), p, SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
                        for (LivingEntity e : Hits.sector(a.t, p, d, r + 1, 110, 2.5)) Hits.hit(a.t, e, f);
                        return false;
                    });
                    return false;
                })
                .end(a -> gate(a.t, "riposte", null));
    }

    /** 30 Schwarze Balken: Streifen werden geschwaerzt, danach die Streifen dazwischen. */
    public static Move redactLanes(int cd, int rounds, double half) {
        return move(cd, 8, 0, 24, 0x101018).dmg(1.2).rest(18).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(2); a.dir = Hits.turn(new Vec3(1, 0, 0), a.rnd().nextInt(8) * 22.5); a.foe = null; a.sound(SoundEvents.INK_SAC_USE, 1.6f, 0.6f); })
                .strike((a, k) -> {
                    int per = 30, s = k % per, par = (int) a.n + k / per;
                    if (k >= rounds * per) return false;
                    Vec3 side = Hits.turn(a.dir, 90);
                    for (int i = -4; i <= 4; i++) {
                        if (Math.floorMod(i, 2) != par % 2) continue;
                        Vec3 b = a.pos().add(side.scale(i * half * 2)).subtract(a.dir.scale(14));
                        if (s < 22 && s % 6 == 0) Hits.track(a.l(), b, a.dir, 28, half, Effects.dust(0x101018, 1.5f));
                        if (s == 23) for (int j = 0; j < 28; j += 2) a.l().sendParticles(ParticleTypes.SQUID_INK, b.x + a.dir.x * j, b.y + 0.5, b.z + a.dir.z * j, 3, half * 0.5, 0.4, half * 0.5, 0.01);
                    }
                    if (s == 23) {
                        a.sound(SoundEvents.GLOW_SQUID_SQUIRT, 1.6f, 0.5f);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), 18, 3)) {
                            int i = (int) Math.round(e.position().subtract(a.pos()).dot(side) / (half * 2));
                            if (Math.abs(i) <= 4 && Math.floorMod(i, 2) == par % 2 && a.hit(e)) Hits.effect(e, MobEffects.BLINDNESS, 50, 0);
                        }
                    }
                    return true;
                });
    }

    /** 31 Geschwaerzter Platz: mit dem Gegenstand, den man beim Bann haelt, kann man ihn eine Weile nicht verletzen. */
    public static Move banSlot(int cd, int ticks) {
        return move(cd, 26, 0, 24, 0x202028).dmg(0.5).rest(8).blind()
                .begin(a -> a.sound(SoundEvents.VILLAGER_WORK_LIBRARIAN, 1.6f, 0.6f))
                .wind((a, k) -> { if (k % 5 == 0) for (ServerPlayer p : Hits.players(a.t, 24)) Hits.circle(a.l(), p.position().add(0, 1.1, 0), 0.6, ParticleTypes.SQUID_INK); })
                .once(a -> {
                    Map<UUID, Integer> ban = new HashMap<>();
                    double f = a.m.f;
                    for (ServerPlayer p : Hits.players(a.t, 24)) {
                        ban.put(p.getUUID(), p.getInventory().getSelectedSlot());
                        Msg.actionbar(p, Msg.t("Platz " + (p.getInventory().getSelectedSlot() + 1) + " geschwärzt", ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
                    }
                    Tracked t = a.t;
                    gate(t, "ban", (x, src, am) -> {
                        if (!(src.getEntity() instanceof ServerPlayer p) || !Integer.valueOf(p.getInventory().getSelectedSlot()).equals(ban.get(p.getUUID()))) return true;
                        Effects.burst(x.level(), mid(x.mob), ParticleTypes.SQUID_INK, 8, 0.4, 0.02);
                        if (x.ready("ban" + p.getId(), 16)) Hits.hit(x, p, f);
                        return false;
                    });
                    Hits.over(t, 10, ticks / 10, i -> {
                        for (ServerPlayer p : Hits.players(t, 26)) if (Integer.valueOf(p.getInventory().getSelectedSlot()).equals(ban.get(p.getUUID()))) Hits.dot(t.level(), ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.2, p.getZ());
                        if (i >= ticks / 10 - 1) gate(t, "ban", null);
                        return true;
                    });
                });
    }

    /** 32 Brennglas: ein Lichtfleck jagt das Ziel. Ueber einem Prisma verbrennt er es. */
    public static Move burningGlass(int cd, int ticks, String prism) {
        return move(cd, 20, 0, 30, 0xFFF0A0).dmg(0.5).rest(12).blind()
                .begin(a -> a.sound(SoundEvents.BEACON_AMBIENT, 1.8f, 1.6f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.aim, 2.4 - 1.2 * k / a.total, a.dust()); zap(a.l(), top(a.mob()), a.aim, a.dust()); } })
                .strike((a, k) -> {
                    if (k == 0) a.from = a.aim;
                    if (a.alive()) { Vec3 d = a.foe.position().subtract(a.from).multiply(1, 0, 1); if (d.length() > 0.2) a.from = Hits.ground(a.l(), a.from.add(d.normalize().scale(0.17 + k * 0.0006))); }
                    if (k % 3 == 0) {
                        Effects.line(a.l(), top(a.mob()), a.from, ParticleTypes.END_ROD, 1.2);
                        Hits.fill(a.l(), a.from, 1.5, ParticleTypes.FLAME, 5);
                        Hits.circle(a.l(), a.from, 1.6, a.dust());
                    }
                    if (k % 8 == 0) {
                        for (LivingEntity e : Hits.round(a.t, a.from, 1.6, 2)) if (a.hit(e)) e.igniteForSeconds(2);
                        for (Tracked p : Hits.minionList(a.t, prism)) if (far(p.mob.position(), a.from) < 2.3) {
                            Effects.burst(a.l(), mid(p.mob), ParticleTypes.END_ROD, 30, 0.4, 0.2);
                            Hits.sound(a.l(), p.mob.position(), SoundEvents.GLASS_BREAK, 1.6f, 0.7f);
                            p.mob.kill(a.l());
                        }
                    }
                    return k < ticks;
                });
    }

    /** Nur das Brennglas (oder die Zeit) zerstoert es; Treffer prallen ab. */
    public static Ability hardened() {
        return t -> { if (t.age == 1) gate(t, "hard", (x, src, am) -> {
            Effects.sound(x.level(), x.mob, SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.6f);
            return false;
        }); };
    }

    /** 33 Lichtlabyrinth: ein Strahl laeuft ueber Prismen im Raum; der Weg wird gezeigt, dann brennt er. */
    public static Move lightMaze(int cd, int n, int rounds, double r) {
        return move(cd, 10, 0, 26, 0xD8E4FF).dmg(1.2).rest(18).still().blind()
                .begin(a -> {
                    double o = a.rnd().nextInt(360);
                    a.foe = null;
                    for (int i = 0; i < n; i++) {
                        Vec3 p = Hits.free(a.l(), a.pos(), a.pos().add(ring(o + 360.0 * i / n, r - 2 + a.rnd().nextDouble() * 3)));
                        a.pts.add(p);
                        a.props.add(Parts.prop(a.l(), p.add(0, 1.1, 0), Blocks.AMETHYST_BLOCK.defaultBlockState(), 0.7f, rounds * 60 + 60).spin(0.5f).glow(0xC9D6FF));
                    }
                    a.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.8f, 0.8f);
                })
                .strike((a, k) -> {
                    int per = 48, s = k % per;
                    if (k >= rounds * per) return false;
                    if (s == 0) {
                        List<Integer> order = new ArrayList<>();
                        for (int i = 0; i < n; i++) order.add(a.rnd().nextInt(order.size() + 1), i);
                        a.o = order;
                    }
                    @SuppressWarnings("unchecked") List<Integer> order = (List<Integer>) a.o;
                    boolean live = s >= 30;
                    if (s == 30) a.sound(SoundEvents.GUARDIAN_ATTACK, 1.6f, 0.9f);
                    if (live ? s % 3 == 0 : s % 5 == 0) {
                        Vec3 from = a.pos().add(0, 0.8, 0);
                        for (int i : order) {
                            Vec3 to = a.pts.get(i).add(0, 0.8, 0);
                            Effects.line(a.l(), from, to, live ? ParticleTypes.END_ROD : a.dust(), live ? 0.5 : 0.9);
                            if (live) for (LivingEntity e : Hits.lane(a.t, from.add(0, -0.8, 0), Hits.flat(from, to), far(from, to), 0.5, 2.4)) if (a.t.ready("maze" + e.getId(), 14) && a.hit(e)) Elem.LIGHT.touch(e);
                            from = to;
                        }
                    }
                    return true;
                });
    }

    /** 34 Spiegelpunkt: dein Spiegelbild auf der anderen Seite schiesst durch die Mitte auf dich. */
    public static Move mirrorPoint(int cd, double r) {
        return move(cd, 34, 0, 24, 0x9AD0FF).dmg(1.3).rest(16).still().blind()
                .begin(a -> a.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.6f, 1.3f))
                .wind((a, k) -> {
                    if (k < a.total - 9) { a.pts.clear(); for (ServerPlayer p : Hits.players(a.t, 22)) a.pts.add(p.position()); }
                    if (k % 4 == 0) for (Vec3 p : a.pts) {
                        Vec3 m = a.pos().scale(2).subtract(p);
                        m = new Vec3(m.x, p.y, m.z);
                        Hits.circle(a.l(), m, 1.4, ParticleTypes.END_ROD);
                        Hits.circle(a.l(), m, r, a.dust());
                        Effects.line(a.l(), m.add(0, 0.6, 0), p.add(0, 0.6, 0), a.dust(), 1.2);
                    }
                })
                .once(a -> {
                    a.sound(SoundEvents.GLASS_BREAK, 1.8f, 0.6f);
                    for (Vec3 p : a.pts) {
                        Vec3 m = a.pos().scale(2).subtract(p);
                        m = new Vec3(m.x, p.y, m.z);
                        Effects.burst(a.l(), m.add(0, 1, 0), ParticleTypes.END_ROD, 24, 0.6, 0.1);
                        Vec3 d = Hits.flat(m, p);
                        Effects.line(a.l(), m.add(0, 0.9, 0), p.add(d.scale(5)).add(0, 0.9, 0), ParticleTypes.END_ROD, 0.5);
                        for (LivingEntity e : Hits.round(a.t, m, r, 2.5)) if (a.t.ready("mirror" + e.getId(), 8)) a.hit(e);
                        for (LivingEntity e : Hits.lane(a.t, m, d, far(m, p) + 5, 0.7, 2.5)) if (a.t.ready("mirror" + e.getId(), 8)) a.hit(e);
                    }
                });
    }

    /** 35 Falsche Abbilder: sie halten die Waffe links. Trifft man das Original zuerst, zerspringen alle. */
    public static Move decoys(int cd, String echo, int n, int ticks) {
        return move(cd, 16, 0, 26, 0xD0D8FF).rest(6).blind()
                .when((t, e) -> Hits.minions(t, echo) == 0)
                .begin(a -> a.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.6f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), 3, ParticleTypes.END_ROD); })
                .once(a -> {
                    Vec3 c = a.alive() ? a.foe.position() : a.pos();
                    int me = a.rnd().nextInt(n + 1);
                    double off = a.rnd().nextInt(360);
                    Tracked t = a.t;
                    for (int i = 0; i <= n; i++) {
                        Vec3 p = Hits.free(a.l(), c, c.add(ring(off + 360.0 * i / (n + 1), 5.5)));
                        Effects.burst(a.l(), p.add(0, 1, 0), ParticleTypes.END_ROD, 20, 0.4, 0.05);
                        if (i == me) { a.mob().teleportTo(p.x, p.y, p.z); continue; }
                        Mob m = Hits.call(t, echo, p, 0.45);
                        if (m == null) continue;
                        ItemStack h = t.mob.getMainHandItem();
                        m.setItemSlot(EquipmentSlot.MAINHAND, h.copy());
                        m.setDropChance(EquipmentSlot.MAINHAND, 0f);
                        m.setLeftHanded(true);
                    }
                    float[] hp = {t.mob.getHealth()};
                    Hits.over(t, 4, ticks / 4, i -> {
                        List<Tracked> l = Hits.minionList(t, echo);
                        boolean found = t.mob.getHealth() < hp[0] - 0.5;
                        if (found || l.isEmpty() || i >= ticks / 4 - 1) {
                            for (Tracked o : l) { Effects.burst(o.level(), mid(o.mob), ParticleTypes.END_ROD, 20, 0.4, 0.1); Hits.sound(o.level(), o.mob.position(), SoundEvents.GLASS_BREAK, 1f, 1f); o.mob.discard(); }
                            if (found && !l.isEmpty()) Hits.stun(t, 50);
                            return false;
                        }
                        hp[0] = Math.max(hp[0], t.mob.getHealth());
                        return true;
                    });
                });
    }

    /** Abbild: springt bei jedem Treffer in Scherben und verletzt den, der zugeschlagen hat. */
    public static Ability shatterBack(double f) {
        return new Hits.OnDeath() {
            private boolean seen;
            @Override public void tick(Tracked t) { if (!seen) { seen = true; Hits.know(t); } }
            @Override public void died(Tracked t) {
                Vec3 c = t.mob.position();
                Hits.sound(t.level(), c, SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
                int[] i = {0};
                Tasks.repeat(1, 3, s -> {
                    Hits.circle(t.level(), c, 2, Effects.dust(0xD0E8FF, 1f));
                    if (i[0]++ < 3) return true;
                    Effects.burst(t.level(), c.add(0, 0.8, 0), ParticleTypes.CRIT, 24, 0.8, 0.2);
                    for (LivingEntity e : Hits.round(t, c, 2, 2.5)) Hits.hit(t, e, f);
                    return false;
                });
            }
        };
    }

    // ════════════════════════ Maskenzirkus ════════════════════════

    /** 36 Finte: der erste Hieb kommt nicht, der zweite schnell hinterher. */
    public static Move feint(int cd, double r, double deg) {
        return move(cd, 12, 0, r, 0xFFFFFF).dmg(1.2).rest(12)
                .begin(a -> a.sound(SoundEvents.PLAYER_ATTACK_WEAK, 1f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), deg, a.dust()); })
                .strike((a, k) -> {
                    if (k == 0) { a.sound(SoundEvents.VILLAGER_CELEBRATE, 1.2f, 1.6f); Hits.push(a.mob(), a.dir.scale(-0.35).add(0, 0.18, 0)); Effects.burst(a.l(), top(a.mob()), ParticleTypes.NOTE, 4, 0.3, 1); }
                    if (k < 9) return true;
                    if (k == 9) { if (a.alive()) a.aimAt(); Moves.face(a.t, a.dir); Hits.push(a.mob(), a.dir.scale(0.55).add(0, 0.05, 0)); }
                    if (k < 16) { if (k % 2 == 0) Hits.wedge(a.l(), a.pos(), a.dir, r + a.reach(), deg, Effects.dust(0xFF2040, 1.2f)); return true; }
                    Moves.swing(a.t);
                    a.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1f, 1.1f);
                    for (LivingEntity e : Hits.sector(a.t, a.pos(), a.dir, r + a.reach(), deg, 2.5)) if (a.hit(e)) Hits.knock(e, a.pos(), 0.5, 0.25);
                    return false;
                });
    }

    /** 37 Salto ueber das Ziel, wirft oben Messer nach unten. */
    public static Move somersault(int cd, int knives) {
        return move(cd, 8, 1.5, 8, 0xFF7AB8).dmg(0.7).rest(10).blind()
                .begin(a -> a.sound(SoundEvents.GOAT_LONG_JUMP, 1f, 1.5f))
                .wind((a, k) -> { if (k % 3 == 0 && a.alive()) Hits.circle(a.l(), a.foe.position(), 1, a.dust()); })
                .strike((a, k) -> {
                    if (!a.alive()) return false;
                    if (k == 0) { Vec3 d = a.foe.position().subtract(a.pos()).multiply(1, 0, 1); Hits.push(a.mob(), new Vec3(d.x * 0.19, 0.75, d.z * 0.19)); return true; }
                    if (k == 9) {
                        Vec3 s = mid(a.mob()), v = mid(a.foe).subtract(s).normalize();
                        for (int i = 0; i < knives; i++) new Hits.Shot(a.t, s, Hits.turn(v, knives == 1 ? 0 : -18 + 36.0 * i / (knives - 1)).scale(0.7), a.m.f).look(Items.IRON_NUGGET, 0.5f).trail(ParticleTypes.CRIT).life(26).go();
                        a.sound(SoundEvents.TRIDENT_THROW.value(), 1f, 1.6f);
                    }
                    if (k % 2 == 0) Hits.dot(a.l(), ParticleTypes.NOTE, a.pos().x, a.pos().y + 1, a.pos().z);
                    return k < 14 || !a.mob().onGround() && k < 34;
                });
    }

    /** 38 Huepfende Baelle: jeder Aufprall ist vorher markiert. */
    public static Move bounceBalls(int cd, int n, double spread, Elem el, Block look) {
        return move(cd, 14, 2, 16, el.rgb).dmg(0.8).late(4)
                .begin(a -> a.sound(SoundEvents.SLIME_JUMP, 1f, 1.3f))
                .wind((a, k) -> { if (k % 4 == 0) for (int i = 0; i < n; i++) Hits.track(a.l(), a.pos(), Hits.turn(a.dir, n == 1 ? 0 : -spread / 2 + spread * i / (n - 1)), 12, 0.3, a.dust()); })
                .once(a -> {
                    double f = a.m.f;
                    a.sound(SoundEvents.SNOWBALL_THROW, 1f, 0.7f);
                    for (int i = 0; i < n; i++) {
                        Vec3 d = Hits.turn(a.dir, n == 1 ? 0 : -spread / 2 + spread * i / (n - 1)), s = a.pos();
                        Parts.Prop p = Parts.prop(a.l(), Moves.muzzle(a), look.defaultBlockState(), 0.45f, 70).spin(1f);
                        Hits.over(a.t, 1, 53, k -> {
                            int hop = k / 13;
                            double q = k % 13 / 13.0;
                            Vec3 c = s.add(d.scale(1.2 + (hop + q) * 3.1));
                            Vec3 next = Hits.ground(a.l(), s.add(d.scale(1.2 + (hop + 1) * 3.1)));
                            if (k % 4 == 0) Hits.circle(a.l(), next, 1.3, el.dust());
                            p.move(new Vec3(c.x, s.y + 0.3 + Math.sin(q * Math.PI) * 2.2, c.z));
                            if (k > 0 && k % 13 == 0) splash(a.t, Hits.ground(a.l(), c), 1.4, f, el, 0.2);
                            if (k >= 52 || !Hits.clear(a.l(), s.add(0, 1, 0), c.add(0, 1, 0))) { p.remove(); return false; }
                            return true;
                        });
                    }
                });
    }

    /** 39 Faden: bei Treffern wird die Puppe zur Seite gerissen und wirbelt dann. */
    public static Ability jerk(int every, double r, double f) {
        return new Hits.OnHurt() {
            @Override public void tick(Tracked t) {
                if (t.age == 1) Hits.know(t);
                if (t.age % 8 == 0) Effects.line(t.level(), top(t.mob), top(t.mob).add(0, 3.5, 0), Effects.dust(0xE0E0E0, 0.5f), 0.5);
            }
            @Override public void hurt(Tracked t, DamageSource src, float amount) {
                if (!t.ready("jerk", every)) return;
                Vec3 d = Hits.turn(Hits.facing(t.mob), t.level().getRandom().nextBoolean() ? 90 : -90);
                Hits.push(t.mob, d.scale(0.8).add(0, 0.35, 0));
                Effects.sound(t.level(), t.mob, SoundEvents.CREAKING_TWITCH, 1.2f, 1.2f);
                Hits.over(t, 1, 15, i -> {
                    if (i < 14) { if (i % 4 == 0) Hits.circle(t.level(), t.mob.position(), r, Effects.dust(0xFFB0D0, 1f)); return true; }
                    Effects.sound(t.level(), t.mob, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.4f);
                    Hits.circle(t.level(), t.mob.position().add(0, 0.8, 0), r, ParticleTypes.CRIT);
                    for (LivingEntity e : Hits.round(t, t.mob.position(), r, 2)) Hits.hit(t, e, f);
                    return false;
                });
            }
        };
    }

    /** 40 Unsichtbare Wand: haelt Spieler und Geschosse auf; von der anderen Seite ist der Pantomime nicht zu treffen. */
    public static Move mimeWall(int cd, double width, int ticks) {
        return move(cd, 14, 1, 18, 0xF8F8FF).dmg(0.3).rest(6)
                .begin(a -> a.sound(SoundEvents.SHULKER_CLOSE, 1.2f, 0.7f))
                .wind((a, k) -> { if (k % 4 == 0) { Vec3 c = a.pos().add(a.dir.scale(1.6 + a.reach())), s = Hits.turn(a.dir, 90).scale(width / 2); Effects.line(a.l(), c.subtract(s).add(0, 0.2, 0), c.add(s).add(0, 0.2, 0), a.dust(), 0.5); } })
                .once(a -> {
                    Tracked t = a.t;
                    Vec3 dir = a.dir, c = a.pos().add(dir.scale(1.6 + a.reach())), side = Hits.turn(dir, 90);
                    double f = a.m.f;
                    gate(t, "wall", (x, src, am) -> {
                        Vec3 from = src.getEntity().position().subtract(c);
                        if (from.dot(dir) <= 0 || Math.abs(from.dot(side)) > width || x.mob.position().subtract(c).dot(dir) > 0) return true;
                        Effects.burst(x.level(), c.add(0, 1.2, 0), ParticleTypes.CRIT, 6, 0.6, 0.1);
                        Effects.sound(x.level(), x.mob, SoundEvents.GLASS_HIT, 1.2f, 0.7f);
                        return false;
                    });
                    Hits.over(t, 2, ticks / 2, i -> {
                        ServerLevel l = t.level();
                        if (i % 6 == 0) for (int e = -1; e <= 1; e += 2) Effects.line(l, c.add(side.scale(e * width / 2)), c.add(side.scale(e * width / 2)).add(0, 2.6, 0), ParticleTypes.END_ROD, 0.9);
                        for (ServerPlayer p : l.players()) {
                            if (!Hits.fighter(p)) continue;
                            Vec3 q = p.position().subtract(c);
                            if (Math.abs(q.dot(side)) > width / 2 + 0.2 || Math.abs(q.dot(dir)) > 0.55 || Math.abs(q.y) > 3) continue;
                            double away = q.dot(dir) >= 0 ? 1 : -1;
                            Hits.push(p, dir.scale(0.38 * away).add(0, Math.min(0.1, p.getKnownMovement().y), 0));
                            if (t.ready("wall" + p.getId(), 20)) { Hits.sound(l, p.position(), SoundEvents.GLASS_HIT, 1f, 0.6f); Hits.hit(t, p, f); }
                        }
                        for (Projectile p : l.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(width, 3, width), x -> x.getOwner() instanceof net.minecraft.world.entity.player.Player)) {
                            Vec3 q = p.position().subtract(c);
                            Vec3 v = p.getDeltaMovement();
                            if (Math.abs(q.dot(side)) < width / 2 && Math.abs(q.dot(dir)) < 1.2 && v.dot(dir) < -0.1) { p.setDeltaMovement(v.scale(-0.2)); p.needsSync = true; }
                        }
                        if (i >= ticks / 2 - 1) gate(t, "wall", null);
                        return true;
                    });
                });
    }

    /** 41 Ballon: platzt beim Tod. 0 rot (Knall), 1 blau (hebt hoch), 2 gruen (heilt die anderen). */
    public static Ability pop(int kind, double r) {
        return new Hits.OnDeath() {
            private boolean seen;
            @Override public void tick(Tracked t) { if (!seen) { seen = true; Hits.know(t); } }
            @Override public void died(Tracked t) {
                Vec3 c = Hits.ground(t.level(), t.mob.position());
                Elem el = kind == 0 ? Elem.FIRE : kind == 1 ? Elem.WATER : Elem.ACID;
                Hits.sound(t.level(), c, SoundEvents.CREEPER_PRIMED, 1f, 1.6f);
                int[] i = {0};
                Tasks.repeat(1, 3, s -> {
                    Hits.circle(t.level(), c, r, el.dust());
                    if (i[0]++ < 4) return true;
                    Hits.sound(t.level(), c, SoundEvents.FIREWORK_ROCKET_BLAST, 1.4f, 1.4f);
                    Effects.burst(t.level(), c.add(0, 1, 0), el.dust(), 40, r / 3, 0);
                    if (kind == 2) { for (Tracked o : Hits.allies(t, r * 2)) if (o != t) { o.mob.heal(o.mob.getMaxHealth() * 0.25f); Effects.burst(o.level(), mid(o.mob), ParticleTypes.HEART, 4, 0.3, 0); } return false; }
                    for (LivingEntity e : Hits.round(t, c, r, 4)) {
                        Hits.hit(t, e, kind == 0 ? 1.1 : 0.4);
                        if (kind == 1) { Hits.push(e, new Vec3(0, 1.0, 0)); Hits.effect(e, MobEffects.LEVITATION, 22, 1); } else Hits.knock(e, c, 0.9, 0.4);
                    }
                    return false;
                });
            }
        };
    }

    /** 42 Feuerreifen: faellt um das Ziel, brennt am Rand und zieht sich zusammen. */
    public static Move hoop(int cd, double r, int ticks) {
        return move(cd, 18, 2, 18, 0xFF8A1A).dmg(0.7).late(2)
                .begin(a -> a.sound(SoundEvents.FIRECHARGE_USE, 1.2f, 1.2f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust()); })
                .once(a -> {
                    Vec3 c = Hits.ground(a.l(), a.aim);
                    double f = a.m.f;
                    Hits.over(a.t, 2, ticks / 2, i -> {
                        double rr = r * (1 - 0.7 * i / (ticks / 2.0));
                        if (i % 2 == 0) Hits.circle(a.l(), c, rr, ParticleTypes.FLAME);
                        for (LivingEntity e : Hits.round(a.t, c, rr + 0.6, 1.0)) {
                            if (Math.abs(far(e.position(), c) - rr) < 0.45 && a.t.ready("hoop" + e.getId(), 14) && Hits.hit(a.t, e, f)) e.igniteForSeconds(2);
                        }
                        if (i < ticks / 2 - 1) return true;
                        Hits.blast(a.t, c, rr + 0.8, f, 0.5);
                        return false;
                    });
                });
    }

    /** 43 Wirft einen Verbuendeten (oder ein Fass) auf das Ziel. */
    public static Move hurl(int cd, double r, Block barrel) {
        return move(cd, 18, 4, 18, 0xC08040).dmg(1.2).late(0)
                .begin(a -> {
                    for (Tracked o : Hits.allies(a.t, 8)) if (!o.spec.boss && !o.spec.elite && !o.mob.isNoAi()) a.o = o;
                    a.sound(SoundEvents.IRON_GOLEM_ATTACK, 1.2f, 0.6f);
                })
                .wind((a, k) -> {
                    if (a.o instanceof Tracked o && o.mob.isAlive()) { stunSteady(o, 6); Vec3 h = top(a.mob()); o.mob.teleportTo(h.x, h.y, h.z); o.mob.setDeltaMovement(Vec3.ZERO); }
                    if (k % 4 == 0) Hits.circle(a.l(), a.aim, r, a.dust());
                })
                .once(a -> {
                    Vec3 s = top(a.mob()), c = Hits.ground(a.l(), a.aim);
                    double f = a.m.f;
                    a.sound(SoundEvents.SNOW_GOLEM_SHOOT, 1.2f, 0.5f);
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) {
                        arc(a.t, s, c, 18, 2.5, Parts.prop(a.l(), s, barrel.defaultBlockState(), 0.8f, 40).spin(0.9f), r, a.dust(), () -> Hits.blast(a.t, c, r, f, 0.6));
                        return;
                    }
                    Hits.over(a.t, 1, 17, i -> {
                        if (!o.mob.isAlive()) return false;
                        double q = i / 16.0;
                        Vec3 p = s.add(c.subtract(s).scale(q)).add(0, Math.sin(q * Math.PI) * 2.5, 0);
                        o.mob.teleportTo(p.x, p.y + (i == 16 ? 0.1 : 0), p.z);
                        o.mob.setDeltaMovement(Vec3.ZERO);
                        o.mob.fallDistance = 0;
                        stunSteady(o, 6);
                        if (i % 4 == 0) Hits.circle(a.l(), c, r, Effects.dust(0xC08040, 1.1f));
                        if (i < 16) return true;
                        Hits.blast(a.t, c, r, f, 0.7);
                        return false;
                    });
                });
    }

    /** 44 Hantel: rollt hin und kommt auf derselben Bahn zurueck. */
    public static Move barbell(int cd, double len) {
        return move(cd, 16, 3, len, 0x707070).dmg(1.1).rest(14).late(4)
                .begin(a -> a.sound(SoundEvents.ANVIL_PLACE, 1f, 0.6f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.track(a.l(), a.pos(), a.dir, len, 1.2, a.dust()); })
                .once(a -> {
                    Vec3 s = a.pos(), d = a.dir, side = Hits.turn(d, 90);
                    double f = a.m.f, reach = Math.max(2, Hits.ray(a.l(), s.add(0, 0.8, 0), d, len).distanceTo(s.add(0, 0.8, 0)) - 0.5);
                    Parts.Prop x = Parts.prop(a.l(), s, Blocks.NETHERITE_BLOCK.defaultBlockState(), 0.9f, 80).spin(1f), y = Parts.prop(a.l(), s, Blocks.NETHERITE_BLOCK.defaultBlockState(), 0.9f, 80).spin(1f);
                    Hits.over(a.t, 1, 57, i -> {
                        double q = i <= 28 ? i / 28.0 : (56 - i) / 28.0;
                        Vec3 c = s.add(d.scale(reach * Math.sin(q * Math.PI / 2)));
                        x.move(c.add(side.scale(0.9)).add(0, 0.5, 0));
                        y.move(c.subtract(side.scale(0.9)).add(0, 0.5, 0));
                        if (i % 2 == 0) Effects.line(a.l(), c.add(side.scale(0.9)).add(0, 0.5, 0), c.subtract(side.scale(0.9)).add(0, 0.5, 0), ParticleTypes.CRIT, 0.4);
                        if (i == 29) Hits.sound(a.l(), c, SoundEvents.ANVIL_LAND, 1f, 0.7f);
                        if (i % 2 == 0) for (LivingEntity e : Hits.round(a.t, c, 1.4, 1.2)) if (a.t.ready("bar" + (i > 28) + e.getId(), 40) && Hits.hit(a.t, e, f)) Hits.push(e, d.scale(i <= 28 ? 0.6 : -0.6).add(0, 0.35, 0));
                        if (i >= 56) { x.remove(); y.remove(); return false; }
                        return true;
                    });
                });
    }

    /** 45 Gebruell: schleudert alle fort, nur ganz nah ist man sicher. */
    public static Move roar(int cd, double near, double r) {
        return move(cd, 26, 0, r, 0xFFB020).dmg(1.1).rest(14).still()
                .begin(a -> a.sound(SoundEvents.POLAR_BEAR_WARNING, 1.6f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), near + a.reach(), ParticleTypes.HAPPY_VILLAGER); Hits.circle(a.l(), a.pos(), r - (r - near) * k / a.total, a.dust()); } })
                .once(a -> {
                    a.sound(SoundEvents.RAVAGER_ROAR, 2f, 0.6f);
                    Effects.burst(a.l(), mid(a.mob()), ParticleTypes.SONIC_BOOM, 1, 0, 0);
                    for (LivingEntity e : Hits.round(a.t, a.pos(), r, 3)) if (far(e.position(), a.pos()) > near + a.reach() + 0.2 && a.hit(e)) { Hits.knock(e, a.pos(), 1.4, 0.4); Hits.effect(e, MobEffects.WEAKNESS, 80, 0); Hits.effect(e, MobEffects.SLOWNESS, 40, 1); }
                });
    }

    /** 46 Liebespaar: der schwaechere Partner ist geschuetzt, also gleichmaessig verletzen. Der Faden zwischen ihnen schneidet. */
    public static Ability duet(String partner, int back) {
        long[] gone = {-1};
        return t -> {
            if (t.age == 2) {
                Hits.call(t, partner, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 90).scale(3)), 1.0);
                gate(t, "duet", (x, src, am) -> even(x, partner(x, partner)));
            }
            if (t.age % 5 != 0 || t.age < 5) return;
            Tracked o = partner(t, partner);
            if (o == null) {
                if (gone[0] < 0) { gone[0] = t.age; Hits.stun(t, 60); }
                if (t.age - gone[0] > back) { gone[0] = -1; Hits.call(t, partner, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 90).scale(3)), 1.0); Effects.sound(t.level(), t.mob, SoundEvents.NOTE_BLOCK_HARP.value(), 1.6f, 1.6f); }
                return;
            }
            gone[0] = -1;
            if (o.age < 8) gate(o, "duet", (x, src, am) -> even(x, t.mob.isAlive() ? t : null));
            Vec3 p = mid(t.mob), q = mid(o.mob);
            double len = far(p, q);
            Effects.line(t.level(), p, q, Effects.dust(0xFF2060, 0.9f), 0.7);
            if (t.age % 10 == 0) for (Tracked w : List.of(t, o)) if (!even(w, w == t ? o : t)) Effects.burst(w.level(), top(w.mob), ParticleTypes.HEART, 1, 0.2, 0);
            if (len > 3) for (LivingEntity e : Hits.lane(t, t.mob.position(), Hits.flat(p, q), len, 0.35, 2.4)) if (t.ready("thread" + e.getId(), 25)) Hits.hit(t, e, 0.45);
        };
    }

    private static Tracked partner(Tracked t, String id) { List<Tracked> l = Hits.minionList(t, id); return l.isEmpty() ? null : l.get(0); }
    private static boolean even(Tracked x, Tracked o) { return o == null || !o.mob.isAlive() || x.hpFrac() > o.hpFrac() - 0.2; }

    /** 47 Stelldichein: beide laufen aufeinander zu. Steht jemand dazwischen, sind sie betaeubt, sonst heilen sie. */
    public static Move rendezvous(int cd, String partner, double heal) {
        return move(cd, 16, 0, 40, 0xFF5AA0).rest(12).blind().below(0.95)
                .when((t, e) -> { Tracked o = partner(t, partner); return o != null && o.mob.distanceTo(t.mob) > 5; })
                .begin(a -> { a.o = partner(a.t, partner); a.sound(SoundEvents.NOTE_BLOCK_HARP.value(), 1.8f, 0.8f); })
                .wind((a, k) -> { if (k % 4 == 0 && a.o instanceof Tracked o) zap(a.l(), mid(a.mob()), mid(o.mob), ParticleTypes.HEART); })
                .strike((a, k) -> {
                    if (!(a.o instanceof Tracked o) || !o.mob.isAlive()) return false;
                    stunSteady(o, 4);
                    Vec3 d = o.mob.position().subtract(a.pos());
                    if (k % 8 == 0) { zap(a.l(), mid(a.mob()), mid(o.mob), ParticleTypes.HEART); a.sound(SoundEvents.NOTE_BLOCK_HARP.value(), 1.4f, 0.8f + k * 0.01f); }
                    for (ServerPlayer p : Hits.players(a.t, 16)) {
                        if (k < 10 || d.horizontalDistance() > 7 || !Hits.inLane(a.pos(), Hits.flat(a.pos(), o.mob.position()), d.horizontalDistance(), 0.8, p.position())) continue;
                        a.sound(SoundEvents.VILLAGER_NO, 1.6f, 0.7f);
                        Hits.stun(o, 80);
                        Hits.stun(a.t, 80);
                        return false;
                    }
                    if (d.horizontalDistance() > 2.2) {
                        Vec3 n = d.multiply(1, 0, 1).normalize().scale(0.16);
                        Hits.push(a.mob(), n.add(0, Math.min(0, a.mob().getDeltaMovement().y), 0));
                        Hits.push(o.mob, n.scale(-1).add(0, Math.min(0, o.mob.getDeltaMovement().y), 0));
                        return k < 90;
                    }
                    for (Tracked w : List.of(a.t, o)) { w.mob.heal((float) (w.mob.getMaxHealth() * heal)); Effects.burst(w.level(), mid(w.mob), ParticleTypes.HEART, 14, 0.5, 0); }
                    return false;
                });
    }

    /** 48 Nachspielen: vier Felder leuchten und klingen der Reihe nach; in derselben Reihenfolge ist danach nur dieses Feld sicher. */
    public static Move simon(int cd, int rounds, double r) {
        int[] rgb = {0xFF3030, 0x30C0FF, 0x40E050, 0xFFD030};
        float[] tone = {0.7f, 0.95f, 1.2f, 1.6f};
        return move(cd, 12, 0, 24, 0xFFFFFF).dmg(1.4).rest(20).still().blind()
                .begin(a -> { int[] q = new int[rounds]; for (int i = 0; i < rounds; i++) q[i] = i == 0 ? a.rnd().nextInt(4) : (q[i - 1] + 1 + a.rnd().nextInt(3)) % 4; a.o = q; a.sound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1.6f, 1f); })
                .strike((a, k) -> {
                    int[] q = (int[]) a.o;
                    ServerLevel l = a.l();
                    int show = 18, hit = 38, at = k - rounds * show - 14;
                    if (at < 0) {
                        if (k % 6 == 0) { Effects.line(l, a.pos().add(-r, 0.2, 0), a.pos().add(r, 0.2, 0), ParticleTypes.WHITE_SMOKE, 1.4); Effects.line(l, a.pos().add(0, 0.2, -r), a.pos().add(0, 0.2, r), ParticleTypes.WHITE_SMOKE, 1.4); }
                        int i = k / show;
                        if (i < rounds && k % show < 13) {
                            if (k % show == 0) a.sound(SoundEvents.NOTE_BLOCK_PLING.value(), 2f, tone[q[i]]);
                            if (k % 3 == 0) quad(l, a.pos(), r, q[i], Effects.dust(rgb[q[i]], 1.8f), 26);
                        }
                        return true;
                    }
                    int i = at / hit, s = at % hit;
                    if (i >= rounds) return false;
                    if (s == 0) a.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 2f, 0.6f + i * 0.2f);
                    if (s % 10 == 0 && s < 30) Hits.circle(l, a.pos(), r, Effects.dust(0xFFFFFF, 1f + s * 0.03f));
                    if (s == 32) {
                        a.sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2f, 0.6f);
                        for (int z = 0; z < 4; z++) if (z != q[i]) quad(l, a.pos(), r, z, ParticleTypes.FLAME, 24);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), r, 3)) if (quadOf(e.position().subtract(a.pos())) != q[i]) a.hit(e);
                    }
                    return true;
                });
    }

    private static int quadOf(Vec3 d) { return (d.x >= 0 ? 0 : 1) + (d.z >= 0 ? 0 : 2); }

    private static void quad(ServerLevel l, Vec3 c, double r, int q, ParticleOptions p, int n) {
        for (int i = 0; i < n; i++) {
            double x = l.getRandom().nextDouble() * r * 0.9 * (q % 2 == 0 ? 1 : -1), z = l.getRandom().nextDouble() * r * 0.9 * (q < 2 ? 1 : -1);
            Hits.dot(l, p, c.x + x, c.y + 0.25, c.z + z);
        }
    }

    /** Masken: Farbe, Block und Name. */
    private static final int[] MASK_RGB = {0xFFD030, 0x3080FF, 0xE02020, 0xF8F8F8, 0xA040E0};
    private static final String[] MASK_NAME = {"Maske des Lachens", "Maske der Tränen", "Maske des Zorns", "Maske des Schweigens", "Maske des Stolzes"};
    private static final net.minecraft.world.item.DyeColor[] MASK_DYE = {net.minecraft.world.item.DyeColor.YELLOW, net.minecraft.world.item.DyeColor.BLUE, net.minecraft.world.item.DyeColor.RED, net.minecraft.world.item.DyeColor.WHITE, net.minecraft.world.item.DyeColor.PURPLE};

    /**
     * 49 Masken: jede aendert die Regel, waehrend der Kampf weitergeht. 0 Lachen (nicht springen),
     * 1 Traenen (nicht stehen bleiben), 2 Zorn (nur von hinten verletzbar), 3 Schweigen (nicht angreifen),
     * 4 Stolz (ansehen). Ab Phase 4 wechseln sie ohne Pause.
     */
    public static Ability masks(int every, int ticks, double f) {
        int[] kind = {-1, -1};
        long[] end = {0, 160};
        Parts.Prop[] prop = {null};
        Map<UUID, Vec3> last = new HashMap<>();
        return t -> {
            ServerLevel l = t.level();
            if (kind[0] < 0) {
                if (t.age < end[1]) return;
                int n = Math.min(5, 2 + t.phase);
                do kind[0] = l.getRandom().nextInt(n); while (kind[0] == kind[1]);
                kind[1] = kind[0];
                end[0] = t.age + 30 + ticks;
                last.clear();
                prop[0] = Parts.prop(l, top(t.mob).add(0, 0.4, 0), Blocks.CONCRETE.pick(MASK_DYE[kind[0]]).defaultBlockState(), 0.7f, ticks + 60).spin(0.6f).glow(MASK_RGB[kind[0]]);
                Effects.sound(l, t.mob, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1.8f, 0.8f + kind[0] * 0.15f);
                for (ServerPlayer p : Hits.players(t, 32)) Msg.actionbar(p, Msg.t(MASK_NAME[kind[0]], ChatFormatting.BOLD).withStyle(s -> s.withColor(MASK_RGB[kind[0]])));
                return;
            }
            int k = kind[0];
            prop[0].move(top(t.mob).add(0, 0.4, 0));
            long left = end[0] - t.age;
            if (t.age % 10 == 0) Hits.circle(l, t.mob.position(), t.mob.getBbWidth() * 0.5 + 0.8, Effects.dust(MASK_RGB[k], 1.3f));
            if (left > ticks) return;
            if (left == ticks && (k == 2 || k == 3)) gate(t, "mask", (x, src, am) -> {
                if (k == 2) {
                    Vec3 to = src.getEntity().position().subtract(x.mob.position()).multiply(1, 0, 1);
                    if (to.lengthSqr() < 0.04 || Hits.angle(Hits.facing(x.mob), to) > 100) return true;
                }
                Effects.sound(x.level(), x.mob, SoundEvents.SHIELD_BLOCK.value(), 1f, 1.3f);
                if (src.getEntity() instanceof LivingEntity le && Hits.prey(le) && x.ready("mask" + le.getId(), 18)) { Hits.hit(x, le, f * (k == 3 ? 1 : 0.5)); Effects.burst(x.level(), mid(le), Effects.dust(MASK_RGB[k], 1.4f), 14, 0.4, 0); }
                return false;
            });
            if (left <= 0) {
                gate(t, "mask", null);
                prop[0].remove();
                kind[0] = -1;
                end[1] = t.age + (t.phase >= 4 ? 10 : every);
                return;
            }
            if (t.age % 4 != 0 || k == 2 || k == 3) return;
            for (ServerPlayer p : Hits.players(t, 28)) {
                boolean bad = switch (k) {
                    case 0 -> airborne(p);
                    case 1 -> { Vec3 o = t.age % 12 == 0 ? last.put(p.getUUID(), p.position()) : null; yield o != null && o.distanceToSqr(p.position()) < 0.16; }
                    default -> t.age % 20 == 0 && p.getLookAngle().dot(mid(t.mob).subtract(p.getEyePosition()).normalize()) < 0.5;
                };
                if (bad && t.ready("mask" + p.getId(), 22) && Hits.hit(t, p, f)) Effects.burst(l, mid(p), Effects.dust(MASK_RGB[k], 1.4f), 16, 0.4, 0);
            }
        };
    }

    /** 50 Publikum: wirft Tomaten auf Spieler, ab und zu eine Rose, die heilt, wenn man darin steht. */
    public static Ability audience(int phase, int every, double f) {
        Vec3[] home = {null};
        return t -> {
            if (home[0] == null) home[0] = t.mob.position();
            if (t.phase < phase || t.age % every != 0) return;
            List<ServerPlayer> ps = Hits.players(t, 28);
            if (ps.isEmpty()) return;
            ServerLevel l = t.level();
            ServerPlayer p = ps.get(l.getRandom().nextInt(ps.size()));
            boolean rose = l.getRandom().nextInt(5) == 0;
            Vec3 s = Hits.ray(l, home[0].add(0, 3, 0), ring(l.getRandom().nextInt(360), 1), 16);
            Vec3 c = rose ? Hits.free(l, p.position(), p.position().add(ring(l.getRandom().nextInt(360), 4))) : Hits.ground(l, p.position());
            Hits.sound(l, s, rose ? SoundEvents.VILLAGER_CELEBRATE : SoundEvents.VILLAGER_NO, 1.4f, 1.2f);
            Parts.Prop prop = rose ? Parts.prop(l, s, Items.POPPY, 0.8f, 60) : Parts.prop(l, s, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState(), 0.35f, 60).spin(1f);
            arc(t, s, c, 26, 3, prop, rose ? 1.3 : 1.6, rose ? ParticleTypes.HAPPY_VILLAGER : Effects.dust(0xE02020, 1.1f), () -> {
                if (!rose) { splash(t, c, 1.6, f, Elem.BLOOD, 0); return; }
                for (ServerPlayer q : Hits.players(t, 40)) if (far(q.position(), c) < 1.6) { q.heal(q.getMaxHealth() * 0.12f); Effects.burst(l, mid(q), ParticleTypes.HEART, 6, 0.3, 0); }
            });
        };
    }

    /** 51 Verfolgerlicht: langsamer Scheinwerfer je Spieler; wer darin bleibt, verbrennt. */
    public static Move spotlight(int cd, int ticks, double r) {
        return move(cd, 18, 0, 26, 0xFFF4C0).dmg(0.5).rest(10).free().blind()
                .begin(a -> a.sound(SoundEvents.COPPER_BULB_TURN_ON, 1.8f, 0.7f))
                .once(a -> {
                    Tracked t = a.t;
                    double f = a.m.f;
                    for (ServerPlayer p : Hits.players(t, 26)) {
                        Vec3[] c = {p.position()};
                        Hits.over(t, 2, ticks / 2, i -> {
                            if (!Hits.fighter(p) || p.level() != t.mob.level()) return false;
                            Vec3 d = p.position().subtract(c[0]).multiply(1, 0, 1);
                            if (i > 8 && d.length() > 0.3) c[0] = Hits.ground(t.level(), c[0].add(d.normalize().scale(Math.min(0.28, d.length()))));
                            if (i % 2 == 0) { Hits.circle(t.level(), c[0], r, Effects.dust(0xFFF4C0, 1.3f)); Effects.line(t.level(), c[0].add(0, 6, 0), c[0], ParticleTypes.WAX_OFF, 1.5); }
                            if (i > 10 && i % 5 == 0) for (LivingEntity e : Hits.round(t, c[0], r, 2.5)) if (Hits.hit(t, e, f)) Elem.LIGHT.touch(e);
                            return true;
                        });
                    }
                });
    }

    /** 52 Vorhang: eine Raumhaelfte faellt zu, dann die andere. */
    public static Move curtain(int cd, int rounds, double r) {
        return move(cd, 8, 0, 24, 0xC01030).dmg(1.5).rest(18).still().blind()
                .begin(a -> { a.dir = ring(a.rnd().nextInt(4) * 45, 1); a.foe = null; a.sound(SoundEvents.WOOL_PLACE, 2f, 0.5f); })
                .strike((a, k) -> {
                    int per = 36, s = k % per;
                    if (k >= rounds * per) return false;
                    Vec3 d = k / per % 2 == 0 ? a.dir : a.dir.scale(-1), side = Hits.turn(d, 90);
                    if (s < 28 && s % 4 == 0) {
                        Effects.line(a.l(), a.pos().subtract(side.scale(r)).add(0, 0.3, 0), a.pos().add(side.scale(r)).add(0, 0.3, 0), ParticleTypes.END_ROD, 1.2);
                        for (int i = 0; i < 34; i++) { Vec3 q = a.pos().add(d.scale(a.rnd().nextDouble() * r)).add(side.scale((a.rnd().nextDouble() * 2 - 1) * r)); Hits.dot(a.l(), a.dust(), q.x, q.y + 3.2 - 3.0 * s / 28, q.z); }
                    }
                    if (s == 30) {
                        a.sound(SoundEvents.WOOL_FALL, 2f, 0.4f);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), r, 4)) if (e.position().subtract(a.pos()).dot(d) > 0.2 && a.hit(e)) Hits.effect(e, MobEffects.BLINDNESS, 40, 0);
                    }
                    return true;
                });
    }

    /** 53 Marionette: Faeden heben alle an; wer sich duckt, schneidet sie durch. */
    public static Move strings(int cd, double r) {
        return move(cd, 28, 0, r, 0xE8E8E8).dmg(1.2).rest(14).still().blind()
                .begin(a -> a.sound(SoundEvents.SPIDER_STEP, 1.8f, 0.5f))
                .wind((a, k) -> { if (k % 3 == 0) for (ServerPlayer p : Hits.players(a.t, r)) for (int i = 0; i < 4; i++) { Vec3 q = ring(i * 90, 0.4); Effects.line(a.l(), p.position().add(q.x, 4.5 - 3.5 * k / a.total, q.z), p.position().add(q.x, 4.5, q.z), a.dust(), 0.6); } })
                .once(a -> {
                    double f = a.m.f;
                    for (ServerPlayer p : Hits.players(a.t, r)) {
                        if (p.isShiftKeyDown()) { Effects.burst(a.l(), top(p), ParticleTypes.CRIT, 12, 0.3, 0.2); continue; }
                        Hits.push(p, new Vec3(0, 0.9, 0));
                        Hits.effect(p, MobEffects.LEVITATION, 16, 2);
                        Hits.after(a.t, 24, () -> { if (Hits.fighter(p) && p.level() == a.mob().level()) { Hits.push(p, new Vec3(0, -0.9, 0)); Hits.hit(a.t, p, f); Hits.sound(a.l(), p.position(), SoundEvents.GENERIC_BIG_FALL, 1.2f, 0.7f); } });
                    }
                });
    }

    // ════════════════════════ Walkadaver ════════════════════════

    /** 54 Sog und Gegensog: drueckt erst weg, zieht dann heran und schlaegt zu. */
    public static Move undertow(int cd, double r) {
        return move(cd, 14, 0, r, 0x3A8AA8).dmg(1.0).rest(12)
                .begin(a -> a.sound(SoundEvents.GENERIC_SPLASH, 1.2f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) Hits.circle(a.l(), a.pos(), r, a.dust()); })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k == 0) { Hits.circle(l, a.pos(), r * 0.6, ParticleTypes.SPLASH); for (LivingEntity e : Hits.round(a.t, a.pos(), r, 2.5)) Hits.knock(e, a.pos(), 0.5, 0.15); }
                    if (k > 8 && k < 24 && k % 3 == 0) {
                        Hits.circle(l, a.pos(), r * (24 - k) / 16.0 + 1, ParticleTypes.BUBBLE_POP);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), r * 1.3, 2.5)) Hits.tug(e, Hits.flat(e.position(), a.pos()).scale(0.2));
                        Hits.circle(l, a.pos(), 1.8, a.dust());
                    }
                    if (k < 26) return true;
                    Moves.swing(a.t);
                    splash(a.t, a.pos(), 1.8, a.m.f, Elem.WATER, 0.3);
                    return false;
                });
    }

    /** 55 Laterne: das Licht taucht beim Ziel auf, der Angler lauert dahinter und schnappt zu. */
    public static Move lureLight(int cd, double r) {
        return move(cd, 8, 2, 20, 0x60FFE0).dmg(1.6).rest(18).blind().free()
                .begin(a -> { a.sound(SoundEvents.GLOW_SQUID_AMBIENT, 1.3f, 0.8f); vanish(a.t, true); })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    if (k == 0) {
                        Vec3 b = a.alive() ? a.foe.position() : a.pos();
                        a.aim = Hits.free(l, b, b.add(ring(a.rnd().nextInt(360), 4)));
                        a.props.add(Parts.prop(l, a.aim.add(0, 1.1, 0), Blocks.SEA_LANTERN.defaultBlockState(), 0.3f, 100).spin(0.4f).glow(0x60FFE0));
                        a.n = 46;
                    }
                    if (k < a.n) {
                        if (k % 4 == 0) { l.sendParticles(ParticleTypes.GLOW, a.aim.x, a.aim.y + 1.1, a.aim.z, 3, 0.3, 0.3, 0.3, 0); for (LivingEntity e : Hits.round(a.t, a.aim, 2, 2)) { a.n = k; break; } }
                        return true;
                    }
                    int s = k - (int) a.n;
                    if (s == 0) a.sound(SoundEvents.WARDEN_TENDRIL_CLICKS, 1.4f, 0.8f);
                    if (s < 12) { if (s % 3 == 0) Hits.circle(l, a.aim, r, Effects.dust(0xC02040, 1.2f)); return true; }
                    a.mob().teleportTo(a.aim.x, a.aim.y + 0.2, a.aim.z);
                    vanish(a.t, false);
                    Hits.sound(l, a.aim, SoundEvents.EVOKER_FANGS_ATTACK, 1.4f, 0.6f);
                    for (int i = 0; i < 10; i++) { Vec3 q = a.aim.add(ring(i * 36, r * 0.8)); Effects.line(l, q, q.add(0, 1.4, 0), ParticleTypes.CRIT, 0.3); }
                    for (LivingEntity e : Hits.round(a.t, a.aim, r, 2.4)) if (a.hit(e)) Hits.effect(e, MobEffects.SLOWNESS, 30, 3);
                    return false;
                })
                .end(a -> vanish(a.t, false));
    }

    /** 56 Harpunenseil: haelt an einer Stelle fest, zu weit weg reisst es zurueck. */
    public static Move tether(int cd, double rope, int ticks) {
        return move(cd, 18, 4, 22, 0xB0B8C0).dmg(0.9).rest(12).late(5)
                .begin(a -> a.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.2f, 0.6f))
                .wind((a, k) -> { if (k % 3 == 0) Hits.track(a.l(), a.pos(), a.dir, 18, 0.4, a.dust()); })
                .once(a -> {
                    Vec3 m = Moves.muzzle(a), v = a.aim.add(0, 1, 0).subtract(m).normalize();
                    a.sound(SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.7f);
                    Tracked t = a.t;
                    new Hits.Shot(t, m, v.scale(1.0), a.m.f).look(Items.TRIDENT, 0.8f).trail(ParticleTypes.BUBBLE_POP).life(22).on((x, e) -> {
                        Vec3 c = e.position();
                        Hits.over(t, 4, ticks / 4, i -> {
                            if (!Hits.prey(e) || e.level() != t.mob.level()) return false;
                            zap(t.level(), c.add(0, 0.1, 0), mid(e), Effects.dust(0xB0B8C0, 0.7f));
                            if (i % 4 == 0) Hits.circle(t.level(), c, rope, Effects.dust(0xB0B8C0, 0.8f));
                            if (far(e.position(), c) > rope) { Hits.push(e, Hits.flat(e.position(), c).scale(0.5).add(0, 0.1, 0)); if (t.ready("rope" + e.getId(), 16)) { Hits.magic(t, e, 0.4); Effects.sound(t.level(), e, SoundEvents.LEAD_TIED, 1.2f, 0.7f); } }
                            return true;
                        });
                    }).go();
                });
    }

    /** 57 Leuchtimpuls: heilt Verbuendete im Schein, blendet Spieler, die hineinsehen. */
    public static Move glowPulse(int cd, double r, double heal) {
        return move(cd, 22, 0, r, 0x70FFD0).dmg(0.6).rest(14).still().blind()
                .begin(a -> a.sound(SoundEvents.CONDUIT_AMBIENT_SHORT, 1.6f, 1.2f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), r * k / a.total, ParticleTypes.GLOW); Hits.circle(a.l(), a.pos(), r, a.dust()); } })
                .once(a -> {
                    a.sound(SoundEvents.CONDUIT_ACTIVATE, 1.4f, 1.5f);
                    Hits.fill(a.l(), a.pos(), r, ParticleTypes.GLOW, (int) (r * 8));
                    for (Tracked o : Hits.allies(a.t, r)) if (!o.spec.id.equals(a.t.spec.id) && o.hpFrac() < 1) { o.mob.heal((float) Math.min(o.mob.getMaxHealth() * heal, a.mob().getMaxHealth())); zap(a.l(), mid(a.mob()), mid(o.mob), ParticleTypes.GLOW); }
                    for (ServerPlayer p : Hits.players(a.t, r)) if (p.getLookAngle().dot(mid(a.mob()).subtract(p.getEyePosition()).normalize()) > 0.6 && a.hit(p)) Hits.effect(p, MobEffects.BLINDNESS, 40, 0);
                });
    }

    /** 58 Brut: nach einigen Bissen schluepft eine weitere (hoechstens `max` je Muttertier). */
    public static Ability breed(String id, int bites, int max) {
        int[] n = {0, 0};
        return Powers.onHit((t, e) -> {
            if (++n[0] < bites || n[1] >= max || Mobs.tagValue(t.mob, "fs_minion:") != null) return;
            n[0] = 0;
            n[1]++;
            Hits.call(t, id, t.mob.position().add(ring(t.level().getRandom().nextInt(360), 1.2)), 0.45);
            Effects.sound(t.level(), t.mob, SoundEvents.SLIME_SQUISH_SMALL, 1.2f, 1.3f);
        });
    }

    /** 59 Befall: kriecht in einen Verbuendeten, macht ihn rasend, und faellt betaeubt heraus, wenn der Wirt stirbt. */
    public static Ability possess(int every) {
        Tracked[] host = {null};
        long[] since = {0};
        return t -> {
            Tracked h = host[0];
            if (h == null) {
                if (t.age % 20 != 0 || t.age < 60 || !t.ready("possess", every)) return;
                for (Tracked o : Hits.allies(t, 12)) {
                    if (o.spec.boss || o.spec.elite || o.mob.isNoAi() || o.mem.containsKey("host")) continue;
                    host[0] = o;
                    since[0] = t.age;
                    o.mem.put("host", true);
                    Hits.shield(t, "host", true);
                    vanish(t, true);
                    zap(t.level(), mid(t.mob), mid(o.mob), Effects.dust(0xC03070, 1.4f));
                    Effects.sound(t.level(), t.mob, SoundEvents.WARDEN_SNIFF, 1.4f, 1.6f);
                    o.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 420, 1, false, false));
                    o.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 420, 1, false, false));
                    o.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 420, 0, false, false));
                    Hits.glow(o, 400);
                    return;
                }
                return;
            }
            boolean over = !h.mob.isAlive() || h.mob.isRemoved() || t.age - since[0] > 400;
            if (!over) {
                stunSteady(t, 6);
                t.mob.teleportTo(h.mob.getX(), h.mob.getY(), h.mob.getZ());
                t.mob.setDeltaMovement(Vec3.ZERO);
                if (t.age % 10 == 0) Effects.burst(t.level(), top(h.mob), Effects.dust(0xC03070, 1.2f), 4, 0.25, 0);
                return;
            }
            host[0] = null;
            h.mem.remove("host");
            Hits.shield(t, "host", false);
            vanish(t, false);
            Hits.push(t.mob, new Vec3(0, 0.45, 0));
            Hits.stun(t, 80);
            t.delay("possess", every);
        };
    }

    /** 60 Harpunendreieck: drei Harpunen schlagen ein, dann spannen sich die Seile dazwischen. */
    public static Move harpoonNet(int cd, double r) {
        return move(cd, 18, 3, 20, 0xC8B890).dmg(1.1).rest(16).late(2)
                .begin(a -> { a.n = a.rnd().nextInt(360); a.sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1f, 0.6f); })
                .wind((a, k) -> { if (k % 4 == 0) for (int i = 0; i < 3; i++) Hits.circle(a.l(), a.aim.add(ring(a.n + i * 120, r)), 1.2, a.dust()); })
                .once(a -> {
                    Vec3 c = a.aim;
                    Tracked t = a.t;
                    double f = a.m.f;
                    List<Vec3> ps = new ArrayList<>();
                    for (int i = 0; i < 3; i++) ps.add(Hits.free(a.l(), c, c.add(ring(a.n + i * 120, r))));
                    for (Vec3 p : ps) { splash(t, p, 1.2, f * 0.8, Elem.IRON, 0.2); Parts.prop(a.l(), p.add(0, 0.9, 0), Items.TRIDENT, 1.2f, 44); }
                    a.sound(SoundEvents.TRIDENT_HIT_GROUND, 1.4f, 0.7f);
                    Hits.over(t, 4, 10, i -> {
                        for (int j = 0; j < 3; j++) Effects.line(t.level(), ps.get(j).add(0, 0.5, 0), ps.get((j + 1) % 3).add(0, 0.5, 0), i == 9 ? ParticleTypes.CRIT : Effects.dust(0xC8B890, 1f), 0.6);
                        if (i < 9) return true;
                        Hits.sound(t.level(), c, SoundEvents.LEAD_BREAK, 1.8f, 0.6f);
                        for (int j = 0; j < 3; j++) {
                            Vec3 p = ps.get(j), q = ps.get((j + 1) % 3);
                            for (LivingEntity e : Hits.lane(t, p, Hits.flat(p, q), far(p, q), 0.7, 2)) if (t.ready("net" + e.getId(), 10) && Hits.hit(t, e, f)) Hits.push(e, Hits.flat(e.position(), c).scale(0.8).add(0, 0.2, 0));
                        }
                        return false;
                    });
                });
    }

    /** 61 Bluete: offen heilt sie andere, geschlossen prallt alles ab und sticht zurueck. */
    public static Ability bloomCycle(int open, int closed, double r, double heal) {
        return t -> {
            int c = (int) (t.age % (open + closed));
            boolean shut = c >= open;
            if (t.age == 1) gate(t, "bloom", (x, src, am) -> {
                if (x.age % (open + closed) < open || Hits.stunned(x)) return true;
                Effects.sound(x.level(), x.mob, SoundEvents.CAVE_VINES_BREAK, 1.2f, 0.6f);
                if (src.getEntity() instanceof LivingEntity le && Hits.prey(le) && far(le.position(), x.mob.position()) < 4 && x.ready("bloom" + le.getId(), 16) && Hits.hit(x, le, 0.4)) Elem.ACID.touch(le);
                return false;
            });
            if (t.age % 10 == 0) {
                Hits.circle(t.level(), t.mob.position(), shut ? 1.2 : r, Effects.dust(shut ? 0x801030 : 0xFF80C0, 1.1f));
                if (shut && c > open + closed - 20) Hits.circle(t.level(), t.mob.position(), 1.6, ParticleTypes.HAPPY_VILLAGER);
            }
            if (!shut && t.age % 40 == 0) for (Tracked o : Hits.allies(t, r)) if (!o.spec.id.equals(t.spec.id) && o.hpFrac() < 1) { o.mob.heal((float) Math.min(o.mob.getMaxHealth() * heal, t.mob.getMaxHealth() * 0.2)); zap(t.level(), mid(t.mob), mid(o.mob), Effects.dust(0xFF80C0, 0.9f)); }
        };
    }

    /** 62 Sporenring mit Luecke: breitet sich langsam aus, man muss durch die Luecke. */
    public static Move sporeRing(int cd, Elem el, double r, double gap) {
        return move(cd, 18, 0, r, el.rgb).dmg(0.8).rest(14).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(360); a.sound(SoundEvents.SPORE_BLOSSOM_BREAK, 1.6f, 0.5f); })
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), 1.6, a.dust()); Vec3 d = ring(a.n, 1); Effects.line(a.l(), a.pos().add(0, 0.2, 0), a.pos().add(d.scale(r)).add(0, 0.2, 0), ParticleTypes.HAPPY_VILLAGER, 1); } })
                .once(a -> {
                    Vec3 c = a.pos();
                    double g = a.n, f = a.m.f;
                    Hits.over(a.t, 2, (int) (r / 0.36), i -> {
                        double rr = 1 + i * 0.36;
                        int n = (int) (rr * 5);
                        for (int j = 0; j < n; j++) { double d = 360.0 * j / n; if (Math.abs(net.minecraft.util.Mth.wrapDegrees(d - g)) > gap / 2) { Vec3 q = c.add(ring(d, rr)); Hits.dot(a.l(), el.part(), q.x, q.y + 0.5, q.z); } }
                        Vec3 mid = ring(g, 1);
                        for (LivingEntity e : Hits.round(a.t, c, rr + 0.5, 2.2)) {
                            Vec3 to = e.position().subtract(c);
                            if (to.horizontalDistance() > rr - 0.6 && Hits.angle(mid, to) > gap / 2 && a.t.ready("spore" + e.getId(), 24) && Hits.hit(a.t, e, f)) el.touch(e);
                        }
                        return true;
                    });
                });
    }

    /** 63 Suchlicht: drehender Kegel; wer zu lange darin steht, wird getroffen. */
    public static Move searchlight(int cd, double len, double deg, double speed, int ticks) {
        return move(cd, 20, 0, len, 0xA0FFE8).dmg(1.2).rest(16).still().blind()
                .begin(a -> { a.n = a.rnd().nextInt(360); a.o = new HashMap<UUID, Integer>(); a.sound(SoundEvents.BEACON_ACTIVATE, 1.5f, 0.6f); })
                .wind((a, k) -> { if (k % 4 == 0) Hits.wedge(a.l(), a.pos(), ring(a.n, 1), len, deg, a.dust()); })
                .strike((a, k) -> {
                    a.n += speed;
                    Vec3 d = ring(a.n, 1);
                    if (k % 4 == 0) Hits.wedge(a.l(), a.pos(), d, len, deg, a.dust());
                    if (k % 5 == 0) {
                        @SuppressWarnings("unchecked") Map<UUID, Integer> seen = (Map<UUID, Integer>) a.o;
                        for (ServerPlayer p : Hits.players(a.t, len)) {
                            boolean in = Hits.angle(d, p.position().subtract(a.pos())) < deg / 2 && a.mob().hasLineOfSight(p);
                            int v = in ? seen.merge(p.getUUID(), 1, Integer::sum) : seen.merge(p.getUUID(), 0, (x, y) -> Math.max(0, x - 1));
                            if (in) Hits.circle(a.l(), p.position(), 0.6, ParticleTypes.GLOW);
                            if (v >= 3) { seen.put(p.getUUID(), 0); zap(a.l(), top(a.mob()), mid(p), ParticleTypes.END_ROD); a.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.8f, 1.6f); if (a.hit(p)) Hits.effect(p, MobEffects.GLOWING, 100, 0); }
                        }
                    }
                    return k < ticks;
                });
    }

    /** 64 Lid: nur waehrend es angreift, ist das Auge offen und verwundbar. */
    public static Ability eyelid() {
        return t -> {
            if (t.age == 1) gate(t, "lid", (x, src, am) -> {
                if (Moves.busy(x) || Moves.open(x)) return true;
                Effects.sound(x.level(), x.mob, SoundEvents.SLIME_BLOCK_HIT, 1f, 0.6f);
                return false;
            });
            boolean shut = !(Moves.busy(t) || Moves.open(t));
            if (t.age % 10 == 0) Hits.circle(t.level(), mid(t.mob), t.mob.getBbWidth() * 0.5 + 0.6, shut ? Effects.dust(0x802040, 1.4f) : ParticleTypes.GLOW);
        };
    }

    /** 65 Verschlucken: saugt heran und haelt im Schlund fest, bis genug Schaden faellt. */
    public static Move swallow(int cd, double r, double frac) {
        return move(cd, 20, 0, r, 0xB02040).dmg(0.5).rest(18).still().blind()
                .begin(a -> a.sound(SoundEvents.WARDEN_SNIFF, 1.8f, 0.5f))
                .wind((a, k) -> { if (k % 4 == 0) { Hits.circle(a.l(), a.pos(), r, a.dust()); Hits.circle(a.l(), a.pos(), 2.2 + a.reach(), ParticleTypes.CRIT); } })
                .strike((a, k) -> {
                    ServerLevel l = a.l();
                    double mouth = 1.8 + a.reach();
                    if (k < 46) {
                        if (k % 3 == 0) {
                            Hits.circle(l, a.pos(), r * (1 - k % 18 / 18.0), ParticleTypes.CLOUD);
                            for (ServerPlayer p : Hits.players(a.t, r * 1.2)) Hits.tug(p, Hits.flat(p.position(), a.pos()).scale(0.15));
                        }
                        return true;
                    }
                    if (k == 46) {
                        List<ServerPlayer> in = new ArrayList<>();
                        for (ServerPlayer p : Hits.players(a.t, r)) if (far(p.position(), a.pos()) < mouth) in.add(p);
                        a.o = in;
                        a.n = a.t.hpFrac();
                        a.sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.8f, 0.4f);
                        if (in.isEmpty()) return false;
                    }
                    @SuppressWarnings("unchecked") List<ServerPlayer> in = (List<ServerPlayer>) a.o;
                    if (a.n - a.t.hpFrac() > frac) { Hits.stun(a.t, 50); return false; }
                    for (ServerPlayer p : in) {
                        if (!Hits.fighter(p) || p.level() != a.mob().level()) continue;
                        if (k % 2 == 0) Hits.push(p, a.pos().add(Hits.facing(a.mob()).scale(a.reach() + 0.4)).add(0, 0.3, 0).subtract(p.position()).scale(0.4));
                        if (k % 12 == 0) { Hits.magic(a.t, p, a.m.f); Hits.effect(p, MobEffects.DARKNESS, 40, 0); a.sound(SoundEvents.WARDEN_HEARTBEAT, 1.4f, 1.4f); }
                    }
                    if (k < 110) return true;
                    for (ServerPlayer p : in) if (Hits.fighter(p) && p.level() == a.mob().level()) Hits.push(p, Hits.facing(a.mob()).scale(1.4).add(0, 0.6, 0));
                    return false;
                });
    }

    /** 66 Kiefer: zwei Zahnreihen klappen zusammen, die Luecken liegen versetzt. */
    public static Move jaws(int cd, double half, double width, Block tooth) {
        return move(cd, 24, 0, 22, 0xF0E8D8).dmg(1.4).rest(16).still().blind().late(8)
                .begin(a -> { a.n = a.rnd().nextInt(4); a.sound(SoundEvents.WARDEN_AGITATED, 1.6f, 0.5f); })
                .wind((a, k) -> {
                    if (k % 5 != 0) return;
                    Vec3 side = Hits.turn(a.dir, 90);
                    for (int s = -1; s <= 1; s += 2) for (double w = -width; w <= width; w += 1) {
                        Vec3 q = a.aim.add(a.dir.scale(s * half)).add(side.scale(w));
                        Hits.dot(a.l(), toothAt(w, s, (int) a.n) ? a.dust() : ParticleTypes.HAPPY_VILLAGER, q.x, q.y + 0.3, q.z);
                    }
                })
                .once(a -> {
                    Vec3 c = a.aim, d = a.dir, side = Hits.turn(d, 90);
                    int off = (int) a.n;
                    double f = a.m.f;
                    Tracked t = a.t;
                    List<Parts.Prop> ps = new ArrayList<>();
                    List<double[]> at = new ArrayList<>();
                    for (int s = -1; s <= 1; s += 2) for (double w = -width; w <= width; w += 1) if (toothAt(w, s, off)) { ps.add(Parts.prop(t.level(), c.add(d.scale(s * half)).add(side.scale(w)).add(0, 0.8, 0), tooth.defaultBlockState(), 0.9f, 60)); at.add(new double[]{w, s}); }
                    Hits.over(t, 1, 31, i -> {
                        double x = half * (1 - i / 30.0);
                        for (int j = 0; j < ps.size(); j++) ps.get(j).move(c.add(d.scale(at.get(j)[1] * x)).add(side.scale(at.get(j)[0])).add(0, 0.8, 0));
                        if (i % 2 == 0) for (LivingEntity e : Hits.round(t, c, Math.hypot(half, width), 2.4)) {
                            Vec3 q = e.position().subtract(c);
                            int s = q.dot(d) >= 0 ? 1 : -1;
                            if (Math.abs(q.dot(side)) <= width && Math.abs(Math.abs(q.dot(d)) - x) < 0.8 && toothAt(Math.round(q.dot(side)), s, off) && t.ready("jaw" + e.getId(), 24) && Hits.hit(t, e, f)) Hits.knock(e, c.add(d.scale(s * half)), 0.7, 0.3);
                        }
                        if (i >= 30) { for (Parts.Prop p : ps) p.remove(); Hits.sound(t.level(), c, SoundEvents.EVOKER_FANGS_ATTACK, 1.8f, 0.5f); return false; }
                        return true;
                    });
                });
    }

    private static boolean toothAt(double w, int s, int off) { return Math.floorMod((int) Math.round(w) + off + (s > 0 ? 0 : 3), 6) < 4; }

    /** 67 Herzschlag: fester Takt; auf den zweiten Ton laeuft ein Ring los, ueber den man springt. */
    public static Ability heartbeat(int period, int faster, double r, double f) {
        return t -> {
            int p = Math.max(36, period - faster * (t.phase - 1));
            long c = t.age % p;
            if (c == p - 12) Effects.sound(t.level(), t.mob, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
            if (c == p - 6) Hits.circle(t.level(), t.mob.position(), t.mob.getBbWidth() * 0.5 + 1, Effects.dust(0xE04070, 1.6f));
            if (c != 0 || t.age < 60 || Hits.nearest(t, 30) == null || Hits.stunned(t)) return;
            Effects.sound(t.level(), t.mob, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.9f);
            t.mem.put("beat", t.age);
            Vec3 o = t.mob.position();
            Hits.over(t, 1, (int) (r / 0.45), i -> {
                double rad = t.mob.getBbWidth() * 0.5 + 0.6 + i * 0.45;
                if (i % 2 == 0) {
                    Hits.circle(t.level(), o, rad, Effects.dust(0xE04070, 1.3f));
                    for (LivingEntity e : Hits.round(t, o, rad + 0.5, 0.5)) if (far(e.position(), o) > rad - 0.8 && t.ready("beat" + e.getId(), 20) && Hits.hit(t, e, f)) Hits.knock(e, o, 0.4, 0.2);
                }
                return true;
            });
        };
    }

    /** 68 Arterien: offene versorgen das Herz bei jedem Schlag und schuetzen es. Sind alle zu, steht es still. */
    public static Ability arteries(String id, int n, double r, int back, double heal) {
        long[] next = {20};
        boolean[] had = {false};
        return t -> {
            if (t.age % 10 != 0) return;
            List<Tracked> l = Hits.minionList(t, id);
            if (had[0] && l.isEmpty()) {
                had[0] = false;
                next[0] = t.age + back;
                Effects.sound(t.level(), t.mob, SoundEvents.CONDUIT_DEACTIVATE, 2f, 0.5f);
                Hits.stun(t, 110);
                return;
            }
            if (l.isEmpty() && t.age >= next[0] && Hits.nearest(t, 30) != null && !Hits.stunned(t)) {
                double off = t.level().getRandom().nextInt(360);
                for (int i = 0; i < n + (t.phase >= 4 ? 1 : 0); i++) Hits.call(t, id, t.mob.position().add(ring(off + 360.0 * i / n, r)), 0.45);
                had[0] = Hits.minionsLeft(t, id);
                return;
            }
            if (l.isEmpty()) return;
            t.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 15, 1, false, false));
            for (Tracked a : l) Effects.line(t.level(), mid(a.mob), mid(t.mob), Effects.dust(0xC01040, 1.2f), 0.9);
            if (t.age % 40 == 0 && t.hpFrac() < 1) t.mob.heal((float) (t.mob.getMaxHealth() * heal * l.size()));
        };
    }

    /** 69 Druckwelle quer durch den Raum: Schutz nur im Windschatten des Koerpers. */
    public static Move pressure(int cd, int waves, double r) {
        return move(cd, 10, 0, r, 0x2A6A9A).dmg(1.3).rest(16).still().blind()
                .begin(a -> { a.foe = null; a.dir = ring(a.rnd().nextInt(8) * 45, 1); a.sound(SoundEvents.ELDER_GUARDIAN_AMBIENT, 1.8f, 0.5f); })
                .strike((a, k) -> {
                    int per = 44, s = k % per;
                    if (k >= waves * per) return false;
                    if (s == 0 && k > 0) a.dir = Hits.turn(a.dir, a.rnd().nextBoolean() ? 90 : 135);
                    double w = 1.5 + a.reach();
                    Vec3 side = Hits.turn(a.dir, 90);
                    if (s < 34 && s % 4 == 0) {
                        for (int i = 0; i < 26; i++) {
                            Vec3 q = a.pos().subtract(a.dir.scale(r * (1 - s / 40.0) - a.rnd().nextDouble() * 2)).add(side.scale((a.rnd().nextDouble() * 2 - 1) * r));
                            a.l().sendParticles(ParticleTypes.BUBBLE_POP, q.x, q.y + 0.5 + a.rnd().nextDouble(), q.z, 1, 0, 0, 0, 0);
                            Hits.dot(a.l(), a.dust(), q.x, q.y + 0.3, q.z);
                        }
                        Hits.track(a.l(), a.pos(), a.dir, 8, w, ParticleTypes.HAPPY_VILLAGER);
                    }
                    if (s == 36) {
                        a.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.2f, 0.5f);
                        a.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.5f);
                        for (LivingEntity e : Hits.round(a.t, a.pos(), r, 4)) {
                            if (Hits.inLane(a.pos(), a.dir, 8, w, e.position())) continue;
                            if (a.hit(e)) Hits.push(e, a.dir.scale(1.1).add(0, 0.35, 0));
                        }
                    }
                    return true;
                });
    }

    /** 70 Tiefe Dunkelheit: nur bei einem leuchtenden Polypen ist man sicher, und sie verloeschen nacheinander. */
    public static Move deepDark(int cd, int n, double arena) {
        return move(cd, 30, 0, 30, 0x70FFD0).dmg(1.2).rest(20).still().blind()
                .begin(a -> {
                    double o = a.rnd().nextInt(360);
                    for (int i = 0; i < n; i++) {
                        Vec3 p = Hits.free(a.l(), a.pos(), a.pos().add(ring(o + 360.0 * i / n, arena * (0.45 + a.rnd().nextDouble() * 0.35))));
                        a.pts.add(p);
                        a.props.add(Parts.prop(a.l(), p.add(0, 0.6, 0), Blocks.SEA_LANTERN.defaultBlockState(), 0.6f, 60 + n * 40).glow(0x70FFD0));
                    }
                    a.sound(SoundEvents.WARDEN_ROAR, 1.4f, 0.5f);
                    for (ServerPlayer p : Hits.players(a.t, 30)) Hits.effect(p, MobEffects.DARKNESS, 40 + n * 34, 0);
                })
                .wind((a, k) -> { if (k % 4 == 0) for (Vec3 p : a.pts) Hits.circle(a.l(), p, 2.2, ParticleTypes.GLOW); })
                .strike((a, k) -> {
                    int per = 34, s = k % per, i = k / per;
                    if (i >= n) return false;
                    if (s % 4 == 0) for (int j = i; j < n; j++) {
                        // Der naechste, der verlischt, flackert.
                        if (j == i && i < n - 1 && s > 12 && s / 4 % 2 == 0) continue;
                        Hits.circle(a.l(), a.pts.get(j), 2.2, ParticleTypes.GLOW);
                    }
                    if (s % 8 == 0) a.sound(SoundEvents.SCULK_CLICKING, 1.6f, 0.6f + i * 0.1f);
                    if (s == per - 2) {
                        a.sound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.4f, 0.6f);
                        if (i < n - 1) { a.props.get(i).remove(); }
                        for (ServerPlayer p : Hits.players(a.t, arena * 1.5)) {
                            boolean safe = false;
                            for (int j = Math.min(i + 1, n - 1); j < n; j++) if (far(p.position(), a.pts.get(j)) < 2.5) safe = true;
                            if (!safe && a.hit(p)) Effects.burst(a.l(), mid(p), ParticleTypes.SCULK_SOUL, 12, 0.4, 0.05);
                        }
                    }
                    return true;
                });
    }

    /** 71 Blutgerinnsel rollen aus allen Richtungen durch die Mitte. */
    public static Move clots(int cd, int n, double r, Block look) {
        return move(cd, 8, 0, 30, 0xA01030).dmg(1.0).rest(14).still().blind()
                .begin(a -> a.sound(SoundEvents.SLIME_BLOCK_PLACE, 1.6f, 0.5f))
                .strike((a, k) -> {
                    if (k % 14 == 0) {
                        Vec3 c = a.alive() && k % 28 == 0 ? a.foe.position() : a.pos();
                        Vec3 d = ring(a.rnd().nextInt(360), 1);
                        Vec3 s = Hits.free(a.l(), c, c.subtract(d.scale(r)));
                        double f = a.m.f;
                        Tracked t = a.t;
                        Parts.Prop p = Parts.prop(a.l(), s.add(0, 0.6, 0), look.defaultBlockState(), 1.0f, 90).spin(1f);
                        Hits.over(t, 1, 22 + (int) (r * 2 / 0.5), i -> {
                            if (i < 22) { if (i % 5 == 0) Hits.track(t.level(), s, d, r * 2, 0.8, Effects.dust(0xA01030, 1f)); return true; }
                            Vec3 q = s.add(d.scale((i - 22) * 0.5));
                            if (i % 4 == 0 && !Hits.clear(t.level(), s.add(0, 0.8, 0), q.add(0, 0.8, 0)) || i >= 21 + (int) (r * 2 / 0.5)) { p.remove(); return false; }
                            p.move(q.add(0, 0.6, 0));
                            if (i % 2 == 0) for (LivingEntity e : Hits.round(t, q, 1, 1.6)) if (t.ready("clot" + e.getId(), 16) && Hits.hit(t, e, f)) Hits.effect(e, MobEffects.SLOWNESS, 30, 1);
                            return true;
                        });
                    }
                    return k < n * 14 - 1;
                });
    }
}
