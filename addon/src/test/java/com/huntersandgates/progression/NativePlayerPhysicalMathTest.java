package com.huntersandgates.progression;

import com.huntersandgates.society.EvolutionCombatMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativePlayerPhysicalMathTest {
    private static final double EPSILON = 1e-10;

    @Test void unchangedAndNativeLowerClampedAttributesNeverInventExcess() {
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY, NativePlayerPhysicalMath.attribute(128, 128));
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY, NativePlayerPhysicalMath.attribute(.5, 1));
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY, NativePlayerPhysicalMath.attribute(4096, 8192));
    }

    @Test void actualProviderRangeDeterminesTheProjectionWithoutHardcodedNativeLimits() {
        assertEquals(2, NativePlayerPhysicalMath.attribute(4096, 1024).excessLog2(), EPSILON);
        assertEquals(1, NativePlayerPhysicalMath.attribute(4096, 2048).excessLog2(), EPSILON);
        assertEquals(0, NativePlayerPhysicalMath.attribute(4096, 4096).excessLog2(), EPSILON);
    }

    @Test void completeObservedModifierResultAndNativeSuppressionStayAuthoritative() {
        // Actual native order: (base + ADD_VALUE) * (1 + ADD_MULTIPLIED_BASE)
        // then each ADD_MULTIPLIED_TOTAL. The hook observes this result, not a
        // separate guessed raw-stat or weapon formula.
        double modified = (1800 + 400) * (1 + .5) * (1 + .25);
        assertEquals(modified / 2048, Math.pow(2,
                NativePlayerPhysicalMath.attribute(modified, 2048).excessLog2()), EPSILON);
        double suppressed = modified * .1;
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY,
                NativePlayerPhysicalMath.attribute(suppressed, suppressed));
    }

    @Test void nonfiniteOrNonpositiveNativeAttributesAreUnsupported() {
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0, -1}) {
            assertFalse(NativePlayerPhysicalMath.attribute(invalid, 20).supported());
            assertFalse(NativePlayerPhysicalMath.attribute(20, invalid).supported());
        }
    }

    @Test void aWidenedRangeMustStillHaveAFinitePositiveOriginalFloatCarrier() {
        assertFalse(NativePlayerPhysicalMath.attribute(Double.MAX_VALUE, Double.MAX_VALUE).supported());
        assertFalse(NativePlayerPhysicalMath.attribute(1, Double.MIN_VALUE).supported());
        assertTrue(NativePlayerPhysicalMath.attribute(Double.MAX_VALUE, Float.MAX_VALUE).supported());
        assertTrue(NativePlayerPhysicalMath.attribute(Float.MIN_VALUE, Float.MIN_VALUE).supported());
    }

    @Test void primaryRestoresOnlyAttributeDamageAndRetainsUnchangedNativeExtras() {
        var projection = NativePlayerPhysicalMath.physicalOutput(25, 20, 1);
        assertTrue(projection.supported());
        assertEquals(45, 25 * Math.pow(2, projection.excessLog2()), EPSILON);
        assertNotEquals(50, 25 * Math.pow(2, projection.excessLog2()));
    }

    @Test void nativeCriticalAndCooldownApplyToTheObservedAttributeComponentOnce() {
        double part = NativePlayerPhysicalMath.primaryPart(80 * (.2F + .5F * .5F * .8F), 1.5F);
        assertEquals(48, part);
        // Original total contains an item bonus of four, also crit, and an
        // enchantment extra of two. Those eight points stay unscaled.
        var projection = NativePlayerPhysicalMath.physicalOutput(56, part, 2);
        assertEquals(200, 56 * Math.pow(2, projection.excessLog2()), EPSILON);
    }

    @Test void sweepRetainsItsNativeFlatOneAndOtherExtras() {
        double part = NativePlayerPhysicalMath.sweepPart(100, 1.5F, .25F, .8F);
        assertEquals(30, part);
        var projection = NativePlayerPhysicalMath.physicalOutput(35, part, 1);
        assertEquals(65, 35 * Math.pow(2, projection.excessLog2()), EPSILON);
    }

    @Test void sweepWithoutAnAttributeShareCannotReceiveAnAttackMultiplier() {
        assertEquals(0, NativePlayerPhysicalMath.sweepPart(100, 1, 0, 1));
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY,
                NativePlayerPhysicalMath.physicalOutput(9, 0, 1000));
    }

    @Test void unchangedAttributePreservesTheExactNativeTotal() {
        assertEquals(NativePlayerPhysicalMath.Projection.IDENTITY,
                NativePlayerPhysicalMath.physicalOutput(13.25F, 12, 0));
        assertEquals(13.25F, project(13.25F, 12, 0, 0));
    }

    @Test void unsupportedNegativeExtrasDoNotGrantAGuessedReplacementStrike() {
        assertFalse(NativePlayerPhysicalMath.physicalOutput(5, 10, 1).supported());
        assertFalse(NativePlayerPhysicalMath.physicalOutput(10, -1, 1).supported());
        assertFalse(NativePlayerPhysicalMath.physicalOutput(10, Double.NaN, 1).supported());
        assertFalse(NativePlayerPhysicalMath.physicalOutput(10, Double.POSITIVE_INFINITY, 1).supported());
    }

    @Test void invalidOrUnrepresentableNativeAttackTermsFailClosed() {
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.primaryPart(Float.MAX_VALUE, 2)));
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.primaryPart(10, Float.NaN)));
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.primaryPart(10, -1)));
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.sweepPart(10, 1, Float.POSITIVE_INFINITY, 1)));
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.sweepPart(10, 1, .5F, 1.1F)));
        assertTrue(Double.isNaN(NativePlayerPhysicalMath.sweepPart(Float.MAX_VALUE, 1, 2, 1)));
    }

    @Test void zeroNonfiniteDamageAndInvalidScaleCannotBecomeAnInventedHit() {
        for (float invalid : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY})
            assertFalse(NativePlayerPhysicalMath.physicalOutput(invalid, 0, 1).supported());
        for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY})
            assertFalse(NativePlayerPhysicalMath.physicalOutput(10, 10, invalid).supported());
    }

    @Test void largeNativeAttributesAndHugeEqualCombatScalesCancelBeforeFloatProjection() {
        var huge = NativePlayerPhysicalMath.attribute(Double.MAX_VALUE, 1024);
        assertTrue(huge.supported());
        var output = NativePlayerPhysicalMath.physicalOutput(8, 8, huge.excessLog2());
        assertEquals(8F, EvolutionCombatMath.damage(8, new EvolutionCombatMath.Scale(output.excessLog2(), 0),
                new EvolutionCombatMath.Scale(0, huge.excessLog2())));
        float oneSided = project(8, 8, huge.excessLog2(), 0);
        assertTrue(Float.isFinite(oneSided) && oneSided > 8);
    }

    @Test void playerOutputSharesOneRelativeCalculationWithNativeNpcOrMonsterDurability() {
        assertEquals(22.5F, project(25, 20, 1, 1));
        var ordinaryAttack = EvolutionCombatMath.Scale.multipliers(1, 1);
        var playerHealth = NativePlayerPhysicalMath.attribute(8192, 1024);
        assertEquals(2, EvolutionCombatMath.damage(16, ordinaryAttack,
                new EvolutionCombatMath.Scale(0, playerHealth.excessLog2())));
    }

    private static float project(float total, double attribute, double excess, double durability) {
        var output = NativePlayerPhysicalMath.physicalOutput(total, attribute, excess);
        assertTrue(output.supported());
        return EvolutionCombatMath.damage(total, new EvolutionCombatMath.Scale(output.excessLog2(), 0),
                new EvolutionCombatMath.Scale(0, durability));
    }
}
