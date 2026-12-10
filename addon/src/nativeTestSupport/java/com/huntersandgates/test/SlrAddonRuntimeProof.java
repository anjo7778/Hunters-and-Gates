package com.huntersandgates.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.fml.ModList;

/** Test-only evidence of exact loaded optional archives, never a gameplay claim. */
public final class SlrAddonRuntimeProof {
    private static final long MAX_JAR = 32L * 1024L * 1024L;
    private SlrAddonRuntimeProof() {}

    public static Map<String, Map<String, String>> verify(String stage) {
        String expected = System.getProperty("huntersgates.slrAddonRuntimeProof", "");
        if (expected.isEmpty()) {
            HunterLifeMcaPolicyProof.verify(stage, Map.of());
            return Map.of();
        }
        var result = new LinkedHashMap<String, Map<String, String>>();
        try {
            for (String entry : expected.split(";", -1)) {
                String[] fields = entry.split("=", -1);
                if (fields.length != 2 || !fields[0].matches("[a-z][a-z0-9_]{1,63}")
                        || !fields[1].matches("[a-f0-9]{64}") || result.containsKey(fields[0]))
                    throw new IllegalStateException("Malformed or duplicate reviewed SLR identity");
                String id = fields[0], sha = fields[1];
                if (!ModList.get().isLoaded(id))
                    throw new IllegalStateException("Reviewed SLR candidate was not loaded: " + id);
                var mod = ModList.get().getModContainerById(id).orElseThrow();
                Path path = ModList.get().getModFileById(id).getFile().getFilePath();
                if (!Files.isRegularFile(path) || Files.isSymbolicLink(path)
                        || Files.size(path) <= 0 || Files.size(path) > MAX_JAR)
                    throw new IllegalStateException("Invalid actual loaded SLR archive: " + id);
                var digest = MessageDigest.getInstance("SHA-256");
                try (var stream = Files.newInputStream(path)) {
                    byte[] buffer = new byte[65536];
                    long total = 0;
                    int n;
                    while ((n = stream.read(buffer)) != -1) {
                        total += n;
                        if (total > MAX_JAR) throw new IllegalStateException("Oversized loaded archive");
                        digest.update(buffer, 0, n);
                    }
                }
                String actual = HexFormat.of().formatHex(digest.digest());
                if (!sha.equals(actual))
                    throw new IllegalStateException("Loaded SLR candidate hash differs from reviewed bytes: " + id);
                String version = mod.getModInfo().getVersion().toString();
                result.put(id, Map.of("sha256", actual, "version", version,
                        "filename", path.getFileName().toString(), "size", Long.toString(Files.size(path))));
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_SLR_ADDON_RUNTIME stage={} id={} version={} sha256={}", stage, id, version, actual);
            }
            HunterLifeMcaPolicyProof.verify(stage, result);
            return Map.copyOf(result);
        } catch (Exception error) {
            throw new IllegalStateException("SLR addon runtime proof failed at " + stage, error);
        }
    }
}
