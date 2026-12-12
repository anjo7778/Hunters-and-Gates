package com.huntersandgates.families.sans.ranged.client;

import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.sans.ranged.RangedLastJudgeBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.world.phys.Vec3;

/** Current paid geometry on the original visible boss. Empty/retired snapshots
 * draw no cue; no particle queue or client effect can outlive its source. */
public final class RangedLastJudgeRenderer extends SkeletonRenderer<RangedLastJudgeBossEntity> {
    public RangedLastJudgeRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(RangedLastJudgeBossEntity body,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        super.render(body,yaw,partial,pose,buffers,light);var origin=body.getPosition(partial);
        for(var cue:body.visualCues()){
            var from=cue.from().subtract(origin);var to=cue.to().subtract(origin);float alpha=cue.active()?.8f:.22f;
            if(cue.kind()==0||cue.kind()==1){
                PowerGeometry.beam(pose,buffers,from,to,cue.width()*.5,cue.color(),alpha);
                if(cue.kind()==0){pose.pushPose();pose.translate(from.x,from.y,from.z);
                    PowerGeometry.ring(pose,buffers,Math.max(.35,cue.width()*.5),0,cue.color(),.85f,0,Math.PI*2);pose.popPose();}
            }else{
                pose.pushPose();pose.translate(from.x,from.y,from.z);
                PowerGeometry.ring(pose,buffers,cue.width(),.08,cue.color(),alpha,0,Math.PI*2);
                if(cue.kind()==4)for(int i=0;i<4;i++){double a=body.tickCount*.08+i*Math.PI/2;
                    PowerGeometry.beam(pose,buffers,new Vec3(Math.cos(a)*.6,0,Math.sin(a)*.6),new Vec3(Math.cos(a)*.35,2,Math.sin(a)*.35),.025,cue.color(),.5f);}
                pose.popPose();
            }
        }
    }
}
