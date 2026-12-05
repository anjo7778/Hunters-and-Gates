package com.huntersandgates.society;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** Provenance of one completed original medical appointment, never a second XP balance. */
public record NativeMedicalSupportReceipt(UUID hunter, UUID wound, UUID patient, UUID aggressor,
                                          long cycle, int restoredMilliHealth) {
    public static final String RULE = "native-medical-duty-v1";
    public static final int MAX_RESTORED_MILLI_HEALTH = 2_000;
    public static final int FULL_TREATMENT_RAW_XP = 7;

    public NativeMedicalSupportReceipt {
        Objects.requireNonNull(hunter); Objects.requireNonNull(wound);
        Objects.requireNonNull(patient); Objects.requireNonNull(aggressor);
        if (hunter.equals(patient) || hunter.equals(aggressor) || patient.equals(aggressor)
                || cycle < 0 || restoredMilliHealth < 1
                || restoredMilliHealth > MAX_RESTORED_MILLI_HEALTH)
            throw new IllegalArgumentException("Invalid committed medical support");
    }

    public UUID event() {
        return UUID.nameUUIDFromBytes(("huntersgates:" + RULE + ":" + hunter + ":" + wound
                + ":" + patient + ":" + aggressor + ":" + cycle).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Authored conservative calibration: pinned rank-one training has minimum
     * 20 + 8 = 28 raw XP. A full two-health-point appointment receives one quarter;
     * partial useful recovery is rounded down before the original efficiency.
     */
    public long rawXp() {
        return (long) FULL_TREATMENT_RAW_XP * restoredMilliHealth / MAX_RESTORED_MILLI_HEALTH;
    }
}
