package com.huntersandgates.families.sans.client;

import com.huntersandgates.families.sans.SansCastGesture;
import com.huntersandgates.families.sans.SansEpicFightAnimations;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Native cosmetic layer ownership and actual draw evidence; never changes the render matrices. */
public final class SansEpicFightClient {
    private SansEpicFightClient(){}
    public static void install(){if(ModList.get().isLoaded("epicfight"))Loaded.install();}
    public static boolean isPatchedRendering(LivingEntity entity){
        return entity!=null&&entity.level().isClientSide&&ModList.get().isLoaded("epicfight")&&Loaded.isPatchedRendering(entity);
    }
    /** Caller owns cue generation/expiry. A foreign later animation is never stopped. */
    public static void stop(LivingEntity entity,SansCastGesture gesture){
        if(entity==null||gesture==null||gesture==SansCastGesture.NONE||!entity.level().isClientSide||!ModList.get().isLoaded("epicfight"))return;
        Loaded.stop(entity,gesture);
    }

    static void playRanged(LivingEntity entity,SansCastGesture gesture){
        if(gesture.ranged()&&isPatchedRendering(entity))Loaded.playRanged(entity,gesture);
    }
    private static final class Loaded {
        static void playRanged(LivingEntity entity,SansCastGesture gesture){
            var clip=SansEpicFightAnimations.Loaded.accessor(gesture);
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(entity,yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(clip!=null&&patch!=null&&patch.getClientAnimator()!=null)patch.getClientAnimator().playAnimation(clip,0f);
        }
        private static boolean installed;
        static void install(){
            if(installed)return;
            if(!Boolean.getBoolean("huntersgates.clientSmoke")&&!Boolean.getBoolean("huntersgates.sansRangedClient")){installed=true;return;}
            yesman.epicfight.api.client.event.EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(
                    Loaded::observe,"huntersgates:sans_caster_pose");installed=true;
        }
        static boolean isPatchedRendering(LivingEntity entity){
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(entity,yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(patch==null||!(patch.getArmature() instanceof yesman.epicfight.model.armature.HumanoidArmature)
                    ||patch instanceof yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> player&&player.isVanillaMode())return false;
            var engine=yesman.epicfight.client.events.engine.RenderEngine.getInstance();
            return !engine.shouldRenderVanillaModel()&&engine.hasRendererFor(entity);
        }
        static void stop(LivingEntity entity,SansCastGesture gesture){
            var own=SansEpicFightAnimations.Loaded.accessor(gesture);if(own==null)return;
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(entity,yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(patch==null)return;
            var animator=patch.getClientAnimator();if(animator==null)return;
            var layer=animator.getCompositeLayer(yesman.epicfight.api.client.animation.Layer.Priority.MIDDLE);
            if(layer.animationPlayer.getRealAnimation()==own)layer.off(patch);
        }
        private static void observe(yesman.epicfight.api.client.event.types.render.PrepareModelEvent event){
            var patch=event.getEntityPatch();var entity=patch.getOriginal();
            var layer=patch.getClientAnimator().getCompositeLayer(yesman.epicfight.api.client.animation.Layer.Priority.MIDDLE);
            var gesture=SansEpicFightAnimations.Loaded.gesture(layer.animationPlayer.getRealAnimation());
            if(gesture==SansCastGesture.NONE)return;
            var armature=patch.getArmature();
            if(armature==null||!armature.hasJoint("Hand_R")||!armature.hasJoint("Root")||!armature.hasJoint("Thigh_R"))return;
            var matrices=armature.getPoseMatrices();
            int hand=armature.searchJointByName("Hand_R").getId(),root=armature.searchJointByName("Root").getId(),thigh=armature.searchJointByName("Thigh_R").getId();
            if(matrices==null||hand<0||root<0||thigh<0||hand>=matrices.length||root>=matrices.length||thigh>=matrices.length
                    ||matrices[hand]==null||matrices[root]==null||matrices[thigh]==null)return;
            SansCastClient.nativeDraw(entity,gesture,copy(matrices[hand]),copy(matrices[root]),copy(matrices[thigh]));
        }
        private static float[] copy(yesman.epicfight.api.utils.math.OpenMatrix4f matrix){
            return new float[]{matrix.m00,matrix.m01,matrix.m02,matrix.m03,matrix.m10,matrix.m11,matrix.m12,matrix.m13,
                    matrix.m20,matrix.m21,matrix.m22,matrix.m23,matrix.m30,matrix.m31,matrix.m32,matrix.m33};
        }
    }
}
