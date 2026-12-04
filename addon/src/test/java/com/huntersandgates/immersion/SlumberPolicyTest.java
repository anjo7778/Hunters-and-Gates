package com.huntersandgates.immersion;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SlumberPolicyTest {
    @Test void susceptibilityIsStableAndRareRatherThanDailyReroll() {
        int affected=0;
        for (int i=0;i<100_000;i++) {
            UUID id=new UUID(123,i);
            boolean first=SlumberPolicy.susceptible(id);
            assertEquals(first,SlumberPolicy.susceptible(id));
            if(first)affected++;
        }
        assertTrue(affected>100&&affected<300);
        assertFalse(SlumberPolicy.susceptible(null));
    }
    @Test void witnessUsesActualWorldDaysAndDoesNotBackfillHistoricalExposure() {
        assertFalse(SlumberPolicy.recentWitness(-1,20,20));
        assertFalse(SlumberPolicy.recentWitness(20,19,20));
        assertFalse(SlumberPolicy.recentWitness(20,21,20));
        assertTrue(SlumberPolicy.recentWitness(20,20,20));
        assertTrue(SlumberPolicy.recentWitness(20,20,21));
        assertFalse(SlumberPolicy.recentWitness(20,20,22));
    }
}
