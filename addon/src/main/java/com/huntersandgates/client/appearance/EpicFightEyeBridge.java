package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.SansEyePulse;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/**
 * Optional adapter for the locked Epic Fight API. Never changes a combat pose,
 * animation, renderer selection, player model, or native layer order.
 */
public final class EpicFightEyeBridge {
    private EpicFightEyeBridge(){}

    public static void register(){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{Loaded.register();}
        catch(LinkageError unsupported){
            LogUtils.getLogger().warn("Hunters & Gates: Epic Fight eye adapter unavailable for this renderer API",unsupported);
        }
    }

    private static final class Loaded {
        private static boolean installed;
        static void register(){
            if(installed)return;
            EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(event->{
                if(event.get(EntityType.PLAYER) instanceof PPlayerRenderer renderer){
                    // Register against the vanilla eye layer class, once per
                    // rebuilt patched renderer. Do not add a second custom layer.
                    renderer.addPatchedLayerAlways(SansPlayerEyeLayer.class,new Eye());
                }
            },"huntersgates:sans_eye_layer");
            installed=true;
        }

        private static final class Eye extends PatchedLayer<AbstractClientPlayer,
                AbstractClientPlayerPatch<AbstractClientPlayer>,PlayerModel<AbstractClientPlayer>,SansPlayerEyeLayer> {
            @Override protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch,
                    AbstractClientPlayer player,SansPlayerEyeLayer originalLayer,PoseStack pose,
                    MultiBufferSource buffers,int packedLight,OpenMatrix4f[] poses,float bob,
                    float yaw,float pitch,float partialTick){
                if(originalLayer==null||!SansPlayerEyeLayer.canRender(player)
                        ||!originalLayer.getParentModel().head.visible)return;
                var mc=Minecraft.getInstance();
                if(mc.getCameraEntity()==player&&mc.options.getCameraType().isFirstPerson())return;
                var cue=ClientEyeCues.current(player);
                if(SansEyePulse.opacity(cue,partialTick)<=0||poses==null)return;
                var armature=patch.getArmature();
                if(armature==null||!armature.hasJoint("Head"))return;
                var head=armature.searchJointByName("Head");
                if(head==null||head.getId()<0||head.getId()>=poses.length||poses[head.getId()]==null)return;
                pose.pushPose();
                try{
                    // The patched renderer supplies the current animated joint
                    // matrices. Convert its head-local axes to vanilla head space.
                    MathUtils.mulStack(pose,poses[head.getId()]);
                    pose.scale(-1,-1,1);
                    SansPlayerEyeLayer.renderEyeForPlayer(player,pose,buffers,cue,partialTick,ClientVisualSettings.quality());
                }finally{pose.popPose();}
            }
        }
    }
}
