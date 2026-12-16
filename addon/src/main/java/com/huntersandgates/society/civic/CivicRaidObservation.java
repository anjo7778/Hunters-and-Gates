package com.huntersandgates.society.civic;

import com.huntersandgates.society.raid.RaidDebriefLedger.Counters;
import com.huntersandgates.society.raid.RaidDebriefLedger.Outcome;
import java.util.UUID;

/** Invocation evidence only. The native profile owns the result, CivicState owns publication. */
public record CivicRaidObservation(UUID hunter, long cycle, Counters before) {
    public static CivicRaidObservation capture(UUID hunter, long cycle, long raids, long wins, long losses) {
        if (hunter == null || cycle < 0 || raids < 0 || wins < 0 || losses < 0) return null;
        return new CivicRaidObservation(hunter, cycle, new Counters(raids, wins, losses));
    }

    /** Private relationships and public recognition must agree on the same committed native delta. */
    public boolean verifies(UUID actual, long now, long raids, long wins, long losses, boolean success) {
        if (!hunter.equals(actual) || now != cycle || raids < 0 || wins < 0 || losses < 0) return false;
        var outcome = success ? Outcome.SUCCESS : Outcome.FAILURE;
        return before.committed(new Counters(raids, wins, losses), outcome);
    }

    UUID verifiedEvent(UUID actual, long now, long raids, long wins, long losses, boolean success) {
        if (!verifies(actual, now, raids, wins, losses, success)) return null;
        return CivicState.derived(actual, "native_raid", raids);
    }
}
