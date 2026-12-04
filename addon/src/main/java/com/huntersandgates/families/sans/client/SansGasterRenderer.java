package com.huntersandgates.families.sans.client;
import com.huntersandgates.client.*;
import com.huntersandgates.entity.*;
import com.huntersandgates.families.sans.SansGasterController;
import com.huntersandgates.families.sans.SansJudgmentBones;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Licensed original skull/bone assets render exact server-owned node geometry. */
public final class SansGasterRenderer extends EntityRenderer<SansGasterController> {
    private final PowerConstructRenderer renderer;
    private final Map<SansGasterController,List<PowerConstructEntity>> proxies=new WeakHashMap<>();
    public SansGasterRenderer(EntityRendererProvider.Context context){super(context);renderer=new PowerConstructRenderer(context);}
    @Override public void render(SansGasterController source,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!source.renderAdmitted())return;var nodes=source.visualNodes();var instances=proxies.computeIfAbsent(source,k->new ArrayList<>());
        while(instances.size()<nodes.size())instances.add(new PowerConstructEntity(PowerEntities.CONSTRUCT.get(),source.level()));
        for(int i=0;i<nodes.size();i++){
            var node=nodes.get(i);var proxy=instances.get(i);
            if(node.kind()==PowerConstructEntity.BONE)proxy.presentBoneFieldNode("sans",source.sourceAbility(),node.position(),node.age(),node.charge(),source.appearance());
            else proxy.presentFormationNode("sans",source.sourceAbility(),node.position(),node.direction(),node.length(),node.age(),node.charge(),source.appearance(),source.visualOwner());
            proxy.presentBlasterProfile(node.profile(),node.width());
            pose.pushPose();var offset=node.position().subtract(source.position());pose.translate(offset.x,offset.y,offset.z);
            if(node.kind()==PowerConstructEntity.BONE&&source.sourceAbility().equals("sans_final_judgment")){
                pose.mulPose(SansJudgmentBones.rotation(node.direction()));
                float scale=SansJudgmentBones.MODEL_SCALE;pose.scale(scale,scale,scale);
            }
            if(node.kind()==PowerConstructEntity.BONE&&node.age()<node.charge())pose.scale(.6f,.25f,.6f);
            renderer.render(proxy,proxy.getYRot(),partial,pose,buffers,light);pose.popPose();
        }
        var observer=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(source.position());
        for(var ray:source.visualCorridorBeams())com.huntersandgates.client.appearance.WorldPowerEffects.sansBeam(pose,buffers,
                ray.start().subtract(source.position()),ray.end().subtract(source.position()),observer,.27*ray.width(),
                source.appearance(),com.huntersandgates.client.appearance.ClientVisualSettings.quality(),light);
        if(!nodes.isEmpty())FamilyRenderAudit.drawn(source.sourceAbility(),"sans","paid_gaster_nodes_"+nodes.size());
    }
    @Override public ResourceLocation getTextureLocation(SansGasterController source){return TextureAtlas.LOCATION_BLOCKS;}
}
