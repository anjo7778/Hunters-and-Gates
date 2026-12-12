package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.mixin.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.phys.*;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.MoveCoordFunctions;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.collider.*;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.model.armature.HumanoidArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.mob.ZombiePatch;

/** The three original Epic Fight zombie swings only. Native animation time,
 * phases and privately copied native colliders supply the bounded forecast.
 * No AI, animation tick, collider selection, attack, damage or immunity call.
 * Custom/linked animations, riders and unknown patches remain unsupported. */
final class RangedAnimatedMeleeThreat {
    record Result(boolean workDenied,Optional<Observation> observation){}
    private static boolean usable(ServerPlayer owner,Mob body){
        return (body.getClass()==Zombie.class||body.getClass()==Husk.class)&&body.level()==owner.level()
                &&body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.isNoGravity()&&!body.noPhysics
                &&!body.isInvisible()&&!body.isPassenger()&&!body.isVehicle()&&!body.isLeftHanded()&&body.getTarget()==owner
                &&owner.serverLevel().getEntity(body.getUUID())==body&&RangedHostility.allowed(owner,body,false);
    }
    private static boolean audited(AttackAnimation animation){
        return animation.getClass()==AttackAnimation.class&&(animation==Animations.ZOMBIE_ATTACK1.get()
                ||animation==Animations.ZOMBIE_ATTACK2.get()||animation==Animations.ZOMBIE_ATTACK3.get());
    }
    /** Original combo correction only rotates the newly sampled local chest
     * pose for an exact ZombiePatch; arbitrary modifier callbacks are denied. */
    private static boolean auditedPose(AttackAnimation animation){
        var modifier=animation.getProperty(AnimationProperty.StaticAnimationProperty.POSE_MODIFIER).orElse(null);
        return modifier==null||modifier==Animations.ReusableSources.COMBO_ATTACK_DIRECTION_MODIFIER;
    }
    /** Only the original bounded distance tracker is covered. Never execute a
     * movement callback or write the live ACTION_ANIMATION_COORD to predict it. */
    private static boolean auditedMotion(AttackAnimation animation,ZombiePatch<?> patch){
        return animation.getProperty(AnimationProperty.ActionAnimationProperty.COORD_SET_BEGIN).orElse(null)==MoveCoordFunctions.TRACE_TARGET_DISTANCE
                &&animation.getProperty(AnimationProperty.ActionAnimationProperty.COORD_SET_TICK).orElse(null)==MoveCoordFunctions.TRACE_TARGET_DISTANCE
                &&animation.getProperty(AnimationProperty.ActionAnimationProperty.COORD_GET).orElse(null)==MoveCoordFunctions.MODEL_COORD
                &&animation.getProperty(AnimationProperty.ActionAnimationProperty.DEST_LOCATION_PROVIDER).orElse(null)==MoveCoordFunctions.ATTACK_TARGET_LOCATION
                &&animation.getProperty(AnimationProperty.ActionAnimationProperty.ENTITY_YROT_PROVIDER).orElse(null)==MoveCoordFunctions.MOB_ATTACK_TARGET_LOOK
                &&!animation.getProperty(AnimationProperty.ActionAnimationProperty.AFFECT_SPEED).orElse(false)
                &&!animation.getProperty(AnimationProperty.ActionAnimationProperty.MOVE_VERTICAL).orElse(false)
                &&animation.getProperty(AnimationProperty.ActionAnimationProperty.COORD).isEmpty()
                &&validInitialDirection(patch.getAnimator().getVariables().getOrDefault(ActionAnimation.INITIAL_LOOK_VEC_DOT,animation.getAccessor()));
    }
    private static boolean validInitialDirection(Float value){return value!=null&&Float.isFinite(value)&&value>=0&&value<=1;}
    private static List<RangedMeleeMotionEnvelope.RootFrame> rootFrames(AttackAnimation animation){
        var raw=animation.getCoord().getKeyframes();if(raw.length<2||raw.length>32)return List.of();
        var result=new ArrayList<RangedMeleeMotionEnvelope.RootFrame>(raw.length);
        try{for(var frame:raw){if(frame==null||frame.transform()==null)return List.of();
            result.add(new RangedMeleeMotionEnvelope.RootFrame(frame.time(),frame.transform().translation().toDoubleVector()));}
            RangedMeleeMotionEnvelope.rootPath(result,0,0);
        }catch(IllegalArgumentException invalid){return List.of();}
        // The original tracker divides by the final raw root length.
        return result.getLast().position().lengthSqr()>1e-12?List.copyOf(result):List.of();
    }
    /** Gershgorin bound on the native root matrix's largest singular value;
     * ordinary rotations remain 1, while an unknown scale cannot disappear. */
    private static double rootStretch(OpenMatrix4f root){
        var columns=new Vec3[]{new Vec3(root.m00,root.m01,root.m02),new Vec3(root.m10,root.m11,root.m12),new Vec3(root.m20,root.m21,root.m22)};
        double squared=0;
        for(var a:columns){double row=0;for(var b:columns)row+=Math.abs(a.dot(b));squared=Math.max(squared,row);}
        return Math.sqrt(squared);
    }
    private static boolean finite(AABB b){return b!=null&&Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)
            &&b.getXsize()>0&&b.getYsize()>0&&b.getZsize()>0&&b.getXsize()<=8&&b.getYsize()<=8&&b.getZsize()<=8;}
    static final class Observation {
        final Mob body;final ZombiePatch<?> patch;final AnimationPlayer player;final AttackAnimation animation;
        final float elapsed,previous,yaw,pitch,bodyYaw,headYaw,speed;final double damage;final Vec3 position,velocity;final AABB bodyBounds;final boolean grounded;
        final List<AttackAnimation.Phase> phases;final List<List<AttackAnimation.JointColliderPair>> pairs;
        final AnimationProperty.PoseModifier modifier;
        final List<RangedMeleeMotionEnvelope.RootFrame> roots;final List<Float> rootMatrix;
        final List<RangedThreatTrajectory.Segment> frames;
        final RangedAnimatedRootMotion rootMotion;
        Observation(Mob b,ZombiePatch<?> p,AnimationPlayer a,AttackAnimation animation,float speed,List<RangedThreatTrajectory.Segment> frames,RangedAnimatedRootMotion rootMotion){
            this.rootMotion=rootMotion;body=b;patch=p;player=a;this.animation=animation;this.speed=speed;elapsed=a.getElapsedTime();previous=a.getPrevElapsedTime();
            position=b.position();velocity=b.getDeltaMovement();yaw=b.getYRot();pitch=b.getXRot();bodyYaw=b.yBodyRot;headYaw=b.yHeadRot;damage=b.getAttributeValue(Attributes.ATTACK_DAMAGE);bodyBounds=b.getBoundingBox();grounded=b.onGround();this.frames=List.copyOf(frames);
            phases=List.of(animation.phases.clone());pairs=phases.stream().map(phase->List.of(phase.getColliders().clone())).toList();
            modifier=animation.getProperty(AnimationProperty.StaticAnimationProperty.POSE_MODIFIER).orElse(null);
            roots=rootFrames(animation);rootMatrix=List.copyOf(p.getArmature().rootJoint.getLocalTransform().toList());
        }
        boolean current(ServerPlayer owner){
            return usable(owner,body)&&EpicFightCapabilities.getEntityPatch(body,ZombiePatch.class)==patch&&patch.getTarget()==owner
                    &&patch.getServerAnimator().getPlayerFor(null)==player&&player.getAnimation().get()==animation
                    &&player.getElapsedTime()==elapsed&&player.getPrevElapsedTime()==previous
                    &&animation.getPlaySpeed(patch,animation)==speed&&position.equals(body.position())&&velocity.equals(body.getDeltaMovement())
                    &&yaw==body.getYRot()&&pitch==body.getXRot()&&bodyYaw==body.yBodyRot&&headYaw==body.yHeadRot&&bodyBounds.equals(body.getBoundingBox())&&grounded==body.onGround()
                    &&Double.compare(damage,body.getAttributeValue(Attributes.ATTACK_DAMAGE))==0
                    &&phases.equals(Arrays.asList(animation.phases))&&samePairs()
                    &&rootMotion.current(owner,body,patch,animation,elapsed,speed)
                    &&auditedMotion(animation,patch)&&roots.equals(rootFrames(animation))
                    &&rootMatrix.equals(patch.getArmature().rootJoint.getLocalTransform().toList())
                    &&auditedPose(animation)&&animation.getProperty(AnimationProperty.StaticAnimationProperty.POSE_MODIFIER).orElse(null)==modifier;
        }
        private boolean samePairs(){for(int i=0;i<phases.size();i++)if(!pairs.get(i).equals(Arrays.asList(phases.get(i).getColliders())))return false;return true;}
        RangedThreatTrajectory trajectory(){return new RangedThreatTrajectory(body.getUUID(),frames);}
    }
    static Result capture(ServerPlayer owner,Mob body){
        var none=new Result(false,Optional.empty());if(!usable(owner,body))return none;
        double damage=body.getAttributeValue(Attributes.ATTACK_DAMAGE);if(!Double.isFinite(damage)||damage<=0)return none;
        var patch=EpicFightCapabilities.getEntityPatch(body,ZombiePatch.class);
        if(patch==null||patch.getClass()!=ZombiePatch.class||patch.getOriginal()!=body||patch.getTarget()!=owner
                ||!(patch.getArmature() instanceof HumanoidArmature armature))return none;
        var player=patch.getServerAnimator().getPlayerFor(null);
        if(player==null||!(player.getAnimation().get() instanceof AttackAnimation animation)||!audited(animation)
                ||animation.phases.length<1||animation.phases.length>8
                ||!auditedPose(animation)||!auditedMotion(animation,patch))return none;
        float elapsed=player.getElapsedTime(),previous=player.getPrevElapsedTime(),speed=animation.getPlaySpeed(patch,animation);
        if(!Float.isFinite(elapsed)||!Float.isFinite(previous)||!Float.isFinite(speed)||elapsed<0||previous>elapsed||speed<=0||speed>4
                ||!Double.isFinite(body.getDeltaMovement().lengthSqr())||body.getDeltaMovement().lengthSqr()>4)return none;
        for(var phase:animation.phases)if(phase==null||phase.getClass()!=AttackAnimation.Phase.class||phase.getColliders()==null||phase.getColliders().length<1||phase.getColliders().length>4)return none;
        var roots=rootFrames(animation);double stretch=rootStretch(patch.getArmature().rootJoint.getLocalTransform());
        if(roots.isEmpty()||!Double.isFinite(stretch)||stretch<=0||stretch>4)return none;
        if(!RangedWorldWorkBudget.tryUse(owner,body.getBoundingBox().inflate(4),32+roots.size()*4))return new Result(true,Optional.empty());
        if(Arrays.stream(animation.phases).noneMatch(phase->Float.isFinite(phase.preDelay)&&Float.isFinite(phase.contact)
                &&phase.preDelay<=elapsed+.2f*speed&&phase.contact>=elapsed))return none;
        double contact=Arrays.stream(animation.phases).mapToDouble(phase->phase.contact).max().orElseThrow();
        int horizon=Math.max(1,(int)Math.ceil((contact-elapsed)/(.05*speed)));if(horizon>8)return none;
        var rootResult=RangedAnimatedRootMotion.capture(owner,body,patch,animation,elapsed,speed,horizon);
        if(rootResult.workDenied())return new Result(true,Optional.empty());var rootMotion=rootResult.motion().orElse(null);if(rootMotion==null)return none;
        var frames=new ArrayList<RangedThreatTrajectory.Segment>();var drift=body.getDeltaMovement().multiply(1,body.onGround()?0:1,1);
        for(int after=1;after<=horizon;after++){
            float from=elapsed+(after-1)*.05f*speed,to=elapsed+after*.05f*speed;AABB envelope=null;
            double rootDistance;
            try{rootDistance=RangedMeleeMotionEnvelope.rootPath(roots,elapsed,to)*stretch;}
            catch(IllegalArgumentException unsupported){return none;}
            for(var phase:animation.phases){
                if(phase==null||phase.noStateBind||!Float.isFinite(phase.preDelay)||!Float.isFinite(phase.contact)
                        ||phase.preDelay<0||phase.contact<phase.preDelay)return none;
                if(to<phase.preDelay||from>phase.contact)continue;
                var pairs=phase.getColliders();if(pairs==null||pairs.length<1||pairs.length>4)return none;
                for(var pair:pairs){
                    if(pair==null||pair.getFirst()==null||pair.getFirst()==patch.getArmature().rootJoint)return none;
                    Collider original=pair.getSecond();if(original==null)original=patch.getColliderMatching(phase.effectiveHand(patch));
                    List<? extends Collider> samples;
                    if(original!=null&&original.getClass()==OBBCollider.class)samples=List.of(original);
                    else if(original!=null&&original.getClass()==MultiOBBCollider.class)samples=((RangedEpicMultiColliderAccess)original).huntersgates$originalColliders();
                    else return none;
                    if(samples.isEmpty()||samples.size()>16)return none;
                    int extra=animation.getProperty(AnimationProperty.AttackAnimationProperty.EXTRA_COLLIDERS).orElse(0);
                    if(extra<0||extra>16)return none;
                    int sweep=Math.max(samples.size(),Math.round((samples.size()+extra)*speed));
                    if(sweep<1||sweep>32)return none;
                    if(!RangedWorldWorkBudget.tryUse(owner,body.getBoundingBox().inflate(4),32+(sweep+1)*24))return new Result(true,Optional.empty());
                    // Include both ends and every configured native sweep sample.
                    for(int sample=0;sample<=sweep;sample++){
                        int index=sweep==1?0:Math.min(samples.size()-1,(int)(Math.min(sample,sweep-1)*(samples.size()-1.0)/(sweep-1)));
                        var shape=samples.get(index);
                        if(shape==null||shape.getClass()!=OBBCollider.class)return none;
                        var copy=((OBBCollider)shape).deepCopy();if(copy==null||copy==shape)return none;
                        float fraction=sweep==1?sample:Math.min(sample,sweep-1)/(float)(sweep-1);
                        float time=Math.max(phase.preDelay,Math.min(phase.contact,from+(to-from)*fraction));
                        var pose=animation.getPoseByTime(patch,time,1);
                        var matrix=patch.getArmature().getBoundTransformFor(pose,pair.getFirst());
                        var origin=body.position();
                        matrix.mulFront(OpenMatrix4f.createTranslation((float)-origin.x,(float)origin.y,(float)-origin.z).mulBack(patch.getModelMatrix(1)));
                        copy.transform(matrix);var bounds=((RangedEpicColliderBoundsAccess)copy).huntersgates$copiedBounds();
                        if(!finite(bounds))return none;
                        try{bounds=RangedMeleeMotionEnvelope.cover(bounds,origin,drift,rootDistance,after);}
                        catch(IllegalArgumentException unsupported){return none;}
                        var center=((RangedEpicColliderBoundsAccess)copy).huntersgates$copiedWorldCenter();
                        var vertices=((RangedEpicObbVerticesAccess)copy).huntersgates$copiedVertices();
                        if(center==null||vertices==null||vertices.length!=4)return none;
                        var corners=new ArrayList<Vec3>(8);
                        for(var vertex:vertices){if(vertex==null)return none;for(int sign:new int[]{-1,1}){
                            var nativePoint=center.add(vertex.scale(sign));corners.add(new Vec3(-nativePoint.x,nativePoint.y,-nativePoint.z));
                        }}
                        var chest=armature.getBoundTransformFor(pose,armature.chest);
                        chest.mulFront(OpenMatrix4f.createTranslation((float)-origin.x,(float)origin.y,(float)-origin.z).mulBack(patch.getModelMatrix(1)));
                        var nativePivot=OpenMatrix4f.transform(chest,Vec3.ZERO);
                        var pivot=new Vec3(-nativePivot.x,nativePivot.y,-nativePivot.z).add(0,drift.y*after,0);
                        for(int corner=0;corner<corners.size();corner++)corners.set(corner,corners.get(corner).add(0,drift.y*after,0));
                        // Retain the Alpha 2 path bound between native sheet samples as well.
                        AABB rotating;
                        try{rotating=RangedThreatTrajectory.Segment.rotatingVolume(after,corners,pivot,origin,drift.horizontalDistance()*after+rootMotion.reach(after)).nativeVolume().orElseThrow();}
                        catch(IllegalArgumentException unsupported){return none;}
                        bounds=bounds.minmax(rotating);if(!finite(bounds))return none;
                        envelope=envelope==null?bounds:envelope.minmax(bounds);
                    }
                }
            }
            if(envelope!=null){if(!finite(envelope))return none;frames.add(RangedThreatTrajectory.Segment.volume(after,envelope));}
        }
        if(frames.isEmpty())return none;var observed=new Observation(body,patch,player,animation,speed,frames,rootMotion);
        return observed.current(owner)?new Result(false,Optional.of(observed)):none;
    }
}
