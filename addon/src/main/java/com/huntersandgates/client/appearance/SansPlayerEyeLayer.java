package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.appearance.EyeAnchor;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Ordinary player head-model layer. No skin pixel changes, player skeleton replacement or light blocks. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansPlayerEyeLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private static final Vec3 RIGHT=new Vec3(1,0,0), UP=new Vec3(0,-1,0);

    private SansPlayerEyeLayer(PlayerRenderer renderer){super(renderer);}

    @SubscribeEvent public static void register(EntityRenderersEvent.AddLayers event){
        for(var skin:event.getSkins()){
            if(event.getSkin(skin) instanceof PlayerRenderer renderer)
                renderer.addLayer(new SansPlayerEyeLayer(renderer));
        }
    }

    /** Shared visibility policy for vanilla and alternate head renderers. */
    public static boolean canRender(AbstractClientPlayer player){
        return player!=null&&!player.isSpectator()&&!player.isInvisible()&&!player.isSleeping()
                &&player.isAlive()&&player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
    }

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int packedLight,AbstractClientPlayer player,
                                 float limbSwing,float limbAmount,float partialTick,float age,float yaw,float pitch){
        if(!canRender(player)||!getParentModel().head.visible)return;
        var cue=ClientEyeCues.current(player);
        if(SansEyePulse.opacity(cue,partialTick)<=0)return;
        pose.pushPose();
        try{
            // Standard and slim models share the same 8px head geometry.
            // Anchor to the animated head, not camera-facing world coordinates.
            // The inflated skin overlay or custom hair can occlude the mask.
            getParentModel().head.translateAndRotate(pose);
            renderPlayerEye(player,pose,buffers,cue,partialTick,ClientVisualSettings.quality());
        }finally{pose.popPose();}
    }

    /** Shared selection for both actual player renderers. Remote heads retain their default. */
    public static int renderPlayerEye(AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,
                                      SansEyePulse.Cue cue,double partialTick,VisualQuality quality){
        var anchor=ClientEyePlacement.forPlayer(player);
        return anchor.equals(EyeAnchor.DEFAULT)?renderEye(pose,buffers,cue,partialTick,quality)
                :renderEyeAt(pose,buffers,cue,partialTick,quality,anchor);
    }

    /** Reusable head-local renderer; caller supplies the actual animated head transform. */
    public static int renderEye(PoseStack pose,MultiBufferSource buffers,SansEyePulse.Cue cue,double partialTick,
                                VisualQuality quality){
        return renderEyeAt(pose,buffers,cue,partialTick,quality,EyeAnchor.DEFAULT);
    }

    public static int renderEyeAt(PoseStack pose,MultiBufferSource buffers,SansEyePulse.Cue cue,double partialTick,
                                  VisualQuality quality,EyeAnchor anchor){
        if(anchor==null)return 0;
        Vec3 center=new Vec3(anchor.modelX(),anchor.modelY(),anchor.modelZ());
        double scale=anchor.scale();
        double opacity=SansEyePulse.opacity(cue,partialTick);
        if(opacity<=0||quality==null)return 0;
        int tint=EffectMotion.opacity(cue.argb(),opacity);
        int count=0;
        if(quality.glowPlanes()>0)
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.EYE_FLARE.location(),
                    center,RIGHT,UP,.085*scale,.061*scale,EffectMotion.opacity(tint,.55),true,LightTexture.FULL_BRIGHT);
        count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.EYE_FLARE.location(),
                center.add(0,0,-.001),RIGHT,UP,.048*scale,.048*scale,tint,true,LightTexture.FULL_BRIGHT);
        return count;
    }
}
