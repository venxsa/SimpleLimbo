package org.simplelimbo.protocol.state;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.simplelimbo.bootstrap.LimboApplication;
import org.simplelimbo.config.ForwardingConfig;
import org.simplelimbo.config.ForwardingMode;
import org.simplelimbo.config.LimboConfig;
import org.simplelimbo.network.codec.MinecraftDecoder;
import org.simplelimbo.network.codec.MinecraftEncoder;
import org.simplelimbo.network.codec.VarIntFrameDecoder;
import org.simplelimbo.network.codec.VarIntFrameEncoder;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.world.cache.PacketCache;
import org.simplelimbo.world.registry.CodecRegistry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BungeeFlowTest {
    private static final String UUID_TEXT = "00112233445566778899aabbccddeeff";
    private static final UUID UUID_VALUE = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
    private static final String TEXTURES = "{\"name\":\"textures\",\"value\":\"abc\",\"signature\":\"sig\"}";

    private static PacketCache cache;

    @BeforeAll
    static void loadCache() throws Exception {
        cache = new PacketCache(new CodecRegistry());
    }

    private static EmbeddedChannel channel(ForwardingMode mode, String secret, PlayerSession[] ref) {
        LimboConfig config = new LimboConfig("0.0.0.0", 25565, 10, "Test", "Welcome", false, -1,
                new ForwardingConfig(mode, secret));
        PacketRegistry registry = new PacketRegistry();
        LimboApplication app = new LimboApplication(Path.of("limbo.yml"));
        EmbeddedChannel channel = new EmbeddedChannel();
        PlayerSession session = new PlayerSession(channel, new StateHandler(config, cache, app));
        ref[0] = session;
        channel.pipeline()
                .addLast("frame-decoder", new VarIntFrameDecoder())
                .addLast("frame-encoder", new VarIntFrameEncoder())
                .addLast("decoder", new MinecraftDecoder(session, registry))
                .addLast("encoder", new MinecraftEncoder(session, registry))
                .addLast("session", session);
        return channel;
    }

    private static ByteBuf frame(int id, Consumer<PacketByteBuf> writer) {
        ByteBuf body = Unpooled.buffer();
        PacketByteBuf bodyBuf = new PacketByteBuf(body);
        bodyBuf.writeVarInt(id);
        writer.accept(bodyBuf);
        ByteBuf frame = Unpooled.buffer();
        new PacketByteBuf(frame).writeVarInt(body.readableBytes());
        frame.writeBytes(body);
        body.release();
        return frame;
    }

    private static void handshake(EmbeddedChannel server, ProtocolVersion version, String host) {
        server.writeInbound(frame(0x00, buf -> {
            buf.writeVarInt(version.number());
            buf.writeString(host);
            buf.writeShort(25565);
            buf.writeVarInt(2);
        }));
    }

    private static void loginStart(EmbeddedChannel server, ProtocolVersion version) {
        server.writeInbound(frame(0x00, buf -> {
            buf.writeString("Tester");
            if (version.hasConfiguration()) {
                buf.writeUuid(UUID.randomUUID());
            } else if (version.isAtLeast(ProtocolVersion.V1_19_3)) {
                buf.writeBoolean(false);
            } else if (version.isAtLeast(ProtocolVersion.V1_19)) {
                buf.writeBoolean(false);
                if (version != ProtocolVersion.V1_19) {
                    buf.writeBoolean(false);
                }
            }
        }));
    }

    private static PacketByteBuf next(EmbeddedChannel server, List<ByteBuf> owned) {
        ByteBuf wire = server.readOutbound();
        assertNotNull(wire);
        owned.add(wire);
        PacketByteBuf buf = new PacketByteBuf(wire);
        buf.readVarInt();
        return buf;
    }

    private static String host(String token) {
        String properties = token == null ? "[" + TEXTURES + "]"
                : "[" + TEXTURES + ",{\"name\":\"bungeeguard-token\",\"value\":\"" + token + "\",\"signature\":\"\"}]";
        return "play.example.com\u0000203.0.113.5\u0000" + UUID_TEXT + "\u0000" + properties;
    }

    @Test
    void bungeeCordForwardsUuidAndSkin() {
        ProtocolVersion version = ProtocolVersion.V1_21_1;
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = channel(ForwardingMode.BUNGEECORD, "", ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, version, host(null));
        loginStart(server, version);

        PacketByteBuf success = next(server, owned);
        assertEquals(0x02, success.readVarInt());
        assertEquals(UUID_VALUE, success.readUuid());
        assertEquals("Tester", success.readString(16));
        assertEquals(1, success.readVarInt());
        assertEquals("textures", success.readString(64));
        assertEquals("abc", success.readString(64));
        assertTrue(success.readBoolean());
        assertEquals("sig", success.readString(64));
        assertEquals("203.0.113.5", ref[0].address());
        assertEquals(UUID_VALUE, ref[0].uuid());

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }

    @Test
    void bungeeCordWorksForLegacyAndModernClients() {
        for (ProtocolVersion version : ProtocolVersion.values()) {
            PlayerSession[] ref = new PlayerSession[1];
            EmbeddedChannel server = channel(ForwardingMode.BUNGEECORD, "", ref);
            List<ByteBuf> owned = new ArrayList<>();

            handshake(server, version, host(null));
            loginStart(server, version);

            PacketByteBuf success = next(server, owned);
            assertEquals(0x02, success.readVarInt(), version.versionName());
            if (version.isAtLeast(ProtocolVersion.V1_16)) {
                assertEquals(UUID_VALUE, success.readUuid(), version.versionName());
            } else {
                String text = success.readString(64);
                assertEquals(UUID_VALUE.toString().replace("-", ""), text.replace("-", ""), version.versionName());
            }
            assertEquals(UUID_VALUE, ref[0].uuid(), version.versionName());
            assertTrue(server.isActive(), version.versionName());

            owned.forEach(ByteBuf::release);
            server.finishAndReleaseAll();
        }
    }

    @Test
    void bungeeCordRejectsDirectConnections() {
        ProtocolVersion version = ProtocolVersion.V1_21_1;
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = channel(ForwardingMode.BUNGEECORD, "", ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, version, "localhost");

        PacketByteBuf disconnect = next(server, owned);
        assertEquals(0x00, disconnect.readVarInt());
        assertTrue(disconnect.readString(4096).contains("BungeeCord"));
        assertFalse(server.isActive());

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }

    @Test
    void bungeeGuardAcceptsAnyConfiguredTokenAndHidesIt() {
        ProtocolVersion version = ProtocolVersion.V1_21_1;
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = channel(ForwardingMode.BUNGEEGUARD, "alpha, beta", ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, version, host("beta"));
        loginStart(server, version);

        PacketByteBuf success = next(server, owned);
        assertEquals(0x02, success.readVarInt());
        assertEquals(UUID_VALUE, success.readUuid());
        assertEquals("Tester", success.readString(16));
        assertEquals(1, success.readVarInt());
        assertEquals("textures", success.readString(64));
        assertEquals("abc", success.readString(64));
        assertTrue(success.readBoolean());
        assertEquals("sig", success.readString(64));
        assertEquals(0, success.readableBytes() - (version.isAtLeast(ProtocolVersion.V1_21_3) ? 0 : 1));

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }

    @Test
    void bungeeGuardRejectsMissingAndWrongTokens() {
        ProtocolVersion version = ProtocolVersion.V1_21_1;
        for (String token : new String[]{null, "wrong", ""}) {
            PlayerSession[] ref = new PlayerSession[1];
            EmbeddedChannel server = channel(ForwardingMode.BUNGEEGUARD, "alpha", ref);
            List<ByteBuf> owned = new ArrayList<>();

            handshake(server, version, host(token));

            PacketByteBuf disconnect = next(server, owned);
            assertEquals(0x00, disconnect.readVarInt(), String.valueOf(token));
            assertTrue(disconnect.readString(4096).contains("Unauthorized"), String.valueOf(token));
            assertFalse(server.isActive(), String.valueOf(token));
            assertEquals(null, ref[0].username(), String.valueOf(token));

            owned.forEach(ByteBuf::release);
            server.finishAndReleaseAll();
        }
    }

    @Test
    void bungeeGuardWithoutConfiguredTokensRejectsEveryone() {
        ProtocolVersion version = ProtocolVersion.V1_21_1;
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = channel(ForwardingMode.BUNGEEGUARD, "", ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, version, host(""));

        PacketByteBuf disconnect = next(server, owned);
        assertEquals(0x00, disconnect.readVarInt());
        assertFalse(server.isActive());

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }
}
