package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.EffectMotion;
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
    private static final Vec3 CENTER=new Vec3(2.0/16,-3.5/16,-4.04/16);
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
            renderEyeForPlayer(player,pose,buffers,cue,partialTick,ClientVisualSettings.quality());
        }finally{pose.popPose();}
    }

    /** Authored masks share the base front-head UV plane and normal depth testing.
     * Ordinary skins retain the legacy flare; closed authored eyes never fall back.
     */
    public static int renderEyeForPlayer(AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,
                                         SansEyePulse.Cue cue,double partialTick,VisualQuality quality){
        double opacity=SansEyePulse.opacity(cue,partialTick);
        if(opacity<=0||quality==null)return 0;
        var settings=ClientEyeCues.visualSettings(player);
        var colors=com.huntersandgates.appearance.SansEyeColors.sample(cue.argb(),settings,
                player.level().getGameTime(),partialTick);
        int first=EffectMotion.opacity(colors.first(),opacity),second=EffectMotion.opacity(colors.second(),opacity);
        if((first>>>24)==0&&(second>>>24)==0)return 0;
        if(cue.side()==com.huntersandgates.appearance.SansEyeSettings.Side.BOTH)
            return renderSide(player,pose,buffers,true,quality,first,second,colors.effects())
                    +renderSide(player,pose,buffers,false,quality,first,second,colors.effects());
        return renderSide(player,pose,buffers,cue.side()==com.huntersandgates.appearance.SansEyeSettings.Side.LEFT,
                quality,first,second,colors.effects());
    }

    private static int renderSide(AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,boolean left,
                                  VisualQuality quality,int first,int second,boolean effects){
        var mask=PaintedEyeBridge.query(player,left);
        if(mask.handled()){
            if(mask.texture()==null)return 0; // Authored closed eye never becomes a fallback flare.
            return EyeTintQuad.draw(pose,buffers,mask.texture(),new Vec3(0,-4.0/16,-4.04/16),
                    4.0/16,4.0/16,first,second);
        }
        Vec3 center=left?CENTER:new Vec3(-CENTER.x,CENTER.y,CENTER.z);
        int count=0;
        if(effects&&quality.glowPlanes()>0)
            count+=EyeTintQuad.draw(pose,buffers,com.huntersandgates.appearance.SansEffectTexture.EYE_FLARE.location(),
                    center,.085,.061,EffectMotion.opacity(first,.55),EffectMotion.opacity(second,.55));
        return count+EyeTintQuad.draw(pose,buffers,com.huntersandgates.appearance.SansEffectTexture.EYE_FLARE.location(),
                center.add(0,0,-.001),.048,.048,first,second);
    }

    /** Reusable head-local renderer; caller supplies the actual animated head transform. */
    public static int renderEye(PoseStack pose,MultiBufferSource buffers,SansEyePulse.Cue cue,double partialTick,
                                VisualQuality quality){
        double opacity=SansEyePulse.opacity(cue,partialTick);
        if(opacity<=0||quality==null)return 0;
        int tint=EffectMotion.opacity(cue.argb(),opacity);
        Vec3 center=cue.side()==com.huntersandgates.appearance.SansEyeSettings.Side.LEFT?CENTER:
                new Vec3(-CENTER.x,CENTER.y,CENTER.z);
        int count=0;
        if(quality.glowPlanes()>0)
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.EYE_FLARE.location(),
                    center,RIGHT,UP,.085,.061,EffectMotion.opacity(tint,.55),true,LightTexture.FULL_BRIGHT);
        count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.EYE_FLARE.location(),
                center.add(0,0,-.001),RIGHT,UP,.048,.048,tint,true,LightTexture.FULL_BRIGHT);
        return count;
    }
}
