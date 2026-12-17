package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.PacketRegistry;

import java.util.List;

public final class MinecraftDecoder extends MessageToMessageDecoder<ByteBuf> {
    private final PlayerSession session;
    private final PacketRegistry registry;

    public MinecraftDecoder(PlayerSession session, PacketRegistry registry) {
        this.session = session;
        this.registry = registry;
    }

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf in, List<Object> out) {
        PacketByteBuf buffer = new PacketByteBuf(in);
        int id = buffer.readVarInt();
        registry.decoder(session.state(), session.version(), id)
                .ifPresent(decoder -> out.add(decoder.apply(buffer)));
    }
}
