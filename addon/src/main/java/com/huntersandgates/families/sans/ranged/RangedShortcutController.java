package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** One native paid personal displacement; no position changes before the real
 * native MP/cooldown commit and no retries/refunds from a later failed route. */
public final class RangedShortcutController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private RangedNativeAdmission.Prepared plan;private boolean attempted;
    public RangedShortcutController(EntityType<? extends RangedShortcutController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.movementAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID()))return false;
        return NativeCastCommits.afterCommit(e.actor(),e.lease(),receipt->{
            if(attempted||!leaseValid()||!fundedActive()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice())return;
            attempted=true;plan.runtime().track(this,this);
            if(plan.evasionAction()){
                var escape=plan.evasion();var origin=e.actor().position();
                int before=RangedWorldWorkBudget.observedOwnerUse(plan.owner());var status=escape.activationStatus(plan.owner());boolean moved=false;
                var motionBefore=RangedCombatRuntime.NativeMotion.capture(plan.owner());
                if(status==RangedEvasionPlanning.Activation.CURRENT){
                    moved=escape.kind()==RangedEvasionPlanning.Kind.STEP?e.rangedEvasionStep(escape.destination()):e.teleport(escape.destination());
                    if(moved&&e.actor().position().distanceToSqr(origin)>.0025){setPos(e.actor().position());plan.runtime().evaded(this,origin);
                        if(JudgmentAwakening.awakened(plan.owner()) && e.paidSource()){
                            for(var id:escape.observation().stationaryThreatSources()){
                                var threat=e.level().getEntity(id);
                                if(threat instanceof net.minecraft.world.entity.projectile.Projectile arrow)threat=arrow.getOwner();
                                if(threat instanceof net.minecraft.world.entity.Mob attacker){
                                    com.huntersandgates.progression.PowerMasteryEvents.defended(e.actor(),attacker,e.lease(),
                                            com.huntersandgates.progression.MasteryEvidence.Kind.DODGE,1);
                                    break;
                                }
                            }
                        }}
                }
                plan.runtime().recordMovement(this,escape.airborne()?"AERIAL_STEP":escape.kind().name(),status==RangedEvasionPlanning.Activation.CURRENT&&!moved?"NATIVE_MOVEMENT_VETO":status.name(),before,origin,escape.destination(),moved,escape.observation().stationaryThreatSources(),motionBefore);
            }else if(plan.runtime().movementAvailable()&&plan.shortcut().currentObservation(plan.owner())){var origin=e.actor().position();if(e.teleport(plan.shortcut().destination())){setPos(e.actor().position());plan.runtime().personallyMoved(this,origin);}}
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.movementAction()&&plan.validatePending(getUUID());}
    @Override protected void serverTick(FamilyExecution e,int age){discard();}
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override protected void cleanup(FamilyExecution e){if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
}
