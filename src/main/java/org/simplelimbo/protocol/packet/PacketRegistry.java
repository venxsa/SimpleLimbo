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

    private final Map<Incoming, Function<PacketByteBuf, Packet>> decoders = new HashMap<>();
    private final Map<Outgoing, Integer> ids = new HashMap<>();

    public PacketRegistry() {
        for (ProtocolVersion v : ProtocolVersion.values()) {
            in(HANDSHAKE, v, 0x00, ServerboundPackets.Handshake::decode);
            in(STATUS, v, 0x00, buffer -> new ServerboundPackets.StatusRequest());
            in(STATUS, v, 0x01, ServerboundPackets.Ping::decode);
            in(LOGIN, v, 0x00, ServerboundPackets.LoginStart::decode);
            in(LOGIN, v, 0x02, ServerboundPackets.LoginPluginResponse::decode);
            in(LOGIN, v, 0x03, buffer -> new ServerboundPackets.LoginAcknowledged());
            in(CONFIGURATION, v, 0x03, buffer -> new ServerboundPackets.FinishConfiguration());
            in(CONFIGURATION, v, 0x04, ServerboundPackets.KeepAlive::decode);
            in(CONFIGURATION, v, 0x07, ServerboundPackets.KnownPacks::decode);
            in(PLAY, v, 0x1B, ServerboundPackets.KeepAlive::decode);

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
            out(PLAY, v, 0x0B, ClientboundPackets.ChunkBatchFinished.class);
            out(PLAY, v, 0x0C, ClientboundPackets.ChunkBatchStart.class);
            out(PLAY, v, 0x20, ClientboundPackets.PlayDisconnect.class);
            out(PLAY, v, 0x26, ClientboundPackets.GameEvent.class);
            out(PLAY, v, 0x2B, ClientboundPackets.KeepAlive.class);
            out(PLAY, v, 0x2C, ClientboundPackets.EmptyChunk.class);
            out(PLAY, v, 0x30, ClientboundPackets.JoinGame.class);
            out(PLAY, v, 0x3E, ClientboundPackets.Abilities.class);
            out(PLAY, v, 0x46, ClientboundPackets.Position.class);
            out(PLAY, v, 0x5C, ClientboundPackets.CenterChunk.class);
            out(PLAY, v, 0x77, ClientboundPackets.SystemChat.class);
        }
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
