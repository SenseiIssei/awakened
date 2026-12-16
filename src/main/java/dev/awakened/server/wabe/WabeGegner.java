package dev.awakened.server.wabe;

import dev.awakened.server.mobs.Abilities;
import dev.awakened.server.mobs.Ability;
import dev.awakened.server.mobs.Hits;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Moves;
import dev.awakened.server.mobs.Parts;
import dev.awakened.server.mobs.Powers;
import dev.awakened.server.mobs.Powers.Elem;
import dev.awakened.server.mobs.PowersNeuA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Gegner des Wabenreichs (Kennung wabe_). Werte gelten fuer Rang F, der Rang
 * kommt aus dem Gear Score der Gruppe (Wabenreich.rank).
 *
 * Drohne: kleine fliegende Biene, schiesst Honigtropfen; ihr Stich trifft hart, kostet sie aber das Leben (dann ohne Beute).
 * Stachelwaechter: grosse Biene, haelt Abstand und schiesst Stachelsalven.
 * Honigschleimer: zaeher Klumpen aus Honig, wer nah dran steht, klebt fest.
 * Wachsritter (Elite): Ritter in Wachsruestung, Schild nach vorn, ruft Drohnen.
 * Wabenmutter (Boss): riesige Biene, schuetzt sich mit Wachszellen, die man zerschlagen muss.
 */
public final class WabeGegner {
    private WabeGegner() {}

    public static final String DROHNE = "wabe_drohne", STACHEL = "wabe_stachel", SCHLEIMER = "wabe_schleimer",
            RITTER = "wabe_wachsritter", ZELLE = "wabe_x_zelle", MUTTER = "wabe_mutter";

    private static boolean done;

    static void register() {
        if (done) return;
        done = true;
        Block orangeGlass = Blocks.STAINED_GLASS.pick(DyeColor.ORANGE);
        Block yellowGlass = Blocks.STAINED_GLASS.pick(DyeColor.YELLOW);

        // ── Hilfsgegner: Wachszelle (Schild der Wabenmutter, steht immer am Boden) ──
        add(new MobSpec(ZELLE, EntityTypes.SKELETON, "Wachszelle").hp(26).dmg(2).spd(0).kb(1).xp(4)
                .after((m, r) -> { ghost(m); m.setNoAi(true); ground(m); })
                .abilities(r -> list(Parts.look().ghost()
                        .cube(Blocks.HONEYCOMB_BLOCK, 0, 0.6, 0, 0.9).pulse(0.12)
                        .cube(Blocks.OCHRE_FROGLIGHT, 0, 1.25, 0, 0.36).glow().spin(0.06)
                        .block(yellowGlass, 0.55, 0.6, 0, 0.12, 0.7, 0.5).ring(6))));

        // ── Normale ──
        add(new MobSpec(DROHNE, EntityTypes.BEE, "Wabendrohne").hp(18).dmg(3.5).spd(0.3).size(1.3).xp(10)
                .abilities(r -> list(hunt(), Parts.look()
                                .cube(Blocks.HONEY_BLOCK, 0, 0.72, 0.05, 0.16)
                                .block(Blocks.END_ROD, 0, 0.3, -0.5, 0.12, 0.35, 0.12).rot(-90, 0, 0),
                        Moves.fight(PowersNeuA.sting(100).weight(18), Moves.dash(70, 1, 7),
                                Moves.bolts(90, 1, 0, 0.8, ParticleTypes.FALLING_HONEY, SoundEvents.BEE_STING).dmg(0.6)).fly(4, 1.6, 0.3))));
        add(new MobSpec(STACHEL, EntityTypes.BEE, "Stachelwächter").hp(34).dmg(4.5).spd(0.28).size(2.0).arm(2).xp(16)
                .abilities(r -> list(hunt(), Parts.look()
                                .block(Blocks.END_ROD, 0, 0.3, -0.6, 0.16, 0.5, 0.16).rot(-90, 0, 0)
                                .block(orangeGlass, 0.35, 0.75, 0, 0.5, 0.06, 0.35).rot(0, 0, 18).flap(0.1, 0.75, 0, 24).mirror()
                                .cube(Blocks.OCHRE_FROGLIGHT, 0, 0.5, 0.35, 0.12).glow(),
                        Moves.fight(Moves.bolts(60, 3, 18, 0.9, ParticleTypes.WAX_ON, SoundEvents.BEE_STING).weight(18),
                                Moves.stab(110, 3.5), Powers.ringShot(170, Elem.SAND, 8, 1)).fly(7, 2.6, 0.24))));
        add(new MobSpec(SCHLEIMER, EntityTypes.HUSK, "Honigschleimer").hp(46).dmg(4.5).spd(0.2).arm(2).kb(0.6).xp(14)
                .after((m, r) -> ghost(m))
                .abilities(r -> list(hunt(), sticky(),
                        Parts.look().ghost()
                                .cube(Blocks.HONEY_BLOCK, 0, 0.55, 0, 1.1).pulse(0.08)
                                .cube(Blocks.HONEY_BLOCK, 0, 1.3, 0.05, 0.7).pulse(0.1)
                                .cube(orangeGlass, 0.18, 1.4, 0.38, 0.14).glow().mirror()
                                .cube(Blocks.HONEYCOMB_BLOCK, 0.45, 0.2, 0.3, 0.3).ring(5),
                        Powers.shimmer(ParticleTypes.DRIPPING_HONEY, 6, 0.5),
                        Moves.fight(Moves.slam(46, 2.6).weight(14), Moves.pounce(80, 2.0), PowersNeuA.pollen(140, 2.6, 0.12)))));

        // ── Elite ──
        add(new MobSpec(RITTER, EntityTypes.WITHER_SKELETON, "Wachsritter").hp(220).dmg(6.5).spd(0.26).size(1.25).arm(6).kb(0.6).xp(60).elite()
                .gear((m, r) -> {
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                    m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
                })
                .abilities(r -> list(hunt(), Powers.guard(120), Parts.look()
                                .block(Blocks.HONEYCOMB_BLOCK, 0, 2.15, 0, 0.18, 0.5, 0.7)
                                .cube(Blocks.OCHRE_FROGLIGHT, 0, 2.45, 0.3, 0.14).glow()
                                .block(Blocks.HONEY_BLOCK, 0.0, 1.1, -0.38, 0.9, 1.1, 0.12),
                        Moves.fight(Moves.slash(36, 3, 140).weight(16), Moves.stab(44, 4.5),
                                PowersNeuA.glassfall(140, 6, orangeGlass.defaultBlockState()),
                                Powers.summon(240, DROHNE, 2, 3), Powers.mend(140, 0.15)).gap(12, 20))));

        // ── Boss ──
        // Wachszellen zerschlagen, solange sie stehen ist sie geschuetzt; Stachelregen ausweichen, Drohnen klein halten.
        add(new MobSpec(MUTTER, EntityTypes.BEE, "Die Wabenmutter").hp(1600).dmg(9).spd(0.25).size(4.0).arm(8).kb(1).xp(900).boss("YELLOW", 4)
                .after((m, r) -> m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false)))
                .abilities(r -> list(hunt(), Parts.look()
                                .cube(Blocks.GOLD_BLOCK, 0.28, 0.78, 0.15, 0.1).ring(6)
                                .cube(Blocks.PEARLESCENT_FROGLIGHT, 0, 0.82, 0.15, 0.14).glow().pulse(0.1)
                                .block(orangeGlass, 0.4, 0.62, -0.1, 0.55, 0.04, 0.4).rot(0, 0, 14).flap(0.1, 0.62, 0, 22).mirror()
                                .cube(Blocks.HONEYCOMB_BLOCK, 0.7, 0.4, 0, 0.12).orbit(0.08).ring(5).phase(2, 9)
                                .cube(Blocks.OCHRE_FROGLIGHT, 0.9, 0.5, 0, 0.1).glow().orbit(-0.1).ring(4).phase(3, 9),
                        Moves.fight(
                                // Kein PowersNeuA.sting: der Todesstich toetet die Biene selbst (nur fuer Drohnen gedacht)
                                Moves.stab(60, 5).dmg(1.3).weight(16),
                                Moves.dash(90, 1, 9),
                                Powers.summon(220, DROHNE, 3, 6).weight(12),
                                PowersNeuA.swarm(160, 2),
                                Moves.bolts(60, 5, 40, 0.8, ParticleTypes.FALLING_HONEY, SoundEvents.BEE_STING),
                                Powers.ringShot(130, Elem.SAND, 12, 2),
                                PowersNeuA.glassfall(160, 10, orangeGlass.defaultBlockState()).phase(2),
                                PowersNeuA.petals(200, Elem.SAND, 8, 2, 2, 12).phase(2),
                                Powers.summon(260, STACHEL, 1, 2).phase(3),
                                Powers.spiral(180, Elem.SAND, 4, 60).phase(3),
                                PowersNeuA.pollen(150, 3.2, 0.14).phase(4)
                        ).gap(8, 14).rage(0.2).range(40).fly(5, 2.0, 0.22)
                                .on(2, Powers.dome(ZELLE, 4, 7, 0xF2B53A))
                                .on(4, Powers.dome(ZELLE, 5, 8, 0xFFD54A)))));
    }

    // ── Bausteine ──────────────────────────────────────────────────────

    @SafeVarargs
    private static List<Ability> list(Ability... a) { return new ArrayList<>(List.of(a)); }

    private static Ability hunt() { return Abilities.aggro(32); }

    /** Registrieren wie im Bestiarium: Vanilla-Zufall weg, Diener an den Herrn binden. */
    private static void add(MobSpec s) {
        BiConsumer<Mob, Integer> own = s.after;
        s.after = (m, r) -> { tidy(m); own.accept(m, r); };
        Hits.master(s.id);
        Mobs.register(s);
    }

    private static void tidy(Mob m) {
        m.removeAllEffects();
        for (Entity e : new ArrayList<>(m.getPassengers())) { e.stopRiding(); e.discard(); }
        AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.removeModifiers();
        AttributeInstance more = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (more != null) { more.removeModifiers(); more.setBaseValue(0); }
        m.setHealth(m.getMaxHealth());
        m.setCanPickUpLoot(false);
        m.setLeftHanded(false);
        if (m instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setCanBreakDoors(false);
    }

    private static void ghost(Mob m) {
        m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        m.setSilent(true);
    }

    /** Zellen entstehen dort, wo die Mutter schwebt: auf den Boden darunter setzen, damit man sie erreicht. */
    private static void ground(Mob m) {
        BlockPos b = m.blockPosition();
        int min = m.level().getMinY() + 1;
        for (int i = 0; i < 24 && b.getY() > min && m.level().getBlockState(b.below()).getCollisionShape(m.level(), b.below()).isEmpty(); i++) b = b.below();
        m.snapTo(m.getX(), b.getY(), m.getZ(), m.getYRot(), 0f);
    }

    /** Honig klebt: wer direkt neben dem Schleimer steht, wird langsamer. */
    private static Ability sticky() {
        return t -> {
            if (t.age % 20 != 0 || t.mob.getTarget() == null) return;
            for (ServerPlayer p : t.level().getEntitiesOfClass(ServerPlayer.class, t.mob.getBoundingBox().inflate(1.6))) {
                if (p.isCreative() || p.isSpectator()) continue;
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, true));
                t.level().sendParticles(ParticleTypes.LANDING_HONEY, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.3, 0.05, 0.3, 0);
            }
        };
    }

    /** Alle Kennungen (fuer Tests und Befehle). */
    public static List<String> ids() { return List.of(DROHNE, STACHEL, SCHLEIMER, RITTER, ZELLE, MUTTER); }

    static EntityType<?> type(String id) { MobSpec s = Mobs.SPECS.get(id); return s == null ? null : s.type; }
}
