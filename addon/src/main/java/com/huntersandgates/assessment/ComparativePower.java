package com.huntersandgates.assessment;

import java.util.Collections;
import java.util.EnumSet;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Alpha 2.1 provisional personal comparison scale shared by Hunters and monsters.
 * Supply an existing rating or a witnessed estimate. Never use a licence, level,
 * potential, Gate threat or team requirement as this input. No admission decisions.
 */
public final class ComparativePower {
    public static final int VERSION = 1;

    public enum Band {
        E(1), D(200), C(500), B(1_000), A(2_500), S(5_000),
        SS(13_000), SSS(34_000), EX(90_000), X(240_000);

        private final long minimum;
        Band(long minimum) { this.minimum = minimum; }
        public long minimum() { return minimum; }
    }

    public enum State {
        UNKNOWN, NONCOMBAT, UNMEASURABLE, INVALID, ZERO, POINT, INTERVAL, LOWER_BOUND
    }

    private final State state;
    private final OptionalLong minimum;
    private final OptionalLong maximum;
    private final Set<Band> possibleBands;

    private ComparativePower(State state, OptionalLong minimum, OptionalLong maximum) {
        this.state = state;
        this.minimum = minimum;
        this.maximum = maximum;
        var bands = EnumSet.noneOf(Band.class);
        if (minimum.isPresent()) {
            // Inclusive endpoints. Compare against the next start without adding
            // one to the reading, including at Long.MAX_VALUE and open-ended X.
            Band[] order = Band.values();
            for (int i = 0; i < order.length; i++) {
                if (maximum.isPresent() && maximum.getAsLong() < order[i].minimum) break;
                if (i + 1 == order.length || minimum.getAsLong() < order[i + 1].minimum)
                    bands.add(order[i]);
            }
        }
        possibleBands = Collections.unmodifiableSet(bands);
    }

    private static ComparativePower absent(State state) {
        return new ComparativePower(state, OptionalLong.empty(), OptionalLong.empty());
    }

    public static ComparativePower unknown() { return absent(State.UNKNOWN); }
    public static ComparativePower noncombat() { return absent(State.NONCOMBAT); }
    public static ComparativePower unmeasurable() { return absent(State.UNMEASURABLE); }

    /** Preserve the native long unchanged. Zero has no positive band. */
    public static ComparativePower of(long value) { return between(value, value); }

    /** Refuse fractional, infinite, negative and potentially rounded integer input. */
    public static ComparativePower fromDouble(double value) {
        if (!Double.isFinite(value) || value < 0 || value >= 0x1.0p53 || value != Math.rint(value))
            return absent(State.INVALID);
        return of((long) value);
    }

    public static ComparativePower between(long low, long high) {
        if (low < 0 || high < low) return absent(State.INVALID);
        State state = low != high ? State.INTERVAL : low == 0 ? State.ZERO : State.POINT;
        return new ComparativePower(state, OptionalLong.of(low), OptionalLong.of(high));
    }

    /** The instrument established this floor only. No synthetic ceiling. */
    public static ComparativePower atLeast(long low) {
        if (low <= 0) return absent(State.INVALID);
        return new ComparativePower(State.LOWER_BOUND, OptionalLong.of(low), OptionalLong.empty());
    }

    public int version() { return VERSION; }
    public State state() { return state; }
    public OptionalLong minimum() { return minimum; }
    public OptionalLong maximum() { return maximum; }
    public Set<Band> possibleBands() { return possibleBands; }
    public boolean includesZero() { return minimum.isPresent() && minimum.getAsLong() == 0; }
}
