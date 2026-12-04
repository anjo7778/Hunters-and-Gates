package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FirstAidPolicyTest {
    @Test void careIsFiniteAndCannotReviveOrExceedMaximum() {
        assertEquals(2f,FirstAidPolicy.amount(10,20));
        assertEquals(.5f,FirstAidPolicy.amount(19.5f,20));
        for (float health : new float[]{0,-1,20,21,Float.NaN,Float.POSITIVE_INFINITY})
            assertEquals(0f,FirstAidPolicy.amount(health,20));
        assertEquals(0f,FirstAidPolicy.amount(1,Float.NaN));
    }
    @Test void recentCombatAndInvalidClocksRejectCare() {
        assertTrue(FirstAidPolicy.quiet(0,0,0));
        assertTrue(FirstAidPolicy.quiet(300,100,0));
        assertFalse(FirstAidPolicy.quiet(299,100,0));
        assertFalse(FirstAidPolicy.quiet(299,0,100));
        assertFalse(FirstAidPolicy.quiet(10,11,0));
        assertFalse(FirstAidPolicy.quiet(-1,0,0));
    }
}
