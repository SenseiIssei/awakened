package dev.awakened.server.gear;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;

/** Art eines Teils. affixGroup: W Nahkampf, B Fernkampf, A Ruestung, S Schild, R Relikt. */
public enum GearType {
    HELM("Helm", 'A', EquipmentSlot.HEAD, 0, 0, false),
    BRUST("Brustpanzer", 'A', EquipmentSlot.CHEST, 0, 0, false),
    BEINE("Beinschutz", 'A', EquipmentSlot.LEGS, 0, 0, false),
    SCHUHE("Schuhe", 'A', EquipmentSlot.FEET, 0, 0, false),
    SCHWERT("Schwert", 'W', EquipmentSlot.MAINHAND, 1.0, 1.6, false),
    DOLCH("Dolch", 'W', EquipmentSlot.MAINHAND, 0.72, 2.3, false),
    AXT("Axt", 'W', EquipmentSlot.MAINHAND, 1.3, 1.0, false),
    STREITKOLBEN("Streitkolben", 'W', EquipmentSlot.MAINHAND, 1.05, 0.8, false),
    SPEER("Speer", 'W', EquipmentSlot.MAINHAND, 0.64, 1.05, true),
    DREIZACK("Dreizack", 'W', EquipmentSlot.MAINHAND, 1.1, 1.1, true),
    STAB("Stab", 'W', EquipmentSlot.MAINHAND, 0.6, 1.8, false),
    WERKZEUG("Werkzeug", 'W', EquipmentSlot.MAINHAND, 0.55, 1.2, false),
    BOGEN("Bogen", 'B', EquipmentSlot.MAINHAND, 0, 0, true),
    ARMBRUST("Armbrust", 'B', EquipmentSlot.MAINHAND, 0, 0, true),
    SCHILD("Schild", 'S', EquipmentSlot.OFFHAND, 0, 0, true),
    RELIKT("Relikt", 'R', null, 0, 0, false);

    public final String label;
    final char affixGroup;
    final EquipmentSlot slot;
    /** Anteil am Schwertschaden und Angriffe pro Sekunde. */
    final double damage, speed;
    /**
     * Der Rechtsklick gehoert schon dem Item (spannen, blocken, werfen): die
     * Faehigkeit braucht Schleichen, und die Abklingzeit laeuft nur intern,
     * sonst waere das Item so lange gar nicht benutzbar.
     */
    final boolean nativeUse;

    GearType(String label, char affixGroup, EquipmentSlot slot, double damage, double speed, boolean nativeUse) {
        this.label = label;
        this.affixGroup = affixGroup;
        this.slot = slot;
        this.damage = damage;
        this.speed = speed;
        this.nativeUse = nativeUse;
    }

    public boolean armor() { return affixGroup == 'A'; }
    public boolean weapon() { return affixGroup == 'W' || affixGroup == 'B' || affixGroup == 'S'; }
    public boolean relic() { return this == RELIKT; }
    /**
     * In Dungeons schlaegt jede Waffe gleich schnell (kein Aufladen). Damit
     * Dolche nicht wertlos und Aexte nicht die einzige Wahl sind, gleicht
     * dieser Faktor den Schaden dort an.
     */
    double spam() {
        return switch (this) {
            case DOLCH -> 1.28;
            case SPEER -> 1.40;
            case STAB -> 1.25;
            case AXT -> 0.86;
            case STREITKOLBEN -> 1.02;
            default -> 1;
        };
    }

    boolean bow() { return affixGroup == 'B'; }

    /** Schilde wirken in beiden Haenden. */
    EquipmentSlotGroup group() {
        return this == SCHILD ? EquipmentSlotGroup.HAND : EquipmentSlotGroup.bySlot(slot);
    }
}
