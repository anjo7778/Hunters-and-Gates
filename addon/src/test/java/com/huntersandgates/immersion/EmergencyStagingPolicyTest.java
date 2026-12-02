package com.huntersandgates.immersion;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.immersion.EmergencyStagingPolicy.*;

final class EmergencyStagingPolicyTest {
    @Test void requiresRealProgressAwayFromEveryNearbyReportedSite() {
        var one=List.of(new Site(0,0));
        assertEquals(5,distance(3,4,one));
        assertTrue(improves(10,0,16,0,one));
        assertFalse(improves(10,0,8,0,one));
        assertFalse(improves(10,0,11,0,one));
        assertFalse(improves(10,0,-16,0,one));
        assertFalse(improves(10,0,16,0,List.of(new Site(0,0),new Site(20,0))));
        assertFalse(improves(10,0,16,0,List.of(new Site(0,0),new Site(100,0))));
    }

    @Test void crossingBetweenAcceptableEndpointsCanStillApproachDanger() {
        var sites=List.of(new Site(0,0));
        assertTrue(segmentAllowed(10,0,10,0,10,6,sites));
        assertFalse(segmentAllowed(10,0,10,6,-10,6,sites));
        assertTrue(segmentAllowed(10,0,12,0,12,0,sites));
        assertFalse(segmentAllowed(10,0,12,0,8,0,sites));
    }

    @Test void invalidOrAbsentPublicGeometryCannotAuthorizeEmergencyAssembly() {
        assertFalse(improves(Double.NaN,0,16,0,List.of(new Site(0,0))));
        assertFalse(improves(10,0,Double.POSITIVE_INFINITY,0,List.of(new Site(0,0))));
        assertFalse(improves(10,0,16,0,List.of()));
        assertFalse(segmentAllowed(10,0,10,0,16,0,List.of()));
        assertTrue(Double.isNaN(distance(0,0,List.of())));
    }
}
