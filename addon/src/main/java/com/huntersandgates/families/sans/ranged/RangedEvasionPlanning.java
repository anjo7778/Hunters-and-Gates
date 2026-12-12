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
    private record Candidate(Kind kind,Vec3 destination,int work,List<AABB> envelopes,boolean diagonal){}
    public static final class Prepared {
        private final ServerPlayer owner;private final RangedThreatObservation.Snapshot observed;
        private final RangedMobilityRoute.Plan route;private final RangedManaPlanner.WorkQuote resource;private final Kind kind;
        private final List<AABB> envelopes;
        private final boolean airborne;private final double gravity;
        private Prepared(ServerPlayer owner,RangedThreatObservation.Snapshot observed,RangedMobilityRoute.Plan route,RangedManaPlanner.WorkQuote resource,Kind kind,List<AABB> envelopes){
            this.owner=owner;this.observed=observed;this.route=route;this.resource=resource;this.kind=kind;
            this.envelopes=List.copyOf(envelopes);
            airborne=!observed.grounded();gravity=observed.gravity();
        }
        public Kind kind(){return kind;}public Vec3 destination(){return route.destination();}
        public boolean airborne(){return airborne;}
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public RangedThreatObservation.Snapshot observation(){return observed;}
        public boolean currentObservation(ServerPlayer p){return p==owner&&resource.discountCurrent(p)&&RangedShortcutPlanning.motionReady(p)&&observed.current(p)&&route.observationCurrent()&&route.boundaryCurrent()
                &&(!airborne||RangedAirborneEvasion.metadata(p,gravity));}
        /** Full current-world forecast at the original final pre-debit boundary
         * and again after native commit observers, immediately before motion.
         * Bookkeeping retains original identity, action and boundary vetoes;
         * the complete current first-leg geometry is inside this forecast. */
        public Activation activationStatus(ServerPlayer p){
            if(p!=owner||!resource.discountCurrent(p)||!RangedShortcutPlanning.motionReady(p)||!observed.current(p)||airborne&&!RangedAirborneEvasion.metadata(p,gravity))return Activation.OBSERVATION;
            if(!route.observationCurrent()||!route.boundaryCurrent())return Activation.ROUTE;
            return observed.terrainCurrent(p)&&futureClear(p,envelopes,airborne,gravity,route.destination())?Activation.CURRENT:Activation.FORECAST;
        }
        public boolean currentActivation(ServerPlayer p){return activationStatus(p)==Activation.CURRENT;}
    }
    private RangedEvasionPlanning(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    private static boolean futureClear(ServerPlayer owner,List<AABB> envelopes,boolean airborne,double gravity,Vec3 destination){
        for(var envelope:new LinkedHashSet<>(envelopes))if(!owner.serverLevel().getWorldBorder().isWithinBounds(envelope))return false;
        return airborne?RangedAirborneEvasion.current(owner,gravity,destination)&&RangedMobilityRoute.airborneForecasts(owner,envelopes)
                :RangedMobilityRoute.supportedForecasts(owner,envelopes);
    }
    static List<Vec3> escapeDirections(Vec3 incoming){
        if(incoming==null||!Double.isFinite(incoming.lengthSqr()))throw new IllegalArgumentException("Observed finite direction required");
        var flat=new Vec3(incoming.x,0,incoming.z);if(flat.lengthSqr()<1e-8)throw new IllegalArgumentException("Horizontal direction required");
        var forward=flat.normalize();var side=new Vec3(-forward.z,0,forward.x);
        // Preserve original cardinal priority, then admit the four missing
        // diagonal proposals. All still need the SAME full joint forecasts,
        // one of at most six original world routes, and native paid admission.
        return List.of(side,side.scale(-1),forward,forward.scale(-1),side.add(forward).normalize(),
                side.scale(-1).add(forward).normalize(),side.subtract(forward).normalize(),side.scale(-1).subtract(forward).normalize());
    }
    public static Result prepare(ServerPlayer owner,RangedPreferences preferences,RangedCombatRuntime runtime,RangedDevelopmentLimits development,
            RangedThreatObservation.Snapshot observed,int emergency){
        if(owner==null||preferences==null||runtime==null||development==null||!runtime.live()||observed==null||!observed.current(owner))return deny(Denial.CONTEXT);
        if(!observed.currentlyThreatened())return deny(Denial.NO_PERCEIVED_THREAT);
        if(!RangedShortcutPlanning.motionReady(owner))return deny(Denial.ACTION_LOCK);
        if(!runtime.evasionAvailable())return deny(Denial.ACTION_LOCK);
        boolean airborne=!observed.grounded();
        if(airborne&&(!RangedAirborneEvasion.metadata(owner,observed.gravity())||Math.abs(observed.observedTranslation().y)>4))return deny(Denial.NO_JOINT_ROUTE);
        if(observed.nativeVelocity().horizontalDistanceSqr()>64||observed.observedTranslation().horizontalDistanceSqr()>64)return deny(Denial.NO_JOINT_ROUTE);
        var threats=observed.trajectories();int segments=threats.stream().mapToInt(t->t.segments().size()).sum();
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(8),32+6*segments))return deny(Denial.WORK_BUDGET);
        int horizon=threats.stream().flatMap(t->t.segments().stream()).mapToInt(RangedThreatTrajectory.Segment::afterTicks).max().orElse(1);
        var first=threats.stream().flatMap(t->t.segments().stream()).filter(s->s.intersects(owner.getBoundingBox())).min(Comparator.comparingInt(RangedThreatTrajectory.Segment::afterTicks)).orElseThrow();
        var incoming=first.to().subtract(first.from()).multiply(1,0,1);
        if(incoming.lengthSqr()<1e-8)incoming=owner.getLookAngle().multiply(1,0,1);
        if(incoming.lengthSqr()<1e-8)incoming=new Vec3(0,0,1);incoming=incoming.normalize();
        var directions=escapeDirections(incoming);
        var candidates=new ArrayList<Candidate>();var body=owner.getBoundingBox();double maximum=Math.min(8,development.quickShortcutRange);
        for(double distance:new double[]{1.25,2.5,maximum}){
            if(distance>maximum)continue;
            for(int directionIndex=0;directionIndex<directions.size();directionIndex++)for(var kind:Kind.values()){
                if(airborne&&kind!=Kind.STEP)continue;
                var direction=directions.get(directionIndex);
                var delta=direction.scale(distance);
                // Respect current voluntary horizontal input. Defense may
                // sidestep it, but must not reverse its actual direction.
                var voluntary=new Vec3(owner.xxa,0,owner.zza).yRot((float)Math.toRadians(-owner.getYRot()));
                if(voluntary.lengthSqr()<=.01)voluntary=observed.observedTranslation().multiply(1,0,1);
                if(voluntary.lengthSqr()>.01&&voluntary.normalize().dot(delta.normalize())<-.1)continue;
                var destination=owner.position().add(delta);
                var envelopes=airborne?RangedEvasionEnvelope.airborne(body,delta,observed.nativeVelocity(),observed.observedTranslation(),horizon,observed.gravity())
                        :RangedEvasionEnvelope.forecast(body,delta,observed.nativeVelocity(),observed.observedTranslation(),horizon,kind==Kind.STEP);
                if(RangedThreatTrajectory.avoidsAll(threats,envelopes))candidates.add(new Candidate(kind,destination,Math.max(1,(int)Math.ceil(distance/1.25))*(kind==Kind.SHORTCUT?2:1)+(airborne?1:0),List.copyOf(envelopes),directionIndex>=4));
            }
        }
        // New alternatives cannot crowd an existing cardinal route out of
        // the unchanged six expensive world checks. Preserve original order
        // first, then consider diagonals where that bounded search permits.
        candidates.sort(Comparator.comparing(Candidate::diagonal).thenComparingInt(Candidate::work).thenComparing(Candidate::kind).thenComparingDouble(c->c.destination().distanceToSqr(owner.position())));
        boolean clear=false,payable=false;int checked=0;
        // Analytic joint filtering precedes costly world queries. No native
        // guard is raised to search an unbounded crowd or dozens of routes.
        for(var candidate:candidates){
            if(++checked>6)break;
            var mode=candidate.kind()==Kind.STEP?(airborne?RangedMobilityRoute.Mode.AERIAL_STEP:RangedMobilityRoute.Mode.GROUND_STEP):RangedMobilityRoute.Mode.SHORTCUT;
            var routing=RangedMobilityRoute.prepare(owner,candidate.destination(),mode,maximum,box->owner.serverLevel().getWorldBorder().isWithinBounds(box));
            if(routing.denial()==RangedMobilityRoute.Denial.WORK_BUDGET)return deny(Denial.WORK_BUDGET);
            var route=routing.plan().orElse(null);if(route==null)continue;clear=true;
            var priced=RangedManaPlanner.emergencyMotion(owner,preferences,runtime.capacity(),new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),Math.multiplyExact(candidate.work(),runtime.evasionWeight()),emergency,runtime.spending());
            if(priced.denial()==RangedManaPlanner.Denial.WORK_BUDGET)return deny(Denial.WORK_BUDGET);
            if(priced.denial()==RangedManaPlanner.Denial.BAD_CONTEXT||priced.denial()==RangedManaPlanner.Denial.NO_RECOVERY_WINDOW)return deny(Denial.CONTEXT);
            var resource=priced.quote().orElse(null);if(resource==null)continue;
            payable=true;
            var prepared=new Prepared(owner,observed,route,resource,candidate.kind(),candidate.envelopes());
            if(prepared.currentActivation(owner)&&resource.current(owner,preferences))return new Result(Denial.NONE,Optional.of(prepared));
        }
        return deny(clear&&!payable?Denial.RESOURCE:Denial.NO_JOINT_ROUTE);
    }
}
