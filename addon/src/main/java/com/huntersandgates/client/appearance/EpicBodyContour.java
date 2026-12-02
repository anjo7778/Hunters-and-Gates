package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.BodyShape;
import com.huntersandgates.appearance.BodyShape.Point;
import com.huntersandgates.appearance.BodyShape.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;
import org.joml.Vector4f;
import yesman.epicfight.api.client.model.Mesh;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.client.model.VertexBuilder;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec4f;
import yesman.epicfight.client.renderer.EpicFightRenderTypes;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import java.util.*;

/**
 * Local-player-only native Epic Fight weighted mesh contour. Subdivide the
 * actual BIPED/ALEX triangles in bind space, interpolate the native joint weights,
 * deform using the Studio formula, then apply the renderer's own pose matrices.
 * Never mutate shared mesh arrays, visibility, armor assets, or animation state.
 */
public final class EpicBodyContour {
    private static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static final Map<SkinnedMesh,Cached> CACHE=new WeakHashMap<>();
    private static long draws,torsoDraws,jacketDraws,armDraws,armoredDraws,firstPersonDraws;
    private static int lastVertices;
    private static boolean warned;
    private EpicBodyContour(){}
    public record Audit(long draws,long torsoDraws,long jacketDraws,long armDraws,long armoredDraws,long firstPersonDraws,int lastVertices){}
    public static Audit audit(){return new Audit(draws,torsoDraws,jacketDraws,armDraws,armoredDraws,firstPersonDraws,lastVertices);}
    private record Key(BodyShape shape,boolean chestArmor,boolean legArmor){}
    private record Cached(Key key,List<PreparedPart> parts){}
    private record Bounds(Point min,Point max){
        Point center(){return new Point((min.x()+max.x())/2,(min.y()+max.y())/2,(min.z()+max.z())/2);}
    }
    private record Vertex(Point p,Point n,float u,float v,int[] joints,float[] weights){}
    private record PreparedPart(String name,boolean shaped,List<Vertex> vertices){}
    private record DrawPart(PreparedPart part,OpenMatrix4f[] positions,OpenMatrix4f[] normals){}

    public static boolean draw(SkinnedMesh mesh,PoseStack pose,MultiBufferSource buffers,RenderType type,Mesh.DrawingFunction draw,
                               int light,float r,float g,float b,float a,int overlay,Armature armature,OpenMatrix4f[] poses){
        var mc=Minecraft.getInstance();
        var shape=LocalAvatarSkins.shape();
        if(!shape.enabled()||LocalAvatarSkins.texture()==null||!LocalAvatarSkins.allowed(mc)||poses==null||armature==null)return false;
        var player=mc.player;
        // The armature is the actual local patch's (not an NPC or another player).
        var patch=EpicFightCapabilities.getLocalPlayerPatch(player);
        if(patch==null||patch.getArmature()!=armature)return false;
        if(mesh!=Meshes.ALEX.get()&&mesh!=Meshes.BIPED.get())return false;
        boolean chestArmor=!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        boolean legArmor=!player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()||!player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
        var key=new Key(shape,chestArmor,legArmor);
        List<DrawPart> parts=new ArrayList<>();
        try{
            var cached=CACHE.get(mesh);
            if(cached==null||!cached.key.equals(key)){
                cached=new Cached(key,build(mesh,key));CACHE.put(mesh,cached);
            }
            for(var part:cached.parts){
                var nativePart=mesh.getPart(part.name);
                if(nativePart==null||nativePart.isHidden())continue;
                if(part.vertices.isEmpty())continue;
                OpenMatrix4f[] transforms=new OpenMatrix4f[poses.length],normals=new OpenMatrix4f[poses.length];
                var partTransform=nativePart.getVanillaPartTransform();
                for(int i=0;i<poses.length;i++){
                    var joint=armature.searchJointById(i);
                    if(joint==null||poses[i]==null)return false;
                    transforms[i]=new OpenMatrix4f(poses[i]).mulBack(joint.getToOrigin());
                    if(partTransform!=null)transforms[i].mulBack(partTransform);
                    normals[i]=transforms[i].removeTranslation();
                }
                for(var v:part.vertices)for(int joint:v.joints)if(joint<0||joint>=poses.length)return false;
                parts.add(new DrawPart(part,transforms,normals));
            }
        }catch(RuntimeException|LinkageError ex){
            if(!warned){warned=true;LOG.warn("Native body contour unavailable; using the original player mesh",ex);}
            return false;
        }
        if(parts.isEmpty())return false;
        VertexConsumer out=buffers.getBuffer(EpicFightRenderTypes.getTriangulated(type));
        var pScratch=new Vec4f();var nScratch=new Vec4f();var transform=new Vec4f();
        var p=new Vector4f();var n=new Vector3f();
        int vertices=0;boolean torso=false,jacket=false,arms=false;
        for(var section:parts){
            var part=section.part;
            torso|=part.shaped&&part.name.equals("torso");
            jacket|=part.shaped&&part.name.equals("jacket");
            arms|=part.shaped&&(part.name.endsWith("Arm")||part.name.endsWith("Sleeve"));
            for(var v:part.vertices){
                float px=0,py=0,pz=0,nx=0,ny=0,nz=0;
                pScratch.set((float)v.p.x(),(float)v.p.y(),(float)v.p.z(),1);
                nScratch.set((float)v.n.x(),(float)v.n.y(),(float)v.n.z(),0);
                for(int i=0;i<v.joints.length;i++){
                    int j=v.joints[i];float weight=v.weights[i];
                    OpenMatrix4f.transform(section.positions[j],pScratch,transform);
                    px+=transform.x*weight;py+=transform.y*weight;pz+=transform.z*weight;
                    OpenMatrix4f.transform(section.normals[j],nScratch,transform);
                    nx+=transform.x*weight;ny+=transform.y*weight;nz+=transform.z*weight;
                }
                p.set(px,py,pz,1).mul(pose.last().pose());
                n.set(nx,ny,nz).mul(pose.last().normal());
                if(n.lengthSquared()>1e-12f)n.normalize();
                draw.draw(out,p.x,p.y,p.z,n.x,n.y,n.z,light,r,g,b,a,v.u,v.v,overlay);
                vertices++;
            }
        }
        draws++;if(torso)torsoDraws++;if(jacket)jacketDraws++;if(arms)armDraws++;
        if(chestArmor||legArmor)armoredDraws++;
        if(mc.options.getCameraType().isFirstPerson())firstPersonDraws++;
        lastVertices=vertices;
        return true;
    }

    private static List<PreparedPart> build(SkinnedMesh mesh,Key key){
        List<PreparedPart> prepared=new ArrayList<>();
        for(var entry:mesh.getPartEntry()){
            String name=entry.getKey(),base=base(name);
            boolean outer=!name.equals(base);
            if(outer&&!key.shape.layers())continue;
            Part part=part(base);
            boolean shape=part!=Part.HEAD&&((part==Part.LEG&&!key.legArmor)||(part!=Part.LEG&&!key.chestArmor));
            var list=entry.getValue().getVertices();
            if(list.isEmpty())continue;
            if(list.size()%3!=0)throw new IllegalArgumentException("Native mesh is not triangular: "+name);
            Bounds own=bounds(mesh,list),rest=own;
            if(outer&&shape){
                var basePart=mesh.getPart(base);
                if(basePart==null)throw new IllegalArgumentException("Missing base part "+base);
                rest=bounds(mesh,basePart.getVertices());
            }
            double cx=rest.center().x(),pivot=part==Part.TORSO?rest.min.y():part==Part.ARM?rest.max.y()-2:rest.max.y();
            int n=shape?(part==Part.TORSO?6:3):1;
            List<Vertex> result=new ArrayList<>(list.size()*n*n);
            for(int i=0;i<list.size();i+=3){
                VertexBuilder v0=list.get(i),v1=list.get(i+1),v2=list.get(i+2);
                Vertex[][] grid=new Vertex[n+1][];
                for(int u=0;u<=n;u++){
                    grid[u]=new Vertex[n-u+1];
                    for(int v=0;v<=n-u;v++){
                        double t=(double)u/n,s=(double)v/n;
                        grid[u][v]=vertex(mesh,new VertexBuilder[]{v0,v1,v2},new double[]{1-t-s,t,s},key.shape,part,shape,outer,own,rest,cx,pivot);
                    }
                }
                for(int u=0;u<n;u++)for(int v=0;v<n-u;v++){
                    result.add(grid[u][v]);result.add(grid[u+1][v]);result.add(grid[u][v+1]);
                    if(u+v<n-1){result.add(grid[u+1][v]);result.add(grid[u+1][v+1]);result.add(grid[u][v+1]);}
                }
            }
            if(result.size()>100_000)throw new IllegalArgumentException("Unexpected native mesh complexity");
            prepared.add(new PreparedPart(name,shape,List.copyOf(result)));
        }
        return List.copyOf(prepared);
    }
    private static String base(String n){return switch(n){
        case "hat"->"head";case "jacket"->"torso";case "leftSleeve"->"leftArm";case "rightSleeve"->"rightArm";
        case "leftPants"->"leftLeg";case "rightPants"->"rightLeg";default->n;};}
    private static Part part(String n){return switch(n){
        case "torso"->Part.TORSO;case "leftArm","rightArm"->Part.ARM;case "leftLeg","rightLeg"->Part.LEG;default->Part.HEAD;};}
    // Epic Fight coordinates are blocks, +Y up, -Z forward (front torso UV 20..28 / 20..32).
    // Studio coordinates use pixels, +Y up, +Z forward. Reuse actual native bounds for pivots.
    private static Point pixel(float[] p,int i){return new Point(p[3*i]*16.0,p[3*i+1]*16.0,-p[3*i+2]*16.0);}
    private static Point nativePosition(Point p){return new Point(p.x()/16,p.y()/16,-p.z()/16);}
    private static Bounds bounds(SkinnedMesh mesh,List<VertexBuilder> list){
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
        for(var v:list){var p=pixel(mesh.positions(),v.position);minX=Math.min(minX,p.x());minY=Math.min(minY,p.y());minZ=Math.min(minZ,p.z());maxX=Math.max(maxX,p.x());maxY=Math.max(maxY,p.y());maxZ=Math.max(maxZ,p.z());}
        return new Bounds(new Point(minX,minY,minZ),new Point(maxX,maxY,maxZ));
    }
    private static double shell(double x,double min,double max,double baseMin,double baseMax,double thickness){
        return (max-min)<1e-8?x:baseMin-thickness+(x-min)/(max-min)*(baseMax-baseMin+2*thickness);
    }
    private static Vertex vertex(SkinnedMesh mesh,VertexBuilder[] tri,double[] bary,BodyShape shape,Part part,boolean shaped,boolean outer,Bounds own,Bounds rest,double cx,double pivot){
        double x=0,y=0,z=0,nx=0,ny=0,nz=0,u=0,v=0;
        double[] weight=new double[mesh.getMaxJointCount()+1];
        for(int i=0;i<3;i++){
            var t=tri[i];double w=bary[i];var p=pixel(mesh.positions(),t.position);
            x+=w*p.x();y+=w*p.y();z+=w*p.z();
            float[] normals=mesh.normals(),uv=mesh.uvs();
            nx+=w*normals[t.normal*3];ny+=w*normals[t.normal*3+1];nz-=w*normals[t.normal*3+2];
            u+=w*uv[t.uv*2];v+=w*uv[t.uv*2+1];
            for(int j=0;j<mesh.affectingJointCounts()[t.position];j++){
                int joint=mesh.affectingJointIndices()[t.position][j];
                weight[joint]+=w*mesh.weights()[mesh.affectingWeightIndices()[t.position][j]];
            }
        }
        if(shaped&&outer){
            double thick=shape.layerGap()+(shape.connectedLayers()?shape.clothShell():0);
            x=shell(x,own.min.x(),own.max.x(),rest.min.x(),rest.max.x(),thick);
            y=shell(y,own.min.y(),own.max.y(),rest.min.y(),rest.max.y(),thick);
            z=shell(z,own.min.z(),own.max.z(),rest.min.z(),rest.max.z(),thick);
        }
        var p=new Point(x-cx,y-pivot,z);
        var n=new Point(nx,ny,nz);
        if(shaped){n=shape.normal(part,p,n);p=shape.deform(part,p);}
        p=nativePosition(new Point(p.x()+cx,p.y()+pivot,p.z()));
        n=new Point(n.x(),n.y(),-n.z());
        int count=0;double total=0;for(double w:weight)if(w>1e-8){count++;total+=w;}
        if(count==0||!Double.isFinite(total))throw new IllegalArgumentException("Invalid native skinning weights");
        int[] ids=new int[count];float[] values=new float[count];int j=0;
        for(int i=0;i<weight.length;i++)if(weight[i]>1e-8){ids[j]=i;values[j++]=(float)(weight[i]/total);}
        return new Vertex(p,n,(float)u,(float)v,ids,values);
    }
}
