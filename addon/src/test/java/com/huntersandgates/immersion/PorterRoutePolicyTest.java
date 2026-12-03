package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PorterRoutePolicyTest {
    @Test void searchRangeDoesNotGrantCollectionRange(){
        assertTrue(PorterRoutePolicy.within(32*32,PorterRoutePolicy.SEARCH_RANGE));
        assertFalse(PorterRoutePolicy.within(32*32+.01,PorterRoutePolicy.SEARCH_RANGE));
        assertFalse(PorterRoutePolicy.within(32*32,PorterRoutePolicy.WORK_RANGE));
        assertTrue(PorterRoutePolicy.within(16*16,PorterRoutePolicy.WORK_RANGE));
        assertFalse(PorterRoutePolicy.within(Double.NaN,16));
        assertFalse(PorterRoutePolicy.within(-1,16));
        assertFalse(PorterRoutePolicy.within(1,33));
    }
    @Test void localApproachStopsOutsideThePortal(){
        assertEquals(108,PorterRoutePolicy.approachCoordinate(100,24,24),1e-9);
        assertEquals(92,PorterRoutePolicy.approachCoordinate(100,-24,24),1e-9);
        double x=PorterRoutePolicy.approachCoordinate(100,18,30);
        double z=PorterRoutePolicy.approachCoordinate(200,24,30);
        assertEquals(8,Math.hypot(x-100,z-200),1e-9);
        assertTrue(PorterRoutePolicy.clear(x-100,z-200));
        assertFalse(PorterRoutePolicy.clear(3.99,0));
        assertFalse(PorterRoutePolicy.clear(Double.NaN,0));
        assertTrue(Double.isNaN(PorterRoutePolicy.approachCoordinate(0,0,0)));
    }
    @Test void pathsAreBoundedAndExpire(){
        assertTrue(PorterRoutePolicy.pathSize(48));assertFalse(PorterRoutePolicy.pathSize(49));
        assertFalse(PorterRoutePolicy.pathSize(0));
        assertFalse(PorterRoutePolicy.expired(1,300));assertTrue(PorterRoutePolicy.expired(1,301));
        assertTrue(PorterRoutePolicy.expired(2,1));
    }
}
