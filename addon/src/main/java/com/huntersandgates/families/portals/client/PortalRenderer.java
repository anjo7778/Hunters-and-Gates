package com.huntersandgates.families.portals.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.portals.PortalGraph;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws paired aperture planes and their actual synchronized routing; never a second portal engine. */
public final class PortalRenderer extends EntityRenderer<PortalGraph> {
    private static final int[] COLORS={0x70e8ff,0xffc36b,0xcd91ff};
    public PortalRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(PortalGraph graph,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var nodes=graph.nodes(); if(nodes.isEmpty()) return;
        for(int i=0;i<nodes.size();i++) {
            var node=nodes.get(i); if(!node.open() || node.destination()<0) continue;
            int color=COLORS[(i%2==0?i:node.destination())/2]; Vec3 offset=node.feet().subtract(graph.position());
            Vec3 direction=nodes.get(node.destination()).feet().subtract(node.feet());
            pose.pushPose(); pose.translate(offset.x,offset.y+1.15,offset.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(direction.x,direction.z)));
            pose.mulPose(Axis.XP.rotationDegrees(90)); pose.scale(.8f,1,1.15f);
            float alpha=graph.charged()?.8f:.3f;
            PowerGeometry.ring(pose,buffers,1,0,color,alpha,0,Math.PI*2);
            PowerGeometry.ring(pose,buffers,.9,0,0xffffff,alpha*.5f,0,Math.PI*2);
            for(int mark=0;mark<=i/2;mark++) {
                double angle=mark*.22+graph.tickCount*.012;
                PowerGeometry.ring(pose,buffers,1.1,.02,color,alpha,angle,angle+.12);
            }
            pose.popPose();
            FamilyGeometry.sprite(pose,buffers,offset.add(0,1.15,0),"twirl_01",color,alpha*.4f,.7f,(graph.tickCount+partial)*(i%2==0?2:-2));
            if(i<node.destination()) {
                Vec3 end=nodes.get(node.destination()).feet().subtract(graph.position());
                PowerGeometry.beam(pose,buffers,offset.add(0,.08,0),end.add(0,.08,0),graph.relinkActive()?.045:.015,color,.4f);
            }
        }
        FamilyRenderAudit.drawn(graph.sourceAbility(),graph.sourceFamily(),"portals_graph_"+nodes.size());
        if(graph.charged()) FamilyRenderAudit.drawn(graph.sourceAbility(),graph.sourceFamily(),"portals_charged_"+nodes.size());
        if(graph.relinkActive()) FamilyRenderAudit.drawn(graph.relinkSource(),graph.sourceFamily(),"portals_relinked_graph");
    }
    @Override public ResourceLocation getTextureLocation(PortalGraph graph) { return TextureAtlas.LOCATION_BLOCKS; }
}
