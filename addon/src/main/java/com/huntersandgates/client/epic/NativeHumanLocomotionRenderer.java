package com.huntersandgates.client.epic;

import com.huntersandgates.integration.epic.NativeHumanLocomotionPatch;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.mesh.HumanoidMesh;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;

/**
 * Uses the real native renderer's skin lookup and EF's weighted biped, held-item,
 * head, elytra and armor layers. Native action frames use the original renderer.
 */
public final class NativeHumanLocomotionRenderer<T extends Mob> extends PHumanoidRenderer<
        T, NativeHumanLocomotionPatch<T>, HumanoidModel<T>,
        LivingEntityRenderer<T, HumanoidModel<T>>, HumanoidMesh> {

    public NativeHumanLocomotionRenderer(EntityRendererProvider.Context context, EntityType<?> type) {
        super(Meshes.BIPED, context, type);
        // EF normalizes anonymous native layers to their immediate superclass.
        // SLR's face/clothing layers must use the same weighted mesh, not a rigid
        // original HumanoidModel attached to the animated root.
        addPatchedLayerAlways(RenderLayer.class, new NativeHunterVariantLayer<>());
    }
}
