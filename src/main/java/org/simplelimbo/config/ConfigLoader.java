package org.simplelimbo.config;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class ConfigLoader {
    private ConfigLoader() {
    }

    public static LimboConfig load(Path path) throws IOException {
        if (Files.notExists(path)) {
            try (InputStream defaults = ConfigLoader.class.getResourceAsStream("/limbo.yml")) {
                if (defaults == null) {
                    throw new IOException("Default limbo.yml is missing");
                }
                Files.copy(defaults, path);
            }
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            Map<String, Object> values = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            if (values == null) {
                values = Map.of();
            }
            return new LimboConfig(
                    String.valueOf(values.getOrDefault("host", "0.0.0.0")),
                    ((Number) values.getOrDefault("port", 25565)).intValue(),
                    ((Number) values.getOrDefault("max-players", 500)).intValue(),
                    String.valueOf(values.getOrDefault("motd", "SimpleLimbo")),
                    String.valueOf(values.getOrDefault("welcome-message", "You are in limbo.")),
                    loadBoolean(values.get("log-player-ips")),
                    ((Number) values.getOrDefault("compression-threshold", 256)).intValue(),
                    loadForwarding(values.get("forwarding")));
        }
    }

    private static boolean loadBoolean(Object value) {
        if (value instanceof Boolean flag) {
            return flag;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private static ForwardingConfig loadForwarding(Object section) {
        if (!(section instanceof Map<?, ?> map)) {
            return new ForwardingConfig(ForwardingMode.NONE, "");
        }
        Object rawMode = map.get("mode");
        ForwardingMode mode = rawMode == null ? ForwardingMode.NONE : ForwardingMode.fromString(String.valueOf(rawMode));
        Object rawSecret = map.get("secret");
        String secret = rawSecret == null ? "" : String.valueOf(rawSecret);
        return new ForwardingConfig(mode, secret);
    }
}
