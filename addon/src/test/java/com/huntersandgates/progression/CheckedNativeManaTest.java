package com.huntersandgates.progression;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckedNativeManaTest {
    @Test void preservesNativeOrdinaryCeilingAndLoads() {
        for (int level : new int[]{10,50,100,250,1000,10000,100000,1000000}) {
            double basis = UncappedStatChannels.manaBasis(level);
            for (double band : new double[]{.0035,.02,.04,.09,.18}) {
                int expected = (int)Math.ceil(Math.max(20,basis*band)*1.4*1.3);
                assertEquals(expected,CheckedNativeMana.quote(basis,band,20,1.4,1.3,1));
                assertTrue(CheckedNativeMana.payable(expected+.5,expected));
                assertFalse(CheckedNativeMana.payable(expected-.5,expected));
            }
        }
    }
    @Test void rejectsOverflowInsteadOfSaturatingOrBecomingFree() {
        assertEquals(Integer.MAX_VALUE,CheckedNativeMana.quote(Integer.MAX_VALUE,1,1,1,1,1));
        assertEquals(-1,CheckedNativeMana.quote((double)Integer.MAX_VALUE+1,1,1,1,1,1));
        for (double bad : new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1}) {
            assertEquals(-1,CheckedNativeMana.quote(bad,.18,1500,1,1,1));
            assertFalse(CheckedNativeMana.payable(bad,20));
        }
        assertEquals(-1,CheckedNativeMana.quote(1000,.18,1500,1,1,0));
        assertEquals(-1,CheckedNativeMana.quote(1000,.18,1500,1,1,Double.NaN));
        assertFalse(CheckedNativeMana.payable(Double.MAX_VALUE,-1));
        assertFalse(CheckedNativeMana.payable(Double.MAX_VALUE,20));
        assertFalse(CheckedNativeMana.payable(Math.pow(2,54),3));
        assertTrue(CheckedNativeMana.payable(Math.pow(2,54),4));
        assertTrue(CheckedNativeMana.payable(20.1,20));
    }

    @Test void rejectedNestedQuoteSurvivesNativeMinimumFloorsAndAlwaysClearsScope(){
        assertEquals(-1,CheckedNativeMana.checkedQuote(()->Math.max(1,CheckedNativeMana.checkedCeil(Double.MAX_VALUE))));
        assertEquals(-1,CheckedNativeMana.checkedQuote(()->Math.max(0,CheckedNativeMana.checkedQuote(()->CheckedNativeMana.checkedCeil(Double.NaN)))));
        assertEquals(20,CheckedNativeMana.checkedQuote(()->CheckedNativeMana.checkedCeil(19.5)));
        assertThrows(IllegalStateException.class,()->CheckedNativeMana.checkedQuote(()->{CheckedNativeMana.rejected();throw new IllegalStateException();}));
        assertEquals(20,CheckedNativeMana.checkedQuote(()->CheckedNativeMana.checkedCeil(20)));
    }
    @Test void safeAttemptPreservesOrdinaryInsufficientDrainsAndRejectsFreeNumericalDebits(){
        assertTrue(CheckedNativeMana.safeAttempt(5,20,1e-6));
        assertTrue(CheckedNativeMana.safeAttempt(900,20.5,1e-6));
        assertTrue(CheckedNativeMana.safeAttempt(20-1e-5,20,1e-4));
        assertFalse(CheckedNativeMana.safeAttempt(Double.MAX_VALUE,20,1e-4));
        assertFalse(CheckedNativeMana.safeAttempt(Double.NaN,20,1e-6));
        assertFalse(CheckedNativeMana.safeAttempt(900,-1,1e-6));
        assertFalse(CheckedNativeMana.safeAttempt(900,Double.NaN,1e-6));
    }
}
