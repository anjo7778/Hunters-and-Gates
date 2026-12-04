package com.huntersandgates.evolution.time;

import java.util.Objects;

/**
 * The current native clock adapter has no reviewed world-wide catch-up owner.
 * Requests are explicitly denied instead of setting the date or claiming that
 * encounters, income, recovery, or personal objectives have happened.
 */
public final class TimeSkipGuard {
    public enum Activity { SLEEP, WAIT, RECOVERY, TRAVEL, TRAINING, SECLUSION }
    public record Decision(boolean allowed, String code, String message) {}
    private TimeSkipGuard() {}

    public static Decision manual(Activity activity, long requestedCalendarUnits) {
        Objects.requireNonNull(activity, "activity");
        if (requestedCalendarUnits <= 0)
            return new Decision(false, "invalid_duration", "Choose a positive finite calendar interval.");
        return unsupported();
    }

    public static Decision offline(OfflineProgressionPolicy policy, long elapsedWallMillis) {
        Objects.requireNonNull(policy, "policy");
        if (elapsedWallMillis < 0)
            return new Decision(false, "invalid_interval", "A negative offline interval cannot advance the world.");
        if (policy.mode() == OfflineProgressionPolicy.Mode.DISABLED)
            return new Decision(false, "offline_disabled", "Offline progression is disabled; no absent time is applied.");
        return unsupported();
    }

    private static Decision unsupported() {
        return new Decision(false, "domain_adapters_pending", "World scheduling, finite-resource settlement, and campaign dependency adapters are not complete; no time or outcomes were advanced.");
    }
}
