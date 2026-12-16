package dev.awakened.server.mixin.vanilla;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Mitfahrer auf Spielern: startRiding lehnt in 26.3 Fahrzeuge ab, deren Typ nicht
 * gespeichert wird (Spieler). Fuer Anzeigen am Ruecken setzen wir den Teil, den
 * Vanilla nach der Pruefung tut, selbst: vehicle setzen, beim Fahrzeug eintragen.
 */
@Mixin(Entity.class)
public interface EntityRideAccess {
    @Accessor("vehicle") void fs$setVehicle(Entity vehicle);
    @Invoker("addPassenger") void fs$addPassenger(Entity passenger);
}
