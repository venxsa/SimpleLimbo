package org.simplelimbo.protocol.packet.clientbound;

import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.version.ProtocolVersion;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientboundPackets {
    private static final String DIMENSION = "minecraft:the_end";

    private ClientboundPackets() {
    }

    private static void writeText(PacketByteBuf buffer, ProtocolVersion version, String text) {
        if (version.isAtLeast(ProtocolVersion.V1_20_4)) {
            buffer.writeTextComponent(text);
        } else {
            buffer.writeString("{\"text\":" + quote(text) + "}");
        }
    }

    public static String quote(String text) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < 0x20) {
                result.append(String.format("\\u%04x", (int) c));
            } else {
                result.append(c);
            }
        }
        return result.append('"').toString();
    }

    public record StatusResponse(String json) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeString(json);
        }
    }

    public record Pong(long payload) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeLong(payload);
        }
    }

    public record LoginDisconnect(String reason) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeString("{\"text\":" + quote(reason) + "}");
        }
    }

    public record Property(String name, String value, String signature) {
    }

    public record LoginSuccess(UUID uuid, String username, List<Property> properties) implements Packet {
        public LoginSuccess(UUID uuid, String username) {
            this(uuid, username, List.of());
        }

        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            if (!version.isAtLeast(ProtocolVersion.V1_16)) {
                buffer.writeString(version == ProtocolVersion.V1_7 ? uuid.toString().replace("-", "") : uuid.toString());
                buffer.writeString(username);
                return;
            }
            buffer.writeUuid(uuid);
            buffer.writeString(username);
            if (!version.isAtLeast(ProtocolVersion.V1_19)) {
                return;
            }
            buffer.writeVarInt(properties.size());
            for (Property property : properties) {
                buffer.writeString(property.name());
                buffer.writeString(property.value());
                if (property.signature() != null) {
                    buffer.writeBoolean(true);
                    buffer.writeString(property.signature());
                } else {
                    buffer.writeBoolean(false);
                }
            }
            if (version.hasKnownPacks() && !version.isAtLeast(ProtocolVersion.V1_21_3)) {
                buffer.writeBoolean(true);
            }
        }
    }

    public record SetCompression(int threshold) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(threshold);
        }
    }

    public record LoginPluginRequest(int messageId, String channel, byte[] data) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(messageId);
            buffer.writeString(channel);
            buffer.writeBytes(data);
        }
    }

    public record Brand(String brand) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeString("minecraft:brand");
            buffer.writeString(brand);
        }
    }

    public record FeatureFlags() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(1);
            buffer.writeString("minecraft:vanilla");
        }
    }

    public record SelectKnownPacks() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            List<String> packVersions = version.packVersions();
            buffer.writeVarInt(packVersions.size());
            for (String packVersion : packVersions) {
                buffer.writeString("minecraft");
                buffer.writeString("core");
                buffer.writeString(packVersion);
            }
        }
    }

    public record RegistryData(String registry, List<String> keys) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeString(registry);
            buffer.writeVarInt(keys.size());
            for (String key : keys) {
                buffer.writeString("minecraft:" + key);
                buffer.writeBoolean(false);
            }
        }
    }

    public record ClassicJoinGame() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeInt(1);
            buffer.writeByte(2);
            if (version.isAtLeast(ProtocolVersion.V1_9_1)) {
                buffer.writeInt(1);
            } else {
                buffer.writeByte(1);
            }
            if (!version.isAtLeast(ProtocolVersion.V1_14)) {
                buffer.writeByte(0);
            }
            if (version.isAtLeast(ProtocolVersion.V1_15)) {
                buffer.writeLong(0);
            }
            buffer.writeByte(1);
            buffer.writeString("flat");
            if (version.isAtLeast(ProtocolVersion.V1_14)) {
                buffer.writeVarInt(2);
            }
            if (version.isAtLeast(ProtocolVersion.V1_8)) {
                buffer.writeBoolean(false);
            }
            if (version.isAtLeast(ProtocolVersion.V1_15)) {
                buffer.writeBoolean(true);
            }
        }
    }

    public record LegacyJoinGame(byte[] codec, byte[] dimension) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            boolean hardcoreFlag = version.isAtLeast(ProtocolVersion.V1_16_2);
            buffer.writeInt(1);
            if (hardcoreFlag) {
                buffer.writeBoolean(false);
            }
            buffer.writeByte(2);
            buffer.writeByte(255);
            buffer.writeVarInt(1);
            buffer.writeString(DIMENSION);
            buffer.writeBytes(codec);
            if (version.isAtLeast(ProtocolVersion.V1_16_2) && !version.isAtLeast(ProtocolVersion.V1_19)) {
                buffer.writeBytes(dimension);
            } else {
                buffer.writeString(DIMENSION);
            }
            buffer.writeString(DIMENSION);
            buffer.writeLong(0);
            if (hardcoreFlag) {
                buffer.writeVarInt(1);
            } else {
                buffer.writeByte(1);
            }
            buffer.writeVarInt(2);
            if (version.isAtLeast(ProtocolVersion.V1_18)) {
                buffer.writeVarInt(2);
            }
            buffer.writeBoolean(false);
            buffer.writeBoolean(true);
            buffer.writeBoolean(false);
            buffer.writeBoolean(true);
            if (version.isAtLeast(ProtocolVersion.V1_19)) {
                buffer.writeBoolean(false);
            }
            if (version.isAtLeast(ProtocolVersion.V1_20_1)) {
                buffer.writeVarInt(0);
            }
        }
    }

    public record LegacyRegistryData(byte[] codec) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeBytes(codec);
        }
    }

    public record Tags(Map<String, List<String>> emptyTags) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(emptyTags.size());
            emptyTags.forEach((registry, names) -> {
                buffer.writeString(registry);
                buffer.writeVarInt(names.size());
                for (String name : names) {
                    buffer.writeString(name);
                    buffer.writeVarInt(0);
                }
            });
        }
    }

    public record FinishConfiguration() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
        }
    }

    public record ConfigDisconnect(String reason) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            writeText(buffer, version, reason);
        }
    }

    public record JoinGame(int dimensionType) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeInt(1);
            buffer.writeBoolean(false);
            buffer.writeVarInt(1);
            buffer.writeString(DIMENSION);
            buffer.writeVarInt(1);
            buffer.writeVarInt(2);
            buffer.writeVarInt(2);
            buffer.writeBoolean(false);
            buffer.writeBoolean(true);
            buffer.writeBoolean(false);
            if (version.hasKnownPacks()) {
                buffer.writeVarInt(dimensionType);
            } else {
                buffer.writeString(DIMENSION);
            }
            buffer.writeString(DIMENSION);
            buffer.writeLong(0);
            buffer.writeByte(2);
            buffer.writeByte(255);
            buffer.writeBoolean(false);
            buffer.writeBoolean(true);
            buffer.writeBoolean(false);
            buffer.writeVarInt(0);
            if (version.isAtLeast(ProtocolVersion.V1_21_3)) {
                buffer.writeVarInt(63);
            }
            if (version.hasKnownPacks()) {
                buffer.writeBoolean(false);
            }
        }
    }

    public record Abilities() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeByte(0x07);
            buffer.writeFloat(0);
            buffer.writeFloat(0.1f);
        }
    }

    public record Position(double x, double y, double z) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            if (!version.isAtLeast(ProtocolVersion.V1_21_3)) {
                buffer.writeDouble(x);
                buffer.writeDouble(version.isAtLeast(ProtocolVersion.V1_8) ? y : y + 1.62);
                buffer.writeDouble(z);
                buffer.writeFloat(0);
                buffer.writeFloat(0);
                buffer.writeByte(0);
                if (version.isAtLeast(ProtocolVersion.V1_9)) {
                    buffer.writeVarInt(1);
                }
                if (version.isAtLeast(ProtocolVersion.V1_17) && !version.isAtLeast(ProtocolVersion.V1_19_4)) {
                    buffer.writeBoolean(false);
                }
                return;
            }
            buffer.writeVarInt(1);
            buffer.writeDouble(x);
            buffer.writeDouble(y);
            buffer.writeDouble(z);
            buffer.writeDouble(0);
            buffer.writeDouble(0);
            buffer.writeDouble(0);
            buffer.writeFloat(0);
            buffer.writeFloat(0);
            buffer.writeInt(0);
        }
    }

    public record GameEvent(int event, float value) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeByte(event);
            buffer.writeFloat(value);
        }
    }

    public record CenterChunk(int x, int z) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(x);
            buffer.writeVarInt(z);
        }
    }

    public record ChunkBatchStart() implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
        }
    }

    public record EmptyChunk(int x, int z, int sections, int biome) implements Packet {
        private void encodeClassic(PacketByteBuf buffer, ProtocolVersion version) {
            if (!version.isAtLeast(ProtocolVersion.V1_8)) {
                byte[] raw = new byte[256];
                java.util.Arrays.fill(raw, (byte) biome);
                java.util.zip.Deflater deflater = new java.util.zip.Deflater();
                deflater.setInput(raw);
                deflater.finish();
                byte[] out = new byte[512];
                int length = deflater.deflate(out);
                deflater.end();
                buffer.writeBoolean(true);
                buffer.writeShort(0);
                buffer.writeShort(0);
                buffer.writeInt(length);
                buffer.writeBytes(java.util.Arrays.copyOf(out, length));
                return;
            }
            boolean heightmaps = version.isAtLeast(ProtocolVersion.V1_14);
            if (!version.isAtLeast(ProtocolVersion.V1_17)) {
                buffer.writeBoolean(true);
            }
            if (version.isAtLeast(ProtocolVersion.V1_16) && !version.isAtLeast(ProtocolVersion.V1_16_2)) {
                buffer.writeBoolean(false);
            }
            if (version.isAtLeast(ProtocolVersion.V1_17)) {
                buffer.writeVarInt(0);
            } else if (version.isAtLeast(ProtocolVersion.V1_9)) {
                buffer.writeVarInt(0);
            } else {
                buffer.writeShort(0);
            }
            if (heightmaps) {
                buffer.writeByte(10);
                buffer.writeShort(0);
                buffer.writeByte(0);
            }
            if (version.isAtLeast(ProtocolVersion.V1_16_2)) {
                buffer.writeVarInt(1024);
                for (int i = 0; i < 1024; i++) {
                    buffer.writeVarInt(biome);
                }
            } else if (version.isAtLeast(ProtocolVersion.V1_15)) {
                for (int i = 0; i < 1024; i++) {
                    buffer.writeInt(biome);
                }
            }
            if (version.isAtLeast(ProtocolVersion.V1_15)) {
                buffer.writeVarInt(0);
            } else if (version.isAtLeast(ProtocolVersion.V1_14)) {
                buffer.writeVarInt(1024);
                for (int i = 0; i < 256; i++) {
                    buffer.writeInt(biome);
                }
            } else {
                buffer.writeVarInt(256);
                for (int i = 0; i < 256; i++) {
                    buffer.writeByte(biome);
                }
            }
            if (version.isAtLeast(ProtocolVersion.V1_9_4)) {
                buffer.writeVarInt(0);
            }
        }

        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            boolean sized = !version.isAtLeast(ProtocolVersion.V1_21_5);
            buffer.writeInt(x);
            buffer.writeInt(z);
            if (!version.isAtLeast(ProtocolVersion.V1_18)) {
                encodeClassic(buffer, version);
                return;
            }
            if (!version.hasConfiguration()) {
                buffer.writeByte(10);
                buffer.writeShort(0);
                buffer.writeByte(0);
            } else if (sized) {
                buffer.writeByte(10);
                buffer.writeByte(0);
            } else {
                buffer.writeVarInt(0);
            }
            int biomeBytes = PacketByteBuf.varIntSize(biome);
            int sectionBytes = 5 + biomeBytes + (sized ? 2 : 0);
            buffer.writeVarInt(sections * sectionBytes);
            for (int i = 0; i < sections; i++) {
                buffer.writeShort(0);
                buffer.writeByte(0);
                buffer.writeVarInt(0);
                if (sized) {
                    buffer.writeVarInt(0);
                }
                buffer.writeByte(0);
                buffer.writeVarInt(biome);
                if (sized) {
                    buffer.writeVarInt(0);
                }
            }
            buffer.writeVarInt(0);
            if (!version.isAtLeast(ProtocolVersion.V1_20_1)) {
                buffer.writeBoolean(true);
            }
            for (int i = 0; i < 6; i++) {
                buffer.writeVarInt(0);
            }
        }
    }

    public record ChunkBatchFinished(int size) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            buffer.writeVarInt(size);
        }
    }

    public record KeepAlive(long id) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            if (version.isAtLeast(ProtocolVersion.V1_12_2)) {
                buffer.writeLong(id);
            } else if (version.isAtLeast(ProtocolVersion.V1_8)) {
                buffer.writeVarInt((int) id);
            } else {
                buffer.writeInt((int) id);
            }
        }
    }

    public record SystemChat(String message) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            writeText(buffer, version, message);
            if (!version.isAtLeast(ProtocolVersion.V1_19)) {
                if (!version.isAtLeast(ProtocolVersion.V1_8)) {
                    return;
                }
                buffer.writeByte(1);
                if (version.isAtLeast(ProtocolVersion.V1_16)) {
                    buffer.writeUuid(new UUID(0, 0));
                }
            } else if (version == ProtocolVersion.V1_19) {
                buffer.writeVarInt(1);
            } else {
                buffer.writeBoolean(false);
            }
        }
    }

    public record PlayDisconnect(String reason) implements Packet {
        @Override
        public void encode(PacketByteBuf buffer, ProtocolVersion version) {
            writeText(buffer, version, reason);
        }
    }
}
