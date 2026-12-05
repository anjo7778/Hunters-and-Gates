package com.huntersandgates.progression;

/**
 * A transported additional physical component, not a replacement native damage
 * calculator. All inputs are observations of one original native invocation.
 */
public final class NativeEpicPhysicalMath {
    public static final float MAX_FINAL_DAMAGE = Float.MAX_VALUE / 4F;
    private static final double LN_TWO = Math.log(2);
    private static final double MAX_DAMAGE_LOG = log2(MAX_FINAL_DAMAGE);

    /** Zero and unsupported are distinct; a setter may legitimately erase a component. */
    public record Component(boolean supported, boolean positive, double log2) {
        public static final Component ZERO = new Component(true, false, 0);
        public static final Component UNSUPPORTED = new Component(false, false, 0);
        public Component {
            if (!Double.isFinite(log2) || !positive && log2 != 0 || positive && !supported)
                throw new IllegalArgumentException("Invalid observed physical component");
        }
    }

    /** These are the exact actual fields of the pinned original calculator. */
    public record Calculator(float setter, float addition, float multiplier) {}
    public record Result(boolean supported, float damage) {}

    /**
     * C * attribute/total * (2^excess - 1) * 2^-durability. Subtract the two
     * large exponents before exponentiation; the original rounded baseline can
     * be zero while this additional component is still representable.
     */
    public static Component recovered(float sharedInput, float hurtInput, double attributePart,
                                      double excess, double durability) {
        if (!positiveFinite(sharedInput) || !positiveFinite(hurtInput)
                || !Double.isFinite(attributePart) || attributePart < 0 || attributePart > hurtInput
                || !Double.isFinite(excess) || excess < 0 || !Double.isFinite(durability) || durability < 0)
            return Component.UNSUPPORTED;
        if (excess == 0 || attributePart == 0) return Component.ZERO;
        // log2(1 - 2^-excess), avoiding cancellation for a small excess.
        double correction;
        if (excess < 1e-8) {
            double x = excess * LN_TWO;
            correction = log2(excess) + log2(LN_TWO) - excess
                    + (x == 0 ? 0 : Math.log(Math.expm1(x) / x) / LN_TWO);
        } else {
            correction = Math.log(-Math.expm1(-excess * LN_TWO)) / LN_TWO;
        }
        double value = excess - durability + log2(sharedInput) + log2(attributePart)
                - log2(hurtInput) + correction;
        return Double.isFinite(value) ? new Component(true, true, value) : Component.UNSUPPORTED;
    }

    /**
     * Match the pinned float operation before transporting its derivative.
     * Native getters/listeners are never replayed to obtain these arguments.
     */
    public static Component calculator(Component input, Calculator fields, float nativeInput, float nativeResult) {
        if (input == null || fields == null || !input.supported()
                || !Float.isFinite(nativeInput) || nativeInput < 0
                || !Float.isFinite(nativeResult) || nativeResult < 0
                || !Float.isFinite(fields.addition()) || !Float.isFinite(fields.multiplier()) || fields.multiplier() < 0
                || !Float.isNaN(fields.setter()) && !Float.isFinite(fields.setter())) return Component.UNSUPPORTED;
        float selected = Float.isNaN(fields.setter()) ? nativeInput : fields.setter();
        float expected = (selected + fields.addition()) * fields.multiplier();
        if (!Float.isFinite(expected) || !sameBits(expected, nativeResult)) return Component.UNSUPPORTED;
        if (!Float.isNaN(fields.setter())) return Component.ZERO;
        return multiply(input, fields.multiplier());
    }

    /** A known extra is admitted only with its actually observed finite nonnegative coefficient. */
    public static Component multiply(Component value, float multiplier) {
        if (value == null || !value.supported() || !Float.isFinite(multiplier) || multiplier < 0)
            return Component.UNSUPPORTED;
        if (!value.positive() || multiplier == 0) return Component.ZERO;
        double result = value.log2() + log2(multiplier);
        return Double.isFinite(result) ? new Component(true, true, result) : Component.UNSUPPORTED;
    }

    public static Component add(Component first, Component second) {
        if (first == null || second == null || !first.supported() || !second.supported()) return Component.UNSUPPORTED;
        if (!first.positive()) return second;
        if (!second.positive()) return first;
        double value = logSum(first.log2(), second.log2());
        return Double.isFinite(value) ? new Component(true, true, value) : Component.UNSUPPORTED;
    }

    /** Preserve every native result outside the established finite envelope. */
    public static Result combine(float nativeResult, Component additional) {
        if (additional == null || !additional.supported() || !Float.isFinite(nativeResult)
                || nativeResult < 0 || nativeResult > MAX_FINAL_DAMAGE) return new Result(false, nativeResult);
        if (!additional.positive()) return new Result(true, nativeResult);
        double value = nativeResult > 0 ? logSum(log2(nativeResult), additional.log2()) : additional.log2();
        if (!Double.isFinite(value)) return new Result(false, nativeResult);
        // Use the actual cast for subnormal rounding: a value above half the
        // smallest positive float still rounds to Float.MIN_VALUE.
        float result = value >= MAX_DAMAGE_LOG ? MAX_FINAL_DAMAGE : (float) Math.pow(2, value);
        // Log-space rounding must not reduce the original already-settled baseline.
        return new Result(true, Math.max(nativeResult, result));
    }

    /** A changed amount at the actual later native hook invalidates the captured baseline. */
    public static boolean unchangedBaseline(float captured, float entering) {
        return Float.isFinite(captured) && captured >= 0 && Float.isFinite(entering)
                && entering >= 0 && sameBits(captured, entering);
    }

    public static boolean sameBits(float first, float second) {
        return Float.floatToRawIntBits(first) == Float.floatToRawIntBits(second);
    }

    private static boolean positiveFinite(float value) { return Float.isFinite(value) && value > 0; }
    private static double log2(double positive) { return Math.log(positive) / LN_TWO; }
    private static double logSum(double first, double second) {
        double greatest = Math.max(first, second);
        return greatest + Math.log1p(Math.pow(2, -Math.abs(first - second))) / LN_TWO;
    }
    private NativeEpicPhysicalMath() {}
}
