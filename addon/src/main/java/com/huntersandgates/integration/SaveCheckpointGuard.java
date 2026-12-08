package com.huntersandgates.integration;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Missing decoded SavedData is not evidence of a new world. A primary,
 * recovery copy, inaccessible path or interrupted dependent checkpoint must
 * never be mistaken for an absent save. This guard does not restore files.
 */
public final class SaveCheckpointGuard {
    private SaveCheckpointGuard() {}

    /** True unless absence of both paths can actually be established. */
    public static boolean mayHaveCheckpoint(Path dataDirectory, String name) {
        Objects.requireNonNull(dataDirectory);
        if (name == null || !name.matches("[a-z0-9_]{1,128}"))
            throw new IllegalArgumentException("Invalid saved checkpoint name");
        return mayExist(dataDirectory.resolve(name + ".dat"))
                || mayExist(dataDirectory.resolve(name + ".dat_old"));
    }

    public static boolean mayExist(Path path) {
        Objects.requireNonNull(path);
        // Windows can report a child as absent when a regular file blocks its
        // data directory. That is an unusable owner path, not a fresh ledger.
        // Missing directories remain valid only when their nearest existing
        // ancestor is an actual directory; unknown access never grants a reset.
        for (Path parent = path.getParent(); parent != null; parent = parent.getParent()) {
            if (Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)) break;
            if (!Files.notExists(parent, LinkOption.NOFOLLOW_LINKS)) return true;
        }
        return !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
    }

    /** The named physical dependents are only created by the full modern-world owner. */
    public static boolean hasModernDependents(Path dataDirectory) {
        return List.of("huntersgates_infrastructure", "huntersgates_road_construction",
                "huntersgates_native_storefronts",
                "huntersgates_rail_infrastructure", "huntersgates_waterway_survey",
                "huntersgates_modern_generation_quarantine").stream()
                .anyMatch(name -> mayHaveCheckpoint(dataDirectory, name));
    }
}
