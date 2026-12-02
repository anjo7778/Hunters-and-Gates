package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Paid noncombat anchor; dragon body is separate, vulnerable and never save-restored. */
public final class ColossusLeaseAnchor extends LeasedFamilyController {
    private final Supplier<EntityType<ColossusBody>> bodyType;
    private FamilyExecution execution;
    private Vec3 planned;
    private ColossusBody body;
    private ColossusNativeRuntime runtime;
    private boolean closing,bodyCommitted;
    public ColossusLeaseAnchor(EntityType<? extends LeasedFamilyController> type,Level level,Supplier<EntityType<ColossusBody>> bodyType){
        super(type,level);this.bodyType=Objects.requireNonNull(bodyType);
    }
    @Override protected boolean sustainedLifetime(){return true;}
    private boolean eligible(FamilyExecution e){
        return e.actor() instanceof ServerPlayer player&&e.family().equals("sans")
                &&e.step().text("handler","").equals("sans:gaster_colossus")
                &&NativeHunterAccess.level(player)>=50&&PowerProgression.earned(player,"sans").ordinal()>=PowerMastery.ADVANCED.ordinal();
    }
    @Override protected boolean initialize(FamilyExecution e){
        if(!eligible(e))return false;
        execution=e;var actor=(ServerPlayer)e.actor();
        if(!ColossusSessions.canAdmit(actor))return false;
        Vec3 direction=actor.getLookAngle().multiply(1,0,1).normalize();
        if(direction.lengthSqr()<.1)direction=new Vec3(0,0,1);
        for(int distance:new int[]{5,7,9}){
            Vec3 p=actor.position().add(direction.scale(distance)).add(0,.5,0);
            if(e.loaded(ColossusBody.boundsAt(p))&&ColossusBody.available(e.level(),actor,p)){planned=p;break;}
        }
        return planned!=null;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return eligible(e)&&planned!=null&&ColossusSessions.canAdmit((ServerPlayer)e.actor())
                &&e.loaded(ColossusBody.boundsAt(planned))&&ColossusBody.available(e.level(),e.actor(),planned);
    }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    boolean ownsBody(ColossusBody value){return !closing&&body==value;}
    void snapshotHealth(ColossusBody value){
        if(bodyCommitted&&body==value&&execution!=null&&execution.actor() instanceof ServerPlayer owner)
            ColossusSessions.rememberHealth(owner,this,value.getHealth()/Math.max(1,value.getMaxHealth()));
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        if(closing||!eligible(e)||!fundedActive()||!leaseValid()){discard();return;}
        var actor=(ServerPlayer)e.actor();setPos(actor.position());
        if(body==null){
            // The preflight is repeated immediately before joining the attackable body.
            if(!validateFundedPlan(e)){discard();return;}
            var claim=ColossusSessions.admit(actor,this);
            if(claim.isEmpty()){discard();return;}runtime=claim.get();
            var dragon=new ColossusBody(bodyType.get(),e.level());body=dragon;
            if(!dragon.bind(this,actor,planned,ColossusSessions.health(actor))||!e.level().addFreshEntity(dragon)
                    ||!leaseValid()||dragon.isRemoved()){dragon.discard();discard();return;}
            bodyCommitted=true;
            snapshotHealth(dragon);
        }
        if(body.isRemoved()||!body.isAlive()||body.distanceToSqr(actor)>40*40){discard();return;}
        runtime.advance(1); // Extra bodies stay locked until the earned higher-Transcendent challenges exist.
        if(!isRemoved()&&body.isAlive()&&leaseValid())body.drive(e,runtime,getUUID());
    }
    public boolean command(ServerPlayer requester,ColossusCombatController.Command next,LivingEntity target,Vec3 location){
        if(execution==null||requester!=execution.actor()||runtime==null||body==null||closing||!leaseValid()
                ||!execution.level().getServer().isSameThread())return false;
        runtime.advance(1);
        if(isRemoved()||closing||!body.changeCommand(next,target,location))return false;
        // Command must reach the scheduler too; no untracked new strike permissions.
        if(runtime.command(getUUID(),next))return true;
        discard();return false;
    }
    public boolean dismiss(ServerPlayer requester){
        if(execution==null||requester!=execution.actor()||closing||!execution.level().getServer().isSameThread())return false;
        if(body!=null&&!body.prepareDismiss())return false;
        discard();return true;
    }
    @Override protected void cleanup(FamilyExecution e){
        closing=true;
        if(e.actor() instanceof ServerPlayer owner){
            if(body!=null){
                snapshotHealth(body);
                body.prepareDismiss(); // Forced lease loss must still retire the body; native fall rules remain fallback.
                if(!body.isRemoved())body.discard();
            }
            ColossusSessions.release(owner,this);
        }
    }
}
