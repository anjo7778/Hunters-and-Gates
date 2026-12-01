package com.huntersandgates.client;

import com.huntersandgates.bestiary.LargeMonsterRig;
import com.huntersandgates.bestiary.TimedMeleeMonster;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional, integrity-checked original monster resource pack. Fail safely to preview art. */
public final class LargeMonsterRigRenderer {
    private static final Logger LOG=LoggerFactory.getLogger(LargeMonsterRigRenderer.class);
    private static final Map<String,Optional<LargeMonsterRig>> CACHE=new HashMap<>();
    private LargeMonsterRigRenderer(){}
    public static void clear(){CACHE.clear();}
    private static ResourceLocation texture(LargeMonsterRig.Spec spec){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/bestiary/"+spec.id()+".png");
    }
    private static Optional<LargeMonsterRig> load(LargeMonsterRig.Spec spec){
        var resources=Minecraft.getInstance().getResourceManager();
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates","meshes/bestiary/"+spec.id()+"/model.bin");
        if(resources.getResource(id).isEmpty())return Optional.empty();
        try(var packed=resources.open(id);var atlas=resources.open(texture(spec))){
            return Optional.of(LargeMonsterRig.load(spec,packed,atlas));
        }catch(IOException|RuntimeException e){
            LOG.warn("Optional original monster rig rejected: {}",spec.id(),e);
            return Optional.empty();
        }
    }
    public static boolean draw(TimedMeleeMonster entity,LargeMonsterRig.Spec spec,boolean flying,
                               float scale,float yOffset,float yaw,float partial,PoseStack pose,
                               MultiBufferSource buffers,int light){
        var rig=CACHE.computeIfAbsent(spec.id(),id->load(spec)).orElse(null);
        if(rig==null)return false;
        if(entity.isInvisible())return true;
        LargeMonsterRig.Clip clip;
        float t;
        long start=entity.attackStartTick();
        float attackAge=start<0?-1:(float)(entity.level().getGameTime()-start)+partial;
        if(entity.isDeadOrDying()){clip=LargeMonsterRig.Clip.DEATH;t=entity.deathTime+partial;}
        else if(attackAge>=0&&attackAge<spec.length(LargeMonsterRig.Clip.ATTACK)+1){
            clip=LargeMonsterRig.Clip.ATTACK;t=attackAge;
        }else if(entity.hurtTime>0){clip=LargeMonsterRig.Clip.HIT;t=Math.max(0,10-entity.hurtTime)+partial;}
        else if(entity.walkAnimation.speed()>.02F||(flying&&entity.getDeltaMovement().lengthSqr()>.002)){
            clip=LargeMonsterRig.Clip.MOVE;t=entity.tickCount+partial;
        }else{clip=LargeMonsterRig.Clip.IDLE;t=entity.tickCount+partial;}
        var frame=rig.sample(clip,t);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.scale(scale,scale,scale);
        pose.translate(0,yOffset,0);
        VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture(spec)));
        int overlay=entity.hurtTime>0?OverlayTexture.pack(0,OverlayTexture.v(true)):OverlayTexture.NO_OVERLAY;
        var normal=new Vector3f();
        for(int i=0;i<spec.indices();i+=3){
            drawVertex(rig,frame,rig.index(i),pose,out,normal,light,overlay);
            drawVertex(rig,frame,rig.index(i+1),pose,out,normal,light,overlay);
            int last=rig.index(i+2);
            drawVertex(rig,frame,last,pose,out,normal,light,overlay);
            drawVertex(rig,frame,last,pose,out,normal,light,overlay);
        }
        pose.popPose();
        return true;
    }
    private static void drawVertex(LargeMonsterRig rig,LargeMonsterRig.Pose frame,int vertex,
                                   PoseStack pose,VertexConsumer out,Vector3f normal,int light,int overlay){
        int p=vertex*3;
        var xyz=frame.positions();var normals=frame.normals();
        normal.set(normals[p],normals[p+1],normals[p+2]);
        pose.last().normal().transform(normal);
        if(normal.lengthSquared()>1e-8F)normal.normalize();
        out.addVertex(pose.last().pose(),xyz[p],xyz[p+1],xyz[p+2]).setColor(-1)
            .setUv(rig.u(vertex),rig.v(vertex)).setOverlay(overlay).setLight(light)
            .setNormal(normal.x(),normal.y(),normal.z());
    }
}
