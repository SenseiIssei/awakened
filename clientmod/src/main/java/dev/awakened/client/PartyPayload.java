package dev.awakened.client;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Gruppenanzeige vom Server (Awakened). Gleiches Format wie dort. */
public record PartyPayload(List<Member> members) implements CustomPacketPayload {
    /** flags: 1 Anfuehrer, 2 gleiche Welt, 4 im Gate. */
    public record Member(String name, float hp, float max, int food, float absorb, int flags) {}

    public static final Type<PartyPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("awakened_client", "party"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PartyPayload> CODEC = StreamCodec.ofMember(PartyPayload::write, PartyPayload::read);

    private void write(RegistryFriendlyByteBuf b) {
        b.writeByte(members.size());
        for (Member m : members) {
            b.writeUtf(m.name(), 16);
            b.writeFloat(m.hp());
            b.writeFloat(m.max());
            b.writeByte(m.food());
            b.writeFloat(m.absorb());
            b.writeByte(m.flags());
        }
    }

    private static PartyPayload read(RegistryFriendlyByteBuf b) {
        int n = Math.min(8, b.readUnsignedByte());
        List<Member> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) l.add(new Member(b.readUtf(16), b.readFloat(), b.readFloat(), b.readUnsignedByte(), b.readFloat(), b.readUnsignedByte()));
        return new PartyPayload(l);
    }

    @Override
    public Type<PartyPayload> type() { return TYPE; }
}
