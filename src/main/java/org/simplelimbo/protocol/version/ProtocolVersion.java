package org.simplelimbo.protocol.version;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public enum ProtocolVersion {
    V1_7(4, "1.7.2", "1.7.3", "1.7.4", "1.7.5"),
    V1_7_6(5, "1.7.10", "1.7.9", "1.7.8", "1.7.7", "1.7.6"),
    V1_8(47, "1.8.9", "1.8"),
    V1_9(107, "1.9"),
    V1_9_1(108, "1.9.1"),
    V1_9_2(109, "1.9.2"),
    V1_9_4(110, "1.9.4", "1.9.3"),
    V1_10(210, "1.10.2", "1.10.1", "1.10"),
    V1_11(315, "1.11"),
    V1_11_2(316, "1.11.2", "1.11.1"),
    V1_12(335, "1.12"),
    V1_12_1(338, "1.12.1"),
    V1_12_2(340, "1.12.2"),
    V1_13(393, "1.13"),
    V1_13_1(401, "1.13.1"),
    V1_13_2(404, "1.13.2"),
    V1_14(477, "1.14"),
    V1_14_1(480, "1.14.1"),
    V1_14_2(485, "1.14.2"),
    V1_14_3(490, "1.14.3"),
    V1_14_4(498, "1.14.4"),
    V1_15(573, "1.15"),
    V1_15_1(575, "1.15.1"),
    V1_15_2(578, "1.15.2"),
    V1_16(735, "1.16"),
    V1_16_1(736, "1.16.1"),
    V1_16_2(751, "1.16.2"),
    V1_16_3(753, "1.16.3"),
    V1_16_5(754, "1.16.5", "1.16.4"),
    V1_17(755, "1.17"),
    V1_17_1(756, "1.17.1"),
    V1_18(757, "1.18.1", "1.18"),
    V1_18_2(758, "1.18.2"),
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
