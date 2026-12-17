package org.simplelimbo.world.cache;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.simplelimbo.network.codec.MinecraftEncoder;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.simplelimbo.protocol.state.ConnectionState;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.world.registry.CodecRegistry;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class PacketCache {
    private final PacketRegistry packets = new PacketRegistry();
    private final ProtocolVersion version = ProtocolVersion.V1_21_11;
    private final List<ByteBuf> configurationStart;
    private final List<ByteBuf> configurationRegistries;
    private final List<ByteBuf> join;

    public PacketCache(CodecRegistry codecRegistry) throws IOException {
        Map<String, List<String>> registries = codecRegistry.load(version);

        configurationStart = compile(ConnectionState.CONFIGURATION, List.of(
                new ClientboundPackets.Brand("SimpleLimbo"),
                new ClientboundPackets.FeatureFlags(),
                new ClientboundPackets.SelectKnownPacks()));

        List<Packet> configuration = new ArrayList<>();
        registries.forEach((name, keys) -> configuration.add(new ClientboundPackets.RegistryData(name, keys)));
        configuration.add(new ClientboundPackets.Tags(Map.of(
                "minecraft:block", List.of("minecraft:infiniburn_end"),
                "minecraft:timeline", List.of("minecraft:in_end"))));
        configuration.add(new ClientboundPackets.FinishConfiguration());
        configurationRegistries = compile(ConnectionState.CONFIGURATION, configuration);

        int dimensionType = registries.get("minecraft:dimension_type").indexOf("the_end");
        int biome = registries.get("minecraft:worldgen/biome").indexOf("the_end");
        List<Packet> play = new ArrayList<>();
        play.add(new ClientboundPackets.JoinGame(dimensionType));
        play.add(new ClientboundPackets.Abilities());
        play.add(new ClientboundPackets.Position(8, 100, 8));
        play.add(new ClientboundPackets.GameEvent(13, 0));
        play.add(new ClientboundPackets.CenterChunk(0, 0));
        play.add(new ClientboundPackets.ChunkBatchStart());
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                play.add(new ClientboundPackets.EmptyChunk(x, z, 16, biome));
            }
        }
        play.add(new ClientboundPackets.ChunkBatchFinished(9));
        join = compile(ConnectionState.PLAY, play);
    }

    public List<ByteBuf> configurationStart() {
        return configurationStart;
    }

    public List<ByteBuf> configurationRegistries() {
        return configurationRegistries;
    }

    public List<ByteBuf> join() {
        return join;
    }

    private List<ByteBuf> compile(ConnectionState state, List<? extends Packet> list) {
        return list.stream().map(packet -> {
            ByteBuf frame = Unpooled.buffer();
            MinecraftEncoder.encodePacket(packets, state, version, packet, frame);
            return Unpooled.unreleasableBuffer(frame.asReadOnly());
        }).toList();
    }
}
