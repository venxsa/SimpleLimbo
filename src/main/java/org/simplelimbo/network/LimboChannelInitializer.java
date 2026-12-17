package org.simplelimbo.network;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.timeout.ReadTimeoutHandler;
import org.simplelimbo.network.codec.MinecraftDecoder;
import org.simplelimbo.network.codec.MinecraftEncoder;
import org.simplelimbo.network.codec.VarIntFrameDecoder;
import org.simplelimbo.network.codec.VarIntFrameEncoder;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.state.StateHandler;

public final class LimboChannelInitializer extends ChannelInitializer<SocketChannel> {
    private final PacketRegistry registry;
    private final StateHandler stateHandler;

    public LimboChannelInitializer(PacketRegistry registry, StateHandler stateHandler) {
        this.registry = registry;
        this.stateHandler = stateHandler;
    }

    @Override
    protected void initChannel(SocketChannel channel) {
        PlayerSession session = new PlayerSession(channel, stateHandler);
        channel.pipeline()
                .addLast("timeout", new ReadTimeoutHandler(30))
                .addLast("frame-decoder", new VarIntFrameDecoder())
                .addLast("frame-encoder", new VarIntFrameEncoder())
                .addLast("decoder", new MinecraftDecoder(session, registry))
                .addLast("encoder", new MinecraftEncoder(session, registry))
                .addLast("session", session);
    }
}
