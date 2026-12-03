package com.huntersandgates.client;

import com.google.gson.JsonParser;
import com.huntersandgates.appearance.CreatureMesh;
import com.huntersandgates.entity.PowerSummonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Original CC0 animal silhouettes and authored rig animations; no source-mod dependency. */
public final class CreatureRenderer extends EntityRenderer<PowerSummonEntity> {
    private static final Map<String,CreatureMesh> MODELS=new HashMap<>();
    private final Map<PowerSummonEntity,Scratch> scratch=new WeakHashMap<>();
    private record Scratch(float[] vertices,float[] matrices){}
    public CreatureRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=.6f;}
    public static void clear(){MODELS.clear();}
    private static CreatureMesh load(String model){
        if(!Set.of("wolf","stag").contains(model))throw new IllegalArgumentException("Unreviewed summon model");
        var resource=ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/creatures/"+model+".json");
        try(var reader=new InputStreamReader(Minecraft.getInstance().getResourceManager().open(resource),StandardCharsets.UTF_8)){
            return CreatureMesh.read(JsonParser.parseReader(reader).getAsJsonObject());
        }catch(java.io.IOException error){throw new IllegalStateException("Verified creature asset missing: "+resource,error);}
    }
    @Override public void render(PowerSummonEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var mesh=MODELS.computeIfAbsent(entity.model(),CreatureRenderer::load);
        var work=scratch.computeIfAbsent(entity,e->new Scratch(new float[mesh.vertices.length],new float[mesh.jointCount*12]));
        mesh.pose(entity.animation(),entity.animationTime(partial),work.vertices(),work.matrices());
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(-yaw));pose.scale(.4f,.4f,.4f);
        // Solid material colors must depth-test and replace the framebuffer;
        // additive beam blending washes a dark wolf white against daylight.
        var output=buffers.getBuffer(RenderType.debugQuads());float[] points=work.vertices();
        for(int face=0;face<mesh.triangleCount();face++){
            int a=mesh.triangles[face*3]*3,b=mesh.triangles[face*3+1]*3,c=mesh.triangles[face*3+2]*3;
            float ux=points[b]-points[a],uy=points[b+1]-points[a+1],uz=points[b+2]-points[a+2];
            float vx=points[c]-points[a],vy=points[c+1]-points[a+1],vz=points[c+2]-points[a+2];
            float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            float shade=length<1e-6?.65f:.6f+.4f*Math.min(1,Math.abs((nx*.3f+ny*.7f+nz*.6f)/length));
            int color=mesh.colors[face],r=color>>16&255,g=color>>8&255,blue=color&255;
            if(entity.family().equals("ten_shadows")&&entity.model().equals("wolf")&&Math.max(r,Math.max(g,blue))>64){
                if(entity.variant()==0){r=(int)(r*.35);g=(int)(g*.35);blue=(int)(blue*.35);}
                else{r=(int)(190+r*.25);g=(int)(190+g*.25);blue=(int)(190+blue*.25);}
            }
            r=(int)(r*shade);g=(int)(g*shade);blue=(int)(blue*shade);
            output.addVertex(pose.last().pose(),points[a],points[a+1],points[a+2]).setColor(r,g,blue,255);
            output.addVertex(pose.last().pose(),points[b],points[b+1],points[b+2]).setColor(r,g,blue,255);
            output.addVertex(pose.last().pose(),points[c],points[c+1],points[c+2]).setColor(r,g,blue,255);
            output.addVertex(pose.last().pose(),points[c],points[c+1],points[c+2]).setColor(r,g,blue,255);
        }
        pose.popPose();FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"licensed_creature_"+entity.model());
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(PowerSummonEntity entity){return TextureAtlas.LOCATION_BLOCKS;}
}
