package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.immersion.WardrobeLook;
import com.huntersandgates.immersion.DutyKit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.huntersandgates.immersion.WardrobeNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Original procedural wide-humanoid garment geometry. No real equipment stack,
 * armor attributes, replacement skin, animation controller or donor textures.
 */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ProfessionWardrobeLayer extends RenderLayer<HunterEntity,HumanoidModel<HunterEntity>> {
    private static final ResourceLocation FABRIC=ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private final ModelPart jacket=box(-4.6f,-.4f,-2.6f,9.2f,12.3f,5.2f);
    private final ModelPart rightSleeve=box(-3.6f,-2.5f,-2.6f,5.2f,10.3f,5.2f);
    private final ModelPart leftSleeve=box(-1.6f,-2.5f,-2.6f,5.2f,10.3f,5.2f);
    private final ModelPart trousers=box(-2.55f,-.1f,-2.55f,5.1f,11.8f,5.1f);
    private final ModelPart tie=box(-.65f,.4f,-2.84f,1.3f,6.5f,.35f);
    private final ModelPart badge=box(-3.4f,2.2f,-2.93f,2.1f,1.6f,.35f);
    private final ModelPart stripe=box(-4.65f,6.5f,-2.86f,9.3f,1.3f,.32f);
    private final ModelPart pocket=box(1.2f,7.9f,-2.9f,2.6f,2.3f,.45f);
    private final ModelPart cap=box(-4.6f,-8.7f,-4.6f,9.2f,2.9f,9.2f);
    private final ModelPart brim=box(-4.5f,-6.25f,-6.0f,9f,.65f,3.0f);

    private record PropPart(ModelPart part,int color){}
    private final Map<DutyKit,List<PropPart>> props=new EnumMap<>(DutyKit.class);

    private ProfessionWardrobeLayer(LivingEntityRenderer<HunterEntity,HumanoidModel<HunterEntity>> renderer){
        super(renderer);
        // Bake once when the renderer/layers are created, not on each frame.
        for(var kit:DutyKit.values())
            props.put(kit,kit.pieces().stream().map(p->new PropPart(
                    box(p.x(),p.y(),p.z(),p.width(),p.height(),p.depth()),p.color())).toList());
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void layers(EntityRenderersEvent.AddLayers event){
        WardrobeNetwork.setReceiver(WardrobeClient::receive);
        EntityRenderer<?> candidate=event.getRenderer(SololevelingModEntities.HUNTER.get());
        // The pinned native skin library uses wide models. Do not guess a GeckoLib
        // skeleton or replace any Epic Fight/custom-body renderer.
        if(candidate instanceof LivingEntityRenderer<?,?> living&&living.getModel() instanceof HumanoidModel<?>){
            var renderer=(LivingEntityRenderer<HunterEntity,HumanoidModel<HunterEntity>>)(Object)living;
            renderer.addLayer(new ProfessionWardrobeLayer(renderer));
        }
    }

    private static ModelPart box(float x,float y,float z,float w,float h,float d){
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("garment",CubeListBuilder.create().texOffs(0,0)
                .addBox(x,y,z,w,h,d),PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64).bakeRoot().getChild("garment");
    }
    private static void draw(ModelPart piece,ModelPart source,PoseStack pose,VertexConsumer out,int light,int color){
        if(!source.visible||source.skipDraw)return;
        piece.copyFrom(source);
        piece.render(pose,out,light,OverlayTexture.NO_OVERLAY,0xFF000000|color);
    }
    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,HunterEntity hunter,
                                  float limbSwing,float limbAmount,float partial,float age,float yaw,float pitch){
        var look=WardrobeClient.look(hunter);
        if(look.role()==WardrobeLook.Role.NONE||hunter.isInvisible()||hunter.isBaby()||!hunter.isAlive()
                ||hunter.hurtTime>0)return;
        var role=look.role();
        var parent=getParentModel();
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(FABRIC));
        int emblem=look.guildColor()<0?role.detail:look.guildColor();
        // Real equipped armor always takes precedence. Hands, face and native
        // identity remain uncovered; geometry follows already animated parts.
        if(hunter.getItemBySlot(EquipmentSlot.CHEST).isEmpty()){
            draw(jacket,parent.body,pose,out,light,role.jacket);
            draw(rightSleeve,parent.rightArm,pose,out,light,role.jacket);
            draw(leftSleeve,parent.leftArm,pose,out,light,role.jacket);
            if(role==WardrobeLook.Role.ASSOCIATION||role==WardrobeLook.Role.GUILD)
                draw(tie,parent.body,pose,out,light,role.detail);
            else if(role==WardrobeLook.Role.GATE_MINER||role==WardrobeLook.Role.COLLECTOR)
                draw(stripe,parent.body,pose,out,light,role.detail);
            else draw(pocket,parent.body,pose,out,light,role.trousers);
            draw(badge,parent.body,pose,out,light,emblem);
            // Equipment silhouettes are geometry only. Avoid clipping active
            // item-use/passenger poses; the native held-item renderer owns hands.
            if(!hunter.isUsingItem()&&!hunter.isPassenger())
                for(var prop:props.get(look.kit())) draw(prop.part(),parent.body,pose,out,light,prop.color());
        }
        if(hunter.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                &&hunter.getItemBySlot(EquipmentSlot.FEET).isEmpty()){
            draw(trousers,parent.leftLeg,pose,out,light,role.trousers);
            draw(trousers,parent.rightLeg,pose,out,light,role.trousers);
        }
        if(role.cap&&hunter.getItemBySlot(EquipmentSlot.HEAD).isEmpty()){
            draw(cap,parent.head,pose,out,light,role.headgear);
            draw(brim,parent.head,pose,out,light,role.trousers);
        }
    }
}
