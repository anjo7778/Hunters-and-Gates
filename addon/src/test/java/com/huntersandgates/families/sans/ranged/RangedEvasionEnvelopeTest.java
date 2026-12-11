package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import net.minecraft.world.phys.*;
final class RangedEvasionEnvelopeTest {
    @Test void collisionCoverageRetainsOriginalBoxesAndTheWholeTimedForecast(){
        var original=new AABB(-.3,0,-.3,.3,1.8,.3);
        var physical=RangedEvasionEnvelope.forecast(original,new Vec3(2.5,0,0),new Vec3(.2,0,.1),Vec3.ZERO,8,true);
        var cover=RangedEvasionEnvelope.collisionCover(physical);
        assertEquals(8,physical.size());assertEquals(2,cover.size());assertTrue(cover.stream().allMatch(physical::contains));
        for(var box:physical)assertTrue(cover.stream().anyMatch(c->c.minX<=box.minX&&c.minY<=box.minY&&c.minZ<=box.minZ&&c.maxX>=box.maxX&&c.maxY>=box.maxY&&c.maxZ>=box.maxZ));
        var shortcut=RangedEvasionEnvelope.forecast(original,new Vec3(2.5,0,0),new Vec3(.2,0,.1),Vec3.ZERO,8,false);
        assertEquals(List.of(shortcut.getLast()),RangedEvasionEnvelope.collisionCover(shortcut));
        var last=physical.getLast();var late=new RangedThreatTrajectory(new UUID(0,17),List.of(RangedThreatTrajectory.Segment.volume(8,last)));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(late),physical));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(late),physical.subList(0,4)),"Collision coverage never shortens or substitutes for the complete timed contact forecast");
    }
    @Test void collisionCoverageRejectsMalformedOrUnboundedInput(){
        var box=new AABB(0,0,0,1,2,1);
        assertEquals(List.of(box),RangedEvasionEnvelope.collisionCover(List.of(box,box)));
        assertEquals(1,RangedEvasionEnvelope.collisionCover(List.of(new AABB(-0.0,0,0,1,2,1),box)).size(),"Equivalent signed-zero boxes must retain one real collision check");
        assertThrows(IllegalArgumentException.class,()->RangedEvasionEnvelope.collisionCover(List.of()));
        assertThrows(IllegalArgumentException.class,()->RangedEvasionEnvelope.collisionCover(Collections.nCopies(9,box)));
        assertThrows(IllegalArgumentException.class,()->RangedEvasionEnvelope.collisionCover(List.of(new AABB(Double.NaN,0,0,1,2,1))));
    }
    @Test void completeJointCrossfireCanRequireADiagonalWithoutChangingReachOrForecasts(){
        var directions=RangedEvasionPlanning.escapeDirections(new Vec3(0,0,1));
        assertEquals(8,directions.size());assertEquals(8,new HashSet<>(directions).size());
        assertTrue(directions.stream().allMatch(v->v.y==0&&Math.abs(v.length()-1)<1e-12));
        var original=new AABB(-.3,0,-.3,.3,1.8,.3);
        var one=new ArrayList<RangedThreatTrajectory.Segment>();var two=new ArrayList<RangedThreatTrajectory.Segment>();
        for(int tick=2;tick<=4;tick++){
            one.add(new RangedThreatTrajectory.Segment(tick,new Vec3(-4,.9,0),new Vec3(4,.9,0),.4));
            two.add(new RangedThreatTrajectory.Segment(tick,new Vec3(0,.9,-4),new Vec3(0,.9,4),.4));
        }
        var threats=List.of(new RangedThreatTrajectory(new UUID(0,1),one),new RangedThreatTrajectory(new UUID(0,2),two));
        assertTrue(threats.stream().allMatch(t->t.threatensStationary(original)));
        for(int i=0;i<8;i++){
            var envelopes=RangedEvasionEnvelope.forecast(original,directions.get(i).scale(2.5),Vec3.ZERO,Vec3.ZERO,4,true);
            assertEquals(i>=4,RangedThreatTrajectory.avoidsAll(threats,envelopes));
        }
        var diagonal=directions.stream().filter(v->v.x>0&&v.z>0).findFirst().orElseThrow().scale(2.5);
        assertFalse(RangedThreatTrajectory.avoidsAll(threats,RangedEvasionEnvelope.forecast(original,diagonal,new Vec3(0,0,-.5),Vec3.ZERO,4,true)),
                "Actual native drift still vetoes an otherwise clear diagonal through its complete contact window");
        assertThrows(IllegalArgumentException.class,()->RangedEvasionPlanning.escapeDirections(Vec3.ZERO));
        assertThrows(IllegalArgumentException.class,()->RangedEvasionPlanning.escapeDirections(new Vec3(Double.NaN,0,1)));
    }

    private final AABB body=new AABB(-.3,0,-.3,.3,1.8,.3);
    @Test void ActualInputDriftCanInvalidateAnApparentlySafeStationaryDestination(){
        var threat=new RangedThreatTrajectory(UUID.randomUUID(),List.of(new RangedThreatTrajectory.Segment(3,new Vec3(-3,1,2),new Vec3(3,1,2),.2)));
        var fixed=RangedEvasionEnvelope.forecast(body,new Vec3(0,0,1),Vec3.ZERO,Vec3.ZERO,4,true);
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(threat),fixed));
        var moving=RangedEvasionEnvelope.forecast(body,new Vec3(0,0,1),Vec3.ZERO,new Vec3(0,0,.4),4,true);
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(threat),moving));
    }
    @Test void ActualVelocityAndObservedTranslationAreBothIncludedWithoutChangingEither(){var v=new Vec3(-.2,-.08,0);var moved=new Vec3(.4,0,0);var route=RangedEvasionEnvelope.forecast(body,new Vec3(0,0,2),v,moved,4,false);assertEquals(body.minY,route.getLast().minY);assertTrue(route.getLast().minX<=body.minX-.8&&route.getLast().maxX>=body.maxX+1.6);assertEquals(new Vec3(-.2,-.08,0),v);assertEquals(new Vec3(.4,0,0),moved);}
    @Test void PhysicalStepStillCoversItsFirstWholeSweep(){var route=RangedEvasionEnvelope.forecast(body,new Vec3(3,0,0),Vec3.ZERO,Vec3.ZERO,4,true);assertTrue(route.getFirst().contains(body.getCenter()));assertFalse(route.getLast().contains(body.getCenter()));assertThrows(IllegalArgumentException.class,()->RangedEvasionEnvelope.forecast(body,Vec3.ZERO,new Vec3(9,0,0),Vec3.ZERO,4,true));}
}
