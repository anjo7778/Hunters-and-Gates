package com.huntersandgates.power;

import java.math.BigDecimal;

/** Bounded arithmetic for original native MP. Owns no balance, reservation or deferred entitlement. */
public final class NativeManaArithmetic {
    public enum Limit {
        NONE, INSUFFICIENT,
        INVALID_INPUT, QUOTE_RANGE, QUOTE_OBSERVATION, QUOTE_CHANGED,
        UNREPRESENTABLE_DEBIT, PAYMENT_CHANGED, OWNER_CHANGED;

        public boolean unsupported() { return this != NONE && this != INSUFFICIENT; }
    }

    public record Quote(int amount, double rounded, Limit limit) {
        public boolean supported() { return limit == Limit.NONE; }
    }

    public record Debit(double after, Limit limit) {
        public boolean supported() { return limit == Limit.NONE; }
    }

    /** Observe the native ceil result before its int narrowing; never replace a valid quote. */
    public static Quote quote(double rounded, int original) {
        if (!Double.isFinite(rounded) || rounded < 0 || rounded != Math.rint(rounded))
            return new Quote(original, rounded, Limit.INVALID_INPUT);
        if (rounded > Integer.MAX_VALUE) return new Quote(original, rounded, Limit.QUOTE_RANGE);
        if (original != (int) rounded) return new Quote(original, rounded, Limit.QUOTE_CHANGED);
        return new Quote(original, rounded, Limit.NONE);
    }

    /** The caller handles original free/creative paths before requesting a positive paid debit. */
    public static Debit debit(double before, int amount) {
        if (!Double.isFinite(before) || before < 0 || amount <= 0)
            return new Debit(before, Limit.INVALID_INPUT);
        if (before < amount) return new Debit(before, Limit.INSUFFICIENT);
        double nativeAfter = Math.max(0, before - amount);
        BigDecimal exact = new BigDecimal(before).subtract(BigDecimal.valueOf(amount));
        if (!Double.isFinite(nativeAfter) || nativeAfter >= before || nativeAfter < 0
                || new BigDecimal(nativeAfter).compareTo(exact) != 0)
            return new Debit(before, Limit.UNREPRESENTABLE_DEBIT);
        return new Debit(nativeAfter, Limit.NONE);
    }

    /** Actual original write bits, not just its returned boolean, establish a paid int receipt. */
    public static boolean paid(Debit expected, double actual) {
        return expected.supported()
                && Double.doubleToRawLongBits(expected.after()) == Double.doubleToRawLongBits(actual);
    }

    private NativeManaArithmetic() {}
}
