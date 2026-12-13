package com.huntersandgates.monarch;

import java.util.OptionalDouble;

/** Fixed, versioned completion rewards, never a repeatable kill reward.
 * Values are provisional and use the native 8*(to^2-from^2) XP curve at
 * each authored trial's baseline, not the player's current level. */
public final class MonarchTrialRewardRules {
    private MonarchTrialRewardRules() {}
    public static int amount(String stage) {
        if (stage == null) return 0;
        return switch (stage) {
            case "PARTIAL" -> 4_928;  // 75 -> 79
            case "COMPLETE" -> 13_312; // 100 -> 108
            case "DIVINE" -> 29_952; // 150 -> 162
            default -> 0;
        };
    }
    /** Quote the native bank only. A caller must authenticate the returned
     * stage and retain its once-only receipt with the original player data. */
    public static OptionalDouble credit(double bank, String stage) {
        int amount = amount(stage);
        if (!Double.isFinite(bank) || bank < 0 || amount == 0) return OptionalDouble.empty();
        double next = bank + amount;
        if (!Double.isFinite(next) || next <= bank || Math.abs((next - bank) - amount) > Math.max(1e-7, Math.ulp(next)))
            return OptionalDouble.empty();
        // Reject a bank whose precision can no longer represent individual XP.
        if (Math.ulp(next) > 1.0) return OptionalDouble.empty();
        return OptionalDouble.of(next);
    }
}
