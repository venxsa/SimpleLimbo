package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.handler.codec.MessageToMessageDecoder;
import org.simplelimbo.protocol.io.PacketByteBuf;

import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

public final class PacketDecompressor extends MessageToMessageDecoder<ByteBuf> {
    private static final int MAX_UNCOMPRESSED = 8 * 1024 * 1024;
    private final Inflater inflater = new Inflater();

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf in, List<Object> out) {
        if (!in.isReadable()) {
            return;
        }
        PacketByteBuf buffer = new PacketByteBuf(in);
        int uncompressedLength = buffer.readVarInt();
        if (uncompressedLength == 0) {
            out.add(in.readRetainedSlice(in.readableBytes()));
            return;
        }
        if (uncompressedLength < 0 || uncompressedLength > MAX_UNCOMPRESSED) {
            throw new CorruptedFrameException("Invalid uncompressed packet length " + uncompressedLength);
        }
        byte[] compressed = new byte[in.readableBytes()];
        in.readBytes(compressed);
        byte[] output = new byte[uncompressedLength];
        try {
            inflater.setInput(compressed);
            int offset = 0;
            while (!inflater.finished()) {
                int read = inflater.inflate(output, offset, output.length - offset);
                if (read == 0) {
                    if (inflater.needsInput()) {
                        throw new CorruptedFrameException("Truncated compressed packet");
                    }
                    if (inflater.needsDictionary()) {
                        throw new CorruptedFrameException("Unexpected zlib dictionary");
                    }
                    if (offset == output.length && !inflater.finished()) {
                        int extra = inflater.inflate(new byte[1]);
                        if (extra > 0 || !inflater.finished()) {
                            throw new CorruptedFrameException("Compressed packet exceeds declared length " + uncompressedLength);
                        }
                    }
                }
                offset += read;
            }
            if (offset != uncompressedLength) {
                throw new CorruptedFrameException("Decompressed length mismatch: expected " + uncompressedLength + ", got " + offset);
            }
            ByteBuf uncompressed = context.alloc().buffer(uncompressedLength);
            uncompressed.writeBytes(output);
            out.add(uncompressed);
        } catch (DataFormatException e) {
            throw new CorruptedFrameException("Invalid compressed packet", e);
        } finally {
            inflater.reset();
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext context) {
        inflater.end();
    }
}
