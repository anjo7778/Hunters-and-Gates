package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedEmergencyReserveTest {
    @Test void earnedDistanceAndCurrentHeatProtectTwoActuallyPricedRoutes(){
        assertEquals(240,RangedEmergencyReserve.required(0,10,3,1));
        assertEquals(320,RangedEmergencyReserve.required(0,40,5,1));
        assertEquals(960,RangedEmergencyReserve.required(0,40,5,3));
    }
    @Test void laterEarnedTravelDoesNotInventLongerEmergencySearches(){
        assertEquals(560,RangedEmergencyReserve.required(0,40,8,1));
        assertEquals(RangedEmergencyReserve.required(0,40,8,3),RangedEmergencyReserve.required(0,40,32,3));
    }
    @Test void explicitLargerReserveAndOriginalNativeFloorArePreserved(){
        assertEquals(2000,RangedEmergencyReserve.required(2000,40,5,3));
        assertEquals(2.0*Integer.MAX_VALUE,RangedEmergencyReserve.required(0,Integer.MAX_VALUE,5,3));
    }
    @Test void malformedOrUnboundedInputsCannotUnderpriceProtection(){
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(Double.NaN,40,5,1));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(-1,40,5,1));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(0,0,5,1));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(0,40,0,1));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(0,40,33,1));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(0,40,5,0));
        assertThrows(IllegalArgumentException.class,()->RangedEmergencyReserve.required(0,40,5,4));
    }
}
