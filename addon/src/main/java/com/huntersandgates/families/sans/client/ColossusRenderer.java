package com.huntersandgates.families.sans.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.client.appearance.WorldPowerEffects;
import com.huntersandgates.families.sans.ColossusVisual;
import net.minecraft.world.entity.Mob;
import com.huntersandgates.families.sans.ColossusSkillRules;
import com.huntersandgates.families.sans.ColossusRig;
import com.huntersandgates.families.sans.ColossusRig.V;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original model, driven by the server-authored body phase and clipped mouth ray. */
public final class ColossusRenderer<T extends Mob & ColossusVisual> extends EntityRenderer<T> {
    public ColossusRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=1.4f;}
    private static V v(Vec3 p){return new V(p.x,p.y,p.z);}
    private static Vec3 vec(V p){return new Vec3(p.x(),p.y(),p.z());}
    private static V read(net.minecraft.nbt.CompoundTag tag,String key){
        return new V(tag.getDouble(key+"_x"),tag.getDouble(key+"_y"),tag.getDouble(key+"_z"));
    }
    private static int duration(String phase){
        if(phase.endsWith("_impact")||phase.equals("beam_fire"))return 6;
        return switch(phase){case "assemble"->22;case "claw"->8;case "bite"->12;case "tail_sweep"->16;case "ground_slam","beam_charge"->20;default->1;};
    }
    @Override public void render(T entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var frame=entity.visualFrame();
        String phase=frame.getString("phase");
        if(phase.isEmpty())phase="idle";
        double ticks=entity.level().getGameTime()+partial,remaining=frame.getLong("until")-ticks;
        if(frame.getLong("until")>=0&&remaining< -1)phase="idle";
        double progress=Math.max(0,Math.min(1,1-remaining/duration(phase)));
        V origin=v(entity.getPosition(partial)),facing,from=null,end=null;
        try {
            facing=read(frame,"look");if(facing.length()<1e-8)facing=new V(0,0,1);
            if(phase.startsWith("beam_")&&frame.contains("mouth_x")&&frame.contains("end_x")){
                from=read(frame,"mouth").sub(origin);end=read(frame,"end").sub(origin);
                if(end.sub(from).length()>48.01||from.length()>8||end.sub(from).length()<.01){from=null;end=null;phase="idle";}
            }
        }catch(IllegalArgumentException malformed){return;}
        V direction=from==null?null:end.sub(from).unit();
        var animated=ColossusRig.pose(phase,ticks,progress,facing,from,direction);
        var appearance=entity.appearance();
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(vec(origin));
        boolean distant=camera.lengthSqr()>24*24;
        var output=buffers.getBuffer(RenderType.debugQuads());
        for(var face:ColossusRig.mesh(distant)){
            var transform=animated.joints().get(face.joint());
            V a=transform.point(face.a()),b=transform.point(face.b()),c=transform.point(face.c());
            if(phase.equals("assemble")){
                double delay=switch(face.joint()){case BODY->0;case FORE_L,FORE_R,HIND_L,HIND_R->.12;
                    case HEAD,JAW->.30;case TAIL_1,TAIL_2,TAIL_3->.38;case WING_L,WING_R->.52;};
                double t=Math.max(0,Math.min(1,(progress-delay)/(1-delay)));
                if(t<=0)continue;
                double ease=t*t*(3-2*t);
                V offset=transform.origin().mul((1-ease)*.32).add(new V(0,-2.1*(1-ease),0));
                a=a.add(offset);b=b.add(offset);c=c.add(offset);
            }
            V normal=b.sub(a).cross(c.sub(a)).unit();
            double shade=face.material()==ColossusRig.Material.EYE?1:.62+.38*Math.abs(normal.dot(new V(.3,.7,.6).unit()));
            int color=switch(face.material()){
                case BONE->appearance.rgb(SansAppearance.Channel.BONE);
                case SKULL->appearance.rgb(SansAppearance.Channel.SKULL);
                case DARK->0x100c16;
                case EYE->appearance.rgb(SansAppearance.Channel.EYE);
                case TIP->appearance.rgb(SansAppearance.Channel.BONE_GLOW);
            };
            int r=(int)((color>>16&255)*shade),g=(int)((color>>8&255)*shade),blue=(int)((color&255)*shade);
            vertex(output,pose,a,r,g,blue);vertex(output,pose,b,r,g,blue);
            vertex(output,pose,c,r,g,blue);vertex(output,pose,c,r,g,blue);
        }
        if(from!=null){
            var quality=ClientVisualSettings.quality();
            // The preview ray is visibly thinner than the paid firing ray; both use the synchronized clipped endpoint.
            double radius=phase.equals("beam_fire")?.52:.055;
            WorldPowerEffects.sansBeam(pose,buffers,vec(animated.mouth()),vec(end),camera,radius,appearance,quality,light);
        }
        com.huntersandgates.client.FamilyRenderAudit.drawn(entity.renderSource(),"sans","colossus_body");
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    private static void vertex(VertexConsumer out,PoseStack pose,V p,int r,int g,int b){
        out.addVertex(pose.last().pose(),(float)p.x(),(float)p.y(),(float)p.z()).setColor(r,g,b,255);
    }
    @Override public ResourceLocation getTextureLocation(T entity){return TextureAtlas.LOCATION_BLOCKS;}
}
