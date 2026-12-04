package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.util.Objects;

/** Validated policy only. Selecting a mode cannot manufacture a catch-up implementation. */
public record OfflineProgressionPolicy(Mode mode, BigDecimal maximumCalendarDays) {
    public enum Mode { DISABLED, PASSIVE, LIMITED, FULL }
    public OfflineProgressionPolicy {
        Objects.requireNonNull(mode, "mode");
        if (mode != Mode.DISABLED && maximumCalendarDays == null)
            throw new IllegalArgumentException("Enabled offline progression requires an explicit calendar-day cap");
        if (maximumCalendarDays != null && (maximumCalendarDays.signum() <= 0
                || maximumCalendarDays.precision() > 32 || Math.abs((long) maximumCalendarDays.scale()) > 12))
            throw new IllegalArgumentException("Unsupported offline calendar-day cap");
        if (maximumCalendarDays != null) {
            maximumCalendarDays = maximumCalendarDays.stripTrailingZeros();
            // The canonical value must also satisfy the persistent representation.
            if (Math.abs((long) maximumCalendarDays.scale()) > 12)
                throw new IllegalArgumentException("Unsupported canonical offline calendar-day cap");
        }
    }
    public static OfflineProgressionPolicy disabled() { return new OfflineProgressionPolicy(Mode.DISABLED, null); }
}
