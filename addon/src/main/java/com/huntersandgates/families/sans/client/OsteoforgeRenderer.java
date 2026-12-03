package com.huntersandgates.families.sans.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.sans.OsteoforgeManifestation;
import com.huntersandgates.families.sans.OsteoforgeSkillRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Original transition and held bone geometry; native weapon items are never replaced for combat. */
public final class OsteoforgeRenderer extends EntityRenderer<OsteoforgeManifestation>{
    public OsteoforgeRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation getTextureLocation(OsteoforgeManifestation e){return TextureAtlas.LOCATION_BLOCKS;}
    @Override public void render(OsteoforgeManifestation e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var frame=e.visualFrame();String phase=frame.getString("phase");
        // Once the native item is held, its actual hand renderer owns the morph.
        // Never draw a second approximate hand-space weapon in this world pass.
        if(!phase.equals("summon"))return;
        boolean morph=false;
        int from=frame.getInt("from"),to=frame.getInt("to"),duration=frame.getInt("duration");
        if(from<0||from>2||to<0||to>2||duration!=(morph?OsteoforgeSkillRules.MORPH:OsteoforgeSkillRules.SUMMON))return;
        if(!(e.level().getEntity(frame.getInt("owner")) instanceof LivingEntity actor)||actor.isInvisible())return;
        double time=e.level().getGameTime()+partial-frame.getLong("start");
        if(!Double.isFinite(time)||time< -2||time>duration+2)return;
        var p=OsteoforgeSkillRules.pose(time,morph);
        Vec3 origin=e.getPosition(partial);
        Vec3 floor=new Vec3(frame.getDouble("x"),frame.getDouble("y"),frame.getDouble("z")).subtract(origin);
        if(!morph&&(!Double.isFinite(floor.lengthSqr())||floor.lengthSqr()>16))return;
        Vec3 forward=actor.getLookAngle().multiply(1,0,1).normalize();
        if(forward.lengthSqr()<.5)forward=new Vec3(0,0,1);
        Vec3 side=new Vec3(forward.z,0,-forward.x).scale(frame.getBoolean("left")?-.38:.38);
        Vec3 hand=actor.getPosition(partial).subtract(origin).add(side).add(forward.scale(.33)).add(0,actor.getEyeHeight()*.70,0);
        var palette=SansAppearance.decode(frame.getString("palette")).orElse(SansAppearance.CLASSIC);
        int bone=palette.rgb(SansAppearance.Channel.BONE),glow=palette.rgb(SansAppearance.Channel.BONE_GLOW);
        if(!morph){
            pose.pushPose();pose.translate(floor.x,floor.y,floor.z);
            PowerGeometry.ring(pose,buffers,.2+.65*Math.max(0,Math.min(1,time/8)),.015,glow,.85f,0,Math.PI*2);
            pose.popPose();
        }
        if(morph||time>=8){
            Vec3 center=morph?hand:floor.add(0,.12+.8*p.rise(),0).lerp(hand,p.flight());
            pose.pushPose();pose.translate(center.x,center.y,center.z);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(forward.x,forward.z))));
            float scale=(float)p.scale();pose.scale(scale,scale,scale);
            if(morph){
                double t=p.morph();draw(pose,buffers,from,bone,glow,1-t);draw(pose,buffers,to,bone,glow,t);
                PowerGeometry.ring(pose,buffers,.18+.26*Math.sin(Math.PI*t),0,glow,.8f,0,Math.PI*2);
            }else draw(pose,buffers,to,bone,glow,1);
            pose.popPose();
        }
        FamilyRenderAudit.drawn(OsteoforgeSkillRules.ID,"sans",morph?"osteoforge_morph":"osteoforge_summon");
    }
    /** Called in the native held-item pose, after its authored display transform
     * and the bone skin's model-space calibration. Original hand/tool joints
     * determine the grip; no arm pose, collider or hit timing is changed.
     */
    static void drawHeld(PoseStack pose,MultiBufferSource buffers,int form,SansAppearance palette){
        pose.pushPose();
        try{
            draw(pose,buffers,form,palette.rgb(SansAppearance.Channel.BONE),
                    palette.rgb(SansAppearance.Channel.BONE_GLOW),1);
        }finally{pose.popPose();}
    }
    static void drawHeldMorph(PoseStack pose,MultiBufferSource buffers,int from,int to,SansAppearance palette,double time){
        var state=OsteoforgeSkillRules.pose(time,true);
        pose.pushPose();
        try{
            pose.scale((float)state.scale(),(float)state.scale(),(float)state.scale());
            int bone=palette.rgb(SansAppearance.Channel.BONE),glow=palette.rgb(SansAppearance.Channel.BONE_GLOW);
            var v=buffers.getBuffer(RenderType.debugQuads());
            shaft(v,pose,bone);
            drawTip(pose,buffers,from,bone,glow,1-state.morph());
            drawTip(pose,buffers,to,bone,glow,state.morph());
        }finally{pose.popPose();}
    }
    /** The separate Moonless grip follows WoM's real hand joint even when its
     * blade/tool joint detaches during native attacks. */
    static void drawMoonlessHandle(PoseStack pose,MultiBufferSource buffers,SansAppearance palette,double morphTime){
        pose.pushPose();
        try{
            float scale=morphTime<0?1:(float)(1-OsteoforgeSkillRules.pose(morphTime,true).morph());
            pose.scale(scale,scale,scale);
            var v=buffers.getBuffer(RenderType.debugQuads());
            int bone=palette.rgb(SansAppearance.Channel.BONE),glow=palette.rgb(SansAppearance.Channel.BONE_GLOW);
            segment(v,pose,new Vec3(0,-.20,0),new Vec3(0,.20,0),.075,bone);
            segment(v,pose,new Vec3(-.13,.20,0),new Vec3(.13,.20,0),.045,glow);
        }finally{pose.popPose();}
    }
    private static void draw(PoseStack pose,MultiBufferSource buffers,int form,int bone,int glow,double factor){
        if(factor<.025)return;
        pose.pushPose();pose.scale((float)factor,(float)factor,(float)factor);
        shaft(buffers.getBuffer(RenderType.debugQuads()),pose,bone);
        drawTip(pose,buffers,form,bone,glow,1);
        pose.popPose();
    }
    private static void shaft(VertexConsumer v,PoseStack pose,int bone){
        segment(v,pose,new Vec3(0,-.8,0),new Vec3(0,.65,0),.065,bone);
        segment(v,pose,new Vec3(0,-.80,0),new Vec3(0,-.66,0),.105,bone);
    }
    private static void drawTip(PoseStack pose,MultiBufferSource buffers,int form,int bone,int glow,double factor){
        if(factor<.025)return;
        pose.pushPose();
        // Shrink toward the shared shaft junction instead of duplicating the shaft.
        pose.translate(0,.55,0);pose.scale((float)factor,(float)factor,(float)factor);pose.translate(0,-.55,0);
        var v=buffers.getBuffer(RenderType.debugQuads());
        if(form==0){
            segment(v,pose,new Vec3(0,.54,0),new Vec3(0,.96,0),.11,bone);
            segment(v,pose,new Vec3(0,.94,0),new Vec3(0,1.24,0),.045,glow);
        }else if(form==1){
            segment(v,pose,new Vec3(0,.60,0),new Vec3(0,.83,0),.12,bone);
            segment(v,pose,new Vec3(-.14,.72,0),new Vec3(.14,.72,0),.075,glow);
        }else{
            Vec3 last=new Vec3(0,.48,0);
            for(int i=1;i<=7;i++){
                double t=i/7d;
                Vec3 next=new Vec3(.64*Math.sin(t*2.5),.48+.64*t,0);
                segment(v,pose,last,next,.11*(1-t)+.025,bone);last=next;
            }
            segment(v,pose,new Vec3(-.18,.22,0),new Vec3(.18,.22,0),.055,glow);
        }
        pose.popPose();
    }
    private static void segment(VertexConsumer v,PoseStack pose,Vec3 a,Vec3 b,double radius,int rgb){
        Vec3 direction=b.subtract(a).normalize(),side=direction.cross(new Vec3(0,0,1)).normalize();
        if(side.lengthSqr()<.5)side=new Vec3(1,0,0);
        Vec3 up=direction.cross(side).normalize();
        for(int i=0;i<8;i++){
            double q=i*Math.PI/4,r=(i+1)*Math.PI/4;
            Vec3 x=side.scale(Math.cos(q)*radius).add(up.scale(Math.sin(q)*radius));
            Vec3 y=side.scale(Math.cos(r)*radius).add(up.scale(Math.sin(r)*radius));
            double shade=.65+.35*Math.abs(Math.sin(q+.7));
            int red=(int)((rgb>>16&255)*shade),green=(int)((rgb>>8&255)*shade),blue=(int)((rgb&255)*shade);
            for(Vec3 p:new Vec3[]{a.add(x),a.add(y),b.add(y),b.add(x)})v.addVertex(pose.last().pose(),(float)p.x,(float)p.y,(float)p.z).setColor(red,green,blue,255);
        }
    }
}
