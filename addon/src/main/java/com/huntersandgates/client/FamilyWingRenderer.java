package com.huntersandgates.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** MIT pau101 Wings model art, ported as declarative geometry; no donor flight or item code. */
public final class FamilyWingRenderer {
    private record Part(String name,String parent,float[] offset,ModelPart cube,float[] sheet) {}
    private static List<Part> parts;
    private FamilyWingRenderer() {}
    public static void clear(){parts=null;}
    public static void render(String variant,double age,PoseStack pose,MultiBufferSource buffers){
        if(parts==null)load();
        var texture=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/forms/"+variant+"_wings.png");
        var vertices=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        pose.pushPose();pose.translate(0,1.7,.12);pose.scale(1,-1,-1);
        for(var part:parts)if(part.parent.equals("root"))draw(part,age,pose,vertices);
        pose.popPose();
    }
    private static void draw(Part part,double age,PoseStack pose,VertexConsumer vertices){
        pose.pushPose();pose.translate(part.offset[0]/16,part.offset[1]/16,part.offset[2]/16);
        int side=part.name.endsWith("Left")?1:-1;
        if(part.name.startsWith("coracoid"))pose.mulPose(Axis.YP.rotation(side*(.18f+(float)Math.sin(age*.09)*.14f)));
        else if(part.name.startsWith("humerus"))pose.mulPose(Axis.YP.rotation(side*.15f));
        else if(part.name.startsWith("ulna"))pose.mulPose(Axis.YP.rotation(side*.18f));
        else if(part.name.startsWith("carpals"))pose.mulPose(Axis.YP.rotation(side*.2f));
        else if(part.name.startsWith("feathers"))pose.mulPose(Axis.ZP.rotation(side*(float)Math.sin(age*.09)*.035f));
        if(part.cube!=null)part.cube.render(pose,vertices,15728880,OverlayTexture.NO_OVERLAY);
        if(part.sheet!=null){
            float[] s=part.sheet;float x=s[2]/16,y=s[3]/16,z=s[4]/16,w=s[5]/16,h=s[6]/16;
            quad(pose,vertices,x,y,z,x+w,y+h,z,(s[0])/64,(s[1])/64,(s[0]+s[5])/64,(s[1]+s[6])/64,false);
            quad(pose,vertices,x,y,z+1/16f,x+w,y+h,z+1/16f,(s[0])/64,(s[1])/64,(s[0]+s[5])/64,(s[1]+s[6])/64,true);
        }
        for(var child:parts)if(child.parent.equals(part.name))draw(child,age,pose,vertices);
        pose.popPose();
    }
    private static void quad(PoseStack pose,VertexConsumer v,float x1,float y1,float z1,float x2,float y2,float z2,float u1,float v1,float u2,float v2,boolean back){
        float[][] points={{x1,y1,z1,u1,v1},{x2,y1,z1,u2,v1},{x2,y2,z2,u2,v2},{x1,y2,z2,u1,v2}};
        for(int i=0;i<4;i++){float[] p=points[back?3-i:i];v.addVertex(pose.last().pose(),p[0],p[1],p[2]).setColor(-1).setUv(p[3],p[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(0,0,back?-1:1);}
    }
    private static float[] values(JsonArray a){float[] result=new float[a.size()];for(int i=0;i<result.length;i++)result[i]=a.get(i).getAsFloat();return result;}
    private static void load(){
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/wing_rig.json");
        try(var input=Minecraft.getInstance().getResourceManager().open(id);var reader=new InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)){
            var data=JsonParser.parseReader(reader).getAsJsonObject();List<Part> loaded=new ArrayList<>();
            for(var item:data.getAsJsonArray("parts")){
                var p=item.getAsJsonObject();ModelPart model=null;
                if(p.has("cube")){
                    float[] c=values(p.getAsJsonArray("cube")),uv=values(p.getAsJsonArray("uv"));
                    var mesh=new MeshDefinition();mesh.getRoot().addOrReplaceChild("piece",CubeListBuilder.create().texOffs((int)uv[0],(int)uv[1]).addBox(c[0],c[1],c[2],c[3],c[4],c[5]),PartPose.ZERO);
                    model=LayerDefinition.create(mesh,64,64).bakeRoot();
                }
                loaded.add(new Part(p.get("name").getAsString(),p.get("parent").getAsString(),values(p.getAsJsonArray("offset")),model,p.has("sheet")?values(p.getAsJsonArray("sheet")):null));
            }
            if(loaded.size()!=16)throw new IllegalArgumentException("Unexpected licensed wing rig");parts=List.copyOf(loaded);
        }catch(java.io.IOException e){throw new IllegalStateException("Missing verified wing model",e);}
    }
}
