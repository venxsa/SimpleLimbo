package org.simplelimbo.protocol.version;

import java.util.Arrays;
import java.util.Optional;

public enum ProtocolVersion {
    V1_21_10(773, "1.21.10"),
    V1_21_11(774, "1.21.11");

    private final int number;
    private final String name;

    ProtocolVersion(int number, String name) {
        this.number = number;
        this.name = name;
    }

    public int number() {
        return number;
    }

    public String versionName() {
        return name;
    }

    public static Optional<ProtocolVersion> of(int number) {
        return Arrays.stream(values()).filter(version -> version.number == number).findFirst();
    }
}
