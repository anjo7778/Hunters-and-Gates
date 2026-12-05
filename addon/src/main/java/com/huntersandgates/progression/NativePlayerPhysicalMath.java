package com.huntersandgates.progression;

import com.huntersandgates.society.EvolutionCombatMath;

/** Finite relative projection; owns no native stat, XP, health, mana, or reward balance. */
public final class NativePlayerPhysicalMath {
    public record Projection(boolean supported, double excessLog2) {
        public static final Projection IDENTITY = new Projection(true, 0);
        public static final Projection UNSUPPORTED = new Projection(false, 0);
        public Projection {
            if (!Double.isFinite(excessLog2) || excessLog2 < 0 || !supported && excessLog2 != 0)
                throw new IllegalArgumentException("Invalid physical projection");
        }
    }

    /** Observe the actual native sanitization result, including the real modifier pipeline and range. */
    public static Projection attribute(double unsanitized, double sanitized) {
        if (!Double.isFinite(unsanitized) || !Double.isFinite(sanitized) || unsanitized <= 0 || sanitized <= 0)
            return Projection.UNSUPPORTED;
        // Both native consumers store/use the sanitized attribute as a float.
        // A provider widening the attribute range cannot make an infinite
        // native health or hit carrier a supported continuation boundary.
        float carrier = (float) sanitized;
        if (!Float.isFinite(carrier) || carrier <= 0) return Projection.UNSUPPORTED;
        if (unsanitized <= sanitized) return Projection.IDENTITY;
        return new Projection(true, Math.max(0, EvolutionCombatMath.log2(unsanitized)
                - EvolutionCombatMath.log2(sanitized)));
    }

    /**
     * Form the ratio at the original hurt input: restore its attack-attribute
     * share while retaining the input's item/enchantment/sweep remainder.
     * The shared Pre-stage normalizer later scales its then-current damage;
     * it cannot infer separate additions or nonlinear reductions made between
     * that input and the native Pre event. Final health remains native-owned.
     */
    public static Projection physicalOutput(float nativeTotal, double nativeAttributePart, double attributeExcessLog2) {
        if (!Float.isFinite(nativeTotal) || nativeTotal <= 0 || !Double.isFinite(nativeAttributePart)
                || nativeAttributePart < 0 || nativeAttributePart > nativeTotal
                || !Double.isFinite(attributeExcessLog2) || attributeExcessLog2 < 0)
            return Projection.UNSUPPORTED;
        if (attributeExcessLog2 == 0 || nativeAttributePart == 0) return Projection.IDENTITY;
        double remainder = (double) nativeTotal - nativeAttributePart;
        double continuedPart = EvolutionCombatMath.log2(nativeAttributePart) + attributeExcessLog2;
        double desired = remainder == 0 ? continuedPart : EvolutionCombatMath.log2Sum(remainder, continuedPart);
        return new Projection(true, Math.max(0, desired - EvolutionCombatMath.log2(nativeTotal)));
    }

    /** Native float operations preserve the observed cooldown/critical component boundary. */
    public static double primaryPart(float cooledAttribute, float criticalMultiplier) {
        if (!Float.isFinite(cooledAttribute) || cooledAttribute < 0
                || !Float.isFinite(criticalMultiplier) || criticalMultiplier < 0) return Double.NaN;
        float value = cooledAttribute * criticalMultiplier;
        return Float.isFinite(value) ? value : Double.NaN;
    }

    /** Vanilla sweep uses its real sweeping ratio and its later native cooldown factor. */
    public static double sweepPart(float cooledAttribute, float criticalMultiplier,
                                   float sweepingRatio, float attackStrength) {
        double primary = primaryPart(cooledAttribute, criticalMultiplier);
        if (!Double.isFinite(primary) || !Float.isFinite(sweepingRatio) || sweepingRatio < 0
                || !Float.isFinite(attackStrength) || attackStrength < 0 || attackStrength > 1) return Double.NaN;
        float value = (float) primary * sweepingRatio;
        value *= attackStrength;
        return Float.isFinite(value) ? value : Double.NaN;
    }

    private NativePlayerPhysicalMath() {}
}
