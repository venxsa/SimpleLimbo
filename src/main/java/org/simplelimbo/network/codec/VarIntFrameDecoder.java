package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.CorruptedFrameException;

import java.util.List;

public final class VarIntFrameDecoder extends ByteToMessageDecoder {
    private static final int MAX_FRAME = 2097151;

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf in, List<Object> out) {
        in.markReaderIndex();
        int length = 0;
        for (int shift = 0; shift < 21; shift += 7) {
            if (!in.isReadable()) {
                in.resetReaderIndex();
                return;
            }
            byte current = in.readByte();
            length |= (current & 0x7F) << shift;
            if ((current & 0x80) == 0) {
                if (length <= 0 || length > MAX_FRAME) {
                    throw new CorruptedFrameException("Invalid frame length " + length);
                }
                if (in.readableBytes() < length) {
                    in.resetReaderIndex();
                    return;
                }
                out.add(in.readRetainedSlice(length));
                return;
            }
        }
        throw new CorruptedFrameException("Frame length is too long");
    }
}
