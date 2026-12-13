package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.phys.*;

/** Perceived launched native arrows, audited native melee readiness and real paid Gaster preparation. No hurt hook, health or
 * resource write, movement, source, cooldown or immunity is created. Other
 * custom native windups/bone preparation still need their actual adapters;
 * this explicitly does not claim complete coverage of all incoming attacks. */
public final class RangedThreatObservation {
    public enum Denial { NONE,CONTEXT,CROWD,WORK_BUDGET,UNKNOWN_PROJECTILE,TOO_MANY,STALE }
    public record Result(Denial denial,Optional<Snapshot> snapshot){}
    private interface Source {boolean current(ServerPlayer observer);}
    private record OriginalMelee(RangedMeleeThreat.Observation observation,Mob body,boolean silent) implements Source {public boolean current(ServerPlayer owner){return body.isSilent()==silent&&observation.current(owner);}}
    private record OriginalAnimatedMelee(RangedAnimatedMeleeThreat.Observation observation,Mob body,boolean silent) implements Source {public boolean current(ServerPlayer owner){return body.isSilent()==silent&&observation.current(owner);}}
    private static List<RangedGasterController.ObservedCharge> charges(com.huntersandgates.platform.extensions.LeasedFamilyController body,ServerPlayer owner){
        if(body instanceof RangedGasterController gaster)return gaster.observedCharges(owner);
        if(body instanceof RangedGateController gate)return gate.observedCharges(owner);
        return List.of();
    }
    private record OriginalBeam(com.huntersandgates.platform.extensions.LeasedFamilyController body,int age) implements Source {
        public boolean current(ServerPlayer observer){return body.level()==observer.level()&&!body.isRemoved()&&body.fundedActive()&&body.leaseValid()
                &&body.controllerAge()==age&&observer.serverLevel().getEntity(body.getUUID())==body&&!charges(body,observer).isEmpty();}
    }
    private record Original(AbstractArrow body,Entity shooter,Vec3 position,Vec3 velocity,AABB bounds,boolean noGravity,boolean projectileSilent,boolean sourceSilent) implements Source {
        public boolean current(ServerPlayer observer){return body.level()==observer.level()&&RangedNativeArrowFlight.airborne(body)
                &&observer.serverLevel().getEntity(body.getUUID())==body&&body.getOwner()==shooter&&position.equals(body.position())&&velocity.equals(body.getDeltaMovement())
                &&bounds.equals(body.getBoundingBox())&&body.isNoGravity()==noGravity&&body.isSilent()==projectileSilent&&(shooter!=null&&shooter.isSilent())==sourceSilent
                &&!body.noPhysics&&!body.isInvisible()&&!body.isInWaterOrBubble()&&dangerousSource(observer,shooter);}
    }
    public static final class Snapshot {
        private final ServerPlayer owner;private final ServerLevel world;private final UUID session;
        private final int tick;private final Vec3 position,look;private final AABB body;
        private final RangedPlayerSessions.Ready readiness;
        private final List<Source> original;private final List<RangedThreatTrajectory> threats;
        private final RangedCombatRuntime runtime;private final Vec3 velocity,translation;
        private final boolean grounded,awakenedEye;private final double gravity,perception;private final int excludedArrows,excludedMelee;
        private final RangedEyeController originalEye;
        private Snapshot(ServerPlayer owner,RangedPlayerSessions.Ready ready,List<Source> original,List<RangedThreatTrajectory> threats,RangedCombatRuntime runtime,Vec3 translation,int excludedArrows,int excludedMelee,double perception,boolean awakenedEye){
            this.owner=owner;world=owner.serverLevel();session=PowerCombat.castSession(owner);tick=owner.server.getTickCount();position=owner.position();look=owner.getLookAngle();body=owner.getBoundingBox();
            readiness=ready;this.original=List.copyOf(original);this.threats=List.copyOf(threats);this.excludedArrows=excludedArrows;this.excludedMelee=excludedMelee;
            this.runtime=runtime;this.translation=translation;velocity=owner.getDeltaMovement();grounded=owner.onGround();gravity=owner.getGravity();this.perception=perception;
            this.awakenedEye=awakenedEye;
            originalEye=awakenedEye?runtime.awakenedEye():null;
        }
        public List<RangedThreatTrajectory> trajectories(){return threats;}
        public int analyticallyExcludedArrows(){return excludedArrows;}
        public int analyticallyExcludedMelee(){return excludedMelee;}
        Map<UUID,List<Double>> nativeRootTravel(){
            var result=new LinkedHashMap<UUID,List<Double>>();
            for(var source:original)if(source instanceof OriginalAnimatedMelee animated)
                result.put(animated.observation().body.getUUID(),animated.observation().rootMotion.observedReach());
            return Map.copyOf(result);
        }
        boolean terrainCurrent(ServerPlayer player){
            if(player!=owner||player.level()!=world||tick!=player.server.getTickCount())return false;
            for(var source:original)if(source instanceof OriginalAnimatedMelee animated&&!animated.observation().rootMotion.terrainCurrent(player))return false;
            return true;
        }
        public List<UUID> stationaryThreatSources(){return threats.stream().filter(t->t.threatensStationary(body)).map(RangedThreatTrajectory::originalSource).distinct().toList();}
        public Vec3 observedTranslation(){return translation;}
        public Vec3 nativeVelocity(){return velocity;}
        boolean grounded(){return grounded;}double gravity(){return gravity;}
        public boolean currentlyThreatened(){return threats.stream().anyMatch(t->t.threatensStationary(body));}
        public boolean current(ServerPlayer player){return owner==player&&world==player.level()&&tick==player.server.getTickCount()&&readiness.current(player)
                &&PowerCombat.isCurrentSession(player,session)&&position.equals(player.position())&&look.equals(player.getLookAngle())&&body.equals(player.getBoundingBox())
                &&runtime.live()&&Double.compare(perception,NativeHunterAccess.perception(player))==0&&grounded==player.onGround()&&Double.compare(gravity,player.getGravity())==0
                &&awakenedEye==RangedCombatRuntime.supportsPaidAwakenedEye(player)
                &&(!awakenedEye||originalEye!=null&&runtime.awakenedEye()==originalEye)
                &&velocity.equals(player.getDeltaMovement())&&runtime.observedTranslation().filter(translation::equals).isPresent()
                &&original.stream().allMatch(p->p.current(player));}
    }
    private RangedThreatObservation(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    private static boolean dangerousSource(ServerPlayer observer,Entity shooter){
        if(shooter==observer)return false;
        // An observed dispenser/orphaned projectile can still physically hurt
        // the player. Defense does not attack or enroll its source as a hunter.
        if(!(shooter instanceof LivingEntity living))return true;
        if(PowerTargets.ally(observer,living))return false;
        if(!living.isAlive()||living.isRemoved())return true;
        if(living instanceof ServerPlayer)return NativeHunterAccess.isValidTarget(observer,living);
        return RangedHostility.allowed(observer,living,false);
    }
    public static Result capture(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread()||!owner.isAlive()||owner.isRemoved()||owner.isSpectator()||owner.getAbilities().instabuild
                ||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner)return deny(Denial.CONTEXT);
        var ready=RangedPlayerSessions.ready(owner).orElse(null);if(ready==null||!ready.current(owner))return deny(Denial.CONTEXT);
        var runtime=RangedCombatRuntime.current(owner).orElse(null);var translation=runtime==null?null:runtime.observedTranslation().orElse(null);
        if(translation==null)return deny(Denial.CONTEXT);
        double perception=NativeHunterAccess.perception(owner);if(!Double.isFinite(perception)||perception<0)return deny(Denial.CONTEXT);
        boolean awakenedEye=RangedCombatRuntime.supportsPaidAwakenedEye(owner);
        double reach=Math.min(48,8+Math.sqrt(perception));var bounds=owner.getBoundingBox().inflate(reach);
        var query=RangedNativeEntities.query(owner,bounds,128);if(query.denial()!=RangedNativeEntities.Denial.NONE)return deny(Denial.WORK_BUDGET);
        if(!query.complete())return deny(Denial.CROWD);
        var originals=new ArrayList<Source>();var threats=new ArrayList<RangedThreatTrajectory>();
        double escapeReach=Math.min(8,JudgmentDevelopment.current(owner).quickShortcutRange);
        var possibleBodies=owner.onGround()||RangedAirborneEvasion.metadata(owner,owner.getGravity())
                ?RangedThreatReachability.possibleBodies(owner.getBoundingBox(),owner.getDeltaMovement(),translation,owner.onGround(),owner.getGravity(),escapeReach):List.<AABB>of();
        int excludedArrows=0,excludedMelee=0;
        var ordered=query.entities().stream().filter(e->e instanceof Projectile).sorted(Comparator.comparingDouble(owner::distanceToSqr)).toList();
        for(var entity:ordered){
            var projectile=(Projectile)entity;var shooter=projectile.getOwner();var motion=projectile.getDeltaMovement();
            if(projectile.isRemoved()||projectile.isInvisible()||projectile.noPhysics||!dangerousSource(owner,shooter))continue;
            if(projectile instanceof AbstractArrow arrow&&!RangedNativeArrowFlight.airborne(arrow))continue;
            if(!Double.isFinite(motion.lengthSqr()))return deny(Denial.STALE);
            if(motion.lengthSqr()<1e-6)continue;
            var toward=projectile.position().subtract(owner.getEyePosition());
            boolean sourceSilent=shooter!=null&&shooter.isSilent();
            // The same finite passive close warning used for real melee also
            // covers supported visible airborne arrows. Quiet source/arrow
            // counters the rear channel. LOS, native physics/hostility, exact
            // snapshots and every existing work/reaction/payment gate remain.
            boolean perceived=projectile instanceof AbstractArrow
                    ?RangedEyePerception.awakenedWarning(toward,owner.getLookAngle(),perception,reach,projectile.isSilent()||sourceSilent,awakenedEye)
                    :toward.lengthSqr()<=reach*reach&&(toward.lengthSqr()<=1e-6||toward.normalize().dot(owner.getLookAngle())>=.25);
            if(!perceived)continue;
            // Only an already supported ordinary dry arrow can use this
            // analytic rejection. Preserve its exact original body/motion as
            // a current-snapshot dependency even though it cannot intersect
            // ANY current legal escape, including drift and airborne gravity.
            // Unknown/custom/in-water contexts retain all original vetoes.
            if(projectile instanceof AbstractArrow safeArrow&&motion.lengthSqr()<=256&&!projectile.isInWaterOrBubble()){
                if(!RangedWorldWorkBudget.tryUse(owner,bounds,24))return deny(Denial.WORK_BUDGET);
                if(!RangedThreatReachability.couldReach(possibleBodies,projectile.position(),motion,projectile.getBbWidth(),projectile.isNoGravity())){
                    originals.add(new Original(safeArrow,shooter,projectile.position(),motion,projectile.getBoundingBox(),projectile.isNoGravity(),projectile.isSilent(),sourceSilent));excludedArrows++;continue;
                }
            }
            var visible=RangedLoadedBeamTrace.clip(owner,owner.getEyePosition(),projectile.getBoundingBox().getCenter(),.02);
            if(visible.trace().isEmpty())return deny(Denial.WORK_BUDGET);if(visible.trace().orElseThrow().obstructed())continue;
            if(motion.lengthSqr()>256||!(projectile instanceof AbstractArrow arrow)||projectile.isInWaterOrBubble())return deny(Denial.UNKNOWN_PROJECTILE);
            if(threats.size()>=32)return deny(Denial.TOO_MANY);
            var segments=new ArrayList<RangedThreatTrajectory.Segment>();var from=projectile.position();var velocity=motion;
            for(int i=1;i<=4;i++){
                var to=from.add(velocity);
                var ray=RangedLoadedBeamTrace.clip(owner,from,to,Math.min(4,Math.max(1,projectile.getBbWidth())+i*.15));
                if(ray.trace().isEmpty())return deny(Denial.WORK_BUDGET);
                var clipped=ray.trace().orElseThrow();segments.add(new RangedThreatTrajectory.Segment(i,from,clipped.end(),clipped.width()));
                if(clipped.obstructed())break;
                from=to;velocity=velocity.scale(.99).add(0,projectile.isNoGravity()?0:-.05,0);
            }
            originals.add(new Original(arrow,shooter,projectile.position(),motion,projectile.getBoundingBox(),projectile.isNoGravity(),projectile.isSilent(),sourceSilent));threats.add(new RangedThreatTrajectory(projectile.getUUID(),segments));
        }
        for(var entity:query.entities())if(entity instanceof com.huntersandgates.platform.extensions.LeasedFamilyController source
                &&(source instanceof RangedGasterController||source instanceof RangedGateController)){
            boolean observed=false;
            for(var charge:charges(source,owner)){
                var toward=charge.origin().subtract(owner.getEyePosition());
                if(awakenedEye){if(!RangedEyePerception.awakenedWarning(toward,owner.getLookAngle(),perception,reach,source.isSilent(),true))continue;}
                else if(toward.lengthSqr()>reach*reach||toward.lengthSqr()>1e-6&&toward.normalize().dot(owner.getLookAngle())<.25)continue;
                var sight=RangedLoadedBeamTrace.clip(owner,owner.getEyePosition(),charge.origin(),.02);
                if(sight.trace().isEmpty())return deny(Denial.WORK_BUDGET);if(sight.trace().orElseThrow().obstructed())continue;
                if(threats.size()>=32)return deny(Denial.TOO_MANY);
                var ray=RangedLoadedBeamTrace.clip(owner,charge.origin(),charge.end(),charge.width());if(ray.trace().isEmpty())return deny(Denial.WORK_BUDGET);
                var clip=ray.trace().orElseThrow();
                var steps=charge.rod()==null
                        ?List.of(new RangedThreatTrajectory.Segment(charge.afterTicks(),clip.start(),clip.end(),clip.width()))
                        :JudgmentGateWave.forecast(charge.rod(),charge.paidAge(),clip.end());
                if(steps.isEmpty())continue;
                threats.add(new RangedThreatTrajectory(source.getUUID(),steps));observed=true;
            }
            if(observed)originals.add(new OriginalBeam(source,source.controllerAge()));
        }
        for(var entity:query.entities())if(entity instanceof Mob mob&&mob.getTarget()==owner&&dangerousSource(owner,mob)){
            var toward=mob.getEyePosition().subtract(owner.getEyePosition());
            boolean silent=mob.isSilent();
            // Passive close warning augments only real melee preparation.
            // Existing native hostility, invisibility, goal/clock, LOS,
            // resistance, joint forecasts, route, payment and recovery all
            // remain mandatory. No awakened Eye state is implied.
            if(!RangedEyePerception.awakenedWarning(toward,owner.getLookAngle(),perception,reach,silent,awakenedEye))continue;
            if(!RangedWorldWorkBudget.tryUse(owner,mob.getBoundingBox(),32))return deny(Denial.WORK_BUDGET);
            var melee=RangedMeleeThreat.capture(owner,mob).orElse(null);
            var animated=melee==null&&net.neoforged.fml.ModList.get().isLoaded("epicfight")?RangedAnimatedMeleeThreat.capture(owner,mob):null;
            if(animated!=null&&animated.workDenied())return deny(Denial.WORK_BUDGET);
            if(melee==null&&(animated==null||animated.observation().isEmpty()))continue;
            if(melee!=null){
                if(!RangedWorldWorkBudget.tryUse(owner,mob.getBoundingBox(),8))return deny(Denial.WORK_BUDGET);
                if(!RangedThreatReachability.couldReachMelee(possibleBodies,melee.trajectory())){
                    // The original running goal, clock, reach, body, velocity,
                    // grounding and hostility remain snapshot dependencies.
                    // No visibility or safety is inferred for another attack.
                    originals.add(new OriginalMelee(melee,mob,silent));excludedMelee++;continue;
                }
            }
            var sight=RangedLoadedBeamTrace.clip(owner,owner.getEyePosition(),mob.getEyePosition(),.02);
            if(sight.trace().isEmpty())return deny(Denial.WORK_BUDGET);if(sight.trace().orElseThrow().obstructed())continue;
            if(threats.size()>=32)return deny(Denial.TOO_MANY);
            if(melee!=null){originals.add(new OriginalMelee(melee,mob,silent));threats.add(melee.trajectory());}
            else{var original=animated.observation().orElseThrow();originals.add(new OriginalAnimatedMelee(original,mob,silent));threats.add(original.trajectory());}
        }
        var snapshot=new Snapshot(owner,ready,originals,threats,runtime,translation,excludedArrows,excludedMelee,perception,awakenedEye);return snapshot.current(owner)?new Result(Denial.NONE,Optional.of(snapshot)):deny(Denial.STALE);
    }
}
