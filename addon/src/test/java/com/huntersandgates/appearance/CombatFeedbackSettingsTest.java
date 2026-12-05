package com.huntersandgates.appearance;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CombatFeedbackSettingsTest {
    @TempDir Path temporary;
    @Test void independentIntensitiesRoundTripExactlyAtTheirBoundaries() {
        for (int shake : new int[] {0, 1, 50, 100}) for (int impact : new int[] {0, 1, 50, 100}) {
            var value = new CombatFeedbackSettings(shake, impact);
            assertEquals(value, CombatFeedbackSettings.decode(value.encode()));
        }
        assertThrows(IllegalArgumentException.class, () -> new CombatFeedbackSettings(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CombatFeedbackSettings(0, 101));
    }
    @Test void unknownAmbiguousOrMalformedSettingsCannotActivateFeedback() {
        for (String value : new String[] {"2:100:100", "1:01:100", "1:+1:1", "1:101:0", "1:100:100:1", "", "1:NaN:0"})
            assertThrows(IllegalArgumentException.class, () -> CombatFeedbackSettings.decode(value));
        assertThrows(IllegalArgumentException.class, () -> CombatFeedbackSettings.decode(null));
    }
    @Test void absentAndFutureFilesStayUntouchedAndDefaultOff() throws Exception {
        Path path = temporary.resolve("feedback.txt");
        assertEquals(CombatFeedbackSettings.OFF, CombatFeedbackStore.load(path)); assertFalse(Files.exists(path));
        byte[] original = "future-version:retain-this\n".getBytes(java.nio.charset.StandardCharsets.UTF_8); Files.write(path, original);
        assertEquals(CombatFeedbackSettings.OFF, CombatFeedbackStore.load(path)); assertArrayEquals(original, Files.readAllBytes(path));
    }
    @Test void onlyExplicitPreferenceChangesReplaceTheLocalFile() throws Exception {
        Path path = temporary.resolve("config/feedback.txt"); var selected = new CombatFeedbackSettings(25, 40);
        CombatFeedbackStore.save(path, selected); assertEquals(selected, CombatFeedbackStore.load(path));
        CombatFeedbackStore.save(path, CombatFeedbackSettings.OFF); assertEquals(CombatFeedbackSettings.OFF, CombatFeedbackStore.load(path));
        try (var paths = Files.list(path.getParent())) { assertEquals(1, paths.count()); }
    }
}
