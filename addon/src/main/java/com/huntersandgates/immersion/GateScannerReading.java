package com.huntersandgates.immersion;

/** Presentation-only calibration of the native Gate threat estimate. */
public final class GateScannerReading {
    public static final int STANDARD_MAX = 6;
    private static final String[] RANKS = {"E", "D", "C", "B", "A", "S"};
    private GateScannerReading() {}

    public static String format(int threat) {
        if (threat < 1 || threat > 9) return "Gate scanner: reading unavailable.";
        if (threat > STANDARD_MAX) return "Gate scanner: exceeds standard calibration (above S-rank).";
        return "Gate scanner: estimated " + RANKS[threat - 1] + "-rank.";
    }
}
