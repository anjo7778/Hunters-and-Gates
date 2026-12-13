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
    private record RetainedObservation(RangedCapacityLedger.Retained view,RangedCapacityLedger.Limits limits){
        boolean current(ServerPlayer owner){return view.current(limits,owner.server.getTickCount());}
    }
    public static final class Quote {
        private final ServerPlayer owner;
        private final RangedNativeRecovery.Snapshot resource;
        private final RangedPreferences choices;
        private final JudgmentControl.Mode outputMode;
        private final RangedJudgmentBudget.Plan numerical;
        private final RangedJudgmentBudget.Spending spending;
        private final double intelligence,reserve,projectedNetSecond;
        private final RetainedObservation retained;
        private Quote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                      RangedJudgmentBudget.Plan numerical,RangedJudgmentBudget.Spending spending,
                      double intelligence,double reserve,double projectedNetSecond){
            this(owner,resource,choices,numerical,spending,intelligence,reserve,projectedNetSecond,null);
        }
        private Quote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                RangedJudgmentBudget.Plan numerical,RangedJudgmentBudget.Spending spending,double intelligence,double reserve,double projectedNetSecond,RetainedObservation retained){
            this.retained=retained;
            this.outputMode=JudgmentControl.mode(owner);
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
        boolean selectionCurrent(ServerPlayer actor,RangedPreferences liveChoices){
            return actor==owner&&resource.contextCurrent(actor)&&choices.equals(liveChoices)&&outputMode==JudgmentControl.mode(actor)
                    &&Double.compare(TemporaryStatBonusManager.effectiveIntelligence(actor),intelligence)==0&&(retained==null||retained.current(actor));
        }
        public boolean current(ServerPlayer actor,RangedPreferences liveChoices){return selectionCurrent(actor,liveChoices)&&resource.current(actor);}
    }
    private RangedManaPlanner(){}
    private static Result denied(Denial reason){return new Result(reason,Optional.empty());}
    /** Exact selected counts/type are supplied by the shared tactical planner.
     * Private output caps apply before pricing. Auto may choose a smaller real output.
     * Forecast recovery never pays an immediate cast. Failed native representable
     * debits remain failures even when the displayed reservoir is enormous. */
    public enum Pool { BLASTERS,BONES,UTILITY }
    public record WorkResult(Denial denial,Optional<WorkQuote> quote){}
    public static final class WorkQuote {
        private final ServerPlayer owner;
        private final RangedNativeRecovery.Snapshot resource;
        private final RangedPreferences choices;
        private final JudgmentControl.Mode outputMode;
        private final RangedJudgmentBudget.WorkPlan numerical;
        private final RangedJudgmentBudget.Spending spending;
        private final double intelligence,reserve,projectedNetSecond;
        private final RetainedObservation retained;
        private final RangedManifestationController.ActionBenefit dodgeBenefit;
        private WorkQuote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                RangedJudgmentBudget.WorkPlan numerical,RangedJudgmentBudget.Spending spending,double intelligence,double reserve,double net){
            this(owner,resource,choices,numerical,spending,intelligence,reserve,net,null);
        }
        private WorkQuote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                RangedJudgmentBudget.WorkPlan numerical,RangedJudgmentBudget.Spending spending,double intelligence,double reserve,double net,RetainedObservation retained){
            this(owner,resource,choices,numerical,spending,intelligence,reserve,net,retained,null);
        }
        private WorkQuote(ServerPlayer owner,RangedNativeRecovery.Snapshot resource,RangedPreferences choices,
                RangedJudgmentBudget.WorkPlan numerical,RangedJudgmentBudget.Spending spending,double intelligence,double reserve,double net,
                RetainedObservation retained,RangedManifestationController.ActionBenefit dodgeBenefit){
            this.retained=retained;
            this.outputMode=JudgmentControl.mode(owner);
            this.dodgeBenefit=dodgeBenefit;
            this.owner=owner;this.resource=resource;this.choices=choices;this.numerical=numerical;this.spending=spending;
            this.intelligence=intelligence;this.reserve=reserve;projectedNetSecond=net;
        }
        public RangedJudgmentBudget.WorkPlan numerical(){return numerical;}
        public RangedJudgmentBudget.Spending spending(){return spending;}
        public double reserveMana(){return reserve;}
        public double projectedNetSecond(){return projectedNetSecond;}
        public long preferencesRevision(){return choices.revision();}
        public boolean benefitCurrent(ServerPlayer actor){return actor==owner&&(dodgeBenefit==null||dodgeBenefit.current(actor));}
        boolean selectionCurrent(ServerPlayer actor,RangedPreferences liveChoices){return actor==owner&&resource.contextCurrent(actor)&&choices.equals(liveChoices)&&outputMode==JudgmentControl.mode(actor)
                &&Double.compare(TemporaryStatBonusManager.effectiveIntelligence(actor),intelligence)==0&&(retained==null||retained.current(actor))
                &&benefitCurrent(actor);}
        public boolean current(ServerPlayer actor,RangedPreferences liveChoices){return selectionCurrent(actor,liveChoices)&&resource.current(actor);}
    }
    public static Result blasters(ServerPlayer owner,RangedPreferences choices,
                                  RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
                                  int standard,int titan,double firingLoad,int emergencyNativePrice,
                                  List<RangedManaForecast.Demand> committed,RangedJudgmentBudget.Spending previous,
                                  UncappedProgressionRules.Band band){
        return blastersInternal(owner,choices,ledger,limits,standard,titan,firingLoad,emergencyNativePrice,committed,previous,band,null);
    }
    static Result retainedBlasters(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            RangedCapacityLedger.Retained retained,int standard,int titan,double firingLoad,int emergencyNativePrice,
            List<RangedManaForecast.Demand> committed,RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band){
        if(retained==null)return denied(Denial.BAD_CONTEXT);
        return blastersInternal(owner,choices,ledger,limits,standard,titan,firingLoad,emergencyNativePrice,committed,previous,band,retained);
    }
    private static Result blastersInternal(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            int standard,int titan,double firingLoad,int emergencyNativePrice,List<RangedManaForecast.Demand> committed,
            RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band,RangedCapacityLedger.Retained retained){
        if(standard<0||titan<0||standard+(long)titan<1||standard+(long)titan>72||standard+3L*titan>Integer.MAX_VALUE||choices==null)return denied(Denial.BAD_CONTEXT);
        var priced=workInternal(owner,choices,ledger,limits,Pool.BLASTERS,standard+3*titan,choices.gaster().outputFraction(),firingLoad,emergencyNativePrice,committed,previous,band,false,false,retained);
        if(priced.quote().isEmpty())return denied(priced.denial());var q=priced.quote().orElseThrow();
        var plan=new RangedJudgmentBudget.Plan(standard,titan,q.numerical.capacityUsed(),q.numerical.outputRawIntelligence(),q.numerical.nativeManaCost());
        return new Result(Denial.NONE,Optional.of(new Quote(owner,q.resource,choices,plan,q.spending,q.intelligence,q.reserve,q.projectedNetSecond,q.retained)));
    }
    /** Read-only common native bank/regen/reserve context. The actual source
     * must still be owned, learned, mechanically qualified, paid and funded. */
    public static WorkResult motion(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            int weight,int emergencyNativePrice,RangedJudgmentBudget.Spending previous){
        return motion(owner,choices,ledger,limits,weight,emergencyNativePrice,previous,List.of());
    }
    static WorkResult motion(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            int weight,int emergencyNativePrice,RangedJudgmentBudget.Spending previous,List<RangedManaForecast.Demand> committed){
        return workInternal(owner,choices,ledger,limits,Pool.UTILITY,weight,1,1,emergencyNativePrice,committed,previous,UncappedProgressionRules.Band.NOMINAL,true);
    }
    /** Finite prepaid observational work has no offensive output or dodge
     * discount. It still shares the original reserve, recovery and demand view. */
    static WorkResult utility(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            int weight,int emergencyNativePrice,RangedJudgmentBudget.Spending previous,List<RangedManaForecast.Demand> committed){
        return workInternal(owner,choices,ledger,limits,Pool.UTILITY,weight,1,1,emergencyNativePrice,committed,previous,UncappedProgressionRules.Band.NOMINAL,true);
    }
    /** Defense is what the emergency reserve was protected for. It can use
     * that original native bank, with the same positive representable price;
     * this read-only quote supplies no debit, cast or movement authority. */
    public static WorkResult emergencyMotion(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            int weight,int emergencyNativePrice,RangedJudgmentBudget.Spending previous){
        return workInternal(owner,choices,ledger,limits,Pool.UTILITY,weight,1,1,emergencyNativePrice,List.of(),previous,UncappedProgressionRules.Band.NOMINAL,true,true);
    }
    public static WorkResult work(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            Pool pool,int weight,double outputFraction,double firingLoad,int emergencyNativePrice,List<RangedManaForecast.Demand> committed,
            RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band){
        return workInternal(owner,choices,ledger,limits,pool,weight,outputFraction,firingLoad,emergencyNativePrice,committed,previous,band,false);
    }
    private static WorkResult workInternal(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            Pool pool,int weight,double outputFraction,double firingLoad,int emergencyNativePrice,List<RangedManaForecast.Demand> committed,
            RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band,boolean fixedMotion){
        return workInternal(owner,choices,ledger,limits,pool,weight,outputFraction,firingLoad,emergencyNativePrice,committed,previous,band,fixedMotion,false);
    }
    private static WorkResult workInternal(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            Pool pool,int weight,double outputFraction,double firingLoad,int emergencyNativePrice,List<RangedManaForecast.Demand> committed,
            RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band,boolean fixedMotion,boolean defensive){
        return workInternal(owner,choices,ledger,limits,pool,weight,outputFraction,firingLoad,emergencyNativePrice,committed,previous,band,fixedMotion,defensive,null);
    }
    private static WorkResult workInternal(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            Pool pool,int weight,double outputFraction,double firingLoad,int emergencyNativePrice,List<RangedManaForecast.Demand> committed,
            RangedJudgmentBudget.Spending previous,UncappedProgressionRules.Band band,boolean fixedMotion,boolean defensive,RangedCapacityLedger.Retained retained){
        if(owner==null||!owner.server.isSameThread()||choices==null||ledger==null||limits==null||pool==null||band==null
                ||!ledger.matches(owner.getUUID(),com.huntersandgates.power.PowerCombat.castSession(owner))||HunterMana.isFree(owner)
                ||emergencyNativePrice<1||weight<1||weight>384||!Double.isFinite(outputFraction)||outputFraction<0||outputFraction>1
                ||!Double.isFinite(firingLoad)||firingLoad<1||firingLoad>100)return workDenied(Denial.BAD_CONTEXT);
        var resource=RangedNativeRecovery.snapshot(owner).orElse(null);
        if(resource==null||!resource.current(owner))return workDenied(Denial.NO_RECOVERY_WINDOW);
        double intelligence=TemporaryStatBonusManager.effectiveIntelligence(owner);
        if(!Double.isFinite(intelligence)||intelligence<0||intelligence>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT)return workDenied(Denial.BAD_CONTEXT);
        RangedManaForecast.Window forecast;
        try{forecast=RangedManaForecast.estimate(committed);}catch(IllegalArgumentException|NullPointerException invalid){return workDenied(Denial.BAD_CONTEXT);}
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox(),16+committed.size()*2+(outputFraction==0?56:1)))return workDenied(Denial.WORK_BUDGET);
        ledger.tick(owner.server.getTickCount());var occupied=ledger.occupied();
        if(retained!=null&&(pool!=Pool.BLASTERS||!retained.belongsTo(ledger)||!retained.current(limits,owner.server.getTickCount())))return workDenied(Denial.BAD_CONTEXT);
        int capacity=switch(pool){case BLASTERS->limits.blasters();case BONES->limits.bones();case UTILITY->weight;};
        int used=switch(pool){case BLASTERS->occupied.blasters();case BONES->occupied.bones();case UTILITY->0;};
        if(retained!=null){capacity=retained.blasters();used=0;}
        if(used>capacity||weight>capacity-used)return workDenied(Denial.CAPACITY);
        double reserve=defensive?0:Math.max(choices.reserveMana(),2.0*emergencyNativePrice),protectedNow=reserve+forecast.dueSecond();
        if(!Double.isFinite(protectedNow)||resource.nativeMana()<=protectedNow)return workDenied(Denial.RESERVE);
        double recovered=resource.baseRecoveredLastSecond()+resource.stageRecoveredLastSecond();if(!Double.isFinite(recovered))return workDenied(Denial.BAD_CONTEXT);
        var snapshot=new RangedJudgmentBudget.Snapshot(intelligence,resource.nativeMana(),protectedNow,capacity,used,recovered);
        var proposed=RangedJudgmentBudget.strategy(snapshot,forecast.continuingPerSecond());
        var spending=choices.spending()==RangedPreferences.Spending.AUTO?hysteresis(previous,proposed,recovered,forecast.continuingPerSecond())
                :RangedJudgmentBudget.Spending.valueOf(choices.spending().name());
        double rateShare=switch(spending){case EMERGENCY->0;case CONSERVATIVE->.25;case BALANCED->.5;case AGGRESSIVE->.8;case OVERWHELMING->1;};
        double discretionary=resource.nativeMana()-protectedNow;
        double horizonAllowance=Math.max(0,(resource.nativeMana()-reserve+5*recovered-forecast.dueFiveSeconds())/5);
        double automaticAllowance=Math.min(discretionary,Math.max(0,Math.min(discretionary*rateShare,horizonAllowance)));
        var mode=JudgmentControl.mode(owner);
        double ceiling=JudgmentControl.ceiling(mode,intelligence);
        if(!fixedMotion&&outputFraction==0&&mode==JudgmentControl.Mode.UNRESTRICTED)outputFraction=1;
        boolean manual=outputFraction>0;Optional<RangedJudgmentBudget.WorkPlan> plan;
        // Only actual evasion spends the emergency pool. Ordinary Shortcut,
        // flight, utility and attacks never inherit this dodge-only discount.
        var dodgeBenefit=defensive&&fixedMotion&&pool==Pool.UTILITY?RangedManifestationController.actionBenefit(owner).orElse(null):null;
        Optional<RangedJudgmentBudget.WorkPlan> discounted=Optional.empty();
        if(dodgeBenefit!=null){
            var original=UncappedProgressionRules.quote(band,com.huntersandgates.progression.UncappedStatChannels.linearChannel(intelligence),0,weight*firingLoad);
            if(original.isEmpty())return workDenied(Denial.BAD_CONTEXT);
            int price=RangedManifestationRules.dodgeCost(original.getAsInt(),dodgeBenefit.intensity());
            // The same source must survive this planned debit to authorize
            // the benefit at activation. Otherwise ordinary unboosted defense
            // may still spend its original emergency bank without the aura.
            if(!dodgeBenefit.survivesDebit(price))dodgeBenefit=null;
            else{
                double after=resource.nativeMana()-price;
                if(price>0&&after>=protectedNow&&after<resource.nativeMana()
                        &&Math.abs(resource.nativeMana()-after-price)<1e-6)
                    discounted=Optional.of(new RangedJudgmentBudget.WorkPlan(weight,0,price));
            }
        }
        if(dodgeBenefit!=null)plan=discounted;
        else if(manual)plan=RangedJudgmentBudget.quoteWorkload(snapshot,weight,fixedMotion?0:JudgmentControl.requested(mode,intelligence,outputFraction),firingLoad,band);
        else{
            var automatic=new RangedJudgmentBudget.Snapshot(intelligence,resource.nativeMana(),resource.nativeMana()-automaticAllowance,capacity,used,recovered);
            plan=RangedJudgmentBudget.quoteWorkload(automatic,weight,ceiling,firingLoad,band);
            if(plan.isEmpty()){
                double low=0,high=ceiling;plan=RangedJudgmentBudget.quoteWorkload(automatic,weight,0,firingLoad,band);
                if(plan.isPresent())for(int n=0;n<56;n++){
                    double mid=low+(high-low)*.5;var candidate=RangedJudgmentBudget.quoteWorkload(automatic,weight,mid,firingLoad,band);
                    if(candidate.isPresent()){low=mid;plan=candidate;}else high=mid;
                }
            }
        }
        if(plan.isEmpty())return workDenied(manual?Denial.MANUAL_UNAFFORDABLE:Denial.NO_PAYABLE_OUTPUT);
        if(!resource.current(owner)||mode!=JudgmentControl.mode(owner))return workDenied(Denial.BAD_CONTEXT);
        return new WorkResult(Denial.NONE,Optional.of(new WorkQuote(owner,resource,choices,plan.orElseThrow(),spending,intelligence,protectedNow,recovered-forecast.continuingPerSecond(),retained==null?null:new RetainedObservation(retained,limits),dodgeBenefit)));
    }
    /** Source-owned upkeep pricing only. A native original paid source must
     * still separately issue the exact real positive debit before continuing. */
    static WorkResult retainedMaintenance(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            RangedCapacityLedger.Retained retained,int emergencyNativePrice,RangedJudgmentBudget.Spending previous){
        return retainedMaintenance(owner,choices,ledger,limits,retained,emergencyNativePrice,previous,List.of());
    }
    static WorkResult retainedMaintenance(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger ledger,RangedCapacityLedger.Limits limits,
            RangedCapacityLedger.Retained retained,int emergencyNativePrice,RangedJudgmentBudget.Spending previous,List<RangedManaForecast.Demand> committed){
        if(retained==null||retained.blasters()<1)return workDenied(Denial.BAD_CONTEXT);
        return workInternal(owner,choices,ledger,limits,Pool.BLASTERS,retained.blasters(),1,1,emergencyNativePrice,committed,previous,UncappedProgressionRules.Band.NOMINAL,true,false,retained);
    }
    private static WorkResult workDenied(Denial denial){return new WorkResult(denial,Optional.empty());}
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
