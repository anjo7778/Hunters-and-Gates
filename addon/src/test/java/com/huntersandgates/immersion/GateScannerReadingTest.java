package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GateScannerReadingTest {
    @Test void standardCalibrationDisplaysOnlyNativeEThroughS() {
        String[] labels = {"E", "D", "C", "B", "A", "S"};
        for (int i = 1; i <= labels.length; i++)
            assertEquals("Gate scanner: estimated " + labels[i - 1] + "-rank.", GateScannerReading.format(i));
        for (int i = 7; i <= 9; i++)
            assertEquals("Gate scanner: exceeds standard calibration (above S-rank).", GateScannerReading.format(i));
    }

    @Test void advancedCalibrationReadsAllNativeGateThreatsWithoutInventingHumanRanks() {
        String[] labels = {"E","D","C","B","A","S","SS","NATIONAL","GOD"};
        for (int i=1;i<=labels.length;i++)
            assertEquals("Gate scanner: estimated " + labels[i-1] + "-rank.",GateScannerReading.format(i,true));
        assertEquals("Gate scanner: reading unavailable.",GateScannerReading.format(10,true));
        assertEquals("Gate scanner: reading unavailable.",GateScannerReading.format(0,true));
    }

    @Test void invalidValuesDoNotInventAnAssessment() {
        for (int threat : new int[]{Integer.MIN_VALUE, -1, 0, 10, Integer.MAX_VALUE})
            assertEquals("Gate scanner: reading unavailable.", GateScannerReading.format(threat));
    }
}
