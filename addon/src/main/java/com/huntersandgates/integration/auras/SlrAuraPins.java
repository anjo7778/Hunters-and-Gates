package com.huntersandgates.integration.auras;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;

/** Exact archive and installed-injection witnesses, with no game or physical-client class dependency. */
public final class SlrAuraPins {
    public static final String TARGET = "net.slraura.client.aura.SlrVesselLookup";
    public static final String MIXIN = "com.huntersandgates.integration.auras.mixin.SlrAuraPaletteMixin";
    public static final Set<String> IDS = Set.of("slr_aura", "sololeveling");
    private record Pin(String version, String filename, long size, String sha256) {}
    private static final Map<String, Pin> PINS = Map.of(
            "slr_aura", new Pin("1.2.3", "SLR Aura - 1.0.0.jar", 56_503,
                    "4cf324ace098537f1f46a3502c580760efe27913a539d75fb88a77c3f313a84e"),
            "sololeveling", new Pin("1.3.3", "SLR1.3.3.jar", 42_573_194,
                    "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"));
    private static volatile boolean archivesReviewed;
    private static volatile boolean transformed;

    private SlrAuraPins() {}

    public static boolean reviewed(String id, String version, Path archive) {
        var pin = id == null ? null : PINS.get(id);
        return pin != null && pin.version().equals(version)
                && exactArchive(archive, pin.filename(), pin.size(), pin.sha256());
    }

    static boolean exactArchive(Path archive, String filename, long expectedSize, String expectedSha256) {
        if (archive == null || filename == null || expectedSize < 0 || expectedSha256 == null
                || !expectedSha256.matches("[a-f0-9]{64}")) return false;
        try {
            if (Files.isSymbolicLink(archive) || !Files.isRegularFile(archive)
                    || !filename.equals(archive.getFileName().toString()) || Files.size(archive) != expectedSize) return false;
            var digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(archive)) {
                byte[] buffer = new byte[65536];
                long size = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > expectedSize) return false;
                    digest.update(buffer, 0, count);
                }
                if (size != expectedSize) return false;
            }
            return expectedSha256.equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | SecurityException | NoSuchAlgorithmException error) {
            return false;
        }
    }

    /** Only the loading-time mixin plugin supplies this observation. */
    public static void observeArchives(boolean reviewed) {
        archivesReviewed = reviewed;
        transformed = false;
    }

    /** Called after the exact target's required injection has successfully applied. */
    public static void transformed(String target, String mixin) {
        if (archivesReviewed && TARGET.equals(target) && MIXIN.equals(mixin)) transformed = true;
    }

    public static boolean archivesReviewed() { return archivesReviewed; }
    public static boolean supported() { return archivesReviewed && transformed; }
}
