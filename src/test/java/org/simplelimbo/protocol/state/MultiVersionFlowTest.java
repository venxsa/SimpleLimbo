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
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.world.cache.PacketCache;
import org.simplelimbo.world.registry.CodecRegistry;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiVersionFlowTest {
    private static final LimboConfig CONFIG = new LimboConfig(
            "0.0.0.0",
            25565,
            10,
            "Test",
            "Welcome",
            false,
            -1,
            new ForwardingConfig(ForwardingMode.NONE, ""));

    private static PacketCache cache;

    @BeforeAll
    static void loadCache() throws Exception {
        cache = new PacketCache(new CodecRegistry());
    }

    private static EmbeddedChannel createServerChannel(PlayerSession[] sessionRef) {
        PacketRegistry registry = new PacketRegistry();
        LimboApplication app = new LimboApplication(Path.of("limbo.yml"));
        StateHandler stateHandler = new StateHandler(CONFIG, cache, app);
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

    private static void handshake(EmbeddedChannel server, int protocol, int nextState) {
        server.writeInbound(frame(0x00, buf -> {
            buf.writeVarInt(protocol);
            buf.writeString("localhost");
            buf.writeShort(25565);
            buf.writeVarInt(nextState);
        }));
    }

    private static PacketByteBuf nextPacket(EmbeddedChannel server, List<ByteBuf> owned) {
        ByteBuf wire = server.readOutbound();
        assertNotNull(wire);
        owned.add(wire);
        PacketByteBuf buf = new PacketByteBuf(wire);
        buf.readVarInt();
        return buf;
    }

    @Test
    void everyVersionHasRegistriesForTheEndDimensionAndBiome() throws Exception {
        CodecRegistry codecRegistry = new CodecRegistry();
        for (ProtocolVersion version : ProtocolVersion.values()) {
            assertEquals(version, ProtocolVersion.of(version.number()).orElseThrow());
            if (!version.isAtLeast(ProtocolVersion.V1_16_2)) {
                continue;
            }
            Map<String, List<String>> registries = codecRegistry.load(version);
            assertTrue(registries.get("minecraft:dimension_type").contains("the_end"), version.versionName());
            assertTrue(registries.get("minecraft:worldgen/biome").contains("the_end"), version.versionName());
            assertEquals(version.isAtLeast(ProtocolVersion.V1_19_4), registries.containsKey("minecraft:damage_type"), version.versionName());
            assertEquals(version.isAtLeast(ProtocolVersion.V1_19), registries.containsKey("minecraft:chat_type"), version.versionName());
        }
    }

    @Test
    void joinSequenceHasTheSameShapeForEveryVersion() {
        for (ProtocolVersion version : ProtocolVersion.values()) {
            int expectedJoinFrames = !version.hasConfiguration()
                    ? (version.isAtLeast(ProtocolVersion.V1_14) ? 13 : 12)
                    : version == ProtocolVersion.V1_20_2 ? 15 : 16;
            assertEquals(expectedJoinFrames, cache.join(version).size(), version.versionName());
            if (!version.hasConfiguration()) {
                assertTrue(cache.configurationStart(version).isEmpty(), version.versionName());
                assertTrue(cache.configurationRegistries(version).isEmpty(), version.versionName());
            } else if (version.hasKnownPacks()) {
                assertEquals(3, cache.configurationStart(version).size(), version.versionName());
                assertTrue(cache.configurationRegistries(version).size() >= 4, version.versionName());
            } else {
                assertEquals(5, cache.configurationStart(version).size(), version.versionName());
                assertTrue(cache.configurationRegistries(version).isEmpty(), version.versionName());
            }
        }
    }

    @Test
    void packetIdsDifferBetweenProtocolGenerations() {
        PacketRegistry registry = new PacketRegistry();
        ByteBuf first = Unpooled.buffer();
        ByteBuf second = Unpooled.buffer();
        ByteBuf third = Unpooled.buffer();
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_20_6,
                new ClientboundPackets.KeepAlive(1), first);
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_21_3,
                new ClientboundPackets.KeepAlive(1), second);
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_21_5,
                new ClientboundPackets.KeepAlive(1), third);
        assertEquals(0x26, (int) first.getUnsignedByte(0));
        assertEquals(0x27, (int) second.getUnsignedByte(0));
        assertEquals(0x26, (int) third.getUnsignedByte(0));
        first.release();
        second.release();
        third.release();
    }

    @Test
    void fullLoginFlowWorksForEveryVersionAndKnownPackAlias() {
        UUID uuid = UUID.nameUUIDFromBytes("OfflinePlayer:Tester".getBytes(StandardCharsets.UTF_8));
        for (ProtocolVersion version : ProtocolVersion.values()) {
            for (String packVersion : version.hasKnownPacks() ? version.packVersions() : List.of("none")) {
                String label = version.versionName() + "/" + packVersion;
                PlayerSession[] ref = new PlayerSession[1];
                EmbeddedChannel server = createServerChannel(ref);
                PlayerSession session = ref[0];
                List<ByteBuf> owned = new ArrayList<>();

                handshake(server, version.number(), 2);
                assertEquals(version, session.version(), label);
                server.writeInbound(frame(0x00, buf -> {
                    buf.writeString("Tester");
                    if (version.hasConfiguration()) {
                        buf.writeUuid(UUID.randomUUID());
                    } else if (!version.isAtLeast(ProtocolVersion.V1_19)) {
                        return;
                    } else if (version.isAtLeast(ProtocolVersion.V1_19_3)) {
                        buf.writeBoolean(false);
                    } else {
                        buf.writeBoolean(false);
                        if (version != ProtocolVersion.V1_19) {
                            buf.writeBoolean(false);
                        }
                    }
                }));

                PacketByteBuf success = nextPacket(server, owned);
                assertEquals(0x02, success.readVarInt(), label);
                if (version.isAtLeast(ProtocolVersion.V1_16)) {
                    assertEquals(uuid, success.readUuid(), label);
                } else {
                    assertEquals(version == ProtocolVersion.V1_7 ? uuid.toString().replace("-", "") : uuid.toString(), success.readString(64), label);
                }
                assertEquals("Tester", success.readString(16), label);
                if (version.isAtLeast(ProtocolVersion.V1_19)) {
                    assertEquals(0, success.readVarInt(), label);
                }
                assertEquals(version.hasKnownPacks() && !version.isAtLeast(ProtocolVersion.V1_21_3) ? 1 : 0, success.readableBytes(), label);

                if (!version.hasConfiguration()) {
                    assertEquals(ConnectionState.PLAY, session.state(), label);
                    server.advanceTimeBy(200, java.util.concurrent.TimeUnit.MILLISECONDS);
                    server.runScheduledPendingTasks();
                    server.runPendingTasks();
                    int frames = 0;
                    ByteBuf extra;
                    while ((extra = server.readOutbound()) != null) {
                        owned.add(extra);
                        frames++;
                    }
                    assertEquals(cache.join(version).size() + 1, frames, label);
                    owned.forEach(ByteBuf::release);
                    server.finishAndReleaseAll();
                    continue;
                }

                server.writeInbound(frame(0x03, buf -> {
                }));
                assertEquals(ConnectionState.CONFIGURATION, session.state(), label);

                PacketByteBuf brand = nextPacket(server, owned);
                assertEquals(version.hasKnownPacks() ? 0x01 : 0x00, brand.readVarInt(), label);
                assertEquals("minecraft:brand", brand.readString(64), label);
                nextPacket(server, owned);
                if (version.hasKnownPacks()) {
                    PacketByteBuf select = nextPacket(server, owned);
                    assertEquals(0x0E, select.readVarInt(), label);
                    assertEquals(version.packVersions().size(), select.readVarInt(), label);
                    assertEquals("minecraft", select.readString(64), label);
                    assertEquals("core", select.readString(64), label);
                    assertEquals(version.versionName(), select.readString(64), label);

                    server.writeInbound(frame(0x07, buf -> {
                        buf.writeVarInt(1);
                        buf.writeString("minecraft");
                        buf.writeString("core");
                        buf.writeString(packVersion);
                    }));
                    for (int i = 0; i < cache.configurationRegistries(version).size(); i++) {
                        nextPacket(server, owned);
                    }
                } else {
                    PacketByteBuf codec = nextPacket(server, owned);
                    assertEquals(0x05, codec.readVarInt(), label);
                    assertTrue(codec.readableBytes() > 30000, label);
                    nextPacket(server, owned);
                    PacketByteBuf finish = nextPacket(server, owned);
                    assertEquals(0x02, finish.readVarInt(), label);
                }
                assertTrue(server.isActive(), label);

                server.writeInbound(frame(version.hasKnownPacks() ? 0x03 : 0x02, buf -> {
                }));
                assertEquals(ConnectionState.PLAY, session.state(), label);

                owned.forEach(ByteBuf::release);
                server.finishAndReleaseAll();
            }
        }
    }

    @Test
    void keepAliveIsVarIntUntil1_12_1AndLongAfter() {
        PacketRegistry registry = new PacketRegistry();
        ByteBuf old = Unpooled.buffer();
        ByteBuf modern = Unpooled.buffer();
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_12_1,
                new ClientboundPackets.KeepAlive(5), old);
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_12_2,
                new ClientboundPackets.KeepAlive(5), modern);
        ByteBuf legacy = Unpooled.buffer();
        MinecraftEncoder.encodePacket(registry, ConnectionState.PLAY, ProtocolVersion.V1_7,
                new ClientboundPackets.KeepAlive(5), legacy);
        assertEquals(5, legacy.readableBytes());
        legacy.release();
        assertEquals(2, old.readableBytes());
        assertEquals(9, modern.readableBytes());
        old.release();
        modern.release();
    }

    @Test
    void velocityForwardingRejectsClientsWithoutLoginPlugins() {
        LimboConfig velocity = new LimboConfig("0.0.0.0", 25565, 10, "Test", "Welcome", false, -1,
                new ForwardingConfig(ForwardingMode.VELOCITY, "secret"));
        PacketRegistry registry = new PacketRegistry();
        LimboApplication app = new LimboApplication(Path.of("limbo.yml"));
        EmbeddedChannel channel = new EmbeddedChannel();
        PlayerSession session = new PlayerSession(channel, new StateHandler(velocity, cache, app));
        channel.pipeline()
                .addLast("frame-decoder", new VarIntFrameDecoder())
                .addLast("frame-encoder", new VarIntFrameEncoder())
                .addLast("decoder", new MinecraftDecoder(session, registry))
                .addLast("encoder", new MinecraftEncoder(session, registry))
                .addLast("session", session);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(channel, ProtocolVersion.V1_7.number(), 2);
        channel.writeInbound(frame(0x00, buf -> buf.writeString("Tester")));

        PacketByteBuf disconnect = nextPacket(channel, owned);
        assertEquals(0x00, disconnect.readVarInt());
        assertTrue(disconnect.readString(4096).contains("1.13"));
        assertFalse(channel.isActive());

        owned.forEach(ByteBuf::release);
        channel.finishAndReleaseAll();
    }

    @Test
    void statusResponseReportsTheClientVersion() {
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = createServerChannel(ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, ProtocolVersion.V1_21_1.number(), 1);
        server.writeInbound(frame(0x00, buf -> {
        }));

        PacketByteBuf response = nextPacket(server, owned);
        assertEquals(0x00, response.readVarInt());
        String json = response.readString(4096);
        assertTrue(json.contains("\"name\":\"1.21.1\""), json);
        assertTrue(json.contains("\"protocol\":767"), json);

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }

    @Test
    void unsupportedProtocolIsRejectedWithTheSupportedRange() {
        PlayerSession[] ref = new PlayerSession[1];
        EmbeddedChannel server = createServerChannel(ref);
        List<ByteBuf> owned = new ArrayList<>();

        handshake(server, 3, 2);

        PacketByteBuf disconnect = nextPacket(server, owned);
        assertEquals(0x00, disconnect.readVarInt());
        String json = disconnect.readString(4096);
        assertTrue(json.contains("1.7.2 - 1.21.11"), json);
        assertFalse(server.isActive());

        owned.forEach(ByteBuf::release);
        server.finishAndReleaseAll();
    }
}
