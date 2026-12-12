package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.*;

/** Current perceived attack plus joint loaded route/resource preparation only.
 * No health/hurt hook, movement, cooldown, funding or debit is issued here. */
public final class RangedEvasionPlanning {
    public enum Kind { STEP,SHORTCUT }
    public enum Activation { CURRENT,OBSERVATION,ROUTE,FORECAST }
    public enum Denial { NONE,CONTEXT,NO_PERCEIVED_THREAT,ACTION_LOCK,WORK_BUDGET,NO_JOINT_ROUTE,RESOURCE }
    public record Result(Denial denial,Optional<Prepared> prepared){}
    private record Candidate(Kind kind,Vec3 destination,int work,List<AABB> envelopes){}
    public static final class Prepared {
        private final ServerPlayer owner;private final RangedThreatObservation.Snapshot observed;
        private final RangedMobilityRoute.Plan route;private final RangedManaPlanner.WorkQuote resource;private final Kind kind;
        private final List<AABB> envelopes;
        private Prepared(ServerPlayer owner,RangedThreatObservation.Snapshot observed,RangedMobilityRoute.Plan route,RangedManaPlanner.WorkQuote resource,Kind kind,List<AABB> envelopes){
            this.owner=owner;this.observed=observed;this.route=route;this.resource=resource;this.kind=kind;
            this.envelopes=List.copyOf(envelopes);
        }
        public Kind kind(){return kind;}public Vec3 destination(){return route.destination();}
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public RangedThreatObservation.Snapshot observation(){return observed;}
        public boolean currentObservation(ServerPlayer p){return p==owner&&RangedShortcutPlanning.motionReady(p)&&resource.benefitCurrent(p)
                &&observed.current(p)&&route.observationCurrent()&&route.boundaryCurrent();}
        /** Full current-world forecast at the original final pre-debit boundary
         * and again after native commit observers, immediately before motion.
         * Bookkeeping retains original identity, action and boundary vetoes;
         * the complete current first-leg geometry is inside this forecast. */
        public Activation activationStatus(ServerPlayer p){
            if(p!=owner||!RangedShortcutPlanning.motionReady(p)||!resource.benefitCurrent(p)||!observed.current(p))return Activation.OBSERVATION;
            if(!route.observationCurrent()||!route.boundaryCurrent())return Activation.ROUTE;
            return futureClear(p,envelopes)?Activation.CURRENT:Activation.FORECAST;
        }
        public boolean currentActivation(ServerPlayer p){return activationStatus(p)==Activation.CURRENT;}
    }
    private RangedEvasionPlanning(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    private static boolean futureClear(ServerPlayer owner,List<AABB> envelopes){
        for(var envelope:new LinkedHashSet<>(envelopes))if(!owner.serverLevel().getWorldBorder().isWithinBounds(envelope)||!RangedMobilityRoute.supportedForecast(owner,envelope))return false;
        return true;
    }
    public static Result prepare(ServerPlayer owner,RangedPreferences preferences,RangedCombatRuntime runtime,RangedDevelopmentLimits development,
            RangedThreatObservation.Snapshot observed,int emergency){
        if(owner==null||preferences==null||runtime==null||development==null||!runtime.live()||observed==null||!observed.current(owner))return deny(Denial.CONTEXT);
        if(!observed.currentlyThreatened())return deny(Denial.NO_PERCEIVED_THREAT);
        if(!RangedShortcutPlanning.motionReady(owner))return deny(Denial.ACTION_LOCK);
        if(!runtime.evasionAvailable())return deny(Denial.ACTION_LOCK);
        if(observed.nativeVelocity().horizontalDistanceSqr()>64||observed.observedTranslation().horizontalDistanceSqr()>64)return deny(Denial.NO_JOINT_ROUTE);
        var threats=observed.trajectories();int segments=threats.stream().mapToInt(t->t.segments().size()).sum();
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(8),32+3*segments))return deny(Denial.WORK_BUDGET);
        int horizon=threats.stream().flatMap(t->t.segments().stream()).mapToInt(RangedThreatTrajectory.Segment::afterTicks).max().orElse(1);
        var first=threats.stream().flatMap(t->t.segments().stream()).filter(s->s.intersects(owner.getBoundingBox())).min(Comparator.comparingInt(RangedThreatTrajectory.Segment::afterTicks)).orElseThrow();
        var incoming=first.to().subtract(first.from()).multiply(1,0,1);
        if(incoming.lengthSqr()<1e-8)incoming=owner.getLookAngle().multiply(1,0,1);
        if(incoming.lengthSqr()<1e-8)incoming=new Vec3(0,0,1);incoming=incoming.normalize();
        var side=new Vec3(-incoming.z,0,incoming.x);var directions=List.of(side,side.scale(-1),incoming,incoming.scale(-1));
        var candidates=new ArrayList<Candidate>();var body=owner.getBoundingBox();double maximum=Math.min(8,development.quickShortcutRange);
        for(double distance:new double[]{1.25,2.5,maximum}){
            if(distance>maximum)continue;
            for(var direction:directions)for(var kind:Kind.values()){
                var delta=direction.scale(distance);
                // Respect current voluntary horizontal input. Defense may
                // sidestep it, but must not reverse its actual direction.
                var voluntary=new Vec3(owner.xxa,0,owner.zza).yRot((float)Math.toRadians(-owner.getYRot()));
                if(voluntary.lengthSqr()<=.01)voluntary=observed.observedTranslation().multiply(1,0,1);
                if(voluntary.lengthSqr()>.01&&voluntary.normalize().dot(delta.normalize())<-.1)continue;
                var destination=owner.position().add(delta);
                var envelopes=RangedEvasionEnvelope.forecast(body,delta,observed.nativeVelocity(),observed.observedTranslation(),horizon,kind==Kind.STEP);
                if(RangedThreatTrajectory.avoidsAll(threats,envelopes))candidates.add(new Candidate(kind,destination,Math.max(1,(int)Math.ceil(distance/1.25))*(kind==Kind.SHORTCUT?2:1),List.copyOf(envelopes)));
            }
        }
        candidates.sort(Comparator.comparingInt(Candidate::work).thenComparing(Candidate::kind).thenComparingDouble(c->c.destination().distanceToSqr(owner.position())));
        boolean clear=false;int checked=0;
        // Analytic joint filtering precedes costly world queries. No native
        // guard is raised to search an unbounded crowd or dozens of routes.
        for(var candidate:candidates){
            if(++checked>6)break;
            var mode=candidate.kind()==Kind.STEP?RangedMobilityRoute.Mode.GROUND_STEP:RangedMobilityRoute.Mode.SHORTCUT;
            var route=RangedMobilityRoute.prepare(owner,candidate.destination(),mode,maximum,box->owner.serverLevel().getWorldBorder().isWithinBounds(box)).plan().orElse(null);
            if(route==null)continue;clear=true;
            var resource=RangedManaPlanner.emergencyMotion(owner,preferences,runtime.capacity(),RangedEarnedDevelopment.limits(owner,development),Math.multiplyExact(candidate.work(),runtime.evasionWeight()),emergency,runtime.spending()).quote().orElse(null);
            if(resource==null)continue;
            var prepared=new Prepared(owner,observed,route,resource,candidate.kind(),candidate.envelopes());
            if(prepared.currentActivation(owner)&&resource.current(owner,preferences))return new Result(Denial.NONE,Optional.of(prepared));
        }
        return deny(clear?Denial.RESOURCE:Denial.NO_JOINT_ROUTE);
    }
}
