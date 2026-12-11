package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.NativeCastCommits;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** A finite charged, genuinely paid Karma consumer. It does not remove a
 * percentage of health, bypass armor, force a death, or add marks to itself. */
public final class RangedVerdictController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final IdentityHashMap<ServerPlayer,RangedVerdictController> ACTIVE=new IdentityHashMap<>();
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;
    private FamilyExecution.Exposure exposure;
    private boolean tracked,spent,consuming;
    public RangedVerdictController(EntityType<? extends RangedVerdictController> type,Level level){super(type,level);}
    static boolean canAdmit(ServerPlayer owner){var source=ACTIVE.get(owner);return source==null||source.isRemoved();}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution value){
        execution=value;plan=NativeCastCommits.rangedPlan(value);
        if(plan==null||!plan.verdictAction()||!canAdmit(plan.owner())||ACTIVE.size()>=64
                ||!plan.reserve(value.lease().nativeCastIdentity(),getUUID()))return false;
        ACTIVE.put(plan.owner(),this);return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution value){return plan!=null&&plan.verdictAction()
            &&ACTIVE.get(plan.owner())==this&&plan.validatePending(getUUID());}
    @Override protected void serverTick(FamilyExecution value,int age){
        if(plan==null||!plan.capacityActive(getUUID())||ACTIVE.get(plan.owner())!=this||committedPlayerMana()!=plan.nativePrice()){
            discard();return;
        }
        age=elapsedNativePaidTicks();if(age<0||!plan.verdict().targetCurrent()){discard();return;}
        if(!tracked){
            plan.runtime().track(this,this);tracked=true;exposure=value.claimExposure("entry");
            if(exposure==null){discard();return;}
            var point=plan.verdict().target().position();
            value.effect(PowerEffectEntity.SIGIL,point,point.add(0,.1,0),1.2f,RangedVerdictPlanning.CHARGE_TICKS);
        }
        if(age<RangedVerdictPlanning.CHARGE_TICKS)return;
        if(spent){discard();return;}
        spent=true;double marks;
        try{consuming=true;marks=RangedKarma.consume(plan.verdict().karma(),this,value);}
        finally{consuming=false;}
        // Consumed marks cannot be replayed if a native veto, new resistance,
        // invulnerability or ordinary armor prevents the resulting damage.
        try{
            if(marks>0){
                double damage=plan.verdict().actualDamage(marks);
                if(damage>0&&value.valid()){
                    value.effect(PowerEffectEntity.TETHER,value.actor().getEyePosition(),plan.verdict().target().getEyePosition(),.2f,6);
                    value.hitExposure(exposure,plan.verdict().target(),Math.min(1,damage/exposure.nativeBudget()));
                }
            }
        }catch(IllegalArgumentException changedNativeResistance){
            // An invalid native resistance projection denies this spent
            // attempt; it never converts uncertainty into unresisted damage.
        }finally{discard();}
    }
    boolean ownsKarmaRequest(RangedKarma.Claim original,FamilyExecution value){return consuming&&spent&&plan!=null
            &&value==execution&&plan.verdict().karma()==original&&ACTIVE.get(plan.owner())==this
            &&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())&&value.paidSource()
            &&elapsedNativePaidTicks()>=RangedVerdictPlanning.CHARGE_TICKS&&elapsedNativePaidTicks()<=RangedVerdictPlanning.LIFETIME_TICKS
            &&plan.verdict().targetCurrent();}
    @Override public Map<UUID,Double> committedDamage(){return !spent&&plan!=null
            ?Map.of(plan.verdict().target().getUUID(),plan.verdict().maximumDamage()):Map.of();}
    @Override protected void cleanup(FamilyExecution value){
        if(plan!=null)try{ACTIVE.remove(plan.owner(),this);plan.runtime().removed(this);}finally{plan.close();}
    }
}
