package com.huntersandgates.platform.extensions;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativePercentRulesTest {
    @Test void nativeIntegerQuoteRoundsOnceAndRejectsUnrepresentableBalances(){
        assertEquals(1,NativePercentRules.quote(1,.5));
        assertEquals(7,NativePercentRules.quote(123.5,5));
        assertEquals(18,NativePercentRules.quote(100,18));
        assertEquals(-1,NativePercentRules.quote(Double.NaN,5));
        assertEquals(-1,NativePercentRules.quote(Double.POSITIVE_INFINITY,5));
        assertEquals(-1,NativePercentRules.quote(Double.MAX_VALUE,100));
        assertEquals(-1,NativePercentRules.quote(100,0));
        assertEquals(-1,NativePercentRules.quote(100,101));
    }
    @Test void reserveUsesActualPostDebitManaAndCannotBeBypassedWithInvalidNumbers(){
        assertTrue(NativePercentRules.affordable(25,100,5,20));
        assertFalse(NativePercentRules.affordable(24.999,100,5,20));
        assertTrue(NativePercentRules.affordable(5,100,5,0));
        assertFalse(NativePercentRules.affordable(100,100,-1,0));
        assertFalse(NativePercentRules.affordable(Double.POSITIVE_INFINITY,100,5,20));
        assertFalse(NativePercentRules.affordable(100,100,5,-1));
        assertFalse(NativePercentRules.affordable(100,100,5,91));
    }
    @Test void followupRulesCannotRemoveCadenceOrRequestNonfiniteDebits(){
        assertDoesNotThrow(()->new FamilyModule.SpendRule(.5,20));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.SpendRule(1,0));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.SpendRule(Double.NaN,20));
        assertThrows(IllegalArgumentException.class,()->new FamilyModule.SpendRule(-1,20));
    }
}
