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
        if(e.style()==PowerEffectEntity.SOUL_STATE){
            FamilyRenderAudit.drawn(e.sourceAbility(),e.family(),"mechanical_soul_state");
            Vec3 facing=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(e.getPosition(partial)).normalize();
            Vec3 right=facing.cross(new Vec3(0,1,0)).normalize();if(right.lengthSqr()<.5)right=new Vec3(1,0,0);Vec3 up=right.cross(facing).normalize();
            boolean karma=e.mode().equals("karma");int color=karma?0xFFC15CFF:0xFFFFFFFF;
            String stem=karma?"soul_monster_white":"soul_fill_blue";
            var texture=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/sans/"+stem+".png");
            double size=e.radius()*(1+Math.sin((e.age()+partial)*.15)*.035);
            com.huntersandgates.client.appearance.WorldPowerEffects.billboard(pose,buffers,texture,Vec3.ZERO,right,up,size,size,color,true,15728880);
            if(!karma)com.huntersandgates.client.appearance.WorldPowerEffects.billboard(pose,buffers,
                    ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/sans/soul_outline_blue.png"),
                    facing.scale(.002),right,up,size,size,0xFFFFFFFF,true,15728880);
            return;
        }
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
