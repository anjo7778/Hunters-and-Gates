package com.huntersandgates.monarch;

/** Advisory only for live players; never an admission or combat-power gate. */
public final class MonarchTrialPreparationRules {
    private MonarchTrialPreparationRules() {}
    public static boolean injured(double health, double maximum) {
        return Double.isFinite(health) && Double.isFinite(maximum) && maximum > 0
                && health > 0 && health < maximum * .8;
    }
    public static boolean foodSupportsRecovery(int food, boolean naturalRegeneration) {
        return naturalRegeneration && food >= 18 && food <= 20;
    }
    public static boolean lowMana(double mana, double maximum) {
        return Double.isFinite(mana) && Double.isFinite(maximum) && maximum > 0
                && mana >= 0 && mana < maximum * .5;
    }
    public static boolean needsRepair(int damage, int maximum) {
        return maximum > 0 && damage >= 0 && damage >= maximum * .8;
    }
}
