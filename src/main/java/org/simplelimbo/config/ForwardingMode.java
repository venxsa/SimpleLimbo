package org.simplelimbo.config;

import java.util.Locale;

public enum ForwardingMode {
    NONE,
    VELOCITY,
    BUNGEECORD,
    BUNGEEGUARD;

    public static ForwardingMode fromString(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "none" -> NONE;
            case "velocity" -> VELOCITY;
            case "bungeecord", "bungee" -> BUNGEECORD;
            case "bungeeguard" -> BUNGEEGUARD;
            default -> throw new IllegalArgumentException("Unsupported forwarding mode: " + value);
        };
    }
}
