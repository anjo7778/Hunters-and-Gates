package com.huntersandgates.families.sans;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SansAimTest {
    @Test void actualRenderRotationsPointTheMuzzleAlongEveryCardinalAndPitchedRay() {
        double[][] rays={{0,0,1},{1,0,0},{0,0,-1},{-1,0,0},{0,1,0},{0,-1,0},
                {1,1,1},{-1,1,-1},{1,-1,-1},{-1,-1,1}};
        for(var ray:rays){
            var rotation=SansAim.rotation(ray[0],ray[1],ray[2]);
            // Apply the renderer's standard Y * X rotation to local (0,0,-1).
            // The real client additionally observes the production PoseStack.
            double y=Math.toRadians(rotation.yawDegrees()),p=Math.toRadians(rotation.pitchDegrees());
            double x=-Math.sin(y)*Math.cos(p),up=Math.sin(p),z=-Math.cos(y)*Math.cos(p);
            double length=Math.sqrt(ray[0]*ray[0]+ray[1]*ray[1]+ray[2]*ray[2]);
            assertTrue((x*ray[0]+up*ray[1]+z*ray[2])/length>.99999,"Skull muzzle follows every synchronized ray");
        }
    }
    @Test void invalidPresentationInputCannotProduceAnInvalidPose() {
        for(var ray:new double[][]{{0,0,0},{Double.NaN,0,1},{Double.POSITIVE_INFINITY,0,1}}){
            var rotation=SansAim.rotation(ray[0],ray[1],ray[2]);
            assertTrue(Float.isFinite(rotation.yawDegrees())&&Float.isFinite(rotation.pitchDegrees()));
        }
    }
}
