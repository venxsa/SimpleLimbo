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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PacketCache {
    private final PacketRegistry packets = new PacketRegistry();
    private final Map<ProtocolVersion, List<ByteBuf>> configurationStart = new HashMap<>();
    private final Map<ProtocolVersion, List<ByteBuf>> configurationRegistries = new HashMap<>();
    private final Map<ProtocolVersion, List<ByteBuf>> join = new HashMap<>();

    public PacketCache(CodecRegistry codecRegistry) throws IOException {
        for (ProtocolVersion version : ProtocolVersion.values()) {
            Map<String, List<String>> registries = codecRegistry.load(version);

            configurationStart.put(version, compile(version, ConnectionState.CONFIGURATION, List.of(
                    new ClientboundPackets.Brand("SimpleLimbo"),
                    new ClientboundPackets.FeatureFlags(),
                    new ClientboundPackets.SelectKnownPacks())));

            List<Packet> configuration = new ArrayList<>();
            registries.forEach((name, keys) -> configuration.add(new ClientboundPackets.RegistryData(name, keys)));

            Map<String, List<String>> tags = new HashMap<>();
            tags.put("minecraft:block", List.of("minecraft:infiniburn_end"));
            if (!version.isAtLeast(ProtocolVersion.V1_21_5)) {
                tags.put("minecraft:worldgen/biome", List.of("minecraft:is_badlands", "minecraft:is_jungle", "minecraft:is_savanna"));
            }
            if (version.isAtLeast(ProtocolVersion.V1_21_11)) {
                tags.put("minecraft:timeline", List.of("minecraft:in_end"));
            }
            configuration.add(new ClientboundPackets.Tags(tags));
            configuration.add(new ClientboundPackets.FinishConfiguration());
            configurationRegistries.put(version, compile(version, ConnectionState.CONFIGURATION, configuration));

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
            join.put(version, compile(version, ConnectionState.PLAY, play));
        }
    }

    public List<ByteBuf> configurationStart(ProtocolVersion version) {
        return configurationStart.get(version);
    }

    public List<ByteBuf> configurationRegistries(ProtocolVersion version) {
        return configurationRegistries.get(version);
    }

    public List<ByteBuf> join(ProtocolVersion version) {
        return join.get(version);
    }

    private List<ByteBuf> compile(ProtocolVersion version, ConnectionState state, List<? extends Packet> list) {
        return list.stream().map(packet -> {
            ByteBuf frame = Unpooled.buffer();
            MinecraftEncoder.encodePacket(packets, state, version, packet, frame);
            return Unpooled.unreleasableBuffer(frame.asReadOnly());
        }).toList();
    }
}
