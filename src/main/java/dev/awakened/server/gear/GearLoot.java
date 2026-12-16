package dev.awakened.server.gear;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.mobs.Effects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Beute: wuerfelt Ausruestung und Material fuer Truhen und Bosse. */
public final class GearLoot {
    private GearLoot() {}

    /** Chancen in Prozent je Wurf: Truhe und Endbeute. */
    private static final double CHEST_BASE = 25, CHEST_RANK = 2, BOSS_BASE = 45, BOSS_RANK = 3;

    /**
     * Ein Wurf. `realm` ist ein Schluessel aus Realm oder null, `luck` 1 ist
     * normal, `boss` fuer die Beute am Ende. Meist Gewoehnlich bis Selten.
     */
    public static List<ItemStack> roll(Rank rank, String realm, double luck, RandomSource r, boolean boss) {
        List<ItemStack> out = new ArrayList<>();
        try {
            Rank k = rank == null ? Rank.F : rank;
            Realm re = Realm.parse(realm);
            double lk = Math.max(0, Math.min(4, luck));
            materials(out, k, re, lk, r, boss);
            double chance = (boss ? BOSS_BASE + BOSS_RANK * k.ordinal() : CHEST_BASE + CHEST_RANK * k.ordinal()) / 100 * Math.sqrt(lk);
            if (r.nextDouble() < Math.min(0.9, chance)) {
                ItemStack s = gear(k, re, rarity(k, lk, r, boss), r);
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Exception e) {
            Awakened.LOG.error("[Ausruestung] Beute", e);
        }
        return out;
    }

    /** Wie roll, aber mit dem Fundglueck des Spielers (Werte und Relikte). */
    public static List<ItemStack> rollFor(ServerPlayer p, Rank rank, String realm, double luck, RandomSource r, boolean boss) {
        return roll(rank, realm, luck * luck(p), r, boss);
    }

    /** Ein sicheres Teil am Ende eines Gates, fuer den schwaechsten Platz des Spielers. */
    static ItemStack sure(ServerPlayer p, Rank rank, String realm, RandomSource r) {
        ServerPlayer before = dev.awakened.server.core.Hooks.lootFor;
        dev.awakened.server.core.Hooks.lootFor = p;
        try { return gear(rank, Realm.parse(realm), rarity(rank, luck(p), r, true), r); } finally { dev.awakened.server.core.Hooks.lootFor = before; }
    }

    /** Fundglueck des Spielers als Faktor (1 bis 1.6). */
    public static double luck(ServerPlayer p) { return 1 + Loadout.of(p).stat(Affix.FUND); }

    /** Legendaer ab C, Mythisch und Goettlich ab A, Urzeitlich nur SS und SSS. */
    static Rarity rarity(Rank rank, double luck, RandomSource r, boolean boss) {
        int k = rank.ordinal(), a = k - Rank.A.ordinal();
        double up = Math.sqrt(Math.max(0.25, luck)) * (boss ? 1.4 : 1);
        double x = r.nextDouble() * 100;
        if (k >= Rank.SS.ordinal() && (x -= (rank == Rank.SSS ? 0.010 : 0.003) * up) < 0) return Rarity.URZEITLICH;
        if (a >= 0 && (x -= (0.008 + 0.011 * a) * up) < 0) return Rarity.GOETTLICH;
        if (a >= 0 && (x -= (0.07 + 0.045 * a) * up) < 0) return Rarity.MYTHISCH;
        if (k >= Rank.C.ordinal() && (x -= (0.7 + 0.28 * (k - Rank.C.ordinal())) * up) < 0) return Rarity.LEGENDAER;
        if ((x -= (1.2 + 0.7 * k) * up) < 0) return Rarity.EPISCH;
        if ((x -= 13 + 1.5 * k) < 0) return Rarity.SELTEN;
        if (x - 34 < 0) return Rarity.UNGEWOEHNLICH;
        return Rarity.GEWOEHNLICH;
    }

    /** Ein Teil dieser Seltenheit, bevorzugt aus dem Reich. */
    static ItemStack gear(Rank rank, Realm realm, Rarity rarity, RandomSource r) {
        Realm from = realm;
        if (realm == null && r.nextFloat() < 0.35f) from = Realm.values()[r.nextInt(Realm.values().length)];
        // Wabenreich-Teile gibt es nur dort, nicht als Zufallsreich in Gates.
        if (from == Realm.WABE && realm != Realm.WABE) from = null;
        if (realm != null && r.nextFloat() < 0.18f) from = null;
        double kind = r.nextDouble();
        List<GearDef> pool = List.of();
        ServerPlayer who = dev.awakened.server.core.Hooks.lootFor;
        if (who != null && r.nextFloat() < 0.5f) {
            int slot = GearScore.weakest(who);
            Realm f = from;
            pool = GearDb.list(d -> !d.unique() && (!d.prunk || realm == f) && d.realm == f && rarity.atLeast(d.min) && GearScore.slot(d.type) == slot);
            if (pool.isEmpty()) pool = GearDb.list(d -> !d.unique() && d.realm == null && rarity.atLeast(d.min) && GearScore.slot(d.type) == slot);
        }
        if (pool.isEmpty()) pool = pool(from, rarity, kind, realm == from);
        if (pool.isEmpty()) pool = pool(from, rarity, -1, realm == from);
        if (pool.isEmpty()) pool = pool(null, rarity, kind, false);
        if (pool.isEmpty()) pool = pool(null, rarity, -1, false);
        if (pool.isEmpty()) return ItemStack.EMPTY;
        // Teile, deren eigene Stufe passt, sind wahrscheinlicher als hochgestufte einfache.
        int sum = 0;
        for (GearDef d : pool) sum += weight(d, rarity);
        int x = r.nextInt(sum);
        for (GearDef d : pool) {
            x -= weight(d, rarity);
            if (x < 0) return GearData.create(d, rank, rarity, r, true);
        }
        return ItemStack.EMPTY;
    }

    private static int weight(GearDef d, Rarity q) { return Math.max(1, 8 - 2 * (q.ordinal() - d.min.ordinal())); }

    /** kind: unter 0.45 Ruestung, unter 0.82 Waffe, sonst Relikt; -1 alles. Unikate nie. */
    private static List<GearDef> pool(Realm realm, Rarity q, double kind, boolean prunk) {
        return GearDb.list(d -> !d.unique() && (prunk || !d.prunk) && d.realm == realm && q.atLeast(d.min)
                && (kind < 0 || (kind < 0.45 ? d.type.armor() : kind < 0.82 ? d.type.weapon() : d.type.relic())));
    }

    private static void materials(List<ItemStack> out, Rank rank, Realm realm, double luck, RandomSource r, boolean boss) {
        int k = rank.ordinal();
        if (boss) {
            if (realm != null) out.add(realm.shard.stack(1 + r.nextInt(2) + k / 3));
            out.add(Mat.SCHMIEDESTAUB.stack(1 + r.nextInt(2 + k / 2)));
            if (k >= 2 && r.nextDouble() < (0.10 + 0.05 * k) * luck) out.add(Mat.TITANENSTAHL.stack(1 + (k >= 6 ? r.nextInt(2) : 0)));
            if (k >= 4 && r.nextDouble() < (0.04 + 0.02 * (k - 4)) * luck) out.add(Mat.SEELENKERN.stack(1));
            if (k >= 5 && r.nextDouble() < (0.006 + 0.004 * (k - 5)) * luck) out.add(Mat.MYTHISCHE_ESSENZ.stack(1));
            if (k >= 6 && r.nextDouble() < (0.002 + 0.002 * (k - 6)) * luck) out.add(Mat.GOETTERFUNKE.stack(1));
            if (k >= 7 && r.nextDouble() < (k == 8 ? 0.0015 : 0.0005) * luck) out.add(Mat.URKERN.stack(1));
            if (k >= 2 && r.nextDouble() < 0.05 * luck) out.add(Mat.WANDELSTEIN.stack(1));
            if (k >= 4 && r.nextDouble() < 0.03 * luck) out.add(Mat.GLUTSIEGEL.stack(1));
            return;
        }
        if (realm != null && r.nextDouble() < 0.18 * luck) out.add(realm.shard.stack(1));
        if (r.nextDouble() < 0.20 * luck) out.add(Mat.SCHMIEDESTAUB.stack(1 + r.nextInt(2)));
        if (k >= 4 && r.nextDouble() < 0.02 * luck) out.add(Mat.TITANENSTAHL.stack(1));
    }

    // ---------------------------------------------------------------- Ansage

    /**
     * Fund: Klang und Funken je Seltenheit fuer den Finder, ab Legendaer (und
     * bei Unikaten) eine Zeile fuer alle, ab Goettlich ein Titel fuer alle.
     */
    public static void announce(ServerPlayer p, ItemStack s) {
        GearItem g = GearData.read(s);
        if (g == null) return;
        Rarity q = g.rarity();
        ServerLevel l = p.level();
        Vec3 at = p.position().add(0, 1, 0);
        if (q.atLeast(Rarity.SELTEN)) Effects.burst(l, at, Effects.dust(q.rgb, 1.3f), 10 + 8 * q.ordinal(), 0.6, 0);
        boolean all = q.atLeast(Rarity.LEGENDAER) || g.def().unique();
        if (!all) {
            Msg.privateSound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, 0.8f + 0.15f * q.ordinal());
            return;
        }
        String what = g.def().unique() ? " hat ein Unikat gefunden: " : switch (q) {
            case LEGENDAER -> " hat etwas Legendäres gefunden: ";
            case MYTHISCH -> " hat etwas Mythisches gefunden: ";
            case GOETTLICH -> " hat etwas Göttliches gefunden: ";
            default -> " hat etwas Urzeitliches gefunden: ";
        };
        Component line = Msg.sys("").append(Msg.t(p.getGameProfile().name(), ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Msg.t(what, ChatFormatting.GRAY)).append(s.getDisplayName()).append(Msg.t(" ", ChatFormatting.GRAY)).append(Msg.rank(g.rank()));
        boolean divine = q.atLeast(Rarity.GOETTLICH);
        for (ServerPlayer o : l.getServer().getPlayerList().getPlayers()) {
            o.sendSystemMessage(line);
            if (divine) {
                Msg.title(o, q.text(g.def().name).withStyle(st -> st.withBold(true)), Msg.t(p.getGameProfile().name() + ", " + q.title + " ", ChatFormatting.GRAY).append(Msg.rank(g.rank())), 10, 70, 20);
                Msg.privateSound(o, q == Rarity.URZEITLICH ? SoundEvents.END_PORTAL_SPAWN : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, q == Rarity.URZEITLICH ? 0.7f : 1.1f);
            } else {
                Msg.privateSound(o, q == Rarity.MYTHISCH ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.BELL_RESONATE, 0.7f, q == Rarity.MYTHISCH ? 0.9f : 1.3f);
            }
        }
        l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y, at.z, 15 * q.ordinal(), 0.5, 0.8, 0.5, 0.25);
        if (!divine) return;
        for (int i = 0; i < 6; i++) {
            int k = i;
            Tasks.later(4 * i + 1, () -> {
                if (!p.isRemoved()) Effects.ring(p.level(), p.position().add(0, 0.2 + k * 0.4, 0), 1 + k * 0.5, Effects.dust(q.rgb, 1.6f), 24 + 8 * k);
            });
        }
    }
}
