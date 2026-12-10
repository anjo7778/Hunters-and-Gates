package com.huntersandgates.integration;

/** Shared definitions for existing service work limits. These are not new
 * gameplay balancing constants. Required work is never denied solely by
 * an advisory wall-time budget. */
public final class SimulationWorkBudget {
    public static final int SOCIETY_DOMAIN_WORK = 8;
    public static final int CITY_MAX_WORK = 16;
    public static final long CITY_SOFT_NANOS = 1_000_000L;
    private SimulationWorkBudget() {}

    public record Slice(int maxWork, long startNanos, long softNanos) {
        public Slice {
            if (maxWork < 1 || softNanos < 1) throw new IllegalArgumentException("Invalid work slice");
        }
        /** Preserve one visit per nonempty queue even after the shared soft
         * deadline, so an expensive preceding queue cannot starve the next. */
        public boolean allows(int processed, int available, long nowNanos) {
            if (processed < 0 || available < 0) throw new IllegalArgumentException("Invalid queue progress");
            return processed < Math.min(maxWork, available)
                    && (processed == 0 || nowNanos - startNanos < softNanos);
        }
        public boolean allows(int processed, int available) {
            return allows(processed, available, processed == 0 ? startNanos : System.nanoTime());
        }
    }

    public static Slice citySlice(int requested, long startNanos) {
        return new Slice(Math.clamp(requested, 1, CITY_MAX_WORK), startNanos, CITY_SOFT_NANOS);
    }
}
