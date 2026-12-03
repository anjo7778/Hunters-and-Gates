package com.huntersandgates.client;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.FamilyVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

public final class FamilySpellRenderer {
    private FamilySpellRenderer() {}
    public static void construct(PowerConstructEntity entity,float partial,PoseStack pose,MultiBufferSource buffers){
        var theme=FamilyVisuals.get(entity.family());double age=entity.visualAge()+partial;
        if(entity.kind()==PowerConstructEntity.SPELL){
            FamilyGeometry.orb(pose,buffers,theme,age,.33f);
            Vec3 back=entity.visualDirection().scale(-1.2);
            for(int i=1;i<=4;i++)FamilyGeometry.sprite(pose,buffers,back.scale(i/4.0),theme.glyph(),theme.primary(),.35f*(1-i/5f),.25f*(1-i/6f),(float)age*7);
            FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"projectile");
        }else{
            float progress=Math.min(1,(float)age/Math.max(1,entity.chargeTicks()));
            FamilyGeometry.orb(pose,buffers,theme,age,.18f+progress*.25f);
            if(entity.beamLength()>0){
                PowerGeometry.beam(pose,buffers,Vec3.ZERO,entity.visualDirection().scale(entity.beamLength()),.12,theme.primary(),.9f);
                boolean cutting=entity.mode().equals("slash")||entity.mode().equals("crosscut");
                for(int i=1;i<7;i++){
                    Vec3 p=entity.visualDirection().scale(entity.beamLength()*i/7);
                    FamilyGeometry.sprite(pose,buffers,p,cutting?"slash_01":theme.glyph(),theme.primary(),.65f,cutting?.9f:.45f,cutting?45:(float)age*5+i*60);
                    if(entity.mode().equals("crosscut"))FamilyGeometry.sprite(pose,buffers,p.add(0,0,.01),"slash_01",theme.secondary(),.65f,.9f,-45);
                }
            }
            FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),entity.beamLength()>0?"beam_firing":"beam_charging");
        }
    }
    public static void effect(PowerEffectEntity entity,float partial,PoseStack pose,MultiBufferSource buffers){
        var theme=FamilyVisuals.get(entity.family());double age=entity.age()+partial;
        float progress=(float)(age/Math.max(1,entity.lifetime()));float alpha=Math.min(1,(1-progress)*4);float radius=Math.min(12,entity.radius());
        switch(entity.style()){
            case PowerEffectEntity.DOME -> {
                for(int i=0;i<7;i++){double y=i*radius/6;double r=Math.sqrt(Math.max(0,radius*radius-y*y));PowerGeometry.ring(pose,buffers,r,y,theme.primary(),alpha*.4f,0,Math.PI*2);}
                for(int i=0;i<8;i++){double a=i*Math.PI/4;FamilyGeometry.crystal(pose,buffers,new Vec3(Math.cos(a)*radius,.9,Math.sin(a)*radius),.2,theme.secondary(),alpha*.7f);}
            }
            case PowerEffectEntity.FORM -> FamilyForms.render(entity,pose,buffers,age);
            case PowerEffectEntity.SIGIL -> FamilyGeometry.sigil(pose,buffers,theme,Math.min(2,radius),age,alpha);
            case PowerEffectEntity.BURST -> {
                float r=(float)(radius*Math.min(1,progress*2));PowerGeometry.ring(pose,buffers,r,.1,theme.primary(),alpha*.7f,0,Math.PI*2);
                for(int i=0;i<8;i++){double a=i*Math.PI/4;FamilyGeometry.sprite(pose,buffers,new Vec3(Math.cos(a)*r,.2+Math.sin(progress*Math.PI)*.8,Math.sin(a)*r),theme.glyph(),theme.primary(),alpha*.6f,.35f,i*45);}
            }
            case PowerEffectEntity.VORTEX,PowerEffectEntity.SHRINE -> {
                if(entity.mode().equals("ash")){
                    for(int i=0;i<32;i++){
                        double a=i*Math.PI*2/32+age*.009,r=radius*(.2+(i%4)*.18);
                        Vec3 at=new Vec3(Math.cos(a)*r,.35+(i%3)*.55+Math.sin(age*.035+i)*.15,Math.sin(a)*r);
                        FamilyGeometry.sprite(pose,buffers,at,"smoke_07",i%2==0?0x504952:0x8b7d77,alpha*.9f,1.45f,(float)age*.35f+i*37);
                        if(i%3==0)FamilyGeometry.sprite(pose,buffers,at.add(0,-.2,0),"spark_01",0xd88745,alpha*.7f,.06f,(float)age*2);
                    }
                    FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"ash_veil");
                }else{
                    FamilyGeometry.sigil(pose,buffers,theme,radius,age,alpha*.8f);
                    for(int i=0;i<12;i++){double a=i*Math.PI/6+age*.025;Vec3 at=new Vec3(Math.cos(a)*radius*.7,.3+(i%3)*.5,Math.sin(a)*radius*.7);FamilyGeometry.sprite(pose,buffers,at,theme.glyph(),theme.primary(),alpha*.55f,.6f,(float)age*2+i*30);}
                }
                if(entity.style()==PowerEffectEntity.SHRINE)FamilyGeometry.shrine(pose,buffers,radius);
            }
            case PowerEffectEntity.PORTAL -> {
                pose.pushPose();pose.translate(0,1,0);pose.mulPose(Axis.XP.rotationDegrees(90));
                PowerGeometry.ring(pose,buffers,1,0,theme.primary(),alpha*.8f,0,Math.PI*2);pose.popPose();
                FamilyGeometry.sprite(pose,buffers,new Vec3(0,1,0),"magic_02",theme.primary(),alpha*.8f,1.1f,(float)age*3);
            }
            case PowerEffectEntity.TETHER -> {
                PowerGeometry.beam(pose,buffers,Vec3.ZERO,entity.end(),Math.max(.015,Math.min(.06,radius)),theme.primary(),alpha*.7f);
                FamilyGeometry.sprite(pose,buffers,entity.end(),theme.glyph(),theme.secondary(),alpha*.6f,.4f,(float)age*3);
            }
            case PowerEffectEntity.SLASH -> {
                FamilyGeometry.sprite(pose,buffers,new Vec3(0,.2,0),"slash_01",theme.primary(),alpha,.9f,(float)age*12);
                FamilyGeometry.sprite(pose,buffers,new Vec3(0,.2,.02),"slash_01",theme.secondary(),alpha*.7f,.7f,-(float)age*8);
            }
            default -> {}
        }
        FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"effect_"+entity.style());
    }
}
