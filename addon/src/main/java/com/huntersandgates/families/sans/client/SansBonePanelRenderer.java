package com.huntersandgates.families.sans.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.SansBonePanel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Bone ribs and joint heads occupy the same synchronized physical panel dimensions as server collision. */
public final class SansBonePanelRenderer extends EntityRenderer<SansBonePanel> {
    public SansBonePanelRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @Override public void render(SansBonePanel panel,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var shape=panel.shape();double w=shape.getDouble("width"),h=shape.getDouble("height"),d=shape.getDouble("depth");
        if(w<=0||w>8||h<=0||h>3||d<=0||d>8)return;
        double now=panel.level().getGameTime()+partial,remaining=shape.getLong("end_at")-now;
        double growth=Math.max(.04,Math.min(1,1-(shape.getLong("build_at")-now)/20.0));
        int alpha=remaining<20?(int)(255*Math.max(.15,remaining/20.0)):255;
        int color=panel.appearance().rgb(SansAppearance.Channel.BONE);
        int joint=panel.appearance().rgb(SansAppearance.Channel.BONE_GLOW);
        var out=buffers.getBuffer(RenderType.debugQuads());
        if(h<.5){
            int ribs=Math.max(3,(int)Math.ceil(w/.35));
            for(int i=0;i<ribs;i++){
                double x=-w/2+w*(i+.5)/ribs;
                box(out,pose,x-.10,0,-d/2,x+.10,h*growth,d/2,color,alpha);
                box(out,pose,x-.15,0,-d/2,x+.15,h*growth,-d/2+.24,joint,alpha);
                box(out,pose,x-.15,0,d/2-.24,x+.15,h*growth,d/2,joint,alpha);
            }
            box(out,pose,-w/2,0,-.1,w/2,h*growth,.1,color,alpha);
        }else {
            boolean alongX=w>d;double length=alongX?w:d;int ribs=Math.max(2,(int)Math.ceil(length/.45));
            for(int i=0;i<ribs;i++){
                double at=-length/2+length*(i+.5)/ribs,x=alongX?at:0,z=alongX?0:at;
                box(out,pose,x-.10,0,z-.10,x+.10,h*growth,z+.10,color,alpha);
                box(out,pose,x-.15,0,z-.15,x+.15,.23*growth,z+.15,joint,alpha);
                box(out,pose,x-.15,(h-.23)*growth,z-.15,x+.15,h*growth,z+.15,joint,alpha);
            }
            for(double y:new double[]{.7,2.1})box(out,pose,-w/2,y*growth,-d/2,w/2,(y+.15)*growth,d/2,color,alpha);
        }
        FamilyRenderAudit.drawn(panel.sourceAbility(),"sans","destructible_bone_panel");
        super.render(panel,yaw,partial,pose,buffers,light);
    }
    private static void box(VertexConsumer out,PoseStack pose,double x0,double y0,double z0,double x1,double y1,double z1,int rgb,int alpha){
        double[][] v={{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
        for(int[] face:new int[][]{{0,1,2,3},{5,4,7,6},{4,0,3,7},{1,5,6,2},{3,2,6,7},{4,5,1,0}})
            for(int index:face){var p=v[index];out.addVertex(pose.last().pose(),(float)p[0],(float)p[1],(float)p[2]).setColor(rgb>>16&255,rgb>>8&255,rgb&255,alpha);}
    }
    @Override public ResourceLocation getTextureLocation(SansBonePanel panel){return TextureAtlas.LOCATION_BLOCKS;}
}
