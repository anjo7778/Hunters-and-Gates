package com.huntersandgates.client;

import com.huntersandgates.bestiary.GreenSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Deliberately provisional renderer; the licensed skinned glTF rig is not yet packaged. */
public final class GreenSlimePreviewRenderer extends EntityRenderer<GreenSlimeEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/slime/slime.png");
    private final ModelPart body;
    public GreenSlimePreviewRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .4F;
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-6, -12, -6, 12, 12, 12), PartPose.ZERO);
        body = LayerDefinition.create(mesh,64,32).bakeRoot();
    }
    @Override public void render(GreenSlimeEntity entity, float yaw, float partial,
                                 PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partial;
        long start = entity.attackStartTick();
        double elapsed = entity.level().getGameTime() - start + partial;
        float pulse = start >= 0 && elapsed >= 0 && elapsed < 8
            ? (float)Math.sin(elapsed / 8.0 * Math.PI) * .22F
            : (float)Math.sin(age * .3F) * .035F;
        pose.pushPose();
        pose.scale(1 + pulse, -(1 - pulse), 1 + pulse);
        body.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
            entity.hurtTime > 0 ? OverlayTexture.pack(0, OverlayTexture.v(true)) : OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(GreenSlimeEntity entity) { return TEXTURE; }
}
