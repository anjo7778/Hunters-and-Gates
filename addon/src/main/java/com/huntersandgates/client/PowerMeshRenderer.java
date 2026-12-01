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
    private record Triangle(float[][] points,int color,int solidColor){}
    private static final int[] FACE={0,1,2,2};
    private static final Map<Integer,List<Triangle>> CACHE=new HashMap<>();
    private PowerMeshRenderer(){}
    public static void clear(){CACHE.clear();}
    public static void render(int variant,PoseStack pose,MultiBufferSource buffers){
        var mesh=CACHE.computeIfAbsent(Math.floorMod(variant,3),PowerMeshRenderer::load);var vertices=buffers.getBuffer(RenderType.lightning());
        for(Triangle t:mesh){int color=t.color,r=(color>>16)&255,g=(color>>8)&255,b=color&255;
            for(int i:new int[]{0,1,2,2}){float[] v=t.points[i];vertices.addVertex(pose.last().pose(),v[0],v[1],v[2]).setColor(r,g,b,255);}
        }
    }
    /** Opaque material colors preserve the artist's metal/gold silhouette in daylight. */
    public static void renderSolid(int variant,PoseStack pose,MultiBufferSource buffers){
        var mesh=CACHE.computeIfAbsent(Math.floorMod(variant,3),PowerMeshRenderer::load);var vertices=buffers.getBuffer(RenderType.debugQuads());
        for(var triangle:mesh){int color=triangle.solidColor();for(int index:FACE){var point=triangle.points()[index];
            vertices.addVertex(pose.last().pose(),point[0],point[1],point[2]).setColor(color|0xff000000);
        }}
    }
    private static int solidColor(float[][] points,int color){
        float ax=points[1][0]-points[0][0],ay=points[1][1]-points[0][1],az=points[1][2]-points[0][2];
        float bx=points[2][0]-points[0][0],by=points[2][1]-points[0][1],bz=points[2][2]-points[0][2];
        float nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx,length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        double shade=length<1e-6?.7:.6+.4*Math.min(1,Math.abs((nx*.3+ny*.7+nz*.6)/length));
        return (int)((color>>16&255)*shade)<<16|(int)((color>>8&255)*shade)<<8|(int)((color&255)*shade);
    }
    private static List<Triangle> load(int variant){
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/spirit_blade_"+variant+".json");
        try(var stream=Minecraft.getInstance().getResourceManager().open(id);var reader=new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)){
            JsonArray triangles=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("triangles");if(triangles.size()>4096)throw new IllegalStateException("Mesh exceeds vertex budget");
            List<Triangle> result=new ArrayList<>();for(JsonElement e:triangles){var t=e.getAsJsonObject();float[][] points=new float[3][3];for(int i=0;i<3;i++)for(int j=0;j<3;j++)points[i][j]=t.getAsJsonArray("points").get(i).getAsJsonArray().get(j).getAsFloat();int color=t.get("color").getAsInt();result.add(new Triangle(points,color,solidColor(points,color)));}return List.copyOf(result);
        }catch(java.io.IOException error){throw new IllegalStateException("Verified spirit mesh is missing: "+id,error);}
    }
}
