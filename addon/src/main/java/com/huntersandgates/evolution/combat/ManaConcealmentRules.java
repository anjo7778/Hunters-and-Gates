package com.huntersandgates.evolution.combat;

/** Information projection only. These rules never change a native resource, rank or damage value. */
public final class ManaConcealmentRules {
    public static final String ID = "nen_zetsu";
    public static final int DURATION_TICKS = 160, COOLDOWN_TICKS = 240;
    public static final double CLOSE_RANGE_SQUARED = 4, SIGNAL_FRACTION = .05;

    public static boolean sensed(boolean concealed, int concealmentMastery, int sensingMastery, double distanceSquared) {
        if (!concealed) return true;
        if (concealmentMastery < 1 || concealmentMastery > 5 || sensingMastery < 0 || sensingMastery > 5
                || !Double.isFinite(distanceSquared) || distanceSquared < 0) return false;
        return distanceSquared <= CLOSE_RANGE_SQUARED || sensingMastery > concealmentMastery;
    }

    /** Calibrate first, so a private over-range maximum cannot escape the instrument's published envelope. */
    public static double signal(boolean concealed, double current, double effectiveMaximum, double publicCalibration) {
        if (!Double.isFinite(current) || !Double.isFinite(effectiveMaximum) || !Double.isFinite(publicCalibration)
                || current < 0 || effectiveMaximum <= 0 || publicCalibration <= 0) return Double.NaN;
        double calibrated = Math.min(Math.min(current, effectiveMaximum), publicCalibration);
        return concealed ? calibrated * SIGNAL_FRACTION : current;
    }

    private ManaConcealmentRules() {}
}
