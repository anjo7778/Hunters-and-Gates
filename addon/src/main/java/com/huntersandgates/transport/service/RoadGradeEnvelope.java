package com.huntersandgates.transport.service;

import java.util.function.LongToDoubleFunction;

/** Measures the frozen slab surface without loading a chunk. A half-block
 * collision step is distinct from the sustained grade of its four-block ramp. */
public final class RoadGradeEnvelope {
    private static final long MAX_DISTANCE = 16_384;
    private static final int WINDOW = 4;
    private static final double MAX_STEP = .5;
    private RoadGradeEnvelope() {}

    /** Both traffic sides must fit the same original; an unsupported lane
     * cannot hide behind a flat road centreline. */
    public static int measure(RoadVehicleRoute.Path path) {
        if (path == null || path.distance() > MAX_DISTANCE) return Integer.MAX_VALUE;
        int maximum = 0;
        for (double lane : new double[] {-2, 0, 2}) {
            int grade = measure(path.distance(), at -> path.sample(at, lane).y());
            if (grade == Integer.MAX_VALUE) return grade;
            maximum = Math.max(maximum, grade);
        }
        return maximum;
    }

    static int measure(long distance, LongToDoubleFunction surface) {
        if (distance < 0 || distance > MAX_DISTANCE) return Integer.MAX_VALUE;
        double previous = surface.applyAsDouble(0);
        if (!Double.isFinite(previous)) return Integer.MAX_VALUE;
        double[] changes = new double[WINDOW];
        double total = 0;
        int maximum = 0;
        for (long at = 1; at <= distance; at++) {
            double y = surface.applyAsDouble(at);
            double change = Math.abs(y - previous);
            if (!Double.isFinite(y) || change > MAX_STEP) return Integer.MAX_VALUE;
            int slot = (int) ((at - 1) % WINDOW);
            total += change - changes[slot];
            changes[slot] = change;
            // Absolute variation also rejects alternating up/down ledges.
            // A clipped first/last ramp retains the four-block envelope;
            // one real half-step does not become a fictitious 50% grade.
            maximum = Math.max(maximum, (int) Math.ceil(total * (10_000.0 / WINDOW)));
            previous = y;
        }
        return maximum;
    }
}
