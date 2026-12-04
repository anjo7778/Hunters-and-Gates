package com.huntersandgates.society.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.FoundingPopulationBudget.Decision.*;

class FoundingPopulationBudgetTest {
    @Test void nativeQuotaMustFitBothInitialAndMaintainedPopulation() {
        assertEquals(CANDIDATE, new FoundingPopulationBudget(3000, 2580, 2580, 420, 16384).decision());
        assertEquals(NATIVE_QUOTA_MISMATCH, new FoundingPopulationBudget(3000, 2580, 2590, 420, 16384).decision());
        assertEquals(GUILD_QUOTA_EXCEEDS_TARGET, new FoundingPopulationBudget(1000, 2391, 2400, 420, 16384).decision());
        assertEquals(CAPACITY_EXCEEDED, new FoundingPopulationBudget(50000, 2391, 2400, 420, 16384).decision());
        assertEquals(609, new FoundingPopulationBudget(3000, 2391, 2400, 420, 16384).requestedIndependentSlots());
        assertEquals(2811L, new FoundingPopulationBudget(3000, 2391, 2400, 420, 16384).initialNativeSlots());
        assertEquals(4294967294L, new FoundingPopulationBudget(Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE).maintainedNativeSlots());
        assertThrows(IllegalArgumentException.class, () -> new FoundingPopulationBudget(3000, 300, 299, 420, 16384));
        assertThrows(IllegalArgumentException.class, () -> FoundingPopulationBudget.of(legacy(0), 1, 1, 1, 16384));
    }
}
