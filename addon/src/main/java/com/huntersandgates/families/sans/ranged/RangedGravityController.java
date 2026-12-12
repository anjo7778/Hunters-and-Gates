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
        RangedAuthorityController.CompletionSupport completionDomain;RangedCompletionEncounter completionEncounter;long forceAt;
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
                if(e.actor() instanceof net.minecraft.server.level.ServerPlayer player){
                    RangedJobTrial.gravityOutcome(player,this);
                    RangedAscensionTrials.gravityOutcome(player,new AscensionMotion(this,control));
                }
                if(e.actor() instanceof net.minecraft.server.level.ServerPlayer player&&control.completionDomain!=null
                        &&control.completionEncounter!=null&&control.completionDomain.current(player))
                    RangedCompletionAchievements.gravityObserved(player,new CompletionMotion(this,control));
            }
            if(program.action()==RangedPreferences.GravityAction.CRUSH&&control.slammed&&!control.hit&&control.rose&&body.onGround()
                    &&PowerCombat.hasLoadedBlockSupport(execution.level(),body)){
                control.hit=true;e.hitExposure(exposure,body,program.damagePerOriginalTarget()/exposure.nativeBudget());
            }
            if((age-program.chargeTicks())%2!=0)continue;
            if(program.action()==RangedPreferences.GravityAction.REPULSION&&control.impulses>0)continue;
            var delta=program.impulse(control.original,body.position(),age);if(delta.lengthSqr()<1e-8)continue;
            if(e.actor() instanceof net.minecraft.server.level.ServerPlayer owner)
                delta=delta.scale(RangedAuthorityController.gravityMultiplier(owner,body));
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
            if(e.actor() instanceof net.minecraft.server.level.ServerPlayer player&&!control.masteryReported){
                control.completionDomain=RangedAuthorityController.completionDomain(player,body);
                control.completionEncounter=control.completionDomain==null?null:RangedCompletionEncounter.capture(player,body);
                control.forceAt=player.server.overworld().getGameTime();
            }
            body.setDeltaMovement(motion);body.hurtMarked=true;control.impulses++;
            if(delta.y<0)control.slammed=true;
            control.forceOrigin=body.position();control.lastImpulse=delta;control.forceTick=execution.level().getServer().getTickCount();
            if(age%4==0)e.effect(PowerEffectEntity.TETHER,program.center().add(0,.4,0),body.getBoundingBox().getCenter(),.1f,3);
        }
        if(!active||age>=program.chargeTicks()+program.durationTicks())discard();
    }
    /** Produced at the existing observed directional-motion boundary. A copy
     * of a diagnostic TargetObservation cannot construct this witness. */
    static final class CompletionMotion {
        final RangedGravityController source;final Control original;final int tick;
        final com.huntersandgates.policy.JudgmentCompletion.Control history;
        private CompletionMotion(RangedGravityController source,Control original){
            this.source=source;this.original=original;tick=source.getServer().getTickCount();
            history=new com.huntersandgates.policy.JudgmentCompletion.Control(UUID.randomUUID(),source.getUUID(),
                    source.execution.lease().nativeCastIdentity(),original.body.getUUID(),original.forceAt,
                    source.getServer().overworld().getGameTime(),original.body.position().distanceTo(original.forceOrigin));
        }
        boolean current(net.minecraft.server.level.ServerPlayer owner){return source.plan!=null&&source.plan.owner()==owner
                &&source.fundedActive()&&source.leaseValid()&&source.getServer().getTickCount()==tick
                &&source.controls.contains(original)&&original.masteryReported&&original.body.isAlive()
                &&original.completionDomain!=null&&original.completionDomain.current(owner)
                &&original.completionEncounter!=null&&original.completionEncounter.currentOwner()
                &&source.execution.level().getEntity(original.body.getUUID())==original.body;}
        LivingEntity target(){return original.body;}
        RangedCompletionEncounter encounter(){return original.completionEncounter;}
        RangedAuthorityController.CompletionSupport support(){return original.completionDomain;}
    }
    /** Issued only after the original resisted impulse produced real native
     * displacement. It neither requests another force nor borrows the dungeon
     * achievement's territorial support requirement. */
    static final class AscensionMotion {
        private final RangedGravityController source;
        private final Control original;
        private final int tick;
        private final com.huntersandgates.policy.JudgmentAscension.Control history;
        private AscensionMotion(RangedGravityController source,Control original){
            this.source=source;this.original=original;tick=source.getServer().getTickCount();
            history=new com.huntersandgates.policy.JudgmentAscension.Control(UUID.randomUUID(),source.getUUID(),
                    source.execution.lease().nativeCastIdentity(),original.body.getUUID(),source.committedPlayerMana(),
                    original.forceAt,source.getServer().overworld().getGameTime(),original.body.position().distanceTo(original.forceOrigin));
        }
        boolean current(net.minecraft.server.level.ServerPlayer owner){
            return source.plan!=null&&source.plan.owner()==owner&&source.fundedActive()&&source.leaseValid()
                    &&source.committedPlayerMana()>0&&source.committedPlayerMana()==source.plan.nativePrice()
                    &&source.getServer().getTickCount()==tick&&source.controls.contains(original)&&original.masteryReported
                    &&original.forceOrigin!=null&&original.lastImpulse!=null&&tick>original.forceTick
                    &&original.body.isAlive()&&!original.body.isRemoved()&&source.legal(original.body)
                    &&original.body.position().subtract(original.forceOrigin).dot(original.lastImpulse)>1e-5
                    &&source.execution.level().getEntity(original.body.getUUID())==original.body;
        }
        LivingEntity target(){return original.body;}
        com.huntersandgates.policy.JudgmentAscension.Control history(){return history;}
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
