package com.huntersandgates.integration;

import org.junit.jupiter.api.Test;
import static com.huntersandgates.integration.IntegrationTickMetrics.Domain.*;
import static org.junit.jupiter.api.Assertions.*;

final class IntegrationTickMetricsTest {
    @Test void completedWindowExcludesCurrentAndDoesNotInventMissingDomains() {
        var metrics = new IntegrationTickMetrics();
        metrics.record(10, CITY, 2_000_000);
        metrics.record(10, CITY, 3_000_000);
        metrics.record(10, ROAD_TRAFFIC, 7_000_000);
        metrics.record(11, CITY, 1_000_000);
        metrics.record(12, CIVIC, 99_000_000);
        var result = metrics.snapshot(12);
        assertEquals(2, result.sampledTicks());
        assertEquals(11, result.latestTick());
        assertEquals(6_500_000, result.meanNanos());
        assertEquals(12_000_000, result.maxNanos());
        assertEquals(1, result.aboveSoftTarget());
        assertEquals(2, result.domains().size());
        var city = result.domains().stream().filter(d -> d.domain() == CITY).findFirst().orElseThrow();
        assertEquals(2, city.sampledTicks());
        assertEquals(3, city.calls());
        assertEquals(3_000_000, city.meanNanos());
        var traffic = result.domains().stream().filter(d -> d.domain() == ROAD_TRAFFIC).findFirst().orElseThrow();
        assertEquals(7_000_000, traffic.meanNanos());
    }

    @Test void gapWrapAndResetNeverRetainStaleMeasurements() {
        var metrics = new IntegrationTickMetrics();
        metrics.record(0, CITY, 9);
        assertEquals(1, metrics.snapshot(120).sampledTicks());
        assertEquals(0, metrics.snapshot(121).sampledTicks());
        for (int tick = 1; tick <= 400; tick++) metrics.record(tick, LIFE, 1);
        assertEquals(120, metrics.snapshot(400).sampledTicks());
        assertEquals(120, metrics.snapshot(401).sampledTicks());
        assertEquals(0, metrics.snapshot(1).sampledTicks());
        metrics.record(1, HISTORY, 4);
        assertEquals(1, metrics.snapshot(2).sampledTicks());
        assertEquals(HISTORY, metrics.snapshot(2).domains().getFirst().domain());
    }

    @Test void sessionsAreIndependentAndOverflowDoesNotWrap() {
        var a = new IntegrationTickMetrics();
        var b = new IntegrationTickMetrics();
        a.record(1, CITY, Long.MAX_VALUE);
        a.record(1, CITY, 10);
        assertEquals(Long.MAX_VALUE, a.snapshot(2).maxNanos());
        assertEquals(0, b.snapshot(2).sampledTicks());
        assertThrows(IllegalArgumentException.class, () -> a.record(1, CITY, -1));
    }

    @Test void cityQueuesKeepExistingCapsAndMinimumProgress() {
        long start = Long.MAX_VALUE - 10;
        var slice = SimulationWorkBudget.citySlice(99, start);
        assertEquals(16, slice.maxWork());
        assertTrue(slice.allows(1, 100, start + 20));
        assertFalse(slice.allows(1, 100, start + 1_000_000));
        // A subsequent nonempty queue still receives its first visit.
        assertTrue(slice.allows(0, 100, start + 2_000_000));
        assertFalse(slice.allows(0, 0, start));
        assertFalse(slice.allows(16, 100, start));
        assertEquals(1, SimulationWorkBudget.citySlice(0, 0).maxWork());
    }
}
