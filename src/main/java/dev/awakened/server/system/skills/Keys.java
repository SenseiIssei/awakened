package dev.awakened.server.system.skills;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mixin.enchants.GameModeAccess;
import dev.awakened.server.system.Skills;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ausloeser ohne Client-Mod. Eine Taste wird nur abgefangen, wenn ihr Platz
 * frei und belegt ist, sonst bleibt alles Vanilla. Jede abgefangene Taste
 * zaehlt ausserdem fuer Kombos (hoechstens 30 Ticks zwischen zwei Tasten).
 */
public final class Keys {
    private Keys() {}

    private static final int COMBO_GAP = 30;

    private static boolean on(ServerPlayer p) {
        return Cfg.I.system.enabled && SkillCfg.I.enabled && !p.isSpectator() && p.isAlive() && Store.get(p).awakened;
    }

    /** Platz dieser Taste frei und belegt? */
    static boolean bound(ServerPlayer p, SkillKey k) {
        return SkillData.slotOpen(p, k.slot) && !SkillData.slot(p, k.slot).isEmpty();
    }

    /** Taste gedrueckt. true = abgefangen. */
    public static boolean press(ServerPlayer p, SkillKey k) {
        if (!on(p) || !bound(p, k)) return false;
        Rt rt = Rt.of(p);
        rt.history.removeIf(x -> x.tick() < Tasks.tick - COMBO_GAP * 3L);
        rt.history.add(new Rt.Press(k, Tasks.tick));
        SkillDef combo = combo(p, rt);
        if (combo != null) {
            rt.history.clear();
            // Die Kombo ersetzt die Faehigkeit der letzten Taste.
            rt.lastCast = -100;
            if (Caster.use(p, combo)) return true;
        }
        Skills.use(p, SkillData.slot(p, k.slot));
        return true;
    }

    /** Laengste gelernte und bereite Kombo, die zum Ende der Tastenfolge passt. */
    private static SkillDef combo(ServerPlayer p, Rt rt) {
        SkillDef best = null;
        for (SkillDef s : SkillBook.ALL.values()) {
            if (s.kind != SkillDef.Kind.KOMBO || best != null && best.keys.size() >= s.keys.size()) continue;
            if (!matches(rt, s) || !Caster.ready(p, s)) continue;
            best = s;
        }
        return best;
    }

    private static boolean matches(Rt rt, SkillDef s) {
        int n = s.keys.size(), off = rt.history.size() - n;
        if (off < 0) return false;
        long last = -1;
        for (int i = 0; i < n; i++) {
            Rt.Press x = rt.history.get(off + i);
            if (x.key() != s.keys.get(i)) return false;
            if (last >= 0 && x.tick() - last > COMBO_GAP) return false;
            last = x.tick();
        }
        return true;
    }

    // ---------------------------------------------------------------- Q

    /** Schleichen + Werfen. true = Wurf abbrechen. */
    public static boolean onDrop(ServerPlayer p) {
        if (!p.isShiftKeyDown() || !on(p) || !bound(p, SkillKey.Q)) return false;
        safe(p, SkillKey.Q);
        return true;
    }

    private static void safe(ServerPlayer p, SkillKey k) {
        try { press(p, k); } catch (Exception e) { Awakened.LOG.error("[System] Faehigkeit per " + k, e); }
    }

    // ---------------------------------------------------------------- Rechtsklick mit Waffe

    private static boolean weapon(ItemStack s) {
        if (s.isEmpty() || !(s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(Items.MACE))) return false;
        return !ownUse(s);
    }

    /** Hat das Item selbst etwas mit Rechtsklick vor (essen, spannen, blocken, anlegen)? */
    private static boolean ownUse(ItemStack s) {
        return s.getUseAnimation() != ItemUseAnimation.NONE || s.has(DataComponents.CONSUMABLE) || s.has(DataComponents.BLOCKS_ATTACKS)
                || s.has(DataComponents.KINETIC_WEAPON) || s.has(DataComponents.EQUIPPABLE);
    }

    /** Nebenhand: nur wenn dort nichts ist, das Vorrang haette. */
    private static boolean inert(ServerPlayer p, ItemStack s) {
        if (s.isEmpty() || weapon(s)) return true;
        if (ownUse(s)) return false;
        if (s.is(Items.TOTEM_OF_UNDYING) || s.getItem() instanceof ArrowItem) return true;
        // Bloecke nur, wenn gerade keiner gesetzt werden kann.
        return s.getItem() instanceof BlockItem && p.pick(p.blockInteractionRange() + 0.5, 1f, false).getType() == HitResult.Type.MISS;
    }

    /** Vom UseItem-Ereignis (Haupthand). true = Faehigkeit ausgeloest. */
    static boolean onUse(ServerPlayer p) {
        if (!p.isShiftKeyDown() || p.isUsingItem() || !on(p) || !bound(p, SkillKey.R)) return false;
        if (!weapon(p.getMainHandItem()) || !inert(p, p.getOffhandItem())) return false;
        if (p.getCooldowns().isOnCooldown(p.getMainHandItem())) return false;
        Rt rt = Rt.of(p);
        boolean held = rt.lastUse > Tasks.tick - 7;
        rt.lastUse = Tasks.tick;
        // Gehaltene Taste (alle 4 Ticks ein Paket) zaehlt nur einmal.
        if (!held) safe(p, SkillKey.R);
        return true;
    }

    // ---------------------------------------------------------------- Linksklick in die Luft

    public static void onAttack(ServerPlayer p) { Rt.of(p).lastAttack = Tasks.tick; }

    public static void onDig(ServerPlayer p) { Rt.of(p).lastDig = Tasks.tick; }

    /** Armschwung des Clients: Treffer und Abbau kommen im selben Takt davor. */
    public static void onPunch(ServerPlayer p) {
        if (!p.isShiftKeyDown() || p.isUsingItem() || !on(p) || !bound(p, SkillKey.L)) return;
        Rt rt = Rt.of(p);
        if (rt.lastAttack > Tasks.tick - 3 || rt.lastDig > Tasks.tick - 3) return;
        if (((GameModeAccess) p.gameMode).fs$isDestroying()) return;
        if (p.pick(p.blockInteractionRange() + 0.3, 1f, false).getType() != HitResult.Type.MISS) return;
        if (inReach(p, p.entityInteractionRange() + 0.3)) return;
        safe(p, SkillKey.L);
    }

    /** Stoss mit dem Speer: zaehlt, wenn niemand davor steht. */
    public static void onStab(ServerPlayer p) {
        if (!p.isShiftKeyDown() || !on(p) || !bound(p, SkillKey.L)) return;
        if (inReach(p, 6) || p.pick(p.blockInteractionRange(), 1f, false).getType() != HitResult.Type.MISS) return;
        safe(p, SkillKey.L);
    }

    private static boolean inReach(ServerPlayer p, double r) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(r));
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(r), e -> e instanceof LivingEntity && e.isPickable())) {
            if (e.getBoundingBox().inflate(e.getPickRadius()).clip(eye, end).isPresent()) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- Doppelsprung

    /** Darf hier ueberhaupt doppelt gesprungen werden? */
    private static boolean mayJump(ServerPlayer p) {
        if (!on(p) || !bound(p, SkillKey.S)) return false;
        if (p.isCreative() || p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || p.isSleeping()) return false;
        if (p.isInWater() || p.isInLava() || p.onClimbable() || p.hasEffect(MobEffects.LEVITATION)) return false;
        if (Kit.inDungeon(p) && !SkillCfg.I.dungeonDoubleJump) return false;
        // Wer gleiten kann, will mit der zweiten Sprungtaste den Gleitflug.
        for (EquipmentSlot s : EquipmentSlot.VALUES) if (LivingEntity.canGlideUsing(p.getItemBySlot(s), s)) return false;
        return true;
    }

    private static void jump(ServerPlayer p) {
        Rt rt = Rt.of(p);
        if (rt.airUsed) return;
        rt.airUsed = true;
        safe(p, SkillKey.S);
    }

    /** Eingabepaket: Sprungtaste neu gedrueckt, waehrend der Spieler in der Luft ist. */
    public static void onJumpKey(ServerPlayer p) {
        if (SkillCfg.I.flightJump() || p.onGround() || !mayJump(p)) return;
        Rt rt = Rt.of(p);
        if (rt.airTicks < 3 || rt.airUsed) return;
        // Kurz vor der Landung ist es ein normaler Sprung, der zu frueh kam.
        if (p.getKnownMovement().y <= 0 && !p.level().noCollision(p, p.getBoundingBox().move(0, -0.6, 0))) return;
        jump(p);
    }

    /** Modus "flug": der Client will fliegen. true = Paket verwerfen. */
    public static boolean onFly(ServerPlayer p, boolean fly) {
        Rt rt = Rt.of(p);
        if (!rt.gaveFlight || p.isCreative() || p.isSpectator()) return false;
        if (fly) {
            takeFlight(p);
            if (mayJump(p)) jump(p);
        }
        return true;
    }

    static void takeFlight(ServerPlayer p) {
        Rt rt = Rt.of(p);
        if (!rt.gaveFlight) return;
        rt.gaveFlight = false;
        if (p.isCreative() || p.isSpectator()) return;
        p.getAbilities().mayfly = false;
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    /** Jeden Tick je Spieler. */
    static void tick(ServerPlayer p) {
        Rt rt = Rt.of(p);
        if (p.onGround() || p.isInWater() || p.onClimbable()) {
            rt.airTicks = 0;
            rt.airUsed = false;
        } else rt.airTicks++;
        if (!SkillCfg.I.flightJump()) {
            if (rt.gaveFlight) takeFlight(p);
            return;
        }
        // Flugrecht nur am Boden geben und bei echtem Fall sofort nehmen: sonst gaebe es keinen Fallschaden.
        boolean want = !rt.airUsed && p.fallDistance < 2.5 && p.getFoodData().getFoodLevel() > 6 && mayJump(p);
        if (want && !rt.gaveFlight && p.onGround() && !p.getAbilities().mayfly) {
            rt.gaveFlight = true;
            p.getAbilities().mayfly = true;
            p.onUpdateAbilities();
        } else if (!want && rt.gaveFlight) takeFlight(p);
    }
}
