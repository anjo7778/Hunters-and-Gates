package com.huntersandgates.society.commerce;

/** Provisional masterwork labor and durability policy for reviewed ordinary equipment. */
public final class MasterworkRules {
    public static final int MIN_WORK_DAYS = 60;
    public static final int MIN_REPUTATION = 85;
    public static final int EXTRA_MATERIALS = 2;
    public static final int EXTRA_WORK_DAYS = 2;
    public static final int DURABILITY_BONUS_PERCENT = 15;
    private MasterworkRules() {}

    public static boolean qualified(int workDays, int reputation) {
        return workDays >= MIN_WORK_DAYS && reputation >= MIN_REPUTATION && reputation <= 100;
    }

    /** Return zero for equipment outside the explicitly supported durability range. */
    public static int improvedDurability(int base) {
        if (base < 100 || base > 5000) return 0;
        return base + base * DURABILITY_BONUS_PERCENT / 100;
    }

    public static int workDays(int normalDays) {
        if (normalDays < 1 || normalDays > 8) throw new IllegalArgumentException("Invalid ordinary commission duration");
        return normalDays + EXTRA_WORK_DAYS;
    }
}
