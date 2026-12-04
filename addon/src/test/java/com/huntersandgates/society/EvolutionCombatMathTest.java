package com.huntersandgates.society;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.EvolutionCombatMath.Scale;
import static org.junit.jupiter.api.Assertions.*;

final class EvolutionCombatMathTest {
    @Test void IdentityAndEqualAstronomicalScalesPreserveNativeDamageExactly() {
        assertEquals(13.25F, EvolutionCombatMath.damage(13.25F, Scale.IDENTITY, Scale.IDENTITY));
        var huge = new Scale(10_000, 10_000);
        assertEquals(13.25F, EvolutionCombatMath.damage(13.25F, huge, huge));
    }

    @Test void OutgoingAndDurabilityApplyAsOneRelativeRatio() {
        assertEquals(40F, EvolutionCombatMath.damage(10F, Scale.multipliers(8, 1), Scale.multipliers(1, 2)));
        assertEquals(2.5F, EvolutionCombatMath.damage(10F, Scale.IDENTITY, Scale.multipliers(1, 4)));
        assertEquals(0F, EvolutionCombatMath.damage(0F, new Scale(10_000, 0), Scale.IDENTITY));
    }

    @Test void FiniteProjectionDoesNotOverflowOrConvertLargeIdentityIntoInfinity() {
        float high = EvolutionCombatMath.damage(10F, new Scale(10_000, 0), Scale.IDENTITY);
        assertTrue(Float.isFinite(high) && high > 0);
        assertEquals(0F, EvolutionCombatMath.damage(10F, Scale.IDENTITY, new Scale(0, 10_000)));
        assertEquals(10_000D, EvolutionCombatMath.log2(BigInteger.ONE.shiftLeft(10_000)), .000001);
        assertThrows(IllegalArgumentException.class, () -> new Scale(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new Scale(0, -1));
    }
}
