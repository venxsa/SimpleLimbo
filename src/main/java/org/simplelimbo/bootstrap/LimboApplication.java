package org.simplelimbo.bootstrap;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import org.simplelimbo.api.LimboServer;
import org.simplelimbo.api.event.PlayerJoinLimboEvent;
import org.simplelimbo.api.player.LimboPlayer;
import org.simplelimbo.config.ConfigLoader;
import org.simplelimbo.config.LimboConfig;
import org.simplelimbo.network.LimboChannelInitializer;
import org.simplelimbo.network.NettyTransport;
import org.simplelimbo.network.session.PlayerSession;
import org.simplelimbo.protocol.packet.PacketRegistry;
import org.simplelimbo.protocol.state.StateHandler;
import org.simplelimbo.world.cache.PacketCache;
import org.simplelimbo.world.registry.CodecRegistry;
import org.tinylog.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class LimboApplication implements LimboServer {
    private final Path configPath;
    private final Set<LimboPlayer> players = ConcurrentHashMap.newKeySet();
    private final List<Consumer<PlayerJoinLimboEvent>> joinListeners = new CopyOnWriteArrayList<>();
    private LimboConfig config;
    private EventLoopGroup boss;
    private EventLoopGroup workers;
    private Channel channel;
    private volatile boolean running;

    public LimboApplication(Path configPath) {
        this.configPath = configPath;
    }

    @Override
    public void start() throws IOException, InterruptedException {
        long startTime = System.nanoTime();
        printBanner();
        config = ConfigLoader.load(configPath);
        Logger.info("Booting SimpleLimbo on {}:{}...", config.host(), config.port());
        PacketCache cache = new PacketCache(new CodecRegistry());
        StateHandler stateHandler = new StateHandler(config, cache, this);
        NettyTransport transport = NettyTransport.detect();
        Logger.info("Network transport: {} | Forwarding: {} | Compression: {}B",
                transport.name(),
                config.forwarding().mode().name().toLowerCase(Locale.ROOT),
                config.compressionThreshold());
        boss = transport.createGroup(1);
        workers = transport.createGroup(0);
        try {
            channel = new ServerBootstrap()
                    .group(boss, workers)
                    .channelFactory(transport.channelFactory())
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(new LimboChannelInitializer(new PacketRegistry(), stateHandler))
                    .bind(config.host(), config.port())
                    .sync()
                    .channel();
        } catch (Exception e) {
            closeResources();
            throw e;
        }
        running = true;
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "limbo-shutdown"));
        startConsoleListener();
        long elapsedMs = (System.nanoTime() - startTime) / 1_000_000L;
        Logger.info("Done ({}ms)!", elapsedMs);
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        Logger.info("Stopping SimpleLimbo...");
        players.forEach(player -> player.disconnect("Server closed"));
        closeResources();
        Logger.info("Saved logs and closed network channels. Goodbye!");
    }

    @Override
    public Collection<LimboPlayer> players() {
        return players;
    }

    @Override
    public void onJoin(Consumer<PlayerJoinLimboEvent> listener) {
        joinListeners.add(listener);
    }

    public void addPlayer(PlayerSession session) {
        session.markJoined();
        players.add(session);
        String shortUuid = session.uuid() != null ? session.uuid().toString().substring(0, 8) : "unknown";
        String version = session.version().versionName();
        if (config != null && config.logPlayerIps()) {
            String ip = session.address() != null && !session.address().isEmpty() ? session.address() : "unknown";
            Logger.info("[player] {} ({}) connected to limbo [v{}] ({})", session.username(), shortUuid, version, ip);
        } else {
            Logger.info("[player] {} ({}) connected to limbo [v{}]", session.username(), shortUuid, version);
        }
        PlayerJoinLimboEvent event = new PlayerJoinLimboEvent(session);
        joinListeners.forEach(listener -> listener.accept(event));
    }

    public void removePlayer(PlayerSession session) {
        if (players.remove(session)) {
            long seconds = Math.max(0, (System.nanoTime() - session.joinedAtNanos()) / 1_000_000_000L);
            Logger.info("[player] {} disconnected (session: {}, reason: {})",
                    session.username(),
                    formatDuration(seconds),
                    session.disconnectReason());
        }
    }

    public static String formatDuration(long totalSeconds) {
        if (totalSeconds < 60) {
            return totalSeconds + "s";
        }
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        if (minutes < 60) {
            return minutes + "m " + seconds + "s";
        }
        long hours = minutes / 60;
        long remainingMinutes = minutes % 60;
        return hours + "h " + remainingMinutes + "m " + seconds + "s";
    }

    private void startConsoleListener() {
        Thread console = new Thread(() -> {
            try (Scanner scanner = new Scanner(System.in)) {
                while (running && scanner.hasNextLine()) {
                    if (scanner.nextLine().trim().equalsIgnoreCase("stop")) {
                        stop();
                        break;
                    }
                }
            }
        }, "limbo-console");
        console.setDaemon(true);
        console.start();
    }

    private void closeResources() {
        if (channel != null) {
            channel.close().syncUninterruptibly();
            channel = null;
        }
        if (workers != null) {
            workers.shutdownGracefully().awaitUninterruptibly(2, TimeUnit.SECONDS);
            workers = null;
        }
        if (boss != null) {
            boss.shutdownGracefully().awaitUninterruptibly(2, TimeUnit.SECONDS);
            boss = null;
        }
    }

    private static void printBanner() {
        System.out.println("   _____ _                 __     __    _           __");
        System.out.println("  / ___/(_)___ ___  ____  / /__  / /   (_)___ ___  / /_  ____");
        System.out.println("  \\__ \\/ / __ `__ \\/ __ \\/ / _ \\/ /   / / __ `__ \\/ __ \\/ __ \\");
        System.out.println(" ___/ / / / / / / / /_/ / /  __/ /___/ / / / / / / /_/ / /_/ /");
        System.out.println("/____/_/_/ /_/ /_/ .___/_/\\___/_____/_/_/ /_/ /_/_.___/\\____/");
        System.out.println("                /_/   v1.0-SNAPSHOT | Lightweight Multi-Version Limbo");
    }
}
