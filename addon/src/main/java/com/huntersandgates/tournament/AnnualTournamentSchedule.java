package com.huntersandgates.tournament;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.CivilCalendar;
import java.nio.charset.StandardCharsets;
import java.time.Month;
import java.util.Objects;
import java.util.UUID;

/** One optional venue recurrence, owned and saved with the original tournament ledger. */
public record AnnualTournamentSchedule(UUID venue, boolean enabled, int calendarVersion, int month, int day,
        TournamentState.Rules rules, UUID epoch, int offsetMinutes, long observedDay, long throughYear,
        long eligibleYear, Notice notice, Receipt receipt) {
    public enum Notice {
        CONFIGURED, RELOADED, CLOCK_CHANGED, OFFSET_CHANGED, PENDING, VENUE_UNAVAILABLE,
        NO_OBSERVER, NO_ELIGIBLE_ENTRANTS, COUNTRY_UNAVAILABLE, NATIVE_ADMISSION, OPENED, MISSED_DATE, DISABLED
    }
    public record Receipt(UUID epoch, long year, long civilDay, long nativeCycle, UUID event) {
        public Receipt {
            Objects.requireNonNull(epoch); Objects.requireNonNull(event);
            if (civilDay < 0 || civilDay > CalendarPosition.MAX_SOLAR_DAY + 2 || nativeCycle < 0
                    || year != CivilCalendar.fromCivilDay(civilDay).year())
                throw new IllegalArgumentException("Invalid annual tournament occurrence receipt");
        }
    }

    public AnnualTournamentSchedule {
        Objects.requireNonNull(venue); Objects.requireNonNull(rules); Objects.requireNonNull(epoch); Objects.requireNonNull(notice);
        if (calendarVersion != CivilCalendar.VERSION || month < 1 || month > 12
                || day < 1 || day > Month.of(month).length(false) || offsetMinutes < -840 || offsetMinutes > 840
                || observedDay < -1 || observedDay > CalendarPosition.MAX_SOLAR_DAY + 2 || throughYear < 0
                || throughYear > (CalendarPosition.MAX_SOLAR_DAY + 2) / 365 + 1 || eligibleYear < 0
                || eligibleYear > 0 && (!enabled || observedDay < 0 || !onDate(observedDay, month, day)
                        || eligibleYear != CivilCalendar.fromCivilDay(observedDay).year() || throughYear >= eligibleYear)
                || notice == Notice.DISABLED && enabled || !enabled && notice != Notice.DISABLED
                || pendingNotice(notice) != (eligibleYear > 0) || notice == Notice.OPENED && receipt == null
                || receipt != null && (!receipt.event().equals(occurrenceId(receipt.epoch(), venue, receipt.year()))
                        || receipt.epoch().equals(epoch) && receipt.year() > throughYear))
            throw new IllegalArgumentException("Invalid annual tournament schedule");
    }

    public static AnnualTournamentSchedule configure(AnnualTournamentSchedule before, UUID venue, int month, int day,
            TournamentState.Rules rules, UUID epoch, int offsetMinutes, long localDay) {
        if (localDay < 0) throw new IllegalArgumentException("The local calendar has not reached its first date");
        if (before != null && !before.venue().equals(venue)) throw new IllegalArgumentException("Annual venue identity changed");
        long consumed = latestDueYear(localDay, month, day);
        if (before != null && before.epoch().equals(epoch)) consumed = Math.max(consumed, before.throughYear());
        return new AnnualTournamentSchedule(venue, true, CivilCalendar.VERSION, month, day, rules, epoch,
                offsetMinutes, localDay, consumed, 0, Notice.CONFIGURED, before == null ? null : before.receipt());
    }

    /** A missing live observation, reload or changed mapping never runs an old date. */
    public AnnualTournamentSchedule observe(UUID currentEpoch, long localDay, int currentOffset, Notice baseline) {
        Objects.requireNonNull(currentEpoch);
        if (!enabled) return this;
        if (!epoch.equals(currentEpoch)) return copy(observedDay, throughYear, 0, offsetMinutes, Notice.CLOCK_CHANGED, receipt, true);
        if (currentOffset != offsetMinutes) return baseline(localDay, currentOffset, Notice.OFFSET_CHANGED);
        if (baseline != null) {
            if (baseline != Notice.RELOADED && baseline != Notice.CLOCK_CHANGED)
                throw new IllegalArgumentException("Invalid annual calendar baseline reason");
            return baseline(localDay, currentOffset, baseline);
        }
        if (localDay < observedDay || localDay > observedDay + 1) return baseline(localDay, currentOffset, Notice.CLOCK_CHANGED);
        if (localDay == observedDay) return this;
        long consumed = throughYear;
        Notice nextNotice = notice;
        if (eligibleYear > 0) { consumed = Math.max(consumed, eligibleYear); nextNotice = Notice.MISSED_DATE; }
        long year = localDay < 0 ? 0 : CivilCalendar.fromCivilDay(localDay).year();
        boolean due = localDay >= 0 && onDate(localDay, month, day) && year > consumed;
        if (!due) consumed = Math.max(consumed, latestDueYear(localDay, month, day));
        return copy(localDay, consumed, due ? year : 0, currentOffset, due ? Notice.PENDING : nextNotice, receipt, true);
    }

    private AnnualTournamentSchedule baseline(long localDay, int offset, Notice why) {
        return copy(localDay, Math.max(throughYear, latestDueYear(localDay, month, day)), 0, offset, why, receipt, true);
    }

    public AnnualTournamentSchedule blocked(Notice why) {
        if (why != Notice.VENUE_UNAVAILABLE && why != Notice.NO_OBSERVER && why != Notice.NO_ELIGIBLE_ENTRANTS
                && why != Notice.COUNTRY_UNAVAILABLE && why != Notice.NATIVE_ADMISSION)
            throw new IllegalArgumentException("Invalid annual admission blocker");
        return eligibleYear == 0 ? this : copy(observedDay, throughYear, eligibleYear, offsetMinutes, why, receipt, true);
    }

    public UUID occurrenceId() {
        if (eligibleYear == 0) throw new IllegalStateException("No current annual tournament date is eligible");
        return occurrenceId(epoch, venue, eligibleYear);
    }

    public AnnualTournamentSchedule opened(long nativeCycle) {
        var proof = new Receipt(epoch, eligibleYear, observedDay, nativeCycle, occurrenceId());
        return copy(observedDay, eligibleYear, 0, offsetMinutes, Notice.OPENED, proof, true);
    }

    public AnnualTournamentSchedule disabled() {
        return enabled ? copy(observedDay, Math.max(throughYear, latestDueYear(observedDay, month, day)),
                0, offsetMinutes, Notice.DISABLED, receipt, false) : this;
    }

    private AnnualTournamentSchedule copy(long observed, long through, long eligible, int offset,
            Notice why, Receipt proof, boolean active) {
        return new AnnualTournamentSchedule(venue, active, calendarVersion, month, day, rules, epoch,
                offset, observed, through, eligible, why, proof);
    }

    public String dateText() { return Month.of(month).name().toLowerCase(java.util.Locale.ROOT) + " " + day; }

    public static UUID occurrenceId(UUID epoch, UUID venue, long year) {
        return UUID.nameUUIDFromBytes(("huntersgates:annual-tournament:v1:" + epoch + ":" + venue + ":" + year)
                .getBytes(StandardCharsets.UTF_8));
    }

    private static boolean onDate(long localDay, int month, int day) {
        var date = CivilCalendar.fromCivilDay(localDay);
        return date.month().getValue() == month && date.dayOfMonth() == day;
    }

    private static boolean pendingNotice(Notice notice) {
        return notice == Notice.PENDING || notice == Notice.VENUE_UNAVAILABLE || notice == Notice.NO_OBSERVER
                || notice == Notice.NO_ELIGIBLE_ENTRANTS || notice == Notice.COUNTRY_UNAVAILABLE || notice == Notice.NATIVE_ADMISSION;
    }

    private static long latestDueYear(long localDay, int month, int day) {
        if (month < 1 || month > 12 || day < 1 || day > Month.of(month).length(false))
            throw new IllegalArgumentException("Choose a valid month/day in the 365-day calendar; February has 28 days");
        if (localDay < 0) return 0;
        var date = CivilCalendar.fromCivilDay(localDay);
        return date.year() - (date.month().getValue() < month || date.month().getValue() == month && date.dayOfMonth() < day ? 1 : 0);
    }
}
