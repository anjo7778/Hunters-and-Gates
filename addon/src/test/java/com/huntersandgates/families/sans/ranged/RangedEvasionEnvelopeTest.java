package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import net.minecraft.world.phys.*;
final class RangedEvasionEnvelopeTest {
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
