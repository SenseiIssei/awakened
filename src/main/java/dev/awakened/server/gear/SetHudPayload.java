package dev.awakened.server.gear;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Set-Anzeige fuer Awakened Client: welches Set aktiv ist und bis zu drei Balken.
 * Leeres Set = Anzeige aus. Gleiches Format wie im Client-Mod.
 */
public record SetHudPayload(String set, String title, int accent, List<Bar> bars) implements CustomPacketPayload {
    /** value 0..1; flags: 1 = bereit/voll (leuchtet), 2 = aktiv (pulsiert). */
    public record Bar(String label, float value, int color, String right, int flags) {}

    public static final Type<SetHudPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("awakened_client", "sethud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetHudPayload> CODEC = StreamCodec.ofMember(SetHudPayload::write, SetHudPayload::read);

    static final SetHudPayload OFF = new SetHudPayload("", "", 0, List.of());

    private void write(RegistryFriendlyByteBuf b) {
        b.writeUtf(set, 32);
        b.writeUtf(title, 48);
        b.writeInt(accent);
        b.writeByte(bars.size());
        for (Bar x : bars) {
            b.writeUtf(x.label(), 32);
            b.writeFloat(x.value());
            b.writeInt(x.color());
            b.writeUtf(x.right(), 16);
            b.writeByte(x.flags());
        }
    }

    private static SetHudPayload read(RegistryFriendlyByteBuf b) {
        String set = b.readUtf(32), title = b.readUtf(48);
        int accent = b.readInt();
        int n = Math.min(3, b.readUnsignedByte());
        List<Bar> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) l.add(new Bar(b.readUtf(32), b.readFloat(), b.readInt(), b.readUtf(16), b.readUnsignedByte()));
        return new SetHudPayload(set, title, accent, l);
    }

    @Override
    public Type<SetHudPayload> type() { return TYPE; }
}
