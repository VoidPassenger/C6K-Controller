package io.github.voidpassenger.controllerc6k;

import java.util.regex.Pattern;

/** Stable releases follow the versionName and artifact names produced by build-apk.ps1. */
record ReleaseInfo(String version, String digest) {
    static final String REPO = "https://github.com/VoidPassenger/C6K-Controller";
    static final String API = "https://api.github.com/repos/VoidPassenger/C6K-Controller/releases/latest";
    private static final Pattern VERSION = Pattern.compile("(?:0|[1-9][0-9]{0,8})(?:\\.(?:0|[1-9][0-9]{0,8})){2}");
    private static final Pattern HASH = Pattern.compile("[a-fA-F0-9]{64}");

    ReleaseInfo {
        if (!VERSION.matcher(version).matches() || !HASH.matcher(digest).matches())
            throw new IllegalArgumentException("Invalid release metadata");
    }

    static boolean newer(String next, String current) {
        if (!VERSION.matcher(next).matches() || !VERSION.matcher(current).matches()) return false;
        String[] a = next.split("\\."), b = current.split("\\.");
        for (int i = 0; i < 3; i++) {
            int diff = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
            if (diff != 0) return diff > 0;
        }
        return false;
    }

    static String filename(String version) { return "C6K-Controller-" + version + ".apk"; }
    static String asset(String version, String name) { return REPO + "/releases/download/v" + version + "/" + name; }
    String page() { return REPO + "/releases/tag/v" + version; }

    boolean matches(byte[] hash) {
        StringBuilder hex = new StringBuilder(64);
        for (byte b : hash) hex.append(Integer.toHexString((b & 255) + 256).substring(1));
        return digest.equalsIgnoreCase(hex.toString());
    }

    static boolean allowed(String host) {
        return "github.com".equalsIgnoreCase(host) || "api.github.com".equalsIgnoreCase(host)
            || "release-assets.githubusercontent.com".equalsIgnoreCase(host)
            || "objects.githubusercontent.com".equalsIgnoreCase(host);
    }

    static String checksum(String content, String version) {
        for (String line : content.split("\\r?\\n")) {
            String[] parts = line.trim().split("\\s+", 2);
            if (parts.length == 2 && HASH.matcher(parts[0]).matches() && filename(version).equals(parts[1]))
                return parts[0];
        }
        throw new IllegalArgumentException("Missing APK checksum");
    }
}
