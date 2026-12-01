package com.huntersandgates.client;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Real CC0 weapon geometry with original material colors; cached until resource reload. */
public final class PowerMeshRenderer {
    private record Triangle(float[][] points,int color){}
    private static final Map<Integer,List<Triangle>> CACHE=new HashMap<>();
    private PowerMeshRenderer(){}
    public static void clear(){CACHE.clear();}
    public static void render(int variant,PoseStack pose,MultiBufferSource buffers){
        var mesh=CACHE.computeIfAbsent(Math.floorMod(variant,3),PowerMeshRenderer::load);var vertices=buffers.getBuffer(RenderType.lightning());
        for(Triangle t:mesh){int color=t.color,r=(color>>16)&255,g=(color>>8)&255,b=color&255;
            for(int i:new int[]{0,1,2,2}){float[] v=t.points[i];vertices.addVertex(pose.last().pose(),v[0],v[1],v[2]).setColor(r,g,b,255);}
        }
    }
    private static List<Triangle> load(int variant){
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/spirit_blade_"+variant+".json");
        try(var stream=Minecraft.getInstance().getResourceManager().open(id);var reader=new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)){
            JsonArray triangles=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("triangles");if(triangles.size()>4096)throw new IllegalStateException("Mesh exceeds vertex budget");
            List<Triangle> result=new ArrayList<>();for(JsonElement e:triangles){var t=e.getAsJsonObject();float[][] points=new float[3][3];for(int i=0;i<3;i++)for(int j=0;j<3;j++)points[i][j]=t.getAsJsonArray("points").get(i).getAsJsonArray().get(j).getAsFloat();result.add(new Triangle(points,t.get("color").getAsInt()));}return List.copyOf(result);
        }catch(java.io.IOException error){throw new IllegalStateException("Verified spirit mesh is missing: "+id,error);}
    }
}
