package com.huntersandgates.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class SaveCheckpointGuardTest {
    @TempDir Path directory;

    @Test void primaryAndRecoveryCopiesBothPreventFreshInitialization() throws Exception {
        assertFalse(SaveCheckpointGuard.mayHaveCheckpoint(directory, "huntersgates_countries"));
        var backup = directory.resolve("huntersgates_countries.dat_old");
        Files.writeString(backup, "original recovery bytes");
        assertTrue(SaveCheckpointGuard.mayHaveCheckpoint(directory, "huntersgates_countries"));
        assertEquals("original recovery bytes", Files.readString(backup));
        assertFalse(Files.exists(directory.resolve("huntersgates_countries.dat")));
        Files.delete(backup);
        var primary = directory.resolve("huntersgates_countries.dat");
        Files.writeString(primary, "primary bytes");
        assertTrue(SaveCheckpointGuard.mayHaveCheckpoint(directory, "huntersgates_countries"));
        assertEquals("primary bytes", Files.readString(primary));
    }

    @Test void directoryInPlaceOfCheckpointIsNotAnAbsentSave() throws Exception {
        Files.createDirectory(directory.resolve("huntersgates_physical_cities.dat"));
        assertTrue(SaveCheckpointGuard.mayHaveCheckpoint(directory, "huntersgates_physical_cities"));
        assertThrows(IllegalArgumentException.class, () -> SaveCheckpointGuard.mayHaveCheckpoint(directory, "../escape"));
    }

    @Test void indeterminateOwnerPathsCannotAuthorizeReplacementEconomies() throws Exception {
        Path blocked = directory.resolve("data");
        Files.writeString(blocked, "existing path blocks checkpoint access");
        for (String name : new String[]{"huntersgates_world_credits", "huntersgates_food_economy"}) {
            assertFalse(Files.exists(blocked.resolve(name + ".dat")));
            assertFalse(Files.exists(blocked.resolve(name + ".dat_old")));
            assertTrue(SaveCheckpointGuard.mayHaveCheckpoint(blocked, name));
        }
        assertEquals("existing path blocks checkpoint access", Files.readString(blocked));
    }

    @Test void missingNestedDirectoriesRemainEligibleWithoutCreatingThem() {
        var missing = directory.resolve("new-world/data");
        assertFalse(SaveCheckpointGuard.mayHaveCheckpoint(missing, "huntersgates_food_economy"));
        assertFalse(SaveCheckpointGuard.mayExist(missing.resolve("checkpoint.json")));
        assertFalse(Files.exists(directory.resolve("new-world")));
    }

    @Test void aBlockedAncestorCannotBeHiddenBehindAdditionalMissingDirectories() throws Exception {
        var blocked = directory.resolve("blocked");
        Files.writeString(blocked, "original bytes");
        for (var parent : new Path[]{blocked, blocked.resolve("world/data")}) {
            assertTrue(SaveCheckpointGuard.mayHaveCheckpoint(parent, "huntersgates_food_economy"));
            assertTrue(SaveCheckpointGuard.mayExist(parent.resolve("checkpoint.json")));
        }
        assertEquals("original bytes", Files.readString(blocked));
    }
    @Test void orphanModernConstructionCannotBeTreatedAsUninitialized() throws Exception {
        assertFalse(SaveCheckpointGuard.hasModernDependents(directory));
        Files.writeString(directory.resolve("huntersgates_road_network.dat"), "legacy graph");
        assertFalse(SaveCheckpointGuard.hasModernDependents(directory));
        for (String name : new String[]{"huntersgates_infrastructure", "huntersgates_road_construction",
                "huntersgates_rail_infrastructure", "huntersgates_waterway_survey",
                "huntersgates_modern_generation_quarantine"}) {
            var recovery = directory.resolve(name + ".dat_old");
            Files.writeString(recovery, "preserve");
            assertTrue(SaveCheckpointGuard.hasModernDependents(directory));
            Files.delete(recovery);
        }
    }
}
