package org.simplelimbo.protocol.state;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;
import org.simplelimbo.bootstrap.LimboApplication;
import org.simplelimbo.config.ForwardingConfig;
import org.simplelimbo.config.ForwardingMode;
import org.simplelimbo.config.LimboConfig;
import org.simplelimbo.network.codec.MinecraftDecoder;
import org.simplelimbo.network.codec.MinecraftEncoder;
import org.simplelimbo.network.codec.PacketCompressor;
import org.simplelimbo.network.codec.PacketDecompressor;
import org.simplelimbo.network.codec.VarIntFrameDecoder;
import org.simplelimbo.network.codec.VarIntFrameEncoder;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.forwarding.VelocityForwarding;
import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.world.cache.PacketCache;
import org.simplelimbo.world.registry.CodecRegistry;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginFlowTest {
    private static EmbeddedChannel createServerChannel(LimboConfig config, PlayerSession[] sessionRef) throws Exception {
        PacketRegistry registry = new PacketRegistry();
        PacketCache cache = new PacketCache(new CodecRegistry());
        LimboApplication app = new LimboApplication(Path.of("limbo.yml"));
        StateHandler stateHandler = new StateHandler(config, cache, app);
        EmbeddedChannel channel = new EmbeddedChannel();
        PlayerSession session = new PlayerSession(channel, stateHandler);
        sessionRef[0] = session;
        channel.pipeline()
                .addLast("frame-decoder", new VarIntFrameDecoder())
                .addLast("frame-encoder", new VarIntFrameEncoder())
                .addLast("decoder", new MinecraftDecoder(session, registry))
                .addLast("encoder", new MinecraftEncoder(session, registry))
                .addLast("session", session);
        return channel;
    }

    private static ByteBuf frameRawPacket(int id, java.util.function.Consumer<PacketByteBuf> writer) {
        ByteBuf body = Unpooled.buffer();
        PacketByteBuf bodyBuf = new PacketByteBuf(body);
        bodyBuf.writeVarInt(id);
        writer.accept(bodyBuf);

        ByteBuf frame = Unpooled.buffer();
        PacketByteBuf frameBuf = new PacketByteBuf(frame);
        frameBuf.writeVarInt(body.readableBytes());
        frame.writeBytes(body);
        body.release();
        return frame;
    }

    private static byte[] signVelocityPayload(String secret, String ip, UUID uuid, String username) throws Exception {
        ByteBuf body = Unpooled.buffer();
        try {
            PacketByteBuf buf = new PacketByteBuf(body);
            buf.writeVarInt(1);
            buf.writeString(ip);
            buf.writeUuid(uuid);
            buf.writeString(username);
            buf.writeVarInt(1);
            buf.writeString("textures");
            buf.writeString("abc");
            buf.writeBoolean(true);
            buf.writeString("sig");
            byte[] payload = new byte[body.readableBytes()];
            body.readBytes(payload);

            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hmac = mac.doFinal(payload);

            byte[] full = new byte[hmac.length + payload.length];
            System.arraycopy(hmac, 0, full, 0, hmac.length);
            System.arraycopy(payload, 0, full, hmac.length, payload.length);
            return full;
        } finally {
            body.release();
        }
    }

    @Test
    void velocityForwardingAndCompressionFullLoginFlow() throws Exception {
        String secret = "velocity-test-secret";
        LimboConfig config = new LimboConfig(
                "0.0.0.0",
                25565,
                10,
                "Test",
                "Welcome",
                false,
                16,
                new ForwardingConfig(ForwardingMode.VELOCITY, secret));

        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = createServerChannel(config, ref);
        PlayerSession session = ref[0];

        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeVarInt(ProtocolVersion.V1_21_11.number());
            buf.writeString("localhost");
            buf.writeShort(25565);
            buf.writeVarInt(2);
        }));

        UUID claimedUuid = UUID.randomUUID();
        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeString("ClientName");
            buf.writeUuid(claimedUuid);
        }));

        ByteBuf requestWire = server.readOutbound();
        assertNotNull(requestWire);
        PacketByteBuf requestBuf = new PacketByteBuf(requestWire);
        requestBuf.readVarInt();
        assertEquals(0x04, requestBuf.readVarInt());
        int messageId = requestBuf.readVarInt();
        assertEquals(VelocityForwarding.CHANNEL, requestBuf.readString(64));
        assertArrayEquals(new byte[]{VelocityForwarding.REQUEST_VERSION}, requestBuf.readRemainingBytes());
        requestWire.release();

        UUID realUuid = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
        byte[] signed = signVelocityPayload(secret, "198.51.100.7", realUuid, "RealPlayer");
        server.writeInbound(frameRawPacket(0x02, buf -> {
            buf.writeVarInt(messageId);
            buf.writeBoolean(true);
            buf.writeBytes(signed);
        }));

        assertEquals("RealPlayer", session.username());
        assertEquals(realUuid, session.uuid());
        assertEquals("198.51.100.7", session.address());

        ByteBuf setCompressionWire = server.readOutbound();
        assertNotNull(setCompressionWire);
        PacketByteBuf scBuf = new PacketByteBuf(setCompressionWire);
        scBuf.readVarInt();
        assertEquals(0x03, scBuf.readVarInt());
        assertEquals(16, scBuf.readVarInt());
        setCompressionWire.release();

        ByteBuf loginSuccessWire = server.readOutbound();
        assertNotNull(loginSuccessWire);
        EmbeddedChannel clientCodec = new EmbeddedChannel(
                new VarIntFrameDecoder(),
                new PacketDecompressor(),
                new VarIntFrameEncoder(),
                new PacketCompressor(16));
        assertTrue(clientCodec.writeInbound(loginSuccessWire));
        ByteBuf loginSuccessBody = clientCodec.readInbound();
        assertNotNull(loginSuccessBody);
        PacketByteBuf lsBuf = new PacketByteBuf(loginSuccessBody);
        assertEquals(0x02, lsBuf.readVarInt());
        assertEquals(realUuid, lsBuf.readUuid());
        assertEquals("RealPlayer", lsBuf.readString(16));
        assertEquals(1, lsBuf.readVarInt());
        assertEquals("textures", lsBuf.readString(64));
        assertEquals("abc", lsBuf.readString(64));
        assertTrue(lsBuf.readBoolean());
        assertEquals("sig", lsBuf.readString(64));
        loginSuccessBody.release();

        ByteBuf ackRaw = Unpooled.buffer();
        new PacketByteBuf(ackRaw).writeVarInt(0x03);
        assertTrue(clientCodec.writeOutbound(ackRaw));
        ByteBuf ackWire = clientCodec.readOutbound();
        server.writeInbound(ackWire);

        assertEquals(ConnectionState.CONFIGURATION, session.state());
        ByteBuf configPacket = server.readOutbound();
        assertNotNull(configPacket);
        configPacket.release();

        clientCodec.finishAndReleaseAll();
        server.finishAndReleaseAll();
    }

    @Test
    void disconnectsWhenVelocityPluginResponseUnsuccessful() throws Exception {
        LimboConfig config = new LimboConfig(
                "0.0.0.0",
                25565,
                10,
                "Test",
                "Welcome",
                false,
                256,
                new ForwardingConfig(ForwardingMode.VELOCITY, "secret"));

        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = createServerChannel(config, ref);

        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeVarInt(ProtocolVersion.V1_21_11.number());
            buf.writeString("localhost");
            buf.writeShort(25565);
            buf.writeVarInt(2);
        }));
        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeString("Player");
            buf.writeUuid(UUID.randomUUID());
        }));

        ByteBuf requestWire = server.readOutbound();
        PacketByteBuf requestBuf = new PacketByteBuf(requestWire);
        requestBuf.readVarInt();
        requestBuf.readVarInt();
        int messageId = requestBuf.readVarInt();
        requestWire.release();

        server.writeInbound(frameRawPacket(0x02, buf -> {
            buf.writeVarInt(messageId);
            buf.writeBoolean(false);
        }));

        ByteBuf disconnectWire = server.readOutbound();
        assertNotNull(disconnectWire);
        PacketByteBuf dBuf = new PacketByteBuf(disconnectWire);
        dBuf.readVarInt();
        assertEquals(0x00, dBuf.readVarInt());
        assertTrue(dBuf.readString(1024).contains("This server requires you to connect with Velocity."));
        disconnectWire.release();

        assertFalse(server.isActive());
        server.finishAndReleaseAll();
    }

    @Test
    void disconnectsWhenVelocitySignatureInvalid() throws Exception {
        LimboConfig config = new LimboConfig(
                "0.0.0.0",
                25565,
                10,
                "Test",
                "Welcome",
                false,
                256,
                new ForwardingConfig(ForwardingMode.VELOCITY, "secret"));

        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = createServerChannel(config, ref);

        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeVarInt(ProtocolVersion.V1_21_11.number());
            buf.writeString("localhost");
            buf.writeShort(25565);
            buf.writeVarInt(2);
        }));
        server.writeInbound(frameRawPacket(0x00, buf -> {
            buf.writeString("Player");
            buf.writeUuid(UUID.randomUUID());
        }));

        ByteBuf requestWire = server.readOutbound();
        PacketByteBuf requestBuf = new PacketByteBuf(requestWire);
        requestBuf.readVarInt();
        requestBuf.readVarInt();
        int messageId = requestBuf.readVarInt();
        requestWire.release();

        byte[] badSigned = signVelocityPayload("wrong-secret", "1.2.3.4", UUID.randomUUID(), "Player");
        server.writeInbound(frameRawPacket(0x02, buf -> {
            buf.writeVarInt(messageId);
            buf.writeBoolean(true);
            buf.writeBytes(badSigned);
        }));

        ByteBuf disconnectWire = server.readOutbound();
        assertNotNull(disconnectWire);
        PacketByteBuf dBuf = new PacketByteBuf(disconnectWire);
        dBuf.readVarInt();
        assertEquals(0x00, dBuf.readVarInt());
        disconnectWire.release();

        assertFalse(server.isActive());
        server.finishAndReleaseAll();
    }
}
