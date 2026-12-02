package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.BodyShape;
import com.huntersandgates.appearance.BodyShape.Point;
import com.huntersandgates.appearance.BodyShape.Part;
import com.huntersandgates.appearance.SkinShellEdges;
import com.huntersandgates.appearance.MeshPreparationCache;
import com.huntersandgates.appearance.SkinShellEdges.Uv;
import com.huntersandgates.appearance.SkinShellEdges.Bary;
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
    private static final MeshPreparationCache<SkinnedMesh,Key,List<PreparedPart>> CACHE=new MeshPreparationCache<>();
    private static long draws,torsoDraws,jacketDraws,armDraws,armoredDraws,firstPersonDraws;
    private static int lastVertices,lastEdgeTriangles;
    private static long edgeTriangles,jacketEdgeDraws,hatEdgeDraws,armEdgeDraws;
    private static long preparations,wallFallbacks,failedPreparations;
    private static long layersHiddenDraws;
    private static int lastOuterVertices;
    private static boolean warned;
    private EpicBodyContour(){}
    public record Audit(long draws,long torsoDraws,long jacketDraws,long armDraws,long armoredDraws,long firstPersonDraws,int lastVertices,long edgeTriangles,long jacketEdgeDraws,long hatEdgeDraws,long armEdgeDraws,int lastEdgeTriangles,long preparations,long wallFallbacks,long failedPreparations,long layersHiddenDraws,int lastOuterVertices){}
    public static Audit audit(){return new Audit(draws,torsoDraws,jacketDraws,armDraws,armoredDraws,firstPersonDraws,lastVertices,edgeTriangles,jacketEdgeDraws,hatEdgeDraws,armEdgeDraws,lastEdgeTriangles,preparations,wallFallbacks,failedPreparations,layersHiddenDraws,lastOuterVertices);}
    public static void clearPreparedMeshes(){CACHE.clear();}
    private record Key(BodyShape shape,boolean chestArmor,boolean legArmor,boolean headArmor,boolean slim,SkinShellEdges.Mask mask){}
    private record Bounds(Point min,Point max){
        Point center(){return new Point((min.x()+max.x())/2,(min.y()+max.y())/2,(min.z()+max.z())/2);}
    }
    private record Vertex(Point p,Point inner,Point n,float u,float v,int[] joints,float[] weights){}
    private record BoundWall(int triangle,SkinShellEdges.Segment segment,Uv sample){}
    private record PreparedPart(String name,boolean shaped,List<Vertex> vertices,List<BoundWall> walls){}
    private record DrawPart(PreparedPart part,OpenMatrix4f[] positions,OpenMatrix4f[] normals){}

    public static boolean draw(SkinnedMesh mesh,PoseStack pose,MultiBufferSource buffers,RenderType type,Mesh.DrawingFunction draw,
                               int light,float r,float g,float b,float a,int overlay,Armature armature,OpenMatrix4f[] poses){
        var mc=Minecraft.getInstance();
        var shape=LocalAvatarSkins.shape();
        if(!shape.requiresNativeMesh()||LocalAvatarSkins.texture()==null||!LocalAvatarSkins.allowed(mc)||poses==null||armature==null)return false;
        var player=mc.player;
        // The armature is the actual local patch's (not an NPC or another player).
        var patch=EpicFightCapabilities.getLocalPlayerPatch(player);
        if(patch==null||patch.getArmature()!=armature)return false;
        if(mesh!=Meshes.ALEX.get()&&mesh!=Meshes.BIPED.get())return false;
        boolean chestArmor=!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        boolean legArmor=!player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()||!player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
        boolean headArmor=!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        var key=new Key(shape,chestArmor,legArmor,headArmor,mesh==Meshes.ALEX.get(),LocalAvatarSkins.edgeMask());
        List<DrawPart> parts=new ArrayList<>();
        try{
            var cached=CACHE.get(mesh,key);
            if(cached==null){
                preparations++;
                cached=CACHE.resolve(mesh,key,()->build(mesh,key,true),()->build(mesh,key,false),List.of());
                if(cached.outcome()==MeshPreparationCache.Outcome.WITHOUT_CONNECTED_WALLS){
                    wallFallbacks++;
                    LOG.warn("Local skin exceeds the connected-wall budget; retaining body contour and textured layers without side walls");
                }else if(cached.outcome()==MeshPreparationCache.Outcome.UNAVAILABLE){
                    failedPreparations++;
                    LOG.warn("Native body contour unavailable for this appearance; using the original player mesh",cached.failure());
                }
            }
            for(var part:cached.value()){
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
        Vector3f[] outerPoints={new Vector3f(),new Vector3f(),new Vector3f()};
        Vector3f[] innerPoints={new Vector3f(),new Vector3f(),new Vector3f()};
        var wa=new Vector3f();var wb=new Vector3f();var ia=new Vector3f();var ib=new Vector3f();
        var normal=new Vector3f();var scratch=new Vector3f();
        int vertices=0,walls=0,outerVertices=0;boolean torso=false,jacket=false,arms=false;
        for(var section:parts){
            var part=section.part;
            int partStart=vertices;
            torso|=part.shaped&&part.name.equals("torso");
            jacket|=part.shaped&&part.name.equals("jacket");
            arms|=part.shaped&&(part.name.endsWith("Arm")||part.name.endsWith("Sleeve"));
            int cursor=0,partWalls=0;
            for(int i=0;i<part.vertices.size();i+=3){
                for(int q=0;q<3;q++){
                    var v=part.vertices.get(i+q);
                    skinPoint(v,v.p,section.positions,pScratch,transform,p);
                    p.mul(pose.last().pose());outerPoints[q].set(p.x,p.y,p.z);
                    skinNormal(v,section.normals,nScratch,transform,n);
                    n.mul(pose.last().normal());if(n.lengthSquared()>1e-12f)n.normalize();
                    draw.draw(out,p.x,p.y,p.z,n.x,n.y,n.z,light,r,g,b,a,v.u,v.v,overlay);
                    vertices++;
                }
                if(cursor>=part.walls.size()||part.walls.get(cursor).triangle!=i)continue;
                // Interpolate the *same* posed triangle as the existing front surface.
                // The upper wall edge therefore cannot separate from its animated shell.
                for(int q=0;q<3;q++){
                    var v=part.vertices.get(i+q);
                    skinPoint(v,v.inner,section.positions,pScratch,transform,p);
                    p.mul(pose.last().pose());innerPoints[q].set(p.x,p.y,p.z);
                }
                while(cursor<part.walls.size()&&part.walls.get(cursor).triangle==i){
                    var wall=part.walls.get(cursor++);var seg=wall.segment;
                    interpolate(outerPoints,seg.start(),wa);interpolate(outerPoints,seg.end(),wb);
                    interpolate(innerPoints,seg.start(),ia);interpolate(innerPoints,seg.end(),ib);
                    normal.set(wb).sub(wa).cross(scratch.set(ib).sub(wa));
                    if(normal.lengthSquared()<1e-14f)continue;
                    normal.normalize();
                    interpolate(outerPoints,seg.opaqueSample(),scratch).sub(wa);
                    boolean invert=normal.dot(scratch)>0;
                    if(invert)normal.negate();
                    float u=(float)wall.sample.u(),v=(float)wall.sample.v();
                    if(invert){
                        emit(draw,out,wa,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ib,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,wb,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,wa,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ia,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ib,normal,light,r,g,b,a,u,v,overlay);
                    }else{
                        emit(draw,out,wa,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,wb,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ib,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,wa,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ib,normal,light,r,g,b,a,u,v,overlay);
                        emit(draw,out,ia,normal,light,r,g,b,a,u,v,overlay);
                    }
                    partWalls+=2;vertices+=6;
                }
            }
            walls+=partWalls;
            if(!part.name.equals(base(part.name)))outerVertices+=vertices-partStart;
            if(partWalls>0){
                if(part.name.equals("jacket"))jacketEdgeDraws++;
                if(part.name.equals("hat"))hatEdgeDraws++;
                if(part.name.endsWith("Sleeve"))armEdgeDraws++;
            }
        }
        draws++;if(torso)torsoDraws++;if(jacket)jacketDraws++;if(arms)armDraws++;
        if(chestArmor||legArmor)armoredDraws++;
        if(mc.options.getCameraType().isFirstPerson())firstPersonDraws++;
        if(!shape.layers())layersHiddenDraws++;
        lastVertices=vertices;lastEdgeTriangles=walls;edgeTriangles+=walls;
        lastOuterVertices=outerVertices;
        return true;
    }
    private static void skinPoint(Vertex v,Point point,OpenMatrix4f[] transforms,Vec4f input,Vec4f scratch,Vector4f dest){
        input.set((float)point.x(),(float)point.y(),(float)point.z(),1);
        float x=0,y=0,z=0;
        for(int i=0;i<v.joints.length;i++){
            OpenMatrix4f.transform(transforms[v.joints[i]],input,scratch);
            float w=v.weights[i];x+=scratch.x*w;y+=scratch.y*w;z+=scratch.z*w;
        }
        dest.set(x,y,z,1);
    }
    private static void skinNormal(Vertex v,OpenMatrix4f[] transforms,Vec4f input,Vec4f scratch,Vector3f dest){
        input.set((float)v.n.x(),(float)v.n.y(),(float)v.n.z(),0);
        float x=0,y=0,z=0;
        for(int i=0;i<v.joints.length;i++){
            OpenMatrix4f.transform(transforms[v.joints[i]],input,scratch);
            float w=v.weights[i];x+=scratch.x*w;y+=scratch.y*w;z+=scratch.z*w;
        }
        dest.set(x,y,z);
    }
    private static Vector3f interpolate(Vector3f[] points,Bary b,Vector3f dest){
        return dest.set(points[0]).mul((float)b.a()).fma((float)b.b(),points[1]).fma((float)b.c(),points[2]);
    }
    private static void emit(Mesh.DrawingFunction draw,VertexConsumer out,Vector3f p,Vector3f n,int light,float r,float g,float b,float a,float u,float v,int overlay){
        draw.draw(out,p.x,p.y,p.z,n.x,n.y,n.z,light,r,g,b,a,u,v,overlay);
    }

    private static List<PreparedPart> build(SkinnedMesh mesh,Key key,boolean connectedWalls){
        List<PreparedPart> prepared=new ArrayList<>();
        int boundSegments=0;
        for(var entry:mesh.getPartEntry()){
            String name=entry.getKey(),base=base(name);
            boolean outer=!name.equals(base);
            if(outer&&!key.shape.layers())continue;
            Part part=part(base);
            boolean shape=key.shape.enabled()&&part!=Part.HEAD&&((part==Part.LEG&&!key.legArmor)||(part!=Part.LEG&&!key.chestArmor));
            var list=entry.getValue().getVertices();
            if(list.isEmpty())continue;
            if(list.size()%3!=0)throw new IllegalArgumentException("Native mesh is not triangular: "+name);
            Bounds own=bounds(mesh,list),rest=own;
            var edgePart=edgePart(name);
            boolean close=connectedWalls&&outer&&key.shape.connectedLayers()&&key.mask!=null&&edgePart!=null&&
                    (part==Part.HEAD?!key.headArmor:part==Part.LEG?!key.legArmor:!key.chestArmor);
            if(outer&&(shape||close)){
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
                        grid[u][v]=vertex(mesh,new VertexBuilder[]{v0,v1,v2},new double[]{1-t-s,t,s},key.shape,part,shape,outer,close,own,rest,cx,pivot);
                    }
                }
                for(int u=0;u<n;u++)for(int v=0;v<n-u;v++){
                    result.add(grid[u][v]);result.add(grid[u+1][v]);result.add(grid[u][v+1]);
                    if(u+v<n-1){result.add(grid[u+1][v]);result.add(grid[u+1][v+1]);result.add(grid[u][v+1]);}
                }
            }
            if(result.size()>100_000)throw new IllegalArgumentException("Unexpected native mesh complexity");
            List<BoundWall> walls=close?bindWalls(result,key.mask.edges(edgePart,key.slim)):List.of();
            boundSegments+=walls.size();
            SkinShellEdges.requireBoundSegmentBudget(boundSegments);
            prepared.add(new PreparedPart(name,shape,List.copyOf(result),walls));
        }
        return List.copyOf(prepared);
    }
    private static SkinShellEdges.Part edgePart(String n){return switch(n){
        case "hat"->SkinShellEdges.Part.HAT;case "jacket"->SkinShellEdges.Part.JACKET;
        case "leftSleeve"->SkinShellEdges.Part.LEFT_SLEEVE;case "rightSleeve"->SkinShellEdges.Part.RIGHT_SLEEVE;
        case "leftPants"->SkinShellEdges.Part.LEFT_PANTS;case "rightPants"->SkinShellEdges.Part.RIGHT_PANTS;default->null;};}
    private static List<BoundWall> bindWalls(List<Vertex> vertices,List<SkinShellEdges.Edge> edges){
        if(edges.isEmpty())return List.of();
        List<BoundWall> result=new ArrayList<>();
        for(int i=0;i<vertices.size();i+=3){
            var a=vertices.get(i);var b=vertices.get(i+1);var c=vertices.get(i+2);
            Uv u=new Uv(a.u,a.v),v=new Uv(b.u,b.v),w=new Uv(c.u,c.v);
            for(var edge:edges){
                var segment=SkinShellEdges.bind(edge,u,v,w);
                if(segment!=null)result.add(new BoundWall(i,segment,edge.sample()));
                SkinShellEdges.requireBoundSegmentBudget(result.size());
            }
        }
        return List.copyOf(result);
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
    private static Vertex vertex(SkinnedMesh mesh,VertexBuilder[] tri,double[] bary,BodyShape shape,Part part,boolean shaped,boolean outer,boolean close,Bounds own,Bounds rest,double cx,double pivot){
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
        Point inner=null;
        if(close){
            // Match the original Studio connected-shell inner surface. Keep the
            // wall root just inside the base to cover microscopic skinning seams.
            double inset=-.012;
            Point ip=new Point(shell(x,own.min.x(),own.max.x(),rest.min.x(),rest.max.x(),inset)-cx,
                    shell(y,own.min.y(),own.max.y(),rest.min.y(),rest.max.y(),inset)-pivot,
                    shell(z,own.min.z(),own.max.z(),rest.min.z(),rest.max.z(),inset));
            if(shaped)ip=shape.deform(part,ip);
            inner=nativePosition(new Point(ip.x()+cx,ip.y()+pivot,ip.z()));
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
        return new Vertex(p,inner,n,(float)u,(float)v,ids,values);
    }
}
