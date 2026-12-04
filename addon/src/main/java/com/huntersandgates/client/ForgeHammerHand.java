package com.huntersandgates.client;

import com.huntersandgates.entity.ForgeHammerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Read-only hand attachment for one server-authorized cosmetic strike.
 * Both routes use the original renderer's current arm/joint transformation.
 * Only that layer's main-hand drawing is replaced; native inventory, combat
 * capabilities, animator, offhand, armor and the body mesh retain their owners. */
public final class ForgeHammerHand {
    private ForgeHammerHand(){}
    public static ForgeHammerEntity active(LivingEntity actor){
        if(!(actor instanceof HunterEntity)||!actor.level().isClientSide||!actor.isAlive()||actor.isRemoved()
                ||actor.isInvisible()||actor.isBaby()||actor.isPassenger()||actor.isUsingItem()||actor.hurtTime>0)return null;
        for(var hammer:actor.level().getEntitiesOfClass(ForgeHammerEntity.class,actor.getBoundingBox().inflate(4)))
            if(!hammer.isRemoved()&&hammer.actor()==actor&&hammer.age()<ForgeHammerEntity.LIFETIME)return hammer;
        return null;
    }
    public static boolean nativeHand(HumanoidModel<?> model,LivingEntity actor){
        var arm=actor.getMainArm()==HumanoidArm.RIGHT?model.rightArm:model.leftArm;
        return arm.visible&&!arm.skipDraw&&active(actor)!=null;
    }
    public static void renderNative(HumanoidModel<?> model,LivingEntity actor,PoseStack pose,MultiBufferSource buffers,
                                    int light,float partial){
        if(!nativeHand(model,actor))return;
        var hammer=active(actor);if(hammer==null)return;
        var arm=actor.getMainArm();
        pose.pushPose();
        model.translateToHand(arm,pose);
        // Same palm center as vanilla ItemInHandLayer's rotations/translation,
        // expressed directly in the current already-animated arm coordinates.
        pose.translate(arm==HumanoidArm.RIGHT?-1f/16f:1f/16f,.625f,-.125f);
        ForgeHammerRenderer.renderHeld(hammer,pose,buffers,light,partial,"native_humanoid",
                arm==HumanoidArm.RIGHT?"right_arm":"left_arm",0);
        pose.popPose();
    }
    private static Joint tool(LivingEntityPatch<?> patch,OpenMatrix4f[] poses){
        if(patch==null||poses==null||!(patch.getArmature() instanceof ToolHolderArmature holder))return null;
        var joint=patch.getOriginal().getMainArm()==HumanoidArm.RIGHT?holder.rightToolJoint():holder.leftToolJoint();
        return joint!=null&&joint.getId()>=0&&joint.getId()<poses.length&&poses[joint.getId()]!=null?joint:null;
    }
    public static boolean epicHand(LivingEntityPatch<?> patch,OpenMatrix4f[] poses){
        return tool(patch,poses)!=null&&active(patch.getOriginal())!=null;
    }
    public static void renderEpic(LivingEntityPatch<?> patch,OpenMatrix4f[] poses,PoseStack pose,MultiBufferSource buffers,
                                  int light,float partial){
        var joint=tool(patch,poses);if(joint==null)return;
        var hammer=active(patch.getOriginal());if(hammer==null)return;
        pose.pushPose();
        // RenderItemBase in the pinned Epic Fight runtime attaches held tools
        // to this exact posed ToolHolderArmature joint with a 0.13 m palm offset.
        MathUtils.mulStack(pose,new OpenMatrix4f(poses[joint.getId()]));
        pose.translate(0,0,-.13f);
        pose.scale(1,-1,1);
        ForgeHammerRenderer.renderHeld(hammer,pose,buffers,light,partial,"epic_fight_tool_joint",joint.getName(),.13f);
        pose.popPose();
    }
}
