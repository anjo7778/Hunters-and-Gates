package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.integration.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Loaded grounded personal Shortcut preparation. No travel network, dimension
 * change, passenger, flight, source, native debit or position write. */
public final class RangedShortcutPlanning {
    public enum Denial { NONE,CONTEXT,ACTION_LOCK,GEOMETRY,LANDING,RESOURCE,WORK_BUDGET }
    public record Result(Denial denial,Optional<Prepared> prepared){}
    public static final class Prepared {
        private final ServerPlayer owner;private final RangedMobilityRoute.Plan route;private final RangedManaPlanner.WorkQuote resource;
        private Prepared(ServerPlayer owner,RangedMobilityRoute.Plan route,RangedManaPlanner.WorkQuote resource){this.owner=owner;this.route=route;this.resource=resource;}
        public Vec3 destination(){return route.destination();}public RangedManaPlanner.WorkQuote resource(){return resource;}
        public boolean currentObservation(ServerPlayer p){return owner==p&&motionReady(p)&&route.current();}
    }
    private RangedShortcutPlanning(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    static boolean motionReady(ServerPlayer p){return p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isPassenger()&&!p.isVehicle()&&!p.noPhysics
            &&!PowerOperations.externalMotionBlocked(p)&&!EpicFightGuardBridge.isActionLocked(p)&&!ParCoolTraversalBridge.isActionLocked(p);}
    public static Result prepare(ServerPlayer owner,RangedPreferences preferences,RangedCombatRuntime runtime,RangedDevelopmentLimits development,int emergency){
        if(owner==null||preferences==null||runtime==null||development==null||!runtime.live())return deny(Denial.CONTEXT);
        if(!motionReady(owner))return deny(Denial.ACTION_LOCK);
        boolean precision=RangedMobilityIntent.current(owner)==RangedMobilityIntent.Mode.PRECISE;
        double reach=precision?development.precisionShortcutRange:development.quickShortcutRange;
        var look=owner.getLookAngle();Vec3 destination;
        if(!precision){
            var flat=new Vec3(look.x,0,look.z);if(flat.lengthSqr()<1e-8)return deny(Denial.GEOMETRY);
            destination=owner.position().add(flat.normalize().scale(reach));
        }else{
            var ray=RangedLoadedBeamTrace.clip(owner,owner.getEyePosition(),owner.getEyePosition().add(look.scale(reach)),.02).trace().orElse(null);
            if(ray==null)return deny(Denial.GEOMETRY);
            var probe=ray.end().subtract(look.scale(owner.getBbWidth()*.5+.03));
            var floor=RangedLoadedBeamTrace.clip(owner,probe,probe.add(0,-4,0),.02).trace().orElse(null);
            if(floor==null||!floor.obstructed())return deny(Denial.LANDING);
            destination=floor.end().add(0,.005,0);
        }
        var routing=RangedMobilityRoute.prepare(owner,destination,RangedMobilityRoute.Mode.SHORTCUT,reach,
                box->owner.serverLevel().getWorldBorder().isWithinBounds(box));
        var route=routing.plan().orElse(null);
        if(route==null)return deny(routing.denial()==RangedMobilityRoute.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.LANDING);
        // Motion spends by actual displacement workload, without pretending
        // to select damaging INT output or reducing displacement for Auto MP.
        int weight=Math.max(1,(int)Math.ceil(owner.position().distanceTo(destination)/3));
        var priced=RangedManaPlanner.motion(owner,preferences,runtime.capacity(),new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),weight,emergency,runtime.spending(),runtime.manaDemands());
        if(priced.quote().isEmpty())return deny(priced.denial()==RangedManaPlanner.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.RESOURCE);
        var result=new Prepared(owner,route,priced.quote().orElseThrow());return result.currentObservation(owner)&&result.resource.current(owner,preferences)?new Result(Denial.NONE,Optional.of(result)):deny(Denial.GEOMETRY);
    }
}
