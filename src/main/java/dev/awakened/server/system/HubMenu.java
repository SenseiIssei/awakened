package dev.awakened.server.system;

import dev.awakened.server.core.Gui;
import dev.awakened.server.core.Hooks;
import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Consumer;

/** Hauptmenue (/menu): ein Klick zu jedem Teil des Systems. */
public final class HubMenu {
    private HubMenu() {}

    private static void tile(Gui g, int slot, Item icon, String name, ChatFormatting c, String l1, String l2, Consumer<ServerPlayer> go) {
        ItemB b = ItemB.of(icon).name(name, c, ChatFormatting.BOLD).lore(l1);
        if (l2 != null) b.lore(l2, ChatFormatting.DARK_GRAY);
        g.set(slot, b.build(), k -> {
            Msg.privateSound(k.player(), SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.4f);
            Tasks.later(1, () -> { if (!k.player().hasDisconnected()) go.accept(k.player()); });
        });
    }

    public static void open(ServerPlayer p) {
        PlayerData d = Store.get(p);
        if (!d.awakened) { StatusMenu.open(p); return; }
        Gui g = new Gui(5, Component.empty().append(Msg.t("[ ", ChatFormatting.DARK_AQUA)).append(Msg.t("HAUPTMENÜ", ChatFormatting.AQUA, ChatFormatting.BOLD)).append(Msg.t(" ]", ChatFormatting.DARK_AQUA)));
        ItemStack edge = ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE)).name(Component.literal(" ")).build();
        ItemStack in = ItemB.of(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)).name(Component.literal(" ")).build();
        for (int i = 0; i < 45; i++) g.set(i, (i < 9 || i >= 36 ? edge : in).copy());
        int done = 0;
        for (var q : d.daily) if (q.done()) done++;
        tile(g, 11, Items.NETHER_STAR, "Status", ChatFormatting.AQUA, "Level " + d.level + ", Rang " + (d.god > 0 ? "GOD " + Msg.roman(d.god) : d.rank().name()), d.points > 0 ? d.points + " freie Punkte" : null, StatusMenu::open);
        tile(g, 12, Items.WRITABLE_BOOK, "Quests", ChatFormatting.YELLOW, "Täglich " + done + "/" + d.daily.size() + (d.dailyRewarded ? ", erledigt" : ""), "Wöchentlich und versteckte Quests", StatusMenu::quests);
        tile(g, 13, Items.ENDER_EYE, "Gates", ChatFormatting.LIGHT_PURPLE, "Offene Gates und Wegweiser", "Dungeon-Chronik", q -> Hooks.openGates.accept(q));
        tile(g, 14, Items.TURTLE_EGG, "Wesen", ChatFormatting.GREEN, "Deine kleinen Begleiter", "Rufen, leveln, stärken", q -> Hooks.openPets.accept(q));
        tile(g, 15, Items.ENCHANTING_TABLE, "Verzauberer", ChatFormatting.DARK_PURPLE, "Bücher, Rollen, Tinkerer", null, q -> Hooks.openEnchanter.accept(q));
        tile(g, 20, Items.BLAZE_POWDER, "Fähigkeiten", ChatFormatting.GOLD, "Pfade, Plätze, Punkte", null, StatusMenu::skills);
        tile(g, 21, Items.ECHO_SHARD, "Schattenarmee", ChatFormatting.DARK_PURPLE, Shadows.monarch(p) ? d.shadows.size() + " Schatten" : "Gesperrt", null, StatusMenu::shadows);
        tile(g, 22, Items.NAME_TAG, "Titel", ChatFormatting.YELLOW, SysData.get(p).titles.size() + " von " + Titles.ALL.size(), null, StatusMenu::titles);
        tile(g, 23, Items.KNOWLEDGE_BOOK, "Chronik", ChatFormatting.GOLD, "Siege: " + d.dungeons, null, q -> q.level().getServer().getCommands().performPrefixedCommand(q.createCommandSourceStack(), "chronik"));
        tile(g, 29, Items.NETHERITE_CHESTPLATE, "Ausrüstung", ChatFormatting.LIGHT_PURPLE, "Sets, Waffen, Relikte", null, dev.awakened.server.gear.GearMenu::open);
        tile(g, 30, Items.SMITHING_TABLE, "Schmiede", ChatFormatting.GOLD, "Verstärken, aufwerten, zerlegen", null, dev.awakened.server.gear.Forge::open);
        int box = dev.awakened.server.core.Collect.size(p.getUUID());
        tile(g, 31, Items.ENDER_CHEST, "Abholkiste", ChatFormatting.GOLD, box == 0 ? "Leer" : box + " Stapel warten", null, q -> dev.awakened.server.core.Collect.open(q, 0));
        tile(g, 33, Items.COMPARATOR, "2nd Life: an", ChatFormatting.GREEN, "Einstellung: an oder aus", "Jederzeit umschaltbar", q -> { q.closeContainer(); SecondLife.ask(q); });
        tile(g, 19, Items.GOLD_BLOCK, "Rangliste", ChatFormatting.GOLD, "Ruhm, Gear Score, Gates", null, RankList::open);
        tile(g, 25, Items.CLOCK, "Woche", ChatFormatting.AQUA, "Regeln dieser Woche", null, Weekly::open);
        tile(g, 28, Items.FIREWORK_ROCKET, "Saison", ChatFormatting.LIGHT_PURPLE, "Ziele und Belohnungen", null, Season::open);
        tile(g, 32, Items.WITHER_SKELETON_SKULL, "Schädelhändler", ChatFormatting.DARK_RED, d.skulls + " Schädel", null, dev.awakened.server.dungeon.Trader::open);
        tile(g, 16, Items.LEATHER_CHESTPLATE, "Aussehen", ChatFormatting.LIGHT_PURPLE, "Skins für deine Rüstung", "Auch für Vanilla-Rüstung", p2 -> dev.awakened.server.gear.Transmog.open(p2, 1, 0));
        tile(g, 34, Items.ARMOR_STAND, "Rüstkammer", ChatFormatting.AQUA, "Eigene Ausrüstung für Gates", "Wechselt von selbst", dev.awakened.server.gear.Armory::open);
        tile(g, 10, Items.LECTERN, "Tutorial", ChatFormatting.GREEN, d.tut >= 0 && d.tut < dev.awakened.server.tutorial.Tutorial.size() ? "Schritt " + (d.tut + 1) + " von " + dev.awakened.server.tutorial.Tutorial.size() : "Alles einmal Schritt für Schritt", "Mit eigenem Tutorial-Gate", dev.awakened.server.tutorial.Tutorial::command);
        tile(g, 26, Items.BOOK, "Handbuch", ChatFormatting.YELLOW, "Alles zum Nachlesen", "/handbuch", dev.awakened.server.tutorial.Tutorial::handbook);
        if (d.god > 0 || p.isCreative()) tile(g, 18, Items.BEACON, "Götterhalle", ChatFormatting.GOLD, d.godPts + " God-Punkte", "Altäre und Götterwaffen", dev.awakened.server.dungeon.GodHall::enter);
        tile(g, 24, Items.BARRIER, "Schließen", ChatFormatting.RED, "", null, ServerPlayer::closeContainer);
        g.open(p);
    }
}
