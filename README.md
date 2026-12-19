# SimpleLimbo

Lightweight Minecraft limbo server written in Java 21 with Netty

## Features
- Minecraft 1.7.2 - 1.21.11 (protocols 4 - 774)
- Velocity modern forwarding needs a 1.13+ client (older clients are disconnected with a message)
- Velocity modern forwarding support
- BungeeCord (IP forwarding) and BungeeGuard (token-checked) forwarding support, works with every supported client version
- Zlib packet compression
- Console and daily rotating file logs
- Low memory footprint 

## Requirements
- Java 21+

## Building
```bash
./gradlew shadowJar
```
The compiled JAR will be located in `build/libs/SimpleLimbo-1.0-SNAPSHOT.jar`.

## Running
```bash
java -Xmx128M -Xms128M -jar SimpleLimbo-1.0-SNAPSHOT.jar
```
On first startup, the server generates `limbo.yml` in the working directory.

## Forwarding
Set `forwarding.mode` in `limbo.yml`:
- `none`: no forwarding, offline UUIDs
- `velocity`: Velocity modern forwarding, `secret` is the forwarding secret (clients 1.13+)
- `bungeecord`: BungeeCord IP forwarding, enable `ip_forward: true` on the proxy. Only use this behind a firewall
- `bungeeguard`: like `bungeecord`, but the connection must carry a valid BungeeGuard token. `secret` holds one or more allowed tokens separated by commas

# Contributors

You cant help me for new project i checking latest pull requests ☕️
