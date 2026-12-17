package org.simplelimbo.protocol.forwarding;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.simplelimbo.protocol.io.PacketByteBuf;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class VelocityForwarding {
    public static final String CHANNEL = "velocity:player_info";
    public static final byte REQUEST_VERSION = 0x01;
    private static final int SIGNATURE_LENGTH = 32;
    private static final int MAX_PROPERTIES = 128;

    private VelocityForwarding() {
    }

    public record PlayerInfo(
            int version,
            String address,
            UUID uuid,
            String username,
            List<ClientboundPackets.Property> properties) {
    }

    public static Optional<PlayerInfo> verifyAndDecode(byte[] data, String secret) {
        if (data == null || data.length < SIGNATURE_LENGTH || secret == null || secret.isEmpty()) {
            return Optional.empty();
        }
        byte[] signature = Arrays.copyOfRange(data, 0, SIGNATURE_LENGTH);
        byte[] payload = Arrays.copyOfRange(data, SIGNATURE_LENGTH, data.length);
        if (!verifySignature(payload, signature, secret)) {
            return Optional.empty();
        }
        ByteBuf raw = Unpooled.wrappedBuffer(payload);
        try {
            PacketByteBuf buffer = new PacketByteBuf(raw);
            int version = buffer.readVarInt();
            if (version < 1 || version > 4) {
                return Optional.empty();
            }
            String address = buffer.readString(Short.MAX_VALUE);
            UUID uuid = buffer.readUuid();
            String username = buffer.readString(16);
            int propertyCount = buffer.readVarInt();
            if (propertyCount < 0 || propertyCount > MAX_PROPERTIES) {
                return Optional.empty();
            }
            List<ClientboundPackets.Property> properties = new ArrayList<>(propertyCount);
            for (int i = 0; i < propertyCount; i++) {
                String name = buffer.readString(Short.MAX_VALUE);
                String value = buffer.readString(Short.MAX_VALUE);
                String propSignature = buffer.readBoolean() ? buffer.readString(Short.MAX_VALUE) : null;
                properties.add(new ClientboundPackets.Property(name, value, propSignature));
            }
            return Optional.of(new PlayerInfo(version, address, uuid, username, List.copyOf(properties)));
        } catch (RuntimeException e) {
            return Optional.empty();
        } finally {
            raw.release();
        }
    }

    private static boolean verifySignature(byte[] payload, byte[] signature, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(payload);
            return MessageDigest.isEqual(signature, expected);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}
