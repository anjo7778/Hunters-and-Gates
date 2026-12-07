package com.huntersandgates.integration.mca;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Reviewed official archive only, never the marketing version alone. */
public final class McaPopulationPin {
    public static final String MOD_ID = "mca";
    public static final String VERSION = "7.7.36-beta.3+1.21.1";
    public static final long SIZE = 12141510L;
    public static final String SHA256 = "de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3";
    private McaPopulationPin() {}
    public static boolean matches(String version, Path archive) {
        if (!VERSION.equals(version) || archive == null) return false;
        try {
            if (Files.isSymbolicLink(archive) || !Files.isRegularFile(archive) || Files.size(archive) != SIZE)
                return false;
            var digest = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (var in = Files.newInputStream(archive)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) != -1;) {
                    total += n;
                    if (total > SIZE) return false;
                    digest.update(buffer, 0, n);
                }
            }
            return total == SIZE && SHA256.equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | SecurityException | NoSuchAlgorithmException unavailable) {
            return false;
        }
    }
}
