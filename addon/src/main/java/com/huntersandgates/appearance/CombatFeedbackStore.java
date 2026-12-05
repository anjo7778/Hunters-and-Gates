package com.huntersandgates.appearance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Only an explicit local preference change writes this file. */
public final class CombatFeedbackStore {
    private CombatFeedbackStore() {}
    public static CombatFeedbackSettings load(Path file) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 32) return CombatFeedbackSettings.OFF;
            return CombatFeedbackSettings.decode(Files.readString(file, StandardCharsets.UTF_8).strip());
        } catch (IOException | IllegalArgumentException invalid) { return CombatFeedbackSettings.OFF; }
    }
    public static void save(Path file, CombatFeedbackSettings settings) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "hg-impact-", ".tmp");
        try {
            Files.writeString(temporary, settings.encode() + "\n", StandardCharsets.UTF_8);
            try { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }
}
