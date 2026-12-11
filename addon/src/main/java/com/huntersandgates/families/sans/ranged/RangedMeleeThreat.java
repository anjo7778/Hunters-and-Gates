package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.mixin.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.phys.*;
import net.solocraft.entity.ai.LegacyMeleeAttackGoal;

/** Read-only perceived native attack readiness. No AI/goal callbacks, attacks,
 * cooldown writes, native hit interception or future steering are performed.
 * Unsupported custom goals remain unsupported, never silently approximated. */
final class RangedMeleeThreat {
    private static final Set<String> LEGACY_GOALS=Set.of("net.solocraft.entity.DKnight1Entity$1","net.solocraft.entity.DKnight2Entity$1","net.solocraft.entity.DKnight3Entity$1","net.solocraft.entity.IgrisEntity$1");
    private static boolean audited(MeleeAttackGoal goal){
        var type=goal.getClass();
        return type==MeleeAttackGoal.class||type==ZombieAttackGoal.class||type==LegacyMeleeAttackGoal.class
                ||type.getSuperclass()==LegacyMeleeAttackGoal.class&&type.getClassLoader()==LegacyMeleeAttackGoal.class.getClassLoader()
                &&LEGACY_GOALS.contains(type.getName());
    }
    private static boolean usable(ServerPlayer owner,Mob body){
        return body.level()==owner.level()&&body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.isNoGravity()
                &&!body.noPhysics&&!body.isInvisible()&&!body.isPassenger()&&!body.isVehicle()&&body.getTarget()==owner
                &&owner.serverLevel().getEntity(body.getUUID())==body&&RangedHostility.allowed(owner,body,false);
    }
    private static boolean box(AABB b){return b!=null&&Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)
            &&b.getXsize()>0&&b.getYsize()>0&&b.getZsize()>0&&b.getXsize()<=8&&b.getYsize()<=8&&b.getZsize()<=8;}
    private static AABB volume(ServerPlayer owner,Mob body,MeleeAttackGoal goal){
        if(goal instanceof LegacyMeleeAttackGoal){
            double squared=((RangedLegacyMeleeReachAccess)goal).huntersgates$legacyReachSquared(owner);
            if(!Double.isFinite(squared)||squared<=0||squared>16)return null;
            // Native legacy reach tests feet-to-feet squared distance. Its
            // enclosing cube is conservative: it cannot certify a false safe
            // corner or extend the real enemy's damage permission.
            double radius=Math.sqrt(squared);return new AABB(body.position(),body.position()).inflate(radius);
        }
        return ((RangedMobAttackBoundsAccess)body).huntersgates$attackBounds();
    }
    static final class Observation {
        private final Mob body;private final WrappedGoal running;private final MeleeAttackGoal goal;
        private final int remaining;private final Vec3 position,velocity;private final AABB attack;
        private final boolean grounded;private final double damage;
        private Observation(Mob body,WrappedGoal running,MeleeAttackGoal goal,int remaining,AABB attack,double damage){
            this.body=body;this.running=running;this.goal=goal;this.remaining=remaining;this.attack=attack;this.damage=damage;
            position=body.position();velocity=body.getDeltaMovement();grounded=body.onGround();
        }
        boolean current(ServerPlayer owner){
            var access=(RangedMeleeGoalAccess)goal;
            return usable(owner,body)&&body.goalSelector.getAvailableGoals().size()<=32&&body.goalSelector.getAvailableGoals().contains(running)
                    &&running.isRunning()&&running.getGoal()==goal&&access.huntersgates$meleeOwner()==body&&access.huntersgates$meleeRemaining()==remaining
                    &&position.equals(body.position())&&velocity.equals(body.getDeltaMovement())&&grounded==body.onGround()
                    &&Double.compare(body.getAttributeValue(Attributes.ATTACK_DAMAGE),damage)==0&&attack.equals(volume(owner,body,goal));
        }
        RangedThreatTrajectory trajectory(){
            var drift=new Vec3(velocity.x,grounded?0:velocity.y,velocity.z);var frames=new ArrayList<RangedThreatTrajectory.Segment>();
            for(int after=Math.max(1,remaining);after<=4;after++){
                var forecast=attack.move(drift.scale(after));frames.add(RangedThreatTrajectory.Segment.volume(after,forecast));
            }
            return new RangedThreatTrajectory(body.getUUID(),frames);
        }
    }
    static Optional<Observation> capture(ServerPlayer owner,Mob body){
        if(!usable(owner,body)||body.goalSelector.getAvailableGoals().size()>32||!Double.isFinite(body.getDeltaMovement().lengthSqr())
                ||body.getDeltaMovement().lengthSqr()>4)return Optional.empty();
        double damage=body.getAttributeValue(Attributes.ATTACK_DAMAGE);if(!Double.isFinite(damage)||damage<=0)return Optional.empty();
        for(var running:body.goalSelector.getAvailableGoals()){
            if(!running.isRunning()||!(running.getGoal() instanceof MeleeAttackGoal goal)||!audited(goal))continue;
            var access=(RangedMeleeGoalAccess)goal;int remaining=access.huntersgates$meleeRemaining();
            if(access.huntersgates$meleeOwner()!=body||remaining<0||remaining>4)continue;
            var attack=volume(owner,body,goal);if(!box(attack))continue;
            var result=new Observation(body,running,goal,remaining,attack,damage);return result.current(owner)?Optional.of(result):Optional.empty();
        }
        return Optional.empty();
    }
}
