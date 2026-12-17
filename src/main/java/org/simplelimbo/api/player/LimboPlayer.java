package org.simplelimbo.api.player;

import java.util.UUID;

public interface LimboPlayer {
    String username();

    UUID uuid();

    void sendMessage(String message);

    void disconnect(String reason);
}
