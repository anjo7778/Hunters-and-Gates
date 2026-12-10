package com.huntersandgates.progression;

/** Checked arithmetic for the existing integer native quote and double MP bank.
 * DENIED is accepted only together with the native affordability/payment guards.
 * It must never be passed to the unguarded SLR negative-is-free implementation. */
public final class CheckedNativeMana {
    public static final int DENIED = -1;
    private CheckedNativeMana() {}

    public static int quote(double basis, double fraction, int floor, double stageLoad,
                            double targetLoad, double modifier) {
        if (!finiteNonnegative(basis) || !Double.isFinite(fraction) || fraction <= 0 || floor <= 0
                || !Double.isFinite(stageLoad) || stageLoad < 1
                || !Double.isFinite(targetLoad) || targetLoad < 1
                || !Double.isFinite(modifier) || modifier <= 0) return DENIED;
        double value = Math.ceil(Math.max(floor, basis * fraction) * stageLoad * targetLoad * modifier);
        return !Double.isFinite(value) || value < 1 || value > Integer.MAX_VALUE ? DENIED : (int)value;
    }

    public static boolean payable(double balance, int amount) {
        if (amount < 0 || !finiteNonnegative(balance) || balance < amount) return false;
        if (amount == 0) return true;
        double after = balance - amount;
        // Match native rounding only within its ordinary fractional-stat tolerance.
        // A huge bank that cannot represent this actual debit is never a free cast.
        return after < balance && after >= 0 && Math.abs((balance - after) - amount) <= 1e-6;
    }

    private static boolean finiteNonnegative(double value) { return Double.isFinite(value) && value >= 0; }
}
