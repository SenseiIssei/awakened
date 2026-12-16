package dev.awakened.server.enchants;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Versteckte Runensets: traegt jemand vier Ruestungsteile mit je mindestens
 * einer Verzauberung ab Legendary, erwacht ein kleiner Bonus. Immer nur eines,
 * das speziellste zuerst; der Hinweis kommt einmal je Anmeldung und Set.
 */
public final class RuneSets {
    private RuneSets() {}

    public enum Set {
        THORNS("Dornen", "+2 Angriffsschaden", EnumSet.of(Ench.THORN_CROWN, Ench.REVENGE)),
        LIGHT("Licht", "langsame Heilung", EnumSet.of(Ench.HOLY_SHIELD, Ench.GUARDIANS)),
        SOUL("Seele", "+8 % Tempo", EnumSet.of(Ench.SOULBOUND)),
        LEGEND("Legende", "+4 Leben", null);

        final String title, bonus;
        /** Eine davon muss auf jedem Teil sein; null = irgendeine ab Legendary. */
        final EnumSet<Ench> need;

        Set(String title, String bonus, EnumSet<Ench> need) {
            this.title = title;
            this.bonus = bonus;
            this.need = need;
        }

        private boolean fits(EnumMap<Ench, Integer> piece) {
            for (Ench e : piece.keySet()) {
                if (need == null ? e.tier.ordinal() >= Tier.LEGENDARY.ordinal() : need.contains(e)) return true;
            }
            return false;
        }
    }

    public static final Identifier DAMAGE = Identifier.fromNamespaceAndPath(Awakened.ID, "rune_damage");
    public static final Identifier SPEED = Identifier.fromNamespaceAndPath(Awakened.ID, "rune_speed");

    private static final Map<UUID, EnumSet<Set>> HINTED = new HashMap<>();

    /** Aktives Set des Spielers oder null. */
    public static Set of(ServerPlayer p) {
        if (!Cfg.I.enchants.enabled || Worn.of(p).isEmpty()) return null;
        EnumSet<Set> left = EnumSet.allOf(Set.class);
        for (int i = 0; i < 4; i++) {
            EnumMap<Ench, Integer> piece = EData.held(p.getItemBySlot(Worn.SLOTS[i]));
            left.removeIf(s -> !s.fits(piece));
            if (left.isEmpty()) return null;
        }
        return left.iterator().next();
    }

    /** Alle 2 Sekunden aus Passive (LEGEND und LIGHT wirken dort direkt). */
    static void apply(ServerPlayer p, Set s) {
        Passive.modifier(p, p.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE, s == Set.THORNS ? 2 : 0, AttributeModifier.Operation.ADD_VALUE);
        Passive.modifier(p, p.getAttribute(Attributes.MOVEMENT_SPEED), SPEED, s == Set.SOUL ? 0.08 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (s == null || !HINTED.computeIfAbsent(p.getUUID(), k -> EnumSet.noneOf(Set.class)).add(s)) return;
        Msg.actionbar(p, Msg.t("Runenset erwacht: " + s.title + " (" + s.bonus + ")", ChatFormatting.GOLD, ChatFormatting.BOLD));
        Msg.privateSound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.4f);
    }

    static void forget(UUID id) {
        HINTED.remove(id);
    }
}
