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
            in(HANDSHAKE, v, 0x00, ServerboundPackets.Handshake::decode);
            in(STATUS, v, 0x00, buffer -> new ServerboundPackets.StatusRequest());
            in(STATUS, v, 0x01, ServerboundPackets.Ping::decode);
            in(LOGIN, v, 0x00, ServerboundPackets.LoginStart::decode);
            in(LOGIN, v, 0x02, ServerboundPackets.LoginPluginResponse::decode);
            in(LOGIN, v, 0x03, buffer -> new ServerboundPackets.LoginAcknowledged());
            in(CONFIGURATION, v, 0x03, buffer -> new ServerboundPackets.FinishConfiguration());
            in(CONFIGURATION, v, 0x04, ServerboundPackets.KeepAlive::decode);
            in(CONFIGURATION, v, 0x07, ServerboundPackets.KnownPacks::decode);
            in(PLAY, v, play.serverboundKeepAlive(), ServerboundPackets.KeepAlive::decode);

            out(STATUS, v, 0x00, ClientboundPackets.StatusResponse.class);
            out(STATUS, v, 0x01, ClientboundPackets.Pong.class);
            out(LOGIN, v, 0x00, ClientboundPackets.LoginDisconnect.class);
            out(LOGIN, v, 0x02, ClientboundPackets.LoginSuccess.class);
            out(LOGIN, v, 0x03, ClientboundPackets.SetCompression.class);
            out(LOGIN, v, 0x04, ClientboundPackets.LoginPluginRequest.class);
            out(CONFIGURATION, v, 0x01, ClientboundPackets.Brand.class);
            out(CONFIGURATION, v, 0x02, ClientboundPackets.ConfigDisconnect.class);
            out(CONFIGURATION, v, 0x03, ClientboundPackets.FinishConfiguration.class);
            out(CONFIGURATION, v, 0x07, ClientboundPackets.RegistryData.class);
            out(CONFIGURATION, v, 0x0C, ClientboundPackets.FeatureFlags.class);
            out(CONFIGURATION, v, 0x0D, ClientboundPackets.Tags.class);
            out(CONFIGURATION, v, 0x0E, ClientboundPackets.SelectKnownPacks.class);
            out(PLAY, v, play.chunkBatchFinished(), ClientboundPackets.ChunkBatchFinished.class);
            out(PLAY, v, play.chunkBatchStart(), ClientboundPackets.ChunkBatchStart.class);
            out(PLAY, v, play.disconnect(), ClientboundPackets.PlayDisconnect.class);
            out(PLAY, v, play.gameEvent(), ClientboundPackets.GameEvent.class);
            out(PLAY, v, play.keepAlive(), ClientboundPackets.KeepAlive.class);
            out(PLAY, v, play.chunk(), ClientboundPackets.EmptyChunk.class);
            out(PLAY, v, play.joinGame(), ClientboundPackets.JoinGame.class);
            out(PLAY, v, play.abilities(), ClientboundPackets.Abilities.class);
            out(PLAY, v, play.position(), ClientboundPackets.Position.class);
            out(PLAY, v, play.centerChunk(), ClientboundPackets.CenterChunk.class);
            out(PLAY, v, play.systemChat(), ClientboundPackets.SystemChat.class);
        }
    }

    private static PlayIds playIds(ProtocolVersion version) {
        return switch (version) {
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
