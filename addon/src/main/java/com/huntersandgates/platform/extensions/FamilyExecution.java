package com.huntersandgates.platform.extensions;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.formation.FormationCombatBudget;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.AutomationControls;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.solocraft.entity.HunterEntity;

/** Canonical source attribution for immediate and delayed family operations; never a new resource owner. */
public final class FamilyExecution {
    private final LivingEntity actor;private final PowerEngine.StepLease lease;private final FamilyModuleRegistry.Entry entry;
    FamilyExecution(LivingEntity actor,PowerEngine.StepLease lease,FamilyModuleRegistry.Entry entry){this.actor=actor;this.lease=lease;this.entry=entry;}
    FamilyExecution forController(LeasedFamilyController controller,com.huntersandgates.power.NativeCastCommits.Funding token){
        var scoped=token==null?lease.narrow(actor,controller::liveSource):lease.narrowFunded(actor,controller::liveSource,token);
        return scoped==null?null:new FamilyExecution(actor,scoped,entry);
    }
    public LivingEntity actor(){return actor;}public ServerLevel level(){return (ServerLevel)actor.level();}
    public PowerEngine.StepLease lease(){return lease;}public PowerCatalog.Step step(){return lease.step();}
    public String abilityId(){return lease.abilityId();}public String family(){return entry.family();}public FamilyModule.Limits limits(){return entry.handler().limits();}
    public boolean valid(){return lease.valid(actor)&&!PowerOperations.suppressed(actor);}
    /** Pure plan/geometry checks only. This does not grant an effect lease or native activation. */
    public boolean planningValid(){return lease.planningValid(actor)&&!PowerOperations.suppressed(actor);}
    public List<LivingEntity> hostiles(double range,int limit){return planningValid()&&Double.isFinite(range)&&range>0?PowerTargets.hostiles(actor,Math.min(limits().range(),range),Math.max(1,Math.min(16,limit))):List.of();}
    public List<LivingEntity> allies(double range){return planningValid()&&Double.isFinite(range)&&range>=0?PowerTargets.allies(actor,Math.min(limits().range(),range)):List.of();}
    public boolean loaded(AABB body){return body!=null&&planningValid()&&body.getXsize()<=limits().range()*2&&body.getYsize()<=limits().range()*2&&body.getZsize()<=limits().range()*2
            &&body.getCenter().distanceToSqr(actor.position())<=limits().range()*limits().range()
            &&PowerCombat.isLoadedAndUnobstructed(level(),actor,body);}
    public boolean hit(LivingEntity target,double baseDamage){
        if(target==null||!valid()||!Double.isFinite(baseDamage)||baseDamage<=0||baseDamage>step().number("damage",0)
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!PowerCombat.hasLoadedLineOfSight(actor,target)
                ||!FormationCombatBudget.mayHit(actor,target.getUUID()))return false;
        if(!PowerTargets.hit(actor,target,PowerEngine.damage(actor,baseDamage),step(),lease))return false;
        FormationCombatBudget.hit(actor,target.getUUID());return true;
    }
    public boolean control(LivingEntity target,String mode,int ticks){
        if(target==null||!valid()||ticks<1||ticks>Math.min(200,step().integer("duration_ticks",limits().durationTicks()))
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!entry.handler().controls().contains(mode)
                ||PowerOperations.controlledBy(actor,target,mode,lease))return false;
        PowerOperations.applyControl(actor,target,mode,ticks,lease);return PowerOperations.controlledBy(actor,target,mode,lease);
    }
    /** Intent is rechecked at the delayed movement boundary, not inferred from an old offensive slot. */
    public boolean teleport(Vec3 destination){
        return valid()&&destination.distanceToSqr(actor.position())<=limits().range()*limits().range()
                &&(!(actor instanceof HunterEntity hunter)||entry.handler().npcMayMove(hunter,step()))
                &&PowerTargets.safeTeleport(actor,destination,lease);
    }
    public boolean upkeep(AutomationControls controls){return valid()&&entry.handler().nativeUpkeep()&&PowerSustain.spend(actor,lease,controls);}
    public boolean status(LivingEntity target,net.minecraft.world.effect.MobEffectInstance effect){
        return valid()&&FamilyModules.permitsStatus(actor,target,effect,lease)&&PowerRuntime.applyStatus(actor,target,effect,lease);
    }
    /** Release this exact source even after revocation; never removes another lease's contribution. */
    public PowerRuntime.StatusRelease releaseStatuses(){return PowerRuntime.releaseStatuses(actor,lease);}
    public boolean spawn(LeasedFamilyController controller){return FamilyConstructs.spawn(this,controller);}
    public boolean spawnFunded(LeasedFamilyController controller){return FamilyConstructs.spawnFunded(this,controller);}
    public PowerEffectEntity effect(int style,Vec3 origin,Vec3 end,float radius,int ticks){
        if(!valid()||!Float.isFinite(radius)||radius<=0||radius>limits().range()||style<0||style>PowerEffectEntity.SOUL_STATE||ticks<1||ticks>limits().durationTicks()||origin.distanceToSqr(actor.position())>limits().range()*limits().range()
                ||end.distanceToSqr(actor.position())>limits().range()*limits().range())return null;
        return PowerEffectEntity.spawn(actor,abilityId(),style,origin,end,radius,ticks);
    }
}
