package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.TemporaryStatBonusManager;

/** One immutable Gaster request across actual target observations, shared
 * weighted capacity, selected native output/price, charge timing and loaded
 * beam geometry. This PREPARES ONLY: earned unlocks, actor migration, original
 * native admission/payment/cooldown, reservation and source activation remain
 * mandatory. No handler or controller is registered by this staged class. */
public final class RangedGasterPlanning {
    public enum Denial { NONE,BAD_CONTEXT,STALE,NO_TARGET,FOCUS_REQUIRED,LOCKED_TYPE,CAPACITY,INVALID_MANUAL,
        RESOURCE,GEOMETRY }
    public record Result(Denial denial,Optional<Prepared> plan,RangedManaPlanner.Denial resourceReason,
                         RangedBlasterGeometryPlan.Denial geometryReason){}
    public record Charge(int node,int firstFireInTicks){}
    public static final class Prepared {
        private final ServerPlayer owner;
        private final UUID session;
        private final RangedPreferences choices;
        private final RangedCapacityLedger capacity;
        private final RangedCapacityLedger.Occupied occupied;
        private final RangedManaPlanner.Quote resource;
        private final RangedBlasterGeometryPlan.Plan geometry;
        private final RangedPreferences.Firing firing;
        private final List<Charge> charges;
        private final List<Charge> originalCharges;
        private final RangedManifestationController.ActionBenefit chargeBenefit;
        private Prepared(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger capacity,
                RangedCapacityLedger.Occupied occupied,RangedManaPlanner.Quote resource,
                RangedBlasterGeometryPlan.Plan geometry,RangedPreferences.Firing firing,List<Charge> charges,List<Charge> originalCharges,
                RangedManifestationController.ActionBenefit chargeBenefit){
            this.owner=owner;session=PowerCombat.castSession(owner);this.choices=choices;this.capacity=capacity;
            this.occupied=occupied;this.resource=resource;this.geometry=geometry;this.firing=firing;this.charges=List.copyOf(charges);
            this.originalCharges=List.copyOf(originalCharges);this.chargeBenefit=chargeBenefit;
        }
        public RangedManaPlanner.Quote resource(){return resource;}
        public RangedBlasterGeometryPlan.Plan geometry(){return geometry;}
        public RangedPreferences.Firing firing(){return firing;}
        public List<Charge> charges(){return charges;}
        List<Charge> originalCharges(){return originalCharges;}
        RangedManifestationRules.Intensity chargeIntensity(){return chargeBenefit==null?null:chargeBenefit.intensity();}
        /** Exact original source/interval at native prepayment and activation. */
        public boolean chargeBenefitCurrent(){return chargeBenefit==null||chargeBenefit.current(owner);}
        /** Continuing paid charges may use later genuinely paid intervals of
         * this same source only while its exact paid intensity is unchanged. */
        boolean chargeBenefitActive(){return chargeBenefit==null||chargeBenefit.active(owner);}
        /** Before capacity reservation and original native debit only. The
         * native invocation must own the exact prepared object and its output;
         * a matching record, UUID or successful decoder cannot fund effects. */
        public boolean current(ServerPlayer actor,RangedPreferences liveChoices){
            return actor==owner&&PowerCombat.isCurrentSession(owner,session)&&resource.current(owner,liveChoices)
                    &&choices.equals(liveChoices)&&capacity.matches(owner.getUUID(),session)
                    &&capacity.occupied().equals(occupied)&&geometry.currentObservation(owner)&&chargeBenefitCurrent();
        }
    }
    private RangedGasterPlanning(){}
    private static Result denied(Denial reason){return new Result(reason,Optional.empty(),RangedManaPlanner.Denial.NONE,RangedBlasterGeometryPlan.Denial.NONE);}
    /** development/titanUnlocked are read-only proposals from the future actual
     * earned owner, NOT admission authority. committedDamage is the owning
     * coordinator's bounded estimate from already paid charging sources. It
     * only reduces optional allocation and never creates an extra paid attack. */
    public static Result prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observation,
            RangedCapacityLedger capacity,RangedDevelopmentLimits development,boolean titanUnlocked,
            List<RangedManaForecast.Demand> commitments,Map<UUID,Double> committedDamage,
            RangedJudgmentBudget.Spending previous,int emergencyNativePrice,double nativeReach){
        return prepareInternal(owner,choices,observation,capacity,development,titanUnlocked,commitments,committedDamage,previous,emergencyNativePrice,nativeReach,null,null);
    }
    /** Read-only continued-work planning for exactly one original occupied
     * source. It cannot create a lease, release capacity, debit MP or fire. */
    static Result prepareRetained(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observation,
            RangedCapacityLedger capacity,RangedCapacityLedger.Retained retained,RangedDevelopmentLimits development,boolean titanUnlocked,
            List<RangedManaForecast.Demand> commitments,Map<UUID,Double> committedDamage,RangedJudgmentBudget.Spending previous,int emergencyNativePrice,double nativeReach){
        return prepareRetained(owner,choices,observation,capacity,retained,development,titanUnlocked,commitments,committedDamage,previous,emergencyNativePrice,nativeReach,null);
    }
    static Result prepareRetained(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observation,
            RangedCapacityLedger capacity,RangedCapacityLedger.Retained retained,RangedDevelopmentLimits development,boolean titanUnlocked,
            List<RangedManaForecast.Demand> commitments,Map<UUID,Double> committedDamage,RangedJudgmentBudget.Spending previous,int emergencyNativePrice,double nativeReach,RangedBlasterGeometryPlan.Placement placement){
        if(retained==null)return denied(Denial.BAD_CONTEXT);
        return prepareInternal(owner,choices,observation,capacity,development,titanUnlocked,commitments,committedDamage,previous,emergencyNativePrice,nativeReach,retained,placement);
    }
    private static Result prepareInternal(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observation,
            RangedCapacityLedger capacity,RangedDevelopmentLimits development,boolean titanUnlocked,
            List<RangedManaForecast.Demand> commitments,Map<UUID,Double> committedDamage,RangedJudgmentBudget.Spending previous,int emergencyNativePrice,double nativeReach,RangedCapacityLedger.Retained retained,RangedBlasterGeometryPlan.Placement placement){
        if(owner==null||!owner.server.isSameThread()||choices==null||capacity==null||development==null
                ||committedDamage==null||committedDamage.size()>256)return denied(Denial.BAD_CONTEXT);
        if(observation==null||!observation.belongsTo(owner))return denied(Denial.STALE);
        if(!capacity.matches(owner.getUUID(),PowerCombat.castSession(owner)))return denied(Denial.BAD_CONTEXT);
        capacity.tick(owner.server.getTickCount());var occupied=capacity.occupied();
        if(retained!=null&&(!retained.belongsTo(capacity)||!retained.current(RangedEarnedDevelopment.limits(owner,development),owner.server.getTickCount())))return denied(Denial.STALE);
        int free=retained==null?RangedEarnedDevelopment.limits(owner,development).blasters()-occupied.blasters():retained.blasters();if(free<1)return denied(Denial.CAPACITY);
        var g=choices.gaster();var targets=observation.targets();
        if(g.targeting()!=RangedPreferences.Targeting.AUTO||targets.stream().anyMatch(RangedCombatObservation.Target::focused)){
            targets=targets.stream().filter(RangedCombatObservation.Target::focused).toList();
            if(targets.isEmpty())return denied(Denial.FOCUS_REQUIRED);
        }
        if(targets.isEmpty())return denied(Denial.NO_TARGET);
        if(!titanUnlocked&&(g.type()==RangedPreferences.BlasterType.TITAN||g.type()==RangedPreferences.BlasterType.MIXED))
            return denied(Denial.LOCKED_TYPE);
        var remaining=new HashMap<UUID,Double>();
        for(var target:targets){
            double committed=committedDamage.getOrDefault(target.id(),0.0);
            if(!Double.isFinite(committed)||committed<0)return denied(Denial.BAD_CONTEXT);
            remaining.put(target.id(),Math.max(0,(double)target.health()+target.absorption()-committed));
        }
        boolean manualCount=g.quantity()>0;
        if(!manualCount)targets=targets.stream().filter(target->remaining.get(target.id())>0).toList();
        if(targets.isEmpty())return denied(Denial.NO_TARGET);
        double intelligence=TemporaryStatBonusManager.effectiveIntelligence(owner);
        if(!Double.isFinite(intelligence)||intelligence<0||intelligence>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT)
            return denied(Denial.BAD_CONTEXT);
        // Upper bound for automatic head count only. Final allocation below
        // and actual pulses use the output selected by the native-priced plan.
        double forecast=JudgmentControl.forecast(JudgmentControl.mode(owner),intelligence,g.outputFraction());
        double potential=RangedJudgmentBudget.gasterPulse(forecast,g.type()==RangedPreferences.BlasterType.TITAN,1);
        double unmet=0;for(var target:targets)unmet+=remaining.get(target.id());
        // A durable boss can use more than one available point. Head count
        // follows genuinely observed remaining health/absorption and shared
        // capacity, rather than being fixed to one skull per target forever.
        // Unknown resistance remains unknown; real hit admission is separate.
        int requested=manualCount?g.quantity():(int)Math.max(1,Math.min(free,Math.ceil(unmet/Math.max(1,potential))));
        if(g.type()==RangedPreferences.BlasterType.MIXED&&requested<2){
            if(manualCount)return denied(Denial.INVALID_MANUAL);requested=2;
        }
        if(g.firing()==RangedPreferences.Firing.SINGLE&&requested>1){
            if(manualCount)return denied(Denial.INVALID_MANUAL);requested=1;
        }
        boolean clustered=targets.stream().anyMatch(one->targetsNearby(one,observation)>=3);
        var kinds=new ArrayList<RangedBlasterGeometryPlan.Kind>();int points=0;
        for(int i=0;i<requested;i++){
            var kind=switch(g.type()){
                case STANDARD->RangedBlasterGeometryPlan.Kind.STANDARD;
                case TITAN->RangedBlasterGeometryPlan.Kind.TITAN;
                case MIXED->i%2==0?RangedBlasterGeometryPlan.Kind.TITAN:RangedBlasterGeometryPlan.Kind.STANDARD;
                case AUTO->titanUnlocked&&clustered&&i==0&&free>=3&&(!manualCount||free>=requested+2)
                        ?RangedBlasterGeometryPlan.Kind.TITAN:RangedBlasterGeometryPlan.Kind.STANDARD;
            };
            if(points+kind.points>free){if(manualCount)return denied(Denial.CAPACITY);break;}
            kinds.add(kind);points+=kind.points;
        }
        if(kinds.isEmpty()||g.type()==RangedPreferences.BlasterType.MIXED
                &&!(kinds.contains(RangedBlasterGeometryPlan.Kind.STANDARD)&&kinds.contains(RangedBlasterGeometryPlan.Kind.TITAN)))
            return denied(Denial.CAPACITY);
        var firing=g.firing()==RangedPreferences.Firing.AUTO?kinds.size()==1?RangedPreferences.Firing.SINGLE
                :clustered?RangedPreferences.Firing.VOLLEY:RangedPreferences.Firing.SEQUENTIAL:g.firing();
        double work=switch(firing){case RAPID->2;case CONTINUOUS->3;case SWEEPING->1.5;case CHARGED->2;default->1;};
        var limits=RangedEarnedDevelopment.limits(owner,development);
        var priced=price(owner,choices,capacity,limits,kinds,work,emergencyNativePrice,commitments,previous,retained);
        // Type Auto may replace an unaffordable Titan selection with Standard;
        // explicit Standard/Titan/Mixed choices remain unchanged. No terrain
        // work or native action has happened during these price-only attempts.
        if(retryable(priced)&&g.type()==RangedPreferences.BlasterType.AUTO&&kinds.contains(RangedBlasterGeometryPlan.Kind.TITAN)){
            kinds.clear();for(int i=0;i<requested&&i<free;i++)kinds.add(RangedBlasterGeometryPlan.Kind.STANDARD);
            priced=price(owner,choices,capacity,limits,kinds,work,emergencyNativePrice,commitments,previous,retained);
        }
        if(retryable(priced)&&!manualCount&&kinds.size()>1){
            int minimum=g.type()==RangedPreferences.BlasterType.MIXED?2:1;
            int low=minimum,high=kinds.size()-1,best=0;RangedManaPlanner.Result bestPrice=null;
            // Prefix compositions are monotonic in weighted cost. At most
            // seven bounded price observations select a smaller Auto count.
            for(int pass=0;pass<7&&low<=high;pass++){
                int count=low+(high-low)/2;
                var candidate=price(owner,choices,capacity,limits,kinds.subList(0,count),work,emergencyNativePrice,commitments,previous,retained);
                if(candidate.quote().isPresent()){best=count;bestPrice=candidate;low=count+1;}
                else if(retryable(candidate))high=count-1;
                else return new Result(Denial.RESOURCE,Optional.empty(),candidate.denial(),RangedBlasterGeometryPlan.Denial.NONE);
            }
            if(bestPrice!=null){kinds=new ArrayList<>(kinds.subList(0,best));priced=bestPrice;}
        }
        if(priced.quote().isEmpty())return new Result(Denial.RESOURCE,Optional.empty(),priced.denial(),RangedBlasterGeometryPlan.Denial.NONE);
        Result first=null;
        // Only a NEW Auto-count request may reduce its selected batch after
        // known geometry failure. Manual counts and occupied retained sources
        // remain exact. Every candidate is rebuilt/repriced before any debit.
        var variants=new ArrayList<List<RangedBlasterGeometryPlan.Kind>>();variants.add(List.copyOf(kinds));
        // Type Auto may choose Standard when its optional Titan cannot fit.
        // Explicit types and retained allocated sources never change here;
        // manual count/output/formation/firing remain exactly requested.
        if(retained==null&&g.type()==RangedPreferences.BlasterType.AUTO&&kinds.contains(RangedBlasterGeometryPlan.Kind.TITAN))
            variants.add(java.util.Collections.nCopies(kinds.size(),RangedBlasterGeometryPlan.Kind.STANDARD));
        for(var composition:variants)for(int count:geometryCounts(composition.size(),!manualCount&&retained==null,g.type())){
            if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(64),16+count*(1+targets.size()/8)))
                return new Result(Denial.GEOMETRY,Optional.empty(),RangedManaPlanner.Denial.NONE,RangedBlasterGeometryPlan.Denial.WORK_BUDGET);
            var selected=List.copyOf(composition.subList(0,count));
            var candidate=composition==variants.getFirst()&&count==kinds.size()?priced:price(owner,choices,capacity,limits,selected,work,emergencyNativePrice,commitments,previous,retained);
            if(candidate.quote().isEmpty()){
                if(retryable(candidate))continue;
                return new Result(Denial.RESOURCE,Optional.empty(),candidate.denial(),RangedBlasterGeometryPlan.Denial.NONE);
            }
            var result=place(owner,choices,observation,capacity,occupied,candidate.quote().orElseThrow(),selected,firing,targets,remaining,nativeReach,placement);
            if(result.plan().isPresent())return result;
            if(first==null)first=result;
            if(result.denial()!=Denial.GEOMETRY||!retryGeometry(result.geometryReason()))return result;
        }
        return first==null?denied(Denial.RESOURCE):first;
    }
    static List<Integer> geometryCounts(int count,boolean canReduce,RangedPreferences.BlasterType type){
        int minimum=type==RangedPreferences.BlasterType.MIXED?2:1;
        if(type==null||count<minimum||count>72)throw new IllegalArgumentException("Complete bounded blaster batch required");
        if(!canReduce)return List.of(count);
        var result=new ArrayList<Integer>();
        for(int next=count;next>=minimum;next=next==minimum?0:Math.max(minimum,next/2))result.add(next);
        return List.copyOf(result);
    }
    private static boolean retryGeometry(RangedBlasterGeometryPlan.Denial reason){
        return reason==RangedBlasterGeometryPlan.Denial.NO_CLEAR_MUZZLE||reason==RangedBlasterGeometryPlan.Denial.NODE_OVERLAP
                ||reason==RangedBlasterGeometryPlan.Denial.OBSTRUCTED_TARGET||reason==RangedBlasterGeometryPlan.Denial.OUT_OF_REACH;
    }
    private static Result place(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observation,RangedCapacityLedger capacity,
            RangedCapacityLedger.Occupied occupied,RangedManaPlanner.Quote resource,List<RangedBlasterGeometryPlan.Kind> kinds,RangedPreferences.Firing firing,
            List<RangedCombatObservation.Target> targets,Map<UUID,Double> unmet,double nativeReach,RangedBlasterGeometryPlan.Placement placement){
        var g=choices.gaster();var remaining=new double[targets.size()];
        for(int i=0;i<targets.size();i++)remaining[i]=unmet.get(targets.get(i).id());
        if(g.firing()==RangedPreferences.Firing.AUTO&&kinds.size()==1)firing=RangedPreferences.Firing.SINGLE;
        var assignment=new ArrayList<UUID>(kinds.size());
        for(var kind:kinds){
            // Estimate only observed health plus absorption minus already
            // committed output. Unknown resistance is never treated as a hit.
            // The private paid path applies this selected-output curve once.
            // This remains only a forecast; actual native events prove hits.
            double damage=RangedJudgmentBudget.beamDamage(resource.numerical(),12,kind==RangedBlasterGeometryPlan.Kind.TITAN);
            int selected=usefulTarget(remaining,damage);assignment.add(targets.get(selected).id());
            remaining[selected]=Math.max(0,remaining[selected]-damage);
        }
        if(g.firing()==RangedPreferences.Firing.AUTO&&new java.util.HashSet<>(assignment).size()<assignment.size())
            firing=RangedPreferences.Firing.VOLLEY;
        var placed=RangedBlasterGeometryPlan.prepare(owner,observation,g,kinds,nativeReach,assignment,placement);
        if(placed.plan().isEmpty())return new Result(Denial.GEOMETRY,Optional.empty(),RangedManaPlanner.Denial.NONE,placed.denial());
        var benefit=RangedManifestationController.actionBenefit(owner).orElse(null);
        boolean gate=RangedAuthorityController.gateRequest(owner);
        var originalCharges=gateTiming(gate,g.firing(),chargeSchedule(firing,kinds,null));
        var charges=benefit==null?originalCharges:gateTiming(gate,g.firing(),chargeSchedule(firing,kinds,benefit.intensity()));
        var prepared=new Prepared(owner,choices,capacity,occupied,resource,placed.plan().orElseThrow(),firing,charges,originalCharges,benefit);
        return prepared.current(owner,choices)?new Result(Denial.NONE,Optional.of(prepared),RangedManaPlanner.Denial.NONE,RangedBlasterGeometryPlan.Denial.NONE):denied(Denial.STALE);
    }
    /** Forecast-only priority over the SAME already observed allowed bodies.
     * Finish the largest useful killable remainder; otherwise concentrate on
     * the most wounded uncovered body. Stable observation order breaks ties.
     * Already committed damage is subtracted before this policy. Unknown
     * resistance remains unknown: no predicted kill is an actual outcome.
     * Explicit focus is already a one-body list. If exact manual/retained
     * counts cover everything, retain that original first body rather than
     * silently changing the paid count, type, output or target entitlement. */
    static int usefulTarget(double[] unmet,double forecast){
        if(unmet==null||unmet.length<1||unmet.length>RangedCombatObservation.MAX_TARGETS||!Double.isFinite(forecast)||forecast<=0)
            throw new IllegalArgumentException("Bounded finite observed unmet health and original shot forecast required");
        int finish=-1,wounded=-1;
        for(int i=0;i<unmet.length;i++){
            double value=unmet[i];if(!Double.isFinite(value)||value<0)throw new IllegalArgumentException("Invalid observed remaining health");
            if(value==0)continue;
            if(value<=forecast&&(finish<0||value>unmet[finish]))finish=i;
            if(wounded<0||value<unmet[wounded])wounded=i;
        }
        return finish>=0?finish:wounded>=0?wounded:0;
    }
    /** Pure bounded scheduling, never source, payment or activation rights. */
    // JudgmentGateLayout uses three warning beats at 24, 32 and 40 ticks.
    // The integrated Gate buys the existing Gaster root separately from
    // Bones. Spread only its already priced Auto batch, with no extra shot,
    // target or capacity. A slower native charge always wins. Apply the
    // same warning floor to both sides of Manifestation timing rollback.
    static List<Charge> gateTiming(boolean gate,RangedPreferences.Firing requested,List<Charge> nativeCharges){
        if(!gate || requested!=RangedPreferences.Firing.AUTO)return nativeCharges;
        var timed=new ArrayList<Charge>(nativeCharges.size());
        for(var charge:nativeCharges){
            int warning=24+8*(charge.node()%3);
            timed.add(new Charge(charge.node(),Math.max(warning,charge.firstFireInTicks())));
        }
        return List.copyOf(timed);
    }

    static List<Charge> chargeSchedule(RangedPreferences.Firing firing,List<RangedBlasterGeometryPlan.Kind> kinds,RangedManifestationRules.Intensity intensity){
        if(firing==null||firing==RangedPreferences.Firing.AUTO||kinds==null||kinds.isEmpty()||kinds.size()>72||kinds.stream().anyMatch(java.util.Objects::isNull)
                ||firing==RangedPreferences.Firing.SINGLE&&kinds.size()!=1)throw new IllegalArgumentException("Resolved bounded original firing mode required");
        var charges=new ArrayList<Charge>(kinds.size());
        int sharedCharge=kinds.stream().mapToInt(kind->RangedManifestationRules.gasterCharge(kind.chargeTicks,kind==RangedBlasterGeometryPlan.Kind.TITAN,intensity)).max().orElseThrow();
        for(int i=0;i<kinds.size();i++){
            var kind=kinds.get(i);int ready=RangedManifestationRules.gasterCharge(kind.chargeTicks,kind==RangedBlasterGeometryPlan.Kind.TITAN,intensity);
            int delay=switch(firing){case VOLLEY->sharedCharge-ready;case SEQUENTIAL->i*3;case RAPID->i;
                case CHARGED->8;case DELAYED->20;case SWEEPING->i*2;default->0;};
            charges.add(new Charge(i,ready+delay));
        }
        return List.copyOf(charges);
    }
    private static int targetsNearby(RangedCombatObservation.Target center,RangedCombatObservation observation){
        int count=0;for(var other:observation.targets())if(center.position().distanceToSqr(other.position())<=16)count++;return count;
    }
    private static boolean retryable(RangedManaPlanner.Result price){
        return price.quote().isEmpty()&&(price.denial()==RangedManaPlanner.Denial.MANUAL_UNAFFORDABLE
                ||price.denial()==RangedManaPlanner.Denial.NO_PAYABLE_OUTPUT);
    }
    private static RangedManaPlanner.Result price(ServerPlayer owner,RangedPreferences choices,RangedCapacityLedger capacity,
            RangedCapacityLedger.Limits limits,List<RangedBlasterGeometryPlan.Kind> kinds,double work,int emergency,
            List<RangedManaForecast.Demand> commitments,RangedJudgmentBudget.Spending previous,RangedCapacityLedger.Retained retained){
        int titan=(int)kinds.stream().filter(kind->kind==RangedBlasterGeometryPlan.Kind.TITAN).count();
        return retained==null?RangedManaPlanner.blasters(owner,choices,capacity,limits,kinds.size()-titan,titan,work,emergency,commitments,previous,UncappedProgressionRules.Band.NOMINAL)
                :RangedManaPlanner.retainedBlasters(owner,choices,capacity,limits,retained,kinds.size()-titan,titan,work,emergency,commitments,previous,UncappedProgressionRules.Band.NOMINAL);
    }
}
