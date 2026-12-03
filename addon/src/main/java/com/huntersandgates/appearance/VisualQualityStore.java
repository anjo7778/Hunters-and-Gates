package com.huntersandgates.appearance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Small versioned local preference. No world, player, or native SLR data is accessed. */
public final class VisualQualityStore {
    private VisualQualityStore() {}

    public static VisualQuality load(Path file) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file)>64) return VisualQuality.BALANCED;
            String value=Files.readString(file, StandardCharsets.UTF_8).trim();
            if (!value.startsWith("1:")) return VisualQuality.BALANCED;
            return VisualQuality.fromId(value.substring(2));
        } catch (IOException | IllegalArgumentException invalid) {
            return VisualQuality.BALANCED;
        }
    }

    public static void save(Path file, VisualQuality quality) throws IOException {
        Path target=file.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Path temporary=Files.createTempFile(target.getParent(),"hg-fx-",".tmp");
        try {
            Files.writeString(temporary, "1:"+quality.id()+"\n", StandardCharsets.UTF_8);
            try {
                Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
