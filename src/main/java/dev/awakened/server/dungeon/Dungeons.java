package dev.awakened.server.dungeon;

import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Verwaltet die laufenden Instanzen. */
public final class Dungeons {
    private Dungeons() {}

    private static final List<Instance> LIVE = new ArrayList<>();
    /** Gestorbene Dungeon-Mobs (sicherer als "Entity nicht gefunden", das auch bei entladenen Chunks passiert). */
    static final java.util.Set<java.util.UUID> DEAD = new java.util.HashSet<>();
    /** Nach dem Verlassen kurz nicht wieder ins Gate ziehen. */
    private static final java.util.Map<java.util.UUID, Long> COOLDOWN = new java.util.HashMap<>();

    /** Wer gerade herauskam, muss erst vom Gate weggehen, bevor es ihn wieder hineinzieht. */
    private static final java.util.Set<java.util.UUID> STEP_OUT = new java.util.HashSet<>();

    static void cooldown(ServerPlayer p) {
        COOLDOWN.put(p.getUUID(), Tasks.tick + 200);
        STEP_OUT.add(p.getUUID());
    }

    static boolean mustStepOut(ServerPlayer p) { return STEP_OUT.contains(p.getUUID()); }

    /** Admin: Sperre nach dem Verlassen aufheben. */
    static void uncool(ServerPlayer p) {
        COOLDOWN.remove(p.getUUID());
        STEP_OUT.remove(p.getUUID());
    }

    private static void stepOut(net.minecraft.server.MinecraftServer s) {
        STEP_OUT.removeIf(id -> {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null || p.level().dimension() == Instances.DUNGEON) return false;
            for (Gate g : Gates.OPEN) {
                if (g.dim.equals(p.level().dimension().identifier().toString())
                        && p.position().distanceToSqr(g.x, g.y + 1, g.z) < 9) return false;
            }
            return true;
        });
    }

    static boolean onCooldown(ServerPlayer p) {
        Long t = COOLDOWN.get(p.getUUID());
        return t != null && t > Tasks.tick;
    }

    static void init() {
        Tasks.everyTick(s -> {
            if (Tasks.tick % 10 == 0) stepOut(s);
            for (Instance i : new ArrayList<>(LIVE)) {
                try { i.tick(s); } catch (Exception e) {
                    dev.awakened.server.Awakened.LOG.error("Dungeon-Instanz " + i.gate.id, e);
                }
            }
        });
        Tasks.everyTick(s -> { if (Tasks.tick % 5 == 0) for (ServerPlayer p : s.getPlayerList().getPlayers()) spam(p); });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (!(e instanceof ServerPlayer p) || !src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || p.level().dimension() != Instances.DUNGEON) return true;
            // In der Sprunggrube entscheidet nur der Boden: Reset oder Void.
            Instance i = of(p);
            VoidFloor f = i == null ? null : i.pitFor(p, i.roomAt(p.getX(), p.getY(), p.getZ()));
            return f == null || !f.over(p.getX(), p.getZ());
        });
        // Am Boden liegende Beute im Blick behalten, auch wenn ihr Chunk entladen wird.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (!(e instanceof net.minecraft.world.entity.item.ItemEntity) || l.dimension() != Instances.DUNGEON) return;
            for (Instance i : LIVE) i.leftBehind.remove(e.getUUID());
            ((net.minecraft.world.entity.item.ItemEntity) e).setUnlimitedLifetime(); // Beute verfaellt im Dungeon nicht
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((e, l) -> {
            if (!(e instanceof net.minecraft.world.entity.item.ItemEntity it) || l.dimension() != Instances.DUNGEON || it.getItem().isEmpty()) return;
            if (e.getRemovalReason() != null && e.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK) return;
            for (Instance i : LIVE) if (!i.closed && i.region().contains(e.position())) i.leftBehind.put(e.getUUID(), it.getItem().copy());
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (Instance i : new ArrayList<>(LIVE)) { if (i.victory != null) i.victory.close(); i.salvage(); } });
        // Kuerzere Unverwundbarkeit nach Treffern, damit schnelles Klicken auch zaehlt.
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            var c = dev.awakened.server.core.Cfg.I.gates;
            if (c.spamAttacks && src.getDirectEntity() instanceof ServerPlayer && e.level().dimension() == Instances.DUNGEON && dev.awakened.server.mobs.Foes.foe(e))
                e.damageCooldownTime = Math.min(e.damageCooldownTime, 10 + Math.max(1, Math.min(10, c.spamHitTicks)));
        });
        Hooks.IN_INSTANCE.add(p -> of(p) != null);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (e.entityTags().stream().anyMatch(t -> t.startsWith("fs_inst:"))) DEAD.add(e.getUUID());
        });
        Hooks.INSTANCE_LEFT.add(Dungeons::cooldown);
        Hooks.INSTANCE_FALL.add(p -> { Instance i = of(p); if (i != null) i.fellOut(p); cooldown(p); });
    }

    private static final net.minecraft.resources.Identifier SPAM = net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.awakened.server.Awakened.ID, "dungeon_spam");

    /** In Dungeons laedt der Schlag nicht auf: jeder Klick trifft voll. */
    private static void spam(ServerPlayer p) {
        var a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        if (a == null) return;
        boolean want = dev.awakened.server.core.Cfg.I.gates.spamAttacks && p.level().dimension() == Instances.DUNGEON;
        if (want == a.hasModifier(SPAM)) return;
        if (want) a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SPAM, 1000, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        else a.removeModifier(SPAM);
    }

    /** Sprungstrecke: Traenke, Elytra und Bewegungskuenste nuetzen hier nichts. */
    public static boolean jumpArea(ServerPlayer p) {
        if (p.level().dimension() != Instances.DUNGEON) return false;
        Instance i = of(p);
        return i != null && i.jumpArea(p);
    }

    /** Gate, in dessen Lauf der Spieler gerade steckt, sonst null. */
    /** Gate, in dem der Spieler ist oder auf das er gerade wartet (Instanz entsteht noch). */
    public static Gate gateOf(ServerPlayer p) {
        for (Instance i : LIVE) if (!i.closed && i.has(p.getUUID())) return i.gate;
        return null;
    }

    public static Gate byId(long id) {
        for (Gate g : Gates.OPEN) if (g.id == id) return g;
        return null;
    }

    public static Instance of(ServerPlayer p) {
        for (Instance i : LIVE) if (i.players.contains(p.getUUID())) return i;
        return null;
    }

    /** Spieler laeuft ins Gate: erst das Gate-Menue (allein, Gruppe ...), Rueckkehrer direkt. */
    /** Nur fuer die Testlaeufe: Hineinlaufen fuehrt ohne Gate-Menue direkt hinein. */
    public static boolean direct;

    static void enter(ServerPlayer p, Gate g) { enter(p, g, false); }

    /** chosen = im Gate-Menue gewaehlt (oder einer Gruppe gefolgt): kein Menue, Sperrzeit aufheben. */
    public static void enter(ServerPlayer p, Gate g, boolean chosen) {
        if (chosen) { COOLDOWN.remove(p.getUUID()); STEP_OUT.remove(p.getUUID()); }
        if (of(p) != null || onCooldown(p)) return;
        ServerLevel lvl = Instances.level(p.level().getServer());
        if (lvl == null) {
            Msg.sys(p, "Die Dungeon-Dimension fehlt. Bitte dem Admin melden.");
            return;
        }
        if (g.ticksLeft <= 0 && !g.cleared && !p.isCreative()) {
            // Zeit um: nur noch fuer die, die drin sind, bis sie herauskommen.
            Msg.sys(p, Msg.t("Dieses Gate verschwindet gleich, niemand kommt mehr hinein.", net.minecraft.ChatFormatting.RED));
            cooldown(p);
            return;
        }
        if (g.tutorial && !p.getGameProfile().name().equals(g.opener)) {
            Msg.sys(p, "Das ist das Tutorial-Gate von " + g.opener + ". Dein eigenes bekommst du mit /tutorial.");
            cooldown(p);
            return;
        }
        boolean back = g.instance != null && !g.instance.closed && g.instance.knows(p.getUUID());
        if (g.closing || (g.cleared && (g.instance == null || g.instance.closed))) return;
        if (!chosen && !back && !g.cleared && !g.tutorial && !direct) {
            // Menue statt sofort hinein; Gear Score wird dort gezeigt, zu wenig sperrt nicht mehr.
            cooldown(p);
            dev.awakened.server.party.Party.gateMenu(p, g);
            return;
        }
        if (!g.cleared && !back && !p.isCreative() && !g.strong(p)) {
            int need = dev.awakened.server.gear.GearScore.need(g.rank()), have = dev.awakened.server.gear.GearScore.of(p);
            Msg.title(p, Msg.t("Auf eigene Gefahr", net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD), Msg.t("Gear Score " + have + " von " + need, net.minecraft.ChatFormatting.GRAY), 5, 40, 10);
        }
        if (g.instance == null || g.instance.closed) {
            if (!p.isCreative() && g.locked(p.getUUID())) { denied(p); return; }
            g.instance = new Instance(g, lvl);
            LIVE.add(g.instance);
        }
        g.instance.join(p);
    }

    static void denied(ServerPlayer p) {
        Msg.sys(p, Msg.t("Dein Versuch in diesem Gate ist vorbei. Such dir ein anderes.", net.minecraft.ChatFormatting.RED));
        Msg.privateSound(p, net.minecraft.sounds.SoundEvents.VILLAGER_NO, 0.6f, 0.8f);
        cooldown(p);
    }

    static void leave(ServerPlayer p) {
        Instance i = of(p);
        if (i == null) {
            if (p.level().dimension() == Instances.DUNGEON) Instances.leave(p);
            else Msg.sys(p, "Du bist in keinem Gate.");
            return;
        }
        if (!i.canLeave()) {
            Msg.sys(p, Msg.t("Das rote Gate lässt dich nicht gehen. Besiege den Boss.", net.minecraft.ChatFormatting.RED));
            return;
        }
        i.leave(p, true);
        cooldown(p);
        Msg.sys(p, i.cleared ? "Du hast das bezwungene Gate verlassen." : dev.awakened.server.core.Cfg.I.gates.oneTry ? "Du hast das Gate verlassen. Läuft der Versuch ohne euch ab, ist er vorbei (" + Math.max(1, dev.awakened.server.core.Cfg.I.gates.rejoinSeconds / 60) + " min)." : "Du hast das Gate verlassen. Es bleibt offen.");
    }

    static void forget(Instance i) { LIVE.remove(i); }

    /** Aus dem laufenden Gate nehmen, ohne Teleport (Hoellenschlund). Rueckkehrpunkt bleibt in PlayerData.retDim. */
    public static void kick(ServerPlayer p) { Instance i = of(p); if (i != null) i.leave(p, false); }

    static List<Instance> all() { return LIVE; }
}
