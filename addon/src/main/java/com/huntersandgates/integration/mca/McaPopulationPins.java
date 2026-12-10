package com.huntersandgates.integration.mca;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Exact archive gate and transformation witness; safe before game classes load. */
public final class McaPopulationPins {
    public static final String VERSION = "7.7.36-beta.3+1.21.1";
    public static final String FILENAME = "mca-neoforge-7.7.36-beta.3+1.21.1.jar";
    public static final long SIZE = 12_141_510;
    public static final String SHA256 = "de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3";
    public static final String SOCIETY_VERSION = "0.17.0.14";
    public static final String TARGET = "net.conczin.mca.server.SpawnQueue";
    public static final String MIXIN = "com.huntersandgates.integration.mca.mixin.McaOwnedPopulationMixin";
    private static volatile boolean transformed;

    private McaPopulationPins() {}

    public static boolean reviewed(String version, Path archive) {
        if (!VERSION.equals(version) || archive == null) return false;
        try {
            if (Files.isSymbolicLink(archive) || !Files.isRegularFile(archive)
                    || !FILENAME.equals(archive.getFileName().toString()) || Files.size(archive) != SIZE) return false;
            var digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(archive)) {
                byte[] buffer = new byte[65536];
                long size = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > SIZE) return false;
                    digest.update(buffer, 0, count);
                }
                if (size != SIZE) return false;
            }
            return SHA256.equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | SecurityException | NoSuchAlgorithmException error) {
            return false;
        }
    }

    /** Called only after the reviewed target's required injection has been applied. */
    public static void transformed(String target, String mixin) {
        if (TARGET.equals(target) && MIXIN.equals(mixin)) transformed = true;
    }

    public static boolean transformed() { return transformed; }
}
