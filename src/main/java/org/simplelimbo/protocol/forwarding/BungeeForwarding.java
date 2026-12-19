package org.simplelimbo.protocol.forwarding;

import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class BungeeForwarding {
    public static final String TOKEN_PROPERTY = "bungeeguard-token";

    private BungeeForwarding() {
    }

    public record PlayerInfo(UUID uuid, String address, List<ClientboundPackets.Property> properties) {
    }

    public static Optional<PlayerInfo> decode(String host) {
        String[] parts = host.split("\\x00");
        if (parts.length < 3) {
            return Optional.empty();
        }
        UUID uuid;
        try {
            uuid = parseUuid(parts[2]);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
        List<ClientboundPackets.Property> properties;
        try {
            properties = parts.length > 3 ? parseProperties(parts[3]) : List.of();
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
        return Optional.of(new PlayerInfo(uuid, parts[1], properties));
    }

    public static boolean tokenAccepted(List<ClientboundPackets.Property> properties, List<String> tokens) {
        boolean accepted = false;
        for (ClientboundPackets.Property property : properties) {
            if (!TOKEN_PROPERTY.equals(property.name())) {
                continue;
            }
            byte[] given = property.value().getBytes(StandardCharsets.UTF_8);
            for (String token : tokens) {
                if (MessageDigest.isEqual(given, token.getBytes(StandardCharsets.UTF_8))) {
                    accepted = true;
                }
            }
        }
        return accepted;
    }

    public static List<ClientboundPackets.Property> withoutToken(List<ClientboundPackets.Property> properties) {
        List<ClientboundPackets.Property> result = new ArrayList<>();
        for (ClientboundPackets.Property property : properties) {
            if (!TOKEN_PROPERTY.equals(property.name())) {
                result.add(property);
            }
        }
        return result;
    }

    public static List<String> parseTokens(String secret) {
        List<String> tokens = new ArrayList<>();
        for (String token : secret.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }

    private static UUID parseUuid(String value) {
        if (value.length() == 32) {
            return new UUID(Long.parseUnsignedLong(value.substring(0, 16), 16), Long.parseUnsignedLong(value.substring(16), 16));
        }
        return UUID.fromString(value);
    }

    private static List<ClientboundPackets.Property> parseProperties(String json) {
        Object parsed = new Yaml(new SafeConstructor(new LoaderOptions())).load(json);
        if (!(parsed instanceof List<?> list)) {
            throw new IllegalArgumentException("Properties must be an array");
        }
        List<ClientboundPackets.Property> result = new ArrayList<>();
        for (Object element : list) {
            if (!(element instanceof Map<?, ?> map) || !(map.get("name") instanceof String name) || !(map.get("value") instanceof String value)) {
                throw new IllegalArgumentException("Invalid property");
            }
            Object signature = map.get("signature");
            String sig = signature instanceof String text && !text.isEmpty() ? text : null;
            result.add(new ClientboundPackets.Property(name, value, sig));
        }
        return result;
    }
}
