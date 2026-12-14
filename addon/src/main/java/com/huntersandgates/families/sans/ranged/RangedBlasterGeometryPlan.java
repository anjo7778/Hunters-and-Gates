package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Native loaded placement/trajectory preparation for an exact requested batch.
 * No cost, cooldown, capacity reservation, earned-stage check, effect lease,
 * spawn or hit is issued here. The future shared director must select only
 * actually unlocked options, quote the same immutable output, reserve shared
 * capacity and obtain original native funding before presentation/activation.
 * Staged only; this is not the full adaptive combat director. */
public final class RangedBlasterGeometryPlan {
    public enum Kind {
        STANDARD(RangedDevelopmentLimits.STANDARD_BLASTER_WEIGHT,RangedDevelopmentLimits.STANDARD_BEAM_WIDTH,
                .495,.13f,RangedDevelopmentLimits.STANDARD_CHARGE_TICKS),
        TITAN(RangedDevelopmentLimits.TITAN_BLASTER_WEIGHT,RangedDevelopmentLimits.TITAN_BEAM_WIDTH,
                .495*RangedDevelopmentLimits.TITAN_VISUAL_SCALE,.325f,RangedDevelopmentLimits.TITAN_CHARGE_TICKS);
        public final int points,chargeTicks;
        public final double beamWidth,skullRadius;
        /** Pinned licensed mesh, all bone rotations/linear animation keyframes,
         * inflated cubes, original muzzle offset and Gecko .01 translation fit
         * inside the SAME server terrain envelope. Titan remains2.5x Standard.
         * The asset envelope regression must pass before changing these. */
        public final float modelScale;
        // Retain the previous measured footprint as the tight-space
        // alternative. Only the server can select the wider common grid.
        public float scale(boolean fullSize){
            return fullSize?(this==STANDARD?.35f:.875f):modelScale;
        }
        public double radius(boolean fullSize){
            return fullSize?1.33*(this==STANDARD?1:RangedDevelopmentLimits.TITAN_VISUAL_SCALE):skullRadius;
        }
        /** Open jaw spans about twenty model pixels across its two hinges. */
        public double mouthRadius(boolean fullSize){return scale(fullSize)*10.0/16.0;}
        Kind(int points,double width,double radius,float modelScale,int charge){this.points=points;beamWidth=width;skullRadius=radius;this.modelScale=modelScale;chargeTicks=charge;}
    }
    public enum Denial { NONE,BAD_CONTEXT,STALE_OBSERVATION,NO_TARGET,FOCUS_REQUIRED,
        INVALID_BATCH,OUT_OF_REACH,NO_CLEAR_MUZZLE,NODE_OVERLAP,OBSTRUCTED_TARGET,WORK_BUDGET,UNAVAILABLE }
    /** Read-only placement intent; every origin still passes the original
     * loaded, collision, reach, muzzle, target and work checks below. */
    record Placement(List<Vec3> fixed,boolean pursue){Placement{if(fixed!=null)fixed=List.copyOf(fixed);}}
    public record Node(int index,Kind kind,UUID originalTarget,Vec3 origin,Vec3 committedAim,Vec3 terrainEnd){}
    public record Result(Denial denial,Optional<Plan> plan){}
    public static final class Plan {
        private final LivingEntity owner;
        private final ServerLevel world;
        private final UUID session;
        private final Vec3 ownerPosition;
        private final RangedCombatObservation observation;
        private final RangedPreferences.Gaster requested;
        private final RangedPreferences.Formation actualFormation;
        private final List<Node> nodes;
        private final boolean fullSize;
        public boolean fullSize(){return fullSize;}
        private final Map<UUID,LivingEntity> originalBodies;
        private final JudgmentHallFootprint<LivingEntity> hallAngle;
        private Plan(LivingEntity owner,RangedCombatObservation observation,RangedPreferences.Gaster requested,
                     RangedPreferences.Formation formation,List<Node> nodes,Map<UUID,LivingEntity> originalBodies,JudgmentHallFootprint<LivingEntity> hallAngle,boolean fullSize){
            this.owner=owner;world=(ServerLevel)owner.level();session=PowerCombat.castSession(owner);
            ownerPosition=owner.position();this.observation=observation;
            this.requested=requested;actualFormation=formation;this.nodes=List.copyOf(nodes);
            this.originalBodies=Map.copyOf(originalBodies);this.fullSize=fullSize;this.hallAngle=hallAngle;
        }
        public List<Node> nodes(){return nodes;}
        public RangedPreferences.Gaster requested(){return requested;}
        public RangedPreferences.Formation actualFormation(){return actualFormation;}
        public int weightedPoints(){return nodes.stream().mapToInt(node->node.kind().points).sum();}
        /** Observation freshness only; it can never stand in for native cast
         * admission, paid source ownership or permission to apply a hit. */
        public boolean currentObservation(LivingEntity actor){
            return actor==owner&&owner.position().distanceToSqr(ownerPosition)<1e-4&&observation.belongsTo(owner)
                    &&(hallAngle==null||hallAngle==RangedAuthorityController.existingHall(owner)
                        &&originalBodies.values().stream().allMatch(body->hallAngle.covers(body,body.getX(),body.getY(),body.getZ())
                                &&!RangedAuthorityController.contested(body)))
                    &&originalBodies.keySet().stream().allMatch(id->sameBody(id).isPresent());
        }
        /** Fresh complete logical skull hulls. Never repositions a node,
         * reassigns its target, resets work or grants paid source authority. */
        RangedLoadedSpace.Result muzzleStatus(){
            if(owner.level()!=world||!world.getServer().isSameThread())return RangedLoadedSpace.Result.INVALID;
            for(var node:nodes){
                var result=RangedLoadedSpace.terrain(owner,new AABB(node.origin(),node.origin()).inflate(node.kind().radius(fullSize)));
                if(result!=RangedLoadedSpace.Result.CLEAR)return result;
            }
            return RangedLoadedSpace.Result.CLEAR;
        }
        boolean loadedMuzzles(){return muzzleStatus()==RangedLoadedSpace.Result.CLEAR;}
        public boolean currentActivation(LivingEntity actor){
            if(!currentObservation(actor)||!loadedMuzzles())return false;
            for(var node:nodes){
                if(!RangedWorldWorkBudget.tryUse(owner,new AABB(owner.getEyePosition(),node.origin()),8+3*(int)Math.ceil(owner.getEyePosition().distanceTo(node.origin()))))return false;
                if(PowerCombat.blockedEnd(world,owner,owner.getEyePosition(),node.origin()).distanceToSqr(node.origin())>1e-8)return false;
            }
            return true;
        }
        private Optional<LivingEntity> sameBody(UUID id){
            var body=originalBodies.get(id);
            return body!=null&&owner.level()==world&&world.getServer().isSameThread()
                    &&owner.isAlive()&&!owner.isRemoved()&&PowerCombat.isCurrentSession(owner,session)
                    &&body.level()==world&&body.isAlive()&&!body.isRemoved()&&world.getEntity(id)==body
                    ?Optional.of(body):Optional.empty();
        }
        /** Identity only, including after the charge exceeds observation TTL.
         * Actual native hostile/LOS/encounter and paid effect admission remain
         * mandatory at a hit. A replacement body with the same UUID is denied. */
        public Optional<LivingEntity> originalTarget(int nodeIndex){
            return nodeIndex<0||nodeIndex>=nodes.size()?Optional.empty():sameBody(nodes.get(nodeIndex).originalTarget());
        }
        public boolean originalFocus(LivingEntity body){return body!=null&&sameBody(body.getUUID()).filter(original->original==body).isPresent()
                &&observation.targets().stream().anyMatch(t->t.id().equals(body.getUUID())&&t.focused());}
    }
    private RangedBlasterGeometryPlan(){}
    private static Result denied(Denial reason){return new Result(reason,Optional.empty());}
    private static boolean finite(Vec3 point){return point!=null&&Double.isFinite(point.lengthSqr());}
    private static Vec3 flat(Vec3 vector){
        var horizontal=new Vec3(vector.x,0,vector.z);
        return horizontal.lengthSqr()<1e-8?new Vec3(0,0,1):horizontal.normalize();
    }
    /** kinds is the exact future director selection, not a capacity/skill grant.
     * Manual quantity/type/targeting must agree; no manual value becomes Auto. */
    public static Result prepare(LivingEntity owner,RangedCombatObservation observation,
                                 RangedPreferences.Gaster settings,List<Kind> kinds,double nativeReach){
        return prepare(owner,observation,settings,kinds,nativeReach,null);
    }
    /** An exact target assignment is still restricted to original genuinely
     * observed bodies. It cannot introduce a new target or bypass a focus. */
    static Result prepare(LivingEntity owner,RangedCombatObservation observation,
                           RangedPreferences.Gaster settings,List<Kind> kinds,double nativeReach,List<UUID> assigned){
        return prepare(owner,observation,settings,kinds,nativeReach,assigned,null);
    }
    static Result prepare(LivingEntity owner,RangedCombatObservation observation,RangedPreferences.Gaster settings,
            List<Kind> kinds,double nativeReach,List<UUID> assigned,Placement placement){
        var result=prepareFormation(owner,observation,settings,kinds,nativeReach,assigned,placement,null);
        if(settings==null||settings.formation()!=RangedPreferences.Formation.AUTO||placement!=null&&placement.fixed()!=null)return result;
        // Two ordinary alternatives, charged to the same original work budget.
        // Explicit formations and already stationed origins are never moved.
        for(var alternative:List.of(RangedPreferences.Formation.WALL,RangedPreferences.Formation.CROSSFIRE)){
            if(result.plan().isPresent()||!retryGeometry(result.denial()))return result;
            result=prepareFormation(owner,observation,settings,kinds,nativeReach,assigned,placement,alternative);
        }
        // One extra angle for an already paid Hall. Reuse the exact batch,
        // assignments and work ledger. Never move a stationed or pursuing cast.
        if(placement==null&&retryGeometry(result.denial())&&RangedAuthorityController.existingHall(owner)!=null)
            return prepareFormation(owner,observation,settings,kinds,nativeReach,assigned,null,RangedPreferences.Formation.OVERHEAD);
        return result;
    }
    static boolean sameCompactBeam(RangedPreferences.Formation requested,RangedPreferences.Formation alternative,
                                   List<Kind> kinds,Placement placement,Vec3 forward){
        if(placement!=null||kinds.isEmpty()||kinds.size()>2||kinds.contains(Kind.TITAN))return false;
        var formation=requested==RangedPreferences.Formation.AUTO
                ?(alternative==null?RangedPreferences.Formation.WING:alternative):requested;
        if(formation==RangedPreferences.Formation.WALL)return kinds.size()==1;
        if(formation!=RangedPreferences.Formation.WING)return false;
        // With one Standard rank the height is 1.8 and depth zero on both
        // grids. A rotated pair can spread further apart on the large grid.
        return kinds.size()==1||wingSide(kinds.size(),false,true,wingGap(false,true,forward))
                ==wingSide(kinds.size(),false,false,wingGap(false,false,forward));
    }
    private static double wingGap(boolean largeGrid,boolean fullSize,Vec3 forward){
        double projection=Math.max(Math.abs(forward.x),Math.abs(forward.z));
        return fullSize?(largeGrid?6.67:2.67)/projection:(largeGrid?3.74:1.50);
    }
    private static double wingSide(int total,boolean largeGrid,boolean fullSize,double gap){
        return total>1&&(largeGrid||fullSize)?Math.max(1.6,gap*.5):1.6;
    }
    private static boolean retryGeometry(Denial denial){return denial==Denial.NO_CLEAR_MUZZLE||denial==Denial.NODE_OVERLAP||denial==Denial.OBSTRUCTED_TARGET||denial==Denial.OUT_OF_REACH;}
    private static Result prepareFormation(LivingEntity owner,RangedCombatObservation observation,RangedPreferences.Gaster settings,
            List<Kind> kinds,double nativeReach,List<UUID> assigned,Placement placement,RangedPreferences.Formation automaticAlternative){
        // First try a full-size batch. A cramped formation may use the
        // compact grid only after a fresh complete check at the same cost,
        // count, type and targeting intent. Never retry a work-budget denial.
        var large=fit(owner,observation,settings,kinds,nativeReach,assigned,placement,automaticAlternative,true);
        // A smaller skull can clear a blocked muzzle, but cannot unblock
        // an identical beam. Reject only this duplicate negative. Every
        // alternative that can move the beam still needs its own full fit.
        if(large.denial()==Denial.OBSTRUCTED_TARGET
                &&sameCompactBeam(settings.formation(),automaticAlternative,kinds,placement,flat(owner.getLookAngle())))
            return large;
        return retryGeometry(large.denial())
                ?fit(owner,observation,settings,kinds,nativeReach,assigned,placement,automaticAlternative,false):large;
    }
    private static Result fit(LivingEntity owner,RangedCombatObservation observation,RangedPreferences.Gaster settings,
            List<Kind> kinds,double nativeReach,List<UUID> assigned,Placement placement,RangedPreferences.Formation automaticAlternative,boolean fullSize){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!owner.isAlive()||owner.isRemoved()||settings==null)return denied(Denial.BAD_CONTEXT);
        if(observation==null||!observation.belongsTo(owner))return denied(Denial.STALE_OBSERVATION);
        if(kinds==null||kinds.isEmpty()||kinds.size()>72||kinds.stream().anyMatch(kind->kind==null)
                ||!Double.isFinite(nativeReach)||nativeReach<=0||nativeReach>128
                ||settings.quantity()!=0&&settings.quantity()!=kinds.size())return denied(Denial.INVALID_BATCH);
        if(kinds.stream().mapToInt(kind->kind.points).sum()>72)return denied(Denial.INVALID_BATCH);
        if(assigned!=null&&(assigned.size()!=kinds.size()||assigned.stream().anyMatch(id->id==null)))return denied(Denial.INVALID_BATCH);
        if(placement!=null&&placement.fixed()!=null&&(placement.pursue()||placement.fixed().size()<kinds.size()
                ||placement.fixed().size()>72||placement.fixed().stream().anyMatch(point->!finite(point))))return denied(Denial.INVALID_BATCH);
        boolean standard=kinds.contains(Kind.STANDARD),titan=kinds.contains(Kind.TITAN);
        if(settings.type()==RangedPreferences.BlasterType.STANDARD&&titan
                ||settings.type()==RangedPreferences.BlasterType.TITAN&&standard
                ||settings.type()==RangedPreferences.BlasterType.MIXED&&!(standard&&titan))return denied(Denial.INVALID_BATCH);
        var targets=observation.targets();
        if(targets.isEmpty())return denied(Denial.NO_TARGET);
        if(settings.targeting()!=RangedPreferences.Targeting.AUTO||targets.stream().anyMatch(RangedCombatObservation.Target::focused)){
            targets=targets.stream().filter(RangedCombatObservation.Target::focused).toList();
            if(targets.isEmpty())return denied(Denial.FOCUS_REQUIRED);
        }
        var formation=settings.formation();
        if(formation==RangedPreferences.Formation.AUTO){
            formation=automaticAlternative!=null?automaticAlternative:kinds.size()<=(fullSize?(titan?1:4):(titan?4:8))||owner.position().distanceTo(targets.getFirst().position())>nativeReach-4
                    ?RangedPreferences.Formation.WING:RangedPreferences.Formation.CIRCLE;
        }
        boolean hallAngle=automaticAlternative==RangedPreferences.Formation.OVERHEAD;
        var hall=hallAngle?RangedAuthorityController.existingHall(owner):null;
        if(hallAngle&&hall==null)return denied(Denial.NO_CLEAR_MUZZLE);
        var chosen=new ArrayList<Node>(kinds.size());var hulls=new ArrayList<AABB>(kinds.size());
        var bodies=new HashMap<UUID,LivingEntity>();
        Vec3 forward=flat(owner.getLookAngle()),right=new Vec3(-forward.z,0,forward.x);
        for(int i=0;i<kinds.size();i++){
            Kind kind=kinds.get(i);var target=targets.get(i%targets.size());
            if(assigned!=null){
                UUID targetId=assigned.get(i);target=targets.stream().filter(candidate->candidate.id().equals(targetId)).findFirst().orElse(null);
                if(target==null)return denied(Denial.NO_TARGET);
            }
            // No native callbacks occur between these read-only preparations;
            // observe each original physical body's LOS once per batch rather
            // than repeating the identical query for every node aimed at it.
            var body=bodies.get(target.id());
            if(body==null)body=observation.resolve(target.id()).orElse(null);
            if(body==null)return denied(Denial.STALE_OBSERVATION);
            if(hallAngle&&!bodies.containsKey(target.id())&&(!hall.covers(body,body.getX(),body.getY(),body.getZ())
                    ||!RangedWorldWorkBudget.tryUse(owner,body.getBoundingBox(),8)||RangedAuthorityController.contested(body)))
                return denied(Denial.NO_CLEAR_MUZZLE);
            bodies.put(target.id(),body);
            Vec3 center=placement!=null&&placement.pursue()?target.position():owner.position();
            Vec3 origin=placement!=null&&placement.fixed()!=null?placement.fixed().get(i):origin(owner,center,target,formation,titan,i,kinds.size(),forward,right,fullSize);
            if(hallAngle&&!hall.contains(origin.x,origin.y,origin.z))
                return denied(Denial.NO_CLEAR_MUZZLE);
            if(!finite(origin)||owner.getEyePosition().distanceToSqr(origin)>nativeReach*nativeReach)
                return denied(Denial.OUT_OF_REACH);
            if(placement==null&&(formation==RangedPreferences.Formation.WING||formation==RangedPreferences.Formation.WALL)
                    &&owner.getEyePosition().distanceToSqr(origin)>9)return denied(Denial.NO_CLEAR_MUZZLE);
            var hull=new AABB(origin,origin).inflate(kind.radius(fullSize));
            if(hulls.stream().anyMatch(other->other.intersects(hull)))return denied(Denial.NODE_OVERLAP);
            if(!RangedWorldWorkBudget.tryUse(owner,new AABB(owner.getEyePosition(),origin),
                    8+3*(int)Math.ceil(owner.getEyePosition().distanceTo(origin))))return denied(Denial.WORK_BUDGET);
            var space=RangedLoadedSpace.inspect(owner,hull);
            if(space!=RangedLoadedSpace.Result.CLEAR)return denied(switch(space){
                case WORK_BUDGET,CROWDED->Denial.WORK_BUDGET;
                case UNAVAILABLE->Denial.UNAVAILABLE;
                case INVALID->Denial.BAD_CONTEXT;
                default->Denial.NO_CLEAR_MUZZLE;
            });
            if(PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),origin).distanceToSqr(origin)>1e-8)return denied(Denial.NO_CLEAR_MUZZLE);
            // Prediction uses at most four ticks of already observed velocity.
            // No future ability, concealed identity or future input is known.
            double lead=Math.min(4,kind.chargeTicks/4.0);
            Vec3 aim=target.eye().add(target.observedVelocity().scale(lead));
            if(kind==Kind.TITAN)aim=new Vec3(aim.x,Math.max(aim.y,target.position().y+2.35),aim.z);
            if(!finite(aim)||origin.distanceToSqr(aim)>nativeReach*nativeReach
                    ||owner.getEyePosition().distanceToSqr(aim)>nativeReach*nativeReach)return denied(Denial.OUT_OF_REACH);
            var clipped=RangedLoadedBeamTrace.clip(owner,origin,aim,kind.beamWidth);
            if(clipped.trace().isEmpty())return denied(switch(clipped.denial()){
                case WORK_BUDGET,CELL_BOUND,SHAPE_BOUND,NESTED_TRACE->Denial.WORK_BUDGET;
                default->Denial.BAD_CONTEXT;
            });
            var ray=clipped.trace().orElseThrow();
            var predicted=target.body().move(target.observedVelocity().scale(lead));
            if(!RangedBeamGeometry.intersects(origin,ray.end(),kind.beamWidth,predicted))return denied(Denial.OBSTRUCTED_TARGET);
            hulls.add(hull);chosen.add(new Node(i,kind,target.id(),origin,aim,ray.end()));
        }
        if(!observation.belongsTo(owner))return denied(Denial.STALE_OBSERVATION);
        return new Result(Denial.NONE,Optional.of(new Plan(owner,observation,settings,formation,chosen,bodies,hall,fullSize)));
    }
    private static Vec3 origin(LivingEntity owner,Vec3 center,RangedCombatObservation.Target target,
                               RangedPreferences.Formation formation,boolean largeGrid,int index,int total,Vec3 forward,Vec3 right,boolean fullSize){
        // One physical grid for the entire immutable batch. Giving Standard
        // and Titan nodes different row/column systems can overlap a later
        // Standard with an already placed Titan in a Mixed formation.
        double height=largeGrid?(fullSize?3.4:2.8):1.8;
        // Space the enlarged animated skulls on the same grid for a
        // mixed batch. Centre paired ranks to retain the three-block reach.
        // Two Standard heads fit a two-block gap with .005 between
        // their hulls and .0025 clearance on each side when axis aligned.
        double spacing=fullSize?(largeGrid?6.75:2.7):(largeGrid?2.7:.995);
        double ring=fullSize?(largeGrid?6.75:3):(largeGrid?2.7:2.5);
        // The collision boxes stay world-aligned as the player turns.
        // At 45 degrees either axis covers only sqrt(1/2) of the gap.
        double wingGap=wingGap(largeGrid,fullSize,forward);
        double wingDepth=((total-1)/2*.5-index/2)*wingGap;
        double wingSide=wingSide(total,largeGrid,fullSize,wingGap);
        if(formation==RangedPreferences.Formation.WING&&fullSize&&largeGrid&&total==1){
            // A single full Titan sits forward on the opposite shoulder
            // from Standard. Leave headroom for its horns and keep the jaw
            // clear of the upper-left HUD in the default third-person view.
            wingSide=-1.55;
            wingDepth=1.8;
        }
        if(formation==RangedPreferences.Formation.WING&&fullSize&&!largeGrid&&total>=3&&total<=4){
            // Fit both ranks into the three-block recall radius, including
            // the vertical component and a margin for packet quantization.
            // At 45 degrees the widest pair still clears the floor.
            height=Math.min(height,Math.sqrt(8.98-wingDepth*wingDepth-wingSide*wingSide));
        }
        Vec3 targetForward=flat(target.position().subtract(owner.position()));
        Vec3 targetRight=new Vec3(-targetForward.z,0,targetForward.x);
        int limit=formation==RangedPreferences.Formation.WALL?(largeGrid||fullSize?2:5):(largeGrid||fullSize?4:7);
        int columns=Math.min(limit,total),row=index/columns,column=index%columns;
        double across=(column-(columns-1)*.5)*spacing;
        double angle=2*Math.PI*column/columns;
        return switch(formation){
            case WING -> center.add(right.scale((index%2==0?-1:1)*wingSide))
                    .add(forward.scale(wingDepth)).add(0,height,0);
            case WALL -> center.add(forward.scale(1.5)).add(right.scale(across)).add(0,height+row*spacing,0);
            case OVERHEAD -> target.position().add(right.scale(Math.cos(angle)*ring))
                    .add(forward.scale(Math.sin(angle)*ring)).add(0,height+2+row*spacing,0);
            case CIRCLE,ENCIRCLEMENT -> target.position().add(targetRight.scale(Math.cos(angle)*Math.max(3,ring)))
                    .add(targetForward.scale(Math.sin(angle)*Math.max(3,ring))).add(0,height+row*spacing,0);
            case CROSSFIRE -> target.position().add(targetRight.scale((index%2==0?-1:1)*3))
                    .add(targetForward.scale(((index/2)%3-1)*spacing)).add(0,height+(index/6)*spacing,0);
            case AMBUSH -> target.position().add(targetForward.scale(3)).add(targetRight.scale(across)).add(0,height+row*spacing,0);
            case AUTO -> throw new IllegalArgumentException("Automatic formation must be resolved before geometry");
        };
    }
}
