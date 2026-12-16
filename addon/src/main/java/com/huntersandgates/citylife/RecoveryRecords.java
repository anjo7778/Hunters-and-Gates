package com.huntersandgates.citylife;

import java.util.UUID;

/** Shared capacity and retention checks for medical care and supervised recovery.
 * The caller owns payment, the daily eligibility check and saved-data notifications. */
final class RecoveryRecords {
    private static final int LIMIT = 4_096;
    private static final int RETAIN_DAYS = 30;

    private RecoveryRecords() {}

    static boolean hasRoom(CityLifeState state, UUID actor, long cycle) {
        var records = state.recoveryUsedCycle;
        if (records.size() < LIMIT || records.containsKey(actor)) return true;
        return records.values().stream().anyMatch(day -> day < cycle - RETAIN_DAYS);
    }

    /** Only call after successful settlement. A declined payment must leave history intact. */
    static void record(CityLifeState state, UUID actor, long cycle) {
        state.recoveryUsedCycle.values().removeIf(day -> day < cycle - RETAIN_DAYS);
        state.recoveryUsedCycle.put(actor, cycle);
    }
}
