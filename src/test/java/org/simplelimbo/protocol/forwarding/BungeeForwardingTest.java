package org.simplelimbo.protocol.forwarding;

import org.junit.jupiter.api.Test;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BungeeForwardingTest {
    private static final String UUID_TEXT = "00112233445566778899aabbccddeeff";

    @Test
    void decodesAddressUuidAndProperties() {
        String host = "play.example.com\u0000203.0.113.5\u0000" + UUID_TEXT
                + "\u0000[{\"name\":\"textures\",\"value\":\"a+b/c==\",\"signature\":\"sig\\u003d\"},{\"name\":\"x\",\"value\":\"y\"}]";
        BungeeForwarding.PlayerInfo info = BungeeForwarding.decode(host).orElseThrow();

        assertEquals(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"), info.uuid());
        assertEquals("203.0.113.5", info.address());
        assertEquals(2, info.properties().size());
        assertEquals(new ClientboundPackets.Property("textures", "a+b/c==", "sig="), info.properties().get(0));
        assertNull(info.properties().get(1).signature());
    }

    @Test
    void ignoresForgeMarkerAndAcceptsDashedUuid() {
        String host = "play.example.com\u0000203.0.113.5\u000000112233-4455-6677-8899-aabbccddeeff\u0000[]\u0000FML\u0000";
        BungeeForwarding.PlayerInfo info = BungeeForwarding.decode(host).orElseThrow();
        assertEquals(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"), info.uuid());
        assertTrue(info.properties().isEmpty());
    }

    @Test
    void rejectsMalformedHosts() {
        assertEquals(Optional.empty(), BungeeForwarding.decode("play.example.com"));
        assertEquals(Optional.empty(), BungeeForwarding.decode("h\u0000127.0.0.1"));
        assertEquals(Optional.empty(), BungeeForwarding.decode("h\u0000127.0.0.1\u0000not-a-uuid\u0000[]"));
        assertEquals(Optional.empty(), BungeeForwarding.decode("h\u0000127.0.0.1\u0000" + UUID_TEXT + "\u0000{not json"));
        assertEquals(Optional.empty(), BungeeForwarding.decode("h\u0000127.0.0.1\u0000" + UUID_TEXT + "\u0000[{\"name\":1}]"));
        assertEquals(Optional.empty(), BungeeForwarding.decode("h\u0000127.0.0.1\u0000" + UUID_TEXT + "\u0000\"text\""));
    }

    @Test
    void validatesTokensAndStripsThemFromProperties() {
        List<ClientboundPackets.Property> properties = List.of(
                new ClientboundPackets.Property("textures", "v", null),
                new ClientboundPackets.Property(BungeeForwarding.TOKEN_PROPERTY, "second", ""));
        List<String> tokens = BungeeForwarding.parseTokens(" first , second ,,");

        assertEquals(List.of("first", "second"), tokens);
        assertTrue(BungeeForwarding.tokenAccepted(properties, tokens));
        assertFalse(BungeeForwarding.tokenAccepted(properties, List.of("other")));
        assertFalse(BungeeForwarding.tokenAccepted(properties, List.of()));
        assertFalse(BungeeForwarding.tokenAccepted(List.of(properties.get(0)), tokens));
        assertEquals(List.of(properties.get(0)), BungeeForwarding.withoutToken(properties));
    }
}
