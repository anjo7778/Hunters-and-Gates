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
    private boolean closing,bodyCommitted,awaitingRebuild;
    private final ColossusRenewal renewal=new ColossusRenewal();
    private int initialCost,slot=-1;
    int slot(){return slot;}
    UUID liveBodyId(){return combatReady()?body.getUUID():null;}
    Vec3 pendingPosition(){return body==null&&!closing?planned:null;}
    boolean combatReady(){return !closing&&!renewal.rebuilding()&&bodyCommitted&&body!=null&&body.combatReady();}
    void confirmedHit(UUID target,double damage,long tick){
        if(execution!=null&&execution.actor() instanceof ServerPlayer owner&&combatReady()&&leaseValid())ColossusSessions.confirmedHit(owner,this,target,damage,tick);
    }
    public ColossusLeaseAnchor(EntityType<? extends LeasedFamilyController> type,Level level,Supplier<EntityType<ColossusBody>> bodyType){
        super(type,level);this.bodyType=Objects.requireNonNull(bodyType);
    }
    @Override protected boolean sustainedLifetime(){return true;}
    private boolean eligible(FamilyExecution e){
        return e.actor() instanceof ServerPlayer player&&e.family().equals("sans")
                &&e.step().text("handler","").equals("sans:gaster_colossus")
                &&NativeHunterAccess.level(player)>=SansQualification.effectiveLevel(player,50)&&PowerProgression.earned(player,"sans").ordinal()>=PowerMastery.ADVANCED.ordinal();
    }
    @Override protected boolean initialize(FamilyExecution e){
        if(!eligible(e))return false;
        execution=e;var actor=(ServerPlayer)e.actor();
        if(!ColossusSessions.canAdmit(actor))return false;
        initialCost=ColossusSkillRules.summonCost(net.solocraft.api.HunterMana.maximum(actor));
        if(initialCost<=0||net.solocraft.api.HunterMana.isFree(actor)||net.solocraft.api.HunterMana.current(actor)<initialCost)return false;
        planned=findPosition(e,actor);
        if(planned==null)return false;
        slot=ColossusSessions.reserve(actor,this);
        return slot>=0;
    }
    private Vec3 findPosition(FamilyExecution e,ServerPlayer actor){
        Vec3 direction=actor.getLookAngle().multiply(1,0,1).normalize();
        if(direction.lengthSqr()<.1)direction=new Vec3(0,0,1);
        for(int distance:new int[]{5,7,9})for(int side:new int[]{0,4,-4}){
            Vec3 p=actor.position().add(direction.scale(distance)).add(-direction.z*side,.5,direction.x*side);
            if(e.loaded(ColossusBody.boundsAt(p))&&ColossusBody.available(e.level(),actor,p)
                    &&ColossusSessions.positionAvailable(actor,this,p))return p;
        }
        return null;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return eligible(e)&&planned!=null&&ColossusSessions.reserved((ServerPlayer)e.actor(),this)
                &&e.loaded(ColossusBody.boundsAt(planned))&&ColossusBody.available(e.level(),e.actor(),planned)
                &&ColossusSessions.positionAvailable((ServerPlayer)e.actor(),this,planned);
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
        long now=e.level().getGameTime();
        var options=ColossusRecoveryStore.settings(actor);
        if(options.isEmpty()){discard();return;}
        if(runtime==null){
            // The future catalogue cast must debit exactly 18% of native maximum.
            // No unpriced/cheaper native band can activate this dormant source.
            if(committedPlayerMana()!=initialCost||!validateFundedPlan(e)){discard();return;}
            var claim=ColossusSessions.admit(actor,this);
            if(claim.isEmpty()){discard();return;}runtime=claim.get();
            if(ColossusSessions.health(actor,this)==0){
                // Manual recast has already paid reconstruction's 18%; never debit it twice.
                if(!renewal.startPaid(now)){discard();return;}
            }else if(!joinBody(e,actor,planned,ColossusSessions.health(actor,this),false)){discard();return;}
        }
        runtime.advance(ColossusSessions.earnedLimit(actor));
        if(isRemoved()||closing||!leaseValid())return;
        if(body!=null&&(body.isRemoved()||!body.isAlive())){
            boolean defeated=body.getHealth()<=0;
            Vec3 destroyedAt=body.position();snapshotHealth(body);
            body.prepareDismiss();if(!body.isRemoved())body.discard();
            body=null;bodyCommitted=false;
            if(!defeated||ColossusSessions.health(actor,this)!=0||!runtime.command(getUUID(),ColossusCombatController.Command.HOLD)){
                discard();return;
            }
            planned=destroyedAt;awaitingRebuild=true;
        }
        if(awaitingRebuild){
            runtime.requestOptionalRecovery(getUUID());return;
        }
        if(renewal.rebuilding()){
            if(!renewal.finish(now))return;
            Vec3 p=planned;
            if(p==null||p.distanceToSqr(actor.position())>36*36||!e.loaded(ColossusBody.boundsAt(p))
                    ||!ColossusBody.available(e.level(),actor,p)||!ColossusSessions.positionAvailable(actor,this,p))p=findPosition(e,actor);
            if(p==null||!joinBody(e,actor,p,ColossusRecovery.RECONSTRUCTED_HEALTH,true)
                    ||!runtime.command(getUUID(),ColossusCombatController.Command.FOLLOW)){discard();return;}
        }
        if(body==null||body.distanceToSqr(actor)>40*40){discard();return;}
        if(body.isAlive()&&leaseValid()){
            body.drive(e,runtime,getUUID());
            if(!isRemoved()&&body.isAlive()&&leaseValid())runtime.requestOptionalRecovery(getUUID());
        }
    }
    /** Owner scheduler calls after this tick's admitted attacks, in fair source order. True means a due opportunity was considered. */
    boolean resolveOptionalRecovery(ColossusNativeRuntime expected,long now){
        if(runtime!=expected||closing||isRemoved()||execution==null||!fundedActive()||!leaseValid()
                ||execution.level().getGameTime()!=now||!(execution.actor() instanceof ServerPlayer owner))return false;
        var settings=ColossusRecoveryStore.settings(owner);
        if(settings.isEmpty()){discard();return false;}
        if(awaitingRebuild){
            awaitingRebuild=false;
            if(!renewal.startAutomatic(now,settings.get(),percent->runtime.spendRenewal(getUUID(),percent)))discard();
            return true;
        }
        if(body==null||!body.isAlive()||body.isRemoved())return false;
        float fraction=body.getHealth()/Math.max(1,body.getMaxHealth());
        if(!renewal.repairDue(fraction,now,settings.get()))return false;
        float repair=renewal.repair(fraction,now,settings.get(),percent->runtime.spendRenewal(getUUID(),percent));
        if(repair>0&&!isRemoved()&&body.isAlive()&&leaseValid()){
            body.heal(repair*body.getMaxHealth());if(!isRemoved()&&body.isAlive()&&leaseValid())snapshotHealth(body);
        }
        return true;
    }
    private boolean joinBody(FamilyExecution e,ServerPlayer actor,Vec3 p,float fraction,boolean rebuilt){
        var dragon=new ColossusBody(bodyType.get(),e.level());body=dragon;
        if(!dragon.bind(this,actor,p,fraction)||!e.level().addFreshEntity(dragon)
                ||!leaseValid()||dragon.isRemoved()||!dragon.isAlive()
                ||rebuilt&&!ColossusSessions.reconstructed(actor,this)){
            dragon.discard();body=null;return false;
        }
        bodyCommitted=true;snapshotHealth(dragon);return true;
    }
    String menuPhase(){
        if(renewal.rebuilding())return "Reconstructing";
        return body==null?"Summoning":body.menuPhase();
    }
    boolean menuOrdersAvailable(){return !closing&&!renewal.rebuilding()&&body!=null&&body.menuReady();}
    public boolean command(ServerPlayer requester,ColossusCombatController.Command next,LivingEntity target,Vec3 location){
        if(execution==null||requester!=execution.actor()||runtime==null||body==null||closing||!leaseValid()
                ||!execution.level().getServer().isSameThread())return false;
        runtime.advance(ColossusSessions.earnedLimit(requester));
        if(isRemoved()||closing||!body.changeCommand(next,target,location))return false;
        // Command must reach the scheduler too; no untracked new strike permissions.
        if(runtime.command(getUUID(),next))return true;
        discard();return false;
    }
    public boolean strike(ServerPlayer requester,ColossusCombatController.Attack kind,LivingEntity target){
        if(execution==null||requester!=execution.actor()||runtime==null||body==null||closing||!leaseValid()
                ||!execution.level().getServer().isSameThread())return false;
        runtime.advance(ColossusSessions.earnedLimit(requester));
        return !isRemoved()&&!closing&&body.manualStrike(runtime,getUUID(),kind,target);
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
