package com.huntersandgates.families.sans;

/** Only new roadmap thresholds are mapped. This never edits native levels or earned ownership. */
public final class SansProgressionLevels {
    private SansProgressionLevels() {}
    public static int effective(int original, int compressedCap) {
        if (original < 1 || original > 100) throw new IllegalArgumentException("Roadmap level outside 1..100");
        return compressedCap >= 1 && compressedCap < 100
                ? 1 + (original - 1) * (compressedCap - 1) / 99 : original;
    }
}
