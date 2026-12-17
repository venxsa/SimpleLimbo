package org.simplelimbo.config;

public record LimboConfig(
        String host,
        int port,
        int maxPlayers,
        String motd,
        String welcomeMessage,
        boolean logPlayerIps,
        int compressionThreshold,
        ForwardingConfig forwarding) {
}
