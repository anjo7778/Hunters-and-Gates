package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import com.huntersandgates.progression.UncappedStatChannels;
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
        double potential=UncappedStatChannels.legacyMagic(12,intelligence);
        if(g.type()==RangedPreferences.BlasterType.TITAN)potential=potential*2.5;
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
        if(g.firing()==RangedPreferences.Firing.AUTO&&kinds.size()==1)firing=RangedPreferences.Firing.SINGLE;
        var resource=priced.quote().orElseThrow();
        var assignment=new ArrayList<UUID>(kinds.size());
        for(var kind:kinds){
            // Estimate only observed health plus absorption minus already
            // committed output. Unknown resistance is never treated as a hit.
            // Stable order breaks ties; focus stays within its sole allowed body.
            var selected=targets.getFirst();
            for(var candidate:targets)if(remaining.get(candidate.id())>remaining.get(selected.id()))selected=candidate;
            assignment.add(selected.id());
            // The private paid path applies this selected-output curve once.
            // This remains only a forecast; actual native events prove hits.
            double damage=RangedJudgmentBudget.beamDamage(resource.numerical(),12,kind==RangedBlasterGeometryPlan.Kind.TITAN);
            remaining.compute(selected.id(),(id,value)->Math.max(0,value-damage));
        }
        if(g.firing()==RangedPreferences.Firing.AUTO&&new java.util.HashSet<>(assignment).size()<assignment.size())
            firing=RangedPreferences.Firing.VOLLEY;
        var placed=RangedBlasterGeometryPlan.prepare(owner,observation,g,kinds,nativeReach,assignment,placement);
        if(placed.plan().isEmpty())return new Result(Denial.GEOMETRY,Optional.empty(),RangedManaPlanner.Denial.NONE,placed.denial());
        var benefit=RangedManifestationController.actionBenefit(owner).orElse(null);
        var originalCharges=chargeSchedule(firing,kinds,null);
        var charges=benefit==null?originalCharges:chargeSchedule(firing,kinds,benefit.intensity());
        var prepared=new Prepared(owner,choices,capacity,occupied,resource,placed.plan().orElseThrow(),firing,charges,originalCharges,benefit);
        return prepared.current(owner,choices)?new Result(Denial.NONE,Optional.of(prepared),RangedManaPlanner.Denial.NONE,RangedBlasterGeometryPlan.Denial.NONE):denied(Denial.STALE);
    }
    /** Pure bounded scheduling, never source, payment or activation rights. */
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
