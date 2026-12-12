package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedProgressionRules;

/** Finite soul-output arithmetic only. No instant defeat, armor bypass,
 * native damage, Karma debit, stage, entitlement or paid effect permission.
 * The eventual original funded source must revalidate and consume marks
 * before its one real attributed native damage attempt. */
final class RangedVerdictProgram {
    static final int CHARGE_TICKS=10,LIFETIME=32,WORK_WEIGHT=8;
    static final double RANGE=64;
    private RangedVerdictProgram(){}
    static double damage(double marks,double intelligence,double resistingSoul){
        if(!Double.isFinite(marks)||marks<=0||marks>RangedKarmaLedger.TARGET_MAX
                ||!Double.isFinite(intelligence)||intelligence<0||intelligence>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT
                ||!Double.isFinite(resistingSoul)||resistingSoul<0||resistingSoul>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT)
            throw new IllegalArgumentException("Finite original Karma and actual supported native soul stats required");
        double output=Math.sqrt(1+intelligence),resistance=Math.sqrt(1+resistingSoul);
        double result=marks*output*(output/(output+resistance));
        if(!Double.isFinite(result)||result<=0||result>Float.MAX_VALUE)throw new IllegalArgumentException("Representable original native output required");
        return result;
    }
    /** Late decay/consumption and changed real soul stats may reduce an
     * already paid original exposure. They cannot enlarge its fixed budget. */
    static double withinPaidBudget(double originalBudget,double spent,double intelligence,double resistingSoul){
        if(!Double.isFinite(originalBudget)||originalBudget<=0||originalBudget>Float.MAX_VALUE)
            throw new IllegalArgumentException("Finite originally paid native exposure required");
        return Math.min(originalBudget,damage(spent,intelligence,resistingSoul));
    }
}
