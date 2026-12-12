package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.Optional;

/** Auto-only output selection; native prices and immediate cash admission
 * remain unchanged. This helper cannot manufacture recovery or payment. */
final class RangedAutomaticOutput {
    private RangedAutomaticOutput(){}
    static Optional<RangedJudgmentBudget.WorkPlan> quote(RangedJudgmentBudget.Snapshot current,int weight,
            double firingLoad,UncappedProgressionRules.Band band,double allowance,boolean measuredNoRecovery){
        if(current==null||!Double.isFinite(allowance)||allowance<0
                ||allowance>Math.max(0,current.availableMana()-current.dodgeReserve()))return Optional.empty();
        var automatic=new RangedJudgmentBudget.Snapshot(current.rawIntelligence(),current.availableMana(),
                current.availableMana()-allowance,current.capacity(),current.occupied(),current.regenPerSecond());
        Optional<RangedJudgmentBudget.WorkPlan> minimum=Optional.empty();
        if(measuredNoRecovery){
            minimum=RangedJudgmentBudget.quoteWorkload(automatic,weight,0,firingLoad,band);
            if(minimum.isEmpty())return Optional.empty();
            // Maximize output inside the exact minimum-price plateau. A
            // genuinely complete zero-recovery window cannot sustain extra
            // optional output merely because a large bank remains today.
            automatic=new RangedJudgmentBudget.Snapshot(current.rawIntelligence(),current.availableMana(),
                    current.availableMana()-minimum.orElseThrow().nativeManaCost(),current.capacity(),current.occupied(),current.regenPerSecond());
        }
        var plan=RangedJudgmentBudget.quoteWorkload(automatic,weight,current.rawIntelligence(),firingLoad,band);
        if(plan.isPresent())return plan;
        double low=0,high=current.rawIntelligence();
        plan=minimum.isPresent()?minimum:RangedJudgmentBudget.quoteWorkload(automatic,weight,0,firingLoad,band);
        if(plan.isPresent())for(int n=0;n<56;n++){
            double mid=low+(high-low)*.5;
            var candidate=RangedJudgmentBudget.quoteWorkload(automatic,weight,mid,firingLoad,band);
            if(candidate.isPresent()){low=mid;plan=candidate;}else high=mid;
        }
        return plan;
    }
}
