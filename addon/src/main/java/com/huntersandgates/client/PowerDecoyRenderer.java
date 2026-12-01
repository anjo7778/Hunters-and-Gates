package com.huntersandgates.client;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** Draw the owner's actual native skin/model, including its existing renderer integration. */
public final class PowerDecoyRenderer extends EntityRenderer<PowerDecoyEntity> {
    public PowerDecoyRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(PowerDecoyEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var owner=entity.visualOwner();if(owner==null||owner instanceof PowerDecoyEntity)return;
        @SuppressWarnings("unchecked") var renderer=(EntityRenderer<Entity>)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(owner);
        renderer.render(owner,owner.getYRot(),partial,pose,buffers,15728880);
        PowerGeometry.ring(pose,buffers,.45,.02,0xc6a0ff,.4f,0,Math.PI*2);
        var ability=PowerCatalog.get().abilities().get(entity.sourceAbility());
        if(ability!=null)FamilyRenderAudit.drawn(entity.sourceAbility(),ability.family(),"owner_image");
    }
    @Override public ResourceLocation getTextureLocation(PowerDecoyEntity entity){return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");}
}
