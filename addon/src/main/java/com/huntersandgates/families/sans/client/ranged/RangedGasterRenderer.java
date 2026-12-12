package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RangedGasterRenderer extends EntityRenderer<RangedGasterController> {
    private final RangedBlasterPresentation presentation;
    public RangedGasterRenderer(EntityRendererProvider.Context context){super(context);presentation=new RangedBlasterPresentation(context);}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){event.registerEntityRenderer(RangedGasterRegistration.TYPE.get(),RangedGasterRenderer::new);}
    @Override public void render(RangedGasterController source,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(source.renderAdmitted())source.frame().ifPresent(frame->presentation.draw(source,source.sourceAbility(),frame,source.appearance(),source.visualOwner(),partial,pose,buffers,light));
    }
    @Override public ResourceLocation getTextureLocation(RangedGasterController source){return TextureAtlas.LOCATION_BLOCKS;}
}
