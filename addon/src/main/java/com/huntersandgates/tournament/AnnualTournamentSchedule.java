package com.huntersandgates.tournament;

import com.huntersandgates.evolution.time.CivilCalendar;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** An optional proposal calendar, not a tournament, fight, or prize ledger. */
public record AnnualTournamentSchedule(UUID epoch, long firstYear, long lastOfferedYear) {
    public static final int WINDOW_DAYS = 30;
    private static final long MAX_YEAR = Long.MAX_VALUE / CivilCalendar.DAYS_PER_YEAR + 1;

    public AnnualTournamentSchedule {
        if (firstYear < 1 || firstYear > MAX_YEAR + 1 || lastOfferedYear < 0
                || lastOfferedYear > MAX_YEAR || firstYear <= lastOfferedYear
                || epoch == null && firstYear != lastOfferedYear + 1)
            throw new IllegalArgumentException("Invalid annual tournament schedule");
    }

    public static AnnualTournamentSchedule disabled() { return new AnnualTournamentSchedule(null, 1, 0); }
    public boolean enabled() { return epoch != null; }

    /** Explicit adoption starts next year; never backfills an earlier year or reruns an offered year. */
    public AnnualTournamentSchedule enable(UUID currentEpoch, long civilDay) {
        Objects.requireNonNull(currentEpoch);
        long year = year(civilDay);
        if (currentEpoch.equals(epoch)) return this;
        return new AnnualTournamentSchedule(currentEpoch, Math.max(year + 1, lastOfferedYear + 1), lastOfferedYear);
    }
    public AnnualTournamentSchedule disable() {
        return enabled() ? new AnnualTournamentSchedule(null, lastOfferedYear + 1, lastOfferedYear) : this;
    }

    /** Zero means no proposal. Missed windows are not queued; a new clock epoch requires explicit adoption. */
    public long dueYear(UUID currentEpoch, long civilDay) {
        long year = year(civilDay);
        return enabled() && epoch.equals(currentEpoch) && year >= firstYear
                && civilDay % CivilCalendar.DAYS_PER_YEAR < WINDOW_DAYS ? year : 0;
    }

    /** Advance only after the existing tournament owner has actually opened this year's proposal. */
    public AnnualTournamentSchedule offered(UUID currentEpoch, long civilDay, long expectedYear) {
        long due = dueYear(currentEpoch, civilDay);
        if (due == 0 || due != expectedYear) throw new IllegalStateException("Annual proposal is no longer due");
        return new AnnualTournamentSchedule(epoch, due + 1, due);
    }

    /** Stable per-world, per-year identity independent of clock reactivation or a proposal retry. */
    public static UUID eventId(long worldSeed, long year) {
        if (year < 1 || year > MAX_YEAR) throw new IllegalArgumentException("Invalid annual event year");
        return UUID.nameUUIDFromBytes(("huntersgates:annual-association-cup:v1:" + worldSeed + ":" + year)
                .getBytes(StandardCharsets.UTF_8));
    }
    public static long year(long civilDay) {
        if (civilDay < 0) throw new IllegalArgumentException("Negative civil day");
        return civilDay / CivilCalendar.DAYS_PER_YEAR + 1;
    }
}
