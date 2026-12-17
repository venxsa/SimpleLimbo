package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.protocol.state.ConnectionState;

public final class MinecraftEncoder extends MessageToByteEncoder<Packet> {
    private final PlayerSession session;
    private final PacketRegistry registry;

    public MinecraftEncoder(PlayerSession session, PacketRegistry registry) {
        this.session = session;
        this.registry = registry;
    }

    @Override
    protected void encode(ChannelHandlerContext context, Packet packet, ByteBuf out) {
        encodePacket(registry, session.state(), session.version(), packet, out);
    }

    public static void encodePacket(PacketRegistry registry, ConnectionState state, ProtocolVersion version, Packet packet, ByteBuf out) {
        PacketByteBuf buffer = new PacketByteBuf(out);
        buffer.writeVarInt(registry.id(state, version, packet.getClass()));
        packet.encode(buffer, version);
    }
}
