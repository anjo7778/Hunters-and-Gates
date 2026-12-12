package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedMeleeMotionEnvelopeTest {
    private static RangedMeleeMotionEnvelope.RootFrame frame(float time,double x,double z){
        return new RangedMeleeMotionEnvelope.RootFrame(time,new Vec3(x,0,z));
    }
    @Test void nativeRootLungeRemainsAThreatWhenDeltaMovementIsZero(){
        var root=List.of(frame(0,0,0),frame(.2f,0,-.9));
        double distance=RangedMeleeMotionEnvelope.rootPath(root,0,.2f);
        var origin=new Vec3(0,64,4);var oldForecast=new AABB(-.2,65,3.4,.2,65.5,3.8);
        var paidDestination=new AABB(-.3,64,2.45,.3,65.8,3.05);
        assertFalse(oldForecast.intersects(paidDestination));
        var fixed=RangedMeleeMotionEnvelope.cover(oldForecast,origin,Vec3.ZERO,distance,4);
        assertTrue(fixed.intersects(paidDestination));
        var actualNativeLunge=oldForecast.move(0,0,-.9);
        assertTrue(actualNativeLunge.intersects(paidDestination));
        var threat=new RangedThreatTrajectory(UUID.randomUUID(),List.of(RangedThreatTrajectory.Segment.volume(4,fixed)));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(threat),List.of(paidDestination,paidDestination,paidDestination,paidDestination)));
        var farther=paidDestination.move(3,0,0);
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(threat),List.of(farther,farther,farther,farther)));
    }
    @Test void rootPathIncludesEachCrossedKeyframeAndNativeTargetTurning(){
        var root=List.of(frame(0,0,0),frame(.1f,0,-.8),frame(.2f,0,0));
        assertEquals(1.6,RangedMeleeMotionEnvelope.rootPath(root,0,.2f),1e-6);
        assertEquals(.8,RangedMeleeMotionEnvelope.rootPath(root,.05f,.15f),1e-6);
        var forward=new AABB(-.1,0,.8,.1,1,1.2);
        var covered=RangedMeleeMotionEnvelope.cover(forward,Vec3.ZERO,Vec3.ZERO,0,2);
        assertTrue(covered.contains(new Vec3(-1.2,.5,0)));
        assertTrue(covered.contains(new Vec3(0,.5,-1.2)));
    }
    @Test void observedAttackMustNotDisappearBeforeItsLastContactTick(){
        // Epic Fight may first touch the actor within four ticks while
        // finishing contact later. Defense must cover the complete window.
        var sample=new AABB(-.1,0,-.1,.1,1,.1);
        var drift=new Vec3(.125,0,0);
        var frames=new java.util.ArrayList<RangedThreatTrajectory.Segment>();
        for(int tick=1;tick<=8;tick++){
            var swept=RangedMeleeMotionEnvelope.cover(sample,Vec3.ZERO,drift,.1,tick);
            assertTrue(swept.contains(new Vec3(.125*tick,.5,0)));
            frames.add(RangedThreatTrajectory.Segment.volume(tick,swept));
        }
        var attack=new RangedThreatTrajectory(UUID.randomUUID(),frames);
        var beyond=sample.move(1.26,0,0);
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(attack),java.util.Collections.nCopies(8,beyond)));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(attack),java.util.Collections.nCopies(7,sample.move(3,0,0))));
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(attack),java.util.Collections.nCopies(8,sample.move(3,0,0))));
        assertThrows(IllegalArgumentException.class,()->RangedMeleeMotionEnvelope.cover(sample,Vec3.ZERO,drift,.1,9));
    }
    @Test void oversizedOrMalformedNativeForecastStillFailsClosed(){
        var box=new AABB(-.2,0,-.2,.2,1,.2);
        assertThrows(IllegalArgumentException.class,()->RangedMeleeMotionEnvelope.cover(box,Vec3.ZERO,Vec3.ZERO,4,4));
        assertThrows(IllegalArgumentException.class,()->RangedMeleeMotionEnvelope.cover(box,Vec3.ZERO,Vec3.ZERO,Double.NaN,4));
        assertThrows(IllegalArgumentException.class,()->RangedMeleeMotionEnvelope.rootPath(List.of(frame(0,0,0),frame(0,1,0)),0,.2f));
        assertThrows(IllegalArgumentException.class,()->new RangedMeleeMotionEnvelope.RootFrame(Float.NaN,Vec3.ZERO));
    }
}
