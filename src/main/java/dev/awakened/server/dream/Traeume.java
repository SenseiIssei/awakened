package dev.awakened.server.dream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.gear.Kisten;
import dev.awakened.server.mobs.MobSpec;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Die Traumwelt: wer nachts durchschlaeft, darf am Morgen einmal traeumen.
 * Gruppenmitglieder, die in derselben Nacht schlafen, landen im selben Traum.
 * Tod im Traum heisst nur aufwachen. Laeuft nur, solange jemand traeumt.
 */
public final class Traeume {
    private Traeume() {}

    /** Laufende Traeume (selten mehr als einer oder zwei). */
    static final List<Traum> ALL = new ArrayList<>();
    private static final Map<UUID, Long> SLEPT = new HashMap<>();
    /** Angebot fuer heute: Spieler -> bis zu diesem Takt. */
    private static final Map<UUID, Long> OFFER = new HashMap<>();
    /** Traeume, die waehrend der Nacht schon um das Bett gebaut werden. */
    private static final Map<UUID, Traum> PRE = new HashMap<>();
    private static final RandomSource RND = RandomSource.create();
    private static long next = 1;
    /** Fuer Tests und Admin: naechstes Gesetz. */
    public static Traum.Gesetz FORCE;

    static final int DUST_CRATE = 25, DUST_MYTH = 140;

    public static void init() {
        Mobs.register(new MobSpec("traum_mahr", EntityTypes.VEX, "Mahr").hp(14).dmg(3).spd(0.32).xp(8));
        Mobs.register(new MobSpec("traum_alb", EntityTypes.VEX, "Alb").hp(40).dmg(5).spd(0.3).size(1.8).xp(20).elite());

        EntitySleepEvents.START_SLEEPING.register((e, pos) -> {
            if (!(e instanceof ServerPlayer p)) return;
            SLEPT.put(p.getUUID(), Tasks.tick);
            prepare(p, pos);
        });
        EntitySleepEvents.STOP_SLEEPING.register((e, pos) -> {
            if (!(e instanceof ServerPlayer p)) return;
            Traum pre = PRE.remove(p.getUUID());
            Long at = SLEPT.remove(p.getUUID());
            boolean night = at != null && Tasks.tick - at >= 90 && p.level().dimension() == Level.OVERWORLD
                    && ((ServerLevel) p.level()).getOverworldClockTime() % 24000L <= 3000; // nur wer bis zum Morgen schlief
            if (!night) { if (pre != null) pre.end(); return; }
            if (pre != null) {
                // Wie im Schlaf hinuebergleiten: gleich schwarz, dann im Traumbett aufwachen.
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 0, false, false));
                Tasks.later(1, () -> shift(p, pre));
                return;
            }
            Tasks.later(10, () -> offer(p));
        });
        // Betten explodieren in der Traumwelt: dort nicht anklickbar.
        UseBlockCallback.EVENT.register((pl, world, hand, hit) -> {
            if (pl instanceof ServerPlayer sp && of(sp) != null && world.getBlockState(hit.getBlockPos()).is(BlockTags.BEDS)) {
                Msg.actionbar(sp, Msg.t("Im Traum schläft man nicht noch einmal ein.", ChatFormatting.LIGHT_PURPLE));
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        Hooks.IN_INSTANCE.add(p -> of(p) != null);
        Hooks.DEATH_GUARD.add(p -> {
            Traum t = of(p);
            if (t == null) return false;
            p.setHealth(p.getMaxHealth());
            p.clearFire();
            p.getFoodData().setFoodLevel(20);
            Msg.title(p, Msg.t("AUFGEWACHT", ChatFormatting.GRAY, ChatFormatting.BOLD), Msg.t("Im Traum stirbt man nicht. Man wacht nur auf.", ChatFormatting.DARK_GRAY), 5, 50, 15);
            Tasks.later(1, () -> t.wake(p, false, "gestorben"));
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            for (String tag : e.entityTags()) if (tag.startsWith("fs_traum:")) {
                long id = Long.parseLong(tag.substring(9));
                for (Traum t : ALL) if (t.id == id) t.mahrDown(e, src.getEntity() instanceof ServerPlayer sp ? sp : null);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            Traum t = of(h.player);
            if (t != null) t.players.remove(h.player.getUUID());
            OFFER.remove(h.player.getUUID());
            Traum pre = PRE.remove(h.player.getUUID());
            if (pre != null) pre.end();
        });
        Tasks.everyTick(s -> {
            if (ALL.isEmpty()) return;
            ALL.removeIf(t -> {
                try { return !t.tick(); } catch (Exception ex) { dev.awakened.server.Awakened.LOG.error("Traum", ex); t.end(); return true; }
            });
            if (Tasks.tick % 200 == 0) OFFER.values().removeIf(v -> v < Tasks.tick);
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("traum").executes(c -> { menu(c.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("ein").executes(c -> { accept(c.getSource().getPlayerOrException()); return 1; }))
                    .then(Commands.literal("aufwachen").executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        Traum t = of(p);
                        if (t == null) { Msg.sys(p, "Du träumst gerade nicht."); return 0; }
                        t.wake(p, false, "befehl");
                        return 1;
                    }))
                    .then(Commands.literal("auto").then(Commands.argument("an", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("an", "aus"), b))
                            .executes(c -> { ServerPlayer p = c.getSource().getPlayerOrException(); auto(p, !"aus".equalsIgnoreCase(StringArgumentType.getString(c, "an"))); return 1; }))));
            d.register(Commands.literal("fstraum").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("start").then(Commands.argument("spieler", EntityArgument.players())
                            .executes(c -> adminStart(c.getSource(), EntityArgument.getPlayers(c, "spieler"), null))
                            .then(Commands.argument("gesetz", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Traum.Gesetz.values()).map(g -> g.name().toLowerCase()).toList(), b))
                                    .executes(c -> {
                                        Traum.Gesetz g;
                                        try { g = Traum.Gesetz.valueOf(StringArgumentType.getString(c, "gesetz").toUpperCase()); } catch (IllegalArgumentException e) { c.getSource().sendFailure(Msg.t("Unbekanntes Gesetz.", ChatFormatting.RED)); return 0; }
                                        return adminStart(c.getSource(), EntityArgument.getPlayers(c, "spieler"), g);
                                    }))))
                    .then(Commands.literal("funken").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 500))
                            .executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                                Traum t = of(p);
                                if (t == null) { c.getSource().sendFailure(Msg.t(p.getGameProfile().name() + " träumt nicht.", ChatFormatting.RED)); return 0; }
                                t.spark(p, IntegerArgumentType.getInteger(c, "anzahl"), 0);
                                c.getSource().sendSuccess(() -> Msg.t("Traum: " + t.info(), ChatFormatting.GREEN), true);
                                return 1;
                            }))))
                    .then(Commands.literal("klarheit").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("wert", IntegerArgumentType.integer(0, 100))
                            .executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                                Traum t = of(p);
                                if (t == null) { c.getSource().sendFailure(Msg.t(p.getGameProfile().name() + " träumt nicht.", ChatFormatting.RED)); return 0; }
                                t.clarity = IntegerArgumentType.getInteger(c, "wert");
                                c.getSource().sendSuccess(() -> Msg.t("Traum: " + t.info(), ChatFormatting.GREEN), true);
                                return 1;
                            }))))
                    .then(Commands.literal("ende").then(Commands.argument("spieler", EntityArgument.player()).executes(c -> {
                        ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                        Traum t = of(p);
                        if (t == null) { c.getSource().sendFailure(Msg.t(p.getGameProfile().name() + " träumt nicht.", ChatFormatting.RED)); return 0; }
                        t.wake(p, false, "admin");
                        c.getSource().sendSuccess(() -> Msg.t(p.getGameProfile().name() + " ist aufgewacht.", ChatFormatting.GREEN), true);
                        return 1;
                    })))
                    .then(Commands.literal("staub").then(Commands.argument("spieler", EntityArgument.player()).then(Commands.argument("wert", IntegerArgumentType.integer(0, 1000000))
                            .executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "spieler");
                                Store.get(p).dreamDust = IntegerArgumentType.getInteger(c, "wert");
                                c.getSource().sendSuccess(() -> Msg.t(p.getGameProfile().name() + ": " + Store.get(p).dreamDust + " Traumstaub", ChatFormatting.GREEN), true);
                                return 1;
                            }))))
                    .then(Commands.literal("liste").executes(c -> {
                        if (ALL.isEmpty()) c.getSource().sendSuccess(() -> Msg.t("Niemand träumt.", ChatFormatting.GRAY), false);
                        for (Traum t : ALL) c.getSource().sendSuccess(() -> Msg.t("Traum " + t.id + ": " + t.players.size() + " Spieler, " + t.info(), ChatFormatting.LIGHT_PURPLE), false);
                        return 1;
                    })));
        });
    }

    public static Traum of(ServerPlayer p) {
        for (Traum t : ALL) if (!t.ended && (t.players.contains(p.getUUID()) || !t.built && t.dreamers.contains(p.getUUID()))) return t;
        return null;
    }

    /** Fuer Tests: laeuft ein Traum fuer diesen Spieler? */
    public static boolean dreaming(ServerPlayer p) { return of(p) != null; }

    /** Tag-Nummer der Oberwelt (eine Nacht = ein Traum). */
    private static long day(ServerPlayer p) { return p.level().getServer().overworld().getOverworldClockTime() / 24000L; }

    static void offer(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened || p.isRemoved() || of(p) != null) return;
        if (d.dreamNight == day(p)) return;
        OFFER.put(p.getUUID(), Tasks.tick + 20L * 60);
        if (!d.dreamAsk) { Tasks.later(5, () -> accept(p)); return; }
        Component yes = Component.literal("[Träumen]").withStyle(st -> st.withColor(ChatFormatting.LIGHT_PURPLE).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/traum ein")).withHoverEvent(new HoverEvent.ShowText(Msg.t("Zurück in den Traum von heute Nacht", ChatFormatting.GRAY))));
        Component always = Component.literal("[Immer]").withStyle(st -> st.withColor(ChatFormatting.DARK_PURPLE)
                .withClickEvent(new ClickEvent.RunCommand("/traum auto an")).withHoverEvent(new HoverEvent.ShowText(Msg.t("Nach jeder Nacht gleich träumen", ChatFormatting.GRAY))));
        Msg.sys(p, Component.empty().append(Msg.t("Du erinnerst dich an einen Traum ... ", ChatFormatting.LIGHT_PURPLE)).append(yes).append(Component.literal(" ")).append(always));
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 1.4f);
    }

    static void accept(ServerPlayer p) {
        if (of(p) != null) { Msg.sys(p, "Du träumst schon."); return; }
        Long until = OFFER.get(p.getUUID());
        if (until == null || until < Tasks.tick) { Msg.sys(p, Msg.t("Träumen kannst du nur am Morgen nach einer durchschlafenen Nacht.", ChatFormatting.GRAY)); return; }
        if (blocked(p)) return;
        OFFER.remove(p.getUUID());
        Store.get(p).dreamNight = day(p);
        // Gemeinsamer Traum: ein Gruppenmitglied traeumt gerade erst seit kurzem
        for (ServerPlayer q : dev.awakened.server.party.Party.online(p)) {
            if (q == p) continue;
            Traum t = of(q);
            if (t != null && !t.ended && (!t.built || t.age < 20 * 60)) {
                Msg.sys(p, Msg.t("Du träumst denselben Traum wie " + q.getGameProfile().name() + ".", ChatFormatting.LIGHT_PURPLE));
                t.join(p);
                return;
            }
        }
        start(List.of(p), p, null);
    }

    /** Beim Hinlegen: den Traum um das Bett schon bauen, solange die Nacht vergeht. */
    private static void prepare(ServerPlayer p, BlockPos bed) {
        Traum old = PRE.remove(p.getUUID());
        if (old != null) old.end();
        PlayerData d = Store.get(p);
        if (!d.awakened || d.dreamAsk || of(p) != null || p.level().dimension() != Level.OVERWORLD) return;
        if (dev.awakened.server.dungeon.Dungeons.of(p) != null || Hooks.inDuel.test(p)) return;
        long clock = ((ServerLevel) p.level()).getOverworldClockTime();
        long morning = clock / 24000L + (clock % 24000L >= 12000 ? 1 : 0);
        if (d.dreamNight == morning) return;
        ServerLevel dl = Instances.level(p.level().getServer());
        if (dl == null) return;
        Traum.Gesetz[] all = Traum.Gesetz.values();
        Traum.Gesetz g = FORCE != null ? FORCE : all[RND.nextInt(all.length)];
        FORCE = null;
        Traum t = new Traum(next++, dl, (ServerLevel) p.level(), bed, g, d.rank(), RandomSource.create(RND.nextLong()));
        t.hold = true;
        t.bedWake = true;
        BlockState s = p.level().getBlockState(bed);
        if (s.is(BlockTags.BEDS) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) t.bedHead = s;
        ALL.add(t);
        PRE.put(p.getUUID(), t);
    }

    /** Am Morgen: ohne Knopf direkt im Traumbett aufwachen (oder in den Traum der Gruppe). */
    private static void shift(ServerPlayer p, Traum pre) {
        if (p.isRemoved() || pre.ended || of(p) != null || blocked(p)) { pre.end(); p.removeEffect(MobEffects.BLINDNESS); return; }
        Store.get(p).dreamNight = day(p);
        OFFER.remove(p.getUUID());
        for (ServerPlayer q : dev.awakened.server.party.Party.online(p)) {
            if (q == p) continue;
            Traum t = of(q);
            if (t != null && !t.ended && (!t.built || t.age < 20 * 60)) {
                pre.end();
                Msg.sys(p, Msg.t("Du träumst denselben Traum wie " + q.getGameProfile().name() + ".", ChatFormatting.LIGHT_PURPLE));
                t.join(p);
                return;
            }
        }
        pre.release();
        Msg.title(p, Msg.t("Du schläfst ein ...", ChatFormatting.LIGHT_PURPLE), Msg.t("", ChatFormatting.GRAY), 0, 40, 10);
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.7f);
        pre.join(p);
    }

    private static boolean blocked(ServerPlayer p) {
        if (p.level().dimension() == Instances.DUNGEON || dev.awakened.server.dungeon.Dungeons.of(p) != null || Hooks.inDuel.test(p)) {
            Msg.sys(p, Msg.t("Gerade nicht: erst zurück in die Oberwelt.", ChatFormatting.RED));
            return true;
        }
        if (p.level().dimension() != Level.OVERWORLD) { Msg.sys(p, Msg.t("Träume gibt es nur in der Oberwelt.", ChatFormatting.RED)); return true; }
        return false;
    }

    /** Neuer Traum um die Fuesse des ersten Spielers. */
    static Traum start(List<ServerPlayer> group, ServerPlayer lead, Traum.Gesetz law) {
        ServerLevel dl = Instances.level(lead.level().getServer());
        if (dl == null) return null;
        Traum.Gesetz[] all = Traum.Gesetz.values();
        Traum.Gesetz g = law != null ? law : FORCE != null ? FORCE : all[RND.nextInt(all.length)];
        FORCE = null;
        Traum t = new Traum(next++, dl, (ServerLevel) lead.level(), lead.blockPosition(), g, Store.get(lead).rank(), RandomSource.create(RND.nextLong()));
        ALL.add(t);
        for (ServerPlayer q : group) {
            Msg.title(q, Msg.t("Du schläfst ein ...", ChatFormatting.LIGHT_PURPLE), Msg.t("", ChatFormatting.GRAY), 10, 40, 10);
            t.join(q);
        }
        return t;
    }

    /** Belohnung beim Aufwachen: klar = alles, sonst die Haelfte. */
    static void reward(ServerPlayer p, Traum t, boolean lucid, String why) {
        PlayerData d = Store.get(p);
        int f = t.sparks;
        d.dreams++;
        d.dreamBest = Math.max(d.dreamBest, f);
        int dust = lucid ? f + 5 : f / 2;
        d.dreamDust += dust;
        long xp = Math.round(f * (lucid ? 18 : 9) * (1 + 0.3 * t.rank.ordinal()));
        if (xp > 0) Hooks.giveXp.accept(p, xp, "Traum");
        List<ItemStack> got = new ArrayList<>();
        if (lucid) {
            d.lucidDreams++;
            got.add(Kisten.of(Kisten.Tier.valueOf(t.rank.name())));
            if (f >= t.goal * 2) got.add(Kisten.of(Kisten.Tier.valueOf(Rank.values()[Math.min(Rank.SSS.ordinal(), t.rank.ordinal() + 1)].name())));
            dev.awakened.server.system.Titles.check(p);
        }
        for (ItemStack s : got) if (!p.getInventory().add(s) && !s.isEmpty()) Collect.add(p.getUUID(), List.of(s));
        Component head = lucid ? Msg.t("Klarer Traum: ", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD) : Msg.t("Aufgewacht: ", ChatFormatting.GRAY);
        Msg.sys(p, Component.empty().append(head).append(Msg.t(f + " Funken, +" + dust + " Traumstaub (" + d.dreamDust + "), +" + xp + " EXP" + (got.isEmpty() ? "" : ", " + got.size() + " Kiste" + (got.size() > 1 ? "n" : "")), ChatFormatting.WHITE)));
        if (!lucid && f < t.goal) Msg.sys(p, Msg.t("Mit " + t.goal + " Funken öffnet sich der Traumkern. Dort wird der Traum klar und bringt eine Kiste.", ChatFormatting.DARK_GRAY));
    }

    static void auto(ServerPlayer p, boolean on) {
        Store.get(p).dreamAsk = !on;
        Msg.sys(p, Msg.t(on ? "Nach jeder Nacht wachst du gleich im Traum auf. (/traum auto aus)" : "Träume musst du jetzt wieder selbst annehmen.", ChatFormatting.LIGHT_PURPLE));
    }

    private static int adminStart(CommandSourceStack src, java.util.Collection<ServerPlayer> ps, Traum.Gesetz g) {
        List<ServerPlayer> l = new ArrayList<>();
        for (ServerPlayer p : ps) if (of(p) == null && p.level().dimension() == Level.OVERWORLD) l.add(p);
        if (l.isEmpty()) { src.sendFailure(Msg.t("Niemand passt (Oberwelt, nicht schon im Traum).", ChatFormatting.RED)); return 0; }
        Traum t = start(l, l.get(0), g);
        if (t == null) return 0;
        src.sendSuccess(() -> Msg.t("Traum " + t.id + " (" + t.law.title + ") für " + l.size() + " Spieler.", ChatFormatting.GREEN), true);
        return 1;
    }

    // ── Menue ───────────────────────────────────────────────────────────

    public static void menu(ServerPlayer p) {
        PlayerData d = Store.get(p);
        Gui g = new Gui(3, Msg.t("Traumwelt", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        g.set(10, ItemB.of(Items.BED.pick(net.minecraft.world.item.DyeColor.PINK)).name("Träumen", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Schlaf eine Nacht durch, am Morgen darfst du träumen.", ChatFormatting.GRAY)
                .lore("Der Traum baut deine Umgebung nach, in Traumfarben.", ChatFormatting.GRAY)
                .lore("Sammle Traumfunken, sie halten dich klar.", ChatFormatting.GRAY)
                .lore("Unter 30 % Klarheit kippt der Traum in einen Albtraum.", ChatFormatting.GRAY)
                .lore("Genug Funken öffnen den Traumkern: ein klarer Traum mit Kiste.", ChatFormatting.GRAY)
                .lore("Deine Gruppe träumt mit, wenn sie in derselben Nacht schläft.", ChatFormatting.GRAY)
                .blank().lore("Im Traum verlierst du nichts.", ChatFormatting.DARK_GRAY).build());
        g.set(12, ItemB.of(Items.AMETHYST_SHARD).name("Dein Traumbuch", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .lore("Träume: " + d.dreams, ChatFormatting.WHITE)
                .lore("Klare Träume: " + d.lucidDreams, ChatFormatting.WHITE)
                .lore("Meiste Funken: " + d.dreamBest, ChatFormatting.WHITE)
                .lore("Traumstaub: " + d.dreamDust, ChatFormatting.GOLD).build());
        boolean now = !d.dreamAsk;
        g.set(14, ItemB.of(Items.DYE.pick(now ? net.minecraft.world.item.DyeColor.LIME : net.minecraft.world.item.DyeColor.GRAY)).name(now ? "Sofort träumen: an" : "Sofort träumen: aus", now ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD)
                .lore("An: nach der Nacht wachst du gleich im Traumbett auf.", ChatFormatting.GRAY)
                .lore("Aus: am Morgen fragt der Chat erst nach.", ChatFormatting.GRAY)
                .lore("Klick: umschalten", ChatFormatting.YELLOW).build(), c -> { auto(c.player(), Store.get(c.player()).dreamAsk); menu(c.player()); });
        Rank r = d.rank();
        g.set(15, ItemB.of(Items.CHEST).name("Kiste deines Rangs (" + r.name() + ")", ChatFormatting.GOLD, ChatFormatting.BOLD)
                .lore("Preis: " + DUST_CRATE + " Traumstaub", d.dreamDust >= DUST_CRATE ? ChatFormatting.GREEN : ChatFormatting.RED)
                .lore("Klick: tauschen", ChatFormatting.YELLOW).build(), c -> { buy(c.player(), DUST_CRATE, Kisten.Tier.valueOf(Store.get(c.player()).rank().name())); menu(c.player()); });
        g.set(16, ItemB.of(Items.VAULT).name("Mythoskiste", ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .lore("Preis: " + DUST_MYTH + " Traumstaub", d.dreamDust >= DUST_MYTH ? ChatFormatting.GREEN : ChatFormatting.RED)
                .lore("Klick: tauschen", ChatFormatting.YELLOW).build(), c -> { buy(c.player(), DUST_MYTH, Kisten.Tier.MYTHOS); menu(c.player()); });
        Traum t = of(p);
        if (t != null) g.set(22, ItemB.of(Items.CLOCK).name("Aufwachen", ChatFormatting.GRAY, ChatFormatting.BOLD).lore(t.info(), ChatFormatting.LIGHT_PURPLE)
                .lore("Klick: aufwachen (halbe Belohnung)", ChatFormatting.YELLOW).build(), c -> { c.player().closeContainer(); Traum x = of(c.player()); if (x != null) x.wake(c.player(), false, "befehl"); });
        g.fillDefault();
        g.open(p);
    }

    private static void buy(ServerPlayer p, int price, Kisten.Tier tier) {
        PlayerData d = Store.get(p);
        if (d.dreamDust < price) { Msg.sys(p, Msg.t("Zu wenig Traumstaub (" + d.dreamDust + "/" + price + ").", ChatFormatting.RED)); return; }
        d.dreamDust -= price;
        ItemStack s = Kisten.of(tier);
        if (!p.getInventory().add(s) && !s.isEmpty()) Collect.add(p.getUUID(), List.of(s));
        Msg.sys(p, Msg.t("Getauscht: " + tier.title + " für " + price + " Traumstaub.", ChatFormatting.GOLD));
        Msg.privateSound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f);
    }

    // ── Fuer Tests ──────────────────────────────────────────────────────

    /** Angebot setzen, als haette der Spieler gerade durchgeschlafen. */
    public static void testOffer(ServerPlayer p) { OFFER.put(p.getUUID(), Tasks.tick + 1200); }
    public static List<Traum> all() { return ALL; }
    public static void endAll() { for (Traum t : new ArrayList<>(ALL)) t.end(); ALL.clear(); }
}
