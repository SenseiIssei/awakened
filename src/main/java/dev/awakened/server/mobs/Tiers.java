package dev.awakened.server.mobs;

import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Instances;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Rank;
import dev.awakened.server.core.Tasks;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Stufen der Dungeon-Gegner. Ein Teil der normalen Gegner ist staerker als
 * ueblich: Farbe im Namen, Leuchten, Partikelkranz und Zusatzkraefte. Jede
 * Kraft kuendigt sich an und hat ein Gegenmittel. Kennung fs_tier:<n> und
 * fs_power:<Name>, damit alles ein Neuladen uebersteht.
 */
public final class Tiers {
    private Tiers() {}

    public enum Tier {
        BASIS("Basis", 0xFFFFFF, ChatFormatting.WHITE, 1, 1, 0),
        ELITE("Elite", 0x66E07A, ChatFormatting.GREEN, 1.5, 1.10, 1),
        LEGENDAER("Legendär", 0xFFAA2B, ChatFormatting.GOLD, 2.0, 1.20, 1),
        GOETTLICH("Göttlich", 0xFFF3B0, ChatFormatting.YELLOW, 2.6, 1.28, 2),
        HEROISCH("Heroisch", 0x4FB0FF, ChatFormatting.BLUE, 3.2, 1.36, 2),
        MYTHISCH("Mythisch", 0xFF3B6B, ChatFormatting.RED, 4.0, 1.45, 3),
        HIMMLISCH("Himmlisch", 0xC9A0FF, ChatFormatting.LIGHT_PURPLE, 5.0, 1.55, 4);

        public final String title;
        public final int rgb;
        final ChatFormatting glow;
        public final double hp, dmg;
        public final int powers;

        Tier(String title, int rgb, ChatFormatting glow, double hp, double dmg, int powers) {
            this.title = title;
            this.rgb = rgb;
            this.glow = glow;
            this.hp = hp;
            this.dmg = dmg;
            this.powers = powers;
        }
    }

    /** Anteil ueber Basis je Rang (F bis SSS) und hoechste Stufe. */
    private static final double[] SHARE = {0.03, 0.05, 0.08, 0.10, 0.12, 0.14, 0.16, 0.18, 0.20};
    private static final int[] TOP = {1, 2, 2, 3, 3, 4, 5, 6, 6};

    /** Zustand eines Gegners ueber Basis. */
    public static final class State {
        public final Tier tier;
        public final List<Power> powers;
        final List<Kraft> acts = new ArrayList<>();

        State(Tier tier, List<Power> powers) {
            this.tier = tier;
            this.powers = powers;
            for (Power p : powers) acts.add(p.make.get());
        }

        public Object act(Power p) { return acts.get(powers.indexOf(p)); }
    }

    // ── Vergabe ─────────────────────────────────────────────────────────

    public static State state(Tracked t) { return t != null && t.mem.get("tier") instanceof State s ? s : null; }

    /** Stufe eines Gegners (0 = Basis), auch nach dem Tod noch lesbar. */
    public static int level(LivingEntity e) {
        String v = Mobs.tagValue(e, "fs_tier:");
        if (v == null) return 0;
        try { return Math.max(0, Math.min(Tier.values().length - 1, Integer.parseInt(v))); } catch (NumberFormatException x) { return 0; }
    }

    /** Stufe fuer einen neuen Gegner auswuerfeln. */
    public static Tier roll(Rank rank, boolean elite, RandomSource r) {
        int o = rank.ordinal();
        if (r.nextDouble() >= SHARE[o] * (elite ? 1.5 : 1)) return Tier.BASIS;
        double ratio = 0.30 + 0.05 * o, sum = 0, w = 1;
        for (int k = 1; k <= TOP[o]; k++) { sum += w; w *= ratio; }
        double x = r.nextDouble() * sum;
        w = 1;
        for (int k = 1; k <= TOP[o]; k++) {
            x -= w;
            if (x < 0) return Tier.values()[k];
            w *= ratio;
        }
        return Tier.ELITE;
    }

    /** Verschiedene Kraefte, die zu diesem Gegner passen. */
    public static List<Power> pick(Mob m, int n, RandomSource r) {
        List<Power> pool = new ArrayList<>(Arrays.asList(Power.values())), out = new ArrayList<>();
        if (m.isNoAi()) pool.removeIf(p -> p.moves);
        while (out.size() < n && !pool.isEmpty()) out.add(pool.remove(r.nextInt(pool.size())));
        return out;
    }

    /** Gegner, die nie eine Stufe oder Rolle bekommen. */
    static boolean plain(Tracked t) {
        var tags = t.mob.entityTags();
        return t.spec.boss || t.spec.id.contains("_x_") || t.mob.level().dimension() != Instances.DUNGEON || tags.contains("fs_split") || tags.contains("fs_midboss")
                || Mobs.tagValue(t.mob, "fs_inst:") == null || Mobs.tagValue(t.mob, "fs_minion:") != null || Mobs.ownerTag(t.mob) != null;
    }

    /** Einmal kurz nach dem Erscheinen (dann stehen alle Kennungen fest). */
    static void birth(Tracked t) {
        String had = Mobs.tagValue(t.mob, "fs_tier:");
        if (had != null) { restore(t); return; }
        if (!Cfg.I.gates.tiers || plain(t)) return;
        RandomSource r = t.level().getRandom();
        Tier k = roll(t.rank, t.spec.elite, r);
        if (k == Tier.BASIS) { t.mob.addTag("fs_tier:0"); return; }
        apply(t, k, pick(t.mob, k.powers, r));
    }

    /** Nach dem Neuladen: Kraefte wieder aufnehmen, Werte stehen schon im Gegner. */
    private static void restore(Tracked t) {
        if (state(t) != null) return;
        int n = level(t.mob);
        if (n == 0) return;
        List<Power> ps = new ArrayList<>();
        for (String s : t.mob.entityTags()) if (s.startsWith("fs_power:")) try { ps.add(Power.valueOf(s.substring(9))); } catch (Exception ignored) {}
        t.mem.put("tier", new State(Tier.values()[n], ps));
        colour(t);
    }

    /** Diesem Gegner eine Stufe geben. */
    public static void apply(Tracked t, Tier k, List<Power> powers) {
        Mob m = t.mob;
        for (String s : new ArrayList<>(m.entityTags())) if (s.startsWith("fs_tier:") || s.startsWith("fs_power:")) m.removeTag(s);
        m.addTag("fs_tier:" + k.ordinal());
        for (Power p : powers) m.addTag("fs_power:" + p.name());
        strengthen(t, k.hp, k.dmg);
        t.mem.put("tier", new State(k, List.copyOf(powers)));
        rename(t);
        colour(t);
        Effects.ring(t.level(), m.position(), 1.4, Effects.dust(k.rgb, 1.4f), 24);
        if (k.ordinal() >= Tier.HEROISCH.ordinal()) Effects.sound(t.level(), m, SoundEvents.BEACON_ACTIVATE, 1f, 0.7f);
    }

    /** Leben und Schaden vervielfachen; was Vanilla nicht fasst, wird Schadensminderung. */
    static void strengthen(Tracked t, double hp, double dmg) {
        Mob m = t.mob;
        float frac = t.hpFrac();
        double total = m.getMaxHealth() * t.tough * hp;
        AttributeInstance h = m.getAttribute(Attributes.MAX_HEALTH);
        if (h != null) h.setBaseValue(Math.min(1024, total));
        t.tough = Math.max(1, total / 1024);
        for (String s : new ArrayList<>(m.entityTags())) if (s.startsWith("fs_tough:")) m.removeTag(s);
        if (t.tough > 1) m.addTag("fs_tough:" + Math.round(t.tough * 100));
        m.setHealth(m.getMaxHealth() * frac);
        AttributeInstance a = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) a.setBaseValue(a.getBaseValue() * dmg);
    }

    /** Name mit Rang, Rolle, Stufe und Zeichen der Kraefte. */
    static void rename(Tracked t) {
        State s = state(t);
        MutableComponent c = Component.empty().append(Msg.rank(t.rank)).append(Component.literal(" "));
        boolean cap = t.mob.entityTags().contains("fs_captain");
        if (cap) c.append(Msg.t("Captain ", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        Roles.Role role = Roles.of(t);
        if (role != null) c.append(Msg.t(role.icon + " ", ChatFormatting.AQUA)).append(Msg.t(role.title, ChatFormatting.AQUA)).append(Component.literal(" "));
        if (s != null) c.append(Component.literal("✦ ").withStyle(st -> st.withColor(s.tier.rgb))).append(Component.literal(s.tier.title).withStyle(st -> st.withColor(s.tier.rgb).withBold(true))).append(Component.literal(" "));
        int rgb = s != null ? s.tier.rgb : t.spec.elite ? 0xFFAA00 : 0xFF5555;
        c.append(Component.literal(t.spec.name).withStyle(st -> st.withColor(rgb)));
        if (s != null) for (Power p : s.powers) c.append(Component.literal(" " + p.icon).withStyle(st -> st.withColor(p.rgb)));
        t.mob.setCustomName(c);
        t.mob.setCustomNameVisible(t.spec.elite || s != null || role != null || cap);
    }

    // ── Leuchtfarbe (nur beim Client bekannte Teams) ────────────────────

    private static final PlayerTeam[] TEAMS = new PlayerTeam[Tier.values().length];

    static {
        Scoreboard b = new Scoreboard();
        for (Tier k : Tier.values()) {
            PlayerTeam p = new PlayerTeam(b, "fst_" + k.ordinal());
            p.setColor(Optional.ofNullable(teamColor(k.glow)));
            TEAMS[k.ordinal()] = p;
        }
    }

    private static TeamColor teamColor(ChatFormatting f) {
        for (TeamColor c : TeamColor.values()) if (c.name().equals(f.name())) return c;
        return null;
    }

    private static ClientboundSetPlayerTeamPacket member(Tracked t, State s) {
        return ClientboundSetPlayerTeamPacket.createPlayerPacket(TEAMS[s.tier.ordinal()], t.mob.getScoreboardName(), ClientboundSetPlayerTeamPacket.Action.ADD);
    }

    private static void colour(Tracked t) {
        State s = state(t);
        if (s == null) return;
        // Bei unsichtbarem Grundkoerper wuerde sein Umriss sichtbar.
        if (!t.mem.containsKey("ghost")) t.mob.setGlowingTag(true);
        var pk = member(t, s);
        for (ServerPlayer p : t.level().players()) p.connection.send(pk);
    }

    private static void teams(ServerPlayer p) {
        for (PlayerTeam k : TEAMS) p.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(k, true));
        for (Tracked t : Mobs.all()) { State s = state(t); if (s != null) p.connection.send(member(t, s)); }
    }

    // ── Ereignisse ──────────────────────────────────────────────────────

    static void init() {
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> teams(h.player));
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> {
            if (to.dimension() == Instances.DUNGEON) for (Tracked t : Mobs.all()) { State s = state(t); if (s != null && t.mob.level() == to) p.connection.send(member(t, s)); }
        });
        Mobs.DAMAGE.add(Tiers::incoming);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            State s = state(Mobs.get(e));
            if (s == null || !src.is(DamageTypeTags.IS_PROJECTILE)) return true;
            for (Kraft k : s.acts) if (k instanceof Pfeilschild w && w.on) {
                Effects.burst((ServerLevel) e.level(), e.position().add(0, e.getBbHeight() * 0.6, 0), ParticleTypes.CRIT, 8, 0.4, 0.2);
                Effects.sound((ServerLevel) e.level(), e, SoundEvents.SHIELD_BLOCK.value(), 0.8f, 1.5f);
                return false;
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
            if (taken <= 0) return;
            Tracked t = Mobs.get(e);
            State s = state(t);
            if (s != null) for (Kraft k : s.acts) safe(t, () -> k.hurt(t, src, taken));
            if (src.getEntity() instanceof Mob by && by != e) {
                Tracked o = Mobs.get(by);
                State os = state(o);
                if (os != null) for (Kraft k : os.acts) safe(o, () -> k.dealt(o, e, taken));
            }
        });
    }

    private static void safe(Tracked t, Runnable r) {
        try { r.run(); } catch (Exception x) { Awakened.LOG.error("Stufe von " + t.spec.id, x); }
    }

    private static float incoming(Tracked t, float d) {
        State s = state(t);
        if (s != null) for (Kraft k : s.acts) d = k.in(t, d);
        if (t.mem.get("engel") instanceof Guard g && g.mob.isAlive() && t.age < g.until && g.mob.distanceToSqr(t.mob) < 144) d *= 0.35f;
        return d;
    }

    /** Wer gerade beschuetzt wird. */
    private record Guard(Mob mob, long until) {}

    static void tick(Tracked t) {
        if (t.age == 2) birth(t);
        State s = state(t);
        if (s == null) return;
        for (Kraft k : s.acts) safe(t, () -> k.tick(t));
        if (t.age % 8 == 0 && !t.mob.isInvisible()) {
            double r = t.mob.getBbWidth() * 0.5 + 0.45 + 0.05 * s.tier.ordinal();
            int n = 4 + s.tier.ordinal();
            double off = t.age * 0.05;
            var dust = Effects.dust(s.tier.rgb, 0.9f);
            for (int i = 0; i < n; i++) {
                double a = off + Math.PI * 2 * i / n;
                Hits.dot(t.level(), dust, t.mob.getX() + Math.cos(a) * r, t.mob.getY() + 0.2, t.mob.getZ() + Math.sin(a) * r);
            }
            if (s.tier.ordinal() >= Tier.MYTHISCH.ordinal()) t.level().sendParticles(ParticleTypes.END_ROD, t.mob.getX(), t.mob.getY() + t.mob.getBbHeight() + 0.2, t.mob.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
        }
    }

    static void died(Tracked t) {
        State s = state(t);
        if (s == null) return;
        for (Kraft k : s.acts) safe(t, () -> k.died(t));
    }

    // ── Kraefte ─────────────────────────────────────────────────────────

    public enum Power {
        SCHILD("Schild", "⛨", 0x4FB0FF, false, Schild::new),
        TEILUNG("Teilung", "⚯", 0x7FE05A, false, Teilung::new),
        SPIEGEL("Spiegel", "◈", 0xB060FF, false, Spiegel::new),
        HEILKREIS("Heilkreis", "✚", 0x60FF90, false, Heilkreis::new),
        RASEREI("Raserei", "☠", 0xFF3030, false, Raserei::new),
        TELEPORT("Teleport", "⇄", 0xC050FF, true, Teleport::new),
        GRAVITATION("Gravitation", "⊙", 0x8060FF, false, Gravitation::new),
        GIFTSPUR("Giftspur", "☣", 0x80D020, true, Giftspur::new),
        FROSTAURA("Frostaura", "❄", 0x9FE8FF, false, Frostaura::new),
        BESCHWOERUNG("Beschwörung", "✪", 0x9050C0, false, Beschwoerung::new),
        KETTENBLITZ("Kettenblitz", "⚡", 0xFFF060, false, Kettenblitz::new),
        SCHUTZENGEL("Schutzengel", "✙", 0xFFF3B0, false, Schutzengel::new),
        EXPLOSION("Explosion", "✹", 0xFF7A20, false, Explosion::new),
        LEBENSRAUB("Lebensraub", "♥", 0xC01020, false, Lebensraub::new),
        UNSICHTBAR("Unsichtbar", "◌", 0xA0A0A0, true, Unsichtbar::new),
        ZEITBLASE("Zeitblase", "⌛", 0xE0C060, false, Zeitblase::new),
        PFEILSCHILD("Pfeilschild", "➶", 0xC0C0D0, false, Pfeilschild::new),
        BEBEN("Beben", "≋", 0xB08050, false, Beben::new);

        public final String title, icon;
        public final int rgb;
        /** Bewegt den Gegner (nichts fuer feststehende). */
        final boolean moves;
        final Supplier<Kraft> make;

        Power(String title, String icon, int rgb, boolean moves, Supplier<Kraft> make) {
            this.title = title;
            this.icon = icon;
            this.rgb = rgb;
            this.moves = moves;
            this.make = make;
        }
    }

    /** Eine laufende Kraft eines Gegners. */
    abstract static class Kraft {
        /** Naechster Einsatz, Anfang der laufenden Wirkung (-1 = ruht). */
        long next = -1, since = -1;

        void tick(Tracked t) {}
        float in(Tracked t, float d) { return d; }
        void hurt(Tracked t, DamageSource src, float amount) {}
        void dealt(Tracked t, LivingEntity e, float amount) {}
        void died(Tracked t) {}

        /** Takt: nach der Pause beginnt die Kraft, sobald ein Spieler nah genug ist. */
        boolean start(Tracked t, int pause, double range) {
            if (since >= 0) return true;
            if (next < 0) next = t.age + 40 + t.level().getRandom().nextInt(pause / 2 + 1);
            if (t.age < next || Hits.stunned(t) || Hits.nearest(t, range) == null) return false;
            since = t.age;
            return true;
        }

        int k(Tracked t) { return (int) (t.age - since); }

        void stop(Tracked t, int pause) { since = -1; next = t.age + pause; }
    }

    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    static double full(Tracked t) { return t.mob.getMaxHealth() * t.tough; }

    private static void snd(Tracked t, net.minecraft.sounds.SoundEvent s, float vol, float pitch) { Effects.sound(t.level(), t.mob, s, vol, pitch); }

    /** Alle 10 s ein Schild. Gegenmittel: zerschlagen (dann betaeubt) oder 4 s abwarten. */
    static final class Schild extends Kraft {
        double left;
        @Override void tick(Tracked t) {
            if (left > 0) {
                if (t.age % 4 == 0) Effects.ring(t.level(), mid(t.mob), t.mob.getBbWidth() * 0.6 + 0.5, Effects.dust(0x4FB0FF, 1.2f), 14);
                if (k(t) > 100) { left = 0; stop(t, 100); }
                return;
            }
            if (!start(t, 200, 20)) return;
            if (k(t) == 1) snd(t, SoundEvents.BEACON_POWER_SELECT, 1f, 1.6f);
            if (k(t) % 4 == 0) Effects.ring(t.level(), mid(t.mob), 1.8 - k(t) * 0.05, Effects.dust(0x4FB0FF, 1f), 14);
            if (k(t) >= 20) left = full(t) * 0.16;
        }
        @Override float in(Tracked t, float d) {
            if (left <= 0 || t.mob.damageCooldownTime > 10) return d;
            left -= d;
            snd(t, SoundEvents.SHIELD_BLOCK.value(), 0.8f, 1.3f);
            if (left <= 0) {
                stop(t, 200);
                snd(t, SoundEvents.GLASS_BREAK, 1.2f, 0.8f);
                Effects.burst(t.level(), mid(t.mob), ParticleTypes.END_ROD, 25, 0.6, 0.15);
                Hits.stun(t, 40);
            }
            return 0;
        }
    }

    /** Teilt sich einmal bei halbem Leben. Gegenmittel: waehrend der 2 s Zittern 12 % Leben nehmen. */
    static final class Teilung extends Kraft {
        boolean done;
        float from;
        @Override void tick(Tracked t) {
            if (done) return;
            if (since < 0) {
                if (t.hpFrac() > 0.5) return;
                since = t.age;
                from = t.mob.getHealth();
                snd(t, SoundEvents.SLIME_SQUISH, 1.4f, 0.5f);
            }
            if (k(t) % 4 == 0) { Effects.burst(t.level(), mid(t.mob), ParticleTypes.ITEM_SLIME, 10, 0.5, 0.1); Hits.circle(t.level(), t.mob.position(), 1.6, Effects.dust(0x7FE05A, 1f)); }
            if (from - t.mob.getHealth() >= t.mob.getMaxHealth() * 0.12) {
                done = true;
                Hits.stun(t, 30);
                snd(t, SoundEvents.SLIME_BLOCK_BREAK, 1f, 1.4f);
                return;
            }
            if (k(t) < 40) return;
            done = true;
            String inst = Mobs.tagValue(t.mob, "fs_inst:");
            for (int i = 0; i < 2; i++) {
                Vec3 p = Hits.free(t.level(), t.mob.position(), t.mob.position().add(Hits.turn(Hits.facing(t.mob), i == 0 ? 90 : -90).scale(1.5)));
                Mob m = Mobs.spawn(t.level(), p.x, p.y, p.z, t.spec.id, t.rank, 0.35);
                if (m == null) continue;
                if (inst != null) m.addTag("fs_inst:" + inst);
                m.addTag("fs_split");
                AttributeInstance a = m.getAttribute(Attributes.SCALE);
                if (a != null) a.setBaseValue(a.getBaseValue() * 0.7);
                if (t.target() != null) m.setTarget(t.target());
            }
            snd(t, SoundEvents.SLIME_JUMP, 1.4f, 0.6f);
        }
    }

    /** Wirft Schaden zurueck. Gegenmittel: 3 s lang nicht zuschlagen. */
    static final class Spiegel extends Kraft {
        boolean on;
        @Override void tick(Tracked t) {
            if (!start(t, 220, 16)) return;
            int k = k(t);
            if (k == 1) snd(t, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.6f);
            if (k < 26) { if (k % 4 == 0) Hits.circle(t.level(), t.mob.position().add(0, 0.2, 0), 2.6 - k * 0.07, Effects.dust(0xB060FF, 1.2f)); return; }
            on = k < 86;
            if (k % 3 == 0) Effects.ring(t.level(), mid(t.mob).add(0, Math.sin(k * 0.3) * 0.6, 0), t.mob.getBbWidth() * 0.6 + 0.4, ParticleTypes.ENCHANTED_HIT, 10);
            if (!on) stop(t, 220);
        }
        @Override void hurt(Tracked t, DamageSource src, float amount) {
            if (!on || !(src.getEntity() instanceof LivingEntity le) || !Hits.prey(le) || !t.ready("mirror" + le.getId(), 8)) return;
            float back = (float) Math.min(amount * t.tough * 0.35, le.getMaxHealth() * 0.22);
            boolean o = Hits.own;
            Hits.own = true;
            try { le.hurtServer(t.level(), t.level().damageSources().indirectMagic(t.mob, t.mob), back); } finally { Hits.own = o; }
            Effects.line(t.level(), mid(t.mob), mid(le), Effects.dust(0xB060FF, 1f), 0.4);
            snd(t, SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.4f);
        }
    }

    /** Heilkreis am Boden. Gegenmittel: hineinstellen (entweiht ihn) oder den Gegner herauslocken. */
    static final class Heilkreis extends Kraft {
        Vec3 c;
        @Override void tick(Tracked t) {
            if (since < 0) {
                boolean hurt = t.hpFrac() < 0.9;
                if (!hurt) for (Tracked o : Hits.allies(t, 8)) hurt |= o.hpFrac() < 0.9;
                if (!hurt) return;
            }
            if (!start(t, 260, 20)) return;
            int k = k(t);
            if (k <= 1 || c == null) { c = t.mob.position(); snd(t, SoundEvents.BREWING_STAND_BREW, 1.2f, 1.4f); }
            boolean held = !Hits.round(t, c, 3, 2.5).isEmpty();
            if (k % 5 == 0) Hits.circle(t.level(), c, k < 20 ? k * 0.15 : 3, Effects.dust(held ? 0x606060 : 0x60FF90, 1.2f));
            if (k >= 20 && k % 20 == 0 && !held) {
                for (Tracked o : Hits.allies(t, 12)) if (!o.spec.boss && o.mob.position().distanceToSqr(c) < 9) mend(o, 0.04);
                if (t.mob.position().distanceToSqr(c) < 9) mend(t, 0.04);
            }
            if (k >= 140) { c = null; stop(t, 260); }
        }
    }

    static void mend(Tracked o, double frac) {
        if (o.hpFrac() >= 1) return;
        o.mob.heal((float) (o.mob.getMaxHealth() * frac));
        Effects.burst(o.level(), o.mob.position().add(0, o.mob.getBbHeight() + 0.2, 0), ParticleTypes.HEART, 2, 0.2, 0);
    }

    /** Unter 30 % Leben rasend. Gegenmittel: 10 s auf Abstand bleiben, danach erschoepft und verwundbarer. */
    static final class Raserei extends Kraft {
        boolean tired;
        @Override void tick(Tracked t) {
            if (since < 0) {
                if (t.hpFrac() > 0.3 || next > t.age) return;
                since = t.age;
                snd(t, SoundEvents.RAVAGER_ROAR, 1.3f, 1.2f);
            }
            int k = k(t);
            if (k < 24) { if (k % 4 == 0) Effects.burst(t.level(), mid(t.mob), ParticleTypes.ANGRY_VILLAGER, 4, 0.5, 0); return; }
            if (k == 24) { t.mem.put("zeal", 1.35); t.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1, false, false)); }
            if (k < 224) { if (k % 6 == 0) Effects.burst(t.level(), mid(t.mob), Effects.dust(0xFF3030, 1.2f), 4, 0.4, 0); return; }
            if (k == 224) { t.mem.remove("zeal"); tired = true; t.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2, false, false)); }
            if (k % 10 == 0) Effects.burst(t.level(), t.mob.position().add(0, t.mob.getBbHeight(), 0), ParticleTypes.SPLASH, 6, 0.3, 0.1);
            if (k >= 324) { tired = false; stop(t, 300); }
        }
        @Override float in(Tracked t, float d) { return tired ? d * 1.3f : d; }
    }

    /** Springt hinter das Ziel. Gegenmittel: vom markierten Fleck weggehen. */
    static final class Teleport extends Kraft {
        Vec3 spot;
        @Override void tick(Tracked t) {
            LivingEntity foe = t.target();
            if (since < 0 && (foe == null || t.mob.distanceTo(foe) < 4)) return;
            if (!start(t, 140, 22)) return;
            int k = k(t);
            if (spot == null) {
                if (foe == null) { stop(t, 40); return; }
                Vec3 look = foe.getLookAngle().multiply(1, 0, 1);
                Vec3 back = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
                spot = Hits.free(t.level(), foe.position(), foe.position().subtract(back.scale(1.8)));
                // Nie ins Leere springen.
                if (t.level().getBlockState(net.minecraft.core.BlockPos.containing(spot.x, spot.y - 0.1, spot.z)).isAir()) { spot = null; stop(t, 40); return; }
                Hits.sound(t.level(), spot, SoundEvents.ENDERMAN_STARE, 0.7f, 1.6f);
            }
            if (k % 2 == 0) { Hits.circle(t.level(), spot, 1.1, Effects.dust(0xC050FF, 1.2f)); Effects.burst(t.level(), spot.add(0, 0.8, 0), ParticleTypes.PORTAL, 6, 0.3, 0.3); }
            if (k < 20) return;
            Effects.burst(t.level(), mid(t.mob), ParticleTypes.PORTAL, 25, 0.4, 0.3);
            t.mob.teleportTo(spot.x, spot.y, spot.z);
            snd(t, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f);
            for (LivingEntity e : Hits.round(t, spot, 2.2, 2.5)) Hits.hit(t, e, 0.7);
            spot = null;
            stop(t, 140);
        }
    }

    /** Zieht heran. Gegenmittel: schleichen (festhalten) oder den Kreis vorher verlassen. */
    static final class Gravitation extends Kraft {
        @Override void tick(Tracked t) {
            if (!start(t, 200, 9)) return;
            int k = k(t);
            if (k == 1) snd(t, SoundEvents.WARDEN_SONIC_CHARGE, 1f, 1.3f);
            if (k < 26) { if (k % 4 == 0) Hits.circle(t.level(), t.mob.position(), 9, Effects.dust(0x8060FF, 1.1f)); return; }
            for (LivingEntity e : Hits.round(t, t.mob.position(), 9, 5)) {
                double d = e.distanceTo(t.mob);
                if (d < 2.5 || e.isShiftKeyDown()) continue;
                Hits.tug(e, Hits.flat(e.position(), t.mob.position()).scale(0.14));
            }
            if (k % 3 == 0) Hits.circle(t.level(), t.mob.position(), 9 - (k - 26) % 12 * 0.6, ParticleTypes.REVERSE_PORTAL);
            if (k >= 70) stop(t, 200);
        }
    }

    /** Giftlachen auf dem Weg. Gegenmittel: nicht in seiner Spur laufen. */
    static final class Giftspur extends Kraft {
        private final List<Vec3> spots = new ArrayList<>();
        private final List<Long> ends = new ArrayList<>();
        @Override void tick(Tracked t) {
            if (t.age % 8 == 0 && t.target() != null && t.mob.onGround()) {
                Vec3 p = t.mob.position();
                if (spots.isEmpty() || spots.get(spots.size() - 1).distanceToSqr(p) > 1.4) { spots.add(p); ends.add(t.age + 110); }
                if (spots.size() > 12) { spots.remove(0); ends.remove(0); }
            }
            while (!ends.isEmpty() && ends.get(0) < t.age) { spots.remove(0); ends.remove(0); }
            if (t.age % 10 != 0) return;
            for (int i = 0; i < spots.size(); i++) {
                Vec3 p = spots.get(i);
                Effects.burst(t.level(), p.add(0, 0.15, 0), Effects.dust(0x80D020, 1.3f), 5, 0.45, 0);
                if (ends.get(i) - t.age > 90) continue; // frische Lachen wirken erst nach einer Sekunde
                for (LivingEntity e : Hits.round(t, p, 1.0, 1.0)) {
                    if (!t.ready("gift" + e.getId(), 18)) continue;
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 50, 0), t.mob);
                    Hits.magic(t, e, 0.15);
                }
            }
        }
    }

    /** Kaelte nach zwei Sekunden in der Naehe. Gegenmittel: Abstand, anzuenden oder ein kraeftiger Treffer (8 % Leben bricht sie fuer 3 s). */
    static final class Frostaura extends Kraft {
        private final java.util.Map<Integer, Integer> cold = new java.util.HashMap<>();
        @Override void tick(Tracked t) {
            if (t.mob.isOnFire()) next = t.age + 100;
            if (t.age < next || t.age % 10 != 0) return;
            Hits.circle(t.level(), t.mob.position(), 4, t.age % 20 == 0 ? ParticleTypes.SNOWFLAKE : Effects.dust(0x9FE8FF, 1f));
            List<LivingEntity> in = Hits.round(t, t.mob.position(), 4, 3);
            List<Integer> ids = new ArrayList<>();
            for (LivingEntity e : in) ids.add(e.getId());
            cold.keySet().retainAll(ids);
            for (LivingEntity e : in) {
                int n = cold.merge(e.getId(), 10, Integer::sum);
                if (n == 20) e.playSound(SoundEvents.POWDER_SNOW_STEP, 1f, 0.7f);
                if (n < 40) continue;
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2), t.mob);
                e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 40, e.getTicksFrozen() + 45));
            }
        }
        @Override void hurt(Tracked t, DamageSource src, float amount) {
            if (amount < t.mob.getMaxHealth() * 0.08f) return;
            next = Math.max(next, t.age + 60);
            cold.clear();
            snd(t, SoundEvents.GLASS_BREAK, 0.8f, 1.5f);
            Effects.burst(t.level(), mid(t.mob), ParticleTypes.SNOWFLAKE, 14, 0.5, 0.1);
        }
    }

    /** Ruft Helfer. Gegenmittel: waehrend des Rituals 6 % Leben nehmen. */
    static final class Beschwoerung extends Kraft {
        float from;
        @Override void tick(Tracked t) {
            if (since < 0 && t.age % 10 != 0) return;
            if (since < 0 && Hits.minions(t, null) >= 2) return;
            if (!start(t, 320, 18)) return;
            int k = k(t);
            if (k <= 1) { from = t.mob.getHealth(); snd(t, SoundEvents.EVOKER_PREPARE_SUMMON, 1.2f, 1.1f); }
            t.mob.getNavigation().stop();
            if (k % 4 == 0) Hits.circle(t.level(), t.mob.position(), 2.4, Effects.dust(0x9050C0, 1.3f));
            if (from - t.mob.getHealth() >= t.mob.getMaxHealth() * 0.06) { Hits.stun(t, 30); stop(t, 320); return; }
            if (k < 44) return;
            for (int i = 0; i < 2; i++) Hits.call(t, t.spec.id, t.mob.position().add(Hits.turn(Hits.facing(t.mob), 180.0 * i + 90).scale(2.2)), 0.3);
            stop(t, 320);
        }
    }

    /** Blitz, der zwischen nahen Spielern springt. Gegenmittel: auseinander gehen oder Deckung. */
    static final class Kettenblitz extends Kraft {
        ServerPlayer mark;
        @Override void tick(Tracked t) {
            if (!start(t, 160, 16)) return;
            int k = k(t);
            if (k <= 1) { mark = Hits.nearest(t, 16); if (mark != null) Msg.privateSound(mark, SoundEvents.TRIDENT_RETURN, 0.8f, 1.8f); }
            if (mark == null || !Hits.prey(mark) || mark.level() != t.level()) { stop(t, 60); return; }
            if (k % 3 == 0) t.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, mark.getX(), mark.getY() + 1.2, mark.getZ(), 8, 0.5, 0.7, 0.5, 0.05);
            if (k < 28) return;
            if (t.mob.hasLineOfSight(mark) && t.mob.distanceTo(mark) < 20) {
                List<LivingEntity> hit = new ArrayList<>();
                LivingEntity cur = mark;
                Vec3 at = mid(t.mob);
                double f = 0.7;
                while (cur != null && hit.size() < 5) {
                    Effects.line(t.level(), at, mid(cur), Effects.dust(0xFFF060, 1.2f), 0.3);
                    Hits.magic(t, cur, f);
                    hit.add(cur);
                    at = mid(cur);
                    f += 0.25;
                    LivingEntity best = null;
                    for (LivingEntity e : Hits.round(t, cur.position(), 4.5, 3)) if (!hit.contains(e) && (best == null || e.distanceToSqr(cur) < best.distanceToSqr(cur))) best = e;
                    cur = best;
                }
                snd(t, SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.7f);
            }
            mark = null;
            stop(t, 160);
        }
    }

    /** Beschuetzt den schwaechsten Nachbarn. Gegenmittel: zuerst den Engel, oder beide trennen. */
    static final class Schutzengel extends Kraft {
        @Override void tick(Tracked t) {
            if (t.age % 10 != 0 || Hits.stunned(t)) return;
            Tracked best = null;
            for (Tracked o : Hits.allies(t, 10)) {
                if (o.spec.boss || o.spec.id.contains("_x_")) continue;
                if (best == null || o.hpFrac() < best.hpFrac()) best = o;
            }
            if (best == null) return;
            best.mem.put("engel", new Guard(t.mob, best.age + 14));
            Effects.line(t.level(), mid(t.mob), mid(best.mob), Effects.dust(0xFFF3B0, 1f), 0.5);
            Effects.ring(t.level(), best.mob.position().add(0, best.mob.getBbHeight() + 0.2, 0), 0.4, ParticleTypes.END_ROD, 5);
        }
    }

    /** Explodiert nach dem Tod. Gegenmittel: aus dem Kreis gehen. */
    static final class Explosion extends Kraft {
        @Override void died(Tracked t) {
            Vec3 c = t.mob.position();
            ServerLevel l = t.level();
            Hits.sound(l, c, SoundEvents.TNT_PRIMED, 1.3f, 0.8f);
            int[] i = {0};
            Tasks.repeat(1, 3, s -> {
                Hits.circle(l, c, 3, i[0] % 2 == 0 ? Effects.dust(0xFF7A20, 1.4f) : ParticleTypes.FLAME);
                if (i[0]++ < 10) return true;
                Effects.burst(l, c.add(0, 0.6, 0), ParticleTypes.EXPLOSION, 5, 1, 0);
                Hits.sound(l, c, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.1f);
                for (LivingEntity e : Hits.round(t, c, 3, 2.5)) if (Hits.hit(t, e, 1.1)) Hits.knock(e, c, 0.8, 0.4);
                return false;
            });
        }
    }

    /** Heilt sich an Treffern. Gegenmittel: in den roten 4 s nicht treffen lassen. */
    static final class Lebensraub extends Kraft {
        boolean on;
        @Override void tick(Tracked t) {
            if (!start(t, 180, 12)) return;
            int k = k(t);
            if (k == 1) snd(t, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 1.2f);
            if (k < 24) { if (k % 4 == 0) Hits.circle(t.level(), t.mob.position(), 2 - k * 0.05, Effects.dust(0xC01020, 1.2f)); return; }
            on = k < 104;
            if (k % 3 == 0) Effects.burst(t.level(), mid(t.mob), Effects.dust(0xC01020, 1.2f), 4, 0.5, 0);
            if (!on) stop(t, 180);
        }
        @Override void dealt(Tracked t, LivingEntity e, float amount) {
            if (!on || !t.ready("raub", 6)) return;
            t.mob.heal(t.mob.getMaxHealth() * 0.06f);
            Effects.line(t.level(), mid(e), mid(t.mob), ParticleTypes.DAMAGE_INDICATOR, 0.6);
            snd(t, SoundEvents.WITCH_DRINK, 1f, 0.7f);
        }
    }

    /** Unsichtbar bis zum Angriff. Gegenmittel: Fussspuren lesen, jeder Treffer deckt ihn auf. */
    static final class Unsichtbar extends Kraft {
        boolean on;
        private void show(Tracked t) {
            on = false;
            if (t.mem.containsKey("ghost")) Parts.hide(t, false); else t.mob.setInvisible(false);
            for (var e : gear.entrySet()) t.mob.setItemSlot(e.getKey(), e.getValue());
            gear.clear();
            if (!t.mem.containsKey("ghost")) t.mob.setGlowingTag(true);
            t.mob.setCustomNameVisible(true);
            Effects.burst(t.level(), mid(t.mob), ParticleTypes.POOF, 14, 0.4, 0.03);
            stop(t, 160);
        }
        private final java.util.EnumMap<net.minecraft.world.entity.EquipmentSlot, ItemStack> gear = new java.util.EnumMap<>(net.minecraft.world.entity.EquipmentSlot.class);
        @Override void tick(Tracked t) {
            if (on) {
                if (t.age % 5 == 0) t.level().sendParticles(ParticleTypes.ASH, t.mob.getX(), t.mob.getY() + 0.1, t.mob.getZ(), 5, 0.2, 0.05, 0.2, 0);
                if (t.age % 10 == 0) t.level().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, t.mob.getX(), t.mob.getY() + 0.1, t.mob.getZ(), 1, 0.1, 0, 0.1, 0.002);
                if (k(t) > 160 || Moves.busy(t) && k(t) > 30) show(t);
                return;
            }
            if (since < 0 && t.age % 5 != 0 || Moves.busy(t)) return;
            if (!start(t, 160, 20)) return;
            if (k(t) == 1) snd(t, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1f, 1.2f);
            if (k(t) % 3 == 0) Effects.burst(t.level(), mid(t.mob), ParticleTypes.LARGE_SMOKE, 5, 0.3, 0.01);
            if (k(t) < 16) return;
            on = true;
            since = t.age;
            if (t.mem.containsKey("ghost")) Parts.hide(t, true); else t.mob.setInvisible(true);
            for (var s : net.minecraft.world.entity.EquipmentSlot.values()) {
                ItemStack i = t.mob.getItemBySlot(s);
                if (!i.isEmpty()) { gear.put(s, i.copy()); t.mob.setItemSlot(s, ItemStack.EMPTY); }
            }
            t.mob.setGlowingTag(false);
            t.mob.setCustomNameVisible(false);
        }
        @Override void hurt(Tracked t, DamageSource src, float amount) { if (on) show(t); }
        @Override void dealt(Tracked t, LivingEntity e, float amount) { if (on) show(t); }
    }

    /** Blase, in der alles zaeh wird. Gegenmittel: den Kreis vorher verlassen. */
    static final class Zeitblase extends Kraft {
        Vec3 c;
        @Override void tick(Tracked t) {
            if (!start(t, 240, 16)) return;
            int k = k(t);
            if (k <= 1 || c == null) {
                ServerPlayer p = Hits.nearest(t, 16);
                if (p == null) { stop(t, 40); return; }
                c = p.position();
                Hits.sound(t.level(), c, SoundEvents.BELL_RESONATE, 1.2f, 1.4f);
            }
            if (k % 4 == 0) Hits.circle(t.level(), c, 2.8, Effects.dust(0xE0C060, 1.2f));
            if (k < 28) return;
            if (k % 6 == 0) Effects.burst(t.level(), c.add(0, 1.2, 0), ParticleTypes.WAX_ON, 10, 1.4, 0.02);
            if (k % 10 == 0) for (LivingEntity e : Hits.round(t, c, 2.8, 3)) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 14, 3), t.mob);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 14, 1), t.mob);
            }
            if (k >= 100) { c = null; stop(t, 240); }
        }
    }

    /** Geschosse prallen ab. Gegenmittel: Nahkampf. */
    static final class Pfeilschild extends Kraft {
        boolean on;
        @Override void tick(Tracked t) {
            if (!start(t, 200, 24)) return;
            int k = k(t);
            if (k == 1) snd(t, SoundEvents.SHIELD_BLOCK.value(), 1.2f, 0.6f);
            if (k < 16) { if (k % 4 == 0) Effects.ring(t.level(), mid(t.mob), 1.4, ParticleTypes.CLOUD, 10); return; }
            on = k < 106;
            if (k % 4 == 0) Effects.ring(t.level(), mid(t.mob).add(0, (k % 12) * 0.08 - 0.4, 0), t.mob.getBbWidth() * 0.6 + 0.5, ParticleTypes.CLOUD, 8);
            if (!on) stop(t, 200);
        }
    }

    /** Bodenwelle. Gegenmittel: darueber springen. */
    static final class Beben extends Kraft {
        Vec3 c;
        private final java.util.Set<Integer> hit = new java.util.HashSet<>();
        @Override void tick(Tracked t) {
            if (since < 0 && !t.mob.onGround()) return;
            if (!start(t, 180, 7)) return;
            int k = k(t);
            if (k <= 1 || c == null) { c = t.mob.position(); hit.clear(); snd(t, SoundEvents.RAVAGER_STEP, 1.4f, 0.5f); }
            if (k < 24) { if (k % 4 == 0) Hits.circle(t.level(), t.mob.position(), 3 - k * 0.1, Effects.dust(0xB08050, 1.4f)); c = t.mob.position(); return; }
            double r = 1 + (k - 24) * 0.4;
            if (k == 24) snd(t, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.6f);
            Hits.circle(t.level(), c, r, ParticleTypes.CRIT);
            for (LivingEntity e : Hits.round(t, c, r + 0.4, 1)) {
                double d = Math.sqrt((e.getX() - c.x) * (e.getX() - c.x) + (e.getZ() - c.z) * (e.getZ() - c.z));
                if (d < r - 0.6 || e.getY() > c.y + 0.45 || !hit.add(e.getId())) continue;
                if (Hits.hit(t, e, 0.6)) Hits.knock(e, c, 0.3, 0.5);
            }
            if (r >= 7) { c = null; stop(t, 180); }
        }
    }
}
