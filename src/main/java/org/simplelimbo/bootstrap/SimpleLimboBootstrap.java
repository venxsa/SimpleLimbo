package org.simplelimbo.bootstrap;

import java.nio.file.Path;

public final class SimpleLimboBootstrap {
    private SimpleLimboBootstrap() {
    }

    public static void main(String[] args) throws Exception {
        Path config = Path.of("limbo.yml");
        for (int i = 0; i + 1 < args.length; i++) {
            if (args[i].equals("--config")) {
                config = Path.of(args[i + 1]);
            }
        }
        new LimboApplication(config).start();
    }
}
