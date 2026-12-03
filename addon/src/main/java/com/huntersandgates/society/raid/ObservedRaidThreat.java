package com.huntersandgates.society.raid;

/** Read-only signals about a currently visible hostile. Attributes are not guaranteed damage or boss mechanics. */
public record ObservedRaidThreat(int armor, int attackPercent, boolean rangedCapable, boolean targetingHunter, int nativeThreatPercent, ObservedBossActivity boss) {
    public ObservedRaidThreat(int armor,int attackPercent,boolean rangedCapable,boolean targetingHunter,int nativeThreatPercent){
        this(armor,attackPercent,rangedCapable,targetingHunter,nativeThreatPercent,ObservedBossActivity.UNKNOWN);
    }
    public ObservedRaidThreat(int armor,int attackPercent,boolean rangedCapable,boolean targetingHunter){
        this(armor,attackPercent,rangedCapable,targetingHunter,100);
    }
    public static final ObservedRaidThreat UNKNOWN = new ObservedRaidThreat(-1,-1,false,false);
    public ObservedRaidThreat {
        java.util.Objects.requireNonNull(boss);
        if(armor < -1 || armor > 100 || attackPercent < -1 || attackPercent > 1000 || nativeThreatPercent < 100 || nativeThreatPercent > 189)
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

    public static int nativeThreatPercent(double factor){
        // Pinned native bridge has a maximum of 1.4 * 1.35 = 1.89.
        return Double.isFinite(factor)&&factor>=1&&factor<=1.8900000001?(int)Math.round(100*factor):100;
    }
    public ObservedRaidThreat withNativeThreat(double factor){
        return new ObservedRaidThreat(armor,attackPercent,rangedCapable,targetingHunter,nativeThreatPercent(factor),boss);
    }

    public ObservedRaidThreat withBossActivity(ObservedBossActivity activity){
        return new ObservedRaidThreat(armor,attackPercent,rangedCapable,targetingHunter,nativeThreatPercent,activity);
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
        // Native expansion tier/rank threat factor is an additional warning, not damage.
        if(targetingHunter && (s.distanceBlocks() <= 6 || rangedCapable) && a.protection())
            bonus += (nativeThreatPercent-100)/5+boss.protectionBonus();
        // Control can provide another tactical option against a durable opponent, but
        // this is a preference, not an assertion of vulnerability or armor penetration.
        if(armor >= 15 && a.control() && s.distanceBlocks() <= 6) bonus += 10;
        return bonus;
    }
}
