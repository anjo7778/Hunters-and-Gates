package com.huntersandgates.immersion;

/** Presentation-only calibration. Native Gate threats and human ranks are separate scales. */
public final class GateScannerReading {
    public static final int STANDARD_MAX = 6;
    private static final String[] RANKS = {"E", "D", "C", "B", "A", "S", "SS", "NATIONAL", "GOD"};
    private GateScannerReading() {}

    public static String format(int threat) {
        return format(threat,false);
    }

    public static String format(int threat, boolean advanced) {
        if (threat < 1 || threat > RANKS.length) return "Gate scanner: reading unavailable.";
        if (!advanced && threat > STANDARD_MAX)
            return "Gate scanner: exceeds standard calibration (above S-rank).";
        return "Gate scanner: estimated " + RANKS[threat - 1] + "-rank.";
    }
}
