package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.NativePortalFit;
import com.huntersandgates.appearance.EffectMesh.Point;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Read only the pinned native renderer's actual model pose and baked quads.
 * No bone matrix-tracking flags, native pose mutation or additional model render.
 */
final class NativePortalGeometry {
    private static final int MAX_BONES=128,MAX_DEPTH=24;
    private NativePortalGeometry(){}
    private static final class Access {
        static final Field MODEL_POSE=find();
        private static Field find(){
            try{
                var field=GeoEntityRenderer.class.getDeclaredField("modelRenderTranslations");
                return field.getType()==Matrix4f.class&&field.trySetAccessible()?field:null;
            }catch(ReflectiveOperationException|RuntimeException error){return null;}
        }
    }
    static Optional<List<Vec3>> capture(GeoEntityRenderer<?> renderer,BakedGeoModel model){
        var field=Access.MODEL_POSE;
        if(field==null||renderer==null||model==null)return Optional.empty();
        try{
            var matrix=(Matrix4f)field.get(renderer);
            if(matrix==null||!matrix.isFinite())return Optional.empty();
            var pose=new PoseStack();
            pose.last().pose().set(matrix);
            var points=new ArrayList<Vec3>();
            int[] bones={0};
            for(var bone:model.topLevelBones())if(!visit(pose,bone,points,bones,0))return Optional.empty();
            return points.size()>=4?Optional.of(List.copyOf(points)):Optional.empty();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return Optional.empty();}
    }
    private static boolean visit(PoseStack pose,GeoBone bone,List<Vec3> points,int[] bones,int depth){
        if(bone==null||depth>=MAX_DEPTH||++bones[0]>MAX_BONES)return false;
        pose.pushPose();
        try{
            RenderUtil.prepMatrixForBone(pose,bone);
            if(!bone.isHidden())for(var cube:bone.getCubes()){
                pose.pushPose();
                try{
                    var rotation=cube.rotation();
                    if(rotation.x()!=0||rotation.y()!=0||rotation.z()!=0){
                        RenderUtil.translateToPivotPoint(pose,cube);
                        RenderUtil.rotateMatrixAroundCube(pose,cube);
                        RenderUtil.translateAwayFromPivotPoint(pose,cube);
                    }
                    var transform=pose.last().pose();
                    for(var quad:cube.quads()){
                        if(quad==null)continue;
                        if(quad.vertices().length!=4||points.size()+4>NativePortalFit.MAX_VERTICES)return false;
                        for(var vertex:quad.vertices()){
                            var v=transform.transformPosition(new Vector3f(vertex.position()));
                            if(!v.isFinite())return false;
                            points.add(new Vec3(v.x,v.y,v.z));
                        }
                    }
                }finally{pose.popPose();}
            }
            if(!bone.isHidingChildren())for(var child:bone.getChildBones())
                if(!visit(pose,child,points,bones,depth+1))return false;
            return true;
        }finally{pose.popPose();}
    }
    /** Convert the native pose's transformed vertices back to this world stage's coordinates. */
    static Optional<NativePortalFit> fit(List<Vec3> vertices,Matrix4f stage,Vec3 forward,Vec3 up){
        if(vertices==null||vertices.isEmpty()||!stage.isFinite())return Optional.empty();
        float determinant=stage.determinant();
        if(!Float.isFinite(determinant)||Math.abs(determinant)<.000001f)return Optional.empty();
        var inverse=new Matrix4f(stage).invert();
        var world=new ArrayList<Point>(vertices.size());
        for(var point:vertices){
            var v=inverse.transformPosition((float)point.x,(float)point.y,(float)point.z,new Vector3f());
            if(!v.isFinite())return Optional.empty();
            world.add(new Point(v.x,v.y,v.z));
        }
        return NativePortalFit.fit(world,new Point(forward.x,forward.y,forward.z),
                new Point(up.x,up.y,up.z));
    }
}
