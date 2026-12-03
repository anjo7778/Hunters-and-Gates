package com.huntersandgates.client;

import com.huntersandgates.entity.ForgeHammerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original block-model forging mallet. A workstation-local tool arc, not a
 * native skeleton hand attachment or an equipable weapon. */
public final class ForgeHammerRenderer extends EntityRenderer<ForgeHammerEntity> {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/automobile/city_palette.png");
    private final ModelPart tool;
    // Opt-in test witness; no accumulation or per-entity state during normal play.
    public record Frame(java.util.UUID actor,java.util.UUID hammer,net.minecraft.core.BlockPos anvil,
                        int age,float partial,float angle){}
    private static java.util.UUID watchedActor;
    private static Frame frame;
    public static void watch(java.util.UUID actor){watchedActor=actor;frame=null;}
    public static void beginFrame(){frame=null;}
    public static Frame currentFrame(){return frame;}
    public ForgeHammerRenderer(EntityRendererProvider.Context context){
        super(context);shadowRadius=0;
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        // Pivot at the lower grip; model extends 16 pixels toward the head.
        box(root,"haft",11,-1,-14,-1,2,14,2);
        box(root,"grip",1,-1.4f,-5,-1.4f,2.8f,5,2.8f);
        box(root,"collar",7,-1.8f,-14,-1.8f,3.6f,3,3.6f);
        box(root,"head",7,-3,-18,-4.5f,6,5,9);
        box(root,"face_front",0,-3.3f,-18.3f,-5.4f,6.6f,5.6f,1.2f);
        box(root,"face_back",0,-3.3f,-18.3f,4.2f,6.6f,5.6f,1.2f);
        tool=LayerDefinition.create(mesh,256,2048).bakeRoot();
    }
    private static void box(PartDefinition root,String name,int color,float x,float y,float z,float w,float h,float d){
        root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(0,color*128).addBox(x,y,z,w,h,d),PartPose.ZERO);
    }
    private static float smooth(float t){t=Math.clamp(t,0f,1f);return t*t*(3-2*t);}
    /** Explicit raised, contact, rebound and recovery keyframes. At contact
     * the hammer head is at the anvil rather than the actor's attack target. */
    public static float strikeAngle(float age){
        if(age<=ForgeHammerEntity.IMPACT_TICK)return -35+125*smooth(age/ForgeHammerEntity.IMPACT_TICK);
        if(age<=6)return 90-32*smooth((age-ForgeHammerEntity.IMPACT_TICK)/2);
        return 58-93*smooth((age-6)/4);
    }
    @Override public void render(ForgeHammerEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!(e.actor() instanceof net.minecraft.world.entity.LivingEntity smith)||!smith.isAlive())return;
        Vec3 center=Vec3.atCenterOf(e.anvil());
        Vec3 toward=center.subtract(smith.position()).multiply(1,0,1);
        if(toward.lengthSqr()<.0001)return;
        Vec3 forward=toward.normalize();
        // The model is a local representation of the tool at the anvil.
        // It deliberately never alters the native actor renderer or held item.
        Vec3 grip=center.subtract(forward.scale(1.0)).add(0,.64,0).subtract(e.position());
        float heading=(float)Math.toDegrees(Math.atan2(forward.x,forward.z));
        pose.pushPose();
        pose.translate(grip.x,grip.y,grip.z);
        pose.mulPose(Axis.YP.rotationDegrees(heading));
        float angle=strikeAngle(e.age()+partial);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.scale(.92f,-.92f,.92f);
        tool.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
        if(smith.getUUID().equals(watchedActor))
            frame=new Frame(smith.getUUID(),e.getUUID(),e.anvil().immutable(),e.age(),partial,angle);
    }
    @Override public ResourceLocation getTextureLocation(ForgeHammerEntity e){return TEXTURE;}
}
