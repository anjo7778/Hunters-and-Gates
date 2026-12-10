package com.huntersandgates.integration.revive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Pure Java archive gate, safe before Minecraft classes or donor code load. */
public final class McaCrimeRevivePins {
    private record Pin(String id, String version, String filename, long size, String sha256) {}
    public static final List<String> IDS = List.of("mcacrime", "playerrevive");
    private static final List<Pin> PINS = List.of(
            new Pin("mcacrime", "0.7.9", "mcacrime-0.7.9.jar", 3455953,
                    "a6f39f95c9c937ee880dbab47bf3553509872f2c57d1e5844f5fba63b47bc8f3"),
            new Pin("playerrevive", "2.1.3", "PlayerRevive_NEOFORGE_v2.1.3_mc1.21.1.jar", 5307904,
                    "1699b7e1767b6b41a1e7a40241c67de0d82432d3052a70e8d8f3ee3d3f9568fa"));

    private McaCrimeRevivePins() {}

    public static boolean reviewed(String id, String version, Path archive) {
        Pin pin = PINS.stream().filter(candidate -> candidate.id().equals(id)).findFirst().orElse(null);
        if (pin == null || !pin.version().equals(version) || archive == null) return false;
        try {
            if (Files.isSymbolicLink(archive) || !Files.isRegularFile(archive)
                    || !pin.filename().equals(archive.getFileName().toString())
                    || Files.size(archive) != pin.size()) return false;
            var digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(archive)) {
                byte[] buffer = new byte[65536];
                long size = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > pin.size()) return false;
                    digest.update(buffer, 0, count);
                }
                if (size != pin.size()) return false;
            }
            return pin.sha256().equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | SecurityException | NoSuchAlgorithmException error) {
            return false;
        }
    }
}
