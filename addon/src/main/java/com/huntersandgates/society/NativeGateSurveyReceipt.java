package com.huntersandgates.society;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** One real local assessment followed by the original professional-work commit. */
public record NativeGateSurveyReceipt(UUID hunter, UUID body, UUID gate, long cycle,
                                      long previousWorkCycle, int workDaysBefore, int workDaysAfter,
                                      long observedTick, long policyRevision, int country, int threat) {
    public static final String RULE = "native-gate-survey-v1";
    public static final int RAW_XP = 4;

    public NativeGateSurveyReceipt {
        Objects.requireNonNull(hunter); Objects.requireNonNull(body); Objects.requireNonNull(gate);
        if (cycle < 0 || previousWorkCycle < -1 || previousWorkCycle >= cycle
                || workDaysBefore < 0
                || workDaysAfter != Math.min(Integer.MAX_VALUE, (long) workDaysBefore + 1)
                || observedTick < 0 || policyRevision < 1 || country < 0 || country > 31 || threat < 1 || threat > 9)
            throw new IllegalArgumentException("Invalid completed native Gate survey");
    }

    public UUID event() {
        String source = "huntersgates:" + RULE + ":" + hunter + ":" + body + ":" + gate
                + ":" + cycle + ":" + previousWorkCycle + ":" + workDaysBefore + ":" + workDaysAfter
                + ":" + observedTick + ":" + policyRevision + ":" + country + ":" + threat;
        return UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8));
    }
}
