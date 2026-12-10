package com.huntersandgates.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.integration.CheckpointObservations.Presence.*;

final class CheckpointObservationsTest {
    @TempDir Path directory;
    @Test void absentWorldIsObservedWithoutCreatingDirectoryOrOwnerFiles() throws Exception {
        Path missing = directory.resolve("uncreated/data");
        var observations = CheckpointObservations.inspect(missing);
        assertEquals(17, observations.size());
        assertTrue(observations.stream().allMatch(row -> row.primary() == ABSENT && row.recovery() == ABSENT));
        assertFalse(Files.exists(missing));
        try (var files = Files.list(directory)) { assertEquals(0, files.count()); }
    }
    @Test void recoveryOnlyAndUnknownSchemaRemainUnopenedAndByteIdentical() throws Exception {
        byte[] original = new byte[] { 1, 2, 3, 0, 99, -1 };
        Path recovery = directory.resolve("huntersgates_countries.dat_old");
        Path primary = directory.resolve("huntersgates_living_time.dat");
        Files.write(recovery, original); Files.write(primary, original);
        var recoveryTime = Files.getLastModifiedTime(recovery);
        var observations = CheckpointObservations.inspect(directory);
        var countries = observations.stream().filter(row -> row.name().equals("huntersgates_countries")).findFirst().orElseThrow();
        assertEquals(ABSENT, countries.primary()); assertEquals(REGULAR_FILE, countries.recovery());
        assertTrue(countries.recoveryOnly()); assertFalse(countries.uncertain());
        var time = observations.stream().filter(row -> row.name().equals("huntersgates_living_time")).findFirst().orElseThrow();
        assertEquals(REGULAR_FILE, time.primary()); assertEquals(ABSENT, time.recovery());
        assertFalse(time.recoveryOnly());
        assertArrayEquals(original, Files.readAllBytes(recovery)); assertArrayEquals(original, Files.readAllBytes(primary));
        assertEquals(recoveryTime, Files.getLastModifiedTime(recovery));
        assertFalse(Files.exists(directory.resolve("huntersgates_countries.dat")));
    }
    @Test void unexpectedPathTypeIsNotReportedAsAValidSave() throws Exception {
        Files.createDirectory(directory.resolve("huntersgates_destruction.dat"));
        Files.createDirectory(directory.resolve("huntersgates_infrastructure.dat_old"));
        var observations = CheckpointObservations.inspect(directory);
        var destruction = observations.stream().filter(row -> row.name().equals("huntersgates_destruction")).findFirst().orElseThrow();
        var infrastructure = observations.stream().filter(row -> row.name().equals("huntersgates_infrastructure")).findFirst().orElseThrow();
        assertEquals(UNEXPECTED_PATH, destruction.primary()); assertTrue(destruction.uncertain());
        assertTrue(infrastructure.recoveryOnly()); assertTrue(infrastructure.uncertain());
        assertTrue(Files.isDirectory(directory.resolve("huntersgates_destruction.dat")));
    }
}
