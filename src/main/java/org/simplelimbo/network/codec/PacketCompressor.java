package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import org.simplelimbo.protocol.io.PacketByteBuf;

import java.util.zip.Deflater;

public final class PacketCompressor extends MessageToByteEncoder<ByteBuf> {
    private final int threshold;
    private final Deflater deflater = new Deflater();

    public PacketCompressor(int threshold) {
        this.threshold = threshold;
    }

    @Override
    protected void encode(ChannelHandlerContext context, ByteBuf in, ByteBuf out) {
        int uncompressedLength = in.readableBytes();
        PacketByteBuf buffer = new PacketByteBuf(out);
        if (uncompressedLength < threshold) {
            buffer.writeVarInt(0);
            out.writeBytes(in);
            return;
        }
        buffer.writeVarInt(uncompressedLength);
        byte[] input = new byte[uncompressedLength];
        in.readBytes(input);
        deflater.setInput(input);
        deflater.finish();
        byte[] chunk = new byte[8192];
        try {
            while (!deflater.finished()) {
                int compressed = deflater.deflate(chunk);
                out.writeBytes(chunk, 0, compressed);
            }
        } finally {
            deflater.reset();
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext context) {
        deflater.end();
    }
}
