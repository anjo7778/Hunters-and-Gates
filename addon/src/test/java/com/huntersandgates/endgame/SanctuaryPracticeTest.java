package com.huntersandgates.endgame;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SanctuaryPracticeTest {
    @Test void orderedLocalMovementMustBeObservedWithoutSkippingOrTeleport(){
        var plot=new SanctuaryLedger.Plot(UUID.randomUUID(),0);
        var route=SanctuaryPractice.route(plot);
        var point=Vec3.atBottomCenterOf(route.getFirst());
        var p=SanctuaryPractice.start(plot,100,point).orElseThrow();
        assertTrue(SanctuaryPractice.start(plot,100,Vec3.atBottomCenterOf(route.get(2))).isEmpty());
        assertTrue(SanctuaryPractice.observe(plot,p,101,Vec3.atBottomCenterOf(route.get(2))).isEmpty());
        assertTrue(SanctuaryPractice.observe(plot,p,106,point).isEmpty());
        assertTrue(SanctuaryPractice.observe(plot,p,99,point).isEmpty());
        long tick=100;
        for(int i=1;i<route.size();i++){
            var target=Vec3.atBottomCenterOf(route.get(i));var from=point;
            for(int step=1;step<=5;step++){
                point=from.lerp(target,step/5D);
                p=SanctuaryPractice.observe(plot,p,++tick,point).orElseThrow();
                if(p.completed())break;
            }
        }
        assertTrue(p.completed());
        assertTrue(SanctuaryPractice.observe(plot,p,tick+1,point).isEmpty());
    }
}
