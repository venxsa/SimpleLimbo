plugins {
    id("java")
    id("application")
}

group = "io.simplelimbo"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

val nettyVersion = "4.2.9.Final"

dependencies {
    implementation("io.netty:netty-handler:$nettyVersion")
    implementation("io.netty:netty-transport-native-epoll:$nettyVersion:linux-x86_64")
    implementation("io.netty:netty-transport-native-io_uring:$nettyVersion:linux-x86_64")
    implementation("org.yaml:snakeyaml:2.4")
    implementation("org.tinylog:tinylog-api:2.7.0")
    implementation("org.tinylog:tinylog-impl:2.7.0")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "org.simplelimbo.bootstrap.SimpleLimboBootstrap"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "org.simplelimbo.bootstrap.SimpleLimboBootstrap"
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({
        configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) }
    })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "module-info.class")
}

tasks.register("shadowJar") {
    dependsOn(tasks.jar)
}

tasks.test {
    useJUnitPlatform()
}
