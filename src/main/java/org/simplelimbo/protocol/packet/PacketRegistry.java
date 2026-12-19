package org.simplelimbo.protocol.packet;

import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.simplelimbo.protocol.packet.serverbound.ServerboundPackets;
import org.simplelimbo.protocol.state.ConnectionState;
import org.simplelimbo.protocol.version.ProtocolVersion;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.simplelimbo.protocol.state.ConnectionState.CONFIGURATION;
import static org.simplelimbo.protocol.state.ConnectionState.HANDSHAKE;
import static org.simplelimbo.protocol.state.ConnectionState.LOGIN;
import static org.simplelimbo.protocol.state.ConnectionState.PLAY;
import static org.simplelimbo.protocol.state.ConnectionState.STATUS;

public final class PacketRegistry {
    private record Incoming(ConnectionState state, ProtocolVersion version, int id) {
    }

    private record Outgoing(ConnectionState state, ProtocolVersion version, Class<? extends Packet> type) {
    }

    private record PlayIds(
            int chunkBatchFinished,
            int chunkBatchStart,
            int disconnect,
            int gameEvent,
            int keepAlive,
            int chunk,
            int joinGame,
            int abilities,
            int position,
            int centerChunk,
            int systemChat,
            int serverboundKeepAlive) {
    }

    private record ConfigIds(int brand, int disconnect, int finish, int registry, int featureFlags, int tags, int serverboundFinish, int serverboundKeepAlive) {
    }

    private static final ConfigIds CONFIG_1_20_2 = new ConfigIds(0x00, 0x01, 0x02, 0x05, 0x07, 0x08, 0x02, 0x03);
    private static final ConfigIds CONFIG_1_20_4 = new ConfigIds(0x00, 0x01, 0x02, 0x05, 0x08, 0x09, 0x02, 0x03);
    private static final ConfigIds CONFIG_1_20_6 = new ConfigIds(0x01, 0x02, 0x03, 0x07, 0x0C, 0x0D, 0x03, 0x04);
    private static final PlayIds PLAY_1_7 = new PlayIds(-1, -1, 0x40, 0x2B, 0x00, 0x21, 0x01, 0x39, 0x08, -1, 0x02, 0x00);
    private static final PlayIds PLAY_1_8 = new PlayIds(-1, -1, 0x40, 0x2B, 0x00, 0x21, 0x01, 0x39, 0x08, -1, 0x02, 0x00);
    private static final PlayIds PLAY_1_9 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x1F, 0x20, 0x23, 0x2B, 0x2E, -1, 0x0F, 0x0B);
    private static final PlayIds PLAY_1_12 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x1F, 0x20, 0x23, 0x2B, 0x2E, -1, 0x0F, 0x0C);
    private static final PlayIds PLAY_1_12_1 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x1F, 0x20, 0x23, 0x2C, 0x2F, -1, 0x0F, 0x0B);
    private static final PlayIds PLAY_1_13 = new PlayIds(-1, -1, 0x1B, 0x20, 0x21, 0x22, 0x25, 0x2E, 0x32, -1, 0x0E, 0x0E);
    private static final PlayIds PLAY_1_14 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x20, 0x21, 0x25, 0x31, 0x35, 0x40, 0x0E, 0x0F);
    private static final PlayIds PLAY_1_15 = new PlayIds(-1, -1, 0x1B, 0x1F, 0x21, 0x22, 0x26, 0x32, 0x36, 0x41, 0x0F, 0x0F);
    private static final PlayIds PLAY_1_16 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x20, 0x21, 0x25, 0x31, 0x35, 0x40, 0x0E, 0x10);
    private static final PlayIds PLAY_1_16_2 = new PlayIds(-1, -1, 0x19, 0x1D, 0x1F, 0x20, 0x24, 0x30, 0x34, 0x40, 0x0E, 0x10);
    private static final PlayIds PLAY_1_17 = new PlayIds(-1, -1, 0x1A, 0x1E, 0x21, 0x22, 0x26, 0x32, 0x38, 0x49, 0x0F, 0x0F);
    private static final PlayIds PLAY_1_19 = new PlayIds(-1, -1, 0x17, 0x1B, 0x1E, 0x1F, 0x23, 0x2F, 0x36, 0x48, 0x5F, 0x11);
    private static final PlayIds PLAY_1_19_2 = new PlayIds(-1, -1, 0x19, 0x1D, 0x20, 0x21, 0x25, 0x31, 0x39, 0x4B, 0x62, 0x12);
    private static final PlayIds PLAY_1_19_3 = new PlayIds(-1, -1, 0x17, 0x1C, 0x1F, 0x20, 0x24, 0x30, 0x38, 0x4A, 0x60, 0x11);
    private static final PlayIds PLAY_1_19_4 = new PlayIds(-1, -1, 0x1A, 0x1F, 0x23, 0x24, 0x28, 0x34, 0x3C, 0x4E, 0x64, 0x12);
    private static final PlayIds PLAY_1_20_2 = new PlayIds(0x0C, 0x0D, 0x1B, 0x20, 0x24, 0x25, 0x29, 0x36, 0x3E, 0x50, 0x67, 0x14);
    private static final PlayIds PLAY_1_20_4 = new PlayIds(0x0C, 0x0D, 0x1B, 0x20, 0x24, 0x25, 0x29, 0x36, 0x3E, 0x52, 0x69, 0x15);
    private static final PlayIds PLAY_1_20_6 = new PlayIds(0x0C, 0x0D, 0x1D, 0x22, 0x26, 0x27, 0x2B, 0x38, 0x40, 0x54, 0x6C, 0x18);
    private static final PlayIds PLAY_1_21_3 = new PlayIds(0x0C, 0x0D, 0x1D, 0x23, 0x27, 0x28, 0x2C, 0x3A, 0x42, 0x58, 0x73, 0x1A);
    private static final PlayIds PLAY_1_21_5 = new PlayIds(0x0B, 0x0C, 0x1C, 0x22, 0x26, 0x27, 0x2B, 0x39, 0x41, 0x57, 0x72, 0x1A);
    private static final PlayIds PLAY_1_21_6 = new PlayIds(0x0B, 0x0C, 0x1C, 0x22, 0x26, 0x27, 0x2B, 0x39, 0x41, 0x57, 0x72, 0x1B);
    private static final PlayIds PLAY_1_21_10 = new PlayIds(0x0B, 0x0C, 0x20, 0x26, 0x2B, 0x2C, 0x30, 0x3E, 0x46, 0x5C, 0x77, 0x1B);

    private final Map<Incoming, Function<PacketByteBuf, Packet>> decoders = new HashMap<>();
    private final Map<Outgoing, Integer> ids = new HashMap<>();

    public PacketRegistry() {
        for (ProtocolVersion v : ProtocolVersion.values()) {
            PlayIds play = playIds(v);
            ConfigIds config = configIds(v);
            in(HANDSHAKE, v, 0x00, ServerboundPackets.Handshake::decode);
            in(STATUS, v, 0x00, buffer -> new ServerboundPackets.StatusRequest());
            in(STATUS, v, 0x01, ServerboundPackets.Ping::decode);
            in(LOGIN, v, 0x00, buffer -> ServerboundPackets.LoginStart.decode(buffer, v));
            if (v.isAtLeast(ProtocolVersion.V1_13)) {
                in(LOGIN, v, 0x02, ServerboundPackets.LoginPluginResponse::decode);
            }
            if (v.hasConfiguration()) {
                in(LOGIN, v, 0x03, buffer -> new ServerboundPackets.LoginAcknowledged());
                in(CONFIGURATION, v, config.serverboundFinish(), buffer -> new ServerboundPackets.FinishConfiguration());
                in(CONFIGURATION, v, config.serverboundKeepAlive(), buffer -> ServerboundPackets.KeepAlive.decode(buffer, v));
                if (v.hasKnownPacks()) {
                    in(CONFIGURATION, v, 0x07, ServerboundPackets.KnownPacks::decode);
                }
            }
            in(PLAY, v, play.serverboundKeepAlive(), buffer -> ServerboundPackets.KeepAlive.decode(buffer, v));

            out(STATUS, v, 0x00, ClientboundPackets.StatusResponse.class);
            out(STATUS, v, 0x01, ClientboundPackets.Pong.class);
            out(LOGIN, v, 0x00, ClientboundPackets.LoginDisconnect.class);
            out(LOGIN, v, 0x02, ClientboundPackets.LoginSuccess.class);
            out(LOGIN, v, 0x03, ClientboundPackets.SetCompression.class);
            if (v.isAtLeast(ProtocolVersion.V1_13)) {
                out(LOGIN, v, 0x04, ClientboundPackets.LoginPluginRequest.class);
            }
            if (v.hasConfiguration()) {
                out(CONFIGURATION, v, config.brand(), ClientboundPackets.Brand.class);
                out(CONFIGURATION, v, config.disconnect(), ClientboundPackets.ConfigDisconnect.class);
                out(CONFIGURATION, v, config.finish(), ClientboundPackets.FinishConfiguration.class);
                out(CONFIGURATION, v, config.registry(), v.hasKnownPacks() ? ClientboundPackets.RegistryData.class : ClientboundPackets.LegacyRegistryData.class);
                out(CONFIGURATION, v, config.featureFlags(), ClientboundPackets.FeatureFlags.class);
                out(CONFIGURATION, v, config.tags(), ClientboundPackets.Tags.class);
                if (v.hasKnownPacks()) {
                    out(CONFIGURATION, v, 0x0E, ClientboundPackets.SelectKnownPacks.class);
                }
                out(PLAY, v, play.chunkBatchFinished(), ClientboundPackets.ChunkBatchFinished.class);
                out(PLAY, v, play.chunkBatchStart(), ClientboundPackets.ChunkBatchStart.class);
            }
            out(PLAY, v, play.disconnect(), ClientboundPackets.PlayDisconnect.class);
            out(PLAY, v, play.gameEvent(), ClientboundPackets.GameEvent.class);
            out(PLAY, v, play.keepAlive(), ClientboundPackets.KeepAlive.class);
            out(PLAY, v, play.chunk(), ClientboundPackets.EmptyChunk.class);
            out(PLAY, v, play.joinGame(), joinClass(v));
            out(PLAY, v, play.abilities(), ClientboundPackets.Abilities.class);
            out(PLAY, v, play.position(), ClientboundPackets.Position.class);
            if (v.isAtLeast(ProtocolVersion.V1_14)) {
                out(PLAY, v, play.centerChunk(), ClientboundPackets.CenterChunk.class);
            }
            out(PLAY, v, play.systemChat(), ClientboundPackets.SystemChat.class);
        }
    }

    private static ConfigIds configIds(ProtocolVersion version) {
        return switch (version) {
            case V1_20_2 -> CONFIG_1_20_2;
            case V1_20_4 -> CONFIG_1_20_4;
            default -> CONFIG_1_20_6;
        };
    }

    private static Class<? extends Packet> joinClass(ProtocolVersion version) {
        if (version.hasConfiguration()) {
            return ClientboundPackets.JoinGame.class;
        }
        return version.isAtLeast(ProtocolVersion.V1_16) ? ClientboundPackets.LegacyJoinGame.class : ClientboundPackets.ClassicJoinGame.class;
    }

    private static PlayIds playIds(ProtocolVersion version) {
        return switch (version) {
            case V1_7, V1_7_6 -> PLAY_1_7;
            case V1_8 -> PLAY_1_8;
            case V1_9, V1_9_1, V1_9_2, V1_9_4, V1_10, V1_11, V1_11_2 -> PLAY_1_9;
            case V1_12 -> PLAY_1_12;
            case V1_12_1, V1_12_2 -> PLAY_1_12_1;
            case V1_13, V1_13_1, V1_13_2 -> PLAY_1_13;
            case V1_14, V1_14_1, V1_14_2, V1_14_3, V1_14_4 -> PLAY_1_14;
            case V1_15, V1_15_1, V1_15_2 -> PLAY_1_15;
            case V1_16, V1_16_1 -> PLAY_1_16;
            case V1_16_2, V1_16_3, V1_16_5 -> PLAY_1_16_2;
            case V1_17, V1_17_1, V1_18, V1_18_2 -> PLAY_1_17;
            case V1_19 -> PLAY_1_19;
            case V1_19_2 -> PLAY_1_19_2;
            case V1_19_3 -> PLAY_1_19_3;
            case V1_19_4, V1_20_1 -> PLAY_1_19_4;
            case V1_20_2 -> PLAY_1_20_2;
            case V1_20_4 -> PLAY_1_20_4;
            case V1_20_6, V1_21_1 -> PLAY_1_20_6;
            case V1_21_3, V1_21_4 -> PLAY_1_21_3;
            case V1_21_5 -> PLAY_1_21_5;
            case V1_21_6, V1_21_7 -> PLAY_1_21_6;
            case V1_21_10, V1_21_11 -> PLAY_1_21_10;
        };
    }

    public Optional<Function<PacketByteBuf, Packet>> decoder(ConnectionState state, ProtocolVersion version, int id) {
        return Optional.ofNullable(decoders.get(new Incoming(state, version, id)));
    }

    public int id(ConnectionState state, ProtocolVersion version, Class<? extends Packet> type) {
        Integer id = ids.get(new Outgoing(state, version, type));
        if (id == null) {
            throw new IllegalStateException(type.getSimpleName() + " is not registered in " + state);
        }
        return id;
    }

    private void in(ConnectionState state, ProtocolVersion version, int id, Function<PacketByteBuf, Packet> decoder) {
        decoders.put(new Incoming(state, version, id), decoder);
    }

    private void out(ConnectionState state, ProtocolVersion version, int id, Class<? extends Packet> type) {
        ids.put(new Outgoing(state, version, type), id);
    }
}
