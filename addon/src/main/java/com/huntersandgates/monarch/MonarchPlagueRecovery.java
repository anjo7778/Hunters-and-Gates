package com.huntersandgates.monarch;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Per-field recovery allowance. Never saved, refilled, or shared between paid casts. */
final class MonarchPlagueRecovery {
    static final int WAIT_TICKS = 40;
    static final int HISTORY_LIMIT = 32;
    private final Set<UUID> everInfected = new HashSet<>();
    private long emptySince = -1;
    private boolean spent, overflow;

    void observe(long now, boolean seeded, boolean empty) {
        if (now < 0 || !seeded || !empty) {
            emptySince = -1;
        } else if (emptySince < 0 || now < emptySince) {
            emptySince = now;
        }
    }

    void recordCarrier(UUID target) {
        if (target == null || everInfected.contains(target)) return;
        if (everInfected.size() >= HISTORY_LIMIT) {
            overflow = true; // Fail closed instead of forgetting a previously infected target.
            return;
        }
        everInfected.add(target);
    }

    boolean canReseed(long now, UUID candidate) {
        return !spent && !overflow && candidate != null && emptySince >= 0
                && now >= emptySince && now - emptySince >= WAIT_TICKS
                && !everInfected.contains(candidate);
    }

    void consume() { spent = true; }
}
