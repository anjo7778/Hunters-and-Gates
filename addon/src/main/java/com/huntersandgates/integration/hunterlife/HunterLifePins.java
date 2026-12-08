package com.huntersandgates.integration.hunterlife;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Pure Java: the optional transformations run only against these reviewed archives. */
public final class HunterLifePins {
    private record Pin(String id, String version, String file, long size, String hash) {}
    public static final List<String> IDS = List.of("hunterbond", "hunter_society");
    private static final List<Pin> PINS = List.of(
            new Pin("hunterbond", "4.17.0-beta1", "SLR-HunterLife-1.3.0.jar", 1545940,
                    "640cf5df6dd663d1e3c93b00ddce091bf12932aef593d6e1a29ce38264c600d3"),
            new Pin("hunter_society", "0.17.0.14", "SLHS-1.0.11.jar", 2664252,
                    "f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd"));
    private HunterLifePins() {}

    public static boolean reviewed(String id, String version, Path path) {
        var pin = PINS.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
        if (pin == null || !pin.version().equals(version) || path == null) return false;
        try {
            if (Files.isSymbolicLink(path) || !Files.isRegularFile(path)
                    || !pin.file().equals(path.getFileName().toString()) || Files.size(path) != pin.size()) return false;
            var digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(path)) {
                byte[] bytes = new byte[65536];
                long total = 0;
                int count;
                while ((count = input.read(bytes)) != -1) {
                    total += count;
                    if (total > pin.size()) return false;
                    digest.update(bytes, 0, count);
                }
                return total == pin.size() && pin.hash().equals(HexFormat.of().formatHex(digest.digest()));
            }
        } catch (IOException | SecurityException | NoSuchAlgorithmException error) {
            return false;
        }
    }
}
