package dev.awakened.server.buddy;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.i18n.Lang;
import dev.awakened.server.mobs.Mobs;
import dev.awakened.server.mobs.Tracked;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Begleiterinnen: vier eigene Figuren, freigeschaltet ueber Gate-Siege, kaempfen an der Seite
 * des Spielers. Eine pro Spieler gleichzeitig. Nie gespeichert als Entity: beim Betreten, Wiederbeleben
 * und Weltwechsel neu gerufen, beim Verlassen entfernt. Keine Begleiterin im Duell und in der PvP-Lobby.
 */
public final class Begleiter {
    private Begleiter() {}

    static final String TAG = "fs_buddy";
    private static final Map<UUID, Live> LIVE = new HashMap<>();
    /** Erschoepft bis Tick. */
    private static final Map<UUID, Long> REST = new HashMap<>();

    public static void init() {
        Tasks.everyTick(Begleiter::tick);
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            for (String root : new String[]{"begleiter", "buddy"}) {
                d.register(Commands.literal(root).executes(c -> { menu(c.getSource().getPlayerOrException()); return 1; })
                        .then(Commands.literal("rufen").then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Art.values()).map(a -> a.id).toList(), b))
                                .executes(c -> { call(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "name")); return 1; })))
                        .then(Commands.literal("weg").executes(c -> { dismiss(c.getSource().getPlayerOrException()); return 1; }))
                        .then(Commands.literal("admin").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("alle").executes(c -> {
                                    ServerPlayer p = c.getSource().getPlayerOrException();
                                    PlayerData dd = Store.get(p);
                                    for (Art a : Art.values()) dd.buddies.add(a.id);
                                    Store.save(p.getUUID());
                                    Msg.sys(p, Msg.t(en(p) ? "All companions unlocked." : "Alle Begleiterinnen freigeschaltet.", ChatFormatting.GREEN));
                                    return 1;
                                }))
                                .then(Commands.literal("geben").then(Commands.argument("spieler", net.minecraft.commands.arguments.EntityArgument.player())
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Art.values()).map(a -> a.id).toList(), b))
                                                .executes(c -> {
                                                    ServerPlayer t = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "spieler");
                                                    Art a = Art.of(StringArgumentType.getString(c, "name"));
                                                    if (a == null) return 0;
                                                    give(t, a);
                                                    c.getSource().sendSuccess(() -> Component.literal(a.name + " -> " + t.getGameProfile().name()), true);
                                                    return 1;
                                                }))))));
            }
        });
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> Tasks.later(1, () -> unlock(p)));
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> Tasks.later(40, () -> resummon(h.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> drop(h.player.getUUID()));
        ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> { drop(n.getUUID()); Tasks.later(20, () -> resummon(n)); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (Live l : LIVE.values()) l.despawn(); LIVE.clear(); });
        // Reste aus alten Laeufen (z. B. Absturz) entfernen
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (e.entityTags().contains(TAG) && !(e instanceof Host h && h.live != null) && !(e instanceof Live.Look)) e.discard();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(Begleiter::xpFromKill);
    }

    static boolean en(ServerPlayer p) { return Lang.english(p); }

    // ---------------------------------------------------------------- Erfahrung

    static int xp(ServerPlayer p, Art a) { return Store.get(p).buddyXp.getOrDefault(a.id, 0); }

    private static void xpFromKill(LivingEntity dead, net.minecraft.world.damagesource.DamageSource src) {
        if (!(dead instanceof Enemy) && !Mobs.isCustom(dead)) return;
        Entity k = src.getEntity();
        ServerPlayer owner = null;
        if (k instanceof Host h && h.live != null) owner = dead.level().getServer().getPlayerList().getPlayer(h.live.owner);
        else if (k instanceof ServerPlayer p) owner = p;
        if (owner == null) return;
        Live l = LIVE.get(owner.getUUID());
        if (l == null || l.host == null || l.host.distanceToSqr(dead) > 32 * 32) return;
        Tracked t = Mobs.get(dead);
        int gain = t == null ? 2 : t.spec.boss ? 40 : t.spec.elite ? 8 : 2;
        PlayerData d = Store.get(owner);
        int before = d.buddyXp.getOrDefault(l.art.id, 0);
        d.buddyXp.put(l.art.id, before + gain);
        int lv = Live.level(before + gain);
        if (lv > Live.level(before))
            Msg.sys(owner, Msg.t(en(owner) ? l.art.name + " reached level " + lv + "." : l.art.name + " hat Stufe " + lv + " erreicht.", ChatFormatting.LIGHT_PURPLE));
    }

    // ---------------------------------------------------------------- Freischalten

    /** Geschenk vom Admin: freischalten und Bescheid geben. */
    static void give(ServerPlayer p, Art a) {
        PlayerData d = Store.get(p);
        if (!d.buddies.add(a.id)) return;
        Store.save(p.getUUID());
        boolean e = en(p);
        Msg.sys(p, Component.empty()
                .append(Msg.t(e ? "New companion: " : "Neue Begleiterin: ", ChatFormatting.GOLD))
                .append(Msg.t(a.name + " (" + (e ? a.roleEn : a.roleDe) + ") ", ChatFormatting.LIGHT_PURPLE))
                .append(button(e ? "[Call]" : "[Rufen]", "/begleiter rufen " + a.id, e ? "Fights at your side" : "Kämpft an deiner Seite")));
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.2f);
    }

    private static void unlock(ServerPlayer p) {
        if (p.isRemoved()) return;
        PlayerData d = Store.get(p);
        boolean any = false;
        for (Art a : Art.values()) {
            if (d.buddies.contains(a.id) || !a.earned(d)) continue;
            d.buddies.add(a.id);
            any = true;
            boolean e = en(p);
            Msg.sys(p, Component.empty()
                    .append(Msg.t(e ? "New companion: " : "Neue Begleiterin: ", ChatFormatting.GOLD))
                    .append(Msg.t(a.name + " (" + (e ? a.roleEn : a.roleDe) + ") ", ChatFormatting.LIGHT_PURPLE))
                    .append(button(e ? "[Call]" : "[Rufen]", "/begleiter rufen " + a.id, e ? "Fights at your side" : "Kämpft an deiner Seite")));
        }
        if (any) Store.save(p.getUUID());
    }

    private static MutableComponent button(String label, String cmd, String hover) {
        return Component.literal(label).withStyle(st -> st.withColor(ChatFormatting.AQUA).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Msg.t(hover, ChatFormatting.GRAY))));
    }

    // ---------------------------------------------------------------- Menue

    static void menu(ServerPlayer p) {
        PlayerData d = Store.get(p);
        boolean e = en(p);
        Msg.sys(p, Msg.t(e ? "── Companions ──" : "── Begleiterinnen ──", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        for (Art a : Art.values()) {
            boolean has = d.buddies.contains(a.id);
            MutableComponent row = Component.empty()
                    .append(Msg.t(a.name + " ", has ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_GRAY))
                    .append(Msg.t((e ? a.roleEn : a.roleDe) + " ", ChatFormatting.GRAY));
            if (has) {
                int lv = Live.level(xp(p, a));
                row.append(Msg.t((e ? "Lv " : "Stufe ") + lv + "  ", ChatFormatting.YELLOW));
                row.append(Msg.t(a.skill(0, e) + ", " + a.skill(1, e) + ", " + a.skill(2, e) + "  ", ChatFormatting.DARK_AQUA));
                if (a.id.equals(d.buddy) && LIVE.containsKey(p.getUUID())) row.append(button(e ? "[Dismiss]" : "[Entlassen]", "/begleiter weg", e ? "Send her home" : "Schickt sie nach Hause"));
                else row.append(button(e ? "[Call]" : "[Rufen]", "/begleiter rufen " + a.id, e ? "Fights at your side" : "Kämpft an deiner Seite"));
            } else {
                row.append(Msg.t((e ? "Locked: " : "Gesperrt: ") + (e ? a.unlockEn : a.unlockDe), ChatFormatting.DARK_GRAY));
            }
            Msg.sys(p, row);
        }
    }

    // ---------------------------------------------------------------- Rufen

    static boolean blocked(ServerPlayer p) {
        return p.isSpectator() || Hooks.inDuel.test(p) || dev.awakened.server.pvp.PvpLobby.inside(p) || dev.awakened.server.pvp.Duel.fighting(p) || dev.awakened.server.hell.Hoellenschlund.bound(p);
    }

    static void call(ServerPlayer p, String id) {
        Art a = Art.of(id);
        boolean e = en(p);
        PlayerData d = Store.get(p);
        if (a == null) { Msg.sys(p, Msg.t(e ? "Unknown companion." : "Unbekannte Begleiterin.", ChatFormatting.RED)); return; }
        if (!d.buddies.contains(a.id)) { Msg.sys(p, Msg.t((e ? "Locked: " : "Gesperrt: ") + (e ? a.unlockEn : a.unlockDe), ChatFormatting.RED)); return; }
        if (blocked(p)) { Msg.sys(p, Msg.t(e ? "Companions stay home during duels and in the PvP lobby." : "Im Duell und in der PvP-Lobby bleiben Begleiterinnen zu Hause.", ChatFormatting.RED)); return; }
        Long rest = REST.get(p.getUUID());
        if (rest != null && Tasks.tick < rest && a.id.equals(d.buddy)) {
            Msg.sys(p, Msg.t(e ? a.name + " is still exhausted (" + (rest - Tasks.tick) / 20 + " s)." : a.name + " ist noch erschöpft (" + (rest - Tasks.tick) / 20 + " s).", ChatFormatting.GRAY));
            return;
        }
        drop(p.getUUID());
        REST.remove(p.getUUID());
        d.buddy = a.id;
        Store.save(p.getUUID());
        Live l = new Live(p, a);
        if (l.spawn(p)) {
            LIVE.put(p.getUUID(), l);
            Msg.sys(p, Msg.t(e ? a.name + " joins you." : a.name + " begleitet dich.", ChatFormatting.LIGHT_PURPLE));
        }
    }

    static void dismiss(ServerPlayer p) {
        PlayerData d = Store.get(p);
        d.buddy = "";
        Store.save(p.getUUID());
        REST.remove(p.getUUID());
        if (drop(p.getUUID())) Msg.sys(p, Msg.t(en(p) ? "Your companion went home." : "Deine Begleiterin ist nach Hause gegangen.", ChatFormatting.GRAY));
    }

    private static boolean drop(UUID id) {
        Live l = LIVE.remove(id);
        if (l == null) return false;
        l.despawn();
        return true;
    }

    /** Die gewaehlte Begleiterin wieder rufen (Betreten, Wiederbeleben, Weltwechsel, nach der Erschoepfung). */
    private static void resummon(ServerPlayer p) {
        if (p.isRemoved() || p.hasDisconnected() || LIVE.containsKey(p.getUUID()) || blocked(p)) return;
        PlayerData d = Store.get(p);
        Art a = Art.of(d.buddy);
        if (a == null || !d.buddies.contains(a.id)) return;
        Long rest = REST.get(p.getUUID());
        if (rest != null && Tasks.tick < rest) return;
        REST.remove(p.getUUID());
        Live l = new Live(p, a);
        if (l.spawn(p)) LIVE.put(p.getUUID(), l);
    }

    static void rest(UUID owner, long until) {
        REST.put(owner, until);
        LIVE.remove(owner);
    }

    // ---------------------------------------------------------------- Takt

    private static void tick(MinecraftServer s) {
        if (!LIVE.isEmpty()) {
            var it = LIVE.entrySet().iterator();
            while (it.hasNext()) {
                var en = it.next();
                Live l = en.getValue();
                ServerPlayer p = s.getPlayerList().getPlayer(en.getKey());
                if (p == null || l.gone || l.host == null || l.host.isRemoved() || l.look == null || l.look.isRemoved()
                        || p.level() != l.l || blocked(p) || !p.isAlive()) {
                    l.despawn();
                    it.remove();
                    continue;
                }
                l.tick(p);
            }
        }
        // Nach der Erschoepfung oder nach Duell/Lobby von selbst zurueck (nur alle 2 s pruefen)
        if (Tasks.tick % 40 == 0) for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (LIVE.containsKey(p.getUUID()) || !p.isAlive()) continue;
            if (!Store.get(p).buddy.isEmpty()) resummon(p);
        }
    }

    /** Fuer Tests: gerade gerufene Begleiterin des Spielers (oder null). */
    public static LivingEntity host(ServerPlayer p) { Live l = LIVE.get(p.getUUID()); return l == null ? null : l.host; }
    public static Entity look(ServerPlayer p) { Live l = LIVE.get(p.getUUID()); return l == null ? null : l.look; }
    public static void callForTest(ServerPlayer p, String id) { call(p, id); }
    public static void dismissForTest(ServerPlayer p) { dismiss(p); }
}
