package com.huntersandgates.evolution.combat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class ManaConcealmentRulesTest {
    @Test void nearContactAndGenuinelyHigherMasteryCounterARealVeil() {
        assertFalse(ManaConcealmentRules.sensed(true, 1, 0, 64));
        assertFalse(ManaConcealmentRules.sensed(true, 1, 1, 64));
        assertTrue(ManaConcealmentRules.sensed(true, 1, 2, 64));
        assertTrue(ManaConcealmentRules.sensed(true, 5, 0, 4));
        assertFalse(ManaConcealmentRules.sensed(true, 5, 5, 4.00001));
        assertTrue(ManaConcealmentRules.sensed(false, 1, 0, 64));
    }
    @Test void unknownOrNonfiniteVeilInputsCannotGrantAnInformationBypass() {
        for (double distance : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1})
            assertFalse(ManaConcealmentRules.sensed(true, 1, 5, distance));
        assertFalse(ManaConcealmentRules.sensed(true, 6, 5, 1));
        assertFalse(ManaConcealmentRules.sensed(true, 1, 6, 1));
        assertFalse(ManaConcealmentRules.sensed(true, 0, 5, 1));
    }
    @Test void publicCalibrationPrecedesSuppressionWithoutProjectingPrivateMaximum() {
        assertEquals(5, ManaConcealmentRules.signal(true, 100, 100, 100));
        assertEquals(5, ManaConcealmentRules.signal(true, 1e300, 1e300, 100));
        assertEquals(.5, ManaConcealmentRules.signal(true, 10, 100, 100));
        assertEquals(100, ManaConcealmentRules.signal(false, 100, 100, 100));
        assertEquals(1e300, ManaConcealmentRules.signal(false, 1e300, 1e300, 100));
    }
    @Test void malformedResourceInputsNeverBecomePlausibleInstrumentReadings() {
        assertTrue(Double.isNaN(ManaConcealmentRules.signal(true, Double.NaN, 100, 100)));
        assertTrue(Double.isNaN(ManaConcealmentRules.signal(true, 100, Double.POSITIVE_INFINITY, 100)));
        assertTrue(Double.isNaN(ManaConcealmentRules.signal(true, 100, 100, 0)));
        assertTrue(Double.isNaN(ManaConcealmentRules.signal(true, -1, 100, 100)));
    }
}
