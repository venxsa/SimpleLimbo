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
            boolean hasRegistryLists = version.isAtLeast(ProtocolVersion.V1_16_2);
            Map<String, List<String>> registries = hasRegistryLists ? codecRegistry.load(version) : Map.of();

            boolean embeddedCodec = version.isAtLeast(ProtocolVersion.V1_16) && !version.hasKnownPacks();
            byte[] legacyCodec = embeddedCodec ? codecRegistry.loadLegacyCodec(version) : new byte[0];
            boolean embeddedDimension = version.isAtLeast(ProtocolVersion.V1_16_2) && !version.isAtLeast(ProtocolVersion.V1_19);
            byte[] dimensionNbt = embeddedDimension ? codecRegistry.loadDimension(version) : new byte[0];

            List<Packet> start = new ArrayList<>();
            start.add(new ClientboundPackets.Brand("SimpleLimbo"));
            start.add(new ClientboundPackets.FeatureFlags());

            List<Packet> configuration = new ArrayList<>();
            if (!version.hasConfiguration()) {
                start.clear();
            } else if (version.hasKnownPacks()) {
                start.add(new ClientboundPackets.SelectKnownPacks());
                registries.forEach((name, keys) -> configuration.add(new ClientboundPackets.RegistryData(name, keys)));
            } else {
                start.add(new ClientboundPackets.LegacyRegistryData(legacyCodec));
            }

            Map<String, List<String>> tags = new HashMap<>();
            tags.put("minecraft:block", List.of("minecraft:infiniburn_end"));
            if (version.hasKnownPacks() && !version.isAtLeast(ProtocolVersion.V1_21_5)) {
                tags.put("minecraft:worldgen/biome", List.of("minecraft:is_badlands", "minecraft:is_jungle", "minecraft:is_savanna"));
            }
            if (version.isAtLeast(ProtocolVersion.V1_21_11)) {
                tags.put("minecraft:timeline", List.of("minecraft:in_end"));
            }
            List<Packet> tail = version.hasKnownPacks() ? configuration : start;
            if (version.hasConfiguration()) {
                tail.add(new ClientboundPackets.Tags(tags));
                tail.add(new ClientboundPackets.FinishConfiguration());
            }
            configurationStart.put(version, compile(version, ConnectionState.CONFIGURATION, start));
            configurationRegistries.put(version, compile(version, ConnectionState.CONFIGURATION, version.hasKnownPacks() ? configuration : List.of()));

            int dimensionType = hasRegistryLists ? registries.get("minecraft:dimension_type").indexOf("the_end") : 1;
            int biome = hasRegistryLists ? registries.get("minecraft:worldgen/biome").indexOf("the_end") : 9;
            List<Packet> play = new ArrayList<>();
            if (version.hasConfiguration()) {
                play.add(new ClientboundPackets.JoinGame(dimensionType));
            } else if (embeddedCodec) {
                play.add(new ClientboundPackets.LegacyJoinGame(legacyCodec, dimensionNbt));
            } else {
                play.add(new ClientboundPackets.ClassicJoinGame());
            }
            play.add(new ClientboundPackets.Abilities());
            play.add(new ClientboundPackets.Position(8, 100, 8));
            if (version.isAtLeast(ProtocolVersion.V1_20_4)) {
                play.add(new ClientboundPackets.GameEvent(13, 0));
            }
            if (version.isAtLeast(ProtocolVersion.V1_14)) {
                play.add(new ClientboundPackets.CenterChunk(0, 0));
            }
            if (version.hasConfiguration()) {
                play.add(new ClientboundPackets.ChunkBatchStart());
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    play.add(new ClientboundPackets.EmptyChunk(x, z, 16, biome));
                }
            }
            if (version.hasConfiguration()) {
                play.add(new ClientboundPackets.ChunkBatchFinished(9));
            }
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
