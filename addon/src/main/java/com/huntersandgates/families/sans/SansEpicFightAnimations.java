package com.huntersandgates.families.sans;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/** Original cosmetic arm clips. The server animator, commitments and native resources remain untouched. */
public final class SansEpicFightAnimations {
    private SansEpicFightAnimations(){}

    public static void register(IEventBus modBus){
        if(ModList.get().isLoaded("epicfight"))Loaded.register(modBus);
    }
    public static boolean play(LivingEntity entity,SansCastGesture gesture){
        if(entity==null||gesture==null||gesture==SansCastGesture.NONE||entity.isRemoved()||!entity.isAlive()
                ||!(entity.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!ModList.get().isLoaded("epicfight")||busy(entity))return false;
        return Loaded.play(entity,gesture);
    }
    /** Reading native state never cancels, reserves, accelerates or starts a native action. */
    public static boolean busy(LivingEntity entity){
        if(entity==null||entity.isRemoved()||!entity.isAlive())return true;
        if(entity.isUsingItem()||entity.hurtTime>0||entity.deathTime>0)return true;
        return ModList.get().isLoaded("epicfight")&&Loaded.busy(entity);
    }

    /** Internal optional binding shared with the client adapter; load only after the ModList guard. */
    public static final class Loaded {
        private static final java.util.Map<SansCastGesture,yesman.epicfight.api.animation.AnimationManager.AnimationAccessor<yesman.epicfight.api.animation.types.StaticAnimation>> CLIPS=
                new java.util.EnumMap<>(SansCastGesture.class);
        private static boolean registered;
        private Loaded(){}

        static void register(IEventBus modBus){
            if(registered)return;
            modBus.addListener(Loaded::registerAnimations);registered=true;
        }
        private static void registerAnimations(yesman.epicfight.api.animation.AnimationManager.AnimationRegistryEvent event){
            event.newBuilder("huntersgates",Loaded::build);
        }
        private static void build(yesman.epicfight.api.animation.AnimationManager.AnimationBuilder builder){
            CLIPS.clear();
            SansNativeEvade.build(builder);
            for(var gesture:SansCastGesture.values()){
                if(gesture==SansCastGesture.NONE)continue;
                CLIPS.put(gesture,builder.nextAccessor("families/sans/caster/"+gesture.name().toLowerCase(java.util.Locale.ROOT),
                        accessor->new OriginalClip(accessor,gesture)));
            }
        }
        public static yesman.epicfight.api.animation.AnimationManager.AnimationAccessor<yesman.epicfight.api.animation.types.StaticAnimation> accessor(SansCastGesture gesture){
            return CLIPS.get(gesture);
        }
        public static SansCastGesture gesture(Object accessor){
            for(var entry:CLIPS.entrySet())if(entry.getValue()==accessor)return entry.getKey();
            return SansCastGesture.NONE;
        }
        static boolean busy(LivingEntity entity){
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(entity,yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(patch==null)return false;
            if(patch instanceof yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> player&&player.isVanillaMode())return false;
            var state=patch.getEntityState();
            return patch.isStunned()||state.attacking()||state.inaction()||state.hurt()||state.knockDown()||!state.canUseSkill()
                    ||patch instanceof yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> player&&player.isHoldingAny();
        }
        static boolean play(LivingEntity entity,SansCastGesture gesture){
            var animation=accessor(gesture);if(animation==null)return false;
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(entity,yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(patch==null||!(patch.getArmature() instanceof yesman.epicfight.model.armature.HumanoidArmature)
                    ||patch instanceof yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> player&&player.isVanillaMode())return false;
            for(String joint:gesture.animatedJoints())if(!patch.getArmature().hasJoint(joint))return false;
            // On the server this emits a PLAY payload only; ServerPlayerPatch includes the caster in its recipients.
            patch.playAnimationInClientSide(animation,0.0F);return true;
        }

        private static final class OriginalClip extends yesman.epicfight.api.animation.types.StaticAnimation {
            OriginalClip(yesman.epicfight.api.animation.AnimationManager.AnimationAccessor<? extends yesman.epicfight.api.animation.types.StaticAnimation> accessor,SansCastGesture gesture){
                super(.06F,false,accessor,yesman.epicfight.gameasset.Armatures.BIPED);
                var clip=new yesman.epicfight.api.animation.AnimationClip();
                for(String joint:gesture.animatedJoints()){
                    if(!java.util.Set.of(gesture.arm().joint("Shoulder"),gesture.arm().joint("Arm"),gesture.arm().joint("Hand")).contains(joint))
                        throw new IllegalArgumentException("Caster clips may animate only the selected arm");
                    var frames=gesture.keyframes(joint).stream().map(key->{
                        var angle=key.rotation();
                        return new yesman.epicfight.api.animation.Keyframe((float)key.seconds(),
                                yesman.epicfight.api.animation.JointTransform.rotation(new org.joml.Quaternionf().rotationXYZ((float)angle.x(),(float)angle.y(),(float)angle.z())));
                    }).toArray(yesman.epicfight.api.animation.Keyframe[]::new);
                    clip.addJointTransform(joint,new yesman.epicfight.api.animation.TransformSheet(frames));
                }
                clip.setClipTime((float)gesture.seconds());clip.bakeKeyframes();this.animationClip=clip;
                addProperty(yesman.epicfight.api.client.animation.property.ClientAnimationProperties.LAYER_TYPE,yesman.epicfight.api.client.animation.Layer.LayerType.COMPOSITE_LAYER);
                addProperty(yesman.epicfight.api.client.animation.property.ClientAnimationProperties.PRIORITY,yesman.epicfight.api.client.animation.Layer.Priority.MIDDLE);
                var mask=yesman.epicfight.api.client.animation.property.JointMask.JointMaskSet.of(
                        yesman.epicfight.api.client.animation.property.JointMask.of(gesture.arm().joint("Shoulder")),
                        yesman.epicfight.api.client.animation.property.JointMask.of(gesture.arm().joint("Arm")),
                        yesman.epicfight.api.client.animation.property.JointMask.of(gesture.arm().joint("Hand")),
                        yesman.epicfight.api.client.animation.property.JointMask.of(gesture.arm().joint("Elbow")),
                        yesman.epicfight.api.client.animation.property.JointMask.of(gesture.arm().joint("Tool")));
                addProperty(yesman.epicfight.api.client.animation.property.ClientAnimationProperties.JOINT_MASK,
                        yesman.epicfight.api.client.animation.property.JointMaskEntry.builder().defaultMask(mask).create());
            }
            @Override public void loadAnimation(){/* Original in-memory keyframes; no donor clip or JSON asset. */}
            @Override public yesman.epicfight.api.animation.AnimationClip getAnimationClip(){return this.animationClip;}
        }
    }
}
