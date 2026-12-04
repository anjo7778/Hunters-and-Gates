package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Paid delayed movement with a retained canonical source, current terrain checks and no speculative teleports. */
public final class SansSpatialController extends LeasedFamilyController {
    public enum Mode {
        ANCHOR("shortcut_anchor",5,24,240,0),
        PURSUIT("spatial_pursuit",5,24,20,5),
        EXCHANGE("spatial_exchange",10,16,24,12),
        CAUSALITY("causality_lock",5,256,120,12);
        private final String handler;private final double percent,range;private final int lifetime,charge;
        Mode(String handler,double percent,double range,int lifetime,int charge){this.handler=handler;this.percent=percent;this.range=range;this.lifetime=lifetime;this.charge=charge;}
        public String handler(){return handler;}public double percent(){return percent;}public double range(){return range;}
        public int lifetime(){return lifetime;}public int charge(){return charge;}
        static Mode forHandler(String id){for(var mode:values())if(("sans:"+mode.handler).equals(id))return mode;return null;}
    }
    private Mode mode;private Vec3 origin;private UUID targetId;private FamilyExecution retained;
    private final List<PowerEffectEntity> cues=new ArrayList<>();
    private boolean committed;private int recallAt=-1;
    public SansSpatialController(EntityType<? extends SansSpatialController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution e){
        mode=Mode.forHandler(e.step().text("handler",""));retained=e;origin=e.actor().position();
        if(mode==null||!(e.actor() instanceof ServerPlayer)||e.actor().isPassenger())return false;
        if(mode==Mode.ANCHOR)return PowerTargets.standable(e.actor(),origin);
        var target=PowerTargets.aimed(e.actor(),linkRange(e));
        if(target==null)return false;targetId=target.getUUID();
        if(mode==Mode.CAUSALITY)origin=target.position();
        return planned(e);
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return mode!=null&&planned(e);}
    private LivingEntity target(FamilyExecution e){
        var entity=targetId==null?null:e.level().getEntity(targetId);
        return entity instanceof LivingEntity living&&living.isAlive()&&!living.isRemoved()&&living.level()==e.level()
                &&e.actor().distanceToSqr(living)<=linkRange(e)*linkRange(e)
                &&NativeHunterAccess.isValidTarget(e.actor(),living)&&PowerCombat.hasLoadedLineOfSight(e.actor(),living)?living:null;
    }
    private boolean planned(FamilyExecution e){
        if(!e.planningValid()||e.actor().isPassenger()||PowerOperations.externalMotionBlocked(e.actor())
                ||e.actor() instanceof ServerPlayer player&&com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player))return false;
        if(mode==Mode.ANCHOR)return origin.distanceToSqr(e.actor().position())<=24*24&&PowerTargets.standable(e.actor(),origin);
        var target=target(e);if(target==null)return false;
        if(mode==Mode.CAUSALITY)return !target.isPassenger()&&PowerTargets.standable(target,origin)
                &&origin.distanceToSqr(e.actor().position())<=linkRange(e)*linkRange(e)
                &&target.position().distanceToSqr(origin)<=recallRange(e)*recallRange(e);
        if(mode==Mode.PURSUIT)return pursuitDestination(e,target)!=null;
        return !target.isPassenger()&&!PowerOperations.externalMotionBlocked(target)
                &&PowerTargets.standable(e.actor(),target.position())&&PowerTargets.standable(target,e.actor().position())
                &&!SansSpatialFields.blocksTeleport(e.actor(),e.actor(),target.position(),e.lease())
                &&!SansSpatialFields.blocksTeleport(e.actor(),target,e.actor().position(),e.lease());
    }
    private double linkRange(FamilyExecution e){
        if(mode!=Mode.CAUSALITY)return mode.range();var owner=(ServerPlayer)e.actor();
        return SansQualification.godQualified(owner)?256:SansQualification.trueAuthority(owner)?128:96;
    }
    private double recallRange(FamilyExecution e){var owner=(ServerPlayer)e.actor();return SansQualification.godQualified(owner)?64:SansQualification.trueAuthority(owner)?32:16;}
    private static boolean clearTravel(FamilyExecution e,Vec3 destination){
        Vec3 end=destination.add(0,e.actor().getEyeHeight(),0);
        return PowerCombat.blockedEnd(e.level(),e.actor(),e.actor().getEyePosition(),end).distanceToSqr(end)<.0001;
    }
    private Vec3 pursuitDestination(FamilyExecution e,LivingEntity target){
        Vec3 toward=e.actor().position().subtract(target.position()).multiply(1,0,1);
        if(toward.lengthSqr()<.001)return null;
        toward=toward.normalize();Vec3 side=new Vec3(-toward.z,0,toward.x);
        for(double distance:new double[]{SansV2Scaling.spatialStop(e.lease().sansRefinement()),4,2})for(double lateral:new double[]{0,.75,-.75})for(int dy:new int[]{0,1,-1}){
            Vec3 candidate=target.position().add(toward.scale(distance)).add(side.scale(lateral)).add(0,dy,0);
            double stop=candidate.distanceTo(target.position());
            if(stop<2||stop>4.01||candidate.distanceToSqr(e.actor().position())>24*24)continue;
            if(PowerTargets.standable(e.actor(),candidate)&&clearTravel(e,candidate)
                    &&!SansSpatialFields.blocksTeleport(e.actor(),e.actor(),candidate,e.lease())
                    &&e.level().getEntitiesOfClass(LivingEntity.class,e.actor().getBoundingBox().move(candidate.subtract(e.actor().position())),
                    other->other!=e.actor()&&other.isAlive()).isEmpty())return candidate;
        }
        return null;
    }
    private void cue(PowerEffectEntity effect){if(effect!=null)cues.add(effect);}
    @Override protected void serverTick(FamilyExecution e,int age){
        if(age==1){
            if(mode==Mode.ANCHOR)cue(e.effect(PowerEffectEntity.PORTAL,origin,origin.add(0,1.8,0),.65f,mode.lifetime()));
            else if(mode==Mode.CAUSALITY)cue(e.effect(PowerEffectEntity.PORTAL,origin,origin.add(0,1.8,0),.65f,mode.lifetime()));
            else {
                var target=target(e);if(target==null){discard();return;}
                cue(e.effect(PowerEffectEntity.PORTAL,e.actor().position(),e.actor().position().add(0,1.8,0),.6f,mode.charge()));
                cue(e.effect(PowerEffectEntity.PORTAL,target.position(),target.position().add(0,1.8,0),.6f,mode.charge()));
            }
        }
        if(mode==Mode.ANCHOR)return;
        if(mode==Mode.CAUSALITY){
            if(recallAt<0||age<recallAt)return;
            if(planned(e)){var target=target(e);if(target!=null)e.teleportTarget(target,origin);}
            discard();return;
        }
        if(age<mode.charge())return;
        if(committed||!planned(e)){discard();return;}committed=true;
        var target=target(e);
        if(target!=null){
            if(mode==Mode.PURSUIT){var destination=pursuitDestination(e,target);if(destination!=null)e.teleport(destination);}
            else e.exchange(target);
        }
        discard();
    }
    /** The return is included in this exact paid root; it is never a second free native cast. */
    public boolean returnToAnchor(ServerPlayer owner){
        if(mode!=Mode.ANCHOR||committed||retained==null||!ownedBy(owner)||!fundedActive()||!leaseValid()
                ||controllerAge()<1||!planned(retained))return false;
        committed=true;boolean moved=retained.teleport(origin);discard();return moved;
    }
    public boolean dismiss(ServerPlayer owner){if(!ownedBy(owner)||!fundedActive()||!leaseValid())return false;discard();return true;}
    /** Exactly one committed recall attempt is purchased from the retained mark, before its visible warning. */
    public boolean recall(ServerPlayer owner){
        if(mode!=Mode.CAUSALITY||committed||retained==null||!ownedBy(owner)||!fundedActive()||!leaseValid()
                ||controllerAge()<1||controllerAge()>mode.lifetime()-mode.charge()||!planned(retained))return false;
        if(SansSpatialFields.blocksTeleport(owner,target(retained),origin,retained.lease()))return false;
        if(!retained.spend("recall",20))return false;
        committed=true;recallAt=controllerAge()+mode.charge();var target=target(retained);
        if(target!=null)cue(retained.effect(PowerEffectEntity.PORTAL,target.position(),target.position().add(0,1.8,0),.85f,mode.charge()));
        return true;
    }
    public Mode mode(){return mode;}
    @Override protected void cleanup(FamilyExecution e){cues.forEach(PowerEffectEntity::discard);cues.clear();}
}
