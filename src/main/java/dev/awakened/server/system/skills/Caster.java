package dev.awakened.server.system.skills;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.PlayerData;
import dev.awakened.server.core.Store;
import dev.awakened.server.core.Tasks;
import dev.awakened.server.system.StatEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.List;

/** Prueft Kosten, Abklingzeit und Sperren und loest eine Faehigkeit aus. */
public final class Caster {
    private Caster() {}

    private static String key(SkillDef s) { return "skill:" + s.id; }

    public static long cooldownLeft(ServerPlayer p, SkillDef s) {
        Long until = Store.get(p).cooldowns.get(key(s));
        return until == null ? 0 : Math.max(0, until - Tasks.tick);
    }

    public static int mana(ServerPlayer p, SkillDef s) {
        double f = SkillCfg.I.manaFactor * (SkillData.get(p).master(SkillPath.STURM) ? 0.88 : 1);
        return (int) Math.max(1, Math.round(s.mana * f));
    }

    /** Abklingzeit in Ticks, 4 % kuerzer je Stufe. */
    public static int cooldown(ServerPlayer p, SkillDef s, int stage) {
        double f = SkillCfg.I.cooldownFactor * (1 - 0.04 * (Math.max(1, stage) - 1)) * (SkillData.get(p).master(SkillPath.STURM) ? 0.92 : 1);
        return (int) Math.max(10, Math.round(s.cooldown * 20 * f));
    }

    public static boolean learned(ServerPlayer p, SkillDef s) { return SkillData.get(p).stage(s.id) > 0; }

    /** Alles bereit, ohne Meldung (fuer Kombos)? */
    static boolean ready(ServerPlayer p, SkillDef s) {
        return learned(p, s) && cooldownLeft(p, s) == 0 && Store.get(p).mana + 1e-6 >= mana(p, s);
    }

    private static void say(ServerPlayer p, MutableComponent c) {
        Rt rt = Rt.of(p);
        if (rt.lastMessage > Tasks.tick - 6) return;
        rt.lastMessage = Tasks.tick;
        Msg.actionbar(p, c);
    }

    private static void deny(ServerPlayer p) { Msg.privateSound(p, SoundEvents.VILLAGER_NO, 0.5f, 1.3f); }

    public static boolean use(ServerPlayer p, SkillDef s) {
        if (!SkillCfg.I.enabled) { Msg.sys(p, "Der Fähigkeitsbaum ist abgeschaltet."); return false; }
        if (p.isSpectator() || !p.isAlive() || p.isSleeping()) return false;
        SkillData d = SkillData.get(p);
        PlayerData pd = Store.get(p);
        Rt rt = Rt.of(p);
        int stage = d.stage(s.id);
        if (stage <= 0) {
            say(p, Msg.t(s.name + " hast du noch nicht gelernt (/faehigkeiten)", ChatFormatting.RED));
            deny(p);
            return false;
        }
        if (pd.level < s.level()) {
            say(p, Msg.t(s.name + ": ab Level " + s.level(), ChatFormatting.RED));
            return false;
        }
        if (s.kind == SkillDef.Kind.ULTIMATIV && d.charge < 100) {
            say(p, Msg.t(s.name + ": " + (int) d.charge + " % geladen. Kämpfe weiter.", ChatFormatting.GOLD));
            return false;
        }
        long cd = cooldownLeft(p, s);
        if (cd > 0) {
            say(p, Msg.t(s.name + ": noch " + (cd + 19) / 20 + " s", ChatFormatting.RED));
            return false;
        }
        // Zwei Ausloeser im selben Augenblick: nur der erste zaehlt.
        if (rt.lastCast > Tasks.tick - 4) return false;
        int mana = mana(p, s);
        if (pd.mana + 1e-6 < mana) {
            say(p, Msg.t("Nicht genug Mana (" + (int) pd.mana + "/" + mana + ")", ChatFormatting.BLUE));
            deny(p);
            return false;
        }
        if (s.mobility && Kit.inDungeon(p) && !SkillCfg.I.dungeonMobility) {
            say(p, Msg.t("Das Gate lässt hier keinen solchen Schub zu.", ChatFormatting.RED));
            return false;
        }
        boolean ok;
        try {
            ok = s.run.cast(new Cast(p, s, stage));
        } catch (Exception e) {
            Awakened.LOG.error("Faehigkeit " + s.id, e);
            ok = false;
        }
        if (!ok) return false;
        rt.lastCast = Tasks.tick;
        StatEffects.useMana(p, mana);
        pd.cooldowns.put(key(s), Tasks.tick + cooldown(p, s, stage));
        if (s.kind == SkillDef.Kind.ULTIMATIV) {
            d.charge = 0;
            rt.chargeShown = Tasks.tick;
        }
        if (s.kind != SkillDef.Kind.AKTIV) {
            Msg.actionbar(p, Msg.t(s.name, s.path.color, ChatFormatting.BOLD).append(Msg.t(s.kind == SkillDef.Kind.KOMBO ? " (Kombo)" : "", ChatFormatting.GRAY)));
        }
        if (s.path == SkillPath.SCHATTEN && d.master(SkillPath.SCHATTEN)) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, Kit.inDungeon(p) ? 0 : 1, true, false, true));
        }
        return true;
    }

    /** Teile fuer die Actionbar: laufende Zustaende, Abklingzeiten der belegten Plaetze, Ladung. */
    public static List<MutableComponent> parts(ServerPlayer p) {
        List<MutableComponent> out = new ArrayList<>();
        SkillData d = SkillData.get(p);
        Rt rt = Rt.of(p);
        if (rt.charging >= 0) {
            out.add(Msg.t("Spannung ", ChatFormatting.GRAY).append(Msg.t((int) (rt.charging * 100) + " %", ChatFormatting.YELLOW)));
        }
        List<SkillDef> cds = new ArrayList<>();
        for (String id : d.stages.keySet()) {
            SkillDef s = SkillBook.ALL.get(id);
            if (s != null && cooldownLeft(p, s) > 0) cds.add(s);
        }
        cds.sort((a, b) -> Long.compare(cooldownLeft(p, a), cooldownLeft(p, b)));
        int n = 0;
        for (SkillDef s : cds) {
            if (n++ >= 4) {
                out.add(Msg.t("+" + (cds.size() - 4), ChatFormatting.DARK_GRAY));
                break;
            }
            out.add(Msg.t(s.name + " ", ChatFormatting.GRAY).append(Msg.t((cooldownLeft(p, s) + 19) / 20 + "s", ChatFormatting.RED)));
        }
        if (rt.chargeShown > Tasks.tick - 120 && Guard.hasUltimate(p)) {
            boolean full = d.charge >= 100;
            out.add(Msg.t("Ultimative ", ChatFormatting.GRAY).append(Msg.t(full ? "bereit" : (int) d.charge + " %", full ? ChatFormatting.GOLD : ChatFormatting.YELLOW)));
        }
        return out;
    }
}
