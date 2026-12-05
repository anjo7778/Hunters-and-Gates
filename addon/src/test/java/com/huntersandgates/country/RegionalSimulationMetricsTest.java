package com.huntersandgates.country;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.country.RegionalSimulationMetrics.*;

final class RegionalSimulationMetricsTest {
    @Test void longRunningRecordingRetainsOnlyTheLastBoundedWindowAndStableSnapshots() {
        var metrics = new RegionalSimulationMetrics();
        assertNull(metrics.snapshot().latest());
        assertEquals(0, metrics.snapshot().total().samples());
        metrics.record(nativeSample(1, false, 10, 20, 100));
        var early = metrics.snapshot();
        for (int i = 2; i <= 267; i++) metrics.record(nativeSample(i, false, i * 10L, i * 20L, i * 100L));
        var current = metrics.snapshot();
        assertEquals(256, WINDOW_CAPACITY);
        assertEquals(267, current.totalSamples());
        assertEquals(256, current.total().samples());
        assertEquals(13900, current.total().p50Nanos());
        assertEquals(25500, current.total().p95Nanos());
        assertEquals(26700, current.total().maxNanos());
        assertEquals(13950.0, current.total().meanNanos());
        assertEquals(267, current.latest().gameTime());
        assertEquals(1, early.totalSamples());
        assertEquals(100, early.total().maxNanos());
        assertEquals(1, early.latest().gameTime(), "Previously returned snapshots never track later mutable windows");
    }

    @Test void rareSweepCostsKeepTheirOwnWindowAndUnreadyTicksDoNotInventPhaseExecutions() {
        var metrics = new RegionalSimulationMetrics();
        for (int i = 1; i <= 300; i++) metrics.record(nativeSample(i, i % 100 == 0, 10, 20, 4000));
        metrics.record(TickSample.unavailable(301, Mode.NATIVE_SOCIETY, Status.WAITING_FOR_NATIVE, 7000));
        metrics.record(TickSample.unavailable(302, Mode.NATIVE_SOCIETY, Status.COUNTRY_DATA_UNAVAILABLE, 8000));
        var sample = metrics.snapshot();
        assertEquals(302, sample.totalSamples());
        assertEquals(3, sample.sweepSetup().samples());
        assertEquals(3000, sample.sweepSetup().maxNanos());
        assertEquals(2000, sample.sweepSetup().p50Nanos());
        assertEquals(256, sample.reconciliation().samples());
        assertEquals(10, sample.reconciliation().maxNanos());
        assertEquals(20, sample.countryAdvance().maxNanos());
        assertEquals(8000, sample.total().maxNanos());
        assertEquals(-1, sample.latest().citizenCount());
        assertEquals(-1, sample.latest().cycleLag(), "Unreadable checkpoints must not look caught up");
    }

    @Test void absenceAndIdleCallsAreExplicitAndDoNotCountAsNativeWork() {
        var metrics = new RegionalSimulationMetrics();
        metrics.record(nativeSample(1, false, 10, 20, 100));
        metrics.record(new TickSample(2, Mode.NATIVE_SOCIETY, Status.RUNNING, false,
                0, 0, 0, 0, 90, 12, 12, -1, 0, 5, 5, 20));
        metrics.record(new TickSample(3, Mode.WORLD_TIME, Status.RUNNING, false,
                0, 0, 4, 12, 90, 14, 12, 13, 0, 0, 40, 50));
        var sample = metrics.snapshot();
        assertEquals(Mode.WORLD_TIME, sample.latest().mode());
        assertEquals(2, sample.latest().cycleLag());
        assertEquals(2, sample.reconciliation().samples());
        assertEquals(3, sample.countryAdvance().samples());
        assertEquals(1, sample.reconciliationWorkSamples());
        assertEquals(2, sample.countryAdvanceWorkSamples());
        assertEquals(0, sample.sweepSetup().samples());
    }

    @Test void eachSoftBudgetIsObservedIndependentlyWithoutBecomingAHardTotalCap() {
        var metrics = new RegionalSimulationMetrics();
        metrics.record(nativeSample(1, false, SOFT_BUDGET_NANOS, SOFT_BUDGET_NANOS + 1, 3_000_000));
        var first = metrics.snapshot();
        assertFalse(first.latest().reconciliationSoftOverrun());
        assertTrue(first.latest().countryAdvanceSoftOverrun());
        assertEquals(0, first.reconciliationSoftOverruns());
        assertEquals(1, first.countryAdvanceSoftOverruns());
        metrics.record(nativeSample(2, true, SOFT_BUDGET_NANOS + 1, 100, 3_000_000));
        metrics.record(TickSample.unavailable(3, Mode.NATIVE_SOCIETY, Status.WAITING_FOR_NATIVE, 9_000_000));
        var result = metrics.snapshot();
        assertEquals(1, result.reconciliationSoftOverruns());
        assertEquals(1, result.countryAdvanceSoftOverruns());
        assertEquals(9_000_000, result.total().maxNanos());
        assertFalse(result.latest().countryAdvanceSoftOverrun(), "Waiting is not a timed advance invocation");
    }

    @Test void recorderInstancesStayIndependentAndRefuseOffThreadReadsAndWrites() throws InterruptedException {
        var first = new RegionalSimulationMetrics();
        var second = new RegionalSimulationMetrics();
        first.record(nativeSample(1, true, 10, 20, 100));
        assertEquals(0, second.snapshot().totalSamples());
        assertNull(second.snapshot().latest());
        var readFailure = new AtomicReference<Throwable>();
        var writeFailure = new AtomicReference<Throwable>();
        Thread foreign = new Thread(() -> {
            try { first.snapshot(); } catch (Throwable failure) { readFailure.set(failure); }
            try { first.record(nativeSample(2, false, 10, 20, 100)); }
            catch (Throwable failure) { writeFailure.set(failure); }
        });
        foreign.start(); foreign.join();
        assertInstanceOf(IllegalStateException.class, readFailure.get());
        assertInstanceOf(IllegalStateException.class, writeFailure.get());
        assertEquals(1, first.snapshot().totalSamples());
        assertEquals(1, first.snapshot().latest().gameTime());
    }

    @Test void timingSummariesRemainFiniteForLargeDurationsAndCycleLagNeverWraps() {
        var metrics = new RegionalSimulationMetrics();
        for (int i = 0; i < 3; i++) metrics.record(new TickSample(i, Mode.WORLD_TIME, Status.RUNNING, false,
                0, 0, 1, 20, 90, Long.MAX_VALUE, 0, 1, 0, 0, Long.MAX_VALUE, Long.MAX_VALUE));
        var snapshot = metrics.snapshot();
        assertEquals(Long.MAX_VALUE, snapshot.latest().cycleLag());
        assertEquals(Long.MAX_VALUE, snapshot.total().maxNanos());
        assertTrue(Double.isFinite(snapshot.total().meanNanos()));
        assertTrue(snapshot.total().meanNanos() > 0, "Aggregating nanoseconds cannot wrap a signed long sum");
    }

    private static TickSample nativeSample(long tick, boolean sweep, long reconciliation, long advance, long total) {
        return new TickSample(tick, Mode.NATIVE_SOCIETY, Status.RUNNING, sweep,
                16, 100, 8, 200, 300, 12, 10, 11, sweep ? tick * 10 : 0, reconciliation, advance, total);
    }
}
