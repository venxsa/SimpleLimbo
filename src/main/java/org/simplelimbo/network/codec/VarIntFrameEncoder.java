package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import org.simplelimbo.protocol.io.PacketByteBuf;

public final class VarIntFrameEncoder extends MessageToByteEncoder<ByteBuf> {
    @Override
    protected void encode(ChannelHandlerContext context, ByteBuf in, ByteBuf out) {
        int length = in.readableBytes();
        int header = PacketByteBuf.varIntSize(length);
        out.ensureWritable(header + length);
        new PacketByteBuf(out).writeVarInt(length);
        out.writeBytes(in);
    }
}
