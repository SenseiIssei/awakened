package dev.awakened.server.i18n;

import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Sprache je Spieler. Standard (system.language = "en"): alle sehen Englisch.
 * "auto": deutsche Clients sehen Deutsch, alle anderen Englisch. "de": alle Deutsch.
 * Uebersetzt wird erst beim Verschicken der Pakete.
 */
public final class Lang {
    private Lang() {}

    private static final AttributeKey<Boolean> KEY = AttributeKey.valueOf("awakened_english");
    private static final ThreadLocal<Boolean> NOW = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final Set<String> TEXT = Set.of("label", "title", "external_title", "text", "contents", "body", "actions", "exit_action");

    public static boolean english(String code) {
        String mode = dev.awakened.server.core.Cfg.I.system.language;
        if (mode == null || mode.isBlank() || mode.equalsIgnoreCase("en")) return true;
        if (mode.equalsIgnoreCase("de")) return false;
        if (code == null || code.isEmpty()) return false;
        String c = code.toLowerCase(Locale.ROOT);
        for (String g : new String[]{"de_", "nds_", "bar", "ksh", "swg", "sxu"}) if (c.startsWith(g)) return false;
        return !c.equals("de");
    }

    public static boolean english(ServerPlayer p) { return english(p.clientInformation().language()); }

    public static void set(Channel c, String code) { c.attr(KEY).set(english(code)); }

    public static boolean english(Channel c) {
        Boolean b = c.attr(KEY).get();
        return b != null ? b : english((String) null);
    }

    /** Waehrend ein Paket fuer einen englischen Client gepackt wird. */
    public static boolean active() { return NOW.get(); }

    public static void active(boolean on) { NOW.set(on); }

    /** Dialoge aus dem Datenpaket stehen als NBT im Paket. */
    public static Packet<?> dialogs(Packet<?> p) {
        if (!(p instanceof ClientboundRegistryDataPacket d) || !d.registry().equals(Registries.DIALOG)) return p;
        List<RegistrySynchronization.PackedRegistryEntry> out = new ArrayList<>();
        for (var e : d.entries()) out.add(new RegistrySynchronization.PackedRegistryEntry(e.id(), e.id().getNamespace().equals("awakened") ? e.data().map(Lang::tag) : e.data()));
        return new ClientboundRegistryDataPacket(d.registry(), out);
    }

    private static Tag tag(Tag t) {
        if (t instanceof StringTag s) return StringTag.valueOf(Translator.tr(s.value()));
        if (t instanceof CompoundTag c) {
            CompoundTag n = c.copy();
            for (String k : c.keySet()) if (TEXT.contains(k)) n.put(k, tag(c.get(k)));
            return n;
        }
        if (t instanceof ListTag l) {
            ListTag n = new ListTag();
            for (Tag x : l) n.add(tag(x));
            return n;
        }
        return t;
    }
}
