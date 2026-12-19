package org.simplelimbo.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigLoaderTest {
    @TempDir
    Path tempDir;

    @Test
    void loadsDefaultConfigWhenMissing() throws IOException {
        Path path = tempDir.resolve("limbo.yml");
        LimboConfig config = ConfigLoader.load(path);

        assertFalse(config.logPlayerIps());
        assertEquals(256, config.compressionThreshold());
        assertEquals(ForwardingMode.NONE, config.forwarding().mode());
        assertEquals("", config.forwarding().secret());
    }

    @Test
    void loadsVelocityForwardingAndDisabledCompression() throws IOException {
        Path path = tempDir.resolve("custom.yml");
        Files.writeString(path, """
                host: "127.0.0.1"
                port: 25577
                max-players: 100
                motd: "Proxy Limbo"
                welcome-message: "Hi"
                log-player-ips: true
                compression-threshold: -1
                forwarding:
                  mode: "velocity"
                  secret: "super-secret-key"
                """);

        LimboConfig config = ConfigLoader.load(path);

        assertEquals("127.0.0.1", config.host());
        assertEquals(25577, config.port());
        assertTrue(config.logPlayerIps());
        assertEquals(-1, config.compressionThreshold());
        assertEquals(ForwardingMode.VELOCITY, config.forwarding().mode());
        assertEquals("super-secret-key", config.forwarding().secret());
    }

    @Test
    void rejectsUnknownForwardingMode() throws IOException {
        Path path = tempDir.resolve("bad.yml");
        Files.writeString(path, """
                forwarding:
                  mode: "legacy-magic"
                  secret: "abc"
                """);

        assertThrows(IllegalArgumentException.class, () -> ConfigLoader.load(path));
    }

    @Test
    void loadsBungeeForwardingModes() throws IOException {
        Path cord = tempDir.resolve("cord.yml");
        Files.writeString(cord, "forwarding:\n  mode: \"bungeecord\"\n");
        assertEquals(ForwardingMode.BUNGEECORD, ConfigLoader.load(cord).forwarding().mode());

        Path guard = tempDir.resolve("guard.yml");
        Files.writeString(guard, "forwarding:\n  mode: \"BungeeGuard\"\n  secret: \"token-a,token-b\"\n");
        LimboConfig config = ConfigLoader.load(guard);
        assertEquals(ForwardingMode.BUNGEEGUARD, config.forwarding().mode());
        assertEquals("token-a,token-b", config.forwarding().secret());
    }
}
