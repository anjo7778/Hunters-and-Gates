package com.huntersandgates.client;

import com.huntersandgates.bestiary.GreenSlimeEntity;
import com.huntersandgates.bestiary.SlimeRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Original Quaternius GreenBlob skinned mesh, not a block or billboard. */
public final class GreenSlimeRigRenderer extends EntityRenderer<GreenSlimeEntity> {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/bestiary/green_slime.png");
    private static SlimeRig rig;
    private static UUID renderedId;
    private static SlimeRig.Clip renderedClip;
    public GreenSlimeRigRenderer(EntityRendererProvider.Context context) {super(context);shadowRadius=.4F;}
    public static void clear(){rig=null;renderedId=null;renderedClip=null;}
    public static boolean observed(UUID id,SlimeRig.Clip clip){return id!=null && id.equals(renderedId)&&clip==renderedClip;}
    private static SlimeRig rig() {
        if(rig==null) {
            try {
                rig=SlimeRig.load(i->Minecraft.getInstance().getResourceManager().open(
                    ResourceLocation.fromNamespaceAndPath("huntersgates",SlimeRig.RESOURCE+i+".json")));
            } catch(IOException e) {throw new IllegalStateException("Verified Green Slime rig could not load",e);}
        }
        return rig;
    }

    @Override public void render(GreenSlimeEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!entity.isInvisible()){
            var model=rig();
            SlimeRig.Clip clip;
            float t;
            long start=entity.attackStartTick();
            float attackAge=start<0?-1:(float)(entity.level().getGameTime()-start)+partial;
            if(entity.isDeadOrDying()) {clip=SlimeRig.Clip.DEATH;t=entity.deathTime+partial;}
            else if(attackAge>=0 && attackAge<SlimeRig.Clip.BITE.lengthTicks()+1) {clip=SlimeRig.Clip.BITE;t=attackAge;}
            else if(entity.hurtTime>0) {clip=SlimeRig.Clip.HIT;t=Math.max(0,10-entity.hurtTime)+partial;}
            else if(entity.walkAnimation.speed()>.02F) {clip=SlimeRig.Clip.WALK;t=entity.tickCount+partial;}
            else {clip=SlimeRig.Clip.IDLE;t=entity.tickCount+partial;}
            SlimeRig.Pose frame=model.sample(clip,t);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.scale(.39F,.39F,.39F);
            VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            int overlay=entity.hurtTime>0?OverlayTexture.pack(0,OverlayTexture.v(true)):OverlayTexture.NO_OVERLAY;
            Vector3f normal=new Vector3f();
            // The entity render type uses QUADS; duplicate the last vertex of each
            // source triangle to make one nondegenerate triangle and one degenerate one.
            for(int i=0;i<SlimeRig.INDICES;i+=3){
                draw(model,frame,model.index(i),pose,out,normal,light,overlay);
                draw(model,frame,model.index(i+1),pose,out,normal,light,overlay);
                int last=model.index(i+2);
                draw(model,frame,last,pose,out,normal,light,overlay);
                draw(model,frame,last,pose,out,normal,light,overlay);
            }
            pose.popPose();
            if(Boolean.getBoolean("huntersgates.clientSmoke")) {renderedId=entity.getUUID();renderedClip=clip;}
        }
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    private static void draw(SlimeRig model,SlimeRig.Pose frame,int vertex,PoseStack pose,VertexConsumer out,Vector3f normal,int light,int overlay){
        int p=vertex*3;
        var xyz=frame.positions();var normals=frame.normals();
        normal.set(normals[p],normals[p+1],normals[p+2]);
        pose.last().normal().transform(normal);
        if(normal.lengthSquared()>1e-8F)normal.normalize();
        out.addVertex(pose.last().pose(),xyz[p],xyz[p+1],xyz[p+2]).setColor(-1)
            .setUv(model.u(vertex),model.v(vertex)).setOverlay(overlay).setLight(light)
            .setNormal(normal.x(),normal.y(),normal.z());
    }
    @Override public ResourceLocation getTextureLocation(GreenSlimeEntity entity){return TEXTURE;}
}
