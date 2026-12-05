package com.huntersandgates.progression;

import com.huntersandgates.progression.NativeEpicPhysicalMath.Calculator;
import com.huntersandgates.progression.NativeEpicPhysicalMath.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeEpicPhysicalMathTest {
    private static Component power(double log2) { return new Component(true, true, log2); }
    private static Calculator multiply(float value) { return new Calculator(Float.NaN, 0, value); }
    private static float damage(Component component) {
        var result = NativeEpicPhysicalMath.combine(0, component);
        assertTrue(result.supported()); return result.damage();
    }

    @Test void originalAttributeShareLeavesItemContributionInTheNativeBaseline() {
        var additional = NativeEpicPhysicalMath.recovered(10, 100, 30, 1, 0);
        assertEquals(3F, damage(additional));
        assertEquals(13F, NativeEpicPhysicalMath.combine(10, additional).damage());
    }

    @Test void nativeBaselineCanUnderflowWhileTheRelativeAdditionalComponentSurvives() {
        assertEquals(0F, (float) Math.scalb(16D, -500));
        assertEquals(8F, damage(NativeEpicPhysicalMath.recovered(16, 100, 50, 500, 500)));
    }

    @Test void equalLargeScalesCancelBeforeNativeFloatConversion() {
        assertEquals(16F, damage(NativeEpicPhysicalMath.recovered(16, 100, 100, 10_000, 10_000)));
    }

    @Test void tinyPositiveExcessDoesNotDisappearThroughSubtractionCancellation() {
        double exponent = 1e-12;
        float expected = (float) (10 * Math.expm1(exponent * Math.log(2)));
        assertEquals(expected, damage(NativeEpicPhysicalMath.recovered(10, 100, 100, exponent, 0)));
    }

    @Test void smallestPositiveExponentRemainsAValidLogComponent() {
        var additional = NativeEpicPhysicalMath.recovered(10, 100, 100, Double.MIN_VALUE, 0);
        assertTrue(additional.supported()); assertTrue(additional.positive());
        assertEquals(0F, damage(additional));
    }

    @Test void zeroExcessOrNoAttributePartDoesNotAlterOriginalSignedZero() {
        assertEquals(Component.ZERO, NativeEpicPhysicalMath.recovered(10, 100, 100, 0, 0));
        assertEquals(Component.ZERO, NativeEpicPhysicalMath.recovered(10, 100, 0, 3, 0));
        float result = NativeEpicPhysicalMath.combine(-0F, Component.ZERO).damage();
        assertEquals(Float.floatToRawIntBits(-0F), Float.floatToRawIntBits(result));
    }

    @Test void nativeFloatAdditionRoundingIsMatchedBeforeTransport() {
        var actual = new Calculator(Float.NaN, 1, 2);
        float input = 16_777_216F;
        float observed = (input + 1F) * 2F;
        assertEquals(8F, damage(NativeEpicPhysicalMath.calculator(power(2), actual, input, observed)));
        assertFalse(NativeEpicPhysicalMath.calculator(power(2), actual, input, Math.nextUp(observed)).supported());
    }

    @Test void baseSetterErasesTheInputComponentBeforeBothSourceAndExtras() {
        var base = NativeEpicPhysicalMath.calculator(power(10), new Calculator(5, 2, 3), 1, 21);
        assertEquals(Component.ZERO, base);
        var source = NativeEpicPhysicalMath.calculator(base, multiply(4), 21, 84);
        var sweeping = NativeEpicPhysicalMath.multiply(base, .75F);
        assertEquals(84F, NativeEpicPhysicalMath.combine(84, NativeEpicPhysicalMath.add(source, sweeping)).damage());
    }

    @Test void sourceSetterErasesOnlyItsBranchAndNotTheNativeExtraInput() {
        var base = power(3);
        var main = NativeEpicPhysicalMath.calculator(base, new Calculator(5, 1, 2), 3, 12);
        var sweeping = NativeEpicPhysicalMath.multiply(base, .5F);
        assertEquals(Component.ZERO, main);
        assertEquals(17.5F, NativeEpicPhysicalMath.combine(13.5F, NativeEpicPhysicalMath.add(main, sweeping)).damage());
    }

    @Test void originalFlatTermsAndTwoActualDerivativesRemainSeparate() {
        var recovered = NativeEpicPhysicalMath.recovered(16, 100, 50, 500, 500);
        var base = NativeEpicPhysicalMath.calculator(recovered, new Calculator(Float.NaN, 2, 3), 0, 6);
        var main = NativeEpicPhysicalMath.calculator(base, new Calculator(Float.NaN, 3, 2), 6, 18);
        var extra = NativeEpicPhysicalMath.multiply(base, .5F);
        assertEquals(81F, NativeEpicPhysicalMath.combine(21, NativeEpicPhysicalMath.add(main, extra)).damage());
    }

    @Test void actualZeroMultiplierIsAnHonestErasure() {
        assertEquals(Component.ZERO, NativeEpicPhysicalMath.calculator(power(10_000), multiply(0), 2, 0));
    }

    @Test void negativeNativeMultiplierCannotBeReinterpretedAsPositiveProgression() {
        assertFalse(NativeEpicPhysicalMath.calculator(power(3), new Calculator(Float.NaN, -3, -2), 2, 2).supported());
        assertFalse(NativeEpicPhysicalMath.multiply(power(3), -1).supported());
    }

    @Test void unknownOrNonfiniteCalculatorFieldsPreserveRefusal() {
        for (Calculator calculator : new Calculator[] {
                new Calculator(Float.POSITIVE_INFINITY, 0, 1), new Calculator(Float.NEGATIVE_INFINITY, 0, 1),
                new Calculator(Float.NaN, Float.NaN, 1), new Calculator(Float.NaN, 0, Float.NaN),
                new Calculator(Float.NaN, 0, Float.POSITIVE_INFINITY) })
            assertFalse(NativeEpicPhysicalMath.calculator(power(1), calculator, 2, 2).supported());
    }

    @Test void aDifferentActualCalculatorResultIsNotAcceptedByApproximation() {
        assertFalse(NativeEpicPhysicalMath.calculator(power(1), multiply(1), 2, Math.nextDown(2F)).supported());
        assertFalse(NativeEpicPhysicalMath.calculator(power(1), multiply(0), 2, -0F).supported());
    }

    @Test void actualSharedBaselineRequiresRawBitsIncludingSignedZero() {
        assertTrue(NativeEpicPhysicalMath.unchangedBaseline(0, 0));
        assertFalse(NativeEpicPhysicalMath.unchangedBaseline(0, -0F));
        assertFalse(NativeEpicPhysicalMath.unchangedBaseline(1, Math.nextUp(1F)));
        assertFalse(NativeEpicPhysicalMath.unchangedBaseline(Float.NaN, Float.NaN));
    }

    @Test void originalResultAboveTheContinuationEnvelopeIsNeverLowered() {
        for (float original : new float[] { Math.nextUp(NativeEpicPhysicalMath.MAX_FINAL_DAMAGE), Float.MAX_VALUE }) {
            var result = NativeEpicPhysicalMath.combine(original, power(10_000));
            assertFalse(result.supported()); assertEquals(original, result.damage());
        }
    }

    @Test void aNewComponentAboveTheEnvelopeUsesTheEstablishedFiniteLimit() {
        var result = NativeEpicPhysicalMath.combine(1, power(10_000));
        assertTrue(result.supported()); assertEquals(NativeEpicPhysicalMath.MAX_FINAL_DAMAGE, result.damage());
    }

    @Test void originalNonfiniteAndNegativeDamageRetainsItsExactRawBits() {
        for (int bits : new int[] { 0x7fc01234, 0x7f800000, 0xff800000, Float.floatToRawIntBits(-2F) }) {
            var result = NativeEpicPhysicalMath.combine(Float.intBitsToFloat(bits), power(10));
            assertFalse(result.supported()); assertEquals(bits, Float.floatToRawIntBits(result.damage()));
        }
    }

    @Test void belowHalfTheSmallestFloatRoundsToZero() {
        assertEquals(0, Float.floatToRawIntBits(damage(power(Math.nextDown(-150D)))));
    }

    @Test void exactHalfTheSmallestFloatUsesNativeTiesToEven() {
        assertEquals(0, Float.floatToRawIntBits(damage(power(-150))));
    }

    @Test void aboveHalfTheSmallestFloatRoundsToTheSmallestFloat() {
        assertEquals(1, Float.floatToRawIntBits(damage(power(Math.nextUp(-150D)))));
    }

    @Test void representableRoundedSubnormalIsNotPrematurelyDiscarded() {
        assertEquals(Float.MIN_VALUE, damage(power(-149.5)));
    }

    @Test void twoSubthresholdComponentsCanTogetherReachARepresentableFloat() {
        assertEquals(Float.MIN_VALUE, damage(NativeEpicPhysicalMath.add(power(-150), power(-150))));
    }

    @Test void tinyAdditionalValueCannotRoundTheAlreadyNativeBaselineDown() {
        float baseline = Math.nextUp(1F);
        assertEquals(baseline, NativeEpicPhysicalMath.combine(baseline, power(-1_000)).damage());
    }

    @Test void negativeOrUnknownAttributeDecompositionCannotCreateDamage() {
        for (double part : new double[] { -1, 101, Double.NaN, Double.POSITIVE_INFINITY })
            assertFalse(NativeEpicPhysicalMath.recovered(10, 100, part, 2, 1).supported());
        assertFalse(NativeEpicPhysicalMath.recovered(0, 100, 30, 2, 1).supported());
        assertFalse(NativeEpicPhysicalMath.recovered(10, -100, 30, 2, 1).supported());
    }

    @Test void anUnsupportedExtraCannotBeHiddenBehindAValidMainBranch() {
        assertFalse(NativeEpicPhysicalMath.add(power(4), Component.UNSUPPORTED).supported());
        var result = NativeEpicPhysicalMath.combine(8, Component.UNSUPPORTED);
        assertFalse(result.supported()); assertEquals(8, result.damage());
    }

    @Test void zeroDerivativeDoesNotManufactureAnUnsupportedLogValue() {
        assertEquals(Component.ZERO, NativeEpicPhysicalMath.multiply(power(-Double.MAX_VALUE), 0));
        assertEquals(Component.ZERO, NativeEpicPhysicalMath.add(Component.ZERO, Component.ZERO));
    }
}
