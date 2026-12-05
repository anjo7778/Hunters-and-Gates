package com.huntersandgates.society;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** Provenance of one completed original funded, compatible academy lesson. */
public record NativePaidLessonReceipt(UUID hunter, UUID teacher, NativeDisciplineTalents.Discipline discipline,
                                      long cycle, long trainingSessions, long tuition, long rawXp) {
    public static final String RULE = "native-paid-discipline-lesson-v1";
    public NativePaidLessonReceipt {
        Objects.requireNonNull(hunter); Objects.requireNonNull(teacher); Objects.requireNonNull(discipline);
        if (hunter.equals(teacher) || cycle < 0 || trainingSessions < 1 || tuition < 6 || tuition > 105 || rawXp <= 0)
            throw new IllegalArgumentException("Invalid original paid lesson");
    }
    public UUID event() {
        return UUID.nameUUIDFromBytes(("huntersgates:" + RULE + ":" + hunter + ":" + teacher + ":"
                + discipline.name() + ":" + cycle + ":" + trainingSessions).getBytes(StandardCharsets.UTF_8));
    }
}
