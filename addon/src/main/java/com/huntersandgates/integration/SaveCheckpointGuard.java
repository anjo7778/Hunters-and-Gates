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
        if (blockedDirectory(dataDirectory)) return true;
        return mayExist(dataDirectory.resolve(name + ".dat"))
                || mayExist(dataDirectory.resolve(name + ".dat_old"));
    }

    // Windows reports children of a regular file as absent, whereas other
    // providers can report indeterminate. Neither authorizes a replacement save.
    private static boolean blockedDirectory(Path directory) {
        for (Path owner = directory.toAbsolutePath(); owner != null; owner = owner.getParent()) {
            if (Files.notExists(owner, LinkOption.NOFOLLOW_LINKS)) continue;
            return !Files.isDirectory(owner);
        }
        return true;
    }

    public static boolean mayExist(Path path) {
        return !Files.notExists(Objects.requireNonNull(path), LinkOption.NOFOLLOW_LINKS);
    }

    /** The named physical dependents are only created by the full modern-world owner. */
    public static boolean hasModernDependents(Path dataDirectory) {
        return List.of("huntersgates_infrastructure", "huntersgates_road_construction",
                "huntersgates_rail_infrastructure", "huntersgates_waterway_survey",
                "huntersgates_modern_generation_quarantine").stream()
                .anyMatch(name -> mayHaveCheckpoint(dataDirectory, name));
    }
}
