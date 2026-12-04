package com.huntersandgates.immersion;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;

public final class ManaPerceptionPolicy {
    public static final int COOLDOWN_TICKS = 100;
    public static final int MAX_VISIBLE_SIGNALS = 8;
    public enum Signal { NONE, FAINT, DISTINCT, STRONG, INDETERMINATE, MAGICAL_BEAST }
    private ManaPerceptionPolicy() {}

    public static double range(double perception) {
        if (!Double.isFinite(perception) || perception <= 0) return 8;
        // Saturating range, not a second perception stat or a rank readout.
        return 8 + 16 * (perception / (perception + 100));
    }

    public static Signal coarse(HumanRank rank) {
        if (rank == null) return Signal.INDETERMINATE;
        return switch (rank) {
            case E, D -> Signal.FAINT;
            case C, B -> Signal.DISTINCT;
            default -> Signal.STRONG;
        };
    }
}
