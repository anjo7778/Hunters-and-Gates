package com.huntersandgates.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

/** Reuses vanilla models; custom skull art can replace this without touching player animation. */
public final class PowerConstructRenderer extends EntityRenderer<PowerConstructEntity> {
    private final ItemRenderer items;
    public PowerConstructRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }
    @Override public void render(PowerConstructEntity entity, float yaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - entity.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
        float scale = entity.kind() == PowerConstructEntity.BLASTER ? 1.6f : .85f;
        pose.scale(scale, scale, scale);
        if (entity.kind() != PowerConstructEntity.BLASTER) pose.mulPose(Axis.ZP.rotationDegrees(-45));
        items.renderStatic(entity.visualItem(), ItemDisplayContext.FIXED, 15728880,
                OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, packedLight);
    }
    @Override public ResourceLocation getTextureLocation(PowerConstructEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
