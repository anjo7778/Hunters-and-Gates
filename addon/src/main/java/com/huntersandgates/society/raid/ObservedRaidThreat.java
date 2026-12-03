package com.huntersandgates.society.raid;

/** Read-only signals about a currently visible hostile. Attributes are not guaranteed damage or boss mechanics. */
public record ObservedRaidThreat(int armor, int attackPercent, boolean rangedCapable, boolean targetingHunter) {
    public static final ObservedRaidThreat UNKNOWN = new ObservedRaidThreat(-1,-1,false,false);
    public ObservedRaidThreat {
        if(armor < -1 || armor > 100 || attackPercent < -1 || attackPercent > 1000)
            throw new IllegalArgumentException("Invalid observed threat");
    }

    /** Compare actual attack attribute to the Hunter's maximum health; unknown is distinct from zero. */
    public static ObservedRaidThreat capture(double armor, double attack, double maxHealth,
                                             boolean rangedCapable, boolean targetingHunter) {
        int a = Double.isFinite(armor) && armor >= 0 ? (int)Math.round(Math.min(100,armor)) : -1;
        int p = -1;
        if(Double.isFinite(attack) && attack >= 0 && Double.isFinite(maxHealth) && maxHealth > 0)
            p = (int)Math.round(Math.min(1000,attack/maxHealth*100));
        return new ObservedRaidThreat(a,p,rangedCapable,targetingHunter);
    }

    /** Only modest additive priorities; native target, effect, cooldown and payment checks still own casting. */
    public int preference(TacticalActionPriority.Situation s,TacticalActionPriority.Action a) {
        // No inference that an armored target resists or a control effect bypasses armor.
        if(s.targetHealthPercent() <= 20) return 0;
        int bonus = 0;
        if(targetingHunter && (s.distanceBlocks() <= 6 || rangedCapable)) {
            if(a.protection()) bonus += attackPercent >= 20 ? 35 : rangedCapable ? 15 : 0;
            if(a.control() && s.distanceBlocks() <= 6) bonus += attackPercent >= 20 ? 18 : 0;
        }
        // Control can provide another tactical option against a durable opponent, but
        // this is a preference, not an assertion of vulnerability or armor penetration.
        if(armor >= 15 && a.control() && s.distanceBlocks() <= 6) bonus += 10;
        return bonus;
    }
}
