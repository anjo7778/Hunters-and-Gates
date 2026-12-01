package com.huntersandgates.families.illusions.client;
import com.huntersandgates.client.*;
import com.huntersandgates.families.illusions.MirrorArrangement;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
public final class MirrorRenderer extends EntityRenderer<MirrorArrangement> {
    public MirrorRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(MirrorArrangement mirror,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        boolean drawn=false;
        for(int i=0;i<3;i++)if(mirror.active(i)&&mirror.image(i)!=null) {
            var p=mirror.image(i).position().subtract(mirror.position());
            pose.pushPose();pose.translate(p.x,p.y,p.z);
            PowerGeometry.ring(pose,buffers,.38,.04,0x866ad5,.55f,0,Math.PI*2);
            pose.popPose();drawn=true;
        }
        if(mirror.mode().equals("reading")&&mirror.observer()!=null) {
            var p=mirror.observer().getEyePosition().subtract(mirror.position());
            PowerGeometry.beam(pose,buffers,p.add(-.3,.3,0),p.add(.3,.3,0),.018,0xb89aef,.8f);
        }
        if(drawn)FamilyRenderAudit.drawn(mirror.sourceAbility(),mirror.sourceFamily(),"finite_mirror_images");
    }
    @Override public ResourceLocation getTextureLocation(MirrorArrangement entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
