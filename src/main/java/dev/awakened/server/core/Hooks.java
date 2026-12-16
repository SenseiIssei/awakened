package dev.awakened.server.core;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.core.Rank;

import java.util.ArrayList;
import java.util.List;

/**
 * Gemeinsame Ereignisse zwischen den Modulen, damit z. B. Quests, Level und
 * Dungeons von einem Kill erfahren, ohne sich gegenseitig zu kennen.
 */
public final class Hooks {
    private Hooks() {}

    public interface Kill { void on(ServerPlayer killer, LivingEntity victim, DamageSource src); }

    public static final List<Kill> KILL = new ArrayList<>();

    public interface Clear { void on(ServerPlayer p, dev.awakened.server.core.Rank rank, String kind, int seconds); }
    public interface BossKill { void on(ServerPlayer p, String specId, dev.awakened.server.core.Rank rank); }
    public interface PlayerEvent { void on(ServerPlayer p); }

    /** Dungeon geschafft (kind: normal, timed, parkour, red). */
    public static final List<Clear> DUNGEON_CLEAR = new ArrayList<>();
    /** Ein Boss (eigener Mob mit boss=true) wurde von diesem Spieler (mit) besiegt. */
    public static final List<BossKill> BOSS_KILL = new ArrayList<>();
    /** Spieler ist in einer Instanz gefallen (wird stattdessen herausgeholt). */
    public static final List<PlayerEvent> INSTANCE_FALL = new ArrayList<>();
    /** Spieler wurde aus einer Instanz zurueckgebracht (Tod, Ausgang, Befehl, Beitritt). */
    public static final List<PlayerEvent> INSTANCE_LEFT = new ArrayList<>();
    /** Blutmond ueberlebt (am Morgen danach, alle Online-Spieler). */
    public static final List<PlayerEvent> BLOOD_MOON_SURVIVED = new ArrayList<>();

    /** Wird vom System-Modul gesetzt: Erfahrung geben (Spieler, Menge, Grund). */
    public static TriConsumer<ServerPlayer, Long, String> giveXp = (p, x, why) -> {};
    /** Wird vom Verzauberungs-Modul gesetzt: zufaelliges Buch einer Stufe (0 Simple .. 5 Heroic). */
    public static java.util.function.BiFunction<Integer, net.minecraft.util.RandomSource, net.minecraft.world.item.ItemStack> randomBook = (tier, r) -> net.minecraft.world.item.ItemStack.EMPTY;
    /** Wird vom Verzauberungs-Modul gesetzt: Schriftrollen/Spezialitems nach Id ("white_scroll", "black_scroll", ...). */
    public static java.util.function.Function<String, net.minecraft.world.item.ItemStack> specialItem = id -> net.minecraft.world.item.ItemStack.EMPTY;
    /** Wird vom Blutmond-Modul gesetzt. */
    public static java.util.function.BooleanSupplier bloodMoonActive = () -> false;
    /** Wird vom Dungeon-Modul gesetzt: Gate-Schluessel eines Rangs (Quest-Belohnung). */
    public static java.util.function.Function<dev.awakened.server.core.Rank, net.minecraft.world.item.ItemStack> gateKey = r -> net.minecraft.world.item.ItemStack.EMPTY;
    /** Ist der Spieler gerade Teil einer laufenden Instanz? (Dungeon-Modul und Strafzone melden sich hier an.) */
    public static final List<java.util.function.Predicate<ServerPlayer>> IN_INSTANCE = new ArrayList<>();
    /** Duell-Gegner: eigene Verzauberungen und Set-Effekte duerfen diesen Spieler treffen. */
    public static java.util.function.BiPredicate<ServerPlayer, ServerPlayer> duelFoe = (a, b) -> false;
    /** Beide im selben laufenden Duell (Kampfphase): Treffer erlaubt, auch ohne Server-PvP. */
    public static java.util.function.BiPredicate<ServerPlayer, ServerPlayer> duelPvp = (a, b) -> false;
    /** Steckt der Spieler in einem Duell (mit geliehener Ausruestung)? */
    public static java.util.function.Predicate<ServerPlayer> inDuel = p -> false;
    /** Toedlicher Treffer in der Dungeon-Dimension: true = selbst erledigt (z. B. Duell-Runde verloren), nicht herausholen. */
    public static final List<java.util.function.Predicate<ServerPlayer>> DEATH_GUARD = new ArrayList<>();

    /** Wird vom Dungeon-Modul gesetzt: naechstes offenes Gate (Rang, Richtung, Entfernung) oder null. */
    public static java.util.function.Function<ServerPlayer, net.minecraft.network.chat.Component> nearestGate = p -> null;
    /** Wird vom Dungeon-Modul gesetzt: Zeigt der Spieler gerade die Dungeon-Anzeige rechts? Dann pausiert die Status-Leiste. */
    public static java.util.function.Predicate<ServerPlayer> dungeonBoard = p -> false;
    /** Wird vom Begleiter-Modul gesetzt: wuerfelt einen sehr seltenen Wesen-Fund (Rang, Gluecksfaktor, Zufall), meist EMPTY. */
    public static PetRoll rollPet = (rank, luck, r) -> net.minecraft.world.item.ItemStack.EMPTY;
    public interface PetRoll { net.minecraft.world.item.ItemStack roll(dev.awakened.server.core.Rank rank, double luck, net.minecraft.util.RandomSource r); }
    /** Wird vom Begleiter-Modul gesetzt: serverweite Ansage eines Wesen-Funds. */
    public static java.util.function.BiConsumer<ServerPlayer, net.minecraft.world.item.ItemStack> announcePet = (p, s) -> {};
    /** Wird vom Ausruestungs-Modul gesetzt: Beute fuer Truhen und Bosse (Rang, Reich oder null, Gluecksfaktor, Zufall, Boss), oft leer. */
    public static GearRoll rollGear = (rank, realm, luck, r, boss) -> List.of();
    /** Wird vom Ausruestungs-Modul gesetzt: ein sicheres Teil fuer diesen Spieler (Rang, Reich). */
    public static SureGear sureGear = (p, rank, realm, r) -> net.minecraft.world.item.ItemStack.EMPTY;
    public interface SureGear { net.minecraft.world.item.ItemStack roll(ServerPlayer p, dev.awakened.server.core.Rank rank, String realm, net.minecraft.util.RandomSource r); }
    /** Fuer diesen Spieler wird gerade Beute gewuerfelt (bevorzugt seinen schwaechsten Platz), sonst null. */
    public static ServerPlayer lootFor;
    public interface GearRoll { List<net.minecraft.world.item.ItemStack> roll(dev.awakened.server.core.Rank rank, String realm, double luck, net.minecraft.util.RandomSource r, boolean boss); }
    /** Zusaetzlicher EXP-Faktor je Spieler (0.1 = +10 %): Verzauberungen, Begleiter. */
    public static final List<java.util.function.ToDoubleFunction<ServerPlayer>> XP_BONUS = new ArrayList<>();
    /** Zusaetzliche Begleiter-Staerke je Spieler (0.1 = +10 %): Verzauberung Wesenfluesterer. */
    public static final List<java.util.function.ToDoubleFunction<ServerPlayer>> PET_POWER = new ArrayList<>();
    /** Menues anderer Module fuer die Hauptseite (/menu); bis das Modul sie setzt, passiert nichts. */
    public static java.util.function.Consumer<ServerPlayer> openPets = p -> {};
    public static java.util.function.Consumer<ServerPlayer> openGates = p -> {};
    public static java.util.function.Consumer<ServerPlayer> openEnchanter = p -> {};

    public static double sum(List<java.util.function.ToDoubleFunction<ServerPlayer>> l, ServerPlayer p) {
        double d = 0;
        for (var f : l) try { d += f.applyAsDouble(p); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Bonus", e); }
        return d;
    }

    public interface TriConsumer<A, B, C> { void accept(A a, B b, C c); }

    /** Was ein Spieler gerade getan hat (fuer das Tutorial): "open:<Fenstertitel>", "forge_plus", "enchant" ... */
    public static final List<java.util.function.BiConsumer<ServerPlayer, String>> ACTION = new ArrayList<>();

    public static void act(ServerPlayer p, String what) {
        for (var a : ACTION) {
            try { a.accept(p, what); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Aktion " + what, e); }
        }
    }

    public static void init() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, src) -> {
            if (entity instanceof net.minecraft.world.entity.Mob m) {
                dev.awakened.server.mobs.Tracked t = Mobs.get(m);
                boolean boss = t != null ? t.spec.boss : m.entityTags().contains("fs_boss");
                if (boss) {
                    String id = Mobs.tagValue(m, "fs_id:");
                    Rank r = Rank.parse(String.valueOf(Mobs.tagValue(m, "fs_rank:")), Rank.F);
                    // Alle Spieler in der Naehe zaehlen als beteiligt.
                    for (ServerPlayer p : ((net.minecraft.server.level.ServerLevel) m.level()).getPlayers(q -> q.distanceToSqr(m) < 48 * 48)) {
                        for (BossKill b : BOSS_KILL) {
                            try { b.on(p, id, r); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Boss-Hook", e); }
                        }
                    }
                }
            }
            ServerPlayer p = killer(src);
            if (p == null && entity.getLastHurtByPlayer() instanceof ServerPlayer sp) p = sp;
            if (p == null || p == entity) return;
            for (Kill k : KILL) {
                try { k.on(p, entity, src); } catch (Exception e) { dev.awakened.server.Awakened.LOG.error("Kill-Hook", e); }
            }
        });
    }

    /** Spieler hinter einem Schaden (auch Pfeile und Diener mit Besitzer). */
    public static ServerPlayer killer(DamageSource src) {
        if (src == null) return null;
        Entity e = src.getEntity();
        if (e instanceof ServerPlayer p) return p;
        if (e instanceof Projectile pr && pr.getOwner() instanceof ServerPlayer p) return p;
        if (e != null) {
            String owner = Mobs.ownerTag(e);
            if (owner != null && e.level().getServer() != null) {
                return e.level().getServer().getPlayerList().getPlayer(java.util.UUID.fromString(owner));
            }
        }
        return null;
    }
}
