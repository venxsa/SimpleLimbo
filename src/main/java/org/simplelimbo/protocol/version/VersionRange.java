package org.simplelimbo.protocol.version;

public record VersionRange(ProtocolVersion from, ProtocolVersion to) {
    public static VersionRange only(ProtocolVersion version) {
        return new VersionRange(version, version);
    }

    public static VersionRange since(ProtocolVersion version) {
        ProtocolVersion[] versions = ProtocolVersion.values();
        return new VersionRange(version, versions[versions.length - 1]);
    }

    public boolean contains(ProtocolVersion version) {
        return version.compareTo(from) >= 0 && version.compareTo(to) <= 0;
    }
}
