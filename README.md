# SimpleLimbo

Lightweight Minecraft limbo server written in Java 21 with Netty

## Features
- Minecraft 1.21.11 (protocol 774) more versions coming soon 🫶
- Velocity modern forwarding support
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

# Contributors

You cant help me for new project i checking latest pull requests ☕️
