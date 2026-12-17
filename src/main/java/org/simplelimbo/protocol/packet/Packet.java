package org.simplelimbo.protocol.packet;

import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.version.ProtocolVersion;

public interface Packet {
    default void encode(PacketByteBuf buffer, ProtocolVersion version) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }
}
