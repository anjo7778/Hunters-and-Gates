package com.huntersandgates.families.dragon.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.dragon.BreathSweepController;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The charged mouth and clipped stream share synchronized production state. */
public final class BreathSweepRenderer extends EntityRenderer<BreathSweepController> {
    public BreathSweepRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(BreathSweepController breath, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        double age = breath.phaseAge()+partial;
        if (age < 12) {
            float charge=.24f+(float)age*.018f;
            FamilyGeometry.animatedFlame(pose,buffers,new Vec3(0,-charge*.6,0),charge,charge*1.7f,0xffffff);
            FamilyGeometry.sprite(pose,buffers,Vec3.ZERO,"flame_01",0xffb14d,1,.4f+(float)age*.025f,(float)age*7);
            FamilyRenderAudit.drawn(breath.sourceAbility(),breath.sourceFamily(),"dragon_breath_charge");
            return;
        }
        Vec3 end = breath.beam();
        plume(pose,buffers,end,age);
        for (int i=0;i<14;i++) {
            double t=(i+(age*.09)%1)/14;
            float width=.3f+(float)Math.sin(Math.PI*t)*.18f;
            Vec3 at=end.scale(t).add(0,-width*.65,0);
            FamilyGeometry.animatedFlame(pose,buffers,at,width,width*1.8f,0xffffff);
            if(i%3==0)FamilyGeometry.sprite(pose,buffers,end.scale(t),"flame_01",0xffb14d,.9f,width*1.6f,(float)age*5+i*60);
        }
        FamilyRenderAudit.drawn(breath.sourceAbility(),breath.sourceFamily(),"dragon_breath_firing");
    }
    private static void plume(PoseStack pose,MultiBufferSource buffers,Vec3 end,double age) {
        if(end.lengthSqr()<.04)return;
        Vec3 direction=end.normalize(),side=direction.cross(Math.abs(direction.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=direction.cross(side).normalize();var vertices=buffers.getBuffer(RenderType.debugQuads());
        int[] colors={0xe64c21,0xffa833,0xffda68};float[] alpha={.65f,.8f,.85f};
        // Three narrow turbulent ribbons, tapering at the real clipped endpoint.
        // No shared beam helper's white core and no extra world entities.
        for(int band=0;band<3;band++)for(int segment=0;segment<12;segment++) {
            double a=segment/12.0,b=(segment+1)/12.0;
            Vec3 axis=side.scale(Math.cos(band*Math.PI/3)).add(up.scale(Math.sin(band*Math.PI/3)));
            Vec3 first=center(end,side,up,a,age,band),second=center(end,side,up,b,age,band);
            double firstWidth=width(a,band),secondWidth=width(b,band);
            vertex(pose,vertices,first.add(axis.scale(firstWidth)),colors[band],alpha[band]);
            vertex(pose,vertices,first.subtract(axis.scale(firstWidth)),colors[band],alpha[band]);
            vertex(pose,vertices,second.subtract(axis.scale(secondWidth)),colors[band],alpha[band]);
            vertex(pose,vertices,second.add(axis.scale(secondWidth)),colors[band],alpha[band]);
        }
    }
    private static double width(double t,int band) { return (.24-band*.045)*Math.sin(Math.PI*t)+.025*(1-t); }
    private static Vec3 center(Vec3 end,Vec3 side,Vec3 up,double t,double age,int band) {
        double envelope=Math.sin(Math.PI*t);
        return end.scale(t).add(side.scale(Math.sin(age*.3-t*13+band*2)*.1*envelope))
                .add(up.scale(Math.cos(age*.25-t*11+band)*.07*envelope));
    }
    private static void vertex(PoseStack pose,VertexConsumer vertices,Vec3 point,int color,float alpha) {
        vertices.addVertex(pose.last().pose(),(float)point.x,(float)point.y,(float)point.z)
                .setColor((color>>16)&255,(color>>8)&255,color&255,(int)(alpha*255));
    }
    @Override public ResourceLocation getTextureLocation(BreathSweepController entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
