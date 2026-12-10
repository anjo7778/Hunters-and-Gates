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
}
