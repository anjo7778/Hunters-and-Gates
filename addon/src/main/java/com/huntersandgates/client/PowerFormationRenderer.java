package com.huntersandgates.client;

import com.huntersandgates.entity.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Cached unticked Gecko instances retain licensed skull/bone art and independent animation. */
public final class PowerFormationRenderer extends EntityRenderer<PowerFormationEntity> {
    private final PowerConstructRenderer skullRenderer;
    private final Map<PowerFormationEntity,List<PowerConstructEntity>> proxies=new WeakHashMap<>();
    public PowerFormationRenderer(EntityRendererProvider.Context context){super(context);skullRenderer=new PowerConstructRenderer(context);}
    @Override public void render(PowerFormationEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!entity.renderAdmitted())return;
        var nodes=entity.visualNodes();var instances=proxies.computeIfAbsent(entity,e->new ArrayList<>());
        while(instances.size()<nodes.size())instances.add(new PowerConstructEntity(PowerEntities.CONSTRUCT.get(),entity.level()));
        var appearance=entity.appearance();int drawn=0,firing=0;
        for(int i=0;i<nodes.size();i++){
            var node=nodes.get(i);if(!node.enabled())continue;
            var skull=instances.get(i);
            if(node.kind()==PowerConstructEntity.BONE)skull.presentBoneFieldNode(entity.family(),entity.sourceAbility(),node.position(),node.age(),entity.chargeTicks(),appearance);
            else skull.presentFormationNode(entity.family(),entity.sourceAbility(),node.position(),node.direction(),node.length(),
                    node.age(),entity.visualCharge(i),appearance,entity.visualOwner());
            skull.presentBlasterProfile(node.kind()==PowerConstructEntity.BLASTER?entity.visualProfile(i):0);
            skull.presentAutonomous(entity.isAutonomous());
            pose.pushPose();var delta=node.position().subtract(entity.position());pose.translate(delta.x,delta.y,delta.z);
            if(node.kind()==PowerConstructEntity.BONE){
                // A marked Cataclysm cell is a small ground-level warning;
                // only the synchronized active window displays the full eruption.
                if(entity.sourceAbility().equals(com.huntersandgates.families.sans.SkeletalCataclysmRules.ID)&&node.length()==0)
                    pose.scale(.65f,.28f,.65f);
                else pose.scale(1.8f,1.8f,1.8f);
            }
            FamilyRenderAudit.beginFormationNode(entity.getUUID(),entity.visualOwner().orElse(null),entity.sourceAbility(),
                    i,nodes.size(),node.age(),entity.visualCharge(i),node.length());
            try{skullRenderer.render(skull,skull.getYRot(),partial,pose,buffers,light);}
            finally{FamilyRenderAudit.endFormationNode();pose.popPose();}
            drawn++;if(node.kind()==PowerConstructEntity.BLASTER&&node.length()>0)firing++;
        }
        if(drawn>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"formation_nodes_"+drawn);
        var observer=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(entity.position());
        for(var ray:entity.visualCorridorBeams())com.huntersandgates.client.appearance.WorldPowerEffects.sansBeam(pose,buffers,
                ray.start().subtract(entity.position()),ray.end().subtract(entity.position()),observer,.27*ray.width(),appearance,
                com.huntersandgates.client.appearance.ClientVisualSettings.quality(),light);
        if(firing>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"formation_firing_"+firing);
    }
    @Override public ResourceLocation getTextureLocation(PowerFormationEntity entity){return TextureAtlas.LOCATION_BLOCKS;}
}
