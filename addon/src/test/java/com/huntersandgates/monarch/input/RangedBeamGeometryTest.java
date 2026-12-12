package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedBeamGeometry;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Native collision/payment/LOS and rendering are separate required gates. */
class RangedBeamGeometryTest {
    @Test void titanWidthCoversDistinctTargetsBeyondTheStandardEnvelope(){
        Vec3 start=new Vec3(0,0,0),end=new Vec3(10,0,0);
        var target=new AABB(4,1.5,-.25,5,2,.25);
        assertFalse(RangedBeamGeometry.intersects(start,end,1,target));
        assertTrue(RangedBeamGeometry.intersects(start,end,4,target));
    }
    @Test void expandedBoxCornersDoNotBecomeFalseRoundBeamHits(){
        Vec3 start=new Vec3(0,0,0),end=new Vec3(10,0,0);
        var corner=new AABB(4,1.5,1.5,5,2,2);
        assertTrue(corner.inflate(2).clip(start,end).isPresent());
        assertFalse(RangedBeamGeometry.intersects(start,end,4,corner));
        assertEquals(4.5,RangedBeamGeometry.distanceSquared(start,end,corner),1e-10);
    }
    @Test void diagonalInteriorMinimumAndReversedSegmentsAgree(){
        Vec3 start=new Vec3(-5,-5,-5),end=new Vec3(5,5,5);
        var box=new AABB(-1,-1,-1,1,1,1);
        assertEquals(0,RangedBeamGeometry.distanceSquared(start,end,box),1e-10);
        assertEquals(RangedBeamGeometry.distanceSquared(start,end,box),RangedBeamGeometry.distanceSquared(end,start,box));
    }
    @Test void pointSegmentsAndFiniteEndpointsRemainBounded(){
        var box=new AABB(1,1,1,2,2,2);
        assertEquals(3,RangedBeamGeometry.distanceSquared(Vec3.ZERO,Vec3.ZERO,box),1e-10);
        assertEquals(1,RangedBeamGeometry.distanceSquared(new Vec3(0,1.5,1.5),new Vec3(-10,1.5,1.5),box),1e-10);
        assertThrows(IllegalArgumentException.class,()->RangedBeamGeometry.intersects(Vec3.ZERO,new Vec3(Double.NaN,0,0),4,box));
        assertThrows(IllegalArgumentException.class,()->RangedBeamGeometry.intersects(Vec3.ZERO,Vec3.ZERO,Double.POSITIVE_INFINITY,box));
    }
    @Test void wideBeamStopsAtItsRoundWallContactRatherThanTheCenterRay(){
        var wall=new AABB(5,-4,-4,6,4,4);
        assertEquals(.3,RangedBeamGeometry.firstContact(Vec3.ZERO,new Vec3(10,0,0),4,wall).orElseThrow(),1e-10);
        assertEquals(.45,RangedBeamGeometry.firstContact(Vec3.ZERO,new Vec3(10,0,0),1,wall).orElseThrow(),1e-10);
        assertEquals(.2,RangedBeamGeometry.firstContact(new Vec3(10,0,0),Vec3.ZERO,4,wall).orElseThrow(),1e-10);
    }
    @Test void cornerNearMissRemainsAbsentAndTangentHasFiniteFirstContact(){
        var outside=new AABB(4,1.5,1.5,5,2,2);
        assertTrue(RangedBeamGeometry.firstContact(Vec3.ZERO,new Vec3(10,0,0),4,outside).isEmpty());
        var tangent=new AABB(4,2,-.2,5,3,.2);
        assertEquals(.4,RangedBeamGeometry.firstContact(Vec3.ZERO,new Vec3(10,0,0),4,tangent).orElseThrow(),1e-9);
    }
    @Test void initialOverlapAndUnreachedEndCannotProduceABeamBeyondTheWall(){
        var box=new AABB(1,-1,-1,2,1,1);
        assertEquals(0,RangedBeamGeometry.firstContact(Vec3.ZERO,Vec3.ZERO,4,box).orElseThrow());
        assertTrue(RangedBeamGeometry.firstContact(Vec3.ZERO,new Vec3(-10,0,0),1,box).isEmpty());
        assertTrue(RangedBeamGeometry.firstContact(new Vec3(0,3,0),new Vec3(10,3,0),1,box).isEmpty());
    }
}
