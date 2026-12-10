package com.huntersandgates.integration.auras;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SlrAuraPinsTest {
    private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    @TempDir Path directory;

    @Test void actualBytesFilenameAndLengthAreAllRequired() throws Exception {
        Path archive = directory.resolve("reviewed.jar");
        Files.writeString(archive, "abc", StandardCharsets.US_ASCII);
        assertTrue(SlrAuraPins.exactArchive(archive, "reviewed.jar", 3, ABC_SHA256));
        assertFalse(SlrAuraPins.exactArchive(archive, "different.jar", 3, ABC_SHA256));
        assertFalse(SlrAuraPins.exactArchive(archive, "reviewed.jar", 4, ABC_SHA256));
        assertFalse(SlrAuraPins.exactArchive(archive, "reviewed.jar", 3, "0".repeat(64)));
        Files.writeString(archive, "abd", StandardCharsets.US_ASCII);
        assertEquals(3, Files.size(archive));
        assertFalse(SlrAuraPins.exactArchive(archive, "reviewed.jar", 3, ABC_SHA256));
        Files.writeString(archive, "abc\n", StandardCharsets.US_ASCII);
        assertFalse(SlrAuraPins.exactArchive(archive, "reviewed.jar", 3, ABC_SHA256));
        assertFalse(SlrAuraPins.exactArchive(directory, directory.getFileName().toString(), 3, ABC_SHA256));
        assertFalse(SlrAuraPins.exactArchive(null, "reviewed.jar", 3, ABC_SHA256));
    }

    @Test void optionalPresenceAndAdvertisedVersionCannotSubstituteForReviewedArchiveBytes() throws Exception {
        Path changed = directory.resolve("SLR Aura - 1.0.0.jar");
        Files.write(changed, new byte[56_503]);
        assertEquals(56_503, Files.size(changed));
        assertFalse(SlrAuraPins.reviewed("slr_aura", "1.2.3", changed));
        assertFalse(SlrAuraPins.reviewed("slr_aura", "1.0.0", changed));
        assertFalse(SlrAuraPins.reviewed("unknown", "1.2.3", changed));
        assertFalse(SlrAuraPins.reviewed(null, "1.2.3", changed));
        assertFalse(SlrAuraPins.reviewed("slr_aura", "1.2.3", directory.resolve("missing.jar")));
        assertFalse(SlrAuraPins.reviewed("sololeveling", "1.3.3", changed));
        assertFalse(SlrAuraPins.reviewed("sololeveling", "1.3.3", null));
    }

    @Test void readinessRequiresReviewedArchivesAndTheExactInstalledTransformation() {
        try {
            SlrAuraPins.observeArchives(false);
            SlrAuraPins.transformed(SlrAuraPins.TARGET, SlrAuraPins.MIXIN);
            assertFalse(SlrAuraPins.supported());
            SlrAuraPins.observeArchives(true);
            assertFalse(SlrAuraPins.supported());
            SlrAuraPins.transformed("other.Target", SlrAuraPins.MIXIN);
            SlrAuraPins.transformed(SlrAuraPins.TARGET, "other.Mixin");
            assertFalse(SlrAuraPins.supported());
            SlrAuraPins.transformed(SlrAuraPins.TARGET, SlrAuraPins.MIXIN);
            assertTrue(SlrAuraPins.supported());
        } finally {
            SlrAuraPins.observeArchives(false);
        }
    }
}
