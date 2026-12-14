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
        return !Files.notExists(Objects.requireNonNull(path), LinkOption.NOFOLLOW_LINKS);
    }

    /** A missing country file cannot be recreated independently of its city and road owners. */
    public static boolean hasCountryDependents(Path dataDirectory) {
        return hasModernDependents(dataDirectory)
                || mayHaveCheckpoint(dataDirectory, "huntersgates_physical_cities")
                || mayHaveCheckpoint(dataDirectory, "huntersgates_modern_world")
                || mayHaveCheckpoint(dataDirectory, "huntersgates_road_network");
    }

    /** The named physical dependents are only created by the full modern-world owner. */
    public static boolean hasModernDependents(Path dataDirectory) {
        return List.of("huntersgates_infrastructure", "huntersgates_road_construction",
                "huntersgates_rail_infrastructure", "huntersgates_waterway_survey",
                "huntersgates_modern_generation_quarantine").stream()
                .anyMatch(name -> mayHaveCheckpoint(dataDirectory, name));
    }
}
