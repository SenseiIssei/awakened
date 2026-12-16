package dev.awakened.server.system;

import dev.awakened.server.core.Collect;
import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Foes;
import dev.awakened.server.mobs.Mobs;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Jede Woche gelten in allen Gates zwei Regeln: eine, die hilft, und eine, die es schwerer macht. */
public final class Weekly {
    private Weekly() {}

    public enum Rule {
        BEUTE(true, "Reiche Woche", "Jedes bezwungene Gate gibt ein Teil mehr.", Items.CHEST),
        EILE(true, "Woche der Eile", "Schnelle Siege geben ein Teil mehr.", Items.CLOCK),
        WISSEN(true, "Woche des Wissens", "Gates geben halb so viel EXP dazu.", Items.EXPERIENCE_BOTTLE),
        SEELEN(true, "Woche der Seelen", "Besiegte Gegner heilen dich ein wenig.", Items.SOUL_LANTERN),
        SPRUNG(true, "Woche der Springer", "Prüfungs-Gates geben zwei Teile mehr.", Items.RABBIT_FOOT),
        FLINK(false, "Flinke Gegner", "Gegner in Gates sind ein Fünftel schneller.", Items.SUGAR),
        ZAEH(false, "Zähe Gegner", "Gegner in Gates haben ein Drittel mehr Leben.", Items.IRON_CHESTPLATE),
        KARG(false, "Karge Woche", "Heilung in Gates wirkt nur halb.", Items.GHAST_TEAR),
        RAUSCH(false, "Blutrausch", "In Gates trifft jeder ein Viertel härter, auch die Gegner.", Items.REDSTONE),
        MUT(false, "Woche des Mutes", "Gegner treffen ein Viertel härter.", Items.IRON_SWORD);

        public final boolean good;
        public final String title, text;
        final Item icon;

        Rule(boolean good, String title, String text, Item icon) { this.good = good; this.title = title; this.text = text; this.icon = icon; }
    }

    private static Rule help = Rule.BEUTE, harm = Rule.FLINK;
    private static String key = "";

    /** Kennung der Woche, zum Beispiel 2026-W48. */
    public static String week() {
        LocalDate d = LocalDate.now();
        return d.get(IsoFields.WEEK_BASED_YEAR) + "-W" + String.format("%02d", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }

    private static void pick() {
        String k = week();
        if (k.equals(key)) return;
        key = k;
        Random r = new Random(k.hashCode() * 31L + 7);
        List<Rule> a = new ArrayList<>(), b = new ArrayList<>();
        for (Rule x : Rule.values()) (x.good ? a : b).add(x);
        help = a.get(r.nextInt(a.size()));
        harm = b.get(r.nextInt(b.size()));
    }

    public static boolean on(Rule r) { pick(); return r == help || r == harm; }

    /** Nur fuer Tests. */
    public static void force(Rule a, Rule b) { key = week(); help = a; harm = b; }

    static boolean inside(LivingEntity e) { return e.level().dimension() == Instances.DUNGEON; }

    /** Schaden in Gates (aus dem Mixin). */
    public static float damage(LivingEntity victim, net.minecraft.world.entity.Entity by, float v) {
        if (by == null || !inside(victim)) return v;
        boolean foe = Foes.foe(by), player = by instanceof ServerPlayer;
        if (on(Rule.RAUSCH) && (foe || player)) v *= 1.25f;
        if (on(Rule.MUT) && foe && victim instanceof ServerPlayer) v *= 1.25f;
        return v;
    }

    /** Heilung in Gates (aus dem Mixin). */
    public static float heal(LivingEntity e, float v) { return e instanceof ServerPlayer && inside(e) && on(Rule.KARG) ? v * 0.5f : v; }

    private static void extra(ServerPlayer p, Rank r, int n) {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ItemStack s = Hooks.sureGear.roll(p, r, null, p.getRandom());
            if (!s.isEmpty()) l.add(s);
        }
        if (!l.isEmpty()) Collect.add(p.getUUID(), l);
    }

    private static void mod(Mob m, net.minecraft.core.Holder<Attribute> a, double v) {
        var i = m.getAttribute(a);
        Identifier id = Identifier.fromNamespaceAndPath(dev.awakened.server.Awakened.ID, "weekly");
        if (i != null && !i.hasModifier(id)) i.addTransientModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    static void init() {
        Hooks.DUNGEON_CLEAR.add((p, r, kind, secs) -> {
            if (on(Rule.BEUTE)) extra(p, r, 1);
            if (on(Rule.EILE) && secs <= 60 * (6 + r.ordinal() * 2)) extra(p, r, 1);
            if (on(Rule.SPRUNG) && kind.equals("parkour")) extra(p, r, 2);
        });
        Hooks.XP_BONUS.add(p -> inside(p) && on(Rule.WISSEN) ? 0.5 : 0);
        Hooks.KILL.add((p, v, src) -> { if (inside(p) && on(Rule.SEELEN) && Foes.foe(v)) p.heal(1); });
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
            if (l.dimension() != Instances.DUNGEON || !(e instanceof Mob m) || !Mobs.isCustom(m)) return;
            Tasks.later(2, () -> {
                if (m.isRemoved() || !Foes.foe(m)) return;
                if (on(Rule.FLINK)) mod(m, Attributes.MOVEMENT_SPEED, 0.2);
                if (on(Rule.ZAEH)) {
                    float f = m.getHealth() / Math.max(1, m.getMaxHealth());
                    mod(m, Attributes.MAX_HEALTH, 0.33);
                    m.setHealth(m.getMaxHealth() * f);
                }
            });
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> Tasks.later(120, () -> { if (!h.player.hasDisconnected() && Store.get(h.player).awakened) Msg.sys(h.player, line()); }));
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("woche").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; })));
    }

    private static MutableComponent line() {
        pick();
        return Component.empty().append(Msg.t("Diese Woche: ", ChatFormatting.GRAY)).append(Msg.t(help.title, ChatFormatting.GREEN)).append(Msg.t(" und ", ChatFormatting.GRAY)).append(Msg.t(harm.title, ChatFormatting.RED)).append(Msg.t(" (/woche)", ChatFormatting.DARK_GRAY));
    }

    public static void open(ServerPlayer p) {
        pick();
        Gui g = new Gui(3, Msg.t("Regeln der Woche", ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        g.set(11, ItemB.of(help.icon).name(help.title, ChatFormatting.GREEN, ChatFormatting.BOLD).lore(help.text).build());
        g.set(15, ItemB.of(harm.icon).name(harm.title, ChatFormatting.RED, ChatFormatting.BOLD).lore(harm.text).build());
        g.set(22, ItemB.of(Items.ARROW).name("Hauptmenü", ChatFormatting.WHITE).build(), c -> Tasks.later(1, () -> HubMenu.open(c.player())));
        g.fillDefault();
        g.open(p);
    }
}
