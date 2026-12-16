package dev.awakened.server.dungeon;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * An Sprungstrecken springt jeder gleich: Sprungkraft, Langsamer Fall,
 * Schweben und Tempo werden solange weggelegt und danach mit der restlichen
 * Dauer zurueckgegeben; Tempo, Sprunghoehe, Schwerkraft, Stufe und Groesse
 * wirken wie bei einem gewoehnlichen Spieler.
 */
final class Sprungbann {
    private Sprungbann() {}

    private static final List<Holder<MobEffect>> WEG = List.of(MobEffects.JUMP_BOOST, MobEffects.SLOW_FALLING, MobEffects.LEVITATION, MobEffects.SPEED);
    private static final List<Holder<Attribute>> GLEICH = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.GRAVITY, Attributes.STEP_HEIGHT, Attributes.SCALE);
    private static final Identifier ID = Identifier.fromNamespaceAndPath(Awakened.ID, "sprungbann");
    private static final Identifier SPRINT = Identifier.withDefaultNamespace("sprinting");
    /** Weggelegte Wirkungen. */
    private static final Map<UUID, Map<Holder<MobEffect>, MobEffectInstance>> LAGER = new HashMap<>();

    static void init() {
        Tasks.everyTick(s -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                boolean hier = !p.isCreative() && !p.isSpectator() && p.isAlive() && Dungeons.jumpArea(p);
                if (hier) nehmen(p);
                else if (LAGER.containsKey(p.getUUID())) geben(p);
                if (hier || Tasks.tick % 5 == 0) angleichen(p, hier);
            }
        });
        // Vor dem Speichern zurueckgeben
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { geben(h.player); angleichen(h.player, false); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) geben(p); });
    }

    private static void nehmen(ServerPlayer p) {
        Map<Holder<MobEffect>, MobEffectInstance> l = LAGER.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        for (Holder<MobEffect> e : WEG) {
            MobEffectInstance i = p.getEffect(e);
            if (i == null) continue;
            MobEffectInstance alt = l.get(e);
            boolean mehr = alt == null || i.getAmplifier() > alt.getAmplifier()
                    || i.getAmplifier() == alt.getAmplifier() && (i.isInfiniteDuration() || !alt.isInfiniteDuration() && i.getDuration() > alt.getDuration());
            if (mehr) l.put(e, new MobEffectInstance(i));
            p.removeEffect(e);
        }
    }

    private static void geben(ServerPlayer p) {
        Map<Holder<MobEffect>, MobEffectInstance> l = LAGER.remove(p.getUUID());
        if (l == null || !p.isAlive()) return;
        for (MobEffectInstance i : l.values()) p.addEffect(i);
    }

    /** Weggelegte Wirkungen dieses Spielers (nach dem Tod im Dungeon verfallen sie wie alle anderen). */
    static void vergessen(UUID id) { LAGER.remove(id); }
    static int gelagert(UUID id) { Map<Holder<MobEffect>, MobEffectInstance> l = LAGER.get(id); return l == null ? 0 : l.size(); }

    /** Gegenmodifikator, der alle Boni ausser dem Sprinten aufhebt. */
    private static void angleichen(ServerPlayer p, boolean an) {
        for (Holder<Attribute> h : GLEICH) {
            AttributeInstance a = p.getAttribute(h);
            if (a == null) continue;
            AttributeModifier hat = a.getModifier(ID);
            if (!an) { if (hat != null) a.removeModifier(ID); continue; }
            double basis = a.getBaseValue(), plus = 0, mal = 0, ganz = 1;
            for (AttributeModifier m : a.getModifiers()) {
                if (m.id().equals(ID) || m.id().equals(SPRINT)) continue;
                switch (m.operation()) {
                    case ADD_VALUE -> plus += m.amount();
                    case ADD_MULTIPLIED_BASE -> mal += m.amount();
                    case ADD_MULTIPLIED_TOTAL -> ganz *= 1 + m.amount();
                }
            }
            double wert = (basis + plus) * (1 + mal) * ganz;
            double soll = wert <= 1e-6 ? 0 : basis / wert - 1;
            if (Math.abs(soll) < 1e-5) { if (hat != null) a.removeModifier(ID); continue; }
            if (hat != null && Math.abs(hat.amount() - soll) < 1e-6) continue;
            if (hat != null) a.removeModifier(ID);
            a.addTransientModifier(new AttributeModifier(ID, soll, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
