package org.simplelimbo.api;

import org.simplelimbo.api.event.PlayerJoinLimboEvent;
import org.simplelimbo.api.player.LimboPlayer;

import java.util.Collection;
import java.util.function.Consumer;

public interface LimboServer {
    void start() throws Exception;

    void stop();

    Collection<LimboPlayer> players();

    void onJoin(Consumer<PlayerJoinLimboEvent> listener);
}
