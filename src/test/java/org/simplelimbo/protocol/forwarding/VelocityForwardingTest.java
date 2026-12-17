package org.simplelimbo.protocol.forwarding;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.simplelimbo.protocol.io.PacketByteBuf;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VelocityForwardingTest {
    static byte[] buildPayload(String secret, int version, String ip, UUID uuid, String username, boolean signedProp) throws Exception {
        ByteBuf body = Unpooled.buffer();
        try {
            PacketByteBuf buf = new PacketByteBuf(body);
            buf.writeVarInt(version);
            buf.writeString(ip);
            buf.writeUuid(uuid);
            buf.writeString(username);
            buf.writeVarInt(signedProp ? 2 : 1);
            buf.writeString("textures");
            buf.writeString("base64-value");
            buf.writeBoolean(signedProp);
            if (signedProp) {
                buf.writeString("prop-sig");
                buf.writeString("role");
                buf.writeString("vip");
                buf.writeBoolean(false);
            }
            byte[] payload = new byte[body.readableBytes()];
            body.readBytes(payload);

            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hmac = mac.doFinal(payload);

            byte[] full = new byte[hmac.length + payload.length];
            System.arraycopy(hmac, 0, full, 0, hmac.length);
            System.arraycopy(payload, 0, full, hmac.length, payload.length);
            return full;
        } finally {
            body.release();
        }
    }

    @Test
    void verifiesAndParsesValidVelocityPayload() throws Exception {
        UUID uuid = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        byte[] data = buildPayload("my-secret", 4, "203.0.113.42", uuid, "Notch", true);

        Optional<VelocityForwarding.PlayerInfo> result = VelocityForwarding.verifyAndDecode(data, "my-secret");
        assertTrue(result.isPresent());
        VelocityForwarding.PlayerInfo info = result.get();
        assertEquals(4, info.version());
        assertEquals("203.0.113.42", info.address());
        assertEquals(uuid, info.uuid());
        assertEquals("Notch", info.username());
        assertEquals(2, info.properties().size());
        assertEquals("textures", info.properties().get(0).name());
        assertEquals("prop-sig", info.properties().get(0).signature());
        assertNull(info.properties().get(1).signature());
    }

    @Test
    void rejectsTamperedSignature() throws Exception {
        UUID uuid = UUID.randomUUID();
        byte[] data = buildPayload("my-secret", 1, "127.0.0.1", uuid, "Steve", false);
        data[0] ^= 0xFF;

        assertTrue(VelocityForwarding.verifyAndDecode(data, "my-secret").isEmpty());
    }

    @Test
    void rejectsWrongSecretOrEmptySecret() throws Exception {
        UUID uuid = UUID.randomUUID();
        byte[] data = buildPayload("my-secret", 1, "127.0.0.1", uuid, "Alex", false);

        assertTrue(VelocityForwarding.verifyAndDecode(data, "other-secret").isEmpty());
        assertTrue(VelocityForwarding.verifyAndDecode(data, "").isEmpty());
    }
}
