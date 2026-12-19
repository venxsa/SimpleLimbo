package org.simplelimbo.world.registry;

import org.simplelimbo.protocol.version.ProtocolVersion;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CodecRegistry {
    public byte[] loadLegacyCodec(ProtocolVersion version) throws IOException {
        return loadResource("/registries/" + version.versionName() + ".nbt");
    }

    public byte[] loadDimension(ProtocolVersion version) throws IOException {
        return loadResource("/registries/" + version.versionName() + ".dimension.nbt");
    }

    private byte[] loadResource(String path) throws IOException {
        try (InputStream stream = CodecRegistry.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing resource " + path);
            }
            return stream.readAllBytes();
        }
    }

    public Map<String, List<String>> load(ProtocolVersion version) throws IOException {
        String path = "/registries/" + version.versionName() + ".properties";
        try (InputStream stream = CodecRegistry.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing resource " + path);
            }
            Map<String, List<String>> registries = new LinkedHashMap<>();
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            reader.lines().filter(line -> !line.isBlank()).forEach(line -> {
                String[] parts = line.split("=", 2);
                registries.put(parts[0].replace("\\:", ":"), List.of(parts[1].split(" ")));
            });
            return registries;
        }
    }
}
