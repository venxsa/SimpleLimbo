package org.simplelimbo.network.session;

import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.ReadTimeoutException;
import org.simplelimbo.api.player.LimboPlayer;
import org.simplelimbo.network.codec.PacketCompressor;
import org.simplelimbo.network.codec.PacketDecompressor;
import org.simplelimbo.protocol.forwarding.BungeeForwarding;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.simplelimbo.protocol.state.ConnectionState;
import org.simplelimbo.protocol.state.StateHandler;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.tinylog.Logger;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class PlayerSession extends SimpleChannelInboundHandler<Packet> implements LimboPlayer {
    private final Channel channel;
    private final StateHandler stateHandler;
    private volatile ConnectionState state = ConnectionState.HANDSHAKE;
    private ProtocolVersion version = ProtocolVersion.V1_21_11;
    private String username;
    private UUID uuid;
    private String address;
    private List<ClientboundPackets.Property> properties = List.of();
    private boolean loginStarted;
    private Integer pendingForwardingId;
    private BungeeForwarding.PlayerInfo bungeeInfo;
    private volatile long joinedAtNanos;
    private volatile String disconnectReason;
    private ScheduledFuture<?> keepAliveTask;
    private long pendingKeepAlive;

    public PlayerSession(Channel channel, StateHandler stateHandler) {
        this.channel = channel;
        this.stateHandler = stateHandler;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, Packet packet) {
        stateHandler.handle(this, packet);
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) {
        if (keepAliveTask != null) {
            keepAliveTask.cancel(false);
        }
        stateHandler.disconnected(this);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        if (cause instanceof ReadTimeoutException) {
            if (disconnectReason == null) {
                disconnectReason = "Timed out";
            }
            context.close();
            return;
        }
        if (cause instanceof IOException) {
            if (disconnectReason == null) {
                disconnectReason = "Disconnected";
            }
            context.close();
            return;
        }
        String reason = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
        if (disconnectReason == null) {
            disconnectReason = reason;
        }
        Logger.warn("[security] Rejected unauthorized connection ({})", reason);
        context.close();
    }

    public void send(Packet packet) {
        channel.writeAndFlush(packet);
    }

    public Channel channel() {
        return channel;
    }

    public ConnectionState state() {
        return state;
    }

    public void state(ConnectionState state) {
        this.state = state;
    }

    public ProtocolVersion version() {
        return version;
    }

    public void version(ProtocolVersion version) {
        this.version = version;
    }

    public void profile(String username, UUID uuid) {
        profile(username, uuid, address, List.of());
    }

    public void profile(String username, UUID uuid, String address, List<ClientboundPackets.Property> properties) {
        this.username = username;
        this.uuid = uuid;
        this.address = address;
        this.properties = properties;
    }

    public String address() {
        return address;
    }

    public List<ClientboundPackets.Property> properties() {
        return properties;
    }

    public boolean loginStarted() {
        return loginStarted;
    }

    public void markLoginStarted() {
        this.loginStarted = true;
    }

    public BungeeForwarding.PlayerInfo bungeeInfo() {
        return bungeeInfo;
    }

    public void bungeeInfo(BungeeForwarding.PlayerInfo bungeeInfo) {
        this.bungeeInfo = bungeeInfo;
    }

    public Integer pendingForwardingId() {
        return pendingForwardingId;
    }

    public void pendingForwardingId(Integer pendingForwardingId) {
        this.pendingForwardingId = pendingForwardingId;
    }

    public void markJoined() {
        this.joinedAtNanos = System.nanoTime();
    }

    public long joinedAtNanos() {
        return joinedAtNanos;
    }

    public String disconnectReason() {
        return disconnectReason != null ? disconnectReason : "Disconnected";
    }

    public void enableCompression(int threshold) {
        if (threshold < 0 || channel.pipeline().get("compressor") != null) {
            return;
        }
        send(new ClientboundPackets.SetCompression(threshold));
        channel.pipeline()
                .addAfter("frame-decoder", "decompressor", new PacketDecompressor())
                .addAfter("frame-encoder", "compressor", new PacketCompressor(threshold));
    }

    public void startKeepAlive() {
        keepAliveTask = channel.eventLoop().scheduleAtFixedRate(() -> {
            if (pendingKeepAlive != 0) {
                disconnect("Timed out");
                return;
            }
            pendingKeepAlive = System.currentTimeMillis();
            send(new ClientboundPackets.KeepAlive(pendingKeepAlive));
        }, 15, 15, TimeUnit.SECONDS);
    }

    public void keepAliveReceived(long id) {
        boolean matches = version.isAtLeast(ProtocolVersion.V1_12_2) ? id == pendingKeepAlive : (int) id == (int) pendingKeepAlive;
        if (matches) {
            pendingKeepAlive = 0;
        }
    }

    @Override
    public String username() {
        return username;
    }

    @Override
    public UUID uuid() {
        return uuid;
    }

    @Override
    public void sendMessage(String message) {
        channel.eventLoop().execute(() -> {
            if (state == ConnectionState.PLAY) {
                send(new ClientboundPackets.SystemChat(message));
            }
        });
    }

    @Override
    public void disconnect(String reason) {
        if (this.disconnectReason == null) {
            this.disconnectReason = reason;
        }
        Runnable task = () -> {
            Packet packet = switch (state) {
                case LOGIN -> new ClientboundPackets.LoginDisconnect(reason);
                case CONFIGURATION -> new ClientboundPackets.ConfigDisconnect(reason);
                case PLAY -> new ClientboundPackets.PlayDisconnect(reason);
                case HANDSHAKE, STATUS -> null;
            };
            if (packet == null) {
                channel.close();
            } else {
                channel.writeAndFlush(packet).addListener(ChannelFutureListener.CLOSE);
            }
        };
        if (channel.eventLoop().inEventLoop()) {
            task.run();
        } else {
            channel.eventLoop().execute(task);
        }
    }
}
