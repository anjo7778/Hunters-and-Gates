package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** One finite original paid Verdict attempt. No ordinary NPC enrollment,
 * health floor, instant kill, invulnerability or private damage pipeline. */
public final class RangedVerdictController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private RangedNativeAdmission.Prepared plan;private FamilyExecution execution;private FamilyExecution.Exposure exposure;
    private boolean tracked,attempted,consuming;
    private PowerEffectEntity warning;private int telegraphAt=-1;
    public RangedVerdictController(EntityType<? extends RangedVerdictController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution execution){
        this.execution=execution;plan=NativeCastCommits.rangedPlan(execution);
        return plan!=null&&plan.verdictAction()&&plan.reserve(execution.lease().nativeCastIdentity(),getUUID());
    }
    @Override protected boolean validateFundedPlan(FamilyExecution execution){return plan!=null&&plan.verdictAction()&&plan.validatePending(getUUID());}
    boolean markConsumptionAllowed(RangedCombatRuntime runtime,LivingEntity target){
        return consuming&&!attempted&&plan!=null&&plan.runtime()==runtime&&target==plan.verdict().target()&&plan.verdict().legalTarget()
                &&execution!=null&&execution.step()==RangedExecutionDefinitions.VERDICT&&execution.paidSource()
                &&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())&&committedPlayerMana()==plan.nativePrice()
                &&elapsedNativePaidTicks()>=RangedVerdictProgram.CHARGE_TICKS&&elapsedNativePaidTicks()<RangedVerdictProgram.LIFETIME
                &&warningCurrent()&&getServer().getTickCount()-telegraphAt>=RangedVerdictProgram.CHARGE_TICKS&&warning.age()>=RangedVerdictProgram.CHARGE_TICKS
                &&getServer().isSameThread()&&plan.owner().serverLevel().getEntity(getUUID())==this;
    }
    private boolean warningCurrent(){return warning!=null&&!warning.isRemoved()&&warning.level()==level()
            &&plan.owner().serverLevel().getEntity(warning.getUUID())==warning&&warning.actor()==plan.owner()
            &&warning.sourceAbility().equals(execution.abilityId())&&warning.style()==PowerEffectEntity.SIGIL
            &&warning.lifetime()>=RangedVerdictProgram.CHARGE_TICKS+1;}
    @Override protected void serverTick(FamilyExecution execution,int ignoredAge){
        if(plan==null||!plan.verdictAction()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()
                ||!execution.paidSource()||!plan.verdict().legalTarget()){discard();return;}
        int age=elapsedNativePaidTicks();if(age<0||age>=RangedVerdictProgram.LIFETIME){discard();return;}
        var target=plan.verdict().target();
        if(!tracked){
            exposure=execution.claimExposure("entry");if(exposure==null){discard();return;}
            plan.runtime().track(this,this);tracked=true;
            if(!RangedWorldWorkBudget.tryUse(plan.owner(),plan.owner().getBoundingBox().inflate(128),128)){discard();return;}
            warning=execution.effect(PowerEffectEntity.SIGIL,target.position(),target.position().add(0,.1,0),1,RangedVerdictProgram.CHARGE_TICKS+2);
            if(!warningCurrent()){discard();return;}telegraphAt=getServer().getTickCount();
        }
        if(!warningCurrent()){discard();return;}
        // Move only the explicitly paid cosmetic marker, never the owner or
        // target. Ten genuinely ticking marker/native-clock ticks
        // precede damage; source initialization cannot warm the warning free.
        warning.setPos(target.position());
        if(getServer().getTickCount()-telegraphAt<RangedVerdictProgram.CHARGE_TICKS||warning.age()<RangedVerdictProgram.CHARGE_TICKS)return;
        if(attempted){discard();return;}
        RangedKarmaLedger.Consumed spent;
        consuming=true;try{spent=plan.runtime().consumeVerdict(this,target,plan.verdict().marks());}finally{consuming=false;}
        // Consume before the one original native attempt. Native rejection,
        // armor, immunity or zero useful HP loss never restores these marks.
        attempted=true;
        if(spent!=null){
            final double amount;
            try{
                amount=plan.verdict().actualDamage(spent.amount());
            }catch(IllegalArgumentException invalidNativeSoulStats){
                // Malformed/unsupported late stats deny this already spent
                // attempt. Never manufacture output, restore marks or fault
                // the world's entity tick for an unrepresentable quote.
                discard();return;
            }
            if(amount>0&&amount<=exposure.nativeBudget())execution.hitExposure(exposure,target,
                    RangedSovereignResistance.receivedFraction(target)*amount/exposure.nativeBudget());
        }
        discard();
    }
    @Override public Map<UUID,Double> committedDamage(){return attempted||plan==null?Map.of():Map.of(plan.verdict().target().getUUID(),plan.verdict().damage());}
    @Override protected void cleanup(FamilyExecution execution){consuming=false;try{if(warning!=null)warning.discard();}
        finally{if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}}
}
