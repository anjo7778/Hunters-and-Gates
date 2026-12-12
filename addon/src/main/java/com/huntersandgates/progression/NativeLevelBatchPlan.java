package com.huntersandgates.progression;

import java.math.BigDecimal;

/** Read-only transaction planner for SLR 1.3.3's real LevelUpProcedure.
 * The native capability, level reward, rank promotion, effects and sync remain its owners.
 * No mutable XP ledger or second reward path is introduced. */
public final class NativeLevelBatchPlan {
    private NativeLevelBatchPlan() {}
    // A power-of-two tranche keeps wide XP debits exactly representable at ordinary native
    // double bank magnitudes and keeps the native signed-int 3*levels reward safe.
    public static final int MAX_LEVELS_PER_BATCH = 1 << 29;
    private static final double MAX_SAFE = UncappedProgressionRules.MAX_EXACT_INTEGER_STAT;
    private static final BigDecimal LEGACY_FRACTION_TOLERANCE = new BigDecimal("0.000001");

    public enum Status { READY, NO_GAIN, INVALID_STATE, UNREPRESENTABLE_XP, UNREPRESENTABLE_REWARD }

    public record Snapshot(double level, double xp, double rank, double strength, double agility,
                           double perception, double vitality, double intelligence, double durability,
                           double skillPoints) {}

    public record Plan(Status status, int level, double remainingXp, int gained, int skillPoints) {
        public boolean ready() { return status == Status.READY; }
    }

    public static Plan plan(Snapshot s, int configuredCap) {
        if (s == null || !validWholeLevel(s.level()) || !validNonnegative(s.xp()) || !validNonnegative(s.rank()))
            return blocked(Status.INVALID_STATE);
        int level = (int) s.level();
        int ceiling = configuredCap <= 0 ? UncappedProgressionRules.NATIVE_TECHNICAL_LEVEL_LIMIT
                : Math.min(configuredCap, UncappedProgressionRules.NATIVE_CONFIGURED_CAP_MAX);
        if (level >= ceiling || s.xp() < UncappedProgressionRules.requiredNext(level))
            return new Plan(Status.NO_GAIN, level, s.xp(), 0, 0);
        // Preserve the actual binary double bank, rather than round through its printed decimal.
        BigDecimal bank = new BigDecimal(s.xp());
        var advance = UncappedProgressionRules.advanceLimited(level, bank, configuredCap, MAX_LEVELS_PER_BATCH);
        if (advance.levelsGained() == 0) return new Plan(Status.NO_GAIN, level, s.xp(), 0, 0);
        double remaining = advance.remainingXp().doubleValue();
        if (!Double.isFinite(remaining) || remaining < 0 || !(remaining < s.xp())
                || new BigDecimal(remaining).compareTo(advance.remainingXp()) != 0)
            return blocked(Status.UNREPRESENTABLE_XP);
        int gained = Math.toIntExact(advance.levelsGained());
        int points = Math.toIntExact(advance.skillPointsGained());
        if (!addRepresentable(s.strength(), gained) || !addRepresentable(s.agility(), gained)
                || !addRepresentable(s.perception(), gained) || !addRepresentable(s.vitality(), gained)
                || !addRepresentable(s.intelligence(), gained) || !addRepresentable(s.durability(), gained)
                || !addRepresentable(s.skillPoints(), points))
            return blocked(Status.UNREPRESENTABLE_REWARD);
        return new Plan(Status.READY, advance.level(), remaining, gained, points);
    }

    private static Plan blocked(Status status) { return new Plan(status, 0, 0, 0, 0); }
    private static boolean validWholeLevel(double value) {
        return validNonnegative(value) && value <= UncappedProgressionRules.NATIVE_TECHNICAL_LEVEL_LIMIT
                && Math.floor(value) == value;
    }
    private static boolean validNonnegative(double value) { return Double.isFinite(value) && value >= 0; }

    private static boolean addRepresentable(double before, int delta) {
        if (!validNonnegative(before) || before > MAX_SAFE || delta <= 0) return false;
        double after = before + delta;
        if (!Double.isFinite(after) || after > MAX_SAFE || after <= before) return false;
        BigDecimal error = new BigDecimal(after).subtract(new BigDecimal(before))
                .subtract(BigDecimal.valueOf(delta)).abs();
        // Preserve whole points exactly. Ordinary legacy fractional attributes may experience
        // only the same minute floating-point rounding native addition already permits.
        return before == Math.rint(before) ? error.signum() == 0
                : error.compareTo(LEGACY_FRACTION_TOLERANCE) <= 0;
    }
}
