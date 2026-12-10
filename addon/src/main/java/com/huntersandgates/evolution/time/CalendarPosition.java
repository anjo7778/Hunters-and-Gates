package com.huntersandgates.evolution.time;

import java.math.BigInteger;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Exact, immutable solar position. Fraction is normalized phase progress, so a
 * duration edit preserves position without reinterpreting an elapsed tick.
 * Arithmetic is bounded by value size and at most one cycle of phase transitions.
 */
public record CalendarPosition(long solarDay, CalendarPhase phase,
                               BigInteger numerator, BigInteger denominator) {
    public static final long SOLAR_UNITS_PER_DAY = 24_000;
    public static final long MAX_SOLAR_DAY = (Long.MAX_VALUE - SOLAR_UNITS_PER_DAY) / SOLAR_UNITS_PER_DAY;
    public static final int MAX_FRACTION_BITS = 256;

    public CalendarPosition {
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(numerator, "numerator");
        Objects.requireNonNull(denominator, "denominator");
        if (solarDay < 0 || solarDay > MAX_SOLAR_DAY || numerator.signum() < 0
                || denominator.signum() <= 0 || numerator.compareTo(denominator) >= 0
                || numerator.bitLength() > MAX_FRACTION_BITS * 2 + 64 || denominator.bitLength() > MAX_FRACTION_BITS * 2 + 64)
            throw new IllegalArgumentException("Unsupported calendar position");
        BigInteger gcd = numerator.gcd(denominator);
        numerator = numerator.divide(gcd); denominator = denominator.divide(gcd);
        if (numerator.bitLength() > MAX_FRACTION_BITS || denominator.bitLength() > MAX_FRACTION_BITS)
            throw new IllegalArgumentException("Calendar fraction range exhausted");
    }

    public static CalendarPosition fromNativeDayTime(long nativeDayTime) {
        if (nativeDayTime < 0) throw new IllegalArgumentException("Negative native day time");
        int unit = (int) (nativeDayTime % SOLAR_UNITS_PER_DAY);
        CalendarPhase phase = CalendarPhase.at(unit);
        return new CalendarPosition(nativeDayTime / SOLAR_UNITS_PER_DAY, phase,
                BigInteger.valueOf(unit - phase.start()), BigInteger.valueOf(phase.span()));
    }

    /** Preserve the exact binary float supplied by the pinned native fractional clock. */
    public static CalendarPosition fromNativeTime(long nativeDayTime, float nativeFraction) {
        if (!Float.isFinite(nativeFraction) || nativeFraction < 0 || nativeFraction >= 1)
            throw new IllegalArgumentException("Invalid native solar fraction");
        var integral = fromNativeDayTime(nativeDayTime);
        BigDecimal value = new BigDecimal((double) nativeFraction);
        BigInteger scale = BigInteger.TEN.pow(value.scale());
        long offset = nativeDayTime % SOLAR_UNITS_PER_DAY - integral.phase().start();
        return new CalendarPosition(integral.solarDay(), integral.phase(),
                BigInteger.valueOf(offset).multiply(scale).add(value.unscaledValue()),
                scale.multiply(BigInteger.valueOf(integral.phase().span())));
    }

    /** Fraction of one solar unit, projected into the existing NeoForge clock. */
    public float nativeFraction() {
        BigInteger remainder = numerator.multiply(BigInteger.valueOf(phase.span())).remainder(denominator);
        float value = (float) (remainder.doubleValue() / denominator.doubleValue());
        return Math.min(Math.nextDown(1.0f), value);
    }

    public float nativeRate(LivingTimeSettings settings) {
        return (float) phase.span() / settings.durationTicks(phase);
    }

    /** Native projection only. Fractional units remain retained in this record. */
    public long nativeDayTime() {
        long offset = numerator.multiply(BigInteger.valueOf(phase.span())).divide(denominator).longValueExact();
        return Math.addExact(Math.multiplyExact(solarDay, SOLAR_UNITS_PER_DAY), phase.start() + offset);
    }

    public long civilDay() {
        return solarDay + (nativeDayTime() % SOLAR_UNITS_PER_DAY >= 18_000 ? 1 : 0);
    }

    /** 00:00 is zero; this is a clock display, not a choice of calendar/month schema. */
    public int civilMinute() {
        return (int) (((nativeDayTime() % SOLAR_UNITS_PER_DAY + 6_000) % SOLAR_UNITS_PER_DAY) * 60 / 1_000);
    }

    /** Native simulation quanta to the next occurrence of a phase; at most one fractional quantum past it. */
    public long ticksUntilNext(CalendarPhase target, LivingTimeSettings settings) {
        Objects.requireNonNull(target); Objects.requireNonNull(settings);
        BigInteger ticks = denominator.subtract(numerator).multiply(BigInteger.valueOf(settings.durationTicks(phase)));
        CalendarPhase current = phase.next();
        while (current != target) {
            ticks = ticks.add(denominator.multiply(BigInteger.valueOf(settings.durationTicks(current))));
            current = current.next();
        }
        return ticks.add(denominator).subtract(BigInteger.ONE).divide(denominator).longValueExact();
    }

    public CalendarPosition advance(long completedTicks, LivingTimeSettings settings) {
        Objects.requireNonNull(settings, "settings");
        if (completedTicks < 0) throw new IllegalArgumentException("Negative calendar advance");
        if (completedTicks == 0) return this;
        Fraction remaining = Fraction.of(completedTicks);
        Fraction progress = new Fraction(numerator, denominator);
        long day = solarDay;
        CalendarPhase current = phase;
        Fraction untilBoundary = Fraction.ONE.subtract(progress).multiply(settings.durationTicks(current));
        if (remaining.compareTo(untilBoundary) < 0) {
            Fraction next = progress.add(remaining.divide(settings.durationTicks(current)));
            return new CalendarPosition(day, current, next.n, next.d);
        }
        remaining = remaining.subtract(untilBoundary);
        current = current.next();
        if (current == CalendarPhase.DAYLIGHT) day = Math.addExact(day, 1);

        // Whole cycles from any phase boundary have the same duration. Avoid a
        // loop per tick/day even for a very large explicit domain calculation.
        BigInteger cycles = remaining.n.divide(remaining.d.multiply(BigInteger.valueOf(settings.cycleTicks())));
        day = Math.addExact(day, cycles.longValueExact());
        remaining = remaining.subtract(new Fraction(cycles.multiply(BigInteger.valueOf(settings.cycleTicks())), BigInteger.ONE));
        for (int transitions = 0; transitions < CalendarPhase.values().length; transitions++) {
            Fraction duration = Fraction.of(settings.durationTicks(current));
            if (remaining.compareTo(duration) < 0) {
                Fraction next = remaining.divide(settings.durationTicks(current));
                return new CalendarPosition(day, current, next.n, next.d);
            }
            remaining = remaining.subtract(duration);
            current = current.next();
            if (current == CalendarPhase.DAYLIGHT) day = Math.addExact(day, 1);
        }
        throw new IllegalStateException("Calendar phase reduction failed");
    }

    /** Local exact arithmetic; persistent fractions are range-checked above. */
    private record Fraction(BigInteger n, BigInteger d) implements Comparable<Fraction> {
        static final Fraction ONE = of(1);
        Fraction {
            if (n.signum() < 0 || d.signum() <= 0) throw new IllegalArgumentException("Invalid calendar fraction");
            BigInteger gcd = n.gcd(d); n = n.divide(gcd); d = d.divide(gcd);
        }
        static Fraction of(long value) { return new Fraction(BigInteger.valueOf(value), BigInteger.ONE); }
        Fraction add(Fraction other) { return new Fraction(n.multiply(other.d).add(other.n.multiply(d)), d.multiply(other.d)); }
        Fraction subtract(Fraction other) { return new Fraction(n.multiply(other.d).subtract(other.n.multiply(d)), d.multiply(other.d)); }
        Fraction multiply(long value) { return new Fraction(n.multiply(BigInteger.valueOf(value)), d); }
        Fraction divide(long value) { return new Fraction(n, d.multiply(BigInteger.valueOf(value))); }
        @Override public int compareTo(Fraction other) { return n.multiply(other.d).compareTo(other.n.multiply(d)); }
    }
}
