package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure stopped-world interval accounting. A proposal is not a journal receipt,
 * clock edit, domain transaction or permission to apply offline gameplay.
 * The future persistence owner must save the departure and proposal exactly
 * once before applying any reviewed domain batch.
 */
public final class OfflineCalendarAdmission {
    public static final int VERSION = 1;
    private static final long NANOS_PER_NATIVE_TICK = 50_000_000L;
    private static final long NATIVE_TICKS_PER_SECOND = 20L;
    private static final BigInteger UNITS = BigInteger.valueOf(CalendarPosition.SOLAR_UNITS_PER_DAY);

    /** The ID and policy belong to the stop, never to a later login or config edit. */
    public record Departure(UUID operationId, Instant stoppedAt, UUID clockEpoch,
                            long settingsRevision, CalendarPosition position,
                            LivingTimeSettings settings, OfflineProgressionPolicy policy) {
        public Departure {
            Objects.requireNonNull(operationId, "operationId");
            Objects.requireNonNull(stoppedAt, "stoppedAt");
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(settings, "settings");
            Objects.requireNonNull(policy, "policy");
            if (settingsRevision < 0) throw new IllegalArgumentException("Negative clock revision");
            if (policy.mode() != OfflineProgressionPolicy.Mode.DISABLED
                    && (!settings.enabled() || clockEpoch == null))
                throw new IllegalArgumentException("Enabled offline accounting requires an active clock epoch");
        }
    }

    /** The excluded tail is final accounting, not credit for another login. */
    public record Proposal(Departure departure, Instant observedAt, long observedNativeTicks,
                           long admittedNativeTicks, long excludedNativeTicks,
                           long excludedSubTickNanos, CalendarPosition proposedEnd) {
        public Proposal {
            Objects.requireNonNull(departure, "departure");
            Objects.requireNonNull(observedAt, "observedAt");
            Objects.requireNonNull(proposedEnd, "proposedEnd");
            if (observedAt.isBefore(departure.stoppedAt()) || observedNativeTicks < 0
                    || admittedNativeTicks < 0 || excludedNativeTicks < 0
                    || admittedNativeTicks > observedNativeTicks
                    || excludedNativeTicks != observedNativeTicks - admittedNativeTicks
                    || excludedSubTickNanos < 0 || excludedSubTickNanos >= NANOS_PER_NATIVE_TICK)
                throw new IllegalArgumentException("Invalid offline interval accounting");
        }
        public boolean hasAdmittedTime() { return admittedNativeTicks > 0; }
    }

    /** Pure, deterministic for the same saved departure and first return observation. */
    public static Proposal propose(Departure departure, Instant observedAt) {
        Objects.requireNonNull(departure, "departure");
        Objects.requireNonNull(observedAt, "observedAt");
        if (observedAt.isBefore(departure.stoppedAt()))
            throw new IllegalArgumentException("Host clock moved backward during the stopped interval");

        Duration gap = Duration.between(departure.stoppedAt(), observedAt);
        long observedTicks = Math.addExact(Math.multiplyExact(gap.getSeconds(), NATIVE_TICKS_PER_SECOND),
                gap.getNano() / NANOS_PER_NATIVE_TICK);
        long remainder = gap.getNano() % NANOS_PER_NATIVE_TICK;
        CalendarPosition start = departure.position();
        long admitted = 0;
        CalendarPosition end = start;

        if (departure.policy().mode() != OfflineProgressionPolicy.Mode.DISABLED && observedTicks > 0) {
            LivingTimeSettings settings = departure.settings();
            BigDecimal cap = departure.policy().maximumCalendarDays();
            // Reject an unsupported date/fraction instead of wrapping, inventing a
            // later epoch, or interpreting a representation error as a policy cap.
            CalendarPosition uncappedEnd = start.advance(observedTicks, settings);
            if (withinCap(start, uncappedEnd, cap)) {
                admitted = observedTicks;
                end = uncappedEnd;
            } else {
                // CalendarPosition.advance reduces whole cycles arithmetically.
                // At most 63 probes, independent of the number of absent days.
                long lo = 0, hi = observedTicks;
                while (lo < hi) {
                    long distance = hi - lo;
                    long mid = lo + distance / 2 + distance % 2;
                    if (withinCap(start, start.advance(mid, settings), cap)) lo = mid;
                    else hi = mid - 1;
                }
                admitted = lo;
                end = start.advance(admitted, settings);
            }
        }

        return new Proposal(departure, observedAt, observedTicks, admitted,
                observedTicks - admitted, remainder, end);
    }

    /** Compare exact rational solar displacement, not rounded native time or average hours. */
    private static boolean withinCap(CalendarPosition start, CalendarPosition end, BigDecimal cap) {
        BigInteger common = start.denominator().multiply(end.denominator());
        BigInteger whole = BigInteger.valueOf(end.solarDay() - start.solarDay()).multiply(UNITS)
                .add(BigInteger.valueOf(end.phase().start() - start.phase().start()));
        BigInteger delta = whole.multiply(common)
                .add(end.numerator().multiply(BigInteger.valueOf(end.phase().span())).multiply(start.denominator()))
                .subtract(start.numerator().multiply(BigInteger.valueOf(start.phase().span())).multiply(end.denominator()));
        BigDecimal limit = cap.multiply(new BigDecimal(UNITS)).multiply(new BigDecimal(common));
        return new BigDecimal(delta).compareTo(limit) <= 0;
    }

    private OfflineCalendarAdmission() {}
}
