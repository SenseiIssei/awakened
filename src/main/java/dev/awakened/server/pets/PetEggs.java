package dev.awakened.server.pets;

import dev.awakened.server.core.ItemB;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Eier: wuerfeln, Item, Brutkasten, Schluepfen. */
public final class PetEggs {
    private PetEggs() {}

    static final String KEY = "fs_pet_egg", SHINY = "fs_pet_shiny", TUT = "fs_tut_egg", NOW = "fs_pet_now";

    /** Ei fuer das Tutorial: haeufige Art, schluepft fast sofort. */
    public static ItemStack tutorialEgg() {
        Species s = Species.values()[0];
        for (Species x : Species.values()) if (x.rarity == Species.Rarity.SELTEN) { s = x; break; }
        ItemStack e = egg(s, false);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, e, t -> t.putBoolean(TUT, true));
        return e;
    }

    // ---------------------------------------------------------------- Wuerfeln

    private static double at(double[] a, Rank r) { return a[Math.min(a.length - 1, r.ordinal())]; }

    /** Fuer Hooks.rollPet: fast immer EMPTY. */
    static ItemStack roll(Rank rank, double luck, RandomSource r) {
        if (!PetCfg.I.enabled || rank == null) return ItemStack.EMPTY;
        double f = Double.isFinite(luck) ? Math.max(0, Math.min(PetCfg.I.drops.maxLuckFactor, luck)) : 1;
        if (r.nextDouble() >= at(PetCfg.I.drops.chance, rank) * f) return ItemStack.EMPTY;
        return egg(randomSpecies(rank, r), r.nextInt(PetCfg.I.drops.shinyOneIn) == 0);
    }

    static Species randomSpecies(Rank rank, RandomSource r) {
        PetCfg.Drops d = PetCfg.I.drops;
        double[] w = {at(d.weightRare, rank), at(d.weightEpic, rank), at(d.weightLegendary, rank), at(d.weightMythic, rank)};
        double sum = 0;
        for (double v : w) sum += Math.max(0, v);
        double x = r.nextDouble() * sum;
        Species.Rarity rar = Species.Rarity.SELTEN;
        for (int i = 0; i < w.length; i++) {
            x -= Math.max(0, w[i]);
            if (x < 0) { rar = Species.Rarity.values()[i]; break; }
        }
        List<Species> fit = new ArrayList<>();
        for (Species s : Species.values()) if (s.rarity == rar) fit.add(s);
        return fit.get(r.nextInt(fit.size()));
    }

    // ---------------------------------------------------------------- Item

    /** Ungeschluepftes Ei. Art und Schillern stehen verborgen in custom_data, sichtbar sind Seltenheit und ein Hinweis. */
    public static ItemStack egg(Species s, boolean shiny) {
        String model = switch (s.rarity) { case SELTEN -> "turtle_egg"; case EPISCH -> "sniffer_egg"; default -> "dragon_egg"; };
        ItemStack st = ItemB.of(Items.TRIAL_KEY)
                .name(Msg.t("Wesen-Ei", s.rarity.color, ChatFormatting.BOLD))
                .lore(Msg.t(s.rarity.title, s.rarity.color))
                .blank()
                .lore("Etwas regt sich darin.", ChatFormatting.GRAY, ChatFormatting.ITALIC)
                .lore(s.element.hint, ChatFormatting.GRAY, ChatFormatting.ITALIC)
                .blank()
                .lore("Rechtsklick: in den Brutkasten legen", ChatFormatting.YELLOW)
                .lore("Es schlüpft durch Kämpfe, Verliese und Wege.", ChatFormatting.DARK_GRAY)
                .glow()
                .data(t -> {
                    t.putString(KEY, s.id());
                    if (shiny) t.putBoolean(SHINY, true);
                    t.putString("fs_pet_uid", java.util.UUID.randomUUID().toString().substring(0, 8));
                })
                .build();
        st.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(model));
        st.set(DataComponents.MAX_STACK_SIZE, 1);
        return st;
    }

    /**
     * Ei aus einer Lootbox: Art zufaellig aus dieser Seltenheit, schluepft
     * sofort per Rechtsklick (kein Brutkasten).
     */
    public static ItemStack boxEgg(Species.Rarity rar, boolean shiny, net.minecraft.util.RandomSource r) {
        List<Species> fit = new ArrayList<>();
        for (Species x : Species.values()) if (x.rarity == rar) fit.add(x);
        if (fit.isEmpty()) return ItemStack.EMPTY;
        Species s = fit.get(r.nextInt(fit.size()));
        ItemStack e = egg(s, shiny);
        net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, e, t -> t.putBoolean(NOW, true));
        List<net.minecraft.network.chat.Component> lore = new ArrayList<>();
        lore.add(Msg.t(s.rarity.title, s.rarity.color).withStyle(st -> st.withItalic(false)));
        if (shiny) lore.add(Msg.t("✦ Schillernd", ChatFormatting.YELLOW).withStyle(st -> st.withItalic(false)));
        lore.add(net.minecraft.network.chat.Component.empty());
        lore.add(Msg.t("Etwas regt sich darin.", ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lore.add(net.minecraft.network.chat.Component.empty());
        lore.add(Msg.t("Rechtsklick: Wesen freischalten (/pet)", ChatFormatting.YELLOW).withStyle(st -> st.withItalic(false)));
        e.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lore));
        return e;
    }

    public static boolean isEgg(ItemStack s) { return !s.isEmpty() && !ItemB.tag(s).getStringOr(KEY, "").isEmpty(); }

    /** Rechtsklick: true, wenn es ein Ei war (egal ob Platz war). */
    static boolean use(ServerPlayer p, ItemStack s) {
        CompoundTag t = ItemB.tag(s);
        Species sp = Species.byId(t.getStringOr(KEY, ""));
        if (sp == null) return false;
        PetData d = PetData.get(p);
        if (d.eggs.size() >= PetCfg.I.hatching.slots) {
            Msg.sys(p, Msg.t("Dein Brutkasten ist voll (" + d.eggs.size() + "/" + PetCfg.I.hatching.slots + ").", ChatFormatting.RED));
            Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.2f);
            return true;
        }
        boolean shiny = t.getBooleanOr(SHINY, false);
        if (t.getBooleanOr(NOW, false)) {
            // Lootbox-Ei: sofort freischalten
            if (d.pets.size() >= PetCfg.I.progress.maxOwned) {
                Msg.sys(p, Msg.t("Deine Sammlung ist voll (" + d.pets.size() + "). Lass erst ein Wesen frei. (/pet)", ChatFormatting.RED));
                Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.2f);
                return true;
            }
            s.shrink(1);
            PetData.Egg now = new PetData.Egg(sp.id(), shiny);
            d.eggs.add(now);
            hatch(p, now);
            return true;
        }
        s.shrink(1);
        PetData.Egg egg = new PetData.Egg(sp.id(), shiny);
        // Tutorial-Ei: schluepft nach ein paar Schritten
        if (t.getBooleanOr(TUT, false)) egg.progress = egg.need() * 0.97;
        d.eggs.add(egg);
        dev.awakened.server.core.Hooks.act(p, "egg_in");
        Msg.sys(p, Msg.t("Das Ei liegt warm im Brutkasten. Kämpfe und wandere, damit es schlüpft. (/pet)", ChatFormatting.GREEN));
        Msg.privateSound(p, SoundEvents.TURTLE_LAY_EGG, 1f, 0.9f);
        Effects.burst(p.level(), p.position().add(0, 1.2, 0), ParticleTypes.HAPPY_VILLAGER, 12, 0.4, 0);
        return true;
    }

    // ---------------------------------------------------------------- Bruetung

    static void progress(ServerPlayer p, double points) {
        if (points <= 0) return;
        PetData d = PetData.get(p);
        for (PetData.Egg e : d.eggs) e.progress += points;
    }

    /** Jede Sekunde: Wege zaehlen und faellige Eier schluepfen lassen. */
    static void second(ServerPlayer p) {
        PetData d = PetData.get(p);
        var st = p.getStats();
        int cm = st.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)) + st.getValue(Stats.CUSTOM.get(Stats.SPRINT_ONE_CM))
                + st.getValue(Stats.CUSTOM.get(Stats.CROUCH_ONE_CM)) + st.getValue(Stats.CUSTOM.get(Stats.SWIM_ONE_CM));
        int delta = d.lastCm < 0 ? 0 : Math.max(0, cm - d.lastCm);
        d.lastCm = cm;
        if (d.eggs.isEmpty()) return;
        d.walkedCm += delta;
        if (d.walkedCm >= 1000) {
            progress(p, d.walkedCm / 10000.0 * PetCfg.I.hatching.per100Meters);
            d.walkedCm = 0;
        }
        if (!p.isAlive() || p.isSpectator()) return;
        for (PetData.Egg e : new ArrayList<>(d.eggs)) {
            if (e.progress < e.need()) continue;
            if (d.pets.size() >= PetCfg.I.progress.maxOwned) {
                if (Tasks.tick % 6000 < 20) Msg.sys(p, Msg.t("Ein Ei will schlüpfen, aber deine Sammlung ist voll.", ChatFormatting.RED));
                return;
            }
            hatch(p, e);
            return; // eins je Sekunde
        }
    }

    /** Ei aus dem Brutkasten schluepfen lassen. */
    static void hatch(ServerPlayer p, PetData.Egg e) {
        PetData d = PetData.get(p);
        if (!d.eggs.remove(e)) return;
        PetData.Pet pet = give(p, e.sp(), e.shiny);
        ceremony(p, pet);
        dev.awakened.server.core.Hooks.act(p, "pet_hatch");
    }

    /** Neues Wesen ohne Zeremonie eintragen. */
    static PetData.Pet give(ServerPlayer p, Species s, boolean shiny) {
        PetData d = PetData.get(p);
        PetData.Pet pet = new PetData.Pet();
        pet.species = s.id();
        pet.shiny = shiny;
        while (d.pet(pet.id) != null) pet.id = java.util.UUID.randomUUID().toString().substring(0, 8);
        d.pets.add(pet);
        d.discovered.add(s.id());
        if (d.activePet() == null) {
            d.active = pet.id;
            d.out = true;
        }
        return pet;
    }

    private static void ceremony(ServerPlayer p, PetData.Pet pet) {
        Species s = pet.sp();
        MutableComponent name = Msg.t((pet.shiny ? "✦ Schillernd: " : "") + s.title, s.rarity.color, ChatFormatting.BOLD);
        Msg.title(p, name, Msg.t("ist geschlüpft!  ", ChatFormatting.GRAY).append(Msg.t(s.rarity.title, s.rarity.color)), 10, 70, 20);
        Msg.sys(p, Msg.t("Aus deinem Ei ist ", ChatFormatting.WHITE).append(name.copy()).append(Msg.t(" geschlüpft. Schau in /pet vorbei.", ChatFormatting.WHITE)));
        ServerLevel l = p.level();
        Vec3 c = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4)).add(0, 0.3, 0);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.TURTLE_EGG_HATCH, SoundSource.PLAYERS, 1f, 0.9f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        int rgb = s.element.rgb;
        int[] n = {0};
        Tasks.repeat(1, 2, srv -> {
            n[0]++;
            Effects.ring(l, c.add(0, n[0] * 0.09, 0), 1.1 - n[0] * 0.03, Effects.dust(rgb, 1.2f), 12);
            if (n[0] % 4 == 0) Effects.burst(l, c.add(0, 0.6, 0), ParticleTypes.EGG_CRACK, 10, 0.3, 0.05);
            if (n[0] == 18) {
                Effects.burst(l, c.add(0, 1, 0), ParticleTypes.TOTEM_OF_UNDYING, 40, 0.4, 0.3);
                Effects.burst(l, c.add(0, 1, 0), ParticleTypes.FIREWORK, 20, 0.2, 0.12);
            }
            return n[0] < 18;
        });
        if (s.rarity.ordinal() >= Species.Rarity.LEGENDAER.ordinal() || pet.shiny) {
            Msg.broadcast(l.getServer(), Msg.sys("").append(Msg.t(p.getGameProfile().name(), ChatFormatting.AQUA))
                    .append(Msg.t(" hat ein Wesen schlüpfen sehen: ", ChatFormatting.WHITE)).append(name.copy())
                    .append(Msg.t(" (" + s.rarity.title + ")", s.rarity.color)));
        }
    }

    // ---------------------------------------------------------------- Meldung

    static void announce(ServerPlayer p, ItemStack st) {
        Species s = st == null || st.isEmpty() ? null : Species.byId(ItemB.tag(st).getStringOr(KEY, ""));
        if (s == null) return;
        ServerLevel l = p.level();
        Component line = Msg.sys("").append(Msg.t(p.getGameProfile().name(), ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Msg.t(" hat ein ", ChatFormatting.WHITE)).append(Msg.t("Wesen-Ei", s.rarity.color, ChatFormatting.BOLD))
                .append(Msg.t(" gefunden! ", ChatFormatting.WHITE)).append(Msg.t("[" + s.rarity.title + "]", s.rarity.color));
        Msg.broadcast(l.getServer(), line);
        Msg.title(p, Msg.t("WESEN-EI", s.rarity.color, ChatFormatting.BOLD), Msg.t(s.element.hint, ChatFormatting.GRAY), 10, 70, 20);
        for (ServerPlayer o : l.getServer().getPlayerList().getPlayers()) Msg.privateSound(o, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.1f);
        Vec3 c = p.position().add(0, 1, 0);
        Effects.burst(l, c, ParticleTypes.TOTEM_OF_UNDYING, 60, 0.6, 0.35);
        Effects.ring(l, p.position(), 1.6, Effects.dust(s.element.rgb, 1.6f), 30);
        Effects.ring(l, p.position().add(0, 1, 0), 1.2, ParticleTypes.END_ROD, 20);
    }
}
