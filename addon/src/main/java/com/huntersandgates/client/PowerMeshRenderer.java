package com.huntersandgates.client;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.huntersandgates.mesh.FamilyMeshData;
import com.huntersandgates.platform.PowerCatalog;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Shared CC0 weapons and reviewed family flat-color geometry; cached until resource reload. */
public final class PowerMeshRenderer {
    private record Triangle(float[][] points,int color,int solidColor){}
    private static final int[] FACE={0,1,2,2};
    private static final ResourceLocation[] SPIRIT_IDS={spiritId(0),spiritId(1),spiritId(2)};
    private static final Map<ResourceLocation,List<Triangle>> CACHE=new HashMap<>();
    private static final int MAX_FAMILY_RESOURCES=256;
    private static int familyResources;
    private PowerMeshRenderer(){}
    public static void clear(){CACHE.clear();familyResources=0;}
    public static void render(int variant,PoseStack pose,MultiBufferSource buffers){
        var mesh=CACHE.computeIfAbsent(SPIRIT_IDS[Math.floorMod(variant,3)],PowerMeshRenderer::load);var vertices=buffers.getBuffer(RenderType.lightning());
        for(Triangle t:mesh){int color=t.color,r=(color>>16)&255,g=(color>>8)&255,b=color&255;
            for(int i:new int[]{0,1,2,2}){float[] v=t.points[i];vertices.addVertex(pose.last().pose(),v[0],v[1],v[2]).setColor(r,g,b,255);}
        }
    }
    /** Opaque material colors preserve the artist's metal/gold silhouette in daylight. */
    public static void renderSolid(int variant,PoseStack pose,MultiBufferSource buffers){
        var mesh=CACHE.computeIfAbsent(SPIRIT_IDS[Math.floorMod(variant,3)],PowerMeshRenderer::load);var vertices=buffers.getBuffer(RenderType.debugQuads());
        for(var triangle:mesh){int color=triangle.solidColor();for(int index:FACE){var point=triangle.points()[index];
            vertices.addVertex(pose.last().pose(),point[0],point[1],point[2]).setColor(color|0xff000000);
        }}
    }
    /** Reviewed untextured family geometry; a rejected resource draws nothing until reload. */
    public static void render(ResourceLocation resource,PoseStack pose,MultiBufferSource buffers){
        if(pose==null||buffers==null)return;var mesh=familyMesh(resource);if(mesh.isEmpty())return;
        var vertices=buffers.getBuffer(RenderType.lightning());
        for(var triangle:mesh){int color=triangle.color();for(int index:FACE){var point=triangle.points()[index];
            vertices.addVertex(pose.last().pose(),point[0],point[1],point[2]).setColor(color>>16&255,color>>8&255,color&255,255);
        }}
    }
    /** Same opaque material/shading behavior as the shared Spirit mesh renderer. */
    public static void renderSolid(ResourceLocation resource,PoseStack pose,MultiBufferSource buffers){
        if(pose==null||buffers==null)return;var mesh=familyMesh(resource);if(mesh.isEmpty())return;
        var vertices=buffers.getBuffer(RenderType.debugQuads());
        for(var triangle:mesh){int color=triangle.solidColor();for(int index:FACE){var point=triangle.points()[index];
            vertices.addVertex(pose.last().pose(),point[0],point[1],point[2]).setColor(color|0xff000000);
        }}
    }
    private static List<Triangle> familyMesh(ResourceLocation resource){
        if(resource==null||!FamilyMeshData.admissible(resource.getNamespace(),resource.getPath(),
                family->PowerCatalog.get().families().containsKey(family)))return List.of();
        var existing=CACHE.get(resource);if(existing!=null)return existing;
        if(familyResources>=MAX_FAMILY_RESOURCES)return List.of();
        familyResources++;return CACHE.computeIfAbsent(resource,PowerMeshRenderer::load);
    }
    private static ResourceLocation spiritId(int variant){return ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/spirit_blade_"+variant+".json");}
    private static List<Triangle> load(ResourceLocation resource){
        for(int variant=0;variant<SPIRIT_IDS.length;variant++)if(SPIRIT_IDS[variant].equals(resource))return load(variant);
        try(var stream=Minecraft.getInstance().getResourceManager().open(resource)){
            var parsed=FamilyMeshData.parse(stream.readNBytes(FamilyMeshData.MAX_RESOURCE_BYTES+1));
            var result=new ArrayList<Triangle>(parsed.size());
            for(var triangle:parsed){var a=triangle.first();var b=triangle.second();var c=triangle.third();
                float[][] points={{a.x(),a.y(),a.z()},{b.x(),b.y(),b.z()},{c.x(),c.y(),c.z()}};
                result.add(new Triangle(points,triangle.color(),solidColor(points,triangle.color())));
            }
            return List.copyOf(result);
        }catch(java.io.IOException|RuntimeException error){
            com.mojang.logging.LogUtils.getLogger().warn("Rejected family mesh {}: {}",resource,error.getMessage());
            return List.of(); // Cache the failure in the existing reload-owned map.
        }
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
