package dev.awakened.server.mobs;

/**
 * Eine Faehigkeit eines eigenen Mobs. `tick` laeuft jeden Server-Tick, solange
 * der Mob lebt und geladen ist; Abklingzeiten verwaltet Tracked.
 */
public interface Ability {
    void tick(Tracked t);

    /** Wird beim Phasenwechsel eines Bosses aufgerufen (Phase 2, 3 ...). */
    default void phase(Tracked t, int phase) {}
}
