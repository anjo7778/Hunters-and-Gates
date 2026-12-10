package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;
import net.solocraft.util.TemporaryStatBonusManager;

/** Actual native resource/output preflight. This has no debit, cooldown,
 * learned-skill/stage grant or effect lease. The original native invocation
 * must independently accept and pay this same output before activation. All
 * systems' genuine live sources must share the supplied finite demand list.
 * Staged only: native admission adapter and coordinator are still required. */
public final class RangedManaPlanner {
    public enum Denial { NONE,BAD_CONTEXT,NO_RECOVERY_WINDOW,RESERVE,CAPACITY,MANUAL_UNAFFORDABLE,NO_PAYABLE_OUTPUT,WORK_BUDGET }
    public record Result(Denial denial,Optional<Quote> quote){}
    public static final class Quote {
        private final ServerPlayer owner;
        private final RangedNativeRecovery.Snapshot resource;
        private final RangedPreferences choices;
        private final RangedJudgmentBudget.Plan numerical;
        private final RangedJudgmentBudget.Spending spending;
        private final double intelligence,reserve,projectedNetSecond;
        private Quote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                      RangedJudgmentBudget.Plan numerical,RangedJudgmentBudget.Spending spending,
                      double intelligence,double reserve,double projectedNetSecond){
            this.owner=owner;this.resource=resource;this.choices=choices;this.numerical=numerical;
            this.spending=spending;this.intelligence=intelligence;this.reserve=reserve;this.projectedNetSecond=projectedNetSecond;
        }
        public RangedJudgmentBudget.Plan numerical(){return numerical;}
        public RangedJudgmentBudget.Spending spending(){return spending;}
        public double reserveMana(){return reserve;}
        public double projectedNetSecond(){return projectedNetSecond;}
        public long preferencesRevision(){return choices.revision();}
        /** Pre-payment validity only. After an actual native debit the resource
         * observation must be stale; retained native funding proves that later
         * transition rather than demanding an unchanged bank. */
        public boolean current(ServerPlayer actor,RangedPreferences liveChoices){
            return actor==owner&&resource.current(actor)&&choices.equals(liveChoices)
                    &&Double.compare(TemporaryStatBonusManager.effectiveIntelligence(actor),intelligence)==0;
        }
    }
    private RangedManaPlanner(){}
    private static Result denied(Denial reason){return new Result(reason,Optional.empty());}
    /** Exact selected counts/type are supplied by the shared tactical planner.
     * Explicit output is never lowered; Auto may choose a smaller real output.
     * Forecast recovery never pays an immediate cast. Failed native representable
     * debits remain failures even when the displayed reservoir is enormous. */
    public static Result blasters(ServerPlayer owner,RangedPreferences choices,
                                  RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
                                  int standard,int titan,double firingLoad,int emergencyNativePrice,
                                  List<RangedManaForecast.Demand> committed,RangedJudgmentBudget.Spending previous,
                                  UncappedProgressionRules.Band band){
        if(owner==null||!owner.server.isSameThread()||choices==null||ledger==null||limits==null||band==null
                ||!ledger.matches(owner.getUUID(),com.huntersandgates.power.PowerCombat.castSession(owner))
                ||HunterMana.isFree(owner)||emergencyNativePrice<1||standard<0||titan<0
                ||standard+(long)titan<1||standard+(long)titan>72||!Double.isFinite(firingLoad)||firingLoad<1||firingLoad>100)
            return denied(Denial.BAD_CONTEXT);
        var resource=RangedNativeRecovery.snapshot(owner).orElse(null);
        if(resource==null||!resource.current(owner))return denied(Denial.NO_RECOVERY_WINDOW);
        double intelligence=TemporaryStatBonusManager.effectiveIntelligence(owner);
        if(!Double.isFinite(intelligence)||intelligence<0||intelligence>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT)
            return denied(Denial.BAD_CONTEXT);
        RangedManaForecast.Window forecast;
        try{forecast=RangedManaForecast.estimate(committed);}catch(IllegalArgumentException|NullPointerException invalid){return denied(Denial.BAD_CONTEXT);}
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox(),16+committed.size()*2+(choices.gaster().outputFraction()==0?56:1)))
            return denied(Denial.WORK_BUDGET);
        ledger.tick(owner.server.getTickCount());var occupied=ledger.occupied();
        if(occupied.blasters()>limits.blasters()||standard+3L*titan>limits.blasters()-occupied.blasters())return denied(Denial.CAPACITY);
        // Preserve the explicit reserve and at least two actual emergency
        // maneuvers. Existing next-second commitments are protected in full;
        // projected future gains are never added to the current native bank.
        double reserve=Math.max(choices.reserveMana(),2.0*emergencyNativePrice);
        double protectedNow=reserve+forecast.dueSecond();
        if(!Double.isFinite(protectedNow)||resource.nativeMana()<=protectedNow)return denied(Denial.RESERVE);
        double recovered=resource.baseRecoveredLastSecond()+resource.stageRecoveredLastSecond();
        if(!Double.isFinite(recovered))return denied(Denial.BAD_CONTEXT);
        var snapshot=new RangedJudgmentBudget.Snapshot(intelligence,resource.nativeMana(),protectedNow,
                limits.blasters(),occupied.blasters(),recovered);
        var requested=choices.spending();
        var proposed=RangedJudgmentBudget.strategy(snapshot,forecast.continuingPerSecond());
        var spending=requested==RangedPreferences.Spending.AUTO?hysteresis(previous,proposed,recovered,forecast.continuingPerSecond())
                :RangedJudgmentBudget.Spending.valueOf(requested.name());
        // A demand-heavy scene scales optional new work before entering its
        // protected reserve. Manual output remains exact and may be denied.
        double rateShare=switch(spending){case EMERGENCY->0;case CONSERVATIVE->.25;case BALANCED->.5;case AGGRESSIVE->.8;case OVERWHELMING->1;};
        double discretionary=resource.nativeMana()-protectedNow;
        double horizonAllowance=Math.max(0,(resource.nativeMana()-reserve+5*recovered-forecast.dueFiveSeconds())/5);
        double automaticAllowance=Math.min(discretionary,Math.max(0,Math.min(discretionary*rateShare,horizonAllowance)));
        var g=choices.gaster();boolean manual=g.outputFraction()>0;
        Optional<RangedJudgmentBudget.Plan> plan;
        if(manual)plan=RangedJudgmentBudget.quoteBlasters(snapshot,standard,titan,intelligence*g.outputFraction(),firingLoad,band);
        else {
            // Only an affordable integer price can be selected. Binary search
            // bounds pure arithmetic; it never loops once per stat or MP point.
            double protectedAutomatic=resource.nativeMana()-automaticAllowance;
            var automatic=new RangedJudgmentBudget.Snapshot(intelligence,resource.nativeMana(),protectedAutomatic,
                    limits.blasters(),occupied.blasters(),recovered);
            plan=RangedJudgmentBudget.quoteBlasters(automatic,standard,titan,intelligence,firingLoad,band);
            if(plan.isEmpty()){
                double low=0,high=intelligence;
                plan=RangedJudgmentBudget.quoteBlasters(automatic,standard,titan,0,firingLoad,band);
                if(plan.isPresent())for(int n=0;n<56;n++){
                    double mid=low+(high-low)*.5;
                    var candidate=RangedJudgmentBudget.quoteBlasters(automatic,standard,titan,mid,firingLoad,band);
                    if(candidate.isPresent()){low=mid;plan=candidate;}else high=mid;
                }
            }
        }
        if(plan.isEmpty())return denied(manual?Denial.MANUAL_UNAFFORDABLE:Denial.NO_PAYABLE_OUTPUT);
        if(!resource.current(owner))return denied(Denial.BAD_CONTEXT);
        return new Result(Denial.NONE,Optional.of(new Quote(owner,resource,choices,plan.orElseThrow(),spending,intelligence,
                protectedNow,recovered-forecast.continuingPerSecond())));
    }
    private static RangedJudgmentBudget.Spending hysteresis(RangedJudgmentBudget.Spending previous,
            RangedJudgmentBudget.Spending proposed,double recovered,double committed){
        if(previous==null||proposed==RangedJudgmentBudget.Spending.EMERGENCY||previous==RangedJudgmentBudget.Spending.EMERGENCY||committed==0)
            return proposed;
        double ratio=recovered/committed;
        // Hold within a narrow band around the existing native-data thresholds.
        // Falling into emergency reserve always overrides this smoothing.
        double boundary=switch(Math.min(previous.ordinal(),proposed.ordinal())){case 1->.4;case 2->1;case 3->1.5;default->-1;};
        return Math.abs(previous.ordinal()-proposed.ordinal())==1&&Math.abs(ratio-boundary)<=.08?previous:proposed;
    }
}
