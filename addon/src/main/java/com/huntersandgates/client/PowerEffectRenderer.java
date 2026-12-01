package com.huntersandgates.client;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.client.appearance.AnimatedPowerEffects;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class PowerEffectRenderer extends EntityRenderer<PowerEffectEntity>{
    public PowerEffectRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(PowerEffectEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(e.style()>=PowerEffectEntity.DOME&&e.style()!=PowerEffectEntity.SHORTCUT){FamilySpellRenderer.effect(e,partial,pose,buffers);return;}
        FamilyRenderAudit.drawn(e.sourceAbility(),e.family(),"legacy_effect_"+e.style());
        float progress=Math.min(1,(e.age()+partial)/(float)e.lifetime()),alpha=1-progress;
        switch(e.style()){
            case PowerEffectEntity.ARC -> PowerGeometry.arc(pose,buffers,Vec3.ZERO,e.end(),e.radius()*.3,e.getId()+(e.age()/2),alpha);
            case PowerEffectEntity.WAVE -> PowerGeometry.ring(pose,buffers,e.radius()*progress,0,0xffbf67,alpha,Math.atan2(e.end().x,e.end().z),2.7389);
            case PowerEffectEntity.AURA -> {
                for(int i=0;i<4;i++){
                    double a=i*Math.PI/2+e.age()*.12;Vec3 start=new Vec3(Math.cos(a)*.35,-.7,Math.sin(a)*.35);
                    PowerGeometry.arc(pose,buffers,start,new Vec3(-start.x,.9,-start.z),.013,e.getId()+i+e.age()/3,alpha*.65f);
                }
            }
            case PowerEffectEntity.SHORTCUT -> {
                // Two local-space endpoint pulses. No rendered line or inferred movement between them.
                Vec3 observer=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                        .subtract(e.getPosition(partial));
                var quality=ClientVisualSettings.quality();
                AnimatedPowerEffects.shortcutEndpoint(pose,buffers,Vec3.ZERO,observer,e.radius(),progress,
                        e.colorArgb(),e.auraArgb(),quality,light);
                AnimatedPowerEffects.shortcutEndpoint(pose,buffers,e.end(),observer,e.radius(),progress,
                        e.colorArgb(),e.auraArgb(),quality,light);
                AnimatedPowerEffects.soulEcho(pose,buffers,Vec3.ZERO,observer,e.radius(),progress,
                        e.soulArgb(),e.auraArgb(),quality,light);
                AnimatedPowerEffects.soulEcho(pose,buffers,e.end(),observer,e.radius(),progress,
                        e.soulArgb(),e.auraArgb(),quality,light);
            }
            default -> {
                for(int i=0;i<6;i++)PowerGeometry.ring(pose,buffers,e.radius()*Math.cos(i*Math.PI/12),e.radius()*Math.sin(i*Math.PI/12)-.7,0x9bdfff,alpha*.25f,0,Math.PI*2);
            }
        }
    }
    @Override public ResourceLocation getTextureLocation(PowerEffectEntity e){return ResourceLocation.withDefaultNamespace("textures/misc/white.png");}
}
