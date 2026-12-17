package org.simplelimbo.network.codec;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.DecoderException;
import org.junit.jupiter.api.Test;
import org.simplelimbo.protocol.io.PacketByteBuf;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompressionCodecTest {
    @Test
    void writesZeroDataLengthWhenBelowThreshold() {
        EmbeddedChannel channel = new EmbeddedChannel(
                new VarIntFrameDecoder(),
                new VarIntFrameEncoder(),
                new PacketDecompressor(),
                new PacketCompressor(256));

        byte[] payload = "small-packet".getBytes(StandardCharsets.UTF_8);
        assertTrue(channel.writeOutbound(Unpooled.wrappedBuffer(payload)));
        ByteBuf wire = channel.readOutbound();
        assertNotNull(wire);

        ByteBuf check = wire.retainedDuplicate();
        PacketByteBuf checkBuf = new PacketByteBuf(check);
        int packetLength = checkBuf.readVarInt();
        int dataLength = checkBuf.readVarInt();
        assertEquals(0, dataLength);
        assertEquals(1 + payload.length, packetLength);
        check.release();

        assertTrue(channel.writeInbound(wire));
        ByteBuf decoded = channel.readInbound();
        assertNotNull(decoded);
        byte[] actual = new byte[decoded.readableBytes()];
        decoded.readBytes(actual);
        decoded.release();

        assertEquals("small-packet", new String(actual, StandardCharsets.UTF_8));
        channel.finishAndReleaseAll();
    }

    @Test
    void compressesAndDecompressesWhenAtOrAboveThreshold() {
        EmbeddedChannel channel = new EmbeddedChannel(
                new VarIntFrameDecoder(),
                new VarIntFrameEncoder(),
                new PacketDecompressor(),
                new PacketCompressor(32));

        String large = "SimpleLimbo-Velocity-Compression-".repeat(20);
        byte[] payload = large.getBytes(StandardCharsets.UTF_8);
        assertTrue(channel.writeOutbound(Unpooled.wrappedBuffer(payload)));
        ByteBuf wire = channel.readOutbound();
        assertNotNull(wire);

        ByteBuf check = wire.retainedDuplicate();
        PacketByteBuf checkBuf = new PacketByteBuf(check);
        int packetLength = checkBuf.readVarInt();
        int dataLength = checkBuf.readVarInt();
        assertEquals(payload.length, dataLength);
        assertTrue(packetLength < payload.length);
        check.release();

        assertTrue(channel.writeInbound(wire));
        ByteBuf decoded = channel.readInbound();
        assertNotNull(decoded);
        byte[] actual = new byte[decoded.readableBytes()];
        decoded.readBytes(actual);
        decoded.release();

        assertEquals(large, new String(actual, StandardCharsets.UTF_8));
        channel.finishAndReleaseAll();
    }

    @Test
    void rejectsCorruptedCompressedPayload() {
        EmbeddedChannel channel = new EmbeddedChannel(
                new VarIntFrameDecoder(),
                new PacketDecompressor());

        ByteBuf badFrame = Unpooled.buffer();
        PacketByteBuf buf = new PacketByteBuf(badFrame);
        ByteBuf body = Unpooled.buffer();
        PacketByteBuf bodyBuf = new PacketByteBuf(body);
        bodyBuf.writeVarInt(64);
        bodyBuf.writeBytes(new byte[]{1, 2, 3, 4, 5});
        buf.writeVarInt(body.readableBytes());
        badFrame.writeBytes(body);
        body.release();

        assertThrows(DecoderException.class, () -> channel.writeInbound(badFrame));
        channel.finishAndReleaseAll();
    }
}
