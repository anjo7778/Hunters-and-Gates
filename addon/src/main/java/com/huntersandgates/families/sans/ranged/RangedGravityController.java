package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Deliberate paid native physics, not a teleport, NoAI toggle, invulnerability
 * or a second control owner. Original shared resistance/history admits each
 * target once; physical motion and collision remain Minecraft's. */
public final class RangedGravityController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final class Control {
        final RangedGravityProgram.Target original;final LivingEntity body;final Object interval=new Object();final int end;
        double peak;final double initialY;boolean rose,slammed,hit,ended,masteryReported;int impulses,forceTick;Vec3 forceOrigin,lastImpulse;
        Control(RangedGravityProgram.Target original,LivingEntity body,int end){this.original=original;this.body=body;this.end=end;initialY=peak=body.getY();}
    }
    private RangedNativeAdmission.Prepared plan;private FamilyExecution execution;private FamilyExecution.Exposure exposure;
    private final List<Control> controls=new ArrayList<>();private boolean tracked,admitted;
    public RangedGravityController(EntityType<? extends RangedGravityController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean initialize(FamilyExecution e){
        execution=e;plan=NativeCastCommits.rangedPlan(e);return plan!=null&&plan.gravityAction()&&plan.reserve(e.lease().nativeCastIdentity(),getUUID());
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.gravityAction()&&plan.validatePending(getUUID());}
    private boolean legal(LivingEntity body){
        return body!=null&&body.level()==level()&&body.isAlive()&&!body.isRemoved()&&execution.level().getEntity(body.getUUID())==body
                &&execution.actor().distanceToSqr(body)<=64*64&&execution.level().getWorldBorder().isWithinBounds(body.getBoundingBox())
                &&RangedHostility.allowed(execution.actor(),body,plan.gravity().originalFocus(body))
                &&PowerCombat.hasLoadedLineOfSight(execution.actor(),body)&&!NewControlAdmission.immune(body)
                &&!body.noPhysics&&!(body instanceof Mob mob&&mob.isNoAi())
                &&!body.isPassenger()&&!body.isVehicle()&&!PowerOperations.externalMotionBlocked(body);
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        if(plan==null||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()){discard();return;}
        age=elapsedNativePaidTicks();if(age<0){discard();return;}
        var program=plan.gravity().program();
        // Sample once per delivered tick. Never boost existing body momentum.
        double strength=e.actor() instanceof net.minecraft.server.level.ServerPlayer caster
                ?RangedManifestIntensity.outputFactor(RangedCombatRuntime.paidManifestIntensity(caster)):1;
        if(!tracked){
            plan.runtime().track(this,this);tracked=true;
            if(program.action()==RangedPreferences.GravityAction.CRUSH){exposure=e.claimExposure("entry");if(exposure==null){discard();return;}}
            // Paid readable preparation; not an independent damaging source.
            e.effect(PowerEffectEntity.SIGIL,program.center(),program.center().add(0,.1,0),2,program.chargeTicks());
        }
        if(age<program.chargeTicks())return;
        if(!admitted){
            admitted=true;
            for(var target:program.targets()){
                var body=plan.gravity().originalTarget(target.id()).orElse(null);if(!legal(body)||program.acceleration(target)<=0)continue;
                int actual=NewControlAdmission.quote(e,body,program.durationTicks());if(actual<1)continue;
                actual=com.huntersandgates.families.sans.SansNativePassives.incomingControl(body,"interrupt",actual);
                if(actual<1)continue;
                var control=new Control(target,body,age+actual);controls.add(control);
                NewControlAdmission.accepted(body);NewControlAdmission.observe(body,control.interval,"interrupt",actual);
            }
        }
        boolean active=false;
        for(var control:controls){
            if(control.ended)continue;var body=control.body;
            if(age>=control.end||!legal(body)){end(control);continue;}active=true;
            control.peak=Math.max(control.peak,body.getY());
            if(control.peak-control.initialY>.5)control.rose=true;
            if(!control.masteryReported&&control.forceOrigin!=null&&execution.level().getServer().getTickCount()>control.forceTick
                    &&body.position().subtract(control.forceOrigin).dot(control.lastImpulse)>1e-5){
                control.masteryReported=true;com.huntersandgates.progression.PowerMasteryEvents.control(e.actor(),body,e.lease(),true);
                if(e.actor() instanceof net.minecraft.server.level.ServerPlayer player)RangedJobTrial.gravityOutcome(player,this);
            }
            if(program.action()==RangedPreferences.GravityAction.CRUSH&&control.slammed&&!control.hit&&control.rose&&body.onGround()
                    &&PowerCombat.hasLoadedBlockSupport(execution.level(),body)){
                control.hit=true;e.hitExposure(exposure,body,RangedSovereignResistance.receivedFraction(body)*program.damagePerOriginalTarget()/exposure.nativeBudget());
            }
            if((age-program.chargeTicks())%2!=0)continue;
            if(program.action()==RangedPreferences.GravityAction.REPULSION&&control.impulses>0)continue;
            // Resolve the original paid interval at delivery. A stale body,
            // an exited opponent or a resisting Sovereign gets no Hall bonus.
            var hall=RangedCombatRuntime.existingHall(e.actor());
            double applied=hall==null||body.isInvisible()?strength:hall.controlFactor(body,body.getX(),body.getY(),body.getZ(),
                    RangedSovereignResistance.active(body),strength);
            var delta=program.impulse(control.original,body.position(),age).scale(applied*RangedSovereignResistance.receivedFraction(body));if(delta.lengthSqr()<1e-8)continue;
            var previous=body.getDeltaMovement();var motion=previous.add(delta);
            // Never erase an external high velocity or silently cap ordinary
            // player movement. Deny this additional force if not representable.
            if(!Double.isFinite(motion.lengthSqr())||motion.lengthSqr()>9)continue;
            // Normal native grounded velocity retains a small downward
            // component. The floor clips it during ordinary physics; it must
            // not veto an otherwise clear additional horizontal force. Check
            // availability of the full envelope, then clearance of this force.
            // Native physics still resolves the combined motion normally.
            var swept=body.getBoundingBox().minmax(body.getBoundingBox().move(motion));
            var combined=RangedLoadedSpace.inspect(body,swept);
            if(combined!=RangedLoadedSpace.Result.CLEAR&&combined!=RangedLoadedSpace.Result.BLOCKED)continue;
            var additional=body.getBoundingBox().minmax(body.getBoundingBox().move(delta));
            if(RangedLoadedSpace.inspect(body,additional)!=RangedLoadedSpace.Result.CLEAR)continue;
            body.setDeltaMovement(motion);body.hurtMarked=true;control.impulses++;
            if(delta.y<0)control.slammed=true;
            control.forceOrigin=body.position();control.lastImpulse=delta;control.forceTick=execution.level().getServer().getTickCount();
            if(age%4==0)e.effect(PowerEffectEntity.TETHER,program.center().add(0,.4,0),body.getBoundingBox().getCenter(),.1f,3);
        }
        if(!active||age>=program.chargeTicks()+program.durationTicks())discard();
    }
    public record TargetObservation(UUID id,int impulses,int end,boolean ended,double initialY,double peakY,Vec3 position,Vec3 velocity,boolean noAi,boolean noGravity,boolean lifted,boolean slammed,boolean damageAttempted,boolean actualDirectionalMotionObserved){}
    /** Read-only bounded original-source diagnostics, including a retired
     * retained source. No source/funding/movement rights can be reconstructed. */
    public List<TargetObservation> observations(){
        if(!(level() instanceof net.minecraft.server.level.ServerLevel l)||!l.getServer().isSameThread())return List.of();
        return controls.stream().map(c->new TargetObservation(c.body.getUUID(),c.impulses,c.end,c.ended,c.initialY,c.peak,c.body.position(),c.body.getDeltaMovement(),c.body instanceof Mob m&&m.isNoAi(),c.body.isNoGravity(),c.rose,c.slammed,c.hit,c.masteryReported)).toList();
    }
    private void end(Control control){if(!control.ended){control.ended=true;NewControlAdmission.ended(control.body,control.interval);}}
    @Override public Map<UUID,Double> committedDamage(){return Map.of();} // No promised landing/damage from predicted motion.
    @Override protected void cleanup(FamilyExecution e){
        try{for(var control:controls)end(control);}
        finally{if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
    }
}
