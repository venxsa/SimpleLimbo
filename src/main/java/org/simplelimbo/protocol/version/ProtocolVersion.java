package org.simplelimbo.protocol.version;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public enum ProtocolVersion {
    V1_19(759, "1.19"),
    V1_19_2(760, "1.19.2", "1.19.1"),
    V1_19_3(761, "1.19.3"),
    V1_19_4(762, "1.19.4"),
    V1_20_1(763, "1.20.1", "1.20"),
    V1_20_2(764, "1.20.2"),
    V1_20_4(765, "1.20.4", "1.20.3"),
    V1_20_6(766, "1.20.6", "1.20.5"),
    V1_21_1(767, "1.21.1", "1.21"),
    V1_21_3(768, "1.21.3", "1.21.2"),
    V1_21_4(769, "1.21.4"),
    V1_21_5(770, "1.21.5"),
    V1_21_6(771, "1.21.6"),
    V1_21_7(772, "1.21.7", "1.21.8"),
    V1_21_10(773, "1.21.10", "1.21.9"),
    V1_21_11(774, "1.21.11");

    private final int number;
    private final String name;
    private final List<String> packVersions;

    ProtocolVersion(int number, String name, String... aliases) {
        this.number = number;
        this.name = name;
        this.packVersions = Stream.concat(Stream.of(name), Arrays.stream(aliases)).toList();
    }

    public int number() {
        return number;
    }

    public String versionName() {
        return name;
    }

    public List<String> packVersions() {
        return packVersions;
    }

    public boolean hasConfiguration() {
        return isAtLeast(V1_20_2);
    }

    public boolean hasKnownPacks() {
        return isAtLeast(V1_20_6);
    }

    public boolean isAtLeast(ProtocolVersion other) {
        return compareTo(other) >= 0;
    }

    public static ProtocolVersion oldest() {
        return values()[0];
    }

    public static ProtocolVersion latest() {
        ProtocolVersion[] versions = values();
        return versions[versions.length - 1];
    }

    public static Optional<ProtocolVersion> of(int number) {
        return Arrays.stream(values()).filter(version -> version.number == number).findFirst();
    }
}
