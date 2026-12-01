package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.GateInspection;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.joml.Quaternionf;

/**
 * Depth-tested world-space labels. Call only for visible, authorized gates.
 * Caller supplies the camera orientation and local-space anchor, not a world query.
 */
public final class GateLabelRenderer {
    private GateLabelRenderer(){}
    public static final double MAX_DISTANCE_SQUARED=24*24;

    public static int render(PoseStack pose,MultiBufferSource buffers,Font font,Vec3 anchor,
                             Quaternionfc cameraRotation,double distanceSquared,GateInspection snapshot){
        if(snapshot==null||anchor==null||cameraRotation==null
                ||!Double.isFinite(anchor.x)||!Double.isFinite(anchor.y)||!Double.isFinite(anchor.z)
                ||!Double.isFinite(distanceSquared)||distanceSquared<0||distanceSquared>MAX_DISTANCE_SQUARED)return 0;
        var lines=snapshot.worldLines();
        pose.pushPose();
        try{
            pose.translate(anchor.x,anchor.y,anchor.z);
            pose.mulPose(new Quaternionf(cameraRotation));
            int widest=1;
            for(var line:lines)widest=Math.max(widest,font.width(line.text()));
            float scale=Math.min(.018f,1.35f/widest);
            pose.scale(scale,-scale,scale);
            int y=0;
            for(var line:lines){
                font.drawInBatch(line.text(),-font.width(line.text())/2f,y,line.argb(),false,
                        pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0xB0101521,LightTexture.FULL_BRIGHT);
                y+=font.lineHeight+2;
            }
            return lines.size();
        }finally{pose.popPose();}
    }
}
