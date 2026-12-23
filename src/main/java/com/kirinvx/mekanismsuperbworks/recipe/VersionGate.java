package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.regex.Pattern;

/**
 * Pure L-07 version gates replacing loose {@code startsWith} checks. Only the verified core
 * versions are accepted: Superb Warfare 0.8.9 and InstantUnify 1.0.0. An optional semver-style
 * suffix starting with '-' (pre-release) or '+' (build metadata) is allowed for those exact
 * cores, e.g. 0.8.9-beta or 1.0.0+build. Numeric variants such as 0.8.90, 0.8.9.1 or 1.0.01 are
 * different versions and are rejected conservatively for WARN fallback.
 */
public final class VersionGate {
    public static final String VERIFIED_SBW_VERSION = "0.8.9";
    public static final String VERIFIED_INSTANTUNIFY_VERSION = "1.0.0";
    private static final Pattern OPTIONAL_SUFFIX = Pattern.compile(
            "(?:-[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?(?:\\+[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?");

    private VersionGate() {
    }

    public static boolean isSupportedSbwVersion(String version) {
        return matchesVerifiedCore(version, VERIFIED_SBW_VERSION);
    }

    public static boolean isSupportedInstantUnifyVersion(String version) {
        return matchesVerifiedCore(version, VERIFIED_INSTANTUNIFY_VERSION);
    }

    static boolean matchesVerifiedCore(String version, String verifiedCore) {
        if (version == null || verifiedCore == null) {
            return false;
        }
        String value = version.trim();
        if (!value.startsWith(verifiedCore)) {
            return false;
        }
        String suffix = value.substring(verifiedCore.length());
        return OPTIONAL_SUFFIX.matcher(suffix).matches();
    }
}
