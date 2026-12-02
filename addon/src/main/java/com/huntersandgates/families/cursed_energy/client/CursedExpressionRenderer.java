package com.huntersandgates.families.cursed_energy.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.cursed_energy.CursedExpression;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class CursedExpressionRenderer extends EntityRenderer<CursedExpression> {
    public CursedExpressionRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(CursedExpression entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        int color=entity.bindingExpression()?0x9e52a6:0xa51d37;
        int visible=Math.max(1,Math.min(4,entity.nodes()));
        double time=entity.visibleAge()+partial;
        for(int i=0;i<visible;i++) {
            double angle=i*Math.PI*2/visible+time*.025;
            var center=new Vec3(Math.cos(angle)*.5,.9+Math.sin(angle*2)*.14,Math.sin(angle)*.5);
            Vec3 previous=center.add(0,.14,0);
            for(int corner=1;corner<=4;corner++) {
                double a=corner*Math.PI/2;
                var point=center.add(Math.sin(a)*.1,Math.cos(a)*.14,0);
                PowerGeometry.beam(pose,buffers,previous,point,.009,color,entity.nodes()==0?.18f:.8f); previous=point;
            }
        }
        if(entity.mode().equals("black_flash")) {
            boolean timing=CursedExpression.blackFlashWindow(entity.visibleAge());
            PowerGeometry.beam(pose,buffers,new Vec3(-.6,1.5,0),new Vec3(.6,1.5,0),timing?.025:.006,timing?0xff3434:color,timing?1:.4f);
        }
        if(entity.mode().equals("domain")) {
            Vec3[] points={new Vec3(0,.03,-5),new Vec3(5,.03,0),new Vec3(0,.03,5),new Vec3(-5,.03,0)};
            for(int i=0;i<4;i++) PowerGeometry.beam(pose,buffers,points[i],points[(i+1)%4],.012,color,.6f);
        }
        if(entity.observedTarget()!=null) {
            var target=entity.observedTarget().getEyePosition().subtract(entity.position());
            PowerGeometry.beam(pose,buffers,target.add(-.2,.2,0),target.add(0,.4,0),.012,color,.9f);
            PowerGeometry.beam(pose,buffers,target.add(0,.4,0),target.add(.2,.2,0),.012,color,.9f);
        }
        FamilyRenderAudit.drawn(entity.sourceAbility(),entity.sourceFamily(),"cursed_prepared_expression");
    }
    @Override public ResourceLocation getTextureLocation(CursedExpression entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
