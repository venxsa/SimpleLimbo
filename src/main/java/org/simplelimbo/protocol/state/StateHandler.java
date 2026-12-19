package org.simplelimbo.protocol.state;

import org.simplelimbo.bootstrap.LimboApplication;
import org.simplelimbo.config.ForwardingMode;
import org.simplelimbo.config.LimboConfig;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.forwarding.BungeeForwarding;
import org.simplelimbo.protocol.forwarding.VelocityForwarding;
import org.simplelimbo.protocol.packet.Packet;
import org.simplelimbo.protocol.packet.clientbound.ClientboundPackets;
import org.simplelimbo.protocol.packet.serverbound.ServerboundPackets;
import org.simplelimbo.protocol.version.ProtocolVersion;
import org.simplelimbo.world.cache.PacketCache;
import org.tinylog.Logger;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public final class StateHandler {
    private final LimboConfig config;
    private final PacketCache cache;
    private final LimboApplication server;

    public StateHandler(LimboConfig config, PacketCache cache, LimboApplication server) {
        this.config = config;
        this.cache = cache;
        this.server = server;
    }

    public void handle(PlayerSession session, Packet packet) {
        switch (packet) {
            case ServerboundPackets.Handshake handshake -> handshake(session, handshake);
            case ServerboundPackets.StatusRequest ignored -> session.send(new ClientboundPackets.StatusResponse(statusJson(session.version())));
            case ServerboundPackets.Ping ping -> session.send(new ClientboundPackets.Pong(ping.payload()));
            case ServerboundPackets.LoginStart login -> login(session, login);
            case ServerboundPackets.LoginPluginResponse response -> loginPluginResponse(session, response);
            case ServerboundPackets.LoginAcknowledged ignored -> configure(session);
            case ServerboundPackets.KnownPacks packs -> registries(session, packs);
            case ServerboundPackets.FinishConfiguration ignored -> play(session);
            case ServerboundPackets.KeepAlive keepAlive -> session.keepAliveReceived(keepAlive.id());
            default -> {
            }
        }
    }

    public void disconnected(PlayerSession session) {
        server.removePlayer(session);
    }

    private void handshake(PlayerSession session, ServerboundPackets.Handshake handshake) {
        Optional<ProtocolVersion> version = ProtocolVersion.of(handshake.protocol());
        version.ifPresent(session::version);

        if (handshake.nextState() == 1) {
            session.state(ConnectionState.STATUS);
            return;
        }

        session.state(ConnectionState.LOGIN);
        if (version.isEmpty()) {
            session.disconnect("Please use Minecraft " + ProtocolVersion.oldest().versionName() + " - " + ProtocolVersion.latest().versionName());
            return;
        }
        ForwardingMode mode = config.forwarding().mode();
        if (mode == ForwardingMode.BUNGEECORD || mode == ForwardingMode.BUNGEEGUARD) {
            Optional<BungeeForwarding.PlayerInfo> info = BungeeForwarding.decode(handshake.host());
            if (info.isEmpty()) {
                Logger.warn("[security] Rejected unauthorized connection ({})", "Missing BungeeCord forwarding data");
                session.disconnect("If you wish to use IP forwarding, please enable it in your BungeeCord config as well!");
                return;
            }
            if (mode == ForwardingMode.BUNGEEGUARD
                    && !BungeeForwarding.tokenAccepted(info.get().properties(), BungeeForwarding.parseTokens(config.forwarding().secret()))) {
                Logger.warn("[security] Rejected unauthorized connection ({})", "Invalid BungeeGuard token");
                session.disconnect("Unauthorized connection. Please connect through the proxy.");
                return;
            }
            session.bungeeInfo(info.get());
        }
    }

    private void login(PlayerSession session, ServerboundPackets.LoginStart login) {
        if (!session.channel().isActive() || session.loginStarted()) {
            return;
        }
        if (server.players().size() >= config.maxPlayers()) {
            session.disconnect("Limbo is full");
            return;
        }
        if (config.forwarding().mode() == ForwardingMode.VELOCITY && !session.version().isAtLeast(ProtocolVersion.V1_13)) {
            session.markLoginStarted();
            session.disconnect("Velocity modern forwarding requires Minecraft 1.13 or newer.");
            return;
        }
        session.markLoginStarted();
        if (session.bungeeInfo() != null) {
            BungeeForwarding.PlayerInfo info = session.bungeeInfo();
            completeLogin(session, login.username(), info.uuid(), info.address(), BungeeForwarding.withoutToken(info.properties()));
            return;
        }
        if (config.forwarding().mode() == ForwardingMode.BUNGEECORD || config.forwarding().mode() == ForwardingMode.BUNGEEGUARD) {
            session.disconnect("Missing forwarding data.");
            return;
        }
        if (config.forwarding().mode() == ForwardingMode.VELOCITY) {
            int messageId = ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
            session.pendingForwardingId(messageId);
            session.send(new ClientboundPackets.LoginPluginRequest(
                    messageId,
                    VelocityForwarding.CHANNEL,
                    new byte[]{VelocityForwarding.REQUEST_VERSION}));
            return;
        }
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + login.username()).getBytes(StandardCharsets.UTF_8));
        String address = session.channel().remoteAddress() instanceof InetSocketAddress inet
                ? inet.getAddress().getHostAddress()
                : "";
        completeLogin(session, login.username(), uuid, address, List.of());
    }

    private void loginPluginResponse(PlayerSession session, ServerboundPackets.LoginPluginResponse response) {
        if (!session.channel().isActive() || config.forwarding().mode() != ForwardingMode.VELOCITY) {
            return;
        }
        Integer expectedId = session.pendingForwardingId();
        session.pendingForwardingId(null);
        if (expectedId == null || !response.successful() || response.messageId() != expectedId) {
            Logger.warn("[security] Rejected unauthorized connection ({})", "Velocity forwarding required");
            session.disconnect("This server requires you to connect with Velocity.");
            return;
        }
        Optional<VelocityForwarding.PlayerInfo> forwarded = VelocityForwarding.verifyAndDecode(
                response.data(),
                config.forwarding().secret());
        if (forwarded.isEmpty()) {
            Logger.warn("[security] Rejected unauthorized connection ({})", "Invalid Velocity forwarding signature");
            session.disconnect("Invalid forwarding signature.");
            return;
        }
        if (server.players().size() >= config.maxPlayers()) {
            session.disconnect("Limbo is full");
            return;
        }
        VelocityForwarding.PlayerInfo info = forwarded.get();
        completeLogin(session, info.username(), info.uuid(), info.address(), info.properties());
    }

    private void completeLogin(
            PlayerSession session,
            String username,
            UUID uuid,
            String address,
            List<ClientboundPackets.Property> properties) {
        session.profile(username, uuid, address, properties);
        if (session.version().isAtLeast(ProtocolVersion.V1_8)) {
            session.enableCompression(config.compressionThreshold());
        }
        session.send(new ClientboundPackets.LoginSuccess(uuid, username, properties));
        if (!session.version().hasConfiguration()) {
            play(session);
        }
    }

    private void configure(PlayerSession session) {
        if (session.username() == null) {
            Logger.warn("[security] Rejected unauthorized connection ({})", "Invalid login state");
            session.channel().close();
            return;
        }
        session.state(ConnectionState.CONFIGURATION);
        cache.configurationStart(session.version()).forEach(frame -> session.channel().write(frame.retainedDuplicate()));
        session.channel().flush();
    }

    private void registries(PlayerSession session, ServerboundPackets.KnownPacks packs) {
        boolean hasCore = packs.packs().stream().anyMatch(pack -> pack.startsWith("minecraft:core:"));
        if (!hasCore) {
            session.disconnect("The vanilla core data pack is required");
            return;
        }
        cache.configurationRegistries(session.version()).forEach(frame -> session.channel().write(frame.retainedDuplicate()));
        session.channel().flush();
    }

    private void play(PlayerSession session) {
        session.state(ConnectionState.PLAY);
        session.channel().eventLoop().schedule(() -> {
            if (!session.channel().isActive()) {
                return;
            }
            cache.join(session.version()).forEach(frame -> session.channel().write(frame.retainedDuplicate()));
            session.channel().flush();
            session.startKeepAlive();
            server.addPlayer(session);
            session.sendMessage(config.welcomeMessage());
        }, 50, TimeUnit.MILLISECONDS);
    }

    private String statusJson(ProtocolVersion version) {
        ProtocolVersion displayVersion = version != null ? version : ProtocolVersion.latest();
        return "{\"version\":{\"name\":\"" + displayVersion.versionName() + "\",\"protocol\":" + displayVersion.number()
                + "},\"players\":{\"max\":" + config.maxPlayers() + ",\"online\":" + server.players().size()
                + "},\"description\":{\"text\":" + ClientboundPackets.quote(config.motd()) + "}}";
    }
}
