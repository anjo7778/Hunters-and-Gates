package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.FoundingQuotaAllocation.Bounds;
import static com.huntersandgates.society.generation.FoundingQuotaAllocation.Decision.*;

class FoundingQuotaAllocationTest {
    @Test void exhaustiveSmallDomainProvesExactFeasibilityAndPreference() {
        var bounds = new ArrayList<Bounds>();
        for (int lo = 0; lo <= 3; lo++)
            for (int pref = lo; pref <= 3; pref++)
                for (int hi = pref; hi <= 3; hi++) bounds.add(new Bounds(lo, pref, hi));
        for (var a : bounds) for (var b : bounds) for (var ind : bounds) {
            var reversed = new LinkedHashMap<String, Bounds>();
            reversed.put("b", b); reversed.put("a", a);
            for (int target = 1; target <= 10; target++) {
                var result = FoundingQuotaAllocation.allocate(target, 9, ind, reversed);
                long lo = a.minimum() + b.minimum() + ind.minimum(), hi = a.maximum() + b.maximum() + ind.maximum();
                assertEquals(lo, result.minimum()); assertEquals(hi, result.maximum());
                var expected = target > 9 ? CAPACITY_EXCEEDED : target < lo ? BELOW_MINIMUM : target > hi ? ABOVE_MAXIMUM : ALLOCATED;
                assertEquals(expected, result.decision());
                if (result.feasible()) {
                    assertEquals(target, result.allocated());
                    assertEquals(2, result.guildSlots().size());
                    assertTrue(result.guildSlots().get("a") >= a.minimum() && result.guildSlots().get("a") <= a.maximum());
                    assertTrue(result.guildSlots().get("b") >= b.minimum() && result.guildSlots().get("b") <= b.maximum());
                    long lower = Math.max(ind.minimum(), target - a.maximum() - b.maximum());
                    long upper = Math.min(ind.maximum(), target - a.minimum() - b.minimum());
                    assertEquals(Math.max(lower, Math.min(upper, ind.preferred())), result.independentSlots());
                    assertEquals(result, FoundingQuotaAllocation.allocate(target, 9, ind, Map.of("a", a, "b", b)));
                } else {
                    assertTrue(result.guildSlots().isEmpty());
                    assertEquals(0, result.independentSlots());
                }
            }
        }
    }

    @Test void populationPresetsRespectFixedNativeIndependentTargetAndCapacity() {
        var guilds = new HashMap<String, Bounds>();
        for (int i = 0; i < 200; i++) guilds.put("guild-" + i, new Bounds(1, 12, 20));
        for (int target : new int[]{1000, 3000, 4420}) {
            var result = FoundingQuotaAllocation.allocate(target, 16384, Bounds.fixed(420), guilds);
            assertEquals(ALLOCATED, result.decision());
            assertEquals(target, result.allocated());
            assertEquals(420, result.independentSlots());
            assertTrue(result.guildSlots().values().stream().allMatch(n -> n >= 1 && n <= 20));
            assertThrows(UnsupportedOperationException.class, () -> result.guildSlots().clear());
        }
        assertEquals(ABOVE_MAXIMUM, FoundingQuotaAllocation.allocate(10000, 16384, Bounds.fixed(420), guilds).decision());
        assertEquals(CAPACITY_EXCEEDED, FoundingQuotaAllocation.allocate(50000, 16384, Bounds.fixed(420), guilds).decision());
        assertThrows(IllegalArgumentException.class, () -> new Bounds(2, 1, 3));
    }
}
