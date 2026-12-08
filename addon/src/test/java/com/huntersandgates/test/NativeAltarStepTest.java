package com.huntersandgates.test;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeAltarStepTest {
    @Test void clearFinalBodyCannotAdmitABlockedNextFourMetreBody() {
        var from=new Vec3(0,97,0);var destination=new Vec3(10,97,0);
        var pickable=new AABB(3.5,97,-.65,4.8,99.2,.65);
        java.util.function.Predicate<Vec3> clear=at->!new AABB(at.x-.3,at.y,at.z-.3,at.x+.3,at.y+1.8,at.z+.3).intersects(pickable);
        assertTrue(clear.test(destination),"The old endpoint-only planner admits this unreachable input");
        assertFalse(clear.test(NativeAltarStep.next(from,destination)),"The unchanged actual next-body guard refuses it");
        assertFalse(NativeAltarStep.clearEndpoints(from,destination,clear));
        assertTrue(NativeAltarStep.clearEndpoints(from,new Vec3(0,97,10),clear));
    }
    @Test void originalStepLimitAndArrivalThresholdRemainExact() {
        var from=new Vec3(4125.5,97,4246.5);
        assertEquals(from,NativeAltarStep.next(from,from.add(.0005,0,0)));
        assertEquals(from.add(2,0,0),NativeAltarStep.next(from,from.add(2,0,0)));
        assertEquals(4,NativeAltarStep.next(from,from.add(0,0,10)).distanceTo(from));
        assertEquals(from.add(0,0,4),NativeAltarStep.next(from,from.add(0,0,10)));
    }
}
