package com.huntersandgates.client;

import com.huntersandgates.entity.FrostConstructEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Uses the ordinary block atlas and entity pose stack: visible ice, without a new animation pipeline. */
public final class FrostConstructRenderer extends EntityRenderer<FrostConstructEntity> {
    public FrostConstructRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius = .5f; }

    @Override public void render(FrostConstructEntity entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        pose.pushPose();
        if (entity.pillar()) {
            // The whole visible pillar occupies its real .95 × 2.5 × .95 attackable collision box.
            block(pose, buffers, light, Blocks.PACKED_ICE, -.475f, 0, -.475f, .95f, 1.9f, .95f);
            block(pose, buffers, light, Blocks.BLUE_ICE, -.475f, 1.9f, -.475f, .95f, .6f, .95f);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            block(pose, buffers, light, Blocks.PACKED_ICE, -.57f, 0, -.3f, .38f, .5f, .6f);
            block(pose, buffers, light, Blocks.PACKED_ICE, .19f, 0, -.3f, .38f, .5f, .6f);
            block(pose, buffers, light, Blocks.BLUE_ICE, -.45f, .5f, -.3f, .9f, .35f, .6f);
            block(pose, buffers, light, Blocks.PACKED_ICE, -.45f, .85f, -.325f, .9f, .85f, .65f);
            block(pose, buffers, light, Blocks.BLUE_ICE, -.275f, 1.8f, -.275f, .55f, .55f, .55f);
            float reach = (float) Math.sin(entity.getAttackAnim(partial) * Math.PI) * .35f;
            block(pose, buffers, light, Blocks.BLUE_ICE, -.625f, .8f, -.25f - reach, .25f, .9f, .5f);
            block(pose, buffers, light, Blocks.BLUE_ICE, .375f, .8f, -.25f, .25f, .9f, .5f);
        }
        pose.popPose();
        FamilyRenderAudit.drawn(entity.sourceAbility(), "ice", entity.pillar() ? "frost_bastion" : "frost_guardian");
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    private static void block(PoseStack pose, MultiBufferSource buffers, int light, Block block,
                              float x, float y, float z, float width, float height, float depth) {
        pose.pushPose(); pose.translate(x, y, z); pose.scale(width, height, depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(FrostConstructEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
