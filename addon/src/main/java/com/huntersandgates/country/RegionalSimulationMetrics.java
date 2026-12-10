package com.huntersandgates.country;

import java.util.Arrays;
import java.util.Objects;

/**
 * Bounded, process-local observations of the existing regional worker. This class
 * never advances simulation, walks population records, or participates in saves.
 * Recording and reading belong to the thread that created this recorder.
 */
public final class RegionalSimulationMetrics {
    public static final int WINDOW_CAPACITY = 256;
    public static final long SOFT_BUDGET_NANOS = 1_000_000L;

    public enum Mode { NATIVE_SOCIETY, WORLD_TIME }
    public enum Status { RUNNING, WAITING_FOR_NATIVE, COUNTRY_DATA_UNAVAILABLE }

    /**
     * The advance duration includes its opening-day ID snapshot/sort. Total covers
     * this worker's invocation only, excluding player registration and the upstream
     * native whole-day pass. Unavailable state uses -1 counts/cycles, not false zeros.
     */
    public record TickSample(long gameTime, Mode mode, Status status, boolean sweepStarted,
                             int profilesProcessed, int profilesRemaining,
                             int citizensProcessed, int citizensRemaining, int citizenCount,
                             long observedCycle, long completedCycle, long workCycle,
                             long sweepSetupNanos, long reconciliationNanos,
                             long countryAdvanceNanos, long totalNanos) {
        public TickSample {
            Objects.requireNonNull(mode); Objects.requireNonNull(status);
            if (profilesProcessed < 0 || profilesRemaining < -1 || citizensProcessed < 0
                    || citizensRemaining < -1 || citizenCount < -1 || observedCycle < -1
                    || completedCycle < -1 || workCycle < -1 || sweepSetupNanos < 0
                    || reconciliationNanos < 0 || countryAdvanceNanos < 0 || totalNanos < 0)
                throw new IllegalArgumentException("Invalid regional timing sample");
        }
        /** -1 means that a quarantined or not-yet-ready worker has no readable checkpoint. */
        public long cycleLag() {
            return observedCycle < 0 || completedCycle < 0 ? -1 : Math.max(0, observedCycle - completedCycle);
        }
        public boolean reconciliationSoftOverrun() {
            return status == Status.RUNNING && mode == Mode.NATIVE_SOCIETY
                    && reconciliationNanos > SOFT_BUDGET_NANOS;
        }
        public boolean countryAdvanceSoftOverrun() {
            return status == Status.RUNNING && countryAdvanceNanos > SOFT_BUDGET_NANOS;
        }
        public static TickSample unavailable(long gameTime, Mode mode, Status status, long totalNanos) {
            if (status == Status.RUNNING) throw new IllegalArgumentException("A running worker needs its actual counters");
            return new TickSample(gameTime, mode, status, false, 0, -1, 0, -1, -1,
                    -1, -1, -1, 0, 0, 0, totalNanos);
        }
    }

    /** Each phase retains at most its most recent 256 executions, independently. */
    public record TimingSummary(int samples, long p50Nanos, long p95Nanos, long maxNanos, double meanNanos) {}

    /** Immutable read result. latest is null until the first observed invocation. */
    public record Snapshot(TickSample latest, long totalSamples,
                           long reconciliationWorkSamples, long countryAdvanceWorkSamples,
                           long reconciliationSoftOverruns, long countryAdvanceSoftOverruns,
                           TimingSummary sweepSetup, TimingSummary reconciliation,
                           TimingSummary countryAdvance, TimingSummary total) {}

    private final Thread owner = Thread.currentThread();
    private final TimingWindow sweepSetup = new TimingWindow();
    private final TimingWindow reconciliation = new TimingWindow();
    private final TimingWindow countryAdvance = new TimingWindow();
    private final TimingWindow total = new TimingWindow();
    private TickSample latest;
    private long totalSamples, reconciliationSoftOverruns, countryAdvanceSoftOverruns;
    private long reconciliationWorkSamples, countryAdvanceWorkSamples;

    /** Constant work and storage; sorting and immutable summary allocation occur only on reads. */
    public void record(TickSample sample) {
        requireThread(); Objects.requireNonNull(sample);
        latest = sample;
        totalSamples = increment(totalSamples);
        total.add(sample.totalNanos());
        if (sample.status() != Status.RUNNING) return;
        if (sample.sweepStarted()) sweepSetup.add(sample.sweepSetupNanos());
        if (sample.mode() == Mode.NATIVE_SOCIETY) reconciliation.add(sample.reconciliationNanos());
        countryAdvance.add(sample.countryAdvanceNanos());
        if (sample.mode() == Mode.NATIVE_SOCIETY && sample.profilesProcessed() > 0)
            reconciliationWorkSamples = increment(reconciliationWorkSamples);
        if (sample.citizensProcessed() > 0) countryAdvanceWorkSamples = increment(countryAdvanceWorkSamples);
        if (sample.reconciliationSoftOverrun()) reconciliationSoftOverruns = increment(reconciliationSoftOverruns);
        if (sample.countryAdvanceSoftOverrun()) countryAdvanceSoftOverruns = increment(countryAdvanceSoftOverruns);
    }

    public Snapshot snapshot() {
        requireThread();
        return new Snapshot(latest, totalSamples, reconciliationWorkSamples, countryAdvanceWorkSamples,
                reconciliationSoftOverruns, countryAdvanceSoftOverruns,
                sweepSetup.summary(), reconciliation.summary(), countryAdvance.summary(), total.summary());
    }

    private static long increment(long value) { return value == Long.MAX_VALUE ? value : value + 1; }
    private void requireThread() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Regional metrics require their owning server thread");
    }

    private static final class TimingWindow {
        private final long[] values = new long[WINDOW_CAPACITY];
        private int count, cursor;
        void add(long nanos) {
            values[cursor] = nanos;
            cursor = (cursor + 1) % values.length;
            if (count < values.length) count++;
        }
        TimingSummary summary() {
            if (count == 0) return new TimingSummary(0, 0, 0, 0, 0);
            long[] ordered = Arrays.copyOf(values, count);
            Arrays.sort(ordered);
            double sum = 0;
            for (long nanos : ordered) sum += nanos;
            return new TimingSummary(count, ordered[(count - 1) / 2],
                    ordered[(int) Math.ceil(count * .95) - 1], ordered[count - 1], sum / count);
        }
    }
}
