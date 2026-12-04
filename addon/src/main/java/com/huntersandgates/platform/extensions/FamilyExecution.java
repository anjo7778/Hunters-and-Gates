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
    private LeasedFamilyController controller;
    private com.huntersandgates.power.NativeCastCommits.Funding funding;
    private final java.util.Map<String,Long> nextSpends=new java.util.HashMap<>();
    private final java.util.Set<String> exposureCredits=new java.util.HashSet<>();
    private final java.util.Map<String,int[]> blasterCredits=new java.util.HashMap<>();
    private boolean entryExposureClaimed;
    private TargetMotion judgmentMotion;
    private boolean spending;
    private boolean finished;private double submittedDamage,confirmedDamage,refundedMana,refundBudget=-1;
    FamilyExecution(LivingEntity actor,PowerEngine.StepLease lease,FamilyModuleRegistry.Entry entry){this.actor=actor;this.lease=lease;this.entry=entry;}
    FamilyExecution forController(LeasedFamilyController controller,com.huntersandgates.power.NativeCastCommits.Funding token){
        var scoped=token==null?lease.narrow(actor,controller::liveSource):lease.narrowFunded(actor,controller::liveSource,token);
        if(scoped==null)return null;
        var result=new FamilyExecution(actor,scoped,entry);result.controller=controller;result.funding=token;return result;
    }
    public LivingEntity actor(){return actor;}public ServerLevel level(){return (ServerLevel)actor.level();}
    public PowerEngine.StepLease lease(){return lease;}public PowerCatalog.Step step(){return lease.step();}
    public String abilityId(){return lease.abilityId();}public String family(){return entry.family();}public FamilyModule.Limits limits(){return entry.handler().limits();}
    public boolean valid(){return lease.valid(actor)&&!PowerOperations.suppressed(actor);}
    public boolean paidSource(){return valid()&&funding!=null&&controller!=null&&funding.committedPlayerMana(controller)>0&&controller.leaseValid();}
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
    /** New effects share one target's diminishing/rolling budget, including observed legacy control. */
    public boolean controlNew(LivingEntity target,String mode,int ticks){
        if(!NewControlAdmission.hard(mode)||!entry.handler().controls().contains(mode))return false;
        int admitted=NewControlAdmission.quote(this,target,ticks);
        if(admitted<1||!control(target,mode,admitted))return false;
        NewControlAdmission.accepted(target);return true;
    }
    private boolean movementReady(){return valid()&&actor instanceof net.minecraft.server.level.ServerPlayer player
            &&!actor.isPassenger()&&!actor.isVehicle()&&!PowerOperations.externalMotionBlocked(actor)
            &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player)
            &&!com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player);}
    /** Both complete destinations are checked before one server-thread atomic position exchange. */
    public boolean exchange(LivingEntity target){
        if(!movementReady()||target==null||!PowerTargets.standable(actor,target.position())
                ||!PowerTargets.standable(target,actor.position())||NewControlAdmission.quote(this,target,2)<1)return false;
        Vec3 from=actor.position(),to=target.position();
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,to,lease)
                ||com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,target,from,lease))return false;
        if(from.distanceToSqr(to)<1||!controlNew(target,"interrupt",2))return false;
        relocate(actor,to);relocate(target,from);
        com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,from,to,lease);
        effect(PowerEffectEntity.PORTAL,from,from.add(0,2,0),1,15);
        return true;
    }
    /** Source-owned forced teleport after the same resistance, policy and collision checks. */
    public boolean teleportTarget(LivingEntity target,Vec3 destination){
        if(target==null||destination==null||!Double.isFinite(destination.lengthSqr())||!valid()
                ||target.position().distanceToSqr(destination)>limits().range()*limits().range()
                ||actor.position().distanceToSqr(destination)>limits().range()*limits().range()
                ||!PowerTargets.standable(target,destination)||NewControlAdmission.quote(this,target,2)<1)return false;
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,target,destination,lease))return false;
        if(!controlNew(target,"interrupt",2))return false;relocate(target,destination);return true;
    }
    /** At most three loaded, collision-clipped blocks per separately resisted impulse. */
    public boolean moveTarget(LivingEntity target,Vec3 delta,int controlTicks){
        if(target==null||delta==null||!Double.isFinite(delta.lengthSqr())||delta.lengthSqr()<=.0001||delta.lengthSqr()>9
                ||controlTicks<1||!entry.handler().controls().contains("interrupt"))return false;
        int admitted=NewControlAdmission.quote(this,target,controlTicks);
        if(admitted<1)return false;
        // The same admission governs both the loss-of-control interval and physical impulse.
        // Partial native resistance and repeated control must not leave a full-strength displacement.
        int actual=com.huntersandgates.families.sans.SansNativePassives.incomingControl(target,"interrupt",admitted);
        delta=delta.scale(Math.min(1,actual/(double)controlTicks));
        double allowed=0,blocked=1;
        for(int i=0;i<12;i++){
            double mid=(allowed+blocked)/2;Vec3 part=delta.scale(mid);
            if(actor.position().distanceToSqr(target.position().add(part))<=limits().range()*limits().range()
                    &&PowerCombat.isLoadedAndUnobstructed(level(),target,target.getBoundingBox().expandTowards(part)))allowed=mid;
            else blocked=mid;
        }
        if(allowed*delta.length()<.05||!control(target,"interrupt",admitted))return false;
        NewControlAdmission.accepted(target);
        Vec3 destination=target.position().add(delta.scale(allowed));
        if(family().equals("sans"))destination=com.huntersandgates.families.sans.SansCorridorController.displacedDestination(this,target,target.position(),destination);
        relocate(target,destination);return true;
    }
    /**
     * One finite Final Judgment movement episode. Native admission is paid once,
     * and both its duration and its distance shrink with the actual resistance.
     * This is not permission to hold a target for the whole cinematic.
     *
     * The first advance belongs to this server tick. Five advances therefore
     * occupy this tick and the following four ticks; callers that display a
     * launch pose at tick N start this episode at N+1 to arrive at N+5.
     */
    public TargetMotion beginJudgmentMotion(LivingEntity target,Vec3 delta,int ticks){
        var admission=quoteJudgmentMotion(target,delta,ticks);
        if(admission==null)return null;
        if(judgmentMotion!=null)judgmentMotion.close();
        Vec3 start=target.position(),scaled=delta.scale(admission.actual/(double)ticks);
        if(scaled.lengthSqr()<.0025)return null;
        if(!control(target,"interrupt",admission.admitted)){
            PowerOperations.releaseControl(actor,target,lease);return null;
        }
        NewControlAdmission.accepted(target);
        // Native control/mastery callbacks can revoke the source or move its
        // victim. Never recapture that new position or retain an orphaned hold.
        if(!judgmentTargetValid(target)||target.position().distanceToSqr(start)>.000001
                ||!PowerOperations.controlledBy(actor,target,"interrupt",lease)){
            PowerOperations.releaseControl(actor,target,lease);return null;
        }
        judgmentMotion=new TargetMotion(target,start,scaled,admission.actual,level().getGameTime());
        return judgmentMotion;
    }
    /** Warning geometry only: this forecast grants no control or future movement. */
    public int judgmentMotionTicks(LivingEntity target,Vec3 delta,int ticks){
        var admission=quoteJudgmentMotion(target,delta,ticks);return admission==null?0:admission.actual;
    }
    private record MotionAdmission(int admitted,int actual){}
    private MotionAdmission quoteJudgmentMotion(LivingEntity target,Vec3 delta,int ticks){
        if(!abilityId().equals("sans_final_judgment")||!step().text("handler","").equals("sans:final_judgment")
                ||!entry.handler().controls().contains("interrupt")||!(actor instanceof net.minecraft.server.level.ServerPlayer)
                ||delta==null||!Double.isFinite(delta.lengthSqr())||ticks<1||ticks>5
                ||delta.length()/ticks<.05||delta.lengthSqr()>Math.pow(Math.min(12,3*ticks),2)
                ||!judgmentTargetValid(target))return null;
        if(judgmentMotion!=null){
            if(judgmentMotion.status==MotionResult.ACTIVE
                    ||PowerOperations.controlledBy(actor,judgmentMotion.target,"interrupt",lease))return null;
        }
        if(PowerCombat.loadedClearance(level(),target,target.getBoundingBox())!=PowerCombat.LoadedClearance.CLEAR)return null;
        int admitted=Math.min(ticks,NewControlAdmission.quote(this,target,ticks));
        if(admitted<1)return null;
        int actual=com.huntersandgates.families.sans.SansNativePassives.incomingControl(target,"interrupt",admitted);
        if(actual<1||actual>ticks)return null;
        return delta.length()*actual/ticks<.05?null:new MotionAdmission(admitted,actual);
    }
    private boolean judgmentTargetValid(LivingEntity target){
        return target!=null&&paidSource()&&level().getServer().isSameThread()
                &&target.level()==level()&&target.isAlive()&&!target.isRemoved()&&!target.isSpectator()
                &&!target.isPassenger()&&!target.isVehicle()&&!target.noPhysics
                &&!NewControlAdmission.immune(target)
                &&actor.distanceToSqr(target)<=limits().range()*limits().range()
                &&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target)
                &&PowerCombat.hasLoadedLineOfSight(actor,target)
                &&!PowerOperations.has(target,PowerCatalog.Operator.DASH)
                &&!PowerOperations.has(target,PowerCatalog.Operator.PHASE);
    }
    public enum MotionResult { ACTIVE, COMPLETE, BLOCKED, REVOKED, DISPLACED }
    /** Opaque source-owned custody: no caller-supplied coordinates after admission. */
    public final class TargetMotion implements AutoCloseable {
        private final LivingEntity target;
        private final Vec3 start,delta,destination;
        private final int ticks;
        private final long began;
        private Vec3 expected;
        private int steps;
        private long lastTick=Long.MIN_VALUE;
        private MotionResult status=MotionResult.ACTIVE;
        private boolean closed;
        private TargetMotion(LivingEntity target,Vec3 start,Vec3 delta,int ticks,long began){
            this.target=target;this.start=start;this.delta=delta;this.destination=start.add(delta);
            this.expected=start;this.ticks=ticks;this.began=began;
        }
        public Vec3 destination(){return destination;}
        public int actualTicks(){return ticks;}
        public MotionResult status(){return status;}
        public MotionResult advance(){
            if(status!=MotionResult.ACTIVE)return status;
            if(closed||judgmentMotion!=this||!judgmentTargetValid(target)
                    ||!PowerOperations.controlledBy(actor,target,"interrupt",lease))return stop(MotionResult.REVOKED);
            long now=level().getGameTime();
            if(now==lastTick)return status;
            if(now!=began+steps)return stop(MotionResult.REVOKED);
            if(target.position().distanceToSqr(expected)>.000001)return stop(MotionResult.DISPLACED);
            Vec3 step=start.add(delta.scale((steps+1)/(double)ticks)).subtract(target.position());
            if(!Double.isFinite(step.lengthSqr())||step.lengthSqr()>9.000001)return stop(MotionResult.REVOKED);
            if(PowerCombat.loadedClearance(level(),target,target.getBoundingBox())!=PowerCombat.LoadedClearance.CLEAR)return stop(MotionResult.BLOCKED);
            double allowed=1;
            var clearance=clearance(step);
            if(clearance==PowerCombat.LoadedClearance.UNAVAILABLE)return stop(MotionResult.BLOCKED);
            if(clearance==PowerCombat.LoadedClearance.BLOCKED){
                double low=0,high=1;
                for(int i=0;i<12;i++){
                    double mid=(low+high)/2;
                    var probe=clearance(step.scale(mid));
                    if(probe==PowerCombat.LoadedClearance.UNAVAILABLE)return stop(MotionResult.BLOCKED);
                    if(probe==PowerCombat.LoadedClearance.CLEAR)low=mid;else high=mid;
                }
                allowed=low;
            }
            Vec3 clipped=step.scale(allowed);
            if(clipped.lengthSqr()<.0025)return stop(MotionResult.BLOCKED);
            // Fixed-plane choreography cannot inherit Corridor's remote exit.
            // Trace is read-only; displacedDestination would post a teleport
            // event even if we subsequently rejected the redirected position.
            var route=com.huntersandgates.families.sans.SansCorridorController.trace(FamilyExecution.this,
                    target.position().add(0,target.getBbHeight()/2,0),clipped.normalize(),clipped.length(),target.getBbWidth()/2);
            if(!route.pairs().isEmpty())return stop(MotionResult.BLOCKED);
            if(!judgmentTargetValid(target)||!PowerOperations.controlledBy(actor,target,"interrupt",lease)
                    ||target.position().distanceToSqr(expected)>.000001)return stop(MotionResult.REVOKED);
            if(clearance(clipped)!=PowerCombat.LoadedClearance.CLEAR)return stop(MotionResult.BLOCKED);
            Vec3 before=target.position(),arrival=before.add(clipped);relocate(target,arrival);
            if(target.level()!=level()||target.position().distanceToSqr(arrival)>.000001)return stop(MotionResult.DISPLACED);
            expected=target.position();double rise=expected.y-before.y;
            if(rise>0)com.huntersandgates.families.sans.SansJudgmentFalls.recordRise(controller.getUUID(),target,rise);
            if(closed||judgmentMotion!=this||!judgmentTargetValid(target)
                    ||!PowerOperations.controlledBy(actor,target,"interrupt",lease))return stop(MotionResult.REVOKED);
            lastTick=now;steps++;
            if(allowed<1)return stop(MotionResult.BLOCKED);
            if(steps==ticks)status=MotionResult.COMPLETE;
            // A completed episode leaves its last admitted native control tick
            // to expire normally. Cancellation/owner removal releases it early.
            return status;
        }
        private PowerCombat.LoadedClearance clearance(Vec3 part){
            return actor.position().distanceToSqr(target.position().add(part))<=limits().range()*limits().range()
                    ?PowerCombat.loadedClearance(level(),target,target.getBoundingBox().expandTowards(part))
                    :PowerCombat.LoadedClearance.BLOCKED;
        }
        private MotionResult stop(MotionResult result){status=result;close();return status;}
        @Override public void close(){
            if(closed)return;closed=true;
            if(status==MotionResult.ACTIVE)status=MotionResult.REVOKED;
            if(judgmentMotion==this){
                judgmentMotion=null;
                PowerOperations.releaseControl(actor,target,lease);
            }
        }
    }
    private static void relocate(LivingEntity target,Vec3 destination){
        if(target instanceof net.minecraft.server.level.ServerPlayer player)player.connection.teleport(destination.x,destination.y,destination.z,player.getYRot(),player.getXRot());
        else target.teleportTo(destination.x,destination.y,destination.z);
        target.setDeltaMovement(Vec3.ZERO);target.hurtMarked=true;
    }
    /** Intent is rechecked at the delayed movement boundary, not inferred from an old offensive slot. */
    public boolean teleport(Vec3 destination){
        return valid()&&!(actor instanceof net.minecraft.server.level.ServerPlayer player
                    &&com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player))
                &&destination.distanceToSqr(actor.position())<=limits().range()*limits().range()
                &&(!(actor instanceof HunterEntity hunter)||entry.handler().npcMayMove(hunter,step()))
                &&PowerTargets.safeTeleport(actor,destination,lease);
    }
    public boolean upkeep(AutomationControls controls){return valid()&&entry.handler().nativeUpkeep()&&PowerSustain.spend(actor,lease,controls);}
    /** Spend only through a declared channel of this exact, completed native paid controller. */
    public boolean spend(String channel,int reservePercent){
        return spend(channel,reservePercent,1,null);
    }
    /** Only Constellation's reviewed three-node volley can quote these immutable admitted profiles. */
    public boolean spendBlasterVolley(int reservePercent,int... nodes){
        if(!abilityId().equals("sans_gaster_constellation")||!blasterNodes(nodes,3))return false;
        return spend("volley",reservePercent,lease.blasters().priceMultiplier(nodes),nodes.clone());
    }
    private boolean spend(String channel,int reservePercent,double priceMultiplier,int[] nodes){
        var rule=entry.nativeSpends().get(channel);
        if(rule==null||spending||funding==null||controller==null||funding.committedPlayerMana(controller)<=0
                ||!(actor instanceof net.minecraft.server.level.ServerPlayer)||!level().getServer().isSameThread()
                ||!valid()||!controller.leaseValid()||net.solocraft.api.HunterMana.isFree(actor))return false;
        long now=level().getGameTime();if(now<nextSpends.getOrDefault(channel,Long.MIN_VALUE))return false;
        double maximum=net.solocraft.api.HunterMana.maximum(actor),current=net.solocraft.api.HunterMana.current(actor);
        int standard=NativePercentRules.quote(maximum,rule.percent());
        int amount=com.huntersandgates.families.sans.SansBlasterProfiles.weightedPrice(standard,priceMultiplier);
        if(!NativePercentRules.affordable(current,maximum,amount,reservePercent))return false;
        // Reserve cadence before native callbacks to exclude nested same-source debits.
        nextSpends.put(channel,now+rule.intervalTicks());spending=true;
        try{
            boolean paid=net.solocraft.api.HunterMana.spend(actor,amount)&&valid()&&controller.leaseValid();
            if(paid&&entry.damageBudgets().containsKey(channel)){
                exposureCredits.add(channel);
                if(nodes!=null)blasterCredits.put(channel,nodes);else blasterCredits.remove(channel);
            }
            return paid;
        }
        finally{spending=false;}
    }
    /** An indivisible source-owned allocation. It stores exposure accounting, never a refundable resource balance. */
    public static final class Exposure {
        private final FamilyExecution source;private final double nativeBudget;
        private final java.util.Map<java.util.UUID,Double> allocated=new java.util.HashMap<>();
        private Exposure(FamilyExecution source,double amount){this.source=source;nativeBudget=amount;}
        public double nativeBudget(){return nativeBudget;}
    }
    public Exposure claimExposure(String channel){
        return claimExposure(channel,1);
    }
    private boolean blasterNodes(int[] nodes,int required){
        var quote=lease.blasters();
        return family().equals("sans")&&quote!=null&&quote.eligible(actor)&&quote.abilityId().equals(abilityId())
                &&nodes!=null&&nodes.length==required&&java.util.Arrays.stream(nodes).distinct().count()==required
                &&java.util.Arrays.stream(nodes).allMatch(i->i>=0&&i<quote.size());
    }
    /** The native entry or exact paid volley fixes both composition and total weighted exposure. */
    public Exposure claimBlasterExposure(String channel,int... nodes){
        int required=switch(abilityId()){
            case "sans_gaster_constellation"->channel.equals("volley")?3:0;
            case "sans_gaster_armageddon"->channel.equals("entry")?48:0;
            case "sans_final_judgment"->channel.equals("entry")?12:0;
            default->0;
        };
        if(required==0||!blasterNodes(nodes,required))return null;
        if(!channel.equals("entry")&&!java.util.Arrays.equals(nodes,blasterCredits.remove(channel)))return null;
        double mean=java.util.Arrays.stream(nodes).mapToDouble(i->lease.blasters().damageMultiplier(i)).average().orElse(0);
        return claimExposure(channel,mean);
    }
    private Exposure claimExposure(String channel,double profileMultiplier){
        var multiple=entry.damageBudgets().get(channel);
        if(multiple==null||!valid()||controller==null||funding==null||funding.committedPlayerMana(controller)<=0)return null;
        if(channel.equals("entry")){if(entryExposureClaimed)return null;entryExposureClaimed=true;}
        else if(!exposureCredits.remove(channel))return null;
        double nativeBudget=PowerEngine.damage(actor,step().number("damage",0))*multiple*profileMultiplier;
        return Double.isFinite(nativeBudget)&&nativeBudget>0?new Exposure(this,nativeBudget):null;
    }
    /** Aggregate same-frame intersecting nodes before calling: one native hit preserves the common exposure cadence. */
    public boolean hitExposure(Exposure exposure,LivingEntity target,double fraction){
        if(exposure==null||exposure.source!=this||!valid()||target==null||!Double.isFinite(fraction)||fraction<=0||fraction>1
                ||actor.distanceToSqr(target)>limits().range()*limits().range()
                ||!(entry.handler().extendedRange()&&family().equals("sans")
                    ?com.huntersandgates.families.sans.SansBlasterProfiles.observed(actor,target,limits().range()):PowerCombat.hasLoadedLineOfSight(actor,target))
                ||!FormationCombatBudget.mayHit(actor,target.getUUID())||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target))return false;
        if(exposure.allocated.size()>=16&&!exposure.allocated.containsKey(target.getUUID()))return false;
        double previous=exposure.allocated.getOrDefault(target.getUUID(),0.0),share=Math.min(fraction,1-previous);
        if(share<=.000001)return false;
        // Consume an attempted exposure before native callbacks; invulnerability or a block cannot bank extra later damage.
        exposure.allocated.put(target.getUUID(),previous+share);
        if(!PowerTargets.hit(actor,target,(float)(exposure.nativeBudget*share),step(),lease))return false;
        FormationCombatBudget.hit(actor,target.getUUID());return true;
    }
    /** Exact actual-damage return from one bounded paid channel; pulses cannot each add full INT scaling. */
    public double hitAndRefund(LivingEntity target,double baseShare,double sourceDamageBudget){
        double fraction=entry.handler().maxRefundFraction(),base=step().number("damage",0);
        if(fraction<=0||funding==null||controller==null||funding.committedPlayerMana(controller)<=0||!valid()
                ||target==null||target==actor||target.level()!=level()||!Double.isFinite(baseShare)||baseShare<=0||baseShare>base
                ||!Double.isFinite(sourceDamageBudget)||sourceDamageBudget<=0||sourceDamageBudget>PowerEngine.damage(actor,base)+.0001
                ||target.getPersistentData().contains("huntersgates_summoner")
                ||target instanceof net.minecraft.world.entity.OwnableEntity
                ||!(target instanceof net.minecraft.world.entity.monster.Enemy||target instanceof net.minecraft.world.entity.player.Player||target instanceof net.solocraft.entity.HunterEntity)
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!PowerCombat.hasLoadedLineOfSight(actor,target)
                ||!FormationCombatBudget.mayHit(actor,target.getUUID()))return 0;
        if(refundBudget<0)refundBudget=sourceDamageBudget;
        if(Math.abs(refundBudget-sourceDamageBudget)>.0001)return 0;
        double amount=Math.min(refundBudget-submittedDamage,refundBudget*(baseShare/base));if(amount<=0)return 0;
        submittedDamage+=amount;
        float before=target.getHealth()+target.getAbsorptionAmount();
        if(!PowerTargets.hit(actor,target,(float)amount,step(),lease))return 0;
        FormationCombatBudget.hit(actor,target.getUUID());
        double actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());confirmedDamage+=Math.min(amount,actual);
        double cap=funding.committedPlayerMana(controller)*fraction;
        double entitled=Math.min(cap,cap*confirmedDamage/refundBudget),request=Math.max(0,entitled-refundedMana);
        if(request>0&&valid()&&actor instanceof net.minecraft.server.level.ServerPlayer){
            var nativeState=actor.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
            double maximum=net.solocraft.api.HunterMana.maximum(actor);
            if(nativeState!=null&&nativeState.isPresent()&&Double.isFinite(maximum)&&maximum>0&&Double.isFinite(nativeState.get().MP)){
                double restored=Math.min(request,Math.max(0,maximum-nativeState.get().MP));
                // Consume this earned refund even at a full pool: no delayed bank or resource loop.
                refundedMana=entitled;
                if(restored>0){nativeState.get().MP+=restored;nativeState.get().syncPlayerVariables(actor);}
            }
        }
        return actual;
    }
    void finish(){
        if(finished)return;finished=true;
        if(judgmentMotion!=null)judgmentMotion.close();
        if(funding!=null&&controller!=null)funding.exitCooldown(controller,entry.handler().exitCooldownTicks());
    }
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
