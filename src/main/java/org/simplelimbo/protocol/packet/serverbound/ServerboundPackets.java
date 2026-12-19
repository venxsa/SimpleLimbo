package org.simplelimbo.protocol.packet.serverbound;

import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.version.ProtocolVersion;

import java.util.HashSet;
import java.util.Set;

public final class ServerboundPackets {
    private ServerboundPackets() {
    }

    public record Handshake(int protocol, String host, int port, int nextState) implements Packet {
        public static Handshake decode(PacketByteBuf buffer) {
            return new Handshake(buffer.readVarInt(), buffer.readString(32767), buffer.readUnsignedShort(), buffer.readVarInt());
        }
    }

    public record StatusRequest() implements Packet {
    }

    public record Ping(long payload) implements Packet {
        public static Ping decode(PacketByteBuf buffer) {
            return new Ping(buffer.readLong());
        }
    }

    public record LoginStart(String username) implements Packet {
        public static LoginStart decode(PacketByteBuf buffer, ProtocolVersion version) {
            String username = buffer.readString(16);
            if (version.hasConfiguration()) {
                buffer.readUuid();
            }
            return new LoginStart(username);
        }
    }

    public record LoginPluginResponse(int messageId, boolean successful, byte[] data) implements Packet {
        public static LoginPluginResponse decode(PacketByteBuf buffer) {
            int messageId = buffer.readVarInt();
            boolean successful = buffer.readBoolean();
            byte[] data = successful ? buffer.readRemainingBytes() : new byte[0];
            return new LoginPluginResponse(messageId, successful, data);
        }
    }

    public record LoginAcknowledged() implements Packet {
    }

    public record KnownPacks(Set<String> packs) implements Packet {
        public static KnownPacks decode(PacketByteBuf buffer) {
            int count = buffer.readVarInt();
            if (count < 0 || count > 64) {
                throw new IllegalArgumentException("Too many known packs: " + count);
            }
            Set<String> packs = new HashSet<>();
            for (int i = 0; i < count; i++) {
                packs.add(buffer.readString(256) + ":" + buffer.readString(256) + ":" + buffer.readString(64));
            }
            return new KnownPacks(packs);
        }
    }

    public record FinishConfiguration() implements Packet {
    }

    public record KeepAlive(long id) implements Packet {
        public static KeepAlive decode(PacketByteBuf buffer, ProtocolVersion version) {
            return new KeepAlive(version.isAtLeast(ProtocolVersion.V1_12_2) ? buffer.readLong() : version.isAtLeast(ProtocolVersion.V1_8) ? buffer.readVarInt() : buffer.readInt());
        }
    }
}
