package com.huntersandgates.society.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class SocietyGenerationPlanTest {
    @Test void versionOneSeedAndDrawVectorsStayStable() {
        var plan = original(123L, null, Era.DEVELOPING, Population.NORMAL);
        assertEquals(-6854367555746669969L, plan.seed());
        assertEquals(3770, plan.draw(Domain.HUNTER, 1, 0, "name", 10000));
        assertEquals(5278, plan.draw(Domain.GUILD, 1, 0, "name", 10000));
        assertEquals(plan, original(123L, null, Era.DEVELOPING, Population.NORMAL));
    }

    @Test void explicitSeedOverridesWorldIncludingZero() {
        assertEquals(original(123L, 0L, Era.VETERAN, Population.SMALL),
                original(-987L, 0L, Era.VETERAN, Population.SMALL));
        assertEquals(0L, original(123L, 0L, Era.VETERAN, Population.SMALL).seed());
        assertNotEquals(original(123L, null, Era.VETERAN, Population.SMALL).seed(),
                original(124L, null, Era.VETERAN, Population.SMALL).seed());
    }

    @Test void drawsDoNotDependOnProcessingOrderAndVaryBySeed() {
        var a = original(1L, null, Era.ESTABLISHED, Population.NORMAL);
        var b = original(2L, null, Era.ESTABLISHED, Population.NORMAL);
        int[] draws = new int[1000];
        int changed = 0;
        for (int i = 0; i < draws.length; i++) {
            draws[i] = a.draw(Domain.HUNTER, 1, i, "name", 1000);
            assertTrue(draws[i] >= 0 && draws[i] < 1000);
            if (draws[i] != b.draw(Domain.HUNTER, 1, i, "name", 1000)) changed++;
        }
        for (int i = draws.length - 1; i >= 0; i--) {
            a.draw(Domain.GUILD, 1, i, "name", 1000);
            a.draw(Domain.HUNTER, 1, i, "age", 1000);
            assertEquals(draws[i], a.draw(Domain.HUNTER, 1, i, "name", 1000));
        }
        assertTrue(changed > 900);
    }

    @Test void rejectsInvalidOrLegacyGeneration() {
        var a = original(1L, null, Era.DEVELOPING, Population.NORMAL);
        assertThrows(IllegalStateException.class, () -> legacy(1L).draw(Domain.HUNTER, 1, 0, "name", 1));
        assertThrows(IllegalArgumentException.class, () -> a.draw(Domain.HUNTER, -1, 0, "name", 1));
        assertThrows(IllegalArgumentException.class, () -> a.draw(Domain.HUNTER, 1, -1, "name", 1));
        assertThrows(IllegalArgumentException.class, () -> a.draw(Domain.HUNTER, 1, 0, "", 1));
        assertThrows(IllegalArgumentException.class, () -> a.draw(Domain.HUNTER, 1, 0, "name", 0));
        assertThrows(IllegalArgumentException.class, () -> new SocietyGenerationPlan(2, Mode.ORIGINAL, 1L, Era.VETERAN, Population.NORMAL));
    }

    @Test void populationPresetsArePlanningTargets() {
        assertEquals(1000, Population.SMALL.target());
        assertEquals(3000, Population.NORMAL.target());
        assertEquals(10000, Population.LARGE.target());
        assertEquals(50000, Population.MASSIVE.target());
    }
}
